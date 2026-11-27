// app/src/main/java/com/UIN/Tool/ui/screen/repo/RepoScreen.kt
package com.UIN.Tool.ui.screen.repo

import com.UIN.Tool.ui.theme.AppDimens
import com.UIN.Tool.R
import com.UIN.Tool.utils.Str
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.Image
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.UIN.Tool.core.di.ServiceLocator
import com.UIN.Tool.domain.model.RepoPluginInfo
import com.UIN.Tool.ui.components.unified.*
import com.UIN.Tool.ui.theme.AppColors
import com.UIN.Tool.ui.viewmodel.RepoViewModel
import com.UIN.Tool.utils.AppLog
import com.UIN.Tool.utils.AppToast
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch

private const val TAG = "RepoScreen"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RepoScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repoViewModel: RepoViewModel = viewModel()
    val pluginManager = ServiceLocator.getPluginManager()

    var isRefreshing by remember { mutableStateOf(false) }
    var lastRefreshTime by remember { mutableStateOf<String?>(null) }
    val pullRefreshState = rememberPullToRefreshState()

    LaunchedEffect(Unit) {
        repoViewModel.init(context.applicationContext)
        repoViewModel.loadPlugins()
        AppLog.i(TAG, Str.get(R.string.start_loading_plugin_list))
    }

    val uiState by repoViewModel.uiState.collectAsState()
    val filteredPlugins by repoViewModel.filteredPlugins.collectAsState()
    val installedIds by pluginManager.installedPluginIds.collectAsState()
    val installedMeta by repoViewModel.installedMeta.collectAsState()
    val installStates by repoViewModel.installStates.collectAsState()

    val failedInstalls = installStates.filterValues {
        it.phase == RepoViewModel.InstallPhase.FAILED && it.error != null
    }

    // 安装失败只浮一个 Toast，不再往仓库列表顶部塞错误卡（会挤走插件列表）。
    // 7.txt 第 2 条：Toast 只负责提示，**不再清掉安装状态** —— 状态要留在卡片上，
    // 才能显示具体错误和「重试」按钮。清掉就又回到「按钮点了没反应」的老样子。
    var notifiedFailures by remember { mutableStateOf<Set<String>>(emptySet()) }
    LaunchedEffect(failedInstalls) {
        failedInstalls.forEach { (pluginId, state) ->
            if (pluginId !in notifiedFailures) {
                AppToast.error(context, state.error.orEmpty())
                notifiedFailures = notifiedFailures + pluginId
            }
        }
        // 这些插件的失败态已经消失（重试成功或用户手动清掉）时，允许下次再提示。
        notifiedFailures = notifiedFailures.filter { it in failedInstalls.keys }.toSet()
    }

    val sources by repoViewModel.sources.collectAsState()
    val selectedSourceId by repoViewModel.selectedSourceId.collectAsState()
    var sourceDropdownExpanded by remember { mutableStateOf(false) }

    var searchText by remember { mutableStateOf("") }
    var showDetailDialog by remember { mutableStateOf<RepoPluginInfo?>(null) }
    var searchJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = {
            scope.launch {
                isRefreshing = true
                repoViewModel.refresh()
                delay(400)
                lastRefreshTime = currentTimeString()
                isRefreshing = false
            }
        },
        state = pullRefreshState,
        modifier = Modifier.fillMaxSize(),
        indicator = {
            PullRefreshIndicator(
                isRefreshing = isRefreshing,
                state = pullRefreshState,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }
    ) {
    val repoListState = rememberLazyListState()
    LazyColumn(
        state = repoListState,
        modifier = Modifier.fillMaxSize().elasticOverscroll(repoListState),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 84.dp),
        verticalArrangement = Arrangement.spacedBy(AppDimens.cardSpacing)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                UnifiedTitleText(Str.get(R.string.plugin_repository))
            }
        }
        item {
            LastUpdatedCaption(
                time = lastRefreshTime,
                modifier = Modifier.padding(top = 2.dp)
            )
        }

        if (sources.isNotEmpty()) {
            item {
                ExposedDropdownMenuBox(
                    expanded = sourceDropdownExpanded,
                    onExpandedChange = { sourceDropdownExpanded = it }
                ) {
                    OutlinedTextField(
                        value = sources.find { it.sourceId == selectedSourceId }?.getDisplayName() ?: Str.get(R.string.all_sources),
                        onValueChange = {},
                        readOnly = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor()
                            .padding(vertical = 4.dp),
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = sourceDropdownExpanded)
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                            focusedContainerColor = MaterialTheme.colorScheme.background,
                            unfocusedContainerColor = MaterialTheme.colorScheme.background,
                            cursorColor = MaterialTheme.colorScheme.primary
                        ),
                        shape = RoundedCornerShape(12.dp),
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        leadingIcon = {
                            Icon(Icons.Default.FilterList, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    )
                    ExposedDropdownMenu(
                        expanded = sourceDropdownExpanded,
                        onDismissRequest = { sourceDropdownExpanded = false },
                        containerColor = MaterialTheme.colorScheme.background
                    ) {
                        DropdownMenuItem(
                            text = { Text(Str.get(R.string.all_sources), color = MaterialTheme.colorScheme.onSurface) },
                            onClick = {
                                repoViewModel.selectSource(null)
                                sourceDropdownExpanded = false
                            },
                            leadingIcon = {
                                Icon(Icons.Default.SelectAll, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                        )
                        sources.forEach { source ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(source.getDisplayName(), color = MaterialTheme.colorScheme.onSurface)
                                        Text(
                                            "${source.owner}/${source.repo}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.outline
                                        )
                                    }
                                },
                                onClick = {
                                    repoViewModel.selectSource(source.sourceId)
                                    sourceDropdownExpanded = false
                                }
                            )
                        }
                    }
                }
            }
        }

        item {
            UnifiedTextField(
                value = searchText,
                onValueChange = { text ->
                    searchText = text
                    // 只在组合作用域内开协程：离开本页随 rememberCoroutineScope 一并取消，
                    // 原先 new 的 CoroutineScope 没有生命周期归属，防抖任务会带着旧页残留执行
                    searchJob?.cancel()
                    searchJob = scope.launch {
                        delay(300)
                        repoViewModel.searchPlugins(text)
                    }
                },
                placeholder = Str.get(R.string.search_plugins),
                modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
                leadingIcon = Icons.Default.Search,
                containerColor = MaterialTheme.colorScheme.background
            )
        }

        // 下载/安装进度只显示在对应插件卡片里，不再占用列表顶部。

        // F-14/D-31：源加载失败与安装/下载失败原先只写日志，用户看到空列表却毫无提示
        val loadError = uiState.error
        if (loadError != null) {
            item(key = "load_error") {
                // F-04：错误卡收口到 UnifiedErrorCard
                UnifiedErrorCard(
                    title = Str.get(R.string.failed_to_load_plugins),
                    message = loadError,
                    actionLabel = Str.get(R.string.retry),
                    onAction = { repoViewModel.loadPlugins() }
                )
            }
        }
        when {
            uiState.isLoading && filteredPlugins.isEmpty() -> item {
                PluginListSkeleton(
                    modifier = Modifier.fillParentMaxSize()
                )
            }
            filteredPlugins.isEmpty() -> item {
                UnifiedEmptyState(
                    icon = Icons.Default.Info,
                    title = if (searchText.isNotEmpty()) Str.get(R.string.no_matching_plugins) else Str.get(R.string.no_plugins_available),
                    subtitle = if (searchText.isNotEmpty()) Str.get(R.string.try_other_keywords) else Str.get(R.string.check_your_network_connection_and),
                    modifier = Modifier.fillParentMaxSize()
                )
            }
            else -> items(filteredPlugins) { plugin ->
                val isInstalled = installedIds.contains(plugin.pluginId)
                val hasUpdate = installedMeta[plugin.pluginId]?.hasUpdate == true
                RepoPluginCard(
                    plugin = plugin,
                    isInstalled = isInstalled,
                    hasUpdate = hasUpdate,
                    installState = installStates[plugin.pluginId],
                    onInstall = { repoViewModel.downloadAndInstall(plugin) },
                    onPause = { repoViewModel.pauseDownload(plugin.pluginId) },
                    onResume = { repoViewModel.downloadAndInstall(plugin) },
                    onCancel = { repoViewModel.cancelDownload(plugin.pluginId) },
                    onOpen = { pluginManager.openPlugin(plugin.pluginId, context) },
                    onClick = {
                        // 单击：已安装打开、未安装开始安装、有更新则更新
                        if (isInstalled && hasUpdate) repoViewModel.downloadAndInstall(plugin)
                        else if (isInstalled) pluginManager.openPlugin(plugin.pluginId, context)
                        else repoViewModel.downloadAndInstall(plugin)
                    },
                    onLongClick = { showDetailDialog = plugin }
                )
            }
        }
    }
    }

    // ==================== 插件详情对话框 ====================
    if (showDetailDialog != null) {
        val plugin = showDetailDialog!!
        val isInstalled = installedIds.contains(plugin.pluginId)
        val hasUpdate = installedMeta[plugin.pluginId]?.hasUpdate == true
        val installedVersion = installedMeta[plugin.pluginId]?.installedVersion ?: 0
        UnifiedDialog(
            onDismissRequest = { showDetailDialog = null },
            title = plugin.name,
            // 更高的对话框：新版多出「版本/更新日志/按钮网格」，内容自然变高；
            // 滚动由 UnifiedDialog 的正文区统一负责，这里不要再套一层 verticalScroll
            //（双层同向滚动会让内层量到无界高度，观感是「划不动」）。
            content = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CachedPluginIcon(
                        iconUrl = plugin.iconUrl,
                        contentDescription = plugin.name,
                        iconSha256 = plugin.iconSha256,
                        modifier = Modifier.size(64.dp).padding(bottom = 12.dp)
                    )
                    Text(
                        text = buildString {
                            append("ID: ${plugin.pluginId}\n")
                            append(Str.get(R.string.version_plugin_versionname_n, plugin.versionName))
                            if (isInstalled) {
                                append("\n")
                                append(Str.get(R.string.installed_version_d, installedVersion))
                            }
                            append("\n")
                            append(Str.get(R.string.author_plugin_author_n, plugin.author))
                            append(Str.get(R.string.size_plugin_getformattedsize_n, plugin.getFormattedSize()))
                            append(Str.get(R.string.updated_plugin_getformatteddate_n, plugin.getFormattedDate()))
                            if (plugin.description.isNotEmpty()) {
                                append(Str.get(R.string.ndescription_plugin_description_n, plugin.description))
                            }
                            if (plugin.updateLog.isNotEmpty()) {
                                append(Str.get(R.string.repo_update_log, plugin.updateLog.take(200), if (plugin.updateLog.length > 200) "..." else ""))
                            }
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // 底部按钮网格：两列均分，去掉「关闭」；有更新时同时保留「打开」
                    val dialogActions: List<Triple<String, ButtonVariant, () -> Unit>> = buildList {
                        if (isInstalled && hasUpdate) {
                            add(Triple(Str.get(R.string.update), ButtonVariant.Primary) {
                                repoViewModel.downloadAndInstall(plugin)
                                showDetailDialog = null
                            })
                            add(Triple(Str.get(R.string.open), ButtonVariant.Outlined) {
                                pluginManager.openPlugin(plugin.pluginId, context)
                                showDetailDialog = null
                            })
                        } else if (isInstalled) {
                            add(Triple(Str.get(R.string.open), ButtonVariant.Primary) {
                                pluginManager.openPlugin(plugin.pluginId, context)
                                showDetailDialog = null
                            })
                        } else {
                            add(Triple(Str.get(R.string.install), ButtonVariant.Primary) {
                                repoViewModel.downloadAndInstall(plugin)
                                showDetailDialog = null
                            })
                        }
                        if (isInstalled) {
                            add(Triple(Str.get(R.string.uninstall), ButtonVariant.Destructive) {
                                scope.launch { pluginManager.uninstallPlugin(plugin.pluginId) }
                                showDetailDialog = null
                            })
                        }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            // 7.txt 第 3 条：底部文字按钮离屏幕边缘更远 —— 弹窗本身已有
                            // dialogPadding(20dp)，这里再收进 24dp，左右合计约 44dp；
                            // 底部同样多留一档，避免按钮贴着屏幕下沿。
                            .padding(
                                horizontal = AppDimens.spacingXXXLarge,
                                vertical = AppDimens.spacingLarge
                            ),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (dialogActions.size == 1) {
                            UnifiedButton(
                                text = dialogActions[0].first,
                                onClick = dialogActions[0].third,
                                modifier = Modifier.fillMaxWidth().height(36.dp),
                                variant = dialogActions[0].second,
                                size = ButtonSize.Small
                            )
                        } else {
                            dialogActions.chunked(2).forEach { rowActions ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rowActions.forEach { action ->
                                        UnifiedButton(
                                            text = action.first,
                                            onClick = action.third,
                                            modifier = Modifier.weight(1f).height(36.dp),
                                            variant = action.second,
                                            size = ButtonSize.Small
                                        )
                                    }
                                    if (rowActions.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        )
    }
}

/** 图标下载/缓存校验用：标准小写 hex SHA-256。 */
private fun sha256Hex(bytes: ByteArray): String {
    val digest = java.security.MessageDigest.getInstance("SHA-256").digest(bytes)
    return digest.joinToString("") { "%02x".format(it.toInt() and 0xff) }
}

@Composable
fun CachedPluginIcon(
    iconUrl: String,
    contentDescription: String,
    iconSha256: String = "",
    modifier: Modifier = Modifier
) {
    val expectedHash = iconSha256.trim().lowercase()
    var iconBitmap by remember(iconUrl, expectedHash) { mutableStateOf<android.graphics.Bitmap?>(null) }
    LaunchedEffect(iconUrl, expectedHash) {
        if (iconUrl.isEmpty()) return@LaunchedEffect
        withContext(Dispatchers.IO) {
            try {
                // 缓存里可能有旧版本仓库留下的 0 字节或损坏图标：先是 DiskCache 的
                // 内容摘要校验，再用索引里的 iconSha256 核对，最后还要能真正解码。
                val cached = com.UIN.Tool.cache.DiskCache.get(iconUrl, "icons")
                val cachedBitmap = cached
                    ?.takeIf { it.isNotEmpty() }
                    ?.takeIf { expectedHash.isEmpty() || sha256Hex(it) == expectedHash }
                    ?.let { android.graphics.BitmapFactory.decodeByteArray(it, 0, it.size) }
                if (cachedBitmap != null) {
                    iconBitmap = cachedBitmap
                    return@withContext
                }
                if (cached != null) {
                    AppLog.w(
                        TAG,
                        "cached icon rejected (hash=${sha256Hex(cached).take(12)}), refetching: $iconUrl"
                    )
                    com.UIN.Tool.cache.DiskCache.remove(iconUrl, "icons")
                }

                // 缓存缺失、损坏或与索引摘要不一致时无条件重新拉取：不发 If-None-Match，
                // 否则服务器回 304 后又会拿回同一份坏缓存。
                val connection = java.net.URL(iconUrl).openConnection() as java.net.HttpURLConnection
                connection.connectTimeout = 8000
                connection.readTimeout = 8000
                try {
                    if (connection.responseCode == java.net.HttpURLConnection.HTTP_OK) {
                        val data = connection.inputStream.use { it.readBytes() }
                        // 索引提供了摘要就必须匹配，避免 CDN 回空文件/别的图片后写进缓存。
                        val matches = data.isNotEmpty() &&
                            (expectedHash.isEmpty() || sha256Hex(data) == expectedHash)
                        if (!matches) {
                            AppLog.w(
                                TAG,
                                "icon rejected (size=${data.size}, hash=${sha256Hex(data).take(12)}, " +
                                    "expected=${expectedHash.take(12)}): $iconUrl"
                            )
                        } else {
                            val bitmap = android.graphics.BitmapFactory.decodeByteArray(data, 0, data.size)
                            if (bitmap != null) {
                                com.UIN.Tool.cache.DiskCache.put(
                                    iconUrl,
                                    data,
                                    connection.getHeaderField("ETag"),
                                    connection.getHeaderField("Last-Modified"),
                                    "icons"
                                )
                                iconBitmap = bitmap
                            }
                        }
                    }
                } finally {
                    connection.disconnect()
                }
            } catch (e: Exception) {
                AppLog.w(TAG, "icon load failed: $iconUrl (${e.message})")
            }
        }
    }
    val currentIcon = iconBitmap
    if (currentIcon != null) {
        androidx.compose.foundation.Image(
            bitmap = currentIcon.asImageBitmap(),
            contentDescription = contentDescription,
            modifier = modifier.clip(RoundedCornerShape(8.dp))
        )
    } else {
        Icon(
            Icons.Default.Extension,
            contentDescription = null,
            modifier = modifier
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f))
                .padding(8.dp),
            tint = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
fun RepoPluginCard(
    plugin: RepoPluginInfo,
    isInstalled: Boolean,
    hasUpdate: Boolean,
    installState: RepoViewModel.InstallState? = null,
    onInstall: () -> Unit,
    onPause: () -> Unit = {},
    onResume: () -> Unit = {},
    onCancel: () -> Unit = {},
    onOpen: () -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val phase = installState?.phase

    UnifiedCard(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CachedPluginIcon(
                    iconUrl = plugin.iconUrl,
                    contentDescription = plugin.name,
                    iconSha256 = plugin.iconSha256,
                    modifier = Modifier.size(40.dp).padding(end = 8.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            plugin.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (hasUpdate) {
                            Text(
                                Str.get(R.string.update_available),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }
                    UnifiedCaptionText(plugin.pluginId)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                UnifiedCaptionText(Str.get(R.string.author_plugin_author, plugin.author))
                UnifiedCaptionText(plugin.getFormattedDate())
            }
            if (plugin.description.isNotEmpty()) {
                UnifiedBodyText(
                    plugin.description,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                UnifiedCaptionText(plugin.getFormattedSize())
                when (phase) {
                    RepoViewModel.InstallPhase.DOWNLOADING -> {
                        // 7.txt 第 4 条：下载中提供暂停；暂停后换成继续 + 取消。
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            DownloadProgressBadge(installState?.progress ?: 0)
                            Spacer(modifier = Modifier.width(4.dp))
                            UnifiedIconButton(
                                icon = Icons.Default.Pause,
                                onClick = onPause,
                                iconSize = 20.dp,
                                contentDescription = Str.get(R.string.plugin_install_pause),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    RepoViewModel.InstallPhase.PAUSED -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            UnifiedCaptionText(Str.get(R.string.plugin_install_paused))
                            Spacer(modifier = Modifier.width(4.dp))
                            UnifiedIconButton(
                                icon = Icons.Default.PlayArrow,
                                onClick = onResume,
                                iconSize = 20.dp,
                                contentDescription = Str.get(R.string.plugin_install_resume),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            UnifiedIconButton(
                                icon = Icons.Default.Close,
                                onClick = onCancel,
                                iconSize = 20.dp,
                                contentDescription = Str.get(R.string.cancel),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    RepoViewModel.InstallPhase.INSTALLING -> InstallingBadge()
                    RepoViewModel.InstallPhase.FAILED -> {
                        // 7.txt 第 2 条：失败后必须能重试，不能变成点了没反应的死按钮。
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            UnifiedIconButton(
                                icon = Icons.Default.Close,
                                onClick = onCancel,
                                iconSize = 20.dp,
                                contentDescription = Str.get(R.string.cancel),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            UnifiedButton(
                                text = Str.get(R.string.plugin_install_retry),
                                onClick = onInstall,
                                modifier = Modifier.height(32.dp)
                            )
                        }
                    }
                    else -> {
                        when {
                            isInstalled && hasUpdate -> {
                                UnifiedButton(
                                    text = Str.get(R.string.update),
                                    onClick = onInstall,
                                    modifier = Modifier.height(32.dp)
                                )
                            }
                            isInstalled -> {
                                UnifiedButton(
                                    text = Str.get(R.string.open),
                                    onClick = onOpen,
                                    modifier = Modifier.height(32.dp),
                                    variant = ButtonVariant.Outlined
                                )
                            }
                            else -> {
                                UnifiedButton(
                                    text = Str.get(R.string.install),
                                    onClick = onInstall,
                                    modifier = Modifier.height(32.dp)
                                )
                            }
                        }
                    }
                }
            }
            if (phase == RepoViewModel.InstallPhase.FAILED && !installState?.error.isNullOrBlank()) {
                UnifiedCaptionText(
                    text = installState?.error.orEmpty(),
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
            if (phase == RepoViewModel.InstallPhase.DOWNLOADING ||
                phase == RepoViewModel.InstallPhase.PAUSED
            ) {
                val target = ((installState?.progress ?: 0) / 100f)
                val animatedProgress by animateFloatAsState(
                    targetValue = target,
                    animationSpec = tween(durationMillis = 280),
                    label = "repoPluginDownload"
                )
                Spacer(modifier = Modifier.height(8.dp))
                UnifiedLinearProgressIndicator(progress = animatedProgress)
                val total = installState?.total ?: 0
                if (total > 0) {
                    UnifiedCaptionText(
                        text = "${formatSize(installState?.downloaded ?: 0)} / ${formatSize(total)}",
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun DownloadProgressBadge(progress: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(
            modifier = Modifier.size(14.dp),
            strokeWidth = 2.dp,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.width(8.dp))
        UnifiedCaptionText(Str.get(R.string.plugin_install_downloading_progress, progress))
    }
}

@Composable
private fun InstallingBadge() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(
            modifier = Modifier.size(14.dp),
            strokeWidth = 2.dp,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.width(8.dp))
        UnifiedCaptionText(Str.get(R.string.plugin_install_installing))
    }
}

private fun formatSize(size: Long): String {
    return when {
        size < 1024 -> "$size B"
        size < 1024 * 1024 -> String.format("%.2f KB", size / 1024.0)
        else -> String.format("%.2f MB", size / (1024.0 * 1024.0))
    }
}