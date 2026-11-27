// app/src/main/java/com/UIN/Tool/plugin/signature/PluginSignature.kt
package com.UIN.Tool.plugin.signature

import java.security.MessageDigest
import java.security.cert.Certificate
import java.security.cert.X509Certificate
import com.UIN.Tool.R
import com.UIN.Tool.utils.Str

/**
 * 7.1.0：TPK 的签名结论。
 *
 * 只回答「这个包有没有可验证的 JAR v1 签名」；「这个签名是谁、可不可信」由
 * [PluginTrustStore] 按证书指纹查表决定 —— 包里的任何自报字段都不参与判断。
 */
enum class PluginSignatureStatus {
    /** 包里没有 META-INF 下的 .SF 与 .RSA、.EC、.DSA，不是签名包。 */
    UNSIGNED,

    /** 签名完整、所有业务条目都受同一张证书保护。 */
    VALID,

    /** 有签名文件但验签失败、条目缺失/重复/未签名、或 META-INF 结构不合法。 */
    INVALID
}

/** 一次验签的完整结果。失败原因只用于日志与提示，不参与信任判断。 */
data class PluginSignatureResult(
    val status: PluginSignatureStatus,
    val fingerprint: String = "",
    val subject: String = "",
    val issuer: String = "",
    val validFrom: Long = 0L,
    val validTo: Long = 0L,
    val reason: String = ""
) {
    val isSigned: Boolean get() = status == PluginSignatureStatus.VALID
}

/** 证书 / 字节串的 SHA-256 指纹工具。统一小写十六进制，避免大小写比较出错。 */
object PluginSignerCertificate {

    fun sha256(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        val out = StringBuilder(digest.size * 2)
        for (b in digest) {
            val value = b.toInt() and 0xFF
            out.append(HEX[value ushr 4])
            out.append(HEX[value and 0x0F])
        }
        return out.toString()
    }

    fun fingerprint(certificate: Certificate): String = sha256(certificate.encoded)

    fun describe(certificate: Certificate): PluginSignatureResult {
        val x509 = certificate as? X509Certificate
        return PluginSignatureResult(
            status = PluginSignatureStatus.VALID,
            fingerprint = fingerprint(certificate),
            subject = x509?.subjectX500Principal?.name ?: "",
            issuer = x509?.issuerX500Principal?.name ?: "",
            validFrom = x509?.notBefore?.time ?: 0L,
            validTo = x509?.notAfter?.time ?: 0L
        )
    }

    private val HEX = "0123456789abcdef".toCharArray()
}

/** 把 SHA-256 指纹格式化成 `AA:BB:...`，只用于界面展示。 */
fun formatFingerprint(fingerprint: String): String {
    if (fingerprint.isEmpty()) return ""
    return fingerprint.chunked(2).joinToString(":").uppercase()
}

/** 取证书主题里的 CN；取不到就返回完整 DN 或空串。 */
fun certificateCommonName(subject: String): String {
    if (subject.isEmpty()) return ""
    val match = Regex("(?:^|,)\\s*CN=([^,]+)", RegexOption.IGNORE_CASE).find(subject)
    return match?.groupValues?.getOrNull(1)?.trim().orEmpty()
}

/** 签名分类的界面文案。官方 / 默认 / 自定义 / 未知。 */
fun signerCategoryLabel(category: String): String = when (category) {
    PluginTrustStore.CATEGORY_OFFICIAL -> Str.get(R.string.plugin_signer_official)
    PluginTrustStore.CATEGORY_DEFAULT -> Str.get(R.string.plugin_signer_default)
    PluginTrustStore.CATEGORY_CUSTOM -> Str.get(R.string.plugin_signer_custom)
    else -> Str.get(R.string.plugin_signer_unknown)
}
