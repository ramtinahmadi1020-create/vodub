# VoDub

Android video player with an English dark interface and optional offline Persian subtitle narration. Open a local file or give the app permission to list local videos. Tap the fullscreen video to show or hide the controls; rotation does not recreate the player.

## Persian voice

Settings offers one voice: full-precision **Piper Ganji**, from the [official sherpa-onnx asset collection](https://github.com/k2-fsa/sherpa-onnx/releases/tag/tts-models). The 67.2 MB download is optional and verified by exact byte count and SHA-256 before installation. Internet access is only needed to download the voice. This is a fixed voice model, not adjustable emotional performance; pronunciation quality varies with the subtitle text.

The player keeps the screen on during playback and buffering; pausing or leaving playback restores normal screen timeout. Narration volume can be boosted up to 250%, with a limiter to avoid hard clipping. Subtitle display and narration are independent. Narration is not stopped when a subtitle disappears. To avoid a growing delay, only the latest recent cue waits behind speech already playing; on dense dialogue, some cues can be skipped rather than overlapping or interrupting the current sentence. Seeking or pausing cancels narration. Ellipses add a brief pause.

The video menu imports SRT, ASS/SSA and WebVTT (UTF-8, UTF-16 with BOM, or Windows-1256) or exports supported embedded MKV text subtitles as SRT. Image subtitles are not OCR'd; not all devices support all audio and video codecs.

## Build

Android 8+ is required for installation. Build dependencies: JDK 17, Gradle 8.9, Android SDK 35 and build tools 35.0.0.

```sh
bash scripts/build-apk.sh
```

GitHub Actions runs unit tests and Android lint, builds the debug APK, verifies its signature, and uploads the APK. The local build script names it `vodubv1.0.2.apk`. The current build uses the new Android package ID `com.vodub.player` so it can be installed alongside the old `com.vodub.app` build without a signing conflict. The old app data does not migrate automatically. Extract the APK from the GitHub artifact ZIP before installing. Debug signing keys can differ between independent builds of the same package.
