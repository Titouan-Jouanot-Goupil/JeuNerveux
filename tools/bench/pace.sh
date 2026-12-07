#!/bin/bash
# pace.sh <name> real|paper [minutes]   env: SPEED (6), ZONE (player sent there, 6), EXTRA (-D flags), BOTS (KIND,HONORABLE,VENGEFUL)
# Snapshots build/classes so the project can be rebuilt while runs go on.
name=$1; mode=$2; min=${3:-30}; speed=${SPEED:-6}
D="$(cd "$(dirname "$0")" && (pwd -W 2>/dev/null || pwd))"; P="$(cd "$D/../.." && (pwd -W 2>/dev/null || pwd))"; S="${BENCH:-$P/build/bench}"
snap="$S/snap/$name"; rm -rf "$snap"; mkdir -p "$snap"
if [ -n "$SNAP" ]; then cp -r "$S/snap/$SNAP/classes" "$snap/classes"; cp -r "$S/snap/$SNAP/res" "$snap/res"; else cp -r "$P/build/classes/java/main" "$snap/classes"; cp -r "$P/build/resources/main" "$snap/res"; fi
saves="$S/saves/$name"; rm -rf "$saves"; mkdir -p "$saves" "$S/logs"
JAVA="${JAVA_HOME:-C:/Program Files/JetBrains/IntelliJ IDEA 2025.3/jbr}/bin/java"
"$JAVA" -da -cp "$snap/classes;$snap/res" -Djn.dev=true -Djn.speed=$speed -Djn.autopilot=$((min*60+5)) \
  -Djn.autopilot.mode=idle -Djn.autopilot.zone=${ZONE:-6} -Djn.god=true -Djn.botsMode=$mode \
  -Djn.botPersonalities=${BOTS:-KIND,HONORABLE,VENGEFUL} -Djn.botStartZones=1,1,1,1,1 -Djn.saves="$saves" $EXTRA \
  com.example.app.Main > "$S/logs/$name.log" 2>&1
echo "done $name"
