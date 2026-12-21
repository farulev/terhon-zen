package com.phoneuse.ui.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import com.phoneuse.R

/** Real recorded soundscapes (CC0 / public domain, see LICENSES/sounds.md), looped gaplessly by chaining two
 *  MediaPlayers with setNextMediaPlayer. Index 1..12 of OrganismSound.SOUNDS; 0 is the branded WebView sound. */
object AmbientLoops {
    private val RES = intArrayOf(0, R.raw.ambient_bowl, R.raw.ambient_bell, R.raw.ambient_rain, R.raw.ambient_pink, R.raw.ambient_white, R.raw.ambient_cafe,
        R.raw.ambient_storm, R.raw.ambient_ocean, R.raw.ambient_fire, R.raw.ambient_forest, R.raw.ambient_stream, R.raw.ambient_brown)
    private val main = Handler(Looper.getMainLooper())
    private var current: MediaPlayer? = null
    private var next: MediaPlayer? = null
    private var kind = 0
    private var volume = 0f
    private var app: Context? = null

    private val attrs = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()

    private fun create(c: Context, k: Int): MediaPlayer? = runCatching {
        val afd = c.resources.openRawResourceFd(RES[k]) ?: return null
        MediaPlayer().apply {
            setAudioAttributes(attrs)
            afd.use { setDataSource(it.fileDescriptor, it.startOffset, it.length) }
            prepare()
            setVolume(volume, volume)
        }
    }.getOrNull()

    private fun chain(c: Context, from: MediaPlayer) {
        val n = create(c, kind) ?: return
        next = n
        from.setNextMediaPlayer(n)
        from.setOnCompletionListener { done ->
            if (current === done) {
                current = n
                done.release()
                chain(c, n)
            }
        }
    }

    private val fade = object : Runnable {
        override fun run() {
            if (current == null) return
            volume = (volume + 0.04f).coerceAtMost(1f)
            current?.setVolume(volume, volume); next?.setVolume(volume, volume)
            if (volume < 1f) main.postDelayed(this, 60)
        }
    }

    fun start(c: Context, k: Int) {
        if (k !in 1 until RES.size) return
        stop()
        val ctx = c.applicationContext
        app = ctx; kind = k; volume = 0f
        val p = create(ctx, k) ?: return
        current = p
        p.start()
        chain(ctx, p)
        main.post(fade)
    }

    fun stop() {
        main.removeCallbacks(fade)
        current?.let { runCatching { it.setOnCompletionListener(null); it.stop() }; it.release() }
        next?.let { runCatching { it.release() } }
        current = null; next = null
    }
}
