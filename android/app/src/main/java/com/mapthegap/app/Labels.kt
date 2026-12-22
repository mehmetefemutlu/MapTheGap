package com.mapthegap.app

import java.util.Locale

/** Sınıf kimlikleri kontrattan gelir; burada yalnız ekrandaki Türkçe karşılıkları durur. */
object Labels {
    val TR: Locale = Locale.forLanguageTag("tr")

    private val names = mapOf(
        "pothole" to "Çukur", "speed_bump" to "Kasis", "alligator_crack" to "Timsah sırtı çatlak", "linear_crack" to "Çizgisel çatlak",
        "crack" to "Çatlak", "manhole" to "Rögar kapağı",
        "sign_bumpy_road" to "Bozuk yol", "sign_bump" to "Kasis levhası", "sign_slippery" to "Kaygan yol", "sign_loose_gravel" to "Gevşek malzeme",
        "sign_workzone" to "Yol çalışması", "sign_narrow_road" to "Daralan yol", "sign_curve_right" to "Sağa viraj", "sign_curve_left" to "Sola viraj",
        "sign_stop" to "Dur", "sign_yield" to "Yol ver", "sign_no_entry" to "Girişi olmayan yol", "sign_no_turn" to "Dönülmez",
        "sign_pedestrian" to "Yaya geçidi", "sign_bump_info" to "Kasis bilgisi", "sign_one_way" to "Tek yön", "sign_other" to "Diğer levha",
    )

    fun of(cls: String) = names[cls] ?: cls.removePrefix("sign_speed_").toIntOrNull()?.let { "Hız $it" } ?: cls

    fun num(v: Float, digits: Int = 2) = String.format(TR, "%.${digits}f", v)
}
