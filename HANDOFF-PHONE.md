# Handoff: JeuNerveux on every platform (from 5.0.0, 2026-12-17)

A brief for a new Claude session that carries on the port of JeuNerveux to phones and to every desktop. Read it first,
then `FEATURE-PHONE.md` (the living log: current step, measures, what worked and what didn't), then the files under
"Read next".

## Starter prompt (copy into the new session)

> Read HANDOFF-PHONE.md first, then FEATURE-PHONE.md, and carry on the port from its "Current state". Settle the open
> decisions with me before the step that needs them, ask before installing any SDK, keep the game identical for players
> at every step, measure before and after, and commit each step as a milestone.

## The user's direction (2026-12-17)
The user's words, in order:
- "Is the game compatible with phone ?" (no: Swing), then "Leave it".
- "What would be the best straregy to port the game to phone with best compatibility ? Also should a new branch be made ?"
- "Also is there an architecture compatible with both linux, Windows and phone ?"
- "will libGDX be as efficient as spring (the game not slower ?)" ("spring" meant Swing).
- "It usés open gl but not why vulkan ?" (answered: OpenGL ES runs on every target, Apple has no Vulkan, a 2D game
  batched by libGDX gains nothing from Vulkan).
- "You can start step 1 (we will go to version 5.0.0 because we change the lib)".
- "If the plan is not enough you will write a handoff to make the compatibility for evry platformes too" (this file).

Decided:
1. **libGDX** (Java, OpenGL ES): one codebase for Windows, Linux, macOS, Android and iPhone/iPad (web optional). No engine
   rewrite (Unity, Godot): the 35 000 lines of Java stay.
2. **Versions:** 5.0.0 = the first step of the separation (the user); each later step a 5.0.x (or 5.x.0 for a platform).
3. **Branches:** step 1 (separating the rules from Swing) on master in small versions, because features land on master
   almost daily; steps 2-5 (libGDX, Android, iPhone, Swing retired) on a `phone` branch that merges master often.
4. **The game must not be slower than Swing** on PC: measured with the fps bench before Swing is retired.
5. **Nothing changes for players** during step 1: same simulation (same `[SIM]` hash with the same seed), same pictures.

## Where things stand
- 5.0.0: `core.Rgb`, a colour type free of any drawing library; `ui.AwtColor.of` turns it into a `java.awt.Color` once and
  keeps it in `Rgb.platform`. `Personality.color` and `AnimalType.tint` use it: both classes no longer touch Swing.
- 5.0.1: `core.TextStyle`, `core.Palette`; effects, news lines and every colour the rules pass around use the core types;
  Swing-free: Abilities, Achievements, HeroRoster, BotBrain, BotShaman, Diplomacy, Personality, AnimalType.
- Inventory of Swing in the rules (63 files of `game`, `game/bots`, `world`, `tile`; 37 use AWT or Swing) and the
  ordered sub-steps 1b-1h: in `FEATURE-PHONE.md`, "Plan" and "Key facts". The per-class list read from compiled classes:
  `build/bench/tmp/awt-uses.txt` (regenerate it: see "Tools").

## The plan, platform by platform
Each platform's specific needs, on top of the shared core. Open points marked **(ask)** are the user's to decide.

### Shared core (step 1, master)
- No `java.awt`, `javax.swing`, `javax.sound`, `java.awt.image` in `game`, `game/bots`, `world` (except the editor);
  the build should fail if one comes back (1h: a Gradle `core` module, or a check task that scans the compiled classes).
- Drawing moves out of the rule classes (1d); sprites generated at run time with Graphics2D (`PixelSprites`,
  `SpriteFactory`, `SkyArt`, `CampHut`, `Assets`) need a platform-free route (1e): **(ask)** bake them into a PNG atlas on
  desktop at build time, or rewrite the generators on a small pixel canvas (int arrays).
- Files: saves and achievements use `java.nio.file` under `user.home` (`utils/FileUtils`, `SaveData`, `Achievements`,
  `Records`, `RoadProgress`, `Tuning`, `WorldStore`...). Put them behind a small storage interface: desktop keeps the
  same folder (old saves must still load), Android and iOS use libGDX's local storage.
- Resources (3.5 MB: `creatures.csv`, `entities`, `maps`, `sounds`, `tiles`, `tuning.csv`, `version.properties`) load
  through the class loader: libGDX `Gdx.files.internal` on phones.
- Sound: `Sound` uses `javax.sound` Clips; the music is `Chiptune`, raw 16-bit PCM at 22 050 Hz, which libGDX plays as is
  with `AudioDevice.writeSamples` on every platform.
- Threads: the game loop (`GameCanvas`, thread "game-loop") becomes libGDX's `render()`; `RegionTiles` loads regions on a
  background thread (fine on desktop and Android; not on the web).
- Java level: Android has `getFirst`/`getLast` only from Android 15 (26 uses: replace with `get(0)` / `get(size - 1)`).
  New core code avoids newer syntax where it costs nothing (5.0.0's `Rgb.equals` is written the classic way).

### Windows, Linux, macOS (step 2, `phone` branch)
- libGDX LWJGL3 backend (OpenGL), Java 21 is fine. Same world, same save folder.
- Fonts: the game uses the logical fonts "Dialog" (14 places) and "Arial" (`ui/UIManager.java:35`), which libGDX
  does not have: ship one TTF through the gdx-freetype extension. **(ask)** which font (a free licence one, for example
  from Google Fonts); text widths change, so every panel must be checked for cut text.
- Menus and panels (33 files in `screen` and `ui`) are Swing Graphics2D drawing at a fixed 768 x 576: redraw them with
  libGDX (shapes, sprites, fonts), the same layouts first.
- Speed: run the fps bench (same save, same seed) on the libGDX build and on Swing; libGDX must not be slower (decision 4).
  Pitfalls: sprites must be textures uploaded once (no per-frame image building), shapes, text and sprites batched in
  as few switches as possible, see-through overlays drawn as textures.
- Packaging: `jpackage` (in the JDK) or Construo/Packr bundle a Java runtime, so players need no Java installed.
  **(ask)** whether to ship installers or a zip per system. macOS: LWJGL3 needs `-XstartOnFirstThread` (the libGDX
  launcher templates handle it); outside the App Store, an app without Apple notarization warns at first launch.
- Linux: untested so far (Swing should work; libGDX needs OpenGL drivers). This PC has no Linux; the user declined a
  Docker test on 2026-12-17: ask before any download.

### Android (step 3, `phone` branch)
- Needs the Android SDK and the Android Gradle plugin: **ask before installing** (the user's rule for any SDK).
- **(ask)** the oldest Android supported (`minSdk`): `java.nio.file` exists from Android 8 (API 26); lower means the
  storage interface must not use it.
- Screen: 768 x 576 is 4:3, phones are about 19.5:9. **(ask)** black bars, or a wider view of the world (the world can
  show more tiles; the menus stay 4:3 in the middle).
- Touch controls: **(ask)** the scheme (a virtual stick or tap to move, buttons for abilities, potions, the map, the
  camp...). Every keyboard action in `handler/Keybinds` needs a touch way; panels need bigger hit areas.
- Life cycle: Android can close a game in the background at any time: save on `pause()`.
- Memory: an Android app gets about 256-512 MB; measure the world's memory (regions, sprite caches) on a phone.
- Speed: a phone runs the rules several times slower than a PC; measure the fps bench on a real phone, mostly full
  reality with hundreds of creatures. The user's rule stands: optimisation never changes gameplay (no fewer packs, no
  smaller rival rings); if a phone cannot keep up, ask the user.
- Store: the Play Store needs a developer account (the user's).

### iPhone and iPad (step 4, `phone` branch)
- Needs a Mac with Xcode and a paid Apple developer account (the user's). Cannot be built from this Windows PC.
- libGDX runs Java on iOS through RoboVM (the MobiVM fork). Its Java support lags behind desktop Java: Java 21 bytecode
  (records, instanceof patterns, string `+` compiled to invokedynamic since Java 9) may not translate. **Test early**,
  before investing in iOS: a sample with the core's real classes through MobiVM. If it fails, options to weigh with the
  user: compile the core to an older bytecode level, desugar it, or another iOS route.
- Drawing: libGDX runs its OpenGL ES calls on Metal there through MetalANGLE.

### Web (optional, ask first)
- libGDX's TeaVM backend: no `java.nio.file`, no background threads, saves in the browser's storage. Only if the user
  wants a browser version.

### Retire Swing (step 5)
- When the libGDX desktop build matches Swing (pictures, controls, speed), remove Swing; the map editor (`tile/
  LoadMapManager`, `MapCreateManager`, `MapDrawerManager`) is desktop only: **(ask)** keep it in Swing or drop it.

## How to check a step
- Same simulation: `bash build/bench/tmp/fps.sh <snap> <name> 180 -Djn.fps=60` on the build before and after, then
  `bash build/bench/tmp/fpsstat.sh <before> <after>`: the last `[SIM]` hash must be identical (seed 1, full reality,
  the AJ1 bench save). Compile a snapshot with `bash build/bench/tmp/side.sh <snap> <version>`.
- Same pictures: hash the images a step touches on both builds (5.0.0: `build/bench/tmp/out/pix/PixCheck.java` hashes
  every tinted creature sprite and the personality colours).
- Swing left in the rules: read the compiled classes (the JBR has no `jdeps`): the perl one-liner in `FEATURE-PHONE.md`
  "Test setup" writes `build/bench/tmp/awt-uses.txt`.
- 0 exceptions in every log.

## User rules to keep
- Ask before pushing (each OK covers only the versions named); ask before deciding anything new; ask before installing
  any SDK (JDK, Android SDK, Xcode tools...) or downloading anything large.
- Use IntelliJ's JBR 21 (`C:/Program Files/JetBrains/IntelliJ IDEA 2025.3/jbr/bin`); no gh CLI, no python (perl, curl).
- Never modify, commit or delete the user's untracked files (`src/main/resources/tuning.csv`, the two PDFs in
  `docs/maps`); never compile into `build/classes`; stop only programs you started.
- Optimisation never changes gameplay. No damage, heal or health numbers on screen without F10. Menus are see-through.
- Workflow: each step a commit `vX.Y.Z feat|fix: - ...`, a milestone in `MILESTONES.md`, docs (README-LARGE, this file,
  FEATURE-PHONE.md) updated; business rules in `TESTS_METIERS.md` (area PHONE).

## Read next
- `FEATURE-PHONE.md`: the living log, the step list 1a-1h and the inventory.
- `FEATURE-PERFORMANCE.md`: the fps bench and what was learned about drawing (75% of a frame) and the rules (25%).
- `README-LARGE.md`: architecture, save format, controls.
- `src/main/java/com/example/app/GameCanvas.java` (loop, screen size, input), `game/World.java` (update and draw),
  `ui/Gui.java` (colours, fonts, text), `handler/Keybinds.java` (every action).
