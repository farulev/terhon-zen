import { defaultProviders } from "../../../lib/chat-router.js";

export const runtime = "nodejs";
export const dynamic = "force-dynamic";

export async function GET() {
  const providers = defaultProviders();
  const results = [];
  for (const p of providers) {
    let ok = false;
    try {
      ok = await p.health();
    } catch (_) {
      ok = false;
    }
    results.push({ id: p.id, ok });
  }
  return Response.json({
    ok: true,
    providers: results,
    keys: {
      groq: Boolean(process.env.GROQ_API_KEY),
      gemini: Boolean(process.env.GEMINI_API_KEY),
      openrouter: Boolean(process.env.OPENROUTER_API_KEY),
      vireonix: true,
    },
  });
}
