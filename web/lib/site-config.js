/** One place to set the final public origin, for example https://app.terhon.com */
export const SITE = {
  name: "Terhon Zen",
  homeSite: "https://terhon.com",
  defaultOrigin: "",
};

export function publicOrigin() {
  const fromEnv = (process.env.PUBLIC_APP_URL || process.env.NEXT_PUBLIC_APP_URL || "").trim();
  return fromEnv.replace(/\/$/, "") || SITE.defaultOrigin;
}

export function canonicalUrl(path = "/") {
  const origin = publicOrigin();
  const clean = path.startsWith("/") ? path : `/${path}`;
  return origin ? `${origin}${clean}` : clean;
}
