package com.phoneuse.ui.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.util.Log
import android.webkit.WebChromeClient
import android.webkit.ConsoleMessage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

object OrganismSound {
    val recording = mutableStateOf(false)
    val working = mutableStateOf(false)
    val suppressed = mutableStateOf(false)
    private var webViewGateOpen = false
    private const val WEBVIEW_START_DELAY_MS = 4_000L
    private val enabled = mutableStateOf(false)
    private var initialized = false
    fun enabled(c: Context): Boolean {
        if (!initialized) {
            enabled.value = c.getSharedPreferences("organism_sound", 0).getBoolean("enabled", false)
            initialized = true
        }
        return enabled.value
    }

    data class Scape(val group: String, val name: String, val binaural: Boolean = false, val noteEn: String = "", val noteRu: String = "")

    /** 0..12 = all original Terhon sounds preserved verbatim. 13..20 = new science-backed DSP soundscapes. */
    val SOUNDS = listOf(
        Scape("Terhon", "Organism", noteEn = "Living generative harmonic", noteRu = "Живая генеративная гармония"),
        Scape("Meditation", "Singing bowl", noteEn = "Warm resonant bowl", noteRu = "Резонансная поющая чаша"),
        Scape("Meditation", "Temple bell", noteEn = "Gentle Vipassana bell", noteRu = "Колокол випассаны"),
        Scape("Focus", "Rain", noteEn = "Steady natural rainfall", noteRu = "Ровный дождь для фокуса"),
        Scape("Focus", "Pink noise", noteEn = "Recorded 1/f noise", noteRu = "Записанный розовый шум"),
        Scape("Focus", "White noise", noteEn = "Full-spectrum masking", noteRu = "Белый шум для маскировки"),
        Scape("Focus", "Café", noteEn = "Soft ambient murmur", noteRu = "Мягкий фон кафе"),
        Scape("Popular", "Thunderstorm", noteEn = "Distant rolling thunder", noteRu = "Далёкая гроза"),
        Scape("Popular", "Ocean waves", noteEn = "Rhythmic coastal surf", noteRu = "Ритм океанских волн"),
        Scape("Popular", "Fireplace", noteEn = "Crackling hearth warmth", noteRu = "Потрескивание камина"),
        Scape("Popular", "Forest birds", noteEn = "Dawn woodland chorus", noteRu = "Утренний лес и птицы"),
        Scape("Popular", "Stream", noteEn = "Flowing mountain brook", noteRu = "Горный ручей"),
        Scape("Popular", "Brown noise", noteEn = "Recorded deep rumble", noteRu = "Записанный коричневый шум"),
        // Science-backed real-time stereo DSP soundscapes
        Scape("Vipassana", "Theta 6 Hz", binaural = true, noteEn = "200/206 Hz binaural · Deep meditation", noteRu = "200/206 Гц бинауральный · Глубокая випассана"),
        Scape("Focus", "Alpha 10 Hz", binaural = true, noteEn = "220/230 Hz binaural · Calm alertness", noteRu = "220/230 Гц бинауральный · Спокойный фокус"),
        Scape("Clarity", "Gamma 40 Hz", binaural = true, noteEn = "250/290 Hz binaural · Sustained attention", noteRu = "250/290 Гц бинауральный · Ясность внимания"),
        Scape("Science", "Pink Noise 1/f", noteEn = "Calibrated stereo 1/f · Nervous system calm", noteRu = "Калиброванный стерео 1/f · Снятие напряжения"),
        Scape("Science", "Brown Noise 1/f²", noteEn = "Deep stereo grounding · Anxiety relief", noteRu = "Глубокий стерео 1/f² · Заземление и покой"),
        Scape("Vipassana", "Tibetan Bowl & Bell", noteEn = "136.1 Hz harmonic drone + interval chime", noteRu = "Гармонический дрон 136.1 Гц + колокол"),
        Scape("Breath", "4-7-8 Breathing", noteEn = "4s inhale · 7s hold · 8s exhale pacer", noteRu = "Вдох 4 с · Задержка 7 с · Выдох 8 с"),
        Scape("Breath", "Box Breathing", noteEn = "4-4-4-4 rhythmic nervous system reset", noteRu = "Квадратное дыхание 4-4-4-4"),
    )
    val SCAPES = SOUNDS.map { it.name }
    const val SCIENCE_FIRST = 1
    const val SCIENCE_LAST = 6
    const val POPULAR_FIRST = 7
    const val POPULAR_LAST = 12
    const val DSP_FIRST = 13
    const val DSP_LAST = 20

    /** Smooth circular swipe order across all 21 soundscapes. */
    val STRIP = listOf(0, 13, 14, 15, 18, 19, 20, 16, 17, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12)

    fun side(i: Int) = if (i == 0) 0 else if (i >= DSP_FIRST || i <= SCIENCE_LAST) 1 else -1
    fun stripStep(i: Int, nextForward: Boolean): Int {
        val p = STRIP.indexOf(i).coerceAtLeast(0)
        val nextIdx = (p + if (nextForward) 1 else -1 + STRIP.size) % STRIP.size
        return STRIP[nextIdx]
    }

    private fun ru() = com.phoneuse.i18n.Lang.tag == "ru"
    private val RU = mapOf(
        "Organism" to "Организм",
        "Singing bowl" to "Поющая чаша",
        "Temple bell" to "Храмовый колокол",
        "Rain" to "Дождь",
        "Pink noise" to "Розовый шум",
        "White noise" to "Белый шум",
        "Café" to "Кафе",
        "Thunderstorm" to "Гроза",
        "Ocean waves" to "Океан",
        "Fireplace" to "Камин",
        "Forest birds" to "Лес и птицы",
        "Stream" to "Ручей",
        "Brown noise" to "Коричневый шум",
        "Theta 6 Hz" to "Тета 6 Гц",
        "Alpha 10 Hz" to "Альфа 10 Гц",
        "Gamma 40 Hz" to "Гамма 40 Гц",
        "Pink Noise 1/f" to "Розовый шум 1/f",
        "Brown Noise 1/f²" to "Коричневый шум 1/f²",
        "Tibetan Bowl & Bell" to "Тибетская чаша и колокол",
        "4-7-8 Breathing" to "Дыхание 4-7-8",
        "Box Breathing" to "Квадратное дыхание",
        "Vipassana" to "Випассана",
        "Clarity" to "Ясность",
        "Breath" to "Дыхание",
        "Meditation" to "Медитация",
        "Focus" to "Фокус",
        "Science" to "Наука",
        "Popular" to "Природа",
        "Terhon" to "Terhon",
        "Scene" to "Сцена",
    )
    fun loc2(en: String) = if (ru()) mapOf("Sound on" to "Звук включён", "Sound off" to "Звук выключен")[en] ?: en else en
    fun loc(en: String) = if (ru()) RU[en] ?: en else en
    fun soundName(i: Int) = loc(SOUNDS[i.coerceIn(0, SOUNDS.lastIndex)].name)
    fun note(i: Int): String {
        val s = SOUNDS[i.coerceIn(0, SOUNDS.lastIndex)]
        val base = if (ru()) s.noteRu else s.noteEn
        return if (s.binaural) (if (ru()) "🎧 Наушники · " else "🎧 Headphones · ") + base else base
    }
    fun header(i: Int): String {
        val s = SOUNDS[i.coerceIn(0, SOUNDS.lastIndex)]
        return when {
            i == 0 -> loc("Terhon")
            i >= DSP_FIRST -> loc("Science") + " · " + loc(s.group)
            i <= SCIENCE_LAST -> loc(s.group)
            else -> loc("Popular")
        }
    }
    fun hint() = if (ru()) "← Свайп звуков →   ↑ Сцена и меню" else "← Swipe sounds →   ↑ Scene & menu"

    val scene = mutableStateOf(false)
    private var sceneLoaded = false
    fun scene(c: Context): Boolean {
        if (!sceneLoaded) {
            scene.value = c.getSharedPreferences("organism_sound", 0).getBoolean("scene", false)
            sceneLoaded = true
        }
        return scene.value
    }
    fun setScene(c: Context, on: Boolean) {
        c.getSharedPreferences("organism_sound", 0).edit().putBoolean("scene", on).apply()
        sceneLoaded = true
        scene.value = on
    }
    fun title(i: Int) = SOUNDS[i.coerceIn(0, SOUNDS.lastIndex)].let {
        if (it.group == "Terhon") soundName(i) else header(i) + " · " + soundName(i)
    }
    private val scape = mutableStateOf(-1)
    fun scape(c: Context): Int {
        if (scape.value < 0) scape.value = c.getSharedPreferences("organism_sound", 0).getInt("sound_v3", 13).coerceIn(0, SOUNDS.lastIndex)
        return scape.value
    }
    fun setScape(c: Context, i: Int) {
        val v = ((i % SOUNDS.size) + SOUNDS.size) % SOUNDS.size
        c.getSharedPreferences("organism_sound", 0).edit().putInt("sound_v3", v).apply()
        scape.value = v
    }
    fun toggle(c: Context): Boolean { val v = !enabled(c); setEnabled(c, v); return v }
    fun setEnabled(c: Context, value: Boolean) {
        c.getSharedPreferences("organism_sound", 0).edit().putBoolean("enabled", value).apply()
        initialized = true
        enabled.value = value
    }

    @Composable fun Ambience() {
        val working = this.working.value
        val muted = suppressed.value
        val context = LocalContext.current
        val owner = remember { androidx.lifecycle.ProcessLifecycleOwner.get() }
        var foreground by remember(owner) { mutableStateOf(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) }
        DisposableEffect(owner) {
            val obs = LifecycleEventObserver { _, _ -> foreground = owner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) }
            owner.lifecycle.addObserver(obs)
            onDispose { owner.lifecycle.removeObserver(obs) }
        }
        val on = enabled(context)
        val audio = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
        val allowed = on && !muted && foreground && !recording.value
        if (!allowed) {
            LaunchedEffect(Unit) { AmbientLoops.stop(); ScienceAudioEngine.stop() }
            return
        }
        var focus by remember { mutableStateOf(false) }
        val request = remember(audio) {
            AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setOnAudioFocusChangeListener { change -> focus = change == AudioManager.AUDIOFOCUS_GAIN }
                .build()
        }
        LaunchedEffect(request, focus) {
            while (!focus) {
                if (audio.mode == AudioManager.MODE_NORMAL && audio.activeRecordingConfigurations.isEmpty()) {
                    focus = audio.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
                }
                if (!focus) kotlinx.coroutines.delay(1500)
            }
        }
        DisposableEffect(request) { onDispose { audio.abandonAudioFocusRequest(request) } }
        if (!focus) return
        val kind = scape(context)
        val dspMode = ScienceAudioEngine.Mode.fromScape(kind)
        if (dspMode != null) {
            DisposableEffect(dspMode) {
                AmbientLoops.stop()
                ScienceAudioEngine.start(dspMode)
                onDispose { ScienceAudioEngine.stop() }
            }
            return
        }
        if (kind in 1..12) {
            DisposableEffect(kind) {
                ScienceAudioEngine.stop()
                AmbientLoops.start(context, kind)
                onDispose { AmbientLoops.stop() }
            }
            return
        }
        val currentMode by rememberUpdatedState(if (working) "thinking" else "idle")
        var ready by remember { mutableStateOf(false) }
        var generation by remember { mutableStateOf(0) }
        if (generation > 3) return
        var webAllowed by remember { mutableStateOf(webViewGateOpen) }
        LaunchedEffect(Unit) {
            if (!webAllowed) {
                kotlinx.coroutines.delay(WEBVIEW_START_DELAY_MS)
                webViewGateOpen = true
                webAllowed = true
            }
        }
        if (!webAllowed) return
        val web = remember(generation) {
            WebView(context.applicationContext).apply {
                settings.javaScriptEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.blockNetworkLoads = true
                webChromeClient = object : WebChromeClient() {
                    override fun onConsoleMessage(message: ConsoleMessage): Boolean {
                        if (message.message().startsWith("TERHON_SONIC")) Log.i("TerhonSonic", message.message())
                        return true
                    }
                }
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView, url: String) { ready = true }
                    override fun onRenderProcessGone(view: WebView, detail: android.webkit.RenderProcessGoneDetail): Boolean {
                        ready = false
                        (view.parent as? android.view.ViewGroup)?.removeView(view)
                        view.destroy()
                        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ generation++ }, 3000)
                        return true
                    }
                }
                val html = context.assets.open("terhon_sonic/sonic.html").bufferedReader().use { it.readText() }
                loadDataWithBaseURL("https://appassets.androidplatform.net/", html, "text/html", "UTF-8", null)
            }
        }
        key(generation) { AndroidView(factory = { web }, modifier = Modifier.size(1.dp)) }
        LaunchedEffect(web, ready, currentMode) {
            if (ready) web.evaluateJavascript("window.terhonStart && window.terhonStart('" + currentMode + "');", null)
        }
        DisposableEffect(web) {
            onDispose {
                runCatching {
                    web.evaluateJavascript("window.terhonStop && window.terhonStop();", null)
                    (web.parent as? android.view.ViewGroup)?.removeView(web)
                    web.destroy()
                }
            }
        }
    }
}