package com.phoneuse.ui.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

object OrganismSound {
    /** Comfortable 40% default playback gain on first launch — never blasts at 100%. */
    const val DEFAULT_VOLUME = 0.40f

    val recording = mutableStateOf(false)
    val working = mutableStateOf(false)
    val suppressed = mutableStateOf(false)
    // Organism WebView mounts immediately when selected (no artificial cold-start delay).

    private val enabled = mutableStateOf(false)
    private var initialized = false
    fun enabled(c: Context): Boolean {
        if (!initialized) {
            enabled.value = c.getSharedPreferences("organism_sound", 0).getBoolean("enabled", false)
            initialized = true
        }
        return enabled.value
    }

    /** First-class Silent / No Sound meditation mode. When true, zero ambient audio plays. */
    private val silentModeState = mutableStateOf(false)
    private var silentLoaded = false
    fun silentMode(c: Context): Boolean {
        if (!silentLoaded) {
            silentModeState.value = c.getSharedPreferences("organism_sound", 0).getBoolean("silent_mode_v5", false)
            silentLoaded = true
        }
        return silentModeState.value
    }
    fun setSilentMode(c: Context, silent: Boolean) {
        c.getSharedPreferences("organism_sound", 0).edit().putBoolean("silent_mode_v5", silent).apply()
        silentLoaded = true
        silentModeState.value = silent
        if (silent) {
            setEnabled(c, false)
            AmbientLoops.fadeOutAndStop()
            ScienceAudioEngine.fadeOutAndStop()
        }
    }

    /** Master in-app playback volume (0.0f..1.0f), defaults to comfortable 40%. */
    private val volumeState = mutableFloatStateOf(DEFAULT_VOLUME)
    private var volumeLoaded = false
    fun volume(c: Context): Float {
        if (!volumeLoaded) {
            val v = c.getSharedPreferences("organism_sound", 0).getFloat("master_volume_v5", DEFAULT_VOLUME).coerceIn(0f, 1f)
            volumeState.floatValue = v
            AmbientLoops.setMasterVolume(v)
            ScienceAudioEngine.setMasterVolume(v)
            volumeLoaded = true
        }
        return volumeState.floatValue
    }
    fun setVolume(c: Context, vol: Float) {
        val v = vol.coerceIn(0f, 1f)
        c.getSharedPreferences("organism_sound", 0).edit().putFloat("master_volume_v5", v).apply()
        volumeLoaded = true
        volumeState.floatValue = v
        AmbientLoops.setMasterVolume(v)
        ScienceAudioEngine.setMasterVolume(v)
    }

    enum class Category(val labelEn: String, val labelRu: String) {
        VIPASSANA_BREATH("Vipassana & Breathing", "Випассана и дыхание"),
        BINAURAL("Binaural", "Бинауральные"),
        SCIENCE_MEDITATION("Meditation & Science", "Наука и медитация"),
        NATURE("Nature", "Природа"),
    }

    data class Scape(
        val group: String,
        val name: String,
        val category: Category,
        val binaural: Boolean = false,
        val noteEn: String = "",
        val noteRu: String = "",
        val isProOnly: Boolean = false,
        val requiresHeadphones: Boolean = binaural,
    )

    val SOUNDS = listOf(
        Scape("Terhon", "Organism", Category.NATURE, noteEn = "Living generative harmonic", noteRu = "Живая генеративная гармония"),
        Scape("Meditation", "Singing bowl", Category.SCIENCE_MEDITATION, noteEn = "Warm resonant bowl", noteRu = "Резонансная поющая чаша"),
        Scape("Meditation", "Temple bell", Category.SCIENCE_MEDITATION, noteEn = "Gentle Vipassana bell", noteRu = "Колокол випассаны"),
        Scape("Nature", "Rain", Category.NATURE, noteEn = "Steady natural rainfall", noteRu = "Ровный дождь для фокуса"),
        Scape("Science", "Pink noise", Category.SCIENCE_MEDITATION, noteEn = "Recorded 1/f noise", noteRu = "Записанный розовый шум"),
        Scape("Nature", "White noise", Category.NATURE, noteEn = "Full-spectrum masking", noteRu = "Белый шум для маскировки"),
        Scape("Nature", "Café", Category.NATURE, noteEn = "Soft ambient murmur", noteRu = "Мягкий фон кафе"),
        Scape("Nature", "Thunderstorm", Category.NATURE, noteEn = "Distant rolling thunder", noteRu = "Далёкая гроза"),
        Scape("Nature", "Ocean waves", Category.NATURE, noteEn = "Rhythmic coastal surf", noteRu = "Ритм океанских волн"),
        Scape("Nature", "Fireplace", Category.NATURE, noteEn = "Crackling hearth warmth", noteRu = "Потрескивание камина"),
        Scape("Nature", "Forest birds", Category.NATURE, noteEn = "Dawn woodland chorus", noteRu = "Утренний лес и птицы"),
        Scape("Nature", "Stream", Category.NATURE, noteEn = "Flowing mountain brook", noteRu = "Горный ручей"),
        Scape("Science", "Brown noise", Category.SCIENCE_MEDITATION, noteEn = "Recorded deep rumble", noteRu = "Записанный коричневый шум"),
        Scape("Binaural", "Theta 6 Hz", Category.BINAURAL, binaural = true, noteEn = "174/180 Hz · Deep Vipassana (headphones)", noteRu = "174/180 Гц · Глубокая випассана (наушники)"),
        Scape("Binaural", "Alpha 10 Hz", Category.BINAURAL, binaural = true, noteEn = "216/226 Hz · Calm focus (headphones)", noteRu = "216/226 Гц · Спокойный фокус (наушники)"),
        Scape("Binaural", "Gamma 40 Hz", Category.BINAURAL, binaural = true, noteEn = "256/296 Hz · Cognitive clarity (headphones)", noteRu = "256/296 Гц · Ясность внимания (наушники)"),
        Scape("Science", "Pink Noise 1/f", Category.SCIENCE_MEDITATION, noteEn = "Calibrated stereo 1/f · Sleep & focus", noteRu = "Калиброванный 1/f · Сон и фокус"),
        Scape("Science", "Brown Noise 1/f²", Category.SCIENCE_MEDITATION, noteEn = "Deep warm 1/f² · Calming & grounding", noteRu = "Глубокий тёплый 1/f² · Спокойствие"),
        Scape("Meditation", "Tibetan Singing Bowls", Category.SCIENCE_MEDITATION, noteEn = "Multi-partial overtones + slow strikes", noteRu = "Обертоны поющих чаш + мягкие удары"),
        Scape("Breath", "4-7-8 Breathing", Category.VIPASSANA_BREATH, noteEn = "4s inhale · 7s hold · 8s exhale guide", noteRu = "Вдох 4 с · Задержка 7 с · Выдох 8 с"),
        Scape("Breath", "Box Breathing", Category.VIPASSANA_BREATH, noteEn = "4-4-4-4 rhythmic breath reset", noteRu = "Квадратное дыхание 4-4-4-4"),
        Scape("Binaural", "Delta 2 Hz", Category.BINAURAL, binaural = true, noteEn = "136.1/138.1 Hz Om · Deep sleep (headphones)", noteRu = "136.1/138.1 Гц · Глубокий сон (наушники)"),
        Scape("Resonance", "432 Hz Harmonic", Category.SCIENCE_MEDITATION, noteEn = "Warm 432 Hz acoustic drone (no headphones)", noteRu = "Тёплый дрон 432 Гц (без наушников)"),
        Scape("Resonance", "528 Hz Solfeggio", Category.SCIENCE_MEDITATION, noteEn = "528 Hz harmonic resonance (no headphones)", noteRu = "Резонанс 528 Гц (без наушников)"),
        Scape("Resonance", "Sacred Om 136.1 Hz", Category.SCIENCE_MEDITATION, noteEn = "Warm tanpura Om drone (no headphones)", noteRu = "Тёплый дрон Ом 136.1 Гц (танпура)"),
        Scape("Nature", "Night crickets", Category.NATURE, noteEn = "Gentle nocturnal cricket chorus", noteRu = "Тёплый ночной хор сверчков"),
        Scape("Nature", "Pine wind", Category.NATURE, noteEn = "Soft wind through pine canopy", noteRu = "Мягкий ветер в кронах сосен"),
        Scape("Nature", "Winter silence", Category.NATURE, noteEn = "Muffled winter snowfall hush", noteRu = "Приглушённая зимняя тишина"),
        Scape("Nature", "Deep cave", Category.NATURE, noteEn = "Subterranean acoustic resonance", noteRu = "Глубокий резонанс пещеры"),
        Scape("Meditation", "Monastery gong", Category.SCIENCE_MEDITATION, noteEn = "Deep bronze Vipassana gong", noteRu = "Глубокий бронзовый гонг випассаны"),
        Scape("Breath", "Anapana breath", Category.VIPASSANA_BREATH, noteEn = "Gentle nostril-breath acoustic pacer", noteRu = "Мягкий ритм дыхания Анапана"),
        Scape("Binaural", "Schumann 7.83 Hz", Category.BINAURAL, binaural = true, noteEn = "Earth ELF resonance (headphones)", noteRu = "Резонанс Шумана 7.83 Гц (наушники)"),
        Scape("Science", "Isochronic Theta 5.5 Hz", Category.BINAURAL, noteEn = "Deep theta pulse (no headphones)", noteRu = "Изохронная тета 5.5 Гц (без наушников)"),
        Scape("Resonance", "174 Hz Grounding", Category.SCIENCE_MEDITATION, noteEn = "Low body-scan grounding drone", noteRu = "Заземление 174 Гц для скана тела"),
        Scape("Resonance", "396 Hz Release", Category.SCIENCE_MEDITATION, noteEn = "Warm tension-release harmonic drone", noteRu = "Освобождение 396 Гц (тёплый дрон)"),
        // Pro-Exclusive Professional Collection (35..49)
        Scape("Binaural", "SMR 14 Hz Focus", Category.BINAURAL, binaural = true, noteEn = "14 Hz sensorimotor rhythm · Calm sustained attention (headphones)", noteRu = "СМР 14 Гц · Спокойная концентрация (наушники)"),
        Scape("Binaural", "Deep Theta 4.5 Hz", Category.BINAURAL, binaural = true, noteEn = "160/164.5 Hz · Deep Vipassana insight (headphones)", noteRu = "160/164.5 Гц · Глубокий инсайт (наушники)", isProOnly = true, requiresHeadphones = true),
        Scape("Binaural", "Epsilon 0.5 Hz", Category.BINAURAL, binaural = true, noteEn = "120/120.5 Hz · Ultra-deep stillness (headphones)", noteRu = "120/120.5 Гц · Сверхглубокий покой (наушники)", isProOnly = true, requiresHeadphones = true),
        Scape("Binaural", "40 Hz + Pink Mask", Category.BINAURAL, binaural = true, noteEn = "MIT GENUS 40 Hz + 1/f pink mask (headphones)", noteRu = "MIT 40 Гц + розовая маска 1/f (наушники)", isProOnly = true, requiresHeadphones = true),
        Scape("Resonance", "285 Hz Restoration", Category.BINAURAL, noteEn = "Warm 285 Hz harmonic overtone drone", noteRu = "Восстановление 285 Гц (гармонический дрон)", isProOnly = true, requiresHeadphones = false),
        Scape("Resonance", "852 Hz Clarity", Category.BINAURAL, noteEn = "Soft warm crystalline 852 Hz overtone pad", noteRu = "Ясность 852 Гц (мягкий обертоновый пэд)", isProOnly = true, requiresHeadphones = false),
        Scape("Meditation", "Crystal Bowl", Category.SCIENCE_MEDITATION, noteEn = "Pure quartz singing bowl with lush decay", noteRu = "Кварцевая хрустальная чаша", isProOnly = true, requiresHeadphones = false),
        Scape("Meditation", "Shakuhachi Breath", Category.SCIENCE_MEDITATION, noteEn = "Zen bamboo flute airy pentatonic drone", noteRu = "Дыхание флейты сякухати", isProOnly = true, requiresHeadphones = false),
        Scape("Meditation", "Zen Water Drop", Category.SCIENCE_MEDITATION, noteEn = "Resonant cavern water droplets", noteRu = "Капли воды в тихой пещере", isProOnly = true, requiresHeadphones = false),
        Scape("Meditation", "Deep Tanpura", Category.SCIENCE_MEDITATION, noteEn = "Classic Sa–Pa–Sa–Sa jawari drone", noteRu = "Классический дрон танпуры", isProOnly = true, requiresHeadphones = false),
        Scape("Nature", "Arctic Aurora", Category.NATURE, noteEn = "Sub-zero stratospheric wind & shimmer", noteRu = "Арктическое сияние и тихий ветер", isProOnly = true, requiresHeadphones = false),
        Scape("Nature", "Bamboo Rain", Category.NATURE, noteEn = "Crisp rainfall on hollow bamboo leaves", noteRu = "Дождь в бамбуковой роще", isProOnly = true, requiresHeadphones = false),
        Scape("Nature", "Midnight Ocean", Category.NATURE, noteEn = "Slow heavy deep-bass nocturnal swells", noteRu = "Полуночный глубокий океан", isProOnly = true, requiresHeadphones = false),
        Scape("Nature", "Alpine Mist", Category.NATURE, noteEn = "High-altitude quiet mountain air", noteRu = "Высокогорный туман и воздух", isProOnly = true, requiresHeadphones = false),
        Scape("Nature", "Thermal Spring", Category.NATURE, noteEn = "Warm subterranean mineral water flow", noteRu = "Тёплый термальный источник", isProOnly = true, requiresHeadphones = false),
        // v1.0.14 Japanese, Buddhist Zen & Nature Collection (50..57) — FREE
        Scape("Nature", "Shishi-odoshi", Category.NATURE, noteEn = "Japanese bamboo water fountain clack & trickle", noteRu = "Японский бамбуковый фонтан и ручей"),
        Scape("Nature", "Kyoto Bamboo Grove", Category.NATURE, noteEn = "Gentle breeze rustling tall Kyoto bamboo stalks", noteRu = "Ветер в высокой бамбуковой роще Киото"),
        Scape("Nature", "Temple Roof Rain", Category.NATURE, noteEn = "Warm rain on wooden temple eaves & garden stones", noteRu = "Тёплый дождь по крыше храма и камням сада"),
        Scape("Nature", "Fūrin Wind Chimes", Category.NATURE, noteEn = "Crystalline Japanese glass chimes in summer breeze", noteRu = "Хрустальные японские колокольчики фурин"),
        Scape("Meditation", "Small Tibetan Singing Bowl", Category.SCIENCE_MEDITATION, noteEn = "128 mm hand-forged Nepalese bowl · High crystalline overtones", noteRu = "Маленькая непальская чаша 128 мм · Высокий звон"),
        Scape("Nature", "Azure Onsen Spring", Category.NATURE, noteEn = "Gentle bubbling azure geothermal mineral pool", noteRu = "Лазурный горячий источник и мягкий пар"),
        Scape("Nature", "Zen Garden Night", Category.NATURE, noteEn = "Summer evening crickets, pond ripples & cicadas", noteRu = "Ночной японский сад, сверчки и тихий пруд"),
        Scape("Nature", "Monastery Morning", Category.NATURE, noteEn = "Mountain dawn wind, birdsong & distant temple bell", noteRu = "Горный рассвет, птицы и далёкий колокол"),
        // v1.0.14 Vipassana & Breathing Practices (58..61) — FREE
        Scape("Vipassana", "Vipassana Body Scan", Category.VIPASSANA_BREATH, noteEn = "Mindful head-to-toe body scan with meditation bell", noteRu = "Осознанное сканирование тела с мягким колоколом"),
        Scape("Vipassana", "Metta Bhavana", Category.VIPASSANA_BREATH, noteEn = "Warm loving-kindness practice & gentle prompts", noteRu = "Практика любящей доброты (Метта)"),
        Scape("Breath", "Zen Breath Counting 1–10", Category.VIPASSANA_BREATH, noteEn = "Classic Susokukan counting 1–10 with breath pacer", noteRu = "Дзен-счёт дыхания от 1 до 10 с ритмом"),
        Scape("Breath", "Coherent Breathing 5.5s", Category.VIPASSANA_BREATH, noteEn = "5.5s inhale · 5.5s exhale heart-rate coherence", noteRu = "Вдох 5.5 с · Выдох 5.5 с для гармонии сердца"),
        Scape("Meditation", "Medium Tibetan Singing Bowl", Category.SCIENCE_MEDITATION, noteEn = "160 mm hand-forged Nepalese bowl · Warm balanced resonance", noteRu = "Средняя непальская чаша 160 мм · Тёплый резонанс"),
        Scape("Meditation", "Large Tibetan Singing Bowl", Category.SCIENCE_MEDITATION, noteEn = "301 mm hand-forged Nepalese bowl · Deep low fundamental", noteRu = "Большая непальская чаша 301 мм · Глубокий низкий тон"),
        Scape("Nature", "Sakura Blossom", Category.NATURE, noteEn = "Spring cherry blossom breeze & gentle morning birdsong", noteRu = "Весенний ветер в цветущей сакуре и пение птиц"),
        Scape("Nature", "Desert Wind", Category.NATURE, noteEn = "Open Sahara dunes · Natural acoustic desert wind", noteRu = "Открытые дюны Сахары · Живой ветер пустыни"),
        Scape("Vipassana", "Vipassana Interval Bell (5 min)", Category.VIPASSANA_BREATH, noteEn = "Pure silence with real Buddhist bell every 5 minutes", noteRu = "Чистая тишина и живой буддийский колокол каждые 5 минут"),
        Scape("Vipassana", "Nadi Shodhana", Category.VIPASSANA_BREATH, noteEn = "Alternate-nostril pranayama · Calm autonomic balance", noteRu = "Поочерёдное дыхание через ноздри · Баланс нервной системы"),
        Scape("Vipassana", "Physiological Sigh", Category.VIPASSANA_BREATH, noteEn = "Stanford double-inhale + long exhale · Rapid stress reset", noteRu = "Двойной вдох и длинный выдох · Быстрое снятие стресса"),
        Scape("Vipassana", "Shamatha Gong", Category.VIPASSANA_BREATH, noteEn = "Real bronze monastery gong · Calm-abiding single focus", noteRu = "Живой монастырский гонг · Практика спокойного сосредоточения"),
        Scape("Vipassana", "Walking Meditation (Chankrama)", Category.VIPASSANA_BREATH, noteEn = "Mindful slow step cadence · Lift · Move · Place", noteRu = "Осознанный медленный шаг · Подъём · Перенос · Опора"),
        Scape("Science", "Gamma 40 Hz Pulse (No Headphones)", Category.BINAURAL, binaural = false, noteEn = "MIT GENUS-style 40 Hz auditory pulse · Works on speakers", noteRu = "Пульсация 40 Гц по методу MIT GENUS · Без наушников"),
        Scape("Science", "Alpha 10 Hz Isochronic (No Headphones)", Category.BINAURAL, binaural = false, noteEn = "10 Hz ASSR calm-focus pulse · Works on speakers", noteRu = "Изохронная альфа 10 Гц · Спокойный фокус без наушников"),
        Scape("Meditation", "Chinese Guqin", Category.SCIENCE_MEDITATION, noteEn = "Real pentatonic Guqin zither · Clinically studied anxiety relief", noteRu = "Живой китайский гуцинь · Пентатоника для снятия тревоги"),
        Scape("Meditation", "Chinese Guzheng", Category.SCIENCE_MEDITATION, noteEn = "Solo acoustic Guzheng · Five-Element pentatonic therapy", noteRu = "Акустический гучжэн · Пятиэлементная терапия"),
        Scape("Meditation", "Buddhist Mokugyo & Chant", Category.SCIENCE_MEDITATION, noteEn = "Japanese wooden fish drum & temple chanting · Quiets DMN", noteRu = "Буддийский мокугё и пение · Успокоение ума"),
        Scape("Nature", "Japanese Cedar Forest", Category.NATURE, noteEn = "Real forest bathing (Shinrin-yoku) · Lowers cortisol & HR", noteRu = "Японский кедровый лес (Синрин-йоку) · Снижение стресса"),
        Scape("Meditation", "Sacred Om Chanting", Category.SCIENCE_MEDITATION, noteEn = "Layered resonant Om mantra · fMRI-validated limbic calm", noteRu = "Резонансная мантра Ом · Глубокое успокоение"),
        Scape("Meditation", "Heart Sutra (Tibetan)", Category.SCIENCE_MEDITATION, noteEn = "Authentic Tibetan monastery Prajna Paramita chanting", noteRu = "Сутра Сердца · Тибетский монастырь"),
        Scape("Meditation", "Deep Monastic Om", Category.SCIENCE_MEDITATION, noteEn = "Deep monastic overtone Om drone · Synchronizes HRV", noteRu = "Глубокий монастырский Ом · Гармонизация ритма сердца"),
        Scape("Meditation", "Classic Japanese Koto", Category.SCIENCE_MEDITATION, noteEn = "Traditional solo acoustic Koto · Serene pentatonic calm", noteRu = "Классическое японское кото · Умиротворяющая пентатоника"),
        Scape("Meditation", "Pure Solo Bamboo Flute", Category.SCIENCE_MEDITATION, noteEn = "Soft acoustic bamboo flute · Slow meditative breath", noteRu = "Сольная бамбуковая флейта · Спокойное дыхание"),
        Scape("Meditation", "Chinese Erhu & Nature", Category.SCIENCE_MEDITATION, noteEn = "Lyrical solo Erhu over soft forest rain · Deep emotional calm", noteRu = "Китайский эрху и природа · Глубокое спокойствие"),
        Scape("Meditation", "Om Mani Padme Hum", Category.SCIENCE_MEDITATION, noteEn = "Authentic Tibetan compassion mantra · Quiet focus", noteRu = "Ом Мани Падме Хум · Тибетская мантра сострадания"),
        Scape("Meditation", "Sakura, Sakura", Category.SCIENCE_MEDITATION, noteEn = "Traditional Japanese cherry blossom Koto melody", noteRu = "Сакура, Сакура · Традиционная мелодия на кото"),
        Scape("Meditation", "Zen Tea Strings", Category.SCIENCE_MEDITATION, noteEn = "Delicate Asian strings for tea ceremony & mindful stillness", noteRu = "Чайная церемония · Нежные азиатские струны"),
        Scape("Nature", "Evening Frog Pond", Category.NATURE, noteEn = "Warm natural pond frog chorus at twilight", noteRu = "Пруд с лягушками · Тёплый вечерний хор"),
        Scape("Nature", "Midsummer Cicadas", Category.NATURE, noteEn = "Bright rhythmic East Asian summer cicada chorus", noteRu = "Летние цикады · Живой ритмичный хор"),
        Scape("Nature", "Tsukubai Stone Basin", Category.NATURE, noteEn = "Real Kyoto temple stone basin · Gentle rhythmic water flow", noteRu = "Каменный источник Цукубаи · Киото"),
        Scape("Meditation", "Temple Bonsho Bell", Category.SCIENCE_MEDITATION, noteEn = "Zenkō-ji bronze temple bell · Deep monumental resonance", noteRu = "Храмовый колокол Бонсё · Глубокий бронзовый резонанс"),
        Scape("Nature", "Japanese Suikinkutsu", Category.NATURE, noteEn = "Subterranean ceramic water harp · Crystalline Japanese drops", noteRu = "Суйкинкуцу · Подземная водная арфа Японии"),
        Scape("Nature", "Spring Blossom Honeybees", Category.NATURE, noteEn = "Warm gentle hum of honeybees among blooming cherry blossoms", noteRu = "Пчёлы в цветущей сакуре · Тёплое весеннее жужжание"),
        Scape("Nature", "Japanese Bamboo Grove", Category.NATURE, noteEn = "Swaying bamboo stalks & quiet twilight rustle in Shiga", noteRu = "Японская бамбуковая роща · Мягкий шелест в сумерках"),
        Scape("Meditation", "Kyoto Meditation Bell", Category.SCIENCE_MEDITATION, noteEn = "Resonant Zen meditation bell · Serene temple decay", noteRu = "Медитативный колокол Киото · Мягкое затухание"),
        Scape("Nature", "Mountain Twilight Owls", Category.NATURE, noteEn = "Nocturnal forest owls calling softly in quiet twilight air", noteRu = "Ночные совы · Тихие голоса сумеречного леса"),
    )
    val SCAPES = SOUNDS.map { it.name }
    const val DSP_FIRST = 13

    val STRIP = listOf(
        30, 58, 59, 60, 19, 20, 61, 66, 67, 68, 69, 70,
        21, 13, 31, 32, 14, 15, 35, 36, 37, 38, 39, 40, 71, 72,
        73, 80, 74, 81, 82, 75, 77, 83, 78, 79, 84, 85, 89, 93, 54, 62, 63, 29, 18, 24, 33, 34, 22, 23, 16, 17, 1, 2, 4, 12, 41, 42, 43, 44,
        76, 86, 87, 88, 90, 91, 92, 94, 64, 65, 50, 51, 52, 53, 55, 56, 57, 3, 8, 10, 11, 9, 7, 6, 5, 25, 26, 27, 28, 45, 46, 47, 48, 49, 0,
    )

    fun indicesForCategory(cat: Category): List<Int> =
        STRIP.filter { SOUNDS[it].category == cat }

    fun stripStep(cur: Int, forward: Boolean, isPro: Boolean = true): Int {
        val pool = if (isPro) STRIP else STRIP.filter { !SOUNDS[it].isProOnly }
        val pos = pool.indexOf(cur).let { if (it < 0) 0 else it }
        return pool[(pos + (if (forward) 1 else -1) + pool.size) % pool.size]
    }

    private fun ru() = com.phoneuse.i18n.Lang.tag == "ru"

    fun loc(s: String): String = if (!ru()) s else when (s) {
        "Terhon" -> "Terhon"
        "Meditation" -> "Медитация"
        "Nature" -> "Природа"
        "Binaural" -> "Бинауральные"
        "Science" -> "Наука"
        "Resonance" -> "Резонанс"
        "Breath" -> "Дыхание"
        "Organism" -> "Организм"
        "Singing bowl" -> "Поющая чаша"
        "Temple bell" -> "Храмовый колокол"
        "Rain" -> "Дождь"
        "Pink noise" -> "Розовый шум"
        "White noise" -> "Белый шум"
        "Café" -> "Кафе"
        "Thunderstorm" -> "Гроза"
        "Ocean waves" -> "Океан"
        "Fireplace" -> "Камин"
        "Forest birds" -> "Лес и птицы"
        "Stream" -> "Горный ручей"
        "Brown noise" -> "Коричневый шум"
        "Delta 2 Hz" -> "Дельта 2 Гц"
        "Theta 6 Hz" -> "Тета 6 Гц"
        "Alpha 10 Hz" -> "Альфа 10 Гц"
        "Gamma 40 Hz" -> "Гамма 40 Гц"
        "Pink Noise 1/f" -> "Розовый шум 1/f"
        "Brown Noise 1/f²" -> "Коричневый шум 1/f²"
        "Tibetan Singing Bowls" -> "Тибетские чаши"
        "4-7-8 Breathing" -> "Дыхание 4-7-8"
        "Box Breathing" -> "Квадрат 4-4-4-4"
        "432 Hz Harmonic" -> "Гармония 432 Гц"
        "528 Hz Solfeggio" -> "Сольфеджио 528 Гц"
        "Sacred Om 136.1 Hz" -> "Ом 136.1 Гц"
        "Night crickets" -> "Ночные сверчки"
        "Pine wind" -> "Ветер в соснах"
        "Winter silence" -> "Зимняя тишина"
        "Deep cave" -> "Глубокая пещера"
        "Monastery gong" -> "Монастырский гонг"
        "Anapana breath" -> "Дыхание Анапана"
        "Schumann 7.83 Hz" -> "Шуман 7.83 Гц"
        "Isochronic Theta 5.5 Hz" -> "Изохронная тета 5.5 Гц"
        "174 Hz Grounding" -> "Заземление 174 Гц"
        "396 Hz Release" -> "Освобождение 396 Гц"
        "SMR 14 Hz Focus" -> "SMR 14 Гц · Концентрация"
        "Deep Theta 4.5 Hz" -> "Глубокая тета 4.5 Гц"
        "Epsilon 0.5 Hz" -> "Эпсилон 0.5 Гц"
        "40 Hz + Pink Mask" -> "40 Гц + розовая маска"
        "285 Hz Restoration" -> "Восстановление 285 Гц"
        "852 Hz Clarity" -> "Ясность 852 Гц"
        "Crystal Bowl" -> "Хрустальная чаша"
        "Shakuhachi Breath" -> "Флейта сякухати"
        "Zen Water Drop" -> "Капли воды дзен"
        "Deep Tanpura" -> "Глубокая танпура"
        "Arctic Aurora" -> "Полярное сияние"
        "Bamboo Rain" -> "Бамбуковый дождь"
        "Midnight Ocean" -> "Полуночный океан"
        "Alpine Mist" -> "Альпийский туман"
        "Thermal Spring" -> "Термальный источник"
        "Vipassana" -> "Випассана"
        "Shishi-odoshi" -> "Сиси-одоси (бамбук)"
        "Kyoto Bamboo Grove" -> "Бамбуковая роща Киото"
        "Temple Roof Rain" -> "Дождь в храме"
        "Fūrin Wind Chimes" -> "Колокольчики фурин"
        "Small Tibetan Singing Bowl" -> "Маленькая тибетская чаша"
        "Azure Onsen Spring" -> "Лазурный источник"
        "Zen Garden Night" -> "Ночной сад дзен"
        "Monastery Morning" -> "Утро в монастыре"
        "Vipassana Body Scan" -> "Випассана · Скан тела"
        "Metta Bhavana" -> "Метта · Доброта"
        "Zen Breath Counting 1–10" -> "Дзен-счёт дыхания 1–10"
        "Coherent Breathing 5.5s" -> "Когерентное 5.5 с"
        "Medium Tibetan Singing Bowl" -> "Средняя тибетская чаша"
        "Large Tibetan Singing Bowl" -> "Большая тибетская чаша"
        "Sakura Blossom" -> "Цветущая сакура"
        "Desert Wind" -> "Ветер пустыни"
        "Vipassana Interval Bell (5 min)" -> "Колокол Випассаны · 5 мин"
        "Nadi Shodhana" -> "Нади Шодхана"
        "Physiological Sigh" -> "Физиологический вздох"
        "Shamatha Gong" -> "Шаматха · Гонг"
        "Walking Meditation (Chankrama)" -> "Медитация при ходьбе"
        "Gamma 40 Hz Pulse (No Headphones)" -> "Гамма 40 Гц · Без наушников"
        "Alpha 10 Hz Isochronic (No Headphones)" -> "Альфа 10 Гц · Без наушников"
        "Chinese Guqin" -> "Китайский гуцинь"
        "Chinese Guzheng" -> "Китайский гучжэн"
        "Buddhist Mokugyo & Chant" -> "Мокугё и храмовое пение"
        "Japanese Cedar Forest" -> "Кедровый лес · Синрин-йоку"
        "Sacred Om Chanting" -> "Священная мантра Ом"
        "Heart Sutra (Tibetan)" -> "Сутра Сердца · Тибет"
        "Deep Monastic Om" -> "Глубокий монастырский Ом"
        "Classic Japanese Koto" -> "Классическое японское кото"
        "Pure Solo Bamboo Flute" -> "Сольная бамбуковая флейта"
        "Chinese Erhu & Nature" -> "Китайский эрху и природа"
        "Om Mani Padme Hum" -> "Ом Мани Падме Хум"
        "Sakura, Sakura" -> "Сакура, Сакура"
        "Zen Tea Strings" -> "Чайная церемония · Струны"
        "Evening Frog Pond" -> "Пруд с лягушками"
        "Midsummer Cicadas" -> "Летние цикады"
        "Tsukubai Stone Basin" -> "Каменный источник Цукубаи"
        "Temple Bonsho Bell" -> "Храмовый колокол Бонсё"
        "Japanese Suikinkutsu" -> "Водная арфа Суйкинкуцу"
        "Spring Blossom Honeybees" -> "Пчёлы в цветущей сакуре"
        "Japanese Bamboo Grove" -> "Японская бамбуковая роща"
        "Kyoto Meditation Bell" -> "Медитативный колокол Киото"
        "Mountain Twilight Owls" -> "Ночные совы в сумерках"
        else -> s
    }

    fun loc2(s: String): String = if (!ru()) s else when (s) {
        "Sound on" -> "Звук включён"
        "Sound off" -> "Звук выключен"
        "No Sound" -> "Без звука"
        "Silent meditation" -> "Тихая медитация"
        else -> s
    }

    fun soundName(i: Int) = loc(SOUNDS[i.coerceIn(0, SOUNDS.lastIndex)].name)
    fun note(i: Int): String {
        val s = SOUNDS[i.coerceIn(0, SOUNDS.lastIndex)]
        return if (ru()) s.noteRu else s.noteEn
    }
    fun title(i: Int): String = header(i) + " · " + soundName(i)
    fun hint() = if (ru()) "← Свайп звуков →   ↑ Сцена и меню" else "← Swipe sounds →   ↑ Scene & menu"
    fun header(i: Int): String {
        val s = SOUNDS[i.coerceIn(0, SOUNDS.lastIndex)]
        return if (ru()) s.category.labelRu else s.category.labelEn
    }

    val scene = mutableStateOf(true)
    private var sceneLoaded = false
    fun scene(c: Context): Boolean {
        if (!sceneLoaded) {
            scene.value = c.getSharedPreferences("organism_sound", 0).getBoolean("scene", true)
            sceneLoaded = true
        }
        return scene.value
    }
    fun setScene(c: Context, on: Boolean) {
        c.getSharedPreferences("organism_sound", 0).edit().putBoolean("scene", on).apply()
        sceneLoaded = true
        scene.value = on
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
        if (silentMode(c)) setSilentMode(c, false)
    }

    fun toggle(c: Context): Boolean {
        if (silentMode(c)) {
            setSilentMode(c, false)
            setEnabled(c, true)
            return true
        }
        val v = !enabled(c)
        setEnabled(c, v)
        return v
    }

    fun setEnabled(c: Context, value: Boolean) {
        c.getSharedPreferences("organism_sound", 0).edit().putBoolean("enabled", value).apply()
        initialized = true
        enabled.value = value
        if (value && silentMode(c)) {
            c.getSharedPreferences("organism_sound", 0).edit().putBoolean("silent_mode_v5", false).apply()
            silentModeState.value = false
        }
    }

    fun fadeOutAndDisable(c: Context, onDone: (() -> Unit)? = null) {
        if (!enabled(c) || silentMode(c)) {
            setEnabled(c, false)
            onDone?.invoke()
            return
        }
        val kind = scape(c)
        when {
            ScienceAudioEngine.Mode.fromScape(kind) != null -> {
                ScienceAudioEngine.fadeOutAndStop(durationMs = 1200L) {
                    setEnabled(c, false)
                    onDone?.invoke()
                }
            }
            AmbientLoops.hasLoop(kind) -> {
                AmbientLoops.fadeOutAndStop(durationMs = 1200L) {
                    setEnabled(c, false)
                    onDone?.invoke()
                }
            }
            else -> {
                setEnabled(c, false)
                onDone?.invoke()
            }
        }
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
        val silent = silentMode(context)
        val vol = volume(context)
        val audio = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
        val allowed = on && !silent && !muted && foreground && !recording.value
        var focus by remember { mutableStateOf(false) }
        val request = remember(audio) {
            AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setOnAudioFocusChangeListener { change -> focus = change == AudioManager.AUDIOFOCUS_GAIN }
                .build()
        }
        // Keep audio focus alive during fade-out drain (~900 ms) so pauses & stops never clip.
        LaunchedEffect(allowed, request) {
            if (allowed) {
                while (!focus) {
                    if (audio.mode == AudioManager.MODE_NORMAL && audio.activeRecordingConfigurations.isEmpty()) {
                        focus = audio.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
                    }
                    if (!focus) kotlinx.coroutines.delay(1500)
                }
            } else {
                kotlinx.coroutines.delay(900)
                if (focus) {
                    runCatching { audio.abandonAudioFocusRequest(request) }
                    focus = false
                }
            }
        }
        DisposableEffect(request) {
            onDispose {
                AmbientLoops.fadeOutAndStop(durationMs = 250L)
                ScienceAudioEngine.fadeOutAndStop(durationMs = 250L)
                runCatching { audio.abandonAudioFocusRequest(request) }
            }
        }

        val kind = scape(context)
        val dspMode = ScienceAudioEngine.Mode.fromScape(kind)
        val shouldPlay = allowed && focus
        var activeEngine by remember { mutableStateOf("none") }

        LaunchedEffect(shouldPlay, kind) {
            if (!shouldPlay) {
                AmbientLoops.fadeOutAndStop(AmbientLoops.DEFAULT_FADE_OUT_MS)
                ScienceAudioEngine.fadeOutAndStop(ScienceAudioEngine.DEFAULT_FADE_OUT_MS)
                activeEngine = "none"
                return@LaunchedEffect
            }
            val switching = activeEngine != "none"
            // Debounce rapid swiping/scrolling between tracks so intermediate scenes never spawn audio switches.
            if (switching) kotlinx.coroutines.delay(190L)
            val fadeInMs = if (switching) ScienceAudioEngine.CROSSFADE_IN_MS else ScienceAudioEngine.DEFAULT_FADE_IN_MS
            val crossfadeOutMs = ScienceAudioEngine.CROSSFADE_OUT_MS
            when {
                dspMode != null -> {
                    if (activeEngine == "loop") AmbientLoops.fadeOutAndStop(crossfadeOutMs)
                    ScienceAudioEngine.setAppContext(context)
                    ScienceAudioEngine.start(dspMode, vol, fadeInMs = fadeInMs, crossfadeOutMs = crossfadeOutMs)
                    activeEngine = "dsp"
                }
                AmbientLoops.hasLoop(kind) -> {
                    if (activeEngine == "dsp") ScienceAudioEngine.fadeOutAndStop(crossfadeOutMs)
                    AmbientLoops.start(context, kind, vol, fadeInMs = fadeInMs, crossfadeOutMs = crossfadeOutMs)
                    activeEngine = "loop"
                }
            }
        }
    }
}
