# steps.awk [-v zone=1] <logs> (4.20.21): when the bots of a live run pass each step of a zone, in game minutes since
# they entered it (median, share of bots that got there): levels, first win and 3rd win (hero) of each elite and mini
# boss, first boss try, boss beaten. Then live wins / fights of each special ([LUCK] lines + paper fights), and the
# power over the reference at the first boss try. Run: gawk -f tools/bench/steps.awk build/bench/logs/T0{1..16}.log
BEGIN { if (!zone) zone = 1; split("thornback_hare hornet_queen meadow_lynx|thorn_wolf shadow_owl bark_golem", E, "|")
  split("old_badger hive_mother|elder_stag goblin_chief", M, "|"); split("rat_king|alpha_fox", B, "|")
  ids = E[zone] " " M[zone] " " B[zone]; n = split(ids, I, " "); for (i = 1; i <= n; i++) want[I[i]] = 1 }
function mark(k, s, v) { if (!((k, s) in T)) { T[k, s] = v; names[s] = 1 } }
function id(d) { d = tolower(d); gsub(/ /, "_", d); return d == "old_grey_badger" ? "old_badger" : d }
function win(k, i) { W[i]++; c[k, i]++; mark(k, "win " i " #1", now(k)); if (c[k, i] == 3) mark(k, "win " i " #3 (hero)", now(k)) }
function now(k) { return t - (zone == 1 ? 0 : ent[k]) }
FNR == 1 { t = 0 }
/^\[AP\] t=/ { split($2, a, "="); t = a[2] + 0; next }
/^\[EVENT\] .* reached zone [0-9]+/ { k = FILENAME "|" $2; if ($NF + 0 == zone && !(k in ent)) ent[k] = t; if ($NF + 0 == zone + 1) mark(k, "reached next zone", now(k)); next }
/^\[BOT\] .* lv [0-9]+, zone [0-9]+, army/ { k = FILENAME "|" $2; match($0, /zone [0-9]+/); z = substr($0, RSTART + 5, RLENGTH - 5) + 0
  if (z == zone && !(k in ent)) ent[k] = t; if (!(k in ent)) next; if (!(k in bots)) { bots[k] = 1; nb++ }
  match($0, /lv [0-9]+/); l = substr($0, RSTART + 3, RLENGTH - 3) + 0; mark(k, "level " l, now(k)); next }
/^\[LUCK\]/ { k = FILENAME "|" $2; if (!($4 in want) || !(k in ent)) next; out = $NF; sub(/:.*/, "", out)
  if ($10 >= 0.25) { F[$4, out]++ } else { L[$4, out]++ }
  if ($3 == "boss") { mark(k, "boss first fight", now(k)); if (!(k in r1)) { r1[k] = $8; rs += log($8); rn++ } }
  if (out == "win") win(k, $4); next }
/^\[BOT\] .* fights .*\(odds/ { next }
/^\[BOT\] .* defeated the boss of zone/ { k = FILENAME "|" $2; match($0, /zone [0-9]+/); if (substr($0, RSTART + 5, RLENGTH - 5) + 0 == zone) mark(k, "boss beaten", now(k)); next }
/^\[BOT\] .* defeated / { k = FILENAME "|" $2; s = $0; sub(/.* defeated /, "", s); i = id(s); if (i in want && k in ent) { P[i]++; win(k, i) } next }
END { printf "zone %d: %d bots entered\n", zone, nb
  m = 0; for (s in names) { cnt = 0; delete v; for (k in bots) if ((k, s) in T) v[++cnt] = T[k, s] / 60; asort(v); med = cnt * 2 >= nb ? v[int((nb + 1) / 2)] : 9999
    line[++m] = sprintf("%07.1f|  %-34s %3d/%d bots, median of those %4.0f min (first %.0f, last %.0f)", v[int((cnt + 1) / 2)], s, cnt, nb, v[int((cnt + 1) / 2)], v[1], v[cnt]) }
  asort(line); for (i = 1; i <= m; i++) print substr(line[i], 9)
  print "fights at fair odds (0.25+): win / loss / left / other | below | won on paper"
  for (i = 1; i <= n; i++) printf "  %-16s %4d / %4d / %4d / %4d | %4d / %4d | %4d\n", I[i], F[I[i], "win"], F[I[i], "loss"], F[I[i], "left"], F[I[i], "other"], L[I[i], "win"], L[I[i], "loss"], P[I[i]]
  if (rn) printf "first boss fight at x%.2f the reference power (geometric mean)\n", exp(rs / rn) }
