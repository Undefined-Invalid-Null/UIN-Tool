// gui/vnc/Keysym.kt
package com.UIN.Tool.gui.vnc

/**
 * X11 keysym 常量与 Unicode 转换。
 *
 * 规则（X11 协议）：
 * - Latin-1 可打印区（0x20-0x7E、0xA0-0xFF）keysym 就是码点本身；
 * - 其它字符用 0x01000000 | 码点（Unicode keysym），x11vnc 会临时映射一个空闲
 *   keycode 后注入，中文、emoji 都走这条路；
 * - 编辑键 / 方向键 / 修饰键用固定的 0xFFxx 段。
 */
object Keysym {

    const val BACKSPACE = 0xFF08
    const val TAB = 0xFF09
    const val RETURN = 0xFF0D
    const val ESCAPE = 0xFF1B
    const val DELETE = 0xFFFF
    const val HOME = 0xFF50
    const val LEFT = 0xFF51
    const val UP = 0xFF52
    const val RIGHT = 0xFF53
    const val DOWN = 0xFF54
    const val PAGE_UP = 0xFF55
    const val PAGE_DOWN = 0xFF56
    const val END = 0xFF57
    const val INSERT = 0xFF63
    const val MENU = 0xFF67
    const val PAUSE = 0xFF13
    const val PRINT = 0xFF61
    const val SCROLL_LOCK = 0xFF14
    const val CAPS_LOCK = 0xFFE5
    const val SHIFT_L = 0xFFE1
    const val CONTROL_L = 0xFFE3
    const val ALT_L = 0xFFE9
    const val SUPER_L = 0xFFEB

    /** F1 = 0xFFBE ... F12 = 0xFFC9 */
    fun f(n: Int): Int = 0xFFBE + (n - 1).coerceIn(0, 11)

    fun fromCodePoint(codePoint: Int): Int = when {
        codePoint == 0x0A || codePoint == 0x0D -> RETURN
        codePoint == 0x09 -> TAB
        codePoint == 0x08 -> BACKSPACE
        codePoint == 0x1B -> ESCAPE
        codePoint == 0x7F -> DELETE
        codePoint in 0x20..0x7E -> codePoint
        codePoint in 0xA0..0xFF -> codePoint
        else -> 0x01000000 or codePoint
    }
}
