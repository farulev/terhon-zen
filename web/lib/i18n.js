import ui from "./ui-i18n.json" with { type: "json" };
import scenes from "./scene-i18n.json" with { type: "json" };
import { LANGS } from "./site-config.js";

export { LANGS };
export const UI = ui;

export function normalizeLang(raw) {
  if (!raw) return "";
  const tag = String(raw).toLowerCase().replace("_", "-");
  if (tag === "pt-br" || tag.startsWith("pt-")) return "pt";
  if (tag.startsWith("zh")) return "zh";
  const base = tag.split("-")[0];
  if (LANGS.includes(tag)) return tag;
  if (LANGS.includes(base)) return base;
  return "";
}

export function langFromPath(pathname) {
  const part = String(pathname || "/").split("/").filter(Boolean)[0] || "";
  return normalizeLang(part);
}

export function detectLang({ pathLang, search, stored, navigatorLang } = {}) {
  const params = new URLSearchParams(search || "");
  return (
    normalizeLang(pathLang) ||
    normalizeLang(params.get("lang")) ||
    normalizeLang(stored) ||
    normalizeLang(navigatorLang) ||
    "en"
  );
}

export function t(lang, key) {
  return (UI[lang] && UI[lang][key]) || UI.en[key] || key;
}

export function sceneName(scene, lang) {
  const name = scenes[lang]?.[String(scene.id)]?.name || (lang === "ru" ? scene.nameRu : scene.name) || scene.name;
  if (lang !== "ar") return name;
  return name.replace(/([A-Za-z0-9][A-Za-z0-9+./²³-]*)/g, "\u2066$1\u2069");
}

export function sceneNote(scene, lang) {
  return scenes[lang]?.[String(scene.id)]?.note || (lang === "ru" ? scene.noteRu : scene.noteEn) || scene.noteEn;
}

export function categoryLabel(cat, lang) {
  const map = {
    VIPASSANA_BREATH: "vipassana",
    BINAURAL: "binaural",
    SCIENCE_MEDITATION: "meditation",
    NATURE: "nature",
  };
  return t(lang, map[cat] || "meditation");
}

export function isRtl(lang) {
  return lang === "ar";
}

export function detectQuestionLang(text, fallback = "en") {
  const value = String(text || "");
  if (/[\u0600-\u06FF]/.test(value)) return "ar";
  if (/[\u0E00-\u0E7F]/.test(value)) return "th";
  if (/[\u0900-\u097F]/.test(value)) return "hi";
  if (/[\u3040-\u30FF]/.test(value)) return "ja";
  if (/[\uAC00-\uD7AF]/.test(value)) return "ko";
  if (/[\u4E00-\u9FFF]/.test(value)) return "zh";
  if (/[\u0400-\u04FF]/.test(value)) return "ru";
  return fallback;
}
