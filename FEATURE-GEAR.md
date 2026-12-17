# FEATURE-GEAR

## Goal
Gold buys an armor and a staff for the shaman (asked 2026-12-17, rules GEAR-01 to GEAR-12 in TESTS_METIERS).
- One armor and one staff per zone (10 + 10), sold by the flock that roosts in that zone this season.
  The Roost Chart becomes worth a lot ("where it roosts, so having the potion to see where are birds worth it a lot").
- A fourth flock roosts in zones 7-10 (zones 8, 10, 9, 7 by season) and sells only armor and staff.
- 20 levels a piece, upgraded with gold at a camp hut. A new zone's piece starts at level 0, a bit above the old one at level 20.
- Armor: army +% health; the shaman twice that %. Staff: army +% damage; the shaman a fixed damage per level.
- Army bonus of zone z's piece (z = 1..10): 10% x (z - 1) + 2% + 0.4% x level: zone 1 2-10%, zone 10 92-100%.
- Staff, shaman: level 20 hits like one tamed creature of zone z's strongest species (D_z); each level the same step:
  D(z, L) = D_{z-1} + (D_z - D_{z-1}) x (L + 1) / 21 (D_0 = 0), added to his 12.
- Price: a piece and its 20 levels about 2 hours of that zone's gold: buying 30 min, levels 90 min, each level x1.08.
- Shaman's Mantle, Bark Hide, War Paint leave the shop; saves get the gold they paid back.
- Rivals buy and upgrade them like the player. A pure bonus: no pack, elite or boss gets stronger (no re-tune).

## Current state
- 2026-12-17: built and checked in 4.20.62 (player, shop, hut, save, refund, Ash Ravens, rivals live and on paper); docs
  (README, README-LARGE, MECHANICS, TESTS_METIERS GEAR-01..12) done. Not pushed (4.20.61 neither); no bot run (not asked).
- Left for later if the user asks: a live run to see when rivals really get their pieces; a play test of the feel (theirs).

## Design
- `game/Equipment`: names per zone, bonus formulas, prices, a small state {armorZone, armorLevel, staffZone, staffLevel}
  (zone -1 = none) used by SaveData (player) and BotShaman (rivals).
- Player: World.minionHpMul / minionDmgMul from the armor / staff; refreshPlayerStats: health x (1 + 2 x armor bonus),
  damage (12 + D) / 12 x DebugFlags.shamanAttack.
- Save keys: gear.armor.zone, gear.armor.level, gear.staff.zone, gear.staff.level. Kept across deaths and cycles (like gear).
- Merchants: FLOCKS 4, roostSeen "all" = 15 (was 7 in SaveData, ShopPanel).
- Shop: the flock's own items, then this zone's armor and staff (Buy, or Owned / You have a better one).
- Hut (CampPanel): two rows under the camp ranks: piece, level, bonus now and next, Upgrade for gold.
- Rivals: same state; live bot walks to a roosting flock of its zone when it can pay; paper bot buys when one roosts in
  its zone; levels at camp visits; muls in its power and fights on paper.

## Key facts
- Season = 2 game days = 48 min, a year 3.2 h (about one zone). A flock visits a zone of its route once a year.
- Flock routes (0-based zones, spring..winter): Finches 0,2,1,3; Cranes 2,4,5,3; Albatrosses 5,7,6,4; new 7,9,8,6.
- Every zone has up to 3 roost spots (WorldBuilder); zones 9-10 had spots but no route.
- Gold a minute in zone z (pricing): 4 packs x 5 x 1.6^(z-1): zone 1 20, zone 5 131, zone 10 1 374.
- Old gear max: +40% army health, +40% damage, +30% shaman health; prices 380 to 16 490 a rank.
- Shaman: 12 damage a hit every 0.6 s (`AdventureMode.SHAMAN_DMG`), health by level (`Progression.shamanHpMul`).
- Strongest species tamed damage: zone 1 Mole 4.0K, zone 2 Stag 2.7M, zone 3 Crocodile 4.1B ... (x ~1000 a zone, with tuning).

## Test setup
- `side.sh <snap> 4.20.62`, then `tool.sh <snap> <Tool> <name> ...` (build/bench/tmp):
  - GearShot62 with PATCH=gear62.pl (50 000 gold, old War Paint 2 / Bark Hide 1 / Mantle 3), -Dflock=1 or 3 (with -Djn.startRoost=3):
    refund, shop pictures, buy, levels at a hut, stats, save keys, a rival's buy.
  - BotShop62: a live rival 12 tiles from the Hearth Finches with gold. PaperGear62 (NEW=1 -Djn.startRoost=3 -Djn.speed=16 -Dwait=60): rivals on paper.
  - RavenShot62 (NEW=1 -Djn.startRoost=3): the ravens on their roost, the world map with 4 roosts.
- `java ... tools.BalanceSim gold`: price table.

## What works
- ShopPanel.buyPiece / CampPanel.upgradePiece as static methods: the panels' buttons and the tests share them.
- Rival: shopFlock (a flock roosting in its zone, a piece it can pay), BotBrain step 2b walks there (gives up after 300 s,
  retries 900 s later), paper buys at once; buyLevels in buyUpgrades, canBuy counts levels, reserve = its zone's pieces not bought.
- Results: refund 5 620 gold; zone 3 at 0: army x1.22, shaman x1.44, hit 12 -> 196M (Crocodile 4.06B); armor 20 levels 4 600 gold;
  live rival buys in 4 s; paper rival zone 1: both pieces and 40 levels; 0 exceptions everywhere.

## What didn't work
- Shop line "...at level 20 the shaman hits like a tamed X" in a 640 px panel: cut off; the panel is 720 px and the ranges "+22-30%".
- Hut row with 20 pips (8 px) next to the description: 141 px too wide for zone 10's staff; "Lv 7/20" text instead.
- Ash Ravens' label orange (232,100,42): the same as the Hearth Finches' on the map; violet (196,140,240).
- Test bot put in zone 3 at level 1: its zone is capped by the zone it earned (min(here, earned)), it walked home to zone 1.

## Untested ideas
