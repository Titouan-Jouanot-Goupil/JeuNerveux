# What JeuNerveux expects

## Species (the Species tab, creatures.csv)
- One row is one species. Its first zone (the **zones** column: 0 = Whisper Meadow ... 9 = Dragon's Maw) puts it on
  the game's **ladder**. Inside a zone, keep the rows **from the weakest to the strongest**: each row is stronger
  than the row above it by the zone's step (1.6 times in the first zone, 3.9 in the last), and a zone's weakest species by the
  same step than the strongest of the zone before.
  Moving a row moves its strength.
- Health and damage are not in the table: the ladder gives them. The **role** only shapes them (more health or more
  damage); every role has the same power on the same rung.
- The other columns give the looks (**body**, the four colours, **features**, **size**, **tint**), how it fights
  (**behavior**), whether it attacks on sight (**aggressive**), its packs (**pack**, min-max, 1 to 10) and how often it
  spawns in its zones (**weight**).
- **kind** is empty for a regular species; elite, miniboss, boss or legend for the special ones. A boss's escorts are
  **base** and **summon**: the id of another species.
- **fix_wild**, **fix_tamed**, **wild_hp** and **win** are written by the balance tool (`tools/BalanceSim tune`): leave
  them unless you tune by hand.
- **Check** runs the game's species report on the table as it is: each species' rung, level, health and damage in the
  wild and in the army, and warnings. It needs a `JeuNerveux-*.jar` in the project folder (`.\gradlew.bat gameJar`).

## Spawn numbers (the second tab, balance.properties)
- How many packs live around the shaman and how far they appear and leave; the roaming elites at night in Adventure;
  Endless's elites and waves. A missing or wrong line keeps the game's own value.

## The hand tuning
- The debug panel's Tune tab keeps its own changes in `tuning.csv`, applied over this table. This editor never
  changes that file.

## In the game
- In the debug game (`.\gradlew.bat run`, or Play), a save shows at once: the species' strength and the ladder (the
  creatures alive are rescaled), new looks a moment later (drawn again in the background), the spawn numbers at the
  next pack, elite or wave.
- A new species comes at the next start; a removed one stays until then.
