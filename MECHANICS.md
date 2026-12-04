# JeuNerveux - Strength and health mechanics

Everything that makes the **shaman**, the **army** or the **heroes** stronger, tougher or bigger, with the exact
numbers used by the game (version 3.7.0). The source of each rule is given in `code` (package
`com.example.app.game` unless noted).

## The rule behind everything: the species ladder

Every regular species sits on a **rung** of one ladder (`Progression`, `AnimalType.place`):

- A creature's **power** is **the square root of its health times its damage per second** (since 4.0.0,
  `Progression.power`; it was health x damage before).
- From one rung to the next the power **doubles**: health and damage are both **x1.59** (2 to the power 2/3, since
  the square root of 1.59 x 1.59 = 2). Each species then puts that power more into health or more into damage
  through its role (a tank, a golem or a slime has a lot of health and little damage, an assassin or a bomber the
  opposite).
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

- health = 40 x 1.59^r x role shape x correction
- damage per hit = 5 x 1.59^r x role shape x correction

The **role** (swarm, tank, assassin...) only moves strength between health and damage: every role has the same
power (square root of health times damage per second) on the same rung. The **correction** (`fix_wild`, `fix_tamed` in `creatures.csv`, measured by
`tools.BalanceSim tune`) compensates for behaviors (an exploder dies in its blast, a healer lasts longer...), so
every species really fights like its rung. Wild and tamed creatures have their own correction.

**Consequence:** the army's strength comes from *which species* it is made of. To beat a species you need an
army of the species just below it, so you climb the ladder one capture at a time. Nothing else (levels, camp)
makes the army hit harder.

On screen, each species has a **fixed size** (since 4.0.0, `World.drawScale`): its place in **its own zone**
(where it lives), from x0.8 for the zone's weakest species to x1.2 for its strongest, and it keeps that size in
every other zone (a zone 1 Mole met in zone 3 is still drawn at x1.2). Only the drawing changes, not the hitbox. The **Bestiary** (key B) shows each known species' health,
damage and strength compared with the zone's weakest species.

---

## Elites, mini bosses and bosses

Besides its regular species, each zone has special species of its own (`AnimalType.Kind`, column `kind` of
`creatures.csv`), each with its own name and look:

| Kind | Per zone | Where | Strength | Taming | Hero after |
|---|---|---|---|---|---|
| **Regular** | 7 - 10 | Packs along the zone's road, weakest at the entrance, strongest near the boss (`RoadProgress`) | Its rung | 50% (+5% per Taming rank) | 8 kills |
| **Elite** | 3 | **1 pack in 25** by day, **1 in 12.5 at night** (`World.eliteChance`), packs of 1-2, anywhere in the zone but the first quarter of its road (`AdventureMode.ELITE_MIN_PROGRESS`) | Rungs top - 2.5, top - 1.5, top - 0.5 (between the zone's strongest species) | 50% (+5% per Taming rank) | 3 kills |
| **Mini boss** | 2 (zones 1-9) | Guard the **side gates** (Adventure): the weaker zone's mini boss stands about 12 tiles in front of each one, its first defeat opens the gate for good, back 5 minutes after each defeat (`OpenWorldSpawner`, `AdventureMode.spawnGuard`); also Endless waves | 60% of its zone boss's multipliers, then its own correction | **Always** | 3 kills |
| **Zone boss** | 1 | Near the gate to the next zone | The strongest of the zone | **Always** | 3 kills |

A boss or mini boss species has **three states** (`AnimalType.hp` / `tamedHp`, `HeroRoster`):

1. **Army copy**: the creature you get every time you defeat it (taming is certain; a full army swaps out its
   weakest creature for it). A boss copy fights like **3 creatures of the zone's strongest species** (it is
   measured against them, 1.58 rungs above), a mini boss copy like 2 (1 rung). Its power is only x0.5 to x1.3 theirs: its boss behaviors (cleave, slam, charge, enrage below 30% health) make up the rest. Drawn at 55%
   of the wild size with a **silver crown**.
2. **Hero**: after **3 defeats**, it starts with **the copy's stats** (x1.3 size, gold crown) and grows with every
   further defeat like every hero (x1.82 health and damage after 100 defeats, x2.79 after 3000).
3. **Wild** guard: at least **5.6 times** the power of the zone's strongest species (mini bosses 3.8 times: the
   strength the old rule of 10 and 6 times health x damage gave), and in practice much more (x4 to x61), because it is tuned against a whole army. **The shaman and its hero alone
   never beat it**: 0% in the simulator in every zone, even with a hero after 3000 defeats.

**Every win costs most of the army.** A wild boss or mini boss goes for the **weakest creature within 4 tiles**
first (lowest max health, `World.BOSS_PICK_TILES`), never the shaman while a creature is near: it cuts through
the army's regular creatures, while its copies and heroes last. Beating it leaves few creatures of the zone's
strongest species alive, so the next fight means farming that species again. It never comes back stronger after
a defeat.

Balance (`tools.BalanceSim`, 160 simulated fights each): the expected level and army at the end of the zone, an
army of the zone's strongest species **without heroes** for the first defeat, then with 1 and 2 army copies in
it, then with 3 copies and the boss's hero (just unlocked). Each cell gives the win rate and, in brackets, the
share of the zone's strongest species killed in the fights won. **Power** = square root of the health times the damage
per second of one creature.

| Zone | Guard | Level | Army | Army of | 1st defeat | 2nd (1 copy) | 3rd (2 copies) | With 3 copies and its hero | Wild vs the strongest species (power) |
|---|---|---|---|---|---|---|---|---|---|
| 1 | Old Grey Badger (mini) | 5 | 8 | Mole | 77% (44%) | 66% (55%) | 54% (78%) | 100% (96%) | x4 |
| 1 | Hive Mother (mini) | 5 | 8 | Mole | 50% (50%) | 47% (81%) | 41% (99%) | 79% (100%) | x4 |
| 1 | Rat King | 5 | 8 | Mole | 50% (66%) | 42% (98%) | 35% (100%) | 100% (100%) | x6 |
| 2 | Elder Stag (mini) | 9 | 14 | Stag | 64% (57%) | 54% (65%) | 55% (81%) | 78% (92%) | x8 |
| 2 | Goblin Chief (mini) | 9 | 14 | Stag | 74% (55%) | 64% (69%) | 61% (77%) | 79% (94%) | x9 |
| 2 | Alpha Fox | 9 | 14 | Stag | 30% (68%) | 38% (88%) | 31% (96%) | 97% (100%) | x10 |
| 3 | Mire Ogre (mini) | 13 | 20 | Crocodile | 81% (60%) | 58% (69%) | 56% (79%) | 75% (86%) | x12 |
| 3 | Leech Mother (mini) | 13 | 20 | Crocodile | 61% (62%) | 57% (71%) | 48% (81%) | 57% (92%) | x10 |
| 3 | Bog Hydra | 13 | 20 | Crocodile | 42% (69%) | 46% (74%) | 39% (81%) | 84% (91%) | x11 |
| 4 | Bandit King (mini) | 17 | 26 | Sandworm | 35% (81%) | 36% (81%) | 38% (86%) | 51% (89%) | x15 |
| 4 | Sandstorm Scorpion (mini) | 17 | 26 | Sandworm | 57% (71%) | 53% (76%) | 44% (82%) | 50% (87%) | x12 |
| 4 | Sand Wyrm | 17 | 26 | Sandworm | 38% (73%) | 38% (81%) | 24% (87%) | 49% (95%) | x19 |
| 5 | Goblin Warlord (mini) | 21 | 32 | Rock Golem | 52% (72%) | 68% (74%) | 68% (79%) | 89% (78%) | x21 |
| 5 | Stone Ram (mini) | 21 | 32 | Rock Golem | 75% (67%) | 82% (73%) | 73% (75%) | 76% (72%) | x23 |
| 5 | Canyon Behemoth | 21 | 32 | Rock Golem | 41% (71%) | 44% (77%) | 54% (78%) | 67% (82%) | x27 |
| 6 | Harpy Queen (mini) | 25 | 38 | Troll | 63% (71%) | 68% (76%) | 71% (80%) | 91% (81%) | x24 |
| 6 | Avalanche Troll (mini) | 25 | 38 | Troll | 62% (75%) | 71% (75%) | 69% (78%) | 91% (80%) | x29 |
| 6 | Wolf Alpha | 25 | 38 | Troll | 51% (73%) | 61% (77%) | 73% (78%) | 97% (82%) | x29 |
| 7 | Ice Wyrm (mini) | 29 | 44 | Mammoth | 63% (74%) | 69% (73%) | 74% (77%) | 91% (79%) | x32 |
| 7 | Yeti Chieftain (mini) | 29 | 44 | Mammoth | 53% (78%) | 57% (79%) | 59% (80%) | 83% (82%) | x30 |
| 7 | Frost Mammoth | 29 | 44 | Mammoth | 54% (76%) | 54% (78%) | 57% (83%) | 86% (83%) | x39 |
| 8 | Myconid Elder (mini) | 33 | 50 | Crystal Golem | 51% (74%) | 70% (75%) | 72% (79%) | 86% (79%) | x29 |
| 8 | Deep Worm (mini) | 33 | 50 | Crystal Golem | 54% (74%) | 63% (75%) | 67% (78%) | 84% (80%) | x37 |
| 8 | Crystal Queen | 33 | 50 | Crystal Golem | 49% (78%) | 59% (81%) | 59% (82%) | 82% (84%) | x29 |
| 9 | Hellhound Alpha (mini) | 37 | 56 | Magma Golem | 60% (78%) | 59% (80%) | 66% (79%) | 76% (84%) | x35 |
| 9 | Fire Giant (mini) | 37 | 56 | Magma Golem | 64% (76%) | 68% (77%) | 72% (77%) | 91% (79%) | x37 |
| 9 | Magma Titan | 37 | 56 | Magma Golem | 45% (79%) | 44% (80%) | 53% (82%) | 75% (84%) | x47 |
| 10 | Ember Dragon | 41 | 60 | Obsidian Knight | 44% (78%) | 49% (79%) | 46% (81%) | 70% (84%) | x61 |

The tuning (`BalanceSim.tuneGuard`) aims the first defeat at 50% (mini bosses 65%), keeps the defeats before the
hero winnable, then makes the boss stronger until every win kills at least 60% of the zone's strongest species
and the fights with its hero are won 85% or less (mini bosses 92%), as long as the defeats before the hero stay
above 35% (mini bosses 50%). Boss fights flip from won to lost within a few percent of boss strength, so the
win rates spread around their targets (4.0.0): first defeats 30-54% (mini bosses 35-81%), defeats with 1 or 2
copies 24-82%, with the hero 49-100%. From zone 3 on, every win kills 60-95% of the zone's strongest species; in
zones 1 and 2 the first defeat costs about half of them (44-68%), the next ones 55-100%. In the small armies of zones 1-2
a copy replaces one of the zone's strongest species and adds little against a boss that kills the weakest first,
so the 2nd and 3rd defeats there are no easier than the first. Regular heroes, abilities and potions are not in
these numbers.

In the game, a shaman several levels above the zone (for example level 9, the end of zone 2, back at the Rat
King) has enough health to keep the boss in the fight: the boss kills the lone hero first, but the hero comes back
30 s later and the boss, which never heals while it fights, falls after about 2 minutes (tested with a 3000-kill
hero). At the expected level (tested at level 5) the shaman has to run, the boss goes home and heals, and the hero
alone loses.

**Zone entrance**: an army of the zone before's strongest species against a pack of the next zone's weakest:

| Zone | Next zone's weakest | Army of the zone's strongest alone | + 3 boss copies | + 3 copies and the boss hero |
|---|---|---|---|---|
| 1 | Fox | 0% | 21% | 71% |
| 2 | Leech | 0% | 28% | 68% |
| 3 | Fire Ant Swarm | 9% | 38% | 60% |
| 4 | Coyote | 0% | 28% | 63% |
| 5 | Wolf | 0% | 34% | 61% |
| 6 | Snow Owl | 1% | 36% | 64% |
| 7 | Spore Shooter | 2% | 34% | 63% |
| 8 | Fire Imp | 1% | 32% | 68% |
| 9 | Dragon Whelp | 1% | 31% | 62% |

**Respawn**: a defeated boss comes back **5 minutes** of run time later (`OpenWorldSpawner.BOSS_RESPAWN`), and 5
minutes into every new run once beaten, so it can be fought again for its copies and its hero. Only the
**first** defeat opens the zone's gates, moves the waystone and shows the banner; the timers are kept when the
run is saved.

**Ember Dragon**: its first defeat **wins the cycle** (+300 essence, "Victory!" banner) but the run goes on. When
that run ends (death, abandon, or "End run" in the pause menu) the next cycle starts: enemies +50% health and
damage per cycle, rewards +25%, bosses and waystone reset.

**Ashborn Phoenix (legend, 3.8.0)**: belongs to no zone list, rung or spawn pool. It flies between the islets of
the sea (reached with Wind Feathers) and is fought on the islet where it perches. Health x1.3 and damage x1.2 of
the Ember Dragon in 3.8.0, **softened in 3.8.1 to x0.75 of both** (health x0.98, damage x0.9 of the dragon:
wild power x0.89 since 4.0.0, the square root of health times damage), plus fire breath, a flame nova (the 4 nearest enemies, half its damage and a
burn, every 8 s) and **one rebirth per fight** at half health (x1.09 the dragon's power counting it). Twice the
dragon's XP, essence and gold; its army copy always joins and its hero comes after 3 defeats. It comes back 5
minutes after its death on another islet, **never stronger**. `tools.BalanceSim phoenix`: the army that beats the
dragon 91% of the time (4.0.0) wins 0% (target: at most 35%), and so does that army with the dragon's 3 copies and hero;
with War Paint and Bark Hide 5 on top it wins 100%. A late army with the copies, the hero and 5 zone 10 heroes but
no gear still loses.

---

## Shaman

Base (`AdventureMode.SHAMAN_HP`, `SHAMAN_DMG`, `World.spawnPlayer`): **100 health, 12 damage per hit** every
0.6 s, reach 1 tile, speed 215.

### Health

| Source | Effect | Where |
|---|---|---|
| **Level** | Health follows the damage of the creatures of your level: x1.59 per rung, about **x3.2 per level** (a zone spans 4 levels and 7 to 10 rungs: x2.2 to x3.2). Level 5 = x101 (10 100 hp), level 8 = x2290 (229 000 hp). The species of your level need 6 to 24 hits to kill you, the species one level above 1 to 8 (table below) | `Progression.shamanHpMul`, `World.refreshPlayerStats` |
| **Vitality** (camp, 25 ranks) | **+12% health per rank** (rank 25 = x4) | `World.applyUpgrades` |
| Level up | Fully heals the shaman | `World.gainXp` |

Levels match the species: every species has a **level** (the bestiary's Lv column, `AnimalType.level`), the
shaman level at which it is the expected foe (`Progression.levelAtRung`: a zone spans 4 levels, so 2 or 3 species
share a level; bosses from their power). Hits one creature needs to kill a shaman of that level (no Vitality,
`tools.BalanceSim`): the species of his level take many hits, the next level's few, and they come in packs.

| Level | Shaman HP | Species of that level | Hits they need | Species one level above | Hits they need |
|---|---|---|---|---|---|
| 1 | 100 | Mouse - Sparrow | 19 to 7 | Frog - Bee Swarm | 5 to 4 |
| 2 | 317 | Frog - Bee Swarm | 16 to 11 | Rabbit - Hedgehog | 6 to 4 |
| 3 | 1008 | Rabbit - Hedgehog | 20 to 12 | Beetle - Mole | 7 to 3 |
| 4 | 3200 | Beetle - Mole | 24 to 9 | Fox - Forest Sprite | 6 to 3 |
| 5 | 10.1K | Fox - Forest Sprite | 20 to 9 | Goblin Archer - Wildcat | 3 to 2 |
| 6 | 28.7K | Goblin Archer - Wildcat | 9 to 6 | Badger - Boar | 8 to 4 |
| 7 | 81.2K | Badger - Boar | 23 to 10 | Forest Spider - Stag | 6 to 4 |
| 8 | 229K | Forest Spider - Stag | 16 to 11 | Leech - Toad | 8 to 3 |
| 12 | 20.8M | Marsh Viper - Crocodile | 14 to 10 | Fire Ant Swarm - Cactling | 7 to 2 |
| 16 | 2.11B | Scorpion - Sandworm | 14 to 10 | Coyote - Bat | 6 to 2 |
| 20 | 214B | Ram - Rock Golem | 15 to 15 | Wolf - Harpy | 6 to 2 |
| 24 | 10.9T | Eagle - Troll | 18 to 18 | Snow Owl - Penguin | 7 to 1 |
| 28 | 879T | Polar Bear - Mammoth | 16 to 15 | Spore Shooter - Spore Imp | 4 to 1 |
| 32 | 63.1Qa | Cave Troll - Crystal Golem | 18 to 16 | Fire Imp - Ash Wolf | 4 to 3 |
| 36 | 5.71Qi | Drake - Magma Golem | 15 to 14 | Dragon Whelp - Kobold Spearman | 6 to 4 |
| 40 | 205Qi | Obsidian Knight | 21 to 21 | - | - |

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
(`World.minionHpMul` and `minionDmgMul` are 1 without gear). So the army gets stronger by taming stronger species,
and by the merchants' gear (see Gear below):

| Mechanic | Effect | Where |
|---|---|---|
| **Taming** | A wild creature killed by your team joins you with a **50% chance** (+5% per **Taming** rank, 10 ranks, up to 100%). Elites too. Bosses and mini bosses: **always** (their army copy) | `World.tryCapture`, `CAPTURE_CHANCE` |
| **Full army** | A new creature replaces your **weakest** one (power = square root of health times damage / attack interval) only if it is stronger; otherwise it is not taken | `World.tryCapture`, `Army.power` |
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

A hero is a permanent copy of a species that grows with every kill of its species (`HeroRoster`).

| Rule | Value |
|---|---|
| Unlock | Kill **8** creatures of a regular species, **3** of an elite, mini boss or boss (any run, kept in the save). Each species counts its own kills |
| Base stats | **The species' tamed stats** when unlocked (since 3.4.1), x1.3 size, x1.1 speed, gold crown, outside the army cap |
| Growth | Health and damage each x **p(kills) / p(unlock kills)**, with p(k) = 1 + 0.25 x log2(1 + k / 3) (`HeroRoster.growth`) |
| Deployed at once | **5** at most (key H to deploy or recall) |
| Where | Adventure: deployed and recalled only within **4 tiles of a camp hut** (the start and every opened waystone, `CampHut.REACH_TILES`); a hero unlocked away from a hut waits until you reach one, even with no hero deployed (3.9.1). Endless: anywhere, and a new hero joins at once |
| Death | Comes back after **30 s** |
| HUD | Each deployed hero has a row under the main panel: its health, or the seconds before it comes back (`Hud.drawHeroes`) |
| Levels | Do not count (the shaman's level never changes a hero) |
| Boosts | War Cry, Rally and tamed healers apply to heroes too |

Hero growth with kills of its species (health and damage each; power, the square root of health times damage, in brackets):

| Kills | Unlock | 20 | 50 | 100 | 300 | 1000 | 3000 |
|---|---|---|---|---|---|---|---|
| Regular species (unlock at 8) | x1.00 | x1.18 (x1.3) | x1.39 (x1.6) | x1.55 (x1.9) | x1.81 (x2.4) | x2.11 (x3.1) | x2.38 (x3.7) |
| Elite, mini boss, boss (unlock at 3) | x1.00 | x1.39 (x1.6) | x1.63 (x2.1) | x1.82 (x2.5) | x2.13 (x3.1) | x2.48 (x3.9) | x2.79 (x4.7) |

A boss hero is never stronger than its wild boss: the shaman and the hero alone lose against it in every zone,
even after 3000 defeats (see [Bosses](#elites-mini-bosses-and-bosses)).

---

## Experience and rewards (how fast you get there)

| Source | Effect | Where |
|---|---|---|
| XP per level | Packs of the weakest species of that level: **5 packs at level 1, +12.5 per level, at most 75** | `World.xpToNext` |
| **Species below your level** | Give **half the XP per level** of difference (a level-4 species gives 50% at level 5, 25% at level 6) | `World.xpLevelMul` |
| Endless | Waves set the pace: the quick curve of 3.4 (2.5 packs at level 1, +0.25 per level, at most 8) and no cut | `World.xpForNext` |
| XP per kill | A whole pack of a rung gives 10 x 1.41^rung XP, split between its members (big packs give less per creature). An elite pack is worth 2 packs, a mini boss 4, a zone boss 8 (of its zone's strongest species), at every defeat | `AnimalType.place` |
| **Wisdom** (camp, 5 ranks) | +10% XP per rank | `World.applyUpgrades` |
| Spirit Essence | 4 per pack in zone 1, x1.6 per zone; elites, mini bosses and bosses as for XP; +level reached at each level up | `AnimalType.place`, `World.gainXp` |
| **Fortune** (camp, 5 ranks) | +10% Spirit Essence per rank | `World.applyUpgrades` |

### Leveling follows your species

The XP a level needs follows the species of that level (x1.59 per rung, **about x3.2 per level**), and a species
below your level gives half its XP per level of difference. So the shaman quickly reaches the level of the species
he can beat, one level above them takes several minutes of farming (20 to 55 packs, about 5 minutes), and two
levels above is a long grind (175 to 1200 packs): to level up, tame a stronger species. Packs needed per level
(`tools.BalanceSim`, economy table):

| Level | Packs of zone 1's strongest (level 4) | Packs of zone 2's weakest (level 5) | Packs of zone 2's strongest (level 8) | Packs of zone 3's weakest (level 9) |
|---|---|---|---|---|
| 1 | 0 | 0 | 0 | 0 |
| 2 | 1 | 1 | 0 | 0 |
| 3 | 5 | 3 | 0 | 0 |
| 4 | 21 | 13 | 0 | 0 |
| 5 | 175 | 55 | 1 | 1 |
| 6 | 1212 | 382 | 5 | 3 |
| 7 | 7620 | 2400 | 15 | 9 |
| 8 | 43103 | 13576 | 42 | 27 |
| 9 | 243825 | 76800 | 238 | 75 |
| 10 | 1548191 | 487650 | 1512 | 476 |
| 11 | 9830400 | 3096382 | 9600 | 3024 |
| 12 | 62419149 | 19660800 | 60956 | 19200 |

In the game (autopilot, fresh save, 8 minutes): the shaman reached level 2 in 30 s, then stayed there farming
mice and rats (level 1); before 3.5.0 the same play was level 4 after 4 minutes.


---

## Gear and items (merchants, Adventure)

Bought with **gold** from the three merchant flocks (`Item`, `ShopPanel`). Gear ranks are permanent and apply at
once (`World.applyGear` rescales the shaman, the army and the heroes, keeping their health ratio). Gear is a pure
bonus: **no creature, boss or mini boss is made stronger for it**, and the balance tables above do not count it.

| Gear | Effect per rank | Ranks | Where |
|---|---|---|---|
| **War Paint** | Army and heroes **+8% damage** | 5 (x1.40) | `World.minionDmgMul` |
| **Bark Hide** | Army and heroes **+8% health** | 5 (x1.40) | `World.minionHpMul` |
| **Shaman's Mantle** | Shaman **+10% health** (with levels and Vitality) | 3 (x1.30) | `World.refreshPlayerStats` |
| **Swift Sandals** | Shaman, army and heroes **+6% speed** | 3 (x1.18) | `World.partySpeedMul` |
| **Spirit Lantern** | Night light around the shaman twice as wide | 1 | `World.lanternMul` |
| **Wind Feathers** | The shaman, the army and the heroes fly over water; over the open sea the mistral (2.6 tiles a second, gusts x0.6 to x1.4) carries them | 1 | `World.partyFlight`, `game/Mistral` |

| Consumable | Effect | Where |
|---|---|---|
| **Healing Draught** (key 4) | Shaman +60% of max health, army and heroes +30% | `World.useItem` |
| **Taming Bell** (key 5) | The next 3 creatures defeated join for sure (not bosses; a full army still keeps its strongest) | `World.tryCapture` |
| **Calming Incense** (key 6) | 30 s: wild packs do not go for the party and calm down; bosses, mini bosses and packs you hit still fight | `World.calmed` |

Gold per kill is worked out like Spirit Essence: **5 a pack in zone 1, x1.6 a zone** (`AnimalType.gold`), times the
reward packs (elites 2, mini bosses 4, bosses 8) and the cycle's reward bonus. Prices: `tools.BalanceSim gold`.

## What does *not* make you stronger

- **Levels** never raise the shaman's damage nor the army's or heroes' strength: only the shaman's health and
  the army size.
- **The camp** has no upgrade for army strength or shaman damage (Strength and Pack Bond were removed in
  3.2.0 and their essence refunded).
- **Seasons** change the look and where the merchants are, nothing else.

## The other side: what makes enemies stronger

| Source | Effect |
|---|---|
| Rung | Every species further along a zone's road is stronger: spawns go from the zone's weakest species at its entrance to its strongest near the boss (`RoadProgress`) |
| Zone entrance | A zone's weakest species is one rung above the zone before's strongest: an army of that species loses without the boss's hero and copies (0-9% in the simulator) and wins about 60-71% with them |
| Elites | 1 pack in 25 is an elite species of the zone (packs of 1-2, near the top of the zone), **twice as many at night** |
| Night | A day lasts 24 minutes of run time (`World.DAY_SECONDS`; 8:00 when a run starts). From 19:30 to 6:30 the screen darkens outside a light around the shaman and elite packs are twice as common |
| Roaming packs | Every pack but a boss's walks around on its own (`World.roamPack`) and, once angry, chases whatever it can see up to 12 tiles away with no leash, into other zones too; it then looks 4 s where it lost you and roams on from there. Strong species can follow you into a weaker zone, and the other way round. Packs never walk into the 12 tiles around the start and the run's waystone (`AdventureMode.SAFE_TILES`). Bosses and their escort keep a 10-tile leash and go home to heal |
| Who they attack | A wild creature goes for the nearest member of your party it can see (shaman, army or hero). Once fighting, it switches to another one that is clearly closer (within 75% of the distance, `World.wildBehaviour`), so the shaman is no longer chased through his army after being hit first. Bosses and mini bosses go for the weakest creature within 4 tiles instead |
| Species fights | In Adventure, an aggressive creature attacks another species' roaming pack within **5 tiles** (`World.RIVAL_TILES`), its whole pack joins in (8 tiles once angry; passive species only fight back), and a pack only angry at another species does not look for you farther than usual. A strong species dragged into a weaker zone clears it; creatures killed by another species give no XP, essence or taming. Bosses, mini bosses, their escorts and Endless waves stay out of it (`World.isRival`) |
| Packs around you | **18 packs** (225 creatures at most) in a 24-42 tile ring around the shaman, refilled as they die or fall behind (`OpenWorldSpawner.TARGET_PACKS`): you meet packs 1.5x as often as in 3.5.0 (12 packs) |
| Bosses | Tuned by the balance simulator: a full army of the zone's strongest species (no heroes) wins the first defeat about 35-65% of the time (mini bosses 50-80%); at least 5.6 times the power of that species (mini bosses 3.8), never beaten by the shaman and the boss hero alone, never stronger after a defeat. They go for the weakest creature within 4 tiles first, so a win kills most of the zone's strongest species in the army |
| Adventure cycles | After beating the Ember Dragon, each new cycle gives enemies **+50%** health and damage (and rewards +25%) |
| Endless waves | Half a rung per wave (power x1.41 per wave); past the strongest species, wild stats keep growing x1.59 per rung (power x2). A boss every 10 waves, a mini boss on the other multiples of 5 |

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
