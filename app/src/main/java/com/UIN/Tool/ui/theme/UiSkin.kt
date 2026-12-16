// app/src/main/java/com/UIN/Tool/ui/theme/UiSkin.kt
package com.UIN.Tool.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import com.UIN.Tool.ui.common.StyleManager
import com.UIN.Tool.utils.UIConfig

/**
 * 8.2.0 皮肤层：**皮肤 = 一套完整的视觉渲染实现**。
 *
 * 和纯数据 Style 不同，这里的每个方法都真的产出 Composable：
 * 默认皮肤可以直接委托 Material3 的 Button / Card / OutlinedTextField，
 * 新拟态皮肤则用自绘组件。Unified 负责行为与规格（点击、禁用、loading、
 * 无障碍、布局参数），皮肤只负责「长什么样」。
 *
 * 这样 Material3 不再是唯一实现，也不是特例，只是皮肤之一。
 */

@Immutable
data class ButtonSpec(
    val modifier: Modifier,
    val neuModifier: Modifier,
    val shape: Shape,
    val container: Color,
    val contentColor: Color,
    val disabledContainer: Color,
    val disabledContent: Color,
    val border: BorderStroke?,
    val elevation: Dp,
    val minHeight: Dp,
    val minWidth: Dp,
    /**
     * 按钮实际圆角（Medium 会跟随「按钮圆角」配置）。miuix 皮肤用它生成
     * squircle 圆角，因此不能再像以前那样写死 16dp。
     */
    val cornerRadius: Dp,
    val enabled: Boolean,
    val onClick: () -> Unit,
    val interactionSource: MutableInteractionSource,
)

@Immutable
data class CardSpec(
    val modifier: Modifier,
    /** 点击 / 长按修饰符；皮肤决定放在裁剪层之内还是之外。 */
    val behaviorModifier: Modifier,
    val shape: Shape,
    val container: Color,
    val neuContainer: Color,
    val contentPadding: PaddingValues,
    val border: BorderStroke?,
    val elevation: Dp,
    val neu: NeuSurfaceStyle,
    val cornerRadius: Float,
    val isDark: Boolean,
    val interactionSource: MutableInteractionSource,
    /**
     * 卡片的点击 / 长按回调。
     *
     * [behaviorModifier] 是供「把点击挂在卡片外层」的皮肤用的；miuix 皮肤改用
     * 它自己的可点击 Card（内部带 squircle 裁剪和 sink 按压反馈），因此需要
     * 拿到原始回调，而不是再套一层 clickable。
     */
    val onClick: (() -> Unit)? = null,
    val onLongClick: (() -> Unit)? = null,
)

@Immutable
data class TextFieldSpec(
    val value: String,
    val onValueChange: (String) -> Unit,
    val modifier: Modifier,
    val focusModifier: Modifier,
    val label: String?,
    val placeholder: String?,
    val leadingIcon: ImageVector?,
    val trailingContent: (@Composable () -> Unit)?,
    val visualTransformation: VisualTransformation,
    val error: String?,
    val supportingText: String?,
    val enabled: Boolean,
    val readOnly: Boolean,
    val singleLine: Boolean,
    val maxLines: Int?,
    val keyboardOptions: KeyboardOptions,
    val keyboardActions: KeyboardActions,
    val style: FieldStyle,
    val shape: Shape,
    val textStyle: TextStyle?,
    val containerColor: Color,
)

/**
 * 带选区的输入框规格（重命名弹窗用）。
 *
 * 与 [TextFieldSpec] 的差别只有 value 类型：`TextFieldValue` 能表达光标/选区，
 * 因此这个变体单独走一条渲染路径，避免把 String 版本的 `TextFieldValue`
 * 在每次重组时重建（那会把用户光标顶回原位）。
 */
@Immutable
data class TextFieldValueSpec(
    val value: TextFieldValue,
    val onValueChange: (TextFieldValue) -> Unit,
    val modifier: Modifier,
    val focusModifier: Modifier,
    val label: String?,
    val placeholder: String?,
    val enabled: Boolean,
    val readOnly: Boolean,
    val singleLine: Boolean,
    val maxLines: Int?,
    val keyboardOptions: KeyboardOptions,
    val keyboardActions: KeyboardActions,
    val style: FieldStyle,
    val shape: Shape,
    val textStyle: TextStyle?,
    val containerColor: Color,
)

@Immutable
data class SwitchSpec(
    val checked: Boolean,
    val onCheckedChange: (Boolean) -> Unit,
    val modifier: Modifier,
    val enabled: Boolean,
    val style: ToggleStyle,
)

@Immutable
data class SelectionSpec(
    val checked: Boolean,
    val onCheckedChange: ((Boolean) -> Unit)?,
    val modifier: Modifier,
    val enabled: Boolean,
    val style: SelectionStyle,
)

@Immutable
data class RadioSpec(
    val selected: Boolean,
    val onClick: (() -> Unit)?,
    val modifier: Modifier,
    val enabled: Boolean,
    val style: SelectionStyle,
)

@Immutable
data class ChipSpec(
    val label: String,
    val selected: Boolean,
    val enabled: Boolean,
    val onClick: () -> Unit,
    val modifier: Modifier,
    val style: ChipStyle,
)

@Immutable
data class MenuItemSpec(
    val text: @Composable () -> Unit,
    val onClick: () -> Unit,
    val modifier: Modifier,
    val leadingIcon: (@Composable () -> Unit)?,
    val trailingIcon: (@Composable () -> Unit)?,
    val enabled: Boolean,
)

@Immutable
data class IconButtonSpec(
    val modifier: Modifier,
    val enabled: Boolean,
    val onClick: () -> Unit,
    val onLongClick: (() -> Unit)?,
    val interactionSource: MutableInteractionSource,
    val style: IconButtonStyle,
)

@Immutable
data class ProgressSpec(
    val progress: Float,
    val modifier: Modifier,
    val style: ProgressStyle,
    /** 时长未知的跑马灯：忽略 [progress]。 */
    val indeterminate: Boolean = false,
    /** 调用点显式指定的颜色；为空时用皮肤默认。 */
    val color: Color? = null,
    val trackColor: Color? = null,
)

@Immutable
data class SliderSpec(
    val value: Float,
    val onValueChange: (Float) -> Unit,
    val modifier: Modifier,
    val valueRange: ClosedFloatingPointRange<Float>,
    val enabled: Boolean,
    /** 已填充轨道（激活段）颜色。 */
    val activeColor: Color,
    /** 滑块圆钮颜色。 */
    val thumbColor: Color,
    /** 未填充轨道颜色。 */
    val trackColor: Color,
    val onValueChangeFinished: (() -> Unit)? = null,
)

@Immutable
data class CircularProgressSpec(
    val modifier: Modifier,
    val color: Color,
    val strokeWidth: Dp,
    val size: Dp,
)

@Stable
interface UiSkin {
    val id: String
    val displayName: String

    @Composable
    fun RenderButton(spec: ButtonSpec, content: @Composable () -> Unit)

    @Composable
    fun RenderCard(spec: CardSpec, content: @Composable ColumnScope.() -> Unit)

    @Composable
    fun RenderTextField(spec: TextFieldSpec)

    /** 带选区的输入框；仅重命名弹窗等需要精确控制光标位置的场景使用。 */
    @Composable
    fun RenderTextFieldValue(spec: TextFieldValueSpec)

    @Composable
    fun RenderSwitch(spec: SwitchSpec)

    @Composable
    fun RenderCheckbox(spec: SelectionSpec)

    @Composable
    fun RenderRadioButton(spec: RadioSpec)

    @Composable
    fun RenderChip(spec: ChipSpec, leadingIcon: @Composable (() -> Unit)?)

    @Composable
    fun RenderIconButton(spec: IconButtonSpec, content: @Composable () -> Unit)

    @Composable
    fun RenderMenuItem(spec: MenuItemSpec)

    @Composable
    fun RenderLinearProgress(spec: ProgressSpec)

    @Composable
    fun RenderCircularProgress(spec: CircularProgressSpec)

    /**
     * 滑杆。miuix 皮肤换成细轨 + 圆钮 + 边缘触觉反馈的 HyperOS 滑杆；
     * 默认 / 新拟态保持 Material3 的滑杆，只跟随各自的配色。
     */
    @Composable
    fun RenderSlider(spec: SliderSpec)
}

val LocalUiSkin = staticCompositionLocalOf<UiSkin> { Material3Skin }

/**
 * 四套皮肤**完全并列**：默认 / 新拟态 / miuix / 液态玻璃，由当前风格
 * （[StyleManager]）选择，切换方式与「默认 / 新拟态」一致 —— 选哪个风格就
 * 整套换成哪个。
 *
 * 兼容旧配置：风格仍是 default 但单独开了 enableNeumorphism / enableMiuix 的，
 * 仍按那个皮肤处理；风格本身已指明皮肤时不看旧开关。
 */
@Composable
fun rememberUiSkin(): UiSkin {
    val styleName = StyleManager.getCurrentStyleName()
    return when {
        styleName == "miuix" -> MiuixSkin
        styleName == "liquidglass" -> LiquidGlassSkin
        styleName == "neumorphism" -> NeumorphicSkin
        // 旧配置兜底：风格没变（default），但开了第三套/新拟态开关。
        UIConfig.isInitialized() && UIConfig.isMiuixEnabled() -> MiuixSkin
        UIConfig.isInitialized() && UIConfig.isNeumorphismEnabled() -> NeumorphicSkin
        else -> Material3Skin
    }
}
