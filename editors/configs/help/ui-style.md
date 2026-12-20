# What JeuNerveux expects

`ui.properties` holds the menus' colours and text sizes, and when each panel or part of the HUD shows. As shipped, it is
the game as it always looked.

## The tabs
- **Colours**, **Panels**, **Buttons**: the menus' colours. A see-through colour has an opacity: how dark the menus over
  the game are is the opacity of "See-through menus over the game" (Panels).
- **Text sizes**: titles, headings, body and small text of the menus. The numbers in play and the hero cards keep their
  own sizes.
- **What shows when** and **HUD**: each rule ticks when a thing shows: **always**; **hut** (the player stands at a camp
  hut); **f10** (the debug overlays are on); **f12** (the debug panel is open). Nothing ticked: never. F10 and F12 count
  only in the debug mode. The world map (M) opens whatever the minimap's rule says.

## In the game
- A missing or wrong line keeps the game's own value; a wrong one is named in the game's console (`[UI] ...`).
- In the debug game (`.\gradlew.bat run`, or Play), a save shows within a second: change, save, look.
- The game reads the project's file when it runs from the project folder; a player's game reads its own copy.
