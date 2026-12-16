package com.UIN.Tool.core.update

import com.UIN.Tool.R
import com.UIN.Tool.utils.Str
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import androidx.core.app.NotificationCompat
import androidx.core.content.FileProvider
import com.UIN.Tool.MainActivity
import com.UIN.Tool.log.Logger
import com.UIN.Tool.constants.AppConstants as Constants
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

class UpdateDownloader(
    private val context: Context,
    // B-54/C-18：默认自建（保持旧调用可用），正式路径由 AppContainer 注入共享 client，
    // 避免每个下载器各持一份连接池与缓存
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()
) {

    companion object {
        private const val TAG = "UpdateDownloader"
        private const val CHANNEL_ID = "update_download_channel"
        private const val NOTIFICATION_ID = 1001
        private const val MAX_UPDATE_BYTES = 1024L * 1024 * 1024
    }

    private var onDownloadListener: OnDownloadListener? = null

    /** B-60：cancelDownload() 在调用线程写、下载线程读，必须 volatile 才能立即生效 */
    @Volatile
    private var isDownloading = false

    @Volatile
    private var downloadThread: Thread? = null
    @Volatile
    private var activeCall: okhttp3.Call? = null
    private val downloadGeneration = java.util.concurrent.atomic.AtomicLong(0L)

    /** B-62：回调统一切主线程，调用方（Compose 状态 / Toast / 安装跳转）不再在工作线程碰 UI */
    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())

    private fun notifyStart(generation: Long) = mainHandler.post {
        if (isCurrentDownload(generation)) onDownloadListener?.onStart()
    }
    private fun notifyProgress(generation: Long, progress: Int, downloaded: Long, total: Long) =
        mainHandler.post {
            if (isCurrentDownload(generation)) onDownloadListener?.onProgress(progress, downloaded, total)
        }
    private fun notifySuccess(generation: Long, file: File) = mainHandler.post {
        if (downloadGeneration.get() == generation) onDownloadListener?.onSuccess(file)
    }
    private fun notifyFailed(generation: Long, error: String) = mainHandler.post {
        if (downloadGeneration.get() == generation) onDownloadListener?.onFailed(error)
    }

    private val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    interface OnDownloadListener {
        fun onStart()
        fun onProgress(progress: Int, downloaded: Long, total: Long)
        fun onSuccess(file: File)
        fun onFailed(error: String)
    }

    init {
        createNotificationChannel()
    }

    fun setOnDownloadListener(listener: OnDownloadListener) {
        this.onDownloadListener = listener
    }

    /** B-58 同源：下载结束后（或页面销毁时）调用，避免回调已销毁的界面 */
    fun clearDownloadListener() {
        this.onDownloadListener = null
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                Str.get(R.string.update_download),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = Str.get(R.string.app_update_download_progress)
                setShowBadge(false)
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    @Synchronized
    fun startDownload(downloadUrl: String, versionName: String, expectedSha256: String = "") {
        if (isDownloading) {
            Logger.w(TAG, Str.get(R.string.download_in_progress))
            return
        }

        isDownloading = true
        val generation = downloadGeneration.incrementAndGet()
        notifyStart(generation)

        // 创建下载目录
        val downloadDir = File(Constants.DOWNLOAD_DIR)
        if (!downloadDir.isDirectory && !downloadDir.mkdirs()) {
            isDownloading = false
            notifyFailed(generation, Str.get(R.string.download_failed))
            return
        }

        // Release tag 来自远端元数据，不可直接作为路径片段：版本名里的 `/`
        // 会让 File(downloadDir, name) 进入子目录，甚至通过 `../` 越出下载目录。
        // 保留常见版本字符，替换其余字符，并限制长度以固定输出文件名。
        val cleanVersion = versionName
            .replace(Regex("^[vV]"), "")
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .trim('.')
            .take(80)
            .ifEmpty { "unknown" }
        val fileName = "UIN_Tool_v${cleanVersion}.apk"
        val file = File(downloadDir, fileName).canonicalFile
        if (file.parentFile != downloadDir.canonicalFile) {
            isDownloading = false
            notifyFailed(generation, Str.get(R.string.download_failed))
            return
        }

        if (file.exists() && !file.isFile) {
            isDownloading = false
            notifyFailed(generation, Str.get(R.string.download_failed))
            return
        }
        val downloadTemp = File(downloadDir, ".${file.name}.${java.util.UUID.randomUUID()}.part")

        Logger.i(TAG, Str.get(R.string.starting_download_downloadurl, downloadUrl))
        Logger.param(TAG, Str.get(R.string.save_path), file.absolutePath)
        if (expectedSha256.isNotEmpty()) {
            Logger.param(TAG, "expectedSha256", expectedSha256)
        } else {
            // M-1：没有发布哈希时不再直接放行，仍会用「与已安装应用签名一致」兜底校验。
            Logger.w(TAG, "no SHA-256 published in release, will rely on APK signature check")
        }

        // 显示通知
        showNotification(versionName)
        // B-61：切到前台服务持有通知，后台不被回收（ID 与进度通知同为 1001，进度可直接续上）
        UpdateDownloadService.setCancelAction { cancelDownload() }
        UpdateDownloadService.start(context, versionName)

        downloadThread = Thread {
            try {
                val request = Request.Builder()
                    .url(downloadUrl)
                    .header("User-Agent", "UIN-Tool-Android")
                    .build()

                val call = client.newCall(request)
                synchronized(this) {
                    if (!isCurrentDownload(generation)) call.cancel() else activeCall = call
                }
                val response = call.execute()
                if (!response.isSuccessful) {
                    response.close()
                    throw Exception(Str.get(R.string.download_failed_response_code, response.code))
                }

                val body = response.body ?: run {
                    response.close()
                    throw Exception(Str.get(R.string.response_body_is_empty))
                }
                val contentLength = body.contentLength()
                if (contentLength > MAX_UPDATE_BYTES) {
                    throw java.io.IOException("update package exceeds $MAX_UPDATE_BYTES bytes")
                }
                var downloadedTotal = 0L

                FileOutputStream(downloadTemp).use { fos ->
                    body.byteStream().use { inputStream ->
                        val buffer = ByteArray(8192)
                        var bytesRead: Int
                        var downloaded = 0L
                        var lastProgress = -1

                        while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                            // 检查是否被取消
                            if (!isCurrentDownload(generation)) {
                                downloadTemp.delete()
                                throw Exception(Str.get(R.string.download_cancelled))
                            }
                            if (downloaded > MAX_UPDATE_BYTES - bytesRead) {
                                throw java.io.IOException("update package exceeds $MAX_UPDATE_BYTES bytes")
                            }

                            fos.write(buffer, 0, bytesRead)
                            downloaded += bytesRead
                            downloadedTotal = downloaded

                            val progress = if (contentLength > 0) {
                                (downloaded * 100 / contentLength).toInt()
                            } else 0

                            if (progress != lastProgress) {
                                lastProgress = progress
                                updateNotification(progress, downloaded, contentLength)
                                notifyProgress(generation, progress, downloaded, contentLength)
                                Logger.d(TAG, Str.get(R.string.download_progress_progress, progress))
                            }
                        }
                    }
                    if (contentLength >= 0 && downloadedTotal != contentLength) {
                        throw java.io.IOException("incomplete download: $downloadedTotal/$contentLength bytes")
                    }
                    fos.fd.sync()
                }

                // ✅ 下载完成：若发布方声明了 SHA-256，则校验文件哈希，不匹配即拒绝安装
                if (expectedSha256.isNotEmpty()) {
                    val actual = computeSha256(downloadTemp)
                    if (actual.isEmpty() || !actual.equals(expectedSha256, ignoreCase = true)) {
                        Logger.e(TAG, Str.get(R.string.apk_sha256_mismatch, expectedSha256, actual))
                        downloadTemp.delete()
                        throw Exception(Str.get(R.string.apk_sha256_mismatch, expectedSha256, actual))
                    }
                    Logger.success(TAG, "SHA-256 verified: $actual")
                }

                // M-1：SHA-256 与 APK 来自同一发布源，被同时篡改时挡不住。
                // 再校验新包签名必须与当前安装的 UIN Tool 一致 —— 换签名意味着
                // 根本不是官方构建，直接拒绝。
                if (!verifyApkSignature(downloadTemp)) {
                    downloadTemp.delete()
                    throw Exception(Str.get(R.string.apk_signature_mismatch))
                }
                Logger.success(TAG, "APK signature matches installed app")
                if (!isCurrentDownload(generation)) throw Exception(Str.get(R.string.download_cancelled))

                synchronized(this) {
                    if (!isCurrentDownload(generation)) throw Exception(Str.get(R.string.download_cancelled))
                    if (!downloadTemp.renameTo(file)) {
                        val rollback = File(downloadDir, ".${file.name}.rollback_${java.util.UUID.randomUUID()}")
                        val hadTarget = file.exists()
                        if (hadTarget && !file.renameTo(rollback)) {
                            throw java.io.IOException("cannot preserve previous downloaded APK")
                        }
                        if (!downloadTemp.renameTo(file)) {
                            if (hadTarget && !rollback.renameTo(file)) {
                                throw java.io.IOException("cannot publish APK; previous file retained at ${rollback.path}")
                            }
                            throw java.io.IOException("cannot publish downloaded APK")
                        }
                        if (hadTarget && !rollback.delete()) Logger.w(TAG, "previous APK retained at ${rollback.path}")
                    }
                    // Publication and success become one commit point relative to cancelDownload().
                    Logger.success(TAG, Str.get(R.string.download_complete_file_absolutepath, file.absolutePath))
                    notificationManager.cancel(NOTIFICATION_ID)
                    UpdateDownloadService.stop(context)
                    UpdateDownloadService.setCancelAction(null)
                    isDownloading = false
                    notifySuccess(generation, file)
                }

            } catch (e: Exception) {
                Logger.e(TAG, Str.get(R.string.download_failed), e)
                // 失败/中断时删除半包，避免残留损坏 APK
                try {
                    if (downloadTemp.exists()) downloadTemp.delete()
                } catch (_: Exception) {
                }
                synchronized(this) {
                    if (isCurrentDownload(generation)) {
                        notificationManager.cancel(NOTIFICATION_ID)
                        UpdateDownloadService.stop(context)
                        UpdateDownloadService.setCancelAction(null)
                        isDownloading = false
                        notifyFailed(generation, e.message ?: Str.get(R.string.download_failed))
                    }
                }
            } finally {
                if (downloadGeneration.get() == generation) activeCall = null
            }
        }

        downloadThread?.start()
    }

    /**
     * 计算文件 SHA-256（小写十六进制），失败返回空串。
     */
    private fun computeSha256(file: File): String {
        return try {
            java.security.MessageDigest.getInstance("SHA-256").let { digest ->
                file.inputStream().use { input ->
                    val buffer = ByteArray(8192)
                    var read: Int
                    while (input.read(buffer).also { read = it } != -1) {
                        digest.update(buffer, 0, read)
                    }
                }
                digest.digest().joinToString("") { "%02x".format(it) }
            }
        } catch (e: Exception) {
            Logger.e(TAG, "computeSha256 failed: ${e.message}", e)
            ""
        }
    }

    /**
     * M-1：新下载的 APK 必须与当前安装的 UIN Tool 使用同一签名证书。
     * 这样即使发布页的 SHA-256 缺失或被一并篡改，也装不进一个「官方包名 + 陌生签名」的包。
     */
    private fun verifyApkSignature(file: File): Boolean {
        return try {
            val pm = context.packageManager
            val archive = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pm.getPackageArchiveInfo(file.absolutePath, android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES)
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(file.absolutePath, android.content.pm.PackageManager.GET_SIGNATURES)
            } ?: return false
            if (archive.packageName != context.packageName) return false
            val installed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pm.getPackageInfo(context.packageName, android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES)
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, android.content.pm.PackageManager.GET_SIGNATURES)
            }
            val archiveSigner = signerSha256(archive) ?: return false
            val installedSigner = signerSha256(installed) ?: return false
            archiveSigner == installedSigner
        } catch (e: Exception) {
            Logger.e(TAG, "verifyApkSignature failed: ${e.message}", e)
            false
        }
    }

    private fun signerSha256(info: android.content.pm.PackageInfo): String? {
        val signature = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.signingInfo?.apkContentsSigners?.firstOrNull()
        } else {
            @Suppress("DEPRECATION")
            info.signatures?.firstOrNull()
        } ?: return null
        return java.security.MessageDigest.getInstance("SHA-256")
            .digest(signature.toByteArray())
            .joinToString("") { "%02x".format(it) }
    }

    @Synchronized
    fun cancelDownload() {
        if (!isDownloading) return
        downloadGeneration.incrementAndGet()
        isDownloading = false
        activeCall?.cancel()
        activeCall = null
        downloadThread?.interrupt()
        notificationManager.cancel(NOTIFICATION_ID)
        UpdateDownloadService.stop(context)
        UpdateDownloadService.setCancelAction(null)
        Logger.i(TAG, Str.get(R.string.download_cancelled))
    }

    private fun isCurrentDownload(generation: Long): Boolean =
        isDownloading && downloadGeneration.get() == generation

    fun installApk(file: File) {
        if (!file.exists()) {
            Logger.e(TAG, Str.get(R.string.apk_file_not_found_file_absolutepath, file.absolutePath))
            return
        }
        // M-1：安装前再校验一次签名，旧下载目录里的包也不能绕过。
        if (!verifyApkSignature(file)) {
            Logger.e(TAG, Str.get(R.string.apk_signature_mismatch))
            file.delete()
            notifyFailed(downloadGeneration.get(), Str.get(R.string.apk_signature_mismatch))
            return
        }

        try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )

            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            context.startActivity(intent)
            Logger.success(TAG, Str.get(R.string.starting_install_file_name, file.name))
        } catch (e: Exception) {
            Logger.e(TAG, Str.get(R.string.failed_to_start_install), e)
        }
    }

    private fun showNotification(versionName: String) {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setContentTitle(Str.get(R.string.downloading_uin_tool_versionname, versionName))
            .setContentText(Str.get(R.string.downloading_0))
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setProgress(100, 0, false)
            .build()

        notificationManager.notify(NOTIFICATION_ID, notification)
    }

    private fun updateNotification(progress: Int, downloaded: Long, total: Long) {
        val downloadedStr = formatSize(downloaded)
        val totalStr = formatSize(total)

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setContentTitle(Str.get(R.string.downloading_update))
            .setContentText(Str.get(R.string.downloading_progress_downloadedstr_t, progress, downloadedStr, totalStr))
            .setProgress(100, progress, false)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        notificationManager.notify(NOTIFICATION_ID, notification)
    }

    private fun formatSize(size: Long): String {
        return when {
            size <= 0 -> "0 B"
            size < 1024 -> "$size B"
            size < 1024 * 1024 -> String.format(java.util.Locale.US, "%.2f KB", size / 1024.0)
            else -> String.format(java.util.Locale.US, "%.2f MB", size / (1024.0 * 1024.0))
        }
    }
}
