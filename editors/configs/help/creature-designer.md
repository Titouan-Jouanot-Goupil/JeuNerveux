# What JeuNerveux expects

## The painting
- A creature of **size 1** is one tile: 32 x 32 squares here, 48 x 48 dots in the game. So a square is one and a half
  dots and the game blends the edges: look at the preview, it shows the game's own dots.
- Creatures face **right**; the game mirrors them to go left.
- The paintings are in `src/main/resources/entities/painted`: `<id>.png` (the frames side by side) and `<id>.properties`.
- Changing a creature's **size** later does not change its painting: the game enlarges or shrinks it.

## The animations
- **Idle** at rest, **Walk** when it moves, **Attack** at each hit it gives, **Hit** when it is hurt, **Death** when it
  dies (played once where it fell, then it fades). An attack hides a hit.
- Fights are quick (about one attack a second): keep attacks and hits under half a second.
- The three ticks under the preview are what the game adds itself; untick them when your frames already do it.

## The numbers
- **zones**: where it lives, 0 to 9, separated by `|`. **weight**: how often it is met. **pack**: how many together.
- Its **strength** is not a number to type: in its first zone, each creature is stronger than the row before it. **Weaker**
  and **Stronger** move it. A creature more in a zone makes all those after it stronger, in that zone and the next
  ones: after adding one, the balance is worth a new tuning.
- **features** only change the look the game draws itself, except `venom` (poison).

## In the game
- In the debug game (`.\gradlew.bat run`, or Play), a save of a painting shows within a few seconds. A **new** creature
  comes at the next start.
- The release jar takes the paintings when it is built.
