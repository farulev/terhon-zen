package com.phoneuse.vipassana

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import com.phoneuse.ui.chat.SceneImages
import com.phoneuse.ui.chat.TerhonNavIcon
import com.phoneuse.ui.chat.glass
import com.phoneuse.ui.theme.PuIcons
import com.phoneuse.ui.theme.pu
import com.phoneuse.ui.voice.HeartbeatLogo
import com.phoneuse.ui.voice.OrganismSound
import com.phoneuse.ui.voice.ScienceAudioEngine
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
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
    var glassMenuOpen by remember { mutableStateOf(false) }
    var timerDialogOpen by remember { mutableStateOf(false) }
    var voiceOpen by remember { mutableStateOf(false) }
    var plusMenuOpen by remember { mutableStateOf(false) }
    var companionMode by remember { mutableStateOf(prefs.getString("companion_mode", "brain") ?: "brain") }
    var historyEnabled by remember { mutableStateOf(prefs.getBoolean("history_enabled", false)) }
    var bellEnabled by remember { mutableStateOf(prefs.getBoolean("timer_bell_enabled", true)) }
    var customTimerMin by remember { mutableIntStateOf(15) }

    // Chat state
    var messages by remember { mutableStateOf<List<VipassanaMsg>>(emptyList()) }
    var input by remember { mutableStateOf("") }
    var thinking by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    var savedSessions by remember { mutableStateOf<List<Pair<String, List<VipassanaMsg>>>>(loadSavedSessions(prefs)) }

    // Meditation timer state (works with ANY sound AND in No Sound mode!)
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
            delay(4000)
            TerhonProManager.clearBanner()
        }
    }

    // Soundscape toast banner & subtle play/pause cue
    var toastText by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    var toastTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(toastTick) {
        if (toastTick > 0) {
            delay(2000)
            toastText = null
        }
    }
    var cueTick by remember { mutableIntStateOf(0) }
    var showPlayPauseCue by remember { mutableStateOf(false) }
    LaunchedEffect(cueTick) {
        if (cueTick > 0) {
            showPlayPauseCue = true
            delay(1200)
            showPlayPauseCue = false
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

    fun persistIfHistoryOn(next: List<VipassanaMsg>) {
        if (!historyEnabled || next.isEmpty()) return
        val title = next.firstOrNull { it.user }?.text?.take(36) ?: "Vipassana"
        val updated = listOf(title to next) + savedSessions.filterNot { it.first == title }.take(14)
        savedSessions = updated
        saveSessions(prefs, updated)
    }

    fun sendPrompt(rawText: String) {
        val q = rawText.trim()
        if (q.isBlank() || thinking) return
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
                val reply = VipassanaOfflineAi.ask(context, q, turns, companionMode)
                val finalList = messages + VipassanaMsg(System.nanoTime(), false, reply)
                messages = finalList
                persistIfHistoryOn(finalList)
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
                .pointerInput(messages.isEmpty(), sceneOn, glassMenuOpen, timerDialogOpen) {
                    if (messages.isNotEmpty() || timerDialogOpen) return@pointerInput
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
                            // Swipe left / right: switch soundscape & advance to next unique photo (zero repeats!)
                            abs(dx) > hThresh && abs(dx) > abs(dy) * 1.35f -> {
                                val next = OrganismSound.stripStep(OrganismSound.scape(context), dx < 0)
                                OrganismSound.setSilentMode(context, false)
                                OrganismSound.setScape(context, next)
                                if (!OrganismSound.enabled(context)) OrganismSound.setEnabled(context, true)
                                SceneImages.nextUniquePhoto()
                                toastText = Triple(OrganismSound.header(next), OrganismSound.soundName(next), OrganismSound.note(next))
                                toastTick++
                            }
                            // Swipe up: first turns ON scene backdrop, second swipe up opens Glass Menu
                            dy < -vThresh && abs(dy) > abs(dx) * 1.4f -> {
                                if (!OrganismSound.scene(context)) {
                                    OrganismSound.setScene(context, true)
                                    val sc = OrganismSound.scape(context)
                                    toastText = Triple(OrganismSound.header(sc), OrganismSound.soundName(sc), if (ru) "Свайп вверх ещё раз — меню" else "Swipe up again for menu")
                                    toastTick++
                                } else {
                                    immersive = false
                                    glassMenuOpen = true
                                }
                            }
                            // Swipe down: closes Glass Menu or turns OFF scene backdrop
                            dy > vThresh && abs(dy) > abs(dx) * 1.4f -> {
                                if (glassMenuOpen) {
                                    glassMenuOpen = false
                                } else if (OrganismSound.scene(context)) {
                                    OrganismSound.setScene(context, false)
                                    val sc = OrganismSound.scape(context)
                                    toastText = Triple("Terhon Zen", OrganismSound.soundName(sc), "")
                                    toastTick++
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
                // TOP BAR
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
                        } else if (TerhonProManager.isPro.value) {
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(accent.copy(alpha = 0.2f))
                                    .border(0.7.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                                    .padding(horizontal = 9.dp, vertical = 4.dp),
                            ) {
                                Text("PRO", color = accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        TerhonNavIcon("voice", if (ru) "Голосовой чат" else "Voice chat") {
                            plusMenuOpen = false
                            voiceOpen = true
                        }
                    }
                }

                // Pro Activation Confirmation Banner
                AnimatedVisibility(visible = proBanner != null, enter = fadeIn(), exit = fadeOut()) {
                    proBanner?.let { bannerMsg ->
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 4.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(accent.copy(alpha = 0.24f))
                                .border(1.dp, accent, RoundedCornerShape(18.dp))
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(bannerMsg, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                // CENTER AREA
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
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            // Central Golden Organism Emblem = Play / Pause control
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
                                        cueTick++
                                        val sc = OrganismSound.scape(context)
                                        toastText = Triple(
                                            if (nowOn) OrganismSound.loc2("Sound on") else OrganismSound.loc2("Sound off"),
                                            OrganismSound.soundName(sc),
                                            if (nowOn) OrganismSound.note(sc) else "",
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
                                            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                                        )
                                    }
                                }
                                HeartbeatLogo(phase = if (soundPlaying) "thinking" else "idle", modifier = Modifier.size(120.dp))

                                androidx.compose.animation.AnimatedVisibility(visible = showPlayPauseCue, enter = fadeIn(), exit = fadeOut()) {
                                    Box(
                                        Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(Color(0x99000000)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Canvas(Modifier.size(20.dp)) {
                                            if (soundPlaying) {
                                                val barW = size.width * 0.24f
                                                drawRoundRect(Color.White, Offset(size.width * 0.18f, 0f), Size(barW, size.height), CornerRadius(4f))
                                                drawRoundRect(Color.White, Offset(size.width * 0.58f, 0f), Size(barW, size.height), CornerRadius(4f))
                                            } else {
                                                val p = Path().apply {
                                                    moveTo(size.width * 0.22f, 0f)
                                                    lineTo(size.width * 0.90f, size.height * 0.5f)
                                                    lineTo(size.width * 0.22f, size.height)
                                                    close()
                                                }
                                                drawPath(p, Color.White)
                                            }
                                        }
                                    }
                                }
                            }

                            // Subtle Breath Pacer phase OR live Meditation Timer countdown
                            if (isBreathPacer && ScienceAudioEngine.breathPhaseLabel.value.isNotEmpty()) {
                                Text(
                                    ScienceAudioEngine.breathPhaseLabel.value,
                                    color = ink,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.alpha(0.92f),
                                )
                            } else if (timerTotalMin > 0 && timerRemainingSec > 0) {
                                val mm = timerRemainingSec / 60
                                val ss = timerRemainingSec % 60
                                Text(
                                    String.format("%02d:%02d", mm, ss) + (if (silentOn) (if (ru) " · Тишина" else " · Silent") else ""),
                                    color = accent,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.clickable { timerDialogOpen = true },
                                )
                            } else if (silentOn) {
                                Text(
                                    if (ru) "Режим без звука" else "No Sound mode",
                                    color = inkSub,
                                    fontSize = 13.sp,
                                )
                            }
                        }

                        // Temporary 2s Soundscape Toast Banner on swipe / play
                        androidx.compose.animation.AnimatedVisibility(
                            visible = toastText != null,
                            enter = fadeIn(),
                            exit = fadeOut(),
                            modifier = Modifier.align(Alignment.TopCenter).padding(top = 12.dp),
                        ) {
                            toastText?.let { (hdr, title, note) ->
                                Column(
                                    Modifier
                                        .clip(RoundedCornerShape(22.dp))
                                        .glass(RoundedCornerShape(22.dp))
                                        .background(Color(0x9912100E))
                                        .padding(horizontal = 18.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(hdr.uppercase(), color = accent, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
                                    Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                    if (note.isNotEmpty()) {
                                        Text(note, color = Color(0xFFD8CFC4), fontSize = 11.5.sp, textAlign = TextAlign.Center)
                                    }
                                }
                            }
                        }
                    } else {
                        // Offline Chat Stream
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
                        }
                    }
                }

                // BOTTOM CONTROLS (Quick Meditation Bar + Composer; hides cleanly in Immersive Mode)
                AnimatedVisibility(visible = !immersive, enter = fadeIn(), exit = fadeOut()) {
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        // First-class Quick Meditation Controls right on the main screen: No Sound | Timer | Next Photo | Menu
                        if (messages.isEmpty()) {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                QuickPill(
                                    label = if (silentOn) (if (ru) "Без звука ✓" else "No Sound ✓") else (if (ru) "Без звука" else "No Sound"),
                                    active = silentOn,
                                    accent = accent,
                                    ink = ink,
                                ) {
                                    val nextSilent = !silentOn
                                    OrganismSound.setSilentMode(context, nextSilent)
                                    toastText = Triple(
                                        OrganismSound.loc2("Silent meditation"),
                                        if (nextSilent) OrganismSound.loc2("No Sound") else OrganismSound.soundName(currentScape),
                                        if (nextSilent) (if (ru) "Тишина активна" else "Complete silence active") else "",
                                    )
                                    toastTick++
                                }

                                val timerLabel = if (timerTotalMin > 0 && timerRemainingSec > 0) {
                                    String.format("%02d:%02d", timerRemainingSec / 60, timerRemainingSec % 60)
                                } else {
                                    if (ru) "Таймер" else "Timer"
                                }
                                QuickPill(
                                    label = timerLabel,
                                    active = timerTotalMin > 0 && timerRemainingSec > 0,
                                    accent = accent,
                                    ink = ink,
                                ) {
                                    timerDialogOpen = true
                                }

                                QuickPill(
                                    label = if (ru) "Фото" else "Photo",
                                    active = false,
                                    accent = accent,
                                    ink = ink,
                                ) {
                                    OrganismSound.setScene(context, true)
                                    SceneImages.nextUniquePhoto()
                                }

                                QuickPill(
                                    label = if (ru) "Звуки и меню" else "Sounds & Menu",
                                    active = false,
                                    accent = accent,
                                    ink = ink,
                                ) {
                                    glassMenuOpen = true
                                }
                            }
                        }

                        // Compact "+" popup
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
                                MiniGlassBtn(if (ru) "Таймер" else "Timer", accent, ink) {
                                    plusMenuOpen = false
                                    timerDialogOpen = true
                                }
                            }
                        }

                        // Clean bottom input pill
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

            // Dedicated Meditation Timer Dialog reachable directly from main screen
            if (timerDialogOpen) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color(0xA6000000))
                        .clickable { timerDialogOpen = false },
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        Modifier
                            .fillMaxWidth(0.9f)
                            .clip(RoundedCornerShape(26.dp))
                            .glass(RoundedCornerShape(26.dp))
                            .background(if (darkTheme) Color(0xF012100E) else Color(0xF5F7F4EF))
                            .border(0.9.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(26.dp))
                            .clickable(enabled = false) {}
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (ru) "Таймер медитации" else "Meditation Timer",
                                color = ink,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                            )
                            if (timerTotalMin > 0 && timerRemainingSec > 0) {
                                Text(
                                    String.format("%02d:%02d", timerRemainingSec / 60, timerRemainingSec % 60),
                                    color = accent,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        // Presets: 5m, 10m, 15m, 20m, 30m, 45m, 60m, ∞
                        val row1 = listOf(5 to "5m", 10 to "10m", 15 to "15m", 20 to "20m")
                        val row2 = listOf(30 to "30m", 45 to "45m", 60 to "60m", 0 to "∞")
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row1.forEach { (m, lbl) ->
                                QuickPill(lbl, timerTotalMin == m, accent, ink, Modifier.weight(1f)) {
                                    applyTimer(m)
                                    timerDialogOpen = false
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row2.forEach { (m, lbl) ->
                                QuickPill(lbl, timerTotalMin == m, accent, ink, Modifier.weight(1f)) {
                                    applyTimer(m)
                                    timerDialogOpen = false
                                }
                            }
                        }
                        // Custom minutes stepper
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(if (ru) "Своё время:" else "Custom:", color = inkSub, fontSize = 13.sp)
                            QuickPill("−1", false, accent, ink) { customTimerMin = (customTimerMin - 1).coerceAtLeast(1) }
                            Text(
                                customTimerMin.toString() + (if (ru) " мин" else " min"),
                                color = ink,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            QuickPill("+1", false, accent, ink) { customTimerMin = (customTimerMin + 1).coerceAtMost(180) }
                            Spacer(Modifier.weight(1f))
                            QuickPill(if (ru) "Старт" else "Start", true, accent, ink) {
                                applyTimer(customTimerMin)
                                timerDialogOpen = false
                            }
                        }
                        // Singing bowl bell toggle
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(if (ru) "Тибетский колокол" else "Singing Bowl Bell", color = ink, fontSize = 13.5.sp)
                                Text(if (ru) "Мягкий удар в начале и конце" else "Gentle chime at start & finish", color = inkSub, fontSize = 11.5.sp)
                            }
                            Switch(
                                checked = bellEnabled,
                                onCheckedChange = {
                                    bellEnabled = it
                                    prefs.edit().putBoolean("timer_bell_enabled", it).apply()
                                },
                                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = accent),
                            )
                        }
                    }
                }
            }

            // Swipe-up Glass Menu Overlay
            if (glassMenuOpen) {
                VipassanaGlassMenu(
                    darkTheme = darkTheme,
                    onToggleTheme = {
                        scope.launch {
                            AppGraph.settings.setThemeMode(if (darkTheme) ThemeMode.LIGHT else ThemeMode.DARK)
                        }
                    },
                    companionMode = companionMode,
                    onSelectCompanionMode = {
                        companionMode = it
                        prefs.edit().putString("companion_mode", it).apply()
                    },
                    selectedTimerMinutes = timerTotalMin,
                    bellEnabled = bellEnabled,
                    onToggleBell = {
                        bellEnabled = it
                        prefs.edit().putBoolean("timer_bell_enabled", it).apply()
                    },
                    onSelectTimerMinutes = { mins -> applyTimer(mins) },
                    historyEnabled = historyEnabled,
                    onToggleHistory = { enabled ->
                        historyEnabled = enabled
                        prefs.edit().putBoolean("history_enabled", enabled).apply()
                        if (!enabled) {
                            savedSessions = emptyList()
                            prefs.edit().remove("saved_sessions_json").apply()
                        }
                    },
                    savedSessions = savedSessions.mapIndexed { idx, pair -> pair.first to idx },
                    onOpenSavedSession = { idx ->
                        savedSessions.getOrNull(idx)?.let { messages = it.second }
                    },
                    onStartGuidedPrompt = { prompt -> sendPrompt(prompt) },
                    onDismiss = { glassMenuOpen = false },
                )
            }

            // Offline Voice Overlay
            if (voiceOpen) {
                VipassanaVoiceOverlay(
                    companionMode = companionMode,
                    onTranscriptTurn = { u, r ->
                        val next = messages + VipassanaMsg(System.nanoTime(), true, u) + VipassanaMsg(System.nanoTime() + 1, false, r)
                        messages = next
                        persistIfHistoryOn(next)
                    },
                    onClose = { voiceOpen = false },
                )
            }
        }
    }
}

@Composable
private fun QuickPill(
    label: String,
    active: Boolean,
    accent: Color,
    ink: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .glass(RoundedCornerShape(18.dp))
            .background(if (active) accent.copy(alpha = 0.28f) else Color(0x6612100E))
            .border(if (active) 1.dp else 0.7.dp, if (active) accent else ink.copy(alpha = 0.26f), RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (active) accent else Color.White,
            fontSize = 12.5.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
        )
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

private fun saveSessions(prefs: android.content.SharedPreferences, sessions: List<Pair<String, List<VipassanaMsg>>>) {
    val arr = JSONArray()
    for ((title, msgs) in sessions) {
        val obj = JSONObject()
        obj.put("title", title)
        val mArr = JSONArray()
        for (m in msgs) {
            mArr.put(JSONObject().put("u", m.user).put("t", m.text))
        }
        obj.put("msgs", mArr)
        arr.put(obj)
    }
    prefs.edit().putString("saved_sessions_json", arr.toString()).apply()
}

private fun loadSavedSessions(prefs: android.content.SharedPreferences): List<Pair<String, List<VipassanaMsg>>> {
    val raw = prefs.getString("saved_sessions_json", null) ?: return emptyList()
    return runCatching {
        val arr = JSONArray(raw)
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val title = obj.optString("title", "Vipassana")
                val mArr = obj.optJSONArray("msgs") ?: JSONArray()
                val msgs = buildList {
                    for (j in 0 until mArr.length()) {
                        val m = mArr.getJSONObject(j)
                        add(VipassanaMsg(j.toLong() + 1L, m.optBoolean("u"), m.optString("t")))
                    }
                }
                if (msgs.isNotEmpty()) add(title to msgs)
            }
        }
    }.getOrDefault(emptyList())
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
