#!/usr/bin/env bash
# Compila, instala y abre la aplicación en un solo paso.
set -euo pipefail
DIR="$(dirname "$0")"
"$DIR/build.sh"
"$DIR/install.sh"
"$DIR/run.sh"
echo "Despliegue completado."
