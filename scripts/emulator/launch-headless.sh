#!/bin/bash
# WSL-side launcher for the Rythm test emulator.
# Called by start.ps1 via `wsl -e bash <this-file>` in a detached process.
# Environment: RYTHM_AVD (default rythm_final).
export ANDROID_HOME=$HOME/tools/android-sdk
export ANDROID_SDK_ROOT=$HOME/tools/android-sdk

# Fix: Android emulator wants /run/user/<uid>/avd/running, which WSL does not
# provide. Point it at a writable runtime dir.
export XDG_RUNTIME_DIR=/tmp/runtime-srinu
mkdir -p "$XDG_RUNTIME_DIR"
chmod 700 "$XDG_RUNTIME_DIR"

AVD="${RYTHM_AVD:-rythm_final}"
LOG="${RYTHM_EMU_LOG:-/tmp/rythm_emu_stable.log}"
exec >>"$LOG" 2>&1
echo "=== emulator launch $(date -u +%FT%TZ) | avd=$AVD ==="

# Known-good flags. Do NOT add -feature -Vulkan: it makes QEMU spin at ~100% CPU
# and never publish adb. Do NOT add -no-window to a *visible* launch; scrcpy is
# the display path for this headless emulator.
exec "$HOME/tools/android-sdk/emulator/emulator" \
  -avd "$AVD" \
  -no-window \
  -no-audio \
  -no-boot-anim \
  -gpu swiftshader_indirect \
  -memory 2048 \
  -no-snapshot-save
