// app/src/main/java/com/UIN/Tool/plugin/signature/PluginTrustStore.kt
package com.UIN.Tool.plugin.signature

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Base64
import com.UIN.Tool.data.local.PreferenceManager
import com.UIN.Tool.log.Logger
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate

/**
 * 插件签名信任表。
 *
 * 判断顺序固定，不读取 TPK 自报的任何字段：
 * 1. 内置官方证书（`assets/plugin_signing/official/` 下的证书，可多张、可轮换）；
 * 2. 宿主 APK 的签名证书（仅 release 构建回退；debug 使用公开测试键，不参与）；
 * 3. 本机默认密钥；
 * 4. 用户导入的自定义 JKS / 公钥证书；
 * 5. 其余一律「未知签名」。
 *
 * 官方锚点动态计算，不写进信任表，因此删不掉；默认/自定义/未知条目落在
 * [PreferenceManager] 的私有键值区，可随时撤销。
 */
object PluginTrustStore {

    private const val TAG = "PluginTrustStore"

    const val CATEGORY_OFFICIAL = "official"
    const val CATEGORY_DEFAULT = "default"
    const val CATEGORY_CUSTOM = "custom"
    const val CATEGORY_UNKNOWN = "unknown"

    /**
     * 「明确以无签名包安装」的基线标记。
     *
     * 空字符串表示**没有记录**（旧版本升级 / 向导直装 / 备份恢复），
     * 不能当成「以前也没签名」而放行；[UNSIGNED_SIGNER] 才表示用户确实装过无签名包。
     */
    const val UNSIGNED_SIGNER = "unsigned"

    private const val KEY_TRUST_ENTRIES = "trust_entries"
    private const val KEY_INSTALLED_SIGNER_PREFIX = "installed_signer:"
    private const val OFFICIAL_ASSET_DIR = "plugin_signing/official"

    data class TrustEntry(
        val fingerprint: String,
        val label: String,
        val category: String,
        val trusted: Boolean,
        val addedAt: Long,
        /** 证书自身的到期时间；导入公钥证书时才有意义，未知记 0。 */
        val validTo: Long = 0L
    )

    data class OfficialCertificate(
        val label: String,
        val fingerprint: String,
        val subject: String,
        val validTo: Long
    )

    @Volatile
    private var officialCache: List<OfficialCertificate>? = null

    private fun prefs(context: Context): PreferenceManager =
        PreferenceManager(context.applicationContext)

    // ==================== 分类与信任判断 ====================

    fun category(context: Context, fingerprint: String): String {
        if (fingerprint.isEmpty()) return CATEGORY_UNKNOWN
        val normalized = fingerprint.lowercase()
        if (isOfficial(context, normalized)) return CATEGORY_OFFICIAL

        val defaultFingerprint = PluginSigningKeys.defaultFingerprint(context)
        if (defaultFingerprint.isNotEmpty() && defaultFingerprint == normalized) {
            return CATEGORY_DEFAULT
        }

        if (PluginSigningKeys.customSummaries(context).any { it.fingerprint == normalized }) {
            return CATEGORY_CUSTOM
        }

        if (entries(context).any { it.fingerprint == normalized && it.category == CATEGORY_CUSTOM }) {
            return CATEGORY_CUSTOM
        }

        return CATEGORY_UNKNOWN
    }

    fun isTrusted(context: Context, fingerprint: String): Boolean {
        if (fingerprint.isEmpty()) return false
        val normalized = fingerprint.lowercase()
        when (category(context, normalized)) {
            CATEGORY_OFFICIAL, CATEGORY_DEFAULT -> return true
            CATEGORY_CUSTOM -> {
                val entry = entries(context).firstOrNull { it.fingerprint == normalized }
                if (entry != null) return entry.trusted
                // 自定义密钥在导入时就登记过；老数据缺条目时按「导入即信任」处理。
                return PluginSigningKeys.customSummaries(context).any { it.fingerprint == normalized }
            }
            else -> return false
        }
    }

    fun isOfficial(context: Context, fingerprint: String): Boolean {
        if (fingerprint.isEmpty()) return false
        return officialCertificates(context).any { it.fingerprint == fingerprint.lowercase() }
    }

    // ==================== 官方锚点 ====================

    fun officialCertificates(context: Context): List<OfficialCertificate> {
        officialCache?.let { return it }
        synchronized(this) {
            officialCache?.let { return it }
            val result = LinkedHashMap<String, OfficialCertificate>()

            // ① 内置官方证书（可多张，支持轮换）。release 构建只内置正式证书，
            //    debug 构建合并同一份 assets，不额外信任测试密钥。
            try {
                val assets = context.applicationContext.assets
                val names = assets.list(OFFICIAL_ASSET_DIR).orEmpty()
                for (name in names) {
                    val lower = name.lowercase()
                    if (!lower.endsWith(".pem") && !lower.endsWith(".crt") &&
                        !lower.endsWith(".cer") && !lower.endsWith(".der")
                    ) {
                        continue
                    }
                    try {
                        assets.open("$OFFICIAL_ASSET_DIR/$name").use { input ->
                            parseCertificates(input.readBytes()).forEach { certificate ->
                                addOfficial(result, name, certificate)
                            }
                        }
                    } catch (e: Exception) {
                        Logger.w(TAG, "cannot read official plugin certificate: $name")
                    }
                }
            } catch (e: Exception) {
                Logger.w(TAG, "cannot list official plugin certificates")
            }

            // ② 宿主 APK 签名证书回退：**仅在它本身就是官方锚点时才生效**。
            //
            // 原来只判断「不是 debug 构建」就无条件把宿主证书加进官方集合：
            // 本地/第三方 fork 一旦用测试密钥或公开重签密钥打 release，那些密钥
            // 就会自动变成「官方插件签名者」。这里要求宿主证书指纹已经出现在
            // assets 的官方证书里；assets 缺失时官方集合保持为空（fail-closed），
            // 不会因为构建方式不同而放宽信任。
            if (!com.UIN.Tool.BuildConfig.DEBUG) {
                try {
                    val assetFingerprints = result.keys.toSet()
                    if (assetFingerprints.isEmpty()) {
                        Logger.w(TAG, "no official plugin certificate in assets, host fallback disabled")
                    }
                    hostCertificates(context).forEach { certificate ->
                        val fingerprint = PluginSignerCertificate.fingerprint(certificate)
                        if (fingerprint in assetFingerprints) {
                            addOfficial(result, "Host APK", certificate)
                        } else {
                            Logger.w(TAG, "host certificate is not an official plugin anchor: $fingerprint")
                        }
                    }
                } catch (e: Exception) {
                    Logger.w(TAG, "cannot read host APK signing certificate")
                }
            }

            val list = result.values.toList()
            officialCache = list
            return list
        }
    }

    private fun addOfficial(
        target: MutableMap<String, OfficialCertificate>,
        label: String,
        certificate: X509Certificate
    ) {
        val fingerprint = PluginSignerCertificate.fingerprint(certificate)
        target.putIfAbsent(
            fingerprint,
            OfficialCertificate(
                label = certificateCommonName(certificate.subjectX500Principal.name)
                    .ifEmpty { label },
                fingerprint = fingerprint,
                subject = certificate.subjectX500Principal.name,
                validTo = certificate.notAfter.time
            )
        )
    }

    @Suppress("DEPRECATION")
    private fun hostCertificates(context: Context): List<X509Certificate> {
        val manager = context.applicationContext.packageManager
        val packageName = context.applicationContext.packageName
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = manager.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            info.signingInfo?.apkContentsSigners.orEmpty()
        } else {
            manager.getPackageInfo(packageName, PackageManager.GET_SIGNATURES).signatures.orEmpty()
        }
        val factory = CertificateFactory.getInstance("X.509")
        return signatures.mapNotNull { signature ->
            runCatching {
                factory.generateCertificate(
                    ByteArrayInputStream(signature.toByteArray())
                ) as X509Certificate
            }.getOrNull()
        }
    }

    // ==================== 信任表读写 ====================

    fun entries(context: Context): List<TrustEntry> {
        val raw = prefs(context).getPluginSecurityValue(KEY_TRUST_ENTRIES).orEmpty()
        if (raw.isEmpty()) return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val fingerprint = item.optString("fingerprint").lowercase()
                    if (fingerprint.isEmpty()) continue
                    add(
                        TrustEntry(
                            fingerprint = fingerprint,
                            label = item.optString("label"),
                            category = item.optString("category", CATEGORY_CUSTOM),
                            trusted = item.optBoolean("trusted", true),
                            addedAt = item.optLong("addedAt"),
                            validTo = item.optLong("validTo")
                        )
                    )
                }
            }
        } catch (e: Exception) {
            Logger.e(TAG, "cannot parse plugin trust entries", e)
            emptyList()
        }
    }

    @Synchronized
    fun trust(
        context: Context,
        fingerprint: String,
        label: String,
        category: String,
        validTo: Long = 0L
    ) {
        if (fingerprint.isEmpty()) return
        val normalized = fingerprint.lowercase()
        val current = entries(context).toMutableList()
        val index = current.indexOfFirst { it.fingerprint == normalized }
        val entry = TrustEntry(
            fingerprint = normalized,
            label = label,
            category = category,
            trusted = true,
            addedAt = if (index >= 0) current[index].addedAt else System.currentTimeMillis(),
            validTo = if (validTo > 0L) validTo else if (index >= 0) current[index].validTo else 0L
        )
        if (index >= 0) current[index] = entry else current.add(entry)
        saveEntries(context, current)
    }

    @Synchronized
    fun setTrusted(
        context: Context,
        fingerprint: String,
        trusted: Boolean,
        label: String? = null
    ) {
        if (fingerprint.isEmpty()) return
        val normalized = fingerprint.lowercase()
        val current = entries(context).toMutableList()
        val index = current.indexOfFirst { it.fingerprint == normalized }
        if (index >= 0) {
            current[index] = current[index].copy(trusted = trusted)
        } else {
            current.add(
                TrustEntry(
                    fingerprint = normalized,
                    // 8.txt 第 9 条：从「已安装插件签名」直接信任时，用插件/证书名当标签，
                    // 不要只显示指纹前 16 位。
                    label = label?.takeIf { it.isNotBlank() } ?: normalized.take(16),
                    category = CATEGORY_CUSTOM,
                    trusted = trusted,
                    addedAt = System.currentTimeMillis()
                )
            )
        }
        saveEntries(context, current)
    }

    @Synchronized
    fun remove(context: Context, fingerprint: String) {
        if (fingerprint.isEmpty()) return
        val normalized = fingerprint.lowercase()
        saveEntries(context, entries(context).filterNot { it.fingerprint == normalized })
    }

    private fun saveEntries(context: Context, entries: List<TrustEntry>) {
        val array = JSONArray()
        entries.forEach { entry ->
            array.put(
                JSONObject().apply {
                    put("fingerprint", entry.fingerprint)
                    put("label", entry.label)
                    put("category", entry.category)
                    put("trusted", entry.trusted)
                    put("addedAt", entry.addedAt)
                    put("validTo", entry.validTo)
                }
            )
        }
        prefs(context).setPluginSecurityValue(
            KEY_TRUST_ENTRIES,
            if (array.length() == 0) "" else array.toString()
        )
    }

    // ==================== 已安装插件的签名指纹 ====================

    fun installedSigner(context: Context, pluginId: String): String =
        prefs(context)
            .getPluginSecurityValue(KEY_INSTALLED_SIGNER_PREFIX + pluginId)
            .orEmpty()

    fun recordInstalledSigner(context: Context, pluginId: String, fingerprint: String) {
        prefs(context).setPluginSecurityValue(
            KEY_INSTALLED_SIGNER_PREFIX + pluginId,
            fingerprint.lowercase()
        )
    }

    fun forgetInstalledSigner(context: Context, pluginId: String) {
        prefs(context).setPluginSecurityValue(KEY_INSTALLED_SIGNER_PREFIX + pluginId, null)
    }

    // ==================== 证书解析 ====================

    fun parseCertificates(bytes: ByteArray): List<X509Certificate> {
        val factory = CertificateFactory.getInstance("X.509")
        val text = runCatching { String(bytes, Charsets.UTF_8) }.getOrNull().orEmpty()
        if (text.contains("-----BEGIN CERTIFICATE-----")) {
            val pattern = Regex(
                "-----BEGIN CERTIFICATE-----([\\s\\S]*?)-----END CERTIFICATE-----"
            )
            return pattern.findAll(text).mapNotNull { match ->
                runCatching {
                    val base64 = match.groupValues[1].replace(Regex("\\s"), "")
                    val der = Base64.decode(base64, Base64.DEFAULT)
                    factory.generateCertificate(ByteArrayInputStream(der)) as X509Certificate
                }.getOrNull()
            }.toList()
        }

        return runCatching {
            factory.generateCertificates(ByteArrayInputStream(bytes))
                .mapNotNull { it as? X509Certificate }
        }.getOrDefault(emptyList())
    }
}
