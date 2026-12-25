# FEATURE: live bots grow like paper bots (v4.11.0 - v4.11.1), then zone 1 to zone 5 (after v4.12.0)

## Goal 2 (2026-12-05): zone 1 to zone 5
- User: a live bot grows from zone 1 (the player's start) to zone 5, aiming at 30-40 game min a zone, at most 50
  min in any zone before it reaches the next. Finish line (user's choice): reach zone 5 (beat bosses 1-4), so by
  200 game min.
- USER (2026-12-05, after v4.14.0): the limit is now **90 min a zone** (was 50): reach zone 5 by 360 game min. Full
  tests must run 380 min.
- Order (user): test paper bots first; commit any paper change before the live test. If live bots fall short: keep
  tuning the live brain until they make it (user's choice), a milestone commit per kept change.
- Test: `ZONE=10 pace.sh <name> paper|real 220` (god player sent to zone 10, out of the bots' way), 16 runs x 3
  bots (KIND/HONORABLE/VENGEFUL, zone 1). `zones.sh [-v] <runs>`: minute each bot reached zones 2-5 and beat bosses
  1-4, median minutes per zone (enter->boss, boss->leave), bots in zone 5 by 200 / 220 min, goal shares per zone.
- Paper rules (code): boss tried at odds >= 45%, or >= 25% after 20 min in the zone; it travels on once its own boss
  is beaten and it is at least level 4 / 8 / 12 / 16 (`wantsNextZone`).
- ZP1-16 (paper, v4.12.0, 48 bots): FAR too slow. Zone 2 reached at a median 60 min (boss 1 at 59), zone 3 by 21/48
  (135-215 min), zone 4 by none. Two causes:
  - Zone 1: tries the Rat King at 25-40% odds after 20 min; a loss = death = back to level 1, no army, about 20 min
    to rebuild (`respawnAt`), so 2-3 tries.
  - Zone 2+: a ladder wall. Lanchester ratio of a full army of the rung below (expected size, `expectedArmy`) vs the
    next rung's average pack: zone 1 0.30-0.63 (climbable at 0.7), zones 2-4 often 0.9-1.7 (sprite -> goblin
    archer 1.33, scarab -> camel 1.68, swamp witch -> wisp 6.9). BalanceSim balances each rung to a coin flip with
    behaviours, Lanchester sees 1+. Paper bots sat 80-110 min at 1.4M with 12 sprites, level 6 (xp falls off, so
    no levels) until a Leadership rank let them through. Live bots (ratio 0.6) will hit the same walls.
- Live fights use Rally (+25% army health, every 30 s) and War Cry (x1.5 damage x1.2 speed for 6 s, every 40 s:
  x1.8 at a fight's start); paper fights, paper boss odds and BalanceSim leave them out. Live bots won 7/7 Rat King
  fights in AU/CF (at 70-205K), paper odds there: 1-47%.
- Paper boss odds = BalanceSim first defeats (full army of the strongest: Rat King 31%, Alpha Fox 15%, Bog Hydra
  20%, Sand Wyrm 47%); the user chose 25% for that (without abilities).
- Test switches (BotShaman, paper only: `unit == null`): `jn.paperAbilities` (paper fights: health x1.25, damage x
  War Cry over a 10 s fight = x1.48 once bought), `jn.bossAbilities` (paper boss odds: power x √1.25 x War Cry over
  30 s = x1.30), `jn.paperWarCry` (purchase weight, live 4, paper 1.1).
- PA1-12 (paper fights with abilities, War Cry weight 4, 36 bots): zone 3 by all (median 140), zone 4 22/36, zone 5
  4/36; zones 53 / 65 / 78 min. The ladder climbs; boss luck dominates (one bot lost 7 Rat King fights, 26-60%).
- PB1-12 (PA + boss odds with abilities, 36 bots): zone 5 by 35/36 (median 182, 32 by 200 min); zones 38 / 52 / 39
  / 46 min (zone 2: 43 to the boss, 9 waiting for level 8). Deaths 1-1.6 per zone.
- Live fight lengths (AU/CF [FIGHT], 11K fights): median 5 s, real fights (r > 0.3) 7 s, p75 11; Rat King fights
  20-35 s. So the farm fight length is 7 s (War Cry x1.69), boss 30 s (x1.16).
- Folded in (paper only, no switch): abilities in paper fights (7 s) and paper boss odds (30 s), War Cry weight 4.
- PC1-16 (folded, no flags, 48 bots): zone 5 by 48/48 (median 153, all by 200); zones 38 / 54 / 26 / 27 min.
  Zone 1 paper composite 32K (106K at 30 min; was 16.6K). Zone 2 still over: a sprite plateau at level 5 (army
  10, 1.1M) for 16-24 min until level 6 unlocks goblin archers, then 12-16 min to stags and the boss; then 8 min
  waiting for level 8 after the Alpha Fox (won at level 7). Zone 2 per bot: 28-93 min.
- PD1-12 (`jn.levelGate=2`: also goes on a level lower once its army is full again; shared with live): zone 2
  boss->leave 8 -> 4 min; zones 40 / 48 / 28 / 29; zone 5 by 36/36 (median 153).
- PF1-12 (PD + paper Spirit Bolt, 8% of every foe's health): zones 36 / 54 / 31 / 30, no gain (noise). Dropped.
- Zone 2 enter->boss over batches: 43-50 min. The level-5 sprite plateau is xp: a level costs ~20 packs of its rung
  (`xpToNext`), 0.9 packs a minute. A lost boss fight = back to the zone's entry level with no army = the plateau
  again. Boss tries (PD+PF): mostly at 40-59% (won ~50%); the fallback ones at 20-39% won 16-39% (Alpha Fox 32
  tries ~19%), many fired while the power still doubled every few minutes after the plateau.
- PG1-16 (`jn.levelGate=2` + `jn.bossWait`: the 25%-after-20-min fallback waits while its power grew 10% in the
  last 5-10 min; shared with live, 48 bots): zone 5 by 48/48 (median 153); zones 39 / 51 / 27 / 26; fewer deaths
  (zone 4 0.4 a bot, was 0.9; zone 1 1.2, was 1.6). Zone 2 unchanged: its time is the level-5 plateau (pace /
  balance, not a bot rule).
- PAPER DONE: folded (no switches) and committed as v4.13.0 (M50). Paper verdict: all reach zone 5 by 200 min,
  zone 2 at the 50-min limit.
- LZ1-16 (live, v4.13.0, 48 bots): zone 1 fine (Rat King at a median 44 min, zone 2 at 46). Zone 2 FAILS: 23
  deaths a bot, zone 3 by 17/48 (170-219 min), zone 4 by none. 660 deaths to Goblin Archers (ranged, 5 tiles,
  packs 7.5), mostly "fighting" with an army of 8+: its shaman stands 1.5 tiles from the foe (reach 1 + 0.5) and
  steps back only 4 tiles from attackers, inside the archers' 5. Wild units keep a target in reach (World: switch
  only when out of reach), and archers kite. Sprites (healers, reach 4) also kill. Its army wins those fights
  (r 0.02-0.5): the live ladder is not the problem, its shaman is. After a death it respawns at zone 2's entrance
  (counted as zone 1: "travelling to zone 2" lines).
- LA1-16 (`jn.rangedStand`: fighting, its shaman stands the longest reach of wild creatures within 9 tiles + 1
  tile from the foe; stepping back, away = max(4 tiles, attackers' reach + 1.5)). At 144 min against LZ cut at
  144: zone-2 deaths 11.2 a bot (LZ 14.4), zone 3 by 1/48 (LZ 0); Goblin Archer deaths 247 (LZ 412), Fox and Owl
  up (123 / 97, LZ 69 / 65). Helps, not enough. Deaths: 333 of 593 with no army left ("retreating" 214):
  the army falls first, then the archers (5 tiles, no leash for roaming packs) shoot its lone shaman.
  Deaths (LA, goal / army / threat at death -> killer): "fighting, army 4+, threat < 1.2" by Goblin Archer 96
  (+ stepping 16): shot while its army wins. "retreating, army 0, threat 3+" by Fox 81, Goblin Archer 59, Owl 49,
  Sprite 22 (+ fleeing 28): run down after its army fell.
- Key facts: a death = back to the zone's entry level, xp 0, no army (`respawnAt`): one death every ~8 min in zone 2
  (paper needs ~50 death-free min there) and it never gets out. Speeds (px/s): shaman 215, flyer (owl) 185,
  skirmisher (fox) 145, ranged / support 115. It outruns them all on open ground, yet dies retreating.
  Army wipes (lv 5+): ~2/3 began while "avoiding" an aggressive pack it cannot beat (315 fights, 195 wiped).
- LA full (220 min): zone-2 deaths 17.9 a bot (LZ 23.1), but zone 3 by 9/48 (LZ 17/48). No clear gain.
- User (2026-12-05): if rangedStand is not enough, wild goblins shoot the nearest target like every other species.
- TR2 trace (3 bots start in zone 2, `jn.botStartZones=2,2,2`, rangedStand + rangedNearest, 60 min): 41 deaths
  (18 / 12 / 11). The army falls when an aggressive pack joins a fight (owls joined a sprite fight: 11 creatures
  lost in 8 s, 0 kills); its shaman gets away (faster). Then the spiral: after a death it is back at zone 2's
  entrance, level 5, 2 companions, and `farmSpecies` falls back to the zone's weakest species when it beats none:
  the Fox grounds, packs of 9-10. It dies there again and again (one bot 8 times in 27 min).
- Test switch `jn.rebuildBelow` (live only): `huntZone()` = its zone, or the one below while it beats no
  average pack of its zone at ratio 1 (coin flip); `wantsNextZone` waits (live) until it beats a pack of the next
  zone at ratio 1. Same test both ways, so no back and forth at the gate. TR3 = TR2 + rebuildBelow.
- TR3: 61 deaths (TR2 41). It does walk back (heading to the Beetle / Frog / Mole grounds of zone 1), but dies on
  the way, still in zone 2, often seconds after coming back ("back in 9 s"). The zone-1 top grounds (moles) are
  at the gate, next to the fox grounds; roaming packs wander across the gate (random roam goals, no zone bound).
- Root cause: `respawnAt` gives a bot back at a waystone only its camp companions (2), among fox packs of 9-10. The
  player's new run at a waystone past zone 1 starts with a full army of the zone before's strongest species
  (AdventureMode: "the army expected at that zone's entrance"). Test switch `jn.waystoneArmy`: a bot back at a
  waystone past zone 1 gets that full army (armyCap of the entry level), like the player. Shared with paper
  (`respawnAt`). TR4 = TR3 + waystoneArmy.
- TR4: 28 deaths (TR3 61, TR2 41); all still level 5 after 60 min. Armies still fall to fox packs that join
  (fights grow to 10-15 foxes).
- LC (rangedStand + rangedNearest) at 148 min: zone-2 deaths 11.4 a bot (LA 11.8), Goblin Archer deaths 246 (LA
  247); "fighting, army 4+" archer deaths 80 (LA 92). rangedNearest barely changes anything: an archer switches
  only to a foe 25% closer - 0.3 tile. LC full (220 min): zone 3 by 8/48 (LA 9, LZ 17), zone-2 deaths 18.9 a bot.
- KEY FACT: a zone 2 goblin archer (level 6) hits for 3,252 (dps 2,032, reach 5); a level 5 shaman has 5,120 (5,504
  with Vitality). Two arrows kill it; packs of 7.5. TR4: full health to dead in under 0.4 s with 8 creatures
  fighting and threat 0.08. Stepping back once hit is always too late. Others (level 5): fox 508 a bite, owl 903,
  sprite 1,138 (reach 4). Shaman's own damage: 20 a second (its army is its whole strength).
- Test switch `jn.rangedSafe`: armed, its shaman keeps 2 tiles beyond the reach of every shooter (wild ranged /
  healer kind, aggressive or angry pack) as soon as one has it within reach + 1.5 tiles ("keeping out of range"),
  on its army's side; fighting stand = foe reach + 2.5 tiles.
- Zone-2 bench (new, faster): 3 bots start in zone 2, 60 min, 8 runs per config at once (~12 wall min).
  Z2A = rangedStand + rangedNearest + waystoneArmy + rebuildBelow; Z2B = Z2A + rangedSafe.
  `bench.sh <runs>`: deaths a bot, max level, boss 2 beaten, zone 3 reached, killers.
- Z2A: 8.5 deaths a bot an hour, level 6, Goblin Archer 103 / Owl 33 / Fox 33. Z2B: 9.4, level 6, Fox 78 / Owl 69 /
  Archer 46. rangedSafe removes the "fighting, army 4+" archer deaths (41 -> ~0), but now 140 of 225 deaths are
  "retreating, army 0": its army falls, then its lone shaman is run down. Army wipes 5.2 a bot an hour in both;
  ~80% begin while "avoiding" an aggressive pack it cannot beat (it sees it at 6.5 tiles, the pack notices at 5).
- Next bench: Z2C = Z2B + `jn.dangerTiles=10` (armed, it keeps away from such packs from 10 tiles); Z2D = Z2B +
  `jn.abandonRatio=2` (its shaman runs from a fight lost 2:1 even when its creatures cannot outrun the foe; was 3).
- Z2C: 9.5 deaths a bot, wipes 4.9. Z2D: 8.1, wipes 4.9. Both within noise of Z2B (9.4): no real gain.
- Retreat deaths (TR4 traces): its lone shaman stops in dead ends (escape spot 0.5-1 tile away, trees around),
  flips between retreating / avoiding / heading back to its grounds, and walks back among the fox packs. Its zone 2
  "camp" (`nearestCamp`) is the zone 2 waystone, at the zone's entrance = the fox grounds: it comes back, buys and
  retreats there. Safe areas (12 tiles, roaming packs pick no roam goal there) cover only the world start, the
  run's waystone (the player's) and merchant roosts; a bot's waystone gets none.
- Next bench (base Z2D without rangedNearest): Z2E = + rangedNearest + `jn.safeWaystones` (every waystone a safe
  area; changes the world for the player too: ask before keeping); Z2F = + `jn.rangedNearest=2` (archers switch to
  any foe half a tile closer).
- Z2E: 9.6 deaths a bot, wipes 5.2 (safe waystones: no gain). Z2F: 8.8, wipes 4.9 (strict archers: no gain).
- Every tactic so far (stand, range, danger distance, abandon, rebuild, safe waystones, archer targeting) lands
  at 8-9.6 deaths a bot an hour on the bench. Zone 2+ rungs are coin flips at the expected army (Lanchester 0.9-1.7,
  zone 1 0.30-0.63; BalanceSim balances them that way); aggressive packs force fights and join them; one wipe
  leaves a shaman with 5,120 health and 20 damage a second among packs that deal 5-15K a second.
- Z2G (no switch, v4.13.0): 13.1 deaths a bot an hour, wipes 2.0, mean power 1.93M. Z2H (waystoneArmy only):
  10.7, wipes 2.8, power 2.51M, best level 8. Z2D (all defensive switches): 8.1, wipes 4.9, power 0.56M: the
  switches only trade its shaman's death for its army's (a quarter of the power): no progress.
- KEPT, v4.13.1 (M51): waystoneArmy folded (no switch): a bot back at a waystone past zone 1 has a full army
  of the zone before's strongest species, like the player. DROPPED (code removed, patch kept in the scratchpad
  `goal2-live-switches.patch`): rangedStand, rangedSafe, rangedNearest (both strengths: the user's request,
  no measurable change), rebuildBelow, dangerTiles, abandonRatio, safeWaystones.
- STATE: live bots still stall in zone 2 (median level 6 after an hour there). Tactics do not close it: zone 2+
  is coin flips for the expected army and its shaman cannot survive a wipe. Next needs a user decision (balance,
  bot survival, or paper far from the player).
- USER (2026-12-05, after v4.13.1): the day clock is kept in the save (no reset to day 1 8:00 on a death); shots
  fly straight and can miss (check they still hit); bestiary and leaderboard more see-through; a death keeps the
  shaman's level; the leaderboard keeps kills across deaths. New bot strategy: dodge goblin arrows. If dodging (with
  the kept level) is enough, keep the shaman's health one level late (4.1.0, `Progression.shamanHpMul`); if not,
  revert it (health of its own level).
- v4.14.0 code: clock = `GameMode.clockTime()` (Adventure: the save's season `calendar`); `SaveData.level/xp` set at
  run end, a new run starts at max(kept level, waystone level), a new cycle resets them; bots `respawnAt` keep
  their level too (parity); straight shots lead their target (`Unit.velX/velY` measured in World's move loop,
  `Projectile.leadTime`), overshoot 0.2 s, healing sparks still home; `[SHOTS]` autopilot line counts hits.
- Hit check, zone-2 bench 20 min (4 runs each): homing all 78.5% (39.2K / 50K), shamans 81%; straight all 76.1%,
  shamans 48% (bot shamans move a lot). Deaths the same (2.9 / 2.8 a bot in 20 min): Goblin Archer kills 14 -> 3,
  Fox 6 -> 20. Straight shots still hit creatures as before.
- Dodge (`BotBrain.dodge`, `-Djn.dodge=false` to test without): each frame, if a foe shot within 7 tiles would pass
  within max(radius + shot + 6 px, 0.45 tile) + 0.25 tile of its shaman over the next 0.9 s on its current way, it
  takes the free way of 16 (or standing) that the fewest shots would hit, the closest to its way on a tie.
- Zone-2 bench, 60 min, 24 bots each (both with straight shots + kept level): NA (`jn.dodge=false`) 5.7 deaths a
  bot an hour, median level 8, power 57M, killers Archer 40 / Boar 25 / Fox 24 / Owl 21; DA (dodge) 3.7 deaths,
  level 8, power 62.5M, Boar 23 / Owl 19 / Fox 11 / Archer 9; shots at bot shamans hit 9% (NA 68%). Both: boss 2
  beaten by 1 bot of 24 in the hour. The kept level is most of the gain (v4.13.1: 10.7 deaths, power 2.5M).
- LD1-16 (live, v4.14.0, 48 bots, 220 min): zone 2 by 48 (median 44), zone 3 by 29 (median 169), zone 4 by 7,
  zone 5 by none (v4.13.1: 17 / 0 / 0). Zone 2: 117 min (enter->boss 116), deaths 4.5 a bot (was 23). NOT ENOUGH
  -> user's rule: revert the health lag. Zone 2 time: "going to its camp" 32% of status lines (trips from anywhere
  every 240 s once it can buy a rank: camp at the zone-2 entrance, boss lair 355 tiles away, trips up to 6.5 min),
  fights 34%. Level 8 at a median +58 min in zone 2 (all 48), boss 2 won by 29 at a median +106: it waits for boss
  odds 45% (won at ~1.6x the Alpha Fox's 84M power; only 3 deaths to it).
- LE1-16 = LD + `jn.hpLag=0` (shaman health of its own level): stopped at 95 min when the user moved the limit to
  90 min a zone; LD zone 2 (117 min) still fails it. LF1-16 = the same over 380 min. Next switches ready: `jn.campTiles` (70),
  `jn.campEvery` (240 s).
- USER strategy (2026-12-05): to buy camp upgrades, die to a strong species to get back to the camp at once
  (a death keeps the level now), upgrade, then go back far in the zone. Test switch `jn.dieToCamp` (BotBrain,
  live): a camp trip over 70 tiles (and 60+) becomes a sacrifice: its shaman walks into the pack within 25 tiles
  that kills it fastest (under 25 s, no boss), no dodge / kite / potion / step back, gives up after 90 s; not
  within 6 min of a death; only when its furthest waystone is that camp (it comes back 15-45 tiles from it:
  `spawnSpot`). =2: only with its army at half its cap or less. `[SACRIFICE]` test log. Smoke (zone 2, 25 min,
  campTiles=20): 32 sacrifices, they die and come back; looped before the 6-min guard.
- USER (2026-12-05): bot respawn 10 s (was 60): `BotShaman.RESPAWN_SECONDS` (uncommitted, next milestone).
  LF and LG stopped (60 s respawn). LF at 128 min (hpLag=0): zone 3 by 7/48 (LD at 128: 4/48), zone-2 deaths
  1.9 a bot (LD 4.0).
- LG1-16 (10 s respawn, lag kept, `jn.dieToCamp=1`, 380 min): zone 3 by 48/48 (median 169), zone 4 by 28 (303),
  zone 5 by 6 (4 by 360). Zones 63 / 98 / 140 / >end min. Deaths 9.0 / 11.8 / 7.5 / 4.4 a bot (mostly
  sacrifices: 1,428). Zone 1 slower than without (63 vs 47): a zone-1 death leaves 2 companions.
- LN1-16 (same, no sacrifice): zone 3 by 28/48 (188), zone 4 by 10, zone 5 by none. Zones 47 / 140 / >end.
  Zone 2: "going to its camp" 53% of status lines; zone 4: 73%.
- Neither passes. Root causes found in LG (not tactics: navigation bugs):
  - Zone 3: bots stood "heading to the Marsh Viper grounds" for up to 135 status lines (67 min) at one spot, tile
    (786,1196), in several runs: the grounds are at the boss end (971,1136) of a U-shaped zone; the path search sees
    40 tiles around the bot and walks straight; the road bends south (779,1284).
  - Zone 4: "going to its camp" stuck at tile (705,986) in several runs: `nearestCamp` (straight line) chose the
    zone-2 waystone (609,1110) over the zone-4 one (971,1136) from the west end of zone 4: a wall between.
  - Borders: "travelling to zone N" stood still for up to 15 min at the next zone's entrance (goal range 2 tiles
    around a tile just inside the next zone: it stopped on the near side, still in the zone before). After every
    camp visit or respawn at the entrance.
- Fix (4.14.1, `jn.roadTiles`, 20): a goal over 20 tiles away is walked to along the zone road (road.txt
  waypoints, 6-8 tiles apart, ~500 tiles a zone; next waypoint 12+ tiles ahead: `AdventureMode.roadVia`,
  `RoadProgress.toward`); `nearestCamp` by road distance (`roadTiles`) and camp-trip distances by road;
  travelling ends on the entrance tile (0.35 tile); sacrifices only past zone 1.
- Benches running (nav fix, lag kept): MA zone 2 60 min, MB = MA + dieToCamp, MC zone 3 90 min, MD zone 4 60 min.
- Bench results (nav fix, lag kept, 24 bots each):
  - MA (zone 2, 60 min, no sacrifice): 4.2 deaths a bot an hour, level 8, median power 49.9M, boss 2 by 3/24;
    zone-2 "going to its camp" 13% (LN 53%), travel 0%.
  - MB (= MA + dieToCamp): 8.1 deaths, level 8, median 33.2M, boss 2 by 3/24. With working camp walks the
    sacrifice only costs its army: OFF from now on (switch kept until the full test is in).
  - MD (zone 4, 60 min): camp 9% (LG 48%, LN 73%), no stall, zone 5 by 2/24.
  - MC (zone 3, 70 of 90 min): no stall, grounds 17% (LG 53%), zone 4 by 6/24.
- Full test running (nav fix, 10 s respawn, no sacrifice, 380 min, 8 runs each = 2x2): LP lag kept; LQ
  `jn.hpLag=0`; LR lag kept + `jn.zoneClock=true`; LS `hpLag=0` + `zoneClock`.
- Found: `zoneTime` (boss tries at >= 25% odds after 20 min in the zone, `bossReady`) resets on every death and on
  every step across the border: LG bots died every ~8 min in zone 2, so the fallback never fired; they waited for
  45% odds (boss 2 won at ~1.8x the Alpha Fox's power). Test switch `jn.zoneClock` (BotShaman, paper and live):
  the clock restarts only in a zone it was not counting (`startZoneClock`).
- 2x2 RESULT (24 bots each, 380 min, 0 exceptions): ALL 96 bots in zone 5 by 360 min, in every group.
  | group | zone 2 / 3 / 4 / 5 reached (median min) | per zone (median) | deaths a bot, zones 1-4 |
  |---|---|---|---|
  | LP lag kept | 66 / 140 / 201 / 271 | 66 / 67 / 60 / 81 | 0.2 / 4.2 / 2.0 / 1.5 |
  | LQ hpLag=0 | 76 / 132 / 188 / 264 | 76 / 56 / 53 / 72 | 0.1 / 1.8 / 0.6 / 0.6 |
  | LR lag + zoneClock | 76 / 147 / 209 / 281 | 76 / 72 / 61 / 74 | 0.6 / 4.3 / 2.2 / 1.2 |
  | LS hpLag=0 + zoneClock | 65 / 126 / 187 / 256 | 65 / 58 / 58 / 73 | 0.2 / 1.7 / 0.8 / 0.3 |
  - Pooled (48 bots): lag kept zones 70 / 69 / 61 / 77, zone 5 at 272; lag 0: 71 / 58 / 57 / 73, 258 (fewer
    deaths). zoneClock off 269, on 271: no effect -> switch REMOVED (zone clock resets as before).
  - USER's rule -> lag kept passes (median <= 90 a zone, zone 5 by 360): health stays one level late.
  - Per bot: 12/24 (LP) spent over 90 min in one zone (worst 116 in zone 1, 103 in zone 2, 100 in zone 4).
  - Zone 1 slower than before the nav fix: boss 1 at a median 64 min (LN 43, LZ 44); zone-1 grounds share 25%
    (LN 14%), camp 22% (14%). Suspect: the road walk from 20 tiles (the path search already sees 40 tiles; the
    road leg first walks back to the road). Bench RA/RB/RC (zone 1, 75 min): roadTiles 20 + ahead 12 (now) /
    36 + 30 (road only beyond the search window, cutting corners) / off.
  - RA / RB / RC (24 bots each): zone 2 at a median 64 / 54 / 44 min, by 75 min 15 / 21 / 24 of 24. The road walk
    itself costs zone 1 its 20 min (open ground: straight is shorter than the winding road).
- Road as a fallback (4.14.1, `jn.roadStuck`, 10 s): it walks straight; a goal over 20 tiles away that it got no
  tile closer to for 10 s is walked to along the road from then on (and any goal within 10 tiles of it).
  `[ROAD]` test log. 0 = always by road (RA). Benches RD zone 1 75 min, RE zone 3 90 min, RF zone 4 60 min.
  - RD (zone 1): zone 2 at a median 44 min (= no road). RF (zone 4, 60 min): camp 9%, no stall, zone 5 by 4/24
    (MD 2/24). RE (zone 3, 90 min): zone 4 by 12/24 at a median 90 (MC, always road: 19/24 at 78), deaths 3.1 a
    bot (MC 2.0), more of them retreating (29 vs 22) and fleeing (9 vs 3); long walks (3+ min) 12 (MC 22): not a
    walking stall. Maybe noise, maybe the road is the safer way in zone 3 (straight walks meet more packs: good in
    zone 1, costly in zone 3).
  - Test switch `jn.roadRatio`: the road from the start when it is at most that many times the straight distance.
    Benches RJ zone 1 + RK zone 3 (roadRatio 1.3), RL zone 3 fallback only (a second sample of RE).
  - Tool note: a wait loop on `ps aux | grep pace.sh` never matches in Git Bash; use `batch A & batch B & wait`
    (absolute paths: a `cd` inside the first backgrounded command does not reach the others).
  - RJ (zone 1, roadRatio 1.3): zone 2 at a median 48 min (RD 44, RA 64), geo power at 30 min 63.8K (RD 77.3K,
    RC 63.2K, RA 46.4K).
  - Zone 3, 90 min, 24 bots each: RK (roadRatio 1.3) zone 4 by 12/24 (90), 2.2 deaths a bot, geo power 542B;
    RL (fallback, repeat of RE) 17/24 (81), 3.0 deaths, 529B; RE 12/24 (90), 3.1, 213B; MC (always road) 19/24
    (78), 2.0, 438B. Same setup gave 12 and 17: zone-3 timing is noise at 24 bots; deaths are not (straight walks
    3.0-3.1, any road 2.0-2.2).
- KEPT (4.14.1): roadRatio 1.3 by default (road when at most 1.3x the straight way, else straight with the 10 s
  stuck fallback); `jn.roadAhead` dropped (12, constant).
- LT1-16 (4.14.1 as committed, 48 bots, 380 min, 0 exceptions): PASSES. Zone 2 / 3 / 4 / 5 reached at a median
  54 / 125 / 191 / 261 min; per zone 54 / 70 / 66 / 68 (LP 66 / 67 / 60 / 81); 47/48 in zone 5 by 360. Deaths a
  bot 0.6 / 4.5 / 1.8 / 1.1. Geo power at 380 min 353Qa. Per bot: 8 spent over 90 min in a zone (worst 106).
  - The 48th (LT16 Vela) stood "going to its camp" from 119 to 380 min in zone 3, at tile (587,1188): 58 tiles off
    the road in a pocket, 76 tiles from the zone-3 camp (606,1114 gate). Straight was blocked; the road fallback
    aimed at waypoint 160 (635,1156), outside the 40-tile path search: stuck against a wall, level 10 for 4 hours.
    Fix next (4.14.2): when the road walk gets stuck too, a long path search.
- COMMITTED v4.14.1 (M53).
- 4.14.2 `jn.longPath` (default on): stuck 10 s more on the road (or on the road from the start), a 4-way BFS over
  the box around bot and goal + 80 tiles (at most 200 from the bot); it follows that path (12 tiles ahead, like the
  road), dropped 20 tiles away from it; recomputed every further 10 s stuck. Real tiles (PathTest, scratchpad
  crop/): from Vela's spot the camp is 310 tiles by the way out of the pocket (76 straight); a 40-tile margin found
  no way (1,024 cells reachable), 80 does. Smoke (zone 3, 6 runs x 25 min): 20 long paths (up to 292 tiles), no
  errors.
- LU1-16 (that first version, 48 bots, 380 min): FAILS. 7 bots never left zone 1 (zone-1 time 60% "going to its
  camp"); zone 5 by 38/48. All 7 stood 5-18 tiles from the start camp (237,1610) on open ground: a path kept for a
  goal within 10 tiles of the camp (grounds) was used for the camp; the bot stood at its end, and under 20 tiles
  from the goal the stuck count never runs. Also 1,758 long paths (LT: 808 road walks): a bot walking a bend of
  the road away from its goal for 10 s took one.
- Fixed: the path only while the goal is over 20 tiles away, dropped within 12 tiles of its end (then straight at
  the goal); a long path only when it stood within 6 tiles for those 10 s (else it stays on the road). Smoke (zone
  3, 6 x 25 min): 18 long paths, no errors.
- LV1-16 (fixed 4.14.2, 48 bots, 380 min, 0 exceptions): PASSES, better than LT. Zone 2 / 3 / 4 / 5 at a median
  48 / 123 / 189 / 259 min; per zone 48 / 73 / 64 / 66 (LT 54 / 70 / 66 / 68); all 48 in zone 5 by 308 min (LT
  47/48, last 317). Deaths a bot 0.6 / 4.5 / 2.2 / 1.2. Median power at 380 min 29.1Qi (LT 4.89Qi). Zone-1 camp walks
  19% (LU 60%). 1,158 long paths, 351 road switches. 60 FPS.
- COMMITTED v4.14.2 (M54). Goal 2 met; nothing left to tune unless the user asks.
- KEPT, v4.14.0 (M52): all of the above (dodge on). Next: full live test (16 x 3 bots, zone 1, 220 min) with
  `zones.sh`; enough (zone 5 by 200 min, <= 50 min a zone) -> keep health one level late; else `jn.hpLag=0` test.

## Goal
- Live bots (real units, `BotBrain`) grow at roughly the paper pace (`BotShaman.farUpdate`).
- Live bots can beat the Rat King.
- New-game option "full reality": bots always live (`bots.alwaysReal`).
- Rule: optimisation never changes gameplay (no fewer packs, no smaller rings for bots).

## Current state
- User decision (latest): target the USER's pace for both: about 90K at 30 min, Rat King around 40 min.
- Paper slowed (done, 0.9). v4.11.0 committed as a first step (live median about 4K at 30 min).
- v4.11.1: GOAL REACHED (session d, AU+CF runs, 96 bots): live composite 19.5K against paper 18.2K, Rat King wins from 26
  min. The decisive change: its shaman stands half a tile beyond its reach from the foe its creatures fight (2.5
  tiles left its rear ranks out of the fight). Failed test switches removed; the ones kept are dev switches.
- Test logs kept (autopilot only): [BOT] tamed/lost, [DEATH], [LOST], [FIGHT], [TRACE] (botTrace).
- Linked from README-LARGE (Bot shamans), committed with the feature.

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

## Session d (2026-12-05): goal "live reaches paper growth"
- Test tools recreated (scratchpad wiped): `pace.sh` now snapshots build/classes per run (rebuild any time);
  `table.sh` in awk (no Python on this machine). Paper run P1 and live B1-B3 at v4.11.0, 30 min:
  - paper: 85K / 152K at 30 min (one died to the Rat King at 27 min after 143K at 25); Rat King tries at 27 and 30 min.
  - live: 30-min median about 1K (0.4-7K), best 12-14K at 25 min (level 4) then wiped. 24 deaths for 9 bots.
- Deaths (B runs): elites 11 (Thornback Hare 4, Meadow Lynx 4, Hornet Queen 3), rats 5, rivals 5, other 3.
  Shamans also die in fights they win (sparrows/bees target the 100-hp shaman at level 1-2: ratio 0.31 when it fell).
- Losses: "rat by rat" dominates (army of rats against rat packs), mostly while fighting with a full army.
- `[FIGHT]` test log (TEMPORARY): one line per fight: foes, predicted ratio, army before/after, kills, tamed, lost,
  shaman health. Even ratio 0.01-0.1 fights cost 2-4 creatures: the army's health only comes back with Rally, so
  worn creatures die to a single bite. Over 20 min tamed ≈ lost (32 / 29 in the first fights).
- Shaman health: 100 at levels 1-2, 317 at 3, 1008 at 4, 3200 at 5 (regenerates; creatures do not).
- XP to next level: 50, 556, 3024, 13600, 55877: the species hunted matters far more than the kill count.
- A runs (survival batch): shaman "steps back" behind its army when hit (time to die under 6 s or health under 60%,
  dash under 1.5 s); no walking near packs it would not beat easily (nav blocks: elites/minis 14 tiles at ratio >
  0.4, other packs 7-8 tiles at ratio > 0.6, passive ones too since the army attacks anything within 5.5 tiles);
  escape from elites at 9 tiles (chasing 16); gather the army (3 s max) 7-10 tiles before the prey.
  Result A1-A3 at 30 min: 158K, 51K, 18K, 9.8K, 1.8K, 1.5K, 1.4K, 0.4K, 0.3K (median 1.8K); deaths 5 (was 24).
  Bots now live; the weak ones sit with army 0 for long stretches.
- Army 0 for 20 min: a Vengeful bot with a grudge chased its foe with no army, beaten back again and again. Fix:
  `Diplomacy.huntTarget` does not chase (grudge, attack) with no army (paper and live); live: no "attacking" alone.
- Live bots never redeployed heroes far from camp (only within 70 tiles): one had rabbit and squirrel heroes unlocked,
  sparrow/rat/mouse deployed. Fix: walk back from anywhere when new heroes add 20% power, or ranks after 4 min (C runs).
- `FightSim` (new): a quick discrete fight estimate (both sides hit the weakest first, the shaman behind its army).
  `-Djn.simPrey=true`: prey = the fight worth most per distance (tamed power expected - creature power lost + xp as a
  share of the next level x LEVEL_WORTH 0.3 x power); refused when lost, shaman -30% hp or 40% of creatures lost.
  Grounds species by the same estimate (D runs).
- `-Djn.passiveRatio` (default 0.4 = off): Lanchester limit for a calm passive pack alone with the army >= 80%.
- C runs (A + camp trips): 30-min 19K, 9.8K, 3.0K, 2.1K, 1.3K, 1.0K, 0.8K, 0.2K, 0.1K (median 1.3K), 8 deaths
  (rivals 4). Same as A within the noise.
- D runs (A + C + simPrey): 13K, 12K, 7.1K, 3.5K, 1.9K, 1.9K, 1.1K, 1.0K, 0.4K (median 1.9K), 3 deaths. Safe and
  steady (tamed 2.4x lost while hunting) but no breakout: level 2 xp (rats, mice: 2 xp each) is the limit.
- P2 (paper): 149K, 64K, 30K at 30 min (paper median over P1+P2 about 85K; level 3 at 15-20 min, then +1 rung per
  2.5 min). Live bots reach level 3 at about the same time; the ones that take off then match paper.
- E runs (A + C + passiveRatio 0.65): 66K, 26K, 22K, 8.1K, 1.5K, 1.4K, 0.9K, 0.4K, 0.1K (median 1.5K).
- Breakouts come from elites: a tamed Thornback Hare (3.2K power, 268 xp) lifts a level-3 bot from 2.5K to 22K.
  Paper never tames elites.
- Stuck bots: level 2, army 0 for 10-20 min, mostly rival fights (Honorable challenges, Vengeful grudges) and deaths
  at level 2 (each one a reset to level 1). A bot with heroes but no creatures was not "alone" and kept attacking.
  Fix: chase/attack a rival only with creatures and at least 80% of its power (self-defence within 4 tiles).
- `-Djn.shamanFights=true`: its shaman stands in reach beside its army while above 70% health (H runs).
- `-Djn.watchBot=<i>`: the camera follows bot i (dev); fog only hides the minimap.
- H runs (G + shamanFights): 7 deaths by 16 min (G: 0). Dropped: the shaman must stay behind its army.
- G runs (passiveRatio 0.65 + rival gate at 80% power): 30-min 94K, 19K, 15K, 14K, 10K, 3.7K, 3.3K, 0.5K, 0.3K
  (median 10K, was 1.5-1.9K); 3 deaths, no rival kills; every bot level 3+ by 30 min.
- FightSim check (G/H, about 400 fights): predicted 1/2/3 losses -> actual 0.8/1.25/1.5 (a bit pessimistic).
- War Cry (+50% army damage 6 s, 150 essence) was never bought in 30 min (Vitality first). Live weight 4 (paper
  1.1), cast in every real fight (2+ foes, army engaged; was 4+) (I runs).
- Wipe of a 94K army (G2): lost 2 moles to 3 moles, threat ratio passed 1.2, it fell back and its slow beetles,
  hedgehogs and moles (95-120) were caught from behind by moles, beetles and hedgehogs: 11 lost, 2 kills. Fixes (J):
  retreat only when most creatures outrun the chasers (or it is alone), stay "fighting" while a hostile is within
  8 tiles (was 5: the shaman stepped back, left the fight and went to its camp, dragging the army), prey neighbours
  within 9 tiles (was 7).
- I runs (G + War Cry): 135K, 69K, 14K, 12K, 11K, 8.6K, 4.2K, 2.9K, 2.1K (median 11K); 10 deaths (rats at level
  1-2: 5, rivals 3). Only 3 bots afforded War Cry by 30 min.
- Pace gap (medians): paper 0.4K / 1.4K / 4K / 8.4K / 28K / 85K at 5-30 min; live G+I 0.3K / 0.7K / 1.2K / 1.9K /
  3.5K / 10.5K. Live doubles every 4-5 min after 10 min, paper every 3: the gap opens at level 2-3.
- Level-2 fights (G+I): rats 459, mice 408, sparrows 195, frogs 76, bees 7. The prey score was the pack's power
  over distance, so the nearest mice and rats won. L runs: score = what the fight brings (capture chance x tamed
  power over its weakest creature, + xp share x LEVEL_WORTH x power); prey picked again at every thought out of a
  fight; it heads to the grounds of its farm species when nearby prey is worth < 1/4 of a pack there.
- K runs: passiveRatio 0.75 (J + 0.75).
- J runs (I + retreat/stay/neighbour fixes, passive 0.65): 30-min 73.5K, 39.6K, 36K, 35.4K, 19.2K, 12.3K, 4.2K,
  2.1K, 0.6K (median 19.2K, was 11K); 3 deaths (rivals 2).
- K runs (J + passive 0.75): 16.4K, 14.5K, 11.6K, 11.1K, 10.7K, 7.8K, 5.6K, 4.3K, 4.2K (median 10.7K); 13 deaths
  (rabbits, squirrels, lynx: passive packs too big). 0.65 stays.
- L runs (J + value prey score): 151K, 64.5K, 64K, 24.4K, 18.2K, 7.8K, 4.6K, 0.4K, 0.1K (median 18.2K, higher top);
  3 deaths. The two at 0.1-0.4K (L2) stayed level 2 for 30 min: an Honorable challenged a Vengeful at level 2, the
  grudge never ends, live fights only wipe armies (the shaman runs), and the two fought again each time they rebuilt.
- Kind bots (no wars) in J+L at 30 min: 151K, 73.5K, 64.5K, 36K, 19.2K, 4.6K (median 50K). Every test world
  pits an Honorable against a Vengeful (KIND,HONORABLE,VENGEFUL); paper bots wander their zone and almost never meet
  (no challenge in P1/P2), live bots share the species grounds.
- Fix (M runs): `Diplomacy.beaten`: a bot whose last creatures fall with a hostile armed rival bot within 15 tiles
  is beaten, as the loser of a duel far away: the war ends (grudge, challenge), it keeps away 4 min and neither
  picks a fight with the other as long. Player wars unchanged.
- Elite wipes (J/K/L, 55 elite fights): most go as FightSim says (1-3 lost, 3-7 s). The 5 wipes (sim said lost
  1-4) all ended "going to its camp" or "avoiding": the elite chased a creature past 8 tiles from the shaman, the
  "stay fighting" check failed, the shaman walked off and its leashed creatures died from behind (a lynx killed 13).
  Fix (N runs = M + this): stay with the fight while any creature has a target or was hit in the last 3 s
  (`fightFoe`, up to 14 tiles), and never avoid a pack then.
- M runs (L + beaten): 87.7K, 50.6K, 44.4K, 26.1K, 16.4K, 12.4K, 4.3K, 3.9K, 2.3K (median 16.4K, geometric mean
  15.1K, best so far; J 11.9K, L 9.0K); no rival death, 6 deaths (rats/sparrows at level 1-2: 4).
- N runs (M + fightFoe): 71.7K, 61.9K, 52.8K, 47.7K, 38.8K, 23.4K, 19.8K, 4.1K, 3.8K (median 38.8K, geo 24.5K,
  5 bots >= 30K). Paper P1+P2: median 64K, geo 73K. Deaths 6: two "fighting" with 1 creature left (threat 17 and
  more: no retreat because the creature was slow), a level-4 shaman "stepping back" from a mole (2.5 tiles behind
  a spread army was still in reach), a beaten Honorable that challenged its victor again 4 minutes later.
- Fixes (O runs = N + these): retreat from any fight 3 times its side even with slow creatures; stepping back goes at
  least 4 tiles from its attackers; a beaten bot does not challenge its victor for 10 minutes. P3+P4 (paper) rerun
  for a 12-bot reference.
- Measure: `summ.sh` gives median, geometric mean and bots >= 30K at 30 min; one doubling every ~3 min means a
  5-minute setback (a death at level 2, an army wipe) costs about 3x the final power, so deaths and wipes matter more
  than anything else.
- O runs (N + retreat at 3x + step back 4 tiles + 10 min after beaten): 30.1K, 19.4K, 18K, 11.2K, 7.2K, 4.2K, 4.1K,
  3.5K, 3.4K (median 7.2K, geo 8.2K). Looked like a regression, but replicates show the noise is large:
- R runs (6 more runs of the N snapshot, `SNAP=N1` in pace.sh): median 16.8K, geo 20.6K; N+R (27 bots): median 23.4K,
  geo 21.8K. One batch of 9 bots can be off by 2-3x: compare on 18+ bots.
- Q runs (O + liveRatio 0.6, 18 bots with Q4-Q6): median 29K, geo 27.4K, the best. Paper P1-P4 (12 bots): median
  64K, geo 66K. liveRatio 0.6 lets level-2 bots take sparrows and bees (aggressive) like paper's 0.7: at 0.4 they
  fought rats and mice in 307 of 436 level-2 fights.
- FightSim verdict vs outcome (N/O/Q, armies of 4+, rival fights left out): predicted lost (55 fights): 4.6 creatures
  lost per fight, 27% wiped; predicted won at no loss (1345): 0.5 lost, 1% wiped; won losing 1-2: 1.3 lost, 3%.
  Fix: `simWins` veto in pickPrey (won, losing at most half its creatures); `-Djn.simVeto=false` turns it off.
- R deaths (13 in 18 bots): squirrels 4 (army intact, 5-7 creatures, threat 0.05-0.8: shot from 5 tiles while the
  shaman stood 2.5 tiles behind its army). Fix: stand and step back out of a ranged foe's reach (+2 / +1.5 tiles).
- A beaten bot's victor also waits 10 minutes before picking a fight with it again (an Honorable victor challenged
  its loser again after 4 minutes).
- S runs (Q + simVeto + ranged distance + victor wait), 18 bots; T runs = S without the veto.
- S runs (18 bots, Q + simWins veto + ranged distance + victor wait): median 9.0K, geo 8.0K, 15 deaths (sparrows at
  level 1-2: 8). T runs (S without the veto, 9 bots): median 19.9K, geo 19.4K, 8 deaths. The veto turned down most
  level-2 prey (the estimate is harsh on mice and rats): bots roamed and walked into sparrow packs. Veto removed.
- `-Djn.dangerSim=true` (test): an aggressive regular pack at ratio 0.3-1 that the estimate says it loses to (or
  loses half its creatures to) counts as dangerous (kept away from, avoid zone). U runs = T build, V = U + dangerSim.
- U runs (T build, veto code removed, 18 bots): geo 10.0K; T (same behaviour, 9 bots) 19.4K: same code, 2x apart.
  V runs (U + dangerSim, 18 bots): geo 22.2K, 9 deaths (U 15).
- Noise: spawns use Math.random() (109 call sites), no seed. `comp.sh` adds a composite (geometric mean of the
  15/20/25/30-minute powers, with its standard error): paper 18.2K (x/1.11), Q 7.9K (x/1.31), V 6.7K, N+R 6.3K,
  T 6.3K, U 4.9K, M 5.4K, L 4.6K, J 3.9K, O 3.7K, S 3.1K. Live builds since N sit within noise of each other
  (except the veto, S); the gap to paper is about 2.5x and needs something bigger than one more tweak.
- Paper vs live at level 2: paper farms its farm species only (0.9 packs a minute, rat -> sparrow -> frog -> bee,
  1.4K -> 3.5K on bees); live fights 3.5 packs a minute, mostly the rats and mice around it (Q level 2: 315 rat
  fights, 32 bee fights), loses about 3 creatures a minute (paper 0.4) and fills the slots with rats again.
- `-Djn.preyRungs=<n>` (test): prey at most n rungs under its farm species while its army is at least half full
  (packs after it aside); W runs = V + preyRungs 1, X runs = V again.
- W runs (V + preyRungs 1, 18 bots): composite 5.4K; X runs (V again, 18 bots): 9.4K. The rung filter hurts
  (more travel, fewer fights). V+X (36 bots): composite 7.9K (x/1.16), 30-min geo 24.6K, deaths 16.
- Wipes (V+X): 73 in 36 bots, 2 per bot in 30 min, spread evenly over time and levels, 70 against wild packs. Most
  start as an easy fight in the log (one frog, one rat, one squirrel, ratio 0.01-0.07, estimate 0-2 lost) and end
  8->0 with 0-2 kills: the log only sees what is close when the fight starts.
- `-Djn.botTrace=<i>` now also prints `[ARMY]` (TEMPORARY): each creature's health, distance to the shaman and
  target during fights. Traced wipes (TR0-TR2): (1) heading to the bee grounds with 8 frogs (three worn), a frog at
  the edge of the army (5.4 tiles from the shaman) went for a rabbit 2.4 tiles away: the whole pack (ratio ~1 vs
  the army) fought back, 8 frogs fell in 6 s; the avoid zone (7 tiles, from ratio 0.6) only keeps the shaman's path
  away, its creatures engage within 5.5 tiles of themselves; (2) level 2, 5 rats + a sparrow against a rat pack
  that grew as more rats came: 8 kills for 7 lost, army gone.
- `-Djn.wideAvoid=true` (test): avoid zones 9.5 tiles (passive) / 10 (aggressive) from ratio 0.45 (was 7/8 from
  0.6), elites unchanged. Y runs (12 runs, 36 bots) = V + wideAvoid.
- Y runs (V + wideAvoid, 36 bots): composite 9.35K (x/1.18; V+X 7.9K), 30-min geo 24.6K (same), wipes 60 (73),
  deaths 14 (16). Small gain, kept.
- Traced Hornet Queen wipe: 3 of 8 frogs stood idle 14-15 tiles away the whole fight (creatures walk straight at
  their place in the formation and stick behind walls; they only jump back past 20 tiles). In the traces 8.6% of
  creature samples in fights are 10+ tiles away and idle, one fight sample in five has one.
- `-Djn.regroup=true` (test): side() counts only creatures within 10 tiles of the shaman (so a stranded creature
  does not count for the ratio, the threat or the danger); out of a fight it walks back toward a creature 10+ tiles
  away for 8 s at most ("regrouping"). Z runs (36 bots) = Y + regroup.
- Remaining wipes (Y): sparrows at level 2 (8), squirrels at level 3-4 (11 with hedgehog+squirrel), rats (6).
  Wild ranged creatures back off from a melee creature closer than reach x KITE_SHARE: with its shaman 7 tiles from
  the nearest squirrel (ranged stand), its creatures chasing the farther ones pass the 8.5-tile leash and drop them.
  `-Djn.rangedStand=false` turns the ranged stand off (AA runs = Z + that).
- Traces: time shares fighting 33%, hunting 21%, going to its camp 17%, heading to grounds 11%, resting 6%. The bee
  grounds are about 220 tiles from the zone-1 camp. `-Djn.campBatch=true` (test): a trip only within 30 tiles, for
  heroes adding 25% power, or with twice the next rank's essence 3 minutes after the last visit (AB runs = Z + that).
- `-Djn.speed` runs fixed steps per frame: many runs at once only slow them down, results stay valid.
- Z runs (Y + regroup, 36 bots): composite 1.26K, a disaster: creatures trail 10+ tiles in normal travel, so the
  bots kept "regrouping" instead of hunting, and side() dropped creatures that would have joined the fight.
  Regroup removed (switch, step and the side() filter). AA/AB were started with it on: killed, relaunched on Y.
- AA runs (Y + rangedStand=false, 30 bots): composite 12.9K (x/1.21; Y 9.35K), 30-min geo 44.7K (Y 24.6K), deaths
  10 (squirrels 2, was 6; 4 to foxes in zone 2). Best so far: its shaman at reach + 2.5-4 tiles from the foe its
  creatures fight keeps them on kiting squirrels (8.5-tile leash). AB runs (Y + campBatch, 30 bots): 8.2K, dropped.
- Squirrel fights (Y): 197 fights, 414 lost, 334 tamed; a lone squirrel at ratio 0.00 kills 2 creatures (it shoots
  from 5 tiles, 80 dps, and backs off from its creatures). `-Djn.rangedMul=<k>` (test): a wild ranged creature counts
  k times its damage for a live bot (prey, danger, farm species). `-Djn.huntStand=true` (test): hunting a ranged pack,
  its shaman stops out of its reach. AC runs = AA + rangedMul 2.5; AD runs = AA again.
- AD runs (AA again, 30 bots): composite 8.9K, 17 deaths; AA+AD (60 bots) 10.7K (x/1.14), 30-min geo 33.3K. So
  rangedStand=false is at most a small gain (Y 9.35K); AA was a lucky draw. AC runs (AA + rangedMul 2.5, 30 bots):
  8.35K, 8 deaths (no squirrel deaths), slower growth: dropped.
- Its shaman's reach is 1 tile and it stands 3.5 tiles behind the foe its creatures fight, so it never hits; side()
  still counted its 20 dps (at level 2 a third of the side: ratios looked 1.7x easier). `-Djn.sideNoShaman=true`
  (test): side() leaves out its shaman's damage while it has creatures. AE runs = AA + that.
- A death resets a live bot to its waystone's level with no army (level 1 in zone 1): the composite of bots that
  never died (Y) is 12.5K, of those that died 4.8K. AA9: after the Rat King, 3 deaths in a row to foxes in zone 2.
- Deaths (AD, 17): 9 after its army fell (fleeing alone), 3 "stepping back" behind its last 2 creatures with a threat
  ratio of 4-32 (the step back came before the retreat check). Trace TR2: a lone shaman jittered on the spot for 6 s
  (escape point 1 tile away, bees around it) and died; TR1: a lone level-2 shaman hunted a rat pack (kiting) and died.
  `-Djn.safeShaman=true` (test): runs at once from a lost fight (threat > 3, or 2 creatures left and threat > 1.2),
  stands 5 tiles back while the threat is over 0.8, alone hunts passive packs only. AF runs = AA + that.
- AE runs (AA + sideNoShaman, 36 bots): composite 5.7K (x/1.23), 11 deaths: much worse. Stricter fights (the ratio
  1.7x harder at level 2) slow growth more than the losses they save: dropped.
- `-Djn.lossAware=<k>` (test): prey worth less than k times its average creature is not taken (packs after it
  aside): a full army of sparrows skips mice and rats, hedgehogs skip squirrels. AG runs = AA + lossAware 1.
- AF runs (AA + safeShaman, 36 bots): composite 8.1K (x/1.18), deaths 10 (0.28 a bot; AA+AD 0.45): fewer deaths,
  no faster growth. Dropped.
- Early pace (paper P1-P4 vs AA+AD): at 5 min live 0.49K lv 1.9 army 3.2 (paper 0.44K, 1.7, 3.9); at 10 min live
  0.79K army 3.7 (paper 1.53K, 5.9); 15 min 2.55K (4.2K). The gap opens at 5-10 min (level 2: its army shrinks
  while paper's fills); later live grows at paper's rate (x2 behind). First 15 min: army <= 1 for 24% of the time
  (paper 13%), going to its camp 14%, fighting 31%, hunting 25%, heading to grounds 12%, resting 8%.
- AH runs = AA + rest from 75% army health until 90% (was 60% -> 75%; tested in session c with 2 runs only).
- AG runs (AA + lossAware 1, 36 bots): composite 8.9K, 16 deaths: no gain. Dropped.
- Every variant since Y lands at 8-11K: within noise of each other. By outcome (AA+AD, 60 bots): bots with no death
  and no wipe (5) reach a composite of 28.6K (paper 18.2K); wiped at least once, never died (34): 10.8K; died (21):
  8.4K. Wipes are the gap. TW runs: traced bots (botTrace 0-2, two runs each) to see how wipes unfold.
- TW traces (6 bots, 9 wipes): Morrow, going to its camp, 5 of 8 creatures 13-15 tiles behind (stuck on walls): a
  sparrow pack killed the 3 near it, the others came one at a time. Vela hunting a Thornback Hare with 4 of 8 bees
  11-12 tiles behind: same. Fight starts with a quarter of the army over 8 tiles away: 27% of 453 starts. Those
  fights lose 1.42 creatures (together 1.00) and wipe 5.1% of the time (together 0.5%): 7 of the 9 wipes.
  Followers walk straight at their place (no path finding, axis sliding only) and jump back only past 20 tiles;
  hedgehogs and beetles (95, at most 209 with catch up) cannot keep up with the shaman (215+).
- `-Djn.cohesion=true` (test): out of a fight its shaman walks at half pace while a quarter of its army trails over
  6 tiles (4 s at most, then 10 s at full pace so stuck ones pass 20 tiles and jump back); before a calm prey it
  waits (5 s at most, 6-14 tiles away) while a quarter trails. AI runs = AA + cohesion.
- AH runs (AA + rest 0.75 -> 0.9, 36 bots): composite 4.4K (x/1.16): much worse. Every stricter rule so far (AE
  ratio, AF safety, AG worth, AH rest) slows growth. AJ runs = AA + rest 0.45 -> 0.6 (less resting).
- AI runs (AA + cohesion, 36 bots): composite 10.5K (x/1.18; AA+AD 10.7K), wipes 43 (1.19 a bot; AA+AD 1.65),
  deaths 12 (0.33; 0.45). Fewer wipes, same growth.
- Level-2 fights are 64% mice and rats in every batch (AG's worth rule changed nothing: those fights come to it,
  aggressive rats and its creatures engaging anything within 5.5 tiles). With 6 rats a sparrow pack is ratio 0.62:
  over the live 0.6, under paper's 0.7, so live bots stay on rats (captures thrown away, a full rat army) until a
  rank lifts them. AK runs = AI with liveRatio 0.7, passiveRatio 0.75.
- AJ runs (AA + rest 0.45 -> 0.6, 36 bots): composite 7.4K, 24 deaths: worse. Rest 0.6 -> 0.75 stays.
  AL runs = AI again (cohesion baseline).
- Creatures in fights (TW traces, 23K samples): 58% attacking, 8% hit with no target (leash: the foe is over 8.5
  tiles from its shaman, kiting squirrels), 19% idle within 4 tiles of its shaman, 5% idle 4-8 tiles, 10% idle over 8
  (stragglers). Its shaman stands 3.5 tiles from the foe: its rear formation slots are ~6.5 tiles away, past the
  5.5-tile engage range. `-Djn.standTiles` / `-Djn.standHurtTiles` (test, defaults 2.5 / 4): AM runs = AI + 1.5 / 3.
- AK runs (AI + liveRatio 0.7 / passiveRatio 0.75): 10.7K, 18 deaths, 10-min 1.0K. AL runs (AI again): 9.5K; AI+AL
  (72 bots) 10.0K (x/1.12): cohesion no gain. AM runs (AI + stand 1.5 / 3): 9.9K, 10-min 1.2K (best early).
- Heroes (HP/HL logs): live heroes are dead (respawning) a quarter of the time (3.7 alive of 4.9 deployed at 25-30
  min); the hero share of power is about the same as paper (25-30%).
- Stalled bots: many sit at level 2 with a full army near 1K for 10-15 min, wiped by "easy" fights (Garn: 6
  creatures against 3 sparrows at 0.22, 2 kills; more sparrows joined, its creatures did 40% of their damage).
- Noise by minute (AI+AL, 72 bots): sd of log power 0.58 at 5 min, 0.74 at 10, 1.07 at 15, 1.0-1.2 later. Early
  tests now run 15 minutes and compare the 10/15-minute geo (paper 1.53K / 4.2K). AN = AM + ratios 0.7 / 0.75, AO =
  AM again (16 runs each, 15 min).
- AO runs (AM again, 15 min, 48 bots): 5/10/15-min geo 0.54K / 1.17K / 3.30K. AM+AO (84 bots): 0.55K / 1.20K /
  3.16K (x/1.12) against AI+AL 0.39K / 0.89K / 2.26K: the closer stand is +35-40% early (paper 0.44 / 1.53 / 4.2).
  AN (AM + ratios 0.7 / 0.75): 0.57K / 1.05K / 2.95K, no better. Deaths AM 0.47 a bot (AI+AL 0.38).
- AQ runs = AM again over 30 min (late game); AR runs = AI + stand 1.0 / 2.5 (15 min).
- AR runs (AI + stand 1.0 / 2.5, 15 min, 48 bots): 0.59K / 1.32K / 4.12K (paper 0.44 / 1.53 / 4.20), army at
  10 min 5.2 (AM+AO 4.5), deaths 9. Closer is better again. AS = stand 0.5 / 2, AT = stand 0 / 2 (its shaman hits).
- AS runs (stand 0.5 / 2, 15 min, 48 bots): 0.69K / 1.98K / 6.09K, army at 10 min 5.9, 10 deaths: AHEAD of paper
  (0.44 / 1.53 / 4.20). AT (stand 0 / 2, its shaman in reach): 0.63K / 1.66K / 4.75K, 15 deaths: worse. Its shaman
  1.5 tiles from the foe (just out of its reach, behind its creatures) lets the rear formation slots engage.
  AU runs = AS over 30 min (48 bots).
- AU runs (stand 0.5 / 2 + cohesion, 30 min, 48 bots): composite 22.2K (x/1.11) against paper 18.2K; 30-min median
  69.4K (paper 64K), geo 57.8K (paper 66.3K); geo 2.1K / 6.8K / 16.9K / 36.5K at 10-25 min (paper 1.5 / 4.2 / 10.8 /
  36.5); 4 live Rat King wins at 27-30 min; 24 deaths. GOAL REACHED. AQ (stand 1.5 / 3, 30 min): 15.2K.
- Folded into defaults (switches stay for tests): liveRatio 0.6, passiveRatio 0.65, dangerSim and wideAvoid on
  (=false turns off), rangedStand off, cohesion on, stand 0.5 / 2. Heroes log removed; side()/paperRatio restored.
- Clean-up: the failed switches are gone (campBatch, preyRungs, rangedMul, huntStand, sideNoShaman, safeShaman,
  lossAware, simPrey, shamanFights, rangedStand) with the [ARMY] trace; dangerSim, wideAvoid and cohesion are plain
  code now. Dev switches kept: liveRatio, passiveRatio, retreatAt, restBelow, restUntil, standTiles, standHurtTiles,
  levelWorth, farPacks, botTrace, watchBot.
- CF runs (v4.11.1, no flags, 48 bots): composite 17.2K (x/1.15), geo 1.6K / 4.9K / 13.2K / 27.0K / 50.2K at
  10-30 min, median 47K, 25 deaths, 3 Rat King wins (26-30 min). Same behaviour as AU (22.2K): 1.4 standard errors
  apart, noise. AU+CF (96 bots): 19.5K (x/1.09) against paper 18.2K. Committed as v4.11.1 (M48).
- Next ideas (the user's own play): farm one species to a full army, then the next rung; redeploy heroes often (a
  live bot walks back only for heroes adding 20% power, or within 70 tiles); deaths are used to buy Leadership and
  Taming (bots buy at every camp visit, also on respawn).
- Hero updates (after v4.11.1): bots leave on average 15% of their power in better heroes not yet deployed (HB, 12
  bots: over 8% in 36% of the samples). HT runs (walk back for heroes adding 8% of its power, was 20%, 48 bots): gap
  7.7%, 20% more camp trips, composite 17.4K (x/1.12) against 19.5K: no gain, the walk costs what the heroes bring.
  Not kept. One species to a full army: bots already do it (a partial army fails the 0.6 ratio of the next species).

## Session 2026-12-24: rivals on paper keep the live pace (5.27.0)
- Goal: beyond 24 tiles (paper) a rival goes through the island as fast as a live one, so the curve tuned on live ones holds in the shipped game.
- Compare: `gawk` the minutes at which levels are reached and the elites, mini bosses, bosses beaten an hour, live (`dragon.sh`) against
  `-Djn.botsMode=paper`. Live, three rivals: elites 5 (first 100 min) to 20-28 an hour, mini bosses 2-25, bosses 10-20; level 5, 10, 16, 20, 26 at 24, 70, 157, 247, 428 min.
- Works: odds and losses by the simulator (`fightOdds`, `addPaperSide`); allies within 30 tiles; wandering at the grounds of the prey (22 alliances an hour
  live, 17-22 on paper, 4 when they wandered all over); an elite beaten on paper gone for every paper rival; `FAR_PACKS_PER_MINUTE` 0.5 (1.5 before kills were shared);
  `FAR_GUARD_TIME` 2. Result, 7 games:
  25, 52, 93, 52, 117, 194, 103, 83, 168, 81 min against 28, 48, 79, 98, 124, 137, 159, 173, 256, 318 live. Untested: why zones 7 to 10 go faster (live bosses are called
  back 10-20 times an hour, never on paper; no walk to a boss on paper).
- Did not work: guard's pace in the formula (stuck in zone 3); an ally anywhere in the zone (the dragon at 7 h); packs 0.65, 0.35, 0.25 without the elite rule (0.35 and 0.25
  alike: elites, not packs, set the pace).
- The player's bot: `PASS_S`, `HELD_S` (a dead end by the Hive Mother), `fightFoe` leaves what ignores its side.

## Session 2026-12-21: rivals to the Ember Dragon, stuck traps (5.4.15)
- Test setup: `build/bench/i51/dragon2.sh <snap> <HH:MM> 1 2 3` (new Adventures, live rivals KIND, HONORABLE, VENGEFUL from zone 1, the
  god player idle in zone 10, x64, no frame cap; a game ends when its 3 rivals beat the dragon); summary `P=dragon-<snap>-
  build/bench/i51/dragonsum.sh 1 2 3`; one seed again with extra JVM options: `JX=... TAG=... build/bench/i51/replay2.sh <snap> <seed> <until>`.
- 5.4.14: 8 of 9 rivals beat the dragon (the first at 11.3 game hours). Two traps:
  - zone 6: a respawn landed in a closed ring of rocks (BotShaman.spawnSpot drew a tile 15-45 tiles from the waystone with no walk
    check): 1.67 % of zone 6 respawns, no other zone; Kesh stayed 495 h.
  - zone 7: a one-tile notch at 1661,346, the reachable tile nearest the Ice Wyrm lair, caught 8 of the 9 rivals there (up to 8.8 h).
    Its step search found the way out every time; its own 11-12 creatures, crowding below it toward formation slots inside the rock,
    pushed its shaman 0.145 tile a step into the rock while it walked 0.06 out.
- 5.4.15 (what works): a shaman is never pushed by its own army and heroes, the player's too (the user: "the army too should not push the
  shaman"); a respawn only on a tile it walks to the waystone from (a flood fill 80 tiles around, zones up to its own). Seed 1 replayed
  as 5.4.14 then the fix switched on at the stuck moment: out within 2 s. Dragon run: 9 of 9.
- Open (seen in 5.4.15's seed 2, older than it): a wild Bear across a thin diagonal rock wall (zone 6, 1130,611) held Ruk and Vela about
  60 h: their creatures target it and stop at the wall, it stops at the wall too, nothing gets hurt, and the fight step stays on
  "fighting" while any creature targets it. Idea: a fight that hurts nobody for 20-30 s marks that foe out of reach for a while.
- 5.4.16 (the user: "Fix it and push them"): a fight in which nobody is hurt for 20 s (its foe's combatTimer, reset by any damage taken or
  dealt, and 20 s on that foe) marks the foe out of reach for 2 minutes (BotBrain.futile; fightFoe and the 8-tile fallback skip it). Seed 2
  replayed with the rule on at the held moment: both leave 20 s later. Dragon run: 9 of 9, seed 2 in 14.4 h (92.3 h); the rule fired once
  in 3 games; seeds 1 and 3 identical to 5.4.15.
- Open after 5.4.16 (seen in 5.4.17's tuning runs, 1-2 rivals in 36, all in zone 6): (a) a wild Harpy (ranged) just behind a thin rock
  wall with diagonal gaps shot a rival's army over it, never hurt: its hits kept resetting its combat timer, so 5.4.16's rule never
  fired; the rival stayed "fighting" 27 game hours, army full, level fixed (no fight ever ended: no XP). (b) A Troll pack in a pocket
  walled off from the rival: it stood 4.4 tiles away "hunting Troll" 33 game hours; no line of sight, so its creatures never went for
  it, no fight began, and no rule looked at a hunt.
- 5.4.18 (the user: "push then fix"): (a) BotBrain.futile looks at the foe's Unit.hurtTimer (seconds since it last took damage, set in
  World.damage) instead of its combat timer: a foe never hurt for 20 s is left 2 minutes even when it hits back. (b) A hunt by its
  prey (within its stop distance + 1 tile) with its army not engaged for 20 s leaves that pack's leader alone 2 minutes; pickPrey skips
  packs whose leader is left alone. Replays (bench patch fix4at.pl, rules off before -Djn.fix4At): seed 25 of the 5.4.17 F6 set as
  5.4.17 to 35 500 s (checksums the same), then Seren leaves the Harpies at once and is in zone 7 290 s later; seed 21 of F3 (its
  guard values) to 38 600 s, then Dorn leaves the Troll 20 s later, beats the zone 6 boss and reaches zone 7.
  Dragon runs (the F6 seeds 25-36, 36 rivals): 36 of 36 beat the dragon at 18.1-30.0 h (median 23.6 h; F6 34 of 36), no rival with
  the same status line 1 h or more (F6: 2 frozen); the fight rule fired 77 times, the hunt rule 136 (F6's old rule 38); frame rate
  the same (400 s bench: 1 086 and 1 124 frames a second for 5.4.17, 1 089 and 1 119); no errors.
- 5.19.0 (issues #54 and #56: "they miss something to be as quick as the players"). Median minutes of 18 live rivals to zones 2 / 3 / 4:
  before 36 / 114 / 168; next zone at once (or without the boss, gate open and its species beaten) 32 / 65 / 108; + the 10 s call
  (BossCall for rivals) 26 / 64 / 108. The user's game: zone 3 at 34, zone 4 at 68, four bosses in 132, each beaten 3 to 11 times.
  Paper: 71 / over 120 before; 1.5 packs a minute (0.9) and a guard again after 60 s: 28 / 55 / 100. At 1.8 packs: 26 / 54 / 86.
- No gain, taken out: larger packs asked of a hunting ground; strong species' small packs early (zone 2 at 66, or the same at half);
  fair odds 0.3 or 0.2 for guards (28 / 65); walking past packs under 5% of its strength (30 / 71 / 112) and keeping on to a guard when the odds
  fall on the way (34 / 74); elites judged by the simulator, not the paper formula (36 / 88, wins them all but later); live fight ratio 0.8
  (26 / 64 / 112); a kill's worth by the level it gives (26 / 64 / 108); four boss copies taken along (26 / 61 / 102: 6 minutes for 155 more
  boss fights, too many for so little).
- Still open: they walk minutes toward the Old Grey Badger, turned around by packs on the way (one call in 18 rivals; the user beat it 11
  times). They lose 40-60 creatures on Rabbits meanwhile.
- 5.20.0 (issue #53): allies in the same zone share every kill. 18 live rivals, about 35 alliances and hires a game of 108 minutes: zones 2 / 3 / 4 at
  19 / 46 / 72 minutes (26 / 64 / 108), 12 of 18 in zone 5 by 100.
- 5.28.0 (issue #60): the opposite: allies divide every gain by their number, and a creature joins one of them by lot.
- 5.29.0 (issue #62): a boss gives a key, 1/n of it to each of n allies. With a whole one a rival walks to the gate before anything else (far: at
  once); with a part, `bossAgain` sends it back to the boss, so nothing new was needed there.
- 5.30.0 (issue #63): allies in the same zone keep 40% x (1 + average / greatest power) each. As two factors on damage dealt and taken, not on the
  units' own numbers: nothing to undo when the alliance ends. Not tried: rivals weighing that price before they ally (they ally by personality, as before).
- 5.21.0 (issue #52): Difficulty. Hard, Traitor + Honorable + Mercenary, 18 live rivals: zones 2 / 3 at 15 / 34 minutes (Normal: 30 / over 50);
  Abomination, Kind + Honorable + Vengeful: 18 / 34. The bench's player stands in zone 10: `-Djn.autopilot.zone=1` to have it met.
- 5.23.2 and 5.24.0 (the user: "look for the best growing in a minimum time"): Growth picks the mini boss worth the most a minute, not the least
  beaten. 18 live rivals, zones 2 / 3 / 4 / 5: 19 / 46 / 72 / 100 before, 12 / 36 / 61 / 90 now. Whole games: the dragon after 14.5 to 16.2 h, as before.
- 5.24.1 (the user: "there is no only mini bosses that help to grow"): Growth compares hunting, elites and mini bosses. 5.24.0 compared mini
  bosses with each other only: in zone 6 rivals fought them at odds of 0.34 to 0.59, for 65 to 83% of their army each time, and left the elites
  alone once their heroes were unlocked (never lost there: 400 won, 1 lost).
- What the comparison needs, each found by games gone wrong without it: the creatures lost and the time to catch others; essence and gold (else
  rivals walk to elites all through zone 1: zones 2 to 5 at 16 / 38 / 68 / 108); the losses in power, not in heads (the weak fall first); the real
  odds (rivals win 78% of what the simulator puts at 40 to 50%; else zone 5's boss at 100 minutes instead of 77); the real hunting pace (3 to 5
  fights a minute, a third of them with the species looked for: 2.5 packs, not 5); an end: at the top of a zone an army loses 5 creatures a minute,
  so what it catches no longer adds up, and only the level helps (level 43 after 150 minutes of hunting in zone 10, 355 of walking from elite
  to elite: the dragon at 16.5 to 19.1 h). Hence: 15 minutes without a new peak, it hunts, but for the heroes it has not.
- That end by "power up 10% in 5 minutes" (`powerGrowing`) comes too late, it goes up and down; elites whose hero still learns keep it walking for
  hours (level 43 after 234 minutes).
- Why they died in late zones: the fight ratio does not see a blow that hits a whole army, and the strongest species' grounds were the boss's
  lair. 14 tiles kept from a guard whose odds are under 45%. Fewer deaths, but alone it slows zone 9 (boss after 318 minutes, 230 before): three
  rivals who meet at the boss by chance beat it together at 1-6% each. Not tried: counting the allies near when it judges a boss.
- No gain, taken out: elites by growth without counting losses, essence or gold (18 / 49 / 73 / 103; from zone 9, 30 lost fights with the boss
  and no win); the boss only at 75% while a mini boss is there (13 / 40 / 64 / 92).
- An odds answer older than a loss sent rivals to fights they lost: one fight worked out a step, but never an answer from before the army shrank.
- 5.25.0 (the user: "make sure the rivals use the best strategies when they are in a zone"). Measured zone by zone with ONE Honorable rival alone
  (8 whole games), harder than three who share kills: minutes in zones 1 to 10: 18, 47, 59, 66, 126, 152, 184, 629, 418, 305 (33.4 h).
- Alone, most boss "fights" of zones 5 to 10 were not chosen: 227 at zone 8's boss for 8 wins, at odds under 10%. The lair stands on the road and
  the hunting grounds were behind it. Now: grounds on the near side, roads and long paths around lairs, a pull back in the middle of a fight, and
  an escape that sees guards further than 10 tiles ("avoiding Crystal Queen" walked at her). Such fights in zone 8: 14 in 6 h, then 1 in 4.4 h.
- The simulator is too hopeful at the bosses of zones 3 and 4 (45 to 70% won 25%). From 60%: zone 5 after 4.7 h instead of 5.0, with 12 boss
  fights instead of 41. From 75%, or 15 points more after each loss: 5.0 h, no gain.
- Deaths: charges (a dash through them: zone 2 deaths 12, then 6), Spore Imp blasts (walks out), hits of 20% of its health (stands 3 tiles back):
  zone 8 deaths 12 in 6.4 h, then 0 in 4.4 h.
- A long path through the lair held a rival 60 minutes between "going to its camp" and "avoiding": experience an hour in zone 8 1.1e23, then 2.1e23.
- No gain, taken out: looking further for good packs (preyNear 15 to 30: the same once the paths go around); a level worth 1 or 2.5 times its power
  instead of 0.3 (2.0e23 an hour each).
- In zone 8, half the experience comes from Crystal Golems, a quarter from elites, a fifth from Cave Trolls: they hunt the best there is. How long
  a late zone lasts is the level its boss asks (8 to 9 thousand golems a level at level 34): numbers, not play.
- 5.26.0, no gain, taken out: held up on its way, a rival walks through the packs it would beat (ratio up to 0.8 or 0.65 instead of 0.45). 11 of 12 give up
  reaching the Saffron Cranes in zone 3 (single Lizardmen wander into the pass at 770,1287, it keeps 10 tiles from each), 9 of 12 the Storm Albatrosses.
  Everywhere: 4 give up, zone 4 after 65 minutes instead of 55, 34 deaths instead of 26. On trips to a merchant only: 8 give up, 65 to 67 minutes.
- 5.26.1 (what works): not pushed by its allies' creatures either (friendsOf in World.move): Ilsa and Nyx, allied, stood 17,000 s in the nook at
  1661,346. The zone it plays stays its own while its goal lies there or beyond (BotWalk.goesTo): zone 8's entrance is a tongue, every path out of it
  cuts zone 7, 614 stuck spells in 20 games. Elsewhere stuck spells cost a rival 15 to 40 minutes a whole game, not looked into.
- 5.26.0, the same brain on the player's shaman (PlayerBot, F12 "play"). What a player lacks: a camp in a zone he reached without beating the boss (he
  stood 38 minutes trying to walk back past it), potions carried, half a pace, more than 8 directions.
