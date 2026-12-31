# FEATURE-RPG

Design notes of 2026-12-25: JeuNerveux as an RPG, with builds, a story and several players. What is built of it, and in which
order the rest comes, is in [PLAN-RPG.md](PLAN-RPG.md) (6.0.0: the Warrior and the Hunter). Everything said is kept here, to be made clearer later.

Marks: **[user]** = asked or decided by the user. **[idea]** = proposed by the AI, not decided. Numbers marked [idea] are first
guesses, never measured.

## Goal

- [user] Make the game an RPG, with character builds and multiplayer.
- [user] The rivals are part of the game and never disappear. They become the **cult of the shadow**.
- [user] A story over two cycles: stop the cult; if it wins, restore the world in the next cycle.
- [user] Worry to answer: an RPG where players have to hurry may not work.

## Where the game stands

Already there: levels and experience, permanent camp upgrades, gold, armor and staff, merchants, a tamed army, heroes up to level 20,
an open world of ten zones, elites, mini bosses, bosses, a dragon, rivals with personalities, alliances, grudges and contracts,
achievements, a bestiary, seasons, day and night. It is close to an action RPG with creature taming.

Missing, most important first [idea]:

| Missing | What it takes | Size |
|---|---|---|
| Quests | Goals, progress, rewards, a journal, saving them. Kills, bosses and explored zones are already tracked | Medium |
| Characters and dialogue | People who stay in the world, conversations with choices. The rivals' talk panel is a small start | Medium |
| A story | See below. Mostly writing | Large |
| Character builds | See below. Today two shamans of the same level play much alike | Medium, plus rebalancing |
| Real loot | An inventory, items with different effects. Today mostly an armor and a staff that improve | Medium, plus rebalancing |
| Places | Villages, caves, dungeons. The map editor helps with the land; interiors would be new | Large |

- The hard part is the content and the balance more than the code. Builds and loot change the 24-hour curve: tune again. Rivals must
  learn to use both.
- An RPG invites players to take their time, a race to hurry: this is the tension to solve (see "Pressure without unfair hurry").
- First small version [idea]: zone 1 only, one village, three characters, about five quests, a journal. Then builds, then loot.
- The race to the dragon is kept, and the rivals become the story (rather than a separate RPG mode without the race): it is what makes this game
  different. Few RPGs have rivals this lively.

## Builds

- [user] A build greatly improves the species of one family: a warrior the melee ones, a ranged build the ranged ones, and so on.
- [user] Constraint: the player farms those species, and the gear, to make the build.
- [user] Every build must have a chance to be enjoyable.
- [user, 2026-12-25] The game is enjoyable if "its challenging but not too hard" and if "different classes gives really different gameplay but same odd of winning as long as we
  play well our class".
- [user, 2026-12-25] "The gear defines our class, we dont choose our class with a switch. This may become true later in the plan." So 6.0.0's choice at the camp hut is for now
  only; it replaces points 4 and 5 of the ideas below. How and when: PLAN-RPG.md, step 2.
- [user, 2026-12-25] "For exemple early gear gives little bonuses for specific classes and later gear gives powers rhat enhance the class even more".
- [user, 2026-12-25] "I have an idea for ranged class : Projectiles may have piercing (when activated with a power) and have homing (activated through another power) and combining both
  may be very powerful (one projectile may hit several time the same creature." Worked out in PLAN-RPG.md, step 2, "The Hunter's two powers".
- [user, 2026-12-25] "Earl gear cant have many powers equiped at once but late ones can (the combinaison of powers comes later so)".
- [user, 2026-12-25] "You learn powers through Killing bosses". So bosses teach the powers, and the gear says how many work at once.
- [user, question] Should the families be evenly spread? Answer [idea]: no, but **each build needs one good species to farm in every
  zone**. Settled otherwise by the user on 2026-12-27: yes, roughly as many of every class in every zone.

The 93 regular species today, by behavior (counted in `creatures.csv`):

| Behavior | Species | No new species in |
|---|---|---|
| Melee | 43 | none |
| Flyer | 13 | zone 8 (the bat of zone 5 lives there too) |
| Charger | 11 | zones 1 and 10 (the hellhound of zone 9 also lives in 10) |
| Ranged | 9 | zone 3, and zone 5 (the goblin archer of zone 2 lives there too) |
| Exploder | 6 | several |
| Healer | 5 | several |
| Splitter | 5 | several |
| Summoner | 1 | all but zone 10 |

Four builds, not one per behavior [idea]:

| Build | Species | Style |
|---|---|---|
| Warrior | Melee and chargers | The army holds the line |
| Hunter | Ranged | Kills from afar, fragile up close |
| Sky caller | Flyers | Fast, hit and run |
| Witch | Poison, exploders, healers, splitters, summoners | Wins by effects |

A species can fit two families (a venomous melee one): to settle.

**The ladder problem.** In a zone each species is 1.6 to 3.9 times as strong as the one before. The harpy is the second weakest of the
eight species introduced in zone 6: with +50% a hunter should still prefer the troll. A simple bonus changes almost nothing.

**Training** [idea]: the species of your build fight close to the level of the zone's strongest one. The harpy then rivals the troll but
fights differently.
The troll is the strongest regular species of zone 6.

To keep every build enjoyable [idea]:

1. Change how one plays, not only the numbers: the hunter's arrows pierce, the witch's dead creatures explode.
2. Room to mix: bonuses at 4 and 8 creatures of the family; 12 places stay free in an army of 20.
3. Fair farming: fill the gaps (a ranged species in zone 3), a better taming chance for the family.
4. Gear supports the build without forcing it: a bow staff for the hunter, heavy armor for the warrior.
5. Change build at the camp, for essence. First choice around the end of zone 1, after trying several species.
6. Measure with the simulator and the F12 bot: the dragon within about 15% of the same time, each build with easy and hard bosses.
   Only playing says whether it is fun.

Start with Warrior and Hunter in zones 1 to 3, the most different [idea].

## Multiplayer

- [user] Players are a **team against the rivals, but can betray each other**.
- [idea] A team first: easier to balance, and the rivals are the common enemy.
- [idea] It would be the largest project of all, bigger than the builds: it touches almost everything.
- [idea] 2 to 4 friends, one of them hosting. No public servers: hosting costs, cheating, accounts.

What helps: one world already holds several shamans, each with army, camp ranks, gear, alliances and wars.

| Part | With several players |
|---|---|
| Builds | Better: a warrior holds the line while a hunter shoots from behind |
| Alliances | The rules of issues #60, #62 and #63 (divided gains, shares of a key, reduced power) can apply to players, but slow them together. Friends may need gentler rules |
| Quests and story | Hardest: who gets the reward, what if one is ahead? Shared quests are the simplest |

What is hard:

- The code assumes one player: camera, save, camp, rewards, difficulty. The biggest job, before any network.
- The world is fully alive only near the player (24 to 32 tiles). Distant players need one live area each; the host needs a stronger computer.
- Network: one computer runs the game and sends the others what they see. Hundreds of creatures, delays, lost connections.
- No pause for everyone when one opens a menu.
- Saves: each player owns their shaman, the world belongs to the host.

Betrayal [idea]: it can ruin a friend's 20 hours. Only one can hold the dragon's power, which gives it a reason. Allowed only if
everyone agreed at the start. (Not kept: the user chose "Always possible", 2026-12-25.)

Order [idea]: (1) write new features for "a shaman", not "the player", so rivals can use builds too; (2) builds, alone; (3) two players
on one computer, a gamepad and a shared screen, to see if it is fun without a network; (4) online with friends.

## Story, first cycle: the cult of the shadow

- [user] The rivals are the cult of the shadow. They believe destroying the world is the best way to make it better. The goal is to
  prevent this.
- [user] Kill the dragon and obtain its power. With it, fight the cult and make sure it does not destroy the world.
- [user] If the cult beats the dragon first, its power is lost to the player. The only option left: kill the **phoenix**, whose similar
  power can withstand the dragon's and stop the great destruction.
- [user] **The great destruction** is a real part of the game: the cult destroys one zone after another, from zone 9 (zone 10 is already
  considered wasted) down to zone 1.
- [user] To stop it: beat the cult and take from it the great power of the dragon.

The structure:

1. The race: both sides want the dragon's power.
2. The player wins it: holds the power, and must defeat the cult before it takes it.
3. The cult wins it: the great destruction begins; hunt the phoenix, then stop the cult. Losing the race is a second story, not a defeat.

The phoenix was only an easter egg until now: this gives it a real role. The story also explains the race.

Pressure without unfair hurry [idea]:

- Before the dragon falls, about 24 hours of play, and the player can slow the cult: beat its members, break the alliances between them, steal its
  gate keys.
- Always show where things stand: "The cult has reached zone 7".
  Pressure one can see is exciting; discovered too late, it is unfair. RPG players like to explore, and a hidden clock punishes them.
- Destruction by steps: each zone falls after a ritual that can be interrupted, which wins time. About 45 minutes a zone, so over
  6 hours from zone 9 to zone 1.
- The difficulty sets the speed, with a calm mode where the cult waits for the player's progress.

| Problem | Suggestion [idea] |
|---|---|
| Destroyed zones take species, camps and quests with them | Shadow lands: dangerous, with corrupted species worth farming |
| A weak player is stuck when the destruction starts | The phoenix's trail gives strong rewards, to catch up |
| Why would a Kind or Honorable rival destroy the world? | Each has its reason: the Kind one wants to end suffering, the Mercenary is paid. Some can be convinced to leave the cult (to check against "always hostile" after a kill) |
| The end of zone 1 | A real bad ending, then the second cycle |

Rivals changing sides could be the heart of the story: personalities and alliances already exist.

### Beating the cult for good

- [user] First cycle: a member killed while the player holds the power of the dragon or of the phoenix is beaten for good. Without
  it, they come back.
- [user] Next cycles: the cult is beaten when the pure dragon wakes, because it hates what they did to the world and to it.
- [idea] Each member falls once, one by one, and the screen shows how many are left. The last one gets a scene.
- [idea] In the second cycle the waking dragon strikes them down in front of the player, who has earned it by the ritual.

### The power of the dragon

- [user] Godlike powers for the shaman: storms, lasers, meteorites falling on the world, to kill the cult.
- [user] Tiles are truly destroyed, then restored after a little while. Important, for beautiful visuals. Changed by the user, 2026-12-25: "Never comes back, everything can be destroyed", all but the
  first camp hut and its village until the final choice.
- [idea] The cult needs an answer, or the end is a formality: it gathers in zone 10, with shadow shields to break, or its own rituals.
- [idea] The phoenix's power is similar but looks its own: fire, wings, one rebirth. In that story the cult holds the dragon's power, so
  the last fight is power against power, both destroying the ground.
- [idea] Destroyed ground: never the gates, camps or quest places (no longer: see above); nobody stays stuck in a crater or under ground that comes back;
  the slow computer mode shows fewer effects.

### Relations with the cult

- [user] No alliance with them. But as long as the player has not shown they want to stop them, they can interact: sell, buy, fight side by
  side against species to farm.
- [user] Trying to attack them: they remember, and are hostile for a while.
- [user] Killing one of them once: they are always hostile, and there are no interactions any more, only fights. Made precise by the user, 2026-12-25: until the cycle ends, "but every members of the cult are
  not aware instantly : they have to warn each other", and only if someone saw it. The one killed forgets.
- [idea] Three states, always shown: **unsuspecting**, **wary** (hostile for a while), **enemy** (for good).
- [user] Only a fight the player started counts: killing a member that attacked first, in self-defence, does not make them enemies for good.
- [user] Chasing a member that attacked first is still self-defence while it is hostile. Once it has calmed down, attacking it again is a
  fight the player started. So: no red warning, no lasting consequence.
- [user] In a fight the player started, a warning in red in the HUD says that killing this member can never be undone.
- [idea] Its words, for example: "Killing Mira can never be undone: the cult will be your enemy for good."
- [idea] The warning stays for the whole fight and pulses when the member is nearly dead. It goes once the cult is an enemy for good.
- [idea] The army must be able to stop in time: the order [R] turned off calls it back. A hit by accident in a shared fight does not count
  as starting one.
- [idea] It gives a real choice: trade with them and use them to grow, or strike early to slow them and lose it all.

## Story, second cycle: the cult of the light

- [user] If zone 1 is lost, a new cycle begins in the corrupted world. The player now belongs to the **cult of the light**, which wants to
  restore the past world by freeing the **pure dragon**, in zone 10, who will bring light to the world.
- [user, 2026-12-25] "In a new cycle you have still your powers because every corrupted specie is srronger. Its like a legacy from the old player. You keep the gear too and every thing has a
  corrupted version (power, gear, ... ) that are stronger. The level is reset because your a new player without expérience, you only have a legacy." Worked out in PLAN-RPG.md, step 7,
  "The legacy".
- [user, 2026-12-25] "Heroes : only the strongest you have earned (killed 3 times), its like a pet from your legacy. Camp upgrades : no. Essence no. Gold yes."
- [user, 2026-12-25] "The pet is a real pet : it is always with you (like a sixth heroe) and it grows with your level. You can buy gear for it to improve strength and health. Dragon and
  phenix is autorized".
- [user, 2026-12-25] "Only in new cycles, a pet never die it retreats to the camp until its fine again. Gear can be earned from quests with npcs."
- [user, 2026-12-25] "The third cycle keeps the strongest tamed specie from the 2nd cycle so the pet is replaced." Then: "I meant heroe".
- [user, 2026-12-25] "The great power is sealed if you become evil and destroys the world. Its like a punishment from the gods". Then: "There is no gods : the great power burnt with
  you when you became evil and is sealed in the old body of the old shaman. There is two great powers : the dragons one and the phenix one. The phenix one is awaken only when the dragon one is
  taken. There is only one great power from the dragon and one great power from the phenix. You earn the great power by Killing the dragon or the phenix. The phenix one cant destroy the world but is
  able to kill the shaman that has the great power of th3 dragon." Worked out in PLAN-RPG.md, step 5.
- [user, 2026-12-25] "You give it back to the pure dragon, and that this is what wakes it for a new cycle from evil ending. In a new cycle from a lose ending you have to take the sealed great
  power from the burnt cult of the shadow." Worked out in PLAN-RPG.md, step 7, "Waking the pure dragon". Does the
  cult look for it too? "No: only you look for it, and the cult just tries to stop you from waking the dragon."
- [user, 2026-12-25] "If you are killed by a great power you are killed for good (like the cult if it is killed by a great power) so a new cycle starts."
- [user, 2026-12-25] "The phenix reborn in place after 3 seconds so it can be Farmed easily and quickly". Then: "Now, with 60 kills" (built in 6.0.1), and "A third as strong" (built in 6.0.2).
- [user] The cult of the shadow starts from scratch too: it won centuries ago and forgot its past power. It wants to stop the player by
  killing the guardian of the pure dragon, then the pure dragon.
- [user, 2026-12-25] "How can the cult of the shadow catch up with the player in a new cycle ?" Four answers [idea], accepted ("Write all four into the plan"): your lead is short, the corrupted world helps
  them, you have more to do, they unite at the end. Worked out in PLAN-RPG.md, step 7, "How the cult catches up".
- [user] The guardian may be the phoenix: before, an ally to stop the cult; now the biggest enemy, the **dark phoenix**.
- [user] A ritual wakes the pure dragon. It cannot be performed while the dragon is not freed, and every disturbance around must be
  killed first, such as the dark phoenix.

Why the phoenix turned dark [idea]: it was the last power able to stop the cult. When zone 1 fell, the shadow took it and set it to guard
the dragon. If the player had killed it for its power and still lost, it rose from its ashes, corrupted, partly because of them, and is
stronger.

How the end plays [idea, from the user's rules]:

1. Clear the disturbances: corrupted creatures and shadow altars around zone 10 keep the dragon asleep.
2. Kill the dark phoenix: the dragon is free but still sleeps.
3. The ritual, defended against the cult, which comes to kill the dragon in its sleep.
4. The dragon wakes; light returns zone by zone: the great destruction played backwards.

- The cult needs the phoenix dead too, since it stands between them and the dragon. They fight their own creature because they forgot they
  made it, and their lost memory is also why everyone starts from zero. The player can let it weaken the phoenix and strike at the right
  moment, or attack first and face the cult tired. If the cult kills it, hurry to protect the dragon.
- The phoenix already rises once per fight, at half health. The dark one could come back until its altars are destroyed.
- Show the phoenix early in the first cycle, flying over the zones, even to those who win the race. Else its fall means nothing.
- Last image: the dragon's light purifies the phoenix, which flies over the restored world.
- The dragon and the phoenix swap roles between the two cycles.
- Dropped: a choice to protect the guardian (it then helps to free the dragon) or to defeat it when the cult is too close (faster, but the
  ritual is done without its help). As the dark phoenix, it must fall.
- The freeing is a ritual to defend, not one more boss to kill.

Reused: the new cycle (rivals start again), the island, zones, camps, builds, and the race, reversed. New: the pure dragon and its ritual,
the dark phoenix, the returning light, the corrupted look of ten zones and their species (the largest part).

Risks [idea]:

- Losing opens the second half of the story, so those who win the first cycle would never see it. Offer "What if the shadow had won?" as a new game (accepted by the user, 2026-12-25).
- The same 24 hours twice could tire. Other species in the zones, light powers for the builds, ruins that tell the lost game, such as
  where the old shaman fell.

## Endings [idea]

Decided by the user: losing zone 1 does not lose the save, a new cycle begins.

| Ending | How |
|---|---|
| The world saved | The shadow is stopped in the first cycle |
| The world restored | The pure dragon is freed in the corrupted one |
| The long night | The shadow wins again: the corrupted cycle starts over, a little darker, until someone frees the dragon |

## Order of work [idea]

1. Builds: Warrior and Hunter, zones 1 to 3.
2. Quests: the small version in zone 1.
3. The race with the cult's story.
4. The great destruction. Cheap test first: a save where the cult has just killed the dragon. Are those hours tense but not stressful?
5. The corrupted world.
6. Multiplayer: one computer, then online. New features are written for "a shaman" from the start.

Each part is a complete game if the work stops there.

## To settle

- Rules decided earlier that this touches: "rivals start again with each cycle" still fits; Abomination (no truce, no mercy) against rivals
  who can leave the cult; Easy, where rivals never attack; a victory today starts a harder cycle, where does it go?
- No alliance with the cult: the player's alliances with rivals (and the hired Mercenary) go away, and Easy, where every rival accepts one,
  needs another meaning. The alliance rules (#60, #62, #63) then serve the rivals among themselves, and players together.
- Fighting side by side without an alliance: who gets the kill, the creature and the gate key?
- After one member is killed, are all of them enemies, or only that one? (Understood: all.)
- Does "always hostile" end with the cycle? (The cult forgets, so probably yes.)
- Who attacks first: may a member attack a player who did nothing (Traitor, Honorable's challenge)? (Settled: killing it then does not count.)
- Do the powers last until the cult is beaten, or have a limit? What is left of them afterwards?
- In the second cycle, can the player fight the cult for good at all before the dragon wakes? (Understood: no, they come back.)
- What if the player kills the phoenix before the dragon falls? (Settled by the user, 2026-12-25: its power wakes only once the dragon's is taken.)
- With several players: who takes the dragon's power, and can a traitor join the cult?
- Can a zone destroyed in the first cycle be won back?
- What does the second cycle keep from the first? (Settled by the user, 2026-12-25: powers, gear, gold and the strongest hero, as a legacy; the level, camp upgrades, essence and other heroes start again.)
- A new game without rivals is possible today: who is the cult then?
- The existing Endless mode: any place in the story?

### The user's answers, 2026-12-25

Asked about every open point, in eleven groups. In the user's words where they wrote their own, else the choice they took. Worked out in PLAN-RPG.md, in the step of each.

| Subject | Answer |
|---|---|
| Next version | The first powers and the Hunter's fixes, before the village |
| Powers | Taunt and Thorns, Gust and Dive, Plague and Last breath: all kept, with their eight corrupted versions |
| Charms | "Charms later only" |
| Quests | Some can be lost, and say so |
| What makes the class | Each piece of gear gives its part; a mixed shaman holds one power of each class |
| Gear taken off | Kept with its levels, changing back is free |
| Two powers at once | From zone 7 |
| Bosses of zones 3 to 9 | They make your two powers stronger |
| A boss an ally beats far away | Teaches you nothing |
| Zone 3 | New shooters, and a flyer in zone 8 |
| A species of two families | Counts for both |
| The first village | Elder, Trainer, Smith, and a child or an animal keeper |
| Other villages | A few zones only: "Zones 4, 6 (in the big empty area) and 9". Zone 6's is in the great western loop: "I was thinking of the The western loop too" |
| Cities (2026-12-26) | Those three are cities: "Earlier i choosed in which zones will live the cities. The other zones will have little vilages like the one existing in zone 1. Zone 1's village will become a city later in the développement." |
| Quests of each (2026-12-26) | "between 3 and 5 quests in a village and between 5 and 7 quests in a city". Any number since 2026-12-27, below |
| Rivals and quests (2026-12-26) | "Why not making rivals do the quests too ? We are in a rpg and every shaman can do the quests. Some quests can be done by only the first shaman though (a few)" |
| Zone 1's city (2026-12-26) | "the city will be in the middle of the zone, this way we encounter some creatures before bumping into the city" |
| Huts (2026-12-26) | "The shaman's hut is at the city and at the villages of each zones. We respawn at our hut if we discovered it, the first spawn (when we start a new game or cycle) is at the actual place we spawn." |
| The old house (2026-12-26) | "The shaman spawn for the first time in its old house where the actual spawn is (the shaman likes to live far from the population)" |
| Zone 1 at the start (2026-12-26) | "zone 1 will be used too at the start for tutoriels and the first lines of the history to understand the world" |
| The rivals' look (2026-12-26) | "The design of the rivals will have to change to fit their cult. The design of the stranger was good for it." The lamp: "Yes one color per personality for the lamp" |
| The player's look (2026-12-26) | "I will also want to see on the player his different staffs and armoire visually." Then: "The visual is for later, keep the designs" ([docs/looks](docs/looks/README.md)) |
| Tuning, also alone (2026-12-26) | "You have to test tuning with only one rival too because the player can be alone and even forced to be alone if his relations with rivals are bad" |
| No easy mode (2026-12-27) | "You will remove the easy difficulty and keep the other ones because easy doesn't fit the end game (when you have to kill the cult and this one must defend)". Replaces Story |
| Colors of rewards (2026-12-27) | "Rewards from quests and earned objects, ... should have different colors wether it is normal, rare, epic, legendary, potions or powers for now. (propose other categories of objects / rewards)" |
| Faces in talks (2026-12-27) | "The pictures of the npcs while talking to you should have a better resolution. (the ones displayed next to the text)" |
| Choosing a class (2026-12-27) | "Brannoc should lead us to choose a class when we have finished training, we should have the choice at this time, then it says that we can change at our hut." |
| Too few shooters (2026-12-27) | "Today there is no enough species of ranged type (but this will corrected later) that's why i use only warrior now." |
| As many species for each class (2026-12-27) | "In the plan you have written to put more ranged species, but the real goal is to have roughly the same amount of species of every classes in every zones to make every classes playable everywhere and have roughly the same odds." |
| Taunt (2026-12-27) | "what is the particularity of the warrior's taut power, does it makes a difference in fights ?" Measured: PLAN-RPG.md, step 2 |
| French (2026-12-27) | "We will need a first version in french soon too (just a full traduction of the game in french)". After the new stats. Asked how: "The whole game in French first, with a choice of language in the menu". Built in 6.11.0 |
| "La faune" (2026-12-27) | "In french i would prefer "La faune" rather than "Les sauvages"". Built in 6.11.1 |
| Full screen (2026-12-27) | "the full screen of Windows seems bugged": "F11 dont make the game stay full screen". Mended in 6.11.2 |
| Potions (2026-12-27) | "add possibility to have more potions : 99 max", for "All three": draughts, bells and incense. Built in 6.12.0 |
| What the rivals are (2026-12-27) | "The elder should explain that rivals are like true other players, they habe no cheats and behave like a true player." Built in 6.12.0 |
| Quests one can do only once (2026-12-27) | "For the quests that can be done only one time, make sure players are aware of that and dont make it to frustrating". Built in 6.12.0; holds for every later quest of that kind |
| The light installer (2026-12-27) | "Send me the french Light version for windows". Built in 6.13.0: `gradlew gameInstaller -Pfirst=french` |
| Brannoc's offer (2026-12-27) | "For the quest for brannoc : we can choose at the end to let him have the hive mother or not, highlight the answer that gives the more rewards : giving the mother, not keeping it.", then "Or allow us to give it afterward". Both built in 6.14.0, where giving her later cost the 50 essence got for keeping her. Then: "The solution is to give 50 essence in both case and dobt giving essence the second time if we choosed not to give the hive mother first": built in 6.14.1 |
| Where rivals start (2026-12-27) | "Also rivals (now the cult of the shadow) will spawn at zone 1 like us (we can't choose their max zone spawn anymore)" |
| Defense and penetration (2026-12-27) | "The quantity of life explode : the max life is way too large. We need a solution to make it not append : add some stats -> defense, penetration for every living creature. This way damage and health will explode less. Ask me about these new stats, also i propose a new way to calculate the power : power = squareroot(health*defense)*strength*penetration." Asked, they chose: points, where 10 points of penetration above the defense double the damage; each species its own mix, and attacks that pierce; raised by the gear. Built in 6.10.0; seeing it, "Isn't it odd that a boss has less health than its weakest specie in the same zone ? (Im thinking if the rat king)": bosses now have more health than every ordinary species of their zone, with less defense |
| Explanations (2026-12-27) | "Add explanation in game on consumables : potions, powers" |
| Numbers on screen (2026-12-27) | "I updated what is shown using the editor ui, make these settings the new base seetings": health, damage and heals show in numbers |
| Houses (2026-12-27) | "Later i would want houses to be really useful, thus we can enter them and encounter more npcs." |
| Quests of each, again (2026-12-27) | "Cities will be huge thus there can be a lot of quests (change the old thing i saidf about the number of quests : any number per village / city as long as we have good ideas but villages will have less)" |
| Altars (2026-12-27) | "Altars will be replaced by enclosed areas, by fences, by walls or by natural barriers to keep the elites from exiting (for the role play)" |
| Lairs (2026-12-27) | "Mini bosses and bosses will live in caves or castles or mansions or lakes or anything that can be entered like an house, we will have to kill some of the best species of the zone in the corridor before reaching the mini boss / boss" |
| Who heals at the camp (2026-12-27) | "When we are in a city / village, resting army should heal. But only the ones that rests, the pet or the ones we call to kill npcs should not still heal." |
| A rival's army (2026-12-27) | "I just saw a rivals entering the village and its army didn't go to the resting point." |
| Who has a quest (2026-12-27) | "If a npc is waiting at a village / city to give us a quest we should see it on the map with a \"!\"" |
| Boss, hero or army (2026-12-27) | "Make mini bosses and bosses bigger so that fewer can hit at once when they are in our army so that the stongest normal specie of a zone is the best way to beat the boss, also make heroes have a longer range so MINI bosses are good as heroes and worse than normal strongest species when in army. Or another way is to keep the same visual sizes but changing the hitbox of species so that they fit what i want." |
| Why bosses are weaker in an army (2026-12-27) | "The justification behind reducing the power of army version of mini bosses and bosses is that they are lone wolves (its an expression) and they are better when they are the only one of their specie, also converting créatures into heroes gives their full potential" |
| Keys that several controls have (2026-12-27) | "instead of removing the key of the control that has the same key as the one we selectionned, make the keys red so that we can see controls that has the same keys" |
| The rivals' armies on their way (2026-12-27) | "Why the army of other rivals doesn't have the a* algorithme that help them follow their shaman ?" |
| Bosses in an army, again (2026-12-27) | "I want the army version of bosses and mini bosses to be a little stronger than the best normal specie of the zone." |
| A boss falls (2026-12-27) | "I want a little animation when we kill the boss of a zone and semi-discovers the full zone in the map" |
| The stranger's tracks (2026-12-27) | "make sure the feet traces becomes next to the road that way we can't miss them when explorijng the world (we are often on the road), the stranger quest is no longer given by the elder, we bump into this quest naturally by exploring the game." |
| Killing a village (2026-12-27) | "Killing everyone in a village or a city before the morning (when they regenerate) should do something, like leading you toward the dark path and making the zone darker because of the corruption you spread slowly by killing everyone (this works one time per zone), you can enter in the dark arc only if you have killed everyone in every zone before having the great power of the dragon : if you haven't killed everyone before, the great power forbid you from destroying villages and cities, otherwise the great power allow you to destroy everything" |
| Making things from materials | Later, with the Smith |
| Helping the stranger | A price later |
| Fighting beside a member | Shared, as allies share today |
| Killing a member | Enemies until the cycle ends, "but every members of the cult are not aware instantly : they have to warn each other". Only if someone saw. The one killed forgets |
| Leaving the cult | One or two members can be convinced |
| Easy | "The cult waits for you and the mode is called history, not easy", then: Story. Since 2026-12-27 there is no easy mode, above |
| No rivals | No longer: at least one member. Since 2026-12-26 always all five: "the cult is always in the game, so we have no choice to have them all 5 in our game" |
| Awake phoenix | Its old strength |
| How long a great power lasts | "The great power is kept even after having killed the cult : you can choose to play freely and destroy the world. Until the world is destroyed and a new cycle starts." |
| Broken ground | "Never comes back, everything can be destroyed." All but the last hut. "Broken ground are broken-styled tiles, still walkable" |
| After a victory | The corrupted world is also offered in the menu |
| The great destruction | About 45 minutes a zone; a fallen zone is not won back in the same cycle, but still played |
| The dragon killed in its sleep | The corrupted cycle starts over, darker |
| Third cycle | The restored world, harder: the two worlds take turns |
| Members in the corrupted cycle | Always come back, until the dragon wakes |
| The corrupted look | All drawn anew |
| The cult of the light | The people of the ruins |
| Who destroyed the world | Learnt little by little, in the ruins |
| Endless Survival | The Trainer's arena |
| Several players | Two on one computer first; betrayal always possible; the great power is for the first who takes it; a traitor can join the cult |
| Heroes of the late bosses | Leave the 60 kills |

### The user's list, 2026-12-28, in their words

What becomes of each line is in PLAN-RPG.md, "The user's list of 2026-12-28".

- **Language:** "Checkpoint can stay checkpoint in french (its better than "borne")"
- **Guide:** "The guide should be empty at the start and fill progressively when you discover new things (not to spoil the game)"
- **The creatures:**
  - "Health can go way higher than now : between 1 and 2 million maximum is fine (for the army version). That way you can allow more health and less defense (and tune the other stats), same for strength (maximum 9999 damages, for the army version), strength higher than penetration is better (some creatures can reverse these rules but the majority no)"
  - "When they drop potion on the ground we can take them to regenerate our shaman, this also increase a counter of potions, when we reach 10 we have a full potion that can regenerate our army and us (like the ones sold but the birds)"
  - "Attacked creatures strikes back, even if they are waaaay stronger than what is attacking them. Hostile creatures always attack even if you are waaay weaker."
- **Heroes:** "Increasing the levels of heroes should improve their health, strength, defense or penetration, maximum 2 of the 4. It depends on their speciality : defense, attack... (im thinking about golems that have way more defense than health). Upgrade what fits the best species."
- **Army:** "They should not run when too far from you : they move at their speed x 1.3 when far"
- **Shamans:** "Now that they can have more than 3 kind of potions they have to choose 3 among all they have (thus they have a crate containing all their loot at villages and cities)."
- **Players:** "Add auto-trip that allows players to send their shamans to a destination : they can travel to cities or villages; they can start from anywhere; the shaman is in auto mode to travel so it walks automatically to the wanted city / village; the shaman try to avoid combat (ignore the wild); the time goes x2; the shaman follows the road; the shaman try (but can go if no other options) to avoid a zone it isn't meant to be (not enough level yet); if you bump into the phenix the auto-trip is disabled so that you can see the phenix"
- **Gear:**
  - "Only the gear should improve strength, defense and penetration, levels only improve health"
  - "There will be gear for every classes and for every zones so there will be 40 different designs, not only the planned 10 today"
- **Rivals / The cult of the shadow:**
  - "They are from the same cult but they can have divergent opinions that's why they can fight sometimes (this is only justifications)"
  - "I got the notification : the map of the elder has disappeared (but not any rivals was at the village of zone 1) -> for them to get the map they have to hurt the elder (kill it but a npc never die like shamans, they get badly hurt and come back) and then get the map from her house"
- **The mercenary:** "In french : "Une offre plus haute lui fais retourner sa veste""
- **NPCs:** "When we see the ash phenix for the first time a new quest is unlocked by the elder : learning more about this legendary creature"
- **Seller:**
  - "There is a seller : he sells potions (the actually existing) and a new one : a potion that allow to spawn a lot of elites (when you are near an altar the eiltes respawns like bosses)."
  - "He also sells a potion that allows to earn 2 heroe kill er kill"
  - "Speed potion"
- **Birds:** "We always now where are the level one birds, not the other ones"
- **Brannoc:** "Check the text he says"
- **The elder:** "Check the explanations about the other shamans that are not helped by anything"
- **Pip:** "The font size of our choices"
- **The stranger:**
  - "The feet path for the stranger quest is weird (go on a side of the road and go on the other side sometimes) and not enough curvy / random : add noises to the placement of feet and make it more curvy around corners, this apply to a lot of things (not everything), perfectly straight lines are not really beautiful often."
  - "What the stranger means by "Quand tu recommenceras tu ne me verra plus près du feu ... ?" (the english version says the same in english)"
- **UI:**
  - "I want every damages to be displayed"
  - "there will be no leaderboard displayed for players (only debug) later"
  - "The mouse should not be a mouse but something that fits more the game"
  - "MMake the full screen different : i don't want black vertical bars anymore : full screen may have a bigger view if necessary : don't stretch the view"
  - "For the danger indication i want true gold stars, not the current "*""
  - "Does the current ui fit the game ? Is the design going along with the design of the creatures, shamans, ground ? Propose upgrades"
- **Animation:**
  - "Bosses, mini bosses and elites don't appear from nowhere, there must be an animation when they spawn : digging from the ground, descending the sky, coming from the forest, ..."
  - "The designs of species are made weirdly : we see their design slide over their skin, like if we were focusing our camera on a zone of a bigger design that never change in the animation (ask if you don't understand), make a tool to detect that : different colored dots of the designs should be at the same distance from the border of the design (the border of the skin, not the border of the 32x32 picture) for every frames of the animation"
- **Phone:** "For the ui i want every button to be at the right (because at the left we have the joystick and our inch is taken by that, our right inch is free)"

### A rule for the whole world, 2026-12-28, in their words

"One thing to remember : every action should have its real causes and consequences when the game is finished. No things happen by magic in this world unless justified by the story." What still does is listed in PLAN-RPG.md, "What still happens by magic".

### The story of the world, 2026-12-28, in their words

- "One story line : once the world was not separated into zones, but when the dragon came he made up these gates that separate zones and the cities were separated this way. Some cities fell because they relied on some resources the others cities brought them. Only remain villages there. The rivals have the same goel after all : free every city and villages. But they also want to modify the heart of the world and this is bad."
- Why there is always another boss after one is beaten: "The dragon keep them alive because they are its guards."
- After the dragon's fall: "No, never again, but the mini bosses that waits into their lairs and not near gates are abandoned by the dragon because useless to it. So they appear again by walking to their lairs. When the dragon is fallen they are not affected"
- The dragon as a hero: "The dragon should not be a heroe anymore, nor a pet. The warning for guards is fine. But the phenix can be a heroe, so a pet too." (It replaces "Dragon and phenix is autorized" of 2026-12-25.)
- Then, later the same day: "I go back on my decision : yes as today, if someone wants the dragon as heroe they need to beat the cycle three times (new achievement), they can have it in their army. The pure dragon is an older dragon that the cycle one's dragon had stolen its power."
- Then, replacing the older dragon: "Yes pet too. No another idea for the pure dragon : the pure dragon is the child of the dragon that has fallen in cycle one, it is pure because the great power is not in its body. The great power consumes the body and will of the body it is in."
- On what the power does to the child: "Really good idea of you : My proposal is to use this. The child wakes and its light restores the world, but over time the power consumes it like its parent. It then becomes the Ember Dragon of the next cycle and makes the gates again, which explains why the two worlds keep taking turns"
- Only one of each: "there must be only one dragon and one phenix at once in the game. Wether the dragon is in your army or as heroe or in the wild, same for the phenix : it respawns from its ashes and once you make it your heroe there is no wild phenix. To farm the phenix you have to take other heroes."
- Who falls: "They were badly hurt, never dead [...]; you could see who carries and heals them or they crawl on the ground until they reach their home and bed (remind that we will be able to enter houses)"

### The user's notes, 2026-12-28 to 2026-12-31, in their words

What becomes of each line is in PLAN-RPG.md, "The two cycles, the dragon and the phoenix" and "The user's notes of 2026-12-28 to 2026-12-31".

Said just before, on the two creatures:

- "Yes, same rules. The dragon : once dead in our army and we don't have its heroe it doesn't respawns; once dead in our army as heroe it respawns in zone 10 where it was waiting before, then it flies to us and the heroe is back this way. The further we are from zone 10 and the more we have to wait for the dragon to be back (the dragon really fly to us), if we are in a cycle-one-like cycle the dragon waits in zone 10 even if we have the heroe until we beat it or a rival beats it. The last one to beat it have it in its army / army as heroe. For the phenix it is different : the last one to have beaten it have its power and its heroe if beaten enough; we must have its heroe to have it in our army; never in our army as army, only as heroe. We can't have both phenix and dragon in our army (otherwise we would be consumed instantly by their power)"
- "When we have beaten the phenix or dragon enough and can have its heroe, the heroe is selected automatically against the weakest heroe we had selected. even if we are not at our hut."

Then the notes themselves:

#### 27/12/2026 Not sent
#### Corrections :
- Heroe for dragon and phenix means when they are in an army they are stronger like heroes does but they are never heroes in a cycle-one-like cycle (=hope-cycle).
- Hope-cycle : dragon and phenix always in an army or wild, never as heroe and never dead.
- Dark-cycle : dragon and phenix can be pet (not heroes) if we have unlocked their heroe while in hope-cycle, we have to choose between the dragon and the phenix as pet (we can change when we want by calling them with a whistle). Always one pet at once, never more.

#### Dragon
#### Hope cycle
- There is always one ember dragon (not more not less) in a cycle-one-like cycle (=hope-cycle), it never dies unless the world is destroyed and its great power consumes the dragon and the shaman owning it (but before dying it lays an egg : its child).
- The last shaman to have beaten the dragon (wild or in an army) have the dragon in its army (and have +1 heroe kill for this).
- If the dragon dies or the shaman owning the dragon dies, or abandon run (and another shaman haven't beaten them) the dragon flies back to its spawn.
- The great powers lives in the body of the dragon and the phenix, a shaman have a great power by having them in its army (never both at once) because they are linked with their owner shaman.

#### Dark cycle
- In a cycle-two-like cycle (=dark-cycle) the dragon can be in the army of the shaman as pet (its an ember dragon and the pure dragon is different), there can be many ember dragon pet in the dark-cycle (one per shaman).
- Its great power in dark-cycle is contained in the body of the shaman that destroyed the world.

#### Phenix
#### Hope cycle
- There is always one phenix (not more not less) in a cycle-one-like cycle (=hope-cycle), it never dies, it borns again from its ashes.
- The last shaman to have beaten the phenix (wild or in an army) have the phenix in its army (and have +1 heroe kill).
- If the phenix dies or the shaman owning the phenix dies, or abandon run (and another shaman haven't beaten them) the phenix flies like normal.
- We can always see the phenix in the map by earning the phenix-amulet given by the elder when the world is in its apocalypse cycle (between hope-cycle and dark-cycle : when the dragon has been beaten and the great power is awake)

#### Dark cycle
- In a cycle-two-like cycle (=dark-cycle) the phenix can be in the army of the shaman as pet (its a hope-cycle phenix and the corrupted phenix is different), there can be many hope-cycle phenix pet in the dark-cycle (one per shaman).
- Its great power is asleep because the great power of the dragon is sealed in the body of the shaman that destroyed the world.

#### 28/12/2026
Found some issues (check them)
#### Idea
Make sure when a zone is finished we can go back to it later to gain something :
- new quests unlocked later
- bonus when we have every heroe of a zone
- another bonus when an heroe is level 20 (add a potion that allow to make the wild spawn x3 faster and another that attract every species near us : like pheromone. Maybe a* pathfinding for the wild will be necessary here, mini bosses and bosses spawns x3 faster too and elites too the night)
- quests that asks us to go back to previous zones
- the gates have health and defense, in the weaker zone we are too weak to open them by force, we need the key, but from the strong zone we can destroy the gate because they are weaker than our army
- How to make sure some quests in every villages and cities are mandatory to do otherwise you will struggle a lot to go forward ?
    - Some gear can only be earned through these quests
    - Everytime we should learn something that make our trip easier we should learn it through the quests : powers, heroe, gear, potions, ...

#### Potential bugs
- The power calculation may not be perfect : the rivals farm scorpions in zone 4 instead of sand worms to defeat bosses (it seems, not sure about that)
- The dunes sphynx's lairs is half in the walls of another zone

#### Strategy
- Zones 4 leads to zone 5, but zone 5 is reachable from zone 2, we can farm the species of zone 5 before killing the boss. Same for the other higher zones, it reduces the time necessary to beat a zone by a lot so we will need to find solutions :
    - Killing a boss make us able to tame the species in the next zone because they see us as worthy, otherwise they can be killed but never tamed (the heroe still gains levels and we can call it), this allow to farm stronger species to level up our shaman and buy stronger gear from the next zones but it is not too fast that way
    - The gear's power of the next zone is fully unlocked when the boss of the zone is killed once. Full attack strength, .... Having the gear of the next zone should remain better than having the one of the current zone but make it not too strong while the boss hasn't be killed.
    - Most of the quests from the zone we haven't unlocked yet are inaccessible because npcs judges that we are too weak to do them

#### Gear
- The bonuses of old gear addup with the ones you wear now.
- When you float above water with the wings you should encounter flying species. Also non flying species should not be able to follow you : they move around the water to reach you (and they move at 2x you speed)

#### UI
- Zone 4 has so many species that we can't see them all in the heroe tab
- Message to say that you should buy birds detector because the one you had is broken now

#### Leaderboard
The leaderboard should only take into account the raw power to sort shamans, not how many bosses beaten and other.

#### Logic
When we tame stronger species than the ones in our army, the removed ones from our army doesn't disappear, they go back to their spot in their zone and are wild again (they wait 10 seconds before becoming wild again), if they are far enough they disappear too (because no shaman near)

#### Song
We need more songs : at least 3 per zone because it is too repetitive, display in debug mode (F10) which song is playing so that i can talk about them

#### Army
When they are far from their shaman they walk at x1.2 the speed of the shaman (that way they are able to catch up)

#### License
Add a license that prevent anyone from selling the game (only my should be able to sell the game)

#### Curve
For the rpg the curve will be way slower :
- the first specie of zone n+1 is only as strong as the 3thrd weakest or 4th weakest specie of the zone n
- the maximum health of the heroe we have should be 9999, same for the shaman, wild can have way more
- the maximum strength for species should be 9999, same for shaman
- the maximum damage inflicted at once by species and in our army or not is max 9999

#### 31/12/2026
#### Problems
- The compiler for phone has an error
- The designes of the magma titan and the magma golem are almost the same
- Some species are variants of other species : mole, deep mole; drake, lava drake, ... some must be replaced by completely new species, ask me which species need to change
- I went to an isle where the phenix usually go but i didn't see it

#### Idea
- when we use our rlly sort that heals our army, our army should also rush toward us to avoid attacks (for example the ones of the dragon)
- New achievement : open the door guarded by the old grey badger
- When the gates are open we see travelers and workers on the road between two cities to send resources, like before the dragon
- There should be nests where the phenix lands

#### Animation
The dragon has a special attack but there is not a beautiful animation that go with it

#### Incremental branch
- There is no possibility to now where is the phenix at any moment when we have reached zone 10, add it
- Cycle 2 in incremental is useless : we spawn with the heroes we had in cycle 1 and enemies are only 50% stronger

## Current state

6.0.0 to 6.5.0 are built: the first powers in 6.1.0, the village in 6.2.0, the journal and five quests in 6.3.0, the stranger in 6.4.0, the user's first remarks in 6.5.0 (clearer talks, fence and guards, people who can be brought down). 6.8.0 (2026-12-26) keeps the army out of the village: it rests at a guarded camp along the fence, and the strongest creature of heroes and army walks in with its shaman. Step 1 is whole: next, the user plays and judges (four questions in PLAN-RPG.md, "How to judge it"). The questions left are at the end of PLAN-RPG.md.

6.9.0 to 6.14.1 (2026-12-27) are the user's lists, in their words above; the versions are in PLAN-RPG.md, step 1.

# Full conversation (redundant informations)

What will it take to make this game a RPG ? Is it far from this type of game ?

It's not far. JeuNerveux is already close to an action RPG with creature taming: the systems are there, but the story side is missing.

What it already has

Levels, experience, and permanent camp upgrades
Gold, armor and staff, and merchants
An army you tame, and heroes that level up to 20
An open world of ten zones, with elites, mini bosses, bosses, and a final dragon
Rivals with personalities, alliances, grudges, and contracts: many RPGs have nothing this lively
Achievements, a bestiary, seasons, and day and night

What is missing, most important first

Missing	What it takes	Size
Quests	Goals, progress, rewards, a journal, and saving them. Kills, bosses, and explored zones are already tracked.	Medium
Characters and dialogue	People who stay in the world, and conversations with choices. The rivals' talk panel is a small start.	Medium
A story	Why the shaman hunts the dragon, and what happens in each zone. This is mostly writing, and the choices are yours.	Large
Character builds	A skill tree or classes, such as beast master, spell caster, or warrior. Today, two shamans of the same level play much alike.	Medium, plus rebalancing
Real loot	An inventory, and items with different effects. Today, gear is mostly an armor and a staff that improve.	Medium, plus rebalancing
Places	Villages, caves, and dungeons. The map editor helps with the land, but interiors would be new.	Large

The hard part is less the code than the content and the balance. Builds and loot would change the 24-hour curve, so it would need tuning again. The rivals would also have to learn to use both.

Where I would start: a small version in zone 1 only, with one village, three characters, and about five quests with a journal. It changes little in the balance, and you would quickly feel whether the game is better as an RPG. If you like it, skill trees come next, then loot.

One choice shapes everything else: today the game is a race against the rivals to the dragon, while an RPG invites players to take their time. You could keep the race and make the rivals part of the story, which I prefer because it's what makes your game different. Or you could add a separate RPG mode without the race.

Which would you prefer: the race with a story, or a separate mode?

Tlaking about character builds : a warrior build would improve a lot the stats of melee species, a ranged build would improve a lot the power of ranged species and so one ? Thus melee, warrior and so one should be evenly spread ? How to make sure every build has a chance to be enjoyable ? The constraint is that we will have to farm those types of species to make our build (along with the gear).

I'll check how your species are spread today before answering.

Yes, that's the idea: each build strengthens one family of species. But the families don't need the same number of species. Each build needs one good species to farm in every zone.

Your 93 regular species today

Way of fighting	Species	Missing from
Melee	43	nowhere
Flyer	13	nowhere
Charger	11	zones 1 and 10 (the hellhound also lives in 10)
Ranged	9	zone 3
Exploder	6	several zones
Healer, splitter	5 each	several zones

So I would make four builds, not one per behavior:

Warrior: melee and chargers. The army holds the line.
Hunter: ranged. It kills from afar but is fragile up close.
Sky caller: flyers. Fast, hit and run.
Witch: poison, exploders, healers, splitters and summoners. It wins by effects.

The real problem is your ladder. Within a zone, each species is 1.6 to 3.9 times as strong as the one before it. The harpy is only the second weakest of the eight species introduced in zone 6, so even a hunter with +50% should prefer the troll. A simple bonus would therefore change almost nothing.

My fix is training: species of your build fight close to the level of the zone's strongest one. A hunter's harpy then rivals a troll, but fights differently.

To keep every build enjoyable

Change how you play, not only the numbers. For example, the hunter's arrows pierce, or the witch's dead creatures explode.
Leave room to mix. Give bonuses at 4 and 8 creatures of the family, so 12 more places stay free in an army of 20.
Make farming fair. Fill the gaps, such as a ranged species in zone 3, and give your family a better taming chance.
Let gear support the build without forcing it: a bow staff for the hunter, heavy armor for the warrior.
Allow changing builds at the camp, for essence. Choose the first one around the end of zone 1, after trying several species.
Measure it. The simulator and the F12 bot can play each build. I would aim for the dragon within about 15% of the same time, with each build having easy and hard bosses. Whether it's fun, only you can judge by playing.

I would start with only Warrior and Hunter in zones 1 to 3, because they are the most different. If both are fun there, the other two are worth making.

I would love to introduce multiplayer too, will it be compatible with our ideas ? (Keep the rivals, they are part of the game and will never disappear)

Yes, it fits well, and your rivals are the reason: the game already has several shamans in one world, each with an army, camp ranks, gear, alliances and wars. A second player would be one more shaman, beside the rivals, who stay.

How it fits our ideas

Idea	With several players
Builds	Better: a warrior holds the line while a hunter shoots from behind.
Alliances	Your new rules (divided gains, reduced power, shares of a key) work between players too, but they make playing together slower. Friends may need gentler rules.
Rivals and the race	Players can ally against the rivals, or race each other too.
Quests and story	The hardest part: who gets the reward, and what if one player is ahead? Shared quests are the simplest answer.

What makes it hard

The code assumes one player. The camera, save, camp, rewards and difficulty all refer to "the player". This is the biggest job, before any network.
The world is fully alive only near the player. Rivals farther than about 24 to 32 tiles away are worked out on paper. Two distant players need two live areas, so a stronger computer.
Network. One computer should run the game and send the others what they see. Hundreds of creatures make that real work, as do delays and lost connections.
Pause and menus. The game can't stop for everyone when one player opens the camp.
Saves. Each player needs their own shaman, but the world belongs to the host.

It's the largest project we've discussed: bigger than the builds, and it touches almost everything.

The order I would follow

Now: write new features, such as builds and quests, for "a shaman" rather than "the player". It costs little and avoids redoing them. The rivals could then use builds too.
Builds, tested alone.
Two players on one computer, with a gamepad and a shared screen. This proves the game is fun together, without any network.
Online with friends, 2 to 4 players, one of them hosting.

I would avoid big public servers: they bring hosting costs, cheating and accounts, for a game that shines with a few friends.

The main choice is whether players should be a team against the rivals, or opponents who may ally, as the rivals do. I would start with the team: it's easier to balance, and your rivals become the common enemy. Which one do you imagine?

A team against the rivals, but players can also betray each other. The goal is to kill the dragon and obtain its power : when you have it you can fight against the rivals and make sure they don't destroy the world (they are from the culte of the shadow and believe destroying the world is the best way to make it better, your goal is to prevent this). If you fail to beat the dragon the first against the rivals (now called the culte of the shadow) you can't have its power thus your only option is to kill the phenix that has a similar power and can wistand the power of the dragon and stop the great destruction. The great destruction is a real part of the game where the culte of the shadow destroys the world zone after another starting with zone 9 (zone 10 is already considered as wasted) and finishing by destroying the zone 1. You have to beat the culte of the shadow and get their great power from the dragon to stop the great destruction. Can this be compatible with a RPG ? (im worrying about the fact that players will have to hurry marbe)

Yes, it's compatible, and it's the story the game was missing. It explains the race, gives the phoenix a real role, and losing the race becomes a second story instead of a defeat.

The structure I see

The race: you and the cult both want the dragon's power.
You win it: you hold the power, and must defeat the cult before it takes it from you.
The cult wins it: the great destruction begins. You hunt the phoenix, then use its power to stop the cult.

Your worry about hurrying is justified. RPG players like to explore, and a hidden clock punishes them. But the pressure can be fair:

No hurry before the dragon falls. The race lasts about 24 hours of play, and players can slow the cult by beating its members, breaking its alliances or stealing its gate keys.
Always show where things stand: "The cult has reached zone 7". Pressure you can see is exciting; pressure you discover too late is unfair.
Destroy by steps, not by a constant clock. Each zone falls after a ritual that players can interrupt, which wins time. I would try about 45 minutes a zone, so over 6 hours for zones 9 to 1.
Let the difficulty choose the speed, with a calm mode where the cult waits for your progress.

Problems to solve

Problem	My suggestion
Destroyed zones take their species, camps and quests with them	They become shadow lands: dangerous, with corrupted species worth farming
A weak player could be stuck when the destruction starts	The phoenix's trail gives strong rewards, to catch up
Why would a kind or honorable rival destroy the world?	Each has its own reason: the Kind one wants to end suffering, the Mercenary is paid. Some could be convinced to leave the cult
Betrayal between players can ruin a friend's 20 hours	Only one can hold the dragon's power, so betrayal has a reason; allow it only if everyone agreed at the start
What happens if zone 1 falls?	A real bad ending, then a new cycle that keeps something

The rivals who can change sides are my favorite part: your personalities and alliances already exist, and they would become the heart of the story.

To test it cheaply: build only the great destruction first, on a save where the cult has just killed the dragon. If those hours are tense but not stressful, the rest is worth building.

One question decides the tone: if zone 1 is destroyed, is the save lost for good, or does a new cycle begin? I would choose the new cycle.

If zone 1 is lost a new cycle begins but this time you are from the culte of the light that wants to restore the past world (the world now is corrupted) by freeing the pure dragon (in zone 10) that will bring light to the world. The culte of the shadow starts from scratch like you and want to stop you (by killing the guardian of the pure dragon first and then killing the pure dragon) (because they won centuries ago and forgot their past power). Is this possible ?

Yes, it's possible, and it's a strong idea: losing opens the second half of the story, and the cult's amnesia explains why everyone starts from zero again.

It reuses a lot of what exists

The game already restarts everything in a new cycle, rivals included.
The island, zones, camps and builds stay the same. The corrupted world is mostly new colors, corrupted species and new texts.
The race stays too, but reversed: before, both sides wanted to kill the dragon. Now you want to free it, and the cult wants to kill it.

What is new to build

The guardian of the pure dragon, and its fight
The freeing itself: I would make it a ritual to defend against the cult, not one more boss to kill
The light returning, zone by zone: the great destruction played backwards, so much of the same work serves twice
The corrupted look of ten zones and their species, the largest part

One point to clear up: the guardian. If the cult must kill it to reach the dragon, what do you do with it? I would let you choose:

Protect it from the cult, and it helps you free the dragon.
Defeat it yourself if the cult is too close: faster, but you do the ritual without its help.

Two risks

Players who win the first cycle would never see this story. Let them reach it too: after a victory, offer "What if the shadow had won?" as a new game.
Repeating the same 24 hours could tire. The second cycle needs its own surprises: zones with other species, light powers for your builds, and ruins that tell what happened in your lost game, such as the place where your old shaman fell.

And if the cult wins again? I would let the corrupted cycle start over, a little darker, until someone frees the dragon. That gives three endings:

Ending	How
The world saved	You stop the shadow in the first cycle
The world restored	You free the pure dragon in the corrupted one
The long night	The shadow wins again, and the cycle repeats

The whole story is now big, so I would build it in this order: the race with the cult's story, the great destruction, then the corrupted world. Each part is already a complete game if you stop there.

Do you want me to write all these ideas into a design document, so that nothing gets lost?

One last thing : the guardian may be the phenix that was before an ally to stop the cult of the shadow and is now our biggest enemy : we can't perform the ritual while the dragon is not freed. The ritual is to wake up the pure dragon but we have to kill every disturbances around, like the dark phenix.

Yes, and it's better than my version: the ally who could save the first world becomes the jailer of the second. It replaces my idea of choosing whether to protect the guardian: the dark phoenix must fall.

Why it turned dark: in the lost world, the phoenix was the last power able to stop the cult. When zone 1 fell, the shadow took it and set it to guard the pure dragon. If the player had killed it for its power and still lost, it's even stronger: it rose from its ashes, corrupted, partly because of you.

How the end would play, as I understand it

Clear the disturbances. Corrupted creatures and shadow altars around zone 10 keep the dragon asleep.
Kill the dark phoenix. The dragon is freed from its guard, but still sleeps.
Perform the ritual to wake it, while the cult attacks to kill it in its sleep.
The dragon wakes, and light returns zone by zone.

The cult needs the phoenix dead too, since it stands between them and the dragon. That gives a tense choice: let them weaken it and strike at the right moment, or attack first and face them tired. If they kill it, you must hurry to protect the dragon. This also explains why they fight their own creature: they forgot they made it.

Two things to take care of

The phoenix is reborn. Today it already rises once per fight, at half health. The dark one could come back until its altars are destroyed, which makes step 1 matter.
Players must know it before they fight it. In the first cycle, show the phoenix early, flying over the zones, even to those who win the race. Otherwise its fall means nothing to them.

It could also end well: once the dragon wakes, its light purifies the phoenix, which flies again over the restored world. That would be a beautiful last image.

So yes, it all holds together: the dragon and the phoenix swap roles between the two cycles. Shall I write the whole design into a document in the project, from the builds to this ending?

Yes, write the whole design into a document, keep every details, we will make it clearer later.

I wrote the whole design in FEATURE-RPG.md, in the project's main folder. Nothing in the game changed, and the file isn't committed or pushed.

It covers:

What makes the game an RPG already, and what is missing
The four builds, the ladder problem, and how to keep each build enjoyable
Multiplayer: the team, betrayal, and what makes it hard
Both cycles of the story, from the cult of the shadow to the dark phoenix and the pure dragon
The endings, the risks, and an order of work

Your ideas are marked [user] and mine [idea], so you can see what you decided and what is only a suggestion. I counted the species again: the numbers I gave you were right.

I also added a "To settle" list, with questions we haven't answered yet. These three matter most:

How is the cult beaten for good? Today a rival comes back 10 seconds after its death.
What does the dragon's power do in play? It's the prize of the whole race, so it must feel huge.
What becomes of alliances with rivals in the first cycle, now that they are the cult?

I would start with the first one, because the end of both cycles depends on it. How do you imagine the cult's final defeat?

FEATURE-RPG.md
The culte is beaten for good when you manage to kill them while having the power of the dragon or the power of the phenix in the first cycle. In the nextcycles they are beaten when the pure dragon is woke up, because the pure dragon hates what they did to the world and him.
The dragon power gives god like powers to the shaman : he is able to make storms, lasers, meteorites fall on the world and kill the culte. The tiles are truly destroyed and then restored after a little while. This is important to give beautiful visuals.
They are not allied with you, but you can interact with them as long as you didn't showed that you want to stop them : you can sell, buy, fight with them against species to farm. But as soon as you tried to attack them they remember and are hostile for a while. If you kill one of them once they are always hostile and now you want to stop them so no interactions anymore (only fight them)

These answers settle the three big questions, and they fit together well. I added them to FEATURE-RPG.md, with your rules marked [user]. The file is still not committed.

The final defeat is clear now: without a great power, the cult always comes back; with it, each death is final. I would show how many members are left, and give the last one its own scene. In the second cycle, the dragon's anger is a fine reward for the ritual.

The dragon's power will be the most beautiful moment of the game, but a god against ordinary shamans wins too easily. The cult needs an answer, such as shadow shields to break or a last stand in zone 10. Destroying tiles and restoring them looks feasible, with one rule: never destroy gates, camps or quest places, and never leave anyone stuck in a crater.

The relations are my favorite part, because they create a real choice: use the cult to grow, or strike early and lose everything it offers. Since the first kill can't be undone, the game should warn you before it.

This changes two things in today's game:

You could no longer ally with rivals. Easy mode is built on that, so it needs a new meaning. Your new alliance rules (#60, #62 and #63) would still serve the rivals among themselves, and players together.
Rivals can attack you first today, such as the Traitor or the Honorable with its challenge. If you kill one while defending yourself, it would be unfair to lose all relations.

For the second point, I suggest that only a fight you started makes them enemies for good. Do you agree, or should any kill count?

FEATURE-RPG.md

I agree, only a fight I started counts, thus a warning should show in red in the hud to tell the player that killing the member will be impossible to undone

Both rules are now in FEATURE-RPG.md:

Only a fight you started counts. Killing a member in self-defence leaves your relations open.
A red warning in the HUD appears during a fight you started, for example: "Killing Mira can never be undone: the cult will be your enemy for good."

I added three suggestions of mine:

The warning stays for the whole fight and pulses when the member is nearly dead, because that's when you must decide.
You must be able to stop in time. Turning off the attack order (R) calls your army back. Otherwise the warning would come too late to be useful.
An accidental hit doesn't count as starting a fight, such as an arrow that strikes a member while you farm together.

One case is still open: a member attacks you, then runs away, and you chase and kill it. Is that still self-defence? I would say yes while it's hostile to you. Once it has calmed down, attacking it again is a fight you started, and the red warning appears. That way the warning always tells you which case you're in: no red text, no lasting consequence.

FEATURE-RPG.md

Yes, chasing it while it's hostile is still self-defence

It's in FEATURE-RPG.md: chasing a member that attacked you is self-defence for as long as it's hostile. Once it has calmed down, attacking it again is a fight you started, and the red warning appears.

That settles how relations with the cult break. The rest of the "To settle" list can wait until you want to come back to it.

FEATURE-RPG.md

Make sure everything we discussed is in the .md file in a way or another, i want every details. Ten commit

Everything we discussed is now in FEATURE-RPG.md, and it's committed on your phone branch (1b5f7a9). It isn't pushed. The commit holds only this file, and the project's automatic check passed.

I went back through the conversation and added what was missing:

Why a race and an RPG pull against each other, and why the race is worth keeping
Why the players start as a team, and how big the multiplayer project is
The phoenix's change from easter egg to real role
The words of the red warning, and how it pulses near the end
Why the cult fights the creature it made, and how its lost memory explains the new start
Your decision that losing zone 1 starts a new cycle instead of losing the save
The idea we dropped, protecting the guardian, so we remember why

I also corrected one line: players slow the cult by breaking the alliances between its members, since you can't ally with them yourself.

Your rules are marked [user] and my suggestions [idea]. The open questions are under "To settle", for when you want to make it clearer.

The Game version handoff status works on the same branch, so it will find this extra commit there. It touches none of the game's files.

## The user's answers of 2026-12-31

Asked about what did not fit together in the notes of 2026-12-31:

- Does the dragon or phoenix one has beaten take one of the five hero places in a hope cycle? "No place": it joins the army as a creature as strong as a hero.
- How to beat the only phoenix again? "Let it go": it flies over the islets again.
- Do the guards of the gates come back when the dragon is wild again? "Yes, while it is wild".
- When is the dragon as strong as a hero? "Three defeats", also in one cycle.
- Which species are replaced? "Deep Mole, Lava Drake, Magma Titan"; "Wolves" (Thorn, Frost and Ash Wolf), "Owls and hawks" (Shadow Owl, Snow Owl, Thunder Hawk); "Stags and mammoths" (Elder Stag, Aurora Stag, Frost Mammoth). Not the Sun Scarab, the slimes, the golems, the scorpions and beetles, the trolls and spiders, the worms.
- The licence? "All rights reserved, is it an issue that the first commits have in it the MIT license ?"
