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
  longer use Swing). Next: step 1b (rivals' colours and the effects API).
- Versions: 5.0.0 for this first step (the user), then 5.0.x per small step.
- Branches: step 1 (separation) on master in small versions (features land on master almost daily: a long branch reworking
  the drawing of ~70 files would clash with each); steps 2-5 (libGDX, Android, touch, iOS) on a `phone` branch that merges
  master often.

## Plan (steps)
1. Separate the rules from Swing, on master, nothing visible changes (each a 5.0.x version):
   - 1a. `core.Rgb` colour type, platform colour cached in it (`ui.AwtColor.of`): `Personality`, `AnimalType.tint`. DONE 5.0.0
   - 1b. Rivals' colours (`BotShaman.color`, `Diplomacy`, `BotBrain`), the effects API (`Effects.ring/text/...`, `World.event`)
     and the effect colours of `Abilities`, `Achievements`, `HeroRoster`; fonts of effects as a core text style.
   - 1c. `GameCanvas` out of the rules: `World.gc` (screen size, tile size, key handler, tile manager) behind a small host
     interface; key labels (`Keybinds.first`) behind it too.
   - 1d. Drawing out of the rule classes into a desktop render package, one or two classes a version: `Unit`, `Projectile`,
     `Pickup`, `Effects`, `Weather`, `SpotShrines`, `CampHut`, `Merchants`, `Mistral`, `Phoenix`, `BossCall`, `Behaviors`,
     `Hud`, `Minimap`, the modes' overlays (`GameMode`, `AdventureMode`, `EndlessMode`), `World.draw`.
   - 1e. Sprites: `PixelSprites`, `SpriteFactory`, `SkyArt`, `CampHut`, `Assets` draw sprites with Graphics2D while the game
     runs. Options (the user to choose): bake them all into a PNG atlas on desktop at build time (phones load it, no AWT),
     or redo the generators on a small pixel canvas.
   - 1f. World building (`WorldBuilder`, `WorldFormat`, `WorldStore`: the world picture and overview PNGs) on pixel arrays,
     PNG reading/writing behind an interface.
   - 1g. Java 21 APIs phones may lack: `getFirst`/`getLast` (26 uses; Android has them from Android 15); check records (14)
     and instanceof patterns (32) with the iOS toolchain early.
   - 1h. Gradle modules: `core` (no `java.awt` / `javax.swing`: the build fails if one comes back), `desktop-swing` (today's game).
2. libGDX desktop build next to Swing (branch `phone`), the same world drawn; fps bench against Swing (same save, seed).
3. Android: launcher, touch controls, menus for small screens, speed on a real phone.
4. iPhone: needs a Mac with Xcode and a paid Apple developer account.
5. Retire Swing once the libGDX desktop build matches it.

## Test setup
- Same simulation: `bash build/bench/tmp/fps.sh <snap> <name> 180 -Djn.fps=60` (AJ1 bench save, full reality, seed 1,
  add-opens set) then `bash build/bench/tmp/fpsstat.sh <names>`: the `[SIM]` hash must be the same before and after.
- Same pictures: the converted colours compared pixel by pixel (tinted creature sprites, personality colours).
- Swing uses per class: read from compiled classes (`java/awt/...`, `javax/swing/...` strings in the .class files; no
  jdeps in the JBR), list in `build/bench/tmp/awt-uses.txt`.

## Key facts
- 2026-12-17 (4.20.64): 140 files, 35 249 lines. Rules (`game`, `game/bots`, `world`, `tile`): 63 files, 37 use Swing/AWT;
  screens and UI: 33 files, all Swing.
- Rules classes using Swing types (compiled): Color almost everywhere (effect and label colours); Font in effects
  (`HeroRoster`, `Abilities`, `BotShaman`); Graphics2D drawing inside `Unit`, `World`, `AdventureMode`, `EndlessMode`,
  `GameMode`, `Hud`, `Minimap`, `Merchants`, `Mistral`, `Phoenix`, `Pickup`, `Projectile`, `SpotShrines`, `Weather`,
  `Behaviors`, `BossCall`, `Effects`, `CampHut`; BufferedImage sprite generation in `PixelSprites`, `SpriteFactory`,
  `SkyArt`, `Assets`, `CampHut`, `Tile`, `TileManager`; `KeyEvent` in `World`.
- Rules classes using Swing-side project classes: `GameCanvas` (World, AdventureMode, bots, spawner, Camera, modes...),
  `ui.Gui` (colours, fonts, text), `handler.Keybinds`, `screen.*` from `World`. The map editor (`tile/LoadMapManager`,
  `MapCreateManager`, `MapDrawerManager`) is desktop only.
- Bench (4.20.58): about 75% of a frame drawing, 25% rules; Swing with Direct3D about 685 fps windowed.

## What works
- 5.0.0 checked: 4.20.64 and 5.0.0 with seed 1, 180 game s (fps.sh, capped at 60): all 90 `[SIM]` hashes identical (t=180
  0c4f7a94321dec59), 0 exceptions; PixCheck: 16 tinted sprites and 5 personality colours identical.
- `core.Rgb` with an `Object platform` slot: the desktop keeps its `java.awt.Color` there (made once), so no lookup or
  allocation per frame, and no AWT import in the rules.

## What didn't work

## Untested ideas
- Bake every generated sprite into a texture atlas on desktop (build time) so phones need no AWT at all.
- libGDX web build (TeaVM) as a demo target.
