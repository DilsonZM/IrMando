#!/usr/bin/env bash
# Muestra Logcat filtrado por la aplicación.
set -euo pipefail
ADB="$(command -v adb || echo "$HOME/Android/Sdk/platform-tools/adb")"
SERIAL="${ANDROID_SERIAL:-}"
if [[ -z "$SERIAL" ]]; then
  SERIAL="$("$ADB" devices | sed -n 's/^\([^ ]*_adb-tls-connect\._tcp\)[[:space:]]*device$/\1/p' | head -n1)"
fi
if [[ -z "$SERIAL" ]]; then
  SERIAL="$("$ADB" devices | sed -n 's/^\([^ ]*\)[[:space:]]*device$/\1/p' | head -n1)"
fi
"$ADB" -s "$SERIAL" logcat -v time "$@" | grep -E "dilson|remoteir|AndroidRuntime|ConsumerIr|libc" || true
