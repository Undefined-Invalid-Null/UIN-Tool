// gui/GuiSessionManager.kt
package com.UIN.Tool.gui

import android.content.Context
import com.UIN.Tool.R
import com.UIN.Tool.constants.AppConstants
import com.UIN.Tool.log.Logger
import com.UIN.Tool.plugin.BackendConfig
import com.UIN.Tool.plugin.ProotContainerManager
import com.UIN.Tool.plugin.RealTermuxRuntime
import com.UIN.Tool.plugin.SharedSupervisor
import com.UIN.Tool.proot.ProotRuntime
import com.UIN.Tool.proot.RootfsManager
import com.UIN.Tool.utils.Str
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.text.Charsets

/**
 * GUI 会话引擎。
 *
 * 负责：选后端 → 装图形组件 → 起 Xvfb / x11vnc → 等端口 → 暴露 [GuiSession]。
 * 真正的画面由 [com.UIN.Tool.gui.vnc.RfbClient] 在查看器里连接。
 *
 * 8.0.0 先支持单个活动会话（桌面或单程序二选一），多会话留到后续版本。
 */
object GuiSessionManager {

    private const val TAG = "GuiSessionManager"
    /** 会话内 Xvfb / x11vnc / apt 的原始输出，逐行进应用日志（日志页可查）。 */
    private const val TAG_EXEC = "GuiExec"
    // 首次启动要 apt-get update + 装 300MB 以上的包，慢网下十几分钟很正常。
    // 因此不按总时长卡死，改成「连续多久没有任何输出」才算卡住，另有一个总上限兜底。
    private const val READY_MAX_MS = 30 * 60_000L
    private const val READY_IDLE_MS = 180_000L
    private const val MAX_LOG_TAIL = 2_000
    private const val MAX_MIRRORED_LINES = 1_500
    /** 启动器进度区保留的行数；再多也放不下，完整内容仍在日志里。 */
    private const val MAX_PROGRESS_LINES = 300
    /** 桌面环境选择等轻量设置。 */
    private const val PREF_GUI = "gui"
    private const val KEY_DESKTOP_PROFILE = "desktop_profile"
    /** 已装好的完整桌面方案（逗号分隔的 id），用来在启动器里隐藏重复的安装按钮。 */
    private const val KEY_DESKTOP_INSTALLED = "desktop_installed"

    private val _state = MutableStateFlow<GuiSessionState>(GuiSessionState.Idle)
    val state: StateFlow<GuiSessionState> = _state.asStateFlow()

    /**
     * 启动过程中的实时进度（最后若干行）。
     * 装图形组件时 apt / pkg / dpkg 的输出直接喂到启动器，用户能看到在装什么。
     */
    private val _progress = MutableStateFlow<List<String>>(emptyList())
    val progress: StateFlow<List<String>> = _progress.asStateFlow()

    private val progressLines = ArrayDeque<String>()
    private val progressLock = Any()
    /** 最近一次有输出的时间；启动等待靠它判断「还在装」还是「卡死了」。 */
    private val lastActivityAt = java.util.concurrent.atomic.AtomicLong(0L)

    /** 起过会话的进程上下文；只用来收前台服务，不持有 Activity。 */
    private var sessionContext: Context? = null

    /**
     * 会话启动用的应用级 scope。
     *
     * 不能用界面的 rememberCoroutineScope：用户一退出页面那个 scope 就被取消，
     * 等待就绪的协程直接断掉，安装还在后台跑、状态却永远停在 Preparing。
     */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    /** apt 一轮能刷几百行，全量重发会频繁重组；最多每 120ms 推一版。 */
    private var lastProgressPublish = 0L
    private const val PROGRESS_PUBLISH_INTERVAL_MS = 120L

    private fun pushProgress(raw: String) {
        val line = raw.trimEnd()
        if (line.isBlank()) return
        lastActivityAt.set(System.currentTimeMillis())
        synchronized(progressLock) {
            progressLines.addLast(line)
            while (progressLines.size > MAX_PROGRESS_LINES) progressLines.removeFirst()
            val now = System.currentTimeMillis()
            if (now - lastProgressPublish >= PROGRESS_PUBLISH_INTERVAL_MS) {
                lastProgressPublish = now
                _progress.value = progressLines.toList()
            }
        }
    }

    /**
     * 把缓冲里还没推出去的行补发一次。
     * 会话进入 Ready 或失败时调用，避免最后几行因为节流留在缓冲里。
     */
    private fun flushProgress() {
        synchronized(progressLock) {
            if (progressLines.isEmpty()) {
                _progress.value = emptyList()
            } else {
                _progress.value = progressLines.toList()
            }
            lastProgressPublish = System.currentTimeMillis()
        }
    }

    private fun resetProgress() {
        lastActivityAt.set(System.currentTimeMillis())
        synchronized(progressLock) {
            progressLines.clear()
            lastProgressPublish = 0L
            _progress.value = emptyList()
        }
    }

    /** 插件/外部监听会话状态变化；返回句柄，关闭即取消。 */
    private val observers = java.util.concurrent.CopyOnWriteArrayList<(GuiSessionState) -> Unit>()

    private fun publishState(state: GuiSessionState) {
        _state.value = state
        for (observer in observers) {
            runCatching { observer(state) }
        }
    }

    fun addStateObserver(observer: (GuiSessionState) -> Unit): AutoCloseable {
        observers.add(observer)
        return AutoCloseable { observers.remove(observer) }
    }

    /**
     * 启动代次。取消/重启时自增，旧协程回来发现代次变了就不再写状态，
     * 否则「准备中取消」会被旧协程覆盖成 Failed。
     *
     * start() 跑在 IO 线程、stop() 在主线，这些字段都要 @Volatile 才能跨线程可见。
     */
    @Volatile
    private var generation = 0

    @Volatile
    private var active: GuiSession? = null

    /** 最近一次启动请求；失败/退出后「重新开始会话」用它恢复原模式与参数。 */
    @Volatile
    private var lastRequest: GuiLaunchRequest? = null

    @Volatile
    private var builtinProcess: Process? = null

    private var logFile: File? = null

    @Volatile
    private var supervisorKey: String? = null

    fun backendOf(context: Context): GuiBackendKind = when {
        BackendConfig.isBuiltin(context) -> GuiBackendKind.BUILTIN
        BackendConfig.isProotEnv(context) -> GuiBackendKind.TERMUX_PROOT
        else -> GuiBackendKind.TERMUX
    }

    fun currentSession(): GuiSession? = active

    /**
     * 当前可用的图形后端。
     * 内置容器永远可用；实体 Termux 未安装时就只给内置容器，
     * 装了 Termux 则本机与 proot 两种都列出来（proot 需要用户先装好容器）。
     */
    fun availableBackends(context: Context): List<GuiBackendKind> = buildList {
        add(GuiBackendKind.BUILTIN)
        if (RealTermuxRuntime.isTermuxInstalled(context)) {
            add(GuiBackendKind.TERMUX)
            add(GuiBackendKind.TERMUX_PROOT)
        }
    }

    // 所有后端（内置容器、Termux 本机、Termux proot）都支持安装完整桌面。
    // 包管理器与运行环境由 GUI 脚本按后端分别处理，页面不再区分入口。

    // ==================== 列表缓存 ====================
    // Termux 后端每次读程序列表 / 探测桌面都要经 supervisor 起一次 shell（冷启动可达
    // 十几秒）。切换后端时先用缓存把界面填上，只有缓存为空或用户主动刷新才真的去读。

    private val appsCache = ConcurrentHashMap<GuiBackendKind, List<GuiAppEntry>>()
    private val desktopCache = ConcurrentHashMap<GuiBackendKind, Set<GuiDesktopProfile>>()

    fun cachedApps(context: Context, backend: GuiBackendKind? = null): List<GuiAppEntry>? =
        appsCache[backend ?: backendOf(context)]

    /** 最近一次 Termux 后端失败原因（Termux 未装 / 无 RUN_COMMAND 权限 / supervisor 未就绪）。 */
    fun lastBackendError(): String? = SharedSupervisor.lastError

    fun cachedInstalledDesktops(
        context: Context,
        backend: GuiBackendKind? = null,
    ): Set<GuiDesktopProfile>? = desktopCache[backend ?: backendOf(context)]

    private fun invalidateCache(kind: GuiBackendKind) {
        appsCache.remove(kind)
        desktopCache.remove(kind)
    }

    // ==================== 启动 / 停止 ====================

    /**
     * 从界面启动会话，不阻塞、也不跟随页面生命周期。
     * 进度和结果都通过 [state] / [progress] 分发，页面退出后照样推进。
     */
    fun launch(context: Context, request: GuiLaunchRequest) {
        val app = context.applicationContext
        scope.launch { start(app, request) }
    }

    /**
     * 用最近一次请求重新启动（失败 / 退出后的「重新开始会话」）。
     * 没有历史请求时返回 false，调用方可以退回启动器。
     */
    fun restart(context: Context): Boolean {
        val request = lastRequest ?: return false
        launch(context, request)
        return true
    }

    suspend fun start(context: Context, request: GuiLaunchRequest): Boolean =
        withContext(Dispatchers.IO) {
            lastRequest = request
            stopProcesses()
            active = null
            resetProgress()
            val gen = ++generation

            val requested = request.backend
            val kind = requested ?: backendOf(context)
            val id = "gui-" + System.currentTimeMillis().toString(36)
            val port = freePort()
            val display = 90 + (port % 9)
            Logger.i(
                TAG,
                "start: mode=${request.mode} backend=$kind" +
                    (if (requested == null) " (from settings)" else " (explicit)") +
                    " size=${request.width}x${request.height} title=${request.title}" +
                    " commandChars=${request.command.length}"
            )
            pushProgress(
                Str.get(
                    when (kind) {
                        GuiBackendKind.BUILTIN -> R.string.gui_progress_builtin
                        GuiBackendKind.TERMUX -> R.string.gui_progress_termux
                        GuiBackendKind.TERMUX_PROOT -> R.string.gui_progress_termux_proot
                    }
                )
            )
            pushProgress("display=:$display  port=$port  ${request.width}x${request.height}")
            val session = GuiSession(
                id = id,
                mode = request.mode,
                backend = kind,
                port = port,
                display = display,
                width = request.width,
                height = request.height,
                title = request.title,
                command = request.command,
            )
            active = session
            // 退出页面后安装/会话要继续跑，前台通知负责让进程不被冻结或回收
            sessionContext = context.applicationContext
            GuiSessionService.start(context, request.title)
            publishState(GuiSessionState.Preparing(Str.get(R.string.gui_preparing)))

            val command = if (request.mode == GuiMode.APP && request.command.isNotBlank()) {
                "sh -lc " + GuiScripts.shQuote(request.command)
            } else {
                ""
            }
            val script = GuiScripts.session(
                kind = kind,
                display = display,
                port = port,
                width = request.width,
                height = request.height,
                desktop = request.mode == GuiMode.DESKTOP,
                command = command,
                desktopProfile = if (request.mode == GuiMode.DESKTOP) {
                    desktopProfile(context, kind)
                } else {
                    GuiDesktopProfile.OPENBOX
                },
            )
            Logger.d(TAG, "session script generated: ${script.length} chars, port=$port display=:$display")

            val started = when (kind) {
                GuiBackendKind.BUILTIN -> startBuiltin(context, session, script)
                GuiBackendKind.TERMUX, GuiBackendKind.TERMUX_PROOT -> startTermux(context, session, script)
            }

            if (!started) {
                flushProgress()
                stopSessionService()
                val tail = currentLogTail()
                Logger.e(TAG, "session failed to start: backend=$kind tail=${tail ?: "-"}")
                pushProgress(Str.get(R.string.gui_start_failed) + (tail?.let { "\n$it" } ?: ""))
                if (gen == generation && _state.value !is GuiSessionState.Exited) {
                    publishState(GuiSessionState.Failed(
                        Str.get(R.string.gui_start_failed),
                        tail
                    ))
                }
                active = null
                return@withContext false
            }

            val waitStarted = System.currentTimeMillis()
            pushProgress(Str.get(R.string.gui_progress_waiting))
            val ready = waitForPort(port, READY_MAX_MS, READY_IDLE_MS) {
                gen == generation && isSessionAlive(kind, id)
            }
            if (!ready) {
                flushProgress()
                val elapsed = System.currentTimeMillis() - waitStarted
                val silent = System.currentTimeMillis() - lastActivityAt.get()
                val tail = currentLogTail()
                Logger.w(
                    TAG,
                    "session not ready after ${elapsed}ms (silent ${silent}ms, " +
                        "limits ${READY_MAX_MS}ms/${READY_IDLE_MS}ms): " +
                        "id=$id port=$port display=:$display tail=${tail ?: "-"}"
                )
                if (gen == generation && _state.value !is GuiSessionState.Exited) {
                    // 进程已经退出时给「启动失败 + 日志尾」，比一律报超时准确
                    val exitedEarly = !isSessionAlive(kind, id) && !tail.isNullOrBlank()
                    publishState(GuiSessionState.Failed(
                        Str.get(
                            if (exitedEarly) R.string.gui_start_failed
                            else R.string.gui_start_timeout
                        ),
                        tail
                    ))
                }
                stopSessionService()
                if (gen == generation) {
                    stopProcesses()
                    active = null
                } else {
                    // 取消发生在会话已经派发之后：stop() 当时还没看到这个 key，
                    // 这里补一次，避免取消后后台还留着 Xvfb / x11vnc。
                    cleanupCancelled(session)
                }
                return@withContext false
            }

            if (gen != generation) {
                // 等待期间用户取消了；stop() 已经清理过进程
                cleanupCancelled(session)
                return@withContext false
            }

            flushProgress()
            Logger.i(TAG, "GUI session ready: $id backend=$kind port=$port display=:$display")
            publishState(GuiSessionState.Ready(session))
            true
        }

    fun stop() {
        generation++
        stopInternal()
    }

    private fun stopInternal() {
        active = null
        stopProcesses()
        stopSessionService()
        publishState(GuiSessionState.Idle)
    }

    private fun stopSessionService() {
        sessionContext?.let { GuiSessionService.stop(it) }
    }

    /**
     * 取消发生在会话派发之后时补一次清理。
     * 只清属于这次会话的句柄：如果用户已经开始了新会话，active / supervisorKey
     * 已经指向新的目标，这里不能误杀。
     */
    private fun cleanupCancelled(session: GuiSession) {
        val key = supervisorKey
        if (key == "gui-${session.id}") {
            Logger.i(TAG, "cleaning up cancelled session: ${session.id}")
            SharedSupervisor.requestStop(key)
            supervisorKey = null
            Thread {
                try {
                    Thread.sleep(1_500)
                } catch (_: InterruptedException) {
                }
                SharedSupervisor.clearBackendRecord(key)
            }.apply { isDaemon = true; start() }
        }
        if (active == null || active?.id == session.id) {
            builtinProcess?.let { p ->
                runCatching { p.destroy() }
                builtinProcess = null
            }
        }
    }

    private fun stopProcesses() {        builtinProcess?.let { p ->
            runCatching { p.destroy() }
            Thread {
                try {
                    Thread.sleep(1_500)
                } catch (_: InterruptedException) {
                }
                runCatching { p.destroyForcibly() }
            }.apply { isDaemon = true; start() }
        }
        builtinProcess = null

        supervisorKey?.let { key ->
            SharedSupervisor.requestStop(key)
            Thread {
                try {
                    Thread.sleep(2_000)
                } catch (_: InterruptedException) {
                }
                SharedSupervisor.clearBackendRecord(key)
            }.apply { isDaemon = true; start() }
        }
        supervisorKey = null
    }

    // ==================== 内置 proot ====================

    private fun startBuiltin(context: Context, session: GuiSession, script: String): Boolean {
        val container = RootfsManager.getDefaultContainer(context)
        if (!RootfsManager.isContainerReady(context, container)) {
            publishState(GuiSessionState.Failed(Str.get(R.string.gui_container_not_ready, container)))
            return false
        }
        return try {
            val config = ProotContainerManager.getConfig(context, container)
            val log = File(context.cacheDir, "gui/session-${session.id}.log").apply {
                parentFile?.mkdirs()
                writeText("")
            }
            logFile = log
            val pb = ProotRuntime.newProcessBuilder(context, config, script)
            pb.redirectErrorStream(true)
            val process = pb.start()
            builtinProcess = process

            Thread({
                runCatching {
                    process.inputStream.bufferedReader().use { reader ->
                        log.bufferedWriter().use { out ->
                            var mirrored = 0
                            while (true) {
                                val line = reader.readLine() ?: break
                                out.write(line)
                                out.newLine()
                                // 每行立即落盘：启动失败时 currentLogTail 才能读到最新进度
                                out.flush()
                                if (mirrored < MAX_MIRRORED_LINES) {
                                    Logger.i(TAG_EXEC, "[${session.id}] $line")
                                    pushProgress(line)
                                    mirrored++
                                }
                            }
                        }
                    }
                }
            }, "gui-log-${session.id}").apply { isDaemon = true; start() }

            Thread({
                val code = runCatching { process.waitFor() }.getOrDefault(-1)
                onBuiltinExit(session.id, code, log)
            }, "gui-wait-${session.id}").apply { isDaemon = true; start() }

            Logger.i(TAG, "builtin GUI session launched: container=$container port=${session.port} log=${log.name}")
            true
        } catch (e: Exception) {
            Logger.e(TAG, "failed to start builtin GUI session: ${e.message}", e)
            publishState(GuiSessionState.Failed(e.message ?: e.javaClass.simpleName, null))
            false
        }
    }

    private fun onBuiltinExit(id: String, code: Int, log: File?) {
        if (active?.id != id) return
        active = null
        builtinProcess = null
        stopSessionService()
        publishState(GuiSessionState.Exited(code, readTail(log)))
    }

    // ==================== 实体 Termux ====================

    private fun startTermux(context: Context, session: GuiSession, script: String): Boolean {
        val prootMode = session.backend == GuiBackendKind.TERMUX_PROOT
        Logger.i(
            TAG,
            "starting termux GUI session: env=${if (prootMode) "proot-distro" else "termux"} " +
                "container=${if (prootMode) BackendConfig.getContainer(context) else "-"}"
        )
        if (!SharedSupervisor.ensureSupervisor(context, prootMode)) {
            val reason = SharedSupervisor.lastError ?: Str.get(R.string.gui_start_failed)
            Logger.e(TAG, "termux GUI session failed: supervisor not ready: $reason")
            publishState(GuiSessionState.Failed(reason, null))
            return false
        }
        val key = "gui-${session.id}"
        if (!SharedSupervisor.requestStart(key, script, 0)) {
            Logger.e(TAG, "termux GUI session failed: dispatch rejected key=$key")
            publishState(GuiSessionState.Failed(Str.get(R.string.gui_start_failed), null))
            return false
        }
        supervisorKey = key

        Thread({
            var offset = 0L
            var mirrored = 0
            while (active?.id == session.id) {
                offset = mirrorBackendLog(key, offset) { line ->
                    if (mirrored < MAX_MIRRORED_LINES) {
                        Logger.i(TAG_EXEC, "[$key] $line")
                        pushProgress(line)
                        mirrored++
                    }
                }
                val rc = SharedSupervisor.readExitCode(key)
                if (rc != null) {
                    onTermuxExit(session.id, rc.toIntOrNull() ?: -1)
                    return@Thread
                }
                try {
                    Thread.sleep(1_000)
                } catch (_: InterruptedException) {
                    return@Thread
                }
            }
        }, "gui-wait-${session.id}").apply { isDaemon = true; start() }

        Logger.i(TAG, "termux GUI session dispatched: backend=${session.backend} key=$key")
        return true
    }

    private fun onTermuxExit(id: String, code: Int) {
        if (active?.id != id) return
        val key = supervisorKey
        val tail = key?.let { SharedSupervisor.readBackendLogTail(it, MAX_LOG_TAIL) }
        active = null
        supervisorKey = null
        stopSessionService()
        Logger.i(TAG, "termux GUI session exited: id=$id code=$code tail=${tail ?: "-"}")
        publishState(GuiSessionState.Exited(code, tail))
        key?.let { SharedSupervisor.clearBackendRecord(it) }
    }

    // ==================== 会话里再起程序 ====================

    /** 最近一次「会话里再起程序」的状态，查看器据此显示「正在启动 / 失败原因」。 */
    private val _appLaunch = MutableStateFlow<GuiAppLaunchState?>(null)
    val appLaunch: StateFlow<GuiAppLaunchState?> = _appLaunch.asStateFlow()

    fun clearAppLaunch() {
        _appLaunch.value = null
    }

    /**
     * 在已就绪的会话里再起一个程序（不重启 X）。
     *
     * 桌面会话本来就有 openbox；单程序会话没有窗口管理器，脚本会先补一个，
     * 否则第二个程序会变成无边框、不能移动的窗口。
     *
     * 启动放在 IO 线程，不在主线程跑 proot；内置后端会读回输出的最后几行，
     * 如果进程在 1.5 秒内以非 0 退出，就把原因交给 [appLaunch] 提示用户，
     * 而不是像以前那样静默失败。
     */
    fun launchInSession(context: Context, exec: String, title: String = exec): Boolean {
        val session = active ?: return false
        val app = context.applicationContext
        val command = "sh -lc " + GuiScripts.shQuote(exec)
        val script = GuiScripts.appInSession(
            kind = session.backend,
            display = session.display,
            command = command,
            ensureWindowManager = true,
        )
        _appLaunch.value = GuiAppLaunchState(title, starting = true)
        Thread({
            try {
                when (session.backend) {
                    GuiBackendKind.BUILTIN -> {
                        val container = RootfsManager.getDefaultContainer(app)
                        val config = ProotContainerManager.getConfig(app, container)
                        val pb = ProotRuntime.newProcessBuilder(app, config, script)
                        pb.redirectErrorStream(true)
                        val p = pb.start()
                        val lines = ArrayDeque<String>()
                        val reader = Thread({
                            runCatching {
                                p.inputStream.bufferedReader().useLines { seq ->
                                    seq.forEach { line ->
                                        synchronized(lines) {
                                            lines.addLast(line)
                                            while (lines.size > 30) lines.removeFirst()
                                        }
                                        Logger.i(TAG_EXEC, "[app:$title] $line")
                                    }
                                }
                            }
                        }, "gui-app-log").apply { isDaemon = true; start() }

                        val exitedFast = waitBriefly(p, 1_500)
                        reader.join(300)
                        val tail = synchronized(lines) {
                            lines.takeLast(8).joinToString("\n").trim()
                        }
                        _appLaunch.value = if (exitedFast && p.exitValue() != 0) {
                            GuiAppLaunchState(
                                title,
                                starting = false,
                                error = tail.ifBlank { "exit ${p.exitValue()}" }
                            )
                        } else {
                            GuiAppLaunchState(title, starting = false)
                        }
                    }
                    GuiBackendKind.TERMUX, GuiBackendKind.TERMUX_PROOT -> {
                        val key = "gui-app-${System.currentTimeMillis().toString(36)}"
                        val ok = SharedSupervisor.requestStart(key, script, 0)
                        _appLaunch.value = GuiAppLaunchState(
                            title,
                            starting = false,
                            error = if (ok) null else SharedSupervisor.lastError
                        )
                    }
                }
            } catch (e: Exception) {
                Logger.e(TAG, "failed to launch app in session: ${e.message}", e)
                _appLaunch.value = GuiAppLaunchState(
                    title,
                    starting = false,
                    error = e.message ?: e.javaClass.simpleName
                )
            }
        }, "gui-app-launch").apply { isDaemon = true; start() }
        return true
    }

    /** 在 [ms] 内等进程退出；退出返回 true，仍在运行返回 false（不杀进程）。 */
    private fun waitBriefly(process: Process, ms: Long): Boolean {
        val deadline = System.currentTimeMillis() + ms
        while (System.currentTimeMillis() < deadline) {
            try {
                process.exitValue()
                return true
            } catch (_: IllegalThreadStateException) {
                try {
                    Thread.sleep(100)
                } catch (_: InterruptedException) {
                    return false
                }
            }
        }
        return false
    }

    /** 兼容旧调用名。 */
    fun launchInDesktop(context: Context, exec: String, title: String = exec): Boolean =
        launchInSession(context, exec, title)

    // ==================== 应用列表 ====================

    suspend fun listApps(
        context: Context,
        backend: GuiBackendKind? = null,
        refresh: Boolean = false,
    ): List<GuiAppEntry> = withContext(Dispatchers.IO) {
        val kind = backend ?: backendOf(context)
        if (!refresh) {
            appsCache[kind]?.let { return@withContext it }
        }
        var ok = true
        val entries = try {
            when (kind) {
                GuiBackendKind.BUILTIN -> listAppsFromRootfs(context)
                GuiBackendKind.TERMUX, GuiBackendKind.TERMUX_PROOT -> {
                    val out = captureScript(
                        context,
                        GuiScripts.listAppsScript(kind),
                        kind,
                        timeoutMs = 25_000,
                    )
                    if (out == null) {
                        // supervisor 没就绪 / 超时：不要把「只有兜底终端」的结果缓存下来，
                        // 否则用户下次切回这个后端时看到的还是空列表。
                        ok = false
                        emptyList()
                    } else {
                        parseDesktopEntries(out)
                    }
                }
            }
        } catch (e: Exception) {
            Logger.w(TAG, "listApps failed: ${e.message}")
            ok = false
            emptyList()
        }
        val result = withDefaultApps(entries)
        if (ok) appsCache[kind] = result
        result
    }

    /**
     * 单程序列表的兜底项。
     *
     * 新容器里只有一个 `Terminal=true / NoDisplay=true` 的 python3.13.desktop，
     * 会被过滤掉，导致「没启动过桌面就一个程序都打不开」。xterm 由 provision
     * 统一安装，所以这里始终提供一个可直接打开的终端入口。
     */
    private fun withDefaultApps(entries: List<GuiAppEntry>): List<GuiAppEntry> {
        val terminal = GuiAppEntry(
            name = Str.get(R.string.gui_default_terminal),
            exec = "xterm",
            comment = Str.get(R.string.gui_default_terminal_desc),
            desktopFile = null
        )
        return listOf(terminal) + entries.filter {
            it.exec.trim().substringAfterLast('/') != "xterm"
        }
    }

    private fun listAppsFromRootfs(context: Context): List<GuiAppEntry> {
        val container = RootfsManager.getDefaultContainer(context)
        val dir = File(RootfsManager.rootfsDir(context, container), "usr/share/applications")
        if (!dir.isDirectory) return emptyList()
        val files = dir.listFiles { f -> f.isFile && f.name.endsWith(".desktop") } ?: return emptyList()
        val entries = ArrayList<GuiAppEntry>(files.size)
        for (f in files) {
            parseDesktop(f.absolutePath, runCatching { f.readText() }.getOrDefault(""))?.let { entries.add(it) }
        }
        return entries.distinctBy { "${it.name}|${it.exec}" }.sortedBy { it.name.lowercase(Locale.getDefault()) }
    }

    /** 实体 Termux 只能通过 supervisor 跑命令，把结果写到共享控制目录再读回来。 */
    private suspend fun captureScript(
        context: Context,
        script: String,
        backend: GuiBackendKind = backendOf(context),
        timeoutMs: Long = 45_000
    ): String? {
        return withContext(Dispatchers.IO) {
            val key = "gui-cap-" + System.currentTimeMillis().toString(36)
            val hostOut = File(AppConstants.PLUGIN_DIR, ".uin/gui/$key.out")
            hostOut.parentFile?.mkdirs()
            val hostDone = File(hostOut.parentFile, "$key.done")
            runCatching { hostDone.delete() }
            val proot = backend == GuiBackendKind.TERMUX_PROOT
            val innerOut = if (proot) "/plugins/.uin/gui/$key.out" else hostOut.absolutePath
            val innerDone = if (proot) "/plugins/.uin/gui/$key.done" else hostDone.absolutePath
            val full = "$script > ${GuiScripts.shQuote(innerOut)} 2>&1; echo \$? > ${GuiScripts.shQuote(innerDone)}"
            if (!SharedSupervisor.ensureSupervisor(context, proot)) return@withContext null
            if (!SharedSupervisor.requestStart(key, full, 0)) return@withContext null
            val deadline = System.currentTimeMillis() + timeoutMs
            while (System.currentTimeMillis() < deadline) {
                if (hostDone.exists()) break
                delay(150)
            }
            val text = runCatching { hostOut.takeIf { it.exists() }?.readText() }.getOrNull()
            SharedSupervisor.clearBackendRecord(key)
            runCatching { hostDone.delete() }
            text
        }
    }

    private fun parseDesktopEntries(text: String): List<GuiAppEntry> {
        val entries = ArrayList<GuiAppEntry>()
        for (chunk in text.split(Regex("(?m)^@@"))) {
            if (chunk.isBlank()) continue
            val nl = chunk.indexOf('\n')
            val file = if (nl >= 0) chunk.substring(0, nl).trim() else chunk.trim()
            val body = if (nl >= 0) chunk.substring(nl + 1) else ""
            parseDesktop(file, body)?.let { entries.add(it) }
        }
        return entries.distinctBy { "${it.name}|${it.exec}" }.sortedBy { it.name.lowercase(Locale.getDefault()) }
    }

    private fun parseDesktop(file: String, text: String): GuiAppEntry? {
        var name: String? = null
        var nameZh: String? = null
        var exec: String? = null
        var comment: String? = null
        var type: String? = null
        var noDisplay = false
        var hidden = false
        var terminal = false
        var inMain = false

        for (raw in text.lineSequence()) {
            val line = raw.trim()
            if (line.startsWith("[")) {
                inMain = line == "[Desktop Entry]"
                continue
            }
            if (!inMain) continue
            val eq = line.indexOf('=')
            if (eq <= 0) continue
            val k = line.substring(0, eq)
            val v = line.substring(eq + 1)
            when {
                k == "Name" -> name = v
                k == "Name[zh_CN]" || k == "Name[zh]" -> nameZh = v
                k == "Exec" -> exec = v
                k == "Comment" -> comment = v
                k == "Type" -> type = v
                k == "NoDisplay" -> noDisplay = v.equals("true", true)
                k == "Hidden" -> hidden = v.equals("true", true)
                k == "Terminal" -> terminal = v.equals("true", true)
            }
        }

        if (type != null && type != "Application") return null
        if (noDisplay || hidden || terminal) return null
        val cleaned = cleanExec(exec ?: return null)
        if (cleaned.isEmpty()) return null

        val displayName = if (Locale.getDefault().language == "zh") {
            nameZh ?: name ?: cleaned
        } else {
            name ?: cleaned
        }
        return GuiAppEntry(displayName, cleaned, comment, file)
    }

    /** 去掉 .desktop 的字段码（%f %U 等），保留 %%。 */
    private fun cleanExec(exec: String): String {
        val marker = "\u0000"
        var s = exec.replace("%%", marker)
        s = s.replace(Regex("%[fFuUdDnNickvm]"), " ")
        s = s.replace(marker, "%")
        return s.replace(Regex("\\s+"), " ").trim()
    }

    // ==================== 中文/非 ASCII 输入 ====================

    /**
     * 通过 xdotool 把整段文本注入会话。
     *
     * RFB 的 KeyEvent 只带 keysym，x11vnc 需要把 keysym 映射回 keycode；
     * 中文这类不在键表里的码点在 Xvfb 上只能靠 xdotool 临时重映射。
     * 脚本用 base64 传文本，避免引号/空格/换行把 sh 弄坏。
     */
    fun typeText(context: Context, text: String): Boolean {
        val session = active ?: return false
        if (text.isEmpty()) return false
        val encoded = android.util.Base64.encodeToString(
            text.toByteArray(Charsets.UTF_8),
            android.util.Base64.NO_WRAP
        )
        val script = buildString {
            appendLine("export DISPLAY=:${session.display}")
            // 文本先 base64 落成变量再交给 xdotool：不依赖 `type --file` 的具体版本，
            // 也不会被文本里的引号 / 换行 / 反斜杠破坏。
            appendLine("uin_text=\$(printf %s '$encoded' | base64 -d)")
            appendLine("xdotool type --clearmodifiers --delay 12 \"\$uin_text\"")
        }
        val app = context.applicationContext
        Thread({
            try {
                when (session.backend) {
                    GuiBackendKind.BUILTIN -> {
                        val container = RootfsManager.getDefaultContainer(app)
                        val config = ProotContainerManager.getConfig(app, container)
                        val pb = ProotRuntime.newProcessBuilder(app, config, script)
                        pb.redirectErrorStream(true)
                        val p = pb.start()
                        runCatching {
                            p.inputStream.use { ins ->
                                val buf = ByteArray(4096)
                                while (ins.read(buf) >= 0) {
                                    // 丢弃输出
                                }
                            }
                        }
                        runCatching { p.waitFor() }
                    }

                    GuiBackendKind.TERMUX, GuiBackendKind.TERMUX_PROOT ->
                        SharedSupervisor.requestStart(
                            "gui-type-" + System.currentTimeMillis().toString(36),
                            script,
                            1
                        )
                }
            } catch (e: Exception) {
                Logger.w(TAG, "typeText failed: ${e.message}")
            }
        }, "gui-type").apply { isDaemon = true }.start()
        return true
    }

    // ==================== 只装组件（插件 install 动作） ====================

    /**
     * 只安装图形组件，不起 X、不建会话。
     * 成功返回 null；失败返回可读原因（日志尾或退出码）。
     */
    suspend fun preinstall(
        context: Context,
        desktop: Boolean,
        backend: GuiBackendKind? = null
    ): String? = withContext(Dispatchers.IO) {
        val kind = backend ?: backendOf(context)
        Logger.i(TAG, "preinstall requested: backend=$kind desktop=$desktop")
        runProvisionScript(
            context = context,
            kind = kind,
            script = GuiScripts.provision(kind) + "\nexit 0\n",
            startMessage = Str.get(
                when (kind) {
                    GuiBackendKind.BUILTIN -> R.string.gui_progress_builtin
                    GuiBackendKind.TERMUX -> R.string.gui_progress_termux
                    GuiBackendKind.TERMUX_PROOT -> R.string.gui_progress_termux_proot
                }
            ),
            logName = "provision",
        )
    }

    /**
     * 在容器 / 后端里跑一段安装脚本，输出逐行喂给 [progress]。
     * 成功返回 null；失败返回可读原因（日志尾或退出码）。
     */
    private suspend fun runProvisionScript(
        context: Context,
        kind: GuiBackendKind,
        script: String,
        startMessage: String,
        logName: String,
    ): String? {
        resetProgress()
        pushProgress(startMessage)
        return when (kind) {
            GuiBackendKind.BUILTIN -> {
                val container = RootfsManager.getDefaultContainer(context)
                if (!RootfsManager.isContainerReady(context, container)) {
                    return "container_not_ready"
                }
                try {
                    val config = ProotContainerManager.getConfig(context, container)
                    val log = File(context.cacheDir, "gui/$logName.log").apply {
                        parentFile?.mkdirs()
                        writeText("")
                    }
                    val pb = ProotRuntime.newProcessBuilder(context, config, script)
                    pb.redirectErrorStream(true)
                    val process = pb.start()
                    Thread({
                        runCatching {
                            process.inputStream.bufferedReader().use { reader ->
                                log.bufferedWriter().use { out ->
                                    var mirrored = 0
                                    while (true) {
                                        val line = reader.readLine() ?: break
                                        out.write(line)
                                        out.newLine()
                                        out.flush()
                                        if (mirrored < MAX_MIRRORED_LINES) {
                                            Logger.i(TAG_EXEC, "[$logName] $line")
                                            pushProgress(line)
                                            mirrored++
                                        }
                                    }
                                }
                            }
                        }
                    }, "gui-$logName-log").apply { isDaemon = true; start() }
                    val code = waitExit(process, READY_MAX_MS)
                    flushProgress()
                    Logger.i(TAG, "$logName finished: backend=builtin code=$code log=${log.name}")
                    if (code == 0) null else (readTail(log) ?: "exit_$code")
                } catch (e: Exception) {
                    Logger.e(TAG, "$logName failed: ${e.message}", e)
                    e.message ?: e.javaClass.simpleName
                }
            }

            GuiBackendKind.TERMUX, GuiBackendKind.TERMUX_PROOT -> {
                val proot = kind == GuiBackendKind.TERMUX_PROOT
                if (!SharedSupervisor.ensureSupervisor(context, proot)) {
                    Logger.e(TAG, "$logName failed: supervisor not ready (${SharedSupervisor.lastError})")
                    return (SharedSupervisor.lastError ?: "supervisor_not_ready")
                }
                val key = "gui-$logName-" + System.currentTimeMillis().toString(36)
                if (!SharedSupervisor.requestStart(key, script, 0)) {
                    return "dispatch_failed"
                }
                val deadline = System.currentTimeMillis() + READY_MAX_MS
                var offset = 0L
                var mirrored = 0
                try {
                    while (System.currentTimeMillis() < deadline) {
                        offset = mirrorBackendLog(key, offset) { line ->
                            if (mirrored < MAX_MIRRORED_LINES) {
                                Logger.i(TAG_EXEC, "[$key] $line")
                                pushProgress(line)
                                mirrored++
                            }
                        }
                        val rc = SharedSupervisor.readExitCode(key)
                        if (rc != null) {
                            flushProgress()
                            val log = SharedSupervisor.readBackendLogTail(key, MAX_LOG_TAIL)
                            Logger.i(TAG, "$logName finished: backend=$kind code=$rc tail=${log ?: "-"}")
                            return if (rc.trim() == "0") null else (log ?: "exit_$rc")
                        }
                        delay(300)
                    }
                    Logger.w(TAG, "$logName timeout: backend=$kind key=$key")
                    SharedSupervisor.requestStop(key)
                    "timeout"
                } finally {
                    SharedSupervisor.clearBackendRecord(key)
                }
            }
        }
    }

    // ==================== 完整桌面（XFCE / LXDE） ====================

    data class GuiDesktopInstallState(
        val profile: GuiDesktopProfile,
        val running: Boolean,
        val error: String? = null,
    )

    private val _desktopInstall = MutableStateFlow<GuiDesktopInstallState?>(null)
    val desktopInstall: StateFlow<GuiDesktopInstallState?> = _desktopInstall.asStateFlow()

    /**
     * 在后台安装完整桌面。安装成功后自动把该方案设为桌面模式默认；
     * 安装期间即使用户退出页面也会继续（跑在应用级 [scope] 里）。
     */
    fun installDesktop(
        context: Context,
        profile: GuiDesktopProfile,
        backend: GuiBackendKind? = null,
    ) {
        if (!profile.isFullDesktop) return
        if (_desktopInstall.value?.running == true) return
        val app = context.applicationContext
        val requestedKind = backend ?: backendOf(app)
        scope.launch {
            val kind = requestedKind
            Logger.i(TAG, "installDesktop requested: backend=$kind profile=${profile.id}")
            _desktopInstall.value = GuiDesktopInstallState(profile, running = true)
            val err = runProvisionScript(
                context = app,
                kind = kind,
                script = GuiScripts.installDesktop(kind, profile),
                startMessage = Str.get(R.string.gui_desktop_installing, profileName(profile)),
                logName = "desktop-${profile.id}",
            )
            _desktopInstall.value = GuiDesktopInstallState(profile, running = false, error = err)
            if (err == null) {
                markDesktopInstalled(app, kind, profile)
                setDesktopProfile(app, kind, profile)
                invalidateCache(kind)
                desktopCache[kind] = installedDesktops(app, kind)
            }
            Logger.i(TAG, "installDesktop finished: profile=${profile.id} ok=${err == null}")
        }
    }

    fun clearDesktopInstall() {
        _desktopInstall.value = null
    }

    fun profileName(profile: GuiDesktopProfile): String = when (profile) {
        GuiDesktopProfile.XFCE -> "XFCE"
        GuiDesktopProfile.LXDE -> "LXDE"
        GuiDesktopProfile.OPENBOX -> "Openbox"
    }

    // 桌面选择与「已安装」都按后端分开存：在内置容器装好 XFCE 后切到没装的
    // proot / Termux 本机，不会沿用另一边的选择，启动时也不会以为已经装过。
    private fun profileKey(kind: GuiBackendKind) = "$KEY_DESKTOP_PROFILE.${kind.name.lowercase()}"

    private fun installedKey(kind: GuiBackendKind) = "$KEY_DESKTOP_INSTALLED.${kind.name.lowercase()}"

    fun desktopProfile(context: Context, backend: GuiBackendKind? = null): GuiDesktopProfile {
        val kind = backend ?: backendOf(context)
        val prefs = context.getSharedPreferences(PREF_GUI, Context.MODE_PRIVATE)
        val own = prefs.getString(profileKey(kind), null)
        // 老版本只有一个全局记录，迁移时作为初始值；之后每个后端各自独立。
        val legacy = prefs.getString(KEY_DESKTOP_PROFILE, null)
        return GuiDesktopProfile.fromId(own ?: legacy)
    }

    fun setDesktopProfile(
        context: Context,
        backend: GuiBackendKind,
        profile: GuiDesktopProfile,
    ) {
        context.getSharedPreferences(PREF_GUI, Context.MODE_PRIVATE)
            .edit()
            .putString(profileKey(backend), profile.id)
            .apply()
        // 能选到完整桌面就说明它已经装好了；顺手记下来，切回 Openbox 后安装按钮也不会重现。
        if (profile.isFullDesktop) markDesktopInstalled(context, backend, profile)
    }

    /** 该后端已安装的完整桌面；Openbox 是内置的，不算在这里。 */
    fun installedDesktops(
        context: Context,
        backend: GuiBackendKind? = null,
    ): Set<GuiDesktopProfile> {
        val kind = backend ?: backendOf(context)
        val prefs = context.getSharedPreferences(PREF_GUI, Context.MODE_PRIVATE)
        val ownKey = installedKey(kind)
        val own = prefs.getStringSet(ownKey, emptySet()).orEmpty()
            .mapNotNull { GuiDesktopProfile.fromIdOrNull(it) }
            .toSet()
        if (prefs.contains(ownKey)) return own
        // 迁移：该后端还没有自己的记录时，沿用老版本的全局集合与当前方案。
        val legacy = prefs.getStringSet(KEY_DESKTOP_INSTALLED, emptySet()).orEmpty()
            .mapNotNull { GuiDesktopProfile.fromIdOrNull(it) }
            .toSet()
        val legacyCurrent = GuiDesktopProfile.fromId(prefs.getString(KEY_DESKTOP_PROFILE, null))
        return if (legacyCurrent.isFullDesktop) legacy + legacyCurrent else legacy
    }

    /**
     * 探测容器 / Termux 里实际装了哪些完整桌面，并写入该后端自己的安装集合。
     *
     * 只靠 prefs 不够：旧版本没有安装集合，用户装过 XFCE 后切回 Openbox，
     * 再打开页面就会被误判成「没装」而重新显示安装按钮。这里以真实可执行文件为准，
     * 让升级用户也能看到正确的切换项。
     */
    suspend fun refreshInstalledDesktops(
        context: Context,
        backend: GuiBackendKind? = null,
    ): Set<GuiDesktopProfile> = withContext(Dispatchers.IO) {
        val kind = backend ?: backendOf(context)
        desktopCache[kind]?.let { return@withContext it }
        val detected = runCatching { detectInstalledDesktops(context, kind) }
            .getOrElse {
                Logger.w(TAG, "detectInstalledDesktops failed: ${it.message}")
                null
            }
        // 探测成功（哪怕是空集合）就写一份后端自己的记录；探测失败则保留旧记录。
        if (detected != null) markDesktopInstalled(context, kind, detected)
        val merged = installedDesktops(context, kind)
        desktopCache[kind] = merged
        merged
    }

    private suspend fun detectInstalledDesktops(
        context: Context,
        kind: GuiBackendKind,
    ): Set<GuiDesktopProfile>? {
        if (kind == GuiBackendKind.BUILTIN) {
            // 内置容器直接看 rootfs，不必起 proot。
            val container = RootfsManager.getDefaultContainer(context)
            val root = RootfsManager.rootfsDir(context, container)
            val found = mutableSetOf<GuiDesktopProfile>()
            if (File(root, "usr/bin/startxfce4").exists()) found += GuiDesktopProfile.XFCE
            if (File(root, "usr/bin/startlxde").exists()) found += GuiDesktopProfile.LXDE
            return found
        }
        val script = """
            for uin_de in xfce4 lxde; do
              case "${'$'}uin_de" in
                xfce4) uin_cmd=startxfce4 ;;
                lxde) uin_cmd=startlxde ;;
              esac
              command -v "${'$'}uin_cmd" >/dev/null 2>&1 && echo "UIN-DE:${'$'}uin_de"
            done
            exit 0
        """.trimIndent()
        val out = captureScript(context, script, kind, timeoutMs = 15_000) ?: return null
        return out.lineSequence()
            .map { it.trim() }
            .filter { it.startsWith("UIN-DE:") }
            .mapNotNull { GuiDesktopProfile.fromIdOrNull(it.removePrefix("UIN-DE:").trim()) }
            .toSet()
    }

    private fun markDesktopInstalled(
        context: Context,
        kind: GuiBackendKind,
        profile: GuiDesktopProfile,
    ) = markDesktopInstalled(context, kind, listOf(profile))

    private fun markDesktopInstalled(
        context: Context,
        kind: GuiBackendKind,
        profiles: Collection<GuiDesktopProfile>,
    ) {
        val full = profiles.filter { it.isFullDesktop }.map { it.id }.toSet()
        val prefs = context.getSharedPreferences(PREF_GUI, Context.MODE_PRIVATE)
        val key = installedKey(kind)
        val raw = prefs.getStringSet(key, emptySet()).orEmpty().toMutableSet()
        if (full.isEmpty() && prefs.contains(key)) return
        raw.addAll(full)
        // 即使没装任何完整桌面也写空集合，标记「已探测过」，避免继续沿用全局旧记录。
        prefs.edit().putStringSet(key, raw).apply()
    }

    private fun waitExit(process: Process, timeoutMs: Long): Int {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            try {
                return process.exitValue()
            } catch (_: IllegalThreadStateException) {
                try {
                    Thread.sleep(250)
                } catch (_: InterruptedException) {
                    break
                }
            }
        }
        runCatching { process.destroy() }
        return -1
    }

    // ==================== 工具 ====================

    private fun freePort(): Int = runCatching {
        ServerSocket(0).use { it.localPort }
    }.getOrDefault(5910 + (0..59).random())

    /**
     * 等 x11vnc 端口就绪。
     *
     * @param maxMs 总上限，防止无限等下去。
     * @param idleMs 连续多久没有任何输出算卡住。首次装包时 apt 会一直有
     *               `Get:` / `Unpacking` 输出，因此慢网也不会被误杀。
     */
    private suspend fun waitForPort(
        port: Int,
        maxMs: Long,
        idleMs: Long,
        alive: () -> Boolean
    ): Boolean {
        val started = System.currentTimeMillis()
        while (true) {
            if (!alive()) return false
            val ok = runCatching {
                Socket().use { it.connect(InetSocketAddress("127.0.0.1", port), 400) }
                true
            }.getOrDefault(false)
            if (ok) return true
            val now = System.currentTimeMillis()
            if (now - started >= maxMs) return false
            if (now - lastActivityAt.get() >= idleMs) return false
            delay(250)
        }
    }

    private fun isSessionAlive(kind: GuiBackendKind, id: String): Boolean {
        if (active?.id != id) return false
        return when (kind) {
            GuiBackendKind.BUILTIN -> isProcessAlive(builtinProcess)
            GuiBackendKind.TERMUX, GuiBackendKind.TERMUX_PROOT -> {
                val key = supervisorKey ?: return false
                SharedSupervisor.readExitCode(key) == null
            }
        }
    }

    /** minSdk 23 没有 Process.isAlive()（API 26），用 exitValue 兜底。 */
    private fun isProcessAlive(process: Process?): Boolean {
        if (process == null) return false
        return try {
            process.exitValue()
            false
        } catch (_: IllegalThreadStateException) {
            true
        }
    }

    /**
     * 把 supervisor 日志里新增的内容逐行镜像到应用日志，返回新的读取偏移。
     * 只读追加部分，避免每秒把整份日志重复写一遍。
     */
    private fun mirrorBackendLog(key: String, from: Long, onLine: (String) -> Unit): Long {
        return try {
            val f = SharedSupervisor.backendLogFile(key)
            if (!f.isFile) return from
            val length = f.length()
            if (length <= from) return from
            RandomAccessFile(f, "r").use { raf ->
                raf.seek(from)
                val buf = ByteArray((length - from).coerceAtMost(256 * 1024L).toInt())
                val read = raf.read(buf)
                if (read <= 0) return from
                String(buf, 0, read, Charsets.UTF_8)
                    .split('\n')
                    .filter { it.isNotBlank() }
                    .forEach(onLine)
                from + read
            }
        } catch (_: Exception) {
            from
        }
    }

    private fun currentLogTail(): String? {
        val session = active ?: return null
        return if (session.backend == GuiBackendKind.BUILTIN) {
            readTail(logFile)
        } else {
            supervisorKey?.let { SharedSupervisor.readBackendLogTail(it, MAX_LOG_TAIL) }
        }
    }

    private fun readTail(file: File?): String? {
        if (file == null || !file.isFile || file.length() == 0L) return null
        return runCatching {
            RandomAccessFile(file, "r").use { raf ->
                val length = raf.length()
                val start = (length - MAX_LOG_TAIL).coerceAtLeast(0)
                raf.seek(start)
                val buf = ByteArray((length - start).toInt())
                raf.readFully(buf)
                String(buf, Charsets.UTF_8).trim().takeIf { it.isNotEmpty() }
            }
        }.getOrNull()
    }
}