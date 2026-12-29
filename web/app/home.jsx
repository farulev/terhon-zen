import { headers } from "next/headers";
import ZenApp from "../components/ZenApp.jsx";
import catalogue from "../lib/catalogue.json";
import knowledge from "../lib/knowledge-base.json";
import { jsonLd, languageAlternates, seoFor } from "../lib/seo.js";
import { SITE, absoluteUrl, langPath, originFromHeaders } from "../lib/site-config.js";

export async function pageMetadata(lang) {
  const headerList = await headers();
  const origin = originFromHeaders(headerList);
  const seo = seoFor(lang);
  const path = langPath(lang);
  const canonical = absoluteUrl(origin, path);
  const image = absoluteUrl(origin, "/og.jpg");
  const verification = {};
  if (process.env.GOOGLE_SITE_VERIFICATION) verification.google = process.env.GOOGLE_SITE_VERIFICATION;
  if (process.env.YANDEX_VERIFICATION) verification.other = { "yandex-verification": process.env.YANDEX_VERIFICATION };
  return {
    title: seo.title,
    description: seo.description,
    robots: { index: true, follow: true },
    alternates: {
      canonical,
      languages: languageAlternates(origin),
    },
    openGraph: {
      title: seo.title,
      description: seo.description,
      url: canonical,
      siteName: SITE.name,
      type: "website",
      locale: lang,
      images: [{ url: image, width: 1200, height: 630, alt: SITE.name }],
    },
    twitter: {
      card: "summary_large_image",
      title: seo.title,
      description: seo.description,
      images: [image],
    },
    verification: Object.keys(verification).length ? verification : undefined,
  };
}

export async function Home({ lang }) {
  const headerList = await headers();
  const origin = originFromHeaders(headerList);
  const seo = seoFor(lang);
  return (
    <>
      <script
        type="application/ld+json"
        dangerouslySetInnerHTML={{ __html: JSON.stringify(jsonLd(origin, lang)) }}
      />
      <ZenApp catalogue={catalogue} knowledge={knowledge} homeSite={SITE.homeSite} initialLang={lang} />
      <section className="about-copy">
        <h1>{SITE.name}</h1>
        <p>{seo.about}</p>
      </section>
    </>
  );
}
