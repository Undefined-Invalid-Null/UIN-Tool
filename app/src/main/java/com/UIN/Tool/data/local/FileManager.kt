package com.UIN.Tool.data.local

import com.UIN.Tool.R
import com.UIN.Tool.utils.Str
import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import com.UIN.Tool.log.Logger
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class FileManager(private val context: Context) {

    private val TAG = "FileManager"

    private companion object {
        /** G-04/D-25：解压防护上限（zip bomb）——条目数与累计解压字节数 */
        private const val MAX_ZIP_ENTRIES = 500_000
        private const val MAX_UNCOMPRESSED_BYTES = 4L * 1024 * 1024 * 1024
    }

    private fun writeAtomically(target: File, write: (File) -> Unit) {
        val parent = target.absoluteFile.parentFile ?: throw IOException("file has no parent: ${target.path}")
        if (!parent.isDirectory && !parent.mkdirs()) throw IOException("cannot create directory: ${parent.path}")
        if (target.exists() && !target.isFile) throw IOException("target is not a file: ${target.path}")
        val staging = File(parent, ".${target.name}.${java.util.UUID.randomUUID()}.part")
        try {
            write(staging)
            if (!staging.renameTo(target)) {
                val rollback = File(parent, ".${target.name}.rollback_${java.util.UUID.randomUUID()}")
                val hadTarget = target.exists()
                if (hadTarget && !target.renameTo(rollback)) throw IOException("cannot preserve file: ${target.path}")
                if (!staging.renameTo(target)) {
                    if (hadTarget && !rollback.renameTo(target)) {
                        throw IOException("cannot publish file; original retained at ${rollback.path}")
                    }
                    throw IOException("cannot publish file: ${target.path}")
                }
                if (hadTarget && !rollback.delete()) Logger.w(TAG, "previous file retained at ${rollback.path}")
            }
        } finally {
            if (staging.exists()) staging.delete()
        }
    }

    fun copyUriToFile(uri: Uri, destFile: File): Boolean {
        return try {
            val resolver: ContentResolver = context.contentResolver
            // m.txt 第 7 条：内置选择器也可能给出打不开的 URI（路径不可读）。
            // 原先 null 流也算成功（`use` 不执行，函数照样返回 true），
            // 调用方于是拿到一个 0 字节的临时文件还当成了导入成功。
            val input = resolver.openInputStream(uri) ?: return false
            input.use { inputStream ->
                writeAtomically(destFile) { staging ->
                    FileOutputStream(staging).use { outputStream ->
                        inputStream.copyTo(outputStream)
                    }
                }
            }
            true
        } catch (e: Exception) {
            Logger.e(TAG, Str.get(R.string.failed_to_copy_uri_to_file), e)
            false
        }
    }

    fun readFileToString(file: File): String? {
        return try {
            if (!file.exists()) return null
            file.readText()
        } catch (e: Exception) {
            Logger.e(TAG, Str.get(R.string.failed_to_read_file_file_absolutepat, file.absolutePath), e)
            null
        }
    }

    fun writeStringToFile(file: File, content: String): Boolean {
        return try {
            writeAtomically(file) { it.writeText(content) }
            true
        } catch (e: Exception) {
            Logger.e(TAG, Str.get(R.string.failed_to_write_file_file_absolutepa, file.absolutePath), e)
            false
        }
    }

    fun deleteRecursively(file: File): Boolean {
        return try {
            when {
                java.nio.file.Files.isSymbolicLink(file.toPath()) -> file.delete()
                !file.exists() -> true
                file.isDirectory -> {
                    val children = file.listFiles() ?: return false
                    val childrenDeleted = children.all { deleteRecursively(it) }
                    childrenDeleted && file.delete()
                }
                else -> file.delete()
            }
        } catch (e: Exception) {
            Logger.e(TAG, Str.get(R.string.failed_to_delete_file_absolutepath, file.absolutePath), e)
            false
        }
    }

    fun copyDirectory(src: File, dst: File): Boolean {
        return try {
            if (!src.isDirectory || java.nio.file.Files.isSymbolicLink(src.toPath())) return false
            if (java.nio.file.Files.isSymbolicLink(dst.toPath())) return false
            val srcPath = src.canonicalPath
            val dstPath = dst.canonicalPath
            if (dstPath == srcPath || dstPath.startsWith(srcPath + File.separator)) return false
            if (!dst.exists() && !dst.mkdirs()) return false

            val children = src.listFiles() ?: return false
            children.all { file ->
                if (java.nio.file.Files.isSymbolicLink(file.toPath())) return@all false
                val destFile = File(dst, file.name)
                // copyTo(overwrite=true) follows an existing destination symlink. Refuse it
                // so a restored/copy operation cannot overwrite a file outside dst.
                if (java.nio.file.Files.isSymbolicLink(destFile.toPath())) return@all false
                if (file.isDirectory) {
                    if (destFile.exists() && !destFile.isDirectory) return@all false
                    copyDirectory(file, destFile)
                } else {
                    if (destFile.exists() && !destFile.isFile) return@all false
                    file.copyTo(destFile, overwrite = true)
                    true
                }
            }
        } catch (e: Exception) {
            Logger.e(TAG, Str.get(R.string.failed_to_copy_directory), e)
            false
        }
    }

    fun zipDirectory(srcDir: File, destZip: File): Boolean {
        return try {
            if (!srcDir.isDirectory || java.nio.file.Files.isSymbolicLink(srcDir.toPath())) {
                throw IOException("source is not a regular directory: ${srcDir.path}")
            }
            val sourcePath = srcDir.canonicalPath
            if (destZip.canonicalPath.startsWith(sourcePath + File.separator)) {
                throw IOException("archive destination is inside source directory")
            }
            writeAtomically(destZip) { staging ->
                ZipOutputStream(FileOutputStream(staging)).use { zos ->
                    zipFileRecursive(srcDir, srcDir, zos)
                }
            }
            true
        } catch (e: Exception) {
            Logger.e(TAG, Str.get(R.string.failed_to_compress_directory), e)
            false
        }
    }

    private fun zipFileRecursive(rootDir: File, file: File, zos: ZipOutputStream) {
        if (java.nio.file.Files.isSymbolicLink(file.toPath())) {
            throw IOException("symbolic links are not supported in directory archives: ${file.path}")
        }
        if (file.isDirectory) {
            val children = file.listFiles()
                ?: throw java.io.IOException("Cannot list directory: ${file.absolutePath}")
            children.forEach { child ->
                zipFileRecursive(rootDir, child, zos)
            }
        } else {
            try {
                val entryName = file.absolutePath
                    .removePrefix(rootDir.absolutePath)
                    .removePrefix("/")
                zos.putNextEntry(ZipEntry(entryName))
                FileInputStream(file).use { fis ->
                    fis.copyTo(zos)
                }
                zos.closeEntry()
            } catch (e: Exception) {
                Logger.e(TAG, Str.get(R.string.failed_to_add_file_to_zip_file_absol, file.absolutePath), e)
                // G-04/D-24：失败必须上抛——原先只记日志继续，打包静默漏文件却仍报成功
                throw e
            }
        }
    }

    fun unzipFile(zipFile: File, destDir: File): Boolean {
        val parent = destDir.absoluteFile.parentFile ?: return false
        val stagingDir = File(parent, ".${destDir.name}.extract_${java.util.UUID.randomUUID()}")
        return try {
            if (java.nio.file.Files.isSymbolicLink(destDir.toPath())) throw IOException("extraction target is a symbolic link")
            if (destDir.exists() && (!destDir.isDirectory || destDir.list()?.isNotEmpty() == true)) {
                throw IOException("extraction target must be an empty directory")
            }
            if (!parent.isDirectory && !parent.mkdirs()) throw IOException("cannot create extraction parent")
            if (!stagingDir.mkdir()) throw IOException("cannot create extraction staging directory")
            val destCanonical = stagingDir.canonicalPath
            var entryCount = 0
            var totalBytes = 0L
            ZipInputStream(FileInputStream(zipFile)).use { zis ->
                var entry: ZipEntry? = zis.nextEntry
                while (entry != null) {
                    entryCount++
                    // G-04/D-25：条目数与累计解压体积上限，防 zip bomb（原先完全无限制）
                    if (entryCount > MAX_ZIP_ENTRIES || totalBytes > MAX_UNCOMPRESSED_BYTES) {
                        Logger.e(TAG, "unzipFile: limit exceeded (entries=$entryCount bytes=$totalBytes): ${zipFile.absolutePath}")
                        throw IOException("archive extraction limit exceeded")
                    }
                    if (!isSafeZipEntry(entry.name)) {
                        Logger.e(TAG, Str.get(R.string.failed_to_unzip_zipfile_absolutepath, zipFile.absolutePath))
                        throw IOException("unsafe archive entry")
                    }
                    val targetFile = File(stagingDir, entry.name)
                    if (!targetFile.canonicalPath.startsWith(destCanonical + File.separator)) {
                        Logger.e(TAG, Str.get(R.string.failed_to_unzip_zipfile_absolutepath, zipFile.absolutePath))
                        throw IOException("archive entry escapes extraction directory")
                    }
                    if (entry.isDirectory) {
                        if (!targetFile.isDirectory && !targetFile.mkdirs()) throw IOException("cannot create directory: ${targetFile.path}")
                    } else {
                        writeAtomically(targetFile) { staging ->
                            FileOutputStream(staging).use { fos ->
                                val buffer = ByteArray(64 * 1024)
                                while (true) {
                                    val read = zis.read(buffer)
                                    if (read < 0) break
                                    if (read.toLong() > MAX_UNCOMPRESSED_BYTES - totalBytes) {
                                        throw IOException("Uncompressed size limit exceeded")
                                    }
                                    fos.write(buffer, 0, read)
                                    totalBytes += read
                                }
                            }
                        }
                        if (totalBytes > MAX_UNCOMPRESSED_BYTES) {
                            Logger.e(TAG, "unzipFile: uncompressed size limit exceeded ($totalBytes): ${zipFile.absolutePath}")
                            throw IOException("uncompressed size limit exceeded")
                        }
                    }
                    entry = zis.nextEntry
                }
            }
            if (destDir.exists() && !destDir.delete()) throw IOException("cannot replace empty extraction target")
            if (!stagingDir.renameTo(destDir)) {
                if (!destDir.exists()) destDir.mkdirs()
                throw IOException("cannot publish extracted archive")
            }
            true
        } catch (e: Exception) {
            Logger.e(TAG, Str.get(R.string.failed_to_unzip_zipfile_absolutepath, zipFile.absolutePath), e)
            false
        } finally {
            if (stagingDir.exists()) stagingDir.deleteRecursively()
        }
    }

    private fun isSafeZipEntry(entryName: String): Boolean {
        if (entryName.isEmpty()) return true
        if (entryName.contains("..")) return false
        if (entryName.startsWith("/") || entryName.startsWith("\\")) return false
        if (entryName.matches(Regex("[A-Za-z]:.*"))) return false
        return true
    }

    fun getFileSize(file: File): Long {
        return if (file.exists() && file.isFile) {
            file.length()
        } else if (file.exists() && file.isDirectory) {
            file.listFiles()?.sumOf { getFileSize(it) } ?: 0
        } else {
            0
        }
    }

    fun createDirectory(path: String): Boolean {
        return try {
            val dir = File(path)
            dir.isDirectory || dir.mkdirs()
        } catch (e: Exception) {
            Logger.e(TAG, Str.get(R.string.failed_to_create_directory_path, path), e)
            false
        }
    }
}
