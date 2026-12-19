# FEATURE-EDITORS

## Goal
Four editors that live on their own and can be reused in other projects, and that help Claude develop the game too:
- **World map**: paint `world.png` with its colour legend; check it the way the game's builder does (zones, gates, road
  time per zone) and show a preview.
- **UI style and visibility**: colours, fonts, panel see-through, and what each panel or HUD part shows and when
  (always, at a camp hut, with F10, with F12); the game reads the file the editor saves.
- **Balance values**: species and spawn numbers (stats, elite and pack rates), saved to files the game reads at start.
- **Classic tile maps**: the title screen and Endless arena maps, taken out of the game into the standalone editor.

Rules (TESTS_METIERS.md, area "Editors", EDIT-01 to EDIT-05): own Gradle module `editors/`, no game class inside; each
project describes what it edits in a config file; each editor runs alone (JBR 21) and builds one jar; the game only
reads the files they save.

## Current state
- 2026-12-19, 5.3.0: the `editors` module (checkEditors, one jar per editor, `gradlew :editors:worldMap`) and the world
  map editor (PaletteEditor) done. Next: the UI style and visibility editor (SettingsEditor + the game reading
  `ui.properties`), then balance (TableEditor + spawn numbers), then the tile map editor (and the in-game one removed).
- Also done the same day: 5.2.9 panels dark only behind their texts, 5.2.10 night elites 1 in 50.
- User decisions:
  - 2026-12-19, the user listed « the map », « the ui (style, what is shown and when) », « these editors should help you
    to developp the game too », « ask me for relevant editors first »; asked, chose all four: World map, UI style and
    visibility, Balance values, Classic tile maps.
  - 2026-12-19: « i want the editors to live on their own and can be reused for other projects »; asked, chose
    « Java apps, this repo » (own Gradle module, project config files, one jar each; easy to move to its own repo).
  - In game (debug mode) was the user's first wish « if possible »; replaced by « live on their own ».

## Design
- Module `editors/` (Java 21, Swing only, package `editors`), no dependency on `core` or the game: `checkEditors`
  fails the build if any file imports `com.example.app`.
- Each editor: `java -jar editors/build/libs/<editor>-<version>.jar <config.properties>`; no argument opens a file
  chooser. Paths in a config are relative to the config's folder. A `--check` / headless mode prints what the editor
  would show (for Claude and scripts).
- JeuNerveux's configs: `editors/configs/` (world-map, ui, balance, tile-maps).
- Engines, generic:
  - **PaletteEditor** (world map): a PNG whose colours mean things; legend from the config (hex, name, key); pencil,
    brush, line, rectangle, flood fill, picker, zoom and pan, undo; unknown colours counted and shown. `check.command`
    runs a project command on a temp copy of the picture (unsaved edits included) and shows its output and preview.
    For JeuNerveux: `WorldBuilder <picture> <out dir>` from the newest game jar (`{newest:../JeuNerveux-*.jar}`).
  - **SettingsEditor** (UI, spawn numbers): a `.properties` file edited through a schema (groups; types colour, int,
    number with range, enum, boolean; description); keeps comments and order of the file.
  - **TableEditor** (species): a CSV table with a column schema (types, ranges), sorting, filter, keeps comment lines.
  - **TileMapEditor** (classic maps): grid text format from the config (cell and layer separators, layer count),
    tile palette = id -> name + image file.

## Test setup
- Compile the editors alone: `javac --release 21 -d build/bench/ed/cls $(find editors/src/main/java -name '*.java')`.
- `build/bench/ed/EdShots.java <config> <out>`: builds the palette editor offscreen (`-Deditors.offscreen=true`), paints
  it into pictures and drives the canvas with dispatched mouse events (no OS input, safe while the user plays):
  zoom, brush stroke, undo/redo, right-click pick, unknown overlay, Check tab, save to a copy.
- Gradle in a copy: `build/bench/edsrc` (tracked files + editors), `./gradlew :editors:paletteJar`.
- Another project's shape: `build/bench/edother` (a 40 x 30 mask, 2-colour legend, `check.command = "{java}" -version`).
- Build in a copy, never in the project's `build/classes` (handoff rule): `gradlew :editors:jar` in a copy of the
  tracked files, as rel3.sh does for the game.
- Headless check of each editor on JeuNerveux's config and on a config of another shape (another project's legend).

## Key facts
- WorldBuilder on the 1024 x 1024 world.png takes about 4 s from the release jar (report 178 lines, preview 625 x 625).
- `WorldBuilder.main(<picture.png>, <out dir>)` prints the report and copies `overview.png` next to the picture as
  `<name>_world.png` (so the picture must be a temp copy, not the one in resources).
- Classic maps: `src/main/resources/maps/` (TitleScenery, arena, map2, ...), cells `layer0:layer1:layer2`, ids from
  `tile/TileRegistry` (41 tiles), images `src/main/resources/tiles/<file>.png`.
- Species: `src/main/resources/creatures.csv` (187 lines with comments), read by core `AnimalType` via `FileUtils.loadFile`.
- `tuning.csv` is the user's hand tuning (untracked, Tune tab): never write it from Claude; the balance editor leaves it alone.
- Spawn numbers are Java constants today (World.ELITE_PACK_CHANCE, NIGHT_ELITE_CHANCE, CAPTURE_CHANCE, ...).
- UI colours are `Ui` static finals; sizes `TextStyle`; visibility conditions are scattered `DevMode.numbers()`,
  `DevMode.inUse()`, `atCampHut()` checks (bestiary columns, leaderboard, HUD numbers).

## What works
- PaletteEditor: Picture keeps RGB in a DataBufferInt image drawn directly; undo stores only the changed rectangle of
  a stroke (clone at stroke start, crop at the end). Check on a temp copy named like the file, so WorldBuilder's
  `<name>_world.png` lands in the temp folder, never next to the real picture.
- `{newest:../../JeuNerveux-*.jar}`: picks the release jar (the user's older untracked jars are older).

## What didn't work
- `Path.resolve` of a glob with `*`: InvalidPathException on Windows; the folder and the name pattern are split first.
- A test harness piping java through `grep | head` with an undisposed frame: the JVM stays alive (AWT), grep buffers,
  nothing shows; harnesses end with System.exit in finally.

## Untested ideas
- The game reloads `ui.properties` when it changes, in debug mode, to see UI edits live.
- A "Run the game" button in each editor (command from the config).
