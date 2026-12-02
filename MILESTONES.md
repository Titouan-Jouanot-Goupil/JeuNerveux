# Milestones

Progress log for finishing JeuNerveux (army-taming action game inspired by Wild Tamer).
Each milestone is one commit; the version is in the commit message.

| # | Version | Milestone | Status |
|---|---------|-----------|--------|
| M0 | v1.2.0 | Setup: JDK (IntelliJ JBR 21), Gradle build, milestone log | Done |
| M1 | v1.3.0 | Optimized core rewrite + bug fixes | Done |
| M2 | v1.4.0 | Combat AI, HUD, game over, pause | Planned |
| M3 | v1.5.0 | Leveling, army grows with level | Planned |
| M3b | v1.5.5 | Hero animals | Planned |
| M4 | v1.6.0 | Permanent progression (Spirit Essence, Shaman Camp) | Planned |
| M5 | v1.7.0 | Adventure world: zones and bosses | Planned |
| M6 | v1.8.0 | Elite animals and minimap | Planned |
| M7 | v1.9.0 | Abilities and potions | Planned |
| M8 | v1.10.0 | Endless Survival mode | Planned |
| M9 | v1.11.0 | Art pass | Planned |
| M10 | v2.0.0 | Balance pass and polish | Planned |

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
The map editor (editorMode) still works and now starts a free-roam session on the loaded map.
