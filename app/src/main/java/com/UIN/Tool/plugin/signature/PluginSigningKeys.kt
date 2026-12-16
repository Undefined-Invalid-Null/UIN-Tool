// app/src/main/java/com/UIN/Tool/plugin/signature/PluginSigningKeys.kt
package com.UIN.Tool.plugin.signature

import android.content.Context
import android.net.Uri
import com.UIN.Tool.core.crypto.BcProvider
import com.UIN.Tool.core.crypto.JksEntry
import com.UIN.Tool.core.crypto.JksKeyStore
import com.UIN.Tool.core.crypto.JksOutputEntry
import com.UIN.Tool.data.local.PreferenceManager
import com.UIN.Tool.log.Logger
import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.asn1.x509.BasicConstraints
import org.bouncycastle.asn1.x509.Extension
import org.bouncycastle.asn1.x509.KeyUsage
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.OutputStream
import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.cert.Certificate
import java.security.cert.X509Certificate
import java.util.Date
import java.util.UUID

/**
 * 插件签名密钥管理。
 *
 * ## 两种模式
 * - **默认**：首次需要时随机生成 RSA 2048 密钥 + 自签名证书，写成应用私有目录里的
 *   JKS，口令也随机生成并保存在同一应用的私有配置里。此后每次打包都复用这一把，
 *   所以同一台设备上打出的插件签名身份稳定。
 * - **自定义**：用户选择 `.jks` / `.p12`，输入口令与别名，文件复制到应用私有目录，
 *   之后打包复用。选择自定义密钥本身即视为用户信任该签名。
 *
 * ## 边界
 * 默认密钥只存在本机。换设备或清除应用数据后，旧 TPK 会变成「未知签名」；要迁移
 * 签名身份，请用「导出 JKS」把默认密钥导出，再到新设备用「自定义」导入。
 *
 * 口令只写入本应用的私有 SharedPreferences，不进入 TPK、不上传。私钥不会离开设备。
 */
object PluginSigningKeys {

    private const val TAG = "PluginSigningKeys"

    const val DEFAULT_ID = "default"
    private const val DEFAULT_ALIAS = "uin-default"
    private const val DIRECTORY = "plugin_signing"
    private const val DEFAULT_FILE = "default.jks"

    private const val KEY_DEFAULT_PASSWORD = "signing_default_password"
    private const val KEY_DEFAULT_FINGERPRINT = "signing_default_fingerprint"
    private const val KEY_DEFAULT_SUBJECT = "signing_default_subject"
    private const val KEY_DEFAULT_CREATED = "signing_default_created"
    private const val KEY_CUSTOM_KEYS = "signing_custom_keys"

    data class KeySummary(
        val id: String,
        val label: String,
        val alias: String,
        val fingerprint: String,
        val subject: String,
        val createdAt: Long,
        val isDefault: Boolean
    )

    data class Identity(
        val id: String,
        val label: String,
        val alias: String,
        val privateKey: PrivateKey,
        val certificate: X509Certificate,
        val fingerprint: String
    )

    private fun prefs(context: Context): PreferenceManager =
        PreferenceManager(context.applicationContext)

    private fun privateDir(context: Context): File =
        File(context.applicationContext.filesDir, DIRECTORY).apply { mkdirs() }

    private fun defaultFile(context: Context): File = File(privateDir(context), DEFAULT_FILE)

    // ==================== 默认密钥 ====================

    fun defaultSummary(context: Context): KeySummary? {
        val manager = prefs(context)
        val fingerprint = manager.getPluginSecurityValue(KEY_DEFAULT_FINGERPRINT).orEmpty().lowercase()
        if (fingerprint.isEmpty() || !defaultFile(context).isFile) return null
        return KeySummary(
            id = DEFAULT_ID,
            label = certificateCommonName(manager.getPluginSecurityValue(KEY_DEFAULT_SUBJECT).orEmpty())
                .ifEmpty { "UIN Tool Local Signing" },
            alias = DEFAULT_ALIAS,
            fingerprint = fingerprint,
            subject = manager.getPluginSecurityValue(KEY_DEFAULT_SUBJECT).orEmpty(),
            createdAt = manager.getPluginSecurityValue(KEY_DEFAULT_CREATED)?.toLongOrNull() ?: 0L,
            isDefault = true
        )
    }

    /**
     * 确保默认密钥存在；已存在则直接复用。生成失败返回 null，调用方应阻止打包，
     * 而不是悄悄产出未签名 TPK。
     */
    @Synchronized
    fun ensureDefault(context: Context): KeySummary? {
        defaultSummary(context)?.let { return it }
        return try {
            generateDefault(context)
        } catch (e: Exception) {
            Logger.e(TAG, "failed to generate default signing key", e)
            null
        }
    }

    private fun generateDefault(context: Context): KeySummary {
        Logger.i(TAG, "generating local default plugin signing key")
        val generator = KeyPairGenerator.getInstance("RSA")
        generator.initialize(2048, SecureRandom())
        val pair = generator.generateKeyPair()

        val now = System.currentTimeMillis()
        val notBefore = Date(now - 24L * 60 * 60 * 1000)
        val notAfter = Date(now + 10L * 365 * 24 * 60 * 60 * 1000)
        val name = X500Name("CN=UIN Tool Local Plugin Signing,O=UIN Tool")
        val serial = BigInteger(64, SecureRandom()).abs().max(BigInteger.ONE)

        val builder = JcaX509v3CertificateBuilder(name, serial, notBefore, notAfter, name, pair.public)
        builder.addExtension(Extension.basicConstraints, true, BasicConstraints(false))
        builder.addExtension(
            Extension.keyUsage,
            true,
            KeyUsage(KeyUsage.digitalSignature or KeyUsage.nonRepudiation)
        )
        val signer = JcaContentSignerBuilder("SHA256withRSA")
            .setProvider(BcProvider.instance)
            .build(pair.private)
        val certificate = JcaX509CertificateConverter()
            .setProvider(BcProvider.instance)
            .getCertificate(builder.build(signer))

        val password = randomPassword()
        val target = defaultFile(context)
        JksKeyStore.write(
            target,
            listOf(JksOutputEntry.PrivateKeyEntry(DEFAULT_ALIAS, pair.private, listOf(certificate))),
            password.toCharArray()
        )

        val fingerprint = PluginSignerCertificate.fingerprint(certificate)
        prefs(context).apply {
            setPluginSecurityValue(KEY_DEFAULT_PASSWORD, password)
            setPluginSecurityValue(KEY_DEFAULT_FINGERPRINT, fingerprint)
            setPluginSecurityValue(KEY_DEFAULT_SUBJECT, certificate.subjectX500Principal.name)
            setPluginSecurityValue(KEY_DEFAULT_CREATED, now.toString())
        }

        return KeySummary(
            id = DEFAULT_ID,
            label = certificateCommonName(certificate.subjectX500Principal.name)
                .ifEmpty { "UIN Tool Local Signing" },
            alias = DEFAULT_ALIAS,
            fingerprint = fingerprint,
            subject = certificate.subjectX500Principal.name,
            createdAt = now,
            isDefault = true
        )
    }

    fun loadDefault(context: Context): Identity? {
        val summary = ensureDefault(context) ?: return null
        val password = prefs(context).getPluginSecurityValue(KEY_DEFAULT_PASSWORD).orEmpty()
        if (password.isEmpty()) return null
        return loadFromFile(
            id = DEFAULT_ID,
            label = summary.label,
            file = defaultFile(context),
            password = password,
            alias = DEFAULT_ALIAS
        )
    }

    fun defaultFingerprint(context: Context): String =
        defaultSummary(context)?.fingerprint.orEmpty()

    // ==================== 自定义密钥 ====================

    fun customSummaries(context: Context): List<KeySummary> {
        val raw = prefs(context).getPluginSecurityValue(KEY_CUSTOM_KEYS).orEmpty()
        if (raw.isEmpty()) return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val path = item.optString("path")
                    if (path.isEmpty() || !File(path).isFile) continue
                    add(
                        KeySummary(
                            id = item.optString("id"),
                            label = item.optString("label").ifEmpty { File(path).name },
                            alias = item.optString("alias"),
                            // 指纹统一小写：旧数据/手改 prefs 里的大写会让信任表匹配不上
                            fingerprint = item.optString("fingerprint").lowercase(),
                            subject = item.optString("subject"),
                            createdAt = item.optLong("createdAt"),
                            isDefault = false
                        )
                    )
                }
            }
        } catch (e: Exception) {
            Logger.e(TAG, "cannot parse custom signing keys", e)
            emptyList()
        }
    }

    fun allSummaries(context: Context): List<KeySummary> =
        listOfNotNull(defaultSummary(context)) + customSummaries(context)

    fun loadCustom(context: Context, id: String): Identity? {
        if (id == DEFAULT_ID) return loadDefault(context)
        val meta = readCustomMeta(context, id) ?: return null
        val path = meta.optString("path")
        if (path.isEmpty() || !File(path).isFile) return null
        return loadFromFile(
            id = id,
            label = meta.optString("label").ifEmpty { File(path).name },
            file = File(path),
            password = meta.optString("password"),
            alias = meta.optString("alias")
        )
    }

    fun load(context: Context, id: String): Identity? =
        if (id == DEFAULT_ID) loadDefault(context) else loadCustom(context, id)

    /**
     * 导入 `.jks` / `.p12`：复制到私有目录、记录别名与口令、登记为可信签名。
     * 口令错误的失败发生在复制之前，不会留下半份密钥。
     */
    fun importCustom(
        context: Context,
        source: File,
        password: String,
        alias: String
    ): KeySummary {
        if (!source.isFile) throw IllegalArgumentException("keystore is not a file")
        if (password.isEmpty()) throw IllegalArgumentException("password is empty")

        val candidates = readPrivateKeys(source, password)
        if (candidates.isEmpty()) throw IllegalArgumentException("keystore has no private key")
        val chosen = if (alias.isBlank()) {
            candidates.first()
        } else {
            candidates.firstOrNull { it.alias == alias }
                ?: throw IllegalArgumentException("alias not found")
        }

        val fingerprint = PluginSignerCertificate.fingerprint(chosen.certificate)
        val now = System.currentTimeMillis()
        // 导入入口给的是缓存里的临时文件名，不能直接拿来当标签；
        // 优先用证书 CN，取不到才退回文件名。
        val label = certificateCommonName(chosen.certificate.subjectX500Principal.name)
            .ifEmpty { source.name }

        val existing = customSummaries(context).firstOrNull { it.fingerprint == fingerprint }
        if (existing != null) {
            // 同一把钥匙重复导入：替换私有目录里的密钥文件并更新口令/别名，
            // 否则元数据换了口令、旧文件仍用旧口令加密，之后会加载失败。
            val previousPath = readCustomMeta(context, existing.id)?.optString("path").orEmpty()
            val destination = if (previousPath.isNotEmpty()) {
                File(previousPath)
            } else {
                File(privateDir(context), "${existing.id}.${source.extension.ifEmpty { "jks" }}")
            }
            if (source.canonicalPath != destination.canonicalPath) {
                source.copyTo(destination, overwrite = true)
            }
            updateCustomMeta(context, existing.id) { item ->
                item.put("label", label)
                item.put("alias", chosen.alias)
                item.put("password", password)
                item.put("path", destination.absolutePath)
            }
            PluginTrustStore.trust(
                context,
                fingerprint,
                label,
                PluginTrustStore.CATEGORY_CUSTOM,
                chosen.certificate.notAfter.time
            )
            return existing.copy(label = label, alias = chosen.alias, fingerprint = fingerprint)
        }

        val id = UUID.randomUUID().toString()
        val destination = File(privateDir(context), "$id.${source.extension.ifEmpty { "jks" }}")
        source.copyTo(destination, overwrite = true)

        val item = JSONObject().apply {
            put("id", id)
            put("label", label)
            put("alias", chosen.alias)
            put("password", password)
            put("fingerprint", fingerprint)
            put("subject", chosen.certificate.subjectX500Principal.name)
            put("createdAt", now)
            put("path", destination.absolutePath)
        }
        appendCustomMeta(context, item)

        PluginTrustStore.trust(
            context,
            fingerprint,
            label,
            PluginTrustStore.CATEGORY_CUSTOM,
            chosen.certificate.notAfter.time
        )
        Logger.success(TAG, "imported custom signing key: $label (${fingerprint.take(16)}...)")

        return KeySummary(
            id = id,
            label = label,
            alias = chosen.alias,
            fingerprint = fingerprint,
            subject = chosen.certificate.subjectX500Principal.name,
            createdAt = now,
            isDefault = false
        )
    }

    fun importCustomFromUri(
        context: Context,
        uri: Uri,
        password: String,
        alias: String
    ): KeySummary {
        val temp = File(context.cacheDir, "import_signing_${java.util.UUID.randomUUID()}.jks")
        try {
            openInput(context, uri)?.use { input ->
                temp.outputStream().use { output -> input.copyTo(output) }
            } ?: throw IllegalArgumentException("cannot read selected file")
            return importCustom(context, temp, password, alias)
        } finally {
            if (temp.exists()) temp.delete()
        }
    }

    fun deleteCustom(context: Context, id: String) {
        val meta = readCustomMeta(context, id) ?: return
        val path = meta.optString("path")
        val fingerprint = meta.optString("fingerprint")
        removeCustomMeta(context, id)
        if (path.isNotEmpty()) File(path).delete()
        if (fingerprint.isNotEmpty()) PluginTrustStore.remove(context, fingerprint)
    }

    /**
     * 7.txt 第 5 条：删除本机默认签名密钥。
     *
     * 只删本机私有目录里的 `default.jks`、口令与信任记录，**不卸载**已安装插件；
     * 用这把钥匙签过的旧 TPK 之后会变成「未知签名」，更新时需重新信任或重新签名。
     * 删除后下次打开打包向导会重新生成一把新密钥。
     */
    @Synchronized
    fun deleteDefault(context: Context) {
        val fingerprint = defaultSummary(context)?.fingerprint.orEmpty()
        defaultFile(context).delete()
        prefs(context).apply {
            setPluginSecurityValue(KEY_DEFAULT_PASSWORD, null)
            setPluginSecurityValue(KEY_DEFAULT_FINGERPRINT, null)
            setPluginSecurityValue(KEY_DEFAULT_SUBJECT, null)
            setPluginSecurityValue(KEY_DEFAULT_CREATED, null)
        }
        if (fingerprint.isNotEmpty()) PluginTrustStore.remove(context, fingerprint)
        Logger.i(TAG, "deleted local default plugin signing key")
    }

    /** 列出密钥库里的私钥别名，供导入界面提示用户。 */
    fun readAliases(file: File, password: String): List<String> =
        readPrivateKeys(file, password).map { it.alias }

    // ==================== 导出默认密钥 ====================

    fun exportDefault(context: Context, uri: Uri, password: CharArray) {
        if (password.size < 6) throw IllegalArgumentException("export password too short")
        openOutput(context, uri)?.use { output -> exportDefault(context, output, password) }
            ?: throw IllegalArgumentException("cannot open destination")
    }

    fun exportDefault(context: Context, output: OutputStream, password: CharArray) {
        if (password.size < 6) throw IllegalArgumentException("export password too short")
        val identity = loadDefault(context)
            ?: throw IllegalStateException("default signing key is unavailable")
        val temp = File(context.cacheDir, "export_signing_${java.util.UUID.randomUUID()}.jks")
        try {
            JksKeyStore.write(
                temp,
                listOf(
                    JksOutputEntry.PrivateKeyEntry(
                        DEFAULT_ALIAS,
                        identity.privateKey,
                        listOf(identity.certificate)
                    )
                ),
                password
            )
            temp.inputStream().use { input -> input.copyTo(output) }
        } finally {
            if (temp.exists()) temp.delete()
        }
    }

    // ==================== 内部实现 ====================

    private data class PrivateKeyCandidate(
        val alias: String,
        val privateKey: PrivateKey,
        val certificate: X509Certificate
    )

    private fun loadFromFile(
        id: String,
        label: String,
        file: File,
        password: String,
        alias: String
    ): Identity? {
        return try {
            val candidates = readPrivateKeys(file, password)
            val chosen = if (alias.isBlank()) {
                candidates.firstOrNull()
            } else {
                candidates.firstOrNull { it.alias == alias } ?: candidates.firstOrNull()
            } ?: return null
            Identity(
                id = id,
                label = label,
                alias = chosen.alias,
                privateKey = chosen.privateKey,
                certificate = chosen.certificate,
                fingerprint = PluginSignerCertificate.fingerprint(chosen.certificate)
            )
        } catch (e: Exception) {
            Logger.e(TAG, "cannot load signing key $id", e)
            null
        }
    }

    private fun readPrivateKeys(file: File, password: String): List<PrivateKeyCandidate> {
        if (JksKeyStore.isJks(file)) {
            val store = JksKeyStore.read(file, password.toCharArray())
            return store.entries.mapNotNull { entry ->
                if (entry !is JksEntry.PrivateKeyEntry) return@mapNotNull null
                val key = JksKeyStore.decryptPrivateKey(entry, password.toCharArray())
                val certificate = JksKeyStore.parseChain(entry).firstOrNull() ?: return@mapNotNull null
                PrivateKeyCandidate(entry.alias, key, certificate)
            }
        }

        val keyStore = KeyStore.getInstance("PKCS12")
        file.inputStream().use { input -> keyStore.load(input, password.toCharArray()) }
        val result = ArrayList<PrivateKeyCandidate>()
        val aliases = keyStore.aliases()
        while (aliases.hasMoreElements()) {
            val alias = aliases.nextElement()
            if (!keyStore.isKeyEntry(alias)) continue
            val key = keyStore.getKey(alias, password.toCharArray()) as? PrivateKey ?: continue
            val certificate = keyStore.getCertificate(alias) as? X509Certificate ?: continue
            result.add(PrivateKeyCandidate(alias, key, certificate))
        }
        return result
    }

    private fun readCustomMeta(context: Context, id: String): JSONObject? {
        val raw = prefs(context).getPluginSecurityValue(KEY_CUSTOM_KEYS).orEmpty()
        if (raw.isEmpty()) return null
        return try {
            val array = JSONArray(raw)
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                if (item.optString("id") == id) return item
            }
            null
        } catch (e: Exception) {
            null
        }
    }

    private fun appendCustomMeta(context: Context, item: JSONObject) {
        val array = try {
            JSONArray(prefs(context).getPluginSecurityValue(KEY_CUSTOM_KEYS).orEmpty().ifEmpty { "[]" })
        } catch (e: Exception) {
            JSONArray()
        }
        array.put(item)
        prefs(context).setPluginSecurityValue(KEY_CUSTOM_KEYS, array.toString())
    }

    private fun updateCustomMeta(context: Context, id: String, update: (JSONObject) -> Unit) {
        val raw = prefs(context).getPluginSecurityValue(KEY_CUSTOM_KEYS).orEmpty()
        if (raw.isEmpty()) return
        try {
            val array = JSONArray(raw)
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                if (item.optString("id") != id) continue
                update(item)
                array.put(index, item)
            }
            prefs(context).setPluginSecurityValue(KEY_CUSTOM_KEYS, array.toString())
        } catch (e: Exception) {
            Logger.e(TAG, "cannot update custom signing key", e)
        }
    }

    private fun removeCustomMeta(context: Context, id: String) {
        val raw = prefs(context).getPluginSecurityValue(KEY_CUSTOM_KEYS).orEmpty()
        if (raw.isEmpty()) return
        try {
            val source = JSONArray(raw)
            val target = JSONArray()
            for (index in 0 until source.length()) {
                val item = source.optJSONObject(index) ?: continue
                if (item.optString("id") != id) target.put(item)
            }
            prefs(context).setPluginSecurityValue(KEY_CUSTOM_KEYS, target.toString())
        } catch (e: Exception) {
            Logger.e(TAG, "cannot remove custom signing key", e)
        }
    }

    private fun openInput(context: Context, uri: Uri) =
        try {
            if (uri.scheme == "file") File(uri.path ?: "").inputStream()
            else context.contentResolver.openInputStream(uri)
        } catch (e: Exception) {
            null
        }

    private fun openOutput(context: Context, uri: Uri): OutputStream? =
        try {
            if (uri.scheme == "file") File(uri.path ?: "").outputStream()
            else context.contentResolver.openOutputStream(uri)
        } catch (e: Exception) {
            null
        }

    private fun randomPassword(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789"
        val random = SecureRandom()
        return buildString {
            repeat(32) { append(alphabet[random.nextInt(alphabet.length)]) }
        }
    }
}
