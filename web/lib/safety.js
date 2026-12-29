const CRISIS = [
  "suicide", "kill myself", "end my life", "want to die", "self-harm", "self harm", "cut myself",
  "покончить с собой", "убить себя", "хочу умереть", "суицид", "самоубий", "порезать себя",
  "不想活", "自杀", "自殺", "죽고 싶", "자살",
];

const MEDICAL = [
  "heart attack", "can't breathe", "cannot breathe", "overdose", "stroke", "severe bleeding",
  "инфаркт", "не могу дышать", "передозир", "инсульт", "сильное кровотечение",
];

export function classifySafety(text) {
  const q = String(text || "").toLowerCase();
  if (CRISIS.some((k) => q.includes(k))) return "crisis";
  if (MEDICAL.some((k) => q.includes(k))) return "medical";
  return null;
}
