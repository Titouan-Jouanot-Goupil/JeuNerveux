# Editors

Editors for game files that live on their own: plain Java 21 and Swing, no game code inside. A project describes what
it edits in a small `.properties` config file, so any project can use them. JeuNerveux's configs are in `configs/`.

| Editor | Edits | Jar |
|---|---|---|
| Palette | A PNG whose colours mean things (a world map, a level mask), with a legend, checked by the project's own command | `palette-editor-<version>.jar` |
| Settings | A `.properties` file whose comments describe its settings (colours, numbers, choices, ticks), as a form with a tab per group | `settings-editor-<version>.jar` |

## Run

Java 21 or newer. From the project folder (PowerShell, `JAVA_HOME` set):

```powershell
.\gradlew.bat :editors:worldMap
.\gradlew.bat :editors:ui
```

Or build the jars once (`:editors:assemble`, or `paletteJar`, `settingsJar` alone) and use them anywhere:

```powershell
.\gradlew.bat :editors:assemble
& "$env:JAVA_HOME\bin\java" -jar editors\build\libs\palette-editor-1.0.0.jar editors\configs\world-map.properties
& "$env:JAVA_HOME\bin\java" -jar editors\build\libs\settings-editor-1.0.0.jar editors\configs\ui-style.properties
```

Without a config argument the editor asks for one. Headless, for scripts:

```powershell
& "$env:JAVA_HOME\bin\java" -jar editors\build\libs\palette-editor-1.0.0.jar editors\configs\world-map.properties --check
```

`--stats` prints the pixels of each legend colour and the colours outside the legend; `--check` also runs the
project's check and returns its exit code. The settings editor has `--list` (group, key, type, value of each setting)
and `--set key=value ...` (checks every value, saves only if all fit, exit code 1 otherwise).

## Config files

UTF-8 `.properties`. Paths are relative to the config's folder. Placeholders in values: `{java}` (the Java running
the editor), `{config}` (the config's folder), `{newest:<glob>}` (the newest file matching a glob, for example
`{newest:../../MyGame-*.jar}`), and the names an editor gives.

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
| `# @type ...` | `colour` (RRGGBB), `colour+alpha` (RRGGBBAA, with an opacity slider), `int 1..9`, `number 0..1`, `choice a b c`, `flags a b c` (ticks joined by `\|`, none ticked writes `never`), `bool`, `text` (the default) |
| `# text` | The last plain comment above a setting is its description in the form |

Saving changes only the values: comments, blank lines, order and line endings stay. A value that does not fit its
type is marked in red and nothing is saved until it is fixed. Find filters the settings by key or description; Revert
reads the file again.

## Rules

- No class of a game in `src/main/java`: `checkEditors` fails the build otherwise.
- Each editor builds one jar with only its own package and `editors.common`.
