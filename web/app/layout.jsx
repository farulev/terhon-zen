import { headers } from "next/headers";
import { langFromPath, isRtl } from "../lib/i18n.js";
import { SITE } from "../lib/site-config.js";
import "./globals.css";

export const metadata = {
  applicationName: SITE.name,
  robots: { index: true, follow: true },
  appleWebApp: {
    capable: true,
    title: SITE.name,
    statusBarStyle: "black-translucent",
  },
  formatDetection: { telephone: false },
  manifest: "/manifest.webmanifest",
  icons: {
    icon: "/icons/icon-192.png",
    apple: "/icons/apple-touch-icon.png",
  },
};

export const viewport = {
  width: "device-width",
  initialScale: 1,
  maximumScale: 1,
  viewportFit: "cover",
  themeColor: "#000000",
};

export default async function RootLayout({ children }) {
  const headerList = await headers();
  const lang = langFromPath(headerList.get("x-pathname") || "/") || "en";
  return (
    <html lang={lang === "zh" ? "zh-Hans" : lang === "pt" ? "pt-BR" : lang} dir={isRtl(lang) ? "rtl" : "ltr"}>
      <head>
        <meta name="apple-mobile-web-app-capable" content="yes" />
        <meta name="mobile-web-app-capable" content="yes" />
      </head>
      <body>{children}</body>
    </html>
  );
}
