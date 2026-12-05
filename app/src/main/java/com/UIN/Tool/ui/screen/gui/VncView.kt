// ui/screen/gui/VncView.kt
package com.UIN.Tool.ui.screen.gui

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 查看器的视图变换状态。
 *
 * 把「适配基准」和「用户缩放」拆开：窗口尺寸变化（旋转、分屏、输入法）只重算
 * 基准比例，不会把用户已经调好的缩放清掉；横屏/竖屏各自记住一份缩放与中心。
 */
class VncViewportState {

    var zoom by mutableFloatStateOf(1f)
        internal set

    /** 相对「居中位置」的平移量（屏幕像素）。 */
    var pan by mutableStateOf(Offset.Zero)
        internal set

    var fitScale by mutableFloatStateOf(1f)
        internal set

    var viewSize by mutableStateOf(IntSize.Zero)
        internal set

    var remoteSize by mutableStateOf(IntSize.Zero)
        internal set

    /** 用户是否手动缩放/平移过；没动过时远端改分辨率才自动重新适配。 */
    var userAdjusted by mutableStateOf(false)
        internal set

    val scale: Float get() = fitScale * zoom
    val zoomPercent: Int get() = (zoom * 100f).roundToInt()

    private val baseOffset: Offset
        get() = Offset(
            (viewSize.width - remoteSize.width * scale) / 2f,
            (viewSize.height - remoteSize.height * scale) / 2f
        )

    val offset: Offset get() = baseOffset + pan

    fun resetToFit() {
        zoom = 1f
        pan = Offset.Zero
        userAdjusted = false
    }

    /** 1:1 像素显示（需要的话会缩到比适配更小）。 */
    fun actualSize() {
        if (fitScale <= 0f) return
        zoom = (1f / fitScale).coerceIn(MIN_ZOOM, MAX_ZOOM)
        pan = Offset.Zero
        userAdjusted = true
    }

    fun zoomBy(factor: Float) {
        if (viewSize.width <= 0 || remoteSize.width <= 0) return
        applyZoom(
            (zoom * factor).coerceIn(MIN_ZOOM, MAX_ZOOM),
            Offset(viewSize.width / 2f, viewSize.height / 2f)
        )
    }

    fun applyZoom(newZoom: Float, focalScreen: Offset) {
        if (viewSize.width <= 0 || remoteSize.width <= 0) return
        val oldScale = scale
        if (oldScale <= 0f) return
        val remote = (focalScreen - offset) / oldScale
        zoom = newZoom.coerceIn(MIN_ZOOM, MAX_ZOOM)
        val newScale = scale
        val newBase = Offset(
            (viewSize.width - remoteSize.width * newScale) / 2f,
            (viewSize.height - remoteSize.height * newScale) / 2f
        )
        pan = focalScreen - remote * newScale - newBase
        clampPan()
        userAdjusted = true
    }

    fun panBy(delta: Offset) {
        pan += delta
        clampPan()
        userAdjusted = true
    }

    fun clampPan() {
        val s = scale
        if (s <= 0f) return
        val overflowX = remoteSize.width * s - viewSize.width
        val overflowY = remoteSize.height * s - viewSize.height
        // 未放大（画面比视口小）时，按「适配」会把平移锁死为 0：窗口停在远端画面
        // 边缘时只能看不能挪。这里始终保留一段额外平移量，并把「画面边缘」和
        // 「固定留白」取较大值：跨越适配比例时不会从自由平移突然锁死，也不会
        // 因为画面刚超出视口就跳一下；放大到很大后仍以画面边缘为主，不会把内容拖丢。
        val maxX = maxOf(
            overflowX.coerceAtLeast(0f) / 2f,
            viewSize.width * FREE_PAN_FRACTION
        )
        val maxY = maxOf(
            overflowY.coerceAtLeast(0f) / 2f,
            viewSize.height * FREE_PAN_FRACTION
        )
        pan = Offset(
            pan.x.coerceIn(-maxX, maxX),
            pan.y.coerceIn(-maxY, maxY)
        )
    }

    /** 屏幕坐标 → 远端坐标；落在画面外返回 null。 */
    fun toRemoteOrNull(position: Offset): IntArray? {
        if (remoteSize.width <= 0 || remoteSize.height <= 0) return null
        val s = scale
        if (s <= 0f) return null
        val o = offset
        val x = (position.x - o.x) / s
        val y = (position.y - o.y) / s
        if (x < 0f || y < 0f || x >= remoteSize.width || y >= remoteSize.height) return null
        return intArrayOf(x.toInt(), y.toInt())
    }

    /** 屏幕坐标 → 远端坐标，超出画面时夹到最近的边缘。 */
    fun toRemoteClamped(position: Offset): IntArray {
        if (remoteSize.width <= 0 || remoteSize.height <= 0) return intArrayOf(0, 0)
        val s = scale
        if (s <= 0f) return intArrayOf(0, 0)
        val o = offset
        val x = ((position.x - o.x) / s).roundToInt()
        val y = ((position.y - o.y) / s).roundToInt()
        return intArrayOf(
            x.coerceIn(0, remoteSize.width - 1),
            y.coerceIn(0, remoteSize.height - 1)
        )
    }

    /** 远端坐标 → 屏幕坐标（触摸板光标绘制用）。 */
    fun toScreen(remoteX: Float, remoteY: Float): Offset {
        val s = scale
        val o = offset
        return Offset(o.x + remoteX * s, o.y + remoteY * s)
    }

    private fun remoteCenter(): Offset {
        val s = scale
        if (s <= 0f) return Offset.Zero
        val o = offset
        return Offset(
            (viewSize.width / 2f - o.x) / s,
            (viewSize.height / 2f - o.y) / s
        )
    }

    private fun centerOn(remote: Offset) {
        val s = scale
        if (s <= 0f) return
        val target = Offset(viewSize.width / 2f, viewSize.height / 2f)
        pan = target - remote * s - baseOffset
    }

    internal fun onViewportChanged(
        newSize: IntSize,
        remoteW: Int,
        remoteH: Int,
        orientationMemory: MutableMap<Boolean, SavedView>,
    ) {
        if (newSize.width <= 0 || newSize.height <= 0 || remoteW <= 0 || remoteH <= 0) return
        val hadView = viewSize.width > 0 && remoteSize.width > 0
        val oldOrientation = viewSize.width > viewSize.height
        val newOrientation = newSize.width > newSize.height
        val oldCenter = if (hadView) remoteCenter() else null
        val remoteChanged = remoteSize.width != remoteW || remoteSize.height != remoteH

        if (hadView && oldOrientation != newOrientation) {
            orientationMemory[oldOrientation] = SavedView(zoom, remoteCenter())
        }

        viewSize = newSize
        remoteSize = IntSize(remoteW, remoteH)
        fitScale = min(
            newSize.width.toFloat() / remoteW,
            newSize.height.toFloat() / remoteH
        ).coerceAtLeast(0.01f)

        val saved = if (oldOrientation != newOrientation) orientationMemory[newOrientation] else null
        when {
            !hadView -> {
                zoom = 1f
                pan = Offset.Zero
                userAdjusted = false
            }
            remoteChanged && !userAdjusted -> {
                zoom = 1f
                pan = Offset.Zero
            }
            saved != null -> {
                zoom = saved.zoom.coerceIn(MIN_ZOOM, MAX_ZOOM)
                centerOn(saved.center)
                userAdjusted = true
            }
            oldCenter != null -> centerOn(oldCenter)
        }
        clampPan()
    }

    internal data class SavedView(val zoom: Float, val center: Offset)

    private companion object {
        const val MIN_ZOOM = 0.25f
        const val MAX_ZOOM = 16f
        /** 适配比例下允许的额外平移量（相对视口尺寸），用来把画面挪到舒服的位置。 */
        const val FREE_PAN_FRACTION = 0.45f
    }
}

/**
 * 远端画面 + 手势。
 *
 * 触屏模式：
 * - 轻点 = 左键单击；拖动 = 按住左键移动（[rightClickMode] 打开时改为右键）
 * - 长按 = 右键单击（带震动）
 * - 双指轻点 = 右键单击
 * - 双指捏合 = 本地缩放；双指拖动 = 1:1 时滚轮，放大后平移画面
 * - 画面黑边不发送点击，只把指针移到最近的边缘
 *
 * 触摸板模式（[trackpadMode]）：
 * - 单指移动 = 移动指针（相对位移 + 轻微加速），不按键
 * - 单指轻点 = 指针处左键；长按 = 右键；长按后移动 = 按住左键拖拽
 * - 双指拖动 = 滚轮；三指拖动 = 平移画面；捏合 = 本地缩放
 * - 指针靠近可视区边缘时自动平移视图，缩放/旋转后仍指向同一远端像素
 */
@Composable
fun VncView(
    connection: VncConnection,
    modifier: Modifier = Modifier,
    rightClickMode: Boolean = false,
    trackpadMode: Boolean = false,
    viewport: VncViewportState = remember { VncViewportState() },
    onInteraction: () -> Unit = {},
) {
    var viewSize by remember { mutableStateOf(IntSize.Zero) }
    var cursor by remember { mutableStateOf<Offset?>(null) }
    // 触摸板光标：远端像素坐标，与视图缩放无关，旋转/缩放后仍指向同一像素。
    var pointerRemote by remember { mutableStateOf<Offset?>(null) }
    val rightMode = rememberUpdatedState(rightClickMode)
    val viewportRef = rememberUpdatedState(viewport)
    val interaction = rememberUpdatedState(onInteraction)
    val haptics = LocalHapticFeedback.current
    // 触摸板指针按物理速度分段加减速，需要把 px 换算成 mm。
    val density = LocalDensity.current.density
    val pxPerMm = density * 160f / 25.4f
    val orientationMemory = remember { mutableMapOf<Boolean, VncViewportState.SavedView>() }

    LaunchedEffect(connection.imageBitmap, viewSize) {
        val img = connection.imageBitmap ?: return@LaunchedEffect
        if (viewSize.width <= 0 || viewSize.height <= 0) return@LaunchedEffect
        viewport.onViewportChanged(viewSize, img.width, img.height, orientationMemory)
    }

    // 远端分辨率变化 / 首次拿到画面：把触摸板光标放到画面中心并夹在画面内。
    LaunchedEffect(viewport.remoteSize) {
        val size = viewport.remoteSize
        if (size.width <= 0 || size.height <= 0) return@LaunchedEffect
        val p = pointerRemote ?: Offset(size.width / 2f, size.height / 2f)
        pointerRemote = Offset(
            p.x.coerceIn(0f, size.width - 1f),
            p.y.coerceIn(0f, size.height - 1f)
        )
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { viewSize = it }
            .pointerInput(connection, trackpadMode, density) {
                val touchSlop = viewConfiguration.touchSlop
                // 轻点容错比系统 slop 稍大：手指轻微抖动仍算点击，而不是误拖窗口。
                val gestureSlop = touchSlop * 1.25f
                // 双指轻点比单指更容易抖：用更大的容错，避免一碰就判成滚动。
                val twoFingerTapSlop = gestureSlop * 2f
                val longPressMs = viewConfiguration.longPressTimeoutMillis.toLong()
                    .coerceIn(400L, 700L)
                val doubleTapMs = viewConfiguration.doubleTapTimeoutMillis.toLong()
                    .coerceIn(200L, 400L)

                fun pointerAt(x: Int, y: Int, buttons: Int) {
                    connection.client.sendPointer(x, y, buttons)
                }

                if (trackpadMode) {
                    // 跨手势保存上一次轻点，用来识别「双击后按住拖动」。
                    var lastTapDownAt = 0L
                    var lastTapScreen = Offset.Zero
                    awaitEachGesture {
                        val first = awaitFirstDown(requireUnconsumed = false)
                        first.consume()
                        interaction.value()
                        val vp = viewportRef.value
                        val right = rightMode.value
                        // 300ms 内的第二次轻点：按住移动进入左键拖拽，直接抬手则是双击。
                        val secondTap = lastTapDownAt > 0L &&
                            first.uptimeMillis - lastTapDownAt <= doubleTapMs &&
                            (first.position - lastTapScreen).getDistance() <= gestureSlop * 2f
                        val w = vp.remoteSize.width
                        val h = vp.remoteSize.height
                        if (w <= 0 || h <= 0) return@awaitEachGesture

                        var p = pointerRemote ?: Offset(w / 2f, h / 2f)
                        p = Offset(p.x.coerceIn(0f, w - 1f), p.y.coerceIn(0f, h - 1f))
                        pointerRemote = p
                        // 先同步一次指针位置，远端光标不会停在旧位置。
                        pointerAt(p.x.roundToInt(), p.y.roundToInt(), 0)

                        // 指针贴近可视区边缘时平移视图，把它带回舒适区。
                        fun ensureVisible() {
                            if (vp.scale <= vp.fitScale * 1.02f) return
                            // 用 viewport 自己的尺寸：旋转/分屏后 composition 里的
                            // viewSize 可能还是旧的，会让边缘自动平移算错。
                            val vw = vp.viewSize.width
                            val vh = vp.viewSize.height
                            if (vw <= 0 || vh <= 0) return
                            val screen = vp.toScreen(p.x, p.y)
                            val margin = 48f
                            var dx = 0f
                            var dy = 0f
                            if (screen.x < margin) dx = margin - screen.x
                            if (screen.x > vw - margin) dx = vw - margin - screen.x
                            if (screen.y < margin) dy = margin - screen.y
                            if (screen.y > vh - margin) dy = vh - margin - screen.y
                            if (dx != 0f || dy != 0f) vp.panBy(Offset(dx, dy))
                        }

                        // 指针速度（mm/s，带平滑）：慢速降速便于精细定位，快速再加速。
                        var speedMmS = 0f
                        var lastMoveAt = 0L

                        fun moveBy(
                            screenDelta: Offset,
                            buttons: Int = 0,
                            precise: Boolean = false,
                            eventTime: Long = SystemClock.uptimeMillis(),
                        ) {
                            if (screenDelta == Offset.Zero) return
                            // 用指针事件自己的时间戳估算速度。同一批事件可能带相同的
                            // 时间戳：此时沿用上一次速度，不要用 0ms 算出无穷大。
                            var dt = if (lastMoveAt == 0L) 16L else eventTime - lastMoveAt
                            if (dt > 100L) {
                                // 手停了一会儿再动：重置基准，避免按旧速度突然加速。
                                speedMmS = 0f
                                dt = 16L
                            }
                            if (dt > 0L) {
                                val instant = (screenDelta.getDistance() / dt * 1000f / pxPerMm)
                                    .coerceIn(0f, 3000f)
                                speedMmS = if (speedMmS <= 0f) instant
                                else speedMmS * 0.7f + instant * 0.3f
                                lastMoveAt = eventTime
                            }
                            // 拖拽（窗口标题栏 / 滚动条）保持 1:1，避免加速甩过头。
                            val gain = if (precise) 1f else pointerGain(speedMmS, vp.zoom)
                            val next = p + screenDelta * gain / vp.scale
                            p = Offset(next.x.coerceIn(0f, w - 1f), next.y.coerceIn(0f, h - 1f))
                            pointerRemote = p
                            pointerAt(p.x.roundToInt(), p.y.roundToInt(), buttons)
                            ensureVisible()
                        }

                        fun click(button: Int) {
                            // 按下/抬起之间留一帧，远端才不会把快速点击吞掉。
                            connection.client.sendClick(
                                p.x.roundToInt(),
                                p.y.roundToInt(),
                                button
                            )
                        }

                        fun wheelAt(up: Boolean) {
                            pointerAt(p.x.roundToInt(), p.y.roundToInt(), if (up) 8 else 16)
                            pointerAt(p.x.roundToInt(), p.y.roundToInt(), 0)
                        }

                        fun wheelAtH(right: Boolean) {
                            pointerAt(p.x.roundToInt(), p.y.roundToInt(), if (right) 64 else 32)
                            pointerAt(p.x.roundToInt(), p.y.roundToInt(), 0)
                        }

                        var lastPos = first.position
                        var moved = false
                        var twoFinger = false
                        var suppressSingle = false
                        var longPressFired = false
                        var gestureMode = 0 // 0=待定 1=移动过 2=多指 3=长按后
                        var intent = 0 // 0=未定 1=缩放 2=滚动 3=平移视图
                        var lastCentroid = Offset.Zero
                        var lastDistance = 0f
                        var startCentroid = Offset.Zero
                        var startDistance = 0f
                        var wheelAccum = 0f
                        var wheelAccumX = 0f
                        var twoFingerDownAt = 0L
                        var twoFingerTapCandidate = false
                        var tapFingerCount = 2
                        var lastFingerCount = 1
                        var dragPressed = false
                        val downAt = first.uptimeMillis

                        fun pressDrag() {
                            if (!dragPressed) {
                                pointerAt(p.x.roundToInt(), p.y.roundToInt(), if (right) 4 else 1)
                                dragPressed = true
                            }
                        }

                        fun releaseDrag() {
                            if (dragPressed) {
                                pointerAt(p.x.roundToInt(), p.y.roundToInt(), 0)
                                dragPressed = false
                            }
                        }

                        try {
                            while (true) {
                                val now = SystemClock.uptimeMillis()
                                val waitLongPress = gestureMode == 0 && !longPressFired &&
                                    !twoFinger && !secondTap
                                val event = if (waitLongPress) {
                                    val remaining = (longPressMs - (now - downAt)).coerceAtLeast(1L)
                                    withTimeoutOrNull(remaining) { awaitPointerEvent() }
                                } else {
                                    awaitPointerEvent()
                                }

                                if (event == null) {
                                    // 停住不动：约 500ms 后震动并进入「长按后」状态。
                                    // 之后移动＝按住左键拖拽，直接抬手＝右键单击。
                                    longPressFired = true
                                    gestureMode = 3
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    continue
                                }

                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.isEmpty()) {
                                    val upAt = event.changes.firstOrNull()?.uptimeMillis ?: now
                                    when {
                                        // 长按后没拖动：抬手＝右键单击；拖动过就只收尾。
                                        gestureMode == 3 -> {
                                            if (dragPressed) releaseDrag() else click(4)
                                        }
                                        gestureMode == 0 && !moved && !twoFinger -> {
                                            // 第一次轻点立即单击；300ms 内的第二次轻点抬手就是双击。
                                            click(if (right) 4 else 1)
                                            lastTapDownAt = downAt
                                            lastTapScreen = first.position
                                        }
                                    }
                                    if (twoFinger && twoFingerTapCandidate && intent == 0) {
                                        if (upAt - twoFingerDownAt <= TAP_TIMEOUT_MS) {
                                            click(if (tapFingerCount >= 3) 2 else 4)
                                        }
                                    }
                                    releaseDrag()
                                    break
                                }

                                if (pressed.size >= 2) {
                                    if (!twoFinger) {
                                        twoFinger = true
                                        twoFingerTapCandidate = true
                                        twoFingerDownAt = pressed.maxOf { it.uptimeMillis }
                                        tapFingerCount = pressed.size
                                        lastFingerCount = pressed.size
                                        releaseDrag()
                                        lastCentroid = centroid(pressed)
                                        lastDistance = spread(pressed)
                                        startCentroid = lastCentroid
                                        startDistance = lastDistance
                                        gestureMode = 2
                                    } else {
                                        val center = centroid(pressed)
                                        val distance = spread(pressed)
                                        val dCenter = center - lastCentroid
                                        if (pressed.size != lastFingerCount) {
                                            // 手指数量变化（2→3、3→4 或抬起一根）会让质心
                                            // 跳一下：跳过这一帧并重置基准，画面不会抖。
                                            lastFingerCount = pressed.size
                                            lastCentroid = center
                                            lastDistance = distance
                                            startCentroid = center
                                            startDistance = distance
                                            // 记录本次手势最多用了几根手指：抬手时
                                            // 两指＝右键、三指＝中键。
                                            tapFingerCount = maxOf(tapFingerCount, pressed.size)
                                            event.changes.forEach { it.consume() }
                                            continue
                                        }
                                        if (intent == 0) {
                                            // 用「从两指落下起的累计位移」判断意图，
                                            // 比单帧位移稳定：慢速捏合不会被一帧抖动判成滚动。
                                            intent = twoFingerIntent(
                                                startCentroid,
                                                startDistance,
                                                center,
                                                distance,
                                                pressed.size,
                                                twoFingerTapSlop
                                            )
                                            if (intent != 0) twoFingerTapCandidate = false
                                        }
                                        when (intent) {
                                            1 -> if (lastDistance > 24f && distance > 24f) {
                                                // 两指几乎重合时分母极小，一帧就能把画面放大几十倍；
                                                // 把单帧比例限制在 0.7–1.4，跨过意图阈值时也不会突变。
                                                val ratio = (distance / lastDistance)
                                                    .coerceIn(0.7f, 1.4f)
                                                vp.applyZoom(
                                                    (vp.zoom * ratio).coerceIn(0.25f, 16f),
                                                    center
                                                )
                                            }
                                            2 -> {
                                                wheelAccum += dCenter.y
                                                while (wheelAccum >= WHEEL_STEP) {
                                                    wheelAt(up = false)
                                                    wheelAccum -= WHEEL_STEP
                                                }
                                                while (wheelAccum <= -WHEEL_STEP) {
                                                    wheelAt(up = true)
                                                    wheelAccum += WHEEL_STEP
                                                }
                                                // 双指左右滑：远端支持时走横向滚轮（按钮 6/7）。
                                                wheelAccumX += dCenter.x
                                                while (wheelAccumX >= WHEEL_STEP) {
                                                    wheelAtH(right = true)
                                                    wheelAccumX -= WHEEL_STEP
                                                }
                                                while (wheelAccumX <= -WHEEL_STEP) {
                                                    wheelAtH(right = false)
                                                    wheelAccumX += WHEEL_STEP
                                                }
                                            }
                                            3 -> vp.panBy(dCenter)
                                        }
                                        lastCentroid = center
                                        lastDistance = distance
                                        event.changes.forEach { it.consume() }
                                    }
                                } else {
                                    val change = pressed.first()
                                    if (twoFinger) {
                                        // 多指结束还剩一根：只更新起点，不按键、不点击。
                                        suppressSingle = true
                                        // 手指数量归零，下次多指落下时重新取基准。
                                        lastFingerCount = 1
                                        lastPos = change.position
                                    } else if (suppressSingle) {
                                        val d = change.position - lastPos
                                        lastPos = change.position
                                        moveBy(d, eventTime = change.uptimeMillis)
                                    } else {
                                        val d = change.position - lastPos
                                        val distanceFromDown =
                                            (change.position - first.position).getDistance()
                                        if (secondTap) {
                                            // 第二次轻点：按住移动才进入拖拽；不动就等抬手算双击。
                                            if (!dragPressed) {
                                                if (distanceFromDown > gestureSlop) {
                                                    moved = true
                                                    gestureMode = 4
                                                    // 已经变成拖拽，不能再被下一次轻点当成「双击的第二下」。
                                                    lastTapDownAt = 0L
                                                    pressDrag()
                                                    moveBy(
                                                        change.position - first.position,
                                                        if (right) 4 else 1,
                                                        precise = true,
                                                        eventTime = change.uptimeMillis
                                                    )
                                                }
                                            } else {
                                                moveBy(
                                                    d,
                                                    if (right) 4 else 1,
                                                    precise = true,
                                                    eventTime = change.uptimeMillis
                                                )
                                            }
                                            lastPos = change.position
                                        } else if (gestureMode == 3) {
                                            // 长按后（已震动）再移动：变成「按住并拖动」，
                                            // 用来拖窗口标题栏 / 滚动条。
                                            if (!dragPressed) {
                                                if (distanceFromDown > gestureSlop) {
                                                    moved = true
                                                    pressDrag()
                                                    moveBy(
                                                        d,
                                                        if (right) 4 else 1,
                                                        precise = true,
                                                        eventTime = change.uptimeMillis
                                                    )
                                                }
                                            } else {
                                                moveBy(
                                                    d,
                                                    if (right) 4 else 1,
                                                    precise = true,
                                                    eventTime = change.uptimeMillis
                                                )
                                            }
                                            lastPos = change.position
                                        } else {
                                            lastPos = change.position
                                            if (!moved && distanceFromDown > gestureSlop) {
                                                moved = true
                                                if (gestureMode == 0) gestureMode = 1
                                            }
                                            moveBy(d, eventTime = change.uptimeMillis)
                                        }
                                    }
                                    event.changes.forEach { it.consume() }
                                }
                            }
                        } finally {
                            // 手势被旋转 / 切模式打断时也要松开左键，避免远端卡在拖拽状态。
                            runCatching { releaseDrag() }
                        }
                    }
                } else {
                    awaitEachGesture {
                        val first = awaitFirstDown(requireUnconsumed = false)
                        first.consume()
                        interaction.value()
                        val vp = viewportRef.value
                        val right = rightMode.value
                        val downInside = vp.toRemoteOrNull(first.position) != null
                        var lastRemote = vp.toRemoteClamped(first.position)
                        val downRemote = lastRemote
                        var pressedRemote = false
                        var moved = false
                        var twoFinger = false
                        var suppressSingle = false
                        var longPressFired = false
                        var gestureMode = 0 // 0=待定 1=拖动 2=多指 3=长按后
                        var intent = 0 // 0=未定 1=缩放 2=平移/滚动
                        var lastCentroid = Offset.Zero
                        var lastDistance = 0f
                        var startCentroid = Offset.Zero
                        var startDistance = 0f
                        var wheelAccum = 0f
                        var wheelAccumX = 0f
                        var twoFingerDownAt = 0L
                        var twoFingerTapCandidate = false
                        var tapFingerCount = 2
                        var lastFingerCount = 1
                        val downAt = first.uptimeMillis
                        cursor = first.position

                        fun press(button: Int) {
                            if (!pressedRemote) {
                                // 从手指落下的位置按下，而不是越过 slop 后的位置，
                                // 拖窗口标题栏 / 滚动条时起点才不会偏。
                                pointerAt(downRemote[0], downRemote[1], button)
                                pressedRemote = true
                            }
                        }

                        fun release() {
                            if (pressedRemote) {
                                pointerAt(lastRemote[0], lastRemote[1], 0)
                                pressedRemote = false
                            }
                        }

                        fun wheelAt(position: Offset, up: Boolean) {
                            // 双指中心落在黑边上时不发送，避免滚错窗口或误点。
                            val p = vp.toRemoteOrNull(position) ?: return
                            pointerAt(p[0], p[1], if (up) 8 else 16)
                            pointerAt(p[0], p[1], 0)
                        }

                        fun wheelAtH(position: Offset, right: Boolean) {
                            val p = vp.toRemoteOrNull(position) ?: return
                            pointerAt(p[0], p[1], if (right) 64 else 32)
                            pointerAt(p[0], p[1], 0)
                        }

                        // 按下只移动指针，不立即按键：避免轻点变成拖动、双指第一下误点。
                        if (downInside) pointerAt(lastRemote[0], lastRemote[1], 0)

                        try {
                            while (true) {
                                val now = SystemClock.uptimeMillis()
                                val waitLongPress = gestureMode == 0 && !longPressFired &&
                                    !twoFinger && downInside
                                val event = if (waitLongPress) {
                                    val remaining = (longPressMs - (now - downAt)).coerceAtLeast(1L)
                                    withTimeoutOrNull(remaining) { awaitPointerEvent() }
                                } else {
                                    awaitPointerEvent()
                                }

                                if (event == null) {
                                    // 手指一直没动：长按 → 震动，抬手时再发右键，
                                    // 这样长按后拖动能直接进入拖拽，不会先闪一次右键。
                                    longPressFired = true
                                    gestureMode = 3
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    continue
                                }

                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.isEmpty()) {
                                    release()
                                    if (gestureMode == 3 && !moved) {
                                        connection.client.sendClick(downRemote[0], downRemote[1], 4)
                                    }
                                    if (gestureMode == 0 && !moved && downInside && !longPressFired) {
                                        // 轻点：完整的一次按下 + 抬起
                                        val button = if (right) 4 else 1
                                        connection.client.sendClick(downRemote[0], downRemote[1], button)
                                    }
                                    if (gestureMode == 0 && !moved && !downInside && !longPressFired) {
                                        // 黑边轻点不落点击，但把指针移到最近的边缘，
                                        // 方便唤出自动隐藏的任务栏 / 面板。
                                        if (!right) pointerAt(downRemote[0], downRemote[1], 0)
                                    }
                                    if (twoFinger && twoFingerTapCandidate && intent == 0) {
                                        val upAt = event.changes.firstOrNull()?.uptimeMillis ?: now
                                        if (upAt - twoFingerDownAt <= TAP_TIMEOUT_MS) {
                                            vp.toRemoteOrNull(lastCentroid)?.let { c ->
                                                connection.client.sendClick(
                                                    c[0],
                                                    c[1],
                                                    if (tapFingerCount >= 3) 2 else 4
                                                )
                                            }
                                        }
                                    }
                                    break
                                }

                                if (pressed.size >= 2) {
                                    if (!twoFinger) {
                                        twoFinger = true
                                        twoFingerTapCandidate = true
                                        twoFingerDownAt = pressed.maxOf { it.uptimeMillis }
                                        tapFingerCount = pressed.size
                                        lastFingerCount = pressed.size
                                        release()
                                        lastCentroid = centroid(pressed)
                                        lastDistance = spread(pressed)
                                        startCentroid = lastCentroid
                                        startDistance = lastDistance
                                        gestureMode = 2
                                    } else {
                                        val center = centroid(pressed)
                                        val distance = spread(pressed)
                                        val dCenter = center - lastCentroid
                                        if (pressed.size != lastFingerCount) {
                                            // 手指数量变化会让质心跳一下：跳过该帧并重置基准。
                                            lastFingerCount = pressed.size
                                            lastCentroid = center
                                            lastDistance = distance
                                            startCentroid = center
                                            startDistance = distance
                                            // 记录本次手势最多用了几根手指：抬手时
                                            // 两指＝右键、三指＝中键。
                                            tapFingerCount = maxOf(tapFingerCount, pressed.size)
                                            event.changes.forEach { it.consume() }
                                            continue
                                        }
                                        if (intent == 0) {
                                            // 用「从两指落下起的累计位移」判断意图，
                                            // 比单帧位移稳定：慢速捏合不会被一帧抖动判成滚动。
                                            intent = twoFingerIntent(
                                                startCentroid,
                                                startDistance,
                                                center,
                                                distance,
                                                pressed.size,
                                                twoFingerTapSlop
                                            )
                                            if (intent != 0) twoFingerTapCandidate = false
                                        }
                                        when (intent) {
                                            1 -> if (lastDistance > 24f && distance > 24f) {
                                                // 两指几乎重合时分母极小，一帧就能把画面放大几十倍；
                                                // 把单帧比例限制在 0.7–1.4，跨过意图阈值时也不会突变。
                                                val ratio = (distance / lastDistance)
                                                    .coerceIn(0.7f, 1.4f)
                                                vp.applyZoom(
                                                    (vp.zoom * ratio).coerceIn(0.25f, 16f),
                                                    center
                                                )
                                            }
                                            3 -> vp.panBy(dCenter)
                                            2 -> {
                                                if (vp.scale <= vp.fitScale * 1.02f) {
                                                    // 未放大：双指上下 / 左右 = 滚轮
                                                    wheelAccum += dCenter.y
                                                    while (wheelAccum >= WHEEL_STEP) {
                                                        wheelAt(center, up = false)
                                                        wheelAccum -= WHEEL_STEP
                                                    }
                                                    while (wheelAccum <= -WHEEL_STEP) {
                                                        wheelAt(center, up = true)
                                                        wheelAccum += WHEEL_STEP
                                                    }
                                                    wheelAccumX += dCenter.x
                                                    while (wheelAccumX >= WHEEL_STEP) {
                                                        wheelAtH(center, right = true)
                                                        wheelAccumX -= WHEEL_STEP
                                                    }
                                                    while (wheelAccumX <= -WHEEL_STEP) {
                                                        wheelAtH(center, right = false)
                                                        wheelAccumX += WHEEL_STEP
                                                    }
                                                } else {
                                                    vp.panBy(dCenter)
                                                }
                                            }
                                        }
                                        lastCentroid = center
                                        lastDistance = distance
                                        event.changes.forEach { it.consume() }
                                    }
                                } else {
                                    val change = pressed.first()
                                    cursor = change.position
                                    if (twoFinger || suppressSingle) {
                                        // 多指结束后还剩一根手指：只跟指针，不重新按下
                                        suppressSingle = true
                                        lastFingerCount = 1
                                        vp.toRemoteOrNull(change.position)?.let {
                                            lastRemote = it
                                            pointerAt(it[0], it[1], 0)
                                        }
                                    } else if (gestureMode == 3) {
                                        val distanceFromDown =
                                            (change.position - first.position).getDistance()
                                        if (!pressedRemote && distanceFromDown > gestureSlop && downInside) {
                                            moved = true
                                            press(if (right) 4 else 1)
                                        }
                                        vp.toRemoteClamped(change.position).let {
                                            lastRemote = it
                                            if (pressedRemote) {
                                                pointerAt(it[0], it[1], if (right) 4 else 1)
                                            } else {
                                                pointerAt(it[0], it[1], 0)
                                            }
                                        }
                                    } else {
                                        val distanceFromDown =
                                            (change.position - first.position).getDistance()
                                        if (!moved && distanceFromDown > gestureSlop) {
                                            moved = true
                                            gestureMode = 1
                                            if (downInside) press(if (right) 4 else 1)
                                        }
                                        if (moved) {
                                            vp.toRemoteClamped(change.position).let {
                                                lastRemote = it
                                                if (pressedRemote) {
                                                    pointerAt(it[0], it[1], if (right) 4 else 1)
                                                }
                                            }
                                        } else {
                                            vp.toRemoteOrNull(change.position)?.let {
                                                lastRemote = it
                                                pointerAt(it[0], it[1], 0)
                                            }
                                        }
                                    }
                                    event.changes.forEach { it.consume() }
                                }
                            }
                        } finally {
                            // 旋转、来电或切模式打断手势时也要松开按键，
                            // 避免远端一直停在按下状态。
                            runCatching { release() }
                        }
                    }
                }
            }
    ) {
        drawRect(Color.Black)
        val img = connection.imageBitmap ?: return@Canvas
        // 订阅帧计数：远端每次更新都会触发重绘
        connection.frame.intValue
        val s = viewport.scale
        val o = viewport.offset
        synchronized(connection.pixelLock) {
            withTransform({
                translate(o.x, o.y)
                scale(s, s, Offset.Zero)
            }) {
                drawImage(
                    image = img,
                    dstSize = IntSize(img.width, img.height),
                    filterQuality = FilterQuality.Medium
                )
            }
        }
        if (trackpadMode) {
            val pr = pointerRemote
            if (pr != null) {
                val c = viewport.toScreen(pr.x, pr.y)
                // 深色底 + 白色描边，深浅背景上都看得见；不随缩放变大。
                drawCircle(
                    color = Color(0xCC000000),
                    radius = 9f,
                    center = c,
                    style = Stroke(width = 4f)
                )
                drawCircle(
                    color = Color.White,
                    radius = 9f,
                    center = c,
                    style = Stroke(width = 2f)
                )
                drawCircle(color = Color(0xAA1E88E5), radius = 3f, center = c)
            }
        } else {
            cursor?.let { c ->
                drawCircle(
                    color = Color(0xCCFFFFFF),
                    radius = 7f,
                    center = c,
                    style = Stroke(width = 2f)
                )
                drawCircle(color = Color(0x661E88E5), radius = 3f, center = c)
            }
        }
    }
}

private const val TAP_TIMEOUT_MS = 350L
private const val WHEEL_STEP = 48f

/**
 * 双指意图仲裁：缩放 / 滚动（或平移）/ 还没决定。
 *
 * 用「从两指落下起的累计位移」而不是单帧位移：
 * - 两指间距明显变大/变小，且大于中心位移 → 缩放；
 * - 两指中心明显移动 → 滚动 / 平移；
 * - 都没超过容错 → 保持未定，抬手时仍可判成双指轻点。
 */
private fun twoFingerIntent(
    startCenter: Offset,
    startSpread: Float,
    center: Offset,
    spread: Float,
    fingerCount: Int,
    slop: Float
): Int {
    val spreadDelta = abs(spread - startSpread)
    val centerDelta = (center - startCenter).getDistance()
    if (fingerCount >= 3) {
        // 三指：移动超过容错才开始平移；原地不动仍是「多指轻点」，
        // 抬手时可以判成中键单击。
        return if (centerDelta > slop) 3 else 0
    }
    return when {
        spreadDelta > slop && spreadDelta > centerDelta * 1.2f -> 1
        centerDelta > slop -> 2
        else -> 0
    }
}

/**
 * 触摸板指针的相对灵敏度（参数按实际手感调校）。
 *
 * 目标手感：
 * - 慢速（< 12 mm/s）：压低到约 0.32 倍，方便点中关闭按钮、滚动条；
 * - 常速（12–90 mm/s）：1:1 跟随，手指到指针一一对应；
 * - 快速甩动：二次项提升，最高约 3.2 倍，长距离移动不用反复抬手。
 * 视图放大后同样的手指位移对应更少的远端像素，所以把加速增益向 1 倍收敛，
 * 避免放大后轻轻一动指针就飞。
 */
private fun pointerGain(speedMmS: Float, zoom: Float): Float {
    val slowMax = 12f
    val fastMin = 90f
    val minGain = 0.32f
    val maxGain = 3.2f
    val base = when {
        speedMmS <= slowMax -> minGain + (1f - minGain) * (speedMmS / slowMax)
        speedMmS <= fastMin -> 1f
        else -> {
            val over = (speedMmS - fastMin) / fastMin
            1f + 0.55f * over * over
        }
    }.coerceIn(minGain, maxGain)
    if (zoom <= 1.01f) return base
    // 放大后越接近 1:1：zoom=2 约保留 85% 增益，zoom=4 约保留 65%。
    val keep = 1f / (1f + (zoom - 1f) * 0.18f)
    return (1f + (base - 1f) * keep).coerceIn(minGain, maxGain)
}

private fun centroid(changes: List<PointerInputChange>): Offset {
    var x = 0f
    var y = 0f
    for (c in changes) {
        x += c.position.x
        y += c.position.y
    }
    return Offset(x / changes.size, y / changes.size)
}

private fun spread(changes: List<PointerInputChange>): Float {
    if (changes.size < 2) return 0f
    return (changes[0].position - changes[1].position).getDistance()
}
