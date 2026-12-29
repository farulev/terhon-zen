const DEFAULT_TIMEOUT_MS = 8000;
const FIRST_TOKEN_MS = 6000;
const pausedUntil = new Map();

function nextUtcMidnight() {
  const nowDate = new Date();
  return Date.UTC(nowDate.getUTCFullYear(), nowDate.getUTCMonth(), nowDate.getUTCDate() + 1);
}

export function pauseProvider(id, until = nextUtcMidnight()) {
  pausedUntil.set(id, until);
}

export function providerPaused(id) {
  return (pausedUntil.get(id) || 0) > Date.now();
}

function holdPartial(text, tag) {
  const max = Math.min(text.length, tag.length - 1);
  for (let n = max; n > 0; n--) {
    if (tag.startsWith(text.slice(-n))) return n;
  }
  return 0;
}

export function createThinkFilter() {
  let pending = "";
  let hiding = false;
  return {
    push(chunk) {
      pending += String(chunk || "");
      let out = "";
      while (pending) {
        if (!hiding) {
          const start = pending.indexOf("<think>");
          if (start === -1) {
            const hold = holdPartial(pending, "<think>");
            out += pending.slice(0, pending.length - hold);
            pending = pending.slice(pending.length - hold);
            break;
          }
          out += pending.slice(0, start);
          pending = pending.slice(start + 7);
          hiding = true;
        } else {
          const end = pending.indexOf("</think>");
          if (end === -1) {
            pending = pending.slice(pending.length - holdPartial(pending, "</think>"));
            break;
          }
          pending = pending.slice(end + 8);
          hiding = false;
        }
      }
      return out;
    },
    flush() {
      if (hiding) {
        pending = "";
        return "";
      }
      const out = pending;
      pending = "";
      return out;
    },
  };
}

function limitError(status) {
  return status === 402 || status === 429;
}

function now() {
  return Date.now();
}

export function createMemoryGuards({ perMinute = 8, perIpDaily = 40, dailyCap = 800 } = {}) {
  const hits = new Map();
  const dailyHits = new Map();
  let day = new Date().toISOString().slice(0, 10);
  let daily = 0;
  return {
    check(ip) {
      const today = new Date().toISOString().slice(0, 10);
      if (today !== day) {
        day = today;
        daily = 0;
        dailyHits.clear();
      }
      const ipDaily = dailyHits.get(ip) || 0;
      if (ipDaily >= perIpDaily) return { ok: false, reason: "daily" };
      if (daily >= dailyCap) return { ok: false, reason: "daily" };
      const t = now();
      const windowStart = t - 60_000;
      const list = (hits.get(ip) || []).filter((x) => x > windowStart);
      if (list.length >= perMinute) {
        hits.set(ip, list);
        return { ok: false, reason: "rate" };
      }
      list.push(t);
      hits.set(ip, list);
      dailyHits.set(ip, ipDaily + 1);
      daily += 1;
      return { ok: true };
    },
  };
}

async function readWithTimeout(promise, ms, label) {
  let timer;
  try {
    return await Promise.race([
      promise,
      new Promise((_, reject) => {
        timer = setTimeout(() => reject(new Error(label || "timeout")), ms);
      }),
    ]);
  } finally {
    clearTimeout(timer);
  }
}

export async function* iterateSse(response) {
  const reader = response.body.getReader();
  const decoder = new TextDecoder();
  let buf = "";
  while (true) {
    const { value, done } = await reader.read();
    if (done) break;
    buf += decoder.decode(value, { stream: true });
    const parts = buf.split("\n");
    buf = parts.pop() || "";
    for (const line of parts) {
      const trimmed = line.trim();
      if (!trimmed.startsWith("data:")) continue;
      const data = trimmed.slice(5).trim();
      if (!data || data === "[DONE]") continue;
      try {
        const json = JSON.parse(data);
        const token = json.choices?.[0]?.delta?.content || json.choices?.[0]?.message?.content || "";
        if (token) yield token;
      } catch (_) {}
    }
  }
}

function overlapStrip(already, incoming) {
  if (!already) return incoming;
  if (incoming.startsWith(already)) return incoming.slice(already.length);
  const max = Math.min(already.length, incoming.length);
  for (let n = max; n > 12; n--) {
    if (already.endsWith(incoming.slice(0, n))) return incoming.slice(n);
  }
  return incoming;
}

export function defaultProviders(env = process.env) {
  const list = [];
  list.push({
    id: "vireonix",
    independent: "vireonix",
    async health() {
      const res = await fetch("https://vireonix.ai/v1/models", { method: "GET" });
      return res.ok || res.status === 404 || res.status === 405;
    },
    async stream({ messages, signal }) {
      const res = await fetch("https://vireonix.ai/v1/chat/completions", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          model: "auto",
          stream: true,
          messages: messages.map((m) => ({ role: m.role, content: String(m.content || "") })),
        }),
        signal,
      });
      if (!res.ok || !res.body) {
        const err = new Error("vireonix " + res.status);
        err.status = res.status;
        throw err;
      }
      return iterateSse(res);
    },
  });
  list.push({
    id: "pollinations",
    independent: "pollinations",
    async health() {
      const res = await fetch("https://text.pollinations.ai/models", { method: "GET" });
      return res.ok;
    },
    async stream({ messages, signal }) {
      const res = await fetch("https://text.pollinations.ai/openai", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          model: "openai",
          stream: true,
          messages: messages.map((m) => ({ role: m.role, content: String(m.content || "") })),
        }),
        signal,
      });
      if (!res.ok || !res.body) {
        const err = new Error("pollinations " + res.status);
        err.status = res.status;
        throw err;
      }
      return iterateSse(res);
    },
  });
  if (env.GROQ_API_KEY) {
    list.push({
      id: "groq",
      independent: "groq",
      async health() {
        const res = await fetch("https://api.groq.com/openai/v1/models", {
          headers: { Authorization: `Bearer ${env.GROQ_API_KEY}` },
        });
        return res.ok;
      },
      async stream({ messages, signal }) {
        const res = await fetch("https://api.groq.com/openai/v1/chat/completions", {
          method: "POST",
          headers: {
            "Content-Type": "application/json",
            Authorization: `Bearer ${env.GROQ_API_KEY}`,
          },
          body: JSON.stringify({
            model: env.GROQ_MODEL || "llama-3.1-8b-instant",
            stream: true,
            messages: messages.map((m) => ({ role: m.role, content: String(m.content || "") })),
          }),
          signal,
        });
        if (!res.ok || !res.body) {
          const err = new Error("groq " + res.status);
          err.status = res.status;
          throw err;
        }
        return iterateSse(res);
      },
    });
  }
  if (env.GEMINI_API_KEY) {
    list.push({
      id: "gemini",
      independent: "google",
      async health() {
        const res = await fetch(
          `https://generativelanguage.googleapis.com/v1beta/models?key=${env.GEMINI_API_KEY}`,
        );
        return res.ok;
      },
      async stream({ messages, signal }) {
        const contents = messages
          .filter((m) => m.role !== "system")
          .map((m) => ({
            role: m.role === "assistant" ? "model" : "user",
            parts: [{ text: m.content }],
          }));
        const system = messages.find((m) => m.role === "system")?.content;
        const res = await fetch(
          `https://generativelanguage.googleapis.com/v1beta/models/${env.GEMINI_MODEL || "gemini-2.0-flash"}:streamGenerateContent?alt=sse&key=${env.GEMINI_API_KEY}`,
          {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({
              systemInstruction: system ? { parts: [{ text: system }] } : undefined,
              contents,
            }),
            signal,
          },
        );
        if (!res.ok || !res.body) {
          const err = new Error("gemini " + res.status);
          err.status = res.status;
          throw err;
        }
        return (async function* () {
          const reader = res.body.getReader();
          const decoder = new TextDecoder();
          let buf = "";
          while (true) {
            const { value, done } = await reader.read();
            if (done) break;
            buf += decoder.decode(value, { stream: true });
            const parts = buf.split("\n");
            buf = parts.pop() || "";
            for (const line of parts) {
              const trimmed = line.trim();
              if (!trimmed.startsWith("data:")) continue;
              try {
                const json = JSON.parse(trimmed.slice(5).trim());
                const token = json.candidates?.[0]?.content?.parts?.map((p) => p.text || "").join("") || "";
                if (token) yield token;
              } catch (_) {}
            }
          }
        })();
      },
    });
  }
  if (env.OPENROUTER_API_KEY) {
    list.push({
      id: "openrouter",
      independent: "openrouter",
      async health() {
        const res = await fetch("https://openrouter.ai/api/v1/models", {
          headers: { Authorization: `Bearer ${env.OPENROUTER_API_KEY}` },
        });
        return res.ok;
      },
      async stream({ messages, signal }) {
        const res = await fetch("https://openrouter.ai/api/v1/chat/completions", {
          method: "POST",
          headers: {
            "Content-Type": "application/json",
            Authorization: `Bearer ${env.OPENROUTER_API_KEY}`,
          },
          body: JSON.stringify({
            model: env.OPENROUTER_MODEL || "openrouter/free",
            stream: true,
            messages: messages.map((m) => ({ role: m.role, content: String(m.content || "") })),
          }),
          signal,
        });
        if (!res.ok || !res.body) {
          const err = new Error("openrouter " + res.status);
          err.status = res.status;
          throw err;
        }
      return iterateSse(res);
    },
  });
  }
  list.push({
    id: "freeai",
    independent: "freeai",
    async health() {
      return !providerPaused("freeai");
    },
    async stream({ messages, signal }) {
      const res = await fetch("https://api.free.ai/v1/chat/completions", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          model: "auto",
          stream: true,
          messages: messages.map((m) => ({ role: m.role, content: String(m.content || "") })),
        }),
        signal,
      });
      if (!res.ok || !res.body) {
        if (limitError(res.status)) pauseProvider("freeai");
        const err = new Error("freeai " + res.status);
        err.status = res.status;
        throw err;
      }
      return iterateSse(res);
    },
  });
  list.push({
    id: "tensornet",
    independent: "tensornet",
    timeoutMs: 40000,
    firstTokenMs: 25000,
    async health() {
      return !providerPaused("tensornet");
    },
    async stream({ messages, signal }) {
      const res = await fetch("https://api.tensornet.app/v1/chat/completions", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          model: "qwen/qwen3-14b",
          stream: true,
          messages: messages.map((m) => ({ role: m.role, content: String(m.content || "") })),
        }),
        signal,
      });
      if (!res.ok || !res.body) {
        if (res.status === 429) pauseProvider("tensornet");
        const err = new Error("tensornet " + res.status);
        err.status = res.status;
        throw err;
      }
      return iterateSse(res);
    },
  });
  return list;
}

export async function* routeChat({
  providers,
  messages,
  timeoutMs = DEFAULT_TIMEOUT_MS,
  firstTokenMs = FIRST_TOKEN_MS,
  simulate = null,
}) {
  let emitted = "";
  let used = [];
  for (let i = 0; i < providers.length; i++) {
    const provider = providers[i];
    if (simulate?.down?.includes(provider.id) && !emitted) {
      used.push({ id: provider.id, error: "down" });
      continue;
    }
    const controller = new AbortController();
    const providerTimeout = provider.timeoutMs || timeoutMs;
    const providerFirst = provider.firstTokenMs || firstTokenMs;
    const timer = setTimeout(() => controller.abort(), providerTimeout);
    try {
      if (providerPaused(provider.id) && !simulate?.ignorePause) {
        used.push({ id: provider.id, error: "paused" });
        continue;
      }
      if (simulate?.timeout?.includes(provider.id) && !emitted) {
        throw new Error("timeout");
      }
      if (simulate?.rateLimit?.includes(provider.id) && !emitted) {
        const err = new Error("rate");
        err.status = 429;
        throw err;
      }
      const healthy = await readWithTimeout(provider.health(), 2500, "health-timeout").catch(() => false);
      if (!healthy && !simulate?.skipHealth) {
        used.push({ id: provider.id, error: "unhealthy" });
        continue;
      }
      const continueMessages = emitted
        ? [
            ...messages,
            { role: "assistant", content: emitted },
            {
              role: "user",
              content:
                "Continue the same answer from exactly where it stopped. Do not repeat any text already written. Do not restart.",
            },
          ]
        : messages;
      const stream = await readWithTimeout(
        provider.stream({ messages: continueMessages, signal: controller.signal }),
        providerFirst,
        "timeout",
      );
      let got = false;
      let local = "";
      const think = createThinkFilter();
      for await (const token of stream) {
        if (simulate?.breakMid?.includes(provider.id) && (emitted + local).length > 24) {
          throw new Error("break-mid");
        }
        const visible = think.push(token);
        if (!visible) continue;
        const piece = overlapStrip(emitted + local, visible.startsWith(local) ? visible : local + visible).slice(local.length) || visible;
        const clean = overlapStrip(emitted, piece);
        const add = clean;
        if (!add) continue;
        got = true;
        local += add;
        emitted += add;
        yield { type: "token", text: add, provider: provider.id };
      }
      const tail = think.flush();
      if (tail) {
        got = true;
        local += tail;
        emitted += tail;
        yield { type: "token", text: tail, provider: provider.id };
      }
      if (!got) throw new Error("empty");
      used.push({ id: provider.id, ok: true });
      yield { type: "done", provider: provider.id, used };
      return;
    } catch (err) {
      if (limitError(err.status) && (provider.id === "freeai" || provider.id === "tensornet")) {
        pauseProvider(provider.id);
      }
      used.push({ id: provider.id, error: String(err.message || err) });
      if (i === providers.length - 1) break;
    } finally {
      clearTimeout(timer);
    }
  }
  yield { type: "fallback", used, partial: emitted };
}
