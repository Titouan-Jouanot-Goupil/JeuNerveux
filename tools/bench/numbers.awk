# numbers.awk: the numbers as the game writes them (core/Text: 12.3K, 4.56Qa...), for the other scripts (gawk -f numbers.awk -e ...)
BEGIN { SUFFIXES = split("K M B T Qa Qi Sx Sp Oc No Dc Ud Dd Td Qad Qid Sxd Spd Ocd Nod Vg", SUFFIX, " "); for (i = 1; i <= SUFFIXES; i++) WORTH[SUFFIX[i]] = 1000 ^ i }
function num(s,  u) { gsub(",", "", s); u = s; sub(/^[0-9.]+/, "", u); sub(/[A-Za-z]+$/, "", s); return s * (u in WORTH ? WORTH[u] : 1) }
function pw(p,  i) { for (i = 0; p >= 999.5 && i < SUFFIXES; i++) p /= 1000; return sprintf("%.3g%s", p, i ? SUFFIX[i] : "") }
