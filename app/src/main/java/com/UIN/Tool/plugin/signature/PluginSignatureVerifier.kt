// app/src/main/java/com/UIN/Tool/plugin/signature/PluginSignatureVerifier.kt
package com.UIN.Tool.plugin.signature

import java.io.File
import java.io.InputStream
import java.security.cert.Certificate
import java.security.cert.X509Certificate
import java.util.jar.JarEntry
import java.util.jar.JarFile
import java.util.zip.ZipFile

/**
 * TPK 的 JAR v1（jarsigner 风格）验签器。
 *
 * 只认 `META-INF/MANIFEST.MF` 加 `.SF` 与 `.RSA`、`.EC`、`.DSA` 这一套，不碰 APK 的
 * v2/v3 签名块。TPK 是普通 ZIP，v1 是唯一能覆盖「插件目录里任意文件」且能被
 * 所有 Android 版本验签的方案。
 *
 * 除了 `JarFile(file, true)` 自带的逐条摘要校验，这里额外补四道检查，因为
 * JAR v1 本身只保证「已登记条目的内容没变」：
 * 1. 不能有重复文件名；
 * 2. 不能有未签名的业务条目（攻击者塞进来的新文件）；
 * 3. `MANIFEST.MF` 登记的文件必须真的存在；
 * 4. `META-INF/` 里只允许标准签名文件（不加载来源不明的元数据）。
 *
 * 验签通过不代表可信 —— 证书指纹交给 [PluginTrustStore] 查表。
 */
object PluginSignatureVerifier {

    private const val META_INF = "META-INF/"
    private const val MANIFEST = "META-INF/MANIFEST.MF"

    /** 验签阶段也要有资源上限：TPK 来自外部，压缩炸弹不能等到解压时才拦。 */
    private const val MAX_ENTRY_COUNT = 50_000
    private const val MAX_UNCOMPRESSED_BYTES = 512L * 1024 * 1024

    fun verify(tpk: File): PluginSignatureResult {
        if (!tpk.isFile || tpk.length() == 0L) {
            return invalid("package is not a readable file")
        }

        return try {
            val names = readEntryNames(tpk)
            if (names.isEmpty()) return invalid("package contains no entries")

            val duplicates = names.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
            if (duplicates.isNotEmpty()) {
                return invalid("duplicate entries: ${duplicates.take(5).joinToString()}")
            }

            val hasSignatureFile = names.any { isSignatureFile(it) }
            val hasSignatureBlock = names.any { isSignatureBlock(it) }
            if (!hasSignatureFile && !hasSignatureBlock) {
                return PluginSignatureResult(
                    status = PluginSignatureStatus.UNSIGNED,
                    reason = "no META-INF signature files"
                )
            }
            if (!hasSignatureFile || !hasSignatureBlock) {
                return invalid("incomplete JAR signature (missing .SF or signature block)")
            }

            val unexpectedMeta = names.firstOrNull { name ->
                name.startsWith(META_INF) &&
                    !name.endsWith("/") &&
                    name != MANIFEST &&
                    !isSignatureFile(name) &&
                    !isSignatureBlock(name) &&
                    !isLegacySignatureFile(name)
            }
            if (unexpectedMeta != null) {
                return invalid("unexpected META-INF entry: $unexpectedMeta")
            }

            verifyWithJarFile(tpk)
        } catch (e: SecurityException) {
            invalid("signature verification failed: ${e.message}")
        } catch (e: Exception) {
            invalid("cannot verify package: ${e.message}")
        }
    }

    private fun verifyWithJarFile(tpk: File): PluginSignatureResult {
        JarFile(tpk, true).use { jar ->
            val manifest = jar.getManifest()
                ?: return invalid("signed package has no MANIFEST.MF")

            // 清单里登记过的文件必须真的存在；否则是「签名后被删条目」。
            for (name in manifest.entries.keys) {
                if (name.startsWith(META_INF)) continue
                val entry = jar.getJarEntry(name)
                    ?: return invalid("signed entry is missing: $name")
                if (entry.isDirectory) return invalid("signed entry is a directory: $name")
            }

            var signerCertificate: Certificate? = null
            var fileCount = 0
            var totalBytes = 0L

            val entries = jar.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                if (entry.isDirectory || entry.name.startsWith(META_INF)) continue

                // 业务条目必须出现在清单里，否则就是「签名后塞进来的文件」。
                if (!manifest.entries.containsKey(entry.name)) {
                    return invalid("unsigned entry: ${entry.name}")
                }

                if (fileCount >= MAX_ENTRY_COUNT) {
                    return invalid("too many entries: more than $MAX_ENTRY_COUNT")
                }
                val read = readFully(jar, entry, MAX_UNCOMPRESSED_BYTES - totalBytes)
                if (read < 0) {
                    return invalid("uncompressed size exceeds ${MAX_UNCOMPRESSED_BYTES / (1024 * 1024)} MiB")
                }
                totalBytes += read
                val certificates = entry.certificates
                if (certificates.isNullOrEmpty()) {
                    return invalid("entry has no signer certificate: ${entry.name}")
                }

                val certificate = certificates[0]
                val fingerprint = PluginSignerCertificate.fingerprint(certificate)
                val previous = signerCertificate
                if (previous == null) {
                    signerCertificate = certificate
                } else if (PluginSignerCertificate.fingerprint(previous) != fingerprint) {
                    return invalid("entries are signed by different certificates")
                }
                fileCount++
            }

            if (signerCertificate == null || fileCount == 0) {
                return invalid("signed package contains no signable entries")
            }

            val described = PluginSignerCertificate.describe(signerCertificate)
            val x509 = signerCertificate as? X509Certificate
            return described.copy(
                status = PluginSignatureStatus.VALID,
                subject = x509?.subjectX500Principal?.name ?: described.subject,
                issuer = x509?.issuerX500Principal?.name ?: described.issuer,
                validFrom = x509?.notBefore?.time ?: described.validFrom,
                validTo = x509?.notAfter?.time ?: described.validTo
            )
        }
    }

    private fun readEntryNames(tpk: File): List<String> {
        val names = ArrayList<String>()
        ZipFile(tpk).use { zip ->
            val entries = zip.entries()
            while (entries.hasMoreElements()) {
                if (names.size >= MAX_ENTRY_COUNT) {
                    throw IllegalArgumentException("too many ZIP entries: more than $MAX_ENTRY_COUNT")
                }
                names.add(entries.nextElement().name)
            }
        }
        return names
    }

    /** @return 读取的字节数；超过 [remaining] 时返回 -1（调用方直接判无效）。 */
    private fun readFully(jar: JarFile, entry: JarEntry, remaining: Long): Long {
        jar.getInputStream(entry).use { input -> return drain(input, remaining) }
    }

    private fun drain(input: InputStream, remaining: Long): Long {
        val buffer = ByteArray(16 * 1024)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > remaining) return -1
            // 读完即可：JarFile 在 read 过程中做摘要比对，异常会直接抛出。
        }
        return total
    }

    private fun isSignatureFile(name: String): Boolean =
        name.startsWith(META_INF) && name.uppercase().endsWith(".SF")

    private fun isSignatureBlock(name: String): Boolean {
        if (!name.startsWith(META_INF)) return false
        val upper = name.uppercase()
        return upper.endsWith(".RSA") || upper.endsWith(".DSA") || upper.endsWith(".EC")
    }

    /**
     * JAR 规范里还有 `META-INF/SIG-*` 这种「签名文件与块同前缀」的老式命名。
     * 只放行这一种额外形态，其它 META-INF 内容一律拒绝。
     */
    private fun isLegacySignatureFile(name: String): Boolean {
        if (!name.startsWith(META_INF)) return false
        val file = name.removePrefix(META_INF)
        return file.startsWith("SIG-", ignoreCase = true)
    }

    private fun invalid(reason: String): PluginSignatureResult =
        PluginSignatureResult(status = PluginSignatureStatus.INVALID, reason = reason)
}
