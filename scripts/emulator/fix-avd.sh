#!/bin/bash
# One-off: create a pristine AVD because rythm_final's userdata qcow2 got
# corrupted by crashed emulator runs (repeated SIGSEGV after partial boot).
export ANDROID_HOME=$HOME/tools/android-sdk
export JAVA_HOME=$HOME/tools/jdk21
export PATH=$JAVA_HOME/bin:$PATH
AVDM=$ANDROID_HOME/cmdline-tools/latest/bin/avdmanager
IMG='system-images;android-36;google_apis;x86_64'

echo no | "$AVDM" create avd -n rythm_live -k "$IMG" -d pixel_7 --force 2>&1 | tail -3
if ! "$AVDM" list avd 2>/dev/null | grep -q 'Name: rythm_live'; then
  echo "pixel_7 profile failed; creating without a device profile"
  echo no | "$AVDM" create avd -n rythm_live -k "$IMG" --force 2>&1 | tail -3
fi
"$AVDM" list avd 2>&1 | grep -E 'Name|Path|Target' | head -8
