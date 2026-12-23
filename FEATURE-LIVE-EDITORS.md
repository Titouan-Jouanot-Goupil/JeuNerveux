# FEATURE-LIVE-EDITORS

## Goal
A save in any of the four editors shows in a running debug game, without restarting it, and without lag.

- The user, 2026-12-19: "Can the editor edit the game and the debug play be updated dynamically ?", then "Yes, all four,
  will the debug mode be laggy ? Is there possibility to make the debug play update almost seemlessly ?"
- The four files: `ui.properties` (UI editor), `balance.properties` and `creatures.csv` (balance editor, a part of the creature designer since 5.7.0), the classic tile
  maps `maps/*` (tile map editor), `maps/world.png` (world map editor), all in `src/main/resources`.
- Only while the debug mode is available (`DevMode.available()`: `-Djn.dev=true`, which `gradlew run` sets, or the secret
  keys). Players never get it. The game reads the project's own files, as the UI file already does.
- Seamless: watch and read the files off the game thread, apply the result between two frames. The world map rebuild
  (about 4 s) runs in the background while play goes on, then swaps in.
- Rules: TESTS_METIERS.md, area "Editors", EDIT-06 (live, all four) and EDIT-07 (no lag). Earlier editor rules EDIT-01 to
  EDIT-05 still hold: the editors stay free of game classes and reusable in other projects.
- Done when: each file saved while playing shows within about a second (the world: once its rebuild is done), no frame over
  1/60 s at a UI, balance, species or tile map save, the game unchanged when nothing is edited (seeded bench fingerprints),
  and the jar unchanged for players.

## Current state
- 2026-12-20: 5.4.1 done (tile map editor: the map list shows the open map, question 3). 5.4.2 done: step 1, the watcher
  (core `debug/LiveFiles`), with `ui.properties` moved onto it. 5.4.3 done: step 2, `balance.properties` live. 5.4.4
  done: step 3's stats, `creatures.csv` live. 5.4.5 done: the looks re-baked in the background (question 1's
  answer). 5.4.6 done: classic tile maps. 5.4.7 done: the world map
  (question 2's answer). 5.4.8 done: the editors' Play buttons (question 4). The plan is done: what is left is
  the user's own play test (a real `gradlew run` from an editor's Play, saves while playing).
- Live today: `ui.properties`, `balance.properties`, `creatures.csv` (stats at once, looks about half a second later),
  `maps/*` (the map on screen at once, the others when they next open), `maps/world.png` (built in the background,
  then the run goes on on the new island with the save adapted). `App.update` calls `LiveFiles.step()`: it starts the watcher the first step with
  `DevMode.available()` and runs what the watcher read. `UiFile.poll` is gone (`UiFile.read` off the thread, `apply` on it).
- User decisions:
  - 2026-12-19: all four editors live (« Yes, all four »), debug only (proposed, accepted with that answer).
  - 2026-12-19: « write the handoff after answering, i will continue in a new session ».
  - 2026-12-20, the open questions answered (picked from the options asked):
    1. Species looks: « Re-bake in background » (debug only: the running game starts the `art` bake for the changed
       species in a separate process, loads the new pictures when ready; stats switch at once).
    2. World swap: « Adapt the save » (debug only: fog kept where the tile still exists, shaman and army to the nearest
       walkable tile, a warning that the save now belongs to the new island).
    3. Tile map editor map list: « Yes, as 5.4.1 » (its own milestone first; the live work starts at 5.4.2).
    4. Play button in each editor: « Yes, after live work » (a milestone after the five live steps).
- Already told the user (2026-12-19): no lag expected; spawn numbers, species and tile maps switch within a frame or two;
  the world map rebuilds in the background and swaps in at once, maybe with one short hitch.
- Open questions (answered 2026-12-20, see the decisions above; kept for their details):
  1. **Species looks.** Stats can change live. Colours, features, body and size come from the atlas baked at build time
     (`art` module, AtlasBake with the AWT sprite makers; desktop-gdx `GdxArt` reads it), and the game has no AWT.
     Options: (a) looks change at the next `gradlew run`, stats live (the simplest); (b) debug only, the running game
     starts the `art` bake for the changed species in a separate process and loads the extra pictures when they are ready
     (a second or two later); (c) a pure Java sprite maker in core (large work). Recommend (b), else (a).
  2. **World swap and saves.** A new `world.png` changes the world id (`WorldStore.layoutHash`) that saves belong to, and
     the save's explored map (fog), road progress and camp places were made for the old island. Proposed: debug only,
     keep the save's fog where the tile still exists, move the shaman and army to the nearest walkable tile, and print a
     warning that the save now belongs to the new island. Ask before building.
  3. Still unanswered from the gallery turn: fix the tile map editor's map list as 5.4.1 (opened on a named map, the list
     at the top still shows the first map's name, TitleScenery; one line in `TileMapEditor.open`).
  4. Optional, offered: a "Play" button in each editor (command from the editor's config) that starts a debug game on
     what is being edited, e.g. Endless on the arena being drawn.

## Plan (one milestone each, 5.4.1 onwards; ask before pushing)
1. **Watcher.** A core class (say `debug/LiveFiles`) running a daemon thread while `DevMode.available()`: every 0.5 s it
   compares the time and size of each watched file in the project's `src/main/resources` (found like `UiFile`: the
   folder, or `../src/main/resources`; the `-Djn.ui`, `-Djn.balance`, `-Djn.creatures` overrides win). A file is read
   once its time and size have not changed between two looks (the editors write in one go, but never read a half-written
   file), parsed on that thread, and the parsed result is queued. `App.update` takes what is queued and applies it on the
   game thread. `UiFile.poll` moves onto it (the reading leaves the game thread). A file that cannot be read or parsed
   keeps the old values and prints why (`[LIVE] ...`).
2. **Spawn numbers.** `Balance` reads `balance.properties` once into a final map. Its 12 users are static finals:
   EndlessMode (WAVE_TIME, MAX_WILD, MAX_PACKS, FIRST_WAVE), OpenWorldSpawner (SPAWN_MIN_TILES, SPAWN_MAX_TILES,
   DESPAWN_TILES, TARGET_PACKS with the `-Djn.packs` override, TARGET_UNITS = TARGET_PACKS * 25 / 2), World
   (NIGHT_ELITE_MUL, ELITE_PACK_CHANCE, NIGHT_ELITE_CHANCE). Make them plain static fields set by one `reload` (same
   clamps and defaults), and check nobody caches them elsewhere (arrays, constructors, ring sizes).
3. **Species stats.** `AnimalType.load()` (static, `ALL` list and `BY_ID` map; a unit holds its `AnimalType` and the
   index is its place in `ALL`). Reload: parse into new objects, copy the fields into the existing objects by id (units
   keep their type object), add new ids at the end of `ALL`, keep a deleted species (marked, no new spawns) until the next
   start; keep the Tune tab's multipliers in memory (`t.tune`, never write `tuning.csv`); then `AnimalType.layout()` and
   rescale the living units of each changed species the way `Tuning.rescaleLive(w, t, before)` does (health and damage
   by ratio, health fraction kept, attack speed, speed, reach, size). Rebuild whatever lists species per zone (the
   spawner's tables, weights, the bestiary). Then the looks, by the user's answer to question 1.
4. **Tile maps.** `TileManager.loadMap(name)` reads through `FileUtils.loadMap` (`loadFile("maps", name)`: the user's
   game folder first, then the classpath copy), used by TitleMode ("TitleScenery") and EndlessMode (`MAP`). Live: read
   the project file; if it is the map on screen, `tileM.setTileMap(new)` (it calls `refreshAll`), then move any unit
   standing on a newly solid tile to the nearest free one; a map of another size: the same, units kept inside.
5. **World map.** `AdventureMode.start()` calls `WorldStore.ensureWorld()` (cache by picture hash, else `buildWorld`,
   about 4 s), then `tileM.loadWorld(info)`, `RoadProgress.load(info)`, `new Merchants`, `new Phoenix`, `new Mistral`.
   Live: build on a background thread at low priority, then between two frames swap in the new info and rebuild those
   five; keep units on walkable tiles (nearest one), handle the save by the user's answer to question 2. Upload the new
   region textures a few per frame (RegionTiles) if the swap frame is too long.
6. **Measure and check** (EDIT-06, EDIT-07): worst frame around each kind of save; seeded bench fingerprints with no
   edit identical to 5.4.0; the jar: no watcher thread without the debug mode.

## Test setup
- Game snapshots and benches (build/bench/tmp, not in git): `bash build/bench/tmp/gside.sh <name>` builds desktop-gdx from
  a copy of the tree into `build/bench/snap/<name>-gdx` (pass the bare name); `gfps.sh <snap> <name> <seconds> [flags]`
  runs the seeded bench (`FPS=60`, `ZONE=`), `-Djn.shots=<dir>` saves frames; `gmenu3.sh <snap> <name>` takes the 23 menu
  pictures ("exit 127" is normal).
- To test live reading without touching the project's files: point the overrides at copies (`-Djn.ui`, `-Djn.balance`,
  `-Djn.creatures`; add the same for the maps folder and world.png), start a bench, and change the copy from a background
  `sleep N; perl -pi -e ...` in the same bash call.
- Frame times: `DebugOverlay` prints "worst frame" (`gc.getWorstFrameMs()`); log it around each reload.
- Editors offscreen, driven by reflection, on copies, never saving the project's files: `-Deditors.offscreen=true`,
  harnesses in `build/bench/ed` (GalleryShots, TableShots, TileShots).
- Before any real keyboard or mouse test, make sure no game window of the user's is open.
- Release: `bash build/bench/tmp/rel3.sh <old> <new>` (git add new files first), milestone entry with
  `perl build/bench/tmp/mile.pl`, commit with `bash build/bench/tmp/commit.sh <msgfile>`.

## Key facts
- The SpatialGrid is rebuilt every tick and nothing else holds an array sized by the map: a map of another size is
  safe to swap (5.4.6).
- `UiFile.load()` already finds the project file (`src/main/resources` or `../src/main/resources`, `-Djn.ui` override) and
  `poll` compares its last-modified time once a second.
- `FileUtils.loadFile(dir, name)` reads `<user game folder>/<dir>/<name>` first, then the classpath. With `gradlew run`
  the classpath copy is the one made at build time, so live reading has to go to `src/main/resources` directly.
- `Tuning.change` / `reset` already re-lay species (`AnimalType.layout()`) and rescale living units live: reuse it.
- Creature pictures are in the atlas baked at build time by `art` (AtlasBake, AWT); the game jar has no AWT
  (desktop-gdx compiles with `--limit-modules java.base`, `gameJar` refuses AWT, Swing, ImageIO, Java Sound).
- WorldBuilder on the 1024 x 1024 world.png: about 4 s from the release jar (FEATURE-EDITORS.md).
- The art module is built by `gradlew run` (desktop-gdx's bakeAtlas needs it): `art/build/classes/java/main` in the
  project. A tree that never ran it has no `art/build` (this one did not on 2026-12-20): then new looks wait for the
  next start. Benches pass `-Djn.artClasses=<snapshot>/art/build/classes/java/main` (build/bench/gsrc), which hid a bug until
  5.4.19: under a real `gradlew run` the game started in `desktop-gdx`, whose own `src/main/resources` (the fonts) was taken
  for the project's, so the art module was not found and looks waited for the next start. Now `gradlew run` starts in the
  project folder and `FileUtils.projectResources()` knows the project's folder by its `creatures.csv` (checked under `gradlew run`).
- The editors save `creatures.csv` and `balance.properties` changing only the edited lines, line endings kept.
- Bench at 60 FPS (gfps.sh, AJ1, zone 4 idle; 2026-12-20): worst frame per 2 s is 2-8 ms, with spikes of 13-75 ms at the
  same times in runs with and without edits (region loading): judge a live apply by the window that holds it, against a
  no-edit run.
- Text sizes map to pixel fonts at multiples of 8 (`GdxFonts.pixelSize`: 13-17 -> 8, 20-28 -> 16, 30 -> 24, 46 -> 32): a
  size change usually reuses an existing font; a new pixel size makes one with FreeType on the next draw (not measured).
- Seeded fingerprints: `gfps.sh <snap> <name> 90` (uncapped) prints 45 `[SIM] t=.. hash=..` lines; compare without the
  `units=` field. A baseline snapshot of the last commit: `git archive HEAD ... | tar -x` into build/bench/gsrc541, then
  `gradlew :desktop-gdx:installDist` there (build/bench/snap/v541-gdx).

## What works
- 5.4.2 `LiveFiles`: a daemon thread (MIN_PRIORITY) stats each watched file every 0.5 s; read when the (time, size) seen
  at this look equals the last look's and differs from the last read; the parsed value queued as a Runnable that
  `step()` runs on the game thread. `LiveFiles.watch(name, path, reader, apply)` adds a file; `project(property, name)`
  finds it (-D file, else src/main/resources or ../src/main/resources). Registrations are in `LiveFiles.start()`.
- UI file on it: read 0.4-0.6 ms, applied 0.1-0.3 ms; a two-part write read once; a deleted file reported and kept.
- 5.4.3 spawn numbers: the 12 static finals became plain statics set by one `balance()` per class (OpenWorldSpawner,
  EndlessMode, World; static block at their place), `BotShaman.ELITES_PER_MINUTE` a method; `Balance.apply` swaps the
  values map, calls the three, prints the changed lines. Same clamps and defaults as at start, so live = restarted with
  the file; nothing else cached them (no arrays or ring sizes). Fingerprints unchanged.
- 5.4.4 species: `AnimalType.parseLive` (watcher thread: fresh objects; refuses a wrong row with its line, an id twice,
  a base / summon that is no species of the file) then `AnimalType.reload(fresh, world)` (game thread): a row whose text
  changed is copied into the existing object by id (`copyFrom`, the CSV columns are no longer final); `ORDER` (new) is
  the CSV order the ladder follows, `ALL` keeps the first order (its index sizes the heroes', bots', saves' arrays);
  then `Tuning.applyPacks`, `layout`, `BY_ZONE` and `AdventureMode` zone pools again; every species whose 10 stats moved
  is rescaled with `Tuning.rescaleLive` (now returns the count, prints under a tag). `LiveFiles` applies with the world
  (`step(world)` from App.update). A new species: next start (15 arrays sized by `AnimalType.count()` in HeroRoster,
  BotShaman, SaveData, World); a removed one stays in its place in `ORDER`.
- Measuring frames: `LiveFiles` prints the longest step-to-step time in the second after an apply and in the second
  before. The bench's `[AP] worst` (every 2 s, the last 1-s window) misses half the seconds.
- 5.4.5 looks: `AnimalType.reload` returns the species whose look key changed (body, colours, sorted features, tint,
  size, boss, behavior); `debug/LiveArt.bake` runs `tools.AtlasBake --species <ids> <tmp>` in a separate java (the
  game's own java; class path: the project's src/main/resources, the art classes, the game's class path;
  `-Djn.creatures=<a copy of the saved file>`), MIN_PRIORITY daemon thread, one bake at a time (saves meanwhile join the
  next round, from the newest file). The species mode writes only those species, pages cropped to their height (the
  full bake is unchanged: atlas byte-identical). `Art.loadSpecies(dir)` (GdxArt: sprites.txt and the PNGs decoded into
  Pixmaps, off the game thread) then `Art.useSpecies(loaded, types)` between two frames: the new pages appended to
  the atlas pages, the species' old keys and cut sprites dropped, so the next draw cuts the new ones.
  Measured (bench 60 FPS, zone 3): baked in 0.4 s for 1-3 species, swapped in 0.38-0.82 ms, the second after 17.5-25.7 ms
  (the bench's own spikes, 17-50 ms, come every few seconds with no edit). Frames show the new colours.
- `DevTools.runWorldPicture` (Tools tab) runs SampleWorldImage with the art classes too (`LiveArt.artClasspath`); it
  could not start since 5.4.0 moved the AWT tools to the art module.
- 5.4.6 tile maps: `TileMap.read(path)` (watcher thread; refuses a row of another length, a tile with another layer
  count, an id that is no tile, with its line), then `LiveFiles.mapSaved` (game thread): `TileManager.useLive(name, map)`
  keeps it for the run (`loadMap` takes a copy of it before the build's file), and if `tileM.shows(name)` (classic map of
  that name, no streamed world) `setTileMap(copy)` (refreshAll: the renderer's chunks and the minimap follow) then
  `World.unstick()` (each unit kept inside, then moved to the nearest tile ring by ring where `isBlocked` is false, 40
  tiles at most). Every non-png file of the maps folder at start is watched (`-Djn.maps=<folder>`). Measured: read
  1.9-3.1 ms, applied 0.2-4.8 ms, the second after 16.9-18.0 ms at 60 FPS.
- 5.4.7 world: the watcher reads the bytes; `LiveWorld.build` (MIN_PRIORITY thread, one at a time, the newest picture
  next) skips a picture of the same layout id, else `WorldStore.buildLive(bytes, "world-live0|1")` (2.2-3.1 s for
  1874 x 1874 while the game runs); then `LiveWorld.swap` on the game thread: in a run (Adventure on a PlayScreen, the
  shaman alive, not ending) `saveRun()`; `adapt`: `FogMap.movedTo` (cells inside both), side gates closed and
  `gatesWorld` set to the new layout id (so `AdventureMode.start` does not send the run to its waystone), guard and
  elite timers zeroed, `save.save()`; `WorldStore.useLive(info)` (`cachedWorld`, `ensureWorld`, `current` return it);
  in a run `app.startRun(new AdventureMode())` (resume on the new island). The first step of the next Adventure world
  (not the one on screen at the swap) runs `World.unstick(200)`. The builder thread waits for the swap before the next
  build, so the two folders never change while in use. `LiveFiles.step(app, world)` keeps the App for it.
  Measured: swap 14-22 ms; the frame holding it 48-59 ms; the shaman moved 237,1610 -> 239,1603 when the start became
  water; fingerprints unchanged.
- 5.4.8 Play: `editors/common/Play` (generic: `play.command` and `play.folder` in a config, `{script:../../gradlew}` picks
  gradlew.bat on Windows; the program's output in `<config>-play.log` of the temporary folder; one at a time; JAVA_HOME
  set to the editor's Java when absent, Gradle needs one). Each editor saves first (table and settings: their save now
  says if it saved; tile maps: a new map needs Save as). Game side: `-Djn.play=adventure|endless|title|map:<name>` read
  in `App.begin` (debug mode, no autopilot) by `LiveFiles.play`; `EndlessMode(String map)`, `TitleMode.MAP`.
  `gradlew run` forwards `-Djn.*`; a .bat gets `-Djn.play=map:arena` intact (`%*`).

## What didn't work
- First bench test: the files' path set in a `S=... && ... &` chain was lost (the whole chain ran in the background
  subshell), so the game got `-Djn.ui=/ui.properties` and watched the project's own file. Set shell variables on their
  own line before a backgrounded edit script.
- Reading a failed bake's output as UTF-8: Java's own messages are in the Windows code page ("Causé par"), so the
  reason read "Input length = 1". Decoded with `native.encoding` since.
- World swap, first try: `LiveWorld.step` ran in the same step as the swap, on the world being left (the screen switches
  at the next step), so it moved the old run's shaman with the new island's tiles; the new run's shaman stayed in the
  water (the bench's `[AP] units in solid tiles: army=1`). It now skips the world on screen at the swap.
- A test picture with water around the start (not over it) changed the island's scale (2800 x 2800 instead of
  1874): the builder sizes the island from the picture, so the shaman's tile landed on dry ground elsewhere. Moving
  the start dot kept the scale.

## Untested ideas
- Watch with `java.nio.file.WatchService` instead of polling times: fewer checks, but Windows sends several events for
  one save; the 0.5 s poll of a dozen files costs microseconds, so the poll is simpler.
- Show "[LIVE] creatures.csv: 3 species changed" for two seconds in the debug overlay, so the user sees the save land.
