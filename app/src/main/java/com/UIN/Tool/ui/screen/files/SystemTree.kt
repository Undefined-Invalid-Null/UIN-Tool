// app/src/main/java/com/UIN/Tool/ui/screen/files/SystemTree.kt
package com.UIN.Tool.ui.screen.files

import android.content.Context
import android.os.Environment
import com.UIN.Tool.UinApplication
import java.io.File

/**
 * 9.txt 第 7 条的「受限目录拼树」。
 *
 * `a.txt` 的实测结论：标准 `untrusted_app` 域下，`/`、`/data`、`/data/app` 的
 * **一级目录列不出来**，但已知完整路径的更深目录通常可以正常 `listFiles()`：
 * `/data/app/~~随机/包名-随机/base.apk` 能读，`/data/app/~~随机` 也能读，唯独
 * `/data/app` 本身被 SELinux 挡住。零宽字符只对 FUSE 上的 `Android/data` 有效，
 * 对 f2fs + SELinux 的 `/data/app` 无效。
 *
 * 因此这里不再尝试「绕过」，而是**拼树**：从系统已经告诉我们的绝对路径
 * （`/proc/mounts` 的挂载点、PackageManager 给出的 APK / native lib 目录）
 * 反推出受限目录的直接子项。用户点进去之后，真正的 `listFiles()` 往往就能用了。
 *
 * 只补充**系统明确给出**的路径：挂载点、已安装包的 APK / native lib 目录。
 * 不按包名去猜 `/data/data/<pkg>` 这种必然被 SELinux 拒绝的入口，免得树看起来能点、
 * 点进去全是「无法访问」。
 */
object SystemTree {

    /** 顶层兜底名：挂载表里不一定有，但 MT 这类管理器都会展示。 */
    private val TOP_LEVEL = listOf(
        "acct", "apex", "bin", "config", "d", "data", "data_mirror", "debug_ramdisk",
        "dev", "etc", "home", "linkerconfig", "lost+found", "media", "mnt", "odm",
        "oem", "opt", "proc", "product", "root", "sbin", "sdcard", "srv", "storage",
        "sys", "system", "system_ext", "tmp", "usr", "var", "vendor"
    )

    @Volatile
    private var cache: Cache? = null

    private data class Cache(val at: Long, val paths: List<String>, val mounts: Set<String>)

    /**
     * 列不出 [dirPath] 时，用已知绝对路径拼出它的直接子项。
     *
     * @return null = 没有任何线索，调用方仍按「无法访问」处理。
     */
    fun childrenFor(dirPath: String): List<FileEntry>? {
        val dir = dirPath.trimEnd('/').ifEmpty { "/" }
        val prefix = if (dir == "/") "/" else "$dir/"
        val snap = snapshot()
        val known = snap.paths
        val names = LinkedHashSet<String>()
        for (p in known) {
            if (!p.startsWith(prefix)) continue
            val rest = p.substring(prefix.length)
            if (rest.isEmpty()) continue
            val name = rest.substringBefore('/')
            if (name.isEmpty() || name == "." || name == "..") continue
            names.add(name)
        }
        if (names.isEmpty()) return null
        return names.sortedWith(String.CASE_INSENSITIVE_ORDER).map { name ->
            val path = if (dir == "/") "/$name" else "$dir/$name"
            // 有更深层的已知路径 / 本身是挂载点 = 目录；否则看 stat。
            // 这样 `base.apk` 不会被误标成目录，`/data/user/0` 这类挂载点也不会变成文件。
            val isDir = path in snap.mounts ||
                known.any { it.startsWith("$path/") } ||
                runCatching { File(path).isDirectory }.getOrDefault(false)
            FileEntry(
                name = name,
                path = path,
                isDir = isDir,
                size = if (isDir) 0L else runCatching { File(path).length() }.getOrDefault(0L),
                modified = if (isDir) 0L else
                    runCatching { File(path).lastModified() }.getOrDefault(0L)
            )
        }
    }

    private fun snapshot(): Cache {
        val now = System.currentTimeMillis()
        cache?.let { if (now - it.at < 30_000L) return it }

        val out = LinkedHashSet<String>()
        val mounts = LinkedHashSet<String>()
        // 1) 挂载点：/、/system、/vendor、/data、/storage/emulated/0/Android/data…
        runCatching {
            File("/proc/mounts").readLines().forEach { line ->
                val parts = line.split(' ')
                if (parts.size >= 2) {
                    val point = unescape(parts[1])
                    if (point.startsWith("/")) {
                        out.add(point)
                        mounts.add(point)
                    }
                }
            }
        }
        // 2) 顶层已知目录：挂载表缺项时兜底（/sdcard、/product 等）。
        //    只补真正存在的，避免在 root 树里塞一排「点进去路径不存在」。
        TOP_LEVEL.forEach { name ->
            val p = "/$name"
            if (runCatching { File(p).exists() }.getOrDefault(false)) out.add(p)
        }

        // 3) 应用代码目录：这是 /data/app 唯一可靠的枚举来源。
        //    PackageManager 在应用进程里可用，无需 root / Shizuku。
        runCatching {
            val ctx: Context = UinApplication.getAppContext()
            val pm = ctx.packageManager
            @Suppress("DEPRECATION")
            val apps = pm.getInstalledApplications(0)
            for (app in apps) {
                addPath(out, app.sourceDir)
                addPath(out, app.publicSourceDir)
                addPath(out, app.nativeLibraryDir)
                app.splitSourceDirs?.forEach { addPath(out, it) }
            }
            addPath(out, Environment.getExternalStorageDirectory()?.absolutePath)
        }

        return Cache(now, out.toList(), mounts).also { cache = it }
    }

    private fun addPath(out: MutableSet<String>, path: String?) {
        if (!path.isNullOrEmpty() && path.startsWith("/")) out.add(path)
    }

    /** `/proc/mounts` 用 `\040` 之类的八进制转义空格与制表符。 */
    private fun unescape(raw: String): String {
        if (raw.indexOf('\\') < 0) return raw
        val sb = StringBuilder(raw.length)
        var i = 0
        while (i < raw.length) {
            val c = raw[i]
            if (c == '\\' && i + 3 < raw.length) {
                val oct = raw.substring(i + 1, i + 4)
                val code = oct.toIntOrNull(8)
                if (code != null) {
                    sb.append(code.toChar())
                    i += 4
                    continue
                }
            }
            sb.append(c)
            i++
        }
        return sb.toString()
    }
}
