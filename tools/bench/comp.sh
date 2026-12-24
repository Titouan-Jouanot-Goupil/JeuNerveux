#!/bin/bash
# comp.sh <label> <runs...>: geometric mean power at 10/15/20/25/30 min and the composite (mean log over 15-30 min)
D="$(cd "$(dirname "$0")" && (pwd -W 2>/dev/null || pwd))"; P="$(cd "$D/../.." && (pwd -W 2>/dev/null || pwd))"; S="${BENCH:-$P/build/bench}"
label=$1; shift
$D/table.sh "$@" | grep "|30m" | gawk -f "$D/numbers.awk" -v l="$label" -e '{
  n++; c=0;
  for(i=1;i<=NF;i++){ if($i ~ /^\|?[0-9]+m$/){m=$i; gsub(/\|/,"",m); v=num($(i+3)); if(v<50)v=50; S[m]+=log(v); if(m=="15m"||m=="20m"||m=="25m"||m=="30m"){c+=log(v)} } }
  C[n]=c/4; tot+=c/4;
} END { mean=tot/n; for(i=1;i<=n;i++) ss+=(C[i]-mean)^2; se=sqrt(ss/(n-1)/n);
  printf "%-6s n=%2d geo 10m=%s 15m=%s 20m=%s 25m=%s 30m=%s | composite=%s (x/%.2f)\n", l, n, pw(exp(S["10m"]/n)), pw(exp(S["15m"]/n)), pw(exp(S["20m"]/n)), pw(exp(S["25m"]/n)), pw(exp(S["30m"]/n)), pw(exp(mean)), exp(se) }'
