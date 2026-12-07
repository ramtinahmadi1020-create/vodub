#!/usr/bin/env bash
set -euo pipefail
apk=${1:?Usage: bash scripts/verify-apk.sh path/to/app.apk}
sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}
: "${sdk:?Set ANDROID_HOME to the Android SDK directory}"
tools=$sdk/build-tools/35.0.0
unzip -tq "$apk"
"$tools/apksigner" verify --verbose --min-sdk-version 26 "$apk"
manifest=$("$tools/aapt" dump badging "$apk")
grep -Fq "package: name='com.vodub.player.standalone' versionCode='10' versionName='1.1.5'" <<< "$manifest"
grep -Fq "sdkVersion:'26'" <<< "$manifest"
grep -Fq "launchable-activity: name='com.vodub.app.MainActivity'" <<< "$manifest"
grep -Fq "leanback-launchable-activity: name='com.vodub.app.MainActivity'" <<< "$manifest"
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
unzip -p "$apk" assets/ganji-persian.tar.bz2 | sha256sum -c <(printf '%s  -\n' 6eae2acccd1b4460159fa5acdad4bb5d2df6d64d8da3e4029dbdff4db14e7a7a)
if grep -Fq 'android.permission.INTERNET' <<< "$manifest"; then
  echo 'Offline APK unexpectedly requests internet access' >&2
  exit 1
fi
