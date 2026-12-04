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

/** .desktop 里解析出来的一个可启动程序。 */
data class GuiAppEntry(
    val name: String,
    val exec: String,
    val comment: String? = null,
    val desktopFile: String? = null,
)

data class GuiLaunchRequest(
    val mode: GuiMode,
    val title: String,
    val command: String = "",
    val width: Int = 1280,
    val height: Int = 800,
    /** 显式指定后端；null 表示跟随全局后端设置。 */
    val backend: GuiBackendKind? = null,
)
