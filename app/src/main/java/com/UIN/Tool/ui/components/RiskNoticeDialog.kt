package com.UIN.Tool.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.UIN.Tool.R
import com.UIN.Tool.plugin.signature.signerCategoryLabel
import com.UIN.Tool.ui.components.unified.UnifiedAlertDialog
import com.UIN.Tool.ui.components.unified.UnifiedBodyText
import com.UIN.Tool.ui.components.unified.UnifiedButton
import com.UIN.Tool.ui.components.unified.UnifiedCaptionText
import com.UIN.Tool.ui.components.unified.UnifiedTitleText
import com.UIN.Tool.ui.components.unified.ButtonVariant
import com.UIN.Tool.ui.theme.AppDimens
import com.UIN.Tool.utils.Str

/**
 * 7.1.0 / B5：风险提示弹窗（开屏 / 安装 / 首次运行三处复用）。
 *
 * 文案刻意只讲三件事：第三方提供、带后端的能力边界、装错的代价。
 * 不做「不再提示」勾选 —— 已读状态由 [com.UIN.Tool.plugin.PluginRiskNotice]
 * 按主版本 / 插件版本记录，大版本升级后自动重新提示一次。
 *
 * 来源只展示签名分类：官方 / 默认 / 自定义 / 未知。不展示 sourceId 或仓库自报的
 * trustLevel，因为这些字段不能证明包是谁签的。
 *
 * 首次运行非官方带后端插件时，传入 onUninstall/onExit/onIgnore 显示三按钮布局：
 * 卸载 / 退出 / 忽略。其它场景（开屏、安装）仅显示单一确认按钮。
 */
@Composable
fun RiskNoticeDialog(
    title: String,
    message: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    confirmText: String = Str.get(R.string.risk_notice_ack),
    signerCategory: String? = null,
    // 首次运行非官方插件专用：三按钮布局
    onUninstall: (() -> Unit)? = null,
    onExit: (() -> Unit)? = null,
    onIgnore: (() -> Unit)? = null
) {
    val hasThreeButtons = onUninstall != null && onExit != null && onIgnore != null

    UnifiedAlertDialog(
        onDismissRequest = if (hasThreeButtons) onExit else onDismiss,
        modifier = modifier,
        title = { UnifiedTitleText(title) },
        text = {
            Column {
                if (!signerCategory.isNullOrEmpty()) {
                    UnifiedCaptionText(
                        Str.get(
                            R.string.risk_notice_signature,
                            signerCategoryLabel(signerCategory)
                        )
                    )
                    Spacer(modifier = Modifier.height(AppDimens.spacingSmall))
                }
                UnifiedBodyText(message)
            }
        },
        confirmButton = if (hasThreeButtons) {
            {
                // 三按钮均分：卸载 / 退出 / 忽略
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    UnifiedButton(
                        text = Str.get(R.string.btn_uninstall),
                        onClick = {
                            onUninstall()
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f).height(44.dp),
                        variant = ButtonVariant.Destructive
                    )
                    UnifiedButton(
                        text = Str.get(R.string.exit),
                        onClick = {
                            onExit()
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f).height(44.dp),
                        variant = ButtonVariant.Outlined
                    )
                    UnifiedButton(
                        text = Str.get(R.string.ignore),
                        onClick = {
                            onIgnore()
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f).height(44.dp),
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        } else {
            {
                UnifiedButton(text = confirmText, onClick = onDismiss)
            }
        },
        dismissButton = if (hasThreeButtons) null else null
    )
}
