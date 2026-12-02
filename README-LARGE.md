# JeuNerveux - full documentation

## Description

JeuNerveux is a top-down action game inspired by Wild Tamer. You play a shaman: every wild animal your team
defeats can join your army. You level up, your army grows, kinds you hunt often give you **heroes**, and the
**Spirit Essence** you collect buys permanent upgrades, so every run makes the next one stronger.

Two independent modes:
- **Adventure**: one map of four zones (meadow, forest, mountains, bear den). Each zone's boss guards the gate
  to the next one. Beating the Great Bear wins and starts a harder cycle.
- **Endless Survival**: an arena with waves of hunting animals that get stronger, a boss every 5 waves, and a
  saved best score.

## Technologies

| Category | Technology |
|---|---|
| Language | Java 21 (records, switch patterns) |
| Graphics / input | Java AWT `Canvas` with a 2-buffer `BufferStrategy`; Swing `JFrame` window |
| Sound | `javax.sound.sampled` (looping WAV music) |
| Build | Gradle 9.0.0 (wrapper), `application` plugin |
| JDK | Any JDK 21 or newer (compiled with `--release 21`); tested with IntelliJ JBR 21 and Temurin 24 |

No external dependency: everything (rendering, UI, sprites, save file) is plain JDK.

## Running

### Prerequisites

A JDK 21 or newer. In IntelliJ, use the same JDK as Project SDK (File > Project Structure) and Gradle JVM (Settings > Build Tools > Gradle), reload the Gradle project, then run `application > run` from the Gradle tool window. From a terminal (Windows, PowerShell):

```powershell
$env:JAVA_HOME = "C:\Program Files\JetBrains\IntelliJ IDEA 2025.3\jbr"
```

The first Gradle command downloads Gradle 9.0.0 (about 130 MB).

### Dev

```powershell
.\gradlew.bat run
```

### Prod

```powershell
.\gradlew.bat jar
```

```powershell
java -jar build\libs\JeuNerveux-2.0.0.jar
```

### Launch options

All options are Java system properties (`-D...`). With Gradle they are forwarded: `.\gradlew.bat run -Djn.editor=true`.

| Option | Effect |
|---|---|
| `-Djn.editor=true` | Shows the map editor buttons on the title screen (draw / load / create a map) |
| `-Djn.classicArt=true` | Uses the original PNG illustrations instead of the pixel art |
| `-Djn.save=<file>` | Uses another save file (tests, several profiles) |
| `-Djn.autopilot=<seconds>` | Debug: a scripted player plays alone, logs stats every 2 s, then quits |
| `-Djn.shots=<folder>` | Debug: with the autopilot, saves a frame every 6 s |
| `-Djn.mode=endless` | Debug: the autopilot plays Endless instead of Adventure |

## Controls

| Key | Action |
|---|---|
| Z Q S D / W A S D / arrows | Move |
| Space | Dash (short burst, invulnerable) |
| 1, 2, 3 (or numpad) | Rally, War Cry, Spirit Bolt |
| H | Hero panel (deploy / recall heroes, game paused) |
| M | Minimap on / off |
| Esc | Pause menu (resume, abandon run, quit to title) |
| N | Music on / off |
| F3 | FPS counter |
| Mouse | Menus |

The shaman attacks automatically; the army fights enemies near the shaman and otherwise follows in formation.

## Game systems

All numbers live in a few places: `game/AnimalType` (creatures), `game/World` (progression constants),
`game/Upgrade` (camp), `game/HeroRoster`, `game/Abilities`, `game/EndlessMode`.

- **Taming**: an animal defeated by your team joins the army if there is room; when full, it replaces the
  weakest minion only if it is stronger. Bosses cannot be tamed.
- **Leveling**: XP to next level = `20 x level^1.5`. Per level: shaman +8 % HP and +6 % damage, army
  +4 % HP/damage, **army size = 6 + level** (max 50 with upgrades).
- **Heroes**: 3 kills of a kind unlock its hero (3x HP, 2.5x damage, bigger, crowned). It grows with kills of
  its kind (`1 + 0.25 log2(1 + kills/3)`), is outside the army cap, max 5 deployed, respawns 30 s after dying.
  Adventure heroes are permanent; Endless heroes start from zero each run.
- **Elites**: 7 % of animals (more in later Endless waves) are golden: 1.35x size, 2.5x HP, 1.8x damage,
  3x rewards; they stay elite once tamed.
- **Abilities**: Rally (army +35 % HP, 20 s), War Cry (army +50 % damage for 6 s, 30 s), Spirit Bolt
  (5x shaman damage around you, 12 s). War Cry and Spirit Bolt are bought in the camp.
- **Potions**: 6 % drop chance (+2 % per Herbalism rank), bosses drop 3; heal the shaman 35 % and nearby army 20 %.
- **Regeneration**: everyone regenerates 4 % HP per second after 4 s out of combat.
- **Spirit Essence**: from every kill, every level, wave clears and the final victory. Always kept, even when
  you die, abandon or close the window. Spent in the **Shaman Camp** on 11 permanent upgrades.
- **Adventure zones**: Whisper Meadow (mouse, rat, rabbit; Rat King), Thornwood Forest (cat, fox, boar;
  Alpha Fox), Howling Peaks (dog, wolf, deer, snake; Wolf Alpha), Bear Den (bear, wolf; Great Bear).
  Defeated bosses stay defeated. After a victory, cycle N+1: enemies +50 % per cycle, rewards +25 %.
- **Endless**: a wave every 35 s (or 4 s after a clear), tiers rise every 4 waves, enemies +9 % per wave,
  boss every 5 waves. Score = kills x 10 + waves cleared x 100 + bosses x 500.

The balance was checked with `tools/BalanceSim` (see Testing); results are in `MILESTONES.md` (M10).

## Architecture

```
src/main/java/com/example/app/
  Main, GameWindow        entry point and window (saves the run on close)
  GameCanvas              fixed 60 Hz loop, screens, input, music, legacy UI and editor managers
  screen/                 TitleScreen, PlayScreen (HUD, pause), CampScreen, RunEndScreen, HeroPanel
  game/                   simulation and rules
    World                 units, AI, movement, collisions, combat, captures, leveling, abilities, potions
    Unit                  one class for the shaman and every animal
    AnimalType            balance table of every creature
    GameMode              rules of a mode: AdventureMode, EndlessMode, TitleMode, FreeRoamMode (editor)
    SpatialGrid           neighbour queries (targets, separation) without O(n^2) loops
    Army, HeroRoster, WildPack, Abilities, Pickup, Effects, Hud, Minimap, Camera, RunStats
    SaveData, Upgrade     permanent progression
    Assets, PixelSprites, SpriteFactory   sprite loading / generation and caches
    AdventureLayout       geometry of the adventure map (zones, gates, boss arenas)
  tile/                   TileManager (chunk-cached map rendering, collisions), Tile, Tiles ids, map editor managers
  ui/                     Gui (immediate-mode menus/HUD) and the original retained-mode UI framework (used by the editor)
  handler/                keyboard and mouse (input latched once per frame)
  event/                  small event system (UI clicks, map changes)
  tools/                  dev tools (not used by the game at runtime)
  debug/AutoPilot         scripted player for automated play tests
src/main/resources/
  maps/                   text maps (adventure, arena, TitleScenery and the original maps)
  tiles/                  16x16 tile images
  entities/               original PNG illustrations (used with -Djn.classicArt=true)
  sounds/                 music
```

### Rendering and performance

- The map is drawn from 16x16-tile chunks rendered once into images (LRU cache of 16 chunks).
- Sprites are generated or loaded once, pre-scaled and tinted once, and shared by all units.
- Units are drawn only when on screen, sorted by their feet position.
- AI looks for targets 4 times per second per unit (staggered) through the spatial grid, with a tile
  line-of-sight check (nothing sees or attacks through walls).
- Measured with the autopilot: steady 60 FPS with 180-200 units.

### Map format

One text line per row, tiles separated by spaces, each tile is `layer0:layer1:layer2` (tile ids from
`tile/Tiles`). The editor saves new maps in `<user home>/.myapp/jeuNerveux/maps/`, which take priority over
the bundled ones with the same name.

| Id | Tile | Id | Tile |
|---|---|---|---|
| 0 | empty | 9 | tree (blocks) |
| 1 | grass | 10 | forest floor |
| 2 | wall (blocks) | 11 | rock floor |
| 3 | earth | 12 | den floor |
| 4 | sand | 13 | gate (blocks) |
| 5 | water (blocks) | 14 | flowers |
| 6, 7, 8 | path cross / horizontal / vertical | 15, 16, 17 | boulder (blocks), pine (blocks), bones |

### Legacy UI framework (map editor)

The editor uses the original retained-mode UI (`ui/UIObject`, `ui/frame/UIFrame`):
- A UI object is placed by its absolute center and its size. With `drawCentered=true` its drawn center is its
  absolute center; otherwise the absolute center is the top-left corner of what is drawn.
- A frame contains other UI objects and lays them out from their size, their number and where the frame is
  anchored. With `drawReference=DRAW_BOTTOM_RIGHT_CORNER`, place the bottom-right corner where the absolute
  center should be; the frame then grows toward negative X and Y.

## Save file

`<user home>/.myapp/jeuNerveux/save.properties` (plain text, written atomically): essence, upgrade ranks,
Adventure heroes, defeated bosses, cycle, Endless best score and wave, run statistics.
To reset all progress, close the game and delete that file.

## Dev tools

Build the classes first (`.\gradlew.bat classes`), then run with the JDK of `JAVA_HOME`:

```powershell
& "$env:JAVA_HOME\bin\java" -cp build\classes\java\main com.example.app.tools.BalanceSim
```

| Tool | Purpose |
|---|---|
| `tools.MapGenerator <maps dir>` | Re-generates `adventure` and `arena` (seeded, always the same result) |
| `tools.TileGenerator <tiles dir>` | Re-draws the 8 tiles added for the zones |
| `tools.MapPreview <map> <tiles dir> <out.png> [px]` | Renders a whole map to a PNG |
| `tools.SpriteSheet <out.png>` | Contact sheet of every pixel sprite and walk frame |
| `tools.BalanceSim` | Simulates key fights (checkpoints) and prints a win-rate table |

## Testing

There is no unit test suite. Two automated checks are used instead:

- **Balance simulator** (`tools.BalanceSim`): 200 simulated brawls per checkpoint (alone in the meadow, each
  boss with the expected army, each boss one step too early). It ignores regeneration, potions, abilities and
  camp upgrades, so real fights are a bit easier.
- **Autopilot** (`-Djn.autopilot=<seconds>`): a bot plays the real game, buys upgrades between runs and logs
  FPS, units, level, army, heroes, kills, zone and bosses. Use `-Djn.save=<file>` so it does not touch your save:

```powershell
& "$env:JAVA_HOME\bin\java" "-Djn.autopilot=120" "-Djn.save=test_save.properties" "-Djn.shots=shots" -cp "build\classes\java\main;build\resources\main" com.example.app.Main
```

## Troubleshooting

- **`JAVA_HOME is not set` / "Cannot find a Java installation"**: use a JDK 21 or newer as `JAVA_HOME` (terminal) or as Gradle JVM (IntelliJ), then reload the Gradle project.
- **No music**: press N (music may be off), or the system has no audio output.
- **A map edited in the editor does not change in the game**: the game loads `adventure` / `arena` by name;
  edited copies are saved with a `-savN` suffix in the user folder.
