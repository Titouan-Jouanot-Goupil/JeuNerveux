#!/bin/bash
# samelong.sh <snapshot> <minutes> <logs of dragon.sh...>: plays the same whole games (the seed is in the log's name) for that
# many minutes of your time and says whether every checksum of the world so far is the one in the log: hours of game, every
# goal of the rivals (camps, bosses, elites, flocks...). For a change that must not touch the rules.
D="$(cd "$(dirname "$0")" && (pwd -W 2>/dev/null || pwd))"; P="$(cd "$D/../.." && (pwd -W 2>/dev/null || pwd))"; S="${BENCH:-$P/build/bench}"
snap=$1; min=$2; shift 2; pids=()
"${JAVA_HOME:+$JAVA_HOME/bin/}java" -version > /dev/null 2>&1 || { echo "no java: set JAVA_HOME"; exit 2; }
name() { b=$(basename "$1" .log); echo "again-$snap-${b##*-}"; }
for f in "$@"; do s=$(basename "$f" .log); s=${s##*-}
  "$D/play.sh" "$snap" "$(name "$f")" -Djn.speed=64 -Djn.seed=$s -Djn.autopilot=3600000 -Djn.autopilot.mode=idle -Djn.autopilot.zone=10 -Djn.god=true \
    -Djn.botsMode=real -Djn.botPersonalities=KIND,HONORABLE,VENGEFUL -Djn.botStartZones=1,1,1,1,1 & pids+=($!)
done
sleep $((min * 60)); kill "${pids[@]}" 2>/dev/null; wait; bad=0
for f in "$@"; do l="$S/logs/$(name "$f").log"; n=$(grep -c "^\[SIM\]" "$l"); n=$((n > 0 ? n - 1 : 0))      # the last line may be cut
  r=$(grep -c "^\[SIM\]" "$f"); [ $n -ge $r ] && n=$((r > 0 ? r - 1 : 0))      # played further than the log goes
  if [ $n -gt 0 ] && cmp -s <(grep "^\[SIM\]" "$f" | head -$n) <(grep "^\[SIM\]" "$l" | head -$n) && ! grep -q Exception "$l"; then
    echo "$(basename "$l"): same, $(grep "^\[SIM\]" "$l" | head -$n | tail -1 | grep -o 't=[0-9]*') s of game"
  else echo "$(basename "$l"): DIFFERENT from $(diff <(grep "^\[SIM\]" "$f" | head -$n) <(grep "^\[SIM\]" "$l" | head -$n) | grep -m1 -o 't=[0-9]*'), $(grep -c Exception "$l") exceptions"; bad=1; fi
done; exit $bad
