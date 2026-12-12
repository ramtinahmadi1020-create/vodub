#!/usr/bin/env bash
set -euo pipefail
apk=${1:?Usage: bash scripts/verify-apk.sh path/to/app.apk}
sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}
: "${sdk:?Set ANDROID_HOME to the Android SDK directory}"
tools=$sdk/build-tools/35.0.0
unzip -tq "$apk"
"$tools/apksigner" verify --verbose --min-sdk-version 26 "$apk"
manifest=$("$tools/aapt" dump badging "$apk")
grep -Fq "package: name='com.app.vidubl' versionCode='15' versionName='1.2.7'" <<< "$manifest"
grep -Fq "sdkVersion:'26'" <<< "$manifest"
grep -Fq "launchable-activity: name='com.app.vidubl.MainActivity'" <<< "$manifest"
grep -Fq "leanback-launchable-activity: name='com.app.vidubl.MainActivity'" <<< "$manifest"
archive=$(unzip -Z1 "$apk")
for abi in arm64-v8a armeabi-v7a x86_64; do
  for lib in libonnxruntime.so libsherpa-onnx-jni.so; do
    grep -Fxq "lib/$abi/$lib" <<< "$archive" || {
      echo "Missing $abi/$lib in APK" >&2
      exit 1
    }
  done
done
sha256sum "$apk"
if grep -Eq '^assets/.*(\.onnx|\.tar\.bz2)$' <<< "$archive"; then
  echo 'Download-only APK unexpectedly contains voice weights' >&2
  exit 1
fi
