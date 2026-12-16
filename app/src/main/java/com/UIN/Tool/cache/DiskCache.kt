package com.UIN.Tool.cache

import com.UIN.Tool.constants.AppConstants
import com.UIN.Tool.log.Logger
import java.io.File
import java.security.MessageDigest

/**
 * 磁盘缓存管理器
 * - 文件名: URL 的 SHA-256 哈希
 * - 元数据: {hash}.meta (etag, lastModified, timestamp)
 * - 支持 TTL 过期清理
 */
object DiskCache {

    private const val TAG = "DiskCache"
    private const val DEFAULT_TTL_MS = 24 * 60 * 60 * 1000L // 1 天

    private const val MEMORY_CACHE_MAX_BYTES = 8L * 1024 * 1024 // B-73：内存缓存字节上限
    private const val DISK_CACHE_MAX_BYTES = 64L * 1024 * 1024 // B-74：磁盘缓存总容量上限

    // B-73：原先是无上限 ConcurrentHashMap，图标全量常驻内存；
    // 改为按访问顺序的 LinkedHashMap + 字节上限，超出即淘汰最久未访问项
    private val memoryLock = Any()
    private val memoryCache = LinkedHashMap<String, MemoryEntry>(64, 0.75f, true)
    private var memoryBytes = 0L
    @Volatile private var defaultTtlMs = DEFAULT_TTL_MS

    private fun memGet(hash: String): ByteArray? = synchronized(memoryLock) {
        val entry = memoryCache[hash] ?: return@synchronized null
        if (System.currentTimeMillis() - entry.timestamp > defaultTtlMs) {
            memoryCache.remove(hash)
            memoryBytes -= entry.data.size
            null
        } else {
            entry.data
        }
    }

    private fun memPut(hash: String, data: ByteArray, timestamp: Long = System.currentTimeMillis()) {
        synchronized(memoryLock) {
            if (data.size > MEMORY_CACHE_MAX_BYTES) {
                memoryCache.remove(hash)?.let { memoryBytes -= it.data.size }
                return
            }
            memoryCache[hash]?.let { memoryBytes -= it.data.size }
            memoryCache[hash] = MemoryEntry(data, timestamp)
            memoryBytes += data.size
            val it = memoryCache.entries.iterator()
            while (memoryBytes > MEMORY_CACHE_MAX_BYTES && it.hasNext()) {
                val eldest = it.next()
                memoryBytes -= eldest.value.data.size
                it.remove()
            }
        }
    }

    private fun memRemove(hash: String) = synchronized(memoryLock) {
        memoryCache.remove(hash)?.let { memoryBytes -= it.data.size }
    }

    private fun memoryKey(dir: File, hash: String): String = "${dir.absolutePath}/$hash"

    private fun memClear() = synchronized(memoryLock) {
        memoryCache.clear()
        memoryBytes = 0L
    }

    /**
     * 获取缓存目录
     */
    fun getCacheDir(subDir: String = "disk_cache"): File {
        val safePart = subDir.replace('\\', '/')
        require(
            safePart.isNotBlank() && !safePart.startsWith('/') &&
                safePart.split('/').none { it.isBlank() || it == "." || it == ".." }
        ) { "invalid cache directory" }
        val root = File(AppConstants.CACHE_DIR).canonicalFile
        val dir = File(root, safePart).canonicalFile
        require(dir.path.startsWith(root.path + File.separator)) { "cache directory escapes cache root" }
        if (!dir.isDirectory && !dir.mkdirs()) throw java.io.IOException("cannot create cache directory")
        return dir
    }

    /**
     * 获取缓存文件（内存 → 磁盘）
     *
     * 磁盘字节会与写入时记录的 SHA-256 校验：
     * 文件被截断、写坏或被外部改过时直接当作缓存未命中并删除，
     * 不再把损坏内容交给上层（图标会因此一直显示占位图）。
     */
    @Synchronized
    fun get(url: String, subDir: String = "disk_cache"): ByteArray? {
        val hash = sha256(url)
        val dir = getCacheDir(subDir)
        val file = File(dir, hash)

        // 1. 内存缓存
        val cacheKey = memoryKey(dir, hash)
        memGet(cacheKey)?.let { return it }

        // 2. 磁盘缓存
        if (!file.exists()) return null

        // 检查 TTL
        val meta = readMeta(dir, hash)
        val timestamp = meta?.timestamp ?: file.lastModified()
        if (System.currentTimeMillis() - timestamp > defaultTtlMs) {
            Logger.d(TAG, "Cache expired for: $url")
            file.delete()
            File(dir, "$hash.meta").delete()
            return null
        }

        val data = try {
            file.readBytes()
        } catch (e: Exception) {
            Logger.w(TAG, "failed to read cache for: $url (${e.message})")
            file.delete()
            File(dir, "$hash.meta").delete()
            return null
        }

        // 写入时记录了摘要就校验；老缓存没有摘要，交给上层做格式校验（如图片解码）
        val expected = meta?.sha256
        if (!expected.isNullOrEmpty() && !expected.equals(sha256(data), ignoreCase = true)) {
            Logger.w(TAG, "cache corrupted for: $url (size=${data.size}), dropping")
            file.delete()
            File(dir, "$hash.meta").delete()
            memRemove(cacheKey)
            return null
        }

        memPut(cacheKey, data, timestamp)
        return data
    }

    /**
     * 写入缓存
     */
    @Synchronized
    fun put(url: String, data: ByteArray, etag: String? = null, lastModified: String? = null, subDir: String = "disk_cache") {
        val hash = sha256(url)
        val dir = getCacheDir(subDir)
        val file = File(dir, hash)
        val cacheKey = memoryKey(dir, hash)
        val tmp = File(dir, ".$hash.${java.util.UUID.randomUUID()}.tmp")
        try {
            tmp.writeBytes(data)
            if (!atomicReplace(tmp, file)) {
                Logger.w(TAG, "atomic cache move failed for: $url")
                return
            }

            val meta = CacheMeta(
                timestamp = System.currentTimeMillis(),
                etag = etag,
                lastModified = lastModified,
                sha256 = sha256(data)
            )
            if (!writeMeta(dir, hash, meta)) {
                // 旧 meta 的摘要可能对应旧字节；删不掉时读取端会安全地拒绝新缓存。
                File(dir, "$hash.meta").delete()
            }
            memPut(cacheKey, data, meta.timestamp)
            Logger.d(TAG, "Cached ${data.size} bytes for: $url")
        } catch (e: Exception) {
            Logger.w(TAG, "failed to write cache for: $url (${e.message})")
        } finally {
            if (tmp.exists()) tmp.delete()
        }
    }

    /**
     * 删除单个缓存条目（数据、元数据、临时文件与内存副本）
     */
    @Synchronized
    fun remove(url: String, subDir: String = "disk_cache") {
        val hash = sha256(url)
        val dir = getCacheDir(subDir)
        File(dir, hash).delete()
        File(dir, "$hash.meta").delete()
        File(dir, "$hash.tmp").delete()
        File(dir, "$hash.meta.tmp").delete()
        dir.listFiles()?.filter { it.name.startsWith(".$hash.") && it.extension == "tmp" }
            ?.forEach { it.delete() }
        memRemove(memoryKey(dir, hash))
    }

    /**
     * 获取缓存的 ETag（用于条件请求）
     */
    @Synchronized
    fun getEtag(url: String, subDir: String = "disk_cache"): String? {
        val hash = sha256(url)
        val dir = getCacheDir(subDir)
        return readMeta(dir, hash)?.etag
    }

    /**
     * 获取缓存的 Last-Modified（用于条件请求）
     */
    @Synchronized
    fun getLastModified(url: String, subDir: String = "disk_cache"): String? {
        val hash = sha256(url)
        val dir = getCacheDir(subDir)
        return readMeta(dir, hash)?.lastModified
    }

    /**
     * 检查缓存是否存在且未过期
     */
    @Synchronized
    fun exists(url: String, subDir: String = "disk_cache"): Boolean {
        val hash = sha256(url)
        val dir = getCacheDir(subDir)
        val file = File(dir, hash)
        if (!file.exists()) return false

        val meta = readMeta(dir, hash)
        return System.currentTimeMillis() - (meta?.timestamp ?: file.lastModified()) <= defaultTtlMs
    }

    /**
     * 清理过期缓存
     */
    @Synchronized
    fun cleanup(subDir: String = "disk_cache") {
        val dir = getCacheDir(subDir)
        val now = System.currentTimeMillis()
        var cleaned = 0

        // B-74：原先只遍历 .meta——缺 meta 的数据文件永远不会被清（磁盘无限增长）。
        // 改为遍历数据文件本身，时间戳优先取 meta、缺 meta 时回退文件 mtime。
        val dataFiles = dir.listFiles()?.filter {
            it.isFile && !it.name.startsWith(".") && it.extension != "meta" && it.extension != "tmp"
        } ?: emptyList()

        for (file in dataFiles) {
            val meta = readMeta(dir, file.name)
            val ts = meta?.timestamp ?: file.lastModified()
            if (now - ts > defaultTtlMs) {
                file.delete()
                File(dir, "${file.name}.meta").delete()
                File(dir, "${file.name}.tmp").delete()
                memRemove(memoryKey(dir, file.name))
                cleaned++
            }
        }

        // 孤儿 meta（数据文件已被删）一并清掉
        dir.listFiles()?.forEach { f ->
            if (f.isFile && f.extension == "meta" && !File(dir, f.nameWithoutExtension).exists()) {
                f.delete()
            }
            if (f.isFile && f.name.startsWith(".") && f.extension == "tmp" &&
                now - f.lastModified() > defaultTtlMs
            ) {
                f.delete()
            }
            if (f.isFile && f.name.contains(".rollback_") && now - f.lastModified() > defaultTtlMs) {
                // Cache contents are disposable; aged rollback copies must not accumulate forever.
                f.delete()
            }
        }

        // B-74：总容量上限，超出按最旧优先淘汰
        enforceDiskLimit(dir)

        if (cleaned > 0) {
            Logger.i(TAG, "Cleaned $cleaned expired cache entries")
        }
    }

    /** B-74：磁盘缓存总大小超过上限时，按 lastModified 从旧到新删除，直到回到上限内 */
    private fun enforceDiskLimit(dir: File) {
        val files = dir.listFiles()?.filter {
            it.isFile && ((!it.name.startsWith(".") && it.extension != "meta" && it.extension != "tmp") ||
                it.name.contains(".rollback_"))
        } ?: return
        var total = files.sumOf { it.length() }
        if (total <= DISK_CACHE_MAX_BYTES) return

        for (file in files.sortedBy { it.lastModified() }) {
            if (total <= DISK_CACHE_MAX_BYTES) break
            val len = file.length()
            if (file.delete()) {
                total -= len
                File(dir, "${file.name}.meta").delete()
                memRemove(memoryKey(dir, file.name))
            }
        }
        Logger.i(TAG, "Disk cache trimmed, now ${total / 1024} KB")
    }

    /**
     * 清理所有缓存
     */
    @Synchronized
    fun clearAll(subDir: String = "disk_cache") {
        val dir = getCacheDir(subDir)
        dir.deleteRecursively()
        dir.mkdirs()
        memClear()
        Logger.i(TAG, "Cleared all disk cache")
    }

    /**
     * 设置 TTL
     */
    fun setTtl(ttlMs: Long) {
        defaultTtlMs = ttlMs
    }

    // ==================== 内部方法 ====================

    private fun sha256(input: String): String = sha256(input.toByteArray(Charsets.UTF_8))

    private fun sha256(bytes: ByteArray): String {
        val md = MessageDigest.getInstance("SHA-256")
        return md.digest(bytes).joinToString("") { "%02x".format(it) }
    }

    private fun readMeta(dir: File, hash: String): CacheMeta? {
        val metaFile = File(dir, "$hash.meta")
        return readMetaFromFile(metaFile)
    }

    private fun readMetaFromFile(metaFile: File): CacheMeta? {
        if (!metaFile.exists()) return null
        return try {
            val lines = metaFile.readLines()
            CacheMeta(
                timestamp = lines.getOrNull(0)?.toLongOrNull() ?: return null,
                etag = lines.getOrNull(1)?.ifEmpty { null },
                lastModified = lines.getOrNull(2)?.ifEmpty { null },
                sha256 = lines.getOrNull(3)?.ifEmpty { null }
            )
        } catch (e: Exception) {
            null
        }
    }

    /** 目标替换失败时先让旧文件改名留存，失败则恢复旧文件，不主动删除它。 */
    private fun atomicReplace(tmp: File, target: File): Boolean {
        if (tmp.renameTo(target)) return true
        val backup = File(target.parentFile, ".${target.name}.rollback_${java.util.UUID.randomUUID()}")
        val hadTarget = target.exists()
        if (hadTarget && !target.renameTo(backup)) return false
        if (tmp.renameTo(target)) {
            if (hadTarget && !backup.delete()) {
                Logger.w(TAG, "cannot remove replaced cache backup: ${backup.path}")
            }
            return true
        }
        if (hadTarget && !backup.renameTo(target)) {
            Logger.e(TAG, "cache replace and rollback failed; old file retained at ${backup.path}")
        }
        return false
    }

    private fun writeMeta(dir: File, hash: String, meta: CacheMeta): Boolean {
        val metaFile = File(dir, "$hash.meta")
        val tmp = File(dir, ".$hash.meta.${java.util.UUID.randomUUID()}.tmp")
        return try {
            tmp.writeText(buildString {
                appendLine(meta.timestamp)
                appendLine(meta.etag ?: "")
                appendLine(meta.lastModified ?: "")
                appendLine(meta.sha256 ?: "")
            })
            atomicReplace(tmp, metaFile)
        } catch (e: Exception) {
            Logger.w(TAG, "failed to write cache metadata ${metaFile.name}: ${e.message}")
            false
        } finally {
            if (tmp.exists()) tmp.delete()
        }
    }

    private data class CacheMeta(
        val timestamp: Long,
        val etag: String?,
        val lastModified: String?,
        /** 缓存内容的 SHA-256；老版本写的 meta 没有这一行 */
        val sha256: String? = null
    )

    private data class MemoryEntry(val data: ByteArray, val timestamp: Long)
}
