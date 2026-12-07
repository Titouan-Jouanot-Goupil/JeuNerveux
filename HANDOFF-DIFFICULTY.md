# Handoff: game difficulty (from v4.14.2, 2026-12-06)

A brief for a new Claude session that works on the game's difficulty. Read it first, then the files under
"Read next".

## Starter prompt (copy into the new session)

> Read HANDOFF-DIFFICULTY.md first. I want to improve the difficulty of the game: <what feels wrong, where, and in
> which direction>. Measure before changing anything, change one thing at a time, and commit each kept change as a
> milestone.

## Step 1: ask what "improve the difficulty" means
The direction is not decided yet. Do not guess: ask the user, with these options:
- **Harder overall** (every zone), or **easier**.
- **A smoother curve:** one spot is a spike. Zone 2 is the clearest one (see Measures).
- **A difficulty choice** at new game (Easy / Normal / Hard). None exists today; `grep -ri difficult src` finds
  nothing.
- **A specific spot:** a boss, a zone entrance, night, ranged foes, the late game, the second cycle.
Also ask whether live bots must still reach zone 5 within 90 minutes a zone after the change (goal 2, met in
v4.14.2), or whether bots may get slower along with the player.

## Where things stand
- Java 21 Gradle game, Adventure mode on a 10-zone world. v4.14.2 committed (`a448666`).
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
- Power = square root of health x damage per second. The ladder is x2 power per rung, not x3 (the user dropped x3).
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
