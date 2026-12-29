import { headers } from "next/headers";
import { absoluteUrl, originFromHeaders } from "../lib/site-config.js";

export default async function robots() {
  const origin = originFromHeaders(await headers());
  return {
    rules: { userAgent: "*", allow: "/" },
    sitemap: absoluteUrl(origin, "/sitemap.xml"),
  };
}
