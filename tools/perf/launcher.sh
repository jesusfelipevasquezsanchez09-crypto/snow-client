#!/bin/bash
# Arranca el launcher de desarrollo con datos aislados y depuración remota (CDP) en el puerto 9223.
# uso: bash tools/perf/launcher.sh [exe]   (por defecto src-tauri/target/debug/snow-client.exe)
# Arranca oculto en la bandeja (SHOW=1 para verlo). Datos de prueba en $SNOW_TEST (por defecto %TEMP%/snowtest): no toca el Snow Client instalado.
HERE="$(cd "$(dirname "$0")" && pwd)"; ROOT="$(cd "$HERE/../.." && pwd)"
T="${SNOW_TEST:-$(cygpath -u "$TEMP")/snowtest}"
timeout 5 node "$HERE/cdp.js" 9223 eval "bolt.call('app:quit')" >/dev/null 2>&1; sleep 2
EXE="${1:-$ROOT/src-tauri/target/debug/snow-client.exe}"
SNOW_GAMEROOT="$(cygpath -w "$T/game-new")" SNOW_USERDATA="$(cygpath -w "$T/ud")" WEBVIEW2_ADDITIONAL_BROWSER_ARGUMENTS="--remote-debugging-port=9223" \
  powershell -NoProfile -Command "Start-Process -FilePath '$(cygpath -w "$EXE")'${SHOW:+ }${SHOW:--ArgumentList '--hidden'}"
for i in $(seq 1 40); do sleep 0.5; curl -s http://127.0.0.1:9223/json >/dev/null 2>&1 && break; done
echo "launcher de prueba listo (CDP 9223, datos en $T)"
