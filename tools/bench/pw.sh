#!/bin/bash
# pw.sh <runs...>: geo mean and median of each bot's power at its last status line (env TCUT: stop at that minute)
D="$(cd "$(dirname "$0")" && (pwd -W 2>/dev/null || pwd))"; P="$(cd "$D/../.." && (pwd -W 2>/dev/null || pwd))"; S="${BENCH:-$P/build/bench}"
files=(); for n in "$@"; do files+=("$S/logs/$n.log"); done
gawk -v tcut=${TCUT:-0} '
function num(s, m,u){ gsub(",","",s); m=1; u=s; sub(/^[0-9.]+/,"",u); sub(/[A-Za-z]+$/,"",s); if(u=="K")m=1e3; else if(u=="M")m=1e6; else if(u=="B")m=1e9; else if(u=="T")m=1e12; else if(u=="Qa")m=1e15; else if(u=="Qi")m=1e18; else if(u=="Sx")m=1e21; return s*m }
function pw(p){ return p>=1e18 ? sprintf("%.3gQi",p/1e18) : p>=1e15 ? sprintf("%.3gQa",p/1e15) : p>=1e12 ? sprintf("%.3gT",p/1e12) : p>=1e9 ? sprintf("%.3gB",p/1e9) : p>=1e6 ? sprintf("%.3gM",p/1e6) : sprintf("%.3gK",p/1e3) }
FNR==1 { t=0 }
/^\[AP\] t=/ { split($2,ap,"="); t=ap[2]+0; if (tcut>0 && t>tcut*60) nextfile; next }
/^\[BOT\] .* lv [0-9]+, zone [0-9]+, army/ { k=FILENAME "|" $2; match($0,/power [0-9.,]+[A-Za-z]*/); p[k]=num(substr($0,RSTART+6,RLENGTH-6)) }
END { n=0; for (k in p) { n++; a[n]=p[k]; s+=log(p[k]) } asort(a); printf "bots %d  geo %s  median %s  min %s  max %s\n", n, pw(exp(s/n)), pw(a[int((n+1)/2)]), pw(a[1]), pw(a[n]) }' "${files[@]}"
