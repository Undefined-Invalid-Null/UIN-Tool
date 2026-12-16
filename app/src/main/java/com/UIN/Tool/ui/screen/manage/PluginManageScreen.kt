// ui/screen/manage/PluginManageScreen.kt
package com.UIN.Tool.ui.screen.manage

import com.UIN.Tool.ui.components.unified.UnifiedCheckbox
import com.UIN.Tool.ui.components.unified.UnifiedCircularProgressIndicator
import com.UIN.Tool.ui.components.unified.UnifiedDivider
import com.UIN.Tool.R
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.UIN.Tool.utils.UIConfig
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.UIN.Tool.constants.AppConstants as Constants
import com.UIN.Tool.core.di.ServiceLocator
import com.UIN.Tool.data.local.PreferenceManager
import com.UIN.Tool.domain.model.PluginInfo
import com.UIN.Tool.plugin.PluginManager
import com.UIN.Tool.plugin.signature.PluginTrustStore
import com.UIN.Tool.plugin.signature.PluginSignatureStatus
import com.UIN.Tool.plugin.signature.formatFingerprint
import com.UIN.Tool.plugin.signature.signerCategoryLabel
import com.UIN.Tool.ui.components.unified.*
import com.UIN.Tool.utils.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import com.UIN.Tool.ui.theme.AppColors
import com.UIN.Tool.ui.theme.isLiquidGlassStyle
import com.UIN.Tool.ui.theme.AppDimens
import com.UIN.Tool.ui.theme.dialogBackgroundOf
import com.UIN.Tool.ui.theme.gradientBackgroundBrush
import com.UIN.Tool.ui.screen.files.InAppFilePicker


private const val TAG = "PluginManageScreen"

/**
 * 9.txt 第 2 条：批量导入时先收集「非官方签名」的候选，集中到一个多选弹窗里询问。
 * 文件已经复制到 cacheDir，用户确认后再交给 PluginManager 安装。
 */
private data class BatchRiskCandidate(
    val file: File,
    val fileName: String,
    val pluginId: String,
    val name: String,
    val versionName: String,
    val signerCategory: String,
    val signerSubject: String,
    val signerFingerprint: String
)

/**
 * 从插件目录异步加载图标，失败时显示首字母
 */
@Composable
private fun PluginIcon(plugin: PluginInfo, size: Dp) {
    val context = LocalContext.current
    var bitmap by remember(plugin.pluginId) { mutableStateOf<android.graphics.Bitmap?>(null) }

    LaunchedEffect(plugin.pluginId) {
        withContext(Dispatchers.IO) {
            val pluginDir = com.UIN.Tool.plugin.PluginPaths.bundleDir(plugin.pluginId)
            if (pluginDir.exists()) {
                val iconPath = plugin.icon.ifEmpty { "icon.png" }
                val iconFile = File(pluginDir, iconPath)
                if (iconFile.exists()) {
                    try {
                        bitmap = BitmapFactory.decodeFile(iconFile.absolutePath)
                    } catch (_: Exception) {}
                }
            }
        }
    }

    val currentBitmap = bitmap
    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        if (currentBitmap != null) {
            androidx.compose.foundation.Image(
                bitmap = currentBitmap.asImageBitmap(),
                contentDescription = plugin.name,
                modifier = Modifier
                    .size(size)
                    .clip(RoundedCornerShape(AppDimens.radiusSmall))
            )
        } else {
            Text(
                plugin.name.take(1).uppercase(),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PluginManageScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pluginManager = ServiceLocator.getPluginManager()
    val preferenceManager = com.UIN.Tool.core.di.ServiceLocator.getPreferenceManager()

    var plugins by remember { mutableStateOf<List<PluginInfo>>(emptyList()) }
    // B4：安装后被改动过的插件（列表角标用），随 loadPlugins 一起刷新
    var modifiedPluginIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedPluginIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var isLoading by remember { mutableStateOf(false) }
    var isRefreshing by remember { mutableStateOf(false) }
    var lastRefreshTime by remember { mutableStateOf<String?>(null) }
    val pullRefreshState = rememberPullToRefreshState()
    var showDeleteDialog by remember { mutableStateOf<PluginInfo?>(null) }
    var batchDeleteIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showDetailDialog by remember { mutableStateOf<PluginInfo?>(null) }
    var showResultDialog by remember { mutableStateOf<String?>(null) }
    // B5：非官方插件安装后的风险提示；先弹它，关闭后再显示导入结果
    var riskPlugin by remember { mutableStateOf<PluginInfo?>(null) }
    var pendingResultAfterRisk by remember { mutableStateOf<String?>(null) }
    // 8.txt 第 9 条：批量导入时每个非官方插件都要各自提示一次，不能只提示第一个。
    var pendingRiskPlugins by remember { mutableStateOf(emptyList<PluginInfo>()) }
    // 9.txt 第 2 条：批量导入集中询问。safeFiles 为官方签名、可直接安装的包；
    // riskyCandidates 为需要用户多选确认的非官方包；失败计数先暂存，等确认后合并结果。
    var batchRiskCandidates by remember { mutableStateOf(emptyList<BatchRiskCandidate>()) }
    var pendingBatchSafeFiles by remember { mutableStateOf(emptyList<Pair<File, String>>()) }
    var pendingBatchFailCount by remember { mutableStateOf(0) }
    var pendingBatchFailNames by remember { mutableStateOf(emptyList<String>()) }
    var exportProgress by remember { mutableStateOf("") }
    var searchText by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(Str.get(R.string.all)) }
    var categoryTargetIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectionMode by remember { mutableStateOf(false) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val drawerScope = rememberCoroutineScope()

    fun loadPlugins() {
        // 10.txt 第 2 条：这里必须强制刷新。批量卸载在 500ms 内会连续触发
        // refreshPlugins()，防抖会吞掉后面的调用，界面就会停留在「只删了一部分」
        // 的旧列表上。强制刷新后 plugins.value 才是磁盘上的最终结果。
        pluginManager.forceRefreshPlugins()
        plugins = pluginManager.plugins.value
        // B4：refreshPlugins 已让完整性缓存失效，这里顺手算出「已修改」集合，
        // 列表项只读集合，不在 composition 里扫盘。
        modifiedPluginIds = plugins
            .filter { pluginManager.isPluginModified(it.pluginId) }
            .map { it.pluginId }
            .toSet()
        selectedPluginIds = emptySet()
        // 11.txt 第 1 条：任何一次重新扫盘（删除 / 导出 / 改分类 / 下拉刷新 / 导入完成）
        // 都意味着上一轮多选已经结束 —— 自动退出多选态，不留一排勾在旧数据上。
        selectionMode = false
        AppLog.d(TAG, Str.get(R.string.loaded_plugins_size_plugin_s, plugins.size))
    }

    fun refreshWidgets() {
        try {
            com.UIN.Tool.widget.WidgetProvider.forceRefreshAllWidgets(context)
            com.UIN.Tool.widget.Widget1x1Provider.refresh1x1Widgets(context)
        } catch (e: Exception) {
            AppLog.e(TAG, Str.get(R.string.failed_to_refresh_widget), e)
        }
    }

    val categories = remember(plugins) {
        listOf(Str.get(R.string.all)) + plugins.map { it.displayCategory() }.distinct()
    }

    val filteredPlugins = remember(searchText, selectedCategory, plugins) {
        var result = plugins
        if (searchText.isNotEmpty()) {
            result = result.filter { plugin ->
                plugin.name.contains(searchText, ignoreCase = true) ||
                plugin.pluginId.contains(searchText, ignoreCase = true) ||
                plugin.description.contains(searchText, ignoreCase = true)
            }
        }
        if (selectedCategory != Str.get(R.string.all)) {
            result = result.filter { it.displayCategory() == selectedCategory }
        }
        result
    }

    fun importSinglePlugin(uri: Uri) {
        // F-03：copyUriToFile/installPlugin/refreshPlugins 均为磁盘 IO，原先在主线程执行
        scope.launch(Dispatchers.IO) {
            try {
                isLoading = true
                val fileName = uri.lastPathSegment?.substringAfterLast("/") ?: "plugin.tpk"
                val tempFile = File(context.cacheDir, "temp_import_${System.currentTimeMillis()}.tpk")
                if (FileUtils.copyUriToFile(context, uri, tempFile)) {
                    val info = pluginManager.installPlugin(tempFile, fileName)
                    if (info != null) {
                        AppLog.success(TAG, Str.get(R.string.import_successful_info_name, info.name))
                        loadPlugins()
                        refreshWidgets()
                        if (com.UIN.Tool.plugin.PluginRiskNotice.needsInstallWarning(context, info)) {
                            pendingResultAfterRisk = Str.get(R.string.import_successful_info_name, info.name)
                            pendingRiskPlugins = emptyList()
                            riskPlugin = info
                        } else {
                            showResultDialog = Str.get(R.string.import_successful_info_name, info.name)
                        }
                    } else {
                        showResultDialog = Str.get(R.string.import_failed_filename, fileName)
                    }
                }
                tempFile.delete()
            } catch (e: Exception) {
                AppLog.e(TAG, Str.get(R.string.import_failed), e)
                showResultDialog = Str.get(R.string.import_failed_e_message, e.message)
            } finally {
                isLoading = false
            }
        }
    }

    /**
     * 真正安装一批已经复制好的 TPK；[riskyIds] 里的插件装完后记为「已提示」，
     * 后续单独打开时不再重复弹安装风险窗。
     */
    fun installBatchFiles(files: List<Pair<File, String>>, riskyIds: Set<String>) {
        scope.launch(Dispatchers.IO) {
            var successCount = 0
            var failCount = pendingBatchFailCount
            val failNames = pendingBatchFailNames.toMutableList()
            try {
                isLoading = true
                files.forEach { (file, fileName) ->
                    try {
                        val info = pluginManager.installPlugin(file, fileName)
                        if (info != null) {
                            successCount++
                            if (riskyIds.contains(info.pluginId)) {
                                com.UIN.Tool.plugin.PluginRiskNotice.markInstallSeen(context, info)
                            }
                        } else {
                            failCount++
                            failNames.add(fileName)
                        }
                    } catch (e: Exception) {
                        failCount++
                        failNames.add(fileName)
                    } finally {
                        file.delete()
                    }
                }

                val message = Str.get(R.string.successfully_imported_successcount_p, successCount)
                showResultDialog = if (failCount > 0) {
                    Str.get(R.string.import_result_partial_fail, message, failCount, failNames.joinToString("\n"))
                } else {
                    Str.get(R.string.successfully_imported_message, message)
                }
                if (successCount > 0) {
                    loadPlugins()
                    refreshWidgets()
                }
            } catch (e: Exception) {
                AppLog.e(TAG, Str.get(R.string.batch_import_failed), e)
                showResultDialog = Str.get(R.string.batch_import_failed_e_message, e.message)
            } finally {
                isLoading = false
                pendingBatchSafeFiles = emptyList()
                pendingBatchFailCount = 0
                pendingBatchFailNames = emptyList()
            }
        }
    }

    /**
     * 9.txt 第 2 条：批量导入分两段。
     *
     * 1. 先逐个复制到缓存并验签，官方签名的直接进 safeFiles；非官方签名的收进
     *    riskyCandidates，不再逐个弹风险窗。
     * 2. 有非官方候选就弹一个多选窗，用户勾选后才安装；没有就直接安装。
     */
    fun batchImportPlugins(uris: List<Uri>) {
        scope.launch(Dispatchers.IO) {
            try {
                isLoading = true
                val safeFiles = mutableListOf<Pair<File, String>>()
                val risky = mutableListOf<BatchRiskCandidate>()
                var failCount = 0
                val failNames = mutableListOf<String>()

                uris.forEach { uri ->
                    val fileName = uri.lastPathSegment?.substringAfterLast("/") ?: "plugin.tpk"
                    val tempFile = File(
                        context.cacheDir,
                        "temp_import_${System.currentTimeMillis()}_${fileName.substringAfterLast('/')}"
                    )
                    try {
                        if (!FileUtils.copyUriToFile(context, uri, tempFile)) {
                            failCount++
                            failNames.add(fileName)
                            return@forEach
                        }
                        val inspection = pluginManager.inspectTpk(tempFile)
                        if (inspection == null ||
                            inspection.signature.status == PluginSignatureStatus.INVALID
                        ) {
                            failCount++
                            failNames.add(fileName)
                            tempFile.delete()
                            return@forEach
                        }
                        val category = if (inspection.signature.status == PluginSignatureStatus.VALID) {
                            PluginTrustStore.category(context, inspection.signature.fingerprint)
                        } else {
                            PluginTrustStore.CATEGORY_UNKNOWN
                        }
                        if (category == PluginTrustStore.CATEGORY_OFFICIAL) {
                            safeFiles.add(tempFile to fileName)
                        } else {
                            risky.add(
                                BatchRiskCandidate(
                                    file = tempFile,
                                    fileName = fileName,
                                    pluginId = inspection.pluginId,
                                    name = inspection.name,
                                    versionName = inspection.versionName,
                                    signerCategory = category,
                                    signerSubject = inspection.signature.subject,
                                    signerFingerprint = inspection.signature.fingerprint
                                )
                            )
                        }
                    } catch (e: Exception) {
                        failCount++
                        failNames.add(fileName)
                        tempFile.delete()
                    }
                }

                pendingBatchSafeFiles = safeFiles
                pendingBatchFailCount = failCount
                pendingBatchFailNames = failNames

                if (risky.isEmpty()) {
                    installBatchFiles(safeFiles, emptySet())
                } else {
                    isLoading = false
                    batchRiskCandidates = risky
                }
            } catch (e: Exception) {
                AppLog.e(TAG, Str.get(R.string.batch_import_failed), e)
                showResultDialog = Str.get(R.string.batch_import_failed_e_message, e.message)
                isLoading = false
            }
        }
    }

    fun importPluginSet(uri: Uri) {
        scope.launch(Dispatchers.IO) {
            var importZip: File? = null
            var importExtractDir: File? = null
            try {
                isLoading = true
                exportProgress = Str.get(R.string.processing_plugin_set)

                val zipFile = File(context.cacheDir, "temp_plugin_set_${java.util.UUID.randomUUID()}.zip")
                importZip = zipFile
                if (!FileUtils.copyUriToFile(context, uri, zipFile)) {
                    showResultDialog = Str.get(R.string.failed_to_read_file)
                    return@launch
                }

                val extractDir = File(Constants.TEMP_DIR, "extract_${java.util.UUID.randomUUID()}")
                importExtractDir = extractDir
                if (!extractDir.mkdirs()) throw java.io.IOException("cannot create plugin extraction directory")

                var successCount = 0
                var failCount = 0
                val failNames = mutableListOf<String>()

                try {
                    java.util.zip.ZipFile(zipFile).use { zf ->
                        val entries = zf.entries()
                        var total = 0
                        var entryCount = 0
                        var declaredBytes = 0L
                        var processed = 0

                        while (entries.hasMoreElements()) {
                            val entry = entries.nextElement()
                            if (++entryCount > 100_000) throw java.io.IOException("plugin set has too many entries")
                            if (!entry.isDirectory && entry.name.endsWith(".tpk")) {
                                total++
                                if (entry.size > 0) {
                                    if (Long.MAX_VALUE - declaredBytes < entry.size) throw java.io.IOException("plugin set size overflow")
                                    declaredBytes += entry.size
                                    if (declaredBytes > 512L * 1024 * 1024) throw java.io.IOException("plugin set exceeds 512 MiB")
                                }
                            }
                        }

                        if (total == 0) {
                            showResultDialog = Str.get(R.string.no_tpk_files_found_in_the_plugin_set)
                            return@launch
                        }

                        val newEntries = zf.entries()
                        var extractedBytes = 0L
                        val seenNames = HashSet<String>()
                        while (newEntries.hasMoreElements()) {
                            val entry = newEntries.nextElement()
                            if (!entry.isDirectory && entry.name.endsWith(".tpk")) {
                                processed++
                                val fileName = File(entry.name).name
                                if (!seenNames.add(fileName)) {
                                    failCount++
                                    failNames.add(fileName)
                                    continue
                                }
                                exportProgress = Str.get(R.string.processing_filename_processed_total, fileName, processed, total)

                                val outFile = File(extractDir, fileName)
                                zf.getInputStream(entry).use { input ->
                                    outFile.outputStream().use { output ->
                                        val buffer = ByteArray(8192)
                                        while (true) {
                                            val n = input.read(buffer)
                                            if (n < 0) break
                                            extractedBytes += n
                                            if (extractedBytes > 512L * 1024 * 1024) throw java.io.IOException("plugin set exceeds 512 MiB")
                                            output.write(buffer, 0, n)
                                        }
                                    }
                                }

                                // 签名校验改由 installPlugin 内部按 pluginId 完成，这里不再重复校验
                                val info = pluginManager.installPlugin(outFile, fileName)
                                if (info != null) {
                                    successCount++
                                    AppLog.success(TAG, Str.get(R.string.import_successful_info_name, info.name))
                                } else {
                                    failCount++
                                    failNames.add(fileName)
                                }
                            }
                        }
                    }
                } finally {
                    zipFile.delete()
                    FileUtils.deleteRecursively(extractDir)
                }

                val message = if (failCount > 0) {
                    Str.get(R.string.import_result_count_fail, successCount, failCount, failNames.joinToString("\n"))
                } else {
                    Str.get(R.string.successfully_imported_successcount_p, successCount)
                }
                showResultDialog = message

                if (successCount > 0) {
                    loadPlugins()
                    refreshWidgets()
                    AppToast.success(context, Str.get(R.string.successfully_imported_successcount_p, successCount))
                }

            } catch (e: Exception) {
                AppLog.e(TAG, Str.get(R.string.failed_to_import_plugin_set), e)
                showResultDialog = Str.get(R.string.failed_to_import_plugin_set_e_messag, e.message)
            } finally {
                importZip?.let { if (it.exists()) it.delete() }
                importExtractDir?.let { FileUtils.deleteRecursively(it) }
                isLoading = false
                exportProgress = ""
            }
        }
    }

    fun exportSelectedPlugins() {
        val selectedIds = selectedPluginIds.toList()
        if (selectedIds.isEmpty()) {
            AppToast.warning(context, Str.get(R.string.please_select_plugins_to_export_first))
            return
        }

        scope.launch(Dispatchers.IO) {
            var exportStaging: File? = null
            try {
                isLoading = true
                exportProgress = Str.get(R.string.exporting_plugins)

                val exportDir = File(Constants.DOWNLOAD_DIR, "exports")
                if (!exportDir.isDirectory && !exportDir.mkdirs()) throw java.io.IOException("cannot create plugin export directory")

                val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
                val zipFile = File(exportDir, "Plugins_${selectedIds.size}_$timestamp.zip")
                val zipStaging = File(exportDir, ".${zipFile.name}.${java.util.UUID.randomUUID()}.part")
                exportStaging = zipStaging

                var successCount = 0
                val failedList = mutableListOf<String>()

                java.util.zip.ZipOutputStream(
                    java.io.FileOutputStream(zipStaging)
                ).use { zos ->
                    selectedIds.forEach { pluginId ->
                        val info = pluginManager.getPluginInfo(pluginId)
                        if (info != null) {
                            val pluginDir = pluginManager.getPluginDirFile(pluginId)
                            if (pluginDir != null && pluginDir.exists()) {
                                exportProgress = Str.get(R.string.exporting_info_name, info.name)
                                addPluginDirToZip(zos, pluginDir, "${info.pluginId}/")
                                successCount++
                                AppLog.success(TAG, Str.get(R.string.export_successful_info_name, info.name))
                            } else {
                                failedList.add(Str.get(R.string.info_name_directory_does_not_exist, info.name))
                            }
                        } else {
                            failedList.add(Str.get(R.string.pluginid_plugin_does_not_exist, pluginId))
                        }
                    }
                }

                if (zipFile.exists() && !zipFile.isFile) throw java.io.IOException("plugin export target is not a file")
                if (!zipStaging.renameTo(zipFile)) {
                    val backup = File(exportDir, ".${zipFile.name}.rollback_${java.util.UUID.randomUUID()}")
                    val hadTarget = zipFile.exists()
                    if (hadTarget && !zipFile.renameTo(backup)) throw java.io.IOException("cannot preserve previous plugin export")
                    if (!zipStaging.renameTo(zipFile)) {
                        if (hadTarget && !backup.renameTo(zipFile)) {
                            throw java.io.IOException("cannot publish plugin export; previous file retained at ${backup.path}")
                        }
                        throw java.io.IOException("cannot publish plugin export")
                    }
                    if (hadTarget && !backup.delete()) AppLog.w(TAG, "previous plugin export retained at ${backup.path}")
                }

                val message = if (failedList.isNotEmpty()) {
                    Str.get(R.string.export_result_count_fail, successCount, zipFile.absolutePath, failedList.size, failedList.joinToString("\n"))
                } else {
                    Str.get(R.string.successfully_exported_successcount_p_2, successCount, zipFile.absolutePath)
                }
                showResultDialog = message

                AppToast.success(context, Str.get(R.string.successfully_exported_successcount_p, successCount))

                selectedPluginIds = emptySet()
                // 11.txt 第 1 条：导出完成 = 这轮多选结束，自动退出多选态。
                selectionMode = false

            } catch (e: Exception) {
                AppLog.e(TAG, Str.get(R.string.failed_to_export_plugin), e)
                showResultDialog = Str.get(R.string.export_failed_e_message, e.message)
            } finally {
                exportStaging?.let { if (it.exists()) it.delete() }
                isLoading = false
                exportProgress = ""
            }
        }
    }

    fun uninstallPlugin(plugin: PluginInfo) {
        scope.launch(Dispatchers.IO) {
            try {
                isLoading = true
                // F-07：uninstallPlugin 返回 false（ID 非法/目录删除失败）时原先完全静默
                val ok = pluginManager.uninstallPlugin(plugin.pluginId)
                if (ok) {
                    loadPlugins()
                    refreshWidgets()
                    AppLog.success(TAG, Str.get(R.string.uninstall_successful_plugin_name, plugin.name))
                    showDeleteDialog = null
                } else {
                    AppLog.e(TAG, Str.get(R.string.uninstall_failed))
                    AppToast.error(context, Str.get(R.string.uninstall_failed_e_message, plugin.name))
                }
            } catch (e: Exception) {
                AppLog.e(TAG, Str.get(R.string.uninstall_failed), e)
                AppToast.error(context, Str.get(R.string.uninstall_failed_e_message, e.message))
            } finally {
                isLoading = false
            }
        }
    }

    fun uninstallPluginsBatch(ids: Set<String>) {
        if (ids.isEmpty()) {
            batchDeleteIds = emptySet()
            return
        }
        scope.launch(Dispatchers.IO) {
            try {
                isLoading = true
                val successList = pluginManager.uninstallPluginsBatch(ids.toList())
                val failedIds = ids - successList.toSet()
                loadPlugins()
                refreshWidgets()
                batchDeleteIds = emptySet()
                selectedPluginIds = emptySet()
                if (failedIds.isEmpty()) {
                    AppToast.success(context, Str.get(R.string.uninstall_successful_plugin_count, successList.size))
                } else {
                    AppToast.warning(
                        context,
                        Str.get(R.string.batch_uninstall_result_success_failed, successList.size, failedIds.size)
                    )
                }
                AppLog.success(TAG, Str.get(R.string.batch_uninstall_result_success_failed, successList.size, failedIds.size))
            } catch (e: Exception) {
                AppLog.e(TAG, Str.get(R.string.uninstall_failed), e)
                AppToast.error(context, Str.get(R.string.uninstall_failed_e_message, e.message))
            } finally {
                isLoading = false
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        InAppFilePicker.OpenFile()
    ) { uri: Uri? ->
        uri?.let { importSinglePlugin(it) }
    }

    val batchImportLauncher = rememberLauncherForActivityResult(
        InAppFilePicker.OpenDocuments()
    ) { uris: List<Uri>? ->
        if (!uris.isNullOrEmpty()) {
            batchImportPlugins(uris)
        }
    }

    val importZipLauncher = rememberLauncherForActivityResult(
        InAppFilePicker.OpenFile()
    ) { uri: Uri? ->
        uri?.let { importPluginSet(it) }
    }

    LaunchedEffect(Unit) {
        // 10.txt 第 2 条：loadPlugins 现在是强制刷新（直接扫盘），必须放到 IO 线程。
        // 首帧先挂骨架：否则扫描完成前 plugins 还是空列表，会闪一下「暂无插件」。
        isLoading = true
        try {
            withContext(Dispatchers.IO) { loadPlugins() }
        } finally {
            isLoading = false
        }
        AppLog.i(TAG, Str.get(R.string.plugin_management_ui_initialized))
    }

    // 10.txt 第 2 条：系统返回键在多选态下先退出多选，而不是直接离开页面。
    // 顶部返回箭头走的是同一条逻辑；这里补上手势/实体返回键，行为才一致。
    BackHandler(enabled = selectionMode && !drawerState.isOpen) {
        selectionMode = false
        selectedPluginIds = emptySet()
    }

    UnifiedModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            UnifiedModalDrawerSheet(
                modifier = Modifier.width(280.dp),
                drawerContainerColor = MaterialTheme.colorScheme.background
            ) {
                val textPrimary = if (UIConfig.shouldUseDarkTheme()) Color(0xFFD0D0D0) else Color(0xFF333333)
                val textSecondary = if (UIConfig.shouldUseDarkTheme()) Color(0xFFB0B0B0) else Color(0xFF666666)

                Box(modifier = Modifier.fillMaxSize()) {
                    val widthPx = with(LocalDensity.current) { 280.dp.toPx() }
                    val heightPx = with(LocalDensity.current) { 600.dp.toPx() }
                    val gradientBrush = gradientBackgroundBrush(widthPx, heightPx)
                    // 液态玻璃抽屉自己会绘制背景，内层再铺渐变会把玻璃盖死。
                    if (gradientBrush != null && !isLiquidGlassStyle()) {
                        Box(modifier = Modifier.fillMaxSize().background(gradientBrush))
                    }
                    Box(modifier = Modifier.fillMaxHeight().navigationBarsPadding()) {
                        Column(
                            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                        ) {
                            Spacer(Modifier.height(140.dp))
                            categories.forEach { category ->
                                val isSelected = selectedCategory == category
                                val neu = UIConfig.isNeumorphismEnabled()
                                val isDark = UIConfig.shouldUseDarkTheme()

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 2.dp)
                                        .then(
                                            if (neu) {
                                                Modifier.neuRaised(
                                                    RoundedCornerShape(12.dp), isDark, NeuDefaults.Intensity.LIGHT,
                                                    cornerRadius = 12.dp, backgroundColor = Color.Transparent
                                                ).background(
                                                    if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                                    else MaterialTheme.colorScheme.surface,
                                                    RoundedCornerShape(12.dp)
                                                )
                                            } else Modifier
                                        )
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            selectedCategory = category
                                            drawerScope.launch { drawerState.close() }
                                        }
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        if (isSelected) Icons.Default.CheckCircle else Icons.Default.Circle,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp),
                                        tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        text = category,
                                        fontSize = 14.sp,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            Spacer(Modifier.height(48.dp))
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp)
                                .then(if (isLiquidGlassStyle()) Modifier else Modifier.background(MaterialTheme.colorScheme.background))
                                .padding(top = 48.dp, start = 20.dp, end = 20.dp, bottom = 20.dp)
                                .align(Alignment.TopCenter)
                        ) {
                            Column {
                                Text(
                                    Str.get(R.string.category),
                                    color = textPrimary,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    selectedCategory,
                                    color = textSecondary,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }
        },
        gesturesEnabled = true
    ) {
    UnifiedScaffold(
        containerColor = AppColors.pageBackground(),
        topBar = {
            ManageTopAppBar(
                titleText = if (selectionMode) {
                    Str.get(R.string.selectedpluginids_size_selected, selectedPluginIds.size)
                } else {
                    Str.get(R.string.plugin_management)
                },
                onBack = {
                    // 10.txt 第 2 条：多选态下返回键先退出多选，避免误退出整个页面。
                    if (selectionMode) {
                        selectionMode = false
                        selectedPluginIds = emptySet()
                    } else {
                        onBack()
                    }
                },
                actions = {
                    UnifiedIconButton(
                        icon = Icons.Default.Menu,
                        onClick = {
                            drawerScope.launch { drawerState.open() }
                        },
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    UnifiedIconButton(
                        icon = if (selectionMode) Icons.Default.Close else Icons.Default.Checklist,
                        onClick = {
                            selectionMode = !selectionMode
                            selectedPluginIds = emptySet()
                        },
                        tint = if (selectionMode) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            )
        }
    ) { paddingValues ->
        UnifiedPullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = {
                scope.launch(Dispatchers.IO) {
                    isRefreshing = true
                    loadPlugins()
                    delay(400)
                    lastRefreshTime = currentTimeString()
                    isRefreshing = false
                }
            },
            state = pullRefreshState,
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            indicator = {
                PullRefreshIndicator(
                    isRefreshing = isRefreshing,
                    state = pullRefreshState,
                    modifier = Modifier.align(Alignment.TopCenter)
                )
            }
        ) {
        val manageListState = rememberLazyListState()
        Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = manageListState,
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(16.dp)
                .unifiedVerticalScrollBar(manageListState),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            item { Spacer(modifier = Modifier.height(8.dp)) }
            item {
                LastUpdatedCaption(
                    time = lastRefreshTime,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }
            item {
                UnifiedTextField(
                    value = searchText,
                    onValueChange = { searchText = it },
                    placeholder = Str.get(R.string.search_plugins),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 14.dp),
                    leadingIcon = Icons.Default.Search
                )
            }

        if (selectedCategory != Str.get(R.string.all)) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    UnifiedSurface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(AppDimens.radiusSmall)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = selectedCategory,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            UnifiedIconButton(
                                icon = Icons.Default.Close,
                                onClick = { selectedCategory = Str.get(R.string.all) },
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }
        }

        if (exportProgress.isNotEmpty()) {
            item {
                UnifiedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UnifiedCircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = exportProgress,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // 10.txt 第 2 条：多选态下把「导入」整行收起，操作区只留当前该做的事；
        // 退出多选后导入按钮原样回来。这样列表上方的按钮不会同时出现两排。
        if (!selectionMode) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    UnifiedButton(
                        text = Str.get(R.string.import_label),
                        icon = Icons.Default.FileUpload,
                        onClick = { importLauncher.launch("*/*") },
                        modifier = Modifier.weight(1f),
                        enabled = !isLoading
                    )
                    UnifiedButton(
                        text = Str.get(R.string.batch),
                        icon = Icons.Default.Add,
                        onClick = { batchImportLauncher.launch(arrayOf("*/*")) },
                        modifier = Modifier.weight(1f),
                        enabled = !isLoading,
                        variant = ButtonVariant.Outlined
                    )
                    UnifiedButton(
                        text = Str.get(R.string.plugin_set),
                        icon = Icons.Default.Archive,
                        onClick = { importZipLauncher.launch("application/zip") },
                        modifier = Modifier.weight(1f),
                        enabled = !isLoading,
                        variant = ButtonVariant.Outlined
                    )
                }
            }
        }

        // 计数 / 全选放在操作按钮**之前**：先回答「选了多少、还能选哪些」，
        // 再给出「对这些选择做什么」。与文件管理器的多选栏同一顺序。
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (selectionMode) {
                        Str.get(R.string.selectedpluginids_size_selected, selectedPluginIds.size)
                    } else {
                        Str.get(R.string.filteredplugins_size_plugin_s_in_tot, filteredPlugins.size)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (selectionMode) {
                    UnifiedButton(
                        text = if (selectedPluginIds.size == filteredPlugins.size) {
                            Str.get(R.string.deselect_all_2)
                        } else {
                            Str.get(R.string.select_all)
                        },
                        onClick = {
                            // 11.txt 第 1 条：全选之后再点「取消全选」必须真的收掉整排勾。
                            // 原先只清 selectedPluginIds、selectionMode 还留着，界面上只是
                            // 勾没了，用户看着就像「点了不动」；这里连多选态一起退出，
                            // 与右上角叉 / 返回键同一个结果。
                            if (selectedPluginIds.size == filteredPlugins.size) {
                                selectedPluginIds = emptySet()
                                selectionMode = false
                            } else {
                                selectedPluginIds = filteredPlugins.map { it.pluginId }.toSet()
                            }
                        },
                        variant = ButtonVariant.Text,
                        size = ButtonSize.Small
                    )
                }
            }
        }

        if (selectionMode) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    UnifiedButton(
                        text = Str.get(R.string.export_selectedpluginids_size, selectedPluginIds.size),
                        icon = Icons.Default.FileDownload,
                        onClick = { exportSelectedPlugins() },
                        modifier = Modifier.weight(1f),
                        enabled = selectedPluginIds.isNotEmpty() && !isLoading,
                        variant = ButtonVariant.Outlined
                    )
                    UnifiedButton(
                        text = Str.get(R.string.delete),
                        icon = Icons.Default.Delete,
                        onClick = {
                            if (selectedPluginIds.isNotEmpty()) {
                                batchDeleteIds = selectedPluginIds.toSet()
                            }
                        },
                        modifier = Modifier.weight(1f),
                        enabled = selectedPluginIds.isNotEmpty() && !isLoading,
                        variant = ButtonVariant.Outlined
                    )
                    UnifiedButton(
                        text = Str.get(R.string.btn_change_category),
                        icon = Icons.Default.Category,
                        onClick = { categoryTargetIds = selectedPluginIds.toSet() },
                        modifier = Modifier.weight(1f),
                        enabled = selectedPluginIds.isNotEmpty() && !isLoading,
                        variant = ButtonVariant.Outlined
                    )
                }
            }
        }

        when {
            isLoading && plugins.isEmpty() -> item {
                PluginListSkeleton(
                    modifier = Modifier.fillParentMaxSize()
                )
            }
            // F-04：空态收口到 UnifiedEmptyState（与插件库页同口径）
            filteredPlugins.isEmpty() -> item {
                UnifiedEmptyState(
                    icon = Icons.Default.Extension,
                    title = if (searchText.isNotEmpty() || selectedCategory != Str.get(R.string.all)) {
                        Str.get(R.string.no_matching_plugins)
                    } else {
                        Str.get(R.string.no_installed_plugins)
                    },
                    subtitle = if (searchText.isEmpty() && selectedCategory == Str.get(R.string.all)) {
                        Str.get(R.string.tap_the_import_button_to_import_plugin)
                    } else {
                        null
                    },
                    modifier = Modifier.fillParentMaxSize()
                )
            }
            else -> itemsIndexed(filteredPlugins, key = { _, plugin -> plugin.pluginId }) { index, plugin ->
                PluginManageItem(
                    plugin = plugin,
                    isSelected = selectedPluginIds.contains(plugin.pluginId),
                    selectionMode = selectionMode,
                    isModified = plugin.pluginId in modifiedPluginIds,
                    modifier = Modifier.animateItem(),
                    onToggle = {
                        selectedPluginIds = if (selectedPluginIds.contains(plugin.pluginId)) {
                            selectedPluginIds - plugin.pluginId
                        } else {
                            selectedPluginIds + plugin.pluginId
                        }
                    },
                    onOpen = { PluginShortcutHelper.createShortcut(context, plugin) },
                    onDelete = { showDeleteDialog = plugin },
                    onDetail = { showDetailDialog = plugin },
                    onLongPress = {
                        if (selectionMode) {
                            selectedPluginIds = if (selectedPluginIds.contains(plugin.pluginId)) {
                                selectedPluginIds - plugin.pluginId
                            } else {
                                selectedPluginIds + plugin.pluginId
                            }
                        } else {
                            selectionMode = true
                            selectedPluginIds = setOf(plugin.pluginId)
                        }
                    }
                )
            }
        }
        }
    }
    }
    }
    }

    // ==================== 删除确认对话框 ====================
    if (showDeleteDialog != null) {
        UnifiedConfirmDialog(
            title = Str.get(R.string.confirm_delete),
            message = Str.get(R.string.delete_plugin_showdeletedialog_name_, showDeleteDialog!!.name),
            confirmText = Str.get(R.string.delete),
            dismissText = Str.get(R.string.cancel),
            onConfirm = {
                showDeleteDialog?.let { uninstallPlugin(it) }
            },
            onDismiss = { showDeleteDialog = null },
            isDestructive = true
        )
    }

    // ==================== 批量删除确认对话框 ====================
    if (batchDeleteIds.isNotEmpty()) {
        UnifiedConfirmDialog(
            title = Str.get(R.string.confirm_delete),
            message = Str.get(R.string.delete_selected_plugins_count, batchDeleteIds.size),
            confirmText = Str.get(R.string.delete),
            dismissText = Str.get(R.string.cancel),
            onConfirm = { uninstallPluginsBatch(batchDeleteIds) },
            onDismiss = { batchDeleteIds = emptySet() },
            isDestructive = true
        )
    }

    // ==================== B5：非官方插件安装风险提示 ====================
    if (riskPlugin != null) {
        val plugin = riskPlugin!!
        val signerCategory = com.UIN.Tool.plugin.PluginRiskNotice
            .installedSignerCategory(context, plugin.pluginId)
        com.UIN.Tool.ui.components.RiskNoticeDialog(
            title = Str.get(R.string.risk_notice_install_title, plugin.name),
            message = Str.get(R.string.risk_notice_body),
            signerCategory = signerCategory,
            onDismiss = {
                com.UIN.Tool.plugin.PluginRiskNotice.markInstallSeen(context, plugin)
                riskPlugin = null
                val next = pendingRiskPlugins.firstOrNull()
                if (next != null) {
                    pendingRiskPlugins = pendingRiskPlugins.drop(1)
                    riskPlugin = next
                } else {
                    pendingResultAfterRisk?.let {
                        showResultDialog = it
                        pendingResultAfterRisk = null
                    }
                }
            }
        )
    }

    // ==================== 9.txt 第 2 条：批量导入多选确认 ====================
    if (batchRiskCandidates.isNotEmpty()) {
        BatchImportRiskDialog(
            candidates = batchRiskCandidates,
            onDismiss = {
                // 取消：官方包与候选包都还没装，清掉缓存文件，结果不再提示。
                pendingBatchSafeFiles.forEach { it.first.delete() }
                batchRiskCandidates.forEach { it.file.delete() }
                batchRiskCandidates = emptyList()
                pendingBatchSafeFiles = emptyList()
                pendingBatchFailCount = 0
                pendingBatchFailNames = emptyList()
            },
            onConfirm = { selectedPaths ->
                val selected = batchRiskCandidates.filter {
                    selectedPaths.contains(it.file.absolutePath)
                }
                val skipped = batchRiskCandidates.filterNot {
                    selectedPaths.contains(it.file.absolutePath)
                }
                skipped.forEach { it.file.delete() }
                val files = pendingBatchSafeFiles + selected.map { it.file to it.fileName }
                val riskyIds = selected.map { it.pluginId }.toSet()
                batchRiskCandidates = emptyList()
                installBatchFiles(files, riskyIds)
            }
        )
    }

    // ==================== 操作结果对话框 ====================
    if (showResultDialog != null) {
        UnifiedInfoDialog(
            title = Str.get(R.string.result),
            message = showResultDialog!!,
            onDismiss = { showResultDialog = null }
        )
    }

    // ==================== 插件详情对话框（plugin.json 字段 + 文件结构 + 大小） ====================
    if (showDetailDialog != null) {
        PluginDetailDialog(
            plugin = showDetailDialog!!,
            onDismiss = { showDetailDialog = null },
            onChangeCategory = { categoryTargetIds = setOf(showDetailDialog!!.pluginId) },
            onUninstall = { showDeleteDialog = showDetailDialog }
        )
    }

    // ==================== 更换分类对话框 ====================
    if (categoryTargetIds.isNotEmpty()) {
        CategoryChangeDialog(
            targetPluginIds = categoryTargetIds,
            onDismiss = { categoryTargetIds = emptySet() },
            onCategoryUpdated = {
                // 10.txt 第 2 条：分类改完同样要重扫插件目录，别阻塞主线程。
                scope.launch(Dispatchers.IO) {
                    loadPlugins()
                    refreshWidgets()
                }
            }
        )
    }

}

// ==================== 辅助函数 ====================

private fun addPluginDirToZip(
    zos: java.util.zip.ZipOutputStream,
    dir: File,
    basePath: String
) {
    if (!dir.isDirectory || java.nio.file.Files.isSymbolicLink(dir.toPath())) {
        throw java.io.IOException("plugin directory is missing or symbolic: ${dir.path}")
    }
    val children = dir.listFiles() ?: throw java.io.IOException("cannot list plugin directory: ${dir.path}")
    children.forEach { file ->
        if (file.name.startsWith(".")) return@forEach
        if (java.nio.file.Files.isSymbolicLink(file.toPath())) {
            throw java.io.IOException("symbolic links are not supported in plugin exports: ${file.path}")
        }
        val entryName = basePath + file.name
        if (file.isDirectory()) {
            zos.putNextEntry(java.util.zip.ZipEntry("$entryName/"))
            zos.closeEntry()
            addPluginDirToZip(zos, file, "$entryName/")
        } else {
            zos.putNextEntry(java.util.zip.ZipEntry(entryName))
            java.io.FileInputStream(file).use { fis -> fis.copyTo(zos) }
            zos.closeEntry()
        }
    }
}

// ==================== 插件列表项 ====================

@Composable
fun PluginManageItem(
    plugin: PluginInfo,
    isSelected: Boolean,
    selectionMode: Boolean,
    modifier: Modifier = Modifier,
    isModified: Boolean = false,
    onToggle: () -> Unit,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
    onDetail: () -> Unit,
    /** 10.txt 第 2 条：长按 = 进入多选并选中这一项（已在多选态则切换）。 */
    onLongPress: () -> Unit = onToggle
) {
    val context = LocalContext.current
    // 签名分类是唯一的来源证据：官方锚点只认证书指纹，不看 sourceId / trustLevel。
    val signerCategory = remember(plugin.pluginId) {
        com.UIN.Tool.plugin.PluginRiskNotice.installedSignerCategory(context, plugin.pluginId)
    }

    UnifiedCard(
        modifier = modifier.fillMaxWidth(),
        // 10.txt 第 2 条：选中态必须画在卡片**自己的底**上。
        // 原先用 `Modifier.background(...)` 叠在 UnifiedCard 外面，会被 Card 的
        // 不透明 surface 整个盖住（只有玻璃模式下隐约透一点），等于「选了看不出来」。
        // 这里直接把底色换成「surface 混入 18% primary」，明暗主题都能一眼分辨，
        // 且不透明底在玻璃模式下同样成立。
        containerColor = if (isSelected) {
            lerp(
                MaterialTheme.colorScheme.surface,
                MaterialTheme.colorScheme.primary,
                0.18f
            )
        } else null,
        // 10.txt 第 2 条：多选态下点整行 = 勾选/取消，不再弹详情；
        // 长按任意一行 = 进入多选并选中它。这是列表多选最常见的思维模型。
        onClick = { if (selectionMode) onToggle() else onDetail() },
        onLongClick = onLongPress
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selectionMode) {
                UnifiedCheckbox(
                    checked = isSelected,
                    onCheckedChange = { onToggle() },
                    modifier = Modifier.size(36.dp)
                )
            }

            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(
                        MaterialTheme.colorScheme.surfaceVariant,
                        RoundedCornerShape(AppDimens.radiusMedium)
                    ),
                contentAlignment = Alignment.Center
            ) {
                PluginIcon(plugin, 44.dp)
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = plugin.name,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Medium
                        ),
                        modifier = Modifier.weight(1f, fill = false)
                    )

                    // B4：安装后文件被改过 —— 常驻角标，不拦加载
                    if (isModified) {
                        UnifiedSurface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = RoundedCornerShape(AppDimens.radiusSmall)
                        ) {
                            Text(
                                text = Str.get(R.string.modified),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    // B5：非官方签名常驻角标（官方签名不显示，避免视觉噪音）
                    if (signerCategory != com.UIN.Tool.plugin.signature.PluginTrustStore.CATEGORY_OFFICIAL) {
                        UnifiedSurface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(AppDimens.radiusSmall)
                        ) {
                            Text(
                                text = com.UIN.Tool.plugin.signature.signerCategoryLabel(signerCategory),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                }

                Text(
                    text = plugin.pluginId,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    UnifiedSurface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(AppDimens.radiusSmall)
                    ) {
                        Text(
                            text = "v${plugin.versionName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }

                    UnifiedSurface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(AppDimens.radiusSmall)
                    ) {
                        Text(
                            text = plugin.displayCategory(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }

                    if (plugin.isWebPlugin()) {
                        UnifiedSurface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(AppDimens.radiusSmall)
                        ) {
                            Text(
                                text = Str.get(R.string.web_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    } else {
                        UnifiedSurface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(AppDimens.radiusSmall)
                        ) {
                            Text(
                                text = Str.get(R.string.native_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }

                }
            }

            // 11.txt 第 1 条：多选态下右侧的「加号（创建快捷方式）/ 删除」整排收起。
            // 多选时整行点击的语义是勾选，旁边再挂两个单条操作既容易误触，
            // 也和底部「批量删除」重复；退出多选后原样回来。
            if (!selectionMode) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    UnifiedIconButton(
                        icon = Icons.Default.Add,
                        onClick = onOpen,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        contentDescription = Str.get(R.string.add_shortcut),
                        modifier = Modifier.size(32.dp)
                    )

                    UnifiedIconButton(
                        icon = Icons.Default.Delete,
                        onClick = onDelete,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
        }
    }
}

/** 详情弹窗底部的网格按钮：标签 / 语义色 / 图标 / 点击。 */
private data class PluginDetailAction(
    val label: String,
    val variant: ButtonVariant,
    val icon: androidx.compose.ui.graphics.vector.ImageVector?,
    val onClick: () -> Unit
)

// ==================== 插件详情对话框（插件信息 + 文件结构 + 大小） ====================

@Composable
fun PluginDetailDialog(
    plugin: PluginInfo,
    onDismiss: () -> Unit,
    onChangeCategory: (() -> Unit)? = null,
    onUninstall: (() -> Unit)? = null
) {
    val pluginManager = ServiceLocator.getPluginManager()
    val context = LocalContext.current
    val pluginDir = pluginManager.getPluginDirFile(plugin.pluginId)

    // 读 plugin.json + 三趟目录遍历都是 IO，且每次开详情都重跑 —— 原来写在 remember
    // 里，组合期在主线程跑，插件目录一大打开就卡（d20 横向排查）。整段挪到 IO。
    var dirSize by remember { mutableStateOf(0L) }
    var fileCount by remember { mutableStateOf(0) }
    var fileTree by remember { mutableStateOf("") }
    var loadBlocked by remember { mutableStateOf(false) }
    var manifestChanged by remember { mutableStateOf(false) }
    var signerFingerprint by remember(plugin.pluginId) { mutableStateOf("") }
    var signerCategory by remember(plugin.pluginId) { mutableStateOf("") }
    LaunchedEffect(plugin.pluginId) {
        withContext(Dispatchers.IO) {
            manifestChanged = pluginManager.isPluginManifestChanged(plugin.pluginId)
            loadBlocked = pluginManager.isPluginLoadBlocked(plugin.pluginId)
            val fingerprint = PluginTrustStore.installedSigner(context, plugin.pluginId)
            signerFingerprint = fingerprint
            signerCategory = if (fingerprint.isEmpty()) {
                PluginTrustStore.CATEGORY_UNKNOWN
            } else {
                PluginTrustStore.category(context, fingerprint)
            }
        }
    }
    LaunchedEffect(plugin.pluginId) {
        withContext(Dispatchers.IO) {
            // 大小与文件数一次遍历拿全（原来是两趟 walkTopDown，白走一遍）
            if (pluginDir != null) {
                val (size, count) = dirStats(pluginDir)
                dirSize = size
                fileCount = count
                fileTree = buildFileTree(pluginDir)
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        UnifiedCard(
            modifier = Modifier
                // e22：先封顶再铺比例（顺序反了上限就白设），与其它弹窗同一宽度口径
                .widthIn(max = AppDimens.dialogMaxWidth)
                .fillMaxWidth(AppDimens.dialogWidthFraction)
                // 6.txt：详情字段多，弹窗加高；内容本身在 LazyColumn 里滚动
                .heightIn(max = 620.dp)
                .dialogBackgroundOf(RoundedCornerShape(AppDimens.dialogCornerRadius)),
            containerColor = Color.Transparent,
            shape = RoundedCornerShape(AppDimens.dialogCornerRadius)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
            ) {
                // ==================== 头部 ====================
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(bottom = 4.dp)
                ) {
                    Icon(
                        Icons.Default.Extension,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        Str.get(R.string.plugin_details),
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    )
                }

                Text(
                    text = "${plugin.name}  (${plugin.pluginId})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(AppDimens.cardSpacing)
                ) {
                    item {
                        DetailKeyValue(
                            Str.get(R.string.plugin_install_signature_info),
                            when {
                                signerFingerprint == PluginTrustStore.UNSIGNED_SIGNER ->
                                    Str.get(R.string.plugin_signer_unsigned)
                                signerFingerprint.isEmpty() -> Str.get(R.string.plugin_signer_unknown)
                                else -> signerCategoryLabel(signerCategory)
                            }
                        )
                        if (signerFingerprint.isNotEmpty() &&
                            signerFingerprint != PluginTrustStore.UNSIGNED_SIGNER
                        ) {
                            DetailKeyValue(
                                "",
                                formatFingerprint(signerFingerprint),
                                isMonospace = true
                            )
                        }
                    }

                    item {
                        SectionHeader(
                            Str.get(R.string.plugin_info), // 改为"插件信息"
                            MaterialTheme.colorScheme.primary
                        )
                        DetailKeyValue(
                            Str.get(R.string.plugin_id), plugin.pluginId
                        )
                        DetailKeyValue(
                            Str.get(R.string.version_code), plugin.version.toString()
                        )
                        DetailKeyValue(
                            Str.get(R.string.version_name), plugin.versionName
                        )
                        DetailKeyValue(
                            Str.get(R.string.min_host_version), plugin.minHostVersion.toString()
                        )
                        DetailKeyValue(
                            Str.get(R.string.api_level), plugin.apiLevel.toString()
                        )
                        DetailKeyValue(
                            Str.get(R.string.plugin_name), plugin.name
                        )
                        DetailKeyValue(
                            Str.get(R.string.author), plugin.author
                        )
                        DetailKeyValue(
                            Str.get(R.string.description), plugin.description
                        )
                        DetailKeyValue(
                            Str.get(R.string.category), plugin.displayCategory()
                        )
                        DetailKeyValue(
                            Str.get(R.string.ui_type), plugin.uiType
                        )
                        DetailKeyValue(
                            Str.get(R.string.entry_file), plugin.entry
                        )
                        DetailKeyValue(
                            Str.get(R.string.main_class), plugin.mainClass
                        )
                        DetailKeyValue(
                            Str.get(R.string.update_url), plugin.updateUrl
                        )
                        DetailKeyValue(
                            Str.get(R.string.plugin_notice_optional), plugin.notice
                        )
                        if (plugin.dependencies.isNotEmpty()) {
                            DetailKeyValue(
                                Str.get(R.string.dependencies),
                                plugin.dependencies.joinToString(", ")
                            )
                        }
                        if (plugin.backendStartCommand.isNotEmpty()) {
                            DetailKeyValue(
                                Str.get(R.string.start_command_required),
                                plugin.backendStartCommand
                            )
                        }
                    }

                    item {
                        UnifiedDivider(
                            modifier = Modifier.padding(vertical = 8.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        )
                        SectionHeader(
                            Str.get(R.string.plugin_file_structure),
                            MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = fileTree.ifEmpty { Str.get(R.string.plugin_details_dir_not_found) },
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // ==================== 大小与统计 ====================
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    UnifiedSurface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(AppDimens.radiusMedium)
                    ) {
                        Text(
                            text = Str.get(R.string.plugin_size),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Text(
                        text = formatFileSize(dirSize),
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    UnifiedSurface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(AppDimens.radiusMedium)
                    ) {
                        Text(
                            text = Str.get(R.string.plugin_file_count, fileCount),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // 文件被改/无法验证：详情页给出提示和「忽略并加载」快捷方式；
                // 直接点「运行」时仍由 PluginHostActivity 弹三选一（忽略/卸载/退出）。
                if (loadBlocked) {
                    val container = if (manifestChanged) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.tertiaryContainer
                    }
                    val onContainer = if (manifestChanged) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onTertiaryContainer
                    }
                    UnifiedSurface(
                        color = container,
                        shape = RoundedCornerShape(AppDimens.radiusMedium),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = Str.get(R.string.plugin_integrity_modified_title),
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = onContainer
                            )
                            Text(
                                text = if (manifestChanged) {
                                    Str.get(R.string.plugin_integrity_manifest_changed)
                                } else {
                                    Str.get(R.string.plugin_integrity_modified_hint)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = onContainer
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    UnifiedButton(
                        text = Str.get(R.string.load_anyway),
                        onClick = {
                            if (pluginManager.acceptPluginIntegrity(plugin.pluginId)) {
                                loadBlocked = false
                                AppToast.warning(context, Str.get(R.string.plugin_integrity_accept_hint))
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp),
                        variant = ButtonVariant.Secondary,
                        icon = Icons.Outlined.Warning
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }

                // 6.txt 第 1 条：底部按钮改网格（两列均分），新增「更新」，去掉「关闭」。
                // 7.txt 第 3 条：文字按钮再小一档（12sp / 36dp），并左右收进 8dp、
                // 底部多留 8dp —— 叠上弹窗自身的 dialogPadding，按钮不再贴屏幕边缘。
                val actions = ArrayList<PluginDetailAction>()
                actions.add(
                    PluginDetailAction(
                        label = Str.get(R.string.run),
                        variant = ButtonVariant.Primary,
                        icon = Icons.Default.PlayArrow
                    ) {
                        ServiceLocator.getPluginManager().openPlugin(plugin.pluginId, context)
                        onDismiss()
                    }
                )
                actions.add(
                    PluginDetailAction(
                        label = Str.get(R.string.update),
                        variant = ButtonVariant.Secondary,
                        icon = Icons.Default.Refresh
                    ) {
                        // 已安装插件不在仓库索引里，更新地址由 plugin.json 的 updateUrl 提供；
                        // 没写地址就明确告诉用户，而不是给一个点了没反应的按钮。
                        val url = plugin.updateUrl.trim()
                        if (url.startsWith("http://") || url.startsWith("https://")) {
                            context.openUrl(url)
                            onDismiss()
                        } else {
                            AppToast.warning(context, Str.get(R.string.plugin_no_update_url))
                        }
                    }
                )
                if (onChangeCategory != null) {
                    actions.add(
                        PluginDetailAction(
                            label = Str.get(R.string.btn_change_category),
                            variant = ButtonVariant.Secondary,
                            icon = Icons.Default.Category
                        ) {
                            onChangeCategory()
                            onDismiss()
                        }
                    )
                }
                if (onUninstall != null) {
                    actions.add(
                        PluginDetailAction(
                            label = Str.get(R.string.btn_uninstall),
                            variant = ButtonVariant.Destructive,
                            icon = Icons.Default.Delete
                        ) {
                            onUninstall()
                            onDismiss()
                        }
                    )
                }

                actions.chunked(2).forEach { rowActions ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowActions.forEach { action ->
                            UnifiedButton(
                                text = action.label,
                                onClick = action.onClick,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp),
                                variant = action.variant,
                                size = ButtonSize.Small,
                                icon = action.icon
                            )
                        }
                        if (rowActions.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

// ==================== 更换分类对话框 ====================

@Composable
fun CategoryChangeDialog(
    targetPluginIds: Set<String>,
    onDismiss: () -> Unit,
    onCategoryUpdated: () -> Unit
) {
    val pluginManager = ServiceLocator.getPluginManager()
    val context = LocalContext.current
    val existingCategories = remember {
        pluginManager.getAllCategories()
            .filter { it != Str.get(R.string.all) }
            .distinct()
    }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var customCategory by remember { mutableStateOf("") }
    val category = customCategory.trim().ifEmpty { selectedCategory }

    UnifiedDialog(
        onDismissRequest = onDismiss,
        title = Str.get(R.string.btn_change_category),
        content = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(AppDimens.cardSpacing)
            ) {
                Text(
                    text = Str.get(R.string.select_category),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 200.dp),
                    verticalArrangement = Arrangement.spacedBy(AppDimens.cardSpacing)
                ) {
                    items(existingCategories) { itemCategory ->
                        UnifiedChip(
                            label = itemCategory,
                            selected = selectedCategory == itemCategory,
                            onClick = { selectedCategory = itemCategory },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (existingCategories.isEmpty()) {
                        item {
                            Text(
                                text = Str.get(R.string.uncategorized),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                UnifiedTextField(
                    value = customCategory,
                    onValueChange = { customCategory = it },
                    label = Str.get(R.string.custom_category),
                    placeholder = Str.get(R.string.custom_category),
                    leadingIcon = Icons.Default.Edit,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            UnifiedButton(
                text = Str.get(R.string.ok_2),
                onClick = {
                    val newCategory = category ?: return@UnifiedButton
                    targetPluginIds.forEach { id ->
                        pluginManager.updatePluginCategory(id, newCategory)
                    }
                    AppToast.success(context, Str.get(R.string.category_updated, newCategory))
                    onCategoryUpdated()
                    onDismiss()
                },
                enabled = category != null && category.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            )
        },
        dismissButton = {
            UnifiedDialogTextButton(onClick = onDismiss) {
                Text(Str.get(R.string.cancel))
            }
        }
    )
}

// ==================== 详情对话框内部组件 ====================

@Composable
private fun SectionHeader(
    title: String,
    color: androidx.compose.ui.graphics.Color
) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(
            fontWeight = FontWeight.Bold,
            color = color
        ),
        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
    )
}

@Composable
private fun DetailKeyValue(
    label: String,
    value: String,
    isMonospace: Boolean = false
) {
    if (value.isBlank()) return
    val context = LocalContext.current
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = { /* 单击无操作 */ },
                onLongClick = {
                    val clip = ClipData.newPlainText("PluginDetail", value)
                    clipboard.setPrimaryClip(clip)
                    AppToast.show(context, Str.get(R.string.copied_to_clipboard, value.take(30) + "…"))
                }
            ),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(140.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = if (isMonospace) androidx.compose.ui.text.font.FontFamily.Monospace else null
            ),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}

// ==================== 9.txt 第 2 条：批量导入多选风险确认 ====================

@Composable
private fun BatchImportRiskDialog(
    candidates: List<BatchRiskCandidate>,
    onDismiss: () -> Unit,
    onConfirm: (Set<String>) -> Unit
) {
    // 默认全选：用户想装哪些就取消哪些；路径作键，避免同名/同 ID 的包互相覆盖。
    var selected by remember(candidates) {
        mutableStateOf(candidates.map { it.file.absolutePath }.toSet())
    }
    val allSelected = selected.size == candidates.size

    UnifiedAlertDialog(
        onDismissRequest = onDismiss,
        widthFraction = 0.94f,
        maxWidth = 640.dp,
        title = { UnifiedTitleText(Str.get(R.string.batch_import_risk_title)) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = Str.get(R.string.batch_import_risk_warning),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
                Spacer(modifier = Modifier.height(AppDimens.spacingSmall))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            selected = if (allSelected) {
                                emptySet()
                            } else {
                                candidates.map { it.file.absolutePath }.toSet()
                            }
                        },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    UnifiedCheckbox(
                        checked = allSelected,
                        onCheckedChange = { checked ->
                            selected = if (checked) {
                                candidates.map { it.file.absolutePath }.toSet()
                            } else {
                                emptySet()
                            }
                        }
                    )
                    Text(
                        text = Str.get(R.string.select_all),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    candidates.forEach { candidate ->
                        val path = candidate.file.absolutePath
                        val checked = selected.contains(path)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selected = if (checked) selected - path else selected + path
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            UnifiedCheckbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    selected = if (isChecked) selected + path else selected - path
                                }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = candidate.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = Str.get(
                                        R.string.risk_notice_signature,
                                        signerCategoryLabel(candidate.signerCategory)
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (candidate.signerSubject.isNotEmpty()) {
                                    Text(
                                        text = candidate.signerSubject,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (candidate.signerFingerprint.isNotEmpty()) {
                                    Text(
                                        text = formatFingerprint(candidate.signerFingerprint),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            UnifiedButton(
                text = Str.get(R.string.install_selected),
                onClick = { onConfirm(selected) },
                enabled = selected.isNotEmpty()
            )
        },
        dismissButton = {
            UnifiedDialogTextButtonDismiss(onClick = onDismiss) {
                Text(Str.get(R.string.cancel))
            }
        }
    )
}

// ==================== 插件目录统计辅助函数 ====================

/** 一次遍历同时算大小与文件数 —— 原来是 `calculateDirSize`/`countDirFiles` 两趟走。 */
private fun dirStats(dir: File?): Pair<Long, Int> {
    if (dir == null || !dir.exists()) return 0L to 0
    var size = 0L
    var count = 0
    dir.walkTopDown().filter { it.isFile }.forEach { size += it.length(); count++ }
    return size to count
}

private fun buildFileTree(dir: File?): String {
    if (dir == null || !dir.exists()) return ""
    val sb = StringBuilder()
    dir.listFiles()?.sortedBy { if (it.isDirectory) 0 else 1 }?.forEach { file ->
        appendFileTree(sb, file, "")
    }
    return sb.toString().trim()
}

private fun appendFileTree(sb: StringBuilder, file: File, indent: String) {
    if (file.name.startsWith(".")) return
    sb.append(indent)
        .append(if (file.isDirectory) "[+] " else "    ")
        .append(file.name)
    if (file.isDirectory) {
        sb.append("/\n")
        val childIndent = indent + "    "
        file.listFiles()?.sortedBy { if (it.isDirectory) 0 else 1 }?.forEach { child ->
            appendFileTree(sb, child, childIndent)
        }
    } else {
        sb.append("  (").append(formatFileSize(file.length())).append(")\n")
    }
}
