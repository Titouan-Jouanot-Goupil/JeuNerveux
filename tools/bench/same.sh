#!/bin/bash
# same.sh <snapshot a> <snapshot b>: six seeded games on each (zones 1, 4, 7 and 10, another seed, 15 minutes at x64), then
# whether every checksum of the world ([SIM]) is the same: a change that must not touch the rules. About 40 seconds.
D="$(cd "$(dirname "$0")" && (pwd -W 2>/dev/null || pwd))"; P="$(cd "$D/../.." && (pwd -W 2>/dev/null || pwd))"; S="${BENCH:-$P/build/bench}"
game() { "$D/play.sh" "$1" "same-$1-$2" -Djn.seed=$3 -Djn.autopilot=$5 -Djn.autopilot.zone=$4 -Djn.autopilot.mode=idle -Djn.god=true -Djn.botsMode=real \
  -Djn.botPersonalities=KIND,HONORABLE,VENGEFUL -Djn.botStartZones=1,1,1,1,1 $6; }
bad=0
for s in "$1" "$2"; do for g in "z1 1 1 90" "z4 1 4 90" "z7 1 7 90" "z10 1 10 90" "s2 2 4 90" "fast 3 5 900 -Djn.speed=64"; do game $s $g & done; wait; done
for g in z1 z4 z7 z10 s2 fast; do
  a=$(grep "^\[SIM\]" "$S/logs/same-$1-$g.log"); b=$(grep "^\[SIM\]" "$S/logs/same-$2-$g.log"); e=$(grep -c Exception "$S/logs/same-$2-$g.log")
  if [ -n "$a" ] && [ "$a" = "$b" ] && [ "$e" = 0 ]; then echo "$g: same ($(echo "$b" | wc -l) checksums)"; else echo "$g: DIFFERENT, $e exceptions in $2"; bad=1; fi
done; exit $bad
