// app/src/main/java/com/UIN/Tool/ui/theme/MiuixSkin.kt
package com.UIN.Tool.ui.theme

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.state.ToggleableState
import top.yukonga.miuix.kmp.basic.BasicComponent as MiuixBasicComponent
import top.yukonga.miuix.kmp.basic.Button as MiuixButton
import top.yukonga.miuix.kmp.basic.ButtonDefaults as MiuixButtonDefaults
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.CardDefaults as MiuixCardDefaults
import top.yukonga.miuix.kmp.basic.Checkbox as MiuixCheckbox
import top.yukonga.miuix.kmp.basic.CheckboxDefaults as MiuixCheckboxDefaults
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator as MiuixCircularProgressIndicator
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator as MiuixLinearProgressIndicator
import top.yukonga.miuix.kmp.basic.ProgressIndicatorDefaults as MiuixProgressDefaults
import top.yukonga.miuix.kmp.basic.RadioButton as MiuixRadioButton
import top.yukonga.miuix.kmp.basic.RadioButtonDefaults as MiuixRadioDefaults
import top.yukonga.miuix.kmp.basic.Slider as MiuixSlider
import top.yukonga.miuix.kmp.basic.SliderDefaults as MiuixSliderDefaults
import top.yukonga.miuix.kmp.basic.Surface as MiuixSurface
import top.yukonga.miuix.kmp.basic.Switch as MiuixSwitch
import top.yukonga.miuix.kmp.basic.SwitchDefaults as MiuixSwitchDefaults
import top.yukonga.miuix.kmp.basic.TextField as MiuixTextField
import top.yukonga.miuix.kmp.basic.TextFieldDefaults as MiuixTextFieldDefaults
import top.yukonga.miuix.kmp.theme.Colors as MiuixColors
import top.yukonga.miuix.kmp.theme.LocalDisplayCutoutFixEnabled
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType

/**
 * 第三套皮肤：miuix（实验）。
 *
 * 与 Material3 / 新拟态同级：Unified 只给规格，这里把规格映射到
 * `top.yukonga.miuix.kmp` 的组件。组件行为（点击、禁用、开关拖动、
 * 输入法、TalkBack）由 miuix 自己负责，Unified 仍负责布局与业务状态。
 *
 * miuix 的颜色来自它自己的 `MiuixTheme`，不是 MaterialTheme。这里按当前
 * MaterialTheme 的配色生成一份对应的 miuix Colors，再在每个组件外层
 * 局部提供 —— 这样既不改全局 `LocalIndication`，也不会影响默认皮肤和
 * 新拟态皮肤已经验收过的像素。
 */
object MiuixSkin : UiSkin {
    override val id: String = "miuix"
    override val displayName: String = "Miuix"

    @Composable
    override fun RenderButton(spec: ButtonSpec, content: @Composable () -> Unit) {
        // miuix 的按钮语言是「squircle 连续圆角 + 平面按压反馈」，
        // 与 Material3 的圆角矩形 + 涟漪是两种形态。这里直接走 miuix Button，
        // 不再把 App 的 M3 圆角/阴影套进去。
        // 圆角取 Unified 的实际按钮圆角（Medium 跟随配置），并封顶为高度的一半：
        // miuix 预设下 Medium 是 22/44，按钮正好是 HyperOS 的胶囊形。
        val radius = if (spec.cornerRadius > 0.dp) {
            spec.cornerRadius.coerceAtMost(spec.minHeight / 2)
        } else {
            16.dp
        }
        MiuixScope {
            MiuixButton(
                onClick = spec.onClick,
                modifier = spec.modifier.then(
                    // miuix Button 自身没有 border 参数；描边按钮（本项目所有
                    // 主/次/危险按钮都已降级为「文字 + 同色描边」）在 squircle
                    // 外层补一圈细描边，保留识别度。
                    if (spec.border != null) {
                        Modifier.border(spec.border, RoundedCornerShape(radius))
                    } else {
                        Modifier
                    }
                ),
                enabled = spec.enabled,
                cornerRadius = radius,
                minWidth = spec.minWidth,
                minHeight = spec.minHeight,
                colors = MiuixButtonDefaults.buttonColors(
                    color = spec.container,
                    disabledColor = spec.disabledContainer,
                    contentColor = spec.contentColor,
                    disabledContentColor = spec.disabledContent,
                ),
                // 高度交给 Unified 的规格（size.height / 显式 Modifier），
                // 不再叠加 miuix 默认的上下 13dp，避免 28/32dp 小按钮被撑破。
                insideMargin = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                interactionSource = spec.interactionSource,
            ) {
                content()
            }
        }
    }

    @Composable
    override fun RenderCard(spec: CardSpec, content: @Composable ColumnScope.() -> Unit) {
        MiuixScope {
            // 用 miuix 原生 squircle，但圆角沿用当前风格的 cardCornerRadius
            // （miuix 预设是 24dp，比默认风格更圆），至少不低于 miuix 的 16dp。
            val radius = spec.cornerRadius.coerceAtLeast(16f)
            MiuixCard(
                // 不能再在卡片外再包一层 .clip(RoundedCornerShape(...))：
                // miuix 的 squircleSurface 是加在 modifier 链后面的，外层圆角裁剪
                // 会把 squircle 的连续曲率直接裁成普通圆角矩形 —— 之前“看起来区别不大”
                // 的很大一部分原因就在这。点击/长按改由 miuix Card 自己的回调处理，
                // 按压反馈直接作用在 squircle 卡片本体上。
                modifier = spec.modifier,
                cornerRadius = radius.dp,
                insideMargin = spec.contentPadding,
                colors = MiuixCardDefaults.defaultColors(
                    color = spec.container,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
                // 可点击的卡片按下时整张下沉缩放，这是 HyperOS 列表卡片最直观的手感；
                // 纯展示卡片保持不动。
                pressFeedbackType = if (spec.onClick != null || spec.onLongClick != null) {
                    PressFeedbackType.Sink
                } else {
                    PressFeedbackType.None
                },
                onClick = spec.onClick,
                onLongPress = spec.onLongClick,
            ) {
                content()
            }
        }
    }

    @Suppress("DEPRECATION")
    @Composable
    override fun RenderTextField(spec: TextFieldSpec) {
        MiuixScope {
            Column(modifier = spec.modifier) {
                val leading = spec.leadingIcon
                val (fieldInteraction, borderModifier) =
                    rememberMiuixFieldBorder(spec.style, spec.error != null)
                MiuixTextField(
                    value = spec.value,
                    onValueChange = spec.onValueChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(spec.focusModifier)
                        .then(borderModifier),
                    colors = MiuixTextFieldDefaults.textFieldColors(
                        backgroundColor = spec.containerColor,
                        labelColor = if (spec.error != null) spec.style.errorBorderColor else spec.style.labelColor,
                        borderColor = if (spec.error != null) {
                            spec.style.errorBorderColor
                        } else {
                            spec.style.focusedBorderColor
                        },
                    ),
                    cornerRadius = spec.style.cornerRadius.dp,
                    label = spec.label ?: spec.placeholder ?: "",
                    useLabelAsPlaceholder = spec.label == null,
                    enabled = spec.enabled,
                    readOnly = spec.readOnly,
                    // 用 miuix 自己的输入框排版（正文 17sp），不强行压成 App 的 15sp，
                    // 否则浮动 label 的尺寸关系会变得跟 M3 输入框几乎一样。
                    textStyle = spec.textStyle ?: MiuixTheme.textStyles.main.copy(
                        color = spec.style.textColor,
                    ),
                    keyboardOptions = spec.keyboardOptions,
                    keyboardActions = spec.keyboardActions,
                    leadingIcon = if (leading != null) {
                        {
                            Icon(
                                imageVector = leading,
                                contentDescription = null,
                                tint = spec.style.placeholderColor,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    } else {
                        null
                    },
                    trailingIcon = spec.trailingContent,
                    singleLine = spec.singleLine,
                    maxLines = spec.maxLines ?: if (spec.singleLine) 1 else Int.MAX_VALUE,
                    visualTransformation = spec.visualTransformation,
                    interactionSource = fieldInteraction,
                    cursorBrush = SolidColor(spec.style.cursorColor),
                )
                val message = spec.error ?: spec.supportingText
                if (message != null) {
                    Text(
                        text = message,
                        color = if (spec.error != null) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        fontSize = 12.sp,
                        modifier = Modifier.padding(start = 16.dp, top = 4.dp),
                    )
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    @Composable
    override fun RenderTextFieldValue(spec: TextFieldValueSpec) {
        MiuixScope {
            Column(modifier = spec.modifier) {
                val (fieldInteraction, borderModifier) =
                    rememberMiuixFieldBorder(spec.style, false)
                MiuixTextField(
                    value = spec.value,
                    onValueChange = spec.onValueChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(spec.focusModifier)
                        .then(borderModifier),
                    colors = MiuixTextFieldDefaults.textFieldColors(
                        backgroundColor = spec.containerColor,
                        labelColor = spec.style.labelColor,
                        borderColor = spec.style.focusedBorderColor,
                    ),
                    cornerRadius = spec.style.cornerRadius.dp,
                    label = spec.label ?: spec.placeholder ?: "",
                    useLabelAsPlaceholder = spec.label == null,
                    enabled = spec.enabled,
                    readOnly = spec.readOnly,
                    // 用 miuix 自己的输入框排版（正文 17sp），不强行压成 App 的 15sp，
                    // 否则浮动 label 的尺寸关系会变得跟 M3 输入框几乎一样。
                    textStyle = spec.textStyle ?: MiuixTheme.textStyles.main.copy(
                        color = spec.style.textColor,
                    ),
                    keyboardOptions = spec.keyboardOptions,
                    keyboardActions = spec.keyboardActions,
                    singleLine = spec.singleLine,
                    maxLines = spec.maxLines ?: if (spec.singleLine) 1 else Int.MAX_VALUE,
                    interactionSource = fieldInteraction,
                    cursorBrush = SolidColor(spec.style.cursorColor),
                )
            }
        }
    }

    @Composable
    override fun RenderSwitch(spec: SwitchSpec) {
        MiuixScope {
            MiuixSwitch(
                checked = spec.checked,
                onCheckedChange = spec.onCheckedChange,
                modifier = spec.modifier,
                colors = MiuixSwitchDefaults.switchColors(
                    checkedThumbColor = spec.style.checkedThumb,
                    uncheckedThumbColor = spec.style.uncheckedThumb,
                    disabledCheckedThumbColor = spec.style.checkedThumb.copy(alpha = 0.38f),
                    disabledUncheckedThumbColor = spec.style.uncheckedThumb.copy(alpha = 0.38f),
                    checkedTrackColor = spec.style.checkedTrack,
                    uncheckedTrackColor = spec.style.uncheckedTrack,
                    disabledCheckedTrackColor = spec.style.checkedTrack.copy(alpha = 0.38f),
                    disabledUncheckedTrackColor = spec.style.uncheckedTrack.copy(alpha = 0.38f),
                ),
                enabled = spec.enabled,
            )
        }
    }

    @Composable
    override fun RenderCheckbox(spec: SelectionSpec) {
        val onCheckedChange = spec.onCheckedChange
        MiuixScope {
            MiuixCheckbox(
                state = if (spec.checked) ToggleableState.On else ToggleableState.Off,
                onClick = onCheckedChange?.let { cb -> { cb(!spec.checked) } },
                modifier = spec.modifier,
                colors = MiuixCheckboxDefaults.checkboxColors(
                    checkedForegroundColor = spec.style.checkColor,
                    uncheckedForegroundColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    disabledCheckedForegroundColor = spec.style.checkColor.copy(alpha = spec.style.disabledAlpha),
                    disabledUncheckedForegroundColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = spec.style.disabledAlpha),
                    checkedBackgroundColor = spec.style.checkedColor,
                    uncheckedBackgroundColor = MaterialTheme.colorScheme.surfaceVariant,
                    disabledCheckedBackgroundColor = spec.style.checkedColor.copy(alpha = spec.style.disabledAlpha),
                    disabledUncheckedBackgroundColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = spec.style.disabledAlpha),
                ),
                enabled = spec.enabled,
            )
        }
    }

    @Composable
    override fun RenderRadioButton(spec: RadioSpec) {
        MiuixScope {
            MiuixRadioButton(
                selected = spec.selected,
                onClick = spec.onClick,
                modifier = spec.modifier,
                colors = MiuixRadioDefaults.radioButtonColors(
                    selectedColor = spec.style.checkedColor,
                    disabledSelectedColor = spec.style.checkedColor.copy(alpha = spec.style.disabledAlpha),
                ),
                enabled = spec.enabled,
            )
        }
    }

    @Composable
    override fun RenderChip(spec: ChipSpec, leadingIcon: @Composable (() -> Unit)?) {
        val contentColor = if (spec.selected) spec.style.selectedContent else spec.style.unselectedContent
        MiuixScope {
            // miuix Button 没有 border 参数；Chip 的未选中描边是视觉重点，
            // 所以这里用同样支持点击的 Surface（有 border / shape），内层自己排图标和文字。
            MiuixSurface(
                onClick = spec.onClick,
                modifier = spec.modifier
                    .semantics { role = Role.Button }
                    .defaultMinSize(minWidth = 0.dp, minHeight = 32.dp),
                enabled = spec.enabled,
                // HyperOS 的筛选/标签是胶囊形，而不是 M3 的小圆角矩形。
                shape = RoundedCornerShape(percent = 50),
                color = if (spec.selected) spec.style.selectedContainer else spec.style.unselectedContainer,
                contentColor = contentColor,
                border = if (spec.selected) null else spec.style.border,
                shadowElevation = 0.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (leadingIcon != null) {
                        leadingIcon()
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(
                        text = spec.label,
                        fontSize = AppDimens.captionTextSize.sp,
                        color = contentColor,
                    )
                }
            }
        }
    }

    @Composable
    override fun RenderIconButton(spec: IconButtonSpec, content: @Composable () -> Unit) {
        MiuixScope {
            if (spec.onLongClick != null) {
                Box(
                    modifier = spec.modifier
                        .defaultMinSize(
                            minWidth = spec.style.touchSize,
                            minHeight = spec.style.touchSize,
                        )
                        .clip(CircleShape)
                        .combinedClickable(
                            interactionSource = spec.interactionSource,
                            indication = LocalIndication.current,
                            enabled = spec.enabled,
                            role = Role.Button,
                            onClick = spec.onClick,
                            onLongClick = spec.onLongClick,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    content()
                }
            } else {
                MiuixIconButton(
                    onClick = spec.onClick,
                    modifier = spec.modifier,
                    enabled = spec.enabled,
                    backgroundColor = Color.Transparent,
                    cornerRadius = spec.style.touchSize / 2f,
                    minHeight = spec.style.touchSize,
                    minWidth = spec.style.touchSize,
                ) {
                    content()
                }
            }
        }
    }

    @Composable
    override fun RenderMenuItem(spec: MenuItemSpec) {
        val trailing = spec.trailingIcon
        MiuixScope {
            MiuixBasicComponent(
                modifier = spec.modifier.alpha(if (spec.enabled) 1f else 0.38f),
                startAction = spec.leadingIcon,
                endActions = if (trailing != null) {
                    { trailing() }
                } else {
                    null
                },
                insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                onClick = if (spec.enabled) spec.onClick else null,
                enabled = spec.enabled,
            ) {
                spec.text()
            }
        }
    }

    @Composable
    override fun RenderLinearProgress(spec: ProgressSpec) {
        MiuixScope {
            MiuixLinearProgressIndicator(
                modifier = spec.modifier,
                progress = if (spec.indeterminate) null else spec.progress,
                colors = MiuixProgressDefaults.progressIndicatorColors(
                    foregroundColor = spec.color ?: spec.style.color,
                    backgroundColor = spec.trackColor ?: spec.style.trackColor,
                ),
                height = spec.style.height,
            )
        }
    }

    @Composable
    override fun RenderCircularProgress(spec: CircularProgressSpec) {
        MiuixScope {
            MiuixCircularProgressIndicator(
                modifier = spec.modifier,
                progress = null,
                colors = MiuixProgressDefaults.progressIndicatorColors(
                    foregroundColor = spec.color,
                    backgroundColor = spec.color.copy(alpha = 0.15f),
                ),
                strokeWidth = spec.strokeWidth,
                size = spec.size,
            )
        }
    }

    /**
     * HyperOS 滑杆：细轨 + 圆钮，拖到两端有触觉反馈。
     * 颜色仍来自调用点（主题色 / 卡片色），不改调色板。
     */
    @Composable
    override fun RenderSlider(spec: SliderSpec) {
        MiuixScope {
            MiuixSlider(
                value = spec.value,
                onValueChange = spec.onValueChange,
                modifier = spec.modifier,
                enabled = spec.enabled,
                valueRange = spec.valueRange,
                onValueChangeFinished = spec.onValueChangeFinished,
                colors = MiuixSliderDefaults.sliderColors(
                    foregroundColor = spec.activeColor,
                    // 以下槽位早先没传，会落回 miuix 自带的蓝/灰默认色；
                    // 这里全部按当前主题的激活色/轨道色派生，深浅模式都不露杂色。
                    disabledForegroundColor = spec.activeColor.copy(alpha = 0.38f),
                    backgroundColor = spec.trackColor,
                    disabledBackgroundColor = spec.trackColor.copy(alpha = 0.38f),
                    thumbColor = spec.thumbColor,
                    disabledThumbColor = spec.thumbColor.copy(alpha = 0.38f),
                    keyPointColor = spec.activeColor,
                    keyPointForegroundColor = spec.thumbColor,
                ),
                // 拖到 0% / 100% 时给一次轻触反馈，是 HyperOS 滑杆的标志性手感。
                hapticEffect = MiuixSliderDefaults.SliderHapticEffect.Edge,
            )
        }
    }
}

/**
 * miuix 输入框的常显描边。
 *
 * miuix 的 `TextField` 只在**获焦**时画 2dp 描边（失焦时边框宽度动画到 0），
 * 所以浅色页面上输入框看起来完全没有边框。这里在 TextField 自身背景**之上**
 * 补一圈 1dp 描边：`drawWithContent` 先画内容（含 miuix 背景），再画边框，
 * 顺序天然正确；获焦时返回透明，把描边交还给 miuix 自己的主色边框，避免
 * 两层叠粗。
 *
 * 返回的 [MutableInteractionSource] 必须同时传给 `MiuixTextField`，否则这里
 * 收不到焦点事件、获焦后描边不会让位。
 */
@Composable
private fun rememberMiuixFieldBorder(
    style: FieldStyle,
    isError: Boolean,
): Pair<MutableInteractionSource, Modifier> {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val unfocused = style.unfocusedBorderColor.takeIf { it.alpha > 0.01f }
        ?: MaterialTheme.colorScheme.outline
    val color = when {
        isError -> style.errorBorderColor
        focused -> Color.Transparent
        else -> unfocused
    }
    val radius = style.cornerRadius.dp
    val borderModifier = if (color == Color.Transparent) {
        Modifier
    } else {
        Modifier.drawWithContent {
            drawContent()
            val stroke = 1.dp.toPx()
            drawRoundRect(
                color = color,
                topLeft = Offset(stroke / 2f, stroke / 2f),
                size = Size(size.width - stroke, size.height - stroke),
                cornerRadius = CornerRadius(radius.toPx()),
                style = Stroke(width = stroke),
            )
        }
    }
    return interactionSource to borderModifier
}

/**
 * 仅在 `miuix` 风格下，在 App 根节点提供 miuix 的全局手感。
 *
 * miuix 最强的特征不只是组件外形，还有它自己的 `LocalIndication`（平面按压
 * 反馈，替代 Material 涟漪）和 `LocalOverscrollFactory`（弹性回弹）。这两者
 * 只有提供在**组件树上层**才会作用于页面里的 `clickable` / `LazyColumn`，
 * 而不是只作用于 Unified 组件内部。
 *
 * 这里按「当前风格是否为 miuix」严格开关：默认 / 新拟态完全不进入这个分支，
 * 不会碰到它们已经验收过的观感。
 */
@Composable
internal fun MiuixGestureTheme(skin: UiSkin, content: @Composable () -> Unit) {
    if (skin.id == "miuix") {
        val colorScheme = MaterialTheme.colorScheme
        val colors = remember(colorScheme) { colorScheme.toMiuixColors() }
        // 本项目自己处理系统栏 / insets，禁用 miuix 的 cutout 修正监听器。
        CompositionLocalProvider(
            LocalDisplayCutoutFixEnabled provides false,
            // 标记「已经在 miuix 主题里」：下面的 MiuixScope 见到标记就不再重复套一层
            // MiuixTheme。每个 Unified 组件一次 CompositionLocal 写入，全屏几十个组件
            // 叠起来是纯开销，主题内容又完全相同。
            LocalInMiuixTheme provides true,
        ) {
            MiuixTheme(colors = colors, content = content)
        }
    } else {
        content()
    }
}

/**
 * 只在 miuix 组件子树里提供 miuix 主题（局部兜底）。
 *
 * 根节点在 miuix 风格下已由 [MiuixGestureTheme] 提供同一套主题；这里再包一层
 * 是为了让预览、独立组合或未经过根主题的调用也能拿到正确的 miuix 颜色。
 *
 * `LocalDisplayCutoutFixEnabled = false` 很关键：`MiuixTheme` 内部会调用
 * `ProvideDisplayCutoutFix()`，在 Android 11+ 给父 View 装/卸
 * `OnApplyWindowInsetsListener`。本项目有自己的系统栏/insets 处理，若不放行
 * 会把应用自己的监听器覆盖掉。
 */
@Composable
private fun MiuixScope(content: @Composable () -> Unit) {
    // 根节点（MiuixGestureTheme）已经是同一套 miuix 主题时直接复用，
    // 不再为每个组件重复提供一次 CompositionLocal。
    if (LocalInMiuixTheme.current) {
        content()
        return
    }
    val colorScheme = MaterialTheme.colorScheme
    val colors = remember(colorScheme) { colorScheme.toMiuixColors() }
    CompositionLocalProvider(
        LocalDisplayCutoutFixEnabled provides false,
        LocalInMiuixTheme provides true,
    ) {
        MiuixTheme(colors = colors, content = content)
    }
}

/** 标记当前组合是否已处于 miuix 主题内（根节点或本文件的 MiuixScope 提供）。 */
private val LocalInMiuixTheme = staticCompositionLocalOf { false }

/**
 * MaterialTheme → miuix Colors 的映射。
 *
 * 只覆盖实际会用到的槽位；其余保持 miuix 默认值（`lightColorScheme` /
 * `darkColorScheme` 的参数默认值）。深浅模式按背景亮度判断，不额外读 UIConfig，
 * 保证预览组件/独立组合也能拿到正确的那一套。
 */
internal fun ColorScheme.toMiuixColors(): MiuixColors {
    val dark = background.luminance() < 0.5f
    val disabledOnSurface = onSurface.copy(alpha = 0.38f)
    return if (dark) {
        darkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryVariant = surfaceVariant,
            onPrimaryVariant = onSurfaceVariant,
            error = error,
            onError = onError,
            errorContainer = errorContainer,
            onErrorContainer = onErrorContainer,
            secondary = surfaceVariant,
            onSecondary = onSurface,
            secondaryVariant = surface,
            onSecondaryVariant = onSurface,
            secondaryContainer = surfaceVariant,
            onSecondaryContainer = onSurfaceVariant,
            tertiaryContainer = tertiaryContainer,
            onTertiaryContainer = onTertiaryContainer,
            background = background,
            onBackground = onBackground,
            onBackgroundVariant = onSurfaceVariant,
            surface = surface,
            onSurface = onSurface,
            surfaceVariant = surfaceVariant,
            onSurfaceSecondary = onSurfaceVariant,
            onSurfaceVariantSummary = onSurfaceVariant,
            onSurfaceVariantActions = onSurfaceVariant,
            disabledOnSurface = disabledOnSurface,
            // 以下槽位此前未映射：miuix 会退回自带的亮蓝 / 纯白默认值，
            // 在「禁用按钮 / 滑杆端点 / 浮层遮罩」上露出与 App 调色板无关的颜色。
            disabledPrimary = primary.copy(alpha = 0.38f),
            disabledOnPrimary = onPrimary.copy(alpha = 0.38f),
            disabledPrimaryButton = surfaceVariant,
            disabledOnPrimaryButton = onSurface.copy(alpha = 0.38f),
            disabledPrimarySlider = primary.copy(alpha = 0.38f),
            disabledSecondary = surfaceVariant,
            disabledOnSecondary = onSurfaceVariant,
            disabledSecondaryVariant = surfaceVariant,
            disabledOnSecondaryVariant = onSurfaceVariant,
            secondaryContainerVariant = surfaceVariant,
            onSecondaryContainerVariant = onSurfaceVariant,
            tertiaryContainerVariant = surfaceVariant,
            windowDimming = Color.Black.copy(alpha = 0.3f),
            sliderKeyPoint = primary,
            sliderKeyPointForeground = onPrimary,
            sliderBackground = surfaceVariant,
            surfaceContainer = surfaceContainer,
            onSurfaceContainer = onSurface,
            onSurfaceContainerVariant = onSurfaceVariant,
            surfaceContainerHigh = surfaceContainerHigh,
            onSurfaceContainerHigh = onSurfaceVariant,
            surfaceContainerHighest = surfaceContainerHighest,
            onSurfaceContainerHighest = onSurface,
            outline = outline,
            dividerLine = outlineVariant,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryVariant = surfaceVariant,
            onPrimaryVariant = onSurfaceVariant,
            error = error,
            onError = onError,
            errorContainer = errorContainer,
            onErrorContainer = onErrorContainer,
            secondary = surfaceVariant,
            onSecondary = onSurface,
            secondaryVariant = surface,
            onSecondaryVariant = onSurface,
            secondaryContainer = surfaceVariant,
            onSecondaryContainer = onSurfaceVariant,
            tertiaryContainer = tertiaryContainer,
            onTertiaryContainer = onTertiaryContainer,
            background = background,
            onBackground = onBackground,
            onBackgroundVariant = onSurfaceVariant,
            surface = surface,
            onSurface = onSurface,
            surfaceVariant = surfaceVariant,
            onSurfaceSecondary = onSurfaceVariant,
            onSurfaceVariantSummary = onSurfaceVariant,
            onSurfaceVariantActions = onSurfaceVariant,
            disabledOnSurface = disabledOnSurface,
            // 以下槽位此前未映射：miuix 会退回自带的亮蓝 / 纯白默认值，
            // 在「禁用按钮 / 滑杆端点 / 浮层遮罩」上露出与 App 调色板无关的颜色。
            disabledPrimary = primary.copy(alpha = 0.38f),
            disabledOnPrimary = onPrimary.copy(alpha = 0.38f),
            disabledPrimaryButton = surfaceVariant,
            disabledOnPrimaryButton = onSurface.copy(alpha = 0.38f),
            disabledPrimarySlider = primary.copy(alpha = 0.38f),
            disabledSecondary = surfaceVariant,
            disabledOnSecondary = onSurfaceVariant,
            disabledSecondaryVariant = surfaceVariant,
            disabledOnSecondaryVariant = onSurfaceVariant,
            secondaryContainerVariant = surfaceVariant,
            onSecondaryContainerVariant = onSurfaceVariant,
            tertiaryContainerVariant = surfaceVariant,
            windowDimming = Color.Black.copy(alpha = 0.3f),
            sliderKeyPoint = primary,
            sliderKeyPointForeground = onPrimary,
            sliderBackground = surfaceVariant,
            surfaceContainer = surfaceContainer,
            onSurfaceContainer = onSurface,
            onSurfaceContainerVariant = onSurfaceVariant,
            surfaceContainerHigh = surfaceContainerHigh,
            onSurfaceContainerHigh = onSurfaceVariant,
            surfaceContainerHighest = surfaceContainerHighest,
            onSurfaceContainerHighest = onSurface,
            outline = outline,
            dividerLine = outlineVariant,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
        )
    }
}
