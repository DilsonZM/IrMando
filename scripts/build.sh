#!/usr/bin/env bash
# Compila el APK de depuración.
set -euo pipefail
cd "$(dirname "$0")/.."

export JAVA_HOME="${JAVA_HOME:-$HOME/.jdks/jdk-17.0.21+9}"
echo "JAVA_HOME=$JAVA_HOME"

./gradlew assembleDebug --console=plain "$@"
echo
echo "APK: app/build/outputs/apk/debug/app-debug.apk"
ls -lh app/build/outputs/apk/debug/app-debug.apk
