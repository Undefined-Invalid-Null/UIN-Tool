// gui/vnc/RfbClient.kt
package com.UIN.Tool.gui.vnc

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 极简 RFB 3.8 客户端。
 *
 * 只实现 8.0.0 自建会话需要的子集：
 * - 安全类型 None（x11vnc 用 -nopw 启动，只有本机回环）
 * - 编码 Raw / CopyRect（客户端在 SetEncodings 里只声明这两种）
 * - 键鼠输入、文本剪贴板、DesktopSize
 *
 * 不实现：鉴权、TLS、Tight/ZRLE/JPEG、多屏、光标伪编码。
 * 收到未协商的编码会直接断开，避免流错位后画花屏。
 */
class RfbClient(
    private val host: String,
    private val port: Int,
    private val listener: Listener
) {

    interface Listener {
        /** 握手完成，[framebuffer] 尺寸已就绪。 */
        fun onReady(name: String, framebuffer: RfbFramebuffer)

        /** 一块区域已更新（读线程回调）。 */
        fun onUpdated(rect: RfbRect)

        /** 远端桌面尺寸变化（读线程回调）。 */
        fun onResized(width: Int, height: Int)

        /** 远端剪贴板文本（读线程回调）。 */
        fun onClipboard(text: String)

        /** 连接结束，[reason] 为 null 表示本地主动停止。 */
        fun onClosed(reason: String?)
    }

    companion object {
        private const val MSG_SET_PIXEL_FORMAT = 0
        private const val MSG_SET_ENCODINGS = 2
        private const val MSG_FB_UPDATE_REQUEST = 3
        private const val MSG_KEY_EVENT = 4
        private const val MSG_POINTER_EVENT = 5
        private const val MSG_CLIENT_CUT_TEXT = 6

        private const val SRV_FB_UPDATE = 0
        private const val SRV_SET_COLOUR_MAP = 1
        private const val SRV_BELL = 2
        private const val SRV_CUT_TEXT = 3

        private const val ENC_RAW = 0
        private const val ENC_COPY_RECT = 1
        private const val ENC_DESKTOP_SIZE = -223

        private const val CONNECT_TIMEOUT_MS = 8_000
        private const val MAX_DIMENSION = 8_192
        // M-6：16M 像素的 ARGB 帧缓冲本身就是 64MB，连同 VncConnection 的 Bitmap
        // 要占 128MB，低端机直接 OOM。收紧到 12M（仍覆盖 4K 3840×2160）。
        private const val MAX_PIXELS = 12 * 1024 * 1024
        private const val MAX_CUT_TEXT = 1 shl 20
    }

    val framebuffer = RfbFramebuffer()

    @Volatile
    private var running = false

    @Volatile
    private var socket: Socket? = null
    @Volatile
    private var input: DataInputStream? = null
    @Volatile
    private var output: DataOutputStream? = null
    private var reader: Thread? = null

    private val writeLock = Any()
    private val closed = AtomicBoolean(false)

    /**
     * 所有输入消息都走这条单线程：
     * - 手势/按键回调在 Compose 主线程，直接写 socket 会触发 NetworkOnMainThreadException；
     * - 单线程队列同时保证 pointer/key/clipboard 的先后顺序（例如 Ctrl+V 必须紧跟剪贴板）。
     */
    private val writer = Executors.newSingleThreadExecutor { r ->
        Thread(r, "rfb-writer-$port").apply { isDaemon = true }
    }

    private var rawBuffer = ByteArray(0)

    fun start() {
        if (running) return
        running = true
        reader = Thread({ runLoop() }, "rfb-reader-$port").apply {
            isDaemon = true
            start()
        }
    }

    fun stop() {
        running = false
        closeQuietly()
        notifyClosed(null)
    }

    // ==================== 输入 ====================

    fun sendPointer(x: Int, y: Int, buttons: Int) {
        val px = x.coerceIn(0, (framebuffer.width - 1).coerceAtLeast(0))
        val py = y.coerceIn(0, (framebuffer.height - 1).coerceAtLeast(0))
        writeAsync { o ->
            o.writeByte(MSG_POINTER_EVENT)
            o.writeByte(buttons and 0xFF)
            o.writeShort(px)
            o.writeShort(py)
        }
    }

    /**
     * 单击时在按下与抬起之间留一个很短的时间。
     *
     * 远端有些应用（尤其是游戏和自绘窗口）会忽略「按下和抬起在同一帧到达」的点击；
     * 这里把两个事件放到写线程的同一个任务里，中间 sleep 约一帧，既不阻塞 UI，
     * 也不会让后续按键排到别的点击前面。
     */
    fun sendClick(x: Int, y: Int, button: Int, holdMs: Long = 24L) {
        val px = x.coerceIn(0, (framebuffer.width - 1).coerceAtLeast(0))
        val py = y.coerceIn(0, (framebuffer.height - 1).coerceAtLeast(0))
        try {
            writer.execute {
                synchronized(writeLock) {
                    val o = output ?: return@synchronized
                    try {
                        o.writeByte(MSG_POINTER_EVENT)
                        o.writeByte(button and 0xFF)
                        o.writeShort(px)
                        o.writeShort(py)
                        o.flush()
                        if (holdMs > 0L) {
                            try {
                                Thread.sleep(holdMs)
                            } catch (_: InterruptedException) {
                                Thread.currentThread().interrupt()
                            }
                        }
                        o.writeByte(MSG_POINTER_EVENT)
                        o.writeByte(0)
                        o.writeShort(px)
                        o.writeShort(py)
                        o.flush()
                    } catch (_: IOException) {
                        closeQuietly()
                    }
                }
            }
        } catch (_: RejectedExecutionException) {
            // 连接已停止：直接丢弃点击。
        }
    }

    fun sendKey(keysym: Int, down: Boolean) {
        writeAsync { o ->
            o.writeByte(MSG_KEY_EVENT)
            o.writeByte(if (down) 1 else 0)
            o.writeShort(0)
            o.writeInt(keysym)
        }
    }

    fun sendClipboard(text: String) {
        val bytes = text.toByteArray(Charsets.UTF_8)
        val n = bytes.size.coerceAtMost(MAX_CUT_TEXT)
        writeAsync { o ->
            o.writeByte(MSG_CLIENT_CUT_TEXT)
            o.writeByte(0)
            o.writeByte(0)
            o.writeByte(0)
            o.writeInt(n)
            o.write(bytes, 0, n)
        }
    }

    // ==================== 读线程 ====================

    private fun runLoop() {
        try {
            val s = Socket()
            s.tcpNoDelay = true
            s.connect(InetSocketAddress(host, port), CONNECT_TIMEOUT_MS)
            socket = s
            val ins = DataInputStream(BufferedInputStream(s.getInputStream(), 64 * 1024))
            val outs = DataOutputStream(BufferedOutputStream(s.getOutputStream(), 8 * 1024))
            input = ins
            output = outs

            val protocol = handshake(ins, outs)

            listener.onReady(protocol.name, framebuffer)

            while (running) {
                when (val type = ins.readUnsignedByte()) {
                    SRV_FB_UPDATE -> readFramebufferUpdate(ins)
                    SRV_SET_COLOUR_MAP -> skipColourMap(ins)
                    SRV_BELL -> Unit
                    SRV_CUT_TEXT -> readCutText(ins)
                    else -> throw IOException("unknown server message type $type")
                }
            }
        } catch (e: EOFException) {
            notifyClosed(if (running) "连接被远端关闭" else null)
        } catch (e: Exception) {
            notifyClosed(if (running) (e.message ?: e.javaClass.simpleName) else null)
        } finally {
            running = false
            closeQuietly()
        }
    }

    private class ProtocolInfo(val name: String)

    private fun handshake(ins: DataInputStream, outs: DataOutputStream): ProtocolInfo {
        val versionBytes = ByteArray(12)
        ins.readFully(versionBytes)
        val version = String(versionBytes, Charsets.US_ASCII)
        if (!version.startsWith("RFB ")) throw IOException("not an RFB server: $version")

        val major = version.substring(4, 7).toIntOrNull() ?: 3
        val minor = version.substring(8, 11).toIntOrNull() ?: 8
        val modern = major > 3 || (major == 3 && minor >= 8)

        outs.write(if (modern) "RFB 003.008\n".toByteArray(Charsets.US_ASCII)
        else "RFB 003.003\n".toByteArray(Charsets.US_ASCII))
        outs.flush()

        if (modern) {
            val count = ins.readUnsignedByte()
            val types = IntArray(count) { ins.readUnsignedByte() }
            if (types.isEmpty()) throw IOException("server offered no security types")
            if (!types.contains(1)) {
                throw IOException("server requires authentication (unsupported)")
            }
            outs.writeByte(1)
            outs.flush()
            val result = ins.readInt()
            if (result != 0) throw IOException("security handshake failed: $result")
        } else {
            val type = ins.readInt()
            if (type != 1) throw IOException("security type $type unsupported")
        }

        // ClientInit：shared = 1，多客户端（查看器重连）不踢掉已有会话
        outs.writeByte(1)
        outs.flush()

        val width = ins.readUnsignedShort()
        val height = ins.readUnsignedShort()
        // ServerInit 的 PixelFormat 会被随后的 SetPixelFormat 覆盖，直接跳过
        skipFully(ins, 16)
        val nameLength = ins.readInt()
        if (nameLength < 0 || nameLength > 4096) throw IOException("bad name length $nameLength")
        val nameBytes = ByteArray(nameLength)
        ins.readFully(nameBytes)
        val name = String(nameBytes, Charsets.UTF_8)

        if (width !in 1..MAX_DIMENSION || height !in 1..MAX_DIMENSION) {
            throw IOException("bad framebuffer size ${width}x$height")
        }
        if (width.toLong() * height > MAX_PIXELS) {
            throw IOException("framebuffer too large ${width}x$height")
        }
        framebuffer.resize(width, height)

        // 强制格式：32bpp、24 位深、小端、true colour、R=16 G=8 B=0
        outs.writeByte(MSG_SET_PIXEL_FORMAT)
        outs.writeByte(0)
        outs.writeByte(0)
        outs.writeByte(0)
        outs.writeByte(32)
        outs.writeByte(24)
        outs.writeByte(0)
        outs.writeByte(1)
        outs.writeShort(255)
        outs.writeShort(255)
        outs.writeShort(255)
        outs.writeByte(16)
        outs.writeByte(8)
        outs.writeByte(0)
        outs.writeByte(0)
        outs.writeByte(0)
        outs.writeByte(0)

        // 编码：Raw 打底，CopyRect 省掉滚动时的重复像素
        outs.writeByte(MSG_SET_ENCODINGS)
        outs.writeByte(0)
        outs.writeShort(2)
        outs.writeInt(ENC_RAW)
        outs.writeInt(ENC_COPY_RECT)
        outs.flush()

        sendFbUpdateRequest(incremental = false,
            x = 0, y = 0, width = width, height = height)

        return ProtocolInfo(name)
    }

    private fun readFramebufferUpdate(ins: DataInputStream) {
        ins.readUnsignedByte() // padding
        val rects = ins.readUnsignedShort()
        var needFullUpdate = false
        for (i in 0 until rects) {
            val x = ins.readUnsignedShort()
            val y = ins.readUnsignedShort()
            val w = ins.readUnsignedShort()
            val h = ins.readUnsignedShort()
            when (val encoding = ins.readInt()) {
                ENC_RAW -> {
                    if (w <= 0 || h <= 0) continue
                    if (x.toLong() + w > framebuffer.width || y.toLong() + h > framebuffer.height) {
                        throw IOException("raw rect out of bounds ${x},${y} ${w}x${h}")
                    }
                    val need = w * h * 4
                    if (rawBuffer.size < need) rawBuffer = ByteArray(need)
                    ins.readFully(rawBuffer, 0, need)
                    framebuffer.blitRaw(x, y, w, h, rawBuffer, 0)
                    listener.onUpdated(RfbRect(x, y, w, h))
                }
                ENC_COPY_RECT -> {
                    val srcX = ins.readUnsignedShort()
                    val srcY = ins.readUnsignedShort()
                    framebuffer.copyRect(x, y, w, h, srcX, srcY)
                    listener.onUpdated(RfbRect(x, y, w, h))
                }
                ENC_DESKTOP_SIZE -> {
                    if (w <= 0 || h <= 0 || w > MAX_DIMENSION || h > MAX_DIMENSION) {
                        throw IOException("bad desktop size ${w}x$h")
                    }
                    // M-6：这里也必须受像素总量限制，否则 8192×8192 会直接分配 256MB。
                    if (w.toLong() * h > MAX_PIXELS) {
                        throw IOException("desktop too large ${w}x$h")
                    }
                    framebuffer.resize(w, h)
                    listener.onResized(w, h)
                    needFullUpdate = true
                }
                else -> throw IOException("unsupported encoding $encoding")
            }
        }
        if (needFullUpdate) {
            sendFbUpdateRequest(false, 0, 0, framebuffer.width, framebuffer.height)
        } else {
            sendFbUpdateRequest(true, 0, 0, framebuffer.width, framebuffer.height)
        }
    }

    private fun skipColourMap(ins: DataInputStream) {
        ins.readUnsignedByte() // padding
        ins.readUnsignedShort() // first colour
        val count = ins.readUnsignedShort()
        skipFully(ins, count * 6)
    }

    private fun readCutText(ins: DataInputStream) {
        skipFully(ins, 3)
        val length = ins.readInt()
        if (length < 0 || length > MAX_CUT_TEXT) throw IOException("bad cut text length $length")
        val bytes = ByteArray(length)
        ins.readFully(bytes)
        listener.onClipboard(String(bytes, Charsets.UTF_8))
    }

    /** DataInputStream 没有 skipFully，skipBytes 可能少跳，必须循环。 */
    private fun skipFully(ins: DataInputStream, count: Int) {
        var left = count
        while (left > 0) {
            val n = ins.skipBytes(left)
            if (n <= 0) {
                ins.readByte()
                left--
            } else {
                left -= n
            }
        }
    }

    private fun sendFbUpdateRequest(incremental: Boolean, x: Int, y: Int, width: Int, height: Int) {
        if (width <= 0 || height <= 0) return
        write { o ->
            o.writeByte(MSG_FB_UPDATE_REQUEST)
            o.writeByte(if (incremental) 1 else 0)
            o.writeShort(x)
            o.writeShort(y)
            o.writeShort(width)
            o.writeShort(height)
        }
    }

    private fun write(block: (DataOutputStream) -> Unit) {
        val o = output ?: return
        synchronized(writeLock) {
            try {
                block(o)
                o.flush()
            } catch (e: IOException) {
                closeQuietly()
            }
        }
    }

    /** 把消息排进写线程，绝不在调用线程（通常是主线程）做网络 IO。 */
    private fun writeAsync(block: (DataOutputStream) -> Unit) {
        if (!running) return
        try {
            writer.execute { write(block) }
        } catch (_: RejectedExecutionException) {
            // 连接已停止：直接丢弃输入，不影响 UI
        }
    }

    private fun closeQuietly() {
        runCatching { socket?.close() }
        socket = null
        input = null
        output = null
        // 关闭后不再接受新任务；已排队的任务因 output 为空会直接返回
        runCatching { writer.shutdown() }
    }

    private fun notifyClosed(reason: String?) {
        if (closed.compareAndSet(false, true)) {
            listener.onClosed(reason)
        }
    }
}

/** 帧缓冲里被更新的一块区域（像素坐标）。 */
data class RfbRect(val x: Int, val y: Int, val width: Int, val height: Int)
