// app/src/main/java/com/UIN/Tool/ui/screen/dev/editor/EditorSessionStore.kt
package com.UIN.Tool.ui.screen.dev.editor

import com.UIN.Tool.utils.AppLog
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/**
 * 批次56：编辑器**会话缓存** —— 关闭软件后再次打开，恢复上次的标签与未保存修改。
 *
 * 落盘形态（filesDir/editor_session/）：
 *  - `session.json`：标签清单（顺序 / 路径 / 编码 / 激活项 / 窗口页码 / 是否带改动）；
 *  - `draft_<id>.txt`：整读档的未保存正文（只存有改动的；超长草稿由调用方截弃）；
 *  - `ov_<id>_<页号>.txt`：窗口档的改动页（页号语义与运行时 overlays 一致，0 起）。
 *
 * 文件本体**不缓存** —— 打开时重新从磁盘加载（用户预期「文件可能还是得重新加载」）；
 * 全文替换的磁盘 spool 不跨会话恢复（v1 范围，见 CHANGELOG 批次56）。
 * 恢复是尽力而为：任何读失败都吞成空列表，绝不能挡住编辑器打开。
 */
class EditorSessionStore(private val dir: File) {

    data class Entry(
        val id: String,
        val file: String?,
        val uri: String?,
        val name: String,
        val charset: String,
        val windowed: Boolean,
        val active: Boolean,
        val page: Int,
        val edited: Boolean,
        /** 批次56 复查修：文件指纹 —— 恢复时与磁盘比对，防外部改过的文件被按旧页码写坏。 */
        val size: Long = -1L,
        val mtime: Long = -1L,
        /** 每次保存快照独立命名；旧清单在新快照发布前始终指向旧正文。 */
        val snapshot: String? = null
    )

    data class Loaded(
        val entry: Entry,
        /** 整读档草稿正文（null = 无未保存改动，回盘读真文件）。 */
        val draft: String?,
        /** 窗口档改动页（页号 0 起 → 该页改后全文；null = 无改动）。 */
        val overlays: Map<Int, String>?
    )

    private val sessionFile = File(dir, "session.json")

    private fun writeAtomically(target: File, text: String) {
        val parent = target.parentFile ?: throw IOException("session file has no parent")
        val temp = File(parent, ".${target.name}.${java.util.UUID.randomUUID()}.tmp")
        val backup = File(parent, ".${target.name}.${java.util.UUID.randomUUID()}.old")
        try {
            FileOutputStream(temp).use { out ->
                out.write(text.toByteArray(Charsets.UTF_8))
                out.fd.sync()
            }
            if (!temp.renameTo(target)) {
                val hadTarget = target.exists()
                if (hadTarget && !target.renameTo(backup)) throw IOException("cannot preserve session file: ${target.path}")
                if (!temp.renameTo(target)) {
                    if (hadTarget && !backup.renameTo(target)) {
                        throw IOException("cannot publish session file; old copy retained at ${backup.path}")
                    }
                    throw IOException("cannot publish session file: ${target.path}")
                }
                if (hadTarget && !backup.delete()) AppLog.w(TAG, "previous session file retained at ${backup.path}")
            }
        } finally {
            if (temp.exists()) temp.delete()
        }
    }
    private fun draftFile(id: String, snapshot: String? = null) =
        File(dir, if (snapshot.isNullOrEmpty()) "draft_$id.txt" else "draft_${id}_$snapshot.txt")
    private fun overlayFile(id: String, page: Int, snapshot: String? = null) =
        File(dir, if (snapshot.isNullOrEmpty()) "ov_${id}_$page.txt" else "ov_${id}_${snapshot}_$page.txt")
    private fun isSafeId(id: String): Boolean = id.matches(Regex("[A-Za-z0-9_-]{1,64}"))
    private fun isSafeSnapshot(snapshot: String): Boolean = snapshot.matches(Regex("[A-Za-z0-9_-]{1,64}"))

    @Synchronized
    fun load(): List<Loaded> {
        if (!sessionFile.isFile) return emptyList()
        return try {
            val arr = JSONArray(sessionFile.readText())
            val out = ArrayList<Loaded>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val id = o.optString("id")
                if (!isSafeId(id)) continue
                val snapshot = o.optString("snapshot").takeIf { isSafeSnapshot(it) }
                val e = Entry(
                    id = id,
                    file = o.optString("file").takeIf { it.isNotEmpty() },
                    uri = o.optString("uri").takeIf { it.isNotEmpty() },
                    name = o.optString("name").ifEmpty { "未命名" },
                    charset = o.optString("charset", FileAccess.CHARSET_AUTO),
                    windowed = o.optBoolean("win"),
                    active = o.optBoolean("active"),
                    page = o.optInt("page", 1).coerceAtLeast(1),
                    edited = o.optBoolean("edited"),
                    size = o.optLong("size", -1L),
                    mtime = o.optLong("mtime", -1L),
                    snapshot = snapshot
                )
                val draft = if (!e.windowed && e.edited) {
                    draftFile(id, snapshot).takeIf { it.isFile }?.readText()
                } else null
                val overlays = if (e.windowed && e.edited) readOverlays(id, snapshot) else null
                out.add(Loaded(e, draft, overlays))
            }
            out
        } catch (ex: Exception) {
            AppLog.e(TAG, "session load failed", ex)
            emptyList()
        }
    }

    private fun readOverlays(id: String, snapshot: String?): Map<Int, String>? {
        val files = dir.listFiles { f ->
            if (snapshot.isNullOrEmpty()) {
                f.name.startsWith("ov_${id}_") && f.name.endsWith(".txt") &&
                    f.name.removePrefix("ov_${id}_").removeSuffix(".txt").toIntOrNull() != null
            } else {
                f.name.startsWith("ov_${id}_${snapshot}_") && f.name.endsWith(".txt")
            }
        } ?: return null
        if (files.isEmpty()) return null
        val out = HashMap<Int, String>(files.size)
        files.forEach { f ->
            val pagePart = if (snapshot.isNullOrEmpty()) {
                f.name.removePrefix("ov_${id}_").removeSuffix(".txt")
            } else {
                f.name.removePrefix("ov_${id}_${snapshot}_").removeSuffix(".txt")
            }
            val page = pagePart.toIntOrNull()
            if (page != null) runCatching { out[page] = f.readText() }
        }
        return if (out.isEmpty()) null else out
    }

    /**
     * 批次62：清空整份会话（设置「恢复上次打开的文件」关闭时调用 —— **既不记录也
     * 不恢复**）。等价于写入空清单：session.json 置空、所有 draft_ / ov_ 孤儿一并删。
     */
    @Synchronized
    fun clear() {
        save(emptyList(), emptyMap(), emptyMap())
    }

    /** 写会话（正文/改动页先落，json 最后原子替换 —— 中断时最坏回到上一份完整快照）。 */
    @Synchronized
    fun save(
        entries: List<Entry>,
        drafts: Map<String, String>,
        overlays: Map<String, Map<Int, String>>
    ) {
        if (!dir.isDirectory && !dir.mkdirs()) throw IOException("cannot create editor session directory")
        val keep = HashSet<String>().apply { add(sessionFile.name) }
        val arr = JSONArray()
        val snapshot = java.util.UUID.randomUUID().toString()
        entries.forEach { e ->
            if (!isSafeId(e.id)) throw IOException("invalid editor session id")
            val o = JSONObject()
            o.put("id", e.id)
            e.file?.let { o.put("file", it) }
            e.uri?.let { o.put("uri", it) }
            o.put("name", e.name)
            o.put("charset", e.charset)
            o.put("win", e.windowed)
            o.put("active", e.active)
            o.put("page", e.page)
            o.put("edited", e.edited)
            o.put("size", e.size)
            o.put("mtime", e.mtime)
            o.put("snapshot", snapshot)
            arr.put(o)
            drafts[e.id]?.let { text ->
                val file = draftFile(e.id, snapshot)
                writeAtomically(file, text)
                keep.add(file.name)
            }
            overlays[e.id]?.forEach { (page, text) ->
                val file = overlayFile(e.id, page, snapshot)
                writeAtomically(file, text)
                keep.add(file.name)
            }
        }
        writeAtomically(sessionFile, arr.toString())
        // 清孤儿：已关闭标签 / 改动已保存清脏的旧草稿与改动页。
        dir.listFiles()?.forEach { f -> if (f.name !in keep) f.delete() }
    }

    companion object {
        private const val TAG = "SessionStore"
    }
}
