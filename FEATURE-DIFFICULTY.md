# FEATURE-DIFFICULTY

## Goal 3 (2026-12-21): a 24-hour game, easy start, every zone harder
- The user (asked why zone 1 is the hardest, then easier): « It should be harder and harder », « And the start easy », « I will no longer
  fine une zone 1 and 2 myself, the auto tune can tune them », « I want 24h to reach dragpn and kill it, adapt the curve ».
- Target (rival bots, median minutes between first defeats of consecutive bosses; zone 1 from the start): 30, 55, 95, 105, 120, 145, 175,
  205, 240, 270 (24 h). The first target, x1.324 a zone (30, 40, 53, 70 ...), is out of reach in zone 3 (the floor below). Rules DIFF-01,
  TUNE-08 (TUNE-05, TUNE-06, BOT-05 replaced).
- Every old constraint gave way (the user, later the same day), x4 between species included; the steps stay under x4. Play tests are the user's.
- **Result (5.4.17, done):** Progression.ZONE_STEPS 1.6, 1.9, 2.2, 2.5, 2.8, 3.1, 3.3, 3.5, 3.7, 3.9; AnimalType.GUARD_POWER 0.05, 0.3,
  0.4, 0.95, 2.7, 3.0, 4.6, 4.8, 4.9, 4.6 (since 5.4.38 zones 5-10 are 3.5, 5.3, 5.7, 7.6, 10, 11.7); zone 2 Boar and Stag packs 3-7. F6 (seeds 25-36, 36 rivals): 30, 54, 93, 101, 129, 164, 210, 216,
  254, 288 min, rising every zone; 34 of 36 beat the dragon at 19.3-31.4 h, median 24.6 h. The zone 6 endless fight (below) is fixed in
  5.4.18 (FEATURE-LIVE-BOTS.md): same seeds, 30, 54, 94, 109, 120, 156, 186, 176, 199, 308 min, 36 of 36 at 18.1-30.0 h (median 23.6).

### Current state (Goal 3)
- 2026-12-28 (6.15.0, the first mini boss or boss of its species always joins a full army, armies far behind at 1.3 times their speed; guards not touched; seeds 11-13, as 6.10.0). In a team, 9 rivals: 36, 47, 94, 97, 144, 110, 173, 130, 155, 213 min, the dragon at 17.8-20.9 h (6.10.0: 17.7-21.9). Alone, 3 rivals: 25, 36, 92, 82, 92, 112, 184, 123, 240, 208 min, 19.8-21.1 h (6.10.0: 26, 50, 132, 104, 126, 185, 234, 117, 245, 146, 22.1-22.6 h). Which of the two changes does it was not isolated.
- 2026-12-27 (6.9.9, army copies of mini bosses and bosses a little stronger than the best species, rivals' armies on the shared path; guards not touched; seeds 9101-9103). In a team, 9 rivals: 31, 41, 119, 106, 159, 111, 121, 158, 130, 157 min, the dragon at 17.3 to 20.5 h.
  Alone, 3 rivals: 24, 44, 133, 117, 106, 140, 223, 112, 224, 239 min, 21.3 to 22.4 h. Zone 3 waits for the user's own test before any change.
- 2026-12-27 (6.9.6, lone wolves and enclosures, guards of 5.31.0 not touched; seeds 9101-9103). In a team, 9 rivals: 46, 64, 114, 128, 151, 176, 188, 98, 254, 173 min, the dragon at 21.1-23.7 h. Alone, 3 rivals: 30, 48, 155, 117, 133, 93, 198,
  136, 268, 153 min, 22.3-24.3 h. Alone on 6.9.2: 33, 39, 113, 104, 89, 130, 129, 129, 270, 313 min, 21.8-23.0 h. 6.9.3 without the enclosures: team 40, 57, 90, 137, 151, 131, 184, 134, 178, 124 (19.9-23.0 h), alone 27, 45, 138, 138, 136, 145,
  286, 144, 270, 137 (23.1-24.5 h). Zone 10 halved with the lone wolves; likely cause, not isolated: heroes reach 1.5 times further. Next: guards of zones 8 and 10 up, once the shooters of step 2 are in.
- 2026-12-26, a rule of the user for every tuning from now on: test with rivals alone (`BOTS=HONORABLE tools/bench/dragon.sh`) and in a team (without `BOTS`), "it changes a lot". 5.31.0 was tuned on teams only (allied at least 61-67% of
  the time, counted in the logs v531b). Next tuning: first measure a lone rival with today's guards.
- 2026-12-25 (5.31.0, done; the user: « Ok retune so that the game (and rivals) fits the curve »): guards 0.15, 0.4, 2.4, 2, 2.8, 4.8, 4.6, 4.5, 6.3, 7.5
  (were 0.7, 1.1, 4.8, 4.2, 5.4, 11, 7.1, 7.8, 14.5, 17.5).
  - Why: allies divide a kill (#60) instead of each having it in full, and fight at 60-80% (#63). 5.30.0 with the old guards, 15 rivals: 57, 99, 232, 274, 588, 617 min
    for zones 1-6, zone 7 never within 31 h. On paper 40, 96, 338, 319, 320, 676. One rival alone, on paper: 62, 145, 540, 433, 2376: alone is slower still.
  - Method: 10 whole games, each its own guards spread x0.6 to x1.6 around a guess (0.4, 0.7, 2.6, 2.3, 2, 4.5, 4, 4.5, 6, 8.5), then 9 at 0.15, 0.35, 2.4, 1.7, 2.7, 4.8, 4.3, 4,
    6.2, 7.4: 37, 50, 106, 72, 134, 157, 157, 141, 226, 249 min, the dragon at 20.3-24.1 h, median 21.5; then 9 at 0.15, 0.4, 2.4, 2.3, 2.8, 4.8, 4.6, 4.5, 6.5, 8: 38, 60, 99,
    142, 119, 136, 174, 176, 309, 356 min, 21.3-28.9 h, median 25.7. Zones 4, 9 and 10 set between the two. Fit on the 28 games, power of the guard in the minutes: 0.44, 0.41,
    1.06, 1.38, 1.35, 1.37, 1.68, 2.18, (-0.53, luck), 1.34.
  - The exact version, new seeds 1101-1109, 27 rivals: 41, 65, 101, 106, 117, 141, 180, 160, 265, 284 min; the dragon at 20.5 to 26.7 h, median 24.3; deaths 9, 58, 25, 12, 17, 3, 14, 12, 5, 5.
  - On paper, seeds 1111-1113, 9 rivals: 13, 43, 168, 131, 181, 238, 272, 162, 191, 133 min; the dragon at 23.9 to 28.1 h, median 25.1. `farPacks` and `farGuards` left as they were: paper fits live now.
  - F12's bot: on Normal nine bosses in 16.2 hours, as fast as its rivals, 14 deaths; on Easy eight in 14.7 hours, 3 deaths.
- 2026-12-24 (5.27.0, done; the user: « make sure the rivals use the best strategies when they are in a zone. then fine tune the game to fit the curve »):
  guards 0.7, 1.1, 4.8, 4.2, 5.4, 11, 7.1, 7.8, 14.5, 17.5 (were 0.05, 0.3, 0.4, 0.95, 3.5, 5.3, 5.7, 7.6, 10, 11.7).
  - Before (5.25.0, 12 rivals): 10, 27, 20, 27, 92, 55, 138, 179, 163, 177 min, the dragon at 13.6-15.8 h.
  - Method: 28 whole games, each its own guards spread around a guess, ln(minutes) fitted on ln(guard). Power of the guard in the minutes: 0.34, 0.23,
    1.55, 1.61, 1.32, 1.40, 2.56, 1.85, 0.85, 1.54. Then 0.7, 1.3, 4.4, 3.7, 5.5, 10.5, 7, 7.5, 14, 16 on seeds 501-508: 30, 66, 74, 79, 156, 136, 169, 181,
    238, 228 (dragon 19.6-22.7 h), then nudged by 15% at most.
  - The exact version, new seeds 61-66, 18 rivals: 28, 48, 79, 98, 124, 137, 159, 173, 256, 318 min; 18 of 18 beat the dragon at 19.2-32.3 h, median 25.0;
    deaths 0, 10, 6, 3, 4, 1, 2, 3, 0, 0. Rising every zone.
  - Rivals on paper (`jn.botsMode=paper`, what the shipped game shows beyond 24 tiles) had never been measured on whole games: the dragon at 5-6 h, whatever the
    guards. Tried: the formula times the guard's power (stuck in zone 3 for good: it never thinks itself strong enough); the simulator, as live (right); allies
    anywhere in the zone (4 alliances an hour: slow; wandering at the prey's grounds: 17 an hour, the dragon at 7 h); allies within 30 tiles, one elite
    for all, half a pack a minute, elites and mini bosses 2 times as long: 25, 52, 93, 52, 117, 194, 103, 83, 168,
    81 min, the dragon at 14.9-17.1 h (7 games). Left: zones 4, 7, 8 and 10 too fast on paper; the median of a zone and the levels fit up to zone 6.
  - `BalanceSim wins` measures the column `win` without the guards' pace (`AnimalType.guardPace`): with it, 0-1% from zone 3 on.
- 2026-12-23 (5.4.38, done; the user: « You can do again the full fine tuning to make the pace fit the wanted curve »): guards 0.05, 0.3, 0.4, 0.95,
  3.5, 5.3, 5.7, 7.6, 10, 11.7 (zones 5-10 were 2.7, 3.0, 4.6, 5.1, 5.4, 5.4). 5.4.35's heroes (x9 in an hour) had cut the game to 15.2 h.
  The exact version, new seeds 41-52, 36 rivals: 28, 40, 84, 102, 131, 161, 160, 182, 286, 312 min; 36 of 36 beat the dragon at 20.8-30.0 h,
  median 25.0; deaths 6, 53, 21, 24, 41, 2, 19, 13, 14, 7. Zones 6 and 7 level (redrawing the games: zone 7 longer in 54%, zone 8 longer than 7 in 64%).
  - Method: two batches of 12 games, each game its own guards spread evenly around a guess (72 rivals, all beat the dragon, the highest guards
    x4.3, x7.2, x7.9, x10.2, x13.2, x13.8 in zones 5-10), then ln(minutes) fitted on ln(guard). Power of the guard in the minutes, 48 games: zone 5 1.1,
    zone 6 0.8, zone 7 1.9 (the least sure, +-0.4), zone 8 1.5, zone 9 1.5, zone 10 1.7. The fit gives the shipped guards 26, 43, 80, 93, 120, 148,
    177, 198, 253, 286 min (23.7 h): every zone longer. Kept as they are, since the gaps left are smaller than the luck of 12 games.
  - Zones 1-4 do not answer to their guards (up to twice as strong changed nothing that can be told from luck): only ZONE_STEPS would lengthen them. Zones 2
    and 3 stay under the target (40 and 84 against 55 and 95). Not touched.
  - The price: a boss's hero takes longer. A test shaman at the end of the zone (cannot die, army filled again every minute, heroes at 20,
    always in the boss's circle, so the best case) hunting its boss for 75 minutes at most, guards before, then now: zone 5
    level 20 in 17 then 36 min; zone 6 41 min, then 19 of 60 kills; zone 7 52 then 27 kills; zone 8 72 min, then 27 kills; zone 9 4 then 0; zone 10 none
    both times. The user decides.
  - `BalanceSim report` is the same on 5.4.32 and 5.4.37: the species need no new tune.
- 2026-12-22 (5.4.32, done): zones 8-10 at 5.1, 5.4, 5.4, on the world with zone 6's rock solid. The exact version, seeds 25-36, 36 rivals:
  32, 55, 76, 99, 106, 136, 205, 205, 261, 329 min; 36 of 36 beat the dragon at 20.3-29.4 h, median 24.5. Same seeds on 5.4.30: 30, 55, 88,
  100, 122, 131, 201, 144, 187, 209 (permutation test by game: zone 9 p 0.04, zone 10 p 0.008, zone 8 p 0.15).
  - Tries, 12 games each (zones 8, 9, 10: guards, then minutes): 5.2, 5.2, 5.0: 250, 285, 259. 5.0, 5.1, 5.1: 181, 218, 215. 5.1, 5.15, 5.3:
    208, 214, 312. 5.1, 5.2, 5.2: 190, 180, 242. 5.1, 5.4, 5.4 (24 games): 197, 208, 296. Every rival of these 72 games beat the dragon.
  - The 66 games before the last try (18 of them on 5.4.29-30) say together: about +11 min for +0.1 of guard in each of the three zones.
    One set alone misleads (zone 9 at 5.2: 180 or 285).
  - From the third try to the 24 games zone 6 was at x3.3 (128-141 min). Put back to x3: only zones 8-10 were asked. At x3 on the solid rock,
    108 rivals: zone 5 116 min, zone 6 124. If zone 6 must stand out more, x3.3 is the measured next step.
  - Solid rock did not change zone 6's time in a way that can be told from luck (-7 %, p 0.2).
- 2026-12-22 (5.4.30, seeds 25-36 and 41-46, 54 rivals): 31, 56, 88, 103, 120, 133, 202, 175, 185, 194 min; the dragon at 18.6-26.2 h,
  median 22.3, 54 of 54. Before 5.4.29 on the same seeds (5.4.18, 5.4.21): 31, 52, 87, 112, 123, 156, 192, 186, 201, 269; median 23.8 h.
  Permutation test by game: zone 10 p 0.03, dragon time p 0.07, the others not told from luck. Likely cause, not isolated: 5.4.29's rage
  that ends at full health (a boss met again is no longer enraged). Next: raise GUARD_POWER of zones 8-10, 12 games a try (30 min).
- Baseline 5.4.16 (9 rivals, dragon2.sh spd16): 190, 118, 104, 59, 41, 72, 55, 55, 21, 40 (12.6 h); deaths 9, 15, 12, 3, 11, 1, 4, 2, 9, 1.
- Why: every zone has the same ladder (about 10 species x3 each, entry x3), so the same climb; zone 1 starts from nothing (Mouse to
  Mole 86 min at about 9 min a species, then about 100 min of elites and mini bosses before the Rat King, tuned to need 10 Moles); from
  zone 3 what a rival carries (army limit 12 -> 30, heroes, boss copies, gear) skips most of the next ladder (zone 4: straight to the
  Scorpion, boss in 43 min). The auto tune evens odds, not time.
- Rivals take a boss at a simulated win chance >= 0.45 (1/3 after 20 min in the zone once its power stops growing): a zone's time is
  mostly the time to grow until its boss is beatable.
- Plan: each zone's own step between species, and into it, rising (Progression.ZONE_STEP; carried power skips fewer rungs of a steeper
  zone; a gentle zone 1 climbs faster), then the auto tune on every zone (its guard targets came from zones 1-2), then per-zone fitting.
- 2026-12-21 later: the user: « Note that you can tune anything, the only constraint is 24h for reaching dragon and zones harder and harder.
  The old constraints are gone. » (x3 steps, under x4, sandbox odds, copies, army limits may all change).
- Test A (copy `zst`, zsteps.pl: -Djn.zoneSteps = the step between species and into the zone), steps 1.6, 1.9, 2.2 ... 3.9, no re-tune:
  zone 1 116 min (74-191), 0 deaths; Garn reached Mole at 27 min (94 before), then 45 min of elites and mini bosses, boss at 74.
  Zone 2 92 min, 17 deaths; zone 3 72 min.
- Knob B (copy `zg` = zsteps.pl + gmul.pl: -Djn.guardMul = wild power of each zone's elites, mini bosses, boss). First build had no
  effect: AnimalType lays out its species in its static init before a static field below it is set (now read in a holder class).
- Zone 1 guard sweep (steps as test A, zone 1 only, 9 rivals): guards x1 116 min, x0.3 50, x0.1 34, x0.03 30. About linear: time =
  floor (the ladder, about 25 min) + 91 min x g.
- Sweep S (guards 0.05, 0.3, 0.5, 1 in zones 1-4, then x3 / x10 / x30 in zones 5-10): zone 1 28-30, zone 2 54-59, zones 3-4 81-116
  (test A 100 and 70: rivals arrive weaker after easy zones 1-2); zone 5 at x3 127 min (x1: 38), about linear again.
- Shipped form (working tree): Progression.ZONE_STEPS (one step a zone, inside and into it), AnimalType.GUARD_POWER (wild power of a
  zone's elites, mini bosses, boss; copies and heroes unchanged); BalanceSim tune / tuneguards run without it (guardPace false), so a
  tune keeps the pace. Bench copy: scratch pace.pl (-Djn.guardPower, -Djn.zoneSteps override the arrays), snap `pc1`.
- Sweep S at x3 (zones 5-10) went to the end: 30, 59, 110, 116, 127, 120, 153, 123, 90, 128 (17.6 h, 9 of 9 beat the dragon). At x10 and
  x30 every rival stuck in zone 5 (lv 23, army 21/21, power +37 % in 5.5 h): a guard above what a rival can grow to is never beaten.
- Try P1 (pc1, guards 0.05, 0.2, 0.27, 0.64, 2.2, 2.65, 2.3, 3.75, 19, 8.5): 31, 51, 90, 76, 105, 146, 107, 115; zone 9 at x19 not beaten
  after 2-3 h (army 30/30, lv 38: the ceiling).
- Floor of every zone: a hero of an elite, mini boss or boss needs 3 kills (HeroRoster SPECIAL_UNLOCK_KILLS), each back minutes later;
  rivals hunt them, after the boss if the boss is easy (P1, Garn: 65 min in zone 2 after its boss, counted in zone 3). Zone 3 stays
  90-110 min whatever its guards (x0.27 to x1). So the x1.324 curve (53 min in zone 3) is out of reach.
- Target 2 (24 h, easy start, each zone longer): 30, 55, 75, 95, 120, 145, 175, 205, 240, 300 min (pace.sh default, TARGET to change).
- P1 zone 9 at x19: no rival beat it in 8-9 game hours (stopped).
- Try P2 (pc1, 6 games, 18 rivals: 0.05, 0.25, 0.15, 0.8, 2.8, 2.9, 3.3, 5, 7, 7): zones 1-5 30, 56, 98, 95, 111 (zone 3 the floor again).
- 5.21.0, not tuned (rivals go on at once, call bosses back, allies share every kill, heroes at 800 kills), 12 rivals: 17, 26, 29, 28, 82, 109, 114, 74, 207, 196; 12 of 12
  at 13.7-16.8 h. Without sharing (5.19.0): 27, 37, 39, 58, 125, 110, 132, 204, 317; 1 of 12 within 21 h. Rivals no longer stand for a lone player.
- Target 3 (around zone 3's floor, still 24 h, each zone longer): 30, 55, 95, 105, 120, 145, 175, 205, 240, 270 (pace.sh default).
- P2 to the end: 30, 56, 98, 95, 115, 118, 114, 228, 302, 353 (25.2 h); 18 of 18 beat the dragon at 21.6-29.5 h (median about 25.5).
  Zones 8-10 at x5, x7, x7 are finite (zone 9 at x19 was not).
- Try P3 (0.05, 0.25, 0.15, 1.0, 2.9, 3.6, 4.5, 4.6, 5.9, 5.6; seeds 1-6): zones 1-5 30, 53, 92, 124, 135. Noise about +-15 % per zone.
- Zone 2 is the deadliest zone in every run (P2 31 deaths for 18 rivals, P3 33; zone 1 3-4, zone 3 6-12; 5.4.16 too: 15 for 9): rivals
  reach it under-levelled (lv 6-7, its Boars are lv 8: a short zone 1 gives fewer packs, XP is counted in packs) and Boars (aggressive
  chargers, packs 5-10) and Stags (chargers, 5-10) kill the shaman: 29 and 14 of the zone 2 deaths in P2+P3. Packs now 3-7 (creatures.csv).
- Try P4 (pc2 = P3 code + Boar and Stag packs 3-7; 0.05, 0.25, 0.15, 0.87, 2.75, 3.6, 4.5, 4.6, 5.9, 5.6): zone 2 deaths 29 (P3 33:
  noise; spread over Wildcat 7, Boar 6, Stag 4..., shamans lv 6-7; 5.4.16 had the same rate, 15 for 9 rivals). Same late values as P3,
  different results (zone 6 158 / 242): about +-30 % per zone with 18 rivals.
- P3 + P4 pooled (36 rivals): 30, 53, 81, 120, 122, 192, 173, 152, 302, 338; dragon 22.5-29.2 h (P3, median about 26).
- Candidate F1 (code default, snap fin1; 0.05, 0.25, 0.35, 0.75, 2.8, 3.2, 4.5, 5.0, 5.0, 4.5; seeds 1-12, 36 rivals): 32, 48, 93, 83, 147,
  216, 227, 190, 293, 272; 36 of 36 beat the dragon at 22.6-29.3 h (median about 25.6). Dips at zones 4, 8, 10. Zone 9: 90 min at x3,
  about 300 at x5 to x7 (steep, then flat).
- Candidate F2 (snap fin2; 0.05, 0.3, 0.35, 0.95, 2.5, 2.7, 3.9, 5.2, 4.3, 4.5; seeds 1-12): 33, 58, 81, 113, 105, 134, 138, 238, 129, 226;
  36 of 36 beat the dragon at 16.7-26.1 h (median about 22). Zone 9: 129 min at x4.3, 293 at x5.0 (F1): very steep there.
- F3 (snap fin3; 0.05, 0.3, 0.35, 0.88, 2.75, 3.0, 4.3, 5.0, 4.7, 4.8; new seeds 13-24): 33, 50, 88, 100, 136, 192, 156, 211, 198, 294
  (24.3 h); 33 of 36 beat the dragon at 20.4-34.4 h (median about 23.6). Seed 18: two rivals held 21 h at the dragon (odds 0.09-0.38,
  12 deaths): x4.8 too near the ceiling (x4.5 in F1 and F2: 72 of 72). Seed 21: Dorn stuck in zone 6 from 11.2 h, no fight at all for
  33 h while "hunting Troll": a movement trap (bot bug, not balance), left for a follow-up.
- Frame rate (gfps.sh, 400 s, no cap): 5.4.16 1252 and 1232, 5.4.17 1411 and 1158 frames a second (noise); no errors.
- F4 (snap r517 = the working tree; 0.05, 0.3, 0.4, 0.9, 2.6, 2.75, 4.4, 5.0, 4.7, 4.5; new seeds 25-36): 32, 56, 92, 99, 120, 155,
  169, 230, 195, 222 (22.8 h); 36 of 36 beat the dragon at 17.0-31.1 h (median about 24); 0 exceptions. Rising up to zone 8, then
  zones 9-10 under zone 8 (zone 8 longer than zone 9 in F2-F4).
- F5 (snap r517b; 0.05, 0.3, 0.4, 0.95, 2.6, 2.75, 4.4, 4.8, 4.8, 4.6; the same seeds 25-36): 34, 54, 92, 101, 109, 135, 154, 176, 162,
  210 (20.5 h); 36 of 36 at 17.4-26.6 h (median about 22). Zones 8-10 swap order from run to run (noise +-20 %); zone 10 cannot go much
  past x4.6 (x4.8: two rivals held 21 h).
- F6 (snap r517c; 0.05, 0.3, 0.4, 0.95, 2.7, 3.0, 4.6, 4.8, 4.9, 4.6; seeds 25-36): 30, 54, 93, 101, 129, 164, 210, 216, 254, 288
  (25.6 h); 34 of 36 at 19.3-31.4 h (median 24.6); deaths 6, 54, 22, 9, 44, 6, 19, 7, 19, 7; 0 exceptions. Shipped (5.4.17).
- Found, not fixed (a bot trap, not the pace): a rival frozen in zone 6 in an endless fight, status "fighting (near)", army full, level
  fixed, tamed count rising, no fight ever ends, so no XP (F6 seed 25 Seren 27 h from 12.6 h; F6 seed 27 Toma lv 38 at 6.8 h when
  stopped; P3 seed 6 Halde 12.6 h; P4 seed 4 Ruk 13 h; 5.4.15's run Ruk 7.9 h and Vela 8.6 h, before the 5.4.16 rule). 5.4.16's rule
  (BotBrain.futile) misses it: damage is dealt, so the combat timer keeps resetting. Variant: F3 seed 21 Dorn 36 h "hunting Troll" in
  zone 6 with no fight at all.
- Report (BalanceSim, 6 s, pace on): a reference army wins guards about 100 % in zones 1-3, 26-45 % in zone 4, 0-3 % from zone 5 (rivals
  grow past it); wild guards of zones 1-3 are x0.1-x0.6 their own copy (the copy and hero stay as they were). The report's targets are now
  measured without the pace, as the tune's.
- Why later zones are fast: a full army climbs the ladder by taming (zone 9: Phoenix Chick to Fire Beetle, power x8 in 1 minute); 27
  creatures against packs of 1-10 beat the next species and the one after; zone 1 has 5-9 against 1-6, so it must grow by levels.

### Test setup (Goal 3)
- `JX="-Djn.zoneSteps=..." TAG=-x build/bench/i51/dragon2.sh <snap> <HH:MM> 1 2 3` (3 games, x64, until the 3 rivals beat the
  dragon); `build/bench/i51/pace.sh build/bench/i51/logs/dragon-<snap><TAG>-{1,2,3}.log`: medians against the target, deaths.

## Goal
Make the game a real challenge ("roulette russe"): patience must not make progress safe. Full brief and every user
decision: docs/archive/HANDOFF-DIFFICULTY.md ("The user's direction", decisions 1-13). In short:
- New ladder: same species, slow steps inside a zone (x1.1-x2.5 power), elites > top regular, mini bosses > elites,
  boss on top; hard entry into the next zone.
- Real-play win targets: elite pack 1/2 (full army of the zone's best regular species), mini boss 1/3 (+ elite heroes),
  boss 1/5 (+ elite and mini boss heroes), next zone's first species ~1/5 (+ one boss copy or the boss hero; nearly
  impossible without). Tamed elite = 2-4x the best regular species; mini boss copy = 2-4x the strongest elite.
- New species for every boss and mini boss (no variants); zone 10 gets 5 elites (no mini bosses there).
- Spirit Bolt = 10% of the shaman's max health to every foe in the blast (#24).
- Camp huts heal the party 10%/s within 2 tiles (#11), bots too.
- No full army at a waystone start (#20): Companions only; walk back and farm the zone before (bots too).
- Keep: a death keeps level and xp; first mice 75%; Companions 5 ranks; old saves don't matter (bump SaveData.BALANCE).
- Done when: each change measured (paper bots first, then live, 48 bots) and committed as a milestone.

## Current state
- 2026-12-16, the user: « you can do 19 then 20 and then 15 », « commit each time ». #19 (v4.20.56, committed 428d706, not pushed):
  Companions at the world's start = the strongest zone 1 species of the shaman's level (`Progression.startCompanion`, the user chose « Match your
  level »). #20 (v4.20.57): waystone starts with the Companions only, rivals too (`respawnAt`: n = Companions; cut-off late starters
  keep `startArmy`); checked (Start19.java, snap v56b): zone 3 waystone 0 / 3 Stags with 0 / 3 ranks, a rival back in zone 3 with 3 Stags farms
  zone 2. The user chose « Paper and live »: live AJ (24 bots) = AI's pace (zones 1-3 192 / 209 / 132 min, 23 of 24 left zone 3; 157 deaths,
  143), army full 0.5 min after a waystone respawn (0.3; the Companions tame the zone's weakest); paper QA (48 bots) 2.7-4.5 min (0.3), zones 1-2
  204 / 139 (193 / 130), 30 of 48 left zone 3 (37); 0 exceptions. #20 committed as v4.20.57, not pushed. #15 done in v4.20.58
  (FEATURE-PERFORMANCE.md): 320 -> about 685 fps in a window, about 60 -> 841 in fullscreen, the same simulation.
- 2026-12-16, the user: « Do it, then test on paper and then on real » (v4.20.55). Built: `World.armyCap(level, ranks)`, `armyLimit(level)`:
  below level 9 3 + level + ranks / 2, 12 at most; from level 9 12 + max(0, ranks - 2) (not 10 + ranks: it would shrink an army without
  Leadership at level 9), under 12 -> 30 by level 9 -> 37; Leadership 20 ranks, rank 4 180 then x1.122 (9 226 in all, `Upgrade.cost`,
  `oldCost`); old saves keep their ranks and get back the price difference (save balance 11; the plan said reset: a reset would trim armies);
  STEEP_STEP 3, ZONE_STEP 0; bots stop buying Leadership at their limit. Tune (out/tune55.log): zones 3-10 packs 78/85/93/100% (zones 1-2
  35/44% unchanged), minis 35-50%, bosses 20-28%, Ember Dragon 23%, entrances alone 67-100%; elites of zones 6-10: the weakest species' army
  wins 11-98% (target 1%), capped at the best species (POWER-13 vs POWER-07: asked). Paper checks (snap v55d): ArmyCap55 ✅, camp text shortened
  to fit, BigShot55 zone 10 at 30/30 (frames 30 vs 40 whelps median 3.9-4.7 ms, 99% 11-12 ms, 12: 3.4-4.2 / 8-11), BotClimb55 1 of 74 steps
  stuck (24 in 4.20.54). The user then: « You can make elites stronger than the best species »: the cap at the best species is gone, an elite
  stops only where the strongest species' army wins 95% (`BalanceSim.STRONGEST_BEATS_ELITE`). Tune again (out/tune55b.log, snap v55f): elites
  x0.4-x7.1 the best species, weakest army 0-3%, strongest 100%; minis 36-48%, bosses 18-25%, Ember Dragon 19%; lone hero 17-55% (dragon 3%);
  BotClimb55 still 1 of 74. Paper bot run PY (v55f, 48 bots, 600 min, 0 exceptions): zone 1 200 min, zone 2 130 (PX 4.20.52: 208 / 144),
  but only 2 of 48 left zone 3 (258 min), the rest at level 13 with 15/15 Crocodiles: the `win` column of zones 3-10's guards had not been
  rewritten since 4.20.30 (4.20.52 and 4.20.54 left out `wins 3 10`): paper bots put Bog Hydra at 10% (tune: 24%) and waited for 25%.
  Fixed: `BalanceSim wins 3 10` (out/wins55.log: minis 42-48%, bosses 20-26%), and `tune` now runs it when it ends. Snap v55g, BotClimb55
  1 of 74. Live run AI (v55f, 24 bots, 600 min, 0 exceptions): zones 1-2 196 / 214 min (AH 206 / 216), zone 3 127 min, 23 of 24 left it
  (AH 2), deaths 143 (199), guard fights put at 45-60% won 55% (AH 55%), Rat King at 25-45% still 5%; 60 fps, worst frames from minute 400
  median 17-18 ms (AH 13) with 750-810 units (670-690). Paper run PZ (v55g, 48 bots): zones 1-2 193 / 130 min, zone 3 209 min, 37 of 48 left
  it. Next: commit v4.20.55 (not pushed), ask to push 4.20.53-55.
- 2026-12-16, the user: « I want : the same odds; the ability for the shaman to have at most 30 entities in its army when it reach zone 10
  (linear progression for army count); less than x4 between every species », then « Give a plan ». Measured (Lever3.java, snap opt, army 12 at
  level 9 -> 30 at level 37, out/options30.txt): with packs of at most 10 the pack odds cannot stay (x3 packs 1-10 95%, 6-10 91%, zones 6-10
  100%; even x12 packs 1-10 gives zone 9 62%); packs growing with the army would (x3 packs 0.45N-0.75N 49%, 0.5N-0.8N 36%: zone 10 packs 15-24).
  The user then: « not a problem, a full army is strong and may kill the next specie easily ». Plan sent (v4.20.55): army limit by level 12 -> 30,
  x3 between every species of zones 3-10 (entries too), packs 1-10 kept, auto tune of zones 3-10's guards with the new armies, paper checks,
  frame times at zone 10. Rules ARMY-03, POWER-20, POWER-21 in TESTS_METIERS (planned). Waiting for the go-ahead.
  The user then: « Reintroduce leadership (still 30 max and +2.6 average per zone) ». Leadership ranks cost x3 while essence grows x1.6 a zone:
  0.43 rank a zone, so prices must change. Fits (scratchpad lead*.pl, camp model = 20 min of one zone's essence, 320, x1.6 a zone): +1 army every 2
  ranks needs 36 ranks, even growth only with rank 4 cheaper than rank 3 (84 then x1.078); with rank 4 >= 254 growth is uneven (+1 early, +4
  late). Chosen for the plan (lead5.pl, error 9): below level 9 as now; from level 9 army = 10 + ranks, under a limit 12 -> 30 by level
  (12 + (level - 9) x 18/28); ranks 1-3 20/60/180, from rank 4 180 then x1.122 a rank, 20 ranks (10 501 essence in all, rank 20 1 135): the 20
  minutes of zones 2-9 buy 4, 5, 7, 10, 12, 15, 19, 21 ranks, armies 12, 15, 17, 20, 22, 25, 27, 30 meeting zones 3-10. Side effect: rank 4
  costs 180 (540 before), so in zone 2 it may come sooner (+1 creature there, the 12 cap unchanged).
- 2026-12-16, the user: « I don't like a lot the x4 or more between species, is there another option to have the same result ? » (4.20.53-54
  committed, not pushed). Measured (build/bench/tmp/Lever2.java on snap `opt` = src with STEEP_STEP from -Djn.step, entries too, ZONE_STEP 0;
  no retune; out/options-sum.txt): zone 3-10 average of « army of the species before wins », target about 40% (zones 1-2 35-46%, 4.20.54 zones
  3-5 41/41/39%). Army 12: x3 packs 1-10 70%, 3-10 62%, 4-10 57%, 5-10 49%, 6-10 39% (zones 3-10 35-51%), 7-10 25%; x2.5 packs 7-10 51%; x2 packs
  7-10 82%; x3.5 packs 4-10 44%; x4 packs 1-10 53%, 3-10 42%. Army 10: x3 packs 4-10 39%, x2.5 5-10 46%. Army 8: x2 packs 5-10 43%. A lower army
  limit also hits zone 2 (12 is reached at its end: zone 2 46% -> 34% at 10, 16% at 8). Biggest number: x3 about 10^32, x4 10^38, 4.20.54 10^40.
  Answer given: x3 like zones 1-2 with packs of 6 to 10 (army 12 kept) gives the same odds; asked the user. Time per zone not measured.
- 2026-12-15, the user: « Fix it » (bots' boss odds) « And if it is no longer easy to level up in zone 2 like before you can fine tune up to zone 5
  accordingly to the odds in zone 1 and 2 ». Read as: zones 3-5 tuned to zones 1-2's odds (zones 1-2 untouched, 6-10 as they are).
  v4.20.53 (code done, run AG live 24 bots 600 min on snap v53a): live bots judge mini bosses and bosses by `BalanceSim.winChance` on their army as
  it is (BotShaman.simOdds, health now, guard + spawn escort, 32 fights, kept 15 s), fair 45% or 1/3 after 20 min (was 1/4). Validation on AF
  (OddsCheck.java, 773 fights from their setups): predicted 12/29/39/50/69/90%, won 8/20/36/49/79/95%; at full health it over-predicts (39 -> 22%).
  BalanceSim luckcal on AF: live wins half where the sim's margin is +0.18 (sim luck shift 0.16): the sim's luck still fits. Frame times AG vs AF
  the same (worst frame median 9 -> 10 ms).
  AG done (1 h 40 wall, 0 exceptions): zone 2 at a median 204 min (AF 225), zone 3 at 405 (443), zone 4 13/24 by 600 (8/24); minutes in zone 1 / 2 /
  3: 204 / 209 / 210 (225 / 214 / >end); deaths a bot 1.4 / 2.6 / 3.1 (0.9 / 3.0 / 2.1). Guard fights won 62% (51%). Bots' own odds at the start ->
  won (zones.sh, odds.awk; build/bench/tmp/out/odds-AF-AG.txt): <25% 15%, 25-35% 26%, 35-45% 37%, 45-60% 52% (AF 37%), 60-80% 82%, 80%+ 97%.
  Elder Stag 25-45% 34% of 32, 45-60% 49% of 35, 60%+ 96% (AF 5 / 17 / 77%). Rat King still high: 25-45% 18% of 22, 45-60% 35% of 26. OddsCheck
  per Rat King fight (OddsList.java, ratking-AG.txt): logged 0.53, the same side replayed at the fight's start 0.41, won 0.35. Cause: fresh sim
  draws every 15 s (32 fights, about ±9%), a bot waiting below 45% asks again and goes at its first lucky answer. Fix: the estimates start
  from one seed (`BalanceSim.winChance(..., seed)`, `BotShaman.SIM_ODDS_SEED`). Run AH (snap v54v = 4.20.53 + seed + 4.20.54 zones 3-5; zones 1-2
  creatures unchanged by the tune) to check it.
  AH done (1 h 40, 0 exceptions): zone 2 at 206 min, zone 3 at 415 (AG 204 / 405, AF 225 / 443); zone 1 / 2: 206 / 215 min. Guard fights won 64%,
  Brier 0.142 (AG 0.159, AF 0.175). By the bots' odds: <25% 9%, 25-35% 29%, 35-45% 29%, 45-60% 55%, 60-80% 79%, 80%+ 98%. Rat King 45-60% 62% of
  29 (AG 35%), 60%+ 88%; Elder Stag 37 / 56 / 98%. Left: Rat King 25-45% (the 20-min rule) 9% of 23 (AG 18% of 22), replayed at the start 0.33: the
  sim's luck is too wide for the Rat King (live outcome steeper: replay 0.46 -> 62%, 0.72 -> 88%), armies alike in both bands (scratchpad
  z3lv.awk / odds.awk; out/ratking-AH.txt). Alpha Fox the other way (<45%: predicted 19%, won 37%). Not changed: per-guard luck in the sim.
  Zone 3 live (AH = 4.20.54 ladder, z3lv.awk): from level 10, after 45 / 90 / 135 / 180 min 10.3 / 11.0 / 12.0 / 12.5 (AG x4: 11.1 / 12.3 / 13.0 /
  14.1); zone 4 by 600 min 2/24 (AG 13/24, its zone 3 a median 210 min, like zones 1-2). Deaths in zone 3 4.2 a bot (3.1). By time, x4 already
  matched zones 1-2; by odds (the user's word) zones 3-5 now do. Asked the user which to keep.
  Committed: v4.20.53 (bot odds, M115), v4.20.54 (zones 3-5, M116); not pushed.
  v4.20.54 (zones 3-5): one step per zone (`Progression.ZONE_STEP`, `BalanceSim steps 3 5`): x5.63 / x5.30 / x5.27, zone averages 53/49/54% at x4
  -> 41/39/38% (target 38%, the sandbox at the same places); after the tune's recalibration 42/40/41%. One step per species was tried first:
  exploders (Will-o-Wisp x14.8) and swings x3.6-x14.8, dropped. Then `BalanceSim tune` (tune54.log) for the specials.
  Report (report-v54.txt): zone averages 44 / 39 / 40% (29-56% a species), zone 6 x4 43-66%. First defeats: Mire Ogre 40%, Leech Mother 42%, Bog
  Hydra 20%; Bandit King 51%, Sandstorm Scorpion 48%, Sand Wyrm 16%; Goblin Warlord 49%, Stone Ram 39%, Canyon Behemoth 26% (targets 44/41/24%).
  Elites: the weakest species' army 1-6%. Entrances: army alone 44-48%, copy + heroes 100%. Lone hero level 100: 47-73%. BotClimb3 (snap v54u):
  24 of 74 steps need +1-3 levels (12 in 4.20.52), the new ones 5 / 5 / 7 in zones 3 / 4 / 5; zone 6 fine. BigShot: level 41 health "9.29Dd"
  with F10 (out/z10-fight-f10.png), 0 exceptions.
- 2026-12-15, v4.20.52 pushed; the user: « test the real run (and paper run) for zone 1 to 2, collect average win ratio and the time ». Runs: PX paper
  (48 bots, 420 min, `SNAP=v52t ZONE=10 tools/bench/batch.sh PX paper 420 16`), then AF live (same, `real`). Analysis: `tools/bench/zones.sh`,
  build/bench/tmp/z12.awk (pack fights won / broke off / died, [LUCK] special fights). Baseline AE (live 4.20.39, 240 min): zone 2 at 108 min,
  zone 3 at 194 (46/48); pack fights won 95% / 98%; Rat King 49/100 (33%), Old Grey Badger 71%, Alpha Fox 47%, zone 2 minis 97-99%.
  PX done (0 exceptions): zone 2 at a median 208 min (PW 4.20.39: 84), zone 3 at 353 (159), 46/48 by 420; levels 5 and 9 there (same). Deaths a bot
  12.3 / 12.5 (12.6 / 11.5). Paper special fights (tries, won): Rat King 109, 44% (PW 55, 44%); Alpha Fox 91, 51% (35, 69%); zone 1 minis and elites
  64-66% (54-65%); zone 2 55-66% (55-64%). Paper logs have no [FIGHT]/[LUCK] lines: pz12.awk reads "fights X (odds", "defeated", "fell to"
  CAUSE of the slow pace (when.awk): level 4 at a median 130 min (PW 28), level 5 at 144 (40), first Rat King try 192 (76). Level 3 bots spend about 95%
  of their time hunting Bee Swarms (below their level: half xp) with an army of 7: Rabbit packs 1-7 (4.20.48) do not fit the paper ratio; PW's level
  3 bots hunted Squirrels, Hedgehogs, Rabbits with 7-8. Army 7 at level 3 = Leadership at half (4.20.51) and no rank yet.
  AF live done (24 bots, 600 min, 0 exceptions, 1 h 40 wall): zone 2 at a median 225 min (AE 108), zone 3 at 443 (AE 193), 8/24 by 420, 24/24
  by 600; levels 6 and 10 there (5 and 10). Minutes in zone 1 / 2: 225 / 214 (108 / 83). Deaths a bot 0.9 / 3.0 (1.6 / 2.5). Levels 4, 5, 6 at
  53, 87, 204 min (31, 46, 108); army 10 at 129 (42). Pack fights won 95% / 96% (95 / 98), pack at the fight 2.9 / 4.8 (2.6 / 2.7), army 8.3 / 11.5
  (9.4 / 16.0), creatures lost a fight 0.53 / 1.47 (0.41 / 0.46). [LUCK] wins/(wins+losses): zone 1 elites 99% (99), Hive Mother 86% (97), Old Grey
  Badger 51% (71), Rat King 25% of 92 (33% of 149); zone 2 elites 96% (99), Goblin Chief 65% (97), Elder Stag 41% of 178 (99%), Alpha Fox 39% of 69
  (47%). Time: fight 42% in both zones.
- 2026-12-15, asked: bots do not use the 10 s call (BossCall, player only; my reading in 4.20.42, not the user's). They wait 5 min after a won mini
  boss (`BotShaman.miniAt`) or boss (`bossAgainAt`); an empty boss lair is settled on paper after 20 s, a mini boss beaten by another is waited for.
  AF (scratchpad gap.awk on [LUCK]): after a mini win the same bot's next mini try came within 5.5 min 4% of 314, 5.5-7 min 16%, after 10 min 56%,
  mean 22 min; after a boss win none within 7 min (mean 2.5 h). The wait barely slows them: odds and levels do.
- 2026-12-15, asked (« bots win every fight because they prepare well? slow but sure best? »). AF [LUCK] by the odds the bot estimated at the start
  (scratchpad odds.awk): Rat King <25% 0/19, 25-45% 9% of 44 (the 20-min patience rule), 45-60% 62% of 26; Elder Stag 25-45% 5% of 19, 45-60% 17%
  of 82 (estimate 53%: far too high), 60%+ 77% of 75; Alpha Fox 21% / 52% / 100%; other minis 48% / 45% / 77%. Rat King losses before zone 2 vs
  minutes to it: 0-1 losses median 206 (5 bots), 2-3 231 (12), 4+ 237 (7). Packs: FEATURE-LIVE-BOTS liveRatio 0.4 kept level-2 bots on rats and mice
  (much slower), 0.7 no gain over 0.6 and more deaths; less rest worse.
- 2026-12-15, v4.20.52 (the user: zones 3-10 « x4 a species, packs 1-10 », then « Army limit 12 »): `Progression.STEEP_STEP` 4 (entries too), MAX_ARMY 12,
  packs 1-10 kept by the tune (PACK_MAX 10, inside packs only logged). Tune log build/bench/tmp/out/tune52.log, report report-v52.txt. Zone averages of
  the army of the species before: zone 1 38%, 2 46%, 3-10 48-60%. First defeats: minis 34-46% (targets 41-44%), bosses 23-32% (24%); entrances army
  alone 44-53% (100% before). Lone hero level 100: 49-78%. Rivals (BotClimb3, paper): 62/74 steps at the expected level, the rest +1-3 levels.
  Not run: live bots, pace. Lever tests (Lever2.java, x4 ladder): army 15 64-74%, 12 46-59%, 10 40-47% (zone 2 34%), packs 3-10 60-89%, no Spirit
  Bolt / War Cry / shaman health: little change, zone 2 breaks (15-40%). x5/x6/x8 with army 20: 61-76 / 49-66 / 40-55%.
- 2026-12-15, v4.20.51: Leadership +1 army every 2 ranks (the user: « Leadership at half »): zone 2 30-53%.
- Mistake to remember: the x4 option was first measured by making the next species stronger in health only (power grows as health^0.5, so x4
  health = x2 power): it said 28-68%, the real ladder gave 65-90%. Measure options on the real ladder (a test copy with the constant changed).
- 2026-12-15, v4.20.48 (user: "the zone 2 is too easy, maybe the pack restriction : 1-6 is not good : adapt it, but 10 is the max", "for both zone 1 and 2"):
  zone 1 packs 1-6 / 1-7 / 1-8, zone 2 3-9 (Fox, Owl), 3-8 (Archer), 4-10 (Sprite, Wildcat, Badger), 5-10 (Boar, Stag), 6-10 (Spider). Why zone 2 was
  easy: the army of the species before loses from 3-4 creatures in zone 1 but only from 7-9 in zone 2 (armies of 11-15); now 50-79% a step (100%).
  First try 5-10 / 6-10 / 8-10 dropped: rivals pick grounds by the average pack (ratio 0.6 live) and stalled on every species. Limit of the average
  pack with 5 heroes: ~6 Archer, ~7 Owl, 7.7 Wildcat, 8.2 Badger, 9+ others. No 10-pack endangers a full zone 2 army of the same species.
  Not run: bots (pace unknown, expect slower). BalanceSim PACK_MAX stays 6 (it only writes zones 3-10).
- 2026-12-15, v4.20.47 (user: "the max number of species in our army should be 20"; 60 before): reached at the end of zone 3. BalanceSim report, 60 -> 20:
  zones 1-3 same; first defeats zone 5 mini 17-19 -> 5-7%, zone 7 17 -> 3%, zone 9 14-30 -> 1-2%, Ember Dragon 13 -> 1% (24 -> 3% with copies and hero);
  zones 3-10 elites and packs still ~100%. Zones 3-10 wait for the user's OK to be tuned.
- 2026-12-15, v4.20.46 (user): every hero level takes the same 100 kills (38 for the special kinds). Heroes stay near x1 for most of a game: at the 78
  kills a species of a 150 min live bot level 0 (level 31, x3.5 in 4.20.43), its most hunted one (830) level 8 (x1.6). Pace of bots and guard win
  rates not measured since 4.20.39; expect slower ones (their guard wins had heroes). Run them only if the user asks.
- 2026-12-14, v4.20.44 (#39): the debug panel's Win chance (Spawn tab) runs BalanceSim.winChance on the army as it is in the game, live hand tuning included.
  Same fight model as `rules`, but with the player's real abilities and gear, and the game's escorts (mini boss 2; `rules` and `guardCost` fight 3): 10
  Moles against the Old Grey Badger 57% in the test save (War Cry and Spirit Bolt), 29-32% without abilities.
- 2026-12-14, v4.20.43 (#40): heroes x9 at level 100 (10 000 kills, 3 750 for the special kinds): the same kills give a weaker hero than in 4.20.38-42.
  The bots' times above were measured before it.
- 2026-12-13, v4.20.39 (user: « The elites should not be beatable by species weaker than rabbit for zone 1 », « mini bosses and bosses need at
  least a full army of 10 mole to be beaten »): zone 1-2 elites and guards back on the new ladder (guardTop removed) and tuned with `BalanceSim
  rules tune`, then `wins 1 2`. Zone 2 by analogy (Wildcat, 14 Stags), chosen by Claude. Bosses tuned WITH the elite and mini boss heroes: without, 5
  Moles + heroes beat the Rat King 76%. Level matters a lot for elites: measured one level below the zone's end (4 / 8); at level 5 Bees win 5-28%.
  Paper only. The user's tuning.csv had 2 rows (Thornback Hare x4.41, Hornet Queen x0.5, made on the old numbers) that break the rules on top.
  The two rows were removed with the user's OK the same day.
  Runs the user asked for (« you can check the time on paper and real with the bots »), 4.20.34 -> 4.20.39, 0 exceptions:
  paper (PV -> PW, 24 bots each, 300 min): Rat King at a median 74 -> 82 min, both bosses 131 -> 157, under 120 min 5/24 -> 0/24.
  live (AD 150 min -> AE 240 min, 48 bots): Rat King 92 -> 107, both 147 -> 187, under 120 min 11/48 -> 0/48, by 150 27 -> 4, by 240 46/48. Deaths a
  bot 0.4 -> 1.6 in zone 1, 0.6 -> 2.5 in zone 2.
  Rules in AE's real fights (rules.awk, rules2.awk on [LUCK] lines): every win had heroes. Elites: 26 of 635 zone 1 wins with an army under 10
  Rabbits. Zone 1 mini bosses: 128 of 249 wins with an army (heroes left out) worth under 10 Moles, only 7 with the heroes counted: 5 levelled
  heroes are worth ~8 Moles. Rat King 2 of 49, zone 2 guards 4 of 316. Won: Old Grey Badger 48%, Hive Mother 86%, Rat King 32%, Alpha Fox 45%,
  zone 2 mini bosses 97-98%.
  User decision, told all this and offered harder zone 1 mini bosses (heroes counted): « Its fine now ». Zones 1-2 stay as in 4.20.39.
  Next, when the user asks: zones 3-10 (`tune` copies these win rates, then `wins 3 10`); packs must stay 1-6 (1-10 since 4.20.52).
- 2026-12-13, v4.20.38 (user, #40): hero level 20 = x9 strength (x2.83 before), +40% a level. Not tested (the user does). A lone level 20 guard hero will
  beat its wild guard far more often than 4.20.23's 20-64% in zones 1-2 (POWER-14).
- 2026-12-13, v4.20.37 (user: "make every pack and species to spawn from single to 6 max"): every regular species 1-6 a pack, all zones. Not tested
  (the user does). Before the next `BalanceSim tune`: it picks pack sizes itself (up to 6); the user wants 1-6 everywhere (since 4.20.52: 1-10 in zones 3-10, the tune keeps them).
- 2026-12-13, v4.20.36 (user: "i want a x3 ratio between species now"; "dont test"): x3 instead of x2, the rest as in the next line.
- 2026-12-13, v4.20.35 (user: zones 1-2, every normal species x2 the one before; elites, mini bosses and bosses untouched, the user tunes them and
  does the testing): on paper a full army of the best species beats every zone 1-2 guard 100%. Zones 3-10 only moved up with the ladder. Do not
  run `BalanceSim tune` or `wins` before the user is done with the zone 1-2 guards.
- 2026-12-13, v4.20.34 (user, #37 and #38: army heals 4 tiles around a hut, half as many night elites): run AD (48 bots): both zone 1-2 bosses
  at a median 147 min, 11 of 48 within 120 (run AC: 142, 13). Expected, nothing to tune (next line).
- 2026-12-13, user decision: « Keep them hard ». Zone 1-2 mini bosses and bosses stay as they are with #34's healing; bots under
  2 hours is no longer a goal. Pace to compare with: median 142 min, 13 of 48 within 120 (run AC, v4.20.31).
- 2026-12-12, v4.20.31 (user: hunger, 12 minutes without a kill; bosses and elites hunt, then go home): pace unchanged. Run AC (48 bots):
  both zone 1-2 bosses at a median 142 min, 13 of 48 within 120. Still broken since 4.20.29 (#34's healing in combat).
- 2026-12-12, v4.20.30 (user, #35: every wild creature heals 1% a second; too strong creatures ignore weak sides and packs): pace as in
  4.20.29. Run AB (48 bots): both zone 1-2 bosses at a median 140 min, 15 of 48 within 120. Zones 1-2 first defeat 71-78% / 58-66%.
- 2026-12-12, v4.20.29 (user, #34: wild elites, mini bosses and bosses heal 1% a second always, 10% out of combat): guards harder, see
  M91. Run AA (48 bots): both zone 1-2 bosses at a median 135 min, 13 of 48 within 120 (run Y: 100 min, 41). Rat King live at fair odds
  49 wins / 77 losses (54 / 33), Old Grey Badger 101 / 58 and 52 left (80 / 8 and 10). Under-2-hours goal broken; no tune unasked.
- 2026-12-12, v4.20.25-26 (user: spot elites stay at their stones; packs forget you 2 tiles out of reach): bots' pace unchanged, both
  zone 1-2 bosses at a median 95 and 100 min (runs X and Y, 48 bots each), 41 of 48 within 120 in both.
- 2026-12-12, v4.20.23 (user: +5% health and +5% damage a hero level, not +5% power): lone level 20 hero vs zone 1-2 guards 31-64%
  (mini bosses), 20-25% (bosses). Bots' hero growth within 5% of 4.20.21's, so run V's pace stands (not run again).
- 2026-12-12, v4.20.22 (user: hero levels, +5% power a level, x2 at level 20): lone level 20 hero vs zone 1-2 guards 24-52% (mini
  bosses) and 11-12% (bosses), was 57-82% and 38-52%. Bots' pace unchanged (run W, 48 bots: both bosses at a median 105 min).
- 2026-12-12, v4.20.21 (user: zones 1-2, « bots do it in less than 2 hours »): done, median 102 game min for both bosses (run V,
  48 bots). What worked: smaller packs (same xp a pack), guards x0.6 / x0.56, more Moles and Stags, bots no longer stuck on lake
  shores. What did not: guards alone (nobody in 150 min); elites judged at their real odds (bots weaker at 60 min).
  Next, when the user asks: tune zones 3-10 to the sandbox, then `BalanceSim wins 3 10`.
- 2026-12-07, user's answers in this session:
  - Order: 1) Spirit Bolt, 2) new ladder (+ bots hunting elites / mini bosses), 3) huts, 4) waystone rule.
  - New species: Claude proposes names and looks (all 28 bosses / mini bosses + 2 zone-10 elites), user approves.
  - Extra risk idea accepted: packs of the next species roam into the farming grounds (after the main changes,
    measured on its own). Not wanted: less healing, costlier lost fights, regen only near huts.
- Method to hit real-play targets: (a) count Rally, War Cry, Spirit Bolt in BalanceSim, tune there; (b) spot-check a
  few fights in the real engine (jn.spawn) to see how far the sim is from real play.
- Boss copy (not set by the user): extend the pattern, 2-4x the strongest mini boss copy (zone 10: strongest elite).
- Step 1 (Spirit Bolt) COMMITTED v4.15.0 (M55). Zone-2 bench ZB1-8 (old) vs ZA1-8 (new), 24 bots, 60 min: deaths
  4.5 -> 4.5 a bot, best level median 8 -> 8, zone-2 boss beaten 6 -> 9. Paper fights leave the Bolt out.
- Paper baseline PA1-16 (v4.14.2, 48 bots, 380 min): zones 40 / 52 / 27 / 26 min, zone 5 at a median 150, 48/48.
- Species proposal written: docs/NEW-SPECIES.md (sent to the user, waiting for approval).
- Step 2 (ladder) started in the same tree (separate files from the Bolt; commit the Bolt alone first):
  - Progression: STEP_FIRST 1.25 -> STEP_LAST 2.0 per zone (power), ENTRY_STEP 2; speciesRung, rungAtShare,
    shareOfRung, meanStep. Zone span ~6.2 rungs (was 9-10), total ~70 rungs (was ~93).
  - AnimalType: specials sit at their copy rung (elites top + 1..2, minis + log2 2.5 / 3.5 over the strongest elite,
    boss + log2 3); wild = fix_wild x copy, x TANK health (elite 3, mini 8, boss 10). BOSS_HP / BOSS_DMG /
    MINI_SHARE gone. Rewards at the zone's top rung. wildRung from power for all special kinds. Phoenix relative to
    the dragon (fix_tamed 0.772).
  - Spawns pick by species share (Progression.rungAtShare, spreads x meanStep); Endless boss scale from topRung;
    bestiary strength from power; BotBrain prey gap x meanStep.
  - BalanceSim rewritten: abilities in fights (War Cry at 0.5 s, Bolt at 1 s every 16 s on half a pack / always the
    special kinds, Rally under 60% army or 50% self), targets ELITE 1/2, MINI 1/3, BOSS 1/5, ENTRY 1/5 (boss copy +
    heroes), no-copy report max 5%. Heroes: elites at a mini boss; elites + minis (top 5) at the boss and the entry.
    Two-rungs-below cap dropped. tuneWild = bisection with common random numbers (400 trials).
  - First tune running (build/bench/tune1.log).
- Entry setup (user confirmed 2026-12-07): army with one boss copy AND the zone's elite / mini boss heroes
  (a player brings them); "nearly impossible" (5% or less) = the same without the copy.
- User, 2026-12-07 after the first tune: boss / mini boss copies keep stacking (each kill adds one, as today);
  packs hold at most 10 creatures ("A pack should contain 10 members max"): wild creatures get stronger than their
  tamed copies (fix_wild tuned) where a bigger pack would be needed; elite packs are exactly one elite.
- Mini boss lairs (user chose 2026-12-07): mini bosses stand only at side gates; the world has side gates for zone
  1: 1, 2: 2, 3: 1, 4: 3, 6: 1, none in 5, 7, 8, 9 (world.properties gate.N.a). A mini boss with no side gate gets
  a lair of its own in its zone (fixed spot off the road, back 5 min after a kill), so every zone 1-9 has both.
  - Done (uncommitted, goes with the ladder): WorldBuilder.placeLairs (VERSION 6, LAYOUT_VERSION stays 3; roosts
    unchanged: same RNG order), clearing radius 6, 15+ tiles from road / gates / bosses / guards / roosts.
    WorldInfo.lairs = Gates with lair=true, a == b, ids after the gates (17-27), in sideGates() after the real ones,
    so spawner / respawn / save / bots reuse the guard code. No "side gate opens" banner; world map dot until beaten.
  - Check LAIR1 (-Djn.startGuard=17): 11 lairs (zones 1, 3, 6: one; 5, 7, 8, 9: two), hive_mother spawns at 17.
- Bots and the specials (uncommitted, with the ladder):
  - BotShaman odds = sim target x (power / ref)^4, ref = refPower(z, heroes): entry level of z+1, full army of the
    zone's strongest, + heroes just unlocked (refHeroes: elites at a mini, elites + minis top 5 at the boss). Elite
    1/2, mini 1/3, boss 1/5. No paper ability factor any more (the sim targets count abilities).
  - fairOdds = 0.45+, or 0.25+ after 20 min in the zone with power flat (the old boss rule), for all three.
  - Paper: elites met at ELITES_PER_MINUTE = 0.04 x 4 (a player's rate, one per ~6 min), fought at fair odds;
    miniReady (boss unbeaten or a mini hero locked, 5 min after the last) -> farSpecialFight(nextMini). A won special
    costs 0.8 - 0.6 p of the army, joins (elite at the taming chance), a lost one kills the shaman.
  - Live: step 3b walks to the mini's side gate / lair (AdventureMode.guardSpot / guardUnit / guardRespawnLeft),
    empty 20 s -> paper fight or wait for its respawn; dangerousPack skips own-zone elites (eliteFair) and minis
    (miniReady); pickPrey takes an own-zone elite at fair odds with its army 80%+ healthy, whatever the ratio.
- SaveData.BALANCE 7.
- Tune 2 (build/bench/tune2.log, packs <= 10, elites 1-1): zone 1 packs by size (44-73%); zones 2+ all 8-10 with
  wild x1.5-x8.6 (entries x4.2-x8.6). Report shows many 0% / 100%: see Key facts (cliff). Exploders failed.
- Paper smoke SMK1 (40 min, tune-1 numbers): no exceptions, bots fight elites at 51-62% odds, win and lose some.
- User, 2026-12-07 (after tune 2): measure live luck and put it in the sim (Recommended option); exploders take
  their neighbours' strength (geometric mean of the wild health of the regular species before / after in the zone);
  shaman one-shot from level 12 -> soften: the extra strength of capped packs goes into wild health only (CSV
  wild_hp, column 21, AnimalType.wildHp), not damage; specials keep fix_wild on both stats.
- Luck test setup (code done): -Djn.fairOdds=<odds> lowers the bots' special-fight threshold (default 0.45, patience
  0.25); every live fight with an own-zone elite / mini / boss (pack on, within 7 tiles) logs
  "[LUCK] name kind id zone N ratio R odds P win|loss|left|other" (R = power / refPower at its start);
  tools/bench/luck.sh <runs> bins and fits P(win) = Phi((ln R - mu) / sigma). Sim: -Dsim.luck / -Dsim.luckShift
  multiply each fight's foes by e^N(shift, luck) (stat log; power ~ stat^1.5, so luck = sigma / 1.5). Calibration
  (duel) has no luck.
- Tune 3 done (build/bench/tune3.log, now in creatures.csv): wild health x1.4-x73 in zones 2-10 (most x2-x15;
  ice_slime x36, wyvern x73), entries x13-x38; all 6 exploders hit the bound with health only -> neighbours'
  x2.2-x15. Shaman: 6-14 hits at its level, 1-5 one level above (was 0-1). Entries with a copy 18-27%.
- First luck run (bots in start zones 1-9, fairOdds 0.05) stopped after 12 min: 0 [LUCK] lines. Bots starting
  past zone 1 were wiped at the entrance (tanky aggressive entry packs) and never reached elites.
- Bot walk-back (the bot part of #20, done now because the ladder is unplayable for bots without it):
  canFarm(z) = beats an average pack of weakestOf(z) within FIGHT_RATIO 0.7 (paper rule, Rally + War Cry, full
  health; natives(z) was wrong: Stags also live in zone 3). farmZone() = highest zone <= its own it can farm, back
  through open route gates only. wantsNextZone also needs canFarm(zone + 1). bossAgain(): its beaten boss again
  (5 min after the last defeat, fair odds) while it cannot farm the next zone: copies stack. Paper: travels to the
  grounds of farmSpecies(fz); live step 4b "walking back to zone N". gearFor (late start in zone z): army of z-1's
  strongest + heroes of z-1's elites / minis / boss + boss copies until canFarm(z) (max 8).
- Late-start bots (gearFor) find the gates behind them shut in a fresh world, so after a death they could not walk
  back (smoke WB3: stuck at the entrance). User, 2026-12-07: "Respawn with start gear" -> BotShaman.startArmy(z)
  (full army of z-1's strongest + boss copies until canFarm(z), max 8), used by gearFor and after each death while
  cutOff() (home zone > 0, back in it, gate home-1 shut). Done, not yet tested live.
- Luck run LK1-16 (all from zone 1, fairOdds 0.1, 150 min): 1060 elite wins / 36 losses, minis 13-0, bosses 4-0.
  Elites by ratio (power / refPower): 0.42-0.50 78%, 0.50-0.59 93%, 0.84-1.00 98% (sim: 50% at 1.00). Fit with
  ratio >= 0.1: even at 0.24, sigma 0.53 (ln power). Live specials are far easier than the sim at "ratio 1".
  Checked, not the cause: the sim's 240 s cap (no fight cut); abilities (the zone-1 reference has War Cry + Bolt,
  Vit 5, Lead 3, 11 creatures, level 5; LK bots after 2 h: Vit 8, Lead 4, counted in power()). The ratio metric is
  crude (linear sum of sqrt(hp) x dps, refPower without Vitality), so a constant shift from it is not trusted.
- Direct calibration instead (code done): every [LUCK] line now carries the fight's setup ("set=S:level:maxHp:hp:
  dmg:cry:bolt|M:id:maxHp:hp:dmg|H:...|F:..." before the outcome); `BalanceSim luckcal <logs>` replays each fight
  in the sim, finds its margin (ln of the foes' stat multiplier where the sim wins half) and fits
  P(live win) = 0.02 + 0.96 Phi((margin - mu) / sigma) -> -Dsim.luckShift = mu, -Dsim.luck = sigma directly.
  -Djn.luckDare=<lo>,<hi> (luckrun.sh env DARE): each bot fights specials from its own ratio (log-uniform) up, so
  fights spread over the curve. luck.sh: fixed 20% / 33% labels (were the 80% / 67% points), lapse L added.
- Luck run LD1-16 (DARE=0.12,1.2, all from zone 1, 150 min): 787 fights replayed (778 elites, 4 minis, 5 bosses).
  luckcal: live wins half where the sim's margin is -0.72, spread 0.29 (stat log): at the sim's even point live
  won 98% (354 fights). Not a cliff any more with luck: 1/2, 1/3, 1/5 ~ 20-30% of power apart.
  Cause, half: the sim's melee slots (3 + 3 x size per target): most of a big army idles around a lone elite.
  -Dsim.slotsMul 1.5 / 2 / 100 -> shift -0.45 / -0.37 / -0.35. By species (slots x100): meadow_lynx -0.11,
  hornet_queen -0.40, thornback_hare -1.39 (9 losses only). Rest unexplained (checked: venom, flyer, damage path).
- User, 2026-12-07: "Fix limit + measured rest" -> BalanceSim defaults SLOTS_MUL 2 (not the Phoenix: legends 1),
  LUCK 0.28, LUCK_SHIFT -0.37, luck only in fights with an elite / mini / zone boss, off in luckcal. Check: luckcal
  again -> shift -0.38 (as measured); probe meadow_lynx x1 now 97% (live 98%), x2 28%.
- Paper odds now the live curve: Phi(z(target) + ln(power / ref) / ODDS_SPREAD 0.5) (was target x ratio^4).
- Tune 4 done (build/bench/tune4.log, in creatures.csv; tune 3 CSV in scratchpad lk/tune3.csv): elites 44-60%,
  minis 30-41%, bosses 13-25%, entries with a copy 16-27%, without 0%; 3 copies + hero 53-98%; shaman + hero
  alone 0-1%. Wild elites ~2-3x tune 3 against their copy; regular species: 4 of 93 moved > 10-15% (noise).
- Docs done for tune 4: MECHANICS specials section + Packs wild-health ranges, README-LARGE balance targets.
- Paper P4 (48 bots, 380 min, tune 4): zone 1 left at a median 214 min (baseline PA 40), zone 3 reached by 21/48,
  zone 4 by none. Zone 1: deaths 15.5 a bot (1.3), special fights 50 a bot (2.1). Level 5 at ~55 min (PA ~40).
  Time goes into hero hunting: elites met one per ~6 min (ELITES_PER_MINUTE 0.16), fought ~33 times a bot in
  zone 1 (won ~83%), minis ~16 (won ~58%), Rat King ~5.7 (won ~51%, copies after the first). No exceptions.
  Expected by the handoff ("expect the whole game to slow down a lot", report the pace).
- Live L4 running (48 bots, 380 min, ~3 h, snapshots taken): then luckcal on its logs (shift should be ~0).
- User, 2026-12-07 after P4 (the fix for rare elites): **fixed elite spots**, like boss / mini boss spots:
  one spot per elite species (3 a zone, each always the same elite), back 5 min after a kill (like minis),
  random elites in packs kept (1 in 25 by day, 1 in 12.5 at night), clearings off the road like the lairs (past
  the zone's first quarter, on the minimap).
- v4.16.0 COMMITTED (619106d, M56; live L4 results go into the next milestone).
- Elite spots code (uncommitted, v4.17.0): WorldBuilder.placeEliteSpots (VERSION 7; 3 a zone, spot k in the k-th
  third of the way entrance -> boss past 25% by walking distance, 12-30 tiles off the road, 25 apart, cleared r 5);
  WorldInfo.eliteSpots (zone.<z>.elite.<k>); OpenWorldSpawner spotElites / spotEliteRespawnAt (spawn within 45
  tiles of a centre, 5 min after a kill); AdventureMode.spotEliteOf (zone's elites weakest first), spawnSpotElite
  (alone, boss leash), kill hooks for player and bots; SaveData run.elite.N; minimap gold squares; bots:
  BotShaman.spotEliteReady / nextSpotElite (hero locked, own 5-min timer, fair odds), paper farUpdate after the
  mini step, BotBrain step 3c (walk to the spot, fight, 20 s wait -> paper fight or later).
- WARNING: the world cache (~/.myapp/jeuNerveux/worlds/world) is shared by every run and regions are read lazily:
  never rebuild or delete it while a bench runs. Smoke ES1 rebuilt it to a first VERSION 7 (spots up to 157 tiles
  off the road) during L4. Smoke tests now use -Duser.home=<scratch> (own world cache). Shared cache deleted after
  L4 (rebuilds with the final VERSION 7 builder on the next run).
- LIVE L4 (v4.16.0, 48 bots, 380 min) = STUCK: no bot left zone 1 (2 late in zone 3); v4.14.2 left it at 48 min.
  Mini bosses are the wall: deliberate tries at paper odds >= 0.45: 3 wins, 92 army wipes, 33 broken off, 33 killed
  by "others". Bosses: never at fair odds (no mini heroes). Elites: fine-ish (>= 0.45: 1988 wins, 665 wipes/deaths).
  - Flaw 1 (luck measurement): a fight the bot left after its army was wiped (shaman escaped) was "left" and
    dropped from luckcal, so live special fights looked far easier than they are (LD: "98% won"). Relabelled L4
    (wipe = army after <= 30% of before, from [FIGHT] lines): elites 2201 wins / 1124 losses; minis 4 / 245.
    Tools: build/bench/minical/classify.awk, relabel.awk. Code now logs it live: logLuck "left" -> "loss" when the
    bot lost >= 70% of its starting army (LUCK_WIPED); "other" -> "other:<killer>".
  - Flaw 2 (sim): live bosses / minis slam (melee: 1.3 hit on 6 around, every 7 s), summon (2-3 escorts every 9 s,
    max 6, 30 s), charge again (charger: every 4 s + 0.6 blast on 3), ranged ones do NOT cleave (multi: 2 more at
    0.7). The sim had cleave for all and none of the rest. Added to BalanceSim (both sides, as live); Behaviors
    constants made public. luckcal of the 441 deliberate mini fights (old sim): margins -0.25..-0.75, live 1%.
  - luckcal on relabelled L4 (3602 fights): old sim elite -0.19 (0.35), mini +0.14 (0.18) -> no single shift;
    new sim (boss attacks) elite -0.19 (0.35), mini -0.22 (0.10, 4 wins only), all -0.17 (0.31). One shift again.
  - Open: "other" (foe killed by someone else) = 784 elite fights at >= 0.45, 776 of them after the bot's army was
    wiped (other.awk); excluded from the fit. ES4 logs the killer (other:<killer>) to see who.
- Paper P5 (elite spots, tune 4, 48 bots, 380 min): zone 1 left at 170 min (P4 214), zone 3 by 39/48 (21),
  zone 4 none; Z1 deaths 18.5 a bot; 1643 spot fights (916 won). No exceptions.
- v4.17.0 = elite spots + luck log fix + sim boss attacks (no retune). Live spot check ES4 (4 runs, 12 bots,
  120 min, home1 world) running.
- v4.17.0 COMMITTED (7b10617, M57). Not pushed.
- "other" with the army wiped -> loss too (relabel.awk, live logLuck): elites 2201 / 1791, minis 4 / 289; luckcal
  (new sim): elites -0.08 (0.38), minis -0.26 (0.04) - minis still far below the elite curve (4 wins vs ~40).
- CAUSE of the mini wall = the bots' retreat rule (fallback.awk): in chosen fights (odds >= 0.45) the bot said
  "Fall back!" in 159 of 173 mini fights; all 3 wins stayed. Elites: stayed 1501 wins / 446 not, fell back 487 /
  1424. Retreating slow creatures are caught and die without hitting back; the sim fights to the end.
  FIX (bot AI, not creatures): BotShaman.committed() - a special fight it chose at fair odds (luckChosen =
  fairOdds(luckOdds) at its start), foe alive within 12 tiles -> no fight-ratio retreat while its army stands
  (BotBrain step 1; Survive under 35% health and fleeing alone stay).
- ES4 (live spots, stopped at ~20 min): spot elites spawn (41 thornback, 35 lynx, 27 hornet appearances in 4 runs,
  spawn/despawn churn like guards), bots fight them. "other:none" = a pack despawned (World.removePack, no killer)
  -> now logged "left". "other:hornet_queen" = wild infighting.
- Luck run LE (DARE 0.12-1.2, committing bots, 48 bots from zone 1, 200 min, home1 world; luckrun.sh MORE passes
  -D options): no exceptions. Elites 103 wins / 1408 losses (bots stay weak: committed at low dare they lose their
  army often, ratios mostly 0.1-0.5), minis 0 / 24, bosses 0 / 18. Spots live: 3103 spot-elite appearances
  (spawn/despawn churn), 49 spot kills, bots walk to spots, 81 paper spot fights.
  luckcal LE (1553 fights): all kinds +0.16, spread 0.35 (elite +0.16 / 0.35; minis 0/24 all below -0.1 and bosses
  0/18 below -0.85: consistent with the elite curve). Elite bins: -0.5..-0.25 5%, -0.25..0 24% (67), 0..+0.25 54%
  (28). Only 95 fights above -0.25 (dare too low): confirm with L6's own [LUCK] lines.
- BalanceSim LUCK_SHIFT +0.16, LUCK 0.35 (was -0.37, 0.28). Tune 4 CSV saved: scratchpad lk/tune4.csv.
- Tune 5 done (build/bench/tune5.log, in creatures.csv): elites 44-57%, minis 25-44%, bosses 16-24%, entries
  with a copy 13-26%, without 0%; 3 copies + hero 49-97%; lone hero 0-3%. Wild stats vs tune 4: elites x0.59,
  minis x0.56 (melee ones x0.48-0.51: slam), bosses x0.60, regulars x0.99. fix_tamed of minis / bosses lowered
  (their copies now slam / summon in the sim). SaveData.BALANCE 8 (tamed copies take the new stats).
- Docs done for tune 5: MECHANICS tables (awk scratchpad tables.awk), luck section rewritten, retreat row;
  README-LARGE balance targets, bot step 1.
- Paper P6 (tune 5): zone 1 left at 199 min (P5 170), zone 3 by 28/48 (39); Z1 deaths 22.4. Paper odds do not
  see wild strength; tamed boss copies count less power now (fix_tamed lower), so paper got a bit slower.
- LIVE L6 (tune 5, committing bots, 48 bots, 380 min): 46/48 left zone 1 (median 252 min; L4 0/48; v4.14.2 48),
  15/48 in zone 3 (several early through a side gate a mini boss kill opened, and died there), none zone 4.
  Rat King beaten at 165-340 min. No exceptions. Live wins at fair odds (>= 0.25) vs mean paper odds: minis 56%
  vs 53% (296 / 232), bosses 50% vs 51% (219 / 221), elites 98% vs 85% (4558 / 101). luck.sh ratio fits: at the
  reference power minis ~26% (target 33%), bosses ~5% (target 20%; ratio metric crude), elites ~95% (target 50%).
  Heroes first seen in setups (mean): elites ~115-122 min, minis ~262-271, Rat King ~297; first boss fight ~157.
  -> minis / bosses on target live; elites much easier than 1/2 (per-kind luck? ask the user: harder elites = slower).
  luckcal L6 (6078 fights, normal play): minis +0.22 (0.23), bosses +0.16 (0.11) = the applied +0.16 holds;
  elites -0.19 (0.28): live elites are e^0.35 = x1.42 easier (stats) than the sim with +0.16.
- v4.18.0 = committing bots + luck log fixes + LUCK +0.16 / 0.35 + tune 5 + BALANCE 8 (M58).
- User, after v4.18.0: "the elites tuning is good for now" (no per-kind luck, elites stay easier than 1/2 live).
  "too many elites around the path": elite spots 40-60 tiles from the road in a straight line (was 12-30 grid
  steps, often on screen: the view is 16 tiles wide); random elites unchanged (user chose "Leave them").
  - WorldBuilder VERSION 8: ELITE_AWAY 40, ELITE_NEAR 60, straightAway() = chamfer 3-4 distance to the road and
    everything else (roosts, lairs, gates, bosses, guards); report adds the walking distance from the road.
    Bench world: scratchpad home2 (VERSION 8); home1 keeps VERSION 7 for v4.18.0 comparisons.
  - First build: straight 40-60 but 41-248 tiles to walk (lakes): ELITE_WALK 90 added -> all 30 spots 40-60
    straight, 45-89 to walk; rest of the build report identical to VERSION 7.
  - LIVE L7 (48 bots, 380 min) vs L6: zone 1 left 48/48 at a median 251 min (L6 46/48, 252), zone 3 24/48 (15);
    elite heroes all 48 bots, first seen ~119-131 min (L6 116-123); live spot kills 436 (L6 653; most elite wins
    are random packs, ~1300-1600 a zone-1 species); no exceptions. Two bots stood 10-15 min (77-78 stuck spells)
    on the way to the Thornback Hare spot. L8 (140 min, stuck lines now log the tile): bots stall at ~363,1430 on
    the way to spot z1 #2 (397,1368) in open meadow = packs they keep away from (avoid zones 9.5-14 tiles) in the
    zone's top grounds block navStep; long path ignores packs, so it loops. Old spot 2 stood at 352,1428.
  - Fix: BotBrain BLOCKED_SPELLS 6 (stuck spells in a row within 6 tiles, same goal) on the way to a spot elite ->
    spotEliteLater 300 s. L9 (48 bots, 380 min): zone 1 left 48/48 at a median 242 min, elite heroes 117-126 min,
    spot kills 410, no stall on the way to a spot (rule never fired), 21 side gate leaks, no errors: passes.
  - Seen, not touched: "going to its camp" stalls are larger and older (L6 43 episodes of 6+ spells, 736 spells).
- Side gate leak (user saw it 2026-12-08: a zone 3 bot with 0 bosses): every "zone 3" bot of L6 (15) and L7 (24) fled
  through the zone 1 mini boss's open side gate. Next session: docs/archive/HANDOFF-SPOTS-SIDE-GATE.md (finish L9, v4.18.1, the fix).
- v4.18.1 committed (`db3a44e`, M59, not pushed). The user approved docs/NEW-SPECIES.md (2026-12-11: "the new species
  are good").
- **Power rule (the user, 2026-12-11, issues #30, #31, #32), "should be always true":**
  - regular species: army = wild = hero; elites: army = wild = hero, the elite army copy keeps its current power,
    only the wild elite gets weaker; mini bosses: army = hero < wild; bosses: army = hero << wild (much stronger).
  - Hero growth with kills stays (user chose "Keep the growth": hero = army copy when unlocked).
  - A zone's mini bosses are weaker than its boss, wild, army and hero alike; keep the mini boss / boss win ratios
    (1 in 3, 1 in 5). #31: a zone's weakest mini boss stronger than its best elite.
  - "A full army of the best normal species should always win against elites, a full army of the worst species
    isn't even a match."
  - Today (v4.18.1 stats, wild / army power): regular x2.6 (x1.0-8.6, 83 of 93 with extra wild health), elites
    x21 (x6-46), mini bosses x8 (x4-13), bosses x5 (x2-18): regular and elite wild must drop to x1.
  - Order (user chose "Side gate first"): side gate leak fix (v4.18.2), then the power rule.
  - Rules kept in TESTS_METIERS.md (gitignored, POWER-01..12).
- Side gate fix (4.18.2, in test): BotShaman.earnedZone() = max(homeZone, zone after the furthest boss beaten); the
  live zone = min(zone it stands in, earned), same on paper arrivals, paperEscape and load (old saves). The brain then
  plays its earned zone, so it walks back by its normal goals. Logs "[BOT] X strays into zone N (earned: zone M)" /
  "is back in zone K after S s astray"; `tools/bench/stray.awk` sums them (leaks.sh now counts 0 by construction).
  SG (48 bots, 380 min, home2): 46 strays (43 into zone 3), all back, median 6 s, max 180 s; zone 1 left 45/48
  at a median 254 min (3 left = run SG11: two rivals stuck at a rock 20 tiles from the start camp all run, "going to
  its camp", 1200 spells); zone 2 deaths 6.5 a bot (L9 3.4: its zone 3 deaths now count in zone 2, total similar).
  No errors: passes, committed v4.18.2 (M60).
- Power rule, elites (2026-12-11): asked about "a full army of the worst species isn't even a match", the user chose
  "The weak army should lose". My first estimate (even the weakest army wins) was wrong: a zone's ladder spans x11-x69
  in power (zone 1: mouse 38, mole 2318; elite copies 5014-12530). Full army ~ N^1.5 x one creature (N = 8 + 4 x zone
  index at the exit level): with wild elite = copy, the weakest species's army has 0.07-0.45x the best elite in zones
  1-5 (loses), but from zone 6 big armies (28-44) reach 1-5x the weaker elites: check in BalanceSim, report to the user.
  Mini boss / boss copies and wild unchanged -> their win ratios stay (attacking armies unchanged). Stat power (no boss
  abilities) cannot judge #31 or boss << wild: use BalanceSim fights.
- Wild = copy built (4.19.0): AnimalType.place, regular + elite base wild = base tamed; creatures.csv fix_wild =
  fix_tamed, wild_hp empty for them; BalanceSim tune keeps it (tuneGuards for minis / bosses only, mode tuneguards).
  Sim (build/sim/report-before.txt vs report-after.txt): species inside zone 55% -> 95% mean (zone 1 unchanged);
  elites vs strongest army 100%, vs weakest army 18-44% zone 1, 3-65% zone 2, mostly 51-100% from zone 3; minis
  33 -> 36%; bosses 16-24% same; next zone's weakest 100% with or without the boss copy (was 13-26% / 0%).
  elitewindow (build/sim/elitewindow.txt): both elite rules hold between x0.9 and x12 the copy (zone 1 x1.15-3.1),
  never for Lava Drake and Kobold Warlord -> conflicts with "wild = copy" for elites. Asked which gives way.
- User, 2026-12-11: "Make me a complete tool that i can use in game while debugging that allows me to tune in game
  the health, strength of species and number per pack, along with each variant for wild, heroe and army".
  Built: game/Tuning.java (6 multipliers + pack, tuning.csv, rescales live units, logs [TUNING]), AnimalType.heroHp /
  heroDmg (roster, bots, bestiary, sim), debug panel Tune tab. Tested with two scripted sessions (TUNE-01..04 ✅).
  Committed v4.19.0 (M61, not pushed). Next: the user tunes zones 1-2 by hand; then a live bot pace run.
- User, 2026-12-11: "I will use the zones 1-2 as a tuning sanbox : the zones 1-2 tuning is mine and should not be
  affected by the automatic tuning. Then the auto tuning should use the same difficulty slope as the one in zones 1-2".
  Choices: "Same win rates" (same fight, same place in a zone), "Their average" (zones 1 and 2), elites in zones 3-10
  "Move all three together" (wild = copy = hero, the copy may change), elite aim "The weakest army's rate".
  Built (BalanceSim): Tuning.onBelowZone (hand tuning of zones 1-2 stays on while tuning, later zones off);
  tune / tuneguards skip zones 1-2; Slope = measureSlope() at 400 fights: inside curves {place, win} per sandbox zone
  (place = index / (n-1) among natives, the weakest left out), elite weak-army rate per rank, mini per rank (by rung),
  boss, zone 2 entrance; insideTarget = curves read at the place and averaged; elites: tuneWild on the wild elite
  vs a full army of the weakest species, then fix_tamed x s and fix_wild = fix_tamed; targets clamped 1-99%.
  Report: Target columns. Tune tab: "(zone N kind, sandbox / auto tuned)" and a hint.
  Run tune1 (scratch copy of creatures.csv, no hand tuning; scratchpad/tune1/tune.log): sandbox rows untouched (31),
  targets inside 68-85% (zone 1 ~50%, untuned zone 2 ~100%), elites 60/50/11%, minis 36/33%, boss 23%, entry 100%.
  Results: minis / bosses within 2-8 points, elites within 6, but EVERY inside species of zones 3-10 at 100% (packs
  8-10, wild = copy: 10 creatures cannot hold against armies of 20-51); elite copies x1.1-8 fix = x4-120 the zone's
  strongest species, above the zone's mini bosses (#31 broken) and in zones 4, 6, 8-10 above the boss copy. Not
  applied to the project CSV. Asked the user (regular species knob; elite cap).
  User: « Leave them easier » (packs ≤10, wild = copy kept); « Élites are no longer better than the best specie per
  zone : they are strong but not stronger then the best specie ». Done: ladder ELITE_COPY 0.5-1 (was 2-4),
  SPECIAL_ANCHOR 4 keeps mini bosses / bosses where they were; tune caps elites at 0.99 the best species' power.
  Run tune2 (copy): elites zones 3-10 x0.8-1.0, the weakest army wins 89-100% (sandbox 100/100/91%); the sandbox's
  mini bosses / bosses fell (weaker elite heroes): zone 1 3% / 13% / Rat King 9%, zone 2 21% / 13% / 10% (were
  ~36 / 33 / 23); zones 3-10 follow them (minis 6-18%, bosses 7-15%). Meadow Lynx (zone 1) x1.4 the best species.
  User: « Tune them back once » (zones 1-2 mini bosses / bosses to 1 in 3 / 1 in 5, once; BalanceSim sandboxguards)
  and Meadow Lynx « I'll tune it by hand ». Run tune3 = sandboxguards + tune (copy): zones 1-2 guards back to
  29-35% / 18-24%, only their 6 fix_wild changed; zones 3-10 minis 28-45% (33-35), bosses 19-27% (23), elites 96-100%,
  species 100%. Lone hero after 3000 defeats now 11-13% at zone 1 minis (was ≤2%): reported. Applied to the project CSV,
  SaveData.BALANCE 9; 40 s autopilot clean. Committed as v4.20.0 (M62, 1827cfe), not pushed.

## Test setup
- Build: `export JAVA_HOME="C:/Program Files/JetBrains/IntelliJ IDEA 2025.3/jbr" && ./gradlew classes -q`.
- Paper full: `ZONE=10 tools/bench/batch.sh PA paper 380 16` (48 bots, ~45 wall min). Live full: `real`, ~3 h.
- Zone-2 bench: `EXTRA=-Djn.botStartZones=2,2,2 ZONE=10 tools/bench/batch.sh <P> real 60 8` (24 bots), `bench.sh`.
- Compare: `tools/bench/zones.sh -v <runs>`, `pw.sh <runs>`. Logs in build/bench/logs.

## Key facts
- Live baseline v4.14.2 (48 bots, 380 min): zones 48 / 73 / 64 / 66 min, zone 5 at a median 259, all by 308.
  Deaths a bot per zone 0.6 / 4.5 / 2.2 / 1.2.
- Paper v4.13.0: zones 39 / 51 / 27 / 26, zone 5 at a median 153.
- Spirit Bolt sizes: shaman health at level L = 100 x rungMul(rung of L-1) x (1 + 0.12 Vitality); a skirmisher of the
  rung met at L has 40 x rungMul(rung of L) = 2.5 rungs more (x3.17). So the new Bolt = ~8% of that skirmisher's
  health without Vitality (old: 8% + 48 flat), and ~0.3% of a boss (old 2%). Stronger when over-levelled.
- Bots starting in zone 2 get campRank(u, 0) of every upgrade: 320 essence buys the Spirit Bolt (300).
- CLIFF (tune 2 probes, `-Dsim.from/to/step probe <id>`): a sim fight's win rate goes ~100% -> ~0% within +-5-15%
  of foe strength (zone 1 elite Meadow Lynx: x0.92 72%, x0.98 57%, x1.05 31%, x1.12 2%; zone 5 boss: x0.92 58%,
  x0.98 24%, x1.05 0%; capped regulars: x0.99 100%, x1.39 0%). Big armies + <= 10 foes = little luck. So the sim's
  1/2, 1/3, 1/5 are a few % of strength apart; the report's 0% / 100% rows are the even point +- rounding.
- Exploders (wild ones die in their blast, <= 4 targets each): 8-10 of them cannot beat a big army at any
  strength: spore_imp, fire_beetle, kobold_bomber tuned to x12472 (search bound). Wisp (zone 3, small army) can.
- Copies stack: "with 3 copies and its hero" 100% for every mini boss and boss (user keeps it).
- Shaman table: from level 12, a creature one level above needs 0-1 hits on the shaman (capped packs = each
  creature much stronger).

## What works

## What didn't work

## Untested ideas
- Next-species packs roaming into the farming grounds (user said yes; after the main changes).
