#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
bash scripts/fetch-engine.sh
gradle --no-daemon testDebugUnitTest lintDebug assembleDebug
sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}
if [[ -z "$sdk" || ! -x "$sdk/build-tools/35.0.0/apksigner" ]]; then
  echo 'Set ANDROID_HOME to an Android SDK with build-tools;35.0.0 installed.' >&2
  exit 1
fi
apk=app/build/outputs/apk/debug/app-debug.apk
bash scripts/verify-apk.sh "$apk"
cp "$apk" vidublv1.2.7.apk
printf '\nAPK: %s/vidublv1.2.7.apk\n' "$PWD"
