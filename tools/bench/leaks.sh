#!/bin/bash
# leaks.sh <runs...>: bots that reached a zone without beating the boss of the zone before (side gate leaks, seen in
# 4.18.0: a bot fleeing the zone 1 mini boss ran through its open side gate into zone 3). Uses zones.sh -v lines.
# Since 4.18.2 a bot past a side gate keeps its earned zone in the logs, so this counts 0: use stray.awk for that.
D="$(cd "$(dirname "$0")" && (pwd -W 2>/dev/null || pwd))"
"$D/zones.sh" -v "$@" 2>&1 | gawk '/^[^ ]+\.log/ {
  n = split($0, seg, "|"); prevBoss = 1; leak = ""
  for (i = 1; i <= n; i++) { if (match(seg[i], /Z[0-9]+/)) { z = substr(seg[i], RSTART + 1, RLENGTH - 1) + 0
      reached = seg[i] ~ /[0-9]+m/; if (reached && !prevBoss && z > 1) leak = leak " Z" z; prevBoss = seg[i] ~ /B1/ } }
  bots++; if (leak != "") { leaks++; print "  " $1, $2, "in" leak } }
  END { printf "bots %d, in a zone without the boss before beaten: %d\n", bots, leaks + 0 }'
