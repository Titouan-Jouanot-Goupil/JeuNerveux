#!/bin/bash
# player.sh <snapshot> <minutes> <difficulty> <seeds...>: whole games played by the autopilot's "play" mode (the rivals' brain on the player's
# shaman) with 3 live rivals, on EASY, NORMAL, HARD or ABOMINATION, one game a seed at once, until he beats the dragon or <minutes> of
# your time. Then the minutes at which he beat each boss, and his deaths. Before it: CLASS=WARRIOR or HUNTER, his class (none without);
# LAST=1 ends each game at the boss of that zone, counted from 0 (9 without). Logs: build/bench/logs/player<class>-<snapshot>-<difficulty>-<seed>.log
D="$(cd "$(dirname "$0")" && (pwd -W 2>/dev/null || pwd))"; P="$(cd "$D/../.." && (pwd -W 2>/dev/null || pwd))"; S="${BENCH:-$P/build/bench}"
snap=$1; end=$(($(date +%s) + $2 * 60)); level=$3; shift 3; declare -A pid; last=${LAST:-9}
for s in "$@"; do
  "$D/play.sh" "$snap" "player$CLASS-$snap-$level-$s" -Djn.speed=64 -Djn.seed=$s -Djn.autopilot=3600000 -Djn.autopilot.mode=play -Djn.difficulty=$level \
    -Djn.botsMode=real -Djn.botPersonalities=KIND,HONORABLE,VENGEFUL -Djn.botStartZones=1,1,1,1,1 -Djn.class=$CLASS & pid[$s]=$!
done
while [ ${#pid[@]} -gt 0 ]; do sleep 5
  for s in "${!pid[@]}"; do f="$S/logs/player$CLASS-$snap-$level-$s.log"
    kill -0 ${pid[$s]} 2>/dev/null && ! grep -q "^\[BOSS\] zone $last: .*first time" "$f" && [ $(date +%s) -lt $end ] && continue
    kill ${pid[$s]} 2>/dev/null; unset "pid[$s]"
    gawk -v who="$level $CLASS seed $s" '/^\[AP\] t=[0-9]+ fps/ { split($2, a, "="); t = a[2] / 60 } /^\[AP\] Player fell/ { fell++ } /Exception/ { wrong++ }
      /^\[BOSS\] zone [0-9]+: .*first time/ { at = at sprintf(" %.0f", t) }
      END { printf "%s: bosses at (min)%s; %d deaths, played to %.0f, %d exceptions\n", who, at, fell, t, wrong }' "$f"
  done; done
