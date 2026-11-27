package com.UIN.Tool.plugin

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.ProgressBar
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView

/**
 * 原生插件可用的**宿主控件工厂**（9.txt 第 3 条）。
 *
 * 7.1.0 的 [UinTheme] 只提供了颜色/圆角/字号等设计令牌，插件仍需自己 `new Button()`、
 * 自己拼背景与内边距 —— 于是「完整测试」看起来是插件自绘，而不是宿主控件。
 * 这里把常用控件的构造收进宿主：插件只描述语义（卡片 / 主按钮 / 输入框 / 标签），
 * 具体圆角、描边、涟漪、深色适配全部由宿主按当前主题生成。
 *
 * 用法（Java）：
 * ```
 * LinearLayout card = UinViews.card(context, "标题", "副标题");
 * Button ok = UinViews.button(context, "确定", UinViews.BUTTON_PRIMARY);
 * ```
 */
object UinViews {

    const val BUTTON_PRIMARY = 0
    const val BUTTON_OUTLINE = 1
    const val BUTTON_TEXT = 2
    const val BUTTON_DESTRUCTIVE = 3

    /** 普通文本：插件只需要给内容、颜色与字号，内边距/字体留白由宿主统一。 */
    @JvmStatic
    fun text(context: Context, value: String, color: Int, sizePx: Float): TextView {
        return TextView(context).apply {
            text = value
            setTextColor(color)
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sizePx)
            includeFontPadding = false
        }
    }

    /** 卡片：surface 底 + 大圆角 + 细描边，标题左侧带主题色竖条。 */
    @JvmStatic
    fun card(context: Context, title: String, subtitle: String?): LinearLayout {
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = shapeWithStroke(
                UinTheme.getColorSurface(context),
                UinTheme.getColorDivider(context),
                UinTheme.getRadiusCard(context),
                1
            )
            val pad = UinTheme.getCardPadding(context)
            setPadding(pad, pad, pad, pad)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = UinTheme.dp(context, 12f)
            }
        }

        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val accent = View(context).apply {
            background = shape(UinTheme.getColorPrimary(context), 999)
        }
        header.addView(accent, LinearLayout.LayoutParams(UinTheme.dp(context, 3f), UinTheme.dp(context, 16f)))

        val titleView = text(
            context,
            title,
            UinTheme.getColorTextPrimary(context),
            UinTheme.getTextBodySize(context).toFloat()
        ).apply {
            typeface = Typeface.create(typeface, Typeface.BOLD)
        }
        val titleParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            leftMargin = UinTheme.dp(context, 8f)
        }
        header.addView(titleView, titleParams)
        card.addView(header)

        if (!subtitle.isNullOrEmpty()) {
            val sub = text(
                context,
                subtitle,
                UinTheme.getColorTextSecondary(context),
                UinTheme.getTextCaptionSize(context).toFloat()
            )
            val subParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = UinTheme.dp(context, 4f)
                bottomMargin = UinTheme.dp(context, 10f)
            }
            card.addView(sub, subParams)
        } else {
            card.addView(View(context), LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                UinTheme.dp(context, 10f)
            ))
        }
        return card
    }

    /**
     * 统一按钮：圆角、最小高度、点击涟漪、角色配色。
     *
     * [role] 取 [BUTTON_PRIMARY] / [BUTTON_OUTLINE] / [BUTTON_TEXT] / [BUTTON_DESTRUCTIVE]。
     */
    @JvmStatic
    fun button(context: Context, label: String, role: Int): Button {
        val primary = UinTheme.getColorPrimary(context)
        val onPrimary = UinTheme.getOnPrimary(context)
        val error = UinTheme.getColorError(context)
        val radius = UinTheme.getRadiusButton(context)

        return Button(context).apply {
            text = label
            isAllCaps = false
            setTextSize(TypedValue.COMPLEX_UNIT_PX, UinTheme.getTextBodySize(context).toFloat())
            gravity = Gravity.CENTER
            // 8.txt 第 4 条：系统 Button 默认带阴影、最小宽度与字体额外留白，
            // 会和宿主 Compose 按钮差一截。这里全部抹平，只保留自绘背景。
            stateListAnimator = null
            elevation = 0f
            minWidth = 0
            minimumWidth = 0
            minHeight = 0
            minimumHeight = UinTheme.getButtonHeight(context)
            includeFontPadding = false
            setPadding(
                UinTheme.dp(context, 14f),
                UinTheme.dp(context, 8f),
                UinTheme.dp(context, 14f),
                UinTheme.dp(context, 8f)
            )

            when (role) {
                BUTTON_PRIMARY -> {
                    setTextColor(onPrimary)
                    background = ripple(onPrimary, shape(primary, radius))
                }
                BUTTON_OUTLINE -> {
                    setTextColor(primary)
                    background = ripple(
                        primary,
                        shapeWithStroke(Color.TRANSPARENT, primary, radius, 1)
                    )
                }
                BUTTON_DESTRUCTIVE -> {
                    setTextColor(error)
                    background = ripple(
                        error,
                        shapeWithStroke(Color.TRANSPARENT, error, radius, 1)
                    )
                }
                else -> {
                    setTextColor(primary)
                    background = ripple(primary, shape(Color.TRANSPARENT, radius))
                }
            }
        }
    }

    /** 输入框：surfaceVariant 底 + 圆角 + 聚焦描边。 */
    @JvmStatic
    fun input(context: Context, hint: String, password: Boolean): EditText {
        val surfaceVariant = UinTheme.getColorSurfaceVariant(context)
        val divider = UinTheme.getColorDivider(context)
        val primary = UinTheme.getColorPrimary(context)
        val radius = UinTheme.getRadiusInput(context)

        return EditText(context).apply {
            this.hint = hint
            isSingleLine = !password
            setTextSize(TypedValue.COMPLEX_UNIT_PX, UinTheme.getTextBodySize(context).toFloat())
            setTextColor(UinTheme.getColorTextPrimary(context))
            setHintTextColor(UinTheme.getColorTextHint(context))
            setPadding(
                UinTheme.dp(context, 12f),
                UinTheme.dp(context, 10f),
                UinTheme.dp(context, 12f),
                UinTheme.dp(context, 10f)
            )
            background = shapeWithStroke(surfaceVariant, divider, radius, 1)
            setOnFocusChangeListener { view, hasFocus ->
                view.background = shapeWithStroke(
                    surfaceVariant,
                    if (hasFocus) primary else divider,
                    radius,
                    if (hasFocus) UinTheme.dp(context, 2f) else 1
                )
            }
        }
    }

    /** 小标签 / 徽标。 */
    @JvmStatic
    fun chip(context: Context, label: String, color: Int): TextView {
        return text(
            context,
            label,
            color,
            UinTheme.getTextCaptionSize(context).toFloat()
        ).apply {
            setPadding(
                UinTheme.dp(context, 10f),
                UinTheme.dp(context, 5f),
                UinTheme.dp(context, 10f),
                UinTheme.dp(context, 5f)
            )
            background = shapeWithStroke(alpha(color, 0.12f), color, 999, 1)
        }
    }

    /** 列表项：圆形首字母 + 标题/副标题 + 右侧状态；整行可点。 */
    @JvmStatic
    fun listItem(
        context: Context,
        avatar: String,
        title: String,
        subtitle: String,
        trailing: String,
        onClick: View.OnClickListener
    ): View {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(
                UinTheme.dp(context, 4f),
                UinTheme.dp(context, 8f),
                UinTheme.dp(context, 4f),
                UinTheme.dp(context, 8f)
            )
            background = ripple(
                UinTheme.getColorPrimary(context),
                shape(Color.TRANSPARENT, UinTheme.getRadiusSmall(context))
            )
            setOnClickListener(onClick)
        }

        val avatarView = text(
            context,
            avatar,
            UinTheme.getColorPrimary(context),
            UinTheme.getTextBodySize(context).toFloat()
        ).apply {
            gravity = Gravity.CENTER
            background = shape(UinTheme.getColorSurfaceVariant(context), 999)
        }
        row.addView(
            avatarView,
            LinearLayout.LayoutParams(UinTheme.dp(context, 40f), UinTheme.dp(context, 40f))
        )

        val textCol = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        val colParams = LinearLayout.LayoutParams(
            0,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            1f
        ).apply {
            leftMargin = UinTheme.dp(context, 12f)
        }
        row.addView(textCol, colParams)

        textCol.addView(
            text(
                context,
                title,
                UinTheme.getColorTextPrimary(context),
                UinTheme.getTextBodySize(context).toFloat()
            )
        )
        textCol.addView(
            text(
                context,
                subtitle,
                UinTheme.getColorTextSecondary(context),
                UinTheme.getTextCaptionSize(context).toFloat()
            )
        )

        row.addView(chip(context, trailing, UinTheme.getColorSuccess(context)))
        return row
    }

    /**
     * 复选：文字色 / 字号 / 勾选色全部跟宿主，插件不再自己 `new CheckBox` 后逐项调色。
     *
     * 10.txt 第 3 条：完整测试里的复选、开关、滑杆、进度、下拉、分段也要用宿主代码，
     * 否则「宿主控件」只覆盖到按钮和输入框，其余仍是系统默认灰。
     */
    @JvmStatic
    fun checkbox(context: Context, label: String): CheckBox {
        return CheckBox(context).apply {
            text = label
            setTextColor(UinTheme.getColorTextPrimary(context))
            setTextSize(TypedValue.COMPLEX_UNIT_PX, UinTheme.getTextBodySize(context))
            buttonTintList = ColorStateList.valueOf(UinTheme.getColorPrimary(context))
            includeFontPadding = false
            setPadding(
                UinTheme.dp(context, 4f),
                UinTheme.dp(context, 4f),
                UinTheme.dp(context, 4f),
                UinTheme.dp(context, 4f)
            )
        }
    }

    /** 开关：`toggle` 是 Java 关键字，方法名只能换一个。 */
    @JvmStatic
    fun toggle(context: Context, label: String): Switch {
        val primary = UinTheme.getColorPrimary(context)
        return Switch(context).apply {
            text = label
            setTextColor(UinTheme.getColorTextPrimary(context))
            setTextSize(TypedValue.COMPLEX_UNIT_PX, UinTheme.getTextBodySize(context))
            thumbTintList = ColorStateList.valueOf(primary)
            trackTintList = ColorStateList.valueOf(alpha(primary, 0.35f))
            includeFontPadding = false
            setPadding(
                UinTheme.dp(context, 4f),
                UinTheme.dp(context, 4f),
                UinTheme.dp(context, 4f),
                UinTheme.dp(context, 4f)
            )
        }
    }

    /** 横向滑杆：进度色 / 滑块色 / 轨道色与宿主一致。 */
    @JvmStatic
    fun slider(context: Context, max: Int, value: Int): SeekBar {
        val primary = UinTheme.getColorPrimary(context)
        return SeekBar(context).apply {
            this.max = max.coerceAtLeast(1)
            progress = value.coerceIn(0, this.max)
            progressTintList = ColorStateList.valueOf(primary)
            thumbTintList = ColorStateList.valueOf(primary)
            progressBackgroundTintList = ColorStateList.valueOf(UinTheme.getColorDivider(context))
            splitTrack = false
            minimumHeight = UinTheme.getButtonHeight(context)
            setPadding(
                UinTheme.dp(context, 2f),
                UinTheme.dp(context, 6f),
                UinTheme.dp(context, 2f),
                UinTheme.dp(context, 6f)
            )
        }
    }

    /** 横向进度条：与滑杆同一套颜色，高度取宿主令牌。 */
    @JvmStatic
    fun progress(context: Context, max: Int, value: Int): ProgressBar {
        return ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
            this.max = max.coerceAtLeast(1)
            progress = value.coerceIn(0, this.max)
            progressTintList = ColorStateList.valueOf(UinTheme.getColorPrimary(context))
            progressBackgroundTintList = ColorStateList.valueOf(UinTheme.getColorSurfaceVariant(context))
            minimumHeight = maxOf(UinTheme.dp(context, 6f), UinTheme.getProgressHeight(context))
        }
    }

    /** 下拉选择的回调（Java 侧：`new UinViews.OnItemSelected() { ... }`）。 */
    fun interface OnItemSelected {
        fun onSelected(index: Int)
    }

    /**
     * 下拉选择：**完全由宿主绘制**，不再用系统 `Spinner`。
     *
     * 11.txt 第 2 条：`Spinner` 即使换了文字色，展开层仍是系统灰底/系统阴影，
     * 插件里一眼就能看出「不是宿主控件」。这里用 `PopupWindow` 自绘：
     * 收起态是「当前值 + 箭头」的圆角行，展开态是 surface 底 + 圆角 + 主题色
     * 选中项，观感与宿主里的 UnifiedDropdownMenu 一致。
     *
     * 返回的是容器（`LinearLayout`），调用方直接 addView 即可。
     */
    @JvmStatic
    fun dropdown(
        context: Context,
        items: Array<String>,
        selectedIndex: Int,
        onSelected: OnItemSelected
    ): LinearLayout {
        val primary = UinTheme.getColorPrimary(context)
        val surface = UinTheme.getColorSurface(context)
        val surfaceVariant = UinTheme.getColorSurfaceVariant(context)
        val divider = UinTheme.getColorDivider(context)
        val textPrimary = UinTheme.getColorTextPrimary(context)
        val textSecondary = UinTheme.getColorTextSecondary(context)
        val bodySize = UinTheme.getTextBodySize(context)
        val radius = UinTheme.getRadiusInput(context)
        val padH = UinTheme.dp(context, 12f)
        val padV = UinTheme.dp(context, 10f)

        var current = if (items.isEmpty()) -1 else selectedIndex.coerceIn(0, items.size - 1)

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = ripple(
                alpha(primary, 0.12f),
                shapeWithStroke(surfaceVariant, divider, radius, 1)
            )
            setPadding(padH, padV, padH, padV)
            isClickable = true
            isFocusable = true
        }

        val valueView = text(
            context,
            items.getOrElse(current) { "" },
            textPrimary,
            bodySize.toFloat()
        ).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val arrow = text(context, "▾", textSecondary, bodySize.toFloat()).apply {
            setPadding(UinTheme.dp(context, 6f), 0, 0, 0)
        }
        container.addView(valueView)
        container.addView(arrow)

        container.setOnClickListener {
            val menu = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                background = shapeWithStroke(surface, divider, radius, 1)
                setPadding(0, UinTheme.dp(context, 4f), 0, UinTheme.dp(context, 4f))
            }
            val popup = PopupWindow(
                menu,
                container.width.coerceAtLeast(UinTheme.dp(context, 120f)),
                ViewGroup.LayoutParams.WRAP_CONTENT,
                true
            ).apply {
                isOutsideTouchable = true
                isFocusable = true
                setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                elevation = UinTheme.dp(context, 8f).toFloat()
            }
            items.forEachIndexed { index, item ->
                val row = text(
                    context,
                    item,
                    if (index == current) primary else textPrimary,
                    bodySize.toFloat()
                ).apply {
                    setPadding(padH, UinTheme.dp(context, 10f), padH, UinTheme.dp(context, 10f))
                    background = ripple(
                        alpha(primary, 0.12f),
                        shape(
                            if (index == current) alpha(primary, 0.10f) else Color.TRANSPARENT,
                            0
                        )
                    )
                    setOnClickListener {
                        current = index
                        valueView.text = item
                        valueView.setTextColor(textPrimary)
                        popup.dismiss()
                        onSelected.onSelected(index)
                    }
                }
                menu.addView(
                    row,
                    LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                )
            }
            popup.showAsDropDown(container, 0, UinTheme.dp(context, 4f))
        }
        return container
    }

    /** 分段选择回调（Java 侧可直接用 lambda：`i -> { ... }`）。 */
    fun interface OnSegmentSelected {
        fun onSelected(index: Int)
    }

    /**
     * 分段控件：外层圆角胶囊，选中项用 surface 底，其余透明。
     *
     * 返回的容器由调用方按需加进卡片；点击时宿主负责切换选中态并回调。
     */
    @JvmStatic
    fun segmented(
        context: Context,
        options: Array<String>,
        selectedIndex: Int,
        onSelected: OnSegmentSelected
    ): LinearLayout {
        val container = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            background = shape(UinTheme.getColorSurfaceVariant(context), 999)
            val p = UinTheme.dp(context, 3f)
            setPadding(p, p, p, p)
        }
        val items = mutableListOf<TextView>()
        options.forEachIndexed { index, option ->
            val item = text(
                context,
                option,
                if (index == selectedIndex) {
                    UinTheme.getColorTextPrimary(context)
                } else {
                    UinTheme.getColorTextSecondary(context)
                },
                UinTheme.getTextCaptionSize(context).toFloat()
            ).apply {
                gravity = Gravity.CENTER
                setPadding(
                    UinTheme.dp(context, 12f),
                    UinTheme.dp(context, 6f),
                    UinTheme.dp(context, 12f),
                    UinTheme.dp(context, 6f)
                )
                background = shape(
                    if (index == selectedIndex) UinTheme.getColorSurface(context) else Color.TRANSPARENT,
                    999
                )
                setOnClickListener {
                    items.forEachIndexed { i, view ->
                        val active = i == index
                        view.setTextColor(
                            if (active) {
                                UinTheme.getColorTextPrimary(context)
                            } else {
                                UinTheme.getColorTextSecondary(context)
                            }
                        )
                        view.background = shape(
                            if (active) UinTheme.getColorSurface(context) else Color.TRANSPARENT,
                            999
                        )
                    }
                    onSelected.onSelected(index)
                }
            }
            items.add(item)
            container.addView(
                item,
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            )
        }
        return container
    }

    /**
     * 1dp 分隔线：颜色与高度都取宿主令牌，插件不再自己 `new View` 调色。
     */
    @JvmStatic
    fun divider(context: Context): View {
        return View(context).apply {
            setBackgroundColor(UinTheme.getColorDivider(context))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                maxOf(1, UinTheme.dp(context, 1f))
            )
        }
    }

    /** 纯色圆角底。 */
    @JvmStatic
    fun shape(fill: Int, radius: Int): GradientDrawable {
        return GradientDrawable().apply {
            setColor(fill)
            cornerRadius = radius.toFloat()
        }
    }

    /** 圆角底 + 描边。 */
    @JvmStatic
    fun shapeWithStroke(fill: Int, stroke: Int, radius: Int, strokeWidth: Int): GradientDrawable {
        return shape(fill, radius).apply {
            setStroke(maxOf(1, strokeWidth), stroke)
        }
    }

    /** 统一的点击涟漪：content 外面再包一层 RippleDrawable。 */
    @JvmStatic
    fun ripple(color: Int, content: Drawable): Drawable {
        return RippleDrawable(ColorStateList.valueOf(alpha(color, 0.18f)), content, null)
    }

    /** 按比例调整 alpha。 */
    @JvmStatic
    fun alpha(color: Int, factor: Float): Int {
        return Color.argb(
            Math.round(255 * factor),
            Color.red(color),
            Color.green(color),
            Color.blue(color)
        )
    }

    /** 与 [UinTheme.dp] 同口径，方便插件只记一个入口。 */
    @JvmStatic
    fun dp(context: Context, value: Float): Int = UinTheme.dp(context, value)
}
