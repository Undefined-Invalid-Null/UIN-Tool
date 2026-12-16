// app/src/main/java/com/UIN/Tool/ui/theme/LiquidGlassSkin.kt
package com.UIN.Tool.ui.theme

import android.os.Build
import android.view.View
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.isRenderEffectSupported

/**
 * 8.3.0 第四套皮肤：液态玻璃（Liquid Glass）。
 *
 * 参考 `Kyant0/AndroidLiquidGlass` 的 Backdrop 实现：先在主题根节点把页面背景
 * 录进一个 [LayerBackdrop]，玻璃组件再用 `Modifier.drawBackdrop` 采样这块背景，
 * 依次做「提亮 → 模糊 → 圆角折射」。
 *
 * 设计约束与另外三套一致：
 *  - 只换形态，不换调色板：所有底色都来自 `spec` / `MaterialTheme`，不写死白色；
 *  - 行为仍由 Unified 提供：点击、禁用、焦点、输入法与无障碍留在调用方；
 *  - 玻璃效果不可用时（Android 11 及以下没有 RenderEffect）自动退化为
 *    「半透明主题色 + 大圆角 + 1dp 描边」，不会白屏或丢内容。
 */
object LiquidGlassSkin : UiSkin {
    override val id: String = "liquidglass"
    override val displayName: String = "液态玻璃"

    @Composable
    override fun RenderButton(spec: ButtonSpec, content: @Composable () -> Unit) {
        val backdrop = currentLiquidGlassBackdrop()
        val glassEnabled = AppColors.glassEnabled()
        // 胶囊按钮：实际圆角封顶为高度的一半，Small / Large 也保持胶囊形。
        val radius = spec.cornerRadius.coerceAtMost(spec.minHeight / 2)
        val shape = RoundedCornerShape(radius)
        val hasBackdrop = glassEnabled && backdrop != null
        val tint = when {
            !spec.enabled -> spec.disabledContainer
            !glassEnabled -> spec.container
            // 有背景录屏时压到 0.64，让折射透出来；没有录屏（弹窗 / 非玻璃窗口）
            // 时保持较高的 0.92，只是比不透明略透，避免退化成一块死板色块。
            spec.container != Color.Transparent ->
                spec.container.glassAlpha(if (hasBackdrop) 0.64f else 0.92f)
            // 描边按钮没有底色，用一层很淡的 surfaceVariant 让玻璃有「厚度」；
            // 纯文字按钮保持完全透明，避免工具栏里出现一排玻璃胶囊。
            spec.border != null && hasBackdrop ->
                MaterialTheme.colorScheme.surfaceVariant.glassAlpha(0.42f)
            else -> Color.Transparent
        }
        val glass = spec.enabled && hasBackdrop && tint != Color.Transparent
        Box(
            modifier = spec.modifier
                .defaultMinSize(minWidth = spec.minWidth, minHeight = spec.minHeight)
                .then(
                    if (glass) {
                        Modifier.liquidGlass(
                            backdrop = backdrop!!,
                            shape = shape,
                            tint = tint,
                            blurRadius = 6.dp,
                            refractionHeight = 10.dp,
                            refractionAmount = 18.dp,
                            // 描边按钮已经有一条 spec.border；玻璃高光再画一圈
                            // 会出现「双线」，看起来像边框错位。
                            showHighlight = spec.border == null,
                        )
                    } else {
                        Modifier.clip(shape).background(tint)
                    }
                )
                .then(if (spec.border != null) Modifier.border(spec.border, shape) else Modifier)
                .clickable(
                    interactionSource = spec.interactionSource,
                    indication = LocalIndication.current,
                    enabled = spec.enabled,
                    role = Role.Button,
                    onClick = spec.onClick,
                )
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            // 自绘外壳不会像 Material3 Button 那样自动提供 contentColor，
            // 这里按规格补上，填充按钮（主色底 + 反色字）才不会被根节点的
            // onBackground 冲成同色字。
            CompositionLocalProvider(
                LocalContentColor provides if (spec.enabled) spec.contentColor else spec.disabledContent
            ) {
                content()
            }
        }
    }

    @Composable
    override fun RenderCard(spec: CardSpec, content: @Composable ColumnScope.() -> Unit) {
        val backdrop = currentLiquidGlassBackdrop()
        val shape = spec.shape
        // 卡片的容器色可能是不透明主题 surface（玻璃关闭时），这里压低 alpha 让
        // 背景折射透出来；颜色本身仍是用户的调色板，不会变成另一块白板。
        // 用户调过的「半透明效果透明度」在这里继续生效，只夹在可读区间内。
        val glassEnabled = AppColors.glassEnabled()
        val glassAlpha = if (glassEnabled) {
            AppColors.translucentAlpha().coerceIn(0.42f, 0.72f)
        } else {
            1f
        }
        val tint = if (spec.container.alpha <= 0.01f) {
            // Outlined 变体出厂是 Transparent；液态玻璃下给它一层主题 surface，
            // 否则文字直接压在渐变上，深色模式里对比度不够。
            MaterialTheme.colorScheme.surface.glassAlpha(glassAlpha)
        } else {
            spec.container.glassAlpha(glassAlpha)
        }
        val modifier = spec.modifier
            .then(
                if (glassEnabled && backdrop != null) {
                    Modifier.liquidGlass(
                        backdrop = backdrop,
                        shape = shape,
                        tint = tint,
                        blurRadius = 10.dp,
                        refractionHeight = 14.dp,
                        refractionAmount = 26.dp,
                        // 与按钮同理：卡片自带描边时只保留那一条。
                        showHighlight = spec.border == null,
                    )
                } else {
                    Modifier.clip(shape).background(spec.container)
                }
            )
            .clip(shape)
            .then(if (spec.border != null) Modifier.border(spec.border, shape) else Modifier)
            .then(spec.behaviorModifier)
        val contentColor = contentColorFor(spec.container)
            .takeIf { it != Color.Unspecified } ?: MaterialTheme.colorScheme.onSurface
        Box(modifier = modifier) {
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spec.contentPadding),
                    content = content,
                )
            }
        }
    }

    @Composable
    override fun RenderTextField(spec: TextFieldSpec) {
        val shape = spec.shape
        val backdrop = currentLiquidGlassBackdrop()
        val colors = liquidGlassFieldColors(spec.style)
        // 自建 BasicTextField + OutlinedTextFieldDefaults.DecorationBox：
        // OutlinedTextField 会在调用方 modifier **里面**再补一段 label cutout 的
        // 顶部 padding，玻璃画在外层时就会比真正的边框高出一截 —— 这正是
        // 「输入框顶部边框看起来分开了」的来源。把玻璃改挂在 Container 上，
        // 就能和 M3 自己画的边框共享同一套 bounds 与 label 缺口裁剪。
        val interactionSource = remember { MutableInteractionSource() }
        val focused by interactionSource.collectIsFocusedAsState()
        val baseTextStyle = spec.textStyle ?: androidx.compose.material3.LocalTextStyle.current
        val textStyle = baseTextStyle.merge(
            TextStyle(
                color = baseTextStyle.color.takeOrElse {
                    colors.textColor(spec.enabled, spec.error != null, focused)
                }
            )
        )
        val errorText = spec.error
        val labelCutoutPadding = if (spec.label != null) liquidGlassLabelHalfHeight() else 0.dp
        val containerModifier = liquidGlassFieldContainerModifier(
            backdrop = backdrop,
            enabled = spec.enabled,
            shape = shape,
            containerColor = spec.containerColor,
        )
        Column(modifier = spec.modifier) {
            CompositionLocalProvider(
                LocalTextSelectionColors provides colors.textSelectionColors
            ) {
                BasicTextField(
                    value = spec.value,
                    onValueChange = spec.onValueChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        // 与 M3 的 topPaddingForLabelCutout 一致：把浮动 label 的
                        // 上半部分留进布局高度里，避免盖到上一行内容。
                        .semantics(mergeDescendants = true) {
                            if (errorText != null) error(errorText)
                        }
                        .padding(top = labelCutoutPadding)
                        .then(spec.focusModifier)
                        .defaultMinSize(
                            minWidth = OutlinedTextFieldDefaults.MinWidth,
                            minHeight = OutlinedTextFieldDefaults.MinHeight,
                        ),
                    enabled = spec.enabled,
                    readOnly = spec.readOnly,
                    textStyle = textStyle,
                    cursorBrush = SolidColor(colors.cursorColor(spec.error != null)),
                    visualTransformation = spec.visualTransformation,
                    keyboardOptions = spec.keyboardOptions,
                    keyboardActions = spec.keyboardActions,
                    singleLine = spec.singleLine,
                    maxLines = spec.maxLines ?: if (spec.singleLine) 1 else Int.MAX_VALUE,
                    interactionSource = interactionSource,
                    decorationBox = { innerTextField ->
                        LiquidGlassFieldDecorationBox(
                            valueText = spec.value,
                            innerTextField = innerTextField,
                            enabled = spec.enabled,
                            singleLine = spec.singleLine,
                            visualTransformation = spec.visualTransformation,
                            interactionSource = interactionSource,
                            isError = spec.error != null,
                            label = spec.label?.let { { Text(it) } },
                            placeholder = spec.placeholder?.let { { Text(it) } },
                            leadingIcon = spec.leadingIcon?.let {
                                { androidx.compose.material3.Icon(it, contentDescription = null) }
                            },
                            trailingIcon = spec.trailingContent,
                            colors = colors,
                            shape = shape,
                            containerModifier = containerModifier,
                        )
                    },
                )
            }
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

    @Composable
    override fun RenderTextFieldValue(spec: TextFieldValueSpec) {
        val shape = spec.shape
        val backdrop = currentLiquidGlassBackdrop()
        val colors = liquidGlassFieldColors(spec.style)
        val interactionSource = remember { MutableInteractionSource() }
        val focused by interactionSource.collectIsFocusedAsState()
        val baseTextStyle = spec.textStyle ?: androidx.compose.material3.LocalTextStyle.current
        val textStyle = baseTextStyle.merge(
            TextStyle(
                color = baseTextStyle.color.takeOrElse {
                    colors.textColor(spec.enabled, false, focused)
                }
            )
        )
        val labelCutoutPadding = if (spec.label != null) liquidGlassLabelHalfHeight() else 0.dp
        val containerModifier = liquidGlassFieldContainerModifier(
            backdrop = backdrop,
            enabled = spec.enabled,
            shape = shape,
            containerColor = spec.containerColor,
        )
        Column(modifier = spec.modifier) {
            CompositionLocalProvider(
                LocalTextSelectionColors provides colors.textSelectionColors
            ) {
                BasicTextField(
                    value = spec.value,
                    onValueChange = spec.onValueChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = labelCutoutPadding)
                        .then(spec.focusModifier)
                        .defaultMinSize(
                            minWidth = OutlinedTextFieldDefaults.MinWidth,
                            minHeight = OutlinedTextFieldDefaults.MinHeight,
                        ),
                    enabled = spec.enabled,
                    readOnly = spec.readOnly,
                    textStyle = textStyle,
                    cursorBrush = SolidColor(colors.cursorColor(false)),
                    keyboardOptions = spec.keyboardOptions,
                    keyboardActions = spec.keyboardActions,
                    singleLine = spec.singleLine,
                    maxLines = spec.maxLines ?: if (spec.singleLine) 1 else Int.MAX_VALUE,
                    interactionSource = interactionSource,
                    decorationBox = { innerTextField ->
                        LiquidGlassFieldDecorationBox(
                            valueText = spec.value.text,
                            innerTextField = innerTextField,
                            enabled = spec.enabled,
                            singleLine = spec.singleLine,
                            visualTransformation = VisualTransformation.None,
                            interactionSource = interactionSource,
                            isError = false,
                            label = spec.label?.let { { Text(it) } },
                            placeholder = spec.placeholder?.let { { Text(it) } },
                            leadingIcon = null,
                            trailingIcon = null,
                            colors = colors,
                            shape = shape,
                            containerModifier = containerModifier,
                        )
                    },
                )
            }
        }
    }

    /**
     * 输入框玻璃挂在 M3 的 Container 上，而不是整个 TextField 上。
     *
     * Container 就是 OutlinedTextField 用来画描边和底色的那个 Box：它有精确的
     * 输入框 bounds，浮动 label 的缺口也由外层 `outlineCutout` 一起裁掉。
     */
    @Composable
    private fun liquidGlassFieldContainerModifier(
        backdrop: LayerBackdrop?,
        enabled: Boolean,
        shape: Shape,
        containerColor: Color,
    ): Modifier =
        if (AppColors.glassEnabled() && backdrop != null && enabled) {
            Modifier.liquidGlass(
                backdrop = backdrop,
                shape = shape,
                tint = containerColor.glassAlpha(0.44f),
                blurRadius = 6.dp,
                refractionHeight = 10.dp,
                refractionAmount = 16.dp,
                // 描边交给 OutlinedTextFieldDefaults.Container 画，玻璃不再重复
                // 画高光边，避免 label 缺口处出现第二条线。
                showHighlight = false,
            )
        } else {
            Modifier.clip(shape).background(containerColor)
        }

    @Composable
    private fun liquidGlassFieldColors(style: FieldStyle): TextFieldColors =
        OutlinedTextFieldDefaults.colors(
            focusedBorderColor = style.focusedBorderColor,
            // 输入框必须有可见描边：风格预设里 unfocusedBorderColor 是主题
            // outline；若调用方传了透明色，这里回退到 outline，绝不出现无边框。
            unfocusedBorderColor = style.unfocusedBorderColor
                .takeIf { it.alpha > 0.01f } ?: MaterialTheme.colorScheme.outline,
            disabledBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.38f),
            errorBorderColor = style.errorBorderColor,
            focusedLabelColor = style.labelColor,
            unfocusedLabelColor = style.placeholderColor,
            cursorColor = style.cursorColor,
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            disabledContainerColor = Color.Transparent,
            errorContainerColor = Color.Transparent,
        )

    @Composable
    private fun liquidGlassLabelHalfHeight(): Dp {
        // 与 Material3 内部 minimizedLabelHalfHeight() 同源：
        // bodySmall 行高的一半。label 为 null 时调用方不会用到这个值。
        val lineHeight = MaterialTheme.typography.bodySmall.lineHeight
        return with(LocalDensity.current) {
            (if (lineHeight.isSp) lineHeight else 16.sp).toDp() / 2
        }
    }

    @Composable
    private fun LiquidGlassFieldDecorationBox(
        valueText: String,
        innerTextField: @Composable () -> Unit,
        enabled: Boolean,
        singleLine: Boolean,
        visualTransformation: VisualTransformation,
        interactionSource: InteractionSource,
        isError: Boolean,
        label: @Composable (() -> Unit)?,
        placeholder: @Composable (() -> Unit)?,
        leadingIcon: @Composable (() -> Unit)?,
        trailingIcon: @Composable (() -> Unit)?,
        colors: TextFieldColors,
        shape: Shape,
        containerModifier: Modifier,
    ) {
        OutlinedTextFieldDefaults.DecorationBox(
            value = valueText,
            innerTextField = innerTextField,
            enabled = enabled,
            singleLine = singleLine,
            visualTransformation = visualTransformation,
            interactionSource = interactionSource,
            isError = isError,
            label = label,
            placeholder = placeholder,
            leadingIcon = leadingIcon,
            trailingIcon = trailingIcon,
            colors = colors,
            // 支持文案由外层 Column 画，避免被玻璃形状裁掉。
            supportingText = null,
            container = {
                OutlinedTextFieldDefaults.Container(
                    enabled = enabled,
                    isError = isError,
                    interactionSource = interactionSource,
                    modifier = containerModifier,
                    colors = colors,
                    shape = shape,
                )
            },
        )
    }

    /**
     * 开关 / 复选框 / 单选 / 图标按钮 / 菜单项 / 进度条 / 滑杆继续委托
     * Material3Skin：这些控件的行为与无障碍细节很多，玻璃皮肤只改变外壳，
     * 不需要为了形态重写一遍。
     */
    @Composable
    override fun RenderSwitch(spec: SwitchSpec) {
        Material3Skin.RenderSwitch(spec)
    }

    @Composable
    override fun RenderCheckbox(spec: SelectionSpec) {
        Material3Skin.RenderCheckbox(spec)
    }

    @Composable
    override fun RenderRadioButton(spec: RadioSpec) {
        Material3Skin.RenderRadioButton(spec)
    }

    @Composable
    override fun RenderChip(spec: ChipSpec, leadingIcon: @Composable (() -> Unit)?) {
        val backdrop = currentLiquidGlassBackdrop()
        val shape = spec.style.shape
        val tint = if (spec.selected) {
            spec.style.selectedContainer.glassAlpha(0.62f)
        } else {
            spec.style.unselectedContainer.glassAlpha(0.42f)
        }
        val contentColor = if (spec.selected) spec.style.selectedContent else spec.style.unselectedContent
        val modifier = spec.modifier
            .defaultMinSize(minHeight = 32.dp)
            .then(
                if (backdrop != null && spec.enabled) {
                    Modifier.liquidGlass(
                        backdrop = backdrop,
                        shape = shape,
                        tint = tint,
                        blurRadius = 4.dp,
                        refractionHeight = 8.dp,
                        refractionAmount = 14.dp,
                        // 未选中的 chip 下面会补一条描边，玻璃高光让位。
                        showHighlight = spec.selected || spec.style.border == null,
                    )
                } else {
                    Modifier.clip(shape).background(tint)
                }
            )
            .clip(shape)
            .then(
                if (!spec.selected && spec.style.border != null) {
                    Modifier.border(spec.style.border, shape)
                } else {
                    Modifier
                }
            )
            .clickable(
                interactionSource = null,
                indication = LocalIndication.current,
                enabled = spec.enabled,
                role = Role.Button,
                onClick = spec.onClick,
            )
            .padding(horizontal = 12.dp, vertical = 6.dp)
        Row(
            modifier = modifier,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                if (leadingIcon != null) {
                    leadingIcon()
                    Spacer(Modifier.width(4.dp))
                }
            }
            Text(
                text = spec.label,
                fontSize = AppDimens.captionTextSize.sp,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }

    @Composable
    override fun RenderIconButton(spec: IconButtonSpec, content: @Composable () -> Unit) {
        Material3Skin.RenderIconButton(spec, content)
    }

    @Composable
    override fun RenderMenuItem(spec: MenuItemSpec) {
        Material3Skin.RenderMenuItem(spec)
    }

    @Composable
    override fun RenderLinearProgress(spec: ProgressSpec) {
        Material3Skin.RenderLinearProgress(spec)
    }

    @Composable
    override fun RenderCircularProgress(spec: CircularProgressSpec) {
        Material3Skin.RenderCircularProgress(spec)
    }

    @Composable
    override fun RenderSlider(spec: SliderSpec) {
        Material3Skin.RenderSlider(spec)
    }
}

/**
 * 页面背景录屏对象。由 [com.UIN.Tool.ui.theme.UINToolTheme] 在液态玻璃风格下提供；
 * 其它风格为 null，组件自动退回不透明 / 半透明主题色。
 */
val LocalLiquidGlassBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }

/**
 * 录屏所属窗口的根 View。
 *
 * Dialog / Popup 是独立窗口，但 CompositionLocal 会跨子组合继承 —— 如果只判断
 * [LocalLiquidGlassBackdrop] 非空，弹窗里的玻璃控件会拿主窗口的坐标去采样，
 * 出现错位或一片空白。这里同时比对 [LocalView]：只有仍在录屏窗口内才启用真实
 * 玻璃，其余窗口自动退化为半透明主题色。
 */
val LocalLiquidGlassHostView = staticCompositionLocalOf<View?> { null }

@Composable
fun currentLiquidGlassBackdrop(): LayerBackdrop? {
    // Android 11 and below can render the tinted fallback, but must not enter
    // Backdrop's RenderEffect based capture/effect pipeline.
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
    val backdrop = LocalLiquidGlassBackdrop.current ?: return null
    val host = LocalLiquidGlassHostView.current
    // host 为空（预览 / 单测）时不做窗口限制，保持可预览。
    return if (host == null || LocalView.current === host) backdrop else null
}

/** 当前是否正在使用液态玻璃皮肤。 */
@Composable
fun isLiquidGlassStyle(): Boolean = LocalUiSkin.current.id == "liquidglass"

/**
 * 「浮层专用」背景录屏。
 *
 * ModalNavigationDrawer 这类结构里，页面内容与抽屉是同一窗口内的兄弟节点：
 * 把录屏挂在页面内容上、把玻璃画在抽屉上，抽屉就能采样到被它盖住的真实
 * 内容 —— 这才是液态玻璃该有的模糊与折射。若直接复用主题根节点的背景
 * 录屏，只能采到一层平滑渐变，模糊前后几乎看不出差别。
 */
val LocalLiquidGlassOverlayBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }

/** 浮层优先用自己的内容录屏，没有时再退回主题根的背景录屏。 */
@Composable
internal fun liquidGlassOverlayBackdrop(): LayerBackdrop? =
    if (LocalLiquidGlassHostView.current?.let { LocalView.current !== it } == true) {
        null
    } else {
        LocalLiquidGlassOverlayBackdrop.current ?: currentLiquidGlassBackdrop()
    }

/**
 * 玻璃表面的公共绘制：
 *
 * 1. `vibrancy()` 提亮背景色，避免模糊后发灰；
 * 2. `blur()` 模糊背景；
 * 3. `lens()` 在圆角边缘做折射（Android 13+ 才生效，低版本自动跳过）；
 * 4. `onDrawSurface` 叠一层带 alpha 的主题色，保证仍属于当前调色板。
 *
 * 调用方必须保证 [tint] 不是完全不透明 —— 否则会完全盖住折射，退化成一个
 * 普通圆角矩形。
 */
fun Modifier.liquidGlass(
    backdrop: LayerBackdrop,
    shape: Shape,
    tint: Color,
    blurRadius: Dp = 8.dp,
    refractionHeight: Dp = 12.dp,
    refractionAmount: Dp = 24.dp,
    showHighlight: Boolean = true,
): Modifier = this
    // 采样出来的背景是一整张矩形位图，而折射着色器只在圆角内部改写它：
    // Android 12 及以下没有折射，玻璃会露出「模糊的方角」；Android 13+ 的
    // 圆角外也可能留一圈没被着色器覆盖的矩形。这里按形状整体裁一刀，
    // 玻璃、描边、高光、涟漪都落在同一个圆角里。
    // 描边由 Modifier.border 画在形状内侧（内部已按半线宽内缩），不会被裁细。
    .clip(shape)
    .drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            vibrancy()
            blur(blurRadius.toPx())
            // 位置参数而不是命名参数：2.0.x 与后续版本对这两个参数的命名有过
            // 调整（height / amount ↔ refractionHeight / refractionAmount），
            // 位置传参可以跨小版本编译。
            lens(refractionHeight.toPx(), refractionAmount.toPx())
        },
        // 默认的 Shadow 是 24dp 黑色投影，和液态玻璃的「薄片」语言相反；
        // 这里关掉投影，只留一条 1dp 自适应高光边。
        highlight = if (showHighlight) {
            { Highlight.Default.copy(width = 1.dp) }
        } else {
            null
        },
        shadow = null,
        onDrawSurface = {
            // Android 11 及以下没有 RenderEffect：背景能采到但无法模糊。
            // 这时把主题色压得更实一点（≥0.8），避免清晰的文字/图标从玻璃里穿出来
            // 与前景打架；Android 12+ 有模糊时保持调用方的透明度，玻璃才通透。
            val surfaceTint = if (isRenderEffectSupported()) {
                tint
            } else {
                tint.copy(alpha = tint.alpha.coerceAtLeast(0.8f))
            }
            drawRect(surfaceTint)
        },
    )

/**
 * 把任意不透明主题色压到玻璃可透出的透明度。
 *
 * 只降低 alpha，不替换色相：用户把 primary 改成红色，玻璃按钮就是红色玻璃；
 * 改成深色，就是深色玻璃。已经比 [maxAlpha] 更透明的颜色保持原样。
 */
internal fun Color.glassAlpha(maxAlpha: Float): Color = copy(alpha = alpha.coerceAtMost(maxAlpha))
