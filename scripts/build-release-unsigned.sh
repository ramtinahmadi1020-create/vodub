#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
bash scripts/fetch-engine.sh
gradle --no-daemon testDebugUnitTest lintRelease assembleRelease
src=app/build/outputs/apk/release/app-release-unsigned.apk
unzip -tq "$src"
sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}
: "${sdk:?Set ANDROID_HOME to the Android SDK directory}"
"$sdk/build-tools/35.0.0/zipalign" -P 16 -f 4 "$src" vidubl-1.2.6-aligned-unsigned.apk
manifest=$("$sdk/build-tools/35.0.0/aapt" dump badging vidubl-1.2.6-aligned-unsigned.apk)
grep -Fq "package: name='com.app.vidubl' versionCode='18' versionName='1.2.7'" <<< "$manifest"
# Keep the active workflow's legacy upload path; the APK inside declares 1.2.7.
sha256sum vidubl-1.2.6-aligned-unsigned.apk
