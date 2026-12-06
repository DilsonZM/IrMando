#!/usr/bin/env bash
# Inicia la aplicación en el teléfono conectado.
set -euo pipefail
cd "$(dirname "$0")/.."

ADB="$(command -v adb || echo "$HOME/Android/Sdk/platform-tools/adb")"
SERIAL="${ANDROID_SERIAL:-}"
if [[ -z "$SERIAL" ]]; then
  SERIAL="$("$ADB" devices | sed -n 's/^\([^ ]*_adb-tls-connect\._tcp\)[[:space:]]*device$/\1/p' | head -n1)"
fi
if [[ -z "$SERIAL" ]]; then
  SERIAL="$("$ADB" devices | sed -n 's/^\([^ ]*\)[[:space:]]*device$/\1/p' | head -n1)"
fi
if [[ -z "$SERIAL" ]]; then
  echo "No hay ningún dispositivo conectado." >&2
  exit 1
fi

"$ADB" -s "$SERIAL" shell am start -n com.dilson.remoteir/.MainActivity
