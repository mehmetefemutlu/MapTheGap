package com.mapthegap.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

/** Kayda ve ekrana giden konum; hızı veya yönü bilinmiyorsa null. */
class GpsFix(val lat: Double, val lon: Double, val accM: Float, val speedKmh: Float?, val bearing: Float?)

/** Dikey darbe ve konum. Telefon hangi açıda takılı olursa olsun ivmenin yerçekimi doğrultusundaki bileşeni alınır. */
class RideSensors(private val context: Context) : SensorEventListener, LocationListener {
    private val sensors = context.getSystemService(SensorManager::class.java)
    private val locations = context.getSystemService(LocationManager::class.java)
    private val linear = sensors.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
    private val gravitySensor = sensors.getDefaultSensor(Sensor.TYPE_GRAVITY)
    private val gravity = FloatArray(3)
    private val recent = ArrayDeque<Pair<Long, Float>>()
    private var sincePoll = 0f
    private var fix: Location? = null

    val hasImpactSensor get() = linear != null && gravitySensor != null
    val locationAllowed get() = context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** Son bir saniyenin dikey darbe tepesi, g. */
    val peakG: Float
        @Synchronized get() {
            val now = SystemClock.elapsedRealtime()
            while (recent.isNotEmpty() && now - recent.first().first > 1000) recent.removeFirst()
            return recent.maxOfOrNull { it.second } ?: 0f
        }

    /** Beş saniyeden eski konum geçerli sayılmaz. */
    val location: GpsFix?
        @Synchronized get() = fix?.takeIf { SystemClock.elapsedRealtimeNanos() - it.elapsedRealtimeNanos < 5_000_000_000L }?.let {
            GpsFix(it.latitude, it.longitude, it.accuracy, if (it.hasSpeed()) it.speed * 3.6f else null, if (it.hasBearing()) it.bearing else null)
        }

    /** Önceki çağrıdan bu yana görülen tepe, g: kareler arasındaki kısa darbe kaçmasın. */
    @Synchronized
    fun takePeak(): Float = sincePoll.also { sincePoll = 0f }

    @SuppressLint("MissingPermission") // locationAllowed ile denetleniyor
    fun start() {
        stop()
        if (hasImpactSensor) {
            sensors.registerListener(this, gravitySensor, SensorManager.SENSOR_DELAY_GAME)
            sensors.registerListener(this, linear, SensorManager.SENSOR_DELAY_GAME)
        }
        if (locationAllowed && LocationManager.GPS_PROVIDER in locations.allProviders) {
            locations.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, this, Looper.getMainLooper())
        }
    }

    fun stop() {
        sensors.unregisterListener(this)
        locations.removeUpdates(this)
    }

    @Synchronized
    override fun onSensorChanged(e: SensorEvent) {
        if (e.sensor.type == Sensor.TYPE_GRAVITY) {
            e.values.copyInto(gravity, 0, 0, 3)
            return
        }
        val norm = sqrt(gravity[0] * gravity[0] + gravity[1] * gravity[1] + gravity[2] * gravity[2])
        if (norm < 1f) return // yerçekimi yönü henüz bilinmiyor
        val g = abs(e.values[0] * gravity[0] + e.values[1] * gravity[1] + e.values[2] * gravity[2]) / norm / SensorManager.GRAVITY_EARTH
        recent.addLast(SystemClock.elapsedRealtime() to g)
        while (recent.size > 400) recent.removeFirst()
        sincePoll = max(sincePoll, g)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    @Synchronized
    override fun onLocationChanged(location: Location) { fix = location }

    // Android 10 ve öncesinde bu yöntemlerin gövdesi yoktur; tanımlanmazsa uygulama çöker
    override fun onProviderEnabled(provider: String) = Unit
    override fun onProviderDisabled(provider: String) = Unit
    @Deprecated("Eski Android sürümleri çağırıyor")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
}
