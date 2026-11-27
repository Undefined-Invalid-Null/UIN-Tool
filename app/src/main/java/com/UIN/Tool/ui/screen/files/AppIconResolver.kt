// app/src/main/java/com/UIN/Tool/ui/screen/files/AppIconResolver.kt
package com.UIN.Tool.ui.screen.files

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.util.LruCache
import com.UIN.Tool.UinApplication
import com.UIN.Tool.utils.AppLog
import java.io.File

/**
 * 10.txt 第 5 条：给 `.apk` 文件和「应用自己的目录」取真实应用图标。
 *
 * 两类入口共用一份缓存：
 * - `xxx.apk`：`PackageManager.getPackageArchiveInfo` 解析包信息，再 `loadIcon`；
 * - `Android/data/<pkg>`、`Android/obb/<pkg>`、`/data/app/~~随机`、
 *   `/data/app/~~随机/<pkg>-xxx`、`/data/data/<pkg>`、`/data/user/<id>/<pkg>`：
 *   先从路径反推包名，再取已安装应用图标。
 *
 * 解析放在 IO 线程，调用方用 `produceState` 异步拿结果；图标很小（列表行 20/24dp），
 * LruCache 只留最近 48 个，避免滚动大目录时反复解码。
 */
object AppIconResolver {

    private const val TAG = "AppIconResolver"
    // 11.txt 第 4 条：48 张太小。一个 Android/data 目录动辄几十个包，来回滑两下
    // 就会把前面解出来的图标挤掉，再滑回去又得重新 loadIcon —— 表现就是
    // 「文件夹图标先出来、软件图标后到」。256 张 96px 图标约 9MB，换滚动稳定值得。
    private const val MAX_ICONS = 256
    private const val MAX_MISSES = 512

    private val iconCache = object : LruCache<String, Bitmap>(MAX_ICONS) {}
    private val missCache = object : LruCache<String, Boolean>(MAX_MISSES) {}

    @Volatile
    private var appDirCache: Map<String, String>? = null

    @Volatile
    private var appDirCacheAt = 0L

    /**
     * 9.txt 第 7 条的零宽绕过会在路径里插入 `\u200B`（`Android/\u200Bdata`），
     * 但 PackageManager 只认真实路径。这里在交给系统前先把不可见字符去掉；
     * 缓存键仍用原路径，避免显示路径与真实路径混用。
     */
    private fun realPath(path: String): String {
        if (path.indexOf('\u200B') < 0 &&
            path.indexOf('\u200C') < 0 &&
            path.indexOf('\u200D') < 0 &&
            path.indexOf('\uFEFF') < 0
        ) {
            return path
        }
        return path
            .replace("\u200B", "")
            .replace("\u200C", "")
            .replace("\u200D", "")
            .replace("\uFEFF", "")
    }

    /** 快速判断：这行值不值得走一次 PackageManager。避免普通文件每行都白查。 */
    fun maybeHasAppIcon(path: String, isDir: Boolean): Boolean {
        val p = realPath(path)
        if (!isDir) return p.endsWith(".apk", ignoreCase = true)
        return p.contains("/Android/data/") ||
            p.contains("/Android/obb/") ||
            p.contains("/Android/media/") ||
            p.startsWith("/data/app/") ||
            p.startsWith("/data/data/") ||
            p.startsWith("/data/user/") ||
            p.startsWith("/data/user_de/")
    }

    /** 阻塞调用：由调用方放到 IO 线程。找不到返回 null，调用方继续画类型图标。 */
    fun load(context: Context, path: String, isDir: Boolean, modified: Long): Bitmap? {
        if (!maybeHasAppIcon(path, isDir)) return null
        val key = if (isDir) "d:$path" else "f:$path:$modified"
        iconCache.get(key)?.let { return it }
        if (missCache.get(key) == true) return null

        val real = realPath(path)
        val bitmap = try {
            if (isDir) loadDirIcon(context, real) else loadApkIcon(context, real)
        } catch (e: Exception) {
            AppLog.w(TAG, "load icon failed: $path: ${e.message}")
            null
        }
        if (bitmap != null) iconCache.put(key, bitmap) else missCache.put(key, true)
        return bitmap
    }

    /**
     * 11.txt 第 4 条：同步看一眼缓存。
     *
     * 目录刚加载时 [prefetch] 已经把图标放进来了；`FileRow` 用这个值当
     * `produceState` 的初值，第一帧就能画出来，不会再「先文件夹、后软件图标」。
     */
    fun peek(path: String, isDir: Boolean, modified: Long): Bitmap? {
        if (!maybeHasAppIcon(path, isDir)) return null
        val key = if (isDir) "d:$path" else "f:$path:$modified"
        return iconCache.get(key)
    }

    /**
     * 预热一个目录里的应用图标。**只在 IO 线程上调**。
     *
     * 扫描目录时顺手把「该有图标」的条目解出来，用户滑到哪一行时缓存已经热了；
     * 普通文件/目录由 [maybeHasAppIcon] 直接挡掉，不会白跑 PackageManager。
     */
    fun prefetch(context: Context, entries: List<FileEntry>, limit: Int = Int.MAX_VALUE) {
        if (limit <= 0) return
        var loaded = 0
        for (entry in entries) {
            if (loaded >= limit) break
            if (VirtualPath.isInArchive(entry.path)) continue
            if (!maybeHasAppIcon(entry.path, entry.isDir)) continue
            load(context, entry.path, entry.isDir, entry.modified)
            loaded++
        }
    }

    private fun loadApkIcon(context: Context, path: String): Bitmap? {
        val pm = context.packageManager
        // 只要 applicationInfo 里的图标资源，不必解析 activities（大 APK 上更省）。
        @Suppress("DEPRECATION")
        val info = pm.getPackageArchiveInfo(path, 0) ?: return null
        val app = info.applicationInfo ?: return null
        // 未安装的 APK 必须显式把 sourceDir 指回文件本身，否则 loadIcon 会去读
        // ApplicationInfo 里那个空路径。
        app.sourceDir = path
        app.publicSourceDir = path
        return app.loadIcon(pm)?.toBitmapSafe()
    }

    private fun loadDirIcon(context: Context, path: String): Bitmap? {
        val pkg = packageNameForPath(path) ?: return null
        val pm = context.packageManager
        @Suppress("DEPRECATION")
        val app = pm.getApplicationInfo(pkg, 0)
        return app.loadIcon(pm)?.toBitmapSafe()
    }

    /**
     * 从目录路径反推包名。只认系统自己的应用目录布局，避免把普通文件夹
     * （恰好叫 `com.foo`）也画成应用。
     */
    fun packageNameForPath(path: String): String? {
        val p = realPath(path).trimEnd('/')
        if (p.isEmpty()) return null

        // 1) 共享存储：/storage/emulated/0/Android/data/<pkg>、obb、media
        for (marker in listOf("/Android/data/", "/Android/obb/", "/Android/media/")) {
            val i = p.indexOf(marker)
            if (i >= 0) {
                return p.substring(i + marker.length).substringBefore('/').ifEmpty { null }
            }
        }

        // 2) 已安装应用的代码目录：用 PackageManager 的 sourceDir 反查，
        //    覆盖 /data/app/~~随机 与 /data/app/~~随机/<pkg>-随机 这种不能靠目录名猜的路径。
        if (p.startsWith("/data/app/")) {
            return appDirMap()[p]
        }

        // 3) 数据目录：/data/data/<pkg>、/data/user/<id>/<pkg>、/data/user_de/<id>/<pkg>
        if (p.startsWith("/data/data/")) {
            return p.removePrefix("/data/data/").substringBefore('/').ifEmpty { null }
        }
        if (p.startsWith("/data/user/") || p.startsWith("/data/user_de/")) {
            val parts = p.split('/')
            // ["", "data", "user", "0", "<pkg>"]
            return parts.getOrNull(4)?.ifEmpty { null }
        }
        return null
    }

    private fun appDirMap(): Map<String, String> {
        val now = System.currentTimeMillis()
        appDirCache?.let { if (now - appDirCacheAt < 60_000L) return it }

        val map = HashMap<String, String>()
        try {
            val context = UinApplication.getAppContext()
            val pm = context.packageManager
            @Suppress("DEPRECATION")
            val apps = pm.getInstalledApplications(0)
            for (app in apps) {
                val pkg = app.packageName ?: continue
                registerAppDir(map, app.sourceDir, pkg)
                registerAppDir(map, app.publicSourceDir, pkg)
                map["/data/data/$pkg"] = pkg
                map["/data/user/0/$pkg"] = pkg
                map["/data/user_de/0/$pkg"] = pkg
            }
        } catch (e: Exception) {
            AppLog.w(TAG, "build app dir map failed: ${e.message}")
        }
        appDirCache = map
        appDirCacheAt = now
        return map
    }

    /**
     * 13.txt 第 2 条：登记应用目录。
     *
     * `/data/app/~~随机/<包名>-随机/base.apk` 的包目录本来就靠 sourceDir 的父级反查；
     * 这里再把 `/data/app/~~随机` 这一级也登记进去。随机目录通常只装一个应用，
     * 装了多个时先到先得，图标只表达「这个目录里是应用」，不追求逐一对应。
     */
    private fun registerAppDir(map: HashMap<String, String>, src: String?, pkg: String) {
        if (src.isNullOrEmpty()) return
        val pkgDir = File(src).parentFile ?: return
        map[pkgDir.absolutePath.trimEnd('/')] = pkg

        val hashDir = pkgDir.parentFile ?: return
        val key = hashDir.absolutePath.trimEnd('/')
        if (key.startsWith("/data/app/") && key != "/data/app" && !map.containsKey(key)) {
            map[key] = pkg
        }
    }

    /**
     * Drawable → Bitmap，并**统一缩到 96px 以内**再进缓存。
     *
     * 自适应图标原图可能是 400+ px，48 张不缩放的 ARGB_8888 会吃掉几十 MB；
     * 列表行只有 20/24dp，96px 在任何密度下都绰绰有余。
     */
    private fun Drawable.toBitmapSafe(): Bitmap? {
        val maxSide = 96
        val iw = intrinsicWidth
        val ih = intrinsicHeight
        val w: Int
        val h: Int
        if (iw > 0 && ih > 0) {
            val scale = minOf(1f, maxSide.toFloat() / maxOf(iw, ih))
            w = maxOf(1, (iw * scale).toInt())
            h = maxOf(1, (ih * scale).toInt())
        } else {
            w = maxSide
            h = maxSide
        }
        return try {
            val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            setBounds(0, 0, w, h)
            draw(canvas)
            out
        } catch (e: Exception) {
            null
        }
    }
}
