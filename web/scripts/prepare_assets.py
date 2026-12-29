#!/usr/bin/env python3
"""Copy v1.0.20 photos and recordings into the web app and transcode AAC for Safari."""
from __future__ import annotations

import json
import os
import re
import shutil
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
WEB = Path(__file__).resolve().parents[1]
ANDROID_RAW = ROOT / "app/src/main/res/raw"
ANDROID_DRAW = ROOT / "app/src/main/res/drawable-nodpi"
V1020 = Path("/tmp/v1020")
VENDOR = WEB / "vendor/v1.0.20"
PHOTO_OUT = WEB / "public/media/photos"
SOUND_OUT = WEB / "public/media/sounds"
ASSET_PHOTO = WEB / "public/__cursor/assets/media/photos"
ASSET_SOUND = WEB / "public/__cursor/assets/media/sounds"
CATALOGUE_OUT = WEB / "lib/catalogue.json"


def read(path: Path) -> str:
    return path.read_text(encoding="utf-8")


def parse_sounds(src: str) -> list[dict]:
    sounds = []
    pattern = re.compile(
        r'Scape\("([^"]+)",\s*"([^"]+)",\s*Category\.(\w+)(?:,\s*binaural\s*=\s*(true|false))?'
        r'(?:,\s*noteEn\s*=\s*"([^"]*)")?(?:,\s*noteRu\s*=\s*"([^"]*)")?'
        r'(?:,\s*isProOnly\s*=\s*(true|false))?(?:,\s*requiresHeadphones\s*=\s*([^)]+))?\)'
    )
    for i, m in enumerate(pattern.finditer(src)):
        binaural = m.group(4) == "true"
        req = m.group(8)
        requires = binaural if req is None else (req.strip() == "true" or (req.strip() == "binaural" and binaural))
        sounds.append(
            {
                "id": i,
                "group": m.group(1),
                "name": m.group(2).replace("—", ", ").replace("–", "-"),
                "category": m.group(3),
                "binaural": binaural,
                "noteEn": (m.group(5) or "").replace("—", ", ").replace("–", "-"),
                "noteRu": (m.group(6) or "").replace("—", ", ").replace("–", "-"),
                "isProOnly": m.group(7) == "true",
                "requiresHeadphones": requires,
            }
        )
    return sounds


def parse_raw_map(src: str) -> dict[int, str]:
    mapping = {}
    for m in re.finditer(r"(\d+)\s+to\s+R\.raw\.([A-Za-z0-9_]+)", src):
        mapping[int(m.group(1))] = m.group(2)
    return mapping


def parse_photos(src: str) -> list[str]:
    start = src.index("val SOUND_PHOTOS = intArrayOf(")
    end = src.index("fun resFor", start)
    block = src[start:end]
    return re.findall(r"R\.drawable\.(scene_[A-Za-z0-9_]+)", block)


def parse_dsp(src: str) -> dict[int, str]:
    modes = {}
    for m in re.finditer(r"([A-Z0-9_]+)\((\d+)", src):
        modes[int(m.group(2))] = m.group(1)
    return modes


def parse_strip(src: str) -> list[int]:
    m = re.search(r"val STRIP = listOf\((.*?)\)", src, re.S)
    if not m:
        raise SystemExit("STRIP not found")
    return [int(x) for x in re.findall(r"\d+", m.group(1))]


def parse_ru_names(src: str) -> dict[str, str]:
    loc = src.split("fun loc(s: String)", 1)[1].split("fun loc2", 1)[0]
    return {
        k.replace("—", ", ").replace("–", "-"): v.replace("—", ", ").replace("–", "-")
        for k, v in re.findall(r'"([^"]+)"\s*->\s*"([^"]+)"', loc)
    }


def apply_v1020_raw(mapping: dict[int, str]) -> dict[int, str]:
    overlay = V1020 / "app/src/main/java/com/phoneuse/ui/voice/AmbientLoops.kt"
    if overlay.exists():
        return parse_raw_map(read(overlay))
    # v1.0.20 remaps even when the patch tree is absent
    mapping = dict(mapping)
    mapping[43] = "real_yt_cave_ambience"
    mapping[50] = "real_yt_shishi_odoshi"
    mapping[90] = "real_yt_suikinkutsu"
    mapping[92] = "real_v17_twilight_owls"
    mapping[38] = "real_yt_artemis2_earthset"
    mapping[94] = "real_v17_bamboo_grove"
    return mapping


def find_photo(name: str) -> Path:
    for candidate in (
        VENDOR / "photos" / f"{name}.webp",
        V1020 / "app/src/main/res/drawable-nodpi" / f"{name}.webp",
        ANDROID_DRAW / f"{name}.webp",
    ):
        if candidate.exists():
            return candidate
    raise FileNotFoundError(name)


def find_sound(name: str) -> Path:
    for candidate in (
        VENDOR / "sounds" / f"{name}.ogg",
        V1020 / "app/src/main/res/raw" / f"{name}.ogg",
        ANDROID_RAW / f"{name}.ogg",
    ):
        if candidate.exists():
            return candidate
    wav = ANDROID_RAW / f"{name}.wav"
    if wav.exists():
        return wav
    raise FileNotFoundError(name)


def transcode(src: Path, dest: Path) -> None:
    dest.parent.mkdir(parents=True, exist_ok=True)
    if dest.exists() and dest.stat().st_mtime >= src.stat().st_mtime and dest.stat().st_size > 0:
        return
    cmd = [
        "ffmpeg", "-y", "-i", str(src),
        "-vn", "-c:a", "aac", "-b:a", "96k", "-ac", "2", "-ar", "44100",
        "-movflags", "+faststart", str(dest),
    ]
    subprocess.run(cmd, check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)


def main() -> None:
    organism = read(ROOT / "app/src/main/java/com/phoneuse/ui/voice/OrganismSound.kt")
    loops_src = read(ROOT / "app/src/main/java/com/phoneuse/ui/voice/AmbientLoops.kt")
    photos_src = read(ROOT / "app/src/main/java/com/phoneuse/ui/chat/SceneBackdrop.kt")
    dsp_src = read(ROOT / "app/src/main/java/com/phoneuse/ui/voice/ScienceAudioEngine.kt")

    sounds = parse_sounds(organism)
    raw_map = apply_v1020_raw(parse_raw_map(loops_src))
    photos = parse_photos(photos_src)
    dsp = parse_dsp(dsp_src)
    strip = parse_strip(organism)
    ru_names = parse_ru_names(organism)

    if len(sounds) != 95:
        raise SystemExit(f"expected 95 sounds, got {len(sounds)}")
    if len(photos) != 95:
        raise SystemExit(f"expected 95 photos, got {len(photos)}")

    PHOTO_OUT.mkdir(parents=True, exist_ok=True)
    SOUND_OUT.mkdir(parents=True, exist_ok=True)

    silent_photo = "scene_zen_tea"
    photo_files = []
    for name in photos + [silent_photo]:
        src = find_photo(name)
        dest = PHOTO_OUT / f"{name}.webp"
        shutil.copy2(src, dest)
        ASSET_PHOTO.mkdir(parents=True, exist_ok=True)
        shutil.copy2(src, ASSET_PHOTO / f"{name}.webp")
        photo_files.append(name)

    sound_files = sorted(set(raw_map.values()) | {"ambient_bell"})
    for name in sound_files:
        src = find_sound(name)
        ogg_dest = SOUND_OUT / f"{name}.ogg"
        if src.suffix == ".ogg":
            shutil.copy2(src, ogg_dest)
        transcode(src, SOUND_OUT / f"{name}.m4a")
        ASSET_SOUND.mkdir(parents=True, exist_ok=True)
        if ogg_dest.exists():
            shutil.copy2(ogg_dest, ASSET_SOUND / f"{name}.ogg")
        shutil.copy2(SOUND_OUT / f"{name}.m4a", ASSET_SOUND / f"{name}.m4a")

    scenes = []
    for s in sounds:
        i = s["id"]
        rec = raw_map.get(i)
        scenes.append(
            {
                **s,
                "photo": photos[i],
                "recording": rec,
                "dsp": dsp.get(i),
                "layered": i == 38 and rec is not None,
                "nameRu": ru_names.get(s["name"], s["name"]),
            }
        )

    catalogue = {
        "version": "1.0.20",
        "defaultScene": 13,
        "silentPhoto": silent_photo,
        "strip": strip,
        "bell": "ambient_bell",
        "scenes": scenes,
        "photos": sorted(set(photo_files)),
        "recordings": sound_files,
    }
    CATALOGUE_OUT.write_text(json.dumps(catalogue, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(f"scenes={len(scenes)} photos={len(set(photo_files))} recordings={len(sound_files)}")


if __name__ == "__main__":
    try:
        main()
    except Exception as exc:
        print(exc, file=sys.stderr)
        sys.exit(1)
