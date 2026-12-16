// app/src/main/java/com/UIN/Tool/ui/components/unified/UnifiedComponents.kt
package com.UIN.Tool.ui.components.unified

import com.UIN.Tool.R
import com.UIN.Tool.utils.Str
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.tween
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import com.UIN.Tool.ui.theme.AppColors
import com.UIN.Tool.ui.theme.AppDimens
import com.UIN.Tool.ui.theme.LocalUiStyle
import com.UIN.Tool.ui.theme.LocalUiSkin
import com.UIN.Tool.ui.theme.ButtonSpec
import com.UIN.Tool.ui.theme.CardSpec
import com.UIN.Tool.ui.theme.TextFieldSpec
import com.UIN.Tool.ui.theme.TextFieldValueSpec
import com.UIN.Tool.ui.theme.SwitchSpec
import com.UIN.Tool.ui.theme.SelectionSpec
import com.UIN.Tool.ui.theme.RadioSpec
import com.UIN.Tool.ui.theme.ChipSpec
import com.UIN.Tool.ui.theme.MenuItemSpec
import com.UIN.Tool.ui.theme.IconButtonSpec
import com.UIN.Tool.ui.theme.ProgressSpec
import com.UIN.Tool.ui.theme.CircularProgressSpec
import com.UIN.Tool.ui.theme.SliderSpec
import com.UIN.Tool.ui.theme.isBoldEnabled
import com.UIN.Tool.utils.UIConfig
import androidx.compose.material3.LocalContentColor

enum class ButtonVariant {
    Primary,
    Secondary,
    Outlined,
    Text,
    Destructive,
    Success,
    Warning
}

enum class ButtonSize(
    val height: Dp,
    val minWidth: Dp,
    /** 兜底圆角；Medium 的实际值见 [effectiveCornerRadius]。 */
    val cornerRadius: Dp,
    val fontSize: Float
) {
    Small(
        height = 32.dp,
        minWidth = 64.dp,
        cornerRadius = 8.dp,
        fontSize = 12f
    ),
    Medium(
        height = 44.dp,
        minWidth = 80.dp,
        // 与 AppDimens.buttonCornerRadius 的未初始化兜底值一致（12.dp）
        cornerRadius = 12.dp,
        fontSize = 14f
    ),
    Large(
        height = 56.dp,
        minWidth = 100.dp,
        cornerRadius = 16.dp,
        fontSize = 16f
    );

    /**
     * 按钮实际使用的圆角：Medium 跟随「按钮圆角」配置（[AppDimens.buttonCornerRadius] 动态读取），
     * Small/Large 固定。原先直接把 AppDimens.buttonCornerRadius 写进枚举构造器 ——
     * 枚举类初始化只求值一次，之后配置页怎么改按钮圆角都不会生效。
     */
    val effectiveCornerRadius: Dp
        get() = if (this == Medium) AppDimens.buttonCornerRadius else cornerRadius
}

enum class IconPosition {
    Start,
    End
}

// ==================== 统一按钮 ====================

/**
 * 「当前是否在弹窗里」—— 由 `UnifiedDialog` 的按钮槽位注入。
 *
 * 用户反馈 e29：**弹窗里的按钮一律不铺底色，最多给文字上色**（原话「不要加背景
 * （主题色背景或者红色背景），最多只能给文字着色。整个软件都改一下」）。
 *
 * 全软件有几十处调用点，逐个改必然漏；所以由对话框统一打标记、按钮自己降级 ——
 * 一处生效，以后新增的弹窗也自动合规。**只在按钮槽位里为 true**，
 * 页面正文里的 `UnifiedButton`（底栏、卡片、工具条）不受影响。
 */
val LocalInDialog = staticCompositionLocalOf { false }

/**
 * 弹窗内「第一个输入框自动聚焦」的认领令牌（i.txt 第 4 条）。
 *
 * 由 [com.UIN.Tool.ui.components.unified.UnifiedDialog] / `UnifiedAlertDialog` 在正文外
 * 提供一份；输入框组合时**先到先得** —— 弹窗里通常从上到下排字段，最上面的那个就是
 * 用户要输入的第一个。认领后自动 requestFocus 并弹键盘，其余字段不再抢。
 */
class DialogAutoFocus {
    internal var claimed = false
}

val LocalDialogAutoFocus = staticCompositionLocalOf<DialogAutoFocus?> { null }

/**
 * 给当前输入框申请「弹窗首个字段」的自动聚焦；不是首个/不在弹窗里 → 返回 null，调用方
 * 什么都不用做。`enabled = false` 的字段不认领（例如压缩框「加入已有包」时名字框禁用，
 * 该轮到密码框）。
 */
@Composable
fun rememberDialogAutoFocus(enabled: Boolean = true): FocusRequester? {
    val state = LocalDialogAutoFocus.current ?: return null
    val mine = remember { enabled && !state.claimed }
    if (mine) state.claimed = true
    val requester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        if (!mine) return@LaunchedEffect
        // 等一帧让字段挂上焦点节点；直接 requestFocus 在首次组合里可能找不到节点。
        kotlinx.coroutines.delay(80)
        runCatching { requester.requestFocus() }
        keyboard?.show()
    }
    return if (mine) requester else null
}

/** 任意输入框的 modifier 版自动聚焦（M3 原生 `OutlinedTextField` 也能用）。 */
@Composable
fun Modifier.dialogAutoFocus(enabled: Boolean = true): Modifier {
    val requester = rememberDialogAutoFocus(enabled) ?: return this
    return focusRequester(requester)
}

/**
 * o.txt 第 3 条：新拟态下**所有带影子的控件共用的那一层不透明表面**。
 *
 * 新拟态的凸起是「先画一整块影子，再在上面盖表面」。表面若透明，影子底板就整片露出来 ——
 * 用户看到的就是「一块灰蒙蒙的阴影」，而不是浮起的按钮。文字按钮与图标按钮必须用同一层
 * 表面，否则同一排控件里一个白、一个灰。
 *
 *  - 玻璃模式：跟玻璃底（透出页面渐变）；
 *  - 深色：跟 surface（白色蒙层会把暗色主题洗灰）；
 *  - 浅色：纯白 —— 这是「白色覆盖层」的直译，也让浮起的控件与同色的页面材质区分开。
 */
@Composable
internal fun neuSurfaceFill(): Color = when {
    AppColors.glassEnabled() -> AppColors.glassBackground()
    // p.txt 第 2 条（用户）：新拟态按钮的覆盖层**不能硬编码纯白** —— 浅色主题下
    // 那块 #FFFFFF 与页面卡片底色对不上，按钮像贴了一张白纸。这里直接取卡片底色
    // （AppColors.cardBackground() 就是主题 surface），深浅色都跟着背景走。
    else -> AppColors.cardBackground()
}

@Composable
fun UnifiedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: ButtonVariant = ButtonVariant.Primary,
    size: ButtonSize = ButtonSize.Medium,
    enabled: Boolean = true,
    loading: Boolean = false,
    icon: ImageVector? = null,
    iconPosition: IconPosition = IconPosition.Start,
    containerColor: Color? = null,
    contentColor: Color? = null,
    /**
     * 矢量图标资源（例如显示器）。按 [LocalContentColor] 着色，跟着主题色走；
     * 需要别的颜色时用 [iconTint] 覆盖。
     */
    iconRes: Int? = null,
    /** [iconRes] 的着色；不传则跟随按钮文字色（即主题色）。 */
    iconTint: Color? = null,
    /** 描边色覆盖。用于让入口按钮的描边与主题色一致，而不是默认的中性灰。 */
    borderColor: Color? = null,
) {
    // 用户反馈 e29：**弹窗里的按钮一律不铺底色，最多给文字上色**（「不要加背景
    // （主题色背景或者红色背景），最多只能给文字着色」）。标记由 UnifiedDialog 注入
    // （[LocalInDialog]），这里把填充型降级成文字型 —— 几十处调用点一处生效；
    // 页面正文里的按钮（标记为 false）完全不受影响。
    val inDialog = LocalInDialog.current
    val buttonStyle = LocalUiStyle.current.button
    val isFilledVariant = variant == ButtonVariant.Primary || variant == ButtonVariant.Secondary ||
        variant == ButtonVariant.Destructive || variant == ButtonVariant.Success ||
        variant == ButtonVariant.Warning
    // k.txt 第 3 条（用户）：**全软件不再使用底色填充按钮** —— 所有填充型统一降级成
    // 「文字 + 同色描边」。弹窗内原本就已是文字型（e29），这里把**页面正文**的填充型
    // 也一并降级：41 个场地、上百个调用点只改这一处，不会再冒出白字压在色块上的按钮。
    // 语义色（红删除 / 绿成功 / 主题色主操作）保留在文字与描边上，识别度不降。
    val effectiveVariant = when {
        isFilledVariant -> ButtonVariant.Outlined
        else -> variant
    }
    // 降级后文字/描边用哪个色：**就用它原本要铺的那块底色**（危险→红、成功→绿、主色→蓝…）。
    val fallbackTextColor = when {
        containerColor != null -> containerColor
        variant == ButtonVariant.Destructive -> buttonStyle.destructiveContainer
        variant == ButtonVariant.Secondary -> buttonStyle.secondaryContainer
        variant == ButtonVariant.Success -> buttonStyle.successContainer
        variant == ButtonVariant.Warning -> buttonStyle.warningContainer
        else -> buttonStyle.primaryContainer
    }
    val (resolvedContainerColor, resolvedContentColor) = when {
        containerColor != null && contentColor != null -> containerColor to contentColor
        containerColor != null -> containerColor to MaterialTheme.colorScheme.onSurface
        contentColor != null -> buttonStyle.primaryContainer to contentColor
        else -> when (variant) {
            ButtonVariant.Primary -> buttonStyle.primaryContainer to buttonStyle.primaryContent
            ButtonVariant.Secondary -> buttonStyle.secondaryContainer to buttonStyle.secondaryContent
            ButtonVariant.Destructive -> buttonStyle.destructiveContainer to buttonStyle.destructiveContent
            ButtonVariant.Success -> buttonStyle.successContainer to buttonStyle.successContent
            ButtonVariant.Warning -> buttonStyle.warningContainer to buttonStyle.warningContent
            else -> buttonStyle.primaryContainer to buttonStyle.primaryContent
        }
    }

    val shape = RoundedCornerShape(size.effectiveCornerRadius)
    val neu = LocalUiStyle.current.neuEnabled
    val isDark = UIConfig.shouldUseDarkTheme()
    // 订阅配置版本（玻璃开关读取即登记依赖）：保存后本按钮重组重读新拟态/深浅色等配置
    AppColors.glassEnabled()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    // n.txt 第 4 条：**文字按钮也要有一层像图标按钮那样的表面**。
    // 原先 Text 变体是全透明的，新拟态要么没影（一块悬空的字），要么一加影就变成
    // 「整片字块 + 外圈灰影」。这里与 [UnifiedIconButtonShell] 同口径：给一层
    // 贴合的 surface 底，阴影只沿着按钮自己的轮廓走，按下切内凹。
    // o.txt 第 3 条：文字按钮的「表面」必须是不透明白色覆盖层 —— 只给柔影时，
    // 整块按钮区域会透出 #FFFFFF/#D9D9D9 的阴影底板，看起来就是一片灰蒙蒙的色块。
    // 深色模式沿用 surface，避免白色蒙层把暗色主题洗灰；玻璃模式跟玻璃底。
    val neuSurfaceColor = neuSurfaceFill()

    val neuModifier = if (neu) {
        val currentOffset = if (isPressed) 0f else 5f
        val neuInset = UIConfig.isNeumorphismInsetEnabled()
        when (effectiveVariant) {
            // m.txt 第 1 条：k.txt 起所有填充型按钮都降级成 Outlined —— 可这里原先
            // 只给“真正填充”的分支加新拟态，降级后等于**全软件按钮都丢了浮起感**。
            // 现在 Outlined（也就是降级后的主/次/危险/成功/警告）同样给 neuRaised，
            // 按下时按开关切 neuInset，按钮重新与卡片、输入框处在同一套光影里。
            ButtonVariant.Outlined -> {
                // 不进 backgroundColor：Button 的容器是透明的，阴影直接落在页面底上，
                // 正是新拟态的“从同一块材质里浮出来”效果。
                if (neuInset && isPressed) {
                    Modifier.neuInset(
                        shape, isDark, NeuDefaults.Intensity.MEDIUM,
                        cornerRadius = size.effectiveCornerRadius,
                        backgroundColor = neuSurfaceColor,
                        offset = currentOffset
                    )
                } else {
                    Modifier.neuRaised(
                        shape, isDark, NeuDefaults.Intensity.MEDIUM,
                        cornerRadius = size.effectiveCornerRadius,
                        backgroundColor = neuSurfaceColor,
                        offset = currentOffset
                    )
                }
            }
            // n.txt 第 4 条：文字按钮不再「保持无阴影」。给和图标按钮一样的凸起轮廓，
            // 底由下面 colors 里的 containerColor 铺（见 textButtonColors）。
            ButtonVariant.Text -> {
                if (neuInset && isPressed) {
                    Modifier.neuInset(
                        shape, isDark, NeuDefaults.Intensity.LIGHT,
                        cornerRadius = size.effectiveCornerRadius,
                        backgroundColor = neuSurfaceColor,
                        offset = currentOffset
                    )
                } else {
                    Modifier.neuRaised(
                        shape, isDark, NeuDefaults.Intensity.LIGHT,
                        cornerRadius = size.effectiveCornerRadius,
                        backgroundColor = neuSurfaceColor,
                        offset = currentOffset
                    )
                }
            }
            else -> {
                val currentOffset2 = currentOffset
                // 不给 neu* 传 backgroundColor：Button 自身的 containerColor 已经铺底
                // （批次60 起 neuRaised/neuInset 会真按该参数铺色，再铺一层是重复叠加）。
                if (neuInset && isPressed) {
                    Modifier.neuInset(shape, isDark, NeuDefaults.Intensity.MEDIUM, cornerRadius = size.effectiveCornerRadius, offset = currentOffset2)
                } else {
                    Modifier.neuRaised(shape, isDark, NeuDefaults.Intensity.MEDIUM, cornerRadius = size.effectiveCornerRadius, offset = currentOffset2)
                }
            }
        }
    } else Modifier

    val enabledInteractive = enabled && !loading
    val resolvedBorder = when {
        effectiveVariant == ButtonVariant.Outlined ->
            BorderStroke(
                1.dp,
                borderColor ?: if (isFilledVariant) fallbackTextColor.copy(alpha = 0.7f)
                else buttonStyle.outlinedBorder
            )
        // i.txt 第 2 条：弹窗里由填充型降级来的文字按钮要有一圈描边 ——
        // 否则深色弹窗底上只剩几个彩色词，边界看不出来。用原本底色（或其对应
        // 字色）的半透明描边，语义仍由颜色区分。
        inDialog && isFilledVariant ->
            BorderStroke(1.dp, fallbackTextColor.copy(alpha = 0.45f))
        else -> null
    }
    val interactiveContainer = when (effectiveVariant) {
        // o.txt 第 3 条：Outlined 在新拟态下也要有白色表面盖住柔影底板，
        // 否则整块按钮就是一片阴影（文字按钮同理，见下）。
        ButtonVariant.Outlined -> if (neu) neuSurfaceColor else Color.Transparent
        ButtonVariant.Text -> if (neu) neuSurfaceColor else Color.Transparent
        else -> resolvedContainerColor
    }
    val interactiveContent = when (effectiveVariant) {
        ButtonVariant.Outlined -> when {
            isFilledVariant -> fallbackTextColor
            contentColor != null -> resolvedContentColor
            else -> buttonStyle.outlinedContent
        }
        // n.txt 第 4 条：弹窗里降级来的按钮用**原本要铺的那块底色**当字色
        // （危险→红、主色→蓝），而不是 Text 默认的主色。
        ButtonVariant.Text -> when {
            contentColor != null -> resolvedContentColor
            isFilledVariant -> fallbackTextColor
            else -> buttonStyle.textContent
        }
        else -> resolvedContentColor
    }
    val buttonContainer = when {
        enabledInteractive -> interactiveContainer
        // 描边 / 文字按钮本来就是透明底，禁用时保持透明；填充型改用禁用底色，
        // 否则禁用后会只剩一行灰字，看不出按钮边界。
        effectiveVariant == ButtonVariant.Outlined || effectiveVariant == ButtonVariant.Text ->
            Color.Transparent
        else -> buttonStyle.disabledContainer
    }
    val buttonContent = if (enabledInteractive) interactiveContent else buttonStyle.disabledContent

    // 8.2.0 皮肤层：按钮只提供规格，具体渲染交给当前皮肤。
    // 默认皮肤委托 Material3 Button（保留 state layer / ripple / 无障碍），
    // 新拟态皮肤用自绘 Box。加载态、图标、文字排版仍由本组件统一提供。
    val skin = LocalUiSkin.current
    skin.RenderButton(
        ButtonSpec(
            modifier = modifier,
            neuModifier = neuModifier,
            shape = shape,
            container = buttonContainer,
            contentColor = buttonContent,
            disabledContainer = when (effectiveVariant) {
                ButtonVariant.Outlined, ButtonVariant.Text -> Color.Transparent
                else -> buttonStyle.disabledContainer
            },
            disabledContent = buttonStyle.disabledContent,
            border = resolvedBorder,
            elevation = buttonStyle.elevation,
            minHeight = size.height,
            minWidth = size.minWidth,
            cornerRadius = size.effectiveCornerRadius,
            enabled = enabledInteractive,
            onClick = onClick,
            interactionSource = interactionSource,
        )
    ) {
        CompositionLocalProvider(LocalContentColor provides buttonContent) {
            if (loading) {
                UnifiedCircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = when (effectiveVariant) {
                        ButtonVariant.Outlined, ButtonVariant.Text ->
                            if (isFilledVariant) fallbackTextColor else buttonStyle.outlinedContent
                        else -> resolvedContentColor
                    },
                    strokeWidth = 2.dp,
                    size = 20.dp
                )
            } else {
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if ((iconRes != null || icon != null) && iconPosition == IconPosition.Start) {
                        if (iconRes != null) {
                            Icon(
                                painter = painterResource(iconRes),
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                                tint = iconTint ?: LocalContentColor.current
                            )
                        } else {
                            Icon(icon!!, contentDescription = null, modifier = Modifier.size(20.dp))
                        }
                        Spacer(modifier = Modifier.width(AppDimens.spacingSmall))
                    }
                    Text(
                        text = text,
                        fontSize = size.fontSize.sp,
                        // m.txt 第 8 条：行高跟着字号走，别再继承 LocalTextStyle 的固定
                        // 行高（labelLarge 是 20sp）。很多调用点用 `Modifier.height(28/32dp)`
                        // 钉住按钮高度，12sp 的字却占着 20sp 的行盒，系统字体放大后行盒还会
                        // 继续变大 —— 超出的部分被按钮边界裁掉，看着就是「字底被切了」。
                        // 1.3 倍既能容纳中英文的下伸部，又比固定行高省出高度。
                        lineHeight = (size.fontSize * 1.3f).sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = Int.MAX_VALUE,
                        softWrap = true,
                        overflow = TextOverflow.Ellipsis
                    )
                    if ((iconRes != null || icon != null) && iconPosition == IconPosition.End) {
                        Spacer(modifier = Modifier.width(AppDimens.spacingSmall))
                        if (iconRes != null) {
                            Icon(
                                painter = painterResource(iconRes),
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                                tint = iconTint ?: LocalContentColor.current
                            )
                        } else {
                            Icon(icon!!, contentDescription = null, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
    }
}

// ==================== 统一下拉菜单 ====================

/**
 * n.txt 第 4 条：**下拉框也要新拟态**。
 *
 * 全软件 18 处 `DropdownMenu` 原先都是 Material 默认的「高阴影浮层」——与页面上
 * 新拟态的卡片/按钮放在一起，像从另一个主题里抠出来的。这里统一收口：
 *  - 开新拟态：菜单本体有一层与页面同色的表面 + 贴合的柔影（[Modifier.neuRaised]），
 *    外面留 8dp 给阴影，避免阴影被弹窗窗口边界裁成一条硬边；
 *  - 关新拟态：原样交给 Material，观感与旧版逐像素一致。
 *
 * 定位/滚动/键盘关闭仍由 Material 的 [DropdownMenu] 负责 —— 自己用 `Popup` 重写
 * 位置计算反而会把「贴着锚点、超出屏幕自动翻转」这套成熟逻辑丢掉。
 */
@Composable
fun UnifiedDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    offset: DpOffset = DpOffset(0.dp, 0.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val neu = LocalUiStyle.current.neuEnabled
    val menuSurface = unifiedMenuSurface()
    val menuModifier = if (neu) {
        val isDark = UIConfig.shouldUseDarkTheme()
        val surfaceColor = if (AppColors.glassEnabled()) {
            MaterialTheme.colorScheme.surface.copy(alpha = AppColors.translucentAlpha())
        } else {
            MaterialTheme.colorScheme.surface
        }
        modifier
            .padding(8.dp)
            .neuRaised(
                RoundedCornerShape(AppDimens.cardCornerRadius),
                isDark,
                NeuDefaults.Intensity.LIGHT,
                cornerRadius = AppDimens.cardCornerRadius,
                backgroundColor = surfaceColor
            )
    } else {
        modifier
    }
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = menuModifier,
        offset = offset,
        // 定位/关闭/键盘处理仍交给 Material 的 DropdownMenu —— 自己重写 Popup
        // 定位会把「贴锚点、越界翻转」丢掉；形态交给 [unifiedMenuSurface]。
        shape = menuSurface.shape,
        containerColor = menuSurface.containerColor,
        tonalElevation = menuSurface.tonalElevation,
        shadowElevation = menuSurface.shadowElevation,
        border = menuSurface.border,
        content = content
    )
}

/**
 * 下拉浮层的统一形态，[UnifiedDropdownMenu] 与
 * [UnifiedExposedDropdownMenu] 共用。
 *
 * 液态玻璃与 miuix 共用「一整块不透明主题浮层」：DropdownMenu 的投影画在
 * 半透明底色下面，直接给 alpha 会从中间透出一圈脏边。这里用 surfaceVariant
 * （浅色不是纯白、深色不是纯黑）保证没有「白色内层 + 灰色玻璃环」。
 */
@Immutable
internal data class UnifiedMenuSurface(
    val shape: Shape,
    val containerColor: Color,
    val tonalElevation: Dp,
    val shadowElevation: Dp,
    val border: BorderStroke?,
)

@Composable
internal fun unifiedMenuSurface(): UnifiedMenuSurface {
    val isMiuix = LocalUiSkin.current.id == "miuix"
    val isLiquidGlass = LocalUiSkin.current.id == "liquidglass"
    val glassMenu = isMiuix || isLiquidGlass
    // miuix：HyperOS 的浮层是「大圆角 + 无色调叠加 + 柔和投影」，与 Material 默认的
    // 4dp 圆角 + tonal elevation 差别很明显。
    return UnifiedMenuSurface(
        shape = when {
            isMiuix -> RoundedCornerShape(20.dp)
            isLiquidGlass -> RoundedCornerShape(AppDimens.cardCornerRadius)
            else -> MenuDefaults.shape
        },
        // 浮层必须是一整块均匀的底色，这里有两个坑：
        //
        // 1) 不能把带 alpha 的颜色直接交给 DropdownMenu。它内部给 Surface 加了
        //    投影（graphicsLayer.shadowElevation），而投影画在半透明底色**下面** ——
        //    会从中间透出来，形成「中间发白、四周一圈灰」的脏边，正是用户看到的
        //    「中间白色（文字区）、四周灰色玻璃」。
        // 2) 也不能用 glass_background / surfaceContainer：前者默认是 70% 白，
        //    合成后仍是一块近白板；后者是写死的浅色，不随软件调色板走。
        //
        // 菜单直接用软件主题里的 surface_variant：浅色下是浅灰蓝、深色下是深灰，
        // 永远不是纯白，并且会跟着用户在设置里改的主题色一起变。
        containerColor = if (glassMenu) {
            MaterialTheme.colorScheme.surfaceVariant
        } else {
            MenuDefaults.containerColor
        },
        tonalElevation = if (glassMenu) 0.dp else MenuDefaults.TonalElevation,
        shadowElevation = when {
            isLiquidGlass -> 6.dp
            isMiuix -> 10.dp
            else -> MenuDefaults.ShadowElevation
        },
        border = if (glassMenu) {
            BorderStroke(
                width = if (isLiquidGlass) 1.dp else 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            )
        } else {
            null
        },
    )
}

/**
 * 组合框（ExposedDropdownMenu）专用浮层：定位与宽度由 Material 的
 * [ExposedDropdownMenuBoxScope] 负责，形态与 [UnifiedDropdownMenu] 完全一致。
 *
 * 之前 RepoScreen 直接调 Material 的 `ExposedDropdownMenu(containerColor = background)`，
 * 液态玻璃 / miuix 下会变成「4dp 直角 + 页面底色」的另一套浮层，与其它下拉菜单对不上。
 */
@Composable
fun ExposedDropdownMenuBoxScope.UnifiedExposedDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val menuSurface = unifiedMenuSurface()
    ExposedDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        shape = menuSurface.shape,
        containerColor = menuSurface.containerColor,
        tonalElevation = menuSurface.tonalElevation,
        shadowElevation = menuSurface.shadowElevation,
        border = menuSurface.border,
        content = content,
    )
}

/**
 * 统一下拉菜单项。菜单项是弹层内部的一行，视觉由皮肤决定：
 * 默认皮肤保持 Material3 原生；新拟态皮肤的菜单容器已由
 * [UnifiedDropdownMenu] 换成柔影表面，菜单项沿用同一套文字/点按反馈。
 */
@Composable
fun UnifiedDropdownMenuItem(
    text: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    enabled: Boolean = true
) {
    LocalUiSkin.current.RenderMenuItem(
        MenuItemSpec(
            text = text,
            onClick = onClick,
            modifier = modifier,
            leadingIcon = leadingIcon,
            trailingIcon = trailingIcon,
            enabled = enabled,
        )
    )
}

// ==================== 统一卡片 ====================

enum class CardVariant {
    Elevated,
    Filled,
    Outlined,
    Glass
}

@Composable
fun UnifiedCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    /**
     * 10.txt 第 2 条：列表卡片的长按入口（插件管理用它「长按进入多选」）。
     * 不传时仍走原来的 clickable，观感与触感完全不变。
     */
    onLongClick: (() -> Unit)? = null,
    variant: CardVariant = CardVariant.Elevated,
    shape: Shape? = null,
    elevation: Dp = AppDimens.cardElevation,
    containerColor: Color? = null,
    /** 卡片内容内边距；列表型卡片可收紧，让单行更矮。 */
    contentPadding: PaddingValues? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val cardStyle = LocalUiStyle.current.card
    val resolvedShape = shape ?: cardStyle.shape
    val resolvedPadding = contentPadding ?: cardStyle.contentPadding
    val interactionSource = remember { MutableInteractionSource() }
    val glass = AppColors.glassEnabled()
    val isDark = UIConfig.shouldUseDarkTheme()

    // 各变体的底色只解析一次，皮肤拿到的就是最终颜色。
    val variantContainer = when (variant) {
        CardVariant.Elevated ->
            containerColor ?: if (glass) cardStyle.glassContainer else cardStyle.elevatedContainer
        CardVariant.Filled ->
            containerColor ?: if (glass) cardStyle.glassContainer else cardStyle.filledContainer
        CardVariant.Outlined -> containerColor ?: cardStyle.outlinedContainer
        CardVariant.Glass -> containerColor ?: cardStyle.glassContainer
    }
    // w.txt 第 3 条（用户）：显式传入 containerColor（弹窗底、强调卡）必须**不透明** ——
    // 弹窗是独立窗口，背后只有半透明遮罩，再叠一层玻璃 alpha 会直接透出下层内容。
    // 玻璃半透明已经包含在 `glassContainer`（`AppColors.glassBackground()` 自带 alpha）里，
    // 这里不再二次 `copy(alpha = ...)`，否则会叠成两层半透明。
    val neuContainer = variantContainer

    // 点击 / 长按属于行为，留在 Unified；这里**不裁剪**，由皮肤按
    // 「先铺柔影、再裁剪、最后接点击」的正确顺序组合。
    val behaviorModifier = when {
        onClick != null && onLongClick != null -> Modifier.combinedClickable(
            interactionSource = interactionSource,
            indication = LocalIndication.current,
            role = Role.Button,
            onClick = onClick,
            onLongClick = onLongClick
        )
        onClick != null -> Modifier.clickable(
            interactionSource = interactionSource,
            indication = LocalIndication.current,
            role = Role.Button,
            onClick = onClick
        )
        else -> Modifier
    }

    LocalUiSkin.current.RenderCard(
        CardSpec(
            modifier = modifier,
            behaviorModifier = behaviorModifier,
            shape = resolvedShape,
            // 玻璃半透明对所有皮肤都生效：显式 containerColor 仍保持不透明。
            container = neuContainer,
            neuContainer = neuContainer,
            contentPadding = resolvedPadding,
            border = cardStyle.border,
            elevation = cardStyle.elevation,
            neu = cardStyle.neu,
            cornerRadius = cardStyle.cornerRadius,
            isDark = isDark,
            interactionSource = interactionSource,
            onClick = onClick,
            onLongClick = onLongClick,
        ),
        content = content
    )
}

// ==================== 统一输入框 ====================

@Composable
fun UnifiedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    isPassword: Boolean = false,
    showClearButton: Boolean = false,
    error: String? = null,
    supportingText: String? = null,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    maxLines: Int? = null,
    onTrailingIconClick: (() -> Unit)? = null,
    containerColor: Color? = null,
    // 批次45：透传键盘行为（数字键盘/回车跳页等）—— 缺省与原先完全一致。
    keyboardOptions: KeyboardOptions? = null,
    keyboardActions: KeyboardActions? = null,
    // m.txt 第 6 条：并非每个输入框都该抢弹窗焦点（如文件属性里的「粘贴校验」，
    // 查看属性的人极少用它，弹键盘只会挡住内容）。传 false 可让该字段不认领自动聚焦。
    autoFocus: Boolean = true,
    // 8.2.0：ExposedDropdownMenu、插件输入框等特殊输入框需要透传的属性。
    readOnly: Boolean = false,
    textStyle: TextStyle? = null,
    visualTransformation: VisualTransformation? = null,
    shape: Shape? = null,
    trailingContent: (@Composable () -> Unit)? = null
) {
    val fieldStyle = LocalUiStyle.current.field
    var passwordVisible by remember { mutableStateOf(!isPassword) }

    // i.txt 第 4 条：弹窗里最上面的可编辑输入框自动拿焦点并弹键盘。
    val autoFocusRequester = rememberDialogAutoFocus(enabled && autoFocus)
    val focusModifier = if (autoFocusRequester != null) Modifier.focusRequester(autoFocusRequester) else Modifier

    val actionTrailing: (@Composable () -> Unit)? =
        if (isPassword || showClearButton || trailingIcon != null) {
            {
                Row {
                    if (isPassword) {
                        IconButton(
                            onClick = { passwordVisible = !passwordVisible },
                            enabled = enabled,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (passwordVisible) Str.get(R.string.hide_password) else Str.get(R.string.show_password),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    if (showClearButton && value.isNotEmpty()) {
                        IconButton(
                            onClick = { onValueChange("") },
                            enabled = enabled,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(Icons.Default.Clear, contentDescription = Str.get(R.string.clear_2), modifier = Modifier.size(20.dp))
                        }
                    }
                    trailingIcon?.let {
                        IconButton(
                            onClick = { onTrailingIconClick?.invoke() },
                            enabled = enabled,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(it, contentDescription = null, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        } else null

    // 8.2.0 皮肤层：输入框的行为（焦点、密码切换、清除）留在 Unified，
    // 默认皮肤用 Material3 OutlinedTextField，自绘皮肤用 BasicTextField。
    val mergedTrailing: (@Composable () -> Unit)? = when {
        actionTrailing != null && trailingContent != null -> {
            { Row { trailingContent(); actionTrailing() } }
        }
        trailingContent != null -> trailingContent
        else -> actionTrailing
    }
    LocalUiSkin.current.RenderTextField(
        TextFieldSpec(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier,
            focusModifier = focusModifier,
            label = label,
            placeholder = placeholder,
            leadingIcon = leadingIcon,
            trailingContent = mergedTrailing,
            visualTransformation = visualTransformation ?: if (isPassword && !passwordVisible) {
                PasswordVisualTransformation()
            } else {
                VisualTransformation.None
            },
            error = error,
            supportingText = supportingText,
            enabled = enabled,
            readOnly = readOnly,
            singleLine = singleLine,
            maxLines = maxLines,
            keyboardOptions = keyboardOptions ?: KeyboardOptions.Default,
            keyboardActions = keyboardActions ?: KeyboardActions.Default,
            style = fieldStyle,
            shape = shape ?: fieldStyle.shape,
            textStyle = textStyle,
            containerColor = containerColor ?: fieldStyle.containerColor,
        )
    )
}

/**
 * 与 [UnifiedTextField] 相同外观，但 value 使用 [TextFieldValue]。
 * 用于需要预先设置选区/光标的输入框（如重命名弹窗选中主干名）。
 */
@Composable
fun UnifiedTextFieldValue(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    maxLines: Int? = null,
    autoFocus: Boolean = true,
    readOnly: Boolean = false,
    textStyle: TextStyle? = null,
    shape: Shape? = null,
    containerColor: Color? = null,
    keyboardOptions: KeyboardOptions? = null,
    keyboardActions: KeyboardActions? = null,
) {
    val fieldStyle = LocalUiStyle.current.field
    val autoFocusRequester = rememberDialogAutoFocus(enabled && autoFocus)
    val focusModifier = if (autoFocusRequester != null) Modifier.focusRequester(autoFocusRequester) else Modifier

    LocalUiSkin.current.RenderTextFieldValue(
        TextFieldValueSpec(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier,
            focusModifier = focusModifier,
            label = label,
            placeholder = placeholder,
            enabled = enabled,
            readOnly = readOnly,
            singleLine = singleLine,
            maxLines = maxLines,
            keyboardOptions = keyboardOptions ?: KeyboardOptions.Default,
            keyboardActions = keyboardActions ?: KeyboardActions.Default,
            style = fieldStyle,
            shape = shape ?: fieldStyle.shape,
            textStyle = textStyle,
            containerColor = containerColor ?: fieldStyle.containerColor,
        )
    )
}

// ==================== 统一文本 ====================

@Composable
fun UnifiedTitleText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color? = null,
    textAlign: TextAlign? = null
) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge.copy(
            fontSize = AppDimens.titleTextSize.sp,
            fontWeight = if (isBoldEnabled()) FontWeight.Bold else FontWeight.SemiBold
        ),
        color = color ?: MaterialTheme.colorScheme.onSurface,
        modifier = modifier,
        textAlign = textAlign
    )
}

@Composable
fun UnifiedBodyText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color? = null,
    textAlign: TextAlign? = null
) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium.copy(
            fontSize = AppDimens.bodyTextSize.sp
        ),
        color = color ?: MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
        textAlign = textAlign
    )
}

@Composable
fun UnifiedCaptionText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color? = null,
    textAlign: TextAlign? = null
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(
            fontSize = AppDimens.captionTextSize.sp
        ),
        color = color ?: MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
        modifier = modifier,
        textAlign = textAlign
    )
}

@Composable
fun UnifiedSectionTitle(
    text: String,
    modifier: Modifier = Modifier,
    color: Color? = null
) {
    Text(
        text = text,
        style = MaterialTheme.typography.headlineSmall.copy(
            fontSize = AppDimens.sectionTitleTextSize.sp,
            fontWeight = if (isBoldEnabled()) FontWeight.SemiBold else FontWeight.Medium
        ),
        color = color ?: MaterialTheme.colorScheme.onSurface,
        modifier = modifier
    )
}

// ==================== 统一开关 ====================

@Composable
fun UnifiedSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val toggleStyle = LocalUiStyle.current.toggle

    // 订阅配置版本（玻璃开关读取即登记依赖）：保存后本开关重组，深浅色/新拟态等配置即时生效
    AppColors.glassEnabled()

    // 8.2.0 皮肤层：默认皮肤用 Material3 Switch（含拖动），新拟态用自绘开关。
    LocalUiSkin.current.RenderSwitch(
        SwitchSpec(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = modifier,
            enabled = enabled,
            style = toggleStyle,
        )
    )
}

// ==================== 统一标签 ====================

@Composable
fun UnifiedChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: @Composable (() -> Unit)? = null
) {
    val chipStyle = LocalUiStyle.current.chip

    // 8.2.0 皮肤层：默认皮肤用 Material3 AssistChip，新拟态皮肤用自绘柔影标签。
    LocalUiSkin.current.RenderChip(
        ChipSpec(
            label = label,
            selected = selected,
            enabled = enabled,
            onClick = onClick,
            modifier = modifier,
            style = chipStyle,
        ),
        leadingIcon = leadingIcon
    )
}

// ==================== 统一按键标签 ====================
/**
 * 查看器 / 快捷键条用的可选中按键标签。
 *
 * 与 [UnifiedChip] 分开是因为这里需要「长按锁定」：Ctrl / Alt / Shift 轻点只对
 * 下一个键生效，长按则保持按下。配色、圆角、新拟态/玻璃态与 [UnifiedChip]
 * 完全一致，避免 VNC 覆盖层和主界面像是两套 UI。
 */
@Composable
fun UnifiedKeyChip(
    label: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    locked: Boolean = false,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    onLongClick: (() -> Unit)? = null,
    /** 内容内边距；默认与原样式一致，窄栏里可传更小的值让文字标签放得下。 */
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
    onClick: () -> Unit,
) {
    val neu = LocalUiStyle.current.neuEnabled
    val isDark = UIConfig.shouldUseDarkTheme()
    val shape = RoundedCornerShape(AppDimens.radiusXXXLarge)
    val active = selected || locked
    val glass = AppColors.glassEnabled()
    val container = when {
        !enabled -> MaterialTheme.colorScheme.surface
        active -> if (neu) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
        } else {
            MaterialTheme.colorScheme.primary
        }
        else -> if (glass) AppColors.glassBackground() else MaterialTheme.colorScheme.surface
    }
    val content = when {
        !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        active -> if (neu) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onPrimary
        else -> if (neu) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
    }
    Row(
        modifier = modifier
            .then(
                if (neu && !active) Modifier.neuRaised(
                    shape, isDark, NeuDefaults.Intensity.LIGHT,
                    AppDimens.radiusXXXLarge, backgroundColor = Color.Transparent
                ) else Modifier
            )
            .clip(shape)
            .background(container)
            .then(
                if (!neu && !active) Modifier.border(1.dp, MaterialTheme.colorScheme.outline, shape)
                else Modifier
            )
            .combinedClickable(
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .defaultMinSize(minHeight = 32.dp)
            .padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        leadingIcon?.let {
            Icon(
                imageVector = it,
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
        }
        Text(
            text = label,
            color = content,
            fontSize = AppDimens.captionTextSize.sp,
            maxLines = 1
        )
    }
}

// ==================== 统一状态标签 ====================
/**
 * 描边式小状态标签（j.txt 第 3/7 条）。
 *
 * 与 [UnifiedChip] 的区别：**不填背景**，只画一圈同色描边 + 同色文字。用于「只读」
 * 「归档内」这类状态提示 —— 整条横幅会空出大片背景，既占高度又像一块色块；
 * 收进一行文字里既省空间，也符合「文字 + 描边着色」的统一口径。
 */
@Composable
fun UnifiedStatusChip(
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
    fontSize: Float = 10f
) {
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .border(1.dp, color.copy(alpha = 0.55f), shape)
            .padding(horizontal = 6.dp, vertical = 1.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = color,
            fontSize = fontSize.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

// ==================== 统一滑块 ====================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnifiedSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null
) {
    val surfaceColor = if (AppColors.glassEnabled()) AppColors.glassBackground() else MaterialTheme.colorScheme.surface
    val primaryColor = MaterialTheme.colorScheme.primary

    // 8.2.0：滑杆也进入皮肤层。miuix 皮肤是细轨 + 圆钮 + 边缘触觉反馈；
    // 默认 / 新拟态仍是 Material3 滑杆，配色不变。
    LocalUiSkin.current.RenderSlider(
        SliderSpec(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier,
            valueRange = valueRange,
            enabled = enabled,
            activeColor = primaryColor,
            thumbColor = primaryColor,
            trackColor = surfaceColor,
            onValueChangeFinished = onValueChangeFinished,
        )
    )
}

// ==================== 统一加载指示器 ====================

@Composable
fun UnifiedLinearProgressIndicator(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color? = null,
    trackColor: Color? = null,
    /** 时长未知时传 true：进度值被忽略，皮肤自行播放循环动画。 */
    indeterminate: Boolean = false
) {
    val progressStyle = LocalUiStyle.current.progress
    LocalUiSkin.current.RenderLinearProgress(
        ProgressSpec(
            progress = progress,
            modifier = modifier,
            style = progressStyle,
            indeterminate = indeterminate,
            color = color,
            trackColor = trackColor,
        )
    )
}

/**
 * 环形加载指示器。默认皮肤用 Material3 CircularProgressIndicator，
 * 新拟态皮肤用自绘 270° 圆弧。
 */
@Composable
fun UnifiedCircularProgressIndicator(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    strokeWidth: Dp = 4.dp,
    size: Dp = 40.dp
) {
    LocalUiSkin.current.RenderCircularProgress(
        CircularProgressSpec(
            modifier = modifier,
            color = color,
            strokeWidth = strokeWidth,
            size = size,
        )
    )
}

// ==================== 统一分割线 ====================

@Composable
fun UnifiedDivider(
    modifier: Modifier = Modifier,
    color: Color? = null,
    thickness: Dp? = null
) {
    val dividerStyle = LocalUiStyle.current.divider
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(thickness ?: dividerStyle.thickness)
            .background(color ?: dividerStyle.color)
    )
}

// ==================== 统一复选 / 单选 ====================

@Composable
fun UnifiedCheckbox(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val selectionStyle = LocalUiStyle.current.selection
    LocalUiSkin.current.RenderCheckbox(
        SelectionSpec(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = modifier,
            enabled = enabled,
            style = selectionStyle,
        )
    )
}

@Composable
fun UnifiedRadioButton(
    selected: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val selectionStyle = LocalUiStyle.current.selection
    LocalUiSkin.current.RenderRadioButton(
        RadioSpec(
            selected = selected,
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            style = selectionStyle,
        )
    )
}

@Composable
fun UnifiedLoadingIndicator(
    modifier: Modifier = Modifier,
    message: String? = null
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            UnifiedCircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary
            )
            message?.let {
                Spacer(modifier = Modifier.height(AppDimens.spacingMedium))
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

// ==================== 统一空状态 ====================

@Composable
fun UnifiedEmptyState(
    title: String,
    description: String? = null,
    icon: ImageVector = Icons.Default.Info,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(AppDimens.spacingXXXLarge),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier.size(AppDimens.iconXXLarge),
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        )
        Spacer(modifier = Modifier.height(AppDimens.spacingXLarge))
        UnifiedTitleText(
            text = title,
            textAlign = TextAlign.Center
        )
        if (!description.isNullOrEmpty()) {
            Spacer(modifier = Modifier.height(AppDimens.spacingMedium))
            UnifiedBodyText(
                text = description,
                textAlign = TextAlign.Center
            )
        }
        if (actionText != null && onAction != null) {
            Spacer(modifier = Modifier.height(AppDimens.spacingXXLarge))
            UnifiedButton(
                text = actionText,
                onClick = onAction,
                variant = ButtonVariant.Primary
            )
        }
    }
}

// ==================== 统一图标按钮 ====================

/**
 * 统一图标按钮。
 *
 * **无障碍警示**：[contentDescription] 默认 `null` —— 不传时 TalkBack 只会念「按钮」，
 * 读不出这个图标是干什么的（纯装饰性图标才允许留空）。除装饰性图标外，**所有调用点
 * 都应显式传入**（一般用 `Str.get(R.string.…)`），不要依赖默认值；默认值保持 null
 * 只是为了不破坏既有调用点。
 */
@Composable
fun UnifiedIconButton(
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    contentDescription: String? = null,
    onLongClick: (() -> Unit)? = null,
    /**
     * m.txt 第 1 条：图标按钮也补上禁用态。
     *
     * 原生 `IconButton` 有 `enabled`，而统一图标按钮之前没有 —— 结果是那些
     * 「不可用时置灰」的图标（上一处/下一处差异、目录空时的目录键…）只能继续
     * 用原生 `IconButton`，新拟态外壳就漏了一排。禁用时点击不响应、图标按
     * Material 规范的 38% 透明度压暗，视觉与原生一致。
     */
    enabled: Boolean = true,
    /** 图标边长；默认 24dp。原生化的小图标（18/20dp）按原尺寸传。 */
    iconSize: Dp = 24.dp
) {
    val iconTint = (tint ?: LocalContentColor.current).let {
        if (enabled) it else it.copy(alpha = 0.38f)
    }
    UnifiedIconButtonShell(
        onClick = onClick,
        modifier = modifier,
        onLongClick = onLongClick,
        enabled = enabled
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(iconSize),
            tint = iconTint
        )
    }
}

/**
 * 统一图标按钮的「自定义内容」重载（m.txt 第 1 条纳管原生画布图标）。
 *
 * 少数图标不是 `ImageVector`，而是用 `Canvas` 现画的（如图片查看器的明暗切换）。
 * 这些地方原先把原生 `IconButton` 当外壳，新拟态下就成了一块没有底板的贴纸。
 * 这里复用同一套外壳，图标本身由调用方按自己的配色绘制。
 */
@Composable
fun UnifiedIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    UnifiedIconButtonShell(
        onClick = onClick,
        modifier = modifier,
        onLongClick = onLongClick,
        enabled = enabled,
        content = content
    )
}

/** 图标按钮的统一外壳：新拟态凸起圆底 + 点按/长按/禁用态。 */
@Composable
private fun UnifiedIconButtonShell(
    onClick: () -> Unit,
    modifier: Modifier,
    onLongClick: (() -> Unit)?,
    enabled: Boolean,
    content: @Composable () -> Unit
) {
    val iconStyle = LocalUiStyle.current.iconButton
    val interactionSource = remember { MutableInteractionSource() }

    // 8.2.0 皮肤层：默认皮肤用 Material3 IconButton（长按场景退回自绘外壳），
    // 新拟态皮肤用凸起圆底外壳。
    LocalUiSkin.current.RenderIconButton(
        IconButtonSpec(
            modifier = modifier,
            enabled = enabled,
            onClick = onClick,
            onLongClick = onLongClick,
            interactionSource = interactionSource,
            style = iconStyle,
        ),
        content = content
    )
}

// ==================== 统一列表项 ====================

@Composable
fun UnifiedListItem(
    leadingContent: @Composable (() -> Unit)? = null,
    title: String,
    subtitle: String? = null,
    trailingContent: @Composable (() -> Unit)? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    UnifiedCard(
        modifier = modifier,
        onClick = onClick,
        variant = CardVariant.Elevated
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            leadingContent?.let {
                it()
                Spacer(modifier = Modifier.width(AppDimens.spacingMedium))
            }
            Column(modifier = Modifier.weight(1f)) {
                UnifiedBodyText(
                    text = title,
                    color = MaterialTheme.colorScheme.onSurface
                )
                subtitle?.let {
                    Spacer(modifier = Modifier.height(AppDimens.spacingXSmall))
                    UnifiedCaptionText(text = it)
                }
            }
            trailingContent?.invoke()
        }
    }
}