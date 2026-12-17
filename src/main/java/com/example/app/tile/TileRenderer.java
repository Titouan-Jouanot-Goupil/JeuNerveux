package com.example.app.tile;

import com.example.app.game.Assets;
import com.example.app.utils.FileUtils;
import com.example.app.world.WorldFormat;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Desktop drawing of a {@link TileManager} (5.0.x, phone port step 1d, FEATURE-PHONE.md). The map is drawn from pre-rendered
 * chunks of CHUNK x CHUNK tiles (only the visible ones, kept in a small LRU cache), so a frame costs a handful of drawImage
 * calls instead of hundreds of scaled tile draws. One per tile map, registered as its {@link TileManager.Listener} to drop
 * the chunks of changed tiles.
 */
public final class TileRenderer implements TileManager.Listener {
    private static final int CHUNK = 16;
    private static final int MAX_CACHED_CHUNKS = 16;

    /** Tile pictures by tile id (TileRegistry order), loaded once. */
    private static BufferedImage[] images;
    private final TileManager tm;
    private BufferedImage[] scaledTiles = new BufferedImage[0];

    // CHUNK CACHE (access-ordered LRU)
    private final Map<Integer, BufferedImage> chunkCache = new LinkedHashMap<>(32, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Integer, BufferedImage> eldest) {
            return size() > MAX_CACHED_CHUNKS;
        }
    };

    private TileRenderer(TileManager tm) {
        this.tm = tm;
    }

    /** The renderer of a tile map, made and registered on first use. */
    public static TileRenderer of(TileManager tm) {
        if (tm.listener instanceof TileRenderer r) {
            return r;
        }
        TileRenderer r = new TileRenderer(tm);
        tm.listener = r;
        return r;
    }

    @Override
    public void tileChanged(int col, int row) {
        chunkCache.remove(chunkKey(col / CHUNK, row / CHUNK));
    }

    @Override
    public void allChanged() {
        chunkCache.clear();
    }

    /** The picture of a tile id (a square of its colour when its file is missing). */
    public static BufferedImage image(int id) {
        if (images == null) {
            BufferedImage[] all = new BufferedImage[TileRegistry.ALL.length];
            for (int i = 0; i < all.length; i++) {
                TileRegistry.Def def = TileRegistry.ALL[i];
                all[i] = load(def.file() + ".png", def.colorNum());
            }
            images = all;
        }
        return images[id];
    }

    private static BufferedImage load(String file, int color) {
        BufferedImage image;
        try (InputStream is = FileUtils.loadFile("tiles", file)) {
            image = ImageIO.read(is);
        } catch (IOException e) {
            image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = image.createGraphics();
            g.setColor(relatedColor(color));
            g.fillRect(0, 0, 16, 16);
            g.dispose();
        }
        return image;
    }

    /** The colour of a tile colour code (map editor, overview of a classic map). */
    public static Color relatedColor(int colorNum) {
        return switch (colorNum) {
            case Tile.TRANSPARENT -> Color.BLACK;
            case Tile.GREEN -> Color.GREEN;
            case Tile.DARK_GREEN -> new Color(13, 78, 0);
            case Tile.GRAY -> Color.GRAY;
            case Tile.BROWN -> new Color(104, 38, 27);
            case Tile.YELLOW -> Color.YELLOW;
            case Tile.ORANGE -> Color.ORANGE;
            case Tile.BLUE -> Color.BLUE;
            case Tile.FOREST -> new Color(30, 107, 42);
            case Tile.ROCK -> new Color(122, 116, 104);
            case Tile.DEN -> new Color(62, 42, 34);
            case Tile.GATE -> new Color(200, 120, 40);
            default -> throw new IllegalStateException("Unexpected value: " + colorNum);
        };
    }

    private BufferedImage scaledTile(int id) {
        if (scaledTiles.length != tm.tiles.size()) {
            scaledTiles = new BufferedImage[tm.tiles.size()];
        }
        BufferedImage image = scaledTiles[id];
        if (image == null) {
            image = Assets.scaled(image(id), tm.gc.tileSize, tm.gc.tileSize);
            scaledTiles[id] = image;
        }
        return image;
    }

    private static int chunkKey(int cx, int cy) {
        return cx * 10007 + cy;
    }

    private BufferedImage getChunk(int cx, int cy) {
        int key = chunkKey(cx, cy);
        BufferedImage chunk = chunkCache.get(key);
        if (chunk == null) {
            int size = CHUNK * tm.gc.tileSize;
            chunk = Assets.createImage(size, size, false);
            Graphics2D g = chunk.createGraphics();
            g.setColor(Color.BLACK);
            g.fillRect(0, 0, size, size);
            for (int r = 0; r < CHUNK; r++) {
                int row = cy * CHUNK + r;
                if (row >= tm.getMaxWorldRow()) {
                    break;
                }
                for (int c = 0; c < CHUNK; c++) {
                    int col = cx * CHUNK + c;
                    if (col >= tm.getMaxWorldCol()) {
                        break;
                    }
                    for (int layer = 0; layer < tm.getLayerCount(); layer++) {
                        int id = tm.regions != null ? tm.regions.get(col, row, layer) : tm.tileMap.getTileNum(col, row, layer);
                        if (id != 0 && id < tm.tiles.size()) {
                            g.drawImage(scaledTile(id), c * tm.gc.tileSize, r * tm.gc.tileSize, null);
                        }
                    }
                }
            }
            g.dispose();
            chunkCache.put(key, chunk);
        }
        return chunk;
    }

    public void draw(Graphics2D g2) {
        draw(g2, tm.gc.tracked.getCameraWorldX(), tm.gc.tracked.getCameraWorldY());
    }

    public void draw(Graphics2D g2, int camX, int camY) {
        if (tm.tileMap == null && tm.regions == null) {
            return;
        }
        int chunkPx = CHUNK * tm.gc.tileSize;
        int cx0 = Math.max(0, camX / chunkPx);
        int cy0 = Math.max(0, camY / chunkPx);
        int cx1 = Math.min((tm.getMaxWorldCol() - 1) / CHUNK, (camX + tm.gc.screenWidth) / chunkPx);
        int cy1 = Math.min((tm.getMaxWorldRow() - 1) / CHUNK, (camY + tm.gc.screenHeight) / chunkPx);
        for (int cy = cy0; cy <= cy1; cy++) {
            for (int cx = cx0; cx <= cx1; cx++) {
                g2.drawImage(getChunk(cx, cy), cx * chunkPx - camX, cy * chunkPx - camY, null);
            }
        }
    }

    private static BufferedImage readOverview(java.nio.file.Path dir) {
        try {
            return javax.imageio.ImageIO.read(WorldFormat.overviewFile(dir).toFile());
        } catch (java.io.IOException e) {
            return null;
        }
    }

    /** Overview of the map for the minimap (streamed worlds: the pre-rendered overview.png). */
    public BufferedImage renderOverview() {
        if (tm.regions != null) {
            BufferedImage ov = readOverview(tm.regions.info.dir);
            return ov != null ? ov : new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB);
        }
        BufferedImage image = new BufferedImage(Math.max(1, tm.getMaxWorldCol()), Math.max(1, tm.getMaxWorldRow()), BufferedImage.TYPE_INT_RGB);
        for (int row = 0; row < tm.getMaxWorldRow(); row++) {
            for (int col = 0; col < tm.getMaxWorldCol(); col++) {
                int id = 0;
                for (int layer = tm.getLayerCount() - 1; layer >= 0; layer--) {
                    id = tm.tileMap.getTileNum(col, row, layer);
                    if (id != 0) {
                        break;
                    }
                }
                image.setRGB(col, row, relatedColor(tm.tiles.getTile(id).getColorNum()).getRGB());
            }
        }
        return image;
    }
}
