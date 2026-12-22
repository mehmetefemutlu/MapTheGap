package com.mapthegap.app

import android.Manifest
import android.content.ClipData
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Bitmap
import android.hardware.display.DisplayManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.util.Size
import android.view.View
import android.widget.FrameLayout
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.AspectRatio
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.FileProvider
import com.mapthegap.app.databinding.ScreenCameraBinding
import java.io.File

class CameraScreen(private val app: MainActivity) : Screen, DisplayManager.DisplayListener {
    private val ui = ScreenCameraBinding.inflate(app.layoutInflater)
    override val view: View = ui.root
    private val hud = Hud(ui.hud)
    private val fps = FpsMeter()
    private val sensors = RideSensors(app)
    private val main = Handler(Looper.getMainLooper())
    private val displays = app.getSystemService(DisplayManager::class.java)
    private var provider: ProcessCameraProvider? = null
    private var preview: Preview? = null
    private var analysis: ImageAnalysis? = null
    @Volatile private var recorder: RideRecorder? = null
    @Volatile private var visible = false
    private var asked = false
    private var argb = IntArray(0) // kare arabelleği; yalnız worker kullanır

    private val permissions = app.registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { if (visible) open() }

    init {
        ui.preview.scaleType = PreviewView.ScaleType.FIT_CENTER
        ui.preview.implementationMode = PreviewView.ImplementationMode.PERFORMANCE
        ui.record.setOnClickListener { if (recorder == null) startRecording() else stopRecording() }
        ui.share.setOnClickListener { shareLast() }
        ui.permissionButton.setOnClickListener {
            if (app.shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)) ask()
            else app.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", app.packageName, null)))
        }
    }

    private fun granted(p: String) = app.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED

    private fun ask() = permissions.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))

    override fun onShow() {
        visible = true
        app.engine?.resetTemporal()
        fps.reset()
        displays.registerDisplayListener(this, main)
        if (!granted(Manifest.permission.CAMERA) && !asked) {
            asked = true
            ask()
        } else {
            open()
        }
    }

    override fun onHide() {
        visible = false
        stopRecording()
        displays.unregisterDisplayListener(this)
        main.removeCallbacks(refreshSensors)
        sensors.stop()
        provider?.unbindAll()
        ui.overlay.show(null, null)
    }

    private fun open() {
        val camera = granted(Manifest.permission.CAMERA)
        ui.empty.visibility = if (camera) View.GONE else View.VISIBLE
        sensors.start()
        main.removeCallbacks(refreshSensors)
        refreshSensors.run()
        refreshShare()
        if (!camera) return hud.message("Kamera izni yok")
        if (app.engine != null) hud.message("Kamera açılıyor")
        val future = ProcessCameraProvider.getInstance(app)
        future.addListener({
            if (!visible || app.isDestroyed) return@addListener
            try {
                provider = future.get()
                bind(future.get())
            } catch (e: Exception) {
                Log.e("MapTheGap", "Kamera açılamadı", e)
                hud.message("Kamera açılamadı")
            }
        }, { main.post(it) }) // getMainExecutor Android 8'de yok
    }

    private fun bind(p: ProcessCameraProvider) {
        // İki kullanım da 16:9: önizleme ile analiz aynı görüş alanını görür, kutular kaymaz
        val ratio = AspectRatioStrategy(AspectRatio.RATIO_16_9, AspectRatioStrategy.FALLBACK_RULE_AUTO)
        val rotation = app.windowManager.defaultDisplayRotation()
        val pv = Preview.Builder().setTargetRotation(rotation).setResolutionSelector(ResolutionSelector.Builder().setAspectRatioStrategy(ratio).build()).build()
        // Ağ girişi 640x384: daha büyük kare yalnız küçültme işi ekler
        val an = ImageAnalysis.Builder()
            .setTargetRotation(rotation)
            .setResolutionSelector(ResolutionSelector.Builder().setAspectRatioStrategy(ratio)
                .setResolutionStrategy(ResolutionStrategy(Size(640, 360), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER)).build())
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
            .setOutputImageRotationEnabled(true)
            .build()
        an.setAnalyzer(app.worker, ::analyze)
        p.unbindAll()
        val selector = if (p.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) CameraSelector.DEFAULT_BACK_CAMERA else CameraSelector.DEFAULT_FRONT_CAMERA
        p.bindToLifecycle(app, selector, pv, an)
        pv.surfaceProvider = ui.preview.surfaceProvider
        preview = pv
        analysis = an
    }

    private fun analyze(image: ImageProxy) {
        val engine = app.engine
        if (engine == null || !visible) return image.close()
        try {
            val ts = image.imageInfo.timestamp / 1_000_000
            val w = image.width
            val h = image.height
            if (argb.size < w * h) argb = IntArray(w * h)
            image.use { rgbaToArgb(it.planes[0].buffer, it.planes[0].rowStride, w, h, argb) }
            val r = engine.infer(argb, w, h, useTemporalFilter = true, tsMs = ts)
            val rate = fps.tick()
            val fix = sensors.location
            recorder?.add(r, sensors.takePeak(), fix)
            // Hasar görülen ve konumu bilinen kare oturum geçmişine ve haritaya, en çok üç saniyede bir
            if (r.damages.isNotEmpty() && fix != null && Session.takeLiveSlot()) {
                val frame = Bitmap.createBitmap(argb, 0, w, w, h, Bitmap.Config.ARGB_8888)
                Session.record("Kamera", frame, r, fix)
                frame.recycle()
            }
            app.runOnUiThread {
                if (!visible) return@runOnUiThread
                hud.show(r, rate)
                ui.overlay.show(app.renderer, r)
            }
        } catch (e: Exception) {
            Log.e("MapTheGap", "Kare işlenemedi", e)
        }
    }

    private val refreshSensors = object : Runnable {
        override fun run() {
            val l = sensors.location
            ui.impact.text = if (sensors.hasImpactSensor) "${Labels.num(sensors.peakG)} g" else "sensör yok"
            ui.speed.text = l?.speedKmh?.let { "${Labels.num(it, 0)} km/sa" } ?: "– km/sa"
            ui.location.text = when {
                !sensors.locationAllowed -> "izin yok"
                l == null -> "aranıyor"
                else -> String.format(Labels.TR, "%.4f\n%.4f", l.lat, l.lon)
            }
            main.postDelayed(this, 200)
        }
    }

    private fun startRecording() {
        if (!granted(Manifest.permission.CAMERA)) return app.toast("Kayıt için kamera izni gerekli")
        if (app.engine == null) return app.toast(app.getString(R.string.loading))
        try {
            sensors.takePeak()
            recorder = RideRecorder(folder())
            ui.record.setText(R.string.record_stop)
            refreshShare()
        } catch (e: Exception) {
            app.toast("Kayıt başlatılamadı: ${e.message}")
        }
    }

    private fun stopRecording() {
        val r = recorder ?: return
        recorder = null
        ui.record.setText(R.string.record_start)
        try {
            r.close()
            app.toast("Kaydedildi: ${r.file.name}")
        } catch (e: Exception) {
            app.toast("Kayıt kapatılamadı: ${e.message}")
        }
        refreshShare()
    }

    /** Dosya yolları res/xml/file_paths.xml ile aynı olmalı. */
    private fun folder(): File = app.getExternalFilesDir("surusler") ?: app.filesDir.resolve("surusler")

    /** Adlar tarihle başladığı için en büyük ad en yeni kayıttır; önceki açılışlardan kalan kayıt da paylaşılabilir. */
    private fun lastRide(): File? = folder().listFiles { f -> f.extension == "jsonl" && f.length() > 0 }?.maxByOrNull { it.name }

    private fun refreshShare() {
        ui.share.visibility = if (recorder == null && lastRide() != null) View.VISIBLE else View.GONE
    }

    /** Sistemin paylaşım menüsü: dosyayı seçilen uygulama okur, bu uygulamanın internet izni yoktur. */
    private fun shareLast() {
        val file = lastRide() ?: return refreshShare()
        try {
            val uri = FileProvider.getUriForFile(app, "${app.packageName}.files", file)
            val send = Intent(Intent.ACTION_SEND).setType("application/octet-stream").putExtra(Intent.EXTRA_STREAM, uri).putExtra(Intent.EXTRA_SUBJECT, file.name)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            send.clipData = ClipData.newRawUri(file.name, uri)
            app.startActivity(Intent.createChooser(send, file.name))
        } catch (e: Exception) {
            Log.e("MapTheGap", "Kayıt paylaşılamadı", e)
            app.toast("Kayıt paylaşılamadı: ${e.message}")
        }
    }

    override fun onDisplayChanged(displayId: Int) { // yatay -> ters yatay geçişi onConfigurationChanged üretmez
        val r = app.windowManager.defaultDisplayRotation()
        preview?.targetRotation = r
        analysis?.targetRotation = r
    }

    override fun onDisplayAdded(displayId: Int) = Unit
    override fun onDisplayRemoved(displayId: Int) = Unit

    override fun onConfigurationChanged(config: Configuration) {
        onDisplayChanged(0)
        ui.overlay.show(null, null) // eski yöndeki kutular yeni yönde bir kare bile görünmesin
        ui.hud.applyWidth()
    }
}

@Suppress("DEPRECATION")
fun android.view.WindowManager.defaultDisplayRotation() = defaultDisplay.rotation

/** Etkinlik yeniden kurulmadığı için yönle değişen genişlik elle uygulanır. */
fun com.mapthegap.app.databinding.ViewHudBinding.applyWidth() {
    root.layoutParams = FrameLayout.LayoutParams(root.resources.getDimensionPixelSize(R.dimen.hud_width), FrameLayout.LayoutParams.WRAP_CONTENT)
}
