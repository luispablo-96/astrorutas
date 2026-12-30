#!/bin/bash
# Render completo (unos 30 min en 4 núcleos). Uso: todo.sh <carpeta>
set -e; cd "$(dirname "$0")"; S=$1; mkdir -p "$S"; python3 mesa.py
[ -f "$S/lamina.png" ] || python3 lamina.py "$S/lamina.png" 40 64 >/dev/null 2>"$S/lamina.err"      # lo ya hecho se conserva; para rehacerlo, bórralo
python3 tablero.py "$S/lamina.png" "$S/tablero.png"; echo tablero
[ -f "$S/cartel.png" ] || python3 cartel.py "$S/cartel.png" 1536 96 >/dev/null 2>"$S/cartel.err"; echo cartel
r() { python3 render.py "$S" $1 1 $2 >/dev/null 2>"$S/$1.err"; echo "$1"; }
r base 80; r fondo_z 1; r riel 64; r luces 32
for i in 0 1 2; do r coral$i 56; done; for i in 0 1 2 3 4 5 6 7; do r paletas$i 56; done
for i in 0 1 2 3 4 5 6 7; do r helice$i 40; done; for i in 0 1 2 3 4 5; do r embolo$i 40; done; echo LISTO
