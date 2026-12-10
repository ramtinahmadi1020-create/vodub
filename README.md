# Vidubl

Android video player with a dark, bilingual English/Persian interface and optional offline Persian subtitle narration. Use Open video file to select a video through the system file picker. Vidubl does not request access to the device video library. Tap the fullscreen video to show or hide the controls; rotation does not recreate the player.

## Settings

English is the default interface language. Select English or فارسی in Settings; your language choice is saved on the device. Default narration speed: 140%; narration volume: 115%; movie volume: 70%; movie volume during narration: 35%. User adjustments are saved locally and take precedence over defaults.

## Persian voice

**Piper Ganji** is the free default. Download it in Settings → Voice models; no weights ship in the APK. Installation checks the exact size, SHA-256 and archive structure. Narration works locally after installation. The ten catalog alternatives are not purchasable yet.

The player keeps the screen on during playback and buffering; pausing or leaving playback restores normal screen timeout. Narration volume can be boosted up to 250%, with a limiter to avoid hard clipping. Subtitle display and narration are independent. Narration is not stopped when a subtitle disappears. To avoid a growing delay, only the latest recent cue waits behind speech already playing; on dense dialogue, some cues can be skipped rather than overlapping or interrupting the current sentence. Seeking or pausing cancels narration. Ellipses add a brief pause.

The video menu imports SRT, ASS/SSA and WebVTT (UTF-8, UTF-16 with BOM, or Windows-1256) or exports supported embedded MKV text subtitles as SRT. Image subtitles are not OCR'd; not all devices support all audio and video codecs.

## Build

Android 8+ is required for installation. Build dependencies: JDK 17, Gradle 8.9, Android SDK 35 and build tools 35.0.0.

```sh
bash scripts/build-apk.sh
```

GitHub Actions runs unit tests and Android lint, builds the debug APK, verifies its signature, and uploads the APK. The local build script names it `vidublv1.2.6.apk`. The official Android application ID is `com.app.vidubl`. Earlier builds with a different ID are separate installs; their on-device files and preferences are not migrated. The existing cloud origin, sign-in callback scheme and product IDs are retained for compatibility. Extract the APK from the GitHub artifact ZIP before installing. A future in-place update requires using the same package ID and a persistent signing key.

## Android TV and external controls

One APK supports phones and Android TV. The app detects TV mode, appears in the TV launcher, and adds larger remote-focusable controls. Select a file with the system picker, use **Browse TV videos** for Android-indexed media (permission requested only for this action on TV), or open a video from a TV file manager. Not every TV indexes USB media or ships a system picker.

On the TV remote, use the arrow keys and OK to show controls and move between them. Back hides the video controls and then exits the player. With a keyboard, use Tab or the arrows to move focus, Enter to select, Space or K to play/pause, J/L to seek ten seconds, and Menu to show or hide controls. Mouse clicks and the scroll wheel use Android's native pointer behavior.

The GitHub artifact is debug-signed for sideloading, not a Google Play production release. Production publishing requires a persistent signing key, a release build, and device compatibility validation.

Rapid seek input is combined into one bounded seek. If local playback stops progressing, Vidubl attempts one restart at the last position, preferring a software decoder when available. Further failures surface a **Retry playback** option instead of looping. Codec and device limitations still apply.

### Store registration: sign the release APK, not the debug artifact

Keep a persistent publisher keystore under your control (outside this repository), with a backup. Build locally with `gradle --no-daemon assembleRelease`. If the APK is unsigned, run Android SDK build-tools `zipalign -p -f 4 app/build/outputs/apk/release/app-release-unsigned.apk vidubl-aligned.apk`, then `apksigner sign --ks /path/to/publisher.jks --ks-key-alias YOUR_ALIAS --out vidubl-release.apk vidubl-aligned.apk`. The signer prompts for passwords; do not pass them on the command line or share the keystore. Verify using `apksigner verify --verbose --print-certs vidubl-release.apk` and `bash scripts/verify-apk.sh vidubl-release.apk` before uploading. Use the same application ID and signing identity for later updates, and increment the version code after an uploaded release.
