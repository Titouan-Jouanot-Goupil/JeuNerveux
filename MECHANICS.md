# JeuNerveux - Strength and health mechanics

Everything that makes the **shaman**, the **army** or the **heroes** stronger, tougher or bigger, with the exact
numbers used by the game (version 3.7.0). The source of each rule is given in `code` (package
`com.example.app.game` unless noted).

## The rule behind everything: the species ladder

Every regular species sits on a **rung** of one ladder (`Progression`, `AnimalType.place`):

- A creature's **power** is **the square root of its health times its damage per second** (since 4.0.0,
  `Progression.power`; it was health x damage before). One **rung** doubles the power: health and damage both
  **x1.59** (2 to the power 2/3).
- **Zones 3-10: x3 from each species to the next since 4.20.55** (the user: « I don't like a lot the x4 or more between species », then « less than x4
  between every species », with armies growing to 30 and Leadership back; `Progression.STEEP_STEP` 3, `ZONE_STEP` all 0), the zone's weakest x3 the zone
  before's strongest too. Before: **x4** (4.20.52, the user, asked how to make the progression like zone 1:
  « x4 a species, packs 1-10 », with an army limit of 12; `Progression.STEEP_STEP`, `stepPower`). **Zones 3, 4, 5: x5.63, x5.30, x5.27**
  (4.20.54, the user: « fine tune up to zone 5 accordingly to the odds in zone 1 and 2 »; `Progression.ZONE_STEP`, found by `BalanceSim steps 3 5`:
  one step a zone so that the army of the species before wins on average as often as at the same places in zones 1-2: 44%, 39%, 40% after the
  tune, 53%, 49%, 54% at x4; one step a species was tried first, but the exploders needed up to x15); their weakest species stays x4 the zone before's strongest. Earlier: x1.25 at the zone's entrance up to x2 for its strongest species (4.16.0). **Zones 1-2: x3 from each species to the next**
  (4.20.36, the user: "i want a x3 ratio between species now"; x2 in 4.20.35; `Progression.EVEN_ZONES`, `EVEN_STEP`), the Fox being
  3 times the Mole; zone 3's weakest species is 3 times the Stag (4 in 4.20.52-4.20.54, twice before). Their elites, mini bosses and bosses follow since 4.20.39
  (see [Zones 1-2](#zones-1-2-who-can-beat-the-elites-mini-bosses-and-bosses)). Each species then puts that power more
  into health or more into damage through its role (a tank, a golem or a slime has a lot of health and little
  damage, an assassin or a bomber the opposite).
- **Entry:** the weakest species of a zone is **4 times as powerful** as the strongest of the zone before in zones 3-10 (the same
  step as inside them, 4.20.52; twice before, `Progression.ENTRY_STEP` no longer used), 3 times in zone 2, and its packs were made much tankier (see [Packs](#packs-1-to-10-creatures)): you
  need the zone boss's copy and the zone's elite and mini boss heroes to get in (see
  [Bosses](#elites-mini-bosses-and-bosses)).

| Zone | Regular species | Rungs | Power of its strongest vs the weakest mouse |
|---|---|---|---|
| 1 Whisper Meadow | 10 | 0 - 14.3 | x2.0e4 |
| 2 Thornwood Forest | 9 | 15.8 - 28.5 | x3.9e8 |
| 3 Mirefen Swamp | 10 | 30.5 - 48.5 | x4.1e14 |
| 4 Sunscorch Dunes | 10 | 50.5 - 68.5 | x4.3e20 |
| 5 Redrock Canyon | 10 | 70.5 - 88.5 | x4.5e26 |
| 6 Howling Peaks | 8 | 90.5 - 104.5 | x2.9e31 |
| 7 Frostveil Tundra | 10 | 106.5 - 124.5 | x3.1e37 |
| 8 Glimmer Grotto | 9 | 126.5 - 142.5 | x8.0e42 |
| 9 Ashen Wastes | 10 | 144.5 - 162.5 | x8.4e48 |
| 10 Dragon's Maw | 7 | 164.5 - 176.5 | x1.4e53 |

Since 4.20.52 (x4 in zones 3-10) the numbers get very large: the Ember Dragon has about 10^39 health. They are shown with
the short names after Dc (decillion, 10^33): Ud, Dd, Td, Qad, Qid, Sxd, Spd, Ocd, Nod, Vg (10^63).

Stats of a species on rung r:

- health = 40 x 1.59^r x role shape x correction (x wild health in the wild, see Packs; since 4.19.0 mini bosses and
  bosses only)
- damage per hit = 5 x 1.59^r x role shape x correction

The **role** (swarm, tank, assassin...) only moves strength between health and damage: every role has the same
power (square root of health times damage per second) on the same rung. The **correction** (`fix_wild`, `fix_tamed` in `creatures.csv`, measured by
`tools.BalanceSim tune`) compensates for behaviors (an exploder dies in its blast, a healer lasts longer...), so
every species really fights like its rung. Wild and tamed creatures had their own correction; since 4.19.0 (the user,
issues #30 and #32) a regular species or an elite fights in the wild **exactly like its army copy** (`fix_tamed`,
`AnimalType.place`), only mini bosses and bosses keep a wild state of their own. Hand tuning goes on top (see
[Hand tuning](#hand-tuning-the-tune-tab)).

**Consequence:** the army's strength comes from *which species* it is made of. To beat a species you need an
army of the species just below it, so you climb the ladder one capture at a time. Nothing else (levels, camp)
makes the army hit harder.

### Packs: 1 to 10 creatures

**Zones 1-2, since 4.20.48** (the user: "the zone 2 is too easy, maybe the pack restriction : 1-6 is not good : adapt it, but 10 is the max", "for
both zone 1 and 2"): the pack grows with the army you have there (4 to 8 creatures in zone 1, 11 to 15 in zone 2). Each size is as likely.

| Species | Pack | The army of the species before wins (1-6 a pack, then now) |
|---|---|---|
| Mouse, Rat, Sparrow, Frog | 1-6 | 26-63%, same |
| Bee Swarm, Rabbit, Squirrel | 1-7 | 25-37%, then 29-34% |
| Hedgehog, Beetle, Mole | 1-8 | 26-53%, then 26-38% |
| Fox, Owl | 3-9 | 100%, then 66% (Owl; the Fox with Rat King copies 100%) |
| Goblin Archer | 3-8 | 100%, then 68% |
| Forest Sprite, Wildcat, Badger | 4-10 | 100%, then 50-55% |
| Boar, Stag | 5-10 | 100%, then 51-65% |
| Forest Spider | 6-10 | 100%, then 79% |

Without heroes (`BalanceSim`); five heroes just unlocked add 1 or 2 creatures to what the army beats. The small packs stay so that you, and the rivals, who
choose what to hunt by its average pack, have something to start on: with 5-10 and more everywhere a rival never left a species. A full zone 2 army
of a species still beats 10 of the same species. Elites, mini bosses, bosses and their escorts do not change.

**Zones 3-10, since 4.20.52** (the user: « x4 a species, packs 1-10 », kept at x3 in 4.20.55): every regular species has packs of **1 to 10**, each size as likely
(5.5 on average), the zone's entrance species too. `BalanceSim tune` keeps them (it only logs how often the army of the species before wins).
Before, as below, 1-6:

**Since 4.20.37** (the user: "make every pack and species to spawn from single to 6 max") a pack of any regular species, in every zone, has
**1 to 6** creatures, each size as likely (3.5 on average; 3-5 in zone 1, 4-8 in zone 2 and 8-10 past it before). An average pack gives the
same experience, essence and gold as before, so each creature gives more where packs were bigger (x2.57 from zone 3 on). Elites stay
one a pack, a boss has 3 escorts and a mini boss 2. The rest of this section is how it was before.

**Since 4.19.0** (the user: "casual species : army = wild = heroe") wild creatures have no extra health: a pack of 8-10
is 8-10 army copies, and the army of the species just below beats a pack of its zone 95% of the time on average in the
simulator (was 55%; zone 1 unchanged, it had none). The rest of this section is how it was until 4.18.2.

A pack holds **at most 10 creatures** (4.16.0, the user). The pack sizes are tuned so that an army of the species
just below wins about half of the time (`tools.BalanceSim tune`): in zone 1 by the number of creatures (3-7 a pack);
past it, where more than 10 would be needed, packs hold **8-10** and their creatures get more **health only**
(`wild_hp` in `creatures.csv`, `AnimalType.wildHp`): their damage stays that of their rung, so each hit on the
shaman lands like a normal creature's and it survives several. Wild health (tunes 4 and 5) rises with the zone: x1.4-x2.2
in zone 2, x2-x3 in zone 3, x3-x8 in zones 4-5, x5-x12 in zones 6-8, x9-x19 in zones 9-10. Each zone's **first**
species is the tankiest (x13 in zone 2 up to x44 in zone 9: its entrance needs the zone boss's copy), and two are
high for their behaviour (Ice Slime x36, Wyvern x73).

Until 4.18.2, **exploders** die in their own blast, so no amount of health lets 8-10 of them beat a big army: an exploder species
takes the wild health of the regular species around it in its zone (the geometric mean of the one before and the
one after, the user's rule). Its packs are easy to beat, but each blast still hits up to 4 creatures.

On screen, each species has a **fixed size** (since 4.0.0, `World.drawScale`): its place in **its own zone**
(where it lives), from x0.8 for the zone's weakest species to x1.2 for its strongest, and it keeps that size in
every other zone (a zone 1 Mole met in zone 3 is still drawn at x1.2). Only the drawing changes, not the hitbox. The **Bestiary** (key B) shows each known species' level,
its health and damage once in your army, and how many you killed and tamed (4.20.41); its strength compared with the zone's weakest species in debug
mode only.

---

## Elites, mini bosses and bosses

Besides its regular species, each zone has special species of its own (`AnimalType.Kind`, column `kind` of
`creatures.csv`), each with its own name and look. Since 4.16.0 (the user's ladder) each kind sits above the one
before it: elites over the zone's strongest regular species (4.20.0, the user: up to it, never above), mini bosses well
over it, the boss on top.

| Kind | Per zone | Where | Army copy (power) | Wild | Taming | Hero after |
|---|---|---|---|---|---|---|
| **Regular** | 7 - 10 | Packs along the zone's road, weakest at the entrance, strongest near the boss (`RoadProgress`) | Its rung | = its army copy (4.19.0, the user; packs of 1 to 10, see [Packs](#packs-1-to-10-creatures)) | 50% (+5% per Taming rank) | 8 kills |
| **Elite** | 3 | **At its elite spot** (4.17.0, the user): one clearing a species **40-60 tiles** off the road (4.18.1, the user: out of sight from the road; was 12-30), past the zone's first quarter, the weakest elite nearest the entrance (`WorldInfo.eliteSpots`, a gold stone gate on both maps once seen or glimpsed, 4.20.25); always there, back **5 minutes** after a kill (`OpenWorldSpawner`), kept home by the bosses' 7-tile leash. Also at random: **at night only**, **1 in 25** (`World.naturalEliteChance`, 4.20.11, the user, #27: none by day; 1 in 12.5 until 4.20.34, the user, #38: "too many night elites"), **one elite a pack**, anywhere in the zone but the first quarter of its road (`AdventureMode.ELITE_MIN_PROGRESS`) | **0.5 to 1 times** the zone's strongest regular species (4.20.0, the user: « strong but not stronger then the best specie »; weakest elite x0.5, strongest x1; 2 to 4 times until 4.19.0); zones 3-10: then tuned, never above x1 | = its army copy (4.19.0, the user, #30; was x3 health, then tuned) | **Always** (4.20.28, the user, #33; was the taming chance) | 3 kills |
| **Mini boss** | 2 (zones 1-9) | At a **side gate** (its first defeat opens the gate for good) or, in a zone with fewer side gates than mini bosses, at a **lair** (a clearing off the road, `WorldInfo.lairs`, an orange skull on both maps until beaten, 4.20.27); back 5 minutes after each defeat (`OpenWorldSpawner`, `AdventureMode.spawnGuard`); also Endless waves | **x10 and x14** the zone's strongest regular species (x2.5 and x3.5 where its strongest elite stood until 4.19.0) | x8 health, then tuned | **Always** | 3 kills |
| **Zone boss** | 1 | Near the gate to the next zone (a red horned skull on both maps, grey once beaten, 4.20.27) | **x3** the zone's strongest mini boss (zone 10: x12 its strongest regular species) | x10 health, then tuned | **Always** | 3 kills |

A special species has **three states** (`AnimalType.hp` / `tamedHp`, `HeroRoster`):

1. **Army copy**: the creature you get when you tame it (always since 4.20.28, elites too; a full army swaps
   out its weakest creature for it). Boss and mini boss copies are drawn at 55% of the
   wild size with a **silver crown**. Every defeat adds one more copy (they stack).
2. **Hero**: after **3 defeats**, it starts with **the copy's stats** (unless tuned by hand, 4.19.0) (x1.3 size, gold crown) and levels
   up with further defeats like every hero: x3 strength at level 10, x9 at level 100 (3 800 defeats in all, a few more each level since 4.20.59; see [Heroes](#heroes)).
3. **Wild**: elites (4.19.0, the user): the copy itself. Mini bosses and bosses: the copy with more health (mini boss
   x8, boss x10, `AnimalType.*_TANK`; elites had x3 until 4.18.2), then health and
   damage tuned (`fix_wild`) so that the fights below are won about as often as the user asked. **Never stronger
   after a defeat.**

**The fights the tuning aims at** (`tools.BalanceSim tune`; until 4.19.0 the user's fixed targets below, since 4.20.0
**the win rates of the user's sandbox**, zones 1-2, see [Hand tuning](#hand-tuning-the-tune-tab)): the shaman at the
level of the zone's end with the Leadership and Vitality 20 minutes of its essence buy (and War Cry and Spirit
Bolt), a full army of the zone's strongest regular species (80% to 100% of its size), and:

| Fight | Heroes deployed (just unlocked) | Target until 4.18.2 |
|---|---|---|
| An elite | none | 1 in 2 (since 4.20.0 the fight measured is a full army of the zone's **weakest** species, the user: « the weak army should lose ») |
| A mini boss, first defeat | the zone's elites | 1 in 3 |
| The zone boss, first defeat | the zone's elites and mini bosses (the strongest 5) | 1 in 5 |
| The next zone's weakest species | the same, plus one boss copy | about 1 in 5; 5% or less without the copy (4.19.0: 100% either way, no extra wild health) |

### Zones 1-2: who can beat the elites, mini bosses and bosses

4.20.39, the user: "The elites should not be beatable by species weaker than rabbit for zone 1", "mini bosses and bosses need at least
a full army of 10 mole to be beaten". Zone 2 gets the same at the same places: elites from the Wildcat up (the 5th strongest
species, like the Rabbit), mini bosses and boss from a full army of Stags (14). `BalanceSim rules` prints the table below, `rules tune`
sets the strengths (4000 fights a point, first defeat, hand tuning left out). How often a full army wins:

| Zone 1, 10 creatures | Bee Swarm | Rabbit | Squirrel | Hedgehog | Beetle | Mole | 8 Moles | 5 Moles | 10 Moles + heroes | 5 Moles + heroes |
|---|---|---|---|---|---|---|---|---|---|---|
| Thornback Hare | 2% | 14% | 73% | 100% | 100% | 100% | 100% | 100% | - | - |
| Hornet Queen | 1% | 8% | 59% | 97% | 100% | 100% | 100% | 100% | - | - |
| Meadow Lynx | 6% | 29% | 87% | 100% | 100% | 100% | 100% | 100% | - | - |
| Old Grey Badger | 0% | 0% | 0% | 0% | 1% | 45% | 23% | 3% | 69% | 21% |
| Hive Mother | 0% | 0% | 0% | 0% | 0% | 41% | 19% | 1% | 66% | 16% |
| Rat King | 0% | 0% | 0% | 0% | 0% | 1% | 0% | 0% | 35% | 14% |

| Zone 2, 14 creatures | Goblin Archer | Wildcat | Badger | Boar | Forest Spider | Stag | 12 Stags | 7 Stags | 14 Stags + heroes | 7 Stags + heroes |
|---|---|---|---|---|---|---|---|---|---|---|
| Thorn Wolf | 2% | 90% | 92% | 100% | 100% | 100% | 100% | 100% | - | - |
| Shadow Owl | 2% | 90% | 90% | 100% | 100% | 100% | 100% | 100% | - | - |
| Bark Golem | 0% | 63% | 87% | 100% | 100% | 100% | 100% | 100% | - | - |
| Elder Stag | 0% | 0% | 0% | 0% | 4% | 44% | 30% | 3% | 62% | 11% |
| Goblin Chief | 0% | 0% | 0% | 0% | 4% | 38% | 26% | 2% | 56% | 10% |
| Alpha Fox | 0% | 0% | 0% | 0% | 0% | 2% | 1% | 0% | 33% | 11% |

- Heroes: the zone's elites at a mini boss, its elites and mini bosses at the boss, each just unlocked. The bosses are tuned with them:
  tuned without, 5 Moles and those heroes beat the Rat King 76% of the time.
- The Meadow Lynx and the Shadow Owl stop at the power of the Mole and of the Stag: an elite is never above its zone's best species.
- Mini boss and boss copies and heroes moved with the wild state (a boss is still x1.9 its copy). Rewards follow the ladder like everywhere.

### Hand tuning (the Tune tab)

Since 4.19.0 (the user: "a complete tool that i can use in game while debugging"), every species can be tuned by
hand on top of the ladder (`game/Tuning.java`, the debug panel's **Tune** tab, F12): ten multipliers, **health and
damage** of its **wild** state, its **army copy** and its **hero** (when unlocked; a hero still levels up with its
kills from there), each on its own (all 1: wild = army copy = hero for regular species and elites), its **attack speed, movement speed, reach
and size** (4.20.44, the user, #39: one each for the three states together), and its **wild pack
size** (new packs). A change applies at once to the creatures of that species in the world, wild, tamed and heroes,
the bots' too (their health ratio kept). They are kept in `tuning.csv` (`id,wild_hp,wild_dmg,army_hp,army_dmg,
hero_hp,hero_dmg,pack,attack_speed,speed,reach,size`, files without the last four read the same; read at start: the user's game folder first, then the one shipped in `src/main/resources`).
`tools.BalanceSim` reports with it; while it tunes (`tune`, `tuneguards`) it leaves out the hand tuning of zones 3-10,
so a tune never undoes it.

**Zones 1-2 are the user's sandbox** (4.20.0, the user: "the zones 1-2 tuning is mine and should not be affected by the
automatic tuning. Then the auto tuning should use the same difficulty slope as the one in zones 1-2"). The tune
never changes zones 1-2 (their `creatures.csv` rows nor their hand tuning) and fights against them as tuned. It
first measures, there, how often each fight is won (`WILD_TRIALS` = 400 fights each), then gives zones 3-10 the
same win rates, at the same place in a zone, zones 1 and 2 averaged (the user's choices "same win rates" and
"their average"):

| Fight in zones 3-10 | Takes the win rate of | Tuned with |
|---|---|---|
| A species against an army of the one before | the species at the same place in zones 1 and 2 (0 = the zone's weakest, 1 = its strongest; straight lines between them), averaged | its pack size (at most 6 since 4.20.37, 10 before, wild = its army copy: where that cannot hold, the zone stays easier; the user: « Leave them easier ») |
| An elite against a full army of the zone's **weakest** species | the elite of the same rank (weakest first) in zones 1 and 2, averaged | its army copy, wild state and hero together (the user: « Move all three together »; the strongest species' army follows), never above the zone's strongest regular species (the user: « strong but not stronger then the best specie »; until 4.20.54); since 4.20.55 (the user: « You can make elites stronger than the best species ») only so strong that a full army of the zone's strongest species still wins 95% (`STRONGEST_BEATS_ELITE`): zones 3-10 0.4 to 7 times their best species  |
| A mini boss, first defeat | the mini boss of the same rank (weaker first) in zones 1 and 2, averaged | its wild state (`fix_wild`) |
| The boss, first defeat | the bosses of zones 1 and 2, averaged | its wild state |
| The next zone's weakest species (one boss copy + heroes) | zone 2's entrance (the only one in the sandbox) | its pack size |

Once (4.20.0, the user: « Tune them back once »), after elites dropped to the best species, the sandbox's mini bosses
and bosses were tuned back to 1 in 3 and 1 in 5 (`BalanceSim sandboxguards`) as the starting point; the rest of the
sandbox is as it was. A target of 0% or 100% is tuned as 1% or 99%. The loop: tune zones 1-2 in the Tune tab, Save, run the tune (debug
panel, Tools: tune; about 40 minutes), restart the game. Its report shows each fight's target next to its result.

**4.20.21** (the user: « Try to fine tune the zones 1 and 2 do that bots do it in less than 2 hours »): zones 1-2's wild mini
bosses x0.6 and bosses x0.56 (the Rat King's and Alpha Fox's army copies x0.56 too, so a boss stays x1.9 its copy), packs of
3-5 in zone 1 and 4-8 in zone 2 (a pack gives the same experience whatever its size, so smaller ones level faster), spawn
weights Mole 1 -> 5, Beetle 2 -> 3, Stag 1 -> 5 (bots walked to Mole grounds with hardly a Mole). First defeats in the
simulator: mini bosses 83-92%, bosses 73-74%. Live, 48 bots: both bosses beaten at a median 102 game minutes, 39 of 48 within
2 hours (4.20.20: none in 240). Zones 3-10 are unchanged: the next tune will aim them at these easier rates; run
`BalanceSim wins 3 10` after it, or bots keep judging their guards at 1 in 3 and 1 in 5. The tunes of 4.20.52 and
4.20.54 left it out: paper bots judged zones 3-10's guards on 4.20.30's rates (Bog Hydra 10% when the tune left it at 24%,
the mini bosses 13-30% instead of 42-48%), and in a paper run of 4.20.55 46 of 48 bots waited in zone 3. Since 4.20.55
`tune` writes the column of zones 3-10 itself when it ends.

**Luck and the simulator** (4.16.0, measured again in 4.18.0). A simulated fight alone is nearly sure: a big army
against a few strong foes flips from won to lost within a few percent of strength, so 1 in 2, 1 in 3 and 1 in 5
would be almost the same strength. Real fights are not. Live bots take special fights, each logged with both sides as
it started (`[LUCK]`), and `tools.BalanceSim luckcal` replays them in the simulator:

- 4.16.0 (787 fights, nearly all elites): real fights looked much easier than the simulator. Half of it was the
  simulator letting only 3 + 3 x size melee creatures hit one foe at once (most of a big army stood idle around a
  lone elite); it now lets twice as many (`BalanceSim.SLOTS_MUL` 2; the Phoenix keeps 1). The rest was drawn as luck:
  foes x e^N(-0.37, 0.28).
- 4.17.0: that was wrong. The 48 live bots of 4.16.0 never left zone 1 in 380 minutes: they lost their army at the
  mini bosses (3 wins in 128 tries at paper odds of 45% or more). Three faults:
  - A fight a bot left after losing its army (its shaman escaped) was logged "left" and not counted, so live fights
    looked easier than they are. The `[LUCK]` log now counts it as a loss (70% of the army it came with lost,
    `BotShaman.LUCK_WIPED`, also when someone else finishes the foe after that) and names the killer of a foe
    someone else finishes (`other:<killer>`); a pack that despawns is "left".
  - The simulator lacked the live boss attacks: melee bosses **slam** (1.3 hits on up to 6 creatures around them
    every 7 s), summoner bosses **call their escort** (2, 3 when enraged, every 9 s, at most 6 alive for 30 s),
    charger bosses **charge again** (every 4 s, a 0.6 blast on 3 more), and ranged bosses do **not** cleave
    (many-headed ones shoot two more foes at 0.7). It now has them, on both sides as live (`BalanceSim`).
  - The bots ran from the fights they chose: in 159 of 173 mini boss fights they took at 45% or more they fell back
    after a few losses, and their slow creatures were caught and killed while they ran (all 3 wins were bots that
    stayed). They now fight a special fight they chose at fair odds out, like a player (`BotShaman.committed`).
- 4.18.0, the luck run with those fixes (1553 live fights from bots taking specials at every strength): real fights
  are won half the time where the simulator's foe is **1.17 times as strong** (natural log +0.16), give or take a
  spread of 0.35 (the luck), elites, mini bosses and bosses alike.

So every simulated fight with an elite, mini boss or boss draws its foes' health and damage x e^N(+0.16, 0.35)
(`BalanceSim.LUCK_SHIFT`, `LUCK`; `-Dsim.luckShift` / `-Dsim.luck` override them). With it a win rate grows
smoothly with strength, and the three targets are different strengths: each about 20% of power above the next. Regular
pack fights have no luck (it was not measured on them). Bots on paper use the same curve
(`BotShaman.odds`: the target at the reference power, spread 0.5 on the log of power).

**Until 4.20.11 every win cost most of the army:** a wild boss or mini boss went for the **weakest creature within 4 tiles**
first (lowest max health), never the shaman while a creature was near. **Since 4.20.12** (the user, #29: "focus the
nearest entity (like other species)") it fights the nearest creature like every species (`BalanceSim` too; the old
rule with `-Dsim.weakestFirst=true`).

Tune 5 (4.18.0, `build/bench/tune5.log`; 160 simulated fights each, so +-6%). **Elites** against a full army of the zone's
strongest species (no heroes). "Copy vs strongest species": the elite's army copy against that species in the
simulator (power); its behaviour moves it off the 2 to 4 it is drawn at (the Meadow Lynx, an assassin, fights like
5.4):

| Zone | Elite | Copy vs strongest species | Wild vs copy | Wild HP | Wild damage | Army of the strongest species (target 50%) |
|---|---|---|---|---|---|---|
| 1 | Thornback Hare | x2.2 | x9.4 | 10.0K | 421 | 46% |
| 1 | Hornet Queen | x2.3 | x9.2 | 8695 | 466 | 52% |
| 1 | Meadow Lynx | x5.4 | x6.3 | 7674 | 719 | 49% |
| 2 | Thorn Wolf | x2.4 | x16.6 | 293K | 12.2K | 51% |
| 2 | Shadow Owl | x3.6 | x12.0 | 259K | 13.9K | 46% |
| 2 | Bark Golem | x3.3 | x6.2 | 506K | 6787 | 49% |
| 3 | Venom Eel | x2.2 | x31.4 | 6.13M | 575K | 48% |
| 3 | Gloom Moth | x3.6 | x11.4 | 6.84M | 366K | 46% |
| 3 | Snapjaw Turtle | x3.4 | x8.1 | 16.7M | 224K | 50% |
| 4 | Mirage Djinn | x2.2 | x32.0 | 345M | 22.6M | 47% |
| 4 | Sun Scarab | x2.3 | x15.4 | 551M | 7.38M | 55% |
| 4 | Dune Stalker | x6.0 | x18.4 | 232M | 21.7M | 55% |
| 5 | Copperback Lizard | x2.9 | x26.3 | 8.13B | 338M | 44% |
| 5 | Thunder Hawk | x4.3 | x20.3 | 7.50B | 402M | 48% |
| 5 | Cliff Ogre | x5.4 | x17.6 | 12.3B | 453M | 51% |
| 6 | Wind Spirit | x2.6 | x24.4 | 113B | 7.45B | 46% |
| 6 | Storm Griffin | x4.4 | x28.2 | 136B | 7.31B | 57% |
| 6 | Rockhide Yak | x3.8 | x15.7 | 269B | 3.60B | 53% |
| 7 | Ice Serpent | x2.8 | x41.0 | 2.16T | 202B | 53% |
| 7 | Aurora Stag | x3.6 | x31.9 | 5.30T | 194B | 56% |
| 7 | Frost Giant | x4.3 | x15.8 | 7.69T | 103B | 50% |
| 8 | Lantern Wisp | x1.7 | x11.4 | 43.4T | 1.35T | 48% |
| 8 | Amethyst Spider | x3.7 | x33.5 | 47.3T | 4.43T | 49% |
| 8 | Cave Basilisk | x5.4 | x20.6 | 107T | 3.95T | 47% |
| 9 | Cinder Wraith | x2.6 | x46.1 | 2.58Qa | 168T | 57% |
| 9 | Ember Lynx | x5.1 | x28.4 | 1.44Qa | 135T | 48% |
| 9 | Slag Brute | x5.4 | x19.9 | 2.87Qa | 105T | 49% |
| 10 | Dragon Priest | x1.7 | x13.8 | 14.1Qa | 440T | 53% |
| 10 | Lava Drake | x4.3 | x28.4 | 21.1Qa | 1.13Qa | 46% |
| 10 | Kobold Warlord | x5.4 | x20.4 | 30.7Qa | 1.13Qa | 47% |

**Mini bosses and bosses**, first defeat with the heroes above, then with 3 army copies of it and its own hero:

| Zone | Mini boss / boss | Level | Army | Heroes | First defeat (target 33% / 20%) | With 3 copies and its hero | Copy vs strongest species | Wild vs copy |
|---|---|---|---|---|---|---|---|---|
| 1 | Old Grey Badger (mini) | 5 | 11 | 3 | 36% | 68% | x3.2 | x6.0 |
| 1 | Hive Mother (mini) | 5 | 11 | 3 | 35% | 97% | x4.4 | x4.6 |
| 1 | Rat King | 5 | 11 | 5 | 19% | 97% | x19.5 | x2.6 |
| 2 | Elder Stag (mini) | 9 | 15 | 3 | 41% | 81% | x5.6 | x4.4 |
| 2 | Goblin Chief (mini) | 9 | 15 | 3 | 44% | 96% | x7.1 | x4.2 |
| 2 | Alpha Fox | 9 | 15 | 5 | 18% | 91% | x23.8 | x2.3 |
| 3 | Mire Ogre (mini) | 13 | 20 | 3 | 38% | 64% | x3.6 | x7.7 |
| 3 | Leech Mother (mini) | 13 | 20 | 3 | 27% | 91% | x5.0 | x6.0 |
| 3 | Bog Hydra | 13 | 20 | 5 | 18% | 94% | x20.9 | x2.8 |
| 4 | Bandit King (mini) | 17 | 24 | 3 | 26% | 87% | x5.1 | x9.4 |
| 4 | Sandstorm Scorpion (mini) | 17 | 24 | 3 | 37% | 79% | x4.5 | x6.3 |
| 4 | Sand Wyrm | 17 | 24 | 5 | 22% | 81% | x23.9 | x3.5 |
| 5 | Goblin Warlord (mini) | 21 | 28 | 3 | 35% | 83% | x6.1 | x9.1 |
| 5 | Stone Ram (mini) | 21 | 28 | 3 | 35% | 84% | x9.6 | x5.4 |
| 5 | Canyon Behemoth | 21 | 28 | 5 | 18% | 82% | x28.7 | x3.8 |
| 6 | Harpy Queen (mini) | 25 | 33 | 3 | 27% | 79% | x8.0 | x8.1 |
| 6 | Avalanche Troll (mini) | 25 | 33 | 3 | 32% | 71% | x6.0 | x8.2 |
| 6 | Wolf Alpha | 25 | 33 | 5 | 16% | 96% | x26.5 | x4.6 |
| 7 | Ice Wyrm (mini) | 29 | 37 | 3 | 35% | 64% | x7.2 | x10.2 |
| 7 | Yeti Chieftain (mini) | 29 | 37 | 3 | 29% | 94% | x9.3 | x8.4 |
| 7 | Frost Mammoth | 29 | 37 | 5 | 19% | 74% | x30.2 | x4.5 |
| 8 | Myconid Elder (mini) | 33 | 42 | 3 | 29% | 86% | x6.2 | x13.3 |
| 8 | Deep Worm (mini) | 33 | 42 | 3 | 31% | 76% | x9.5 | x8.1 |
| 8 | Crystal Queen | 33 | 42 | 5 | 24% | 88% | x17.6 | x6.5 |
| 9 | Hellhound Alpha (mini) | 37 | 46 | 3 | 25% | 61% | x6.7 | x11.7 |
| 9 | Fire Giant (mini) | 37 | 46 | 3 | 30% | 61% | x6.0 | x11.3 |
| 9 | Magma Titan | 37 | 46 | 5 | 23% | 71% | x17.9 | x6.1 |
| 10 | Ember Dragon | 41 | 51 | 3 | 19% | 49% | x9.6 | x17.6 |

The shaman and one boss hero alone, at the expected level (`BalanceSim solo`, 4.20.23): in zones 3-10 they hardly ever
beat a wild mini boss (0-4%) and rarely a boss (0-11%), even with a level 20 hero. In zones 1-2, whose guards were made easier
in 4.20.21, a level 20 hero wins 31-64% against a mini boss and 20-25% against the boss (57-82% and 38-52% in 4.20.21, when
heroes had no highest level); a hero just unlocked, 4-13% and 0-1%. In 4.1.0 a shaman several levels above the zone (level 9
back at the Rat King) with a 3000-kill hero won the long way: the boss kills the hero first, but the hero comes back
30 s later and the boss, which never healed while it fought, fell after about 2 minutes. Not re-checked since the
4.16.0 ladder made bosses stronger.

**Since 4.20.29** elites, mini bosses and bosses heal 1% of their health a second while they fight (the user, #34), so a slow win is
harder. First defeat, same setup (`BalanceSim`, 4.20.28 then 4.20.29): zones 1-2 mini bosses 84-88% then 74-82%, bosses 70-83% then
60-65%; zones 3-9 mini bosses 26-43% then 11-30%, bosses 13-25% then 3-14%; the Ember Dragon 23% then 12%. A level 20 hero alone in
zones 1-2: mini bosses 31-64% then 26-59%, bosses 20-25% then 12-14%. A full army of the zone's strongest species still always beats an
elite; one of its weakest species wins less against the toughest (Bark Golem 86% then 54%, Snapjaw Turtle 89% then 66%).

**Zone entrance**: the boss fight's setup against a pack of the next zone's weakest species:

| Zone | Next zone's weakest | Pack | One boss copy + heroes (target 20%) | Heroes, no copy (at most 5%) | Army alone |
|---|---|---|---|---|---|
| 1 | Fox | 8-10 | 13% | 0% | 0% |
| 2 | Leech | 8-10 | 23% | 0% | 0% |
| 3 | Fire Ant Swarm | 8-10 | 21% | 0% | 0% |
| 4 | Coyote | 8-10 | 21% | 0% | 0% |
| 5 | Wolf | 8-10 | 19% | 0% | 0% |
| 6 | Snow Owl | 8-10 | 15% | 0% | 0% |
| 7 | Spore Shooter | 8-10 | 26% | 0% | 0% |
| 8 | Fire Imp | 8-10 | 23% | 0% | 0% |
| 9 | Dragon Whelp | 8-10 | 24% | 0% | 0% |

**Respawn**: a defeated boss or mini boss comes back **5 minutes** of run time later
(`OpenWorldSpawner.BOSS_RESPAWN`), and 5 minutes into every new run once beaten. Only the **first** defeat of a
boss opens the zone's gates, moves the waystone and shows the banner; a side gate's mini boss opens its gate for good,
whoever beats it, you or a rival shaman (kept in the save: 4.20.40, #41; a rival's closed again at your death before); a
lair opens nothing. The timers are kept when the run is saved. **Calling one back** (4.20.42, the user, #42: "When we stay in the structure of a
boss, it appears after 10 seconds (show the timer)"; mini bosses too, the user's choice): stay **10 s** inside its ring of stones (6.5 tiles for a
boss, 4 for a mini boss) while it is beaten and it appears at once (`game/BossCall.java`); a bar shows the seconds at the top, a circle closes on the
ground. Leaving the ring starts again from 10. Not for elites, and rival shamans do not do it.

**Ember Dragon**: its first defeat **wins the cycle** (+300 essence, "Victory!" banner) but the run goes on. When
that run ends (death, abandon, or "End run" in the pause menu) the next cycle starts: enemies +50% health and
damage per cycle, rewards +25%, bosses and waystone reset. The rivals start again too (the user, 2026-12-22): the same names and
personalities, at the start or a new first zone, with no level, army, gear, heroes or bosses beaten.

**Ashborn Phoenix (legend, 3.8.0)**: belongs to no zone list, rung or spawn pool. It flies between the islets of
the sea (reached with Wind Feathers) and is fought on the islet where it perches. Health x1.3 and damage x1.2 of
the Ember Dragon in 3.8.0, **softened in 3.8.1 to x0.75 of both** (health x0.98, damage x0.9 of the dragon:
wild power x0.89 since 4.0.0, the square root of health times damage), plus fire breath, a flame nova (the 4 nearest enemies, half its damage and a
burn, every 8 s) and **one rebirth per fight** at half health (x1.09 the dragon's power counting it). Twice the
dragon's XP, essence and gold; its army copy always joins and its hero comes after 3 defeats. It comes back 5
minutes after its death on another islet, **never stronger**. `tools.BalanceSim phoenix`: the army that beats the
dragon 91% of the time (4.0.0) wins 0% (target: at most 35%), and so does that army with the dragon's 3 copies and hero;
with War Paint and Bark Hide 5 on top it won 100% (both left the shop in 4.20.62). A late army with the copies, the hero and 5 zone 10 heroes but
no gear still loses.

---

## Shaman

Base (`AdventureMode.SHAMAN_HP`, `SHAMAN_DMG`, `World.spawnPlayer`): **100 health, 12 damage per hit** every
0.6 s, reach 1 tile, speed 215.

### Health

| Source | Effect | Where |
|---|---|---|
| **Level** | Health follows the damage of the creatures of the level **before** yours (4.1.0; levels 1 and 2 share 100 hp): x1.59 per rung, about **x3.2 per level** (a zone spans 4 levels and 5 to 7 rungs: x2.2 to x2.9; zones 1-2 since 4.20.36, 14 to 16 rungs: x6.2 and x4.9). Level 5 = x243 (24 300 hp), level 8 = x35 800 (3.58M hp). The species of your level need 2 to 19 hits to kill you (mostly 3 to 8), the species one level above 1 to 5 (table below) | `Progression.shamanHpMul`, `World.refreshPlayerStats` |
| **Vitality** (camp, 25 ranks, x1.5 essence per rank) | **+12% health per rank** (rank 25 = x4; 20 minutes of a zone's essence buy rank 5 in zone 1, 15 in zone 10) | `World.applyUpgrades` |
| Level up | Fully heals the shaman | `World.gainXp` |

Levels match the species: every species has a **level** (the bestiary's Lv column, `AnimalType.level`), the
shaman level at which it is the expected foe (`Progression.levelAtRung`: a zone spans 4 levels, so 2 or 3 species
share a level; bosses from their power). Hits one creature needs to kill a shaman of that level (no Vitality,
`tools.BalanceSim`): the species of his level take many hits, the next level's few, and they come in packs.

| Level | Shaman HP | Species of that level | Hits they need | Species one level above | Hits they need |
|---|---|---|---|---|---|
| 1 | 100 | Mouse - Frog | 19 to 11 | Bee Swarm - Squirrel | 9 to 3 |
| 2 | 100 | Bee Swarm - Squirrel | 9 to 3 | Hedgehog - Beetle | 4 to 3 |
| 3 | 229 | Hedgehog - Beetle | 9 to 6 | Mole | 2 to 2 |
| 4 | 523 | Mole | 6 to 6 | Fox - Goblin Archer | 4 to 1 |
| 5 | 1195 | Fox - Goblin Archer | 9 to 3 | Wildcat - Badger | 4 to 3 |
| 6 | 2731 | Wildcat - Badger | 8 to 6 | Boar - Forest Spider | 4 to 2 |
| 7 | 5766 | Boar - Forest Spider | 8 to 5 | Stag | 3 to 3 |
| 8 | 12.1K | Stag | 7 to 7 | Leech - Heron | 5 to 2 |
| 12 | 283K | Crocodile | 6 to 6 | Fire Ant Swarm - Sand Bandit | 4 to 1 |
| 16 | 7.74M | Sandworm | 6 to 6 | Coyote - Hawk | 4 to 2 |
| 20 | 211M | Rock Golem | 9 to 9 | Wolf - Mountain Dog | 4 to 2 |
| 24 | 4.20B | Troll | 12 to 12 | Snow Owl - Ice Wisp | 5 to 2 |
| 28 | 83.5B | Mammoth | 9 to 9 | Spore Shooter - Glow Slime | 3 to 2 |
| 32 | 1.94T | Crystal Golem | 10 to 10 | Fire Imp - Fire Beetle | 3 to 1 |
| 36 | 45.3T | Magma Golem | 9 to 9 | Dragon Whelp - Kobold Bomber | 3 to 1 |
| 40 | 768T | Obsidian Knight | 14 to 14 | - | - |

### Healing

| Source | Effect | Where |
|---|---|---|
| Out of combat | After 7 s without fighting, **1.5% of max health per second** (the shaman). **Every wild creature always heals 1% a second** (4.20.30, the user, #35), **elites, mini bosses and bosses 10% while not in combat** (no target and 2 s without a hit, 4.20.29, the user, #34; see "Roaming packs") | `World.REGEN_DELAY`, `REGEN_RATE`, `FIGHT_REGEN`, `CALM_REGEN` |
| **Potions** | Dropped by 3.5% of wild kills (+2% per **Herbalism** rank, 5 ranks), 3 by bosses: heal **25%** of the shaman's max health (the army is not healed). Last 30 s on the ground | `Pickup`, `World.POTION_CHANCE` |
| **Rally** (ability 1, 30 s cooldown) | Heals the shaman **15%** | `Abilities.RALLY_SELF_HEAL` |
| Tamed healers | Heal the most wounded ally in range, the shaman included | `Behaviors` (healer) |

### Damage

The shaman's **damage never grows with levels**: 12 per hit at every level. He is a leader, not a fighter. Only his staff
raises it (4.20.62, see Gear): from the zone before's strongest tamed creature's hit to the staff zone's at level 20. The debug panel (Cheats tab) can multiply it for tests (`DebugFlags.shamanAttack`, 4.20.20).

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

Since 4.20.55 (the user: « the ability for the shaman to have at most 30 entities in its army when it reach zone 10 (linear progression for army count) »,
then « Reintroduce leadership (still 30 max and +2.6 average per zone) »; `World.armyCap`, `armyLimit`, heroes not counted):

- **below level 9**: **3 + level + Leadership rank / 2** (rounded down), at most **12** (`EARLY_ARMY`; 4.20.51, the user chose "Leadership at half" so
  that zone 2 plays like zone 1);
- **from level 9** (`LEADERSHIP_LEVEL`, zone 3's entrance): **12 + one a Leadership rank past the 2nd**, at most a **limit rising with the level**
  from 12 at level 9 to **30 at level 37** (`FULL_ARMY_LEVEL`, zone 10's entrance; `MAX_ARMY`), 9/14 of a creature a level, rounded.

| Zone entrance | 3 | 4 | 5 | 6 | 7 | 8 | 9 | 10 |
|---|---|---|---|---|---|---|---|---|
| Level | 9 | 13 | 17 | 21 | 25 | 29 | 33 | 37 |
| Limit | 12 | 15 | 17 | 20 | 22 | 25 | 27 | 30 |
| Leadership ranks to reach it | 2 | 5 | 7 | 10 | 12 | 15 | 17 | 20 |
| Ranks 20 minutes of the zone before buy (camp model) | 4 | 5 | 7 | 10 | 12 | 15 | 19 | 20 |

So the expected army is the limit at every entrance: +2.6 a zone on average. The rivals follow the same rules and stop buying
Leadership once at their limit. A save with more creatures keeps its strongest. Before: at most 12 (4.20.52, the user chose « Army limit 12 »
with x4 a species in zones 3-10; 20 in 4.20.47, the user: "the max number of species in our army should be 20"; 60 before).

On paper (`BalanceSim`, 60 then 20): nothing changes in zones 1-3; past them the same full army meets the same guards with fewer creatures.
First defeats fall from 17-27% to 4-25% in zones 4-6 for mini bosses, from 14-30% to 0-3% in zones 7-9, from 3-9% to 1-7% for bosses (Ember Dragon
13% to 1%). With 3 copies and the hero: bosses 37-72% (49-74% before), the Ember Dragon 3% (24%). Zones 3-10 are not tuned for it yet.

| Source | Effect |
|---|---|
| **Level** | +1 creature per level below level 9; from level 9 it raises the limit (12 to 30 at level 37) |
| **Leadership** (camp, 20 ranks since 4.20.55) | +1 creature every 2 ranks below level 9 (4.20.51); from level 9, +1 a rank past the 2nd, up to the level's limit (20 minutes of a zone's essence buy rank 3 in zone 1, 20 from zone 9) |

### Strength: the species you tame

A tamed creature has the **tamed stats of its species** (same rung, its own correction). Levels never change it
(`World.minionHpMul` and `minionDmgMul` are 1 without gear). So the army gets stronger by taming stronger species,
and by the merchants' gear (see Gear below):

| Mechanic | Effect | Where |
|---|---|---|
| **Taming** | A wild creature killed by your team joins you with a **50% chance** (+5% per **Taming** rank, 10 ranks, up to 100%). Elites (4.20.28, the user, #33: « elites should always be tamed like boss and mini bosses »), mini bosses and bosses: **always** (their army copy), rival bots' too | `World.tryCapture`, `CAPTURE_CHANCE` |
| **Full army** | A new creature replaces your **weakest** one (power = square root of health times damage / attack interval) only if it is stronger; otherwise it is not taken. An elite, mini boss or boss always takes its place (`AnimalType.alwaysTamed`) | `World.tryCapture`, `Army.power` |
| **Boss copies** | Each boss defeat adds a copy that fights like a species 1.5 rungs above the zone's strongest (mini bosses 1 rung), even into a full army | `World.tryCapture`, `fix_tamed` |
| **Splitters** | Their small copies keep their reduced share (35% health, 60% damage) when tamed | `Behaviors.SPLIT_*` |
| **Companions** (camp, 5 ranks) | +1 creature at the start of a run per rank: from the meadow the strongest zone 1 species of the shaman's level (4.20.56, #19, the user chose « Match your level »: `levelAtRung` at or below its level, the mouse at 1, the rabbit at 3, the hedgehog at 4, the mole from 5; the mouse before), at a waystone the strongest species of the zone before; rivals the same | `Progression.startCompanion`, `World.companionType` |
| **Waystone start** | A run started at a zone's entrance begins with **the Companions only**, the strongest species of the zone before (4.20.57, the user, #20 « don't make shaman start with full army when zone > 1 »; a full army of them from 4.13.1 to 4.20.55): walk back to the zone before to farm a full army | `AdventureMode` |
| **Endless start** | 3 creatures of the weakest species, then calm packs of the two weakest species to tame | `EndlessMode` |

### Temporary boosts

| Source | Effect | Where |
|---|---|---|
| **War Cry** (ability 2, 40 s cooldown, camp unlock 150 essence) | Army and heroes: **+50% damage and +20% speed for 6 s** (not the shaman) | `Abilities.WAR_CRY_*` |

### Healing

The army does **not** regenerate out of combat and potions do not heal it. **Camp huts heal** (4.20.7, the user, #11):
a shaman within **4 tiles** (4.20.33, the user, #37: as far as the hut's prompt shows; 2 before) of a camp hut (the start or an opened waystone) heals its whole party, itself, its army
and its heroes, by **10% of max health a second**, in a fight or not; rival shamans too (`World.HUT_HEAL_*`, `[HUT]` log).

| Source | Effect | Where |
|---|---|---|
| **Rally** (ability 1, 30 s cooldown) | Heals every creature and hero **25%** of its max health | `Abilities.RALLY_ARMY_HEAL` |
| Tamed healers | Heal the most wounded ally in range every 2.4 s: 5% of its max health + 0.5 x the healer's damage, at most 12% | `Behaviors.HEAL_*` |

---

## Heroes

A hero is a permanent copy of a species that levels up with the kills of its species (`HeroRoster`).

| Rule | Value |
|---|---|
| Unlock | Kill **8** creatures of a regular species, **3** of an elite, mini boss or boss (any run, kept in the save). Each species counts its own kills |
| Base stats | **The species' tamed stats** when unlocked (since 3.4.1), x1.3 size, x1.1 speed, gold crown, outside the army cap |
| Hero level | **0 to 100** (4.20.43, the user, #40: "now i want 100 levels to reach x9 power, have to kill 10 000 species to reach level 100"; 0 to 20 before). Level 0 when unlocked; strength (power: health times damage to the power 1.5, `Progression.powerOfStatMul`) grows quickly at first, **x3.0 at level 10** (475 kills, the level 500 kills give) and **x9 at level 100**, the last: 1 + 8 x ln(1 + level / 15) / ln(1 + 100 / 15) (4.20.60, the user: "it should be faster to reach x3 power for a heroe, like only 500 kills needed, still 10 000 to reach x9 power"; +8% every level from 4.20.43 to 4.20.59). x1.25 at level 1, x2.1 at 5, x3.0 at 10 (health and damage x2.08 each), x4.3 at 20, x4.9 at 25, x6.8 at 50, x8.0 at 75, x9 at 100 (x4.33 each) (`HeroRoster.strength`, `STRENGTH_SCALE`, `growth`). Where each species is x3 the one before (zones 1-2), a level 10 hero is worth the next species and a level 100 one the species after it |
| Kills per level | **A few more each level, like a logarithm**, still **10 000** for level 100 (4.20.59, the user: "i want the hero leveling up to be a little quicker at the start : - still 10 000 kill for max level - the amount required per level should increase like a logarithme"): level n takes 10 000 x ln(1 + n) / (ln 2 + ln 3 + ... + ln 101) kills, about 27.15 x ln(1 + n), counted from the first kill of the species. Level 1 at **19** kills, 2 at 49, 5 at 179, 10 at **475**, 20 at 1 232, 50 at **4 138**, 75 at 6 956, 100 at **10 000**; a level costs 19 kills at first, 65 at level 10, 107 at 50, 125 at 100. Elites, mini bosses and bosses: the same curve to **3 800** (level 1 at 7, 10 at 181, 50 at 1 572). `HeroRoster.MAX_KILLS`, `SPECIAL_MAX_KILLS`, table in `levelKills`. Before: 100 every level (4.20.46 to 4.20.58), 38 for elites and bosses; old saves keep their kills, so their heroes gain levels at once |
| Deployed at once | **5** at most (key H to deploy or recall) |
| Where | Adventure: deployed and recalled only within **4 tiles of a camp hut** (the start and every opened waystone, `CampHut.REACH_TILES`); a hero unlocked away from a hut waits until you reach one, even with no hero deployed (3.9.1). Endless: anywhere, and a new hero joins at once |
| Death | Comes back after **30 s** |
| HUD | Each deployed hero has a row under the main panel: its health bar (no numbers on any health bar since 4.20.41, the user, #43, but with the debug mode's F10), or the seconds before it comes back (`Hud.drawHeroes`) |
| Shaman's level | Does not count (only the hero's own level changes it) |
| Where to see it | The hero panel shows its level, its strength ("Lv 50  x5.0") and the kills for the next level; a deployed hero that levels up shows its new level above it |
| Rival shamans | The same rule for their heroes; a new level counts at once (4.20.22; until then at its next deploy or return) |
| Boosts | War Cry, Rally and tamed healers apply to heroes too |

Total kills of its species for each hero level:

| Hero level | 0 (unlock) | 5 | 10 | 15 | 20 | 25 | 30 | 40 | 50 | 60 | 70 | 80 | 90 | 100 |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| Strength (power) | x1 | x1.4 | x1.8 | x2.2 | x2.6 | x3 | x3.4 | x4.2 | x5 | x5.8 | x6.6 | x7.4 | x8.2 | x9 |
| Health and damage, each | x1 | x1.25 | x1.48 | x1.69 | x1.89 | x2.08 | x2.26 | x2.60 | x2.92 | x3.23 | x3.52 | x3.80 | x4.07 | x4.33 |
| Regular species | 8 | 500 | 1000 | 1500 | 2000 | 2500 | 3000 | 4000 | 5000 | 6000 | 7000 | 8000 | 9000 | 10 000 |
| Elite, mini boss, boss | 3 | 190 | 380 | 570 | 760 | 950 | 1140 | 1520 | 1900 | 2280 | 2660 | 3040 | 3420 | 3800 |

Pace: after 150 game minutes a rival shaman has killed a median 78 creatures of each species it hunts (level 0) and 830 of
the one it hunts most (level 8, x1.6).

From 4.20.38 to 4.20.42 there were 20 levels of +40% strength, x9 at level 20 after 694 kills (261 for elites and bosses): then 100 levels with 7%
more kills each until 4.20.45: the same kills now make a weaker hero (75 kills: x5, then x3.5, now x1; 830 kills: x9, then x6.2, now x1.6). Heroes of older saves keep their kills and get their new level from them.

Until 4.20.21 heroes had no levels and no limit (power x2.5 after 100 boss defeats, x4.7 after 3000). From 4.0.0 to 4.20.21
the player's own heroes were also stronger than the panel said: both their health and their damage were multiplied by the
power shown, so "x1.66" was really x2.15. Rival shamans' heroes had the right numbers; up to level 20 the levels of 4.20.23 to 4.20.37
followed their old growth within 5%. In 4.20.22 a level gave +5% power instead (health and damage x1.59 each at level 20).

The shaman and a lone hero against its wild boss: see [Bosses](#elites-mini-bosses-and-bosses).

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

Bought with **gold** from the four merchant flocks (`Item`, `ShopPanel`; the Ash Ravens since 4.20.62). Gear ranks are permanent and apply at
once (`World.applyGear` rescales the shaman, the army and the heroes, keeping their health ratio). Gear is a pure
bonus: **no creature, boss or mini boss is made stronger for it**, and the balance tables above do not count it.

| Gear | Effect per rank | Ranks | Where |
|---|---|---|---|
| ~~War Paint~~ (until 4.20.61) | Army and heroes +8% damage | 5 (x1.40) | gold paid back once (`Item.oldGearRefund`) |
| ~~Bark Hide~~ (until 4.20.61) | Army and heroes +8% health | 5 (x1.40) | gold paid back once |
| ~~Shaman's Mantle~~ (until 4.20.61) | Shaman +10% health | 3 (x1.30) | gold paid back once |
| **Swift Sandals** | Shaman, army and heroes **+6% speed** | 3 (x1.18) | `World.partySpeedMul` |
| **Spirit Lantern** | Night light around the shaman twice as wide | 1 | `World.lanternMul` |
| **Wind Feathers** | The shaman, the army and the heroes fly over water; over the open sea the mistral (2.6 tiles a second, gusts x0.6 to x1.4) carries them | 1 | `World.partyFlight`, `game/Mistral` |

**Armor and staff** (4.20.62, `game/Equipment`; the user: "armor for the shaman -> give more health", "staff -> give
more strength to the shaman", "armor give a percentage of health improvement to the army too", "staff give a
percentage of strength improvement to the army too", "these new equipements have 20 levels max", "one new armor per
zone and one new staff per zone, everytime sold by birds"). One of each is worn; a flock sells the pieces of the zone it
roosts in; a later zone's piece replaces the worn one at level 0; levels 1-20 at a camp hut.
With b = 10% x (zone - 1) + 2% + 0.4% x level (zone 1-10, level 0-20: 2% to 100%):

| Piece | Effect | Where |
|---|---|---|
| **Armor** | Army and heroes **+b health**, the shaman **+2b** (with levels and Vitality) | `World.minionHpMul`, `World.refreshPlayerStats` |
| **Staff** | Army and heroes **+b damage**; the shaman hits 12 + low + (high - low) x (level + 1) / 21, low the zone before's strongest tamed creature's damage (0 for zone 1), high the staff zone's: like one of them at level 20 | `World.minionDmgMul`, `Equipment.shamanDamage` |

Prices: a piece 30 minutes of its zone's gold (`Item.goldPerMinute`), level n (90 x 0.08 / (1.08^20 - 1)) x 1.08^(n-1)
minutes, 90 minutes for the 20 (`tools.BalanceSim gold`). A pure bonus, like the gear: nothing is tuned for it (the
user chose "No, a pure bonus"). Rivals buy them like the player (`BotShaman.shopFlock`, `buyPieces`, `buyLevels`): a
piece when a flock roosts in their zone and they have its gold (live: they walk there, giving up after 5 minutes),
levels at their camp, the cheaper piece first, keeping the gold of their zone's pieces not bought yet. Their
power (`power`, `side`, `simOdds`) counts them; the reference power of their odds does not.

| Consumable | Effect | Where |
|---|---|---|
| **Healing Draught** (key 4) | Shaman +60% of max health, army and heroes +30% | `World.useItem` |
| **Taming Bell** (key 5) | The next 3 creatures defeated join for sure (elites and bosses always do and use no charge; a full army still keeps its strongest) | `World.tryCapture` |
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
| Elites | Adventure: **at night only** (4.20.11, the user, #27: "natural spawn of élites at night and they always spawn at their zone too, even when day"), 1 pack in 25 is an elite species of the zone (one elite, past the first quarter of the zone; 1 in 12.5 until 4.20.34, the user, #38), none by day: a shaman who walks and fights meets about 3 a night (6 before); rivals on paper meet them at the same rate, averaged over the day; Endless keeps 1 in 25, twice at night; and one always stands at each of the zone's 3 elite spots (4.17.0, back 5 minutes after a kill) |
| Night | A day lasts 24 minutes of play (`World.DAY_SECONDS`). Adventure: the clock is the save's calendar, so it goes on across runs and deaths (4.14.0, was 8:00 every run); other modes: 8:00 when a run starts. From 19:30 to 6:30 the screen darkens outside a light around the shaman and elite packs are twice as common |
| Roaming packs | Every pack but a boss's walks around on its own (`World.roamPack`) and, once angry, chases with no leash, into other zones too. **It forgets a shaman's side once all of it is more than 2 tiles out of the reach of every member** (4.20.26, the user, #28: « they should forget you sooner : 2 tiles away is fine »; 12 tiles before; `World.forgetShaman`, `FORGET_TILES`, checked over 0.6 s); before its first contact (it noticed someone at 5 tiles, or was hit from afar) it gives up beyond 7 tiles. It then ignores every shaman's side until attacked or within 2 tiles of one, aggressive species too. The elites of the elite spots follow the same rule; bosses, mini bosses and their escorts keep their leash, Endless waves hunt. Another species is chased up to 12 tiles away, then looked for 4 s. Strong species can follow you into a weaker zone, and the other way round. Packs never walk into the 12 tiles around the start and the run's waystone (`AdventureMode.SAFE_TILES`). Bosses, mini bosses and their escort keep a 7-tile leash (`AdventureMode.BOSS_LEASH_TILES`) and go home when dragged past it. Wild elites, mini bosses and bosses heal **1% of their health a second, always, and 10% a second while not in combat** (no target, and **2 s** without hitting or being hit), on the way home and at their spot (`World.FIGHT_REGEN`, `CALM_REGEN`, `CALM_SECONDS`; 4.20.29, the user, #34: « they should always regenerate 1% of their pv every seconds », « while not in combat they should regenerate 10% of their pv every seconds (so 9% more) »; 1.5% out of combat only, bosses and mini bosses, in 4.20.19); every other wild creature heals 1% a second, fighting or not (4.20.30, the user, #35) |
| Too strong to care | 4.20.30, the user, #35: « if the max damage/s of an shaman's army + shaman damage/s OR pack is lower than the base regeneration of an entity, this entity ignore them completely : don't attack, don't even notice them », « any pack too weak and any army too weak when we add up their damages ». A wild creature ignores a side or a pack whose members' damage a second, added up, is less than **1% of its own max health** (what it heals in a second): the Rat King (21.7K health) ignores a side under 217 a second. It does not notice them, attack them nor react to their hits, and drops them when they get that weak during a fight. Counted: damage / attack interval of every creature, hero and the shaman, War Cry while it lasts, the poison of venomous ones, and the Spirit Bolt over its 16 s once bought. The weaker species of two stops too. Your own army still attacks what stands near you; rival bots' armies do not. Endless waves and hungry packs hunt whoever is there (`World.ignores`, `countSideDamage`) |
| Hunger | 4.20.31, the user: « species have hunger level and a really angry specie will attack anyway », Adventure. **12 min** after its last kill (`World.HUNGER_SECONDS`, `-Djn.hunger=<s>` in tests) a wild pack of any kind is hungry. It ignores nobody, notices shamans within 5 tiles like an aggressive species, and goes after the nearest weaker pack of another species within **16 tiles** that it can walk straight to (`hunt`, `pickPrey`), outside the safe areas; it looks every 8 s and gives up a prey after 40 s. One kill of anything feeds the whole pack, **3** for a boss or a mini boss (`GUARD_MEALS`). New packs start between just fed and nearly hungry. Bosses, mini bosses and spot elites **leave their spot** for prey under **70%** of their strength (`GUARD_CAUTION`), at most **22 tiles** away (`HUNT_AWAY_TILES`), then walk home; meanwhile they have no 7-tile leash and forget a shaman's side like any pack. One killed by another species is back at its spot after 5 minutes, no reward for anyone |
| Who they attack | A wild creature goes for the nearest member of your party it can see (shaman, army or hero). Once fighting, it switches to another one that is clearly closer (within 75% of the distance, `World.wildBehaviour`), so the shaman is no longer chased through his army after being hit first. Bosses and mini bosses too since 4.20.12 (the user, #29; the weakest creature within 4 tiles before) |
| Species fights | In Adventure, an aggressive creature attacks another species' roaming pack within **5 tiles** (`World.RIVAL_TILES`), its whole pack joins in (8 tiles once angry; passive species only fight back), and a pack only angry at another species does not look for you farther than usual. A strong species dragged into a weaker zone cleared it until 4.20.29, now it ignores packs too weak for it unless it is hungry; creatures killed by another species give no XP, essence or taming. Bosses, mini bosses, their escorts and Endless waves stay out of it (`World.isRival`) |
| Packs around you | **18 packs** (225 creatures at most) in a 24-42 tile ring around the shaman, refilled as they die or fall behind (`OpenWorldSpawner.TARGET_PACKS`): you meet packs 1.5x as often as in 3.5.0 (12 packs) |
| Bosses | Tuned by the balance simulator: a full army of the zone's strongest species (no heroes) with the Leadership and Vitality 20 minutes of the zone's essence buy wins the first defeat about a quarter of the time (13-47%; mini bosses 16-53%); at least 5.6 times the power of that species (mini bosses 3.8) and 10 times its own army copy (mini bosses 6, the Rat King 8), never beaten by the shaman and the boss hero alone, never stronger after a defeat. They go for the weakest creature within 4 tiles first, so a win kills most of the zone's strongest species in the army |
| Adventure cycles | After beating the Ember Dragon, each new cycle gives enemies **+50%** health and damage (and rewards +25%) |
| Endless waves | Half a rung per wave (power x1.41 per wave); past the strongest species, wild stats keep growing x1.59 per rung (power x2). A boss every 10 waves, a mini boss on the other multiples of 5 |

## Camp upgrades at a glance

Bought in the Shaman Camp between runs, or at a camp hut during a run (U, 4.20.13, the user, #12): there this run's
essence is spent first, then the camp's, and the rank applies at once (Companions from the next run).

| Upgrade | Per rank | Max | First rank (essence) | Each rank costs | Affects |
|---|---|---|---|---|---|
| Vitality | +12% health | 25 | 20 | x1.5 | Shaman health |
| Leadership | +1 army every 2 ranks; from level 9, +1 a rank past the 2nd (12 to 30 by level) | 20 | 20 | **x3** to rank 3 (180), then 180 and x1.122 (1135 at rank 20, 9226 in all) | Army size |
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
| 2 | 512 | 6 | 4 | 2 | 4 | 3 | 3 | 3 | 4 |
| 3 | 819 | 7 | 5 | 3 | 4 | 4 | 3 | 4 | 5 |
| 4 | 1311 | 8 | 7 | 3 | 5 | 4 | 4 | 5 | 6 |
| 5 | 2097 | 9 | 10 | 4 | 5 | 5 | 4 | 5 | 6 |
| 6 | 3355 | 10 | 12 | 4 | 5 | 5 | 5 | 5 | 7 |
| 7 | 5369 | 12 | 15 | 5 | 5 | 5 | 5 | 5 | 8 |
| 8 | 8590 | 13 | 19 | 5 | 5 | 5 | 5 | 5 | 9 |
| 9 | 13744 | 14 | 20 | 5 | 5 | 5 | 5 | 5 | 10 |
| 10 | 21990 | 15 | 20 | 5 | 5 | 5 | 5 | 5 | 10 |

Saves from before 4.1.0 get every rank refunded at the old prices and reset to 0 (save balance 6). Saves of 4.1.0 to 4.20.54 keep their Leadership ranks and get back what they paid above the 4.20.55 prices (save balance 11; 1778 essence for 5 ranks). Endless runs use no camp upgrades (War
Cry and Spirit Bolt are unlocked there from the start).

## Bot shamans (Adventure, 4.3.0)

Up to five rival shamans per save (0 to 5, one per personality, chosen with the save; 3 in older saves) play by the player's rules (`game/bots/BotShaman`):

| Rule | Value |
|---|---|
| Start | Zone 1 where the mice live (first fifth of the road, 15-45 tiles from the camp), level 1; or (not a Traitor, 1 chance in 2) zones 2 to N geared (N chosen at new game, 1 to 9, default 5: `bots.maxStartZone`, 4.10.0): entry level, the ranks of 20 minutes of the zone before, a hero per earlier zone (up to 5), a full army of the zone's weakest species. 4.16.0 (the new ladder): the heroes of the zone before's elites, mini bosses and boss too, and a full army of the zone before's strongest species with as many of its boss's copies as it takes to farm the zone's entrance (at most 8) |
| Health, army size, xp | The player's formulas (`Progression`), with its own camp ranks |
| Empty lair, live (4.20.63) | The user: « bosses and mini bosses already spawns after 10 seconds; elites no. Elites must me found at their altar or during night ». A live rival at the lair of its boss or a mini boss, or at an elite's altar, with no guard there: back in over 15 s (beaten by someone else), it leaves and comes back then; else it waits (the guard appears beside a live shaman), and after 60 s with nothing it comes back 120 s later (`BotBrain.lairCheck`). Never a fight on paper while live (it was after 20 s until 4.20.62), nor in a game's first second (it waits for its unit; until 4.20.62 it played that second on paper). Elites roaming at night are fought where met, at fair odds |
| Armor and staff (4.20.62) | Bought with its gold like the player: a piece from a flock roosting in its zone (live it walks there, giving up after 5 minutes; on paper at once), levels at its camp (the cheaper piece first) while it keeps the gold of its zone's pieces not bought yet; a camp visit counts levels to buy as ranks to buy |
| Camp purchases | Weights Leadership 3, Companions 3 (4.20.61, the user: "it is a really good upgrade now", chose "Buy it first"; 0.8 before: rank 1 now after 190 essence, 1 550 before), Vitality 2, Taming 1.5, Wisdom 1.2, Spirit Bolt 1.1, Fortune 1, Swiftness 0.8, Herbalism 0.6, War Cry 4 (4.11.1: it ends real fights before they cost creatures; 4.13.0: on paper too, was 1.1): it buys the best weight per essence it can afford. A live bot walks back to its camp from anywhere in its zone when new heroes would add a fifth of its power, or 12 minutes after its last visit with ranks to buy (4.20.21, was 4: from the far end of zone 2 the trip takes about 8 minutes there and back) |
| Real unit | Within 24 tiles of the player; stored on paper beyond 32 tiles (4.9.0, it was 48 and 64: the bots near you kept falling to the roaming rats of the start and never grew); always real with full reality (new-game toggle, `bots.alwaysReal`, 4.11.0): the world spawns around every live shaman as around the player |
| Paper farming | 0.9 packs a minute (4.11.0, was 3.2: a human's pace, 40-90K power at 30 minutes) of the strongest species of its zone whose average pack has a fight ratio (their total health × damage per second over its own) of at most 0.7, with their rewards and captures; each of its creatures falls with half the fight's health cost (1 - √(1 - ratio)); elites the same way. Its side counts its shaman's abilities as a live fight has them (4.13.0): health ×1.25 (one Rally), damage × War Cry over a 7 s fight once bought (×1.69: live bots' real fights last 7 s); without them most rungs past zone 1 were out of reach of a full army of the rung below (Forest Sprite → Goblin Archer: ratio 1.33) |
| Special fights on paper (4.16.0) | It meets an elite of its zone as often as a player sees one (one pack in 25 at 4 packs a minute: one every ~6 minutes), and (4.17.0) goes to the elite spot of an elite whose hero it still lacks (the one it has beaten least, its own 5-minute timer a spot) when its odds are fair; it fights a mini boss of its zone (the one it has beaten least) while its boss is unbeaten or a mini boss hero is locked, then its zone boss. Win odds Φ(z(target) + ln(its power / the reference power) / 0.5): the win rate at the reference power measured by `BalanceSim wins` (creatures.csv column `win`, every mini boss and boss since 4.20.29), else the kind's first target (elite 1/2) (`BotShaman.refPower`: a full army of the zone's strongest species at the next zone's entry level, plus the elite heroes at a mini boss, the elite and mini boss heroes at the boss), and the slope of the live fights. Taken at 45%, or at 25% after 20 minutes in the zone once its power stops growing (under 10% in 5 minutes). A won elite or mini boss fight costs 0.8 - 0.6 × odds of its army, a won boss fight 70%; a lost one is a death. Its beaten boss again (copies) every 5 minutes while it cannot farm the next zone. Was (4.13.0) the boss only, at 0.25 × (power / reference)^4 |
| Special fights live (4.20.53) | The user: « Fix it » (asked: make the bots judge boss and mini boss fights better). A live bot judges a mini boss or boss fight by the balance simulator's win chance (`BotShaman.simOdds`: `BalanceSim.winChance`, the debug panel's, 32 fights with the simulator's luck, its draws always from one seed, `SIM_ODDS_SEED`: with fresh draws every 15 s a bot waiting below 45% went at its first lucky answer, run AG: Rat King fights put at 45-60% won 35%, run AH with the seed 62%) of its shaman, creatures and alive heroes, their health now, against the guard and the escort it spawns with (3 at a boss, 2 at a mini boss), x the cycle's enemy strength; kept 15 game seconds unless its level, army or heroes change (about 4 ms a call). Fair: 45%, or 1/3 after 20 minutes in the zone with its power flat (`PATIENT_SIM_ODDS`; 1/4 on the formula). Its health now, not full: a hurt army fights as one, so it heals first. Elites and far bots keep the formula; `-Djn.simOdds=false` goes back to it. Why: in run AF (4.20.52) live bots took Elder Stag fights at 45-60% by the formula and won 17% (82 fights), Rat King fights at 25-45% and won 9% (44); the win chance, replayed from each of 773 fights' setups, said 12 / 29 / 39 / 50 / 69 / 90% where 8 / 20 / 36 / 49 / 79 / 95% were won |
| Next zone | Once its boss is beaten, it is one level under the next zone's entry level (or two under with a full army again, 4.13.0), and (4.16.0) it beats an average pack of the next zone's weakest species within its fight ratio (`canFarm`); 48 paper bots (4.16.0): zone 1 left at a median 214 minutes, zone 3 reached by 21 of 48 in 380 minutes (4.14.2: zones 1-4 in 40 / 52 / 27 / 26 minutes, zone 5 at a median 150) |
| Hunting near the player | Packs at a fight ratio of at most 0.6 against its live side, current health (4.11.1, was 0.4), 0.65 for a calm passive pack alone with its army over 80% health; the packs within 9 tiles count. It takes the fight worth the most per distance: captures (chance × tamed power, into a free slot or over its weakest creature) plus experience (4.11.1, was the pack's power: it hunted the nearest mice and rats). It walks along the road to the grounds of the strongest species it beats when what is around is worth under a quarter of a pack there; 4.20.64 (the user: « the bot is alternating between hunting mouse and heading to the rat ground... really quickly, thus it is stuck »): such a weak pack is skipped when it stands over 15 tiles from those grounds, wherever the shaman stands (judged by the shaman, a weak pack just past the limit was hunted from inside and dropped from outside every 0.4 s, up to 20 s), it wanders among the grounds (not around itself) when nothing there is worth it, and it keeps the pack it goes for up to 32 tiles off (packs are looked for within 28); alone (only then) it kites melee packs slower than it, counted at 40% of their strongest member's damage |
| With its army (4.11.1) | Its shaman stands half a tile beyond its reach from the foe its creatures fight (2 tiles under 70% health), so its whole formation is in the fight; hit hard (dead in under 6 s, or under 60% health), it steps behind its creatures, at least 4 tiles from its attackers. It stays while any creature fights or was hit in the last 3 s. Out of a fight it walks at half pace while a quarter of its creatures trail over 6 tiles (4 s at most), and waits for them before a calm pack. It keeps 9.5-10 tiles from packs at a ratio over 0.45 (elites 14) and away from an aggressive pack its quick fight estimate (`FightSim`) says it loses to |
| Retreat | Health under 35% with no potion, or a fight ratio over 1.2 against what is within 6 tiles, only when its creatures outrun their chasers, alone, or at 3 times its side (4.11.1: slow creatures falling back died from behind); it runs along the most open direction away from every hostile unit within 10 tiles, a little toward its camp, and dashes when caught (4.11.0). Never on the fight ratio in an elite, mini boss or boss fight it chose at fair odds while its army stands (4.18.0, `BotShaman.committed`): it fights it out like a player (in 4.16.0 it ran from 159 of 173 such mini boss fights and lost the army from behind) |
| Rest | Under 45% health it waits out of combat until 80% (the shaman's regeneration); its army under 60% health, until Rally brings it to 75% |
| Dodging (4.14.0) | When a foe shot (they fly straight) would hit its shaman on its way, it takes the free way of 16 (or stands) that the fewest shots would hit, the closest to its way (`BotBrain.dodge`) |
| Walking (4.14.1, 4.14.2) | Its path search sees 40 tiles around it. A goal over 20 tiles away is walked to along the zone's road (aiming 12 tiles ahead on it) when the road is at most 1.3 times the straight way, or once it got no tile closer walking straight for 10 s (then for that goal from anywhere). Its nearest camp and the length of a camp trip count along the road. Travelling to the next zone ends on the entrance tile itself (it used to stop on the near side of the border). Standing still as long again on the road (within 6 tiles), it searches a path over the area around it and its goal (80 tiles around both, at most 200 from it) and follows it while the goal is over 20 tiles away (4.14.2: a bot in a pocket of zone 3 was 76 tiles from its camp in a straight line, 310 by the way out); no way found, it searches again with 300 tiles around both, however far (4.20.21: the Goblin Chief stands behind a lake of zone 2, 458 tiles to walk for 71 straight; none of 192 test bots had ever fought it). Before, bots stood against the walls of zones 3 and 4 for up to an hour; every far goal by road made zone 1 20 minutes slower (`BotBrain.roadNeeded`, `BotBrain.longPath`, `AdventureMode.roadVia`) |
| Death | Back after 10 s (4.14.1, was 60) in the zone of its furthest waystone (or its first zone), where its weakest species live, at its own level (4.14.0: a death keeps it, like the player's; the zone's entry level if higher), with its camp companions only, like the player's new run (4.20.57, #20; past zone 1 a full army of the zone before's strongest species from 4.13.1 to 4.20.55, 2 companions before), farms there, or walks back to the zone before while it cannot (`farmZone`, 4.16.0); keeps essence, camp ranks and heroes. A bot that started in a later zone and finds the gate back to the zone before still shut gets its start army again (4.16.0: that full army plus boss copies of the zone before until it can farm its zone, at most 8) |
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
| Legend of its kind | A hero at level 100, its last (4.20.59, the user: "Reaching level 100 for a specie should be an achievement") |
| Ashes to ashes / Dragonslayer | You defeat the Ashborn Phoenix / the Ember Dragon |
| First to the boss | You beat a zone boss no rival has beaten yet (in a save with rivals) |
| No heroes needed | You beat a zone boss with no living hero in your army |
| Lone shaman | Level 10 in a save with no rivals |
| Golden paws | 10 000 gold at once |
| Race against the clock | You beat the Ember Dragon before any rival does, in a save with a rival that first appeared in zone 5 or further (4.9.0) |
