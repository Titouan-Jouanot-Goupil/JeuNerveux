# stuck.awk [-v min=6] <logs>: stuck episodes of bots, by goal: runs of [ROAD] "takes a path" lines for the same bot
# and goal at most 40 s apart (each line = 10 s standing within 6 tiles). Episodes of min+ spells (default 6, about a
# minute or more) are the bad ones. Spot elites (4.18.1): a bot gives up a spot after 6 spells ("blocked" lines).
BEGIN { if (!min) min = 6 }
/^\[ROAD\].*blocked on the way to/ { blocked++; next }
/^\[ROAD\].*takes a path/ {
  t = substr($3, 3) + 0; g = $0; sub(/.*\(/, "", g); sub(/\).*/, "", g); sub(/ grounds/, "", g); k = FILENAME "|" $2 "|" g
  if (k in lt && t - lt[k] <= 40) len[k]++; else { done(k); len[k] = 1; gg[k] = g }
  lt[k] = t }
function done(k) { if (len[k] >= min) { E[gg[k]]++; S[gg[k]] += len[k] } }
END { for (k in len) done(k)
  printf "episodes of %d+ stuck spells by goal (episodes, spells; 1 spell = 10 s):\n", min
  PROCINFO["sorted_in"] = "@val_num_desc"; for (g in S) printf "  %-34s %4d %5d\n", g, E[g], S[g]
  printf "spot elites given up (blocked): %d\n", blocked }
