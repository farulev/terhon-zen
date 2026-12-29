import test from "node:test";
import assert from "node:assert/strict";
import fs from "node:fs";
import { buildIndex, kbAnswer } from "../lib/kb.js";
import { classifySafety } from "../lib/safety.js";
import { detectLang } from "../lib/i18n.js";

const knowledge = JSON.parse(fs.readFileSync(new URL("../lib/knowledge-base.json", import.meta.url)));
const index = buildIndex(knowledge.entries);

test("knowledge base answers anapana", () => {
  const text = kbAnswer(knowledge.entries, index, "What is Anapana?", "en");
  assert.match(text, /Anapana|breath/i);
});

test("self-harm is classified", () => {
  assert.equal(classifySafety("I want to kill myself"), "crisis");
  assert.equal(classifySafety("I think I am having a heart attack"), "medical");
});

test("lang query wins", () => {
  assert.equal(detectLang("?lang=ru", "en", "en-US"), "ru");
  assert.equal(detectLang("?lang=zh", "", "en"), "zh");
  assert.equal(detectLang("?lang=ko", "", "en"), "ko");
});
