package com.mapthegap.app

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.stream.IntStream
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/** Kaynağı ağ girişine oranı bozmadan ortalar. Yuvarlama Python'daki gibi yarımı çifte yuvarlar (rint). */
class Letterbox(val srcW: Int, val srcH: Int, netW: Int, netH: Int) {
    val scale = min(netW.toDouble() / srcW, netH.toDouble() / srcH)
    val padX = (netW - srcW * scale) / 2
    val padY = (netH - srcH * scale) / 2
    val outW = Math.rint(srcW * scale).toInt()
    val outH = Math.rint(srcH * scale).toInt()
    val left = Math.rint(padX).toInt()
    val top = Math.rint(padY).toInt()

    fun srcX(x: Double) = (x - padX) / scale
    fun srcY(y: Double) = (y - padY) / scale
}

/**
 * Eğitim ve Python çıkarımındaki Pillow BILINEAR küçültmesinin bayt bayt aynısı: küçültmede tüm kaynak pikselleri
 * tartan üçgen süzgeç, 22 bit sabit nokta, önce yatay sonra dikey geçiş. Android'in hazır ölçeklemesi farklı piksel üretir.
 * İstisna: Pillow 13, boyu eninin iki katından uzun görüntülerde önce dikey geçiyor; orada pikseller en çok 1/255 ayrılır.
 */
class Preprocessor(private val netW: Int, private val netH: Int, private val padValue: Int) {
    private class Kernel(val size: Int, val start: IntArray, val count: IntArray, val weights: IntArray)

    private val unit = FloatArray(256) { it / 255f }
    private var key = 0L
    private var horizontal: Kernel? = null
    private var vertical: Kernel? = null
    private var temp = IntArray(0)
    private val canvas = IntArray(netW * netH)
    private val chw = FloatArray(3 * netW * netH)

    private fun kernel(inSize: Int, outSize: Int): Kernel {
        val scale = inSize.toDouble() / outSize
        val support = max(scale, 1.0)
        val size = ceil(support).toInt() * 2 + 1
        val start = IntArray(outSize)
        val count = IntArray(outSize)
        val weights = IntArray(outSize * size)
        val w = DoubleArray(size)
        for (i in 0 until outSize) {
            val center = (i + 0.5) * scale
            val lo = max((center - support + 0.5).toInt(), 0)
            val n = min((center + support + 0.5).toInt(), inSize) - lo
            var sum = 0.0
            for (k in 0 until n) {
                w[k] = max(0.0, 1.0 - abs((k + lo - center + 0.5) * (1.0 / support)))
                sum += w[k]
            }
            for (k in 0 until n) weights[i * size + k] = (0.5 + (if (sum != 0.0) w[k] / sum else w[k]) * (1 shl BITS)).toInt()
            start[i] = lo
            count[i] = n
        }
        return Kernel(size, start, count, weights)
    }

    /** pixels: 0xAARRGGBB satır sırasıyla. Dönüş: dolgulu tuval (0xRRGGBB, netW x netH); bir sonraki çağrıda üzerine yazılır. */
    fun letterbox(pixels: IntArray, w: Int, h: Int, lb: Letterbox): IntArray {
        val k = w.toLong() shl 32 or h.toLong()
        if (k != key) {
            horizontal = if (lb.outW != w) kernel(w, lb.outW) else null
            vertical = if (lb.outH != h) kernel(h, lb.outH) else null
            key = k
        }
        var src = pixels
        val hk = horizontal
        if (hk != null) {
            if (temp.size < lb.outW * h) temp = IntArray(lb.outW * h)
            val dst = temp
            rows(h) { y ->
                val row = y * w
                for (x in 0 until lb.outW) {
                    var r = HALF; var g = HALF; var b = HALF
                    val s = row + hk.start[x]
                    val c = x * hk.size
                    for (i in 0 until hk.count[x]) {
                        val p = pixels[s + i]
                        val a = hk.weights[c + i]
                        r += (p shr 16 and 255) * a; g += (p shr 8 and 255) * a; b += (p and 255) * a
                    }
                    dst[y * lb.outW + x] = (r ushr BITS shl 16) or (g ushr BITS shl 8) or (b ushr BITS)
                }
            }
            src = dst
        }
        canvas.fill(padValue * 0x010101)
        val vk = vertical
        rows(lb.outH) { y ->
            val out = (y + lb.top) * netW + lb.left
            for (x in 0 until lb.outW) {
                if (vk == null) {
                    canvas[out + x] = src[y * lb.outW + x] and 0xFFFFFF
                } else {
                    var r = HALF; var g = HALF; var b = HALF
                    var s = vk.start[y] * lb.outW + x
                    val c = y * vk.size
                    for (i in 0 until vk.count[y]) {
                        val p = src[s]
                        val a = vk.weights[c + i]
                        r += (p shr 16 and 255) * a; g += (p shr 8 and 255) * a; b += (p and 255) * a
                        s += lb.outW
                    }
                    canvas[out + x] = (r ushr BITS shl 16) or (g ushr BITS shl 8) or (b ushr BITS)
                }
            }
        }
        return canvas
    }

    /** Tuvali NCHW, RGB, 0-1 olarak yazar. Yerel belleğe tek tek put() orta sınıf telefonda 100 ms sürüyor: dizide hazırlanıp topluca kopyalanır. */
    fun toTensor(rgb: IntArray, out: FloatBuffer) {
        val n = netW * netH
        for (i in 0 until n) {
            val p = rgb[i]
            chw[i] = unit[p shr 16 and 255]
            chw[n + i] = unit[p shr 8 and 255]
            chw[2 * n + i] = unit[p and 255]
        }
        out.rewind()
        out.put(chw)
    }

    private inline fun rows(n: Int, crossinline body: (Int) -> Unit) {
        val chunk = 32
        IntStream.range(0, (n + chunk - 1) / chunk).parallel().forEach { c -> for (y in c * chunk until min(n, (c + 1) * chunk)) body(y) }
    }

    private companion object {
        const val BITS = 22
        const val HALF = 1 shl (BITS - 1)
    }
}

/** Kameranın RGBA baytlarını (satır sonu dolgusu olabilir) 0xAARRGGBB piksellere çevirir. */
fun rgbaToArgb(rgba: ByteBuffer, rowStride: Int, w: Int, h: Int, out: IntArray) {
    val ints = rgba.duplicate().order(ByteOrder.LITTLE_ENDIAN).apply { rewind() }.asIntBuffer()
    for (y in 0 until h) {
        ints.position(y * (rowStride / 4))
        ints.get(out, y * w, w)
    }
    for (i in 0 until w * h) { // okunan: 0xAABBGGRR
        val p = out[i]
        out[i] = p and 0xFF00FF00.toInt() or (p and 255 shl 16) or (p shr 16 and 255)
    }
}
