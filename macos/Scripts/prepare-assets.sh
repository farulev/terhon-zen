#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
MACOS="$ROOT/macos"
RES="$MACOS/Resources"
RAW="$ROOT/app/src/main/res/raw"
PHOTOS="$ROOT/app/src/main/res/drawable-nodpi"
ICON_SRC="$ROOT/fastlane/metadata/android/en-US/images/icon.png"

mkdir -p "$RES/Scenes" "$RES/Audio" "$RES/models" "$RES/runtime"

python3 "$MACOS/Scripts/generate_sources.py"

# Copy the 96 real scene photographs (95 sounds + Silent). Never generate images.
# Scene list from generated catalog
python3 - <<PY
from pathlib import Path
import re, shutil
root = Path("$ROOT")
photos = Path("$PHOTOS")
dest = Path("$RES/Scenes")
text = (root / "macos/Sources/TerhonZenCore/Generated/SoundCatalog.generated.swift").read_text()
names = re.findall(r'sceneFile: "([^"]+)"', text)
names.append("scene_zen_tea")
missing = []
for name in names:
    src = photos / f"{name}.webp"
    if not src.exists():
        missing.append(name)
        continue
    shutil.copy2(src, dest / f"{name}.webp")
if missing:
    raise SystemExit("missing scene photos: " + ", ".join(missing))
print(f"copied {len(names)} scene photos")
PY

# Convert recorded OGG loops to CAF so AVFoundation can play them without extra codecs.
if ! command -v ffmpeg >/dev/null 2>&1; then
  echo "ffmpeg is required to convert recorded OGG loops" >&2
  exit 1
fi

python3 - <<PY
from pathlib import Path
import re, subprocess
root = Path("$ROOT")
raw = Path("$RAW")
dest = Path("$RES/Audio")
text = (root / "macos/Sources/TerhonZenCore/Generated/SoundCatalog.generated.swift").read_text()
files = re.findall(r'recordedFile: "([^"]+)"', text)
files.append("ambient_bell")
for name in files:
    src = raw / f"{name}.ogg"
    out = dest / f"{name}.caf"
    if not src.exists():
        raise SystemExit(f"missing audio {src}")
    if out.exists() and out.stat().st_mtime >= src.stat().st_mtime:
        continue
    subprocess.check_call([
        "ffmpeg", "-y", "-i", str(src),
        "-c:a", "pcm_s16le", "-ar", "44100",
        str(out)
    ], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
print(f"converted {len(files)} recorded loops")
PY

cp "$ICON_SRC" "$RES/terhon-logo.png"

# Build AppIcon.icns on macOS; keep a PNG fallback otherwise.
if command -v iconutil >/dev/null 2>&1 && command -v sips >/dev/null 2>&1; then
  ICONSET="$RES/AppIcon.iconset"
  rm -rf "$ICONSET"
  mkdir -p "$ICONSET"
  for size in 16 32 64 128 256 512; do
    sips -z $size $size "$ICON_SRC" --out "$ICONSET/icon_${size}x${size}.png" >/dev/null
    dbl=$((size * 2))
    sips -z $dbl $dbl "$ICON_SRC" --out "$ICONSET/icon_${size}x${size}@2x.png" >/dev/null
  done
  iconutil -c icns "$ICONSET" -o "$RES/AppIcon.icns"
  rm -rf "$ICONSET"
fi

echo "assets ready in $RES"
