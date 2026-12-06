#!/usr/bin/env bash
# Conexión ADB por depuración inalámbrica (Fedora Linux).
# Uso:
#   ./scripts/connect.sh                 # muestra dispositivos ya conectados
#   ./scripts/connect.sh IP:PUERTO       # conecta a una dirección concreta
#   ./scripts/connect.sh --pair IP:PUERTO CODIGO
set -euo pipefail

SDK_ADB="$HOME/Android/Sdk/platform-tools/adb"
ADB="${ADB:-$SDK_ADB}"
command -v adb >/dev/null 2>&1 && ADB="adb"

"$ADB" start-server >/dev/null 2>&1 || true

case "${1:-}" in
  --pair)
    ADDR="${2:?Falta IP:PUERTO_EMPAREJAMIENTO}"
    CODE="${3:?Falta el código de vinculación}"
    echo "Emparejando con $ADDR …"
    "$ADB" pair "$ADDR" "$CODE"
    ;;
  "")
    echo "== Dispositivos conectados =="
    "$ADB" devices -l
    echo
    echo "== Servicios mDNS descubiertos =="
    "$ADB" mdns services || true
    echo
    echo "Sugerencia: ./scripts/connect.sh IP:PUERTO_CONEXION"
    ;;
  *)
    echo "Conectando con $1 …"
    "$ADB" connect "$1"
    "$ADB" devices -l
    ;;
esac
