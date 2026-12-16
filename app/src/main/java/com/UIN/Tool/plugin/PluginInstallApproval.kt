// app/src/main/java/com/UIN/Tool/plugin/PluginInstallApproval.kt
package com.UIN.Tool.plugin

import android.content.Context
import android.content.Intent
import android.os.Build
import com.UIN.Tool.log.Logger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

/**
 * 安装确认的唯一挂起点。
 *
 * [PluginManager] 在后台/仓库/管理页等多个入口被调用，不能在每个 Compose 页面各接
 * 一套弹窗。这里把「需要用户确认的安装」统一交给一个透明的
 * [PluginInstallPromptActivity]，安装协程挂起等待结果；官方与已信任签名不会走到这里。
 *
 * 多个插件可以同时安装：请求按到达顺序排队，确认页只展示队首，用户处理完一个后
 * 自动切到下一个，而不是把并发安装直接取消。
 */
object PluginInstallApproval {

    private const val TAG = "PluginInstallApproval"
    private const val TIMEOUT_MS = 10L * 60 * 1000

    enum class Decision {
        INSTALL,
        TRUST_AND_INSTALL,
        CANCEL
    }

    data class Request(
        val pluginId: String,
        val name: String,
        val versionName: String,
        val category: String,
        val fingerprint: String,
        val subject: String,
        val previousFingerprint: String,
        val signed: Boolean,
        val trusted: Boolean,
        val signerChanged: Boolean,
        /** 无签名包：只能「继续安装」或取消。 */
        val unsigned: Boolean,
        /** 同一插件、同一版本的重复请求也必须拥有独立身份。 */
        val requestId: String = UUID.randomUUID().toString()
    ) {
        val canTrust: Boolean get() = signed && !trusted
    }

    private data class Pending(
        val request: Request,
        val deferred: CompletableDeferred<Decision>
    )

    private val lock = Any()
    private val queue = ArrayDeque<Pending>()
    private val _currentFlow = MutableStateFlow<Request?>(null)

    /** 当前应展示的确认请求；确认页直接订阅它，处理完队首会自动切到下一个。 */
    val currentFlow: StateFlow<Request?> = _currentFlow.asStateFlow()

    suspend fun request(context: Context, request: Request): Decision {
        val deferred = CompletableDeferred<Decision>()
        val pending = Pending(request, deferred)
        val shouldLaunch: Boolean
        synchronized(lock) {
            queue.addLast(pending)
            shouldLaunch = queue.size == 1
            if (shouldLaunch) _currentFlow.value = request
        }

        if (shouldLaunch) {
            try {
                launchPrompt(context)
            } catch (e: Exception) {
                Logger.e(TAG, "cannot show install approval dialog", e)
                remove(pending, Decision.CANCEL)
                return Decision.CANCEL
            }
        }

        return try {
            withTimeoutOrNull(TIMEOUT_MS) { deferred.await() } ?: Decision.CANCEL
        } finally {
            // 超时或被外部取消时，请求可能还留在队首，需要从这里移除并放行下一个。
            remove(pending, Decision.CANCEL)
        }
    }

    fun complete(request: Request, decision: Decision) {
        synchronized(lock) {
            val head = queue.firstOrNull() ?: return
            // 超时、取消或连续点击后，旧页面的回调不能处理下一项安装请求。
            if (head.request.requestId != request.requestId) return
            queue.removeFirst()
            head.deferred.complete(decision)
            _currentFlow.value = queue.firstOrNull()?.request
        }
    }

    private fun remove(pending: Pending, decision: Decision) {
        synchronized(lock) {
            val wasHead = queue.firstOrNull() === pending
            if (queue.remove(pending) && wasHead) {
                pending.deferred.complete(decision)
                _currentFlow.value = queue.firstOrNull()?.request
            }
        }
    }

    private suspend fun launchPrompt(context: Context) {
        val intent = Intent(context, PluginInstallPromptActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION)
        }
        // 安装可能从 IO 线程发起；Activity 启动统一回主线程。
        withContext(Dispatchers.Main) { context.startActivity(intent) }
    }
}
