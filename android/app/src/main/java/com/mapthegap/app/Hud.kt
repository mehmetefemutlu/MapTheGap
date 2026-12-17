package com.mapthegap.app

import android.content.Context
import android.content.res.ColorStateList
import com.mapthegap.app.databinding.ViewHudBinding
import kotlin.math.roundToInt

/** Ekrandaki skorun (displayQualityScore) sözle ve renkle gösterimi. Sınırlar yalnız görseldir, kontratın parçası değildir. */
enum class Level(val label: String, val color: Int) {
    GOOD("İyi", R.color.good), FAIR("Orta", R.color.fair), CRITICAL("Kötü", R.color.destructive);

    companion object {
        fun of(score: Int) = if (score >= 88) GOOD else if (score >= 68) FAIR else CRITICAL
    }
}

class Hud(private val v: ViewHudBinding) {
    private val context: Context = v.root.context

    fun show(r: FrameResult, fps: Float?) {
        val score = r.displayQualityScore
        val level = Level.of(score)
        val color = context.getColor(level.color)
        v.score.text = score.toString()
        v.level.text = level.label
        v.level.setTextColor(color)
        v.bar.progress = score
        v.bar.progressTintList = ColorStateList.valueOf(color)
        v.latency.text = "${r.latencyMs.roundToInt()} ms"
        v.fps.text = if (fps == null) "tek kare" else if (fps == 0f) "– FPS" else "${Labels.num(fps, 1)} FPS"
        if (r.detector != null) {
            for ((badge, name, cls) in listOf(Triple(v.flagCracks, R.string.flag_cracks, "pothole"), Triple(v.flagGravel, R.string.flag_gravel, "crack"),
                Triple(v.flagSevere, R.string.flag_severe, "speed_bump"), Triple(v.flagExtra, R.string.flag_extra, "manhole"))) {
                val n = r.damages.count { it.cls == cls }
                badge.text = context.getString(name) + if (n > 0) " $n" else ""
                badge.isActivated = n > 0
            }
            return
        }
        val cracks = r.flags["has_cracks"] == true
        // Yoğunluk yalnız bayrak açıkken anlamlıdır (kontrat: crack_density.show_only_if)
        v.flagCracks.text = context.getString(R.string.flag_cracks) + if (cracks && r.egoCrackRatio != null) " %${Labels.num(100 * r.egoCrackRatio, 1)}" else ""
        v.flagCracks.isActivated = cracks
        v.flagGravel.isActivated = r.flags["has_gravel"] == true
        v.flagSevere.isActivated = r.flags["has_severe_damage"] == true
    }

    fun message(s: String) {
        v.score.text = "–"
        v.level.text = s
        v.level.setTextColor(context.getColor(R.color.asphalt_foreground))
    }
}

/** Kare hızı: son yaklaşık 1 saniyenin ortalaması. */
class FpsMeter {
    private val times = ArrayDeque<Long>()

    fun tick(): Float {
        val now = System.nanoTime()
        times.addLast(now)
        while (times.size > 2 && now - times.first() > 1_000_000_000L) times.removeFirst()
        return if (times.size < 2) 0f else (times.size - 1) * 1e9f / (now - times.first())
    }

    fun reset() = times.clear()
}
