#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
MACOS="$ROOT/macos"
FLAVOR="${1:-lite}"
VOL="Terhon Zen"
if [[ "$FLAVOR" == "full" ]]; then
  DMG_NAME="TerhonZen-macOS-Full.dmg"
else
  DMG_NAME="TerhonZen-macOS-Lite.dmg"
fi

APP="$MACOS/dist/$FLAVOR/Terhon Zen.app"
if [[ ! -d "$APP" ]]; then
  echo "missing app bundle: $APP" >&2
  exit 1
fi

STAGE="$MACOS/dist/dmg-$FLAVOR"
rm -rf "$STAGE"
mkdir -p "$STAGE"
cp -R "$APP" "$STAGE/Terhon Zen.app"
ln -s /Applications "$STAGE/Applications"

OUT="$MACOS/dist/$DMG_NAME"
rm -f "$OUT"
hdiutil create -volname "$VOL" -srcfolder "$STAGE" -ov -format UDZO "$OUT"
echo "packaged $OUT"
