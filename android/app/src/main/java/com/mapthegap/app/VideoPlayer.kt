package com.mapthegap.app

import android.content.Context
import android.graphics.Bitmap
import android.media.Image
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import java.nio.ByteBuffer
import java.util.stream.IntStream
import kotlin.math.max

/**
 * MP4'ü cihazın çözücüsüyle açar, kareleri modelden geçirir. Gösterilen görüntü ile kutular hep aynı karedendir.
 * Video gerçek hızında akar: yetişilemeyen kareler çözülür ama işlenmez. Çözücü de yetişemezse video yavaşlar.
 */
class VideoPlayer(private val context: Context, private val uri: Uri, private val engine: RoadEngine, private val listener: Listener) : Thread("video") {
    /** Bütün çağrılar oynatıcının iş parçacığından gelir. */
    interface Listener {
        fun onOpened(durationMs: Long)
        fun onFrame(bitmap: Bitmap, result: FrameResult, fps: Float, positionMs: Long)
        fun onEnded()
        fun onError(message: String)
    }

    private val lock = Object()
    private var paused = false
    private var stopped = false
    private var seekUs = -1L

    private var argb = IntArray(0)
    private val planes = Array(3) { ByteArray(0) }
    private val bitmaps = arrayOfNulls<Bitmap>(3) // biri çizilirken diğerine yazılır
    private var next = 0
    private val fps = FpsMeter()

    fun setPaused(p: Boolean) = synchronized(lock) { paused = p; lock.notifyAll() }
    fun seekTo(ms: Long) = synchronized(lock) { seekUs = ms * 1000; lock.notifyAll() }
    fun release() = synchronized(lock) { stopped = true; lock.notifyAll() }

    override fun run() {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, uri, null)
            val track = (0 until extractor.trackCount).firstOrNull { extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true }
                ?: throw IllegalArgumentException("dosyada görüntü izi yok")
            extractor.selectTrack(track)
            val format = extractor.getTrackFormat(track)
            listener.onOpened(format.long(MediaFormat.KEY_DURATION) / 1000)
            format.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
            codec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)!!)
            codec.configure(format, null, null, 0)
            codec.start()
            engine.resetTemporal()
            play(extractor, codec, format.int(MediaFormat.KEY_ROTATION, 0))
        } catch (e: Exception) {
            android.util.Log.e("MapTheGap", "Video oynatılamadı", e)
            if (!stopped) listener.onError(e.message ?: e.javaClass.simpleName)
        } finally {
            runCatching { codec?.stop() }
            codec?.release()
            extractor.release()
        }
    }

    private fun play(extractor: MediaExtractor, codec: MediaCodec, rotation: Int) {
        val info = MediaCodec.BufferInfo()
        var clock = Long.MIN_VALUE // videonun 0. mikrosaniyesinin System.nanoTime karşılığı (us)
        var target = -1L           // sarma sonrası bu zamana kadarki kareler atlanır
        var inputDone = false
        var ended = false
        while (true) {
            var seek: Long
            synchronized(lock) {
                // Duraklatılmışken bile sarma isteğinin karesi gösterilir
                while (!stopped && seekUs < 0 && target < 0 && (paused || ended)) {
                    clock = Long.MIN_VALUE
                    lock.wait()
                    fps.reset()
                }
                if (stopped) return
                seek = seekUs
                seekUs = -1
            }
            if (seek >= 0) {
                extractor.seekTo(seek, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
                codec.flush()
                engine.resetTemporal()
                inputDone = false
                ended = false
                target = seek
                clock = Long.MIN_VALUE
            }
            if (!inputDone) {
                val i = codec.dequeueInputBuffer(0)
                if (i >= 0) {
                    val n = extractor.readSampleData(codec.getInputBuffer(i)!!, 0)
                    if (n < 0) {
                        codec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        inputDone = true
                    } else {
                        codec.queueInputBuffer(i, 0, n, extractor.sampleTime, 0)
                        extractor.advance()
                    }
                }
            }
            val o = codec.dequeueOutputBuffer(info, 5_000)
            if (o < 0) continue
            val eos = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
            val pts = info.presentationTimeUs
            if (info.size > 0 && pts >= target && !(target < 0 && late(clock, pts))) {
                if (clock == Long.MIN_VALUE || now() - clock - pts > MAX_LAG_US) clock = now() - pts
                waitUntil(clock + pts)
                target = -1
                val format = codec.getOutputFormat(o)
                codec.getOutputImage(o)?.use { process(it, format, rotation, pts / 1000) } ?: throw IllegalStateException("çözücü kareyi vermiyor")
            }
            codec.releaseOutputBuffer(o, false)
            if (eos) {
                ended = true
                target = -1
                listener.onEnded()
            }
        }
    }

    private fun now() = System.nanoTime() / 1000

    /** Gecikmiş ama henüz vazgeçilecek kadar geride değil: atla. Çok gerideyse kare işlenir ve saat ona uydurulur. */
    private fun late(clock: Long, pts: Long) = clock != Long.MIN_VALUE && now() - clock - pts in 20_000..MAX_LAG_US

    private fun waitUntil(us: Long) = synchronized(lock) {
        while (!stopped && seekUs < 0) {
            val ms = (us - now()) / 1000
            if (ms <= 0) break
            lock.wait(ms)
        }
    }

    private fun process(image: Image, format: MediaFormat, rotation: Int, ms: Long) {
        val crop = image.cropRect
        val step = (max(crop.width(), crop.height()) + MAX_EDGE - 1) / MAX_EDGE // 4K: iki pikselden biri
        val w = crop.width() / step
        val h = crop.height() / step
        val turned = rotation % 180 != 0
        val outW = if (turned) h else w
        val outH = if (turned) w else h
        if (argb.size != w * h) argb = IntArray(w * h)
        toArgb(image, format, crop.left, crop.top, w, h, step, rotation)
        val r = engine.infer(argb, outW, outH, useTemporalFilter = true, tsMs = ms)
        var b = bitmaps[next]
        if (b == null || b.width != outW || b.height != outH) b = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        bitmaps[next] = b
        next = (next + 1) % bitmaps.size
        b!!.setPixels(argb, 0, outW, 0, 0, outW, outH)
        listener.onFrame(b, r, fps.tick(), ms)
    }

    /** YUV 4:2:0 -> ARGB; videonun renk standardı ve aralığıyla, dönüş uygulanarak. */
    private fun toArgb(image: Image, format: MediaFormat, left: Int, top: Int, w: Int, h: Int, step: Int, rotation: Int) {
        val p = image.planes
        for (i in 0..2) {
            val b: ByteBuffer = p[i].buffer
            if (planes[i].size < b.remaining()) planes[i] = ByteArray(b.remaining())
            b.get(planes[i], 0, b.remaining())
        }
        val (ys, us, vs) = planes
        val deep = image.format == android.graphics.ImageFormat.YCBCR_P010 // 10 bit: küçük uçlu 16 bit, üst bayt yeter
        val hi = if (deep) 1 else 0
        val yRow = p[0].rowStride; val yPix = p[0].pixelStride
        val uRow = p[1].rowStride; val uPix = p[1].pixelStride
        val vRow = p[2].rowStride; val vPix = p[2].pixelStride

        val standard = format.int(MediaFormat.KEY_COLOR_STANDARD, if (image.height >= 720) MediaFormat.COLOR_STANDARD_BT709 else MediaFormat.COLOR_STANDARD_BT601_PAL)
        val full = format.int(MediaFormat.KEY_COLOR_RANGE, MediaFormat.COLOR_RANGE_LIMITED) == MediaFormat.COLOR_RANGE_FULL
        val (kr, kb) = when (standard) {
            MediaFormat.COLOR_STANDARD_BT709 -> .2126 to .0722
            MediaFormat.COLOR_STANDARD_BT2020 -> .2627 to .0593
            else -> .299 to .114
        }
        val kg = 1 - kr - kb
        val cs = if (full) 1.0 else 255 / 224.0
        fun fix(v: Double) = Math.round(v * 65536).toInt()
        val yMul = fix(if (full) 1.0 else 255 / 219.0)
        val yOff = if (full) 0 else 16
        val rv = fix(2 * (1 - kr) * cs)
        val bu = fix(2 * (1 - kb) * cs)
        val gu = fix(2 * (1 - kb) * kb / kg * cs)
        val gv = fix(2 * (1 - kr) * kr / kg * cs)

        val out = argb
        IntStream.range(0, h).parallel().forEach { y ->
            val sy = top + y * step
            var i: Int
            val inc: Int
            when (rotation) { // çıktı dizisinde bu satırın ilk pikseli ve adımı
                90 -> { i = h - 1 - y; inc = h }
                180 -> { i = w * h - 1 - y * w; inc = -1 }
                270 -> { i = (w - 1) * h + y; inc = -h }
                else -> { i = y * w; inc = 1 }
            }
            for (x in 0 until w) {
                val sx = left + x * step
                val l = ((ys[sy * yRow + sx * yPix + hi].toInt() and 255) - yOff) * yMul + 32768
                val u = (us[sy / 2 * uRow + sx / 2 * uPix + hi].toInt() and 255) - 128
                val v = (vs[sy / 2 * vRow + sx / 2 * vPix + hi].toInt() and 255) - 128
                val r = (l + rv * v shr 16).coerceIn(0, 255)
                val g = (l - gu * u - gv * v shr 16).coerceIn(0, 255)
                val b = (l + bu * u shr 16).coerceIn(0, 255)
                out[i] = (255 shl 24) or (r shl 16) or (g shl 8) or b
                i += inc
            }
        }
    }

    private fun MediaFormat.int(key: String, default: Int) = if (containsKey(key)) getInteger(key) else default
    private fun MediaFormat.long(key: String) = if (containsKey(key)) getLong(key) else 0L

    private companion object {
        const val MAX_LAG_US = 500_000L
        const val MAX_EDGE = 1920
    }
}
