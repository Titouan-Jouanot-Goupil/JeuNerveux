package com.example.app.gdx;

import com.badlogic.gdx.graphics.g2d.PolygonSpriteBatch;
import com.example.app.core.Pixels;
import com.example.app.tile.TileRegistry;
import com.example.app.tile.Tile;
import com.example.app.tile.TileManager;
import com.example.app.world.WorldFormat;

import java.io.IOException;
import java.nio.file.Files;

/**
 * The world's tiles on libGDX (5.2.0): every visible tile of every layer drawn from the texture pages, each frame (the
 * graphics card does it in a few calls, so no chunk pictures are kept as on Swing). Since 5.2.4 the tile pictures come from
 * the sprite atlas baked at build time (the desktop's pictures, at their own pixel size, drawn at the tile size).
 */
final class GdxTiles {
    private final GdxArt art;

    GdxTiles(GdxArt art) {
        this.art = art;
    }

    /**
     * The minimap's overview (5.2.1), as the desktop's TileRenderer makes it: a streamed world's overview file, else one
     * pixel a tile in its colour code's colour (since 5.2.4 from the core: Tile.overviewRgb).
     */
    Pixels overview(TileManager tm) {
        if (tm.regions != null) {
            try {
                return Pixels.png().read(Files.readAllBytes(WorldFormat.overviewFile(tm.regions.info.dir)));
            } catch (IOException e) {
                return new Pixels(1, 1, new int[]{0xFF000000});
            }
        }
        int w = Math.max(1, tm.getMaxWorldCol()), h = Math.max(1, tm.getMaxWorldRow());
        int[] rgb = new int[w * h];
        java.util.Arrays.fill(rgb, 0xFF000000);
        for (int row = 0; row < tm.getMaxWorldRow(); row++) {
            for (int col = 0; col < tm.getMaxWorldCol(); col++) {
                int id = 0;
                for (int layer = tm.getLayerCount() - 1; layer >= 0; layer--) {
                    id = tm.tileMap.getTileNum(col, row, layer);
                    if (id != 0) {
                        break;
                    }
                }
                rgb[col + row * w] = 0xFF000000 | Tile.overviewRgb(TileRegistry.ALL[id].colorNum());
            }
        }
        return new Pixels(w, h, rgb);
    }

    void draw(PolygonSpriteBatch batch, TileManager tm, int camX, int camY) {
        if (tm.tileMap == null && tm.regions == null) {
            return;
        }
        int ts = GdxGame.TILE;
        int c0 = Math.max(0, Math.floorDiv(camX, ts)), r0 = Math.max(0, Math.floorDiv(camY, ts));
        int c1 = Math.min(tm.getMaxWorldCol() - 1, Math.floorDiv(camX + GdxGame.WIDTH, ts));
        int r1 = Math.min(tm.getMaxWorldRow() - 1, Math.floorDiv(camY + GdxGame.HEIGHT, ts));
        int layers = tm.getLayerCount(), count = Math.min(TileRegistry.ALL.length, art.tileCount());
        for (int layer = 0; layer < layers; layer++) {
            for (int row = r0; row <= r1; row++) {
                for (int col = c0; col <= c1; col++) {
                    int id = tm.regions != null ? tm.regions.get(col, row, layer) : tm.tileMap.getTileNum(col, row, layer);
                    if (id != 0 && id < count) {
                        batch.draw(art.tile(id), col * ts - camX, row * ts - camY, ts, ts);
                    }
                }
            }
        }
    }
}
