#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
MACOS="$ROOT/macos"
VENDOR="$MACOS/.vendor/llama.cpp"
OUT="$MACOS/Resources/runtime"

mkdir -p "$MACOS/.vendor" "$OUT"

if [[ ! -d "$VENDOR/.git" ]]; then
  git clone --depth 1 https://github.com/ggerganov/llama.cpp.git "$VENDOR"
fi

BUILD="$VENDOR/build-terhon"
CMAKE_ARGS=(
  -S "$VENDOR" -B "$BUILD"
  -DCMAKE_BUILD_TYPE=Release
  -DBUILD_SHARED_LIBS=OFF
  -DCMAKE_OSX_DEPLOYMENT_TARGET=13.0
  -DLLAMA_BUILD_SERVER=ON
)
if [[ -n "${TERHON_LLAMA_ARCHS:-}" ]]; then
  # Universal llama-server (Apple Silicon + Intel) for the single macOS build.
  CMAKE_ARGS+=(-DCMAKE_OSX_ARCHITECTURES="$TERHON_LLAMA_ARCHS")
fi
# Flag names changed across llama.cpp releases.
cmake "${CMAKE_ARGS[@]}" -DGGML_METAL=ON -DLLAMA_METAL=ON || cmake "${CMAKE_ARGS[@]}"
cmake --build "$BUILD" --config Release -j "$(sysctl -n hw.ncpu 2>/dev/null || echo 4)" --target llama-server

SERVER=""
for candidate in \
  "$BUILD/bin/llama-server" \
  "$BUILD/bin/Release/llama-server" \
  "$BUILD/llama-server"; do
  if [[ -x "$candidate" ]]; then SERVER="$candidate"; break; fi
done
if [[ -z "$SERVER" ]]; then
  echo "llama-server binary not found" >&2
  find "$BUILD" -name 'llama-server' | head
  exit 1
fi
cp "$SERVER" "$OUT/llama-server"
chmod +x "$OUT/llama-server"
echo "llama-server ready: $OUT/llama-server"
