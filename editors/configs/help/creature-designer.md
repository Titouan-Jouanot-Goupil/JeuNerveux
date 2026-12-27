# What the game expects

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
- **Its sizes covered in a round of walk steps**: with a number, the steps follow the ground instead of the clock, so the feet never slide: a slowed
  creature walks slower. A creature of size 1 with 0.8 shows all its Walk frames once each 0.8 tile. With 0 the walk plays at its frames a second.
  The **Feet** tab finds this number for you, from marks on the feet: no need to try values.
- **Run** is for when it hurries (it follows the shaman, it attacks). It shows when both rounds have a number, above the middle of the two speeds:
  a round's way divided by the time its frames take. Without it the creature always walks.
- **Start from today's look** brings the game's 24 frames (12 for what flies), these settings and the marks on the feet with them.

## The species (All species, and the Numbers beside a painting: creatures.csv)
- One row is one species. Its first zone (the **zones** column: 0 = Whisper Meadow ... 9 = Dragon's Maw; several are separated
  by `|`) puts it on the game's **ladder**. Inside a zone the rows go **from the weakest to the strongest**: each row is stronger
  than the row above it by the zone's step (1.6 times in the first zone, 3.9 in the last), and a zone's weakest species by the
  same step than the strongest of the zone before.
- So its **strength** is not a number to type: **Weaker** and **Stronger**, in the Numbers beside its painting, move its row. A creature
  more in a zone makes all those after it stronger, in that zone and the next ones: after adding one, the balance is worth a new tuning.
- The **role** shapes the power (withstands more or hits harder); every role has the same power on the same rung.
- **behavior** is how it fights, **aggressive** whether it attacks on sight, **pack** how many together (min-max, 1 to 10), **weight** how
  often it is met in its zones.
- **body**, the four colours, **features**, **size** and **tint** give the look the game draws itself; `venom` in the features also poisons.
- **kind** is empty for a regular species; elite, miniboss, boss or legend for the special ones. A boss's escorts are
  **base** and **summon**: the id of another species, so an id they name cannot be changed alone.
- **fix_wild**, **fix_tamed**, **wild_hp** and **win** are written by the balance tool (`tools/BalanceSim tune`): leave
  them unless you tune by hand.
- **army**, for a mini boss or a boss: how strong one is in your army, times the zone's strongest ordinary species. Large bodies leave less
  room around a foe, so about 1 to 3 on paper makes it a little stronger than that species in a fight. Its hero does not change.
- **shell**: defense above that of its place on the ladder, in points, with as much less health; below 0 the reverse. An ordinary blow sees no difference; venom
  and piercing shots go through half of it. Golems, knights and scaly beasts have 3 to 10; bears and trolls are at -4 to -6. A boss needs more
  health than every ordinary species of its zone, so its shell is far below 0: a test of the game says so when it is not.
- **Check** runs the game's species report on the table as it is: each species' rung, level, health, defense, strength and
  penetration in the wild and in the army, and warnings. It needs a `TheDarkCultsHope-*.jar` in the project folder (`.\gradlew.bat gameJar`).

## Spawn numbers (balance.properties)
- How many packs live around the shaman and how far they appear and leave; the roaming elites at night in Adventure;
  Endless's elites and waves. A missing or wrong line keeps the game's own value.

## The hand tuning
- The debug panel's Tune tab keeps its own changes in `tuning.csv`, applied over this table. This editor never
  changes that file.

## In the game
- In the debug game (`.\gradlew.bat run`, or Play), a save shows at once: the species' strength and the ladder (the creatures
  alive are rescaled), a painting or new looks within a few seconds, the spawn numbers at the next pack, elite or wave.
- A **new** creature comes at the next start; a removed one stays until then.
- The release jar takes the paintings when it is built.
