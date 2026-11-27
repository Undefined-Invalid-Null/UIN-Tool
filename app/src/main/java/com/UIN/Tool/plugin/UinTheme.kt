package com.UIN.Tool.plugin

import android.content.Context
import android.graphics.Color
import com.UIN.Tool.utils.UIConfig

/**
 * 原生插件主题接口（7.1.0 / B3）。
 *
 * 目的只有一个：原生插件不再自己抄一份色值。
 * 所有值都来自用户当前的主题与风格，切主题后重新取即可得到新值。
 *
 * 用法（Java）：
 * ```java
 * int surface = UinTheme.getColorSurface(context);
 * int radius = UinTheme.getRadiusCard(context);
 * int padding = UinTheme.getSpaceMedium(context);
 * textView.setTextSize(TypedValue.COMPLEX_UNIT_PX, UinTheme.getTextBody(context));
 * ```
 *
 * 注意：这里的尺寸已经换算成 **px**，直接传给 setPadding / setTextSize(PX, ...)。
 * 拿不到 UIConfig（插件编辑器里脱离宿主预览）时返回与宿主默认主题一致的兜底值。
 *
 * `host-sdk.jar` 是公开 API，方法签名冻结，只增不改（见方案附录 A.4）。
 */
object UinTheme {

    // ==================== 深色判定 ====================

    @JvmStatic
    fun isDark(context: Context): Boolean = try {
        if (UIConfig.isInitialized()) UIConfig.shouldUseDarkTheme() else fallbackDark(context)
    } catch (e: Exception) {
        fallbackDark(context)
    }

    private fun fallbackDark(context: Context): Boolean {
        val mode = context.resources.configuration.uiMode and
            android.content.res.Configuration.UI_MODE_NIGHT_MASK
        return mode == android.content.res.Configuration.UI_MODE_NIGHT_YES
    }

    // ==================== 颜色 ====================

    @JvmStatic fun getColorPrimary(context: Context): Int = color(context, "primary", 0xFF37474F.toInt())
    @JvmStatic fun getColorPrimaryDark(context: Context): Int = color(context, "primary_dark", 0xFF263238.toInt())
    @JvmStatic fun getColorPrimaryLight(context: Context): Int = color(context, "primary_light", 0xFF62757F.toInt())
    @JvmStatic fun getColorAccent(context: Context): Int = color(context, "accent", 0xFF00BCD4.toInt())
    @JvmStatic fun getColorSuccess(context: Context): Int = color(context, "success", 0xFF4CAF50.toInt())
    @JvmStatic fun getColorWarning(context: Context): Int = color(context, "warning", 0xFFFF9800.toInt())
    @JvmStatic fun getColorError(context: Context): Int = color(context, "error", 0xFFF44336.toInt())
    @JvmStatic fun getColorInfo(context: Context): Int = color(context, "info", 0xFF2196F3.toInt())
    @JvmStatic fun getColorTextPrimary(context: Context): Int = color(context, "text_primary", 0xFF1A1A1A.toInt())
    @JvmStatic fun getColorTextSecondary(context: Context): Int = color(context, "text_secondary", 0xFF5F6368.toInt())
    @JvmStatic fun getColorTextHint(context: Context): Int = color(context, "text_hint", 0xFF9AA0A6.toInt())
    @JvmStatic fun getColorBackground(context: Context): Int = color(context, "background", 0xFFF5F6F8.toInt())
    @JvmStatic fun getColorSurface(context: Context): Int = color(context, "surface", 0xFFFFFFFF.toInt())
    @JvmStatic fun getColorSurfaceVariant(context: Context): Int = color(context, "surface_variant", 0xFFEEF1F4.toInt())
    @JvmStatic fun getColorDivider(context: Context): Int = color(context, "divider", 0xFFE0E3E7.toInt())
    @JvmStatic fun getColorDisabled(context: Context): Int = color(context, "disabled", 0xFFBDBDBD.toInt())

    /** 主色上的文字颜色：按亮度自动选黑/白，避免浅色主题下白字看不清。 */
    @JvmStatic
    fun getOnPrimary(context: Context): Int {
        val primary = getColorPrimary(context)
        val luminance = (0.299 * Color.red(primary) + 0.587 * Color.green(primary) + 0.114 * Color.blue(primary)) / 255.0
        return if (luminance > 0.6) 0xFF1A1A1A.toInt() else Color.WHITE
    }

    private fun color(context: Context, key: String, fallback: Int): Int = try {
        if (UIConfig.isInitialized()) {
            UIConfig.getColorForMode(key, UIConfig.shouldUseDarkTheme())
        } else {
            fallback
        }
    } catch (e: Exception) {
        fallback
    }

    // ==================== 圆角（px） ====================

    @JvmStatic fun getRadiusButton(context: Context): Int = shape(context, "buttonCornerRadius", 12f)
    @JvmStatic fun getRadiusCard(context: Context): Int = shape(context, "cardCornerRadius", 16f)
    @JvmStatic fun getRadiusInput(context: Context): Int = shape(context, "inputCornerRadius", 8f)
    @JvmStatic fun getRadiusSmall(context: Context): Int = shape(context, "cornerRadiusSmall", 8f)
    @JvmStatic fun getRadiusMedium(context: Context): Int = shape(context, "cornerRadiusMedium", 12f)
    @JvmStatic fun getRadiusLarge(context: Context): Int = shape(context, "cornerRadiusLarge", 16f)

    // ==================== 字号（px，已含字体缩放） ====================

    @JvmStatic fun getTextTitleSize(context: Context): Float = sp(context, "titleTextSize", 20f)
    @JvmStatic fun getTextSectionSize(context: Context): Float = sp(context, "sectionTitleTextSize", 18f)
    @JvmStatic fun getTextBodySize(context: Context): Float = sp(context, "bodyTextSize", 14f)
    @JvmStatic fun getTextCaptionSize(context: Context): Float = sp(context, "captionTextSize", 12f)

    // ==================== 间距（px） ====================

    @JvmStatic fun getSpaceSmall(context: Context): Int = size(context, "spacingSmall", 4f)
    @JvmStatic fun getSpaceMedium(context: Context): Int = size(context, "spacingMedium", 8f)
    @JvmStatic fun getSpaceLarge(context: Context): Int = size(context, "spacingLarge", 16f)
    @JvmStatic fun getCardPadding(context: Context): Int = size(context, "cardPadding", 16f)
    @JvmStatic fun getButtonHeight(context: Context): Int = size(context, "buttonHeight", 44f)
    @JvmStatic fun getProgressHeight(context: Context): Int = size(context, "progressHeight", 4f)

    // ==================== 通用换算 ====================

    @JvmStatic
    fun dp(context: Context, value: Float): Int = Math.round(value * context.resources.displayMetrics.density)

    private fun shape(context: Context, key: String, fallback: Float): Int = try {
        val value = if (UIConfig.isInitialized()) UIConfig.getShape(key) else fallback
        dp(context, value)
    } catch (e: Exception) {
        dp(context, fallback)
    }

    private fun size(context: Context, key: String, fallback: Float): Int = try {
        val value = if (UIConfig.isInitialized()) UIConfig.getSize(key) else fallback
        dp(context, value)
    } catch (e: Exception) {
        dp(context, fallback)
    }

    private fun sp(context: Context, key: String, fallback: Float): Float = try {
        val value = if (UIConfig.isInitialized()) UIConfig.getSize(key) else fallback
        value * context.resources.displayMetrics.scaledDensity
    } catch (e: Exception) {
        fallback * context.resources.displayMetrics.scaledDensity
    }
}
