package com.UIN.Tool.terminal

import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.widget.LinearLayout
import kotlin.math.abs

/**
 * 终端底部按键条容器：观察横向滑动并回调，普通点按仍交给子按键处理。
 *
 * 向左滑展开输入框，向右滑收起。只有横向位移明显大于纵向且超过阈值时才拦截，
 * 拦截后子按键会收到 ACTION_CANCEL，不会在滑动结束时顺手补一次点击。
 */
class SwipeRevealLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {

    var onSwipeRight: (() -> Unit)? = null
    var onSwipeLeft: (() -> Unit)? = null

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f
    private var tracking = false
    private var fired = false

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> trackDown(ev)
            MotionEvent.ACTION_MOVE -> return detectSwipe(ev)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> tracking = false
        }
        return false
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> trackDown(ev)
            MotionEvent.ACTION_MOVE -> detectSwipe(ev)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> tracking = false
        }
        // 没有子按键接下这次触摸时（例如落在按键之间的空隙），由容器自己消费。
        return true
    }

    private fun trackDown(ev: MotionEvent) {
        downX = ev.x
        downY = ev.y
        tracking = true
        fired = false
    }

    /** 达到横向滑动阈值时触发一次回调并拦截本次事件；返回是否应拦截。 */
    private fun detectSwipe(ev: MotionEvent): Boolean {
        if (!tracking) return false
        if (fired) return true
        val dx = ev.x - downX
        val dy = ev.y - downY
        if (abs(dx) > touchSlop * 1.5f && abs(dx) > abs(dy) * 1.4f) {
            fired = true
            if (dx > 0f) onSwipeRight?.invoke() else onSwipeLeft?.invoke()
            return true
        }
        return false
    }
}
