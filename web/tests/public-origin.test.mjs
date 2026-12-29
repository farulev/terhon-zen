import test from "node:test";
import assert from "node:assert/strict";
import { absoluteUrl, langPath, publicOrigin } from "../lib/site-config.js";
import { languageAlternates, jsonLd } from "../lib/seo.js";

test("default public origin is the fixed apps.grok.bot address", () => {
  const previous = process.env.PUBLIC_APP_URL;
  delete process.env.PUBLIC_APP_URL;
  try {
    assert.equal(publicOrigin(), "https://terhon-zen.apps.grok.bot");
    assert.equal(absoluteUrl(publicOrigin(), langPath("ru")), "https://terhon-zen.apps.grok.bot/ru");
    const languages = languageAlternates(publicOrigin());
    assert.equal(languages.ru, "https://terhon-zen.apps.grok.bot/ru");
    assert.equal(languages["x-default"], "https://terhon-zen.apps.grok.bot/");
    assert.equal(jsonLd(publicOrigin(), "ru").url, "https://terhon-zen.apps.grok.bot/ru");
    assert.equal(JSON.stringify(languages).includes("vercel.app"), false);
  } finally {
    if (previous == null) delete process.env.PUBLIC_APP_URL;
    else process.env.PUBLIC_APP_URL = previous;
  }
});

test("PUBLIC_APP_URL overrides the default public origin", () => {
  const previous = process.env.PUBLIC_APP_URL;
  process.env.PUBLIC_APP_URL = "https://app.terhon.com/";
  try {
    assert.equal(publicOrigin(), "https://app.terhon.com");
  } finally {
    if (previous == null) delete process.env.PUBLIC_APP_URL;
    else process.env.PUBLIC_APP_URL = previous;
  }
});
