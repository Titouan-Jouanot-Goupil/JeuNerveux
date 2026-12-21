# Handoff: JeuNerveux on every platform (from 5.0.0; updated after 5.4.18, 2026-12-21)

A brief for a new Claude session that carries on the port of JeuNerveux to phones and to every desktop. Read it first
("Now" is the current state), then `FEATURE-PHONE.md` (the living log: current step, measures, what worked and what
didn't), then the files under "Read next".

## Starter prompt (copy into the new session)

> Read HANDOFF-PHONE.md first ("Now" is the current state), then FEATURE-PHONE.md. Steps 1, 2 and 5 of the port are done:
> the game is libGDX only since 5.4.0, its rules are the Gradle module core, the sprite code runs at build time only
> (module art), and the built jar has no Swing. Step 3 (Android) waits ("Stay at step 2 for now"). The version is 5.4.18;
> work on the `phone` branch. Settle the open decisions with me before the step that needs them, ask before installing any
> SDK, downloading anything or pushing, keep the game identical for players in the port's steps, measure before and after,
> and commit each step as a milestone.

## Now (2026-12-21, after 5.4.18)
- **Git:** on GitHub `master` and `phone` are the same commit, 5.4.18 (`c346626`): the user said "Yes push and merge to
  Master, then continue working on phone" (2026-12-21), so `phone` was pushed and `master` fast-forwarded to it (from 5.0.8).
  Work goes on on `phone`; merge into `master` again only when the user asks. Ask before each push, naming the versions.
  This update of the handoff is a docs commit after 5.4.18, on `phone` only, not pushed when written.
- **Port:** steps 1, 2 and 5 done (below). Step 3, Android, waits for the user.
- **Since step 2** (one section a version in `MILESTONES.md`, M147-M172):
  - 5.2.9-5.2.10: panels darken only behind their texts; roaming night elites twice as rare.
  - 5.3.0-5.3.4: four standalone editors (world map, UI, balance, tile maps) in the module `editors`; the map editor left the
    game (`FEATURE-EDITORS.md`).
  - 5.4.0: Swing retired ("Retire Swing" below).
  - 5.4.1-5.4.8: a save in any editor shows live in a running debug game; a Play button in each (`FEATURE-LIVE-EDITORS.md`).
  - 5.4.9-5.4.12: the hero panel no longer darkens the whole screen in fullscreen; help inside the editors; health and attack numbers on the
    hero cards with F10 only, no bar.
  - 5.4.13, 5.4.15, 5.4.16, 5.4.18: rivals keep to the zones they earned (#51), no shaman pushed by its own army, no respawn in
    a closed ring of rocks, no rival frozen by a foe or a prey behind a wall (`FEATURE-LIVE-BOTS.md`).
  - 5.4.14: debug speed up to x64; it plays the same run as x1, bit for bit.
  - 5.4.17: the difficulty curve (`FEATURE-DIFFICULTY.md`, Goal 3).
- **Balance, the user's target since 2026-12-21** (rules DIFF-01, TUNE-08): an easy start, every zone harder than the one
  before, rivals beat the dragon in about 24 hours; "The old constraints are gone". 5.4.18 on 36 rivals: 36 beat it, at 18 to
  30 h, median 23.6 h; zone 8 came out 10 minutes shorter than zone 7 (within the +-20 % between sets of games).
- **Waiting for the user:** their play test of #51, of the live editor saves (Play in an editor, then save while playing) and
  of the new curve; #46 (which keys they hold); step 3. The user closes the issues.
- **Open bug, not fixed (found 2026-12-21): two `tuning.csv` stop the build.** `gradlew run` starts the game in `desktop-gdx`,
  so the Tune tab's Save (`Tuning.save`, path `src/main/resources` from the current folder) writes
  `desktop-gdx/src/main/resources/tuning.csv` (header only today), beside the user's `src/main/resources/tuning.csv`. Both
  folders are desktop-gdx's resources, so the next `gradlew run` (an editor's Play too) or `gameJar` in the project fails: "Entry tuning.csv is a
  duplicate" (checked in a copy: fails with both files, passes with one). `rel3.sh` is not touched (tracked files only). To
  do: `Tuning.save` must write to the root's folder; `LiveFiles.resources()` cannot give it as it is, since desktop-gdx has a
  `src/main/resources` of its own (the fonts) and it is found first. Which file to keep is the user's choice (both are theirs).
- **Same cause, read in the code, not run:** `LiveArt.artClasspath` uses `LiveFiles.resources()`, so in a game started by
  `gradlew run` it looks for `desktop-gdx/art`, which does not exist: a species' new looks would wait for the next start.
- **The auto tune still skips zones 1-2 in the code** (`Tuning.SANDBOX_ZONES`, used by `BalanceSim`), though TUNE-08 now allows
  them; 5.4.17 set their pace with `Progression.ZONE_STEPS` and `AnimalType.GUARD_POWER`, not with a tune. Change it before
  the next tune the user asks for.

## Issues #45-#50: done in 5.2.7 and 5.2.8 but #46 (2026-12-18)
The user: "Stay at step 2 for now. I added new issues". Fixed on `phone` in 5.2.7 (the menus and screens are core, so one
fix serves both builds); the user closes issues themselves. Rule kept: no damage, heal or health number without F10.
- **#45 F10 eats the next key**: confirmed with real key presses (java.awt.Robot through Windows): after F10 the next key
  down never reached the Swing game (Windows' menu mode). Fixed: `KeyHandler` consumes F10's key events, so AWT does not
  hand them to Windows. libGDX never had it (GLFW turns the menu key off).
- **#46 H while walking**: not reproduced on 5.2.6 or 5.2.7, Swing or libGDX: H opens the hero panel while holding Z, Z+D,
  Up, Q+S, Z auto-repeating, Q after F10. Open: asked the user to retry with 5.2.7 and say which keys they hold (a
  keyboard that cannot take H with two walking keys held would do it; Robot does not test the keyboard itself).
- **#47, #48, #49**: read two ways; the user chose "Seen at the hut": at a camp hut the leaderboard (L, pause menu) opens
  for everyone and the bestiary shows its army columns (health, damage once tamed); away from a hut the leaderboard needs
  F12 or F10 on (`DevMode.inUse()`: gradlew run always unlocks the debug mode) and the army columns need F10. The L key
  is listed in Controls for everyone ("Rival shamans (at a camp hut)").
- Tools in `build/bench/tmp/k45`: `probe.sh` (Swing) and `GdxKeyProbe` send real keys, so every game window of the
  user must be closed first (a first run typed into the user's fullscreen game); `hut.sh` / `ghut.sh` picture the
  bestiary, leaderboard, pause menu and controls away from and at a hut and print the leaderboard's state.
- **#50 main menu font (5.2.8)**: the title screen's buttons are as wide as their widest label needs, so libGDX draws
  them in one size; Swing unchanged. The pause menu (Controls, Achievements, Rival shamans) keeps its mixed sizes on libGDX
  (the user: "No need to change the pause menu").
- `gradlew run` ran both games in turn then; since 5.4.0 there is one game, desktop-gdx's.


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

## The port step by step (5.0.0-5.2.6, as written then; the current state is "Now" above)
- **5.1.0 (step 2a, `phone` branch):** the world's renderers (World, Unit, Projectile, Pickup, Effects,
  Behaviors, Mistral, BossCall, Weather, Merchants, Phoenix, SpotShrines, AdventureMode, GameModeRenderer) draw through
  `core.Gfx` (Java2D-like: colour, stroke, alpha, shapes, text, sprites; `drawTiles` is the platform's) and take sprites
  from `core.Art` (`core.Sprite`: size + the platform's image); `core.Ui` has the shadowed text. Desktop: `ui.AwtGfx`
  (Graphics2D), `ui.AwtArt` (the sprite makers). The modes' HUD moved word for word to `game.ModeHud` (desktop, with the
  menus later); `EndlessModeRenderer` is gone (its HUD is in ModeHud). checkCore now includes the renderers. Checked: same game as 5.0.1 on the seeded bench (idle in zone 4, next to a boss lair, idle in zone 1: 48/48 pictures, 135/135 fingerprints) and on Endless runs that end (49/49 pictures, 114/114 fingerprints), 0 exceptions; fps bench 988 (5.0.1) against 972 (5.1.0), two runs each, within noise.
- **5.1.1 (step 2b, `phone`):** the rules are the Gradle module `core` (`settings.gradle`, `core/build.gradle`,
  91 files moved with `git mv` under `core/src/main/java`, same packages, no content change); `core` compiles with
  `--limit-modules java.base`; the root project is the Swing desktop game (`implementation project(':core')`, its jar
  holds both); `checkCore` now just runs `:core:compileJava`. Resources stay in `src/main/resources` (the user's
  untracked tuning.csv is there). Checked: javac's classes of the moved tree byte for byte equal to 5.1.0's (220 files); the Gradle jar has 5.1.0's 319 entries, all equal but version.properties; checkCore passes, and fails (in a copy) with an AWT import or a desktop class in World; the jar starts. IntelliJ: reload the Gradle project to see the `core` module.
  The local scripts `side.sh`, `rel3.sh`, `strlit.pl` and `fixsym.pl` read `core/src/main/java` too.
- **5.2.0 (step 2, first libGDX milestone, `phone`):** module `desktop-gdx` (libGDX 1.14.2, LWJGL3; it depends on
  `core` and, until the sprite atlas, on the Swing project for the sprite makers, tile pictures, AwtPng and DevTools):
  `GdxMain` (window 768 x 576, headless AWT, `jn.fps` cap, exits after the window), `GdxGame` (GameCanvas's loop and
  order; title world, Enter starts an Adventure run, close saves it; no HUD, menus, sound, map editor), `GdxGfx` (every
  `core.Gfx` call: shapes as triangles on the white texel, radial night light as rings, scissor for partial gradients,
  strokes with Java2D's half-pixel pen offset), `GdxPages`, `GdxArt`, `GdxTiles`, `GdxFonts` (Press Start 2P, OFL, in
  `desktop-gdx/src/main/resources/fonts` with OFL.txt), `GdxInput` (default keys only), `GdxBench`. Checked: the libGDX bench plays the Swing bench's games: seed 1, idle in zone 4, next to a boss lair and idle in zone 1, 135/135 `[SIM]` fingerprints identical to Swing (5.1.0), uncapped too, and an Endless run at night 7/7; 0 exceptions; the pictures match Swing's world (tiles, sprites, shapes, night light, texts on the same baselines) but the HUD, not drawn yet; fps bench uncapped, two runs each: libGDX 1 815 and 1 811, Swing 982 and 945 (libGDX draws no HUD yet: the fair comparison waits for it), a frame in 2 draw calls.
- **5.2.1 (step 2, the HUD, `phone`):** the user: "Start the HUD". `Hud`, `ModeHud`, `Minimap` are core (git
  mv) and draw through `core.Gfx`; `core.Ui` has Gui's HUD helpers (panel, bar, button, fit, fitting, colours); `Gfx` got
  clipRect/getClip/setClip, drawImage scaled and with a source rectangle, stringWidth(font, text), ascent, descent,
  overview(tiles); `Art` got picture(Pixels, opaque), repaint, forget; `Input` got a Pointer (desktop: GameCanvas wires
  the mouse handlers into it). PlayScreen calls `Hud.draw(gfx, world)` and `ModeHud.drawHud(mode, gfx)`. libGDX:
  GdxGame draws the HUD, the game speed line and the end title, takes the HUD's keys (PlayScreen's: R, M, zoom keys,
  wheel, drag); GdxInput reads the mouse; GdxArt keeps big pictures in their own texture (freed when the world goes);
  GdxBench takes `jn.autopilot.clicks`. Checked: Swing draws the same pictures as 5.2.0 byte for byte: seed 1, idle in zone 4, next to a boss lair, idle in zone 1 (48/48 pictures, 135/135 fingerprints), the world map opened, zoomed, dragged, closed, the rivals button clicked (26/26, 45/45), Endless runs that end (49/49, 114/114) and Endless idle; libGDX plays the same games with the HUD (135/135 fingerprints identical to Swing, the world map run 45/45); 0 exceptions; core builds with Java's base module only; string literals as 5.2.0 but three split or shared ones; fps bench uncapped, two runs each, both with their HUD: libGDX 1 594 and 1 488 fps against Swing 576 and 551 (Swing 5.2.0 the same hour: 580 and 547, so the HUD on Gfx costs Swing nothing; the machine was slower than for 5.2.0's measure); capped at 60 fps, the worst frame of a second is 3.1 ms on libGDX (median) against 6.1 ms on Swing, the worst second 24.4 ms against 21.5 ms (the same world update spikes); libGDX 5 draw calls a frame.
- **5.2.2 (keys and mouse, `phone`):** the user: "Continue until step 2 (computer with libgdx) is finished"
  and, for shipping, "Only a jar for now". `handler.Keyboard`, `handler.Mouse`, `handler.Keybinds`, `core.Keys` are core
  (Java's key codes); the desktop's handlers feed them; libGDX's `GdxInput` too (GLFW key callback, layout-aware codes).
  Checked: Swing draws the same pictures as 5.2.1 byte for byte (idle in zone 4: 16/16 pictures, 45/45 fingerprints; the world map script with keys, drag and a click: 26/26, 45/45; Endless runs that end: 49/49, 114/114); the core's 117 key codes and English names equal Java's KeyEvent (a check program); libGDX plays the world map script as Swing does (45/45 fingerprints), its keys injected by their Java codes; on this PC's AZERTY layout the libGDX keys come out as AWT's (the key that writes M is M, A is A, the number row 1-0, the pad's + Num +); core builds with Java's base module only.
- **5.2.3 (menus and screens, `phone`):** every screen and panel and the autopilot are core and draw through
  `core.Gfx`; `screen/App` is the game both builds run (Swing: `GameCanvas.Game`; libGDX: `GdxGame.Game`); `ui.Gui` and
  `GdxBench` are gone; texts that do not fit the pixel font give way (`Ui.textFit`, `Ui.textCenteredFit`, buttons).
  Checked: Swing draws the same pictures as 5.2.2 byte for byte: the title with clicks (9/9), the save slots with the rival picker and the delete dialog (7/7), the camp screen (2/2), idle in zone 4 (16/16 pictures, 45/45 fingerprints), the world map script (26/26, 45/45), Endless runs that end (49/49, 114/114), and 23 menus drawn over a frozen seeded world (pause, controls, achievements, camp, heroes, bestiary, shop, talk, leaderboard, run end, the 10 debug tabs) equal but for live values (FPS, worst frame, heap, the log's last line); libGDX plays the same games as Swing (45/45, 45/45, 114/114 fingerprints) and draws the same menus, every text inside its panel; 0 exceptions; core builds with Java's base module only; every string literal as 5.2.2's but Gui's gone font name and the new monospace family.
- **5.2.4 (sprite atlas, `phone`):** `tools.AtlasBake` bakes every picture at build time (desktop-gdx's
  `bakeAtlas` task); `GdxArt` and `GdxTiles` draw from it, `GdxPng` reads the rules' PNG files; desktop-gdx no longer
  depends on the Swing project at run time (Android can use the same atlas). Checked: libGDX with the atlas draws what 5.2.3's libGDX drew with the sprite makers, byte for byte: idle in zone 4 (16/16 pictures) and the world map script (26/26) but the version text, the title with clicks (9/9 but the version), 23 menus (equal but live FPS, worst frame and heap), Endless runs that end (37/49 equal, the other 12 differ only by rows of the minimap: its small overview, enlarged by a non-whole factor, rounds a few rows the other way since it sits elsewhere in the texture page); fingerprints identical to Swing (45/45, 45/45, 114/114); no size missing from the atlas, 0 exceptions; a size the atlas lacks is drawn from the nearest baked one (checked); libGDX reads the rules' PNG files (world.png, the two world overviews) as ImageIO does and writes them back the same; Swing draws the same pictures as 5.2.2 byte for byte (title 9/9, zone 4 16/16, world map 26/26, Endless 49/49; the overview colours now from the core's table, 12/12 equal); the libGDX build runs without the Swing project (58 jars, none of it), core builds with Java's base module only.
- **5.2.5 (sound, `phone`):** the only sound is the music: `Chiptune` is core, Swing's `Sound` keeps its Clip,
  libGDX's `GdxMusic` plays the same samples with an AudioDevice (N stops and starts it). Checked: the theme's samples are the same (1 282 910 bytes, same SHA-256 as 5.2.4's) and so is its WAV file; libGDX plays it from the start, N stops and starts it again, the device takes the samples at playing speed; Swing draws the same pictures as 5.2.2 byte for byte (title 9/9, zone 4 16/16 pictures, 45/45 fingerprints) and plays its music; 0 exceptions; core builds with Java's base module only.
- **5.2.6 (step 2 done, `phone`):** F11 and `-Djn.fullscreen=true` on libGDX (frame buffer at the game's size,
  scaled with black bars as on Swing; the mouse taken back), `gradlew :desktop-gdx:gdxJar` builds the runnable jar
  `desktop-gdx/build/libs/JeuNerveux-gdx-<version>.jar` (about 20 MB, Windows, Linux and macOS natives; the user: "Build
  output only", so it is not kept in git and `rel3.sh` still releases the Swing jar alone). Checked: F11 goes to fullscreen (1920 x 1080 here: the game at 1440 x 1080, centred, black bars, the right way up) and back to the window, and the game plays on with the same fingerprints as without F11; the windowed pictures are those of 5.2.4's libGDX build but the version number (zone 4 16/16, world map 26/26, title 9/9); the jar (19.6 MB, 3 024 files) starts with plain `java -jar` from an empty folder, unpacks its natives, plays the music, and its seeded bench gives the installed build's fingerprints; 0 exceptions; Swing unchanged (no Swing file changed). Then the fps bench (AJ1, seed 1, idle in zone 4, 90 game s, both with HUD and minimap): uncapped, libGDX 1 297, 1 331, 1 454 and 1 588 fps against Swing 694 and 686, about twice; capped at 60 as players play, worst frame a second median 2.5 ms against Swing's 5.3 ms (99th percentile 17.9 against 20.3 ms); the same fingerprint at t=90 in every run.
  Next came the issues ("Issues #45-#50" above), the editors and Swing's retirement; step 3, Android, waits (the user: "Stay at step 2 for
  now"; then "Android (step 3)" below: every **(ask)** there first; installing the Android SDK needs the user's OK). Step 2 items: (1) the menus and screens: done in 5.2.3. libGDX: 5 draw calls a frame with the HUD (letters, sprites, tiles and shapes in one texture page). (2) The sprite atlas: done in 5.2.4. (3) Sound: done in 5.2.5.
  (4) Keys: done in 5.2.2. (5) The libGDX build as a runnable jar (the user: "Only a jar for now"): done in 5.2.6.
- **Pushes so far** (the current state is under "Now"): master up to 5.0.8 (`a27d961`) and `phone` up to 5.2.6 (`288edba`,
  5.1.0-5.2.6), pushed 2026-12-18 on the user's "Push both" (earlier: 5.0.1-5.0.7 on "Push all seven"). `phone` pushed up to 5.2.7
  (`cd702cc`) on the user's "Yes push", then up to 5.2.8 (`ddeadb4`) on "Push 5.2.8" (2026-12-19), then up to 5.4.8
  (`016b2bc`: 5.2.9-5.4.8, the editors, Swing retired, live editor saves) on "Push them" (2026-12-20), then up to 5.4.10
  (`464400f`: the fullscreen shadow fix, help inside the editors) on "Push" (2026-12-20), then up to 5.4.13
  (`b1db2c2`: the hero panel numbers with F10, rivals keep to their zones, #51) on "Push them" (2026-12-21). Then up to 5.4.16
  (the 5.4.16 commit: debug speed x64, no shaman pushed by its own army, rival respawns only where they can walk out, a rival leaves a
  fight that hurts nobody) on "Fix it and push them" (2026-12-21), then up to 5.4.17 (`777d99e`: the difficulty curve, the dragon at
  about 24 hours, each zone longer) on "push then fix" (2026-12-21), then `phone` and `master` up to 5.4.18 (`c346626`: no rival frozen
  by a foe or a prey behind a wall) on "Yes push and merge to Master, then continue working on phone" (2026-12-21). Push later
  versions only after the user says so for the versions named.
- **The user's orders for step 1:** "Do every step of step 1 and commit every time", "Continue and keep the handoff
  updated" (and earlier: "As long as the game is the same as before its fine"). Steps 1 and 2 are done.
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
- 5.0.4 (1e): the rules no longer name a sprite maker: the birds' ground poses are `Merchants.STAND/PECK/HOP/FLAP`
  (`SkyArt` reads them). The sprite makers stay on the desktop side. Main bench identical to 5.0.1.
- 5.0.5 (1f): world pictures are `core.Pixels` (size, `int[]` colours); PNG files are the platform's (`Pixels.png`,
  the desktop's `ui.AwtPng` with ImageIO, set in `Main`; a command that set none, like `world.WorldBuilder`, looks it up
  by name). Worlds built by 5.0.4 and 5.0.5 from the same picture: identical files (by the command with debug pictures,
  and in game from fresh saves) but the date line of world.properties; three bench scenarios identical to 5.0.1.
- 5.0.6 (1g): the core's Java 21 list calls (`getFirst`, `getLast`, `removeFirst`, `removeLast`, `addFirst` on Lists, 25)
  written the classic way; `World.events` (an ArrayDeque) kept. Same games and same balance simulator output. Other
  newer Java calls left in the core for the minSdk decision: FEATURE-PHONE.md, step 1g.
- 5.0.7 (1h): `gradlew checkCore` (build.gradle) compiles the 73 core files alone with `--limit-modules java.base`; the
  `classes` task depends on it, so every build, run and jar fails if a rule file uses Swing, AWT or a desktop class
  (tested in a copy: clean passes; an AWT import or a `GameCanvas` field in `World` fails). Its include/exclude list in
  build.gradle is exactly the core (checked against the class closure: `closure.pl`).
- After 5.0.5, `awtscan.sh` finds no AWT, Swing or ImageIO name and no desktop class in the compiled rules (game,
  game/bots, world, tile, core; renderers and display classes aside). Everything else the rules reference (DebugFlags, DevMode, DevSeed, Camera,
  ITrackable, utils lists, FileUtils, tools/BalanceSim, which BotShaman uses for win odds) has no AWT and goes to the core.

## Step 1: done (5.0.0-5.0.7)
1a colours, 1b fonts, 1d drawing, 1c window and keys, 1e sprite makers, 1f world pictures, 1g Java level, 1h build
check: see "The port step by step" and FEATURE-PHONE.md.

## Step 2: first moves (the `phone` branch)
**Answered 2026-12-18** (the user): the `phone` branch exists (from 5.0.8); libGDX may be downloaded from Maven Central when
the libGDX window step comes; font: **a pixel font** (free licence, e.g. Press Start 2P, OFL: text gets wider, check
every panel); sprites: "pick the best optimisation" = **a PNG atlas baked at build time** (textures uploaded once, no
sprite building at run time on phones). Uncommitted work found on `phone` (core.Gfx, Art, Sprite, Ui, ui.AwtGfx,
AwtArt, ModeHud: the renderers draw through `core.Gfx` so one set serves Swing and libGDX): the user chose "Finish it":
checked and committed as 5.1.0. Note: an earlier session the same day had already asked these questions (answers in
TESTS_METIERS.md PHONE-05 to PHONE-07: "Branch and download", "Font: pick one that is close to the used one", "Sprites:
pick the method that gives the best performances"); the pixel font replaces the close font (confirmed by the user after 5.2.0: "Keep the pixel font").

Ask the user first, in one message:
- OK to create the branch `phone` (from master) and to let Gradle download libGDX (Maven Central: gdx, the LWJGL3
  backend, gdx-freetype, their natives): a download, the user's rule says ask.
- **(ask)** the font for libGDX (a free-licence TTF, for example from Google Fonts), needed before any menu.
- **(ask)** the sprites route (a PNG atlas baked at build time, or the makers rewritten on a pixel canvas); the first
  milestone can do without it (below).

Then, on `phone`:
1. DONE 5.1.1, with one change to the plan: the root project stays the Swing desktop (no `desktop-swing` folder), so
   the user's untracked files, the bench scripts and master merges keep their paths; `desktop-gdx` comes with item 2.
   Planned: Gradle multi-project: `core` (the 73 files of build.gradle's `checkCore` list, moved with `git mv` in a commit that
   changes no content, so git follows the renames and master merges stay possible), `desktop-swing` (today's game, the
   rest of `src/main`), `desktop-gdx` (new). `core` compiles with `--limit-modules java.base` (what checkCore does).
2. First milestone, world only: a libGDX window draws a running `World` (tiles by chunks, units, shots, effects, night)
   from the core, no menus. Plug-in points: `core.Host` (tile and view size; `Input` filled from libGDX input;
   `Host.Display`), `Rgb.platform` / `TextStyle` caches (libGDX Color, BitmapFont), `TileManager.Listener` (a libGDX tile
   renderer), `Pixels.png` (desktop-gdx may keep `ui.AwtPng`; phones: libGDX Pixmap). Sprites for this milestone: the
   desktop's makers can still be used on desktop-gdx (BufferedImage to PNG bytes to Texture, once), the atlas comes later.
3. The loop: GameCanvas does one fixed step of 1/60 s a frame (`GameCanvas.STEP`; `jn.speed` N steps; frames capped at
   60, `jn.fps=0` uncaps them and game time then runs faster than the clock), keys latched once a frame
   (`KeyHandler.beginFrame`). libGDX's `render()` must step the world the same way, so a seeded run gives the same
   `[SIM]` fingerprints on both desktops: that is the "same game" check of step 2.
4. Speed (decision 4): the fps bench (`fps.sh`: AJ1 save, seed 1, idle in zone 4, full reality) against the same scene on
   desktop-gdx; FEATURE-PERFORMANCE.md has Swing's numbers (about 685 fps windowed since 4.20.58).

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
  with `AudioDevice.writeSamples` on every platform (done on the desktop in 5.2.5: `GdxMusic`).
- Threads: the game loop (`GameCanvas`, thread "game-loop") becomes libGDX's `render()`; `RegionTiles` loads regions on a
  background thread (fine on desktop and Android; not on the web).
- Java level: Android has `getFirst`/`getLast` only from Android 15 (26 uses: replace with `get(0)` / `get(size - 1)`).
  New core code avoids newer syntax where it costs nothing (5.0.0's `Rgb.equals` is written the classic way).

### Windows, Linux, macOS (step 2, `phone` branch)
- libGDX LWJGL3 backend (OpenGL), Java 21 is fine. Same world, same save folder.
- Fonts: the game uses the logical font "Dialog" (`core.TextStyle`; "Arial" went with the old map editor, 5.3.4), which libGDX
  does not have: ship one TTF through the gdx-freetype extension. **(ask)** which font (a free licence one, for example
  from Google Fonts); text widths change, so every panel must be checked for cut text.
- Menus and panels (33 files in `screen` and `ui`) are Swing Graphics2D drawing at a fixed 768 x 576: redraw them with
  libGDX (shapes, sprites, fonts), the same layouts first.
- Speed: run the fps bench (same save, same seed) on the libGDX build and on Swing; libGDX must not be slower (decision 4).
  Pitfalls: sprites must be textures uploaded once (no per-frame image building), shapes, text and sprites batched in
  as few switches as possible, see-through overlays drawn as textures.
- Packaging: `jpackage` (in the JDK) or Construo/Packr bundle a Java runtime, so players need no Java installed.
  **(ask)** whether to ship installers or a zip per system (5.2.6: "Only a jar for now", built on demand). macOS: LWJGL3
  needs `-XstartOnFirstThread`, or GLFW's library for other threads (`useGlfwAsync()`, what the jar uses since 5.2.6,
  untested); outside the App Store, an app without Apple notarization warns at first launch.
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

### Retire Swing (step 5): done in 5.4.0
- The user (2026-12-19): "As long as the built game hasn't swing in it its fine", "The game without swing at the end is the
  only restriction, building the game with swing is fine as long as swing is not needed with the built jar".
- Done: the Swing window, loop, Java2D drawing, AWT handlers and Java Sound music deleted; the sprite code (sprite makers,
  `TileRenderer`, AWT dev tools, `AwtColor`, `AwtPng`) is the build-time module `art` (desktop-gdx's `bakeAtlas` runs it);
  `gradlew run` and `gradlew gameJar` (`JeuNerveux-<version>.jar` at the root, ignored by git: "Jar outside git") are the
  libGDX game; desktop-gdx compiles with `--limit-modules java.base` and `gameJar` deletes a jar whose classes of ours name
  Swing, AWT, ImageIO or Java Sound. `core.Pixels.png()` finds `GdxPng` for commands run from the jar (WorldBuilder, the
  world map editor's check), which loads libGDX's natives itself.
- Checks from now on are libGDX against libGDX: `gside.sh`, `gmenu3.sh`, `gfps.sh` (the Swing scripts `side.sh`,
  `same2.sh`, `menu3.sh` no longer apply).

## How to check a step
**Since 5.4.0 (one game, libGDX):** `gside.sh <snap>` builds a snapshot from a copy of the working tree, `gfps.sh` plays the
seeded bench (compare its `[SIM]` lines with the last version's), `gmenu3.sh` pictures the menus, `spd.sh` compares speeds.
Rivals and pace: `build/bench/i51/dragon2.sh <snap> <HH:MM> <seeds>` (new games from zone 1 to the dragon, x64; 12 seeds take
about 2 h), then `build/bench/i51/pace.sh <logs>` (minutes a zone against the 24-hour target). The items below that name
`side.sh`, `same.sh`, `same2.sh` or a Swing run are how steps 1 and 2 were checked.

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
- No Swing in the rules: `.\gradlew.bat checkCore` (every build runs it; `rel3.sh` builds the jar through it).
- libGDX build (5.2.0): `bash build/bench/tmp/gside.sh <snap>` builds desktop-gdx from a copy of the working tree into
  `build/bench/snap/<snap>-gdx/lib` (`installDist`); `bash build/bench/tmp/gfps.sh <snap> <name> <s> [flags]` runs it
  with fps.sh's flags (same save, seed, bench); compare its `[SIM]` lines with a Swing run's (`shotC`, `g510bossb`,
  `g510z1b`: 45 each). `build/bench/gdx-compare` has side-by-side pictures (Swing top, libGDX bottom).
- HUD (5.2.1): a snapshot of the last commit for the Swing side (`git archive HEAD src core`, javac, same version label:
  `b520`), then `same2.sh b520 <new> <name>` on the three scenarios, Endless (`SEC=240 ... -Djn.mode=endless -Djn.god=false
  -Djn.autopilot.mode=play`) and the world map script
  `-Djn.autopilot.clicks=10:key=M;12:key=EQUALS;14:key=EQUALS;16:drag=300,300,360,330;18:key=MINUS;20:key=M;22:key=M;24:80,508;26:400,300;28:key=R`
  (the libGDX bench takes it too: compare with the Swing run's `[SIM]`). `perl build/bench/tmp/strlitwt.pl` lists the
  working tree's string literals (strlit.pl's, before a commit).
- Strings unchanged by a code move: `perl build/bench/tmp/strlit.pl <commit>` lists every string literal; diff two commits
  (found 5.0.2's "self run ends", fixed 5.0.8).
- 0 exceptions in every log; the release jar starts (`java -jar JeuNerveux-<v>.jar` with isolated folders, 25 s).

## Tools for step 1 (build/bench/tmp)
- `mv.pl <Source.java> <Target.java> <SelfType> <member>...` moves methods (all overloads), fields and nested classes
  with their comments into a new or existing class of the same package, word for word; instance methods become static
  with a first parameter `self`. Its header comment says "Desktop drawing of ..." (1d): change it for other uses.
- `fixsym.pl [Target.java:Source.java]...` compiles in a loop and applies the compiler's errors: `self.`/`Class.` before
  moved members, `private` opened to the package, calls redirected to the renderer, missing imports. Check its output:
  it once rewrote words inside a string (`DevKeys`, fixed by hand); read every moved file's diff.
- `closure.pl <classes dir> <seed classes>` lists the project classes the rules reach and any AWT name they use;
  `bsim2.sh <snapA> <snapB> <name> <BalanceSim args>` runs the balance simulator on two snapshots (scratch folder) and
  compares the output.
- `unblank.pl <files>` removes lone blank lines a change added; `impsort.pl <files>` puts added imports in order;
  `tidy.pl` only removes unused imports now (its blank-line rule misfired and was taken out).
- Release and commit: `perl build/bench/tmp/mile.pl <M> <version> "<title>" <section.md>` (milestone; next M173),
  `bash build/bench/tmp/rel3.sh <old> <new>` (version, jar from tracked files only: `git add` new files first),
  `bash build/bench/tmp/commit.sh <message file>` (`git add -u`; refuses personal data and `tuning.csv`). Doc edits:
  `build/bench/tmp/subs.pl` `sub1(file, old, new)`.

## User rules to keep
- Ask before pushing (each OK covers only the versions named); ask before deciding anything new; ask before installing
  any SDK (JDK, Android SDK, Xcode tools...) or downloading anything large.
- Use IntelliJ's JBR 21 (`C:/Program Files/JetBrains/IntelliJ IDEA 2025.3/jbr/bin`); no gh CLI, no python (perl, curl).
- Never modify, commit or delete the user's untracked files (`tuning.csv` in `src/main/resources` and in
  `desktop-gdx/src/main/resources`, the two PDFs in `docs/maps`); never compile into `build/classes` (`gradlew classes`, `run` or `jar` in the project do: build in a copy, as `rel3.sh` does in
  `build/bench/relsrc`); stop only programs you started.
- Optimisation never changes gameplay. No damage, heal or health numbers on screen without F10. Menus are see-through.
- Gameplay rules that must survive any refactor: a boss never grows stronger after each defeat; in full reality
  (`-Djn.botsMode=real`) rivals are fully simulated. No balance work unasked; when asked, any
  zone may be tuned: zones 1-2 are no longer the user's sandbox (2026-12-21, "Balance" under "Now").
- Bot (autopilot) test runs only when a check needs them, as above.
- Workflow: each step a commit `vX.Y.Z feat|fix: - ...`, a milestone in `MILESTONES.md`, docs (README-LARGE, this file,
  FEATURE-PHONE.md) updated; business rules in `TESTS_METIERS.md` (area PHONE).

## Read next
- `FEATURE-PHONE.md`: the living log, the step list 1a-1h and the inventory.
- `FEATURE-PERFORMANCE.md`: the fps bench and what was learned about drawing (75% of a frame) and the rules (25%).
- `README-LARGE.md`: architecture, save format, controls.
- By subject: `FEATURE-LIVE-BOTS.md` (rivals), `FEATURE-DIFFICULTY.md` (the curve), `FEATURE-EDITORS.md` and
  `FEATURE-LIVE-EDITORS.md` (the editors).
- In `core/src/main/java/com/example/app`: `screen/App.java` (the loop's step, screens), `game/World.java` (the world's
  update), `core/Ui.java` (colours, texts, panels), `handler/Keybinds.java` (every action), `game/bots/BotBrain.java` (rivals).
- In `desktop-gdx/src/main/java/com/example/app/gdx`: `GdxGame.java` (the window's game), `GdxGfx.java` (the drawing).
