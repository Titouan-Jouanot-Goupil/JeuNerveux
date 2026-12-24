# JeuNerveux - Strength and health mechanics

What makes the **shaman**, the **army**, the **heroes** and their enemies stronger, with the numbers the game uses today.

- The tables between `<!-- table -->` marks are written by the game itself. After a change of balance, write them again:
  `java -cp JeuNerveux-<version>.jar tools/MechanicsTables.java` (in the project's folder).
- Why a number is what it is, and what it was before: [MILESTONES.md](MILESTONES.md).
- Rules live in the package `com.example.app.game` unless noted.

**Contents:** [Species ladder](#the-species-ladder) - [Elites, mini bosses and bosses](#elites-mini-bosses-and-bosses) -
[Shaman](#shaman) - [Army](#army) - [Heroes](#heroes) - [Levels and rewards](#levels-and-rewards) -
[Gear and items](#gear-and-items) - [Camp upgrades](#camp-upgrades) - [Wild creatures](#wild-creatures) -
[Rival shamans](#rival-shamans) - [Achievements](#achievements) - [How it is tuned](#how-it-is-tuned)

## The species ladder

The army's strength comes from **which species** it is made of. To beat a species you need an army of the one just below it,
so you climb the ladder one capture at a time.

- **Power** of a creature = square root of its health x its damage per second (`Progression.power`).
- Inside a zone, each species has the zone's **step** times the power of the one before it; the zone's weakest species has
  the same step over the strongest of the zone before (`Progression.ZONE_STEPS`).
- A **rung** is a doubling of the power: health and damage both x1.59. Health = 40 x 1.59^rung, hit = 5 x 1.59^rung, each
  times the role's shape and a correction.
- The **role** (tank, swarm, assassin...) only moves strength between health and damage. The **correction** (`fix_tamed` in
  `creatures.csv`) makes up for behaviours: an exploder dies in its blast, a healer lasts longer.
- A regular species fights in the wild **exactly like its army copy**.

<!-- table: zones -->
| Zone | Species | Step | Shaman's level | Weakest | Strongest | Its health / hit in your army | Guards' pace |
|---|---|---|---|---|---|---|---|
| 1 Whisper Meadow | 10 | x1.6 | 1 - 4 | Mouse | Mole | 839 / 92 | x0.05 |
| 2 Thornwood Forest | 9 | x1.9 | 5 - 8 | Fox | Stag | 36.6K / 4044 | x0.3 |
| 3 Mirefen Swamp | 10 | x2.2 | 9 - 12 | Leech | Crocodile | 6.91M / 762K | x0.4 |
| 4 Sunscorch Dunes | 10 | x2.5 | 13 - 16 | Fire Ant Swarm | Sandworm | 3.09B / 341M | x0.95 |
| 5 Redrock Canyon | 10 | x2.8 | 17 - 20 | Coyote | Rock Golem | 5.46T / 219B | x3.5 |
| 6 Howling Peaks | 8 | x3.1 | 21 - 24 | Wolf | Troll | 2.31Qa / 92.8T | x5.3 |
| 7 Frostveil Tundra | 10 | x3.3 | 25 - 28 | Snow Owl | Mammoth | 6.35Qi / 255Qa | x5.7 |
| 8 Glimmer Grotto | 9 | x3.5 | 29 - 32 | Spore Shooter | Crystal Golem | 12.1Sx / 488Qi | x7.6 |
| 9 Ashen Wastes | 10 | x3.7 | 33 - 36 | Fire Imp | Magma Golem | 74.6Sp / 2.99Sp | x10 |
| 10 Dragon's Maw | 7 | x3.9 | 37 - 40 | Dragon Whelp | Obsidian Knight | 42.5Oc / 1.71Oc | x12 |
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
| **Elite** | 3 | At its elite spot, a clearing 40-60 tiles off the road past the zone's first quarter. Also 1 pack in 50 **at night** (Adventure) | 3 defeats |
| **Mini boss** | 2 (zones 1-9; 3 in zone 4, which has three side gates) | At a side gate, which its first defeat opens for good, or in a lair off the road | 3 defeats |
| **Zone boss** | 1 | At the gate to the next zone | 3 defeats |

All of them always join the army when beaten, even a full one, and come back **5 minutes** later, **never stronger than
before**. Each has three states:

1. **Army copy**: what you tame. Drawn from the zone's strongest species (elites 0.5 to 1 time its power, mini bosses 10 and 14
   times, the boss 3 times the strongest mini boss), then corrected for its behaviour: the table gives the result. A tamed boss is
   drawn at 55% of its size, with a silver crown.
2. **Hero**: the copy's strength, then it levels up (see [Heroes](#heroes)).
3. **Wild**: an elite is its copy. A mini boss has 8 times the copy's health, a boss 10 times, then a correction
   (`fix_wild`). All are then multiplied by the **guards' pace** of the zone (table above), which sets how long a zone lasts.

Power is compared below with the zone's strongest regular species. "First win on paper": how often a full army of that species
with the heroes due there beats it the first time, as the simulator last measured it (column `win` of `creatures.csv`); the rivals
far from you judge from it.

<!-- table: guards -->
| Zone | Guard | Kind | Wild health | Wild hit | Wild power | Army copy's power | First win on paper |
|---|---|---|---|---|---|---|---|
| 1 | Thornback Hare | elite | 62 | 8 | x0.03 | x0.61 | - |
| 1 | Hornet Queen | elite | 69 | 11 | x0.05 | x0.92 | - |
| 1 | Meadow Lynx | elite | 47 | 13 | x0.05 | x1 | - |
| 1 | Old Grey Badger | mini boss | 1349 | 21 | x0.32 | x4.08 | 68% |
| 1 | Hive Mother | mini boss | 1443 | 23 | x0.35 | x5.66 | 63% |
| 1 | Rat King | **boss** | 3808 | 48 | x1.2 | x13 | 32% |
| 2 | Thorn Wolf | elite | 10.6K | 1337 | x0.24 | x0.79 | - |
| 2 | Shadow Owl | elite | 10.5K | 1694 | x0.3 | x1 | - |
| 2 | Bark Golem | elite | 19.4K | 782 | x0.13 | x0.43 | - |
| 2 | Elder Stag | mini boss | 294K | 4605 | x3.52 | x7.86 | 57% |
| 2 | Goblin Chief | mini boss | 337K | 5280 | x4.32 | x9.86 | 53% |
| 2 | Alpha Fox | **boss** | 656K | 8206 | x9.37 | x17 | 34% |
| 3 | Venom Eel | elite | 1.80M | 507K | x0.51 | x1.28 | - |
| 3 | Gloom Moth | elite | 2.31M | 372K | x0.38 | x0.94 | - |
| 3 | Snapjaw Turtle | elite | 4.00M | 160K | x0.15 | x0.37 | - |
| 3 | Mire Ogre | mini boss | 75.3M | 1.17M | x5.56 | x3.66 | 43% |
| 3 | Leech Mother | mini boss | 73.6M | 1.15M | x5.37 | x5.05 | 48% |
| 3 | Bog Hydra | **boss** | 143M | 1.79M | x12 | x21 | 24% |
| 4 | Mirage Djinn | elite | 2.59B | 509M | x1.02 | x1.08 | - |
| 4 | Sun Scarab | elite | 3.24B | 130M | x0.36 | x0.38 | - |
| 4 | Dune Stalker | elite | 1.60B | 450M | x1.42 | x1.5 | - |
| 4 | Bandit King | mini boss | 75.9B | 1.18B | x19 | x5.41 | 45% |
| 4 | Sandstorm Scorpion | mini boss | 58.4B | 913M | x13 | x4.62 | 45% |
| 4 | Dune Sphinx | mini boss | 78.2B | 1.22B | x20 | x7.57 | 45% |
| 4 | Sand Wyrm | **boss** | 136B | 1.70B | x36 | x24 | 26% |
| 5 | Copperback Lizard | elite | 5.18T | 648B | x4.15 | x1.19 | - |
| 5 | Thunder Hawk | elite | 4.67T | 752B | x4.58 | x1.31 | - |
| 5 | Cliff Ogre | elite | 5.78T | 637B | x3.24 | x0.92 | - |
| 5 | Goblin Warlord | mini boss | 168T | 2.63T | x79 | x6.42 | 43% |
| 5 | Stone Ram | mini boss | 164T | 2.57T | x76 | x9.72 | 44% |
| 5 | Canyon Behemoth | **boss** | 327T | 4.09T | x170 | x29 | 22% |
| 6 | Wind Spirit | elite | 5.18Qa | 1.01Qa | x13 | x2.52 | - |
| 6 | Storm Griffin | elite | 4.48Qa | 720T | x16 | x2.95 | - |
| 6 | Rockhide Yak | elite | 7.68Qa | 308T | x6.06 | x1.14 | - |
| 6 | Harpy Queen | mini boss | 115Qa | 1.79Qa | x161 | x7.9 | 47% |
| 6 | Avalanche Troll | mini boss | 104Qa | 1.62Qa | x139 | x6 | 42% |
| 6 | Wolf Alpha | **boss** | 215Qa | 2.68Qa | x330 | x27 | 23% |
| 7 | Ice Serpent | elite | 7.01Qi | 1.97Qi | x13 | x2.31 | - |
| 7 | Aurora Stag | elite | 12.1Qi | 1.34Qi | x7.87 | x1.38 | - |
| 7 | Frost Giant | elite | 16.3Qi | 655Qa | x4.12 | x0.72 | - |
| 7 | Ice Wyrm | mini boss | 339Qi | 5.31Qi | x180 | x7.23 | 44% |
| 7 | Yeti Chieftain | mini boss | 352Qi | 5.51Qi | x190 | x9.37 | 44% |
| 7 | Frost Mammoth | **boss** | 620Qi | 7.76Qi | x355 | x31 | 24% |
| 8 | Lantern Wisp | elite | 15.5Sx | 1.46Sx | x2.94 | x0.39 | - |
| 8 | Amethyst Spider | elite | 22.3Sx | 6.27Sx | x28 | x3.73 | - |
| 8 | Cave Basilisk | elite | 37.0Sx | 4.08Sx | x16 | x2.08 | - |
| 8 | Myconid Elder | mini boss | 863Sx | 13.4Sx | x275 | x6.31 | 44% |
| 8 | Deep Worm | mini boss | 887Sx | 13.8Sx | x287 | x9.59 | 44% |
| 8 | Crystal Queen | **boss** | 1.39Sp | 17.4Sx | x453 | x18 | 24% |
| 9 | Cinder Wraith | elite | 235Sp | 46.2Sp | x22 | x2.22 | - |
| 9 | Ember Lynx | elite | 168Sp | 47.4Sp | x39 | x3.86 | - |
| 9 | Slag Brute | elite | 238Sp | 26.2Sp | x17 | x1.7 | - |
| 9 | Hellhound Alpha | mini boss | 6.36Oc | 99.3Sp | x361 | x6.84 | 44% |
| 9 | Fire Giant | mini boss | 6.06Oc | 94.7Sp | x337 | x6.06 | 45% |
| 9 | Magma Titan | **boss** | 10.7Oc | 134Sp | x635 | x18 | 20% |
| 10 | Dragon Priest | elite | 147Oc | 13.7Oc | x13 | x1.11 | - |
| 10 | Lava Drake | elite | 250Oc | 40.3Oc | x83 | x7.07 | - |
| 10 | Kobold Warlord | elite | 308Oc | 34.0Oc | x58 | x4.97 | - |
| 10 | Ember Dragon | **boss** | 7.40No | 92.5Oc | x843 | x9.61 | 22% |
<!-- end -->

- **Healing:** 1% of their health a second in a fight, 10% out of one (no target and 2 s without a hit).
- **Attacks:** melee bosses slam (1.3 hits on up to 6 creatures every 7 s), summoners call 2 creatures (3 when enraged)
  every 9 s, chargers charge again every 4 s, many-headed ones shoot two more foes. Under 30% health it is
  enraged (attacks every 0.75 of its time, +15% speed) until it is healed to the full.
- **Calling one back:** stay 10 s inside the ring of a beaten boss or mini boss and it appears at once (`BossCall`); rivals too.
- **Ember Dragon:** its first defeat wins the cycle (+300 essence). When that run ends, the next cycle starts: enemies +50%
  health and damage a cycle, rewards +25% (the rivals' too), bosses, waystones and rivals start again.
- **Ashborn Phoenix**, a legend: flies between the islets of the sea, about as strong as the dragon with a flame nova every
  8 s and one rebirth at half health. Twice the dragon's rewards; back 5 minutes later on another islet.

## Shaman

100 health and 12 damage a hit every 0.6 s, reach 1 tile, 215 pixels a second.

### Health

- **Level:** his health follows the creatures of the level before his; levels 1 and 2 share 100 (`Progression.shamanHpMul`).
- **Vitality** (camp): +12% a rank. **Armor:** see [Gear](#gear-and-items). A level up heals him fully.

<!-- table: health -->
| Level | Shaman's health | Species of that level | Hits of one of them to kill him |
|---|---|---|---|
| 1 | 100 | Mouse - Sparrow | 10 to 20 |
| 2 | 100 | Frog - Rabbit | 5 to 8 |
| 3 | 225 | Squirrel - Hedgehog | 5 to 8 |
| 4 | 507 | Beetle - Mole | 6 to 13 |
| 5 | 1143 | Fox - Forest Sprite | 5 to 9 |
| 6 | 2574 | Goblin Archer - Wildcat | 3 to 4 |
| 7 | 6907 | Badger - Boar | 5 to 10 |
| 8 | 18.5K | Forest Spider - Stag | 5 to 7 |
| 9 | 49.7K | Leech - Toad | 3 to 9 |
| 13 | 7.33M | Fire Ant Swarm - Cactling | 1 to 6 |
| 17 | 2.88B | Coyote - Bat | 1 to 5 |
| 21 | 2.44T | Wolf - Mountain Goat | 1 to 4 |
| 25 | 1.32Qa | Snow Owl - Penguin | 1 to 4 |
| 29 | 2.43Qi | Spore Shooter - Spore Imp | 1 to 2 |
| 33 | 5.18Sx | Fire Imp - Ash Wolf | 1 to 2 |
| 37 | 24.3Sp | Dragon Whelp - Kobold Spearman | 1 to 2 |
<!-- end -->

(No Vitality, no armor.)

| Healing | Effect |
|---|---|
| Out of combat | 1.5% of his health a second, after 7 s without a fight |
| Camp hut within 4 tiles | 10% a second for him, his army and his heroes, in a fight or not |
| Potion | 25%, him only. Dropped by 3.5% of kills (+2% a rank of Herbalism), 3 by a boss; stays 30 s on the ground |
| **Rally** (ability 1, every 30 s) | 15% for him, 25% for the army and heroes |

### Damage and movement

- Levels never raise his damage. His **staff** does (see [Gear](#gear-and-items)).
- **Spirit Bolt** (ability 3, every 16 s): every enemy within 3 tiles takes 10% of the shaman's own maximum health.
- **Dash:** 0.2 s at 3.2 times his speed, unhurt, every 4 s. **Swiftness:** +5% speed, -8% dash wait a rank.
- Shots fly straight to where he is heading: a change of course makes them miss.
- **Death** ends the run. The next one starts at the level he had, or the waystone's if higher; a new cycle starts at level 1.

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
| **Chance** | 50% a creature killed by your side, +5% a rank of Taming. Elites, mini bosses, bosses: always |
| **Full army** | The new creature takes the place of the weakest one, only if it is stronger (an elite or a boss always does) |
| **Splitters** | Their small copies keep 35% health and 60% damage |
| **Start of a run** | One creature a rank of Companions: the strongest zone 1 species of your level, or at a waystone the strongest of the zone before |
| **Endless** | Starts with 3 creatures of the weakest species |

Nothing but gear changes a tamed creature's strength. The army does not heal on its own: a camp hut, Rally, a Healing Draught
or a tamed healer (every 2.4 s, 5% of the wounded one's health + half the healer's hit, 12% at most) do it.

**War Cry** (ability 2, every 40 s): army and heroes +50% damage and +20% speed for 6 s.

## Heroes

A hero is a permanent copy of a species that levels up with the kills of its species (`HeroRoster`).

- **Unlocked** by 8 kills of a regular species, 3 of an elite, mini boss or boss, in any run. It starts with the army copy's
  strength, x1.3 size, x1.1 speed, a gold crown.
- **Power** at level L, 20 at most: 1 + 0.4 x L: the same gain at every level, x9 at the last. Each level takes a few more kills than the one
  before; one kill never gives two levels.
- **Time to level 20**, hunting nothing else, once your army beats that species with ease: often 20 to 60 minutes for a regular species, 2 hours and a
  half for the slowest; an hour at most for a boss or mini boss, called back in its ring. An elite is not: 2 hours at its spot.
- **5** at most are deployed, outside the army's limit. In Adventure they change only within 4 tiles of a camp hut.
- A fallen hero comes back after 30 s. War Cry, Rally and gear count for heroes too.

<!-- table: heroes -->
| Hero level | Power | Health and hit, each | Kills, regular species | Kills, mini boss or boss | Kills, elite or phoenix |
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
one at level 0; levels are bought at a camp hut. The armor gives the bonus to the army's and heroes' health and twice that to
the shaman's. The staff gives it to the army's and heroes' damage and raises the shaman's own hit: at level 20 he hits like
one tamed creature of the zone's strongest species.

<!-- table: gear -->
| Zone | Armor, staff | Each costs | Its 20 levels | Army bonus, level 0 to 20 | Shaman's hit with the staff, level 0 to 20 |
|---|---|---|---|---|---|
| 1 | Woven Grass Vest, Willow Stick | 600 gold | 1805 gold | +2% to +10% | 16 to 104 |
| 2 | Bark Jerkin, Thorn Staff | 960 gold | 2895 gold | +12% to +20% | 293 to 4056 |
| 3 | Reed Scale Coat, Bogwood Staff | 1540 gold | 4600 gold | +22% to +30% | 40.1K to 762K |
| 4 | Sandhide Robe, Sunbleached Staff | 2460 gold | 7390 gold | +32% to +40% | 16.9M to 341M |
| 5 | Redstone Mail, Canyon Totem | 3930 gold | 11.8K gold | +42% to +50% | 10.7B to 219B |
| 6 | Wolfpelt Cloak, Stormpeak Staff | 6290 gold | 18.8K gold | +52% to +60% | 4.63T to 92.8T |
| 7 | Frostweave Mantle, Rime Staff | 10.0K gold | 30.1K gold | +62% to +70% | 12.2Qa to 255Qa |
| 8 | Crystal Plate, Glimmer Rod | 16.1K gold | 48.3K gold | +72% to +80% | 23.4Qi to 488Qi |
| 9 | Cinder Hauberk, Ember Staff | 25.7K gold | 77.3K gold | +82% to +90% | 143Sx to 2.99Sp |
| 10 | Dragonscale Armor, Dragonbone Staff | 41.2K gold | 123K gold | +92% to +100% | 84.3Sp to 1.71Oc |
<!-- end -->

| Other | Effect |
|---|---|
| **Swift Sandals** (3 ranks) | Shaman, army and heroes +6% speed a rank |
| **Spirit Lantern** | The night light twice as wide |
| **Wind Feathers** | The party flies over water; over the open sea the wind carries it (2.6 tiles a second, gusts x0.6 to x1.4) |
| **Roost Chart** | This season's four roosts on the world map |
| **Healing Draught** (key 4, 5 at most) | Shaman +60% health, army and heroes +30% |
| **Taming Bell** (key 5, 3 at most) | The next 3 creatures beaten join for sure (one that a full army would not take costs nothing) |
| **Calming Incense** (key 6, 3 at most) | 30 s: wild packs leave the party alone, but not bosses, mini bosses or packs you hit |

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
prices (`bots/BotShaman`, `bots/BotBrain`). No rule of theirs makes any creature stronger; a boss they beat opens its gates for
everyone.

- **Live or on paper.** Within 24 tiles of you a rival is a real shaman (kept until 32), always with "full reality". Farther, its
  play is worked out: 1.5 packs a minute, the pace of the live ones.
- **What it does next**, first that applies: flee or drink; step back; stay away from a pack it would lose to; fight; help
  its ally; walk back to its own zone; camp; merchants; boss; next zone; an elite or a mini boss; rest; hunt or roam.
- **Next zone:** at once when it beat its boss. Without beating it, when its gate is open already (another shaman opened it) and it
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
  same way. Allies within 30 tiles count with it. An elite, or any of them on
  paper: from the odds measured for that guard, 45% or a quarter in the same way.
- **Camp:** the best weight for the price: War Cry 4, Leadership and Companions 3, Vitality 2, Taming 1.5, Wisdom 1.2, Spirit
  Bolt 1.1, Fortune 1, Swiftness 0.8, Herbalism 0.6.
- **Not like you:** its potions are not picked up (3.5% of its kills, +2% a rank of Herbalism, none more from a boss) and give 40%
  back instead of 25%; a level up brings it back to half its health, not to the full.
- **Death:** back after 10 s at its furthest waystone, at its own level, with its Companions only. One that began in a later zone
  and cannot walk back to the zone before gets its first army again.
- **First place:** zone 1 at level 1, or one time in two (never a Traitor) a later zone, up to the one chosen with the save, with
  the ranks, the heroes and a full army of the zone before.

**Difficulty** (`bots/Difficulty`), chosen with the save; no creature is stronger for it. The goal is the same: the Ember Dragon, before the
rivals.

| Difficulty | You | Between them |
|---|---|---|
| Easy | Never attacked, not even by a Traitor ally; hit, they only defend themselves. Any of them accepts an alliance, always | By personality |
| Normal | By personality | By personality |
| Hard | No alliance, no Mercenary to hire; they attack by personality | Never a fight; allied whenever two meet (20 tiles), as long as they stay together and 5 minutes more |
| Abomination | Hostile everywhere; one with creatures that sees you (20 tiles) comes to kill you, however strong you are | As Hard |

By personality:

| Personality | Attacks | Alliances |
|---|---|---|
| Kind | Never; flees and avoids its attacker for 4 minutes | Offers to anyone, accepts unless it avoids you |
| Traitor | A shaman under 90% of its power or 40% health | Offers when under half your power; breaks it at 1.5 times yours |
| Honorable | Challenges an equal or higher level with at least 70% of its power; you have 10 s before the fight, a rival 3; it waits where you met, and gives up if you are 30 tiles away by then | Offers now and then; refuses Traitors; never breaks a truce |
| Vengeful | Whoever hit it, until one of them falls | Accepts 60% of the time, never with its enemy |
| Mercenary | Its employer's enemies | For gold: 5 minutes; an enemy can pay 1.5 times to turn it |

**Allies share every kill** (`Allies`): while two allied shamans, you or rivals, are in the same zone, each gets all a kill of the
other brings, as if it had made it: experience, essence, gold, hero kills, its own try to tame the creature (elites, mini bosses and
bosses always join both), and the way a boss opens. Nothing is halved. A hired Mercenary is an ally too. In two zones they share
nothing.

Your side fights rivals only on your order (R), within 12 tiles. The order alone makes no enemy: a rival answers the first hit. A hit
makes both sides hostile for 25 s, a declared attack
lasts 90 s, an alliance 5 minutes. Once peace is made, hits of the next 5 s start nothing. Two allies share the wars each began, not
those they only joined.

## Achievements

23, earned once for every save; none makes anything stronger (`Achievements`). Rivals: ally with a Traitor, be betrayed, hire a
Mercenary, beat a rival, beat them all, win an Honorable's challenge. Progress: first boss, every boss, zone 5, zone 10, 100
creatures tamed, every species, 10 heroes, the whole island seen (even darkened), the whole island explored (97% of its land: the rest is deep
in the mountains), a hero at level 20, the Phoenix, the Dragon. Feats: a boss before any rival, a boss
with no hero, level 10 with no rivals, 10 000 gold at once, the Dragon before a rival that began in zone 5 or later.

## How it is tuned

- **Aim:** the Ember Dragon beaten in about 24 hours of play, an easy start, each zone harder than the one before. Tuned with
  rivals playing whole games (`tools/bench/dragon.sh`): 36 of 36 beat it, at 20.8 to 30 hours, 25 in the middle. Since then rivals go on
  at once and share their allies' kills, and beat it after about 16 hours; nothing was tuned to that, as the user asked. Work log: [FEATURE-DIFFICULTY.md](FEATURE-DIFFICULTY.md).
- **The levers:** `Progression.ZONE_STEPS` (how far apart species are) and `AnimalType.GUARD_POWER` (how long a zone lasts).
- **By hand:** the debug panel's Tune tab (F12) multiplies the health, damage, attack speed, speed, reach, size and pack of a
  species, each on its own; kept in `tuning.csv`, on top of everything above.
- **The simulator** (`tools.BalanceSim`) fights on paper with the game's own rules (`Brawl`). `tune` sets the packs, elites, mini
  bosses and bosses of zones 3-10 to the win rates measured in zones 1-2, which it leaves as they are; then the guards' pace
  applies. An elite is never so strong that a full army of its zone's best species wins less than 95%.
- **Luck:** a simulated fight alone is nearly sure, a real one is not. Over 1,553 live fights, foes fought as if 1.17 times as
  strong, give or take 0.35 (natural log); every simulated elite, mini boss or boss fight draws its foes' strength so.
