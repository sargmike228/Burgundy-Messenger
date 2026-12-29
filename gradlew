#!/usr/bin/env bash
set -euo pipefail
VERSION="8.9"
BASE="${GRADLE_USER_HOME:-$HOME/.gradle}/burgundy-dist"
HOME_DIR="$BASE/gradle-$VERSION"
BIN="$HOME_DIR/bin/gradle"
if [[ ! -x "$BIN" ]]; then
  mkdir -p "$BASE"
  ARCHIVE="$BASE/gradle-$VERSION-bin.zip"
  URL="https://services.gradle.org/distributions/gradle-$VERSION-bin.zip"
  echo "Downloading Gradle $VERSION..."
  if command -v curl >/dev/null 2>&1; then curl -fL "$URL" -o "$ARCHIVE";
  elif command -v wget >/dev/null 2>&1; then wget -O "$ARCHIVE" "$URL";
  else echo "Install curl or wget and unzip first." >&2; exit 2; fi
  command -v unzip >/dev/null 2>&1 || { echo "unzip is required." >&2; exit 2; }
  unzip -q -o "$ARCHIVE" -d "$BASE"
  rm -f "$ARCHIVE"
fi
exec "$BIN" "$@"
