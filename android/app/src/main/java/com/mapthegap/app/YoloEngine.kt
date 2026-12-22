package com.mapthegap.app

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import android.graphics.Bitmap
import org.json.JSONObject
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

/** assets/yolo_config.json */
class YoloConfig(json: String) {
    private val o = JSONObject(json)
    val name: String = o.getString("name")
    val file: String = o.getString("file")
    val netW = o.getInt("width")
    val netH = o.getInt("height")
    val padValue = o.getInt("pad_value")
    val classes = o.getJSONArray("classes").let { a -> List(a.length()) { a.getString(it) } }
    val conf = o.getDouble("conf").toFloat()
    val iou = o.getDouble("nms_iou").toFloat()
    val threads = o.getInt("threads")
}

/**
 * Ultralytics YOLO tespit modeli: girdi [1,3,H,W] RGB 0-1 (letterbox, dolgu 114), çıktı [1, 4 + sınıf, N] (cx, cy, w, h ağ pikselinde + olasılıklar).
 * Levha, şerit, maske ve bayrak üretmez. Yol kalitesi modelin çıktısı değildir; [quality] ile kutulardan hesaplanır.
 */
class YoloEngine(val config: YoloConfig, model: ByteArray, xnnpack: Boolean? = null) : RoadEngine {
    private val env = OrtEnvironment.getEnvironment()
    private val verified = VerifiedSession(env, model, config.threads, config.netW, config.netH, xnnpack) { _, a, b ->
        val boxes = a.size / (4 + config.classes.size) * 4 // ilk dört satır piksel, kalanı olasılık
        a.size == b.size && RoadNetEngine.sameOutput(a.copyOf(boxes), b.copyOf(boxes), .1f) &&
            RoadNetEngine.sameOutput(a.copyOfRange(boxes, a.size), b.copyOfRange(boxes, b.size), 1e-3f)
    }
    private val session = verified.session
    override var backend = verified.backend
    val xnnpackVerdict get() = verified.verdict
    override val hiddenSigns get() = emptySet<String>()
    private val pre = Preprocessor(config.netW, config.netH, config.padValue)
    private val input = ByteBuffer.allocateDirect(3 * config.netW * config.netH * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
    private var pixels = IntArray(0)

    override fun resetTemporal() = Unit

    @Synchronized
    override fun infer(bitmap: Bitmap, useTemporalFilter: Boolean, tsMs: Long): FrameResult {
        val w = bitmap.width
        val h = bitmap.height
        if (pixels.size < w * h) pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        return infer(pixels, w, h, useTemporalFilter, tsMs)
    }

    @Synchronized
    override fun infer(argb: IntArray, w: Int, h: Int, useTemporalFilter: Boolean, tsMs: Long): FrameResult {
        val t0 = System.nanoTime()
        val lb = Letterbox(w, h, config.netW, config.netH)
        pre.toTensor(pre.letterbox(argb, w, h, lb), input)
        val damages = detect(input).map { d ->
            fun x(v: Float) = lb.srcX(v.toDouble()).coerceIn(0.0, w.toDouble()).toFloat()
            fun y(v: Float) = lb.srcY(v.toDouble()).coerceIn(0.0, h.toDouble()).toFloat()
            Damage(config.classes[d.cls], d.conf, floatArrayOf(x(d.box[0]), y(d.box[1]), x(d.box[2]), y(d.box[3])), inEgoLane = false)
        }
        val noMask = Masks(1, 1, BooleanArray(1), FloatArray(1), floatArrayOf(0f, 0f, w.toFloat(), h.toFloat()))
        return FrameResult(w, h, damages, emptyList(), null, quality(damages, w, h), emptyMap(), emptyMap(), noMask, detector = config.name).also {
            it.still = !useTemporalFilter
            it.latencyMs = (System.nanoTime() - t0) / 1e6f
        }
    }

    /** Letterbox uygulanmış hazır girdi [1,3,H,W]; kutular ağ pikselinde. */
    fun detect(input: FloatBuffer): List<Candidate> {
        val out = OnnxTensor.createTensor(env, input.rewind() as FloatBuffer, longArrayOf(1, 3, config.netH.toLong(), config.netW.toLong())).use { x ->
            session.run(mapOf(verified.inputName to x)).use { it.floats(session.outputNames.first()) }
        }
        return select(out, config.classes.size, config.conf, config.iou)
    }

    override fun close() = session.close()

    companion object {
        private const val MAX_DET = 300

        /** Eşik ve sınıf bazlı NMS (ultralytics predict ile aynı kural). Kutular ağ pikselinde x0, y0, x1, y1. */
        fun select(out: FloatArray, classes: Int, conf: Float, iou: Float): List<Candidate> {
            val n = out.size / (4 + classes)
            val found = ArrayList<Candidate>()
            for (i in 0 until n) {
                var best = 0
                for (c in 1 until classes) if (out[(4 + c) * n + i] > out[(4 + best) * n + i]) best = c
                val p = out[(4 + best) * n + i]
                if (p <= conf) continue
                val w = out[2 * n + i] / 2
                val h = out[3 * n + i] / 2
                found.add(Candidate(floatArrayOf(out[i] - w, out[n + i] - h, out[i] + w, out[n + i] + h), p, best))
            }
            val keep = ArrayList<Candidate>()
            for (d in found.sortedByDescending { it.conf }) if (keep.none { it.cls == d.cls && overlap(it.box, d.box) > iou }) keep.add(d)
            return keep.take(MAX_DET)
        }

        private fun overlap(a: FloatArray, b: FloatArray): Float {
            val inter = max(min(a[2], b[2]) - max(a[0], b[0]), 0f) * max(min(a[3], b[3]) - max(a[1], b[1]), 0f)
            return inter / max((a[2] - a[0]) * (a[3] - a[1]) + (b[2] - b[0]) * (b[3] - b[1]) - inter, 1e-9f)
        }

        private val WEIGHT = mapOf("pothole" to 1.0, "crack" to 0.5) // kasis ve rögar hasar değildir

        /**
         * Kutulardan 0-1 yol kalitesi: exp(-toplam ağırlık * (0.15 + 3 * görüntüdeki alan payı)); hasar yoksa 1.
         * RDD2022 eğitim etiketlerini üreten datasets.rdd_quality ile aynı formül; birleşik çatlağın ağırlığı iki çatlak sınıfının ortasıdır.
         */
        fun quality(damages: List<Damage>, w: Int, h: Int): Float = exp(-damages.sumOf { d ->
            (WEIGHT[d.cls] ?: 0.0) * (0.15 + 3.0 * (d.box[2] - d.box[0]) * (d.box[3] - d.box[1]) / (w.toDouble() * h))
        }).toFloat()
    }
}
