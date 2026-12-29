#!/usr/bin/env bash
set -euo pipefail

# Build the official TDLib JSONJava Android interface for both ARM ABIs.
# Supported build host: 64-bit Linux/macOS/Windows Bash. 32-bit Termux is not a supported host.
ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
WORK_DIR="${BURGUNDY_TDLIB_WORK:-$ROOT_DIR/.tdlib-cache/work}"
OUTPUT_DIR="${BURGUNDY_TDLIB_OUTPUT:-$ROOT_DIR/.tdlib-cache/output}"
TD_REPO="$WORK_DIR/td"
NDK_VERSION="28.2.13676358"
ANDROID_API="26"
ABIS="armeabi-v7a arm64-v8a"

mkdir -p "$WORK_DIR" "$OUTPUT_DIR"

for tool in git bash; do
  command -v "$tool" >/dev/null 2>&1 || { echo "Missing required tool: $tool" >&2; exit 2; }
done

if [[ ! -d "$TD_REPO/.git" ]]; then
  echo "[Burgundy] Downloading official TDLib source..."
  git clone --depth 1 https://github.com/tdlib/td.git "$TD_REPO"
fi

ANDROID_DIR="$TD_REPO/example/android"
cd "$ANDROID_DIR"

# Reuse the SDK installed by the CI runner when possible. Otherwise use TDLib's
# own fetch-sdk.sh to provision a separate SDK on a supported desktop build host.
SDK_DIR="${BURGUNDY_TDLIB_SDK_DIR:-${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}}"
if [[ -z "$SDK_DIR" || ! -x "$SDK_DIR/cmdline-tools/latest/bin/sdkmanager" ]]; then
  SDK_DIR="$WORK_DIR/SDK"
fi
SDKMANAGER="$SDK_DIR/cmdline-tools/latest/bin/sdkmanager"

if [[ -x "$SDKMANAGER" ]]; then
  echo "[Burgundy] Using Android SDK: $SDK_DIR"
  yes | "$SDKMANAGER" --licenses >/dev/null 2>&1 || true
  "$SDKMANAGER" --install \
    "ndk;$NDK_VERSION" \
    "cmake;3.22.1" \
    "build-tools;34.0.0" \
    "platforms;android-34" >/dev/null
else
  if [[ -e "$SDK_DIR" ]]; then rm -rf "$SDK_DIR"; fi
  echo "[Burgundy] Installing Android SDK, NDK and CMake..."
  ./fetch-sdk.sh "$SDK_DIR" "$NDK_VERSION"
fi

for required in \
  "$SDK_DIR/ndk/$NDK_VERSION" \
  "$SDK_DIR/platforms/android-34" \
  "$SDK_DIR/build-tools/34.0.0" \
  "$SDK_DIR/cmake/3.22.1"; do
  [[ -d "$required" ]] || { echo "Missing Android SDK component: $required" >&2; exit 3; }
done

OPENSSL_DIR="$ANDROID_DIR/third-party/openssl"
if [[ ! -d "$OPENSSL_DIR/armeabi-v7a/include" || ! -s "$OPENSSL_DIR/armeabi-v7a/lib/libcrypto.a" || ! -d "$OPENSSL_DIR/arm64-v8a/include" || ! -s "$OPENSSL_DIR/arm64-v8a/lib/libcrypto.a" ]]; then
  echo "[Burgundy] Building OpenSSL for both ABIs..."
  rm -rf "$OPENSSL_DIR"
  ./build-openssl.sh "$SDK_DIR" "$NDK_VERSION" "third-party/openssl" "OpenSSL_1_1_1w"
fi

LIB32="$ANDROID_DIR/tdlib/libs/armeabi-v7a/libtdjsonjava.so"
LIB64="$ANDROID_DIR/tdlib/libs/arm64-v8a/libtdjsonjava.so"
JAVA_WRAPPER="$ANDROID_DIR/tdlib/java/org/drinkless/tdlib/JsonClient.java"
if [[ ! -s "$LIB32" || ! -s "$LIB64" || ! -s "$JAVA_WRAPPER" ]]; then
  echo "[Burgundy] Compiling TDLib JSONJava for API $ANDROID_API ($ABIS)..."
  CFLAGS="${CFLAGS:+$CFLAGS }-Oz -flto -ffunction-sections -fdata-sections -fomit-frame-pointer" \
  CXXFLAGS="${CXXFLAGS:+$CXXFLAGS }-Oz -flto -ffunction-sections -fdata-sections -fomit-frame-pointer" \
  LDFLAGS="${LDFLAGS:+$LDFLAGS }-flto -Wl,--gc-sections -Wl,--strip-all" \
    ./build-tdlib.sh "$SDK_DIR" "$NDK_VERSION" "third-party/openssl" "c++_static" "JSONJava" "$ANDROID_API" "$ABIS"
fi

# NDK tool binaries may be symlinks. Do not use find -type f here:
# that predicate skips symlinked llvm-strip launchers on some NDK packages.
LLVM_STRIP=""
LLVM_STRIP_ROOT="$SDK_DIR/ndk/$NDK_VERSION/toolchains/llvm/prebuilt"
if [[ -d "$LLVM_STRIP_ROOT" ]]; then
  while IFS= read -r candidate; do
    if [[ -x "$candidate" ]]; then
      LLVM_STRIP="$candidate"
      break
    fi
  done < <(find "$LLVM_STRIP_ROOT" -name llvm-strip -print)
fi
if [[ -z "$LLVM_STRIP" ]]; then
  echo "Could not find an executable NDK llvm-strip binary under: $LLVM_STRIP_ROOT" >&2
  find "$LLVM_STRIP_ROOT" -maxdepth 4 -name 'llvm-strip*' -ls >&2 2>/dev/null || true
  exit 4
fi
"$LLVM_STRIP" --strip-debug "$LIB32"
"$LLVM_STRIP" --strip-debug "$LIB64"

mkdir -p "$OUTPUT_DIR/java/org/drinkless/tdlib" \
         "$OUTPUT_DIR/jniLibs/armeabi-v7a" \
         "$OUTPUT_DIR/jniLibs/arm64-v8a"
cp "$JAVA_WRAPPER" "$OUTPUT_DIR/java/org/drinkless/tdlib/JsonClient.java"
cp "$LIB32" "$OUTPUT_DIR/jniLibs/armeabi-v7a/libtdjsonjava.so"
cp "$LIB64" "$OUTPUT_DIR/jniLibs/arm64-v8a/libtdjsonjava.so"

COMMIT="$(git -C "$TD_REPO" rev-parse HEAD)"
VERSION="$(grep -m1 -E 'TDLib [0-9]+\.[0-9]+' "$TD_REPO/CHANGELOG.md" 2>/dev/null || true)"
printf 'TDLib commit: %s\n%s\nAndroid API: %s\nABIs: %s\nInterface: JSONJava\n' "$COMMIT" "$VERSION" "$ANDROID_API" "$ABIS" > "$OUTPUT_DIR/TDLIB-BUILD-INFO.txt"
echo "[Burgundy] TDLib ready: armeabi-v7a + arm64-v8a"
