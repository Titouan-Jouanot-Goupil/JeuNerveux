#!/bin/bash
# dragon.sh <snapshot> <minutes> <seeds...>: whole games of live rivals from zone 1 until all of them beat the dragon, one game a
# seed at once, or <minutes> of your time (about 25 for 6 games on 16 threads). Then, over the logs, minutes a zone against the
# 24-hour target (dragon.awk; DIFF-01). Logs: build/bench/logs/dragon-<snapshot>-<seed>.log, or dragon-<snapshot>-<BOTS>-<seed>.log
# env BOTS: who plays. Without it KIND,HONORABLE,VENGEFUL, who ally; BOTS=HONORABLE is a rival alone. A tuning needs both.
D="$(cd "$(dirname "$0")" && (pwd -W 2>/dev/null || pwd))"; P="$(cd "$D/../.." && (pwd -W 2>/dev/null || pwd))"; S="${BENCH:-$P/build/bench}"
team=KIND,HONORABLE,VENGEFUL; who=${BOTS:-$team}; commas=${who//[^,]/}; all=$((${#commas} + 1))
snap=$1; name=$snap; [ "$who" = "$team" ] || name=$snap-${who//,/+}
end=$(($(date +%s) + $2 * 60)); shift 2; declare -A pid; logs=()
for s in "$@"; do logs+=("$S/logs/dragon-$name-$s.log")
  "$D/play.sh" "$snap" "dragon-$name-$s" -Djn.speed=64 -Djn.seed=$s -Djn.autopilot=3600000 -Djn.autopilot.mode=idle -Djn.autopilot.zone=10 -Djn.god=true \
    -Djn.botsMode=real -Djn.botPersonalities=$who -Djn.botStartZones=1,1,1,1,1 & pid[$s]=$!
done
while [ ${#pid[@]} -gt 0 ]; do sleep 5
  for s in "${!pid[@]}"; do f="$S/logs/dragon-$name-$s.log"; n=$(grep "defeated the boss of zone 10 (first time)" "$f" | awk '{print $2}' | sort -u | wc -l)
    kill -0 ${pid[$s]} 2>/dev/null && [ $n -lt $all ] && [ $(date +%s) -lt $end ] && continue
    kill ${pid[$s]} 2>/dev/null; echo "seed $s: $n of $all beat the dragon, $(grep -c Exception "$f") exceptions"; unset "pid[$s]"
  done; done
gawk -f "$D/dragon.awk" "${logs[@]}"
