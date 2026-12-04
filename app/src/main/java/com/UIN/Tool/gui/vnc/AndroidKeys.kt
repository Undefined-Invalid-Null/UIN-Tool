// gui/vnc/AndroidKeys.kt
package com.UIN.Tool.gui.vnc

import android.view.KeyEvent

/**
 * Android KeyEvent → X11 keysym。
 *
 * 硬键盘的字母/数字键在部分输入设备上 unicodeChar 为 0，这里按 keyCode
 * 兜底；中文等非 Latin-1 字符由 IME 直接提交码点，走 [Keysym.fromCodePoint]。
 */
object AndroidKeys {

    fun keysymFor(event: KeyEvent): Int? {
        val unicode = event.getUnicodeChar(event.metaState)
        special(event.keyCode)?.let { return it }
        if (unicode != 0) return Keysym.fromCodePoint(unicode)
        return fallbackChar(event.keyCode, event.isShiftPressed)
    }

    private fun special(keyCode: Int): Int? = when (keyCode) {
        KeyEvent.KEYCODE_DEL -> Keysym.BACKSPACE
        KeyEvent.KEYCODE_FORWARD_DEL -> Keysym.DELETE
        KeyEvent.KEYCODE_TAB -> Keysym.TAB
        KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> Keysym.RETURN
        KeyEvent.KEYCODE_ESCAPE -> Keysym.ESCAPE
        KeyEvent.KEYCODE_MOVE_HOME, KeyEvent.KEYCODE_HOME -> Keysym.HOME
        KeyEvent.KEYCODE_MOVE_END -> Keysym.END
        KeyEvent.KEYCODE_DPAD_LEFT -> Keysym.LEFT
        KeyEvent.KEYCODE_DPAD_UP -> Keysym.UP
        KeyEvent.KEYCODE_DPAD_RIGHT -> Keysym.RIGHT
        KeyEvent.KEYCODE_DPAD_DOWN -> Keysym.DOWN
        KeyEvent.KEYCODE_PAGE_UP -> Keysym.PAGE_UP
        KeyEvent.KEYCODE_PAGE_DOWN -> Keysym.PAGE_DOWN
        KeyEvent.KEYCODE_INSERT -> Keysym.INSERT
        KeyEvent.KEYCODE_MENU -> Keysym.MENU
        KeyEvent.KEYCODE_CAPS_LOCK -> Keysym.CAPS_LOCK
        KeyEvent.KEYCODE_SCROLL_LOCK -> Keysym.SCROLL_LOCK
        KeyEvent.KEYCODE_SYSRQ -> Keysym.PRINT
        KeyEvent.KEYCODE_BREAK -> Keysym.PAUSE
        KeyEvent.KEYCODE_F1 -> Keysym.f(1)
        KeyEvent.KEYCODE_F2 -> Keysym.f(2)
        KeyEvent.KEYCODE_F3 -> Keysym.f(3)
        KeyEvent.KEYCODE_F4 -> Keysym.f(4)
        KeyEvent.KEYCODE_F5 -> Keysym.f(5)
        KeyEvent.KEYCODE_F6 -> Keysym.f(6)
        KeyEvent.KEYCODE_F7 -> Keysym.f(7)
        KeyEvent.KEYCODE_F8 -> Keysym.f(8)
        KeyEvent.KEYCODE_F9 -> Keysym.f(9)
        KeyEvent.KEYCODE_F10 -> Keysym.f(10)
        KeyEvent.KEYCODE_F11 -> Keysym.f(11)
        KeyEvent.KEYCODE_F12 -> Keysym.f(12)
        KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_CTRL_RIGHT -> Keysym.CONTROL_L
        KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT -> Keysym.SHIFT_L
        KeyEvent.KEYCODE_ALT_LEFT, KeyEvent.KEYCODE_ALT_RIGHT -> Keysym.ALT_L
        KeyEvent.KEYCODE_META_LEFT, KeyEvent.KEYCODE_META_RIGHT -> Keysym.SUPER_L
        else -> null
    }

    private fun fallbackChar(keyCode: Int, shift: Boolean): Int? = when {
        keyCode in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_Z -> {
            val base = 'a'.code + (keyCode - KeyEvent.KEYCODE_A)
            if (shift) base - 32 else base
        }
        keyCode in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> {
            '0'.code + (keyCode - KeyEvent.KEYCODE_0)
        }
        keyCode == KeyEvent.KEYCODE_SPACE -> ' '.code
        else -> null
    }
}
