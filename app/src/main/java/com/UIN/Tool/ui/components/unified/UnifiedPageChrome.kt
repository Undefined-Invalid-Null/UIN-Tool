package com.UIN.Tool.ui.components.unified

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import com.UIN.Tool.R
import com.UIN.Tool.ui.components.unified.UnifiedIconButton
import com.UIN.Tool.ui.theme.AppColors
import com.UIN.Tool.ui.theme.AppDimens
import com.UIN.Tool.ui.theme.LocalUiSkin
import com.UIN.Tool.utils.Str
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.ScrollBehavior as MiuixScrollBehaviorType
import top.yukonga.miuix.kmp.basic.TopAppBar as MiuixTopAppBar
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * miuix 风格下由 [UnifiedScaffold] 提供的顶栏滚动行为。
 *
 * 为什么放在 CompositionLocal 里：大标题折叠需要「顶栏」和「内容滚动容器」
 * 共用同一个 `ScrollBehavior`，而 `Scaffold` 的 `topBar` 槽和 `content` 槽是
 * 两个兄弟节点。`UnifiedScaffold` 创建行为并向下提供，`ManageTopAppBar`
 * 直接取用，页面代码不用改一行就能获得折叠联动。
 */
val LocalMiuixTopBarScrollBehavior = androidx.compose.runtime.staticCompositionLocalOf<MiuixScrollBehaviorType?> { null }


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageTopAppBar(
    titleText: String,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    // k.txt 第 7 条：文件管理页也改用同一套页面顶栏 —— 路径需要可点/长按，
    // 因此允许调用方替换标题与导航图标，容器色、高度、动作区样式仍与开发/管理页一致。
    titleContent: (@Composable () -> Unit)? = null,
    navigationIcon: (@Composable () -> Unit)? = null,
    // k.txt 第 7 条：文件页嵌在 MainActivity 的 Scaffold 里，那里已经让出了状态栏；
    // 再让 TopAppBar 加一次状态栏内边距会多出一条大空白。允许调用方显式传入 0 内边距。
    windowInsets: WindowInsets = TopAppBarDefaults.windowInsets
) {
    val container = AppColors.pageBackground()
    val content = MaterialTheme.colorScheme.onBackground

    // 导航图标 / 动作区的渲染与皮肤无关，两种顶栏共用，避免两处漂移。
    val navigationSlot: @Composable () -> Unit = {
        if (navigationIcon != null) {
            CompositionLocalProvider(LocalContentColor provides content) {
                navigationIcon()
            }
        } else if (onBack != null) {
            UnifiedIconButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                onClick = onBack,
                contentDescription = Str.get(R.string.back),
                tint = content,
            )
        }
    }
    val actionsSlot: @Composable RowScope.() -> Unit = {
        CompositionLocalProvider(LocalContentColor provides content) {
            actions()
        }
    }

    // miuix 风格：换成 HyperOS 的「大标题 + 滚动折叠」顶栏。
    //
    // 形态与 Material3 的差别是三重的：标题居中（52dp 收起态）、展开时是
    // 28sp 大标题、上滑时整条顶栏折到 52dp。折叠联动靠 [LocalMiuixTopBarScrollBehavior]
    // —— 由 UnifiedScaffold 创建、挂在内容滚动容器的父节点上，页面无需改代码。
    //
    // 仍然保留的两个限制：
    // 1. `titleContent`（文件页可点/长按的路径）没有等价插槽，只能继续用 M3 顶栏；
    // 2. miuix 顶栏**无条件**补一次 `systemBars.top`（`defaultWindowInsetsPadding`
    //    只关掉左右两侧的 cutout / 导航栏 padding，关不掉顶部）—— 嵌在 MainActivity
    //    Scaffold 里、显式传 0 inset 的文件页如果走 miuix 顶栏会多出一条空白。
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val hasWindowInsets = windowInsets.getTop(density) != 0 ||
        windowInsets.getBottom(density) != 0 ||
        windowInsets.getLeft(density, layoutDirection) != 0 ||
        windowInsets.getRight(density, layoutDirection) != 0
    val miuixBehavior = LocalMiuixTopBarScrollBehavior.current
    val useMiuixBar = LocalUiSkin.current.id == "miuix" &&
        titleContent == null &&
        hasWindowInsets

    if (useMiuixBar) {
        MiuixTopAppBar(
            title = titleText,
            largeTitle = titleText,
            modifier = Modifier.fillMaxWidth(),
            color = container,
            titleColor = content,
            largeTitleColor = content,
            navigationIcon = navigationSlot,
            actions = actionsSlot,
            scrollBehavior = miuixBehavior,
        )
    } else {
        TopAppBar(
            windowInsets = windowInsets,
            title = {
                if (titleContent != null) {
                    CompositionLocalProvider(LocalContentColor provides content) {
                        titleContent()
                    }
                } else {
                    Text(titleText, color = content)
                }
            },
            navigationIcon = navigationSlot,
            actions = actionsSlot,
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = container,
                titleContentColor = content,
                navigationIconContentColor = content,
                actionIconContentColor = content
            )
        )
    }
}


/**
 * 当前时间字符串（HH:mm），用于“上次更新”展示
 */
fun currentTimeString(): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())


/**
 * “上次更新: HH:mm” 说明文字，显示时淡入、1 秒后淡出
 */
@Composable
fun LastUpdatedCaption(time: String?, modifier: Modifier = Modifier) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(time) {
        if (time != null) {
            visible = true
            delay(1000)
            visible = false
        } else {
            visible = false
        }
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(300)),
        exit = fadeOut(animationSpec = tween(400)),
        modifier = modifier
    ) {
        UnifiedCaptionText(text = Str.get(R.string.last_update_time, time ?: ""))
    }
}


/**
 * 下拉刷新指示器：使用主题色替换 Material 默认紫色背景
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PullRefreshIndicator(
    isRefreshing: Boolean,
    state: PullToRefreshState,
    modifier: Modifier = Modifier
) {
    PullToRefreshDefaults.Indicator(
        state = state,
        isRefreshing = isRefreshing,
        modifier = modifier,
        containerColor = if (AppColors.glassEnabled()) AppColors.glassBackground() else MaterialTheme.colorScheme.surface,
        color = MaterialTheme.colorScheme.primary
    )
}


/**
 * 骨架屏：插件/仓库列表加载占位，用呼吸闪烁的灰色卡片替代整屏转圈
 */
@Composable
fun PluginListSkeleton(
    itemCount: Int = 5,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "skeleton")
    val pulse by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.75f,
        animationSpec = infiniteRepeatable(
            animation = tween(700),
            repeatMode = RepeatMode.Reverse
        ),
        label = "skeleton_alpha"
    )
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        repeat(itemCount) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(76.dp),
                shape = RoundedCornerShape(AppDimens.cardCornerRadius),
                border = null,
                colors = CardDefaults.cardColors(
                    containerColor = if (AppColors.glassEnabled()) AppColors.glassBackground() else MaterialTheme.colorScheme.surface
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(AppDimens.radiusMedium))
                            .background(
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = pulse)
                            )
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.6f)
                                .height(14.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = pulse)
                                )
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.35f)
                                .height(12.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = pulse)
                                )
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .height(32.dp)
                            .clip(RoundedCornerShape(AppDimens.radiusMedium))
                            .background(
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = pulse)
                            )
                    )
                }
            }
        }
    }
}
