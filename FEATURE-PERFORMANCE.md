# FEATURE-PERFORMANCE

## Goal
GitHub #15 "need optimisation": "try to reach the more frames possible". The user's method (docs/archive/HANDOFF-DIFFICULTY.md, "Issue #15"):
no frame cap, one game window, the same scenario every time, measure, change one thing, measure again, keep only what raises
the frame rate. The user's rule: optimisation never changes gameplay (no fewer packs, no smaller bot rings, the same
simulation results).

## Current state
- 2026-12-17: done in v4.20.58 (after #19 4.20.56 and #20 4.20.57, the user: "you can do 19 then 20 and then 15", "commit each time").
- Windowed bench 320 -> about 685 fps (x2.1), fullscreen about 60 -> 841 (x14); at the 60 cap the usual worst frame 11.5 -> 6.8 ms.
- The same `[SIM]` hash in every run, before and after (windowed, fullscreen, capped).
- Left: SpatialGrid.separate, BalanceSim.step and tile collisions are the update's top now; drawing is small on the game thread.

## Test setup
- Bench: `bash build/bench/tmp/fps.sh <snap> <name> <game s> [flags]`: the end of live run AJ1 (build/bench/fpsbase: 24 bots in
  zones 3-5, about 520-800 units), player idle in zone 4 (god), -Djn.fps=0 -Djn.speed=1 -Djn.seed=1 -Djn.botsMode=real,
  one window, nothing else running. FPS=60 env for the capped check. Log build/bench/fps/<name>.log.
- Stats: `bash build/bench/tmp/fpsstat.sh <names>`: fps from t=20 to the end (60 x game s / wall s), median fps= column, worst
  frame median / p99, the last `[SIM]` fingerprint (same hash = the same simulation).
- Profile: add `-XX:StartFlightRecording=filename=<abs>.jfr,settings=profile`; `jfr print --events jdk.ExecutionSample`
  (game code) and `jdk.NativeMethodSample` (drawing is native); `perl build/bench/tmp/jfrtop.pl`, `jfrcaller.pl`.
- Snapshots: `bash build/bench/tmp/side.sh <snap> 4.20.58`.

## Key facts
- Replay is exact: -Djn.seed seeds Math.random and Collections.shuffle (110 Math.random calls in the game) and the bots'
  set-up; two runs give the same `[SIM]` hash after 600 game s (b1, b2: aa5e90510b900f4e). Every change below kept it.
- Baseline 4.20.57: 318-321 fps, worst frame a second median 14.7 ms.
- Profile (JFR, baseline): about 75% of the frame is drawing (native), 25% update.
  - Drawing: 67% of the slow draw samples are `Weather.drawUnder` (the season's tint, one see-through fillRect over the
    whole screen), then Gui.panel, Minimap, HUD bars: Java2D in software (JetBrains Java: Direct3D off by default,
    `Win32GraphicsConfig`) blends every pixel: 1.2 ms a full-screen see-through fill on any image format; 0.05 ms with
    `-Dsun.java2d.d3d=true` (D3DGraphicsConfig, accelerated).
  - Update: RegionTiles.region 40% (LinkedHashMap<Long> with keys hashing to rx ^ ry: tree buckets), rivals' simOdds
    (BalanceSim.winChance) 19%, SpatialGrid.separate 4%. WorldBuilder samples are the start (world build), not play.

## What works
- Direct3D (`sun.java2d.d3d=true` set in Main unless given on the command line): about 540 fps (320), same hash. At the 60 cap
  (cap1 / cap2, 300 game s): usual worst frame 11.5 -> 6.8 ms, seconds with a frame over 16.7 ms the same (29 of 141).
  Pictures of the window: 0.01% of pixels differ by more than 3/255 from software (text edges), most by 1 (blending rounding).
- Region table (RegionTiles: Region[] by rx + ry * gridCols, a use stamp, the least recently used dropped when one more is
  installed, as the LinkedHashMap did): about 665 fps (540), same hash. It was 45% of what the game allocated.
- BalanceSim loops instead of streams in the fight's tick and step: about 685 fps (665), usual worst frame 22 -> 15 ms (the
  rivals' 32-fight odds no longer spike), same hash.
- Fullscreen: the frame image is a VolatileImage (on the card with Direct3D): 841 fps, 60 before (software bilinear scaling
  to 1440x1080 took the frame), same hash. F11 picture: scaled, black bars, see-through map fine.
- Noise: the same build gave 583 then 704 fps; alternate builds and run each 2-3 times before deciding.

## What didn't work
- Drawing every frame into a BufferedImage, then one copy to the window: 309 fps (no gain): the image is software too, and
  the see-through fill is as slow there (1.2 ms on every format). Undone; it would also keep Direct3D from drawing.
- Skipping a collision corner in the same tile as the one tested before (World.isBlocked, same answers and same lookups):
  662 / 574 fps against 690 / 665 without it: no gain, undone.

## Untested ideas
- BalanceSim: fewer lists in pickTarget / others (allocations); careful, the RND draws must stay in the same order.
- SpatialGrid.separate (11% of update): already a tight loop over grid cells.
- Math.hypot is slow (3% of update) but Math.sqrt gives other bits: not allowed (changes the simulation).
- A driver performance overlay (GPU %, IPS) now shows over the game in fullscreen: it hooks Direct3D programs; the user's
  driver setting, not the game.
