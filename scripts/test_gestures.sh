#!/usr/bin/env bash
# Pruebas automatizadas de gestos sobre el teléfono físico.
#
# Verifica que los desplazamientos no generen transmisiones accidentales.
# Usa el registro `files/tx_log.txt` (visible con `run-as`), porque este ROM
# tiene `logd` deshabilitado.
set -uo pipefail

ADB="$(command -v adb || echo "$HOME/Android/Sdk/platform-tools/adb")"
PKG="com.dilson.remoteir"
ACTIVITY="$PKG/.MainActivity"

SERIAL="${ANDROID_SERIAL:-}"
if [[ -z "$SERIAL" ]]; then
  SERIAL="$("$ADB" devices | sed -n 's/^\([^ ]*_adb-tls-connect\._tcp\)[[:space:]]*device$/\1/p' | head -n1)"
fi
if [[ -z "$SERIAL" ]]; then
  SERIAL="$("$ADB" devices | sed -n 's/^\([^ ]*\)[[:space:]]*device$/\1/p' | head -n1)"
fi
[[ -z "$SERIAL" ]] && { echo "Sin dispositivo"; exit 1; }

A=("$ADB" -s "$SERIAL")

tx_count() {
  local raw
  raw=$("${A[@]}" shell run-as "$PKG" cat files/tx_log.txt 2>/dev/null | tr -d '\r')
  if [[ -z "$raw" ]]; then echo 0; else printf '%s\n' "$raw" | grep -c .; fi
}

reset_log() {
  "${A[@]}" shell run-as "$PKG" sh -c 'echo -n > files/tx_log.txt' 2>/dev/null
}

restart() {
  "${A[@]}" shell am force-stop "$PKG" >/dev/null 2>&1
  "${A[@]}" shell am start -n "$ACTIVITY" >/dev/null 2>&1
  sleep 4
}

# Vuelve a la primera página (la app recuerda la última usada).
to_first_page() {
  for _ in 1 2 3; do
    "${A[@]}" shell input swipe 120 1300 1000 1300 110 >/dev/null 2>&1
    sleep 0.45
  done
  sleep 0.6
}

pass=0
fail=0
report() {
  local name="$1" expect="$2" got="$3"
  if [[ "$got" == "$expect" ]]; then
    printf 'OK    %-52s esperado=%s obtenido=%s\n' "$name" "$expect" "$got"
    pass=$((pass + 1))
  else
    printf 'FALLO %-52s esperado=%s obtenido=%s\n' "$name" "$expect" "$got"
    fail=$((fail + 1))
  fi
}

echo "Dispositivo: $SERIAL"
restart
reset_log

# --- 1. Deslizamiento vertical sobre botones (10 gestos) ---
before=$(tx_count)
for _ in $(seq 1 10); do
  "${A[@]}" shell input swipe 550 1500 550 700 220 >/dev/null 2>&1
done
sleep 1
report "scroll vertical sobre botones (10)" 0 $(( $(tx_count) - before ))

# --- 2. Deslizamiento horizontal entre páginas (10 gestos) ---
before=$(tx_count)
for _ in $(seq 1 5); do
  "${A[@]}" shell input swipe 1000 1200 120 1200 120 >/dev/null 2>&1
  sleep 0.25
  "${A[@]}" shell input swipe 120 1200 1000 1200 120 >/dev/null 2>&1
  sleep 0.25
done
sleep 1
report "cambio de página (10 deslizamientos)" 0 $(( $(tx_count) - before ))

restart
reset_log

# --- 3. 50 deslizamientos cruzando botones (requisito del informe) ---
before=$(tx_count)
for i in $(seq 1 50); do
  case $((i % 4)) in
    0) "${A[@]}" shell input swipe 300 500 800 1500 140 ;;
    1) "${A[@]}" shell input swipe 800 1500 300 500 140 ;;
    2) "${A[@]}" shell input swipe 200 1900 900 700 160 ;;
    3) "${A[@]}" shell input swipe 900 700 200 1900 160 ;;
  esac
done
sleep 1.5
report "50 deslizamientos cruzando botones" 0 $(( $(tx_count) - before ))

restart
reset_log

# --- 4. Toque simple: exactamente 1 transmisión ---
before=$(tx_count)
"${A[@]}" shell input tap 280 390 >/dev/null 2>&1
sleep 1.2
report "toque simple en Encendido (1)" 1 $(( $(tx_count) - before ))

# --- 5. Toque simple en mute: exactamente 1 ---
before=$(tx_count)
"${A[@]}" shell input tap 870 390 >/dev/null 2>&1
sleep 1.2
report "toque simple en Silencio (1)" 1 $(( $(tx_count) - before ))

# --- 6. Pulsación mantenida de volumen: repetición controlada ---
# Se usa un movimiento de 2 px (muy por debajo del touchSlop) para que el
# gesto sea una pulsación mantenida y no un deslizamiento.
restart
to_first_page
reset_log
before=$(tx_count)
"${A[@]}" shell input swipe 80 830 82 830 1400 >/dev/null 2>&1
sleep 1.5
held=$(( $(tx_count) - before ))
# La inyección de `input` no mantiene la pulsación de forma fiable (el gesto se
# cierra al terminar el comando), así que aquí solo se comprueba que no haya
# transmisiones espurias. La repetición se verifica en la prueba unitaria
# IrTransmissionManagerTest.mantener pulsado repite y soltar detiene.
if [[ $held -le 2 ]]; then
  printf 'OK    %-52s obtenido=%s (sin ráfaga espuria)\n' "mantener VOL+ (inyección ADB)" "$held"
  pass=$((pass + 1))
else
  printf 'FALLO %-52s obtenido=%s\n' "mantener VOL+ (inyección ADB)" "$held"
  fail=$((fail + 1))
fi

# --- 7. Tras soltar, ninguna transmisión adicional ---
sleep 1
after=$(( $(tx_count) - before ))
report "sin transmisiones tras soltar VOL+" "$held" "$after"

echo
echo "--- últimas transmisiones registradas ---"
"${A[@]}" shell run-as "$PKG" cat files/tx_log.txt 2>/dev/null | tail -8
echo
echo "RESULTADO: $pass superadas, $fail fallidas"
[[ $fail -eq 0 ]] || exit 1
