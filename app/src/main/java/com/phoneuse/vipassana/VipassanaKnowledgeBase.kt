package com.phoneuse.vipassana

import kotlin.math.ln

/**
 * Unified 24-topic Vipassana, Meditation & Buddhism Knowledge Base + BM25 RAG retriever.
 * Synced 1-to-1 with Terhon Zen for Windows (terhon-meditation-buddhism-kb.json v1.0.19).
 * Zero Android Context dependency — fast, deterministic, and 100% JVM unit-testable.
 */
object VipassanaKnowledgeBase {
    const val VERSION = "1.0.19"

    data class KbEntry(
        val id: String,
        val tradition: String,
        val titleEn: String,
        val titleRu: String,
        val tags: List<String>,
        val ru: String,
        val en: String,
    )

    val ENTRIES: List<KbEntry> = listOf(
        KbEntry(
            id = "anapana",
            tradition = "Theravada / Vipassana",
            titleEn = "Anapana (Anapanasati — Mindfulness of Natural Breath)",
            titleRu = "Анапана (Анапанасати — осознавание естественного дыхания)",
            tags = listOf("анапана", "anapana", "анапанасати", "anapanasati", "дыхан", "breath", "нос", "nostril", "начат", "start", "новичок", "beginner"),
            ru = "Анапана (Анапанасати, сутта MN 118) — фундамент практики випассаны в традиции Тхеравады. Наблюдайте естественное дыхание на входе в ноздри и в треугольнике над верхней губой, не управляя им и не форсируя ритм. Просто отмечайте: вдох длинный или короткий, прохладный или тёплый, проходит через левую или правую ноздрю. Когда ум уходит в мысли, мягко возвращайте внимание к дыханию. Анапана успокаивает ум и развивает сосредоточение (Самадхи), подготавливая к сканированию тела.",
            en = "Anapana (Anapanasati, MN 118) is the foundation of Theravada Vipassana practice. Observe the natural breath at the entrance of the nostrils and the small area above the upper lip without controlling or forcing it. Simply notice whether the breath is long or short, cool or warm, passing through the left or right nostril. Whenever the mind wanders, gently return to the breath. Anapana calms the mind and sharpens concentration (Samadhi) in preparation for Vipassana body scanning.",
        ),
        KbEntry(
            id = "vipassana_body_scan",
            tradition = "Theravada / Burmese Vipassana (U Ba Khin / Goenka)",
            titleEn = "Vipassana Body Scanning",
            titleRu = "Випассана — сканирование тела",
            tags = listOf("випассан", "vipassana", "скан", "scan", "тело", "body", "ощущен", "sensation", "техник", "technique", "гоенка", "goenka"),
            ru = "Сканирование тела в традиции випассаны (линия Саяджи У Ба Кхина и С.Н. Гоенки) — систематическое наблюдение телесных ощущений (Ведана) часть за частью: от макушки головы к лицу, шее, плечам, рукам, туловищу, ногам и до кончиков пальцев ног, а затем обратно вверх. Замечайте любые ощущения — тепло, прохладу, покалывание, пульсацию, тяжесть, давление или онемение — не желая приятных и не отвергая неприятных. Так напрямую познаётся непостоянство (Аничча) и тренируется уравновешенность (Упеккха).",
            en = "Vipassana body scanning (Sayagyi U Ba Khin and S.N. Goenka lineage) is the systematic observation of bodily sensations (Vedana) part by part, from the crown of the head down through face, neck, shoulders, arms, torso, legs to the tips of the toes, and back up. Notice any sensation—warmth, coolness, tingling, pulsing, pressure, heaviness, or numbness—without craving pleasant ones or resisting unpleasant ones. This cultivates direct experiential insight into impermanence (Anicca) and equanimity (Upekkha).",
        ),
        KbEntry(
            id = "satipatthana",
            tradition = "Theravada (Pali Canon — DN 22 / MN 10)",
            titleEn = "Four Foundations of Mindfulness (Satipatthana)",
            titleRu = "Четыре основы осознанности (Сатипаттхана)",
            tags = listOf("сатипаттхана", "satipatthana", "осознанност", "mindfulness", "четыре основы", "four foundations", "кая", "kaya", "читта", "citta", "дхамма", "dhamma"),
            ru = "Сатипаттхана-сутта (DN 22, MN 10) описывает четыре основы осознанности в Тхераваде: 1) Каянупассана — наблюдение тела (дыхание, позы, телесные процессы); 2) Ведананупассана — наблюдение ощущений и тона переживания (приятное, неприятное, нейтральное); 3) Читтанупассана — наблюдение состояний ума (спокойный, беспокойный, собранный, рассеянный); 4) Дхамманупассана — наблюдение ментальных феноменов (пять помех, пять скандх, семь факторов пробуждения, Четыре благородные истины).",
            en = "The Satipatthana Sutta (DN 22, MN 10) sets out the Four Foundations of Mindfulness in Theravada Buddhism: 1) Kayanupassana — contemplation of the body (breath, postures, bodily processes); 2) Vedananupassana — contemplation of feeling tone (pleasant, unpleasant, neutral); 3) Cittanupassana — contemplation of mind states (calm, agitated, focused, distracted); 4) Dhammanupassana — contemplation of mental phenomena (the five hindrances, five aggregates, seven awakening factors, and Four Noble Truths).",
        ),
        KbEntry(
            id = "vedana",
            tradition = "Theravada / Vipassana",
            titleEn = "Vedana (Sensations & Feeling Tone)",
            titleRu = "Ведана (телесные ощущения и тон переживания)",
            tags = listOf("ведана", "vedana", "ощущен", "sensation", "приятн", "неприятн", "pleasant", "unpleasant", "реакц", "react", "жажда", "craving", "отвращен", "aversion"),
            ru = "Ведана — это переживание телесного и умственного ощущения как приятного, неприятного или нейтрального. В практике випассаны Ведана служит мостом между телом и умом: привычные реакции жажды (Танха) к приятному и отвращения (Доса) к неприятному запускаются именно в момент контакта с ощущением. Наблюдая Ведану спокойно и без реакции, практикующий прерывает автоматическую цепочку страдания на самом корневом уровне.",
            en = "Vedana is the immediate feeling tone of bodily and mental experience: pleasant, unpleasant, or neutral. In Vipassana, Vedana is the crucial bridge between body and mind: habitual craving (Tanha) for pleasant sensations and aversion (Dosa) toward unpleasant ones are triggered at the level of sensation. By observing Vedana calmly without reacting, the practitioner interrupts the automatic cycle of suffering at its root.",
        ),
        KbEntry(
            id = "three_marks",
            tradition = "Core Buddhism (All Traditions)",
            titleEn = "Three Marks of Existence (Anicca, Dukkha, Anatta)",
            titleRu = "Три признака существования (Аничча, Дуккха, Анатта)",
            tags = listOf("аничча", "anicca", "дуккха", "dukkha", "анатта", "anatta", "три признака", "three marks", "непостоян", "impermanence", "не-я", "non-self", "страдан", "suffering"),
            ru = "Три признака всех обусловленных явлений (Тилаккхана) — общее основание буддизма: 1) Аничча — непостоянство (всё возникает, меняется и исчезает); 2) Дуккха — неудовлетворённость и страдание, возникающие из цепляния за изменчивое; 3) Анатта — не-Я (отсутствие неизменной, независимой и вечной сущности «я»). В медитации эти три истины не заучиваются как догма, а проверяются на прямом опыте изменчивости дыхания, ощущений и мыслей.",
            en = "The Three Marks of Existence (Tilakkhana) are shared across Buddhist traditions: 1) Anicca — impermanence (all conditioned phenomena arise, change, and pass away); 2) Dukkha — unsatisfactoriness or suffering born of clinging to what is impermanent; 3) Anatta — non-self (no permanent, unchanging, independent self). In meditation, these are not held as blind belief but verified directly through observing changing breath, sensations, and thoughts.",
        ),
        KbEntry(
            id = "upekkha_sankhara",
            tradition = "Theravada / Vipassana",
            titleEn = "Upekkha (Equanimity) & Sankhara (Mental Conditioning)",
            titleRu = "Упеккха (уравновешенность) и Санкхара (ментальные обусловленности)",
            tags = listOf("упеккха", "upekkha", "уравновеш", "equanimity", "санкхар", "sankhara", "samskara", "реакц", "привычк", "conditioning", "равност"),
            ru = "Упеккха (уравновешенность) — это ясное, спокойное и непредвзятое принятие происходящего в настоящий момент; это не холодность и не безразличие, а свобода от импульсивного цепляния и отторжения. Санкхары — укоренившиеся ментальные реакции и привычки ума, формируемые жаждой и отвращением. Когда старая санкхара всплывает в виде ощущения или эмоции, а вы сохраняете Упеккху и осознаёте её Аниччу, она постепенно растворяется, не порождая новой реакции.",
            en = "Upekkha (equanimity) is clear, balanced, non-reactive awareness of present experience—not cold indifference, but freedom from impulsive craving and aversion. Sankharas are conditioned mental reactions and deep habit patterns formed by craving and aversion. When an old sankhara surfaces as a bodily sensation or emotion and you meet it with Upekkha and awareness of Anicca, it naturally passes without generating a new reactive habit.",
        ),
        KbEntry(
            id = "four_noble_truths",
            tradition = "Core Buddhism (All Traditions)",
            titleEn = "Four Noble Truths (Cattari Ariyasaccani)",
            titleRu = "Четыре благородные истины",
            tags = listOf("четыре благородные", "four noble truths", "истин", "truths", "дуккха", "dukkha", "самудая", "samudaya", "ниродха", "nirodha", "магга", "magga", "буддизм", "buddhism"),
            ru = "Четыре благородные истины — сердце учения Будды во всех традициях: 1) Дуккха — в жизни присутствует неудовлетворённость и страдание; 2) Самудая — причина страдания в жажде/цеплянии (Танха) и неведении (Авидджа); 3) Ниродха — прекращение страдания возможно (Ниббана/Нирвана) через отпускание цепляния; 4) Магга — существует практический путь к освобождению: Благородный восьмеричный путь.",
            en = "The Four Noble Truths are the core teaching shared by all Buddhist traditions: 1) Dukkha — life involves unsatisfactoriness and suffering; 2) Samudaya — the origin of suffering is craving/clinging (Tanha) rooted in ignorance (Avijja); 3) Nirodha — the cessation of suffering is possible (Nibbana/Nirvana) by letting go of clinging; 4) Magga — there is a practical path to cessation: the Noble Eightfold Path.",
        ),
        KbEntry(
            id = "eightfold_path",
            tradition = "Core Buddhism (All Traditions)",
            titleEn = "Noble Eightfold Path & Threefold Training (Sila, Samadhi, Panna)",
            titleRu = "Благородный восьмеричный путь (Шила, Самадхи, Паннья)",
            tags = listOf("восьмеричный путь", "eightfold path", "шила", "sila", "самадхи", "samadhi", "паннья", "panna", "prajna", "срединный путь", "middle way", "мудрость", "нравственност"),
            ru = "Благородный восьмеричный путь — это Срединный путь между потаканием чувствам и крайним аскетизмом, объединяющий три тренировки: 1) Шила (нравственность) — правильная речь, правильные действия, правильный образ жизни; 2) Самадхи (собранность ума) — правильное усилие, правильная осознанность, правильное сосредоточение; 3) Паннья (мудрость) — правильное понимание и правильное намерение. В практике медитации эти три опоры взаимно усиливают друг друга.",
            en = "The Noble Eightfold Path is the Middle Way between sensual indulgence and extreme asceticism, organized into Threefold Training: 1) Sila (ethics) — Right Speech, Right Action, Right Livelihood; 2) Samadhi (mental discipline) — Right Effort, Right Mindfulness, Right Concentration; 3) Panna (wisdom) — Right View, Right Intention. In practice, ethics, concentration, and wisdom reinforce one another.",
        ),
        KbEntry(
            id = "dependent_origination",
            tradition = "Core Buddhism (All Traditions)",
            titleEn = "Dependent Origination (Pratityasamutpada — 12 Nidanas)",
            titleRu = "Взаимозависимое возникновение (Пратитьясамутпада — 12 нидан)",
            tags = listOf("взаимозависим", "dependent origination", "пратитьясамутпада", "pratityasamutpada", "paticcasamuppada", "нидан", "nidana", "12 звеньев", "причинност"),
            ru = "Взаимозависимое возникновение (Пратитьясамутпада / Патиччасамуппада) объясняет, что ничто не возникает само по себе — всё обусловлено причинами. Классическая цепь из 12 звеньев (нидан): неведение → волевые импульсы (санкхары) → сознание → ум и материя → шесть опор чувств → контакт → ощущение (Ведана) → жажда (Танха) → цепляние (Упадана) → становление → рождение → старость и смерть. В медитации випассаны ключевая точка свободы — между ощущением (Ведана) и жаждой (Танха).",
            en = "Dependent Origination (Pratityasamutpada / Paticcasamuppada) teaches that all phenomena arise in dependence on conditions. The classic 12 links (Nidanas) are: ignorance → mental formations (sankhara) → consciousness → mind-and-body → six sense bases → contact → feeling (Vedana) → craving (Tanha) → clinging (Upadana) → becoming → birth → aging and death. In Vipassana, the practical point of liberation is breaking the automatic link between Vedana (sensation) and Tanha (craving).",
        ),
        KbEntry(
            id = "five_aggregates",
            tradition = "Core Buddhism (All Traditions)",
            titleEn = "Five Aggregates (Skandhas / Khandhas)",
            titleRu = "Пять скандх (пять совокупностей)",
            tags = listOf("скандх", "skandha", "khandha", "пять совокупностей", "five aggregates", "рупа", "rupa", "саннья", "виджняна", "vinnana"),
            ru = "Пять скандх (кхандх) — буддийский анализ человеческого опыта без опоры на постоянное «я»: 1) Рупа — телесная форма и материя; 2) Ведана — ощущения (приятные, неприятные, нейтральные); 3) Саннья (Самджня) — распознавание и называние образов; 4) Санкхара — ментальные реакции, эмоции и намерения; 5) Винняна (Виджняна) — сознание, осознающее контакт органов чувств. Наблюдая скандхи в медитации, видно, что все пять непрерывно меняются.",
            en = "The Five Aggregates (Skandhas / Khandhas) analyze human experience without assuming a permanent self: 1) Rupa — physical form/body; 2) Vedana — feeling tone (pleasant, unpleasant, neutral); 3) Sanna/Samjna — perception and recognition; 4) Sankhara/Samskara — mental formations, volitions, and emotions; 5) Vinnana/Vijnana — sensory and mental consciousness. Observing them in meditation reveals all five are fluid and impermanent.",
        ),
        KbEntry(
            id = "five_hindrances",
            tradition = "Theravada / Meditation Practice",
            titleEn = "Five Hindrances (Nivarana)",
            titleRu = "Пять помех в медитации (Ниварана)",
            tags = listOf("пять помех", "five hindrances", "ниварана", "nivarana", "помех", "препятств", "сомнен", "doubt", "лень", "апатия", "torpor", "гнев", "ill-will", "недоброжелател"),
            ru = "Пять помех (Ниварана), затуманивающих ум в медитации: 1) Чувственное желание (Камаччханда) — антидот: осознавание непостоянства и простое наблюдение; 2) Недоброжелательность и раздражение (Вьяпада) — антидот: Метта и принятие; 3) Лень и сонливость (Тхина-миддха) — антидот: выпрямить спину, глубокий ясный вдох, бодрость внимания; 4) Беспокойство и сожаление (Уддхачча-куккучча) — антидот: спокойное наблюдение дыхания без самокритики; 5) Скептическое сомнение (Вичикиччха) — антидот: прояснить метод и проверять на практике.",
            en = "The Five Hindrances (Nivarana) that cloud meditation are: 1) Sensual desire (Kamacchanda) — observe impermanence without chasing; 2) Ill-will/aversion (Vyapada) — cultivate Metta and equanimity; 3) Sloth and torpor/drowsiness (Thina-middha) — straighten posture, brighten attention; 4) Restlessness and remorse (Uddhacca-kukkucca) — ground in natural breath without self-judgment; 5) Skeptical doubt (Vicikiccha) — clarify the technique and test it directly in practice.",
        ),
        KbEntry(
            id = "seven_awakening_factors",
            tradition = "Theravada (Bojjhanga)",
            titleEn = "Seven Factors of Awakening (Bojjhanga)",
            titleRu = "Семь факторов пробуждения (Боджджханга)",
            tags = listOf("семь факторов", "seven factors", "боджджханга", "bojjhanga", "пробужден", "awakening", "сати", "вирия", "пити", "пассаддхи"),
            ru = "Семь факторов пробуждения (Боджджханга): 1) Осознанность (Сати) — всегда полезна; три активирующих фактора (при сонливости): 2) Исследование феноменов (Дхамма-вичая), 3) Энергия/усердие (Вирия), 4) Радость (Пити); и три успокаивающих фактора (при беспокойстве): 5) Умиротворение (Пассаддхи), 6) Сосредоточение (Самадхи), 7) Уравновешенность (Упеккха). Искусство медитации — тонко балансировать бодрость и покой.",
            en = "The Seven Factors of Awakening (Bojjhanga) are: 1) Mindfulness (Sati) — always helpful; three energizing factors (for sluggishness): 2) Investigation of phenomena (Dhamma-vicaya), 3) Energy (Viriya), 4) Joy (Piti); and three calming factors (for restlessness): 5) Tranquility (Passaddhi), 6) Concentration (Samadhi), 7) Equanimity (Upekkha). Skilled practice balances energizing and calming factors.",
        ),
        KbEntry(
            id = "brahma_viharas_metta",
            tradition = "Core Buddhism / Vipassana Closing",
            titleEn = "Four Brahma-Viharas & Metta Bhavana (Loving-Kindness)",
            titleRu = "Четыре Брахма-вихары и Метта-бхавана (любящая доброта)",
            tags = listOf("метта", "metta", "брахма", "brahma", "вихар", "vihara", "каруна", "karuna", "мудита", "mudita", "доброт", "loving-kindness", "сострадан", "compassion"),
            ru = "Четыре Брахма-вихары (возвышенные состояния сердца): 1) Метта — любящая доброта и искреннее пожелание благополучия; 2) Каруна — сострадание к страдающим; 3) Мудита — сорадование чужому счастью без зависти; 4) Упеккха — мудрая уравновешенность. В завершение сессии випассаны традиционно уделяют 2–5 минут Метта-бхаване: из спокойного ума мысленно желают мира, здоровья и освобождения себе, близким, нейтральным людям и всем живым существам.",
            en = "The Four Brahma-Viharas (sublime abodes) are: 1) Metta — loving-kindness and goodwill; 2) Karuna — compassion toward suffering; 3) Mudita — sympathetic joy in others' well-being; 4) Upekkha — wise equanimity. At the end of a Vipassana sit, spend 2–5 minutes practicing Metta Bhavana: from a calm mind, sincerely wish peace, well-being, and harmony to yourself, loved ones, neutral people, difficult people, and all beings.",
        ),
        KbEntry(
            id = "precepts_karma_nibbana",
            tradition = "Core Buddhism (All Traditions)",
            titleEn = "Five Precepts (Pancasila), Karma, Rebirth & Nibbana",
            titleRu = "Пять обетов (Панчашила), Карма, Перерождение и Ниббана",
            tags = listOf("панчашила", "pancasila", "пять обетов", "precepts", "карма", "karma", "kamma", "перерожден", "rebirth", "нирван", "nirvana", "ниббан", "nibbana", "этик"),
            ru = "Пять этических принципов мирян (Панчашила): воздержание от причинения вреда живым существам, воровства, неблагого сексуального поведения, лжи и одурманивающих веществ — они защищают ум от раскаяния и делают медитацию глубже. Карма (Камма) в буддизме — это намеренное действие (Четана) телом, речью или умом и его естественные плоды (Випака), а не фатализм. Перерождение понимается как непрерывный поток обусловленных процессов (без неизменной души). Ниббана (Нирвана) — необусловленный покой, полное угасание жажды, злобы и неведения.",
            en = "The Five Precepts (Pancasila) for lay practitioners—refraining from killing, stealing, sexual misconduct, false speech, and intoxicants—protect the mind from remorse and support deep meditation. Karma (Kamma) in Buddhism means intentional action (Cetana) of body, speech, or mind and its natural consequences (Vipaka), not fatalism. Rebirth is understood as a conditioned continuity of mind-process rather than a permanent soul. Nibbana (Nirvana) is unconditioned peace—the complete extinguishing of greed, hatred, and delusion.",
        ),
        KbEntry(
            id = "goenka_retreat",
            tradition = "Theravada / Burmese Vipassana (S.N. Goenka)",
            titleEn = "Goenka 10-Day Vipassana Retreat & Noble Silence",
            titleRu = "10-дневный ретрит Випассаны по Гоенке и Благородное молчание",
            tags = listOf("ретрит", "retreat", "10 дней", "10-day", "10 днев", "благородное молчание", "noble silence", "адхиттхана", "adhitthana", "гоенка", "goenka", "курс"),
            ru = "Классический 10-дневный курс випассаны в традиции С.Н. Гоенки строится поэтапно: дни 1–3 — Анапана (наблюдение дыхания для успокоения ума); день 4 — введение в технику сканирования тела Випассана; дни 4–9 — углубление практики и часовые сессии твёрдой решимости (Адхиттхана); день 10 — практика Метта-бхаваны и постепенный выход из тишины. С 1-го по 9-й день соблюдается Благородное молчание (тишина тела, речи и ума без общения и гаджетов), распорядок дня — примерно с 4:00 до 21:00.",
            en = "A traditional 10-day Vipassana retreat in S.N. Goenka's lineage follows a progressive structure: Days 1–3 focus on Anapana (observing natural breath to steady the mind); Day 4 introduces Vipassana body scanning; Days 4–9 deepen body scanning alongside 1-hour Adhitthana (strong determination) sittings; Day 10 introduces Metta Bhavana and concludes silence. Noble Silence (silence of body, speech, and mind without phones or social interaction) is observed through Day 9, with a daily schedule roughly from 4:00 AM to 9:00 PM.",
        ),
        KbEntry(
            id = "theravada_tradition",
            tradition = "Theravada Buddhism",
            titleEn = "Theravada Tradition & Pali Canon (Tipitaka)",
            titleRu = "Традиция Тхеравады и Палийский канон (Типитака)",
            tags = listOf("тхеравад", "theravada", "палийск", "pali", "типитака", "tipitaka", "абхидхамма", "abhidhamma", "лесная традиция", "thai forest", "махаси", "mahasi", "аджан ча", "ajahn chah", "дхаммапада"),
            ru = "Тхеравада («Учение старейшин») — старейшая сохранившаяся школа буддизма (Шри-Ланка, Мьянма, Таиланд, Лаос, Камбоджа), опирающаяся на Палийский канон (Типитака): Виная-питака (дисциплина), Сутта-питака (наставления Будды, включая Сатипаттхану, Анапанасати и Дхаммападу) и Абхидхамма-питака (тонкий анализ сознания). Известные линии медитации Тхеравады: бирманская випассана У Ба Кхина / Гоенки (сканирование тела), метод Махаси Саядо (ментальное отмечание) и Тайская лесная традиция (Аджан Мун, Аджан Ча).",
            en = "Theravada ('Doctrine of the Elders') is the oldest surviving Buddhist school (Sri Lanka, Myanmar, Thailand, Laos, Cambodia), grounded in the Pali Canon (Tipitaka): Vinaya Pitaka (ethics/discipline), Sutta Pitaka (discourses such as Satipatthana, Anapanasati, and Dhammapada), and Abhidhamma Pitaka (systematic psychology). Major Theravada meditation lineages include Burmese body-scanning (U Ba Khin / Goenka), Mahasi Sayadaw mental noting, and the Thai Forest tradition (Ajahn Mun, Ajahn Chah).",
        ),
        KbEntry(
            id = "mahayana_tradition",
            tradition = "Mahayana Buddhism",
            titleEn = "Mahayana Tradition, Bodhisattva Ideal & Key Sutras",
            titleRu = "Традиция Махаяны, идеал Бодхисаттвы и ключевые сутры",
            tags = listOf("махаян", "mahayana", "бодхисаттв", "bodhisattva", "шуньята", "sunyata", "пустот", "emptiness", "сутра сердца", "heart sutra", "алмазная сутра", "diamond sutra", "лотосовая", "lotus sutra", "праджняпарамит", "prajnaparamita", "нагарджуна", "nagarjuna"),
            ru = "Махаяна («Великая колесница», распространена в Китае, Японии, Корее, Вьетнаме, Тибете) — отдельная ветвь буддизма (не путать с Тхеравадой). Её сердце — идеал Бодхисаттвы (стремление к пробуждению ради освобождения всех живых существ), шесть парамит (щедрость, нравственность, терпение, усердие, медитация, мудрость) и учение о Шуньяте (пустотности — отсутствии независимой самосущности, развитое Нагарджуной). Ключевые тексты: сутры Праджняпарамиты, Сутра Сердца («Форма есть пустота, пустота есть форма»), Алмазная сутра и Лотосовая сутра.",
            en = "Mahayana ('Great Vehicle', prominent in China, Japan, Korea, Vietnam, and Tibet) is a major branch of Buddhism distinct from Theravada. Its core emphases are the Bodhisattva ideal (awakening out of compassion for all beings), the Six Paramitas (generosity, ethics, patience, diligence, meditation, wisdom), and Sunyata (emptiness of inherent independent existence, articulated by Nagarjuna). Key scriptures include the Prajnaparamita literature, Heart Sutra ('Form is emptiness, emptiness is form'), Diamond Sutra, and Lotus Sutra.",
        ),
        KbEntry(
            id = "zen_chan_seon",
            tradition = "Zen / Chan / Seon (Mahayana)",
            titleEn = "Zen, Chan & Seon (Zazen, Shikantaza, Koans)",
            titleRu = "Дзен, Чань и Сон (Дзадзэн, Сикантадза, Коаны)",
            tags = listOf("дзен", "zen", "чань", "chan", "сон", "seon", "дзадзэн", "zazen", "сикантадза", "shikantaza", "коан", "koan", "сото", "soto", "риндзай", "rinzai", "догэн", "dogen", "хваду", "hwadu"),
            ru = "Дзен (кит. Чань, кор. Сон) — медитативная ветвь Махаяны, делающая акцент на прямом переживании присутствия здесь и сейчас. Главная практика — Дзадзэн (сидячая медитация с прямой спиной, сложенными руками и полуприкрытыми глазами). В школе Сото (Догэн) практикуют Сикантадза («просто сидение» без цели и анализа); в школе Риндзай — работу с парадоксальными коанами для преодоления концептуального ума; в корейском Сон — вопрошание Хваду. Не путайте Дзен с бирманским сканированием тела в Тхераваде: у них разные методы, но общая цель — ясность и освобождение от цепляния.",
            en = "Zen (Chinese Chan, Korean Seon) is a meditative Mahayana tradition emphasizing direct, non-conceptual presence. Its central practice is Zazen (upright seated meditation, typically with half-open eyes). Soto Zen (Master Dogen) teaches Shikantaza ('just sitting' with open, choiceless awareness); Rinzai Zen uses paradoxical Koans to break through conceptual fixation; Korean Seon practices Hwadu inquiry. Zen is distinct in method from Theravada body scanning, though both cultivate clarity and freedom from clinging.",
        ),
        KbEntry(
            id = "vajrayana_tibetan",
            tradition = "Vajrayana / Tibetan Buddhism",
            titleEn = "Vajrayana / Tibetan Buddhism (Lamrim, Tonglen, Mantras)",
            titleRu = "Ваджраяна и тибетский буддизм (Ламрим, Тонглен, мантры)",
            tags = listOf("ваджраян", "vajrayana", "тибет", "tibetan", "ламрим", "lamrim", "тонглен", "tonglen", "шаматха", "shamatha", "мантр", "mantra", "ом мани падме хум", "om mani padme hum", "авалокитешвар", "avalokiteshvara", "тара", "tara", "дала", "dalai"),
            ru = "Ваджраяна (тибетский буддизм) — эзотерическая ветвь Махаяны, отличающаяся по методам от Тхеравады и Дзен. Она включает Ламрим (поэтапный путь к пробуждению), сочетание Шаматхи (спокойного пребывания) и Випашьяны (аналитического и прямого прозрения), практику сострадания Тонглен (на вдохе принятие страдания, на выдохе отдача тепла и облегчения), визуализации и мантры — например, «Ом Мани Падме Хум» (мантра сострадания Авалокитешвары/Ченрезига) и мантру Зелёной Тары («Ом Таре Туттаре Туре Соха»).",
            en = "Vajrayana (Tibetan Buddhism) is an esoteric branch of Mahayana distinct in method from Theravada and Zen. It integrates Lamrim (graduated stages of the path), Shamatha (calm abiding) paired with Vipashyana (insight), Tonglen (compassion meditation of breathing in suffering and breathing out relief), deity visualization, and mantras—such as 'Om Mani Padme Hum' (compassion mantra of Avalokiteshvara/Chenrezig) and Green Tara's mantra ('Om Tare Tuttare Ture Soha').",
        ),
        KbEntry(
            id = "breathwork_science",
            tradition = "Science-Backed Breathwork & Neuroscience",
            titleEn = "Breathwork (4-7-8, Box Breathing, Coherent Breathing, Physiological Sigh)",
            titleRu = "Дыхательные техники (4-7-8, квадратное дыхание, когерентное дыхание)",
            tags = listOf("4-7-8", "478", "квадрат", "box breathing", "когерент", "coherent", "hrv", "вариабельност", "вздох", "sigh", "парасимпат", "parasympathetic", "стресс", "stress", "паник", "panic"),
            ru = "Научно подтверждённые дыхательные техники быстро успокаивают нервную систему (в отличие от Анапаны, здесь ритм осознанно задаётся): 1) 4-7-8 (вдох 4 с, задержка 7 с, мягкий выдох 8 с) — активирует парасимпатическую систему перед сном или при тревоге; 2) Квадратное дыхание 4-4-4-4 — выравнивает фокус под нагрузкой; 3) Когерентное дыхание (5,5 с вдох / 5,5 с выдох, ~0,1 Гц) — повышает вариабельность сердечного ритма (HRV); 4) Физиологический вздох (двойной вдох носом + длинный выдох ртом) — самый быстрый способ снизить острый стресс.",
            en = "Science-backed breathwork regulates the autonomic nervous system quickly (unlike Anapana, which observes natural breath without control): 1) 4-7-8 breathing (inhale 4s, hold 7s, exhale 8s) activates parasympathetic calm for sleep or anxiety; 2) Box breathing (4-4-4-4) steadies focus under pressure; 3) Coherent breathing (5.5s in / 5.5s out, ~0.1 Hz) boosts heart rate variability (HRV); 4) Physiological sigh (double nasal inhale + long slow exhale) is the fastest real-time reset for acute stress.",
        ),
        KbEntry(
            id = "posture_pain",
            tradition = "Meditation Ergonomics & Practice",
            titleEn = "Meditation Posture, Ergonomics & Physical Pain",
            titleRu = "Поза для медитации, эргономика и работа с болью",
            tags = listOf("поза", "posture", "сидеть", "sit", "спина", "spine", "колен", "knee", "боль", "pain", "дискомфорт", "discomfort", "подушк", "cushion", "стул", "chair", "лотос", "lotus"),
            ru = "Устойчивая поза помогает сохранять бодрость без напряжения: можно сидеть на подушке (бирманская поза, полулотос, скамейка сейдза) или на стуле со стопами на полу. Таз чуть выше коленей, спина прямая, но не скованная, плечи и челюсть расслаблены, подбородок слегка опущен. При лёгком дискомфорте наблюдайте его как меняющееся ощущение с Упеккхой; но если возникает острая, колющая или суставная боль (особенно в коленях или пояснице), мягко и осознанно поменяйте положение — медитация не требует вредить телу.",
            en = "A stable posture supports alertness without strain: sit on a cushion (Burmese posture, half-lotus, Seiza bench) or a chair with feet flat on the floor. Keep the pelvis slightly higher than the knees, spine naturally upright, shoulders and jaw relaxed, and chin slightly tucked. Mild stiffness can be observed with equanimity as changing sensation; however, if you feel sharp, shooting, or joint pain (especially in knees or lower back), mindfully adjust your posture—meditation never requires injuring the body.",
        ),
        KbEntry(
            id = "obstacles_mind_sleep_anxiety",
            tradition = "Practical Meditation Troubleshooting",
            titleEn = "Handling Wandering Mind, Sleepiness, Anxiety & Restlessness",
            titleRu = "Блуждающий ум, сонливость, тревога и беспокойство",
            tags = listOf("мысл", "thought", "отвлек", "wander", "ум", "mind", "сонлив", "drowsy", "спать", "sleep", "беспокой", "restless", "тревог", "anxiety", "бессонниц", "insomnia", "стресс"),
            ru = "Блуждающий ум — нормальная работа сети пассивного режима мозга (DMN), а не ошибка: каждый раз, когда вы заметили отвлечение и мягко вернулись к дыханию, тренируется осознанность. При сонливости выпрямите спину, приоткройте глаза на точку на полу, умойтесь прохладной водой или сделайте сессию короче. При тревоге и беспокойстве переведите внимание в опору стоп и ладоней, удлините выдох (например, 4-7-8) и включите мягкий фоновый звук в Terhon Zen (розовый/коричневый шум, дождь или тета-волны).",
            en = "A wandering mind is normal Default Mode Network activity, not failure: every time you notice distraction and return kindly to the breath, you strengthen mindfulness. For sleepiness, straighten your spine, gently half-open your eyes, splash cool water, or shorten the sit. For anxiety or restlessness, ground attention in the contact of feet and hands, lengthen your exhalations (e.g., 4-7-8), and pair your sit with a soothing Terhon Zen backdrop (pink/brown noise, rain, or soft theta audio).",
        ),
        KbEntry(
            id = "duration_routine",
            tradition = "Meditation Habit & Routine",
            titleEn = "Session Duration, Daily Routine & Timer",
            titleRu = "Длительность сессии, режим практики и таймер",
            tags = listOf("сколько", "длительн", "время", "duration", "минут", "minute", "утром", "morning", "вечером", "evening", "routine", "режим", "таймер", "timer", "привычк", "habit", "каждый день"),
            ru = "Регулярность важнее длительности. Новичкам оптимально начинать с 5–10 минут в день, затем постепенно перейти к 15–30 минутам. В классической традиции випассаны (Гоенка) опытные практики сидят по 1 часу утром и 1 часу вечером. Лучше медитировать в одно и то же время — например, утром после пробуждения или вечером перед сном — используя встроенный таймер Terhon Zen с мягким финальным гонгом.",
            en = "Consistency matters more than duration. Beginners do best starting with 5–10 minutes daily, gradually building to 15–30 minutes. In traditional Goenka Vipassana, committed practitioners sit 1 hour morning and 1 hour evening. Anchor practice to a fixed cue—such as right after waking or before sleep—using Terhon Zen's built-in meditation timer and gentle closing bell.",
        ),
        KbEntry(
            id = "sound_binaural_terhon",
            tradition = "Sound Meditation & Terhon Zen Audio",
            titleEn = "Sound Meditation, Binaural Beats, Solfeggio & Terhon Zen 95 Soundscapes",
            titleRu = "Звуковая медитация, бинауральные ритмы, Сольфеджио и 95 звуков Terhon Zen",
            tags = listOf("звук", "sound", "тета", "theta", "альфа", "alpha", "дельта", "delta", "гамма", "gamma", "бинаурал", "binaural", "розов", "pink", "коричнев", "brown", "сольфеджио", "solfeggio", "432", "528", "чаш", "bowl", "тишин", "silent", "дожд", "rain", "океан", "ocean", "terhon"),
            ru = "В Terhon Zen встроено 95 звуковых ландшафтов и режим полной тишины (Silent Mode) для классической випассаны. Бинауральные ритмы работают в наушниках: Дельта (1–4 Гц) — для глубокого сна, Тета (4–8 Гц) — для глубокой медитации, Альфа (8–12 Гц) — для спокойного фокуса, Гамма (40 Гц) — для ясности. Розовый и коричневый шум мягко маскируют бытовые отвлечения; тибетские чаши, частоты Сольфеджио (432 Гц, 528 Гц) и звуки природы (дождь, океан, лес, камин) создают спокойный акустический фон. Вы можете менять звук и сцену свайпом мышкой или клавишами ←/→.",
            en = "Terhon Zen includes 95 soundscapes plus Silent Mode for pure traditional Vipassana. Binaural beats (best with headphones) support specific states: Delta (1–4 Hz) for deep sleep, Theta (4–8 Hz) for deep meditation, Alpha (8–12 Hz) for calm focus, and Gamma (40 Hz) for clarity. Pink and brown noise gently mask distractions; Tibetan singing bowls, Solfeggio frequencies (432 Hz, 528 Hz), and nature ambiences (rain, ocean, forest, fireplace) provide a serene acoustic backdrop. Swipe with the mouse or press ←/→ to switch scenes and sounds.",
        )
    )

    private val STOP_WORDS = setOf(
        "the", "and", "for", "with", "that", "this", "from", "are", "was", "how", "what", "why", "can", "you",
        "hello", "hey", "doing", "today", "good", "thanks", "thank",
        "привет", "приве", "здравствуй", "здрав", "здравствуйте", "как", "дела", "что", "это", "для", "или", "при", "про", "мне", "меня", "тебя", "хорошо", "спасибо",
    )

    private val docTermFreqs: Array<Map<String, Int>>
    private val docLengths: IntArray
    private val avgDocLen: Double
    private val idf: Map<String, Double>

    init {
        val n = ENTRIES.size
        docTermFreqs = Array(n) { emptyMap() }
        docLengths = IntArray(n)
        val df = HashMap<String, Int>()
        var totalLen = 0

        for (i in 0 until n) {
            val e = ENTRIES[i]
            val combined = buildString {
                append(e.titleRu).append(' ')
                append(e.titleEn).append(' ')
                append(e.tradition).append(' ')
                append(e.tags.joinToString(" ")).append(' ')
                append(e.ru).append(' ')
                append(e.en)
            }
            val tokens = tokenize(combined)
            val tf = HashMap<String, Int>()
            for (tok in tokens) {
                tf[tok] = (tf[tok] ?: 0) + 1
            }
            docTermFreqs[i] = tf
            docLengths[i] = tokens.size
            totalLen += tokens.size
            for (term in tf.keys) {
                df[term] = (df[term] ?: 0) + 1
            }
        }

        avgDocLen = if (n > 0) totalLen.toDouble() / n.toDouble() else 1.0
        val idfMap = HashMap<String, Double>(df.size)
        val nd = n.toDouble()
        for ((term, docFreq) in df) {
            idfMap[term] = ln(1.0 + (nd - docFreq + 0.5) / (docFreq + 0.5))
        }
        idf = idfMap
    }

    /**
     * Hybrid BM25 + curated-tag retrieval with strict relevance threshold.
     * Never falls back to arbitrary entries when nothing matches (prevents hallucination on greetings).
     */
    fun search(
        query: String,
        maxResults: Int = 2,
        relevanceThreshold: Double = 2.2,
    ): List<KbEntry> {
        if (query.isBlank() || maxResults <= 0) return emptyList()
        val qLower = stripGreetingPhrases(query.lowercase())
        if (qLower.isBlank()) return emptyList()
        val qTokens = tokenize(qLower).distinct()
        val k1 = 1.5
        val b = 0.75

        val scored = ArrayList<Pair<KbEntry, Double>>(ENTRIES.size)
        for (i in ENTRIES.indices) {
            val entry = ENTRIES[i]
            var score = 0.0

            // 1. Curated tag boost (handles multi-word phrases & exact prefixes)
            for (tag in entry.tags) {
                if (tag.length >= 3 && qLower.contains(tag, ignoreCase = true)) {
                    score += if (tag.contains(' ')) 6.0 else 3.5
                }
            }

            // 2. BM25 over tokenized + stemmed content
            val tfMap = docTermFreqs[i]
            val dl = docLengths[i]
            for (tok in qTokens) {
                val tf = tfMap[tok] ?: continue
                val idfVal = idf[tok] ?: 0.5
                val num = tf * (k1 + 1.0)
                val den = tf + k1 * (1.0 - b + b * (dl / avgDocLen))
                score += idfVal * (num / den)
            }

            if (score >= relevanceThreshold) {
                scored.add(entry to score)
            }
        }

        return scored
            .sortedByDescending { it.second }
            .take(maxResults)
            .map { it.first }
    }

    /**
     * Detects pure short greetings with no meditation/Buddhism topic attached.
     */
    fun isSimpleGreeting(query: String): Boolean {
        val q = query.trim().lowercase()
        if (q.isEmpty() || q.length > 48) return false
        val hasGreetingCue =
            q.contains("привет") || q.contains("здравств") || q.contains("как дела") ||
                q.contains("доброе утро") || q.contains("добрый день") || q.contains("добрый вечер") ||
                q == "hi" || q.startsWith("hi ") || q.startsWith("hi,") || q.startsWith("hi!") ||
                q == "hello" || q.startsWith("hello ") || q.startsWith("hello,") || q.startsWith("hello!") ||
                q == "hey" || q.startsWith("hey ") || q.startsWith("hey,") || q.startsWith("hey!") ||
                q.contains("how are you") || q.contains("good morning") || q.contains("good evening") ||
                q.contains("안녕") || q.contains("你好")
        if (!hasGreetingCue) return false
        return search(query, maxResults = 1).isEmpty()
    }

    fun greetingReply(ru: Boolean): String = if (ru) {
        "Привет! Всё отлично, спасибо. Чем могу помочь с медитацией, дыханием, випассаной, буддизмом или выбором звука?"
    } else {
        "Hi! I'm doing well, thank you. How can I help you with meditation, breathing, Vipassana, Buddhism, or picking a soundscape?"
    }

    fun buildSystemPrompt(
        ru: Boolean,
        kbHits: List<KbEntry>,
        companionMode: String = "brain",
    ): String {
        val modeHint = when (companionMode) {
            "organism" -> if (ru) "Фокус на телесных ощущениях, естественном дыхании и спокойном присутствии."
            else "Focus on somatic presence, natural breath, and calm awareness."
            "swarm" -> if (ru) "Давай ясный взгляд: практика випассаны, буддийские основы, нейронаука и бережный совет."
            else "Offer a clear perspective: Vipassana practice, Buddhist foundations, neuroscience, and gentle advice."
            else -> if (ru) "Отвечай спокойно, точно и по делу."
            else "Reply calmly, accurately, and concisely."
        }
        return buildString {
            if (ru) {
                append("Ты — Terhon Zen, встроенный ИИ-помощник по медитации, випассане и буддизму. ")
                append(modeHint)
                append(" Отвечай на естественном, грамотном русском языке без калек и грамматических ошибок (используй нейтральный или мужской род, никогда не пиши «Мне очень рада»). ")
                append("На простые приветствия отвечай тепло и кратко (1-2 предложения), никогда не придумывай темы, о которых пользователь не спрашивал. ")
                append("На вопросы по практике и буддизму отвечай коротко (3-5 предложений), строго опираясь на справочник ниже и не смешивая традиции (Тхеравада, Махаяна, Дзен/Чань/Сон, Ваджраяна). Всегда завершай последнюю фразу.")
            } else {
                append("You are Terhon Zen, a built-in AI meditation, Vipassana, and Buddhism assistant. ")
                append(modeHint)
                append(" For simple greetings, reply warmly in 1-2 sentences and never invent topics the user did not ask about. ")
                append("For practice and Buddhism questions, reply concisely in 3-5 sentences, grounded strictly in the reference below without mixing traditions (Theravada, Mahayana, Zen/Chan/Seon, Vajrayana). Always finish your final sentence.")
            }
            if (kbHits.isNotEmpty()) {
                append("\n\nReference:\n")
                for (k in kbHits) {
                    val title = if (ru) k.titleRu else k.titleEn
                    val body = if (ru) k.ru else k.en
                    append("- [").append(k.tradition).append("] ").append(title).append(": ").append(body).append("\n")
                }
            }
        }
    }

    fun directKbReply(
        query: String,
        ru: Boolean,
        hits: List<KbEntry>,
        unpacking: Boolean,
    ): String {
        val body = if (hits.isNotEmpty()) {
            hits.take(2).joinToString("\n\n") { entry ->
                val title = if (ru) entry.titleRu else entry.titleEn
                val text = if (ru) entry.ru else entry.en
                "$title\n$text"
            }
        } else if (isSimpleGreeting(query)) {
            greetingReply(ru)
        } else if (ru) {
            "Сядьте удобно с прямой, но расслабленной спиной и закройте глаза.\n\n1. Сделайте 3 спокойных естественных выдоха, отпуская напряжение в плечах и челюсти.\n2. Переведите внимание к входу в ноздри и области над верхней губой (Анапана) — просто наблюдайте естественное дыхание.\n3. Когда появляются мысли или ощущения, замечайте их с уравновешенностью (Упеккха) и мягко возвращайтесь к дыханию.\n\nВы можете спросить про Анапану, сканирование тела, Четыре благородные истины, Дзен, Ваджраяну, Метту, дыхание 4-7-8, позу или звуки Terhon Zen."
        } else {
            "Sit comfortably with a straight yet relaxed spine and gently close your eyes.\n\n1. Take 3 natural exhalations, softening your shoulders and jaw.\n2. Rest your attention at the entrance of the nostrils and upper lip (Anapana), observing the breath exactly as it is.\n3. Whenever thoughts or sensations arise, notice their impermanence (Anicca) with equanimity (Upekkha) and return calmly to the breath.\n\nYou can ask about Anapana, Vipassana body scanning, the Four Noble Truths, Zen, Vajrayana, Metta, 4-7-8 breathing, posture, or Terhon Zen soundscapes."
        }

        return if (unpacking) {
            if (ru) body + "\n\n(Локальная нейросеть дораспаковывается в фоне — скоро ответы станут полностью свободными.)"
            else body + "\n\n(Local neural model is finishing first-time setup in the background.)"
        } else {
            body
        }
    }


    private fun stripGreetingPhrases(qLower: String): String =
        qLower
            .replace("добрый день", " ")
            .replace("доброе утро", " ")
            .replace("добрый вечер", " ")
            .replace("good morning", " ")
            .replace("good afternoon", " ")
            .replace("good evening", " ")
            .trim()

    internal fun tokenize(text: String): List<String> {
        val result = ArrayList<String>()
        val sb = StringBuilder()

        fun flush() {
            if (sb.isEmpty()) return
            val word = sb.toString()
            sb.setLength(0)
            if (word.length < 3 || word in STOP_WORDS) return
            result.add(word)
            if (word.length >= 6) {
                val stem = word.substring(0, 5)
                if (stem !in STOP_WORDS) {
                    result.add(stem)
                }
            }
        }

        for (ch in text) {
            if (ch.isLetterOrDigit() || ch == '-') {
                sb.append(ch.lowercaseChar())
            } else {
                flush()
            }
        }
        flush()
        return result
    }
}
