package com.mapthegap.app

import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Kutular kaynak görüntünün pikselindedir: x0, y0, x1, y1. */
class Damage(val cls: String, val conf: Float, val box: FloatArray, val inEgoLane: Boolean)

class Sign(val cls: String, val group: String, val detConf: Float, val prob: Float, val box: FloatArray) {
    val conf get() = detConf * prob

    /** Zamansal filtreyi geçti mi; tek kare (fotoğraf) yolunda her zaman true. */
    var stable = false
}

/**
 * Çizim için ağ çözünürlüğündeki maskeler (yalnız gerçek görüntü hücreleri) ve kaynakta kapladıkları dikdörtgen.
 * crack bütün görüntünün çatlak olasılığıdır; neyin çizileceğine [FrameResult.crackAt] karar verir, ölçüm olan egoCrackRatio ayrıdır.
 */
class Masks(val w: Int, val h: Int, val ego: BooleanArray, val crack: FloatArray, val srcRect: FloatArray) {
    /** Ego şeridinin görüntüdeki payı. */
    val egoShare = if (ego.isEmpty()) 0f else ego.count { it }.toFloat() / ego.size
}

class FrameResult(
    val width: Int, val height: Int,
    val damages: List<Damage>, val signs: List<Sign>,
    /** Ego şeridi görünmüyorsa null. */
    val egoCrackRatio: Float?,
    val quality: Float,
    val flags: Map<String, Boolean>, val flagProbs: Map<String, Float>,
    val masks: Masks,
    /** Yalnız kutu veren tespit modelinin adı; çok görevli modelde null. */
    val detector: String? = null,
    /** Hasar kutuları ayrı bir tespit modelinden geldiyse onun adı (birleşik çeşit). */
    val damageModel: String? = null,
) {
    var latencyMs = 0f

    /** Tek kare (fotoğraf) yolundan mı geldi. */
    var still = false

    /** Fotoğrafta veya şerit maskesi çöktüğünde şerit bilgisi güvenilmez: hiçbir hasar kutusu "şerit dışı" diye soluk çizilmez. */
    val allBoxesStrong get() = still || masks.egoShare < .02f

    enum class Crack { NONE, IN_LANE, OUTSIDE }

    /**
     * Maskenin i. hücresindeki çatlağın çizimi. Canlı akışta şerit dışı çatlak yalnız görüntünün alt yarısında ve daha yüksek
     * eşikle çizilir: model ağaç ve direkleri de çatlak sanabiliyor.
     */
    fun crackAt(i: Int): Crack {
        val p = masks.crack[i]
        return when {
            masks.ego[i] -> if (p >= .45f) Crack.IN_LANE else Crack.NONE
            still -> if (p >= .45f) Crack.OUTSIDE else Crack.NONE
            else -> if (p >= .55f && i / masks.w * 2 >= masks.h) Crack.OUTSIDE else Crack.NONE
        }
    }

    /**
     * Ekrandaki 0–100 skor: modelin ham [quality] çıktısından kendi şeridindeki hasarlar düşülür. Ham değer değişmez.
     * crack birleşik çeşitte YOLO'nun genel çatlak sınıfıdır: ince çatlağı da kapsadığı için alligator_crack'ten hafif.
     */
    val displayQualityScore: Int
        get() {
            val penalty = damages.filter { it.inEgoLane }.sumOf { EGO_PENALTY[it.cls] ?: 0 }
            val score = (quality * 100).roundToInt() - min(penalty, 45)
            return (if (flags["has_severe_damage"] == true) min(score, 50) else score).coerceIn(0, 100)
        }
}

/** Kendi şeridindeki hasar başına düşülen puan. */
private val EGO_PENALTY = mapOf("pothole" to 15, "alligator_crack" to 10, "crack" to 5)

class Candidate(val box: FloatArray, val conf: Float, val cls: Int)

/** Başka bir tespit modelinin hasar kutuları (ağ pikselinde). */
class ExternalDamages(val model: String, val classes: List<String>, val boxes: List<Candidate>)

/** infer_video.py ve postprocess.py'deki kuralların karşılığı. */
class PostProcessor(private val c: Contract) {
    private val baseConf = min(c.damageConf.min(), c.signDetConf).toFloat()

    /** Hasarda sınıf bazlı, dört levha grubunda ortak NMS; sonra sınıf eşikleri. Kutular ağ pikselindedir. */
    fun select(boxes: FloatArray, scores: FloatArray): List<Candidate> {
        val nc = c.detClasses.size
        var found = ArrayList<Candidate>()
        for (i in scores.indices) if (scores[i] > baseConf) {
            val b = i / nc * 4
            found.add(Candidate(boxes.copyOfRange(b, b + 4), scores[i], i % nc))
        }
        if (found.size > PRE_TOP_K) found = ArrayList(found.sortedByDescending { it.conf }.subList(0, PRE_TOP_K))
        return found.groupBy { min(it.cls, c.numDamage) }.toSortedMap().values
            .flatMap { nms(it.sortedByDescending { d -> d.conf }) }
            .sortedByDescending { it.conf }.take(MAX_DET)
            .filter { it.conf.toDouble() >= if (it.cls < c.numDamage) c.damageConf[it.cls] else c.signDetConf }
    }

    private fun nms(sorted: List<Candidate>): List<Candidate> {
        val keep = ArrayList<Candidate>()
        for (d in sorted) if (keep.none { iou(it.box, d.box) > c.iou }) keep.add(d)
        return keep
    }

    private fun iou(a: FloatArray, b: FloatArray): Float {
        val inter = max(min(a[2], b[2]) - max(a[0], b[0]), 0f) * max(min(a[3], b[3]) - max(a[1], b[1]), 0f)
        fun area(r: FloatArray) = max(r[2] - r[0], 0f) * max(r[3] - r[1], 0f)
        return inter / max(area(a) + area(b) - inter, 1e-9f)
    }

    fun isSign(d: Candidate) = d.cls >= c.numDamage

    /**
     * signProbs: isSign adaylarıyla aynı sırada, kutu başına sınıf olasılıkları.
     * external: verilirse hasar kutuları bu modelden alınır, selected içindekiler yok sayılır; şerit kuralı ikisinde de aynıdır.
     */
    fun build(selected: List<Candidate>, signProbs: List<FloatArray>, seg: FloatArray, segW: Int, segH: Int, quality: Float, flagProbs: FloatArray, lb: Letterbox, external: ExternalDamages? = null): FrameResult {
        val stride = c.netW.toDouble() / segW
        val (y0, y1) = span(lb.padY, lb.srcH * lb.scale, segH, stride)
        val (x0, x1) = span(lb.padX, lb.srcW * lb.scale, segW, stride)
        val plane = segW * segH
        val ego = BooleanArray(plane)
        val other = BooleanArray(plane)
        var egoN = 0
        var crackN = 0
        for (y in y0 until y1) for (x in x0 until x1) {
            val i = y * segW + x
            val e = seg[c.segEgo * plane + i]
            val o = seg[c.segOther * plane + i]
            ego[i] = e > c.segThreshold && e >= o
            other[i] = o > c.segThreshold && o > e
            if (ego[i]) {
                egoN++
                if (seg[c.segCrack * plane + i] > c.segThreshold) crackN++
            }
        }

        val damages = ArrayList<Damage>()
        val signs = ArrayList<Sign>()
        var s = 0
        for (d in selected) {
            val box = toSource(d.box, lb)
            if (!isSign(d)) {
                if (external == null) damages.add(Damage(c.detClasses[d.cls], d.conf, box, inEgo(d.box, ego, other, segW, segH, stride)))
                continue
            }
            val p = signProbs[s++]
            val j = p.indices.maxBy { p[it] }
            if (p[j] >= c.signProb) signs.add(Sign(c.signClasses[j], c.detClasses[d.cls], d.conf, p[j], box))
        }

        external?.boxes?.mapTo(damages) { Damage(external.classes[it.cls], it.conf, toSource(it.box, lb), inEgo(it.box, ego, other, segW, segH, stride)) }

        val flags = c.flagNames.indices.associate { c.flagNames[it] to (flagProbs[it] >= c.flagThresholds[it]) }
        val mw = x1 - x0
        val mh = y1 - y0
        fun cell(i: Int) = (y0 + i / mw) * segW + x0 + i % mw
        val rect = floatArrayOf(lb.srcX(x0 * stride).toFloat(), lb.srcY(y0 * stride).toFloat(), lb.srcX(x1 * stride).toFloat(), lb.srcY(y1 * stride).toFloat())
        return FrameResult(
            lb.srcW, lb.srcH, damages, signs,
            if (egoN >= c.minLaneArea * mw * mh && egoN > 0) crackN.toFloat() / egoN else null,
            quality.coerceIn(0f, 1f), flags, c.flagNames.indices.associate { c.flagNames[it] to flagProbs[it] },
            Masks(mw, mh, BooleanArray(mw * mh) { ego[cell(it)] }, FloatArray(mw * mh) { seg[c.segCrack * plane + cell(it)] }, rect),
            damageModel = external?.model,
        )
    }

    /** Merkezi dolguda değil gerçek görüntüde kalan hücre aralığı. */
    private fun span(pad: Double, size: Double, n: Int, stride: Double): Pair<Int, Int> {
        val inside = (0 until n).filter { val m = (it + 0.5) * stride; m >= pad && m <= pad + size }
        return inside.first() to inside.last() + 1
    }

    private fun toSource(b: FloatArray, lb: Letterbox) = floatArrayOf(
        lb.srcX(b[0].toDouble()).coerceIn(0.0, lb.srcW.toDouble()).toFloat(), lb.srcY(b[1].toDouble()).coerceIn(0.0, lb.srcH.toDouble()).toFloat(),
        lb.srcX(b[2].toDouble()).coerceIn(0.0, lb.srcW.toDouble()).toFloat(), lb.srcY(b[3].toDouble()).coerceIn(0.0, lb.srcH.toDouble()).toFloat(),
    )

    /** Kutunun alt yarısındaki şerit hücrelerinin çoğu ego mu? Kaput ve dolgu hiçbir şeride ait olmadığından sonucu etkilemez. */
    fun inEgo(box: FloatArray, ego: BooleanArray, other: BooleanArray, w: Int, h: Int, stride: Double): Boolean {
        val r = ((box[1] + box[3]) / 2 / stride).coerceIn(0.0, h - 1.0).toInt()
        val k = (box[0] / stride).coerceIn(0.0, w - 1.0).toInt()
        val bottom = min(h, max(r + 1, ceil(box[3] / stride).toInt()))
        val right = min(w, max(k + 1, ceil(box[2] / stride).toInt()))
        var e = 0
        var o = 0
        for (y in r until bottom) for (x in k until right) {
            if (ego[y * w + x]) e++
            if (other[y * w + x]) o++
        }
        return e >= max(max(o.toDouble(), c.minBoxCover * (bottom - r) * (right - k)), 1.0)
    }

    private companion object { // postprocess.select_detections varsayılanları; kontratta yer almazlar
        const val PRE_TOP_K = 1000
        const val MAX_DET = 100
    }
}

/**
 * Levha sınıfı, bu kare dahil son [windowMs] içinde en az [minHits] karede görüldüyse kararlıdır.
 * Kontrattaki 8 karede 5 kuralı 60 FPS video içindir; telefonda kare hızı değişken olduğundan süreyle ölçülür.
 * Pencere yavaş telefonda uzar: yoksa iki kare hiçbir zaman aynı pencereye sığmaz ve levhalar sessizce kaybolur.
 */
class SignFilter(private val minHits: Int = 2) {
    private val seen = ArrayDeque<Pair<Long, Set<String>>>()

    fun reset() = seen.clear()

    /** lastLatencyMs: bir önceki çıkarımın süresi. */
    fun apply(tsMs: Long, signs: List<Sign>, lastLatencyMs: Float = 0f) {
        if (seen.isNotEmpty() && tsMs < seen.last().first) reset() // videoda geri sarma
        seen.addLast(tsMs to signs.mapTo(HashSet()) { it.cls })
        val window = windowMs(lastLatencyMs)
        while (tsMs - seen.first().first > window) seen.removeFirst()
        for (s in signs) s.stable = seen.count { s.cls in it.second } >= minHits
    }

    companion object {
        fun windowMs(lastLatencyMs: Float) = max(300L, min(2500L, (lastLatencyMs * 2.8).toLong()))
    }
}
