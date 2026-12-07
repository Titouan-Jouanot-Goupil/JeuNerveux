#!/bin/bash
# zones.sh [-v] <runs...>: zone progress of every bot (zone 1 -> 5).
#   per bot: minute it reached zones 2..5 and beat bosses 1..4 (level / power then), deaths per zone, paper boss tries
#   summary: median minute to reach each zone, median minutes per zone (enter -> boss -> leave), bots in zone 5 by
#   200 / 220 min, share of status lines per goal in each zone (where the time goes)
D="$(cd "$(dirname "$0")" && (pwd -W 2>/dev/null || pwd))"; P="$(cd "$D/../.." && (pwd -W 2>/dev/null || pwd))"; S="${BENCH:-$P/build/bench}"
verbose=0; [ "$1" = "-v" ] && { verbose=1; shift; }
files=(); for n in "$@"; do files+=("$S/logs/$n.log"); done
gawk -v verbose=$verbose -v tcut=${TCUT:-0} -v D1=${D1:-360} -v D2=${D2:-380} '
function num(s,  m, u){ gsub(",","",s); m=1; u=s; sub(/^[0-9.]+/,"",u); sub(/[A-Za-z]+$/,"",s); if (u=="K") m=1e3; else if (u=="M") m=1e6; else if (u=="B") m=1e9; else if (u=="T") m=1e12; else if (u=="Qa") m=1e15; else if (u=="Qi") m=1e18; else if (u=="Sx") m=1e21; return s*m }
function pw(p){ return p>=1e12 ? sprintf("%.1fT",p/1e12) : p>=1e9 ? sprintf("%.1fB",p/1e9) : p>=1e6 ? sprintf("%.1fM",p/1e6) : sprintf("%.0fK",p/1e3) }
function key(nm){ k=FILENAME "|" nm; if (!(k in seen)) { seen[k]=1; order[++nb]=k; zone[k]=1 }; return k }
function cat(g){
  if (g ~ /^going to its camp/) return "camp"; if (g ~ /^going to the boss/) return "toBoss"; if (g ~ /^fighting [A-Z]/) return "bossFight"
  if (g ~ /^travelling/) return "travel"; if (g ~ /^heading/) return "grounds"; if (g ~ /^hunting/) return "hunt"
  if (g ~ /^(fighting|stepping|gathering|attacking|helping)/) return "fight"; if (g ~ /^resting/) return "rest"
  if (g ~ /^back in/) return "dead"; if (g ~ /^(avoiding|retreating|escaping|fleeing|running)/) return "flee"
  split(g, w, " "); return w[1] }
function med(arr, n,   i, j, tmp, m){ # arr[1..n], -1 = not reached (counted as last)
  for (i=1;i<=n;i++) tmp[i]=(arr[i]<0?1e9:arr[i]); asort(tmp); m=tmp[int((n+1)/2)]
  return m>=1e9 ? ">end" : sprintf("%.0f", m) }
FNR==1 { t=0 }
/^\[AP\] t=/ { split($2,ap,"="); t=ap[2]+0; if (tcut>0 && t>tcut*60) nextfile; if (t>tmax) tmax=t; next }
/^\[BOT\] .* lv [0-9]+, zone [0-9]+, army/ {
  k=key($2); match($0, /lv [0-9]+/); lv[k]=substr($0,RSTART+3,RLENGTH-3)
  match($0, /zone [0-9]+/); z=substr($0,RSTART+5,RLENGTH-5)+0
  match($0, /power [0-9.,]+[A-Za-z]*/); p[k]=num(substr($0,RSTART+6,RLENGTH-6))
  if (z>zone[k]) zone[k]=z; if (!((k,z) in reach)) { reach[k,z]=t; rl[k,z]=lv[k]; rp[k,z]=p[k] }
  g=$0; sub(/.*power [0-9.,]+[A-Za-z]*, /,"",g); c=cat(g); share[z,c]++; tot[z]++; cats[c]=1; next }
/^\[EVENT\] .* reached zone [0-9]+/ { k=key($2); n=$NF+0; if (!((k,n) in reach)) { reach[k,n]=t; rl[k,n]=lv[k]; rp[k,n]=p[k] }; if (n>zone[k]) zone[k]=n; next }
/^\[BOT\] .* defeated the boss of zone [0-9]+/ { k=key($2); match($0, /zone [0-9]+/); n=substr($0,RSTART+5,RLENGTH-5)+0; if (!((k,n) in boss)) { boss[k,n]=t; bl[k,n]=lv[k]; bp[k,n]=p[k] }; next }
/^\[BOT\] .* fights .*\(odds/ { k=key($2); tries[k,zone[k]]++; next }
/^\[BOT\] .* fell to / { k=key($2); deaths[k,zone[k]]++; dead[k]++; next }
END {
  printf "bots=%d  run length %.0f min\n", nb, tmax/60
  for (i=1;i<=nb;i++) { k=order[i]; reach[k,1]=0 }
  if (verbose) for (i=1;i<=nb;i++) { k=order[i]; split(k, kk, "|"); f=kk[1]; sub(/.*\//,"",f); line=sprintf("%-10s %-7s d=%-2d Z1", f, kk[2], dead[k])
    for (z=1;z<=5;z++) {
      if (z>1) line=line ((k,z) in reach ? sprintf(" | Z%d %3.0fm lv%-2s %6s", z, reach[k,z]/60, rl[k,z], pw(rp[k,z])) : sprintf(" | Z%d   -          ", z))
      if (z<5 && (k,z) in boss) line=line sprintf(" B%d %3.0fm", z, boss[k,z]/60)
      if (deaths[k,z]+tries[k,z]>0) line=line sprintf(" (d%d t%d)", deaths[k,z], tries[k,z]) }
    print line }
  print "zone | reached by bots | median min to reach | in zone 5 by " D1 " / " D2 " min"
  for (z=2;z<=5;z++) { n=0; r=0; for (i=1;i<=nb;i++) { k=order[i]; arr[++n]=((k,z) in reach) ? reach[k,z]/60 : -1; if ((k,z) in reach) r++ }
    line=sprintf("  Z%d | %2d/%d | %s", z, r, nb, med(arr, n))
    if (z==5) { a=0; b=0; for (i=1;i<=nb;i++) { k=order[i]; if ((k,5) in reach && reach[k,5] <= D1*60) a++; if ((k,5) in reach && reach[k,5] <= D2*60) b++ }; line=line sprintf(" | %d / %d", a, b) }
    print line }
  print "zone | bots in it | median minutes: enter->boss, boss->leave, total (unfinished = >end) | deaths a bot, boss tries a bot"
  for (z=1;z<=4;z++) { n=0; delete A; delete B; delete C; dd=0; tt=0
    for (i=1;i<=nb;i++) { k=order[i]; if (!((k,z) in reach)) continue; n++; e=reach[k,z]
      A[n]=((k,z) in boss) ? (boss[k,z]-e)/60 : -1
      B[n]=((k,z) in boss && (k,z+1) in reach) ? (reach[k,z+1]-boss[k,z])/60 : -1
      C[n]=((k,z+1) in reach) ? (reach[k,z+1]-e)/60 : -1; dd+=deaths[k,z]; tt+=tries[k,z] }
    if (n) printf "  Z%d | %2d | %s, %s, %s | %.1f, %.1f\n", z, n, med(A,n), med(B,n), med(C,n), dd/n, tt/n }
  print "where the time goes (share of status lines per zone)"
  for (z=1;z<=10;z++) if (tot[z]) { line=sprintf("  Z%d (%4.0f bot-min):", z, tot[z]/2)
    for (c in cats) if (share[z,c]/tot[z] >= 0.02) line=line sprintf(" %s %.0f%%", c, 100*share[z,c]/tot[z]); print line }
}' "${files[@]}"
