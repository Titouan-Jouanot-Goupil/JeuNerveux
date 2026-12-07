#!/bin/bash
# luckrun.sh <prefix> <minutes> [fairOdds]: the luck test (4.16.0): 16 live runs of 3 bots from zone 1 (env STARTS
# for other start zones, e.g. 1,2,3), taking special fights from these odds up (default 0.1), all at once. Env
# DARE=<lo>,<hi> instead gives each bot its own daring (it fights from that share of BalanceSim's reference power up)
# so the fights spread over every strength. Env MORE=<-D options> adds options (e.g. -Duser.home=<folder> for an own
# world cache). Then BalanceSim luckcal on the logs (or luck.sh <prefix>1..16).
D="$(cd "$(dirname "$0")" && (pwd -W 2>/dev/null || pwd))"
p=$1; min=$2; odds=${3:-0.1}
for i in $(seq 1 16); do
  ZONE=10 EXTRA="-Djn.fairOdds=$odds ${DARE:+-Djn.luckDare=$DARE} -Djn.botStartZones=${STARTS:-1,1,1} ${MORE:-}" "$D/pace.sh" "$p$i" real "$min" & sleep 2
done
wait
echo "luck run $p done"
