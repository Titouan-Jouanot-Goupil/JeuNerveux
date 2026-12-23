# What JeuNerveux expects

`ui.properties` says when each menu, part of the HUD, mark and number shows, and holds the colours and text sizes. To find a
setting, type a word of it in **Find** (leaderboard, map, gold...).

## The tabs
- **One tab per menu**: Leaderboard, Bestiary, Heroes, World map, Shop, Camp, Talk, Achievements, Graphics, Pause. The first line says
  when the menu opens, the next ones when each of its columns or parts shows. The **leaderboard (L)** opens, as shipped, at a
  camp hut or with F10 or F12: tick **always** to open it anywhere. A menu that may not open now closes, and its key hint and
  its pause menu button go away.
- The shop, the camp and a talk have no line to open them: they need the merchants, the hut or the rival. Heroes are changed at a
  camp hut only. Those are rules of the game.
- **HUD**: each part of the screen, the stats panel line by line. **Creatures**: what stands over the creatures and rivals.
- **Colours**, **Panels**, **Buttons**, **HUD colours**: a see-through colour has an opacity: how dark the menus over the
  game are is the opacity of "See-through menus over the game" (Panels).
- **Text sizes**: titles, headings, body and small text of the menus. The numbers in play and the hero cards keep their
  own sizes.

## The ticks
**always**; **at a camp hut** (the shaman stands at one); **with F10** (the debug overlays are on); **with F12** (the debug
panel is open). Two ticks: either is enough. Nothing ticked: never. F10 and F12 count only in the debug mode.

## In the game
- A missing or wrong line keeps the game's own value; a wrong one is named in the game's console (`[UI] ...`).
- In the debug game (`.\gradlew.bat run`, or Play), a save shows within a second: change, save, look.
- The game reads the project's file when it runs from the project folder; a player's game reads its own copy.
