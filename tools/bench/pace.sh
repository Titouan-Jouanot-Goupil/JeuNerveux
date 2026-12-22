#!/bin/bash
# pace.sh <name> real|paper [minutes]   env: SNAP (a snapshot of snap.sh, default "now"), SPEED (6), ZONE (player sent there, 6),
# EXTRA (-D options), BOTS (KIND,HONORABLE,VENGEFUL): one game of 3 rivals from zone 1 with a player nobody can hurt
D="$(cd "$(dirname "$0")" && (pwd -W 2>/dev/null || pwd))"
"$D/play.sh" "${SNAP:-now}" "$1" -Djn.speed=${SPEED:-6} -Djn.autopilot=$((${3:-30}*60+5)) -Djn.autopilot.mode=idle -Djn.autopilot.zone=${ZONE:-6} \
  -Djn.god=true -Djn.botsMode=$2 -Djn.botPersonalities=${BOTS:-KIND,HONORABLE,VENGEFUL} -Djn.botStartZones=1,1,1,1,1 $EXTRA
echo "done $1"
