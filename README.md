# VoDub

Android video player with a dark, bilingual English/Persian interface and optional offline Persian subtitle narration. Use Open video file to select a video through the system file picker. VoDub does not request access to the device video library. Tap the fullscreen video to show or hide the controls; rotation does not recreate the player.

## Settings

English is the default interface language. Select English or فارسی in Settings; your language choice is saved on the device. Default narration speed: 140%; narration volume: 115%; movie volume: 70%; movie volume during narration: 35%. User adjustments are saved locally and take precedence over defaults.

## Persian voice

Full-precision **Piper Ganji** is bundled in the APK, sourced from the [official sherpa-onnx asset collection](https://github.com/k2-fsa/sherpa-onnx/releases/tag/tts-models). The build checks the archive's SHA-256 and contents, and the APK verifier hashes the packaged copy. On first launch the app verifies and prepares the voice locally in private storage. There is no in-app model download or internet permission.

The player keeps the screen on during playback and buffering; pausing or leaving playback restores normal screen timeout. Narration volume can be boosted up to 250%, with a limiter to avoid hard clipping. Subtitle display and narration are independent. Narration is not stopped when a subtitle disappears. To avoid a growing delay, only the latest recent cue waits behind speech already playing; on dense dialogue, some cues can be skipped rather than overlapping or interrupting the current sentence. Seeking or pausing cancels narration. Ellipses add a brief pause.

The video menu imports SRT, ASS/SSA and WebVTT (UTF-8, UTF-16 with BOM, or Windows-1256) or exports supported embedded MKV text subtitles as SRT. Image subtitles are not OCR'd; not all devices support all audio and video codecs.

## Build

Android 8+ is required for installation. Build dependencies: JDK 17, Gradle 8.9, Android SDK 35 and build tools 35.0.0.

```sh
bash scripts/build-apk.sh
```

GitHub Actions runs unit tests and Android lint, builds the debug APK, verifies its signature, and uploads the APK. The local build script names it `vodubv1.0.4.apk`. The standalone installer uses package ID `com.vodub.player.standalone`, so it does not overwrite or conflict with earlier debug installers. Previous app data is not migrated or deleted. Extract the APK from the GitHub artifact ZIP before installing. A future in-place update requires using the same package ID and a persistent signing key.
