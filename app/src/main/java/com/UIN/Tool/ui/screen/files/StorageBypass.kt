// app/src/main/java/com/UIN/Tool/ui/screen/files/StorageBypass.kt
package com.UIN.Tool.ui.screen.files

import java.io.File

/**
 * 9.txt 第 7 条：绕过 Android 11+ 对 `Android/data` / `Android/obb` 的路径拦截。
 *
 * 实测（本机 `/sdcard`）：
 * - `/sdcard/Android/data/bin.mt.plus` 直接 `list` → EACCES；
 * - `/sdcard/Android/\u200Bdata/bin.mt.plus` 可以正常列出、读写。
 *
 * 系统 FUSE 的拦截按路径字面量匹配 `Android/data`，而底层文件系统在解析路径时
 * 会忽略零宽字符（ZWSP），于是同一个目录换一个「看起来一样」的写法就能通过。
 * MT / NP / MixPlorer 这类文件管理器正是直接走这条路径，不需要 SAF。
 *
 * 这里只负责**路径改写**：进入受限目录时把 `data` / `obb` 前插入一个 ZWSP，
 * 之后所有 `File` 操作都自然落在真实目录上；界面显示时再把 ZWSP 去掉。
 *
 * 注意：这条只对 FUSE 上的 `Android/data`、`Android/obb` 有效。
 * `/data`、`/data/app` 走的是 f2fs + SELinux，零宽字符不会让策略放行 ——
 * 那类目录由 [SystemTree] 用已知绝对路径「拼树」。
 */
object StorageBypass {

    private const val ZWSP = "\u200B"

    /** 是否是 Android/data 或 Android/obb 及其子路径（普通写法）。 */
    fun isRestricted(path: String): Boolean {
        val p = path.replace('\\', '/')
        return RESTRICTED.containsMatchIn(p)
    }

    /**
     * 把普通路径改写成可访问的 IO 路径。
     *
     * 已经是 ZWSP 写法的路径原样返回，避免重复插入。
     */
    fun toIoPath(path: String): String {
        val p = path.replace('\\', '/')
        if (!isRestricted(p)) return path
        return RESTRICTED.replace(p) { match ->
            // 保留原始大小写：路径在 Linux 上区分大小写，重建成 /Android/data 会指错目录。
            val value = match.value
            val slash = value.lastIndexOf('/')
            value.substring(0, slash + 1) + ZWSP + value.substring(slash + 1)
        }
    }

    /** 界面展示用：去掉不可见的 ZWSP。 */
    fun toDisplayPath(path: String): String = path.replace(ZWSP, "")

    /** 受限路径 → 可访问的 [File]；普通路径原样返回。 */
    fun file(path: String): File = File(toIoPath(path))

    /** 受限父目录 + 子项 → 可访问的 [File]。 */
    fun file(parent: File, child: String): File = File(toIoPath(parent.path), child)

    private val RESTRICTED = Regex("(?i)/Android/(data|obb)(?=/|$)")
}
