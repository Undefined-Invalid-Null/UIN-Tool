// app/src/main/java/com/UIN/Tool/ui/theme/NeumorphicSkin.kt
package com.UIN.Tool.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.UIN.Tool.ui.components.unified.NeuDefaults
import com.UIN.Tool.ui.components.unified.neuInset
import com.UIN.Tool.ui.components.unified.neuRaised
import com.UIN.Tool.utils.UIConfig

/**
 * 新拟态皮肤：完整自绘。
 *
 * 与默认皮肤同级：默认皮肤用 Material3 的完整组件，这里用本项目手写的
 * 表面、内凹、开关、复选、单选与进度。Unified 只传规格，不参与绘制。
 */
object NeumorphicSkin : UiSkin {
    override val id: String = "neumorphism"
    override val displayName: String = "新拟态"

    @Composable
    override fun RenderButton(spec: ButtonSpec, content: @Composable () -> Unit) {
        Box(
            modifier = spec.modifier
                .then(spec.neuModifier)
                .defaultMinSize(minHeight = spec.minHeight, minWidth = spec.minWidth)
                .minimumInteractiveComponentSize()
                .clip(spec.shape)
                .then(if (spec.border != null) Modifier.border(spec.border, spec.shape) else Modifier)
                .background(spec.container, spec.shape)
                .clickable(
                    enabled = spec.enabled,
                    interactionSource = spec.interactionSource,
                    indication = LocalIndication.current,
                    role = Role.Button,
                    onClick = spec.onClick
                )
                .padding(horizontal = 16.dp, vertical = 0.dp),
            contentAlignment = Alignment.Center
        ) {
            content()
        }
    }

    @Composable
    override fun RenderCard(spec: CardSpec, content: @Composable ColumnScope.() -> Unit) {
        val isPressed by spec.interactionSource.collectIsPressedAsState()
        val neuModifier = if (spec.neu.enabled) {
            if (spec.neu.insetOnPress && isPressed) {
                Modifier.neuInset(
                    spec.shape,
                    spec.isDark,
                    spec.neu.intensity,
                    cornerRadius = spec.cornerRadius.dp,
                    backgroundColor = Color.Transparent
                )
            } else {
                Modifier.neuRaised(
                    spec.shape,
                    spec.isDark,
                    spec.neu.intensity,
                    cornerRadius = spec.cornerRadius.dp,
                    backgroundColor = Color.Transparent
                )
            }
        } else {
            Modifier.shadow(spec.elevation, spec.shape, clip = false)
        }
        Box(
            modifier = spec.modifier
                .then(neuModifier)
                .clip(spec.shape)
                .background(if (spec.neu.enabled) spec.neuContainer else spec.container, spec.shape)
                .then(if (spec.border != null) Modifier.border(spec.border, spec.shape) else Modifier)
                .then(spec.behaviorModifier)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(spec.contentPadding),
                content = content
            )
        }
    }

    @Composable
    override fun RenderTextField(spec: TextFieldSpec) {
        var isFocused by remember { mutableStateOf(false) }
        val neu = spec.style.neuInset
        val isDark = UIConfig.shouldUseDarkTheme()
        val borderColor = when {
            spec.error != null -> spec.style.errorBorderColor
            isFocused -> spec.style.focusedBorderColor
            else -> spec.style.unfocusedBorderColor
        }

        Column(modifier = spec.modifier) {
            if (spec.label != null) {
                Text(
                    text = spec.label,
                    color = spec.style.labelColor,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (neu) Modifier.neuInset(
                            spec.shape,
                            isDark,
                            spec.style.neuIntensity,
                            cornerRadius = spec.style.cornerRadius.dp
                        ) else Modifier
                    )
                    .clip(spec.shape)
                    .background(spec.containerColor, spec.shape)
                    .then(
                        if (neu) Modifier
                        else Modifier.border(
                            BorderStroke(if (spec.error != null) 1.5.dp else 1.dp, borderColor),
                            spec.shape
                        )
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spec.style.contentPadding),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (spec.leadingIcon != null) {
                        Icon(
                            spec.leadingIcon,
                            contentDescription = null,
                            tint = spec.style.placeholderColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                    }
                    BasicTextField(
                        value = spec.value,
                        onValueChange = spec.onValueChange,
                        modifier = Modifier
                            .weight(1f)
                            .onFocusChanged { isFocused = it.isFocused }
                            .then(spec.focusModifier),
                        textStyle = spec.textStyle ?: TextStyle(color = spec.style.textColor, fontSize = 15.sp),
                        singleLine = spec.singleLine,
                        maxLines = spec.maxLines ?: if (spec.singleLine) 1 else Int.MAX_VALUE,
                        enabled = spec.enabled,
                        readOnly = spec.readOnly,
                        keyboardOptions = spec.keyboardOptions,
                        keyboardActions = spec.keyboardActions,
                        cursorBrush = SolidColor(spec.style.cursorColor),
                        visualTransformation = spec.visualTransformation,
                        decorationBox = { innerTextField ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (spec.value.isEmpty() && spec.placeholder != null) {
                                    Text(
                                        text = spec.placeholder,
                                        color = spec.style.placeholderColor,
                                        fontSize = 15.sp
                                    )
                                }
                                innerTextField()
                            }
                        }
                    )
                    spec.trailingContent?.invoke()
                }
            }
            if (spec.error != null || spec.supportingText != null) {
                Text(
                    text = spec.error ?: spec.supportingText ?: "",
                    color = if (spec.error != null) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(start = 16.dp, top = 4.dp)
                )
            }
        }
    }

    @Composable
    override fun RenderTextFieldValue(spec: TextFieldValueSpec) {
        var isFocused by remember { mutableStateOf(false) }
        val neu = spec.style.neuInset
        val isDark = UIConfig.shouldUseDarkTheme()
        val borderColor = if (isFocused) spec.style.focusedBorderColor else spec.style.unfocusedBorderColor

        Column(modifier = spec.modifier) {
            if (spec.label != null) {
                Text(
                    text = spec.label,
                    color = spec.style.labelColor,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (neu) Modifier.neuInset(
                            spec.shape,
                            isDark,
                            spec.style.neuIntensity,
                            cornerRadius = spec.style.cornerRadius.dp
                        ) else Modifier
                    )
                    .clip(spec.shape)
                    .background(spec.containerColor, spec.shape)
                    .then(
                        if (neu) Modifier
                        else Modifier.border(BorderStroke(1.dp, borderColor), spec.shape)
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spec.style.contentPadding),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BasicTextField(
                        value = spec.value,
                        onValueChange = spec.onValueChange,
                        modifier = Modifier
                            .weight(1f)
                            .onFocusChanged { isFocused = it.isFocused }
                            .then(spec.focusModifier),
                        textStyle = spec.textStyle ?: TextStyle(color = spec.style.textColor, fontSize = 15.sp),
                        singleLine = spec.singleLine,
                        maxLines = spec.maxLines ?: if (spec.singleLine) 1 else Int.MAX_VALUE,
                        enabled = spec.enabled,
                        readOnly = spec.readOnly,
                        keyboardOptions = spec.keyboardOptions,
                        keyboardActions = spec.keyboardActions,
                        cursorBrush = SolidColor(spec.style.cursorColor),
                        decorationBox = { innerTextField ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (spec.value.text.isEmpty() && spec.placeholder != null) {
                                    Text(
                                        text = spec.placeholder,
                                        color = spec.style.placeholderColor,
                                        fontSize = 15.sp
                                    )
                                }
                                innerTextField()
                            }
                        }
                    )
                }
            }
        }
    }

    @Composable
    override fun RenderSwitch(spec: SwitchSpec) {
        AppColors.glassEnabled()

        val trackColor by animateColorAsState(
            targetValue = if (spec.checked) spec.style.checkedTrack else spec.style.uncheckedTrack,
            animationSpec = tween(spec.style.animationDuration),
            label = "switch_track"
        )
        val thumbColor by animateColorAsState(
            targetValue = if (spec.checked) spec.style.checkedThumb else spec.style.uncheckedThumb,
            animationSpec = tween(spec.style.animationDuration),
            label = "switch_thumb"
        )
        val trackRadius = spec.style.trackHeight / 2
        val thumbOffset = spec.style.trackWidth - spec.style.thumbSize - spec.style.thumbPadding * 2
        val thumbOffsetDp by animateFloatAsState(
            targetValue = if (spec.checked) thumbOffset.value else 0f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            ),
            label = "switch_offset"
        )

        Box(
            modifier = spec.modifier
                .minimumInteractiveComponentSize()
                .alpha(if (spec.enabled) 1f else 0.38f)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = spec.enabled,
                    role = Role.Switch,
                    onClick = { spec.onCheckedChange(!spec.checked) }
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(spec.style.trackWidth, spec.style.trackHeight)
                    .clip(RoundedCornerShape(trackRadius))
                    .background(trackColor, RoundedCornerShape(trackRadius)),
                contentAlignment = Alignment.CenterStart
            ) {
                Box(
                    modifier = Modifier
                        .offset(x = thumbOffsetDp.dp)
                        .padding(spec.style.thumbPadding)
                        .size(spec.style.thumbSize)
                        .background(thumbColor, CircleShape)
                )
            }
        }
    }

    @Composable
    override fun RenderCheckbox(spec: SelectionSpec) {
        val interactionSource = remember { MutableInteractionSource() }
        val boxColor by animateColorAsState(
            targetValue = if (spec.checked) spec.style.checkedColor else Color.Transparent,
            animationSpec = tween(150),
            label = "checkbox_background"
        )
        val shape = RoundedCornerShape(spec.style.cornerRadius)
        Box(
            modifier = spec.modifier
                .minimumInteractiveComponentSize()
                .clip(CircleShape)
                .alpha(if (spec.enabled) 1f else spec.style.disabledAlpha)
                .clickable(
                    interactionSource = interactionSource,
                    indication = LocalIndication.current,
                    enabled = spec.enabled && spec.onCheckedChange != null,
                    role = Role.Checkbox,
                    onClick = { spec.onCheckedChange?.invoke(!spec.checked) }
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(spec.style.size)
                    .clip(shape)
                    .background(boxColor, shape)
                    .border(
                        BorderStroke(
                            2.dp,
                            if (spec.checked) Color.Transparent else spec.style.uncheckedBorderColor
                        ),
                        shape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (spec.checked) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = spec.style.checkColor,
                        modifier = Modifier.size(spec.style.size * 0.7f)
                    )
                }
            }
        }
    }

    @Composable
    override fun RenderRadioButton(spec: RadioSpec) {
        val interactionSource = remember { MutableInteractionSource() }
        val ringColor by animateColorAsState(
            targetValue = if (spec.selected) spec.style.checkedColor else spec.style.uncheckedBorderColor,
            animationSpec = tween(150),
            label = "radio_ring"
        )
        Box(
            modifier = spec.modifier
                .minimumInteractiveComponentSize()
                .clip(CircleShape)
                .alpha(if (spec.enabled) 1f else spec.style.disabledAlpha)
                .clickable(
                    interactionSource = interactionSource,
                    indication = LocalIndication.current,
                    enabled = spec.enabled && spec.onClick != null,
                    role = Role.RadioButton,
                    onClick = { spec.onClick?.invoke() }
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(spec.style.size)
                    .clip(CircleShape)
                    .border(BorderStroke(2.dp, ringColor), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (spec.selected) {
                    Box(
                        modifier = Modifier
                            .size(spec.style.size * 0.5f)
                            .clip(CircleShape)
                            .background(spec.style.checkedColor)
                    )
                }
            }
        }
    }

    @Composable
    override fun RenderChip(spec: ChipSpec, leadingIcon: @Composable (() -> Unit)?) {
        val isDark = UIConfig.shouldUseDarkTheme()
        val bgColor = if (spec.selected) spec.style.selectedContainer else spec.style.unselectedContainer
        val textColor = if (spec.selected) spec.style.selectedContent else spec.style.unselectedContent
        Box(
            modifier = spec.modifier
                .then(
                    if (spec.style.neuElevated && !spec.selected) Modifier.neuRaised(
                        spec.style.shape,
                        isDark,
                        NeuDefaults.Intensity.LIGHT,
                        spec.style.cornerRadius.dp,
                        backgroundColor = Color.Transparent
                    ) else Modifier
                )
                .clip(spec.style.shape)
                .background(bgColor)
                .then(
                    if (!spec.style.neuElevated && !spec.selected && spec.style.border != null) {
                        Modifier.border(spec.style.border, spec.style.shape)
                    } else Modifier
                )
                .alpha(if (spec.enabled) 1f else 0.5f)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = LocalIndication.current,
                    enabled = spec.enabled,
                    role = Role.Button,
                    onClick = spec.onClick
                )
                .padding(horizontal = 12.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center
            ) {
                if (leadingIcon != null) {
                    Box(contentAlignment = Alignment.Center) { leadingIcon() }
                }
                Text(
                    text = spec.label,
                    fontSize = AppDimens.captionTextSize.sp,
                    color = textColor
                )
            }
        }
    }

    @Composable
    override fun RenderIconButton(spec: IconButtonSpec, content: @Composable () -> Unit) {
        val isDark = UIConfig.shouldUseDarkTheme()
        val pressMod: Modifier = if (spec.onLongClick != null) {
            Modifier.combinedClickable(
                interactionSource = spec.interactionSource,
                indication = LocalIndication.current,
                enabled = spec.enabled,
                role = Role.Button,
                onClick = spec.onClick,
                onLongClick = spec.onLongClick
            )
        } else {
            Modifier.clickable(
                interactionSource = spec.interactionSource,
                indication = LocalIndication.current,
                enabled = spec.enabled,
                role = Role.Button,
                onClick = spec.onClick
            )
        }

        if (spec.style.neuRaised) {
            val surfaceColor = neuSurfaceFill()
            Box(
                modifier = spec.modifier
                    .neuRaised(
                        CircleShape,
                        isDark,
                        spec.style.neuIntensity,
                        cornerRadius = 20.dp,
                        backgroundColor = Color.Transparent
                    )
                    .clip(CircleShape)
                    .background(
                        if (spec.enabled) surfaceColor else surfaceColor.copy(alpha = 0.6f),
                        CircleShape
                    )
                    .then(pressMod)
                    .padding(8.dp),
                contentAlignment = Alignment.Center
            ) {
                content()
            }
        } else {
            Box(
                modifier = spec.modifier
                    .defaultMinSize(minWidth = spec.style.touchSize, minHeight = spec.style.touchSize)
                    .clip(CircleShape)
                    .then(pressMod),
                contentAlignment = Alignment.Center
            ) {
                content()
            }
        }
    }

    @Composable
    override fun RenderMenuItem(spec: MenuItemSpec) {
        DropdownMenuItem(
            text = spec.text,
            onClick = spec.onClick,
            modifier = spec.modifier,
            leadingIcon = spec.leadingIcon,
            trailingIcon = spec.trailingIcon,
            enabled = spec.enabled,
        )
    }

    @Composable
    override fun RenderLinearProgress(spec: ProgressSpec) {
        val shape = RoundedCornerShape(spec.style.cornerRadius)
        val color = spec.color ?: spec.style.color
        val track = spec.trackColor ?: spec.style.trackColor
        if (spec.indeterminate) {
            // 自绘跑马灯：一条 35% 宽的色块在轨道内循环滑动。
            val transition = rememberInfiniteTransition(label = "linear_progress")
            val x by transition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1200, easing = LinearEasing)
                ),
                label = "linear_progress_x"
            )
            BoxWithConstraints(
                modifier = spec.modifier
                    .fillMaxWidth()
                    .height(spec.style.height)
                    .clip(shape)
                    .background(track, shape)
            ) {
                val barWidth = maxWidth * 0.35f
                val travel = maxWidth - barWidth
                Box(
                    modifier = Modifier
                        .offset(x = travel * x)
                        .width(barWidth)
                        .fillMaxHeight()
                        .background(color, shape)
                )
            }
            return
        }
        val fraction = spec.progress.coerceIn(0f, 1f)
        Box(
            modifier = spec.modifier
                .fillMaxWidth()
                .height(spec.style.height)
                .clip(shape)
                .background(track, shape)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .fillMaxHeight()
                    .background(color, shape)
            )
        }
    }

    @Composable
    override fun RenderCircularProgress(spec: CircularProgressSpec) {
        val transition = rememberInfiniteTransition(label = "circular_progress")
        val angle by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = LinearEasing)
            ),
            label = "circular_progress_angle"
        )
        Canvas(modifier = spec.modifier.size(spec.size)) {
            val stroke = spec.strokeWidth.toPx()
            val diameter = size.minDimension - stroke
            drawArc(
                color = spec.color,
                startAngle = angle,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = Offset(stroke / 2f, stroke / 2f),
                size = Size(diameter, diameter),
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
    }

    /**
     * 滑杆保持 Material3 原样：新拟态没有自己的滑杆语言，
     * 只把轨道 / 圆钮换成当前风格的配色，行为与旧版一致。
     */
    @Composable
    override fun RenderSlider(spec: SliderSpec) {
        Slider(
            value = spec.value,
            onValueChange = spec.onValueChange,
            modifier = spec.modifier,
            enabled = spec.enabled,
            valueRange = spec.valueRange,
            onValueChangeFinished = spec.onValueChangeFinished,
            colors = SliderDefaults.colors(
                thumbColor = spec.thumbColor,
                activeTrackColor = spec.activeColor,
                inactiveTrackColor = spec.trackColor,
            ),
        )
    }
}

@Composable
private fun neuSurfaceFill(): Color = when {
    AppColors.glassEnabled() -> AppColors.glassBackground()
    else -> AppColors.cardBackground()
}
