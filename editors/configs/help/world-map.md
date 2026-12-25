# What the game expects

This picture is **Adventure's island**. The game builds its world from it: the colours say what is where, and only
the legend's colours mean something.

## Zones
- A **zone** is a land area closed by **black walls**. Paint each zone in one **biome** colour: the colour picks how the
  zone looks (its ground, trees, rocks); the zone's place in the order picks its creatures.
- The **start** (one yellow dot) is in zone 1. Zone 1 leads to zone 2 through a **route gate** (magenta) in the wall
  between them, zone 2 to zone 3 the same way, and so on: this chain of route gates sets the zones' order. Each route
  gate opens with the key that the boss of the zone before it gives.
- A **boss arena** (red dot) in a zone puts its boss there; without one the boss waits on the road just before the
  zone's exit gate (in the last zone: at its far end). The last zone's boss is the Ember Dragon.
- A **side gate** (cyan) joins two zones that touch without following each other; a mini boss guards it, a little
  inside the lower zone.
- 10 zones match the game's 10 creature tiers; 2 to 16 work (the tiers are stretched over them).

## Roads, sea, sizes
- **Roads** (white) run from the start through every gate. The game draws them again 3 tiles wide.
- **Sea** (blue) goes all around the island; lakes are blue too.
- The game scales the picture so that a zone's road is about **2 minutes of running** (540 tiles, the median zone).
  The size of the picture does not matter much; the zones' sizes against each other do.
- Land that no gate reaches and smaller than a quarter of a zone becomes an **islet**: no zone, no creatures.

## What the game fixes, and how to check
- The builder forgives a picture made by hand or by an AI: small black specks become land, a wall stopping just short of
  the coast or another wall is closed, a road crossing a wall without a gate gets one, unreachable zones get a gated
  passage. Better to draw it right: the Check's preview shows the world the game will really build.
- **Check** runs the game's own world builder on the picture (it needs a `TheDarkCultsHope-*.jar` in the project folder:
  `.\gradlew.bat gameJar`). Its report gives the zones in order, their gates, bosses, elite spots and each zone's road
  time; the preview is the world as the game will draw it. Read every WARNING line.

## In the game
- In the debug game (`.\gradlew.bat run`, or Play), a save builds the new island in the background (2-3 s) and the run
  goes on there. The save now belongs to the new island: its explored map is kept where it is still on the island, the
  old side gates close, and anyone standing on what became water moves to the nearest land.
- A player's own `world.png` in `<user home>/.myapp/theDarkCultsHope/maps/` takes priority over this one.
