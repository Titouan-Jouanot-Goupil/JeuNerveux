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

**One window for the species** (asked the same day: « Is there editors that can be merged together now ? Im thinking about balance editor and
creature editor », then « Merge them and fix the tile map gap »): painting, table of all species, spawn numbers and check in the creature designer;
the tile map editor shows the painted and the new tiles.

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

- **One border picture of 4 x 4 tiles** that goes round and holds each of the 16 corners once: a border is painted as one small island.
- **Waves from the corner's place, not its case** (plus a chance that fades at its sides): any two corners meet, whatever their looks.
- **Shares after everything else is placed**, in place of tiles of the same kind: four new tiles changed 69 611 places and walking at none.
- **Borders tell whether they show the tile's own picture**: foam does not, so moving water does not multiply its shores (4 pages, not 7).
- **Live bakes drawn in place** in the texture pages: save after save takes no more memory. 2.5 s from the save to the screen.
- **One `Table` shared by the pages**, each page shown again when its tab is: no copy to keep in step.
- **`Paintings` holds the key each row had on disk**: a rename or a deletion moves the files at the save only, so Revert brings everything back.
- **The painting's keys bound to its page, not to the window**: Swing leaves them asleep on the other tabs (Delete in the table must not wipe a
  painting).
- **`painted` optional in the config**: the same window opens any table of any project, as the table editor did.
- **A tile a map still holds cannot be deleted**: the game refuses a map with an unknown tile, and would not start on the title's.

## What didn't work
- Corners smoothed as a circle (smoothstep): slanted shores looked like stairs. 30% of it is enough.
- Waves of 18% of a tile, or with many small ripples: specks and thin arms. 12% looks natural.
- Borders kept by name in a map: the ground took 3 times as long to draw. Arrays by id: 0.02 ms more a frame than plain squares.
- Colours of the world's own atlas scale (blocks of 3 dots): 32 squares do not fall on 48 dots; hence the dot by dot bake.

## Untested ideas
- A frame buffer twice as large, so that a square is a whole number of screen dots.
- The white flash made when drawing, not baked: a painted dragon of 14 pictures takes 9 times the atlas of a drawn one; if all 152 species were painted
  with a dozen pictures each, about 130 MB of memory.

## Current state
- 5.5.0: the creature designer, painted creatures in the game, live saves.
- 5.6.0: soft edges on all ground, moving water, lava and bog, and the tile painter (`:editors:tiles`) with looks, borders, shores, new tiles.
- 5.7.0: the balance editor is part of the creature designer (`:editors:balance` opens it on its table); the tile map editor reads the tile
  painter's files, again each time its window comes to the front.
- Neither editor was tried by the user yet.
