// gui/vnc/RfbFramebuffer.kt
package com.UIN.Tool.gui.vnc

/**
 * 远端帧缓冲。
 *
 * 内部是行优先的 ARGB_8888 [IntArray]（0xFFRRGGBB），写入方是 RFB 读线程，
 * 读取方是渲染线程；所有读写都必须持有 [lock]。
 *
 * 8.0.0 的客户端只和服务端自己起的 x11vnc 说话，像素格式在握手后由我们
 * 强制指定：32bpp / 24 位深 / 小端 / true colour / R=16 G=8 B=0。
 * 因此这里按固定布局解码，不做通用位域转换。
 */
class RfbFramebuffer {

    val lock = Any()

    var width: Int = 0
        private set

    var height: Int = 0
        private set

    /** 仅在持有 [lock] 时可直接读 */
    var pixels: IntArray = IntArray(0)
        private set

    /**
     * 调整尺寸。返回 true 表示尺寸确实变了（调用方需要重建 Bitmap）。
     * 新缓冲区用黑色填充。
     */
    fun resize(w: Int, h: Int): Boolean {
        if (w <= 0 || h <= 0) return false
        synchronized(lock) {
            if (w == width && h == height) return false
            width = w
            height = h
            pixels = IntArray(w * h) { 0xFF000000.toInt() }
            return true
        }
    }

    /**
     * 写入一块原始像素。
     * @param src 小端 32bpp：B,G,R,0 四字节一组
     * @param srcOffset 起始字节
     */
    fun blitRaw(x: Int, y: Int, w: Int, h: Int, src: ByteArray, srcOffset: Int) {
        synchronized(lock) {
            if (width <= 0 || height <= 0) return
            val x0 = x.coerceAtLeast(0)
            val y0 = y.coerceAtLeast(0)
            val x1 = (x + w).coerceAtMost(width)
            val y1 = (y + h).coerceAtMost(height)
            if (x1 <= x0 || y1 <= y0) return

            val dst = pixels
            var sp = srcOffset
            // 跳过被裁掉的行/列
            sp += (y0 - y) * w * 4
            for (row in y0 until y1) {
                var dp = row * width + x0
                var p = sp + (x0 - x) * 4
                val end = dp + (x1 - x0)
                while (dp < end) {
                    val b = src[p].toInt() and 0xFF
                    val g = src[p + 1].toInt() and 0xFF
                    val r = src[p + 2].toInt() and 0xFF
                    dst[dp] = 0xFF000000.toInt() or (r shl 16) or (g shl 8) or b
                    dp++
                    p += 4
                }
                sp += w * 4
            }
        }
    }

    /**
     * CopyRect：把源矩形整块搬到目标矩形（同一帧缓冲内，允许重叠）。
     */
    fun copyRect(dstX: Int, dstY: Int, w: Int, h: Int, srcX: Int, srcY: Int) {
        synchronized(lock) {
            if (width <= 0 || height <= 0) return
            if (w <= 0 || h <= 0) return
            if (srcX < 0 || srcY < 0) return
            if (srcX + w > width || srcY + h > height) return
            if (dstX < 0 || dstY < 0) return
            if (dstX + w > width || dstY + h > height) return
            if (srcX == dstX && srcY == dstY) return

            val px = pixels
            // 垂直重叠且目标在源下方时，必须从后往前搬，否则会覆盖还没读的数据
            val bottomUp = dstY > srcY
            val rows = if (bottomUp) (h - 1 downTo 0) else (0 until h)
            for (i in rows) {
                val srcRow = (srcY + i) * width + srcX
                val dstRow = (dstY + i) * width + dstX
                System.arraycopy(px, srcRow, px, dstRow, w)
            }
        }
    }

    /** 整屏填充黑色（重连/全量刷新前用）。 */
    fun clear() {
        synchronized(lock) {
            java.util.Arrays.fill(pixels, 0xFF000000.toInt())
        }
    }
}
