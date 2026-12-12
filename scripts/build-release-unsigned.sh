#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
bash scripts/fetch-engine.sh
# CI's unsigned artifact is for publisher-signed voice QA, not store distribution.
case "${1:---voice-test}" in
  --voice-test) qa=true; version=1.2.6-voice-test ;;
  --production) qa=false; version=1.2.6 ;;
  *) echo 'Use --voice-test or --production' >&2; exit 2 ;;
esac
gradle --no-daemon -PvidublQaVoiceRelease="$qa" testDebugUnitTest lintRelease assembleRelease
src=app/build/outputs/apk/release/app-release-unsigned.apk
unzip -tq "$src"
sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}
: "${sdk:?Set ANDROID_HOME to the Android SDK directory}"
"$sdk/build-tools/35.0.0/zipalign" -P 16 -f 4 "$src" vidubl-1.2.6-aligned-unsigned.apk
manifest=$("$sdk/build-tools/35.0.0/aapt" dump badging vidubl-1.2.6-aligned-unsigned.apk)
grep -Fq "package: name='com.app.vidubl' versionCode='14' versionName='$version'" <<< "$manifest"
sha256sum vidubl-1.2.6-aligned-unsigned.apk
