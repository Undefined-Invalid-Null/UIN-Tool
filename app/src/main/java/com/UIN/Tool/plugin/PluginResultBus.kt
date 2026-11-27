// plugin/PluginResultBus.kt
package com.UIN.Tool.plugin

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import com.UIN.Tool.log.Logger
import java.util.concurrent.CopyOnWriteArrayList

/**
 * 插件回执的进程内投递通道。
 *
 * 为什么不用 `startActivityForResult`：`PluginHostActivity` 在清单里声明了
 * `documentLaunchMode="always"`（等价于 `NEW_DOCUMENT | MULTIPLE_TASK`），每次启动都会
 * 新开一个任务。**跨任务无法返回结果**，系统会立刻给调用方回 `RESULT_CANCELED`。
 *
 * 但插件与文件管理器在同一个进程里，所以直接内存投递：调用方启动插件时生成一个
 * `token`，插件退出时宿主把回执连同同一个 `token` 发布出来，文件管理器按 `token` 认领。
 *
 * - token 为空（直接打开插件、不是从文件管理器进来）→ 不发布，谁也不会收到；
 * - 监听器在文件页组合期间注册，Acitivity 暂停不会注销，所以插件返回时一定能收到；
 * - 没有监听器时回执直接丢弃 —— 除了「刷新 + 定位 + 提示」没有别的副作用。
 */
object PluginResultBus {

    private const val TAG = "PluginResultBus"

    private val mainHandler = Handler(Looper.getMainLooper())
    private val listeners = CopyOnWriteArrayList<(String, Bundle) -> Unit>()

    /** 文件页注册回执监听（主线程调用）。 */
    fun addListener(listener: (String, Bundle) -> Unit) {
        listeners.addIfAbsent(listener)
    }

    /** 文件页离场时注销。 */
    fun removeListener(listener: (String, Bundle) -> Unit) {
        listeners.remove(listener)
    }

    /** 插件会话结束时发布回执；`token` 为空表示没人等这份结果，直接丢弃。 */
    fun publish(token: String?, result: Bundle) {
        if (token.isNullOrEmpty()) {
            Logger.d(TAG, "no token, plugin result dropped (opened directly)")
            return
        }
        val payload = Bundle(result)
        // finish()/onDestroy() 本来就在主线程，这里再切一次只为防御异常调用路径
        if (Looper.myLooper() == Looper.getMainLooper()) {
            dispatch(token, payload)
        } else {
            mainHandler.post { dispatch(token, payload) }
        }
    }

    private fun dispatch(token: String, payload: Bundle) {
        if (listeners.isEmpty()) {
            Logger.d(TAG, "no listener, plugin result dropped: token=$token")
            return
        }
        listeners.forEach { listener ->
            try {
                listener(token, Bundle(payload))
            } catch (e: Exception) {
                Logger.w(TAG, "plugin result listener failed: ${e.message}")
            }
        }
    }
}
