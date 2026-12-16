// app/src/main/java/com/UIN/Tool/ui/theme/UiStyle.kt
package com.UIN.Tool.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.UIN.Tool.ui.common.StyleManager
import com.UIN.Tool.ui.components.unified.NeuDefaults

/**
 * 8.2.0 UI 完整框架：组件 Style 层。
 *
 * 关键约束：这里**只有视觉数据**，没有 `Draw(scope)` 之类的绘制/布局钩子。
 * 组件的布局、点击、加载态、无障碍语义仍由 Unified 组件自己负责；皮肤只能
 * 决定「长什么样」，不能决定「是什么」。
 */
@Immutable
data class NeuSurfaceStyle(
    val enabled: Boolean,
    val intensity: NeuDefaults.Intensity,
    val insetOnPress: Boolean,
    val glow: Boolean,
)

@Immutable
data class CardStyle(
    val shape: Shape,
    val cornerRadius: Float,
    val contentPadding: PaddingValues,
    val elevation: Dp,
    val elevatedContainer: Color,
    val filledContainer: Color,
    val outlinedContainer: Color,
    val glassContainer: Color,
    val contentColor: Color,
    val border: BorderStroke?,
    val neu: NeuSurfaceStyle,
)

@Immutable
data class ButtonStyle(
    val shape: Shape,
    val cornerRadius: Float,
    val height: Dp,
    val minWidth: Dp,
    val elevation: Dp,
    val primaryContainer: Color,
    val primaryContent: Color,
    val secondaryContainer: Color,
    val secondaryContent: Color,
    val destructiveContainer: Color,
    val destructiveContent: Color,
    val successContainer: Color,
    val successContent: Color,
    val warningContainer: Color,
    val warningContent: Color,
    val outlinedContent: Color,
    val outlinedBorder: Color,
    val textContent: Color,
    val disabledContainer: Color,
    val disabledContent: Color,
)

@Immutable
data class FieldStyle(
    val shape: Shape,
    val cornerRadius: Float,
    val containerColor: Color,
    val focusedBorderColor: Color,
    val unfocusedBorderColor: Color,
    val errorBorderColor: Color,
    val textColor: Color,
    val placeholderColor: Color,
    val cursorColor: Color,
    val labelColor: Color,
    val contentPadding: PaddingValues,
    val neuInset: Boolean,
    val neuIntensity: NeuDefaults.Intensity,
)

@Immutable
data class ToggleStyle(
    val trackWidth: Dp,
    val trackHeight: Dp,
    val thumbSize: Dp,
    val thumbPadding: Dp,
    val checkedTrack: Color,
    val uncheckedTrack: Color,
    val checkedThumb: Color,
    val uncheckedThumb: Color,
    val animationDuration: Int,
)

@Immutable
data class ProgressStyle(
    val color: Color,
    val trackColor: Color,
    val height: Dp,
    val cornerRadius: Dp,
)

@Immutable
data class ChipStyle(
    val shape: Shape,
    val cornerRadius: Float,
    val selectedContainer: Color,
    val selectedContent: Color,
    val unselectedContainer: Color,
    val unselectedContent: Color,
    val border: BorderStroke?,
    val neuElevated: Boolean,
)

@Immutable
data class DividerStyle(
    val color: Color,
    val thickness: Dp,
)

@Immutable
data class SelectionStyle(
    val size: Dp,
    val cornerRadius: Dp,
    val checkedColor: Color,
    val uncheckedBorderColor: Color,
    val checkColor: Color,
    val disabledAlpha: Float,
)

@Immutable
data class BadgeStyle(
    val container: Color,
    val content: Color,
    val smallSize: Dp,
    val contentPadding: PaddingValues,
)

@Immutable
data class IconButtonStyle(
    val touchSize: Dp,
    val neuRaised: Boolean,
    val neuIntensity: NeuDefaults.Intensity,
)

@Immutable
data class UiStyle(
    val id: String,
    val displayName: String,
    val button: ButtonStyle,
    val card: CardStyle,
    val field: FieldStyle,
    val toggle: ToggleStyle,
    val chip: ChipStyle,
    val progress: ProgressStyle,
    val divider: DividerStyle,
    val selection: SelectionStyle,
    val badge: BadgeStyle,
    val iconButton: IconButtonStyle,
) {
    /**
     * 与 `rememberUiSkin()` 同一判定：卡片/输入框/按钮是否走新拟态柔影。
     * 皮肤选中 `neumorphism` 但旧开关未开时，也按新拟态渲染。
     */
    val neuEnabled: Boolean get() = card.neu.enabled
}

/**
 * 按钮视觉基准。默认皮肤与新拟态皮肤共用同一份色值/尺寸，
 * 新拟态差异只体现在 Card/Field 的 `neu` 开关与光影上。
 */
private fun buildButtonStyle(tokens: UiTokens): ButtonStyle {
    val cs = tokens.colorScheme
    return ButtonStyle(
        shape = RoundedCornerShape(tokens.sizes.buttonCornerRadius),
        cornerRadius = tokens.sizes.buttonCornerRadius.value,
        height = tokens.sizes.buttonHeight,
        minWidth = tokens.sizes.buttonMinWidth,
        elevation = 0.dp,
        primaryContainer = cs.primary,
        primaryContent = cs.onPrimary,
        secondaryContainer = cs.secondary,
        secondaryContent = cs.onSecondary,
        destructiveContainer = cs.error,
        destructiveContent = cs.onError,
        successContainer = tokens.semantic.success,
        successContent = Color.White,
        warningContainer = tokens.semantic.warning,
        warningContent = Color.White,
        outlinedContent = cs.primary,
        outlinedBorder = cs.outline,
        textContent = cs.primary,
        disabledContainer = cs.onSurface.copy(alpha = 0.12f),
        disabledContent = cs.onSurface.copy(alpha = 0.38f),
    )
}

/**
 * 默认皮肤：沿用当前非新拟态的颜色与形状，只是把决策从组件里的硬编码
 * 收口到 Style 数据。
 */
object DefaultUiStyle {
    fun build(tokens: UiTokens): UiStyle {
        val cs = tokens.colorScheme
        val cardContainer = if (tokens.glass.enabled) tokens.glass.background else cs.surface
        val fieldContainer = if (tokens.glass.enabled) tokens.glass.background else cs.background
        return UiStyle(
            id = "default",
            displayName = "默认",
            button = buildButtonStyle(tokens),
            card = CardStyle(
                shape = RoundedCornerShape(tokens.sizes.cardCornerRadius),
                cornerRadius = tokens.sizes.cardCornerRadius.value,
                contentPadding = PaddingValues(tokens.sizes.cardPadding),
                elevation = 0.dp,
                elevatedContainer = cardContainer,
                filledContainer = cs.surfaceVariant,
                outlinedContainer = Color.Transparent,
                glassContainer = tokens.glass.background,
                contentColor = cs.onSurface,
                border = null,
                neu = NeuSurfaceStyle(
                    enabled = false,
                    intensity = tokens.neu.intensity,
                    insetOnPress = false,
                    glow = false,
                ),
            ),
            field = FieldStyle(
                shape = RoundedCornerShape(tokens.sizes.inputCornerRadius),
                cornerRadius = tokens.sizes.inputCornerRadius.value,
                containerColor = fieldContainer,
                focusedBorderColor = cs.primary,
                unfocusedBorderColor = cs.outline,
                errorBorderColor = cs.error,
                textColor = cs.onSurface,
                placeholderColor = cs.onSurfaceVariant,
                cursorColor = cs.primary,
                labelColor = cs.primary,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                neuInset = false,
                neuIntensity = tokens.neu.intensity,
            ),
            toggle = ToggleStyle(
                trackWidth = 54.dp,
                trackHeight = 30.dp,
                thumbSize = 24.dp,
                thumbPadding = 3.dp,
                checkedTrack = cs.primary.copy(alpha = 0.5f),
                uncheckedTrack = cs.onSurface.copy(alpha = 0.12f),
                checkedThumb = cs.primary,
                uncheckedThumb = cs.onSurface.copy(alpha = 0.6f),
                animationDuration = 200,
            ),
            chip = ChipStyle(
                shape = RoundedCornerShape(AppDimens.radiusXXXLarge),
                cornerRadius = AppDimens.radiusXXXLarge.value,
                selectedContainer = cs.primary,
                selectedContent = cs.onPrimary,
                unselectedContainer = if (tokens.glass.enabled) tokens.glass.background else cs.surface,
                unselectedContent = cs.onSurface,
                border = BorderStroke(1.dp, cs.outline),
                neuElevated = false,
            ),
            progress = ProgressStyle(
                color = cs.primary,
                trackColor = cs.outlineVariant,
                height = tokens.sizes.progressHeight,
                cornerRadius = tokens.sizes.progressHeight / 2,
            ),
            divider = DividerStyle(
                color = cs.outlineVariant,
                thickness = 1.dp,
            ),
            selection = SelectionStyle(
                size = 20.dp,
                cornerRadius = 2.dp,
                checkedColor = cs.primary,
                uncheckedBorderColor = cs.onSurfaceVariant,
                checkColor = cs.onPrimary,
                disabledAlpha = 0.38f,
            ),
            badge = BadgeStyle(
                container = cs.error,
                content = cs.onError,
                smallSize = 6.dp,
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 1.dp),
            ),
            iconButton = IconButtonStyle(
                touchSize = 48.dp,
                neuRaised = false,
                neuIntensity = tokens.neu.intensity,
            ),
        )
    }
}

/**
 * 新拟态皮肤：沿用 Unified 里已有的 if (neu) 分支参数。
 * 第二皮肤只验证契约，不重写组件结构。
 */
object NeumorphicUiStyle {
    fun build(tokens: UiTokens): UiStyle {
        val cs = tokens.colorScheme
        val fieldContainer = if (tokens.glass.enabled) tokens.glass.background else cs.background
        return UiStyle(
            id = "neumorphism",
            displayName = "新拟态",
            button = buildButtonStyle(tokens),
            card = CardStyle(
                shape = RoundedCornerShape(tokens.sizes.cardCornerRadius),
                cornerRadius = tokens.sizes.cardCornerRadius.value,
                contentPadding = PaddingValues(tokens.sizes.cardPadding),
                elevation = 0.dp,
                elevatedContainer = cs.surface,
                filledContainer = cs.surfaceVariant,
                outlinedContainer = cs.surface,
                glassContainer = tokens.glass.background,
                contentColor = cs.onSurface,
                border = null,
                neu = NeuSurfaceStyle(
                    enabled = true,
                    // 沿用批次60 以来卡片固定 MEDIUM 的分支参数，不因用户强度设置改变默认观感。
                    intensity = NeuDefaults.Intensity.MEDIUM,
                    insetOnPress = tokens.neu.inset,
                    glow = tokens.neu.glow,
                ),
            ),
            field = FieldStyle(
                shape = RoundedCornerShape(tokens.sizes.inputCornerRadius),
                cornerRadius = tokens.sizes.inputCornerRadius.value,
                containerColor = fieldContainer,
                focusedBorderColor = cs.primary,
                unfocusedBorderColor = Color.Transparent,
                errorBorderColor = cs.error,
                textColor = cs.onSurface,
                placeholderColor = cs.onSurfaceVariant,
                cursorColor = cs.primary,
                labelColor = cs.primary,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                neuInset = true,
                neuIntensity = NeuDefaults.Intensity.MEDIUM,
            ),
            toggle = ToggleStyle(
                trackWidth = 54.dp,
                trackHeight = 30.dp,
                thumbSize = 24.dp,
                thumbPadding = 3.dp,
                checkedTrack = cs.primary,
                uncheckedTrack = if (tokens.glass.enabled) tokens.glass.background else cs.surfaceVariant,
                checkedThumb = cs.onPrimary,
                uncheckedThumb = cs.onSurface.copy(alpha = 0.6f),
                animationDuration = tokens.motion.medium,
            ),
            chip = ChipStyle(
                shape = RoundedCornerShape(AppDimens.radiusXXXLarge),
                cornerRadius = AppDimens.radiusXXXLarge.value,
                selectedContainer = cs.primary.copy(alpha = 0.08f),
                selectedContent = cs.primary,
                unselectedContainer = if (tokens.glass.enabled) tokens.glass.background else cs.surface,
                unselectedContent = cs.onSurfaceVariant,
                border = null,
                neuElevated = true,
            ),
            progress = ProgressStyle(
                color = cs.primary,
                trackColor = if (tokens.glass.enabled) tokens.glass.background else cs.outlineVariant,
                height = tokens.sizes.progressHeight,
                cornerRadius = tokens.sizes.progressHeight / 2,
            ),
            divider = DividerStyle(
                color = cs.outlineVariant,
                thickness = 1.dp,
            ),
            selection = SelectionStyle(
                size = 20.dp,
                cornerRadius = 2.dp,
                checkedColor = cs.primary,
                uncheckedBorderColor = cs.onSurfaceVariant,
                checkColor = cs.onPrimary,
                disabledAlpha = 0.38f,
            ),
            badge = BadgeStyle(
                container = cs.error,
                content = cs.onError,
                smallSize = 6.dp,
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 1.dp),
            ),
            iconButton = IconButtonStyle(
                touchSize = 48.dp,
                neuRaised = true,
                neuIntensity = NeuDefaults.Intensity.LIGHT,
            ),
        )
    }
}

val LocalUiTokens = staticCompositionLocalOf { FallbackUiTokens }
val LocalUiStyle = staticCompositionLocalOf { DefaultUiStyle.build(FallbackUiTokens) }

/**
 * 皮肤 id 复用现有 StyleManager 的 currentStyle：
 * `default` → 默认，`neumorphism` → 新拟态。未知 id 回退默认，避免启动崩溃。
 *
 * 兼容旧开关：历史上组件读的是 `UIConfig.isNeumorphismEnabled()`，它未必与
 * currentStyle 同步（用户可在默认风格里单独打开新拟态）。这里两者取或，
 * 保证引入 Style 层后旧配置的观感不变。
 */
@Composable
fun rememberUiStyle(tokens: UiTokens): UiStyle {
    val styleName = StyleManager.getCurrentStyleName()
    return remember(styleName, tokens) {
        if (tokens.neu.enabled || styleName == "neumorphism") {
            NeumorphicUiStyle.build(tokens)
        } else {
            DefaultUiStyle.build(tokens)
        }
    }
}
