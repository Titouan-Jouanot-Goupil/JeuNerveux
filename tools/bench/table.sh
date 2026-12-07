#!/bin/bash
# table.sh <name>...: each bot's level and power every 5 game minutes ([BOT] status lines every 30 s), deaths
D="$(cd "$(dirname "$0")" && (pwd -W 2>/dev/null || pwd))"; P="$(cd "$D/../.." && (pwd -W 2>/dev/null || pwd))"; S="${BENCH:-$P/build/bench}"
for name in "$@"; do
echo "== $name"
awk '
function num(s,  m){ gsub(",","",s); m=1; if (s ~ /K$/) {m=1e3; sub(/K$/,"",s)} else if (s ~ /M$/) {m=1e6; sub(/M$/,"",s)}; return s*m }
/^\[AP\] t=/ { split($2,a,"="); t=a[2]+0; next }
/^\[BOT\] .* lv [0-9]+, zone .* tamed=/ {
  nm=$2; if (!(nm in seen)) { seen[nm]=1; order[++n]=nm }
  match($0, /lv [0-9]+/); lv=substr($0,RSTART+3,RLENGTH-3)
  match($0, /power [0-9.,KM]+/); p=num(substr($0,RSTART+6,RLENGTH-6))
  match($0, /army [0-9]+\/[0-9]+/); ar=substr($0,RSTART+5,RLENGTH-5)
  match($0, /tamed=[0-9]+ lost=[0-9]+/); tl[nm]=substr($0,RSTART,RLENGTH)
  k=int(t/300); cell[nm,k]=sprintf("%2dm lv%s a%s %.1fK", (k+1)*5, lv, ar, p/1000); if (k>maxk) maxk=k; next }
/^\[BOT\] .* fell to / { d[$2]++; by=$0; sub(/.* fell to /,"",by); dl[$2]=dl[$2] by "," ; next }
/defeated the boss|fights Rat King|fights Old Badger|fights Hive Mother/ { print "   t=" t " " $0 }
END { for (i=1;i<=n;i++) { nm=order[i]; line=sprintf("%-7s d=%-2d", nm, d[nm]+0);
        for (k=0;k<=maxk;k++) if ((nm,k) in cell) line=line " |" cell[nm,k]; print line; print "        " tl[nm] " deaths: " dl[nm] } }
' "$S/logs/$name.log"
done
