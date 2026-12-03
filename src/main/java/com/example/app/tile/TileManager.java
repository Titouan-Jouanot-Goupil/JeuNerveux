package com.example.app.tile;

import com.example.app.GameCanvas;
import com.example.app.event.component.ComponentChangeMap;
import com.example.app.game.Assets;
import com.example.app.utils.*;
import com.example.app.world.RegionTiles;
import com.example.app.world.WorldFormat;
import com.example.app.world.WorldInfo;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Holds the current map and draws it.
 * The map is drawn from pre-rendered chunks of CHUNK x CHUNK tiles (only the visible ones,
 * kept in a small LRU cache), so a frame costs a handful of drawImage calls instead of
 * hundreds of scaled tile draws.
 */
public class TileManager {

    final GameCanvas gc;

    private static final int CHUNK = 16;
    private static final int MAX_CACHED_CHUNKS = 16;

    // WORLD VARIABLES
    private int maxWorldCol, maxWorldRow, layerCount;
    private int maxWorldWidth, maxWorldHeight;

    // CLASS VARIABLES
    public final TileLinkedList tiles = new TileLinkedList();
    private String mapName;
    public TileMap tileMap;
    public RegionTiles regions;

    // Incremented whenever a tile changes (minimap cache)
    private int version;

    // FAST LOOKUPS
    private boolean[] solid = new boolean[0];
    private int[] spawnable = new int[0];
    private BufferedImage[] scaledTiles = new BufferedImage[0];

    // If the map is 50x50 the 50th tile will be nbCol=0, nbRow = 1...
    public ILinkedList<Integer> spawnableTiles = new LinkedList<>();

    // CHUNK CACHE (access-ordered LRU)
    private final Map<Integer, BufferedImage> chunkCache = new LinkedHashMap<>(32, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Integer, BufferedImage> eldest) {
            return size() > MAX_CACHED_CHUNKS;
        }
    };

    public TileManager(GameCanvas gc){
        this.gc = gc;

        // Tile types
        getTileImage();
    }

    public void setMapName(String mapName) {
        this.mapName = mapName;
    }

    public String getMapName() {
        return mapName;
    }

    public int getMaxWorldCol() {
        return maxWorldCol;
    }

    public int getMaxWorldRow() {
        return maxWorldRow;
    }

    public int getWorldWidth() {
        return maxWorldWidth;
    }

    public int getWorldHeight() {
        return maxWorldHeight;
    }

    public int getVersion() {
        return version;
    }

    public int getLayerCount() {
        return layerCount;
    }

    private void addTile(String file, int color, boolean collision) {
        BufferedImage image;
        try (InputStream is = FileUtils.loadFile("tiles", file)) {
            image = ImageIO.read(is);
        } catch (IOException e) {
            image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = image.createGraphics();
            g.setColor(Tile.getRelatedColor(color));
            g.fillRect(0, 0, 16, 16);
            g.dispose();
        }
        tiles.add(new Tile(image, color, collision));
    }

    private void getTileImage(){
        // THE FIRST TILE MUST BE TRANSPARENT (SKIPPED WHEN DRAWN). Ids and properties: TileRegistry
        for (TileRegistry.Def def : TileRegistry.ALL) {
            addTile(def.file() + ".png", def.colorNum(), def.solid());
        }
    }

    // ---------------------------------------------------------------- LOOKUPS

    public boolean isSolidTile(int col, int row) {
        if (regions != null) {
            return regions.isSolid(col, row);
        }
        if (col < 0 || row < 0 || col >= maxWorldCol || row >= maxWorldRow) {
            return true;
        }
        return solid[col + row * maxWorldCol];
    }

    /** True if the world pixel (x, y) is inside a blocking tile or outside the map. */
    public boolean isSolidAt(double x, double y) {
        if (x < 0 || y < 0) {
            return true;
        }
        return isSolidTile((int) (x / gc.tileSize), (int) (y / gc.tileSize));
    }

    /** Water, bog or lava a flyer can cross (not a bridge, not a wall over the water). */
    public boolean isWaterTile(int col, int row) {
        if (col < 0 || row < 0 || col >= maxWorldCol || row >= maxWorldRow || !isSolidTile(col, row)) {
            return false;
        }
        return TileRegistry.isLiquid(layerTile(col, row, 0)) && !TileRegistry.isSolid(layerTile(col, row, 1))
                && !TileRegistry.isSolid(layerTile(col, row, 2));
    }

    /** Open sea: water with no zone (around the island and its islets). */
    public boolean isSea(int col, int row) {
        return regions != null && zoneAt(col, row) < 0 && isWaterTile(col, row);
    }

    /** Like isSolidAt, but water, bog and lava do not block (flying creatures, projectiles). */
    public boolean isBlockedForFlyer(double x, double y) {
        if (x < 0 || y < 0) {
            return true;
        }
        int col = (int) (x / gc.tileSize), row = (int) (y / gc.tileSize);
        if (col >= maxWorldCol || row >= maxWorldRow) {
            return true;
        }
        if (!isSolidTile(col, row)) {
            return false;
        }
        return !(TileRegistry.isLiquid(layerTile(col, row, 0)) && !TileRegistry.isSolid(layerTile(col, row, 1))
                && !TileRegistry.isSolid(layerTile(col, row, 2)));
    }

    private int layerTile(int col, int row, int layer) {
        if (regions != null) {
            return regions.get(col, row, layer);
        }
        return layer < layerCount ? tileMap.getTileNum(col, row, layer) : 0;
    }

    /** Random walkable tile index (col + row * maxCol), or -1. */
    public int randomSpawnableTile() {
        if (spawnable.length == 0) {
            return -1;
        }
        return spawnable[(int) (Math.random() * spawnable.length)];
    }

    public int[] getSpawnableArray() {
        return spawnable;
    }

    private void computeLookups() {
        solid = new boolean[maxWorldCol * maxWorldRow];
        spawnableTiles.clear();
        int count = 0;
        for (int row = 0; row < maxWorldRow; row++) {
            for (int col = 0; col < maxWorldCol; col++) {
                boolean blocked = false;
                for (int layer = 0; layer < layerCount; layer++) {
                    if (tiles.getTile(tileMap.getTileNum(col, row, layer)).isCollision()) {
                        blocked = true;
                    }
                }
                solid[col + row * maxWorldCol] = blocked;
                if (!blocked) {
                    count++;
                }
            }
        }
        spawnable = new int[count];
        int i = 0;
        for (int t = 0; t < solid.length; t++) {
            if (!solid[t]) {
                spawnable[i++] = t;
                spawnableTiles.add(t);
            }
        }
    }

    /** Change one tile (gates opening, editor...) and refresh the caches. */
    public void setTile(int col, int row, int layer, int tileId) {
        if (col < 0 || row < 0 || col >= maxWorldCol || row >= maxWorldRow || layer >= layerCount) {
            return;
        }
        if (regions != null) {
            regions.set(col, row, layer, tileId);
            chunkCache.remove(chunkKey(col / CHUNK, row / CHUNK));
            version++;
            return;
        }
        tileMap.setTileNum(tileId, col, row, layer);
        boolean blocked = false;
        for (int l = 0; l < layerCount; l++) {
            if (tiles.getTile(tileMap.getTileNum(col, row, l)).isCollision()) {
                blocked = true;
            }
        }
        solid[col + row * maxWorldCol] = blocked;
        chunkCache.remove(chunkKey(col / CHUNK, row / CHUNK));
        version++;
    }

    /** Recompute everything after many direct edits of tileMap. */
    public void refreshAll() {
        computeLookups();
        chunkCache.clear();
        version++;
    }

    // ---------------------------------------------------------------- LOADING

    /** Switch to a streamed world (huge adventure map). */
    public void loadWorld(WorldInfo info) {
        closeRegions();
        boolean[] solidById = new boolean[256];
        for (int id = 0; id < tiles.size(); id++) {
            solidById[id] = tiles.getTile(id).isCollision();
        }
        regions = new RegionTiles(info, solidById);
        tileMap = null;
        mapName = info.dir.getFileName().toString();
        maxWorldCol = info.cols;
        maxWorldRow = info.rows;
        layerCount = 3;
        maxWorldWidth = maxWorldCol * gc.tileSize;
        maxWorldHeight = maxWorldRow * gc.tileSize;
        solid = new boolean[0];
        spawnable = new int[0];
        spawnableTiles.clear();
        chunkCache.clear();
        version++;
    }

    private void closeRegions() {
        if (regions != null) {
            regions.shutdown();
            regions = null;
        }
    }

    public boolean isStreamed() {
        return regions != null;
    }

    /** Zone of a tile in a streamed world (-1 = none or classic map). */
    public int zoneAt(int col, int row) {
        return regions != null ? regions.zone(col, row) : -1;
    }

    /** Load the regions around a tile in the background (call every frame with the camera tile). */
    public void prefetch(int col, int row) {
        if (regions != null) {
            regions.prefetchAround(col, row, 2);
        }
    }

    /** Open the gates of a zone of a streamed world. */
    public void openZoneGates(int zone) {
        if (regions != null) {
            regions.openZoneGates(zone);
            chunkCache.clear();
            version++;
        }
    }

    /** Open one gate (route gate id = its zone, side gates after) of a streamed world. */
    public void openGate(int id) {
        if (regions != null) {
            regions.openGate(id);
            chunkCache.clear();
            version++;
        }
    }

    /** Whether a gate of a streamed world is open. */
    public boolean isGateOpen(int id) {
        return regions != null && regions.isGateOpen(id);
    }

    /** Gate id of a tile of a streamed world, -1 if none. */
    public int gateAt(int col, int row) {
        return regions != null ? regions.gateAt(col, row) : -1;
    }

    public int[] getMapDimensions(){
        return FileUtils.getMapDimensions(mapName);
    }

    public void loadMap(String mapName){
        setMapName(mapName);
        loadMap();
    }

    public void loadMap(){
        assert mapName != null;

        int[] dimensions = getMapDimensions();
        TileMap map = new TileMap(dimensions[0], dimensions[1], dimensions[2]);
        FileUtils.loadMap(map, mapName);
        setTileMap(map);

        gc.eventChangeMap.trigger(new ComponentChangeMap(mapName, spawnableTiles));
        gc.uiM.uiMap.initMap(tileMap);
    }

    public void setTileMap(TileMap map) {
        closeRegions();
        tileMap = map;
        maxWorldCol = tileMap.getMaxCol();
        maxWorldRow = tileMap.getMaxRow();
        layerCount = tileMap.getLayerCount();
        maxWorldWidth = maxWorldCol * gc.tileSize;
        maxWorldHeight = maxWorldRow * gc.tileSize;
        refreshAll();
    }

    public void setTileMapNum(int[][][] tileMapNum) {
        setTileMap(new TileMap(tileMapNum));
    }

    // ---------------------------------------------------------------- DRAWING

    private BufferedImage scaledTile(int id) {
        if (scaledTiles.length != tiles.size()) {
            scaledTiles = new BufferedImage[tiles.size()];
        }
        BufferedImage image = scaledTiles[id];
        if (image == null) {
            image = Assets.scaled(tiles.getTile(id).getImage(), gc.tileSize, gc.tileSize);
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
            int size = CHUNK * gc.tileSize;
            chunk = Assets.createImage(size, size, false);
            Graphics2D g = chunk.createGraphics();
            g.setColor(Color.BLACK);
            g.fillRect(0, 0, size, size);
            for (int r = 0; r < CHUNK; r++) {
                int row = cy * CHUNK + r;
                if (row >= maxWorldRow) {
                    break;
                }
                for (int c = 0; c < CHUNK; c++) {
                    int col = cx * CHUNK + c;
                    if (col >= maxWorldCol) {
                        break;
                    }
                    for (int layer = 0; layer < layerCount; layer++) {
                        int id = regions != null ? regions.get(col, row, layer) : tileMap.getTileNum(col, row, layer);
                        if (id != 0 && id < tiles.size()) {
                            g.drawImage(scaledTile(id), c * gc.tileSize, r * gc.tileSize, null);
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
        draw(g2, gc.tracked.getCameraWorldX(), gc.tracked.getCameraWorldY());
    }

    public void draw(Graphics2D g2, int camX, int camY) {
        if (tileMap == null && regions == null) {
            return;
        }
        int chunkPx = CHUNK * gc.tileSize;
        int cx0 = Math.max(0, camX / chunkPx);
        int cy0 = Math.max(0, camY / chunkPx);
        int cx1 = Math.min((maxWorldCol - 1) / CHUNK, (camX + gc.screenWidth) / chunkPx);
        int cy1 = Math.min((maxWorldRow - 1) / CHUNK, (camY + gc.screenHeight) / chunkPx);
        for (int cy = cy0; cy <= cy1; cy++) {
            for (int cx = cx0; cx <= cx1; cx++) {
                g2.drawImage(getChunk(cx, cy), cx * chunkPx - camX, cy * chunkPx - camY, null);
            }
        }
    }

    /** Overview of the map for the minimap (streamed worlds: the pre-rendered overview.png). */
    public BufferedImage renderOverview() {
        if (regions != null) {
            BufferedImage ov = WorldFormat.readOverview(regions.info.dir);
            return ov != null ? ov : new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB);
        }
        BufferedImage image = new BufferedImage(Math.max(1, maxWorldCol), Math.max(1, maxWorldRow), BufferedImage.TYPE_INT_RGB);
        for (int row = 0; row < maxWorldRow; row++) {
            for (int col = 0; col < maxWorldCol; col++) {
                int id = 0;
                for (int layer = layerCount - 1; layer >= 0; layer--) {
                    id = tileMap.getTileNum(col, row, layer);
                    if (id != 0) {
                        break;
                    }
                }
                image.setRGB(col, row, Tile.getRelatedColor(tiles.getTile(id).getColorNum()).getRGB());
            }
        }
        return image;
    }
}
