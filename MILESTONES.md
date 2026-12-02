# Milestones

Progress log for finishing JeuNerveux (army-taming action game inspired by Wild Tamer).
Each milestone is one commit; the version is in the commit message.

| # | Version | Milestone | Status |
|---|---------|-----------|--------|
| M0 | v1.2.0 | Setup: JDK (IntelliJ JBR 21), Gradle build, milestone log | Done |
| M1 | v1.3.0 | Optimized core rewrite + bug fixes | Done |
| M2 | v1.4.0 | Combat AI, HUD, game over, pause | Done |
| M3 | v1.5.0 | Leveling, army grows with level | Done (with M3b) |
| M3b | v1.5.5 | Hero animals | Done |
| M4 | v1.6.0 | Permanent progression (Spirit Essence, Shaman Camp) | Done |
| M5 | v1.7.0 | Adventure world: zones and bosses | Done |
| M6 | v1.8.0 | Elite animals and minimap | Done |
| M7 | v1.9.0 | Abilities and potions | Done |
| M8 | v1.10.0 | Endless Survival mode | Done |
| M9 | v1.11.0 | Art pass | Done |
| M10 | v2.0.0 | Balance pass and polish | Done |

---

## M0 - Setup (v1.2.0)

- JDK: IntelliJ IDEA Community 2025.3 installed (winget). Its bundled JBR 21 is used to build:
  `JAVA_HOME="C:\Program Files\JetBrains\IntelliJ IDEA 2025.3\jbr"` then `gradlew build` / `gradlew run`.
- Gradle 9.0.0 is downloaded by the wrapper on first build.
- Added this file.

## M1 - Optimized core rewrite (v1.3.0)

The original `TODO: complete refactor for optimization` is done. The old entity layer
(`entity/*`, `SceneryManager`, `CollisionChecker`, 8 near-identical animal classes) is replaced by:

- `game/AnimalType` - one balance table for every creature (stats, zone, boss flag, tint).
- `game/Unit` - one lean class for the shaman and animals (plain doubles, no per-frame allocations).
- `game/World` - simulation: AI (wander / pack aggro / leash), movement, combat, captures.
- `game/SpatialGrid` - int-array grid rebuilt each tick; target search and creature separation only
  look at neighbour cells (fixes "entities attacking make the game lag", was O(n^2) per frame).
- `game/Assets` - every sprite loaded once, pre-scaled and tinted once, shared by all units.
- `tile/TileManager` - map drawn from cached 16x16-tile chunks (LRU, max 16); `solid[]` lookup for collisions.
- `GameCanvas` - fixed 60 Hz loop that sleeps (no more 100% CPU busy-wait), screen system
  (`screen/TitleScreen`, `screen/PlayScreen`), F3 shows FPS.
- Input: keys and clicks are latched and published once per frame, so a fast tap is never lost.
  ZQSD, WASD and arrow keys all work.
- Bug fixes: "Congratulations" text stuck (timer system replaced), attack lag, entities targeting invisible units.
- Debug: `-Djn.autopilot=<seconds> -Djn.shots=<folder>` runs a scripted player that logs stats and saves frames.

Measured (autopilot, 175-185 units on map2-sav1): steady 60 FPS, game process ~9 s CPU over 3 min.
The map editor (editorMode) compiles and now starts a free-roam session on the loaded map (not play-tested yet).

## M2 - Combat feel, HUD, end of run (v1.4.0)

- HUD: health bar with numbers, army count, run time, kills, dash cooldown.
- Army units have a green marker under their feet; enemies show a red bar once hurt.
- Floating damage numbers for hits dealt and taken by the shaman.
- Dash on Space (0.2 s burst, invulnerable, 2.5 s cooldown) to escape bad fights.
- Out-of-combat regeneration (4 % max HP per second after 4 s without fighting) for everyone,
  so a lost fight is not the end of the run.
- Wild packs: neutral packs only fight back, aggressive ones attack on sight; the whole pack
  aggroes together and gives up (goes home and heals) when dragged more than 12 tiles away.
- End of run screen (death, victory, abandon) with a summary; Play again / Title.
- Pause menu (Esc): Resume, Abandon run, Quit to title.

## M3 + M3b - Leveling and hero animals (v1.5.5)

Both landed in one commit because they share the same progression code in `World`.

Leveling (`World.gainXp`):
- Every animal defeated by the shaman or the army gives XP (`AnimalType.xp`).
- XP to next level = `20 * level^1.5` (Lv2: 20, Lv5: 224, Lv10: 632).
- Per level: shaman +8 % HP and +6 % damage (compounding), full heal.
- **Army cap = 6 + level** (Lv1: 7, Lv10: 16, Lv20: 26, max 50 with camp bonuses).
- Minions and heroes get +4 % HP/damage per shaman level, applied to the whole army on level up.
- When the army is full, a new capture only replaces the weakest minion if it is stronger.

Heroes (`HeroRoster`, panel on key **H**, game paused while open):
- 3 kills of a kind unlock its hero (bosses count for their base kind, e.g. Rat King -> Rat).
- Hero = 3x HP, 2.5x damage, 1.3x size, 1.1x speed of a normal one, golden ring and crown.
- Grows with kills of its kind: `power = 1 + 0.25 * log2(1 + kills/3)` (3 kills: x1.25, 21: x1.75, 93: x2.25).
- Not counted in the army cap. Max 5 deployed; new unlocks auto-deploy while a slot is free.
- A dead hero comes back next to the shaman after 30 s, keeping its power.
- Persistence (Adventure keeps everything, Endless starts fresh) comes with the save system in M4.

## M4 - Permanent progression (v1.6.0)

"Every step outside should feel rewarding, even if you die soon":
- **Spirit Essence** is earned during a run and always kept: every animal defeated (`AnimalType.essence`,
  x3 for elites), every level reached (2 x level), +300 for the final victory.
  It is banked at the end of the run, on "Quit to title" and when the window is closed.
- **Shaman Camp** (title screen, end screen): 8 permanent upgrades, cost = base x growth^rank.

| Upgrade | Per rank | Max | First cost |
|---|---|---|---|
| Vitality | +10 % shaman HP | 10 | 15 |
| Strength | +8 % shaman damage | 10 | 15 |
| Leadership | +1 army size | 10 | 25 |
| Pack Bond | +6 % army HP and damage | 10 | 20 |
| Companions | start with +1 tamed rabbit | 5 | 30 |
| Swiftness | +5 % speed, -8 % dash cooldown | 5 | 20 |
| Wisdom | +10 % XP | 5 | 25 |
| Fortune | +10 % essence | 5 | 30 |

- Adventure heroes are permanent: unlocks, kill counts and deployment are saved and restored.
- Save file: `<user home>/.myapp/jeuNerveux/save.properties` (written atomically).
  `-Djn.save=<file>` uses another file (the autopilot tests never touch the real save).

## M5 - Adventure world: zones and bosses (v1.7.0)

New map `maps/adventure` (150 x 64 tiles, 3 layers ground:decor:obstacle, same format as the editor),
generated by `tools/MapGenerator` (seeded) with 8 new tiles from `tools/TileGenerator`
(forest floor, rock floor, den floor, gate, flowers, boulder, pine, bones). `tools/MapPreview` renders a map to PNG.

| Zone | Animals | Boss (escort) | Danger |
|---|---|---|---|
| Whisper Meadow | mouse, rat, rabbit | Rat King (4 rats) | * |
| Thornwood Forest | cat, fox, boar | Alpha Fox (3 foxes) | ** |
| Howling Peaks | dog, wolf, deer, snake | Wolf Alpha (4 wolves) | *** |
| Bear Den | bear, wolf | Great Bear (2 bears) | **** |

- Zones are separated by walls; each boss guards the gate to the next zone. The gate opens when the boss dies.
- **Defeated bosses stay defeated between runs** (saved immediately), so progress is never lost.
- Beating the Great Bear wins (+300 essence) and starts a new **cycle**: bosses come back,
  enemies +50 % HP/damage per cycle, XP/essence +25 % per cycle.
- New animals with generated sprites: boar, deer, snake. Bosses cleave (hit up to 2 extra targets).
- Zones keep their population (one pack per second, never spawned on screen, away from the start and arenas).
- Zone banner when entering a zone; boss health bar when near or fighting a boss.
- Bug fix: units no longer see, aggro or attack through walls (tile line-of-sight on targeting and attacks).

Autopilot check: Rat King defeated at Lv5 after ~2.5 min; the gate stays open in the next run.

## M6 - Elite animals and minimap (v1.8.0)

- 7 % of wild animals spawn **elite**: golden tint, 1.35x size, 2.5x HP, 1.8x damage, 3x XP and essence.
  A tamed elite stays elite (and the "replace the weakest" rule naturally keeps it).
- **Minimap** (bottom right, toggle with M): whole map rendered once per map change (re-rendered when
  a gate opens), with the shaman, army (green), heroes (gold), elites (orange) and bosses (red), plus the camera view.

## M7 - Abilities and potions (v1.9.0)

Abilities (bottom-center bar, keys 1 / 2 / 3, also numpad):

| Key | Ability | Effect | Cooldown | Unlock |
|---|---|---|---|---|
| 1 | Rally | army +35 % HP, shaman +15 % HP | 20 s | from the start |
| 2 | War Cry | army +50 % damage, +20 % speed for 6 s | 30 s | Camp, 80 essence |
| 3 | Spirit Bolt | 5x shaman damage to every visible enemy within 3 tiles | 12 s | Camp, 160 essence |

Potions:
- 6 % of defeated animals drop a potion (+2 % per Herbalism rank, max 5); bosses drop 3.
- Walk over it: shaman +35 % HP, army within 4 tiles +20 % HP. Disappears after 30 s (blinks for the last 5 s).

Shaman Camp now has 11 upgrades (Herbalism, War Cry, Spirit Bolt added) in a compact layout.

## M8 - Endless Survival (v1.10.0)

A separate mode (title screen) on the `arena` map (40 x 34):
- Starts with a few calm meadow animals to tame, then waves of **hunting** animals from the arena edges
  (they chase the shaman anywhere and never leash).
- A wave every 35 s, or 4 s after the previous one is cleared (clear bonus: 3 x wave essence).
- Wave budget `14 + 9w + 2w^1.6` (sum of animal XP values); animal tiers rise every 4 waves
  (meadow -> forest -> peaks -> den); enemies +9 % HP/damage per wave, elite chance 4 % + 1.2 %/wave (max 30 %).
- Boss every 5 waves: Rat King, Alpha Fox, Wolf Alpha, then the Great Bear every 5 waves.
- Score = kills x 10 + waves cleared x 100 + bosses x 500; best score and best wave saved (shown on the title).
- Camp upgrades apply; **heroes start locked every run** (unlocked in-run by the same 3-kill rule) and
  Endless never touches the Adventure heroes.

## M9 - Art pass (v1.11.0)

- New `game/PixelSprites`: every creature and the shaman are drawn as pixel art from parametric shapes
  (body, head, snout, ears, tail, legs, extras such as antlers, tusks, mane, spots). Drawn without
  anti-aliasing at 1/3 size, automatically outlined, then scaled x3: the same chunky pixels as the
  16 px tiles. Sprites are re-drawn at each size, so elites (x1.35) and bosses stay crisp.
- 2-frame walk cycles for every animal (legs, tail, ears) and the shaman (feet); shaman attack frame.
- **Original shaman design** (hooded, antler headdress, bone necklace, staff with a spirit orb). The previous
  shaman sprite closely resembled an existing anime character, which would be a problem for sharing the game.
- New animals (boar, deer, snake) now use the same style; bosses keep their tint (purple Rat King, red
  Alpha Fox, dark Wolf Alpha, crimson Great Bear); elites are golden; heroes have a crown and a gold ring.
- The original PNG illustrations are kept in `resources/entities` and can be used again with
  `-Djn.classicArt=true`.
- Mouse and rat are slightly bigger (0.65 / 0.8 tiles) so they stay readable.
- `tools/SpriteSheet` renders a contact sheet of all sprites.

## M10 - Balance and polish (v2.0.0)

### Balance

`tools/BalanceSim` simulates 200 brawls per checkpoint (melee slots, boss cleave, the shaman stays behind
the army). It ignores regeneration, potions, abilities and camp upgrades, so the real game is a bit easier.
Targets: the meadow is safe alone; each boss beats a team one step too early and costs a "ready" team about
a third to half of its army.

Changes from the sim: Alpha Fox 4200/34 -> 6000/75 (HP/damage), Wolf Alpha 11000/60 -> 19000/220,
Great Bear 36000/120 -> 65000/480 (they were beaten with 91-95 % of the army alive). Meadow and Rat King unchanged.

| Checkpoint | Win | Time | Army alive | Shaman HP |
|---|---|---|---|---|
| Lv1 alone vs 4 mice                | 100% |   4.6 s | 100% |  78% |
| Lv1 alone vs 4 rats                | 100% |   4.6 s | 100% |  67% |
| Lv1 alone vs 3 rabbits             | 100% |   7.2 s | 100% |  50% |
| Lv2 + 4 meadow vs 3 rabbits        | 100% |   3.8 s |  92% | 100% |
| Lv5 + 11 meadow + 3 heroes vs Rat King | 100% |  16.5 s |  43% | 100% |
| Lv4 + 10 meadow vs Rat King (early) |   0% |  19.6 s |   0% |   0% |
| Lv5 + 11 meadow + 3 heroes vs 3 cats | 100% |   3.2 s |  92% | 100% |
| Lv5 + 11 meadow + 3 heroes vs 3 boars | 100% |   7.5 s |  78% | 100% |
| Lv10 + 16 forest + 5 heroes vs Alpha Fox | 100% |  23.1 s |  49% | 100% |
| Lv8 + 14 forest + 4 heroes vs Alpha Fox (early) |  11% |  27.9 s |   3% |  10% |
| Lv10 + 16 forest + 5 heroes vs 4 wolves | 100% |   3.3 s | 100% | 100% |
| Lv15 + 21 peaks + 5 heroes vs Wolf Alpha |  86% |  30.8 s |  26% |  85% |
| Lv12 + 18 peaks + 5 heroes vs Wolf Alpha (early) |   3% |  33.0 s |   2% |   3% |
| Lv15 + 21 peaks + 5 heroes vs 2 bears | 100% |   3.5 s | 100% | 100% |
| Lv20 + 26 den + 5 heroes vs Great Bear | 100% |  59.1 s |  37% | 100% |
| Lv17 + 23 den + 5 heroes vs Great Bear |  89% |  52.6 s |  32% |  89% |

Pacing estimate (XP curve and zone XP): Lv5 after ~110 meadow kills (~2.5 min, confirmed by the autopilot),
Lv10 after the forest, Lv15 after the peaks, Lv20 in the den: a full Adventure is roughly 25-30 minutes,
spread over several runs. All 11 camp upgrades cost about 9,500 essence (about 20 runs to max out).

### Polish

- Map editor is now a launch option (`-Djn.editor=true`) instead of a constant; checked with the autopilot
  (title buttons, free roam on the loaded map, draw panel; the run HUD is hidden in editor free roam).
- Music on/off with N; controls reminder on the title screen.
- `gradlew run` forwards `-Djn.*` options; version 2.0.0; `JeuNerveux-2.0.0.jar` at the repository root
  (checked: runs standalone with `java -jar`).
- README.md rewritten (short: description, technologies, how to run) and README-LARGE.md added (full reference).
