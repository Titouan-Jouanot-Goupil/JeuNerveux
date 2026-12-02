# Prompt for Gemini (map picture)

Paste the prompt below into Gemini (image generation). Then save the picture as PNG and convert it:

```powershell
.\gradlew.bat classes
```

```powershell
& "$env:JAVA_HOME\bin\java" -cp build\classes\java\main com.example.app.tools.ImageMapConverter my_map.png src\main\resources\maps 128
```

Check `src\main\resources\maps\adventure_preview.png` (the real map) and `adventure_classes.png` (how the colors
were read), read the converter's report (warnings about walls with holes), then launch the game.
The converter picks the nearest color, so small color differences and soft edges are fine.

---

```
Create a top-down, flat, color-coded game map of a round island, as a square image (1024 x 1024 pixels).
It is a schematic map, NOT an illustration: use only flat solid colors, no texture, no shading, no gradient,
no shadow, no 3D, no perspective, no outline except the walls described below, no text, no labels, no legend,
no grid, no icons, no trees, no rocks, no characters.

Use ONLY these colors:
- Sea and lakes: #2F6FD6 (blue)
- Meadow (zone 1, where the player starts): #7CCB5A (light green)
- Forest (zone 2): #1F6B2A (dark green)
- Mountains (zone 3): #8C8C8C (grey)
- Bear den (zone 4, final zone): #5A2E1E (dark brown)
- Walls between zones: #000000 (black)
- Gates in the walls: #FF8C00 (orange)
- Dirt road: #E8D29A (pale beige)
- Start point: #FFFFFF (white)
- Boss points: #FF0000 (red)

Layout:
- A big round island fills about 90% of the image, surrounded by sea on every side.
- The island is split into 4 zones. The meadow, the forest and the mountains are three large curved sectors
  that follow each other AROUND the island like a ring (meadow, then forest, then mountains, going clockwise).
  The bear den is a smaller area in the CENTER of the island, about a quarter of the island's radius.
- Zone borders are organic and wavy, not straight lines. The zones are roughly the same size.
- Every border between two zones is a continuous thick black wall (about 20 pixels thick), including the border
  between the mountains and the meadow and the whole border around the bear den. The walls never have holes.
- One dirt road (about 20 pixels wide) winds through the island: it starts in the meadow, curves and loops
  through the meadow, crosses into the forest, winds through the forest, crosses into the mountains, winds
  through them, and finally spirals inward into the bear den in the center. The road is never a straight line.
  Add 2 or 3 short side roads in each zone that end in small dead ends.
- The road crosses a wall exactly 3 times: meadow to forest, forest to mountains, mountains to bear den.
  At each crossing, draw an orange gate: a solid orange rectangle about 30 x 50 pixels that replaces the wall
  completely where the road passes. There are no other gates and no other way through the walls.
- Put a few blue lakes inside the zones (more in the meadow, a couple in the forest, one in the mountains),
  never touching a wall or a gate.
- Draw one white dot (about 22 pixels wide) on the road in the meadow, far from the meadow's gate: the start.
- Draw one red dot (about 22 pixels wide) in each zone: in the meadow, forest and mountains, place it on the
  road just before the gate that leaves that zone (on that zone's side); in the bear den, place it in the middle.

The result should look like a clean colored diagram of a circular island with four zones, black walls,
orange gates, a beige winding road, blue lakes, one white dot and four red dots.
```

Variations you can ask for (replace the "Layout" paragraph accordingly):
- "a spiral": the zones are bands of a spiral that coils inward from the meadow on the outside to the den in the center.
- "rings": the meadow is the outer ring, the forest the next ring, the mountains the inner ring, the den the center;
  each ring has one gate, and gates alternate sides so the road must go around each ring.
