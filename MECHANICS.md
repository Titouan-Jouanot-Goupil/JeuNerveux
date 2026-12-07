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

Balance (`tools.BalanceSim`, 160 simulated fights each): the expected level at the end of the zone and the army
size with the Leadership that 20 minutes of that zone's essence buy (camp table below), an army of the zone's
strongest species **without heroes** for the first defeat, then with 1 and 2 army copies in
it, then with 3 copies and the boss's hero (just unlocked). Each cell gives the win rate and, in brackets, the
share of the zone's strongest species killed in the fights won. **Power** = square root of the health times the damage
per second of one creature. "One Leadership rank less": the first defeat with one creature fewer (the Sand Wyrm
was retuned after that column was measured).

| Zone | Guard | Level | Army | Army of | 1st defeat | 1st, one Leadership rank less | 2nd (1 copy) | 3rd (2 copies) | With 3 copies and its hero | Wild vs the strongest species (power) | Wild vs its army copy |
|---|---|---|---|---|---|---|---|---|---|---|---|
| 1 | Old Grey Badger (mini) | 5 | 11 | Mole | 39% (55%) | 6% | 36% (73%) | 16% (89%) | 56% (98%) | x7 | x10.3 |
| 1 | Hive Mother (mini) | 5 | 11 | Mole | 40% (62%) | 4% | 27% (75%) | 13% (96%) | 47% (98%) | x6 | x11.3 |
| 1 | Rat King | 5 | 11 | Mole | 34% (62%) | 0% | 23% (83%) | 10% (98%) | 91% (99%) | x8 | x8.0 |
| 2 | Elder Stag (mini) | 9 | 15 | Stag | 34% (65%) | 20% | 23% (75%) | 23% (78%) | 49% (92%) | x9 | x12.8 |
| 2 | Goblin Chief (mini) | 9 | 15 | Stag | 30% (66%) | 15% | 34% (79%) | 16% (86%) | 43% (97%) | x10 | x12.9 |
| 2 | Alpha Fox | 9 | 15 | Stag | 18% (76%) | 1% | 12% (87%) | 8% (96%) | 66% (99%) | x11 | x10.0 |
| 3 | Mire Ogre (mini) | 13 | 20 | Crocodile | 33% (72%) | 19% | 28% (81%) | 17% (86%) | 36% (97%) | x13 | x17.5 |
| 3 | Leech Mother (mini) | 13 | 20 | Crocodile | 53% (66%) | 38% | 38% (73%) | 33% (86%) | 43% (93%) | x10 | x18.0 |
| 3 | Bog Hydra | 13 | 20 | Crocodile | 20% (74%) | 4% | 25% (84%) | 21% (90%) | 67% (96%) | x12 | x14.1 |
| 4 | Bandit King (mini) | 17 | 24 | Sandworm | 43% (73%) | 26% | 34% (80%) | 32% (86%) | 41% (89%) | x15 | x19.6 |
| 4 | Sandstorm Scorpion (mini) | 17 | 24 | Sandworm | 44% (75%) | 21% | 35% (83%) | 24% (85%) | 43% (92%) | x12 | x20.8 |
| 4 | Sand Wyrm | 17 | 24 | Sandworm | 47% (67%) | - | 42% (75%) | 35% (81%) | 63% (94%) | x19 | x18.0 |
| 5 | Goblin Warlord (mini) | 21 | 28 | Rock Golem | 27% (76%) | 19% | 36% (80%) | 33% (85%) | 48% (86%) | x20 | x23.3 |
| 5 | Stone Ram (mini) | 21 | 28 | Rock Golem | 48% (75%) | 18% | 32% (77%) | 40% (83%) | 40% (86%) | x22 | x25.0 |
| 5 | Canyon Behemoth | 21 | 28 | Rock Golem | 16% (81%) | 1% | 17% (85%) | 19% (93%) | 61% (94%) | x26 | x19.9 |
| 6 | Harpy Queen (mini) | 25 | 33 | Troll | 36% (79%) | 18% | 34% (84%) | 36% (84%) | 69% (87%) | x22 | x25.6 |
| 6 | Avalanche Troll (mini) | 25 | 33 | Troll | 31% (80%) | 17% | 34% (82%) | 45% (84%) | 57% (85%) | x28 | x31.3 |
| 6 | Wolf Alpha | 25 | 33 | Troll | 13% (86%) | 1% | 17% (89%) | 35% (91%) | 66% (93%) | x28 | x20.9 |
| 7 | Ice Wyrm (mini) | 29 | 37 | Mammoth | 16% (82%) | 6% | 26% (83%) | 28% (86%) | 51% (91%) | x30 | x33.6 |
| 7 | Yeti Chieftain (mini) | 29 | 37 | Mammoth | 33% (79%) | 18% | 38% (81%) | 39% (84%) | 67% (87%) | x28 | x30.0 |
| 7 | Frost Mammoth | 29 | 37 | Mammoth | 21% (83%) | 5% | 28% (84%) | 34% (87%) | 63% (88%) | x36 | x26.3 |
| 8 | Myconid Elder (mini) | 33 | 42 | Crystal Golem | 29% (83%) | 20% | 37% (86%) | 44% (88%) | 52% (89%) | x27 | x31.9 |
| 8 | Deep Worm (mini) | 33 | 42 | Crystal Golem | 27% (78%) | 21% | 39% (81%) | 40% (84%) | 53% (89%) | x35 | x41.0 |
| 8 | Crystal Queen | 33 | 42 | Crystal Golem | 18% (84%) | 14% | 36% (86%) | 41% (89%) | 67% (90%) | x26 | x27.0 |
| 9 | Hellhound Alpha (mini) | 37 | 46 | Magma Golem | 32% (81%) | 27% | 40% (83%) | 40% (86%) | 67% (85%) | x31 | x36.4 |
| 9 | Fire Giant (mini) | 37 | 46 | Magma Golem | 23% (84%) | 21% | 35% (85%) | 33% (86%) | 51% (87%) | x35 | x39.6 |
| 9 | Magma Titan | 37 | 46 | Magma Golem | 14% (83%) | 4% | 24% (87%) | 21% (89%) | 44% (89%) | x43 | x33.0 |
| 10 | Ember Dragon | 41 | 51 | Obsidian Knight | 24% (81%) | 15% | 20% (82%) | 38% (82%) | 49% (84%) | x55 | x43.9 |

The tuning (`BalanceSim.tuneGuard`, 4.1.0) aims the first defeat at about 25% (mini bosses 40%), keeps the
defeats before the hero above 15% (mini bosses 25%), then makes the boss stronger until every win kills at least 60%
of the zone's strongest species and the fights with its hero are won 60% or less (mini bosses 75%). The wild state is
also at least **10 times as powerful as its own army copy** (mini bosses 6 times; the Rat King 8 times, as 10 left
the small zone 1 army no chance even with its hero). Boss fights flip from won to lost within a few percent of boss
strength (the Leech Mother goes from 87% to 1% between x0.92 and x1.05, the Sand Wyrm from 51% to 7% between x0.994
and x1), so the win rates spread around their targets; four guards were set by hand from `BalanceSim probe` (Rat
King, Sand Wyrm, Leech Mother, Bandit King). Results: first defeats of zone bosses 13-47% (eight of ten at 13-34%),
of mini bosses 16-53%; with one Leadership rank less 0-38% (zone bosses 0-15%); with 1 or 2 copies 8-45%; with the
hero 36-91%. Every first win kills 55-86% of the zone's strongest species. Wild guards are x6 to x55 the power of
that species and x8 to x44 the power of their army copy. In the small armies of zones 1-2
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
| **Level** | Health follows the damage of the creatures of the level **before** yours (4.1.0; levels 1 and 2 share 100 hp): x1.59 per rung, about **x3.2 per level** (a zone spans 4 levels and 7 to 10 rungs: x2.2 to x3.2). Level 5 = x32 (3 200 hp), level 8 = x812 (81 200 hp). The species of your level need 2 to 19 hits to kill you (mostly 3 to 8), the species one level above 1 to 5 (table below) | `Progression.shamanHpMul`, `World.refreshPlayerStats` |
| **Vitality** (camp, 25 ranks, x1.5 essence per rank) | **+12% health per rank** (rank 25 = x4; 20 minutes of a zone's essence buy rank 5 in zone 1, 15 in zone 10) | `World.applyUpgrades` |
| Level up | Fully heals the shaman | `World.gainXp` |

Levels match the species: every species has a **level** (the bestiary's Lv column, `AnimalType.level`), the
shaman level at which it is the expected foe (`Progression.levelAtRung`: a zone spans 4 levels, so 2 or 3 species
share a level; bosses from their power). Hits one creature needs to kill a shaman of that level (no Vitality,
`tools.BalanceSim`): the species of his level take many hits, the next level's few, and they come in packs.

| Level | Shaman HP | Species of that level | Hits they need | Species one level above | Hits they need |
|---|---|---|---|---|---|
| 1 | 100 | Mouse - Sparrow | 19 to 7 | Frog - Bee Swarm | 5 to 4 |
| 2 | 100 | Frog - Bee Swarm | 5 to 4 | Rabbit - Hedgehog | 2 to 1 |
| 3 | 317 | Rabbit - Hedgehog | 6 to 4 | Beetle - Mole | 2 to 1 |
| 4 | 1008 | Beetle - Mole | 7 to 3 | Fox - Forest Sprite | 2 to 1 |
| 5 | 3200 | Fox - Forest Sprite | 6 to 3 | Goblin Archer - Wildcat | 1 to 1 |
| 6 | 10.1K | Goblin Archer - Wildcat | 3 to 2 | Badger - Boar | 3 to 1 |
| 7 | 28.7K | Badger - Boar | 8 to 4 | Forest Spider - Stag | 2 to 1 |
| 8 | 81.2K | Forest Spider - Stag | 6 to 4 | Leech - Toad | 3 to 1 |
| 12 | 6.55M | Marsh Viper - Crocodile | 4 to 3 | Fire Ant Swarm - Cactling | 2 to 0 |
| 16 | 665M | Scorpion - Sandworm | 4 to 3 | Coyote - Bat | 2 to 1 |
| 20 | 67.6B | Ram - Rock Golem | 5 to 5 | Wolf - Harpy | 2 to 1 |
| 24 | 4.32T | Eagle - Troll | 7 to 7 | Snow Owl - Penguin | 3 to 0 |
| 28 | 277T | Polar Bear - Mammoth | 5 to 5 | Spore Shooter - Spore Imp | 1 to 0 |
| 32 | 22.3Qa | Cave Troll - Crystal Golem | 6 to 6 | Fire Imp - Ash Wolf | 2 to 1 |
| 36 | 1.80Qi | Drake - Magma Golem | 5 to 4 | Dragon Whelp - Kobold Spearman | 2 to 1 |
| 40 | 91.5Qi | Obsidian Knight | 9 to 9 | - | - |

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
| **Spirit Bolt** (ability 3, 16 s cooldown, camp unlock 300 essence) | Blast of 3 tiles around the shaman: every enemy in it, bosses too, takes **10% of the shaman's own max health** (150K health: 15K damage); the shaman takes nothing. It grows with the shaman, so it stays useful in late zones and hits harder when over-levelled (4.15.0; was 4 x his damage + 8% of each creature's max health) | `Abilities.BOLT_*` |

### Movement and survival

| Source | Effect | Where |
|---|---|---|
| **Dash** | 0.2 s at x3.2 speed, **invulnerable** while dashing, 4 s cooldown | `World.DASH_COOLDOWN` |
| **Swiftness** (camp, 5 ranks) | **+5% move speed** and **-8% dash cooldown** per rank | `World.applyUpgrades` |
| **Dodging** | Shots fly straight (4.14.0): they aim where you are heading, so a change of course makes them miss; a missed shot can hit someone else on its path. Healing sparks still home | `Projectile` |
| **Death** | Ends the run (Adventure); the next run starts at the level you had (4.14.0, was the waystone's level), or the waystone's level if higher. A new cycle starts again at level 1 | `AdventureMode.startFresh` |

---

## Army

### Size

army size = **3 + level + Leadership rank**, at most **60** (`World.updateArmyCap`, `BASE_ARMY`, `MAX_ARMY`).

| Source | Effect |
|---|---|
| **Level** | +1 creature per level |
| **Leadership** (camp, 10 ranks, x3 essence per rank) | +1 creature per rank (20 minutes of a zone's essence buy rank 3 in zone 1, 7 in zone 10) |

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
| Night | A day lasts 24 minutes of play (`World.DAY_SECONDS`). Adventure: the clock is the save's calendar, so it goes on across runs and deaths (4.14.0, was 8:00 every run); other modes: 8:00 when a run starts. From 19:30 to 6:30 the screen darkens outside a light around the shaman and elite packs are twice as common |
| Roaming packs | Every pack but a boss's walks around on its own (`World.roamPack`) and, once angry, chases whatever it can see up to 12 tiles away with no leash, into other zones too; it then looks 4 s where it lost you and roams on from there. Strong species can follow you into a weaker zone, and the other way round. Packs never walk into the 12 tiles around the start and the run's waystone (`AdventureMode.SAFE_TILES`). Bosses and their escort keep a 10-tile leash and go home to heal |
| Who they attack | A wild creature goes for the nearest member of your party it can see (shaman, army or hero). Once fighting, it switches to another one that is clearly closer (within 75% of the distance, `World.wildBehaviour`), so the shaman is no longer chased through his army after being hit first. Bosses and mini bosses go for the weakest creature within 4 tiles instead |
| Species fights | In Adventure, an aggressive creature attacks another species' roaming pack within **5 tiles** (`World.RIVAL_TILES`), its whole pack joins in (8 tiles once angry; passive species only fight back), and a pack only angry at another species does not look for you farther than usual. A strong species dragged into a weaker zone clears it; creatures killed by another species give no XP, essence or taming. Bosses, mini bosses, their escorts and Endless waves stay out of it (`World.isRival`) |
| Packs around you | **18 packs** (225 creatures at most) in a 24-42 tile ring around the shaman, refilled as they die or fall behind (`OpenWorldSpawner.TARGET_PACKS`): you meet packs 1.5x as often as in 3.5.0 (12 packs) |
| Bosses | Tuned by the balance simulator: a full army of the zone's strongest species (no heroes) with the Leadership and Vitality 20 minutes of the zone's essence buy wins the first defeat about a quarter of the time (13-47%; mini bosses 16-53%); at least 5.6 times the power of that species (mini bosses 3.8) and 10 times its own army copy (mini bosses 6, the Rat King 8), never beaten by the shaman and the boss hero alone, never stronger after a defeat. They go for the weakest creature within 4 tiles first, so a win kills most of the zone's strongest species in the army |
| Adventure cycles | After beating the Ember Dragon, each new cycle gives enemies **+50%** health and damage (and rewards +25%) |
| Endless waves | Half a rung per wave (power x1.41 per wave); past the strongest species, wild stats keep growing x1.59 per rung (power x2). A boss every 10 waves, a mini boss on the other multiples of 5 |

## Camp upgrades at a glance

| Upgrade | Per rank | Max | First rank (essence) | Each rank costs | Affects |
|---|---|---|---|---|---|
| Vitality | +12% health | 25 | 20 | x1.5 | Shaman health |
| Leadership | +1 army size | 10 | 20 | **x3** | Army size |
| Companions | +1 starting creature | 5 | 60 | x2.5 | Army at start |
| Swiftness | +5% speed, -8% dash cooldown | 5 | 30 | x2 | Shaman movement |
| Wisdom | +10% XP | 5 | 40 | x2.2 | Leveling speed |
| Fortune | +10% essence | 5 | 50 | x2.2 | Camp progress |
| Herbalism | +2% potion chance | 5 | 40 | x2 | Shaman healing |
| Taming | +5% taming chance | 10 | 30 | x1.8 | Army growth |
| War Cry | Unlocks ability 2 | 1 | 150 | - | Army damage (temporary) |
| Spirit Bolt | Unlocks ability 3 | 1 | 300 | - | Shaman damage (area) |

Cost of a rank: first rank x growth^rank (`Upgrade`). Since 4.1.0 every upgrade is exponentially expensive, so
the rank reachable is known: 20 minutes of farming a zone (4 packs a minute, `Item.INCOME_PACKS_PER_MINUTE`, Fortune
not counted) bring 320 x 1.6^zone Spirit Essence, and each upgrade gets its own 20 minutes (`Progression.campRank`).
The balance simulator gives the zone's own species the ranks of 20 minutes in the zone before, and its boss and
mini bosses the ranks of 20 minutes in that zone:

| Zone | Essence in 20 min | Vitality | Leadership | Companions | Swiftness | Wisdom | Fortune | Herbalism | Taming |
|---|---|---|---|---|---|---|---|---|---|
| 1 | 320 | 5 | 3 | 2 | 3 | 2 | 2 | 3 | 3 |
| 2 | 512 | 6 | 3 | 2 | 4 | 3 | 3 | 3 | 4 |
| 3 | 819 | 7 | 4 | 3 | 4 | 4 | 3 | 4 | 5 |
| 4 | 1311 | 8 | 4 | 3 | 5 | 4 | 4 | 5 | 6 |
| 5 | 2097 | 9 | 4 | 4 | 5 | 5 | 4 | 5 | 6 |
| 6 | 3355 | 10 | 5 | 4 | 5 | 5 | 5 | 5 | 7 |
| 7 | 5369 | 12 | 5 | 5 | 5 | 5 | 5 | 5 | 8 |
| 8 | 8590 | 13 | 6 | 5 | 5 | 5 | 5 | 5 | 9 |
| 9 | 13744 | 14 | 6 | 5 | 5 | 5 | 5 | 5 | 10 |
| 10 | 21990 | 15 | 7 | 5 | 5 | 5 | 5 | 5 | 10 |

Saves from before 4.1.0 get every rank refunded at the old prices and reset to 0 (save balance 6). Endless runs use no camp upgrades (War
Cry and Spirit Bolt are unlocked there from the start).

## Bot shamans (Adventure, 4.3.0)

Up to five rival shamans per save (0 to 5, one per personality, chosen with the save; 3 in older saves) play by the player's rules (`game/bots/BotShaman`):

| Rule | Value |
|---|---|
| Start | Zone 1 where the mice live (first fifth of the road, 15-45 tiles from the camp), level 1; or (not a Traitor, 1 chance in 2) zones 2 to N geared (N chosen at new game, 1 to 9, default 5: `bots.maxStartZone`, 4.10.0): entry level, the ranks of 20 minutes of the zone before, a hero per earlier zone (up to 5), a full army of the zone's weakest species |
| Health, army size, xp | The player's formulas (`Progression`), with its own camp ranks |
| Camp purchases | Weights Leadership 3, Vitality 2, Taming 1.5, War Cry 4 (4.11.1: it ends real fights before they cost creatures; 4.13.0: on paper too, was 1.1), the others 1: it buys the best weight per essence it can afford. A live bot walks back to its camp from anywhere in its zone when new heroes would add a fifth of its power, or 4 minutes after its last visit with ranks to buy (4.11.1) |
| Real unit | Within 24 tiles of the player; stored on paper beyond 32 tiles (4.9.0, it was 48 and 64: the bots near you kept falling to the roaming rats of the start and never grew); always real with full reality (new-game toggle, `bots.alwaysReal`, 4.11.0): the world spawns around every live shaman as around the player |
| Paper farming | 0.9 packs a minute (4.11.0, was 3.2: a human's pace, 40-90K power at 30 minutes) of the strongest species of its zone whose average pack has a fight ratio (their total health × damage per second over its own) of at most 0.7, with their rewards and captures; each of its creatures falls with half the fight's health cost (1 - √(1 - ratio)); elites the same way. Its side counts its shaman's abilities as a live fight has them (4.13.0): health ×1.25 (one Rally), damage × War Cry over a 7 s fight once bought (×1.69: live bots' real fights last 7 s); without them most rungs past zone 1 were out of reach of a full army of the rung below (Forest Sprite → Goblin Archer: ratio 1.33) |
| Boss attempt on paper | Win odds 0.25 × (its power / the reference power)^4, its power ×1.30 for one Rally and one War Cry in a 30 s boss fight (4.13.0: the reference leaves abilities out, and live bots won all their Rat King fights); tried at 45%, or at 25% after 20 minutes in the zone once its power stops growing (4.13.0: under 10% in 5 minutes); a win costs 70% of its army |
| Next zone | Once its boss is beaten and it is one level under the next zone's entry level, or two under with a full army again (4.13.0); 48 paper bots: all in zone 5 by 200 game minutes, median 153, zones 1-4 in 39 / 51 / 27 / 26 minutes (median) |
| Hunting near the player | Packs at a fight ratio of at most 0.6 against its live side, current health (4.11.1, was 0.4), 0.65 for a calm passive pack alone with its army over 80% health; the packs within 9 tiles count. It takes the fight worth the most per distance: captures (chance × tamed power, into a free slot or over its weakest creature) plus experience (4.11.1, was the pack's power: it hunted the nearest mice and rats). It walks along the road to the grounds of the strongest species it beats when what is around is worth under a quarter of a pack there; alone (only then) it kites melee packs slower than it, counted at 40% of their strongest member's damage |
| With its army (4.11.1) | Its shaman stands half a tile beyond its reach from the foe its creatures fight (2 tiles under 70% health), so its whole formation is in the fight; hit hard (dead in under 6 s, or under 60% health), it steps behind its creatures, at least 4 tiles from its attackers. It stays while any creature fights or was hit in the last 3 s. Out of a fight it walks at half pace while a quarter of its creatures trail over 6 tiles (4 s at most), and waits for them before a calm pack. It keeps 9.5-10 tiles from packs at a ratio over 0.45 (elites 14) and away from an aggressive pack its quick fight estimate (`FightSim`) says it loses to |
| Retreat | Health under 35% with no potion, or a fight ratio over 1.2 against what is within 6 tiles, only when its creatures outrun their chasers, alone, or at 3 times its side (4.11.1: slow creatures falling back died from behind); it runs along the most open direction away from every hostile unit within 10 tiles, a little toward its camp, and dashes when caught (4.11.0) |
| Rest | Under 45% health it waits out of combat until 80% (the shaman's regeneration); its army under 60% health, until Rally brings it to 75% |
| Dodging (4.14.0) | When a foe shot (they fly straight) would hit its shaman on its way, it takes the free way of 16 (or stands) that the fewest shots would hit, the closest to its way (`BotBrain.dodge`) |
| Walking (4.14.1, 4.14.2) | Its path search sees 40 tiles around it. A goal over 20 tiles away is walked to along the zone's road (aiming 12 tiles ahead on it) when the road is at most 1.3 times the straight way, or once it got no tile closer walking straight for 10 s (then for that goal from anywhere). Its nearest camp and the length of a camp trip count along the road. Travelling to the next zone ends on the entrance tile itself (it used to stop on the near side of the border). Standing still as long again on the road (within 6 tiles), it searches a path over the area around it and its goal (80 tiles around both, at most 200 from it) and follows it while the goal is over 20 tiles away (4.14.2: a bot in a pocket of zone 3 was 76 tiles from its camp in a straight line, 310 by the way out). Before, bots stood against the walls of zones 3 and 4 for up to an hour; every far goal by road made zone 1 20 minutes slower (`BotBrain.roadNeeded`, `BotBrain.longPath`, `AdventureMode.roadVia`) |
| Death | Back after 10 s (4.14.1, was 60) in the zone of its furthest waystone (or its first zone), where its weakest species live, at its own level (4.14.0: a death keeps it, like the player's; the zone's entry level if higher), with its camp companions; past zone 1 with a full army of the zone before's strongest species, like the player's new run at a waystone (4.13.1, was 2 companions); keeps essence, camp ranks and heroes |
| Shaman fights | Only between hostile sides: a hit makes both sides hostile for 25 s |

A boss beaten by a bot opens its gates for everyone. Bots never make any creature stronger.

### Personalities (4.4.0)

Total power = the shaman's power × its health ratio + its army and heroes (`Diplomacy.power`). Shamans notice each
other within 20 tiles, once a second.

| Personality | Attacks | Alliances |
|---|---|---|
| Kind | Never; attacked, it flees and avoids the attacker 4 min; caught far away (on paper) it escapes to its nearest camp, losing 25% of its army, and the attacker leaves it alone 4 min | Offers to anyone (every 4 min); accepts unless it avoids you |
| Traitor | A shaman under 90% of its power, or under 40% health | Offers when under 50% of yours; accepts when weaker; breaks it at 1.5 times your power |
| Honorable | Challenges (50%, every 3 min) an equal or higher level shaman with at least 70% of its power, never a lower level one or a Kind bot; 3 s warning | Offers 30% of the time; refuses Traitors and attackers; never breaks a truce |
| Vengeful | Whoever hit it, until one of them falls (hunts it across the map) | Accepts 60% of the time, never with its enemy |
| Mercenary | Its employer's enemies | Only for gold: 5 minutes for 3 minutes of its zone's gold income × (1 + 5% per level); a bot at war takes it over by paying 1.5 times; hired by the player, it can hunt a rival weaker than itself instead of guarding (4.9.0) |

The player's side fights bots only on his order (R / HUD button, 4.4.1): off, it ignores every bot; on, it attacks
the non-allied bots within 12 tiles. A hit between sides makes them hostile 25 s; a declared attack lasts 90 s. Alliances last 5 minutes. Far bots at
war fight on paper when they meet (win odds a² / (a² + b²), the winner loses 40% of its army); a Kind bot never fights there, it escapes (see Kind). Near you (4.11.1), a bot whose army falls with a hostile
rival bot within 15 tiles is beaten the same way: the war ends (a grudge or challenge too), it keeps away 4 minutes and
neither picks a fight with the other for 10; a bot with no army, or under 80% of its enemy's power, does not go after
it (it still defends itself within 4 tiles). No rule here makes any creature stronger.

## Achievements (4.8.0)

Earned once for the whole game (`Achievements`, `achievements.properties` in the saves folder). None of them makes
anything stronger. State achievements are checked once a second in Adventure, so progress already made in a save
counts as soon as it is loaded; the others unlock when they happen.

| Achievement | Condition |
|---|---|
| Dangerous friends | An alliance with a Traitor (offered or accepted) |
| Saw it coming | A Traitor ally breaks the alliance and attacks you (once 1.5 times your power) |
| Sword for hire | You hire a Mercenary |
| Rival down | Your side lands the killing blow on a rival shaman |
| Last shaman standing | You have defeated every rival of the save at least once (saved per bot, `bot.N.byYou`) |
| Honour satisfied | You defeat an Honorable shaman while it fights the challenge it made you |
| First blood / Lord of the ten lands | 1 / every zone boss of the save beaten |
| Halfway there / The far end | You reach zone 5 / zone 10 |
| Beast tamer | 100 creatures tamed in the save |
| Naturalist | Every species discovered |
| Hall of heroes | 10 heroes unlocked in the save |
| Ashes to ashes / Dragonslayer | You defeat the Ashborn Phoenix / the Ember Dragon |
| First to the boss | You beat a zone boss no rival has beaten yet (in a save with rivals) |
| No heroes needed | You beat a zone boss with no living hero in your army |
| Lone shaman | Level 10 in a save with no rivals |
| Golden paws | 10 000 gold at once |
| Race against the clock | You beat the Ember Dragon before any rival does, in a save with a rival that first appeared in zone 5 or further (4.9.0) |
