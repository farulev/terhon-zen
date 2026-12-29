import { HREFLANG, LANGS, absoluteUrl, langPath, publicOrigin } from "../lib/site-config.js";

export default function sitemap() {
  const origin = publicOrigin();
  return LANGS.map((lang) => ({
    url: absoluteUrl(origin, langPath(lang)),
    alternates: {
      languages: Object.fromEntries(LANGS.map((code) => [HREFLANG[code], absoluteUrl(origin, langPath(code))])),
    },
  }));
}
