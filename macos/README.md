# Terhon Zen for macOS

Native Swift / SwiftUI meditation app that mirrors the Android Terhon Zen catalog: 95 soundscapes, 96 real scene photographs, equal-power A/B loop crossfades, binaural DSP, and the 24-topic Vipassana knowledge base with BM25 retrieval.

The built-in assistant is an **offline AI for answering questions about meditation and Vipassana**. Lite builds answer from the offline knowledge base when no GGUF model is present. Full builds embed a GGUF model and `llama.cpp` (`llama-server`, Metal on Apple Silicon, CPU on Intel) inside the `.app`.

## Requirements

- macOS 13 or later
- Xcode Command Line Tools (`swift`, `codesign`, `hdiutil`, `iconutil`)
- `ffmpeg` (converts the repo’s recorded `.ogg` loops to CAF for AVFoundation)

## Build from the command line

```bash
# from the repository root
brew install ffmpeg   # once, if needed
macos/Scripts/prepare-assets.sh
cd macos
swift test
swift build -c release
macos/Scripts/build-app.sh lite
macos/Scripts/package-dmg.sh lite
```

The Lite app is written to `macos/dist/lite/Terhon Zen.app` and `macos/dist/TerhonZen-macOS-Lite.dmg`.

### Full offline-model build

```bash
# Place a GGUF model at:
#   macos/Resources/models/terhon-zen-offline.gguf
macos/Scripts/build-llama.sh
macos/Scripts/build-app.sh full
macos/Scripts/package-dmg.sh full
```

Lite can also load a local GGUF later from **Sounds & scenes → Load GGUF…** if `llama-server` is bundled.

## Install the DMG

1. Open `TerhonZen-macOS-Lite.dmg` (or the Full DMG).
2. Drag **Terhon Zen** onto **Applications**.

## Opening an ad-hoc signed app (Gatekeeper)

CI builds are ad-hoc signed, not notarized with an Apple Developer ID. The first launch may be blocked:

1. In Finder, Control-click **Terhon Zen** → **Open**, then confirm **Open**.
2. Or run: `xattr -dr com.apple.quarantine "/Applications/Terhon Zen.app"` and open the app again.
3. If macOS still blocks it: **System Settings → Privacy & Security → Open Anyway**.

## Controls

- Click the gold Terhon logo to play or pause (gentle pulse, no play triangle).
- `Space` play/pause · `←`/`→` previous/next sound and matching photograph · drag horizontally to change scene · `S` sounds menu · `Esc` close menus · `M` silence.
- Ask a question in the bottom field. Answers stay on-device.

## Tests

`swift test` checks BM25 retrieval, greeting isolation, the 95-sound / 96-photo catalog against Android assets, binaural DSP generation, and equal-power crossfade math.
