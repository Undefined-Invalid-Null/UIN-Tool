// gui/GuiDesktopProfile.kt
package com.UIN.Tool.gui

/**
 * 桌面环境方案。
 *
 * [OPENBOX] 是内置的最小窗口管理器，随图形组件一起装好，不额外下载；
 * [XFCE] / [LXDE] 是「完整桌面」，由图形桌面页的安装卡片按需安装。
 */
enum class GuiDesktopProfile(val id: String) {
    OPENBOX("openbox"),
    XFCE("xfce"),
    LXDE("lxde");

    val isFullDesktop: Boolean get() = this != OPENBOX

    companion object {
        fun fromId(id: String?): GuiDesktopProfile =
            fromIdOrNull(id) ?: OPENBOX

        fun fromIdOrNull(id: String?): GuiDesktopProfile? =
            values().firstOrNull { it.id == id }
    }
}
