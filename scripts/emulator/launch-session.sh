#!/bin/bash
# WSL-side launcher for the persistent, visible Rythm emulator session.
# Called by open.ps1 via `wsl -e bash <this-file>` in a detached process.
# Environment: RYTHM_AVD (default rythm_final), RYTHM_GPU (default host).
export ANDROID_HOME=$HOME/tools/android-sdk
export ANDROID_SDK_ROOT=$HOME/tools/android-sdk

# The emulator wants /run/user/<uid>/avd/running; WSL has no user runtime dir.
export XDG_RUNTIME_DIR=/tmp/runtime-srinu
mkdir -p "$XDG_RUNTIME_DIR"
chmod 700 "$XDG_RUNTIME_DIR"

AVD="${RYTHM_AVD:-rythm_final}"
GPU="${RYTHM_GPU:-host}"
LOG="${RYTHM_SESSION_LOG:-/tmp/rythm_session.log}"
exec >>"$LOG" 2>&1
echo "=== session launch $(date -u +%FT%TZ) avd=$AVD gpu=$GPU ==="

# Hardware KVM is present (/dev/kvm). -gpu host gives the smoothest rendering;
# open.ps1 retries with swiftshader_indirect if this fails to publish adb.
# Cold boot with -no-snapshot-load/-save is the proven-stable configuration on
# this AVD (quickboot snapshot load segfaulted, exit 139).
exec "$ANDROID_HOME/emulator/emulator" \
  -avd "$AVD" \
  -no-window \
  -no-audio \
  -no-boot-anim \
  -gpu "$GPU" \
  -memory 2048 \
  -no-snapshot-load \
  -no-snapshot-save
