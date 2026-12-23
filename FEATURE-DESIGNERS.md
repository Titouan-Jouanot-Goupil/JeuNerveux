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

**The species drawn again** (asked the same day: « rework the design if species to match the new resolution : make it more detailed for every
species »): the 152 species drawn by code at 32 squares a tile, each with more detail. Same sizes on screen, same fights.

**The last old tiles** (2026-12-23: « also improve the other tiles to match the new style (every old tile) »): grounds, liquids, what lies on the ground,
gates, wall, paths and the camp hut at 32 squares a tile.

Done when: both editors open, paint, save; the game draws what they save (live in the debug game, and in the built jar); gameplay identical
(`same.sh`); frame rate not lower in a way that can be told from luck.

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
- **A small drawing engine for the species** (`art`, package `creature`): a part is a shape with a height, so light, shade and outline come by
  themselves; the grain (fur, scales, feathers, stone) moves the tone of a square by one step. 20 small family classes instead of one big one.
- **Each part drawn from its share of the picture, small details from a least number of squares** (`Plate.least`): one drawing for icons of 16
  squares and bosses of 150.
- **One picture a size in the atlas, at its squares**: the game sizes it dot by dot and makes the white flash itself. 2 675 pictures, 5 pages, the jar
  0.65 MB bigger; 0.07 ms a picture on average, 9 ms at worst. All species at all sizes with their flash: 5 texture pages of 16 MB (1 before);
  a zone: 1.
- **The build refuses a species that does not move**: it found the hedgehog, still at icon size.
- **A wing beat as numbers** (`Beat`: height, feathers' lag, fold, near or far side), the wings' two old poses mixed along it: the species keep their
  wings to the pixel, the birds and the phoenix get 8 and 12 different pictures (the old birds had 5).
- **`painted` optional in the config**: the same window opens any table of any project, as the table editor did.
- **Steps from the ground, not the clock** (`core.Steps`, `Motion.stride`): stride = 2 x reach of a foot / share of the round it is down. The bake
  measures each foot on the ground and refuses one that slides. Only the ground covered in its own direction counts: a pushed creature does not walk.
- **Every pose from one `Moment`** (act, how far): legs by `Gait`, the body by `Bend` (sway, stretch, squash), flames by a flicker that is the same
  at rest as before. 1 887 of 1 898 rest pictures did not change.
- **Species baked and atlas pages read in parallel**: 21 s to 10 s for the bake, the start as quick as before with 16 pages instead of 6.
- **Texture pages of 4096 when the card allows**: 26 species on one screen fit one page, 5 draw calls instead of 105.
- **Longer steps, not quicker legs**: rounds a second chosen first (1.5 at a walk, 2 at a run for one tile, fewer for a big one), then the reach, then the
  time in the air. A walk and a run, since a wild stroll and a follower of the shaman are 2 to 4 times apart in speed.
- **A landmark a foot, set while it is painted**: the lowest squares of the last part. A band too thick takes in the slanted leg and strays.
- **Leapers' feet stay while the body passes over them**; spiders and insects do not bounce.
- **A number among the designer's options** (`option.4 = stride 0 ...`), and "today's look" brings the game's own options along.
- **A wood as one mass** (`Groves`): whole trees only where their foot shows, elsewhere leafy pieces moved about by up to 0.2 tile, one more where
  four meet, no outline but a shade that fades. Pieces never move towards open ground. The decision is in `core`, so tests and a scratch renderer
  use the same one as the game.
- **Calm tiles, busy patches** (`Soil`, `Strewn`): each look of a ground shares its sides with the others and holds almost nothing; what stands out is a
  picture two tiles wide, laid off the grid on open ground. Wide grounds show no squares, for 0.015 ms more a frame.
- **The project's own tiles in the painter's format**: looks and movement reach the game and both editors the same way as a painting.
- **A tile a map still holds cannot be deleted**: the game refuses a map with an unknown tile, and would not start on the title's.

## What didn't work
- Tufts, stones or cracks inside the tile, even with 4 looks: kept off the sides they look like stamps, across the sides (the same in all looks) they
  draw the grid. Same for a soft shade with much contrast. They went to the patches.
- Puddles on the swamp's mud, large slabs on the lava: they looked like bog and stepping stones, so like a rule of the game.
- Corners smoothed as a circle (smoothstep): slanted shores looked like stairs. 30% of it is enough.
- Waves of 18% of a tile, or with many small ripples: specks and thin arms. 12% looks natural.
- Borders kept by name in a map: the ground took 3 times as long to draw. Arrays by id: 0.02 ms more a frame than plain squares.
- Halos as discs, or cut by the picture's edge: a light that follows the outline and fades towards the edge.
- Scales and feathers as square blocks on big creatures: bricks. Rounded from 90 squares.
- A small spider with its eight legs, or legs hanging in front: a tangle, then an elephant. Four legs, knees above the back.
- A dog's head high on a thin neck: a llama. Lower, thicker neck, shorter snout.
- White dots of war paint near the shaman's mouth: a monkey's teeth. Thin tail feathers with an eye on the flying phoenix: insect legs.
- Forests of whole trees, even with others between: rows of round balls. Two crowns a piece: too busy, one is enough.
- A mesa with one flat top: it looked like ground to walk on. Piled blocks.
- A squash or a glow the same on both halves of its round: the same picture twice in a row. Uneven halves.
- A scorpion's tail bent bead by bead for the blow: the beads come apart. A tube under them, and less bend.
- Wings lowered as far as they rise: cut by the picture's edge. A bird lowers them less.
- Colours of the world's own atlas scale (blocks of 3 dots): 32 squares do not fall on 48 dots; hence the dot by dot bake.

## Untested ideas
- A frame buffer twice as large, so that a square is a whole number of screen dots.
- A painted creature is stored at its size on screen, 2.25 times the dots of its squares: stored at its squares too, if many are painted.
- Trees and rocks painted by hand at a tile and a half in the tile painter, joined like the game's own.
- Creatures half hidden behind the crowns they stand behind: they are drawn over them today, so none is lost from sight.
- A hit and a death of their own for the species drawn by code (they flash and fade today).

## Current state
- 5.5.0: the creature designer, painted creatures in the game, live saves.
- 5.6.0: soft edges on all ground, moving water, lava and bog, and the tile painter (`:editors:tiles`) with looks, borders, shores, new tiles.
- 5.7.0: the balance editor is part of the creature designer (`:editors:balance` opens it on its table); the tile map editor reads the tile
  painter's files, again each time its window comes to the front.
- 5.8.0: the 152 species drawn again at 32 squares a tile; the designer's two "today's look" buttons are one.
- 5.9.0: the shaman, the merchant birds and the phoenix in flight at 32 too, from the same package (`PixelSprites` and `SkyArt` are gone). Left at
  16: the camp hut.
- 5.10.0: 16 pictures a species and for the shaman (12 for what flies), steps that follow the ground.
- 5.11.0: trees and rocks at 32 squares a tile, a tile and a half large, joined into woods and ridges. Left at 16: the grounds, the gates, what lies on
  the ground (flowers, reeds, bones, pebbles, glowing mushrooms) and the camp hut.
- 5.13.0: all other tiles and the camp hut at 32 squares a tile, 4 looks each, 8 pictures for the liquids. Nothing is left at 16.
- 5.14.0: a walk and a run a species (24 pictures), landmarks on the feet, everything stops in the pause menu. 25 atlas pages instead of 19.
- 5.14.3: the audit's bugs of both editors. Reading for a list or a preview never counts as opening (`OpenFiles.opens`, `Sheet.opens`): only an opened file
  is known. Every question goes through `common/Ask`, so tests answer it; `Fields.commitNumbers` takes typed numbers at a save.
- 5.15.0: marks on the feet (`Drawing.Strip.marks`, `Strides`, `FeetPage`): the way of a round is the slope that fits all the stances best (least squares),
  the stray is from where the foot landed. Kept in shares of the picture: resizing changes nothing. `marks.walk` in the painting's text, which the game skips.
- Neither editor was tried by the user yet.
