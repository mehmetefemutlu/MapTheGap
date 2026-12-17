package com.mapthegap.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.location.LocationManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock

/** Oturum geçmişinde bir sonuç: fotoğraf ya da kamerada hasar görülen kare. */
class SessionRecord(
    val timeMs: Long,
    val name: String,
    val thumb: Bitmap,
    val score: Int,
    val labels: List<String>,
    val fix: GpsFix?,
)

/**
 * Uygulama açıkken tutulan geçmiş; diske yazılmaz. Harita ekranı işaretleri buradan çizer.
 * add herhangi bir iş parçacığından çağrılabilir, dinleyiciler ana iş parçacığında çalışır.
 */
object Session {
    const val MAX_RECORDS = 200

    /** Kameradan iki kayıt arası en az bu kadar: her kare geçmişi doldurmasın. */
    const val LIVE_EVERY_MS = 3000L

    private val main = Handler(Looper.getMainLooper())
    private val list = ArrayList<SessionRecord>()
    private val listeners = LinkedHashSet<() -> Unit>()
    private var lastLive = 0L

    /** Yeniden eskiye. Yalnız ana iş parçacığında okunur. */
    val records: List<SessionRecord> get() = list

    fun add(r: SessionRecord) = main.post {
        list.add(0, r)
        while (list.size > MAX_RECORDS) list.removeAt(list.size - 1)
        listeners.forEach { it() }
    }

    /** Canlı karenin kaydedilip kaydedilmeyeceği; true dönerse bekleme yeniden başlar. */
    @Synchronized
    fun takeLiveSlot(): Boolean {
        val now = SystemClock.elapsedRealtime()
        if (now - lastLive < LIVE_EVERY_MS) return false
        lastLive = now
        return true
    }

    fun clear() {
        list.clear()
        listeners.forEach { it() }
    }

    fun listen(l: () -> Unit) { listeners += l }

    fun unlisten(l: () -> Unit) { listeners -= l }

    fun record(name: String, b: Bitmap, r: FrameResult, fix: GpsFix?) =
        add(SessionRecord(System.currentTimeMillis(), name, thumbnail(b), r.displayQualityScore, r.damages.map { Labels.of(it.cls) }, fix))

    fun thumbnail(b: Bitmap, edge: Int = 160): Bitmap {
        val s = edge.toFloat() / maxOf(b.width, b.height)
        return if (s >= 1f) b.copy(Bitmap.Config.ARGB_8888, false)
        else Bitmap.createScaledBitmap(b, maxOf(1, (b.width * s).toInt()), maxOf(1, (b.height * s).toInt()), true)
    }

    /** Fotoğraf yolu için: sistemin bildiği son konum, bir dakikadan eskiyse null. */
    @SuppressLint("MissingPermission") // izin hemen üstte denetleniyor
    fun lastKnown(context: Context): GpsFix? {
        if (context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED &&
            context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) return null
        val lm = context.getSystemService(LocationManager::class.java)
        val best = lm.getProviders(true).mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.elapsedRealtimeNanos } ?: return null
        if (SystemClock.elapsedRealtimeNanos() - best.elapsedRealtimeNanos > 60_000_000_000L) return null
        return GpsFix(best.latitude, best.longitude, best.accuracy, if (best.hasSpeed()) best.speed * 3.6f else null, if (best.hasBearing()) best.bearing else null)
    }
}
