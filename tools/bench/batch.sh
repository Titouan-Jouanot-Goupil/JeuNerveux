#!/bin/bash
# batch.sh <prefix> real|paper <minutes> <count>: runs pace.sh <prefix>1..N all at once (env passed through), waits
D="$(cd "$(dirname "$0")" && (pwd -W 2>/dev/null || pwd))"; P="$(cd "$D/../.." && (pwd -W 2>/dev/null || pwd))"; S="${BENCH:-$P/build/bench}"
p=$1; mode=$2; min=$3; n=$4
for i in $(seq 1 $n); do "$D/pace.sh" "$p$i" "$mode" "$min" & sleep 2; done
wait
echo "batch $p done"
