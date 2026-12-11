# elitehero.awk <logs> (4.18.1): zone 1 elites: wins (random + spot) and when each bot first has that elite as a hero (from [LUCK] setups)
/^\[AP\] t=/ { split($2, a, "="); t = a[2] + 0; next }
/^\[LUCK\] .* elite / { if ($NF == "win") win[$4]++; else other[$4]++ }
/^\[LUCK\]/ { b = FILENAME "|" $2; n = split($0, p, "|"); for (i = 1; i <= n; i++) if (p[i] ~ /^H:/) { split(p[i], h, ":"); k = b "|" h[2]; if (!(k in first)) { first[k] = t; fh[h[2]] += t; nh[h[2]]++ } } }
END { for (e in win) printf "%-16s live wins %4d other %4d\n", e, win[e], other[e]
      for (e in nh) if (e ~ /thornback_hare|hornet_queen|meadow_lynx|thorn_wolf|bark_golem|shadow_owl/) printf "hero %-16s bots %2d first seen mean %.0f min\n", e, nh[e], fh[e] / nh[e] / 60 }
