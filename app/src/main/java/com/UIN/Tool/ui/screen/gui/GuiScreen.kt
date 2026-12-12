// ui/screen/gui/GuiScreen.kt
package com.UIN.Tool.ui.screen.gui

import com.UIN.Tool.ui.components.unified.UnifiedScaffold
import com.UIN.Tool.ui.components.unified.UnifiedCircularProgressIndicator
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.UIN.Tool.R
import com.UIN.Tool.gui.GuiAppEntry
import com.UIN.Tool.gui.GuiBackendKind
import com.UIN.Tool.gui.GuiDesktopProfile
import com.UIN.Tool.gui.GuiLaunchRequest
import com.UIN.Tool.gui.GuiMode
import com.UIN.Tool.gui.GuiSession
import com.UIN.Tool.gui.GuiSessionManager
import com.UIN.Tool.gui.GuiSessionState
import com.UIN.Tool.ui.components.unified.ButtonVariant
import com.UIN.Tool.ui.components.unified.UnifiedButton
import com.UIN.Tool.ui.components.unified.UnifiedCard
import com.UIN.Tool.ui.components.unified.UnifiedChip
import com.UIN.Tool.ui.components.unified.UnifiedDialog
import com.UIN.Tool.ui.components.unified.UnifiedDialogTextButton
import com.UIN.Tool.ui.components.unified.UnifiedIconButton
import com.UIN.Tool.ui.components.unified.UnifiedTextField
import com.UIN.Tool.ui.components.unified.UnifiedSectionTitle
import com.UIN.Tool.utils.Str
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * GUI 入口页。
 *
 * 会话未就绪时显示启动器（桌面 / 单程序 + 分辨率）；就绪后整页换成 VNC 查看器。
 * 会话是应用级单例，退出查看器再回来能直接接上同一个会话。
 */
@Composable
fun GuiScreen(
    initialRequest: GuiLaunchRequest? = null,
    initialBackend: GuiBackendKind? = null,
    onExit: () -> Unit
) {
    val context = LocalContext.current
    val state by GuiSessionManager.state.collectAsState()

    // 插件 / 外部入口：进来就按意图启动一次。
    // Activity 被系统重建（进程还活着）时 composition 会再跑一遍，此时请求与正在跑的
    // 会话相同就不能重启，否则会把正在跑的程序杀掉重来；请求不同（插件又开了另一个
    // 程序）才替换旧会话。
    LaunchedEffect(initialRequest) {
        val req = initialRequest ?: return@LaunchedEffect
        val cur = GuiSessionManager.currentSession()
        val same = cur != null &&
            cur.mode == req.mode &&
            cur.title == req.title &&
            cur.command == req.command &&
            cur.backend == (req.backend ?: initialBackend ?: GuiSessionManager.backendOf(context))
        if (!same) {
            // 不能用这里的协程：离开页面会把它取消，后台安装就再也等不到结果
            GuiSessionManager.launch(context, req)
        }
    }

    // 会话退出时不要立刻把查看器换成启动器：保留最后一帧，就地显示退出码与日志。
    var viewerSession by remember { mutableStateOf<GuiSession?>(null) }
    var viewerOpen by remember { mutableStateOf(false) }
    val ready = state as? GuiSessionState.Ready
    val exited = state as? GuiSessionState.Exited
    LaunchedEffect(ready?.session?.id) {
        if (ready != null) {
            viewerSession = ready.session
            viewerOpen = true
        }
    }
    val keepViewer = viewerOpen && exited != null && viewerSession != null
    val viewer = ready?.session ?: viewerSession.takeIf { keepViewer }

    if (viewer != null) {
        val connection = remember(viewer.id) {
            VncConnection(viewer.port).also { it.start() }
        }
        androidx.compose.runtime.DisposableEffect(connection) {
            onDispose { connection.close() }
        }
        // 会话已经退出时 VNC 端口也随之消失，别再让它在后台白白重连 12 次；
        // 退出原因由下面的 StatusCard 就地显示。
        LaunchedEffect(exited) {
            if (exited != null) connection.close()
        }
        GuiViewerScreen(
            session = viewer,
            connection = connection,
            onExit = {
                // 会话生命周期跟着 Activity 走：GuiActivity.onDestroy 在最后一个实例
                // 结束时停会话。这里只关页面，避免重复实例互相杀会话。
                viewerOpen = false
                onExit()
            },
            sessionExitCode = exited?.code,
            sessionExitLog = exited?.logTail,
        )
    } else {
        GuiLauncherScreen(
            state = state,
            initialBackend = initialBackend,
            onExit = onExit
        )
    }
}

@Composable
private fun GuiLauncherScreen(
    state: GuiSessionState,
    initialBackend: GuiBackendKind?,
    onExit: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // 默认挑与设备物理短边最接近的档位：1080p 手机选 1920x1080，横屏可 1:1，
    // 画面不经过放大插值；1440p / 平板也会落到对应的高分辨率档。
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    var resolution by remember {
        // 用户上次选过的档位优先；没选过才按设备物理尺寸挑最接近的预设。
        val saved = GuiSessionManager.savedResolution(context)
        if (saved != null) {
            mutableStateOf(saved)
        } else {
            val longPx = with(density) {
                maxOf(configuration.screenWidthDp, configuration.screenHeightDp).dp.toPx()
            }
            val shortPx = with(density) {
                minOf(configuration.screenWidthDp, configuration.screenHeightDp).dp.toPx()
            }
            mutableStateOf(nearestResolution(longPx, shortPx))
        }
    }
    // 自定义分辨率：打开弹窗时用当前档位预填，改完保存成偏好。
    var customResolutionOpen by remember { mutableStateOf(false) }
    var customWidthText by remember { mutableStateOf("") }
    var customHeightText by remember { mutableStateOf("") }
    var backend by remember(initialBackend) {
        mutableStateOf(
            (initialBackend ?: GuiSessionManager.backendOf(context)).let { wanted ->
                // 指定的后端不可用（例如未安装 Termux）时退回内置容器
                if (GuiSessionManager.availableBackends(context).contains(wanted)) {
                    wanted
                } else {
                    GuiBackendKind.BUILTIN
                }
            }
        )
    }
    val backends = remember { GuiSessionManager.availableBackends(context) }
    var apps by remember { mutableStateOf<List<GuiAppEntry>>(emptyList()) }
    var loadingApps by remember { mutableStateOf(false) }
    var appsError by remember { mutableStateOf<String?>(null) }
    var appQuery by remember { mutableStateOf("") }
    // 8.1.0：启动器 2.0 —— 收藏 / 最近使用筛选。
    var appFilter by remember { mutableStateOf(GuiAppFilter.ALL) }
    var favoriteKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var recentKeys by remember { mutableStateOf<List<String>>(emptyList()) }
    var pendingApp by remember { mutableStateOf<GuiAppEntry?>(null) }
    val appListState = rememberLazyListState()
    val filteredApps = remember(apps, appQuery, appFilter, favoriteKeys, recentKeys) {
        val q = appQuery.trim()
        val base = if (q.isEmpty()) apps
        else apps.filter {
            it.name.contains(q, ignoreCase = true) ||
                it.exec.contains(q, ignoreCase = true)
        }
        when (appFilter) {
            GuiAppFilter.ALL -> base
            GuiAppFilter.FAVORITES -> base.filter { it.key in favoriteKeys }
            GuiAppFilter.RECENT -> {
                val order = recentKeys.withIndex().associate { it.value to it.index }
                base.filter { it.key in order }.sortedBy { order[it.key] }
            }
        }
    }

    suspend fun reloadApps(force: Boolean = true) {
        loadingApps = true
        apps = GuiSessionManager.listApps(context, backend, refresh = force)
        loadingApps = false
        // Termux 后端读不到列表时通常只有兜底终端；把权限 / supervisor 的原因说出来，
        // 免得用户只看到一个空列表还以为卡住了。
        appsError = if (backend != GuiBackendKind.BUILTIN && apps.size <= 1) {
            GuiSessionManager.lastBackendError()
        } else {
            null
        }
    }

    val preparing = state is GuiSessionState.Preparing
    val failed = state as? GuiSessionState.Failed
    val exited = state as? GuiSessionState.Exited

    fun startApp(app: GuiAppEntry) {
        GuiSessionManager.markRecentApp(context, backend, app.key)
        recentKeys = GuiSessionManager.recentAppKeys(context, backend)
        GuiSessionManager.launch(
            context,
            GuiLaunchRequest(
                mode = GuiMode.APP,
                title = app.name,
                command = app.exec,
                width = resolution.first,
                height = resolution.second,
                backend = backend
            )
        )
    }
    val progress by GuiSessionManager.progress.collectAsState()
    val desktopInstall by GuiSessionManager.desktopInstall.collectAsState()
    var profile by remember {
        mutableStateOf(GuiSessionManager.desktopProfile(context, backend))
    }
    var installed by remember {
        mutableStateOf(GuiSessionManager.installedDesktops(context, backend))
    }
    var showInstallOptions by remember { mutableStateOf(false) }
    var detectingDesktops by remember { mutableStateOf(true) }
    LaunchedEffect(backend) {
        // 程序列表与桌面探测互不依赖，并行跑：Termux 后端冷启动时少等一轮 supervisor。
        coroutineScope {
            launch {
                // 先用缓存把程序列表填上；缓存为空才真去读。
                // cachedApps 会核对本地目录指纹（一次 listFiles），放到 IO 上做。
                val cached = withContext(Dispatchers.IO) {
                    GuiSessionManager.cachedApps(context, backend)
                }
                if (cached != null) {
                    apps = cached
                    loadingApps = false
                    appsError = null
                } else {
                    // 先用上次落盘的列表把界面填上，再在后台真正刷新一遍：
                    // 冷启动不必对着空列表等 supervisor + 容器扫描。
                    val snapshot = withContext(Dispatchers.IO) {
                        GuiSessionManager.lastKnownApps(context, backend)
                    }
                    if (snapshot != null) {
                        apps = snapshot
                        loadingApps = true
                    }
                    reloadApps(force = true)
                }
            }
            launch {
                // 桌面选择与安装记录都按后端分开：切后端先把该后端的选择和缓存填上。
                showInstallOptions = false
                profile = GuiSessionManager.desktopProfile(context, backend)
                installed = GuiSessionManager.installedDesktops(context, backend)
                favoriteKeys = GuiSessionManager.favoriteAppKeys(context, backend).toSet()
                recentKeys = GuiSessionManager.recentAppKeys(context, backend)
                val needProbe =
                    GuiSessionManager.cachedInstalledDesktops(context, backend) == null
                if (needProbe) {
                    detectingDesktops = true
                    installed = GuiSessionManager.refreshInstalledDesktops(context, backend)
                }
                // 旧版本只有全局记录：该后端没装所选桌面时回退 Openbox，
                // 免得界面显示一个启动时会退化的方案。
                if (profile.isFullDesktop && profile !in installed) {
                    profile = GuiDesktopProfile.OPENBOX
                    GuiSessionManager.setDesktopProfile(context, backend, profile)
                }
                detectingDesktops = false
            }
        }
    }

    // 启动后进度卡片在列表顶部，自动滚回去，免得用户以为卡住了。
    LaunchedEffect(preparing) {
        if (preparing) appListState.scrollToItem(1)
    }
    LaunchedEffect(desktopInstall) {
        val install = desktopInstall
        if (install != null && !install.running && install.error == null) {
            profile = install.profile
            installed = GuiSessionManager.installedDesktops(context, backend)
            showInstallOptions = false
        }
    }

    UnifiedScaffold(
        topBar = {
            com.UIN.Tool.ui.components.unified.ManageTopAppBar(
                titleText = Str.get(R.string.gui_desktop_title),
                onBack = onExit
            )
        }
    ) { padding ->
        LazyColumn(
            state = appListState,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { Text(Str.get(R.string.gui_desktop_desc), style = MaterialTheme.typography.bodyMedium) }

            if (preparing) {
                item {
                    UnifiedCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            UnifiedCircularProgressIndicator(modifier = Modifier.padding(end = 16.dp))
                            Column {
                                Text(
                                    (state as GuiSessionState.Preparing).message,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    Str.get(R.string.gui_first_run_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (progress.isNotEmpty()) {
                            GuiProgressPanel(progress)
                        }
                        UnifiedButton(
                            text = Str.get(R.string.gui_cancel),
                            variant = ButtonVariant.Outlined,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp),
                            onClick = { GuiSessionManager.stop() }
                        )
                    }
                }
            }

            if (failed != null || exited != null) {
                item {
                    UnifiedCard(modifier = Modifier.fillMaxWidth()) {
                        // 捕获 context 在 composable 作用域，供 onClick 使用
                        val context = LocalContext.current
                        Text(
                            text = if (failed != null) failed.message
                            else Str.get(R.string.gui_exited, exited!!.code),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        val log = failed?.logTail ?: exited?.logTail
                        val shown = if (!log.isNullOrBlank()) log
                            else progress.takeLast(12).joinToString("\n")
                        if (shown.isNotBlank()) {
                            Text(
                                text = shown,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 12,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp)
                            )
                        }
                        // 常见错误：dpkg 被中断，给个「修复并重试」入口；否则用最近一次请求重启
                        val needsDpkgFix = shown.contains("dpkg was interrupted") ||
                            shown.contains("dpkg --configure -a")
                        Row(
                            modifier = Modifier.padding(top = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (needsDpkgFix) {
                                UnifiedButton(
                                    text = Str.get(R.string.gui_fix_dpkg_retry),
                                    variant = ButtonVariant.Primary,
                                    onClick = {
                                        GuiSessionManager.launch(
                                            context,
                                            GuiLaunchRequest(
                                                mode = GuiMode.DESKTOP,
                                                title = Str.get(R.string.gui_desktop_title),
                                                width = resolution.first,
                                                height = resolution.second,
                                                backend = backend
                                            )
                                        )
                                    }
                                )
                            } else {
                                UnifiedButton(
                                    text = Str.get(R.string.gui_restart_session),
                                    variant = ButtonVariant.Primary,
                                    onClick = { GuiSessionManager.restart(context) }
                                )
                            }
                            UnifiedButton(
                                text = Str.get(R.string.gui_back_to_launcher),
                                variant = ButtonVariant.Outlined,
                                onClick = onExit
                            )
                        }
                    }
                }
            }

            item {
                UnifiedCard(modifier = Modifier.fillMaxWidth()) {
                    UnifiedSectionTitle(Str.get(R.string.gui_resolution))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // 预设只保留几档常用尺寸，标签仍显示「宽 x 高」的完整格式；
                        // 需要其它宽高比时用右侧的「自定义」档。
                        RESOLUTIONS.forEach { (w, h) ->
                            LauncherFilterChip(
                                label = "$w x $h",
                                selected = resolution == (w to h),
                                enabled = !preparing,
                                onClick = {
                                    resolution = w to h
                                    GuiSessionManager.saveResolution(context, w, h)
                                }
                            )
                        }
                        val customSelected = resolution !in RESOLUTIONS
                        LauncherFilterChip(
                            label = if (customSelected) {
                                "${resolution.first} x ${resolution.second}"
                            } else {
                                Str.get(R.string.gui_resolution_custom)
                            },
                            selected = customSelected,
                            enabled = !preparing,
                            onClick = {
                                customWidthText = resolution.first.toString()
                                customHeightText = resolution.second.toString()
                                customResolutionOpen = true
                            }
                        )
                    }
                }
            }

            item {
                UnifiedCard(modifier = Modifier.fillMaxWidth()) {
                    UnifiedSectionTitle(Str.get(R.string.gui_backend))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        backends.forEach { kind ->
                            LauncherFilterChip(
                                label = backendLabel(kind),
                                selected = backend == kind,
                                enabled = !preparing,
                                onClick = { backend = kind }
                            )
                        }
                    }
                    if (loadingApps) {
                        Row(
                            modifier = Modifier.padding(top = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            UnifiedCircularProgressIndicator(
                                modifier = Modifier
                                    .padding(end = 8.dp)
                                    .size(16.dp)
                            )
                            Text(
                                Str.get(R.string.gui_loading_apps),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Text(
                        Str.get(R.string.gui_backend_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }

            item {
                UnifiedCard(modifier = Modifier.fillMaxWidth()) {
                    UnifiedSectionTitle(Str.get(R.string.gui_desktop_mode))
                    Text(
                        Str.get(R.string.gui_desktop_mode_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    UnifiedButton(
                        text = Str.get(R.string.gui_start_desktop),
                        iconRes = R.drawable.ic_gui_desktop,
                        contentColor = MaterialTheme.colorScheme.primary,
                        borderColor = MaterialTheme.colorScheme.primary,
                        enabled = !preparing && desktopInstall?.running != true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        onClick = {
                            GuiSessionManager.launch(
                                context,
                                GuiLaunchRequest(
                                    mode = GuiMode.DESKTOP,
                                    title = Str.get(R.string.gui_desktop_title),
                                    width = resolution.first,
                                    height = resolution.second,
                                    backend = backend
                                )
                            )
                        }
                    )
                }
            }

            // 完整桌面安装卡片：内置只带 openbox（窗口管理器），想要面板/文件管理器/
            // 桌面图标就装 XFCE 或 LXDE。装完后这里改成「切换」而不是继续显示安装按钮。
            item {
                UnifiedCard(modifier = Modifier.fillMaxWidth()) {
                    UnifiedSectionTitle(Str.get(R.string.gui_desktop_env_title))
                    Text(
                        Str.get(R.string.gui_desktop_env_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (backend == GuiBackendKind.TERMUX_PROOT) {
                        Text(
                            Str.get(R.string.gui_desktop_env_proot_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }

                    if (detectingDesktops) {
                        Text(
                            Str.get(R.string.gui_desktop_detecting),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }

                    // 已安装的方案：Openbox + 已装好的完整桌面，点一下即切换。
                    if (installed.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val options = listOf(GuiDesktopProfile.OPENBOX) +
                                GuiDesktopProfile.values()
                                    .filter { it.isFullDesktop && it in installed }
                            options.forEach { option ->
                                LauncherFilterChip(
                                    label = GuiSessionManager.profileName(option),
                                    selected = profile == option,
                                    enabled = desktopInstall?.running != true,
                                    onClick = {
                                        GuiSessionManager.setDesktopProfile(context, backend, option)
                                        profile = option
                                    }
                                )
                            }
                        }
                    }

                    // 未安装时直接给安装按钮；装过之后收进「安装其它桌面环境」，避免重复入口。
                    val missing = GuiDesktopProfile.values()
                        .filter { it.isFullDesktop && it !in installed }
                    if (missing.isNotEmpty() && !detectingDesktops &&
                        (installed.isEmpty() || showInstallOptions)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            missing.forEach { option ->
                                UnifiedButton(
                                    text = Str.get(
                                        when (option) {
                                            GuiDesktopProfile.XFCE -> R.string.gui_desktop_install_xfce
                                            else -> R.string.gui_desktop_install_lxde
                                        }
                                    ),
                                    size = com.UIN.Tool.ui.components.unified.ButtonSize.Small,
                                    variant = ButtonVariant.Outlined,
                                    enabled = !preparing && desktopInstall?.running != true,
                                    onClick = {
                                        GuiSessionManager.installDesktop(context, option, backend)
                                    }
                                )
                            }
                        }
                    } else if (missing.isNotEmpty() && installed.isNotEmpty() && !detectingDesktops) {
                        UnifiedButton(
                            text = Str.get(R.string.gui_desktop_install_more),
                            size = com.UIN.Tool.ui.components.unified.ButtonSize.Small,
                            variant = ButtonVariant.Text,
                            enabled = desktopInstall?.running != true,
                            onClick = { showInstallOptions = true },
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }

                    Text(
                        Str.get(
                            R.string.gui_desktop_env_current,
                            GuiSessionManager.profileName(profile)
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    val install = desktopInstall
                    when {
                        install != null && install.running -> {
                            Row(
                                modifier = Modifier.padding(top = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                UnifiedCircularProgressIndicator(modifier = Modifier.padding(end = 8.dp))
                                Text(
                                    Str.get(
                                        R.string.gui_desktop_installing,
                                        GuiSessionManager.profileName(install.profile)
                                    ),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            if (progress.isNotEmpty()) GuiProgressPanel(progress)
                        }
                        install != null && install.error != null -> Text(
                            Str.get(R.string.gui_desktop_install_failed, install.error),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                        install != null -> Text(
                            Str.get(
                                R.string.gui_desktop_install_done,
                                GuiSessionManager.profileName(install.profile)
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        Str.get(R.string.gui_apps_title),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    if (loadingApps) {
                        UnifiedCircularProgressIndicator(
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .size(18.dp)
                        )
                    }
                    UnifiedButton(
                        text = Str.get(R.string.gui_refresh),
                        icon = Icons.Default.Refresh,
                        size = com.UIN.Tool.ui.components.unified.ButtonSize.Small,
                        variant = ButtonVariant.Text,
                        enabled = !loadingApps,
                        onClick = { scope.launch { reloadApps() } }
                    )
                }
            }

            item {
                UnifiedTextField(
                    value = appQuery,
                    onValueChange = { appQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = Str.get(R.string.gui_apps_search),
                    placeholder = Str.get(R.string.gui_apps_search_hint),
                    leadingIcon = Icons.Default.Search
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GuiAppFilter.entries.forEach { filter ->
                        LauncherFilterChip(
                            label = appFilterLabel(filter),
                            selected = appFilter == filter,
                            enabled = !loadingApps,
                            onClick = { appFilter = filter }
                        )
                    }
                }
            }

            if (appsError != null) {
                item {
                    Text(
                        appsError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            if (!loadingApps && filteredApps.isEmpty()) {
                item {
                    Text(
                        when {
                            appFilter == GuiAppFilter.FAVORITES ->
                                Str.get(R.string.gui_apps_no_favorites)
                            appFilter == GuiAppFilter.RECENT ->
                                Str.get(R.string.gui_apps_no_recent)
                            apps.isEmpty() -> Str.get(R.string.gui_apps_empty)
                            else -> Str.get(R.string.gui_apps_no_match)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            items(filteredApps, key = { it.key }) { app ->
                val favorite = app.key in favoriteKeys
                UnifiedCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        if (desktopInstall?.running != true) {
                            if (preparing) pendingApp = app else startApp(app)
                        }
                    }
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(app.name, style = MaterialTheme.typography.titleSmall)
                            if (!app.comment.isNullOrBlank()) {
                                Text(
                                    app.comment,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                app.exec,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        UnifiedIconButton(
                            icon = if (favorite) Icons.Default.Star else Icons.Default.StarBorder,
                            contentDescription = Str.get(
                                if (favorite) R.string.gui_apps_unfavorite
                                else R.string.gui_apps_favorite
                            ),
                            tint = if (favorite) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            onClick = {
                                val now = GuiSessionManager.toggleFavoriteApp(
                                    context, backend, app.key
                                )
                                favoriteKeys = if (now) favoriteKeys + app.key
                                else favoriteKeys - app.key
                            }
                        )
                    }
                }
            }

            item { Column(Modifier.padding(bottom = 24.dp)) {} }
        }
    }

    // 8.1.0：单会话模型下，准备阶段点另一个程序会替换当前会话 —— 先问一句。
    pendingApp?.let { app ->
        UnifiedDialog(
            onDismissRequest = { pendingApp = null },
            title = Str.get(R.string.gui_replace_session_title),
            content = {
                Text(Str.get(R.string.gui_replace_session_message, app.name))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    UnifiedDialogTextButton(onClick = { pendingApp = null }) {
                        Text(Str.get(R.string.cancel))
                    }
                    UnifiedDialogTextButton(
                        onClick = {
                            pendingApp = null
                            startApp(app)
                        },
                        contentColor = MaterialTheme.colorScheme.primary
                    ) {
                        Text(Str.get(R.string.gui_replace_session_confirm))
                    }
                }
            }
        )
    }

    if (customResolutionOpen) {
        val w = customWidthText.trim().toIntOrNull()
        val h = customHeightText.trim().toIntOrNull()
        val inRange = w != null && h != null &&
            w in CUSTOM_MIN_WIDTH..CUSTOM_MAX_DIMENSION &&
            h in CUSTOM_MIN_HEIGHT..CUSTOM_MAX_DIMENSION
        val tooLarge = if (w != null && h != null) {
            w.toLong() * h.toLong() > CUSTOM_MAX_PIXELS
        } else {
            false
        }
        val valid = inRange && !tooLarge
        val error = when {
            customWidthText.isBlank() || customHeightText.isBlank() -> null
            !inRange -> Str.get(
                R.string.gui_resolution_range,
                CUSTOM_MIN_WIDTH,
                CUSTOM_MAX_DIMENSION,
                CUSTOM_MIN_HEIGHT,
                CUSTOM_MAX_DIMENSION
            )
            tooLarge -> Str.get(R.string.gui_resolution_too_large)
            else -> null
        }
        UnifiedDialog(
            onDismissRequest = { customResolutionOpen = false },
            title = Str.get(R.string.gui_resolution_custom_title),
            content = {
                Text(
                    Str.get(R.string.gui_resolution_custom_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    UnifiedTextField(
                        value = customWidthText,
                        onValueChange = {
                            customWidthText = it.filter { ch -> ch.isDigit() }.take(5)
                        },
                        modifier = Modifier.weight(1f),
                        label = Str.get(R.string.gui_resolution_width),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number
                        )
                    )
                    UnifiedTextField(
                        value = customHeightText,
                        onValueChange = {
                            customHeightText = it.filter { ch -> ch.isDigit() }.take(5)
                        },
                        modifier = Modifier.weight(1f),
                        label = Str.get(R.string.gui_resolution_height),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number
                        )
                    )
                }
                if (error != null) {
                    Text(
                        error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            },
            confirmButton = {
                UnifiedButton(
                    text = Str.get(R.string.ok),
                    variant = ButtonVariant.Primary,
                    enabled = valid,
                    onClick = {
                        if (w != null && h != null && valid) {
                            resolution = w to h
                            GuiSessionManager.saveResolution(context, w, h)
                            customResolutionOpen = false
                        }
                    }
                )
            },
            dismissButton = {
                UnifiedButton(
                    text = Str.get(R.string.cancel),
                    variant = ButtonVariant.Outlined,
                    onClick = { customResolutionOpen = false }
                )
            }
        )
    }
}

/** 启动器程序筛选档。 */
private enum class GuiAppFilter { ALL, FAVORITES, RECENT }

private fun appFilterLabel(filter: GuiAppFilter): String = Str.get(
    when (filter) {
        GuiAppFilter.ALL -> R.string.gui_apps_filter_all
        GuiAppFilter.FAVORITES -> R.string.gui_apps_filter_favorites
        GuiAppFilter.RECENT -> R.string.gui_apps_filter_recent
    }
)

// 设备分辨率读不到时的兜底档：多数 1080p 手机横屏高度正好 1080，可按 1:1 显示。
private val DEFAULT_RESOLUTION = 1920 to 1080

// 自定义分辨率边界与 RfbClient 的帧缓冲上限保持一致：单边 8192，总像素 1200 万。
// 下限避免把 Xvfb 设成小到放不下标题栏的尺寸。
private const val CUSTOM_MIN_WIDTH = 320
private const val CUSTOM_MIN_HEIGHT = 240
private const val CUSTOM_MAX_DIMENSION = 8192
private const val CUSTOM_MAX_PIXELS = 12L * 1024L * 1024L

private val RESOLUTIONS = listOf(
    1024 to 768,
    1280 to 800,
    1920 to 1080,
    2560 to 1600,
)

/**
 * 按设备物理长/短边挑最接近的预设：优先让远端高度贴近屏幕短边，
 * 横屏时就能按 1:1 显示，避免放大插值造成的模糊。
 */
private fun nearestResolution(longPx: Float, shortPx: Float): Pair<Int, Int> =
    RESOLUTIONS.minByOrNull { (w, h) ->
        abs(w - longPx) + abs(h - shortPx)
    } ?: DEFAULT_RESOLUTION

/**
 * 安装 / 启动进度的实时窗口：固定高度、等宽字体、自动滚到最后一行。
 * 内容来自 [GuiSessionManager.progress]，完整的输出仍在应用日志（GuiExec）。
 */
@Composable
private fun GuiProgressPanel(lines: List<String>) {
    val listState = rememberLazyListState()
    LaunchedEffect(lines.size) {
        if (lines.isNotEmpty()) listState.scrollToItem(lines.lastIndex)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
            .padding(8.dp)
    ) {
        Text(
            Str.get(R.string.gui_progress_title),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .padding(top = 4.dp)
        ) {
            items(lines) { line ->
                Text(
                    text = line,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}

/**
 * 启动器里的标签直接复用 [UnifiedChip] —— 与「UI 个性化 → 深浅色切换」同一套
 * 配色、圆角、新拟态/玻璃态处理，不再单独维护一份 FilterChip 样式。
 */
@Composable
private fun LauncherFilterChip(
    label: String,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    UnifiedChip(
        label = label,
        selected = selected,
        onClick = onClick,
        enabled = enabled
    )
}

@Composable
private fun backendLabel(kind: GuiBackendKind): String = when (kind) {
    GuiBackendKind.BUILTIN -> Str.get(R.string.gui_backend_builtin)
    GuiBackendKind.TERMUX -> Str.get(R.string.gui_backend_termux)
    GuiBackendKind.TERMUX_PROOT -> Str.get(R.string.gui_backend_termux_proot)
}
