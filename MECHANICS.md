# The Dark Cult's Hope - Strength and health mechanics

What makes the **shaman**, the **army**, the **heroes** and their enemies stronger, with the numbers the game uses today.

- The tables between `<!-- table -->` marks are written by the game itself. After a change of balance, write them again:
  `java -cp TheDarkCultsHope-<version>.jar tools/MechanicsTables.java` (in the project's folder).
- Why a number is what it is, and what it was before: [MILESTONES.md](MILESTONES.md).
- Rules live in the package `com.example.app.game` unless noted.

**Contents:** [The four stats](#health-defense-strength-and-penetration) - [Species ladder](#the-species-ladder) - [Elites, mini bosses and bosses](#elites-mini-bosses-and-bosses) -
[Shaman](#shaman) - [Classes](#classes) - [Army](#army) - [Heroes](#heroes) - [Levels and rewards](#levels-and-rewards) -
[Gear and items](#gear-and-items) - [Camp upgrades](#camp-upgrades) - [Wild creatures](#wild-creatures) -
[Rival shamans](#rival-shamans) - [Achievements](#achievements) - [How it is tuned](#how-it-is-tuned)

## Health, defense, strength and penetration

Every living creature, shaman, guard and villager has four stats (`Points`, `Stats`):

- **A blow** takes `strength x 2^((penetration - defense) / 10)` health: each 10 points of penetration above the defense it meets double it,
  each 10 below halve it. Heals of the army count the same way.
- **Toughness** = health x 2^(defense / 10), what a body withstands; **force** = strength x 2^(penetration / 10), how hard a blow lands. All
  the rules, the rivals and the simulator weigh one creature against another with these two (`Unit.toughness`, `Unit.force`).
- **Why:** toughness and force grow x1.59 a rung, 10^30 from the first species to the dragon. 92.55% of that growth is points
  (`Points.SHARE`), so health and strength stay small: nobody has 100 000 health. A fight ends as it did when health alone grew.
- **Shell** (column `shell` of `creatures.csv`, in points): more defense than its rung gives and less health, or the reverse below 0. Golems,
  knights, beetles and scaly ones have one; bears, trolls, mammoths, giants and slimes are the reverse. An ordinary blow sees no
  difference. **Venom and piercing shots go through half of a shell** (`SHELL_PASSED`): 1.41 times as much against a golem's 10 points.
- **Bosses and mini bosses are mostly health:** a boss has more than any ordinary species of its zone, wild, tamed or a hero.

## The species ladder

The army's strength comes from **which species** it is made of. To beat a species you need an army of the one just below it,
so you climb the ladder one capture at a time.

- **Total power** of a creature = square root of (health x defense) x strength x penetration x its blows a second, defense and penetration
  counting as what they multiply by (`Stats.power`): the square root of its toughness times its force per second.
- Inside a zone, each species has the zone's **step** times the power of the one before it; the zone's weakest species has
  the same step over the strongest of the zone before (`Progression.ZONE_STEPS`).
- A **rung** is a doubling of the power: toughness and force both x1.59. Toughness = 40 x 1.59^rung, force = 5 x 1.59^rung, each
  times the role's shape and a correction.
- The **role** (tank, swarm, assassin...) only moves power between toughness and force. The **correction** (`fix_tamed` in
  `creatures.csv`) makes up for behaviours: an exploder dies in its blast, a healer lasts longer.
- A regular species fights in the wild **exactly like its army copy**.

<!-- table: zones -->
| Zone | Species | Step | Shaman's level | Weakest | Strongest | Its stats in your army | Guards' pace |
|---|---|---|---|---|---|---|---|
| 1 Whisper Meadow | 10 | x1.6 | 1 - 4 | Mouse | Mole | 60 hp, 38 def, 6.6 str, 38 pen | x0.15 |
| 2 Thornwood Forest | 9 | x1.9 | 5 - 8 | Fox | Stag | 77 hp, 89 def, 8.5 str, 89 pen | x0.4 |
| 3 Mirefen Swamp | 10 | x2.2 | 9 - 12 | Leech | Crocodile | 80 hp, 164 def, 12 str, 159 pen | x2.4 |
| 4 Sunscorch Dunes | 10 | x2.5 | 13 - 16 | Fire Ant Swarm | Sandworm | 243 hp, 236 def, 19 str, 241 pen | x2 |
| 5 Redrock Canyon | 10 | x2.8 | 17 - 20 | Coyote | Rock Golem | 277 hp, 342 def, 22 str, 332 pen | x2.8 |
| 6 Howling Peaks | 8 | x3.1 | 21 - 24 | Wolf | Troll | 1294 hp, 407 def, 34 str, 413 pen | x4.8 |
| 7 Frostveil Tundra | 10 | x3.3 | 25 - 28 | Snow Owl | Mammoth | 2292 hp, 513 def, 61 str, 519 pen | x4.6 |
| 8 Glimmer Grotto | 9 | x3.5 | 29 - 32 | Spore Shooter | Crystal Golem | 1317 hp, 630 def, 106 str, 620 pen | x4.5 |
| 9 Ashen Wastes | 10 | x3.7 | 33 - 36 | Fire Imp | Magma Golem | 2607 hp, 746 def, 210 str, 736 pen | x6.3 |
| 10 Dragon's Maw | 7 | x3.9 | 37 - 40 | Dragon Whelp | Obsidian Knight | 4107 hp, 831 def, 330 str, 821 pen | x7.5 |
<!-- end -->

Big numbers are shortened: K, M, B, T, Qa, Qi, Sx, Sp, Oc, No, Dc, then Ud, Dd, Td, Qad, Qid, Sxd, Spd, Ocd, Nod, Vg.

### Packs

<!-- table: packs -->
| Zone | Packs (creatures, each size as likely) |
|---|---|
| 1 | **1-6** Mouse, Rat, Sparrow, Frog; **1-7** Bee Swarm, Rabbit, Squirrel; **1-8** Hedgehog, Beetle, Mole |
| 2 | **3-9** Fox, Owl; **4-10** Forest Sprite, Wildcat, Badger; **3-8** Goblin Archer; **3-7** Boar, Stag; **6-10** Forest Spider |
| 3 | **1-10** all |
| 4 | **1-10** all |
| 5 | **1-10** all |
| 6 | **1-10** all |
| 7 | **1-10** all |
| 8 | **1-10** all |
| 9 | **1-10** all |
| 10 | **1-10** all |
<!-- end -->

The average pack of a zone gives the same whatever the size of its packs: small packs have richer creatures. An elite is
alone, a boss comes with 3 creatures, a mini boss with 2.

On screen a species has a fixed size, from x0.8 (its zone's weakest) to x1.2 (its strongest); the hitbox does not change.

## Elites, mini bosses and bosses

| Kind | Per zone | Where | Hero after |
|---|---|---|---|
| **Elite** | 3 | In its enclosure, 40-60 tiles off the road past the zone's first quarter: a clearing 6 tiles around, shut in by the zone's own trees, rocks or crystals, with a way in on the side one comes from the road. It never leaves it, not even hungry: 6.5 tiles from the middle it turns back and heals. Also 1 pack in 50 **at night** (Adventure) | 3 defeats |
| **Mini boss** | 2 (zones 1-9; 3 in zone 4, which has three side gates) | At a side gate, whose key it gives, or in a lair off the road | 3 defeats |
| **Zone boss** | 1 | At the gate to the next zone, whose key it gives | 3 defeats |

All of them always join the army when beaten; a full army makes room for any elite, and for the first mini boss or boss of its
species, in the place of its weakest creature, and the player is told who left; for another of the same only when it is stronger than the weakest. They come back **5 minutes** later, **never stronger than
before**. Each has three states:

1. **Army copy**: what you tame. An elite is worth about as much as the zone's strongest species: 0.37 to 7 times its power by its four stats alone (table below). Mini bosses and bosses are **lone
   wolves**: at their best as the only one of their species, they hold back in an army. There a copy is a little stronger than one of the zone's
   strongest species: a full army of them beats a boss 1.05 to 1.3 times as strong as an army of that species does. This was measured in the
   game, one by one (column `army` of `creatures.csv`). The table gives the power their four stats make: it reads lower for those whose special
   attacks do the rest, and higher for the large ones, who leave each other less room around a foe. Those they call are held back as much. A
   tamed boss is drawn at 55% of its size, with a silver crown.
2. **Hero**: becoming a hero gives a creature its full potential. A mini boss's hero has 10 or 14 times the power of the zone's strongest
   species, a boss's 3 times that of the strongest mini boss, then a correction for its behaviour; the others start with their copy's
   strength. Then it levels up (see [Heroes](#heroes)).
3. **Wild**: an elite is its copy. A mini boss withstands 8 times as much as its hero, a boss 10 times, all of it in health, then a correction
   (`fix_wild`). All are then multiplied by the **guards' pace** of the zone (table above), which sets how long a zone lasts.

Power is compared below with the zone's strongest regular species. "First win before the pace": how often a full army of that
species with the heroes due there beats it the first time in the simulator, before the guards' pace makes it stronger (column `win` of
`creatures.csv`).

<!-- table: guards -->
| Zone | Guard | Kind | Wild stats | Health in your army | Wild power | Army copy's power | Hero's power | First win before the pace |
|---|---|---|---|---|---|---|---|---|
| 1 | Thornback Hare | elite | 37 hp, 18 def, 5.7 str, 15 pen | 43 | x0.09 | x0.61 | x0.61 | - |
| 1 | Hornet Queen | elite | 44 hp, 17 def, 6.6 str, 18 pen | 48 | x0.14 | x0.92 | x0.92 | - |
| 1 | Meadow Lynx | elite | 45 hp, 11 def, 6.4 str, 21 pen | 49 | x0.15 | x1 | x1 | - |
| 1 | Old Grey Badger | mini boss | 463 hp, 26 def, 3.6 str, 36 pen | 63 | x0.95 | x0.96 | x4.08 | 49% |
| 1 | Hive Mother | mini boss | 495 hp, 26 def, 3.6 str, 37 pen | 63 | x1.05 | x0.79 | x5.66 | 51% |
| 1 | Rat King | **boss** | 924 hp, 31 def, 3.1 str, 50 pen | 94 | x3.59 | x0.86 | x13 | 32% |
| 2 | Thorn Wolf | elite | 72 hp, 75 def, 8.9 str, 75 pen | 76 | x0.32 | x0.79 | x0.79 | - |
| 2 | Shadow Owl | elite | 57 hp, 78 def, 9.2 str, 78 pen | 61 | x0.4 | x1 | x1 | - |
| 2 | Bark Golem | elite | 49 hp, 89 def, 3.5 str, 81 pen | 52 | x0.17 | x0.43 | x0.43 | - |
| 2 | Elder Stag | mini boss | 801 hp, 88 def, 7.2 str, 96 pen | 98 | x4.7 | x1.3 | x7.86 | 34% |
| 2 | Goblin Chief | mini boss | 746 hp, 91 def, 6.7 str, 99 pen | 95 | x5.77 | x1.25 | x9.86 | 35% |
| 2 | Alpha Fox | **boss** | 1553 hp, 90 def, 4.9 str, 110 pen | 153 | x12 | x1.22 | x17 | 24% |
| 3 | Venom Eel | elite | 85 hp, 161 def, 24 str, 161 pen | 82 | x3.06 | x1.28 | x1.28 | - |
| 3 | Gloom Moth | elite | 88 hp, 164 def, 14 str, 164 pen | 86 | x2.26 | x0.94 | x0.94 | - |
| 3 | Snapjaw Turtle | elite | 71 hp, 175 def, 5 str, 167 pen | 69 | x0.89 | x0.37 | x0.37 | - |
| 3 | Mire Ogre | mini boss | 1017 hp, 179 def, 7.4 str, 190 pen | 107 | x33 | x0.93 | x3.66 | 44% |
| 3 | Leech Mother | mini boss | 1065 hp, 178 def, 7.2 str, 190 pen | 111 | x32 | x0.53 | x5.05 | 46% |
| 3 | Bog Hydra | **boss** | 1941 hp, 179 def, 9.2 str, 193 pen | 165 | x70 | x1.05 | x21 | 24% |
| 4 | Mirage Djinn | elite | 237 hp, 241 def, 47 str, 241 pen | 226 | x2.16 | x1.08 | x1.08 | - |
| 4 | Sun Scarab | elite | 138 hp, 252 def, 9.7 str, 244 pen | 132 | x0.76 | x0.38 | x0.38 | - |
| 4 | Dune Stalker | elite | 146 hp, 241 def, 27 str, 247 pen | 140 | x3 | x1.5 | x1.5 | - |
| 4 | Bandit King | mini boss | 2288 hp, 257 def, 15 str, 270 pen | 264 | x40 | x1.02 | x5.41 | 45% |
| 4 | Sandstorm Scorpion | mini boss | 1162 hp, 263 def, 10 str, 271 pen | 135 | x27 | x0.86 | x4.62 | 46% |
| 4 | Dune Sphinx | mini boss | 2528 hp, 256 def, 15 str, 270 pen | 258 | x41 | x0.48 | x7.57 | 41% |
| 4 | Sand Wyrm | **boss** | 5072 hp, 254 def, 16 str, 274 pen | 444 | x76 | x1.08 | x24 | 39% |
| 5 | Copperback Lizard | elite | 243 hp, 341 def, 46 str, 335 pen | 228 | x3.32 | x1.19 | x1.19 | - |
| 5 | Thunder Hawk | elite | 252 hp, 339 def, 40 str, 339 pen | 253 | x3.66 | x1.31 | x1.31 | - |
| 5 | Cliff Ogre | elite | 383 hp, 336 def, 28 str, 342 pen | 385 | x2.59 | x0.92 | x0.92 | - |
| 5 | Goblin Warlord | mini boss | 1971 hp, 361 def, 25 str, 364 pen | 200 | x63 | x0.53 | x6.42 | 47% |
| 5 | Stone Ram | mini boss | 1928 hp, 361 def, 26 str, 363 pen | 207 | x61 | x1.03 | x9.72 | 44% |
| 5 | Canyon Behemoth | **boss** | 8803 hp, 349 def, 28 str, 369 pen | 753 | x136 | x1.23 | x29 | 23% |
| 6 | Wind Spirit | elite | 1029 hp, 421 def, 202 str, 421 pen | 954 | x12 | x2.52 | x2.52 | - |
| 6 | Storm Griffin | elite | 723 hp, 424 def, 116 str, 424 pen | 671 | x14 | x2.95 | x2.95 | - |
| 6 | Rockhide Yak | elite | 1328 hp, 423 def, 40 str, 427 pen | 1232 | x5.49 | x1.14 | x1.14 | - |
| 6 | Harpy Queen | mini boss | 8661 hp, 435 def, 48 str, 450 pen | 895 | x146 | x0.83 | x7.9 | 44% |
| 6 | Avalanche Troll | mini boss | 9009 hp, 433 def, 33 str, 454 pen | 876 | x126 | x0.72 | x6 | 43% |
| 6 | Wolf Alpha | **boss** | 18.5K hp, 433 def, 41 str, 458 pen | 1510 | x299 | x0.71 | x27 | 22% |
| 7 | Ice Serpent | elite | 890 hp, 526 def, 234 str, 527 pen | 850 | x11 | x2.31 | x2.31 | - |
| 7 | Aurora Stag | elite | 1170 hp, 530 def, 129 str, 530 pen | 1116 | x6.35 | x1.38 | x1.38 | - |
| 7 | Frost Giant | elite | 1804 hp, 528 def, 51 str, 533 pen | 1722 | x3.32 | x0.72 | x0.72 | - |
| 7 | Ice Wyrm | mini boss | 8178 hp, 550 def, 79 str, 557 pen | 796 | x145 | x0.93 | x7.23 | 42% |
| 7 | Yeti Chieftain | mini boss | 15.8K hp, 541 def, 76 str, 558 pen | 1588 | x154 | x0.68 | x9.37 | 48% |
| 7 | Frost Mammoth | **boss** | 34.3K hp, 538 def, 81 str, 562 pen | 2706 | x287 | x0.89 | x31 | 23% |
| 8 | Lantern Wisp | elite | 1466 hp, 627 def, 137 str, 627 pen | 1324 | x1.74 | x0.39 | x0.39 | - |
| 8 | Amethyst Spider | elite | 1207 hp, 635 def, 480 str, 630 pen | 1090 | x17 | x3.73 | x3.73 | - |
| 8 | Cave Basilisk | elite | 1625 hp, 638 def, 254 str, 633 pen | 1468 | x9.37 | x2.08 | x2.08 | - |
| 8 | Myconid Elder | mini boss | 16.4K hp, 650 def, 129 str, 660 pen | 1703 | x163 | x0.55 | x6.31 | 46% |
| 8 | Deep Worm | mini boss | 15.8K hp, 651 def, 133 str, 660 pen | 1626 | x170 | x0.63 | x9.59 | 42% |
| 8 | Crystal Queen | **boss** | 30.6K hp, 648 def, 103 str, 667 pen | 2472 | x268 | x0.7 | x18 | 25% |
| 9 | Cinder Wraith | elite | 6043 hp, 746 def, 1187 str, 746 pen | 5370 | x14 | x2.22 | x2.22 | - |
| 9 | Ember Lynx | elite | 3517 hp, 749 def, 989 str, 749 pen | 3126 | x24 | x3.86 | x3.86 | - |
| 9 | Slag Brute | elite | 2164 hp, 761 def, 416 str, 753 pen | 2061 | x11 | x1.7 | x1.7 | - |
| 9 | Hellhound Alpha | mini boss | 20.4K hp, 776 def, 259 str, 779 pen | 2092 | x228 | x0.76 | x6.84 | 43% |
| 9 | Fire Giant | mini boss | 20.8K hp, 775 def, 201 str, 782 pen | 2065 | x212 | x0.67 | x6.06 | 42% |
| 9 | Magma Titan | **boss** | 39.5K hp, 774 def, 201 str, 787 pen | 3217 | x400 | x0.95 | x18 | 23% |
| 10 | Dragon Priest | elite | 9180 hp, 833 def, 861 str, 833 pen | 8343 | x8.32 | x1.11 | x1.11 | - |
| 10 | Lava Drake | elite | 8998 hp, 841 def, 2045 str, 836 pen | 8177 | x53 | x7.07 | x7.07 | - |
| 10 | Kobold Warlord | elite | 9000 hp, 844 def, 1404 str, 839 pen | 8180 | x37 | x4.97 | x4.97 | - |
| 10 | Ember Dragon | **boss** | 66.3K hp, 861 def, 476 str, 869 pen | 5263 | x540 | x1.12 | x9.61 | 22% |
<!-- end -->

- **Healing:** 1% of their health a second in a fight, 10% out of one (no target and 2 s without a hit).
- **Attacks:** melee bosses slam (1.3 hits on up to 6 creatures every 7 s), summoners call 2 creatures (3 when enraged)
  every 9 s, chargers charge again every 4 s, many-headed ones shoot two more foes. Under 30% health it is
  enraged (attacks every 0.75 of its time, +15% speed) until it is healed to the full.
- **Calling one back:** stay 10 s inside the ring of a beaten boss or mini boss and it appears at once (`BossCall`); rivals too.
- **Keys** (`GateKeys`): a boss gives the key of the gate to the next zone, a mini boss that of its side gate (a lair and the dragon keep none).
  n allies in the same zone get 1/n of it each, so they beat it n times. A shaman within 3 tiles of the shut gate with a whole key opens it, for
  everyone and for good; every key of that gate, whole or not, is then gone. A death keeps the keys, a new cycle does not.
- **Ember Dragon:** its first defeat wins the cycle (+300 essence). When that run ends, the next cycle starts: enemies 1.5
  times as tough and as hard in the second cycle, 2 in the third, 2.5 in the fourth (part of it in points), rewards +25% (the rivals' too), bosses, waystones and rivals start again.
- **Ashborn Phoenix**, a legend: flies between the islets of the sea, with a third of the dragon's health and hits, a flame nova every
  8 s and one rebirth at half health; tamed, it is about as strong as the dragon. Twice the dragon's rewards. Reborn where it fell 3 seconds
  after its death, so that it can be hunted again and again; left alone, it flies on to another islet.

## Shaman

100 health and 12 damage a hit every 0.6 s, reach 1 tile, 215 pixels a second.

### Health

- **Level:** what he withstands follows the creatures of the level before his; levels 1 and 2 share 100 health (`Progression.shamanToughness`). As
  theirs, most of it is defense.
- **Vitality** (camp): +12% a rank. **Armor:** see [Gear](#gear-and-items). A level up heals him fully.

<!-- table: health -->
| Level | Shaman's health, defense | Species of that level | Hits of one of them to kill him |
|---|---|---|---|
| 1 | 100, 0 | Mouse - Sparrow | 10 to 20 |
| 2 | 100, 0 | Frog - Rabbit | 5 to 8 |
| 3 | 106, 11 | Squirrel - Hedgehog | 5 to 8 |
| 4 | 113, 22 | Beetle - Mole | 6 to 13 |
| 5 | 120, 33 | Fox - Forest Sprite | 5 to 9 |
| 6 | 127, 43 | Goblin Archer - Wildcat | 3 to 4 |
| 7 | 137, 57 | Badger - Boar | 5 to 10 |
| 8 | 148, 70 | Forest Spider - Stag | 5 to 7 |
| 9 | 159, 83 | Leech - Toad | 3 to 9 |
| 13 | 230, 150 | Fire Ant Swarm - Cactling | 1 to 6 |
| 17 | 360, 229 | Coyote - Bat | 1 to 5 |
| 21 | 594, 319 | Wolf - Mountain Goat | 1 to 4 |
| 25 | 949, 403 | Snow Owl - Penguin | 1 to 4 |
| 29 | 1662, 504 | Spore Shooter - Spore Imp | 1 to 2 |
| 33 | 2943, 606 | Fire Imp - Ash Wolf | 1 to 2 |
| 37 | 5525, 719 | Dragon Whelp - Kobold Spearman | 1 to 2 |
<!-- end -->

(No Vitality, no armor.)

| Healing | Effect |
|---|---|
| Out of combat | 1.5% of his health a second, after 7 s without a fight |
| Camp hut within 4 tiles | 10% a second for him, his army and his heroes, in a fight or not; in a village for him only ([the army's camp](#the-armys-camp) heals the others) |
| Potion | 25%, him only. Dropped by 3.5% of kills (+2% a rank of Herbalism), 3 by a boss, a mini boss or the phoenix; stays 30 s on the ground |
| **Rally** (ability 1, every 30 s) | 15% for him, 25% for the army and heroes |

### Damage and movement

- Levels never raise his damage. His **staff** does (see [Gear](#gear-and-items)).
- **Spirit Bolt** (ability 3, every 16 s): every enemy within 3 tiles takes a blow whose strength is 10% of the shaman's own maximum health,
  its penetration his own defense.
- **Dash:** 0.2 s at 3.2 times his speed, unhurt, every 4 s. **Swiftness:** +5% speed, -8% dash wait a rank.
- Shots fly straight to where he is heading: a change of course makes them miss.
- His class may give him more health or a quicker walk: see [Classes](#classes).
- **Death** ends the run. The next one starts at the level he had, or the waystone's if higher; a new cycle starts at level 1.

## Classes

A shaman is a **Warrior** or a **Hunter** (`ShamanClass`, `ClassBonus`, `Build`), chosen at a camp hut (key C): the first choice is free, another
one costs 30 essence. The class is kept after a fall and in the next cycle. None until it is chosen: the game then plays as without classes.
Endless has none, and neither have the rivals yet.

| | Warrior | Hunter |
|---|---|---|
| **Family** | Close fighters: *melee* and *charger* species | Shooters: *ranged* species |
| **At once** | The shaman has 20% more health | The shaman walks 10% faster |
| | Its family joins at 60% instead of 50% | The same |
| **Each creature of the family**, 12 at most | The whole party takes 1.5% less damage | The whole party attacks 2% faster |
| **4 of them** | The army holds the line: a foe that goes for the shaman turns on the creature nearest to it instead, among those within 6 tiles of the shaman | Shooters walk back at their full pace, from farther, and keep shooting |
| **8 of them** | A charger's dash throws down what it hits | Nothing more |
| **Its powers** | Taunt, Thorns | Piercing, Homing |

- Heroes count like the creatures of the army. Flyers, healers, exploders, splitters, summoners and the dragon belong to no family.
- **Thrown down:** 1.5 s without a move or an attack, then 4 s when it cannot be thrown down again. Bosses, mini bosses and shamans stay on their feet.
- **A full army** lets a creature of the family go only for one that is 5 times stronger, others as always for any stronger one. Trained strength counts.
- A Warrior's creatures keep their own stats.

### The Hunter's training

Close fighters are the strongest species of every zone, so a Hunter trains the shooters.

- Wild shooters beaten by the party teach those it leads, heroes too: 10 of them for one level. The first ones beaten give the level of their own
  species. One that is below the training teaches half as much a level of difference, as for experience.
- The shaman's level is the limit.
- A shooter then has 85% of the strength of the strongest species an army has at that level (`Progression.strongestJoinedRung`): the Mole from level 4, the
  Stag from level 8, a level before its zone is left. One that is stronger by itself keeps its own strength.
- Shooters live in zones 1 (Squirrel), 2 (Squirrel, Goblin Archer) and 4 to 10. **Zone 3 has none** but its boss, the Bog Hydra.

### Powers

Called out with a key (X), for a few seconds, then it recharges (`Power`, `PowerUse`). Its numbers are in `balance.properties`, its words in
`story.properties`.

| Power | Class | Lasts | Recharge | Effect |
|---|---|---|---|---|
| **Piercing** | Hunter | 8 s | 30 s | A shooter's shot goes through every foe on its way, once each, and flies on for 0.4 s after each |
| **Homing** | Hunter | 10 s | 30 s | Shooters shoot from 1.5 times as far. A shot turns after its foe for 1.5 s, and takes another within 4 tiles when it falls |
| **Taunt** | Warrior | 8 s | 30 s | Foes within 8 tiles that see the shaman come for the army, however small it is. The party takes 30% less damage. Peaceful creatures stay so |
| **Thorns** | Warrior | 8 s | 30 s | What strikes a creature of the party takes that creature's own attack back, from afar too. A part of a blow brings that part. The shaman and venom bring nothing |

- **The Rat King and the Alpha Fox each teach one**, to a shaman within 30 tiles when they fall: the first of your choice, then the other. A lesson serves
  both classes. A save from before the powers has the lessons of the bosses it had beaten.
- **One at a time**, chosen at a camp hut (key C, "Your powers"). The wait goes on when it is changed, and when the game is left.
- Powers are kept after a fall and in the next cycle.

## Village

Around the first camp hut, where no pack appears (`Village`, `Person`, `Building`). Talks are in `story.properties` (`Talk`, `Teller`).

- **T** talks to the nearest: a rival within 5 tiles, one of the village within 2.8. The game waits.
- **One story at a time**: a talk is told page by page, with three answers at most. Who has given you a quest speaks of what is left of it, and gives the next one once it is over.
- **The Smith** makes the staff or armor of zone 1, and of zone 2 once it was seen, for the merchants' price, and adds levels to any for the camp hut's price.
- **The Trainer's fight** (`Trial`): 5 Moles against 5 for a Warrior, 6 Squirrels (trained to level 5) against 6 Moles for a Hunter, with the class's first power, and a zone 1 staff of level 5 for who has none.
  The foes come after 2.5 s. It ends when they are beaten, when the shaman would fall, 14 tiles away from the Trainer, or when anybody else strikes. It brings nothing, and costs nothing.

### Fence, guards and people

- **An army far behind** (more than 8 tiles from its place) walks back at 1.2 times its shaman's speed, whatever its own (at 1.3 times its own on the way to the camp); nearer, it keeps up with his steps.
- **A fence** closes the village from the sea to the rock, with two gates, north and east (`Fence`, `Plot`). Shamans and the wild on the ground go round it, through the gates; one sees, shoots and flies over it. An army leaps over it on the order to attack; else it stays out, a rival's as yours (below).
- **Gravel roads** (`GravelRoads`) lead from the camp hut to each door, out of both gates and to the army's camp, on open ground.
- **Six guards** (`Watch`, `Guard`), two at each gate and two at the army's camp, with sword and shield. One of the two stays; the other walks along the roads to a door (1.5 tiles a second), waits there 2 to 6 s, and comes back for 7 to 17 s.
  They run (3.8 tiles a second) at any wild one inside the fence or within 1.8 tiles of a gate, up to 6 tiles outside it when it attacks somebody of the village or a shaman's side inside it, and strike from up close. What they kill brings nothing to anybody,
  and they leave the last blow on a creature to the shaman whose side struck it in the last 15 s.
- **The wild comes near** (`Prowlers`): no pack appears inside the fence. While a shaman is within 40 tiles, every 9 to 19 s the nearest calm ordinary pack within 30 tiles of the village walks up to its fence, 1.5 to 6 tiles from it and 3 from the army's camp. One
  time in eight a pack that sees a gate walks in instead, where the guards meet it: about one every two minutes. Not during the Trainer's fights. Whoever chases somebody over the fence takes a gate too. Measured with a new shaman who only stands there,
  12 times 15 minutes: some wild one within 7 tiles of the fence about half of the time (55% before the army had its camp), no guard down.
- **Everybody can be brought down** (`Resident`), measured by the strongest ordinary species of the zone, the Mole in zone 1:

  | Who | Health | Blows | Brought down by |
  |---|---|---|---|
  | Guard | 10 Moles' | As hard and as often as a Mole | 6 Moles at once in 24 s; 4 are not enough |
  | The four people | 600 Moles' | None | No crowd of the zone (80 Moles take 6%); a boss or a strong army |

- Whoever falls is back in the morning, at 7:00. Quests wait meanwhile. After the game was closed everybody stands again.
- **Your army leaves the village in peace** unless you order otherwise with **K**, within 12 tiles. The guards then fight your side, up to 20 s after its last blow, and nobody talks. The order ends 25 tiles away, or when you fall.
- The wild may attack the village, and so may a rival at war with you.

### The army's camp

- **Your army does not go into the village, nor does a rival's** (`ArmyCamp`, a `Visit` for each shaman). While you are inside the fence it waits at its camp: a fire, three tents and a banner on 9 x 7 tiles of open ground, 2 to 3 tiles outside the fence, where that is the farthest from the gates: on
  this island the north-east corner, 13 tiles from both.
- **One creature walks in with you**, the strongest of your heroes and your army together (health x attack, as everywhere). Whom your bosses and other summoners called outside stays outside, the companion's too;
  whom the companion calls in a fight in the village stays with it for its 18 s. The creatures the Trainer lends go in with you.
- Who waits is healed as at a camp hut, 10% a second, and so is everybody when the shaman sits at the camp too. In the village only he is healed: not the creature with him, nor an army called in to attack.
- Who waits fights nobody while one of the camp's two guards stands. These two walk about in the camp and run at any wild one within 2 tiles of it, up to 6 when it attacks. With both down the army defends itself.
  Measured with the weakest army, 6 Mice, 30 times 15 minutes: one or two attacks in 15 minutes, one Mouse lost in all, no guard down.
- Out of a gate everybody joins you on foot, round the fence, never through the village ([how](#how-the-army-follows)). Creatures "with you" for a quest are all of them, those at the camp too.
- A rival at war with you brings its whole army in when it goes after you there; else it does as you do.
- **K** calls the whole army in; when the order ends it goes back, and guards who are still angry leave it alone there.
- A run that goes on in the village, and the end of a fight of the Trainer's, find the army at its camp at once.
- A rival's army waits at the camp too while its shaman is in the village.

### Quests

Written in `story.properties` (`Quests`, `Riddle`, `LostPet`). Kept after a fall and in the next cycle. J opens the journal, V follows the next quest.

| Quest | From | Asks | Brings |
|---|---|---|---|
| Three friends | Elder | 3 tamed creatures with you | 100 gold, 40 essence |
| Three nights | Elder, after Three friends | Beat the elite that frightens the village, another in another save | A level of staff or armor, 60 essence |
| Brannoc's fights | Trainer | Win one fight of each class | Staff, armor (a level more, or zone 1's piece for who has none) or 200 gold. Then he asks for the first class, free |
| A real beast | Trainer, after his fights | The Hive Mother with you | 50 essence, whether she is given or kept. Give her: a level of the staff too, at once or later while she follows; no essence a second time |
| Button | Keeper, from the second talk | Find the rabbit, about 24 tiles from the village, and walk it home | A Taming Bell, 30 essence |
| Boots in the mud | Nobody: found beside the second zone's road, in its first third | Follow the prints, 14 tiles along the road, then 45 to 65 tiles to a fire at least 18 tiles from it | Meeting the stranger. Then, at the Elder's, say nothing: 40 essence; warn her: a level of staff or armor, 60 essence |
| The cult's hopes | The stranger, by the fire; not on Abomination | An answer | Help: a level of the staff and of the armor, 250 gold. Refuse: 40 essence |
| An ambush | Abomination only, instead of the offer | Beat the rival who waited for you, there or anywhere | A level of staff or armor, 250 gold, 60 essence |

- **Only Three nights can be lost:** to a rival, not an ally, who beats that elite 20 minutes of play or more after you accepted it (`quest.riddle.minutes`). The Elder says so before you accept, the journal
  tells how many minutes are left, and a banner when they are over. Who loses it still has the 60 essence from her, not the level of staff or armor.
- **What happens only once** says so in the journal while it goes on (`.once` in `story.properties`): Three nights with rivals, and the answer to the stranger, who waits for it as long as you like.
- **An answer lit in gold** brings more than the others beside it: the Hive Mother left to Brannoc (an answer between stars in `story.properties`). The other colours tell what an answer brings.
- What an elite leaves is seen within 9 tiles of the middle of its enclosure: from just outside. A win from before the quest does not count: the elite comes back after 5 minutes.
- **The dark path**: the first time everyone of a zone's village lies hurt at once, before the morning brings them back, and the last of them fell to your side, a shadow spreads over that zone in 4 minutes and stays: it is darker there, by day and by night. The guards count, those of the army's camp too; the animals do not. Once a zone; the journal and the map tell which. A new cycle begins in the light. Today only zone 1 has a village.
- **The price of helping the stranger**, 10 minutes of play later (`quest.offer.minutes`), once you are out of the village: the map is stolen, every rival who is no ally gains a level, and the Smith asks 25% more, unless you told the Elder before.
- The stranger is the rival farthest from the fire who is no ally and at least 32 tiles from it, settled when you come within 18 tiles; without one, a visitor; on Abomination, the one whose level is nearest to yours; when all have just fallen, the first who is back.
- The rabbit sees you within 3 tiles, stays 1.4 tiles behind. The wild leaves it in peace; brought down by your army, on order, it waits again where it hid the next morning.

## Army

### Size

Heroes do not count. Rivals follow the same rules (`World.armyCap`).

- **Below level 9:** 3 + level + 1 every 2 ranks of Leadership, 12 at most.
- **From level 9** (zone 3): 12 + 1 a rank of Leadership past the 2nd, up to a limit that rises with the level to 30 at 37.

<!-- table: army -->
| Zone | Level at its entrance | Most creatures | Leadership ranks for it | Ranks 20 minutes of the zone before buy |
|---|---|---|---|---|
| 3 | 9 | 12 | 0 | 4 |
| 4 | 13 | 15 | 5 | 5 |
| 5 | 17 | 17 | 7 | 7 |
| 6 | 21 | 20 | 10 | 10 |
| 7 | 25 | 22 | 12 | 12 |
| 8 | 29 | 25 | 15 | 15 |
| 9 | 33 | 27 | 17 | 19 |
| 10 | 37 | 30 | 20 | 20 |
<!-- end -->

### Taming

| Rule | Effect |
|---|---|
| **Chance** | 50% a creature killed by your side, 60% one of your class's family, +5% a rank of Taming. Elites, mini bosses, bosses: always |
| **Full army** | The new creature takes the place of the weakest one, only if it is stronger (an elite, and the first mini boss or boss of its species, always does) |
| **Splitters** | Their small copies keep 35% health and 60% damage, also after you walk away and back |
| **Start of a run** | One creature a rank of Companions: the strongest zone 1 species of your level, or at a waystone the strongest of the zone before |
| **Endless** | Starts with 3 creatures of the weakest species |

Nothing but gear, and a Hunter's training, changes a tamed creature's strength. The army does not heal on its own: a camp hut, Rally, a Healing Draught
or a tamed healer (every 2.4 s, 5% of the wounded one's health + half the healer's hit, 12% at most) do it.

**War Cry** (ability 2, every 40 s): army and heroes +50% damage and +20% speed for 6 s.

### How the army follows

The player's army and each rival's follow their shaman by the same rules; below, "you" is any of them. Each side has its own paths (`ArmyWays`).

- Each creature and hero has its place around you and walks straight to it when it can (`ArmyWay`, looked at 4 times a second). Beside you, within 4 tiles, it need not reach the very place.
- For all who cannot, one path is searched, from you to the farthest of them, and all take it (`SharedPath`): twice a second at most, only when you moved to another tile or somebody stands off it, up to 80 tiles around you all. Those who fly have a second one, over water.
- Its pace: 0.9 times yours at least, 1.2 more than 1.5 tiles from its place, 1.6 more than 8 tiles from it.
- However large, it passes where one tile is open. In such a place those on the path do not push each other.
- Nobody jumps to you, but who has no way at all and is over 20 tiles away, and who is left more than 80 tiles behind, where nothing moves.

## Heroes

A hero is a permanent copy of a species that levels up with the kills of its species (`HeroRoster`).

- **Unlocked** by 8 kills of a regular species, 3 of an elite, mini boss or boss, in any run. It starts with the army copy's
  strength (a mini boss's or a boss's: far more, see [Elites, mini bosses and bosses](#elites-mini-bosses-and-bosses)), x1.3 size, x1.1 speed, a gold crown, and strikes 1.5 tiles farther than its
  species: over the army around its foe.
- **Power** at level L, 20 at most: 1 + 0.4 x L: the same gain at every level, x9 at the last. Each level takes a few more kills than the one
  before; one kill never gives two levels.
- **Time to level 20**, hunting nothing else, once your army beats that species with ease: often 20 to 60 minutes for a regular species, 2 hours and a
  half for the slowest; about an hour for a boss or mini boss called back in its ring, more for the bosses of zones 6 to 10 and the phoenix. An elite cannot be called:
  2 hours at its spot.
- **5** at most are deployed, outside the army's limit. In Adventure they change only within 4 tiles of a camp hut.
- A fallen hero comes back after 30 s. War Cry, Rally and gear count for heroes too.

<!-- table: heroes -->
| Hero level | Power | Health and hit, each | Kills, regular species | Kills, mini boss, boss or phoenix | Kills, elite |
|---|---|---|---|---|---|
| 0 (unlocked) | x1 | x1 | 8 | 3 | 3 |
| 1 | x1.4 | x1.25 | 20 | 4 | 4 |
| 2 | x1.8 | x1.48 | 39 | 5 | 5 |
| 3 | x2.2 | x1.69 | 63 | 7 | 6 |
| 5 | x3 | x2.08 | 123 | 11 | 8 |
| 7 | x3.8 | x2.44 | 193 | 16 | 10 |
| 10 | x5 | x2.92 | 313 | 25 | 13 |
| 15 | x7 | x3.66 | 543 | 42 | 18 |
| 20 | x9 | x4.33 | 800 | 60 | 23 |
<!-- end -->

## Levels and rewards

- A level needs a number of packs of the weakest species of that level: 5 at level 1, +12.5 a level, 75 at most.
- A species below your level gives **half** its experience a level of difference: to level up, tame something stronger.

<!-- table: leveling -->
| To leave level | Packs of a species of that level | One level below | Two levels below |
|---|---|---|---|
| 1 | 5 | - | - |
| 3 | 30 | 136 | 609 |
| 5 | 55 | 248 | 1117 |
| 7 | 75 | 403 | 2161 |
| 9 | 75 | 403 | 2161 |
| 13 | 75 | 571 | 4336 |
| 21 | 75 | 849 | 9603 |
| 37 | 75 | 1340 | 23.9K |
<!-- end -->

| Reward | A pack of zone 1 | Each zone | Elite / mini boss / boss |
|---|---|---|---|
| Experience | 10 | x1.59 a rung | as 2 / 4 / 8 packs of the zone's strongest species |
| Spirit Essence | 4 | x1.6 | 2 / 4 / 8 packs |
| Gold | 5 | x1.6 | 2 / 4 / 8 packs |

Each level reached also gives its number in essence. Wisdom gives +10% experience a rank, Fortune +10% essence. Endless has a
quicker curve (2.5 packs, +0.25 a level, 8 at most) and no cut below your level.

## Gear and items

Bought with gold from four flocks of merchant birds that change zones each season (`Item`, `Equipment`). No creature is made
stronger to make up for them. Rivals buy armor and staffs too.

**Armor and staff.** One of each is worn. A flock sells those of the zone it roosts in; a later zone's piece replaces the worn
one at level 0; levels are bought at a camp hut. The armor makes the army and the heroes tougher, half in health and half in
**defense**, and the shaman twice as much. The staff makes them hit harder, half in strength and half in **penetration**, and raises the shaman's own hit:
at level 20 he hits like one tamed creature of the zone's strongest species.

<!-- table: gear -->
| Zone | Armor, staff | Each costs | Its 20 levels | Army health or strength, level 0 to 20 | Army defense or penetration | Shaman's strength, penetration with the staff |
|---|---|---|---|---|---|---|
| 1 | Woven Grass Vest, Willow Stick | 600 gold | 1805 gold | +1% to +5% | +0.1 to +0.7 | 12 str, 4.2 to 14 str, 29 |
| 2 | Bark Jerkin, Thorn Staff | 960 gold | 2895 gold | +6% to +10% | +0.8 to +1.3 | 15 str, 43 to 19 str, 78 |
| 3 | Reed Scale Coat, Bogwood Staff | 1540 gold | 4600 gold | +10% to +14% | +1.4 to +1.9 | 22 str, 108 to 27 str, 148 |
| 4 | Sandhide Robe, Sunbleached Staff | 2460 gold | 7390 gold | +15% to +18% | +2 to +2.4 | 34 str, 189 to 43 str, 229 |
| 5 | Redstone Mail, Canyon Totem | 3930 gold | 11.8K gold | +19% to +22% | +2.5 to +2.9 | 56 str, 275 to 70 str, 316 |
| 6 | Wolfpelt Cloak, Stormpeak Staff | 6290 gold | 18.8K gold | +23% to +26% | +3 to +3.4 | 88 str, 356 to 109 str, 396 |
| 7 | Frostweave Mantle, Rime Staff | 10.0K gold | 30.1K gold | +27% to +30% | +3.5 to +3.8 | 158 str, 461 to 198 str, 502 |
| 8 | Crystal Plate, Glimmer Rod | 16.1K gold | 48.3K gold | +31% to +34% | +3.9 to +4.2 | 277 str, 562 to 347 str, 603 |
| 9 | Cinder Hauberk, Ember Staff | 25.7K gold | 77.3K gold | +35% to +38% | +4.3 to +4.6 | 530 str, 679 to 664 str, 719 |
| 10 | Dragonscale Armor, Dragonbone Staff | 41.2K gold | 123K gold | +39% to +41% | +4.7 to +5 | 852 str, 764 to 1066 str, 804 |
<!-- end -->

| Other | Effect |
|---|---|
| **Swift Sandals** (3 ranks) | Shaman, army and heroes +6% speed a rank |
| **Spirit Lantern** | The night light twice as wide |
| **Wind Feathers** | The party flies over water; over the open sea the wind carries it (2.6 tiles a second, gusts x0.6 to x1.4) |
| **Roost Chart** | This season's four roosts on the world map |
| **Healing Draught** (key 4, 99 at most) | Shaman +60% health, army and heroes +30% |
| **Taming Bell** (key 5, 99 at most) | The next 3 creatures beaten join for sure (one that a full army would not take costs nothing) |
| **Calming Incense** (key 6, 99 at most) | 30 s: wild packs leave the party alone, but not bosses, mini bosses or packs you hit |

## Camp upgrades

Bought with Spirit Essence between runs, or during a run at a camp hut (U), where they count at once (Companions from the next
run). Each rank costs more than the one before (`Upgrade`). Endless does not use them; War Cry and Spirit Bolt are free there.

<!-- table: camp -->
| Upgrade | Per rank | Ranks | First rank | All ranks | Ranks from 20 minutes in zone 1 / 5 / 10 |
|---|---|---|---|---|---|
| Vitality | +12% shaman health | 25 | 20 | 1.01M | 5 / 9 / 15 |
| Leadership | +1 army every 2 ranks; from level 9, +1 a rank | 20 | 20 | 9226 | 3 / 10 / 20 |
| Companions | Start each run with +1 creature of your level | 5 | 60 | 3867 | 2 / 4 / 5 |
| Swiftness | +5% move speed, faster dash | 5 | 30 | 930 | 3 / 5 / 5 |
| Wisdom | +10% experience | 5 | 40 | 1685 | 2 / 5 / 5 |
| Fortune | +10% Spirit Essence | 5 | 50 | 2105 | 2 / 4 / 5 |
| Herbalism | +2% potion drop chance | 5 | 40 | 1240 | 3 / 5 / 5 |
| Taming | +5% chance to tame a defeated animal | 10 | 30 | 13.3K | 3 / 6 / 10 |
| War Cry | Unlock ability 2: army +50% damage for 6 s | 1 | 150 | 150 | 1 / 1 / 1 |
| Spirit Bolt | Unlock ability 3: blast of 10% of your health | 1 | 300 | 300 | 1 / 1 / 1 |
<!-- end -->

20 minutes bring 320 x 1.6^(zone - 1) essence at 4 packs a minute; each upgrade is counted with its own 20 minutes.

## Wild creatures

| Rule | Effect |
|---|---|
| **Place** | From a zone's weakest species at its entrance to its strongest near the boss (`RoadProgress`) |
| **Number** | 18 packs around the shaman, 24 to 42 tiles away, replaced as they fall |
| **Healing** | Every wild creature heals 1% of its health a second |
| **Too strong to care** | A creature ignores a side whose damage a second, added up, is less than the 1% it heals |
| **Notice and chase** | Aggressive species notice you at 5 tiles. A pack forgets your side once all of it is over 2 tiles out of its reach |
| **Hunger** (Adventure) | 12 minutes after its last kill a pack ignores nobody, and hunts weaker packs within 16 tiles. One kill feeds it (3 for a boss or mini boss) |
| **Fights between species** (Adventure) | An aggressive creature attacks another species' pack within 5 tiles. Kills made by others give you nothing |
| **Target** | The nearest creature of your side, bosses too |
| **Night** | 19:30 to 6:30 of a 24-minute day: darker, and roaming elites |
| **Seasons** | 48 minutes each: the look of the island and where the merchants roost, nothing else |
| **Endless** | Half a rung more a wave; a boss every 10 waves, a mini boss on the other multiples of 5; 1 pack in 25 is an elite, twice as many at night |

## Rival shamans

Up to five (one a personality, chosen with the save) play by the player's rules: same health, army, taming, heroes, gear and camp
prices (`bots/BotShaman`, `bots/BotBrain`). No rule of theirs makes any creature stronger; a gate they open with their
key is open for everyone.

- **Live or on paper.** Within 24 tiles of you a rival is a real shaman (kept until 32), always with "full reality". Farther, its
  play is worked out: half a pack a minute at the grounds of its prey, and its fights against elites, mini bosses and bosses by the
  simulator, as near you. An elite one of them beats is gone for the others too, on the island as on paper. So it keeps about the pace of
  the live ones: the dragon after about 25.1 hours, against 24.3.
- **What it does next**, first that applies: flee or drink; step back; stay away from a pack it would lose to; fight; help
  its ally; walk back to its own zone; camp; merchants; a gate it has the key of; boss; next zone; an elite or a mini boss; rest; hunt or roam.
- **Next zone:** at once when it beat its boss and opened the gate (on paper it is there at once). With a part of the key only, it beats the boss
  again. Without beating it, when its gate is open already (another shaman opened it) and it
  beats the species behind it. Too weak there, it walks back, and goes on again once it beats them.
- **A guard beaten before:** it calls it back as you do, 10 s inside its ring (a boss: a minute on paper).
- **Hunt, elite or mini boss:** whatever makes it grow the fastest (`bots/Growth`). For each: the strength its creature adds to the army, its
  share of the hero's next level, the experience, the essence and the gold. For an elite or a mini boss, times the odds (30 points more
  than the simulator gives, as measured in real fights), less the creatures the fight costs, over the walk, the wait or the call, 40 s of
  fight and the hunts that replace the dead. So in zone 1 it farms the Hive Mother; in zone 6, where a mini boss costs most of an army, it
  beats elites and hunts. Once its power has not grown by a tenth in 15 minutes, only its level helps: it hunts, which brings the most
  experience, and goes for an elite or a mini boss only to win a hero it has not.
- **Near a boss:** it neither hunts nor stands within 14 tiles of a boss or mini boss that would beat it, not even in the middle of a fight,
  unless it is after it already; its ways pass 15.5 tiles away. The grounds it walks to stop 26 tiles before the zone's boss, on the near side.
- **Hard blows:** it dashes through a charge or a blast about to take over 10% of its health, walks out of a burning fuse, and stands 3 tiles
  beyond its reach from a foe whose hit takes over 20% of its health.
- **Fights it takes:** a pack whose strength is at most 0.6 of its own (0.65 for a calm pack alone, 0.7 on
  paper). A mini boss when the simulator
  gives it at least 45% to win, or a third after 20 minutes in the zone once its power stops growing; its zone's boss from 60%, or 45% in the
  same way. An elite like a mini boss. Allies within 30 tiles count with it.
- **Camp:** the best weight for the price: War Cry 4, Leadership and Companions 3, Vitality 2, Taming 1.5, Wisdom 1.2, Spirit
  Bolt 1.1, Fortune 1, Swiftness 0.8, Herbalism 0.6.
- **Not like you:** its potions are not picked up (3.5% of its kills, +2% a rank of Herbalism, none more from a boss) and give 40%
  back instead of 25%; a level up brings it back to half its health, not to the full.
- **Death:** back after 10 s at its furthest waystone, at its own level, with its Companions only.
- **First place:** zone 1 at level 1, with nothing, as you.
- **The Elder tells it** before the riddle, and to who asks who they are: shamans like you, with nothing made easier for them. Whatever changes here must leave her words true.

**Difficulty** (`bots/Difficulty`), chosen with the save; no creature is stronger for it. The goal is the same: the Ember Dragon, before the
rivals.

| Difficulty | You | Between them |
|---|---|---|
| Normal | By personality | By personality |
| Hard | No alliance, no Mercenary to hire; they attack by personality | Never a fight; allied whenever two meet (20 tiles), as long as they stay together and 5 minutes more |
| Abomination | Hostile everywhere; one with creatures that sees you (20 tiles) comes to kill you, however strong you are; no truce, not even where a new run starts | As Hard |

By personality:

| Personality | Attacks | Alliances |
|---|---|---|
| Kind | Never; flees and avoids its attacker for 4 minutes | Offers to anyone, accepts unless it avoids you |
| Traitor | A shaman under 90% of its power or 40% health | Offers when under half your power; breaks it at 1.5 times yours |
| Honorable | Challenges an equal or higher level with at least 70% of its power; you have 10 s before the fight, a rival 3; it waits where you met, and gives up if you are 30 tiles away by then. It never runs from that fight, even alone and badly hurt | Offers now and then; refuses Traitors; never breaks a truce |
| Vengeful | Whoever hit it, until one of them falls | Accepts 60% of the time, never with its enemy |
| Mercenary | Its employer's enemies: it leaves your side to go after the one you name, however far | For gold: 5 minutes; an enemy can pay 1.5 times to turn it |

**Allies divide every kill** (`Allies`): while n allied shamans, you or rivals, are in the same zone, each gets 1/n of what a kill of one of
them brings: experience, essence, gold, potions, and 1/n of a kill for its hero (kept as a part, shown as a whole number). The creature can
only join one of them, the one whose side hurt it most: elites, mini bosses and bosses for sure, others at that one's chance. A gate's key is divided
too. A boss or mini boss your ally beats is beaten for you as well, wherever you are in the zone, before any rival; it is then gone from the island,
and an ally far from you leaves you the one that stands there. A hired Mercenary is an ally too. In two zones they share nothing.

**And each keeps only a part of its power**, as long as they are in the same zone: 40% x (1 + their average power / the greatest), the same part
for all of them, so the strongest stays the strongest. In a fight their side deals less and is hurt more by the same factor (that part to
the power 2/3, since power is the root of health times damage: 0.86 for 80%). Rivals count it in their odds, and in whom they dare attack.

| Powers | Each keeps | Together |
|---|---|---|
| 100 + 100 | 80% | 160 |
| 100 + 75 | 75% | 131 |
| 100 + 50 | 70% | 105 |
| 100 + 25 | 65% | 81: the strongest is better off alone |
| 100 + 10 | 62% | 68 |
| 100 + 100 + 100 | 80% | 240 |
| 100 + 100 + 20 | 69% | 153 |

Your side fights rivals only on your order (R), within 12 tiles. The order alone makes no enemy: a rival answers the first hit. A hit
makes both sides hostile for 25 s, a declared attack
lasts 90 s, an alliance 5 minutes. Once peace is made, hits of the next 5 s start nothing. Two allies share the wars each began, not
those they only joined.

## Achievements

24, earned once for every save; none makes anything stronger (`Achievements`). Rivals: ally with a Traitor, be betrayed, hire a
Mercenary, beat a rival, beat them all, win an Honorable's challenge. Progress: first boss, every boss, zone 5, zone 10, 100
creatures tamed, every species, 10 heroes, the whole island seen (even darkened), the whole island explored (97% of its land: the rest is deep
in the mountains), a hero at level 20, the Phoenix, the Dragon. Feats: a boss before any rival, a boss
with no hero, level 10 with no rivals, 10 000 gold at once, the Dragon before any rival.

## How it is tuned

- **Aim:** the Ember Dragon beaten in about 24 hours of play, an easy start, each zone harder than the one before. Tuned with
  rivals playing whole games (`tools/bench/dragon.sh`): they beat it at 20.5 to 26.7 hours, 24.3 in the middle, and those far from you at
  23.9 to 28.1, 25.1 in the middle. Work log: [FEATURE-DIFFICULTY.md](FEATURE-DIFFICULTY.md).
- **Alone and in a team:** each tuning is tested with both, since allies divide their kills and fight at a part of their power. The times above are a team's of an older version. In 6.15.0, with today's guards: a rival alone 19.8 to 21.1 hours, a team 17.8 to 20.9.
- **The levers:** `Progression.ZONE_STEPS` (how far apart species are) and `AnimalType.GUARD_POWER` (how long a zone lasts).
- **By hand:** the debug panel's Tune tab (F12) multiplies the toughness, force, attack speed, speed, reach, size and pack of a
  species, each on its own; kept in `tuning.csv`, on top of everything above.
- **The simulator** (`tools.BalanceSim`) fights on paper with the game's own rules (`Brawl`). `tune` sets the packs, elites, mini
  bosses and bosses of zones 3-10 to the win rates measured in zones 1-2, which it leaves as they are; then the guards' pace
  applies. An elite is never so strong that a full army of its zone's best species wins less than 95%.
- **Luck:** a simulated fight alone is nearly sure, a real one is not. Over 1,553 live fights, foes fought as if 1.17 times as
  strong, give or take 0.35 (natural log); every simulated elite, mini boss or boss fight draws its foes' strength so.
