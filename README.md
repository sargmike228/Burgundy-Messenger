# Burgundy

Burgundy is a Java Android Telegram client built on the official TDLib JSONJava/JNI interface.

## Compatibility

- Minimum Android version: Android 8.0 (API 26).
- 32-bit ARM: `armeabi-v7a`.
- 64-bit ARM: `arm64-v8a`.
- Java only for application code; no Kotlin source.
- TDLib is built from the official `tdlib/td` repository for both ABIs.

The Gradle ABI split configuration creates per-ABI APKs and a universal APK containing both native libraries.

## What is included

- Telegram phone-number authentication, code, 2-step password and email authentication states.
- Chat list and Telegram-contact lookup, public `@username` lookup, public group/channel search, participant lists and shareable invitation links.
- Activity-sorted chat list with personal/group/channel/unread/archive filters and persistent user-created folders.
- Paginated chat history, locally saved drafts, text messages, retry for failed sends, message editing/deletion and chat-history deletion.
- Sending photos, audio files and documents through Android's file picker.
- Sending a selected Telegram contact as a real message attachment.
- Replies, forwarding, reactions, message search, rich text entities, chat mute/archive/pin actions, poll voting and scheduled text messages (long-press Send).
- Reaction counts, sender/read states, typing and upload/recording activity indicators.
- In-app photo viewing with pinch zoom, media and document saving through Android's document picker, in-app video and audio playback, file opening and voice-note recording.
- Saved Messages chat, profile photo/name/bio/username editing, profile sharing, photo visibility choice and Telegram privacy/session controls.
- Android microphone and notifications permissions, notification channels and voice-message recording.
- Android Share Sheet receive support for text, photos, video, audio and documents.
- TDLib `registerDevice` integration for FCM tokens; automatic FCM token acquisition requires `google-services.json` and a configured Firebase project.
- Android deep-link handling for `tg://resolve` and public `https://t.me/...` links.
- Invite-link preview and join/request actions for `t.me/+...`, `t.me/joinchat/...`, and `tg://join` links.
- Sticker search and sending through TDLib, secret chats through TDLib, and app cache usage/cleanup controls.
- Active story viewing and photo/video story publishing through confirmed TDLib story APIs.
- Current-location sharing through Android location permissions and TDLib `inputMessageLocation`.
- Short video capture through the Android camera, with caption and TDLib video upload.
- Real regular polls and quizzes, poll revoting and outgoing-poll closure through TDLib.
- Forum topic listing and creation for TDLib-supported forum supergroups.
- Block/unblock users, chat/user reports, active-session controls and account deletion through TDLib-supported flows.
- TDLib local database and files stored in the app-private directory.
- Burgundy dark UI with redesigned chat and conversation screens, live chat filtering, message bubbles and transitions.

This is an early client, not a Telegram feature-complete replacement. Received photos, videos, voice notes and audio files have in-app playback/viewers; other documents rely on compatible Android apps. Audio playback is limited to the foreground conversation and stops when the activity pauses. Audio/video calls and live group calls require a complete WebRTC signaling and media transport implementation and are not enabled by a TDLib-only UI. Secret chats, stickers, GIFs and active-story viewing/posting use real TDLib APIs. Advanced polls/quizzes, forum topics and complete contact management are only partially implemented. Basic group participant management and invitation are available through TDLib; advanced audit logs and per-right administration depend on TDLib account permissions. Notifications are generated while TDLib is running; reliable push delivery after the process stops requires push-service configuration and is not provided by this client.

## Telegram API credentials

The app needs the Telegram `api_id` and `api_hash` for the application registered at <https://my.telegram.org/>. Do not commit them to a public repository.

For GitHub Actions, add these repository **Actions secrets**:

- `TELEGRAM_API_ID`
- `TELEGRAM_API_HASH`

The workflow injects them into `BuildConfig` during the build. The values are still present in the distributed APK because a Telegram client must send them to Telegram; they are not user login credentials. Never put Telegram phone login codes, passwords, or TDLib session/database files in GitHub.

For a local build, pass them as environment variables:

```bash
TELEGRAM_API_ID=YOUR_API_ID TELEGRAM_API_HASH=YOUR_API_HASH ./gradlew assembleDebug
```

## Build automatically with GitHub Actions

This project includes `.github/workflows/android.yml`. GitHub's hosted `ubuntu-24.04` runner performs the native build; your Android 8.1/32-bit Termux device does not need to install or run the NDK.

1. Create a GitHub repository. A private repository is recommended.
2. Upload the contents of this `Burgundy` folder to the repository root (the `.github` folder must be included).
3. Open **Settings → Secrets and variables → Actions → New repository secret** and add `TELEGRAM_API_ID` and `TELEGRAM_API_HASH` using the values from your Telegram API application.
4. Open the repository's **Actions** tab, choose **Burgundy Android APKs**, then select **Run workflow**. A push to `main` or `master` also starts a build.
5. When the workflow finishes successfully, open the run and download the artifacts:
   - `Burgundy-debug-APKs`: signed APKs suitable for installation/testing.
   - `Burgundy-release-APKs`: release APKs. They are signed only when release-signing secrets are configured.
   - `Burgundy-TDLib-build-info`: TDLib commit and native build details.

For a 32-bit-only device, select the `armeabi-v7a` debug APK. For a 64-bit device, select the `arm64-v8a` debug APK. The universal debug APK contains both ABIs and can be installed on either compatible device.

## Build requirements for a local desktop Linux host

- 64-bit Linux, macOS, or Windows with Bash/WSL.
- JDK 17.
- Android SDK command-line tools.
- Git, Bash, CMake, Ninja, a C/C++ toolchain, PHP CLI, Perl, gperf, make, wget/curl, unzip and zip.
- Internet access to GitHub, Google Android SDK repositories and upstream dependency sources.

The automatic native build uses Android NDK `28.2.13676358`, CMake `3.22.1`, Android platform 34 and native minimum API 26. It builds OpenSSL and TDLib for `armeabi-v7a` and `arm64-v8a`.

A 32-bit Android device running Termux is a supported **target** for the `armeabi-v7a` APK, but it is not a supported host for Google's Linux x86_64 NDK toolchain. Use the included GitHub Actions workflow for builds.

## Manual desktop build

```bash
chmod +x gradlew scripts/prepare_tdlib.sh
TELEGRAM_API_ID=YOUR_API_ID TELEGRAM_API_HASH=YOUR_API_HASH ./gradlew --no-daemon clean assembleDebug assembleRelease
```

The signed debug APKs are under `app/build/outputs/apk/debug/`. Release builds enable R8 code/resource shrinking and are unsigned unless release signing credentials are supplied through environment variables: `SIGNING_STORE_FILE`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS` and `SIGNING_KEY_PASSWORD`.

For production GitHub Actions release signing, add the keystore encoded as Base64 in the `ANDROID_KEYSTORE_BASE64` Actions secret, plus `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS` and `SIGNING_KEY_PASSWORD`. The private keystore is decoded only into the runner's temporary directory and is never stored in the repository. If production secrets are absent, CI generates the test-only `burgundy-test-signing.jks` and uses it for release APK signing. The test keystore is not suitable for production.

The workflow caches `.tdlib-cache` between runs. This directory contains the TDLib checkout, native build outputs and generated wrapper; it is ignored by Git and remains outside Gradle's `clean` output.

## Project structure

```text
Burgundy/
  .github/workflows/android.yml
  app/
    src/main/java/com/burgundy/messenger/
      core/TelegramConfig.java
      core/TdLibManager.java
      core/DatabaseKeyStore.java
      model/ChatItem.java
      model/MessageItem.java
      ui/MainActivity.java
    src/main/res/
    src/main/AndroidManifest.xml
    build.gradle
  scripts/prepare_tdlib.sh
  .tdlib-cache/            # generated locally and cached by GitHub Actions
  build.gradle
  settings.gradle
  gradlew
```

## Upstream references

- TDLib Android build instructions: <https://github.com/tdlib/td/tree/master/example/android>
- TDLib documentation: <https://core.telegram.org/tdlib/>
- Telegram API credentials: <https://my.telegram.org/>
