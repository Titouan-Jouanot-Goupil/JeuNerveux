# JeuNerveux - full documentation

## Description

JeuNerveux is a top-down action game inspired by Wild Tamer. You play a shaman: every wild creature your team
defeats may join your army. Every species is **twice as powerful** as the one before it (power = square root of
health times damage per second): to beat a species you need
an army of the species just below it, so you climb the ladder one capture at a time. Levels give the shaman health
and a bigger army (never a stronger one), kinds you hunt often give you **heroes**, and the **Spirit Essence** you
collect buys permanent upgrades for the shaman and the army size.

Two independent modes:
- **Adventure**: a huge island of 10 zones (Whisper Meadow, Thornwood Forest, Mirefen Swamp, Sunscorch Dunes,
  Redrock Canyon, Howling Peaks, Frostveil Tundra, Glimmer Grotto, Ashen Wastes, Dragon's Maw). Following the
  road across a zone takes about 2 minutes of running. Each zone's boss guards the gate to the next one and comes
  back 5 minutes after each defeat (bosses are always tamed when defeated, and their hero needs 3 defeats);
  beating the Ember Dragon wins the cycle, and a harder cycle starts when that run ends. The world is streamed:
  only the area around the shaman is loaded and simulated. Up to **6 adventure saves**, each with its own camp,
  heroes, bosses, waystones and run in progress ("Save and quit" continues exactly where you were).
  **Fog of war**: the map shows clear what the shaman has seen, a darkened band 3 times wider with its gates, lairs,
  elite spots and bosses, the rest black (4.20.15, #25); zone and boss names stay "???" until you have
  been there, and a species appears in the hero panel only once you have defeated one.
  **Gold, seasons and merchants**: kills give gold, kept in the save even when you fall. Four peaceful flocks of
  merchant birds (Hearth Finches, Saffron Cranes, Storm Albatrosses, Ash Ravens) each spend a season at a hidden roost of one
  zone and sell consumables and travel gear, and every flock the armor and staff of the zone it roosts in (4.20.62). Seasons last 48 minutes of play; when one ends, the flocks
  fly to their next roosts.
  **The sea**: Wind Feathers (from the Storm Albatrosses) let the shaman, the army and the heroes fly over water;
  over the open sea the mistral, a wind turning clockwise around the island, carries them. The islets of the sea
  are open ground, and the **Ashborn Phoenix**, a legend stronger than the Ember Dragon, flies from one to another.
- **Endless Survival**: an arena with waves of hunting creatures that climb the species ladder (each wave ~1.4x
  stronger), a boss every 10 waves and a mini boss in between (the Ember Dragon every 50). Always a fresh
  start: no save, no camp upgrades, only the best score and wave are kept.

## Technologies

| Category | Technology |
|---|---|
| Language | Java 21 (records, switch expressions) |
| Graphics / input | libGDX 1.14.2 (LWJGL3 backend, OpenGL; module `desktop-gdx`): one window, keys and mouse through GLFW, texts in the pixel font Press Start 2P (FreeType); no Swing or AWT in the game since 5.4.0 |
| Sprites | Pixel art drawn by code with Java AWT at build time only (module `art`, `tools.AtlasBake`), baked into a sprite atlas (2 pages of 1024) |
| Sound | A chiptune made in code (`Chiptune`, 4.20.17), looped through libGDX's AudioDevice (5.2.5) |
| Storage | DEFLATE-compressed world regions and explored maps, Java `Properties` save slots |
| Build | Gradle 9.0.0 (wrapper); modules `core`, `art`, `desktop-gdx`, `editors` |
| JDK | Any JDK 21 or newer (compiled with `--release 21`); tested with IntelliJ JBR 21 and Temurin 24 |

One library, libGDX (with LWJGL3 and FreeType), for the window, drawing, input and sound; everything else (rules, UI,
sprites, world building, save files) is plain JDK.

## Running

### Prerequisites

A JDK 21 or newer. In IntelliJ, use the same JDK as Project SDK (File > Project Structure) and Gradle JVM (Settings > Build Tools > Gradle), reload the Gradle project, then run `desktop-gdx > application > run` from the Gradle tool window. From a terminal (Windows, PowerShell):

```powershell
$env:JAVA_HOME = "C:\Program Files\JetBrains\IntelliJ IDEA 2025.3\jbr"
```

The first Gradle command downloads Gradle 9.0.0 (about 130 MB).

### Dev

```powershell
.\gradlew.bat run
```

`run` is the libGDX game's (`desktop-gdx`), started in the project folder; the first build downloads libGDX.

The first Adventure shows a "Building the world" screen: the island is built from `maps/world.png` in a few
seconds and cached in `<user home>/.myapp/jeuNerveux/worlds/world/` (rebuilt only when the picture or the
builder changes).

### Prod

In a new terminal, set `JAVA_HOME` first, as in Dev.

The game as one runnable jar for Windows, Linux and macOS (the game, libGDX and its natives, about 20 MB; Java 21 or
newer), built at the root of the repository and not kept in git (5.4.0, the user: "Jar outside git"):

```powershell
.\gradlew.bat gameJar
```

```powershell
& "$env:JAVA_HOME\bin\java" -jar JeuNerveux-5.4.26.jar
```

### Launch options

All options are Java system properties (`-D...`). With Gradle they are forwarded: `.\gradlew.bat run -Djn.god=true`.

| Option | Effect |
|---|---|
| `-Djn.dev=true` | Debug mode available: F12 panel, F10 overlays (set by `gradlew run`; see Debug mode) |
| `-Djn.bots=false` | No bot shamans in Adventure runs (see Bot shamans) |
| `-Djn.botPersonalities=<list>` | Debug: personalities of newly created bots, e.g. `TRAITOR,KIND,VENGEFUL` |
| `-Djn.botStartZones=<list>` | Debug: zones (1-10) where newly created bots first appear, e.g. `3,1,1` (a Traitor always starts in zone 1) |
| `-Djn.fastMove=true` | Debug: hold C to move 4 times faster from the start (the debug panel's "Hold C: run x4"; 5.3.4, was `-Djn.editor`) |
| `-Djn.saves=<folder>` | Uses another saves folder (tests): slots, explored maps and records |
| `-Djn.openGates=true` | Debug: every zone gate starts open |
| `-Djn.spawn=<id>[:n],...` | Debug: spawns packs next to the shaman, e.g. `ember_dragon` or `goblin_archer:3,bee:4` |
| `-Djn.god=true` | Debug: the shaman takes no damage |
| `-Djn.shamanAttack=10` | Debug: the shaman's hits do 10 times their damage (4.20.20; also in the debug panel, Cheats tab) |
| `-Djn.respawn=<seconds>` | Debug: seconds before a defeated boss comes back (default 300) |
| `-Djn.packs=<n>` | Debug: packs kept around the shaman (default 18) |
| `-Djn.infight=false` | Debug: wild species no longer fight each other |
| `-Djn.startGuard=<gate id>` | Debug: a new run starts a few tiles from that side gate's or lair's mini boss (side gate ids in `world.properties`, lairs after them, 4.16.0) |
| `-Djn.weakGuards=true` | Debug: side gate mini bosses have 2 % of their health and damage |
| `-Djn.gold=<n>` | Debug: the save's gold is raised to n at the start of an Adventure run |
| `-Djn.season=<seconds>` | Debug: length of a season (default 2880 = 2 days) |
| `-Djn.startRoost=<flock>` | Debug: a new run starts a few tiles from that merchant flock's roost of this season (0 Hearth Finches, 1 Saffron Cranes, 2 Storm Albatrosses) |
| `-Djn.autopilot.mode=idle` | Debug: the shaman stands still (clicks and key presses only) |
| `-Djn.autopilot.clicks=t:x,y;t:key=M;t:drag=x1,y1,x2,y2` | Debug: clicks, key presses and left-button drags (half a second) at given times, each followed by a capture |
| `-Djn.autopilot.mode=merchant` | Debug: the autopilot walks to the flock of `-Djn.startRoost` and stops within trade reach |
| `-Djn.feathers=true` | Debug: Wind Feathers for this run, and a new run starts on the coast facing the islet closest to the start |
| `-Djn.autopilot.mode=fly` | Debug: with `-Djn.feathers`, the autopilot flies straight to that islet and logs its landing |
| `-Djn.phoenix=near` | Debug: a new run starts on the islet closest to the start, next to the Ashborn Phoenix |
| `-Djn.phoenix=fly` | Debug: the phoenix perches on that islet for 6 s and takes off; with `-Djn.autopilot.mode=phoenix` the shaman waits under its path on the main island and frames are saved as it passes |
| `-Djn.autopilot.mode=phoenix` | Debug: the autopilot walks up to the phoenix and fights it |
| `-Djn.weakPhoenix=true` | Debug: the phoenix has 300 health and 1 % of its damage (to test its rebirth, death and return) |
| `-Djn.phoenixRespawn=<seconds>` | Debug: seconds before the phoenix comes back after its death (default 300) |
| `-Djn.fullscreen=true` | Starts in fullscreen (F11 switches back) |
| `-Djn.autopilot=<seconds>` | Debug: a scripted player plays alone, logs stats every 2 s, then quits |
| `-Djn.autopilot.mode=travel` | Debug: the autopilot follows the road through every zone and logs the time per zone |
| `-Djn.autopilot.mode=camp` | Debug: opens the Shaman Camp and saves one frame (with `-Djn.shots`), to check its layout |
| `-Djn.autopilot.mode=slots` | Debug: opens the adventure saves screen and saves one frame |
| `-Djn.autopilot.clicks=t:x,y;t:key=B;...` | Debug: clicks at screen point x,y (or presses a key) after t seconds; each is followed by a frame |
| `-Djn.autopilot.mode=title` | Debug: the autopilot stays on the title screen (to script clicks there) |
| `-Djn.autopilot.mode=boss` | Debug: the autopilot stays at its zone boss's lair and fights it every time it comes back (use with `-Djn.respawn`) |
| `-Djn.autopilot.close=<seconds>` | Debug: closes the window after that time, like the player would (tests the save on close) |
| `-Djn.shots=<folder>` | Debug: with the autopilot, saves a frame every 6 s |
| `-Djn.mode=endless` | Debug: the autopilot plays Endless instead of Adventure |
| `-Djn.debugWorld=true` | Debug: the world builder also writes its intermediate pictures (`debug_skeleton.png`, `debug_zones.png`) and the road drawn in every zone |
| `-Djn.botsMode=real\|paper\|auto` | Debug: rival bots always live units, always on paper, or as the save says (default auto) |
| `-Djn.speed=<n>` | Debug: n fixed game steps of 1/60 s per frame, 1 to 64 (16 before 5.4.14). Any n plays the same run as 1, bit for bit, only sooner. With `-Djn.fps=0` the game runs about 19 times the clock at 1 and 53 to 63 times at 64; above 64 it runs no faster (this PC, the seeded 90 s bench). The autopilot may run up to n steps past its end |
| `-Djn.fps=<n>` | Debug: frame cap (default 60); 0 = none, to measure how many frames a second the game can draw (game time then runs faster than the clock) |
| `-Djn.seed=<n>` | Debug: the same random draws in every run, so a bench run replays exactly (with `--add-opens java.base/java.lang=ALL-UNNAMED --add-opens java.base/java.util=ALL-UNNAMED`); the autopilot then logs a `[SIM]` fingerprint of every unit and rival every 2 s |
| `-Djn.autopilot.zone=<n>` | Debug: the autopilot's shaman is sent to zone n at the start (bot tests, out of the bots' way) |
| `-Djn.autopilot.spot=elite\|mini\|boss[:n]` | Debug: the autopilot's shaman is sent next to the first elite spot of zone n, the n-th mini boss lair or the boss of zone n, after 3 s (shrine screenshots) |
| `-Djn.botTrace=<bot index>` | Debug: a `[TRACE]` line every second for that live bot (goal, position, health, army, threat) |
| `-Djn.watchBot=<bot index>` | Debug: the camera follows that bot while it is a live unit |
| `-Djn.farPacks=<n>` | Debug: packs a minute a bot farms on paper (default 0.9) |
| `-Djn.liveRatio=<r>` / `-Djn.passiveRatio=<r>` | Debug: the fight ratio a live bot takes (default 0.6), and for a calm passive pack alone (default 0.65) |
| `-Djn.retreatAt=<r>` | Debug: the fight ratio from which a live bot falls back (default 1.2) |
| `-Djn.restBelow=<h>` / `-Djn.restUntil=<h>` | Debug: a live bot rests while its army's health is under h (default 0.6), until Rally brings it to h (default 0.75) |
| `-Djn.standTiles=<t>` / `-Djn.standHurtTiles=<t>` | Debug: tiles beyond its reach a live bot's shaman stands from the foe its creatures fight (default 0.5; 2 under 70% health) |
| `-Djn.levelWorth=<k>` | Debug: what a whole level's experience is worth to a live bot picking prey, as a share of its power (default 0.3) |
| `-Djn.dodge=false` | Debug: live bots' shamans no longer step aside from shots (4.14.0, to compare) |
| `-Djn.hpLag=<n>` | Debug: the shaman's health is the one of n levels below his own (default 1, 4.1.0; 0 = his own level) |
| `-Djn.roadTiles=<t>` / `-Djn.roadRatio=<r>` / `-Djn.roadStuck=<s>` | Debug: a live bot walks to a goal over t tiles away (default 20) along the road when the road is at most r times the straight way (default 1.3; 0 = only when stuck), or after s seconds without getting closer (default 10; 0 = always by road) (4.14.1) |
| `-Djn.longPath=false` | Debug: a live bot stuck on the road walk no longer searches a long path (4.14.2, to compare) |
| `-Djn.fairOdds=<odds>` | Test: the lowest win odds at which bots take an elite, mini boss or boss fight (default 0.45). Each live fight with one logs a `[LUCK]` line with both sides' setup, read by `tools.BalanceSim luckcal` and `tools/bench/luck.sh` (4.16.0) |
| `-Djn.luckDare=<lo>,<hi>` | Test (the luck test, `tools/bench/luckrun.sh` with `DARE=`): each bot takes special fights from its own share of BalanceSim's reference power up, drawn between lo and hi, so the logged fights cover every strength (4.16.0) |
| `-Djn.campTiles=<t>` / `-Djn.campEvery=<s>` | Debug: a live bot walks to its camp for ranks from within t tiles along the road (default 70), or from anywhere s seconds after its last visit (default 720 since 4.20.21, was 240) |
| `-Djn.dieToCamp=1` | Debug: a live bot past zone 1 far from its camp with ranks to buy lets a strong pack kill its shaman, to come back at the camp at once (the user's idea, 4.14.1; off: with working walks it died twice as often for no gain). `=2`: only with its army at half its cap or less |

## Controls

Default keys; every action except Esc and F3 can be remapped in **Controls** (title screen or pause menu):
click a key slot, press the new key (Esc cancels, Backspace removes). Each action has up to 3 keys, a key belongs
to one action only, and the mapping is saved in `keys.properties` in the saves folder.

| Key | Action |
|---|---|
| Z Q S D / W A S D / arrows | Move |
| Space | Dash (short burst, invulnerable) |
| 1, 2, 3 (or numpad) | Rally, War Cry, Spirit Bolt |
| 4, 5, 6 (or numpad) | Healing Draught, Taming Bell, Calming Incense (Adventure, bought from the Hearth Finches) |
| E or F | Trade with a merchant flock (within 3 tiles of its roost; the game is paused while the shop is open) |
| T | Talk to a rival bot shaman within 5 tiles (Adventure): alliance, hire, end the alliance, challenge (game paused) |
| R (or the HUD button above the dash bar) | Order about rival shamans: ignore them (default; your army never attacks a bot, even a hostile one) or attack the non-allied bots within 12 tiles |
| L | Rival shamans leaderboard (Adventure; also "Rival shamans" in the pause menu; the game keeps running): at a camp hut, debug mode or not; elsewhere only while the debug panel (F12) or the overlays (F10) are on, and it closes when you leave the hut (5.2.7, the user, #47; debug mode only from 4.20.1, #22). Its Power column only with F10 (4.20.50, the user) |
| H | Hero panel (one page per zone, discovered species only; deploy / recall heroes at a camp hut in Adventure; the game keeps running). Each hero's card: level, kills, Ready / Deployed (a fallen hero: the seconds before it comes back); its health and attack numbers only with F10, no bar in the true game (5.4.11-5.4.12, the user: « in true game never show stats », « The bars in heroe tab without F10 are useless »; `show.hero_stats`) |
| U | Camp upgrades at a camp hut (Adventure, 4.20.13, #12): the Shaman Camp's upgrades without dying; this run's essence is spent first (game paused) |
| B | Bestiary: every species found with its level, strength in the zone (only while the debug panel, F12, or overlays, F10, are on: #13, 4.20.24), its **army** stats (health and damage once tamed) only at a camp hut or with F10 (5.2.7, the user, #48, #49), killed and tamed counts; nothing else since 4.20.41 (#43); with the debug mode's F10 (4.20.45, the user) the wild stats, the pack size and the details of the hovered line come back (the game keeps running) |
| M | Cycles minimap / world map (explored island, bosses seen) / hidden (the game keeps running) |
| Mouse wheel, Num + / Num - (or = / -, Page Up / Page Down) | Zooms the world map (x1 to x8): the wheel zooms around the pointer, the keys around the view; the map opens centred on the shaman; hold the left button and drag to move the zoomed map |
| F11 | Fullscreen on / off (the game picture is scaled to the screen with black bars; `-Djn.fullscreen=true` starts in fullscreen) |
| Esc or P | Pause menu: resume, save and quit (Adventure) or quit to title (Endless), controls, abandon run; in Adventure the time played in the save, this run included (4.20.49, #44). Closes the hero panel and the bestiary. Esc always works, whatever the mapping |
| N | Music on / off: the chiptune theme (4.20.17, #26: "make new music", "start with small chiptune"; one track at a time, a restart closes the clip before, 4.20.5; ignored while typing) |
| F3 | FPS counter |
| Mouse | Menus |

The shaman attacks automatically; the army fights enemies near the shaman and otherwise follows in formation. Creatures push
each other apart softly; a shaman, yours or a rival's, is never pushed by its own army and heroes (5.4.15): they step aside for it.
Each species has a fixed size, from its place in its own zone (the zone's weakest x0.8, its strongest x1.2), kept
in every zone. Every mechanic that makes the shaman, the army or the heroes stronger is in
[MECHANICS.md](MECHANICS.md).

## Game systems

Numbers live in a few places: `resources/creatures.csv` and `game/AnimalType` (creatures and their stat
formula), `game/World` (progression constants), `game/Progression` (expected level, and the camp ranks 20 minutes of each zone buy),
`game/Upgrade` (camp), `game/Behaviors`, `game/HeroRoster`, `game/Abilities`, `game/EndlessMode`. Since 5.3.2 the spawn numbers
(packs around the shaman, elite chances, Endless waves) are in `resources/balance.properties`; both files open in the
balance editor (Editors).

The game is tuned **hardcore**: early runs end fast, and each boss needs both levels and camp upgrades: a full
army of the zone's best regular species, with the Leadership and Vitality that 20 minutes of the zone's essence
buy, wins a boss's first defeat only about a quarter of the time.

### Creatures

- 152 species, one line each in `creatures.csv`: zones, role, behavior, body plan, size, 4 colors, look features,
  aggressive, pack size, spawn weight, escort, summons, tint, strength corrections (`fix_wild`, `fix_tamed`), wild health (`wild_hp`, 4.16.0;
  since 4.19.0 both only shape mini bosses and bosses) and
  **kind**:
  - **93 regular species** (7 to 10 per zone): the zone's packs, on the **species ladder**: **each one stronger than the one before by its zone's step,
    a zone's weakest too: x1.6, 1.9, 2.2, 2.5, 2.8, 3.1, 3.3, 3.5, 3.7, 3.9 in zones 1 to 10** (5.4.17, `Progression.ZONE_STEPS`, the user: « the start easy »,
    « harder and harder », "I want 24h to reach dragpn and kill it"; x3 everywhere from 4.20.55, the user: « less than x4 between every species »; zones 3-10 x4
    in 4.20.52, x5.27 to x5.63 in zones 3-5 in 4.20.54, x1.25 to x2 since 4.16.0). Packs grow with the army in
    zones 1-2, from **1-6** to **6-10** creatures (4.20.48, the user: 10 at most; zone 2's Boars and Stags 3-7 since 5.4.17), and hold **1 to 10** past them (4.20.52, the user; 1-6 since 4.20.37); since 4.19.0 (the user,
    issues #30 and #32) a wild creature fights exactly like its army copy (no more extra wild health);
  - **30 elites** (3 per zone): rare species (roaming: **at night only**, about **1 pack in 50**, 4.20.11, the user, #27, 1 in 12.5 until 4.20.34, #38, 1 in 25 until 5.2.10; **one elite a pack**,
    anywhere in their zone but near its entrance), and each one always at its **elite spot** (4.17.0: a clearing
    40-60 tiles off the road since 4.18.1, out of sight from it, past the zone's first quarter, a gold stone
    gate on both maps, back 5 minutes after a kill; since 4.20.25 it stays there, within 7 tiles, and other wild species
    leave it alone; hungry, it goes hunting and comes back, 4.20.31), their army copy half to once the zone's strongest regular species
    (4.20.0, the user: « strong but not stronger then the best specie »; 2 to 4 times until 4.19.0); in zones 3-10 **0.4 to 7 times** since 4.20.55
    (the user: « You can make elites stronger than the best species », as armies of up to 30 of the weakest species beat them)
    and, since 4.19.0 (the user, #30), the wild elite the same as its copy;
    tameable like the others, worth 2 packs of rewards;
  - **18 mini bosses** (2 per zone, zones 1-9, copy x10 and x14 the zone's strongest regular species): they
    guard the **side gates** (the gates between two neighbouring zones that do not follow each other) from the
    weaker zone, or a **lair** (a clearing off the road, 4.16.0) in a zone with fewer side gates than mini bosses,
    and appear in Endless waves;
  - **10 zone bosses**: Rat King, Alpha Fox, Bog Hydra, Sand Wyrm, Canyon Behemoth, Wolf Alpha, Frost Mammoth,
    Crystal Queen, Magma Titan and the **Ember Dragon** (flies, telegraphed fire-breath cone, summons whelps).
  - **1 legend**: the **Ashborn Phoenix**, which lives on the islets of the sea (see below).
- A boss or mini boss species has **three states**: its **army copy** (always tamed when it is defeated, drawn at a
  creature's size with a silver crown), its **hero** (after 3 defeats, starts with the copy's stats and levels
  up with further defeats) and the **wild** guard, far stronger.
- Stats = **rung x role shape x correction**: a skirmisher on rung 0 has 40 HP and 5 damage, x1.59 each per rung,
  so its power (square root of health times damage per second, `Progression.power`, since 4.0.0) doubles; the role
  (swarm, skirmisher, brute, tank, assassin, ranged, flyer, support, bomber) only moves that power between health
  and damage. Special kinds (4.16.0) sit at their army copy's power (boss copy x3 the strongest mini boss), their wild
  state has more health (mini boss x8, boss x10) and its own correction; elites (4.19.0) and regular species are
  their army copy in the wild. Since 5.4.17 the wild elites, mini bosses and boss of zone z have **`AnimalType.GUARD_POWER[z]` times that power**
  (the pace of the game: x0.05, 0.3, 0.4, 0.95 in zones 1-4, x2.7 to x4.9 in zones 5-10; copies and heroes unchanged), see "Balance targets". The corrections and
  pack sizes are measured by `tools.BalanceSim tune` (without the pace, which the game adds on top). Hand tuning on
  top of it (wild, army copy, hero, pack size): the debug panel's **Tune** tab and `tuning.csv` (4.19.0).
- Behaviors (kept when tamed): **ranged** (straight shots, 4.14.0: they aim where the target is heading and miss if it turns; steps back), **flyer** (crosses water, bog and lava),
  **charger** (dash for x1.6 damage), **healer** (heals the most wounded ally), **exploder** (fuse then blast;
  wild ones die in it, tamed ones recharge), **splitter** (two smaller copies on death), **summoner** (calls
  helpers in fights; tamed summons last 18 s), **venom** (poison over time). Bosses and mini bosses also cleave,
  slam or charge harder, and **enrage below 30 % health** (their army copies and heroes too); wild ones fight the
  nearest creature like every other species (4.20.12, the user, #29; the weakest first until 4.20.11). Summoned and split creatures give less XP and essence.
- **Roaming packs**: wild packs walk around on their own (their leader heads to a new spot 6-14 tiles away every
  so often, the others follow). Angry packs have no leash and follow into other zones too, but they **forget you quickly**
  (4.20.26, the user, #28: "they should forget you sooner : 2 tiles away is fine"; 12 tiles before): as soon as your
  whole side is more than 2 tiles out of their attack reach (`World.FORGET_TILES`). They then ignore you until you
  attack them or come back within 2 tiles, aggressive species included. Packs fighting another species chase it up to
  12 tiles and look 4 s where they lost it. They never walk into the 12 tiles around the start and the run's waystone. A boss and its escort keep their leash: they go
  home when dragged too far. **Wild elites, mini bosses and bosses always heal 1 % of their health a second,
  and 10 % a second while not in combat** (no target, and 2 s without hitting or being hit), on the way home and at their
  spot (4.20.29, the user, #34: "they should always regenerate 1% of their pv every seconds", "while not in combat they
  should regenerate 10% of their pv every seconds (so 9% more)"; bosses healed 1.5 % out of combat and nothing in it since
  4.20.19). Every other wild creature heals 1 % a second too, fighting or not (4.20.30, the user, #35; 1.5 % after 7 s out of
  combat before).
- **Too strong to care** (4.20.30, the user, #35: "this entity ignore them completely : don't attack, don't even notice
  them"): a wild creature ignores every side and every pack whose damage a second, all its members added up (a shaman's
  army, heroes and himself), is less than the 1 % of health it heals in a second. It does not notice them, attack them nor
  react to their hits, and drops them as soon as they get that weak in a fight. Your army still attacks it when you
  stand near. Rival bots leave such creatures alone. Endless waves hunt you whatever you are (`World.ignores`).
- **Hunger** (4.20.31, the user: "species have hunger level and a really angry specie will attack anyway", Adventure): a wild
  pack that has killed nothing for **12 minutes** is hungry, peaceful species, elites, mini bosses and bosses included. It
  ignores nobody any more: it attacks you and the rivals when you come near, even far too weak, and goes after the nearest weaker
  pack within 16 tiles. One kill feeds the whole pack. **Bosses, mini bosses and the elites of the elite spots leave their
  spot to hunt, then walk home**, bosses and mini bosses after 3 kills; they only go for packs clearly weaker than they are.
  Away from its spot a boss forgets you like any pack (2 tiles out of reach), and the corner map shows where it is. Packs
  start anywhere between just fed and nearly hungry (`World.HUNGER_SECONDS`, `GUARD_MEALS`, `hunt`).
- **Species fight each other** (Adventure): an aggressive creature attacks another species' roaming pack within
  5 tiles, its whole pack joins in (passive species only fight back) and the winners roam on, unless one of
  the two is too strong to care about the other (4.20.30), so a strong species you drag into a weaker zone only
  clears it when hungry (4.20.31). Creatures killed by another species give no XP, essence or taming.
  Bosses, mini bosses and their escorts stay out of it. You meet packs **1.5x as often** as in 3.5.0 (18 packs
  around the shaman instead of 12).
- **Day and night**: a day lasts **24 minutes** (one game minute per second; a new save starts on day 1 at 8:00,
  and in Adventure the clock goes on across runs and deaths, 4.14.0). Night (19:30 to 6:30, with an hour of dusk and dawn)
  darkens the screen except around the shaman, and in Adventure **elites roam** (1 new pack in 25; by day they stay at their
  spots). The HUD shows the day and the time, and "Elites roam" at night.

### Progression

Every number is in [MECHANICS.md](MECHANICS.md); in short:

- **Taming**: a creature defeated by your team has a **50 % chance** to join the army (+5 % per Taming rank);
  elites (4.20.28, the user, #33), mini bosses and bosses **always** join. When the army is full, a new creature
  replaces the weakest one only if it is stronger; an elite, mini boss or boss always takes its place.
- **Leveling follows your species**: every species has a level (bestiary), the shaman level it matches (4 levels
  per zone). A level costs packs of that level's species (5 at level 1, +12.5 per level, at most 75) and a species
  below your level gives **half the XP per level** of difference: one level above your best species takes about 5
  minutes of farming, two levels a long grind, so you level up by taming stronger species. The species of your
  level need 2 to 19 hits to kill the shaman (mostly 3 to 8), the next level's 1 to 5 (4.1.0: his health follows the
  level before his own). Endless keeps the quick 3.4 curve. Levels
  only give the shaman health and the army size (**3 + level** + one for every 2 Leadership ranks, 12 at most, below level 9 (4.20.51, the user; one a rank before); **from level 9: 12 + one a Leadership rank past the 2nd**,
  up to a limit rising with the level from 12 at level 9 to **30 at level 37**, zone 10's entrance: 12, 15, 17, 20, 22, 25, 27, 30 at the entrances of zones 3 to 10 (4.20.55, the user:
  « at most 30 entities in its army when it reach zone 10 (linear progression for army count) », « Reintroduce leadership (still 30 max and +2.6 average per zone) »);
  heroes not counted; 12 in 4.20.52, 20 in 4.20.47, 60 before), never army strength.
- **Heroes**: **8 kills** of a regular species, **3** of an elite, mini boss or boss, unlock its hero: it starts
  at level 0 with the tamed stats of its species (bigger, crowned) and levels up with the kills of that species:
  **x3 strength at level 10 (475 kills), x9 at level 100**, the last (4.20.60, the user: « faster to reach x3 power for a heroe, like only 500 kills needed,
  still 10 000 to reach x9 power »: each level worth less than the one before, x1.25 at level 1, x4.9 at 25, x6.8 at 50; +8% a level from 4.20.43, #40); still **10 000 kills** for level 100, each level a few more
  kills, in proportion to ln(1 + level): 19 for level 1, 65 for level 10, 125 for level 100; level 10 at 475 kills, level 50 at 4 138 (4.20.59, the user:
  « a little quicker at the start », « should increase like a logarithme »; 100 a level from 4.20.46; elites, mini bosses and bosses: the same curve to
  3 800). It is outside
  the army cap, max 5 deployed, respawns 30 s after dying. Adventure heroes are permanent (per save); Endless
  heroes start from zero each run. The HUD lists the deployed heroes under the main panel with their health bar, without numbers like yours since 4.20.41 (#43) (or
  the seconds before they come back).
- **Bosses**: the first defeat opens the zone's route gate for good and moves the waystone; the boss comes back
  **5 minutes** (run time) after each defeat, and 5 minutes into a new run, to be fought again for its hero. Stay 10 s inside the
  stones of a beaten boss or mini boss to call it back at once, with a timer (4.20.42, #42).
- **Side gates** (Adventure, 3.6.0): 8 cyan-marked gates join neighbouring zones out of order (meadow-swamp,
  forest-canyon, forest-peaks, swamp-ash, dunes-peaks, dunes-grotto, dunes-ash, peaks-grotto). A mini boss of the
  weaker zone stands about 12 tiles in front of each one with 2 escorts; its first defeat opens that gate for good
  ("A side gate opens!"), then it comes back every 5 minutes like a boss (tamed copy, hero after 3 defeats). A gate a
  rival shaman opens stays open too, after your death as well (4.20.40, #41).
  The world map shows the gates once seen (route gold, side cyan, grey once open) and the mini boss in orange.
- **Waystones** (Adventure): a run can start at the entrance of any zone whose previous boss is defeated (chosen
  in the Shaman Camp), at the level you had (a death keeps it, 4.14.0) or the level expected there if higher, with
  your Companions only (0-5 creatures of the zone before's strongest species; 4.20.57, the user, #20 « don't make shaman start with full army
  when zone > 1 »; a full army of them from 4.13.1 to 4.20.55): walk back through the gate to the zone before and farm a full army there.
  Rivals the same. A new cycle starts again at level 1.
- **Camp huts** (Adventure, 3.9.0, `game/CampHut`): a thatched hut with a totem and a fire stands at the world's
  start and at every opened waystone (it appears when the boss before it falls), marked on the minimap and the
  world map. Heroes are **deployed and recalled only within 4 tiles of a hut**: elsewhere the hero panel still
  shows them, with the distance to the nearest hut. A hero unlocked away from a hut waits in the panel ("Deploy
  it at a camp hut"), even with no hero deployed; unlocked at a hut, it joins at once if a slot is free (3.9.1). Near a hut, "[H] Heroes   [U] Camp upgrades" is shown. Endless has no huts and no limit.
  **Camp upgrades at a hut** (4.20.13, the user, #12: "upgrade camp essence without dying", "at camp without dying"):
  U opens the Shaman Camp's upgrades within 4 tiles of a hut (game paused, `screen/CampPanel`); since 4.20.62 also
  the armor's and the staff's levels, for gold. This run's essence is
  spent first, then the camp's; a rank applies at once (Vitality keeps the health ratio, Leadership and Swiftness
  at once), Companions from the next run. The run's essence left is banked when it ends, as before.
- **Abilities**: Rally (army +25 % HP, shaman +15 %, 30 s), War Cry (army +50 % damage for 6 s, 40 s; two
  shockwaves, a burst on each creature and an ember ring under it while the buff lasts, 4.20.8, #16),
  Spirit Bolt (every enemy around you takes 10 % of your max health, 16 s). War Cry and Spirit Bolt are bought in the
  camp (always unlocked in Endless). Dash: 4 s.
- **Potions**: 3.5 % drop chance (+2 % per Herbalism rank), bosses drop 3; heal the shaman 25 %.
- **Regeneration**: the shaman regains 1.5 % HP per second after 7 s out of combat (the army does not). Within 4 tiles
  of a camp hut, wherever its prompt shows, the whole party (shaman, army, heroes) heals 10 % a second, fight or not; rivals too
  (4.20.7, #11; 2 tiles before 4.20.33, the user, #37).
- **Spirit Essence** (Adventure): from every kill, every level and the victory. Kept by the save even when you
  die or abandon. Spent in the **Shaman Camp**, or at a camp hut during a run (U, 4.20.13), on 10 permanent upgrades: Vitality, Leadership, Companions,
  Swiftness, Wisdom, Fortune, Herbalism, Taming, War Cry, Spirit Bolt. Every rank costs more than the last
  (4.1.0: Leadership **x3** per rank, Vitality x1.5, the others x1.8 to x2.5; since 4.20.55 Leadership has 20 ranks, x3 up to its 3rd (180 essence),
  then 180 again and x1.122 a rank, 1135 for the 20th), so 20 minutes of a zone's essence buy a known rank: Leadership 3 in zone 1, 5 in zone 3, 10 in zone 5,
  20 from zone 9 (table in MECHANICS). **Companions** (5 ranks) start each run with one creature a rank: at the world's start the strongest
  zone 1 species of your level (4.20.56, the user, #19 « start with +1 tamed creature useless », chose « Match your level »: the mouse at level 1,
  the rabbit at 3, the mole from 5; always the mouse before), at a waystone the zone before's strongest; rivals the same.
- **Cycles**: defeating the Ember Dragon wins the cycle (+300 essence) but the run goes on; when that run ends
  (death, abandon, or "End run" in the pause menu) cycle N+1 starts: enemies +50 % per cycle, rewards +25 %,
  bosses, side gates and waystones reset.
- **Endless**: a fresh shaman every run (no camp upgrades, both abilities unlocked, 3 meadow creatures tamed,
  first wave after 10 s); a wave every 35 s (or 4 s after a clear) climbing the ladder (half a rung per wave),
  elite packs now and then, a zone boss every 10 waves, a mini boss on the other multiples of 5, the Ember Dragon
  every 50 waves. Score = kills x 10 + waves cleared x 100 + bosses x 500.
- **Saves** (Adventure): 6 slots (title, Adventure). A slot keeps the camp, essence, heroes, defeated bosses,
  waystone, cycle, discovered species, zones entered and the explored map. "Save and quit" (pause menu) or
  closing the window keeps the run in progress (position, level, army, run rewards, boss timers) and "Continue"
  resumes it; the run is also saved every 60 s. Dying, abandoning or ending the run after a victory ends it.
  Delete asks for a confirmation.
- **Fog of war** (Adventure, per save), three states (4.20.15, the user, #25: "Black: unexplored; transparent: almost
  explored, bigger area than the explored, you can view interest points in this transparent fog of war; removed:
  actually the explored map", the band "3 times the range"): the minimap and the world map show **clear** the land
  seen (18 tiles around the shaman, kept in 4x4-tile cells), **darkened but visible** the land glimpsed (54 tiles
  around it, `FogMap.GLIMPSE`) with its interest points (gates, side gate and lair mini bosses, elite spots,
  bosses; on both maps since 4.20.25, #27; the gates on the world map only), and **black** the rest.
  The marks grow with the danger (4.20.27, the user): a gold stone gate for an elite, an orange skull for a mini boss
  (until its first defeat), a bigger red skull with horns for a boss (grey once beaten); a fog saved before 4.20.15 gets its band back around the explored land on
  loading. Wild creatures appear on the minimap only within sight (elites as gold
  dots); a boss marker appears once its lair has been seen or glimpsed; zone names stay "???" until entered (map, camp
  waystone, saves screen). A species is known once one is defeated: the hero panel and the bestiary list only
  known species, a boss's health bar and the Endless boss banner say "???" until it has been beaten once, and the
  first kill of a species shows "New species".

### Gold, seasons and merchants (Adventure)

- **Gold**: worked out like Spirit Essence (`Item.PACK_GOLD` 5 a pack in zone 1, x1.6 a zone, times the reward
  packs of elites, mini bosses and bosses and the cycle's reward bonus), for kills by the shaman's side. It goes
  straight to the save (`gold`), so it is kept when the shaman falls. HUD panel, camp and run end screen.
- **Seasons** (`game/Weather`): the save's `calendar` counts the seconds of Adventure play across runs. A season is
  2 in-game days (48 minutes): Spring, Summer, Autumn, Winter, then the next year. The day clock follows this calendar
  (4.14.0): it goes on across runs and deaths. Each season has a banner, a light screen tint and its particles (petals; pollen by day and
  fireflies at night; falling leaves; snow), at most 60 at a time.
- **Merchant flocks** (`game/Merchants`, art in `game/SkyArt`):

  | Flock | Wares (and the zone's armor and staff, 4.20.62) | Zones (spring, summer, autumn, winter) |
  |---|---|---|
  | Hearth Finches | Healing Draught, Taming Bell, Calming Incense, Roost Chart | 1, 3, 2, 4 |
  | Saffron Cranes | armor and staff only (War Paint, Bark Hide and Shaman's Mantle until 4.20.61) | 3, 5, 6, 4 |
  | Storm Albatrosses | Spirit Lantern, Swift Sandals, Wind Feathers | 6, 8, 7, 5 |
  | Ash Ravens (4.20.62) | armor and staff only | 8, 10, 9, 7 |

  Each zone has 3 hidden roosts chosen by the world builder (25 tiles or more from roads, gates, bosses and the
  start); a flock uses roost (year + flock) % 3 of its zone. No pack spawns or roams within 10 tiles of a roost.
  When a season ends the flocks fly to their next roost in V formation (8 tiles a second, drawn above the night
  with shadows on the ground); a flock in flight does not trade. The minimap shows a flock within 40 tiles, the
  world map the roosts found this season (or all four after a Roost Chart).
- **Items** (`game/Item`, shop `screen/ShopPanel`):

  | Item | Effect | Most | Price (gold) |
  |---|---|---|---|
  | Healing Draught | Shaman +60% health, army and heroes +30% (key 4) | 5 carried | 40 |
  | Taming Bell | The next 3 creatures defeated join for sure, elites and bosses aside: they always do (key 5) | 3 carried | 40 |
  | Calming Incense | Wild packs ignore the party for 30 s; bosses and packs you hit still fight (key 6) | 3 carried | 40 |
  | Roost Chart | This season's four roosts on the world map | once a season | 60 |
  | Spirit Lantern | Night light around the shaman twice as wide | 1 | 2520 |
  | Swift Sandals | Shaman, army and heroes +6% speed per rank | 3 ranks | 2520, 6440, 16490 |
  | Wind Feathers | The shaman, the army and the heroes fly over water; the sea wind carries them | 1 | 8390 |

  Prices are minutes of play at 4 packs a minute (`tools.BalanceSim gold`): consumables 2 minutes of zone 1
  income, gear rank r 12 minutes of zone 2r income (the Storm Albatrosses' gear 2 ranks up), Wind Feathers 40 minutes
  of zone 6 income. Gear is a pure bonus
  for players who struggle: no creature or boss is made stronger for it.
- **Armor and staff** (4.20.62, the user: "armor for the shaman -> give more health", "staff -> give more strength
  to the shaman", "these new equipements have 20 levels max", "one new armor per zone and one new staff per zone,
  everytime sold by birds"; `game/Equipment`): every flock sells the armor and the staff of the zone it roosts in
  this season (so a Roost Chart is worth a lot); one of each is worn, a later zone's replaces it and starts at level 0.
  Levels 1 to 20 are bought for gold at a camp hut (U, under the camp upgrades). Zone z's piece at level l gives the
  army and the heroes 10% x (z - 1) + 2% + 0.4% x l: +2% for zone 1's at level 0, +100% for zone 10's at level 20,
  a bit more than the zone before's at 20. The armor gives that much health to the army and the heroes and twice it to
  the shaman (+200% at the end); the staff that much damage, and the shaman's own hit grows from the zone before's
  strongest tamed creature's damage (12 in zone 1) to this zone's at level 20: at its last level the shaman hits like
  one creature of the zone's strongest species. A piece costs 30 minutes of its zone's gold, its 20 levels 90 minutes
  in all (each x1.08 the one before):

  | Zone | Armor | Staff | Piece (gold) | Level 1, level 20, all 20 levels (gold) |
  |---|---|---|---|---|
  | 1 | Woven Grass Vest | Willow Stick | 600 | 40, 170, 1 805 |
  | 2 | Bark Jerkin | Thorn Staff | 960 | 65, 270, 2 895 |
  | 3 | Reed Scale Coat | Bogwood Staff | 1 540 | 100, 430, 4 600 |
  | 4 | Sandhide Robe | Sunbleached Staff | 2 460 | 160, 700, 7 390 |
  | 5 | Redstone Mail | Canyon Totem | 3 930 | 260, 1 110, 11 800 |
  | 6 | Wolfpelt Cloak | Stormpeak Staff | 6 290 | 410, 1 780, 18 870 |
  | 7 | Frostweave Mantle | Rime Staff | 10 070 | 660, 2 850, 30 190 |
  | 8 | Crystal Plate | Glimmer Rod | 16 110 | 1 060, 4 560, 48 330 |
  | 9 | Cinder Hauberk | Ember Staff | 25 770 | 1 690, 7 290, 77 310 |
  | 10 | Dragonscale Armor | Dragonbone Staff | 41 230 | 2 700, 11 670, 123 690 |

  The shop shows a piece's effect from level 0 to 20 in percentages, the hut its level and what it gives now
  (the shaman's hit as a share of the zone's strongest creature; numbers only with F10). War Paint, Bark Hide and
  Shaman's Mantle left the shop: a save that had them gets their gold back once when loaded ("The army gear left
  the shop: N gold given back"). A pure bonus like the gear before: no creature or boss is tuned for it.
  Rivals buy them too: a rival walks to a flock roosting in its zone when it has a piece's gold (on paper it buys
  at once; it gives up after 5 minutes on the way), and buys levels at its camp (the cheaper piece first) while
  keeping the gold of its zone's pieces it has not bought yet. Work log: `FEATURE-GEAR.md`.

### The sea, Wind Feathers and the Ashborn Phoenix (Adventure, 3.8.0)

- **Party flight** (Wind Feathers): `World.isBlocked` lets the shaman, the army and the heroes cross water, bog and
  lava (like flying creatures), and they see over it (`World.hasLineOfSight`). Over water they hover with a slow
  bob above a ground shadow (`Unit.hover`); the shaman gets spectral wings. They can land anywhere.
- **Mistral** (`game/Mistral`): over the open sea only (water with no zone), clockwise around the island's centre
  at 2.6 tiles a second, with gusts from x0.6 to x1.4 every 15 to 25 s. It is added to the flying party's movement
  and drawn as white streaks.
- **Islets**: open ground of their biome (the world builder clears their forests and rocks but for a few trees),
  with no spawns; the world map shows them once explored.
- **Shrines** (4.20.16, the user, #27: "i want little structures around the elites spots (same for mini bosses and
  bosses)", "yes add structures"; `game/SpotShrines`): 5 rune stones with gold runes around each elite spot, 6 taller
  stones with orange runes and 2 skull totems around each mini boss (lairs and side gates), 8 pillars with red runes
  and 4 burning braziers around each boss. Decoration only: nothing blocks, a piece whose tile is solid is left out.
- **Thornwood Forest** (zone 2): thinned in 4.20.14 (the user, #21: "put less trees to allow to move more easily"):
  its trees and rocks cover 25 % of its open land instead of 42 % (the other zones 7 to 29 %; `build_report.txt`,
  "Obstacle cover"). `WorldBuilder.thinForest` cuts them after every placement (pines below a noise of 0.61, was
  0.55), so roosts, lairs and elite spots stay where they were; a tree whose cut would open a way past a closed gate
  or an unreachable clearing stays. Cached worlds are rebuilt (`WorldBuilder.VERSION` 9); saves keep their map.
- **Ashborn Phoenix** (`game/Phoenix`, creatures.csv `ashborn_phoenix`, kind `legend`): no zone list, rung, spawn
  pool or gate. Always simulated outside the world's units: perched on an islet for 90 to 180 s, then flying to
  another (far ones preferred) along a curve at 11 tiles a second, flapping and gliding, high in the sky layer
  with a glow, a tail of flames and a ground shadow; it can be seen from the main island when it passes the coast.
  Perched with the shaman within 45 tiles it is a wild unit: it never takes off while fighting (10 s after its last
  hit) and heals in flight. Fire breath (the dragon's), a flame nova (the 4 nearest enemies, half its damage and a
  burn, every 8 s), and one rebirth per fight: at 0 health it bursts into flames and comes back at half health. It
  comes back 5 minutes after its death on another islet, never stronger. Health x0.98 and damage x0.9 of the Ember
  Dragon since 3.8.1 (wild power x0.89, x1.09 counting the rebirth, in the power of 4.0.0; x1.3 and x1.2 in 3.8.0, which no army beat), twice its rewards; its army copy always joins, its hero
  comes after 3 defeats. Boss health bar, a flame dot on the minimap when near, listed in the bestiary (Legend)
  once seen. Its timer and islet are kept in the run (`run.phoenix`, `run.phoenixIslet`).

### Bot shamans (Adventure, 4.3.0 and 4.4.0)

Up to five rival shamans share every Adventure save (`game/bots`), one per personality: 0 to 5, chosen with the save (3 in saves made before 4.7.0). They play by the player's rules: they start at level
1, hunt, tame, level up, buy camp ranks, deploy heroes, fight the zone bosses and travel through the gates. You can
meet them anywhere.

- **Where they start** (4.6.0): in zone 1 where the mice live (the first fifth of the zone's road, 15 to 45 tiles from
  the camp), never at the camp; a bot that never attacks on sight (Kind, Vengeful, Mercenary, Honorable) may first
  appear in zones 2 to N instead (one chance in two; N is chosen on the rivals screen of a new game, from 1 = every rival starts with you to 9, 5 by default and on older saves, 4.10.0), geared for that zone: its entry level, the camp ranks of 20
  minutes of the zone before, a hero of each zone before (up to 5), a full army of the zone's weakest species, some
  gold and 2 potions; its earlier bosses stay unbeaten, so no gate opens for it. A Traitor always starts in zone 1
  from zero, like you. After a death a bot comes back the same way in the zone of its furthest waystone, on a
  tile it can walk to the waystone from (5.4.15: one respawn in 60 in zone 6 landed in a closed ring of rocks, for good).
- **Pace** (4.6.1, retuned in 4.9.0): far from you a bot farms the strongest species of its zone whose whole pack is
  worth at most 1.4 times its power (80% before 4.9.0, which left bots on rats and bee swarms while a player passed
  90K power), and 8 kills of a species unlock its hero there too. It climbs the zone 1 ladder to beetles (about 50K
  power at 15 minutes) and moles (about 200K at 20 minutes), then tries the Rat King at 45-50% odds: in a 25-minute
  test one of three bots beat it and went on to zone 2.
- **Sides:** the player is team 0, the wild creatures team 1, the bots teams 2 to 6. The wild creatures attack every
  shaman. Shamans fight each other only when `bots.Diplomacy` marks them hostile: a hit on another shaman's side
  makes both hostile for 25 s (self-defence). Bots fight each other the same way.
- **Personalities** (`bots.Personality`, rules in `bots.Diplomacy`, 4.4.0). The player picks 0 to 5 of them when creating
  a save ("Your rivals", 3 preselected at random, saved as `bots.count`); older saves keep 3. The debug Bots tab shows
  3 bots a page ("Bots 4-5 >" turns the page). A bot notices another shaman (the
  player or a bot) within 20 tiles:
  - **Kind:** never starts a fight and offers alliances (bots too). Attacked, it says so, flees and avoids its
    attacker for 4 minutes, and refuses its offers meanwhile. Far from you (4.6.3), a Kind bot that is caught does not
    fight: it escapes to its nearest camp and loses a quarter of its army; the attack ends and the attacker leaves it
    alone 4 minutes (a Vengeful grudge stays).
  - **Traitor:** attacks a shaman whose total power (shaman × health, army and heroes) is under 90% of its own, or
    whose shaman is under 40% health. Under half the other's power it offers an alliance, and breaks it once 1.5
    times stronger.
  - **Honorable:** never attacks a lower level shaman. Half the time it challenges an equal or higher level one it
    can face (at least 70% of its power; never a Kind bot): "I challenge you!", then the fight 3 s later. It never
    breaks a truce (a pending challenge is dropped when allied) and refuses Traitors and whoever attacked it.
  - **Vengeful:** ignores everyone until hit, then holds a grudge until one of them falls, and hunts its enemy
    across the map (on paper too).
  - **Mercenary:** offers its sword ("Need a sword? 63 gold."): hired for 5 minutes for 3 minutes of its zone's gold
    income (+5% per level). A rich bot at war hires a mercenary close by, or takes it over by paying half again (checked every second, 4.6.2).
    The player can give it a job (4.9.0): guard him, or hunt a rival named in the talk panel. It takes the hunt only
    if that rival is weaker than itself ("Too strong for me"), then chases it for its 5 minutes, near or on paper,
    and says "Job done." when it falls: the contract then ends at once, it is no longer your ally (neutral; 4.20.9,
    the user, #9; it used to stay an ally for the rest of the 5 minutes).
  - Allies (alliances last 5 minutes) never fight; a stray hit between allies is forgiven. Non-Kind allies and hired
    mercenaries share their partner's enemies. A bot allied with the player follows him (within 40 tiles), helps
    against what attacks near him and goes back to its own goals in between.
- **Your order** ([R] or the HUD button, 4.4.1): by default your shaman, army and heroes ignore every bot, even one
  that attacks you; "Attack rivals" makes them fight the non-allied bots within 12 tiles. A challenge turns it on.
- **Talk** ([T] within 5 tiles of a bot shaman, `screen/TalkPanel`; the game is paused): its personality, level,
  power against yours and relation, its answer, and the buttons offer / accept an alliance, hire (Mercenary, with its job: guard you or hunt a rival),
  end the alliance, challenge (the fight starts at once). The name tag shows the relation (ally, hired, offers an
  alliance, hostile, grudge, avoids you, challenging you) and "[T] Talk" when in reach. Bots say their lines in speech
  bubbles above their names (4.5.0).
- **News, markers and leaderboard** (4.5.0): news lines above the minimap (a bot beats a boss, reaches a zone or
  every 5th level, defeats a shaman or falls to you; alliances, hires, attacks, challenges and grudges about you);
  rivals in sight on the minimap in their colour (ringed green for an ally, red when hostile) and at their last seen
  place on the world map with their name and level (4.8.1: a full dot while in sight; out of sight a hollow, faded
  ring with the level they had and how long ago, "Tamsin Lv 2, seen 3 min ago", since they keep moving); the leaderboard ([L] or the pause menu; at a camp hut, elsewhere only while the debug mode is in use, F12 or F10, since 5.2.7, the user, #47; debug mode only from 4.20.1, #22) ranks you and the rivals
  by bosses beaten, level and power (each rival in its own colour, as on the map and over its head, 4.20.4, #14),
  with kills (of all runs: a death keeps them, 4.14.0), rivals beaten, deaths and
  relation.
- **Menus** (4.20.32, the user, #36: "make all menu transparent"): every menu over the game is see-through, with no dark backdrop: pause,
  controls, achievements, camp upgrades, heroes, bestiary, shop, talk, leaderboard, run summary and debug panel (`Ui.PANEL_SEE`;
  only the bestiary and the leaderboard before, 4.14.0). One menu at a time. They hide the HUD (stats, minimap, news, abilities,
  boss bar) while open (the hero panel and the bestiary since 4.20.3, the user, #23); the debug panel hides only what is under it. The
  save and camp screens keep their own background, and the world map its dark one. The heroes, bestiary and leaderboard
  (5.2.9, the user: "the screen is darker everywhere... not good") keep their gold border but darken only behind their texts
  (`Ui.frame`, `Ui.strip`): title and tabs, headers and rows or cards, footer; the game is clear in the rest.
- **Shaman against shaman:** a shaman killed by another one is a normal death (the player's run ends; a bot comes
  back like after any death). Grudges, alliances, challenges and contracts around a fallen shaman end. Two far bots
  at war that meet fight on paper: the winner (odds a² / (a² + b²) of their powers) loses 40% of its army.
- **Near the player** (within 24 tiles, 48 before 4.9.0) a bot is a real unit with its army, driven by `bots.BotBrain` every 0.4 s:
  1. survive: potion, or retreat to its camp when its health is low or the enemies close by outweigh its army
     (4.18.0: not in an elite, mini boss or boss fight it chose at fair odds while its army stands: it fights it out);
  2. avoid an aggressive pack it cannot beat before it is noticed;
  3. stay in a fight it started; 5.4.16: not a fight that hurts nobody (its foe neither takes nor deals damage) for 20 s: that foe is
     out of reach (a wild bear across a thin rock wall held two rivals about 60 game hours), it leaves it alone for 2 minutes; since
     5.4.18 a foe never hurt for 20 s is left even when it hits back (a wild Harpy, ranged, shot a rival's army over a thin rock wall
     in zone 6 for 27 game hours), and a pack it hunts is left alone for 2 minutes when it stands by it 20 s with no fight (a Troll in a
     walled pocket held a rival 33 game hours, "hunting Troll"); the hunt then skips packs left alone;
  4. camp: buy ranks and deploy heroes at its nearest camp; 4b (4.20.62): armor and staff at a flock roosting in its zone;
  5. boss: go to its zone boss when strong enough; then (4.16.0) a mini boss of its zone at its side gate or lair
     when its odds are fair (its boss not beaten yet, or a mini boss hero still locked, 5 minutes after the last);
     then (4.17.0) an elite of its zone at its elite spot while that elite's hero is locked, at fair odds (the one
     it has beaten least; back later when the spot is empty, or (4.18.1) 5 minutes later when packs it keeps away
     from block every way there for a minute); 4.20.63 (the user: « bosses and mini bosses already spawns after
     10 seconds; elites no. Elites must me found at their altar or during night »): at an empty lair or altar it waits
     (the guard appears beside a live shaman once back), leaves and comes back when the guard is back in over 15 s,
     and gives up for 2 minutes after a minute with nothing; until 4.20.62 it settled the fight on paper after 20 s;
     elites it also meets roaming at night;
  6. travel to the next zone once its boss is beaten and (4.16.0) it beats the next zone's entrance packs (its
     weakest species at a fight ratio of 0.7, Rally and War Cry counted); until then it fights its zone's boss again
     every 5 minutes at fair odds, for one more copy each time; with nothing it can farm in its zone (back at a
     waystone without the copies) it walks back through open gates to the zone before (the user's #20);
  7. rest until its health comes back;
  8. hunt the best pack its army beats easily (the packs around it count), or alone the small packs its shaman
     beats; an elite of its zone at fair odds (4.16.0), whatever the fight ratio, with its army 80% healthy;
  9. roam (near its camp while it has no army).
  Its odds at a mini boss or boss (4.20.53, the user: « Fix it »): the debug panel's win chance (`BalanceSim.winChance`, 32 fights) of its
  shaman, creatures and heroes as they are, their health now, against the guard and the escort it spawns with, kept 15 s, its draws always
  from the same seed (asked again with fresh draws, a bot waiting below 45% went at its first lucky answer). Fair odds: 45%, or
  1/3 after 20 minutes in the zone once its power stops growing. Before, the paper formula below: AF's live bots took Elder Stag fights at
  45-60% and won 17% of them (82 fights), Rat King fights at 25-45% (the 20-minute rule) and won 9% (44); replayed from each fight's setup,
  the win chance said 12 / 29 / 39 / 50 / 69 / 90% where 8 / 20 / 36 / 49 / 79 / 95% were won (773 fights). Live run AG (fresh draws): fights the
  bots put at 45-60% won 52% (37% before), Elder Stag 49% (17%), all guard fights 62% (51%), zone 3 reached at a median 405 minutes (443); Rat
  King fights put at 45-60% only 35%, hence the seed. With it (run AH): 45-60% won 55%, the Rat King 62%; all guard fights 64%, zone 2 at 206
  minutes. Rat King fights taken at 25-45% after 20 minutes are still won about 1 in 10: the sim's luck is too wide for it (live, the stronger
  side wins more surely). Elites and far bots keep the formula.
  It uses War Cry, Rally and Spirit Bolt like the player, and path finding around lakes and cliffs. Its zone is the
  one it earned (4.18.2: its start zone or the zone after the furthest boss it beat): past an open side gate into a
  zone further on (fleeing a mini boss, say) it still plays its own zone and walks back to it (logged "strays into
  zone N"; the player's side gates are unchanged). 5.4.13 (GitHub #51): it walks back first, by the shortest way to 3
  tiles inside one of its own zones (often the side gate it came by); its paths never cross a zone it has not earned
  (but the one it strayed into, to leave it), it takes no road from there and hunts nothing across the border. Before,
  the road (one chain of route gates) took a rival at the zone 1-3 side gate back to zone 1 through zones 3 and 2, and
  it hunted there on the way. A rival allied to the player still follows the player anywhere.
- **Full reality** (4.11.0): a toggle on the rivals screen of a new game ("Rivals far from you: played on paper /
  full reality", `bots.alwaysReal`, off on older saves) keeps every rival a live unit everywhere. The world then runs
  around each live shaman as it does around the player (`World.centres`: one grid window per centre in `SpatialGrid`,
  packs, bosses and map regions spawned around each, same density). Heavier for the PC. The user (2026-12-17): « the
  real mode is fully simulated and rivals must do everything the player does »: live rivals walk to flocks and camps
  and fight every guard live (4.20.63; a rival that plays live also waits for its unit in a game's first second instead
  of playing it on paper, where it took boss and elite fights); they still know where roosts, lairs and altars are (the user: « You can keep the
  fact that rivals knows everything »). Rivals on paper (the default mode, far from you) buy and fight at once.
- **Live brain** (4.11.0): it picks packs whose fight ratio (their total health × damage per second over its own,
  current health) is at most 0.6 (4.11.1, was 0.4; 0.65 for a calm passive pack alone), and walks along the road to
  the grounds of stronger species (4.20.64: a weak pack more than 15 tiles from those grounds is not hunted, wherever
  the shaman stands, and the pack it goes for is kept up to 32 tiles off: rivals no longer flip between "hunting" and
  "heading to the grounds" every 0.4 s); alone it kites melee packs slower than itself (only then); it runs away along the
  open direction away from every hostile unit nearby (`BotBrain.escapePoint`) and dashes when caught; it rests while
  its army is under 60% until Rally brings it to 75%.
- **Live bots grow like paper bots** (4.11.1): its shaman stands just behind its creatures, half a tile beyond its
  reach from the foe they fight (it stood 2.5 tiles back, and its rear ranks never reached the fight), and steps
  behind them when hit hard; prey is the fight worth the most (captures and experience, not the pack's power);
  out of a fight it slows down for creatures that trail behind and waits for them before a calm pack; it keeps
  wide of packs it would not beat easily and of aggressive packs a quick fight estimate (`FightSim`) says it loses
  to; it walks back to its camp for new heroes; it buys War Cry early; two live rivals settle a war when one army
  falls (`Diplomacy.beaten`). Measured over 96 bots and 30 game minutes: about the paper pace (geometric mean
  over 15-30 minutes 19.5K against 18.2K; ahead at 10-20 minutes, about level at 25-30), Rat King wins from 26 minutes.
- **Walking far** (4.14.1): its path search sees 40 tiles around it, so a goal over 20 tiles away is walked to along
  the zone's road when that is at most 1.3 times the straight way, or once it got no closer walking straight for
  10 s (bots used to stand against the walls of zones 3 and 4 for up to an hour). Its nearest camp counts along the
  road, and travelling ends on the next zone's entrance tile (it used to stop on the near side of the border).
  Standing still 10 s more on the road (within 6 tiles), it searches a path over the area around it and its goal
  (80 tiles around both, at most 200 from it) and follows it while the goal is over 20 tiles away (4.14.2: a bot in
  a pocket of zone 3 stood 4 hours 76 tiles from its camp; the way out was 310 tiles long). No way there, it searches
  again with 300 tiles around both, however far (4.20.21: the Goblin Chief stands behind a lake, 458 tiles to walk for
  71 straight, and bots stood on the shores of zone 2 a third of their time there; under 30 ms a search).
- **Far from the player** (beyond 32 tiles) a bot is simulated on paper (`BotShaman.farUpdate`): 0.9 packs a minute
  (4.11.0, was 3.2: about a human's pace, 40-90K power at 30 minutes)
  of the best species of its zone it beats at a fight ratio of at most 0.7 (each creature falls with half the
  fight's health cost), with their xp, essence, gold and captures, camp purchases, and special
  fights (4.16.0) at the win odds the live fights showed: Φ(z(target) + ln(power / reference power) / 0.5), so
  the target at the reference power and a smooth climb around it; the reference is the simulator's setup (a full army
  of the zone's strongest species, plus the elite heroes at a mini boss, the elite and mini boss heroes at the
  boss), the target the win rate measured in the simulator (creatures.csv column `win`, every mini boss and
  boss since 4.20.29), else the kind's first one (elite 1/2). It meets an elite as often as a player sees one
  (about every 6 minutes) and fights a mini boss when it wants one, taking each when the odds pass 45%, or 25% after
  20 minutes in the zone once its power stops growing. A won elite or mini boss fight costs 0.8 - 0.6 × odds of its
  army, a won boss fight 70%; a lost one is a death. Its pack fights count its shaman's abilities as a live fight has
  them (4.13.0): Rally (+25% health) and, once bought, War Cry over a 7 s fight (x1.69 damage). It goes on to the next zone once its
  boss is beaten, from one level under the next zone's entry level (two under once its army is full again).
  Live bots, 48 of them in the final setup of 4.20.21: zone 1 done at a median 60 game minutes, both bosses of zones 1-2
  beaten at a median 102 (39 of 48 within 2 hours, 47 by 140 minutes), zone 3 entered at a median 122; 4.20.20: zone 1 at 218,
  no Alpha Fox beaten in 240. Since the healing in combat of 4.20.29 both bosses take a median 142 (4.20.31, 13 of 48 within
  2 hours), kept so by the user (« Keep them hard »). `gawk -v zone=2 -f tools/bench/steps.awk <logs>` prints the median minute of each step in a zone.
  Measured over 48 paper bots (4.13.0): all reach zone 5 by 200 game minutes, median 153; median minutes per
  zone 39 / 51 / 27 / 26 for zones 1-4 (zone 2: a level-5 plateau on Forest Sprites before Goblin Archers). It wanders over its zone while it farms, so it can be met
  anywhere there. Work log of the live bots (tests, what worked, what failed, ideas): `FEATURE-LIVE-BOTS.md`.
- **Shared world:** the first defeat of a boss by anyone opens its gates for everyone. The player's own rewards
  (hero, waystone, hut) still need his own defeat.
- **Death:** a bot follows the player's rules. It comes back after 10 s (4.14.1, was 60) at its furthest waystone, at its own level
  (4.14.0: a death keeps it; that zone's entry level if higher), with its starting companions only (in zone 1 the species of its level, past zone 1 the zone before's strongest; 4.20.56 and 4.20.57, #19 and #20: a full army
  past zone 1 from 4.13.1), and farms there, or walks back to the zone before while it cannot (4.16.0); it keeps its essence, camp ranks and heroes.
- **Drawing:** the shaman sprite with a ring and health bar in the bot's colour, a name tag with its level, and its
  army's rings and bars in the same colour.
- **Saved** in the slot under `bot.N.*` keys (name, personality, level, xp, zone, position, essence, gold, potions,
  ranks, hero kills, deployed heroes, army, beaten bosses, stats, armor and staff `bot.N.gear.*` since 4.20.62), every 10 s and at the end of a run.
- `-Djn.bots=false` (or the debug Bots tab) turns them off for the next run. `-Djn.botPersonalities=TRAITOR,KIND,...`
  forces the personalities of new bots (tests); the debug Bots tab also cycles a bot's personality and allies it.

### Achievements (4.8.0)

21 achievements, earned once for the whole game across every save slot (`game/Achievements`, kept in the saves
folder as `achievements.properties` with the date each was earned). Unlocking one shows a banner and a gold news
line; the **Achievements** button on the title screen and in the pause menu opens the list (`AchievementsPanel`,
gold star and date when earned). Progress already made in a save counts as soon as it is loaded.

| Group | Achievements |
|---|---|
| Rival shamans | Dangerous friends (ally with a Traitor), Saw it coming (a Traitor ally betrays you), Sword for hire (hire a Mercenary), Rival down (defeat a rival), Last shaman standing (defeat every rival of a save at least once), Honour satisfied (beat an Honorable shaman in its own challenge) |
| Progress | First blood (first zone boss), Lord of the ten lands (every zone boss of a save), Halfway there (zone 5), The far end (zone 10), Beast tamer (100 tamed in a save), Naturalist (every species), Hall of heroes (10 heroes in a save), Legend of its kind (a hero at level 100, 4.20.59), Ashes to ashes (the Ashborn Phoenix), Dragonslayer (the Ember Dragon) |
| Feats | First to the boss (a zone boss before any rival), No heroes needed (a zone boss with no hero in your army), Lone shaman (level 10 in a save with no rivals), Golden paws (10 000 gold at once), Race against the clock (the Ember Dragon before a rival who started in zone 5 or further, 4.9.0) |

### Balance targets

Work log of the difficulty rework (new ladder, real-play targets, tests, from 4.15.0): `FEATURE-DIFFICULTY.md`.
Handoff (elite spots and the side gate leak: done; the power rule and hand tuning: 4.19.0): `HANDOFF-SPOTS-SIDE-GATE.md`.

Checked and tuned with `tools/BalanceSim` (full tables in [MECHANICS.md](MECHANICS.md)). Since 4.20.0 zones 1-2 are
the user's **sandbox** (tuned by hand in the debug panel's Tune tab) and the tune gives zones 3-10 the same win rates,
at the same place in a zone, zones 1 and 2 averaged (MECHANICS, "Hand tuning"); regular species and elites fight in
the wild like their army copy (4.19.0, the user, #30 and #32), elites were never stronger than their zone's best species from 4.20.0 to 4.20.54 (the user; since 4.20.55 they may be, the user: « You can make elites stronger than the best species »). The shaman is at the level expected there, with the Vitality and Leadership that 20
minutes of essence buy: in the zone before for its species, at the zone's end for its specials (Leadership 3 in zone 1 to 20 in zones 9-10 since 4.20.55, 7 in zone 10 before). Special fights carry the luck measured on live bots (MECHANICS, "Luck and the simulator"),
so a target is a win rate, not the edge of a cliff. Zones 1-2 as of 4.20.21 (the user: « fine tune the zones 1 and 2 ...
bots do it in less than 2 hours »: mini bosses x0.6, bosses x0.56, smaller packs, more Moles, Beetles and Stags), zones 3-10 as
of 4.20.0, still tuned to the sandbox of that time. Zones 1-2 are out of date here: their normal species are x3 each since
4.20.36, and since 4.20.39 their elites lose only to the Rabbit and up (the Wildcat in zone 2), their mini bosses and bosses only to about a full army of
Moles (Stags in zone 2), the user: see MECHANICS, "Zones 1-2: who can beat...". Heroes reach x9 strength at level 100 since 4.20.43 (at level 20 since 4.20.38; x2.83 in this table). Packs have 1 to 6 creatures since 4.20.37, and up to 10 in zones 1-2 since 4.20.48 (3-8 in zones 1-2 and 8-10 past them in this table):

**Since 5.4.17: a 24-hour game, an easy start, every zone harder** (the user, asked why zone 1 was the slowest zone, then easier: « It
should be harder and harder », « And the start easy », "I want 24h to reach dragpn and kill it, adapt the curve", "you can tune anything, the
only constraint is 24h for reaching dragon and zones harder and harder. The old constraints are gone"). The pace is measured on live rivals (3 a
game, from zone 1, at x64 with `-Djn.autopilot` and `-Djn.botsMode=real`, until all three beat the dragon): the minutes between a rival's first defeats of two zone bosses. Before
(5.4.16, 9 rivals): 190, 118, 104, 59, 41, 72, 55, 55, 21, 40, the dragon at 11-16 hours: zone 1 the slowest because a rival starts it with
nothing, and later zones skipped through on carried power (an army of 30 climbs any ladder by taming small packs, plus heroes and boss copies).
Two knobs, every zone its own: the step between species (`Progression.ZONE_STEPS`, x1.6 in zone 1 to x3.9 in zone 10: a small army climbs zone 1
fast) and the wild power of the zone's elites, mini bosses and boss (`AnimalType.GUARD_POWER`, x0.05 in zone 1 to x4.9; their copies and heroes
unchanged). Target: 30, 55, 95, 105, 120, 145, 175, 205, 240, 270 minutes (24 hours). Zone 3 cannot go much under 90: a hero of an elite or a
mini boss takes 3 kills, each guard back a few minutes later, and rivals hunt zone 2's after its boss. Measured on 12 new games (36 rivals):
**30, 54, 93, 101, 129, 164, 210, 216, 254, 288 minutes; 34 beat the dragon, at 19 to 31 hours, 24.6 in the middle**; the two others
froze in an endless fight in zone 6 (a bot trap also seen before 5.4.17, not the pace; fixed in 5.4.18: on the same seeds 36 of
36 beat the dragon, at 18 to 30 hours, 23.6 in the middle). One set of 12 games moves a zone about +-20 %:
slightly lower values in zones 5-10 gave 22.8 and 20.5 hours, with zones 8-10 out of order. A guard much past x5 is out of reach: rivals at their ceiling (army 30, level
38-43) never beat it (x10 in zone 5, x19 in zone 9, and two rivals 21 hours at the dragon at x4.8). `BalanceSim tune` and `tuneguards` work without
the pace (the game adds it on top), so a tune keeps the curve; the report's targets are measured without it, its first defeats with it: the
reference army wins the guards of zones 1-3 86-100 %, of zone 4 23-47 %, from zone 5 0-3 % (rivals grow past it). Zone 2 stays the deadliest
zone (about 1.5 rival deaths each, 1.7 in 5.4.16): shamans arrive under-levelled; its Boars and Stags come in packs of 3-7 (5-10 before). Work
log: `FEATURE-DIFFICULTY.md`, Goal 3. The older paragraphs below describe the odds before the pace.

**Since 4.20.52** (the user: zones 3-10 « x4 a species, packs 1-10 », then « Army limit 12 »; `BalanceSim tune` then report, no heroes unless
said): the army of the species before wins on average 38% in zone 1, 46% in zone 2, **48-60% in zones 3-10** (37-88% a species; 83-90% in
4.20.51). First defeats: mini bosses 34-46% (targets 41-44%), bosses 23-32% (24%), the Ember Dragon 24%. A zone's entrance: the army alone 44-53%
(100% before), with a boss copy and the heroes 100%. Shaman and lone hero at hero level 100: 49-78% (49-86% in zones 1-2).

**Since 4.20.54** (the user: « fine tune up to zone 5 accordingly to the odds in zone 1 and 2 »; `BalanceSim steps 3 5`, then `tune`): zones 3-5
x5.63, x5.30, x5.27 a species (x4 before). The army of the species before wins on average **44% in zone 3, 39% in zone 4, 40% in zone 5** (29-56% a
species; 53%, 49%, 54% at x4; zones 1-2 38% and 46%, 24-55% a species). First defeats there: mini bosses 39-51%, bosses 16-26%; elites as before (the
weakest species' army 1-6%); entrances: the army alone 44-48%, with a copy and the heroes 100%. Zones 6-10 as in 4.20.52. Rivals on paper
(BotClimb3) need 1-3 more levels on 24 of 74 steps of zones 3-10 (12 in 4.20.52), all the new ones in zones 3-5. Live bots (run AH, 600 minutes)
are slower in zone 3 than in zones 1-2: from level 10 at its entrance they reach 12.5 in 180 minutes (14.1 at x4), 2 of 24 got to zone 4 (13 of
24 at x4); at x4 they already spent about 210 minutes in zone 3, like in zones 1 and 2.

**Since 4.20.55** (the user: « the same odds », armies of « at most 30 » by zone 10 « (linear progression for army count) », « less than x4 between
every species », « Reintroduce leadership », then « You can make elites stronger than the best species »; `BalanceSim tune`): x3 between every
species of zones 3-10, a zone's weakest too; armies of 12, 15, 17, 20, 22, 25, 27 and 30 at the entrances of zones 3-10 (Leadership, 20 ranks).
The army of the species before wins packs 35% in zone 1, 44% in zone 2, **77%, 85%, 94% in zones 3-5 and 99-100% in zones 6-10** (a full army may beat
the next species easily, as the user accepted). First defeats: mini bosses 36-48% (targets 44-45%), bosses 18-25% (24%), the Ember Dragon 19%.
Elites are 0.4 to 7.1 times their zone's best species: the weakest species' army wins 0-3%, the strongest's 100%. Entrances: the army alone
71-100%, with a boss copy and the heroes 100%. Shaman and lone hero at hero level 100: 17-55%, the Ember Dragon 3%. Rivals on paper (BotClimb55,
each zone's Leadership) need 2 more levels on 1 of 74 steps (24 in 4.20.54). Live bots (run AI, 24 bots, 600 minutes): zone 1 in 196 minutes,
zone 2 in 214, **zone 3 in 127** (23 of 24 left it; 2 in 4.20.54), level 13.3 after 90 minutes in zone 3 (11.0), 60 fps throughout. Paper bots
(run PZ, 48 bots, once the guards' `win` column, untouched since 4.20.30, was rewritten): zones 1-2 in 193 and 130 minutes, zone 3 in 209 (37 of
48 left it; 2 of 48 with the old column).

**Since 4.20.57** (the user, #20 « don't make shaman start with full army when zone > 1 »): a waystone start and a rival's
death past zone 1 give the Companions only. Live bots (run AJ, 24 bots, 600 minutes) keep 4.20.55's pace: zone 1 in 192 minutes, zone 2 in 209,
zone 3 in 132 (23 of 24 left it), 157 deaths (143); back at a waystone, the army is full again after 0.5 minute (0.3): the Companions tame the
zone's weakest species. Paper bots (run QA, 48 bots) need 2.7-4.5 minutes (0.3): zones 1-2 in 204 and 139 minutes (193, 130), zone 3 in 203,
30 of 48 left it (37). The table below is older:

| Fight | Army | Zones 1-2 (the sandbox) | Zones 3-10: target | Zones 3-10: result |
|---|---|---|---|---|
| A species inside its zone | The species just below | zone 1 90-100%, zone 2 100% | 68-85% | 100%: packs of 10 cannot hold against armies of 20-51 (the user: « Leave them easier ») |
| An elite | A full army of the zone's **weakest** species, no heroes | 86-99% | 88-100% | 96-100% (elites at their zone's best species) |
| Same | A full army of the zone's strongest species | 100% | - | 100% |
| A mini boss, first defeat | The strongest species + the zone's elite heroes | 83-92% (24-34% in 4.20.0) | 33-35% | 28-45% |
| The zone boss, first defeat | + the zone's elite and mini boss heroes (the strongest 5) | 73-74% (18-24% in 4.20.0) | 23% | 19-27% |
| The next zone's weakest species | The boss fight's setup + one boss copy | zone 2: 100% | 100% | 100%; without the copy 100%, the army alone 85-100% |
| Boss or mini boss again | + 3 of its copies and its hero | 97-100% | - | 61-98% (copies stack, the user keeps it) |
| Boss or mini boss | The shaman and one hero alone, at hero level 20 | mini bosses 31-64%, bosses 20-25%; a hero just unlocked (level 0): 4-13% and 0-1% | never (2% or less) | mini bosses 0-4%, bosses 0-11% |

Bosses and mini bosses fight the nearest creature like every species (4.20.12, the user, #29; until 4.20.11 they went for
the weakest first, so a win cost most of the zone's strongest species). With the weakest-first rule gone the zone 1-2
bosses got harder in the simulator (Rat King 18% -> 12%, Alpha Fox 24% -> 16%; `build/sim/report-4.20.12.log`).
After a fight, farm the zone's strongest species back before the next one. Elites are half to once the zone's strongest species as army copies
(4.20.0; 2 to 4 times before), mini bosses 10 and 14 times it, the boss 3 times its strongest mini boss
(zones 1-2 since 4.20.21: 1.4 to 1.9 times); in the wild
mini bosses and bosses are much stronger (x8 / x10 health, then tuned; elites are their copy since 4.19.0) and never
grow after a defeat. Regular heroes, potions and items are not in these numbers.

## The world

### Streaming

- The world is split into 64x64-tile **regions**, each a DEFLATE-compressed file (ground, decor, obstacle and
  zone layers). Regions around the camera load in a background thread (synchronous read on a miss), with an LRU
  cache of 160 regions (~2.6 MB). Missing region files are open sea.
- Only a 160x160-tile window around the shaman is simulated (`SpatialGrid` window); units outside are frozen.
- `OpenWorldSpawner` keeps 18 packs (225 creatures at most) in a 24-42 tile ring around the shaman, from the
  spawn table of the zone under each spot; calm packs farther than 55 tiles are removed; a boss appears when the
  shaman is within 45 tiles of its arena and resets past 70; side gate mini bosses do the same around their spot.
- The world map (M) is drawn from a pre-rendered `overview.png`.

### World from a picture

`world/WorldBuilder` turns a flat color-coded picture into the streamed world. The game ships
`src/main/resources/maps/world.png`; a `world.png` placed in `<user home>/.myapp/jeuNerveux/maps/` overrides it
(no rebuild of the game needed). `GEMINI_MAP_PROMPT.md` has a ready-made prompt to get such a picture from Gemini.
The world map editor (5.3.0, `.\gradlew.bat :editors:worldMap`, see "Editors") paints it with the colours below and runs
this builder on it (Check: zones, gates, bosses, the road time of each zone, and the world's preview).

| Color | Meaning |
|---|---|
| `#2F6FD6` | Sea and lakes |
| `#000000` | Walls between zones |
| `#FF00FF` | Route gates (zone N to N+1, opened by zone N's boss) |
| `#00FFFF` | Side gates (two other zones that touch, opened by a mini boss) |
| `#FFFFFF` | Road |
| `#FFFF00` | Start |
| `#FF0000` | Boss arenas (the last one is the dragon) |
| `#7CCB5A` `#1F6B2A` `#5E6B2E` `#E6CF7A` `#C8743A` `#8C8C8C` `#A9D6E5` `#8E44AD` `#4D4D57` `#8B1E1E` | Biomes 1 to 10 |

- **Zones are the land areas between walls**; the color only picks the biome. Their order is the chain of
  magenta route gates from the start (cyan side gates do not count); the last zone holds the Ember Dragon. Each
  side gate gets a mini boss spot about 12 tiles inside its lower zone. Land that no gate reaches and that is
  smaller than a quarter of a zone is an **islet**: no zone, no spawns, open ground of its own biome (big ones are
  listed as islands in `world.properties`). Gate tiles carry 64 + their gate id in the region zone layer. Worlds with more or fewer zones (2 to 16) stretch the
  10 creature tiers over their zones.
- The map is scaled so that the median zone road is **540 tiles = 2 minutes of running**; the build report gives
  the time of every zone.
- Walls are thinned to a continuous band, roads re-drawn 3 tiles wide, gates placed where the road crosses a wall,
  borders made organic, each biome dressed in its own style (trees, cacti, mesas, ice, crystals, lava...).
- Pictures drawn by an AI are cleaned first: small black specks (zone names, color codes) become land, walls that
  stop just short of the coast or of another wall are extended to it, two big areas of different biome colors
  touching without a black line are split by a wall, and a road crossing a wall without a gate gets one there.
- Safety: holes where two zones touch are sealed, unreachable zones get a carved gated passage, unreachable
  pockets are filled. `road.txt` (road from start to dragon) and `build_report.txt` are written next to the world.
- Merchant roosts: 3 per zone (`zone.<z>.roost.<k>`), walkable clearings 25 tiles or more from the roads, gates,
  bosses, mini bosses and the start (less when a zone has no room), 40 tiles apart, cleared to a radius of 4.
- A built world has two ids: `sourceHash` (picture and `WorldBuilder.VERSION`: the cache is rebuilt when it
  changes) and `layoutHash` (picture and `WorldBuilder.LAYOUT_VERSION`, bumped only when tiles, zones or gates
  change): a save's explored map and opened side gates follow the layout id.

Check a picture without the game:

```powershell
& "$env:JAVA_HOME\bin\java" -cp "build\classes\java\main;build\resources\main" com.example.app.world.WorldBuilder my_world.png build\world-test
```

`java tools/AdaptMap.java` (run from the project root, no build needed) remakes the shipped `world.png` from Gemini's
picture `docs/maps/gemini_world_v2.jpg`: palette snap, labels erased, regions merged and recoloured in route order,
clean walls, route and side gates, roads redrawn from hand-picked waypoints (about 300 px per zone), start and boss
dots. The picture before 3.6.0 is kept as `docs/maps/world_v3.png`, a copy of the current one as
`docs/maps/world_v4.png` and the world built from it (the overview, 1 pixel = 3 tiles) as
`docs/maps/world_v4_world.png`. `docs/maps/world_v2_legacy_world.png` is the world built from the same picture
with its side gates as walls (what a builder from before 3.6.0 makes of it).

`tools.SampleWorldImage <out.png> [seed]` draws the default picture (irregular island, 10 zones along an inward
spiral, meandering roads, lakes).

### Classic maps

The title screen and the Endless arena still use the text map format: one line per row, tiles separated by spaces, each
tile `layer0:layer1:layer2` (ids from `tile/Tiles`, properties in `tile/TileRegistry`: 41 tiles, which ones block and
which are liquids). The tile map editor (`.\gradlew.bat :editors:tileMaps`, see "Editors") edits them in
`src/main/resources/maps/`. A map of the same name in `<user home>/.myapp/jeuNerveux/maps/` still takes priority (the map
editor that was inside the game until 5.3.3 saved there).

## Architecture

Gradle modules (since 5.1.1; the Swing game retired in 5.4.0, the user: "As long as the built game hasn't swing in it its
fine"):
- `core/`: the game's rules (world, creatures, rivals, modes, map, and the renderers that draw through `core.Gfx`), and
  since 5.2.3 the menus, screens and HUD (`screen/App` is the game), compiled with Java's base module only.
- `desktop-gdx/`: the game on libGDX for Windows, Linux and macOS (package `com.example.app.gdx`, 5.2.0): window, drawing,
  keys and mouse, music, F11 fullscreen, PNG files. It also compiles with Java's base module only, and `gameJar` checks
  the jar (below). Its sprites come from an atlas baked at build time (5.2.4).
- `art/` (5.4.0): the sprite code, which draws every creature, the shaman, the sky's birds and the tiles with Java AWT, and the
  AWT dev tools. Build time only: `desktop-gdx`'s `bakeAtlas` runs `tools.AtlasBake`; nothing of it is in the game.
- `editors/` (5.3.0): standalone editors, see "Editors".
- The root: the game's data (`src/main/resources`), the version (`build.gradle`), `checkCore`.

`gradlew gameJar` builds `JeuNerveux-<version>.jar` at the root: the game, libGDX and its natives, about 20 MB, ignored by
git. A jar whose classes of ours name Swing, AWT, ImageIO or Java Sound is deleted and the build fails. libGDX's own
window code names two such classes, neither used by the game: AWT's `Desktop` (to open a web link, `Lwjgl3Net`) and Java
Sound (a microphone recorder, `JavaSoundAudioRecorder`).

```
core/src/main/java/com/example/app/      the rules, menus and screens (Java's base module only)
  core/                   types of the rules free of any drawing library: Gfx, Art, Sprite, Pixels, Rgb, Palette, TextStyle, Ui, UiFile
                          (drawing), Host, Input, Action, Keys, Text; DevMode, DebugFlags, DevSeed (development switches the rules read)
  screen/
    App                   the game: screens, fixed 1/60 s steps, F3, F11 and music keys, autopilot
    TitleScreen, SaveSlotsScreen, CampScreen, WorldBuildScreen, PlayScreen, RunEndScreen   the screens
    PauseMenu, ControlsPanel, HeroPanel, BestiaryPanel, ShopPanel, CampPanel, TalkPanel, LeaderboardPanel, AchievementsPanel
                          the menus over the game, one open at a time (PlayScreen); ZoneTabs: the tabs of two of them
    DebugPanel            the F12 panel
  game/                   simulation and rules
    World                 units, movement, collisions, combat, captures, leveling
    WildBehaviour         what a wild creature does: hunger, hunts, packs that fight each other, bosses on their lair
    Behaviors, Projectile the kinds (ranged, charger, exploder, dragon...), status effects, shots
    Abilities, Army, HeroRoster, WildPack, Unit, SpatialGrid, NearPath (a way around near obstacles), Pickup, Effects
    Brawl                 fights on paper: the rivals' odds and far fights, the debug panel's win chance, BalanceSim
    AnimalType, Progression, Tuning, Balance   species from creatures.csv, their ladder, hand tuning, balance.properties
    GameMode              rules of a mode: AdventureMode, EndlessMode, TitleMode
    AdventureLayout, RoadProgress, OpenWorldSpawner, SpotShrines, BossCall   places of a zone, packs and guards around the shaman
    Phoenix, Merchants, Mistral, Weather, FogMap   the phoenix, the flocks, the sea wind, seasons and day, the explored map
    Shop, Item, Equipment, Camp, CampHut, Upgrade   what is bought and worn, and the rules of buying
    SaveData, Records, Achievements, RunStats   what is saved
    bots/                 rival shamans: BotShaman (one rival, live or on paper), BotBrain (what it does next, an ordered list of
                          steps), BotWalk (how it gets there), BotDodge, Act (what it is doing), Diplomacy, FightSim, Personality
    Hud, Minimap, ModeHud, *Renderer   drawing of a rule class through core.Gfx (the rules do not draw)
  world/                  WorldBuilder (picture -> world) by WorldPicture (reads the picture), WorldLand (ground, walls, water),
                          WorldSites (gates, camps, lairs) and Flood; WorldStore (cache), WorldFormat (region files),
                          WorldInfo (world.properties), RegionTiles (streamed tiles)
  tile/                   TileManager (collisions, gates, classic or streamed maps), TileMap, TileRegistry, Tiles
  handler/                Keyboard, Mouse (input latched once per frame), Keybinds (keys.properties)
  utils/                  SafeFile (a file replaced in one step, with a backup), FileUtils, GameVersion
  tools/                  SpeciesReport, BalanceSim (dev tools, not used by the game)
  debug/                  DevTools, DevKeys, DebugOverlay, LogCapture, CrashFile, LiveFiles and LiveArt (live editing);
                          AutoPilot (scripted player) with Pilot, PilotHunt, PilotTravel, ClickScript, PilotLog
core/src/test, editors/src/test          the tests (Checks runs them; see Testing)
desktop-gdx/src/main/java/com/example/app/gdx/   the game on libGDX
  GdxMain, GdxGame        entry point; window and loop (the core's App, fixed steps, F11 fullscreen scaled with black bars)
  GdxGfx, GdxPages, GdxArt, GdxTiles, GdxFonts   drawing: texture pages from the baked atlas, tiles, pixel font
  GdxInput, GdxMusic, GdxPng                     keys and mouse from GLFW, the chiptune, PNG files
art/src/main/java/com/example/app/       build time only (AWT)
  game/                   Assets, PixelSprites (12 data-driven body plans), SpriteFactory, SkyArt, CampHutRenderer
  tile/TileRenderer       tile pictures
  tools/                  AtlasBake (the game's atlas), TileGenerator, BiomeTiles, MapGenerator, MapPreview,
                          SampleWorldImage, SpriteSheet
  ui/                     AwtColor, AwtPng
src/main/resources/
  creatures.csv           every creature and boss
  maps/                   world.png (adventure picture), arena, TitleScenery and the editor maps
  tiles/                  16x16 tile images
  entities/               original PNG illustrations (the Swing game's -Djn.classicArt, gone in 5.4.0: the atlas
                          holds one mirrored picture a creature, these have their own left and right)
  sounds/                 the first music (introscene.wav, no longer played since 4.20.17; not in the jar)
```

### Rendering and performance

- Every picture comes from the sprite atlas baked at build time (each size and frame drawn once by the sprite code,
  outlined, at its pixel size): libGDX draws them from two textures in one batch.
- Units are drawn only when on screen, sorted by their feet position.
- Fullscreen (F11): the frame is drawn into a 768x576 picture, then scaled to the screen (nearest neighbour for whole
  scales, smoothed otherwise) with black bars; the mouse is mapped back through the same scale.
- The libGDX game drew about 1 500 frames a second on the bench against Swing's 550 (5.2.1, `FEATURE-PHONE.md`).
- Until 5.4.0, on Swing: since 4.20.58 (the user, #15 « try to reach the more frames possible ») the game drew with the
  graphics card on Windows (Direct3D; the JetBrains Java draws in software by default, where the season's see-through tint
  over the whole screen alone took 1.2 ms a frame). `-Dsun.java2d.d3d=false` draws in software again. The map regions
  are found in a table (a map with badly hashed keys before), and the rivals' fight simulator counts with loops.
  On the bench (no frame cap, 24 live bots, about 520 units): 320 -> about 685 frames a second in a window, about 60 -> 841
  in fullscreen; at the 60 cap the usual worst frame each second 11.5 -> 6.8 ms. The game itself is unchanged: with
  `-Djn.seed` a bench run replays exactly, and every run ended with the same fingerprint of every unit and rival.
  A graphics driver's own performance overlay may now show over the game in fullscreen (it attaches to Direct3D
  programs; turned off in the driver's settings). Work log: `FEATURE-PERFORMANCE.md`.
- The title screen shows the version (bottom right), read from `version.properties`, which Gradle fills from
  `build.gradle` (`GameVersion`; "dev" when run without Gradle processing).
- AI looks for targets 4 times per second per unit (staggered) through the spatial grid, with a tile
  line-of-sight check (nothing sees or attacks through walls).
- Measured by the road travel test on the 1722x1722-tile world (20 minutes, start to dragon): steady 60 FPS,
  worst frame 3 ms median and under 14 ms after the first load, 35-160 regions loaded (LRU cap), 40-76 units
  in the simulated window.

### Port to phones and every platform (from 5.0.0)

- The user (2026-12-17): « the best straregy to port the game to phone with best compatibility », « an architecture
  compatible with both linux, Windows and phone », « the game not slower », « we will go to version 5.0.0 because we
  change the lib ». Chosen: libGDX (Java, OpenGL ES), one codebase for Windows, Linux, macOS, Android and iPhone.
- Step 1, on master in small 5.0.x versions: the rules (`game`, `game/bots`, `world`) stop using Swing, with nothing
  changed for players (same simulation fingerprint with the same seed, same pictures). Then a `phone` branch: libGDX
  desktop build (timed against Swing), Android, iPhone, Swing retired.
- 5.0.0: `core.Rgb`, a colour of the rules; the desktop turns it into a `java.awt.Color` once (`ui.AwtColor.of`) and keeps
  it. Personality colours and creature tints use it.
- 5.0.1 (the user: « As long as the game is the same as before its fine »): `core.TextStyle` (fonts, `ui.AwtFont.of`) and
  `core.Palette` (colours shared with the menus); floating texts, rings, news lines, rival, flock, shot and side colours
  use them. The rival classes, abilities, achievements and heroes no longer use Swing.
- 5.0.2 (the user: « Do every step of step 1 and commit every time »): the rule classes no longer draw. Each one's
  drawing moved word for word into a `<Class>Renderer` next to it (same package, desktop side): World, Unit, shots,
  pickups, effects, behaviours, wind, boss call, huts, weather, birds, phoenix, shrines, the modes' overlays
  (`GameModeRenderer` dispatches them); `tile/TileRenderer` holds the map's chunk cache and tile pictures and hears of
  changed tiles through `TileManager.Listener`.
- 5.0.3: the rules no longer hold the game window. `core.Host` gives them what they need (tile and view sizes, the map,
  the camera to follow, the player's controls as `core.Input`, two hooks: run ended, map loaded); `GameCanvas` makes it.
  The actions (`core.Action`) are the rules'; the keys bound to them stay the desktop's (`handler.Keybinds`). The minimap
  is kept by the desktop (`Minimap.of(world)`).
- 5.0.4: the rules no longer name a sprite maker (the birds' ground poses are `Merchants`' numbers); the sprite makers
  stay on the desktop side until the phone build (atlas or pixel canvas: the user's choice then).
- 5.0.5: the world builder works on `core.Pixels` (size and colours); reading and writing PNG files is the platform's
  (`Pixels.png`, the desktop's `ui.AwtPng` with ImageIO, set in `Main`). The rules' compiled classes no longer name any
  Swing or AWT class.
- 5.0.6: the rules avoid the list calls of Java 21 (`getFirst`, `getLast`...), which Android has only from Android 15.
- 5.0.7: step 1 done. The build checks it: `checkCore` compiles the rules alone without Swing before every build (see
  "Dev tools"). Next: step 2 on a `phone` branch (libGDX desktop build timed against Swing), `HANDOFF-PHONE.md`.
- 5.0.8: fix, the end-of-cycle line reads "starts when this run ends" again (5.0.2's move had changed a word).
- 5.1.0 (step 2 starts, `phone` branch): the world's renderers draw through `core.Gfx` (Java2D-like calls, no drawing
  library) and take sprites from `core.Art` (`core.Sprite`); the desktop's `ui.AwtGfx` and `ui.AwtArt` do it with Swing
  and the sprite makers, so the same renderers will draw on libGDX. They now belong to the core (`checkCore`); the
  modes' HUD (`game.ModeHud`), the tiles (`TileRenderer`) and the camp hut maker stay desktop side.
- 5.1.1 (step 2b): the rules are the Gradle module `core` (`core/src/main/java`, files moved, none changed); the root
  project is the Swing desktop game and depends on it; its jar holds both, as before.
- 5.2.0 (step 2, first libGDX milestone): the module `desktop-gdx` runs the core's world in a libGDX window (LWJGL3,
  OpenGL), drawn by the same renderers through `gdx.GdxGfx` (shapes as triangles, sprites, tiles and a white texel in
  shared 2048 x 2048 textures, `GdxPages`: a frame is about 2 draw calls), the pixel font Press Start 2P (`GdxFonts`,
  sizes 8/16/24/32 px), the same loop as GameCanvas (fixed 1/60 s steps), so a seeded run plays the same game as on
  Swing (`[SIM]` fingerprints identical). Sprites and tile pictures still come from the desktop's makers (the build-time
  atlas replaces them); no HUD, menus or sound yet. Run: `.\gradlew.bat :desktop-gdx:run`; the seeded bench with the
  same flags as the Swing autopilot's idle mode (`gdx.GdxBench`).
- 5.2.1 (step 2, the HUD): `Hud`, `ModeHud` and `Minimap` (minimap, world map, boss bar, banners, Endless panel) are
  core and draw through `core.Gfx`, with `core.Ui`'s panels, bars and button (the desktop's `ui.Gui` keeps them for the
  menus): both builds show the same HUD, Swing the same pixels as before. `Gfx` gained a clip, scaled pictures, font
  metrics and the map's overview; `Art` pictures made of pixels (the minimap's terrain and fog, its skull marks); `Input`
  a pointer (the mouse; the HUD's rivals button). Where a text of the pixel font would not fit (it is wider than the
  desktop's font at small sizes) the layout gives way: the panel keys on two lines, the Endless panel wider, a banner
  or the world map's title one size smaller; the desktop's texts fit, so they stay as they were. libGDX also takes the
  HUD's keys (minimap, world map zoom and drag, rivals) and the bench takes the autopilot's scripted keys and clicks;
  the font's letters are packed into the sprites' texture page, so a frame with the HUD is about 5 draw calls.
- 5.2.2 (step 2, keys and mouse): the keyboard and mouse state is core (`handler.Keyboard`, `handler.Mouse`; the key
  mapping `handler.Keybinds` too), with Java's key codes (`core.Keys`, the numbers of AWT's KeyEvent): the desktop's
  `KeyHandler`, `MouseHandler` and `MouseMotionHandler` only feed it AWT's events. libGDX feeds the same state from GLFW,
  each key turned into the code AWT gives on the player's layout (letters and signs as the layout writes them, the
  number row, arrows, F keys and the pad by place): one key mapping file (keys.properties) for both builds.
- 5.2.3 (step 2, menus and screens): every screen and panel (title, save slots, camp, world build, play, pause, controls,
  achievements, heroes, bestiary, shop, talk, leaderboard, run end, debug panel) and the autopilot are core and draw
  through `core.Gfx` with `core.Ui` (Gui's helpers, now gone). `screen/App` is the game both builds run: screen changes,
  the F3, F11 and music keys, the autopilot, saving on close; each build fills its hooks (fps, music, fullscreen, quit,
  window pictures). Where the pixel font would not fit, a text gives way: a button's label one
  size smaller or cut, a long line on two lines (`Ui.textFit`, `Ui.textCenteredFit`), a description cut before what
  follows it; Swing's texts fit, so Swing draws the same pixels as before. libGDX runs the autopilot's scripted play and
  its benches like Swing.
- 5.2.4 (step 2, sprite atlas): the libGDX build's pictures are baked at build time by the desktop's sprite makers
  (`tools.AtlasBake`, run by desktop-gdx's `bakeAtlas` task): every creature at every size its data gives (wild, tamed,
  hero, a splitter's copies, the panels' icons; tuned and untuned), flashing or not, the shaman, the merchant birds, the
  phoenix, the camp hut and the tiles. The makers draw on a small canvas and enlarge it 3 times with nearest neighbour,
  so the atlas keeps the small canvas (two PNG pages of 1024 x 1024, 240 KB) and the graphics card enlarges it: the
  same pixels, 9 times less texture memory; facing left is the picture mirrored. A size the atlas lacks (the Tune tab's)
  is drawn from its nearest baked size. desktop-gdx no longer depends on the Swing project: it reads PNG files with
  libGDX (`GdxPng`) and takes the classic maps' overview colours from the core (`Tile.overviewRgb`, Swing's too).
- 5.2.5 (step 2, sound): the game's only sound is its music, the chiptune made in code; `Chiptune` moved to the core
  (no Java sound in it: its dev WAV writer writes the header itself, the same file), Swing's `Sound` keeps its Clip, and
  libGDX's `GdxMusic` loops the same samples through an AudioDevice fed by a thread of its own; it starts with the game
  and N stops and starts it, as on Swing.
- 5.2.6 (step 2, done): F11 and `-Djn.fullscreen=true` on libGDX: the screen the window is on at its own mode; a window
  larger than the game gets the frame drawn at 768 x 576 into a frame buffer, then scaled to fit with black bars (sharp
  at a whole scale, smoothed otherwise) as on Swing, and the mouse is taken back through the same scale. `gdxJar` makes
  the runnable jar (Multi-Release kept for LWJGL's classes for newer Java); on macOS the game uses GLFW's library for
  other threads when started without `-XstartOnFirstThread` (untested: no Mac here).
- 5.2.7 (issues #45-#49, both builds): F10 no longer swallows the next key on the Swing game (F10 is Windows' menu key: the
  key listener consumes it so AWT does not hand it to Windows; GLFW already turned the menu key off on libGDX); the
  leaderboard opens at a camp hut for everyone, elsewhere while F12 or F10 is on; the bestiary's army stats at a hut or
  with F10. #46 (H while walking) was not reproduced with real key presses on either build.
- 5.2.8 (issue #50): the title screen's buttons are as wide as their widest label needs in the buttons' font (at least
  280 as before), so on libGDX every button has the same font size ("Achievements (n/21)" used to fall back to a smaller
  one); Swing unchanged.
- 5.2.9: the heroes, bestiary and leaderboard darken only behind their texts (same on both builds).
- 5.2.10: roaming night elites in Adventure 1 pack in 50 (1 in 25 before); rivals on paper the same.
- 5.4.0 (step 5 before Android, the user: "As long as the built game hasn't swing in it its fine", "building the game
  with swing is fine as long as swing is not needed with the built jar"): the Swing game is gone (window, canvas loop,
  Java2D drawing, AWT key and mouse handlers, Java Sound music, about 20 files). `gradlew run` and the release jar are the
  libGDX game; the sprite code moved to the build-time module `art`; `desktop-gdx` compiles with Java's base module only
  and `gameJar` refuses Swing, AWT, ImageIO or Java Sound in the game's classes. The jar is no longer kept in git (the
  user: "Jar outside git"). Gone with Swing: `-Djn.classicArt` (the original illustrations), `-Djn.shots.window`,
  `-Dsun.java2d.d3d`, the key names in the system's language (libGDX shows Java's English names). The libGDX
  game unchanged: same atlas byte for byte, same menus, same seeded run.
- Work log (inventory, steps, measures): `FEATURE-PHONE.md`. Handoff for a new session, platform by platform, with the
  user's open decisions: `HANDOFF-PHONE.md`.

## Save files

In `<user home>/.myapp/jeuNerveux/saves/` (each written beside, flushed, then renamed in one step, `utils/SafeFile`; the slot's, the
records' and the achievements' file before stays as `.bak` and is read when the file is damaged; a slot with neither is shown
"Damaged save"; errors that stop the game are in `<user home>/.myapp/jeuNerveux/crashes/`):
- `slotN.properties` (N = 1 to 6, plain text): name, dates, play time, essence, upgrade ranks, heroes, defeated
  bosses, waystone, cycle, discovered species, zones entered, statistics, the run in progress (`run.*`:
  position, level, XP, army, run rewards) and the balance version (`balance`: a save from before 3.2.0 gets the
  essence of its removed Strength and Pack Bond ranks back, and its saved army takes the new species stats; the same for a saved army from before 4.0.0). Since
  3.3.0 it also keeps how many creatures of each species were tamed (`tamed.*`, bestiary). Since 3.7.0: `gold`,
  `totalGold`, the season `calendar`, consumables carried (`inv.*`), gear ranks (`item.*`), the armor and staff (`gear.armor.zone`, `gear.armor.level`,
  `gear.staff.zone`, `gear.staff.level`, 4.20.62; zone -1: none) and the roosts found this season (`roosts.season`, `roosts.seen`). Since 3.8.0 the run also keeps the phoenix's timer and islet.
  Since 4.14.0: the shaman's `level` and `xp` at the end of the last run (a death keeps them; the season `calendar`
  is also the day clock).
- `slotN.fog`: the explored map (compressed bits, one per 4x4 tiles; since 4.20.15 "JNF2": explored then glimpsed
  bits, older "JNFG" files are read), tied to the world layout it was explored on
  (`layoutHash`): a new world picture starts a new fog, a builder change that keeps the layout does not.
- `records.properties`: Endless best score and wave, last slot played.
- `keys.properties`: the key mapping (Java key codes, up to 3 per action).

Delete a save from the saves screen (Adventure > Delete). A save from before 3.1 (`save.properties`) becomes
slot 1 on the first launch (its killed kinds and beaten bosses count as discovered) and is kept as
`save.properties.old`. The built world is cached in
`<user home>/.myapp/jeuNerveux/worlds/` and can be deleted at any time (it is rebuilt on the next Adventure).

## Debug mode (development only, 4.2.0)

Every tool used to build and test the game, inside the game, in Adventure and Endless runs.

- **Availability:** `-Djn.dev=true`. `.\gradlew.bat run` sets it (turn it off with `-Djn.dev=false`); in IntelliJ add
  `-Djn.dev=true` to the run configuration's VM options. In a shipped jar it is hidden: press **Ctrl+Alt+Shift+D on
  the title screen** to unlock it for that session ("Debug mode unlocked" shows under the title).
- **F12** opens / closes the debug panel (right side; the game keeps running); **F10** turns the overlays on and off
  (since 5.2.7 the Swing game keeps F10 from Windows, whose menu key it is: the next key press is no longer lost, #45).
  **F10 also shows every number** (4.20.45, the user; `DevMode.numbers()`): damage dealt and taken, healers' heals, what a potion
  gives, health on the shaman's and the heroes' bars, and the whole bestiary. Without it a fight shows no number at all.
  With the overlays on, the minimap and the world map show every living creature, whatever the fog (4.20.6, the user,
  #10): wild light grey, elites gold, mini bosses orange, bosses red, rivals' creatures and shamans in their colour,
  your army green; the world map counts them. Only creatures that exist are shown: packs spawn near the shamans.
  When the debug mode is off nothing changes in play.
  These "F10" and "F12" conditions, and when each HUD part shows, are rules in `ui.properties` since 5.3.1 (Editors,
  UI); the defaults are the ones above.

| Tab | What it does |
|---|---|
| Cheats | God mode, hold C to run 4 times faster, heal the shaman and the army, kill the wild creatures within 12 tiles, **your level** up or down (-10 / -5 / -1 / +1 / +5 / +10, 1 to 200, full health, no essence for it; the army keeps its creatures), the **game speed** (Freeze, x0.5, x1, x2, x4; shown in the game view while it is not x1; frozen, the panel still works) (both 4.20.44, the user, #39), and **Faster** x8, x16, x32, x64 (5.4.14: the debug speed limit; from x2 up, whole steps, so the same run as x1, only sooner; x0.5 is half steps), the **shaman's attack** (4.20.20, the user: damage per hit x0.5 / x0.8 / x1.25 / x2 / x10 as many times as wanted, Reset; at once, kept until the game closes, never saved; his shaman only, Spirit Bolt follows his health), +1 000 / +100 000 camp essence, +1 000 gold, unlock every hero, every camp rank at max or 0 (applied at the next run), reveal the whole map, fill the army with the zone's strongest species |
| Army | (4.20.44, the user, #39) For the species picked in the list (same search and selection as the Spawn and Tune tabs): **add one** to the army, **fill** its free places or **replace it all** with it; **kill the army**, kill the heroes; its **hero's level** (0, -10, -1, +1, +10, 100: the kills that level takes, kept in the save; a locked hero is unlocked), deploy it on the spot or call it back |
| Spawn | Searchable list of every species (click the search box and type; Enter or Esc ends), pack size 1-40, angry or calm, spawn a pack next to the shaman, the zone boss or a side gate mini boss of the selected species' zone; **Win chance** (4.20.44, the user, #39): 400 fights of the balance simulator (`BalanceSim.winChance`, away from the game loop, under half a second) between you, your army and your deployed heroes as they are now (level, gear, hero levels, hand tuning even unsaved), all at full health, and that pack (a mini boss comes with its 2 escorts, a boss with its 3); it counts health, damage, attack speed, size and behaviors, not the movement speed |
| World | Set the clock (6, 9, 12, 18, 20, 0 h), next season, respawn every boss now, open every gate for this run or at every run start, wild infighting, weak gate mini bosses, weak phoenix, Wind Feathers at start, boss and phoenix respawn 10 s / 300 s, teleport by clicking the game view, to a zone entrance or to a boss lair |
| Overlays | Overlays and every number on or off (F10), then each overlay: stats lines at the bottom left (FPS, worst frame, heap, units, packs, regions, level, army, tile, zone, clock), the 160-tile active window, AI target lines, pack leashes and roam goals, hit boxes and reach, tile grid, tile / zone under the cursor, gate ids, unit labels |
| Autopilot | Starts the autopilot on the current run (hunt, travel, boss, merchant, fly, phoenix, idle), switches its mode, stops it, screenshot now, a capture every 6 s, replays the `-Djn.autopilot.clicks` script. Screenshots go to `debug-out/shots` (or `-Djn.shots`) |
| Tools | Runs BalanceSim (report, camp, cost, solo, phoenix, gold, probe of the species selected in Spawn, tune) and SampleWorldImage in a separate process (the game keeps running; SampleWorldImage with the art module's classes, see "Live saves": it could not start in 5.4.0-5.4.4); the output scrolls in the panel and is saved in `debug-out/` (`tune` takes about 25 minutes and rewrites `src/main/resources/creatures.csv` from the project folder, where `gradlew run` starts the game since 5.4.19) |
| Log | The last 400 console lines (`[AP]`, `[SAVE]`, `[GUARD]`, `[WAYSTONE]`, `[PHOENIX]`, `[DEBUG]`...), mouse wheel to scroll |
| Bots | Bot shamans on or off (next run); per bot its personality, level, zone, army, power, goal, kills and deaths, and Go to (teleport there), Bring (next to you), +5 levels, Hostile / Peace, Kill, cycle its personality, Ally / End alliance (with its relation). Overlay "Bot goals": each bot's goal line |
| Tune | (4.19.0, the user) Hand tuning per species: the Spawn tab's search and list, then for the selected species its **health and damage** in the wild, as an army copy and as a hero (when unlocked; heroes still level up with kills), each with its multiplier and its power against the army copy of the zone's strongest species; pick a cell (or a row with "Both together"), x0.5 / x0.8 / x0.95 / x1.05 / x1.25 / x2, reset the row or the species; "Speeds, reach, size..." shows the **attack speed, movement speed, reach and size** (4.20.44, the user, #39: the same for the three states; x0.1 to x10, size x0.25 to x4); the **wild pack size** (min / max, new packs); changes apply at once to the creatures in the world (the bots' too, `[TUNING]` log lines); **Save** writes `tuning.csv` (the project's `src/main/resources` when the game runs in the project, so it ships with the game; else `<user home>/.myapp/jeuNerveux`, which overrides the packaged one), read at the next start; "Tuned only" lists the tuned species. **Zones 1-2 are your sandbox** (4.20.0, marked in the title): the simulator's tune (Tools tab) never changes them and gives zones 3-10 the same win rates (MECHANICS, "Hand tuning") |

The launch flags below still work; the debug panel changes the same switches at run time
(`core/DebugFlags.java`). Click scripts also accept key combinations: `t:key=ctrl+alt+shift+d`.

## Editors

Since 5.3.0 (the user: "Make me editors", "i want the editors to live on their own and can be reused for other
projects"): the `editors/` module, plain Java 21 and Swing with no game class (`checkEditors` fails the build
otherwise), one runnable jar per editor; a project says what an editor edits in a `.properties` config, JeuNerveux's
in `editors/configs/`. Config format, keys and commands: [editors/README.md](editors/README.md). Work log:
`FEATURE-EDITORS.md`. Saves shown live in a running debug game (5.4.2 onwards): "Live saves" below, work log
`FEATURE-LIVE-EDITORS.md`.

| Editor | JeuNerveux file | Open it |
|---|---|---|
| Palette (world map) | `src/main/resources/maps/world.png` (`configs/world-map.properties`) | `.\gradlew.bat :editors:worldMap` |
| Settings (UI) | `src/main/resources/ui.properties` (`configs/ui-style.properties`) | `.\gradlew.bat :editors:ui` |
| Table (balance) | `src/main/resources/creatures.csv` and `balance.properties` (`configs/balance.properties`) | `.\gradlew.bat :editors:balance` |
| Tile map (classic maps) | `src/main/resources/maps/` (`configs/tile-maps.properties`) | `.\gradlew.bat :editors:tileMaps` |

**Play** (every editor, 5.4.8; the user: « Yes, after live work »): saves what is being edited, then starts the debug
game from the project (`.\gradlew.bat run`, the command in the editor's config) on it: Adventure from the world map and
balance editors, the title screen from the UI editor, the open map from the tile map editor (the title's scenery on the
title screen, the arena or another map in Endless). The game keeps running beside the editor and later saves show in it
live; its console is in `<config name>-play.log` of the system's temporary folder, and the status line says when it
ends. The game's side: `-Djn.play=adventure | endless | title | map:<name>` (debug mode only, ignored with the
autopilot): `.\gradlew.bat run -Djn.play=map:arena` opens Endless on the arena.

**Help** (every editor, 5.4.10; the user: « add explanations on how to use the editors and what is expected ... in the
editors ui directly »): F1 or the Help button shows, in the editor's window, how to use it and what the game expects of
the file (zones, gates and roads of the island; the species ladder and what each column means; the UI's rules; the
classic maps' sizes and layers), with what changes in a running debug game. It opens at an editor's first start and
stays closed once closed (F1 again). JeuNerveux's part is `editors/configs/help/*.md`; keep it in step with the game.

- **World map**: the legend of "World from a picture" (keys 1-9 and 0 for the first ten); pencil, brush, line,
  rectangle, fill, picker (right button); zoom with the wheel, move with the middle button or Space; undo. "Unknown
  colours" darkens the legend colours so stray ones stand out (the Legend tab counts them). **Check** writes the
  picture as it is (unsaved changes too) to a temporary folder and runs the game's `WorldBuilder` from the newest
  `JeuNerveux-*.jar` in the project folder: its report (zones, gates, bosses, elite spots, road time) and the world's
  preview show in the Check tab. Headless: `--stats`, `--check` (editors/README.md).
- **UI** (5.3.1, the user: "the ui (style, what is shown and when)"): `ui.properties`, read by the game at start
  (core `UiFile`: the project's `src/main/resources` when the game runs from the project folder, else the user's game
  folder `~/.myapp/jeuNerveux/`, else the jar's copy; `-Djn.ui=<file>` for another file). A tab per group:
  - Colours, Panels, Buttons: the menus' 14 colours (`Ui.restyle()`), see-through ones with an opacity slider: the
    see-through menus' darkness is `color.panel_see`'s opacity.
  - Text sizes: title, H1, H2, body, small (`TextStyle.resize()`); the in-play numbers and hero cards keep their own.
  - What shows when, HUD: 19 rules (`game.Shown`), each any of `always`, `hut` (the player at a camp hut), `f10` (debug
    overlays), `f12` (debug panel), none ticked = `never`; F10 and F12 count only while the debug mode is available.
    Damage, heal and health numbers; the hero cards' health and attack (5.4.11); bestiary army, wild and strength columns;
    leaderboard and its power column; the shop's staff damage; every creature on the maps; and the HUD's parts (stats,
    heroes, abilities, rivals button, minimap, news, keys, boss bar). The world map (M) opens whatever the minimap's rule.
  - The defaults are the game as it was (pictures identical with the file as shipped); a missing or wrong line keeps
    the default (a wrong one is reported in the console, `[UI] ...`). While the debug mode is available a save shows
    within a second (`[UI] ui.properties read again`, see "Live saves"): edit, save, look.
- **Balance** (5.3.2, the user chose "Balance values": species and spawn numbers tuned without code). Tab Species:
  `creatures.csv` as a table, one row a species, each column typed (zones 0-9 joined by `|`, role, behavior and body
  from their lists, colours with a swatch, pack `min-max` from 1 to 10, `base` and `summon` the id of another species,
  kind elite / miniboss / boss / legend or empty); sort, Find, Duplicate row (a new species from an old one), Delete
  row; wrong cells red. Tab Spawn numbers: `balance.properties`, read when the game starts (core `game.Balance`, from
  the user's game folder or the jar like creatures.csv; `-Djn.balance=<file>` for another file): packs kept around the
  shaman (18; `-Djn.packs` still wins) and how far they appear and go (24, 42, 55 tiles); roaming elites at night in
  Adventure (0.02, 1 in 50), Endless elites (0.04, x2 at night); Endless waves (first after 10 s, every 35 s, 140 wild
  at most, at most 6 packs a wave). As shipped, the game as it was; a missing or wrong line keeps the code's value (a
  wrong one is reported, `[BALANCE] ...`). In the debug mode a save shows at once (5.4.3, "Live saves"): the next pack,
  elite draw or wave uses the new numbers, as if the game had started with them; a wave counting down keeps its time,
  packs beyond a lower count leave as they walk out of range. **Check** runs `tools.SpeciesReport` from the newest release jar on the
  table as it is (`-Djn.creatures=<file>`): each species' rung, level, wild and army health and damage, pack and
  weight, and warnings (an escort that is no species, no health). In the debug mode a species save shows at once
  (5.4.4, "Live saves"); a new species comes at the next start. The hand tuning
  of the debug panel (`tuning.csv`) stays apart and still applies over creatures.csv.
- **Classic maps** (5.3.3, the user chose "Classic tile maps": the title screen and Endless arena maps taken out of
  the game into the standalone editor): `maps/TitleScenery` (title screen, 20 x 20, ground and decor) and `maps/arena`
  (Endless, 40 x 34, ground, decor, obstacle), plus the old EmptyScenery, Map1Scenery and map2. The 41 tiles of the
  game's `TileRegistry` with their pictures (`tiles/`), the Solid view from its solid tiles. `--png` writes a map as a
  picture, `--check` finds unknown tile ids and ragged rows (all five maps: 0 problems).
- The user's earlier wish of editors in the game's debug mode gave way to editors of their own: the classic map editor
  that was inside the game (`-Djn.editor=true`: title screen buttons to draw, load or create a map, a free roam mode) and
  its retained-mode UI framework went out in 5.3.4, the tile map editor replacing it. Hold C to run x4 stays a debug
  toggle (F12 panel, or `-Djn.fastMove=true`).

### Live saves (debug mode)

The user (2026-12-19): "Can the editor edit the game and the debug play be updated dynamically ?", "Yes, all four",
"almost seemlessly". While the debug mode is available (`.\gradlew.bat run`), a save in an editor shows in the running
game without a restart (core `debug/LiveFiles`, 5.4.2):
- A thread of its own looks every half second at the time and size of the project's files (`src/main/resources`, seen
  from the game's folder or its parent; the `-Djn.ui` / `-Djn.balance` / `-Djn.creatures` / `-Djn.world` files and the
  `-Djn.maps` folder instead when given). A changed file is read once its time and size stay the same between two looks, so a file
  being written is never read half way; it is read on that thread and applied by the game between two frames (a UI
  save: under half a millisecond).
- A file that cannot be read (gone, wrong) leaves the game as it is: `[LIVE] <file>: cannot be read (...), the game keeps
  what it had`. Each save read prints `[LIVE] <file>: read in x ms (watcher), applied in y ms (game)`, then the longest
  frame (time between two steps) in the second after it, and in the second before for comparison; a frame over 40 ms
  in that second is named with the step it came at (`[LIVE] <file>: a frame of x ms, n steps after`).
- No watcher without the debug mode, nor when the game runs outside the project (a player's jar): it reads only the
  files it started with.

| File | Live since | What changes at once |
|---|---|---|
| `ui.properties` | 5.3.1 (off the game thread since 5.4.2) | colours, text sizes, what shows when |
| `balance.properties` | 5.4.3 | spawn numbers: the next pack, elite draw or Endless wave uses them (`[BALANCE] ... read again: <what changed>`) |
| `creatures.csv` | 5.4.4 (looks 5.4.5) | species: a changed row goes into the species the game holds (its creatures, heroes and the bots keep it); the ladder is laid out again (a row moved within a zone moves the rungs); the creatures alive of every species whose stats changed are rescaled like the Tune tab does (health share kept); the hand tuning still applies and nothing is written. Refused whole, with the line: a wrong row, an id twice, an escort or summon that is no species. A new species comes at the next start (the heroes', bots' and saves' tables are sized at the start), a removed one stays until then. Looks (5.4.5): see below |
| `maps/*` (classic maps) | 5.4.6 | the map on screen (the title's scenery, the Endless arena) is swapped at once; every creature standing on a new wall or out of a smaller map is moved to the nearest tile it can stand on (`[MAP] arena read again: on screen now (40 x 34), 4 creatures moved off its walls`). A map not on screen is used the next time it opens (`used the next time it opens`), for the rest of the run. Refused whole, with its line: a row of another length, a tile with another layer count, an id that is no tile. The maps in the folder when the game started are watched (a map made later: at the next start) |
| `maps/world.png` | 5.4.7 | Adventure's island (the user: « Adapt the save »): built again on a thread of its own as at a start (2-3 s, play goes on), into a cache folder of its own (`<user home>/.myapp/jeuNerveux/worlds/world-live0` and `world-live1` in turn); then between two frames a run in progress is kept as "Save and quit" keeps it and goes on at once on the new island (`[WORLD] ... the run goes on there`), with one frame of about 50 ms. The save now belongs to the new island, and says so (`[WORLD] warning: save slot N now belongs to the new island ...`): its explored map kept where its cells are still inside the island, the old island's side gates closed, the run kept where it stands; at its first step the shaman, the army and every creature on ground that is no longer walkable are moved to the nearest walkable tile. Not in a run: the new island is used the next time Adventure starts. A picture that cannot be built leaves the island as it is; the same picture again builds nothing. At the next start the game reads world.png as usual (`.\gradlew.bat run` takes the saved one), and the save already belongs to it |

A species' looks (colours, body, features, tint, size; 5.4.5, the user: "Re-bake in background") come from the
sprite atlas baked at build time with AWT, which the game has not. The species whose looks a save changed are baked
again by the art module in a separate process (`tools.AtlasBake --species <ids> <folder>`, from the saved file; about
half a second for one to three species), read off the game thread and swapped in between two frames (under a
millisecond): their stats change at once, their pictures a moment later (`[ART] new looks of <ids> (baked in x s,
swapped in y ms)`). One bake at a time; saves made meanwhile are baked together after it. The art module's classes are
found in the project (`art/build/classes/java/main`, built by `.\gradlew.bat run`) or at `-Djn.artClasses=<path>`;
without them the new looks come at the next start (`[ART] new looks of <ids>: at the next start ...`), and a bake that
fails keeps the pictures (`[ART] new looks of <ids> not baked (<why>)`). The full build bake is unchanged.

## Dev tools

`.\gradlew.bat checkCore` (5.0.7, port to phones) compiles the rules alone with Java's base module only (no Swing, AWT
or desktop class); every build compiles them first and fails if a rule file uses one. Since 5.1.1 the rules are the
`core` module (`core/build.gradle`): a rule is a file under `core/src/main/java`. Since 5.4.0 the game (`desktop-gdx`)
compiles the same way, and `gameJar` checks its jar (see "Architecture").

The tools run from the project folder. Build the classes first (`.\gradlew.bat :art:classes`, which builds the core too),
then run with the JDK of `JAVA_HOME`; the rules' tools need the core, the picture tools (SampleWorldImage, SpriteSheet,
TileGenerator, MapGenerator, MapPreview) the sprite code (`art`) too:

```powershell
& "$env:JAVA_HOME\bin\java" -cp "core\build\classes\java\main;art\build\classes\java\main;src\main\resources" com.example.app.tools.BalanceSim
```

`world.WorldBuilder` and `tools.SpeciesReport` also run from the game's jar (the editors' checks do):
`java -cp JeuNerveux-5.4.26.jar com.example.app.world.WorldBuilder <png> <out dir>`.

| Tool | Purpose |
|---|---|
| `world.WorldBuilder <png> <out dir>` | Builds a world from a picture, prints the report, writes a preview |
| `tools.SampleWorldImage <out.png> [seed]` | Draws the default 10-zone world picture |
| `tools.BalanceSim [tune]`, `tools.BalanceSim probe <id>`, `tools.BalanceSim luckcal <logs>`, `tools.BalanceSim solo`, `tools.BalanceSim cost`, `tools.BalanceSim gold`, `tools.BalanceSim phoenix`, `tools.BalanceSim elitewindow`, `tools.BalanceSim tuneguards`, `tools.BalanceSim wins <from> <to>`, `tools.BalanceSim reach <zone> <logs>`, `tools.BalanceSim rules [tune]` | Checks the species ladder, the zone entrances and the bosses; `tune` measures the strength corrections (army copies of bosses included), tunes pack sizes and mini boss strength (written to `creatures.csv`) and prints the boss multipliers; `probe` shows win rates over pack sizes or boss strengths (`-Dsim.from/to/step` for boss strengths); `luckcal <logs>` replays the live bots' `[LUCK]` fights in the sim and fits how much luck real fights have (`-Dsim.luck` / `-Dsim.luckShift`, 4.16.0); `cost` shows every boss fight's win rate and the share of the zone's strongest species lost in a win; `solo` shows the shaman and a boss hero alone against the wild boss after 3 to 3000 defeats; `gold` shows gold per pack and per minute in each zone and every item's prices in minutes of income (since 4.20.62 also each zone's armor and staff and their levels); `phoenix` matches the Ashborn Phoenix against the army that beats the Ember Dragon (and that army with the dragon's copies and hero, with full gear, and a late-game army of heroes); since 4.20.0 `tune` and `tuneguards` leave zones 1-2 (the user's sandbox) as they are and tune zones 3-10 to the win rates measured there (printed first, and as a Target column in the report); `sandboxguards [tune]` (4.20.0, run once on the user's request) tuned the sandbox's mini bosses and bosses back to 1 in 3 and 1 in 5 after elites dropped to the best species, then the tune; `elitewindow` (4.19.0) gives, per elite, the strength range where a full army of its zone's weakest species wins 10% or less while one of its strongest still wins 95%; `tuneguards` (4.19.0) retunes only the mini bosses and bosses to their targets (written to `creatures.csv`); `wins` (4.20.21) measures how often the reference army wins the first fight with each mini boss and boss of these zones and writes it to the `win` column, which the rival bots judge their odds with (run it after changing a guard's strength; since 4.20.55 `tune` runs it for zones 3-10 when it ends); `rules` (4.20.39) prints how often a full army of each species of zones 1-2 beats their elites, mini bosses and bosses (`-Dsim.hand=true` with the hand tuning), and `rules tune` sets their strength to the user's two rules (then run `wins 1 2`); `reach` (4.20.21) takes the armies live bots really had in a zone and prints, per 10 minutes, the guard strength they beat half the time; every mode reports with the hand tuning (`tuning.csv`), `tune` and `tuneguards` tune without it |
| `tools.SpriteSheet <out.png> [frame]` | Contact sheet of every creature (one row per zone, bosses last) |
| `tools.TileGenerator <tiles dir>` | Re-draws the generated tiles (biomes, roads, gates) |
| `tools.MapGenerator <maps dir>` | Re-generates the Endless `arena` map (seeded) |
| `tools.MapPreview <map> <tiles dir> <out.png> [px]` | Renders a classic text map to a PNG |

## Testing

- **Tests** (`.\gradlew.bat check`, about 10 seconds): `:core:ruleTests` checks the rules in `core/src/test` (each `@Check` method's text is
  its rule; `Checks` runs them, no test library) in a real adventure without a window (`HeadlessApp`), and `:editors:editorTests` the
  editors. `ReplayTest` plays two minutes with the autopilot twice with one seed: both games must be the same step for step. Their saves
  stay in `core/build/tests`, never yours. A new test is a method with `@Check("the rule")`, its class added to `Checks.ALL`.
- **GitHub** runs the tests and builds the jar on a clean Windows machine for each push and pull request (`.github/workflows/checks.yml`).

- **Before and after a change** (`tools/bench`, Git Bash, `JAVA_HOME` set): `snap.sh <name>` builds the project as it is now;
  `same.sh <a> <b>` plays six seeded games on two of them and says whether every step is the same (about 40 seconds);
  `samelong.sh <name> <minutes> <logs of dragon.sh>` plays whole games again and compares them with the logs: rarer moments (elites, flocks,
  camps, bosses) that the short games miss;
  `dragon.sh <name> <minutes> <seeds>` plays whole games to the dragon and gives the minutes a zone against the 24-hour target.

Other automated checks:

- **Balance simulator** (`tools.BalanceSim`, run from the project folder): 160 simulated brawls per species
  (army of the species just below, and of the one below that), per zone entrance (with and without the previous
  boss's hero and copies) and per boss or mini boss (army of the zone's strongest species alone and with the
  boss's hero, with one Leadership rank less, second strongest species), the shaman's health against the creatures
  of his level, and economy tables (packs needed per zone for its levels, the camp rank each upgrade reaches with 20
  minutes of a zone's essence, packs per level when farming). `tune` takes about 25 minutes; `camp` prints the camp
  ranks and the shaman table, `probe <id>` a boss's win rates over a range of strengths.
- **Autopilot** (`-Djn.autopilot=<seconds>`): a bot plays the real game (path finding around lakes and cliffs),
  buys upgrades between runs and logs FPS, worst frame, units, regions, level, army, heroes, kills, zone, bosses
  and memory. Use `-Djn.saves=<folder>` so it does not touch your saves:

```powershell
& "$env:JAVA_HOME\bin\java" "-Djn.autopilot=120" "-Djn.saves=test_saves" "-Djn.shots=shots" -jar JeuNerveux-5.4.26.jar
```

The same options work with `.\gradlew.bat run` (forwarded); a seeded run (`-Djn.seed`) from the jar also needs
`--add-opens java.base/java.lang=ALL-UNNAMED --add-opens java.base/java.util=ALL-UNNAMED` (`gradlew run` adds them).

- **Travel test** (`-Djn.autopilot.mode=travel -Djn.openGates=true`): an invulnerable shaman follows the whole
  road from the start to the dragon at normal speed and logs the time spent in every zone.

## Troubleshooting

- **`JAVA_HOME is not set` / "Cannot find a Java installation"**: use a JDK 21 or newer as `JAVA_HOME` (terminal) or as Gradle JVM (IntelliJ), then reload the Gradle project.
- **No music**: press N (music may be off), or the system has no audio output.
- **The music** (4.20.17): `Chiptune` composes it in code, 16 bars in A minor at 132 beats a minute (29 s, looped):
  a pulse-wave lead, a thinner pulse arpeggio of the chords, a triangle bass and noise drums, rendered once at the
  start. Change the notes in `Chiptune.LEAD` and `CHORDS`; listen without the game:
  `java -cp core/build/classes/java/main com.example.app.Chiptune build/theme.wav` (prints its length and loudest sample;
  `Chiptune` is in the core since 5.2.5).
- **"The world could not be built"**: the picture in `maps/world.png` could not be read or has no zones; check it
  with the `WorldBuilder` command above, or delete the user-folder copy to go back to the bundled one.
- **A strange world after changing the picture**: delete `<user home>/.myapp/jeuNerveux/worlds/` to force a rebuild.
- **The map is all dark after changing the world picture**: the fog of war belongs to the world it was explored
  on, so a new world starts unexplored (the rest of the save is kept).
- **A save is missing or damaged**: saves are plain text files in `<user home>/.myapp/jeuNerveux/saves/`; a
  slot whose file cannot be read shows as empty, and starting a new game there replaces the file.
- **A map edited in the editor does not change in the game**: the game loads `arena` / `TitleScenery` by name;
  edited copies are saved with a `-savN` suffix in the user folder.
