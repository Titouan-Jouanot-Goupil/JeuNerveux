# dragon.awk: over logs of dragon.sh, per zone: the median minutes between a rival's first defeats of the boss before and of this
# zone's (zone 1: from the start) against the target (env TARGET, 10 numbers), rivals that got there, deaths; dragon times
BEGIN { split(ENVIRON["TARGET"] != "" ? ENVIRON["TARGET"] : "30 55 95 105 120 145 175 205 240 270", T, " ") }
FNR==1 { file++ }
/^\[AP\] t=[0-9]+ fps/ { split($2,a,"="); t=a[2]+0; next }
/^\[BOT\] [A-Za-z]+ \([A-Za-z]+\) lv [0-9]+, zone [0-9]+, army/ { n=file ":" $2; match($0,/zone [0-9]+/); zone[n]=substr($0,RSTART+5,RLENGTH-5)+0; next }
/defeated the boss of zone [0-9]+ \(first time\)/ { n=file ":" $2; match($0,/zone [0-9]+/); z=substr($0,RSTART+5,RLENGTH-5)+0
  k=++cnt[z]; d[z,k]=(t-last[n])/60; last[n]=t; if (z==10) dragon=dragon sprintf(" %.1f", t/3600); next }
/^\[BOT\] [A-Za-z]+ \(.*\) fell to / { n=file ":" $2; dead[zone[n]]++ }
END { printf "zone  target  median (min-max)  rivals  deaths\n"; tot=0
  for (z=1; z<=10; z++) { k=cnt[z]; for (i=1;i<=k;i++) v[i]=d[z,i]; asort(v); m=k ? (k%2 ? v[(k+1)/2] : (v[k/2]+v[k/2+1])/2) : 0; tot+=m
    printf "%4d  %6d  %6.0f (%3.0f-%3.0f)  %6d  %6d\n", z, T[z], m, v[1], v[k], k, dead[z]; delete v }
  printf "sum of medians %.1f h (target 24 h); dragon beaten at (h):%s\n", tot/60, dragon }
