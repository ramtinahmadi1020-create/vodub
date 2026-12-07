#!/usr/bin/env bash
set -euo pipefail
apk=${1:?Usage: bash scripts/verify-apk.sh path/to/app.apk}
sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}
: "${sdk:?Set ANDROID_HOME to the Android SDK directory}"
tools=$sdk/build-tools/35.0.0
unzip -tq "$apk"
"$tools/apksigner" verify --verbose --min-sdk-version 26 "$apk"
manifest=$("$tools/aapt" dump badging "$apk")
grep -Fq "package: name='com.vodub.player' versionCode='5' versionName='1.0.3'" <<< "$manifest"
grep -Fq "sdkVersion:'26'" <<< "$manifest"
grep -Fq "launchable-activity: name='com.vodub.app.MainActivity'" <<< "$manifest"
archive=$(unzip -Z1 "$apk")
for lib in libonnxruntime.so libsherpa-onnx-jni.so; do
  grep -Fxq "lib/arm64-v8a/$lib" <<< "$archive"
done
sha256sum "$apk"
