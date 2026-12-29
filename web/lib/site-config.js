/** One place to set the final public origin, for example https://app.terhon.com */
export const SITE = {
  name: "Terhon Zen",
  homeSite: "https://terhon.com",
  defaultOrigin: "",
};

export const LANGS = ["en", "ru", "zh", "ko", "es", "pt", "de", "fr", "it", "ja", "hi", "id", "tr", "vi", "th", "ar"];

export const HREFLANG = {
  en: "en",
  ru: "ru",
  zh: "zh-Hans",
  ko: "ko",
  es: "es",
  pt: "pt-BR",
  de: "de",
  fr: "fr",
  it: "it",
  ja: "ja",
  hi: "hi",
  id: "id",
  tr: "tr",
  vi: "vi",
  th: "th",
  ar: "ar",
};

export function publicOrigin() {
  const fromEnv = (process.env.PUBLIC_APP_URL || "").trim();
  return fromEnv.replace(/\/$/, "") || SITE.defaultOrigin;
}

export function langPath(lang) {
  return !lang || lang === "en" ? "/" : `/${lang}`;
}

export function absoluteUrl(origin, path = "/") {
  const clean = path.startsWith("/") ? path : `/${path}`;
  return origin ? `${origin}${clean === "/" ? "/" : clean}` : clean;
}

export function originFromHeaders(headerList) {
  const configured = publicOrigin();
  if (configured) return configured;
  const host = (headerList.get("x-forwarded-host") || headerList.get("host") || "").split(",")[0].trim();
  if (!host) return "";
  const proto = (headerList.get("x-forwarded-proto") || (host.includes("localhost") || host.startsWith("127.") ? "http" : "https")).split(",")[0].trim();
  return `${proto}://${host}`;
}
