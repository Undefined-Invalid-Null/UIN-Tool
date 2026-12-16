// app/src/main/java/com/UIN/Tool/ui/viewmodel/RepoViewModel.kt
package com.UIN.Tool.ui.viewmodel

import com.UIN.Tool.R
import com.UIN.Tool.utils.Str
import com.UIN.Tool.utils.AppToast
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.UIN.Tool.core.di.ServiceLocator
import com.UIN.Tool.data.remote.GitHubApiService
import com.UIN.Tool.domain.model.RepoPluginInfo
import com.UIN.Tool.domain.model.SourceInfo
import com.UIN.Tool.domain.repository.IPluginRepository
import com.UIN.Tool.log.Logger
import com.UIN.Tool.plugin.PluginManager
import com.UIN.Tool.constants.AppConstants as Constants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap

class RepoViewModel : ViewModel() {

    companion object {
        private const val TAG = "RepoViewModel"
    }

    private val _uiState = MutableStateFlow(RepoUiState())
    val uiState: StateFlow<RepoUiState> = _uiState.asStateFlow()

    private val _plugins = MutableStateFlow<List<RepoPluginInfo>>(emptyList())
    val plugins: StateFlow<List<RepoPluginInfo>> = _plugins.asStateFlow()

    private val _filteredPlugins = MutableStateFlow<List<RepoPluginInfo>>(emptyList())
    val filteredPlugins: StateFlow<List<RepoPluginInfo>> = _filteredPlugins.asStateFlow()

    private val _installStates = MutableStateFlow<Map<String, InstallState>>(emptyMap())
    /** 按 pluginId 记录的安装/下载状态；各插件互不阻塞。 */
    val installStates: StateFlow<Map<String, InstallState>> = _installStates.asStateFlow()

    private val _sources = MutableStateFlow<List<SourceInfo>>(emptyList())
    val sources: StateFlow<List<SourceInfo>> = _sources.asStateFlow()

    private val _selectedSourceId = MutableStateFlow<String?>(null)
    val selectedSourceId: StateFlow<String?> = _selectedSourceId.asStateFlow()

    // D-42①：安装/更新派生态外移——按 pluginId 索引，不再混入 RepoPluginInfo
    private val _installedMeta = MutableStateFlow<Map<String, InstalledMeta>>(emptyMap())
    val installedMeta: StateFlow<Map<String, InstalledMeta>> = _installedMeta.asStateFlow()

    private var allPlugins: List<RepoPluginInfo> = emptyList()
    private lateinit var context: Context
    private lateinit var pluginRepository: IPluginRepository
    private lateinit var pluginManager: PluginManager

    private lateinit var gitHubApiService: GitHubApiService

    // ==================== 7.txt 第 4 条：下载暂停 / 取消 ====================
    /** 每个插件正在跑的安装协程。取消时要把整个流程掐掉。 */
    private val installJobs = ConcurrentHashMap<String, Job>()
    /** 正在阻塞下载的 OkHttp Call。暂停/取消必须 cancel 它，光取消协程停在 IO 上不生效。 */
    private val downloadCalls = ConcurrentHashMap<String, Call>()
    /** 每个插件的临时下载文件（固定路径，暂停后按 Range 续传）。 */
    private val partialFiles = ConcurrentHashMap<String, File>()
    /**
     * 已请求暂停的插件。
     *
     * Call.cancel() 会让 `execute()` 抛 IOException；那个异常不能当成失败弹 Toast，
     * 得在 finally 里看这张表决定「保留进度并置为 PAUSED」。
     */
    private val pausedInstalls = ConcurrentHashMap.newKeySet<String>()
    /** 已请求取消的插件：finally 里删临时文件并清掉状态。 */
    private val cancelledInstalls = ConcurrentHashMap.newKeySet<String>()
    /** 每轮下载的序号：续传/取消会把它加一，旧协程收尾时据此判断自己是否已过期。 */
    private val installSeq = ConcurrentHashMap<String, Int>()
    private val installLocks = ConcurrentHashMap<String, Any>()
    private val maxPluginArchiveBytes = 512L * 1024 * 1024

    private fun installLock(pluginId: String): Any = installLocks.computeIfAbsent(pluginId) { Any() }

    fun init(context: Context) {
        this.context = context
        this.pluginRepository = ServiceLocator.getPluginRepository()
        this.pluginManager = ServiceLocator.getPluginManager()
        // D-29：GitHubApiService/OkHttpClient 改由容器提供，不再自建第三套连接池与缓存
        this.gitHubApiService = ServiceLocator.getGitHubApiService()
    }

    fun loadPlugins() {
        viewModelScope.launch {
            try {
                // F-14：开始加载即清掉上一次错误，否则横幅永不消失
                _uiState.value = _uiState.value.copy(isLoading = true, error = null)
                Logger.i(TAG, Str.get(R.string.start_loading_plugin_list))

                val sources = loadSources()
                _sources.value = sources

                val enabledSources = sources.filter { it.enabled }
                if (enabledSources.isEmpty()) {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = Str.get(R.string.no_enabled_sources)
                    )
                    return@launch
                }

                val plugins = withContext(Dispatchers.IO) {
                    gitHubApiService.fetchAllSourcesPlugins(enabledSources)
                }

                // D-42①：安装/更新态改存 meta map（model 元素保持纯净，不再 copy 字段）
                _installedMeta.value = buildInstalledMeta(plugins)
                allPlugins = plugins
                _plugins.value = plugins
                _filteredPlugins.value = plugins

                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    pluginCount = plugins.size,
                    lastRefreshTime = System.currentTimeMillis(),
                    // D-31①：部分源失败也要上浮（原先只有全挂抛异常才提示）
                    error = gitHubApiService.lastFetchFailures
                        .takeIf { it.isNotEmpty() }
                        ?.joinToString("; ")
                        ?.let { Str.get(R.string.source_list_load_failed, it) }
                )
                Logger.i(TAG, "Loaded ${plugins.size} plugins from ${enabledSources.size} sources")
            } catch (e: Exception) {
                Logger.e(TAG, Str.get(R.string.failed_to_load_plugins), e)
                // F-14/D-31：失败上浮到 UI 状态（原先只有日志 → 列表空、无任何提示）
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = Str.get(R.string.source_list_load_failed, e.message ?: e.toString())
                )
            }
        }
    }

    /** F-14：Toast 已经展示过某个插件的安装失败，移除这条状态，允许重试。 */
    fun consumeInstallError(pluginId: String) {
        _installStates.update { it - pluginId }
    }

    fun searchPlugins(keyword: String) {
        val filtered = if (keyword.isEmpty()) {
            filterBySource(allPlugins)
        } else {
            val lowerKeyword = keyword.lowercase()
            filterBySource(allPlugins).filter { plugin ->
                plugin.name.lowercase().contains(lowerKeyword) ||
                plugin.pluginId.lowercase().contains(lowerKeyword) ||
                plugin.description.lowercase().contains(lowerKeyword) ||
                plugin.author.lowercase().contains(lowerKeyword)
            }
        }
        _filteredPlugins.value = filtered
        Logger.d(TAG, "Search filtered to ${filtered.size} plugins")
    }

    fun selectSource(sourceId: String?) {
        _selectedSourceId.value = sourceId
        searchPlugins("")
    }

    private fun filterBySource(plugins: List<RepoPluginInfo>): List<RepoPluginInfo> {
        val selectedId = _selectedSourceId.value
        return if (selectedId == null) plugins
        else plugins.filter { it.sourceId == selectedId }
    }

    private fun buildInstalledMeta(plugins: List<RepoPluginInfo>): Map<String, InstalledMeta> {
        val installedMap = pluginManager.plugins.value.associateBy { it.pluginId }

        val meta = plugins.mapNotNull { plugin ->
            val installed = installedMap[plugin.pluginId] ?: return@mapNotNull null
            val remoteVersion = plugin.version.toIntOrNull() ?: 0
            plugin.pluginId to InstalledMeta(
                isInstalled = true,
                installedVersion = installed.version,
                hasUpdate = remoteVersion > 0 && remoteVersion > installed.version
            )
        }.toMap()

        val updateCount = meta.values.count { it.hasUpdate }
        if (updateCount > 0) {
            Logger.i(TAG, "Found $updateCount plugin(s) with available updates")
        }
        return meta
    }

    fun downloadAndInstall(plugin: RepoPluginInfo) {
        // 同一插件的下载/安装正在进行时重复点击直接丢弃；不同插件可以同时进行。
        // 7.txt 第 2/4 条：FAILED 与 PAUSED 都必须允许再次点击 —— 原先只看
        // 「map 里有没有这个 pluginId」，失败态残留会让安装按钮永久失效。
        val url = plugin.downloadUrl.trim()
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            // 明确告知，而不是让按钮看起来点了没反应。
            AppToast.error(context, Str.get(R.string.download_failed))
            return
        }

        synchronized(installLock(plugin.pluginId)) {
            val current = _installStates.value[plugin.pluginId]
            if (current?.phase == InstallPhase.DOWNLOADING || current?.phase == InstallPhase.INSTALLING) return
            pausedInstalls.remove(plugin.pluginId)
            cancelledInstalls.remove(plugin.pluginId)
            val seq = installSeq.merge(plugin.pluginId, 1, Int::plus) ?: 1
            val base = current?.takeIf { it.phase == InstallPhase.PAUSED } ?: InstallState()
            _installStates.update { it + (plugin.pluginId to base.copy(phase = InstallPhase.DOWNLOADING)) }
            val previousJob = installJobs[plugin.pluginId]
            val job = viewModelScope.launch(start = kotlinx.coroutines.CoroutineStart.LAZY) {
            previousJob?.join()
            var failure: String? = null
            try {
                val download = withContext(Dispatchers.IO) {
                    downloadFile(plugin.pluginId, url, seq) { progress, downloaded, total ->
                        if (installSeq[plugin.pluginId] != seq) return@downloadFile
                        _installStates.update { states ->
                            val state = states[plugin.pluginId] ?: return@update states
                            states + (plugin.pluginId to state.copy(
                                phase = InstallPhase.DOWNLOADING,
                                progress = progress,
                                downloaded = downloaded,
                                total = total
                            ))
                        }
                    }
                }

                val file = download.getOrNull()
                if (file == null) {
                    val error = download.exceptionOrNull()
                    // 暂停/取消时 cancel() 也会走到这里，但那不是失败，不刷错误日志与 Toast。
                    if (!pausedInstalls.contains(plugin.pluginId) &&
                        !cancelledInstalls.contains(plugin.pluginId)
                    ) {
                        Logger.e(
                            TAG,
                            Str.get(R.string.download_and_install_failed),
                            error ?: IllegalStateException("download failed")
                        )
                        failure = error?.message ?: Str.get(R.string.download_failed)
                    }
                } else {
                    val mayInstall = synchronized(installLock(plugin.pluginId)) {
                        if (installSeq[plugin.pluginId] != seq || pausedInstalls.contains(plugin.pluginId) || cancelledInstalls.contains(plugin.pluginId)) {
                            false
                        } else {
                            _installStates.update { states ->
                                val state = states[plugin.pluginId] ?: return@update states
                                states + (plugin.pluginId to state.copy(
                                    phase = InstallPhase.INSTALLING,
                                    progress = 100
                                ))
                            }
                            true
                        }
                    }

                    if (mayInstall) {
                        val installedInfo = withContext(Dispatchers.IO) {
                            pluginRepository.installPlugin(file.absolutePath)
                        }
                        if (installedInfo != null) {
                            Logger.success(
                                TAG,
                                Str.get(R.string.installed_info_name, installedInfo.name)
                            )
                            pluginRepository.refreshPlugins()
                            _installedMeta.value = buildInstalledMeta(allPlugins)
                        } else {
                            // 用户取消确认时没有错误记录，不弹 Toast；真实失败带上具体原因。
                            failure = pluginManager.lastInstallError(plugin.pluginId)
                        }
                    }
                }
            } catch (e: Exception) {
                if (!pausedInstalls.contains(plugin.pluginId) &&
                    !cancelledInstalls.contains(plugin.pluginId)
                ) {
                    Logger.e(TAG, Str.get(R.string.download_and_install_failed), e)
                    failure = Str.get(R.string.download_failed_error, e.message ?: e.toString())
                }
            } finally {
                // 暂停后用户可能立刻续传：只有仍是本轮（seq 相同）才允许改状态，
                // 否则旧协程收尾时会把新一轮下载标成失败。
                if (installSeq[plugin.pluginId] == seq) {
                    installJobs.remove(plugin.pluginId)
                    when {
                        cancelledInstalls.remove(plugin.pluginId) -> {
                            partialFiles.remove(plugin.pluginId)?.delete()
                            _installStates.update { it - plugin.pluginId }
                        }
                        pausedInstalls.contains(plugin.pluginId) -> {
                            // 保留临时文件与进度，等用户点继续。
                            _installStates.update { states ->
                                val state = states[plugin.pluginId] ?: return@update states
                                states + (plugin.pluginId to state.copy(
                                    phase = InstallPhase.PAUSED
                                ))
                            }
                        }
                        failure == null -> {
                            partialFiles.remove(plugin.pluginId)?.delete()
                            _installStates.update { it - plugin.pluginId }
                        }
                        else -> {
                            partialFiles.remove(plugin.pluginId)?.delete()
                            _installStates.update { states ->
                                states + (plugin.pluginId to InstallState(
                                    phase = InstallPhase.FAILED,
                                    error = failure
                                ))
                            }
                        }
                    }
                } else {
                    // Cancellation invalidates state writes, but retain the old Job identity until
                    // it fully exits so an immediate retry can join it before reusing the .part file.
                    installJobs.remove(plugin.pluginId, coroutineContext[Job])
                }
            }
            }
            installJobs[plugin.pluginId] = job
            job.start()
        }
    }

    /** 7.txt 第 4 条：暂停下载（保留已下载部分，之后可续传）。 */
    fun pauseDownload(pluginId: String) {
        val paused = synchronized(installLock(pluginId)) {
            val state = _installStates.value[pluginId] ?: return
            if (state.phase != InstallPhase.DOWNLOADING) return
            pausedInstalls.add(pluginId)
            _installStates.update { states ->
                val current = states[pluginId] ?: return@update states
                states + (pluginId to current.copy(phase = InstallPhase.PAUSED))
            }
            true
        }
        if (!paused) return
        // 阻塞在 execute() 上的下载只认 Call.cancel()。
        downloadCalls.remove(pluginId)?.cancel()
    }

    /** 7.txt 第 4 条：取消下载/安装，清掉进度与临时文件。 */
    fun cancelDownload(pluginId: String) {
        val (call, job, partial) = synchronized(installLock(pluginId)) {
            // 让旧协程的 finally 失效，避免它把新一轮状态改坏；同时与新任务登记互斥。
            installSeq.merge(pluginId, 1, Int::plus)
            pausedInstalls.remove(pluginId)
            // 标记为「用户主动取消」：阻塞读被中断时不要记成失败日志。
            cancelledInstalls.add(pluginId)
            val activeCall = downloadCalls.remove(pluginId)
            val activeJob = installJobs[pluginId]
            val partialFile = partialFiles.remove(pluginId)
            _installStates.update { it - pluginId }
            Triple(activeCall, activeJob, partialFile)
        }
        call?.cancel()
        job?.cancel()
        partial?.delete()
    }

    private suspend fun downloadFile(
        pluginId: String,
        url: String,
        seq: Int,
        onProgress: (progress: Int, downloaded: Long, total: Long) -> Unit
    ): Result<File> {
        return withContext(Dispatchers.IO) {
            // 固定文件名：暂停后按 Range 续传；没有任何插件数据，仅临时缓存。
            val safeId = pluginId.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val tempFile = partialFiles.computeIfAbsent(pluginId) {
                File(Constants.TEMP_DIR, "repo_$safeId.tpk.part").also { it.parentFile?.mkdirs() }
            }
            val existing = if (tempFile.isFile) tempFile.length() else 0L
            if (existing > maxPluginArchiveBytes) {
                tempFile.delete()
                throw java.io.IOException("partial plugin archive exceeds $maxPluginArchiveBytes bytes")
            }
            val requestBuilder = Request.Builder()
                .url(url)
                .header("User-Agent", "UIN-Tool-Android")
            if (existing > 0) requestBuilder.header("Range", "bytes=$existing-")
            val call = ServiceLocator.getOkHttpClient().newCall(requestBuilder.build())
            downloadCalls[pluginId] = call
            // pause may win before the IO coroutine registered its Call.
            if (installSeq[pluginId] != seq || pausedInstalls.contains(pluginId) || cancelledInstalls.contains(pluginId)) call.cancel()
            try {
                val response = call.execute()
                if (response.code == 416 && existing > 0) {
                    val total = Regex("bytes \\*/(\\d+)", RegexOption.IGNORE_CASE)
                        .matchEntire(response.header("Content-Range").orEmpty())
                        ?.groupValues?.get(1)?.toLongOrNull()
                    response.close()
                    if (total != null && total == existing) return@withContext Result.success(tempFile)
                    tempFile.delete()
                    throw java.io.IOException("server rejected resume with a mismatched partial length")
                }
                if (!response.isSuccessful) {
                    response.close()
                    throw Exception(Str.get(R.string.download_failed_response_code, response.code))
                }

                val body = response.body ?: run {
                    response.close()
                    throw Exception(Str.get(R.string.response_body_is_empty))
                }
                if (existing == 0L && response.code == 206) {
                    response.close()
                    throw java.io.IOException("server returned partial content without a resume request")
                }
                val append = existing > 0 && response.code == 206
                var rangeLength: Long? = null
                var rangeTotal: Long? = null
                if (append) {
                    val contentRange = response.header("Content-Range").orEmpty()
                    val match = Regex("bytes (\\d+)-(\\d+)/(\\d+)", RegexOption.IGNORE_CASE)
                        .matchEntire(contentRange)
                    val start = match?.groupValues?.get(1)?.toLongOrNull()
                    val end = match?.groupValues?.get(2)?.toLongOrNull()
                    val totalLength = match?.groupValues?.get(3)?.toLongOrNull()
                    if (start != existing || end == null || totalLength == null || end < start ||
                        end != totalLength - 1
                    ) {
                        response.close()
                        tempFile.delete()
                        throw java.io.IOException("server returned an invalid resume range")
                    }
                    rangeLength = end - start + 1
                    rangeTotal = totalLength
                }
                val remaining = body.contentLength()
                if (remaining > maxPluginArchiveBytes || (append && existing > maxPluginArchiveBytes - remaining.coerceAtLeast(0L))) {
                    response.close()
                    tempFile.delete()
                    throw java.io.IOException("plugin archive exceeds $maxPluginArchiveBytes bytes")
                }
                if (rangeLength != null && remaining >= 0 && remaining != rangeLength) {
                    response.close()
                    tempFile.delete()
                    throw java.io.IOException("server range length does not match response body")
                }
                val total = if (append && remaining > 0) existing + remaining else remaining
                var downloaded = if (append) existing else 0L
                var received = 0L

                FileOutputStream(tempFile, append).use { fos ->
                    body.byteStream().use { inputStream ->
                        val buffer = ByteArray(8192)
                        var bytesRead: Int
                        var lastProgress = -1

                        while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                            if (installSeq[pluginId] != seq || pausedInstalls.contains(pluginId) || cancelledInstalls.contains(pluginId)) {
                                throw kotlinx.coroutines.CancellationException("download no longer active")
                            }
                            if (received > maxPluginArchiveBytes - bytesRead) {
                                throw java.io.IOException("plugin archive exceeds $maxPluginArchiveBytes bytes")
                            }
                            fos.write(buffer, 0, bytesRead)
                            downloaded += bytesRead
                            received += bytesRead
                            val progress = if (total > 0) {
                                (downloaded * 100 / total).toInt().coerceIn(0, 100)
                            } else {
                                0
                            }
                            if (progress != lastProgress) {
                                lastProgress = progress
                                onProgress(progress, downloaded, total)
                            }
                        }
                    }
                }

                val expectedBytes = rangeLength ?: remaining.takeIf { it >= 0 }
                if (expectedBytes != null && received != expectedBytes) {
                    throw java.io.IOException("incomplete download response: $received/$expectedBytes bytes")
                }
                if (rangeTotal != null && existing + received != rangeTotal) {
                    throw java.io.IOException("resume response did not complete the advertised file")
                }

                Result.success(tempFile)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                Logger.e(TAG, Str.get(R.string.failed_to_download_file), e)
                Result.failure(e)
            } finally {
                // 只清理自己那一条：暂停后立刻续传时，新 Call 可能已经登记进来，
                // 不能把新一轮的句柄删掉（否则再次暂停就 cancel 不到了）。
                downloadCalls.remove(pluginId, call)
            }
        }
    }

    fun refresh() {
        loadPlugins()
    }

    private fun loadSources(): List<SourceInfo> {
        val sourcesJson = ServiceLocator.getPreferenceManager().getSourcesJson()
        if (sourcesJson.isNotEmpty()) {
            return parseSourcesJson(sourcesJson)
        }
        val defaultJson = Constants.loadDefaultSourcesJson()
        ServiceLocator.getPreferenceManager().setSourcesJson(defaultJson)
        return parseSourcesJson(defaultJson)
    }

    private fun parseSourcesJson(json: String): List<SourceInfo> {
        val sources = mutableListOf<SourceInfo>()
        try {
            val array = JSONArray(json)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                sources.add(SourceInfo(
                    sourceId = obj.optString("sourceId", ""),
                    name = obj.optString("name", ""),
                    owner = obj.optString("owner", ""),
                    repo = obj.optString("repo", ""),
                    branch = obj.optString("branch", "dist"),
                    description = obj.optString("description", ""),
                    trustLevel = obj.optString("trustLevel", "community"),
                    addedAt = obj.optString("addedAt", ""),
                    enabled = obj.optBoolean("enabled", true)
                ))
            }
        } catch (e: Exception) {
            Logger.e(TAG, "Failed to parse sources JSON", e)
        }
        return sources
    }

    /** D-42①：仓库列表项的安装/更新派生态（UI 层状态，不入 domain model） */
    data class InstalledMeta(
        val isInstalled: Boolean = false,
        val installedVersion: Int = 0,
        val hasUpdate: Boolean = false
    )

    data class RepoUiState(
        val isLoading: Boolean = false,
        val pluginCount: Int = 0,
        val error: String? = null,
        val lastRefreshTime: Long = 0
    )

    /** 仓库页单个插件的安装阶段。 */
    enum class InstallPhase {
        DOWNLOADING,
        /** 7.txt 第 4 条：已暂停，临时文件保留，可续传。 */
        PAUSED,
        INSTALLING,
        FAILED
    }

    data class InstallState(
        val phase: InstallPhase = InstallPhase.DOWNLOADING,
        val progress: Int = 0,
        val downloaded: Long = 0,
        val total: Long = 0,
        val error: String? = null
    )
}
