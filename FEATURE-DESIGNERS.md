# FEATURE-DESIGNERS

## Goal
Two painting editors in the `editors` module (rules of [FEATURE-EDITORS.md](FEATURE-EDITORS.md): no game class, a config file, one jar each).

**Creature designer** (asked 2026-12-23: « make a design of the specie by painting squares », « make multiple designes for the animation », « see the
animation », « tools : miroring, rotation, ..., filling (like in the worldmap editor », « propose new things »). Chosen from the proposals: start from
today's look; idle, walk, attack, hit and death, each with its frames and speed; the species' numbers in the same window; a preview in place (ground,
other creatures, wild / army / hero / icon sizes). **Twice as fine** as today's sprites: 32 squares a tile (16 before).

**Tile painter** (asked the same day: « paint squares to make tiles », « variants so that the tiles go along with others [...] a sand tile near a water
tile should be more stylised than now : around corner it should not be 90° angle, there should be like waves », « see the tiles we are designing a side
from other tiles : sand aside from water »). Chosen: automatic wavy edges for every ground tile, repainted where wanted; several looks a tile, mixed by
the game; moving tiles (water, lava, bog); new tiles on the island without code. Soft edges on **all ground**, looks only: walking does not change.

Done when: both editors open, paint, save; the game draws what they save (live in the debug game, and in the built jar); gameplay identical
(`same.sh`); unpainted creatures identical to the pixel; frame rate not lower in a way that can be told from luck.

## Design
- `editors.pixel`: the shared part. `Pixels` (one picture, ARGB, pure operations), `Drawing` (frames by animation, immutable, undo = the states
  before), `PixelCanvas` (zoom, tools, selection, ghost of the frame before), palette bar.
- Creatures: `entities/painted/<id>.png` (frames side by side, square) + `<id>.properties` (frames and speed of each animation). `AtlasBake` bakes
  them at every size; the atlas carries the animations (`motions.txt`), so pictures and timing change together. `core.Motion` picks the picture.
- Tiles: dual grid. The picture of a corner where 4 tiles meet: the lowest tile whole, then each higher one through the piece of its corners
  (16 pieces). Pieces are PNG sheets the editor makes (waves) or the user paints: transparent = the neighbour, magenta = the tile's own picture, any
  other colour as it is. So the waves are made in one place only, the editor.

## What works
- **Every picture immutable** (`Pixels`, `Drawing`): each tool gives a new one, so undo is the list of the drawings before.
- **`Motion.DRAWN`** (1 picture at rest, 2 walking at 7 a second) for the unpainted creatures: one path in the renderer, same pixels as before
  (atlas files identical to 5.4.38's, byte for byte).
- **Bake dot by dot**: mean colour of the squares under a dot, see-through when less than half is painted. Sharp edges at 48 dots for 32 squares.
- **Attack clock seen from outside**: `Unit.tick` sees `attackAnimTimer` go up, so the rules did not change (seeded games identical).
- **Today's look** by a project command (`tools.CreatureLooks`), 1.1 s for the 152 species, two versions: exact, and drawn again at twice the squares.
- **Live**: the folder is one watched "file" (all its times and sizes); 1.7 s from the save to the screen, and back when the painting goes.

## What didn't work
- Colours of the world's own atlas scale (blocks of 3 dots): 32 squares do not fall on 48 dots; hence the dot by dot bake.

## Untested ideas
- A frame buffer twice as large, so that a square is a whole number of screen dots.
- The white flash made when drawing, not baked: a painted dragon of 14 pictures takes 9 times the atlas of a drawn one; if all 152 species were painted
  with a dozen pictures each, about 130 MB of memory.

## Current state
- 5.5.0: the creature designer, painted creatures in the game, live saves. Not tried by the user yet.
- Next: soft edges, then the tile painter (looks, moving tiles, new tiles).
