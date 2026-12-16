// ui/screen/dev/DevScreen.kt
package com.UIN.Tool.ui.screen.dev

import com.UIN.Tool.R
import com.UIN.Tool.utils.Str
import android.content.Intent
// ui/screen/dev/DevScreen.kt - 添加缺失的 import
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

import com.UIN.Tool.log.Logger
import com.UIN.Tool.ui.components.unified.*
import com.UIN.Tool.ui.screen.docs.DocBrowserActivity
import com.UIN.Tool.ui.theme.AppDimens
import com.UIN.Tool.utils.AppLog
import com.UIN.Tool.utils.AppToast
import com.UIN.Tool.constants.AppConstants as Constants
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "DevScreen"

@Composable
fun DevScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    var isExporting by remember { mutableStateOf(false) }
    var neuOverscroll by remember { mutableFloatStateOf(0f) }

    // 创建插件对话框状态
    var showCreatePluginDialog by remember { mutableStateOf(false) }
    var selectedUiType by remember { mutableStateOf("") }
    var isWebViewOnly by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragEnd = { neuOverscroll = 0f },
                    onDragCancel = { neuOverscroll = 0f },
                    onVerticalDrag = { _, dragAmount ->
                        val atTop = scrollState.value == 0 && dragAmount > 0
                        val atBottom = !scrollState.canScrollForward && dragAmount < 0
                        if (atTop || atBottom) {
                            neuOverscroll = (neuOverscroll + dragAmount * 0.35f).coerceIn(-25f, 25f)
                        }
                    }
                )
            }
            .graphicsLayer {
                scaleY = 1f + neuOverscroll * 0.004f
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, if (neuOverscroll > 0) 0f else 1f)
            }
            .verticalScroll(scrollState)
            .padding(16.dp)
            .padding(bottom = 84.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        UnifiedTitleText(Str.get(R.string.developer))

        // ============================================================
        // 终端卡片
        // ============================================================
        UnifiedCard(
            modifier = Modifier.fillMaxWidth()
        ) {
            UnifiedSectionTitle(Str.get(R.string.debian_terminal))
            Text(
                text = Str.get(R.string.a_full_linux_terminal_environment_nb),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 12.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                UnifiedButton(
                    text = Str.get(R.string.open_terminal),
                    icon = Icons.Default.Terminal,
                    onClick = {
                        try {
                            com.UIN.Tool.terminal.SimpleTerminalActivity.start(context)
                            AppLog.i(TAG, Str.get(R.string.terminal_started))
                        } catch (e: Exception) {
                            AppLog.e(TAG, Str.get(R.string.failed_to_start_terminal), e)
                            AppToast.error(context, Str.get(R.string.failed_to_start_terminal_e_message, e.message))
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
                UnifiedButton(
                    variant = ButtonVariant.Outlined,
                    text = Str.get(R.string.gui_desktop_title),
                    iconRes = R.drawable.ic_gui_desktop,
                    contentColor = MaterialTheme.colorScheme.primary,
                    borderColor = MaterialTheme.colorScheme.primary,
                    onClick = {
                        try {
                            com.UIN.Tool.ui.screen.gui.GuiActivity.start(context)
                            AppLog.i(TAG, Str.get(R.string.gui_desktop_title))
                        } catch (e: Exception) {
                            AppLog.e(TAG, Str.get(R.string.gui_start_failed), e)
                            AppToast.error(context, e.message ?: Str.get(R.string.gui_start_failed))
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // ============================================================
        // 插件开发工具卡片
        // ============================================================
        UnifiedCard(
            modifier = Modifier.fillMaxWidth()
        ) {
            UnifiedSectionTitle(Str.get(R.string.plugin_development_tools))
            Text(
                text = Str.get(R.string.create_uin_tool_plugins_with_native_web),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            UnifiedButton(
                text = Str.get(R.string.create_plugin),
                icon = Icons.Default.Add,
                onClick = { showCreatePluginDialog = true },
                modifier = Modifier.fillMaxWidth()
            )

            UnifiedButton(
                variant = ButtonVariant.Outlined,
                text = if (isExporting) Str.get(R.string.exporting) else Str.get(R.string.export_template),
                icon = Icons.Default.FileDownload,
                onClick = {
                    if (!isExporting) {
                        isExporting = true
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                exportTemplates(context)
                            }
                            isExporting = false
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            )
        }

        // ============================================================
        // 快速开始卡片
        // ============================================================
        UnifiedCard(
            modifier = Modifier.fillMaxWidth()
        ) {
            UnifiedSectionTitle(Str.get(R.string.quick_start))
            Text(
                text = Str.get(R.string.dev_create_plugin_steps),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            UnifiedButton(
                variant = ButtonVariant.Outlined,
                text = Str.get(R.string.view_development_docs),
                icon = Icons.Default.Info,
                onClick = {
                    try {
                        val intent = Intent(context, DocBrowserActivity::class.java)
                        context.startActivity(intent)
                    } catch (e: Exception) {
                        AppToast.warning(context, Str.get(R.string.docs_feature_under_development))
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(modifier = Modifier.height(80.dp))
    }

    // ============================================================
    // 创建插件对话框（四个前端类型选项直接复用 UnifiedCard——与本页其他卡片同一套
    // 容器色/圆角/内边距代码，随深浅模式与玻璃效果自动一致）
    // ============================================================
    if (showCreatePluginDialog) {
        UnifiedAlertDialog(
            onDismissRequest = { showCreatePluginDialog = false },
            // 9.txt 第 6 条：标题改为「选择插件类型」，弹窗整体加宽，选项与边缘留出呼吸。
            widthFraction = 0.96f,
            maxWidth = 640.dp,
            title = {
                Text(
                    Str.get(R.string.choose_plugin_type),
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Column(
                    // 9.txt 第 6 条：加宽后选项不要贴着弹窗边缘，左右再留 8dp。
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = Str.get(R.string.choose_the_plugin_frontend_ui_type),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    // 原生 UI
                    FrontendTypeTile(
                        icon = Icons.Default.Android,
                        title = Str.get(R.string.native_ui_android_view)
                    ) {
                        selectedUiType = "native"
                        showCreatePluginDialog = false
                        navigateToWizard(context, "native", "")
                    }
                    // 纯 WebView（无后端）
                    FrontendTypeTile(
                        icon = Icons.Default.Language,
                        title = Str.get(R.string.web_ui_frontend_only_no_backend)
                    ) {
                        selectedUiType = "web"
                        isWebViewOnly = true
                        showCreatePluginDialog = false
                        navigateToWizard(context, "web", "")
                    }
                    // WebView + 后端
                    FrontendTypeTile(
                        icon = Icons.Default.Cloud,
                        title = Str.get(R.string.web_ui_backend)
                    ) {
                        selectedUiType = "web"
                        isWebViewOnly = false
                        showCreatePluginDialog = false
                        navigateToWizard(context, "web", "other")
                    }
                    // CUI 终端
                    FrontendTypeTile(
                        icon = Icons.Default.Terminal,
                        title = Str.get(R.string.cui_terminal_command_line)
                    ) {
                        selectedUiType = "cui"
                        isWebViewOnly = false
                        showCreatePluginDialog = false
                        navigateToWizard(context, "cui", "")
                    }
                }
            },
            confirmButton = {
                UnifiedDialogTextButton(
                    onClick = { showCreatePluginDialog = false },
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                ) {
                    Text(Str.get(R.string.cancel))
                }
            },
            dismissButton = null
        )
    }
}

/**
 * 前端类型选项（l.txt 第 7 条）。
 *
 * 原先是一列「只有一行居中小字、没有边界」的卡片 —— 在弹窗里看着像四段说明，
 * 不像四个能点的选项；而且卡片高度完全由一行文字撑开，描边/文字贴在一起时
 * 文字下半截会被圆角轮廓吃掉。这里改成统一的一行选项：左侧图标、中间标题、
 * 右侧箭头，明确的最小高度 + 四周留白，描边画在内容外侧，文字永远完整可见。
 */
@Composable
private fun FrontendTypeTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(AppDimens.cardCornerRadius)
    UnifiedCard(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                shape = shape
            ),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

// ============================================================
// 导航到向导页面
// ============================================================
private fun navigateToWizard(context: android.content.Context, uiType: String, backend: String) {
    try {
        val intent = Intent(context, BasePluginWizardActivity::class.java).apply {
            putExtra("ui_type", uiType)
            putExtra("backend_type", backend)
        }
        context.startActivity(intent)
        AppLog.i(TAG, Str.get(R.string.launching_plugin_wizard_uitype_uityp, uiType, backend))
    } catch (e: Exception) {
        AppLog.e(TAG, Str.get(R.string.failed_to_open_plugin_wizard), e)
        AppToast.error(context, Str.get(R.string.feature_under_development_e_message, e.message))
    }
}

private fun publishTemplateFile(target: File, write: (File) -> Unit) {
    val parent = target.parentFile ?: throw java.io.IOException("template target has no parent")
    if (!parent.isDirectory && !parent.mkdirs()) throw java.io.IOException("cannot create template directory")
    if (target.exists() && !target.isFile) throw java.io.IOException("template target is not a file")
    val staging = File(parent, ".${target.name}.${java.util.UUID.randomUUID()}.part")
    try {
        write(staging)
        if (!staging.renameTo(target)) {
            val backup = File(parent, ".${target.name}.${java.util.UUID.randomUUID()}.old")
            val hadTarget = target.exists()
            if (hadTarget && !target.renameTo(backup)) throw java.io.IOException("cannot preserve previous template")
            if (!staging.renameTo(target)) {
                if (hadTarget && !backup.renameTo(target)) {
                    throw java.io.IOException("cannot publish template; previous file retained at ${backup.path}")
                }
                throw java.io.IOException("cannot publish template: ${target.path}")
            }
            if (hadTarget && !backup.delete()) AppLog.w(TAG, "previous template retained at ${backup.path}")
        }
    } finally {
        if (staging.exists()) staging.delete()
    }
}

// ============================================================
// 导出模板（从 assets/test_plugins 复制打包好的插件作为模板）
// 下61（用户拍板）：该目录回 app/src/main/assets/ —— release 与 debug 均内置，
// 便于用户借鉴参考；下方 no_tpk_templates 空列表分支仅作异常兜底保留
// ============================================================
private fun exportTemplates(
    context: android.content.Context
) {
    try {
        val assetDir = "test_plugins"
        val tpkNames = context.assets.list(assetDir)
            ?.filter { it.endsWith(Constants.PLUGIN_EXTENSION) }
            ?.sorted()
            ?: emptyList()

        if (tpkNames.isEmpty()) {
            AppToast.warning(context, Str.get(R.string.no_tpk_templates_in_assets_test_plugins))
            return
        }

        val templateDir = File(Constants.WORK_DIR, "templates")
        if (!templateDir.isDirectory && !templateDir.mkdirs()) throw java.io.IOException("cannot create template directory")

        var successCount = 0
        var failCount = 0
        val exportedNames = mutableListOf<String>()

        for (name in tpkNames) {
            try {
                val destFile = File(templateDir, name)
                publishTemplateFile(destFile) { staging ->
                    context.assets.open("$assetDir/$name").use { input ->
                        java.io.FileOutputStream(staging).use { output -> input.copyTo(output) }
                    }
                }
                successCount++
                exportedNames.add(name)
                AppLog.d(TAG, Str.get(R.string.exporting_template_file_name, name))
            } catch (e: Exception) {
                AppLog.w(TAG, Str.get(R.string.failed_to_copy_file_name_e_message, name, e.message))
                failCount++
            }
        }

        val readmeFile = File(templateDir, "README.txt")
        publishTemplateFile(readmeFile) { it.writeText(buildTemplateReadme(exportedNames)) }

        val message = if (failCount == 0) {
            Str.get(R.string.exported_successcount_plugin_templat, successCount, templateDir.absolutePath)
        } else {
            Str.get(R.string.export_done_successcount_succeeded_f, successCount, failCount, templateDir.absolutePath)
        }

        AppToast.showLong(context, message)
        AppLog.success(TAG, Str.get(R.string.template_export_done_templatedir_abs, templateDir.absolutePath, successCount, failCount))

    } catch (e: Exception) {
        AppLog.e(TAG, Str.get(R.string.failed_to_export_template), e)
        AppToast.error(context, Str.get(R.string.export_failed_e_message, e.message))
    }
}

// ============================================================
// 生成模板 README
// ============================================================
private fun buildTemplateReadme(files: List<String>): String {
    val descMap = mapOf(
        "com.example.cuitest.tpk" to Str.get(R.string.cui_terminal_plugin_example_fullscreen),
        "com.example.othertest.tpk" to Str.get(R.string.custom_backend_plugin_example_other_mode),
        "com.example.termuxtest.tpk" to Str.get(R.string.termux_backend_plugin_example_python),
        "com.test.allapi.tpk" to Str.get(R.string.full_api_test_plugin),
        "com.uin.compression.tpk" to Str.get(R.string.compression_plugin_example),
        "NativeTestPlugin.tpk" to Str.get(R.string.native_plugin_example),
        "web_plugin_template.tpk" to Str.get(R.string.web_plugin_template_frontend_only)
    )
    val sb = StringBuilder()
    sb.appendLine("============================================================")
    sb.appendLine(Str.get(R.string.uin_tool_plugin_template))
    sb.appendLine("============================================================")
    sb.appendLine()
    sb.appendLine(Str.get(R.string.export_time, java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date())))
    sb.appendLine()
    sb.appendLine(Str.get(R.string.file_description))
    sb.appendLine("------------------------------------------------------------")
    files.forEachIndexed { index, name ->
        val prefix = if (index == files.lastIndex) "└── " else "├── "
        sb.appendLine("$prefix$name  ${descMap[name] ?: Str.get(R.string.plugin_template)}")
    }
    sb.appendLine()
    sb.appendLine(Str.get(R.string.usage))
    sb.appendLine("------------------------------------------------------------")
    sb.appendLine(Str.get(R.string.step1_in_manage_plugins_tap_import_plugi))
    sb.appendLine(Str.get(R.string.step2_select_a_tpk_file))
    sb.appendLine(Str.get(R.string.step3_the_plugin_will_be_installed_into_))
    sb.appendLine(Str.get(R.string.step4_run_installed_plugins_on_the_tools))
    sb.appendLine()
    sb.appendLine("============================================================")
    return sb.toString().trimEnd()
}
