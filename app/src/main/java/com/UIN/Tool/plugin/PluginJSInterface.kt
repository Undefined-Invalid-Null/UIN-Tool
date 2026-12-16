package com.UIN.Tool.plugin

import com.UIN.Tool.R
import com.UIN.Tool.utils.Str
import android.Manifest
import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.StatFs
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import android.telephony.TelephonyManager
import android.view.View
import android.view.WindowManager
import android.webkit.JavascriptInterface
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.UIN.Tool.domain.model.PluginInfo
import com.UIN.Tool.gui.GuiBackendKind
import com.UIN.Tool.gui.GuiLaunchRequest
import com.UIN.Tool.gui.GuiMode
import com.UIN.Tool.gui.GuiScripts
import com.UIN.Tool.gui.GuiSessionManager
import com.UIN.Tool.gui.GuiSessionState
import com.UIN.Tool.log.Logger
import com.UIN.Tool.ui.screen.gui.GuiActivity
import com.UIN.Tool.constants.AppConstants as Constants
import kotlinx.coroutines.runBlocking
import com.UIN.Tool.utils.PermissionUtils
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.InetAddress
import java.net.NetworkInterface
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

/**
 * Web 插件 JS 接口 - 完整数据获取版
 * 只包含插件自身无法获取的设备和系统数据
 */
class PluginJSInterface(
    private val context: Context,
    private val pluginId: String,
    private val pluginInfo: PluginInfo,
    /** 当前会话的回执状态；由 [PluginHostActivity] 注入，其他场景为 null（finish 静默无效） */
    private val session: PluginSession? = null
) {

    companion object {
        private const val TAG = "PluginJSInterface"

        /** C-37：HTTP 响应体硬上限，超限直接报错，避免 body.string() 一次性读进内存 OOM */
        private const val MAX_HTTP_RESPONSE_BYTES = 20L * 1024 * 1024
        /** C-37：下载文件硬上限 */
        private const val MAX_DOWNLOAD_BYTES = 200L * 1024 * 1024

        /** C-18：全桥共享的 OkHttpClient（含唯一 Cache 句柄） */
        private val SHARED_HTTP_CLIENT: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .writeTimeout(60, TimeUnit.SECONDS)
                .cache(Cache(File(Constants.CACHE_DIR, "okhttp_cache"), Constants.CACHE_SIZE))
                .proxy(java.net.Proxy.NO_PROXY)
                .build()
        }

        private const val NOTIFICATION_CHANNEL_ID = "plugin_notification_channel"
        private val NOTIFICATION_CHANNEL_NAME = Str.get(R.string.plugin_notification)

        /** C-15：openUrl / callHost("openUrl") 的 scheme 白名单 */
        private val ALLOWED_URL_SCHEMES = setOf("http", "https", "mailto", "tel")

        // 7.1.0：声明式权限系统已整体删除。plugin.json 里的 permissions
        // 字段仍会被解析以兼容老插件，但不再参与任何放行/拒绝判断。
        // 桥方法只按宿主实际持有的 Android 权限决定能否返回真实数据。
    }

    private data class PendingPermission(
        val callbackId: String,
        val bulk: Boolean,
        val specialPermissions: List<String> = emptyList()
    )
    private val pendingPermissionCallbacks = mutableMapOf<Int, PendingPermission>()
    private val pendingSpecialPermissionChecks = java.util.concurrent.ConcurrentHashMap<String, () -> Unit>()
    private val activeHttpCalls = java.util.concurrent.ConcurrentHashMap.newKeySet<Call>()
    private val downloadWorkers = java.util.concurrent.ConcurrentHashMap.newKeySet<Thread>()
    private val workerCalls = java.util.concurrent.ConcurrentHashMap<Thread, Call>()
    private var nextPermissionRequestCode = 1100
    private var isMigrated = false
    private var notificationManager: NotificationManager? = null
    private var activeSensorListener: SensorEventListener? = null
    private var activeSensorType = ""
    private var activeSensorCallbackId = ""
    @Volatile private var activeGuiOpenThread: Thread? = null
    @Volatile private var bridgeDestroyed = false

    /**
     * 每插件实例缓存一个 PluginContext，避免每次存储/文件调用都新建
     * （每次新建都会触发反射 + 老数据迁移重复执行）。
     */
    private val cachedPluginContext: PluginContext? by lazy {
        try {
            val pluginDir = File(Constants.PLUGIN_DIR, pluginId)
            // 存储能力不再需要声明：相对路径仍锁在插件 data/，绝对路径由
            // PluginContext.getSafeFile() 限制在共享外部存储根目录内。
            PluginContext(context, pluginDir.absolutePath) { true }
        } catch (e: Exception) {
            Logger.e(TAG, Str.get(R.string.failed_to_get_plugincontext), e)
            null
        }
    }

    // C-18：每个桥实例自己 new Client + 同名 Cache 目录 → 多实例并存时
    // 抛 "CACHE DIRECTORY IS ALREADY IN USE"，旧 client/连接池也无人回收。
    // 改为伴生对象共享一个实例（Cache 句柄只存在一份）。
    private val httpClient = SHARED_HTTP_CLIENT

    init {
        createNotificationChannel()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                NOTIFICATION_CHANNEL_NAME,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = Str.get(R.string.plugin_notification)
                enableVibration(true)
                enableLights(true)
            }
            notificationManager?.createNotificationChannel(channel)
        }
    }

    private fun getPluginContext(): PluginContext? = cachedPluginContext

    private fun getActivity(): Activity? = context as? Activity

    private fun hostActivity(): PluginHostActivity? = getActivity() as? PluginHostActivity

    private fun enqueueTracked(request: Request, callback: Callback) {
        if (bridgeDestroyed) {
            callback.onFailure(httpClient.newCall(request), java.io.IOException("plugin bridge destroyed"))
            return
        }
        val call = httpClient.newCall(request)
        activeHttpCalls.add(call)
        if (bridgeDestroyed) {
            activeHttpCalls.remove(call)
            call.cancel()
            return
        }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: java.io.IOException) {
                activeHttpCalls.remove(call)
                callback.onFailure(call, e)
            }

            override fun onResponse(call: Call, response: Response) {
                try {
                    callback.onResponse(call, response)
                } finally {
                    activeHttpCalls.remove(call)
                }
            }
        })
    }

    private fun executeTracked(request: Request): Response {
        if (bridgeDestroyed) throw java.io.IOException("plugin bridge destroyed")
        val call = httpClient.newCall(request)
        activeHttpCalls.add(call)
        if (bridgeDestroyed) {
            activeHttpCalls.remove(call)
            call.cancel()
            throw java.io.IOException("plugin bridge destroyed")
        }
        return try {
            val response = call.execute()
            workerCalls[Thread.currentThread()] = call
            response
        } catch (e: Exception) {
            activeHttpCalls.remove(call)
            throw e
        }
    }

    private fun startTrackedWorker(name: String, block: () -> Unit) {
        if (bridgeDestroyed) return
        val worker = Thread({
            try {
                if (!bridgeDestroyed) block()
            } finally {
                downloadWorkers.remove(Thread.currentThread())
            }
        }, name).apply { isDaemon = true }
        downloadWorkers.add(worker)
        if (bridgeDestroyed) {
            downloadWorkers.remove(worker)
            return
        }
        worker.start()
    }

    // ==================== 实例与外部打开数据 ====================

    /** 当前插件宿主实例 ID（多开时每个实例不同） */
    @JavascriptInterface
    fun getInstanceId(): String? = hostActivity()?.currentInstanceId

    /** 外部打开数据（系统「用…打开」传入的文件/文本/URL 的 JSON），无则返回 "{}" */
    @JavascriptInterface
    fun getOpenData(): String? = hostActivity()?.getOpenDataJson() ?: "{}"

    private fun ensureMigration() {
        if (isMigrated) return
        try {
            val oldPrefs = context.getSharedPreferences("web_plugin_$pluginId", Context.MODE_PRIVATE)
            val oldData = oldPrefs.all
            if (oldData.isNotEmpty()) {
                Logger.i(TAG, Str.get(R.string.migrating_old_data_olddata_size_item_2, oldData.size))
                val pctx = getPluginContext()
                if (pctx != null) {
                    oldData.forEach { (key, value) ->
                        when (value) {
                            is String -> pctx.putString(key, value)
                            is Boolean -> pctx.putBoolean(key, value)
                            is Int -> pctx.putInt(key, value)
                            is Float -> pctx.putFloat(key, value)
                            is Long -> pctx.putLong(key, value)
                            else -> {}
                        }
                    }
                    oldPrefs.edit().clear().apply()
                    Logger.success(TAG, Str.get(R.string.migration_complete))
                }
            }
            isMigrated = true
        } catch (e: Exception) {
            Logger.e(TAG, Str.get(R.string.old_data_migration_failed), e)
            isMigrated = true
        }
    }

    // ==================== 基础功能 ====================

    @JavascriptInterface
    fun callHost(action: String, data: String?) {
        Logger.i(TAG, Str.get(R.string.js_call_action_data, action, data))
        val params = data ?: ""
        when (action) {
            "toast" -> showToast(params)
            "toastLong" -> showToastLong(params)
            "finish" -> closePlugin()
            "log" -> Logger.i("WebPlugin[$pluginId]", params)
            "logError" -> Logger.e("WebPlugin[$pluginId]", params)
            "logWarning" -> Logger.w("WebPlugin[$pluginId]", params)
            "alert" -> showAlert(params)
            "confirm" -> showConfirm(params)
            "vibrate" -> vibrate(params)
            "copy" -> copyToClipboard(params)
            "openUrl" -> openUrl(params)
            "share" -> share(params)
            "setTitle" -> setTitle(params)
            "setFullscreen" -> setFullscreen(params.toBoolean())
            "setKeepScreenOn" -> setKeepScreenOn(params.toBoolean())
            "sendNotification" -> sendNotification(params, "")    
                    "takeScreenshot" -> takeScreenshot()
            // 6.2.0 批次53：打开宿主代码编辑器（与原生 PluginEditorApi 同源实现）。
            // data = JSON：{"path": 绝对路径(必填, 文件或目录), "project_dir": 目录(可选, 一并挂目录树)}
            "openEditor" -> openEditor(params)
            // 5.txt 第 6 条：内置文件选择器能力。
            // data = JSON：{"callbackId": "...", "mime": "*/*"}  →  单个文件
            // data = JSON：{"callbackId": "...", "mimes": ["*/*","application/zip"]}  →  多个文件
            // data = JSON：{"callbackId": "..."}  →  选择目录
            // data = JSON：{"callbackId": "...", "name": "a.txt", "mime": "text/plain"}  →  保存文件
            "pickFile" -> pickFile(params)
            "pickFiles" -> pickFiles(params)
            "pickDirectory" -> pickDirectory(params)
            "saveFile" -> saveFile(params)
            // 8.0.0：图形会话（X11 + 内置 VNC 查看器）。
            // data = JSON：{"action":"open|attach|stop|list|install","mode":"app|desktop",
            //   "command":"gimp $1","file":"/storage/emulated/0/a.png","title":"GIMP",
            //   "width":1920,"height":1080,"callbackId":"x11-1"}
            "x11" -> x11(params)
            else -> Logger.w(TAG, Str.get(R.string.unknown_call_action, action))
        }
    }

    /**
     * 6.2.0 批次53：插件调起宿主代码编辑器。
     * path 为文件 → 按 txt 打开（未知后缀同样放行，见 FileAccess.isTextFile）；
     * path 为目录 → 浏览模式（目录树 + 首个文本文件）；带 project_dir 时文件与目录树同开。
     */
    private fun openEditor(params: String) {
        try {
            val o = JSONObject(params)
            val path = o.optString("path", "").trim()
            if (path.isEmpty()) {
                Logger.w(TAG, "openEditor: missing 'path'")
                return
            }
            val host = hostActivity()
            if (host == null) {
                Logger.w(TAG, "openEditor: host activity unavailable")
                return
            }
            val projectDir = o.optString("project_dir", "").trim()
            val ok = if (projectDir.isEmpty()) {
                PluginEditorApi.openEditor(host, path)
            } else {
                PluginEditorApi.openFile(host, path, projectDir)
            }
            if (ok) {
                Logger.i(TAG, "openEditor: $path (projectDir=${projectDir.ifEmpty { "-" }})")
            } else {
                Logger.w(TAG, "openEditor failed: $path")
            }
        } catch (e: Exception) {
            Logger.e(TAG, "openEditor failed", e)
        }
    }

    // ==================== 5.txt 第 6 条：内置文件选择器 ====================

    private fun pickFile(params: String) {
        try {
            val o = JSONObject(params)
            val callbackId = o.optString("callbackId", "")
            val mime = o.optString("mime", "*/*")
            if (callbackId.isEmpty()) {
                Logger.w(TAG, "pickFile: missing callbackId")
                return
            }
            val host = hostActivity()
            if (host == null) {
                sendCallback(callbackId, JSONObject().apply { put("ok", false); put("error", "host_unavailable") }.toString())
                return
            }
            host.pickFile(callbackId, mime)
        } catch (e: Exception) {
            Logger.e(TAG, "pickFile failed", e)
        }
    }

    private fun pickFiles(params: String) {
        try {
            val o = JSONObject(params)
            val callbackId = o.optString("callbackId", "")
            val rawMimes = o.opt("mimes")
            val mimes = when (rawMimes) {
                is JSONArray -> (0 until rawMimes.length())
                    .mapNotNull { rawMimes.optString(it, "").takeIf { mime -> mime.isNotEmpty() } }
                is String -> if (rawMimes.trimStart().startsWith("[")) {
                    runCatching {
                        val array = JSONArray(rawMimes)
                        (0 until array.length())
                            .mapNotNull { array.optString(it, "").takeIf { mime -> mime.isNotEmpty() } }
                    }.getOrDefault(listOf(rawMimes))
                } else listOf(rawMimes).filter { it.isNotEmpty() }
                else -> emptyList()
            }.ifEmpty { listOf("*/*") }
            if (callbackId.isEmpty()) {
                Logger.w(TAG, "pickFiles: missing callbackId")
                return
            }
            val host = hostActivity()
            if (host == null) {
                sendCallback(callbackId, JSONObject().apply { put("ok", false); put("error", "host_unavailable") }.toString())
                return
            }
            host.pickFiles(callbackId, mimes.toTypedArray())
        } catch (e: Exception) {
            Logger.e(TAG, "pickFiles failed", e)
        }
    }

    private fun pickDirectory(params: String) {
        try {
            val o = JSONObject(params)
            val callbackId = o.optString("callbackId", "")
            if (callbackId.isEmpty()) {
                Logger.w(TAG, "pickDirectory: missing callbackId")
                return
            }
            val host = hostActivity()
            if (host == null) {
                sendCallback(callbackId, JSONObject().apply { put("ok", false); put("error", "host_unavailable") }.toString())
                return
            }
            host.pickDirectory(callbackId)
        } catch (e: Exception) {
            Logger.e(TAG, "pickDirectory failed", e)
        }
    }

    private fun saveFile(params: String) {
        try {
            val o = JSONObject(params)
            val callbackId = o.optString("callbackId", "")
            val name = o.optString("name", "file.txt")
            val mime = o.optString("mime", "*/*")
            if (callbackId.isEmpty()) {
                Logger.w(TAG, "saveFile: missing callbackId")
                return
            }
            val host = hostActivity()
            if (host == null) {
                sendCallback(callbackId, JSONObject().apply { put("ok", false); put("error", "host_unavailable") }.toString())
                return
            }
            host.saveFile(callbackId, name, mime)
        } catch (e: Exception) {
            Logger.e(TAG, "saveFile failed", e)
        }
    }

    // ==================== 图形会话（x11） ====================

    /**
     * 插件侧的图形入口。命令与文件都由宿主拼好后交给 [GuiSessionManager]，
     * 插件不需要知道 VNC 端口怎么用，也拿不到密码（当前是本机回环 + 无密码）。
     */
    private fun x11(params: String) {
        val app = context.applicationContext
        val o = try {
            JSONObject(params)
        } catch (e: Exception) {
            Logger.w(TAG, "x11: invalid json: ${e.message}")
            return
        }
        val action = o.optString("action", "open")
        val callbackId = o.optString("callbackId", "")
        fun reply(obj: JSONObject) {
            if (callbackId.isNotEmpty()) sendCallback(callbackId, obj.toString())
        }
        fun fail(error: String) = reply(JSONObject().apply {
            put("ok", false)
            put("error", error)
        })

        when (action) {
            "open" -> {
                val mode = if (o.optString("mode", "app") == "desktop") GuiMode.DESKTOP else GuiMode.APP
                val backend = parseGuiBackend(o.optString("backend", ""))
                Logger.i(TAG, "x11 open: mode=$mode backend=${backend?.name ?: "settings"}")
                val rawFile = o.optString("file", "")
                val savedResolution = GuiSessionManager.savedResolution(app)
                val width = o.optInt("width", 0).takeIf { it > 0 }
                    ?: savedResolution?.first ?: 1920
                val height = o.optInt("height", 0).takeIf { it > 0 }
                    ?: savedResolution?.second ?: 1080
                Thread({
                    try {
                        if (bridgeDestroyed) return@Thread
                        val file = materializeX11File(app, rawFile)
                        if (rawFile.startsWith("content://") && file.isEmpty()) {
                            fail("file_unavailable")
                            return@Thread
                        }
                        var command = o.optString("command", "")
                        if (file.isNotEmpty()) {
                            val quoted = GuiScripts.shQuote(file)
                            command = when {
                                command.contains("\$1") -> command.replace("\$1", quoted)
                                command.isBlank() -> "xdg-open $quoted"
                                else -> "$command $quoted"
                            }
                        }
                        if (mode == GuiMode.APP && command.isBlank()) {
                            fail("missing_command")
                            return@Thread
                        }
                        val title = o.optString("title", "").ifBlank {
                            if (mode == GuiMode.DESKTOP) {
                                Str.get(R.string.gui_desktop_title)
                            } else {
                                file.substringAfterLast('/').ifBlank { Str.get(R.string.gui_apps_title) }
                            }
                        }
                        val request = GuiLaunchRequest(
                            mode = mode,
                            title = title,
                            command = command,
                            width = width,
                            height = height,
                            backend = backend
                        )
                        val ok = runBlocking { GuiSessionManager.start(app, request) }
                        val session = GuiSessionManager.currentSession()
                        if (!ok || session == null) {
                            val st = GuiSessionManager.state.value
                            fail(
                                when (st) {
                                    is GuiSessionState.Failed -> st.message
                                    is GuiSessionState.Exited -> "exit_${st.code}"
                                    else -> "start_failed"
                                }
                            )
                            return@Thread
                        }
                        reply(JSONObject().apply {
                            put("ok", true)
                            put("sessionId", session.id)
                            put("port", session.port)
                            put("display", session.display)
                            put("mode", if (session.mode == GuiMode.DESKTOP) "desktop" else "app")
                            put("backend", session.backend.name.lowercase(Locale.ROOT))
                        })
                        android.os.Handler(android.os.Looper.getMainLooper()).post {
                            GuiActivity.start(context)
                        }
                        // 会话结束/被替换时推一条事件，然后退出监听
                        while (!bridgeDestroyed) {
                            Thread.sleep(800)
                            val cur = GuiSessionManager.currentSession()
                            if (cur?.id == session.id) continue
                            when (val st = GuiSessionManager.state.value) {
                                is GuiSessionState.Exited -> reply(JSONObject().apply {
                                    put("event", "exited")
                                    put("sessionId", session.id)
                                    put("code", st.code)
                                    st.logTail?.let { put("logTail", it) }
                                })

                                is GuiSessionState.Failed -> reply(JSONObject().apply {
                                    put("event", "failed")
                                    put("sessionId", session.id)
                                    put("error", st.message)
                                })

                                else -> reply(JSONObject().apply {
                                    put("event", "stopped")
                                    put("sessionId", session.id)
                                })
                            }
                            break
                        }
                    } catch (e: Exception) {
                        Logger.e(TAG, "x11 open failed: ${e.message}", e)
                        fail(e.message ?: "open_failed")
                    } finally {
                        if (activeGuiOpenThread === Thread.currentThread()) activeGuiOpenThread = null
                    }
                }, "gui-x11-open").apply {
                    isDaemon = true
                    activeGuiOpenThread = this
                    start()
                }
            }

            "attach" -> {
                val session = GuiSessionManager.currentSession()
                if (session == null) {
                    fail("no_session")
                } else {
                    reply(JSONObject().apply {
                        put("ok", true)
                        put("sessionId", session.id)
                        put("port", session.port)
                        put("display", session.display)
                        put("mode", if (session.mode == GuiMode.DESKTOP) "desktop" else "app")
                        put("backend", session.backend.name.lowercase(Locale.ROOT))
                    })
                    android.os.Handler(android.os.Looper.getMainLooper()).post {
                        GuiActivity.start(context)
                    }
                }
            }

            "stop" -> {
                GuiSessionManager.stop()
                reply(JSONObject().apply { put("ok", true) })
            }

            "list" -> startTrackedWorker("gui-x11-list") {
                try {
                    val apps = runBlocking {
                        GuiSessionManager.listApps(app, parseGuiBackend(o.optString("backend", "")))
                    }
                    val arr = JSONArray()
                    apps.forEach { a ->
                        arr.put(JSONObject().apply {
                            put("name", a.name)
                            put("exec", a.exec)
                            a.comment?.let { put("comment", it) }
                        })
                    }
                    reply(JSONObject().apply {
                        put("ok", true)
                        put("apps", arr)
                    })
                } catch (e: Exception) {
                    fail(e.message ?: "list_failed")
                }
            }

            "install" -> startTrackedWorker("gui-x11-install") {
                try {
                    val desktop = o.optString("mode", "app") == "desktop" || o.optBoolean("desktop", false)
                    val err = runBlocking {
                        GuiSessionManager.preinstall(app, desktop, parseGuiBackend(o.optString("backend", "")))
                    }
                    if (err == null) {
                        reply(JSONObject().apply { put("ok", true) })
                    } else {
                        fail(err)
                    }
                } catch (e: Exception) {
                    fail(e.message ?: "install_failed")
                }
            }

            else -> fail("unknown_action")
        }
    }

    /**
     * 插件可选的后端字段：builtin / termux / termux_proot（proot 亦可）。
     * 空值或未知值返回 null，表示跟随全局后端设置。
     */
    private fun parseGuiBackend(raw: String): GuiBackendKind? = when (raw.trim().lowercase(Locale.ROOT)) {
        "builtin" -> GuiBackendKind.BUILTIN
        "termux" -> GuiBackendKind.TERMUX
        "termux_proot", "termux-proot", "proot" -> GuiBackendKind.TERMUX_PROOT
        else -> null
    }

    /**
     * content:// 交给 GUI 程序之前必须落成真实文件（X11 程序读不到 content URI）。
     * 普通路径原样返回；共享存储路径不用复制。
     */
    private fun materializeX11File(app: Context, raw: String): String {
        if (raw.isBlank() || !raw.startsWith("content://")) return raw
        return try {
            val dir = File(Constants.PLUGIN_DIR, "gui-share")
            if (!dir.isDirectory && !dir.mkdirs()) throw java.io.IOException("cannot create GUI share directory")
            val name = runCatching {
                app.contentResolver.query(Uri.parse(raw), null, null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val idx = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) c.getString(idx) else null
                    } else {
                        null
                    }
                }
            }.getOrNull()
            val safe = name
                ?.substringAfterLast('/')
                ?.replace(Regex("[^A-Za-z0-9._-]"), "_")
                ?.take(80)
                ?.takeIf { it.isNotBlank() }
                ?: "share.bin"
            val dest = File(dir, "${System.currentTimeMillis()}-${java.util.UUID.randomUUID()}-$safe")
            val staging = File(dir, ".${dest.name}.${java.util.UUID.randomUUID()}.part")
            try {
                app.contentResolver.openInputStream(Uri.parse(raw))?.use { input ->
                    FileOutputStream(staging).use { output ->
                        input.copyTo(output)
                        output.fd.sync()
                    }
                } ?: return ""
                if (!staging.renameTo(dest)) throw java.io.IOException("cannot publish GUI share file")
                dest.absolutePath
            } finally {
                if (staging.exists()) staging.delete()
            }
        } catch (e: Exception) {
            Logger.w(TAG, "x11: failed to materialize $raw: ${e.message}")
            ""
        }
    }

    @JavascriptInterface
    fun callPlugin(method: String, params: String?) {
        Logger.i(TAG, Str.get(R.string.calling_plugin_method_method_params, method, params))
    }

    // ==================== 1. 设备标识 ====================

    @JavascriptInterface
    fun getDeviceId(): String {
        if (!hasPermission(Manifest.permission.READ_PHONE_STATE)) return "permission_denied"
        return try {
            val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED) {
                    tm.deviceId ?: "unknown"
                } else {
                    "permission_denied"
                }
            } else {
                tm.deviceId ?: "unknown"
            }
        } catch (e: Exception) {
            "unknown"
        }
    }

    @JavascriptInterface
    fun getAndroidId(): String {
        return try {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID) ?: "unknown"
        } catch (e: Exception) {
            "unknown"
        }
    }

    @JavascriptInterface
    fun getSerialNumber(): String {
        if (!hasPermission(Manifest.permission.READ_PHONE_STATE)) return "permission_denied"
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Build.getSerial() ?: "unknown"
            } else {
                Build.SERIAL ?: "unknown"
            }
        } catch (e: Exception) {
            "unknown"
        }
    }

    @JavascriptInterface
    fun getMacAddress(): String {
        if (!hasPermission(Manifest.permission.READ_PHONE_STATE) &&
            !hasPermission(Manifest.permission.ACCESS_WIFI_STATE)
        ) return "permission_denied"
        return try {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val ni = interfaces.nextElement()
                val hardwareAddress = ni.hardwareAddress
                if (hardwareAddress != null && hardwareAddress.isNotEmpty()) {
                    return hardwareAddress.joinToString(":") { "%02X".format(it) }
                }
            }
            "unknown"
        } catch (e: Exception) {
            "unknown"
        }
    }

    @JavascriptInterface
    fun getFingerprint(): String = Build.FINGERPRINT

    @JavascriptInterface
    fun getHardwareInfo(): String {
        return JSONObject().apply {
            put("hardware", Build.HARDWARE)
            put("board", Build.BOARD)
            put("bootloader", Build.BOOTLOADER)
            put("radio", Build.getRadioVersion() ?: "unknown")
            put("cpu_abi", Build.CPU_ABI)
            put("cpu_abi2", Build.CPU_ABI2)
            put("supported_abis", Build.SUPPORTED_ABIS.joinToString(","))
        }.toString()
    }

    @JavascriptInterface
    fun getBootTime(): Long {
        return try {
            File("/proc/stat").readText().lines()
                .firstOrNull { it.startsWith("btime ") }
                ?.substringAfter("btime ")
                ?.toLongOrNull() ?: 0L
        } catch (e: Exception) {
            0L
        }
    }

    @JavascriptInterface
    fun getUptime(): Long = System.currentTimeMillis() - getBootTime()

    // ==================== 2. 设备信息 ====================

    @JavascriptInterface
    fun getPluginInfo(): String = pluginInfo.toJson()

    @JavascriptInterface
    fun getAppVersion(): String {
        return try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "unknown"
        } catch (e: Exception) {
            "unknown"
        }
    }

    @JavascriptInterface
    fun getAppVersionCode(): Int {
        return try {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info.longVersionCode.toInt()
            } else {
                info.versionCode
            }
        } catch (e: Exception) {
            0
        }
    }

    @JavascriptInterface
    fun getPluginVersion(): String = pluginInfo.versionName
    @JavascriptInterface
    fun getPluginVersionCode(): Int = pluginInfo.version
    @JavascriptInterface
    fun getHostVersion(): String = getAppVersion()

    @JavascriptInterface
    fun getDeviceInfo(): String {
        val dm = context.resources.displayMetrics
        return JSONObject().apply {
            put("android", Build.VERSION.RELEASE)
            put("api", Build.VERSION.SDK_INT)
            put("device", Build.MODEL)
            put("manufacturer", Build.MANUFACTURER)
            put("brand", Build.BRAND)
            put("product", Build.PRODUCT)
            put("board", Build.BOARD)
            put("hardware", Build.HARDWARE)
            put("screenWidth", dm.widthPixels)
            put("screenHeight", dm.heightPixels)
            put("screenDensity", dm.density)
            put("screenDensityDpi", dm.densityDpi)
            put("packageName", context.packageName)
        }.toString()
    }

    @JavascriptInterface
    fun getDeviceModel(): String = Build.MODEL
    @JavascriptInterface
    fun getAndroidVersion(): String = Build.VERSION.RELEASE
    @JavascriptInterface
    fun getApiLevel(): Int = Build.VERSION.SDK_INT

    @JavascriptInterface
    fun getScreenSize(): String {
        val dm = context.resources.displayMetrics
        return JSONObject().apply {
            put("width", dm.widthPixels)
            put("height", dm.heightPixels)
            put("widthDp", dm.widthPixels / dm.density)
            put("heightDp", dm.heightPixels / dm.density)
        }.toString()
    }

    @JavascriptInterface
    fun getScreenDensity(): Float = context.resources.displayMetrics.density

    @JavascriptInterface
    fun getTotalMemory(): String {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
        val mi = android.app.ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        return formatFileSize(mi.totalMem)
    }

    @JavascriptInterface
    fun getFreeMemory(): String {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
        val mi = android.app.ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        return formatFileSize(mi.availMem)
    }

    @JavascriptInterface
    fun getMemoryUsage(): String {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
        val mi = android.app.ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        val used = mi.totalMem - mi.availMem
        return JSONObject().apply {
            put("total", formatFileSize(mi.totalMem))
            put("used", formatFileSize(used))
            put("free", formatFileSize(mi.availMem))
            put("percentage", (used.toFloat() / mi.totalMem * 100).roundToInt())
        }.toString()
    }

    @JavascriptInterface
    fun getCpuInfo(): String {
        return try {
            val sb = StringBuilder()
            val process = Runtime.getRuntime().exec("cat /proc/cpuinfo")
            val reader = java.io.BufferedReader(java.io.InputStreamReader(process.inputStream))
            var line: String?
            while (reader.readLine().also { line = it } != null) {
                sb.append(line).append("\n")
            }
            reader.close()
            sb.toString()
        } catch (e: Exception) {
            Str.get(R.string.could_not_get_cpu_info)
        }
    }

    @JavascriptInterface
    fun getBuildInfo(): String {
        return JSONObject().apply {
            put("brand", Build.BRAND)
            put("device", Build.DEVICE)
            put("model", Build.MODEL)
            put("product", Build.PRODUCT)
            put("manufacturer", Build.MANUFACTURER)
            put("hardware", Build.HARDWARE)
            put("board", Build.BOARD)
            put("host", Build.HOST)
            put("id", Build.ID)
            put("tags", Build.TAGS)
            put("type", Build.TYPE)
            put("user", Build.USER)
            put("display", Build.DISPLAY)
            put("fingerprint", Build.FINGERPRINT)
            put("time", Build.TIME)
            put("radioVersion", Build.getRadioVersion() ?: "unknown")
            put("bootloader", Build.BOOTLOADER)
        }.toString()
    }

    // ==================== 3. 传感器 ====================

    private fun getSensorValue(type: Int, name: String): String {
        return try {
            val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
            val sensor = sm.getDefaultSensor(type)
            if (sensor == null) return Str.get(R.string.error_no_name_sensor, name)
            // 使用默认值（实际传感器值需要通过监听器获取，这里返回传感器信息）
            JSONObject().apply {
                put("name", sensor.name)
                put("vendor", sensor.vendor)
                put("version", sensor.version)
                put("maxRange", sensor.maximumRange)
                put("resolution", sensor.resolution)
                put("power", sensor.power)
                put("available", true)
            }.toString()
        } catch (e: Exception) {
            errJson(e.message)
        }
    }

    @JavascriptInterface
    fun getAccelerometer(): String = getSensorValue(Sensor.TYPE_ACCELEROMETER, Str.get(R.string.accelerometer))

    @JavascriptInterface
    fun getGyroscope(): String = getSensorValue(Sensor.TYPE_GYROSCOPE, Str.get(R.string.gyroscope))

    @JavascriptInterface
    fun getLightSensor(): String = getSensorValue(Sensor.TYPE_LIGHT, Str.get(R.string.light))

    @JavascriptInterface
    fun getProximitySensor(): String = getSensorValue(Sensor.TYPE_PROXIMITY, Str.get(R.string.proximity))

    @JavascriptInterface
    fun getMagneticField(): String = getSensorValue(Sensor.TYPE_MAGNETIC_FIELD, Str.get(R.string.magnetic_field))

    @JavascriptInterface
    fun getOrientation(): String = getSensorValue(Sensor.TYPE_ORIENTATION, Str.get(R.string.orientation))

    @JavascriptInterface
    fun getPressureSensor(): String = getSensorValue(Sensor.TYPE_PRESSURE, Str.get(R.string.pressure))

    @JavascriptInterface
    fun getTemperatureSensor(): String = getSensorValue(Sensor.TYPE_AMBIENT_TEMPERATURE, Str.get(R.string.temperature))

    @JavascriptInterface
    fun getHumiditySensor(): String = getSensorValue(Sensor.TYPE_RELATIVE_HUMIDITY, Str.get(R.string.humidity))

    @JavascriptInterface
    fun getAvailableSensors(): String {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        return JSONObject().apply {
            put("accelerometer", sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null)
            put("gyroscope", sm.getDefaultSensor(Sensor.TYPE_GYROSCOPE) != null)
            put("magnetic", sm.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD) != null)
            put("light", sm.getDefaultSensor(Sensor.TYPE_LIGHT) != null)
            put("proximity", sm.getDefaultSensor(Sensor.TYPE_PROXIMITY) != null)
            put("pressure", sm.getDefaultSensor(Sensor.TYPE_PRESSURE) != null)
        }.toString()
    }

    @JavascriptInterface
    fun startSensor(type: String, callbackId: String) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        stopSensor()
        val sensorType = when (type) {
            "accelerometer" -> Sensor.TYPE_ACCELEROMETER
            "gyroscope" -> Sensor.TYPE_GYROSCOPE
            "magnetic" -> Sensor.TYPE_MAGNETIC_FIELD
            "light" -> Sensor.TYPE_LIGHT
            "proximity" -> Sensor.TYPE_PROXIMITY
            "pressure" -> Sensor.TYPE_PRESSURE
            else -> -1
        }
        if (sensorType < 0) {
            sendCallback(callbackId, errJson(Str.get(R.string.unknown_sensor_type_type, type)))
            return
        }
        val sensor = sm.getDefaultSensor(sensorType) ?: run {
            sendCallback(callbackId, errJson(Str.get(R.string.sensor_unavailable_type, type)))
            return
        }
        activeSensorType = type
        activeSensorCallbackId = callbackId
        activeSensorListener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val id = activeSensorCallbackId
                if (id.isEmpty()) return
                sendCallback(id, JSONObject().apply {
                    put("success", true)
                    put("timestamp", event.timestamp)
                    put("accuracy", event.accuracy)
                    when (activeSensorType) {
                        "accelerometer", "gyroscope", "magnetic" -> {
                            put("x", event.values[0])
                            put("y", event.values[1])
                            put("z", event.values[2])
                        }
                        "light" -> put("lux", event.values[0])
                        "proximity" -> put("distance", event.values[0])
                        "pressure" -> put("pressure", event.values[0])
                        else -> {
                            val arr = JSONArray()
                            event.values.forEach { arr.put(it) }
                            put("values", arr)
                        }
                    }
                }.toString())
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
                val id = activeSensorCallbackId
                if (id.isEmpty()) return
                sendCallback(id, JSONObject().apply {
                    put("type", "accuracy")
                    put("accuracy", accuracy)
                }.toString())
            }
        }
        sm.registerListener(activeSensorListener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
        sendCallback(callbackId, JSONObject().apply {
            put("success", true)
            put("message", Str.get(R.string.sensor_started))
            put("sensor", sensor.name)
        }.toString())
        Logger.i(TAG, Str.get(R.string.starting_sensor_type, type))
    }

    @JavascriptInterface
    fun stopSensor() {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        activeSensorListener?.let { sm.unregisterListener(it) }
        activeSensorListener = null
        activeSensorCallbackId = ""
        Logger.i(TAG, Str.get(R.string.stopping_sensor))
    }

    /** 宿主销毁时调用：注销活动传感器，防止监听器泄漏导致 CPU/电量消耗。 */
    fun destroy() {
        bridgeDestroyed = true
        pendingSpecialPermissionChecks.clear()
        activeHttpCalls.toList().forEach { it.cancel() }
        activeHttpCalls.clear()
        downloadWorkers.toList().forEach { it.interrupt() }
        activeGuiOpenThread?.interrupt()
        activeGuiOpenThread = null
        try {
            stopSensor()
        } catch (e: Exception) {
            Logger.w(TAG, Str.get(R.string.failed_to_stop_sensor_on_destroy, e.message ?: ""))
        }
        synchronized(pendingPermissionCallbacks) { pendingPermissionCallbacks.clear() }
    }

    // ==================== 18. 会话回执 ====================

    /**
     * 告诉宿主「我做完了」。参数与 [PluginSession] 一致：
     *
     * ```js
     * UINPlugin.finish({
     *   refresh: true,
     *   focus: "/storage/emulated/0/Download/a.txt",   // 可选：让用户看到哪个文件
     *   message: "已导出报告"                           // 可选：纯文本，限长 200 字
     * });
     * ```
     *
     * 只发回执、不关闭插件页；「完成并返回」还需要再调用
     * `UINPlugin.callHost('finish', '')`。不调也没关系：退出时宿主照样刷新当前窗格。
     * 重复调用只生效第一次；非法参数静默忽略（插件拿不到任何「路径存不存在」的反馈）。
     */
    @JavascriptInterface
    fun finish(json: String?) {
        val target = session ?: run {
            Logger.d(TAG, "finish ignored: no session bound (not running in PluginHostActivity)")
            return
        }
        val result = Bundle()
        if (!json.isNullOrBlank()) {
            try {
                val obj = JSONObject(json)
                result.putBoolean(PluginSession.KEY_REFRESH, obj.optBoolean(PluginSession.KEY_REFRESH, true))
                if (obj.has(PluginSession.KEY_FOCUS)) {
                    result.putString(PluginSession.KEY_FOCUS, obj.optString(PluginSession.KEY_FOCUS, ""))
                }
                if (obj.has(PluginSession.KEY_MESSAGE)) {
                    result.putString(PluginSession.KEY_MESSAGE, obj.optString(PluginSession.KEY_MESSAGE, ""))
                }
            } catch (e: Exception) {
                // 参数不是合法 JSON 就当成「刷新一次」，不向插件暴露错误细节
                Logger.w(TAG, "finish payload parse failed: ${e.message}")
            }
        }
        target.finish(result)
    }

    // ==================== 4. 位置 ====================

    @JavascriptInterface
    fun getLocation(): String {
        if (!hasPermission(Manifest.permission.ACCESS_FINE_LOCATION) &&
            !hasPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
        ) return "permission_denied"
        return try {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            val providers = lm.getProviders(true)
            var best: Location? = null
            providers.forEach { provider ->
                val location = lm.getLastKnownLocation(provider)
                if (location != null && (best == null || location.accuracy < best.accuracy)) {
                    best = location
                }
            }
            if (best == null) return Str.get(R.string.error_could_not_get_location)
            JSONObject().apply {
                put("latitude", best.latitude)
                put("longitude", best.longitude)
                put("accuracy", best.accuracy)
                put("altitude", best.altitude)
                put("speed", best.speed)
                put("bearing", best.bearing)
                put("provider", best.provider)
                put("time", best.time)
            }.toString()
        } catch (e: Exception) {
            errJson(e.message)
        }
    }

    @JavascriptInterface
    fun getAddress(lat: Double, lng: Double): String {
        if (!hasPermission(Manifest.permission.ACCESS_FINE_LOCATION) &&
            !hasPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
        ) return "permission_denied"
        return try {
            val geocoder = android.location.Geocoder(context)
            val addresses = geocoder.getFromLocation(lat, lng, 1)
            if (addresses == null || addresses.isEmpty()) {
                return Str.get(R.string.error_could_not_get_address)
            }
            val addr = addresses[0]
            JSONObject().apply {
                put("address", addr.getAddressLine(0) ?: "")
                put("country", addr.countryName ?: "")
                put("countryCode", addr.countryCode ?: "")
                put("state", addr.adminArea ?: "")
                put("city", addr.locality ?: "")
                put("district", addr.subLocality ?: "")
                put("postalCode", addr.postalCode ?: "")
                put("street", addr.thoroughfare ?: "")
                put("latitude", addr.latitude)
                put("longitude", addr.longitude)
                put("featureName", addr.featureName ?: "")
            }.toString()
        } catch (e: Exception) {
            errJson(e.message)
        }
    }

    // ==================== 5. 屏幕/显示 ====================

    @JavascriptInterface
    fun getScreenBrightness(): Int {
        return try {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
        } catch (e: Exception) {
            -1
        }
    }

    @JavascriptInterface
    fun getAutoBrightness(): Boolean {
        return try {
            val mode = Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE)
            mode == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
        } catch (e: Exception) {
            false
        }
    }

    @JavascriptInterface
    fun getDisplayInfo(): String {
        val dm = context.resources.displayMetrics
        return JSONObject().apply {
            put("width", dm.widthPixels)
            put("height", dm.heightPixels)
            put("widthDp", dm.widthPixels / dm.density)
            put("heightDp", dm.heightPixels / dm.density)
            put("density", dm.density)
            put("densityDpi", dm.densityDpi)
            put("scaledDensity", dm.scaledDensity)
            put("xdpi", dm.xdpi)
            put("ydpi", dm.ydpi)
        }.toString()
    }

    @JavascriptInterface
    fun getFontScale(): Float = context.resources.configuration.fontScale

    // ==================== 6. 系统设置状态 ====================

    @JavascriptInterface
    fun isAirplaneModeOn(): Boolean {
        return try {
            Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON) == 1
        } catch (e: Exception) {
            false
        }
    }

    @JavascriptInterface
    fun isBluetoothOn(): Boolean {
        return try {
            val adapter = android.bluetooth.BluetoothAdapter.getDefaultAdapter()
            adapter != null && adapter.isEnabled
        } catch (e: Exception) {
            false
        }
    }

    @JavascriptInterface
    fun isWifiOn(): Boolean {
        return try {
            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            wm.isWifiEnabled
        } catch (e: Exception) {
            false
        }
    }

    @JavascriptInterface
    fun isMobileDataOn(): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val caps = cm.getNetworkCapabilities(cm.activeNetwork)
                caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
            } else {
                @Suppress("DEPRECATION")
                val networkInfo = cm.getNetworkInfo(ConnectivityManager.TYPE_MOBILE)
                networkInfo != null && networkInfo.isConnected
            }
        } catch (e: Exception) {
            false
        }
    }

    @JavascriptInterface
    fun isLocationOn(): Boolean {
        return try {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            lm.isProviderEnabled(LocationManager.GPS_PROVIDER) || lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        } catch (e: Exception) {
            false
        }
    }

    @JavascriptInterface
    fun isNfcOn(): Boolean {
        return try {
            val nfcManager = context.getSystemService(Context.NFC_SERVICE) as android.nfc.NfcManager
            val adapter = nfcManager.defaultAdapter
            adapter != null && adapter.isEnabled
        } catch (e: Exception) {
            false
        }
    }

    @JavascriptInterface
    fun isAutoRotateOn(): Boolean {
        return try {
            Settings.System.getInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION) == 1
        } catch (e: Exception) {
            false
        }
    }

    @JavascriptInterface
    fun isDndOn(): Boolean {
        return try {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_PRIORITY
        } catch (e: Exception) {
            false
        }
    }

    // ==================== 7. 存储信息 ====================

    @JavascriptInterface
    fun getTotalStorage(): String {
        return try {
            val stat = StatFs(Environment.getDataDirectory().path)
            val total = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR2) {
                stat.totalBytes
            } else {
                stat.blockCount.toLong() * stat.blockSize
            }
            formatFileSize(total)
        } catch (e: Exception) {
            Str.get(R.string.unknown)
        }
    }

    @JavascriptInterface
    fun getFreeStorage(): String {
        return try {
            val stat = StatFs(Environment.getDataDirectory().path)
            val free = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR2) {
                stat.availableBytes
            } else {
                stat.availableBlocks.toLong() * stat.blockSize
            }
            formatFileSize(free)
        } catch (e: Exception) {
            Str.get(R.string.unknown)
        }
    }

    @JavascriptInterface
    fun getUsedStorage(): String {
        return try {
            val stat = StatFs(Environment.getDataDirectory().path)
            val total = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR2) {
                stat.totalBytes
            } else {
                stat.blockCount.toLong() * stat.blockSize
            }
            val free = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR2) {
                stat.availableBytes
            } else {
                stat.availableBlocks.toLong() * stat.blockSize
            }
            formatFileSize(total - free)
        } catch (e: Exception) {
            Str.get(R.string.unknown)
        }
    }

    @JavascriptInterface
    fun getStoragePercentage(): Int {
        return try {
            val stat = StatFs(Environment.getDataDirectory().path)
            val total = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR2) {
                stat.totalBytes
            } else {
                stat.blockCount.toLong() * stat.blockSize
            }
            val free = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR2) {
                stat.availableBytes
            } else {
                stat.availableBlocks.toLong() * stat.blockSize
            }
            ((total - free).toFloat() / total * 100).roundToInt()
        } catch (e: Exception) {
            0
        }
    }

    // ==================== 8. 网络数据 ====================

    @JavascriptInterface
    fun getNetworkInfo(): String {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        @Suppress("DEPRECATION")
        val activeNetwork = cm.activeNetworkInfo
        return JSONObject().apply {
            val isConnected = activeNetwork != null && activeNetwork.isConnected
            put("connected", isConnected)
            if (isConnected && activeNetwork != null) {
                put("type", activeNetwork.typeName ?: "")
                activeNetwork.subtypeName?.let { put("subtype", it) }
                put("isWifi", activeNetwork.type == ConnectivityManager.TYPE_WIFI)
                put("isMobile", activeNetwork.type == ConnectivityManager.TYPE_MOBILE)
            }
        }.toString()
    }

    @JavascriptInterface
    fun isNetworkAvailable(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        @Suppress("DEPRECATION")
        val activeNetwork = cm.activeNetworkInfo
        return activeNetwork != null && activeNetwork.isConnected
    }

    @JavascriptInterface
    fun isWifiConnected(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        @Suppress("DEPRECATION")
        val activeNetwork = cm.activeNetworkInfo
        return activeNetwork != null && activeNetwork.isConnected && activeNetwork.type == ConnectivityManager.TYPE_WIFI
    }

    @JavascriptInterface
    fun isMobileConnected(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        @Suppress("DEPRECATION")
        val activeNetwork = cm.activeNetworkInfo
        return activeNetwork != null && activeNetwork.isConnected && activeNetwork.type == ConnectivityManager.TYPE_MOBILE
    }

    @JavascriptInterface
    fun getIpAddress(): String {
        if (!hasPermission(Manifest.permission.ACCESS_NETWORK_STATE)) return "0.0.0.0"
        return try {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val ni = interfaces.nextElement()
                val addresses = ni.inetAddresses
                while (addresses.hasMoreElements()) {
                    val address = addresses.nextElement()
                    if (!address.isLoopbackAddress) {
                        val hostAddress = address.hostAddress ?: continue
                        if (hostAddress.contains(".")) {
                            return hostAddress
                        }
                    }
                }
            }
            "0.0.0.0"
        } catch (e: Exception) {
            "0.0.0.0"
        }
    }

    @JavascriptInterface
    fun getWifiInfo(): String {
        if (!hasPermission(Manifest.permission.ACCESS_WIFI_STATE) &&
            !hasPermission(Manifest.permission.ACCESS_NETWORK_STATE)
        ) return "permission_denied"
        return try {
            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            val wifiInfo = wm.connectionInfo
            if (wifiInfo == null) return Str.get(R.string.error_no_wifi_connection)
            JSONObject().apply {
                put("ssid", wifiInfo.ssid ?: "")
                put("bssid", wifiInfo.bssid ?: "")
                put("rssi", wifiInfo.rssi)
                put("linkSpeed", wifiInfo.linkSpeed)
                put("frequency", wifiInfo.frequency)
                put("ip", wifiInfo.ipAddress?.let { 
                    val ip = it.toInt()
                    String.format("%d.%d.%d.%d", ip and 0xff, ip shr 8 and 0xff, ip shr 16 and 0xff, ip shr 24 and 0xff)
                } ?: "")
                put("networkId", wifiInfo.networkId)
            }.toString()
        } catch (e: Exception) {
            errJson(e.message)
        }
    }

    @JavascriptInterface
    fun getSignalStrength(): Int {
        if (!hasPermission(Manifest.permission.ACCESS_WIFI_STATE) &&
            !hasPermission(Manifest.permission.ACCESS_NETWORK_STATE)
        ) return -100
        return try {
            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            val wifiInfo = wm.connectionInfo
            wifiInfo?.rssi ?: -100
        } catch (e: Exception) {
            -100
        }
    }

    @JavascriptInterface
    fun getOperatorInfo(): String {
        if (!hasPermission(Manifest.permission.READ_PHONE_STATE)) return "permission_denied"
        return try {
            val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
            JSONObject().apply {
                put("networkOperator", tm.networkOperator ?: "")
                put("networkOperatorName", tm.networkOperatorName ?: "")
                put("networkCountry", tm.networkCountryIso ?: "")
                put("simOperator", tm.simOperator ?: "")
                put("simOperatorName", tm.simOperatorName ?: "")
                put("simCountry", tm.simCountryIso ?: "")
                put("phoneType", tm.phoneType)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    put("dataState", tm.dataState)
                    put("dataNetworkType", tm.dataNetworkType)
                }
            }.toString()
        } catch (e: Exception) {
            errJson(e.message)
        }
    }

    // ==================== 9. 电池 ====================

    @JavascriptInterface
    fun getBatteryInfo(): String {
        return try {
            val bm = context.getSystemService(Context.BATTERY_SERVICE) as android.os.BatteryManager
            val level = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                bm.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY)
            } else {
                val intent = context.registerReceiver(null, android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                val level = intent?.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1) ?: -1
                val scale = intent?.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1) ?: -1
                if (level >= 0 && scale > 0) (level * 100 / scale) else -1
            }
            val status = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                bm.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_STATUS)
            } else {
                val intent = context.registerReceiver(null, android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                intent?.getIntExtra(android.os.BatteryManager.EXTRA_STATUS, -1) ?: -1
            }
            val isCharging = status == android.os.BatteryManager.BATTERY_STATUS_CHARGING ||
                    status == android.os.BatteryManager.BATTERY_STATUS_FULL
            JSONObject().apply {
                put("level", level)
                put("isCharging", isCharging)
                put("status", when (status) {
                    android.os.BatteryManager.BATTERY_STATUS_CHARGING -> "charging"
                    android.os.BatteryManager.BATTERY_STATUS_DISCHARGING -> "discharging"
                    android.os.BatteryManager.BATTERY_STATUS_FULL -> "full"
                    android.os.BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "not_charging"
                    else -> "unknown"
                })
            }.toString()
        } catch (e: Exception) {
            errJson(e.message)
        }
    }

    // ==================== 10. 音频 ====================

    @JavascriptInterface
    fun getVolume(): Int {
        return try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            am.getStreamVolume(AudioManager.STREAM_MUSIC)
        } catch (e: Exception) {
            0
        }
    }

    @JavascriptInterface
    fun getMaxVolume(): Int {
        return try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        } catch (e: Exception) {
            0
        }
    }

    @JavascriptInterface
    fun getVolumePercentage(): Int {
        return try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            val current = am.getStreamVolume(AudioManager.STREAM_MUSIC)
            if (max == 0) 0 else (current.toFloat() / max * 100).roundToInt()
        } catch (e: Exception) {
            0
        }
    }

    @JavascriptInterface
    fun isHeadphonesConnected(): Boolean {
        return try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            am.isWiredHeadsetOn || am.isBluetoothA2dpOn
        } catch (e: Exception) {
            false
        }
    }

    // ==================== 11. 时间/日期 ====================

    @JavascriptInterface
    fun getCurrentTime(): String {
        return SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
    }

    @JavascriptInterface
    fun getCurrentTimestamp(): Long = System.currentTimeMillis()

    @JavascriptInterface
    fun getTimezone(): String = TimeZone.getDefault().id

    @JavascriptInterface
    fun getTimezoneOffset(): Int = TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 3600000

    @JavascriptInterface
    fun isDaylightSaving(): Boolean = TimeZone.getDefault().inDaylightTime(Date())

    @JavascriptInterface
    fun getSystemTime(): Long = System.currentTimeMillis()

    // ==================== 12. 系统语言 ====================

    @JavascriptInterface
    fun getSystemLanguage(): String = Locale.getDefault().language

    @JavascriptInterface
    fun getSystemCountry(): String = Locale.getDefault().country

    @JavascriptInterface
    fun getLocale(): String = Locale.getDefault().toString()

    @JavascriptInterface
    fun getDisplayLanguage(): String = Locale.getDefault().displayLanguage

    // ==================== 13. 应用管理 ====================

    @JavascriptInterface
    fun isAppInstalled(packageName: String): Boolean {
        if (packageName.isEmpty()) return false
        return try {
            context.packageManager.getPackageInfo(packageName, 0)
            true
        } catch (e: PackageManager.NameNotFoundException) {
            false
        }
    }

    @JavascriptInterface
    fun getAppName(packageName: String): String {
        if (packageName.isEmpty()) return ""
        return try {
            val appInfo = context.packageManager.getApplicationInfo(packageName, 0)
            context.packageManager.getApplicationLabel(appInfo).toString()
        } catch (e: Exception) {
            packageName
        }
    }

    @JavascriptInterface
    fun getAppVersion(packageName: String): String {
        if (packageName.isEmpty()) return ""
        return try {
            context.packageManager.getPackageInfo(packageName, 0).versionName ?: ""
        } catch (e: Exception) {
            ""
        }
    }

    @JavascriptInterface
    fun openApp(packageName: String): Boolean {
        if (packageName.isEmpty()) return false
        return try {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launchIntent)
                true
            } else {
                false
            }
        } catch (e: Exception) {
            false
        }
    }

    @JavascriptInterface
    fun getAppInfo(): String {
        return try {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            JSONObject().apply {
                put("packageName", info.packageName)
                put("versionName", info.versionName)
                put("versionCode", if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode else info.versionCode)
                put("firstInstallTime", info.firstInstallTime)
                put("lastUpdateTime", info.lastUpdateTime)
                put("sharedUserId", info.sharedUserId ?: "")
            }.toString()
        } catch (e: Exception) {
            errJson(e.message)
        }
    }

    // ==================== 14. 存储 API（插件数据） ====================

    @JavascriptInterface
    fun setStorage(key: String, value: String) {

        if (key.isEmpty()) return
        ensureMigration()
        getPluginContext()?.putString(key, value)
    }

    @JavascriptInterface
    fun getStorage(key: String): String {

        if (key.isEmpty()) return ""
        ensureMigration()
        return getPluginContext()?.getString(key, "") ?: ""
    }

    @JavascriptInterface
    fun setStorageInt(key: String, value: Int) {

        if (key.isEmpty()) return
        ensureMigration()
        getPluginContext()?.putInt(key, value)
    }

    @JavascriptInterface
    fun getStorageInt(key: String, defaultValue: Int): Int {

        if (key.isEmpty()) return defaultValue
        ensureMigration()
        return getPluginContext()?.getInt(key, defaultValue) ?: defaultValue
    }

    @JavascriptInterface
    fun setStorageLong(key: String, value: Long) {

        if (key.isEmpty()) return
        ensureMigration()
        getPluginContext()?.putLong(key, value)
    }

    @JavascriptInterface
    fun getStorageLong(key: String, defaultValue: Long): Long {

        if (key.isEmpty()) return defaultValue
        ensureMigration()
        return getPluginContext()?.getLong(key, defaultValue) ?: defaultValue
    }

    @JavascriptInterface
    fun setStorageBool(key: String, value: Boolean) {

        if (key.isEmpty()) return
        ensureMigration()
        getPluginContext()?.putBoolean(key, value)
    }

    @JavascriptInterface
    fun getStorageBool(key: String, defaultValue: Boolean): Boolean {

        if (key.isEmpty()) return defaultValue
        ensureMigration()
        return getPluginContext()?.getBoolean(key, defaultValue) ?: defaultValue
    }

    @JavascriptInterface
    fun setStorageFloat(key: String, value: Float) {

        if (key.isEmpty()) return
        ensureMigration()
        getPluginContext()?.putFloat(key, value)
    }

    @JavascriptInterface
    fun getStorageFloat(key: String, defaultValue: Float): Float {

        if (key.isEmpty()) return defaultValue
        ensureMigration()
        return getPluginContext()?.getFloat(key, defaultValue) ?: defaultValue
    }

    @JavascriptInterface
    fun setStorageJSON(key: String, json: String) {

        if (key.isEmpty()) return
        ensureMigration()
        try {
            val obj = JSONObject(json)
            getPluginContext()?.putJSON(key, obj)
        } catch (e: Exception) {
            Logger.e(TAG, Str.get(R.string.invalid_json), e)
        }
    }

    @JavascriptInterface
    fun getStorageJSON(key: String): String {

        if (key.isEmpty()) return "{}"
        ensureMigration()
        return getPluginContext()?.getJSON(key)?.toString() ?: "{}"
    }

    @JavascriptInterface
    fun removeStorage(key: String) {

        if (key.isEmpty()) return
        ensureMigration()
        getPluginContext()?.remove(key)
    }

    @JavascriptInterface
    fun clearStorage() {

        ensureMigration()
        getPluginContext()?.clearAll()
    }

    @JavascriptInterface
    fun containsStorageKey(key: String): Boolean {

        if (key.isEmpty()) return false
        ensureMigration()
        return getPluginContext()?.contains(key) ?: false
    }

    @JavascriptInterface
    fun getAllStorage(): String {

        ensureMigration()
        val pctx = getPluginContext() ?: return "{}"
        return try {
            JSONObject(pctx.getAllEntries()).toString()
        } catch (e: Exception) {
            "{}"
        }
    }

    @JavascriptInterface
    fun getStorageKeys(): String {

        ensureMigration()
        val pctx = getPluginContext() ?: return "[]"
        return try {
            JSONArray(pctx.getAllKeys()).toString()
        } catch (e: Exception) {
            "[]"
        }
    }

    @JavascriptInterface
    fun getAllKeys(): String = getStorageKeys()
    @JavascriptInterface
    fun getAllData(): String = getAllStorage()

    // ==================== 15. 批量操作 ====================

    @JavascriptInterface
    fun setStorageBatch(jsonData: String): Boolean {

        ensureMigration()
        return try {
            val obj = JSONObject(jsonData)
            val pctx = getPluginContext() ?: return false
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val value = obj.getString(key)
                pctx.putString(key, value)
            }
            true
        } catch (e: Exception) {
            Logger.e(TAG, Str.get(R.string.batch_storage_failed), e)
            false
        }
    }

    @JavascriptInterface
    fun getStorageBatch(keys: String): String {

        ensureMigration()
        return try {
            val keyArray = JSONArray(keys)
            val result = JSONObject()
            val pctx = getPluginContext() ?: return "{}"
            for (i in 0 until keyArray.length()) {
                val key = keyArray.getString(i)
                result.put(key, pctx.getString(key, ""))
            }
            result.toString()
        } catch (e: Exception) {
            "{}"
        }
    }

    // ==================== 16. 存储统计 ====================

    @JavascriptInterface
    fun getStorageStats(): String {

        ensureMigration()
        val pctx = getPluginContext() ?: return "{}"
        return try {
            val stats = pctx.getStorageStats()
            JSONObject().apply {
                put("kvCount", stats.kvCount)
                put("fileCount", stats.fileCount)
                put("totalFileSize", stats.totalFileSize)
                put("cacheSize", stats.cacheSize)
                put("dataVersion", pctx.getDataVersion())
                put("totalSize", stats.totalFileSize + stats.cacheSize)
            }.toString()
        } catch (e: Exception) {
            "{}"
        }
    }

    @JavascriptInterface
    fun getPluginDataSize(): String {

        ensureMigration()
        val pctx = getPluginContext() ?: return "0"
        return try {
            val stats = pctx.getStorageStats()
            formatFileSize(stats.totalFileSize + stats.cacheSize)
        } catch (e: Exception) {
            "0"
        }
    }

    @JavascriptInterface
    fun clearAllPluginData() {

        ensureMigration()
        getPluginContext()?.deleteAllPluginData()
        Logger.i(TAG, Str.get(R.string.all_plugin_data_cleared))
    }

    @JavascriptInterface
    fun getDataVersion(): Int {

        ensureMigration()
        return getPluginContext()?.getDataVersion() ?: 0
    }

    @JavascriptInterface
    fun exportData(): String {

        ensureMigration()
        val pctx = getPluginContext() ?: return "{}"
        return try {
            JSONObject().apply {
                put("pluginId", pluginId)
                put("pluginName", pluginInfo.name)
                put("version", pluginInfo.version)
                put("exportTime", System.currentTimeMillis())
                put("data", JSONObject(pctx.getAllEntries()))
            }.toString()
        } catch (e: Exception) {
            "{}"
        }
    }

    @JavascriptInterface
    fun importData(jsonData: String): Boolean {

        ensureMigration()
        return try {
            val obj = JSONObject(jsonData)
            val data = obj.optJSONObject("data")
            if (data == null) return false
            val pctx = getPluginContext() ?: return false
            val keys = data.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val value = data.getString(key)
                pctx.putString(key, value)
            }
            true
        } catch (e: Exception) {
            Logger.e(TAG, Str.get(R.string.failed_to_import_data), e)
            false
        }
    }

    // ==================== 17. 文件操作 ====================

    /** C-41：收敛到 PluginContext 的单一实现，避免两份校验逻辑日后分叉 */
    private fun getSafeFile(fileName: String): File? =
        getPluginContext()?.resolveSafe(fileName)

    @JavascriptInterface
    fun writeFile(fileName: String, content: String): Boolean {

        if (fileName.isEmpty()) return false
        ensureMigration()
        return getPluginContext()?.writeFile(fileName, content) ?: false
    }

    @JavascriptInterface
    fun readFile(fileName: String): String? {

        if (fileName.isEmpty()) return null
        ensureMigration()
        return getPluginContext()?.readFile(fileName)
    }

    @JavascriptInterface
    fun deleteFile(fileName: String): Boolean {

        if (fileName.isEmpty()) return false
        ensureMigration()
        return getPluginContext()?.deletePluginFile(fileName) ?: false
    }

    @JavascriptInterface
    fun fileExists(fileName: String): Boolean {

        if (fileName.isEmpty()) return false
        ensureMigration()
        return getPluginContext()?.fileExists(fileName) ?: false
    }

    @JavascriptInterface
    fun listFiles(): String {

        ensureMigration()
        val pctx = getPluginContext() ?: return "[]"
        return try {
            JSONArray(pctx.listPluginFiles()).toString()
        } catch (e: Exception) {
            "[]"
        }
    }

    @JavascriptInterface
    fun getFileSize(fileName: String): Long {

        if (fileName.isEmpty()) return 0L
        ensureMigration()
        return getPluginContext()?.getPluginFileSize(fileName) ?: 0L
    }

    @JavascriptInterface
    fun getFileInfo(fileName: String): String {

        if (fileName.isEmpty()) return "{}"
        ensureMigration()
        val file = getSafeFile(fileName) ?: return "{}"
        return try {
            JSONObject().apply {
                put("name", file.name)
                put("path", file.absolutePath)
                put("size", file.length())
                put("isFile", file.isFile)
                put("isDirectory", file.isDirectory)
                put("exists", file.exists())
                put("lastModified", file.lastModified())
                put("canRead", file.canRead())
                put("canWrite", file.canWrite())
                put("canExecute", file.canExecute())
            }.toString()
        } catch (e: Exception) {
            "{}"
        }
    }

    @JavascriptInterface
    fun getFileList(directory: String): String {

        ensureMigration()
        val pctx = getPluginContext() ?: return "[]"
        val dir = if (directory.isEmpty()) pctx.getPluginDataDir() else getSafeFile(directory)
        if (dir == null || !dir.exists() || !dir.isDirectory) return "[]"
        return try {
            val result = JSONArray()
            dir.listFiles()?.forEach { file ->
                result.put(JSONObject().apply {
                    put("name", file.name)
                    put("path", file.absolutePath)
                    put("size", file.length())
                    put("isFile", file.isFile)
                    put("isDirectory", file.isDirectory)
                    put("lastModified", file.lastModified())
                })
            }
            result.toString()
        } catch (e: Exception) {
            "[]"
        }
    }

    @JavascriptInterface
    fun createDir(dirName: String): Boolean {

        if (dirName.isEmpty()) return false
        ensureMigration()
        val dir = getSafeFile(dirName) ?: return false
        return try { dir.mkdirs() } catch (e: Exception) { false }
    }

    @JavascriptInterface
    fun deleteDir(dirName: String): Boolean {

        if (dirName.isEmpty()) return false
        ensureMigration()
        val dir = getSafeFile(dirName) ?: return false
        return try { dir.deleteRecursively() } catch (e: Exception) { false }
    }

    @JavascriptInterface
    fun isDirectory(fileName: String): Boolean {

        if (fileName.isEmpty()) return false
        ensureMigration()
        val file = getSafeFile(fileName) ?: return false
        return file.isDirectory
    }

    @JavascriptInterface
    fun renameFile(oldName: String, newName: String): Boolean {

        if (oldName.isEmpty() || newName.isEmpty()) return false
        ensureMigration()
        val oldFile = getSafeFile(oldName) ?: return false
        val newFile = getSafeFile(newName) ?: return false
        return try { oldFile.renameTo(newFile) } catch (e: Exception) { false }
    }

    @JavascriptInterface
    fun copyFile(srcName: String, dstName: String): Boolean {

        if (srcName.isEmpty() || dstName.isEmpty()) return false
        ensureMigration()
        val src = getSafeFile(srcName) ?: return false
        val dst = getSafeFile(dstName) ?: return false
        return try { src.copyTo(dst, overwrite = true); true } catch (e: Exception) { false }
    }

    @JavascriptInterface
    fun moveFile(srcName: String, dstName: String): Boolean {

        if (srcName.isEmpty() || dstName.isEmpty()) return false
        ensureMigration()
        val src = getSafeFile(srcName) ?: return false
        val dst = getSafeFile(dstName) ?: return false
        return try { src.renameTo(dst) } catch (e: Exception) { false }
    }

    @JavascriptInterface
    fun exists(path: String): Boolean {

        if (path.isEmpty()) return false
        ensureMigration()
        val file = getSafeFile(path) ?: return false
        return file.exists()
    }

    @JavascriptInterface
    fun clearCache() {

        ensureMigration()
        getPluginContext()?.clearPluginCache()
    }

    @JavascriptInterface
    fun clearPluginCache() = clearCache()

    // ==================== 18. HTTP ====================

    @JavascriptInterface
    fun callBackendApi(path: String, method: String, body: String?, callbackId: String) {
        val activity = context as? PluginHostActivity
        if (activity == null) {
            sendCallback(callbackId, Str.get(R.string.error_could_not_get_activity))
            return
        }
        activity.callBackendApi(path, method, body) { success, response ->
            sendCallback(callbackId, JSONObject().apply {
                put("success", success)
                put("data", response ?: "")
            }.toString())
        }
    }

    @JavascriptInterface
    fun httpGet(url: String, callbackId: String) {
        if (url.isEmpty()) {
            sendCallback(callbackId, Str.get(R.string.success_false_error_url_must_not_be))
            return
        }
        val request = try {
            Request.Builder()
                .url(url)
                .get()
                .header("User-Agent", "UIN-Tool-WebPlugin/$pluginId")
                .build()
        } catch (e: Exception) {
            sendCallback(callbackId, errJson(Str.get(R.string.invalid_url_e_message, e.message)))
            return
        }
        enqueueTracked(request, object : Callback {
            override fun onFailure(call: Call, e: java.io.IOException) {
                sendCallback(callbackId, errJson(e.message))
            }
            override fun onResponse(call: Call, response: Response) {
                response.use {
                    try {
                        val data = readBodyCapped(it)
                        sendCallback(callbackId, JSONObject().apply {
                            put("success", it.isSuccessful)
                            put("statusCode", it.code)
                            put("data", data)
                        }.toString())
                    } catch (e: java.io.IOException) {
                        sendCallback(callbackId, errJson(e.message))
                    }
                }
            }
        })
    }

    @JavascriptInterface
    fun httpPost(url: String, jsonBody: String, callbackId: String) {
        if (url.isEmpty()) {
            sendCallback(callbackId, Str.get(R.string.success_false_error_url_must_not_be))
            return
        }
        val mediaType = "application/json; charset=utf-8".toMediaType()
        val body = jsonBody.toRequestBody(mediaType)
        val request = try {
            Request.Builder()
                .url(url)
                .post(body)
                .header("User-Agent", "UIN-Tool-WebPlugin/$pluginId")
                .build()
        } catch (e: Exception) {
            sendCallback(callbackId, errJson(Str.get(R.string.invalid_url_e_message, e.message)))
            return
        }
        enqueueTracked(request, object : Callback {
            override fun onFailure(call: Call, e: java.io.IOException) {
                sendCallback(callbackId, errJson(e.message))
            }
            override fun onResponse(call: Call, response: Response) {
                response.use {
                    try {
                        val data = readBodyCapped(it)
                        sendCallback(callbackId, JSONObject().apply {
                            put("success", it.isSuccessful)
                            put("statusCode", it.code)
                            put("data", data)
                        }.toString())
                    } catch (e: java.io.IOException) {
                        sendCallback(callbackId, errJson(e.message))
                    }
                }
            }
        })
    }

    @JavascriptInterface
    fun httpPut(url: String, jsonBody: String, callbackId: String) {
        if (url.isEmpty()) {
            sendCallback(callbackId, Str.get(R.string.success_false_error_url_must_not_be))
            return
        }
        val mediaType = "application/json; charset=utf-8".toMediaType()
        val body = jsonBody.toRequestBody(mediaType)
        val request = try {
            Request.Builder()
                .url(url)
                .put(body)
                .header("User-Agent", "UIN-Tool-WebPlugin/$pluginId")
                .build()
        } catch (e: Exception) {
            sendCallback(callbackId, errJson(Str.get(R.string.invalid_url_e_message, e.message)))
            return
        }
        enqueueTracked(request, object : Callback {
            override fun onFailure(call: Call, e: java.io.IOException) {
                sendCallback(callbackId, errJson(e.message))
            }
            override fun onResponse(call: Call, response: Response) {
                response.use {
                    try {
                        val data = readBodyCapped(it)
                        sendCallback(callbackId, JSONObject().apply {
                            put("success", it.isSuccessful)
                            put("statusCode", it.code)
                            put("data", data)
                        }.toString())
                    } catch (e: java.io.IOException) {
                        sendCallback(callbackId, errJson(e.message))
                    }
                }
            }
        })
    }

    @JavascriptInterface
    fun httpDelete(url: String, callbackId: String) {
        if (url.isEmpty()) {
            sendCallback(callbackId, Str.get(R.string.success_false_error_url_must_not_be))
            return
        }
        val request = try {
            Request.Builder()
                .url(url)
                .delete()
                .header("User-Agent", "UIN-Tool-WebPlugin/$pluginId")
                .build()
        } catch (e: Exception) {
            sendCallback(callbackId, errJson(Str.get(R.string.invalid_url_e_message, e.message)))
            return
        }
        enqueueTracked(request, object : Callback {
            override fun onFailure(call: Call, e: java.io.IOException) {
                sendCallback(callbackId, errJson(e.message))
            }
            override fun onResponse(call: Call, response: Response) {
                response.use {
                    try {
                        val data = readBodyCapped(it)
                        sendCallback(callbackId, JSONObject().apply {
                            put("success", it.isSuccessful)
                            put("statusCode", it.code)
                            put("data", data)
                        }.toString())
                    } catch (e: java.io.IOException) {
                        sendCallback(callbackId, errJson(e.message))
                    }
                }
            }
        })
    }

    @JavascriptInterface
    fun downloadFile(url: String, fileName: String, callbackId: String) {
        if (url.isEmpty() || fileName.isEmpty()) {
            sendCallback(callbackId, Str.get(R.string.success_false_error_url_or_file_name))
            return
        }
        val worker = Thread({
            try {
                if (bridgeDestroyed) return@Thread
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", "UIN-Tool-WebPlugin/$pluginId")
                    .build()
                executeTracked(request).use { response ->
                    if (!response.isSuccessful) {
                        sendCallback(callbackId, errJson("HTTP ${response.code}"))
                        return@Thread
                    }
                    val body = response.body ?: run {
                        sendCallback(callbackId, Str.get(R.string.success_false_error_empty_response_body))
                        return@Thread
                    }
                    val pctx = getPluginContext()
                    if (pctx == null) {
                        sendCallback(callbackId, Str.get(R.string.success_false_error_could_not_get_st))
                        return@Thread
                    }
                    val safeFile = getSafeFile(fileName)
                    if (safeFile == null) {
                        sendCallback(callbackId, Str.get(R.string.success_false_error_invalid_file_name))
                        return@Thread
                    }
                    if (safeFile.exists() && !safeFile.isFile) throw java.io.IOException("download target is not a file")
                    // C-37：下载原先无任何上限（可把存储写满），Content-Length 与流式双重封顶
                    if (body.contentLength() > MAX_DOWNLOAD_BYTES) {
                        sendCallback(callbackId, errJson("file too large (>$MAX_DOWNLOAD_BYTES bytes)"))
                        return@Thread
                    }
                    val parent = safeFile.parentFile
                    if (parent == null || (!parent.isDirectory && !parent.mkdirs())) {
                        throw java.io.IOException("cannot create download directory")
                    }
                    // M-4：先写 .part，成功后再改名；失败/超限删除半成品，
                    // 避免把原目标文件覆盖成截断内容。
                    val tempFile = File(parent, ".${safeFile.name}.${java.util.UUID.randomUUID()}.part")
                    try {
                        FileOutputStream(tempFile).use { fos ->
                            body.byteStream().use { input ->
                                val buf = ByteArray(8192)
                                var total = 0L
                                while (true) {
                                    val n = input.read(buf)
                                    if (n < 0) break
                                    if (bridgeDestroyed) throw java.io.IOException("plugin bridge destroyed")
                                    total += n
                                    if (total > MAX_DOWNLOAD_BYTES) {
                                        throw java.io.IOException("download exceeds $MAX_DOWNLOAD_BYTES bytes")
                                    }
                                    fos.write(buf, 0, n)
                                }
                            }
                            fos.fd.sync()
                        }
                        val expectedLength = body.contentLength()
                        if (expectedLength >= 0 && tempFile.length() != expectedLength) {
                            throw java.io.IOException("incomplete download: ${tempFile.length()}/$expectedLength bytes")
                        }
                        if (bridgeDestroyed) throw java.io.IOException("plugin bridge destroyed")
                        if (!tempFile.renameTo(safeFile)) {
                            val rollback = File(parent, ".${safeFile.name}.rollback_${java.util.UUID.randomUUID()}")
                            val hadTarget = safeFile.exists()
                            if (hadTarget && !safeFile.renameTo(rollback)) {
                                throw java.io.IOException("cannot preserve existing download")
                            }
                            if (!tempFile.renameTo(safeFile)) {
                                if (hadTarget && !rollback.renameTo(safeFile)) {
                                    throw java.io.IOException("download publish failed; original retained at ${rollback.absolutePath}")
                                }
                                throw java.io.IOException("cannot publish downloaded file")
                            }
                            if (hadTarget && !rollback.delete()) {
                                Logger.w(TAG, "download saved; previous file retained at ${rollback.absolutePath}")
                            }
                        }
                    } catch (e: Exception) {
                        runCatching { tempFile.delete() }
                        throw e
                    }
                    sendCallback(callbackId, JSONObject().apply {
                        put("success", true)
                        put("file", safeFile.absolutePath)
                        put("size", safeFile.length())
                    }.toString())
                }
            } catch (e: Exception) {
                sendCallback(callbackId, errJson(e.message))
            } finally {
                val thread = Thread.currentThread()
                downloadWorkers.remove(thread)
                workerCalls.remove(thread)?.let(activeHttpCalls::remove)
            }
        }, "plugin-download").apply { isDaemon = true }
        downloadWorkers.add(worker)
        if (bridgeDestroyed) {
            downloadWorkers.remove(worker)
            return
        }
        worker.start()
    }

    // ==================== 19. 权限 ====================

    @JavascriptInterface
    fun checkPermission(permission: String): Boolean {
        if (permission.isEmpty()) return false
        // 存储类探测：按宿主实际能力回答，避免「文件能读写，但探测结果为 false」。
        if (PermissionUtils.isStoragePermission(permission)) {
            return PermissionUtils.isStorageAvailable(context)
        }
        // 剪贴板伪权限：没有对应的 Android 权限，宿主自身即可读写。
        if (permission == "READ_CLIPBOARD" || permission == "WRITE_CLIPBOARD") return true
        return PermissionUtils.hasPermission(context, permission) ||
            PermissionUtils.hasSpecialPermission(context, permission)
    }

    @JavascriptInterface
    fun requestPermission(permission: String, callbackId: String) {
        if (permission.isEmpty()) {
            sendCallback(callbackId, Str.get(R.string.success_false_error_permission_name_must))
            return
        }
        // 存储类请求：直接按宿主能力回答，不弹插件权限门。
        if (PermissionUtils.isStoragePermission(permission)) {
            if (PermissionUtils.isStorageAvailable(context)) {
                sendCallback(callbackId, Str.get(R.string.success_true_message_permission_granted))
            } else {
                try {
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                    intent.data = Uri.parse("package:${context.packageName}")
                    context.startActivity(intent)
                    sendCallback(callbackId, Str.get(R.string.success_false_message_please_enable))
                } catch (e: Exception) {
                    sendCallback(callbackId, errJson(Str.get(R.string.failed_to_open_settings_e_message_2, e.message)))
                }
            }
            return
        }
        if (checkPermission(permission)) {
            sendCallback(callbackId, Str.get(R.string.success_true_message_permission_granted))
            return
        }
        if (PermissionUtils.isSpecialPermission(permission)) {
            try {
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                intent.data = Uri.parse("package:${context.packageName}")
                context.startActivity(intent)
                sendCallback(callbackId, Str.get(R.string.success_false_message_please_enable))
            } catch (e: Exception) {
                sendCallback(callbackId, errJson(Str.get(R.string.failed_to_open_settings_e_message_2, e.message)))
            }
            return
        }
        getActivity()?.let { activity ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                launchPermissionRequest(activity, listOf(permission), callbackId, bulk = false)
                Logger.i(TAG, Str.get(R.string.requesting_permission_permission, permission))
            } else {
                sendCallback(callbackId, Str.get(R.string.success_true_message_permission_granted))
            }
        } ?: run {
            sendCallback(callbackId, Str.get(R.string.success_false_error_could_not_get))
        }
    }

    @JavascriptInterface
    fun requestPermissions(permissions: String, callbackId: String) {
        try {
            val permArray = JSONArray(permissions)
            val permList = mutableListOf<String>()
            for (i in 0 until permArray.length()) {
                val perm = permArray.getString(i)
                if (!checkPermission(perm)) permList.add(perm)
            }
            if (permList.isEmpty()) {
                sendCallback(callbackId, Str.get(R.string.success_true_message_all_permissions))
                return
            }
            val normalPerms = permList.filter { !PermissionUtils.isSpecialPermission(it) }
            val specialPerms = permList.filter { PermissionUtils.isSpecialPermission(it) }
            if (specialPerms.isNotEmpty()) {
                val resumeKey = java.util.UUID.randomUUID().toString()
                showSpecialPermissionDialog(specialPerms, resumeKey) {
                    if (normalPerms.isNotEmpty()) {
                        requestNormalPermissions(normalPerms, callbackId, specialPerms)
                    } else {
                        val results = specialPerms.associateWith(::checkPermission)
                        val allGranted = results.values.all { it }
                        sendCallback(callbackId, JSONObject().apply {
                            put("success", allGranted)
                            put("allGranted", allGranted)
                            put("results", JSONObject(results))
                        }.toString())
                    }
                }
                return
            }
            if (normalPerms.isNotEmpty()) {
                requestNormalPermissions(normalPerms, callbackId)
            }
        } catch (e: Exception) {
            sendCallback(callbackId, errJson(e.message))
        }
    }

    private fun requestNormalPermissions(
        permissions: List<String>,
        callbackId: String,
        specialPermissions: List<String> = emptyList()
    ) {
        val activity = getActivity() ?: run {
            sendCallback(callbackId, errJson(Str.get(R.string.success_false_error_could_not_get)))
            return
        }
        launchPermissionRequest(
            activity,
            permissions,
            callbackId,
            bulk = true,
            specialPermissions = specialPermissions
        )
        Logger.i(TAG, Str.get(R.string.requesting_permissions_in_batch_perm, permissions.joinToString()))
    }

    private fun registerPermissionRequest(
        callbackId: String,
        bulk: Boolean,
        specialPermissions: List<String> = emptyList()
    ): Int =
        synchronized(pendingPermissionCallbacks) {
            repeat(63901) {
                val code = nextPermissionRequestCode
                nextPermissionRequestCode = if (code >= 65000) 1100 else code + 1
                if (!pendingPermissionCallbacks.containsKey(code)) {
                    pendingPermissionCallbacks[code] = PendingPermission(callbackId, bulk, specialPermissions)
                    return@synchronized code
                }
            }
            throw IllegalStateException("too many pending permission requests")
        }

    private fun launchPermissionRequest(
        activity: Activity,
        permissions: List<String>,
        callbackId: String,
        bulk: Boolean,
        specialPermissions: List<String> = emptyList()
    ) {
        // JavascriptInterface 在 WebView 的桥线程执行，系统权限弹窗交给主线程。
        activity.runOnUiThread {
            var requestCode: Int? = null
            try {
                if (activity.isFinishing || activity.isDestroyed) {
                    throw IllegalStateException("host_unavailable")
                }
                val code = registerPermissionRequest(callbackId, bulk, specialPermissions)
                requestCode = code
                activity.requestPermissions(permissions.distinct().toTypedArray(), code)
            } catch (e: Exception) {
                synchronized(pendingPermissionCallbacks) {
                    requestCode?.let { pendingPermissionCallbacks.remove(it) }
                }
                sendCallback(callbackId, errJson(e.message))
            }
        }
    }

    private fun showSpecialPermissionDialog(
        permissions: List<String>,
        resumeKey: String? = null,
        onComplete: () -> Unit
    ) {
        val host = hostActivity() ?: run {
            onComplete()
            return
        }
        val message = buildString {
            append(Str.get(R.string.the_following_permissions_must_be))
            permissions.forEach { perm ->
                append("• ${PermissionUtils.getPermissionDisplayName(perm)}\n")
            }
            append(Str.get(R.string.ntap_go_to_settings_to_open_the_app_))
        }
        var settingsOpened = false
        host.showPluginConfirmDialog(
            title = Str.get(R.string.special_permission_required),
            message = message,
            confirmText = Str.get(R.string.go_to_settings),
            onConfirm = {
                try {
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                    intent.data = Uri.parse("package:${host.packageName}")
                    host.startActivity(intent)
                    settingsOpened = true
                    if (resumeKey != null) pendingSpecialPermissionChecks[resumeKey] = onComplete
                } catch (e: Exception) {
                    onComplete()
                }
            },
            onDismiss = { if (!settingsOpened) onComplete() }
        )
    }

    fun onHostResumed() {
        pendingSpecialPermissionChecks.entries.toList().forEach { (key, callback) ->
            if (pendingSpecialPermissionChecks.remove(key, callback)) {
                try {
                    callback()
                } catch (e: Exception) {
                    Logger.e(TAG, "special permission completion failed", e)
                }
            }
        }
    }

    fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<String>,
        grantResults: IntArray
    ) {
        Logger.d(TAG, "onRequestPermissionsResult: requestCode=$requestCode")
        val pending = synchronized(pendingPermissionCallbacks) {
            pendingPermissionCallbacks.remove(requestCode)
        } ?: return
        if (!pending.bulk) {
            val granted = grantResults.isNotEmpty() &&
                grantResults.all { it == PackageManager.PERMISSION_GRANTED }
            sendCallback(
                pending.callbackId,
                JSONObject().apply {
                    put("success", granted)
                    put(
                        "message",
                        if (granted) Str.get(R.string.permission_granted)
                        else Str.get(R.string.permission_denied)
                    )
                }.toString()
            )
        } else {
            val resultMap = permissions.mapIndexed { index, permission ->
                permission to (grantResults.getOrNull(index) == PackageManager.PERMISSION_GRANTED)
            }.toMap() + pending.specialPermissions.associateWith(::checkPermission)
            val allGranted = resultMap.isNotEmpty() && resultMap.values.all { it }
            sendCallback(
                pending.callbackId,
                JSONObject().apply {
                    put("success", allGranted)
                    put("allGranted", allGranted)
                    put("results", JSONObject(resultMap))
                }.toString()
            )
        }
    }

    // ==================== 20. UI ====================

    @JavascriptInterface
    fun showLoading(message: String) {
        val text = message.ifEmpty { Str.get(R.string.loading) }
        // 批次45（审计 F1）：原先 Activity 在时走裸 Toast —— 系统 Toast 会**排队**，
        // 插件连点/循环调用就堆积延迟。统一走 AppToast（先撤当前、最新一条立即顶上）。
        com.UIN.Tool.utils.AppToast.show(context, text)
    }

    @JavascriptInterface
    fun hideLoading() {
        // Toast 会自动消失
    }

    @JavascriptInterface
    fun showConfirmDialog(title: String, message: String, callbackId: String) {
        Logger.d(TAG, Str.get(R.string.js_call_showconfirmdialog_title_call, title, callbackId))
        val host = hostActivity()
        if (host == null) {
            sendCallback(callbackId, errJson(Str.get(R.string.could_not_get_host_activity)))
            return
        }
        host.showPluginChoiceDialog(
            title = title,
            message = message,
            onConfirm = {
                sendCallback(callbackId, "{\"success\":true,\"confirmed\":true}")
            },
            onDismiss = {
                sendCallback(callbackId, "{\"success\":false,\"confirmed\":false}")
            },
            onNeutral = {
                sendCallback(callbackId, "{\"success\":false,\"confirmed\":false,\"ignored\":true}")
            }
        )
    }

    @JavascriptInterface
    fun showPromptDialog(title: String, hint: String, callbackId: String) {
        val host = hostActivity()
        if (host == null) {
            sendCallback(callbackId, errJson(Str.get(R.string.could_not_get_host_activity)))
            return
        }
        host.showPluginPromptDialog(
            title = title,
            hint = hint,
            onConfirm = { value ->
                sendCallback(callbackId, JSONObject().apply {
                    put("success", true)
                    put("confirmed", true)
                    put("value", value)
                }.toString())
            },
            onDismiss = {
                sendCallback(callbackId, "{\"success\":false,\"confirmed\":false,\"value\":\"\"}")
            }
        )
    }

    // ==================== 21. 剪贴板 ====================

    @JavascriptInterface
    fun copyToClipboard(text: String) {
        if (text.isEmpty()) {
            showToast(Str.get(R.string.content_is_empty))
            return
        }
        try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("plugin_text", text))
            showToast(Str.get(R.string.copied_to_clipboard))
            Logger.i(TAG, "copied to clipboard (${text.length} chars)")
        } catch (e: Exception) {
            Logger.e(TAG, Str.get(R.string.copy_failed), e)
            showToast(Str.get(R.string.copy_failed_e_message, e.message))
        }
    }

    @JavascriptInterface
    fun setClipboard(text: String): Boolean {
        return try {
            copyToClipboard(text)
            true
        } catch (e: Exception) {
            false
        }
    }

    @JavascriptInterface
    fun getClipboard(): String {
        return try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = clipboard.primaryClip
            if (clip != null && clip.itemCount > 0) {
                clip.getItemAt(0).text?.toString() ?: ""
            } else {
                ""
            }
        } catch (e: Exception) {
            ""
        }
    }

    @JavascriptInterface
    fun paste(): String = getClipboard()

    @JavascriptInterface
    fun clearClipboard() {
        try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("", ""))
        } catch (e: Exception) {
            // 忽略
        }
    }

    // ==================== 22. Toast ====================

    private fun showToast(message: String) {
        // 批次45（审计 F1）：同 showLoading —— 裸 Toast 改 AppToast，避免连发排队。
        com.UIN.Tool.utils.AppToast.show(context, message)
    }

    @JavascriptInterface
    fun showToastLong(message: String) {
        com.UIN.Tool.utils.AppToast.showLong(context, message)
    }

    // ==================== 23. 振动 ====================

    @JavascriptInterface
    fun vibrate(durationMs: String) {
        if (!hasPermission(Manifest.permission.VIBRATE)) return
        try {
            val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            val duration = durationMs.toLongOrNull() ?: 200
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(duration, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                vibrator.vibrate(duration)
            }
            Logger.i(TAG, Str.get(R.string.vibration_duration_ms, duration))
        } catch (e: Exception) {
            Logger.e(TAG, Str.get(R.string.vibration_failed_e_message, e.message))
        }
    }

    @JavascriptInterface
    fun cancelVibration() {
        try {
            val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            vibrator.cancel()
        } catch (e: Exception) {
            // L-4：取消振动失败通常只是设备没有振动器，留一行便于排查。
            Logger.w(TAG, "cancelVibration failed: ${e.message}")
        }
    }

    // ==================== 24. 通知 ====================

    @JavascriptInterface
    fun sendNotification(title: String, message: String) {
        // Android 13+ 未授予 POST_NOTIFICATIONS 时系统会静默丢弃通知；
        // 这里不再做声明式拦截，仅记录一次，方便插件作者排查。
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !hasPermission(Manifest.permission.POST_NOTIFICATIONS)
        ) {
            Logger.w(TAG, "sendNotification: POST_NOTIFICATIONS not granted, notification may be dropped")
        }
        try {
            val pendingIntent = PendingIntent.getActivity(
                context,
                0,
                Intent(context, PluginHostActivity::class.java).apply {
                    putExtra(PluginHostActivity.EXTRA_PLUGIN_ID, pluginId)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val notification = NotificationCompat.Builder(context, NOTIFICATION_CHANNEL_ID)
                .setContentTitle(title)
                .setContentText(message)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build()
            // 批次45（审计 F3）：通知 ID 原为 currentTimeMillis —— 每次调用发**新**通知，
            // 插件连发就状态栏堆积。改为按插件固定 ID，重复发送原位替换。
            notificationManager?.notify(("uinn-notify-$pluginId").hashCode(), notification)
            Logger.i(TAG, Str.get(R.string.sending_notification_title, title))
        } catch (e: Exception) {
            Logger.e(TAG, Str.get(R.string.failed_to_send_notification), e)
        }
    }

    @JavascriptInterface
    fun cancelNotification(id: Int) {
        try {
            notificationManager?.cancel(id)
        } catch (e: Exception) {
            Logger.w(TAG, "cancelNotification failed: ${e.message}")
        }
    }

    // ==================== 25. 系统操作 ====================

    @JavascriptInterface
    fun openSettings() {
        val intent = Intent(Settings.ACTION_SETTINGS)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    @JavascriptInterface
    fun openAppSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
        intent.data = Uri.parse("package:${context.packageName}")
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    @JavascriptInterface
    fun openWifiSettings() {
        val intent = Intent(Settings.ACTION_WIFI_SETTINGS)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    @JavascriptInterface
    fun openBluetoothSettings() {
        val intent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    @JavascriptInterface
    fun openLocationSettings() {
        val intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    @JavascriptInterface
    fun openUrl(url: String) {
        if (url.isEmpty()) {
            showToast(Str.get(R.string.url_must_not_be_empty))
            return
        }
        // C-15：scheme 白名单。原先任意 scheme 都交给 ACTION_VIEW，
        // `intent://` 可构造任意显式组件 + extras（绕过所有能力校验），
        // `file://` / `market://` / `javascript:` 同样应拦截。
        val scheme = url.substringBefore(':', missingDelimiterValue = "").lowercase()
        if (scheme !in ALLOWED_URL_SCHEMES) {
            Logger.w(TAG, "openUrl: blocked scheme='$scheme'")
            showToast(Str.get(R.string.unable_to_open_link))
            return
        }
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            Logger.i(TAG, Str.get(R.string.opening_link_url, url))
        } catch (e: Exception) {
            showToast(Str.get(R.string.unable_to_open_link))
            Logger.e(TAG, Str.get(R.string.failed_to_open_link_e_message, e.message))
        }
    }

    @JavascriptInterface
    fun share(text: String) {
        if (text.isEmpty()) {
            showToast(Str.get(R.string.content_is_empty))
            return
        }
        try {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, Str.get(R.string.share)))
            Logger.i(TAG, "sharing text (${text.length} chars)")
        } catch (e: Exception) {
            Logger.e(TAG, Str.get(R.string.share_failed), e)
            showToast(Str.get(R.string.share_failed_e_message, e.message))
        }
    }

    @JavascriptInterface
    fun setTitle(title: String) {
        getActivity()?.runOnUiThread {
            getActivity()?.title = title
            if (context is PluginHostActivity) {
                context.setPluginTitle(title)
            }
        }
    }

    @JavascriptInterface
    fun setFullscreen(fullscreen: Boolean) {
        getActivity()?.runOnUiThread {
            if (fullscreen) {
                getActivity()?.window?.decorView?.systemUiVisibility = (
                        View.SYSTEM_UI_FLAG_FULLSCREEN or
                                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        )
            } else {
                getActivity()?.window?.decorView?.systemUiVisibility = View.SYSTEM_UI_FLAG_VISIBLE
            }
        }
    }

    @JavascriptInterface
    fun setKeepScreenOn(keepOn: Boolean) {
        getActivity()?.runOnUiThread {
            if (keepOn) {
                getActivity()?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                getActivity()?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }

    @JavascriptInterface
    fun takeScreenshot() {
        val activity = getActivity()
        if (activity == null) {
            showToast(Str.get(R.string.screenshot_failed_could_not_get_activity))
            return
        }
        if (!hasPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)) {
            showToast(Str.get(R.string.storage_permission_is_required_to_take_a))
            return
        }
        activity.runOnUiThread {
            try {
                val decorView = activity.window.decorView
                var width = decorView.width
                var height = decorView.height
                if (width <= 0 || height <= 0) {
                    val dm = activity.resources.displayMetrics
                    width = dm.widthPixels
                    height = dm.heightPixels
                }
                val bitmap = android.graphics.Bitmap.createBitmap(
                    width.coerceAtLeast(1),
                    height.coerceAtLeast(1),
                    android.graphics.Bitmap.Config.ARGB_8888
                )
                val canvas = android.graphics.Canvas(bitmap)
                decorView.draw(canvas)
                saveScreenshot(bitmap)
            } catch (e: Exception) {
                Logger.e(TAG, Str.get(R.string.screenshot_failed), e)
                showToast(Str.get(R.string.screenshot_failed_e_message, e.message))
            }
        }
    }

    private fun saveScreenshot(bitmap: android.graphics.Bitmap) {
        var staging: File? = null
        try {
            val dir = File(Constants.DOWNLOAD_DIR, "screenshots")
            if (!dir.isDirectory && !dir.mkdirs()) throw java.io.IOException("cannot create screenshot directory")
            val file = File(dir, "screenshot_${System.currentTimeMillis()}_${java.util.UUID.randomUUID()}.png")
            val temp = File(dir, ".${file.name}.part")
            staging = temp
            FileOutputStream(temp).use { fos ->
                if (!bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, fos)) {
                    throw java.io.IOException("PNG encoder failed")
                }
                fos.fd.sync()
            }
            if (!temp.renameTo(file)) throw java.io.IOException("cannot publish screenshot")
            showToast(Str.get(R.string.screenshot_saved_file_absolutepath, file.absolutePath))
            Logger.i(TAG, Str.get(R.string.screenshot_saved_successfully_file_a, file.absolutePath))
        } catch (e: Exception) {
            Logger.e(TAG, Str.get(R.string.failed_to_save_screenshot), e)
            showToast(Str.get(R.string.failed_to_save_screenshot_e_message, e.message))
        } finally {
            staging?.let { if (it.exists()) it.delete() }
        }
    }

    @JavascriptInterface
    fun getPluginDir(): String {
        val pluginDir = File(Constants.PLUGIN_DIR, pluginId)
        if (!pluginDir.exists()) pluginDir.mkdirs()
        return pluginDir.absolutePath
    }

    /**
     * 6.2.0 批次53：插件**数据目录**的绝对路径 —— writeFile/readFile/deleteFile 的沙箱根
     * 是插件目录下的 data/ 子目录，不是 [getPluginDir] 的顶层。要把「写过的文件」交给宿主
     * （如 callHost("openEditor")）时，用本方法拼出**真实落盘路径**，否则宿主会按顶层路径
     * 找不到文件（表现为编辑器「未打开文件」空态）。
     */
    @JavascriptInterface
    fun getPluginDataDir(): String {
        ensureMigration()
        val dir = getPluginContext()?.getPluginDataDir()
            ?: File(File(Constants.PLUGIN_DIR, pluginId), "data")
        return dir.absolutePath
    }

    @JavascriptInterface
    fun getBackendStatus(): String {
        val activity = context as? PluginHostActivity
        if (activity != null) {
            val port = activity.getBackendPort()
            return if (port > 0) "running:$port" else "starting"
        }
        return "unknown"
    }

    @JavascriptInterface
    fun isDarkMode(): Boolean {
        return try {
            val nightModeFlags = context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK
            nightModeFlags == android.content.res.Configuration.UI_MODE_NIGHT_YES
        } catch (e: Exception) {
            false
        }
    }

    // ==================== 26. 事件 ====================

    @JavascriptInterface
    fun sendEvent(eventName: String, data: String?) {
        Logger.d(TAG, Str.get(R.string.sending_event_eventname_data, eventName, data))
        val activity = context as? PluginHostActivity
        if (activity != null) {
            // C-17：原先把 $eventName 直接塞进单引号、$data 当 JS 表达式拼接，
            // 名字/内容含引号即脚本破损、非合法 JSON 直接 SyntaxError → 事件静默丢失
            val js = """
                if (window.dispatchEvent) {
                    window.dispatchEvent(new CustomEvent(${jsString(eventName)}, { detail: ${toDetailJs(data)} }));
                }
            """.trimIndent()
            activity.evaluateJavascript(js)
        }
    }

    /** C-17：把 data 转成安全的 JS 表达式（对象/数组原样，其余按字符串字面量转义） */
    private fun toDetailJs(data: String?): String {
        if (data.isNullOrBlank()) return "null"
        val trimmed = data.trim()
        val looksLikeJson = (trimmed.startsWith("{") && trimmed.endsWith("}")) ||
            (trimmed.startsWith("[") && trimmed.endsWith("]"))
        if (looksLikeJson) {
            val parsed = try {
                org.json.JSONTokener(trimmed).nextValue()
                true
            } catch (e: Exception) {
                false
            }
            if (parsed) return trimmed
        }
        if (trimmed.length > 1 && trimmed.startsWith("\"") && trimmed.endsWith("\"")) {
            return trimmed
        }
        return JSONObject.quote(data)
    }

    @JavascriptInterface
    fun addEventListener(eventName: String, callbackId: String) {
        // C-44：原先只打一行日志就"成功返回"，插件以为注册好了、实际宿主从不回调。
        // 事件真实通道是 sendEvent → window.dispatchEvent(CustomEvent)，
        // 这里如实告知不支持，让调用方改用 window.addEventListener。
        Logger.w(TAG, "addEventListener($eventName) unsupported, use window.addEventListener instead")
        sendCallback(callbackId, "{\"success\":false,\"error\":\"unsupported_use_window_addEventListener\"}")
    }
    
    @JavascriptInterface
    fun ping(host: String, callbackId: String) {
        if (host.isEmpty()) {
            sendCallback(callbackId, errJson(Str.get(R.string.host_must_not_be_empty)))
            return
        }

        Thread {
            try {
                val startTime = System.currentTimeMillis()
                val ip = try {
                    InetAddress.getByName(host).hostAddress ?: host
                } catch (e: Exception) {
                    host
                }

                var success: Boolean
                var timeMs = -1L
                try {
                    val process = Runtime.getRuntime().exec(arrayOf("ping", "-c", "1", "-W", "5", host))
                    val output = process.inputStream.bufferedReader().use { it.readText() }
                    success = process.waitFor() == 0
                    Regex("time[=<]\\s*([0-9.]+)").find(output)?.let {
                        timeMs = it.groupValues[1].toFloat().roundToInt().toLong()
                    }
                } catch (e: Exception) {
                    // ping 二进制不可用时回退到 isReachable
                    success = try {
                        InetAddress.getByName(host).isReachable(3000)
                    } catch (e2: Exception) {
                        false
                    }
                }

                sendCallback(callbackId, JSONObject().apply {
                    put("success", success)
                    put("reachable", success)
                    put("host", host)
                    put("ip", ip)
                    put("time", if (success && timeMs >= 0) timeMs else System.currentTimeMillis() - startTime)
                }.toString())
            } catch (e: Exception) {
                sendCallback(callbackId, errJson(e.message ?: Str.get(R.string.ping_failed)))
            }
        }.start()
    }

    @JavascriptInterface
    fun resolveDns(host: String, callbackId: String) {
        if (host.isEmpty()) {
            sendCallback(callbackId, errJson(Str.get(R.string.host_must_not_be_empty)))
            return
        }
        Thread {
            try {
                val all = InetAddress.getAllByName(host)
                val ips = JSONArray()
                all.forEach { ips.put(it.hostAddress ?: "") }
                sendCallback(callbackId, JSONObject().apply {
                    put("success", true)
                    put("host", host)
                    put("ips", ips)
                }.toString())
            } catch (e: Exception) {
                sendCallback(callbackId, errJson(e.message ?: Str.get(R.string.dns_resolution_failed)))
            }
        }.start()
    }

    @JavascriptInterface
    fun dns(host: String, callbackId: String) = resolveDns(host, callbackId)

    @JavascriptInterface
    fun dnsLookup(host: String): String {
        if (host.isEmpty()) return errJson(Str.get(R.string.host_must_not_be_empty))
        return try {
            val all = InetAddress.getAllByName(host)
            val ips = JSONArray()
            all.forEach { ips.put(it.hostAddress ?: "") }
            JSONObject().apply {
                put("success", true)
                put("host", host)
                put("ips", ips)
            }.toString()
        } catch (e: Exception) {
            errJson(e.message ?: Str.get(R.string.dns_resolution_failed))
        }
    }

    // ==================== 27. 私有方法 ====================

    private fun sendCallback(callbackId: String, data: String) {
        if (callbackId.isEmpty() || bridgeDestroyed) return
        val activity = context as? PluginHostActivity ?: return
        activity.runOnUiThread {
            if (bridgeDestroyed || activity.isFinishing || activity.isDestroyed) return@runOnUiThread
            try {
                // 回调约定：response 以 JSON 字符串形式传给 JS（JS 端通过 JSON.parse 解析）
                // 因此这里必须把 callbackId 和 data 都转成合法的 JS 字符串字面量，
                // 既保证 callbackId 安全，也保证 data 中的引号/特殊字符不会破坏 JS。
                val jsId = jsString(callbackId)
                val jsData = jsString(data)
                val script = "if(window.UINPluginCallbacks && window.UINPluginCallbacks[$jsId]){window.UINPluginCallbacks[$jsId]($jsData);}"
                activity.evaluateJavascript(script)
            } catch (e: Exception) {
                Logger.e(TAG, Str.get(R.string.callback_execution_failed_callbackid, callbackId), e)
            }
        }
    }

    /** 文件选择器结果回调给 JS：{ok: true, uri: "content://..."} 或 {ok: false, error: "..."} */
    fun sendFilePickerResult(callbackId: String?, uri: String?) {
        if (callbackId == null || callbackId.isEmpty()) return
        val data = JSONObject().apply {
            put("ok", uri != null)
            put("uri", uri ?: "")
            if (uri == null) put("error", "user_cancelled")
        }.toString()
        sendCallback(callbackId, data)
    }

    /** 多选结果以 JSON 数组返回，避免把编码后的数组塞进单个 URI 字符串字段。 */
    fun sendFilePickerResults(callbackId: String?, uris: List<String>?) {
        if (callbackId == null || callbackId.isEmpty()) return
        val values = uris.orEmpty()
        val data = JSONObject().apply {
            put("ok", uris != null)
            put("uris", JSONArray(values))
            if (uris == null) put("error", "user_cancelled")
        }.toString()
        sendCallback(callbackId, data)
    }

    /** C-37：流式读取并封顶；保留真实 I/O 错误，便于插件区分连接失败与超限。 */
    private fun readBodyCapped(response: Response): String {
        val body = response.body ?: return ""
        if (body.contentLength() > MAX_HTTP_RESPONSE_BYTES) {
            throw java.io.IOException("response too large (>$MAX_HTTP_RESPONSE_BYTES bytes)")
        }
        return body.byteStream().use { input ->
            val out = java.io.ByteArrayOutputStream()
            val buf = ByteArray(8192)
            var total = 0L
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                total += n
                if (total > MAX_HTTP_RESPONSE_BYTES) {
                    throw java.io.IOException("response too large (>$MAX_HTTP_RESPONSE_BYTES bytes)")
                }
                out.write(buf, 0, n)
            }
            out.toString("UTF-8")
        }
    }

    private fun jsString(value: String): String {
        val sb = StringBuilder(value.length + 8)
        sb.append('"')
        value.forEach { c ->
            when (c) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                // C-27：U+2028/U+2029 在 JS 字符串字面量里是行终止符，不转义会让
                // evaluateJavascript 整段 SyntaxError、回调永久丢失
                '\u2028' -> sb.append("\\u2028")
                '\u2029' -> sb.append("\\u2029")
                else -> if (c < ' ') sb.append("\\u%04x".format(c.code)) else sb.append(c)
            }
        }
        sb.append('"')
        return sb.toString()
    }

    private fun errJson(message: String?, code: String? = null): String {
        return JSONObject().apply {
            put("success", false)
            if (code != null) put("code", code)
            put("error", message ?: Str.get(R.string.unknown_error))
        }.toString()
    }

    private fun closePlugin() {
        val activity = context as? Activity ?: return
        // WebView 的 @JavascriptInterface 回调不在主线程；finish 会走
        // setResult / 回执总线 / 窗口生命周期，统一切回主线程再执行。
        if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
            activity.finish()
        } else {
            android.os.Handler(android.os.Looper.getMainLooper()).post { activity.finish() }
        }
    }

    private fun showAlert(message: String) {
        hostActivity()?.showPluginInfoDialog(title = Str.get(R.string.notice), message = message)
    }

    private fun showConfirm(message: String) {
        hostActivity()?.showPluginConfirmDialog(
            title = Str.get(R.string.confirm_2),
            message = message,
            onConfirm = {},
            onDismiss = {}
        )
    }

    private fun formatFileSize(size: Long): String {
        return when {
            size < 0 -> "0 B"
            size < 1024 -> "${size}B"
            size < 1024 * 1024 -> String.format("%.2fKB", size / 1024.0)
            size < 1024 * 1024 * 1024 -> String.format("%.2fMB", size / (1024.0 * 1024.0))
            else -> String.format("%.2fGB", size / (1024.0 * 1024.0 * 1024.0))
        }
    }
    

    private fun hasPermission(permission: String): Boolean {
        return PermissionUtils.hasPermission(context, permission) ||
                PermissionUtils.hasSpecialPermission(context, permission)
    }

}
