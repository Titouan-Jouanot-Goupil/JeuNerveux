# Handoff: elite spots off the road, side gate leak, finish the tests (2026-12-08)

A brief for a new Claude session. Read it first, then FEATURE-DIFFICULTY.md ("Current state", last entries).

## Starter prompt (copy into the new session)

> Read HANDOFF-SPOTS-SIDE-GATE.md first. Steps 1 and 2 are done (v4.18.1, v4.18.2). Settle the power rule with me
> (FEATURE-DIFFICULTY.md "Power rule"), then apply it. Ask me before deciding anything new.

## Where things stand
- **Pushed:** v4.18.0 (`136daa8`) is on origin/master. GitHub issues: #24 closed; progress comments on #17
  (elites) and #20 (waystone start), both still open.
- **Committed, not pushed: v4.18.1 (M59, Step 1) and v4.18.2 (M60, Step 2: bots play the zone they earned,
  `BotShaman.earnedZone()`, run SG: 46 strays all back within 3 minutes).** v4.18.1 holds:
  - `WorldBuilder` VERSION 8 (LAYOUT_VERSION stays 3): elite spots **40-60 tiles from the road** in a straight line
    (`ELITE_AWAY` 40, `ELITE_NEAR` 60, `straightAway()` = chamfer 3-4 distance to the road and everything else:
    roosts, lairs, gates, bosses, guards) and **at most 90 tiles to walk** from the road (`ELITE_WALK`,
    `roadWalk()`). The build report shows both distances. All 30 spots: 40-60 straight, 45-89 to walk; the rest of
    the report is identical to VERSION 7.
  - `BotBrain`: `[ROAD]` stuck lines log the bot's tile, its goal's tile and the long path's end. New rule: 6 stuck
    spells in a row (10 s each, within 6 tiles, same goal) on the way to a spot elite -> that elite later
    (`BLOCKED_SPELLS` 6, `SPOT_BLOCKED_WAIT` 300 s, logged "[ROAD] <bot> ... blocked on the way to <elite>").
  - Docs: MECHANICS (elite row), README-LARGE (elites, bot step 5), FEATURE-DIFFICULTY (current state).
  - `tools/bench`: new `spots.awk`, `elitehero.awk`, `stuck.awk`, `leaks.sh`, `Dump.java` (headers say how to run).
- **Test L9 (done, results in Step 1):** 48 live bots, 380 game min, world VERSION 8, with the blocked rule.
  Logs `build/bench/logs/L91..L916.log`: the baseline for Step 2.

## The user's decisions in the last session
- "the elites tuning is good for now": no elite retune (live elites stay easier than the 1-in-2 target).
- "there is too many elites around the path, make them have their spots further from the road": the user chose
  **40-60 tiles** (out of sight: the screen is 16 tiles wide) and to **leave random elites as they are** (1 pack in
  25 by day, 1 in 12.5 at night; in the live tests about 4 random elite packs a minute a run).
- Side gate leak: the user asked for this handoff "to fix this and finish the tests / tuning". The fix Claude
  proposed: **a bot that ends up in a zone it has not earned walks back through the gate to its own zone** (bots
  only; the player's side gates stay as they are). Anything beyond that (e.g. bots never crossing such a gate):
  ask the user first.

## Step 1 (done, committed v4.18.1): the elite spot check
Compare L9 with L7 (same world, no blocked rule) and L6 (v4.18.0, old spots):
```
tools/bench/zones.sh L9{1..16}                  # zone 1 pace, deaths, where the time goes
gawk -f tools/bench/spots.awk build/bench/logs/L9{1..16}.log
gawk -f tools/bench/elitehero.awk build/bench/logs/L9{1..16}.log | sort
gawk -f tools/bench/stuck.awk build/bench/logs/L9{1..16}.log
tools/bench/leaks.sh L9{1..16} | tail -1
grep -c Exception build/bench/logs/L9{1..16}.log | grep -v ":0"
```
| | L6 (v4.18.0) | L7 (spots 40-60) | L9 (+ blocked rule) |
|---|---|---|---|
| Left zone 1 | 46/48, median 252 min | 48/48, median 251 min | 48/48, median 242 min |
| Live spot elite kills | 653 | 436 | 410 |
| Zone 1 elite heroes, first seen (all 48 bots) | 116-123 min | 119-131 min | 117-126 min |
| Stalls of 6+ spells on the way to a spot | none | 5 (2 bots, 153 spells: Thornback Hare) | none ("blocked" never fired) |
| "going to its camp" stalls of 6+ spells | 40 (713 spells) | 33 (523 spells) | 33 (510 spells) |
| Side gate leaks (zone 3 without the zone 2 boss) | 15 | 24 | 21 |
| Errors | none | none | none |

**L9 passes (2026-12-08), committed as v4.18.1.** The blocked rule never had to act in L9 (no
stall on the way to a spot this time), so it is untested live but harmless. Zone 2 deaths 3.4 a bot (L7 2.4):
more time in zone 2 (3640 bot-minutes against 2958), about the same per minute.

- L8 (140 min, tiles logged) showed why bots stall: at about 363,1430 on the way to zone 1 spot #2 (397,1368) in
  open meadow (`Dump.java` shows no wall). Packs a bot keeps away from (`BotBrain.dangerousPack` avoid zones,
  9.5-14 tiles) fill the zone's top grounds; `navStep` refuses steps toward them, the long path ignores them, so it
  loops. The old spot #2 stood at 352,1428, right where they now stop.
- M59 (v4.18.1) has these checks and corrects the "zone 3" count of M58: those bots were side gate leaks.

## Step 2 (done, committed v4.18.2, M60): the side gate leak
- **Symptom** (run L915, bot Nyx): fighting the Old Grey Badger, the zone 1 mini boss at the side gate into zone 3,
  it lost its army ("Fall back!", log line ~15129), fled through the open side gate, and from then on counted zone
  3 as its zone: no boss beaten, level 6, "heading to the Leech grounds" 240 tiles away, stuck again and again
  (`[ROAD] Nyx ... zone 3 stuck at 599,1354 ...`), losing its army each time (4 deaths by 205 min). The user saw it
  on the leaderboard: zone 3, 0 bosses, low power.
- **Every** zone 3 bot in L6 (15), L7 (24) and L9 (21) got there without the zone 2 boss (`tools/bench/leaks.sh`);
  in L9, 19 of 21 reached zone 3 before zone 2. The gate: world gate 16 joins zones 1 and 3 (guard at 570,1380).
- **Where:** `BotShaman` sets `zone = adv.zoneAt(x, y)` whenever its live unit stands in another zone (around line
  1112; the paper walk at ~1354 and `paperEscape` do the same). Side gates are shared and open for good once a mini
  boss falls (the user's rule: never per shaman). `farmZone()` only walks back down through main gates
  (`isGateOpen(z - 1)`). `BotBrain` step 4b walks back to farm the zone before; `nearestCamp()` uses
  `bossBeaten` / `homeZone`.
- **Fix to build:** its earned zone = the highest z with `bossBeaten[z - 1]` (or its `homeZone`, or 0). Standing
  in a higher zone, it walks back to the nearest open gate tile into its earned zone and through it (goal text
  "walking back to zone N"), and its decisions (farming, specials, travel) use the earned zone meanwhile. Check
  saves (`zone` / `home` keys) and paper bots too. Do not change the player.
- **Check:** a full live run (48 bots, 380 min, own world cache; compare with L9): `leaks.sh` 0 (a bot may still step in, but not
  stay: look at time spent in an unearned zone), zone 1 pace, deaths a bot, no errors. Then commit v4.18.2 (M60).

## Step 3: report, then what comes next
- Report the pace plainly: live zone 1 about 4 hours (v4.14.2: 48 minutes); no bot beat the zone 2 boss within
  380 min in L6 or L7. The handoff for the difficulty work expected a big slowdown; the user decides.
- The user's standing rule after a balance change: "retune, keep pace". These two changes are not balance changes.
- **Next: the power rule** (the user, 2026-12-11, issues #30-#32, FEATURE-DIFFICULTY.md "Power rule"): regular species
  and elites wild = army copy = hero (the elite copy keeps its power), mini bosses army < wild, bosses army << wild,
  mini bosses weaker than their boss, keep the mini boss / boss win ratios. The user approved docs/NEW-SPECIES.md.
- Then, in the agreed order (ask the user before each): camp huts heal 10%/s within 2 tiles, bots too (#11); start
  at a waystone with the Companions only, bots walk back (#20, its bot part is done); new species after the user
  approves docs/NEW-SPECIES.md (zone 10 gets 5 elites: `ELITE_SPOTS` may need 5 there); next-species packs roaming
  into the farming grounds.
- Seen, not touched: bots stall on the way to their camp more than anywhere else (table above).

## Test setup
- Build: `export JAVA_HOME="C:/Program Files/JetBrains/IntelliJ IDEA 2025.3/jbr" && ./gradlew classes -q`.
- Live full run: `ZONE=10 EXTRA="-Duser.home=$H" tools/bench/batch.sh <P> real 380 16 > build/bench/batch-<P>.log 2>&1`
  (48 bots, about 95 wall minutes with 16 at once). `$H` = an own home folder with its own world cache. L7-L9 used
  `C:/Users/Pc/AppData/Local/Temp/claude/s/774889309504/scratchpad/home2` (VERSION 8) and L6 `.../home1`
  (VERSION 7); that scratchpad may be gone. For a new `$H` (e.g. `build/bench/home`), build the world first with
  ONE short run (`ZONE=10 EXTRA="-Duser.home=$H" tools/bench/pace.sh WB real 2`), never 16 at once on an empty
  cache, and never delete or rebuild a cache while runs use it.
- Stuck bots: `[ROAD]` lines give the tile; `tools/bench/Dump.java` prints the tiles around it.
- Waiting: foreground sleep is blocked; run long jobs in the background.

## Workflow and rules (the user's)
- Commit each kept change as `vX.Y.Z feat: - item - item`, ending with the Co-Authored-By line; MILESTONES row and
  section with "Checks:" (newest section first); bump build.gradle; update READMEs / MECHANICS;
  `./gradlew jar -q`, `git mv` the old root jar to the new name, then copy the new one from build/libs.
- Ask before pushing. Ask before deciding anything new. Ask before installing any SDK (use IntelliJ's JBR 21).
- Tests always with `-Djn.saves=<folder>` (pace.sh does it); the real saves are in ~/.myapp/jeuNerveux/saves.
- Never make a boss or mini boss stronger after each defeat. A far over-levelled shaman with a lone hero may still
  beat a boss. Optimisation never changes gameplay. Shaman health stays one level late; level 1 health stays 100.
  The shaman kites only when alone and stays behind its army. Ask before adding achievements. Side gates stay
  shared (opened by anyone, for everyone).
- Keep the user's email and personal details out of anything sent outside.
- Many Java files are CRLF: use the Edit tool, not sed, for multi-line edits. No Python: use gawk or Java.
