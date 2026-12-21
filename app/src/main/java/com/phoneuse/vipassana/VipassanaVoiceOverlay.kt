package com.phoneuse.vipassana

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.phoneuse.ui.chat.glass
import com.phoneuse.ui.voice.HeartbeatLogo
import com.phoneuse.ui.voice.OrganismSound
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun VipassanaVoiceOverlay(
    companionMode: String,
    onTranscriptTurn: (userText: String, replyText: String) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ru = com.phoneuse.i18n.Lang.tag == "ru"
    var phase by remember { mutableStateOf("Idle") }
    var statusText by remember { mutableStateOf(if (ru) "Нажмите на организм, чтобы говорить" else "Tap the organism to speak") }
    var lastReply by remember { mutableStateOf("") }
    var hasPerm by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPerm = granted
        if (!granted) statusText = if (ru) "Нужен доступ к микрофону" else "Microphone permission needed"
    }

    val tts = remember {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context.applicationContext) { st ->
            if (st == TextToSpeech.SUCCESS) {
                engine?.language = if (ru) Locale("ru", "RU") else Locale.US
                engine?.setSpeechRate(0.94f)
            }
        }
        engine
    }
    val recognizer = remember { if (SpeechRecognizer.isRecognitionAvailable(context)) SpeechRecognizer.createSpeechRecognizer(context) else null }

    DisposableEffect(Unit) {
        OrganismSound.suppressed.value = true
        onDispose {
            OrganismSound.suppressed.value = false
            runCatching { recognizer?.destroy() }
            runCatching { tts.stop(); tts.shutdown() }
        }
    }

    fun startListening() {
        if (!hasPerm) { permLauncher.launch(Manifest.permission.RECORD_AUDIO); return }
        val sr = recognizer ?: run {
            statusText = if (ru) "Распознавание речи недоступно на этом устройстве" else "Speech recognition unavailable"
            return
        }
        runCatching { tts.stop() }
        phase = "Listening"
        statusText = if (ru) "Слушаю..." else "Listening..."
        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { phase = "Working"; statusText = if (ru) "Думаю..." else "Reflecting..." }
            override fun onError(error: Int) {
                phase = "Idle"
                statusText = if (ru) "Нажмите на организм, чтобы повторить" else "Tap the organism to try again"
            }
            override fun onResults(results: Bundle?) {
                val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim().orEmpty()
                if (spoken.isBlank()) {
                    phase = "Idle"
                    statusText = if (ru) "Не расслышал, попробуйте ещё раз" else "Didn't catch that, tap to try again"
                    return
                }
                phase = "Working"
                statusText = spoken
                scope.launch {
                    val reply = VipassanaOfflineAi.ask(context, spoken, emptyList(), companionMode)
                    lastReply = reply
                    onTranscriptTurn(spoken, reply)
                    phase = "Speaking"
                    val replyRu = reply.any { it in 'Ѐ'..'ӿ' }
                    runCatching {
                        tts.language = if (replyRu) Locale("ru", "RU") else Locale.US
                        tts.speak(reply, TextToSpeech.QUEUE_FLUSH, null, "vipassana_voice")
                    }
                    statusText = if (ru) "Нажмите, чтобы задать следующий вопрос" else "Tap to ask another question"
                    phase = "Idle"
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val p = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!p.isNullOrBlank()) statusText = p
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (ru) "ru-RU" else "en-US")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        }
        runCatching { sr.startListening(intent) }
    }

    LaunchedEffect(hasPerm) {
        if (hasPerm) startListening()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xEB070605))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
    ) {
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .clip(RoundedCornerShape(20.dp))
                .glass(RoundedCornerShape(20.dp))
                .clickable { onClose() }
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Text(if (ru) "Закрыть" else "Close", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        }

        Column(
            Modifier.align(Alignment.Center).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Box(
                Modifier
                    .size(148.dp)
                    .clip(CircleShape)
                    .clickable { startListening() },
                contentAlignment = Alignment.Center,
            ) {
                HeartbeatLogo(if (phase == "Idle") "Idle" else "Working", modifier = Modifier.size(140.dp))
            }
            Text(
                statusText,
                color = Color(0xFFF6C26B),
                fontSize = 15.sp,
                textAlign = TextAlign.Center,
            )
            if (lastReply.isNotBlank()) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .glass(RoundedCornerShape(20.dp))
                        .padding(16.dp),
                ) {
                    Text(lastReply, color = Color.White.copy(alpha = 0.92f), fontSize = 14.sp, lineHeight = 20.sp)
                }
            }
        }
    }
}