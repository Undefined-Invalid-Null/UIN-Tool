package com.UIN.Tool.terminal

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.view.GravityCompat
import androidx.core.view.WindowCompat
import androidx.drawerlayout.widget.DrawerLayout
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.UIN.Tool.R
import com.UIN.Tool.log.Logger
import com.UIN.Tool.plugin.ProotContainerManager
import com.UIN.Tool.proot.ProotInstaller
import com.UIN.Tool.proot.ProotRuntime
import com.UIN.Tool.proot.RootfsManager
import com.UIN.Tool.terminal.TerminalColors
import com.UIN.Tool.terminal.TerminalSession
import com.UIN.Tool.terminal.TerminalSessionClient
import com.UIN.Tool.terminal.TextStyle
import com.UIN.Tool.ui.components.unified.UnifiedButton
import com.UIN.Tool.ui.components.unified.UnifiedCard
import com.UIN.Tool.ui.components.unified.UnifiedDialog
import com.UIN.Tool.ui.components.unified.UnifiedIconButton
import com.UIN.Tool.ui.components.unified.UnifiedTextField
import com.UIN.Tool.ui.components.unified.ButtonVariant
import com.UIN.Tool.ui.theme.DarkBackground
import com.UIN.Tool.ui.theme.DarkSurface
import com.UIN.Tool.ui.theme.DarkSurfaceVariant
import com.UIN.Tool.ui.theme.DarkTextPrimary
import com.UIN.Tool.ui.theme.DarkTextSecondary
import com.UIN.Tool.ui.theme.DarkPrimaryGray
import com.UIN.Tool.ui.theme.DarkOutline
import com.UIN.Tool.ui.theme.UINToolTheme
import androidx.compose.ui.graphics.toArgb
import com.UIN.Tool.utils.Str
import com.UIN.Tool.view.TerminalView
import com.UIN.Tool.view.TerminalViewClient
import java.io.File
import com.UIN.Tool.utils.AppToast
import com.UIN.Tool.utils.UIConfig

class SimpleTerminalActivity : AppCompatActivity() {


    private var terminalView: TerminalView? = null
    private var drawerLayout: DrawerLayout? = null
    private var statusText: TextView? = null
    private var extraKeysContainer: SwipeRevealLayout? = null
    private var terminalInputRow: LinearLayout? = null
    private var terminalInputField: EditText? = null
    private var terminalInputSend: TextView? = null
    private var terminalInputHide: TextView? = null
    private var lastInputSendAt = 0L
    private var suppressInputWatcher = false
    private var dialogHost: ComposeView? = null

    private val sessions = mutableListOf<TerminalSession>()
    private var currentSessionIndex = -1
    private var currentSession: TerminalSession? = null

    private var ctrlPressed = false
    private var altPressed = false
    private var ctrlButton: TextView? = null
    private var altButton: TextView? = null
    private var textSizePx = 28
    private var sessionCounter = 0
    // D-21：会话名原先按列表下标（position）做 key，closeSession 删一条后
    // 后面的名字全部错位到别的会话 → 改用会话唯一句柄 mHandle
    private val sessionNames = mutableMapOf<String, String>()

    // ==================== Theme Colors ====================
    // j.txt 第 1 条：终端画布也跟随 App 背景，文字 / 光标同步换成主题前景色，
    // 不再固定深色。工具栏、侧边栏、按键条继续用同一套主题配色。
    private var colorBackground = DarkBackground.toArgb()
    private var colorSurface = DarkSurface.toArgb()
    private var colorSurfaceVariant = DarkSurfaceVariant.toArgb()
    private var colorTextPrimary = DarkTextPrimary.toArgb()
    private var colorTextSecondary = DarkTextSecondary.toArgb()
    private var colorPrimary = DarkPrimaryGray.toArgb()
    private var colorOutline = DarkOutline.toArgb()
    private var colorOnPrimary = Color.WHITE
    private var isDarkTheme = true

    /** 读取 UI 个性化里的当前配色；读不到就沿用深色兜底。 */
    private fun resolveThemeColors() {
        if (!UIConfig.isInitialized()) return
        val dark = UIConfig.shouldUseDarkTheme()
        isDarkTheme = dark
        fun color(key: String, fallback: Int): Int = runCatching {
            Color.parseColor(UIConfig.getColorStringForMode(key, dark))
        }.getOrDefault(fallback)
        colorBackground = color("background", colorBackground)
        colorSurface = color("surface", colorSurface)
        colorSurfaceVariant = color("surface_variant", colorSurfaceVariant)
        colorTextPrimary = color("text_primary", colorTextPrimary)
        colorTextSecondary = color("text_secondary", colorTextSecondary)
        colorPrimary = color("primary", colorPrimary)
        colorOutline = color("divider", colorOutline)
        colorOnPrimary = color("text_primary_inverse", colorOnPrimary)
    }

    private val terminalViewClient = object : TerminalViewClient {
        override fun onScale(scale: Float): Float {
            if (scale > 1.06f) changeTextSize(2) else if (scale < 0.94f) changeTextSize(-2)
            return 1.0f
        }
        override fun onSingleTapUp(e: MotionEvent?) { showSoftKeyboard() }
        override fun shouldBackButtonBeMappedToEscape(): Boolean = false
        override fun shouldUseCtrlSpaceWorkaround(): Boolean = false
        override fun isTerminalViewSelected(): Boolean = true
        override fun copyModeChanged(copyMode: Boolean) = Unit
        override fun onKeyDown(keyCode: Int, e: KeyEvent?, session: TerminalSession?): Boolean {
            if (keyCode == KeyEvent.KEYCODE_ENTER && session != null && !session.isRunning) {
                finish()
                return true
            }
            return false
        }
        override fun onKeyUp(keyCode: Int, e: KeyEvent?): Boolean = false
        override fun onLongPress(event: MotionEvent?): Boolean = false
        override fun readControlKey(): Boolean {
            val v = ctrlPressed; ctrlPressed = false; updateModifierButtons(); return v
        }
        override fun readAltKey(): Boolean {
            val v = altPressed; altPressed = false; updateModifierButtons(); return v
        }
        override fun readShiftKey(): Boolean = false
        override fun readFnKey(): Boolean = false
        override fun onCodePoint(codePoint: Int, ctrlDown: Boolean, session: TerminalSession?): Boolean = false
        override fun shouldEnforceCharBasedInput(): Boolean = false
        override fun onEmulatorSet() = Unit
        override fun logError(tag: String?, msg: String?) { Logger.e(tag ?: "TerminalView", msg ?: "") }
        override fun logWarn(tag: String?, msg: String?) { Logger.w(tag ?: "TerminalView", msg ?: "") }
        override fun logInfo(tag: String?, msg: String?) { Logger.i(tag ?: "TerminalView", msg ?: "") }
        override fun logDebug(tag: String?, msg: String?) { Logger.d(tag ?: "TerminalView", msg ?: "") }
        override fun logVerbose(tag: String?, msg: String?) {}
        override fun logStackTraceWithMessage(tag: String?, msg: String?, e: Exception?) { Logger.e(tag ?: "TerminalView", msg ?: "", e) }
        override fun logStackTrace(tag: String?, e: Exception?) { Logger.e(tag ?: "TerminalView", "error", e) }
    }

    private val terminalSessionClient = object : TerminalSessionClient {
        override fun onTextChanged(changedSession: TerminalSession) {
            terminalView?.onScreenUpdated()
        }
        override fun onTitleChanged(changedSession: TerminalSession) {
            updateStatus()
            updateSessionList()
        }
        override fun onSessionFinished(finishedSession: TerminalSession) {
            Logger.i(TAG, "Session finished exit=${finishedSession.exitStatus}")
            updateStatus()
            updateSessionList()
        }
        override fun onCopyTextToClipboard(session: TerminalSession, text: String?) {
            val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("terminal selection", text.orEmpty()))
            com.UIN.Tool.utils.AppToast.success(this@SimpleTerminalActivity, getString(R.string.copied_to_clipboard))
        }
        override fun onPasteTextFromClipboard(session: TerminalSession?) { pasteFromClipboard() }
        override fun onBell(session: TerminalSession) = Unit
        override fun onColorsChanged(session: TerminalSession) = Unit
        override fun onTerminalCursorStateChange(state: Boolean) = Unit
        override fun setTerminalShellPid(session: TerminalSession, pid: Int) {
            Logger.i(TAG, "Session pid=$pid")
            updateStatus()
        }
        override fun getTerminalCursorStyle(): Int = 0
        override fun logError(tag: String?, msg: String?) {}
        override fun logWarn(tag: String?, msg: String?) {}
        override fun logInfo(tag: String?, msg: String?) {}
        override fun logDebug(tag: String?, msg: String?) {}
        override fun logVerbose(tag: String?, msg: String?) {}
        override fun logStackTraceWithMessage(tag: String?, msg: String?, e: Exception?) {}
        override fun logStackTrace(tag: String?, e: Exception?) {}
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        resolveThemeColors()
        applyTerminalPalette()
        window.statusBarColor = colorBackground
        window.navigationBarColor = colorBackground
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !isDarkTheme
            isAppearanceLightNavigationBars = !isDarkTheme
        }
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)

        // 读取外部传入的命令（CUI 插件使用）
        intentCommand = intent.getStringExtra(EXTRA_COMMAND)

        setContentView(R.layout.terminal_activity_layout)
        bindViews()
        setupToolbar()
        setupExtraKeys()
        setupTerminalInput()
        setupSidebar()
        setupDialogHost()
        applyChrome()

        // 环境检查（prepareRuntime）在 startSession 内统一执行
        startNewSession()
    }

    override fun onResume() {
        super.onResume()
        val before = themeSignature()
        resolveThemeColors()
        if (before != themeSignature()) {
            // 从设置页改完深浅色或主题色再回来：外围 chrome、侧栏与终端
            // 调色板一起换，不用退出终端页。
            window.statusBarColor = colorBackground
            window.navigationBarColor = colorBackground
            WindowCompat.getInsetsController(window, window.decorView).apply {
                isAppearanceLightStatusBars = !isDarkTheme
                isAppearanceLightNavigationBars = !isDarkTheme
            }
            applyChrome()
            setupSidebar()
            applyTerminalPalette()
            updateStatus()
        }
    }

    /** 当前主题配色 + 深浅色标记，用来判断从设置页回来时是否需要整体重刷。 */
    private fun themeSignature(): Int = listOf(
        colorBackground,
        colorSurface,
        colorSurfaceVariant,
        colorTextPrimary,
        colorTextSecondary,
        colorPrimary,
        colorOutline,
        colorOnPrimary,
        if (isDarkTheme) 1 else 0
    ).hashCode()

    override fun onDestroy() {
        sessions.forEach { it.finishIfRunning() }
        sessions.clear()
        super.onDestroy()
    }

    /**
     * 把 App 主题写进终端调色板：
     * - 背景 = 当前背景色，默认前景 = 当前正文色，光标 = 主题色；
     * - 浅色主题下再把终端自带的白色 / 亮色压暗，避免白字白底。
     */
    private fun applyTerminalPalette() {
        val palette = TerminalColors.COLOR_SCHEME.mDefaultColors
        System.arraycopy(defaultTerminalPalette, 0, palette, 0, palette.size)
        palette[TextStyle.COLOR_INDEX_FOREGROUND] = colorTextPrimary
        palette[TextStyle.COLOR_INDEX_BACKGROUND] = colorBackground
        // 光标块要和正文一样醒目；主题色在深色背景下可能偏暗，这里用正文色。
        palette[TextStyle.COLOR_INDEX_CURSOR] = colorTextPrimary
        if (!isDarkTheme) {
            for (i in 0 until 16) {
                val c = palette[i]
                if (TerminalColors.getPerceivedBrightnessOfColor(c) > 150) {
                    palette[i] = darkenForLightBackground(c)
                }
            }
            palette[TextStyle.COLOR_INDEX_FOREGROUND] = colorTextPrimary
        }
        // 已经存在的会话持有自己的调色板副本，需要重置一次才会看到新颜色。
        sessions.forEach { it.emulator?.mColors?.reset() }
        terminalView?.invalidate()
    }

    private fun darkenForLightBackground(color: Int): Int {
        val factor = 0.55f
        return Color.argb(
            Color.alpha(color),
            (Color.red(color) * factor).toInt().coerceIn(0, 255),
            (Color.green(color) * factor).toInt().coerceIn(0, 255),
            (Color.blue(color) * factor).toInt().coerceIn(0, 255)
        )
    }

    private fun prepareRuntime(): Boolean {
        if (!ProotInstaller.isInstalled(this)) {
            showError(getString(R.string.terminal_proot_not_installed))
            return false
        }
        val name = RootfsManager.getDefaultContainer(this)
        if (!RootfsManager.isContainerReady(this, name)) {
            showError(getString(R.string.terminal_container_not_ready))
            return false
        }
        return true
    }

    private fun bindViews() {
        terminalView = findViewById(R.id.terminal_view)
        drawerLayout = findViewById(R.id.terminal_drawer)
        statusText = findViewById(R.id.terminal_status_text)
        extraKeysContainer = findViewById(R.id.extra_keys_container)
        terminalInputRow = findViewById(R.id.terminal_input_row)
        terminalInputField = findViewById(R.id.terminal_input_field)
        terminalInputSend = findViewById(R.id.terminal_input_send)
        terminalInputHide = findViewById(R.id.terminal_input_hide)
        extraKeysContainer?.apply {
            onSwipeLeft = { showTerminalInput() }
            onSwipeRight = { hideTerminalInput() }
        }

        terminalView?.apply {
            setBackgroundColor(colorBackground)
            setTextSize(textSizePx)
            // D-22：常亮改为「有活动会话才常亮」，全会话退出/挂掉后不再耗电
            keepScreenOn = sessions.any { it.isRunning }
            isFocusable = true
            isFocusableInTouchMode = true
            setTerminalViewClient(terminalViewClient)
        }
        updateStatus()
    }

    /** 工具栏 / 侧边栏 / 按键条统一成当前主题。 */
    private fun applyChrome() {
        drawerLayout?.setBackgroundColor(colorBackground)
        findViewById<View>(R.id.terminal_main)?.setBackgroundColor(colorBackground)
        terminalView?.setBackgroundColor(colorBackground)
        findViewById<View>(R.id.terminal_toolbar)?.setBackgroundColor(colorSurface)
        extraKeysContainer?.setBackgroundColor(colorSurface)
        // 侧栏圆角与配色由 Compose 内部绘制，View 层保持透明。
        findViewById<View>(R.id.terminal_sidebar)?.setBackgroundColor(Color.TRANSPARENT)
        statusText?.setTextColor(colorTextSecondary)
        (findViewById<TextView>(R.id.terminal_close_button))?.setTextColor(colorPrimary)
        applyTerminalInputChrome()
    }

    private fun setupToolbar() {
        styleToolbarButton(findViewById(R.id.terminal_close_button)) { finish() }
    }

    private fun setupDialogHost() {
        if (dialogHost != null) return
        dialogHost = ComposeView(this).apply {
            setContent {
                UINToolTheme(fillBackground = false) {
                    TerminalDialogHost()
                }
            }
        }
        val rootView = findViewById<ViewGroup>(android.R.id.content)
        rootView.addView(
            dialogHost,
            ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        )
        dialogHost?.bringToFront()
    }

    private var showRenameDialog by mutableStateOf(false)
    private var renamePosition by mutableStateOf(0)
    private var renameHandle by mutableStateOf<String?>(null)
    private var renameText by mutableStateOf("")

    @Composable
    private fun TerminalDialogHost() {
        if (showRenameDialog) {
            UnifiedDialog(
                onDismissRequest = {
                    showRenameDialog = false
                },
                title = Str.get(R.string.terminal_rename_session),
                content = {
                    Column {
                        Text(
                            text = Str.get(R.string.terminal_session_number, renamePosition + 1),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        UnifiedTextField(
                            value = renameText,
                            onValueChange = { renameText = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = Str.get(R.string.terminal_rename_session)
                        )
                    }
                },
                confirmButton = {
                    UnifiedButton(
                        text = Str.get(R.string.ok_2),
                        onClick = {
                            val newName = renameText.trim()
                            if (newName.isNotEmpty()) {
                                renameHandle?.let { sessionNames[it] = newName }
                                updateSessionList()
                                updateStatus()
                            }
                            showRenameDialog = false
                        },
                        modifier = Modifier.weight(1f)
                    )
                },
                dismissButton = {
                    UnifiedButton(
                        text = Str.get(R.string.cancel),
                        onClick = { showRenameDialog = false },
                        variant = ButtonVariant.Outlined,
                        modifier = Modifier.weight(1f)
                    )
                }
            )
        }
    }

    private fun setupSidebar() {
        findViewById<ComposeView>(R.id.terminal_sidebar)?.setContent {
            UINToolTheme(fillBackground = false, syncWindowBars = false) {
                TerminalSidebar()
            }
        }
    }

    private data class SidebarSession(
        val handle: String,
        val title: String,
        val index: Int,
        val selected: Boolean
    )

    private val sessionItems = mutableStateListOf<SidebarSession>()

    @Composable
    private fun TerminalSidebar() {
        Column(
            modifier = Modifier
                .fillMaxSize()
                // 右侧圆角贴着终端主界面，抽屉占满整个内容高度。
                .background(
                    MaterialTheme.colorScheme.surface,
                    RoundedCornerShape(topEnd = 20.dp, bottomEnd = 20.dp)
                )
                .padding(horizontal = 12.dp, vertical = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = Str.get(R.string.terminal_sessions),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                UnifiedIconButton(
                    icon = Icons.Default.Add,
                    onClick = {
                        startNewSession()
                        drawerLayout?.closeDrawers()
                    },
                    contentDescription = Str.get(R.string.terminal_new_session),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(sessionItems, key = { it.handle }) { item ->
                    UnifiedCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            switchSession(item.index)
                            drawerLayout?.closeDrawers()
                        },
                        onLongClick = { openRename(item.index, item.handle, item.title) },
                        containerColor = if (item.selected) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                        } else null,
                        // 会话行只放一行标题 + 关闭键，收紧内边距后高度明显更矮。
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (item.selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.weight(1f)
                            )
                            UnifiedIconButton(
                                icon = Icons.Default.Close,
                                onClick = { closeSession(item.index) },
                                contentDescription = Str.get(R.string.close),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                iconSize = 16.dp,
                                modifier = Modifier.requiredSize(32.dp)
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            UnifiedButton(
                text = Str.get(R.string.terminal_new_session),
                onClick = {
                    startNewSession()
                    drawerLayout?.closeDrawers()
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    private fun openRename(index: Int, handle: String, title: String) {
        renamePosition = index
        renameHandle = handle
        renameText = sessionNames[handle] ?: title
        showRenameDialog = true
    }

    private fun updateSessionList() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            // 会话标题 / 退出回调来自读线程，Compose 状态与 UI 统一回主线程改。
            runOnUiThread { updateSessionList() }
            return
        }
        sessionItems.clear()
        sessions.forEachIndexed { index, session ->
            val displayName = sessionNames[session.mHandle]
                ?: getString(R.string.terminal_session_number, index + 1)
            sessionItems.add(
                SidebarSession(
                    handle = session.mHandle,
                    title = displayName,
                    index = index,
                    selected = index == currentSessionIndex
                )
            )
        }
    }

    /** 会话启动前的阻塞计算结果（D-02：必须在 IO 线程构建） */
    private class SessionPlan(
        val command: String?,
        val shellPath: String,
        val cwd: String,
        val args: Array<String>,
        val env: Array<String>
    )

    fun startNewSession() {
        // D-20：intentCommand 只生效一次，否则后续每次新建会话都会重复执行插件命令
        val command = intentCommand?.takeIf { it.isNotBlank() }
        intentCommand = null
        startSession(command)
    }

    /**
     * D-02：proot 参数构建与 buildInteractiveShell 内部的 chmod(waitFor) +
     * find 全树扫描原先在主线程执行，新建会话必然卡顿（低端机接近 ANR）。
     * 拆成两段：IO 线程做计算，再回主线程创建会话并绑定 UI。
     */
    private fun startSession(command: String?) {
        if (!prepareRuntime()) return
        lifecycleScope.launch(Dispatchers.IO) {
            val plan = try {
                buildSessionPlan(command)
            } catch (e: Exception) {
                Logger.e(TAG, "build session plan failed: ${e.message}", e)
                withContext(Dispatchers.Main) {
                    val message = getString(R.string.terminal_session_start_failed, e.message ?: e.toString())
                    AppToast.showLong(this@SimpleTerminalActivity, message)
                }
                return@launch
            }
            withContext(Dispatchers.Main) { createSession(plan) }
        }
    }

    private fun buildSessionPlan(command: String?): SessionPlan {
        val containerName = RootfsManager.getDefaultContainer(this)
        val rootfsDir = RootfsManager.rootfsDir(this, containerName).canonicalFile
        val prootTmpDir = File(cacheDir, "proot_tmp").apply { mkdirs() }.absolutePath

        val cmd = if (!command.isNullOrBlank()) {
            // D-19：CUI 分支原先手工重复拼装 proot 参数，**漏掉 FakeSysdata 挂载**
            // （容器内 /proc/stat、/sys/fs/selinux 缺失 → top/htop/apt 表现异常）。
            // 统一走 ProotRuntime.buildCommand，与交互式分支同一套参数。
            val config = ProotContainerManager.getConfig(this, containerName).copy(workingDir = "/")
            ProotRuntime.buildCommand(this, config, command)
        } else {
            ProotContainerManager.buildInteractiveShell(this, containerName)
        }
        val shellPath = cmd[0]
        val args = cmd.toTypedArray()
        val cwd = RootfsManager.rootfsDir(this, containerName).absolutePath

        // 环境变量通过 JNI env 参数传递（进程级），proot 直接继承
        val defaultEnv = ProotRuntime.getDefaultEnvWithL2s(rootfsDir)
        val mergedEnv = defaultEnv.toMutableMap().apply { put("PROOT_TMP_DIR", prootTmpDir) }
        val env = mergedEnv.map { (k, v) -> "$k=$v" }.toTypedArray()

        return SessionPlan(command, shellPath, cwd, args, env)
    }

    private fun createSession(plan: SessionPlan) {
        sessionCounter++
        activeSessionCommand = plan.command
        val session = TerminalSession(plan.shellPath, plan.cwd, plan.args, plan.env, 4000, terminalSessionClient)
        sessions.add(session)
        currentSessionIndex = sessions.size - 1
        currentSession = session
        clearTerminalInputDraft()

        terminalView?.attachSession(session)
        terminalView?.onScreenUpdated()
        terminalView?.requestFocus()
        updateModifierButtons()
        updateStatus()
        updateSessionList()
        Logger.i(TAG, "Started session #$sessionCounter (total=${sessions.size})")
    }

    private fun switchSession(index: Int) {
        if (index < 0 || index >= sessions.size) return
        currentSessionIndex = index
        currentSession = sessions[index]
        clearTerminalInputDraft()
        terminalView?.attachSession(sessions[index])
        terminalView?.onScreenUpdated()
        terminalView?.requestFocus()
        updateModifierButtons()
        updateStatus()
        updateSessionList()
    }

    private fun closeSession(index: Int) {
        if (index < 0 || index >= sessions.size) return
        val closing = sessions[index]
        closing.finishIfRunning()
        // D-21：按句柄清掉会话名，避免残留映射
        sessionNames.remove(closing.mHandle)
        sessions.removeAt(index)
        if (sessions.isEmpty()) {
            finish()
            return
        }
        val newIndex = index.coerceAtMost(sessions.size - 1)
        switchSession(newIndex)
    }

    private fun restartSession() {
        currentSession?.finishIfRunning()
        currentSession?.let { sessions.remove(it) }
        currentSession = null
        // 重启沿用当前会话的命令（intentCommand 已一次性消费，见 D-20）
        startSession(activeSessionCommand)
    }

    private fun setupExtraKeys() {
        val container = extraKeysContainer ?: return
        container.removeAllViews()
        ctrlButton = null
        altButton = null

        val row1 = listOf(
            ExtraKeyDef("ESC", "\u001b"),
            ExtraKeyDef("/", "/"),
            ExtraKeyDef("\u2014", "-"),
            ExtraKeyDef("HOME", "\u001b[H"),
            ExtraKeyDef("\u2191", "\u001b[A"),
            ExtraKeyDef("END", "\u001b[F"),
            ExtraKeyDef("PGUP", "\u001b[5~"),
        )
        val row2 = listOf(
            ExtraKeyDef("\u21E5", "\t"),
            ExtraKeyDef("CTRL", isCtrl = true),
            ExtraKeyDef("ALT", isAlt = true),
            ExtraKeyDef("\u2190", "\u001b[D"),
            ExtraKeyDef("\u2193", "\u001b[B"),
            ExtraKeyDef("\u2192", "\u001b[C"),
            ExtraKeyDef("PGDN", "\u001b[6~"),
        )

        container.addView(createKeyRow(row1))
        container.addView(View(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(3))
        })
        container.addView(createKeyRow(row2))
    }

    /**
     * 底部按键条向左滑动后显示的命令输入框。
     *
     * 使用系统普通键盘，长命令自动换行、最多显示 5 行（再多就内部滚动）。
     * 按回车把内容送到当前会话（内部换行统一成 \r，结尾补一个 \r），
     * 输入框保留焦点和键盘，方便连续输入多条命令。
     */
    private fun setupTerminalInput() {
        val field = terminalInputField ?: return
        // 多行显示但不接受「回车换行」：回车始终是发送，多行只用于长命令折行。
        field.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        field.imeOptions = EditorInfo.IME_ACTION_SEND or EditorInfo.IME_FLAG_NO_EXTRACT_UI
        field.maxLines = 5
        field.minLines = 1
        field.setHint(R.string.terminal_input_hint)
        // 有些输入法把回车当换行提交（尤其多行输入框），这里兜底按发送处理。
        field.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                if (suppressInputWatcher) return
                val text = s?.toString().orEmpty()
                if (text.indexOf('\n') < 0 && text.indexOf('\r') < 0) return
                sendTerminalInput()
            }
        })
        field.setOnEditorActionListener { _, actionId, event ->
            val enterPressed = event != null && event.keyCode == KeyEvent.KEYCODE_ENTER
            if (actionId == EditorInfo.IME_ACTION_SEND ||
                actionId == EditorInfo.IME_ACTION_DONE ||
                enterPressed
            ) {
                sendTerminalInput()
                true
            } else {
                false
            }
        }
        field.setOnKeyListener { _, keyCode, event ->
            if (keyCode == KeyEvent.KEYCODE_ENTER) {
                if (event.action == KeyEvent.ACTION_DOWN) sendTerminalInput()
                true
            } else {
                false
            }
        }
        terminalInputSend?.setOnClickListener { sendTerminalInput() }
        terminalInputHide?.setOnClickListener { hideTerminalInput() }
        applyTerminalInputChrome()
    }

    private fun applyTerminalInputChrome() {
        terminalInputRow?.setBackgroundColor(colorSurface)
        terminalInputField?.apply {
            setTextColor(colorTextPrimary)
            setHintTextColor(colorTextSecondary)
            background = keyBackground(false, 8)
        }
        terminalInputSend?.apply {
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(colorPrimary)
            background = keyBackground(false, 8)
        }
        terminalInputHide?.apply {
            setTextColor(colorTextSecondary)
            background = keyBackground(false, 8)
        }
    }

    private fun showTerminalInput() {
        val row = terminalInputRow ?: return
        val field = terminalInputField ?: return
        if (row.visibility == View.VISIBLE) {
            field.requestFocus()
            return
        }
        row.animate().cancel()
        row.visibility = View.VISIBLE
        row.alpha = 0f
        row.translationY = dp(8).toFloat()
        row.animate().alpha(1f).translationY(0f).setDuration(160L).start()
        field.requestFocus()
        field.post {
            val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
            imm.showSoftInput(field, InputMethodManager.SHOW_IMPLICIT)
        }
    }

    private fun hideTerminalInput() {
        val row = terminalInputRow ?: return
        if (row.visibility != View.VISIBLE) return
        val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(terminalInputField?.windowToken, 0)
        row.animate().cancel()
        row.animate().alpha(0f).translationY(dp(8).toFloat()).setDuration(120L)
            .withEndAction {
                row.visibility = View.GONE
                row.alpha = 1f
                row.translationY = 0f
                terminalInputField?.clearFocus()
                terminalView?.requestFocus()
            }
            .start()
    }

    private fun sendTerminalInput() {
        val session = currentSession ?: return
        // 硬件回车与 IME 的发送动作可能同时回调，短暂去重避免发两遍。
        val now = SystemClock.uptimeMillis()
        if (now - lastInputSendAt < 120L) return
        lastInputSendAt = now
        val field = terminalInputField ?: return
        val raw = field.text?.toString().orEmpty()
        // 去掉结尾换行，避免「回车发送」时多送一条空命令；中间换行按多条命令发送。
        val normalized = raw.replace("\r\n", "\n")
            .replace('\r', '\n')
            .trimEnd('\n')
        session.write(normalized.replace('\n', '\r') + "\r")
        suppressInputWatcher = true
        try {
            field.setText("")
        } finally {
            suppressInputWatcher = false
        }
        field.requestFocus()
    }

    private fun clearTerminalInputDraft() {
        suppressInputWatcher = true
        try {
            terminalInputField?.setText("")
        } finally {
            suppressInputWatcher = false
        }
    }

    private fun createKeyRow(keys: List<ExtraKeyDef>): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        keys.forEach { key ->
            val button = keyButton(key.label) { handleExtraKey(key) }
            button.layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f).apply {
                marginStart = dp(1)
                marginEnd = dp(1)
            }
            if (key.isCtrl) ctrlButton = button
            if (key.isAlt) altButton = button
            addView(button)
        }
    }

    private fun handleExtraKey(key: ExtraKeyDef) {
        when {
            key.isCtrl -> ctrlPressed = !ctrlPressed
            key.isAlt -> altPressed = !altPressed
            else -> currentSession?.write(key.sequence)
        }
        updateModifierButtons()
        terminalView?.requestFocus()
    }

    private fun pasteFromClipboard() {
        val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        val clip = clipboard.primaryClip
        if (clip != null && clip.itemCount > 0) {
            val text = clip.getItemAt(0).coerceToText(this).toString()
            currentSession?.write(text)
        } else {
            com.UIN.Tool.utils.AppToast.info(this, getString(R.string.terminal_log_empty))
        }
        terminalView?.requestFocus()
    }

    private fun showSoftKeyboard() {
        terminalView?.requestFocusFromTouch()
        terminalView?.post {
            val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
            imm.restartInput(terminalView)
            imm.showSoftInput(terminalView, InputMethodManager.SHOW_IMPLICIT)
        }
    }

    private fun changeTextSize(deltaPx: Int) {
        textSizePx = (textSizePx + deltaPx).coerceIn(24, 72)
        terminalView?.setTextSize(textSizePx)
        updateStatus()
    }

    private fun updateStatus() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            runOnUiThread { updateStatus() }
            return
        }
        val name = currentSession?.mHandle?.let { sessionNames[it] }
            ?: getString(R.string.terminal_session_number, currentSessionIndex + 1)
        val s = currentSession
        statusText?.text = if (s != null && s.pid > 0) {
            getString(R.string.terminal_session_pid, "$name (${currentSessionIndex + 1}/${sessions.size})", "${s.pid}")
        } else {
            "$name (${currentSessionIndex + 1}/${sessions.size})"
        }
        // D-22：随会话状态同步常亮
        terminalView?.keepScreenOn = sessions.any { it.isRunning }
    }

    private fun showError(message: String) {
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(colorBackground)
            setPadding(dp(24), dp(24), dp(24), dp(24))
            addView(TextView(this@SimpleTerminalActivity).apply {
                text = message
                setTextColor(colorTextPrimary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                this@apply.gravity = Gravity.CENTER
            })
            addView(TextView(this@SimpleTerminalActivity).apply {
                text = getString(R.string.terminal_close)
                setTextColor(colorPrimary)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                this@apply.gravity = Gravity.CENTER
                setPadding(0, dp(20), 0, 0)
                setOnClickListener { finish() }
            })
        })
    }

    private fun styleToolbarButton(button: TextView, onClick: () -> Unit) {
        button.typeface = Typeface.DEFAULT_BOLD
        button.setTextColor(colorPrimary)
        button.gravity = Gravity.CENTER
        button.background = keyBackground(false, 8)
        button.isClickable = true
        button.isFocusable = true
        button.setOnClickListener { onClick() }
    }

    private fun keyButton(text: String, onClick: () -> Unit): TextView = TextView(this).apply {
        this.text = text
        setTextColor(colorTextPrimary)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        typeface = Typeface.MONOSPACE
        gravity = Gravity.CENTER
        background = keyBackground(false, 6)
        minimumWidth = dp(0)
        setPadding(dp(8), dp(6), dp(8), dp(6))
        isClickable = true
        isFocusable = true
        setOnClickListener { onClick() }
    }

    private fun keyBackground(active: Boolean, radiusDp: Int): android.graphics.drawable.Drawable {
        val shape = GradientDrawable().apply {
            setColor(if (active) colorPrimary else colorSurfaceVariant)
            cornerRadius = dp(radiusDp).toFloat()
            if (!active) setStroke(dp(1).coerceAtLeast(1), colorOutline)
        }
        val rippleColor = android.graphics.Color.argb(64, 0x8B, 0x94, 0x9E)
        return android.graphics.drawable.RippleDrawable(
            android.content.res.ColorStateList.valueOf(rippleColor),
            shape,
            null
        )
    }

    private fun updateModifierButtons() {
        ctrlButton?.let {
            it.background = keyBackground(ctrlPressed, 4)
            it.setTextColor(if (ctrlPressed) colorOnPrimary else colorTextPrimary)
        }
        altButton?.let {
            it.background = keyBackground(altPressed, 4)
            it.setTextColor(if (altPressed) colorOnPrimary else colorTextPrimary)
        }
    }

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics
    ).toInt()

    private data class ExtraKeyDef(
        val label: String,
        val sequence: String = "",
        val isCtrl: Boolean = false,
        val isAlt: Boolean = false
    )

    companion object {
        private const val TAG = "SimpleTerminalActivity"
        private const val EXTRA_COMMAND = "command"

        /** 进程内第一次加载时保存终端原始调色板，之后每次按主题重算。 */
        private val defaultTerminalPalette = TerminalColors.COLOR_SCHEME.mDefaultColors.copyOf()

        fun start(context: Context, command: String? = null) {
            val intent = Intent(context, SimpleTerminalActivity::class.java)
            if (!command.isNullOrBlank()) {
                intent.putExtra(EXTRA_COMMAND, command)
            }
            context.startActivity(intent)
        }
    }

    private var intentCommand: String? = null

    /** 当前会话的启动命令（CUI 插件用），重启会话时沿用；普通会话为 null */
    private var activeSessionCommand: String? = null
}
