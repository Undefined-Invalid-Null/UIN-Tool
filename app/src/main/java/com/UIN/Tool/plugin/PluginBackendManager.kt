package com.UIN.Tool.plugin

import com.UIN.Tool.R
import com.UIN.Tool.utils.Str
import android.content.Context
import com.UIN.Tool.core.plugin.PluginEventBus
import com.UIN.Tool.core.plugin.PluginMessage
import com.UIN.Tool.domain.model.PluginInfo
import com.UIN.Tool.log.Logger
import com.UIN.Tool.constants.AppConstants as Constants
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.MediaType.Companion.toMediaType
import java.io.File
import java.io.FileWriter
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.Socket
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.TimeUnit

/**
 * 插件后端管理器 - 增强版
 * 同时作为后台消息监听和转发服务
 */
object PluginBackendManager {

    private const val TAG = "PluginBackendManager"
    private const val MAX_MESSAGE_AGE_MS = 60000L
    private const val CLEANUP_INTERVAL_MS = 30000L

    /** backendEnv 变量名白名单：字母或下划线开头，后续只允许字母数字下划线。 */
    private val ENV_NAME_PATTERN = Regex("[A-Za-z_][A-Za-z0-9_]*")

    /** 写性能日志到 logs/perf_<date>.log */
    private const val PERF_LOG_MAX_BYTES = 1L * 1024 * 1024
    private const val PERF_LOG_RETENTION_DAYS = 7L

    private fun perfLog(msg: String) {
        try {
            val dir = File(Constants.LOG_DIR)
            if (!dir.exists()) dir.mkdirs()
            val date = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
            val file = File(dir, "perf_$date.log")
            val ts = SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault()).format(Date())
            FileWriter(file, true).use { it.appendLine("[$ts] [Host] $msg") }
            // C-31：perf_*.log 原先既无大小上限也无清理，按天堆积到把存储吃满；
            // 超 1MB 截尾保留 512KB，超期文件顺手删除
            if (file.length() > PERF_LOG_MAX_BYTES) {
                val bytes = file.readBytes()
                file.writeBytes(bytes.copyOfRange(bytes.size / 2, bytes.size))
            }
            val cutoff = System.currentTimeMillis() - PERF_LOG_RETENTION_DAYS * 24 * 60 * 60 * 1000L
            dir.listFiles()?.forEach { f ->
                val n = f.name
                if (n.startsWith("perf_") && n.endsWith(".log") && f.lastModified() < cutoff) {
                    f.delete()
                }
            }
        } catch (_: Exception) {
        }
    }
    // ==================== 后端进程管理 ====================
    
    /** 进程管理容器全部使用并发集合，支持多线程并发启动/停止（WebView 多实例、空闲回收线程）。 */
    private val runningProcesses = ConcurrentHashMap<String, Process>()
    private val runningPorts = ConcurrentHashMap<String, Int>()
    private val processLocks = ConcurrentHashMap<String, Any>()
    private val startTimes = ConcurrentHashMap<String, Long>()
    private val processPids = ConcurrentHashMap<String, Int>()
    /** 每个插件最后一次被请求的时间（毫秒），用于空闲自动回收 */
    private val lastRequestTimes = ConcurrentHashMap<String, Long>()
    /** 共享端口模式下，同一插件被多少个实例持有的引用计数（>0 表示仍在被使用） */
    private val holdCounts = ConcurrentHashMap<String, Int>()
    /** C-33：每个后端的停止令牌（随启动命令注入 UIN_TOKEN，/stop 与健康检查带上） */
    private val backendTokens = ConcurrentHashMap<String, String>()

    /**
     * 实体 Termux 后端最近一次启动失败的原因（含 supervisor 日志尾部）。
     * 跨应用启动时宿主拿不到进程退出详情，只能靠 supervisor 回传的日志，
     * 失败引导弹窗直接读这里，避免只有一句「启动超时」。
     */
    private val realTermuxFailures = ConcurrentHashMap<String, String>()

    fun lastRealTermuxFailure(pluginId: String): String? = realTermuxFailures[pluginId]

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .writeTimeout(5, TimeUnit.SECONDS)
        .proxy(Proxy.NO_PROXY)
        .build()

    // ==================== 消息存储 (内存) ====================
    
    private val messageQueues = ConcurrentHashMap<String, ConcurrentLinkedQueue<StoredMessage>>()
    /** 实例键 → 插件 ID 反查表（独立端口多开后，插件级停止/状态按此归组）。 */
    private val keyToPluginIds = ConcurrentHashMap<String, String>()
    // C-39：外层是 ConcurrentHashMap 但内层 MutableList 的注册/注销/遍历无同步，
    // 消息分发时插件恰好注册/注销会 ConcurrentModificationException → 改写时安全的 CopyOnWriteArrayList
    private val messageListeners = ConcurrentHashMap<String, java.util.concurrent.CopyOnWriteArrayList<(PluginMessage) -> Unit>>()
    
    private var isMessageServiceRunning = false
    private lateinit var context: Context

    // ==================== 消息存储类 ====================
    
    private data class StoredMessage(
        val sender: String,
        val target: String?,
        val action: String,
        val data: Map<String, Any>?,
        val timestamp: Long = System.currentTimeMillis()
    ) {
        fun toMap(): Map<String, Any> {
            return mapOf(
                "sender" to sender,
                "target" to (target ?: ""),
                "action" to action,
                "data" to (data ?: emptyMap<String, Any>()),
                "timestamp" to timestamp
            )
        }
    }

    // ==================== 初始化 ====================
    
    fun init(context: Context) {
        this.context = context.applicationContext
        if (!isMessageServiceRunning) {
            startMessageService()
        }
    }

    // ==================== 消息服务 ====================
    
    private fun startMessageService() {
        if (isMessageServiceRunning) return
        isMessageServiceRunning = true
        
        Logger.i(TAG, Str.get(R.string.backend_message_service_started))
        
        val listener = object : PluginEventBus.PluginMessageListener {
            override fun onMessage(message: PluginMessage) {
                handleIncomingMessage(message)
            }
        }
        PluginEventBus.registerPluginListener("system_backend", listener)
        
        val eventListener = object : PluginEventBus.EventListener {
            override fun onEvent(eventType: String, data: Map<String, Any>?) {
                handleEvent(eventType, data)
            }
        }
        PluginEventBus.register("system_event", eventListener)
        
        startCleanupTask()
        
        Logger.success(TAG, Str.get(R.string.backend_message_service_ready))
    }

    // ==================== 定时清理任务 ====================
    
    // C-24：原先用主 Looper Handler 跑 checkIdleBackends，每个端口最多 500ms socket connect，
    // 30s 一次的周期性主线程阻塞可达 ~1s。移到专用后台 HandlerThread。
    private val cleanupWorker: android.os.HandlerThread by lazy {
        android.os.HandlerThread("uin-backend-cleanup").apply { start() }
    }
    private val cleanupHandler: android.os.Handler by lazy { android.os.Handler(cleanupWorker.looper) }

    private fun startCleanupTask() {
        cleanupHandler.postDelayed(object : Runnable {
            override fun run() {
                try {
                    cleanupExpiredMessages()
                    checkIdleBackends()
                } catch (e: Exception) {
                    Logger.e(TAG, "cleanup task failed: ${e.message}")
                }
                cleanupHandler.postDelayed(this, CLEANUP_INTERVAL_MS)
            }
        }, CLEANUP_INTERVAL_MS)
    }

    /**
     * 空闲自动回收：超过全局配置的空闲时长且无请求的后端会被停止。
     * 空闲时长为 0（无限）时不回收任何后端。
     * 先探测端口，端口已关则直接清理状态（进程已死）；否则调用 stopBackend 优雅停止。
     *
     * 实体 Termux：空闲判定与杀进程由共享 supervisor（Termux 自身 UID 下按心跳文件 mtime
     * 判超时并递归杀进程树）负责，宿主这里只做端口探测 + 状态清理，不再宿主轮询杀。
     */
    private fun checkIdleBackends() {
        if (!::context.isInitialized) return
        val idleMinutes = BackendConfig.getIdleTimeoutMinutes(context)
        if (idleMinutes <= BackendConfig.IDLE_TIMEOUT_INFINITE) return
        val isRealTermux = BackendConfig.isRealTermux(context)

        runningPorts.keys.toList().forEach { pluginId ->
            val port = runningPorts[pluginId] ?: return@forEach
            if (port <= 0) return@forEach

            if (!isPortOpen(port)) {
                // 端口已关：后端已死（supervisor 空闲回收 / 进程崩溃），清理宿主侧状态
                synchronized(processLocks.computeIfAbsent(pluginId) { Any() }) {
                    // 启动/停止与这里共用同一把锁；再次确认端口仍是本轮看到的端口。
                    if (runningPorts[pluginId] != port) return@synchronized
                    if (isPortOpen(port)) return@synchronized
                    // 内置模式可能仍在等待健康检查，进程活着不代表端口已经监听。
                    if (runningProcesses[pluginId]?.isAlive == true) return@synchronized
                    runningProcesses.remove(pluginId)
                    runningPorts.remove(pluginId, port)
                    startTimes.remove(pluginId)
                    processPids.remove(pluginId)
                    lastRequestTimes.remove(pluginId)
                    keyToPluginIds.remove(pluginId)
                    if (isRealTermux) SharedSupervisor.clearBackendRecord(pluginId)
                    Logger.w(TAG, Str.get(R.string.backend_dead_idle_recycled_pluginid, pluginId))
                }
            } else if (!isRealTermux) {
                // 内置 Termux：宿主直接杀
                // CUI 终端直接请求后端，宿主看不到这些请求，lastRequestTimes 不会更新。
                // 若按空闲时长回收，终端还开着后端就会被停掉；CUI 后端保留到用户
                // 在管理页手动停止或 App 进程结束。
                val ownerId = keyToPluginIds[pluginId] ?: pluginId
                val manager = PluginManager.getInstance(context)
                val ownerInfo = manager.getPluginInfo(ownerId)
                    ?: manager.getPluginInfo(pluginId)
                if (ownerInfo?.isCui() == true) {
                    return@forEach
                }
                val last = lastRequestTimes[pluginId] ?: return@forEach
                val now = System.currentTimeMillis()
                val idleMs = idleMinutes * 60_000L
                if (now - last >= idleMs) {
                    Logger.i(TAG, Str.get(R.string.backend_idle_recycling_pluginid, pluginId))
                    stopBackend(pluginId)
                }
            }
            // 实体 Termux：端口还开着 → supervisor 空闲回收或进程正常，宿主不管
        }
    }

    private fun cleanupExpiredMessages() {
        val now = System.currentTimeMillis()
        var totalRemoved = 0
        
        messageQueues.forEach { (queueKey, queue) ->
            var removed = 0
            val iterator = queue.iterator()
            while (iterator.hasNext()) {
                val msg = iterator.next()
                if (now - msg.timestamp > MAX_MESSAGE_AGE_MS) {
                    iterator.remove()
                    removed++
                }
            }
            if (removed > 0) {
                Logger.d(TAG, Str.get(R.string.cleaning_queuekey_queue_removed_remo, queueKey, removed))
                totalRemoved += removed
            }
        }
        
        if (totalRemoved > 0) {
            Logger.d(TAG, Str.get(R.string.total_cleaned_totalremoved_expired_m, totalRemoved))
        }
    }

    // ==================== 消息处理 ====================
    
    private fun handleIncomingMessage(message: PluginMessage) {
        Logger.d(TAG, Str.get(R.string.received_message_message_action_from, message.action, message.sender))
        
        when (message.action) {
            "open_plugin" -> {
                handleOpenPluginCommand(message)
                return
            }
            "call_plugin" -> {
                handleCallPluginCommand(message)
                return
            }
            "get_messages" -> {
                handleGetMessagesCommand(message)
                return
            }
        }
        
        val stored = StoredMessage(
            sender = message.sender,
            target = message.target,
            action = message.action,
            data = message.data
        )
        
        if (message.target != null && message.target.isNotEmpty()) {
            messageQueues.computeIfAbsent(message.target) { ConcurrentLinkedQueue() }.add(stored)
        }
        
        messageQueues.computeIfAbsent("_broadcast_") { ConcurrentLinkedQueue() }.add(stored)
        
        trimQueues()
        
        messageListeners.values.forEach { list ->
            list.forEach { listener ->
                try {
                    listener(message)
                } catch (e: Exception) {
                    Logger.e(TAG, Str.get(R.string.listener_execution_error), e)
                }
            }
        }
        
        Logger.d(TAG, Str.get(R.string.message_stored_queue_size_gettotalqu, getTotalQueueSize()))
    }

    private fun handleEvent(eventType: String, data: Map<String, Any>?) {
        Logger.d(TAG, Str.get(R.string.received_event_eventtype, eventType))
        
        when (eventType) {
            "open_plugin" -> {
                val pluginId = data?.get("pluginId") as? String
                if (pluginId != null) {
                    openPlugin(pluginId)
                }
            }
        }
    }

    // ==================== 命令处理 ====================
    
    private fun handleOpenPluginCommand(message: PluginMessage) {
        val pluginId = message.data?.get("pluginId") as? String
        if (pluginId != null) {
            Logger.i(TAG, Str.get(R.string.backend_command_open_plugin_pluginid, pluginId))
            openPlugin(pluginId)
            
            PluginEventBus.sendToPlugin(
                message.sender,
                "open_plugin_response",
                mapOf(
                    "success" to true,
                    "pluginId" to pluginId,
                    "message" to Str.get(R.string.opened_plugin_pluginid, pluginId)
                )
            )
        } else {
            PluginEventBus.sendToPlugin(
                message.sender,
                "open_plugin_response",
                mapOf(
                    "success" to false,
                    "error" to Str.get(R.string.missing_pluginid)
                )
            )
        }
    }

    private fun handleCallPluginCommand(message: PluginMessage) {
        val targetPluginId = message.data?.get("targetPlugin") as? String
        val method = message.data?.get("method") as? String
        val params = message.data?.get("params") as? Map<String, Any>
        
        if (targetPluginId != null && method != null) {
            Logger.i(TAG, Str.get(R.string.backend_command_call_targetpluginid_, targetPluginId, method))
            
            val result = callPluginMethod(targetPluginId, method, params)
            
            PluginEventBus.sendToPlugin(
                message.sender,
                "call_plugin_response",
                mapOf(
                    "success" to true,
                    "targetPlugin" to targetPluginId,
                    "method" to method,
                    "result" to (result ?: "null")
                )
            )
        } else {
            PluginEventBus.sendToPlugin(
                message.sender,
                "call_plugin_response",
                mapOf(
                    "success" to false,
                    "error" to Str.get(R.string.missing_targetplugin_or_method)
                )
            )
        }
    }

    private fun handleGetMessagesCommand(message: PluginMessage) {
        val target = message.data?.get("target") as? String
        val limit = (message.data?.get("limit") as? Number)?.toInt() ?: 10
        
        val messages = getMessages(target, limit)
        
        PluginEventBus.sendToPlugin(
            message.sender,
            "get_messages_response",
            mapOf(
                "success" to true,
                "target" to (target ?: "_broadcast_"),
                "messages" to messages,
                "count" to messages.size
            )
        )
    }

    // ==================== 公开 API ====================

    fun openPlugin(pluginId: String) {
        try {
            val pluginManager = PluginManager.getInstance(context)
            pluginManager.openPlugin(pluginId, context)
            Logger.success(TAG, Str.get(R.string.opened_plugin_pluginid_2, pluginId))
        } catch (e: Exception) {
            Logger.e(TAG, Str.get(R.string.failed_to_open_plugin_pluginid, pluginId), e)
        }
    }

    fun callPluginMethod(pluginId: String, method: String, params: Map<String, Any>?): Any? {
        return try {
            val pluginManager = PluginManager.getInstance(context)
            val instance = pluginManager.getPluginInstance(pluginId)
            if (instance == null) {
                Logger.w(TAG, Str.get(R.string.plugin_instance_not_found_pluginid, pluginId))
                return null
            }
            
            val bundle = android.os.Bundle().apply {
                params?.forEach { (key, value) ->
                    when (value) {
                        is String -> putString(key, value)
                        is Int -> putInt(key, value)
                        is Long -> putLong(key, value)
                        is Boolean -> putBoolean(key, value)
                        is Double -> putDouble(key, value)
                        is Float -> putFloat(key, value)
                        else -> putString(key, value.toString())
                    }
                }
            }
            
            instance.onHostEvent("plugin_call_$method", bundle)
            Logger.d(TAG, Str.get(R.string.call_pluginid_method_sent, pluginId, method))
            "success"
            
        } catch (e: Exception) {
            Logger.e(TAG, Str.get(R.string.failed_to_call_plugin_method_plugini, pluginId, method), e)
            null
        }
    }

    fun getMessages(pluginId: String?, limit: Int): List<Map<String, Any>> {
        val target = pluginId ?: "_broadcast_"
        val queue = messageQueues[target] ?: return emptyList()
        
        val result = mutableListOf<Map<String, Any>>()
        var count = 0
        for (msg in queue) {
            if (count >= limit) break
            result.add(msg.toMap())
            count++
        }
        return result
    }

    fun clearMessages(pluginId: String) {
        messageQueues[pluginId]?.clear()
        Logger.d(TAG, Str.get(R.string.messages_cleared_pluginid, pluginId))
    }

    fun getTotalQueueSize(): Int {
        var total = 0
        messageQueues.values.forEach { total += it.size }
        return total
    }

    fun registerMessageListener(pluginId: String, listener: (PluginMessage) -> Unit) {
        messageListeners.computeIfAbsent(pluginId) {
            java.util.concurrent.CopyOnWriteArrayList()
        }.add(listener)
        Logger.d(TAG, Str.get(R.string.registering_listener_pluginid, pluginId))
    }

    fun unregisterMessageListener(pluginId: String, listener: (PluginMessage) -> Unit) {
        messageListeners[pluginId]?.remove(listener)
    }

    fun sendToPlugin(targetPlugin: String, action: String, data: Map<String, Any>? = null) {
        val message = PluginMessage(
            type = "direct",
            action = action,
            sender = "system_backend",
            target = targetPlugin,
            data = data
        )
        PluginEventBus.postMessage(message)
        Logger.d(TAG, Str.get(R.string.sending_message_to_targetplugin_acti, targetPlugin, action))
    }

    fun broadcastToAll(action: String, data: Map<String, Any>? = null) {
        val message = PluginMessage(
            type = "broadcast",
            action = action,
            sender = "system_backend",
            target = null,
            data = data
        )
        PluginEventBus.postMessage(message)
        Logger.d(TAG, Str.get(R.string.broadcasting_message_action, action))
    }

    // ==================== 清理 ====================

    private fun trimQueues() {
        val maxSize = 100
        messageQueues.values.forEach { queue ->
            while (queue.size > maxSize) {
                queue.poll()
            }
        }
    }

    // ==================== 核心后端管理方法 ====================
    
    fun isRunning(pluginId: String): Boolean {
        val process = runningProcesses[pluginId]
        if (process != null && process.isAlive) return true
        // other 模式无独立进程，通过端口探测判断
        val port = runningPorts[pluginId] ?: return false
        return if (port > 0) isPortOpen(port) else true
    }

    fun getPort(pluginId: String): Int {
        return runningPorts[pluginId] ?: 0
    }

    /** 记录某插件后端最近一次活跃时间（WebView 直连请求时也需调用，防止空闲误回收）。 */
    fun markActivity(pluginId: String) {
        lastRequestTimes[pluginId] = System.currentTimeMillis()
    }

    // ============================================================
    // ✅ startBackend 带详细日志
    // ============================================================

    fun startBackend(context: Context, info: PluginInfo): Boolean {
        return startBackendInternal(context, info, info.pluginId)
    }

    /**
     * 按「实例键」启动后端（独立端口模式多开）：
     * 每个插件实例拥有独立的进程与端口，互不干扰。
     */
    fun startBackendInstance(context: Context, info: PluginInfo, instanceKey: String): Boolean {
        return startBackendInternal(context, info, instanceKey)
    }

    private fun startBackendInternal(context: Context, info: PluginInfo, key: String): Boolean {
        Logger.d(TAG, "========================================")
        Logger.d(TAG, Str.get(R.string.pluginbackendmanager_startbackend_called))
        Logger.d(TAG, "📦 pluginId: ${info.pluginId}")
        Logger.d(TAG, "🔑 instanceKey(backend key): $key")
        Logger.d(TAG, "🐍 backend: ${info.backend}")
        Logger.d(TAG, "📄 backendEntry: ${info.backendEntry}")
        Logger.d(TAG, "🔌 backendPort: ${info.backendPort}")
        Logger.d(TAG, Str.get(R.string.time_system_currenttimemillis, System.currentTimeMillis()))
        // 每轮启动尝试先清空上一次的失败原因，避免把旧错误显示成这次的结果
        SharedSupervisor.lastError = null

        // 确保消息服务已启动
        if (!isMessageServiceRunning) {
            Logger.d(TAG, Str.get(R.string.message_service_not_running_initializing))
            init(context)
        }

        if (!info.hasBackend()) {
            Logger.w(TAG, Str.get(R.string.plugin_info_pluginid_has_no_backend_, info.pluginId))
            return false
        }

        synchronized(processLocks.computeIfAbsent(key) { Any() }) {
            Logger.d(TAG, Str.get(R.string.lock_acquired))

            if (isRunning(key)) {
                Logger.d(TAG, Str.get(R.string.backend_already_running_pluginid, key))
                return true
            }

            val pluginDir = File(Constants.PLUGIN_DIR, info.pluginId)
            Logger.d(TAG, Str.get(R.string.plugin_dir_plugindir_absolutepath, pluginDir.absolutePath))
            Logger.d(TAG, Str.get(R.string.dir_exists_plugindir_exists, pluginDir.exists()))

            if (!pluginDir.exists()) {
                Logger.e(TAG, Str.get(R.string.plugin_dir_not_found_plugindir_absol, pluginDir.absolutePath))
                return false
            }

            val isReal = BackendConfig.isRealTermux(context)

            // 新式后端：统一 other + backendStartCommand。旧式插件已在 PluginInfo.fromJson 迁移为新式，
            // 因此这里只存在一条启动路径。
            val port = findAvailablePort()
            runningPorts[key] = port
            lastRequestTimes[key] = System.currentTimeMillis()
            cleanupLingeringBackend(info, pluginDir, port)
            val success = if (isReal) {
                startScriptInRealTermux(context, info, pluginDir, port, key)
            } else {
                startScriptInBuiltin(context, info, pluginDir, port, key)
            }
            if (success) {
                keyToPluginIds[key] = info.pluginId
                Logger.success(TAG, Str.get(R.string.backend_started_pluginid_port_port, key, port))
            } else {
                runningPorts.remove(key)
            }
            return success
        }
    }

    // ============================================================
    // 新式后端启动（内置 proot 直接调用）
    // ============================================================

    private fun startScriptInBuiltin(context: Context, info: PluginInfo, pluginDir: File, port: Int, key: String): Boolean {
        val startCmd = info.getStartCommandText()
        val command = ProotContainerManager.buildBackendCommand(
            context = context,
            pluginDir = pluginDir.absolutePath,
            pluginId = info.pluginId,
            port = port,
            startCommand = startCmd
        )
        Logger.d(TAG, "Executing proot command: ${command.joinToString(" ")}")
        return launchBuiltinProcess(context, info, pluginDir, port, command, key = key, isProot = true)
    }

    // ============================================================
    // 新式后端启动（实体 Termux：Termux 本机 / proot 容器，RUN_COMMAND）
    // ============================================================

    private fun startScriptInRealTermux(context: Context, info: PluginInfo, pluginDir: File, port: Int, key: String): Boolean {
        val t0 = System.currentTimeMillis()
        // 不再需要 probeRealTermux：ensureSupervisor 的 startRunCommand 已验证 Termux 可用性
        val t1 = System.currentTimeMillis()
        perfLog("probeRealTermux: 0ms (skipped=true)")

        val startCmd = info.getStartCommandText()
        val isProotEnv = BackendConfig.getEnvironment(context) == BackendConfig.ENV_PROOT
        // CUI 终端里的请求直接打到后端，不经过宿主，supervisor 的活跃心跳不会更新。
        // 按全局空闲时长回收会在终端还开着时杀掉后端，因此 CUI 后端固定不自动回收。
        val idleMinutes = if (info.isCui()) BackendConfig.IDLE_TIMEOUT_INFINITE
            else BackendConfig.getIdleTimeoutMinutes(context)
        val infiniteIdle = idleMinutes <= BackendConfig.IDLE_TIMEOUT_INFINITE

        // 共享 supervisor：确保常驻容器（proot）/ Termux 本机会话已就绪
        val t2 = System.currentTimeMillis()
        if (!SharedSupervisor.ensureSupervisor(context)) return false
        val t3 = System.currentTimeMillis()
        perfLog("ensureSupervisor: ${t3 - t2}ms (alive=${SharedSupervisor.isSupervisorAlive()})")

        // 组装后端启动命令体（含环境变量 export 与启动命令），投放给 supervisor 后台执行
        val inner = if (isProotEnv) {
            buildScriptCommand(info, "/plugins/${info.pluginId}", port, startCmd)
        } else {
            buildScriptCommand(info, pluginDir.absolutePath, port, startCmd)
        }
        val t4 = System.currentTimeMillis()
        val dispatched = SharedSupervisor.requestStart(key, inner, idleMin = idleMinutes)
        val t5 = System.currentTimeMillis()
        perfLog("requestStart: ${t5 - t4}ms (dispatched=$dispatched)")
        // 命令投不进去就别再干等端口就绪：原来照样轮询 60 秒，
        // 最后只回一句「后端启动超时」，把真正能动手的原因（EPERM / 权限）冲掉了。
        if (!dispatched) return false

        val result = waitForRealTermuxReady(context, info, port, key)
        val t6 = System.currentTimeMillis()
        perfLog("waitForRealTermuxReady: ${t6 - t5}ms (result=$result)")
        perfLog("TOTAL startScriptInRealTermux: ${t6 - t0}ms")
        return result
    }

    /**
     * 实体 Termux 后端就绪等待：等待端口可访问（后端由共享 supervisor 后台拉起，
     * 宿主只负责轮询端口就绪）。实体 Termux 后端冷启动较慢（尤其 proot 容器），放宽就绪超时。
     */
    private fun waitForRealTermuxReady(context: Context, info: PluginInfo, port: Int, key: String): Boolean {
        val readyTimeout = maxOf(
            info.backendTimeout,
            if (BackendConfig.getEnvironment(context) == BackendConfig.ENV_PROOT) 120 else 60
        )
        val ready = waitForReady(port, readyTimeout, info.backendHealthCheck, info.pluginId)
        if (ready) {
            realTermuxFailures.remove(info.pluginId)
            Logger.success(TAG, Str.get(R.string.backend_started_pluginid_port_port, info.pluginId, port))
            return true
        }
        // C-30：supervisor 回传的退出码 —— 后端没起来时给出具体原因，而不是只有轮询超时
        val exitCode = SharedSupervisor.readExitCode(key)
        Logger.w(TAG, Str.get(R.string.real_termux_backend_not_ready_pluginid, info.pluginId))
        if (exitCode != null) {
            Logger.e(TAG, "backend $key exited before ready (supervisor rc=$exitCode)")
        }
        // supervisor 把后端 stdout/stderr 落在 logs/backend_<key>.log：
        // 「Permission denied」「Exec format error」「python3: not found」都在里面，
        // 这是实体 Termux 下唯一能告诉用户「到底为什么没起来」的信息源。
        val logTail = SharedSupervisor.readBackendLogTail(key)
        if (!logTail.isNullOrEmpty()) {
            Logger.e(TAG, "backend $key log tail:\n$logTail")
            realTermuxFailures[info.pluginId] = buildString {
                if (exitCode != null) append("exit code: ").append(exitCode).append('\n')
                append(logTail)
            }
        } else if (exitCode != null) {
            realTermuxFailures[info.pluginId] = "exit code: $exitCode"
        }
        return false
    }

    /**
     * 组装新式启动脚本的 sh -lc 命令体：注入 PORT/PLUGIN_ID/PLUGIN_DIR/WORK_DIR 环境变量。
     * @param baseDir 后端运行所在目录（proot 内为 /plugins/<id>，实体 Termux 为宿主插件目录）
     */
    private fun buildScriptCommand(info: PluginInfo, baseDir: String, port: Int, startCmd: String): String {
        val token = backendTokens.computeIfAbsent(info.pluginId) {
            java.util.UUID.randomUUID().toString().replace("-", "")
        }
        val exports = buildString {
            append("export PORT=$port; ")
            // 变量值统一单引号转义：插件 ID 来自 TPK 里的 plugin.json，路径来自用户目录，
            // 直接拼进 sh 命令体等于给它们执行任意命令的机会（`;`、`$()`、反引号）。
            append("export PLUGIN_ID=${shQuote(info.pluginId)}; ")
            append("export PLUGIN_DIR=${shQuote(baseDir)}; ")
            append("export WORK_DIR=${shQuote(baseDir)}; ")
            append("export PYTHONUNBUFFERED=1; ")
            // C-33：注入停止令牌，模板里的 /stop 据此拒绝未授权请求
            append("export UIN_TOKEN=${shQuote(token)}; ")
            // 与内置模式对齐：plugin.json 里声明的 backendEnv 在实体 Termux 下原来被丢弃，
            // 插件换到实体 Termux 才发现环境变量全没了。变量名只放行合法标识符，
            // 值一律单引号转义，避免 JSON 里的键名变成命令注入。
            info.backendEnv.forEach { (name, value) ->
                if (name.matches(ENV_NAME_PATTERN)) {
                    append("export $name=${shQuote(value)}; ")
                } else {
                    Logger.w(TAG, "skip invalid backendEnv name for ${info.pluginId}: $name")
                }
            }
        }
        // cd 失败则 exit 1，避免在错误目录执行 exec；exec 让 sh 直接替换为启动命令（无 fork 孤儿）
        // C-32：baseDir 加引号，路径含空格时不再把命令拆散（startCmd 保持原样，由用户书写）
        return "$exports cd ${shQuote(baseDir)} && exec $startCmd"
    }

    /** POSIX sh 单引号转义：`'` → `'\''`。 */
    private fun shQuote(value: String): String = "'" + value.replace("'", "'\\''") + "'"

    /**
     * 通过 ProcessBuilder 启动内置 Termux 后端（可杀进程组），随后轮询端口就绪。
     */
    private fun launchBuiltinProcess(
        context: Context,
        info: PluginInfo,
        pluginDir: File,
        port: Int,
        command: List<String>,
        key: String,
        isProot: Boolean
    ): Boolean {
        val workDir = pluginDir
        Logger.d(TAG, Str.get(R.string.work_dir_workdir_absolutepath, workDir.absolutePath))

        try {
            val processBuilder = ProcessBuilder(command)
                .directory(workDir)
                .redirectErrorStream(false)

            val env = processBuilder.environment()
            val termuxBinDir = "/data/data/${context.packageName}/files/usr/bin"

            val currentPath = env["PATH"] ?: ""
            env["PATH"] = "$termuxBinDir:/system/bin:/system/xbin:/vendor/bin:$currentPath"

            env["PYTHONUNBUFFERED"] = "1"
            env["PORT"] = port.toString()
            env["PLUGIN_ID"] = info.pluginId
            env["PLUGIN_DIR"] = pluginDir.absolutePath
            env["WORK_DIR"] = Constants.WORK_DIR

            val termuxHomeDir = "/data/data/${context.packageName}/files/home"
            val termuxPrefixDir = "/data/data/${context.packageName}/files/usr"

            if (!isProot) {
                env["TERMUX_HOME"] = termuxHomeDir
                env["TERMUX_PREFIX"] = termuxPrefixDir
            }

            // proot 容器使用自带的 Debian rootfs，不需要宿主 Termux 环境变量
            // 清除会污染容器的宿主路径
            if (isProot) {
                env.remove("PREFIX")
                env.remove("TERMUX_HOME")
                env.remove("TERMUX_PREFIX")
                env.remove("TERMUX__PREFIX")
                env.remove("TERMUX__HOME")
                env.remove("TERMUX_APP__PACKAGE_NAME")
                env.remove("TERMUX_VERSION")
                env.remove("TMPDIR")
                // 容器内 PATH 由 proot 的 -r rootfs 和 shell login 决定
                env["PATH"] = "/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin"
                // proot 临时目录 + link2symlink 后备目录
                // （Android 私有目录 link(2) 返回 EPERM，dpkg/安装脚本依赖 -l 仿真）
                val prootTmpDir = java.io.File(context.cacheDir, "proot_tmp").apply { mkdirs() }
                env["PROOT_TMP_DIR"] = prootTmpDir.absolutePath
                val rootfs = com.UIN.Tool.proot.RootfsManager.rootfsDir(
                    context,
                    com.UIN.Tool.proot.RootfsManager.getDefaultContainer(context)
                ).canonicalFile
                env["PROOT_L2S_DIR"] = java.io.File(rootfs, ".l2s").apply { mkdirs() }.absolutePath
                // proot 宿主侧需要的基本环境变量
                env["HOME"] = "/root"
                env["SHELL"] = "/bin/sh"
            }

            info.backendEnv.forEach { (k, v) -> env[k] = v }

            Logger.d(TAG, "🔧 PATH: ${env["PATH"]}")
            if (isProot) {
                Logger.d(TAG, "proot env: HOME=${env["HOME"]}, SHELL=${env["SHELL"]}")
            }

            Logger.i(TAG, Str.get(R.string.starting_process))
            val process = processBuilder.start()
            runningProcesses[key] = process
            startTimes[key] = System.currentTimeMillis()
            processPids[key] = getProcessPid(process)
            Logger.d(TAG, Str.get(R.string.process_started_pid_processpids_plug, processPids[key]))

            monitorOutput(key, process, isProot)

            // proot 容器运行时冷启动较慢（proot 启动 + rootfs 解压 + 链接转换 + 解释器），
            // 放宽就绪超时（至少 120s）
            val readyTimeout = if (isProot) {
                maxOf(info.backendTimeout, 120)
            } else {
                minOf(info.backendTimeout, 30)
            }
            Logger.d(TAG, Str.get(R.string.starting_health_check_timeout_readyt, readyTimeout))
            Logger.d(TAG, Str.get(R.string.backend_health_check_url, "http://127.0.0.1:$port${info.backendHealthCheck}"))
            val ready = waitForReady(port, readyTimeout, info.backendHealthCheck, info.pluginId)

            if (ready) {
                Logger.success(TAG, Str.get(R.string.backend_started_pluginid_port_port, key, port))
                return true
            } else {
                if (process.isAlive) {
                    Logger.w(TAG, Str.get(R.string.backend_running_but_health_check_timed))
                    return true
                } else {
                    Logger.e(TAG, Str.get(R.string.backend_process_exited))
                    process.destroy()
                    if (runningProcesses.remove(key, process)) {
                        runningPorts.remove(key)
                        startTimes.remove(key)
                        processPids.remove(key)
                    }
                    return false
                }
            }

        } catch (e: Exception) {
            Logger.e(TAG, Str.get(R.string.backend_start_error_e_message, e.message), e)
            runningProcesses.remove(key)
            runningPorts.remove(key)
            return false
        }
    }

    fun stopBackend(pluginId: String) {
        synchronized(processLocks.computeIfAbsent(pluginId) { Any() }) {
            // 优先优雅停止：调用约定好的 /stop 端点。
            requestGracefulStop(pluginId)
            if (::context.isInitialized && BackendConfig.isRealTermux(context)) {
                // 实体 Termux：跨应用沙箱无法直接杀进程，向共享 supervisor 投放停止请求
                // （supervisor 在 Termux 自身 UID 下按 PID 递归杀进程树）。空闲回收 / 插件关闭 /
                // stopAllBackends 均会走到这里。
                SharedSupervisor.requestStop(pluginId)
            }
            val pid = processPids[pluginId]
            if (pid != null && pid > 0) {
                killProcessGroup(pid)
            }
            runningProcesses[pluginId]?.destroy()
            runningProcesses.remove(pluginId)
            runningPorts.remove(pluginId)
            startTimes.remove(pluginId)
            processPids.remove(pluginId)
            lastRequestTimes.remove(pluginId)
            holdCounts.remove(pluginId)
            backendTokens.remove(pluginId)
            keyToPluginIds.remove(pluginId)
            Logger.i(TAG, Str.get(R.string.stopping_backend_pluginid, pluginId))
        }
    }

    // ============================================================
    // 实例持有引用计数（独立端口多开）
    // （每个实例持有自己的后端键，归零时停止该实例的后端；
    //   保留 WebView 存在时维持存活，等待下一实例接管）
    // ============================================================

    /** 插件级停止：停掉该插件名下全部实例键的后端（多开后的卸载/全清入口）。 */
    fun stopBackendsOfPlugin(pluginId: String) {
        val keys = keyToPluginIds.entries
            .filter { it.value == pluginId }
            .map { it.key }
            .toMutableSet()
        if (runningPorts.containsKey(pluginId) || runningProcesses.containsKey(pluginId)) {
            keys.add(pluginId)
        }
        if (keys.isEmpty()) return
        Logger.i(TAG, "stopBackendsOfPlugin($pluginId): ${keys.size} backend(s)")
        keys.forEach { stopBackend(it) }
    }

    /** 该插件名下是否仍有任一实例后端在跑（实例键后 isRunning(pluginId) 恒 false，卸载守卫改用此）。 */
    fun isAnyBackendRunningForPlugin(pluginId: String): Boolean {
        if (isRunning(pluginId)) return true
        return keyToPluginIds.entries.any { it.value == pluginId && isRunning(it.key) }
    }

    /** 记录一个插件实例「持有」了自己的实例后端（每次成功关联后端后调用一次）。 */
    fun acquireHold(key: String) {
        synchronized(holdCounts) {
            holdCounts[key] = (holdCounts[key] ?: 0) + 1
        }
        Logger.d(TAG, "acquireHold($key) = ${holdCounts[key]}")
    }

    /** 释放一个实例对其后端的持有，归零时停止该实例后端（保留 WebView 存在时维持存活）。 */
    fun releaseHold(key: String) {
        // 保留 WebView 是插件级缓存（retainedWebViews[pluginId]），判定需要插件 ID
        val pluginId = keyToPluginIds[key] ?: key
        synchronized(holdCounts) {
            val count = (holdCounts[key] ?: 1) - 1
            if (count <= 0) {
                // 保留会话：即使本实例关闭，只要还留有保留的 WebView（页面/会话），
                // 本实例后端继续存活，由保留会话持有，等待下一实例接管后由空闲回收清理。
                if (PluginManager.hasRetainedSharedWebView(pluginId)) {
                    holdCounts[key] = 1
                } else {
                    holdCounts.remove(key)
                    Thread { stopBackend(key) }.start()
                }
            } else {
                holdCounts[key] = count
            }
        }
        Logger.d(TAG, "releaseHold($key) -> ${holdCounts[key]}")
    }

    /** 向约定好的 HTTP /stop 端点发送请求，实现优雅退出（对实体 Termux 是唯一停止手段）。 */
    private fun requestGracefulStop(pluginId: String) {
        val port = runningPorts[pluginId] ?: return
        if (port <= 0) return
        // C-24：原先是「调用线程里 isPortOpen(最多500ms) → 起线程发请求 → 调用线程固定 sleep(400)」，
        // 在主线程上调 stopBackend 最坏阻塞 ~900ms。改为探测+请求都在工作线程，
        // 调用线程只做有界等待（通常几十毫秒就返回，上限 800ms）。
        val done = java.util.concurrent.CountDownLatch(1)
        Thread {
            try {
                if (isPortOpen(port)) {
                    val request = Request.Builder()
                        .url("http://127.0.0.1:$port/stop")
                        .header("X-UIN-Token", backendTokens[pluginId] ?: "")
                        .get()
                        .build()
                    httpClient.newCall(request).execute().use { resp ->
                        Logger.d(TAG, "graceful /stop sent for $pluginId (code=${resp.code})")
                    }
                }
            } catch (e: Exception) {
                Logger.d(TAG, "graceful /stop failed for $pluginId: ${e.message}")
            } finally {
                done.countDown()
            }
        }.apply { name = "uin-graceful-stop"; start() }
        try {
            if (!done.await(800, java.util.concurrent.TimeUnit.MILLISECONDS)) {
                Logger.d(TAG, "graceful stop wait timed out for $pluginId")
            }
        } catch (_: InterruptedException) {
        }
    }

    fun stopAllBackends() {
        val keys = (runningProcesses.keys + runningPorts.keys).toSet()
        keys.forEach { stopBackend(it) }
    }
    fun callApi(
        pluginId: String,
        path: String,
        method: String = "GET",
        body: String? = null,
        callback: (Boolean, String?) -> Unit
    ) {
        if (!isRunning(pluginId)) {
            callback(false, Str.get(R.string.backend_not_running))
            return
        }

        val port = runningPorts[pluginId] ?: 0
        if (port == 0) {
            callback(false, Str.get(R.string.invalid_port))
            return
        }

        // 刷新最后请求时间，避免空闲回收误杀正在使用的后端
        markActivity(pluginId)

        Thread {
            try {
                val url = "http://127.0.0.1:$port$path"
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

                val response = httpClient.newCall(builder.build()).execute()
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

    // ============================================================
    // 私有方法
    // ============================================================

        /**
     * 找到一个未被占用的端口。优先尝试真实 TCP bind 探测（原子占用即释放），
     * 同时避开 runningPorts 中已登记的端口，避免并发启动竞态导致端口冲突。
     */
    private fun findAvailablePort(): Int {
        var preferred = 8000
        // 记录池：优先复用已登记的端口范围外
        val used = runningPorts.values.toSet()
        while (preferred < 9000) {
            if (!used.contains(preferred) && isPortBindable(preferred)) {
                return preferred
            }
            preferred++
        }
        // 已登记端口已满：尝试登记集合中的每一个，确认实际可绑定
        for (candidate in 8000 until 9000) {
            if (isPortBindable(candidate)) return candidate
        }
        return 8000 + runningPorts.size
    }

    /** 真实 TCP bind 探测：能绑定即端口可用（绑定后立即释放）。 */
    private fun isPortBindable(port: Int): Boolean {
        return try {
            java.net.ServerSocket().use { server ->
                server.reuseAddress = true
                server.bind(InetSocketAddress("127.0.0.1", port))
            }
            true
        } catch (e: Exception) {
            false
        }
    }

    private fun monitorOutput(pluginId: String, process: Process, isProot: Boolean) {
        Thread {
            try {
                process.inputStream.bufferedReader().use { reader ->
                    reader.lineSequence().forEach { line ->
                    // proot 容器内后端输出日志级别提到 INFO，便于定位容器内启动/报错
                        if (isProot) Logger.i("Backend[$pluginId]", "[stdout] $line")
                        else Logger.d("Backend[$pluginId]", "[stdout] $line")
                    }
                }
            } catch (_: Exception) { }
        }.start()

        Thread {
            try {
                process.errorStream.bufferedReader().use { reader ->
                    reader.lineSequence().forEach { line ->
                        Logger.e("Backend[$pluginId]", "[stderr] $line")
                    }
                }
            } catch (_: Exception) { }
        }.start()

        Thread {
            try {
                val exitCode = process.waitFor()
                Logger.d("Backend[$pluginId]", Str.get(R.string.process_exited_code_exitcode, exitCode))
                synchronized(processLocks.computeIfAbsent(pluginId) { Any() }) {
                    // 退出回调可能晚于同键重启，只能清理仍登记为当前的这一代进程。
                    if (runningProcesses[pluginId] !== process) return@synchronized
                    val duration = System.currentTimeMillis() -
                        (startTimes[pluginId] ?: System.currentTimeMillis())
                    Logger.d("Backend[$pluginId]", Str.get(R.string.runtime_duration_ms, duration))
                    runningProcesses.remove(pluginId, process)
                    runningPorts.remove(pluginId)
                    startTimes.remove(pluginId)
                    processPids.remove(pluginId)
                    lastRequestTimes.remove(pluginId)
                    keyToPluginIds.remove(pluginId)
                }
            } catch (_: Exception) { }
        }.start()
    }

    /**
     * 清理上一次进程残留的后端子进程。
     * Android 应用进程被杀后，其派生的 proot/python 子进程不会随之退出（被 init 接管），
     * 仍占用端口，导致下次启动 Address already in use。通过 /proc/<pid>/cmdline 匹配
     * 本插件标识（proot 容器内固定为 /plugins/<id>）并 SIGKILL。
     * 仅内置 Termux 可清理（同 UID 可杀）；实体 Termux 的进程跨应用不可杀，跳过。
     */
    private fun cleanupLingeringBackend(info: PluginInfo, pluginDir: File, port: Int) {
        if (!isPortOpen(port)) return
        if (BackendConfig.isRealTermux(context)) {
            Logger.d(TAG, Str.get(R.string.skipping_lingering_cleanup_real_termux))
            return
        }
        val marker = "/plugins/${info.pluginId}"
        val lingering = findPidsByCmdline(marker).filter { it != android.os.Process.myPid() }
        if (lingering.isEmpty()) return
        Logger.w(TAG, Str.get(R.string.port_port_held_by_lingering_backend_, port, lingering))
        lingering.forEach { pid ->
            try {
                android.system.Os.kill(pid, android.system.OsConstants.SIGKILL)
            } catch (_: Exception) {
            }
        }
        try {
            Thread.sleep(300)
        } catch (_: InterruptedException) {
        }
    }

    private fun findPidsByCmdline(pattern: String): List<Int> {
        val result = mutableListOf<Int>()
        try {
            // 精确匹配完整路径段，避免短 pluginId（如 "a"）误杀 /plugins/abc/... 的兄弟插件后端。
            // cmdline 参数以 \u0000 分隔；路径段后必须是 /、空白、\u0000 或字符串结尾。
            val quoted = java.util.regex.Pattern.quote(pattern)
            val boundary = "($quoted/)|($quoted\\s)|($quoted\\u0000)|($quoted$)"
            val regex = Regex(boundary)
            File("/proc").listFiles()?.forEach { f ->
                val name = f.name
                if (name.isEmpty() || !name.all { it.isDigit() }) return@forEach
                val pid = name.toIntOrNull() ?: return@forEach
                if (pid <= 0) return@forEach
                try {
                    val cmdline = File(f, "cmdline").readText().trimEnd('\u0000')
                    if (regex.containsMatchIn(cmdline)) result.add(pid)
                } catch (_: Exception) {
                }
            }
        } catch (_: Exception) {
        }
        return result
    }

    @Suppress("DEPRECATION")
    private fun getProcessPid(process: Process): Int {
        // Android 的 java.lang.Process 未提供 pid() 方法（Java 9+ API），统一通过反射读取
        var cls: Class<*>? = process.javaClass
        while (cls != null) {
            try {
                val field = cls.getDeclaredField("pid")
                field.isAccessible = true
                return field.getInt(process)
            } catch (_: NoSuchFieldException) {
                cls = cls.superclass
            } catch (_: Exception) {
                return -1
            }
        }
        return -1
    }

    private fun killProcessGroup(pid: Int) {
        try {
            // 向整个进程组发送 SIGKILL（负数 pid 表示进程组）
            android.system.Os.kill(-pid, android.system.OsConstants.SIGKILL)
            Logger.d(TAG, Str.get(R.string.sigkill_sent_to_process_group_pid, pid))
        } catch (_: Exception) {
            // 进程组不存在时直接杀单个进程
            try {
                android.system.Os.kill(pid, android.system.OsConstants.SIGKILL)
            } catch (_: Exception) {
            }
        }
    }

    private fun waitForReady(port: Int, timeout: Int, healthPath: String, pluginId: String): Boolean {
        val startTime = System.currentTimeMillis()
        val healthToken = backendTokens[pluginId] ?: ""
        val timeoutMs = timeout * 1000L

        Logger.d(TAG, Str.get(R.string.backend_waiting_for_ready, "http://127.0.0.1:$port$healthPath", timeout))

        var attempts = 0
        var lastError = ""

        while (System.currentTimeMillis() - startTime < timeoutMs) {
            attempts++
            // 先做一次 TCP 端口探测，避免 OkHttp 对未就绪端口做多余的 HTTP 握手
            if (!isPortOpen(port)) {
                try {
                    Thread.sleep(200)
                } catch (_: InterruptedException) {
                    break
                }
                continue
            }

            try {
                // 用 GET 而非 HEAD：不少后端（如 Python http.server）未实现 do_HEAD，HEAD 会返回 501
                val request = Request.Builder()
                    .url("http://127.0.0.1:$port$healthPath")
                    .header("X-UIN-Token", healthToken)
                    .get()
                    .build()
                val response = httpClient.newCall(request).execute()
                if (response.isSuccessful) {
                    response.close()
                    Logger.d(TAG, Str.get(R.string.health_check_passed_after_attempts_a, attempts))
                    return true
                }
                response.close()
            } catch (e: Exception) {
                lastError = e.message ?: "unknown"
                if (attempts % 5 == 0) {
                    Logger.d(TAG, Str.get(R.string.health_check_attempts_attempt_s_last, attempts, lastError))
                }
            }

            try {
                Thread.sleep(200)
            } catch (_: InterruptedException) {
                break
            }
        }

        Logger.w(TAG, Str.get(R.string.health_check_timed_out_after_attempt, attempts, lastError))
        return false
    }

    /** 探测 TCP 端口是否已监听。 */
    private fun isPortOpen(port: Int): Boolean {
        if (port <= 0) return false
        return try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress("127.0.0.1", port), 500)
            }
            true
        } catch (_: Exception) {
            false
        }
    }
}
