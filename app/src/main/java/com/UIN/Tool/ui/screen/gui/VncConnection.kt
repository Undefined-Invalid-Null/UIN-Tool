// ui/screen/gui/VncConnection.kt
package com.UIN.Tool.ui.screen.gui

import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.UIN.Tool.R
import com.UIN.Tool.gui.vnc.RfbClient
import com.UIN.Tool.gui.vnc.RfbFramebuffer
import com.UIN.Tool.gui.vnc.RfbRect
import com.UIN.Tool.utils.Str

import java.util.concurrent.atomic.AtomicInteger

/**
 * 一条 VNC 连接 + 一份可直接绘制的 Bitmap。
 *
 * RFB 读线程回调用 [pixelLock] 与绘制互斥，避免 Bitmap 在 drawImage 期间被改写。
 * 连接意外断开时会保留最后一帧并自动重连（退避），重连成功后视图缩放不重置。
 */
class VncConnection(private val port: Int) {

    enum class Status { CONNECTING, CONNECTED, RECONNECTING, CLOSED }

    val pixelLock = Any()

    var bitmap: Bitmap? = null
        private set

    var imageBitmap: ImageBitmap? by mutableStateOf(null)
        private set

    val frame = mutableIntStateOf(0)

    var connected by mutableStateOf(false)
        private set

    var status by mutableStateOf(Status.CONNECTING)
        private set

    /** 当前重连尝试次数；0 表示没有在重连。 */
    var reconnectAttempt by mutableIntStateOf(0)
        private set

    /** 终态原因：只有 [status] 为 CLOSED 且用户不是主动关闭时才非空。 */
    var closedReason by mutableStateOf<String?>(null)
        private set

    /** 最近一次断线原因，重连期间显示。 */
    var reconnectReason by mutableStateOf<String?>(null)
        private set

    var remoteClipboard by mutableStateOf<String?>(null)
        private set

    var remoteWidth by mutableStateOf(0)
        private set

    var remoteHeight by mutableStateOf(0)
        private set

    @Volatile
    private var manuallyClosed = false

    @Volatile
    private var started = false

    @Volatile
    private var retryThread: Thread? = null

    private val clientGeneration = AtomicInteger(0)

    @Volatile
    var client: RfbClient = newClient()
        private set

    private fun newClient(): RfbClient {
        val generation = clientGeneration.incrementAndGet()
        return RfbClient("127.0.0.1", port, object : RfbClient.Listener {
            private fun current(): Boolean = generation == clientGeneration.get()

            override fun onReady(name: String, framebuffer: RfbFramebuffer) {
                if (!current()) return
                createBitmap(framebuffer.width, framebuffer.height)
                connected = true
                status = Status.CONNECTED
                reconnectAttempt = 0
                closedReason = null
                reconnectReason = null
            }

            override fun onUpdated(rect: RfbRect) {
                if (!current()) return
                applyRect(rect)
            }

            override fun onResized(width: Int, height: Int) {
                if (!current()) return
                createBitmap(width, height)
            }

            override fun onClipboard(text: String) {
                if (!current()) return
                remoteClipboard = text
            }

            override fun onClosed(reason: String?) {
                if (!current()) return
                connected = false
                if (reason == null) {
                    status = Status.CLOSED
                    closedReason = null
                    reconnectReason = null
                } else {
                    scheduleReconnect(reason)
                }
            }
        })
    }

    private fun connectOnce() {
        if (manuallyClosed) return
        status = if (reconnectAttempt == 0) Status.CONNECTING else Status.RECONNECTING
        client = newClient()
        client.start()
    }

    private fun scheduleReconnect(reason: String) {
        if (manuallyClosed) {
            status = Status.CLOSED
            closedReason = null
            reconnectReason = null
            return
        }
        if (reconnectAttempt >= MAX_ATTEMPTS) {
            status = Status.CLOSED
            closedReason = reason
            reconnectReason = null
            return
        }
        reconnectAttempt++
        status = Status.RECONNECTING
        reconnectReason = reason
        retryThread?.interrupt()
        retryThread = Thread({
            try {
                Thread.sleep(backoffMs(reconnectAttempt))
            } catch (_: InterruptedException) {
                return@Thread
            }
            if (!manuallyClosed) connectOnce()
        }, "vnc-reconnect-$port").apply {
            isDaemon = true
            start()
        }
    }

    /** 手动重试：立即重连，不清除最后一帧。 */
    fun retryNow() {
        manuallyClosed = false
        started = true
        retryThread?.interrupt()
        retryThread = null
        reconnectAttempt = 0
        closedReason = null
        reconnectReason = null
        status = Status.RECONNECTING
        clientGeneration.incrementAndGet()
        client.stop()
        connectOnce()
    }

    private fun createBitmap(width: Int, height: Int) {
        if (width <= 0 || height <= 0) return
        // M-6：先按堆预算判断，避免大分辨率/多会话直接 OutOfMemoryError。
        val needed = width.toLong() * height.toLong() * 4L
        if (needed > Runtime.getRuntime().maxMemory() / 3) {
            failTooLarge(width, height)
            return
        }
        synchronized(pixelLock) {
            val existing = bitmap
            if (existing != null && existing.width == width && existing.height == height) {
                // 重连时尺寸没变：保留最后一帧，等新的全量更新覆盖
                remoteWidth = width
                remoteHeight = height
                return
            }
            val bmp = try {
                Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            } catch (e: OutOfMemoryError) {
                failTooLarge(width, height)
                return
            }
            bmp.eraseColor(android.graphics.Color.BLACK)
            bitmap = bmp
            imageBitmap = bmp.asImageBitmap()
            remoteWidth = width
            remoteHeight = height
        }
        frame.intValue++
    }

    /** M-6：帧缓冲超出堆预算时断开并给出可读原因，而不是让进程崩掉。 */
    private fun failTooLarge(width: Int, height: Int) {
        runCatching { client.stop() }
        connected = false
        status = Status.CLOSED
        closedReason = Str.get(R.string.gui_remote_too_large, width, height)
    }

    private fun applyRect(rect: RfbRect) {
        val bmp = bitmap ?: return
        val fb = client.framebuffer
        synchronized(pixelLock) {
            synchronized(fb.lock) {
                if (bmp.width != fb.width || bmp.height != fb.height) return
                if (rect.width <= 0 || rect.height <= 0) return
                bmp.setPixels(
                    fb.pixels,
                    rect.y * fb.width + rect.x,
                    fb.width,
                    rect.x,
                    rect.y,
                    rect.width,
                    rect.height
                )
            }
        }
        frame.intValue++
    }

    fun start() {
        if (started) return
        started = true
        manuallyClosed = false
        connectOnce()
    }

    fun close() {
        manuallyClosed = true
        started = false
        retryThread?.interrupt()
        retryThread = null
        clientGeneration.incrementAndGet()
        client.stop()
        connected = false
        status = Status.CLOSED
        closedReason = null
        reconnectReason = null
    }

    private companion object {
        const val MAX_ATTEMPTS = 12

        fun backoffMs(attempt: Int): Long = when (attempt) {
            1 -> 400L
            2 -> 800L
            3 -> 1_500L
            else -> 3_000L
        }
    }
}
