#!/usr/bin/env bash
set -euo pipefail
sdk=${ANDROID_HOME:?Android SDK is required}
image='system-images;android-30;google_apis;x86_64'
sdkmanager --install 'emulator' 'platform-tools' "$image"
printf 'no\n' | avdmanager create avd --force -n vodub_smoke -k "$image"
accel=off
if [[ -e /dev/kvm ]] && sudo chmod a+rw /dev/kvm; then accel=on; fi
"$sdk/emulator/emulator" -avd vodub_smoke -accel "$accel" -no-window -no-audio -no-boot-anim -no-snapshot -gpu swiftshader_indirect -memory 2048 > /tmp/vodub-emulator.log 2>&1 &
emulator_pid=$!
trap 'kill "$emulator_pid" 2>/dev/null || true' EXIT
timeout 240 adb wait-for-device
for i in {1..90}; do
  [[ $(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r') == 1 ]] && break
  if ! kill -0 "$emulator_pid" 2>/dev/null; then cat /tmp/vodub-emulator.log; exit 1; fi
  sleep 3
done
[[ $(adb shell getprop sys.boot_completed | tr -d '\r') == 1 ]]
adb shell input keyevent 82
adb shell svc wifi disable
adb shell svc data disable
"$1" --no-daemon connectedDebugAndroidTest || {
  adb logcat -d -s AndroidRuntime VoDubSpeech libc | tail -120
  exit 1
}
