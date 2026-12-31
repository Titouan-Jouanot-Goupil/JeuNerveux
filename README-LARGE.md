# The Dark Cult's Hope - full documentation

What the game does, how it is built, run, tested and edited, as it is today. Every number of the rules is in
[MECHANICS.md](MECHANICS.md); how each part came to be, version by version, in [MILESTONES.md](MILESTONES.md).

**Contents:** [Description](#description) - [Technologies](#technologies) - [Running](#running) - [Controls](#controls) -
[Game systems](#game-systems) - [The world](#the-world) - [Architecture](#architecture) - [Save files](#save-files) -
[Debug mode](#debug-mode) - [Editors](#editors) - [Dev tools](#dev-tools) - [Testing](#testing) -
[Troubleshooting](#troubleshooting) - [Other documents](#other-documents)

## Description

The Dark Cult's Hope is a top-down action game inspired by Wild Tamer. You play a shaman: every wild creature your team defeats may join
your army. The species form a ladder, each one stronger than the one before (x1.6 a species in the first zone, up to x3.9 in the
last): to beat a species you need an army of the one just below it, so you climb the ladder one capture at a time. Levels give
the shaman health and a bigger army (never a stronger one), species you hunt often give you **heroes**, and the **Spirit
Essence** you collect buys permanent upgrades. Your **class**, Warrior or Hunter, decides which species you want beside you and how they fight.

It is the RPG that JeuNerveux 5.31 becomes, step by step ([PLAN-RPG.md](PLAN-RPG.md)); JeuNerveux itself is kept on the branch `Incremental`. The two
games live side by side: each has its own folder, and neither reads the other's saves.

Two independent modes:
- **Adventure**: a huge island of 10 zones (Whisper Meadow, Thornwood Forest, Mirefen Swamp, Sunscorch Dunes, Redrock Canyon,
  Howling Peaks, Frostveil Tundra, Glimmer Grotto, Ashen Wastes, Dragon's Maw), about 2 minutes of running each along the road.
  Each zone's boss guards the gate to the next one. Beating the Ember Dragon wins the cycle; a harder one starts when that run
  ends. Six saves, each with its own camp, heroes, bosses, waystones, rivals and run in progress.
- **Endless Survival**: an arena with waves of hunting creatures that climb the ladder, a boss every 10 waves. Always a fresh
  start: only the best score and wave are kept.

## Technologies

| Category | Technology |
|---|---|
| Language | Java 21 (records, switch expressions) |
| Graphics, input, sound | libGDX 1.14.2 (OpenGL; LWJGL3 on computers, its Android part on phones), module `gdx`; pixel font Press Start 2P (FreeType) |
| Sprites | Pixel art drawn by code with Java AWT at build time only (module `art`), or painted by hand, baked into an atlas of 27 pages of 1024 x 1024 |
| Music | 23 chiptunes written as text (`src/main/resources/music`), played by `com.example.app.music` |
| Storage | DEFLATE-compressed world regions and explored maps, Java `Properties` save slots |
| Editors | Java 21 and Swing, module `editors`, with no game class |
| Build | Gradle 9.0.0 (wrapper); modules `core`, `art`, `gdx`, `desktop-gdx`, `editors`; `android` is a build of its own (Android Gradle plugin 8.13.2) |
| JDK | Any JDK 21 or newer (compiled with `--release 21`); tested with IntelliJ JBR 21 and Temurin 24 |

libGDX (with LWJGL3 and FreeType) is the only library. The rules, menus, world building and save files are plain JDK, and the
shipped game holds no Swing or AWT.

## Running

### Prerequisites

A JDK 21 or newer. In IntelliJ, use the same JDK as Project SDK (File > Project Structure) and Gradle JVM (Settings > Build
Tools > Gradle), reload the Gradle project, then run `desktop-gdx > application > run` from the Gradle tool window. From a
terminal (Windows, PowerShell):

```powershell
$env:JAVA_HOME = "C:\Program Files\JetBrains\IntelliJ IDEA 2025.3\jbr"
```

The first Gradle command downloads Gradle 9.0.0 (about 130 MB), the first build libGDX.

### Dev

```powershell
.\gradlew.bat run
```

The first Adventure shows "Building the world": the island is built from `maps/world.png` in a few seconds and cached in
`<user home>/.myapp/theDarkCultsHope/worlds/world/` (built again only when the picture or the builder changes).

### Prod

In a new terminal, set `JAVA_HOME` first, as in Dev. The game as one runnable jar for Windows, Linux and macOS (libGDX and its
natives inside, about 25 MB), built at the root of the repository and not kept in git:

```powershell
.\gradlew.bat gameJar
```

```powershell
& "$env:JAVA_HOME\bin\java" -jar TheDarkCultsHope-6.16.1.jar
```

The same jar as a program with its own Java, for players who have none:

```powershell
.\gradlew.bat gameExe
```

It makes the folder `build/exe/TheDarkCultsHope` (about 70 MB) with `TheDarkCultsHope.exe`, `app` (the jar) and `runtime` (Java), and the same folder zipped at the root,
`TheDarkCultsHope-<version>-windows.zip` (about 28 MB, not kept in git). The .exe needs the two others beside it: started from inside the zip, it stops with "Error opening ... TheDarkCultsHope.cfg".
Building again replaces both. The saves are the usual ones, in the user's home.

- The packing tool, `jpackage`, comes with a full JDK 21 and not with IntelliJ's own Java. `gameExe` looks at the Java that runs Gradle, at `JAVA_HOME`, then in `.jdks` in
  the user's home, where IntelliJ puts the JDKs it downloads. `JAVA_HOME` can stay as it is.
- It is light: of the jar's libraries only those of the system it is built on, and of Java only the two modules the game uses (`java.base`, `jdk.unsupported`). A new library that needs another one has to be added to
  `--add-modules` in `desktop-gdx/build.gradle`: the program would stop with "ClassNotFoundException" or "NoClassDefFoundError".
- The game takes along the files of the folder it is built in: a `tuning.csv` or a changed `ui.properties` goes to the players too.
- It builds for the system it runs on: an .exe only on Windows. The .exe is not signed, so Windows may warn about an unknown publisher on another computer.

For players, the same as an installer: one file, nothing to unpack, `TheDarkCultsHope-<version>-setup.exe` at the root (about 30 MB, a minute to build with the rest):

```powershell
.\gradlew.bat gameInstaller
```

In French the first time it is opened, `TheDarkCultsHope-<version>-setup-french.exe`; the player can still change it on the title screen, and a language already chosen on that computer stays:

```powershell
.\gradlew.bat gameInstaller -Pfirst=french
```

- It installs for the player alone, in `AppData\Local\TheDarkCultsHope` or a folder they choose, so Windows asks for no administrator; a shortcut on the desktop and one in the Start menu. It is
  removed like any program. The saves are elsewhere, in the player's home: neither a new version nor the removal touches them.
- A newer version takes the place of the older one: raise the version before you give it away, and never change the number after `--win-upgrade-uuid`.
- It is not signed either.
- jpackage makes it with WiX 3, a free tool: unpack `wix314-binaries.zip` of [its releases](https://github.com/wixtoolset/wix3/releases) into `WiX\3.14.1` in the user's home, where the command
  looks for it (also in the `PATH` and among the installed programs). JDK 21 does not know WiX 4 and later.

### Recording the game with Outplayed

Outplayed (Overwolf) starts by itself only for the games on Overwolf's own list. This one is not on it, and Overwolf leaves alone a Java program it cannot name. Its **Screen recorder** records any game:

1. Start the game and press **F11**: fullscreen, so that the desktop is not in the picture.
2. Press **Ctrl+F4**, Outplayed's key to start and stop a recording (its default; Outplayed, Settings, Hotkeys), or use "Screen recorder" in its window.
3. Press it again to stop. The video is in Outplayed with the others.

It records the whole screen and its sound, notifications too. Ctrl+F4 does nothing in the game; Outplayed's Ctrl+F11 and Ctrl+L, for games it knows,
would also do what F11 and L do here. If the picture stays black in fullscreen, record in a window. Not tried yet with a real recording.

### Android

The game as an app for Android 8 and newer, about 13 MB, for phones with an ARM processor (nearly all) and for virtual phones. It asks for no permission and never goes online.

**Needed once on the computer:** Google's Android tools (here in `C:\Users\Pc\Android\Sdk`: platform 36, build tools 36, platform tools), and a full JDK 21 such as Temurin.
The build finds both by itself: the tools in `Android/Sdk` of your folder (or `AppData/Local/Android/Sdk`), written then in `android/local.properties` (not in git), where you name any other
folder as `sdk.dir=...`; the JDK among those installed, when Gradle runs on IntelliJ's own Java, which lacks `jlink`.

```powershell
.\gradlew.bat -p android apk
```

**On the phone:** send it `TheDarkCultsHope-<version>.apk`, open it there and allow the installation from that app when Android asks. A newer version installs over
the older one and keeps the saves, as long as both were built on the same computer: the key that signs them is `%USERPROFILE%\.android\debug.keystore`. Keep that file; another key means uninstalling
first, which deletes the saves. The Play Store would want a key of its own.

- **Fingers:** a stick appears under the finger on the left side, and the shaman goes exactly where it leans, always at the same pace; the dash, the abilities, the power and the items are on the right; Talk, Trade and Camp come on the
  left when they can be used; everything else is behind **Menu**. Two fingers enlarge any menu, then one slides it. The phone's Back closes what is open.
  `handler.TouchPad` gives each finger to the stick, to a button or to the picture; `screen.TouchControls` says which buttons there are.
- **The picture** is the computer's, 768 x 576, in the middle; the controls stand in the black at its sides, and it shrinks a little on a wide tablet to leave them room.
- **Saves** are inside the app (`files/.myapp/theDarkCultsHope`), the same files as on a computer. The game pauses and saves each time the app leaves the screen, since Android may stop it there.
- **When it closes by itself:** an error while playing shows a page with its name and place in the code; any other end is told on the title at the next start (`gdx.LastEnd`, `debug.CrashFile`).
- **What an older Android lacks:** `PhoneTest` refuses the Java calls known to be missing; on the finished app `tools/AndroidCalls.java` compares every call with Android's own list:

```powershell
& "$env:JAVA_HOME\bin\java" tools/AndroidCalls.java C:/Users/Pc/Android/Sdk TheDarkCultsHope-6.16.1.apk
```

- **The icon** is the game's shaman, drawn by `tools.AppIcon` (module `art`).

### Launch options

Java system properties, before `-jar`; with Gradle they are forwarded: `.\gradlew.bat run "-Djn.god=true"`. All but the first
table are for tests.

**Play and files**

| Option | Effect |
|---|---|
| `-Djn.fullscreen=true` | Starts in fullscreen (F11 switches back) |
| `-Djn.bots=false` | No rival shamans |
| `-Djn.dev=true` | Debug mode available (F12, F10); set by `gradlew run` |
| `-Djn.language=french` | The language, whatever was chosen on the title screen |
| `-Djn.first=french` | The language as long as the player has not chosen one; the French installer has it |
| `-Djn.saves=<folder>` | Another saves folder: slots, explored maps, records, keys |
| `-Djn.ui=`, `-Djn.balance=`, `-Djn.creatures=<file>` | Another `ui.properties`, `balance.properties`, `creatures.csv` |
| `-Djn.maps=<folder>`, `-Djn.world=<file>` | The maps folder and world picture watched for live saves |
| `-Djn.artClasses=<folder>` | The built `art` module that draws a species or tile again after a live save (the project's by default) |
| `-Djn.play=adventure\|endless\|title\|map:<name>` | Opens that screen at once (debug mode; the editors' Play button) |

**Cheats and shortcuts**

| Option | Effect |
|---|---|
| `-Djn.god=true` | The shaman takes no damage |
| `-Djn.shamanAttack=10` | His hits do 10 times their damage |
| `-Djn.fastMove=true` | Hold C to run 4 times faster |
| `-Djn.gold=<n>` | The save's gold is raised to n when a run starts |
| `-Djn.openGates=true` | Every zone gate starts open |
| `-Djn.class=WARRIOR\|HUNTER` | A shaman without a class starts as one |
| `-Djn.spawn=<id>[:n],...` | Packs next to the shaman: `ember_dragon`, `goblin_archer:3,bee:4` |
| `-Djn.packs=<n>` | Packs kept around the shaman (18) |
| `-Djn.infight=false` | Wild species no longer fight each other |
| `-Djn.startGuard=<gate id>` | A new run starts near that side gate's or lair's mini boss (ids in `world.properties`, lairs last) |
| `-Djn.weakGuards=true`, `-Djn.weakPhoenix=true` | Side gate mini bosses at 2% strength; the phoenix at 300 health and 1% damage |
| `-Djn.respawn=<s>`, `-Djn.phoenixRespawn=<s>` | Seconds before a boss (300) or the phoenix (3) comes back |
| `-Djn.season=<s>`, `-Djn.clock=<hour>` | Length of a season (2880 s); hour at which a new save starts (8) |
| `-Djn.hunger=<s>`, `-Djn.forget=<tiles>` | Seconds before a pack is hungry (720); distance at which packs forget you (2) |
| `-Djn.startRoost=<flock>` | A new run starts near that flock's roost: 0 Finches, 1 Cranes, 2 Albatrosses, 3 Ravens |
| `-Djn.feathers=true` | Wind Feathers for the run, started on the coast facing the nearest islet |
| `-Djn.phoenix=near\|fly` | Starts next to the phoenix, or has it take off after 6 s |

**Autopilot and benches**

| Option | Effect |
|---|---|
| `-Djn.autopilot=<seconds>` | A scripted player plays alone, logs its state every 2 s, then quits |
| `-Djn.autopilot.mode=<mode>` | `play` (the whole game as a rival plays it, see "Autopilot" under "Testing"), `travel` (the road through every zone), `boss` (stays at its zone's boss), `merchant` (to the flock of `jn.startRoost`), `fly` (to the islet), `phoenix` (fights it), `idle` (stands still), `title`, `slots`, `camp` (one picture of that screen); none: a simple hunter, kept the same for the benches |
| `-Djn.autopilot.clicks=t:x,y;t:key=M;t:drag=x1,y1,x2,y2` | Clicks, keys (`key=ctrl+alt+shift+d`) and drags at given seconds, a picture after each |
| `-Djn.autopilot.zone=<n>`, `-Djn.autopilot.spot=elite\|mini\|boss[:n]` | Sent to zone n, or next to an elite spot, a mini boss or a boss |
| `-Djn.autopilot.close=<seconds>` | Closes the window then, as a player would (tests the save on close) |
| `-Djn.shots=<folder>` | A picture every 6 s |
| `-Djn.mode=endless` | The autopilot plays Endless |
| `-Djn.speed=<n>` | n steps of 1/60 s a frame, 1 to 64: the same run as at 1, only sooner |
| `-Djn.fps=<n>` | Frame cap (60), the game at its real speed; 0 = none, one step a frame |
| `-Djn.seed=<n>` | The same random draws every time: a run replays exactly, and the autopilot logs a `[SIM]` fingerprint every 2 s. From the jar, add `--add-opens java.base/java.lang=ALL-UNNAMED --add-opens java.base/java.util=ALL-UNNAMED` |
| `-Djn.debugWorld=true` | The world builder also writes its intermediate pictures |

**Rival shamans**

| Option | Effect |
|---|---|
| `-Djn.botPersonalities=<list>`, `-Djn.botStartZones=<list>` | For new rivals: `TRAITOR,KIND`; zones `3,1,1` |
| `-Djn.botsMode=real\|paper\|auto` | Always live units, always on paper, or as the save says |
| `-Djn.watchBot=<index>`, `-Djn.botTrace=<index>` | The camera follows that rival; a `[TRACE]` line a second for it |
| `-Djn.difficulty=<NORMAL, HARD or ABOMINATION>` | Every save plays at that difficulty |
| `-Djn.farPacks=<n>` | Packs a minute a rival farms on paper (0.5) |
| `-Djn.farGuards=<n>` | How much longer an elite or a mini boss takes a rival on paper than it counts on (2) |
| `-Djn.liveRatio=`, `-Djn.passiveRatio=`, `-Djn.retreatAt=<r>` | Fight ratio a live rival takes (0.6), for a calm pack alone (0.65), from which it falls back (1.2) |
| `-Djn.restBelow=`, `-Djn.restUntil=<h>` | It rests under that share of its army's health (0.6), until that one (0.75) |
| `-Djn.standTiles=`, `-Djn.standHurtTiles=<t>` | How far behind the fight its shaman stands (0.5; 2 when hurt) |
| `-Djn.levelWorth=<k>` | What a level is worth to it when it picks prey (0.3) |
| `-Djn.roadTiles=`, `-Djn.roadRatio=`, `-Djn.roadStuck=<n>` | When it takes the road: goal over 20 tiles away and road at most 1.3 times the straight way, or 10 s without getting closer |
| `-Djn.campTiles=`, `-Djn.campEvery=<n>` | It walks to its camp for ranks from within 70 tiles, or 720 s after its last visit |
| `-Djn.fairOdds=<odds>`, `-Djn.luckDare=<lo>,<hi>` | Lowest odds at which it takes a mini boss (0.45); the luck test of `tools/bench/luckrun.sh` |
| `-Djn.dodge=`, `-Djn.longPath=`, `-Djn.simOdds=false` | Without sidestepping shots, long path searches, or the simulator's odds (to compare) |
| `-Djn.dieToCamp=1` | Past zone 1, it lets a strong pack kill it to be back at its camp at once (off: no gain) |
| `-Djn.hpLag=<n>` | A shaman's health is the one of n levels below his own (1) |

## Controls

Default keys. Every one but Esc and F3 can be changed in **Controls** (title screen or pause menu): click a key slot, press the
new key (Esc cancels, Backspace removes). An action has up to 3 keys. A key may serve several actions, and then does them all:
it is shown in red in each of them.

| Key | Action |
|---|---|
| Z Q S D / W A S D / arrows | Move |
| Space | Dash (short burst, invulnerable) |
| 1, 2, 3 (or numpad) | Rally, War Cry, Spirit Bolt |
| 4, 5, 6 (or numpad) | Healing Draught, Taming Bell, Calming Incense (Adventure) |
| E or F | Trade with a merchant flock within 3 tiles (game paused) |
| T | Talk to the nearest: a rival within 5 tiles, or one of the village (game paused); 1 to 3 answer |
| R, or the button above the dash bar | Your army ignores rivals (default) or attacks the ones that are not allies, within 12 tiles |
| G, or its button | Your army leaves the wild alone as long as the wild does not attack, or attacks it (default) |
| K, or its button near the village | Your army attacks the village, or leaves it in peace (default) |
| V | Follow the next of your quests |
| H | Heroes; deployed and recalled at a camp hut in Adventure |
| C | Your class and its powers; chosen and changed at a camp hut |
| X (Num 0) | Call out your power |
| U | Camp upgrades, at a camp hut (game paused) |
| L | Leaderboard of the rivals, by power, anywhere |
| B | Bestiary: species met, their level, kills and tamings; their army strength at a camp hut |
| J | Journal: your quests, and which one is followed on the screen and the maps (game paused) |
| M | Minimap / world map / hidden |
| Mouse wheel, Num + / Num - (or = / -, Page Up / Page Down) | Zoom the world map (x1 to x8); drag to move it |
| N | Music on / off |
| F11 | Fullscreen on / off |
| F3 | Frames a second |
| Esc or P | Close the open menu, or pause: resume, save and quit, controls, graphics, achievements, abandon the run |

The shaman attacks on his own; the army fights enemies near him and otherwise follows in formation, round rocks and water along one path for
all (`ArmyWay`, `SharedPath`; numbers in [MECHANICS.md](MECHANICS.md#how-the-army-follows)). A shaman is never pushed by his own army, nor by an ally's.

## Game systems

The numbers behind this section are in [MECHANICS.md](MECHANICS.md). In the code they live in `creatures.csv` and
`game/AnimalType` (species), `game/Progression` (ladder, levels, what 20 minutes of a zone buy), `game/Upgrade` (camp),
`game/Item` and `game/Equipment` (shop), `balance.properties` (spawns and waves), `tuning.csv` (hand tuning), and the constants of
`game/World`, `Behaviors`, `HeroRoster`, `Abilities` and `EndlessMode`.

### Creatures

- **153 species**, one line each in `creatures.csv` (zones, role, behavior, body plan, size, colors, look features, pack size,
  spawn weight, escort, summons, corrections): 93 regular (7 to 10 a zone), 30 elites (3 a zone), 19 mini bosses (2 a zone, 3 in
  zone 4, none in the last: one for each side gate or lair, never the same twice), 10 zone bosses and a legend, the Ashborn Phoenix. To add one: "New creature" in the creature designer
  ([editors/README.md](editors/README.md)), or a line in `creatures.csv`, whose first lines explain the columns; how it is drawn:
  "Drawing a species" below.
- **Behaviors**, kept when tamed: *ranged* (shoots where the target is heading, steps back), *flyer* (crosses water, bog and
  lava), *charger* (dash for x1.6 damage), *healer* (the most wounded ally), *exploder* (fuse then blast; wild ones die in it,
  tamed ones recharge), *splitter* (two smaller copies on death), *summoner* (calls helpers; tamed summons last 18 s), *venom*
  (poison), *dragon* (fire-breath cone, whelps). Bosses also cleave, slam or charge harder, and enrage below 30% health.
- **Packs** roam: their leader heads to a new spot 6-14 tiles away every so often, the others follow. Of themselves they never walk
  into the village, nor into the 12 tiles around the run's waystone; `Prowlers` brings some to the village's fence and gates.
- **Forgetting:** an angry pack follows into other zones, but forgets you once your whole side is over 2 tiles out of its reach;
  it then ignores you until you attack it or come back within 2 tiles. A boss goes home when dragged too far.
- **Too strong to care:** a wild creature ignores every side and pack that hurts it less, all members added up, than the 1% of
  health it heals a second: it does not notice them, attack them or react to their hits. Your army still attacks it when you
  stand near (`World.ignores`).
- **Hunger** (Adventure): a pack that has killed nothing for 12 minutes, peaceful ones and bosses included, ignores nobody and
  hunts weaker packs within 16 tiles. One kill feeds the whole pack; bosses and mini bosses walk home after 3 (`WildBehaviour`).
- **Species fight each other** (Adventure): an aggressive creature attacks another species' roaming pack within 5 tiles; its
  whole pack joins in, passive species only fight back. Such kills give you nothing. Bosses, mini bosses and their escorts stay
  out of it.
- **Day and night:** a day lasts 24 minutes; a new save starts at 8:00 and the clock goes on across runs. Night (19:30 to 6:30)
  darkens the screen except around the shaman, and in Adventure elites roam.

### Progression

- **Taming:** a creature defeated by your team has a 50% chance to join; elites, mini bosses and bosses always do. A full army
  takes a new creature only in place of a weaker one.
- **Levels** follow your species: a species below your level gives half the experience a level of difference, so you level up by
  taming stronger ones. They raise the shaman's health and the army's size, up to 30 creatures in zone 10.
- **Heroes:** 8 kills of a regular species, 3 of a special one, unlock its hero: a permanent copy that levels up with the kills of
  its species (x0.4 strength more at every level, x9 at level 20, the last: 800 kills, 60 of a boss or mini boss, 23 of an elite). At most 5 deployed, outside the army's limit; back 30 s after a fall.
  Endless heroes start from zero each run.
- **Bosses:** a zone's boss gives the key of the gate to the next zone: walk up to the gate and it opens for good, for you and the rivals. Allies
  who beat it together get an equal part of the key each. The boss comes back after 5 minutes, never
  stronger, or at once if you stay 10 s inside its ring.
- **Side gates:** 8 gates join neighbouring zones out of order (meadow-swamp, forest-canyon, forest-peaks, swamp-ash, dunes-peaks,
  dunes-grotto, dunes-ash, peaks-grotto). A mini boss of the weaker zone guards each from about 12 tiles, with 2 escorts, and
  gives its key. The mini bosses without a gate live in lairs off the road.
- **Waystones:** a run can start at the entrance of any zone whose previous boss you have beaten, once its gate is open, at the level you had (a death
  keeps it) or the one expected there if higher, with your Companions only.
- **Camp huts** stand at the start and at every opened waystone. Within 4 tiles: heroes are deployed and recalled (H), upgrades
  and gear levels bought (U, with this run's essence first), and the whole party heals 10% a second.
- **Abilities:** Rally heals the party, War Cry gives +50% damage for 6 s, Spirit Bolt hits everything around you.
  The last two are bought at the camp (free in Endless).
- **Spirit Essence** comes from every kill, level and victory, and is kept whatever happens to the run.
- **Cycles:** beating the Ember Dragon wins the cycle, and the run goes on. When it ends, the next cycle starts: enemies +50%,
  rewards +25%, bosses, side gates and waystones reset, rivals start again at level 1.
- **Endless:** 3 meadow creatures, both abilities, no camp. A wave every 35 s, or 4 s after a clear; score = kills x 10 + (waves - 1) x 100
  + bosses x 500.
- **Fog of war** (Adventure, per save): clear within 18 tiles of where the shaman has been; darkened within 54, and over a
  whole zone once its boss is beaten; black beyond. The maps mark the interest points of every zone entered (gates, elites, mini bosses,
  bosses), a "?" in the black; when and on what ground is in the UI editor ("World map"; `game/Landmarks`, `map.*` in `ui.properties`).
  A zone's name stays "???" until entered, a species' until one is beaten. Marks grow with the danger: gold stone gate (elite), orange
  skull (mini boss), red horned skull (boss), grey once beaten.

### Classes (Adventure)

- **Warrior or Hunter** (C, at a camp hut): the first choice is free, a change costs essence, a death keeps it. Each class leads a **family** of species,
  close fighters or shooters; the bestiary, the hero panel and the class menu say which species belongs to which.
- Being of a class gives a bonus at once, each creature of the family a little more, and 4 then 8 of them change how the army fights. Every
  number: [MECHANICS.md](MECHANICS.md#classes).
- **Powers** (X): the Rat King and the Alpha Fox each teach one, to a shaman who is in the fight: Piercing or Homing for the Hunter, Taunt or Thorns for the
  Warrior. One at a time, chosen at a camp hut; it lasts a few seconds, then recharges.
- **Training:** a Hunter's shooters grow with each wild shooter beaten, since the strongest species of every zone fight close.
- In the code: `ShamanClass` (the two classes and their families), `Build` (the choice and the training, saved in the slot), `ClassBonus` (what
  they give: `World.bonus` for the player, `World.bonusOf(team)` where a rule asks for a side's; rivals have none yet), `Power` and `PowerUse` (what the powers are, and the one at work).

### The village (Adventure)

- Around the first camp hut: the **Elder** tells the story, the **Trainer** lends an army to try a class, the **Smith** makes and improves staff and armor, the **Keeper** looks after the pen. Numbers in
  [MECHANICS.md](MECHANICS.md#village).
- **Everything they say is in `src/main/resources/story.properties`**, with the names, the conditions and what each answer does; the top of its part on talks explains how to write one. A copy beside the game is read instead. A
  line that leads nowhere is told by a banner when the island opens, and by a test.
- In the code: `Village` (who stands where), `Talk` (a talk that goes on), `Teller` (what the file's conditions mean in the game), `Deeds` (what its answers do), `Trial` (the Trainer's fight),
  `SaveData.remembered` (what the village remembers, a word each).
- **General rule for talks:** one story at a time, three answers at most. Who has given a quest speaks of what is left of it (the talk named in its lines), then gives the next one. A long text comes in pages: a click anywhere goes on to the next. Words between `*` are highlighted
  (`Marked`). Tests read the whole file and hold it to this.
- **Fence and guards:** `Fence` (where it stands, its gates), `Plot` (some tiles that people built on: the fence's posts, the roads' gravel; `TileManager` lays both over the island), `GravelRoads` (from door to door),
  `Watch` and `Guard` (whom the guards run at, how each walks and strikes), `Prowlers` (which packs come near and try a gate), `Resident` (health, fall and return of who lives there), `ArmyCamp` (where the player's army waits, who waits and who walks in). Drawn by `Homestead` and `Villager` in `art`.

### Quests (Adventure)

- Accepted and handed in by talking; J opens the journal. The list with goals and rewards is in [MECHANICS.md](MECHANICS.md#quests).
- **A new quest is mostly text:** a name in `quests`, its `quest.<name>.*` lines (who, goal, place, words of the journal), and two talks, one that does `accept:<name>`, one that does `finish:<name>` with the reward. The file says
  how. Only a new kind of goal or place needs code, in `Quests`.
- In the code: `Quests` (where each stands, what it counts, where it leads), `QuestLog` (what the save keeps), `Riddle` (the elite to find, and the race with the rivals), `LostPet` (the rabbit), `Stranger` (which rival it is, and
  what each answer brings), `Trail` (the prints and the fire), `JournalPanel` (the screen).

### Gold, seasons and merchants (Adventure)

- **Gold** comes from kills like essence and goes straight to the save.
- **Seasons** (`game/Weather`) last 2 days, 48 minutes of play, each with a banner, a light tint and its particles.
- **Four flocks** of merchant birds (`game/Merchants`) spend each season at a hidden roost of one zone, then fly to the next. No
  pack comes within 10 tiles of a roost. The minimap shows a flock within 40 tiles, the world map the roosts found this season.

  | Flock | Sells, besides the armor and staff of its zone | Zones (spring, summer, autumn, winter) |
  |---|---|---|
  | Hearth Finches | Healing Draught, Taming Bell, Calming Incense, Roost Chart | 1, 3, 2, 4 |
  | Saffron Cranes | - | 3, 5, 6, 4 |
  | Storm Albatrosses | Spirit Lantern, Swift Sandals, Wind Feathers | 6, 8, 7, 5 |
  | Ash Ravens | - | 8, 10, 9, 7 |

- **Prices** are minutes of play at 4 packs a minute (`tools.BalanceSim gold`):

  | Item | Price (gold) | Minutes of income |
  |---|---|---|
  | Healing Draught, Taming Bell, Calming Incense | 40 | 2 of zone 1 |
  | Roost Chart | 60 | 3 of zone 1 |
  | Spirit Lantern | 2520 | 12 of zone 6 |
  | Swift Sandals, 3 ranks | 2520, 6440, 16490 | 12 of zones 6, 8, 10 |
  | Wind Feathers | 8390 | 40 of zone 6 |
  | A zone's armor or staff | 600 (zone 1) to 41 230 (zone 10) | 30 of that zone, and 90 for its 20 levels |

### The sea and the Ashborn Phoenix (Adventure)

- **Wind Feathers** let the shaman, the army and the heroes fly over water, bog and lava, and see over it.
- **Mistral** (`game/Mistral`): over the open sea a wind blows clockwise around the island, 2.6 tiles a second with gusts, and
  carries the flying party.
- **Islets** are open ground with no spawns. The phoenix (`game/Phoenix`) perches on one for 90 to 180 s, then flies to another at
  11 tiles a second; it can be seen from the coast. It never takes off in a fight, breathes fire, throws a flame nova and is
  reborn once at half health. Killed, it is whole again where it fell 3 seconds later. It is simulated outside the world's units and kept in the save with the run; with F10 the maps
  show where it is.

### Rival shamans (Adventure)

Up to five rivals share a save, one a personality, chosen when it is made (`game/bots`). They start at level 1 in zone 1, as the player does, and hunt, tame, buy, fight bosses and travel by the player's rules. How they fight, choose and ally is in
[MECHANICS.md](MECHANICS.md#rival-shamans); what was tried and measured on the way in [FEATURE-LIVE-BOTS.md](FEATURE-LIVE-BOTS.md).

- **Live or on paper.** Near you (24 tiles, kept until 32) a rival is a real shaman with its army, driven by `BotBrain` every 0.4 s
  through an ordered list of steps. Farther, `BotShaman.farUpdate` works out its hunts, fights, purchases and travels. With "Full
  reality" (rivals screen of a new game) every rival is live everywhere: the world runs around each of them (`World.centres`),
  which costs more CPU.
- **Finding its way** (`BotWalk`): straight ahead when it can; else a path search 40 tiles around; along the zone's road for a goal
  over 20 tiles away; a wide search (80, then 300 tiles around both ends) when it stops getting closer. Roads and paths go around the
  lairs of guards that would beat it when there is a way. They never cross a zone it has not earned, and it leaves alone for 2 minutes
  a foe that neither side can hurt.
- **Odds:** before an elite, a mini boss or a boss, a rival asks the simulator (`Brawl`, 32 fights with a fixed seed, kept 15 s), its allies close by
  counted, and goes at 45% or better, 60% for its zone's boss, where the simulator is too hopeful. One fight worked out a step at most, so that the picture does not jerk. On
  paper the same: its paper side, allies within 30 tiles too, fights at those odds and loses what the simulator says.
- **Growth** (`Growth`): a rival hunts, or goes for the elite or mini boss of its zone that it beats, whichever is worth the most strength a
  minute. What a kill is worth (the creature tamed, the hero's next level, experience, essence, gold) is worked out there, less the creatures
  the fight costs and the time to catch others. 15 minutes without growing stronger, it hunts for its level.
- **Sides:** you are team 0, the wild creatures team 1, the rivals teams 2 to 6. `Diplomacy` says who is hostile to whom.
- **A guard falls** (`game/Guards`): whoever strikes last, the zone's beaten boss, the key, the lair and the rest until it is back are settled in one place.
- **Saves:** `RivalSave` writes and reads what a rival keeps, and makes it anew from its start for a new cycle.
- **Difficulty** (Normal, Hard, Abomination; a save begun on Easy goes on as Normal) is chosen with the save, kept in `bots.difficulty` through its cycles, and only changes how
  rivals treat you and each other (`Difficulty`, [MECHANICS.md](MECHANICS.md#rival-shamans)). Saves made before are Normal.
- **Allies** in the same zone divide all a kill brings by their number, and each keeps only a part of its power (80% among equals, less the more
  they differ), live or on paper (`game/bots/Allies`, MECHANICS.md).
- **Talk** (T): personality, level, power and relation, then alliance, hire (guard you or hunt a rival), end it, or challenge.
- **News** of the race shows above the minimap; rivals in sight are on it in their colour, and at their last seen place on the
  world map with how long ago.
- A shaman killed by another dies a normal death; grudges, alliances and contracts around him end.
- They are saved with the slot (`bot.N.*`) every 10 s and at the end of a run. Alliances, contracts, wars and grudges are saved with
  the run in progress (`run.pact.*`), as are the abilities' waits, the incense and the Taming Bell.

### Menus and what is shown

- The menus over the game are see-through, one at a time, and hide the HUD. The heroes, bestiary and leaderboard keep the game
  running; pause, shop, talk and camp upgrades stop it.
- **Numbers:** damage, heals and health show in play, and the bestiary says what a species is worth in an army. The power column, the species' wild strength
  and how many were tamed show with the debug overlays (F10) only.
- When each menu opens, and when each of its parts, of the HUD and of the maps' marks shows, is a rule of `ui.properties`
  (`game.Shown`), a tab per menu in the UI editor. A new part gets its rule in both: a test compares them.
- 24 achievements are earned once for every save (`game/Achievements`), listed on the title screen and in the pause menu.
- **The guide**, on the title screen and in the pause menu: potions, items, abilities and powers explained (`game/Uses`, its words in
  [story.properties](src/main/resources/story.properties)); on a computer the mouse over one of them on the screen says the same (rule `show.hud_explain`), and the first
  potion of a save is told. Then **the game's words** (species, elite, boss, rival, run, cycle...), one list, [words.md](src/main/resources/words.md) (`game/Words`). A new thing gets its word there, and screens, documents and code keep to it.

### Languages

English and French, chosen by the button at the top right of the title screen (`game/Language`, kept in `language.properties`). The code says everything in English; what is drawn is told in the player's language as it is
measured and drawn (`core/Lang`), so no rule and no screen knows which one it is. The debug panel and the logs stay in English. The French is in `src/main/resources/fr`:

| File | Holds |
|---|---|
| `texts.txt` | A line a text, `English => French`. `{}` in the English is anything, told in its turn, `{#}` a number; `{0}`, `{1}` put them in the French, `{le 0}`, `{du 0}`, `{au 0}`, `{un 0}` with the name's article |
| `names.txt` | Species, places, gear, items, with their article: `Mole = une Taupe` |
| `story.properties` | What people say, by the keys of the English one; an answer holds its words only, what it does is read in the English |
| `words.md` | The guide's words, the same pages with as many rows |

- **A new text needs its French line**, in the same commit. A text without one stays in English and the console names it once: `[LANG] not told in the player's language: ...`. `LangTest` fails for one on a screen it opens, and for one that is cut there.
- The longest text that knows it wins; general ones (`{}: {}`) stand last in the file. A text of several is cut at two spaces and at the end of its sentences.
- French is longer: a small letter takes 8 pixels of the view, a button of 100 pixels holds 11.
- To play in it without choosing: `-Djn.language=french`. A third language: a folder of its own and a line in `Language`.

### Balance

The aim: the Ember Dragon beaten in about **24 hours** of play, an easy start, each zone harder than the one before. Two
levers for each zone: the step between species (`Progression.ZONE_STEPS`) and the wild strength of its elites, mini bosses and
boss (`AnimalType.GUARD_POWER`). They are measured with rivals playing whole games, sped up, until all beat the dragon
(`tools/bench/dragon.sh`). The minutes between two bosses, with the target:

| Zone | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 | 10 |
|---|---|---|---|---|---|---|---|---|---|---|
| Target | 30 | 55 | 95 | 105 | 120 | 145 | 175 | 205 | 240 | 270 |
| Measured when it was tuned (5.4.17, 36 rivals, median) | 30 | 54 | 93 | 101 | 129 | 164 | 210 | 216 | 254 | 288 |
| 5.4.32, 36 rivals, median | 32 | 55 | 76 | 99 | 106 | 136 | 205 | 205 | 261 | 329 |
| 5.4.35, heroes at x9 in an hour, 18 rivals, median | 24 | 47 | 77 | 95 | 94 | 119 | 108 | 132 | 129 | 99 |
| 5.4.38, guards tuned again, 36 rivals, median | 28 | 40 | 84 | 102 | 131 | 161 | 160 | 182 | 286 | 312 |
| 5.21.0, allies share kills, not tuned again, 12 rivals, median | 17 | 26 | 29 | 28 | 82 | 109 | 114 | 74 | 207 | 196 |
| 5.24.0, rivals farm the best mini boss, not tuned again, 12 rivals, median | 11 | 24 | 26 | 42 | 68 | 133 | 137 | 94 | 233 | 212 |
| 5.24.1, rivals compare hunting, elites and mini bosses, not tuned again, 12 rivals, median | 10 | 26 | 27 | 29 | 81 | 91 | 121 | 113 | 167 | 255 |
| 5.27.0, guards tuned to rivals at their best, 18 rivals, median | 28 | 48 | 79 | 98 | 124 | 137 | 159 | 173 | 256 | 318 |
| 5.30.0, allies divide their kills, not tuned again, 15 rivals, median | 57 | 99 | 232 | 274 | 588 | 617 | - | - | - | - |
| 5.31.0, guards tuned to divided kills, 27 rivals who ally, median | 41 | 65 | 101 | 106 | 117 | 141 | 180 | 160 | 265 | 284 |
| The same, rivals far from the player (9 rivals) | 13 | 43 | 168 | 131 | 181 | 238 | 272 | 162 | 191 | 133 |
| 6.9.2, not tuned again, 3 rivals alone, median | 33 | 39 | 113 | 104 | 89 | 130 | 129 | 129 | 270 | 313 |
| 6.9.6, lone wolves and enclosures, not tuned again, 9 rivals who ally, median | 46 | 64 | 114 | 128 | 151 | 176 | 188 | 98 | 254 | 173 |
| The same, 3 rivals alone, median | 30 | 48 | 155 | 117 | 133 | 93 | 198 | 136 | 268 | 153 |
| 6.9.9, bosses stronger in an army, not tuned again, 9 rivals who ally, median | 31 | 41 | 119 | 106 | 159 | 111 | 121 | 158 | 130 | 157 |
| The same, 3 rivals alone, median | 24 | 44 | 133 | 117 | 106 | 140 | 223 | 112 | 224 | 239 |
| **Now (6.10.0, defense and penetration, not tuned again), 9 rivals who ally, median** | 39 | 48 | 98 | 107 | 170 | 121 | 160 | 134 | 144 | 147 |
| **The same, 3 rivals alone, median** | 26 | 50 | 132 | 104 | 126 | 185 | 234 | 117 | 245 | 146 |

6.10.0: all beat the dragon, after 17.7 to 21.9 hours in a team and 22.1 to 22.6 alone, as in 6.9.9 but for luck (17.3 to 20.5 and 21.3 to 22.4; 6.9.6: 21.1 to 23.7 and 22.3 to 24.3). In a team zones 6 to 10 are well under their targets; alone zones 8 and 10 are too short. New species for every class
(PLAN-RPG.md, step 2) will move the pace again, so the guards are to be tuned once after them.

5.31.0: all of them beat the dragon; near the player every zone lasts longer than the one before, but for zone 8. Rivals near the player beat the dragon after 20.5 to 26.7 hours, 24.3 in the middle; those far from the player, worked out on paper,
after 23.9 to 28.1 hours, 25.1 in the middle. F12's bot, on the player's shaman, one game each: on Normal nine bosses in 16.2 hours, as fast as its rivals, 14 deaths; on Easy eight in 14.7 hours, 3 deaths.

- **Every tuning is done and tested twice: with rivals alone and with rivals in a team** [the user's rule], since it changes a lot, and since the player can be alone, even forced to be by bad relations with the rivals. Allies divide what a kill brings, fight at 60 to 80% of
  their power, and beat together what one cannot. `BOTS=HONORABLE tools/bench/dragon.sh <name> <minutes> <seeds>` plays one rival a game, the same without `BOTS` three who ally. With `-Djn.botsMode=paper` too, for those far from the
  player. Both results are written down, never one mixed number.
- **The rows up to 5.31.0 are a team's**: in its nine games some of the three rivals were allied at least 61 to 67% of the time. The last lone rival before 6.9, on paper with 5.30.0's stronger guards, was
  slower than a team: 62, 145, 540, 433 and 2,376 minutes for zones 1 to 5. The next tuning starts with that measure.
- One set of 12 games moves a zone by about 20%, so a small change cannot be judged on fewer.
- Every zone but the ninth answers to `GUARD_POWER`: guards 10% stronger make zones 3 to 8 and 10 last 11 to 23% longer, zones 1 and 2 only 4%
  (28 games fitted). Zone 9 lasts about 4 hours whatever its guards, from x3.8 to x9.4.
- The guards are at x0.15 in zone 1 to x7.5 in zone 10. Rivals who divide their kills still beat x4.1, x3.6, x3.1, x7.1, x6.3, x6.4, x9.4 and x12.1 in zones 3 to 10;
  at 5.27.0's strengths they needed 31 hours for zones 1 to 6 alone.
- Rivals far from the player are worked out on paper: `-Djn.botsMode=paper` measures them. Their pace is set by `-Djn.farPacks` and `-Djn.farGuards`; check it
  after a change of the guards, since the shipped game shows more of them than of live ones.
- Stronger guards make a boss's own hero slower to raise: the hour to level 20 holds up to zone 5's boss, not for those of zones 6 to 10
  (7 to 10 were already over it).
- `BalanceSim tune` and `tuneguards` work without the guards' pace, which the game adds on top, so a tune keeps the curve.
- Work log and every earlier curve: [FEATURE-DIFFICULTY.md](FEATURE-DIFFICULTY.md).

## The world

### Streaming

- The world is split into **regions** of 64 x 64 tiles, each a DEFLATE-compressed file (ground, decor, obstacle and zone layers).
  Those around the camera load in a background thread, with a cache of 240 regions; a missing file is open sea.
- Only a window of 160 x 160 tiles around the shaman (and around each live rival) is simulated; units outside are frozen.
- `OpenWorldSpawner` keeps 18 packs 24 to 42 tiles away, from the species of the zone under each spot; calm packs beyond 55 tiles
  are removed. A boss or mini boss appears within 45 tiles of its place and resets past 70.
- The world map (M) is drawn from a picture made with the world (`overview.png`).

### World from a picture

`world/WorldBuilder` turns a flat color-coded picture into the streamed world. The game ships `src/main/resources/maps/world.png`;
a `world.png` placed in `<user home>/.myapp/theDarkCultsHope/maps/` replaces it without a new build. The world map editor paints it;
[GEMINI_MAP_PROMPT.md](GEMINI_MAP_PROMPT.md) has a prompt to get one from Gemini.

| Color | Meaning |
|---|---|
| `#2F6FD6` | Sea and lakes |
| `#000000` | Walls between zones |
| `#FF00FF` | Route gates (zone N to N+1, opened by zone N's boss) |
| `#00FFFF` | Side gates (two other zones that touch, opened by a mini boss) |
| `#FFFFFF` | Road |
| `#FFFF00` | Start |
| `#FF0000` | Boss arenas (the last one is the dragon) |
| `#7CCB5A` `#1F6B2A` `#5E6B2E` `#E6CF7A` `#C8743A` `#8C8C8C` `#A9D6E5` `#8E44AD` `#4D4D57` `#8B1E1E` | Biomes 1 to 10 |

- **Zones** are the land areas between walls; the color only picks the biome. Their order is the chain of route gates from the
  start. Worlds of 2 to 16 zones stretch the 10 tiers of creatures over them. Land that no gate reaches and smaller than a quarter
  of a zone is an **islet**.
- The map is scaled so that the median zone road is **540 tiles, 2 minutes of running**.
- Walls become a continuous band, roads are redrawn 3 tiles wide, borders made organic, each biome dressed in its own style. The
  forest of zone 2 is thinned to 25% of trees and rocks so that armies can pass.
- Pictures drawn by an AI are cleaned first: small black specks become land, walls that stop short are extended, two biomes that
  touch get a wall, a road crossing a wall gets a gate.
- **Safety:** holes between two zones are sealed, looked for from every zone, unreachable zones get a gated passage, unreachable pockets are filled.
- **Places:** 3 hidden roosts a zone (25 tiles or more from roads, gates and bosses), elite spots out of sight of the road, lairs.
  `world/Enclosures` shuts each elite spot in (solid tiles, so it blocks steps, shots and sight; it opens wherever it would cut ground off).
  `game/SpotShrines` draws rune stones around the others and skulls at an enclosure's way in, for looks only.
- `road.txt` (from the start to the dragon) and `build_report.txt` (zones, gates, minutes a zone, obstacle cover) are written next
  to the world.
- A built world has two ids: `sourceHash` (picture and `WorldBuilder.VERSION`: the cache is rebuilt when it changes) and
  `layoutHash` (picture and `LAYOUT_VERSION`, raised only when tiles, zones or gates change): a save's explored map and opened side
  gates follow the layout.

Check a picture without the game:

```powershell
& "$env:JAVA_HOME\bin\java" -cp TheDarkCultsHope-6.16.1.jar com.example.app.world.WorldBuilder my_world.png build\world-test
```

The shipped picture was made by `tools/AdaptMap.java` from Gemini's `docs/maps/gemini_world_v2.jpg` (labels erased, regions
recoloured in route order, clean walls and gates, roads redrawn). `docs/maps/world_v4.png` is a copy of it, `world_v4_world.png`
the world it builds (1 pixel = 3 tiles).

### Classic maps

The title screen and the Endless arena use a text format: one line a row, tiles separated by spaces, each tile
`layer0:layer1:layer2` (ids in `tile/Tiles`, properties in `tile/TileRegistry`: 42 tiles, and those of `tiles.properties`). The tile map editor edits them in
`src/main/resources/maps/`; a map of the same name in `<user home>/.myapp/theDarkCultsHope/maps/` takes priority.

## Architecture

Gradle modules:
- `core/`: the rules (world, creatures, rivals, modes, map), the renderers that draw them through `core.Gfx`, the menus, screens
  and HUD (`screen/App` is the game), the music (`music`). Compiled with Java's base module only.
- `gdx/`: the game on libGDX, the same on a computer and on a phone: drawing, music, the loop, PNG files, fingers (`GdxTouch`). Base module only too.
- `desktop-gdx/`: its window on Windows, Linux and macOS: keys and mouse, fullscreen, the runnable jar.
- `android/`: the phone app, a Gradle build of its own that takes `gdx` in, so that nobody needs Google's tools for the computer's game.
- `art/`: the sprite code, with Java AWT. Build time only: `gdx`'s `bakeAtlas` runs `tools.AtlasBake`; nothing of it is in
  the game.
- `editors/`: the standalone editors.
- The root: the game's data (`src/main/resources`), the version (`build.gradle`), `checkCore`.

`gameJar` builds `TheDarkCultsHope-<version>.jar` at the root. A jar whose classes of ours name Swing, AWT, ImageIO or Java Sound is
deleted and the build fails. `gameExe` packs that jar with a Java runtime into `build/exe` (`packGame`) and zips it at the root; `gameInstaller` makes the installer from that folder.


### Rendering and performance

- A creature painted by hand (`entities/painted/<id>.png` and `<id>.properties`, `game.PaintedCreature`) replaces the one drawn by code. Its
  32 squares a tile are blended down to each size on screen; `core.Motion` says which picture shows (attack, else hit, else walk, else
  rest; the death where it fell). With a `stride` its steps follow the ground it covers (`core.Steps`), not the clock: one round of the walk every
  `stride` times its size, so a slowed creature steps slower and its feet never slide. With pictures of a `run` and a `stride.run` too, it runs above
  the middle of the two speeds. Everything that moves by itself follows the game's time, so the pause menu stops it. The atlas carries the animations in `motions.txt`, those of
  the species drawn by code and of the shaman too.
- **The ground** (`tile.TileDress`, `GdxTiles`): each tile whole, then a picture laid over every corner where different grounds meet, from
  the middle of a tile to the middle of the next: the lowest ground whole with its shore, then each higher one cut along its border
  (`height.*` in `tiles.properties`). The borders are painted sheets (`tiles/edges`, `tiles/shores`) that `tile.TilePictures` cuts and
  bakes; `tiles.txt` in the atlas tells the looks and frames. Along a road or gravel, every edge takes the line of the straight side that waves
  least, laid along the slant where it slants, unless that pair of tiles has a sheet of its own or the lower one a shore. Only the look: the rules walk tile by tile.
- **What lies about on the grounds** (`tile.Strewn`): tufts, cracks, slabs, drifts, lilies, crust: pictures two tiles wide, 6 a ground, laid off the
  tiles' grid on open ground only, so that a wide ground shows no squares. A place always looks the same. A ground painted in the tile painter shows
  as painted, without them.
- **Every tile** is drawn at 32 squares in 4 looks (`tiles/<name>.png` and `<name>.properties`, the format of a painting; `tools.TileGenerator`
  writes them); water, bog and lava move in 8 pictures.
- **Trees and rocks** (`tile.Groves`): 13 solid tiles have pictures of a tile and a half, 32 squares a tile (module `art`, package `scenery`), laid
  over the ground row after row. One whose foot shows is drawn whole; amid others of its family (trees; rocks; cactuses; giant mushrooms) it
  becomes a piece of one mass, moved about, with one more where four tiles meet, and pieces fade into each other instead of having an outline.
  A place always looks the same. A tile painted in the tile painter stays in its square, as painted; so does the brick wall of the classic
  maps, which has no ground under it. The files `tiles/tree.png`... are what the editors show (`tools.TileGenerator` writes them).
- **New tiles** (`tile.TileFile`): `new.*` lines of `tiles.properties`, ids from 42 (0 to 41 are the game's, `Tiles.java`). `world.WorldShares` gives each its percent of a zone in
  place of tiles of the same kind, after everything else is placed: walking, roads, gates and bosses stay, and so do the saves. Without
  a `zone.*` line the island is the same to the byte.
- Every picture comes from the sprite atlas baked at build time. A creature is stored with one dot a square (32 squares a tile) and
  brought to its size on screen when first shown (`core.Pixels.sized`, 0.07 ms on average); the white flash of a hit is made from the same
  picture. The shaman, the merchant birds, the flying phoenix and the camp hut have as many squares and are stored at their size on screen.
  libGDX draws a whole frame, HUD included, in about 5 draw calls.
- The game runs in fixed steps of 1/60 s, more of them a picture when the computer is late ("Slow computers"); with a seed a run replays
  exactly at any speed.
- Fullscreen: a window without borders over the whole screen, not the system's own full screen, which puts the game away in the taskbar when
  another window takes the keyboard. The frame is drawn at 768 x 576, then scaled to the screen with black bars (sharp at a whole scale, smoothed
  otherwise).
- Units look for targets 4 times a second, staggered, through the spatial grid, with a line-of-sight check over tiles.
- Measured on the bench: about 1 500 frames a second without a cap; steady 60 with 24 live rivals and 520 units, worst frame
  7 ms. Work log: [FEATURE-PERFORMANCE.md](FEATURE-PERFORMANCE.md).
- The title screen shows the version (bottom right), read from `version.properties`, filled by Gradle from `build.gradle`.

### Slow computers

- **The clock's time is kept down to 15 pictures a second** (`core.Pace`): a late picture takes up to 4 steps of the rules, so a slow
  computer shows fewer pictures instead of playing in slow motion. On time, it is one step a picture. Of several steps only the last one is
  given the keys that went down and the clicks, so that each counts once, in the rules and in the menus.
- **Graphics menu** (`game.GraphicsOptions`, `screen.GraphicsPanel`; title screen and pause menu), kept in `graphics.properties`. Only the
  look changes: a seeded game plays the same with every option.
- **Nothing shakes as the view moves** (`WorldRenderer.beside`, `gdx.GdxCoarse`): who walks keeps their place in the view until it is a whole pixel away; who
  stands goes with the land. The coarse land falls on whole dots of its small picture, which is then laid to the pixel.

| Option | Lighter choice | What it saves |
|---|---|---|
| Pictures a second | 30 | Half of the drawing |
| Land | Coarse: drawn at half the size, then enlarged and laid to the pixel (`gdx.GdxCoarse`); creatures and all that is read stay sharp | Three quarters of the land's pixels |
| Weather | Off: no petals, leaves, snow, fireflies nor season's colour | A see-through layer over the whole view |

"Slow computer" takes the three, "Best look" none. A window is lighter than the full screen.

- **Where the minimum in README.md comes from.** Measured on the development PC (i7-11700KF): the rules and the drawing calls take 1 to 1.6 ms a
  picture, Java needs 40 MB, the whole program 311 to 330 MB. Estimated: a small laptop's core is 4 to 6 times slower. No real old computer
  was tried.
- **Measured as if 5 times slower and with no graphics card at all** (two cores, OpenGL drawn by the processor, every piece of work stretched),
  in a dense forest:

| | Pictures a second | Speed of the game |
|---|---|---|
| Before these options | 24 | 39% |
| Best look | 17 to 22 | 89 to 99% (two runs, the first with one long picture) |
| Slow computer | 30 | 100% |
| Slow computer, 8 times slower | 23 | 100% |
| Slow computer, full screen 1920 x 1080 | 13 | 87% |

- Without OpenGL 2.0 (most often a missing driver) no window can open: on Windows a message says so (`gdx.NoWindow`).

### Other platforms

The rules and menus draw on interfaces (`core.Gfx`, `core.Art`, `core.Input`, `core.Host`), make no list call that Android lacks
(`getFirst`, `getLast`...: `PhoneTest`) and never name a desktop class: `core` compiles alone, which each build checks. Android has its
app ("Android", above). An iPhone version would need its own module beside it and does not exist. State, open decisions and steps:
[HANDOFF-PHONE.md](HANDOFF-PHONE.md); work log: [FEATURE-PHONE.md](FEATURE-PHONE.md).

## Save files

In `<user home>/.myapp/theDarkCultsHope/saves/`. Each is written beside, flushed, then renamed in one step (`utils/SafeFile`), during play by a
thread of its own (`SaveData.saveSoon`); the
version before stays as `.bak` and is read when the file is damaged. A slot with neither is shown "Damaged save". The run is saved
every 60 s, on "Save and quit" and when the window closes.

| File | Holds |
|---|---|
| `slotN.properties` (1 to 6) | Plain text: camp, essence, gold, heroes, beaten bosses, opened gates, keys, waystone, cycle, species met and tamed, zones entered, statistics, level, class and training (`class.*`), season calendar, items and gear, the rivals (`bot.N.*`), the run in progress (`run.*`) |
| `slotN.fog` | The explored map, 2 bits for each 4 x 4 tiles, tied to the world layout it was explored on |
| `records.properties` | Endless best score and wave, last slot played |
| `achievements.properties` | The date each achievement was earned |
| `keys.properties` | The key mapping (Java key codes, up to 3 an action) |
| `graphics.properties` | The graphics options: `full` or `light` each |
| `language.properties` | The language: `english` or `french` |

- Saves of older versions are read and brought up to date when loaded (`game/SaveData`, field `balance`).
- `<user home>/.myapp/theDarkCultsHope/worlds/` holds the built world and can be deleted at any time.
- `<user home>/.myapp/theDarkCultsHope/crashes/` holds the report of an error that stopped the game.

## Debug mode

Every tool used to build and test the game, inside the game, in Adventure and Endless runs.

- **On** with `.\gradlew.bat run` or `-Djn.dev=true`. In a shipped jar, **Ctrl+Alt+Shift+D on the title screen** unlocks it for
  the session.
- **F12** opens the panel, over the pause menu too, which moves aside: Escape first, and nothing can kill you while you set the game
  speed. Without the pause the game keeps running. **F10** shows the overlays and every number, the
  whole bestiary among them; the maps then show every living creature. With the mode off, nothing changes in play.

| Tab | What it does |
|---|---|
| Cheats | God mode, run x4 (hold C), heal, kill around, your level, the shaman's attack, game speed (Freeze, x0.5 to x64), essence, gold, heroes, camp ranks, whole map, a full army |
| Army | For the species picked: add one, fill or replace the army; kill the army or the heroes; its hero's level, deploy or recall it |
| Spawn | Spawn a pack of any species, the zone's boss or a mini boss next to you; **Win chance**: 400 simulated fights of you, your army and heroes as they are against that pack |
| World | Clock, season, bosses back now, open gates, fights between species, weak guards or phoenix, Wind Feathers, teleport (click, zone or lair) |
| Overlays | Each one on or off: stats, simulated window, AI targets, leashes, hit boxes, tile grid, gate ids, unit labels, rivals' goals |
| Autopilot | **play**: a bot plays your shaman as the rivals play theirs, until you stop it (`x64` in Cheats to watch it grow). The other modes are for the tests; screenshots go to `debug-out/shots` |
| Tools | Runs `BalanceSim` and, from the project only (not from the jar), `SampleWorldImage` in a separate process; output in the panel and `debug-out/`. `tune` rewrites `creatures.csv` (about 25 minutes) |
| Log | The last 400 console lines |
| Bots | Each rival's personality, level, zone, army, power and goal; go to it, bring it, level it up, fight, ally, kill |
| Tune | Hand tuning of a species: toughness (health and defense together) and force (strength and penetration together) in the wild, in the army and as a hero, attack speed, speed, reach, size, pack size. At once on the creatures alive; **Save** writes `tuning.csv` (the project's, or the user folder's from a jar) |

The panel changes the same switches as the launch options (`core/DebugFlags`).

## Editors

The `editors/` module: plain Java 21 and Swing with no game class (`checkEditors` fails the build otherwise), one runnable jar per
editor, reusable in other projects. A project says what an editor edits in a `.properties` config; the game's are in
`editors/configs/`. Format, keys and commands: [editors/README.md](editors/README.md).

| Editor | Edits | Open it |
|---|---|---|
| World map | `maps/world.png`, painted with the legend of "World from a picture" | `.\gradlew.bat :editors:worldMap` |
| UI | `ui.properties`: when each menu opens and each part shows (always, at a hut, F10, F12, never), a tab per menu; colours, text sizes | `.\gradlew.bat :editors:ui` |
| Tile maps | The title screen's and the arena's maps, with the tiles as the tile painter leaves them | `.\gradlew.bat :editors:tileMaps` |
| Creatures | Each species painted square by square and animated (`entities/painted/`), all species in one table (`creatures.csv`), the packs, elites and Endless waves (`balance.properties`) | `.\gradlew.bat :editors:creatures`, or `:editors:balance` to open it on the table |
| Tiles | Each tile painted square by square, its looks and movement, its borders and shores, new tiles and their zones: `tiles/`, `tiles.properties` | `.\gradlew.bat :editors:tiles` |

- **Play** saves, then starts the debug game on what is being edited; later saves show in it live.
- **Help** (F1) explains the editor and what the game expects. The game's part is `editors/configs/help/*.md`: keep it in step
  with the game.
- **Check** runs the game's own code on the file as it is, unsaved changes too, from the newest `TheDarkCultsHope-*.jar` at the root:
  `WorldBuilder` for the island (zones, gates, road times, preview), `tools.SpeciesReport` for the species.
- A missing or wrong line of a `.properties` file keeps the game's own value, and a wrong one is reported in the console.

### Live saves

In the debug mode, a file saved in the project shows in the running game without a restart (`debug/LiveFiles`). A thread looks
every half second; a changed file is read once it has stopped changing, then applied between two frames. A file that cannot be
read leaves the game as it is, and the console says why (`[LIVE] ...`). A player's jar reads only the files it started with.

| File | What changes at once |
|---|---|
| `ui.properties` | Colours, text sizes, what shows when |
| `balance.properties` | The next pack, elite draw, wave or power uses the new numbers |
| `creatures.csv` | A changed species keeps its creatures and heroes, rescaled; the ladder is laid out again. New looks are baked in a separate process and swapped in about half a second later. New or removed species: at the next start. A table with a wrong row is refused whole |
| `entities/painted/*` | The painted creature shows its new pictures and animations about two seconds later; its painting taken away, it goes back to the look drawn by code |
| `tiles/painted/*`, `tiles/edges/*`, `tiles/shores/*`, `tiles.properties` | The tiles and their borders show their new pictures about two seconds later. A new tile and the shares of the zones: at the next start |
| `maps/*` | The map on screen is swapped; creatures standing on a new wall move to the nearest free tile |
| `maps/world.png` | The island is built again in the background (2-3 s), then the run goes on there. The save then belongs to the new island: explored map kept, side gates closed again |

Work logs: [FEATURE-EDITORS.md](FEATURE-EDITORS.md), [FEATURE-LIVE-EDITORS.md](FEATURE-LIVE-EDITORS.md), [FEATURE-DESIGNERS.md](FEATURE-DESIGNERS.md).

## Dev tools

Tools of the rules run from the game's jar, in the project's folder:

```powershell
& "$env:JAVA_HOME\bin\java" -cp TheDarkCultsHope-6.16.1.jar com.example.app.tools.BalanceSim
```

| Tool | Purpose |
|---|---|
| `world.WorldBuilder <png> <out dir>` | Builds a world from a picture, prints its report, writes a preview |
| `tools.SpeciesReport` | Each species' rung, level, four stats, pack and weight, with warnings |
| `tools.BalanceSim [mode]` | The fight simulator, see below |
| `tools/MechanicsTables.java` | Writes the tables of MECHANICS.md: `java -cp TheDarkCultsHope-6.16.1.jar tools/MechanicsTables.java` |

| `BalanceSim` mode | What it does |
|---|---|
| (none) | Report: win rates for each species, zone entrance, mini boss and boss, the shaman's health, economy tables |
| `probe <id>` | A guard's win rates over a range of strengths (`-Dsim.from`, `-Dsim.to`, `-Dsim.step`) |
| `camp`, `gold`, `cost` | Camp ranks 20 minutes buy; gold and prices in minutes; what a boss fight costs the army |
| `solo`, `phoenix` | The shaman and one hero alone against each boss; armies against the phoenix |
| `rules` | How often a full army of each species of zones 1-2 beats their elites and bosses |
| `tune` | Sets the corrections, pack sizes and guards of zones 3-10 (about 25 minutes, writes `creatures.csv`) |
| `tuneguards`, `sandboxguards tune`, `rules tune`, `steps <from> <to>` | Parts of it: guards only, zones 1-2's guards, zones 1-2's rules, the step between species |
| `wins <from> <to>` | Measures the `win` column of `creatures.csv` and MECHANICS.md, before the guards' pace; after any change of a guard |
| `elitewindow` | The strengths of an elite that the zone's weakest army loses to and its best army beats |
| `luckcal <logs>`, `reach <zone> <logs>` | Replays the rivals' logged fights: how much luck real fights have; the guards their armies beat half the time |

The picture tools need the sprite code; build it with `.\gradlew.bat :art:classes`, then:

```powershell
& "$env:JAVA_HOME\bin\java" -cp "core\build\classes\java\main;art\build\classes\java\main;src\main\resources" com.example.app.tools.SpriteSheet sheet.png
```

| Tool | Purpose |
|---|---|
| `tools.SpriteSheet <out.png> [zoom] [biggest size in tiles]` | Every species drawn by code on one picture, at rest and in mid-step side by side |
| `tools.CreatureLooks <folder> [ids]` | The creatures as drawn by code, as sheets the creature designer opens |
| `tools.Feet [ids]` | How each species steps at a walk and at a run: rounds a second, stride, how far a foot's landmark strays from its spot |
| `tools.SampleWorldImage <out.png> [seed]` | Draws a 10-zone world picture |
| `tools.AppIcon <phone's icon.png> <desktop-gdx>` | The icons, from the shaman: the phone app's, the .exe's (`icon.ico`) and the window's (`icon/*.png`) |
| `tools.TileGenerator <tiles dir>` | Draws the tiles' files again; to run after a change in the package `scenery` |
| `tools.MapGenerator <maps dir>`, `tools.MapPreview <map> <tiles dir> <out.png> [px]` | Makes the Endless arena; draws a classic map to a picture |

`.\gradlew.bat checkCore` compiles the rules alone; every build does it first.

## Testing

- **Tests** (`.\gradlew.bat check`, about 30 seconds): `:core:ruleTests` checks the rules in `core/src/test`, in a real adventure
  without a window (`HeadlessApp`), and `:editors:editorTests` the editors. `ReplayTest` plays two minutes twice with one seed:
  both games must be the same step for step. Their saves stay in `core/build/tests`, never yours, and the island is built again each time;
  your hand tuning (`tuning.csv`) does not count. A new test is a method with `@Check("the rule")` in a class named `...Test`; there is no
  test library. Each test has dice of its own, the same at every run; `.\gradlew.bat check "-Djn.luck=7"` throws others, to see that no test holds by luck.
- **Quality limits** (part of `check`; alone: `.\gradlew.bat quality`): see "Quality" below.
- **Before each commit**, `tools/hooks/pre-commit` runs `check` and refuses the commit when it fails; a commit of documents alone is not
  checked (`words.md`, which the game reads, is no document). Turn it on once per clone: `git config core.hooksPath tools/hooks`. It checks the files on disk, not only the staged ones.
- **GitHub** runs them and builds the jar on a clean Windows machine for each push and pull request
  (`.github/workflows/checks.yml`).
- **Before and after a change** (`tools/bench`, Git Bash, `JAVA_HOME` set):

  | Script | What it does |
  |---|---|
  | `snap.sh <name>` | Builds the project as it is now under that name |
  | `same.sh <a> <b>` | Plays six seeded games on both and says whether every step is the same (about 40 s) |
  | `samelong.sh <name> <minutes> <logs of dragon.sh>` | The same with whole games: elites, flocks, camps, bosses |
  | `played.sh` | A build while the game runs must not stop it: a stand-in for the game goes on reading its files while `gdx.jar` is written over (10 s) |
  | `dragon.sh <name> <minutes> <seeds>` | Whole games to the dragon: the minutes a zone, against the 24-hour target. Three rivals who ally; `BOTS=HONORABLE` before it: a rival alone. A tuning needs both |
  | `player.sh <name> <minutes> <difficulty> <seeds>` | Whole games played by F12's bot: when it beats each boss, how often it dies. `CLASS=HUNTER` before it: of that class; `LAST=1`: up to zone 2's boss |
  | `luckrun.sh`, `luck.sh` | The rivals' special fights: won as often as the simulator says? |

- **Autopilot:** plays the real game and logs frames a second, worst frame, units, army, kills, zone and memory. Use another saves
  folder so that it does not touch yours:

```powershell
& "$env:JAVA_HOME\bin\java" "-Djn.autopilot=120" "-Djn.saves=test_saves" "-Djn.shots=shots" -jar TheDarkCultsHope-6.16.1.jar
```

- **A real game played alone** (`-Djn.autopilot.mode=play`, or F12, Autopilot, play): the rivals' brain on the player's shaman (`PlayerBot`), so a
  game can be played to the end on every difficulty. It decides as they do, but acts by the player's rules: it holds his keys (8 directions,
  the dash), spends his essence at his hut and his gold at the merchants, casts his abilities. Four things differ from a rival: it picks up the potions
  on the ground (rivals carry theirs), it gives his army the order to fight rivals only while a hostile one is close, it asks for alliances
  by talking, and it goes on to the next zone only after its own victory over the boss (his hut there opens with it). When the shaman falls, it comes back by itself after 3 seconds. In Endless it is the simple hunter.
- **Travel test** (`-Djn.autopilot.mode=travel -Djn.openGates=true`): an invulnerable shaman follows the whole road at normal
  speed and logs the time spent in each zone.

## Drawing a species

A species nobody painted is drawn by the module `art`, package `creature`, from its line of `creatures.csv`: the body plan, the four
colours, the tint and the look words. The package knows neither the game nor its species: `Creatures.draw(Look, squares)` gives a picture of
any size at any `Moment` of its rest, its steps or its attack. The shaman, the merchant birds and the phoenix in the sky come from the same package, their colours and
sizes from `CreatureArt`.

**Animations** (`Moves`): 4 pictures at rest, 8 for a round of the walk, 4 for an attack, 8 for a round of the run; what flies has one wing beat of 8
for rest and walk; the shaman has one pace, and 32 more pictures to strike on the way. `Moves` first says how many rounds of steps a second look calm
(fewer for a big one); how a family steps is its `Gait` (steps, a pacing amble, a gallop, leaps, waves): from the speed it works out how long a foot
stays down and gives the `stride`. Quicker means longer steps and more time in the air, not quicker legs. Each foot painted gets a landmark
(`Plate.sole`); `Footing` checks that it stays on the same spot of the ground while the foot is down. `Frame` draws a creature smaller when a part
would leave its picture. A build fails on a species that shows nothing, on a movement with the same picture twice in a row, on a foot that slides
and on legs that go round more than 3.1 times a second. To see them all: `com.example.app.tools.CreatureLooks <folder> [ids]` writes each species' pictures in a row,
with the landmarks of its feet. For a species painted by hand, the designer's Feet tab does the same work: marks on the feet give the `stride`.

| Classes | Draw |
|---|---|
| `Plate`, `Skin`, `Grain`, `Shapes`, `Tones` | The tools (package `paint`, shared with the trees and rocks): rounded parts lit from the top left, their grain (fur, scales, leaves, bark...), outline, lights |
| `Coat`, `Wings`, `Gear` | What several families wear: eyes, horns, antlers, spines, flames, patterns, crowns; wings; weapons and shields |
| `Beasts` | Four-legged ones, sent to `Paws`, `Hooves`, `Low`, `Scaly` or `Giants` |
| `Birds`, `Bugs`, `Crawlers`, `Serpents`, `Slimes`, `Spirits`, `Dragons`, `Fabled` | One family each |
| `Folk`, `Brutes`, `Sprouts` | On two legs: goblins and people; trolls, giants and golems; mushrooms and cacti |
| `Shaman`, `Flocks`, `Beat` | The shaman; the merchant birds, in the air and on the ground; a moment of a wing beat, for `Wings` to follow |
| `Moves`, `Moment`, `Gait`, `Bend` | The animations: how many pictures and how quick; which one; where each foot is; the whole body's sway, stretch or squash |

**Trees and rocks** come from the package `scenery`: `Scenery` lists them (family, shade, who draws), `Trees`, `Rocks` and `Growths` draw 6 whole
ones and 6 pieces of a mass each. A look differs by its `Dice`, the same throws at each build.

**The other tiles** come from there too. `Ground` lists the 18 grounds (colour, on how many tiles out of 100 something lies, who draws), `Grounds`
draws them on a `Soil`: a square whose sides fit any other look of the same ground, or a see-through patch for what lies about. Keep the square
calm: what stands out in it is seen again on every tile; it belongs in the patch. `Small` draws what keeps to its tile (flowers, reeds, bones,
pebbles, glowing mushrooms, gates, the classic maps' wall and paths), `Hut` the camp hut.

Look words by body (`features` in `creatures.csv`, separated by spaces):

| Body | Words |
|---|---|
| `quadruped` | `ears_pointy`, `ears_round`, `ears_big`, `ears_flop`, `ears_long`, `tufts`; `tail_bushy`, `tail_thin`, `tail_up`, `tail_short`, `tail_puff`, `tail_long`; `snout_long`, `short_legs`, `long_legs`, `socks`, `claws`, `sitting`; `antlers`, `horns`, `tusks`, `trunk`, `hump`, `beard`, `mane`; `fur`, `scales`, `stone`, `spikes`, `stripe`, `stripe_head`, `spots` |
| `bird` | `small`, `long_beak`, `hooked_beak`, `long_legs`, `big_eyes`, `crest`, `bald`, `white_head`; another animal: `bat`, `penguin`, `harpy`, `griffin` |
| `insect`, `spider`, `scorpion` | `wings_bug`, `stinger`, `stripes`, `shell`, `horn`, `crystals` |
| `serpent` | `worm`, `multi`, `rattle`, `fins`, `horns`, `crystals`, `ice` |
| `slime`, `hopper` | `eyes`, `spots`, `crystals`, `mushroom_cap` |
| `biped` | `golem`, `mushroom_cap`, `spikes` (a cactus), `fur`, `tusks`, `ice`; `ears_pointy`, `scales`, `tail`, `horns`, `hat`, `hood`; `club`, `spear`, `bow`, `staff`, `bomb`, `shield` |
| `wisp` | `flower`, `lantern`, `djinn`, `hood`, `dust`, `ice` |
| `drake`, `dragon` | `horns`, `spikes`, `small` |
| most of them | `crown`, `glow`, `glow_eyes`, `fire` |

**`fire`, `venom`, `multi`, `slow` and `fast` also change how the species fights or walks.** The others are looks only.

## Writing music

Each zone, each zone's boss, the menu, Endless and the phoenix have a music: `src/main/resources/music/zone-1.txt` to `zone-10.txt`,
`boss-1.txt` to `boss-10.txt`, `menu.txt`, `endless.txt`, `phoenix.txt`. The game makes the sound from the text while it plays, a bar at a
time (`music.Tune`): there are no sound files.

- **What is heard** (`AdventureMode.music`, `music.Soundtrack`): the phoenix's within 20 tiles of it, a zone boss's within 11 tiles or while it
  fights the player, else the zone's. A new music is wanted for 2 seconds before it starts, 6 when a boss or the phoenix is left behind.
  Mini bosses keep the zone's.
- **One at a time** (`music.Jukebox`): the music playing fades out in 0.6 s, then the next starts from its beginning.

A score:

```
tempo 108                              // beats a minute; a beat is 4 steps
steps 16                               // steps in a bar (16 if not said; 12 for three beats)
lead pulse50 0.13                      // the melody: its wave and loudness
echo 3 0.35                            // the melody again 3 steps later, 0.35 times as loud, and once more
arp triangle 0.13 0.2.1.2.0.2.1.2.     // the chord note by note: 0 its root, 1, 2, then 3 to 5 higher; - holds, a dot is silent
bass triangle 0.22 r---f---o---f---    // r the root, f the fifth, o the octave
pad pulse50 0.02                       // the chord held under all of it
kick 0.16 x.......x.......             // drums: kick, snare, hat

section A
C  | E4:4 G4:4 C5:6 B4:2               // a bar: its chord (C, Cm, C7, Cm7), then the melody, each note with its steps; R is a rest
G  | B4:4 D5:4 B4:4 G4:4

play A A                               // the sections in order, then again from the start
```

Waves: `triangle`, or `pulse12`, `pulse25`, `pulse50` (thin to full). Nothing stays of a wrong line: the score is refused with the line's number,
and `MusicTest` says so, as it does when a piece is cut at the top or twice as loud as another. To try one without building, put it in
`<user home>/.myapp/theDarkCultsHope/music/`: it is played in place of the game's. To hear it without playing:

```powershell
& "$env:JAVA_HOME\bin\java" -cp TheDarkCultsHope-6.16.1.jar com.example.app.debug.MusicFile zone-1 zone-1.wav
```

## Quality

`tools/Quality.java` reads every Java file of the project (tests and tools included) and fails when a number is worse than its limit in
`tools/quality-limits.properties`. It names the methods, packages or copies at fault. `.\gradlew.bat tightenLimits` writes the lower
limits that better code allows; it never raises one.

| Limit | Counts |
|---|---|
| `methods-over-100-lines`, `methods-over-200-lines` | Methods, constructors and initialisers, signature to closing brace |
| `methods-over-30-paths` | One, plus each `if`, loop, `case`, `catch`, `&&`, `\|\|` and `?:` |
| `methods-nested-5-or-more` | Braces inside braces, the method's own not counted |
| `package-pairs-both-ways` | Packages that name each other (tests left out) |
| `copied-code-percent` | Runs of seven lines or more found a second time, as a share of the project |
| `longest-copy-lines` | The longest of them: a single long copy would hide in the share |

**The audit.** Numbers cannot judge everything, so `check` prints AUDIT DUE ten milestones after the last one (`audited-milestone` in the
limits file). Then ask the user, and:

1. Give a note out of 20 to the same ten aspects. At 6.14.1 as found (5.31.0 as found, then 5.31.3 once its bugs were fixed): architecture 15 (15,
   15), code noodles 14 (14, 15), readability 13 (14, 14), duplication and dead code 16 (16, 16), bugs 13 (13, 16), robustness 15 (15, 16),
   tests 14 (14, 16), performance 17 (18, 18), build and repository 15 (16, 16), documentation 15 (15, 16).
2. Measure before judging (`quality`, `tools/bench`), and have the changes since the last audit read by a reviewer who did not write them.
3. Say why each note moved, and check each serious finding by running the game or a test. Fix nothing before the user has read it.
4. Tighten the limits and write the new `audited-milestone`.

## Troubleshooting

- **"Commit refused"**: the lines above it say which test or limit failed. For "no Java found", set `JAVA_HOME`.
- **`JAVA_HOME is not set` / "Cannot find a Java installation"**: use a JDK 21 or newer as `JAVA_HOME` (terminal) or as Gradle JVM
  (IntelliJ), then reload the Gradle project.
- **No music**: press N, or the system has no audio output. The log names each music as it starts (`[MUSIC] zone-1`), or why it is not
  played. To hear one without the game: see "Writing music".
- **"The world could not be built"**: the picture could not be read or has no zones. Check it with the `WorldBuilder` command above,
  or delete the copy in the user folder to go back to the shipped one.
- **A strange world after changing the picture**: delete `<user home>/.myapp/theDarkCultsHope/worlds/`.
- **The map is all dark after changing the picture**: the explored map belongs to the world it was explored on. The rest of the
  save is kept.
- **"Damaged save"**: neither the slot's file nor its `.bak` can be read. Both are plain text, to be mended by hand; the slot can
  otherwise only be deleted.
- **"The game could not start"**: the graphics card's driver is missing or too old for OpenGL 2.0. Install its maker's.
- **The game is jerky**: Graphics > Slow computer, and a window rather than the full screen.
- **The game stopped**: the report is in `<user home>/.myapp/theDarkCultsHope/crashes/`. On a phone, take a picture of the error's page, or of the yellow line on the title.

## Other documents

| Document | For |
|---|---|
| [AGENTS.md](AGENTS.md) | The rules for any AI working on the project (`CLAUDE.md` points Claude to it) |
| [MECHANICS.md](MECHANICS.md) | Every number of the rules |
| [MILESTONES.md](MILESTONES.md) | What each version changed, why, and how it was checked |
| [GEMINI_MAP_PROMPT.md](GEMINI_MAP_PROMPT.md) | Getting a world picture from an AI |
| [editors/README.md](editors/README.md) | The editors, for this project and others |
| [HANDOFF-PHONE.md](HANDOFF-PHONE.md) | Where the project stands, for a new session |
| [story.properties](src/main/resources/story.properties) | The words of the story: powers, people, talks, quests. Change any of them without touching the code |
| [words.md](src/main/resources/words.md) | How things are called: on screen, in the documents, in the code |
| `FEATURE-*.md` | Work logs of the big features: what was tried, what failed, what is left |
| [PLAN-RPG.md](PLAN-RPG.md) | What the RPG adds, version by version, and what is built |
| [FEATURE-RPG.md](FEATURE-RPG.md) | The design of the RPG: what the user said and decided, and the ideas |
| [docs/looks](docs/looks/README.md) | Designs kept for later: the player in each zone's gear, the cult's members |
| [docs/archive](docs/archive/README.md) | Handoffs of finished work, the log of versions 1 to 4 |
| [LICENSE](LICENSE) | The game's licence: all rights reserved, MIT up to 6.14.1; those of its libraries are in `desktop-gdx/src/main/resources/licenses` and in the jar, and for the phone app in `android/licenses` and in the app |
