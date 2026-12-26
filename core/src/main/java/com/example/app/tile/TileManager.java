package com.example.app.tile;

import com.example.app.core.Host;
import com.example.app.world.RegionTiles;
import com.example.app.world.WorldInfo;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.Map;

/**
 * Holds the current map: tiles, collisions, gates, streamed regions. Drawn by the platform (gdx.GdxTiles),
 * which sees by {@link #getVersion} that tiles changed.
 */
public class TileManager {

    final Host host;

    // WORLD VARIABLES
    private int maxWorldCol, maxWorldRow, layerCount;
    private int maxWorldWidth, maxWorldHeight;

    // CLASS VARIABLES
    private String mapName;
    public TileMap tileMap;
    public RegionTiles regions;

    // Incremented whenever a tile changes (minimap cache)
    private int version;

    // FAST LOOKUPS
    private boolean[] solid = new boolean[0];
    /** What was built on this map after it was made; null: nothing. */
    private Plot fence, roads;

    public TileManager(Host host){
        this.host = host;

        // Tile types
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

    // ---------------------------------------------------------------- LOOKUPS

    /** Nobody walks there: the ground, or what was built on it. */
    public boolean isSolidTile(int col, int row) {
        return fence != null && fence.has(col, row) || isSolidGround(col, row);
    }

    /** Who walks goes round these posts; one sees, shoots and flies over them. Null: no fence. */
    public void setFence(Plot posts) {
        fence = posts;
    }

    public boolean hasFence() {
        return fence != null;
    }

    /** Gravel lies on these tiles, over the ground and what grew there. */
    public void setRoads(Plot gravel) {
        roads = gravel;
    }

    /** The ground alone: one sees and leaps over what was built on it. */
    public boolean isSolidGround(int col, int row) {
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
        return isSolidTile((int) (x / host.tileSize), (int) (y / host.tileSize));
    }

    /** The same for who leaps over what was built. */
    public boolean isSolidGroundAt(double x, double y) {
        return x < 0 || y < 0 || isSolidGround((int) (x / host.tileSize), (int) (y / host.tileSize));
    }

    /** Water, bog or lava a flyer can cross (not a bridge, not a wall over the water). */
    public boolean isWaterTile(int col, int row) {
        if (col < 0 || row < 0 || col >= maxWorldCol || row >= maxWorldRow || !isSolidGround(col, row)) {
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
        int col = (int) (x / host.tileSize), row = (int) (y / host.tileSize);
        if (col >= maxWorldCol || row >= maxWorldRow) {
            return true;
        }
        if (!isSolidGround(col, row)) {
            return false;
        }
        return !(TileRegistry.isLiquid(layerTile(col, row, 0)) && !TileRegistry.isSolid(layerTile(col, row, 1))
                && !TileRegistry.isSolid(layerTile(col, row, 2)));
    }

    /** The tile at a place of the map, on one of its layers. */
    public int layerTile(int col, int row, int layer) {
        if (roads != null && roads.has(col, row)) {
            return layer == 0 ? Tiles.GRAVEL : Tiles.EMPTY;
        }
        if (regions != null) {
            return regions.get(col, row, layer);
        }
        return layer < layerCount ? tileMap.getTileNum(col, row, layer) : 0;
    }

    private void computeLookups() {
        solid = new boolean[maxWorldCol * maxWorldRow];
        for (int row = 0; row < maxWorldRow; row++) {
            for (int col = 0; col < maxWorldCol; col++) {
                boolean blocked = false;
                for (int layer = 0; layer < layerCount; layer++) {
                    if (TileRegistry.isSolid(tileMap.getTileNum(col, row, layer))) {
                        blocked = true;
                    }
                }
                solid[col + row * maxWorldCol] = blocked;
            }
        }
    }

    /** Recompute everything after many direct edits of tileMap. */
    public void refreshAll() {
        computeLookups();
        version++;
    }

    // ---------------------------------------------------------------- LOADING

    /** Switch to a streamed world (huge adventure map). */
    public void loadWorld(WorldInfo info) {
        closeRegions();
        fence = null;
        roads = null;
        boolean[] solidById = new boolean[256];
        for (int id = 0; id < TileRegistry.ALL.length; id++) {
            solidById[id] = TileRegistry.isSolid(id);
        }
        regions = new RegionTiles(info, solidById);
        tileMap = null;
        mapName = info.dir.getFileName().toString();
        maxWorldCol = info.cols;
        maxWorldRow = info.rows;
        layerCount = 3;
        maxWorldWidth = maxWorldCol * host.tileSize;
        maxWorldHeight = maxWorldRow * host.tileSize;
        solid = new boolean[0];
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

    /** Open one gate (route gate id = its zone, side gates after) of a streamed world. */
    public void openGate(int id) {
        if (regions != null) {
            regions.openGate(id);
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

    public void loadMap(String mapName){
        setMapName(mapName);
        loadMap();
    }

    /**
     * Classic maps saved in the tile map editor while a debug game runs (debug.LiveMaps), by name: they replace the build's
     * copy for the rest of the run. Empty without the debug mode. Game thread only.
     */
    private static final Map<String, TileMap> LIVE = new HashMap<>();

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
        try {
            setTileMap(TileMap.load(mapName));
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot open the map " + mapName, e);
        }
    }

    public void setTileMap(TileMap map) {
        closeRegions();
        tileMap = map;
        maxWorldCol = tileMap.getMaxCol();
        maxWorldRow = tileMap.getMaxRow();
        layerCount = tileMap.getLayerCount();
        maxWorldWidth = maxWorldCol * host.tileSize;
        maxWorldHeight = maxWorldRow * host.tileSize;
        refreshAll();
    }
}
