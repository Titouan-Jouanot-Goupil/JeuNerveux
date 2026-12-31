# Handoff: where The Dark Cult's Hope stands (after 6.16.1, 2026-12-31)

A brief for a new session: what is done and what waits. The rules to work by are in [AGENTS.md](AGENTS.md). Then read, by subject:
[README-LARGE.md](README-LARGE.md) (how the project is built and tested), [MECHANICS.md](MECHANICS.md) (the numbers), and the work
logs `FEATURE-*.md` (what was tried). The step-by-step story of the port is in
[docs/archive](docs/archive/HANDOFF-PHONE-STEPS-1-2.md).

## Starter prompt (copy into the new session)

> Read AGENTS.md, then HANDOFF-PHONE.md, and keep to their rules. Settle the open decisions with me before the step that needs them.

## Now

- **The game becomes an RPG, The Dark Cult's Hope, on the branch `rpg`**, versions 6.x. The user, 2026-12-25: "Yes, start building 6.0.0 on the rpg branch, will i be able to
  play and test the rpg idea ?" The order of the work is in [PLAN-RPG.md](PLAN-RPG.md), the design in [FEATURE-RPG.md](FEATURE-RPG.md) (kept whole). Each version of the
  plan waits for the user's word: they play, then say go on, change or stop.
- **JeuNerveux is finished**: 5.31.3, on `Incremental` and `master`, which get nothing of the RPG. Its saves (`.myapp/jeuNerveux`) are neither read nor touched: the RPG has
  its own folder, `.myapp/theDarkCultsHope`.
- **6.0.0**: two classes, the **Warrior** (close fighters) and the **Hunter** (shooters, which it trains), chosen at a camp hut with C. Without a class the game plays step for step
  as 5.31.3. With one, F12's bot reaches the end of zone 2 about 15% sooner (99 and 100 minutes instead of 116). Numbers in [MECHANICS.md](MECHANICS.md#classes). Nobody has played
  it by hand yet. Rivals have no class.
- **6.0.1 and 6.0.2**: the phoenix is reborn where it fell after 3 seconds, its hero takes 60 kills to level 20, and the wild one is a third as strong as it was, to be farmed: 5 to 18 kills in
  5 minutes with late parties. Numbers in PLAN-RPG.md, step 5.
- **The user's two criteria** for an enjoyable game, 2026-12-25: "challenging but not too hard", and classes with "really different gameplay but same odd of winning as long as we
  play well our class". 6.0.0 got 12 and 10 out of 20, with the reasons in PLAN-RPG.md: the Hunter is behind around level 8, and fights are decided before they start.
- **Later the gear defines the class**, without a switch; bosses teach powers, one at a time with early gear, several with late gear (the user, 2026-12-25): PLAN-RPG.md, step 2.
- **A new cycle keeps powers, gear, gold and the strongest hero, as a pet that follows your level, as a legacy**, resets the level, camp upgrades, essence and other heroes, and has stronger, corrupted versions of everything (the user, 2026-12-25): PLAN-RPG.md, step 7. Today enemies are only
  50% stronger there, so the last staff beats the first eight bosses in one hit (four of them tried).
- **6.1.0**: the first powers, called out with X: Piercing or Homing for the Hunter, Taunt or Thorns for the Warrior, learnt from the Rat King and the Alpha Fox, and archers that keep up with
  the stags. The user, 2026-12-25: "Finish completely the test build to check wether an rpg is good to play or not": **6.2.0 to 6.4.0 follow without waiting; no push without their word.**
- **6.2.0**: a village around the first camp hut: the Elder, the Trainer (lends an army for one fight), the Smith and the Keeper. Talks are written in `story.properties`, and the village remembers.
- **6.3.0**: the journal (J) and five quests in zone 1, written in `story.properties`. One, the riddle, can be lost to a rival.
- **6.4.0**: the stranger, one of the rivals, whose tracks lead into zone 2: help, refuse or warn the village; on Abomination it attacks. **Step 1 of the plan is whole: the version to judge.** Next: the user
  plays, then says go on, change or stop.
- **6.5.0**: what the user found while playing 6.4: V follows the next quest, talks told one story at a time with three answers at most, larger letters with the important words in color, a steady rabbit,
  the ally who hurt a creature most tames it, G leaves the wild alone, a fence and guards, and everybody can be brought down (back in the morning; K attacks the village). Walls wait for the first city, step 3.
- **6.6.0, on `phone`**: the phone app. The user, 2026-12-26: "Its an android, update the phone branch and make a phone compatible version on it that i can try directly on my phone." `phone` now holds the RPG as `rpg` does,
  plus the app (section "Android" below; README-LARGE.md, "Android"). Tried on a virtual phone only: the user's own phone, its speed and its sound are what to ask about first.
- **6.6.1, on `phone`**: what the user found on their own phone: the app closed at the end of the Trainer's fights, vertical black lines between tiles, a button to go on with a talk. All mended; the lines could only be imitated
  here: ask whether they are gone. If the app still closes, the error's page or the title says why: ask for a picture of it.
- **6.7.0, on `phone`**: gravel roads between the houses, guards with swords who walk their rounds and are weaker (six Moles bring one down), packs that come up to the fence and now and then try a gate. The user's own `ui.properties` is now the
  game's: leaderboard anywhere, no army columns in the bestiary, health and attack on the heroes' cards. Before, those three edits were only on their computer, never in a build. To ask after they played: are the guards too weak, are the visits too many?
- **6.7.1, on `phone`**: `gradlew gameExe` makes the game an .exe with its own Java (`build/exe/TheDarkCultsHope`). 6.7.2 gives it and the
  window an icon (the shaman's head) and zips it at the root to give away. The game itself is that of 6.7.0; no new app was made. The user thinks of sharing the final game this way; told to them:
  try it on another computer first, Windows warns since it is not signed, the licence was MIT up to 6.14.1, all rights reserved since.
- **6.7.3, on `phone`**: `gradlew gameInstaller` makes an installer. On a PC without Java the user had opened the .exe inside the zip, which cannot work. WiX 3.14.1 is unpacked in `WiX\3.14.1` in the user's home
  (they agreed to the download). **Settled:** "Windows works on a pc without java" (the user, 2026-12-26).
- **6.8.0, on `rpg` and `phone`**: the user found the phone version good and had `phone` merged into `rpg` (2026-12-26): both branches are the same from here. New: the army rests at a guarded camp outside the village while its shaman is inside,
  along the fence and far from the gates; only the strongest creature of heroes and army walks in with him. The same rule holds for the villages and cities to come (PLAN-RPG.md, step 3: one camp per gate for a city).
- **6.8.1, on `rpg` and `phone`**: straight paths wave less, and the army finds its way to its shaman on foot, along one path for all, instead of standing behind a rock and jumping to him (MECHANICS.md, "How the army follows"). The user
  thought of keeping the jump for weak phones; it costs nothing that could be measured on the computer, so it is gone everywhere. **To ask:** does it run well on their phone with a full army?
  6.8.2: whom the bosses of the army call outside no longer walks into the village with him.
- **Cities and villages, decided by the user on 2026-12-26**: cities in zones 4, 6 and 9, a little village like zone 1's in every other zone; zone 1's village becomes a city later. Any number of quests, fewer in a village (since 2026-12-27); the rivals do them too, and a few are only for the first shaman. Zone 1's city will stand in the middle of the zone; one starts in the shaman's old house, at today's start, and comes back after a fall to the hut of a village or city already found, no longer to a waystone (PLAN-RPG.md, step 3). Nothing of it is built.
- **Zone 1 also holds the tutorials and the first lines of the story** [user, 2026-12-26], at the start of a new game: written into PLAN-RPG.md, step 3, not built. When to build it is asked there ("To settle").
- **The rivals will look like their cult** [user, 2026-12-26]: the stranger's cloak, hood and lamp, one colour a personality for the lamp, instead of the player's own look. Written into PLAN-RPG.md, step 4, not built.
- **The staff and the armor worn will be seen on the player** [user, 2026-12-26]: PLAN-RPG.md, step 2, "for later" [user]. The designs of both are kept in [docs/looks](docs/looks/README.md).
- **The cult is always in the game, all five members** [user, 2026-12-26]: a new game will no longer ask which rivals. Written into PLAN-RPG.md, step 4, not built; today 0 to 5 are chosen, three by default. The pace has to be measured again with five, and with a single rival still, who stands for a player without allies [user].
- **6.8.3**, the game unchanged: each tuning is tested with rivals alone and in a team [user]. `dragon.sh` can now play a rival alone. The 5.31.0 curve is a team's: a lone rival is to be measured before the next tuning.
- **6.8.4**: Brannoc no longer says that the Hive Mother keeps a side gate: she has a lair, the Old Grey Badger keeps the gate.
- **6.8.5**: a build no longer stops a game started with `gradlew run`, which plays from a copy of its own (`desktop-gdx/build/play`). The user's game had stopped so on 2026-12-26, their save whole.
- **6.8.6**: on the phone the shaman walks at any angle, where the stick leans, no longer eight ways; the keys of a computer keep their eight. Waits for the
  user's word on their own phone.
- **6.8.7 and 6.8.8**: slanted paths wave the same on every side, and as much as the horizontal ones (two pictures the user sent from their phone: first too wavy on one side, then too straight).
- **Pushed on 2026-12-26**, on the user's word ("Push them"): `rpg` and `phone`, both at 6.8.8; then the plan's additions of that day, documents only ("You can push").
- **6.9.0 to 6.11.0, the user's lists of 2026-12-27** (their words in FEATURE-RPG.md, "The user's answers"; each version in MILESTONES.md, M259 to M273). **Pushed on 2026-12-27**, on the user's word ("you can push too"): `rpg` and `phone`.
  - 6.9.0: no Easy difficulty; a rival's army rests at the village's camp; who rests there heals, not the creature that walks with you nor those you call.
  - 6.9.1: Brannoc offers the class after the training; a "!" on the maps where a new quest waits; sharper faces in the talks.
  - 6.9.2: a color for each rank of reward (normal, rare, epic, legendary), for potions and for powers.
  - 6.9.3: "lone wolves": in an army mini bosses and bosses hold back (how much: 6.9.9); as heroes they give all their strength, and heroes reach 1.5 times further. The user's own way (bigger, or a larger hit box) was measured
    first and was not enough. A zone's boss falls: the small map opens on the zone.
  - 6.9.4: the stranger's prints beside zone 2's road; nobody gives that quest any more.
  - 6.9.5: the dark path: a village left with nobody standing darkens its zone, once and for good. What it opens is in PLAN-RPG.md, step 5.
  - 6.9.6: each elite lives in an enclosure of its zone's trees, rocks or crystals, and stays in it.
  - 6.9.7: a key given to a second control stays with the first too, red in both.
  - 6.9.8: a rival's army finds its way to its shaman by the same path-finding as the player's.
  - 6.9.9: in an army a mini boss or a boss is a little stronger than its zone's best ordinary species (1.05 to 1.3 times in real fights), one value each.
  - **Zone 3 waits for the user**: "no i will test it myself before any changements" (2026-12-27). Leave its guards alone until they say.
  - 6.9.10: their screen settings are the game's own, so health, damage and heals show in numbers; every rival starts in zone 1, no choice of it any more.
  - 6.9.11: a guide to potions, items, abilities and powers, and a card over each on the screen.
  - 6.10.0: defense and penetration for every living creature; health and strength stay small numbers, the fights as they were (MECHANICS.md, "Health, defense, strength and penetration").
  - 6.10.1: the stranger's prints leave the road for good.
  - 6.11.0: the whole game in French, chosen at the top right of the title screen. **Every new text needs its French line from now on** (README-LARGE.md, "Languages"). To ask: does the French read well to them?
  - 6.11.1: in French the wild is "la faune", as the user prefers, never "les sauvages".
  - 6.11.2: F11 stays in full screen, as a window without borders; the system's own full screen went to the taskbar when another window took the keyboard. To ask: does it stay on their own screen?
  - 6.12.0: 99 of each potion; Maren tells that the rivals are like other players, with no cheats (her words must stay true); a quest that can be had only once says so, and who loses the riddle keeps its essence.
    To watch: a draught costs 40 gold in every zone and there is no wait between two, so 99 of them may make the late bosses easy. Nothing changed there: the user's word first.
  - 6.13.0: the Windows program and its installer are light (30 MB instead of 79), and `gradlew gameInstaller -Pfirst=french` makes one that opens in French. The user asked for "the french Light version for windows"; sent to them.
  - 6.14.0: at Brannoc's, the answer that brings more (the Hive Mother left to him) is lit in gold; who kept her can still give her later, against the 50 essence.
- **6.11.1 to 6.14.0 pushed on 2026-12-27**, on the user's word ("Yes"): `rpg` and `phone`.
- 6.14.1: Brannoc gives 50 essence for bringing the Hive Mother, whether she is left to him or kept; given later, only the level of the staff, and nothing to pay (the user's rule). **Pushed on 2026-12-27**, on the user's word ("Push").
- **6.15.0**: the small points of the user's list of 2026-12-28 and the bugs of the audit. The first mini boss or boss of its species always joins a full army; armies far behind walk at 1.3 times their speed; every blow is told in numbers. The ten larger versions of that list wait in PLAN-RPG.md, before step 2. Its pace, not tuned: a team as before (17.8 to 20.9 hours), a lone rival about 2 hours sooner (19.8 to 21.1).
  - The pace of 6.10.0, measured both ways and not tuned again: the dragon after 17.7 to 21.9 hours in a team, 22.1 to 22.6 alone. In a team that is about 5 hours short of the aim, zones 6 to 10 too short (README-LARGE.md); alone only zone 8; to tune with the user's word once the species of step 2 are in.
  - Written into the plan only: roughly as many species of every class in every zone, for the same odds (step 2; too few shooters is why the user plays the Warrior alone), houses one enters, any number of quests, lairs with a corridor (step 3), the dark arc's condition (step 5).
- **6.16.0**: what the user's notes of 2026-12-31 (`TOREMOVE.md`, their own file) found broken, and their small changes: M281. The notes are whole in FEATURE-RPG.md; nine more versions and "The two cycles, the dragon and the phoenix" in PLAN-RPG.md.
- **6.16.1**: the licence is "all rights reserved" (their word). JeuNerveux on `master` and `Incremental` stays under MIT until they say otherwise.
- **6.15.0 to 6.16.1 pushed on 2026-12-31**, on the user's word ("New licence, then push"): `rpg` and `phone`. Their commits were given the new licence before the push, so MIT ends with 6.14.1.
- **Outplayed**: the user wants to record the game with it. Nothing to change in the game: its Screen recorder does it (README-LARGE.md, "Recording the game with Outplayed"). Not tried with a real recording.
- **Every open question of the plan was answered by the user on 2026-12-25** (table in FEATURE-RPG.md, "The user's answers"; those left are at the end of PLAN-RPG.md, some found on 2026-12-27 by reading the plan against itself).
- **5.31.1 to 5.31.3**: the audit of 5.31.0, on the incremental game alone (`AUDIT.md`, not in git: 15.0 out of 20 as found, 15.8 once fixed), and all its bugs fixed, "Fix all the bugs":
  six in the editors, some thirty in the rules, the rivals, the screens and the sound (MILESTONES.md, M232 to M234). No balance changed. 237 rule tests, 180 before.
- **5.31.0**: the game tuned to the 24-hour curve again, now that allies divide their kills: rivals near you beat the dragon after 20.5 to 26.7 hours, 24.3 in the
  middle, those far from you after 23.9 to 28.1. Zone 1's elites, mini bosses and boss are 5 times weaker than in 5.27.0, the others about half as strong.
- **5.30.1**: two bugs: a gate opened while the end of a run shows stayed open in the next cycle; a far rival on no zone's ground shared no kill.
- **5.30.0**: #63, allies in the same zone keep only a part of their power each, 40% x (1 + average / greatest): 100 and 100 make 160, 100 and
  25 only 81. The user chose this formula, and the same rules for the rivals of Hard and Abomination.
- **5.29.0**: #62, a boss or a mini boss gives the key of its gate, 1/n of it to each of n allies. Walk up to the gate with the whole key to open it, for
  everyone. The keys show on the screen (rule `show.hud_gate_keys`). Older saves keep their open gates.
- **5.28.0**: #60, allies in the same zone divide all a kill brings by their number, parts of a kill kept, whole numbers shown.
- **5.27.1**: #61, an Honorable never runs from the fight of its own challenge.
- **5.27.0**: the game tuned to the 24-hour curve. Rivals near you beat the dragon after
  25 hours in the middle (14.5 before), every zone longer than the one before; those far from you after 15 to 17 (5 to 6 before). Zone 1's elites, mini bosses and boss
  are 14 times as strong. F12's bot no longer gets stuck by foes that ignore it or in a dead end by a guard.
- **5.26.1**: two rivals allied held each other in a dead end of zone 7, for 5 hours; every rival turned back again and again at zone 8's
  entrance. Neither does any more.
- **5.26.0**: F12, Autopilot, **play**: a bot plays your shaman with the rivals' brain, by your own rules (README-LARGE.md, "Testing").
- **5.25.0**: rivals play each zone at their best: out of the lairs of bosses that would beat them, their boss from 60% odds, allies beside them
  counted, charges dashed through, blasts left. One rival alone in zone 8: a pointless boss fight in 4.4 hours instead of 14 in 6, no death instead of 12.
- **5.24.1**: rivals compare hunting, elites and mini bosses, with what a fight costs, where 5.24.0 only compared mini bosses with each other: zone
  6 lasts 91 minutes instead of 133. The dragon after 14.3 to 17.5 hours, about as before.
- **5.24.0**: rivals farm the mini boss that makes them grow the fastest, called back on the spot, as the user does: zone 2 after 12
  minutes instead of 19, zone 5 after 90 instead of 100. The dragon after 14.5 to 16.2 hours, as before.
- **5.23.2**: rivals neither hunt nor walk beside a boss that would beat them: most of their dragon fights were hunts gone wrong.
- **5.23.1**: whole games measured again, nothing changed: on Normal, rivals who share kills beat the dragon after 13.7 to 16.8 hours
  (20.8 to 30 before). Not tuned, as asked.
- **5.23.0**: #57, the game's words in one list ([words.md](src/main/resources/words.md)), shown on the title screen and in the pause menu.
- **5.22.0**: #58, a music for each zone, each boss, the menu, Endless and the phoenix, written as text (README-LARGE.md, "Writing
  music"). Never heard by anyone yet: the user's ear decides.
- **5.21.0**: #52, four difficulties chosen with a new game (Easy, Normal, Hard, Abomination): how rivals treat you and each other.
- **5.20.0**: #53, allies in the same zone share every kill in full (divided since 5.28.0). Rivals reach zone 3 after 46 minutes, zone 4 after 72.
- **5.19.0**: #54 and #56, rivals go to the next zone at once and call bosses back as the player does: zone 3 after 64
  minutes instead of 114.
- **5.18.0**: #55, a hero gains x0.4 at every level up to x9 at level 20; 800 kills for a regular species, 400 before.
- **5.17.0**: the Dune Sphinx, zone 4's third mini boss: none stands twice on the island any more. The bosses stay as they are
  ("The 10 bosses are fine, no need more"). 22 old pictures out.
- **5.16.0**: the maps mark every interest point of the zones entered (a "?" in the black), beaten ones too; a boss beaten
  reveals its zone through the fog; two explorer achievements (issue #59). The UI editor's "World map" tab sets all of it.
- **5.15.2**: wrong documents and scripts put right, dead code out; the tile map editor's commands work without a screen.
- **5.15.1**: tests for the rules nothing watched (109 rule tests then), none that holds by luck, and the build's gaps closed.
- **5.15.0**: the creature designer has a Feet tab: marks on the feet set how far a round of the steps goes, and the ground goes by in the
  preview.
- **5.14.3**: the editors' bugs found by the audit: nothing painted is lost without a word any more.
- **5.14.2**: the game's bugs found by the audit: runs left in flight, an Honorable that walked away from its own challenge, the world map behind the
  menus, rivals' bosses on paper.
- **5.14.1**: on the slow computer settings nothing shakes any more as the shaman walks: only the land is coarse, laid to the pixel.
- **5.14.0**: every species walks calmly and runs when it hurries, its feet planted, with landmarks on its feet that the build checks
  (`tools.Feet`; README-LARGE.md, "Drawing a species"). The pause menu stops every animation.
- **5.13.0:** every tile that was still old is drawn again at 32 squares, and so is the camp hut: the 18 grounds, water, bog and lava,
  what lies on the ground, gates, the classic maps' wall and paths (README-LARGE.md, "Rendering and performance"). Nothing is left at 16.
- **5.12.1:** the shaman and the rivals run with half as many steps for the same way (README-LARGE.md, "Drawing a species").
- **5.12.0:** a slow computer shows fewer pictures instead of playing in slow motion, and a Graphics menu lightens the drawing
  (30 pictures a second, coarse land, no weather). Minimum computer in README.md, partly estimated: no old computer was tried
  (README-LARGE.md, "Slow computers").
- **5.11.0:** trees and rocks drawn again at 32 squares a tile, larger than their tile; many together melt into one wood or ridge
  (README-LARGE.md, "Rendering and performance"). Walking, the island and the saves are the same.
- **5.10.0:** every species and the shaman breathe at rest, walk in 8 pictures and strike in 4; the steps follow the ground they
  cover, so no foot slides at any speed (README-LARGE.md, "Drawing a species"). About 80 MB more memory, the same frame rate.
- **5.9.0:** the shaman, the merchant birds and the phoenix in the sky are drawn again at 32 squares a tile too, with whole wing
  beats.
- **5.8.0:** the 152 species are drawn again at the designer's 32 squares a tile, twice as fine, with fur, scales, light and faces
  (README-LARGE.md, "Drawing a species"). Sizes, hit boxes and fights are the same.
- **5.7.0:** the balance editor is part of the creature designer (tabs Painting, All species, Spawn numbers, Check), and the tile map
  editor shows the tiles painted or made in the tile painter.
- **5.6.0:** grounds meet in waves with round corners, water, lava and bog move, and a tile painter (`:editors:tiles`): tiles, looks,
  borders, shores, new tiles in the zones chosen ([FEATURE-DESIGNERS.md](FEATURE-DESIGNERS.md)). Walking and the island are the same.
- **5.5.0:** a creature designer (`:editors:creatures`): paint a species square by square (32 a tile), five animations, its numbers, new
  species, a moving preview. The game draws the painted ones ([FEATURE-DESIGNERS.md](FEATURE-DESIGNERS.md)).
- **5.4.38:** the guards of zones 5 to 10 are tuned again, the dragon in about 24 hours with 5.4.35's quicker heroes.
- **5.4.37:** with F10 the maps show the phoenix and the merchants wherever they are.
- **5.4.36:** the UI editor has a tab per menu: when it opens, when each of its parts shows (95 rules in `ui.properties` today).
- **5.4.35:** a hero's last level is 20 (x9 power), about an hour of farming (more for the bosses of zones 6 to 10), one level a kill at most.
  **5.4.34:** the order [R] makes no enemy by itself, and an Honorable's challenge leaves 10 s. **5.4.33:** F12 over the pause menu.
- **5.4.32** makes zone 6's rock solid, closes a gap beside the side gate between zones 2 and 6, and tunes zones 8 to 10 again.
- **5.4.31** keeps the audit's gains: `gradlew check` refuses code worse than `tools/quality-limits.properties`, and so does each commit
  (`tools/hooks`, turned on for this PC). The audit of 5.13.0 (2026-12-23: 15.1 on average) had its bugs
  fixed in 5.14.0 to 5.15.2, but for what waits below; that of 5.31.0 in 5.31.1 to 5.31.3. That of 6.14.1 (2026-12-27: 14.7 as found) in 6.15.0, but for what waits below.
- **The port:** the game runs on libGDX alone (Windows, Linux, macOS); its built jar has no Swing. Android (step 3) came with 6.6.0.
- **5.4.20 to 5.4.30** answer the audit of 2026-12-22 (`AUDIT.md`: ten notes and what to do): files that survive a crash,
  rivals that start again with each cycle, one menu at a time, rule tests and a check on GitHub, dead code out, the giant methods cut into
  steps, comments and names cleaned, shorter documentation. Except for the fixes, a seeded game plays the same step for step.
  5.4.28 and 5.4.29 mend what two independent reviews then found; 5.4.29 changes the rules a little (peace, rage, later cycles).
- **Balance** (rules DIFF-01, TUNE-08): an easy start, every zone harder than the one before, the dragon in about 24 hours. On
  5.31.0's 9 games rivals beat it at 20.5 to 26.7 h, 24.3 in the middle; minutes a zone 41, 65, 101, 106, 117, 141, 180, 160, 265, 284.
  One set of 12 games moves a zone by about 20%. Rivals far from the player (paper): 23.9 to 28.1 h, 25.1 in the middle.

## Waiting for the user

| What | Detail |
|---|---|
| 6.0.0, to play | Does being a Warrior or a Hunter change the way they fight? Is one of them dull or too weak? |
| Species for each class | The goal is settled: roughly as many of every class in every zone (PLAN-RPG.md, step 2). How: change the way of fighting of some of today's close fighters and add some, or only add? |
| Taunt | Mostly a shield today, since foes turn on a Warrior's army by themselves (measured, PLAN-RPG.md, step 2). Give it a use of its own? |
| The classes' numbers | First guesses, measured in zones 1 and 2 only: [MECHANICS.md](MECHANICS.md#classes) |
| The curve | Tuned on rivals (5.31.0). Is the start easy for the user? Zone 1's elites, mini bosses and boss are 3 times as strong as until 5.26, 5 times weaker than in 5.27 to 5.30 |
| Sand Wyrm | A first try beats it in 39% of simulated fights, not 26%, since zone 4 has one more mini boss to make a hero of. `fix_wild` 0.485 gives 26% back |
| The music | Nobody has heard the 23 pieces: which ones to change? |
| Endless, wave 50 | The Ember Dragon there is 22 times as strong as the strongest creature of its wave, where the bosses of waves 40 and 60 are level with theirs or twice as strong (the audit). "We will see later for the endless run": wait for them. |
| A real slow computer | The Graphics menu's "Slow computer" on one, with its pictures a second (F3) |
| No OpenGL 2.0 | Such a computer gets a message, not the game. Shipping ANGLE would help some of them: a download, **ask** first |
| Play tests | The gates' keys (#62), fights beside an ally (#63), rivals at the side gates (#51), live saves from the editors, the curve, the creature designer and the tile painter |
| Rivals' potions | They heal 40%, the player's 25%; left as it is, since it touches the balance |
| Duels far from you | On paper the shaman that loses a duel always dies; near you it is nearly always only beaten and walks away. Left as it is, since it touches the balance |
| The dragon beaten far away | An allied rival who beats the Ember Dragon in your zone while you are far wins your cycle too, as #60 shares every kill. Keep it? |
| #46 | "H while walking" does nothing for them; not reproduced: which keys do they hold? |
| The phone app | On their own phone: is it fast enough (Menu, Graphics, "Slow phone" otherwise), does it sound right, are the letters and buttons large enough, are the buttons in the right places? |
| Audit | Done on 6.14.1 (`AUDIT.md`, in the main folder, not in git): nothing serious; its nine medium bugs and most of the small ones are fixed in 6.15.0. Left: the left column that can reach the order buttons (version 8 of their list), "too strong to care" (goes away with version 2), a kill of an ally lost during a Trainer's fight, saves of 6.4.0 to 6.9.3 whose Elder pays twice, a failed write as the window closes |

The user closes the issues themselves. `BalanceSim tune` still leaves zones 1-2 alone (`Tuning.SANDBOX_ZONES`) although they may now
be tuned: change it before the next tune they ask for.

## Decided

1. **libGDX**, one code for Windows, Linux, macOS, Android and iPhone. No other engine.
2. **Font:** Press Start 2P, a pixel font ("Keep the pixel font"). **Sprites:** an atlas baked at build time.
3. **The built game has no Swing**; building it with AWT is fine. The jar is not kept in git ("Jar outside git").
4. **For players:** the jar, and since 6.7.1 a Windows folder with an .exe and its own Java (`gradlew gameExe`) or an installer (`gradlew gameInstaller`).
5. **Speed:** never slower than the Swing game was (about 1 500 frames a second now against 550).
6. **Abomination shows no mercy:** no truce after a start ("Abomination is an Abomination to play so dont add the truce"). Rivals may kill the player again and
   again, at the waystone too: F12's bot died 3,400 times in a row in one game, and 62 times in 6.5 hours in zone 10. That is not a bug.

## Android (step 3)

Built in 6.6.0. How to build and install it: README-LARGE.md, "Android". What was tried and learnt: [FEATURE-PHONE.md](FEATURE-PHONE.md).

**Decided** (my advice, which the user took by asking for the app right after reading it, 2026-12-26): Android 8 and newer; the picture stays as it is, the controls in the black at its sides; a stick on the
left, the dash, abilities and items on the right, everything else behind one Menu button; larger letters and buttons; the game saves whenever the app leaves the screen.
Google's tools and a virtual phone were downloaded with their yes ("Tools + virtual phone").

**Played by the user on their own phone** (6.6.0): it installs and plays; what they found is mended in 6.6.1. **Not known yet:** which phone it is, its speed with hundreds of creatures, its sound by ear, Android 8 itself (only Android 14; the app's Java calls were compared with Android 8's list).
If a phone cannot keep up, ask: an optimisation never changes the game.

**Later, ask first:** the Play Store (the user's developer account, a key of its own, its rules), sharing saves between the computer and the phone.

## iPhone (step 4), web, Linux and macOS: later

**Decided by the user, 2026-12-26:** "We will make the game compatible with other platforms later". Windows and Android are the two that count for now; wait for their word before any of these.

- iPhone: needs a Mac with Xcode and a paid Apple account (the user's). libGDX runs Java there through MobiVM, whose support of Java 21
  classes (records, pattern matching) is uncertain: **test the core's real classes first**, before any other work. Its list of changes (version 3) speaks of Java 10 and 11.
- Web: only if the user wants it. No `java.nio.file` and no background threads there.
- Linux and macOS: the jar holds their libraries but was never tried there. The user declined a Docker test: ask before any download.
  GitHub lends Linux and Mac machines to public repositories for free: a check could start the game there at each push, when the time comes.

## How to check a change

The checks and the rules are in [AGENTS.md](AGENTS.md), the scripts in README-LARGE.md, "Testing". On this PC also:

- After a change of the balance: `tools/MechanicsTables.java` writes MECHANICS.md's tables again.
- Every test uses its own folders (`-Djn.saves`, `-Duser.home`): the scripts do it. Tests with real key presses need the user's game
  windows closed.
- `build/bench/tmp` (this PC only) holds release helpers: `ship.sh` (version, jar, milestone, commit).
- Never compile into the project's own `build/classes`: the bench scripts build in copies.
- Java: IntelliJ's JBR 21. No gh and no python here.
