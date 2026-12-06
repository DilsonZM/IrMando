#!/usr/bin/env bash
# Instala el APK ya compilado en el teléfono (conserva datos: usa -r).
set -euo pipefail
cd "$(dirname "$0")/.."

ADB="$(command -v adb || echo "$HOME/Android/Sdk/platform-tools/adb")"
APK="app/build/outputs/apk/debug/app-debug.apk"

if [[ ! -f "$APK" ]]; then
  echo "No existe $APK. Ejecuta primero scripts/build.sh" >&2
  exit 1
fi

SERIAL="${ANDROID_SERIAL:-}"
if [[ -z "$SERIAL" ]]; then
  SERIAL="$("$ADB" devices | sed -n 's/^\([^ ]*_adb-tls-connect\._tcp\)[[:space:]]*device$/\1/p' | head -n1)"
fi
if [[ -z "$SERIAL" ]]; then
  SERIAL="$("$ADB" devices | sed -n 's/^\([^ ]*\)[[:space:]]*device$/\1/p' | head -n1)"
fi
if [[ -z "$SERIAL" ]]; then
  echo "No hay ningún dispositivo conectado. Ejecuta scripts/connect.sh" >&2
  exit 1
fi

echo "Instalando en $SERIAL (sin borrar datos)…"
"$ADB" -s "$SERIAL" install -r "$APK"
