// plugin/PluginSession.kt
package com.UIN.Tool.plugin

import android.os.Bundle
import android.os.Environment
import com.UIN.Tool.log.Logger
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 一次插件会话的回执状态（Web 与原生共用）。
 *
 * 插件只说「我做完了」，宿主自己决定刷新哪里、定位哪里、提示什么：
 *
 * ```js
 * UINPlugin.finish({ refresh: true, focus: "/storage/emulated/0/Download/a.txt", message: "已导出" });
 * ```
 *
 * ```java
 * Bundle r = new Bundle();
 * r.putString("focus", "/storage/emulated/0/Download/a.txt");
 * ((PluginContext) context).finish(r);
 * ```
 *
 * 约束：
 * - [finish] **只生效一次**，后续调用直接忽略 —— 防止插件循环调用把列表刷成幻灯片；
 * - `focus` 必须存在、可读、落在共享存储根目录内，否则**静默丢弃**；它只用于滚动/高亮，
 *   宿主绝不会因为回执去打开或执行任何东西；
 * - `message` 只当纯文本：过滤控制字符与双向文本覆盖符，限长 200 字；
 * - 插件不调 [finish] 也有兜底：[buildResult] 永远返回一份 `refresh = true` 的回执。
 */
class PluginSession(private val pluginId: String) {

    companion object {
        private const val TAG = "PluginSession"

        /** 回执 Bundle 的键，宿主与插件两侧共用 */
        const val KEY_REFRESH = "refresh"
        const val KEY_FOCUS = "focus"
        const val KEY_MESSAGE = "message"

        /**
         * 宿主内部标记：这份回执是插件**主动**调 [finish] 产生的，
         * 而不是「插件没调 finish、退出时宿主兜底刷新」。
         *
         * 10.txt 第 3 条：插件只发了空回执（既无 focus 也无 message）时，
         * 文件页也要给一句「插件已完成」—— 否则用户点了「发送回执」却什么反馈都没有。
         * 兜底回执不带这个键，所以单纯退出插件不会被多余提示打扰。
         */
        const val KEY_EXPLICIT = "explicit"

        /** `focus` 路径长度上限：正常文件路径远低于此值，超长一律视为伪造/异常 */
        private const val MAX_FOCUS_LENGTH = 4096

        /** `message` 长度上限（字符） */
        private const val MAX_MESSAGE_LENGTH = 200
    }

    private val consumed = AtomicBoolean(false)

    @Volatile
    private var payload: Bundle? = null

    /**
     * 10.txt 第 3 条：插件一调 `finish()` 就通知宿主，而不是等 Activity 真正退出。
     *
     * 「只发送回执」按钮以前只是把结果存进本对象，宿主直到关闭插件才发布回执 ——
     * 用户看到的就只有「点了没反应」。现在由 [PluginHostActivity] 绑定这个回调，
     * 收到即刷新/定位/提示；Activity 退出时 `deliverPluginResult` 的幂等保护会兜住。
     */
    @Volatile
    var onFinish: (() -> Unit)? = null

    /** 插件是否主动调用过 finish */
    @Volatile
    var finished: Boolean = false
        private set

    /**
     * 接收一次插件回执。只有第一次生效。
     *
     * @param input 插件给的原始参数；null / 空 Bundle 等价于「刷新一次」
     */
    fun finish(input: Bundle?) {
        if (!consumed.compareAndSet(false, true)) {
            Logger.w(TAG, "finish ignored (already consumed): $pluginId")
            return
        }
        payload = sanitize(input)
        finished = true
        Logger.d(TAG, "finish accepted: $pluginId payload=$payload")
        // 10.txt 第 3 条：立即交付一次回执（宿主侧有 resultDelivered 幂等保护）。
        onFinish?.invoke()
    }

    /**
     * 供宿主交付给文件管理器。**永远非空** —— 插件没调 finish 时返回
     * `{ refresh: true }`，这样「返回即刷新」不依赖插件配合。
     */
    fun buildResult(): Bundle {
        val p = payload
        return if (p != null) Bundle(p) else Bundle().apply {
            putBoolean(KEY_REFRESH, true)
        }
    }

    private fun sanitize(input: Bundle?): Bundle {
        val out = Bundle()
        try {
            out.putBoolean(KEY_REFRESH, input?.getBoolean(KEY_REFRESH, true) ?: true)
            // 主动回执：即使插件只给了空 Bundle，也留下可辨识的标记。
            out.putBoolean(KEY_EXPLICIT, true)
            sanitizeFocus(input?.getString(KEY_FOCUS))?.let { out.putString(KEY_FOCUS, it) }
            sanitizeMessage(input?.getString(KEY_MESSAGE))?.let { out.putString(KEY_MESSAGE, it) }
        } catch (e: Exception) {
            // 类型不对（例如 focus 传了 boolean）时只保留默认行为：刷新
            Logger.w(TAG, "finish payload malformed, fallback to refresh: ${e.message}")
            return Bundle().apply {
                putBoolean(KEY_REFRESH, true)
                putBoolean(KEY_EXPLICIT, true)
            }
        }
        return out
    }

    /**
     * `focus` 校验：存在、可读、在共享存储内、长度合理。
     *
     * 不校验「插件有没有资格给这个路径」—— 插件本来就有全盘权限，拦不住也没意义；
     * 这里只为「不吓到用户」：宿主不会把一个不存在的路径滚进视野。
     */
    private fun sanitizeFocus(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        if (raw.length > MAX_FOCUS_LENGTH) {
            Logger.w(TAG, "focus dropped (too long): ${raw.length}")
            return null
        }
        return try {
            val root = Environment.getExternalStorageDirectory().canonicalFile
            val target = File(raw).canonicalFile
            val rootPath = root.path.trimEnd(File.separatorChar)
            val inside = target.path == rootPath ||
                target.path.startsWith(rootPath + File.separator)
            when {
                !inside -> {
                    Logger.w(TAG, "focus dropped (outside shared storage): ${target.path}")
                    null
                }
                !target.exists() -> {
                    Logger.w(TAG, "focus dropped (missing): ${target.path}")
                    null
                }
                !target.canRead() -> {
                    Logger.w(TAG, "focus dropped (unreadable): ${target.path}")
                    null
                }
                else -> target.absolutePath
            }
        } catch (e: Exception) {
            Logger.w(TAG, "focus dropped (resolve failed): ${e.message}")
            null
        }
    }

    /**
     * `message` 只当纯文本：去掉控制字符、行分隔符与双向文本覆盖符，压掉空白，限长。
     *
     * U+202A–U+202E / U+2066–U+2069 / U+200E–U+200F 能把后面整段文字的方向翻掉，
     * 让「已导出」看起来像别的东西 —— 一律剥掉，不做任何差异化提示。
     */
    private fun sanitizeMessage(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val sb = StringBuilder(minOf(raw.length, MAX_MESSAGE_LENGTH))
        for (ch in raw) {
            if (sb.length >= MAX_MESSAGE_LENGTH) break
            when {
                ch == '\n' || ch == '\r' || ch == '\t' -> sb.append(' ')
                ch.isISOControl() -> Unit
                ch in '\u202A'..'\u202E' -> Unit
                ch in '\u2066'..'\u2069' -> Unit
                ch == '\u200E' || ch == '\u200F' -> Unit
                else -> sb.append(ch)
            }
        }
        val text = sb.toString().replace(Regex("\\s+"), " ").trim()
        return text.ifEmpty { null }
    }
}
