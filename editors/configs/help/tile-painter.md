# What JeuNerveux expects

## The pictures
- A tile is 48 x 48 dots in the game. All the tiles drawn by code have 32 x 32 squares, and so may yours.
- The game strews **tufts, stones and cracks** larger than a tile over the grounds it draws. A ground you paint shows as you painted it,
  without them; remove the painting and they come back.
- The paintings are in `src/main/resources/tiles`: `painted` (the tiles), `edges` (the borders; `grass+water` is the border of
  grass over water only) and `shores`.
- Trees, rocks and flowers stand on a ground: leave their background see-through.
- The game draws its own **trees and rocks** larger than their tile and joins them into woods and ridges. One you paint shows as you
  painted it, in its square; remove the painting and the game's own come back.

## How the grounds meet
- Only the look changes. The game still walks **tile by tile**: a wave of water over the sand does not wet anyone.
- The order, the new tiles and their zones are in `src/main/resources/tiles.properties`.

## New tiles
- A **ground** takes its part of the zone's own ground, in patches; a **solid** one replaces some of its trees and rocks; a
  **liquid** some of its lakes and pools; a **decor** lies here and there on the open ground. So one walks exactly where one
  walked before, and roads, gates and bosses stay.
- The island is built again at the next start (a few seconds). Saves go on: explored map, gates and bosses stay.
- A tile's **number** is written in the island's files. The editor chooses it: do not change it by hand.

## In the game
- In the debug game (`.\gradlew.bat run`, or Play), a saved painting shows within a few seconds. A **new** tile and its zones
  come at the next start.
- The release jar takes the paintings when it is built.
