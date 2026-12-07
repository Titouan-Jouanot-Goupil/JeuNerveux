# Handoff: game difficulty (from v4.14.2, 2026-12-06)

A brief for a new Claude session that works on the game's difficulty. Read it first, then the files under
"Read next".

## Starter prompt (copy into the new session)

> Read HANDOFF-DIFFICULTY.md first and carry out "The user's direction". Settle its open points with me before
> changing anything, measure before and after, change one thing at a time, and commit each kept change as a
> milestone.

## The user's direction (decided 2026-12-07)
The user's words: "i want the difficulty to be greater : it should be a real challenge to kill the firsts members
of the next specie, instead of giving shaman a full army when respawn they can buy the tame +1 camp skill and go
back to the previous zone to famr the last specie and win in the zone 2".

Then, after a long run of their own: "i did a long run, the bots were able to cope with me, i won but they were
pretty good. The problem is that it is easy to go forward and win, it takes time but it is not too hard as long as
we take our time. Make it harder, like the "roulette russe"".

Decisions (the user's answers):
1. **Every new species gets harder:** each step up the ladder, inside a zone and at a zone entrance.
2. **Target, in real play** (with abilities, potions and heroes): a full army of the species just below **rarely
   wins, about 20%**, against the first pack of the next species.
3. **No full army at a waystone start**, for the player and for bots (issue #20):
   - Player: `AdventureMode.java` around line 266, "The army expected at that zone's entrance" fills the army with
     the strongest species of the zone before. Remove it.
   - Bots: `BotShaman.respawnAt`, `n = z > 0 ? Math.max(rank(Upgrade.COMPANIONS), armyCap()) : ...` (4.13.1).
     Back to the companions only.
   - What is left is **Companions**, the user's "tame +1 camp skill" ("Start each run with +1 tamed creature"):
     5 ranks, 60 essence, x2.5 a rank. At a waystone it gives the strongest species of the zone before (issue #19
     called it useless; now it matters).
   - The player then walks back into the zone before, farms its strongest species to a full army, and returns.
4. **Bots play by the same rules and may be slower:**
   - They must learn to walk back to the zone before and farm its strongest species after a waystone respawn.
     Check what `BotBrain` does today with only its companions.
   - No 90-minute limit any more: measure their new pace and report it.
   - Over the user's long run, bots kept up with them and played well. They should still be able to follow under
     the harder rules.
5. **Patience must not make it safe ("roulette russe"):**
   - Today, taking your time removes the risk. Every fight that moves you forward should stay a real gamble, even
     for a careful player.
   - What makes patience safe today:
     - Farming the species you already have is easy, and xp from species below your level drops but stays safe.
     - You can retreat: packs give up 4 s after losing sight of you, and bosses keep a 7-tile leash and go home
       to heal (`AdventureMode.BOSS_LEASH_TILES`; MECHANICS.md still says 10, so fix it).
     - The shaman heals easily: he regenerates 1.5% of his max health a second after 7 s out of combat,
       anywhere (`World.REGEN_DELAY` / `REGEN_RATE`, World.java around line 443). Potions drop from 3.5% of kills
       and Rally heals him 15%. The army heals only from Rally (25%) and the Healing Draught (30%).
     - A death keeps your level and xp (4.14.0, at the user's request; kept, decision 8).
     - A waystone start gives a full army (removed by decision 3).
   - More ideas to propose (each needs the user's yes):
     - More packs of the next species roaming into the farming grounds.
     - Less healing (fewer potions, a smaller Rally heal).
     - A lost fight costing more of the army.
6. **A camp hut heals the army** (issue #11, the user wants it):
   - Today only the shaman and wild creatures regenerate (the `u.isPlayer || u.team == Unit.TEAM_WILD` test at
     World.java around line 443). Huts heal nothing.
   - New: near a camp hut (the start and every opened waystone), the army and the heroes heal little by little.
   - Suggested: within `CampHut.REACH_TILES` (4 tiles, the hero deploy range), at the shaman's rate (1.5% a second
     after 7 s out of combat). Confirm the rate and the range with the user.
   - Bots too (same rules): a live bot's army heals near a hut.
7. **Elites are stronger, and no more common** (issue #17):
   - Keep how often they come: `World.eliteChance`, 1 pack in 25 by day, 1 in 12.5 at night.
   - Today they sit between the zone's strongest regular rungs: top - 2.5, top - 1.5, top - 0.5
     (`AnimalType.java` around line 251), in packs of 1-2.
   - How much stronger is an open point (below).
   - A tamed elite and an elite hero (after 3 kills) come from the same species. Decide with the user whether they
     get stronger too, or only the wild one (`fix_wild` vs `fix_tamed`, or a wild-only multiplier).
8. **A death keeps the shaman's level and xp** (confirmed again): do not change it.
9. **Test order (the user): paper bots first, then live bots**, to measure the difficulty.
   - **Baseline first, on the current build, before any change:**
     - Paper: `ZONE=10 tools/bench/batch.sh PA paper 380 16` (48 bots; the last paper figures are from v4.13.0).
     - Live: the v4.14.2 check (zones 48 / 73 / 64 / 66 min, zone 5 at a median 259).
   - **For each change, paper bots first.** They need the same rules as live bots: no full army on a waystone
     respawn (`BotShaman.respawnAt` serves both), and going back to farm the zone before. Paper fights already count
     Rally and War Cry.
   - **Once paper bots look right, run the same change with live bots** (`real`, 48 bots).
   - Bots will be slower, so 380 minutes may no longer reach zone 5. Run longer if needed, and report how far they
     get and when.
   - Compare with `zones.sh -v` (minutes per zone, deaths per zone, where the time goes) and `pw.sh` (power).
10. **Fewer species per zone, x3 power between species, truly new bosses** (the user's last request:
    "there is too many species per zone : i want less species / that way you can add truly new species as boss and
    mini boss (and dont recycle classic species) / you will fine tune with the tests, but is it possible to make x3
    power between species ?"):
    - **Fewer regular species per zone.** Today: 10 / 9 / 10 / 10 / 10 / 8 / 10 / 9 / 10 / 7 (zones 1-10, rungs 0-92).
    - **x3 power per rung** (was x2):
      - Change one constant: `Progression.RUNG_STAT` = `Math.pow(3, 2.0 / 3)` (health and damage x2.08 a rung).
        Power = sqrt(health) x damage per second, so stats x m give power x m^1.5.
      - The user chose x2 over x3 earlier. They now ask for x3, to be fine-tuned with the tests.
      - With **6 species per zone** (60 rungs), the strongest species ends near today's power:
        3^59 ≈ 1.4e28, against 2^92 ≈ 4.9e27 today.
      - The shaman's health stays about x3 per level: 1.5 rungs a level, 2.08^1.5 ≈ 3.0 (today x3.2).
      - With 5 species per zone the end is 3^49 ≈ 2.4e23; with 7 it is 3^69 ≈ 8e32.
    - **New species for every boss and mini boss**, not a classic species made bigger:
      - Today several are copies: the Rat King (rats), Alpha Fox (foxes), Wolf Alpha, Hellhound Alpha, Hive Mother
        (bees), Goblin Chief / Warlord (goblins).
      - Bosses are rows with `kind` boss or miniboss in `creatures.csv`. Looks are drawn from `body` + `features` by
        `PixelSprites` (bodies: quadruped, bird, insect, spider, scorpion, serpent, slime, biped, hopper, wisp,
        drake, dragon).
      - "Truly new" may need new bodies or features in `PixelSprites`: ask the user. Original designs only.
    - **What it touches:** everything tied to rungs.
      - `creatures.csv` (species rows, pack sizes, corrections) and `Progression` (zone bases, entry levels, shaman
        health, xp, camp ranks).
      - `AnimalType.BOSS_HP`, elite placement, the zone sizes on screen, and the bestiary.
      - Paper bots, then `BalanceSim tune` and a full retune (the user's "retune, keep pace" rule, except for the
        new harder targets).
      - Saves store hero kills by species name (`hero.kills.<NAME>`), so removed species lose theirs. Bump
        `SaveData.BALANCE` (now 6) and ask the user how to treat old saves (last time: refund and reset).
      - MECHANICS.md and README-LARGE tables (species per zone, rungs, powers).
    - **Suggested order (confirm with the user):** do the new ladder first (fewer species, x3, new bosses). Then
      tune the ~20% step on it, then elites, huts and the waystone rule. Tuning targets on the old ladder would be
      thrown away.

Open points: ask the user, do not guess.
- **Zone entrances:** today a full army of the zone before's strongest wins 0-6% alone and ~65% with the boss hero
  and 3 copies. Should the ~20% target apply with the boss hero and copies too?
- **The first species of the game:** today the shaman alone beats packs of mice 75% of the time
  (`FIRST_TARGET`). Is it part of "every new species"?
- **Bosses:** the user's rule is a ~25% first defeat with a full army of the zone's strongest species. Bosses are
  not part of this request. Keep them as they are in real play unless the user asks (careful: if the simulator
  starts counting abilities, the boss multipliers it prints change too).
- **Companions:** are 5 ranks enough now that it replaces the full army?
- **Elites, how much stronger:** for example, above the zone's strongest regular species, so a full army of
  that species usually loses to one. Let the user pick the target.
- **Hut healing:** the rate and the range (suggestion in decision 6).
- **Species per zone:** how many (6 keeps today's end power with x3), and which species to keep in each zone
  (propose a set that keeps the roles and behaviours varied).
- **New bosses:** how new the looks must be (new bodies in `PixelSprites`, or new combinations of today's), and
  whether the user wants to name or describe them.
- **Old saves:** refund and reset like 4.1.0, or something else.
- **Issue #24:** Spirit Bolt "should deal a percentage of our pv". It already deals 8% of each creature's max
  health (2% on bosses). Does the user mean a % of the shaman's own health, or a bigger % of the enemy's?

How to get "about 20% in real play" (pick one and say why):
- **What the simulator does today** (`tools/BalanceSim.java`, lines 72-79):
  - Targets: `TARGET` 0.5 (the species just below), `FIRST_TARGET` 0.75, `WEAKER_MAX` 0.10, `ENTRY_TARGET`
    0.25, `ENTRY_HERO_TARGET` 0.65, `BOSS_TARGET` 0.25.
  - `tunePack` searches pack sizes to hit `TARGET`; `tune` writes `creatures.csv`.
  - It leaves out Rally, War Cry, Spirit Bolt and potions, so real fights are easier than its numbers.
- **(a) Count the abilities in the simulator, then tune to 0.2.** Paper fights in `BotShaman` already model Rally
  (+25% health) and War Cry (x1.69 over a 7 s fight) since v4.13.0; reuse that model.
- **(b) Measure in the real engine:** spawn packs (`-Djn.spawn=<id>:n`) in front of an army of the species just
  below and count wins, to find the simulator target that gives ~20% in real play.
- **Which lever:**
  - Bigger packs: more xp, essence and taming per pack too.
  - A stronger `fix_wild`: each wild creature is stronger, and tamed copies stay the same (`fix_tamed`).
- **Expect the whole game to slow down a lot.** The user's zone-1 pace (90K at 30 min, Rat King at about 39) will
  no longer hold. Paper bots read the same numbers, so check them too, and ask the user to play-test.

Related issues on GitHub (titles only, no text):
- #20 no full army past zone 1 (decision 3).
- #19 Companions useless (it now replaces the full army).
- #17 elites are not strong enough (decision 7).
- #24 Spirit Bolt percentage (open point above).
- #18 bosses pulled out of their zone heal when they go home, because they ignore you.
- #21 the zone 2 forest is too dense.
- #12 buy camp upgrades without dying.
- #11 standing near a hut should slowly heal the army too (decision 6).

## Where things stand
- Java 21 Gradle game, Adventure mode on a 10-zone world. v4.14.2 committed (`a448666`); this handoff and
  `tools/bench/` committed after it (`e2d89c5`, `f1cdfff`).
- **Nothing pushed** since v4.11.0 (v4.11.0 to v4.14.2 are local only). Ask before pushing.
- Build: `export JAVA_HOME="C:/Program Files/JetBrains/IntelliJ IDEA 2025.3/jbr" && ./gradlew classes -q` (or
  `jar -q`). No Python on the machine: use bash, perl, gawk, or Java single-file programs.
- Milestone workflow, for every kept change:
  - Commit as `vX.Y.Z feat: - item - item`, ending with the Co-Authored-By line.
  - Add a row to the MILESTONES.md table and a section with a "Checks:" paragraph.
  - Bump `build.gradle`.
  - Update the READMEs and MECHANICS.md.
  - Replace the root jar (`git mv` the old one, copy `build/libs/JeuNerveux-X.Y.Z.jar`).

## How difficulty is built today
Full numbers in MECHANICS.md. In short:
- **Species ladder** (`Progression`, `AnimalType`): power = square root of health x damage per second.
  - Each rung doubles power: health and damage x1.59 each (`Progression.RUNG_STAT`).
  - Within a zone, each species is one rung above the one before. A zone's weakest species is one rung above the
    zone before's strongest.
  - Strength comes only from *which species* the army holds. Levels and the camp add no damage.
- **Corrections** `fix_wild` / `fix_tamed` and pack sizes live in `src/main/resources/creatures.csv`, measured by
  `tools.BalanceSim tune`.
- **Bosses:** `AnimalType.BOSS_HP` per zone.
  - Target: a full army of the zone's strongest species, with the camp ranks 20 minutes buy, wins the first
    defeat about 25% of the time.
  - A boss copy fights like 3 creatures of the zone's strongest species. The lone shaman plus the boss hero never
    win.
- **Shaman health** (`Progression.shamanHpMul`): follows the creatures of the level *before* his own (`HP_LAG` 1,
  test switch `-Djn.hpLag=0`). About x3.2 per level.
- **Camp** (`Upgrade`, `Progression.campRank`):
  - Every upgrade costs exponentially more; Leadership x3 per rank.
  - The rank expected in a zone is what 20 minutes of that zone's essence buy, counted separately for each upgrade
    (`Item.INCOME_PACKS_PER_MINUTE` = 4).
- **Enemy pressure:**
  - Packs and night: 18 packs around the shaman (`OpenWorldSpawner.TARGET_PACKS`); elites 1 pack in 25, twice as
    many at night (`World.eliteChance`, `World.DAY_SECONDS`).
  - Behaviour: packs roam and chase with no leash (`World.roamPack`, `World.wildBehaviour`), and species fight
    each other (`World.RIVAL_TILES`).
  - Shots fly straight and can miss: 76% land.
- **Helpers:**
  - Taming: 50% base (`World.CAPTURE_CHANCE`, +5% per rank).
  - Potions: 3.5% of kills (`World.POTION_CHANCE`).
  - Abilities: Rally, War Cry, Spirit Bolt (`Abilities`).
  - XP from species below the shaman's level is halved per level of difference (`World.xpLevelMul`).
- **Cycles:** after the Ember Dragon, enemies +50% per cycle and rewards +25% (`AdventureMode`, `w.enemyMul`).

## Levers (where to turn each knob)
| Lever | Where | Today | Moves |
|---|---|---|---|
| Strength step per rung | `Progression.RUNG_STAT` | x1.59 (power x2) | The whole ladder: needs a full `BalanceSim tune` (about 25 min) and a retune of the bosses |
| Pack sizes, wild corrections | `creatures.csv` (`tune` writes it) | ~50% win for the species just below | Fights inside a zone |
| Boss strength | `AnimalType.BOSS_HP` | First defeat ~25% (13-47%) | Boss walls |
| Shaman health | `Progression.shamanHpMul`, `HP_LAG` | One level late | Deaths, especially to ranged foes |
| Camp prices, rank pace | `Upgrade`, `Progression.campRank` | 20 min of essence per upgrade | Time to grow |
| Taming chance | `World.CAPTURE_CHANCE`, Taming rank | 50% (+5%/rank) | Army growth speed |
| Packs around the shaman | `OpenWorldSpawner.TARGET_PACKS` | 18 | Pressure and farming speed |
| Elites and night | `World.eliteChance`, `AdventureMode.ELITE_MIN_PROGRESS` | 1 in 25, x2 at night | Spikes |
| Potions | `World.POTION_CHANCE`, Herbalism | 3.5% (+2%/rank) | Sustain |
| XP curve | `World.xpLevelMul` | Halved per level below | Levels, health, army size |
| Wild AI | `World.wildBehaviour`, `roamPack`, `RIVAL_TILES` | Chase, no leash | How often you get caught |
| Cycle scaling | `AdventureMode` (`enemyMul`) | +50% per cycle | Late game only |

Paper bots and the simulator read the same constants (`BotShaman` uses `shamanHpMul`, `CAPTURE_CHANCE`, `campRank`,
`xpLevelMul`). A change there also changes paper bots: check them too.

## Measures (the yardsticks)
- **The user's own play** (zone 1): about 90K power at 30 game minutes, Rat King at about 39 minutes.
- **Live bots, v4.14.2** (48 bots from zone 1, 380 game minutes):

  | | Zone 1 | Zone 2 | Zone 3 | Zone 4 |
  |---|---|---|---|---|
  | Median minutes in the zone | 48 | 73 | 64 | 66 |
  | Deaths per bot in the zone | 0.6 | 4.5 | 2.2 | 1.2 |

  - They reach zone 5 at a median 259 minutes; all 48 by 308.
  - Zone 2 is the spike. Goblin Archers killed a level-5 shaman with two arrows before bots learned to dodge.
- **Paper bots, v4.13.0:** 39 / 51 / 27 / 26 minutes in zones 1-4, zone 5 at a median 153.
- **Simulator targets:** README-LARGE "Balance targets" (win rates per fight type, with results).
- Bots are a proxy. Live bots are slower than the user in zone 1 (zone 2 at 48 minutes against a Rat King at 39).
  Ask the user to play-test anything that matters.

## Tools
- **Balance simulator.** Build the classes, then:
  `"$JAVA_HOME/bin/java" -cp "build/classes/java/main;build/resources/main" com.example.app.tools.BalanceSim [cmd]`
  - No cmd: the full report (ladder, zone entrances, bosses, shaman health).
  - `tune`: about 25 minutes; rewrites `creatures.csv`.
  - `probe <id>`: a boss's win rates over a range of strengths (`-Dsim.from/to/step`).
  - `cost`: boss fight win rates and the army share lost in a win.
  - `solo`: the lone shaman and hero against the wild boss.
  - `camp`: camp ranks and the shaman table.
  - `gold`: gold per minute and item prices.
  - `phoenix`: the Ashborn Phoenix against late-game armies.
  - The debug panel (F12, Tools) runs the same commands.
- **Bot bench** (`tools/bench/`, bash; logs, saves and snapshots go to `build/bench/`, or `$BENCH`):
  - `pace.sh <name> real|paper <min>`: one run with 3 bots (Kind, Honorable, Vengeful) from zone 1, a god player
    sent to zone `$ZONE`, speed 6. Extra flags go in `$EXTRA`.
  - `batch.sh <prefix> real <min> <n>`: n runs at once.
    - Example: `ZONE=10 tools/bench/batch.sh LA real 380 16` is 48 bots and takes about 3 hours.
    - Run it in the background.
  - `zones.sh [-v] <runs>`: minutes to reach each zone, minutes per zone, deaths, and where the time goes.
  - `pw.sh <runs>`: median power at the end. `table.sh` / `comp.sh`: zone-1 power every 5 minutes.
  - `bench.sh <runs>`: zone-2 bench summary (deaths, top killers).
  - Bench from a later zone: `EXTRA="-Djn.botStartZones=2,2,2"`, 60-90 minutes, 24 bots.
  - Snapshots of `build/classes` are taken at launch, so you can rebuild while runs go on.
- **Autopilot** (a scripted player): `-Djn.autopilot=<seconds>`; logs FPS, level, army, kills, zone.
  - `-Djn.autopilot.mode=boss`: it fights its zone boss again and again (with `-Djn.respawn`).
- **Always use `-Djn.saves=<folder>` in tests.** The user's real saves are in `~/.myapp/jeuNerveux/saves`.
- More debug switches: README-LARGE "Launch options" (`jn.spawn`, `jn.god`, `jn.openGates`, `jn.weakGuards`...).

## User rules to keep
- **Never** make a boss or mini boss stronger after each defeat (no scaling with kills). Use fixed strengths.
- A far over-levelled shaman with a lone hero may still beat a boss: a reward for grinding. Do not "fix" it.
- Optimisation never changes gameplay: no fewer packs and no smaller rings *to save CPU*. Changing them for
  difficulty is a gameplay choice: ask first.
- Power = square root of health x damage per second. The ladder was x2 power per rung (the user had dropped
  x3); on 2026-12-07 the user asked for x3 with fewer species per zone (decision 10).
- After a balance change, "retune, keep pace": the same win targets and the same play time, unless the user asks
  otherwise.
- A boss's first defeat is about 25% with the zone's strongest species (the user chose 25%, not 40% or 50%).
- Camp upgrades are exponential (Leadership x3). Each upgrade gets its own 20 minutes of essence.
- Shaman health stays one level late (the user's rule, kept in v4.14.1 because dodging was enough).
- Level 1 health stays 100 (the user reverted 50).
- Ask before adding achievements.
- The shaman kites only when alone and stays behind its army (bots).
- Use IntelliJ's JBR 21 as JAVA_HOME. Ask before installing any SDK.
- Keep the user's email and personal details out of anything sent outside.

## Lessons from past balance work
- **Noise:** at 24 bots, zone timing is noisy (the same setup gave 12 and 17 of 24 bots in zone 4). Decide on 48
  bots. Deaths per bot are steadier than times.
- **The simulator is harsher than real play.** It ignores abilities, regular heroes, potions and summons: live bots
  won 7 of 7 Rat King fights at paper odds of 1-47%.
- **Boss fights flip from lost to won within a few percent of boss strength.** Probe before changing `BOSS_HP`.
- **Zone entrances are ladder walls:**
  - Ratio of a full army of the rung below against the next rung's average pack: 0.30-0.63 in zone 1, often
    0.9-1.7 in zones 2-4 (up to 6.9: swamp witch against wisp).
  - In live play, a death spiral on arrival is the risk. A waystone start gives a full army of the zone before's
    strongest species (bots too since v4.13.1); without it, bots in zone 2 kept dying.
- **Ranged foes decide deaths:** straight shots plus dodging cut zone-2 deaths from 10.7 to 3.7 a bot an hour.
- **A death keeps the shaman's level and xp** (v4.14.0). Dying costs the army and the walk back, not levels.

## Read next
- MECHANICS.md: every rule and number, with its source in code.
- README-LARGE.md: "Balance targets", "Launch options", "Dev tools", "Testing".
- MILESTONES.md, balance history:
  - M10 / M11 (v2.0.0, v2.1.0): balance pass, "hardcore balance".
  - M17 (v3.2.0): ladder rebalance.
  - M19-M21 (v3.4.x): bosses, heroes, kill the weakest first.
  - M31 (v4.0.0): new power formula, full retune.
  - M32 (v4.1.0): exponential camp, much harder bosses, shaman health one level lower.
- FEATURE-LIVE-BOTS.md "Goal 2": the bot benches and what was tried.
- HANDOFF.md: local working notes (gitignored).

## Issue #15: optimisation (a separate task, the user's method)
The user's words: "you test the performances by letting the game run with as many framerates as possible (one
windows open) and you optimize that way". The issue's text: "try to reach the more frames possible".
- **Lift the cap for the test:** the game loop is capped at 60 FPS (`GameCanvas.FPS`; the wait loop in
  `GameCanvas.run`, around line 219). Add a dev switch that skips the wait (for example `-Djn.fps=0`).
  - The game does one fixed step per frame, so with no cap game time runs faster too.
  - Compare frames per second and the worst frame (ms) over the same game situation, not over the same wall time.
- **One game window only:** no bench runs in parallel (they share the CPU), nothing else heavy running.
- **Same scenario every time:** the same save, zone and bots, for example the autopilot in a busy zone with live
  bots (`-Djn.botsMode=real`), always with `-Djn.saves=<folder>`.
  - The `[AP]` lines log `fps=` and `worst=` every 2 seconds.
  - Measure, change one thing, measure again, and keep only what raises the frame rate.
- **Profiling:** JBR 21 includes Java Flight Recorder, e.g.
  `-XX:StartFlightRecording=duration=120s,filename=perf.jfr` (open it in IntelliJ).
- **The user's rule:** optimisation never changes gameplay. No fewer packs, no smaller bot rings, and the same
  simulation results. Check that a bench run gives the same outcomes before and after.
