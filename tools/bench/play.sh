#!/bin/bash
# play.sh <snapshot> <name> <-D options...>: one game without a window (the tests' Replay), as fast as the rules go, on a
# new save of its own (or env SAVES: a folder copied first). Log: build/bench/logs/<name>.log. Used by the scripts below.
D="$(cd "$(dirname "$0")" && (pwd -W 2>/dev/null || pwd))"; P="$(cd "$D/../.." && (pwd -W 2>/dev/null || pwd))"; S="${BENCH:-$P/build/bench}"
snap=$1; name=$2; shift 2; run="$S/run/$name"; rm -rf "${S:?}/run/$name"; mkdir -p "$run/saves" "$run/home" "$S/logs"
[ -n "$SAVES" ] && cp "$SAVES"/* "$run/saves/"
case "$(uname)" in MINGW*|MSYS*) sep=";";; *) sep=":";; esac
exec "${JAVA_HOME:+$JAVA_HOME/bin/}java" -da -Xmx1500m -XX:ActiveProcessorCount=2 -Djava.awt.headless=true --add-opens java.base/java.lang=ALL-UNNAMED \
  --add-opens java.base/java.util=ALL-UNNAMED -cp "$S/snap/$snap/lib/*$sep$S/snap/$snap/tests" "-Duser.home=$run/home" "-Djn.saves=$run/saves" \
  -Djn.dev=true "$@" com.example.app.Replay > "$S/logs/$name.log" 2>&1
