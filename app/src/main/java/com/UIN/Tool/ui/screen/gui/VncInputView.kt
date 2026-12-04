// ui/screen/gui/VncInputView.kt
package com.UIN.Tool.ui.screen.gui

import android.content.Context
import android.text.InputType
import android.view.KeyEvent
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.widget.EditText

/**
 * 只用来承接输入法的隐藏 EditText。
 *
 * 输入法上屏的文本不会进入这个控件（[commitText] 不调用 super），而是直接
 * 转成 RFB KeyEvent 发给远端，因此不会出现本地输入框和远端不同步的问题。
 */
class VncInputView(context: Context) : EditText(context) {

    var onText: ((String) -> Unit)? = null
    var onBackspace: (() -> Unit)? = null
    var onEnter: (() -> Unit)? = null
    var onKey: ((KeyEvent) -> Boolean)? = null

    init {
        background = null
        isCursorVisible = false
        setTextColor(0x00000000)
        setHintTextColor(0x00000000)
        inputType = InputType.TYPE_CLASS_TEXT or
            InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS or
            InputType.TYPE_TEXT_FLAG_MULTI_LINE
        imeOptions = EditorInfo.IME_FLAG_NO_EXTRACT_UI or EditorInfo.IME_FLAG_NO_FULLSCREEN
        isSingleLine = false
    }

    override fun onCheckIsTextEditor(): Boolean = true

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean =
        onKey?.invoke(event) ?: super.onKeyDown(keyCode, event)

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean =
        onKey?.invoke(event) ?: super.onKeyUp(keyCode, event)

    override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection {
        outAttrs.inputType = inputType
        outAttrs.imeOptions = imeOptions
        val target = this
        return object : BaseInputConnection(target, false) {

            override fun commitText(text: CharSequence?, newCursorPosition: Int): Boolean {
                val value = text?.toString().orEmpty()
                if (value.isNotEmpty()) onText?.invoke(value)
                return true
            }

            override fun setComposingText(text: CharSequence?, newCursorPosition: Int): Boolean {
                // 组词阶段不发送，等 commitText 上屏；否则拼音字母会一个个打进远端
                return true
            }

            override fun finishComposingText(): Boolean = true

            override fun deleteSurroundingText(beforeLength: Int, afterLength: Int): Boolean {
                repeat(beforeLength) { onBackspace?.invoke() }
                return true
            }

            override fun deleteSurroundingTextInCodePoints(beforeLength: Int, afterLength: Int): Boolean {
                repeat(beforeLength) { onBackspace?.invoke() }
                return true
            }

            override fun sendKeyEvent(event: KeyEvent): Boolean {
                if (event.action == KeyEvent.ACTION_DOWN) {
                    when (event.keyCode) {
                        KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> onEnter?.invoke()
                        KeyEvent.KEYCODE_DEL -> onBackspace?.invoke()
                        else -> return false
                    }
                }
                return true
            }
        }
    }
}
