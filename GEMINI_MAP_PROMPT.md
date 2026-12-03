# Prompt for Gemini (world picture)

The adventure world is built from one flat, color-coded picture. Ask Gemini (image generation) for it with the
prompt below, save the result as **PNG** (JPG also works), then use it in one of two ways:

- **Try it without touching the project**: copy it to `<your user folder>\.myapp\jeuNerveux\maps\world.png`
  (for example `C:\Users\<you>\.myapp\jeuNerveux\maps\world.png`). The next Adventure rebuilds the world from it
  behind a "Building the world" screen (a few seconds). Delete the file to go back to the default world.
- **Ship it with the game**: replace `src\main\resources\maps\world.png`.

To check a picture before playing (zone order, road time per zone, warnings) run the builder by hand:

```powershell
.\gradlew.bat classes
```

```powershell
& "$env:JAVA_HOME\bin\java" -cp "build\classes\java\main;build\resources\main" com.example.app.world.WorldBuilder my_world.png build\world-test
```

It prints a report (zones found, gate order, seconds of running per zone, fixes it applied) and writes
`my_world_world.png` next to the picture: the real world seen from above.

How the picture is read:
- **Zones are the land areas closed by black walls** (and the sea). The color inside a zone only picks its biome.
- The zone order follows the **magenta main gates** from the yellow start dot: zone 1 holds the start, zone 10 is
  the last one (the Ember Dragon). Each main gate belongs to the zone before it and opens when that zone's boss
  falls.
- **Cyan side gates** (from 3.6.0) join two zones that touch but do not follow each other. A mini boss guards each
  one from the weaker zone; beating it opens that gate for good.
- The map is scaled so that **following the white road across one zone takes about 2 minutes** of running.
- Colors are matched to the nearest one, so slight color differences and soft edges are fine. Small holes in
  walls are sealed, and a zone the road cannot reach gets a gated passage carved for it.

---

```
Create a top-down, flat, color-coded game map of one huge island, as a square image (2048 x 2048 pixels,
or 1024 x 1024 if larger is not possible). It is a schematic map, NOT an illustration: use only flat solid
colors, no texture, no shading, no gradient, no shadow, no 3D, no perspective. NO TEXT anywhere: no labels,
no names, no numbers, no legend, no title. No grid, no icons, no trees, no rocks, no characters.

Use ONLY these colors:
- Sea and lakes: #2F6FD6
- Zone 1 (the player starts here): #7CCB5A
- Zone 2: #1F6B2A
- Zone 3: #5E6B2E
- Zone 4: #E6CF7A
- Zone 5: #C8743A
- Zone 6: #8C8C8C
- Zone 7: #A9D6E5
- Zone 8: #8E44AD
- Zone 9: #4D4D57
- Zone 10 (the final zone): #8B1E1E
- Walls between zones: #000000
- Main gates: #FF00FF
- Side gates: #00FFFF
- Road: #FFFFFF
- Start point: #FFFF00
- Boss points: #FF0000

The island:
- One huge island fills about 85% of the image, with sea all around it. Its coastline is irregular and
  jagged: long peninsulas, deep bays, a few capes and coves, and a handful of small islets off the coast.
  It is NOT a circle, NOT an oval and NOT a regular shape.
- Add 6 to 10 blue lakes of different sizes inside the zones, one of them a long lagoon. Lakes never touch
  a wall or a gate.

The 10 zones:
- The island is divided into exactly 10 zones, each filled with its own color from the list above. Each color
  is used for ONE connected area only: no second patch of the same color, no extra area of any other color.
- The zones have extravagant, very different shapes: a crescent, a spiral arm, a long finger reaching across
  the island, a zone that wraps around another one like a horseshoe, a zone on a peninsula, a zone with a lake
  in its middle, a zone split by a narrow neck. They are NOT pizza slices, NOT rings and NOT a regular grid.
- Zones are of similar area (no zone smaller than half of another). Zone N always touches zone N+1, and most
  zones also touch one or two other zones.
- Zone 10 is deep inside the island or at the end of a peninsula, far from zone 1, and touches only zone 9.
- Every place where two different zone colors meet is a continuous black wall about 12 pixels thick (6 pixels
  for a 1024 image), running all the way to the coast. Walls have no holes. Where a zone meets the sea, no wall
  is needed.

The main road:
- One white road about 10 pixels wide (5 pixels for a 1024 image) visits the zones in order: it starts in
  zone 1, crosses into zone 2, then 3, and so on until zone 10. It never visits a zone twice.
- Inside every zone the road is long and winding: it snakes back and forth through the whole zone, with wide
  S-curves and switchbacks, never a straight line, and it never touches itself. Every zone has about the same
  length of road. Add one or two short side roads per zone that end in dead ends.
- The main road crosses a wall exactly 9 times, once between each pair of consecutive zones. At each crossing
  draw a magenta main gate: a solid magenta rectangle (about 30 x 40 pixels, 15 x 20 for a 1024 image) that
  replaces the wall completely where the road passes.

The side gates:
- Wherever two zones touch but are not consecutive (for example zone 2 and zone 5), put ONE cyan side gate in
  the wall between them: a solid cyan rectangle of the same size as a main gate that replaces the wall
  completely. A short white side road (about 100 pixels, 50 for a 1024 image) leads from the cyan gate to the
  main road on each side.
- No side gate on the walls of zone 10. Magenta and cyan gates are the only ways through the walls.

The dots (each about 20 pixels wide, 10 for a 1024 image, always ON the main road and inside a zone, never
touching a wall or a gate):
- One yellow dot at the far end of the road in zone 1, as far as possible from zone 1's magenta gate: the start.
- One red dot in each of zones 1 to 9, on the road just before the magenta gate that leaves that zone: the
  bosses.
- One red dot at the very end of the road in zone 10: the dragon.

The result should look like a clean colored diagram of a huge irregular island with ten oddly shaped colored
zones, black walls, nine magenta gates, a few cyan gates, one long winding white road with short branches,
blue lakes, one yellow dot and ten red dots, and no text at all.
```

Tips:
- If Gemini adds texture or shading, answer: "Same map, but only flat solid colors from the list, no shading."
- If it writes names or numbers on the map, answer: "Same map without any text."
- If a wall is missing between two zones, the builder treats them as one zone: ask Gemini to "draw every
  border between two different colors as a thick black wall".
- More or fewer zones than 10 also work (2 to 16): the 10 creature tables and bosses are spread over them,
  and the last zone always holds the Ember Dragon.
