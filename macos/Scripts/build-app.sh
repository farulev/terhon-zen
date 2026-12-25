#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
MACOS="$ROOT/macos"
FLAVOR="${1:-lite}"   # lite | full
ARCHS="${ARCHS:-}"
CONFIG="${CONFIG:-release}"

"$MACOS/Scripts/prepare-assets.sh"

cd "$MACOS"
SWIFT_ARGS=(-c "$CONFIG")
if [[ -n "$ARCHS" ]]; then
  # shellcheck disable=SC2206
  for arch in $ARCHS; do
    SWIFT_ARGS+=(--arch "$arch")
  done
fi

swift build "${SWIFT_ARGS[@]}" --product TerhonZen
BIN_DIR="$(swift build "${SWIFT_ARGS[@]}" --show-bin-path)"
BIN="$BIN_DIR/TerhonZen"
if [[ ! -x "$BIN" ]]; then
  echo "built binary not found at $BIN" >&2
  exit 1
fi

APP_NAME="Terhon Zen.app"
DIST="$MACOS/dist/$FLAVOR"
APP="$DIST/$APP_NAME"
rm -rf "$APP"
mkdir -p "$APP/Contents/MacOS" "$APP/Contents/Resources"

cp "$BIN" "$APP/Contents/MacOS/TerhonZen"
chmod +x "$APP/Contents/MacOS/TerhonZen"
cp "$MACOS/Info.plist" "$APP/Contents/Info.plist"
if [[ "$FLAVOR" == "full" ]]; then
  /usr/libexec/PlistBuddy -c "Set :CFBundleIdentifier com.terhon.vipassana.macos.full" "$APP/Contents/Info.plist" || true
fi

cp -R "$MACOS/Resources/Scenes" "$APP/Contents/Resources/Scenes"
cp -R "$MACOS/Resources/Audio" "$APP/Contents/Resources/Audio"
cp "$MACOS/Resources/terhon-logo.png" "$APP/Contents/Resources/terhon-logo.png"
if [[ -f "$MACOS/Resources/AppIcon.icns" ]]; then
  cp "$MACOS/Resources/AppIcon.icns" "$APP/Contents/Resources/AppIcon.icns"
fi

if [[ "$FLAVOR" == "full" ]]; then
  if [[ ! -f "$MACOS/Resources/models/terhon-zen-offline.gguf" ]]; then
    echo "Full build requires macos/Resources/models/terhon-zen-offline.gguf" >&2
    exit 1
  fi
  if [[ ! -x "$MACOS/Resources/runtime/llama-server" ]]; then
    echo "Full build requires macos/Resources/runtime/llama-server" >&2
    exit 1
  fi
  mkdir -p "$APP/Contents/Resources/models"
  cp "$MACOS/Resources/models/terhon-zen-offline.gguf" "$APP/Contents/Resources/models/terhon-zen-offline.gguf"
  cp "$MACOS/Resources/runtime/llama-server" "$APP/Contents/MacOS/llama-server"
  chmod +x "$APP/Contents/MacOS/llama-server"
fi

# Ad-hoc sign so Gatekeeper can open the app after the user allows it.
if command -v codesign >/dev/null 2>&1; then
  codesign --force --deep --sign - "$APP" || true
fi

echo "built $APP"
