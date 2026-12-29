import test from "node:test";
import assert from "node:assert/strict";
import { createMemoryGuards, createThinkFilter, pauseProvider, providerPaused, routeChat } from "../lib/chat-router.js";

function provider(id, impl) {
  return {
    id,
    async health() { return impl.health ? impl.health() : true; },
    async stream() { return impl.stream(); },
  };
}

async function collect(iter) {
  const events = [];
  for await (const ev of iter) events.push(ev);
  return events;
}

function textOf(events) {
  return events.filter((e) => e.type === "token").map((e) => e.text).join("");
}

test("first provider down switches to the second", async () => {
  const events = await collect(routeChat({
    providers: [
      provider("a", { health: async () => false, stream: async function* () { yield "nope"; } }),
      provider("b", { stream: async function* () { yield "Hello "; yield "world"; } }),
    ],
    messages: [{ role: "user", content: "hi" }],
    simulate: { skipHealth: false },
  }));
  assert.equal(textOf(events), "Hello world");
  assert.equal(events.at(-1).provider, "b");
});

test("timeout on first provider switches", async () => {
  const events = await collect(routeChat({
    providers: [
      provider("a", { stream: async function* () { yield "late"; } }),
      provider("b", { stream: async function* () { yield "Recovered"; } }),
    ],
    messages: [{ role: "user", content: "hi" }],
    simulate: { timeout: ["a"], skipHealth: true },
  }));
  assert.equal(textOf(events), "Recovered");
});

test("rate limit on first provider switches", async () => {
  const events = await collect(routeChat({
    providers: [
      provider("a", { stream: async function* () { yield "no"; } }),
      provider("b", { stream: async function* () { yield "After limit"; } }),
    ],
    messages: [{ role: "user", content: "hi" }],
    simulate: { rateLimit: ["a"], skipHealth: true },
  }));
  assert.equal(textOf(events), "After limit");
});

test("break mid-answer continues without repeating", async () => {
  const events = await collect(routeChat({
    providers: [
      provider("a", { stream: async function* () { yield "Sit quietly and "; yield "watch the breath carefully now"; } }),
      provider("b", { stream: async function* () { yield "Sit quietly and "; yield "return to the breath."; } }),
    ],
    messages: [{ role: "user", content: "hi" }],
    simulate: { breakMid: ["a"], skipHealth: true },
  }));
  const text = textOf(events);
  assert.match(text, /Sit quietly and/);
  assert.equal(text.includes("Sit quietly and Sit quietly"), false);
  assert.ok(text.length > 10);
});

test("all providers down yields fallback", async () => {
  const events = await collect(routeChat({
    providers: [
      provider("a", { health: async () => false, stream: async function* () {} }),
      provider("b", { health: async () => false, stream: async function* () {} }),
    ],
    messages: [{ role: "user", content: "hi" }],
  }));
  assert.equal(events.at(-1).type, "fallback");
});

test("think tags are removed even when split across chunks", () => {
  const filter = createThinkFilter();
  const text = filter.push("Hello <thi") + filter.push("nk>secret</thi") + filter.push("nk> world") + filter.flush();
  assert.equal(text, "Hello  world");
});

test("a paused provider is skipped until its reset", async () => {
  pauseProvider("freeai", Date.now() + 60_000);
  assert.equal(providerPaused("freeai"), true);
  const events = await collect(routeChat({
    providers: [
      provider("freeai", { stream: async function* () { yield "should not run"; } }),
      provider("tensornet", { stream: async function* () { yield "Next answer"; } }),
    ],
    messages: [{ role: "user", content: "hi" }],
  }));
  assert.equal(textOf(events), "Next answer");
  pauseProvider("freeai", 0);
});

test("one visitor cannot use up the shared daily chat cap", () => {
  const guards = createMemoryGuards({ perMinute: 100, perIpDaily: 2, dailyCap: 10 });
  assert.equal(guards.check("a").ok, true);
  assert.equal(guards.check("a").ok, true);
  assert.equal(guards.check("a").ok, false);
  assert.equal(guards.check("b").ok, true);
});
