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

Result (5.3.0 to 5.3.4, done): the four editors in `editors/` (palette, settings, table, tile map jars), JeuNerveux's
configs in `editors/configs`, the game reading `ui.properties` and `balance.properties`; no map editor left in the game.

## Current state
- 2026-12-19, 5.3.0: the `editors` module (checkEditors, one jar per editor, `gradlew :editors:worldMap`) and the world
  map editor (PaletteEditor) done.
- 2026-12-19, 5.3.1: the UI editor (SettingsEditor, `gradlew :editors:ui`) and the game reading
  `src/main/resources/ui.properties` (core `UiFile`): 14 menu colours, 5 text sizes, 18 "what shows when" rules
  (`game.Shown`: always, hut, f10, f12, never). Read again within a second of a save while the debug mode is available.
  Defaults = the game before (pictures identical).
- 2026-12-19, 5.3.2: the balance editor (TableEditor, `gradlew :editors:balance`): creatures.csv as a typed table
  (sort, find, duplicate / delete row, wrong cells red) and a "Spawn numbers" tab for the new
  `src/main/resources/balance.properties` (core `game.Balance`, read at start: packs around, spawn distances, elite
  chances, Endless waves; defaults = the code's values). Check runs the new `tools.SpeciesReport` from the newest
  release jar on the table as it is (`-Djn.creatures=<file>`). SettingsEditor's form is now `SettingsPanel`, shared.
- 2026-12-19, 5.3.3: the tile map editor (TileMapEditor, `gradlew :editors:tileMaps`): the classic text maps with
  the game's 41 tile pictures, layers, pencil / rectangle / fill / picker, undo, zoom and pan, Solid view, new and
  resize; `--check`, `--stats`, `--png`.
- 2026-12-19, 5.3.4: the in-game map editor taken out of the game (`-Djn.editor`, title screen buttons, MapDrawer /
  LoadMap / MapCreate managers, FreeRoamMode, the retained-mode UI framework and event system, FileUtils.saveMap);
  fast move keeps its debug panel toggle, its start flag is now `-Djn.fastMove`. The four editors the user chose are done.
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
  - **SettingsEditor** (UI, spawn numbers): the `.properties` file describes itself with comment lines (`# @group`,
    `# @type colour|colour+alpha|int a..b|number a..b|choice ..|flags ..|bool|text`, the last plain comment = the
    description); a form per group; saves only the values (comments, order, line endings kept); `--list`, `--set`.
  - (Since 5.7.0 the table is a page of the creature designer, `table.TablePage`, and TableEditor is gone: FEATURE-DESIGNERS.md.)
  - **TableEditor** (species): header line + rows, comment lines anywhere; column types from the config (`text`, `int`,
    `number`, `choice`, `bool`, `colour`, `list <sep> words`, `range a..b`, `ref`), `required`, `key`; JTable with a
    TableRowSorter (view only), combo editors for choices, red wrong cells; optional `settings` tab (SettingsPanel)
    and `check.command` ({file} {tmp} {name} {settings}); saves only changed rows; `--check`, `--set`, `--settings`.
  - **TileMapEditor** (classic maps): `Grid` reads the text format (cell and layer separators from the config, size
    and layer count from the file), undo by whole copies (maps up to 100 x 100 x 3); tiles `tile.<id> = picture name`,
    `solid`, `empty`, `layers`; canvas with zoom and pan; headless `--check`, `--stats`, `--png`.

## Test setup
- Compile the editors alone: `javac --release 21 -d build/bench/ed/cls $(find editors/src/main/java -name '*.java')`.
- `build/bench/ed/EdShots.java <config> <out>`: builds the palette editor offscreen (`-Deditors.offscreen=true`), paints
  it into pictures and drives the canvas with dispatched mouse events (no OS input, safe while the user plays):
  zoom, brush stroke, undo/redo, right-click pick, unknown overlay, Check tab, save to a copy.
- Gradle in a copy: `build/bench/edsrc` (tracked files + editors), `./gradlew :editors:paletteJar`; since 5.3.1
  `build/bench/gsrc` (gside.sh copies `editors/` too) `./gradlew :editors:assemble`.
- `build/bench/ed/SetShots.java <config> <out>`: the settings editor offscreen: a picture per tab, a hex typed, an
  opacity slid, flags ticked, a wrong size refused, save, search. Its file: `build/bench/ed/set/` (a copy of ui.properties).
- `build/bench/tmp/k53/ui.sh <snap> <name> -Djn.ui=<file>` (UiShots): the game frozen at a camp hut, the UI file
  changed while it runs, pictures after the reload (`[UI] ui.properties read again` in the log).
- `-Djn.ui=<file>`: the game reads and watches that file instead of the project's (tests, trying a style).
- `build/bench/ed/TableShots.java <config> <out>`: the table editor offscreen on `build/bench/ed/bal/` (copies of
  creatures.csv and balance.properties; its check runs SpeciesReport from a side snapshot's classes): wrong cells,
  save refused, sort, find, duplicate, delete, numbers tab, save, Check tab.
- `build/bench/tmp/k54/BalProbe.java`: prints the spawn numbers the game read (`-Djn.balance=<file>` to try one).
- Another project's table: `build/bench/edother/tab` (`;` separator, `//` comments, a ref column).
- `build/bench/ed/TileShots.java <config> <out>`: the tile map editor offscreen on copies (`build/bench/ed/tm/maps`):
  pencil stroke, rectangle, fill, right-click pick, obstacle layer, Solid view, undo / redo, save, switch map, new map.
- Another project's map: `build/bench/edother/tm` (`,` cells, one layer, an unknown id reported).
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
- Spawn numbers in balance.properties since 5.3.2 (World ELITE_PACK_CHANCE, NIGHT_ELITE_MUL, NIGHT_ELITE_CHANCE;
  OpenWorldSpawner TARGET_PACKS, SPAWN_MIN/MAX_TILES, DESPAWN_TILES; EndlessMode FIRST_WAVE, WAVE_TIME, MAX_WILD,
  MAX_PACKS). Still constants: CAPTURE_CHANCE, POTION_CHANCE, XP curve (not spawn numbers; could join the file).
- `0.02` parsed is the same double as `0.04 / 2`, so the night elite chance from the file equals 5.2.10's exactly.
- The game splits creatures.csv on `,` with no quoting: the table editor refuses a cell holding the separator.
- Before 5.3.1, UI colours were `Ui` static finals, sizes `TextStyle`, visibility scattered `DevMode.numbers()`,
  `DevMode.inUse()`, `atCampHut()` checks; now `Ui.restyle()`, `TextStyle.resize()`, `Shown.is(key, world)`.
- Fonts are cached per TextStyle object (Swing `platform` field, libGDX GdxFonts IdentityHashMap): `resize()` makes a
  new object only for a size that changed, so an unchanged file keeps every font.
- The world map (M) always draws, whatever `show.hud_minimap` says: hiding it would leave M doing nothing.

## What works
- PaletteEditor: Picture keeps RGB in a DataBufferInt image drawn directly; undo stores only the changed rectangle of
  a stroke (clone at stroke start, crop at the end). Check on a temp copy named like the file, so WorldBuilder's
  `<name>_world.png` lands in the temp folder, never next to the real picture.
- `{newest:../../JeuNerveux-*.jar}`: picks the release jar (the user's older untracked jars are older).
- Live UI: `App.update` calls `UiFile.poll` while `DevMode.available()`; it compares the file's time once a second and
  calls `Ui.restyle()` and `TextStyle.resize()`; `Shown` rebuilds its masks when `UiFile.version()` grows.

- 2026-12-22, 5.4.36 (the user: "there is missing parameters in the ui editor", "each menu should have its tab"): a tab per menu, 84 rules
  (18 before) and 26 colours (14 before); `# @word` lines give the ticks plain names; Find greys the tabs without a match. The leaderboard's
  rule was there since 5.3.1, 8th line of a flat list with `hut f10 f12` for labels: nobody could find it. `ShownTest` fails when the file
  lacks a rule the game reads.
- SettingsEditor keeps the file's line endings (read as text, split on `\r?\n`, joined with the file's own).

- TableEditor: the JTable and its TableRowSorter are made before the file is read; `fireTableStructureChanged()`
  after `setRowSorter` tells both the rows and columns (before it, the sorter kept 0 rows: IndexOutOfBounds on edit).
- 5.4.10 help in the window (the user: « add explanations on how to use the editors and what is expected ... in the
  editors ui directly »): `common/Help`, a JEditorPane fed by a small Markdown (how-to in the jar under
  `editors/common/help/`, so every editor jar carries it; the project's part from the config's `help`). Docked in a
  JSplitPane (resize weight 1 keeps the help's 420 px); the palette editor, already with side tabs, gets a Help tab.
  `show(boolean)` could not be the name: it overrides `Component.show(boolean)`, which `setVisible` calls. Inside the
  table header's anonymous class, `table` is JTableHeader's own field: `TableEditor.this.table`.

## What didn't work
- Writing the settings file with `Files.write(lines)`: every line got CRLF on Windows, so git saw the whole file changed.
- `Path.resolve` of a glob with `*`: InvalidPathException on Windows; the folder and the name pattern are split first.
- A test harness piping java through `grep | head` with an undisposed frame: the JVM stays alive (AWT), grep buffers,
  nothing shows; harnesses end with System.exit in finally.

## Untested ideas
- A "Run the game" button in each editor (command from the config).
- Saves shown live in a running debug game: the user asked for it (2026-12-19, all four); plan in `FEATURE-LIVE-EDITORS.md`.
