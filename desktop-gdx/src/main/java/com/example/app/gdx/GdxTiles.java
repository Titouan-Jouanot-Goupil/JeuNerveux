package com.example.app.gdx;

import com.badlogic.gdx.graphics.g2d.PolygonSpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.example.app.core.Pixels;
import com.example.app.game.Assets;
import com.example.app.tile.TileManager;
import com.example.app.tile.TileRenderer;

/**
 * The world's tiles on libGDX (5.2.0): every visible tile of every layer drawn from the texture pages, each frame (the
 * graphics card does it in a few calls, so no chunk pictures are kept as on Swing). Tile pictures are the desktop's, scaled
 * the same way (Assets.scaled), until the sprite atlas.
 */
final class GdxTiles {
    private final GdxPages pages;
    private TextureRegion[] regions = new TextureRegion[0];

    GdxTiles(GdxPages pages) {
        this.pages = pages;
    }

    private TextureRegion region(TileManager tm, int id) {
        if (regions.length != tm.tiles.size()) {
            regions = new TextureRegion[tm.tiles.size()];
        }
        TextureRegion r = regions[id];
        if (r == null) {
            r = pages.add(Assets.scaled(TileRenderer.image(id), GdxGame.TILE, GdxGame.TILE));
            regions[id] = r;
        }
        return r;
    }

    /** The minimap's overview (5.2.1): made by the desktop's tile code until the platform has its own. */
    Pixels overview(TileManager tm) {
        java.awt.image.BufferedImage image = TileRenderer.of(tm).renderOverview();
        int w = image.getWidth(), h = image.getHeight();
        return new Pixels(w, h, image.getRGB(0, 0, w, h, null, 0, w));
    }

    void draw(PolygonSpriteBatch batch, TileManager tm, int camX, int camY) {
        if (tm.tileMap == null && tm.regions == null) {
            return;
        }
        int ts = GdxGame.TILE;
        int c0 = Math.max(0, Math.floorDiv(camX, ts)), r0 = Math.max(0, Math.floorDiv(camY, ts));
        int c1 = Math.min(tm.getMaxWorldCol() - 1, Math.floorDiv(camX + GdxGame.WIDTH, ts));
        int r1 = Math.min(tm.getMaxWorldRow() - 1, Math.floorDiv(camY + GdxGame.HEIGHT, ts));
        int layers = tm.getLayerCount();
        for (int layer = 0; layer < layers; layer++) {
            for (int row = r0; row <= r1; row++) {
                for (int col = c0; col <= c1; col++) {
                    int id = tm.regions != null ? tm.regions.get(col, row, layer) : tm.tileMap.getTileNum(col, row, layer);
                    if (id != 0 && id < tm.tiles.size()) {
                        batch.draw(region(tm, id), col * ts - camX, row * ts - camY, ts, ts);
                    }
                }
            }
        }
    }
}
