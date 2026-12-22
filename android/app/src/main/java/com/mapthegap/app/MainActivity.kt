package com.mapthegap.app

import android.content.res.Configuration
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import com.mapthegap.app.databinding.ActivityMainBinding
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/** Sekmelerden biri. onShow/onHide: görünür olma veya uygulamanın öne gelip arkaya gitmesi. */
interface Screen {
    val view: View
    fun onEngineReady() = Unit
    fun onShow() = Unit
    fun onHide() = Unit
    fun onDestroy() = Unit
    fun onConfigurationChanged(config: Configuration) = Unit
}

class MainActivity : ComponentActivity() {
    private lateinit var ui: ActivityMainBinding
    private lateinit var screens: List<Screen>
    private lateinit var tabs: List<View>
    private var current = 0
    private var started = false

    /** Model yükleme, kamera kareleri ve fotoğraf işleri. */
    val worker: ExecutorService = Executors.newSingleThreadExecutor()

    @Volatile var engine: RoadEngine? = null
        private set
    var renderer: OverlayRenderer? = null
        private set

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        ui = ActivityMainBinding.inflate(layoutInflater)
        setContentView(ui.root)
        screens = listOf(CameraScreen(this), VideoScreen(this), PhotoScreen(this), MapScreen(this))
        screens.forEach { ui.content.addView(it.view) }
        tabs = listOf(ui.tabCamera, ui.tabVideo, ui.tabPhoto, ui.tabMap)
        tabs.forEachIndexed { i, t -> t.setOnClickListener { select(i) } }
        current = savedInstanceState?.getInt(TAB) ?: 0
        showCurrent()
        worker.execute {
            try {
                val t0 = System.nanoTime()
                val e = RoadEngine.create(applicationContext)
                engine = e
                Log.i("MapTheGap", "Çıkarım: ${e.backend}; ${(System.nanoTime() - t0) / 1_000_000} ms'de hazır")
                runOnUiThread {
                    if (isDestroyed) return@runOnUiThread
                    renderer = OverlayRenderer(this, e.hiddenSigns)
                    screens.forEach(Screen::onEngineReady)
                }
            } catch (t: Throwable) {
                Log.e("MapTheGap", "Model yüklenemedi", t)
                toast("Model yüklenemedi: ${t.message}")
            }
        }
    }

    private fun select(i: Int) {
        if (i == current) return
        screens[current].onHide()
        current = i
        showCurrent()
        if (started) screens[i].onShow()
    }

    private fun showCurrent() {
        tabs.forEachIndexed { i, t -> t.isSelected = i == current }
        screens.forEachIndexed { i, s -> s.view.visibility = if (i == current) View.VISIBLE else View.GONE }
    }

    override fun onStart() {
        super.onStart()
        started = true
        screens[current].onShow()
    }

    override fun onStop() {
        started = false
        screens[current].onHide()
        super.onStop()
    }

    override fun onDestroy() {
        screens.forEach(Screen::onDestroy)
        worker.execute { engine?.close(); engine = null } // sıradaki işler bitince
        worker.shutdown()
        super.onDestroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(TAB, current)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        screens.forEach { it.onConfigurationChanged(newConfig) }
    }

    fun toast(s: String) = runOnUiThread { Toast.makeText(applicationContext, s, Toast.LENGTH_LONG).show() }

    private companion object {
        const val TAB = "tab"
    }
}
