package com.kzeo.rgb

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.audiofx.Visualizer
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock

/**
 * Makes the ring follow the music while a chosen app is playing.
 * It reads the loudness from the system audio mix (needs the microphone permission);
 * when that is not available it falls back to a steady simulated beat.
 */
object MusicPlayer {
    @Volatile
    private var playing = false

    @Volatile
    private var level = 0f
    private var peak = 0.05f
    private var silent = 0

    @Volatile
    private var useSim = true
    private var restoreOff = false
    private var viz: Visualizer? = null
    private var thread: HandlerThread? = null
    private var handler: Handler? = null
    private lateinit var app: Context

    fun active(): Boolean = playing

    private val loop = object : Runnable {
        override fun run() {
            if (!playing) return
            if (!NotifPlayer.active()) {
                val now = SystemClock.elapsedRealtime()
                val sim = useSim || silent > 60
                val lv = if (sim) simulated(now) else level
                val color = Effects.renderMusic(
                    Prefs.musicKind(app), Prefs.musicC1(app), Prefs.musicC2(app), lv, now
                )
                LightsBinder.setColor(color, app.packageName)
            }
            handler?.postDelayed(this, 40)
        }
    }

    /** A gentle ~110 bpm pulse used when real audio levels are not available. */
    private fun simulated(now: Long): Float {
        val ph = (now % 545L).toFloat() / 545f
        val k = 1f - ph
        return 0.1f + 0.9f * k * k * k
    }

    @Synchronized
    fun start(ctx: Context) {
        app = ctx.applicationContext
        if (playing) return
        if (thread == null) {
            val t = HandlerThread("valight-music")
            t.start()
            thread = t
            handler = Handler(t.looper)
        }
        playing = true
        handler?.post {
            var waited = 0
            while (playing && !LightsBinder.hasPermission() && waited < 8000) {
                Thread.sleep(200)
                waited += 200
            }
            if (!playing) return@post
            if (!LightsBinder.hasPermission()) {
                Prefs.addNotifLog(app, "music: Shizuku not ready")
                playing = false
                return@post
            }
            restoreOff = !Prefs.alwaysOn(app)
            if (restoreOff) LightsBinder.setMaster(app, true)
            startViz()
            Prefs.addNotifLog(app, "music: playing (" + (if (useSim) "simulated beat" else "audio levels") + ")")
            loop.run()
        }
    }

    @Synchronized
    fun stop() {
        if (!playing) return
        playing = false
        handler?.post {
            stopViz()
            if (!NotifPlayer.active() && restoreOff) {
                LightsBinder.setColor(0, app.packageName)
                LightsBinder.setMaster(app, false)
            }
            Prefs.addNotifLog(app, "music: stopped")
        }
    }

    private fun startViz() {
        useSim = true
        silent = 0
        peak = 0.05f
        level = 0f
        if (app.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) return
        try {
            val v = Visualizer(0)
            v.enabled = false
            v.captureSize = Visualizer.getCaptureSizeRange()[0]
            v.setDataCaptureListener(object : Visualizer.OnDataCaptureListener {
                override fun onWaveFormDataCapture(vz: Visualizer?, wf: ByteArray?, rate: Int) {
                    if (wf == null || wf.isEmpty()) return
                    var sum = 0f
                    for (b in wf) {
                        val x = ((b.toInt() and 0xFF) - 128) / 128f
                        sum += x * x
                    }
                    val rms = Math.sqrt((sum / wf.size).toDouble()).toFloat()
                    if (rms < 0.003f) silent++ else silent = 0
                    peak = Math.max(peak * 0.995f, rms)
                    val target = (rms / Math.max(peak, 0.02f)).coerceIn(0f, 1f)
                    level = Math.max(target, level * 0.88f)
                }

                override fun onFftDataCapture(vz: Visualizer?, fft: ByteArray?, rate: Int) {}
            }, Visualizer.getMaxCaptureRate(), true, false)
            v.enabled = true
            viz = v
            useSim = false
        } catch (e: Throwable) {
            useSim = true
        }
    }

    private fun stopViz() {
        try {
            viz?.enabled = false
            viz?.release()
        } catch (e: Throwable) {
        }
        viz = null
    }
}
