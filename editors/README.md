# Editors

Editors for game files that live on their own: plain Java 21 and Swing, no game code inside. A project describes what
it edits in a small `.properties` config file, so any project can use them. JeuNerveux's configs are in `configs/`.

| Editor | Edits | Jar |
|---|---|---|
| Palette | A PNG whose colours mean things (a world map, a level mask), with a legend, checked by the project's own command | `palette-editor-<version>.jar` |

## Run

Java 21 or newer. From the project folder (PowerShell, `JAVA_HOME` set):

```powershell
.\gradlew.bat :editors:worldMap
```

Or build the jar once and use it anywhere:

```powershell
.\gradlew.bat :editors:paletteJar
& "$env:JAVA_HOME\bin\java" -jar editors\build\libs\palette-editor-1.0.0.jar editors\configs\world-map.properties
```

Without a config argument the editor asks for one. Headless, for scripts:

```powershell
& "$env:JAVA_HOME\bin\java" -jar editors\build\libs\palette-editor-1.0.0.jar editors\configs\world-map.properties --check
```

`--stats` prints the pixels of each legend colour and the colours outside the legend; `--check` also runs the
project's check and returns its exit code.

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

## Rules

- No class of a game in `src/main/java`: `checkEditors` fails the build otherwise.
- Each editor builds one jar with only its own package and `editors.common`.
