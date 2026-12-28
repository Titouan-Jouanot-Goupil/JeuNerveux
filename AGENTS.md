# Rules for any AI working on The Dark Cult's Hope

A Java 21 game on libGDX: the RPG that JeuNerveux becomes. `core`: rules and menus, Java's base module only. `art`: sprites, drawn at
build time. `gdx`: the game drawn and played with libGDX. `desktop-gdx`: its window on a computer. `android`: the phone app, a build of its own. `editors`: Swing tools that know nothing of the game. `tools`: checks and measures.

Read [HANDOFF-PHONE.md](HANDOFF-PHONE.md) first (where the project stands, what waits for the user) and
[PLAN-RPG.md](PLAN-RPG.md) (what is built next, in which order), then what your task needs:
[README-LARGE.md](README-LARGE.md) (how it is built and tested), [MECHANICS.md](MECHANICS.md) (every number), `FEATURE-*.md` (what was
already tried). Call things by the names of [words.md](src/main/resources/words.md). If `TESTS_METIERS.md` is there (it is not in git), read
its rules for the files you change, before and after.

Once per clone, turn on the check before each commit: `git config core.hooksPath tools/hooks`

## Keep the code clean

`gradlew check` (about 30 seconds) runs the tests and holds the code to `tools/quality-limits.properties`.

- **A check fails: mend the code.** Never raise a limit, remove a test or skip the hook (`--no-verify`). Only the user may allow it.
- The numbers got better: run `gradlew tightenLimits` and commit the file with your change.
- The limits are the worst allowed, not the aim. A method does one thing, in about 50 lines; its name says what. Look for an existing
  method before you write one; delete what nobody calls.
- A fixed bug gets a test that failed before the fix; so does a new rule: a method with `@Check("the rule")` in a class
  named `...Test`.
- Comments say why, in plain words, without version numbers. Rules never name a screen or a debug tool.
- A new text of the game gets its French line in the same commit (README-LARGE.md, "Languages").
- A failure is never silent: a save that cannot be written is told to the player.
- "AUDIT DUE" in the check's output: tell the user, and see README-LARGE.md, "Quality".

## Keep the game the same

- Cleaning and speeding up change nothing in play: `tools/bench/same.sh` before and after (README-LARGE.md, "Testing").
- JeuNerveux's saves (`.myapp/jeuNerveux`) are never read nor touched: the RPG has its own folder.
- No balance change unasked. Aim: an easy start, each zone harder than the one before, the dragon in about 24 hours
  (`tools/bench/dragon.sh`).
- **Tune, and test each tuning, twice: with rivals alone and with rivals in a team** (the user's rule: "it changes a lot", and the player can be
  alone, even forced to be when the rivals dislike them). `BOTS=HONORABLE` before `dragon.sh` plays a single rival, without it three
  who ally. Report both; if they are far apart, ask the user before choosing.
- **Nothing by magic** (the user, 2026-12-28): in the finished game every event has a real cause and real consequences, unless the story justifies it. A stand-in (a timer, a message alone)
  goes on the list "What still happens by magic" of PLAN-RPG.md.
- Decided by the user: a boss never grows stronger after a defeat; rivals start again with each cycle; charges have no time limit; health,
  damage and heals are told in numbers (since 2026-12-27; what else shows: `ui.properties`); the built game has no Swing.

## Ask the user first

- Before each push, naming the versions, and before merging into `master`. JeuNerveux is finished (5.31, on the branches `Incremental` and
  `master`): the RPG stays on the branches `rpg` and `phone` (with the phone app), versions 6.x, and each version of the plan waits for the user's word.
- Before installing or downloading anything, and before deciding anything new.

Never change, commit or delete the user's own files outside git (`src/main/resources/tuning.csv`, the PDFs in `docs/maps`). Stop only
programs you started. The user may be playing while you build: never write over files a running game reads. No personal data in a commit.

## Finish a step

One commit per step: `vX.Y.Z feat|fix|chore: ...`, the version raised in `build.gradle`, a milestone in
[MILESTONES.md](MILESTONES.md) with what was checked and how, and the documents brought up to date. Say what was not tested.
