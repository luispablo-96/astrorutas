#!/bin/bash
# Render completo (unos 15 min en 4 núcleos). Uso: todo.sh <carpeta>
set -e; cd "$(dirname "$0")"; S=$1; mkdir -p "$S"; python3 mesa.py; python3 tablero.py "$S/tablero.png"
r() { python3 render.py "$S" $1 1 $2 >/dev/null 2>"$S/$1.err"; echo "$1"; }
r base 80; r fondo_z 1; r riel 64; r luces 48
for i in 0 1 2; do r coral$i 56; done; for i in 0 1 2 3 4 5 6 7; do r paletas$i 56; done
for i in 0 1 2 3 4 5 6 7; do r helice$i 48; done; for i in 0 1 2 3 4 5; do r embolo$i 48; done; echo LISTO
