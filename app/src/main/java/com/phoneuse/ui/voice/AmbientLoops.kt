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
    private val RES = intArrayOf(
        0, R.raw.ambient_bowl, R.raw.ambient_bell, R.raw.ambient_rain, R.raw.ambient_pink,
        R.raw.ambient_white, R.raw.ambient_cafe, R.raw.ambient_storm, R.raw.ambient_ocean,
        R.raw.ambient_fire, R.raw.ambient_forest, R.raw.ambient_stream, R.raw.ambient_brown,
    )
    private val main = Handler(Looper.getMainLooper())
    private var current: MediaPlayer? = null
    private var next: MediaPlayer? = null
    private var kind = 0
    private var currentGain = 0f
    @Volatile private var targetVolume = OrganismSound.DEFAULT_VOLUME
    private var fadingOut = false

    private val attrs = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()

    fun setMasterVolume(vol: Float) {
        val v = vol.coerceIn(0f, 1f)
        targetVolume = v
        main.post {
            if (!fadingOut && current != null) {
                currentGain = v
                runCatching { current?.setVolume(v, v) }
                runCatching { next?.setVolume(v, v) }
            }
        }
    }

    private fun create(c: Context, k: Int): MediaPlayer? = runCatching {
        val afd = c.resources.openRawResourceFd(RES[k]) ?: return null
        MediaPlayer().apply {
            setAudioAttributes(attrs)
            afd.use { setDataSource(it.fileDescriptor, it.startOffset, it.length) }
            prepare()
            setVolume(currentGain, currentGain)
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

    private val fadeIn = object : Runnable {
        override fun run() {
            if (current == null || fadingOut) return
            val step = (targetVolume / 25f).coerceAtLeast(0.01f)
            currentGain = (currentGain + step).coerceAtMost(targetVolume)
            runCatching { current?.setVolume(currentGain, currentGain) }
            runCatching { next?.setVolume(currentGain, currentGain) }
            if (currentGain < targetVolume - 0.001f) main.postDelayed(this, 60)
        }
    }

    private var onFadeOutDone: (() -> Unit)? = null
    private val fadeOut = object : Runnable {
        override fun run() {
            if (current == null) {
                fadingOut = false
                onFadeOutDone?.invoke()
                onFadeOutDone = null
                return
            }
            val step = (targetVolume / 30f).coerceAtLeast(0.015f)
            currentGain = (currentGain - step).coerceAtLeast(0f)
            runCatching { current?.setVolume(currentGain, currentGain) }
            runCatching { next?.setVolume(currentGain, currentGain) }
            if (currentGain > 0.001f) {
                main.postDelayed(this, 60)
            } else {
                val cb = onFadeOutDone
                onFadeOutDone = null
                stop()
                cb?.invoke()
            }
        }
    }

    fun start(c: Context, k: Int, masterVolume: Float = targetVolume) {
        if (k !in 1 until RES.size) return
        stop()
        targetVolume = masterVolume.coerceIn(0f, 1f)
        fadingOut = false
        val ctx = c.applicationContext
        kind = k
        currentGain = 0f
        val p = create(ctx, k) ?: return
        current = p
        p.start()
        chain(ctx, p)
        main.post(fadeIn)
    }

    fun fadeOutAndStop(onDone: (() -> Unit)? = null) {
        if (current == null) {
            onDone?.invoke()
            return
        }
        main.removeCallbacks(fadeIn)
        fadingOut = true
        onFadeOutDone = onDone
        main.post(fadeOut)
    }

    fun stop() {
        main.removeCallbacks(fadeIn)
        main.removeCallbacks(fadeOut)
        fadingOut = false
        onFadeOutDone = null
        current?.let { runCatching { it.setOnCompletionListener(null); it.stop() }; it.release() }
        next?.let { runCatching { it.release() } }
        current = null
        next = null
    }
}
