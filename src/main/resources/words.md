# The game's words

How things are called in The Dark Cult's Hope: on screen, in the documents and between us. One thing, one word. The game shows this list too
(the guide, on the title screen and in the pause menu): it reads this very file, all but the last column, which is for whoever
reads the code.

## Shamans

| Word | What it is | In the code |
|---|---|---|
| Shaman | Who leads creatures: the player or a rival. Both live by the same rules. | a `Unit` with no `type` |
| Player | You: the shaman you move. | `World.player` |
| Rival | A shaman the game plays. Up to five in a save, each with its own personality. | `BotShaman` |
| Personality | How a rival treats the others: Kind, Traitor, Honorable, Vengeful or Mercenary. | `Personality` |
| Party | A shaman, their army and their heroes. | a team |
| Class | What a shaman chose to be, at a camp hut or with the Trainer: a Warrior or a Hunter. It changes the way their army fights, and is kept after a death. | `ShamanClass`, `Build` |
| Warrior | The class that leads close fighters. The army takes less damage and stands between the shaman and the foes. | `ShamanClass.WARRIOR` |
| Hunter | The class that leads shooters. The army attacks faster and shoots while it walks back. | `ShamanClass.HUNTER` |
| Ally | A shaman at peace with you for a few minutes. In the same zone, all that a kill brings is divided between you, and each keeps a part of its total power only. | `Diplomacy`, `Allies` |
| Enemy | A shaman your party can fight: after a hit, a challenge, a war or a betrayal. | `Diplomacy` |
| Level | How far a shaman is: it brings health and a larger army. | `World.level` |
| Difficulty | How the rivals treat you: Normal, Hard or Abomination. The creatures are the same in all three. | `Difficulty` |

## Creatures

| Word | What it is | In the code |
|---|---|---|
| Creature | One animal or monster, wild or tamed. | `Unit` |
| Species | What a creature is: a Mouse, a Bog Slime, the Rat King. Each has its line in the bestiary. | `AnimalType`, `creatures.csv` |
| Regular species | A species that roams its zone in packs. | `AnimalType` |
| Pack | Wild creatures that live and fight together, behind their leader. | `WildPack` |
| Elite | A stronger species, three in each zone. It lives alone in its enclosure; some roam at night. | `isElite` |
| Mini boss | The guard of a side gate or of a lair, with its escort. Each has one place on the island, never two. | a guard, `isMiniBoss` |
| Boss | The strongest species of a zone, at the gate to the next one. Ten zones, ten bosses. | `isZoneBoss` |
| Escort | The creatures that come with a boss or a mini boss. | `escort` |
| Ember Dragon | The boss of the last zone. Beating it before the rivals do is the goal of the adventure. | `ember_dragon` |
| Ashborn Phoenix | A legend that flies from islet to islet. A secret to find, not the goal. | `Phoenix` |

## Army

| Word | What it is | In the code |
|---|---|---|
| Tame | A creature your party beats may join you. Elites, mini bosses and bosses always do. | `World.joinWhereItFell` |
| Army | The tamed creatures that follow a shaman. It is lost when the run ends. | `army.minions` |
| Close fighter | A creature that bites, hits or charges: the family of the Warrior. | `melee`, `charger` |
| Shooter | A creature that shoots from afar: the family of the Hunter. | `ranged` |
| Family | The species of a class. Each creature of it with you, heroes too, makes the class stronger, up to 12. | `ClassBonus.family` |
| Training | What a Hunter's shooters learn from the wild shooters their party beats. The shaman's level is its limit. | `Build.training` |
| Hero | A copy of a species that you keep for good, with a gold crown. Kills of that species unlock it, then raise its level. | `HeroRoster` |
| Lone wolf | What a mini boss or a boss is: at its best as the only one of its species. In the army it holds back, a little stronger than its zone's best ordinary species; as a hero it gives all it has. | `armyShare` |
| Deployed | A hero that walks with you: five at most, chosen at a camp hut. | `heroes.deployed` |
| Companions | The creatures a run starts with. A camp upgrade brings more of them. | `Upgrade.COMPANIONS` |
| Ability | What the shaman calls out: Rally, War Cry, Spirit Bolt. | `Abilities` |
| Power | What a boss teaches a shaman who fights it: called out by hand, it lasts a few seconds. Each class has its own, one at a time, chosen at a camp hut. | `Power`, `PowerUse` |

## Stats

| Word | What it is | In the code |
|---|---|---|
| Health | What a creature or a shaman can lose before it falls. | `Unit.hp` |
| Defense | Points that make the blows it takes weaker. Each 10 points of defense above the penetration of a blow halve what it takes. | `Points.defense` |
| Strength | The health a blow takes when its penetration equals the defense it meets. | `Unit.dmg` |
| Penetration | Points that make a blow go through. Each 10 points of penetration above the defense it meets double what it takes. | `Points.penetration` |
| Shell | More defense than others as strong, and less health. Golems, knights and beetles have one; bears, trolls and bosses are the reverse: much health, less defense. Venom and piercing shots go through half of it. | `AnimalType.shell` |
| Total power | The four in one number: the square root of health times defense, times strength, times penetration. | `Stats.power` |

## Places

| Word | What it is | In the code |
|---|---|---|
| Zone | One of the ten lands of the island, each harder than the one before. | `WorldInfo.names` |
| Village | Four people around the first camp hut, to talk to: an Elder, a Trainer who lends an army for one fight, a Smith, a Keeper. They remember what you say and do. | `Village`, `Talk` |
| Fence | What closes a village. Shamans and the wild on the ground go through its gates; your army stays outside. | `Fence`, `Plot` |
| Army camp | Tents around a fire along the fence, far from the gates, where your army rests while you are in the village. Only your strongest creature walks in with you. | `ArmyCamp` |
| Guard | One of the village with a sword and a shield, who walks its roads or watches over the army's camp, and fights the wild that gets in, and your army if you attack. | `Guard`, `Watch` |
| Gravel road | What leads from the camp hut to each door of a village and out of its gates. | `GravelRoads`, `Plot` |
| Quest | What one of the village asks, for a reward. The journal keeps them all; one is followed on the screen and the maps. | `Quests` |
| Stranger | A member of the cult who waits by a fire in the second zone, with an offer: one of the rivals, or a visitor when none can be there. | `Stranger`, `Trail` |
| Journal | The list of your quests, what each asks and what you found out. | `JournalPanel` |
| Gate | The way from a zone to the next. A shaman with its key opens it for everyone, for good. | `WorldInfo.Gate` |
| Side gate | A short cut between two zones, with a key of its own. | `sideGates` |
| Key | What opens a gate. The zone's boss gives it, or the mini boss of a side gate; allies who beat it together get an equal part each. | `GateKeys` |
| Lair | The place of a mini boss that keeps no gate, off the road. | `lairs` |
| Altar | Where a mini boss or a boss stands. | a guard's place |
| Enclosure | Where an elite lives: a clearing shut in by its zone's trees, rocks or crystals, with a way in between two skulls. The elite never leaves it. | `Enclosures`, an elite spot |
| Ring | The circle around a boss's or a mini boss's altar. Beaten, it comes back later, or at once if you stay in its ring. | `BossCall` |
| Camp hut | A house where a shaman heals, buys upgrades and changes heroes. One at the start, one at each waystone. | `atCampHut` |
| Dark path | What the player walks by leaving nobody standing in a zone's village before the morning. One step a zone, which stays in the shadow. | `DarkPath` |
| Waystone | The entrance of a zone where a run can start, once you have beaten the boss before it and the gate is open. | `waystoneSpot` |
| Roost | Where merchant birds spend a season. | `Merchants.roostOf` |
| Islet | A small island at sea, reached with Wind Feathers. | `WorldInfo.islands` |

## Maps

| Word | What it is | In the code |
|---|---|---|
| Interest point | What the maps mark: gates, enclosures and altars. Merchants, birds, are marked only once seen. | `Landmarks` |
| Explored | Clear land: you have been near. | `Exploration`, `explored` |
| Glimpsed | Darkened land: seen from afar, or its zone's boss is beaten. | `Exploration`, `glimpsed` |
| Unknown | Black land. An interest point there is a question mark. | `anywhere` |

## A game

| Word | What it is | In the code |
|---|---|---|
| Adventure | The island, from the first zone to the Ember Dragon. | `AdventureMode` |
| Endless | The arena, wave after wave, as long as you last. | `EndlessMode` |
| Save | One adventure and all it keeps: camp, heroes, gates, rivals. Six at most. | `SaveData` |
| Run | From a waystone to your fall, or until you end it. | `SaveData.RunState` |
| Cycle | From a new island to the fall of the Ember Dragon. The next one is harder, and the rivals start again. | `SaveData.cycle` |
| Experience | What kills bring to rise in level. | `World.xp` |
| Essence | What kills bring to buy camp upgrades. | `SaveData.essence` |
| Gold | What kills bring to buy from the merchants. | `SaveData.gold` |
| Rank | What a thing earned or sold is worth, told by the colour of its name: Normal, Rare, Epic, Legendary. Potions, powers, gold and essence have a colour of their own. | `Rank` |
| Upgrade | What essence buys at a camp, rank by rank, for good. | `Upgrade` |
| Season | Two days of the island: its look, and where the merchants roost. | `Weather` |
