# The Dark Cult's Hope

A top-down action game inspired by Wild Tamer: you play a shaman who tames the creatures you defeat, grows an army and heroes,
and crosses a huge island of 10 zones up to the Ember Dragon.

It is JeuNerveux becoming an RPG, step by step ([PLAN-RPG.md](PLAN-RPG.md)). The finished JeuNerveux stays on the branch `Incremental`; both games can be
played on the same computer, each with its own saves.

- **Two classes:** a Warrior leads creatures that fight close, a Hunter trains those that shoot. Each fights in its own way.
- **153 species** on a ladder: to beat one, bring an army of the one just below it. 30 rare elites, 19 mini bosses, 10 zone bosses
  and a legend, the Ashborn Phoenix. Bosses always join you when beaten and come back 5 minutes later, the
  phoenix after 3 seconds.
- **Two modes:** Adventure (open world with fog of war, bosses that keep the keys of the gates, camp huts with permanent upgrades, 6 saves) and Endless
  Survival (waves in an arena, high score).
- **Up to five rival shamans** share each Adventure and play by your rules, each with its own personality: ally, hire or fight them.
- **A village** at the start, with its gravel roads, its fence, its guards and a camp where your army rests: an Elder, a Trainer who lends an army to try a class, a Smith, and people who remember you.
- **Quests and a journal**: friends to bring, a riddle to solve before the rivals, a lost rabbit, and a stranger whose offer has a price.
- **Merchant birds** move with the seasons and sell armor, staffs and the feathers that let you fly over the sea.

## Technologies

| Category | Technology |
|---|---|
| Language | Java 21 |
| Graphics, input, sound | libGDX 1.14.2 (LWJGL3, OpenGL), module `desktop-gdx`: Windows, Linux and macOS; `android`: Android 8 and newer |
| Sprites | Pixel art drawn by code at build time (module `art`), baked into an atlas |
| Editors | Java 21 and Swing (module `editors`, reusable in other projects) |
| Build | Gradle 9 (wrapper included) |
| JDK | Any JDK 21 or newer (tested: IntelliJ JBR 21, Temurin 24) |

## Minimum computer

| Part | Minimum |
|---|---|
| System | 64-bit Windows 10, Linux or macOS, with Java 21 |
| Processor | Two cores at about 2 GHz |
| Graphics | Any chip with OpenGL 2.0, built into the processor or not, with its driver |
| Memory | 2 GB; the game takes about 350 MB |
| Disk | 50 MB, and Java |

On a slow computer: **Graphics** (title screen or pause menu), then **Slow computer**. How it was estimated:
[README-LARGE.md](README-LARGE.md), "Slow computers".

## How to run

### Dev

In IntelliJ: open the project, pick a JDK 21+ as Project SDK and Gradle JVM, then run the Gradle task
`desktop-gdx > application > run`. From a terminal (Windows, PowerShell), for example with IntelliJ's JBR:

```powershell
$env:JAVA_HOME = "C:\Program Files\JetBrains\IntelliJ IDEA 2025.3\jbr"
```

```powershell
.\gradlew.bat run
```

The first build downloads libGDX; the first Adventure builds the world (a few seconds, then cached).

### Prod

In a new terminal, set `JAVA_HOME` first, as in Dev. One runnable jar (about 25 MB, Java 21 or newer), built at the root:

```powershell
.\gradlew.bat gameJar
```

```powershell
& "$env:JAVA_HOME\bin\java" -jar TheDarkCultsHope-6.16.1.jar
```

Or as a program for Windows that needs no Java: `build/exe/TheDarkCultsHope/TheDarkCultsHope.exe`, and `TheDarkCultsHope-<version>-windows.zip` at the root (about 29 MB; `-windows-french.zip` when built with `-Pfirst=french`), to unpack before playing:

```powershell
.\gradlew.bat gameExe
```

Or as an installer, one file to give to players, `TheDarkCultsHope-<version>-setup.exe` at the root. It needs WiX 3 ([README-LARGE.md](README-LARGE.md), "Prod"):

```powershell
.\gradlew.bat gameInstaller
```

### Android phone

Builds `TheDarkCultsHope-6.16.1.apk` at the root; open it on the phone to install it. It needs Google's Android tools and a full JDK 21:
[README-LARGE.md](README-LARGE.md), "Android".

```powershell
.\gradlew.bat -p android apk
```

### Test

The rules, the editors and the limits of the code's quality, about 30 seconds; GitHub runs them on each push:

```powershell
.\gradlew.bat check
```

### Editors

The island, the menus' look, the classic maps, the creatures (paintings, species and spawn numbers) and the tiles ([editors/README.md](editors/README.md)):

```powershell
.\gradlew.bat :editors:worldMap
```

```powershell
.\gradlew.bat :editors:ui
```

```powershell
.\gradlew.bat :editors:tileMaps
```

```powershell
.\gradlew.bat :editors:creatures
```

```powershell
.\gradlew.bat :editors:tiles
```

## Controls

Keys can be changed in **Controls** (title screen or pause menu).

| Key | Action |
|---|---|
| Z Q S D, W A S D or arrows | Move (the shaman and his army attack on their own) |
| Space | Dash |
| 1, 2, 3 | Rally, War Cry, Spirit Bolt |
| 4, 5, 6 | Healing Draught, Taming Bell, Calming Incense |
| E or F, T | Trade with merchants, talk to a rival or to the village |
| H, C, U, L | Heroes, class, camp upgrades (at a camp hut), rivals' leaderboard (anywhere) |
| B, J, M | Bestiary, journal of your quests, map (mouse wheel to zoom) |
| V | Follow the next of your quests |
| R, G, K | Your army attacks or ignores: the rivals, the wild, the village |
| Esc or P, N, F11 | Pause, music, fullscreen |

On a phone: a finger slides on the left to walk; the dash, the abilities, the power and the items are on the right; the rest is behind **Menu**.

## Documentation

[README-LARGE.md](README-LARGE.md): everything in detail. [MECHANICS.md](MECHANICS.md): every number of the rules.
[MILESTONES.md](MILESTONES.md): the development log. [PLAN-RPG.md](PLAN-RPG.md): what comes next. [AGENTS.md](AGENTS.md): the rules for an AI working on the project.
