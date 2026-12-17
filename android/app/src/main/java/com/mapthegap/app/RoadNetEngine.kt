package com.mapthegap.app

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import android.graphics.Bitmap
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.abs

/**
 * Model ve kurallar. Tek örnek bütün modlarda paylaşılır; çağrılar sıraya girer.
 * xnnpack: null = CPU ile karşılaştırıp karar ver, true = daha önce doğrulandı, false = CPU.
 * damageModel: verilirse hasar kutuları ondan gelir; şerit, levha, çatlak maskesi, bayrak ve yol kalitesi bu modelde kalır.
 * Bu nesneyle birlikte kapanır.
 */
class RoadNetEngine(config: String, mainModel: ByteArray, signModel: ByteArray, xnnpack: Boolean? = null, private val damageModel: YoloEngine? = null) : RoadEngine {
    val contract = Contract(config)

    init {
        damageModel?.config?.run { require(netW == contract.netW && netH == contract.netH && padValue == contract.padValue) { "iki modelin girdisi farklı" } } // girdi ortak
    }

    private val env = OrtEnvironment.getEnvironment()

    private val mainSession = VerifiedSession(env, mainModel, contract.threads, contract.netW, contract.netH, xnnpack) { k, a, b -> sameOutput(a, b, if (k == "boxes") 1e-2f else 1e-4f) }
    private val main = mainSession.session
    override var backend = mainSession.backend
    val xnnpackVerdict get() = mainSession.verdict
    override val hiddenSigns get() = contract.hiddenSigns
    private val sign = openSession(env, signModel, contract.threads)
    private val pre = Preprocessor(contract.netW, contract.netH, contract.padValue)
    private val post = PostProcessor(contract)
    private val filter = SignFilter()
    private val input = ByteBuffer.allocateDirect(3 * contract.netW * contract.netH * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
    private var pixels = IntArray(0)
    private var lastLatencyMs = 0f

    /** Mod değişince veya videoda sarınca: eski karelerin levhaları yeni akışı etkilemesin. */
    @Synchronized
    override fun resetTemporal() = filter.reset()

    /** useTemporalFilter = false: tek kare (fotoğraf); eşikleri geçen her levha gösterilir. tsMs: karenin akıştaki zamanı. */
    @Synchronized
    override fun infer(bitmap: Bitmap, useTemporalFilter: Boolean, tsMs: Long): FrameResult {
        val w = bitmap.width
        val h = bitmap.height
        if (pixels.size < w * h) pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        return infer(pixels, w, h, useTemporalFilter, tsMs)
    }

    /** Android sınıfı gerektirmeyen yol (JVM testleri bunu çalıştırır). argb: satır sırasıyla w*h piksel. */
    @Synchronized
    override fun infer(argb: IntArray, w: Int, h: Int, useTemporalFilter: Boolean, tsMs: Long): FrameResult {
        val t0 = System.nanoTime()
        val lb = Letterbox(w, h, contract.netW, contract.netH)
        pre.toTensor(pre.letterbox(argb, w, h, lb), input)
        val external = damageModel?.run { ExternalDamages(config.name, config.classes, detect(input)) }
        val result = OnnxTensor.createTensor(env, input.rewind() as FloatBuffer, longArrayOf(1, 3, contract.netH.toLong(), contract.netW.toLong())).use { x ->
            main.run(mapOf("image" to x)).use { out ->
                val selected = post.select(out.floats("boxes"), out.floats("scores"))
                val boxes = selected.filter(post::isSign)
                val shape = out.tensor("seg").info.shape
                post.build(selected, if (boxes.isEmpty()) emptyList() else classify(out.tensor("sign_feat"), boxes), out.floats("seg"),
                    shape[3].toInt(), shape[2].toInt(), out.floats("quality")[0], out.floats("flags"), lb, external)
            }
        }
        if (useTemporalFilter) filter.apply(tsMs, result.signs, lastLatencyMs) else result.signs.forEach { it.stable = true }
        result.still = !useTemporalFilter
        result.latencyMs = (System.nanoTime() - t0) / 1e6f
        lastLatencyMs = result.latencyMs
        return result
    }

    private fun classify(feat: OnnxTensor, boxes: List<Candidate>): List<FloatArray> {
        val flat = FloatArray(boxes.size * 4) { boxes[it / 4].box[it % 4] }
        return OnnxTensor.createTensor(env, FloatBuffer.wrap(flat), longArrayOf(boxes.size.toLong(), 4)).use { b ->
            sign.run(mapOf("sign_feat" to feat, "boxes" to b)).use { out ->
                val p = out.floats("probs")
                val n = contract.signClasses.size
                List(boxes.size) { p.copyOfRange(it * n, (it + 1) * n) }
            }
        }
    }

    override fun close() {
        main.close()
        sign.close()
        damageModel?.close()
    }

    companion object {
        /** Sayı olmayan (NaN) değer de fark sayılır. */
        fun sameOutput(a: FloatArray, b: FloatArray, tolerance: Float) = a.size == b.size && a.indices.all { abs(a[it] - b[it]) <= tolerance }
    }
}
