# JeuNerveux - Strength and health mechanics

Everything that makes the **shaman**, the **army** or the **heroes** stronger, tougher or bigger, with the exact
numbers used by the game (version 3.3.0). The source of each rule is given in `code` (package
`com.example.app.game` unless noted).

## The rule behind everything: the species ladder

Every species sits on a **rung** of one ladder (`Progression`, `AnimalType.place`):

- From one rung to the next, health and damage are both **x1.41** (square root of 2), so the **power**
  (health x damage) **doubles**.
- Inside a zone, each species is one rung above the previous one, from the weakest to the strongest.
- The weakest species of a zone sits half a rung below the strongest of the zone before.

| Zone | Species | Rungs | Power of its strongest vs the weakest mouse |
|---|---|---|---|
| 1 Whisper Meadow | 10 | 0 - 9 | x512 |
| 2 Thornwood Forest | 9 | 8.5 - 16.5 | x92 000 |
| 3 Mirefen Swamp | 10 | 16 - 25 | x3.4e7 |
| 4 Sunscorch Dunes | 10 | 24.5 - 33.5 | x1.2e10 |
| 5 Redrock Canyon | 10 | 33 - 42 | x4.4e12 |
| 6 Howling Peaks | 8 | 41.5 - 48.5 | x4.0e14 |
| 7 Frostveil Tundra | 10 | 48 - 57 | x1.4e17 |
| 8 Glimmer Grotto | 9 | 56.5 - 64.5 | x2.6e19 |
| 9 Ashen Wastes | 10 | 64 - 73 | x9.4e21 |
| 10 Dragon's Maw | 7 | 72.5 - 78.5 | x4.3e23 |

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

## Shaman

Base (`AdventureMode.SHAMAN_HP`, `SHAMAN_DMG`, `World.spawnPlayer`): **100 health, 12 damage per hit** every
0.6 s, reach 1 tile, speed 215.

### Health

| Source | Effect | Where |
|---|---|---|
| **Level** | Health follows the damage of the creatures of your level: x1.41 per rung, about **x2.1 per level** (a zone spans 4 levels and ~8.5 rungs). Level 5 = x19 (1 900 hp), level 9 = x256 (25 600 hp) | `Progression.shamanHpMul`, `World.refreshPlayerStats` |
| **Vitality** (camp, 25 ranks) | **+12% health per rank** (rank 25 = x4) | `World.applyUpgrades` |
| Level up | Fully heals the shaman | `World.gainXp` |

### Healing

| Source | Effect | Where |
|---|---|---|
| Out of combat | After 7 s without fighting, **1.5% of max health per second** | `World.REGEN_DELAY`, `REGEN_RATE` |
| **Potions** | Dropped by 3.5% of wild kills (+2% per **Herbalism** rank, 5 ranks): heal **25%** of the shaman's max health (the army is not healed). Last 30 s on the ground | `Pickup`, `World.POTION_CHANCE` |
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
| **Taming** | A wild creature killed by your team joins you with a **50% chance** (+5% per **Taming** rank, 10 ranks, up to 100%). Elites resist: chance x0.6. Bosses cannot be tamed | `World.tryCapture`, `CAPTURE_CHANCE` |
| **Full army** | A new creature replaces your **weakest** one (power = damage / attack interval x health) only if it is stronger; otherwise it is not taken | `World.tryCapture`, `Army.power` |
| **Elites** | 10% of wild creatures are golden elites: **x2.5 health, x1.8 damage**, x1.35 size, x3 XP and essence. A tamed elite **stays elite** | `World.ELITE_*`, `World.makeElite` |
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
| Unlock | Kill **8** creatures of a species (any run, kept in the save). Bosses cannot be heroes |
| Base stats | The species' tamed stats **x2.5 health, x2.0 damage**, x1.3 size, x1.1 speed (power x5) |
| Growth | **Power from kills** (health and damage each): 1 + 0.25 x log2(1 + kills / 3) |
| Deployed at once | **5** at most (key H to deploy or recall) |
| Death | Comes back after **30 s** |
| Levels | Do not count (the shaman's level never changes a hero) |
| Boosts | War Cry, Rally and tamed healers apply to heroes too |

Hero growth with kills of its species:

| Kills | 8 | 20 | 50 | 100 | 200 |
|---|---|---|---|---|---|
| Health and damage | x1.47 | x1.73 | x2.04 | x2.28 | x2.52 |
| Total vs a tamed creature (health x damage) | x10.8 | x15.0 | x20.8 | x26.0 | x31.8 |

Kills count for the species' base type: killing a boss counts for the species it is based on.

---

## Experience and rewards (how fast you get there)

| Source | Effect | Where |
|---|---|---|
| XP per level | A few packs of the rung expected at that level: 2.5 packs at level 1, +0.25 per level, at most 8 | `World.xpToNext` |
| XP per kill | A whole pack of a rung gives 10 x 1.41^rung XP, split between its members (big packs give less per creature); elites x3; a boss gives 8 packs of its zone's strongest species | `AnimalType.place` |
| **Wisdom** (camp, 5 ranks) | +10% XP per rank | `World.applyUpgrades` |
| Spirit Essence | 4 per pack in zone 1, x1.6 per zone; bosses 8 packs; +level reached at each level up | `AnimalType.place`, `World.gainXp` |
| **Fortune** (camp, 5 ranks) | +10% Spirit Essence per rank | `World.applyUpgrades` |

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
| Elites | 10% of wild creatures (x2.5 health, x1.8 damage) |
| Adventure cycles | After beating the Ember Dragon, each new cycle gives enemies **+50%** health and damage (and rewards +25%) |
| Endless waves | Half a rung per wave (power x1.41 per wave); past the strongest species, wild stats keep growing x1.41 per rung |
| Bosses | Tuned by the balance simulator to lose against an army of their zone's strongest species and win against the second strongest's |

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
