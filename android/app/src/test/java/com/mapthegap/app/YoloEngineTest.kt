package com.mapthegap.app

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.exp

/** YOLO çıktısının işlenmesi: sınıf bazlı NMS ve kutulardan yol kalitesi. */
class YoloEngineTest {
    @Test fun qualityComesFromBoxesOnly() {
        fun d(cls: String) = Damage(cls, .9f, floatArrayOf(0f, 0f, 10f, 10f), false) // görüntünün %1'i
        fun q(vararg c: String) = YoloEngine.quality(c.map(::d), 100, 100)
        assertEquals(1f, q(), 0f)
        assertEquals(1f, q("manhole", "speed_bump"), 0f)
        assertEquals(exp(-.18).toFloat(), q("pothole"), 1e-5f)
        assertEquals(exp(-.27).toFloat(), q("pothole", "crack"), 1e-5f)
    }

    @Test fun nmsIsPerClass() {
        // 2 sınıf, 3 aday: ilk ikisi aynı yerde ve aynı sınıfta, üçüncüsü aynı yerde başka sınıfta
        val out = floatArrayOf(50f, 51f, 50f, 50f, 50f, 50f, 20f, 20f, 20f, 20f, 20f, 20f, .9f, .8f, .1f, .1f, .1f, .7f)
        assertEquals(listOf(0 to .9f, 1 to .7f), YoloEngine.select(out, 2, .25f, .7f).map { it.cls to it.conf })
    }
}
