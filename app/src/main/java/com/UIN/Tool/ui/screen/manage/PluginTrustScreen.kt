// app/src/main/java/com/UIN/Tool/ui/screen/manage/PluginTrustScreen.kt
package com.UIN.Tool.ui.screen.manage

import com.UIN.Tool.ui.components.unified.UnifiedScaffold
import com.UIN.Tool.ui.components.unified.UnifiedDivider
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.UIN.Tool.R
import com.UIN.Tool.core.di.ServiceLocator
import com.UIN.Tool.plugin.signature.PluginSigningKeys
import com.UIN.Tool.plugin.signature.PluginTrustStore
import com.UIN.Tool.plugin.signature.certificateCommonName
import com.UIN.Tool.plugin.signature.formatFingerprint
import com.UIN.Tool.ui.components.unified.ButtonVariant
import com.UIN.Tool.ui.components.unified.ManageTopAppBar
import com.UIN.Tool.ui.components.unified.UnifiedBodyText
import com.UIN.Tool.ui.components.unified.UnifiedButton
import com.UIN.Tool.ui.components.unified.UnifiedCaptionText
import com.UIN.Tool.ui.components.unified.UnifiedCard
import com.UIN.Tool.ui.components.unified.UnifiedDialog
import com.UIN.Tool.ui.components.unified.UnifiedDialogTextButton
import com.UIN.Tool.ui.components.unified.UnifiedIconButton
import com.UIN.Tool.ui.components.unified.UnifiedStatusChip
import com.UIN.Tool.ui.components.unified.UnifiedSwitch
import com.UIN.Tool.ui.components.unified.UnifiedTextField
import com.UIN.Tool.ui.components.unified.UnifiedTitleText
import com.UIN.Tool.ui.screen.files.InAppFilePicker
import com.UIN.Tool.ui.theme.AppColors
import com.UIN.Tool.utils.AppToast
import com.UIN.Tool.utils.Str
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 插件信任页：把「谁有资格签插件」这件事从 TPK 里拿出来，交给用户可见、可撤销的一张表。
 *
 * 官方锚点动态计算、锁定不可删；默认密钥、导入的 JKS、导入的公钥证书都在这里管理。
 */

/** 已安装插件实际使用的签名证书（8.txt 第 9 条：不再只显示导入时点过「信任」的证书）。 */
private data class InstalledSignerInfo(
    val fingerprint: String,
    val label: String,
    val pluginCount: Int
)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PluginTrustScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var refresh by remember { mutableIntStateOf(0) }
    var official by remember { mutableStateOf(emptyList<PluginTrustStore.OfficialCertificate>()) }
    var defaultKey by remember { mutableStateOf<PluginSigningKeys.KeySummary?>(null) }
    var customKeys by remember { mutableStateOf(emptyList<PluginSigningKeys.KeySummary>()) }
    var entries by remember { mutableStateOf(emptyList<PluginTrustStore.TrustEntry>()) }
    var installedSigners by remember { mutableStateOf(emptyList<InstalledSignerInfo>()) }

    var pendingJksUri by remember { mutableStateOf<Uri?>(null) }
    var pendingJksName by remember { mutableStateOf("") }
    var jksPassword by remember { mutableStateOf("") }
    var jksAlias by remember { mutableStateOf("") }
    var showJksDialog by remember { mutableStateOf(false) }

    var pendingExportUri by remember { mutableStateOf<Uri?>(null) }
    var exportPassword by remember { mutableStateOf("") }
    var exportConfirm by remember { mutableStateOf("") }
    var showExportDialog by remember { mutableStateOf(false) }

    var removeKeyId by remember { mutableStateOf("") }
    var removeFingerprint by remember { mutableStateOf("") }

    LaunchedEffect(refresh) {
        withContext(Dispatchers.IO) {
            official = PluginTrustStore.officialCertificates(context)
            defaultKey = PluginSigningKeys.defaultSummary(context)
            customKeys = PluginSigningKeys.customSummaries(context)
            entries = PluginTrustStore.entries(context)

            // 8.txt 第 9 条：信任页要能看到「已安装插件实际用的证书」，
            // 而不是只显示导入时点过「信任并安装」的那一张。
            val manager = ServiceLocator.getPluginManager()
            manager.refreshPlugins()
            installedSigners = manager.plugins.value
                .mapNotNull { plugin ->
                    val fingerprint = PluginTrustStore.installedSigner(context, plugin.pluginId)
                    if (fingerprint.isEmpty() || fingerprint == PluginTrustStore.UNSIGNED_SIGNER) {
                        null
                    } else {
                        fingerprint to plugin.name
                    }
                }
                .groupBy({ it.first }, { it.second })
                .map { (fingerprint, names) ->
                    InstalledSignerInfo(
                        fingerprint = fingerprint,
                        label = names.take(3).joinToString(" / "),
                        pluginCount = names.size
                    )
                }
        }
    }

    val customFingerprints = remember(customKeys) { customKeys.map { it.fingerprint }.toSet() }
    val entryFingerprints = remember(entries) { entries.map { it.fingerprint }.toSet() }
    val importedCertificates = entries.filter { entry ->
        entry.category == PluginTrustStore.CATEGORY_CUSTOM &&
            entry.fingerprint !in customFingerprints
    }
    // 8.txt 第 9 条：已安装插件用到的证书即使从未点过「信任并安装」也要出现在这里，
    // 否则用户会以为「只有某个插件能信任证书」。
    val installedOnlySigners = installedSigners.filter { signer ->
        signer.fingerprint !in entryFingerprints &&
            signer.fingerprint !in customFingerprints &&
            official.none { it.fingerprint == signer.fingerprint } &&
            signer.fingerprint != defaultKey?.fingerprint
    }

    val jksPicker = rememberLauncherForActivityResult(InAppFilePicker.OpenFile()) { uri ->
        if (uri != null) {
            pendingJksUri = uri
            pendingJksName = uri.lastPathSegment?.substringAfterLast('/') ?: "key.jks"
            jksPassword = ""
            jksAlias = ""
            showJksDialog = true
        }
    }

    val certPicker = rememberLauncherForActivityResult(InAppFilePicker.OpenFile()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = readUri(context, uri)
                        ?: throw IllegalArgumentException("cannot read selected file")
                    val certificates = PluginTrustStore.parseCertificates(bytes)
                    val certificate = certificates.firstOrNull()
                        ?: throw IllegalArgumentException(Str.get(R.string.plugin_trust_invalid_cert))
                    val label = uri.lastPathSegment?.substringAfterLast('/')
                        ?: certificateCommonName(certificate.subjectX500Principal.name)
                    PluginTrustStore.trust(
                        context,
                        com.UIN.Tool.plugin.signature.PluginSignerCertificate.fingerprint(certificate),
                        label.ifEmpty { certificateCommonName(certificate.subjectX500Principal.name) },
                        PluginTrustStore.CATEGORY_CUSTOM,
                        certificate.notAfter.time
                    )
                }
            }
            if (result.isSuccess) {
                AppToast.success(context, Str.get(R.string.plugin_trust_imported))
                refresh++
            } else {
                AppToast.error(
                    context,
                    Str.get(
                        R.string.plugin_trust_import_failed,
                        result.exceptionOrNull()?.message.orEmpty()
                    )
                )
            }
        }
    }

    val exportPicker = rememberLauncherForActivityResult(InAppFilePicker.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) {
            pendingExportUri = uri
            exportPassword = ""
            exportConfirm = ""
            showExportDialog = true
        }
    }

    UnifiedScaffold(
        containerColor = AppColors.pageBackground(),
        topBar = {
            ManageTopAppBar(
                titleText = Str.get(R.string.plugin_trust_title),
                onBack = onBack
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                UnifiedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.VerifiedUser,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                UnifiedTitleText(Str.get(R.string.plugin_trust_title))
                                UnifiedCaptionText(Str.get(R.string.plugin_trust_desc))
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TrustStat(
                                value = official.size.toString(),
                                label = Str.get(R.string.plugin_trust_stat_official),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            TrustStat(
                                value = ((if (defaultKey != null) 1 else 0) + customKeys.size).toString(),
                                label = Str.get(R.string.plugin_trust_stat_keys),
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.weight(1f)
                            )
                            TrustStat(
                                value = (importedCertificates.size + installedOnlySigners.size).toString(),
                                label = Str.get(R.string.plugin_trust_stat_certs),
                                color = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // 8.txt 第 8 条：每个类型的标题和证书放进同一张卡片，
            // 类型之间有明显分隔，不再出现「标题孤零零、卡片各管各的」。
            item {
                TrustGroupCard(
                    icon = Icons.Default.VerifiedUser,
                    title = Str.get(R.string.plugin_trust_official),
                    description = Str.get(R.string.plugin_trust_official_desc),
                    count = official.size
                ) {
                    if (official.isEmpty()) {
                        TrustEmptyRow(Icons.Default.VerifiedUser)
                    } else {
                        official.forEachIndexed { index, certificate ->
                            if (index > 0) TrustRowDivider()
                            CertificateCard(
                                title = certificate.label,
                                subject = certificate.subject,
                                fingerprint = certificate.fingerprint,
                                validTo = certificate.validTo,
                                category = Str.get(R.string.plugin_trust_official),
                                icon = Icons.Default.VerifiedUser,
                                trusted = true,
                                locked = true,
                                onTrustedChange = {},
                                onRemove = null,
                                embedded = true
                            )
                        }
                    }
                }
            }

            item {
                TrustGroupCard(
                    icon = Icons.Default.Key,
                    title = Str.get(R.string.plugin_trust_default_key),
                    description = Str.get(R.string.plugin_trust_default_key_desc),
                    count = if (defaultKey != null) 1 else 0
                ) {
                    val key = defaultKey
                    if (key == null) {
                        UnifiedCaptionText(Str.get(R.string.plugin_trust_default_missing))
                        Spacer(modifier = Modifier.height(10.dp))
                        UnifiedButton(
                            text = Str.get(R.string.plugin_trust_generate_default),
                            icon = Icons.Default.Add,
                            variant = ButtonVariant.Outlined,
                            onClick = {
                                scope.launch {
                                    val generated = withContext(Dispatchers.IO) {
                                        PluginSigningKeys.ensureDefault(context)
                                    }
                                    if (generated != null) {
                                        AppToast.success(
                                            context,
                                            Str.get(R.string.plugin_trust_generated)
                                        )
                                        refresh++
                                    } else {
                                        AppToast.error(
                                            context,
                                            Str.get(R.string.wizard_signing_unavailable)
                                        )
                                    }
                                }
                            }
                        )
                    } else {
                        CertificateCard(
                            title = key.label,
                            subject = key.subject,
                            fingerprint = key.fingerprint,
                            validTo = 0L,
                            category = Str.get(R.string.plugin_trust_default_key),
                            icon = Icons.Default.Key,
                            trusted = true,
                            locked = true,
                            onTrustedChange = {},
                            onRemove = {
                                removeKeyId = PluginSigningKeys.DEFAULT_ID
                                removeFingerprint = ""
                            },
                            extra = Str.get(
                                R.string.plugin_trust_created_at,
                                formatTime(key.createdAt)
                            ),
                            action = {
                                UnifiedButton(
                                    text = Str.get(R.string.plugin_trust_export_jks),
                                    icon = Icons.Default.FileDownload,
                                    variant = ButtonVariant.Outlined,
                                    onClick = { exportPicker.launch("uin-plugin-default.jks") }
                                )
                            },
                            embedded = true
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    UnifiedButton(
                        text = Str.get(R.string.plugin_trust_import_key),
                        icon = Icons.Default.FileUpload,
                        variant = ButtonVariant.Outlined,
                        onClick = { jksPicker.launch("*/*") },
                        modifier = Modifier.weight(1f)
                    )
                    UnifiedButton(
                        text = Str.get(R.string.plugin_trust_import_cert),
                        icon = Icons.Default.FileUpload,
                        variant = ButtonVariant.Outlined,
                        onClick = { certPicker.launch("*/*") },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                TrustGroupCard(
                    icon = Icons.Default.Key,
                    title = Str.get(R.string.plugin_trust_custom_keys),
                    description = Str.get(R.string.plugin_trust_custom_keys_desc),
                    count = customKeys.size
                ) {
                    if (customKeys.isEmpty()) {
                        TrustEmptyRow(Icons.Default.Key)
                    } else {
                        customKeys.forEachIndexed { index, key ->
                            if (index > 0) TrustRowDivider()
                            val trusted = PluginTrustStore.isTrusted(context, key.fingerprint)
                            val validTo = entries.firstOrNull { it.fingerprint == key.fingerprint }?.validTo ?: 0L
                            CertificateCard(
                                title = key.label,
                                subject = key.subject,
                                fingerprint = key.fingerprint,
                                validTo = validTo,
                                category = Str.get(R.string.plugin_trust_custom_keys),
                                icon = Icons.Default.Key,
                                trusted = trusted,
                                locked = false,
                                onTrustedChange = { value ->
                                    scope.launch {
                                        withContext(Dispatchers.IO) {
                                            PluginTrustStore.setTrusted(context, key.fingerprint, value, key.label)
                                        }
                                        entries = PluginTrustStore.entries(context)
                                    }
                                },
                                onRemove = {
                                    removeKeyId = key.id
                                    removeFingerprint = ""
                                },
                                extra = Str.get(R.string.plugin_trust_key_alias, key.alias),
                                embedded = true
                            )
                        }
                    }
                }
            }

            if (importedCertificates.isNotEmpty()) {
                item {
                    TrustGroupCard(
                        icon = Icons.Default.WorkspacePremium,
                        title = Str.get(R.string.plugin_trust_trusted_certs),
                        description = Str.get(R.string.plugin_trust_trusted_certs_desc),
                        count = importedCertificates.size
                    ) {
                        importedCertificates.forEachIndexed { index, entry ->
                            if (index > 0) TrustRowDivider()
                            CertificateCard(
                                title = entry.label,
                                subject = "",
                                fingerprint = entry.fingerprint,
                                validTo = entry.validTo,
                                category = Str.get(R.string.plugin_trust_trusted_certs),
                                icon = Icons.Default.WorkspacePremium,
                                trusted = entry.trusted,
                                locked = false,
                                onTrustedChange = { value ->
                                    scope.launch {
                                        withContext(Dispatchers.IO) {
                                            PluginTrustStore.setTrusted(context, entry.fingerprint, value)
                                        }
                                        entries = PluginTrustStore.entries(context)
                                    }
                                },
                                onRemove = {
                                    removeKeyId = ""
                                    removeFingerprint = entry.fingerprint
                                },
                                extra = Str.get(R.string.plugin_trust_cert_scope),
                                embedded = true
                            )
                        }
                    }
                }
            }

            // 8.txt 第 9 条：已安装插件实际使用的证书也列出来，可直接信任。
            if (installedOnlySigners.isNotEmpty()) {
                item {
                    TrustGroupCard(
                        icon = Icons.Default.WorkspacePremium,
                        title = Str.get(R.string.plugin_trust_installed_signers),
                        description = Str.get(R.string.plugin_trust_installed_signers_desc),
                        count = installedOnlySigners.size
                    ) {
                        installedOnlySigners.forEachIndexed { index, signer ->
                            if (index > 0) TrustRowDivider()
                            val trusted = PluginTrustStore.isTrusted(context, signer.fingerprint)
                            CertificateCard(
                                title = signer.label,
                                subject = "",
                                fingerprint = signer.fingerprint,
                                validTo = 0L,
                                category = Str.get(R.string.plugin_trust_installed_signers),
                                icon = Icons.Default.WorkspacePremium,
                                trusted = trusted,
                                locked = false,
                                onTrustedChange = { value ->
                                    scope.launch {
                                        withContext(Dispatchers.IO) {
                                            PluginTrustStore.setTrusted(context, signer.fingerprint, value, signer.label)
                                        }
                                        refresh++
                                    }
                                },
                                onRemove = null,
                                extra = if (signer.pluginCount > 1) {
                                    Str.get(R.string.plugin_trust_cert_scope)
                                } else {
                                    ""
                                },
                                embedded = true
                            )
                        }
                    }
                }
            }
        }
    }

    if (showJksDialog) {
        UnifiedDialog(
            onDismissRequest = { showJksDialog = false },
            title = Str.get(R.string.plugin_trust_import_key),
            content = {
                UnifiedBodyText(pendingJksName)
                Spacer(modifier = Modifier.height(12.dp))
                UnifiedTextField(
                    value = jksPassword,
                    onValueChange = { jksPassword = it },
                    label = Str.get(R.string.wizard_signing_password),
                    isPassword = true
                )
                Spacer(modifier = Modifier.height(10.dp))
                UnifiedTextField(
                    value = jksAlias,
                    onValueChange = { jksAlias = it },
                    label = Str.get(R.string.wizard_signing_alias),
                    placeholder = Str.get(R.string.wizard_signing_alias_hint)
                )
            },
            dismissButton = {
                UnifiedDialogTextButton(onClick = { showJksDialog = false }) {
                    Text(Str.get(R.string.wizard_signing_cancel))
                }
            },
            confirmButton = {
                UnifiedDialogTextButton(
                    onClick = {
                        val uri = pendingJksUri ?: return@UnifiedDialogTextButton
                        if (jksPassword.isEmpty()) return@UnifiedDialogTextButton
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                runCatching {
                                    PluginSigningKeys.importCustomFromUri(
                                        context,
                                        uri,
                                        jksPassword,
                                        jksAlias
                                    )
                                }
                            }
                            if (result.isSuccess) {
                                showJksDialog = false
                                AppToast.success(
                                    context,
                                    Str.get(R.string.wizard_signing_key_imported)
                                )
                                refresh++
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

    if (showExportDialog) {
        UnifiedDialog(
            onDismissRequest = { showExportDialog = false },
            title = Str.get(R.string.plugin_trust_export_jks),
            content = {
                UnifiedCaptionText(Str.get(R.string.wizard_signing_export_password_hint))
                Spacer(modifier = Modifier.height(12.dp))
                UnifiedTextField(
                    value = exportPassword,
                    onValueChange = { exportPassword = it },
                    label = Str.get(R.string.wizard_signing_export_password),
                    isPassword = true
                )
                Spacer(modifier = Modifier.height(10.dp))
                UnifiedTextField(
                    value = exportConfirm,
                    onValueChange = { exportConfirm = it },
                    label = Str.get(R.string.wizard_signing_export_password_confirm),
                    isPassword = true
                )
            },
            dismissButton = {
                UnifiedDialogTextButton(onClick = { showExportDialog = false }) {
                    Text(Str.get(R.string.wizard_signing_cancel))
                }
            },
            confirmButton = {
                UnifiedDialogTextButton(
                    onClick = {
                        val uri = pendingExportUri ?: return@UnifiedDialogTextButton
                        if (exportPassword.length < 6) return@UnifiedDialogTextButton
                        if (exportPassword != exportConfirm) {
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
                                        context,
                                        uri,
                                        exportPassword.toCharArray()
                                    )
                                }
                            }
                            if (result.isSuccess) {
                                showExportDialog = false
                                AppToast.success(
                                    context,
                                    Str.get(R.string.plugin_trust_exported)
                                )
                            } else {
                                AppToast.error(
                                    context,
                                    Str.get(
                                        R.string.plugin_trust_export_failed,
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

    if (removeKeyId.isNotEmpty() || removeFingerprint.isNotEmpty()) {
        UnifiedDialog(
            onDismissRequest = {
                removeKeyId = ""
                removeFingerprint = ""
            },
            title = Str.get(R.string.plugin_trust_remove_title),
            content = { UnifiedBodyText(Str.get(R.string.plugin_trust_remove_message)) },
            dismissButton = {
                UnifiedDialogTextButton(
                    onClick = {
                        removeKeyId = ""
                        removeFingerprint = ""
                    }
                ) {
                    Text(Str.get(R.string.wizard_signing_cancel))
                }
            },
            confirmButton = {
                UnifiedDialogTextButton(
                    onClick = {
                        val keyId = removeKeyId
                        val fingerprint = removeFingerprint
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                if (keyId.isNotEmpty()) {
                                    if (keyId == PluginSigningKeys.DEFAULT_ID) {
                                        PluginSigningKeys.deleteDefault(context)
                                    } else {
                                        PluginSigningKeys.deleteCustom(context, keyId)
                                    }
                                }
                                if (fingerprint.isNotEmpty()) {
                                    PluginTrustStore.remove(context, fingerprint)
                                }
                            }
                            removeKeyId = ""
                            removeFingerprint = ""
                            AppToast.success(context, Str.get(R.string.plugin_trust_removed))
                            refresh++
                        }
                    }
                ) {
                    Text(Str.get(R.string.plugin_trust_remove))
                }
            }
        )
    }
}

@Composable
private fun TrustStat(
    value: String,
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = color
        )
        UnifiedCaptionText(label)
    }
}

@Composable
private fun TrustSectionHeader(
    icon: ImageVector,
    title: String,
    description: String,
    count: Int
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            UnifiedTitleText(title)
            UnifiedCaptionText(description)
        }
        if (count > 0) {
            UnifiedStatusChip(count.toString(), MaterialTheme.colorScheme.primary)
        }
    }
}

/**
 * 8.txt 第 8 条：类型标题与卡片合并成一张卡。
 * 卡片内部再用分隔线区分每个证书，类型之间靠 LazyColumn 的 12dp 间距区分。
 */
@Composable
private fun TrustGroupCard(
    icon: ImageVector,
    title: String,
    description: String,
    count: Int,
    content: @Composable ColumnScope.() -> Unit
) {
    UnifiedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            TrustSectionHeader(
                icon = icon,
                title = title,
                description = description,
                count = count
            )
            Spacer(modifier = Modifier.height(12.dp))
            UnifiedDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
            )
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun TrustRowDivider() {
    UnifiedDivider(
        modifier = Modifier.padding(vertical = 10.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    )
}

@Composable
private fun TrustEmptyRow(icon: ImageVector) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        UnifiedCaptionText(Str.get(R.string.plugin_trust_empty))
    }
}

@Composable
private fun CertificateCard(
    title: String,
    subject: String,
    fingerprint: String,
    validTo: Long,
    category: String,
    icon: ImageVector,
    trusted: Boolean,
    locked: Boolean,
    onTrustedChange: (Boolean) -> Unit,
    onRemove: (() -> Unit)?,
    extra: String = "",
    action: (@Composable () -> Unit)? = null,
    /** 8.txt 第 8 条：嵌在类型大卡片里时不再套一层卡片，也不重复加内边距。 */
    embedded: Boolean = false
) {
    val context = LocalContext.current
    val statusColor = if (trusted) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
    // 7.txt 第 5 条：详细信息默认收拢，需要时再展开。
    var expanded by remember(fingerprint) { mutableStateOf(false) }

    val body: @Composable () -> Unit = {
        Column(modifier = Modifier.padding(if (embedded) 0.dp else 16.dp)) {
            // 7.txt 第 5 条：开关与删除放到「名称行上一行」右端，同一行排列；
            // 删除图标缩小到 18dp，避免在卡片里过于抢眼。
            if (locked || onRemove != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (locked) {
                        UnifiedStatusChip(
                            label = Str.get(R.string.plugin_trust_locked),
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        UnifiedSwitch(
                            checked = trusted,
                            onCheckedChange = onTrustedChange
                        )
                    }
                    if (onRemove != null) {
                        Spacer(modifier = Modifier.width(4.dp))
                        UnifiedIconButton(
                            icon = Icons.Default.Delete,
                            onClick = onRemove,
                            iconSize = 18.dp,
                            contentDescription = Str.get(R.string.plugin_trust_remove),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    UnifiedBodyText(title)
                    UnifiedCaptionText(category)
                }
            }

            // 8.txt 第 8 条：入口文字统一用主题色，右侧跟随上/下箭头。
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .combinedClickable(
                        onClick = { expanded = !expanded },
                        onLongClick = { expanded = !expanded }
                    )
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                UnifiedCaptionText(
                    text = Str.get(
                        if (expanded) R.string.plugin_trust_collapse_details
                        else R.string.plugin_trust_expand_details
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }

            if (expanded) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    UnifiedStatusChip(
                        label = if (trusted) {
                            Str.get(R.string.plugin_trust_trusted)
                        } else {
                            Str.get(R.string.plugin_trust_untrusted)
                        },
                        color = statusColor
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    UnifiedCaptionText(
                        if (validTo > 0L) {
                            Str.get(R.string.plugin_trust_valid_until, formatTime(validTo))
                        } else {
                            Str.get(R.string.plugin_trust_never_expires)
                        }
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                if (subject.isNotEmpty()) {
                    UnifiedCaptionText(subject)
                    Spacer(modifier = Modifier.height(8.dp))
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                        .combinedClickable(
                            onClick = {},
                            onLongClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("PluginTrustFingerprint", fingerprint))
                                AppToast.success(context, Str.get(R.string.plugin_trust_fingerprint_copied))
                            }
                        )
                        .padding(10.dp)
                ) {
                    UnifiedCaptionText(Str.get(R.string.plugin_trust_fingerprint))
                    Text(
                        text = formatFingerprint(fingerprint),
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (extra.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    UnifiedCaptionText(extra)
                }
                if (action != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Box(modifier = Modifier.fillMaxWidth()) { action.invoke() }
                }
            }
        }
    }

    if (embedded) {
        body()
    } else {
        UnifiedCard(modifier = Modifier.fillMaxWidth()) { body() }
    }
}


private fun formatTime(value: Long): String {
    if (value <= 0L) return ""
    return SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(value))
}

private fun readUri(context: Context, uri: Uri): ByteArray? = try {
    if (uri.scheme == "file") {
        File(uri.path ?: "").readBytes()
    } else {
        context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
    }
} catch (e: Exception) {
    null
}
