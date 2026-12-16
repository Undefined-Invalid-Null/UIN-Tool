// app/src/main/java/com/UIN/Tool/ui/components/unified/UnifiedContainers.kt
package com.UIN.Tool.ui.components.unified

import android.os.Build
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgeDefaults
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonElevation
import androidx.compose.material3.Card
import androidx.compose.material3.CardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CardElevation
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DrawerDefaults
import androidx.compose.material3.DrawerState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FabPosition
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.UIN.Tool.R
import com.UIN.Tool.ui.theme.AppColors
import com.UIN.Tool.utils.Str
import com.UIN.Tool.ui.theme.LocalUiSkin
import com.UIN.Tool.ui.theme.LocalLiquidGlassOverlayBackdrop
import com.UIN.Tool.ui.theme.glassAlpha
import com.UIN.Tool.ui.theme.isLiquidGlassStyle
import com.UIN.Tool.ui.theme.liquidGlass
import com.UIN.Tool.ui.theme.liquidGlassOverlayBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.rememberTopAppBarState
import top.yukonga.miuix.kmp.basic.PullToRefresh as MiuixPullToRefresh
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.rememberScrollBarAdapter
import top.yukonga.miuix.kmp.basic.verticalScrollBar
import top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi

/**
 * 8.2.0 收敛：结构性容器/基础组件的统一入口。
 *
 * 这些组件没有明显的「皮肤差异」——`Surface` / `Scaffold` / `Card` 只是承载布局，
 * `TextButton` / `OutlinedButton` 的语义由调用点决定，`Badge` 是角标。这里保持
 * 与 Material3 完全一致的参数与像素输出，只把调用点从页面层收进 Unified，
 * 让 `scripts/check_material3_imports.py` 能守住新增直连。
 */

@Composable
fun UnifiedSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RectangleShape,
    color: Color = MaterialTheme.colorScheme.surface,
    contentColor: Color = contentColorFor(color),
    tonalElevation: Dp = 0.dp,
    shadowElevation: Dp = 0.dp,
    border: BorderStroke? = null,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier,
        shape = shape,
        color = color,
        contentColor = contentColor,
        tonalElevation = tonalElevation,
        shadowElevation = shadowElevation,
        border = border,
        content = content
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnifiedScaffold(
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    snackbarHost: @Composable () -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    floatingActionButtonPosition: FabPosition = FabPosition.End,
    containerColor: Color = MaterialTheme.colorScheme.background,
    contentColor: Color = contentColorFor(containerColor),
    contentWindowInsets: WindowInsets = ScaffoldDefaults.contentWindowInsets,
    content: @Composable (PaddingValues) -> Unit
) {
    // miuix 风格：创建顶栏折叠行为，同时提供给 topBar（取用）与 content（挂 nestedScroll）。
    //
    // `initialHeightOffsetLimit = 0f` 很关键：没有大标题顶栏使用这个行为时，
    // 上限保持 0，`onPreScroll` 里 `heightOffset` 被夹在 [0,0]，不会吃掉滚动量
    // —— 否则页面里没有折叠顶栏时列表会滚不动。`canScroll` 再按「上限被顶栏
    // 改成负数」二次确认。
    val isMiuix = LocalUiSkin.current.id == "miuix"
    val miuixBarState = rememberTopAppBarState(initialHeightOffsetLimit = 0f)
    // lambda 必须 remember：MiuixScrollBehavior 内部按 canScroll 做 remember 键，
    // 每次重组新建 lambda 会让它重建行为对象、换掉 nestedScrollConnection。
    val miuixCanScroll = remember(miuixBarState) { { miuixBarState.heightOffsetLimit < 0f } }
    // 动画规格也要 remember：MiuixScrollBehavior 的默认参数是每次调用新建的 spring(...)，
    // 拿它当 remember 键会每帧重建 behavior（nestedScrollConnection 跟着换）。
    val miuixSnapSpec = remember { spring<Float>(stiffness = 2500f) }
    val miuixFlingSpec = rememberSplineBasedDecay<Float>()
    val miuixBarBehavior = if (isMiuix) {
        MiuixScrollBehavior(
            state = miuixBarState,
            canScroll = miuixCanScroll,
            snapAnimationSpec = miuixSnapSpec,
            flingAnimationSpec = miuixFlingSpec,
        )
    } else {
        null
    }

    CompositionLocalProvider(LocalMiuixTopBarScrollBehavior provides miuixBarBehavior) {
        Scaffold(
            modifier = modifier,
            topBar = topBar,
            bottomBar = bottomBar,
            snackbarHost = snackbarHost,
            floatingActionButton = floatingActionButton,
            floatingActionButtonPosition = floatingActionButtonPosition,
            containerColor = containerColor,
            contentColor = contentColor,
            contentWindowInsets = contentWindowInsets,
        ) { padding ->
            if (miuixBarBehavior != null) {
                // nestedScroll 必须挂在**滚动容器的祖先**上：事件从 LazyColumn 往上冒泡，
                // 先经过这里再离开页面。顶栏与列表是 Scaffold 的两个兄弟槽位，
                // 只能靠这一层把两者接起来。
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .nestedScroll(miuixBarBehavior.nestedScrollConnection)
                ) {
                    content(padding)
                }
            } else {
                content(padding)
            }
        }
    }
}

/**
 * 与 Material3 [Card] 逐参数一致的「承载卡」。
 *
 * 给启动页、更新弹窗这类「透明卡片 + 自绘内层」的场景使用；带 Unified 行为
 * （点击/长按/新拟态/玻璃）的卡片仍然用 [UnifiedCard]。
 */
@Composable
fun UnifiedContainerCard(
    modifier: Modifier = Modifier,
    shape: Shape = CardDefaults.shape,
    colors: CardColors = CardDefaults.cardColors(),
    elevation: CardElevation = CardDefaults.cardElevation(),
    border: BorderStroke? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier,
        shape = shape,
        colors = colors,
        elevation = elevation,
        border = border,
        content = content
    )
}

@Composable
fun UnifiedTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.textShape,
    colors: ButtonColors = ButtonDefaults.textButtonColors(),
    elevation: ButtonElevation? = null,
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.TextButtonContentPadding,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit
) {
    TextButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = shape,
        colors = colors,
        elevation = elevation,
        border = border,
        contentPadding = contentPadding,
        interactionSource = interactionSource,
        content = content
    )
}

@Composable
fun UnifiedOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.outlinedShape,
    colors: ButtonColors = ButtonDefaults.outlinedButtonColors(),
    elevation: ButtonElevation? = null,
    border: BorderStroke? = ButtonDefaults.outlinedButtonBorder(enabled),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = shape,
        colors = colors,
        elevation = elevation,
        border = border,
        contentPadding = contentPadding,
        interactionSource = interactionSource,
        content = content
    )
}

@Composable
fun UnifiedBadge(
    modifier: Modifier = Modifier,
    containerColor: Color = BadgeDefaults.containerColor,
    contentColor: Color = contentColorFor(containerColor),
    content: @Composable RowScope.() -> Unit = {}
) {
    Badge(
        modifier = modifier,
        containerColor = containerColor,
        contentColor = contentColor,
        content = content
    )
}

@Composable
fun UnifiedBadgedBox(
    badge: @Composable BoxScope.() -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    androidx.compose.material3.BadgedBox(
        badge = badge,
        modifier = modifier,
        content = content
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnifiedTopAppBar(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    colors: TopAppBarColors = TopAppBarDefaults.topAppBarColors(),
    scrollBehavior: TopAppBarScrollBehavior? = null
) {
    TopAppBar(
        title = title,
        modifier = modifier,
        navigationIcon = navigationIcon,
        actions = actions,
        colors = colors,
        scrollBehavior = scrollBehavior
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnifiedModalBottomSheet(
    onDismissRequest: () -> Unit,
    sheetState: SheetState,
    modifier: Modifier = Modifier,
    shape: Shape = BottomSheetDefaults.ExpandedShape,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    contentColor: Color = contentColorFor(containerColor),
    content: @Composable ColumnScope.() -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        shape = shape,
        containerColor = containerColor,
        contentColor = contentColor,
        content = content
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnifiedCenterAlignedTopAppBar(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    colors: TopAppBarColors = TopAppBarDefaults.centerAlignedTopAppBarColors(),
    scrollBehavior: TopAppBarScrollBehavior? = null
) {
    CenterAlignedTopAppBar(
        title = title,
        modifier = modifier,
        navigationIcon = navigationIcon,
        actions = actions,
        colors = colors,
        scrollBehavior = scrollBehavior
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnifiedPullToRefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    state: PullToRefreshState = rememberPullToRefreshState(),
    contentAlignment: Alignment = Alignment.TopStart,
    indicator: @Composable BoxScope.() -> Unit = {
        PullToRefreshDefaults.Indicator(
            state = state,
            isRefreshing = isRefreshing,
            modifier = Modifier.align(Alignment.TopCenter)
        )
    },
    content: @Composable BoxScope.() -> Unit
) {
    if (LocalUiSkin.current.id == "miuix") {
        // HyperOS 下拉刷新：小球 + 「下拉刷新 / 松开刷新 / 正在刷新…」三段文字提示。
        // 页面仍然持有 Material 的 state 与 indicator（签名不变），miuix 分支不使用它们。
        val barBehavior = LocalMiuixTopBarScrollBehavior.current
        MiuixPullToRefresh(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = modifier,
            topAppBarScrollBehavior = barBehavior,
            color = MaterialTheme.colorScheme.primary,
            refreshTexts = listOf(
                Str.get(R.string.pull_to_refresh_hint),
                Str.get(R.string.release_to_refresh_hint),
                Str.get(R.string.refreshing_hint),
                Str.get(R.string.refresh_done_hint),
            ),
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = contentAlignment,
            ) {
                content()
            }
        }
    } else {
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = modifier,
            state = state,
            contentAlignment = contentAlignment,
            indicator = indicator,
            content = content
        )
    }
}

/**
 * miuix 皮肤下的列表快速滚动条（可拖拽）。
 *
 * 只有 miuix 风格才挂：它是 HyperOS 长列表的固定配件 —— 滚动时浮出一条细拇指，
 * 可按住拖动，静止后淡出。默认 / 新拟态返回原 Modifier，像素不变。
 *
 * 用法：`LazyColumn(modifier = Modifier.fillMaxSize().unifiedVerticalScrollBar(state))`
 */
@OptIn(ExperimentalScrollBarApi::class)
@Composable
fun Modifier.unifiedVerticalScrollBar(
    state: LazyListState,
    topAppBarScrollBehavior: ScrollBehavior? = LocalMiuixTopBarScrollBehavior.current,
): Modifier {
    if (LocalUiSkin.current.id != "miuix") return this
    val adapter = rememberScrollBarAdapter(state)
    return this.verticalScrollBar(
        adapter = adapter,
        topAppBarScrollBehavior = topAppBarScrollBehavior,
    )
}

@Composable
fun UnifiedModalNavigationDrawer(
    drawerContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    drawerState: DrawerState = rememberDrawerState(DrawerValue.Closed),
    gesturesEnabled: Boolean = true,
    scrimColor: Color = DrawerDefaults.scrimColor,
    content: @Composable () -> Unit
) {
    // 液态玻璃：把抽屉**背后的页面内容**单独录一层。抽屉与页面是同一窗口里的
    // 兄弟节点，录在页面这一侧、画在抽屉那一侧，抽屉才能采样到真实内容。
    // 若复用主题根的背景录屏，只能采到平滑渐变，模糊后几乎看不出玻璃感。
    val isGlass = isLiquidGlassStyle() && AppColors.glassEnabled() &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    // 录屏默认只录内容；页面背景（渐变模式）在 Scaffold 之下，不在这一层里。
    // 先铺一层主题底色，避免玻璃采样到透明像素后发黑。
    val glassBase = MaterialTheme.colorScheme.background
    val overlayBackdrop = rememberLayerBackdrop {
        drawRect(glassBase)
        drawContent()
    }
    ModalNavigationDrawer(
        drawerContent = {
            CompositionLocalProvider(
                LocalLiquidGlassOverlayBackdrop provides if (isGlass) overlayBackdrop else null
            ) {
                drawerContent()
            }
        },
        modifier = modifier,
        drawerState = drawerState,
        gesturesEnabled = gesturesEnabled,
        scrimColor = scrimColor,
        content = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (isGlass) Modifier.layerBackdrop(overlayBackdrop) else Modifier)
            ) {
                content()
            }
        }
    )
}

@Composable
fun UnifiedModalDrawerSheet(
    modifier: Modifier = Modifier,
    drawerShape: Shape = DrawerDefaults.shape,
    drawerContainerColor: Color = DrawerDefaults.modalContainerColor,
    drawerContentColor: Color = contentColorFor(drawerContainerColor),
    drawerTonalElevation: Dp = DrawerDefaults.ModalDrawerElevation,
    windowInsets: WindowInsets = DrawerDefaults.windowInsets,
    content: @Composable ColumnScope.() -> Unit
) {
    // 液态玻璃抽屉：M3 的 Surface 只负责圆角与触控，底色交给玻璃绘制。
    // 抽屉背景里的渐变 / 不透明面板必须由调用方在玻璃风格下跳过，否则会把
    // 已经画好的玻璃整块盖住（见各侧栏里的 gradientBrush 分支）。
    val glassBackdrop = if (isLiquidGlassStyle()) liquidGlassOverlayBackdrop() else null
    val glass = glassBackdrop != null
    // 抽屉底色可能已经是半透明的 glass_background；这里只压低、不换色。
    // 同时给一个 0.45 的下限 —— 用户把「半透明效果」调到很低时，抽屉文字
    // 不能直接压在清晰的页面内容上。
    val glassTint = drawerContainerColor.glassAlpha(0.6f).let {
        if (it.alpha < 0.45f) it.copy(alpha = 0.45f) else it
    }
    ModalDrawerSheet(
        modifier = if (glass) {
            modifier.liquidGlass(
                backdrop = glassBackdrop!!,
                shape = drawerShape,
                tint = glassTint,
                blurRadius = 18.dp,
                refractionHeight = 18.dp,
                refractionAmount = 34.dp,
            )
        } else {
            modifier
        },
        drawerShape = drawerShape,
        drawerContainerColor = if (glass) Color.Transparent else drawerContainerColor,
        drawerContentColor = drawerContentColor,
        drawerTonalElevation = if (glass) 0.dp else drawerTonalElevation,
        windowInsets = windowInsets,
        content = content
    )
}
