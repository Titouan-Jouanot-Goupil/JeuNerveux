# JeuNerveux - full documentation

## Description

JeuNerveux is a top-down action game inspired by Wild Tamer. You play a shaman: every wild creature your team
defeats may join your army. Every species is **twice as strong** as the one before it: to beat a species you need
an army of the species just below it, so you climb the ladder one capture at a time. Levels give the shaman health
and a bigger army (never a stronger one), kinds you hunt often give you **heroes**, and the **Spirit Essence** you
collect buys permanent upgrades for the shaman and the army size.

Two independent modes:
- **Adventure**: a huge island of 10 zones (Whisper Meadow, Thornwood Forest, Mirefen Swamp, Sunscorch Dunes,
  Redrock Canyon, Howling Peaks, Frostveil Tundra, Glimmer Grotto, Ashen Wastes, Dragon's Maw). Following the
  road across a zone takes about 2 minutes of running. Each zone's boss guards the gate to the next one;
  beating the Ember Dragon wins and starts a harder cycle. The world is streamed: only the area around the
  shaman is loaded and simulated. Up to **6 adventure saves**, each with its own camp, heroes, bosses,
  waystones and run in progress ("Save and quit" continues exactly where you were).
  **Fog of war**: the map shows only what the shaman has seen, zone and boss names stay "???" until you have
  been there, and a species appears in the hero panel only once you have defeated one.
- **Endless Survival**: an arena with waves of hunting creatures that climb the species ladder (each wave ~1.4x
  stronger), a boss every 5 waves (the Ember Dragon every 50). Always a fresh start: no save, no camp upgrades,
  only the best score and wave are kept.

## Technologies

| Category | Technology |
|---|---|
| Language | Java 21 (records, switch expressions) |
| Graphics / input | Java AWT `Canvas` with a 2-buffer `BufferStrategy`; Swing `JFrame` window |
| Sound | `javax.sound.sampled` (looping WAV music) |
| Storage | DEFLATE-compressed world regions and explored maps, Java `Properties` save slots |
| Build | Gradle 9.0.0 (wrapper), `application` plugin |
| JDK | Any JDK 21 or newer (compiled with `--release 21`); tested with IntelliJ JBR 21 and Temurin 24 |

No external dependency: everything (rendering, UI, sprites, world building, save file) is plain JDK.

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

The first Adventure shows a "Building the world" screen: the island is built from `maps/world.png` in a few
seconds and cached in `<user home>/.myapp/jeuNerveux/worlds/world/` (rebuilt only when the picture or the
builder changes).

### Prod

```powershell
.\gradlew.bat jar
```

```powershell
java -jar build\libs\JeuNerveux-3.3.0.jar
```

### Launch options

All options are Java system properties (`-D...`). With Gradle they are forwarded: `.\gradlew.bat run -Djn.editor=true`.

| Option | Effect |
|---|---|
| `-Djn.editor=true` | Shows the map editor buttons on the title screen (draw / load / create a map) |
| `-Djn.classicArt=true` | Uses the original PNG illustrations for the first animals (pixel art for the others) |
| `-Djn.saves=<folder>` | Uses another saves folder (tests): slots, explored maps and records |
| `-Djn.openGates=true` | Debug: every zone gate starts open |
| `-Djn.spawn=<id>[:n],...` | Debug: spawns packs next to the shaman, e.g. `ember_dragon` or `goblin_archer:3,bee:4` |
| `-Djn.god=true` | Debug: the shaman takes no damage |
| `-Djn.autopilot=<seconds>` | Debug: a scripted player plays alone, logs stats every 2 s, then quits |
| `-Djn.autopilot.mode=travel` | Debug: the autopilot follows the road through every zone and logs the time per zone |
| `-Djn.autopilot.mode=camp` | Debug: opens the Shaman Camp and saves one frame (with `-Djn.shots`), to check its layout |
| `-Djn.autopilot.mode=slots` | Debug: opens the adventure saves screen and saves one frame |
| `-Djn.autopilot.clicks=t:x,y;t:key=B;...` | Debug: clicks at screen point x,y (or presses a key) after t seconds; each is followed by a frame |
| `-Djn.autopilot.mode=title` | Debug: the autopilot stays on the title screen (to script clicks there) |
| `-Djn.autopilot.close=<seconds>` | Debug: closes the window after that time, like the player would (tests the save on close) |
| `-Djn.shots=<folder>` | Debug: with the autopilot, saves a frame every 6 s |
| `-Djn.mode=endless` | Debug: the autopilot plays Endless instead of Adventure |
| `-Djn.debugWorld=true` | Debug: the world builder also writes its intermediate pictures (`debug_skeleton.png`, `debug_zones.png`) and the road drawn in every zone |

## Controls

Default keys; every action except Esc and F3 can be remapped in **Controls** (title screen or pause menu):
click a key slot, press the new key (Esc cancels, Backspace removes). Each action has up to 3 keys, a key belongs
to one action only, and the mapping is saved in `keys.properties` in the saves folder.

| Key | Action |
|---|---|
| Z Q S D / W A S D / arrows | Move |
| Space | Dash (short burst, invulnerable) |
| 1, 2, 3 (or numpad) | Rally, War Cry, Spirit Bolt |
| H | Hero panel (one page per zone, discovered species only; deploy / recall heroes, game paused) |
| B | Bestiary: health, damage (wild and tamed), strength in the zone, pack size, kills and tamed count of every species found (game paused) |
| M | Cycles minimap / world map (explored island, bosses seen) / hidden |
| Esc or P | Pause menu: resume, save and quit (Adventure) or quit to title (Endless), controls, abandon run. Closes the hero panel and the bestiary. Esc always works, whatever the mapping |
| N | Music on / off |
| F3 | FPS counter |
| Mouse | Menus |

The shaman attacks automatically; the army fights enemies near the shaman and otherwise follows in formation.
Creatures are drawn bigger the stronger their species is for the zone you are in (the zone's weakest x0.8, its
strongest x1.2). Every mechanic that makes the shaman, the army or the heroes stronger is in
[MECHANICS.md](MECHANICS.md).

## Game systems

Numbers live in a few places: `resources/creatures.csv` and `game/AnimalType` (creatures and their stat
formula), `game/World` (progression constants), `game/Progression` (expected level and camp tier per zone),
`game/Upgrade` (camp), `game/Behaviors`, `game/HeroRoster`, `game/Abilities`, `game/EndlessMode`.

The game is tuned **hardcore**: early runs end fast, and each boss needs both levels and camp upgrades.

### Creatures

- 93 creatures and 10 bosses, one line each in `creatures.csv`: zones, role, behavior, body plan, size,
  4 colors, look features, aggressive, pack size, spawn weight, hero kind, summons, tint, optional hp / damage.
  Every zone has 10 to 14 creature types (neighbouring zones share a few).
- Stats = **role profile x zone tier**: a zone-1 skirmisher has 40 HP and 5 damage; each zone multiplies HP by
  1.6, damage by 1.5, XP by 1.58 and essence by 1.6. Roles: swarm, skirmisher, brute, tank, assassin, ranged,
  flyer, support, bomber, boss.
- Behaviors (kept when tamed): **ranged** (homing shots, steps back), **flyer** (crosses water, bog and lava),
  **charger** (dash for x1.6 damage), **healer** (heals the most wounded ally), **exploder** (fuse then blast;
  wild ones die in it, tamed ones recharge), **splitter** (two smaller copies on death), **summoner** (calls
  helpers in fights; tamed summons last 18 s), **venom** (poison over time). Summoned and split creatures give
  less XP and essence.
- Bosses: Rat King, Alpha Fox, Bog Hydra, Sand Wyrm, Canyon Behemoth, Wolf Alpha, Frost Mammoth, Crystal Queen,
  Magma Titan and the **Ember Dragon** (flies, telegraphed fire-breath cone that burns, summons whelps). Every boss
  cleaves, slams, charges or summons depending on its behavior, and **enrages below 30 % health**.
- Elites: 10 % of creatures (more in later Endless waves) are golden: 1.35x size, 2.5x HP, 1.8x damage,
  3x rewards; they stay elite once tamed.

### Progression

- **Taming**: a creature defeated by your team has a **50 % chance** to join the army (+5 % per Taming rank;
  elites are 40 % harder to tame) if there is room; when full, it replaces the weakest minion only if it is
  stronger. Bosses cannot be tamed.
- **Leveling**: a level costs `min(30, 3 + 2.5 x (level - 1))` kills of a typical creature of the zone that
  level belongs to (4 levels per zone): level 2 after a handful of kills, ~120 kills per zone later on.
  Per level: shaman +7 % HP and +5 % damage, army +3 % HP/damage, **army size = 3 + level** (+ Leadership,
  max 60). The shaman starts with 100 HP and 12 damage.
- **Heroes**: 8 kills of a kind unlock its hero (2.5x HP, 2x damage, bigger, crowned). It grows with kills of
  its kind (`1 + 0.25 log2(1 + kills/3)`), is outside the army cap, max 5 deployed, respawns 30 s after dying.
  Adventure heroes are permanent (per save); Endless heroes start from zero each run.
- **Waystones** (Adventure): a run can start at the entrance of any zone whose previous boss is defeated
  (chosen in the Shaman Camp; beating a boss moves it forward). The run then starts at the level expected
  there (`1 + 4 x zone`) with a band of 3 creatures from the zone before.
- **Abilities**: Rally (army +25 % HP, shaman +15 %, 30 s), War Cry (army +50 % damage for 6 s, 40 s),
  Spirit Bolt (4x shaman damage around you, 16 s). War Cry and Spirit Bolt are bought in the camp
  (always unlocked in Endless). Dash: 4 s.
- **Potions**: 3.5 % drop chance (+2 % per Herbalism rank), bosses drop 3; heal the shaman 25 % and nearby army 15 %.
- **Regeneration**: 1.5 % HP per second after 7 s out of combat.
- **Spirit Essence** (Adventure): from every kill, every level and the final victory. Kept by the save even
  when you die or abandon. Spent in the **Shaman Camp** on 12 permanent upgrades: Vitality
  (+12 % HP, 25 ranks), Strength (+10 % damage, 25), Pack Bond (+8 % army, 25), Leadership (+1 army, 20),
  Taming, Companions (start with creatures of the zone before your waystone), Swiftness, Wisdom, Fortune,
  Herbalism, War Cry, Spirit Bolt. Costs grow ~1.6x per zone's worth of ranks, like essence income.
- **Cycles**: after a victory, cycle N+1: enemies +50 % per cycle, rewards +25 %, bosses and waystones reset.
- **Endless**: a fresh shaman every run (no camp upgrades, both abilities unlocked, 3 meadow creatures tamed,
  first wave after 10 s); - **Endless**: a wave every 35 s (or 4 s after a clear), one zone table every 4 waves, enemies +3 % per wave
  (+10 % per wave past wave 37), zone bosses in order every 5 waves, the Ember Dragon every 50 waves.
  Score = kills x 10 + waves cleared x 100 + bosses x 500.
- **Saves** (Adventure): 6 slots (title, Adventure). A slot keeps the camp, essence, heroes, defeated bosses,
  waystone, cycle, discovered species, zones entered and the explored map. "Save and quit" (pause menu) or
  closing the window keeps the run in progress (position, level, army, run rewards) and "Continue" resumes it;
  the run is also saved every 60 s. Dying, abandoning or winning ends the run. Delete asks for a confirmation.
- **Fog of war** (Adventure, per save): the minimap and the world map show only the land seen (18 tiles around
  the shaman, kept in 4x4-tile cells); wild creatures appear on the minimap only within sight; a boss marker
  appears once its lair has been seen; zone names stay "???" until entered (map, camp waystone, saves screen).
  A species is known once one is defeated: the hero panel lists only known species (a zone tab stays "?" until
  its first one), a boss's health bar and the Endless boss banner say "???" until it has been beaten once, and
  the first kill of a species shows "New species".

### Balance targets

Checked with `tools/BalanceSim` (full table in `MILESTONES.md`, M15). Camp tier k = ranks of
{Vitality, Strength, Pack Bond, Leadership} = {2.5k, 2.5k, 2.5k, 2k}; boss z needs level `5 + 4 x (z-1)` and
tier z, and fails one tier earlier. Boss strength was tuned zone by zone so that tier z wins about 75 % of the
simulated fights.

| Boss | Level | Fails with (win %) | Beatable with (win %) |
|---|---|---|---|
| Rat King | 5 | T0 (0 %) | T1 (72 %) |
| Alpha Fox | 9 | T1 (2 %) | T2 (78 %) |
| Bog Hydra | 13 | T2 (0 %) | T3 (73 %) |
| Sand Wyrm | 17 | T3 (7 %) | T4 (81 %) |
| Canyon Behemoth | 21 | T4 (3 %) | T5 (73 %) |
| Wolf Alpha | 25 | T5 (6 %) | T6 (86 %) |
| Frost Mammoth | 29 | T6 (16 %) | T7 (74 %) |
| Crystal Queen | 33 | T7 (20 %) | T8 (79 %) |
| Magma Titan | 37 | T8 (13 %) | T9 (80 %) |
| Ember Dragon | 41 | T9 (42 %) | T10 = max ranks (74 %) |

The simulator ignores behaviors (breath, summons, ranged shots), regeneration, potions and abilities, so the
real bosses, especially the dragon, hit harder than these numbers.

## The world

### Streaming

- The world is split into 64x64-tile **regions**, each a DEFLATE-compressed file (ground, decor, obstacle and
  zone layers). Regions around the camera load in a background thread (synchronous read on a miss), with an LRU
  cache of 160 regions (~2.6 MB). Missing region files are open sea.
- Only a 160x160-tile window around the shaman is simulated (`SpatialGrid` window); units outside are frozen.
- `OpenWorldSpawner` keeps 12 packs in a 24-42 tile ring around the shaman, from the spawn table of the zone
  under each spot; calm packs farther than 55 tiles are removed; a boss appears when the shaman is within 45 tiles
  of its arena and resets past 70.
- The world map (M) is drawn from a pre-rendered `overview.png`.

### World from a picture

`world/WorldBuilder` turns a flat color-coded picture into the streamed world. The game ships
`src/main/resources/maps/world.png`; a `world.png` placed in `<user home>/.myapp/jeuNerveux/maps/` overrides it
(no rebuild of the game needed). `GEMINI_MAP_PROMPT.md` has a ready-made prompt to get such a picture from Gemini.

| Color | Meaning |
|---|---|
| `#2F6FD6` | Sea and lakes |
| `#000000` | Walls between zones |
| `#FF00FF` | Gates (where the road crosses a wall) |
| `#FFFFFF` | Road |
| `#FFFF00` | Start |
| `#FF0000` | Boss arenas (the last one is the dragon) |
| `#7CCB5A` `#1F6B2A` `#5E6B2E` `#E6CF7A` `#C8743A` `#8C8C8C` `#A9D6E5` `#8E44AD` `#4D4D57` `#8B1E1E` | Biomes 1 to 10 |

- **Zones are the land areas between walls**; the color only picks the biome. Their order is the gate chain
  from the start; the last zone holds the Ember Dragon. Worlds with more or fewer zones (2 to 16) stretch the
  10 creature tiers over their zones.
- The map is scaled so that the median zone road is **540 tiles = 2 minutes of running**; the build report gives
  the time of every zone.
- Walls are thinned to a continuous band, roads re-drawn 3 tiles wide, gates placed where the road crosses a wall,
  borders made organic, each biome dressed in its own style (trees, cacti, mesas, ice, crystals, lava...).
- Pictures drawn by an AI are cleaned first: small black specks (zone names, color codes) become land, walls that
  stop just short of the coast or of another wall are extended to it, two big areas of different biome colors
  touching without a black line are split by a wall, and a road crossing a wall without a gate gets one there.
- Safety: holes where two zones touch are sealed, unreachable zones get a carved gated passage, unreachable
  pockets are filled. `road.txt` (road from start to dragon) and `build_report.txt` are written next to the world.

Check a picture without the game:

```powershell
& "$env:JAVA_HOME\bin\java" -cp "build\classes\java\main;build\resources\main" com.example.app.world.WorldBuilder my_world.png build\world-test
```

`tools.SampleWorldImage <out.png> [seed]` draws the default picture (irregular island, 10 zones along an inward
spiral, meandering roads, lakes).

### Classic maps

The title screen, the Endless arena and the map editor still use the text map format: one line per row,
tiles separated by spaces, each tile `layer0:layer1:layer2` (ids from `tile/Tiles`, properties in
`tile/TileRegistry`: 41 tiles, which ones block and which are liquids). The editor saves maps in
`<user home>/.myapp/jeuNerveux/maps/`, which take priority over the bundled ones with the same name.

## Architecture

```
src/main/java/com/example/app/
  Main, GameWindow        entry point and window (keeps the run on close)
  GameCanvas              fixed 60 Hz loop, screens, input, music, legacy UI and editor managers
  screen/                 TitleScreen, SaveSlotsScreen (adventure saves), CampScreen (upgrades, waystone),
                          WorldBuildScreen, PlayScreen (HUD, pause), RunEndScreen, HeroPanel
  game/                   simulation and rules
    World                 units, AI, movement, collisions, combat, captures, leveling, abilities, potions
    Behaviors, Projectile creature behaviors, status effects, shots, dragon breath
    Unit                  one class for the shaman and every creature
    AnimalType            creature registry loaded from creatures.csv + species ladder stats
    Progression           species ladder (rungs), expected level, army size and camp tier (game and simulator)
    GameMode              rules of a mode: AdventureMode, EndlessMode, TitleMode, FreeRoamMode (editor)
    OpenWorldSpawner      spawns / removes packs and bosses around the shaman in the streamed world
    RoadProgress          how far along its zone's road a place is (stronger species toward the boss)
    SpatialGrid           neighbour queries in the simulated window
    Army, HeroRoster, WildPack, Abilities, Pickup, Effects, Hud, Minimap, Camera, RunStats
    SaveData, Upgrade     adventure save slots (progression, run in progress), camp upgrades
    FogMap, Records       explored map of a save; Endless records and last slot played
    Assets, PixelSprites, SpriteFactory   sprites (12 data-driven body plans) and caches
  world/                  WorldBuilder (picture -> world), WorldStore (cache), WorldFormat (region files),
                          WorldInfo (world.properties), RegionTiles (streamed tile source)
  tile/                   TileManager (chunk-cached rendering, collisions, classic or streamed maps),
                          TileRegistry, Tiles, editor managers
  ui/                     Gui (immediate-mode menus/HUD) and the original retained-mode UI framework (editor)
  handler/                keyboard and mouse (input latched once per frame)
  event/                  small event system (UI clicks, map changes)
  tools/                  dev tools (not used by the game at runtime)
  debug/AutoPilot         scripted player for automated play tests (path finding, travel mode)
src/main/resources/
  creatures.csv           every creature and boss
  maps/                   world.png (adventure picture), arena, TitleScenery and the editor maps
  tiles/                  16x16 tile images
  entities/               original PNG illustrations (used with -Djn.classicArt=true)
  sounds/                 music
```

### Rendering and performance

- The map is drawn from 16x16-tile chunks rendered once into images (LRU cache).
- Sprites are drawn once per size and frame, outlined, scaled x3 with nearest neighbour, and shared.
- Units are drawn only when on screen, sorted by their feet position.
- AI looks for targets 4 times per second per unit (staggered) through the spatial grid, with a tile
  line-of-sight check (nothing sees or attacks through walls).
- Measured by the road travel test on the 1722x1722-tile world (20 minutes, start to dragon): steady 60 FPS,
  worst frame 3 ms median and under 14 ms after the first load, 35-160 regions loaded (LRU cap), 40-76 units
  in the simulated window.

### Legacy UI framework (map editor)

The editor uses the original retained-mode UI (`ui/UIObject`, `ui/frame/UIFrame`):
- A UI object is placed by its absolute center and its size. With `drawCentered=true` its drawn center is its
  absolute center; otherwise the absolute center is the top-left corner of what is drawn.
- A frame contains other UI objects and lays them out from their size, their number and where the frame is
  anchored. With `drawReference=DRAW_BOTTOM_RIGHT_CORNER`, place the bottom-right corner where the absolute
  center should be; the frame then grows toward negative X and Y.

## Save files

In `<user home>/.myapp/jeuNerveux/saves/` (written atomically):
- `slotN.properties` (N = 1 to 6, plain text): name, dates, play time, essence, upgrade ranks, heroes, defeated
  bosses, waystone, cycle, discovered species, zones entered, statistics, the run in progress (`run.*`:
  position, level, XP, army, run rewards) and the balance version (`balance`: a save from before 3.2.0 gets the
  essence of its removed Strength and Pack Bond ranks back, and its saved army takes the new species stats). Since
  3.3.0 it also keeps how many creatures of each species were tamed (`tamed.*`, bestiary).
- `slotN.fog`: the explored map (compressed bits, one per 4x4 tiles), tied to the world it was explored on:
  a new world picture starts a new fog.
- `records.properties`: Endless best score and wave, last slot played.
- `keys.properties`: the key mapping (Java key codes, up to 3 per action).

Delete a save from the saves screen (Adventure > Delete). A save from before 3.1 (`save.properties`) becomes
slot 1 on the first launch (its killed kinds and beaten bosses count as discovered) and is kept as
`save.properties.old`. The built world is cached in
`<user home>/.myapp/jeuNerveux/worlds/` and can be deleted at any time (it is rebuilt on the next Adventure).

## Dev tools

Build the classes first (`.\gradlew.bat classes`), then run with the JDK of `JAVA_HOME`:

```powershell
& "$env:JAVA_HOME\bin\java" -cp "build\classes\java\main;build\resources\main" com.example.app.tools.BalanceSim
```

| Tool | Purpose |
|---|---|
| `world.WorldBuilder <png> <out dir>` | Builds a world from a picture, prints the report, writes a preview |
| `tools.SampleWorldImage <out.png> [seed]` | Draws the default 10-zone world picture |
| `tools.BalanceSim [tune]`, `tools.BalanceSim probe <id>` | Checks the species ladder and the bosses; `tune` measures the strength corrections, tunes pack sizes (written to `creatures.csv`) and prints the boss multipliers; `probe` shows win rates over pack sizes or boss strengths |
| `tools.SpriteSheet <out.png> [frame]` | Contact sheet of every creature (one row per zone, bosses last) |
| `tools.TileGenerator <tiles dir>` | Re-draws the generated tiles (biomes, roads, gates) |
| `tools.MapGenerator <maps dir>` | Re-generates the Endless `arena` map (seeded) |
| `tools.MapPreview <map> <tiles dir> <out.png> [px]` | Renders a classic text map to a PNG |

## Testing

There is no unit test suite. Three automated checks are used instead:

- **Balance simulator** (`tools.BalanceSim`, run from the project folder): 160 simulated brawls per species
  (army of the species just below, and of the one below that) and per boss (army of the zone's strongest and
  second strongest species), the shaman's health against the creatures of his level, and an economy table (packs
  needed per zone for its levels and its camp tier). `tune` takes about 10 minutes.
- **Autopilot** (`-Djn.autopilot=<seconds>`): a bot plays the real game (path finding around lakes and cliffs),
  buys upgrades between runs and logs FPS, worst frame, units, regions, level, army, heroes, kills, zone, bosses
  and memory. Use `-Djn.saves=<folder>` so it does not touch your saves:

```powershell
& "$env:JAVA_HOME\bin\java" "-Djn.autopilot=120" "-Djn.saves=test_saves" "-Djn.shots=shots" -cp "build\classes\java\main;build\resources\main" com.example.app.Main
```

- **Travel test** (`-Djn.autopilot.mode=travel -Djn.openGates=true`): an invulnerable shaman follows the whole
  road from the start to the dragon at normal speed and logs the time spent in every zone.

## Troubleshooting

- **`JAVA_HOME is not set` / "Cannot find a Java installation"**: use a JDK 21 or newer as `JAVA_HOME` (terminal) or as Gradle JVM (IntelliJ), then reload the Gradle project.
- **No music**: press N (music may be off), or the system has no audio output.
- **"The world could not be built"**: the picture in `maps/world.png` could not be read or has no zones; check it
  with the `WorldBuilder` command above, or delete the user-folder copy to go back to the bundled one.
- **A strange world after changing the picture**: delete `<user home>/.myapp/jeuNerveux/worlds/` to force a rebuild.
- **The map is all dark after changing the world picture**: the fog of war belongs to the world it was explored
  on, so a new world starts unexplored (the rest of the save is kept).
- **A save is missing or damaged**: saves are plain text files in `<user home>/.myapp/jeuNerveux/saves/`; a
  slot whose file cannot be read shows as empty, and starting a new game there replaces the file.
- **A map edited in the editor does not change in the game**: the game loads `arena` / `TitleScenery` by name;
  edited copies are saved with a `-savN` suffix in the user folder.
