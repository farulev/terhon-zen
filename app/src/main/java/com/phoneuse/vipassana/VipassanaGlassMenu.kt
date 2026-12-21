package com.phoneuse.vipassana

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.phoneuse.organism.Reproduction
import com.phoneuse.ui.chat.glass
import com.phoneuse.ui.theme.pu
import com.phoneuse.ui.voice.OrganismSound
import kotlinx.coroutines.launch

private const val VIPASSANA_DOWNLOAD_URL = "https://github.com/farulev/terhon-site/releases/latest/download/terhon-zen-latest.apk"

@Composable
fun VipassanaGlassMenu(
    darkTheme: Boolean,
    onToggleTheme: () -> Unit,
    companionMode: String,
    onSelectCompanionMode: (String) -> Unit,
    selectedTimerMinutes: Int,
    onSelectTimerMinutes: (Int) -> Unit,
    historyEnabled: Boolean,
    onToggleHistory: (Boolean) -> Unit,
    savedSessions: List<Pair<String, Int>>,
    onOpenSavedSession: (Int) -> Unit,
    onStartGuidedPrompt: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val c = pu
    val ru = com.phoneuse.i18n.Lang.tag == "ru"
    val currentScape = OrganismSound.scape(context)
    val sceneOn = OrganismSound.scene(context)
    val profile = remember(context) { VipassanaOfflineAi.detectProfile(context) }
    val aiState by VipassanaOfflineAi.state.collectAsState()
    var sharingApk by remember { mutableStateOf(false) }

    val surfaceBg = if (darkTheme) Color(0xE8100E0C) else Color(0xF0F7F4EF)
    val cardBg = if (darkTheme) Color(0x22FFFFFF) else Color(0x14000000)
    val accent = Color(0xFFF69915)
    val ink = if (darkTheme) Color.White else Color(0xFF1A1612)
    val inkSub = if (darkTheme) Color(0xFFBBA894) else Color(0xFF6B5E50)

    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0x88000000))
            .clickable { onDismiss() },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.84f)
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(surfaceBg)
                .border(0.8.dp, Color(0x40FFFFFF), RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .clickable(enabled = false) {}
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Grabber handle
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .width(42.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(inkSub.copy(alpha = 0.45f))
                        .clickable { onDismiss() },
                )
            }

            // Header: Theme + Scene toggles
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Terhon Zen", color = ink, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                GlassChip(
                    label = if (sceneOn) (if (ru) "Сцена: Вкл" else "Scene: On") else (if (ru) "Сцена: Выкл" else "Scene: Off"),
                    active = sceneOn,
                    ink = ink,
                    accent = accent,
                    onClick = { OrganismSound.setScene(context, !sceneOn) },
                )
                GlassChip(
                    label = if (darkTheme) (if (ru) "Тёмная" else "Dark") else (if (ru) "Светлая" else "Light"),
                    active = true,
                    ink = ink,
                    accent = accent,
                    onClick = onToggleTheme,
                )
            }

            // Brain / Organism / Swarm mode selector (kept per Rodion)
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(cardBg)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf(
                    Triple("brain", "Brain", if (ru) "Мозг" else "Brain"),
                    Triple("organism", "Organism", if (ru) "Организм" else "Organism"),
                    Triple("swarm", "Swarm", if (ru) "Рой" else "Swarm"),
                ).forEach { (id, _, label) ->
                    val active = companionMode == id
                    Box(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (active) accent.copy(alpha = 0.24f) else Color.Transparent)
                            .border(if (active) 1.dp else 0.dp, if (active) accent else Color.Transparent, RoundedCornerShape(14.dp))
                            .clickable { onSelectCompanionMode(id) }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(label, color = if (active) accent else ink, fontSize = 13.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
                    }
                }
            }

            // Vipassana Session Timer & Bell
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (ru) "Таймер випассаны (с колоколом)" else "Vipassana Timer (with bowl bell)", color = inkSub, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0, 10, 20, 30, 60).forEach { mins ->
                        val label = if (mins == 0) (if (ru) "Без" else "Off") else "${mins}m"
                        Box(Modifier.weight(1f)) {
                            GlassChip(
                                label = label,
                                active = selectedTimerMinutes == mins,
                                ink = ink,
                                accent = accent,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { onSelectTimerMinutes(mins) },
                            )
                        }
                    }
                }
            }

            // Science-backed & Original Soundscapes
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (ru) "Научные звуки для медитации и фокуса" else "Science-Backed Meditation & Focus", color = inkSub, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (13..20).forEach { idx ->
                        val s = OrganismSound.SOUNDS[idx]
                        val prefix = if (s.binaural) "🎧 " else ""
                        GlassChip(
                            label = prefix + OrganismSound.soundName(idx),
                            active = currentScape == idx,
                            ink = ink,
                            accent = accent,
                            onClick = {
                                OrganismSound.setScape(context, idx)
                                if (!OrganismSound.enabled(context)) OrganismSound.setEnabled(context, true)
                            },
                        )
                    }
                }
                Text(if (ru) "Оригинальные звуки и природа" else "Original & Nature Soundscapes", color = inkSub, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (0..12).forEach { idx ->
                        GlassChip(
                            label = OrganismSound.soundName(idx),
                            active = currentScape == idx,
                            ink = ink,
                            accent = accent,
                            onClick = {
                                OrganismSound.setScape(context, idx)
                                if (!OrganismSound.enabled(context)) OrganismSound.setEnabled(context, true)
                            },
                        )
                    }
                }
            }

            // Guided Vipassana Quick-Starts
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (ru) "Инструкции по випассане" else "Guided Vipassana", color = inkSub, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val guides = if (ru) listOf(
                        "Анапана (дыхание)" to "Проведи короткую инструкцию по Анапане — наблюдению за естественным дыханием перед випассаной.",
                        "Сканирование тела" to "Объясни шаг за шагом, как делать сканирование ощущений тела в випассане.",
                        "Аничча и покой" to "Что такое Аничча и Упеккха в випассане и как применять их к неприятным ощущениям?",
                        "Поза и боль" to "Как правильно сидеть в медитации и что делать, если затекают ноги или отвлекают мысли?",
                    ) else listOf(
                        "Anapana (Breath)" to "Guide me through Anapana natural breath awareness to start Vipassana.",
                        "Body Scan" to "Walk me step by step through Vipassana head-to-toe body scanning.",
                        "Equanimity" to "Explain Anicca and Upekkha in Vipassana and how to observe discomfort.",
                        "Posture & Mind" to "Give practical tips for meditation posture and handling a wandering mind.",
                    )
                    guides.forEach { (title, prompt) ->
                        GlassChip(
                            label = title,
                            active = false,
                            ink = ink,
                            accent = accent,
                            onClick = { onDismiss(); onStartGuidedPrompt(prompt) },
                        )
                    }
                }
            }

            // Pro section (all unlocked in this version) + Optional History toggle
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(cardBg)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Terhon Pro", color = accent, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (ru) "Все 21 звук и оффлайн-ИИ бесплатны навсегда." else "All 21 sounds & offline AI are free forever.",
                            color = inkSub,
                            fontSize = 11.5.sp,
                        )
                    }
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(accent.copy(alpha = 0.18f))
                            .border(0.8.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                            .clickable {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://terhon.com/")))
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            if (ru) "Получить Pro" else "Get Pro",
                            color = accent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (ru) "Сохранять историю чата" else "Keep Chat History", color = ink, fontSize = 14.sp)
                        Text(if (ru) "Выключено по умолчанию для чистоты" else "Off by default for a clean mind", color = inkSub, fontSize = 11.5.sp)
                    }
                    Switch(
                        checked = historyEnabled,
                        onCheckedChange = onToggleHistory,
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = accent),
                    )
                }
                if (historyEnabled && savedSessions.isNotEmpty()) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        savedSessions.forEach { (title, idx) ->
                            GlassChip(
                                label = title.take(26),
                                active = false,
                                ink = ink,
                                accent = accent,
                                onClick = { onDismiss(); onOpenSavedSession(idx) },
                            )
                        }
                    }
                }
            }

            // Auto-selected Offline Model & RAM info (no settings needed)
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(cardBg)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(profile.badge(ru), color = ink, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                Text(if (ru) aiState.statusRu else aiState.statusEn, color = inkSub, fontSize = 11.5.sp)
            }

            // Share APK (kept per Rodion)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(accent.copy(alpha = 0.22f))
                        .border(1.dp, accent, RoundedCornerShape(16.dp))
                        .clickable(enabled = !sharingApk) {
                            sharingApk = true
                            scope.launch {
                                try {
                                    val apk = Reproduction.prepareApk(context)
                                    Reproduction.shareApk(context, apk)
                                } catch (e: Exception) {
                                    Toast.makeText(context, e.message ?: "Unable to share APK", Toast.LENGTH_LONG).show()
                                } finally {
                                    sharingApk = false
                                }
                            }
                        }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (sharingApk) (if (ru) "Подготовка APK..." else "Preparing APK...") else (if (ru) "Поделиться APK" else "Share APK"),
                        color = accent,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Box(
                    Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(cardBg)
                        .clickable {
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "Terhon Zen — Offline Meditation & AI: $VIPASSANA_DOWNLOAD_URL")
                            }
                            context.startActivity(Intent.createChooser(share, if (ru) "Поделиться ссылкой" else "Share link"))
                        }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(if (ru) "Ссылка" else "Link", color = ink, fontSize = 14.sp)
                }
            }

            // Subtle creator credit footer below Share APK
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    if (ru) "Создатель: Родион Фарулев" else "Created by Rodion Farulev",
                    color = inkSub.copy(alpha = 0.78f),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "farulev.com",
                        color = accent.copy(alpha = 0.85f),
                        fontSize = 11.5.sp,
                        modifier = Modifier.clickable {
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://farulev.com"))) }
                        },
                    )
                    Text("·", color = inkSub.copy(alpha = 0.6f), fontSize = 11.5.sp)
                    Text(
                        "terhon.com",
                        color = accent.copy(alpha = 0.85f),
                        fontSize = 11.5.sp,
                        modifier = Modifier.clickable {
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://terhon.com"))) }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun GlassChip(
    label: String,
    active: Boolean,
    ink: Color,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (active) accent.copy(alpha = 0.22f) else ink.copy(alpha = 0.08f))
            .border(if (active) 1.dp else 0.6.dp, if (active) accent else ink.copy(alpha = 0.18f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = if (active) accent else ink, fontSize = 12.5.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1)
    }
}