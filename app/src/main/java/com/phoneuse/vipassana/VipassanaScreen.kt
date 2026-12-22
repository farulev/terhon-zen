package com.phoneuse.vipassana

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.phoneuse.app.AppGraph
import com.phoneuse.app.ThemeMode
import com.phoneuse.ui.chat.SceneHost
import com.phoneuse.ui.chat.TerhonNavIcon
import com.phoneuse.ui.chat.glass
import com.phoneuse.ui.theme.PuIcons
import com.phoneuse.ui.voice.HeartbeatLogo
import com.phoneuse.ui.voice.OrganismSound
import com.phoneuse.ui.voice.ScienceAudioEngine
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

data class VipassanaMsg(val id: Long, val user: Boolean, val text: String)

@Composable
fun VipassanaAppRoot(darkTheme: Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ru = com.phoneuse.i18n.Lang.tag == "ru"
    val prefs = remember(context) { context.getSharedPreferences("terhon_vipassana_prefs", Context.MODE_PRIVATE) }

    LaunchedEffect(Unit) {
        TerhonProManager.ensureLoaded(context.applicationContext)
        OrganismSound.volume(context.applicationContext)
        VipassanaOfflineAi.ensureReady(context.applicationContext)
    }

    var immersive by remember { mutableStateOf(false) }
    val aiState by VipassanaOfflineAi.state.collectAsState()
    var aiDownloadDismissed by remember { mutableStateOf(false) }
    var lastAskedPrompt by remember { mutableStateOf<String?>(null) }
    var glassMenuOpen by remember { mutableStateOf(false) }
    var voiceOpen by remember { mutableStateOf(false) }
    var plusMenuOpen by remember { mutableStateOf(false) }
    var bellEnabled by remember { mutableStateOf(prefs.getBoolean("timer_bell_enabled", true)) }

    var messages by remember { mutableStateOf<List<VipassanaMsg>>(emptyList()) }
    var input by remember { mutableStateOf("") }
    var thinking by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    // Meditation timer state
    var timerTotalMin by remember { mutableIntStateOf(0) }
    var timerRemainingSec by remember { mutableIntStateOf(0) }

    fun applyTimer(mins: Int) {
        timerTotalMin = mins
        timerRemainingSec = mins * 60
        if (mins > 0 && bellEnabled) {
            ScienceAudioEngine.playIntervalBell()
        }
    }

    LaunchedEffect(timerTotalMin, timerRemainingSec) {
        if (timerTotalMin > 0 && timerRemainingSec > 0) {
            delay(1000)
            timerRemainingSec -= 1
            if (timerRemainingSec == 0) {
                OrganismSound.fadeOutAndDisable(context) {
                    if (bellEnabled) ScienceAudioEngine.playIntervalBell()
                }
                timerTotalMin = 0
            }
        }
    }

    // Pro activation banner auto-dismiss
    val proBanner = TerhonProManager.activationBanner.value
    LaunchedEffect(proBanner) {
        if (proBanner != null) {
            delay(3500)
            TerhonProManager.clearBanner()
        }
    }

    var toastText by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    var toastTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(toastTick) {
        if (toastTick > 0) {
            delay(1800)
            toastText = null
        }
    }

    // Inline dictation mic
    var dictating by remember { mutableStateOf(false) }
    var hasMicPerm by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }
    val micPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasMicPerm = granted
    }
    val speechRec = remember { if (SpeechRecognizer.isRecognitionAvailable(context)) SpeechRecognizer.createSpeechRecognizer(context) else null }
    DisposableEffect(Unit) { onDispose { runCatching { speechRec?.destroy() } } }

    fun startDictation() {
        if (!hasMicPerm) { micPermLauncher.launch(Manifest.permission.RECORD_AUDIO); return }
        val sr = speechRec ?: return
        dictating = true
        OrganismSound.recording.value = true
        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { dictating = false; OrganismSound.recording.value = false }
            override fun onError(error: Int) { dictating = false; OrganismSound.recording.value = false }
            override fun onResults(results: Bundle?) {
                dictating = false
                OrganismSound.recording.value = false
                val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim().orEmpty()
                if (spoken.isNotBlank()) input = if (input.isBlank()) spoken else input + " " + spoken
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (ru) "ru-RU" else "en-US")
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        }
        runCatching { sr.startListening(intent) }
    }

    fun sendPrompt(rawText: String) {
        val q = rawText.trim()
        if (q.isBlank() || thinking) return
        lastAskedPrompt = q
        input = ""
        immersive = false
        plusMenuOpen = false
        val userMsg = VipassanaMsg(System.nanoTime(), true, q)
        val nextList = messages + userMsg
        messages = nextList
        thinking = true
        OrganismSound.working.value = true
        scope.launch {
            try {
                val turns = nextList.dropLast(1).map { VipassanaOfflineAi.ChatTurn(it.user, it.text) }
                val reply = VipassanaOfflineAi.ask(context, q, turns, "brain")
                val finalList = messages + VipassanaMsg(System.nanoTime(), false, reply)
                messages = finalList
                if (finalList.isNotEmpty()) listState.animateScrollToItem(finalList.lastIndex)
            } finally {
                thinking = false
                OrganismSound.working.value = false
            }
        }
    }

    val sceneOn = OrganismSound.scene(context)
    val soundPlaying = OrganismSound.enabled(context) && !OrganismSound.silentMode(context)
    val silentOn = OrganismSound.silentMode(context)
    val currentScape = OrganismSound.scape(context)
    var showHeadphonesHint by remember { mutableStateOf(false) }
    val requiresHeadphones = !silentOn && OrganismSound.SOUNDS[currentScape.coerceIn(0, OrganismSound.SOUNDS.lastIndex)].requiresHeadphones
    LaunchedEffect(currentScape, silentOn) {
        if (requiresHeadphones) {
            showHeadphonesHint = true
            delay(3500)
            showHeadphonesHint = false
        } else {
            showHeadphonesHint = false
        }
    }
    val accent = Color(0xFFF69915)

    SceneHost(on = sceneOn, modifier = Modifier.fillMaxSize()) {
        val bg = if (sceneOn) Color.Transparent else if (darkTheme) Color(0xFF000000) else Color(0xFFF7F4EF)
        val ink = if (sceneOn || darkTheme) Color.White else Color(0xFF1A1612)
        val inkSub = if (sceneOn || darkTheme) Color(0xFFBBA894) else Color(0xFF6B5E50)
        val hThresh = with(LocalDensity.current) { 64.dp.toPx() }
        val vThresh = with(LocalDensity.current) { 80.dp.toPx() }

        Box(
            Modifier
                .fillMaxSize()
                .background(bg)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .pointerInput(messages.isEmpty(), sceneOn, glassMenuOpen) {
                    if (messages.isNotEmpty() || glassMenuOpen) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        var dx = 0f
                        var dy = 0f
                        while (true) {
                            val ev = awaitPointerEvent(PointerEventPass.Initial)
                            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                            dx = ch.position.x - down.position.x
                            dy = ch.position.y - down.position.y
                            if (!ch.pressed) break
                        }
                        when {
                            // Swipe left / right: switch soundscape & show its exact 1-to-1 matching photo
                            abs(dx) > hThresh && abs(dx) > abs(dy) * 1.35f -> {
                                val next = OrganismSound.stripStep(OrganismSound.scape(context), dx < 0, TerhonProManager.isPro.value)
                                OrganismSound.setSilentMode(context, false)
                                OrganismSound.setScape(context, next)
                                if (!OrganismSound.enabled(context)) OrganismSound.setEnabled(context, true)
                                toastText = Triple(OrganismSound.header(next), OrganismSound.soundName(next), "")
                                toastTick++
                            }
                            // Swipe up: first turns ON scene backdrop, second opens Minimalist Menu
                            dy < -vThresh && abs(dy) > abs(dx) * 1.4f -> {
                                if (!OrganismSound.scene(context)) {
                                    OrganismSound.setScene(context, true)
                                    val sc = OrganismSound.scape(context)
                                    toastText = Triple(OrganismSound.header(sc), OrganismSound.soundName(sc), "")
                                    toastTick++
                                } else {
                                    immersive = false
                                    glassMenuOpen = true
                                }
                            }
                            // Swipe down: turns OFF scene backdrop (when menu is closed)
                            dy > vThresh && abs(dy) > abs(dx) * 1.4f -> {
                                if (OrganismSound.scene(context)) {
                                    OrganismSound.setScene(context, false)
                                }
                            }
                        }
                    }
                },
        ) {
            // Tap on open screen toggles Immersive Mode
            if (messages.isEmpty()) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            plusMenuOpen = false
                            immersive = !immersive
                        },
                )
            }

            Column(Modifier.fillMaxSize()) {
                // ULTRA-CLEAN TOP BAR (matches v1.0.4: only top-right voice icon, plus tiny countdown ONLY when timer runs)
                AnimatedVisibility(visible = !immersive, enter = fadeIn(), exit = fadeOut()) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (messages.isNotEmpty()) {
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(18.dp))
                                    .glass(RoundedCornerShape(18.dp))
                                    .clickable { messages = emptyList() }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text(if (ru) "← Медитация" else "← Meditate", color = ink, fontSize = 13.sp)
                            }
                        } else if (timerTotalMin > 0 && timerRemainingSec > 0) {
                            Text(
                                String.format("%02d:%02d", timerRemainingSec / 60, timerRemainingSec % 60),
                                color = accent,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { glassMenuOpen = true }
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        TerhonNavIcon("voice", if (ru) "Голосовой чат" else "Voice chat") {
                            plusMenuOpen = false
                            voiceOpen = true
                        }
                    }
                }

                // Temporary Pro Activation Confirmation Banner
                AnimatedVisibility(visible = proBanner != null, enter = fadeIn(), exit = fadeOut()) {
                    proBanner?.let { bannerMsg ->
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 4.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(accent.copy(alpha = 0.22f))
                                .border(0.8.dp, accent, RoundedCornerShape(16.dp))
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(bannerMsg, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }

                // CENTER AREA: Golden Organism Emblem OR Offline Chat Stream
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    if (messages.isEmpty()) {
                        val pulse = rememberInfiniteTransition(label = "orgPulse")
                        val idleBreath by pulse.animateFloat(
                            0f, 1f,
                            infiniteRepeatable(tween(4200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                            label = "idleBreath",
                        )
                        val isBreathPacer = ScienceAudioEngine.Mode.fromScape(currentScape)?.isBreathPacer == true && soundPlaying
                        val liveBreath = if (isBreathPacer) ScienceAudioEngine.breathLevel.floatValue else if (soundPlaying) idleBreath else 0.15f
                        val organismScale = 0.92f + 0.14f * liveBreath

                        Column(
                            Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                Modifier
                                    .size(152.dp)
                                    .scale(organismScale)
                                    .clip(CircleShape)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                    ) {
                                        val nowOn = OrganismSound.toggle(context)
                                        val sc = OrganismSound.scape(context)
                                        toastText = Triple(
                                            if (nowOn) OrganismSound.loc2("Sound on") else OrganismSound.loc2("Sound off"),
                                            OrganismSound.soundName(sc),
                                            "",
                                        )
                                        toastTick++
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (timerTotalMin > 0 && timerRemainingSec > 0) {
                                    val progress = timerRemainingSec.toFloat() / (timerTotalMin * 60f)
                                    Canvas(Modifier.fillMaxSize()) {
                                        drawArc(
                                            color = accent.copy(alpha = 0.55f),
                                            startAngle = -90f,
                                            sweepAngle = 360f * progress,
                                            useCenter = false,
                                            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
                                        )
                                    }
                                }
                                if (isBreathPacer) {
                                    Canvas(Modifier.fillMaxSize()) {
                                        drawCircle(
                                            color = accent.copy(alpha = 0.14f + 0.28f * liveBreath),
                                            radius = size.minDimension * (0.42f + 0.07f * liveBreath),
                                            style = Stroke(width = 2.dp.toPx()),
                                        )
                                    }
                                }
                                HeartbeatLogo(phase = if (soundPlaying) "thinking" else "idle", modifier = Modifier.size(120.dp))

                            }

                            if (isBreathPacer && ScienceAudioEngine.breathPhaseLabel.value.isNotEmpty()) {
                                Text(
                                    ScienceAudioEngine.breathPhaseLabel.value,
                                    color = ink,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.alpha(0.9f),
                                )
                            } else if (!immersive) {
                                Text(
                                    if (silentOn) (if (ru) "Без звука" else "No Sound") else OrganismSound.soundName(currentScape),
                                    color = ink.copy(alpha = 0.72f),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Normal,
                                )
                            }
                        }

                        androidx.compose.animation.AnimatedVisibility(
                            visible = showHeadphonesHint && toastText == null,
                            enter = fadeIn(tween(350)),
                            exit = fadeOut(tween(500)),
                            modifier = Modifier.align(Alignment.TopCenter).padding(top = 12.dp),
                        ) {
                            Row(
                                Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .glass(RoundedCornerShape(20.dp))
                                    .background(Color(0x9912100E))
                                    .clickable { showHeadphonesHint = false }
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text("🎧", fontSize = 13.sp)
                                Text(
                                    if (ru) "Наденьте наушники" else "Use headphones",
                                    color = Color.White.copy(alpha = 0.94f),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }

                        androidx.compose.animation.AnimatedVisibility(
                            visible = toastText != null,
                            enter = fadeIn(),
                            exit = fadeOut(),
                            modifier = Modifier.align(Alignment.TopCenter).padding(top = 12.dp),
                        ) {
                            toastText?.let { (hdr, title, _) ->
                                Column(
                                    Modifier
                                        .clip(RoundedCornerShape(20.dp))
                                        .glass(RoundedCornerShape(20.dp))
                                        .background(Color(0x9912100E))
                                        .padding(horizontal = 18.dp, vertical = 9.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(hdr.uppercase(), color = accent, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
                                    Text(title, color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                            contentPadding = PaddingValues(top = 8.dp, bottom = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(messages, key = { it.id }) { msg ->
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = if (msg.user) Arrangement.End else Arrangement.Start,
                                ) {
                                    Box(
                                        Modifier
                                            .widthIn(max = 310.dp)
                                            .clip(RoundedCornerShape(20.dp))
                                            .background(
                                                if (msg.user) accent.copy(alpha = 0.24f)
                                                else if (sceneOn || darkTheme) Color(0xCC181410) else Color(0xEEFFFFFF)
                                            )
                                            .border(
                                                0.8.dp,
                                                if (msg.user) accent.copy(alpha = 0.55f) else ink.copy(alpha = 0.14f),
                                                RoundedCornerShape(20.dp),
                                            )
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                    ) {
                                        Text(if (msg.user) AnnotatedString(msg.text) else renderZenMarkdown(msg.text), color = ink, fontSize = 14.5.sp, lineHeight = 21.sp)
                                    }
                                }
                            }
                            if (thinking) {
                                item {
                                    Text(
                                        if (ru) "Размышляю оффлайн..." else "Reflecting offline...",
                                        color = inkSub,
                                        fontSize = 12.5.sp,
                                        modifier = Modifier.padding(start = 6.dp, top = 4.dp),
                                    )
                                }
                            }
                            if (VipassanaOfflineAi.isLiteBuild && !aiState.ready && !aiDownloadDismissed && (aiState.needsDownload || aiState.downloading || aiState.errorEn != null)) {
                                item(key = "offline_ai_download_card") {
                                    Column(
                                        Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(20.dp))
                                            .background(if (sceneOn || darkTheme) Color(0xCC181410) else Color(0xEEFFFFFF))
                                            .border(0.8.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                                            .padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            if (ru) "Локальная ИИ-модель (521 МБ)" else "Offline AI Model (521 MB)",
                                            color = ink,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            if (aiState.downloading) {
                                                if (ru) aiState.statusRu else aiState.statusEn
                                            } else if (aiState.errorEn != null) {
                                                if (ru) (aiState.errorRu ?: aiState.errorEn!!) else aiState.errorEn!!
                                            } else {
                                                if (ru) "Скачайте Qwen 2.5 один раз по Wi-Fi — далее нейросеть работает 100% оффлайн."
                                                else "Download Qwen 2.5 once over Wi-Fi for full neural answers, 100% offline forever."
                                            },
                                            color = if (aiState.errorEn != null && !aiState.downloading) Color(0xFFFF8A80) else inkSub,
                                            fontSize = 12.5.sp,
                                            lineHeight = 18.sp,
                                        )
                                        if (aiState.downloading || aiState.downloadedBytes > 0L) {
                                            Box(
                                                Modifier
                                                    .fillMaxWidth()
                                                    .height(5.dp)
                                                    .clip(RoundedCornerShape(3.dp))
                                                    .background(ink.copy(alpha = 0.14f)),
                                            ) {
                                                Box(
                                                    Modifier
                                                        .fillMaxWidth((aiState.progressPercent.coerceIn(0, 100) / 100f))
                                                        .fillMaxHeight()
                                                        .clip(RoundedCornerShape(3.dp))
                                                        .background(accent),
                                                )
                                            }
                                        }
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            if (aiState.downloading) {
                                                MiniGlassBtn(if (ru) "Отмена" else "Cancel", accent, ink) {
                                                    VipassanaOfflineAi.cancelDownload()
                                                }
                                            } else {
                                                MiniGlassBtn(
                                                    if (aiState.errorEn != null || aiState.downloadedBytes > 0L) {
                                                        if (ru) "Продолжить" else "Resume"
                                                    } else {
                                                        if (ru) "Скачать модель" else "Download AI"
                                                    },
                                                    accent,
                                                    ink,
                                                ) {
                                                    scope.launch {
                                                        val ok = VipassanaOfflineAi.downloadModel(context.applicationContext)
                                                        val pending = lastAskedPrompt
                                                        if (ok && !pending.isNullOrBlank() && !thinking) {
                                                            thinking = true
                                                            try {
                                                                val turns = messages.dropLast(1).map { VipassanaOfflineAi.ChatTurn(it.user, it.text) }
                                                                val reply = VipassanaOfflineAi.ask(context, pending, turns, "brain")
                                                                val updated = messages + VipassanaMsg(System.nanoTime(), false, reply)
                                                                messages = updated
                                                                if (updated.isNotEmpty()) listState.animateScrollToItem(updated.lastIndex)
                                                            } finally {
                                                                thinking = false
                                                            }
                                                        }
                                                    }
                                                }
                                                Text(
                                                    if (ru) "Позже" else "Later",
                                                    color = inkSub,
                                                    fontSize = 12.5.sp,
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .clickable { aiDownloadDismissed = true }
                                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // CLEAN BOTTOM COMPOSER ONLY (ZERO extra buttons above "Ask anything"!)
                AnimatedVisibility(visible = !immersive, enter = fadeIn(), exit = fadeOut()) {
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AnimatedVisibility(visible = plusMenuOpen, enter = fadeIn(), exit = fadeOut()) {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .glass(RoundedCornerShape(20.dp))
                                    .background(if (darkTheme || sceneOn) Color(0xCC14110E) else Color(0xEEFFFFFF))
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                MiniGlassBtn(if (ru) "Меню" else "Menu", accent, ink) {
                                    plusMenuOpen = false
                                    glassMenuOpen = true
                                }
                                MiniGlassBtn(if (ru) "Випассана" else "Vipassana", accent, ink) {
                                    sendPrompt(if (ru) "Проведи короткую сессию випассаны: анапана и сканирование тела." else "Guide me through a brief Vipassana session: Anapana and body scan.")
                                }
                            }
                        }

                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(28.dp))
                                .glass(RoundedCornerShape(28.dp))
                                .background(if (sceneOn) Color.Transparent else if (darkTheme) Color(0xFF141210) else Color(0xFFFFFFFF))
                                .border(0.8.dp, ink.copy(alpha = 0.22f), RoundedCornerShape(28.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .clickable { plusMenuOpen = !plusMenuOpen },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("+", color = ink, fontSize = 22.sp, fontWeight = FontWeight.Light)
                            }

                            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                if (input.isEmpty()) {
                                    Text(
                                        if (ru) "Спроси о медитации" else "Ask anything",
                                        color = inkSub,
                                        fontSize = 15.sp,
                                    )
                                }
                                BasicTextField(
                                    value = input,
                                    onValueChange = { input = it },
                                    textStyle = TextStyle(color = ink, fontSize = 15.sp),
                                    cursorBrush = SolidColor(accent),
                                    singleLine = false,
                                    maxLines = 4,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                    keyboardActions = KeyboardActions(onSend = { sendPrompt(input) }),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }

                            Box(
                                Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(if (dictating) accent.copy(alpha = 0.28f) else Color.Transparent)
                                    .clickable { startDictation() },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(PuIcons.Mic, contentDescription = "Voice input", tint = if (dictating) accent else ink, modifier = Modifier.size(20.dp))
                            }

                            Box(
                                Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(if (input.isNotBlank()) accent else ink.copy(alpha = 0.14f))
                                    .clickable(enabled = input.isNotBlank() && !thinking) { sendPrompt(input) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("↑", color = if (input.isNotBlank()) Color.Black else ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            BackHandler(enabled = glassMenuOpen) { glassMenuOpen = false }

            // Minimalist Glass Menu Sheet
            if (glassMenuOpen) {
                VipassanaGlassMenu(
                    darkTheme = darkTheme,
                    onToggleTheme = {
                        scope.launch {
                            AppGraph.settings.setThemeMode(if (darkTheme) ThemeMode.LIGHT else ThemeMode.DARK)
                        }
                    },
                    selectedTimerMinutes = timerTotalMin,
                    bellEnabled = bellEnabled,
                    onToggleBell = {
                        bellEnabled = it
                        prefs.edit().putBoolean("timer_bell_enabled", it).apply()
                    },
                    onSelectTimerMinutes = { mins -> applyTimer(mins) },
                    onDismiss = { glassMenuOpen = false },
                )
            }

            if (voiceOpen) {
                VipassanaVoiceOverlay(
                    companionMode = "brain",
                    onTranscriptTurn = { u, r ->
                        messages = messages + VipassanaMsg(System.nanoTime(), true, u) + VipassanaMsg(System.nanoTime() + 1, false, r)
                    },
                    onClose = { voiceOpen = false },
                )
            }
        }
    }
}

@Composable
private fun MiniGlassBtn(label: String, accent: Color, ink: Color, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(accent.copy(alpha = 0.16f))
            .border(0.7.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Text(label, color = ink, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

private fun renderZenMarkdown(raw: String): AnnotatedString {
    val clean = raw.replace("\\n", "\n").trim()
    return buildAnnotatedString {
        val lines = clean.split("\n")
        lines.forEachIndexed { lineIdx, origLine ->
            var line = origLine
            var isHeading = false
            val headingMatch = Regex("^#{1,6}\\s+(.*)$").find(line)
            if (headingMatch != null) {
                isHeading = true
                line = headingMatch.groupValues[1]
            }
            if (isHeading) {
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
                    append(line.replace("**", "").replace("*", ""))
                }
            } else {
                var i = 0
                while (i < line.length) {
                    if (i + 1 < line.length && line[i] == '*' && line[i + 1] == '*') {
                        val end = line.indexOf("**", i + 2)
                        if (end > i + 2) {
                            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
                                append(line.substring(i + 2, end))
                            }
                            i = end + 2
                            continue
                        } else {
                            i += 2
                            continue
                        }
                    }
                    if (line[i] == '*' && (i + 1 < line.length && line[i + 1] != ' ')) {
                        val end = line.indexOf('*', i + 1)
                        if (end > i + 1) {
                            withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                                append(line.substring(i + 1, end))
                            }
                            i = end + 1
                            continue
                        }
                    }
                    append(line[i])
                    i++
                }
            }
            if (lineIdx < lines.lastIndex) append("\n")
        }
    }
}
