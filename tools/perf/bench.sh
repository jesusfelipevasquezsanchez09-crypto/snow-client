#!/bin/bash
# Lanza el benchmark del mod (mods/Bench.java, grupos 1.21 a 1.21.11) desde el launcher de prueba y espera el resultado.
# uso: bash tools/perf/bench.sh <versión> <on|off engine> [hud on|off] [hudhz]
# Variables: W/H (ventana), EXTRA (más -D, p. ej. "-Dsnow.bench.lobby=40"), JFR (ruta .jfr con barras /), PERF (high).
# El resultado se añade a <instancia>/config/snow-bench.txt: fps_media, min, p10, max y cos_us (µs de cosméticos por fotograma).
HERE="$(cd "$(dirname "$0")" && pwd)"
T="${SNOW_TEST:-$(cygpath -u "$TEMP")/snowtest}"
VER=$1; ENG=$2
OUT="$T/game-new/instances/fabric-$VER/config/snow-bench.txt"
before=$(cat "$OUT" 2>/dev/null | wc -l)
# Solo 1.21.1 sabe crear el mundo del benchmark: las demás versiones usan una copia de ese.
SAVE="$T/game-new/instances/fabric-$VER/saves/New World"
[ -d "$SAVE" ] || [ ! -d "$T/game-new/instances/fabric-1.21.1/saves/New World" ] || { mkdir -p "$(dirname "$SAVE")"; cp -r "$T/game-new/instances/fabric-1.21.1/saves/New World" "$SAVE"; }
# El juego se abre fuera de la pantalla y sin foco (SHOW=1 para verlo): sin pausa al perder el foco
# y sin el límite de Dynamic FPS para ventanas sin foco u ocultas, si no los números no valen.
I="$T/game-new/instances/fabric-$VER"
[ -f "$I/options.txt" ] && sed -i 's/^pauseOnLostFocus:true/pauseOnLostFocus:false/' "$I/options.txt"
[ -f "$I/config/dynamic_fps.json" ] && sed -i -E 's/"frame_rate_target": -?[0-9]+/"frame_rate_target": -1/' "$I/config/dynamic_fps.json"
if [ -z "$SHOW" ]; then powershell -NoProfile -File "$(cygpath -w "$HERE/offscreen.ps1")" 480 & OFF=$!; fi
curl -s -m 3 http://127.0.0.1:9223/json >/dev/null 2>&1 || { bash "$HERE/launcher.sh" >/dev/null; sleep 3; }
node "$HERE/cdp.js" 9223 eval "bolt.call('play',{version:'$VER',loader:'fabric',ram:4096,perf:'${PERF:-high}',w:'${W:-}',h:'${H:-}',jvm:'${JFR:+-XX:StartFlightRecording=delay=25s,duration=20s,settings=profile,filename=$JFR }-Dsnow.bench=1 -Dsnow.bench.engine=$ENG -Dsnow.bench.hud=${3:-on} -Dsnow.bench.hudhz=${4:-0} -Dsnow.perflog=true ${EXTRA:-}'}).then(()=>'lanzado',e=>'ERR '+e.message)"
for i in $(seq 1 80); do
  sleep 5
  now=$(cat "$OUT" 2>/dev/null | wc -l)
  [ "$now" -gt "$before" ] && break
done
sleep 5
[ -n "$OFF" ] && kill $OFF 2>/dev/null
[ "$(cat "$OUT" 2>/dev/null | wc -l)" -gt "$before" ] && tail -1 "$OUT" || echo "sin resultado"
