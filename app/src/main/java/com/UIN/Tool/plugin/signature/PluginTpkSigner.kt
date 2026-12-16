// app/src/main/java/com/UIN/Tool/plugin/signature/PluginTpkSigner.kt
package com.UIN.Tool.plugin.signature

import com.android.apksig.ApkSigner
import com.UIN.Tool.log.Logger
import java.io.File

/**
 * 用 JKS/PKCS12 里的私钥给 TPK 写 JAR v1 签名。
 *
 * 复用 apksig 的 V1 实现（和 `ApkSign` 同一套库），但只开 v1、关掉 v2/v3/v4：
 * TPK 不是 APK，没有 AndroidManifest，也不该带 APK Signing Block。
 *
 * 输出先写同目录临时件，验完大小再换上去；任何一步失败都保留原包并返回 false，
 * 调用方负责删除未签名产物，避免「看起来打包成功、装的时候才发现没签名」。
 */
object PluginTpkSigner {

    private const val TAG = "PluginTpkSigner"

    fun sign(tpk: File, identity: PluginSigningKeys.Identity): Boolean {
        if (!tpk.isFile || tpk.length() == 0L) {
            Logger.e(TAG, "tpk missing: ${tpk.absolutePath}")
            return false
        }

        val temp = File(tpk.parentFile, ".${tpk.name}.signed_${System.nanoTime()}")
        return try {
            if (temp.exists()) temp.delete()

            val signerConfig = ApkSigner.SignerConfig.Builder(
                signerName(identity.alias),
                identity.privateKey,
                listOf(identity.certificate)
            ).build()

            ApkSigner.Builder(listOf(signerConfig))
                .setInputApk(tpk)
                .setOutputApk(temp)
                .setMinSdkVersion(23)
                .setV1SigningEnabled(true)
                .setV2SigningEnabled(false)
                .setV3SigningEnabled(false)
                .setV4SigningEnabled(false)
                .setAlignmentPreserved(true)
                .setCreatedBy("UIN Tool")
                .build()
                .sign()

            if (!temp.isFile || temp.length() == 0L) {
                Logger.e(TAG, "signer produced no output")
                return false
            }

            // 先验临时件，确认签名可验证后再替换原包；验不过时原包保持不动。
            val verified = PluginSignatureVerifier.verify(temp)
            if (verified.status != PluginSignatureStatus.VALID) {
                Logger.e(TAG, "signed tpk failed verification: ${verified.reason}")
                return false
            }

            if (!temp.renameTo(tpk)) {
                // 少数文件系统拒绝覆盖 rename：先让原包让位到同目录回滚件，
                // 再把签名件顶上去。不能直接 outputStream() 覆盖原包，否则拷贝中断
                // 会把原来的完整 TPK 截断成半个文件。
                val rollback = File(tpk.parentFile, ".${tpk.name}.rollback_${System.nanoTime()}")
                if (!tpk.renameTo(rollback)) {
                    Logger.e(TAG, "cannot preserve original tpk before replacement")
                    return false
                }
                if (!temp.renameTo(tpk)) {
                    if (!rollback.renameTo(tpk)) {
                        Logger.e(TAG, "cannot restore original tpk after replacement failure")
                    }
                    return false
                }
                rollback.delete()
            }

            Logger.success(TAG, "tpk signed: ${tpk.name} (${verified.fingerprint.take(16)}...)")
            true
        } catch (e: Exception) {
            Logger.e(TAG, "failed to sign tpk", e)
            false
        } finally {
            if (temp.exists()) temp.delete()
        }
    }

    private fun signerName(alias: String): String {
        val sanitized = alias.replace(Regex("[^A-Za-z0-9._-]"), "_").trim('_', '.')
        return sanitized.ifEmpty { "UIN" }
    }
}
