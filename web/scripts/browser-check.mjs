import { chromium, webkit } from "playwright";
import fs from "node:fs";
import path from "node:path";

const out = "/tmp/tz-shots";
fs.mkdirSync(out, { recursive: true });
const base = "http://127.0.0.1:43123";

async function codecs(launcher, name) {
  const browser = await launcher.launch({ headless: true });
  const page = await browser.newPage();
  await page.goto("about:blank");
  const result = await page.evaluate(() => {
    const a = document.createElement("audio");
    return {
      ogg: a.canPlayType('audio/ogg; codecs="vorbis"'),
      m4a: a.canPlayType('audio/mp4; codecs="mp4a.40.2"'),
    };
  });
  console.log("codecs", name, result);
  await browser.close();
  return result;
}

async function shoot(launcher, name, viewport) {
  const browser = await launcher.launch({ headless: true });
  const context = await browser.newContext({
    viewport,
    recordVideo: name === "webkit-phone" ? { dir: out, size: viewport } : undefined,
    isMobile: viewport.width < 500,
    hasTouch: viewport.width < 500,
  });
  const page = await context.newPage();
  const errors = [];
  page.on("pageerror", (err) => errors.push(String(err)));
  await page.goto(`${base}/?lang=en`, { waitUntil: "networkidle" });
  await page.evaluate(() => localStorage.clear());
  await page.reload({ waitUntil: "networkidle" });
  await page.waitForSelector(".logo-btn");
  await page.screenshot({ path: path.join(out, `${name}-home.png`) });

  const ogg = await page.evaluate(() => document.createElement("audio").canPlayType('audio/ogg; codecs="vorbis"'));
  console.log(name, "ogg", ogg, "errors", errors);

  await page.locator(".logo-btn").click();
  await page.waitForTimeout(800);

  await page.keyboard.press("ArrowRight");
  await page.waitForTimeout(900);
  await page.screenshot({ path: path.join(out, `${name}-swipe.png`) });

  await page.mouse.move(viewport.width / 2, viewport.height / 2);
  await page.mouse.down();
  await page.mouse.move(viewport.width / 2, viewport.height / 2 - 140, { steps: 8 });
  await page.mouse.up();
  await page.waitForTimeout(400);
  if (!(await page.locator(".menu.open").count())) {
    await page.locator(".icon-btn").first().click();
    await page.locator(".mini-btn").first().click();
  }
  await page.waitForSelector(".menu.open");
  await page.screenshot({ path: path.join(out, `${name}-menu.png`) });
  await page.locator(".done").click();
  await page.waitForTimeout(200);

  await page.locator("textarea").fill("What is Anapana?");
  await page.locator(".send-btn").click();
  await page.waitForSelector(".bubble.assistant", { timeout: 25000 });
  await page.waitForFunction(() => {
    const el = document.querySelector(".bubble.assistant");
    return el && el.textContent && el.textContent.length > 20;
  }, { timeout: 25000 });
  await page.screenshot({ path: path.join(out, `${name}-chat.png`) });

  const ru = await browser.newPage({ viewport });
  await ru.goto(`${base}/?lang=ru`, { waitUntil: "networkidle" });
  const ask = await ru.locator("textarea").getAttribute("placeholder");
  console.log(name, "ru placeholder", ask);

  await context.close();
  await browser.close();
  if (errors.length) throw new Error(errors.join("\n"));
}

const phone = { width: 390, height: 844 };
const desktop = { width: 1280, height: 800 };

await codecs(chromium, "chromium");
await codecs(webkit, "webkit");
await shoot(webkit, "webkit-phone", phone);
await shoot(chromium, "chrome-phone", phone);
await shoot(chromium, "chrome-desktop", desktop);
console.log("shots", fs.readdirSync(out));
