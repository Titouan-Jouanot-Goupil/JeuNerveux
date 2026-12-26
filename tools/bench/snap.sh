#!/bin/bash
# snap.sh <name>: builds the working tree, from a copy (never the project's build/classes: a game may run from it), into
# build/bench/snap/<name>: lib/ (the game and its libraries) and tests/ (the rules' tests, with Replay, the game without
# a window). The other scripts run a snapshot, so the project can change while they play. Without the hand tuning (tuning.csv).
D="$(cd "$(dirname "$0")" && (pwd -W 2>/dev/null || pwd))"; P="$(cd "$D/../.." && (pwd -W 2>/dev/null || pwd))"; S="${BENCH:-$P/build/bench}"
name=${1:?snap.sh <name>}; X="$S/src"; cd "$P" && mkdir -p "$X" "$S/snap" || exit 1
for m in . core art gdx desktop-gdx editors; do mkdir -p "$X/$m"; rm -rf "${X:?}/$m/src"; cp -r "$m/src" "$m/build.gradle" "$X/$m/"; done
cp -r editors/configs "$X/editors/"; cp -r gradle gradlew gradlew.bat settings.gradle LICENSE "$X/"; rm -f "$X/src/main/resources/tuning.csv"
(cd "$X" && ./gradlew -q :desktop-gdx:installDist :core:testClasses) || exit 1
rm -rf "${S:?}/snap/$name"; mkdir -p "$S/snap/$name"
cp -r "$X/desktop-gdx/build/install/desktop-gdx/lib" "$S/snap/$name/lib"; cp -r "$X/core/build/classes/java/test" "$S/snap/$name/tests"
echo "snapshot $name: $(ls "$S/snap/$name/lib" | wc -l) jars"
