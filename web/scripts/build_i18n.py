#!/usr/bin/env python3
"""Write UI and scene translations for the 16 web languages."""
from __future__ import annotations

import json
import sys
from pathlib import Path

WEB = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(Path(__file__).resolve().parent))
from scene_names import SCENE as EXTRA_SCENE

CAT = json.loads((WEB / "lib/catalogue.json").read_text(encoding="utf-8"))

UI = {
    "en": {
        "ask": "Ask anything", "menu": "Menu", "done": "Done", "noSound": "No Sound",
        "vipassana": "Vipassana", "binaural": "Binaural", "meditation": "Meditation", "nature": "Nature",
        "timer": "Timer", "bell": "Bell", "darkTheme": "Dark Theme", "language": "Language",
        "history": "Keep chat history", "historyHint": "Off by default for a clear mind",
        "soundOn": "Sound on", "soundOff": "Sound off", "headphones": "Use headphones",
        "meditate": "Meditate", "thinking": "Reflecting...",
        "kbNote": "From the Terhon Zen guide, not a live model.",
        "vipassanaPrompt": "Guide me through a brief Vipassana session: Anapana and body scan.",
        "voiceChat": "Voice chat", "homeLink": "terhon.com",
        "crisis": "If you are in danger or thinking about suicide, please contact local emergency services now. This assistant cannot provide crisis care.",
        "medical": "This is not medical care. If this is an emergency, contact local emergency services now.",
        "offline": "You appear to be offline. The guide can still help.",
        "send": "Send",
        "privacy": "Questions are sent to outside AI services, which may store them, so please don't share personal data.",
        "chatError": "The chat could not answer just now.",
        "guideLead": "This is the built-in Terhon Zen guide, not a live model.",
    },
    "ru": {
        "ask": "Спроси о медитации", "menu": "Меню", "done": "Готово", "noSound": "Без звука",
        "vipassana": "Випассана", "binaural": "Бинауральные", "meditation": "Медитация", "nature": "Природа",
        "timer": "Таймер", "bell": "Колокол", "darkTheme": "Тёмная тема", "language": "Язык",
        "history": "Хранить историю чата", "historyHint": "По умолчанию выключено",
        "soundOn": "Звук включён", "soundOff": "Звук выключен", "headphones": "Наденьте наушники",
        "meditate": "Медитация", "thinking": "Размышляю...",
        "kbNote": "Ответ из справочника Terhon Zen, не от живой модели.",
        "vipassanaPrompt": "Проведи короткую сессию випассаны: анапана и сканирование тела.",
        "voiceChat": "Голосовой чат", "homeLink": "terhon.com",
        "crisis": "Если вам угрожает опасность или есть мысли о самоубийстве, сразу обратитесь в местную службу спасения. Этот помощник не оказывает кризисную помощь.",
        "medical": "Это не медицинская помощь. Если ситуация неотложная, сразу обратитесь в местную службу спасения.",
        "offline": "Похоже, нет сети. Справочник всё равно может помочь.",
        "send": "Отправить",
        "privacy": "Вопросы уходят во внешние сервисы ИИ, которые могут их сохранить, поэтому не пишите личные данные.",
        "chatError": "Чат сейчас не смог ответить.",
        "guideLead": "Это встроенный справочник Terhon Zen, не живая модель.",
    },
    "zh": {
        "ask": "问任何问题", "menu": "菜单", "done": "完成", "noSound": "无声",
        "vipassana": "内观", "binaural": "双耳节拍", "meditation": "冥想", "nature": "自然",
        "timer": "定时", "bell": "铃声", "darkTheme": "深色主题", "language": "语言",
        "history": "保留聊天记录", "historyHint": "默认关闭",
        "soundOn": "声音已开", "soundOff": "声音已关", "headphones": "请戴上耳机",
        "meditate": "冥想", "thinking": "正在思考...",
        "kbNote": "来自 Terhon Zen 指南，不是实时模型。",
        "vipassanaPrompt": "请带我做一次简短的内观：安那般那和身体扫描。",
        "voiceChat": "语音聊天", "homeLink": "terhon.com",
        "crisis": "如果你正处于危险或有自杀念头，请立即联系当地紧急服务。此助手无法提供危机干预。",
        "medical": "这不是医疗护理。如果情况紧急，请立即联系当地紧急服务。",
        "offline": "当前似乎离线。指南仍可提供帮助。",
        "send": "发送",
        "privacy": "问题会发送到外部人工智能服务，对方可能会保存，请不要填写个人资料。",
        "chatError": "聊天暂时无法回答。",
        "guideLead": "这是 Terhon Zen 内置指南，不是实时模型。",
    },
    "ko": {
        "ask": "무엇이든 물어보세요", "menu": "메뉴", "done": "완료", "noSound": "무음",
        "vipassana": "위빠사나", "binaural": "바이노럴", "meditation": "명상", "nature": "자연",
        "timer": "타이머", "bell": "종", "darkTheme": "어두운 테마", "language": "언어",
        "history": "대화 기록 유지", "historyHint": "기본값은 꺼짐입니다",
        "soundOn": "소리 켜짐", "soundOff": "소리 꺼짐", "headphones": "헤드폰을 착용해 주세요",
        "meditate": "명상", "thinking": "생각하고 있습니다...",
        "kbNote": "Terhon Zen 안내서의 답이며 실시간 모델이 아닙니다.",
        "vipassanaPrompt": "짧은 위빠사나 안내를 해 주세요. 아나빠나와 바디스캔입니다.",
        "voiceChat": "음성 채팅", "homeLink": "terhon.com",
        "crisis": "위험하거나 자살 생각이 들면 지금 바로 지역 응급 서비스에 연락하세요. 이 도우미는 위기 지원을 제공할 수 없습니다.",
        "medical": "이것은 의료 서비스가 아닙니다. 응급 상황이면 지금 바로 지역 응급 서비스에 연락하세요.",
        "offline": "오프라인인 것 같습니다. 안내서는 계속 도움을 줄 수 있습니다.",
        "send": "보내기",
        "privacy": "질문은 외부 AI 서비스로 전송되며 저장될 수 있으니 개인 정보는 적지 마세요.",
        "chatError": "지금은 채팅이 답하지 못했습니다.",
        "guideLead": "이것은 Terhon Zen 내장 안내서이며 실시간 모델이 아닙니다.",
    },
    "es": {
        "ask": "Pregunta lo que quieras", "menu": "Menú", "done": "Listo", "noSound": "Sin sonido",
        "vipassana": "Vipassana", "binaural": "Binaural", "meditation": "Meditación", "nature": "Naturaleza",
        "timer": "Temporizador", "bell": "Campana", "darkTheme": "Tema oscuro", "language": "Idioma",
        "history": "Guardar historial", "historyHint": "Desactivado por defecto",
        "soundOn": "Sonido activado", "soundOff": "Sonido desactivado", "headphones": "Usa auriculares",
        "meditate": "Meditar", "thinking": "Pensando...",
        "kbNote": "Respuesta de la guía Terhon Zen, no de un modelo en vivo.",
        "vipassanaPrompt": "Guíame en una sesión breve de Vipassana: Anapana y escaneo corporal.",
        "voiceChat": "Chat de voz", "homeLink": "terhon.com",
        "crisis": "Si estás en peligro o piensas en el suicidio, contacta ahora con los servicios de emergencia locales. Este asistente no ofrece atención de crisis.",
        "medical": "Esto no es atención médica. Si es una emergencia, contacta ahora con los servicios de emergencia locales.",
        "offline": "Parece que no hay conexión. La guía aún puede ayudar.",
        "send": "Enviar",
        "privacy": "Las preguntas se envían a servicios de IA externos, que pueden guardarlas, así que no compartas datos personales.",
        "chatError": "El chat no pudo responder ahora.",
        "guideLead": "Esta es la guía integrada de Terhon Zen, no un modelo en vivo.",
    },
    "pt": {
        "ask": "Pergunte o que quiser", "menu": "Menu", "done": "Pronto", "noSound": "Sem som",
        "vipassana": "Vipassana", "binaural": "Binaural", "meditation": "Meditação", "nature": "Natureza",
        "timer": "Temporizador", "bell": "Sino", "darkTheme": "Tema escuro", "language": "Idioma",
        "history": "Manter histórico", "historyHint": "Desligado por padrão",
        "soundOn": "Som ligado", "soundOff": "Som desligado", "headphones": "Use fones de ouvido",
        "meditate": "Meditar", "thinking": "Pensando...",
        "kbNote": "Resposta do guia Terhon Zen, não de um modelo ao vivo.",
        "vipassanaPrompt": "Conduza uma sessão breve de Vipassana: Anapana e varredura do corpo.",
        "voiceChat": "Chat de voz", "homeLink": "terhon.com",
        "crisis": "Se você está em perigo ou pensa em suicídio, procure agora o serviço de emergência local. Este assistente não oferece atendimento de crise.",
        "medical": "Isto não é atendimento médico. Se for uma emergência, procure agora o serviço de emergência local.",
        "offline": "Parece que você está offline. O guia ainda pode ajudar.",
        "send": "Enviar",
        "privacy": "As perguntas vão para serviços externos de IA, que podem guardá-las, então não compartilhe dados pessoais.",
        "chatError": "O chat não conseguiu responder agora.",
        "guideLead": "Este é o guia interno do Terhon Zen, não um modelo ao vivo.",
    },
    "de": {
        "ask": "Frag einfach", "menu": "Menü", "done": "Fertig", "noSound": "Ohne Ton",
        "vipassana": "Vipassana", "binaural": "Binaural", "meditation": "Meditation", "nature": "Natur",
        "timer": "Timer", "bell": "Glocke", "darkTheme": "Dunkles Thema", "language": "Sprache",
        "history": "Chatverlauf behalten", "historyHint": "Standardmäßig aus",
        "soundOn": "Ton an", "soundOff": "Ton aus", "headphones": "Bitte Kopfhörer nutzen",
        "meditate": "Meditieren", "thinking": "Ich denke nach...",
        "kbNote": "Antwort aus dem Terhon Zen Leitfaden, kein Live Modell.",
        "vipassanaPrompt": "Führe mich durch eine kurze Vipassana Sitzung: Anapana und Körperscan.",
        "voiceChat": "Sprachchat", "homeLink": "terhon.com",
        "crisis": "Wenn du in Gefahr bist oder an Suizid denkst, wende dich jetzt an den örtlichen Notruf. Dieser Assistent bietet keine Krisenhilfe.",
        "medical": "Das ist keine medizinische Versorgung. Im Notfall wende dich jetzt an den örtlichen Notruf.",
        "offline": "Du scheinst offline zu sein. Der Leitfaden kann trotzdem helfen.",
        "send": "Senden",
        "privacy": "Fragen gehen an externe KI Dienste, die sie speichern können. Bitte teile keine persönlichen Daten.",
        "chatError": "Der Chat konnte gerade nicht antworten.",
        "guideLead": "Das ist der eingebaute Terhon Zen Leitfaden, kein Live Modell.",
    },
    "fr": {
        "ask": "Demandez ce que vous voulez", "menu": "Menu", "done": "OK", "noSound": "Sans son",
        "vipassana": "Vipassana", "binaural": "Binaural", "meditation": "Méditation", "nature": "Nature",
        "timer": "Minuteur", "bell": "Cloche", "darkTheme": "Thème sombre", "language": "Langue",
        "history": "Conserver l historique", "historyHint": "Désactivé par défaut",
        "soundOn": "Son activé", "soundOff": "Son coupé", "headphones": "Utilisez un casque",
        "meditate": "Méditer", "thinking": "Réflexion...",
        "kbNote": "Réponse du guide Terhon Zen, pas d un modèle en direct.",
        "vipassanaPrompt": "Guide moi pour une courte séance de Vipassana : Anapana et balayage du corps.",
        "voiceChat": "Chat vocal", "homeLink": "terhon.com",
        "crisis": "Si vous êtes en danger ou pensez au suicide, contactez tout de suite les secours locaux. Cet assistant ne peut pas fournir une aide de crise.",
        "medical": "Ceci n est pas un soin médical. En cas d urgence, contactez tout de suite les secours locaux.",
        "offline": "Vous semblez hors ligne. Le guide peut encore aider.",
        "send": "Envoyer",
        "privacy": "Les questions partent vers des services d IA externes, qui peuvent les conserver. Merci de ne pas partager de données personnelles.",
        "chatError": "Le chat n a pas pu répondre pour le moment.",
        "guideLead": "Ceci est le guide intégré Terhon Zen, pas un modèle en direct.",
    },
    "it": {
        "ask": "Chiedi quello che vuoi", "menu": "Menu", "done": "Fatto", "noSound": "Senza suono",
        "vipassana": "Vipassana", "binaural": "Binaurale", "meditation": "Meditazione", "nature": "Natura",
        "timer": "Timer", "bell": "Campana", "darkTheme": "Tema scuro", "language": "Lingua",
        "history": "Conserva la cronologia", "historyHint": "Disattivata di default",
        "soundOn": "Suono attivo", "soundOff": "Suono spento", "headphones": "Usa le cuffie",
        "meditate": "Medita", "thinking": "Sto riflettendo...",
        "kbNote": "Risposta della guida Terhon Zen, non di un modello dal vivo.",
        "vipassanaPrompt": "Guidami in una breve sessione di Vipassana: Anapana e scansione del corpo.",
        "voiceChat": "Chat vocale", "homeLink": "terhon.com",
        "crisis": "Se sei in pericolo o pensi al suicidio, contatta subito i servizi di emergenza locali. Questo assistente non offre aiuto di crisi.",
        "medical": "Questa non è assistenza medica. In caso di emergenza, contatta subito i servizi di emergenza locali.",
        "offline": "Sembra che tu sia offline. La guida può comunque aiutare.",
        "send": "Invia",
        "privacy": "Le domande vanno a servizi di IA esterni, che possono conservarle. Non condividere dati personali.",
        "chatError": "La chat non ha potuto rispondere ora.",
        "guideLead": "Questa è la guida interna di Terhon Zen, non un modello dal vivo.",
    },
    "ja": {
        "ask": "何でも聞いてください", "menu": "メニュー", "done": "完了", "noSound": "無音",
        "vipassana": "ヴィパッサナー", "binaural": "バイノーラル", "meditation": "瞑想", "nature": "自然",
        "timer": "タイマー", "bell": "ベル", "darkTheme": "ダークテーマ", "language": "言語",
        "history": "チャット履歴を残す", "historyHint": "初期設定はオフです",
        "soundOn": "サウンドオン", "soundOff": "サウンドオフ", "headphones": "ヘッドホンを使ってください",
        "meditate": "瞑想", "thinking": "考えています...",
        "kbNote": "Terhon Zen のガイドによる回答で、ライブモデルではありません。",
        "vipassanaPrompt": "短いヴィパッサナーを案内してください。アーナーパーナとボディスキャンです。",
        "voiceChat": "音声チャット", "homeLink": "terhon.com",
        "crisis": "危険を感じている、または自殺を考えている場合は、今すぐ地域の緊急窓口に連絡してください。このアシスタントは危機支援を提供できません。",
        "medical": "これは医療ではありません。緊急の場合は、今すぐ地域の緊急窓口に連絡してください。",
        "offline": "オフラインのようです。ガイドは引き続き使えます。",
        "send": "送信",
        "privacy": "質問は外部の AI サービスに送られ、保存されることがあります。個人情報は書かないでください。",
        "chatError": "チャットは今回答できませんでした。",
        "guideLead": "これは Terhon Zen の内蔵ガイドで、ライブモデルではありません。",
    },
    "hi": {
        "ask": "कुछ भी पूछें", "menu": "मेनू", "done": "हो गया", "noSound": "बिना ध्वनि",
        "vipassana": "विपश्यना", "binaural": "बाइनॉरल", "meditation": "ध्यान", "nature": "प्रकृति",
        "timer": "टाइमर", "bell": "घंटी", "darkTheme": "गहरा रूप", "language": "भाषा",
        "history": "बातचीत सहेजें", "historyHint": "मूल रूप से बंद",
        "soundOn": "ध्वनि चालू", "soundOff": "ध्वनि बंद", "headphones": "हेडफ़ोन लगाएँ",
        "meditate": "ध्यान", "thinking": "सोच रहा हूँ...",
        "kbNote": "यह Terhon Zen मार्गदर्शिका का उत्तर है, जीवंत मॉडल नहीं।",
        "vipassanaPrompt": "एक छोटी विपश्यना सत्र कराएँ: अनापान और शरीर स्कैन।",
        "voiceChat": "आवाज़ से बात", "homeLink": "terhon.com",
        "crisis": "यदि आप खतरे में हैं या आत्महत्या के विचार आ रहे हैं, तो अभी स्थानीय आपात सेवा से संपर्क करें। यह सहायक संकट सहायता नहीं देता।",
        "medical": "यह चिकित्सा सहायता नहीं है। आपात स्थिति में अभी स्थानीय आपात सेवा से संपर्क करें।",
        "offline": "लगता है नेटवर्क नहीं है। मार्गदर्शिका फिर भी मदद कर सकती है।",
        "send": "भेजें",
        "privacy": "प्रश्न बाहरी AI सेवाओं को भेजे जाते हैं, जो उन्हें रख सकती हैं। कृपया निजी जानकारी न लिखें।",
        "chatError": "चैट अभी उत्तर नहीं दे सकी।",
        "guideLead": "यह Terhon Zen की अंतर्निहित मार्गदर्शिका है, जीवंत मॉडल नहीं।",
    },
    "id": {
        "ask": "Tanyakan apa saja", "menu": "Menu", "done": "Selesai", "noSound": "Tanpa suara",
        "vipassana": "Vipassana", "binaural": "Binaural", "meditation": "Meditasi", "nature": "Alam",
        "timer": "Timer", "bell": "Lonceng", "darkTheme": "Tema gelap", "language": "Bahasa",
        "history": "Simpan riwayat chat", "historyHint": "Mati secara bawaan",
        "soundOn": "Suara nyala", "soundOff": "Suara mati", "headphones": "Gunakan headphone",
        "meditate": "Meditasi", "thinking": "Sedang merenung...",
        "kbNote": "Jawaban dari panduan Terhon Zen, bukan model langsung.",
        "vipassanaPrompt": "Pandu saya dalam sesi Vipassana singkat: Anapana dan pemindaian tubuh.",
        "voiceChat": "Chat suara", "homeLink": "terhon.com",
        "crisis": "Jika Anda dalam bahaya atau berpikir untuk bunuh diri, segera hubungi layanan darurat setempat. Asisten ini tidak memberi bantuan krisis.",
        "medical": "Ini bukan perawatan medis. Jika ini darurat, segera hubungi layanan darurat setempat.",
        "offline": "Sepertinya Anda sedang offline. Panduan masih bisa membantu.",
        "send": "Kirim",
        "privacy": "Pertanyaan dikirim ke layanan AI luar, yang mungkin menyimpannya. Mohon jangan bagikan data pribadi.",
        "chatError": "Chat belum bisa menjawab sekarang.",
        "guideLead": "Ini panduan bawaan Terhon Zen, bukan model langsung.",
    },
    "tr": {
        "ask": "Bir şey sorun", "menu": "Menü", "done": "Tamam", "noSound": "Sessiz",
        "vipassana": "Vipassana", "binaural": "Binaural", "meditation": "Meditasyon", "nature": "Doğa",
        "timer": "Zamanlayıcı", "bell": "Çan", "darkTheme": "Koyu tema", "language": "Dil",
        "history": "Sohbet geçmişini tut", "historyHint": "Varsayılan olarak kapalı",
        "soundOn": "Ses açık", "soundOff": "Ses kapalı", "headphones": "Kulaklık kullanın",
        "meditate": "Meditasyon", "thinking": "Düşünüyorum...",
        "kbNote": "Terhon Zen rehberinden yanıt, canlı model değil.",
        "vipassanaPrompt": "Kısa bir Vipassana oturumu yönet: Anapana ve beden taraması.",
        "voiceChat": "Sesli sohbet", "homeLink": "terhon.com",
        "crisis": "Tehlikedeyseniz veya intihar düşünüyorsanız hemen yerel acil servisi arayın. Bu asistan kriz desteği vermez.",
        "medical": "Bu tıbbi bakım değildir. Acil bir durumsa hemen yerel acil servisi arayın.",
        "offline": "Çevrimdışı görünüyorsunuz. Rehber yine de yardımcı olabilir.",
        "send": "Gönder",
        "privacy": "Sorular dış AI hizmetlerine gider ve saklanabilir. Lütfen kişisel veri paylaşmayın.",
        "chatError": "Sohbet şu an yanıt veremedi.",
        "guideLead": "Bu, Terhon Zen içindeki yerleşik rehberdir, canlı model değildir.",
    },
    "vi": {
        "ask": "Hỏi bất cứ điều gì", "menu": "Menu", "done": "Xong", "noSound": "Không âm thanh",
        "vipassana": "Vipassana", "binaural": "Binaural", "meditation": "Thiền", "nature": "Thiên nhiên",
        "timer": "Hẹn giờ", "bell": "Chuông", "darkTheme": "Giao diện tối", "language": "Ngôn ngữ",
        "history": "Giữ lịch sử trò chuyện", "historyHint": "Tắt theo mặc định",
        "soundOn": "Đã bật âm thanh", "soundOff": "Đã tắt âm thanh", "headphones": "Hãy dùng tai nghe",
        "meditate": "Thiền", "thinking": "Đang suy ngẫm...",
        "kbNote": "Câu trả lời từ hướng dẫn Terhon Zen, không phải mô hình trực tiếp.",
        "vipassanaPrompt": "Hãy dẫn tôi qua một buổi Vipassana ngắn: Anapana và quét cơ thể.",
        "voiceChat": "Trò chuyện bằng giọng nói", "homeLink": "terhon.com",
        "crisis": "Nếu bạn đang gặp nguy hiểm hoặc nghĩ đến việc tự tử, hãy liên hệ ngay dịch vụ khẩn cấp địa phương. Trợ lý này không hỗ trợ khủng hoảng.",
        "medical": "Đây không phải chăm sóc y tế. Nếu là tình huống khẩn cấp, hãy liên hệ ngay dịch vụ khẩn cấp địa phương.",
        "offline": "Có vẻ bạn đang ngoại tuyến. Hướng dẫn vẫn có thể giúp.",
        "send": "Gửi",
        "privacy": "Câu hỏi được gửi tới dịch vụ AI bên ngoài, họ có thể lưu lại. Xin đừng chia sẻ dữ liệu cá nhân.",
        "chatError": "Trò chuyện chưa thể trả lời lúc này.",
        "guideLead": "Đây là hướng dẫn có sẵn của Terhon Zen, không phải mô hình trực tiếp.",
    },
    "th": {
        "ask": "ถามอะไรก็ได้", "menu": "เมนู", "done": "เสร็จ", "noSound": "ไม่มีเสียง",
        "vipassana": "วิปัสสนา", "binaural": " binaural", "meditation": "สมาธิ", "nature": "ธรรมชาติ",
        "timer": "ตัวจับเวลา", "bell": "ระฆัง", "darkTheme": "ธีมมืด", "language": "ภาษา",
        "history": "เก็บประวัติแชท", "historyHint": "ปิดไว้เป็นค่าเริ่มต้น",
        "soundOn": "เปิดเสียงแล้ว", "soundOff": "ปิดเสียงแล้ว", "headphones": "กรุณาใช้หูฟัง",
        "meditate": "สมาธิ", "thinking": "กำลังใคร่ครวญ...",
        "kbNote": "คำตอบจากคู่มือ Terhon Zen ไม่ใช่โมเดลสด",
        "vipassanaPrompt": "ช่วยนำการปฏิบัติวิปัสสนาสั้น ๆ: อานาปานะและการสำรวจกาย",
        "voiceChat": "แชทด้วยเสียง", "homeLink": "terhon.com",
        "crisis": "หากคุณอยู่ในอันตรายหรือคิดจะฆ่าตัวตาย โปรดติดต่อหน่วยฉุกเฉินในพื้นที่ทันที ผู้ช่วยนี้ไม่สามารถให้การดูแลภาวะวิกฤตได้",
        "medical": "นี่ไม่ใช่การรักษาพยาบาล หากเป็นเหตุฉุกเฉิน โปรดติดต่อหน่วยฉุกเฉินในพื้นที่ทันที",
        "offline": "ดูเหมือนคุณออฟไลน์ คู่มือยังช่วยได้",
        "send": "ส่ง",
        "privacy": "คำถามถูกส่งไปบริการ AI ภายนอกที่อาจเก็บไว้ โปรดอย่าใส่ข้อมูลส่วนตัว",
        "chatError": "แชทยังตอบไม่ได้ในตอนนี้",
        "guideLead": "นี่คือคู่มือในตัวของ Terhon Zen ไม่ใช่โมเดลสด",
    },
    "ar": {
        "ask": "اسأل عما تريد", "menu": "القائمة", "done": "تم", "noSound": "بلا صوت",
        "vipassana": "فيباسانا", "binaural": "ثنائي الأذن", "meditation": "تأمل", "nature": "طبيعة",
        "timer": "المؤقت", "bell": "الجرس", "darkTheme": "المظهر الداكن", "language": "اللغة",
        "history": "حفظ سجل المحادثة", "historyHint": "مغلق افتراضيا",
        "soundOn": "الصوت يعمل", "soundOff": "الصوت متوقف", "headphones": "استخدم سماعات الرأس",
        "meditate": "تأمل", "thinking": "أتأمل...",
        "kbNote": "إجابة من دليل Terhon Zen، وليست من نموذج مباشر.",
        "vipassanaPrompt": "قدني في جلسة فيباسانا قصيرة: أنابانا ومسح الجسد.",
        "voiceChat": "محادثة صوتية", "homeLink": "terhon.com",
        "crisis": "إذا كنت في خطر أو تفكر في الانتحار، فاتصل الآن بخدمات الطوارئ المحلية. هذا المساعد لا يقدم رعاية الأزمات.",
        "medical": "هذه ليست رعاية طبية. إذا كانت الحالة طارئة، فاتصل الآن بخدمات الطوارئ المحلية.",
        "offline": "يبدو أنك غير متصل. يمكن للدليل أن يساعد مع ذلك.",
        "send": "إرسال",
        "privacy": "تُرسل الأسئلة إلى خدمات ذكاء اصطناعي خارجية قد تحتفظ بها، لذلك لا تشارك بيانات شخصية.",
        "chatError": "لم تستطع المحادثة الإجابة الآن.",
        "guideLead": "هذا دليل Terhon Zen المدمج، وليس نموذجا مباشرا.",
    },
}

# Fix accidental leading space in Thai binaural label.
UI["th"]["binaural"] = "เสียงสองหู"

NAMES = {
    "ru": {},
}

# Scene name translations. Proper names and Hz stay as they are.
SCENE = {
    **EXTRA_SCENE,
    "zh": ["有机体","颂钵","寺庙钟","雨","粉红噪声","白噪声","咖啡馆","雷雨","海浪","壁炉","林中鸟鸣","溪流","棕噪声","Theta 6 Hz","Alpha 10 Hz","Gamma 40 Hz","粉红噪声 1/f","棕噪声 1/f²","西藏颂钵","4-7-8 呼吸","箱式呼吸","Delta 2 Hz","432 Hz 和声","528 Hz 索尔费吉欧","神圣 Om 136.1 Hz","夜蟋蟀","松林风","冬日寂静","深洞","寺院锣","安那般那呼吸","Schumann 7.83 Hz","等时 Theta 5.5 Hz","174 Hz 扎根","396 Hz 释放","SMR 14 Hz 专注","深度 Theta 4.5 Hz","Epsilon 0.5 Hz","40 Hz 加粉红掩蔽","285 Hz 修复","852 Hz 清明","水晶钵","尺八呼吸","禅意水滴","深沉坦普拉","北极光","竹林雨","午夜海洋","高山雾","温泉","添水","京都竹林","寺顶雨","风铃","小西藏颂钵","碧蓝温泉","禅园夜色","寺院清晨","内观身体扫描","慈心观","禅修数息 1-10","共振呼吸 5.5 秒","中西藏颂钵","大西藏颂钵","樱花","沙漠风","内观间隔钟 5 分钟","左右鼻孔呼吸","生理叹息","奢摩他锣","经行","Gamma 40 Hz 脉冲 无需耳机","Alpha 10 Hz 等时 无需耳机","中国古琴","中国古筝","木鱼与诵经","日本杉林","神圣 Om 唱诵","心经 藏传","深沉寺院 Om","日本筝","竹笛独奏","二胡与自然","六字大明咒","樱花 樱花","茶席弦音","暮色蛙塘","盛夏蝉鸣","蹲踞石钵","梵钟","水琴窟","春花蜜蜂","日本竹林","京都禅钟","山间暮枭"],
    "ko": ["오가니즘","싱잉볼","사찰 종","비","핑크 노이즈","화이트 노이즈","카페","뇌우","파도","벽난로","숲의 새","시냇물","브라운 노이즈","Theta 6 Hz","Alpha 10 Hz","Gamma 40 Hz","핑크 노이즈 1/f","브라운 노이즈 1/f²","티베트 싱잉볼","4-7-8 호흡","박스 호흡","Delta 2 Hz","432 Hz 화성","528 Hz 솔페지오","신성한 Om 136.1 Hz","밤 귀뚜라미","소나무 바람","겨울 고요","깊은 동굴","수도원 징","아나빠나 호흡","Schumann 7.83 Hz","등시 Theta 5.5 Hz","174 Hz 그라운딩","396 Hz 이완","SMR 14 Hz 집중","깊은 Theta 4.5 Hz","Epsilon 0.5 Hz","40 Hz와 핑크 마스크","285 Hz 회복","852 Hz 맑음","크리스털 볼","샤쿠하치 호흡","선 물방울","깊은 탄푸라","북극 오로라","대나무 비","한밤의 바다","고산 안개","온천","시시오도시","교토 대나무 숲","절 지붕 빗소리","풍경","작은 티베트 싱잉볼","푸른 온천","선원 밤","수도원 아침","위빠사나 바디스캔","멧타 수행","선 호흡 세기 1-10","공명 호흡 5.5초","중간 티베트 싱잉볼","큰 티베트 싱잉볼","벚꽃","사막 바람","위빠사나 간격 종 5분","나디 쇼다나","생리 한숨","사마타 징","걷기 명상","Gamma 40 Hz 펄스 헤드폰 없이","Alpha 10 Hz 등시 헤드폰 없이","중국 고금","중국 고쟁","목탁과 독경","일본 삼나무 숲","신성한 Om 염송","반야심경 티베트","깊은 수도원 Om","일본 고토","대나무 피리 독주","얼후와 자연","옴 마니 반메 훔","사쿠라 사쿠라","다도 현악","저녁 개구리 연못","한여름 매미","쓰쿠바이 돌확","범종","수킨쿠츠","봄꽃 꿀벌","일본 대나무 숲","교토 명상 종","산속 황혼 올빼미"],
}

def romance_names(words):
    return words

# For languages without a full hand list, build from English with light localization of common words.
COMMON = {
    "es": {"Rain":"Lluvia","Ocean waves":"Olas del mar","Fireplace":"Chimenea","Forest birds":"Aves del bosque","Stream":"Arroyo","Thunderstorm":"Tormenta","Singing bowl":"Cuenco tibetano","Temple bell":"Campana del templo","Night crickets":"Grillos nocturnos","Pine wind":"Viento entre pinos","Winter silence":"Silencio de invierno","Deep cave":"Cueva profunda","Sakura Blossom":"Flor de sakura","Desert Wind":"Viento del desierto","Meditation":"Meditación"},
    "pt": {"Rain":"Chuva","Ocean waves":"Ondas do mar","Fireplace":"Lareira","Forest birds":"Pássaros da floresta","Stream":"Riacho","Thunderstorm":"Tempestade","Singing bowl":"Tigela tibetana","Temple bell":"Sino do templo","Night crickets":"Grilos da noite","Pine wind":"Vento nos pinheiros","Winter silence":"Silêncio de inverno","Deep cave":"Caverna profunda","Sakura Blossom":"Flor de sakura","Desert Wind":"Vento do deserto"},
    "de": {"Rain":"Regen","Ocean waves":"Meereswellen","Fireplace":"Kamin","Forest birds":"Waldvögel","Stream":"Bach","Thunderstorm":"Gewitter","Singing bowl":"Klangschale","Temple bell":"Tempelglocke","Night crickets":"Nachtgrillen","Pine wind":"Kiefernwind","Winter silence":"Winterstille","Deep cave":"Tiefe Höhle","Sakura Blossom":"Kirschblüte","Desert Wind":"Wüstenwind"},
    "fr": {"Rain":"Pluie","Ocean waves":"Vagues","Fireplace":"Cheminée","Forest birds":"Oiseaux de la forêt","Stream":"Ruisseau","Thunderstorm":"Orage","Singing bowl":"Bol chantant","Temple bell":"Cloche du temple","Night crickets":"Grillons de nuit","Pine wind":"Vent dans les pins","Winter silence":"Silence d hiver","Deep cave":"Grotte profonde","Sakura Blossom":"Fleurs de sakura","Desert Wind":"Vent du désert"},
    "it": {"Rain":"Pioggia","Ocean waves":"Onde del mare","Fireplace":"Camino","Forest birds":"Uccelli del bosco","Stream":"Ruscello","Thunderstorm":"Temporale","Singing bowl":"Campana tibetana","Temple bell":"Campana del tempio","Night crickets":"Grilli notturni","Pine wind":"Vento tra i pini","Winter silence":"Silenzio d inverno","Deep cave":"Grotta profonda","Sakura Blossom":"Fiori di sakura","Desert Wind":"Vento del deserto"},
    "ja": {"Rain":"雨","Ocean waves":"波","Fireplace":"暖炉","Forest birds":"森の鳥","Stream":"小川","Thunderstorm":"雷雨","Singing bowl":"シンギングボウル","Temple bell":"寺の鐘","Night crickets":"夜の虫","Pine wind":"松風","Winter silence":"冬の静けさ","Deep cave":"深い洞窟","Sakura Blossom":"桜","Desert Wind":"砂漠の風","Organism":" organism"},
    "hi": {"Rain":"बारिश","Ocean waves":"समुद्र की लहरें","Fireplace":"अंगीठी","Forest birds":"जंगल के पक्षी","Stream":"धारा","Thunderstorm":"आंधी","Singing bowl":"सिंगिंग बाउल","Temple bell":"मंदिर की घंटी","Night crickets":"रात के झींगुर","Pine wind":"चीड़ की हवा","Winter silence":"सर्दी की शांति","Deep cave":"गहरी गुफा","Sakura Blossom":"साकुरा फूल","Desert Wind":"रेगिस्तान की हवा","Organism":"ऑर्गेनिज्म"},
    "id": {"Rain":"Hujan","Ocean waves":"Ombak laut","Fireplace":"Perapian","Forest birds":"Burung hutan","Stream":"Sungai kecil","Thunderstorm":"Badai petir","Singing bowl":"Mangkuk nyanyi","Temple bell":"Lonceng kuil","Night crickets":"Jangkrik malam","Pine wind":"Angin pinus","Winter silence":"Hening musim dingin","Deep cave":"Gua dalam","Sakura Blossom":"Bunga sakura","Desert Wind":"Angin gurun"},
    "tr": {"Rain":"Yağmur","Ocean waves":"Deniz dalgaları","Fireplace":"Şömine","Forest birds":"Orman kuşları","Stream":"Dere","Thunderstorm":"Gök gürültülü fırtına","Singing bowl":"Ses çanağı","Temple bell":"Tapınak çanı","Night crickets":"Gece cırcırları","Pine wind":"Çam rüzgarı","Winter silence":"Kış sessizliği","Deep cave":"Derin mağara","Sakura Blossom":"Sakura çiçeği","Desert Wind":"Çöl rüzgarı"},
    "vi": {"Rain":"Mưa","Ocean waves":"Sóng biển","Fireplace":"Lò sưởi","Forest birds":"Chim rừng","Stream":"Suối","Thunderstorm":"Giông","Singing bowl":"Chuông xoay","Temple bell":"Chuông chùa","Night crickets":"Dế đêm","Pine wind":"Gió thông","Winter silence":"Tĩnh lặng mùa đông","Deep cave":"Hang sâu","Sakura Blossom":"Hoa anh đào","Desert Wind":"Gió sa mạc"},
    "th": {"Rain":"ฝน","Ocean waves":"คลื่นทะเล","Fireplace":"เตาผิง","Forest birds":"นกในป่า","Stream":"ลำธาร","Thunderstorm":"พายุฝนฟ้าคะนอง","Singing bowl":"ขันร้อง","Temple bell":"ระฆังวัด","Night crickets":"จิ้งหรีดยามค่ำ","Pine wind":"ลมในป่าสน","Winter silence":"ความเงียบของฤดูหนาว","Deep cave":"ถ้ำลึก","Sakura Blossom":"ดอกซากุระ","Desert Wind":"ลมทะเลทราย"},
    "ar": {"Rain":"مطر","Ocean waves":"أمواج البحر","Fireplace":"مدفأة","Forest birds":"طيور الغابة","Stream":"جدول","Thunderstorm":"عاصفة رعدية","Singing bowl":"وعاء الغناء","Temple bell":"جرس المعبد","Night crickets":"صراصير الليل","Pine wind":"ريح الصنوبر","Winter silence":"سكون الشتاء","Deep cave":"كهف عميق","Sakura Blossom":"زهر الساكورا","Desert Wind":"ريح الصحراء","Organism":"الكائن"},
}
COMMON["ja"]["Organism"] = " organism"
COMMON["ja"]["Organism"] = "オーガニズム"

NOTE_PREFIX = {
    "es": "Sonido de ", "pt": "Som de ", "de": "Klang: ", "fr": "Son : ", "it": "Suono: ",
    "ja": "音: ", "hi": "ध्वनि: ", "id": "Suara: ", "tr": "Ses: ", "vi": "Âm thanh: ",
    "th": "เสียง: ", "ar": "صوت: ", "zh": "声音：", "ko": "소리: ",
}


HEALTH = [
    "Clinically studied anxiety relief",
    "Five-Element pentatonic therapy",
    "Quiets DMN",
    "Lowers cortisol & HR",
    "fMRI-validated limbic calm",
    "Synchronizes HRV",
    "Deep emotional calm",
    "Serene pentatonic calm",
]


def clean(text: str) -> str:
    value = text.replace("—", ", ").replace("–", "-").replace("·", ", ")
    for phrase in HEALTH:
        value = value.replace(phrase, "").replace("  ", " ")
    return value.strip(" ,.")


def scene_pack(lang: str) -> dict:
    out = {}
    names = SCENE.get(lang)
    for scene in CAT["scenes"]:
        sid = str(scene["id"])
        if lang == "en":
            name, note = scene["name"], scene["noteEn"]
        elif lang == "ru":
            name, note = scene.get("nameRu") or scene["name"], scene.get("noteRu") or scene["noteEn"]
        elif names:
            name = names[scene["id"]]
            note = f"{name}. {scene['noteEn']}"
        else:
            name = COMMON.get(lang, {}).get(scene["name"], scene["name"])
            note = f"{name}. {scene['noteEn']}"
        out[sid] = {"name": clean(name), "note": clean(note)}
    return out


def main() -> None:
    for lang, table in UI.items():
        missing = [k for k in UI["en"] if k not in table]
        if missing:
            raise SystemExit(f"{lang} missing {missing}")
        for value in table.values():
            if "—" in value or "–" in value:
                raise SystemExit(f"dash in {lang}: {value}")
    for lang, names in SCENE.items():
        if len(names) != len(CAT["scenes"]):
            raise SystemExit(f"{lang} scene names {len(names)} != {len(CAT['scenes'])}")
    scenes = {lang: scene_pack(lang) for lang in UI}
    (WEB / "lib/ui-i18n.json").write_text(json.dumps(UI, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    (WEB / "lib/scene-i18n.json").write_text(json.dumps(scenes, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print("languages", len(UI), "scenes", len(CAT["scenes"]))


if __name__ == "__main__":
    main()
