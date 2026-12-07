# FEATURE-DIFFICULTY

## Goal
Make the game a real challenge ("roulette russe"): patience must not make progress safe. Full brief and every user
decision: HANDOFF-DIFFICULTY.md ("The user's direction", decisions 1-13). In short:
- New ladder: same species, slow steps inside a zone (x1.1-x2.5 power), elites > top regular, mini bosses > elites,
  boss on top; hard entry into the next zone.
- Real-play win targets: elite pack 1/2 (full army of the zone's best regular species), mini boss 1/3 (+ elite heroes),
  boss 1/5 (+ elite and mini boss heroes), next zone's first species ~1/5 (+ one boss copy or the boss hero; nearly
  impossible without). Tamed elite = 2-4x the best regular species; mini boss copy = 2-4x the strongest elite.
- New species for every boss and mini boss (no variants); zone 10 gets 5 elites (no mini bosses there).
- Spirit Bolt = 10% of the shaman's max health to every foe in the blast (#24).
- Camp huts heal the party 10%/s within 2 tiles (#11), bots too.
- No full army at a waystone start (#20): Companions only; walk back and farm the zone before (bots too).
- Keep: a death keeps level and xp; first mice 75%; Companions 5 ranks; old saves don't matter (bump SaveData.BALANCE).
- Done when: each change measured (paper bots first, then live, 48 bots) and committed as a milestone.

## Current state
- 2026-12-07, user's answers in this session:
  - Order: 1) Spirit Bolt, 2) new ladder (+ bots hunting elites / mini bosses), 3) huts, 4) waystone rule.
  - New species: Claude proposes names and looks (all 28 bosses / mini bosses + 2 zone-10 elites), user approves.
  - Extra risk idea accepted: packs of the next species roam into the farming grounds (after the main changes,
    measured on its own). Not wanted: less healing, costlier lost fights, regen only near huts.
- Method to hit real-play targets: (a) count Rally, War Cry, Spirit Bolt in BalanceSim, tune there; (b) spot-check a
  few fights in the real engine (jn.spawn) to see how far the sim is from real play.
- Boss copy (not set by the user): extend the pattern, 2-4x the strongest mini boss copy (zone 10: strongest elite).
- Step 1 (Spirit Bolt) COMMITTED v4.15.0 (M55). Zone-2 bench ZB1-8 (old) vs ZA1-8 (new), 24 bots, 60 min: deaths
  4.5 -> 4.5 a bot, best level median 8 -> 8, zone-2 boss beaten 6 -> 9. Paper fights leave the Bolt out.
- Paper baseline PA1-16 (v4.14.2, 48 bots, 380 min): zones 40 / 52 / 27 / 26 min, zone 5 at a median 150, 48/48.
- Species proposal written: docs/NEW-SPECIES.md (sent to the user, waiting for approval).
- Step 2 (ladder) started in the same tree (separate files from the Bolt; commit the Bolt alone first):
  - Progression: STEP_FIRST 1.25 -> STEP_LAST 2.0 per zone (power), ENTRY_STEP 2; speciesRung, rungAtShare,
    shareOfRung, meanStep. Zone span ~6.2 rungs (was 9-10), total ~70 rungs (was ~93).
  - AnimalType: specials sit at their copy rung (elites top + 1..2, minis + log2 2.5 / 3.5 over the strongest elite,
    boss + log2 3); wild = fix_wild x copy, x TANK health (elite 3, mini 8, boss 10). BOSS_HP / BOSS_DMG /
    MINI_SHARE gone. Rewards at the zone's top rung. wildRung from power for all special kinds. Phoenix relative to
    the dragon (fix_tamed 0.772).
  - Spawns pick by species share (Progression.rungAtShare, spreads x meanStep); Endless boss scale from topRung;
    bestiary strength from power; BotBrain prey gap x meanStep.
  - BalanceSim rewritten: abilities in fights (War Cry at 0.5 s, Bolt at 1 s every 16 s on half a pack / always the
    special kinds, Rally under 60% army or 50% self), targets ELITE 1/2, MINI 1/3, BOSS 1/5, ENTRY 1/5 (boss copy +
    heroes), no-copy report max 5%. Heroes: elites at a mini boss; elites + minis (top 5) at the boss and the entry.
    Two-rungs-below cap dropped. tuneWild = bisection with common random numbers (400 trials).
  - First tune running (build/bench/tune1.log).
- Entry setup (user confirmed 2026-12-07): army with one boss copy AND the zone's elite / mini boss heroes
  (a player brings them); "nearly impossible" (5% or less) = the same without the copy.
- User, 2026-12-07 after the first tune: boss / mini boss copies keep stacking (each kill adds one, as today);
  packs hold at most 10 creatures ("A pack should contain 10 members max"): wild creatures get stronger than their
  tamed copies (fix_wild tuned) where a bigger pack would be needed; elite packs are exactly one elite.
- Mini boss lairs (user chose 2026-12-07): mini bosses stand only at side gates; the world has side gates for zone
  1: 1, 2: 2, 3: 1, 4: 3, 6: 1, none in 5, 7, 8, 9 (world.properties gate.N.a). A mini boss with no side gate gets
  a lair of its own in its zone (fixed spot off the road, back 5 min after a kill), so every zone 1-9 has both.

## Test setup
- Build: `export JAVA_HOME="C:/Program Files/JetBrains/IntelliJ IDEA 2025.3/jbr" && ./gradlew classes -q`.
- Paper full: `ZONE=10 tools/bench/batch.sh PA paper 380 16` (48 bots, ~45 wall min). Live full: `real`, ~3 h.
- Zone-2 bench: `EXTRA=-Djn.botStartZones=2,2,2 ZONE=10 tools/bench/batch.sh <P> real 60 8` (24 bots), `bench.sh`.
- Compare: `tools/bench/zones.sh -v <runs>`, `pw.sh <runs>`. Logs in build/bench/logs.

## Key facts
- Live baseline v4.14.2 (48 bots, 380 min): zones 48 / 73 / 64 / 66 min, zone 5 at a median 259, all by 308.
  Deaths a bot per zone 0.6 / 4.5 / 2.2 / 1.2.
- Paper v4.13.0: zones 39 / 51 / 27 / 26, zone 5 at a median 153.
- Spirit Bolt sizes: shaman health at level L = 100 x rungMul(rung of L-1) x (1 + 0.12 Vitality); a skirmisher of the
  rung met at L has 40 x rungMul(rung of L) = 2.5 rungs more (x3.17). So the new Bolt = ~8% of that skirmisher's
  health without Vitality (old: 8% + 48 flat), and ~0.3% of a boss (old 2%). Stronger when over-levelled.
- Bots starting in zone 2 get campRank(u, 0) of every upgrade: 320 essence buys the Spirit Bolt (300).

## What works

## What didn't work

## Untested ideas
- Next-species packs roaming into the farming grounds (user said yes; after the main changes).
