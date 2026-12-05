package com.UIN.Tool.ui.screen.gui

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.mutableStateOf
import androidx.core.view.WindowCompat
import com.UIN.Tool.gui.GuiBackendKind
import com.UIN.Tool.gui.GuiLaunchRequest
import com.UIN.Tool.gui.GuiMode
import com.UIN.Tool.gui.GuiSessionManager
import com.UIN.Tool.ui.theme.UINToolTheme

/** GUI 桌面入口：启动器 + VNC 查看器都在这里。 */
class GuiActivity : AppCompatActivity() {

    companion object {
        private const val EXTRA_MODE = "gui_mode"
        private const val EXTRA_TITLE = "gui_title"
        private const val EXTRA_COMMAND = "gui_command"
        private const val EXTRA_WIDTH = "gui_width"
        private const val EXTRA_HEIGHT = "gui_height"
        private const val EXTRA_BACKEND = "gui_backend"

        /** 打开启动器，可指定默认选中的后端。 */
        fun start(context: Context, backend: GuiBackendKind? = null) {
            val intent = Intent(context, GuiActivity::class.java)
            if (backend != null) intent.putExtra(EXTRA_BACKEND, backend.name)
            if (context !is android.app.Activity) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }

        /**
         * 直接启动一个会话（外部入口用）。file 已由调用方拼进 command。
         * 插件走 `callHost('x11', ...)`：会话由宿主先起好，这里只负责打开页面。
         */
        fun open(
            context: Context,
            mode: GuiMode,
            title: String,
            command: String,
            width: Int,
            height: Int,
            backend: GuiBackendKind? = null,
        ) {
            val intent = Intent(context, GuiActivity::class.java).apply {
                putExtra(EXTRA_MODE, if (mode == GuiMode.DESKTOP) "desktop" else "app")
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_COMMAND, command)
                putExtra(EXTRA_WIDTH, width)
                putExtra(EXTRA_HEIGHT, height)
                if (backend != null) putExtra(EXTRA_BACKEND, backend.name)
                if (context !is android.app.Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(intent)
        }
    }

    /** singleTop 下再次打开会把新意图送到 onNewIntent，这里让它驱动页面。 */
    private var request = mutableStateOf<GuiLaunchRequest?>(null)
    private var preferredBackend = mutableStateOf<GuiBackendKind?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 查看器要整屏显示远端画面：内容画到系统栏与刘海下面，系统栏由查看器自己隐藏。
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        request.value = parseRequest(intent)
        preferredBackend.value = parseBackend(intent)
        setContent {
            UINToolTheme {
                GuiScreen(
                    initialRequest = request.value,
                    initialBackend = preferredBackend.value,
                    onExit = { finish() }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        request.value = parseRequest(intent)
        preferredBackend.value = parseBackend(intent)
    }

    private fun parseBackend(intent: Intent?): GuiBackendKind? {
        val raw = intent?.getStringExtra(EXTRA_BACKEND) ?: return null
        return runCatching { GuiBackendKind.valueOf(raw) }.getOrNull()
    }

    private fun parseRequest(intent: Intent?): GuiLaunchRequest? {
        if (intent == null) return null
        val mode = if (intent.getStringExtra(EXTRA_MODE) == "desktop") GuiMode.DESKTOP else null
        val command = intent.getStringExtra(EXTRA_COMMAND).orEmpty()
        if (mode == null && command.isEmpty()) return null
        // 外部入口没显式指定尺寸时，沿用启动器里记住的分辨率。
        val saved = GuiSessionManager.savedResolution(this)
        return GuiLaunchRequest(
            mode = mode ?: GuiMode.APP,
            title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
                .ifEmpty { getString(com.UIN.Tool.R.string.gui_desktop_title) },
            command = command,
            width = intent.getIntExtra(EXTRA_WIDTH, 0).takeIf { it > 0 }
                ?: saved?.first ?: 1920,
            height = intent.getIntExtra(EXTRA_HEIGHT, 0).takeIf { it > 0 }
                ?: saved?.second ?: 1080,
            backend = parseBackend(intent),
        )
    }

    // 退出页面不停会话：首次安装 / 桌面要在后台继续跑（前台通知保活），
    // 回来时 GuiScreen 直接接上同一个会话。停止入口在查看器工具栏和通知栏。
}
