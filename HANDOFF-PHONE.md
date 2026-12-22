# Handoff: where JeuNerveux stands (after 5.4.31, 2026-12-22)

A brief for a new session: what is done and what waits. The rules to work by are in [AGENTS.md](AGENTS.md). Then read, by subject:
[README-LARGE.md](README-LARGE.md) (how the project is built and tested), [MECHANICS.md](MECHANICS.md) (the numbers), and the work
logs `FEATURE-*.md` (what was tried). The step-by-step story of the port is in
[docs/archive](docs/archive/HANDOFF-PHONE-STEPS-1-2.md).

## Starter prompt (copy into the new session)

> Read AGENTS.md, then HANDOFF-PHONE.md, and keep to their rules. Settle the open decisions with me before the step that needs them.

## Now

- **Git:** GitHub has `phone` at 5.4.31 and `master` at 5.4.18 (`c346626`). Merge into `master` only when the user asks.
- **5.4.31** keeps the audit's gains: `gradlew check` refuses code worse than `tools/quality-limits.properties`, and so does each commit
  (`tools/hooks`, turned on for this PC). The next audit is due at milestone M194.
- **The port:** the game runs on libGDX alone (Windows, Linux, macOS); its built jar has no Swing. Android (step 3) waits: the user said
  "Stay at step 2 for now".
- **5.4.20 to 5.4.30** answer the audit of 2026-12-22 (`AUDIT.md`: ten notes and what to do): files that survive a crash,
  rivals that start again with each cycle, one menu at a time, 46 rule tests and a check on GitHub, dead code out, the giant methods cut into
  steps, comments and names cleaned, shorter documentation. Except for the fixes, a seeded game plays the same step for step.
  5.4.28 and 5.4.29 mend what two independent reviews then found; 5.4.29 changes the rules a little (peace, rage, later cycles).
- **Balance** (rules DIFF-01, TUNE-08): an easy start, every zone harder than the one before, the dragon in about 24 hours. On
  5.4.29's rules 54 rivals of 54 beat it, at 18.6 to 26.2 h, 22.3 in the middle (23.8 before, same 18 seeds). **Zones 8 to 10 went
  flat:** minutes a zone 31, 56, 88, 103, 120, 133, 202, 175, 185, 194; the last four were 192, 186, 201, 269.

## Waiting for the user

| What | Detail |
|---|---|
| Howling Peaks (zone 6) | Since 2.3.0 its inner walls and rocks can be walked through (`WorldLand.PEAKS_WALL` is grass; the gates hold). Making them solid needs a new `WorldBuilder.VERSION` and a check of the 24-hour curve |
| Zones 8 to 10 | No longer harder one after the other since 5.4.29's fixes (DIFF-01); `GUARD_POWER` of these zones, then 12 whole games (30 minutes). After the Howling Peaks' walls, if they change |
| Play tests | Rivals at the side gates (#51), live saves from the editors, the curve |
| Rivals' potions | They heal 40%, the player's 25%; left as it is, since it touches the balance |
| #46 | "H while walking" does nothing for them; not reproduced: which keys do they hold? |
| Android | The decisions below |

The user closes the issues themselves. `BalanceSim tune` still leaves zones 1-2 alone (`Tuning.SANDBOX_ZONES`) although they may now
be tuned: change it before the next tune they ask for.

## Decided

1. **libGDX**, one code for Windows, Linux, macOS, Android and iPhone. No other engine.
2. **Font:** Press Start 2P, a pixel font ("Keep the pixel font"). **Sprites:** an atlas baked at build time.
3. **The built game has no Swing**; building it with AWT is fine. The jar is not kept in git ("Jar outside git").
4. **For players:** "Only a jar for now": no installers.
5. **Speed:** never slower than the Swing game was (about 1 500 frames a second now against 550).

## Android (step 3)

Everything marked **ask** is the user's to decide first.

- **Ask** before installing the Android SDK and the Android Gradle plugin.
- **Ask** the oldest Android supported. `java.nio.file` exists from Android 8 (API 26); older needs a storage interface for saves
  (`utils/SafeFile`, `FileUtils`, `SaveData`, `Achievements`, `Records`, `Tuning`, `WorldStore`).
- **Ask** what to do with the screen: the game is 4:3 (768 x 576), phones about 19.5:9. Black bars, or a wider view of the world with the
  menus in the middle.
- **Ask** the touch controls: a stick or tap to move, buttons for abilities, items, map and camp. Every action of
  `handler/Keybinds` needs one, and the panels bigger targets.
- A new module beside `desktop-gdx`, on the same `core` and atlas. What it must provide: `core.Host` and `core.Input`, a `core.Gfx`
  and `core.Art` (most of `GdxGfx`, `GdxPages`, `GdxArt`, `GdxTiles`, `GdxFonts` can be shared), `Pixels.png`, the music.
- Resources load through the class loader today: `Gdx.files.internal` on phones.
- Save on `pause()`: Android may close a game in the background at any time.
- Measure on a real phone: memory (an app gets 256 to 512 MB) and speed with hundreds of creatures. If it cannot keep up, ask: an
  optimisation never changes the game.
- The Play Store needs the user's developer account.

## iPhone (step 4) and web

- iPhone: needs a Mac with Xcode and a paid Apple account (the user's). libGDX runs Java there through MobiVM, whose support of Java 21
  classes (records, pattern matching) is uncertain: **test the core's real classes first**, before any other work.
- Web: only if the user wants it. No `java.nio.file` and no background threads there.
- Linux and macOS: the jar holds their libraries but was never tried there. The user declined a Docker test: ask before any download.

## How to check a change

The checks and the rules are in [AGENTS.md](AGENTS.md), the scripts in README-LARGE.md, "Testing". On this PC also:

- After a change of the balance: `tools/MechanicsTables.java` writes MECHANICS.md's tables again.
- Every test uses its own folders (`-Djn.saves`, `-Duser.home`): the scripts do it. Tests with real key presses need the user's game
  windows closed.
- `build/bench/tmp` (this PC only) holds release helpers: `ship.sh` (version, jar, milestone, commit).
- Never compile into the project's own `build/classes`: the bench scripts build in copies.
- Java: IntelliJ's JBR 21. No gh and no python here.
