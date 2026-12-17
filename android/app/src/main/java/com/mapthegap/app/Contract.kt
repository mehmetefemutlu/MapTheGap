package com.mapthegap.app

import org.json.JSONArray
import org.json.JSONObject

/** assets/inference_config.json: eşiklerin ve sınıf adlarının tek kaynağı (Python tarafıyla ortak). */
class Contract(json: String) {
    private val root = JSONObject(json)
    private val classes = root.getJSONObject("classes")
    private val input = root.getJSONObject("input")
    private val damage = root.getJSONObject("damage")
    private val signs = root.getJSONObject("signs")
    private val ego = root.getJSONObject("ego_lane")

    val netH = input.getInt("height")
    val netW = input.getInt("width")
    val padValue = input.getInt("pad_value")

    val detClasses = classes.getJSONArray("det").strings()
    val signClasses = classes.getJSONArray("sign").strings()
    val flagNames = classes.getJSONArray("flags").strings()
    private val segClasses = classes.getJSONArray("seg").strings()
    val segEgo = segIndex("ego_lane")
    val segOther = segIndex("other_lane")
    val segCrack = segIndex("fine_crack")

    /** Tespit sınıflarının başındaki hasar sınıfları; kalanı levha grubudur. */
    val numDamage = damage.getJSONObject("conf").length()

    /** Sınıf sırasıyla hasar eşikleri; kapalı sınıf (speed_bump) sonsuz eşik alır. */
    val damageConf: DoubleArray

    val iou = root.getJSONObject("nms").getDouble("iou")
    val signDetConf = signs.getDouble("det_conf")
    val signProb = signs.getDouble("class_prob")
    val hiddenSigns = signs.getJSONArray("hide_on_screen").strings().toSet()
    val flagThresholds: DoubleArray
    val segThreshold = root.getJSONObject("seg").getDouble("threshold").toFloat()
    val minLaneArea = ego.getDouble("min_lane_area")
    val minBoxCover = ego.getDouble("min_box_cover")
    val threads = root.getJSONObject("runtime").getInt("onnx_intra_op_num_threads")

    init {
        require(root.getInt("contract_version") == 1) { "Bilinmeyen contract_version" }
        val conf = damage.getJSONObject("conf")
        val off = damage.getJSONArray("disabled").strings().toSet()
        damageConf = DoubleArray(numDamage) { i ->
            val c = detClasses[i]
            if (c in off) Double.POSITIVE_INFINITY else conf.getDouble(c)
        }
        val thr = root.getJSONObject("flags").getJSONObject("thresholds")
        flagThresholds = DoubleArray(flagNames.size) { thr.getDouble(flagNames[it]) }
    }

    private fun segIndex(name: String) = segClasses.indexOf(name).also { require(it >= 0) { "seg sınıfı yok: $name" } }
    private fun JSONArray.strings() = List(length()) { getString(it) }
}
