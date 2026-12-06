#!/usr/bin/env bash
# Captura de pantalla del teléfono.
set -euo pipefail
ADB="$(command -v adb || echo "$HOME/Android/Sdk/platform-tools/adb")"
SERIAL="${ANDROID_SERIAL:-}"
if [[ -z "$SERIAL" ]]; then
  SERIAL="$("$ADB" devices | sed -n 's/^\([^ ]*_adb-tls-connect\._tcp\)[[:space:]]*device$/\1/p' | head -n1)"
fi
if [[ -z "$SERIAL" ]]; then
  SERIAL="$("$ADB" devices | sed -n 's/^\([^ ]*\)[[:space:]]*device$/\1/p' | head -n1)"
fi
OUT="${1:-screenshot.png}"
"$ADB" -s "$SERIAL" exec-out screencap -p > "$OUT"
echo "Captura guardada en $OUT"
