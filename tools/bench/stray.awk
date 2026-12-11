# stray.awk: bots that stepped into a zone they have not earned (past an open side gate, 4.18.2) and how long they
# stayed there. Run: gawk -f tools/bench/stray.awk build/bench/logs/SG{1..16}.log
# Uses the "[BOT] <name> strays into zone N (earned: zone M)" and "[BOT] <name> is back in zone K after S s astray"
# lines; a bot still astray when its log ends counts as "still astray".
/^\[BOT\] .* strays into zone [0-9]+ \(earned: zone [0-9]+\)/ {
  k = FILENAME "|" $2; out[k] = 1; strays++
  match($0, /strays into zone [0-9]+/); z = substr($0, RSTART + 17, RLENGTH - 17) + 0; into[z]++
  bots[k] = 1; next
}
/^\[BOT\] .* is back in zone [0-9]+ after [0-9]+ s astray/ {
  k = FILENAME "|" $2; out[k] = 0; match($0, /after [0-9]+ s/); s = substr($0, RSTART + 6, RLENGTH - 8) + 0
  n++; dur[n] = s; total += s; if (s > max) { max = s; maxBot = k } ; next
}
END {
  for (k in out) if (out[k]) still++
  nb = 0; for (k in bots) nb++
  asort(dur)
  printf "strays %d (bots %d), back %d, still astray at the end %d\n", strays + 0, nb, n + 0, still + 0
  for (z in into) printf "  into zone %d: %d\n", z, into[z]
  p90 = int(n * 0.9); if (p90 < 1) p90 = 1
  if (n) printf "time astray: median %.0f s, 90%% %.0f s, max %.0f s (%s), total %.0f min\n",
    dur[int((n + 1) / 2)], dur[p90], max, maxBot, total / 60
}
