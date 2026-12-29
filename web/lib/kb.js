import { t } from "./i18n.js";

const STOP = new Set([
  "the", "and", "for", "with", "that", "this", "from", "are", "was", "how", "what", "why", "can", "you",
  "hello", "hey", "doing", "today", "good", "thanks", "thank",
  "привет", "приве", "здравствуй", "здрав", "здравствуйте", "как", "дела", "что", "это", "для", "или", "при", "про", "мне", "меня", "тебя", "хорошо", "спасибо",
]);

export function tokenize(text) {
  const result = [];
  let sb = "";
  const flush = () => {
    if (!sb) return;
    const word = sb;
    sb = "";
    if (word.length < 3 || STOP.has(word)) return;
    result.push(word);
    if (word.length >= 6) {
      const stem = word.slice(0, 5);
      if (!STOP.has(stem)) result.push(stem);
    }
  };
  for (const ch of text) {
    if (/[0-9a-zA-Zа-яА-ЯёЁ-]/.test(ch)) sb += ch.toLowerCase();
    else flush();
  }
  flush();
  return result;
}

function stripGreeting(q) {
  return q
    .replaceAll("добрый день", " ")
    .replaceAll("доброе утро", " ")
    .replaceAll("добрый вечер", " ")
    .replaceAll("good morning", " ")
    .replaceAll("good afternoon", " ")
    .replaceAll("good evening", " ")
    .trim();
}

export function buildIndex(entries) {
  const docs = entries.map((e) => {
    const combined = [e.titleRu, e.titleEn, e.tradition, e.tags.join(" "), e.ru, e.en].join(" ");
    const tokens = tokenize(combined);
    const tf = {};
    for (const tok of tokens) tf[tok] = (tf[tok] || 0) + 1;
    return { tf, len: tokens.length };
  });
  const df = {};
  for (const d of docs) {
    for (const term of Object.keys(d.tf)) df[term] = (df[term] || 0) + 1;
  }
  const n = entries.length || 1;
  const avg = docs.reduce((s, d) => s + d.len, 0) / n;
  const idf = {};
  for (const [term, docFreq] of Object.entries(df)) {
    idf[term] = Math.log(1 + (n - docFreq + 0.5) / (docFreq + 0.5));
  }
  return { docs, avg, idf, n };
}

export function searchKb(entries, index, query, maxResults = 2, threshold = 2.2) {
  if (!query || !query.trim()) return [];
  const qLower = stripGreeting(query.toLowerCase());
  if (!qLower) return [];
  const qTokens = [...new Set(tokenize(qLower))];
  const scored = [];
  entries.forEach((entry, i) => {
    let score = 0;
    for (const tag of entry.tags) {
      if (tag.length >= 3 && qLower.includes(tag.toLowerCase())) score += tag.includes(" ") ? 6 : 3.5;
    }
    const { tf, len } = index.docs[i];
    for (const tok of qTokens) {
      const freq = tf[tok];
      if (!freq) continue;
      const idfVal = index.idf[tok] ?? 0.5;
      const num = freq * 2.5;
      const den = freq + 1.5 * (1 - 0.75 + 0.75 * (len / index.avg));
      score += idfVal * (num / den);
    }
    if (score >= threshold) scored.push([entry, score]);
  });
  return scored.sort((a, b) => b[1] - a[1]).slice(0, maxResults).map((x) => x[0]);
}

export function isSimpleGreeting(entries, index, query) {
  const q = query.trim().toLowerCase();
  if (!q || q.length > 48) return false;
  const cue =
    q.includes("привет") || q.includes("здравств") || q.includes("как дела") ||
    q.includes("доброе утро") || q.includes("добрый день") || q.includes("добрый вечер") ||
    q === "hi" || q.startsWith("hi ") || q.startsWith("hi,") || q.startsWith("hi!") ||
    q === "hello" || q.startsWith("hello ") || q.startsWith("hello,") || q.startsWith("hello!") ||
    q === "hey" || q.startsWith("hey ") || q.startsWith("hey,") || q.startsWith("hey!") ||
    q.includes("how are you") || q.includes("good morning") || q.includes("good evening") ||
    q.includes("안녕") || q.includes("你好");
  if (!cue) return false;
  return searchKb(entries, index, query, 1).length === 0;
}

export function greetingReply(lang) {
  if (lang === "ru") return "Привет! Всё отлично, спасибо. Чем могу помочь с медитацией, дыханием, випассаной, буддизмом или выбором звука?";
  if (lang === "en") return "Hi! I'm doing well, thank you. How can I help you with meditation, breathing, Vipassana, Buddhism, or picking a soundscape?";
  return `${t(lang, "guideLead")} Hi! How can I help you with meditation, breathing, Vipassana, Buddhism, or picking a soundscape?`;
}

function guideBody(entries, index, query, lang) {
  const ru = lang === "ru";
  const hits = searchKb(entries, index, query, 2);
  if (hits.length) {
    return hits
      .map((entry) => `${ru ? entry.titleRu : entry.titleEn}\n${ru ? entry.ru : entry.en}`)
      .join("\n\n");
  }
  if (isSimpleGreeting(entries, index, query)) return greetingReply(lang === "ru" ? "ru" : "en");
  if (ru) {
    return "Сядьте удобно с прямой, но расслабленной спиной и закройте глаза.\n\n1. Сделайте 3 спокойных естественных выдоха, отпуская напряжение в плечах и челюсти.\n2. Переведите внимание к входу в ноздри и области над верхней губой (Анапана) и просто наблюдайте естественное дыхание.\n3. Когда появляются мысли или ощущения, замечайте их с уравновешенностью (Упеккха) и мягко возвращайтесь к дыханию.\n\nВы можете спросить про Анапану, сканирование тела, Четыре благородные истины, Дзен, Ваджраяну, Метту, дыхание 4-7-8, позу или звуки Terhon Zen.";
  }
  return "Sit comfortably with a straight yet relaxed spine and gently close your eyes.\n\n1. Take 3 natural exhalations, softening your shoulders and jaw.\n2. Rest your attention at the entrance of the nostrils and upper lip (Anapana), observing the breath exactly as it is.\n3. Whenever thoughts or sensations arise, notice their impermanence (Anicca) with equanimity (Upekkha) and return calmly to the breath.\n\nYou can ask about Anapana, Vipassana body scanning, the Four Noble Truths, Zen, Vajrayana, Metta, 4-7-8 breathing, posture, or Terhon Zen soundscapes.";
}

export function kbAnswer(entries, index, query, lang) {
  const body = guideBody(entries, index, query, lang);
  if (lang === "en" || lang === "ru") return body;
  return `${t(lang, "guideLead")}\n\n${body}`;
}

export function systemPrompt(lang, hits) {
  const ru = lang === "ru";
  let text = ru
    ? "Ты Terhon Zen, встроенный помощник по медитации, випассане и буддизму. Отвечай на языке вопроса. Отвечай спокойно, точно и по делу. На простые приветствия отвечай тепло и кратко в 1-2 предложениях. На вопросы по практике отвечай коротко, опираясь на справочник ниже и не смешивая традиции. Не используй длинные тире."
    : "You are Terhon Zen, a built-in meditation, Vipassana, and Buddhism assistant. Answer in the language of the user's question. Reply calmly, accurately, and concisely. For simple greetings, reply warmly in 1-2 sentences. For practice questions, stay grounded in the reference below and do not mix traditions. Do not use em dashes or en dashes.";
  if (hits.length) {
    text += "\n\nReference:\n";
    for (const k of hits) {
      text += `- [${k.tradition}] ${ru ? k.titleRu : k.titleEn}: ${ru ? k.ru : k.en}\n`;
    }
  }
  return text;
}
