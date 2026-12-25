# Editors

Editors for game files that live on their own: plain Java 21 and Swing, no game code inside. A project describes what
it edits in a small `.properties` config file, so any project can use them. The Dark Cult's Hope's configs are in `configs/`.

| Editor | Edits | Jar |
|---|---|---|
| Palette | A PNG whose colours mean things (a world map, a level mask), with a legend, checked by the project's own command | `palette-editor-<version>.jar` |
| Settings | A `.properties` file whose comments describe its settings (colours, numbers, choices, ticks), as a form with a tab per group | `settings-editor-<version>.jar` |
| Tile map | A text tile map (a line a row, cells of layer ids) drawn with the project's tile pictures; layers, pencil, rectangle, fill, picker | `tilemap-editor-<version>.jar` |
| Creature | A CSV-like table (one row a line, a header, comments kept) with a typed column per field, its settings file and its check command; each row painted square by square with its animations, moving in a preview, when the project has paintings | `creature-editor-<version>.jar` |
| Tile | The tiles of a project painted square by square: looks, movement, borders where two grounds meet, new tiles and their places | `tile-editor-<version>.jar` |

## Run

Java 21 or newer. From the project folder (PowerShell, `JAVA_HOME` set):

```powershell
.\gradlew.bat :editors:worldMap
.\gradlew.bat :editors:ui
.\gradlew.bat :editors:tileMaps
.\gradlew.bat :editors:creatures
.\gradlew.bat :editors:tiles
```

`:editors:balance` opens the creature designer too, on its table of all species.

Or build the jars once (`:editors:assemble`, or `paletteJar`, `settingsJar`, `tilemapJar`, `creatureJar`, `tileJar` alone) and use
them anywhere:

```powershell
.\gradlew.bat :editors:assemble
& "$env:JAVA_HOME\bin\java" -jar editors\build\libs\palette-editor-1.0.0.jar editors\configs\world-map.properties
& "$env:JAVA_HOME\bin\java" -jar editors\build\libs\settings-editor-1.0.0.jar editors\configs\ui-style.properties
& "$env:JAVA_HOME\bin\java" -jar editors\build\libs\tilemap-editor-1.0.0.jar editors\configs\tile-maps.properties
& "$env:JAVA_HOME\bin\java" -jar editors\build\libs\creature-editor-1.0.0.jar editors\configs\creature-designer.properties
```

Without a config argument the editor asks for one. The creature editor takes the title of the tab to open after it. Headless, for scripts:

```powershell
& "$env:JAVA_HOME\bin\java" -jar editors\build\libs\palette-editor-1.0.0.jar editors\configs\world-map.properties --check
```

`--stats` prints the pixels of each legend colour and the colours outside the legend; `--check` also runs the
project's check and returns its exit code. The settings editor has `--list` (group, key, type, value of each setting)
and `--set key=value ...` (checks every value, saves only if all fit, exit code 1 otherwise). The creature editor has
`--check` (every wrong cell; exit code 1 if any), `--set <row key> <column>=<value> ...` and `--settings --list` /
`--settings --set key=value ...` for its settings file. The tile map editor has `--check [map ...]` (unknown tile ids,
rows or cells of the wrong size; exit code 1 if any; no name: the config's `maps`), `--stats [map ...]` (the tiles each
layer uses) and `--png <map> <out.png> [pixels a cell]` (the map as a picture).

## Config files

UTF-8 `.properties`. Paths are relative to the config's folder. Placeholders in values: `{java}` (the Java running
the editor), `{config}` (the config's folder), `{newest:<glob>}` (the newest file matching a glob, for example
`{newest:../../MyGame-*.jar}`), `{script:<path>}` (a script with the platform's own extension when there is one:
`{script:../../gradlew}` is `gradlew.bat` on Windows), `{cp:<path>|<path>}` (files and folders joined as a Java
class path), and the names an editor gives.

**Play** (every editor, 5.4.8): with `play.command` in its config, an editor shows a Play button that saves what is
being edited, then runs that command in `play.folder` (relative to the config; the config's folder if none): the
project's own program on the saved file, for example its game in a debug mode that follows the file while it runs.
The program keeps running beside the editor, its output in `<config name>-play.log` of the system's temporary folder;
the status line says when it ends. One at a time: Play says so while it runs. Names: `{file}` the saved file, `{name}`
its file name. A program started with no `JAVA_HOME` set gets the editor's own Java as `JAVA_HOME` (a Gradle script
needs one). A new tile map is saved with Save as first.

```properties
play.command = "{script:../../gradlew}" run -Dmygame.level={file}
play.folder = ../..
```

**Help** (every editor, 5.4.10): F1 or the Help button shows a help pane in the window (the palette editor: a Help tab
beside Legend and Check). It opens at an editor's first start; once closed it stays closed for that config (the user's
Java preferences) until F1 brings it back. Its first part, how to use the editor, ships with the editor
(`src/main/resources/editors/common/help/`). Then the project's own part, from the config's `help` key: a text file
(relative to the config) saying what the project expects of the file, in a small Markdown: `#` and `##` headings, `- `
list items (a line indented under one goes on with it), blank lines between paragraphs, `**bold**`, `` `code` ``. The
creature editor adds its table's columns (type and `help.<column>`, also the headers' tooltips), the tile map editor its layers,
empty tile and solid tiles.

```properties
help = help/level-mask.md
```

### Palette

| Key | Meaning |
|---|---|
| `title` | Window title |
| `file` | The picture |
| `color.1`, `color.2`, ... | `RRGGBB Name`: a legend colour and what it means; keys 1-9 and 0 pick the first ten |
| `check.command` | Optional: a command run on a temporary copy of the picture (unsaved changes included). Placeholders: `{picture}` the copy, `{tmp}` its folder, `{out}` an empty folder, `{name}` the file name without extension |
| `check.preview` | Optional: a picture the check makes, shown next to its report |
| `check.warning` | Optional: text that marks a warning line in the report (default `WARNING`) |

Example for another project:

```properties
title = My game: level mask
file = level/mask.png
color.1 = 222222 Solid
color.2 = 00AA00 Grass
check.command = "{java}" -cp "{newest:build/mygame-*.jar}" mygame.CheckMask "{picture}"
```

Tools: pencil, brush (round, any size), line, filled rectangle, flood fill, picker (also the right button). Wheel:
zoom around the pointer; middle button or Space + drag: move; Ctrl+Z / Ctrl+Y: undo and redo; "Unknown colours"
darkens every legend colour so pixels outside the legend stand out.

### Settings

The config gives `title` and `file` (the settings file). The settings file is a plain `.properties` file that the
project reads; comment lines describe each setting to the editor:

```properties
# @group Colours
# Gold: titles, highlights
# @type colour
color.gold = FFD250
```

| Line | Meaning |
|---|---|
| `# @group Name` | A tab, for this setting and the next ones; the plain comment lines right under it are the tab's note |
| `# @type ...` | `colour` (RRGGBB), `colour+alpha` (RRGGBBAA, with an opacity slider), `int 1..9`, `number 0..1`, `choice a b c`, `flags a b c` (ticks joined by `\|`, none ticked writes `never`; while `always` is ticked the others are grey), `bool`, `text` (the default) |
| `# @word hut at a camp hut` | Anywhere: how the form writes a word of the `flags`, `never` included; without it, the word itself |
| `# text` | The last plain comment above a setting is its description in the form |

Saving changes only the values: comments, blank lines, order and line endings stay. A value that does not fit its
type is marked in red and nothing is saved until it is fixed. Find filters the settings by key or description, greys
the tabs without one and names the others; Revert reads the file again.

### Table (creature editor)

The creature editor opens any table: these keys alone give the window its table, settings and check tabs. With the keys of
"Creature" below it has the Painting tab too, on the same rows, saved together.

| Key | Meaning |
|---|---|
| `title` | Window title |
| `file` | The table: a header line naming the columns, then one row a line; comment and blank lines anywhere |
| `separator` | Between cells (default `,`); no quoting, so a cell cannot hold it |
| `comment` | What starts a comment line (default `#`) |
| `key` | The column that names a row (default the first): unique, what `ref` cells point at |
| `required` | Columns that cannot be empty, separated by spaces (the key always is) |
| `column.<name>` | `text` (the default), `int a..b`, `number a..b`, `choice a b c`, `bool`, `colour` (RRGGBB), `list <sep> a b c` (some of the words joined by sep), `range a..b` (min-max), `ref` (another row's key) |
| `help.<name>` | Shown with the column's type in the cells' tooltips |
| `table.title` | The table's tab name (default the file name) |
| `settings` | Optional: a settings file (the settings editor's format) shown in a tab of its own and saved with the table |
| `settings.title` | That tab's name |
| `check.command` | Optional: a command run on a temporary copy of the table as it is. Placeholders: `{file}` the copy, `{tmp}` its folder, `{name}` the file name without extension, `{settings}` the settings file |
| `check.warning` | Optional: text that marks a warning line in the report (default `WARNING`) |

Sort by clicking a column's header (the file keeps its order), Find shows the rows with a text in a cell, Duplicate
row makes a copy under the selected row (its key followed by `_copy`), Delete row removes it. Wrong cells are red, rows
changed and not saved pale yellow; nothing is saved while a cell is wrong. Saving rewrites only the rows that changed:
comments, blank lines, untouched rows and line endings stay as they were.
With paintings, two clicks on a row's key open its painting; a row renamed keeps its painting, a row deleted loses it at the next save.

### Tile map

| Key | Meaning |
|---|---|
| `title` | Window title |
| `folder` | The maps' folder (names are relative to it) |
| `maps` | Map names listed in the window's list, separated by spaces |
| `file` | The map opened first (default the first of `maps`) |
| `cell.separator` | Between cells: `space` (default, any run of spaces when reading), `tab`, or a text such as `,` |
| `layer.separator` | Between a cell's layers (default `:`); the layer count is the first cell's |
| `layers` | The layers' names, separated by spaces |
| `tiles.folder` | The tile pictures' folder |
| `tiles.painted` | Optional: the tile painter's folder of painted tiles; a painting shows in place of the picture (its first look) |
| `tiles.made` | Optional: the tile painter's file; the tiles made there are listed after those of the config, solid or not as it says |
| `tile.<id>` | `<picture> <name>`: a tile id, its picture and name; ids not listed are drawn magenta and reported |
| `empty` | The id drawn as nothing above the first layer (default `0`) |
| `solid` | Ids that block walkers, separated by spaces: the Solid view tints their cells red |
| `new.fill` | The first layer's id in a new map or new cells of a resized one |

Left button: the tool (pencil P, rectangle R, fill F, picker I) on the chosen layer with the chosen tile; right button
picks; wheel: zoom around the pointer; middle button: move; Ctrl+Z / Ctrl+Y: undo and redo. "This layer only" draws
the chosen layer alone. New and Resize ask for the size (Resize keeps the top left corner). Saving writes the format
read, with the file's own line endings.
The tile painter's files are read again when the window comes back to the front.

### Creature

| Key | Meaning |
|---|---|
| `title` | Window title |
| `table.config` | Optional: another config that holds the keys of "Table" (without it they are in this one) |
| `painted` | The folder of the paintings; without it there is no Painting tab and none of the keys below |
| `squares`, `squares.column` | Squares a side for a creature of size 1, and the column with the size |
| `tile` | Dots a side of a ground tile in the preview |
| `feet` | Where the feet are, as a share of the height from the top: the yellow line |
| `name.column`, `group.column` | What the list writes: the name, and in brackets the group |
| `strip.1`, `strip.2`, ... | `walk 7 Walk`: an animation, its usual frames a second, its title. The first one shows in place of an empty one |
| `once` | The animations that play one time, not round and round |
| `option.1`, `option.2`, ... | `hop true A small hop at each step`: a tick saved with each painting; `stride 0 Way of a round`: a number |
| `steps` | Optional: `walk:stride run:stride.run`: the animations of steps, each with the option (a number) for the way of a round, in sizes. Gives the Feet tab: marks on the feet, picture by picture, set that number |
| `looks.command` | Optional: the project draws its unpainted creatures. Placeholders: `{table}` a copy of the table as it is in the editor, `{out}` the folder to fill; the creatures wanted come after it (none: all) |
| `views` | The names of the sizes on screen, from the project's sheets (`view.<name>`) |
| `ground.1`, ... | `grass.png Grass`: what the preview stands on |
| `palette`, `palette.columns` | Colours at hand (RRGGBB), and the columns holding the creature's own |
| `order` | Optional: `Weaker \| Stronger \| why`: two buttons that move the row, for a table whose order means something |
| `new.empty` | The columns a new creature does not copy from the one open |

A painting is two files: `<key>.png`, its square frames side by side, and `<key>.properties`: `walk = 2 4 8` says the walk is 4
frames from frame 2, 8 a second; then the options. `marks.walk = 1 0.40 0.95, 2 0.70 0.95 | 1 0.30 0.95` holds the marks on the feet, a part a frame
between bars: the foot's number, how far across and how far down the picture. The sheets of `looks.command` are the same, in `{out}`, with `view.<name>` sizes and an
`info` line for the Numbers tab.

### Tile

| Key | Meaning |
|---|---|
| `title` | Window title |
| `file` | The tiles' file: heights, new tiles, shares of the zones (below); its comments stay |
| `drawn` | The folder of the pictures the project draws itself: `<name>.png`, one still picture, or a sheet with its `<name>.properties` like a painting |
| `painted`, `edges`, `shores` | The folders of the paintings: the tiles, their borders, their shores |
| `squares` | The most squares a side of a tile, and the squares a tile of the borders |
| `dots` | Dots a side of a tile on the project's screen: the preview shows those |
| `tile.1`, `tile.2`, ... | `sand ground Sand`: a tile of the project: its name in the files, its kind (`ground`, `decor`, `solid`, `liquid`), its title |
| `new.first` | The first number a new tile may take |
| `maps` | Optional: the folder of the text tile maps; a tile made here that one of them holds cannot be deleted |
| `foam.1`, ... | `water CFE4F7`: the colour of the foam made along a liquid |
| `zones` | The names of the zones, separated by a vertical line |
| `beside` | The grounds shown beside the tile open: the first two that are not the tile itself |

A painting is `<name>.png`, its square frames side by side, and `<name>.properties`: `look1 = 0 4 3` says the first look is 4 frames
from frame 0, 3 a second; `share.look2 = 20` that the second look shows in 20% of the places.

**Borders.** A border is one picture of 4 x 4 tiles; `#` is the tile itself, `.` the ground beside, and the picture goes round (its right
side touches its left side, its bottom its top):

```
..#.
###.
.###
.#..
```

Its 16 corners are the 16 ways four tiles can meet, each once. The project draws, at each place where four tiles meet, the lowest
ground whole, then each higher one through the corner that fits, from the middle of a tile to the middle of the next. See-through squares
are the ground beside; `FF00FF`, `C000C0` and `FF80FF` show the tile's own picture as it is, darker and lighter. `<name>` is the border
over any ground, `<name>+<other>` over that one only. A shore is the same picture, laid on the lower ground under the borders.

**The tiles' file.** `height.sand = 110`: the higher ground spreads over the lower. `new.clover = 41 087D34 ground`: a tile made here, its
number, its colour on the maps, its kind. `zone.1.clover = 12`: the percent of zone 1 it takes.

## Rules

- No class of a game in `src/main/java`: `checkEditors` fails the build otherwise.
- Each editor builds one jar with only its own packages and `editors.common`, and those it shares with others (`build.gradle`): the settings
  form in the creature editor, the tile painter's files in the tile map editor.
