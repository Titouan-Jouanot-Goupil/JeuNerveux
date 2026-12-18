package com.example.app.world;

import com.example.app.tile.TileRegistry;

/** Representative color of each tile id (minimap / world map overview). */
public final class TileColors {

    private TileColors() {
    }

    public static int of(int id) {
        return TileRegistry.overview(id);
    }
}
