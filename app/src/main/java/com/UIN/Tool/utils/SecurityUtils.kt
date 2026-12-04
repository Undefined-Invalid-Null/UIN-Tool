package com.UIN.Tool.utils

import com.UIN.Tool.R
import com.UIN.Tool.data.local.PreferenceManager
import com.UIN.Tool.log.Logger
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

object SecurityUtils {

    private const val TAG = "SecurityUtils"

    /**
     * 按 pluginId 校验插件包「签名」（SHA-256 文件哈希钉住），记录格式 = `版本:哈希`。
     *
     * 批次53 修「**插件永远无法更新**」：旧实现把首装文件哈希按 pluginId 永久钉死，而开发者
     * 重打包必然改变文件字节 → 同 pluginId 的任何新版本都被判「文件可能被篡改」拒装（安装流程
     * 的覆盖升级、data/ 备份恢复其实都是好的，全被这道关卡拦死）。现按版本区分语义：
     * - 无记录（首次安装）→ 记 `版本:哈希` 放行；
     * - **同版本** → 哈希必须一致（保留防篡改本意：同版本文件被偷换时拒装）；
     * - **版本不同**（升级/降级）→ 按更新处理，重记 `版本:哈希` 放行；
     * - 旧格式裸哈希（6.2.0 之前的记录，无版本前缀）→ 哈希一致放行；不一致也按更新迁移放行
     *   （否则存量用户会被首装哈希永久锁死，无法升级任何已装插件）。
     */
    fun verifyFileSignature(
        pluginId: String,
        version: Int,
        file: File,
        preferenceManager: PreferenceManager
    ): Boolean {
        val fileHash = calculateFileHash(file) ?: return false
        val stored = preferenceManager.getPluginSignature(pluginId)

        if (stored.isNullOrEmpty()) {
            preferenceManager.savePluginSignature(pluginId, "$version:$fileHash")
            Logger.i(TAG, Str.get(R.string.first_import_recording_signature_fil, pluginId))
            return true
        }

        val sep = stored.indexOf(':')
        if (sep < 0) {
            // 旧格式：裸哈希，无版本可比对 —— 一律迁移为「版本:哈希」新格式。
            if (!stored.equals(fileHash, ignoreCase = true)) {
                Logger.i(TAG, Str.get(R.string.saving_plugin_signature_pluginid, pluginId))
            }
            preferenceManager.savePluginSignature(pluginId, "$version:$fileHash")
            return true
        }

        val storedVersion = stored.substring(0, sep).toIntOrNull()
        val storedHash = stored.substring(sep + 1)
        if (storedVersion != null && storedVersion == version) {
            // 同版本：字节必须一致 —— 这才是本机制真正的防篡改点。
            val verified = storedHash.equals(fileHash, ignoreCase = true)
            if (!verified) {
                Logger.e(TAG, Str.get(R.string.signature_verification_failed_file_may, pluginId))
            } else {
                Logger.success(TAG, Str.get(R.string.signature_verification_passed_file_n, pluginId))
            }
            return verified
        }
        // 版本不同 = 开发者更新（或用户主动降级）→ 重记哈希放行。
        preferenceManager.savePluginSignature(pluginId, "$version:$fileHash")
        Logger.i(TAG, Str.get(R.string.saving_plugin_signature_pluginid, pluginId))
        return true
    }

    fun calculateFileHash(file: File): String? {
        return try {
            val md = MessageDigest.getInstance("SHA-256")
            FileInputStream(file).use { fis ->
                val buffer = ByteArray(8192)
                var len: Int
                while (fis.read(buffer).also { len = it } > 0) {
                    md.update(buffer, 0, len)
                }
            }
            md.digest().joinToString("") { "%02x".format(it) }
        } catch (e: Exception) {
            Logger.e(TAG, Str.get(R.string.failed_to_compute_hash_file_absolute, file.absolutePath), e)
            null
        }
    }

    fun savePluginSignature(
        pluginId: String,
        version: Int,
        file: File,
        preferenceManager: PreferenceManager
    ) {
        val hash = calculateFileHash(file)
        if (hash != null) {
            preferenceManager.savePluginSignature(pluginId, "$version:$hash")
            Logger.i(TAG, Str.get(R.string.saving_plugin_signature_pluginid, pluginId))
        }
    }

    // ==================== 7.1.0 / B4：插件目录完整性指纹 ====================

    /** 目录指纹：清单（plugin.json）单独一份，其余文件合成一份。 */
    data class DirFingerprint(
        val manifestHash: String,
        val filesHash: String,
        val fileCount: Int
    )

    private const val INTEGRITY_KEY_PREFIX = "integrity:"
    /** 文件数超过这个值只对关键文件算内容哈希，其余只算路径与大小，避免启动扫盘。 */
    private const val INTEGRITY_FULL_HASH_LIMIT = 500

    /**
     * 计算插件目录指纹。
     *
     * - `plugin.json`：逐字节 sha256（它声明权限、openWith、后端入口，改它就是提权）；
     * - 其余**程序文件**：按相对路径排序后，把 `路径 + 大小 + 内容哈希` 一起再哈希，
     *   所以遍历顺序、时间戳都不会造成误报。
     *
     * 只覆盖声明与代码（见 [isIntegrityPath]），不看运行时产物：
     * 插件本来就会往 `data/`、`.incoming/`、`归档/`、`解压/` 里写东西，
     * 把那些算进来会让正常使用的插件天天顶着「已修改」角标。
     */
    fun calculateDirFingerprint(pluginDir: File): DirFingerprint? =
        calculateFingerprint(pluginDir, ::isIntegrityPath, requireManifest = true)

    /**
     * 共享工作目录里的**可执行代码**指纹（`scripts/` 与 `backend/`）。
     *
     * 7.1.0 / P0-3：Web 页面、dex、图标、资源都从应用私有镜像加载，但后端脚本
     * 必须留在共享目录（实体 Termux 读不到 app 私有目录）。这部分同样是宿主会
     * 执行的代码，单独记一份指纹，避免「改了后端脚本却不算已修改」。
     */
    fun calculateWorkspaceFingerprint(pluginDir: File): DirFingerprint? =
        calculateFingerprint(pluginDir, ::isWorkspaceCodePath, requireManifest = false)

    private fun calculateFingerprint(
        pluginDir: File,
        accept: (String) -> Boolean,
        requireManifest: Boolean
    ): DirFingerprint? {
        return try {
            if (!pluginDir.isDirectory) return null
            val files = collectIntegrityFiles(pluginDir, accept)
            val manifestHash = if (requireManifest) {
                val manifest = files.firstOrNull { it.first == "plugin.json" }
                    ?: return null
                calculateFileHash(File(pluginDir, manifest.first)) ?: return null
            } else {
                ""
            }

            val fullHash = files.size <= INTEGRITY_FULL_HASH_LIMIT
            val md = MessageDigest.getInstance("SHA-256")
            files.forEach { (path, file) ->
                md.update(path.toByteArray(Charsets.UTF_8))
                md.update(0.toByte())
                md.update(file.length().toString().toByteArray(Charsets.UTF_8))
                md.update(0.toByte())
                val contentHash = if (fullHash || isKeyFile(path)) {
                    calculateFileHash(file) ?: ""
                } else {
                    ""
                }
                md.update(contentHash.toByteArray(Charsets.UTF_8))
                md.update('\n'.code.toByte())
            }
            DirFingerprint(
                manifestHash = manifestHash,
                filesHash = md.digest().joinToString("") { "%02x".format(it) },
                fileCount = files.size
            )
        } catch (e: Exception) {
            Logger.e(TAG, "calculateFingerprint failed: ${pluginDir.absolutePath}", e)
            null
        }
    }

    private fun collectIntegrityFiles(
        pluginDir: File,
        accept: (String) -> Boolean
    ): List<Pair<String, File>> {
        val result = mutableListOf<Pair<String, File>>()
        fun walk(dir: File, prefix: String) {
            dir.listFiles()?.forEach { child ->
                val name = child.name
                val rel = if (prefix.isEmpty()) name else "$prefix/$name"
                if (child.isDirectory) {
                    // 不在白名单里的目录（data / .incoming / 归档 / 解压 …）整棵跳过
                    if (accept("$rel/")) walk(child, rel)
                } else if (child.isFile && accept(rel)) {
                    result.add(rel to child)
                }
            }
        }
        walk(pluginDir, "")
        result.sortBy { it.first }
        return result
    }

    /**
     * 哪些文件算「插件本体」。
     *
     * 白名单而不是黑名单：运行时产物目录是插件自己起的名字（`归档`、`解压`、
     * `output` …），黑名单永远列不全，白名单只认公认的代码与声明位置，
     * 新增插件类型时在这里补一行即可。
     */
    private fun isIntegrityPath(path: String): Boolean {
        if (path == "plugin.json" || path == "plugin.dex" || path == "icon.png") return true
        return path.startsWith("web/") || path.startsWith("scripts/") ||
            path.startsWith("backend/") || path.startsWith("lib/") ||
            path.startsWith("assets/") || path.startsWith("res/") ||
            path.startsWith("jni/")
    }

    /** 共享目录里由宿主/后端执行的代码（不含 plugin.json 与运行时产物）。 */
    private fun isWorkspaceCodePath(path: String): Boolean =
        path == "scripts/" || path == "backend/" ||
            path.startsWith("scripts/") || path.startsWith("backend/")

    private fun isKeyFile(path: String): Boolean =
        path == "plugin.json" || path == "plugin.dex" ||
            path.startsWith("web/") || path.startsWith("scripts/") ||
            path.startsWith("backend/")

    /**
     * 当前完整性记录的规范化 JSON。手动确认「仍然加载」时存的就是这一串：
     * 之后任何文件再变，记录就不再相等，重新拦住。
     */
    fun currentIntegrityRecord(bundleDir: File, sharedDir: File): String? {
        val bundle = calculateDirFingerprint(bundleDir) ?: return null
        val workspace = calculateWorkspaceFingerprint(sharedDir)
        return org.json.JSONObject().apply {
            put("m", bundle.manifestHash)
            put("f", bundle.filesHash)
            put("n", bundle.fileCount)
            if (workspace != null) {
                put("sf", workspace.filesHash)
                put("sn", workspace.fileCount)
            }
        }.toString()
    }

    /** 安装/升级完成后立刻写指纹，否则下一次启动会把新装插件判成「已修改」。 */
    fun savePluginIntegrity(
        pluginId: String,
        bundleDir: File,
        sharedDir: File,
        preferenceManager: PreferenceManager
    ) {
        val record = currentIntegrityRecord(bundleDir, sharedDir) ?: return
        preferenceManager.savePluginSignature(INTEGRITY_KEY_PREFIX + pluginId, record)
    }

    /** 卸载时清掉完整性记录，避免重装前留下一份对不上的旧指纹。 */
    fun removePluginIntegrity(pluginId: String, preferenceManager: PreferenceManager) {
        preferenceManager.removePluginSignature(INTEGRITY_KEY_PREFIX + pluginId)
    }

    enum class IntegrityState {
        /** 没有指纹记录（升级前安装的老插件）或记录无法解析：无法验证，加载前询问用户。 */
        UNKNOWN,
        /** 与安装时一致。 */
        OK,
        /** 内容被改过：加载前询问用户，确认后记录当前指纹。 */
        MODIFIED,
        /** plugin.json 被改过：加载前询问用户，确认后记录当前指纹。 */
        MANIFEST_CHANGED
    }

    fun verifyPluginIntegrity(
        pluginId: String,
        bundleDir: File,
        sharedDir: File,
        preferenceManager: PreferenceManager
    ): IntegrityState {
        val storedRaw = preferenceManager.getPluginSignature(INTEGRITY_KEY_PREFIX + pluginId)
        if (storedRaw.isNullOrEmpty()) return IntegrityState.UNKNOWN
        val current = calculateDirFingerprint(bundleDir) ?: return IntegrityState.UNKNOWN
        return try {
            val stored = org.json.JSONObject(storedRaw)
            val storedWorkspaceHash = stored.optString("sf")
            // H-4：老记录没有后端脚本基线（sf 为空）时不能当作「已验证」，
            // 否则 scripts/、backend/ 被改也不会被发现。这里按 UNKNOWN 处理，
            // 让用户确认一次后写入新基线。
            val workspace = if (storedWorkspaceHash.isEmpty()) null
                else calculateWorkspaceFingerprint(sharedDir)
            when {
                stored.optString("m") != current.manifestHash -> IntegrityState.MANIFEST_CHANGED
                stored.optString("f") != current.filesHash ||
                    stored.optInt("n", -1) != current.fileCount -> IntegrityState.MODIFIED
                storedWorkspaceHash.isEmpty() -> IntegrityState.UNKNOWN
                workspace == null -> IntegrityState.UNKNOWN
                storedWorkspaceHash != workspace.filesHash ||
                    stored.optInt("sn", -1) != workspace.fileCount -> IntegrityState.MODIFIED
                else -> IntegrityState.OK
            }
        } catch (e: Exception) {
            Logger.w(TAG, "parse integrity record failed: $pluginId")
            IntegrityState.UNKNOWN
        }
    }

    fun isValidSha256(hash: String): Boolean {
        return hash.matches(Regex("^[a-fA-F0-9]{64}$"))
    }
}