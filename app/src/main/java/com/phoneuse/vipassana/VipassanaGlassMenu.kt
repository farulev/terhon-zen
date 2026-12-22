package com.phoneuse.vipassana

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.phoneuse.ui.chat.glass
import com.phoneuse.ui.voice.OrganismSound
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun VipassanaGlassMenu(
    darkTheme: Boolean,
    onToggleTheme: () -> Unit,
    selectedTimerMinutes: Int,
    bellEnabled: Boolean,
    onToggleBell: (Boolean) -> Unit,
    onSelectTimerMinutes: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val aiState by VipassanaOfflineAi.state.collectAsState()
    val ru = com.phoneuse.i18n.Lang.tag == "ru"
    val currentScape = OrganismSound.scape(context)
    val soundOn = OrganismSound.enabled(context)
    val silentOn = OrganismSound.silentMode(context)
    val volume = OrganismSound.volume(context)
    val isPro = TerhonProManager.isPro.value
    val proInfo = TerhonProManager.activeInfo.value

    var selectedCategory by remember {
        mutableStateOf(
            if (silentOn) null
            else OrganismSound.SOUNDS[currentScape.coerceIn(0, OrganismSound.SOUNDS.lastIndex)].category
        )
    }
    var licenseDialogOpen by remember { mutableStateOf(false) }
    var proPromptSoundName by remember { mutableStateOf<String?>(null) }
    var licenseInput by remember { mutableStateOf("") }
    var licenseError by remember { mutableStateOf<String?>(null) }

    val bg = if (darkTheme) Color(0xE60B0B0E) else Color(0xF2F7F4EF)
    val ink = if (darkTheme) Color.White else Color(0xFF1A1612)
    val inkSub = if (darkTheme) Color(0xFFAFA295) else Color(0xFF6B5E50)
    val accent = Color(0xFFF69915)
    val divider = ink.copy(alpha = 0.09f)

    val handleDismissThresholdPx = with(LocalDensity.current) { 64.dp.toPx() }
    val sheetScrollState = rememberScrollState()

    Box(
        Modifier.fillMaxSize(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        // Scrim behind the sheet: tapping outside the menu dismisses cleanly.
        Box(
            Modifier
                .fillMaxSize()
                .background(Color(0x7A000000))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
        )

        Column(
            Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.76f)
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .glass(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(bg)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Fixed top handle + header bar: ONLY dragging down here dismisses the sheet,
            // never scrolling up/down inside the scrollable content below.
            Column(
                Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        var totalDownDrag = 0f
                        detectVerticalDragGestures(
                            onDragStart = { totalDownDrag = 0f },
                            onDragCancel = { totalDownDrag = 0f },
                            onDragEnd = {
                                if (totalDownDrag > handleDismissThresholdPx) onDismiss()
                                totalDownDrag = 0f
                            },
                            onVerticalDrag = { _, dragAmount ->
                                if (dragAmount > 0f) totalDownDrag += dragAmount
                            },
                        )
                    },
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(36.dp)
                        .height(3.5.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(inkSub.copy(alpha = 0.35f)),
                )

                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Terhon Zen",
                        color = ink,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        if (ru) "Готово" else "Done",
                        color = accent,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onDismiss)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(sheetScrollState),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {

            // 1. Sounds (including No Sound right at the top)
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    TabLabel(
                        text = if (ru) "Без звука" else "No Sound",
                        selected = silentOn,
                        ink = ink,
                        inkSub = inkSub,
                        accent = accent,
                    ) {
                        selectedCategory = null
                        OrganismSound.setSilentMode(context, true)
                    }
                    OrganismSound.Category.entries.forEach { cat ->
                        val shortLabel = when (cat) {
                            OrganismSound.Category.VIPASSANA_BREATH -> if (ru) "Випассана" else "Vipassana"
                            OrganismSound.Category.BINAURAL -> if (ru) "Наука" else "Binaural"
                            OrganismSound.Category.SCIENCE_MEDITATION -> if (ru) "Медитация" else "Meditation"
                            OrganismSound.Category.NATURE -> if (ru) "Природа" else "Nature"
                        }
                        TabLabel(
                            text = shortLabel,
                            selected = !silentOn && selectedCategory == cat,
                            ink = ink,
                            inkSub = inkSub,
                            accent = accent,
                        ) {
                            selectedCategory = cat
                            if (silentOn) OrganismSound.setSilentMode(context, false)
                        }
                    }
                }

                if (!silentOn) {
                    val cat = selectedCategory ?: OrganismSound.Category.SCIENCE_MEDITATION
                    val indices = OrganismSound.indicesForCategory(cat)
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        indices.forEach { idx ->
                            val scape = OrganismSound.SOUNDS[idx]
                            val locked = scape.isProOnly && !isPro
                            val active = soundOn && !silentOn && currentScape == idx
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (active) accent.copy(alpha = 0.14f) else Color.Transparent)
                                    .clickable {
                                        if (locked) {
                                            proPromptSoundName = OrganismSound.soundName(idx)
                                        } else {
                                            OrganismSound.setSilentMode(context, false)
                                            OrganismSound.setScape(context, idx)
                                            OrganismSound.setEnabled(context, true)
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    OrganismSound.soundName(idx),
                                    color = if (active) accent else if (locked) ink.copy(alpha = 0.68f) else ink,
                                    fontSize = 15.sp,
                                    fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
                                    modifier = Modifier.weight(1f),
                                )
                                if (scape.isProOnly) {
                                    Text(
                                        if (locked) "PRO · 🔒" else "PRO",
                                        color = accent.copy(alpha = if (locked) 0.90f else 0.72f),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = 0.6.sp,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(accent.copy(alpha = 0.12f))
                                            .padding(horizontal = 7.dp, vertical = 2.dp),
                                    )
                                }
                                if (active) {
                                    Text("●", color = accent, fontSize = 10.sp)
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = divider)

            // 2. Slim Volume Slider (default 40%)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (ru) "Громкость" else "Volume",
                        color = inkSub,
                        fontSize = 13.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        if (silentOn) "0%" else ((volume * 100f).roundToInt().toString() + "%"),
                        color = ink,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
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
                        inactiveTrackColor = ink.copy(alpha = 0.16f),
                    ),
                )
            }

            HorizontalDivider(color = divider)

            // 3. Compact Timer Row + subtle Bell toggle
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (ru) "Таймер" else "Timer",
                        color = inkSub,
                        fontSize = 13.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(if (ru) "Колокол" else "Bell", color = inkSub, fontSize = 12.5.sp)
                        Switch(
                            checked = bellEnabled,
                            onCheckedChange = onToggleBell,
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = accent),
                        )
                    }
                }
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val presets = listOf(0 to "∞", 5 to "5m", 10 to "10m", 15 to "15m", 30 to "30m", 60 to "60m")
                    presets.forEach { (mins, label) ->
                        val active = selectedTimerMinutes == mins
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (active) accent.copy(alpha = 0.2f) else ink.copy(alpha = 0.06f))
                                .clickable { onSelectTimerMinutes(mins) }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                label,
                                color = if (active) accent else ink,
                                fontSize = 13.5.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = divider)

            // 4. Minimal Dark Theme toggle
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (ru) "Тёмная тема" else "Dark Theme",
                    color = ink,
                    fontSize = 14.5.sp,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = darkTheme,
                    onCheckedChange = { onToggleTheme() },
                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = accent),
                )
            }

            HorizontalDivider(color = divider)

            // 5. Discreet Pro Row
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val tierName = if (ru) (proInfo?.tier?.labelRu ?: "Pro") else (proInfo?.tier?.labelEn ?: "Pro")
                Text(
                    if (isPro) "Terhon Zen " + tierName + " · " + (if (ru) "Активен" else "Active") else "Terhon Zen Pro",
                    color = if (isPro) accent else ink,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f),
                )
                if (!isPro) {
                    Text(
                        if (ru) "Код" else "Code",
                        color = inkSub,
                        fontSize = 13.5.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { licenseError = null; licenseDialogOpen = true }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                    Text(
                        if (ru) "Купить Pro" else "Buy Pro",
                        color = accent,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(accent.copy(alpha = 0.14f))
                            .clickable {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(TerhonProLicense.CHECKOUT_URL)))
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }

            if (VipassanaOfflineAi.isLiteBuild) {
                HorizontalDivider(color = divider)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            when {
                                aiState.ready -> if (ru) "Оффлайн-ИИ · Готов" else "Offline AI · Ready"
                                aiState.downloading -> if (ru) aiState.statusRu else aiState.statusEn
                                else -> if (ru) "Оффлайн-ИИ (521 МБ)" else "Offline AI (521 MB)"
                            },
                            color = if (aiState.ready) accent else ink,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f),
                        )
                        if (!aiState.ready) {
                            if (aiState.downloading) {
                                Text(
                                    if (ru) "Отмена" else "Cancel",
                                    color = inkSub,
                                    fontSize = 13.sp,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { VipassanaOfflineAi.cancelDownload() }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            } else {
                                Text(
                                    if (aiState.downloadedBytes > 0L) (if (ru) "Докачать" else "Resume") else (if (ru) "Скачать" else "Download"),
                                    color = accent,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(accent.copy(alpha = 0.14f))
                                        .clickable {
                                            scope.launch {
                                                VipassanaOfflineAi.downloadModel(context.applicationContext)
                                            }
                                        }
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                    if (aiState.downloading || (aiState.downloadedBytes > 0L && !aiState.ready)) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(ink.copy(alpha = 0.12f)),
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth((aiState.progressPercent.coerceIn(0, 100) / 100f))
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(accent),
                            )
                        }
                    }
                    if (!aiState.downloading && aiState.errorEn != null) {
                        Text(
                            if (ru) (aiState.errorRu ?: aiState.errorEn!!) else aiState.errorEn!!,
                            color = Color(0xFFFF8A80),
                            fontSize = 11.5.sp,
                        )
                    }
                }
            }

            // Quiet creator footer
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (ru) "Родион Фарулёв · " else "Rodion Farulev · ",
                    color = inkSub.copy(alpha = 0.7f),
                    fontSize = 11.5.sp,
                )
                Text(
                    "terhon.com",
                    color = accent.copy(alpha = 0.8f),
                    fontSize = 11.5.sp,
                    modifier = Modifier.clickable {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://terhon.com"))) }
                    },
                )
            }
            }
        }

        // Offline License Code Dialog
        val lockedSound = proPromptSoundName
        if (lockedSound != null) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color(0xA6000000))
                    .clickable { proPromptSoundName = null },
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    Modifier
                        .fillMaxWidth(0.88f)
                        .clip(RoundedCornerShape(24.dp))
                        .background(if (darkTheme) Color(0xFF16151B) else Color(0xFFFDFBF7))
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                        .padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        "Terhon Zen Pro · " + lockedSound,
                        color = ink,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        if (ru) "Бесплатно уже доступны 35 звуков, таймер и безлимитный ИИ. Pro открывает 15+ дополнительных профессиональных звуков и сцен."
                        else "Free already includes 47 sounds, timer & unlimited AI. Pro unlocks 15+ extra professional sounds & scenes.",
                        color = inkSub,
                        fontSize = 13.5.sp,
                    )
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            if (ru) "Ввести код" else "Enter Code",
                            color = inkSub,
                            fontSize = 14.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    proPromptSoundName = null
                                    licenseError = null
                                    licenseDialogOpen = true
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (ru) "Купить Pro" else "Buy Pro",
                            color = accent,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(accent.copy(alpha = 0.16f))
                                .clickable {
                                    proPromptSoundName = null
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(TerhonProLicense.CHECKOUT_URL)))
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }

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
                        .fillMaxWidth(0.86f)
                        .clip(RoundedCornerShape(22.dp))
                        .background(if (darkTheme) Color(0xF5121215) else Color(0xFAFFFFFF))
                        .border(0.8.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        if (ru) "Код лицензии Pro" else "Pro License Code",
                        color = ink,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(ink.copy(alpha = 0.07f))
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                    ) {
                        if (licenseInput.isEmpty()) {
                            Text("TZEN-...", color = inkSub.copy(alpha = 0.6f), fontSize = 13.sp)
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
                    licenseError?.let { Text(it, color = Color(0xFFFF6B6B), fontSize = 12.sp) }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Text(
                            if (ru) "Отмена" else "Cancel",
                            color = inkSub,
                            fontSize = 13.5.sp,
                            modifier = Modifier
                                .clickable { licenseDialogOpen = false }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                        Text(
                            if (ru) "Активировать" else "Activate",
                            color = accent,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clickable {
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
                                        licenseError = if (ru) "Неверный код лицензии." else "Invalid license code."
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TabLabel(
    text: String,
    selected: Boolean,
    ink: Color,
    inkSub: Color,
    accent: Color,
    onClick: () -> Unit,
) {
    Column(
        Modifier
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text,
            color = if (selected) accent else inkSub,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
        Box(
            Modifier
                .width(if (selected) 20.dp else 0.dp)
                .height(2.dp)
                .clip(RoundedCornerShape(1.dp))
                .background(accent),
        )
    }
}
