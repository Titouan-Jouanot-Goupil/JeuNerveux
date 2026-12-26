# FEATURE-PHONE

## Goal
Port JeuNerveux to phones (Android, then iPhone) with the widest compatibility, one codebase for Windows, Linux, macOS
and phones: libGDX (Java, OpenGL ES; desktop, Android, iOS through RoboVM/MobiVM, web optionally).
- The user, 2026-12-17: "What would be the best straregy to port the game to phone with best compatibility ? Also should
  a new branch be made ?", "is there an architecture compatible with both linux, Windows and phone ?", "will libGDX be as
  efficient as spring (the game not slower ?)", then "You can start step 1 (we will go to version 5.0.0 because we change
  the lib)".
- Constraints: the game stays identical for players at every step (rules, pace, balance; optimisation never changes
  gameplay); the libGDX build must not be slower than Swing (to be measured on the fps bench).
- Done: the same game on desktop (libGDX), Android and iPhone, touch controls, Swing retired.
- Then the user: "If the plan is not enough you will write a handoff to make the compatibility for evry platformes too":
  `HANDOFF-PHONE.md` (platform by platform needs and the user's open decisions).

## Current state
- 2026-12-17: step 1 started on master. 5.0.0 = step 1a (own colour type `core.Rgb`; `Personality` and `AnimalType` no
  longer use Swing), pushed. 5.0.1 = step 1b (the user: "Go for it. As long as the game is the same as before its fine"):
  effects, news lines, rival, flock, projectile and side colours, effect fonts. Then the user: "Do every step of step 1 and
  commit every time": 5.0.2 = step 1d (drawing out of the rule classes; done before 1c, since the drawing is what uses the
  window's screen size most). 5.0.3 = step 1c (the rules no longer hold the window, keys or screens). 5.0.4 = step
  1e (the rules no longer name a sprite maker). 5.0.5 = step 1f (world pictures as core pixels: no Swing left in the
  rules' compiled classes). 5.0.6 = step 1g (no Java 21 list calls in the core). 5.0.7 = step 1h (`gradlew checkCore`: the
  build fails if a rule file uses Swing, AWT or a desktop class). **Step 1 is done.** Next: step 2 on a `phone`
  branch, after the user's answers (docs/archive/HANDOFF-PHONE-STEPS-1-2.md, "Step 2: first moves").
- 2026-12-18, step 2 on `phone`: the user answered (libGDX download allowed when needed; a pixel font; sprites "pick
  the best optimisation": a PNG atlas baked at build time). 5.1.0 = 2a: the world's renderers draw through `core.Gfx`
  (`ui.AwtGfx` on Swing) and take sprites from `core.Art` (`ui.AwtArt`): one set of renderers for Swing and libGDX; they
  are core now (checkCore). Checked: same game as 5.0.1 on the seeded bench (idle in zone 4, next to a boss lair, idle in zone 1: 48/48 pictures, 135/135 fingerprints) and on Endless runs that end (49/49 pictures, 114/114 fingerprints), 0 exceptions; fps bench 988 (5.0.1) against 972 (5.1.0), two runs each, within noise. 5.1.1 = 2b: the rules are the Gradle
  module `core` (91 files moved with `git mv`, no content change; the root stays the Swing desktop; resources stay at the
  root). Checked: javac's classes of the moved tree byte for byte equal to 5.1.0's (220 files); the Gradle jar has 5.1.0's 319 entries, all equal but version.properties; checkCore passes, and fails (in a copy) with an AWT import or a desktop class in World; the jar starts. Next: the
  libGDX window (a `Gfx` and `Art` on libGDX, the tiles, the 1/60 s loop with the same `[SIM]` fingerprints).
- 5.2.0 = step 2, first libGDX milestone (the user: "Start the libGDX window"): module `desktop-gdx` (libGDX 1.14.2,
  LWJGL3): `GdxGame` (GameCanvas's loop: fixed 1/60 s steps, the title world then a run, Enter plays the current slot,
  closing keeps the run), `GdxGfx` (core.Gfx with OpenGL), `GdxPages` (shared textures), `GdxArt` and `GdxTiles` (the
  desktop's pictures, uploaded once), `GdxFonts` (Press Start 2P, OFL, downloaded with the user's font choice),
  `GdxInput` (default keys), `GdxBench` (the autopilot's idle bench). Checked: the libGDX bench plays the Swing bench's games: seed 1, idle in zone 4, next to a boss lair and idle in zone 1, 135/135 `[SIM]` fingerprints identical to Swing (5.1.0), uncapped too, and an Endless run at night 7/7; 0 exceptions; the pictures match Swing's world (tiles, sprites, shapes, night light, texts on the same baselines) but the HUD, not drawn yet; fps bench uncapped, two runs each: libGDX 1 815 and 1 811, Swing 982 and 945 (libGDX draws no HUD yet: the fair comparison waits for it), a frame in 2 draw calls. Next: the HUD and menus on Gfx (shared
  by both builds), then the sprite atlas, sound, the keyboard layout (GLFW keys are physical places).
- 5.2.1 = step 2, the HUD (the user: "Start the HUD"): `Hud`, `ModeHud`, `Minimap` moved to core (git mv) and drawn
  through `core.Gfx` (new: clip, scaled pictures, font metrics, the map's overview), `core.Art` (pictures of pixels,
  repainted in part for the fog), `core.Input.Pointer` (the mouse), `core.Ui` (Gui's panel, bar, button, fit, colours).
  libGDX draws the HUD, takes its keys and the mouse, and its bench takes scripted keys and clicks. Checked: Swing draws the same pictures as 5.2.0 byte for byte: seed 1, idle in zone 4, next to a boss lair, idle in zone 1 (48/48 pictures, 135/135 fingerprints), the world map opened, zoomed, dragged, closed, the rivals button clicked (26/26, 45/45), Endless runs that end (49/49, 114/114) and Endless idle; libGDX plays the same games with the HUD (135/135 fingerprints identical to Swing, the world map run 45/45); 0 exceptions; core builds with Java's base module only; string literals as 5.2.0 but three split or shared ones; fps bench uncapped, two runs each, both with their HUD: libGDX 1 594 and 1 488 fps against Swing 576 and 551 (Swing 5.2.0 the same hour: 580 and 547, so the HUD on Gfx costs Swing nothing; the machine was slower than for 5.2.0's measure); capped at 60 fps, the worst frame of a second is 3.1 ms on libGDX (median) against 6.1 ms on Swing, the worst second 24.4 ms against 21.5 ms (the same world update spikes); libGDX 5 draw calls a frame. Next:
  the menus and screens (33 panels on `ui.Gui`), then the sprite atlas, sound, the keyboard layout.
- 2026-12-18, the user: "Continue until step 2 (computer with libgdx) is finished"; asked how players get the computer
  build: "Only a jar for now" (a runnable jar of the libGDX build; installers or zips with a Java runtime later). Plan:
  5.2.2 keys and mouse in core, 5.2.3 the menus and screens on Gfx, 5.2.4 the sprite atlas, 5.2.5 sound, 5.2.6 the jar.
- 5.2.2 = keys and mouse: `handler.Keyboard` (was KeyHandler's state), `handler.Mouse` (MouseHandler's and
  MouseMotionHandler's), `handler.Keybinds` and `core.Keys` (Java's key codes and English names) are core; the desktop's
  handlers feed AWT's events. libGDX: `GdxInput extends Keyboard` with a GLFW key callback chained to libGDX's, keys
  turned into AWT's codes for the player's layout (`glfwGetKeyName`), the mouse through an InputProcessor. Checked: Swing draws the same pictures as 5.2.1 byte for byte (idle in zone 4: 16/16 pictures, 45/45 fingerprints; the world map script with keys, drag and a click: 26/26, 45/45; Endless runs that end: 49/49, 114/114); the core's 117 key codes and English names equal Java's KeyEvent (a check program); libGDX plays the world map script as Swing does (45/45 fingerprints), its keys injected by their Java codes; on this PC's AZERTY layout the libGDX keys come out as AWT's (the key that writes M is M, A is A, the number row 1-0, the pad's + Num +); core builds with Java's base module only.
- 5.2.3 = the menus and screens: `screen/*` (title, save slots, camp, world build, play, run end and every panel) and
  `debug/*` (autopilot, debug panel and overlay, dev keys, log capture) moved to core with git mv and draw through
  `core.Gfx`; `screen/App` is the shared game (GameCanvas's screens, keys and autopilot); Swing's `GameCanvas.Game` and
  libGDX's `GdxGame.Game` extend it; `ui.Gui` and `GdxBench` are gone. Checked: Swing draws the same pictures as 5.2.2 byte for byte: the title with clicks (9/9), the save slots with the rival picker and the delete dialog (7/7), the camp screen (2/2), idle in zone 4 (16/16 pictures, 45/45 fingerprints), the world map script (26/26, 45/45), Endless runs that end (49/49, 114/114), and 23 menus drawn over a frozen seeded world (pause, controls, achievements, camp, heroes, bestiary, shop, talk, leaderboard, run end, the 10 debug tabs) equal but for live values (FPS, worst frame, heap, the log's last line); libGDX plays the same games as Swing (45/45, 45/45, 114/114 fingerprints) and draws the same menus, every text inside its panel; 0 exceptions; core builds with Java's base module only; every string literal as 5.2.2's but Gui's gone font name and the new monospace family.
- 5.2.4 = the sprite atlas baked at build time (the user's "pick the best optimisation"): `tools.AtlasBake` (Swing
  project) runs the sprite makers for every picture the game can ask for and stores each at its pixel size; desktop-gdx's
  `bakeAtlas` task puts it in the jar (`atlas/sprites.txt`, `sprites0.png`, `sprites1.png`); `GdxArt` copies a picture
  into the texture pages on first use; `GdxPng` reads and writes the rules' PNG files; the Swing project is a build-time
  dependency only. Checked: libGDX with the atlas draws what 5.2.3's libGDX drew with the sprite makers, byte for byte: idle in zone 4 (16/16 pictures) and the world map script (26/26) but the version text, the title with clicks (9/9 but the version), 23 menus (equal but live FPS, worst frame and heap), Endless runs that end (37/49 equal, the other 12 differ only by rows of the minimap: its small overview, enlarged by a non-whole factor, rounds a few rows the other way since it sits elsewhere in the texture page); fingerprints identical to Swing (45/45, 45/45, 114/114); no size missing from the atlas, 0 exceptions; a size the atlas lacks is drawn from the nearest baked one (checked); libGDX reads the rules' PNG files (world.png, the two world overviews) as ImageIO does and writes them back the same; Swing draws the same pictures as 5.2.2 byte for byte (title 9/9, zone 4 16/16, world map 26/26, Endless 49/49; the overview colours now from the core's table, 12/12 equal); the libGDX build runs without the Swing project (58 jars, none of it), core builds with Java's base module only.
- 5.2.5 = sound: the game has no sound effects, only the music. `Chiptune` (core, git mv) renders it; Swing plays it
  with a Clip as before; `GdxMusic` (desktop-gdx) gives it to `Gdx.audio.newAudioDevice(22050, mono)` by 1024 samples
  from a daemon thread, looped; `App.music(on)` starts or stops it. Checked: the theme's samples are the same (1 282 910 bytes, same SHA-256 as 5.2.4's) and so is its WAV file; libGDX plays it from the start, N stops and starts it again, the device takes the samples at playing speed; Swing draws the same pictures as 5.2.2 byte for byte (title 9/9, zone 4 16/16 pictures, 45/45 fingerprints) and plays its music; 0 exceptions; core builds with Java's base module only.
- 5.2.6 = fullscreen and the runnable jar: **step 2 is done** (the user: "Continue until step 2 (computer with libgdx)
  is finish3d"; "Only a jar for now"; the jar "Build output only"). F11 and `-Djn.fullscreen=true` as on Swing;
  `GdxGame.draw` draws into a 768 x 576 frame buffer when the window is larger and scales it with black bars,
  `GdxGame.view` takes the mouse back; `gdxJar` builds `JeuNerveux-gdx-<version>.jar` in desktop-gdx/build/libs (not kept
  in git); macOS without `-XstartOnFirstThread` uses `useGlfwAsync()` (untested). Checked: F11 goes to fullscreen (1920 x 1080 here: the game at 1440 x 1080, centred, black bars, the right way up) and back to the window, and the game plays on with the same fingerprints as without F11; the windowed pictures are those of 5.2.4's libGDX build but the version number (zone 4 16/16, world map 26/26, title 9/9); the jar (19.6 MB, 3 024 files) starts with plain `java -jar` from an empty folder, unpacks its natives, plays the music, and its seeded bench gives the installed build's fingerprints; 0 exceptions; Swing unchanged (no Swing file changed). Then the fps bench (AJ1, seed 1, idle in zone 4, 90 game s, both with HUD and minimap): uncapped, libGDX 1 297, 1 331, 1 454 and 1 588 fps against Swing 694 and 686, about twice; capped at 60 as players play, worst frame a second median 2.5 ms against Swing's 5.3 ms (99th percentile 17.9 against 20.3 ms); the same fingerprint at t=90 in every run.
- 5.2.7 = issues #45-#49 on `phone` (the user: "Stay at step 2 for now. I added new issues"): Swing's key listener
  consumes F10 (Windows' menu key ate the next key press: #45; GLFW turns the menu key off, libGDX never had it); the
  leaderboard at a camp hut for everyone, elsewhere while F12 or F10 is on (#47); the bestiary's army stats at a hut or
  with F10 (#48, #49; the user chose "Seen at the hut"). Checked with real key presses through Windows (`build/bench/tmp/k45`:
  KeyProbe, GdxKeyProbe) and pictures of a frozen seeded game on both builds (HutShots, GdxHutShots). #46 (H while
  walking) not reproduced on either build. Found: `gradlew run` runs the `run` task of both projects, so the libGDX game
  starts when the Swing one closes.
- 5.2.9 = the user ("When we check the bestiary or leaderboard of heroe tab the screen is darker everywhere... not good",
  chose "Dark only behind text"): those three panels draw a border alone (`Ui.frame`) and the see-through dark only behind
  their text blocks (`Ui.strip`), core, so both builds. Checked: the bestiary's middle identical to the game alone (Swing and
  libGDX), every other menu as 5.2.8.
- 5.2.8 = issue #50 (the user: "The font size used in the main menu should be the same everywhere"): the title screen's
  buttons are sized for their widest label in Ui.button's font, so libGDX shows them all in one size; Swing pixels unchanged
  (menu3.sh: title and every menu as 5.2.7). The pause menu keeps its mixed sizes on libGDX (the user: "No need to change the pause menu").
- 2026-12-19, 5.4.0 = step 5, Swing retired, before step 3 (the user asked what it takes, then: "As long as the built game
  hasn't swing in it its fine", "building the game with swing is fine as long as swing is not needed with the built jar";
  the jar: "Jar outside git"). Deleted: Main, GameWindow, GameCanvas, the AWT handlers, Sound, AwtGfx, AwtArt, AwtFont,
  IDrawable, UtilsTester, Vector2D. Moved (git mv) to the build-time module `art`: Assets, PixelSprites, SpriteFactory,
  SkyArt, CampHutRenderer, TileRenderer, tools/* (AtlasBake and the AWT tools), AwtColor, AwtPng. The root is no Java project
  any more (data, version, checkCore); `gradlew run` = desktop-gdx's run; `gradlew gameJar` = the jar at the root, ignored by
  git. desktop-gdx compiles with `--limit-modules java.base` (a `javax.swing` field: "package javax.swing is not visible");
  `gameJar` scans the jar: no class of ours names Swing, AWT, ImageIO or Java Sound; libGDX's `Lwjgl3Net` names AWT's
  Desktop (open a web link) and `JavaSoundAudioRecorder` Java Sound (microphone), neither used. `Pixels.png()` falls back on
  AwtPng (art) or GdxPng (jar; it loads libGDX's natives itself): WorldBuilder and SpeciesReport run from the jar, the
  editors pick it. `-Djn.classicArt` gone: the atlas keeps one mirrored picture a creature, the illustrations have their own
  left and right (AtlasBake refuses them). Checked: atlas byte for byte as 5.3.4; libGDX menus (gmenu3) as 5.3.4 but version
  and live numbers; seeded bench (gfps, 60 fps, 90 s): 45/45 fingerprints, 16 frames identical but the title's version;
  the jar from an empty folder 0 exceptions.
- Versions: 5.0.0 for this first step (the user), then 5.0.x per small step.
- Branches: step 1 (separation) on master in small versions (features land on master almost daily: a long branch reworking
  the drawing of ~70 files would clash with each); steps 2-5 (libGDX, Android, touch, iOS) on a `phone` branch that merges
  master often.

- 2026-12-26, **step 3, Android, 6.6.0** (the user: "Its an android, update the phone branch and make a phone compatible version on it that i can try directly on my phone"): module `gdx` out of `desktop-gdx`
  (all but the window, its keys and the jar), `android/` a Gradle build of its own that includes the project (`includeBuild('..')`). Fingers in `core`: `handler/TouchPad` (who owns each finger: stick,
  button, picture), `handler/TouchPointer` (a finger as the mouse, two as a pinch), `handler/Lens` (a menu enlarged), `screen/TouchControls` (which buttons, where, what they press), `screen/TouchHelp`.
  Buttons press the player's own keys, so the rules know nothing of fingers; `Input.touch` only changes words. Next: the user's phone.
- 2026-12-26, **6.8.6, the stick leads at any angle** (the user: eight directions are "not really phone friendly"). It no longer holds the arrow keys down: `TouchPad` gives its lean to `Keyboard.lean`, and the
  rules ask `Input.way()`, the stick's angle, else one of the eight of the keys. One pace whatever the lean: how far the stick is pushed changes nothing.

## Plan (steps)
1. Separate the rules from Swing, on master, nothing visible changes (each a 5.0.x version):
   - 1a. `core.Rgb` colour type, platform colour cached in it (`ui.AwtColor.of`): `Personality`, `AnimalType.tint`. DONE 5.0.0
   - 1b. Rivals' colours (`BotShaman.color`, `Diplomacy`, `BotBrain`), the effects API (`Effects.ring/text/...`, `World.event`)
     and the effect colours of `Abilities`, `Achievements`, `HeroRoster`; fonts of effects as a core text style. DONE 5.0.1:
     `core.TextStyle` (+ `ui.AwtFont.of`), `core.Palette` (GOLD, MUTED, WHITE, LIGHT_GRAY; `Gui.GOLD`/`MUTED` made from it);
     `Effects` stores Rgb + TextStyle (still draws itself until 1d), `World.Event` Rgb, `BotShaman.COLORS/color`,
     `Merchants.COLORS`, `Unit.sideColor`, `Projectile.color`, the effect colour constants of World, Behaviors, Abilities,
     BossCall, Diplomacy, HeroRoster. Swing-free now: Abilities, Achievements, HeroRoster, BotBrain, BotShaman, Diplomacy,
     Personality, AnimalType.
   - 1c. `GameCanvas` out of the rules. DONE 5.0.3: `core.Host` (tile size, view size, editor flag, map, tracked camera,
     the player's `core.Input`, `Host.Display` hooks: run ended, map loaded); `GameCanvas` makes it and is its display.
     `World.gc`, `TileManager.gc`, `Camera.gc` are Hosts (field name kept, so `gc.tileM` lines are unchanged).
     `core.Action` = the old `Keybinds.Action` (labels; order and names = keys.properties); the default keys stay in
     `Keybinds.defaults`. `KeyHandler extends core.Input` (movement snapshot, isDown/isPressed, `boostHeld` = C, `name` =
     first key). `core.Text.num` (was `Gui.num`, which now calls it). Minimap out of `World`: `World.view` slot,
     `Minimap.of(world)`. `DevMode`'s key checks moved to `debug.DevKeys`. `Hud.draw` takes the window for its button.
     `ITrackable.getCameraWorldPosition` (unused, used the editor's Vector2D) removed.
   - 1d. Drawing out of the rule classes. DONE 5.0.2: one `<Class>Renderer` per rule class, in the same package (it reads
     the rule object's package-private state; at 1h the rules move to their own source folder, the renderers stay on the
     desktop side): World, Unit, Projectile, Pickup, Effects, Behaviors, Mistral, BossCall, CampHut, Weather, Merchants,
     Phoenix, SpotShrines, AdventureMode, EndlessMode; `GameModeRenderer` dispatches the modes' draw hooks (only Adventure
     and Endless draw). `tile/TileRenderer`: chunk cache, tile pictures, overview; `TileManager.Listener` tells it of changed
     tiles at the points that dropped cached chunks before; `Tile` keeps colour code and collision only. Display-only
     classes stay whole on the desktop side: Hud, Minimap, Camera?, SkyArt, PixelSprites, SpriteFactory, Assets.
   - 1e. Sprites. DONE 5.0.4: the sprite makers (`PixelSprites`, `SpriteFactory`, `SkyArt`, `Assets`,
     `CampHutRenderer`) stay whole on the desktop side for step 1; the rules' last link to them was the bird ground poses
     (`SkyArt.STAND/PECK/HOP/FLAP`), now `Merchants.STAND...` (SkyArt reads them). For the phone (step 2, `phone` branch,
     the user to choose): bake every sprite into a PNG atlas on desktop at build time (phones load it, no AWT), or redo
     the generators on a small pixel canvas.
   - 1f. World building. DONE 5.0.5: `core.Pixels` (width, height, `int[]` colours) and `Pixels.Png` (read bytes, write
     a file), set by the platform at start (`Main`: `ui.AwtPng`, ImageIO as before; a command that set none looks
     `ui.AwtPng` up by name, so `world.WorldBuilder <png> <dir>` still works). WorldBuilder reads the picture and writes
     its debug pictures as Pixels; `WorldStore.overview` makes Pixels; `WorldFormat.overviewFile(dir)` names the file and
     the desktop's `TileRenderer` reads it with ImageIO.
   - 1g. Java 21 APIs phones may lack. DONE 5.0.6: the core's list calls of Java 21 (`getFirst`, `getLast`,
     `removeFirst`, `removeLast`, `addFirst` on Lists: Android has them from Android 15) written the classic way, 25
     calls in AdventureMode, Phoenix, AnimalType, BotShaman, Effects, EndlessMode, WorldBuilder, BalanceSim; `World.events`
     is an ArrayDeque (its addLast/removeFirst are old Deque methods: kept). Desktop-only code (BestiaryPanel, LogCapture,
     dev tools) left as is. Still in the core, for the minSdk decision (ask; D8 desugaring may cover some): `Stream.toList`
     (5 lines), `HexFormat` (1), `InputStream.readAllBytes` (1), `String.repeat` (2), `strip`/`isBlank`/`lines` (9),
     `List.of`/`Map.of`/`Set.of`/`copyOf`/`Map.entry` (24). Records (11) and instanceof patterns: to test with the iOS
     toolchain early (step 4). Checked: three bench scenarios identical to 5.0.1; `BalanceSim solo` and `steps 1 3`
     print the same on 5.0.5 and 5.0.6 (`bsim2.sh`). Found, not fixed (exists before 1g): `BalanceSim steps` stops with
     a NullPointerException after zone 1 (`before(...)` returns null, BalanceSim.java:1364).
   - 1h. Build check. DONE 5.0.7: `checkCore` in build.gradle compiles the 73 core files alone with `--release 21
     --limit-modules java.base` into build/checkCore; `classes` depends on it (every build, run and jar). The core
     list: `core`, `game`, `world`, `tile` minus `*Renderer` and the desktop files named there (Hud, Minimap, SkyArt,
     PixelSprites, SpriteFactory, Assets, the 3 map editor managers), plus ITrackable, DebugFlags, DevMode, DevSeed,
     BalanceSim, FileUtils and the utils lists: equal to the class closure of the rules (`closure.pl`). Moving these files
     into a Gradle `core` module (planned here first) waits for step 2 on the `phone` branch: on master it would only
     move files. The check found an unused `import java.awt.*` in World that the class scan could not see (5.0.6).
2. libGDX desktop build next to Swing (branch `phone`), the same world drawn; fps bench against Swing (same save, seed).
   DONE 5.1.0-5.2.6: the whole game (renderers, HUD, keys, menus and screens shared through core.Gfx; sprite atlas; music;
   fullscreen; one runnable jar), the same games as Swing, about twice its frame rate uncapped.
3. Android: launcher, touch controls, menus for small screens, speed on a real phone.
4. iPhone: needs a Mac with Xcode and a paid Apple developer account.
5. Retire Swing once the libGDX desktop build matches it.

## Test setup
- Same simulation: `bash build/bench/tmp/fps.sh <snap> <name> 180 -Djn.fps=60` (AJ1 bench save, full reality, seed 1,
  add-opens set) then `bash build/bench/tmp/fpsstat.sh <names>`: the `[SIM]` hash must be the same before and after.
- Same pictures: the converted colours compared pixel by pixel (tinted creature sprites, personality colours).
- Whole frames: `fps.sh` with `-Djn.shots=<abs folder>` saves a frame every 6 game s; two runs of one build give identical
  PNG files (checked 5.0.0, 16 frames of 90 s), so frames of two builds compare byte for byte.
- Constants: `build/bench/tmp/out/cd/ColorDump.java` prints every converted colour and font (java.awt or core type) on a
  build: diff two builds. Source: every changed diff hunk keeps the same numbers (perl check over `git diff -U0`).
- Menus over a live game (`MenuShots`, tool.sh) are not seeded: not comparable pixel by pixel.
- Swing uses per class: read from compiled classes (`java/awt/...`, `javax/swing/...` strings in the .class files; no
  jdeps in the JBR), list in `build/bench/tmp/awt-uses.txt`.

- Android on this PC: SDK in `C:\Users\Pc\Android\Sdk`, virtual phone `phone` (Android 14, x86_64) in `C:\Users\Pc\Android\avd`, started without a window: `ANDROID_AVD_HOME=C:/Users/Pc/Android/avd emulator -avd phone
  -no-window`. Helpers in `build/bench/tmp`: `app.sh` (build, install, start), `shot.sh`, `menus.sh <sheet> <taps...>` (taps and one sheet of pictures). Several fingers at once: `sendevent`, in the upright screen's coordinates, with
  a pressure and BTN_TOUCH. `adb install` keeps the saves.

## Key facts
- 5.2.1 fps bench (uncapped, AJ1, seed 1, idle in zone 4, 90 game s, both with the HUD and minimap): libGDX 1 594 and 1 488 fps against Swing 576 and 551 (Swing 5.2.0 the same hour: 580 and 547, so the HUD on Gfx costs Swing nothing; the machine was slower than for 5.2.0's measure); capped at 60 fps, the worst frame of a second is 3.1 ms on libGDX (median) against 6.1 ms on Swing, the worst second 24.4 ms against 21.5 ms (the same world update spikes); libGDX 5 draw calls a frame. Draw calls
  a frame on libGDX: 5 (the minimap's terrain has its own texture and each clip flushes); 35 while the font had its own
  textures: since 5.2.1 its letters are packed into the sprites' page (GdxFonts with a PixmapPacker, then GdxPages.place),
  the pictures byte for byte the same.
- 5.2.0 fps bench (uncapped, AJ1, seed 1, idle in zone 4, 90 game s): Swing 982 / 945 fps (with its HUD), libGDX
  1 815 / 1 811 (world only); the 90 game s took 10.6 s of wall time on Swing, 7.3-7.4 s on libGDX. Press Start 2P: cap 7,
  ascent 1 at 8 px; the desktop sizes 13-17 map to 8 px, 20-24 to 16, 30 to 24, 46 to 32.
- 2026-12-17 (4.20.64): 140 files, 35 249 lines. Rules (`game`, `game/bots`, `world`, `tile`): 63 files, 37 use Swing/AWT;
  screens and UI: 33 files, all Swing.
- Rules classes using Swing types (compiled): Color almost everywhere (effect and label colours); Font in effects
  (`HeroRoster`, `Abilities`, `BotShaman`); Graphics2D drawing inside `Unit`, `World`, `AdventureMode`, `EndlessMode`,
  `GameMode`, `Hud`, `Minimap`, `Merchants`, `Mistral`, `Phoenix`, `Pickup`, `Projectile`, `SpotShrines`, `Weather`,
  `Behaviors`, `BossCall`, `Effects`, `CampHut`; BufferedImage sprite generation in `PixelSprites`, `SpriteFactory`,
  `SkyArt`, `Assets`, `CampHut`, `Tile`, `TileManager`; `KeyEvent` in `World`.
- Rules classes using Swing-side project classes: `GameCanvas` (World, AdventureMode, bots, spawner, Camera, modes...),
  `ui.Gui` (colours, fonts, text), `handler.Keybinds`, `screen.*` from `World`. The map editor (`tile/LoadMapManager`,
  `MapCreateManager`, `MapDrawerManager`) is desktop only (5.3.4: taken out of the game, see FEATURE-EDITORS.md).
- Bench (4.20.58): about 75% of a frame drawing, 25% rules; Swing with Direct3D about 685 fps windowed.

## What works
- 5.2.6: drawing into a frame buffer only when the window is larger than the game keeps the windowed frame as before
  (same pictures); the scaled frame is the frame buffer's texture drawn once, v from 0 at its bottom. One merged jar
  with every system's natives runs with plain `java -jar`: LWJGL and libGDX unpack the ones they need.
- 5.2.5: an AudioDevice's writeSamples blocks until the device has room, so the music thread keeps to playing speed by
  itself (the log's "stopped after N s of music" matches the time played, a fraction of a second ahead); the same thread
  design works on Android. Stopping joins the thread before the device is let go.
- 5.2.4: the sprite makers draw on a canvas of c = max(8, round(px / 3)) pixels (the shaman: at least 12) and enlarge it
  3 times with nearest neighbour, so a picture depends only on c and the small canvas gives it back exactly (AtlasBake
  checks each picture is 3 x 3 blocks and that facing left is it mirrored, else the build fails); tint and flash are per
  pixel, so they are baked into the small canvas. The sizes come from the game's own code (Unit.setSize, World.drawScale,
  HeroRoster.SIZE_MUL, Behaviors.SPLIT_SIZE, PhoenixRenderer's perched size) for creatures.csv's size and the tuned one;
  icons 18, 25, 26 and 44 px. 2347 pictures, 979 170 pixels, baked in 2 s. On screen a creature of c is drawn 3c wide:
  the enlarged texture samples each texel at whole pixel centres, so the result is exact. A missing size prints
  `[ART] not in the atlas: <key>` once and draws the nearest baked canvas stretched.
- 5.2.3: one `App` for both builds: the screens call `gc.quit()`, `gc.closeWindow()`, `gc.savePicture(f)` and the hooks
  (music, fullscreen, the map editor), never Swing or libGDX. The autopilot ends with `gc.quit()`: libGDX then leaves
  its loop with Gdx.app.exit and the process ends with code 0. `Gfx.setGradient` (two colours along a line: Swing's
  GradientPaint, libGDX's colour per vertex) draws the screens' backgrounds. Texts that do not fit in the pixel font
  give way only then: `Ui.button` (label one size smaller, then cut), `Ui.textFit` / `Ui.textCenteredFit` (two lines cut
  at the space that makes the longer line shortest), `Ui.fit` before a column (camp descriptions before their pips, save
  slot lines before Delete); the camp screen's save name moves after the title only where the title would cover its
  first letter (Swing's 207 px title ends 1 px past it, as in 5.2.2).
- Menu pictures over a frozen world: `build/bench/tmp/menu3.sh <snap> <old|new> <name>` (Swing) and `gmenu3.sh <snap>
  <name>` (libGDX) open 23 menus over the autopilot's world frozen at 14 s (seed 1, add-opens): Swing builds compare
  byte for byte (live FPS, heap and log lines aside), libGDX's are looked at for cut or overlapping text.
- 5.2.2: keys as Java's codes on both builds: `GLFW.glfwGetKeyName(key, scancode)` gives the character the layout writes
  with a key; a letter, digit or sign becomes AWT's code for it, other keys keep their place. On AZERTY: GLFW's ';' key
  writes 'm' (VK_M), 'Q' writes 'a' (VK_A), the number row writes & é " ' ... but AWT (Windows) gives VK_1-VK_0 there, so
  the number row and the numeric pad go by place. A key goes up as the code it went down as (the layout may change
  meanwhile). Control characters (Escape 27, Enter, Backspace 8, Delete, Tab) are typed from the key callback, as AWT
  types them; libGDX's own typed control characters are ignored.
- 5.2.1: the HUD on Gfx keeps Swing's pixels: every call is the Java2D call it was (AwtGfx), colours as Rgb of the same
  values, the same stroke and font objects; the minimap's terrain and fog are core Pixels, made into a TYPE_INT_RGB
  BufferedImage with setRGB on Swing as before (fog cells repainted in place), a texture with glTexSubImage2D on libGDX.
  Pixel font widths: a fallback only when the text does not fit (Ui.fitting, the keys' two lines, the Endless panel's
  width): the desktop's texts fit, so its pictures do not change. The scripted clicks of the Swing autopilot (key=M,
  EQUALS, MINUS, drag, a click on the rivals button, R) give identical fingerprints on both builds, so input, the HUD's
  button and the world map behave the same.
- 5.2.0: libGDX plays the same seeded game as Swing: the loop order of GameCanvas.update (screen switch, autopilot, screen
  update; the title world runs and draws random numbers until the run starts at t > 0.8 s, so the bench must replay it)
  gives identical `[SIM]` fingerprints, capped or uncapped. Everything in one batch on shared textures: 2 draw calls a
  frame, 1 page of 2048 x 2048 for the bench (62 sprites, the tiles, the white texel); fonts have their own texture.
- 5.0.0 checked: 4.20.64 and 5.0.0 with seed 1, 180 game s (fps.sh, capped at 60): all 90 `[SIM]` hashes identical (t=180
  0c4f7a94321dec59), 0 exceptions; PixCheck: 16 tinted sprites and 5 personality colours identical.
- `core.Rgb` with an `Object platform` slot: the desktop keeps its `java.awt.Color` there (made once), so no lookup or
  allocation per frame, and no AWT import in the rules.

- 5.0.1 checked: 5.0.0 and 5.0.1, seed 1, 90 game s, a frame every 6 s: 45 `[SIM]` hashes identical, 15 of 16 frames
  identical, the 16th only by the version label; ColorDump: 32 constants identical; 0 exceptions.

- 1d tools (build/bench/tmp): `mv.pl <source> <Target> <SelfType> <member>...` moves members verbatim (instance methods
  become static with a first parameter `self`); `fixsym.pl <Renderer:Source.java>...` compiles and applies the compiler's
  errors: `self.` / `Class.` before members of the source class, private members opened to the package, calls redirected
  (`x.draw(...)` to `XRenderer.draw(x, ...)`), imports of renderers. Code moves word for word, so behaviour is unchanged.
- 5.0.5 checked: the world built from the same picture by 5.0.4 and 5.0.5, with `world.WorldBuilder` and
  `-Djn.debugWorld=true` (607 files: regions, overview, preview, debug pictures) and in game from fresh saves (607 files):
  identical but for the date line of world.properties; the three bench scenarios against 5.0.1 (see M132).
  Note: an in-game build and a `WorldBuilder` command build differ (the command's layout id is "dev", and tree placement
  is seeded from it): compare like with like.
- 5.0.3 checked: against 5.0.1 on the three scenarios (48/48 frames, 135/135 fingerprints); against 5.0.2 on Endless
  runs that end (`SEC=240 same2.sh v502c v503a end3 -Djn.mode=endless -Djn.god=false -Djn.autopilot.mode=play`: four runs
  ended, end and camp screens, 49/49 frames, 114/114 fingerprints).
- 5.0.2 checked: 5.0.1 and 5.0.2 (same version label): main bench 16/16 frames and 45/45 fingerprints identical; also
  next to a boss lair (`-Djn.autopilot.spot=boss`) and idle in zone 1 (`ZONE=1`), see M129.

- 6.6.0, Android: the build fails with IntelliJ's Java (no `jlink`): a full JDK 21. `List.getFirst()` compiles and stops the game on Android 14 too: `PhoneTest` reads the compiled classes, `tools/AndroidCalls.java` the app.
  libGDX's `setForegroundFPS` does nothing on Android: "30 pictures" drew 60 and played at twice the speed (`Pace.tooSoon` now holds them back). Android 13 and newer tell that Back went down, never up: a tap. Two steps of the
  rules in one picture undid the map's drag (the pointer had not moved). A debug build runs much slower than a release one: always the release, signed with this PC's key.

- 6.6.1, Android, what the user's own phone showed and the virtual one never did:
  - A phone's card has 10 bits of precision with libGDX's own shader (`mediump`): at u above 0.5 a page of 4,096 dots is read two dots at a time, so tiles showed the empty dot beside them, as vertical lines (tiles are on the first
    shelves: v stays small). The virtual phone computes with the PC's 23 bits. Imitated on the PC with a shader that rounds as ten bits do. Mended twice: `highp`, and each picture's edges repeated around it.
  - An error drawn by the buttons beside the picture failed again on the error's page, and the app closed without a word. Nothing of the game is drawn on that page now.
  - A card that loses its context: libGDX 1.14.2 makes a `FrameBuffer` again with its old texture still first in the list ("missing attachment"). Emptying that list in `build()` is worse: `build` adds the buffer to the list that is being
    walked, an endless loop. So `GdxFrame` leaves libGDX's list, and `GdxPages.lost` (a 1 x 1 picture libGDX does make again) tells the game to make everything anew. To see it: `setPreserveEGLContextOnPause(false)` in a test build.

## What didn't work
- 5.2.6, not fixed (already in 5.2.3's libGDX build, same bench): uncapped, a second's worst frame is often about 20 ms and
  rarely 150-190 ms on libGDX (Swing: 13 ms and 50 ms). Not garbage collection (longest pause 3.9 ms with -Xlog:gc);
  likely the graphics driver making a loop of 1 300+ frames a second wait. Players run at 60, where libGDX's worst
  frame is half Swing's.
- 5.2.4: the menu pictures showed a worst frame of 27 ms against 1.5 ms: not the atlas (the same with its pages read at
  start, as they now are, so no game frame decodes one) but the bench saving a PNG picture inside that second's frames.
  The Endless minimap differed by whole rows from 5.2.3's libGDX pictures: its small
  overview sits in the shared texture page and is enlarged by a non-whole factor, so a row near a texel edge can round
  the other way when the page layout changes (sprites now take less room); the colours are the same, and the big
  streamed world's overview, in its own texture, matched exactly.
- 5.2.3: the first libGDX menu pictures showed the pixel font running out of panels (shop, talk, camp subtitles, the
  save slots' lines under Delete, camp descriptions over their pips, hero hints); fixed by the fallbacks above. A
  first camp fix (`max(230, title end + 12)`) moved Swing's save name too (its title ends at 231): caught by the byte
  comparison, now only where the title covers the name's first letter. Menu pictures from the save's run clock were
  not reproducible (it adds up across runs): frozen on the autopilot's own time instead. `Gdx.app.getApplicationListener()`
  outside the loop is null: the libGDX menu tool calls it inside `postRunnable`.
- 5.2.1: in the pixel font the panel keys line ran over the ability slots, the world map's title over its zoom hint,
  and long banners ("Achievement unlocked: ..." at 24 px) would leave the view; fixed by layouts that give way only when
  the text does not fit. A regex turned Keybinds.first into input.name inside a qualified name
  (com.example.app.handler.w.gc...): caught by the compiler.
- 5.2.0, first libGDX runs: every shape was missing: the white texel's coordinate was read from the region after its
  vertical flip (getRegionY gives the other edge), so shapes sampled a transparent pixel; now the middle of (u, v, u2, v2).
  Texts were 13 px too low: a flipped BitmapFont is drawn from its top, the baseline is cap + ascent below it (8 px at
  size 8: cap 7, ascent 1), the signs were wrong. `System.exit` inside a frame ended with code 127: the bench now closes
  the window (Gdx.app.exit) and GdxMain exits after it.
- mv.pl's first member pattern let leading spaces count as a type, so it took two call lines inside World.draw as
  declarations: a declaration must now start right at the 4-space class indent (`(?=\S)`).
- A "tidy" pass that added blank lines between members also hit field declarations with parentheses in 30 untouched
  files: every lone blank line it added outside the renderers was removed again (from `git diff -U0`). It did it again in
  1c: its blank-line rule is now removed (`unblank.pl` undoes such lines).
- fixsym's `Class.` prefix also rewrote words inside a string and a comment (DevKeys' "debug mode unlocked" message):
  fixed by hand; read moved files' diffs for words that are also member names.
- mv.pl's `this` -> `self` also hit a string in 1d (5.0.2): "Cycle N starts when this run ends" read "self run ends"
  (shown after a cycle is won, so no bench saw it). Found 2026-12-18 by comparing every string literal of 5.0.1 and 5.0.7
  (`build/bench/tmp/strlit.pl <commit>`: the only difference); fixed in 5.0.8. Run that comparison after any code move.

## Untested ideas
- The jar on Linux and macOS (no machine here): Linux needs OpenGL drivers; macOS starts through `useGlfwAsync()` or
  with `java -XstartOnFirstThread -jar`.
- A Java runtime bundled per system so players need no Java: done for Windows in 6.7.1 (`gradlew gameExe`, jpackage; the user: "add it"), with an icon and a zip in 6.7.2, an installer in 6.7.3 (`gradlew gameInstaller`, WiX 3). Not signed: a certificate costs money. Linux and macOS: the same
  command, never tried. A smaller folder (jlink with only the modules the game needs): not tried.
- Bake every generated sprite into a texture atlas on desktop (build time) so phones need no AWT at all: done in 5.2.4.
- libGDX web build (TeaVM) as a demo target.
