// app/src/main/java/com/UIN/Tool/ui/screen/files/InAppFilePicker.kt
package com.UIN.Tool.ui.screen.files

import android.app.Activity
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContract
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.UIN.Tool.R
import com.UIN.Tool.ui.components.unified.UnifiedDropdownMenuItem
import com.UIN.Tool.ui.components.unified.ButtonSize
import com.UIN.Tool.ui.components.unified.ButtonVariant
import com.UIN.Tool.ui.components.unified.ManageTopAppBar
import com.UIN.Tool.ui.components.unified.UnifiedButton
import com.UIN.Tool.ui.components.unified.UnifiedDialog
import com.UIN.Tool.ui.components.unified.UnifiedDialogTextButton
import com.UIN.Tool.ui.components.unified.UnifiedDropdownMenu
import com.UIN.Tool.ui.components.unified.UnifiedIconButton
import com.UIN.Tool.ui.components.unified.UnifiedTextField
import com.UIN.Tool.ui.theme.AppColors
import com.UIN.Tool.ui.theme.UINToolTheme
import com.UIN.Tool.utils.AppLog
import com.UIN.Tool.utils.AppToast
import com.UIN.Tool.utils.Str
import coil3.ImageLoader
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * m.txt 第 7 条：**内置文件选择器**。
 *
 * 系统选择器（GetContent / OpenDocument / CreateDocument / OpenDocumentTree）在
 * Android 上体验割裂：不同厂商的界面不一样、无法显示我们自己的类型图标、选完目录
 * 只给一棵用户看不懂的 tree URI。这里用应用自己的目录浏览器替代。
 *
 * 为了**尽量不改调用点**，返回值仍是 `Uri`：文件通过 [InAppPickerProvider] 包成
 * `content://<包名>.inapppicker/f/<绝对路径>/<文件名>`。这样原有
 * `contentResolver.openInputStream / openOutputStream / query` 全部照常工作，
 * 而且 URI 自带真实路径，进程重启后也不会失效。
 *
 * 目录选择返回 `file://` URI —— 编辑器那边本来就有 `resolveRealPath` 认 file scheme。
 */
object InAppFilePicker {

    const val EXTRA_MODE = "picker_mode"
    const val EXTRA_TITLE = "picker_title"
    const val EXTRA_SUGGESTED_NAME = "picker_suggested_name"
    const val EXTRA_URIS = "picker_uris"

    const val MODE_OPEN_FILE = "open_file"
    const val MODE_OPEN_FILES = "open_files"
    const val MODE_SAVE_FILE = "save_file"
    const val MODE_DIRECTORY = "directory"

    /** 由系统选择器的 `String mime` 输入对应过来（MIME 只用于展示，不参与过滤）。 */
    class OpenFile : ActivityResultContract<String, Uri?>() {
        override fun createIntent(context: Context, input: String): Intent =
            Intent(context, InAppFilePickerActivity::class.java)
                .putExtra(EXTRA_MODE, MODE_OPEN_FILE)

        override fun parseResult(resultCode: Int, intent: Intent?): Uri? =
            if (resultCode == Activity.RESULT_OK) intent?.data else null
    }

    /** 对应 `ActivityResultContracts.OpenDocument()`（输入是 MIME 数组）。 */
    class OpenDocument : ActivityResultContract<Array<String>, Uri?>() {
        override fun createIntent(context: Context, input: Array<String>): Intent =
            Intent(context, InAppFilePickerActivity::class.java)
                .putExtra(EXTRA_MODE, MODE_OPEN_FILE)

        override fun parseResult(resultCode: Int, intent: Intent?): Uri? =
            if (resultCode == Activity.RESULT_OK) intent?.data else null
    }

    /** 对应 `ActivityResultContracts.OpenMultipleDocuments()`。 */
    class OpenDocuments : ActivityResultContract<Array<String>, List<Uri>>() {
        override fun createIntent(context: Context, input: Array<String>): Intent =
            Intent(context, InAppFilePickerActivity::class.java)
                .putExtra(EXTRA_MODE, MODE_OPEN_FILES)

        @Suppress("DEPRECATION")
        override fun parseResult(resultCode: Int, intent: Intent?): List<Uri> =
            if (resultCode == Activity.RESULT_OK) {
                intent?.getParcelableArrayListExtra<Uri>(EXTRA_URIS).orEmpty()
            } else emptyList()
    }

    /** 对应 `ActivityResultContracts.CreateDocument(mime)`（输入是建议文件名）。 */
    class CreateDocument(private val mime: String = "*/*") :
        ActivityResultContract<String, Uri?>() {
        override fun createIntent(context: Context, input: String): Intent =
            Intent(context, InAppFilePickerActivity::class.java)
                .putExtra(EXTRA_MODE, MODE_SAVE_FILE)
                .putExtra(EXTRA_SUGGESTED_NAME, input)

        override fun parseResult(resultCode: Int, intent: Intent?): Uri? =
            if (resultCode == Activity.RESULT_OK) intent?.data else null
    }

    /** 对应 `ActivityResultContracts.OpenDocumentTree()`；返回所选目录的 `file://` URI。 */
    class Directory : ActivityResultContract<Uri?, Uri?>() {
        override fun createIntent(context: Context, input: Uri?): Intent =
            Intent(context, InAppFilePickerActivity::class.java)
                .putExtra(EXTRA_MODE, MODE_DIRECTORY)

        override fun parseResult(resultCode: Int, intent: Intent?): Uri? =
            if (resultCode == Activity.RESULT_OK) intent?.data else null
    }

    /** 真实文件 → 内置 provider 的 content URI（读写都支持）。 */
    fun fileUri(context: Context, file: File): Uri =
        Uri.Builder()
            .scheme("content")
            .authority(context.packageName + ".inapppicker")
            .appendPath("f")
            .appendPath(file.absolutePath)
            .appendPath(file.name)
            .build()

    /** 内置 URI 是否指向本应用的 provider（避免误判系统 content URI）。 */
    fun isInAppUri(context: Context, uri: Uri?): Boolean =
        uri?.scheme == "content" && uri.authority == context.packageName + ".inapppicker"
}

/**
 * 给内置选择器返回的 URI 提供读写能力。
 *
 * 只在本应用内使用（`exported=false`），所以路径直接放在 URI 里；没有进程内缓存，
 * 也就不会出现「选完文件、进程被杀，回来 URI 失效」的情况。
 */
class InAppPickerProvider : ContentProvider() {

    private fun resolve(uri: Uri): File? {
        val segments = uri.pathSegments
        if (segments.size < 2 || segments[0] != "f") return null
        return File(segments[1])
    }

    override fun onCreate(): Boolean = true

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val file = resolve(uri) ?: throw java.io.FileNotFoundException(uri.toString())
        if (mode.contains('w')) file.parentFile?.mkdirs()
        return ParcelFileDescriptor.open(file, parseMode(mode))
    }

    /**
     * `ContentResolver.openFileDescriptor` 传来的模式串 → 打开标志。
     *
     * 平台自带的 `ParcelFileDescriptor.parseMode` 是 `@hide`（android.jar 里没有），
     * 只能自己按同样的规则翻译：`r` 只读、`w`/`wt` 截断写、`wa` 追加写、
     * `rw` 读写、`rwt` 读写并截断。
     */
    private fun parseMode(mode: String): Int = when (mode) {
        "r" -> ParcelFileDescriptor.MODE_READ_ONLY
        "w", "wt" -> ParcelFileDescriptor.MODE_WRITE_ONLY or
            ParcelFileDescriptor.MODE_CREATE or
            ParcelFileDescriptor.MODE_TRUNCATE
        "wa" -> ParcelFileDescriptor.MODE_WRITE_ONLY or
            ParcelFileDescriptor.MODE_CREATE or
            ParcelFileDescriptor.MODE_APPEND
        "rw" -> ParcelFileDescriptor.MODE_READ_WRITE
        "rwt" -> ParcelFileDescriptor.MODE_READ_WRITE or
            ParcelFileDescriptor.MODE_CREATE or
            ParcelFileDescriptor.MODE_TRUNCATE
        else -> throw IllegalArgumentException("Unsupported mode: $mode")
    }

    override fun getType(uri: Uri): String {
        val file = resolve(uri) ?: return "application/octet-stream"
        return MimeTypeMap.getSingleton()
            .getMimeTypeFromExtension(file.extension.lowercase())
            ?: "application/octet-stream"
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? {
        val file = resolve(uri) ?: return null
        val cols = projection
            ?.filter { it == OpenableColumns.DISPLAY_NAME || it == OpenableColumns.SIZE }
            ?.toTypedArray()
            ?: arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
        val cursor = MatrixCursor(cols, 1)
        cursor.addRow(cols.map { col ->
            when (col) {
                OpenableColumns.DISPLAY_NAME -> file.name
                OpenableColumns.SIZE -> file.length()
                else -> null
            }
        })
        return cursor
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int =
        if (resolve(uri)?.delete() == true) 1 else 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?
    ): Int = 0
}

// ==================== 选择器界面 ====================

class InAppFilePickerActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val mode = intent.getStringExtra(InAppFilePicker.EXTRA_MODE)
            ?: InAppFilePicker.MODE_OPEN_FILE
        val suggested = intent.getStringExtra(InAppFilePicker.EXTRA_SUGGESTED_NAME).orEmpty()

        setContent {
            UINToolTheme {
                PickerRoot(
                    mode = mode,
                    suggestedName = suggested,
                    onFinish = { finish() },
                    onPickFiles = { files ->
                        val uri = InAppFilePicker.fileUri(this, files.first())
                        setResult(Activity.RESULT_OK, Intent().setData(uri))
                        finish()
                    },
                    onPickMany = { files ->
                        @Suppress("DEPRECATION")
                        val uris = ArrayList(files.map { InAppFilePicker.fileUri(this, it) })
                        setResult(
                            Activity.RESULT_OK,
                            Intent().putParcelableArrayListExtra(InAppFilePicker.EXTRA_URIS, uris)
                        )
                        finish()
                    },
                    onPickDirectory = { dir ->
                        setResult(Activity.RESULT_OK, Intent().setData(Uri.fromFile(dir)))
                        finish()
                    }
                )
            }
        }
    }
}

/**
 * 「另存为」时避免覆盖已有文件：同名就按 `名字 (1).ext` 递增。
 *
 * 系统 SAF 的 CreateDocument 也是这个行为；这里静默覆盖等于把用户别的文件抹掉，
 * 所以宁可换个名字让两份都在。
 */
private fun uniqueFile(dir: File, name: String): File {
    val first = File(dir, name)
    if (!first.exists()) return first
    val base = name.substringBeforeLast('.', name)
    val ext = name.substringAfterLast('.', "")
    var candidate = first
    var i = 1
    while (candidate.exists() && i < 100) {
        candidate = File(dir, if (ext.isEmpty()) "$base ($i)" else "$base ($i).$ext")
        i++
    }
    // 极端情况：同名文件多到 99 个。宁可用时间戳，也绝不静默覆盖别人的文件。
    if (candidate.exists()) {
        candidate = File(
            dir,
            if (ext.isEmpty()) "$base (${System.currentTimeMillis()})"
            else "$base (${System.currentTimeMillis()}).$ext"
        )
    }
    return candidate
}

@Composable
private fun PickerRoot(
    mode: String,
    suggestedName: String,
    onFinish: () -> Unit,
    onPickFiles: (List<File>) -> Unit,
    onPickMany: (List<File>) -> Unit,
    onPickDirectory: (File) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember {
        context.getSharedPreferences("inapp_picker", Context.MODE_PRIVATE)
    }
    val root = remember {
        val saved = prefs.getString("last_dir", null)?.let(::File)
        // 9.txt 第 7 条：受限目录的 canRead() 可能是 false，但实际可列；
        // 能不能进交给 loadDir 的 listFiles() 判断，这里只要求它存在。
        if (saved != null && saved.isDirectory) StorageBypass.file(saved.absolutePath)
        else Environment.getExternalStorageDirectory()
    }
    var currentDir by remember { mutableStateOf(root) }
    var entries by remember { mutableStateOf<List<File>>(emptyList()) }
    /** 9.txt 第 7 条：由 SystemTree 拼出来的目录，`File.isDirectory` 为 false，需单独标记。 */
    var syntheticDirs by remember { mutableStateOf<Set<String>>(emptySet()) }
    // 10.txt 第 1 条：选择状态**跨目录保留**。以前这里只存路径集合，换目录时还要
    // 清空才能保证「已选」与当前列表一致；改成 path -> File 后，退回父目录再进来
    // 勾选仍在，底部按钮也能直接交回**所有目录**里选中的文件。
    var selected by remember { mutableStateOf<Map<String, File>>(emptyMap()) }
    var fileName by remember { mutableStateOf(suggestedName) }
    var reloadKey by remember { mutableStateOf(0) }
    // n.txt 第 11 条：内置选择器也提供**排序方式**。默认「名称升序、目录在前」，
    // 选择记在本地 prefs 里，下次打开还是同一套顺序。
    var sortKey by remember {
        mutableStateOf(prefs.getString("sort_key", "name") ?: "name")
    }
    var sortAsc by remember { mutableStateOf(prefs.getBoolean("sort_asc", true)) }
    var sortMenuOpen by remember { mutableStateOf(false) }
    // o.txt 第 9 条：路径栏的「点 = 跳转 / 长按 = 复制」，与单窗格文件页完全同一套交互。
    var jumpOpen by remember { mutableStateOf(false) }
    var jumpText by remember { mutableStateOf("") }
    var jumpError by remember { mutableStateOf(false) }
    // 7.txt 第 6 条：列表外观直接复用单窗格文件管理器的那套组件（FileRow +
    // FastScrollBar + 顶部「..」行）。这里只需要补一个自己的 LazyListState、
    // 一个共用的缩略图 loader，以及跟随设置的行密度。
    val listState = rememberLazyListState()
    val thumbLoader = remember {
        ImageLoader.Builder(context.applicationContext).build()
    }
    val rowDensity = remember { FilePrefs.rowDensity() }

    // 10.txt 第 1 条：选择器复用文件管理器的「横向滑动多选」。这里只有单窗格，
    // 不需要处理侧边栏热区，逻辑比 FileListPane 精简，但手势模型保持一致：
    // 横向拖动 → 实时预览起点到当前行 → 抬手时一次性并入选择。
    // 12.txt 第 2 条：修正多选逻辑，与文件管理器一致 —— 用 rangeAnchor 记录上一笔终点，
    // 已在多选时下一笔从 rangeAnchor 起，实现「A 滑一下、再滑 B」= 选 A 到 B。
    var swipeRow by remember { mutableStateOf<String?>(null) }
    var swipeOffsetPx by remember { mutableStateOf(0f) }
    var swipeFromPath by remember { mutableStateOf<String?>(null) }
    var swipePreview by remember { mutableStateOf<Set<String>>(emptySet()) }
    var swipeAnim by remember { mutableStateOf(0) }
    var rangeAnchor by remember { mutableStateOf<String?>(null) }
    val swipeRefPx = with(LocalDensity.current) { 60.dp.toPx() }
    val swipeConfirmPx = with(LocalDensity.current) { 45.dp.toPx() }
    val swipeOvershootPx = with(LocalDensity.current) { 50.dp.toPx() }
    // 顶部「..」占一行，手势落到列表下标后要减掉它才是 entries 的下标。
    val leadOffset = if (currentDir.parentFile != null) 1 else 0
    val latestEntries = rememberUpdatedState(entries)
    val latestSelected = rememberUpdatedState(selected)
    fun clearSwipeVisuals() {
        swipeRow = null
        swipeFromPath = null
        swipePreview = emptySet()
        swipeOffsetPx = 0f
        // 不清 rangeAnchor：它由 LaunchedEffect(currentDir) 在换目录时重置；
        // 同一目录内的连续横滑要从上一笔终点继续。
    }
    fun entryAtY(y: Float): File? {
        val index = indexAtY(listState, y) ?: return null
        return latestEntries.value.getOrNull(index - leadOffset)
    }
    LaunchedEffect(currentDir) {
        swipeAnim = 0
        clearSwipeVisuals()
        // 13.txt 第 1 条：rangeAnchor 是「当前列表里的上一笔终点」，换目录后
        // 旧路径已不在新列表中；不清掉的话，返回到父目录后的第一笔会拿子目录
        // 的路径去 indexOf，找不到起点，看起来就是「手势多选失效」。
        // 注意只清锚点，不清 selected —— 10.txt 第 1 条要求选择跨目录保留。
        rangeAnchor = null
    }
    LaunchedEffect(swipeAnim) {
        when (swipeAnim) {
            1 -> {
                val a = Animatable(swipeOffsetPx)
                val target = if (swipeOffsetPx >= 0f) swipeOvershootPx else -swipeOvershootPx
                a.animateTo(target, tween(80)) { swipeOffsetPx = value }
                swipeAnim = 2
            }
            2 -> {
                val a = Animatable(swipeOffsetPx)
                a.animateTo(0f, tween(220)) { swipeOffsetPx = value }
                clearSwipeVisuals()
                swipeAnim = 0
            }
            3 -> {
                val a = Animatable(swipeOffsetPx)
                a.animateTo(0f, tween(180)) { swipeOffsetPx = value }
                clearSwipeVisuals()
                swipeAnim = 0
            }
        }
    }

    // 目录内容每次切换/刷新都在 IO 线程读，避免大目录在主线程卡住。
    androidx.compose.runtime.LaunchedEffect(currentDir, reloadKey, sortKey, sortAsc) {
        prefs.edit()
            .putString("last_dir", currentDir.absolutePath)
            .putString("sort_key", sortKey)
            .putBoolean("sort_asc", sortAsc)
            .apply()
        val list = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val comparator = when (sortKey) {
                    "size" -> compareBy<File> { it.length() }
                    "date" -> compareBy<File> { it.lastModified() }
                    else -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }
                }.let { if (sortAsc) it else it.reversed() }
                // 目录恒在前：排序只作用于「同组内」的顺序，把文件夹混进文件里
                // 反而更难找到入口。
                // 9.txt 第 7 条：选择器同样能进 Android/data、Android/obb；
                // 一级目录列不出来时用 SystemTree 拼树。
                val io = StorageBypass.file(currentDir.absolutePath)
                val real = io.listFiles()
                val synthesized = if (real == null) {
                    SystemTree.childrenFor(StorageBypass.toDisplayPath(io.absolutePath))
                } else {
                    null
                }
                // Array<File> 与 List<File> 直接做 Elvis 会被统一成 Any，
                // 后面 filter/sortedWith 就全部解析失败；先统一成 List<File>。
                val raw = real?.toList() ?: synthesized?.map { File(it.path) }
                val syntheticSet = synthesized?.map { it.path }?.toSet() ?: emptySet()
                val filtered = raw
                    ?.filter { !it.name.startsWith(".") }
                    ?.sortedWith(
                        // 9.txt 第 7 条：拼出来的目录 isDirectory 为 false，按集合一起排到前面。
                        compareByDescending<File> {
                            it.isDirectory || it.absolutePath in syntheticSet
                        }.then(comparator)
                    )
                    .orEmpty()
                filtered to syntheticSet
            } catch (e: Exception) {
                AppLog.w("InAppPicker", "list ${currentDir.path} failed: ${e.message}")
                emptyList<File>() to emptySet<String>()
            }
        }
        entries = list.first
        syntheticDirs = list.second
        // 10.txt 第 1 条：这里**不再清空选择**。选择是跨目录的，刷新/换排序时
        // 也保持原样；真正交回宿主时由底部按钮统一取 selected.values。
    }

    // 7.txt 第 1 条：选择器换排序方式（或换目录/刷新）后直接回到列表顶部。
    // 选择器本来就不保存滚动位置，但 LazyListState 会记住当前下标 —— 排序一变
    // 同一个下标指向的已经是另一行，必须显式归零。
    LaunchedEffect(currentDir, sortKey, sortAsc, reloadKey) {
        listState.scrollToItem(0)
    }

    fun enter(dir: File) {
        // 9.txt 第 7 条：受限目录（含 SystemTree 拼出的目录）canRead() 可能为 false，
        // 但 listFiles() 实际可用；能否进入由下一轮 loadDir 的结果决定。
        if (dir.isDirectory || dir.absolutePath in syntheticDirs) {
            // 统一存成可访问的 IO 路径，后续「选择此文件夹」拿到的就是能直接读写的路径。
            currentDir = StorageBypass.file(dir.absolutePath)
            // 10.txt 第 1 条：选择跨目录保留；只重置当前列表的手势锚点。
            rangeAnchor = null
        } else {
            AppToast.warning(context, Str.get(R.string.file_picker_cannot_read))
        }
    }

    fun goUp() {
        // 9.txt 第 7 条：受限目录的父级 canRead() 同样不可信，有父级就往上走。
        val parent = currentDir.parentFile
        if (parent != null) {
            currentDir = StorageBypass.file(parent.absolutePath)
            // 10.txt 第 1 条：选择跨目录保留；只重置当前列表的手势锚点。
            rangeAnchor = null
        } else onFinish()
    }

    fun commitSave() {
        val name = fileName.trim()
        if (name.isEmpty()) {
            AppToast.warning(context, Str.get(R.string.file_picker_name_required))
            return
        }
        val target = if (name.contains('/')) null else
            uniqueFile(StorageBypass.file(currentDir.absolutePath), name)
        if (target == null) {
            AppToast.warning(context, Str.get(R.string.file_picker_name_required))
            return
        }
        onPickFiles(listOf(target))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.pageBackground())
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 7.txt 第 6 条：与单窗格文件管理器一致 —— 路径直接作为页面标题
            //（点 = 跳转，长按 = 复制），不再单占一行。页面高度留给文件列表。
            val pathClipboard = LocalClipboardManager.current
            ManageTopAppBar(
                titleText = when (mode) {
                    InAppFilePicker.MODE_OPEN_FILES -> Str.get(R.string.file_picker_pick_files)
                    InAppFilePicker.MODE_SAVE_FILE -> Str.get(R.string.file_picker_save_as)
                    InAppFilePicker.MODE_DIRECTORY -> Str.get(R.string.file_picker_pick_folder)
                    else -> Str.get(R.string.file_picker_pick_file)
                },
                onBack = { goUp() },
                titleContent = {
                    Text(
                        text = StorageBypass.toDisplayPath(currentDir.absolutePath),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 4.dp, end = 4.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .combinedClickable(
                                onClick = {
                                    jumpText = StorageBypass.toDisplayPath(currentDir.absolutePath)
                                    jumpError = false
                                    jumpOpen = true
                                },
                                onLongClick = {
                                    pathClipboard.setText(
                                        AnnotatedString(StorageBypass.toDisplayPath(currentDir.absolutePath))
                                    )
                                    AppToast.info(context, Str.get(R.string.files_path_copied))
                                }
                            )
                            .padding(vertical = 6.dp)
                    )
                },
                actions = {
                    // n.txt 第 11 条：排序方式（名称 / 大小 / 日期 + 升降序）。
                    Box {
                        UnifiedIconButton(
                            icon = Icons.Default.Sort,
                            onClick = { sortMenuOpen = true },
                            contentDescription = Str.get(R.string.files_sort_by),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        UnifiedDropdownMenu(
                            expanded = sortMenuOpen,
                            onDismissRequest = { sortMenuOpen = false }
                        ) {
                            val options = listOf(
                                "name" to R.string.files_sort_name,
                                "size" to R.string.files_sort_size,
                                "date" to R.string.files_sort_date
                            )
                            options.forEach { (key, labelRes) ->
                                UnifiedDropdownMenuItem(
                                    text = { Text(Str.get(labelRes)) },
                                    leadingIcon = {
                                        if (sortKey == key) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        } else {
                                            Spacer(Modifier.width(24.dp))
                                        }
                                    },
                                    onClick = {
                                        sortKey = key
                                        sortMenuOpen = false
                                    }
                                )
                            }
                            UnifiedDropdownMenuItem(
                                text = {
                                    Text(
                                        Str.get(
                                            if (sortAsc) R.string.files_sort_asc
                                            else R.string.files_sort_desc
                                        )
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (sortAsc) Icons.Default.ArrowUpward
                                        else Icons.Default.ArrowDownward,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                onClick = {
                                    sortAsc = !sortAsc
                                    sortMenuOpen = false
                                }
                            )
                        }
                    }
                    UnifiedIconButton(
                        icon = Icons.Default.Refresh,
                        onClick = { reloadKey++ },
                        contentDescription = Str.get(R.string.file_picker_refresh),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            )

            Box(modifier = Modifier.weight(1f)) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .clipToBounds()
                        .then(
                            // 10.txt 第 1 条：只有多选模式需要横向滑动；其余模式原样，
                            // 不抢列表的竖向滚动。
                            if (mode == InAppFilePicker.MODE_OPEN_FILES) {
                                Modifier.pointerInput(leadOffset) {
                                    awaitPointerEventScope {
                                        while (true) {
                                            val down = awaitFirstDown(requireUnconsumed = false)
                                            var targetEntry: File? = null
                                            var finalOffset = 0f
                                            // 0 未定 / 1 横向多选 / 2 交给列表竖向滚动
                                            var gesture = 0
                                            while (true) {
                                                val event = awaitPointerEvent()
                                                val change = event.changes
                                                    .firstOrNull { it.id == down.id }
                                                if (change == null) {
                                                    // 指针从事件流里消失（少见，不等于抬手）：
                                                    // 不当成功，让被拖的那行弹回去。
                                                    if (gesture == 1) swipeAnim = 3
                                                    break
                                                }
                                                // 必须在 consume 之前读：系统取消也会带 isConsumed。
                                                val cancelled = change.isConsumed
                                                if (gesture == 0) {
                                                    val dx = abs(change.position.x - down.position.x)
                                                    val dy = abs(change.position.y - down.position.y)
                                                    if (dx > viewConfiguration.touchSlop ||
                                                        dy > viewConfiguration.touchSlop
                                                    ) {
                                                        if (dx > dy) {
                                                            gesture = 1
                                                            swipeAnim = 0
                                                            clearSwipeVisuals()
                                                            targetEntry = entryAtY(down.position.y)
                                                            val dragged = targetEntry
                                                            if (dragged != null) {
                                                                swipeRow = dragged.absolutePath
                                                                // 12.txt 第 2 条：已在多选时，下一笔从 rangeAnchor 起（与文件管理器一致）
                                                                val inMultiSelect = latestSelected.value.isNotEmpty()
                                                                swipeFromPath = if (inMultiSelect) rangeAnchor ?: dragged.absolutePath else dragged.absolutePath
                                                                swipePreview =
                                                                    latestSelected.value.keys + (if (inMultiSelect) rangeAnchor ?: dragged.absolutePath else dragged.absolutePath)
                                                            }
                                                        } else {
                                                            gesture = 2
                                                            break
                                                        }
                                                    }
                                                }
                                                if (gesture == 1) {
                                                    change.consume()
                                                    finalOffset = (change.position.x - down.position.x)
                                                        .coerceIn(-swipeRefPx, swipeRefPx)
                                                    val moved = entryAtY(change.position.y)
                                                    if (moved != null) {
                                                        targetEntry = moved
                                                        swipeRow = moved.absolutePath
                                                        val from = swipeFromPath
                                                            ?: moved.absolutePath.also {
                                                                swipeFromPath = it
                                                                swipePreview = latestSelected.value.keys + it
                                                            }
                                                        val list = latestEntries.value
                                                        val a = list.indexOfFirst { it.absolutePath == from }
                                                        val b = list.indexOfFirst { it.absolutePath == moved.absolutePath }
                                                        if (a >= 0 && b >= 0) {
                                                            swipePreview = latestSelected.value.keys + list
                                                                .subList(minOf(a, b), maxOf(a, b) + 1)
                                                                .map { it.absolutePath }
                                                        }
                                                    }
                                                    if (targetEntry != null) swipeOffsetPx = finalOffset
                                                }
                                                if (!change.pressed) {
                                                    val from = swipeFromPath
                                                    val target = targetEntry
                                                    val hit = gesture == 1 &&
                                                        !cancelled &&
                                                        from != null &&
                                                        target != null &&
                                                        event.type == PointerEventType.Release &&
                                                        abs(finalOffset) >= swipeConfirmPx
                                                    if (hit) {
                                                        val list = latestEntries.value
                                                        val a = list.indexOfFirst { it.absolutePath == from }
                                                        val b = list.indexOfFirst { it.absolutePath == target!!.absolutePath }
                                                        if (a >= 0 && b >= 0) {
                                                            val add = list
                                                                .subList(minOf(a, b), maxOf(a, b) + 1)
                                                                .associate { it.absolutePath to it }
                                                            selected = selected + add
                                                            // 12.txt 第 2 条：更新 rangeAnchor 为本笔终点，下一笔从此处起
                                                            rangeAnchor = target!!.absolutePath
                                                        }
                                                        swipeAnim = 1
                                                    } else {
                                                        swipeAnim = 3
                                                    }
                                                    break
                                                }
                                            }
                                        }
                                    }
                                }
                            } else {
                                Modifier
                            }
                        ),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    // 单窗格文件管理器把「..」作为列表首条 item，跟着列表一起滚。
                    val parent = currentDir.parentFile
                    // 9.txt 第 7 条：父级 canRead() 对受限目录不可信，有父级就显示「..」。
                    if (parent != null) {
                        item(key = "_parent") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { goUp() }
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FolderOpen,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "..",
                                    color = MaterialTheme.colorScheme.primary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                    if (entries.isEmpty()) {
                        item(key = "_empty") {
                            Text(
                                text = Str.get(R.string.file_picker_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = AppColors.textSecondary(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                    items(
                        entries,
                        key = { it.absolutePath },
                        contentType = { "file-row" }
                    ) { entry ->
                        // 9.txt 第 7 条：SystemTree 拼出来的目录 isDirectory=false，这里单独认。
                        val isDir = entry.isDirectory || entry.absolutePath in syntheticDirs
                        // 7.txt 第 6 条：行直接复用单窗格文件管理器的 FileRow ——
                        // 类型图标/缩略图、大小 · 日期副标题、选中底色、行密度全部一致。
                        Box(
                            // 橡皮筋：被拖的那一行跟着手指横移，拖动中的区间实时亮起。
                            modifier = Modifier
                                .offset {
                                    val x = if (entry.absolutePath == swipeRow) {
                                        swipeOffsetPx.roundToInt()
                                    } else 0
                                    IntOffset(x, 0)
                                }
                                .graphicsLayer {
                                    val p = if (entry.absolutePath == swipeRow) {
                                        (abs(swipeOffsetPx) / swipeRefPx).coerceIn(0f, 1f)
                                    } else 0f
                                    val s = 1f + 0.02f * p
                                    scaleX = s
                                    scaleY = s
                                }
                        ) {
                            FileRow(
                                entry = FileEntry(
                                    name = entry.name,
                                    path = entry.absolutePath,
                                    isDir = isDir,
                                    size = entry.length(),
                                    modified = entry.lastModified()
                                ),
                                selected = entry.absolutePath in selected ||
                                    entry.absolutePath in swipePreview,
                                multiSelect = mode == InAppFilePicker.MODE_OPEN_FILES,
                                density = rowDensity,
                                thumbLoader = thumbLoader,
                                onClick = {
                                    if (isDir) {
                                        enter(entry)
                                    } else if (mode == InAppFilePicker.MODE_OPEN_FILES) {
                                        val key = entry.absolutePath
                                        // 与文件管理器的 toggleSelect 同口径：锚点被取消选中后
                                        // 必须一起清掉，否则下一笔横滑会从旧锚点整段并入。
                                        val next = if (key in selected) {
                                            selected - key
                                        } else {
                                            selected + (key to entry)
                                        }
                                        selected = next
                                        rangeAnchor = rangeAnchor?.takeIf { it in next }
                                    } else if (mode == InAppFilePicker.MODE_SAVE_FILE) {
                                        fileName = entry.name
                                    } else {
                                        onPickFiles(listOf(entry))
                                    }
                                },
                                onLongClick = {
                                    if (mode == InAppFilePicker.MODE_OPEN_FILES && !isDir) {
                                        val key = entry.absolutePath
                                        selected = if (key in selected) {
                                            selected - key
                                        } else {
                                            selected + (key to entry)
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
                FastScrollBar(
                    state = listState,
                    modifier = Modifier.align(Alignment.CenterEnd)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                when (mode) {
                    InAppFilePicker.MODE_SAVE_FILE -> {
                        UnifiedTextField(
                            value = fileName,
                            onValueChange = { fileName = it },
                            label = Str.get(R.string.file_picker_file_name),
                            placeholder = suggestedName.ifEmpty {
                                Str.get(R.string.file_picker_file_name_hint)
                            },
                            singleLine = true,
                            autoFocus = false,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        UnifiedButton(
                            text = Str.get(R.string.file_picker_save_here),
                            onClick = { commitSave() },
                            modifier = Modifier.fillMaxWidth(),
                            size = ButtonSize.Medium
                        )
                    }
                    InAppFilePicker.MODE_DIRECTORY -> {
                        UnifiedButton(
                            text = Str.get(R.string.file_picker_use_folder),
                            onClick = {
                                // 9.txt 第 7 条：能列出来就说明可访问，canRead() 不再当门槛。
                                onPickDirectory(currentDir)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            size = ButtonSize.Medium
                        )
                    }
                    InAppFilePicker.MODE_OPEN_FILES -> {
                        UnifiedButton(
                            text = Str.get(R.string.file_picker_select_count, selected.size),
                            onClick = {
                                // 10.txt 第 1 条：跨目录选择后直接交回全部选中项，
                                // 不再只看当前目录的 entries。
                                val files = selected.values.toList()
                                if (files.isEmpty()) {
                                    AppToast.warning(
                                        context, Str.get(R.string.file_picker_none_selected)
                                    )
                                } else {
                                    onPickMany(files)
                                }
                            },
                            enabled = selected.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth(),
                            variant = ButtonVariant.Secondary,
                            size = ButtonSize.Medium
                        )
                    }
                }
            }
        }

        // o.txt 第 9 条：路径点击 → 跳转输入框（与文件页同一个文案与判定）。
        if (jumpOpen) {
            UnifiedDialog(
                onDismissRequest = { jumpOpen = false },
                title = Str.get(R.string.files_jump_title),
                content = {
                    UnifiedTextField(
                        value = jumpText,
                        onValueChange = {
                            jumpText = it
                            jumpError = false
                        },
                        label = Str.get(R.string.files_jump_hint),
                        singleLine = true,
                        error = if (jumpError) Str.get(R.string.files_jump_invalid) else null,
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                confirmButton = {
                    UnifiedDialogTextButton(
                        onClick = {
                            val target = File(jumpText.trim())
                            // 9.txt 第 7 条：canRead() 对受限目录不可信，isDirectory 足够。
                            if (target.isDirectory) {
                                currentDir = StorageBypass.file(target.absolutePath)
                                rangeAnchor = null
                                jumpOpen = false
                            } else {
                                jumpError = true
                            }
                        },
                        contentColor = MaterialTheme.colorScheme.primary
                    ) { Text(Str.get(R.string.ok)) }
                },
                dismissButton = {
                    UnifiedDialogTextButton(onClick = { jumpOpen = false }) {
                        Text(Str.get(R.string.cancel))
                    }
                }
            )
        }
    }
}
