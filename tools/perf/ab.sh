#!/bin/bash
# Comparación A/B de dos jars del mod (grupo GRUPO, versión VER; por defecto 1.21 y 1.21.1) en la misma sesión, alternando para que el ruido
# del PC (OneDrive, navegador…) afecte a los dos por igual. Mira sobre todo cos_us, no solo los FPS.
# uso: [GRUPO=1.21.5 VER=1.21.5] bash tools/perf/ab.sh <jar-a> <jar-b> [rondas]   (EXTRA2 = más -D para el bench)
HERE="$(cd "$(dirname "$0")" && pwd)"; ROOT="$(cd "$HERE/../.." && pwd)"
A=$1; B=$2; DEST="$ROOT/assets/snowcosmetics/snow-cosmetics-${GRUPO:-1.21}.jar"
cp "$DEST" "$DEST.ab-backup"
for r in $(seq 1 ${3:-3}); do for j in "$A" "$B"; do
  cp "$j" "$DEST"
  out=$(W=1920 H=1080 EXTRA="-Dsnow.bench.lobby=40 ${EXTRA2:-}" timeout 400 bash "$HERE/bench.sh" ${VER:-1.21.1} on | grep -o "fps_media=[0-9,]*.*cos_us=[0-9,]*")
  echo "$(basename "$j") $out"
done; done
mv "$DEST.ab-backup" "$DEST"
