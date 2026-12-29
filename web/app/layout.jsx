import { SITE, canonicalUrl, publicOrigin } from "../lib/site-config.js";
import "./globals.css";

export const metadata = {
  title: SITE.name,
  description: "Terhon Zen meditation, soundscapes, and a calm assistant.",
  applicationName: SITE.name,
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

export default function RootLayout({ children }) {
  const origin = publicOrigin();
  const canonical = canonicalUrl("/");
  return (
    <html lang="en">
      <head>
        <link rel="canonical" href={canonical} />
        <meta property="og:title" content={SITE.name} />
        <meta property="og:type" content="website" />
        {origin ? <meta property="og:url" content={canonical} /> : null}
        <meta name="apple-mobile-web-app-capable" content="yes" />
        <meta name="mobile-web-app-capable" content="yes" />
      </head>
      <body>{children}</body>
    </html>
  );
}
