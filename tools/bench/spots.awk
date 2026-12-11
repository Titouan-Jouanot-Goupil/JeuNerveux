# spots.awk <logs> (4.18.1): elite spot activity a run: live spot kills (by a bot / the player), paper spot fights, random elite packs
FNR==1 { runs++ }
/^\[ELITE\] zone [0-9]+ spot [0-9]+: .* defeated by / { kills++; if ($0 ~ /defeated by (player|you|the shaman)/) pk++; next }
/^\[ELITE\] zone [0-9]+ spot [0-9]+: .* appears/ { app++; next }
/^\[ELITE\] zone [0-9]+: a pack of/ { rnd++; next }
/takes on .* at its spot/ { paper++; next }
END { printf "runs %d | spot kills live %d (%.1f a run, player %d) | paper spot fights %d | spot appearances %d | random elite packs %d\n", runs, kills, kills/runs, pk, paper, app, rnd }
