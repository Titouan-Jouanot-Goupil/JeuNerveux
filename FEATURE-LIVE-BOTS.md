# FEATURE: live bots grow like paper bots (v4.11.0)

## Goal
- Live bots (real units, `BotBrain`) grow at roughly the paper pace (`BotShaman.farUpdate`).
- Live bots can beat the Rat King.
- New-game option "full reality": bots always live (`bots.alwaysReal`).
- Rule: optimisation never changes gameplay (no fewer packs, no smaller rings for bots).

## Current state
- User decision (latest): target the USER's pace for both: about 90K at 30 min, Rat King around 40 min.
- Paper slowed (done, 0.9). v4.11.0 committed as a first step; live bots still behind (median about 4K at 30 min).
- Committed in v4.11.0. Test logs kept (autopilot only): [BOT] tamed/lost, [DEATH], [LOST], [TRACE].
- At ship: link this file from README-LARGE, commit it with v4.11.0.

## Test setup
- `scratchpad/pace.sh <name> real|paper`: 30 game minutes at `jn.speed=6`, KIND/HONORABLE/VENGEFUL in zone 1, god
  player sent to zone 6 at t=5 s (World tab), log every 30 s. `table.sh <name>` prints the pace table.
- Paper reference (paper1): 33K at 5 min, 190K at 10, 200K at 15-20 (moles), zone 2 at 25, 1.1M at 30.
- Human reference (the user): 90K at 30 min, Rat King at about 39 min.

## Done and working
- Engine: `SpatialGrid` has one window per centre (merged when close). `World.centres` = player + live bots.
  `OpenWorldSpawner` spawns and despawns around every centre, with the same density; bosses and guards appear near any
  centre. `RegionTiles.MAX_CACHED` 240. 3 live bots: 60 FPS, worst frame 14 ms for 4 steps.
- `BotShaman.playMode()`: auto / real / paper (`-Djn.botsMode`), and `adv.botsAlwaysReal` from the save.
- Rivals screen toggle "Rivals far from you: played on paper / full reality".
- `GameCanvas.SPEED` (`-Djn.speed`, dev only): N fixed steps per frame. 30 game minutes in about 5 wall minutes.
- Bot dash (`BotShaman.dashTimer`): 3.2 times the speed for 0.2 s, unhurt (`World.damage`); used when caught.
- Diplomacy: no attack or challenge from a bot with no army.
- `[DEATH]` debug line (goal, camp distance, power, threat): TEMPORARY, remove before shipping.

## Tried, and why it did or didn't work
- Baseline live: level 2 and about 1K power at 30 min. Resting 45% of the time, because its shaman walked into melee.
- Prey limit = paper `FARM_RATIO` 1.4 × `power()` → worse. Paper wins 1.4× packs for free, live loses them.
- Test flaw: the idle god player at the camp pulled packs there, and fleeing bots died at the camp. Fixed by sending
  the player to zone 6.
- Fleeing bot stopped at the camp and was caught → it now keeps running away from the pack (shaman 215 against rats 115).
- Lone hunting within 18 tiles of camp → no prey at all (packs spawn 24+ tiles from every centre, the bot included).
  Reverted.
- Danger = any aggressive pack within 9 tiles → 70% of the time "avoiding Rat". Now: within 6.5 tiles, or chasing it
  within 12.
- live5: 225 kills by one bot (paper about 450), still level 2. It only kills mice and rats; heroes deployed (rat,
  mouse, sparrow); ranks low.

## Key facts measured
- Shaman: 100 hp, 12 damage every 0.6 s (20 dps). Rat pack: 4.5 × 55 hp, 10 dps each. A lone shaman takes about
  350 damage per rat pack, so it can never win; against mice it takes about 50.
- The zone 1 ladder: each species about 2× the last (mouse 39, rat 77, sparrow 147, frog 281, bee 484, rabbit 1.1K,
  squirrel 2K, hedgehog 3K, beetle 6K, mole 16.6K tamed power).
- Lanchester check (Σhp × Σdps): an army of 3 mice + rat + sparrow + shaman ≈ 23K. Rat pack 11.6K (wins), sparrow pack
  22K (coin flip), frog pack 44K (loses). Power ratio 1.4 lets in fights at Lanchester ×1.5 = lost live.
- The army heals only with Rally: live attrition, paper has none.
- Level xp halves per level above the creature (`XP_BELOW_LEVEL` 0.5): mice and rats give almost nothing at level 2+.

## In progress: one fight rule for paper and live
- `BotShaman.fightRatio` = (their Σhp × Σdps) / (ours). Under 1 we win; our hp lost ≈ 1 - √(1 - r).
- Take the strongest pack with r ≤ `FIGHT_RATIO` 0.7 (about 45% hp lost), on paper and live.
- Paper loses creatures by that loss (each stored creature dies with chance loss × 0.5; heroes respawn).
- Live: current hp of its units against the pack and its neighbours within 7 tiles. Danger: a pack with r > 1 close
  or chasing. Retreat: what is near gives r > 1.2.
- Expect paper to slow down toward the human pace, then compare.

## Results of the shared rule
- paper2 (Lanchester + losses): still 185K at 10 min, 1.1M at 20. Paper armies fight at full health every time.
- live6: no better (army 0-3). live7 (Rally at 85%, rest while the army is under 60%): no better, 15 deaths.
- Trace (`-Djn.botTrace`, bot 0, every second): it hunts mice next to rat packs, and the rats kill its one or two mice.
  Alone it can never win a rat fight standing still.
- The user killed 60 rats in the first 5 minutes ALONE (slot6 `hero.kills.RAT=60`): a human kites. Backing away at
  the rats' speed (115 against the shaman's 215) keeps only the front rat in reach while the auto-attack keeps hitting.
- Next: kiting in `BotBrain.move`, every frame (not every 0.4 s think).

## Kiting and grounds
- live8 (kiting in `BotBrain.kite`): best bot 500 kills, 8 sparrows, level 3; 10 deaths. Better.
- Species live along the road (`AdventureMode.pickType`: target rung = base + road progress × zone size). Paper ignores
  geography. Live bots stayed in the mouse/rat area.
- live9 (`AdventureMode.groundsOf` + "heading to the X grounds" when the prey is 1.5+ rungs under `farmSpecies`):
  4 deaths, one bot with frogs and bees; power still about 1K at 30 min.
- Counters (15 min): tamed about 30, lost about 20 per bot. Kill rate about 11 a minute (paper 3.2 packs ≈ 14 a minute).
- Level is the wall: level 2→3 needs 556 xp, a rat gives 1.75 at level 2. Paper reaches level 4 by 10 min on stronger
  species.
- The user's slot6 is gone from the real saves (not touched by any test: every run uses `-Djn.saves`).

## Not tested / ideas
- Pick prey by a Lanchester estimate (Σhp × Σdps of my side against the pack and its neighbours), with ratio ≤ 0.6.
- Fight from range: the shaman behind the army; Rally on cooldown when the army is hurt.
- Heroes are permanent (they respawn): weight them; a growing rat hero.
- Paper too fast against a human (190K at 10 min against 90K at 30). Once live is decent, tune paper to live.
- Live pace may need the bot to swap creatures for stronger ones more eagerly.

## Session 2026-12-04 (b): escape, kiting fights, live ratio
- Test tools recreated in the scratchpad: `pace.sh <name> real|paper [minutes]` (env `SPEED`, `EXTRA` for -D flags),
  `table.sh <name>`. The player is sent away by `-Djn.autopilot.zone=6` (AutoPilot, dev only) instead of clicks.
- `-Djn.botTrace=<bot index>` (was bot 0 only), every think while its health is under 60%, with position and goal.
- Baseline (liveA, 30 min): 17 deaths for 3 bots, each death a full reset to level 1 (`die`/`respawnAt`). Power 1-4K.
- Death traces: the lone shaman stuck against a wall for 2 s (position frozen, goal behind the wall) and turning back
  and forth between two packs. Rats only caught it then (rat 115, shaman 215).
- Fix: `BotBrain.escapePoint`: 24 directions scored by open ground (8 tiles, body width), danger of every hostile within
  10 tiles (chasing and aggressive ones count fully), a camp pull and a bonus for keeping its direction. Used by
  retreat and avoid. Deaths about 15 → 4-5 per 15 minutes for 3 bots.
- Kiting fights (`BotBrain.Foes`): alone and above half health, a pack it can kite (melee/flyers slower than 92% of the
  shaman, no boss) counts as `KITE_SHARE` 0.4 of its strongest member's dps. Small gain.
- `LIVE_FIGHT_RATIO` (`-Djn.liveRatio`, default 0.4) for live prey and grounds: 0.25 / 0.4 / 0.55 all give 0.3-3K at
  15 min. Noise dominates; the ratio is not the wall.
- `[LOST]` debug line (TEMPORARY): army creatures die to rats, 41 while fighting and 21 while retreating out of 77. A
  mouse army cannot beat the aggressive rat packs that come to it.
- Paper: `-Djn.farPacks` (default 3.2) to tune the paper pace.
- Paper pace: `FAR_PACKS_PER_MINUTE` 3.2 → 0.9. Runs (45-50 min, 3 bots each): 1.3 → 55-184K at 20 min, first Rat
  King win at 24 (too fast); 1.0 → 42-184K at 25, tries from 25 min; 0.9 (twice) → 35-88K at 30 min, 150-190K at 35-45,
  first win at 33 min in one run, none by 50 in the other. Rat King tries start with the 20-minute rule (25% odds).
- Live after escape + kiting, against paper 0.9 (30 min, 2 runs): L1 20-24K at level 4 for two bots (one at 264 after a
  death), L2 1.5-10K. Deaths 5-6 per run (was 17). Live now within ×0.2-0.5 of paper at 30 min in good runs.

## Current state (end of session b)
- Paper slowed to the human pace (done, 0.9). Live much better but still behind; no live Rat King win yet.
- Next for live: the rat packs wipe mouse armies (fights and retreats). Ideas: the shaman kites while its army fights;
  do not tame mice once rats are in reach; retreat with the army ahead of the shaman; weight heroes.
- Temporary debug still in: [DEATH], [LOST], dbgTamed/dbgLost, [TRACE], `jn.liveRatio`, `jn.farPacks` (keep the
  last two as dev switches or fold into constants), `[BOT] player lv` line.

## Session c (2026-12-05): spawns, rest, ratio, kiting rule
- User's tries: mouse spawn weight 4 → 8 (creatures.csv), rat packs 4-5 → 2-6. M1/M2: 2-3 deaths a run (was 5-6),
  30 min: 39K / 12K / 4K and 20K / 19K / 19K. Kept.
- Rest longer (army 0.8 → 0.95, 0.7 → 0.9): froze first (Rally only under 85%, so resting above that never ended;
  fixed: Rally fires up to REST_UNTIL + 5%). After the fix still no better (1-33K, more waiting). Kept 0.6 / 0.75
  (`-Djn.restBelow`, `-Djn.restUntil` for tests).
- Live fight ratio 0.55 and 0.7 (2 runs each): peaks up to 54K but 8-10 deaths a run. Kept 0.4.
- Time of a traced bot over 30 min: fighting 35%, walking to prey 26%, heading to grounds 8-15%, retreating 6-16%,
  resting 2-8%.
- User rule: the shaman never kites while it has an army (only alone). K1-K3: 30-min median about 4K, the same as the
  traced runs with kiting (median 4.3K). M1/M2 were lucky runs.
- Deaths (K runs, 18): 15 with army 0 while fleeing or retreating (army wiped, then the shaman), 3 while fighting.
  Killers: rats 7, sparrows 4, Hornet Queen 2, a rival 2.
- Retreat earlier (`-Djn.retreatAt` 0.85, default 1.2): no better (3-7 deaths, 1-30K). Kept 1.2.
- Run-to-run noise is large (one bot 27K, another 0.4K in the same config): 3 runs of 3 bots are needed per idea.
