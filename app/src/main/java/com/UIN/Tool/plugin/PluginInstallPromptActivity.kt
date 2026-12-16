// app/src/main/java/com/UIN/Tool/plugin/PluginInstallPromptActivity.kt
package com.UIN.Tool.plugin

import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.UIN.Tool.R
import com.UIN.Tool.plugin.signature.formatFingerprint
import com.UIN.Tool.plugin.signature.signerCategoryLabel
import com.UIN.Tool.ui.components.unified.ButtonVariant
import com.UIN.Tool.ui.components.unified.UnifiedAlertDialog
import com.UIN.Tool.ui.components.unified.UnifiedBodyText
import com.UIN.Tool.ui.components.unified.UnifiedButton
import com.UIN.Tool.ui.components.unified.UnifiedCaptionText
import com.UIN.Tool.ui.components.unified.UnifiedTitleText
import com.UIN.Tool.ui.theme.AppDimens
import com.UIN.Tool.ui.theme.UINToolTheme
import com.UIN.Tool.utils.Str

/**
 * 透明的安装确认页。
 *
 * 只负责展示 [PluginInstallApproval] 当前挂起的请求，并把用户选择回填给等待中的
 * 安装协程。页面本身不安装、不写盘，取消或返回一律视为拒绝。
 */
class PluginInstallPromptActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            // 本页是透明窗口，不能再让主题把 decorView / 根布局刷成不透明底色，
            // 否则遮罩下面是一整块主题背景色而不是上一个界面。
            UINToolTheme(fillBackground = false, syncWindowBars = false) {
                val request by PluginInstallApproval.currentFlow.collectAsState()

                LaunchedEffect(request) {
                    if (request == null) finish()
                }

                BackHandler {
                    request?.let { pending ->
                        PluginInstallApproval.complete(pending, PluginInstallApproval.Decision.CANCEL)
                    }
                }

                request?.let { pending ->
                    InstallPromptScreen(
                        request = pending,
                        onDecision = { decision ->
                            PluginInstallApproval.complete(pending, decision)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun InstallPromptScreen(
    request: PluginInstallApproval.Request,
    onDecision: (PluginInstallApproval.Decision) -> Unit
) {
    val title = when {
        request.unsigned -> Str.get(R.string.plugin_install_unsigned_title)
        request.signerChanged -> Str.get(R.string.plugin_install_signer_changed_title)
        else -> Str.get(R.string.plugin_install_unknown_title)
    }
    val message = when {
        request.unsigned -> Str.get(R.string.plugin_install_unsigned_message)
        request.signerChanged -> Str.get(R.string.plugin_install_signer_changed_message)
        else -> Str.get(R.string.plugin_install_unknown_message)
    }
    val warningColor = MaterialTheme.colorScheme.error

    // 与风险提示、确认框共用同一个 UnifiedAlertDialog，遮罩、圆角、字体、
    // 按钮描边全部跟随全局弹窗样式，不再自己拼一套卡片。
    UnifiedAlertDialog(
        onDismissRequest = { onDecision(PluginInstallApproval.Decision.CANCEL) },
        title = { UnifiedTitleText(title) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                UnifiedBodyText(
                    text = Str.get(
                        R.string.plugin_install_plugin_line,
                        request.name,
                        request.versionName,
                        request.pluginId
                    )
                )
                Spacer(modifier = Modifier.height(AppDimens.spacingMedium))
                UnifiedBodyText(text = message, color = warningColor)
                Spacer(modifier = Modifier.height(AppDimens.spacingLarge))

                if (request.signed) {
                    UnifiedCaptionText(Str.get(R.string.plugin_install_signature_info))
                    UnifiedCaptionText(
                        Str.get(
                            R.string.plugin_install_signer_type,
                            signerCategoryLabel(request.category)
                        )
                    )
                    UnifiedCaptionText(
                        Str.get(
                            R.string.plugin_install_fingerprint_line,
                            formatFingerprint(request.fingerprint)
                        )
                    )
                    if (request.subject.isNotEmpty()) {
                        UnifiedCaptionText(
                            Str.get(R.string.plugin_install_subject_line, request.subject)
                        )
                    }
                    if (request.signerChanged && request.previousFingerprint.isNotEmpty()) {
                        UnifiedCaptionText(
                            Str.get(
                                R.string.plugin_install_previous_signer,
                                formatFingerprint(request.previousFingerprint)
                            )
                        )
                    }
                } else {
                    UnifiedCaptionText(Str.get(R.string.plugin_install_no_signature))
                }

                Spacer(modifier = Modifier.height(AppDimens.spacingXLarge))
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(AppDimens.spacingSmall)
                ) {
                    if (request.canTrust) {
                        UnifiedButton(
                            text = Str.get(R.string.plugin_install_trust_and_install),
                            onClick = {
                                onDecision(PluginInstallApproval.Decision.TRUST_AND_INSTALL)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            variant = ButtonVariant.Outlined
                        )
                    }
                    UnifiedButton(
                        text = Str.get(R.string.plugin_install_install_once),
                        onClick = { onDecision(PluginInstallApproval.Decision.INSTALL) },
                        modifier = Modifier.fillMaxWidth(),
                        variant = ButtonVariant.Outlined
                    )
                    UnifiedButton(
                        text = Str.get(R.string.plugin_install_cancel),
                        onClick = { onDecision(PluginInstallApproval.Decision.CANCEL) },
                        modifier = Modifier.fillMaxWidth(),
                        variant = ButtonVariant.Text
                    )
                }
            }
        },
        confirmButton = null
    )
}
