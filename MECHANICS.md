# JeuNerveux - Strength and health mechanics

Everything that makes the **shaman**, the **army** or the **heroes** stronger, tougher or bigger, with the exact
numbers used by the game (version 3.4.0). The source of each rule is given in `code` (package
`com.example.app.game` unless noted).

## The rule behind everything: the species ladder

Every regular species sits on a **rung** of one ladder (`Progression`, `AnimalType.place`):

- From one rung to the next, health and damage are both **x1.41** (square root of 2), so the **power**
  (health x damage) **doubles**.
- Inside a zone, each species is one rung above the previous one, from the weakest to the strongest.
- The weakest species of a zone sits **one rung above the strongest of the zone before**: to get in, you need the
  zone boss's hero and the boss copies tamed on the way (see [Bosses](#elites-mini-bosses-and-bosses)).

| Zone | Regular species | Rungs | Power of its strongest vs the weakest mouse |
|---|---|---|---|
| 1 Whisper Meadow | 10 | 0 - 9 | x512 |
| 2 Thornwood Forest | 9 | 10 - 18 | x2.6e5 |
| 3 Mirefen Swamp | 10 | 19 - 28 | x2.7e8 |
| 4 Sunscorch Dunes | 10 | 29 - 38 | x2.7e11 |
| 5 Redrock Canyon | 10 | 39 - 48 | x2.8e14 |
| 6 Howling Peaks | 8 | 49 - 56 | x7.2e16 |
| 7 Frostveil Tundra | 10 | 57 - 66 | x7.4e19 |
| 8 Glimmer Grotto | 9 | 67 - 75 | x3.8e22 |
| 9 Ashen Wastes | 10 | 76 - 85 | x3.9e25 |
| 10 Dragon's Maw | 7 | 86 - 92 | x4.9e27 |

Stats of a species on rung r:

- health = 40 x 1.41^r x role shape x correction
- damage per hit = 5 x 1.41^r x role shape x correction

The **role** (swarm, tank, assassin...) only moves strength between health and damage: every role has the same
power on the same rung. The **correction** (`fix_wild`, `fix_tamed` in `creatures.csv`, measured by
`tools.BalanceSim tune`) compensates for behaviors (an exploder dies in its blast, a healer lasts longer...), so
every species really fights like its rung. Wild and tamed creatures have their own correction.

**Consequence:** the army's strength comes from *which species* it is made of. To beat a species you need an
army of the species just below it, so you climb the ladder one capture at a time. Nothing else (levels, camp)
makes the army hit harder.

On screen, species are drawn **bigger the stronger they are for the zone you are in** (`World.drawScale`): x0.8
for the zone's weakest species, x1.2 for its strongest, from x0.7 (much weaker, earlier zones) to x1.35 (later
zones). Only the drawing changes, not the hitbox. The **Bestiary** (key B) shows each known species' health,
damage and strength compared with the zone's weakest species.

---

## Elites, mini bosses and bosses

Besides its regular species, each zone has special species of its own (`AnimalType.Kind`, column `kind` of
`creatures.csv`), each with its own name and look:

| Kind | Per zone | Where | Strength | Taming | Hero after |
|---|---|---|---|---|---|
| **Regular** | 7 - 10 | Packs along the zone's road, weakest at the entrance, strongest near the boss (`RoadProgress`) | Its rung | 50% (+5% per Taming rank) | 8 kills |
| **Elite** | 3 | **1 pack in 25** (`World.ELITE_PACK_CHANCE`), packs of 1-2, anywhere in the zone | Rungs top - 2.5, top - 1.5, top - 0.5 (between the zone's strongest species) | 50% (+5% per Taming rank) | 3 kills |
| **Mini boss** | 2 (zones 1-9) | Will guard the side gates (3.5.0); for now in Endless only | 60% of its zone boss's multipliers, then its own correction | **Always** | 3 kills |
| **Zone boss** | 1 | Near the gate to the next zone | The strongest of the zone | **Always** | 3 kills |

A boss or mini boss species has **three states** (`AnimalType.hp` / `tamedHp`, `HeroRoster`):

1. **Army copy**: the creature you get every time you defeat it (taming is certain; a full army swaps out its
   weakest creature for it). It fights like a species 1.5 rungs above the zone's strongest (mini bosses 1
   rung). Drawn at 55% of the wild size with a **silver crown**. It keeps the boss behaviors (cleave, slam,
   charge, enrage below 30% health).
2. **Hero**: after **3 defeats**, the copy x2.5 health x2 damage, x1.3 size, gold crown, growing with kills like
   every hero.
3. **Wild** guard: far stronger than its hero (16 to 284 times the copy's power, the hero 7.8 times): the hero
   alone never beats it. The first defeat is a real fight; with its hero and copies in a full army it is a sure
   win in the simulator (see below).

Balance (`tools.BalanceSim`, 160 simulated fights each): the expected level and army at the end of the zone, an
army of the zone's strongest species **without heroes** for the first defeat, then the same army with the boss's
hero (3 defeats) and its 3 copies. **Power** = health x damage per second of one creature, the army copy = 1.

| Zone | Guard | Level | Army | First defeat: army of the zone's strongest | With its hero and 3 copies | Power wild : hero : copy |
|---|---|---|---|---|---|---|
| 1 | Old Grey Badger (mini) | 5 | 8 | Mole 52% | 100% | 17 : 7.8 : 1 |
| 1 | Hive Mother (mini) | 5 | 8 | Mole 49% | 100% | 20 : 7.8 : 1 |
| 1 | Rat King | 5 | 8 | Mole 32% | 100% | 16 : 7.8 : 1 |
| 2 | Elder Stag (mini) | 9 | 14 | Stag 54% | 100% | 33 : 7.8 : 1 |
| 2 | Goblin Chief (mini) | 9 | 14 | Stag 48% | 100% | 35 : 7.8 : 1 |
| 2 | Alpha Fox | 9 | 14 | Stag 36% | 100% | 28 : 7.8 : 1 |
| 3 | Mire Ogre (mini) | 13 | 20 | Crocodile 48% | 99% | 54 : 7.8 : 1 |
| 3 | Leech Mother (mini) | 13 | 20 | Crocodile 50% | 100% | 60 : 7.8 : 1 |
| 3 | Bog Hydra | 13 | 20 | Crocodile 30% | 100% | 50 : 7.8 : 1 |
| 4 | Bandit King (mini) | 17 | 26 | Sandworm 33% | 96% | 65 : 7.8 : 1 |
| 4 | Sandstorm Scorpion (mini) | 17 | 26 | Sandworm 48% | 99% | 72 : 7.8 : 1 |
| 4 | Sand Wyrm | 17 | 26 | Sandworm 39% | 99% | 72 : 7.8 : 1 |
| 5 | Goblin Warlord (mini) | 21 | 32 | Rock Golem 49% | 99% | 86 : 7.8 : 1 |
| 5 | Stone Ram (mini) | 21 | 32 | Rock Golem 54% | 96% | 97 : 7.8 : 1 |
| 5 | Canyon Behemoth | 21 | 32 | Rock Golem 35% | 100% | 89 : 7.8 : 1 |
| 6 | Harpy Queen (mini) | 25 | 38 | Troll 53% | 100% | 107 : 7.8 : 1 |
| 6 | Avalanche Troll (mini) | 25 | 38 | Troll 61% | 100% | 133 : 7.8 : 1 |
| 6 | Wolf Alpha | 25 | 38 | Troll 33% | 100% | 96 : 7.8 : 1 |
| 7 | Ice Wyrm (mini) | 29 | 44 | Mammoth 44% | 99% | 154 : 7.8 : 1 |
| 7 | Yeti Chieftain (mini) | 29 | 44 | Mammoth 46% | 99% | 132 : 7.8 : 1 |
| 7 | Frost Mammoth | 29 | 44 | Mammoth 26% | 98% | 139 : 7.8 : 1 |
| 8 | Myconid Elder (mini) | 33 | 50 | Crystal Golem 39% | 91% | 146 : 7.8 : 1 |
| 8 | Deep Worm (mini) | 33 | 50 | Crystal Golem 53% | 99% | 196 : 7.8 : 1 |
| 8 | Crystal Queen | 33 | 50 | Crystal Golem 50% | 98% | 149 : 7.8 : 1 |
| 9 | Hellhound Alpha (mini) | 37 | 56 | Magma Golem 56% | 98% | 183 : 7.8 : 1 |
| 9 | Fire Giant (mini) | 37 | 56 | Magma Golem 60% | 99% | 195 : 7.8 : 1 |
| 9 | Magma Titan | 37 | 56 | Magma Golem 40% | 98% | 188 : 7.8 : 1 |
| 10 | Ember Dragon | 41 | 60 | Obsidian Knight 33% | 96% | 284 : 7.8 : 1 |

Boss fights of big armies flip from lost to won within about x1.2 of boss strength, so the first defeat (35-65%
targeted) and the fights with the boss hero cannot both be close: the tuning keeps the first defeat possible,
and the wild guard stays **far** stronger than its hero (16 to 284 times the copy's power, the hero 7.8 times).
Regular heroes, abilities and potions are not in these numbers.

**Zone entrance**: an army of the zone before's strongest species against a pack of the next zone's weakest:

| Zone | Next zone's weakest | Army of the zone's strongest alone | + 3 boss copies | + 3 copies and the boss hero |
|---|---|---|---|---|
| 1 | Fox | 0% | 0% | 64% |
| 2 | Leech | 0% | 7% | 68% |
| 3 | Fire Ant Swarm | 0% | 13% | 64% |
| 4 | Coyote | 0% | 18% | 68% |
| 5 | Wolf | 0% | 0% | 64% |
| 6 | Snow Owl | 0% | 4% | 63% |
| 7 | Spore Shooter | 0% | 11% | 64% |
| 8 | Fire Imp | 0% | 1% | 62% |
| 9 | Dragon Whelp | 4% | 16% | 63% |

**Respawn**: a defeated boss comes back **5 minutes** of run time later (`OpenWorldSpawner.BOSS_RESPAWN`), and 5
minutes into every new run once beaten, so it can be fought again for its copies and its hero. Only the
**first** defeat opens the zone's gates, moves the waystone and shows the banner; the timers are kept when the
run is saved.

**Ember Dragon**: its first defeat **wins the cycle** (+300 essence, "Victory!" banner) but the run goes on. When
that run ends (death, abandon, or "End run" in the pause menu) the next cycle starts: enemies +50% health and
damage per cycle, rewards +25%, bosses and waystone reset.

---

## Shaman

Base (`AdventureMode.SHAMAN_HP`, `SHAMAN_DMG`, `World.spawnPlayer`): **100 health, 12 damage per hit** every
0.6 s, reach 1 tile, speed 215.

### Health

| Source | Effect | Where |
|---|---|---|
| **Level** | Health follows the damage of the creatures of your level: x1.41 per rung, about **x2.2 per level** (a zone spans 4 levels and 7 to 10 rungs: x1.8 to x2.4). Level 5 = x32 (3 200 hp), level 9 = x724 (72 400 hp) | `Progression.shamanHpMul`, `World.refreshPlayerStats` |
| **Vitality** (camp, 25 ranks) | **+12% health per rank** (rank 25 = x4) | `World.applyUpgrades` |
| Level up | Fully heals the shaman | `World.gainXp` |

### Healing

| Source | Effect | Where |
|---|---|---|
| Out of combat | After 7 s without fighting, **1.5% of max health per second** | `World.REGEN_DELAY`, `REGEN_RATE` |
| **Potions** | Dropped by 3.5% of wild kills (+2% per **Herbalism** rank, 5 ranks), 3 by bosses: heal **25%** of the shaman's max health (the army is not healed). Last 30 s on the ground | `Pickup`, `World.POTION_CHANCE` |
| **Rally** (ability 1, 30 s cooldown) | Heals the shaman **15%** | `Abilities.RALLY_SELF_HEAL` |
| Tamed healers | Heal the most wounded ally in range, the shaman included | `Behaviors` (healer) |

### Damage

The shaman's **damage never grows**: 12 per hit at every level. He is a leader, not a fighter.

| Source | Effect | Where |
|---|---|---|
| **Spirit Bolt** (ability 3, 16 s cooldown, camp unlock 300 essence) | Blast of 3 tiles around the shaman: 4 x his damage (48) **+ 8% of each creature's max health** (2% on bosses). The % part is what keeps it useful in late zones | `Abilities.BOLT_*` |

### Movement and survival

| Source | Effect | Where |
|---|---|---|
| **Dash** | 0.2 s at x3.2 speed, **invulnerable** while dashing, 4 s cooldown | `World.DASH_COOLDOWN` |
| **Swiftness** (camp, 5 ranks) | **+5% move speed** and **-8% dash cooldown** per rank | `World.applyUpgrades` |

---

## Army

### Size

army size = **3 + level + Leadership rank**, at most **60** (`World.updateArmyCap`, `BASE_ARMY`, `MAX_ARMY`).

| Source | Effect |
|---|---|
| **Level** | +1 creature per level |
| **Leadership** (camp, 20 ranks) | +1 creature per rank |

### Strength: the species you tame

A tamed creature has the **tamed stats of its species** (same rung, its own correction). Levels never change it
(`World.minionMul` is always 1). So the army gets stronger only by taming stronger species:

| Mechanic | Effect | Where |
|---|---|---|
| **Taming** | A wild creature killed by your team joins you with a **50% chance** (+5% per **Taming** rank, 10 ranks, up to 100%). Elites too. Bosses and mini bosses: **always** (their army copy) | `World.tryCapture`, `CAPTURE_CHANCE` |
| **Full army** | A new creature replaces your **weakest** one (power = damage / attack interval x health) only if it is stronger; otherwise it is not taken | `World.tryCapture`, `Army.power` |
| **Boss copies** | Each boss defeat adds a copy that fights like a species 1.5 rungs above the zone's strongest (mini bosses 1 rung), even into a full army | `World.tryCapture`, `fix_tamed` |
| **Splitters** | Their small copies keep their reduced share (35% health, 60% damage) when tamed | `Behaviors.SPLIT_*` |
| **Companions** (camp, 5 ranks) | +1 creature at the start of a run per rank: the weakest species of zone 1 (from the meadow) or the strongest species of the zone before (waystone start) | `World.companionType` |
| **Waystone start** | A run started at a zone's entrance begins with a **full army of the strongest species of the zone before** | `AdventureMode` |
| **Endless start** | 3 creatures of the weakest species, then calm packs of the two weakest species to tame | `EndlessMode` |

### Temporary boosts

| Source | Effect | Where |
|---|---|---|
| **War Cry** (ability 2, 40 s cooldown, camp unlock 150 essence) | Army and heroes: **+50% damage and +20% speed for 6 s** (not the shaman) | `Abilities.WAR_CRY_*` |

### Healing

The army does **not** regenerate out of combat and potions do not heal it.

| Source | Effect | Where |
|---|---|---|
| **Rally** (ability 1, 30 s cooldown) | Heals every creature and hero **25%** of its max health | `Abilities.RALLY_ARMY_HEAL` |
| Tamed healers | Heal the most wounded ally in range every 2.4 s: 5% of its max health + 0.5 x the healer's damage, at most 12% | `Behaviors.HEAL_*` |

---

## Heroes

A hero is a stronger, permanent copy of a species (`HeroRoster`).

| Rule | Value |
|---|---|
| Unlock | Kill **8** creatures of a regular species, **3** of an elite, mini boss or boss (any run, kept in the save). Each species counts its own kills |
| Base stats | The species' tamed stats **x2.5 health, x2.0 damage**, x1.3 size, x1.1 speed (power x5) |
| Growth | **Power from kills** (health and damage each): 1 + 0.25 x log2(1 + kills / 3) |
| Deployed at once | **5** at most (key H to deploy or recall) |
| Death | Comes back after **30 s** |
| Levels | Do not count (the shaman's level never changes a hero) |
| Boosts | War Cry, Rally and tamed healers apply to heroes too |

Hero growth with kills of its species:

| Kills | 3 | 8 | 20 | 50 | 100 | 200 |
|---|---|---|---|---|---|---|
| Health and damage | x1.25 | x1.47 | x1.73 | x2.04 | x2.28 | x2.52 |
| Total vs a tamed creature (health x damage) | x7.8 | x10.8 | x15.0 | x20.8 | x26.0 | x31.8 |

---

## Experience and rewards (how fast you get there)

| Source | Effect | Where |
|---|---|---|
| XP per level | A few packs of the rung expected at that level: 2.5 packs at level 1, +0.25 per level, at most 8 | `World.xpToNext` |
| XP per kill | A whole pack of a rung gives 10 x 1.41^rung XP, split between its members (big packs give less per creature). An elite pack is worth 2 packs, a mini boss 4, a zone boss 8 (of its zone's strongest species), at every defeat | `AnimalType.place` |
| **Wisdom** (camp, 5 ranks) | +10% XP per rank | `World.applyUpgrades` |
| Spirit Essence | 4 per pack in zone 1, x1.6 per zone; elites, mini bosses and bosses as for XP; +level reached at each level up | `AnimalType.place`, `World.gainXp` |
| **Fortune** (camp, 5 ranks) | +10% Spirit Essence per rank | `World.applyUpgrades` |

### Leveling is exponential

The XP a level needs follows the rung expected at that level (x1.41 per rung, **about x2.2 per level**), while a
creature always gives the same XP. Farming one zone gets slow fast; the next zone's creatures give much more
(x1.41 per rung). Packs needed per level (`tools.BalanceSim`, economy table):

| Level | Packs of zone 1's strongest | Packs of zone 2's weakest | Packs of zone 2's strongest | Packs of zone 3's weakest |
|---|---|---|---|---|
| 3 | 0.7 | 0.5 | 0.0 | 0.0 |
| 4 | 1.9 | 1.4 | 0.1 | 0.1 |
| 5 | 4.9 | 3.5 | 0.2 | 0.2 |
| 6 | 11.6 | 8.2 | 0.5 | 0.4 |
| 7 | 26.9 | 19.0 | 1.2 | 0.8 |
| 8 | 62.4 | 44.1 | 2.8 | 1.9 |
| 9 | 144.0 | 101.8 | 6.4 | 4.5 |
| 10 | 361.5 | 255.6 | 16.0 | 11.3 |
| 11 | 905.1 | 640.0 | 40.0 | 28.3 |
| 12 | 2260.3 | 1598.3 | 99.9 | 70.6 |
| 13 | 5632.0 | 3982.4 | 248.9 | 176.0 |
| 14 | 14004.1 | 9902.4 | 618.9 | 437.6 |


---

## What does *not* make you stronger

- **Levels** never raise the shaman's damage nor the army's or heroes' strength: only the shaman's health and
  the army size.
- **The camp** has no upgrade for army strength or shaman damage (Strength and Pack Bond were removed in
  3.2.0 and their essence refunded).
- Items (a future shop) are the planned way to make the army itself stronger.

## The other side: what makes enemies stronger

| Source | Effect |
|---|---|
| Rung | Every species further along a zone's road is stronger: spawns go from the zone's weakest species at its entrance to its strongest near the boss (`RoadProgress`) |
| Zone entrance | A zone's weakest species is one rung above the zone before's strongest: an army of that species loses without the boss's hero and copies (0% in the simulator) and wins about 65% with them |
| Elites | 1 pack in 25 is an elite species of the zone (packs of 1-2, near the top of the zone) |
| Bosses | Tuned by the balance simulator: a full army of the zone's strongest species (no heroes) wins the first defeat about 35-65% of the time (mini bosses 50-80%) |
| Adventure cycles | After beating the Ember Dragon, each new cycle gives enemies **+50%** health and damage (and rewards +25%) |
| Endless waves | Half a rung per wave (power x1.41 per wave); past the strongest species, wild stats keep growing x1.41 per rung. A boss every 10 waves, a mini boss on the other multiples of 5 |

## Camp upgrades at a glance

| Upgrade | Per rank | Max | Affects |
|---|---|---|---|
| Vitality | +12% health | 25 | Shaman health |
| Leadership | +1 army size | 20 | Army size |
| Companions | +1 starting creature | 5 | Army at start |
| Swiftness | +5% speed, -8% dash cooldown | 5 | Shaman movement |
| Wisdom | +10% XP | 5 | Leveling speed |
| Fortune | +10% essence | 5 | Camp progress |
| Herbalism | +2% potion chance | 5 | Shaman healing |
| Taming | +5% taming chance | 10 | Army growth |
| War Cry | Unlocks ability 2 | 1 | Army damage (temporary) |
| Spirit Bolt | Unlocks ability 3 | 1 | Shaman damage (area) |

Cost of a rank: base cost x growth^rank (`Upgrade`). Endless runs use no camp upgrades (War Cry and Spirit Bolt
are unlocked there from the start).
