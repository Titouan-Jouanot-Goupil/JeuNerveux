package com.example.app.gdx;

import com.badlogic.gdx.graphics.g2d.PolygonSpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.example.app.core.Pixels;
import com.example.app.tile.Groves;
import com.example.app.tile.Tile;
import com.example.app.tile.TileDress;
import com.example.app.tile.TileManager;
import com.example.app.tile.TileRegistry;
import com.example.app.world.WorldFormat;

import java.io.IOException;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;

/**
 * The world's tiles on libGDX: every visible tile of every layer drawn from the texture pages, each frame (the graphics card
 * does it in a few calls, so nothing is kept). Where two grounds meet, a picture laid over the corner of four tiles rounds the line
 * between them ({@link TileDress}); the pictures come from the sprite atlas baked at build time.
 */
final class GdxTiles {
    private final GdxArt art;

    GdxTiles(GdxArt art) {
        this.art = art;
    }

    /**
     * The minimap's overview: a streamed world's overview file, else one pixel a tile in its colour code's colour (from the
     * core: Tile.overviewRgb).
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
        Arrays.fill(rgb, 0xFF000000);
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

    /** The view's ground, a tile more on each side (one reads the neighbours of what one draws). */
    private int[] ground = new int[0];
    private int c0, r0, wide;
    /** What stands on the view's tiles and two more on each side: those just outside reach in, and look at their own neighbours. */
    private int[] standing = new int[0];
    private static final int MARGIN = 2;

    private int ground(int col, int row) {
        return ground[(row - r0) * wide + col - c0];
    }

    /** The ground at a place: water or sand laid over the ground, as the classic maps do, counts as the ground there. */
    private static int groundOf(TileManager tm, TileDress dress, int col, int row) {
        int c = Math.clamp(col, 0, tm.getMaxWorldCol() - 1), r = Math.clamp(row, 0, tm.getMaxWorldRow() - 1);
        int over = tm.getLayerCount() > 1 ? tm.layerTile(c, r, 1) : 0;
        return over != 0 && dress.height(over) >= 0 ? over : tm.layerTile(c, r, 0);
    }

    void draw(PolygonSpriteBatch batch, TileManager tm, int camX, int camY) {
        if (tm.tileMap == null && tm.regions == null) {
            return;
        }
        int ts = GdxGame.TILE;
        int left = Math.max(0, Math.floorDiv(camX, ts)), top = Math.max(0, Math.floorDiv(camY, ts));
        int right = Math.min(tm.getMaxWorldCol() - 1, Math.floorDiv(camX + GdxGame.WIDTH, ts));
        int bottom = Math.min(tm.getMaxWorldRow() - 1, Math.floorDiv(camY + GdxGame.HEIGHT, ts));
        if (right < left || bottom < top) {
            return;
        }
        readGround(tm, left, top, right, bottom);
        double now = System.nanoTime() / 1e9;
        for (int row = top; row <= bottom; row++) {
            for (int col = left; col <= right; col++) {
                int id = ground(col, row);
                draw(batch, id, alone(id, col, row) ? TileDress.choose(art.dress().tile(id), col, row) : 0, now, col * ts - camX, row * ts - camY);
            }
        }
        for (int row = top; row <= bottom + 1; row++) {
            for (int col = left; col <= right + 1; col++) {
                corner(batch, col, row, now, col * ts - ts / 2 - camX, row * ts - ts / 2 - camY);
            }
        }
        for (int layer = 0; layer < tm.getLayerCount(); layer++) {
            for (int row = top; row <= bottom; row++) {
                for (int col = left; col <= right; col++) {
                    int id = tm.layerTile(col, row, layer);
                    // A wall among the grounds keeps its corners; trees and rocks come after all this
                    if (art.dress().height(id) < 0 && !stands(id, layer)) {
                        draw(batch, id, TileDress.choose(art.dress().tile(id), col, row), now, col * ts - camX, row * ts - camY);
                    }
                }
            }
        }
        scenery(batch, tm, new int[]{left, top, right, bottom}, camX, camY);
    }

    /** Is it a tree or a rock on a ground? One with no ground under it fills its square. */
    private boolean stands(int id, int layer) {
        return layer > 0 && art.dress().stand(id) != null;
    }

    /** Trees and rocks over all the rest of the land: those of a tile more on each side reach into the view. */
    private void scenery(PolygonSpriteBatch batch, TileManager tm, int[] view, int camX, int camY) {
        int ts = GdxGame.TILE, side = (int) (Groves.SIDE * ts), c = view[0] - MARGIN, r = view[1] - MARGIN, across = view[2] - view[0] + 1 + 2 * MARGIN;
        int count = across * (view[3] - view[1] + 1 + 2 * MARGIN);
        if (standing.length < count) {
            standing = new int[count];
        }
        for (int i = 0; i < count; i++) {
            standing[i] = standingOn(tm, c + i % across, r + i / across);
        }
        new Groves(art.dress()).draw((col, row) -> standing[(row - r) * across + col - c], view[0], view[1], view[2], view[3],
                (id, part, look, col, row) -> batch.draw(art.scenery(id, part, look), Math.round(col * ts) - camX, Math.round(row * ts) - camY, side, side));
    }

    private int standingOn(TileManager tm, int col, int row) {
        if (col < 0 || row < 0 || col >= tm.getMaxWorldCol() || row >= tm.getMaxWorldRow()) {
            return 0;
        }
        for (int layer = tm.getLayerCount() - 1; layer > 0; layer--) {
            int id = tm.layerTile(col, row, layer);
            if (stands(id, layer)) {
                return id;
            }
        }
        return 0;
    }

    private void readGround(TileManager tm, int left, int top, int right, int bottom) {
        c0 = left - 1;
        r0 = top - 1;
        wide = right - left + 3;
        int count = wide * (bottom - top + 3);
        if (ground.length < count) {
            ground = new int[count];
        }
        for (int i = 0; i < count; i++) {
            ground[i] = groundOf(tm, art.dress(), c0 + i % wide, r0 + i / wide);
        }
    }

    /** The same ground all around: only there a look of its own, which no border would cut. */
    private boolean alone(int id, int col, int row) {
        for (int i = 0; i < 9; i++) {
            if (ground(col + i % 3 - 1, row + i / 3 - 1) != id) {
                return false;
            }
        }
        return true;
    }

    private void draw(PolygonSpriteBatch batch, int id, int look, double now, int x, int y) {
        if (id != 0 && id < TileRegistry.ALL.length) {
            batch.draw(art.tile(id, look, art.dress().tile(id).get(look).frame(now)), x, y, GdxGame.TILE, GdxGame.TILE);
        }
    }

    /** Where four tiles meet: the lowest ground whole, with its shore, then each higher one through its border. */
    private void corner(PolygonSpriteBatch batch, int col, int row, double now, int x, int y) {
        TileDress dress = art.dress();
        List<TileDress.Layer> layers = dress.corner(ground(col - 1, row - 1), ground(col, row - 1), ground(col - 1, row), ground(col, row));
        int ts = GdxGame.TILE;
        for (int i = 0; i < layers.size(); i++) {
            int id = layers.get(i).id(), own = dress.tile(id).getFirst().frame(now);
            if (i == 0) {
                batch.draw(art.middle(id, own), x, y, ts, ts);
                List<TileDress.Look> shore = dress.shore(id);
                if (!shore.isEmpty()) {
                    int look = TileDress.choose(shore, col, row);
                    batch.draw(art.shore(id, look, shore.get(look).frame(now), own % shore.get(look).own(), layers.get(1).around()), x, y, ts, ts);
                }
                continue;
            }
            int beside = layers.size() == 2 && dress.edgeOver(id, layers.getFirst().id()) ? layers.getFirst().id() : TileDress.ANY;
            List<TileDress.Look> edge = dress.edge(id, beside);
            int look = TileDress.choose(edge, col, row), around = layers.get(i).around();
            if (edge.isEmpty()) {
                straight(batch, art.middle(id, own), around, x, y);
            } else {
                batch.draw(art.edge(id, beside, look, edge.get(look).frame(now), own % edge.get(look).own(), around), x, y, ts, ts);
            }
        }
    }

    /** A ground nobody painted a border for: its quarters as they are. */
    private void straight(PolygonSpriteBatch batch, TextureRegion whole, int around, int x, int y) {
        int half = GdxGame.TILE / 2;
        float u = (whole.getU() + whole.getU2()) / 2, v = (whole.getV() + whole.getV2()) / 2;
        for (int i = 0; i < 4; i++) {
            if ((around >> i & 1) == 1) {
                boolean east = i % 2 == 1, south = i > 1;
                // The regions are flipped for the view's downward y: getV2 is their top
                batch.draw(whole.getTexture(), x + (east ? half : 0), y + (south ? half : 0), half, half,
                        east ? u : whole.getU(), south ? v : whole.getV2(), east ? whole.getU2() : u, south ? whole.getV() : v);
            }
        }
    }
}
