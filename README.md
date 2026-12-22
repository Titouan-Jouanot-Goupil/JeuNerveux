# JeuNerveux

A top-down action game inspired by Wild Tamer: you play a shaman who tames the creatures you defeat, grows an
army and heroes, and crosses a huge island of 10 zones (152 species: 93 regular, 30 rare elites, 18 mini bosses,
10 zone bosses and a legend) up to the Ember Dragon. Zone bosses open the road to the next zone, and mini bosses guard side
gates between neighbouring zones. Defeated bosses always join your army and come back 5 minutes later; 3 defeats
unlock their hero. Kills give gold, spent at four flocks of merchant birds hidden in the zones; they migrate
with the seasons (48 minutes each) and sell potions, bells, incense, travel gear, and each zone's armor and staff
(20 levels each at a camp hut).
Heroes are chosen at camp huts, at the start and at every waystone opened.
Wind Feathers let the party fly over the sea, where a clockwise wind carries it to the islets and the Ashborn
Phoenix, a legend stronger than the dragon, flies from islet to islet.
Up to five rival bot shamans (one per personality, chosen with the save) share each Adventure save and play by the same rules: hunting, taming, leveling and beating bosses.
Each has a personality chosen with the save (Kind, Traitor, Honorable, Vengeful, Mercenary): talk to them with T to ally, hire or challenge; your army fights them only when you order it (R). News lines and map markers follow their race; the leaderboard (L) opens at a camp hut.
21 achievements (rivals, progress, feats) are earned once for every save: Achievements on the title screen and in the pause menu.
Two modes: **Adventure** (streamed open world with a fog of war, zone bosses, waystones, final dragon, 6 save slots
with permanent upgrades between runs) and **Endless Survival** (a fresh start every run, scaling waves, high score).

## Technologies

| Category | Technology |
|---|---|
| Language | Java 21 |
| Graphics / input / sound | libGDX 1.14.2 (LWJGL3, OpenGL), module `desktop-gdx`: the game on Windows, Linux and macOS; font Press Start 2P (SIL OFL); no Swing or AWT in the game since 5.4.0 |
| Sprites | Pixel art drawn by code with Java AWT at build time only (module `art`), baked into the game's sprite atlas |
| Editors | Java 21 + Swing, module `editors` (no game code: reusable in other projects) |
| Build | Gradle 9 (wrapper included) |
| JDK | Any JDK 21 or newer (tested: IntelliJ JBR 21, Temurin 24) |

## How to run

### Dev

A JDK 21 or newer is required. In IntelliJ: open the project, pick a JDK 21+ as Project SDK and Gradle JVM, then run the Gradle task `desktop-gdx > application > run`. From a terminal (Windows, PowerShell), for example with IntelliJ's JBR:

```powershell
$env:JAVA_HOME = "C:\Program Files\JetBrains\IntelliJ IDEA 2025.3\jbr"
```

```powershell
.\gradlew.bat run
```

The game runs on libGDX (the first build downloads it). The first Adventure builds the world from `maps/world.png`
(a few seconds, then cached); closing the window keeps the run.

The editors live on their own (`editors/`, reusable in other projects with their own configs, see
[editors/README.md](editors/README.md)). The world map (`world.png`), painted with its colour legend and checked by the
game's own world builder; the UI (`ui.properties`: menu colours, text sizes, what shows when), seen live by a game
started with `gradlew run`; the balance (the species of `creatures.csv` and the spawn numbers of `balance.properties`);
the classic tile maps (the title screen's scenery and the Endless arena):

```powershell
.\gradlew.bat :editors:worldMap
```

```powershell
.\gradlew.bat :editors:ui
```

```powershell
.\gradlew.bat :editors:balance
```

```powershell
.\gradlew.bat :editors:tileMaps
```

### Prod

In a new terminal, set `JAVA_HOME` first, as in Dev.

The game as one runnable jar for Windows, Linux and macOS (about 20 MB, Java 21 or newer), built at the root of the
repository and not kept in git:

```powershell
.\gradlew.bat gameJar
```

```powershell
& "$env:JAVA_HOME\bin\java" -jar JeuNerveux-5.4.25.jar
```

### Test

The rules of the game (saves, species, fights, cycles, menus, growth, gates) and the editors have tests of their own, about 10 seconds:

```powershell
.\gradlew.bat check
```

GitHub runs them and builds the jar on each push (`.github/workflows/checks.yml`). The balance simulator, the scripted autopilot and its road-travel mode are further checks (see README-LARGE.md).
The game's rules are their own module, `core/`, built without Swing for the port to phones (every build compiles it
first; this compiles it alone). The game (`desktop-gdx`) is also built without them, and `gameJar` fails on a jar whose
classes use Swing, AWT, ImageIO or Java Sound.

```powershell
.\gradlew.bat checkCore
```

The editors must stay free of the game's classes (part of every editors build):

```powershell
.\gradlew.bat :editors:checkEditors
```

Full documentation: [README-LARGE.md](README-LARGE.md). Development log: [MILESTONES.md](MILESTONES.md).
How the shaman, the army and the heroes get stronger: [MECHANICS.md](MECHANICS.md). Keys can be remapped in
**Controls** (title screen or pause menu); P or Esc pauses.
Custom world from an image AI: [GEMINI_MAP_PROMPT.md](GEMINI_MAP_PROMPT.md).
