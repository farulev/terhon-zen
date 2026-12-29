import { absoluteUrl, publicOrigin } from "../lib/site-config.js";

export default function robots() {
  const origin = publicOrigin();
  return {
    rules: { userAgent: "*", allow: "/" },
    sitemap: absoluteUrl(origin, "/sitemap.xml"),
  };
}
