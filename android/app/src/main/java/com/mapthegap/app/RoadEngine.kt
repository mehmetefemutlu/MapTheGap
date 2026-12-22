package com.mapthegap.app

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtException
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import java.nio.FloatBuffer

/** Ekranların gördüğü model. Tek örnek bütün modlarda paylaşılır; çağrılar sıraya girer. */
interface RoadEngine : AutoCloseable {
    /** Modelin nerede çalıştığı ve nedeni (günlük için). */
    val backend: String

    /** Ekranda gösterilmeyen levha sınıfları. */
    val hiddenSigns: Set<String>

    fun resetTemporal()
    fun infer(bitmap: Bitmap, useTemporalFilter: Boolean, tsMs: Long = System.nanoTime() / 1_000_000): FrameResult
    fun infer(argb: IntArray, w: Int, h: Int, useTemporalFilter: Boolean, tsMs: Long): FrameResult

    companion object {
        /** Derlenen çeşidin modeli. XNNPACK karşılaştırması uygulama ve telefon yazılımı sürümü başına bir kez yapılır; sonucu saklanır. */
        fun create(context: Context): RoadEngine {
            fun read(name: String) = context.assets.open(name).use { it.readBytes() }
            val prefs = context.getSharedPreferences("motor", Context.MODE_PRIVATE)
            val key = "${BuildConfig.VERSION_NAME}|${Build.FINGERPRINT}"
            val fresh = prefs.getString("anahtar", null) != key
            fun known(name: String) = if (!fresh && prefs.contains(name)) prefs.getBoolean(name, false) else null
            fun keep(name: String, verdict: Boolean?) = verdict?.let { prefs.edit().putString("anahtar", key).putBoolean(name, it).apply() }
            val note = if (fresh) ", bu açılışta karşılaştırıldı" else ", kayıtlı karar"
            fun yolo(): YoloEngine {
                val config = YoloConfig(read("yolo_config.json").decodeToString())
                return YoloEngine(config, read(config.file), known("xnnpack_yolo")).also { keep("xnnpack_yolo", it.xnnpackVerdict) }
            }
            if (BuildConfig.FLAVOR == "yolo") return yolo().also { it.backend += note }
            val damage = if (BuildConfig.FLAVOR == "fusion") yolo() else null
            return RoadNetEngine(read("inference_config.json").decodeToString(), read("best.onnx"), read("best_sign.onnx"), known("xnnpack"), damage).also {
                keep("xnnpack", it.xnnpackVerdict)
                if (damage != null) it.backend += " + ${damage.config.name} ${damage.backend}"
                it.backend += note
            }
        }
    }
}

internal fun OrtSession.Result.tensor(name: String) = get(name).get() as OnnxTensor
internal fun OrtSession.Result.floats(name: String): FloatArray = tensor(name).floatBuffer.let { b -> FloatArray(b.remaining()).also(b::get) }

internal fun openSession(env: OrtEnvironment, model: ByteArray, threads: Int, xnnpack: Boolean = false): OrtSession = OrtSession.SessionOptions().use {
    it.setIntraOpNumThreads(threads)
    if (xnnpack) {
        it.addConfigEntry("session.intra_op.allow_spinning", "0") // XNNPACK'in kendi havuzuyla çekirdek yarışına girmesin
        it.addXnnpack(mapOf("intra_op_num_threads" to threads.toString()))
    }
    it.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
    env.createSession(model, it)
}

/**
 * XNNPACK yalnız kitaplıkta varsa ve sabit bir girdide CPU ile aynı sonucu veriyorsa kullanılır; her aksilikte CPU kalır.
 * known: null = karşılaştır, true = daha önce doğrulandı, false = CPU. same(çıktı adı, CPU, XNNPACK).
 */
internal class VerifiedSession(
    env: OrtEnvironment, model: ByteArray, threads: Int, private val w: Int, private val h: Int, known: Boolean?, private val same: (String, FloatArray, FloatArray) -> Boolean,
) {
    var backend = "CPU"
        private set

    /** Karşılaştırma bu açılışta yapıldıysa sonucu; yapılmadıysa veya beklenmedik bir hatayla kesildiyse null. */
    var verdict: Boolean? = null
        private set
    val session = open(env, model, threads, known)
    val inputName: String = session.inputNames.first()

    private fun open(env: OrtEnvironment, model: ByteArray, threads: Int, known: Boolean?): OrtSession {
        if (known == true) try {
            return openSession(env, model, threads, xnnpack = true).also { backend = "XNNPACK" }
        } catch (t: Throwable) {
            backend = "CPU (XNNPACK açılamadı: ${t.message})"
        }
        val cpu = openSession(env, model, threads)
        if (known != null) return cpu
        var xnn: OrtSession? = null
        try {
            xnn = openSession(env, model, threads, xnnpack = true)
            val a = probe(env, cpu)
            val b = probe(env, xnn)
            val off = a.keys.filterNot { k -> same(k, a.getValue(k), b.getValue(k)) }
            verdict = off.isEmpty()
            if (off.isEmpty()) {
                backend = "XNNPACK"
                cpu.close()
                return xnn
            }
            backend = "CPU (XNNPACK farklı sonuç verdi: $off)"
        } catch (t: Throwable) { // kitaplıkta yoksa OrtException, eski yerel kitaplıkta LinkageError
            if (t is OrtException) verdict = false
            backend = "CPU (XNNPACK açılamadı: ${t.message})"
        }
        xnn?.close()
        return cpu
    }

    private fun probe(env: OrtEnvironment, s: OrtSession): Map<String, FloatArray> {
        val n = w * h
        val x = FloatBuffer.allocate(3 * n)
        for (c in 0..2) for (i in 0 until n) x.put((i % w * (7 + c) + i / w * (13 - 5 * c)) % 256 / 255f)
        x.rewind()
        return OnnxTensor.createTensor(env, x, longArrayOf(1, 3, h.toLong(), w.toLong())).use { t ->
            s.run(mapOf(s.inputNames.first() to t)).use { out -> s.outputNames.associateWith { out.floats(it) } }
        }
    }
}
