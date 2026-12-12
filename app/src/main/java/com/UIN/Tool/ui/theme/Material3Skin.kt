// app/src/main/java/com/UIN/Tool/ui/theme/Material3Skin.kt
package com.UIN.Tool.ui.theme

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 默认皮肤：完整委托 Material3。
 *
 * 这里刻意使用 Material3 自己的 Button / Card / OutlinedTextField / Switch，
 * 因此 state layer、浮动 label、开关拖动、ripple 边界等全部保持 Material3 原样。
 * Unified 组件只负责行为与规格，不在这里重复实现。
 */
object Material3Skin : UiSkin {
    override val id: String = "default"
    override val displayName: String = "默认"

    @Composable
    override fun RenderButton(spec: ButtonSpec, content: @Composable () -> Unit) {
        Button(
            onClick = spec.onClick,
            modifier = spec.modifier
                .then(spec.neuModifier)
                .defaultMinSize(minHeight = spec.minHeight, minWidth = spec.minWidth),
            enabled = spec.enabled,
            shape = spec.shape,
            border = spec.border,
            colors = ButtonDefaults.buttonColors(
                containerColor = spec.container,
                contentColor = spec.contentColor,
                disabledContainerColor = spec.disabledContainer,
                disabledContentColor = spec.disabledContent,
            ),
            elevation = ButtonDefaults.buttonElevation(
                defaultElevation = spec.elevation,
                pressedElevation = 0.dp,
                hoveredElevation = 0.dp,
                focusedElevation = 0.dp,
            ),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
            interactionSource = spec.interactionSource,
        ) {
            content()
        }
    }

    @Composable
    override fun RenderCard(spec: CardSpec, content: @Composable ColumnScope.() -> Unit) {
        Card(
            modifier = spec.modifier
                .clip(spec.shape)
                .then(spec.behaviorModifier),
            shape = spec.shape,
            colors = CardDefaults.cardColors(containerColor = spec.container),
            elevation = CardDefaults.cardElevation(defaultElevation = spec.elevation),
            border = spec.border,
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
        OutlinedTextField(
            value = spec.value,
            onValueChange = spec.onValueChange,
            modifier = spec.modifier.then(spec.focusModifier),
            enabled = spec.enabled,
            readOnly = spec.readOnly,
            label = spec.label?.let { { Text(it) } },
            placeholder = spec.placeholder?.let { { Text(it) } },
            leadingIcon = spec.leadingIcon?.let { { Icon(it, contentDescription = null) } },
            trailingIcon = spec.trailingContent,
            supportingText = (spec.error ?: spec.supportingText)?.let { { Text(it) } },
            isError = spec.error != null,
            visualTransformation = spec.visualTransformation,
            keyboardOptions = spec.keyboardOptions,
            keyboardActions = spec.keyboardActions,
            singleLine = spec.singleLine,
            maxLines = spec.maxLines ?: if (spec.singleLine) 1 else Int.MAX_VALUE,
            shape = spec.shape,
            textStyle = spec.textStyle ?: LocalTextStyle.current,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = spec.style.focusedBorderColor,
                unfocusedBorderColor = spec.style.unfocusedBorderColor,
                errorBorderColor = spec.style.errorBorderColor,
                focusedLabelColor = spec.style.labelColor,
                cursorColor = spec.style.cursorColor,
                focusedContainerColor = spec.containerColor,
                unfocusedContainerColor = spec.containerColor,
                errorContainerColor = spec.containerColor,
            ),
        )
    }

    @Composable
    override fun RenderTextFieldValue(spec: TextFieldValueSpec) {
        OutlinedTextField(
            value = spec.value,
            onValueChange = spec.onValueChange,
            modifier = spec.modifier.then(spec.focusModifier),
            enabled = spec.enabled,
            readOnly = spec.readOnly,
            label = spec.label?.let { { Text(it) } },
            placeholder = spec.placeholder?.let { { Text(it) } },
            keyboardOptions = spec.keyboardOptions,
            keyboardActions = spec.keyboardActions,
            singleLine = spec.singleLine,
            maxLines = spec.maxLines ?: if (spec.singleLine) 1 else Int.MAX_VALUE,
            shape = spec.shape,
            textStyle = spec.textStyle ?: LocalTextStyle.current,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = spec.style.focusedBorderColor,
                unfocusedBorderColor = spec.style.unfocusedBorderColor,
                errorBorderColor = spec.style.errorBorderColor,
                focusedLabelColor = spec.style.labelColor,
                cursorColor = spec.style.cursorColor,
                focusedContainerColor = spec.containerColor,
                unfocusedContainerColor = spec.containerColor,
                errorContainerColor = spec.containerColor,
            ),
        )
    }

    @Composable
    override fun RenderSwitch(spec: SwitchSpec) {
        Switch(
            checked = spec.checked,
            onCheckedChange = spec.onCheckedChange,
            modifier = spec.modifier,
            enabled = spec.enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = spec.style.checkedThumb,
                checkedTrackColor = spec.style.checkedTrack,
                uncheckedThumbColor = spec.style.uncheckedThumb,
                uncheckedTrackColor = spec.style.uncheckedTrack,
            ),
        )
    }

    @Composable
    override fun RenderCheckbox(spec: SelectionSpec) {
        Checkbox(
            checked = spec.checked,
            onCheckedChange = spec.onCheckedChange,
            modifier = spec.modifier,
            enabled = spec.enabled,
            colors = CheckboxDefaults.colors(
                checkedColor = spec.style.checkedColor,
                uncheckedColor = spec.style.uncheckedBorderColor,
                checkmarkColor = spec.style.checkColor,
            ),
        )
    }

    @Composable
    override fun RenderRadioButton(spec: RadioSpec) {
        RadioButton(
            selected = spec.selected,
            onClick = spec.onClick,
            modifier = spec.modifier,
            enabled = spec.enabled,
            colors = RadioButtonDefaults.colors(
                selectedColor = spec.style.checkedColor,
                unselectedColor = spec.style.uncheckedBorderColor,
            ),
        )
    }

    @Composable
    override fun RenderChip(spec: ChipSpec, leadingIcon: @Composable (() -> Unit)?) {
        AssistChip(
            onClick = spec.onClick,
            label = {
                Text(
                    text = spec.label,
                    fontSize = AppDimens.captionTextSize.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            modifier = spec.modifier,
            enabled = spec.enabled,
            leadingIcon = leadingIcon,
            shape = spec.style.shape,
            colors = AssistChipDefaults.assistChipColors(
                containerColor = if (spec.selected) spec.style.selectedContainer else spec.style.unselectedContainer,
                labelColor = if (spec.selected) spec.style.selectedContent else spec.style.unselectedContent,
                leadingIconContentColor = if (spec.selected) spec.style.selectedContent else spec.style.unselectedContent,
            ),
            border = if (spec.selected) null else spec.style.border,
        )
    }

    @Composable
    override fun RenderIconButton(spec: IconButtonSpec, content: @Composable () -> Unit) {
        if (spec.onLongClick != null) {
            // Material3 IconButton 没有长按重载；只在需要长按时换成自绘外壳，
            // 其余情况仍用 Material3 的图标按钮，保证默认观感不漂移。
            androidx.compose.foundation.layout.Box(
                modifier = spec.modifier
                    .defaultMinSize(minWidth = spec.style.touchSize, minHeight = spec.style.touchSize)
                    .clip(CircleShape)
                    .combinedClickable(
                        interactionSource = spec.interactionSource,
                        indication = LocalIndication.current,
                        enabled = spec.enabled,
                        role = Role.Button,
                        onClick = spec.onClick,
                        onLongClick = spec.onLongClick
                    ),
                contentAlignment = Alignment.Center
            ) {
                content()
            }
        } else {
            IconButton(
                onClick = spec.onClick,
                modifier = spec.modifier,
                enabled = spec.enabled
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
        val baseModifier = spec.modifier
            .fillMaxWidth()
            .height(spec.style.height)
        if (spec.indeterminate) {
            LinearProgressIndicator(
                modifier = baseModifier,
                color = spec.color ?: spec.style.color,
                trackColor = spec.trackColor ?: spec.style.trackColor,
            )
        } else {
            LinearProgressIndicator(
                progress = { spec.progress.coerceIn(0f, 1f) },
                modifier = baseModifier,
                color = spec.color ?: spec.style.color,
                trackColor = spec.trackColor ?: spec.style.trackColor,
            )
        }
    }

    @Composable
    override fun RenderCircularProgress(spec: CircularProgressSpec) {
        CircularProgressIndicator(
            modifier = spec.modifier.size(spec.size),
            color = spec.color,
            strokeWidth = spec.strokeWidth,
        )
    }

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
