# FEATURE-RPG

Design notes of 2026-12-25: JeuNerveux as an RPG, with builds, a story and several players. **Nothing here is built.** Everything
said is kept, to be made clearer later.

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
- [user, question] Should the families be evenly spread? Answer [idea]: no, but **each build needs one good species to farm in every
  zone**.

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
everyone agreed at the start.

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
- [user] Tiles are truly destroyed, then restored after a little while. Important, for beautiful visuals.
- [idea] The cult needs an answer, or the end is a formality: it gathers in zone 10, with shadow shields to break, or its own rituals.
- [idea] The phoenix's power is similar but looks its own: fire, wings, one rebirth. In that story the cult holds the dragon's power, so
  the last fight is power against power, both destroying the ground.
- [idea] Destroyed ground: never the gates, camps or quest places; nobody stays stuck in a crater or under ground that comes back;
  the slow computer mode shows fewer effects.

### Relations with the cult

- [user] No alliance with them. But as long as the player has not shown they want to stop them, they can interact: sell, buy, fight side by
  side against species to farm.
- [user] Trying to attack them: they remember, and are hostile for a while.
- [user] Killing one of them once: they are always hostile, and there are no interactions any more, only fights.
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
- [user] The cult of the shadow starts from scratch too: it won centuries ago and forgot its past power. It wants to stop the player by
  killing the guardian of the pure dragon, then the pure dragon.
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

- Losing opens the second half of the story, so those who win the first cycle would never see it. Offer "What if the shadow had won?" as a new game.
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
- What if the player kills the phoenix before the dragon falls?
- With several players: who takes the dragon's power, and can a traitor join the cult?
- Can a zone destroyed in the first cycle be won back?
- What does the second cycle keep from the first?
- A new game without rivals is possible today: who is the cult then?
- The existing Endless mode: any place in the story?

## Current state

Design only. Next step: make it clearer with the user, starting with "To settle" (first answers of the user added the same day).
