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
1. ~~Every new species gets harder~~ **(replaced by decisions 10-11):** the hard fights are now the elites, the
   mini bosses, the boss and the next zone's first species. Steps inside a zone are tuned between x1.1 and x2.5 (decision 11).
2. **Real play counts** (with abilities, potions and heroes). The "rarely win, about 20%" idea now applies to the
   special fights, with the exact targets in decision 11.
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
   - New: near a camp hut (the start and every opened waystone), the army and the heroes heal.
   - **The user's numbers: 10% of max health a second, within 2 tiles of the hut.** The shaman too (huts heal the
     party).
   - No need to wait for the end of a fight: packs keep out of the 12 tiles around the start and the run's waystone
     (`AdventureMode.SAFE_TILES`), so fights at a hut are rare.
   - Bots too (same rules): a live bot's army heals near a hut.
7. **Elites are stronger, and no more common** (issue #17; how strong: decision 10, the best species of their zone):
   - Keep how often they come: `World.eliteChance`, 1 pack in 25 by day, 1 in 12.5 at night.
   - Today they sit between the zone's strongest regular rungs: top - 2.5, top - 1.5, top - 0.5
     (`AnimalType.java` around line 251), in packs of 1-2.
   - A tamed elite and an elite hero (after 3 kills) come from the same species. The user wants them to be strong
     allies (decision 10), so they get stronger too; how strong is an open point.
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
10. **The new ladder** (the user's "better idea", 2026-12-07; it replaces the "fewer species, x3 power" request
    made just before). The user's words: "the level between species of the same zone grow slowly (keep the actual
    number of species, i changed my choice) / killing elites is hard and give you strong allies / killing mini
    bosses is even harder and give you even better allies / killing the boss requires a full army of the best
    species and the heroes elites and mini boss / alites are the best species of their zone, just behind mini boss
    and boss".
    - **Keep today's species:** 10 / 9 / 10 / 10 / 10 / 8 / 10 / 9 / 10 / 7 regular species in zones 1-10. No x3.
    - **Inside a zone, species grow slowly:** a smaller step than today's x2 power per rung (`Progression.RUNG_STAT`).
    - **Strength order in a zone:** regular species (a slow climb) < elites < mini bosses < boss.
    - **Elites are the best species of their zone,** above its strongest regular species and just below the mini
      bosses and the boss.
      - Today they sit between the strongest regular rungs: top - 2.5, top - 1.5, top - 0.5 (`AnimalType.java`
        around line 251).
      - Killing one is hard. A tamed elite (50%) and an elite hero (after 3 kills) are strong allies.
      - They come no more often than today (decision 7).
    - **Mini bosses are even harder,** and their army copies and heroes are even better allies. Today they have 60%
      of their zone boss's multipliers.
    - **The boss needs a full army of the zone's best regular species plus the elite and mini boss heroes.**
      - Today a full army of the zone's strongest species alone wins the first defeat about 25% of the time.
      - The hero rules fit: up to 5 heroes can be deployed at once, and a zone has 3 elites and 2 mini bosses
        (zones 1-9), so exactly 5 heroes. Zone 10 has no mini bosses.
    - **What it touches:**
      - Game numbers: `Progression` (the step inside a zone, zone bases, the shaman's health per level, xp, camp
        ranks), elite placement, `MINI_SHARE`, `AnimalType.BOSS_HP`.
      - The simulator's targets (`MINI_TARGET`, `BOSS_TARGET`, and new elite targets with and without heroes),
        then `BalanceSim tune`.
      - Bots: paper bots and `BotBrain` must hunt elites and mini bosses, deploy those heroes at a hut, then try
        the boss. Paper boss odds must count the heroes.
    - **Suggested order (confirm with the user):** build the new ladder first, then tune the targets on it, then
      huts and the waystone rule.
11. **The user's answers on the new ladder** (2026-12-07):
    - **Steps inside a zone:** between x1.1 and x2.5 power from one species to the next, depending on the zone and
      the species. Fine-tune it with the tests.
    - **The game's overall growth shrinks:** accepted. There's no need to keep today's end power.
    - **Win-rate targets, in real play:**

      | Fight | Army (confirmed by the user) | Target |
      |---|---|---|
      | Elite pack | A full army of the zone's best regular species | 1/2 |
      | Mini boss | The same, plus the elite heroes | 1/3 |
      | Boss | The same, plus the elite and mini boss heroes (the user's rule) | 1/5 |
      | The next zone's first species | A full army of the zone before's best species plus one boss copy or the boss hero | ~1/5 |

      - The next zone's first species should be "really hard": without a boss copy in the army or the boss hero,
        it should be nearly impossible.
      - These targets replace today's boss rule (about 25% with a full army of the zone's strongest species alone).
    - **Allies:** a tamed elite has 2x to 4x the power of the species before it (the zone's best regular species).
      A mini boss copy has 2x to 4x the power of the strongest elite (confirmed). Their heroes start from these copies.
    - **New boss and mini boss species, not variants:** every boss and mini boss gets a species of its own. Today
      several are bigger versions of a regular species: the Rat King, Alpha Fox, Wolf Alpha, Hellhound Alpha, Hive
      Mother, Goblin Chief and Warlord.
      - Looks come from `body` + `features` in `creatures.csv`, drawn by `PixelSprites`. Truly new creatures may need
        new bodies or features there. Original designs only.
      - Ask the user whether they want to name or describe them, or have names and looks proposed.
12. **The user's last answers** (2026-12-07):
    - **Zone 10 gets more elites,** since it has no mini bosses. Its boss then counts the elite heroes only: for
      example 5 elites, for the 5 hero slots. Elite packs stay as rare as elsewhere (decision 7).
    - **The first mice don't change:** the shaman alone still beats packs of mice 75% of the time (`FIRST_TARGET`).
    - **Companions stays at 5 ranks.**
    - **Old saves don't matter** ("there is no important old saves"): bump `SaveData.BALANCE` and reset freely.
      There's no need to keep replaced bosses' heroes.
13. **Spirit Bolt deals a share of the shaman's own health** (issue #24). The user's words: "the 3rd capacity is a
    little explosion that deals a percentage of the enemies pv, now it should be a percentage of our pv that is
    used as damages (if i have 150k pv this deals 15k damages to the enemies, and dont hurt me)".
    - **New:** every enemy in the blast takes 10% of the shaman's max health. The shaman takes nothing.
    - **Today:** 4 x the shaman's damage, plus 8% of each creature's max health (2% on bosses). See `Abilities`:
      `BOLT_DAMAGE_MUL`, `BOLT_HP_SHARE`, `BOLT_BOSS_SHARE`, and the `w.damage(...)` call around line 89.
    - The enemy-health share goes. Suggested: drop the flat 4x part too, since it's tiny next to 10% of the
      shaman's health. The 2% boss cut was there because a share of a boss's huge health was too strong; a share
      of the shaman's health doesn't have that problem.
    - Its damage now grows with levels and Vitality, like the shaman's health.
    - Bots cast it too (`BotBrain` around line 1243). Paper fights leave it out today. Bots buy it with a camp
      priority of 1.1 (`BotShaman`, around line 400); re-check that priority once the bolt gets stronger.

Open points: none left (the user answered them all on 2026-12-07). Ask before deciding anything new.

How to hit the targets in real play (pick one and say why):
- **What the simulator does today** (`tools/BalanceSim.java`, lines 72-79):
  - Targets: `TARGET` 0.5 (the species just below), `FIRST_TARGET` 0.75, `WEAKER_MAX` 0.10, `ENTRY_TARGET`
    0.25, `ENTRY_HERO_TARGET` 0.65, `BOSS_TARGET` 0.25.
  - `tunePack` searches pack sizes to hit `TARGET`; `tune` writes `creatures.csv`.
  - It leaves out Rally, War Cry, Spirit Bolt and potions, so real fights are easier than its numbers.
- **(a) Count the abilities in the simulator, then tune to the targets.** Paper fights in `BotShaman` already model Rally
  (+25% health) and War Cry (x1.69 over a 7 s fight) since v4.13.0; reuse that model.
- **(b) Measure in the real engine:** spawn packs (`-Djn.spawn=<id>:n`) in front of an army of the species just
  below and count wins, to find the simulator targets that give the real-play targets.
- **Which lever:**
  - For the new ladder:
    - The step inside each zone (x1.1-x2.5, today one `RUNG_STAT` for all).
    - The elites' rungs, above the zone's top.
    - `MINI_SHARE` and `AnimalType.BOSS_HP`.
    - The zone bases, for the entry jump (`Progression`, `ZONE_OVERLAP`).
  - Bigger packs: more xp, essence and taming per pack too.
  - A stronger `fix_wild`: each wild creature is stronger, and tamed copies stay the same (`fix_tamed`).
- **Expect the whole game to slow down a lot.** The user's zone-1 pace (90K at 30 min, Rat King at about 39) will
  no longer hold. Paper bots read the same numbers, so check them too, and ask the user to play-test.

Related issues on GitHub (titles only, no text):
- #20 no full army past zone 1 (decision 3).
- #19 Companions useless (it now replaces the full army).
- #17 elites are not strong enough (decision 7).
- #24 Spirit Bolt: a share of the shaman's health (decision 13).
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
  x3); on 2026-12-07 the user asked for x3 with fewer species, then dropped it for the new ladder (decision 10:
  same species, slow steps inside a zone).
- After a balance change, "retune, keep pace": the same win targets and the same play time, unless the user asks
  otherwise.
- Boss first defeat: was ~25% with the zone's strongest species alone. Now 1/5 with a full army of the zone's
  best species plus the elite and mini boss heroes (decision 11).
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
Done in 4.20.58 (2026-12-17): Direct3D drawing, a region table, loops in the fight simulator: 320 -> about 685 fps in a
window, about 60 -> 841 in fullscreen, the same simulation (seeded replay). Work log: FEATURE-PERFORMANCE.md.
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
