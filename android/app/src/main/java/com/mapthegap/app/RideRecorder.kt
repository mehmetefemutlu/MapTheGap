package com.mapthegap.app

import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedWriter
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TreeMap

/**
 * Sürüş kaydı (.jsonl), satır türleri: "frame" (infer_video.py alanları + darbe ve konum), "impact" (darbe olayı), "summary" (son satır).
 * epoch_ms UTC'dir; kutu koordinatları (xyxy) img_wh boyutundaki karenin pikselleridir. Görüntü kaydedilmez.
 * Dosya uygulamanın kendi klasöründedir.
 */
class RideRecorder(dir: File) {
    val file = File(dir.apply { mkdirs() }, "surus_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.jsonl")
    private val out: BufferedWriter = file.bufferedWriter()
    private val start = System.nanoTime()
    private var frames = 0
    private var qualitySum = 0.0
    private var latencySum = 0.0
    private var impacts = 0
    private var maxPeak = 0f
    private var lastImpactMs = -IMPACT_GAP_MS
    private val flagFrames = TreeMap<String, Int>()
    private val damageBoxes = TreeMap<String, Int>()
    private val signFrames = TreeMap<String, Int>()
    private var closed = false

    @Synchronized
    fun add(r: FrameResult, peakG: Float, at: GpsFix?) {
        if (closed) return
        val ts = (System.nanoTime() - start) / 1_000_000
        val epoch = System.currentTimeMillis()
        val line = r.toJson().put("type", "frame").put("frame", frames).put("ts_ms", ts).put("epoch_ms", epoch).put("impact_g", num(peakG)).put("gps", gps(at))
        write(line)
        if (peakG >= IMPACT_G && ts - lastImpactMs >= IMPACT_GAP_MS) {
            lastImpactMs = ts
            impacts++
            write(JSONObject().put("type", "impact").put("ts_ms", ts).put("epoch_ms", epoch).put("frame", frames).put("impact_g", num(peakG)).put("quality_score", num(r.quality)).put("gps", gps(at)))
            out.flush()
        }
        frames++
        qualitySum += r.quality
        latencySum += r.latencyMs
        maxPeak = maxOf(maxPeak, peakG)
        r.flags.forEach { (k, v) -> if (v) flagFrames.merge(k, 1, Int::plus) }
        r.damages.forEach { damageBoxes.merge(it.cls, 1, Int::plus) }
        r.signs.filter { it.stable }.map { it.cls }.distinct().forEach { signFrames.merge(it, 1, Int::plus) }
        if (frames % 10 == 0) out.flush() // uygulama öldürülürse en çok birkaç kare kaybolur
    }

    @Synchronized
    fun close() {
        if (closed) return
        closed = true
        write(JSONObject().put("type", "summary").put("app_version", BuildConfig.VERSION_NAME).put("frames", frames).put("duration_ms", (System.nanoTime() - start) / 1_000_000)
            .put("quality_mean", if (frames > 0) num(qualitySum / frames) else JSONObject.NULL).put("lat_ms_mean", if (frames > 0) num(latencySum / frames) else JSONObject.NULL)
            .put("impacts", impacts).put("impact_threshold_g", num(IMPACT_G)).put("impact_max_g", num(maxPeak))
            .put("flag_frames", JSONObject(flagFrames as Map<*, *>)).put("damage_boxes", JSONObject(damageBoxes as Map<*, *>)).put("stable_sign_frames", JSONObject(signFrames as Map<*, *>)))
        out.close()
    }

    private fun write(o: JSONObject) {
        out.write(o.toString())
        out.newLine()
    }

    private fun gps(l: GpsFix?): Any = if (l == null) JSONObject.NULL else JSONObject()
        .put("lat", l.lat).put("lon", l.lon).put("acc_m", num(l.accM)).put("speed_kmh", l.speedKmh?.let { num(it) } ?: JSONObject.NULL)
        .put("bearing", l.bearing?.let { num(it) } ?: JSONObject.NULL)

    private companion object {
        const val IMPACT_G = 0.4f // sahada kalibre edilmedi
        const val IMPACT_GAP_MS = 500L
    }
}

/** float -> double dönüşümünde oluşan 0.41999998 gibi kuyrukları atar. */
private fun num(v: Number) = Math.round(v.toDouble() * 1e4) / 1e4

private fun FloatArray.toJson() = JSONArray().also { a -> forEach { v -> a.put(Math.round(v * 10.0) / 10.0) } }

fun FrameResult.toJson(): JSONObject = JSONObject()
    .put("lat_ms", num(latencyMs))
    .apply { detector?.let { put("model", it) } } // bu durumda quality_score kutulardan hesaplanmıştır
    .apply { damageModel?.let { put("damage_model", it) } } // yalnız "boxes" bu modelden gelir
    .put("img_wh", JSONArray().put(width).put(height))
    .put("boxes", JSONArray().also { a -> damages.forEach { d -> a.put(JSONObject().put("cls", d.cls).put("conf", num(d.conf)).put("xyxy", d.box.toJson()).put("in_ego_lane", d.inEgoLane)) } })
    .put("signs", JSONArray().also { a ->
        signs.forEach { s -> a.put(JSONObject().put("cls", s.cls).put("group", s.group).put("conf", num(s.conf)).put("det_conf", num(s.detConf)).put("sign_prob", num(s.prob)).put("xyxy", s.box.toJson()).put("stable", s.stable)) }
    })
    .put("ego_crack_ratio", egoCrackRatio?.let { num(it) } ?: JSONObject.NULL)
    .put("quality_score", num(quality))
    .put("display_quality_score", displayQualityScore)
    .put("flags", JSONObject(flags as Map<*, *>))
    .put("flag_probs", JSONObject(flagProbs.mapValues { num(it.value) } as Map<*, *>))
