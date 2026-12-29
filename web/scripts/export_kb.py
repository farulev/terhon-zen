#!/usr/bin/env python3
"""Export the Android Vipassana knowledge base to JSON for the web assistant."""
from __future__ import annotations

import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SRC = ROOT / "app/src/main/java/com/phoneuse/vipassana/VipassanaKnowledgeBase.kt"
OUT = Path(__file__).resolve().parents[1] / "lib/knowledge-base.json"


def unescape(s: str) -> str:
    return (
        s.replace("\\n", "\n")
        .replace('\\"', '"')
        .replace("\\'", "'")
        .replace("—", ", ")
        .replace("–", "-")
        .replace("\u2014", ", ")
        .replace("\u2013", "-")
    )


def main() -> None:
    text = SRC.read_text(encoding="utf-8")
    entries = []
    chunks = text.split("KbEntry(")[1:]
    for chunk in chunks:
        id_m = re.search(r'id\s*=\s*"([^"]+)"', chunk)
        if not id_m:
            continue
        def field(name: str) -> str:
            m = re.search(rf'{name}\s*=\s*"((?:\\.|[^"\\])*)"', chunk)
            return unescape(m.group(1)) if m else ""
        tags_m = re.search(r"tags\s*=\s*listOf\((.*?)\)", chunk, re.S)
        tags = re.findall(r'"((?:\\.|[^"\\])*)"', tags_m.group(1) if tags_m else "")
        entries.append(
            {
                "id": id_m.group(1),
                "tradition": field("tradition"),
                "titleEn": field("titleEn"),
                "titleRu": field("titleRu"),
                "tags": tags,
                "ru": field("ru"),
                "en": field("en"),
            }
        )
    if len(entries) != 24:
        raise SystemExit(f"expected 24 KB entries, got {len(entries)}")
    OUT.write_text(json.dumps({"version": "1.0.19", "entries": entries}, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(f"kb entries={len(entries)}")


if __name__ == "__main__":
    main()
