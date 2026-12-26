package com.example.app.tile;

import java.util.ArrayList;
import java.util.List;

/**
 * Every tile of the game in id order: image file, minimap color class, whether it blocks walkers,
 * whether it is a liquid (flyers cross it) and its color on the overview / world map. The tiles made in the tile painter
 * ({@link TileFile}) come after those drawn by code.
 */
public final class TileRegistry {

    public record Def(String file, int colorNum, boolean solid, boolean liquid, int overview) {
    }

    private static final Def[] DRAWN = {
            new Def("transparent", Tile.TRANSPARENT, false, false, 0x000000),   // 0
            new Def("grass", Tile.GREEN, false, false, 0x2E9A35),               // 1
            new Def("wall", Tile.GRAY, true, false, 0x6A6A6A),                  // 2
            new Def("earth", Tile.BROWN, false, false, 0x68261B),               // 3
            new Def("sand", Tile.YELLOW, false, false, 0xD3C441),               // 4
            new Def("water", Tile.BLUE, true, true, 0x3867C3),                  // 5
            new Def("path_cross", Tile.ORANGE, false, false, 0xC98943),         // 6
            new Def("path_horizontal", Tile.ORANGE, false, false, 0xC98943),    // 7
            new Def("path_vertical", Tile.ORANGE, false, false, 0xC98943),      // 8
            new Def("tree", Tile.DARK_GREEN, true, false, 0x1E6E22),            // 9
            new Def("forest_grass", Tile.FOREST, false, false, 0x1E6B2A),       // 10
            new Def("rock_floor", Tile.ROCK, false, false, 0x7A7468),           // 11
            new Def("den_floor", Tile.DEN, false, false, 0x3E2A22),             // 12
            new Def("gate", Tile.GATE, true, false, 0xFF8C00),                  // 13
            new Def("flowers", Tile.GREEN, false, false, 0x2E9A35),             // 14
            new Def("boulder", Tile.GRAY, true, false, 0x808080),               // 15
            new Def("pine", Tile.DARK_GREEN, true, false, 0x0F4A22),            // 16
            new Def("bones", Tile.DEN, false, false, 0x4E362B),                 // 17
            new Def("road", Tile.ORANGE, false, false, 0xC98943),               // 18
            new Def("swamp_mud", Tile.BROWN, false, false, 0x4E5A2A),           // 19
            new Def("bog", Tile.BLUE, true, true, 0x3E4E2A),                    // 20
            new Def("reeds", Tile.DARK_GREEN, false, false, 0x5E6B2E),          // 21
            new Def("dead_tree", Tile.BROWN, true, false, 0x3A2E1E),            // 22
            new Def("dune_sand", Tile.YELLOW, false, false, 0xE2C27A),          // 23
            new Def("cactus", Tile.DARK_GREEN, true, false, 0x3F8A3A),          // 24
            new Def("red_rock", Tile.ORANGE, false, false, 0xB8643A),           // 25
            new Def("mesa", Tile.BROWN, true, false, 0x7E3A22),                 // 26
            new Def("snow", Tile.GRAY, false, false, 0xE8F0F4),                 // 27
            new Def("ice_floor", Tile.BLUE, false, false, 0xA9D6E5),            // 28
            new Def("snow_pine", Tile.DARK_GREEN, true, false, 0x2E5A44),       // 29
            new Def("ice_rock", Tile.GRAY, true, false, 0x7FA9C0),              // 30
            new Def("moss", Tile.DEN, false, false, 0x3E2E52),                  // 31
            new Def("mushroom", Tile.DEN, true, false, 0xB0408A),               // 32
            new Def("crystal", Tile.BLUE, true, false, 0x8E6AE0),               // 33
            new Def("glow_shroom", Tile.DEN, false, false, 0x3E2E52),           // 34
            new Def("ash", Tile.GRAY, false, false, 0x55525A),                  // 35
            new Def("obsidian", Tile.GRAY, true, false, 0x1E1A26),              // 36
            new Def("lava", Tile.ORANGE, true, true, 0xE0501A),                 // 37
            new Def("scorched", Tile.DEN, false, false, 0x3A2420),              // 38
            new Def("basalt", Tile.GRAY, true, false, 0x2A2A2E),                // 39
            new Def("pebbles", Tile.GRAY, false, false, 0x7A7468),              // 40
            new Def("gravel", Tile.GRAY, false, false, 0x9A948A),               // 41
    };

    public static final Def[] ALL = with(TileFile.GAME.made());

    private TileRegistry() {
    }

    /** The drawn tiles, then the made ones at their ids; an id nobody has is an empty tile. */
    static Def[] with(List<TileFile.Made> made) {
        List<Def> all = new ArrayList<>(List.of(DRAWN));
        for (TileFile.Made m : made) {
            if (m.id() < all.size() || m.id() > 255 || all.stream().anyMatch(d -> d.file().equals(m.name()))) {
                System.out.println("[TILES] the tile " + m.name() + " is left out: its number " + m.id() + " or its name is taken");
                continue;
            }
            while (all.size() < m.id()) {
                all.add(DRAWN[0]);
            }
            all.add(switch (m.kind()) {
                case GROUND -> new Def(m.name(), Tile.BROWN, false, false, m.colour());
                case DECOR -> new Def(m.name(), Tile.GREEN, false, false, m.colour());
                case SOLID -> new Def(m.name(), Tile.GRAY, true, false, m.colour());
                case LIQUID -> new Def(m.name(), Tile.BLUE, true, true, m.colour());
            });
        }
        return all.toArray(new Def[0]);
    }

    /** The id of a tile by its name, -1 when there is none. */
    public static int byName(String name) {
        for (int id = 1; id < ALL.length; id++) {
            if (ALL[id].file().equals(name)) {
                return id;
            }
        }
        return -1;
    }

    public static TileFile.Kind kind(int id) {
        Def d = ALL[id];
        return d.liquid() ? TileFile.Kind.LIQUID : d.solid() ? TileFile.Kind.SOLID
                : TileFile.GAME.height(d.file()) >= 0 ? TileFile.Kind.GROUND : TileFile.Kind.DECOR;
    }

    public static boolean isSolid(int id) {
        return id >= 0 && id < ALL.length && ALL[id].solid();
    }

    public static boolean isLiquid(int id) {
        return id >= 0 && id < ALL.length && ALL[id].liquid();
    }

    public static int overview(int id) {
        return id >= 0 && id < ALL.length ? ALL[id].overview() : 0x202020;
    }
}
