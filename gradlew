#!/usr/bin/env sh
set -e
APP_HOME=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
GRADLE_VERSION=8.9
GRADLE_DIR="$APP_HOME/.gradle-download/gradle-$GRADLE_VERSION"
if [ ! -x "$GRADLE_DIR/bin/gradle" ]; then
  mkdir -p "$APP_HOME/.gradle-download"
  curl -L --fail --silent --show-error "https://services.gradle.org/distributions/gradle-$GRADLE_VERSION-bin.zip" -o "$APP_HOME/.gradle-download/gradle.zip"
  unzip -q -o "$APP_HOME/.gradle-download/gradle.zip" -d "$APP_HOME/.gradle-download"
fi
exec "$GRADLE_DIR/bin/gradle" "$@"
