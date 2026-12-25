#!/usr/bin/env python3
"""Generate Swift catalog + knowledge base from the Android Terhon Zen sources."""
from __future__ import annotations

import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
ANDROID = ROOT / "app" / "src" / "main"
OUT = ROOT / "macos" / "Sources" / "TerhonZenCore" / "Generated"


def swift_escape(s: str) -> str:
    return (
        s.replace("\\", "\\\\")
        .replace('"', '\\"')
        .replace("\n", "\\n")
        .replace("\r", "")
    )


def parse_kotlin_string(src: str, i: int) -> tuple[str, int]:
    assert src[i] == '"'
    i += 1
    out = []
    while i < len(src):
        ch = src[i]
        if ch == "\\":
            nxt = src[i + 1]
            mapping = {"n": "\n", "t": "\t", '"': '"', "\\": "\\", "$": "$"}
            out.append(mapping.get(nxt, nxt))
            i += 2
            continue
        if ch == '"':
            return "".join(out), i + 1
        out.append(ch)
        i += 1
    raise ValueError("unterminated string")


def parse_kb(path: Path) -> list[dict]:
    text = path.read_text(encoding="utf-8")
    entries = []
    for m in re.finditer(r"KbEntry\(\s*\n\s*id\s*=", text):
        i = m.start() + len("KbEntry(")
        fields: dict[str, object] = {}
        while True:
            while i < len(text) and text[i] in " \t\r\n,":
                i += 1
            if text.startswith(")", i):
                break
            key_m = re.match(r"(\w+)\s*=\s*", text[i:])
            if not key_m:
                raise ValueError(f"bad field near {text[i:i+40]!r}")
            key = key_m.group(1)
            i += key_m.end()
            if text[i] == '"':
                val, i = parse_kotlin_string(text, i)
                fields[key] = val
            elif text.startswith("listOf(", i):
                i += len("listOf(")
                tags = []
                while True:
                    while i < len(text) and text[i] in " \t\r\n,":
                        i += 1
                    if text[i] == ")":
                        i += 1
                        break
                    tag, i = parse_kotlin_string(text, i)
                    tags.append(tag)
                fields[key] = tags
            else:
                raise ValueError(f"unsupported value for {key}")
        entries.append(fields)
    if len(entries) != 24:
        raise SystemExit(f"expected 24 KB entries, got {len(entries)}")
    return entries


def parse_loc(path: Path) -> dict[str, str]:
    text = path.read_text(encoding="utf-8")
    start = text.index("fun loc(s: String)")
    end = text.index("fun loc2", start)
    block = text[start:end]
    mapping = {}
    for m in re.finditer(r'"((?:\\.|[^"\\])*)"\s*->\s*"((?:\\.|[^"\\])*)"', block):
        mapping[m.group(1)] = m.group(2)
    return mapping


def parse_scapes(path: Path) -> list[dict]:
    text = path.read_text(encoding="utf-8")
    start = text.index("val SOUNDS = listOf(")
    end = text.index("val SCAPES", start)
    block = text[start:end]
    scapes = []
    for m in re.finditer(r"Scape\((.*?)\)(?:,|\s*$)", block, re.S):
        raw = m.group(1)
        strings = re.findall(r'"((?:\\.|[^"\\])*)"', raw)
        if len(strings) < 2:
            continue
        group, name = strings[0], strings[1]
        cat_m = re.search(r"Category\.(\w+)", raw)
        category = cat_m.group(1) if cat_m else "NATURE"
        binaural = "binaural = true" in raw
        pro = "isProOnly = true" in raw
        headphones = binaural or "requiresHeadphones = true" in raw
        if "requiresHeadphones = false" in raw:
            headphones = False
        note_en = strings[2] if len(strings) > 2 else ""
        note_ru = strings[3] if len(strings) > 3 else ""
        scapes.append(
            {
                "group": group,
                "name": name,
                "category": category,
                "binaural": binaural,
                "isProOnly": pro,
                "requiresHeadphones": headphones,
                "noteEn": note_en,
                "noteRu": note_ru,
            }
        )
    if len(scapes) != 95:
        raise SystemExit(f"expected 95 scapes, got {len(scapes)}")
    return scapes


def parse_raw_map(path: Path) -> dict[int, str]:
    text = path.read_text(encoding="utf-8")
    mapping = {}
    for m in re.finditer(r"(\d+)\s+to\s+R\.raw\.(\w+)", text):
        mapping[int(m.group(1))] = m.group(2)
    if len(mapping) != 62:
        raise SystemExit(f"expected 62 recorded loops, got {len(mapping)}")
    return mapping


def parse_photos(path: Path) -> list[str]:
    text = path.read_text(encoding="utf-8")
    start = text.index("val SOUND_PHOTOS")
    end = text.index("fun resFor", start)
    photos = re.findall(r"R\.drawable\.(\w+)", text[start:end])
    if len(photos) != 95:
        raise SystemExit(f"expected 95 photos, got {len(photos)}")
    return photos


def parse_dsp_ids(path: Path) -> set[int]:
    text = path.read_text(encoding="utf-8")
    ids = set()
    for m in re.finditer(r"^\s+[A-Z0-9_]+\((\d+)", text, re.M):
        ids.add(int(m.group(1)))
    if len(ids) != 33:
        raise SystemExit(f"expected 33 DSP modes, got {len(ids)}: {sorted(ids)}")
    return ids


def parse_strip(path: Path) -> list[int]:
    text = path.read_text(encoding="utf-8")
    m = re.search(r"val STRIP = listOf\((.*?)\)", text, re.S)
    nums = [int(x) for x in re.findall(r"\d+", m.group(1))]
    if sorted(nums) != list(range(95)):
        raise SystemExit(f"STRIP is not a permutation of 0..94: {len(nums)}")
    return nums


def write_catalog(scapes, loc, raw_map, photos, dsp_ids, strip) -> None:
    lines = [
        "// Generated by macos/Scripts/generate_sources.py — do not edit by hand.",
        "import Foundation",
        "",
        "extension SoundCatalog {",
        "    public static let generatedSounds: [SoundDefinition] = [",
    ]
    for i, s in enumerate(scapes):
        name_ru = loc.get(s["name"], s["name"])
        audio = raw_map.get(i)
        is_dsp = i in dsp_ids
        if bool(audio) == is_dsp:
            raise SystemExit(f"sound {i} must be exactly one of recorded/DSP")
        photo = photos[i]
        lines.append("        SoundDefinition(")
        lines.append(f"            index: {i},")
        lines.append(f'            group: "{swift_escape(s["group"])}",')
        lines.append(f'            nameEn: "{swift_escape(s["name"])}",')
        lines.append(f'            nameRu: "{swift_escape(name_ru)}",')
        lines.append(f"            category: .{s['category']},")
        lines.append(f"            binaural: {str(s['binaural']).lower()},")
        lines.append(f"            requiresHeadphones: {str(s['requiresHeadphones']).lower()},")
        lines.append(f"            isProOnly: {str(s['isProOnly']).lower()},")
        lines.append(f'            noteEn: "{swift_escape(s["noteEn"])}",')
        lines.append(f'            noteRu: "{swift_escape(s["noteRu"])}",')
        if audio:
            lines.append(f'            recordedFile: "{audio}",')
        else:
            lines.append("            recordedFile: nil,")
        lines.append(f"            isDsp: {str(is_dsp).lower()},")
        lines.append(f'            sceneFile: "{photo}"')
        lines.append("        ),")
    lines.append("    ]")
    lines.append(f"    public static let generatedStrip: [Int] = {strip}")
    lines.append("}")
    lines.append("")
    (OUT / "SoundCatalog.generated.swift").write_text("\n".join(lines) + "\n", encoding="utf-8")


def write_kb(entries: list[dict]) -> None:
    lines = [
        "// Generated by macos/Scripts/generate_sources.py — do not edit by hand.",
        "import Foundation",
        "",
        "extension VipassanaKnowledgeBase {",
        "    public static let generatedEntries: [KbEntry] = [",
    ]
    for e in entries:
        tags = ", ".join(f'"{swift_escape(t)}"' for t in e["tags"])
        lines.append("        KbEntry(")
        lines.append(f'            id: "{swift_escape(e["id"])}",')
        lines.append(f'            tradition: "{swift_escape(e["tradition"])}",')
        lines.append(f'            titleEn: "{swift_escape(e["titleEn"])}",')
        lines.append(f'            titleRu: "{swift_escape(e["titleRu"])}",')
        lines.append(f"            tags: [{tags}],")
        lines.append(f'            ru: "{swift_escape(e["ru"])}",')
        lines.append(f'            en: "{swift_escape(e["en"])}"')
        lines.append("        ),")
    lines.append("    ]")
    lines.append("}")
    lines.append("")
    (OUT / "KnowledgeBase.generated.swift").write_text("\n".join(lines) + "\n", encoding="utf-8")
    (OUT / "kb.json").write_text(json.dumps(entries, ensure_ascii=False, indent=2), encoding="utf-8")


def main() -> None:
    OUT.mkdir(parents=True, exist_ok=True)
    organism = ANDROID / "java/com/phoneuse/ui/voice/OrganismSound.kt"
    scapes = parse_scapes(organism)
    loc = parse_loc(organism)
    raw_map = parse_raw_map(ANDROID / "java/com/phoneuse/ui/voice/AmbientLoops.kt")
    photos = parse_photos(ANDROID / "java/com/phoneuse/ui/chat/SceneBackdrop.kt")
    dsp_ids = parse_dsp_ids(ANDROID / "java/com/phoneuse/ui/voice/ScienceAudioEngine.kt")
    strip = parse_strip(organism)
    write_catalog(scapes, loc, raw_map, photos, dsp_ids, strip)
    entries = parse_kb(ANDROID / "java/com/phoneuse/vipassana/VipassanaKnowledgeBase.kt")
    write_kb(entries)
    print(f"generated {len(scapes)} sounds, {len(entries)} KB entries")


if __name__ == "__main__":
    main()
