package com.mapthegap.app

import android.content.res.Configuration
import android.graphics.Bitmap
import android.net.Uri
import android.view.View
import android.widget.SeekBar
import androidx.activity.result.contract.ActivityResultContracts
import com.mapthegap.app.databinding.ScreenVideoBinding

class VideoScreen(private val app: MainActivity) : Screen, VideoPlayer.Listener {
    private val ui = ScreenVideoBinding.inflate(app.layoutInflater)
    override val view: View = ui.root
    private val hud = Hud(ui.hud)
    private var player: VideoPlayer? = null
    private var pending: Uri? = null
    private var playing = false
    private var ended = false
    private var dragging = false
    private var durationMs = 0L

    private val picker = app.registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) open(uri) }

    init {
        val pick = View.OnClickListener { picker.launch(arrayOf("video/*")) }
        ui.pick.setOnClickListener(pick)
        ui.change.setOnClickListener(pick)
        ui.play.setOnClickListener {
            if (ended) player?.seekTo(0)
            ended = false
            setPlaying(!playing)
        }
        ui.seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar, progress: Int, fromUser: Boolean) {
                if (fromUser) showTime(progress.toLong())
            }
            override fun onStartTrackingTouch(bar: SeekBar) { dragging = true }
            override fun onStopTrackingTouch(bar: SeekBar) {
                dragging = false
                ended = false
                player?.seekTo(bar.progress.toLong())
            }
        })
    }

    private fun open(uri: Uri) {
        close()
        ui.empty.visibility = View.GONE
        ui.hudBox.visibility = View.VISIBLE
        ui.controls.visibility = View.VISIBLE
        ui.frame.show(null, null)
        val engine = app.engine
        if (engine == null) {
            pending = uri
            hud.message(app.getString(R.string.loading))
            return
        }
        hud.message("Video açılıyor")
        ended = false
        player = VideoPlayer(app, uri, engine, this).also { it.start() }
        setPlaying(true)
    }

    override fun onEngineReady() {
        pending?.let { pending = null; open(it) }
    }

    private fun setPlaying(p: Boolean) {
        playing = p
        player?.setPaused(!p)
        ui.play.setImageResource(if (p) R.drawable.ic_pause else R.drawable.ic_play)
        ui.play.contentDescription = app.getString(if (p) R.string.pause else R.string.play)
    }

    private fun showTime(ms: Long) {
        fun f(v: Long) = "${v / 60000}:${(v / 1000 % 60).toString().padStart(2, '0')}"
        ui.time.text = "${f(ms)} / ${f(durationMs)}"
    }

    override fun onHide() = setPlaying(false)

    override fun onDestroy() = close()

    private fun close() {
        player?.let {
            it.release()
            it.join(2000) // motor kapanmadan önce son kare bitsin
        }
        player = null
    }

    /** Oynatıcıdan gelen bildirim; kapatılmış oynatıcınınki yok sayılır. */
    private fun post(block: () -> Unit) {
        val from = Thread.currentThread()
        app.runOnUiThread { if (from === player && !app.isDestroyed) block() }
    }

    override fun onOpened(durationMs: Long) = post {
        this.durationMs = durationMs
        ui.seek.max = durationMs.toInt()
        showTime(0)
    }

    override fun onFrame(bitmap: Bitmap, result: FrameResult, fps: Float, positionMs: Long) = post {
        ui.frame.show(app.renderer, result, bitmap)
        hud.show(result, fps)
        if (!dragging) {
            ui.seek.progress = positionMs.toInt()
            showTime(positionMs)
        }
    }

    override fun onEnded() = post {
        ended = true
        setPlaying(false)
    }

    override fun onError(message: String) = post {
        app.toast("Video oynatılamadı: $message")
        close()
        ui.hudBox.visibility = View.GONE
        ui.controls.visibility = View.GONE
        ui.empty.visibility = View.VISIBLE
    }

    override fun onConfigurationChanged(config: Configuration) = ui.hud.applyWidth()
}
