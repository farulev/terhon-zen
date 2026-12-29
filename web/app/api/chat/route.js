import knowledge from "../../../lib/knowledge-base.json";
import { buildIndex, searchKb, systemPrompt } from "../../../lib/kb.js";
import { classifySafety } from "../../../lib/safety.js";
import { createMemoryGuards, defaultProviders, routeChat } from "../../../lib/chat-router.js";
import { detectQuestionLang, normalizeLang, t } from "../../../lib/i18n.js";

export const runtime = "nodejs";
export const dynamic = "force-dynamic";

const guards = createMemoryGuards({ perMinute: 8, perIpDaily: 40, dailyCap: 800 });
const index = buildIndex(knowledge.entries);
const MAX_CHARS = 1200;
const MAX_TURNS = 8;

function clientIp(req) {
  const fwd = req.headers.get("x-forwarded-for");
  if (fwd) return fwd.split(",")[0].trim();
  return req.headers.get("x-real-ip") || "local";
}

function sse(data) {
  return `data: ${JSON.stringify(data)}\n\n`;
}

export async function POST(req) {
  const ip = clientIp(req);
  const gate = guards.check(ip);
  if (!gate.ok) {
    return Response.json({ error: gate.reason }, { status: 429 });
  }

  let body;
  try {
    body = await req.json();
  } catch (_) {
    return Response.json({ error: "bad_json" }, { status: 400 });
  }

  const uiLang = normalizeLang(body.lang) || "en";
  const message = String(body.message || "").trim();
  if (!message) return Response.json({ error: "empty" }, { status: 400 });
  if (message.length > MAX_CHARS) return Response.json({ error: "too_long" }, { status: 413 });
  const lang = detectQuestionLang(message, uiLang);

  const safety = classifySafety(message);
  if (safety) {
    const text = safety === "crisis" ? t(lang, "crisis") : t(lang, "medical");
    return new Response(sse({ type: "token", text }) + sse({ type: "done", safety: true }), {
      headers: { "Content-Type": "text/event-stream; charset=utf-8", "Cache-Control": "no-store" },
    });
  }

  const history = Array.isArray(body.history) ? body.history.slice(-MAX_TURNS) : [];
  const hits = searchKb(knowledge.entries, index, message, 2);
  const messages = [
    { role: "system", content: systemPrompt(lang, hits) },
    ...history.map((turn) => ({
      role: turn.user ? "user" : "assistant",
      content: String(turn.text || "").slice(0, MAX_CHARS),
    })),
    { role: "user", content: message },
  ];

  const simulate = process.env.CHAT_TEST === "1" ? body.simulate || null : null;
  const providers = defaultProviders();
  const encoder = new TextEncoder();
  const stream = new ReadableStream({
    async start(controller) {
      try {
        for await (const ev of routeChat({ providers, messages, simulate })) {
          const clean = ev.type === "token"
            ? { ...ev, text: String(ev.text || "").replaceAll("—", ", ").replaceAll("–", "-") }
            : ev;
          controller.enqueue(encoder.encode(sse(clean)));
        }
      } catch (_) {
        controller.enqueue(encoder.encode(sse({ type: "fallback" })));
      } finally {
        controller.close();
      }
    },
  });

  return new Response(stream, {
    headers: {
      "Content-Type": "text/event-stream; charset=utf-8",
      "Cache-Control": "no-store",
    },
  });
}
