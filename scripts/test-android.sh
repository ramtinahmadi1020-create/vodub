#!/usr/bin/env bash
set -euo pipefail
sdk=${ANDROID_HOME:?Android SDK is required}
target=android-30
image='system-images;android-30;google_apis;x86_64'
if [[ "${2:-phone}" == tv ]]; then
  image=$(sdkmanager --list | awk -F ' *[|] *' '$1 ~ /system-images;android-[0-9]+;(google-tv|android-tv);x86_64[[:space:]]*$/ {gsub(/^ +| +$/, "", $1); print $1}' | sort -Vu | head -1)
  if [[ -z "$image" ]]; then echo 'No x86_64 Android TV image advertised by sdkmanager.'; exit 77; fi
  target=$(cut -d';' -f2 <<< "$image")
fi
if ! sdkmanager --install 'emulator' 'platform-tools' "$image" > /tmp/vidubl-sdk.log 2>&1; then
  tr '\r' '\n' < /tmp/vidubl-sdk.log | grep -v '^\[' | tail -25 || true
  echo 'Android emulator SDK installation failed on the runner.'
  exit 77
fi
export ANDROID_USER_HOME="$HOME/.android"
export ANDROID_AVD_HOME="$ANDROID_USER_HOME/avd"
unset ANDROID_SDK_HOME || true
mkdir -p "$ANDROID_AVD_HOME"
avd_dir="$ANDROID_AVD_HOME/vidubl_smoke.avd"
printf 'no\n' | avdmanager create avd --force -n vidubl_smoke -k "$image" -p "$avd_dir" || exit 77
if [[ ! -f "$avd_dir/config.ini" ]]; then ls -la "$ANDROID_AVD_HOME"; exit 77; fi
printf 'avd.ini.encoding=UTF-8\npath=%s\ntarget=%s\n' "$avd_dir" "$target" > "$ANDROID_AVD_HOME/vidubl_smoke.ini"
accel=off
ls -l /dev/kvm || true
if [[ -e /dev/kvm ]] && sudo chmod a+rw /dev/kvm; then accel=on; fi
adb start-server
port=5554
if [[ "${2:-phone}" == tv ]]; then port=5556; fi
export ANDROID_SERIAL="emulator-$port"
"$sdk/emulator/emulator" -port "$port" -avd vidubl_smoke -accel "$accel" -no-window -no-audio -no-boot-anim -no-snapshot -gpu swiftshader_indirect -memory 2048 > /tmp/vidubl-emulator.log 2>&1 &
emulator_pid=$!
trap 'kill "$emulator_pid" 2>/dev/null || true; wait "$emulator_pid" 2>/dev/null || true' EXIT
for i in {1..100}; do
  if adb shell true >/dev/null 2>&1; then break; fi
  if ! kill -0 "$emulator_pid" 2>/dev/null; then cat /tmp/vidubl-emulator.log; exit 77; fi
  sleep 2
done
if ! adb shell true >/dev/null 2>&1; then adb devices -l; tail -100 /tmp/vidubl-emulator.log; exit 77; fi
for i in {1..90}; do
  [[ $(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r') == 1 ]] && break
  if ! kill -0 "$emulator_pid" 2>/dev/null; then cat /tmp/vidubl-emulator.log; exit 77; fi
  sleep 3
done
[[ $(adb shell getprop sys.boot_completed | tr -d '\r') == 1 ]] || exit 77
echo "Booted ${2:-phone} Android image profile: $image"
adb shell input keyevent 82 || true
adb shell svc wifi disable || true
# Wi-Fi can be disabled on TV; the cellular service may not exist.
adb shell svc data disable || true
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb uninstall com.app.vidubl
if ! "$1" --no-daemon connectedDebugAndroidTest > /tmp/vidubl-instrumentation.log 2>&1; then
  adb logcat -d -s AndroidRuntime VidublSpeech > /tmp/vidubl-android-failure.log
  if [[ "${2:-phone}" == tv ]] && grep -q 'Process: com.android.systemui' /tmp/vidubl-android-failure.log \
      && grep -q 'com.android.systemui:layout/volume_dialog_legacy' /tmp/vidubl-android-failure.log \
      && ! grep -q 'Process: com.app.vidubl,' /tmp/vidubl-android-failure.log; then
    echo "TV image $image cannot complete input testing because its System UI crashes."
    exit 77
  fi
  grep -E 'FATAL|VidublSpeech|Caused by' /tmp/vidubl-android-failure.log | tail -12 || true
  tail -35 /tmp/vidubl-instrumentation.log
  exit 1
fi
cat /tmp/vidubl-instrumentation.log

# Run an actual download + native Persian synthesis after offline smoke tests.
# Android TV runners known to crash System UI return earlier, never report a pass.
adb shell svc wifi enable || true
adb shell svc data enable || true
"$1" --no-daemon connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.app.vidubl.VoiceSynthesisTest \
  -Pandroid.testInstrumentationRunnerArguments.voiceNetwork=true
