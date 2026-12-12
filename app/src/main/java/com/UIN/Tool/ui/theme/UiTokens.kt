// app/src/main/java/com/UIN/Tool/ui/theme/UiTokens.kt
package com.UIN.Tool.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes as M3Shapes
import androidx.compose.material3.Typography as M3Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.UIN.Tool.ui.components.unified.NeuDefaults
import com.UIN.Tool.utils.UIConfig

/**
 * 8.2.0 UI 完整框架：Token 层。
 *
 * 这一层只描述「设计值」，不描述任何具体组件。组件通过 [LocalUiTokens] 读取，
 * 皮肤通过 [UiStyle] 读取。默认值全部来自现有 UIConfig / AppColors / AppDimens，
 * 因此引入本层不会改变默认观感。
 */
@Immutable
data class UiSemanticColors(
    val success: Color,
    val warning: Color,
    val info: Color,
)

@Immutable
data class UiSpacing(
    val small: Dp,
    val medium: Dp,
    val large: Dp,
)

@Immutable
data class UiSizes(
    val buttonHeight: Dp,
    val buttonMinWidth: Dp,
    val buttonCornerRadius: Dp,
    val buttonElevation: Dp,
    val cardCornerRadius: Dp,
    val cardPadding: Dp,
    val dialogCornerRadius: Dp,
    val inputCornerRadius: Dp,
    val inputHeight: Dp,
    val iconSmall: Dp,
    val iconMedium: Dp,
    val iconLarge: Dp,
    val progressHeight: Dp,
)

@Immutable
data class UiMotion(
    val fast: Int,
    val medium: Int,
    val slow: Int,
)

@Immutable
data class UiGlass(
    val enabled: Boolean,
    val background: Color,
    val translucentAlpha: Float,
)

@Immutable
data class UiNeuTokens(
    val enabled: Boolean,
    val intensity: NeuDefaults.Intensity,
    val inset: Boolean,
    val glow: Boolean,
)

@Immutable
data class UiTokens(
    val colorScheme: ColorScheme,
    val typography: M3Typography,
    val shapes: M3Shapes,
    val semantic: UiSemanticColors,
    val spacing: UiSpacing,
    val sizes: UiSizes,
    val motion: UiMotion,
    val glass: UiGlass,
    val neu: UiNeuTokens,
    val isDark: Boolean,
)

/**
 * 从当前主题快照构建 Token。
 *
 * 必须在 `MaterialTheme` 内容里调用：`AppColors` 的部分 getter 会读
 * `MaterialTheme.colorScheme`，在外面调用会拿到外层主题。
 */
@Composable
fun rememberUiTokens(
    colorScheme: ColorScheme,
    typography: M3Typography,
    shapes: M3Shapes,
    isDark: Boolean,
): UiTokens {
    val glassEnabled = AppColors.glassEnabled()
    val glassBackground = if (glassEnabled) AppColors.glassBackground() else colorScheme.surface
    val translucentAlpha = AppColors.translucentAlpha()
    val success = AppColors.success()
    val warning = AppColors.warning()
    val info = AppColors.info()

    val neuEnabled = UIConfig.isInitialized() && UIConfig.isNeumorphismEnabled()
    val neuIntensity = NeuDefaults.currentIntensity()
    val neuInset = UIConfig.isInitialized() && UIConfig.isNeumorphismInsetEnabled()
    val neuGlow = UIConfig.isInitialized() && UIConfig.isNeumorphismGlowEnabled()

    val spacing = UiSpacing(
        small = AppDimens.spacingSmall,
        medium = AppDimens.spacingMedium,
        large = AppDimens.spacingLarge,
    )
    val sizes = UiSizes(
        buttonHeight = AppDimens.buttonHeight,
        buttonMinWidth = AppDimens.buttonMinWidth,
        buttonCornerRadius = AppDimens.buttonCornerRadius,
        buttonElevation = AppDimens.buttonElevation,
        cardCornerRadius = AppDimens.cardCornerRadius,
        cardPadding = AppDimens.cardPadding,
        dialogCornerRadius = AppDimens.dialogCornerRadius,
        inputCornerRadius = AppDimens.inputCornerRadius,
        inputHeight = AppDimens.inputHeight,
        iconSmall = AppDimens.iconSmall,
        iconMedium = AppDimens.iconMedium,
        iconLarge = AppDimens.iconLarge,
        progressHeight = AppDimens.progressHeight,
    )

    val animationSpeed = if (UIConfig.isInitialized()) UIConfig.getAnimationSpeed() else "medium"
    val baseDuration = when (animationSpeed) {
        "fast" -> 180
        "slow" -> 450
        else -> 300
    }
    val motion = UiMotion(
        fast = (baseDuration * 0.6f).toInt(),
        medium = baseDuration,
        slow = (baseDuration * 1.5f).toInt(),
    )

    return remember(
        colorScheme,
        typography,
        shapes,
        isDark,
        glassEnabled,
        glassBackground,
        translucentAlpha,
        success,
        warning,
        info,
        neuEnabled,
        neuIntensity,
        neuInset,
        neuGlow,
        spacing,
        sizes,
        motion,
    ) {
        UiTokens(
            colorScheme = colorScheme,
            typography = typography,
            shapes = shapes,
            semantic = UiSemanticColors(success, warning, info),
            spacing = spacing,
            sizes = sizes,
            motion = motion,
            glass = UiGlass(glassEnabled, glassBackground, translucentAlpha),
            neu = UiNeuTokens(neuEnabled, neuIntensity, neuInset, neuGlow),
            isDark = isDark,
        )
    }
}

/**
 * 没有 `UINToolTheme` 包裹时的兜底 Token（预览、独立弹窗、测试）。
 * 颜色用浅色主题，尺寸用 UIConfig 默认值。
 */
val FallbackUiTokens = UiTokens(
    colorScheme = LightColorScheme,
    typography = Typography,
    shapes = Shapes,
    semantic = UiSemanticColors(
        success = Color(0xFF4CAF50),
        warning = Color(0xFFFF9800),
        info = Color(0xFF2196F3),
    ),
    spacing = UiSpacing(4.dp, 8.dp, 12.dp),
    sizes = UiSizes(
        buttonHeight = 44.dp,
        buttonMinWidth = 80.dp,
        buttonCornerRadius = 12.dp,
        buttonElevation = 2.dp,
        cardCornerRadius = 16.dp,
        cardPadding = 16.dp,
        dialogCornerRadius = 20.dp,
        inputCornerRadius = 8.dp,
        inputHeight = 48.dp,
        iconSmall = 16.dp,
        iconMedium = 20.dp,
        iconLarge = 24.dp,
        progressHeight = 4.dp,
    ),
    motion = UiMotion(180, 300, 450),
    glass = UiGlass(false, LightColorScheme.surface, 0.5f),
    neu = UiNeuTokens(false, NeuDefaults.Intensity.MEDIUM, true, true),
    isDark = false,
)
