#!/usr/bin/env bash
# Generate a small, royalty-free test library and push it to /sdcard/Music/.
# Requires: ffmpeg, adb (with a connected device and USB debugging enabled).
# Broadcast scanning is unreliable on modern Android; use the app's debug-only
# "Scan test files" helper (MediaScannerConnection.scanFile) afterwards.
set -euo pipefail

OUT="$(mktemp -d)"
DEVICE_DIR="/sdcard/Music/RythmTest"
echo "Working in $OUT"

tone() {
  local file="$1" freq="$2" title="$3" artist="$4" album="$5" genre="$6" track="$7" year="$8"
  ffmpeg -loglevel error -y -f lavfi -i "sine=frequency=$freq:duration=8" \
    -metadata title="$title" -metadata artist="$artist" -metadata album="$album" \
    -metadata genre="$genre" -metadata track="$track" -metadata date="$year" \
    "$OUT/$file"
}

tone "01-sine.mp3"  440 "Alpha Sine"    "Srinu"  "First Album"  "Ambient"  1 2024
tone "02-sine.m4a"  523 "Beta Sine"     "Srinu"  "First Album"  "Ambient"  2 2024
tone "03-sine.flac" 659 "Gamma Sine"    "Duet"   "Second Album" "Jazz"     1 2023
tone "04-sine.ogg"  784 "Delta Sine"    "Duet"   "Second Album" "Jazz"     2 2023
tone "05-sine.opus" 880 "Epsilon Sine"  "Solo"   "Third Album"  "Rock"     1 2022
tone "06-sine.wav"  988 "Zeta Sine"     "Solo"   "Third Album"  "Rock"     2 2022
ffmpeg -loglevel error -y -f lavfi -i "sine=frequency=220:duration=8" "$OUT/07-untagged.mp3"
printf 'this is not audio' > "$OUT/08-corrupt.mp3"

adb shell "mkdir -p '$DEVICE_DIR'"
adb push "$OUT/." "$DEVICE_DIR/"
echo "Pushed $(find "$OUT" -type f | wc -l) files to $DEVICE_DIR"
echo "Now open Rythm and use the debug-only 'Scan test files' action."
echo "Local copies kept at: $OUT"
