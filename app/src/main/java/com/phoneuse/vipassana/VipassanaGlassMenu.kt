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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.phoneuse.ui.chat.SceneImages
import com.phoneuse.ui.chat.glass
import com.phoneuse.ui.voice.OrganismSound
import com.phoneuse.ui.voice.ScienceAudioEngine
import kotlin.math.roundToInt

@Composable
fun VipassanaGlassMenu(
    darkTheme: Boolean,
    onToggleTheme: () -> Unit,
    companionMode: String,
    onSelectCompanionMode: (String) -> Unit,
    selectedTimerMinutes: Int,
    bellEnabled: Boolean,
    onToggleBell: (Boolean) -> Unit,
    onSelectTimerMinutes: (Int) -> Unit,
    historyEnabled: Boolean,
    onToggleHistory: (Boolean) -> Unit,
    savedSessions: List<Pair<String, Int>>,
    onOpenSavedSession: (Int) -> Unit,
    onStartGuidedPrompt: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val ru = com.phoneuse.i18n.Lang.tag == "ru"
    val profile = remember(context) { VipassanaOfflineAi.detectProfile(context) }
    val aiState by VipassanaOfflineAi.state.collectAsState()
    val currentScape = OrganismSound.scape(context)
    val soundOn = OrganismSound.enabled(context)
    val silentOn = OrganismSound.silentMode(context)
    val sceneOn = OrganismSound.scene(context)
    val volume = OrganismSound.volume(context)
    val isPro = TerhonProManager.isPro.value
    val proInfo = TerhonProManager.activeInfo.value

    var selectedCategory by remember {
        mutableStateOf(
            if (silentOn) null else OrganismSound.SOUNDS[currentScape.coerceIn(0, OrganismSound.SOUNDS.lastIndex)].category
        )
    }
    var customMin by remember { mutableIntStateOf(if (selectedTimerMinutes > 0) selectedTimerMinutes else 15) }
    var licenseDialogOpen by remember { mutableStateOf(false) }
    var licenseInput by remember { mutableStateOf("") }
    var licenseError by remember { mutableStateOf<String?>(null) }

    val bg = if (darkTheme) Color(0xD80A0A0D) else Color(0xE8F7F4EF)
    val ink = if (darkTheme) Color.White else Color(0xFF1A1612)
    val inkSub = if (darkTheme) Color(0xFFBBA894) else Color(0xFF6B5E50)
    val accent = Color(0xFFF69915)

    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0x88000000))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.86f)
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .glass(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(bg)
                .clickable(enabled = false) {}
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(42.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(inkSub.copy(alpha = 0.45f)),
            )

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Terhon Zen", color = ink, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        (if (ru) aiState.statusRu else aiState.statusEn) + " · RAM " + profile.totalRamGb + " GB",
                        color = inkSub,
                        fontSize = 12.sp,
                    )
                }
                if (isPro) {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(accent.copy(alpha = 0.22f))
                            .border(0.8.dp, accent, RoundedCornerShape(14.dp))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text("PRO", color = accent, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(8.dp))
                }
                Box(
                    Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(accent.copy(alpha = 0.16f))
                        .border(0.8.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(if (ru) "Готово" else "Done", color = accent, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                }
            }

            // 1. Comfortable Volume Control (default 40%)
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(ink.copy(alpha = 0.06f))
                    .border(0.6.dp, ink.copy(alpha = 0.14f), RoundedCornerShape(18.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (ru) "Громкость звука" else "Playback Volume",
                        color = ink,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        if (silentOn) (if (ru) "Без звука" else "No Sound") else ((volume * 100f).roundToInt().toString() + "%"),
                        color = accent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Slider(
                    value = if (silentOn) 0f else volume,
                    onValueChange = { v ->
                        if (silentOn && v > 0.02f) OrganismSound.setSilentMode(context, false)
                        OrganismSound.setVolume(context, v)
                    },
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = accent,
                        activeTrackColor = accent,
                        inactiveTrackColor = ink.copy(alpha = 0.2f),
                    ),
                )
            }

            // 2. Categorized Soundscapes + Silent / No Sound Mode
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (ru) "Звуки медитации и науки" else "Meditation & Science Sounds",
                    color = inkSub,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassChip(
                        label = if (ru) "Без звука" else "No Sound",
                        active = silentOn,
                        ink = ink,
                        accent = accent,
                        onClick = {
                            selectedCategory = null
                            OrganismSound.setSilentMode(context, true)
                        },
                    )
                    OrganismSound.Category.entries.forEach { cat ->
                        GlassChip(
                            label = if (ru) cat.labelRu else cat.labelEn,
                            active = !silentOn && selectedCategory == cat,
                            ink = ink,
                            accent = accent,
                            onClick = {
                                selectedCategory = cat
                                if (silentOn) OrganismSound.setSilentMode(context, false)
                            },
                        )
                    }
                }
                if (silentOn) {
                    Text(
                        if (ru) "Режим тихой медитации активен — звук полностью выключен (таймер и фото работают)." else "Silent meditation active — zero ambient audio (timer & photos stay active).",
                        color = inkSub,
                        fontSize = 12.sp,
                    )
                } else {
                    val cat = selectedCategory ?: OrganismSound.Category.BINAURAL
                    val indices = OrganismSound.indicesForCategory(cat)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        indices.forEach { idx ->
                            val active = soundOn && !silentOn && currentScape == idx
                            GlassChip(
                                label = OrganismSound.soundName(idx),
                                active = active,
                                ink = ink,
                                accent = accent,
                                onClick = {
                                    OrganismSound.setSilentMode(context, false)
                                    OrganismSound.setScape(context, idx)
                                    OrganismSound.setEnabled(context, true)
                                    SceneImages.nextUniquePhoto()
                                },
                            )
                        }
                    }
                    Text(
                        OrganismSound.note(currentScape),
                        color = inkSub,
                        fontSize = 11.5.sp,
                    )
                }
            }

            // 3. Unique Background Photos (35 curated scenes, zero repeats)
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(ink.copy(alpha = 0.06f))
                    .border(0.6.dp, ink.copy(alpha = 0.14f), RoundedCornerShape(18.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (ru) "Фоновые фото (" + SceneImages.photoCount + " уникальных)" else "Scene Photos (" + SceneImages.photoCount + " unique)",
                        color = ink,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        if (ru) "Без повторов — каждое фото в очереди" else "Zero repeats — full Fisher-Yates shuffle",
                        color = inkSub,
                        fontSize = 11.5.sp,
                    )
                }
                GlassChip(
                    label = if (ru) "Следующее" else "Next photo",
                    active = sceneOn,
                    ink = ink,
                    accent = accent,
                    onClick = {
                        OrganismSound.setScene(context, true)
                        SceneImages.nextUniquePhoto()
                    },
                )
            }

            // 4. Meditation Timer (5..60m, custom, ∞, singing bowl bell toggle)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (ru) "Таймер медитации" else "Meditation Timer",
                    color = inkSub,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val presets = listOf(0 to "∞", 5 to "5m", 10 to "10m", 15 to "15m", 20 to "20m", 30 to "30m", 45 to "45m", 60 to "60m")
                    presets.forEach { (mins, label) ->
                        GlassChip(
                            label = label,
                            active = selectedTimerMinutes == mins,
                            ink = ink,
                            accent = accent,
                            onClick = { onSelectTimerMinutes(mins) },
                        )
                    }
                }
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(if (ru) "Свой:" else "Custom:", color = inkSub, fontSize = 12.sp)
                    GlassChip(label = "−5", active = false, ink = ink, accent = accent) {
                        customMin = (customMin - 5).coerceAtLeast(1)
                    }
                    Text(
                        customMin.toString() + (if (ru) " мин" else " min"),
                        color = ink,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    GlassChip(label = "+5", active = false, ink = ink, accent = accent) {
                        customMin = (customMin + 5).coerceAtMost(180)
                    }
                    Spacer(Modifier.weight(1f))
                    GlassChip(
                        label = if (ru) "Старт" else "Start",
                        active = true,
                        ink = ink,
                        accent = accent,
                        onClick = { onSelectTimerMinutes(customMin) },
                    )
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (ru) "Тибетский колокол (старт и финиш)" else "Singing Bowl Bell (start & end)", color = ink, fontSize = 13.5.sp)
                        Text(if (ru) "Работает и в режиме «Без звука»" else "Works even in No Sound mode", color = inkSub, fontSize = 11.5.sp)
                    }
                    Switch(
                        checked = bellEnabled,
                        onCheckedChange = onToggleBell,
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = accent),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassChip(
                        label = if (ru) "Звук колокола" else "Test Bell",
                        active = false,
                        ink = ink,
                        accent = accent,
                        onClick = { ScienceAudioEngine.playIntervalBell() },
                    )
                    GlassChip(
                        label = if (sceneOn) (if (ru) "Скрыть фото" else "Hide Scene") else (if (ru) "Показать фото" else "Show Scene"),
                        active = sceneOn,
                        ink = ink,
                        accent = accent,
                        onClick = { OrganismSound.setScene(context, !sceneOn) },
                    )
                }
            }

            // 5. AI Companion Mode
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (ru) "Режим офлайн-ИИ" else "Offline AI Mode", color = inkSub, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val modes = listOf(
                        "brain" to (if (ru) "Випассана" else "Vipassana"),
                        "swarm" to (if (ru) "Нейронаука" else "Neuroscience"),
                        "agent" to (if (ru) "Наставник" else "Guide"),
                    )
                    modes.forEach { (id, label) ->
                        GlassChip(
                            label = label,
                            active = companionMode == id,
                            ink = ink,
                            accent = accent,
                            modifier = Modifier.weight(1f),
                            onClick = { onSelectCompanionMode(id) },
                        )
                    }
                }
            }

            // 6. Guided Vipassana Quick-Starts
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (ru) "Инструкции по випассане" else "Guided Vipassana", color = inkSub, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val prompts = if (ru) listOf(
                        "Анапана (дыхание)" to "Проведи короткую практику анапаны: наблюдение естественного дыхания.",
                        "Сканирование тела" to "Объясни пошаговое сканирование тела в випассане от макушки до стоп.",
                        "Равностность" to "Расскажи про Аниччу и Упеккху — как наблюдать дискомфорт без реакции.",
                    ) else listOf(
                        "Anapana (Breath)" to "Guide me through Anapana natural breath awareness to start Vipassana.",
                        "Body Scan" to "Walk me step by step through Vipassana head-to-toe body scanning.",
                        "Equanimity" to "Explain Anicca and Upekkha in Vipassana and how to observe discomfort.",
                    )
                    prompts.forEach { (title, prompt) ->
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

            // 7. Terhon Zen Pro (Offline Cryptographic License + Auto-Return Checkout)
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(accent.copy(alpha = if (isPro) 0.14f else 0.08f))
                    .border(0.8.dp, accent.copy(alpha = if (isPro) 0.65f else 0.32f), RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            if (isPro) {
                                val t = proInfo?.tier
                                val tierText = if (ru) (t?.labelRu ?: "Pro") else (t?.labelEn ?: "Pro")
                                "Terhon Zen " + tierText + " · " + (if (ru) "Активен" else "Active")
                            } else {
                                "Terhon Zen Pro"
                            },
                            color = accent,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            if (isPro) {
                                if (ru) "Офлайн-лицензия подтверждена. Все функции открыты навсегда." else "Offline license verified. Full access unlocked."
                            } else {
                                if (ru) "После оплаты на terhon.com вернитесь по ссылке или введите офлайн-код лицензии." else "After checkout on terhon.com, return automatically or enter your offline license code."
                            },
                            color = inkSub,
                            fontSize = 11.5.sp,
                        )
                    }
                }
                if (!isPro) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassChip(
                            label = if (ru) "Купить Pro" else "Buy Pro",
                            active = true,
                            ink = ink,
                            accent = accent,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(TerhonProLicense.CHECKOUT_URL)))
                                }
                            },
                        )
                        GlassChip(
                            label = if (ru) "Ввести код" else "Enter License Code",
                            active = false,
                            ink = ink,
                            accent = accent,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                licenseError = null
                                licenseDialogOpen = true
                            },
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (ru) "Сохранять историю чата" else "Keep Chat History", color = ink, fontSize = 13.5.sp)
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

            // 8. Theme toggle
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (ru) "Тёмная тема" else "Dark Theme", color = ink, fontSize = 14.sp)
                    Text(if (ru) "Спокойный чёрный фон для медитации" else "Calm black canvas for meditation", color = inkSub, fontSize = 11.5.sp)
                }
                Switch(
                    checked = darkTheme,
                    onCheckedChange = { onToggleTheme() },
                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = accent),
                )
            }

            // 9. Creator attribution footer
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    if (ru) "Создано Родионом Фарулёвым" else "Created by Rodion Farulev",
                    color = inkSub,
                    fontSize = 12.sp,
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

        // Offline License Code Entry Dialog
        if (licenseDialogOpen) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color(0xAA000000))
                    .clickable { licenseDialogOpen = false },
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    Modifier
                        .fillMaxWidth(0.88f)
                        .clip(RoundedCornerShape(24.dp))
                        .background(if (darkTheme) Color(0xF5141210) else Color(0xFAFFFFFF))
                        .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(24.dp))
                        .clickable(enabled = false) {}
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        if (ru) "Активация Pro по коду" else "Activate Pro License",
                        color = ink,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        if (ru) "Работает 100% офлайн. Вставьте код лицензии вида TZEN-..." else "Works 100% offline. Paste your TZEN-... license code.",
                        color = inkSub,
                        fontSize = 12.5.sp,
                    )
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(ink.copy(alpha = 0.08f))
                            .border(0.8.dp, ink.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                    ) {
                        if (licenseInput.isEmpty()) {
                            Text("TZEN-...", color = inkSub.copy(alpha = 0.7f), fontSize = 13.sp)
                        }
                        BasicTextField(
                            value = licenseInput,
                            onValueChange = { licenseInput = it; licenseError = null },
                            textStyle = TextStyle(color = ink, fontSize = 13.sp),
                            cursorBrush = SolidColor(accent),
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    licenseError?.let { err ->
                        Text(err, color = Color(0xFFFF6B6B), fontSize = 12.sp)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GlassChip(
                            label = if (ru) "Отмена" else "Cancel",
                            active = false,
                            ink = ink,
                            accent = accent,
                            modifier = Modifier.weight(1f),
                            onClick = { licenseDialogOpen = false },
                        )
                        GlassChip(
                            label = if (ru) "Активировать" else "Activate",
                            active = true,
                            ink = ink,
                            accent = accent,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                val res = TerhonProManager.activate(context, licenseInput)
                                if (res != null) {
                                    licenseDialogOpen = false
                                    licenseInput = ""
                                    Toast.makeText(
                                        context,
                                        if (ru) "Terhon Zen Pro активирован!" else "Terhon Zen Pro activated!",
                                        Toast.LENGTH_LONG,
                                    ).show()
                                } else {
                                    licenseError = if (ru) "Неверный код лицензии. Проверьте, что код скопирован целиком." else "Invalid license code. Please check that you pasted the full code."
                                }
                            },
                        )
                    }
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
        Text(
            label,
            color = if (active) accent else ink,
            fontSize = 12.5.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
        )
    }
}
