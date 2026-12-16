package com.UIN.Tool.plugin

import com.UIN.Tool.utils.Str
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import com.UIN.Tool.R
import com.UIN.Tool.data.local.FileManager
import com.UIN.Tool.data.local.PreferenceManager
import com.UIN.Tool.domain.model.PluginInfo
import com.UIN.Tool.log.Logger
import com.UIN.Tool.constants.AppConstants as Constants
import com.UIN.Tool.plugin.signature.PluginSignatureResult
import com.UIN.Tool.plugin.signature.PluginSignatureStatus
import com.UIN.Tool.plugin.signature.PluginSignatureVerifier
import com.UIN.Tool.plugin.signature.PluginSignerCertificate
import com.UIN.Tool.plugin.signature.PluginTrustStore
import com.UIN.Tool.plugin.signature.certificateCommonName
import com.UIN.Tool.utils.SecurityUtils
import com.UIN.Tool.utils.isValidPluginId
import dalvik.system.DexClassLoader
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.lang.ref.WeakReference
import com.UIN.Tool.utils.AppToast

class PluginManager private constructor(
    private val context: Context,
    private val fileManager: FileManager,
    private val preferenceManager: PreferenceManager
) {

    companion object {
        private const val TAG = "PluginManager"
        @Volatile
        private var instance: PluginManager? = null

        /**
         * q.txt 第 1 条：内置示例的「完成并返回」修复只改 assets 不会覆盖已安装版本。
         * 升级宿主后，把这些「已安装且仍较旧、签名一致」的示例从 assets 自动升级；
         * 宿主 `finish` 语义保持不变（只发回执，关闭仍需 callHost('finish')）。
         */
        private const val BUNDLED_SAMPLE_ASSET_DIR = "test_plugins"
        private val BUNDLED_SAMPLE_PLUGIN_IDS = setOf(
            "com.example.termuxtest",
            "com.example.othertest",
            "com.uin.compression",
            "com.example.myplugin"
        )

        /**
         * WebView 缓存，键为「插件实例键」（pluginId[:instanceId]），
         * 一个插件可在后台同时存活多个实例（多开）。
         *
         * M-11：安装、刷新、主线程和后端线程都可能访问，改用并发 Map。
         */
        private val webViewCache = ConcurrentHashMap<String, WebView?>()
        private val classLoaders = ConcurrentHashMap<String, DexClassLoader>()
        private val pluginInstances = ConcurrentHashMap<String, WeakReference<PluginInterface>>()

        @JvmStatic
        @Synchronized
        fun getInstance(context: Context): PluginManager {
            if (instance == null) {
                instance = PluginManager(
                    context.applicationContext,
                    FileManager(context.applicationContext),
                    PreferenceManager(context.applicationContext)
                )
            }
            return instance!!
        }

        @JvmStatic
        fun putPluginWebView(instanceKey: String, webView: WebView?) {
            webViewCache[instanceKey] = webView
        }

        @JvmStatic
        fun getPluginWebView(instanceKey: String): WebView? {
            return webViewCache[instanceKey]
        }

        @JvmStatic
        fun removePluginWebView(instanceKey: String) {
            webViewCache.remove(instanceKey)
        }

        /**
         * 共享端口模式的「保留会话」WebView 缓存，键为插件 ID。
         * 关闭插件（最后一个实例）时若开启保留会话，WebView 不销毁而是移入此缓存；
         * 重开同一插件时直接取出复用，页面与会话状态得以保留。
         *
         * C-12：原为无界 static map —— 宿主 Activity 与其 WebView（数十 MB）每插件常驻；
         * 现限制为 [MAX_RETAINED_WEB_VIEWS] 个，超限时淘汰最早的一份并 destroy。
         * 表中只保存「宿主 Activity 已销毁、尚未被重开取走」的 WebView（take 即移出），
         * 因此淘汰与清理均不会碰到正在显示的 WebView。
         */
        private const val MAX_RETAINED_WEB_VIEWS = 4
        private val retainedWebViews = LinkedHashMap<String, WebView?>()

        /**
         * 保留 WebView 时页面持有的「外部打开数据」，与 [retainedWebViews] 同生命周期。
         *
         * 页面只在 DOMContentLoaded 里读一次 getOpenData()；重开保留会话时如果本次
         * 启动没有携带新数据，桥接对象换成新 Activity 后会返回 "{}"，与页面上仍显示
         * 的旧文件不一致。把上次数据一起保留下来，重开时可以直接沿用。
         */
        private val retainedOpenData = HashMap<String, String>()

        @JvmStatic
        @Synchronized
        fun retainSharedWebView(pluginId: String, webView: WebView?, openDataJson: String? = null) {
            retainedWebViews.remove(pluginId)
            retainedOpenData.remove(pluginId)
            if (webView == null) return
            retainedWebViews[pluginId] = webView
            retainedOpenData[pluginId] = openDataJson.orEmpty()
            while (retainedWebViews.size > MAX_RETAINED_WEB_VIEWS) {
                val iterator = retainedWebViews.entries.iterator()
                if (!iterator.hasNext()) break
                val eldest = iterator.next()
                iterator.remove()
                retainedOpenData.remove(eldest.key)
                runCatching { eldest.value?.destroy() }
                    .onFailure { Logger.e(TAG, "retained WebView destroy failed: ${eldest.key}", it) }
            }
        }

        @JvmStatic
        @Synchronized
        fun takeRetainedSharedWebView(pluginId: String): WebView? {
            return retainedWebViews.remove(pluginId)
        }

        /** 取出保留页面上次的外部打开数据；没有数据时返回 null。 */
        @JvmStatic
        @Synchronized
        fun takeRetainedOpenData(pluginId: String): String? =
            retainedOpenData.remove(pluginId)?.takeIf { it.isNotEmpty() }

        @JvmStatic
        @Synchronized
        fun hasRetainedSharedWebView(pluginId: String): Boolean =
            retainedWebViews.containsKey(pluginId) && retainedWebViews[pluginId] != null

        @JvmStatic
        @Synchronized
        fun clearRetainedWebViews() {
            retainedWebViews.values.forEach { it?.destroy() }
            retainedWebViews.clear()
            retainedOpenData.clear()
        }

        /** 移除某插件（pluginId）关联的全部实例 WebView，用于卸载/清理 */
        @JvmStatic
        @Synchronized
        fun removePluginWebViewsOf(pluginId: String) {
            webViewCache.keys
                .filter { it == pluginId || it.startsWith("$pluginId:") }
                .forEach { webViewCache.remove(it) }
            retainedWebViews.remove(pluginId)?.destroy()
            retainedOpenData.remove(pluginId)
        }

        /** 从实例键中解析插件 ID（无冒号时本身即插件 ID） */
        @JvmStatic
        fun pluginIdOfInstance(instanceKey: String): String =
            instanceKey.substringBefore(":")
    }

    // ==================== 状态流 ====================

    /** 原生插件当前存活宿主 Activity 的实例，用于默认单实例去重（pluginId -> instanceKey） */
    private val activeNativeInstances = ConcurrentHashMap<String, String>()

    /** 存活（未销毁）的 PluginHostActivity，键为插件 ID。
     *  用于「保留会话开启时同一插件只保留一个窗口（多任务仅显示一个）」的去重。 */
    private val livePluginHosts = ConcurrentHashMap<String, WeakReference<PluginHostActivity>>()

    fun registerLivePluginHost(pluginId: String, activity: PluginHostActivity) {
        livePluginHosts[pluginId] = WeakReference(activity)
    }

    fun unregisterLivePluginHost(pluginId: String, activity: PluginHostActivity) {
        val ref = livePluginHosts[pluginId]
        if (ref?.get() === activity) {
            livePluginHosts.remove(pluginId)
        }
    }

    /** 该插件当前是否已有存活窗口（保留会话单窗口去重）。 */
    fun getLivePluginHost(pluginId: String): PluginHostActivity? {
        val ref = livePluginHosts[pluginId] ?: return null
        val host = ref.get()
        if (host == null || host.isFinishing || host.isDestroyed) {
            livePluginHosts.remove(pluginId)
            return null
        }
        return host
    }

    /** 原生插件实例表（兼容旧字段 pluginInstances）：按「实例键」隔离，多开各实例独立销毁 */
    private val pluginInstancesByKey = mutableMapOf<String, WeakReference<PluginInterface>>()

    private val _plugins = MutableStateFlow<List<PluginInfo>>(emptyList())
    val plugins: StateFlow<List<PluginInfo>> = _plugins.asStateFlow()

    private val _installedPluginIds = MutableStateFlow<Set<String>>(emptySet())
    val installedPluginIds: StateFlow<Set<String>> = _installedPluginIds.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private var lastRefreshTime = 0L
    private val refreshDebounceMs = 500L

    // C-26：防抖由「窗口内直接 return 丢弃」改为「pending 标记 + 到期必刷」，
    // 否则安装/卸载后紧跟的那次刷新会被吞掉，列表不更新
    private val refreshHandler = Handler(Looper.getMainLooper())
    private var refreshScheduled = false
    private var refreshPending = false
    private val refreshRunnable = Runnable {
        refreshScheduled = false
        if (refreshPending) {
            refreshPending = false
            lastRefreshTime = System.currentTimeMillis()
            performRefreshPlugins()
        }
    }

    init {
        // P0-1：第一次升级到 7.1.0 时把现有目录一次性登记为「已安装」，
        // 之后目录出现不再等于已安装；导入/安装才是唯一入口。
        ensurePluginRegistry()
        refreshPlugins()
    }

    // ==================== 插件列表管理 ====================

    fun refreshPlugins() {
        val now = System.currentTimeMillis()
        if (now - lastRefreshTime < refreshDebounceMs) {
            refreshPending = true
            if (!refreshScheduled) {
                refreshScheduled = true
                refreshHandler.postDelayed(refreshRunnable, refreshDebounceMs - (now - lastRefreshTime))
            }
            return
        }
        refreshPending = false
        lastRefreshTime = now
        performRefreshPlugins()
    }

    /**
     * 10.txt 第 2 条：跳过防抖，立刻重读插件列表。
     *
     * 批量卸载时每个 `uninstallPlugin()` 都会调 [refreshPlugins]，500ms 内的后续调用
     * 只会挂一个延迟任务；界面紧接着读 `plugins.value` 时读到的还是**删除前**的旧列表，
     * 于是「全选删除」看起来只删掉了一部分。批量操作结束、或用户主动下拉刷新时
     * 必须走这里，保证读到的是磁盘上的最终状态。
     */
    fun forceRefreshPlugins() {
        refreshHandler.removeCallbacks(refreshRunnable)
        refreshScheduled = false
        refreshPending = false
        lastRefreshTime = System.currentTimeMillis()
        performRefreshPlugins()
    }

    private fun performRefreshPlugins() {
        Logger.enter(TAG, "refreshPlugins")
        // B4：刷新列表时重算完整性，用户在文件管理器里改过插件能立刻反映到角标。
        PluginIntegrity.invalidateAll()
        _isLoading.value = true
        _error.value = null

        try {
            val pluginList = mutableListOf<PluginInfo>()

            // P0-1：只认登记表里的 pluginId。共享目录里凭空出现的目录不会自动变成插件。
            preferenceManager.getRegisteredPluginIds().sorted().forEach { pluginId ->
                if (!pluginId.isValidPluginId()) return@forEach

                // P0-3：宿主从私有镜像读清单/加载页面。镜像缺失时从共享目录补一次
                // （旧版本升级、旧备份恢复），补不出来就跳过这个登记项。
                if (!PluginPaths.hasBundle(pluginId)) {
                    if (!PluginPaths.mirrorFromShared(pluginId)) {
                        Logger.w(TAG, "registered plugin has no readable bundle: $pluginId")
                        return@forEach
                    }
                    // H-4：从共享目录重建镜像后不自动信任当前内容。
                    // 清掉旧记录，让加载前的完整性确认把当前内容作为新基线。
                    PluginIntegrity.invalidate(pluginId)
                }
                val jsonFile = PluginPaths.manifestFile(pluginId)
                val json = try { jsonFile.readText() } catch (e: Exception) { null }
                json?.let {
                    PluginInfo.fromJson(it)?.let { pluginInfo ->
                        // D-42A2：目录名回填改 copy（模型全 val）
                        pluginList.add(
                            if (pluginInfo.pluginId.isEmpty()) pluginInfo.copy(pluginId = pluginId)
                            else pluginInfo
                        )
                    }
                }
            }

            _plugins.value = pluginList
            _installedPluginIds.value = pluginList.map { it.pluginId }.toSet()

            Logger.i(TAG, Str.get(R.string.loaded_pluginlist_size_plugin_s, pluginList.size))
        } catch (e: Exception) {
            Logger.e(TAG, Str.get(R.string.failed_to_refresh_plugin_list), e)
            _error.value = e.message
        } finally {
            _isLoading.value = false
            Logger.exit(TAG, "refreshPlugins", System.currentTimeMillis())
        }
    }

    /**
     * P0-1：把共享目录里已有的插件一次性登记为「已安装」。
     *
     * 只在登记表从未初始化时执行。7.1.0 之前没有安装登记，目录存在即视为已安装，
     * 这里把当时的现状原样承接下来；之后任何新目录都必须走导入/安装流程。
     */
    private fun ensurePluginRegistry() {
        if (preferenceManager.isPluginRegistryInitialized()) return
        val root = File(Constants.PLUGIN_DIR)
        // 目录尚未创建、或暂时不可读时不要标记「已初始化」：
        // 否则这一轮扫描到的空集合会被永久当成迁移结果，老插件全部消失。
        if (!root.isDirectory) {
            Logger.w(TAG, "plugin dir not ready, defer registry migration")
            return
        }
        val children = try {
            root.listFiles()
        } catch (e: Exception) {
            Logger.e(TAG, "failed to list plugin dir, defer registry migration", e)
            null
        }
        if (children == null) {
            Logger.w(TAG, "plugin dir not readable, defer registry migration")
            return
        }
        val existing = children.asSequence()
            .filter { it.isDirectory && !it.name.startsWith(".") }
            .filter { it.name.isValidPluginId() }
            .filter { File(it, Constants.PLUGIN_CONFIG_FILE).isFile }
            .map { it.name }
            .toSet()
        preferenceManager.setRegisteredPluginIds(existing)
        preferenceManager.markPluginRegistryInitialized()
        Logger.i(TAG, "plugin registry initialized with ${existing.size} plugin(s)")
    }

    fun getPluginInfo(pluginId: String): PluginInfo? {
        return _plugins.value.find { it.pluginId == pluginId }
    }

    fun getInstalledPluginIds(): List<String> = _plugins.value.map { it.pluginId }
    fun getPluginCount(): Int = _plugins.value.size
    fun isPluginInstalled(pluginId: String): Boolean = _installedPluginIds.value.contains(pluginId)

    // ==================== 插件安装 ====================

    /**
     * 只读读取 tpk 内的 plugin.json，返回基础信息，用于签名校验与安装确认。
     */
    private data class TpkMeta(
        val pluginId: String,
        val version: Int,
        val versionName: String,
        val name: String
    )

    private fun readPluginMetaFromTpk(file: File): TpkMeta? {
        return try {
            java.util.zip.ZipFile(file).use { zf ->
                val entry = zf.getEntry(Constants.PLUGIN_CONFIG_FILE) ?: return null
                val jsonContent = zf.getInputStream(entry).bufferedReader().use { it.readText() }
                // 编译修（26 复查）：fromJson 可空 —— 先早退收窄，后面 info.version 才有非空智能转换。
                val info = PluginInfo.fromJson(jsonContent) ?: return null
                val pluginId = info.pluginId ?: ""
                if (pluginId.isEmpty() || !pluginId.isValidPluginId()) null
                else TpkMeta(
                    pluginId = pluginId,
                    version = info.version,
                    versionName = info.versionName,
                    name = info.name.ifEmpty { pluginId }
                )
            }
        } catch (e: Exception) {
            Logger.e(TAG, Str.get(R.string.invalid_plugin_json), e)
            null
        }
    }

    /**
     * 9.txt 第 2 条：批量导入前先看清每个 TPK 的元数据与签名，再决定装哪些。
     *
     * 只读元数据与验签结果，不落盘安装。调用方拿到 [signerCategory] 后即可在
     * 一个多选弹窗里集中询问用户，而不是每装一个弹一个风险提示。
     */
    data class TpkInspection(
        val pluginId: String,
        val name: String,
        val version: Int,
        val versionName: String,
        val signature: PluginSignatureResult
    )

    suspend fun inspectTpk(file: File): TpkInspection? {
        val meta = readPluginMetaFromTpk(file) ?: return null
        val verification = PluginSignatureVerifier.verify(file)
        return TpkInspection(
            pluginId = meta.pluginId,
            name = meta.name,
            version = meta.version,
            versionName = meta.versionName,
            signature = verification
        )
    }

    private suspend fun installPluginInternal(
        file: File,
        fileName: String,
        expectedPluginId: String? = null
    ): PluginInfo? {
        // 7.1.0：先在私有目录暂存并校验，再发布到共享目录并建镜像。
        // 暂存目录：filesDir/tpk_staging/<pluginId>_<timestamp>/
        // 失败时整体回滚：镜像、共享目录、登记表都不留残留。
        val stagingRoot = File(context.filesDir, "tpk_staging")
        val stagingDir = File(stagingRoot, "install_${java.util.UUID.randomUUID()}")
        stagingDir.mkdirs()

        var pluginId: String? = null
        var sharedDir: File? = null
        var sharedBackup: File? = null
        var bundleUpdate: PluginPaths.BundleUpdate? = null
        var sharedCandidate: File? = null
        var sharedPublished = false
        val originalRegisteredIds = preferenceManager.getRegisteredPluginIds()
        var originalPluginSignature: String? = null
        var originalIntegritySignature: String? = null
        var originalAcceptedIntegrity: String? = null
        var metadataSnapshotTaken = false
        return try {
            // 1. 解压到私有暂存区
            if (!fileManager.unzipFile(file, stagingDir)) {
                Logger.e(TAG, Str.get(R.string.extraction_failed))
                return null
            }

            // 2. 读取并校验 plugin.json（在暂存区）
            val jsonFile = File(stagingDir, Constants.PLUGIN_CONFIG_FILE)
            if (!jsonFile.exists()) {
                Logger.e(TAG, Str.get(R.string.missing_plugin_json))
                return null
            }

            val jsonContent = jsonFile.readText()
            val info = PluginInfo.fromJson(jsonContent)
            if (info == null || info.pluginId.isEmpty()) {
                Logger.e(TAG, Str.get(R.string.invalid_plugin_json))
                return null
            }

            if (!info.pluginId.isValidPluginId()) {
                Logger.e(TAG, Str.get(R.string.invalid_plugin_id_format_pluginid, info.pluginId))
                return null
            }
            // S4：验签基线按「验签前从同一个包里读出的 pluginId」记录；解压后再读一次
            // plugin.json，必须与之一致，否则会把 A 的签名记到 B 上（或让 B 永远没基线）。
            if (expectedPluginId != null && info.pluginId != expectedPluginId) {
                Logger.e(TAG, "pluginId mismatch: expected=$expectedPluginId actual=${info.pluginId}")
                return null
            }
            pluginId = info.pluginId
            originalPluginSignature = preferenceManager.getPluginSignature(info.pluginId)
            originalIntegritySignature = preferenceManager.getPluginSignature("integrity:${info.pluginId}")
            originalAcceptedIntegrity = preferenceManager.getPluginIntegrityAccepted(info.pluginId)
            metadataSnapshotTaken = true

            // C-25：minHostVersion 是「宿主应用版本号」
            if (info.minHostVersion > com.UIN.Tool.BuildConfig.VERSION_CODE) {
                Logger.e(TAG, Str.get(R.string.android_version_too_old_info_minhost, info.minHostVersion, com.UIN.Tool.BuildConfig.VERSION_CODE))
                return null
            }

            if (info.apiLevel > android.os.Build.VERSION.SDK_INT) {
                Logger.e(TAG, Str.get(R.string.android_api_level_too_low_info_apil, info.apiLevel, android.os.Build.VERSION.SDK_INT))
                return null
            }

            if (info.uiType == "native") {
                val dexFile = File(stagingDir, Constants.PLUGIN_DEX_FILE)
                if (!dexFile.exists()) {
                    Logger.e(TAG, Str.get(R.string.native_plugin_missing_plugin_dex))
                    return null
                }
            }

            // 3. 先在共享目录同一文件系统准备完整候选目录，复制失败时不触碰已安装版本。
            val liveSharedDir = File(Constants.PLUGIN_DIR, pluginId)
            sharedDir = liveSharedDir
            val sharedParent = liveSharedDir.parentFile
                ?: throw IOException("plugin shared directory has no parent")
            if (!sharedParent.exists() && !sharedParent.mkdirs()) {
                throw IOException("cannot create plugin directory: ${sharedParent.path}")
            }
            val candidate = File(sharedParent, ".${pluginId}.install_${System.nanoTime()}")
            sharedCandidate = candidate
            if (!candidate.mkdirs()) throw IOException("cannot create install candidate: $candidate")
            if (!fileManager.copyDirectory(stagingDir, candidate)) {
                throw IOException("failed to prepare plugin shared directory: $pluginId")
            }

            // 保留运行期数据、源码和未消费的分享文件；插件包中的其他内容按新版本替换。
            listOf("data", "src", ".incoming").forEach { preservedName ->
                val oldContent = File(liveSharedDir, preservedName)
                if (oldContent.exists()) {
                    val newContent = File(candidate, preservedName)
                    val copied = if (oldContent.isDirectory) {
                        if (!newContent.exists() && !newContent.mkdirs()) false
                        else fileManager.copyDirectory(oldContent, newContent)
                    } else {
                        oldContent.copyTo(newContent, overwrite = true)
                        true
                    }
                    if (!copied) throw IOException("failed to preserve plugin content: ${oldContent.path}")
                    if (preservedName == "data") {
                        Logger.d(TAG, Str.get(R.string.user_data_backed_up_userdatadir_abso, oldContent.absolutePath))
                    }
                }
            }

            // 4. 旧共享目录先改名留存，再用完整候选目录替换；提交失败可直接改名恢复。
            if (liveSharedDir.exists()) {
                val backup = File(sharedParent, ".${pluginId}.rollback_${System.nanoTime()}")
                if (!liveSharedDir.renameTo(backup)) {
                    throw IOException("cannot preserve existing plugin directory: $liveSharedDir")
                }
                sharedBackup = backup
            }
            if (!candidate.renameTo(liveSharedDir)) {
                sharedBackup?.let { backup ->
                    if (!backup.renameTo(liveSharedDir)) {
                        Logger.e(TAG, "plugin shared publish and rollback failed; old directory retained at ${backup.path}")
                    } else {
                        sharedBackup = null
                    }
                }
                throw IOException("cannot publish plugin directory: $liveSharedDir")
            }
            sharedPublished = true
            // 5. 构建新镜像但暂留旧镜像，登记与指纹都成功后再提交。
            bundleUpdate = PluginPaths.publishBundle(pluginId, liveSharedDir)
                ?: throw IOException("failed to publish private plugin bundle: $pluginId")

            // 6. 登记与指纹（文件发布成功后才写）
            preferenceManager.registerPluginId(pluginId)

            migratePluginDataVersion(info)

            SecurityUtils.savePluginSignature(pluginId, info.version, file, preferenceManager)
            PluginIntegrity.save(pluginId, preferenceManager)

            bundleUpdate?.commit()
            bundleUpdate = null
            // A DexClassLoader keeps the old dex path and optimized code alive after replacement.
            // Drop the cached loader so any subsequently opened instance loads the published bundle.
            classLoaders.remove(pluginId)

            sharedBackup?.let { backup ->
                if (!fileManager.deleteRecursively(backup)) {
                    Logger.w(TAG, "installed plugin, but could not remove rollback directory: ${backup.path}")
                }
                sharedBackup = null
            }
            Logger.success(TAG, Str.get(R.string.installed_info_name_info_pluginid, info.name, pluginId))
            info

        } catch (e: Exception) {
            Logger.e(TAG, Str.get(R.string.install_failed_e_message, e.message), e)
            // 异常时恢复旧镜像和旧共享目录；失败副本保留并记录路径，绝不先删唯一旧副本。
            val pid = pluginId
            if (pid != null && metadataSnapshotTaken) {
                try {
                    val currentIds = preferenceManager.getRegisteredPluginIds()
                    preferenceManager.setRegisteredPluginIds(
                        if (pid in originalRegisteredIds) currentIds + pid else currentIds - pid
                    )
                    val signature = originalPluginSignature
                    if (signature == null) preferenceManager.removePluginSignature(pid)
                    else preferenceManager.savePluginSignature(pid, signature)
                    val integrityKey = "integrity:$pid"
                    val integritySignature = originalIntegritySignature
                    if (integritySignature == null) preferenceManager.removePluginSignature(integrityKey)
                    else preferenceManager.savePluginSignature(integrityKey, integritySignature)
                    preferenceManager.setPluginIntegrityAccepted(pid, originalAcceptedIntegrity)
                    PluginIntegrity.invalidate(pid)
                } catch (rollbackError: Exception) {
                    Logger.e(TAG, "failed to restore plugin metadata for $pid", rollbackError)
                }
            }
            val oldShared = sharedBackup
            bundleUpdate?.let {
                if (!it.rollback()) Logger.e(TAG, "private plugin bundle rollback failed for $pid")
                bundleUpdate = null
            }
            if (pid != null && oldShared != null && oldShared.exists()) {
                val live = sharedDir
                if (live != null && live.exists() && !fileManager.deleteRecursively(live)) {
                    Logger.e(TAG, "cannot remove failed plugin directory; previous version retained at ${oldShared.path}")
                } else if (live == null || !oldShared.renameTo(live)) {
                    Logger.e(TAG, "cannot restore previous plugin directory; retained at ${oldShared.path}")
                } else {
                    sharedBackup = null
                }
            } else if (pid != null && sharedBackup == null && sharedPublished) {
                // 首次安装失败：没有旧目录可回滚，清掉已发布的新共享目录。
                sharedDir?.let { live ->
                    if (live.exists() && !fileManager.deleteRecursively(live)) {
                        Logger.e(TAG, "failed first install directory retained at ${live.absolutePath}")
                    }
                }
            }
            null
        } finally {
            sharedCandidate?.let { candidate ->
                if (candidate.exists()) fileManager.deleteRecursively(candidate)
            }
            sharedBackup?.let { backup ->
                if (backup.exists()) {
                    Logger.w(TAG, "plugin rollback copy retained for recovery: ${backup.absolutePath}")
                }
            }
            fileManager.deleteRecursively(stagingDir)
            // 清理空的 staging 根目录
            if (stagingRoot.exists() && stagingRoot.listFiles()?.isEmpty() == true) {
                fileManager.deleteRecursively(stagingRoot)
            }
        }
    }

    private fun migratePluginDataVersion(info: PluginInfo) {
        try {
            val pluginDir = File(Constants.PLUGIN_DIR, info.pluginId)
            val pluginContext = PluginContext(context, pluginDir.absolutePath)

            val currentVersion = pluginContext.getDataVersion()
            if (currentVersion == 0) {
                pluginContext.setDataVersion(info.version)
                Logger.d(TAG, Str.get(R.string.first_install_data_version_info_vers, info.version))
            } else if (currentVersion < info.version) {
                Logger.i(TAG, Str.get(R.string.data_migration_currentversion_info_v, currentVersion, info.version))
                pluginContext.setDataVersion(info.version)
            }
        } catch (e: Exception) {
            Logger.e(TAG, Str.get(R.string.data_version_check_failed), e)
        }
    }

    // F-15：安装单飞 —— 同一 pluginId 的并发安装只允许一个，后来的直接丢弃
    //（原先 UI 层只是禁用按钮，多入口并发仍可触发两次安装，第二次会覆盖第一次的结果）
    private val installingIds: MutableSet<String> = ConcurrentHashMap.newKeySet()

    /** 每个插件最近一次安装失败原因；用户主动取消不写入，仓库页据此决定是否弹 Toast。 */
    private val installErrors = ConcurrentHashMap<String, String>()

    fun lastInstallError(pluginId: String): String? = installErrors[pluginId]

    suspend fun installPlugin(file: File, fileName: String): PluginInfo? {
        Logger.enter(TAG, "installPlugin")
        Logger.param(TAG, Str.get(R.string.file), file.absolutePath)

        var inFlightId: String? = null
        // S1：先复制到应用私有目录，验签与解压都只认这份副本。
        // 共享存储上的 TPK 在「验签通过」与「解压」之间可能被其他应用替换，
        // 那就会变成「验的是好包、装的是坏包」，后面还会把好包的指纹记到它头上。
        val stableFile = stageTpkForVerification(file) ?: return null
        return try {
            val meta = readPluginMetaFromTpk(stableFile)
            if (meta == null) {
                Logger.e(TAG, Str.get(R.string.invalid_plugin_json))
                _error.value = Str.get(R.string.invalid_plugin_json)
                return null
            }
            val pluginId = meta.pluginId
            installErrors.remove(pluginId)
            val devIgnore = preferenceManager.isDevIgnoreSignatureEnabled()
            val verification = PluginSignatureVerifier.verify(stableFile)

            var signatureToRecord = ""
            var fingerprintToTrust = ""

            if (!devIgnore) {
                if (verification.status == PluginSignatureStatus.INVALID) {
                    Logger.e(TAG, "tpk signature invalid: ${verification.reason}")
                    _error.value = Str.get(
                        R.string.plugin_install_rejected_invalid,
                        verification.reason
                    )
                    installErrors[pluginId] = _error.value.orEmpty()
                    return null
                }

                val installedSigner = PluginTrustStore.installedSigner(context, pluginId)
                // 防降级：已签名插件不能用一个无签名包覆盖，否则验签边界可以被整体剥掉。
                // 显式记录过的「无签名安装」用 sentinel 表示，避免和「没有记录」混为一谈：
                // 后者（旧版本升级、向导直装、备份恢复）仍然必须走用户确认，不能静默放行。
                if (verification.status == PluginSignatureStatus.UNSIGNED &&
                    installedSigner.isNotEmpty() &&
                    installedSigner != PluginTrustStore.UNSIGNED_SIGNER
                ) {
                    Logger.e(TAG, "refuse unsigned update of signed plugin: $pluginId")
                    _error.value = Str.get(R.string.plugin_install_rejected_unsigned_update)
                    installErrors[pluginId] = _error.value.orEmpty()
                    return null
                }

                val signed = verification.status == PluginSignatureStatus.VALID
                val category = if (signed) {
                    PluginTrustStore.category(context, verification.fingerprint)
                } else {
                    PluginTrustStore.CATEGORY_UNKNOWN
                }
                val trusted = signed && PluginTrustStore.isTrusted(context, verification.fingerprint)
                val signerChanged = signed && installedSigner.isNotEmpty() &&
                    installedSigner != verification.fingerprint

                if (!trusted || signerChanged) {
                    val decision = PluginInstallApproval.request(
                        context,
                        PluginInstallApproval.Request(
                            pluginId = pluginId,
                            name = meta.name,
                            versionName = meta.versionName,
                            category = category,
                            fingerprint = verification.fingerprint,
                            subject = verification.subject,
                            previousFingerprint = installedSigner,
                            signed = signed,
                            trusted = trusted,
                            signerChanged = signerChanged,
                            unsigned = verification.status == PluginSignatureStatus.UNSIGNED
                        )
                    )
                    if (decision == PluginInstallApproval.Decision.CANCEL) {
                        Logger.i(TAG, "install cancelled by user: $pluginId")
                        // 用户主动取消不是失败：仓库页据此不弹错误 Toast。
                        installErrors.remove(pluginId)
                        return null
                    }
                    if (decision == PluginInstallApproval.Decision.TRUST_AND_INSTALL && signed) {
                        fingerprintToTrust = verification.fingerprint
                    }
                }

                if (signed) {
                    signatureToRecord = verification.fingerprint
                } else if (verification.status == PluginSignatureStatus.UNSIGNED) {
                    // 首次安装就是无签名包：记 sentinel，之后任何签名包都要重新确认。
                    signatureToRecord = PluginTrustStore.UNSIGNED_SIGNER
                }
            } else {
                Logger.w(TAG, "dev signature check ignored for $pluginId")
                if (verification.status == PluginSignatureStatus.VALID) {
                    signatureToRecord = verification.fingerprint
                } else if (verification.status == PluginSignatureStatus.UNSIGNED) {
                    signatureToRecord = PluginTrustStore.UNSIGNED_SIGNER
                }
                // 无法验签时 signatureToRecord 保持为空：绝不能清除已有基线，
                // 否则「忽略签名」一次就把防降级能力永久关掉了。
            }

            if (!installingIds.add(pluginId)) {
                Logger.w(TAG, "F-15: plugin '$pluginId' is already installing, drop duplicate trigger")
                return null
            }
            inFlightId = pluginId

            val info = installPluginInternal(stableFile, fileName, expectedPluginId = pluginId)

            if (info != null) {
                // 只有装成功了才写签名记录 / 信任，失败或取消不留下半条状态。
                installErrors.remove(pluginId)
                if (signatureToRecord.isNotEmpty()) {
                    PluginTrustStore.recordInstalledSigner(context, pluginId, signatureToRecord)
                }
                if (fingerprintToTrust.isNotEmpty()) {
                    // 8.txt 第 9 条：信任项按证书主体命名，而不是按某一个插件命名 ——
                    // 同一证书签名的其他插件也会共用这条信任，避免看起来「只有它能信任」。
                    val trustLabel = certificateCommonName(verification.subject)
                        .ifEmpty { meta.name }
                    PluginTrustStore.trust(
                        context,
                        fingerprintToTrust,
                        trustLabel,
                        PluginTrustStore.CATEGORY_CUSTOM
                    )
                }
                checkPluginDependencies(info)
                refreshPlugins()
                notifyWidgetsRefresh()
                Logger.success(TAG, Str.get(R.string.plugin_installed_info_name, info.name))
            } else {
                // 内部失败通常已有具体日志；给仓库页一个可展示的通用原因。
                installErrors.putIfAbsent(pluginId, Str.get(R.string.install_failed))
            }

            info
        } catch (e: Exception) {
            Logger.e(TAG, Str.get(R.string.plugin_install_error), e)
            _error.value = e.message
            inFlightId?.let { installErrors[it] = e.message ?: Str.get(R.string.plugin_install_error) }
            null
        } finally {
            inFlightId?.let { installingIds.remove(it) }
            runCatching { stableFile.delete() }
            Logger.exit(TAG, "installPlugin", System.currentTimeMillis())
        }
    }

    /**
     * q.txt 第 1 条：把已安装的旧示例插件升级到 assets 里的当前版本。
     *
     * 只处理 [BUNDLED_SAMPLE_PLUGIN_IDS]、且满足以下全部条件：
     * - 当前版本低于 assets 里的版本；
     * - assets 包签名有效；
     * - 已安装插件的签名指纹与 assets 包一致。
     *
     * 这样不会覆盖用户自己签名的插件，也不会在启动时弹安装确认框；
     * 示例插件的 `data/` 会由 [installPluginInternal] 备份并恢复。
     */
    suspend fun upgradeBundledSamplePlugins() {
        val assetNames = try {
            context.assets.list(BUNDLED_SAMPLE_ASSET_DIR)
                ?.filter { it.endsWith(Constants.PLUGIN_EXTENSION) }
                ?.sorted()
                ?: emptyList()
        } catch (e: Exception) {
            Logger.w(TAG, "bundled samples: list assets failed: ${e.message}")
            return
        }
        if (assetNames.isEmpty()) return

        val tmpDir = File(context.cacheDir, "bundled_sample_upgrade")
        if (!tmpDir.exists() && !tmpDir.mkdirs()) {
            Logger.w(TAG, "bundled samples: cannot create temp dir ${tmpDir.absolutePath}")
            return
        }

        var upgraded = 0
        for (name in assetNames) {
            val tmp = File(tmpDir, name)
            try {
                context.assets.open("$BUNDLED_SAMPLE_ASSET_DIR/$name").use { input ->
                    tmp.outputStream().use { output -> input.copyTo(output) }
                }
                val meta = readPluginMetaFromTpk(tmp) ?: continue
                if (meta.pluginId !in BUNDLED_SAMPLE_PLUGIN_IDS) continue

                val installedVersion = installedPluginVersion(meta.pluginId)
                // 只升级「已安装」的示例，不把 assets 里的示例顺手装进空设备。
                if (installedVersion <= 0 || !isPluginInstalled(meta.pluginId)) continue
                if (installedVersion >= meta.version) continue

                val verification = PluginSignatureVerifier.verify(tmp)
                if (verification.status != PluginSignatureStatus.VALID) {
                    Logger.w(TAG, "bundled sample ${meta.pluginId}: signature not valid, skip")
                    continue
                }
                val installedSigner = PluginTrustStore.installedSigner(context, meta.pluginId)
                    .ifEmpty { installedSignerFromFiles(meta.pluginId) }
                    .lowercase()
                if (installedSigner != verification.fingerprint) {
                    // 用户改签/换过签名的插件不动；只比签名，不把旧内容当可信。
                    Logger.i(
                        TAG,
                        "bundled sample ${meta.pluginId}: signer changed, skip " +
                            "(installed=${installedSigner.take(16)}…, bundled=${verification.fingerprint.take(16)}…)"
                    )
                    continue
                }
                if (!installingIds.add(meta.pluginId)) continue

                try {
                    val info = installPluginInternal(tmp, name, expectedPluginId = meta.pluginId)
                    if (info != null) {
                        PluginTrustStore.recordInstalledSigner(context, meta.pluginId, verification.fingerprint)
                        if (!PluginTrustStore.isTrusted(context, verification.fingerprint)) {
                            PluginTrustStore.trust(
                                context,
                                verification.fingerprint,
                                certificateCommonName(verification.subject).ifEmpty { meta.name },
                                PluginTrustStore.CATEGORY_CUSTOM
                            )
                        }
                        upgraded++
                        Logger.success(TAG, "bundled sample upgraded: ${meta.pluginId} ${installedVersion} -> ${meta.version}")
                    } else {
                        Logger.w(TAG, "bundled sample upgrade failed: ${meta.pluginId}")
                    }
                } finally {
                    installingIds.remove(meta.pluginId)
                }
            } catch (e: Exception) {
                Logger.w(TAG, "bundled sample ${name}: upgrade failed: ${e.message}")
            } finally {
                runCatching { tmp.delete() }
            }
        }

        if (upgraded > 0) {
            forceRefreshPlugins()
            notifyWidgetsRefresh()
            Logger.success(TAG, "bundled samples upgraded: $upgraded")
        }
    }

    /** 已安装版本优先读私有镜像清单，镜像缺失时退回共享目录。读不到按 0 处理。 */
    private fun installedPluginVersion(pluginId: String): Int {
        val mirror = PluginPaths.bundleDirExact(pluginId)
            ?.let { File(it, Constants.PLUGIN_CONFIG_FILE) }
            ?.takeIf { it.isFile }
        val manifest = mirror ?: File(File(Constants.PLUGIN_DIR, pluginId), Constants.PLUGIN_CONFIG_FILE)
        val json = runCatching { manifest.readText() }.getOrNull() ?: return 0
        return PluginInfo.fromJson(json)?.version ?: 0
    }

    /**
     * 升级早期安装的示例时，信任表里可能没有「已安装签名」记录（该记录从 7.1.0
     * 才开始写）。这里回退到共享目录里的 JAR 签名块，只取证书指纹用于比对；
     * 不把目录内容当成已验签 —— 真正执行的仍然是 assets 里验过签的新包。
     */
    private fun installedSignerFromFiles(pluginId: String): String {
        val metaDir = File(File(Constants.PLUGIN_DIR, pluginId), "META-INF")
        if (!metaDir.isDirectory) return ""
        val block = metaDir.listFiles()?.firstOrNull { file ->
            file.isFile && (
                file.name.endsWith(".RSA", ignoreCase = true) ||
                    file.name.endsWith(".DSA", ignoreCase = true) ||
                    file.name.endsWith(".EC", ignoreCase = true)
            )
        } ?: return ""
        return try {
            val certificates = block.inputStream().use { input ->
                java.security.cert.CertificateFactory.getInstance("X.509")
                    .generateCertificates(input)
            }
            val fingerprints = certificates.mapNotNull { certificate ->
                runCatching { PluginSignerCertificate.fingerprint(certificate) }.getOrNull()
            }.distinct()
            if (fingerprints.size == 1) fingerprints.first() else ""
        } catch (e: Exception) {
            Logger.w(TAG, "bundled sample ${pluginId}: read installed signer failed: ${e.message}")
            ""
        }
    }

    /**
     * 把待安装 TPK 复制到应用私有 cache 目录，作为「验签 + 解压」的唯一来源。
     *
     * 共享存储上的文件随时可能被第三方改写；私有目录只有本应用可写，
     * 复制一次之后这份副本的内容就不会再变（TOCTOU 收口）。
     */
    private fun stageTpkForVerification(source: File): File? {
        return try {
            val dir = File(context.cacheDir, "tpk_verify")
            if (!dir.isDirectory && !dir.mkdirs()) throw java.io.IOException("cannot create TPK verification directory")
            val target = File(dir, "verify_${System.currentTimeMillis()}_${System.nanoTime()}.tpk")
            val staging = File(dir, ".${target.name}.${java.util.UUID.randomUUID()}.part")
            try {
                source.inputStream().use { input ->
                    staging.outputStream().use { output ->
                        input.copyTo(output)
                        output.flush()
                    }
                }
                if (staging.length() != source.length() || !staging.renameTo(target)) {
                    throw java.io.IOException("cannot publish staged TPK")
                }
            } finally {
                if (staging.exists()) staging.delete()
            }
            Logger.d(TAG, "tpk staged for verification: ${target.absolutePath} (${target.length()} bytes)")
            target
        } catch (e: Exception) {
            Logger.e(TAG, "failed to stage tpk for verification: ${e.message}", e)
            _error.value = Str.get(R.string.install_failed)
            null
        }
    }

    private fun checkPluginDependencies(info: PluginInfo) {
        if (info.dependencies.isNotEmpty()) {
            Logger.i(TAG, Str.get(R.string.plugin_info_name_dependencies_info_d, info.name, info.dependencies.joinToString()))
            val installedIds = _installedPluginIds.value
            val missingDeps = info.dependencies.filter { !installedIds.contains(it) }
            if (missingDeps.isNotEmpty()) {
                Logger.w(TAG, Str.get(R.string.missing_dependencies_missingdeps_joi, missingDeps.joinToString()))
            }
        }
    }

    suspend fun installPluginsBatch(files: List<File>): List<PluginInfo> {
        val installed = mutableListOf<PluginInfo>()
        files.forEach { file ->
            installPlugin(file, file.name)?.let { installed.add(it) }
        }
        return installed
    }

    suspend fun installPluginFromFile(filePath: String): PluginInfo? {
        val file = File(filePath)
        if (!file.exists()) {
            Logger.e(TAG, Str.get(R.string.file_not_found_filepath, filePath))
            return null
        }
        return installPlugin(file, file.name)
    }

    // ==================== 插件卸载 ====================

    suspend fun uninstallPlugin(pluginId: String): Boolean {
        Logger.action(TAG, Str.get(R.string.uninstall_plugin), pluginId)

        if (!pluginId.isValidPluginId()) {
            Logger.e(TAG, Str.get(R.string.invalid_plugin_id_format_pluginid, pluginId))
            return false
        }

        if (isBackendRunning(pluginId)) {
            stopBackend(pluginId)
        }

        return try {
            val pluginDir = File(Constants.PLUGIN_DIR, pluginId)
            val optDir = File(context.codeCacheDir, "opt/$pluginId")

            try {
                val pluginContext = PluginContext(context, pluginDir.absolutePath)
                pluginContext.deleteAllPluginData()
                Logger.d(TAG, Str.get(R.string.plugin_data_cleared_pluginid, pluginId))
            } catch (e: Exception) {
                Logger.w(TAG, Str.get(R.string.failed_to_clear_data_e_message, e.message))
            }

            val result = fileManager.deleteRecursively(pluginDir)
            fileManager.deleteRecursively(optDir)

            val removed = result || !pluginDir.exists()
            if (removed) {
                // P0-3/P0-1：私有镜像与安装登记一起清掉
                PluginPaths.deleteBundle(pluginId)
                preferenceManager.unregisterPluginId(pluginId)
                installErrors.remove(pluginId)
                classLoaders.remove(pluginId)
                pluginInstances.remove(pluginId)
                PluginIntegrity.invalidate(pluginId)
                pluginInstancesByKey.entries.removeAll { pluginIdOfInstance(it.key) == pluginId }
                removePluginWebViewsOf(pluginId)
                // B-50：连带清掉该插件在事件总线上的监听器与粘性事件
                com.UIN.Tool.core.plugin.PluginEventBus.removePlugin(pluginId)
                preferenceManager.removePluginSignature(pluginId)
                PluginTrustStore.forgetInstalledSigner(context, pluginId)
                SecurityUtils.removePluginIntegrity(pluginId, preferenceManager)
                refreshPlugins()
                notifyWidgetsRefresh()
                Logger.success(TAG, Str.get(R.string.plugin_uninstalled_pluginid, pluginId))
            }
            removed
        } catch (e: Exception) {
            Logger.e(TAG, Str.get(R.string.plugin_uninstall_failed), e)
            _error.value = e.message
            false
        }
    }

    suspend fun uninstallPluginsBatch(pluginIds: List<String>): List<String> {
        val successList = mutableListOf<String>()
        pluginIds.forEach { pluginId ->
            if (uninstallPlugin(pluginId)) {
                successList.add(pluginId)
            }
        }
        return successList
    }

    // ==================== 插件更新 ====================

    /** 把旧插件目录中的用户数据（data）合并进新目录。 */
    private fun preserveUserData(oldDir: File, newDir: File) {
        try {
            val oldData = File(oldDir, "data")
            val newData = File(newDir, "data")
            if (oldData.exists()) {
                if (!newData.exists()) newData.mkdirs()
                oldData.listFiles()?.forEach { file ->
                    val target = File(newData, file.name)
                    if (file.isDirectory) {
                        fileManager.copyDirectory(file, target)
                    } else {
                        file.copyTo(target, overwrite = true)
                    }
                }
                Logger.d(TAG, Str.get(R.string.user_data_preserved_during_update))
            }
        } catch (e: Exception) {
            Logger.w(TAG, Str.get(R.string.failed_to_preserve_user_data_e_me, e.message))
        }
    }

    // ==================== 插件导出 ====================

    suspend fun exportPlugin(pluginId: String, destFile: File): Boolean {
        if (!pluginId.isValidPluginId()) {
            Logger.e(TAG, Str.get(R.string.invalid_plugin_id_format_pluginid, pluginId))
            return false
        }
        val pluginDir = getPluginDirFile(pluginId)
        if (pluginDir == null || !pluginDir.exists()) {
            Logger.e(TAG, Str.get(R.string.plugin_dir_not_found))
            return false
        }
        return fileManager.zipDirectory(pluginDir, destFile)
    }

    suspend fun exportPluginsBatch(pluginIds: List<String>, destDir: File): List<String> {
        val successList = mutableListOf<String>()
        destDir.mkdirs()
        pluginIds.forEach { pluginId ->
            val destFile = File(destDir, "$pluginId.tpk")
            if (exportPlugin(pluginId, destFile)) {
                successList.add(pluginId)
            }
        }
        return successList
    }

    // ==================== 插件运行 ====================

    /** B4：plugin.json 与安装时不一致 → 详情页提示。 */
    fun isPluginManifestChanged(pluginId: String): Boolean =
        PluginIntegrity.isManifestChanged(pluginId, preferenceManager)

    /**
     * P0-2：当前是否阻止加载。任何文件变化/无法验证都阻止，
     * 直到用户加载时选择「忽略」并记录当前指纹。
     */
    fun isPluginLoadBlocked(pluginId: String): Boolean =
        PluginIntegrity.isLoadBlocked(pluginId, preferenceManager)

    /** P0-2：用户确认「忽略」风险提示，记录当前指纹。 */
    fun acceptPluginIntegrity(pluginId: String): Boolean =
        PluginIntegrity.acceptCurrentState(pluginId, preferenceManager)

    /** B4：插件文件在安装后被改过 → 列表/详情打「已修改」角标。 */
    fun isPluginModified(pluginId: String): Boolean =
        PluginIntegrity.isModified(pluginId, preferenceManager)

    fun openPlugin(pluginId: String, context: Context) {
        Logger.action(TAG, Str.get(R.string.open_plugin), pluginId)
        val info = getPluginInfo(pluginId)
        if (info == null) {
            AppToast.show(context, Str.get(R.string.plugin_not_found_pluginid, pluginId))
            return
        }

        // P0-2：不在入口处静默拒绝。统一由 PluginHostActivity 弹
        //「忽略 / 卸载 / 退出」三选一，任何入口都能看到风险并自行决定。
        val intent = Intent(context, PluginHostActivity::class.java)
        intent.putExtra(PluginHostActivity.EXTRA_PLUGIN_ID, pluginId)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    // ==================== 插件视图加载（原生插件） ====================

    fun getPluginViewSync(pluginId: String, context: Context, container: ViewGroup?, forceNewInstance: Boolean = false, instanceKey: String? = null, finishSink: ((Bundle) -> Unit)? = null): View? {
        Logger.enter(TAG, "getPluginViewSync")
        Logger.param(TAG, "pluginId", pluginId)

        val info = getPluginInfo(pluginId) ?: return null

        if (info.uiType == "web") {
            Logger.d(TAG, Str.get(R.string.web_plugins_handled_by))
            return null
        }

        if (PluginIntegrity.isLoadBlocked(pluginId, preferenceManager)) {
            Logger.e(TAG, "plugin integrity check failed, refuse to load view: $pluginId")
            return null
        }

        try {
            var classLoader = classLoaders[pluginId]

            if (classLoader == null) {
                // P0-3：dex 从应用私有镜像加载，共享目录里的 plugin.dex 被替换不影响宿主。
                val dexFile = PluginPaths.dexFile(pluginId)
                if (!dexFile.exists()) {
                    Logger.e(TAG, Str.get(R.string.dex_file_not_found_dexfile_absolutep, dexFile.absolutePath))
                    return null
                }

                val optDir = File(context.codeCacheDir, "opt/$pluginId")
                optDir.mkdirs()

                classLoader = DexClassLoader(
                    dexFile.absolutePath,
                    optDir.absolutePath,
                    null,
                    context.classLoader
                )
                classLoaders[pluginId] = classLoader
                Logger.success(TAG, Str.get(R.string.dexclassloader_created))
            }

            // 多开时每个实例键有独立 PluginInterface；默认单实例复用 pluginId 实例
            val instanceLookupKey = if (instanceKey != null) instanceKey else pluginId
            var plugin = pluginInstancesByKey[instanceLookupKey]?.get()

            if (forceNewInstance || plugin == null) {
                // 开发者选项开启的「原生插件多开」：每次新建 PluginInterface 实例。
                // classLoader 保持共享，实例与 View 相互独立。
                val clazz = classLoader.loadClass(info.mainClass)
                plugin = clazz.newInstance() as PluginInterface
                pluginInstancesByKey[instanceLookupKey] = WeakReference(plugin)
                Logger.success(TAG, Str.get(R.string.plugin_instantiated))
            }
            // 兼容旧调用：无 instanceKey（单实例）时同步更新旧 pluginInstances 表
            if (instanceKey == null) {
                pluginInstances[pluginId] = WeakReference(plugin)
            }

            val pluginDir = PluginPaths.sharedDir(pluginId)
            // 存储不再需要声明：相对路径锁在插件 data/，绝对路径由 PluginContext
            // 限制在共享外部存储根目录内。
            val pluginContext = PluginContext(context, pluginDir.absolutePath) { true }

            // 会话回执：只在真正启动会话时注入，缓存/数据查询场景拿不到回调
            pluginContext.onFinish = finishSink

            val view = plugin.onCreateView(pluginContext, container, null)

            if (view != null) {
                Logger.success(TAG, Str.get(R.string.plugin_view_created))
            } else {
                Logger.e(TAG, Str.get(R.string.plugin_view_creation_failed))
            }

            return view

        } catch (e: ClassNotFoundException) {
            Logger.e(TAG, Str.get(R.string.main_class_not_found_info_mainclass, info.mainClass), e)
            return null
        } catch (e: Exception) {
            Logger.e(TAG, Str.get(R.string.native_plugin_load_error_2), e)
            return null
        } finally {
            Logger.exit(TAG, "getPluginViewSync", System.currentTimeMillis())
        }
    }

    fun getPluginInstance(pluginId: String): PluginInterface? {
        return pluginInstances[pluginId]?.get()
    }

    /** 按「实例键」获取原生插件实例（多开隔离）。无实例键时回退到 pluginId 共享实例。 */
    fun getPluginInstanceByKey(instanceKey: String): PluginInterface? {
        return pluginInstancesByKey[instanceKey]?.get() ?: pluginInstances[pluginIdOfInstance(instanceKey)]?.get()
    }

    /** 详情页/文件树用：共享工作目录（脚本、数据、归档都在这里），没有时退回私有镜像。 */
    fun getPluginDirFile(pluginId: String): File? {
        val shared = PluginPaths.sharedDir(pluginId)
        if (shared.exists()) return shared
        val bundle = PluginPaths.bundleDir(pluginId)
        return bundle.takeIf { it.exists() }
    }

    /** 详情页显示/编辑的权威清单（私有镜像优先）。 */
    fun getPluginManifestFile(pluginId: String): File? =
        PluginPaths.manifestFile(pluginId).takeIf { it.isFile }

    /**
     * 7.1.0 / P0-1 + P0-3：开发者向导重新生成项目后，等同一次本地安装。
     *
     * 向导把工程直接写在共享插件目录里（同时保留 `src/` 以便继续编辑），
     * 不走 [installPlugin]（那会用 tpk 覆盖整个目录、删掉源码）。这里只做
     * 安装该做的事：重建私有镜像、登记、重写基线指纹、刷新列表。
     */
    fun registerGeneratedPlugin(pluginId: String): Boolean {
        if (!pluginId.isValidPluginId()) return false
        if (!PluginPaths.mirrorFromShared(pluginId)) {
            Logger.e(TAG, "failed to mirror generated plugin: $pluginId")
            return false
        }
        preferenceManager.registerPluginId(pluginId)
        PluginIntegrity.invalidate(pluginId)
        PluginIntegrity.save(pluginId, preferenceManager)
        refreshPlugins()
        Logger.i(TAG, "generated plugin registered: $pluginId")
        return true
    }

    /**
     * 备份恢复完成后重建私有镜像并重写指纹。
     *
     * 恢复备份是用户主动动作，备份里的目录视为已安装；镜像重建失败的插件
     * 不进入登记表，避免列表里出现一个加载不了的空壳。
     */
    fun syncPluginBundlesAfterRestore(): Boolean {
        val root = File(Constants.PLUGIN_DIR)
        val children = try {
            root.listFiles()
        } catch (e: Exception) {
            Logger.e(TAG, "failed to list restored plugin dir", e)
            null
        }
        if (children == null) {
            // 读不到目录就保持原登记表不动，避免一次失败的扫描把已装插件清空。
            Logger.w(TAG, "restored plugin dir not readable, skip bundle sync")
            refreshPlugins()
            return false
        }
        val fromBackup = children.asSequence()
            .filter { it.isDirectory && !it.name.startsWith(".") }
            .filter { it.name.isValidPluginId() }
            .filter { File(it, Constants.PLUGIN_CONFIG_FILE).isFile }
            .map { it.name }
            .toSet()
        val previouslyRegistered = preferenceManager.getRegisteredPluginIds()
        val updates = mutableListOf<PluginPaths.BundleUpdate>()
        try {
            fromBackup.forEach { pluginId ->
                val update = PluginPaths.publishBundle(pluginId, PluginPaths.sharedDir(pluginId))
                    ?: throw IOException("failed to rebuild restored plugin bundle: $pluginId")
                updates += update
            }
            preferenceManager.setRegisteredPluginIds(fromBackup)
            preferenceManager.markPluginRegistryInitialized()
            // H-4：恢复后要求用户确认当前内容，不把恢复包自动写成可信基线。
            fromBackup.forEach { PluginIntegrity.invalidate(it) }
            refreshPlugins()
            notifyWidgetsRefresh()
            Logger.i(TAG, "restored plugin bundles: ${fromBackup.size}")
            updates.forEach { it.commit() }
            (previouslyRegistered - fromBackup).forEach(PluginPaths::deleteBundle)
            return true
        } catch (e: Exception) {
            updates.asReversed().forEach { update ->
                if (!update.rollback()) Logger.e(TAG, "failed to roll back a restored plugin bundle")
            }
            runCatching { preferenceManager.setRegisteredPluginIds(previouslyRegistered) }
                .onFailure { Logger.e(TAG, "failed to restore previous plugin registry", it) }
            (fromBackup + previouslyRegistered).forEach { PluginIntegrity.invalidate(it) }
            Logger.e(TAG, "failed to synchronize restored plugin bundles", e)
            refreshPlugins()
            return false
        }
    }

    // ==================== 获取插件数据存储 ====================

    fun getPluginDataContext(pluginId: String): PluginContext? {
        if (!isPluginInstalled(pluginId)) {
            Logger.w(TAG, Str.get(R.string.plugin_not_installed_pluginid, pluginId))
            return null
        }
        val pluginDir = PluginPaths.sharedDir(pluginId)
        return PluginContext(context, pluginDir.absolutePath)
    }

    fun getPluginDataVersion(pluginId: String): Int {
        val pctx = getPluginDataContext(pluginId) ?: return 0
        return pctx.getDataVersion()
    }

    fun getPluginStorageStats(pluginId: String): PluginContext.StorageStats? {
        val pctx = getPluginDataContext(pluginId) ?: return null
        return pctx.getStorageStats()
    }

    // ==================== 搜索和分类 ====================

    fun searchPlugins(keyword: String): List<PluginInfo> {
        if (keyword.isEmpty()) return _plugins.value
        val lower = keyword.lowercase()
        return _plugins.value.filter {
            it.name.lowercase().contains(lower) ||
            it.pluginId.lowercase().contains(lower) ||
            it.description.lowercase().contains(lower) ||
            it.author.lowercase().contains(lower) ||
            it.category.lowercase().contains(lower)
        }
    }

    fun getPluginsByCategory(category: String): List<PluginInfo> {
        return if (category == Str.get(R.string.all)) _plugins.value else _plugins.value.filter { it.displayCategory() == category }
    }

    fun getAllCategories(): List<String> {
        val categories = mutableSetOf(Str.get(R.string.all), Str.get(R.string.uncategorized))
        _plugins.value.forEach { categories.add(it.displayCategory()) }
        return categories.toList()
    }

    fun updatePluginCategory(pluginId: String, newCategory: String): Boolean {
        val plugin = getPluginInfo(pluginId) ?: return false
        // D-41：本地化「未分类」/空串统一存回稳定 key，避免把 UI 文案持久化成数据
        val normalizedCategory = if (newCategory.isBlank() || newCategory == Str.get(R.string.uncategorized)) {
            com.UIN.Tool.domain.model.PluginInfo.CATEGORY_UNCATEGORIZED
        } else {
            newCategory
        }
        val updated = plugin.copy(category = normalizedCategory)
        val pluginDir = PluginPaths.sharedDir(pluginId)
        val jsonFile = File(pluginDir, Constants.PLUGIN_CONFIG_FILE)
        val bundleJson = PluginPaths.manifestFile(pluginId)
        val originalIntegritySignature = preferenceManager.getPluginSignature("integrity:$pluginId")
        val replacements = mutableListOf<Pair<File, File?>>()

        fun publishManifest(target: File) {
            val parent = target.parentFile ?: throw java.io.IOException("manifest has no parent")
            if (!parent.isDirectory && !parent.mkdirs()) throw java.io.IOException("cannot create manifest directory")
            if (target.exists() && !target.isFile) throw java.io.IOException("manifest target is not a file")
            val temp = File(parent, ".${target.name}.${java.util.UUID.randomUUID()}.tmp")
            val backup = File(parent, ".${target.name}.${java.util.UUID.randomUUID()}.old")
            try {
                temp.writeText(updated.toJson())
                val hadTarget = target.exists()
                if (hadTarget && !target.renameTo(backup)) throw java.io.IOException("cannot preserve manifest")
                if (!temp.renameTo(target)) {
                    if (hadTarget && !backup.renameTo(target)) {
                        throw java.io.IOException("cannot publish manifest; previous copy retained at ${backup.path}")
                    }
                    throw java.io.IOException("cannot publish manifest: ${target.path}")
                }
                replacements += target to backup.takeIf { hadTarget }
            } finally {
                if (temp.exists()) temp.delete()
            }
        }

        fun rollbackManifest(target: File, backup: File?) {
            if (backup == null) {
                target.delete()
                return
            }
            val failed = File(target.parentFile, ".${target.name}.${java.util.UUID.randomUUID()}.failed")
            if (target.exists() && !target.renameTo(failed)) throw java.io.IOException("cannot move failed manifest")
            if (!backup.renameTo(target)) {
                if (failed.exists()) failed.renameTo(target)
                throw java.io.IOException("cannot restore manifest: ${backup.path}")
            }
            failed.delete()
        }
        return try {
            // 私有镜像是权威副本；共享副本同步一份，后端/README 读到的仍是同一份声明。
            publishManifest(bundleJson)
            if (pluginDir.exists()) {
                publishManifest(jsonFile)
            }
            // 分类属于宿主管理的元数据，写完要更新指纹，否则下次启动会被判成清单被改。
            PluginIntegrity.save(pluginId, preferenceManager)
            replacements.forEach { (_, backup) -> backup?.delete() }
            refreshPlugins()
            true
        } catch (e: Exception) {
            replacements.asReversed().forEach { (target, backup) ->
                runCatching { rollbackManifest(target, backup) }
                    .onFailure { Logger.e(TAG, "failed to roll back category manifest ${target.path}", it) }
            }
            runCatching {
                if (originalIntegritySignature == null) preferenceManager.removePluginSignature("integrity:$pluginId")
                else preferenceManager.savePluginSignature("integrity:$pluginId", originalIntegritySignature)
            }.onFailure { Logger.e(TAG, "failed to restore plugin integrity signature", it) }
            PluginIntegrity.invalidate(pluginId)
            Logger.e(TAG, Str.get(R.string.failed_to_update_category), e)
            false
        }
    }

    // ==================== 动态快捷方式 ====================

        // ==================== 动态快捷方式已移除，改为 shortcuts.xml 静态快捷方式 ====================

    // ==================== 小部件刷新 ====================

    private fun notifyWidgetsRefresh() {
        try {
            val intent = Intent("com.UIN.Tool.REFRESH_WIDGET").setPackage(context.packageName)
            context.sendBroadcast(intent)
            val intent1x1 = Intent("com.UIN.Tool.REFRESH_WIDGET_1x1").setPackage(context.packageName)
            context.sendBroadcast(intent1x1)
            Logger.i(TAG, Str.get(R.string.widget_refresh_notification_sent))
        } catch (e: Exception) {
            Logger.e(TAG, Str.get(R.string.failed_to_notify_widget_refresh), e)
        }
    }

    fun refreshAndNotifyWidgets() {
        refreshPlugins()
        notifyWidgetsRefresh()
    }

    // ==================== 生命周期管理 ====================

    /**
     * 生命周期回调，均按「实例键」隔离（多开支持）。
     * 原生插件实例仍以插件 ID 共享（默认单实例；开发者选项开启后由宿主自行创建新实例）。
     */
    fun onPluginResume(instanceKey: String) {
        getPluginInstanceByKey(instanceKey)?.onResume()
        getPluginWebView(instanceKey)?.let {
            it.evaluateJavascript("if(window.dispatchEvent) window.dispatchEvent(new Event('resume'));", null)
            it.onResume()
            it.resumeTimers()
        }
    }

    fun onPluginPause(instanceKey: String) {
        getPluginInstanceByKey(instanceKey)?.onPause()
        getPluginWebView(instanceKey)?.let {
            it.evaluateJavascript("if(window.dispatchEvent) window.dispatchEvent(new Event('pause'));", null)
            it.onPause()
            it.pauseTimers()
        }
    }

    fun onPluginDestroy(instanceKey: String) {
        val pluginId = pluginIdOfInstance(instanceKey)
        // 仅销毁当前实例键对应的原生实例，不影响同插件其他多开实例
        pluginInstancesByKey.remove(instanceKey)?.get()?.onDestroy()
        if (pluginInstancesByKey.keys.none { pluginIdOfInstance(it) == pluginId }) {
            getPluginInstance(pluginId)?.onDestroy()
            pluginInstances.remove(pluginId)
        }
        getPluginWebView(instanceKey)?.let {
            it.evaluateJavascript("if(window.dispatchEvent) window.dispatchEvent(new Event('destroy'));", null)
            it.loadUrl("about:blank")
            it.clearHistory()
            it.clearCache(true)
            it.destroy()
        }
        removePluginWebView(instanceKey)
        // classLoader 在最后一个实例销毁后才回收（同一 dex 可被多开实例共享）
        if (pluginInstancesByKey.keys.none { pluginIdOfInstance(it) == pluginId }) {
            classLoaders.remove(pluginId)
        }
    }

    fun onPluginBackPressed(instanceKey: String): Boolean {
        val pluginId = pluginIdOfInstance(instanceKey)
        val plugin = getPluginInstanceByKey(instanceKey)
        if (plugin?.onBackPressed() == true) return true
        getPluginWebView(instanceKey)?.let {
            if (it.canGoBack()) {
                it.goBack()
                return true
            }
        }
        return false
    }

    // ==================== Termux 后端管理 ====================

    fun hasBackend(pluginId: String): Boolean {
        val info = getPluginInfo(pluginId)
        val result = info?.hasBackend() == true
        Logger.d(TAG, "hasBackend($pluginId) = $result")
        return result
    }

    fun getBackendType(pluginId: String): String {
        return getPluginInfo(pluginId)?.backend ?: ""
    }

    fun isBackendRunning(pluginId: String): Boolean {
        return PluginBackendManager.isAnyBackendRunningForPlugin(pluginId)
    }

    fun getBackendPort(pluginId: String): Int {
        return PluginBackendManager.getPort(pluginId)
    }

    // ==================== ✅ startBackend 带详细日志 ====================

    fun startBackend(pluginId: String, callback: (Boolean, Int, String?) -> Unit) {
        Logger.d(TAG, "========================================")
        Logger.d(TAG, Str.get(R.string.pluginmanager_startbackend_called))
        Logger.d(TAG, "📦 pluginId: $pluginId")
        Logger.d(TAG, Str.get(R.string.time_system_currenttimemillis, System.currentTimeMillis()))
        
        val info = getPluginInfo(pluginId)
        Logger.d(TAG, "📌 info == null: ${info == null}")
        
        if (info == null) {
            Logger.e(TAG, Str.get(R.string.plugin_not_found_pluginid_2, pluginId))
            callback(false, 0, Str.get(R.string.plugin_does_not_exist))
            return
        }
        
        Logger.d(TAG, "📌 info.name: ${info.name}")
        Logger.d(TAG, "📌 info.hasBackend(): ${info.hasBackend()}")
        Logger.d(TAG, "📌 info.backend: '${info.backend}'")
        Logger.d(TAG, "📌 info.backendEntry: '${info.backendEntry}'")
        Logger.d(TAG, "📌 info.backendPort: ${info.backendPort}")
        Logger.d(TAG, "📌 info.backendAutoStart: ${info.backendAutoStart}")
        Logger.d(TAG, "========================================")
        
        if (!info.hasBackend()) {
            Logger.w(TAG, Str.get(R.string.plugin_has_no_backend_configured))
            callback(false, 0, Str.get(R.string.plugin_has_no_backend_configured_2))
            return
        }

        Logger.i(TAG, Str.get(R.string.conditions_met_calling))
        
        Thread {
            try {
                Logger.d(TAG, Str.get(R.string.calling_pluginbackendmanager))
                val startTime = System.currentTimeMillis()
                val success = PluginBackendManager.startBackend(context, info)
                val elapsed = System.currentTimeMillis() - startTime
                val port = if (success) PluginBackendManager.getPort(pluginId) else 0
                val error = if (success) null else (SharedSupervisor.lastError ?: Str.get(R.string.start_failed))
                
                Logger.d(TAG, Str.get(R.string.start_result_success_success_port_po, success, port, error, elapsed))
                
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    callback(success, port, error)
                }
            } catch (e: Exception) {
                Logger.e(TAG, Str.get(R.string.backend_start_error_e_message, e.message), e)
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    callback(false, 0, e.message)
                }
            }
        }.start()
    }

    /**
     * 按后端实例键启动后端：
     * key 由调用方（宿主 Activity）根据共享/独立端口模式决定——
     * 共享端口模式传插件 ID（多实例共享同一端口/进程）；
     * 独立端口模式传实例键（各实例独立端口/进程）。
     */
    fun startBackendFor(pluginId: String, key: String, callback: (Boolean, Int, String?) -> Unit) {
        Logger.d(TAG, "========================================")
        Logger.d(TAG, Str.get(R.string.pluginmanager_startbackend_called))
        Logger.d(TAG, "📦 pluginId: $pluginId")
        Logger.d(TAG, "🔑 backendKey: $key")

        val info = getPluginInfo(pluginId)
        Logger.d(TAG, "📌 info == null: ${info == null}")

        if (info == null) {
            Logger.e(TAG, Str.get(R.string.plugin_not_found_pluginid_2, pluginId))
            callback(false, 0, Str.get(R.string.plugin_does_not_exist))
            return
        }

        if (!info.hasBackend()) {
            Logger.w(TAG, Str.get(R.string.plugin_has_no_backend_configured))
            callback(false, 0, Str.get(R.string.plugin_has_no_backend_configured_2))
            return
        }

        Logger.i(TAG, Str.get(R.string.conditions_met_calling))

        Thread {
            try {
                Logger.d(TAG, Str.get(R.string.calling_pluginbackendmanager))
                val startTime = System.currentTimeMillis()
                val success = PluginBackendManager.startBackendInstance(context, info, key)
                val elapsed = System.currentTimeMillis() - startTime
                val port = if (success) PluginBackendManager.getPort(key) else 0
                val error = if (success) null else (SharedSupervisor.lastError ?: Str.get(R.string.start_failed))

                Logger.d(TAG, Str.get(R.string.start_result_success_success_port_po, success, port, error, elapsed))

                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    callback(success, port, error)
                }
            } catch (e: Exception) {
                Logger.e(TAG, Str.get(R.string.backend_start_error_e_message, e.message), e)
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    callback(false, 0, e.message)
                }
            }
        }.start()
    }

    fun stopBackend(pluginId: String) {
        // 独立端口多开：插件级停止 = 停该插件名下全部实例键的后端
        PluginBackendManager.stopBackendsOfPlugin(pluginId)
    }

    /** 独立端口多开：实例持有自己的后端键（每成功启动一个实例后端调用一次） */
    fun acquireBackend(key: String) {
        PluginBackendManager.acquireHold(key)
    }

    /** 共享端口模式：插件实例释放共享后端（最后一个实例关闭时停止后端） */
    fun releaseBackend(key: String) {
        PluginBackendManager.releaseHold(key)
    }

    fun stopAllBackends() {
        PluginBackendManager.stopAllBackends()
    }

    fun callBackendApi(
        pluginId: String,
        path: String,
        method: String = "GET",
        body: String? = null,
        callback: (Boolean, String?) -> Unit
    ) {
        PluginBackendManager.callApi(pluginId, path, method, body, callback)
    }

    // ==================== 插件说明通知管理 ====================

    fun isPluginNoticeIgnored(pluginId: String): Boolean {
        val prefs = context.getSharedPreferences("plugin_notices", Context.MODE_PRIVATE)
        return prefs.getBoolean("notice_$pluginId", false)
    }

    fun setPluginNoticeIgnored(pluginId: String, ignored: Boolean) {
        val prefs = context.getSharedPreferences("plugin_notices", Context.MODE_PRIVATE)
        prefs.edit().putBoolean("notice_$pluginId", ignored).apply()
    }

    fun clearAllPluginNoticeIgnored() {
        val prefs = context.getSharedPreferences("plugin_notices", Context.MODE_PRIVATE)
        prefs.edit().clear().apply()
    }

    // ==================== 清理 ====================

    fun refreshWorkFolder() {
        Logger.i(TAG, Str.get(R.string.refreshing_work_dir_preferencemanage, preferenceManager.getWorkFolder()))
        refreshPlugins()
    }

    // ==================== 多开设置 ====================

    fun isNativeMultiInstanceEnabled(): Boolean = preferenceManager.isNativeMultiInstanceEnabled()

    fun setNativeMultiInstanceEnabled(enabled: Boolean) {
        preferenceManager.setNativeMultiInstanceEnabled(enabled)
    }

    fun isSharedSessionRetainEnabled(): Boolean = preferenceManager.isSharedSessionRetainEnabled()

    fun setSharedSessionRetainEnabled(enabled: Boolean) {
        preferenceManager.setSharedSessionRetainEnabled(enabled)
    }

    fun isDevIgnoreSignatureEnabled(): Boolean = preferenceManager.isDevIgnoreSignatureEnabled()

    fun setDevIgnoreSignatureEnabled(enabled: Boolean) {
        preferenceManager.setDevIgnoreSignatureEnabled(enabled)
    }

    // ==================== 原生插件活动实例追踪 ====================

    /**
     * 记录某个原生插件正在宿主 Activity 中运行（默认单实例时由此判断是否“已在运行”，
     * 从而让第二次打开直接结束，避免重复挂载同一个 View）。
     */
    fun onNativePluginStarted(pluginId: String, instanceKey: String) {
        activeNativeInstances[pluginId] = instanceKey
    }

    fun onNativePluginStopped(instanceKey: String) {
        activeNativeInstances.entries.removeAll { it.value == instanceKey }
    }

    /** 该原生插件当前是否已有存活实例（默认单实例时用于去重） */
    fun isNativePluginActive(pluginId: String): Boolean {
        return activeNativeInstances.containsKey(pluginId)
    }
}
