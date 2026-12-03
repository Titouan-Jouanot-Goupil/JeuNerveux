# Gemini world picture (gemini_world.jpg) - first measurement

Picture: `gemini_world.jpg` (1024x1024, from Gemini). Not used by the game yet: the game still builds its world
from `src/main/resources/maps/world.png`.

## Can the world builder read it?

Not as drawn. Before 3.3.0 the builder saw a single zone: Gemini's black walls stop a few pixels short of the coast
and of each other, some zone borders are only a color change (Ashen Wastes / Dragon's Maw, the grey patch at the
bottom), the road crosses walls without a gate (Sunscorch -> Redrock, Glimmer -> Ashen), and the labels are black
text. The builder now cleans such pictures (specks removed, wall gaps closed, color borders become walls, gates
added where a road crosses a wall) and finds the zones correctly.

What it still cannot do: **the road is not one path**. It branches (Whisper Meadow has gates to both the green arc
and Mirefen; Redrock touches Mirefen, Sunscorch and Glimmer) and there are **11 zones**, not 10 (the grey patch at
the bottom centre, around the Mirefen boss, is a zone of its own). So the gate order the game would follow is not
the order Gemini numbered, and the builder cannot time zones along the start-to-dragon road.

## Road drawn in each zone

Measured with `-Djn.debugWorld=true` (white centerline inside each zone, side stubs included). The builder scales a
world so the median zone road is 540 tiles (2 min); here the median (572 px) gives less than 1 tile per pixel, so
the scale is clamped to 1 tile per pixel and the times are length / 4.48 tiles per second.

| Zone (as on the picture) | Road drawn | Running time |
|---|---|---|
| Whisper Meadow (dark green, bottom left, start) | 671 px | 2:30 |
| Green arc (top left) | 784 px | 2:55 (includes ~100 px of small side marks) |
| Sunscorch Dunes | 572 px | 2:08 |
| Howling Peaks | 317 px | 1:11 |
| Frostveil Tundra | 573 px | 2:08 |
| Redrock Canyon | 550 px | 2:03 |
| Mirefen Swamp | 484 px | 1:48 |
| Grey patch (bottom centre) | 169 px | 0:38 |
| Glimmer Grotto | 721 px | 2:41 |
| Ashen Wastes | 682 px | 2:32 |
| Dragon's Maw | 251 px | 0:56 |

World size at that scale: 1024x1024 tiles (the current world is 1722x1722, zones 1:33 to 3:02).

Close to 2 minutes: Sunscorch, Frostveil, Redrock, Mirefen. Too short: Howling Peaks, the grey patch, Dragon's
Maw. Long: the green arc, Glimmer, Ashen, Whisper Meadow.
