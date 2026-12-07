#!/bin/bash
# bench.sh <runs...>: zone-2 bench summary: deaths a bot, median final level, zone-2 boss beaten, zone 3 reached, top killers
D="$(cd "$(dirname "$0")" && (pwd -W 2>/dev/null || pwd))"; P="$(cd "$D/../.." && (pwd -W 2>/dev/null || pwd))"; S="${BENCH:-$P/build/bench}"
files=(); for n in "$@"; do files+=("$S/logs/$n.log"); done
gawk '
FNR==1 { t=0 }
/^\[AP\] t=/ { split($2,ap,"="); t=ap[2]+0; if (t>tmax) tmax=t; next }
/^\[BOT\] .* lv [0-9]+, zone [0-9]+, army/ { k=FILENAME "|" $2; seen[k]=1; match($0,/lv [0-9]+/); lv[k]=substr($0,RSTART+3,RLENGTH-3)+0; if (lv[k]>mx[k]) mx[k]=lv[k]; next }
/^\[BOT\] .* defeated the boss of zone 2/ { k=FILENAME "|" $2; if (!(k in boss)) boss[k]=t; next }
/reached zone 3/ { k=FILENAME "|" $2; if (!(k in z3)) z3[k]=t; next }
/^\[BOT\] .* fell to / { k=FILENAME "|" $2; d[k]++; kl=$0; sub(/.*fell to /,"",kl); sub(/ \(.*/,"",kl); killer[kl]++; next }
END { n=0; for (k in seen) { n++; dd+=d[k]; L[n]=mx[k]; if (k in boss) nb++; if (k in z3) nz++ }
  asort(L); printf "bots=%d run %.0f min | deaths a bot %.1f | max level median %d (min %d, max %d) | boss 2 beaten %d | zone 3 %d\n", n, tmax/60, dd/n, L[int((n+1)/2)], L[1], L[n], nb, nz
  printf "killers:"; PROCINFO["sorted_in"]="@val_num_desc"; c=0; for (x in killer) { if (c++<6) printf " %s %d,", x, killer[x] }; print "" }' "${files[@]}"
