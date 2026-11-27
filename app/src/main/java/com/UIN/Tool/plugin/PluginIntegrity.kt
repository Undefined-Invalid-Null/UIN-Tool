package com.UIN.Tool.plugin

import com.UIN.Tool.data.local.PreferenceManager
import com.UIN.Tool.utils.SecurityUtils
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * 7.1.0 / B4 + P0-2/P0-3：插件完整性检测的进程内缓存。
 *
 * 每次进入插件列表都重新算一遍 sha256 会拖慢首屏，所以一个进程只算一次；
 * 安装、删除、刷新插件时调用 [invalidate] 让它下次重算。
 *
 * 判定口径见 [SecurityUtils.verifyPluginIntegrity]：
 * - `plugin.json`、入口文件或共享目录里的后端脚本变了 → 默认拒绝加载；
 * - 没有指纹记录 → 无法验证，同样按拒载处理。
 *
 * 7.1.0：任何文件被改都可能是篡改。加载时弹「忽略 / 卸载 / 退出」三选一，
 * 用户选择「忽略」后记录当前指纹并放行（改声明不再永久拒载）。
 */
object PluginIntegrity {

    private val cache = ConcurrentHashMap<String, SecurityUtils.IntegrityState>()

    /** 宿主实际加载的目录（私有镜像优先）。 */
    fun pluginDir(pluginId: String): File = PluginPaths.bundleDir(pluginId)

    /** 共享工作目录（后端脚本、数据）。 */
    fun sharedDir(pluginId: String): File = PluginPaths.sharedDir(pluginId)

    /** 读取（并缓存）当前状态；目录不存在时按 [SecurityUtils.IntegrityState.UNKNOWN] 处理。 */
    fun state(
        pluginId: String,
        preferenceManager: PreferenceManager
    ): SecurityUtils.IntegrityState {
        val cached = cache[pluginId]
        if (cached != null) return cached
        val computed = try {
            SecurityUtils.verifyPluginIntegrity(
                pluginId,
                pluginDir(pluginId),
                sharedDir(pluginId),
                preferenceManager
            )
        } catch (e: Exception) {
            SecurityUtils.IntegrityState.UNKNOWN
        }
        cache[pluginId] = computed
        return computed
    }

    /** 安装/升级完成后重算并写入新指纹。 */
    fun save(pluginId: String, preferenceManager: PreferenceManager) {
        SecurityUtils.savePluginIntegrity(
            pluginId,
            pluginDir(pluginId),
            sharedDir(pluginId),
            preferenceManager
        )
        cache.remove(pluginId)
    }

    fun invalidate(pluginId: String) {
        cache.remove(pluginId)
    }

    fun invalidateAll() {
        cache.clear()
    }

    /** 声明被改过：用于详情页单独提示。 */
    fun isManifestChanged(
        pluginId: String,
        preferenceManager: PreferenceManager
    ): Boolean = state(pluginId, preferenceManager) == SecurityUtils.IntegrityState.MANIFEST_CHANGED

    /** 内容被改过（含清单被改）：用于「已修改」角标。 */
    fun isModified(
        pluginId: String,
        preferenceManager: PreferenceManager
    ): Boolean {
        val state = state(pluginId, preferenceManager)
        return state == SecurityUtils.IntegrityState.MODIFIED ||
            state == SecurityUtils.IntegrityState.MANIFEST_CHANGED
    }

    /**
     * P0-2：是否阻止加载。
     *
     * 内容变化/无法验证/`plugin.json` 变化 → 阻止，除非用户在当前这份文件上
     * 点过「忽略」（已记录当前指纹）。之后再改文件，记录不再相等，重新阻止。
     */
    fun isLoadBlocked(
        pluginId: String,
        preferenceManager: PreferenceManager
    ): Boolean {
        return when (state(pluginId, preferenceManager)) {
            SecurityUtils.IntegrityState.OK -> false
            SecurityUtils.IntegrityState.MANIFEST_CHANGED,
            SecurityUtils.IntegrityState.MODIFIED,
            SecurityUtils.IntegrityState.UNKNOWN -> !isCurrentStateAccepted(pluginId, preferenceManager)
        }
    }

    /** 用户确认「忽略」：把当前指纹记成已接受。 */
    fun acceptCurrentState(pluginId: String, preferenceManager: PreferenceManager): Boolean {
        val record = try {
            SecurityUtils.currentIntegrityRecord(pluginDir(pluginId), sharedDir(pluginId))
        } catch (e: Exception) {
            null
        } ?: return false
        preferenceManager.setPluginIntegrityAccepted(pluginId, record)
        invalidate(pluginId)
        return true
    }

    fun isCurrentStateAccepted(pluginId: String, preferenceManager: PreferenceManager): Boolean {
        val accepted = preferenceManager.getPluginIntegrityAccepted(pluginId) ?: return false
        val current = try {
            SecurityUtils.currentIntegrityRecord(pluginDir(pluginId), sharedDir(pluginId))
        } catch (e: Exception) {
            null
        } ?: return false
        return accepted == current
    }

    fun clearAcceptedState(pluginId: String, preferenceManager: PreferenceManager) {
        preferenceManager.setPluginIntegrityAccepted(pluginId, null)
    }
}
