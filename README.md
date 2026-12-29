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
- Chat list and public `@username` lookup.
- Chat history and sending/receiving text messages.
- TDLib local database and files stored in the app-private directory.
- Burgundy dark UI, compact navigation, message bubbles and basic transitions.

This is an initial text-messaging client, not full Telegram feature parity. Voice/video calls, media sending and previews, stickers, push notifications, secret-chat UI, message editing, group administration and complete contact management are not implemented yet.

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
   - `Burgundy-release-APKs-unsigned`: release APKs, not installable until signed with your own release key.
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

The signed debug APKs are under `app/build/outputs/apk/debug/`. Release APKs are unsigned unless a release signing configuration is added.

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
  build.gradle
  settings.gradle
  gradlew
```

## Upstream references

- TDLib Android build instructions: <https://github.com/tdlib/td/tree/master/example/android>
- TDLib documentation: <https://core.telegram.org/tdlib/>
- Telegram API credentials: <https://my.telegram.org/>
