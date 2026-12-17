# Handoff: JeuNerveux on every platform (from 5.0.0, updated during 5.0.3, 2026-12-17)

A brief for a new Claude session that carries on the port of JeuNerveux to phones and to every desktop. Read it first,
then `FEATURE-PHONE.md` (the living log: current step, measures, what worked and what didn't), then the files under
"Read next".

## Starter prompt (copy into the new session)

> Read HANDOFF-PHONE.md first, then FEATURE-PHONE.md, and carry on the port from "Where things stand": finish and commit
> 5.0.3 (step 1c), then do every remaining step of step 1, committing each one. Settle the open decisions with me before
> the step that needs them, ask before installing any SDK or pushing, keep the game identical for players at every
> step, measure before and after, and commit each step as a milestone.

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
- "Push then tell what is the plan" (5.0.0 pushed), then "Go for it. As long as the game is the same as before its fine"
  (5.0.1), "Do every step of step 1 and commit every time" (5.0.2 on), "Update the handoff now so that a new session can
  continue" (this update).

Decided:
1. **libGDX** (Java, OpenGL ES): one codebase for Windows, Linux, macOS, Android and iPhone/iPad (web optional). No engine
   rewrite (Unity, Godot): the 35 000 lines of Java stay.
2. **Versions:** 5.0.0 = the first step of the separation (the user); each later step a 5.0.x (or 5.x.0 for a platform).
3. **Branches:** step 1 (separating the rules from Swing) on master in small versions, because features land on master
   almost daily; steps 2-5 (libGDX, Android, iPhone, Swing retired) on a `phone` branch that merges master often.
4. **The game must not be slower than Swing** on PC: measured with the fps bench before Swing is retired.
5. **Nothing changes for players** during step 1: same simulation (same `[SIM]` hash with the same seed), same pictures.

## Where things stand (updated 2026-12-17, after 5.0.3)
- **Git:** GitHub has up to 5.0.0 (`19c8913`). **5.0.1 (`6754282`), 5.0.2 (`8c87f73`) and 5.0.3 are committed on master,
  not pushed**: push only after the user says so for the versions named.
- **The user's current order:** "Do every step of step 1 and commit every time" (and earlier: "As long as the game is
  the same as before its fine"). So: 1e, 1f, 1g, 1h, each its own 5.0.x commit and milestone, without asking again,
  except where a step needs a new decision (marked **(ask)**).
- 5.0.0 (1a): `core.Rgb`, a colour type free of any drawing library; `ui.AwtColor.of` turns it into a `java.awt.Color`
  once and keeps it in `Rgb.platform`.
- 5.0.1 (1b): `core.TextStyle`, `core.Palette`; effects, news lines and every colour the rules pass around use them.
- 5.0.2 (1d, done before 1c): the rule classes no longer draw. Each one's drawing moved word for word into a
  `<Class>Renderer` in the same package (World, Unit, Projectile, Pickup, Effects, Behaviors, Mistral, BossCall, CampHut,
  Weather, Merchants, Phoenix, SpotShrines, AdventureMode, EndlessMode; `GameModeRenderer` dispatches the modes);
  `tile/TileRenderer` holds the chunk cache and tile pictures, told of changed tiles by `TileManager.Listener`.
- 5.0.3 (1c): the rules no longer hold the game window (new: `core/Action`, `core/Input`, `core/Host`,
  `core/Text`, `debug/DevKeys`):
  `core.Host` (tile size, view size, editor flag, map, tracked camera, the player's `core.Input`, `Host.Display` hooks:
  run ended, map loaded); `GameCanvas` makes it (`gc.host`) and is its display. `World.gc`, `TileManager.gc`,
  `Camera.gc` are Hosts now (field name kept). `core.Action` replaces `Keybinds.Action` (defaults stay in
  `Keybinds.defaults`); `KeyHandler extends core.Input`; `core.Text.num` (Gui.num calls it); the minimap left `World`
  (`World.view` slot, `Minimap.of(world)`); DevMode's key checks moved to `debug/DevKeys`; `Hud.draw(g2, world, gc)`.
  Checked: 48/48 pictures and 135/135 fingerprints identical to 5.0.1 (three scenarios), and 49/49 pictures and 114/114
  fingerprints identical to 5.0.2 on Endless runs that end (end and camp screens included).
- What the rules still use that is not core-safe (scan of the compiled classes after 5.0.3, `awtscan.sh`):
  `Merchants` uses `SkyArt.STAND/HOP/PECK/FLAP` (pose numbers: 1e) and `world/WorldBuilder`, `WorldFormat`, `WorldStore`
  use `BufferedImage` / `ImageIO` (1f). Everything else the rules reference (DebugFlags, DevMode, DevSeed, Camera,
  ITrackable, utils lists, FileUtils, tools/BalanceSim, which BotShaman uses for win odds) has no AWT and goes to the core.

## Step 1: what is left, in order
- **1e sprites.** Proposed for step 1 (tell the user): the sprite makers (`PixelSprites`, `SpriteFactory`, `SkyArt`,
  `Assets`, `CampHutRenderer`) stay on the desktop side whole; the core only must not name them. So: move the bird pose
  numbers (`SkyArt.STAND`, `HOP`, `PECK`, `FLAP`) into the rules (for example `Merchants`) and let `SkyArt` read them
  there. The phone-side choice, **(ask)** bake the sprites into a PNG atlas at build time or rewrite the generators on
  int arrays, belongs to the `phone` branch (step 2), not to step 1.
- **1f world building.** `WorldFormat.readOverview/writeOverview`, `WorldStore` (decodes a PNG, builds the overview
  image) and `WorldBuilder` (reads the source picture, debug PNGs) use `BufferedImage`/`ImageIO`. Put the PNG reading and
  writing behind a small core interface (pixels as `int[]` + width + height), the desktop implementing it with ImageIO;
  `TileRenderer.renderOverview` and `Minimap` turn the pixels into a `BufferedImage`. Check: a fresh world built from the
  same picture gives identical region files and overview (hash them), and the bench pictures stay identical.
- **1g Java level.** 22 uses of `getFirst()`/`getLast()` (grep on 2026-12-17): Android has them only from Android 15:
  replace with `get(0)` / `get(size() - 1)` (for a `Deque`: `peekFirst`/`peekLast` or `getFirst` of the Deque interface,
  which Android has had for long; check each type). Same simulation hash expected.
- **1h build check.** Make the build fail if Swing comes back in the rules. Planned: a `core` source set
  (`src/core/java`, the same packages; split packages are fine on the classpath), compiled first without `java.desktop`
  (`--limit-modules java.base` or `--release` plus a module limit), then the desktop set on top. If moving files is too
  disruptive, a Gradle check task scanning the compiled rule classes (like `awtscan.sh`) is the fallback. Then the
  handoff for step 2 (libGDX desktop build on a `phone` branch, timed against Swing).

## The plan, platform by platform
Each platform's specific needs, on top of the shared core. Open points marked **(ask)** are the user's to decide.

### Shared core (step 1, master)
- No `java.awt`, `javax.swing`, `javax.sound`, `java.awt.image` in `game`, `game/bots`, `world` (except the editor);
  the build should fail if one comes back (1h: a Gradle `core` module, or a check task that scans the compiled classes).
- Drawing moved out of the rule classes (1d, 5.0.2); sprites generated at run time with Graphics2D (`PixelSprites`,
  `SpriteFactory`, `SkyArt`, `CampHutRenderer`, `Assets`) stay desktop side in step 1 (1e only cuts the core's last link
  to them); on the `phone` branch they need a platform-free route: **(ask)** bake them into a PNG atlas on desktop at
  build time, or rewrite the generators on a small pixel canvas (int arrays).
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
The scripts are in `build/bench/tmp` (local to this PC: `build/` is not in git). Every test isolates its files with
`-Djn.saves` and `-Duser.home` (the scripts do it).
- Build a snapshot of the working tree: `bash build/bench/tmp/side.sh <snap> <version label>` (to
  `build/bench/snap/<snap>`, never `build/classes`). Give the build under test the **same version label** as the one it
  is compared with (the label is drawn on screen): step 1 snapshots use "5.0.1". Existing: `v501a` (5.0.1), `v502c`
  (5.0.2), `v503a` (5.0.3 work, label 5.0.1).
- Same game: `bash build/bench/tmp/same.sh <snap> <name>` plays the seeded 90 s bench (AJ1 save, full reality, idle in
  zone 4, a picture every 6 game s) and compares the 16 pictures byte for byte and the 45 `[SIM]` fingerprints with
  the 5.0.1 run `shotC`. `bash build/bench/tmp/same2.sh <base snap> <new snap> <name> [flags]` runs both builds at once
  (env `ZONE`, `SEED`): used with `-Djn.autopilot.spot=boss` (next to a boss lair) and `ZONE=1`. Expected every time:
  "frames 16, different 0; fingerprints identical (45); exceptions 0". Two runs of one build give identical pictures.
- Swing left in the rules: `bash build/bench/tmp/awtscan.sh build/bench/snap/<snap>/classes` lists, per rule class,
  the AWT/Swing/ImageIO classes and the desktop classes (window, screens, ui, renderers, sprite makers) it names, read
  from the compiled classes (the JBR has no `jdeps`).
- Every changed line keeps its numbers: read `git diff -U0` (5.0.1 used a perl check over the hunks).
- 0 exceptions in every log; the release jar starts (`java -jar JeuNerveux-<v>.jar` with isolated folders, 25 s).

## Tools for step 1 (build/bench/tmp)
- `mv.pl <Source.java> <Target.java> <SelfType> <member>...` moves methods (all overloads), fields and nested classes
  with their comments into a new or existing class of the same package, word for word; instance methods become static
  with a first parameter `self`. Its header comment says "Desktop drawing of ..." (1d): change it for other uses.
- `fixsym.pl [Target.java:Source.java]...` compiles in a loop and applies the compiler's errors: `self.`/`Class.` before
  moved members, `private` opened to the package, calls redirected to the renderer, missing imports. Check its output:
  it once rewrote words inside a string (`DevKeys`, fixed by hand); read every moved file's diff.
- `unblank.pl <files>` removes lone blank lines a change added; `impsort.pl <files>` puts added imports in order;
  `tidy.pl` only removes unused imports now (its blank-line rule misfired and was taken out).
- Release and commit: `perl build/bench/tmp/mile.pl <M> <version> "<title>" <section.md>` (milestone; next M131),
  `bash build/bench/tmp/rel3.sh <old> <new>` (version, jar from tracked files only: `git add` new files first),
  `bash build/bench/tmp/commit.sh <message file>` (`git add -u`; refuses personal data and `tuning.csv`). Doc edits:
  `build/bench/tmp/subs.pl` `sub1(file, old, new)`.

## User rules to keep
- Ask before pushing (each OK covers only the versions named); ask before deciding anything new; ask before installing
  any SDK (JDK, Android SDK, Xcode tools...) or downloading anything large.
- Use IntelliJ's JBR 21 (`C:/Program Files/JetBrains/IntelliJ IDEA 2025.3/jbr/bin`); no gh CLI, no python (perl, curl).
- Never modify, commit or delete the user's untracked files (`src/main/resources/tuning.csv`, the two PDFs in
  `docs/maps`); never compile into `build/classes`; stop only programs you started.
- Optimisation never changes gameplay. No damage, heal or health numbers on screen without F10. Menus are see-through.
- Gameplay rules that must survive any refactor: a boss never grows stronger after each defeat; in full reality
  (`-Djn.botsMode=real`) rivals are fully simulated; zones 1-2 are the user's balance sandbox (no balance work unasked).
- Bot (autopilot) test runs only when a check needs them, as above.
- Workflow: each step a commit `vX.Y.Z feat|fix: - ...`, a milestone in `MILESTONES.md`, docs (README-LARGE, this file,
  FEATURE-PHONE.md) updated; business rules in `TESTS_METIERS.md` (area PHONE).

## Read next
- `FEATURE-PHONE.md`: the living log, the step list 1a-1h and the inventory.
- `FEATURE-PERFORMANCE.md`: the fps bench and what was learned about drawing (75% of a frame) and the rules (25%).
- `README-LARGE.md`: architecture, save format, controls.
- `src/main/java/com/example/app/GameCanvas.java` (loop, screen size, input), `game/World.java` (update and draw),
  `ui/Gui.java` (colours, fonts, text), `handler/Keybinds.java` (every action).
