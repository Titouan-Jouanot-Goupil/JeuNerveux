package com.example.app.world;

import com.example.app.tile.Tiles;

/** Representative color of each tile id (minimap / world map overview). */
public final class TileColors {

    private TileColors() {
    }

    public static int of(int id) {
        return switch (id) {
            case Tiles.GRASS, Tiles.FLOWERS -> 0x2E9A35;
            case Tiles.WALL -> 0x6A6A6A;
            case Tiles.EARTH -> 0x68261B;
            case Tiles.SAND -> 0xD3C441;
            case Tiles.WATER -> 0x3867C3;
            case Tiles.PATH_CROSS, Tiles.PATH_H, Tiles.PATH_V, Tiles.ROAD -> 0xC98943;
            case Tiles.TREE -> 0x1E6E22;
            case Tiles.FOREST_GRASS -> 0x1E6B2A;
            case Tiles.ROCK_FLOOR -> 0x7A7468;
            case Tiles.DEN_FLOOR -> 0x3E2A22;
            case Tiles.GATE -> 0xFF8C00;
            case Tiles.BOULDER -> 0x808080;
            case Tiles.PINE -> 0x0F4A22;
            case Tiles.BONES -> 0x4E362B;
            default -> 0x202020;
        };
    }
}
