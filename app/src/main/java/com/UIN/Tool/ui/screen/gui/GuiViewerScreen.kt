// ui/screen/gui/GuiViewerScreen.kt
package com.UIN.Tool.ui.screen.gui

import com.UIN.Tool.ui.components.unified.UnifiedModalBottomSheet
import com.UIN.Tool.ui.components.unified.UnifiedCircularProgressIndicator
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.view.KeyEvent
import android.view.inputmethod.InputMethodManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.UIN.Tool.R
import com.UIN.Tool.gui.GuiAppEntry
import com.UIN.Tool.gui.GuiLaunchRequest
import com.UIN.Tool.gui.GuiMode
import com.UIN.Tool.gui.GuiSession
import com.UIN.Tool.gui.GuiSessionManager
import com.UIN.Tool.gui.vnc.AndroidKeys
import com.UIN.Tool.gui.vnc.Keysym
import com.UIN.Tool.ui.components.unified.ButtonVariant
import com.UIN.Tool.ui.components.unified.CardVariant
import com.UIN.Tool.ui.components.unified.UnifiedButton
import com.UIN.Tool.ui.components.unified.UnifiedBodyText
import com.UIN.Tool.ui.components.unified.UnifiedCard
import com.UIN.Tool.ui.components.unified.UnifiedDialog
import com.UIN.Tool.ui.components.unified.UnifiedKeyChip
import com.UIN.Tool.ui.components.unified.UnifiedTextField
import com.UIN.Tool.ui.components.unified.UnifiedTitleText
import com.UIN.Tool.ui.components.unified.UnifiedIconButton
import com.UIN.Tool.utils.AppToast
import com.UIN.Tool.utils.Str
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 远端画面 + 输入。
 *
 * 工具栏放在画面上面而不是系统状态栏里：沉浸式全屏后仍然能一键关会话、开输入法、
 * 切换右键模式。输入法用一个 1dp 的隐藏 EditText 承接，上屏文本直接转 RFB 按键。
 *
 * 视图缩放/平移由 [VncViewportState] 单独保存，旋转、输入法、远端改分辨率都不会
 * 把用户调好的比例清掉。
 */
@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalLayoutApi::class,
)
@Composable
fun GuiViewerScreen(
    session: GuiSession,
    connection: VncConnection,
    onExit: () -> Unit,
    sessionExitCode: Int? = null,
    sessionExitLog: String? = null,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val activity = remember(view) { context.findActivity() }
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val imm = remember {
        context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
    }

    val viewport = remember(session.id) { VncViewportState() }
    var inputView by remember { mutableStateOf<VncInputView?>(null) }
    var keyboardOn by remember { mutableStateOf(false) }
    var rightClick by remember { mutableStateOf(false) }
    var ctrlOn by remember { mutableStateOf(false) }
    var altOn by remember { mutableStateOf(false) }
    var shiftOn by remember { mutableStateOf(false) }
    var ctrlLocked by remember { mutableStateOf(false) }
    var altLocked by remember { mutableStateOf(false) }
    var shiftLocked by remember { mutableStateOf(false) }
    var toolbar by remember { mutableStateOf(true) }
    // 横屏锁定状态：点一次切到横屏并锁定，再点回到跟随系统。
    var landscapeLock by remember {
        mutableStateOf(
            activity?.requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        )
    }
    // 底部「特殊按键键盘」：与系统输入法解耦，可以只要方向键/修饰键而不弹 IME。
    var bottomKeysOn by remember { mutableStateOf(false) }
    // 触屏 / 触摸板 两种操作方式；旋转后保持选择。
    var trackpad by rememberSaveable { mutableStateOf(false) }
    var trackpadHintShown by rememberSaveable { mutableStateOf(false) }
    var showApps by remember { mutableStateOf(false) }
    // 会话换了（例如从内置容器切到 Termux）就丢掉旧后端的程序列表，避免面板里显示错的一批。
    var desktopApps by remember(session.id) { mutableStateOf<List<GuiAppEntry>>(emptyList()) }
    var loadingApps by remember(session.id) { mutableStateOf(false) }
    var appQuery by remember(session.id) { mutableStateOf("") }
    val filteredApps = remember(desktopApps, appQuery) {
        val q = appQuery.trim()
        if (q.isEmpty()) desktopApps
        else desktopApps.filter {
            it.name.contains(q, ignoreCase = true) ||
                it.exec.contains(q, ignoreCase = true)
        }
    }
    var confirmStop by remember { mutableStateOf(false) }
    var lastClipboard by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }

    val density = LocalDensity.current
    val imeBottomPx = WindowInsets.ime.getBottom(density)
    val imeVisible = imeBottomPx > 0
    // 覆盖层统一走主题 surface，不再用写死的深灰；深浅主题下都和主界面同一套配色。
    val panelColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
    val panelContent = MaterialTheme.colorScheme.onSurface

    // 收起后的工具栏把手：可以拖到任意位置，位置按屏幕像素夹紧。
    var handleOffset by remember { mutableStateOf(IntOffset.Zero) }
    val configuration = LocalConfiguration.current
    val screenWidthPx = with(density) { configuration.screenWidthDp.dp.toPx() }
    val screenHeightPx = with(density) { configuration.screenHeightDp.dp.toPx() }
    val handleSizePx = with(density) { 48.dp.toPx() }

    // 夹紧到屏幕内；旋转后旧位置可能越界，读取时再夹一次。
    fun clampHandle(o: IntOffset): IntOffset = IntOffset(
        o.x.coerceIn(0, (screenWidthPx - handleSizePx).toInt().coerceAtLeast(0)),
        o.y.coerceIn(0, (screenHeightPx - handleSizePx).toInt().coerceAtLeast(0))
    )

    // 工具栏是一个可拖动面板：位置按「相对屏幕中心」的像素偏移保存，
    // 允许拖到与屏幕边缘齐平；默认贴顶部（竖屏）/ 左侧（横屏）。
    val portrait = screenWidthPx <= screenHeightPx
    var gridOffset by remember { mutableStateOf(Offset.Zero) }
    var gridSize by remember { mutableStateOf(IntSize.Zero) }
    var gridDock by remember {
        mutableStateOf(if (portrait) ToolbarDock.TOP else ToolbarDock.LEFT)
    }
    // 拖动过程中累计的手指位移：松手时只用于判断往哪个方向拖（斜着拖到角落时二选一），
    // 真正是否吸边看面板有没有贴到屏幕边缘。
    var gridDragX by remember { mutableStateOf(0f) }
    var gridDragY by remember { mutableStateOf(0f) }

    // 贴底时给输入法和底部特殊按键条让位，否则键盘一弹工具栏就被盖住。
    val bottomKeysInsetPx = with(density) { 80.dp.toPx() }
    fun bottomInsetPx(): Float =
        (if (imeBottomPx > 0) imeBottomPx.toFloat() else 0f) +
            (if (bottomKeysOn) bottomKeysInsetPx else 0f)

    // 面板能移动的最大偏移；不额外留边距，这样「贴紧」就是真正贴到屏幕边缘。
    fun edgeOffsets(): Pair<Float, Float> {
        if (gridSize.width <= 0 || gridSize.height <= 0) return 0f to 0f
        val maxX = ((screenWidthPx - gridSize.width) / 2f).coerceAtLeast(0f)
        val maxY = ((screenHeightPx - gridSize.height) / 2f).coerceAtLeast(0f)
        return maxX to maxY
    }

    fun clampGridOffset(o: Offset): Offset {
        val (maxX, maxY) = edgeOffsets()
        return Offset(
            o.x.coerceIn(-maxX, maxX),
            o.y.coerceIn(-maxY, maxY)
        )
    }

    // 松手时只有面板真的贴到屏幕边缘才吸边（8.txt 第 1 点）；停在中间就是网格。
    // 排列方式由接触到的边决定：上/下横向，左/右纵向。斜着拖到角落时，
    // 用拖动的主方向二选一，避免一次碰到两条边时来回跳。
    fun resolveGridDockByEdge(dx: Float, dy: Float): ToolbarDock {
        if (gridSize.width <= 0 || gridSize.height <= 0) return ToolbarDock.GRID
        val (maxX, maxY) = edgeOffsets()
        val tol = with(density) { 1.dp.toPx() }
        // 面板在某个方向上几乎没有活动空间时（例如满宽横向长条只剩几 dp），
        // 不能算「贴到」那一侧的边，否则往下拖时稍微偏一点就误判成纵向。
        val minTravel = with(density) { 16.dp.toPx() }
        val bottom = (maxY - bottomInsetPx()).coerceAtLeast(0f)
        val atTop = maxY >= minTravel && gridOffset.y <= -maxY + tol
        val atBottom = maxY >= minTravel && gridOffset.y >= bottom - tol
        val atLeft = maxX >= minTravel && gridOffset.x <= -maxX + tol
        val atRight = maxX >= minTravel && gridOffset.x >= maxX - tol

        // 还贴着当前吸的那条边就保持原排列：横向长条左右小幅滑动、
        // 纵向长条上下滑动时，不会因为顺手蹭到相邻的边就突然换方向。
        val stillDocked = when (gridDock) {
            ToolbarDock.TOP -> atTop
            ToolbarDock.BOTTOM -> atBottom
            ToolbarDock.LEFT -> atLeft
            ToolbarDock.RIGHT -> atRight
            else -> false
        }
        if (stillDocked) return gridDock

        val sideEdge = when {
            atLeft && !atRight -> ToolbarDock.LEFT
            atRight && !atLeft -> ToolbarDock.RIGHT
            else -> null
        }
        val flatEdge = when {
            atTop && !atBottom -> ToolbarDock.TOP
            atBottom && !atTop -> ToolbarDock.BOTTOM
            else -> null
        }
        return when {
            sideEdge != null && flatEdge == null -> sideEdge
            flatEdge != null && sideEdge == null -> flatEdge
            sideEdge != null && flatEdge != null ->
                if (abs(dx) > abs(dy)) sideEdge else flatEdge
            else -> ToolbarDock.GRID
        }
    }

    // 切换排列、尺寸或输入法/按键条状态变化后，把面板贴到对应边缘；
    // 网格状态只做范围夹紧。
    LaunchedEffect(
        gridDock, gridSize, screenWidthPx, screenHeightPx,
        imeBottomPx, bottomKeysOn
    ) {
        if (gridSize.width <= 0 || gridSize.height <= 0) return@LaunchedEffect
        val (maxX, maxY) = edgeOffsets()
        val bottom = (maxY - bottomInsetPx()).coerceIn(-maxY, maxY)
        gridOffset = when (gridDock) {
            // 吸到边上时沿边居中：横向长条居中显示，纵向长条上下居中。
            ToolbarDock.TOP -> Offset(0f, -maxY)
            ToolbarDock.BOTTOM -> Offset(0f, bottom)
            ToolbarDock.LEFT -> Offset(-maxX, 0f)
            ToolbarDock.RIGHT -> Offset(maxX, 0f)
            else -> Offset(
                gridOffset.x.coerceIn(-maxX, maxX),
                gridOffset.y.coerceIn(-maxY, maxY)
            )
        }
    }

    fun setKeyboard(show: Boolean) {
        keyboardOn = show
        val view = inputView ?: return
        if (show) {
            view.requestFocus()
            imm.showSoftInput(view, InputMethodManager.SHOW_IMPLICIT)
        } else {
            imm.hideSoftInputFromWindow(view.windowToken, 0)
            view.clearFocus()
            runCatching { focusRequester.requestFocus() }
        }
    }

    /** 横屏按钮：第一次锁定横屏，再点一次回到跟随系统方向。 */
    fun toggleLandscape() {
        val act = activity ?: return
        val next = !landscapeLock
        act.requestedOrientation = if (next) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        landscapeLock = next
    }

    BackHandler(enabled = keyboardOn || bottomKeysOn || showApps) {
        when {
            keyboardOn -> setKeyboard(false)
            bottomKeysOn -> bottomKeysOn = false
            showApps -> showApps = false
        }
    }

    LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }

    // 沉浸式：隐藏状态栏/导航栏，边缘滑动可临时唤出；退出查看器恢复。
    DisposableEffect(Unit) {
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    // 输入法可见时恢复导航栏，保证用户能收起键盘；键盘消失后重新沉浸。
    LaunchedEffect(imeVisible) {
        val window = activity?.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, view)
        if (imeVisible) {
            controller.show(WindowInsetsCompat.Type.navigationBars())
            toolbar = true
        } else {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
        keyboardOn = imeVisible
    }

    // 打开程序面板时再读 .desktop：先用缓存，缓存为空才真的去读。
    LaunchedEffect(showApps) {
        if (!showApps) {
            appQuery = ""
            return@LaunchedEffect
        }
        appQuery = ""
        val cached = withContext(Dispatchers.IO) {
            GuiSessionManager.cachedApps(context, session.backend)
        }
        cached?.let { desktopApps = it }
        if (desktopApps.isEmpty()) {
            loadingApps = true
            desktopApps = GuiSessionManager.listApps(context, session.backend)
            loadingApps = false
        }
    }

    // 会话里再起程序：启动中 / 失败原因统一走 AppToast，不再自绘提示气泡。
    val appLaunch by GuiSessionManager.appLaunch.collectAsState()
    LaunchedEffect(appLaunch) {
        val launch = appLaunch ?: return@LaunchedEffect
        if (launch.starting) {
            AppToast.show(context, Str.get(R.string.gui_program_starting, launch.name))
        } else {
            val error = launch.error
            if (error != null) {
                val first = error.lineSequence().firstOrNull()?.trim().orEmpty()
                AppToast.showLong(
                    context,
                    Str.get(
                        R.string.gui_program_launch_failed_detail,
                        first.ifBlank { error.take(120) }
                    )
                )
            }
            GuiSessionManager.clearAppLaunch()
        }
    }

    // 远端剪贴板 → 本机；与刚发送的内容去重，避免来回循环。
    LaunchedEffect(connection.remoteClipboard) {
        val text = connection.remoteClipboard ?: return@LaunchedEffect
        if (text.isEmpty() || text == lastClipboard) return@LaunchedEffect
        lastClipboard = text
        runCatching { clipboard.setText(AnnotatedString(text)) }
        AppToast.show(context, Str.get(R.string.gui_clipboard_received))
    }

    fun releaseTransientModifiers() {
        val client = connection.client
        if (ctrlOn && !ctrlLocked) {
            client.sendKey(Keysym.CONTROL_L, false)
            ctrlOn = false
        }
        if (altOn && !altLocked) {
            client.sendKey(Keysym.ALT_L, false)
            altOn = false
        }
        if (shiftOn && !shiftLocked) {
            client.sendKey(Keysym.SHIFT_L, false)
            shiftOn = false
        }
    }

    /** 输入法上屏的文本（含中文）→ 非 ASCII 走 xdotool，ASCII 走 RFB 按键。 */
    fun sendText(text: String) {
        if (text.isEmpty()) return
        val wide = text.any { it.code > 0x7E && it != '\n' && it != '\r' && it != '\t' }
        if (wide && GuiSessionManager.typeText(context, text)) {
            releaseTransientModifiers()
            return
        }
        val client = connection.client
        for (ch in text) {
            if (ch == '\n') {
                client.sendKey(Keysym.RETURN, true)
                client.sendKey(Keysym.RETURN, false)
                continue
            }
            if (ch == '\t') {
                client.sendKey(Keysym.TAB, true)
                client.sendKey(Keysym.TAB, false)
                continue
            }
            val ks = Keysym.fromCodePoint(ch.code)
            client.sendKey(ks, true)
            client.sendKey(ks, false)
        }
        releaseTransientModifiers()
    }

    fun tapKey(ks: Int) {
        connection.client.sendKey(ks, true)
        connection.client.sendKey(ks, false)
        releaseTransientModifiers()
    }

    fun handleKey(event: KeyEvent): Boolean {
        val client = connection.client
        val ks = AndroidKeys.keysymFor(event) ?: return false
        when (event.action) {
            KeyEvent.ACTION_DOWN -> {
                if (event.repeatCount == 0) client.sendKey(ks, true)
            }
            KeyEvent.ACTION_UP -> {
                client.sendKey(ks, false)
                // 轻点开启的 Ctrl/Alt/Shift 只对下一个键生效；长按锁定的不受影响
                releaseTransientModifiers()
            }
        }
        return true
    }

    fun toggleModifier(kind: Int, lock: Boolean) {
        val client = connection.client
        fun apply(current: Boolean, locked: Boolean, ks: Int): Pair<Boolean, Boolean> {
            return if (lock) {
                if (locked) {
                    client.sendKey(ks, false)
                    false to false
                } else {
                    if (!current) client.sendKey(ks, true)
                    true to true
                }
            } else {
                val next = !current
                client.sendKey(ks, next)
                next to false
            }
        }
        when (kind) {
            0 -> apply(ctrlOn, ctrlLocked, Keysym.CONTROL_L).let {
                ctrlOn = it.first
                ctrlLocked = it.second
            }
            1 -> apply(altOn, altLocked, Keysym.ALT_L).let {
                altOn = it.first
                altLocked = it.second
            }
            else -> apply(shiftOn, shiftLocked, Keysym.SHIFT_L).let {
                shiftOn = it.first
                shiftLocked = it.second
            }
        }
    }

    fun pasteCtrlV(text: String) {
        if (text.isEmpty()) return
        val client = connection.client
        client.sendClipboard(text)
        lastClipboard = text
        val hadCtrl = ctrlOn
        if (!hadCtrl) client.sendKey(Keysym.CONTROL_L, true)
        client.sendKey('v'.code, true)
        client.sendKey('v'.code, false)
        if (!hadCtrl) client.sendKey(Keysym.CONTROL_L, false)
        releaseTransientModifiers()
        AppToast.show(context, Str.get(R.string.gui_clipboard_sent))
    }

    fun restartSession() {
        // 不能放进 rememberCoroutineScope：onExit() 会销毁页面并取消该 scope，
        // 启动请求还没执行就被丢弃（点击无效）。
        GuiSessionManager.launch(
            context,
            GuiLaunchRequest(
                mode = session.mode,
                title = session.title,
                command = session.command,
                width = session.width,
                height = session.height,
                backend = session.backend
            )
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                // 隐藏 EditText 有焦点时由它处理（IME 场景），根容器只兜底硬键盘
                if (inputView?.hasFocus() == true) {
                    false
                } else {
                    handleKey(event.nativeKeyEvent)
                }
            }
    ) {
        VncView(
            connection = connection,
            modifier = Modifier.fillMaxSize(),
            rightClickMode = rightClick,
            trackpadMode = trackpad,
            viewport = viewport,
        )

        // 隐藏输入法宿主：不可见、不占位，只负责收 IME 上屏与硬键盘事件
        AndroidView(
            modifier = Modifier
                .size(1.dp)
                .alpha(0f),
            factory = { ctx ->
                VncInputView(ctx).also { view ->
                    view.onText = { sendText(it) }
                    view.onEnter = { tapKey(Keysym.RETURN) }
                    view.onBackspace = { tapKey(Keysym.BACKSPACE) }
                    view.onKey = { handleKey(it) }
                    inputView = view
                }
            },
            update = { view ->
                view.onText = { sendText(it) }
                view.onEnter = { tapKey(Keysym.RETURN) }
                view.onBackspace = { tapKey(Keysym.BACKSPACE) }
                view.onKey = { handleKey(it) }
            })

        // 连接 / 重连 / 会话退出：都在查看器内就地显示，不把用户踢回启动器。
        if (sessionExitCode != null) {
            StatusCard(
                modifier = Modifier.align(Alignment.Center),
                title = Str.get(R.string.gui_exited, sessionExitCode),
                detail = sessionExitLog,
                primaryText = Str.get(R.string.gui_restart_session),
                onPrimary = { restartSession() },
                onBack = onExit,
            )
        } else when (connection.status) {
            VncConnection.Status.CONNECTING -> {
                UnifiedCard(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 48.dp),
                    variant = CardVariant.Filled,
                    containerColor = MaterialTheme.colorScheme.surface,
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        UnifiedCircularProgressIndicator()
                        UnifiedBodyText(
                            Str.get(R.string.gui_connecting),
                            modifier = Modifier.padding(top = 12.dp)
                        )
                    }
                }
            }
            VncConnection.Status.RECONNECTING -> {
                StatusCard(
                    modifier = Modifier.align(Alignment.Center),
                    title = Str.get(R.string.gui_reconnecting, connection.reconnectAttempt),
                    detail = connection.reconnectReason,
                    primaryText = Str.get(R.string.gui_reconnect_now),
                    onPrimary = { connection.retryNow() },
                    onBack = onExit,
                )
            }
            VncConnection.Status.CLOSED -> {
                val reason = connection.closedReason
                if (reason != null) {
                    val needsDpkgFix = reason.contains("dpkg was interrupted") ||
                        reason.contains("dpkg --configure -a")
                    StatusCard(
                        modifier = Modifier.align(Alignment.Center),
                        title = Str.get(R.string.gui_session_closed),
                        detail = reason,
                        primaryText = Str.get(
                            if (needsDpkgFix) R.string.gui_fix_dpkg_retry
                            else R.string.gui_restart_session
                        ),
                        onPrimary = {
                            if (needsDpkgFix) {
                                GuiSessionManager.launch(
                                    context,
                                    GuiLaunchRequest(
                                        mode = GuiMode.DESKTOP,
                                        title = Str.get(R.string.gui_desktop_title),
                                        width = session.width,
                                        height = session.height,
                                        backend = session.backend
                                    )
                                )
                            } else {
                                restartSession()
                            }
                        },
                        onBack = onExit,
                    )
                }
            }
            VncConnection.Status.CONNECTED -> Unit
        }

        if (toolbar) {
            // 工具栏就是一个可拖动面板（7.txt 第 1 条 / 8.txt）：
            // 默认贴住屏幕边——竖屏贴顶部横向，横屏贴左侧纵向；
            // 拖到上/下边吸成横向长条，拖到左/右边吸成纵向长条，
            // 停在屏幕中间就是浮动网格。只有真的贴到边缘才会吸边。
            val toolbarActions: @Composable () -> Unit = {
                UnifiedIconButton(
                    icon = Icons.Default.Remove,
                    onClick = { toolbar = false },
                    contentDescription = Str.get(R.string.gui_minimize_toolbar),
                    tint = panelContent
                )
                UnifiedIconButton(
                    icon = Icons.Default.Close,
                    onClick = onExit,
                    contentDescription = Str.get(R.string.gui_close),
                    tint = panelContent
                )
                // 关闭只退出页面，会话留在后台；这里才是真正结束会话
                UnifiedIconButton(
                    icon = Icons.Default.PowerSettingsNew,
                    onClick = { confirmStop = true },
                    contentDescription = Str.get(R.string.gui_stop_session),
                    tint = panelContent
                )
                UnifiedIconButton(
                    icon = Icons.Default.Keyboard,
                    onClick = {
                        // c.txt 第 5 条：点键盘直接弹出系统输入法，同时展开底部
                        // 特殊按键条（方向键 / 修饰键仍可用）。再点一次收起输入法，
                        // 按键条保留，方便继续点方向键。
                        val show = !keyboardOn
                        setKeyboard(show)
                        if (show) bottomKeysOn = true
                    },
                    contentDescription = Str.get(R.string.gui_keyboard),
                    tint = if (keyboardOn) MaterialTheme.colorScheme.primary else panelContent
                )
                UnifiedIconButton(
                    icon = Icons.Default.ScreenRotation,
                    onClick = { toggleLandscape() },
                    contentDescription = Str.get(R.string.gui_landscape),
                    tint = if (landscapeLock) MaterialTheme.colorScheme.primary else panelContent
                )
                UnifiedIconButton(
                    icon = Icons.Default.TouchApp,
                    onClick = { rightClick = !rightClick },
                    contentDescription = Str.get(R.string.gui_right_click),
                    tint = if (rightClick) MaterialTheme.colorScheme.primary else panelContent
                )
                UnifiedIconButton(
                    icon = Icons.Default.Apps,
                    onClick = { showApps = true },
                    contentDescription = Str.get(R.string.gui_open_program),
                    tint = panelContent
                )
                UnifiedIconButton(
                    icon = Icons.Default.ContentPaste,
                    onClick = {
                        val text = clipboard.getText()?.text.orEmpty()
                        pasteCtrlV(text)
                    },
                    onLongClick = {
                        // 终端里 Ctrl+V 不生效时，用「键入方式」粘贴
                        val text = clipboard.getText()?.text.orEmpty()
                        if (text.isNotEmpty()) {
                            sendText(text)
                            AppToast.show(context, Str.get(R.string.gui_clipboard_sent))
                        }
                    },
                    contentDescription = Str.get(R.string.gui_paste),
                    tint = panelContent
                )
                UnifiedIconButton(
                    icon = Icons.Default.FitScreen,
                    onClick = { viewport.resetToFit() },
                    contentDescription = Str.get(R.string.gui_zoom_fit),
                    tint = panelContent
                )
                UnifiedIconButton(
                    icon = Icons.Default.CropFree,
                    onClick = {
                        // 1:1 显示远端像素：不做缩放插值，字最清楚，可再用单指/双指平移。
                        viewport.actualSize()
                    },
                    contentDescription = Str.get(R.string.gui_zoom_actual),
                    tint = panelContent
                )
                UnifiedIconButton(
                    icon = Icons.Default.ZoomIn,
                    onClick = { viewport.zoomBy(1.25f) },
                    contentDescription = Str.get(R.string.gui_zoom_in),
                    tint = panelContent
                )
                UnifiedIconButton(
                    icon = Icons.Default.ZoomOut,
                    onClick = { viewport.zoomBy(0.8f) },
                    contentDescription = Str.get(R.string.gui_zoom_out),
                    tint = panelContent
                )
                Text(
                    "${viewport.zoomPercent}%",
                    color = panelContent,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
            // 工具栏的移动把手：拖它可以把整个面板挪开；松手时面板贴到屏幕边缘
            // 才吸边并切换排列，停在中间就是网格。
            val gridDragHandle: @Composable () -> Unit = {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .pointerInput(
                            screenWidthPx, screenHeightPx, imeBottomPx, bottomKeysOn
                        ) {
                            detectDragGestures(
                                onDragStart = {
                                    gridDragX = 0f
                                    gridDragY = 0f
                                },
                                onDragEnd = {
                                    gridDock = resolveGridDockByEdge(gridDragX, gridDragY)
                                    gridDragX = 0f
                                    gridDragY = 0f
                                },
                                onDrag = { change, drag ->
                                    change.consume()
                                    gridDragX += drag.x
                                    gridDragY += drag.y
                                    gridOffset = clampGridOffset(gridOffset + drag)
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.DragHandle,
                        contentDescription = Str.get(R.string.gui_move_toolbar),
                        tint = panelContent
                    )
                }
            }
            // 纵向栏只保留把手、输入方式档位和图标：标题在窄栏里显示不了几个字，
            // 反而把面板撑宽。横向 / 网格布局仍显示标题。
            val toolbarHeader: @Composable (Boolean) -> Unit = { vertical ->
                if (vertical) {
                    Column(
                        modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        gridDragHandle()
                        FlowRow(
                            modifier = Modifier.padding(top = 6.dp),
                            horizontalArrangement =
                                Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            // 两个档位在窄栏里会折成上下两行，行间距也拉开，
                            // 不管横向还是纵向排列都不会贴在一起。
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            UnifiedKeyChip(
                                label = Str.get(R.string.gui_input_touch),
                                selected = !trackpad,
                                contentPadding = PaddingValues(
                                    horizontal = 6.dp,
                                    vertical = 4.dp
                                ),
                                onClick = { trackpad = false }
                            )
                            UnifiedKeyChip(
                                label = Str.get(R.string.gui_input_trackpad),
                                selected = trackpad,
                                contentPadding = PaddingValues(
                                    horizontal = 6.dp,
                                    vertical = 4.dp
                                ),
                                onClick = {
                                    trackpad = true
                                    if (!trackpadHintShown) {
                                        trackpadHintShown = true
                                        AppToast.showLong(
                                            context,
                                            Str.get(R.string.gui_trackpad_hint)
                                        )
                                    }
                                }
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        gridDragHandle()
                        Text(
                            session.title,
                            color = panelContent,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        // 触屏 / 触摸板：带文字的显式分段入口，比图标好发现。
                        UnifiedKeyChip(
                            label = Str.get(R.string.gui_input_touch),
                            selected = !trackpad,
                            onClick = { trackpad = false }
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        UnifiedKeyChip(
                            label = Str.get(R.string.gui_input_trackpad),
                            selected = trackpad,
                            onClick = {
                                trackpad = true
                                if (!trackpadHintShown) {
                                    trackpadHintShown = true
                                    AppToast.showLong(context, Str.get(R.string.gui_trackpad_hint))
                                }
                            }
                        )
                    }
                }
            }

            val horizontal = gridDock == ToolbarDock.TOP ||
                gridDock == ToolbarDock.BOTTOM
            val vertical = gridDock == ToolbarDock.LEFT ||
                gridDock == ToolbarDock.RIGHT
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    // 位置由把手拖动；松手时贴到屏幕边缘就吸边，停在中间就是网格。
                    .offset {
                        IntOffset(
                            gridOffset.x.roundToInt(),
                            gridOffset.y.roundToInt()
                        )
                    }
                    .then(
                        when {
                            horizontal -> Modifier
                                // 先限制最大宽度再按比例填充，宽屏上才不会被
                                // 0.96 倍屏宽拉成一条特别长的横条。
                                .widthIn(max = 640.dp)
                                .fillMaxWidth(0.96f)
                                .heightIn(
                                    max = (configuration.screenHeightDp * 0.6f).dp
                                )
                            vertical -> Modifier
                                .widthIn(max = 96.dp)
                                .heightIn(
                                    max = (configuration.screenHeightDp * 0.86f).dp
                                )
                            else -> Modifier
                                // 网格固定为同一宽度，横竖屏都排成一样的列数，
                                // 不会在横屏被拉成一条长条；留下的左右行程
                                // 也刚好够把面板拖到屏幕边缘。
                                .widthIn(max = 272.dp)
                                .heightIn(
                                    max = (configuration.screenHeightDp * 0.78f).dp
                                )
                        }
                    )
                    .onSizeChanged { gridSize = it }
                    .background(
                        panelColor.copy(alpha = 0.96f),
                        RoundedCornerShape(18.dp)
                    )
                    // 纵向时内边距收窄到 4dp，面板宽度由内容（文字档位）决定，
                    // 不再固定 96dp 撑出一圈空白。
                    .padding(if (vertical) 4.dp else 10.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = if (vertical) {
                    Alignment.CenterHorizontally
                } else {
                    Alignment.Start
                }
            ) {
                toolbarHeader(vertical)
                when {
                    horizontal -> Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        toolbarActions()
                    }
                    vertical -> toolbarActions()
                    else -> FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        toolbarActions()
                    }
                }
            }
        }

        if (!toolbar) {
            // 小把手：收起工具栏后唯一入口。可拖动到任意位置，避免挡住远端内容。
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .offset { clampHandle(handleOffset) }
                    .padding(8.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(panelColor.copy(alpha = 0.9f))
                    .pointerInput(Unit) {
                        detectDragGestures { change, drag ->
                            change.consume()
                            handleOffset = clampHandle(
                                IntOffset(
                                    (handleOffset.x + drag.x).roundToInt(),
                                    (handleOffset.y + drag.y).roundToInt()
                                )
                            )
                        }
                    }
            ) {
                UnifiedIconButton(
                    icon = Icons.Default.Menu,
                    onClick = {
                        toolbar = true
                    },
                    contentDescription = Str.get(R.string.gui_show_toolbar),
                    tint = panelContent
                )
            }
        }

        // 底部「特殊按键键盘」：只在需要时展开，不占工具栏、不强制弹系统输入法。
        if (bottomKeysOn) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(panelColor)
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    UnifiedKeyChip(
                        label = Str.get(R.string.gui_system_keyboard),
                        selected = keyboardOn,
                        onClick = { setKeyboard(!keyboardOn) }
                    )
                    UnifiedKeyChip(
                        label = Str.get(R.string.gui_hide_keys),
                        onClick = {
                            bottomKeysOn = false
                            setKeyboard(false)
                        }
                    )
                    UnifiedKeyChip(Str.get(R.string.gui_key_esc)) { tapKey(Keysym.ESCAPE) }
                    UnifiedKeyChip(Str.get(R.string.gui_key_tab)) { tapKey(Keysym.TAB) }
                    UnifiedKeyChip(
                        label = Str.get(R.string.gui_key_ctrl),
                        selected = ctrlOn,
                        locked = ctrlLocked,
                        leadingIcon = if (ctrlLocked) Icons.Default.Lock else null,
                        onLongClick = { toggleModifier(0, true) },
                        onClick = { toggleModifier(0, false) },
                    )
                    UnifiedKeyChip(
                        label = Str.get(R.string.gui_key_alt),
                        selected = altOn,
                        locked = altLocked,
                        leadingIcon = if (altLocked) Icons.Default.Lock else null,
                        onLongClick = { toggleModifier(1, true) },
                        onClick = { toggleModifier(1, false) },
                    )
                    UnifiedKeyChip(
                        label = Str.get(R.string.gui_key_shift),
                        selected = shiftOn,
                        locked = shiftLocked,
                        leadingIcon = if (shiftLocked) Icons.Default.Lock else null,
                        onLongClick = { toggleModifier(2, true) },
                        onClick = { toggleModifier(2, false) },
                    )
                    UnifiedKeyChip(Str.get(R.string.gui_key_super)) { tapKey(Keysym.SUPER_L) }
                    UnifiedKeyChip(Str.get(R.string.gui_key_left)) { tapKey(Keysym.LEFT) }
                    UnifiedKeyChip(Str.get(R.string.gui_key_up)) { tapKey(Keysym.UP) }
                    UnifiedKeyChip(Str.get(R.string.gui_key_down)) { tapKey(Keysym.DOWN) }
                    UnifiedKeyChip(Str.get(R.string.gui_key_right)) { tapKey(Keysym.RIGHT) }
                    UnifiedKeyChip(Str.get(R.string.gui_key_home)) { tapKey(Keysym.HOME) }
                    UnifiedKeyChip(Str.get(R.string.gui_key_end)) { tapKey(Keysym.END) }
                    UnifiedKeyChip(Str.get(R.string.gui_key_pgup)) { tapKey(Keysym.PAGE_UP) }
                    UnifiedKeyChip(Str.get(R.string.gui_key_pgdn)) { tapKey(Keysym.PAGE_DOWN) }
                    UnifiedKeyChip(Str.get(R.string.gui_key_del)) { tapKey(Keysym.DELETE) }
                    UnifiedKeyChip(Str.get(R.string.gui_key_enter)) { tapKey(Keysym.RETURN) }
                    UnifiedKeyChip(Str.get(R.string.gui_key_backspace)) { tapKey(Keysym.BACKSPACE) }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (n in 1..12) {
                        UnifiedKeyChip("F$n") { tapKey(Keysym.f(n)) }
                    }
                }
            }
        }

        if (showApps) {
            UnifiedModalBottomSheet(
                onDismissRequest = { showApps = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 24.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            Str.get(R.string.gui_apps_title),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f)
                        )
                        if (loadingApps) {
                            UnifiedCircularProgressIndicator(
                                modifier = Modifier
                                    .padding(end = 8.dp)
                                    .size(18.dp)
                            )
                        }
                        UnifiedButton(
                            text = Str.get(R.string.gui_refresh),
                            icon = Icons.Default.Refresh,
                            size = com.UIN.Tool.ui.components.unified.ButtonSize.Small,
                            variant = ButtonVariant.Text,
                            enabled = !loadingApps,
                            onClick = {
                                loadingApps = true
                                scope.launch {
                                    desktopApps = GuiSessionManager
                                        .listApps(context, session.backend, refresh = true)
                                    loadingApps = false
                                }
                            }
                        )
                    }
                    if (session.mode != GuiMode.DESKTOP) {
                        Text(
                            Str.get(R.string.gui_program_same_display),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    UnifiedTextField(
                        value = appQuery,
                        onValueChange = { appQuery = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        label = Str.get(R.string.gui_apps_search),
                        placeholder = Str.get(R.string.gui_apps_search_hint),
                        leadingIcon = Icons.Default.Search
                    )
                    when {
                        loadingApps && desktopApps.isEmpty() -> {
                            UnifiedCircularProgressIndicator(modifier = Modifier.padding(vertical = 24.dp))
                        }
                        desktopApps.isEmpty() -> {
                            UnifiedBodyText(
                                Str.get(R.string.gui_apps_empty),
                                modifier = Modifier.padding(vertical = 16.dp)
                            )
                        }
                        filteredApps.isEmpty() -> {
                            UnifiedBodyText(
                                Str.get(R.string.gui_apps_no_match),
                                modifier = Modifier.padding(vertical = 16.dp)
                            )
                        }
                        else -> {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 420.dp)
                            ) {
                                items(filteredApps, key = { "${it.name}|${it.exec}" }) { app ->
                                    UnifiedCard(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp),
                                        onClick = {
                                            GuiSessionManager.markRecentApp(
                                                context, session.backend, app.key
                                            )
                                            val ok = GuiSessionManager.launchInSession(
                                                context,
                                                app.exec,
                                                app.name
                                            )
                                            if (!ok) {
                                                AppToast.show(context, Str.get(R.string.gui_program_launch_failed))
                                            }
                                            showApps = false
                                        }
                                    ) {
                                        Text(app.name, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            app.exec,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontFamily = FontFamily.Monospace,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (confirmStop) {
            UnifiedDialog(
                onDismissRequest = { confirmStop = false },
                title = Str.get(R.string.gui_stop_session),
                content = {
                    Text(
                        Str.get(R.string.gui_stop_confirm),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                confirmButton = {
                    UnifiedButton(
                        text = Str.get(R.string.gui_stop_session),
                        variant = ButtonVariant.Destructive,
                        onClick = {
                            confirmStop = false
                            GuiSessionManager.stop()
                            onExit()
                        }
                    )
                },
                dismissButton = {
                    UnifiedButton(
                        text = Str.get(R.string.gui_cancel),
                        variant = ButtonVariant.Outlined,
                        onClick = { confirmStop = false }
                    )
                }
            )
        }
    }
}

@Composable
private fun StatusCard(
    title: String,
    detail: String?,
    primaryText: String,
    onPrimary: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // 会话状态卡也走统一卡片：盖在远端画面上，必须用不透明 surface，避免透出桌面内容。
    UnifiedCard(
        modifier = modifier.padding(horizontal = 24.dp),
        variant = CardVariant.Filled,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        UnifiedTitleText(
            title,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
        )
        if (!detail.isNullOrBlank()) {
            Text(
                detail,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 180.dp)
                    .padding(top = 8.dp)
                    .verticalScroll(rememberScrollState())
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            UnifiedButton(
                text = primaryText,
                variant = ButtonVariant.Primary,
                onClick = onPrimary
            )
            UnifiedButton(
                text = Str.get(R.string.gui_back_to_launcher),
                variant = ButtonVariant.Outlined,
                onClick = onBack
            )
        }
    }
}

/** 展开后的工具栏停靠方向：靠边时排成横向/纵向长条，停在屏幕中间时用网格。 */
private enum class ToolbarDock { TOP, BOTTOM, LEFT, RIGHT, GRID }

private fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return current as? Activity
}
