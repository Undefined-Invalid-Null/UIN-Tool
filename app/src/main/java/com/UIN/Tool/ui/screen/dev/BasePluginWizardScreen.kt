// ui/screen/dev/BasePluginWizardScreen.kt
package com.UIN.Tool.ui.screen.dev

import com.UIN.Tool.R
import com.UIN.Tool.utils.Str
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.UIN.Tool.compiler.JavaToDexCompiler
import com.UIN.Tool.domain.model.PluginInfo
import com.UIN.Tool.log.Logger
import com.UIN.Tool.plugin.signature.PluginSigningKeys
import com.UIN.Tool.plugin.signature.PluginTrustStore
import com.UIN.Tool.ui.components.unified.*
import com.UIN.Tool.utils.AppLog
import com.UIN.Tool.utils.AppToast
import com.UIN.Tool.constants.AppConstants as Constants
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import com.UIN.Tool.ui.theme.AppColors
import com.UIN.Tool.ui.theme.AppDimens
import kotlinx.coroutines.Dispatchers
import com.UIN.Tool.ui.screen.files.InAppFilePicker

private const val TAG = "BasePluginWizardScreen"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BasePluginWizardScreen(
    onFinish: () -> Unit,
    uiType: String = "native",
    backendType: String = ""
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // ✅ 使用 viewModel() 让 ViewModel 在 Activity 重建（旋转）时保留，
    //    并用 applicationContext 避免持有 Activity 引用导致泄漏。
    val appContext = context.applicationContext
    val viewModel: PluginWizardViewModel = viewModel(
        key = "plugin_wizard_${uiType}_$backendType",
        factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return PluginWizardViewModel(appContext, uiType, backendType) as T
            }
        }
    )

    var currentStep by rememberSaveable { mutableStateOf(0) }

    // ==================== 签名密钥（7.1.0）====================
    var signingMode by rememberSaveable { mutableStateOf(PluginSigningKeys.DEFAULT_ID) }
    var selectedSigningKeyId by rememberSaveable { mutableStateOf("") }
    var defaultSigningKey by remember { mutableStateOf<PluginSigningKeys.KeySummary?>(null) }
    var customSigningKeys by remember { mutableStateOf(emptyList<PluginSigningKeys.KeySummary>()) }
    var signingGenerating by remember { mutableStateOf(true) }
    var signingUnavailable by remember { mutableStateOf(false) }
    var signingError by remember { mutableStateOf("") }
    var signingRevision by remember { mutableIntStateOf(0) }

    var pendingSigningJksUri by remember { mutableStateOf<Uri?>(null) }
    var pendingSigningJksName by remember { mutableStateOf("") }
    var signingJksPassword by remember { mutableStateOf("") }
    var signingJksAlias by remember { mutableStateOf("") }
    var showSigningJksDialog by remember { mutableStateOf(false) }

    var pendingSigningExportUri by remember { mutableStateOf<Uri?>(null) }
    var signingExportPassword by remember { mutableStateOf("") }
    var signingExportConfirm by remember { mutableStateOf("") }
    var showSigningExportDialog by remember { mutableStateOf(false) }

    LaunchedEffect(signingRevision) {
        signingGenerating = true
        val pair = withContext(Dispatchers.IO) {
            val generated = PluginSigningKeys.ensureDefault(appContext)
            generated to PluginSigningKeys.customSummaries(appContext)
        }
        defaultSigningKey = pair.first
        customSigningKeys = pair.second
        signingUnavailable = pair.first == null
        if (selectedSigningKeyId.isEmpty()) {
            selectedSigningKeyId = pair.second.firstOrNull()?.id.orEmpty()
        }
        signingGenerating = false
    }

    // 编辑 JSON 对话框状态
    var showJsonEditor by rememberSaveable { mutableStateOf(false) }
    var jsonDraft by rememberSaveable { mutableStateOf("") }

    // 配置页字段总览说明对话框
    var showStepOverview by rememberSaveable { mutableStateOf(false) }
    
    val hasBackend = backendType.isNotEmpty()
    
    val totalSteps = if (uiType == "native") {
        5
    } else if (uiType == "web" && backendType == "binary") {
        4
    } else if (uiType == "web" && backendType.isEmpty()) {
        4
    } else if (uiType == "cui") {
        4
    } else {
        5
    }

    val binaryFilePickerLauncher = rememberLauncherForActivityResult(
        InAppFilePicker.OpenFile()
    ) { uri: Uri? ->
        if (uri != null) {
            handleBinaryFileSelection(context, uri) { filePath ->
                viewModel.binaryFilePath.value = filePath
                AppToast.success(context, Str.get(R.string.binary_file_selected))
            }
        }
    }

    val webImportLauncher = rememberLauncherForActivityResult(
        InAppFilePicker.OpenFile()
    ) { uri: Uri? ->
        if (uri != null) {
            handleWebProjectImport(context, uri) { files, contents ->
                viewModel.updateFiles(files, contents)
                AppToast.success(context, Str.get(R.string.web_project_imported_files_size_file, files.size))
            }
        }
    }

    val codeEditorLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            // 6.2.0：编辑器直接写盘，向导按目录读回（不再走 Serializable HashMap）
            val dirPath = result.data?.getStringExtra("project_dir")
            if (dirPath != null) {
                viewModel.readDraft(java.io.File(dirPath))
            }
            AppToast.info(context, Str.get(R.string.code_updated_updatedfiles_size_file_, viewModel.fileList.value.size))
        }
    }

    val signingJksLauncher = rememberLauncherForActivityResult(
        InAppFilePicker.OpenFile()
    ) { uri: Uri? ->
        if (uri != null) {
            pendingSigningJksUri = uri
            pendingSigningJksName = uri.lastPathSegment?.substringAfterLast('/') ?: "key.jks"
            signingJksPassword = ""
            signingJksAlias = ""
            showSigningJksDialog = true
        }
    }

    val signingExportLauncher = rememberLauncherForActivityResult(
        InAppFilePicker.CreateDocument("application/octet-stream")
    ) { uri: Uri? ->
        if (uri != null) {
            pendingSigningExportUri = uri
            signingExportPassword = ""
            signingExportConfirm = ""
            showSigningExportDialog = true
        }
    }

    fun openCodeEditor() {
        viewModel.initDefaultFiles()
        // 6.2.0：草稿先落盘，Intent 只传路径，规避 TransactionTooLarge
        val draftDir = java.io.File(
            context.cacheDir,
            "editor_draft/" + System.currentTimeMillis()
        )
        if (!viewModel.writeDraft(draftDir)) {
            AppToast.error(context, Str.get(R.string.write_draft_failed_error_2))
            return
        }
        val intent = android.content.Intent(context, CodeEditorActivity::class.java)
        intent.putExtra("project_dir", draftDir.absolutePath)
        // 批次57②（用户指定）：插件草稿模式 —— 编辑器只显示向导文件（用户没关的设备
        // 文件签隐藏而非关闭），且草稿签不进会话缓存（插件代码不落编辑器缓存）。
        intent.putExtra("wizard_draft", true)
        intent.putExtra("ui_type", uiType)
        intent.putExtra("main_class", viewModel.mainClass.value)
        intent.putExtra("plugin_name", viewModel.pluginName.value)
        intent.putExtra("plugin_id", viewModel.pluginId.value)
        codeEditorLauncher.launch(intent)
    }

    fun buildPluginJson(): String {
        return try {
            val json = org.json.JSONObject().apply {
                put("pluginId", viewModel.pluginId.value)
                put("version", viewModel.pluginVersion.value.toIntOrNull() ?: 1)
                put("versionName", viewModel.pluginVersionName.value)
                put("minHostVersion", viewModel.minHostVersion.value.toIntOrNull() ?: 1)
                put("name", viewModel.pluginName.value)
                put("author", viewModel.pluginAuthor.value)
                put("description", viewModel.pluginDescription.value)
                put("icon", "icon.png")
                put("mainClass", if (uiType == "native") viewModel.mainClass.value else "")
                put("uiType", uiType)
                put("entry", if (uiType == "web") viewModel.entryPath.value else "")
                put("notice", viewModel.pluginNotice.value)
                put("category", viewModel.category.value)
                put("updateUrl", viewModel.updateUrl.value)
                if (uiType == "web" && backendType.isNotEmpty()) {
                    put("backend", "other")
                    put("backendStartCommand", viewModel.backendStartCommand.value.trim().ifBlank { "sh scripts/start.sh" })
                    put("backendStartEntry", "scripts/start.sh")
                    put("backendAutoStart", true)
                    put("backendTimeout", viewModel.backendTimeout.value.toIntOrNull() ?: 30)
                    put("backendHealthCheck", viewModel.backendHealthCheck.value.ifBlank { "/health" })
                }
                if (viewModel.openWithEnabled.value) {
                    put("openWith", org.json.JSONObject().apply {
                        put("enabled", true)
                        put("label", viewModel.openWithLabel.value)
                        put("mimeTypes", viewModel.openWithMimeTypes.value)
                        put("acceptText", viewModel.openWithAcceptText.value)
                        put("acceptUrl", viewModel.openWithAcceptUrl.value)
                        put("acceptFile", viewModel.openWithAcceptFile.value)
                    })
                }
                if (uiType == "cui") {
                    put("backendRuntime", viewModel.backendRuntime.value.ifEmpty { "termux" })
                    put("backendPreCommand", viewModel.backendPreCommand.value.ifBlank { "python3 scripts/script.py" })
                }
            }
            json.toString(2)
        } catch (e: Exception) {
            "{}"
        }
    }

    fun applyPluginJson(text: String): Boolean {
        return try {
            val json = org.json.JSONObject(text)
            viewModel.pluginId.value = json.optString("pluginId", viewModel.pluginId.value)
            viewModel.pluginName.value = json.optString("name", viewModel.pluginName.value)
            viewModel.pluginAuthor.value = json.optString("author", viewModel.pluginAuthor.value)
            viewModel.pluginDescription.value = json.optString("description", viewModel.pluginDescription.value)
            viewModel.pluginVersion.value = json.optInt("version", viewModel.pluginVersion.value.toIntOrNull() ?: 1).toString()
            viewModel.pluginVersionName.value = json.optString("versionName", viewModel.pluginVersionName.value)
            viewModel.mainClass.value = json.optString("mainClass", viewModel.mainClass.value)
            viewModel.entryPath.value = json.optString("entry", viewModel.entryPath.value)
            viewModel.pluginNotice.value = json.optString("notice", viewModel.pluginNotice.value)
            viewModel.minHostVersion.value = json.optInt("minHostVersion", viewModel.minHostVersion.value.toIntOrNull() ?: 1).toString()
            viewModel.category.value = json.optString("category", viewModel.category.value)
            viewModel.updateUrl.value = json.optString("updateUrl", viewModel.updateUrl.value)
            viewModel.backendRuntime.value = json.optString("backendRuntime", viewModel.backendRuntime.value)
            viewModel.backendPreCommand.value = json.optString("backendPreCommand", viewModel.backendPreCommand.value)
            viewModel.backendStartCommand.value = json.optString("backendStartCommand", viewModel.backendStartCommand.value)
            viewModel.backendTimeout.value = json.optInt("backendTimeout", viewModel.backendTimeout.value.toIntOrNull() ?: 30).toString()
            viewModel.backendHealthCheck.value = json.optString("backendHealthCheck", viewModel.backendHealthCheck.value)
            json.optJSONObject("openWith")?.let { ow ->
                viewModel.openWithEnabled.value = ow.optBoolean("enabled", true)
                viewModel.openWithLabel.value = ow.optString("label", "")
                viewModel.openWithMimeTypes.value = ow.optString("mimeTypes", "")
                viewModel.openWithAcceptText.value = ow.optBoolean("acceptText", true)
                viewModel.openWithAcceptUrl.value = ow.optBoolean("acceptUrl", true)
                viewModel.openWithAcceptFile.value = ow.optBoolean("acceptFile", true)
            }
            true
        } catch (e: Exception) {
            AppToast.error(context, Str.get(R.string.json_parse_failed_e_message, e.message))
            false
        }
    }

    fun startCompileAndPackage() {
        scope.launch(Dispatchers.IO) {
            try {
                viewModel.isCompiling.value = true
                viewModel.compileMessage.value = Str.get(R.string.preparing_build_environment)
                viewModel.compileProgress.value = 0

                // 先解析签名密钥：没有可用密钥就不打包，避免产物能生成却装不上。
                signingError = ""
                viewModel.compileMessage.value = Str.get(R.string.wizard_signing_generating)
                viewModel.compileProgress.value = 5
                val signer = withContext(Dispatchers.IO) {
                    when {
                        signingMode == PluginSigningKeys.DEFAULT_ID ->
                            PluginSigningKeys.loadDefault(appContext)
                        selectedSigningKeyId.isNotEmpty() ->
                            PluginSigningKeys.loadCustom(appContext, selectedSigningKeyId)
                        else -> null
                    }
                }
                if (signer == null) {
                    signingError = if (signingMode != PluginSigningKeys.DEFAULT_ID &&
                        selectedSigningKeyId.isEmpty()
                    ) {
                        // 选到「自定义」却没挑密钥，说清楚比笼统报「密钥不可用」有用。
                        Str.get(R.string.wizard_signing_no_custom)
                    } else {
                        Str.get(R.string.wizard_signing_unavailable)
                    }
                    viewModel.compileMessage.value = signingError
                    viewModel.compileProgress.value = 0
                    viewModel.isCompiling.value = false
                    AppToast.error(context, signingError)
                    return@launch
                }
                defaultSigningKey = PluginSigningKeys.defaultSummary(appContext)
                customSigningKeys = PluginSigningKeys.customSummaries(appContext)

                val safePluginId = viewModel.pluginId.value
                    .replace("/", "_")
                    .replace("\\", "_")
                    .replace(":", "_")

                val workDir = File(Constants.PLUGIN_DIR, safePluginId)
                val outputTpk = File(Constants.TPK_DIR, "$safePluginId.tpk")

                workDir.mkdirs()
                outputTpk.parentFile?.mkdirs()

                viewModel.compileMessage.value = Str.get(R.string.generating_project_files)
                viewModel.compileProgress.value = 10

                val saveSuccess = viewModel.generateProjectFiles(workDir)
                if (!saveSuccess) {
                    viewModel.compileMessage.value = Str.get(R.string.failed_to_generate_project_files)
                    viewModel.isCompiling.value = false
                    AppToast.error(context, Str.get(R.string.failed_to_generate_project_files_2))
                    return@launch
                }

                viewModel.compileMessage.value = Str.get(R.string.project_files_generated)
                viewModel.compileProgress.value = 30

                if (uiType == "web" && backendType == "binary") {
                    val binaryPath = viewModel.binaryFilePath.value
                    if (binaryPath.isNotEmpty()) {
                        val srcFile = File(binaryPath)
                        val destFile = File(workDir, "backend/myapp")
                        destFile.parentFile?.mkdirs()
                        srcFile.copyTo(destFile, overwrite = true)
                        destFile.setExecutable(true)
                        AppLog.d(TAG, Str.get(R.string.binary_file_copied_destfile_absolute, destFile.absolutePath))
                    }
                }

                // P0-1/P0-3：向导生成的项目等同一次本地安装 —— 重建私有镜像、
                // 登记到已安装表、写基线指纹；否则新插件不会出现在列表里。
                // 原生插件当前编译流程会直接报错（B-65），没有可用 dex，先不登记。
                if (uiType != "native") {
                    com.UIN.Tool.core.di.ServiceLocator.getPluginManager()
                        .registerGeneratedPlugin(safePluginId)
                }

                if (uiType == "native") {
                    viewModel.compileMessage.value = Str.get(R.string.compiling_java_code)
                    viewModel.compileProgress.value = 40

                    val compiler = JavaToDexCompiler(appContext)

                    compiler.setOnProgressListener { message ->
                        viewModel.compileMessage.value = message
                        when {
                            message.contains(Str.get(R.string.compile)) -> viewModel.compileProgress.value = 50
                            message.contains("JAR") -> viewModel.compileProgress.value = 65
                            message.contains("DEX") -> viewModel.compileProgress.value = 75
                            message.contains(Str.get(R.string.package_label)) -> viewModel.compileProgress.value = 85
                        }
                    }

                    compiler.setOnCompleteListener { resultFile ->
                        viewModel.compileMessage.value = Str.get(R.string.compile_and_package_complete)
                        viewModel.compileProgress.value = 100
                        viewModel.isCompiling.value = false
                        viewModel.tpkFile.value = outputTpk
                        AppToast.success(context, Str.get(R.string.compile_and_package_successful_n_out, outputTpk.absolutePath))
                        compiler.clearListeners()
                    }

                    compiler.setOnErrorListener { error ->
                        viewModel.compileMessage.value = Str.get(R.string.compilation_failed_error, error)
                        viewModel.compileProgress.value = 0
                        viewModel.isCompiling.value = false
                        AppToast.error(context, Str.get(R.string.compilation_failed_error_2, error))
                        compiler.clearListeners()
                    }

                    val srcDir = File(workDir, "src")
                    val mainClass = viewModel.mainClass.value

                    compiler.compileAndPackage(
                        javaSrcDir = srcDir,
                        projectDir = workDir,
                        outputTpk = outputTpk,
                        uiType = uiType,
                        mainClass = mainClass,
                        signer = signer
                    )

                } else {
                    viewModel.compileMessage.value = Str.get(R.string.packaging_plugin)
                    viewModel.compileProgress.value = 60

                    val compiler = JavaToDexCompiler(appContext)

                    compiler.setOnProgressListener { message ->
                        viewModel.compileMessage.value = message
                        when {
                            message.contains(Str.get(R.string.package_label)) -> viewModel.compileProgress.value = 80
                        }
                    }

                    compiler.setOnCompleteListener { resultFile ->
                        viewModel.compileMessage.value = Str.get(R.string.packaging_complete)
                        viewModel.compileProgress.value = 100
                        viewModel.isCompiling.value = false
                        viewModel.tpkFile.value = outputTpk
                        AppToast.success(context, Str.get(R.string.packaging_successful_n_outputtpk_abs, outputTpk.absolutePath))
                        compiler.clearListeners()
                    }

                    compiler.setOnErrorListener { error ->
                        viewModel.compileMessage.value = Str.get(R.string.packaging_failed_error, error)
                        viewModel.compileProgress.value = 0
                        viewModel.isCompiling.value = false
                        AppToast.error(context, Str.get(R.string.packaging_failed_error_2, error))
                        compiler.clearListeners()
                    }

                    val packaged = compiler.packageTpk(
                        projectDir = workDir,
                        outputTpk = outputTpk,
                        uiType = uiType,
                        hasDex = false,
                        signer = signer
                    )
                    // 向导打出的包已经登记进「已安装」表，签名指纹也要一起记下；
                    // 否则后续换签名 / 无签名包更新时没有基线可比。
                    if (packaged) {
                        PluginTrustStore.recordInstalledSigner(
                            appContext,
                            safePluginId,
                            signer.fingerprint
                        )
                    }
                }

            } catch (e: Exception) {
                AppLog.e(TAG, Str.get(R.string.compile_package_exception), e)
                viewModel.compileMessage.value = Str.get(R.string.exception_e_message, e.message)
                viewModel.isCompiling.value = false
                AppToast.error(context, Str.get(R.string.compile_package_exception_e_message, e.message))
            }
        }
    }

    fun getStepTitle(): String {
        return when (currentStep) {
            0 -> Str.get(R.string.configure_plugin_info)
            1 -> Str.get(R.string.set_plugin_icon)
            2 -> when {
                uiType == "web" && backendType == "binary" -> Str.get(R.string.select_binary_file)
                uiType == "web" -> Str.get(R.string.web_code_editor)
                uiType == "cui" -> Str.get(R.string.edit_terminal_script)
                else -> Str.get(R.string.write_plugin_code)
            }
            3 -> when {
                uiType == "web" && (backendType == "binary" || backendType.isEmpty()) -> Str.get(R.string.generate_project_files)
                uiType == "cui" -> Str.get(R.string.generate_project_files)
                else -> Str.get(R.string.add_resource_files)
            }
            4 -> Str.get(R.string.generate_project_files)
            else -> Str.get(R.string.generate_project_files)
        }
    }

    fun getStepDesc(): String {
        return when (currentStep) {
            0 -> Str.get(R.string.fill_in_the_plugin_basic_configuration)
            1 -> Str.get(R.string.choose_a_png_image_as_the_icon_optional)
            2 -> when {
                uiType == "web" && backendType == "binary" -> Str.get(R.string.select_a_compiled_executable_binary_file)
                uiType == "web" -> Str.get(R.string.edit_html_css_js_or_import_an_existing)
                uiType == "cui" -> Str.get(R.string.edit_the_terminal_launch_script_that)
                else -> Str.get(R.string.implement_the_plugininterface)
            }
            3 -> when {
                uiType == "web" && (backendType == "binary" || backendType.isEmpty()) -> Str.get(R.string.generate_project_files_and_package_as)
                uiType == "cui" -> Str.get(R.string.generate_project_files_and_package_as)
                else -> Str.get(R.string.optional_resources_like_images_and_audio)
            }
            4 -> Str.get(R.string.generate_the_project_structure_and)
            else -> Str.get(R.string.generate_project_files)
        }
    }

    fun validateCurrentStep(): Boolean {
        return when (currentStep) {
            0 -> {
                if (viewModel.pluginId.value.isEmpty() || viewModel.pluginName.value.isEmpty()) {
                    AppToast.warning(context, Str.get(R.string.please_fill_in_the_plugin_id_and_name))
                    return false
                }
                if (!viewModel.pluginId.value.matches(Regex("^[a-z][a-z0-9_]*(\\.[a-z][a-z0-9_]*)+$"))) {
                    AppToast.warning(context, Str.get(R.string.invalid_plugin_id_it_should_be_a))
                    return false
                }
                true
            }
            2 -> {
                if (uiType == "web" && backendType == "binary") {
                    if (viewModel.binaryFilePath.value.isEmpty()) {
                        AppToast.warning(context, Str.get(R.string.please_select_a_binary_file))
                        return false
                    }
                    true
                } else if (uiType == "native") {
                    if (viewModel.mainClass.value.isEmpty()) {
                        AppToast.warning(context, Str.get(R.string.please_fill_in_the_main_class_name))
                        return false
                    }
                    if (!viewModel.mainClass.value.contains(".")) {
                        AppToast.warning(context, Str.get(R.string.the_main_class_name_must_include_the))
                        return false
                    }
                    true
                } else {
                    true
                }
            }
            else -> true
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = AppColors.pageBackground(),
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            when {
                                uiType == "native" -> Str.get(R.string.create_native_plugin)
                                backendType == "binary" -> Str.get(R.string.create_binary_backend_plugin)
                                uiType == "web" && backendType.isEmpty() -> Str.get(R.string.create_web_plugin)
                                uiType == "cui" -> Str.get(R.string.create_cui_plugin)
                                else -> Str.get(R.string.create_web_backend_plugin)
                            }
                        )
                    },
                    navigationIcon = {
                        UnifiedIconButton(
                            icon = Icons.Default.ArrowBack,
                            onClick = onFinish
                        )
                    },
                    actions = {
                        if (currentStep == 0) {
                            UnifiedIconButton(
                                icon = Icons.Default.Code,
                                onClick = {
                                    jsonDraft = buildPluginJson()
                                    showJsonEditor = true
                                }
                            )
                        }
                        if (currentStep == 2 && backendType != "binary") {
                            UnifiedIconButton(
                                icon = Icons.Default.Edit,
                                onClick = { openCodeEditor() }
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = AppColors.pageBackground(),
                        titleContentColor = MaterialTheme.colorScheme.onBackground,
                        navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
                        actionIconContentColor = MaterialTheme.colorScheme.onBackground
                    )
                )
            }
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    repeat(totalSteps) { index ->
                        Box(
                            modifier = Modifier
                                .size(if (index == currentStep) 12.dp else 8.dp)
                                .background(
                                    if (index <= currentStep)
                                        MaterialTheme.colorScheme.primary
                                    else
                                        MaterialTheme.colorScheme.surfaceVariant,
                                    RoundedCornerShape(50)
                                )
                        )
                        if (index < totalSteps - 1) {
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                    }
                }

                UnifiedTitleText(
                    getStepTitle(),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )

                if (currentStep == 0) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UnifiedBodyText(
                            getStepDesc(),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                        UnifiedIconButton(
                            icon = Icons.Default.Info,
                            onClick = { showStepOverview = true },
                            modifier = Modifier.size(32.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            contentDescription = Str.get(R.string.view_field_overview)
                        )
                    }
                } else {
                    UnifiedBodyText(
                        getStepDesc(),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 84.dp)
                ) {
                when (currentStep) {
                    0 -> PluginConfigStep(
                        pluginId = viewModel.pluginId.value,
                        onPluginIdChange = { viewModel.pluginId.value = it },
                        pluginName = viewModel.pluginName.value,
                        onPluginNameChange = { viewModel.pluginName.value = it },
                        pluginAuthor = viewModel.pluginAuthor.value,
                        onPluginAuthorChange = { viewModel.pluginAuthor.value = it },
                        pluginDescription = viewModel.pluginDescription.value,
                        onPluginDescriptionChange = { viewModel.pluginDescription.value = it },
                        pluginVersion = viewModel.pluginVersion.value,
                        onPluginVersionChange = { viewModel.pluginVersion.value = it },
                        pluginVersionName = viewModel.pluginVersionName.value,
                        onPluginVersionNameChange = { viewModel.pluginVersionName.value = it },
                        mainClass = viewModel.mainClass.value,
                        onMainClassChange = { viewModel.setMainClass(it) },
                        entryPath = viewModel.entryPath.value,
                        onEntryPathChange = { viewModel.entryPath.value = it },
                        pluginNotice = viewModel.pluginNotice.value,
                        onPluginNoticeChange = { viewModel.pluginNotice.value = it },
                        uiType = uiType,
                        backendType = backendType,
                        backendPreCommand = viewModel.backendPreCommand.value,
                        onBackendPreCommandChange = { viewModel.backendPreCommand.value = it },
                        backendStartCommand = viewModel.backendStartCommand.value,
                        onBackendStartCommandChange = { viewModel.backendStartCommand.value = it },
                        minHostVersion = viewModel.minHostVersion.value,
                        onMinHostVersionChange = { viewModel.minHostVersion.value = it },
                        category = viewModel.category.value,
                        onCategoryChange = { viewModel.category.value = it },
                        updateUrl = viewModel.updateUrl.value,
                        onUpdateUrlChange = { viewModel.updateUrl.value = it },
                        backendTimeout = viewModel.backendTimeout.value,
                        onBackendTimeoutChange = { viewModel.backendTimeout.value = it },
                        backendHealthCheck = viewModel.backendHealthCheck.value,
                        onBackendHealthCheckChange = { viewModel.backendHealthCheck.value = it },
                        openWithEnabled = viewModel.openWithEnabled.value,
                        onOpenWithEnabledChange = { viewModel.openWithEnabled.value = it },
                        openWithLabel = viewModel.openWithLabel.value,
                        onOpenWithLabelChange = { viewModel.openWithLabel.value = it },
                        openWithMimeTypes = viewModel.openWithMimeTypes.value,
                        onOpenWithMimeTypesChange = { viewModel.openWithMimeTypes.value = it },
                        openWithAcceptText = viewModel.openWithAcceptText.value,
                        onOpenWithAcceptTextChange = { viewModel.openWithAcceptText.value = it },
                        openWithAcceptUrl = viewModel.openWithAcceptUrl.value,
                        onOpenWithAcceptUrlChange = { viewModel.openWithAcceptUrl.value = it },
                        openWithAcceptFile = viewModel.openWithAcceptFile.value,
                        onOpenWithAcceptFileChange = { viewModel.openWithAcceptFile.value = it }
                    )
                    1 -> PluginIconStep(
                        iconPath = viewModel.iconPath.value,
                        onIconSelected = { viewModel.iconPath.value = it }
                    )
                    2 -> {
                        if (uiType == "web" && backendType == "binary") {
                            BinaryFileSelectionStep(
                                filePath = viewModel.binaryFilePath.value,
                                onFileSelected = { viewModel.binaryFilePath.value = it },
                                onFilePicker = { binaryFilePickerLauncher.launch("*/*") }
                            )
                        } else if (uiType == "native") {
                            NativeCodeStep(
                                onOpenEditor = { openCodeEditor() },
                                fileCount = viewModel.fileList.value.size
                            )
                        } else if (uiType == "cui") {
                            CuiCodeStep(
                                fileCount = viewModel.fileList.value.size,
                                onOpenEditor = { openCodeEditor() }
                            )
                        } else {
                            WebCodeStep(
                                fileCount = viewModel.fileList.value.size,
                                onOpenEditor = { openCodeEditor() },
                                onImportWebProject = { webImportLauncher.launch("application/zip") }
                            )
                        }
                    }
                    3 -> {
                        if (uiType == "web" && (backendType == "binary" || backendType.isEmpty())) {
                            Column {
                                SigningKeyStep(
                                    mode = signingMode,
                                    onModeChange = { newMode -> signingMode = newMode; signingError = "" },
                                    defaultKey = defaultSigningKey,
                                    customKeys = customSigningKeys,
                                    selectedKeyId = selectedSigningKeyId,
                                    onSelectKey = { signingError = ""; selectedSigningKeyId = it },
                                    generating = signingGenerating,
                                    error = if (signingUnavailable) Str.get(R.string.wizard_signing_unavailable) else signingError,
                                    onGenerateDefault = { signingError = ""; signingRevision++ },
                                    onImportKey = { signingJksLauncher.launch("*/*") },
                                    onExportDefault = { signingExportLauncher.launch("uin-plugin-default.jks") }
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                PackageStep(
                                    isCompiling = viewModel.isCompiling.value,
                                    compileMessage = viewModel.compileMessage.value,
                                    compileProgress = viewModel.compileProgress.value,
                                    tpkFile = viewModel.tpkFile.value
                                )
                            }
                        } else if (uiType == "cui") {
                            Column {
                                SigningKeyStep(
                                    mode = signingMode,
                                    onModeChange = { newMode -> signingMode = newMode; signingError = "" },
                                    defaultKey = defaultSigningKey,
                                    customKeys = customSigningKeys,
                                    selectedKeyId = selectedSigningKeyId,
                                    onSelectKey = { signingError = ""; selectedSigningKeyId = it },
                                    generating = signingGenerating,
                                    error = if (signingUnavailable) Str.get(R.string.wizard_signing_unavailable) else signingError,
                                    onGenerateDefault = { signingError = ""; signingRevision++ },
                                    onImportKey = { signingJksLauncher.launch("*/*") },
                                    onExportDefault = { signingExportLauncher.launch("uin-plugin-default.jks") }
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                PackageStep(
                                    isCompiling = viewModel.isCompiling.value,
                                    compileMessage = viewModel.compileMessage.value,
                                    compileProgress = viewModel.compileProgress.value,
                                    tpkFile = viewModel.tpkFile.value
                                )
                            }
                        } else {
                            ResourcesStep(
                                resourcePaths = viewModel.resourcePaths.value,
                                onResourceAdded = { viewModel.resourcePaths.value = viewModel.resourcePaths.value + it },
                                onResourceRemoved = { index ->
                                    viewModel.resourcePaths.value = viewModel.resourcePaths.value
                                        .filterIndexed { i, _ -> i != index }
                                }
                            )
                        }
                    }
                    4 -> {
                        Column {
                            SigningKeyStep(
                                mode = signingMode,
                                onModeChange = { newMode -> signingMode = newMode; signingError = "" },
                                defaultKey = defaultSigningKey,
                                customKeys = customSigningKeys,
                                selectedKeyId = selectedSigningKeyId,
                                onSelectKey = { signingError = ""; selectedSigningKeyId = it },
                                generating = signingGenerating,
                                error = if (signingUnavailable) Str.get(R.string.wizard_signing_unavailable) else signingError,
                                onGenerateDefault = { signingError = ""; signingRevision++ },
                                onImportKey = { signingJksLauncher.launch("*/*") },
                                onExportDefault = { signingExportLauncher.launch("uin-plugin-default.jks") }
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            PackageStep(
                                isCompiling = viewModel.isCompiling.value,
                                compileMessage = viewModel.compileMessage.value,
                                compileProgress = viewModel.compileProgress.value,
                                tpkFile = viewModel.tpkFile.value
                            )
                        }
                    }
                }
            }
        }
        }

        // 悬浮式底部操作栏：纯透明、紧贴按钮高度（不再带白色卡片背景与固定高度）
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (currentStep > 0) {
                UnifiedButton(
                    variant = ButtonVariant.Outlined,
                    text = Str.get(R.string.previous),
                    onClick = { if (currentStep > 0) currentStep-- },
                    modifier = Modifier.weight(1f)
                )
            }

            if (currentStep < totalSteps - 1) {
                UnifiedButton(
                    text = Str.get(R.string.next),
                    onClick = {
                        if (validateCurrentStep()) {
                            if (currentStep < totalSteps - 1) currentStep++
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            } else {
                val packaged = viewModel.tpkFile.value?.exists() == true
                UnifiedButton(
                    text = when {
                        viewModel.isCompiling.value -> Str.get(R.string.working)
                        packaged -> Str.get(R.string.finish)
                        else -> Str.get(R.string.package_label)
                    },
                    onClick = {
                        if (packaged) {
                            onFinish()
                        } else if (validateCurrentStep()) {
                            startCompileAndPackage()
                        }
                    },
                    modifier = Modifier.weight(1f),
                    enabled = !viewModel.isCompiling.value,
                    loading = viewModel.isCompiling.value
                )
            }
        }
    }

    // ============================================================
    // 编辑 plugin.json 对话框（JSON 语法高亮）
    // ============================================================
    if (showJsonEditor) {
        val scheme = MaterialTheme.colorScheme
        val highlighter = remember(jsonDraft) {
            JsonSyntaxHighlighter(
                keyColor = scheme.primary,
                stringColor = scheme.tertiary,
                numberColor = scheme.secondary,
                literalColor = scheme.error
            )
        }
        UnifiedAlertDialog(
            onDismissRequest = { showJsonEditor = false },
            title = { Text(Str.get(R.string.edit_plugin_json)) },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = jsonDraft,
                        onValueChange = { jsonDraft = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(420.dp)
                            // j.txt 第 4 条：打开 JSON 编辑框即聚焦并弹键盘。
                            .dialogAutoFocus(),
                        visualTransformation = highlighter,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.background,
                            unfocusedContainerColor = MaterialTheme.colorScheme.background,
                            cursorColor = MaterialTheme.colorScheme.primary
                        ),
                        textStyle = androidx.compose.ui.text.TextStyle(
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                            fontSize = AppDimens.bodyTextSize.sp
                        )
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        Str.get(R.string.saved_values_are_synced_to_the_form),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                UnifiedButton(
                    variant = ButtonVariant.Text,
                    text = Str.get(R.string.save),
                    onClick = {
                        if (applyPluginJson(jsonDraft)) {
                            showJsonEditor = false
                            AppToast.success(context, Str.get(R.string.json_applied))
                        }
                    }
                )
            },
            dismissButton = {
                UnifiedButton(
                    variant = ButtonVariant.Text,
                    text = Str.get(R.string.cancel),
                    onClick = { showJsonEditor = false }
                )
            }
        )
    }

    if (showSigningJksDialog) {
        UnifiedDialog(
            onDismissRequest = { showSigningJksDialog = false },
            title = Str.get(R.string.wizard_signing_import_jks),
            content = {
                UnifiedBodyText(pendingSigningJksName)
                Spacer(modifier = Modifier.height(12.dp))
                UnifiedTextField(
                    value = signingJksPassword,
                    onValueChange = { signingJksPassword = it },
                    label = Str.get(R.string.wizard_signing_password),
                    isPassword = true
                )
                Spacer(modifier = Modifier.height(10.dp))
                UnifiedTextField(
                    value = signingJksAlias,
                    onValueChange = { signingJksAlias = it },
                    label = Str.get(R.string.wizard_signing_alias),
                    placeholder = Str.get(R.string.wizard_signing_alias_hint)
                )
            },
            dismissButton = {
                UnifiedDialogTextButton(onClick = { showSigningJksDialog = false }) {
                    Text(Str.get(R.string.wizard_signing_cancel))
                }
            },
            confirmButton = {
                UnifiedDialogTextButton(
                    onClick = {
                        val uri = pendingSigningJksUri ?: return@UnifiedDialogTextButton
                        if (signingJksPassword.isEmpty()) return@UnifiedDialogTextButton
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                runCatching {
                                    PluginSigningKeys.importCustomFromUri(
                                        appContext,
                                        uri,
                                        signingJksPassword,
                                        signingJksAlias
                                    )
                                }
                            }
                            val imported = result.getOrNull()
                            if (imported != null) {
                                showSigningJksDialog = false
                                signingMode = "custom"
                                selectedSigningKeyId = imported.id
                                signingError = ""
                                signingRevision++
                                AppToast.success(
                                    context,
                                    Str.get(R.string.wizard_signing_key_imported)
                                )
                            } else {
                                AppToast.error(
                                    context,
                                    Str.get(
                                        R.string.wizard_signing_key_import_failed,
                                        result.exceptionOrNull()?.message.orEmpty()
                                    )
                                )
                            }
                        }
                    }
                ) {
                    Text(Str.get(R.string.wizard_signing_confirm))
                }
            }
        )
    }

    if (showSigningExportDialog) {
        UnifiedDialog(
            onDismissRequest = { showSigningExportDialog = false },
            title = Str.get(R.string.wizard_signing_export_jks),
            content = {
                UnifiedCaptionText(Str.get(R.string.wizard_signing_export_password_hint))
                Spacer(modifier = Modifier.height(12.dp))
                UnifiedTextField(
                    value = signingExportPassword,
                    onValueChange = { signingExportPassword = it },
                    label = Str.get(R.string.wizard_signing_export_password),
                    isPassword = true
                )
                Spacer(modifier = Modifier.height(10.dp))
                UnifiedTextField(
                    value = signingExportConfirm,
                    onValueChange = { signingExportConfirm = it },
                    label = Str.get(R.string.wizard_signing_export_password_confirm),
                    isPassword = true
                )
            },
            dismissButton = {
                UnifiedDialogTextButton(onClick = { showSigningExportDialog = false }) {
                    Text(Str.get(R.string.wizard_signing_cancel))
                }
            },
            confirmButton = {
                UnifiedDialogTextButton(
                    onClick = {
                        val uri = pendingSigningExportUri ?: return@UnifiedDialogTextButton
                        if (signingExportPassword.length < 6) return@UnifiedDialogTextButton
                        if (signingExportPassword != signingExportConfirm) {
                            AppToast.warning(
                                context,
                                Str.get(R.string.wizard_signing_password_mismatch)
                            )
                            return@UnifiedDialogTextButton
                        }
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                runCatching {
                                    PluginSigningKeys.exportDefault(
                                        appContext,
                                        uri,
                                        signingExportPassword.toCharArray()
                                    )
                                }
                            }
                            if (result.isSuccess) {
                                showSigningExportDialog = false
                                AppToast.success(
                                    context,
                                    Str.get(R.string.wizard_signing_export_done)
                                )
                            } else {
                                AppToast.error(
                                    context,
                                    Str.get(
                                        R.string.wizard_signing_export_failed,
                                        result.exceptionOrNull()?.message.orEmpty()
                                    )
                                )
                            }
                        }
                    }
                ) {
                    Text(Str.get(R.string.wizard_signing_confirm))
                }
            }
        )
    }

    if (showStepOverview) {
        UnifiedAlertDialog(
            onDismissRequest = { showStepOverview = false },
            title = { Text(Str.get(R.string.fill_in_the_plugin_basic_configuration)) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        Str.get(R.string.plugin_basic_info_overview),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                UnifiedButton(
                    variant = ButtonVariant.Text,
                    text = Str.get(R.string.ok_2),
                    onClick = { showStepOverview = false }
                )
            }
        )
    }
}