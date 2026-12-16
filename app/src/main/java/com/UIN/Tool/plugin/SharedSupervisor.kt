// plugin/SharedSupervisor.kt
package com.UIN.Tool.plugin

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.UIN.Tool.R
import com.UIN.Tool.UinApplication
import com.UIN.Tool.constants.AppConstants
import com.UIN.Tool.log.Logger
import com.UIN.Tool.utils.Str
import java.io.File
import java.io.FileWriter
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * 实体 Termux 共享后端 supervisor。
 *
 * 背景：proot 容器每次 `proot-distro login` 都要重新初始化（link2symlink 索引、
 * 容器解析等），冷启动约 5s。共享方案让**一个**常驻 supervisor 在共享环境里跑
 * （proot 容器内 / Termux 本机），所有插件后端作为它的后台子进程运行，容器只
 * 初始化一次，后续插件启动只需在容器内 fork 一个子进程，省掉 proot 初始化开销。
 *
 * 通信协议（全部落在共享存储 <plugins根>/.uin/ 目录）：
 * - supervisor.sh  宿主首次写入的 supervisor 脚本，在共享环境内 `sh` 执行
 * - cmd/<key>.cmd  宿主投放的后端启动命令；supervisor 拾取后 `( sh file ) &` 后台执行
 * - pid/<key>      supervisor 记录该后端的子进程 PID
 * - stop/<key>    宿主投放的停止请求；supervisor 拾取后按 PID 递归杀进程树
 * - idle/<key>    该后端空闲回收分钟数（0 = 无限，不回收）
 * - alive          supervisor 每轮 touch，宿主据此判断 supervisor 是否存活
 * - host_alive     宿主周期 touch，supervisor 据此判断宿主进程是否存活
 * - shutdown       宿主退出时写入；supervisor 拾取后自行退出（容器随之退出）
 *
 * proot 模式启动命令：
 *   proot-distro login <container> --bind '<plugins根>:/plugins' --bind '/storage/emulated/0:/storage/emulated/0' -- sh -lc '<校验并启动 supervisor.sh>'
 * 本机模式启动命令：
 *   bash -lc '<校验并启动 supervisor.sh>'
 *
 * 两边的「校验并启动」都会把 supervisor.sh 复制到 Termux 私有 tmp，
 * 对副本做 SHA-256 比对后再执行，防止共享目录里的脚本被替换。
 *
 * 生命周期：宿主存活期间 supervisor 常驻（即使所有后端回收完）；宿主退出时写
 * shutdown + 停止写 host_alive，supervisor 在下一轮检测到后退出，容器随之关闭。
 */
object SharedSupervisor {

    private const val TAG = "SharedSupervisor"

    private const val CTRL_DIR = ".uin"
    private const val SUPERVISOR_SCRIPT = "supervisor.sh"
    private const val ALIVE_FILE = "alive"
    private const val HOST_ALIVE_FILE = "host_alive"
    private const val SHUTDOWN_FILE = "shutdown"
    private const val KEEP_ALIVE_FILE = "keep_alive"
    /** supervisor 当前运行模式：proot（Termux 的 proot-distro 容器）或 termux（Termux 本机） */
    private const val MODE_FILE = "mode"

    /**
     * S-1：命令签名密钥。
     *
     * 控制目录在共享存储上，任何有存储权限的应用都能往里写 `cmd/` 下的命令文件。只靠目录权限
     * 挡不住（FUSE 上 chmod 也未必生效），所以在应用私有目录保存一个随机密钥，拉起
     * supervisor 时通过命令行传进去；每条启动/停止命令附带 SHA-256(secret + 内容)，
     * supervisor 验签通过才执行。第三方能写文件，但拿不到密钥就伪造不了签名。
     */
    private const val SECRET_FILE = "supervisor_secret"

    /** 协议版本：旧 supervisor 不验签，升级后必须重启一次让新脚本生效。 */
    private const val PROTO_FILE = "proto"
    private const val PROTO_VERSION = "2"

    @Volatile
    private var cachedSecret: String? = null

    /** 宿主写 host_alive 的周期（毫秒），与插件管理器清理任务同节奏 */
    private const val HOST_ALIVE_INTERVAL_MS = 30_000L

    /** supervisor 存活判定阈值：alive mtime 超过该时长视为 supervisor 已死 */
    private const val SUPERVISOR_ALIVE_TIMEOUT_MS = 5_000L

    /** 宿主判定 supervisor 已死的阈值（5 分钟，减少冷启动频率） */
    private const val HOST_ALIVE_TIMEOUT_MS = 300_000L

    /** 等待 supervisor 就绪（alive 出现）的最长时间 */
    private const val SUPERVISOR_READY_TIMEOUT_MS = 20_000L

    /** 宿主进程是否已退出（退出后停止写 host_alive，让 supervisor 自退） */
    private val hostAliveHandler = Handler(Looper.getMainLooper())

    private val hostAliveTask = object : Runnable {
        override fun run() {
            touchHostAlive()
            hostAliveHandler.postDelayed(this, HOST_ALIVE_INTERVAL_MS)
        }
    }

    private var hostAliveStarted = false

    /**
     * 最近一次失败原因，**直接给 UI 用**。
     *
     * 原来失败只写日志，界面永远显示一句笼统的「启动失败」，
     * 用户看不到「Termux 权限没开 / 调度器没起来 / 命令投不进去」这种能动手的线索。
     * 每轮启动尝试开始时由调用方清空，成功路径也会清。
     */
    @Volatile
    var lastError: String? = null

    // ==================== 目录 ====================

    private fun ctrlDir(): File = File(AppConstants.PLUGIN_DIR, CTRL_DIR)

    private fun cmdDir(): File = File(ctrlDir(), "cmd")

    private fun pidDir(): File = File(ctrlDir(), "pid")

    private fun stopDir(): File = File(ctrlDir(), "stop")

    private fun rcDir(): File = File(ctrlDir(), "rc")

    private fun idleDir(): File = File(ctrlDir(), "idle")

    private fun logsDir(): File = File(ctrlDir(), "logs")

    private fun aliveFile(): File = File(ctrlDir(), ALIVE_FILE)

    private fun hostAliveFile(): File = File(ctrlDir(), HOST_ALIVE_FILE)

    private fun shutdownFile(): File = File(ctrlDir(), SHUTDOWN_FILE)

    private fun keepAliveFile(): File = File(ctrlDir(), KEEP_ALIVE_FILE)

    private fun modeFile(): File = File(ctrlDir(), MODE_FILE)

    private fun protoFile(): File = File(ctrlDir(), PROTO_FILE)

    // ==================== 命令签名（S-1） ====================

    /** 读取或生成应用私有的命令签名密钥；重启宿主后仍沿用同一把。 */
    private fun loadOrCreateSecret(context: Context): String {
        cachedSecret?.let { return it }
        synchronized(this) {
            cachedSecret?.let { return it }
            val file = File(context.filesDir, SECRET_FILE)
            val existing = try {
                if (file.isFile) file.readText().trim().takeIf { it.length >= 32 } else null
            } catch (_: Exception) {
                null
            }
            val secret = existing ?: generateSecret()
            try {
                if (existing == null) file.writeText(secret)
            } catch (e: Exception) {
                Logger.w(TAG, "failed to persist supervisor secret: ${e.message}")
            }
            cachedSecret = secret
            return secret
        }
    }

    private fun generateSecret(): String {
        val bytes = ByteArray(32)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    /** 与 supervisor.sh 的 `printf '%s' "$SECRET"; cat "$file" | sha256sum` 保持一致。 */
    private fun sign(content: String, secret: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(secret.toByteArray(Charsets.UTF_8))
        digest.update(content.toByteArray(Charsets.UTF_8))
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    /** 当前进程可用的密钥；没有 context 时退回应用上下文。 */
    /** 先写同目录临时文件再 rename，避免 supervisor 读到只写了一半的命令。 */
    private fun writeAtomic(file: File, content: String) {
        val parent = file.parentFile ?: throw java.io.IOException("command directory missing")
        if (!parent.isDirectory && !parent.mkdirs()) {
            throw java.io.IOException("cannot create command directory: $parent")
        }
        val tmp = File(parent, ".${file.name}.${java.util.UUID.randomUUID()}.tmp")
        try {
            tmp.writeText(content)
            if (!tmp.renameTo(file)) {
                val backup = File(parent, ".${file.name}.${java.util.UUID.randomUUID()}.rollback")
                val hadFile = file.exists()
                if (hadFile && !file.renameTo(backup)) {
                    throw java.io.IOException("cannot preserve existing supervisor file: ${file.name}")
                }
                if (!tmp.renameTo(file)) {
                    if (hadFile && !backup.renameTo(file)) {
                        throw java.io.IOException("cannot publish supervisor file or restore previous one; retained at ${backup.absolutePath}")
                    }
                    throw java.io.IOException("cannot publish supervisor file: ${file.name}")
                }
                if (hadFile && !backup.delete()) {
                    Logger.w(TAG, "updated ${file.name}; previous copy retained at ${backup.absolutePath}")
                }
            }
        } finally {
            if (tmp.exists()) tmp.delete()
        }
    }

    private fun commandSecret(context: Context? = null): String {
        cachedSecret?.let { return it }
        val ctx = context ?: runCatching { UinApplication.getAppContext() }.getOrNull()
        return if (ctx != null) loadOrCreateSecret(ctx) else ""
    }

    /**
     * 后端键 → 通信文件名。
     *
     * 实例键是 `<插件ID>:inst-<时间戳>-<序号>`，**冒号在共享存储上写不进去**
     * （`requestStart` 每次都 `EPERM`，supervisor 日志永远 `cmd=0`，后端自然起不来）。
     * supervisor 那侧是 `basename $f .cmd` 取键、完全不解析文件名内容，
     * 所以宿主单方面改名是安全的：两边都以**文件名**为准，pid/idle/rc 自动对齐。
     *
     * 改过名就追加一段 hash —— 两个只在非法字符上不同的键不能撞成同一个文件，
     * 否则 pid 文件互相覆盖，杀进程会杀错对象。`String.hashCode` 是规范固定的，
     * 每次进程起来算出来的值都一样，不会跨启动漂移。
     */
    private fun fileKey(key: String): String {
        val cleaned = key.map { c ->
            if (c.isLetterOrDigit() || c == '.' || c == '-' || c == '_') c else '_'
        }.joinToString("")
        return if (cleaned == key) cleaned else cleaned + "_" + Integer.toHexString(key.hashCode())
    }

    /**
     * 通信目录在**拉起 supervisor 之前**由宿主先建好，并放开给其他应用读写。
     *
     * 原来只靠 supervisor.sh 里的 `mkdir -p`：那时建出来的目录归 Termux、
     * 默认 `0700`，宿主往里写命令文件会被拒。先建 + `set*Permission(ownerOnly=false)`
     * 之后，supervisor 的 `mkdir -p` 只会命中「已存在」，不会再以它的 umask 重建。
     * 权限位在 FUSE 上由系统裁剪，失败也不影响主流程，所以一律 `runCatching`。
     */
    private fun ensureCtrlDirs() {
        val dirs = listOf(ctrlDir(), cmdDir(), pidDir(), stopDir(), rcDir(), idleDir(), File(ctrlDir(), "done"), File(ctrlDir(), "logs"))
        for (d in dirs) {
            runCatching {
                if (!d.exists()) d.mkdirs()
                d.setReadable(true, false)
                d.setWritable(true, false)
                d.setExecutable(true, false)
            }.onFailure {
                Logger.w(TAG, "ensureCtrlDirs ${d.name}: ${it.message}")
            }
        }
    }

    // ==================== supervisor 脚本 ====================

/**
     * 从 assets/supervisor/supervisor.sh 读取脚本模板，替换占位符。
     * @param root 共享环境内的 plugins 根目录（proot 内为 /plugins，本机为真实路径）
     */
    fun buildSupervisorScript(context: Context, root: String): String {
        val hostAliveTimeoutSec = HOST_ALIVE_TIMEOUT_MS / 1000
        return try {
            context.assets.open("supervisor/supervisor.sh").bufferedReader().use { it.readText() }
                .replace("%%HOST_ALIVE_TIMEOUT_SEC%%", hostAliveTimeoutSec.toString())
        } catch (e: Exception) {
            Logger.e(TAG, "failed to read supervisor.sh from assets: ${e.message}", e)
            ""
        }
    }

    /** 把 supervisor.sh 写入控制目录（幂等：内容一致则不重写）。 */
    private fun ensureScriptWritten(root: String, content: String) {
        if (content.isEmpty()) return
        try {
            val dir = ctrlDir()
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, SUPERVISOR_SCRIPT)
            if (file.exists() && file.readText() == content) return
            writeAtomic(file, content)
            Logger.d(TAG, "supervisor.sh written (root=$root)")
        } catch (e: Exception) {
            Logger.e(TAG, "failed to write supervisor.sh: ${e.message}", e)
        }
    }

    private fun sha256Hex(content: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(content.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    /**
     * S-1 收尾：共享目录里的 `supervisor.sh` 可能被第三方替换。
     *
     * 启动时不再直接 `sh supervisor.sh`，而是：
     * 1. 把它复制到 Termux 私有 tmp（其它应用写不到）；
     * 2. 对**副本**算 SHA-256，与 assets 中的内容比对；
     * 3. 校验通过后 `exec` 这份副本。
     *
     * 校验与执行的是同一个文件，避免「验完再被换」的 TOCTOU 窗口；
     * 共享目录里的原件被改只会让校验失败、启动被拒，不会执行篡改后的脚本。
     */
    private fun buildVerifiedLaunch(
        scriptPath: String,
        content: String,
        root: String,
        secret: String
    ): String {
        val expected = sha256Hex(content)
        return "S=" + shQ(scriptPath) + "; " +
            "T=\"\${TMPDIR:-/tmp}/supervisor.sh.\$\$\"; " +
            "rm -f \"\${TMPDIR:-/tmp}\"/supervisor.sh.* 2>/dev/null; " +
            "cp \"\$S\" \"\$T\" 2>/dev/null || { echo 'UIN supervisor: cannot stage script' >&2; exit 90; }; " +
            "H=\$(sha256sum \"\$T\" 2>/dev/null | awk '{print \$1}'); " +
            "if [ \"\$H\" != " + shQ(expected) + " ]; then rm -f \"\$T\"; " +
            "echo 'UIN supervisor: script integrity check failed' >&2; exit 91; fi; " +
            "exec sh \"\$T\" " + shQ(root) + " " + shQ(secret)
    }

    // ==================== 存活检测 ====================

    /** 杀掉残留的旧 supervisor 及其所有子进程（App 启动时调用）。 */
    @JvmStatic
    fun killStaleProcesses() {
        // C-22：keep_alive 开启时 supervisor/后端是「有意常驻」，不是残留进程；
        // 原先无条件 kill 等于一重启宿主就掐掉用户刚开着的常驻服务。
        if (keepAliveFile().exists() && isSupervisorAlive()) {
            Logger.i(TAG, "keep_alive active, skip killing supervisor processes")
            return
        }
        killSupervisorProcesses()
    }

    /**
     * 无条件杀掉 supervisor 进程树。
     * 模式切换（本机 ↔ proot）必须用这条：keep_alive 开着时也要能换环境。
     */
    private fun killSupervisorProcesses() {
        try {
            // B-01：原先无条件 `waitFor() + Thread.sleep(300)`，在主线程冷启动时固定卡 ≥300ms。
            // 改为：脚本回显真正命中的 PID —— 没有残留进程时零等待；
            // 命中时用轮询（kill -0，最多 6×50ms，通常首次即返回）替代固定 sleep。
            val script = "exec 2>/dev/null;" +
                "pids='';" +
                "for pat in 'supervisor.sh' 'proot.*plugins' 'sh -c export PORT' 'python3 backend/server.py'; do" +
                " m=\$(ps 2>/dev/null | grep \"\$pat\" | grep -v grep | awk '{print \$1}');" +
                " [ -n \"\$m\" ] && pids=\"\$pids \$m\";" +
                "done;" +
                "if [ -n \"\$pids\" ]; then for p in \$pids; do kill -9 \$p 2>/dev/null; done; echo \$pids; fi"
            val proc = Runtime.getRuntime().exec(arrayOf("sh", "-c", script))
            val killed = proc.inputStream.bufferedReader().readText().trim()
            // C-09：无限 waitFor 可能在子进程僵住时把调用线程挂死，给 5s 上限
            if (!proc.waitFor(5, java.util.concurrent.TimeUnit.SECONDS)) {
                proc.destroy()
                Logger.w(TAG, "killStaleProcesses script timed out")
            }
            if (killed.isNotEmpty()) {
                var attempts = 0
                while (attempts < 6 && anyPidsAlive(killed)) {
                    Thread.sleep(50)
                    attempts++
                }
            }
        } catch (e: Exception) {
            Logger.w(TAG, "killStaleProcesses failed: ${e.message}")
        }
    }

    // ==================== 运行模式（本机 / proot） ====================

    /** 当前 supervisor 模式；null 表示老版本留下的 supervisor，没有 mode 文件。 */
    private fun readSupervisorMode(): Boolean? = try {
        val f = modeFile()
        if (!f.exists()) null else f.readText().trim() == "proot"
    } catch (_: Exception) {
        null
    }

    private fun writeSupervisorMode(prootMode: Boolean) {
        try {
            val dir = ctrlDir()
            if (!dir.exists()) dir.mkdirs()
            modeFile().writeText(if (prootMode) "proot" else "termux")
        } catch (_: Exception) {
        }
    }

    /**
     * 切换 supervisor 运行模式：写 shutdown 让它自己退出，再强杀残留。
     * 单例 supervisor 同一时刻只能跑在一种环境里，GUI 里选「实体 Termux」和
     * 「Termux proot」会互相触发切换。
     */
    private fun stopSupervisorForModeSwitch() {
        try {
            shutdownFile().writeText("mode-switch")
            val deadline = System.currentTimeMillis() + 8_000
            while (System.currentTimeMillis() < deadline && isSupervisorAlive()) {
                Thread.sleep(200)
            }
            aliveFile().delete()
            killSupervisorProcesses()
            Logger.i(TAG, "supervisor stopped for mode switch")
        } catch (_: Exception) {
        }
    }

    private fun anyPidsAlive(pids: String): Boolean {
        return try {
            val proc = Runtime.getRuntime().exec(arrayOf("sh", "-c",
                "exec 2>/dev/null; for p in $pids; do kill -0 \$p 2>/dev/null && echo \$p; done"
            ))
            val out = proc.inputStream.bufferedReader().readText()
            if (!proc.waitFor(3, java.util.concurrent.TimeUnit.SECONDS)) proc.destroy()
            out.isNotBlank()
        } catch (_: Exception) {
            false
        }
    }

    /** 杀掉残留的旧 supervisor：写 shutdown 文件让其自行退出，再清 PID 残留。 */
    private fun killStaleSupervisor() {
        try {
            if (isSupervisorAlive()) return
            // 写 shutdown 文件让旧 supervisor 自行退出（它每秒检查一次）
            val shutdownFile = File(ctrlDir(), "shutdown")
            shutdownFile.writeText("stale")
            Thread.sleep(2000)
            // 清理残留的 alive 文件
            val alive = aliveFile()
            if (alive.exists()) alive.delete()
            killStaleProcesses()
        } catch (e: Exception) {
            Logger.w(TAG, "killStaleSupervisor failed: ${e.message}")
        }
    }

    fun isSupervisorAlive(): Boolean {
        return try {
            val alive = aliveFile()
            if (!alive.exists()) {
                Logger.d(TAG, "isSupervisorAlive: alive file not found")
                return false
            }
            val age = System.currentTimeMillis() - alive.lastModified()
            val recent = age <= SUPERVISOR_ALIVE_TIMEOUT_MS
            if (!recent) {
                Logger.d(TAG, "isSupervisorAlive: alive file stale, age=${age}ms, threshold=${SUPERVISOR_ALIVE_TIMEOUT_MS}ms")
            }
            recent
        } catch (e: Exception) {
            Logger.d(TAG, "isSupervisorAlive: exception=${e.message}")
            false
        }
    }

    /** supervisor 刚退出（alive 文件 mtime < 30s），Termux 会话还在，可跳过 probe */
    fun wasRecentlyAlive(): Boolean {
        return try {
            val alive = aliveFile()
            if (!alive.exists()) return false
            val age = System.currentTimeMillis() - alive.lastModified()
            age <= 30_000L
        } catch (_: Exception) {
            false
        }
    }

    // ==================== 宿主侧 host_alive ====================

    private fun touchHostAlive() {
        try {
            val dir = ctrlDir()
            if (!dir.exists()) dir.mkdirs()
            hostAliveFile().writeText(System.currentTimeMillis().toString())
        } catch (_: Exception) {
        }
    }

    /** 宿主进程存活期间周期写 host_alive（supervisor 据此判定宿主未退出）。 */
    fun startHostAliveTicker() {
        if (hostAliveStarted) return
        hostAliveStarted = true
        touchHostAlive()                          // 立即写一次，确保 supervisor 下轮检测到
        hostAliveHandler.removeCallbacks(hostAliveTask)
        hostAliveHandler.postDelayed(hostAliveTask, HOST_ALIVE_INTERVAL_MS)
        Logger.d(TAG, "host_alive ticker started")
    }

    /**
     * 宿主退出：停止写 host_alive。后台保活未开启时写 shutdown 标记让 supervisor 自退；
     * 保活开启时 supervisor 继续常驻（仅靠显式 shutdown 退出）。
     * supervisor 自身会检测 host_alive 超时并杀掉所有后端进程。
     */
    fun onHostExit() {
        hostAliveStarted = false
        hostAliveHandler.removeCallbacks(hostAliveTask)
        if (keepAliveFile().exists()) {
            Logger.i(TAG, "keep_alive on: supervisor stays alive after host exit")
            return
        }
        try {
            shutdownFile().writeText("1")
            Logger.i(TAG, "shutdown marker written")
        } catch (_: Exception) {
        }
    }

    /**
     * 后台保活开关：开启写 keep_alive 标记（supervisor 不再因宿主进程被杀而退出），
     * 关闭删除标记（恢复“宿主消失即自退”）。
     */
    fun setKeepAlive(enabled: Boolean) {
        try {
            val dir = ctrlDir()
            if (!dir.exists()) dir.mkdirs()
            val f = keepAliveFile()
            if (enabled) {
                f.writeText("1")
                Logger.i(TAG, "keep_alive marker written")
            } else {
                f.delete()
                Logger.i(TAG, "keep_alive marker removed")
            }
        } catch (_: Exception) {
        }
    }

    // ==================== 启动 / 就绪 ====================

    /**
     * 确保共享 supervisor 已运行。
     * - 若已存活（alive 新鲜）且模式一致直接返回 true；
     * - 模式不一致时先停掉旧 supervisor 再按新模式拉起；
     * - 否则通过 RUN_COMMAND 拉起，并等待就绪。
     *
     * @param prootMode true = 在 Termux 的 proot-distro 容器里，false = Termux 本机。
     *                  默认跟随全局后端配置，GUI 选后端时会显式传值。
     * 拉不起来（权限/安装问题）返回 false。
     *
     * 加锁：GUI 启动器会并行读取程序列表与探测桌面，两个线程同时进来会各自
     * 判定「supervisor 未运行」并重复拉起；串行化后第二个调用只会读到已就绪。
     */
    @Synchronized
    fun ensureSupervisor(
        context: Context,
        prootMode: Boolean = BackendConfig.isProotEnv(context)
    ): Boolean {
        val t0 = System.currentTimeMillis()
        lastError = null
        if (isSupervisorAlive()) {
            val running = readSupervisorMode()
            val protoOk = try {
                protoFile().readText().trim() == PROTO_VERSION
            } catch (_: Exception) {
                false
            }
            if ((running == null || running == prootMode) && protoOk) {
                // 老版本没有 mode 文件：按这次请求补齐，避免下一次误判成「模式不一致」
                if (running == null) writeSupervisorMode(prootMode)
                startHostAliveTicker()
                perfLog("ensureSupervisor: already alive, ${System.currentTimeMillis() - t0}ms")
                return true
            }
            if (!protoOk) {
                // 旧 supervisor 不验签，必须重启一次才会加载带签名的命令协议。
                Logger.i(TAG, "supervisor protocol mismatch, restarting to enable command signing")
            } else {
                Logger.i(TAG, "supervisor mode mismatch (running=$running want=$prootMode), restarting")
            }
            stopSupervisorForModeSwitch()
        }
        // 杀掉残留的旧 supervisor 进程（alive 文件过期但进程还在）
        killStaleSupervisor()
        val t1 = System.currentTimeMillis()
        if (!RealTermuxRuntime.isTermuxInstalled(context)) {
            val msg = Str.get(R.string.real_termux_not_installed)
            Logger.e(TAG, msg)
            lastError = msg
            return false
        }
        if (!RealTermuxRuntime.isRunCommandPermissionGranted(context)) {
            val msg = Str.get(R.string.real_termux_run_command_permission_denied)
            Logger.e(TAG, msg)
            lastError = msg
            return false
        }

        val root = if (prootMode) "/plugins" else AppConstants.PLUGIN_DIR
        val scriptContent = buildSupervisorScript(context, root)
        if (scriptContent.isEmpty()) {
            lastError = Str.get(R.string.backend_cmd_dispatch_failed, "supervisor.sh unavailable")
            return false
        }
        ensureScriptWritten(root, scriptContent)
        // S-1：命令签名密钥只通过启动命令行传给 supervisor，不落到共享存储。
        val secret = loadOrCreateSecret(context)
        val scriptPath = if (prootMode) "/plugins/.uin/$SUPERVISOR_SCRIPT"
            else "${AppConstants.PLUGIN_DIR}/.uin/$SUPERVISOR_SCRIPT"
        // 必须在 RUN_COMMAND **之前**：目录先归宿主、且放开读写，
        // supervisor 的 `mkdir -p` 才不会再以 Termux 的 umask(0700) 建一遍。
        ensureCtrlDirs()
        val t2 = System.currentTimeMillis()
        perfLog("ensureSupervisor: not alive, writing script took ${t2 - t1}ms")

        val intent = if (prootMode) {
            val container = BackendConfig.getContainer(context)
            val bind = "${AppConstants.PLUGIN_DIR}:/plugins"
            // GUI 程序要能直接打开手机上的文件；proot-distro 是否默认挂共享存储
            // 因版本而异，这里显式绑定，和内置容器的默认 bind 保持一致。
            val sharedBind = "/storage/emulated/0:/storage/emulated/0"
            val inner = buildVerifiedLaunch(scriptPath, scriptContent, root, secret)
            Logger.i(TAG, "proot mode: container=$container, binds=$bind,$sharedBind")
            RealTermuxRuntime.buildRunCommandIntent(
                commandPath = RealTermuxRuntime.PROOT_DISTRO_PATH,
                arguments = arrayOf(
                    "login", container,
                    "--bind", bind,
                    "--bind", sharedBind,
                    "--", "sh", "-lc", inner
                ),
                workDir = AppConstants.PLUGIN_DIR,
                shellName = "uin-supervisor",
                commandLabel = Str.get(R.string.start_backend_supervisor),
                background = true
            )
        } else {
            RealTermuxRuntime.buildRunCommandIntent(
                commandPath = RealTermuxRuntime.BASH_PATH,
                arguments = arrayOf("-lc", buildVerifiedLaunch(scriptPath, scriptContent, root, secret)),
                workDir = AppConstants.PLUGIN_DIR,
                shellName = "uin-supervisor",
                commandLabel = Str.get(R.string.start_backend_supervisor),
                background = true
            )
        }

        val t3 = System.currentTimeMillis()
        if (!RealTermuxRuntime.startRunCommand(context, intent)) {
            Logger.e(TAG, Str.get(R.string.real_termux_run_command_permission_denied))
            return false
        }
        writeSupervisorMode(prootMode)
        try {
            protoFile().writeText(PROTO_VERSION)
        } catch (e: Exception) {
            Logger.w(TAG, "failed to write supervisor protocol version: ${e.message}")
        }
        val t4 = System.currentTimeMillis()
        perfLog("startRunCommand: ${t4 - t3}ms")
        Logger.i(TAG, "startRunCommand sent, prootMode=$prootMode, script=${AppConstants.PLUGIN_DIR}/.uin/$SUPERVISOR_SCRIPT")

        // 等待 supervisor 就绪（alive 出现）
        val deadline = System.currentTimeMillis() + SUPERVISOR_READY_TIMEOUT_MS
        var attempts = 0
        while (System.currentTimeMillis() < deadline) {
            attempts++
            if (isSupervisorAlive()) {
                val t5 = System.currentTimeMillis()
                perfLog("supervisor alive detected after ${attempts} attempts, total: ${t5 - t0}ms")
                Logger.i(TAG, "supervisor alive detected, pid=${aliveFile().readText().trim()}")
                startHostAliveTicker()
                return true
            }
            if (attempts % 15 == 0) { // 每 3s 输出一次
                val alive = aliveFile()
                val exists = alive.exists()
                val content = if (exists) try { alive.readText().trim() } catch (_: Exception) { "err" } else { "no-file" }
                Logger.d(TAG, "waiting for supervisor: attempt=$attempts, alive=$content, elapsed=${System.currentTimeMillis() - t0}ms")
            }
            try {
                Thread.sleep(200)
            } catch (_: InterruptedException) {
                break
            }
        }
        perfLog("supervisor did not become ready in ${SUPERVISOR_READY_TIMEOUT_MS}ms (attempts=$attempts)")
        lastError = Str.get(R.string.real_termux_supervisor_not_ready)
        return false
    }

    // ==================== 后端控制 ====================

    /**
     * 投放后端启动命令。
     * @param key     后端键（插件 ID，或独立端口模式实例键）
     * @param script  后端启动命令体（含环境变量 export 与启动命令）
     * @param idleMin 空闲回收分钟数（0 = 无限不回收）
     */
    @Synchronized
    fun requestStart(key: String, script: String, idleMin: Int): Boolean {
        return try {
            ensureCtrlDirs()
            val fk = fileKey(key)
            val secret = commandSecret()
            if (secret.isEmpty()) {
                Logger.e(TAG, "command secret unavailable, refuse to dispatch start for $key")
                lastError = Str.get(R.string.backend_cmd_dispatch_failed, "secret unavailable")
                return false
            }
            // S-1：先写签名、再写命令文件，且命令用临时文件原子替换。
            // 反过来的话 supervisor 可能先看到 .cmd 而 .sig 还没落盘，把合法命令删掉。
            val cmdFile = File(cmdDir(), "$fk.cmd")
            if (cmdFile.exists() && !cmdFile.delete()) {
                throw java.io.IOException("cannot replace pending command: ${cmdFile.name}")
            }
            writeAtomic(File(idleDir(), fk), idleMin.toString())
            writeAtomic(File(cmdDir(), "$fk.sig"), sign(script, secret))
            writeAtomic(cmdFile, script)
            Logger.d(TAG, "start requested for $key (file=$fk.cmd, idle=$idleMin)")
            true
        } catch (e: Exception) {
            Logger.e(TAG, "failed to request start for $key: ${e.message}", e)
            lastError = Str.get(R.string.backend_cmd_dispatch_failed, e.message ?: e.javaClass.simpleName)
            false
        }
    }

    /** 投放后端停止请求（supervisor 按 PID 递归杀进程树）。 */
    @Synchronized
    fun requestStop(key: String) {
        try {
            ensureCtrlDirs()
            val fk = fileKey(key)
            val secret = commandSecret()
            if (secret.isEmpty()) {
                Logger.e(TAG, "command secret unavailable, refuse to dispatch stop for $key")
                return
            }
            // 同样先写签名，避免 supervisor 把还没有签名的 stop 当成伪造请求删掉。
            writeAtomic(File(stopDir(), "$fk.sig"), sign("1", secret))
            writeAtomic(File(stopDir(), fk), "1")
            Logger.d(TAG, "stop requested for $key")
        } catch (e: Exception) {
            Logger.e(TAG, "failed to request stop for $key: ${e.message}", e)
        }
    }

    /**
     * C-30：读取 supervisor 回传的后端退出码（rc/<key>.rc，由 supervisor 在进程退出/被杀时写入）。
     * 无记录返回 null。宿主据此在「端口就绪超时」时给出具体失败原因，而不只是轮询失败。
     */
    fun readExitCode(key: String): String? = try {
        val f = File(rcDir(), "${fileKey(key)}.rc")
        if (f.isFile) f.readText().substringBefore(' ').trim().takeIf { it.isNotEmpty() } else null
    } catch (_: Exception) {
        null
    }

    /** supervisor 为某个后端保存的日志文件（logs/backend_<key>.log）。 */
    fun backendLogFile(key: String): File = File(logsDir(), "backend_${fileKey(key)}.log")

    /**
     * 读取 supervisor 为某个后端保存的日志尾部（logs/backend_<key>.log）。
     *
     * 后端在 Termux/proot 里由 supervisor 后台拉起，宿主只看得到「端口没起来」；
     * 真正的失败原因（Permission denied / Exec format error / python 缺失）只在这份
     * 日志里。启动超时与引导弹窗都读它，避免用户面对一句无信息量的超时提示。
     */
    fun readBackendLogTail(key: String, maxChars: Int = 1600): String? = try {
        val f = backendLogFile(key)
        if (!f.isFile || f.length() == 0L) {
            null
        } else {
            val text = f.readText()
            val tail = if (text.length > maxChars) text.takeLast(maxChars) else text
            tail.trim().takeIf { it.isNotEmpty() }
        }
    } catch (_: Exception) {
        null
    }

    /** 直接清除某后端的 pid/idle/rc 记录（端口已死时清理残留）。 */
    fun clearBackendRecord(key: String) {
        try {
            val fk = fileKey(key)
            File(pidDir(), fk).delete()
            File(idleDir(), fk).delete()
            File(rcDir(), "$fk.rc").delete()
        } catch (_: Exception) {
        }
    }

    /** 删除全部 pid/idle/stop 残留（supervisor 重启前清理）。 */
    fun clearAllBackendRecords() {
        try {
            pidDir().listFiles()?.forEach { it.delete() }
            idleDir().listFiles()?.forEach { it.delete() }
            stopDir().listFiles()?.forEach { it.delete() }
            rcDir().listFiles()?.forEach { it.delete() }
            cmdDir().listFiles()?.forEach { it.delete() }
            File(ctrlDir(), "done").listFiles()?.forEach { it.delete() }
        } catch (_: Exception) {
        }
    }

    /**
     * 预热：宿主打开软件或后端配置变更时调用，后台拉起共享 supervisor 并保持。
     * 仅实体 Termux 模式下有效；不阻塞调用线程。
     */
    fun prewarm(context: Context) {
        if (!BackendConfig.isRealTermux(context)) return
        Thread {
            try {
                ensureSupervisor(context)
            } catch (e: Exception) {
                Logger.e(TAG, "prewarm failed: ${e.message}", e)
            }
        }.start()
    }

    private fun shQ(s: String): String = "'" + s.replace("'", "'\\''") + "'"

    /** 写性能日志到 logs/perf_<date>.log */
    private fun perfLog(msg: String) {
        try {
            val dir = File(AppConstants.LOG_DIR)
            if (!dir.exists()) dir.mkdirs()
            val date = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
            val file = File(dir, "perf_$date.log")
            val ts = SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault()).format(Date())
            FileWriter(file, true).use { it.appendLine("[$ts] $msg\n") }
        } catch (_: Exception) {
        }
    }
}
