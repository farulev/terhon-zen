import { HREFLANG, LANGS, SITE, absoluteUrl, langPath } from "./site-config.js";

export const SEO = {
  en: {
    title: "Terhon Zen meditation sounds, nature scenes and Vipassana guide",
    description: "Open Terhon Zen in the browser for meditation scenes, nature sounds, binaural tones and a Vipassana guide. Free to use, with no download.",
    about: "Terhon Zen is a free browser app for meditation. It shows full screen scenes with nature sounds, instrument recordings and binaural tones, and includes a Vipassana guide with chat.",
  },
  ru: {
    title: "Terhon Zen: звуки для медитации, природа и гид по випассане",
    description: "Terhon Zen в браузере: сцены для медитации, звуки природы, бинауральные тоны и гид по випассане. Бесплатно и без установки.",
    about: "Terhon Zen это бесплатное приложение в браузере для медитации. Здесь есть полноэкранные сцены, звуки природы, записи инструментов и бинауральные тоны, а также гид по випассане и чат.",
  },
  zh: {
    title: "Terhon Zen 冥想声音、自然场景与内观指引",
    description: "在浏览器打开 Terhon Zen，使用冥想场景、自然声音、双耳节拍和内观指引。免费使用，无需下载。",
    about: "Terhon Zen 是一款免费的浏览器冥想应用。它提供全屏场景、自然声音、乐器录音和双耳节拍，并带有内观指引与聊天。",
  },
  ko: {
    title: "Terhon Zen 명상 소리, 자연 장면, 위빠사나 안내",
    description: "브라우저에서 Terhon Zen을 열어 명상 장면, 자연 소리, 바이노럴 톤, 위빠사나 안내를 사용하세요. 무료이며 설치가 필요 없습니다.",
    about: "Terhon Zen은 브라우저에서 쓰는 무료 명상 앱입니다. 전체 화면 장면, 자연 소리, 악기 녹음, 바이노럴 톤과 위빠사나 안내 및 채팅이 있습니다.",
  },
  es: {
    title: "Terhon Zen: sonidos para meditar, escenas naturales y guía Vipassana",
    description: "Abre Terhon Zen en el navegador para escenas de meditación, sonidos de la naturaleza, tonos binaurales y una guía Vipassana. Gratis y sin descarga.",
    about: "Terhon Zen es una app gratuita en el navegador para meditar. Muestra escenas a pantalla completa con sonidos de la naturaleza, grabaciones de instrumentos y tonos binaurales, e incluye una guía Vipassana con chat.",
  },
  pt: {
    title: "Terhon Zen: sons para meditar, cenas da natureza e guia Vipassana",
    description: "Abra o Terhon Zen no navegador para cenas de meditação, sons da natureza, tons binaurais e um guia Vipassana. Grátis e sem download.",
    about: "O Terhon Zen é um app gratuito no navegador para meditação. Ele mostra cenas em tela cheia com sons da natureza, gravações de instrumentos e tons binaurais, e inclui um guia Vipassana com chat.",
  },
  de: {
    title: "Terhon Zen: Meditationsklänge, Naturszenen und Vipassana Begleitung",
    description: "Öffne Terhon Zen im Browser für Meditationsszenen, Naturklänge, binaurale Töne und eine Vipassana Begleitung. Kostenlos und ohne Download.",
    about: "Terhon Zen ist eine kostenlose Browser App zum Meditieren. Sie zeigt Vollbildszenen mit Naturklängen, Instrumentaufnahmen und binauralen Tönen und enthält eine Vipassana Begleitung mit Chat.",
  },
  fr: {
    title: "Terhon Zen: sons de méditation, scènes de nature et guide Vipassana",
    description: "Ouvrez Terhon Zen dans le navigateur pour des scènes de méditation, des sons de nature, des tons binauraux et un guide Vipassana. Gratuit et sans téléchargement.",
    about: "Terhon Zen est une application gratuite dans le navigateur pour méditer. Elle affiche des scènes plein écran avec des sons de nature, des enregistrements d instruments et des tons binauraux, et propose un guide Vipassana avec chat.",
  },
  it: {
    title: "Terhon Zen: suoni per meditare, scene naturali e guida Vipassana",
    description: "Apri Terhon Zen nel browser per scene di meditazione, suoni della natura, toni binaurali e una guida Vipassana. Gratis e senza download.",
    about: "Terhon Zen è un app gratuita nel browser per la meditazione. Mostra scene a schermo intero con suoni della natura, registrazioni di strumenti e toni binaurali, e include una guida Vipassana con chat.",
  },
  ja: {
    title: "Terhon Zen 瞑想の音、自然の情景、ヴィパッサナー案内",
    description: "ブラウザで Terhon Zen を開き、瞑想の情景、自然音、バイノーラル音、ヴィパッサナー案内を使えます。無料で、ダウンロードは不要です。",
    about: "Terhon Zen はブラウザで使える無料の瞑想アプリです。全画面の情景、自然音、楽器の録音、バイノーラル音があり、ヴィパッサナー案内とチャットも使えます。",
  },
  hi: {
    title: "Terhon Zen ध्यान ध्वनियाँ, प्रकृति दृश्य और विपश्यना मार्गदर्शन",
    description: "ब्राउज़र में Terhon Zen खोलें: ध्यान के दृश्य, प्रकृति की ध्वनियाँ, बाइनॉरल स्वर और विपश्यना मार्गदर्शन। मुफ्त, बिना डाउनलोड।",
    about: "Terhon Zen ध्यान के लिए ब्राउज़र में चलने वाला मुफ्त ऐप है। इसमें पूरे परदे के दृश्य, प्रकृति की ध्वनियाँ, वाद्य रिकॉर्डिंग और बाइनॉरल स्वर हैं, साथ ही विपश्यना मार्गदर्शन और चैट भी है।",
  },
  id: {
    title: "Terhon Zen: suara meditasi, pemandangan alam, dan panduan Vipassana",
    description: "Buka Terhon Zen di browser untuk pemandangan meditasi, suara alam, nada binaural, dan panduan Vipassana. Gratis dan tanpa unduhan.",
    about: "Terhon Zen adalah aplikasi browser gratis untuk meditasi. Aplikasi ini menampilkan pemandangan layar penuh dengan suara alam, rekaman instrumen, dan nada binaural, serta panduan Vipassana dengan chat.",
  },
  tr: {
    title: "Terhon Zen: meditasyon sesleri, doğa sahneleri ve Vipassana rehberi",
    description: "Tarayıcıda Terhon Zen açın: meditasyon sahneleri, doğa sesleri, binaural tonlar ve Vipassana rehberi. Ücretsiz ve indirme yok.",
    about: "Terhon Zen, meditasyon için tarayıcıda çalışan ücretsiz bir uygulamadır. Tam ekran sahneler, doğa sesleri, enstrüman kayıtları ve binaural tonlar sunar; Vipassana rehberi ve sohbet de vardır.",
  },
  vi: {
    title: "Terhon Zen: âm thanh thiền, cảnh thiên nhiên và hướng dẫn Vipassana",
    description: "Mở Terhon Zen trên trình duyệt để dùng cảnh thiền, âm thanh thiên nhiên, âm binaural và hướng dẫn Vipassana. Miễn phí, không cần tải.",
    about: "Terhon Zen là ứng dụng trình duyệt miễn phí để thiền. Ứng dụng hiện cảnh toàn màn hình với âm thanh thiên nhiên, bản thu nhạc cụ và âm binaural, kèm hướng dẫn Vipassana và trò chuyện.",
  },
  th: {
    title: "Terhon Zen เสียงสมาธิ ภาพธรรมชาติ และคำแนะนำวิปัสสนา",
    description: "เปิด Terhon Zen ในเบราว์เซอร์ เพื่อใช้ฉากสมาธิ เสียงธรรมชาติ เสียง binaural และคำแนะนำวิปัสสนา ใช้ฟรี ไม่ต้องดาวน์โหลด",
    about: "Terhon Zen เป็นแอปสมาธิฟรีในเบราว์เซอร์ มีฉากเต็มจอ เสียงธรรมชาติ เสียงบันทึกเครื่องดนตรี และเสียง binaural พร้อมคำแนะนำวิปัสสนาและแชท",
  },
  ar: {
    title: "Terhon Zen: أصوات للتأمل ومشاهد طبيعية ودليل فيباسانا",
    description: "افتح Terhon Zen في المتصفح لمشاهد التأمل وأصوات الطبيعة والنغمات الثنائية ودليل فيباسانا. مجاني ومن دون تنزيل.",
    about: "Terhon Zen تطبيق مجاني في المتصفح للتأمل. يعرض مشاهد بملء الشاشة مع أصوات الطبيعة وتسجيلات الآلات والنغمات الثنائية، ويتضمن دليل فيباسانا مع محادثة.",
  },
};

export function seoFor(lang) {
  return SEO[lang] || SEO.en;
}

export function languageAlternates(origin) {
  const languages = { "x-default": absoluteUrl(origin, "/") };
  for (const lang of LANGS) languages[HREFLANG[lang]] = absoluteUrl(origin, langPath(lang));
  return languages;
}

export function jsonLd(origin, lang) {
  const seo = seoFor(lang);
  return {
    "@context": "https://schema.org",
    "@type": "WebApplication",
    name: SITE.name,
    url: absoluteUrl(origin, langPath(lang)),
    description: seo.description,
    applicationCategory: "LifestyleApplication",
    operatingSystem: "Web browser",
    offers: {
      "@type": "Offer",
      price: "0",
      priceCurrency: "USD",
    },
    inLanguage: HREFLANG[lang] || "en",
    isAccessibleForFree: true,
  };
}
