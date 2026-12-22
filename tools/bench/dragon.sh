#!/bin/bash
# dragon.sh <snapshot> <minutes> <seeds...>: whole games of 3 live rivals from zone 1 until all 3 beat the dragon, one game a
# seed at once, or <minutes> of your time (about 25 for 6 games on 16 threads). Then, over the logs, minutes a zone against the
# 24-hour target (dragon.awk; DIFF-01). Logs: build/bench/logs/dragon-<snapshot>-<seed>.log
D="$(cd "$(dirname "$0")" && (pwd -W 2>/dev/null || pwd))"; P="$(cd "$D/../.." && (pwd -W 2>/dev/null || pwd))"; S="${BENCH:-$P/build/bench}"
snap=$1; end=$(($(date +%s) + $2 * 60)); shift 2; declare -A pid; logs=()
for s in "$@"; do logs+=("$S/logs/dragon-$snap-$s.log")
  "$D/play.sh" "$snap" "dragon-$snap-$s" -Djn.speed=64 -Djn.seed=$s -Djn.autopilot=3600000 -Djn.autopilot.mode=idle -Djn.autopilot.zone=10 -Djn.god=true \
    -Djn.botsMode=real -Djn.botPersonalities=KIND,HONORABLE,VENGEFUL -Djn.botStartZones=1,1,1,1,1 & pid[$s]=$!
done
while [ ${#pid[@]} -gt 0 ]; do sleep 5
  for s in "${!pid[@]}"; do f="$S/logs/dragon-$snap-$s.log"; n=$(grep "defeated the boss of zone 10 (first time)" "$f" | awk '{print $2}' | sort -u | wc -l)
    kill -0 ${pid[$s]} 2>/dev/null && [ $n -lt 3 ] && [ $(date +%s) -lt $end ] && continue
    kill ${pid[$s]} 2>/dev/null; echo "seed $s: $n of 3 beat the dragon, $(grep -c Exception "$f") exceptions"; unset "pid[$s]"
  done; done
gawk -f "$D/dragon.awk" "${logs[@]}"
