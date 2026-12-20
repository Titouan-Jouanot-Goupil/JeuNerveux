package com.example.app.tile;

import com.example.app.core.Host;
import com.example.app.utils.*;
import com.example.app.world.RegionTiles;
import com.example.app.world.WorldInfo;

/**
 * Holds the current map: tiles, collisions, gates, streamed regions. Drawn by tile/TileRenderer on desktop (5.0.x, phone
 * port step 1d), which hears of changed tiles through {@link Listener}.
 */
public class TileManager {

    final Host gc;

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

    // If the map is 50x50 the 50th tile will be nbCol=0, nbRow = 1...
    public ILinkedList<Integer> spawnableTiles = new LinkedList<>();

    /** Told when tiles change, so a display drops what it drew of them (5.0.x: the desktop's chunk cache). */
    public interface Listener {
        /** One tile changed. */
        void tileChanged(int col, int row);

        /** Any tile may have changed (a new map, gates opened). */
        void allChanged();
    }

    /** The display listening to tile changes, or null. */
    public Listener listener;

    public TileManager(Host gc){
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

    private void addTile(int color, boolean collision) {
        tiles.add(new Tile(color, collision));
    }

    private void getTileImage(){
        // THE FIRST TILE MUST BE TRANSPARENT (SKIPPED WHEN DRAWN). Ids and properties: TileRegistry
        for (TileRegistry.Def def : TileRegistry.ALL) {
            addTile(def.colorNum(), def.solid());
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
            tileChanged(col, row);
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
        tileChanged(col, row);
        version++;
    }

    /** Recompute everything after many direct edits of tileMap. */
    public void refreshAll() {
        computeLookups();
        allChanged();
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
        allChanged();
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
            allChanged();
            version++;
        }
    }

    /** Open one gate (route gate id = its zone, side gates after) of a streamed world. */
    public void openGate(int id) {
        if (regions != null) {
            regions.openGate(id);
            allChanged();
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

    /**
     * Classic maps saved in the tile map editor while a debug game runs (5.4.6, debug.LiveMaps), by name: they replace the
     * build's copy for the rest of the run. Empty without the debug mode. Game thread only.
     */
    private static final java.util.Map<String, TileMap> LIVE = new java.util.HashMap<>();

    /** Debug mode, game thread: a classic map saved while the game runs, used from now on when that map opens. */
    public static void useLive(String name, TileMap map) {
        LIVE.put(name, map);
    }

    /** Whether the classic map of this name is the one on screen (not the streamed world). */
    public boolean shows(String name) {
        return regions == null && tileMap != null && name.equals(mapName);
    }

    public void loadMap(){
        assert mapName != null;

        TileMap live = LIVE.get(mapName);
        if (live != null) {
            setTileMap(live.copy());
            return;
        }
        int[] dimensions = getMapDimensions();
        TileMap map = new TileMap(dimensions[0], dimensions[1], dimensions[2]);
        FileUtils.loadMap(map, mapName);
        setTileMap(map);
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

    private void tileChanged(int col, int row) {
        if (listener != null) {
            listener.tileChanged(col, row);
        }
    }

    private void allChanged() {
        if (listener != null) {
            listener.allChanged();
        }
    }
}
