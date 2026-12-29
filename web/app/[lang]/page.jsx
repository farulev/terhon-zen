import { notFound } from "next/navigation";
import { LANGS } from "../../lib/site-config.js";
import { normalizeLang } from "../../lib/i18n.js";
import { Home, pageMetadata } from "../home.jsx";

export function generateStaticParams() {
  return LANGS.filter((lang) => lang !== "en").map((lang) => ({ lang }));
}

export async function generateMetadata({ params }) {
  const { lang: raw } = await params;
  const lang = normalizeLang(raw);
  if (!lang || lang === "en" || lang !== raw) notFound();
  return pageMetadata(lang);
}

export default async function Page({ params }) {
  const { lang: raw } = await params;
  const lang = normalizeLang(raw);
  if (!lang || lang === "en" || lang !== raw) notFound();
  return <Home lang={lang} />;
}
