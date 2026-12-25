# What the game expects

These are the **classic maps**, small fixed maps. Adventure's island is not one of them: it is `world.png`, in the
world map editor.

## The maps
- **TitleScenery**: the meadow behind the title screen, 20 x 20, two layers (Ground and Decor).
- **arena**: Endless's arena, 40 x 34, three layers (Ground, Decor, Obstacle). Waves arrive from its edges: keep room
  to walk.
- **EmptyScenery**, **Map1Scenery**, **map2**: older maps no mode uses; Play opens them in Endless.
- Every row has the same number of cells and every cell the same number of layers; the ids are the game's tiles, the
  ones in the list on the left. Tile 1 is grass.
- A tile painted in the **tile painter** shows its painting here (its first look, without its border), and the tiles made there come
  after the game's own. When the tile painter saves, this list follows as soon as you come back to this window.

## In the game
- In the debug game (`.\gradlew.bat run`, or Play), a save of the map on screen shows at once: anyone standing on a new
  wall, or outside a smaller map, moves to the nearest tile they can stand on. A map not on screen is used the next
  time it opens. A map made after the game started is seen at its next start, and so is a
  tile made after it started: until then a map holding it is refused.
- Play opens TitleScenery on the title screen and the other maps in Endless.
- A map of the same name in `<user home>/.myapp/theDarkCultsHope/maps/` takes priority over the project's.
