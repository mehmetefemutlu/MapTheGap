package com.mapthegap.app

import android.content.ContentValues
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorSpace
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.RectF
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Log
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.exifinterface.media.ExifInterface
import kotlin.math.roundToInt
import com.mapthegap.app.databinding.ScreenPhotoBinding
import java.io.File
import java.io.IOException
import kotlin.math.max

class PhotoScreen(private val app: MainActivity) : Screen {
    private val ui = ScreenPhotoBinding.inflate(app.layoutInflater)
    override val view: View = ui.root
    private val hud = Hud(ui.hud)
    private var bitmap: Bitmap? = null
    private var result: FrameResult? = null
    private var request = 0

    private val picker = app.registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) open(uri) }

    init {
        val pick = View.OnClickListener { picker.launch(arrayOf("image/*")) }
        ui.pick.setOnClickListener(pick)
        ui.change.setOnClickListener(pick)
        ui.save.setOnClickListener { save() }
        arrange(app.resources.configuration)
    }

    private fun open(uri: Uri) {
        val id = ++request
        ui.empty.visibility = View.GONE
        ui.result.visibility = View.VISIBLE
        ui.save.isEnabled = false
        hud.message("İşleniyor")
        app.worker.execute { // model yüklemesi de bu sırada: engine burada hazırdır
            val done = runCatching {
                val b = decode(uri)
                val r = checkNotNull(app.engine) { "model yüklenemedi" }.infer(b, useTemporalFilter = false)
                b to r
            }
            app.runOnUiThread {
                if (app.isDestroyed || id != request) return@runOnUiThread
                done.onSuccess { (b, r) ->
                    show(b, r)
                    Session.record(nameOf(uri), b, r, Session.lastKnown(app))
                }.onFailure {
                    Log.e("MapTheGap", "Fotoğraf açılamadı", it)
                    app.toast("Fotoğraf açılamadı: ${it.message}")
                    result?.let { r -> show(bitmap!!, r) } ?: run {
                        ui.result.visibility = View.GONE
                        ui.empty.visibility = View.VISIBLE
                    }
                }
            }
        }
    }

    private fun nameOf(uri: Uri): String = runCatching {
        app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
    }.getOrNull() ?: "Fotoğraf"

    /** EXIF yönü uygulanmış, uzun kenarı en çok MAX_EDGE olan ARGB_8888 bitmap. */
    private fun decode(uri: Uri): Bitmap {
        if (Build.VERSION.SDK_INT >= 28) {
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(app.contentResolver, uri)) { d, info, _ ->
                d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                d.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
                d.setTargetSampleSize(sample(info.size.width, info.size.height))
            }.let { if (it.config == Bitmap.Config.ARGB_8888) it else it.copy(Bitmap.Config.ARGB_8888, false) }
        }
        fun stream() = app.contentResolver.openInputStream(uri) ?: throw IOException("dosya okunamadı")
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        stream().use { BitmapFactory.decodeStream(it, null, o) }
        o.inJustDecodeBounds = false
        o.inSampleSize = sample(o.outWidth, o.outHeight)
        val raw = stream().use { BitmapFactory.decodeStream(it, null, o) } ?: throw IOException("desteklenmeyen biçim")
        val m = Matrix()
        when (stream().use { ExifInterface(it) }.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> m.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.setScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { m.setRotate(90f); m.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_ROTATE_90 -> m.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> { m.setRotate(-90f); m.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_ROTATE_270 -> m.setRotate(270f)
        }
        return if (m.isIdentity) raw else Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
    }

    private fun sample(w: Int, h: Int): Int {
        var s = 1
        while (max(w, h) / s > MAX_EDGE) s *= 2
        return s
    }

    private fun show(b: Bitmap, r: FrameResult) {
        bitmap = b
        result = r
        hud.show(r, null)
        ui.frame.show(app.renderer, r, b)
        ui.save.isEnabled = true
        ui.list.removeAllViews()
        val hidden = app.engine?.hiddenSigns.orEmpty()
        section(if (r.detector != null) "Tespitler" else "Hasarlar", r.damages.map { Triple(Labels.of(it.cls), if (r.detector != null) "" else if (it.inEgoLane) "kendi şeridinde" else "şerit dışında", it.conf) })
        if (r.detector == null) section("Levhalar", r.signs.filter { it.cls !in hidden }.map { Triple(Labels.of(it.cls), "tespit %${(it.detConf * 100).roundToInt()}", it.prob) })
    }

    private fun section(title: String, rows: List<Triple<String, String, Float>>) {
        ui.list.addView(text(R.style.Text_Eyebrow, "${title.uppercase(Labels.TR)} · ${rows.size}", R.color.muted_foreground).apply { setPadding(0, dp(10), 0, dp(2)) })
        if (rows.isEmpty()) ui.list.addView(text(R.style.Text_Body, "Eşiği geçen tespit yok", R.color.muted_foreground).apply { setPadding(0, 0, 0, dp(8)) })
        for ((name, detail, p) in rows) {
            val row = LinearLayout(app).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(7), 0, dp(7)) }
            val left = LinearLayout(app).apply { orientation = LinearLayout.VERTICAL }
            left.addView(text(R.style.Text_Body, name, R.color.foreground).apply { typeface = app.resources.getFont(R.font.archivo_bold) })
            if (detail.isNotEmpty()) left.addView(text(R.style.Text_Body, detail, R.color.muted_foreground).apply { textSize = 12f })
            row.addView(left, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            row.addView(text(R.style.Text_Metric, "%${Labels.num(p * 100, 0)}", R.color.foreground))
            ui.list.addView(row)
        }
    }

    private fun text(style: Int, s: String, color: Int) = TextView(app, null, 0, style).apply {
        text = s
        setTextColor(app.getColor(color))
    }

    private fun dp(v: Int) = (v * app.resources.displayMetrics.density).toInt()

    private fun save() {
        val b = bitmap ?: return
        val r = result ?: return
        val renderer = OverlayRenderer(app, app.engine?.hiddenSigns ?: return) // ekrandakinin önbelleğiyle iş parçacığı paylaşmasın
        ui.save.isEnabled = false
        app.worker.execute {
            val saved = runCatching {
                val out = b.copy(Bitmap.Config.ARGB_8888, true)
                renderer.draw(Canvas(out), RectF(0f, 0f, out.width.toFloat(), out.height.toFloat()), r, max(out.width, out.height) / 800f)
                write(out).also { out.recycle() }
            }
            app.runOnUiThread { ui.save.isEnabled = true }
            app.toast(saved.fold({ "Kaydedildi: $it" }, { "Kaydedilemedi: ${it.message}" }))
        }
    }

    private fun write(b: Bitmap): String {
        val name = "mapthegap_${System.currentTimeMillis()}.png"
        if (Build.VERSION.SDK_INT < 29) { // galeriye yazmak depolama izni isterdi
            val f = File(app.getExternalFilesDir(Environment.DIRECTORY_PICTURES), name)
            f.outputStream().use { check(b.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            return f.path
        }
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/MapTheGap")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = app.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: throw IOException("galeri kaydı açılamadı")
        try {
            app.contentResolver.openOutputStream(uri)!!.use { check(b.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            app.contentResolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
        } catch (e: Exception) {
            app.contentResolver.delete(uri, null, null)
            throw e
        }
        return "Galeri / Pictures/MapTheGap/$name"
    }

    /** Dikeyde görüntü üstte, yatayda solda. */
    private fun arrange(config: Configuration) {
        val land = config.orientation == Configuration.ORIENTATION_LANDSCAPE
        val match = LinearLayout.LayoutParams.MATCH_PARENT
        ui.result.orientation = if (land) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
        ui.frame.layoutParams = if (land) LinearLayout.LayoutParams(0, match, 1.3f) else LinearLayout.LayoutParams(match, 0, 1f)
        ui.panel.layoutParams = if (land) LinearLayout.LayoutParams(0, match, 1f) else LinearLayout.LayoutParams(match, 0, 1.25f)
    }

    override fun onConfigurationChanged(config: Configuration) = arrange(config)

    private companion object {
        const val MAX_EDGE = 4096
    }
}
