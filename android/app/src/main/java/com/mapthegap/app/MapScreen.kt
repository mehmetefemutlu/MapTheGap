package com.mapthegap.app

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import com.mapthegap.app.databinding.ScreenMapBinding
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date

/**
 * OpenStreetMap üstünde anlık konum, doğruluk halkası ve oturum geçmişindeki sonuçlar.
 * Yalnız harita karoları internetten iner; görüntü ve konum telefondan çıkmaz.
 */
class MapScreen(private val app: MainActivity) : Screen {
    private val ui: ScreenMapBinding
    override val view: View
    private val sensors = RideSensors(app)
    private val main = Handler(Looper.getMainLooper())
    private val me: Marker
    private val ring: Polygon
    private val markers = ArrayList<Marker>()
    private val clock = SimpleDateFormat("HH:mm:ss", Labels.TR)
    private var centered = false
    private var visible = false
    private var asked = false
    private val onHistory = ::drawHistory

    private val permissions = app.registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { if (visible) sensors.start() }

    init {
        // Karolar ve önbellek uygulamanın kendi klasöründe: depolama izni gerekmez. OSM kullanım koşulu kimlik ister.
        Configuration.getInstance().apply {
            userAgentValue = "${BuildConfig.APPLICATION_ID}/${BuildConfig.VERSION_NAME}"
            osmdroidBasePath = File(app.filesDir, "osmdroid")
            osmdroidTileCache = File(app.cacheDir, "osmdroid")
        }
        ui = ScreenMapBinding.inflate(app.layoutInflater)
        view = ui.root
        ui.map.setTileSource(TileSourceFactory.MAPNIK)
        ui.map.setMultiTouchControls(true)
        ui.map.controller.setZoom(15.0)
        ui.map.controller.setCenter(START)
        ring = Polygon(ui.map).apply {
            fillPaint.color = Color.argb(40, 0x17, 0x1B, 0x20)
            outlinePaint.color = Color.argb(120, 0x17, 0x1B, 0x20)
            outlinePaint.strokeWidth = 2f
            isVisible = false
            infoWindow = null
        }
        me = Marker(ui.map).apply {
            icon = dot(app.getColor(R.color.primary), 18, app.getColor(R.color.foreground))
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            title = "Konumun"
        }
        ui.map.overlays.add(ring)
        ui.locate.setOnClickListener {
            val l = sensors.location ?: return@setOnClickListener app.toast("Konum henüz yok")
            ui.map.controller.animateTo(GeoPoint(l.lat, l.lon), 17.0, 600L)
        }
        ui.permission.setOnClickListener { ask() }
        ui.clear.setOnClickListener { Session.clear() }
        Session.listen(onHistory)
        drawHistory()
    }

    override fun onShow() {
        visible = true
        ui.map.onResume()
        if (!allowed() && !asked) {
            asked = true
            ask()
        }
        sensors.start()
        main.removeCallbacks(refresh)
        refresh.run()
    }

    override fun onHide() {
        visible = false
        main.removeCallbacks(refresh)
        sensors.stop()
        ui.map.onPause()
    }

    override fun onDestroy() {
        Session.unlisten(onHistory)
        ui.map.onDetach()
    }

    private fun allowed() = app.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    private fun ask() = permissions.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))

    private val refresh = object : Runnable {
        override fun run() {
            val l = sensors.location
            val ok = sensors.locationAllowed
            ui.permission.visibility = if (ok) View.GONE else View.VISIBLE
            ui.gpsState.text = when {
                !ok -> "KONUM İZNİ YOK"
                l == null -> app.getString(R.string.gps_searching)
                else -> "KONUM AÇIK"
            }
            ui.lat.text = l?.let { String.format(Labels.TR, "%.5f", it.lat) } ?: "–"
            ui.lon.text = l?.let { String.format(Labels.TR, "%.5f", it.lon) } ?: "–"
            ui.speed.text = l?.speedKmh?.let { "${Labels.num(it, 0)} km/sa" } ?: "–"
            ui.accuracy.text = l?.let { "±${Labels.num(it.accM, 0)} m" } ?: "–"
            drawMe(l)
            main.postDelayed(this, 1000)
        }
    }

    private fun drawMe(l: GpsFix?) {
        if (l == null) {
            ring.isVisible = false
            ui.map.overlays.remove(me)
            ui.map.invalidate()
            return
        }
        val p = GeoPoint(l.lat, l.lon)
        ring.points = Polygon.pointsAsCircle(p, l.accM.toDouble().coerceAtLeast(1.0))
        ring.isVisible = true
        me.position = p
        if (me !in ui.map.overlays) ui.map.overlays.add(me)
        if (!centered) {
            centered = true
            ui.map.controller.setCenter(p)
            ui.map.controller.setZoom(17.0)
        }
        ui.map.invalidate()
    }

    private fun drawHistory() {
        ui.map.overlays.removeAll(markers.toSet())
        markers.clear()
        ui.history.removeAllViews()
        val records = Session.records
        ui.historyTitle.text = "${app.getString(R.string.history_title)} · ${records.size}"
        ui.clear.isEnabled = records.isNotEmpty()
        if (records.isEmpty()) ui.history.addView(text(R.style.Text_Body, app.getString(R.string.history_empty), R.color.muted_foreground).apply { setPadding(0, dp(8), 0, dp(4)) })
        for (r in records) {
            val marker = r.fix?.let { f ->
                Marker(ui.map).apply {
                    position = GeoPoint(f.lat, f.lon)
                    icon = dot(app.getColor(Level.of(r.score).color), 14, Color.WHITE)
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    title = r.name
                    snippet = "${summary(r)} · Kalite ${r.score}"
                }.also { markers += it }
            }
            ui.history.addView(row(r, marker))
        }
        // İşaretler doğruluk halkasının üstünde, konum işaretinin altında kalsın
        ui.map.overlays.addAll(ui.map.overlays.indexOf(ring) + 1, markers.reversed())
        ui.map.invalidate()
    }

    private fun row(r: SessionRecord, marker: Marker?): View {
        val row = LinearLayout(app).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(7), 0, dp(7)) }
        row.addView(ImageView(app).apply {
            setImageBitmap(r.thumb)
            scaleType = ImageView.ScaleType.CENTER_CROP
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }, LinearLayout.LayoutParams(dp(56), dp(42)).apply { marginEnd = dp(10) })
        val mid = LinearLayout(app).apply { orientation = LinearLayout.VERTICAL }
        mid.addView(text(R.style.Text_Body, r.name, R.color.foreground).apply { typeface = app.resources.getFont(R.font.archivo_bold); maxLines = 1 })
        val where = r.fix?.let { "konumlu" } ?: "konum yok"
        mid.addView(text(R.style.Text_Body, "${clock.format(Date(r.timeMs))} · ${summary(r)} · $where", R.color.muted_foreground).apply { textSize = 12f; maxLines = 2 })
        row.addView(mid, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(text(R.style.Text_Metric, r.score.toString(), Level.of(r.score).color))
        if (marker != null) row.setOnClickListener {
            ui.map.controller.animateTo(marker.position, 18.0, 600L)
            marker.showInfoWindow()
        }
        return row
    }

    private fun summary(r: SessionRecord) =
        if (r.labels.isEmpty()) "hasar yok" else r.labels.groupingBy { it }.eachCount().entries.joinToString { (k, n) -> if (n > 1) "$k ×$n" else k }

    private fun dot(color: Int, sizeDp: Int, stroke: Int) = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(color)
        setStroke(dp(2), stroke)
        setSize(dp(sizeDp), dp(sizeDp))
    }

    private fun text(style: Int, s: String, color: Int) = TextView(app, null, 0, style).apply {
        text = s
        setTextColor(app.getColor(color))
    }

    private fun dp(v: Int) = (v * app.resources.displayMetrics.density).toInt()

    private companion object {
        /** Konum gelene kadar Ankara. */
        val START = GeoPoint(39.9334, 32.8597)
    }
}
