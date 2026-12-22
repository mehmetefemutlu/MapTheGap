package com.mapthegap.app

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.math.abs

/** 0.2 ile gelen, Python karşılığı olmayan uygulama kuralları. */
class RulesTest {
    @get:Rule val folder = TemporaryFolder()

    private fun damage(cls: String, ego: Boolean = true) = Damage(cls, .5f, floatArrayOf(1f, 2f, 3f, 4f), ego)

    private fun frame(quality: Float, damages: List<Damage> = emptyList(), severe: Boolean = false, egoCells: Int = 50) = FrameResult(
        1280, 720, damages, emptyList(), null, quality, mapOf("has_severe_damage" to severe), mapOf("has_severe_damage" to if (severe) .9f else .1f),
        Masks(10, 10, BooleanArray(100) { it < egoCells }, FloatArray(100), floatArrayOf(0f, 0f, 1280f, 720f)),
    )

    @Test fun displayScoreSubtractsDamageInOwnLane() {
        fun score(q: Float, severe: Boolean, vararg d: Damage) = frame(q, d.toList(), severe).displayQualityScore
        val potholes = arrayOf(damage("pothole"), damage("pothole"))
        assertEquals(40, score(.70f, false, *potholes))
        assertEquals(Level.CRITICAL, Level.of(score(.70f, false, *potholes)))
        assertEquals(.70f, frame(.70f, potholes.toList()).quality, 0f) // ham skor değişmez
        assertEquals(60, score(.70f, false, damage("alligator_crack"), damage("linear_crack")))
        assertEquals("YOLO çatlağı 5", 79, score(.89f, false, damage("crack"), damage("crack")))
        assertEquals("şerit dışı çatlak düşürmez", 89, score(.89f, false, damage("crack", ego = false)))
        assertEquals("şerit dışı düşürmez", 70, score(.70f, false, damage("pothole", ego = false)))
        assertEquals("ceza en çok 45", 55, score(1f, false, *Array(6) { damage("pothole") }))
        assertEquals("ağır hasar tavanı", 50, score(.95f, true))
        assertEquals("tavan cezadan sonra", 30, score(.60f, true, *potholes))
        assertEquals(0, score(.20f, false, *potholes))
    }

    @Test fun levelBoundaries() {
        assertEquals(listOf(Level.GOOD, Level.FAIR, Level.FAIR, Level.CRITICAL), listOf(88, 87, 68, 67).map(Level::of))
    }

    @Test fun signWindowFollowsLatency() {
        assertEquals(listOf(300L, 300L, 1120L, 2240L, 2500L), listOf(0f, 100f, 400f, 800f, 4000f).map(SignFilter::windowMs))
        fun run(latency: Float, vararg ts: Long): List<Boolean> {
            val f = SignFilter()
            return ts.map { t -> Sign("sign_stop", "g", .9f, .9f, FloatArray(4)).also { f.apply(t, listOf(it), latency) }.stable }
        }
        assertEquals("2,5 FPS", listOf(false, true, true), run(400f, 0, 400, 800))
        assertEquals("1,6 FPS, aradaki iki karede kaçırılmış", listOf(false, true), run(640f, 0, 1790))
        assertEquals("hızlı telefonda 400 ms uzak sayılır", listOf(false, false), run(60f, 0, 400))
    }

    @Test fun crackDrawingRules() {
        val c = Contract(File("src/roadnet/assets/inference_config.json").readText())
        val w = 160
        val h = 96
        val seg = FloatArray(6 * w * h)
        fun set(cls: Int, x: Int, y: Int, v: Float) { seg[cls * w * h + y * w + x] = v }
        for (y in 40 until 60) for (x in 0 until 40) set(c.segEgo, x, y, .9f)
        set(c.segCrack, 10, 55, .9f)
        for (y in listOf(47, 48)) for ((k, v) in listOf(.44f, .46f, .54f, .56f).withIndex()) { // 48: alt yarının ilk satırı
            set(c.segCrack, 20 + k, y, v)  // şeritte
            set(c.segCrack, 120 + k, y, v) // şerit dışında
        }
        val r = PostProcessor(c).build(emptyList(), emptyList(), seg, w, h, .9f, FloatArray(3), Letterbox(640, 384, 640, 384))
        fun drawn(x0: Int, y: Int, kind: FrameResult.Crack) = List(4) { r.crackAt(y * r.masks.w + x0 + it) }
            .also { l -> assertTrue(l.all { it == kind || it == FrameResult.Crack.NONE }) }.map { it == kind }
        val from45 = listOf(false, true, true, true)
        for (y in listOf(47, 48)) assertEquals(from45, drawn(20, y, FrameResult.Crack.IN_LANE))
        assertEquals("üst yarı", List(4) { false }, drawn(120, 47, FrameResult.Crack.OUTSIDE))
        assertEquals("alt yarı", listOf(false, false, false, true), drawn(120, 48, FrameResult.Crack.OUTSIDE))
        r.still = true
        for (y in listOf(47, 48)) {
            assertEquals(from45, drawn(20, y, FrameResult.Crack.IN_LANE))
            assertEquals("fotoğraf", from45, drawn(120, y, FrameResult.Crack.OUTSIDE))
        }
        assertEquals("ölçüm kontrat eşiğinde kalır", 5f / 800, r.egoCrackRatio!!, 1e-7f)
    }

    @Test fun externalDamagesReplaceOwnAndUseLaneRule() {
        val c = Contract(File("src/roadnet/assets/inference_config.json").readText())
        val w = 160
        val h = 96
        val seg = FloatArray(6 * w * h)
        for (y in 40 until 80) for (x in 0 until 80) seg[c.segEgo * w * h + y * w + x] = .9f // sol yarı kendi şeridi
        fun box(x: Float) = Candidate(floatArrayOf(x, 200f, x + 40, 240f), .6f, 0)
        fun build(e: ExternalDamages?) = PostProcessor(c).build(listOf(box(100f)), emptyList(), seg, w, h, .9f, FloatArray(3), Letterbox(1280, 768, 640, 384), e)
        assertEquals(listOf(c.detClasses[0] to true), build(null).damages.map { it.cls to it.inEgoLane })
        val r = build(ExternalDamages("m", listOf("manhole"), listOf(box(100f), box(500f))))
        assertEquals(listOf("manhole" to true, "manhole" to false), r.damages.map { it.cls to it.inEgoLane })
        assertEquals("kaynak pikseli", 200f, r.damages[0].box[0], 1e-3f)
        assertEquals("m", r.damageModel)
    }

    @Test fun boxesAreStrongInPhotosAndWhenLaneIsLost() {
        assertFalse(frame(.9f, egoCells = 2).allBoxesStrong)
        assertTrue(frame(.9f, egoCells = 1).allBoxesStrong)
        assertTrue(frame(.9f).apply { still = true }.allBoxesStrong)
    }

    @Test fun savedXnnpackChoiceStillFallsBackToCpu() { // masaüstü kitaplığında XNNPACK yok
        fun asset(name: String) = File("src/roadnet/assets", name).readBytes()
        fun open(known: Boolean?) = RoadNetEngine(asset("inference_config.json").decodeToString(), asset("best.onnx"), asset("best_sign.onnx"), known).use { it.backend to it.xnnpackVerdict }
        assertTrue(open(null).let { (b, v) -> b.startsWith("CPU (") && v == false })
        assertTrue(open(true).let { (b, v) -> b.startsWith("CPU (") && v == null })
        assertEquals("CPU" to null, open(false))
    }

    @Test fun cameraBytesBecomeArgb() {
        val stride = 5 * 4 // 3 piksellik satır + dolgu
        val buf = java.nio.ByteBuffer.allocateDirect(stride * 2 - 8) // son satırda dolgu olmayabilir
        for (y in 0..1) for (x in 0..2) for ((k, v) in listOf(10 * x + y, 200 + x, 100 + y, 255).withIndex()) buf.put(y * stride + x * 4 + k, v.toByte())
        val out = IntArray(8) { 7 } // önceki büyük kareden kalan yer
        rgbaToArgb(buf, stride, 3, 2, out)
        assertEquals(List(6) { i -> val x = i % 3; val y = i / 3; (255 shl 24) or (10 * x + y shl 16) or (200 + x shl 8) or (100 + y) } + listOf(7, 7), out.toList())
    }

    @Test fun xnnpackIsRejectedWhenOutputsDiffer() {
        assertTrue(RoadNetEngine.sameOutput(floatArrayOf(1f, 2f), floatArrayOf(1f, 2.00005f), 1e-4f))
        assertFalse(RoadNetEngine.sameOutput(floatArrayOf(1f, 2f), floatArrayOf(1f, 2.1f), 1e-4f))
        assertFalse(RoadNetEngine.sameOutput(floatArrayOf(1f), floatArrayOf(Float.NaN), 1e-4f))
    }

    @Test fun rideFileHasMapFields() {
        val before = System.currentTimeMillis()
        val rec = RideRecorder(folder.root)
        fun lines() = rec.file.readLines().map(::JSONObject)
        rec.add(frame(.70f, listOf(damage("pothole"), damage("pothole"))), .1f, GpsFix(40.5, 29.25, 5f, 36f, 270.5f))
        rec.add(frame(.9f), .8f, GpsFix(40.5, 29.25, 5f, null, null))
        assertEquals("darbede hemen diske yazılır", listOf("frame", "frame", "impact"), lines().map { it.getString("type") })
        repeat(8) { rec.add(frame(.9f), 0f, null) }
        assertEquals("en geç 10 karede bir yazılır", 11, lines().size)
        rec.close()

        val all = lines()
        val f = all[0]
        assertTrue(f.getLong("epoch_ms") - before in 0..60_000)
        assertEquals("[1280,720]", f.getJSONArray("img_wh").toString())
        assertEquals(.70, f.getDouble("quality_score"), 1e-9)
        assertEquals(40, f.getInt("display_quality_score"))
        assertEquals(270.5, f.getJSONObject("gps").getDouble("bearing"), 1e-9)
        assertTrue(all[1].getJSONObject("gps").run { isNull("bearing") && has("bearing") && isNull("speed_kmh") })
        assertTrue(all[3].isNull("gps"))
        val impact = all[2]
        assertTrue(abs(impact.getLong("epoch_ms") - all[1].getLong("epoch_ms")) < 1000)
        assertTrue(impact.getJSONObject("gps").has("bearing"))
        assertEquals(BuildConfig.VERSION_NAME, all.last().getString("app_version"))
    }
}
