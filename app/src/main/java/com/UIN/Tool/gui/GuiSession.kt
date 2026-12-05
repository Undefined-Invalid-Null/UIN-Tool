// gui/GuiSession.kt
package com.UIN.Tool.gui

/** GUI 会话的运行位置。 */
enum class GuiBackendKind {
    /** 内置 proot 容器（assets 里的 Debian，或用户导入的容器） */
    BUILTIN,

    /** 实体 Termux 本机环境（$PREFIX，x11-repo 的包） */
    TERMUX,

    /** 实体 Termux 里的 proot-distro 容器（Debian 包） */
    TERMUX_PROOT,
}

enum class GuiMode { APP, DESKTOP }

sealed interface GuiSessionState {
    data object Idle : GuiSessionState

    data class Preparing(val message: String) : GuiSessionState

    data class Ready(val session: GuiSession) : GuiSessionState

    data class Failed(val message: String, val logTail: String? = null) : GuiSessionState

    data class Exited(val code: Int, val logTail: String? = null) : GuiSessionState
}

data class GuiSession(
    val id: String,
    val mode: GuiMode,
    val backend: GuiBackendKind,
    val port: Int,
    val display: Int,
    val width: Int,
    val height: Int,
    val title: String,
    val command: String,
)

/**
 * 会话里再起一个程序的结果，给查看器做提示。
 *
 * [starting] 为 true 表示已经派发、还在确认有没有立刻退出；
 * [error] 非空表示程序启动失败，内容是输出里的最后几行。
 */
data class GuiAppLaunchState(
    val name: String,
    val starting: Boolean,
    val error: String? = null,
)

/** .desktop 的 Exec 里声明的文件参数类型。 */
enum class GuiFileArgMode {
    /** 没有 %f/%F/%u/%U，程序不能直接接收文件。 */
    NONE,

    /** %f / %F：传本地路径。 */
    PATH,

    /** %u / %U：传 file:// URI。 */
    URI,
}

/** .desktop 里解析出来的一个可启动程序。 */
data class GuiAppEntry(
    val name: String,
    val exec: String,
    val comment: String? = null,
    val desktopFile: String? = null,
    /** 原始 Exec（保留 %f/%u 等占位符），用于带文件启动。 */
    val execTemplate: String = exec,
    /** .desktop 的 MimeType 列表。 */
    val mimeTypes: List<String> = emptyList(),
    /** Exec 里声明的文件参数类型。 */
    val fileArgMode: GuiFileArgMode = GuiFileArgMode.NONE,
) {
    /** 收藏 / 最近使用的稳定键。 */
    val key: String get() = "$name|$exec"

    /**
     * 这个程序是否能接住 [mime]。
     *
     * 只有声明了文件参数（%f/%F/%u/%U）的程序才算「能打开文件」；没有声明的
     * 程序启动后仍需用户自己选文件，不能拿来做默认打开方式。
     * MimeType 留空的程序按通用文件程序处理（例如只写 `%f` 的编辑器）。
     */
    fun acceptsMime(mime: String): Boolean {
        if (fileArgMode == GuiFileArgMode.NONE) return false
        if (mime.isBlank() || mime == "*/*") return true
        if (mimeTypes.isEmpty()) return true
        val m = mime.lowercase()
        return mimeTypes.any { rule ->
            val r = rule.trim().lowercase()
            when {
                r == "*/*" -> true
                r.endsWith("/*") -> m.substringBefore('/') == r.substringBefore('/')
                else -> m == r
            }
        }
    }
}

data class GuiLaunchRequest(
    val mode: GuiMode,
    val title: String,
    val command: String = "",
    val width: Int = 1280,
    val height: Int = 800,
    /** 显式指定后端；null 表示跟随全局后端设置。 */
    val backend: GuiBackendKind? = null,
)
