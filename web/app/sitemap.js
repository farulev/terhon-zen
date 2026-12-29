import { headers } from "next/headers";
import { HREFLANG, LANGS, absoluteUrl, langPath, originFromHeaders } from "../lib/site-config.js";

export default async function sitemap() {
  const origin = originFromHeaders(await headers());
  return LANGS.map((lang) => ({
    url: absoluteUrl(origin, langPath(lang)),
    alternates: {
      languages: Object.fromEntries(LANGS.map((code) => [HREFLANG[code], absoluteUrl(origin, langPath(code))])),
    },
  }));
}
