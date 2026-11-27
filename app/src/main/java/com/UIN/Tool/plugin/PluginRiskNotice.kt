package com.UIN.Tool.plugin

import android.content.Context
import com.UIN.Tool.BuildConfig
import com.UIN.Tool.domain.model.PluginInfo
import com.UIN.Tool.plugin.signature.PluginTrustStore

/**
 * 7.1.0 / B5：风险提示三次触发的判定与「已读」记录。
 *
 * 三层共用同一套文案（见 [com.UIN.Tool.ui.components.RiskNoticeDialog]），
 * 这里只负责「什么时候该弹」：
 * - 开屏：首次启动 + 大版本升级后首次（按主版本号重置一次）；
 * - 安装：装非官方插件时（同一插件同一版本只提示一次）；
 * - 首次运行：打开非官方且带后端的插件时（同一插件只提示一次）。
 */
object PluginRiskNotice {

    private const val PREF_NAME = "plugin_risk_notice"
    private const val KEY_ONBOARDING_MAJOR = "onboarding_major"
    private const val KEY_INSTALL = "install:"
    private const val KEY_FIRST_RUN = "run:"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    /** 当前主版本，例如 7.1.0 → "7"。 */
    fun currentMajor(): String = BuildConfig.VERSION_NAME.substringBefore('.')

    // ==================== 开屏 ====================

    fun shouldShowOnboarding(context: Context): Boolean =
        prefs(context).getString(KEY_ONBOARDING_MAJOR, "") != currentMajor()

    fun markOnboardingSeen(context: Context) {
        prefs(context).edit().putString(KEY_ONBOARDING_MAJOR, currentMajor()).apply()
    }

    // ==================== 安装 ====================

    fun needsInstallWarning(context: Context, plugin: PluginInfo): Boolean {
        if (isOfficialPlugin(context, plugin)) return false
        val key = KEY_INSTALL + plugin.pluginId + ":" + plugin.version
        return !prefs(context).getBoolean(key, false)
    }

    fun markInstallSeen(context: Context, plugin: PluginInfo) {
        val key = KEY_INSTALL + plugin.pluginId + ":" + plugin.version
        prefs(context).edit().putBoolean(key, true).apply()
    }

    // ==================== 首次运行 ====================

    fun needsFirstRunWarning(context: Context, plugin: PluginInfo): Boolean {
        if (!plugin.hasBackend()) return false
        if (isOfficialPlugin(context, plugin)) return false
        return !prefs(context).getBoolean(KEY_FIRST_RUN + plugin.pluginId, false)
    }

    fun markFirstRunSeen(context: Context, pluginId: String) {
        prefs(context).edit().putBoolean(KEY_FIRST_RUN + pluginId, true).apply()
    }

    /** 已安装插件当前的签名分类；没有记录或无法解析时返回 unknown。 */
    fun installedSignerCategory(context: Context, pluginId: String): String {
        val signer = PluginTrustStore.installedSigner(context, pluginId)
        return if (signer.isEmpty()) {
            PluginTrustStore.CATEGORY_UNKNOWN
        } else {
            PluginTrustStore.category(context, signer)
        }
    }

    /**
     * 是否算「官方插件」。
     *
     * 唯一依据是**已安装包的签名证书**是否命中官方锚点。
     * 不读取 `sourceId`、仓库 `trustLevel` 或包内自报字段 —— 这些都能被伪造，
     * 只有验签结果能证明插件确实由官方密钥签出。
     */
    private fun isOfficialPlugin(context: Context, plugin: PluginInfo): Boolean =
        installedSignerCategory(context, plugin.pluginId) == PluginTrustStore.CATEGORY_OFFICIAL
}
