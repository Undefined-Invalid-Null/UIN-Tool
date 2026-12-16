package com.UIN.Tool.plugin

import com.UIN.Tool.R
import com.UIN.Tool.utils.Str
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebChromeClient
import android.widget.FrameLayout
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.ComposeView

import com.UIN.Tool.core.di.ServiceLocator
import com.UIN.Tool.domain.model.PluginInfo
import com.UIN.Tool.log.Logger
import com.UIN.Tool.shared.termux.TermuxConstants.TERMUX_APP.RUN_COMMAND_SERVICE
import com.UIN.Tool.shared.termux.TermuxConstants.TERMUX_APP.TERMUX_SERVICE
import com.UIN.Tool.ui.components.unified.UnifiedConfirmDialog
import com.UIN.Tool.ui.components.unified.UnifiedDialog
import com.UIN.Tool.ui.components.unified.UnifiedDialogTextButton
import com.UIN.Tool.ui.components.unified.UnifiedDialogTextButtonDismiss
import com.UIN.Tool.ui.components.unified.UnifiedDialogTextButtonDestructive
import com.UIN.Tool.ui.components.unified.UnifiedDialogTextButtonNeutral
import com.UIN.Tool.ui.components.unified.UnifiedDialogTextButtonPrimary
import com.UIN.Tool.ui.components.unified.UnifiedInfoDialog
import com.UIN.Tool.ui.components.unified.UnifiedTextField
import com.UIN.Tool.ui.theme.AppDimens
import com.UIN.Tool.ui.theme.UINToolTheme
import com.UIN.Tool.constants.AppConstants as Constants
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.net.Proxy
import java.util.concurrent.TimeUnit
import com.UIN.Tool.utils.AppToast

class PluginHostActivity : AppCompatActivity() {

    companion object {
        private const val TAG = "PluginHostActivity"
        const val EXTRA_PLUGIN_ID = "plugin_id"
        const val EXTRA_INSTANCE_ID = "instance_id"
        /** 意图中转（openWith）传入的外部数据 JSON */
        const val EXTRA_OPEN_DATA = "open_data"
        /** 退出时回传给文件管理器的回执 Bundle（见 [PluginSession]） */
        const val EXTRA_PLUGIN_RESULT = "plugin_result"
        /**
         * 回执认领 token：文件管理器启动插件时带上，插件退出时原样带回。
         * 为空表示「直接打开插件」，没有人在等回执。
         */
        const val EXTRA_RESULT_TOKEN = "result_token"
        private const val KEY_PLUGIN_ID = "plugin_id"
        private const val KEY_INSTANCE_ID = "instance_id"
        private const val KEY_WEBVIEW_STATE = "webview_state"
        private const val KEY_PICK_SINGLE_CALLBACK = "pick_single_callback"
        private const val KEY_PICK_MULTIPLE_CALLBACK = "pick_multiple_callback"
        private const val KEY_PICK_DIRECTORY_CALLBACK = "pick_directory_callback"
        private const val KEY_SAVE_FILE_CALLBACK = "save_file_callback"
        private const val BACKEND_START_TIMEOUT = 15000L
        private const val BACKEND_START_TIMEOUT_PROOT = 90000L
        private const val REQUEST_CODE_PERMISSIONS = 1001

        private var instanceCounter = 0L

        /**
         * 生成一个全局唯一的实例 ID，用于多开隔离。
         * 同一插件可同时存在多个实例键（pluginId:instanceId）。
         */
        private fun generateInstanceId(pluginId: String): String {
            instanceCounter++
            return "inst-${System.currentTimeMillis()}-${instanceCounter}"
        }
    }

    private lateinit var container: FrameLayout
    private var currentPluginId: String = ""
    var currentInstanceId: String = ""
    private var currentInstanceKey: String = ""
    private var webView: WebView? = null
    /** 实际注入到 WebView 的 JS 桥实例（每次注入时更新），权限回调等路由到该实例 */
    private var injectedJsInterface: PluginJSInterface? = null
    private lateinit var pluginManager: PluginManager
    private var pluginInfo: PluginInfo? = null
    private var isDestroyed = false
    /** P0-3：当前 Web 插件实际加载的目录（私有镜像；老插件回退共享目录） */
    private var webRootDir: File? = null

    /** 意图中转传入的外部数据 JSON（openWith），供 JS / 原生插件读取 */
    private var openDataJson: String? = null

    /**
     * 本次会话的回执状态。Web 插件经 `UINPlugin.finish()`、原生插件经
     * `PluginContext.finish()` 写入，退出时随 `setResult` 交给文件管理器。
     */
    private var pluginSession: PluginSession? = null
    /** 结果只交付一次：finish() 与 onDestroy() 都可能走到这里 */
    private var resultDelivered = false
    /** 从文件管理器启动时带进来的回执 token（直接打开时为空） */
    private var resultToken: String? = null

    /**
     * Web 插件首次打开时的加载占位层。
     *
     * WebView 冷启动（初始化内核 + 解析 HTML）期间屏幕上什么都没有，深色主题下
     * 就是一片「黑屏」。铺一层与宿主背景同色的占位（进度圈 + 一行文字），
     * 页面首帧画出来就被 WebView 盖住，观感从「卡住」变成「在加载」。
     */
    private var loadingOverlay: View? = null

    /** 占位层的兜底计时器：onPageFinished 迟迟不来时也不能一直挡着页面 */
    private val mainHandler = Handler(Looper.getMainLooper())

    /** L-8：onPageFinished 的 300ms 延迟通知；销毁时统一取消，避免打到已销毁页面。 */
    private val backendReadyNotifyRunnable = Runnable {
        if (isFinishing || isDestroyed) return@Runnable
        if (isBackendReady) sendBackendReadyToWebView(backendPort)
        webView?.evaluateJavascript(
            "if (window._onUINPluginReady) window._onUINPluginReady();",
            null
        )
    }
    private val hideLoadingRunnable = Runnable { hideLoadingOverlay() }

/**
 * 后端实例键：按「实例」隔离（独立端口多开）。每个打开的插件实例拥有
 * 独立的后端进程与端口；插件级操作（卸载/全清）在 PluginBackendManager
 * 内按 keyToPluginIds 归组到该插件的全部实例键。
 *
 * CUI 例外：终端窗口独立于本 Activity 存活，后端不能随 Activity 一起释放，
 * 若仍按实例键启动，每打开一次就会多留一个后端进程和端口。CUI 固定用
 * pluginId 作键，重开时复用同一个后端，直到手动停止或 App 进程结束。
 */
private val backendKey: String
    get() = if (pluginInfo?.isCui() == true) currentPluginId
            else currentInstanceKey.ifEmpty { currentPluginId }

    /** backend 实际被当前实例持有时为 true，用于在 destroy 时决定停止/释放 */
    private var backendHeldByThisInstance = false
    /** 本实例实际 acquire 的后端键（onNewIntent 可换 pluginId，释放必须用 acquire 时的键） */
    private var heldBackendKey: String? = null

    private var pluginDialogRequest by mutableStateOf<PluginDialogRequest?>(null)
    private var dialogHost: ComposeView? = null
    private val pluginDialogQueue = ArrayDeque<PluginDialogRequest>()

    private var backendPort = 0
    private var isBackendReady = false
    private var isBackendStarting = false

    /**
     * 9.txt 第 5 条：从「应用信息 / Termux」返回后要重试后端。
     *
     * 未就绪弹窗把用户送去系统设置，回来时后端仍然是失败状态、页面停在空容器上，
     * 看起来就是白屏。这里记一个标记，onResume 时自动重走启动流程。
     */
    private var retryBackendOnResume = false
    /** 插件内容视图是否已挂到 container；返回时用它判断要不要补加载。 */
    private var pluginViewLoaded = false

    private var backendTimeoutHandler: Handler? = null
    private var backendTimeoutRunnable: Runnable? = null

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .proxy(Proxy.NO_PROXY)
        .build()

    // ==================== 内置文件选择器（插件 API 调用） ====================
    // 5.txt 第 6 条：插件 API 新增文件选择器能力。
    // 每个 launcher 对应一种选择模式，回调通过 injectedJsInterface 返回结果给 JS 插件。

    /** 当前等待结果的文件选择器回调 ID，按 launcher 类型分别记录。 */
    private var pickSingleFileCallbackId: String? = null
    private var pickMultipleFilesCallbackId: String? = null
    private var pickDirectoryCallbackId: String? = null
    private var saveFileCallbackId: String? = null

    private lateinit var pickSingleFileLauncher: ActivityResultLauncher<Array<String>>
    private lateinit var pickMultipleFilesLauncher: ActivityResultLauncher<Array<String>>
    private lateinit var pickDirectoryLauncher: ActivityResultLauncher<Uri?>
    private lateinit var saveFileLauncher: ActivityResultLauncher<String>

    /** 启动「选择单个文件」，mimeType 传任意类型或具体类型。 */
    fun pickFile(callbackId: String, mimeType: String) {
        pickSingleFileCallbackId = callbackId
        pickSingleFileLauncher.launch(arrayOf(mimeType))
    }

    /** 启动「选择多个文件」。 */
    fun pickFiles(callbackId: String, mimeTypes: Array<String>) {
        pickMultipleFilesCallbackId = callbackId
        pickMultipleFilesLauncher.launch(mimeTypes)
    }

    /** 启动「选择目录」。 */
    fun pickDirectory(callbackId: String) {
        pickDirectoryCallbackId = callbackId
        pickDirectoryLauncher.launch(null)
    }

    /** 启动「保存文件」。suggestedName 为建议文件名，mimeType 例如 "text/plain"。 */
    fun saveFile(callbackId: String, suggestedName: String, mimeType: String) {
        saveFileCallbackId = callbackId
        saveFileLauncher.launch(suggestedName)
    }

    private fun persistPickerPermission(uri: Uri, flags: Int) {
        runCatching { contentResolver.takePersistableUriPermission(uri, flags) }
            .onFailure { Logger.w(TAG, "cannot persist picker permission for $uri: ${it.message}") }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        Logger.separator(TAG)
        Logger.i(TAG, Str.get(R.string.pluginhostactivity_oncreate_called))
        Logger.separator(TAG)

        container = FrameLayout(this)
        container.layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        setContentView(container)

        // 窗口/容器底色与宿主主题对齐：WebView 与原生视图画出来之前，屏幕上露出的
        // 就是这层颜色。不设的话会先露出主题 windowBackground（深色下接近纯黑），
        // 看起来像「黑屏」而不是「在加载」。
        val hostBg = hostBackgroundColor()
        window.setBackgroundDrawable(ColorDrawable(hostBg))
        container.setBackgroundColor(hostBg)
        // 8.txt 第 4 条：插件窗口的系统栏颜色也要跟宿主动态主题一致，
        // 否则打开原生插件时状态栏/导航栏会突然变成另一套颜色。
        applyHostSystemBars()

        // 统一对话框宿主（Compose 覆盖层）：在 onCreate 即创建，
        // 使加载前的完整性提示也能使用宿主统一风格；自身透明且不拦截触摸。
        setupDialogHost()

        // 注册内置文件选择器 launcher（插件 API 调用）
        pickSingleFileLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            pickSingleFileCallbackId?.let { cbId ->
                pickSingleFileCallbackId = null
                uri?.let { persistPickerPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                injectedJsInterface?.sendFilePickerResult(cbId, uri?.toString())
            }
        }
        pickMultipleFilesLauncher = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
            pickMultipleFilesCallbackId?.let { cbId ->
                pickMultipleFilesCallbackId = null
                uris.forEach { persistPickerPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                injectedJsInterface?.sendFilePickerResults(
                    cbId,
                    uris.map { it.toString() }.takeIf { it.isNotEmpty() }
                )
            }
        }
        pickDirectoryLauncher = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            pickDirectoryCallbackId?.let { cbId ->
                pickDirectoryCallbackId = null
                uri?.let {
                    persistPickerPermission(
                        it,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                    )
                }
                injectedJsInterface?.sendFilePickerResult(cbId, uri?.toString())
            }
        }
        saveFileLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument()) { uri ->
            saveFileCallbackId?.let { cbId ->
                saveFileCallbackId = null
                uri?.let {
                    persistPickerPermission(
                        it,
                        Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                    )
                }
                injectedJsInterface?.sendFilePickerResult(cbId, uri?.toString())
            }
        }

        if (savedInstanceState != null) {
            currentPluginId = savedInstanceState.getString(KEY_PLUGIN_ID) ?: ""
            currentInstanceId = savedInstanceState.getString(KEY_INSTANCE_ID) ?: ""
            pickSingleFileCallbackId = savedInstanceState.getString(KEY_PICK_SINGLE_CALLBACK)
            pickMultipleFilesCallbackId = savedInstanceState.getString(KEY_PICK_MULTIPLE_CALLBACK)
            pickDirectoryCallbackId = savedInstanceState.getString(KEY_PICK_DIRECTORY_CALLBACK)
            saveFileCallbackId = savedInstanceState.getString(KEY_SAVE_FILE_CALLBACK)
        }
        if (currentPluginId.isEmpty()) {
            currentPluginId = intent.getStringExtra(EXTRA_PLUGIN_ID) ?: ""
        }
        if (currentInstanceId.isEmpty()) {
            currentInstanceId = intent.getStringExtra(EXTRA_INSTANCE_ID) ?: ""
        }
        // 意图中转数据（系统「用…打开」传入的文件/文本/URL）
        openDataJson = intent.getStringExtra(EXTRA_OPEN_DATA)
        Logger.i(TAG, "📥 外部打开数据: " + (if (openDataJson.isNullOrEmpty()) "无" else "有"))
        // 回执 token：只有从文件管理器进来才有，直接打开插件时为空
        resultToken = intent.getStringExtra(EXTRA_RESULT_TOKEN)

        Logger.i(TAG, "📦 currentPluginId: $currentPluginId")

        pluginSession = newPluginSession(currentPluginId)

        if (currentPluginId.isEmpty()) {
            Logger.e(TAG, Str.get(R.string.plugin_id_is_empty))
            AppToast.show(this, Str.get(R.string.plugin_id_must_not_be_empty))
            finish()
            return
        }

        if (currentInstanceId.isEmpty()) {
            currentInstanceId = generateInstanceId(currentPluginId)
        }
        currentInstanceKey = "$currentPluginId:$currentInstanceId"
        Logger.i(TAG, "🔑 currentInstanceKey: $currentInstanceKey")

        pluginManager = ServiceLocator.getPluginManager()
        pluginInfo = pluginManager.getPluginInfo(currentPluginId)

        // ========== ✅ 详细日志 ==========
        Logger.separator(TAG)
        Logger.i(TAG, "📌 pluginInfo == null: ${pluginInfo == null}")
        
        if (pluginInfo != null) {
            Logger.success(TAG, Str.get(R.string.plugininfo_exists))
            Logger.i(TAG, "   📌 pluginId: ${pluginInfo!!.pluginId}")
            Logger.i(TAG, "   📌 name: ${pluginInfo!!.name}")
            Logger.i(TAG, "   📌 uiType: '${pluginInfo!!.uiType}'")
            Logger.i(TAG, "   📌 backend: '${pluginInfo!!.backend}'")
            Logger.i(TAG, "   📌 backendAutoStart: ${pluginInfo!!.backendAutoStart}")
            Logger.i(TAG, "   📌 backendEntry: '${pluginInfo!!.backendEntry}'")
            Logger.i(TAG, "   📌 backendPort: ${pluginInfo!!.backendPort}")
            Logger.i(TAG, "   📌 hasBackend(): ${pluginInfo!!.hasBackend()}")
        } else {
            Logger.e(TAG, Str.get(R.string.plugininfo_is_null))
        }
        Logger.separator(TAG)

        if (pluginInfo == null) {
            Logger.e(TAG, Str.get(R.string.plugin_not_found_currentpluginid, currentPluginId))
            AppToast.show(this, Str.get(R.string.plugin_not_found_currentpluginid_2, currentPluginId))
            finish()
            return
        }

        // B4/P0-2：从快捷方式、文件管理器、插件列表等任何入口进来都要拦。
        // 任何文件被改/无法验证 → 先弹「忽略 / 卸载 / 退出」三选一；
        // 「忽略」记录当前指纹并放行，之后再改文件会重新提示。
        if (pluginManager.isPluginLoadBlocked(currentPluginId)) {
            Logger.w(TAG, "plugin integrity check failed, ask user: $currentPluginId")
            enqueuePluginDialog(
                PluginDialogRequest.IntegrityBlocked(
                    title = Str.get(R.string.plugin_integrity_tampered_title),
                    message = Str.get(R.string.plugin_integrity_tampered_message),
                    onIgnore = {
                        if (pluginManager.acceptPluginIntegrity(currentPluginId)) {
                            Logger.w(TAG, "user ignored integrity warning: $currentPluginId")
                            continuePluginStartup()
                        } else {
                            Logger.e(TAG, "accept current integrity state failed: $currentPluginId")
                            AppToast.showLong(this, Str.get(R.string.plugin_integrity_accept_failed))
                            finish()
                        }
                    },
                    onUninstall = { uninstallBlockedPlugin() },
                    onExit = { finish() }
                )
            )
            return
        }

        continuePluginStartup()
    }

    /**
     * 完整性检查通过（或用户选择「忽略」）后的启动流程：
     * 多开保护、保留会话单窗口，最后真正加载插件。
     * 8.txt 第 5 条：打开插件不再重复弹签名/风险提示。
     */
    private fun continuePluginStartup() {
        // 8.txt 第 5 条：签名提示已经在安装时给过，打开插件不再重复弹签名/风险提示。
        // 这里只保留完整性检查（在调用本方法之前完成），然后直接进入启动流程。

        // ========== 多开保护 ==========
        // 默认：web/cui 插件可多开；原生插件单实例（除非开发工具页开启原生多开）。
        // 若原生插件已有一个存活实例，则不再新建，直接结束本次启动。
        if (pluginInfo?.isNativePlugin() == true && !pluginManager.isNativeMultiInstanceEnabled()) {
            if (pluginManager.isNativePluginActive(currentPluginId)) {
                Logger.w(TAG, Str.get(R.string.native_plugin_already_running_single_ins, pluginInfo?.name))
                AppToast.show(this, Str.get(R.string.native_plugin_already_running_single_ins_2, pluginInfo?.name))
                finish()
                return
            }
        }

        // 原生插件默认单实例：注册“已运行”标记，供二次打开去重
        if (pluginInfo?.isNativePlugin() == true) {
            pluginManager.onNativePluginStarted(currentPluginId, currentInstanceKey)
        }

        // 保留会话单窗口：共享端口模式 + 保留会话开启 + web 插件时，
        // 同一插件只保留一个后台窗口（多任务仅显示一个）；重复打开时把
        // 已有窗口带到前台并结束本次启动，避免多任务出现多个实例。
        if (shouldRetainSharedSession()) {
            val existing = pluginManager.getLivePluginHost(currentPluginId)
            if (existing != null && existing !== this) {
                Logger.w(TAG, Str.get(R.string.retain_session_single_window_reuse))
                // 第二次从文件管理器打开同一插件时，新实例会被结束、旧窗口被带到前台。
                // 若不把新投递的数据交给旧实例，用户看到的就是上次「直接打开」的旧页面。
                val incoming = intent.getStringExtra(EXTRA_OPEN_DATA)
                val incomingToken = intent.getStringExtra(EXTRA_RESULT_TOKEN)
                if (!incoming.isNullOrEmpty()) {
                    existing.deliverOpenData(incoming)
                    if (!incomingToken.isNullOrEmpty()) existing.resultToken = incomingToken
                }
                try {
                    val am = getSystemService(ACTIVITY_SERVICE) as? android.app.ActivityManager
                    am?.moveTaskToFront(existing.taskId, 0)
                } catch (e: Exception) {
                    Logger.w(TAG, "bring existing window to front failed: ${e.message}")
                }
                finish()
                return
            }
            pluginManager.registerLivePluginHost(currentPluginId, this)
        }

        // 7.1.0：声明式权限系统已删除，加载前只剩完整性提示与启动保护。
        // 风险提示由开屏、安装、首次运行三处负责，这里只负责加载。
        proceedToLoad()

        // 显示插件说明
        showPluginNoticeIfNeeded()
    }

    /** 完整性被篡改时用户选择「卸载插件」：删插件与数据后退出。 */
    private fun uninstallBlockedPlugin() {
        val name = pluginInfo?.name ?: currentPluginId
        lifecycleScope.launch {
            val ok = try {
                withContext(Dispatchers.IO) {
                    pluginManager.uninstallPlugin(currentPluginId)
                }
            } catch (e: Exception) {
                Logger.e(TAG, "uninstall blocked plugin failed: ${e.message}")
                false
            }
            AppToast.show(
                this@PluginHostActivity,
                if (ok) Str.get(R.string.uninstall_successful_plugin_name, name)
                else Str.get(R.string.plugin_uninstall_failed)
            )
            finish()
        }
    }

    /**
     * 完整性检查与启动保护通过后的真正加载逻辑（保持原 CUI / 普通分支语义）。
     */
    private fun proceedToLoad() {
        if (pluginInfo?.isCui() == true) {
            // CUI 插件：在真实全屏终端（TermuxActivity）中运行 pre-command
            Logger.i(TAG, Str.get(R.string.cui_plugin_loading_placeholder_view))
            loadPlugin()
            runCuiPipeline()
        } else {
            // ✅ 调用 startBackendIfNeeded
            Logger.i(TAG, Str.get(R.string.calling_startbackendifneeded))
            startBackendIfNeeded()

            // 加载插件视图
            loadPlugin()
        }
    }

    // ============================================================
    // ✅ 带详细日志的 startBackendIfNeeded
    // ============================================================

    private fun startBackendIfNeeded() {
        Logger.separator(TAG)
        Logger.i(TAG, Str.get(R.string.startbackendifneeded_called))
        Logger.i(TAG, "📌 pluginInfo == null: ${pluginInfo == null}")
        
        if (pluginInfo != null) {
            Logger.i(TAG, "📌 pluginInfo.pluginId: ${pluginInfo!!.pluginId}")
            Logger.i(TAG, "📌 pluginInfo.backend: '${pluginInfo!!.backend}'")
            Logger.i(TAG, "📌 pluginInfo.backendRuntime: '${pluginInfo!!.backendRuntime}'")
            Logger.i(TAG, "📌 pluginInfo.backendAutoStart: ${pluginInfo!!.backendAutoStart}")
            Logger.i(TAG, "📌 pluginInfo.hasBackend(): ${pluginInfo!!.hasBackend()}")
            Logger.i(TAG, "📌 isBackendReady: $isBackendReady")
        } else {
            Logger.e(TAG, Str.get(R.string.plugininfo_is_null_cannot_check_backend))
        }
        Logger.separator(TAG)
        
        val info = pluginInfo
        if (info == null || !info.hasBackend() || isBackendReady) {
            Logger.i(TAG, Str.get(R.string.conditions_not_met_skipping_backend))
            if (info == null) Logger.i(TAG, Str.get(R.string.plugininfo_is_null_2))
            if (info != null && !info.hasBackend()) Logger.i(TAG, Str.get(R.string.hasbackend_returns_false))
            if (isBackendReady) Logger.i(TAG, Str.get(R.string.isbackendready_is_true))
            return
        }

        Logger.success(TAG, Str.get(R.string.conditions_met_starting_backend))
        showBackendLoadingNoticeOnce()
        isBackendStarting = true
        setupBackendTimeout()

        if (BackendConfig.isBuiltin(this)) {
            // 内置 proot 模式：走环境流水线（确保 proot + 容器）
            Logger.i(TAG, Str.get(R.string.going_through_proot_other_environment))
            runEnvironmentPipeline()
        } else {
            // 实体 Termux：直接启动后端（allow-external-apps 探测与配置引导在失败回调里处理）
            Logger.i(TAG, Str.get(R.string.going_through_normal_backend_start))
            startBackendInternal()
        }
    }

    private fun startBackendInternal() {
        showEnvProgress(Str.get(R.string.starting_backend_service_normal_runtime))
        // 后端实例键：共享端口模式按插件共享；独立端口模式按实例隔离
        val key = backendKey
        Logger.i(TAG, "🔑 startBackendInternal backendKey: $key")
        pluginManager.startBackendFor(currentPluginId, key) { success, port, error ->
            isBackendStarting = false
            dismissEnvProgress()
            Logger.i(TAG, Str.get(R.string.backend_start_callback_success_succe, success, port, error))
            if (success) {
                backendPort = port
                backendHeldByThisInstance = true
                isBackendReady = true
                // 独立端口多开：每个实例持有自己的后端（release 时归零即停自己的）
                pluginManager.acquireBackend(key)
                heldBackendKey = key
                Logger.success(TAG, Str.get(R.string.backend_ready_port_port, port))
                sendBackendReadyToWebView(port)
            } else {
                Logger.e(TAG, Str.get(R.string.backend_start_failed_error, error))
                showBackendStartFailed(error)
            }
        }
    }

    // ============================================================
    // proot/other 环境流水线
    // ============================================================

    /**
     * ① proot 基础环境 → ② Debian 容器 → ③ 启动后端
     */
    private fun runEnvironmentPipeline() {
        val info = pluginInfo ?: return
        Logger.i(TAG, "🔍 runEnvironmentPipeline()")

        // 若后台正在安装环境，等待完成后再继续
        if (com.UIN.Tool.bootstrap.EnvironmentBootstrap.isEnvironmentInstalling()) {
            Logger.i(TAG, "runEnvironmentPipeline: waiting for background env install...")
            showEnvProgress(Str.get(R.string.initializing_termux_base_environment))
            // C-20：原先自旋 Thread.sleep(300) 忙等；改协程 delay，宿主销毁即自动取消
            lifecycleScope.launch {
                while (com.UIN.Tool.bootstrap.EnvironmentBootstrap.isEnvironmentInstalling()) {
                    delay(300)
                }
                if (!isFinishing && !isDestroyed) {
                    runEnvironmentPipeline()
                }
            }
            return
        }

        // 内置 proot 模式：确保 proot 二进制和默认容器就绪
        lifecycleScope.launch {
            showEnvProgress(Str.get(R.string.preparing_linux_environment))
            val prootResult = com.UIN.Tool.proot.ProotInstaller.ensureInstalled(this@PluginHostActivity)
            if (prootResult.isFailure) {
                Logger.e(TAG, "Proot installation failed: ${prootResult.exceptionOrNull()?.message}")
                isBackendStarting = false
                dismissEnvProgress()
                showPluginInfoDialog(
                    Str.get(R.string.environment_setup_failed),
                    Str.get(R.string.proot_install_failed)
                )
                return@launch
            }
            val containerName = com.UIN.Tool.proot.RootfsManager.getDefaultContainer(this@PluginHostActivity)
            if (!com.UIN.Tool.proot.RootfsManager.isContainerReady(this@PluginHostActivity, containerName)) {
                showEnvProgress(getString(R.string.linux_container_installing))
                val containerResult = ProotContainerManager.ensureDefaultContainer(this@PluginHostActivity)
                if (containerResult.isFailure) {
                    Logger.e(TAG, "Container installation failed: ${containerResult.exceptionOrNull()?.message}")
                    isBackendStarting = false
                    dismissEnvProgress()
                    showPluginInfoDialog(
                        Str.get(R.string.environment_setup_failed),
                        Str.get(R.string.debian_container_install_failed_make)
                    )
                    return@launch
                }
            }
            Logger.success(TAG, "Linux environment ready")
            dismissEnvProgress()
            startBackendAfterEnv()
        }
    }

    private fun startBackendAfterEnv(onDone: ((Int?) -> Unit)? = null) {
        Logger.i(TAG, "🔍 startBackendAfterEnv()")
        showEnvProgress(Str.get(R.string.starting_backend_service))
        val key = backendKey
        Logger.i(TAG, "🔑 startBackendAfterEnv backendKey: $key")
        pluginManager.startBackendFor(currentPluginId, key) { success, port, error ->
            isBackendStarting = false
            dismissEnvProgress()
            Logger.i(TAG, Str.get(R.string.env_pipeline_backend_callback_success, success, port, error))
            if (success) {
                backendPort = port
                backendHeldByThisInstance = true
                isBackendReady = true
                pluginManager.acquireBackend(key)
                heldBackendKey = key
                sendBackendReadyToWebView(port)
                onDone?.invoke(port)
            } else {
                showBackendStartFailed(error)
                onDone?.invoke(null)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        Logger.i(TAG, Str.get(R.string.onnewintent_called))

        val pluginId = intent.getStringExtra(EXTRA_PLUGIN_ID)
        val incomingOpenData = intent.getStringExtra(EXTRA_OPEN_DATA)
        val incomingToken = intent.getStringExtra(EXTRA_RESULT_TOKEN)
        if (!pluginId.isNullOrEmpty() && pluginId != currentPluginId) {
            currentPluginId = pluginId
            pluginInfo = pluginManager.getPluginInfo(pluginId)
            currentInstanceId = intent.getStringExtra(EXTRA_INSTANCE_ID) ?: generateInstanceId(pluginId)
            currentInstanceKey = "$currentPluginId:$currentInstanceId"
            openDataJson = incomingOpenData
            resultToken = incomingToken ?: resultToken
            // 换插件 = 换会话：旧回执不能带进新插件
            pluginSession = newPluginSession(pluginId)
            Logger.i(TAG, "🔑 onNewIntent instanceKey: $currentInstanceKey")
            if (!incomingOpenData.isNullOrEmpty()) deliverOpenData(incomingOpenData)
        } else if (!incomingOpenData.isNullOrEmpty()) {
            // 同一个插件被再次从文件管理器打开：之前这里只换插件 ID 才更新数据，
            // 于是第二次投递的文件被丢掉，界面停留在「直接打开」的旧状态。
            Logger.i(TAG, "♻️ onNewIntent 同一插件收到新的投递数据，重新注入")
            deliverOpenData(incomingOpenData)
            if (!incomingToken.isNullOrEmpty()) resultToken = incomingToken
        }
    }

    /**
     * 把新的外部打开数据交给**已经在运行的**实例（同一插件的第二次投递）。
     *
     * `documentLaunchMode=always` 下通常每次都是新实例；但「保留会话」与
     * `moveTaskToFront` 复用路径会让旧实例留在前台，旧实现直接 finish 新实例，
     * 投递的文件就丢了。这里统一把数据写回旧实例并通知插件。
     */
    fun deliverOpenData(json: String?) {
        if (json.isNullOrEmpty()) return
        openDataJson = json
        runOnUiThread {
            if (isFinishing || isDestroyed) return@runOnUiThread
            if (pluginInfo?.isNativePlugin() == true) {
                notifyNativeOpenData()
            } else {
                injectOpenData()
                webView?.let { reloadPageForNewOpenData(it) }
            }
        }
    }

    /** 通知原生插件 `host.open`（实例未创建时静默跳过，加载时会再通知一次）。 */
    private fun notifyNativeOpenData() {
        val pluginInstance = pluginManager.getPluginInstanceByKey(currentInstanceKey)
        if (pluginInstance != null && pluginImplementsMethod(pluginInstance, "onHostEvent")) {
            pluginInstance.onHostEvent(
                "host.open",
                android.os.Bundle().apply {
                    putString("instanceId", currentInstanceId)
                    putString("openDataJson", openDataJson)
                    putBoolean("multiInstanceEnabled", pluginManager.isNativeMultiInstanceEnabled())
                }
            )
        }
    }

    private fun sendBackendReadyToWebView(port: Int) {
        webView?.evaluateJavascript(
            "if (window._onBackendReady) window._onBackendReady($port);",
            null
        )
    }

    private fun setupBackendTimeout() {
        backendTimeoutHandler = Handler(Looper.getMainLooper())
        backendTimeoutRunnable = Runnable {
            if (isBackendStarting) {
                Logger.i(TAG, Str.get(R.string.backend_start_timed_out))
                isBackendStarting = false
                // C-43：原先只把 isBackendStarting 置回 false，用户面对的是无提示的卡住
                val message = Str.get(R.string.backend_start_timed_out)
                if (!isDestroyed && !isFinishing) {
                    showPluginInfoDialog(Str.get(R.string.backend_not_ready), message)
                }
            }
        }
        backendTimeoutHandler?.postDelayed(
            backendTimeoutRunnable!!,
            BACKEND_START_TIMEOUT_PROOT
        )
    }

    // 环境准备 / 启动后端过程保持安静：不弹 Toast，也不挡界面。
    // 只有「首次运行带后端的插件」提示一次加载中，失败时再弹窗说明。
    private fun showEnvProgress(message: String) {
        Logger.d(TAG, message)
    }

    /** 启动提示已静默，无需手动收起；保留空实现兼容原有调用点。 */
    private fun dismissEnvProgress() = Unit

    // ============================================================
    // 插件说明弹窗
    // ============================================================

    private fun showPluginNoticeIfNeeded() {
        val info = pluginInfo ?: return
        if (!info.hasNotice()) return
        if (pluginManager.isPluginNoticeIgnored(currentPluginId)) return
        enqueuePluginDialog(
            PluginDialogRequest.Notice(
                name = info.name,
                notice = info.notice,
                onAck = { pluginManager.setPluginNoticeIgnored(currentPluginId, true) },
                onNever = { pluginManager.setPluginNoticeIgnored(currentPluginId, true) },
                onLater = {}
            )
        )
    }

    // ============================================================
    // 统一对话框宿主（使用 ui/components/unified/UnifiedDialogs.kt）
    // ============================================================

    private sealed interface PluginDialogRequest {
        data class Notice(
            val name: String,
            val notice: String,
            val onAck: () -> Unit,
            val onNever: () -> Unit,
            val onLater: () -> Unit
        ) : PluginDialogRequest

        data class Info(
            val title: String,
            val message: String,
            val onDismiss: (() -> Unit)?
        ) : PluginDialogRequest

        /**
         * 文件被改 / 无法验证时的加载前提示。必须三选一，不允许静默关闭：
         * 忽略 = 接受当前指纹并加载；卸载 = 删除插件；退出 = 不加载。
         */
        data class IntegrityBlocked(
            val title: String,
            val message: String,
            val onIgnore: () -> Unit,
            val onUninstall: () -> Unit,
            val onExit: () -> Unit
        ) : PluginDialogRequest

        data class Confirm(
            val title: String,
            val message: String,
            val confirmText: String,
            val dismissText: String,
            val isDestructive: Boolean,
            val onConfirm: () -> Unit,
            val onDismiss: () -> Unit
        ) : PluginDialogRequest

        data class Choice(
            val title: String,
            val message: String,
            val onConfirm: () -> Unit,
            val onDismiss: () -> Unit,
            val onNeutral: () -> Unit
        ) : PluginDialogRequest

        data class Prompt(
            val title: String,
            val hint: String,
            val onConfirm: (String) -> Unit,
            val onDismiss: () -> Unit
        ) : PluginDialogRequest
    }

    fun showPluginInfoDialog(title: String, message: String, onDismiss: (() -> Unit)? = null) {
        Logger.d(TAG, "📩 showPluginInfoDialog: $title")
        enqueuePluginDialog(PluginDialogRequest.Info(title, message, onDismiss))
    }

    /**
     * 用户第一次运行「带后端」的插件时提示一次后端正在加载。
     *
     * 这是全局的一次性提示，与具体插件无关：只要用户已经用过任意带后端的插件，
     * 之后无论第一次打开哪个后端插件都不再显示。标记在弹窗时立即写入，避免
     * 启动失败重试时反复打扰；真正的失败原因由 [showBackendStartFailed] 弹窗说明。
     */
    private fun showBackendLoadingNoticeOnce() {
        val prefs = getSharedPreferences("plugin_backend_notices", MODE_PRIVATE)
        val key = "loading_notice_shown"
        if (prefs.getBoolean(key, false)) return
        prefs.edit().putBoolean(key, true).apply()
        showPluginInfoDialog(
            Str.get(R.string.backend_loading_notice_title),
            Str.get(R.string.backend_loading_notice_message)
        )
    }

    /** 后端未成功启用：实体 Termux 走具体配置引导，其他后端弹通用失败说明。 */
    private fun showBackendStartFailed(error: String?) {
        if (isFinishing || isDestroyed) return
        if (BackendConfig.isRealTermux(this)) {
            maybeShowRealTermuxGuidance()
        } else {
            showPluginInfoDialog(
                Str.get(R.string.backend_not_ready),
                Str.get(R.string.backend_start_failed_error_unknown_e, error ?: Str.get(R.string.unknown_error))
            )
        }
    }

    // ============================================================
    // 实体 Termux 引导（allow-external-apps / 存储授权）
    // ============================================================

    /**
     * 后端启动失败时检测实体 Termux 是否未就绪；若是，弹出可复制的配置引导。
     */
    private fun maybeShowRealTermuxGuidance() {
        if (!BackendConfig.isRealTermux(this)) return
        val pluginId = currentPluginId
        Thread {
            // 失败路径需要一个可信答案：默认 1.5s 在 Termux 冷启动时经常超时，
            // 而超时会被 probe 当成「未知 = 就绪」，结果用户什么提示都看不到。
            val probe = RealTermuxRuntime.probe(this, timeoutMs = 5000)
            val backendLog = PluginBackendManager.lastRealTermuxFailure(pluginId)
            val code = BackendConfig.buildRealTermuxSetupCode(this)
            // 先复制初始化命令：无论用户点哪个按钮，都能直接粘到 Termux 里。
            copyTextToClipboard(code)
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                val builtinHint = Str.get(R.string.real_termux_builtin_hint)
                if (probe.requiresRunCommandPermission) {
                    // 8.txt 第 6 条：无 RUN_COMMAND 权限时，不直接跳系统设置，
                    // 而是给出「应用信息 / 退出插件」两个明确出口。
                    showPluginConfirmDialog(
                        title = Str.get(R.string.real_termux_not_ready),
                        message = buildString {
                            append(Str.get(R.string.real_termux_run_command_permission_grant_guide))
                            append("\n\n")
                            append(builtinHint)
                        },
                        confirmText = Str.get(R.string.real_termux_open_app_info),
                        dismissText = Str.get(R.string.real_termux_exit_plugin),
                        onConfirm = { openAppDetailsSettings() },
                        onDismiss = { finish() }
                    )
                    return@runOnUiThread
                }
                val allowExternalApps = probe.requiresAllowExternalApps ||
                    probe.error.contains("allow-external-apps", ignoreCase = true)
                val message = buildString {
                    if (!probe.ok && probe.error.isNotBlank()) {
                        append(probe.error).append("\n\n")
                    }
                    if (allowExternalApps) {
                        append(Str.get(R.string.real_termux_allow_external_apps_guide)).append("\n\n")
                    }
                    if (!backendLog.isNullOrBlank()) {
                        append(Str.get(R.string.real_termux_recent_log)).append('\n')
                        append(backendLog.takeLast(1200).trim()).append("\n\n")
                    }
                    append(builtinHint).append("\n\n")
                    append(Str.get(R.string.setup_code_copied_to_clipboard)).append("\n\n")
                    append(code)
                }
                showPluginConfirmDialog(
                    title = Str.get(R.string.real_termux_not_ready),
                    message = message,
                    confirmText = Str.get(R.string.real_termux_open_termux),
                    dismissText = Str.get(R.string.real_termux_exit_plugin),
                    onConfirm = { openTermux() },
                    onDismiss = { finish() }
                )
            }
        }.start()
    }

    /**
     * 实体 Termux 起不来时的一键降级：切回内置 proot 并立即重走启动流程。
     * 之前失败只有「去配置 Termux」一条路，用户不改全局设置就永远打不开这个插件。
     */
    private fun switchToBuiltinAndRetry() {
        val info = pluginInfo
        if (info == null || !info.hasBackend()) return
        BackendConfig.setImplementation(this, BackendConfig.IMPL_BUILTIN)
        AppToast.info(this, Str.get(R.string.real_termux_switched_builtin))
        Logger.w(TAG, "fallback to builtin proot for ${info.pluginId}")
        isBackendReady = false
        isBackendStarting = false
        startBackendIfNeeded()
    }

    /** 打开本应用 App Info 页面（权限入口）。 */
    private fun openAppDetailsSettings() {
        // 9.txt 第 5 条：回来时自动重试后端，别让用户停在白屏上。
        retryBackendOnResume = true
        try {
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
            )
        } catch (_: Exception) {
        }
    }

    /** 8.txt 第 6 条：allow-external-apps 未开启时直接拉起 Termux 主界面。 */
    private fun openTermux() {
        // 9.txt 第 5 条：从 Termux 返回后同样重试。
        retryBackendOnResume = true
        try {
            startActivity(RealTermuxRuntime.termuxActivityIntent())
        } catch (e: Exception) {
            AppToast.showLong(this, Str.get(R.string.real_termux_not_installed))
        }
    }

    private fun copyTextToClipboard(text: String) {
        try {
            val clipboard = getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            clipboard.setPrimaryClip(android.content.ClipData.newPlainText("UIN_Tool", text))
        } catch (_: Exception) {
        }
    }

    fun showPluginConfirmDialog(
        title: String,
        message: String,
        confirmText: String = Str.get(R.string.ok_2),
        dismissText: String = Str.get(R.string.cancel),
        isDestructive: Boolean = false,
        onConfirm: () -> Unit,
        onDismiss: () -> Unit
    ) {
        Logger.d(TAG, "📩 showPluginConfirmDialog: $title")
        enqueuePluginDialog(
            PluginDialogRequest.Confirm(
                title, message, confirmText, dismissText, isDestructive, onConfirm, onDismiss
            )
        )
    }

    fun showPluginChoiceDialog(
        title: String,
        message: String,
        onConfirm: () -> Unit,
        onDismiss: () -> Unit,
        onNeutral: () -> Unit
    ) {
        Logger.d(TAG, "📩 showPluginChoiceDialog: $title")
        enqueuePluginDialog(
            PluginDialogRequest.Choice(title, message, onConfirm, onDismiss, onNeutral)
        )
    }

    fun showPluginPromptDialog(
        title: String,
        hint: String,
        onConfirm: (String) -> Unit,
        onDismiss: () -> Unit
    ) {
        Logger.d(TAG, "📩 showPluginPromptDialog: $title")
        enqueuePluginDialog(
            PluginDialogRequest.Prompt(title, hint, onConfirm, onDismiss)
        )
    }

    private fun enqueuePluginDialog(request: PluginDialogRequest) {
        runOnUiThread {
            val wasEmpty = pluginDialogQueue.isEmpty()
            pluginDialogQueue.addLast(request)
            if (wasEmpty) {
                dialogHost?.visibility = View.VISIBLE
                pluginDialogRequest = request
            }
        }
    }

    @Composable
    private fun PluginDialogHost() {
        val request = pluginDialogRequest
        LaunchedEffect(request) {
            if (request != null) {
                dialogHost?.visibility = View.VISIBLE
                Logger.d(TAG, Str.get(R.string.rendering_plugin_dialog_request_java, request.javaClass.simpleName))
            }
        }
        when (val r = request) {
            null -> Unit

            is PluginDialogRequest.Notice -> UnifiedDialog(
                onDismissRequest = {
                    dismissPluginDialog()
                    r.onLater()
                },
                title = r.name,
                content = {
                    Text(
                        text = r.notice,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                confirmButton = {
                    // 反馈 e29：弹窗按钮不铺底色，主色底改主色字
                    UnifiedDialogTextButton(
                        onClick = {
                            dismissPluginDialog()
                            r.onAck()
                        },
                        contentColor = MaterialTheme.colorScheme.primary
                    ) { Text(Str.get(R.string.got_it)) }
                },
                dismissButton = {
                    Row {
                        UnifiedDialogTextButton(
                            onClick = {
                                dismissPluginDialog()
                                r.onNever()
                            }
                        ) { Text(Str.get(R.string.don_t_ask_again)) }
                        Spacer(modifier = Modifier.width(AppDimens.spacingSmall))
                        UnifiedDialogTextButton(
                            onClick = {
                                dismissPluginDialog()
                                r.onLater()
                            }
                        ) { Text(Str.get(R.string.remind_me_later)) }
                    }
                }
            )

            is PluginDialogRequest.IntegrityBlocked -> UnifiedDialog(
                // 必须明确选择：返回键等同「退出」，不静默放行。
                onDismissRequest = {
                    dismissPluginDialog()
                    r.onExit()
                },
                title = r.title,
                content = {
                    Text(
                        text = r.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                confirmButton = {
                    UnifiedDialogTextButton(
                        onClick = {
                            dismissPluginDialog()
                            r.onIgnore()
                        },
                        contentColor = MaterialTheme.colorScheme.primary
                    ) { Text(Str.get(R.string.ignore)) }
                },
                dismissButton = {
                    Row {
                        UnifiedDialogTextButton(
                            onClick = {
                                dismissPluginDialog()
                                r.onExit()
                            }
                        ) { Text(Str.get(R.string.exit)) }
                        Spacer(modifier = Modifier.width(AppDimens.spacingSmall))
                        UnifiedDialogTextButton(
                            onClick = {
                                dismissPluginDialog()
                                r.onUninstall()
                            },
                            contentColor = MaterialTheme.colorScheme.error
                        ) { Text(Str.get(R.string.uninstall)) }
                    }
                }
            )

            is PluginDialogRequest.Info -> UnifiedInfoDialog(
                title = r.title,
                message = r.message,
                buttonText = Str.get(R.string.ok_2),
                onDismiss = {
                    dismissPluginDialog()
                    r.onDismiss?.invoke()
                }
            )

            is PluginDialogRequest.Confirm -> UnifiedConfirmDialog(
                title = r.title,
                message = r.message,
                confirmText = r.confirmText,
                dismissText = r.dismissText,
                isDestructive = r.isDestructive,
                onConfirm = {
                    dismissPluginDialog()
                    r.onConfirm()
                },
                onDismiss = {
                    dismissPluginDialog()
                    r.onDismiss()
                }
            )

            is PluginDialogRequest.Choice -> UnifiedDialog(
                onDismissRequest = {
                    dismissPluginDialog()
                    r.onDismiss()
                },
                title = r.title,
                content = {
                    Text(
                        text = r.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                confirmButton = {
                    // 5.txt 第 5 条：确认按钮使用主色描边
                    UnifiedDialogTextButtonPrimary(
                        onClick = {
                            dismissPluginDialog()
                            r.onConfirm()
                        }
                    ) { Text(Str.get(R.string.ok_2)) }
                },
                dismissButton = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // 5.txt 第 5 条：中性按钮使用主色描边
                        UnifiedDialogTextButtonNeutral(
                            onClick = {
                                dismissPluginDialog()
                                r.onNeutral()
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text(Str.get(R.string.ignore)) }
                        // 5.txt 第 5 条：取消按钮使用 onSurfaceVariant 描边
                        UnifiedDialogTextButtonDismiss(
                            onClick = {
                                dismissPluginDialog()
                                r.onDismiss()
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text(Str.get(R.string.cancel)) }
                    }
                }
            )

            is PluginDialogRequest.Prompt -> {
                var value by remember { mutableStateOf("") }
                UnifiedDialog(
                    onDismissRequest = {
                        dismissPluginDialog()
                        r.onDismiss()
                    },
                    title = r.title,
                    content = {
                        UnifiedTextField(
                            value = value,
                            onValueChange = { value = it },
                            placeholder = r.hint,
                            // j.txt 第 4 条：插件输入请求弹窗打开即聚焦并弹键盘。
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(AppDimens.inputCornerRadius)
                        )
                    },
                    confirmButton = {
                        // 反馈 e29：弹窗按钮不铺底色，主色底改主色字
                        UnifiedDialogTextButton(
                            onClick = {
                                dismissPluginDialog()
                                r.onConfirm(value)
                            },
                            contentColor = MaterialTheme.colorScheme.primary
                        ) { Text(Str.get(R.string.ok_2)) }
                    },
                    dismissButton = {
                        UnifiedDialogTextButton(
                            onClick = {
                                dismissPluginDialog()
                                r.onDismiss()
                            }
                        ) { Text(Str.get(R.string.cancel)) }
                    }
                )
            }
        }
    }

    private fun dismissPluginDialog() {
        if (pluginDialogQueue.isNotEmpty()) {
            pluginDialogQueue.removeFirst()
        }
        if (pluginDialogQueue.isNotEmpty()) {
            pluginDialogRequest = pluginDialogQueue.first()
            dialogHost?.visibility = View.VISIBLE
            Logger.d(TAG, Str.get(R.string.showing_next_plugin_dialog_plugindia, pluginDialogQueue.first().javaClass.simpleName))
        } else {
            pluginDialogRequest = null
            dialogHost?.visibility = View.GONE
            Logger.d(TAG, Str.get(R.string.plugin_dialog_closed_overlay_hidden))
        }
    }

    // ============================================================
    // 插件加载
    // ============================================================

    private fun loadPlugin() {
        val info = pluginInfo ?: run {
            Logger.i(TAG, "loadPlugin: pluginInfo is null!")
            finish()
            return
        }

        Logger.separator(TAG, "loadPlugin")
        Logger.i(TAG, "📌 uiType: '${info.uiType}'")
        Logger.i(TAG, "📌 entry: '${info.entry}'")
        Logger.separator(TAG)

        if (info.uiType.equals("web", ignoreCase = true)) {
            Logger.success(TAG, Str.get(R.string.going_web_plugin_branch))
            loadWebPlugin()
        } else if (info.isCui()) {
            Logger.success(TAG, Str.get(R.string.going_cui_plugin_branch_embedded))
            loadCuiPlugin()
        } else {
            Logger.i(TAG, Str.get(R.string.going_native_plugin_branch_uitype_in, info.uiType))
            loadNativePlugin()
        }
    }

    /**
     * 创建统一对话框宿主（Compose 覆盖层）并加入 container。
     * 在 onCreate 即创建，使加载前的完整性提示也能使用宿主统一风格；
     * 插件加载流程中若已存在则复用，避免重复创建。
     */
    private fun setupDialogHost() {
        if (dialogHost != null) return
        dialogHost = ComposeView(this).apply {
            setContent {
                UINToolTheme(fillBackground = false) {
                    PluginDialogHost()
                }
            }
        }
        container.addView(
            dialogHost,
            ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        )
        dialogHost?.visibility = View.GONE
    }

    /**
     * 宿主当前主题的窗口底色。UIConfig 未初始化（极端早期）时退回资源色。
     */
    private fun hostBackgroundColor(): Int = try {
        if (com.UIN.Tool.utils.UIConfig.isInitialized()) {
            com.UIN.Tool.utils.UIConfig.getColorForMode(
                "background",
                com.UIN.Tool.utils.UIConfig.shouldUseDarkTheme()
            )
        } else {
            getColor(com.UIN.Tool.R.color.background)
        }
    } catch (e: Exception) {
        getColor(com.UIN.Tool.R.color.background)
    }

    /**
     * 8.txt 第 4 条：插件窗口沿用宿主动态主题的系统栏颜色，
     * 避免原生插件页面顶部/底部出现另一套配色。
     */
    private fun applyHostSystemBars() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.LOLLIPOP) return
        try {
            if (!com.UIN.Tool.utils.UIConfig.isInitialized()) return
            val config = com.UIN.Tool.utils.UIConfig.getInstance()
            val dark = config.shouldUseDarkTheme(config.isSystemDark())
            window.addFlags(android.view.WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
            window.statusBarColor = config.getColorForMode("status_bar", dark)
            window.navigationBarColor = config.getNavigationBarColorForMode(dark)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val flags = window.decorView.systemUiVisibility
                window.decorView.systemUiVisibility = if (dark) {
                    flags and android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR.inv()
                } else {
                    flags or android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun hostTextSecondaryColor(): Int = try {
        if (com.UIN.Tool.utils.UIConfig.isInitialized()) {
            com.UIN.Tool.utils.UIConfig.getColorForMode(
                "text_secondary",
                com.UIN.Tool.utils.UIConfig.shouldUseDarkTheme()
            )
        } else {
            getColor(com.UIN.Tool.R.color.text_secondary)
        }
    } catch (e: Exception) {
        getColor(com.UIN.Tool.R.color.text_secondary)
    }

    /** 加载占位：背景色 + 居中进度圈 + 一行提示，和宿主界面同一套颜色。 */
    private fun buildLoadingOverlay(): View {
        val root = FrameLayout(this).apply { setBackgroundColor(hostBackgroundColor()) }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        box.addView(
            ProgressBar(this).apply { isIndeterminate = true },
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { gravity = Gravity.CENTER_HORIZONTAL }
        )
        box.addView(
            TextView(this).apply {
                text = Str.get(R.string.plugin_loading)
                setTextColor(hostTextSecondaryColor())
                textSize = 13f
                gravity = Gravity.CENTER
            },
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                topMargin = (8 * resources.displayMetrics.density).toInt()
            }
        )
        root.addView(
            box,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        )
        return root
    }

    private fun hideLoadingOverlay() {
        mainHandler.removeCallbacks(hideLoadingRunnable)
        loadingOverlay?.let { view -> (view.parent as? ViewGroup)?.removeView(view) }
        loadingOverlay = null
    }

    private fun loadWebPlugin() {
        Logger.separator(TAG, "loadWebPlugin")

        // P0-3：Web 页面从应用私有镜像加载；镜像缺失时回退共享目录（旧插件/旧备份）。
        val pluginDir = PluginPaths.bundleDir(currentPluginId)
        webRootDir = pluginDir
        Logger.i(TAG, Str.get(R.string.plugin_dir_plugindir_absolutepath, pluginDir.absolutePath))
        Logger.i(TAG, Str.get(R.string.dir_exists_plugindir_exists, pluginDir.exists()))

        if (!pluginDir.exists()) {
            Logger.e(TAG, Str.get(R.string.plugin_dir_not_found_plugindir_absol, pluginDir.absolutePath))
            AppToast.show(this, Str.get(R.string.plugin_dir_not_found))
            finish()
            return
        }

        container.removeAllViews()
        pluginViewLoaded = false

        // 统一对话框宿主（Compose 覆盖层，置于 WebView 之上；自身透明且不拦截触摸，
        // 弹窗通过独立窗口浮于最上）。fillBackground=false 使覆盖层不再绘制不透明背景，
        // 否则会盖住插件 WebView 内容（背景只剩纯色而无控件）。
        // 已在 onCreate 创建则复用（加载前的完整性提示依赖它），无需重建。
        if (dialogHost == null) {
            setupDialogHost()
        }

        // 共享端口模式 + 保留会话：复用上次关闭时保留的 WebView（页面/会话不重建）
        val retained = if (shouldRetainSharedSession()) PluginManager.takeRetainedSharedWebView(currentPluginId) else null
        if (retained != null) {
            hideLoadingOverlay()
            Logger.success(TAG, Str.get(R.string.retained_session_webview_reused))
            (retained.parent as? ViewGroup)?.removeView(retained)
            webView = retained
            // 本次启动是否携带了新的投递数据（从文件管理器/系统分享进来）。
            // 没有携带时（例如从插件列表直接打开）沿用保留页面上次的数据，
            // 避免页面还显示旧文件、UINPlugin.getOpenData() 却已变成 "{}"。
            val previousOpenData = PluginManager.takeRetainedOpenData(currentPluginId)
            val hasNewOpenData = !openDataJson.isNullOrEmpty()
            if (!hasNewOpenData && !previousOpenData.isNullOrEmpty()) {
                openDataJson = previousOpenData
                Logger.i(TAG, "📥 沿用保留会话上次的投递数据")
            }
            bindWebViewClients(retained)
            injectJSInterface()
            injectOpenData()
            // 页面只在 DOMContentLoaded 读一次 getOpenData()，新数据必须重载页面才会生效。
            // 与上次完全相同的数据（例如旋转屏幕重建）不重载，避免丢掉页面状态。
            if (hasNewOpenData && openDataJson != previousOpenData) {
                reloadPageForNewOpenData(retained)
            }
            if (isBackendReady) sendBackendReadyToWebView(backendPort)
            Logger.success(TAG, Str.get(R.string.retained_session_rebound_clients))
        } else {
            if (shouldRetainSharedSession() && PluginManager.hasRetainedSharedWebView(currentPluginId)) {
                Logger.w(TAG, Str.get(R.string.retained_session_webview_missing_create_new))
            }
            // 首次打开（冷启动）：先备好一层与宿主同色的占位，避免内核初始化那几百毫秒
            // 只剩一片空白/黑底。**必须等 WebView 加进容器之后再叠上去**，否则会被
            // WebView 盖住；页面首帧画出来后由 onPageFinished 撤掉。
            hideLoadingOverlay()
            loadingOverlay = buildLoadingOverlay()

            val wv = WebView(this).apply {
                setBackgroundColor(hostBackgroundColor())
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = true
                settings.setSupportZoom(true)
                settings.builtInZoomControls = true
                settings.displayZoomControls = false
                settings.defaultTextEncodingName = "UTF-8"
                settings.loadWithOverviewMode = true
                settings.useWideViewPort = true
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
                    settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
                }
            }
            webView = wv

            val jsInterface = PluginJSInterface(this@PluginHostActivity, currentPluginId, pluginInfo!!, pluginSession)
            injectedJsInterface = jsInterface
            wv.addJavascriptInterface(jsInterface, "UINPlugin")
            Logger.success(TAG, Str.get(R.string.uinplugin_js_interface_injected))

            bindWebViewClients(wv)

            val entryPath = if (pluginInfo!!.entry.isNotEmpty() && isSafePluginRelativePath(pluginInfo!!.entry)) pluginInfo!!.entry else "web/index.html"
            // 自定义 entry 若没有被镜像收录，再回退共享目录里找一次（老插件兼容）。
            val sharedDir = PluginPaths.sharedDir(currentPluginId)
            var entryFile = File(pluginDir, entryPath)
            if (!entryFile.isFile && pluginDir != sharedDir && File(sharedDir, entryPath).isFile) {
                entryFile = File(sharedDir, entryPath)
                webRootDir = sharedDir
                Logger.w(TAG, "entry not in private bundle, fall back to shared dir: $entryPath")
            }
            val indexPath = entryFile.absolutePath
            Logger.i(TAG, Str.get(R.string.entry_path_indexpath, indexPath))
            Logger.i(TAG, Str.get(R.string.file_exists_file_indexpath_exists, entryFile.exists()))

            if (entryFile.exists()) {
                wv.loadUrl("file://$indexPath")
                Logger.success(TAG, Str.get(R.string.loading_web_plugin_indexpath_2, indexPath))
            } else {
                val defaultHtml = createDefaultHtml(pluginInfo!!)
                wv.loadDataWithBaseURL("file://$pluginDir/", defaultHtml, "text/html", "UTF-8", null)
                Logger.w(TAG, Str.get(R.string.entry_file_not_found_using_default_page))
            }
        }

        container.addView(webView)
        // 占位层压在 WebView 之上：WebView 的底色虽然已经是宿主背景色，但内核初始化的
        // 那几百毫秒里它什么都不画；有这层才能显示「正在载入插件…」而不是干等。
        loadingOverlay?.let { overlay ->
            container.addView(
                overlay,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
            // 兜底：页面极大或 onPageFinished 迟迟不来时，最多挡 8 秒。
            mainHandler.removeCallbacks(hideLoadingRunnable)
            mainHandler.postDelayed(hideLoadingRunnable, 8000L)
        }
        dialogHost?.let { host ->
            container.addView(
                host,
                ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            )
            host.visibility = if (pluginDialogRequest != null) View.VISIBLE else View.GONE
            Logger.success(TAG, Str.get(R.string.compose_dialog_overlay_added_above) + (if (pluginDialogRequest != null) Str.get(R.string.show) else Str.get(R.string.hide)) + ")")
        }
        PluginManager.putPluginWebView(currentInstanceKey, webView)
        pluginViewLoaded = true
        Logger.separator(TAG, Str.get(R.string.loadwebplugin_complete))
    }

    /**
     * 共享端口模式 + 保留会话开关 + Web 插件时启用会话保留：
     * 关闭插件时 WebView 不销毁，重开时复用页面/会话状态。
     */
    private fun shouldRetainSharedSession(): Boolean =
        pluginManager.isSharedSessionRetainEnabled() &&
            pluginInfo?.isWebPlugin() == true

    /** 绑定 WebViewClient / WebChromeClient（绑定当前 Activity，供新建与复用共用） */
    private fun bindWebViewClients(webView: WebView) {
        // M-9：file:// 页面本身仍要能加载，但禁止它用 XHR/fetch 读取其它本地文件，
        // 也禁止 content:// 访问。保留会话复用的 WebView 同样在这里补齐设置。
        runCatching {
            webView.settings.allowFileAccessFromFileURLs = false
            webView.settings.allowUniversalAccessFromFileURLs = false
            webView.settings.allowContentAccess = false
        }
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                if (url == null) return false
                if (isAllowedPluginUrl(url)) return false
                // 插件自身内容以外的链接（http/https/mailto 等）交给系统浏览器，避免 JS 桥外泄
                if (url.startsWith("http://") || url.startsWith("https://")) {
                    runCatching {
                        startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                }
                return true
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                super.onPageStarted(view, url, favicon)
                // B2：首屏就把 token 与基础组件样式挂上，避免先按插件自己的
                // 硬编码样式画一遍再被覆盖（肉眼可见的闪一下）。
                if (com.UIN.Tool.utils.UIConfig.isInitialized()) {
                    view?.evaluateJavascript(
                        com.UIN.Tool.utils.UIConfig.getThemeBootstrapScript(),
                        null
                    )
                }
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                hideLoadingOverlay()
                Logger.success(TAG, Str.get(R.string.webview_load_complete_url, url))
                if (url == null || isPluginOwnOrigin(url)) {
                    injectJSInterface()
                    injectOpenData()
                }
                if (com.UIN.Tool.utils.UIConfig.isInitialized()) {
                    view?.evaluateJavascript(com.UIN.Tool.utils.UIConfig.getThemeCssInjectionScript(), null)
                }
                mainHandler.removeCallbacks(backendReadyNotifyRunnable)
                mainHandler.postDelayed(backendReadyNotifyRunnable, 300)
            }

            override fun onReceivedError(
                view: WebView?,
                errorCode: Int,
                description: String?,
                failingUrl: String?
            ) {
                super.onReceivedError(view, errorCode, description, failingUrl)
                hideLoadingOverlay()
                Logger.e(TAG, Str.get(R.string.webview_load_error_description_code_, description, errorCode, failingUrl))
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onConsoleMessage(consoleMessage: android.webkit.ConsoleMessage): Boolean {
                Logger.d("WebView", "Console: ${consoleMessage.message()}")
                return true
            }

            override fun onJsAlert(
                view: WebView?,
                url: String?,
                message: String?,
                result: android.webkit.JsResult?
            ): Boolean {
                showPluginInfoDialog(
                    title = Str.get(R.string.notice),
                    message = message ?: "",
                    onDismiss = { result?.confirm() }
                )
                return true
            }

            override fun onJsConfirm(
                view: WebView?,
                url: String?,
                message: String?,
                result: android.webkit.JsResult?
            ): Boolean {
                showPluginConfirmDialog(
                    title = Str.get(R.string.confirm_2),
                    message = message ?: "",
                    onConfirm = { result?.confirm() },
                    onDismiss = { result?.cancel() }
                )
                return true
            }
        }
    }

    private fun loadNativePlugin() {
        Logger.separator(TAG, "loadNativePlugin")
        Logger.w(TAG, Str.get(R.string.loading_native_plugin_currentplugini, currentPluginId))
        hideLoadingOverlay()

        try {
            // 开发者选项开启原生多开时每次新建实例；否则复用（单实例）
            val forceNewInstance = pluginManager.isNativeMultiInstanceEnabled()
            val view = pluginManager.getPluginViewSync(
                currentPluginId,
                this,
                container,
                forceNewInstance,
                currentInstanceKey,
                finishSink = { result -> pluginSession?.finish(result) }
            )
            if (view != null) {
                container.removeAllViews()
                pluginViewLoaded = false
                container.addView(view)
                pluginViewLoaded = true
                // 8.txt 第 4 条：removeAllViews 会把 onCreate 时加入的 Compose 弹窗宿主
                // 一起摘掉，导致插件里弹对话框的按钮「点了没反应」。插件视图加完后必须
                // 把对话框宿主重新压到最上层。
                if (dialogHost == null) {
                    setupDialogHost()
                    dialogHost?.visibility =
                        if (pluginDialogRequest != null) View.VISIBLE else View.GONE
                } else if (dialogHost?.parent == null) {
                    container.addView(
                        dialogHost,
                        ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    )
                    dialogHost?.visibility =
                        if (pluginDialogRequest != null) View.VISIBLE else View.GONE
                }
                Logger.success(TAG, Str.get(R.string.native_plugin_loaded_plugininfo_name, pluginInfo?.name))

                // 通知原生插件宿主事件：传入实例 ID（多开隔离）与外部打开数据
                notifyNativeOpenData()
            } else {
                Logger.e(TAG, Str.get(R.string.native_plugin_load_failed))
                AppToast.show(this, Str.get(R.string.native_plugin_load_failed_2))
                finish()
            }
        } catch (e: Exception) {
            Logger.e(TAG, Str.get(R.string.native_plugin_load_error), e)
            AppToast.showLong(this, Str.get(R.string.plugin_load_error_e_message, e.message))
            finish()
        }
    }

    /**
     * 反射判断插件实现类是否真正提供了指定接口方法。
     *
     * 兼容旧版编译的插件 dex：它们按早期 PluginInterface 编译，接口中可能没有
     * onHostEvent 等新增默认方法，宿主直接调用会抛 AbstractMethodError。
     * 若插件类未实现该方法（新方法由宿主接口默认实现兜底），则跳过调用，
     * 避免旧插件打开即崩溃。
     */
    private fun pluginImplementsMethod(pluginInstance: Any, methodName: String): Boolean {
        return try {
            val declared = pluginInstance.javaClass.declaredMethods
            declared.any { it.name == methodName }
        } catch (e: Exception) {
            Logger.w(TAG, Str.get(R.string.failed_to_reflect_plugin_method_m_n, methodName, e.message))
            false
        }
    }

    /**
     * CUI 插件：加载占位视图。实际终端会话通过 [startCuiTerminalSession] 在独立
     * TermuxActivity 中打开（页面内嵌终端易出渲染问题，故使用真实全屏终端）。
     */
    private fun loadCuiPlugin() {
        Logger.separator(TAG, "loadCuiPlugin")
        // CUI 插件直接启动全屏终端，不需要显示占位页面
        // 终端启动后本 Activity 会自动 finish()
    }

    /**
     * CUI 环境流水线：
     * - 内置：确保 proot 环境（需要时再确保 Debian rootfs），然后启动全屏终端会话；
     * - 实体 Termux：直接按后端设置（Termux 本机 / Proot 容器）启动 CUI 会话；
     * 若插件还声明了后端，先启动后端拿到动态端口，再把 PORT 带进终端会话，
     * 否则 CUI 脚本只能假设 8000，和实际分配到的端口对不上。
     */
    private fun runCuiPipeline() {
        val info = pluginInfo ?: return
        Logger.i(TAG, "🔍 runCuiPipeline(), backend=${BackendConfig.getImplementation(this)}")
        if (info.hasBackend()) showBackendLoadingNoticeOnce()

        if (BackendConfig.isRealTermux(this)) {
            if (info.hasBackend()) {
                startBackendAfterEnv { port -> openCuiTerminalAndFinish(port) }
            } else {
                openCuiTerminalAndFinish(null)
            }
            return
        }

        // 内置 proot 模式：确保环境就绪后启动 CUI 终端会话
        lifecycleScope.launch {
            showEnvProgress(Str.get(R.string.preparing_linux_environment))
            val prootResult = com.UIN.Tool.proot.ProotInstaller.ensureInstalled(this@PluginHostActivity)
            if (prootResult.isFailure) {
                Logger.e(TAG, "Proot installation failed: ${prootResult.exceptionOrNull()?.message}")
                isBackendStarting = false
                dismissEnvProgress()
                showPluginInfoDialog(
                    Str.get(R.string.environment_setup_failed),
                    Str.get(R.string.proot_install_failed)
                )
                return@launch
            }
            val containerName = com.UIN.Tool.proot.RootfsManager.getDefaultContainer(this@PluginHostActivity)
            if (!com.UIN.Tool.proot.RootfsManager.isContainerReady(this@PluginHostActivity, containerName)) {
                showEnvProgress(getString(R.string.linux_container_installing))
                val containerResult = ProotContainerManager.ensureDefaultContainer(this@PluginHostActivity)
                if (containerResult.isFailure) {
                    Logger.e(TAG, "Container installation failed: ${containerResult.exceptionOrNull()?.message}")
                    isBackendStarting = false
                    dismissEnvProgress()
                    showPluginInfoDialog(
                        Str.get(R.string.environment_setup_failed),
                        Str.get(R.string.debian_container_install_failed_make)
                    )
                    return@launch
                }
            }
            dismissEnvProgress()
            if (info.hasBackend()) {
                startBackendAfterEnv { port -> openCuiTerminalAndFinish(port) }
            } else {
                openCuiTerminalAndFinish(null)
            }
        }
    }

    /** 后端就绪（或失败）后再打开 CUI 终端，避免 Activity 提前 finish 丢掉回调。 */
    private fun openCuiTerminalAndFinish(port: Int?) {
        if (isFinishing || isDestroyed) return
        if (port != null) Logger.i(TAG, "🖥️ opening CUI terminal with PORT=$port")
        // 终端没起来（例如 Termux RUN_COMMAND 未授权）时不要 finish，
        // 否则用户被直接丢回桌面，看不到失败原因也没法重试。
        if (startCuiTerminalSession(port)) finish()
    }

    /**
     * 根据全局后端设置启动 CUI 会话：
     * - 内置 Proot：通过 SimpleTerminalActivity 启动交互式终端会话；
     * - 实体 Termux：通过 com.termux RUN_COMMAND 启动前台终端会话。
     * @param port 已启动后端的端口；没有后端时为 null
     * @return 是否成功启动
     */
    private fun startCuiTerminalSession(port: Int? = null): Boolean {
        try {
            val info = pluginInfo ?: return false
            val pluginDir = File(Constants.PLUGIN_DIR, currentPluginId)
            val command = buildCuiCommand(info, port)
            Logger.i(TAG, "🔍 startCuiTerminalSession(), command='$command'")

            if (BackendConfig.isRealTermux(this)) {
                return startCuiInRealTermux(info, pluginDir, command)
            }

            // 内置 proot 模式：启动 SimpleTerminalActivity，传入启动命令
            // 使用宿主路径（/storage/emulated/0 已绑定挂载到容器内）
            val hostPluginDir = pluginDir.absolutePath

            // 构建完整启动命令：cd 到插件目录 + 执行入口
            // 若用户关闭了「共享存储挂载」，容器内看不到插件目录：给出提示并退回交互式终端，
            // 否则非交互 sh -lc 的 cd 失败会立刻退出，终端一闪而过。
            val fullCommand = if (command.isNotEmpty()) {
                "cd " + shellQuote(hostPluginDir) +
                    " || { echo " + shellQuote(Str.get(R.string.cui_plugin_dir_unavailable)) + "; exec sh -l; }; " +
                    command
            } else ""

            com.UIN.Tool.terminal.SimpleTerminalActivity.start(
                this@PluginHostActivity,
                fullCommand.ifEmpty { null }
            )
            overridePendingTransition(R.anim.fade_in, 0)
            Logger.success(TAG, "CUI terminal session started")
            return true
        } catch (e: Exception) {
            Logger.e(TAG, Str.get(R.string.cui_terminal_start_error_e_message, e.message), e)
            AppToast.showLong(this, Str.get(R.string.cui_terminal_start_failed_e_message, e.message))
            return false
        }
    }

    /**
     * CUI 终端里实际执行的命令：
     * - 老式 CUI / 向导生成的插件用 backendPreCommand（可能自带 export）；
     * - 仓库里的 CUI 示例用 entry（scripts/monitor.sh 之类）。
     * 两者都为空时返回空串，由调用方打开普通交互式 shell。
     */
    private fun buildCuiCommand(info: PluginInfo, port: Int?): String {
        val parts = mutableListOf<String>()
        if (port != null && port > 0) parts += "export PORT=$port"
        parts += "export PLUGIN_ID=" + shellQuote(info.pluginId)
        parts += "export PLUGIN_DIR=\"\$(pwd)\""
        parts += "export WORK_DIR=\"\$(pwd)\""
        val pre = info.backendPreCommand.trim()
        val entry = info.entry.trim()
        when {
            pre.isNotEmpty() -> parts += pre
            entry.isNotEmpty() -> parts += "sh " + shellQuote(entry)
        }
        return parts.joinToString("; ")
    }

    /** POSIX shell 单引号转义，避免路径/参数里的空格和特殊字符拆坏命令。 */
    private fun shellQuote(value: String): String =
        "'" + value.replace("'", "'\\''") + "'"

    /**
     * 实体 Termux 的 CUI 会话：根据后端设置的环境（Termux 本机 / Proot 容器）
     * 以前台终端会话方式发送 RUN_COMMAND，由 com.termux 打开全屏终端。
     */
    private fun startCuiInRealTermux(info: PluginInfo, pluginDir: File, command: String): Boolean {
        if (!RealTermuxRuntime.isRunCommandPermissionGranted(this)) {
            AppToast.showLong(this, Str.get(R.string.real_termux_run_command_permission_denied))
            maybeShowRealTermuxGuidance()
            return false
        }

        val isProot = BackendConfig.getEnvironment(this) == BackendConfig.ENV_PROOT
        val intent = if (isProot) {
            val container = BackendConfig.getContainer(this)
            val bind = "${pluginDir.absolutePath}:/plugins/${info.pluginId}"
            // proot login 会把 cwd 重置为容器内 HOME（/root），相对路径脚本会解析失败，
            // 因此先 cd 到绑定到容器内的插件目录 /plugins/<id> 再执行。
            val inner = if (command.isNotEmpty()) {
                "cd " + shellQuote("/plugins/${info.pluginId}") + " && " + command
            } else ""
            RealTermuxRuntime.buildRunCommandIntent(
                commandPath = RealTermuxRuntime.PROOT_DISTRO_PATH,
                arguments = buildList {
                    add("login"); add(container)
                    add("--bind"); add(bind)
                    add("--"); add("sh")
                    if (inner.isNotEmpty()) {
                        add("-lc"); add(inner)
                    } else {
                        add("-l")
                    }
                }.toTypedArray(),
                workDir = pluginDir.absolutePath,
                shellName = info.name,
                commandLabel = Str.get(R.string.cui_plugin_terminal),
                background = false,
                sessionAction = RealTermuxRuntime.SESSION_ACTION_DONT_OPEN_ACTIVITY
            )
        } else {
            RealTermuxRuntime.buildRunCommandIntent(
                commandPath = RealTermuxRuntime.BASH_PATH,
                arguments = if (command.isNotEmpty()) arrayOf("-lc", command) else arrayOf("-l"),
                workDir = pluginDir.absolutePath,
                shellName = info.name,
                commandLabel = Str.get(R.string.cui_plugin_terminal),
                background = false,
                sessionAction = RealTermuxRuntime.SESSION_ACTION_DONT_OPEN_ACTIVITY
            )
        }

        if (!RealTermuxRuntime.startRunCommand(this, intent)) {
            AppToast.showLong(this, Str.get(R.string.real_termux_run_command_permission_denied))
            maybeShowRealTermuxGuidance()
            return false
        }
        // 前台 Activity 直接拉起 com.termux 的全屏终端（不依赖其 Draw Over Apps 自动弹出）。
        // 会话由上面 RUN_COMMAND 创建，com.termux 的 TermuxActivity 绑定后会附着到该会话。
        startActivity(RealTermuxRuntime.termuxActivityIntent())
        // 仅淡入新终端，宿主保持不透明，避免交叉淡入淡出露桌面。
        overridePendingTransition(R.anim.fade_in, 0)
        Logger.success(TAG, Str.get(R.string.cui_terminal_session_started))
        return true
    }

    // ============================================================
    // JS 接口
    // ============================================================

    /** 当前页面是否属于插件自身 file:// 目录 */
    private fun isPluginOwnOrigin(url: String?): Boolean {
        if (url == null) return false
        // L-11：`data:` / `about:blank` 只用于 loadDataWithBaseURL 注入的初始页面。
        // 这里不是权限边界 —— JS 桥是整个 WebView 级的，且 file/content 访问已关闭；
        // 区分它只是为了决定「页面加载完成后要不要注入桥和主题」。
        if (url.startsWith("data:") || url == "about:blank") return true
        if (!url.startsWith("file://")) return false
        // M-9：不能只比较字符串前缀 —— `file://<root>/../other` 前缀能过，
        // WebView 规范化后却会读到插件目录外。这里 canonical 后再判断。
        return try {
            val rawPath = Uri.parse(url).path ?: return false
            val root = (webRootDir ?: PluginPaths.bundleDir(currentPluginId)).canonicalFile
            val target = File(rawPath).canonicalFile
            val rootPath = root.path.trimEnd(File.separatorChar)
            target.path == rootPath || target.path.startsWith(rootPath + File.separator)
        } catch (_: Exception) {
            false
        }
    }

    /** 是否允许在 WebView 内加载（仅插件自身 file:// 内容；其余一律交由外部打开） */
    private fun isAllowedPluginUrl(url: String?): Boolean {
        if (url == null) return false
        if (isPluginOwnOrigin(url)) return true
        // 插件调用 loadUrl 的自身文件（含子资源）放行；其它 scheme 全部拦截
        return false
    }

    /** 校验插件的相对路径（entry/icon 等）不会越出插件目录 */
    private fun isSafePluginRelativePath(path: String): Boolean {
        if (path.isEmpty() || path.startsWith("/") || path.startsWith("\\")) return false
        if (path.contains("..")) return false
        if (path.matches(Regex("[A-Za-z]:.*"))) return false
        return true
    }

    private fun injectJSInterface() {
        val wv = webView ?: return
        // C-18：addJavascriptInterface 注册在整个 WebView 上、跨导航依然有效。
        // 原先每次 onPageFinished 都 remove + new 一个桥 → 每次导航都新建
        // OkHttpClient/PluginContext，旧实例无人关闭。本 Activity 内复用已注入的桥即可；
        // 复用会话换新 Activity 时 injectedJsInterface 为空，会正常重建并重绑 Context。
        if (injectedJsInterface != null) {
            Logger.d(TAG, "js bridge already injected, reuse")
            return
        }
        val jsInterface = PluginJSInterface(this@PluginHostActivity, currentPluginId, pluginInfo!!, pluginSession)
        injectedJsInterface = jsInterface
        wv.addJavascriptInterface(jsInterface, "UINPlugin")
        Logger.success(TAG, Str.get(R.string.uinplugin_js_interface_injected))
    }

    /**
     * 向 WebView 注入「外部打开数据」（系统「用…打开」传入的文件/文本/URL）。
     * 宿主通过 JS 提供 window.UINOpenData / window.getOpenData() 供插件读取。
     */
    private fun injectOpenData() {
        val data = openDataJson
        val wv = webView ?: return
        if (data == null || data.isEmpty()) {
            // 无数据时也提供空实现，避免插件未做空值判断报错。
            // 用 || 而不是覆盖：复用会话时不能把上一次的投递数据擦掉。
            wv.evaluateJavascript(
                "window.getOpenData = window.getOpenData || function(){ return '{}' }; window.UINOpenData = window.UINOpenData || '{}';",
                null
            )
            return
        }
        // 使用 JSONObject.quote 生成合法的 JS 字符串字面量（处理 \、引号、\n、\r 等）。
        // 旧版 Android 的 org.json 不转义 U+2028/U+2029（合法但会让 JS 语法出错），手动补上。
        val json = org.json.JSONObject.quote(data)
            .replace("\u2028", "\\u2028")
            .replace("\u2029", "\\u2029")
        // 必须是「赋值」而不是 ||：保留会话/同实例二次投递时，旧页面里
        // getOpenData 已经存在，用 || 会让新文件永远读不到。
        // 同时派发事件，单页应用可以在不刷新的情况下响应第二次投递。
        wv.evaluateJavascript(
            "window.UINOpenData = $json;" +
                "window.getOpenData = function(){ return $json; };" +
                "try{if(typeof window.onUinOpenData==='function')window.onUinOpenData($json);}catch(e){}" +
                "try{window.dispatchEvent(new CustomEvent('uin:open-data',{detail:$json}));}catch(e){}",
            null
        )
    }

    /**
     * 页面已经加载完成时又收到新的投递数据：只更新 window.UINOpenData / 派发事件
     * 不够——多数插件（包括内置模板）只在 DOMContentLoaded 里读一次
     * getOpenData()，不会监听后续事件，界面会一直停在上一次的「直接打开 / 旧文件」。
     * 因此重新加载当前页面，让插件带着新数据重新初始化；后端与终端会话不受影响。
     */
    private fun reloadPageForNewOpenData(wv: WebView) {
        if (openDataJson.isNullOrEmpty()) return
        Logger.i(TAG, "🔄 收到新的投递数据，重新加载插件页面")
        // post 到下一帧：复用保留 WebView 时，调用点还在 addView 之前。
        wv.post { wv.reload() }
    }

    /** 获取外部打开数据 JSON（WebView 插件可通过 UINPlugin.getOpenData() 读取） */
    fun getOpenDataJson(): String? = openDataJson

    fun evaluateJavascript(script: String) {
        webView?.evaluateJavascript(script, null)
    }

    fun setPluginTitle(title: String) {
        runOnUiThread {
            supportActionBar?.title = title
        }
    }

    // ============================================================
    // HTTP API 调用
    // ============================================================

    fun callBackendApi(
        path: String,
        method: String = "GET",
        body: String? = null,
        callback: (Boolean, String?) -> Unit
    ) {
        if (!isBackendReady) {
            callback(false, Str.get(R.string.backend_not_ready))
            return
        }

        // C-14：path 必须是规范的绝对路径。原先直接拼进 URL，
        // 传 `@evil.com/` 会被 OkHttp 解析成 host=evil.com，
        // 请求会发到外部主机而不是本地后端。
        val safePath = normalizeBackendPath(path)
        if (safePath == null) {
            Logger.e(TAG, "callBackendApi: rejected unsafe path=$path")
            callback(false, Str.get(R.string.invalid_url_e_message, path))
            return
        }

        // WebView 直连请求也刷新空闲回收计时（标本实例实际持有的键）
        PluginBackendManager.markActivity(heldBackendKey ?: backendKey)

        Thread {
            try {
                val url = "http://127.0.0.1:$backendPort$safePath"
                val builder = Request.Builder().url(url)

                when (method.uppercase()) {
                    "GET" -> builder.get()
                    "POST" -> {
                        val mediaType = "application/json; charset=utf-8".toMediaType()
                        val requestBody = (body ?: "{}").toRequestBody(mediaType)
                        builder.post(requestBody)
                    }
                    "PUT" -> {
                        val mediaType = "application/json; charset=utf-8".toMediaType()
                        val requestBody = (body ?: "{}").toRequestBody(mediaType)
                        builder.put(requestBody)
                    }
                    "DELETE" -> builder.delete()
                    else -> builder.get()
                }

                val response = okHttpClient.newCall(builder.build()).execute()
                val responseBody = response.body?.string()
                response.close()

                if (response.isSuccessful) {
                    callback(true, responseBody)
                } else {
                    callback(false, "HTTP ${response.code}: $responseBody")
                }
            } catch (e: Exception) {
                Logger.e(TAG, Str.get(R.string.api_call_failed_e_message, e.message), e)
                callback(false, e.message)
            }
        }.start()
    }

    /**
     * C-14：后端 path 规范化。
     * 要求以单个 `/` 开头；拒绝 `@`、`//`、`:`、`\`、`..` 与控制字符，
     * 否则 `http://127.0.0.1:PORT` + `@evil.com/` 会被解析成别的 host。
     * 允许 query/fragment 中出现 `:`（插件常把回调地址放在 query 里）。
     */
    private fun normalizeBackendPath(path: String): String? {
        if (path.isEmpty()) return null
        path.forEach { c -> if (c.code < 0x20 || c.code == 0x7F) return null }
        val pathPart = path.substringBefore('?').substringBefore('#')
        if (!pathPart.startsWith("/") || pathPart.startsWith("//")) return null
        if (pathPart.contains('@') || pathPart.contains(':') || pathPart.contains('\\')) return null
        if (pathPart.contains("..")) return null
        return path
    }

    fun getBackendPort(): Int {
        return if (isBackendReady) backendPort else 0
    }

    fun isBackendReady(): Boolean {
        return isBackendReady
    }

    // ============================================================
    // 默认 HTML 页面
    // ============================================================

    private fun createDefaultHtml(info: PluginInfo): String {
        val backendInfo = if (info.hasBackend()) {
            Str.get(R.string.br_backend_info_getbackenddisplaynam, info.getBackendDisplayName())
        } else {
            ""
        }
        val noticeInfo = if (info.hasNotice()) {
            Str.get(R.string.br_includes_documentation)
        } else {
            ""
        }
        return """
            <!DOCTYPE html>
            <html>
            <head>
                <meta charset="UTF-8">
                <meta name="viewport" content="width=device-width, initial-scale=1.0">
                <title>${info.name}</title>
                <style>
                    * { margin: 0; padding: 0; box-sizing: border-box; }
                    body { font-family: -apple-system, sans-serif; padding: 20px; text-align: center; background: #f5f5f5; }
                    .card { max-width: 400px; margin: 40px auto; background: white; border-radius: 16px; padding: 32px; box-shadow: 0 4px 12px rgba(0,0,0,0.1); }
                    button { background: #37474F; color: white; border: none; padding: 12px 24px; border-radius: 8px; margin: 8px; cursor: pointer; font-size: 14px; }
                    button:hover { background: #263238; }
                    .info { background: #f8f9fa; padding: 12px; border-radius: 8px; margin-top: 16px; text-align: left; font-size: 12px; color: #666; }
                    .status-dot { display: inline-block; width: 12px; height: 12px; border-radius: 50%; }
                    .online { background: #4CAF50; }
                    .offline { background: #f44336; }
                    .starting { background: #FFC107; animation: blink 1s infinite; }
                    @keyframes blink { 0%, 100% { opacity: 1; } 50% { opacity: 0.3; } }
                </style>
            </head>
            <body>
            <div class="card">
                <h1>${info.name}</h1>
                <p>${info.description ?: Str.get(R.string.web_plugin)}</p>
                <div id="backendStatus" style="margin: 12px 0;">
                    ${Str.get(R.string.backend_colon)} <span class="status-dot offline" id="statusDot"></span>
                    ${Str.get(R.string.checking_status_dots)}
                </div>
                <button onclick="testBackend()">${Str.get(R.string.test_backend)}</button>
                <button onclick="UINPlugin.callHost('finish','')">${Str.get(R.string.close)}</button>
                <div class="info">
                    <strong>${Str.get(R.string.plugin_info)}</strong><br>
                    ${Str.get(R.string.web_plugin_version, info.versionName)}
                    ${Str.get(R.string.web_plugin_author, info.author ?: Str.get(R.string.unknown))}
                    ID: ${info.pluginId}${backendInfo}${noticeInfo}
                </div>
            </div>
            <script>
                var backendReady = false;
                var backendPort = 0;

                window._onBackendReady = function(port) {
                    var dot = document.getElementById('statusDot');
                    var text = document.getElementById('statusText');
                    if (port) {
                        backendReady = true;
                        backendPort = port;
                        dot.className = 'status-dot online';
                        text.textContent = '${Str.get(R.string.connected_port_js)}' + port + ')';
                    } else {
                        dot.className = 'status-dot offline';
                        text.textContent = '${Str.get(R.string.not_connected_js)}';
                    }
                };

                window._onBackendProgress = function(progress, message) {
                    var dot = document.getElementById('statusDot');
                    var text = document.getElementById('statusText');
                    dot.className = 'status-dot starting';
                    text.textContent = message || ('${Str.get(R.string.starting_progress_js)}' + progress + '%');
                };

                function testBackend() {
                    var status = UINPlugin.getBackendStatus();
                    if (status.startsWith('running:')) {
                        alert('${Str.get(R.string.backend_running_port_js)}' + status.split(':')[1]);
                    } else {
                        alert('${Str.get(R.string.backend_not_running_js)}');
                    }
                }

                setTimeout(function() {
                    try {
                        var status = UINPlugin.getBackendStatus();
                        if (status && status.startsWith('running:')) {
                            var port = parseInt(status.split(':')[1]);
                            window._onBackendReady(port);
                        }
                    } catch(e) {}
                }, 500);
            </script>
            </body>
            </html>
        """.trimIndent()
    }

    // ============================================================
    // 生命周期
    // ============================================================

    override fun onResume() {
        super.onResume()
        injectedJsInterface?.onHostResumed()
        if (!isDestroyed) {
            // C-02：生命周期按「实例键」隔离，原先传 currentPluginId 必 miss，
            // WebView onResume/resumeTimers 与 resume 事件、原生 onResume 从未触发
            pluginManager.onPluginResume(currentInstanceKey)
        }
        // B2：主题可能在设置页被改过，回到插件时重注入一次（变量 + 组件样式），
        // 并派发 uin:theme 让插件自己响应。
        refreshWebTheme()

        // 9.txt 第 5 条：从「应用信息 / Termux」返回后重试后端。
        // 原先后端失败后只弹一次引导，用户去设置里授权再回来，页面仍停在空容器上，
        // 表现为白屏。这里在回到前台时补一次加载与启动。
        if (retryBackendOnResume) {
            retryBackendOnResume = false
            window.decorView.post {
                if (isFinishing || isDestroyed) return@post
                if (pluginInfo == null) return@post
                // 10.txt 第 4 条：从 App Info / Termux 回来时，页面可能只剩一层
                // 透明对话框宿主或一个永远不消失的进度框，容器里没有真正的插件视图，
                // 看起来就是白屏。先把这些临时层收干净，再**无条件重走一次加载**。
                dismissEnvProgress()
                hideLoadingOverlay()
                pluginDialogQueue.clear()
                pluginDialogRequest = null
                dialogHost?.visibility = View.GONE
                // 走完整启动入口：CUI 会补跑终端流水线，普通插件会重新加载视图并按需启动后端。
                isBackendStarting = false
                proceedToLoad()
            }
        }
    }

    /**
     * B2：把最新的主题变量与 uin.css 推给当前 WebView。
     * 非 Web 插件、页面尚未创建时静默跳过。
     */
    private fun refreshWebTheme() {
        if (pluginInfo?.isWebPlugin() != true) return
        if (!com.UIN.Tool.utils.UIConfig.isInitialized()) return
        val view = webView ?: return
        if (view.url == null) return
        view.evaluateJavascript(com.UIN.Tool.utils.UIConfig.getThemeCssInjectionScript(), null)
    }

    override fun onPause() {
        super.onPause()
        if (!isDestroyed) {
            pluginManager.onPluginPause(currentInstanceKey)
        }
    }

    /**
     * 10.txt 第 3 条：创建会话并绑定「一调 finish 就交付」的回调。
     * 插件点「只发送回执」时不再等到退出才生效。
     */
    private fun newPluginSession(pluginId: String): PluginSession {
        return PluginSession(pluginId).also { session ->
            // 插件可能从任意线程调用 finish()；回执发布（刷新文件列表、弹提示）
            // 统一投到主线程，避免后台线程直接碰 ViewModel/Toast。
            session.onFinish = { mainHandler.post { deliverPluginResult() } }
        }
    }

    /**
     * 把回执交给文件管理器。**永远交付一份**：插件没调 finish 时里面是
     * `{ refresh: true }`，所以「返回即刷新」不依赖插件实现。
     */
    private fun deliverPluginResult() {
        if (resultDelivered) return
        resultDelivered = true
        val payload = pluginSession?.buildResult() ?: Bundle().apply {
            putBoolean(PluginSession.KEY_REFRESH, true)
        }
        setResult(RESULT_OK, Intent().putExtra(EXTRA_PLUGIN_RESULT, payload))
        // documentLaunchMode="always" 下插件在独立任务里，setResult 回不到调用方；
        // 同进程的文件管理器走这条内存通道拿回执（见 PluginResultBus）。
        PluginResultBus.publish(resultToken, payload)
        Logger.d(TAG, "plugin result delivered: $payload")
    }

    override fun finish() {
        deliverPluginResult()
        super.finish()
    }

    override fun onDestroy() {
        // 兜底：某些退出路径（系统回收任务、插件崩溃）不经过 finish()
        if (isFinishing) deliverPluginResult()

        isDestroyed = true
        mainHandler.removeCallbacks(backendReadyNotifyRunnable)
        hideLoadingOverlay()
        super.onDestroy()

        backendTimeoutHandler?.removeCallbacks(backendTimeoutRunnable!!)
        backendTimeoutHandler = null

        dismissEnvProgress()

        // 原生插件单实例追踪注销
        pluginManager.onNativePluginStopped(currentInstanceKey)

        // 保留会话单窗口：注销存活窗口标记
        if (shouldRetainSharedSession()) {
            pluginManager.unregisterLivePluginHost(currentPluginId, this)
        }

        // 保留会话：共享端口模式 + 保留开关时，WebView 移入缓存（重开复用），不销毁。
        // 必须先于后端释放：releaseHold 检测到存在保留 WebView 时不会停掉共享后端。
        val retainSession = shouldRetainSharedSession() && webView != null
        if (retainSession) {
            webView?.let {
                (it.parent as? ViewGroup)?.removeView(it)
                // H-1：保留的 WebView 不再持有本 Activity。
                // 桥对象、client 都是内部类/匿名对象，会捕获 Activity；全部摘掉后
                // 旧 Activity 才能被回收。重开时 injectJSInterface()/bindWebViewClients()
                // 会重新绑定到新 Activity。
                runCatching { it.removeJavascriptInterface("UINPlugin") }
                // 桥里的传感器监听、挂起回调也要一并注销，否则它们仍持有旧 Activity。
                runCatching { injectedJsInterface?.destroy() }
                injectedJsInterface = null
                it.webViewClient = WebViewClient()
                it.webChromeClient = WebChromeClient()
                PluginManager.retainSharedWebView(currentPluginId, it, openDataJson)
                Logger.success(TAG, Str.get(R.string.retained_session_webview_cached))
            }
        }

        // 后端生命周期：只在当前实例“持有”时才停止/释放
        val keepAlive = pluginInfo?.backendKeepAlive ?: false
        // CUI 插件的终端会话独立于本 Activity 存活，后端必须跟着终端一起留着；
        // 在这里 release 会立刻停掉后端，终端刚打开就失去连接。
        val cuiWithBackend = pluginInfo?.isCui() == true
        if (backendHeldByThisInstance && !keepAlive && !cuiWithBackend) {
            // 独立端口多开：释放本实例持有的键（归零时停止本实例后端；保留会话时维持存活）
            heldBackendKey?.let { pluginManager.releaseBackend(it) }
            heldBackendKey = null
            backendHeldByThisInstance = false
        }

        if (!retainSession) {
            webView?.let {
                it.loadUrl("about:blank")
                it.clearHistory()
                it.clearCache(true)
                it.destroy()
            }
        }
        webView = null
        PluginManager.removePluginWebView(currentInstanceKey)
        pluginManager.onPluginDestroy(currentInstanceKey)

        // 注销 JS 桥的传感器监听与挂起回调，防止泄漏
        try {
            injectedJsInterface?.destroy()
            injectedJsInterface = null
        } catch (e: Exception) {
            // 忽略
        }
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (pluginManager.onPluginBackPressed(currentInstanceKey)) {
            return
        }

        webView?.let {
            if (it.canGoBack()) {
                it.goBack()
                return
            }
        }
        super.onBackPressed()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_PLUGIN_ID, currentPluginId)
        outState.putString(KEY_INSTANCE_ID, currentInstanceId)
        outState.putString(KEY_PICK_SINGLE_CALLBACK, pickSingleFileCallbackId)
        outState.putString(KEY_PICK_MULTIPLE_CALLBACK, pickMultipleFilesCallbackId)
        outState.putString(KEY_PICK_DIRECTORY_CALLBACK, pickDirectoryCallbackId)
        outState.putString(KEY_SAVE_FILE_CALLBACK, saveFileCallbackId)
        webView?.saveState(outState.getBundle(KEY_WEBVIEW_STATE) ?: Bundle().also {
            outState.putBundle(KEY_WEBVIEW_STATE, it)
        })
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        // Keep the WebView and its JS bridge alive during rotation so an in-flight Android
        // permission request can still deliver its callback to the same plugin page.
        webView?.requestLayout()
    }

    override fun onRestoreInstanceState(savedInstanceState: Bundle) {
        super.onRestoreInstanceState(savedInstanceState)
        val bundle = savedInstanceState.getBundle(KEY_WEBVIEW_STATE)
        bundle?.let { webView?.restoreState(it) }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        // 路由到当前实例键对应的原生插件实例（多开隔离）
        val plugin = pluginManager.getPluginInstanceByKey(currentInstanceKey)
        plugin?.onActivityResult(requestCode, resultCode, data)
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        // 路由到当前实例键对应的原生插件实例（多开隔离）
        val plugin = pluginManager.getPluginInstanceByKey(currentInstanceKey)
        plugin?.onRequestPermissionsResult(requestCode, permissions, grantResults)
        // 路由到实际注入的 JS 桥实例（而非新建），确保 WebView 中同一对象收到回调
        try {
            injectedJsInterface?.onRequestPermissionsResult(requestCode, permissions, grantResults)
        } catch (e: Exception) {
            // 忽略
        }
    }
}
