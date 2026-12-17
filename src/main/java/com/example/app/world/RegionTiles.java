package com.example.app.world;

import com.example.app.tile.Tiles;

import java.util.*;
import java.util.concurrent.*;

/**
 * A huge map streamed in 64x64-tile regions. Regions are read on demand (a background thread prefetches
 * the ones around the camera, a synchronous read covers any miss), kept in an LRU cache and dropped when far.
 * Only the game thread touches the cache; the loader thread only decodes files.
 */
public final class RegionTiles {

    public static final int R = WorldFormat.REGION;
    private static final int MAX_CACHED = 240; // 25 regions around each simulation centre (the player and up to 5 live bots, 4.11.0)

    public final WorldInfo info;
    private final boolean[] solidById;
    private final Set<Integer> openedGates = new HashSet<>();

    /**
     * The regions in memory, by index rx + ry * gridCols (4.20.58, #15). A LinkedHashMap<Long, Region> in access order
     * before: its keys hashed to rx ^ ry, so most lookups walked tree buckets and boxed a Long, 40% of the game's update
     * and 45% of what it allocated. Same rule as before: at most MAX_CACHED, the least recently used one (looked up or
     * installed) is dropped when one more is installed, so the same regions are dropped at the same moments.
     */
    private final Region[] cache;
    private final int gridCols;
    /** The cached regions, in no order (dropping one looks for the least recently used). */
    private final ArrayList<Region> cached = new ArrayList<>(MAX_CACHED + 1);
    /** Stamps every use: a region's last use is its stamp. */
    private long clock;
    private final Map<Long, Future<Region>> pending = new HashMap<>();
    private final ExecutorService loader = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "region-loader");
        t.setDaemon(true);
        return t;
    });

    // Stats for the debug overlay
    public int syncLoads, asyncLoads;

    /** One region in memory. */
    public static final class Region {
        final byte[] ground, decor, obstacle, zone;
        final boolean[] solid = new boolean[R * R];
        /** Its index in the cache, and its last use (4.20.58). */
        int index;
        long used;

        Region(byte[][] layers) {
            ground = layers[0];
            decor = layers[1];
            obstacle = layers[2];
            zone = layers[3];
        }
    }

    public RegionTiles(WorldInfo info, boolean[] solidById) {
        this.info = info;
        this.solidById = solidById;
        gridCols = (info.cols + R - 1) / R;
        cache = new Region[gridCols * ((info.rows + R - 1) / R)];
    }

    private static long key(int rx, int ry) {
        return ((long) rx << 32) | (ry & 0xFFFFFFFFL);
    }

    // ------------------------------------------------------------------ ACCESS

    private Region region(int col, int row) {
        int rx = col / R, ry = row / R;
        Region r = cache[rx + ry * gridCols];
        if (r != null) {
            r.used = ++clock;
            return r;
        }
        long k = key(rx, ry);
        Future<Region> f = pending.remove(k);
        try {
            if (f != null) {
                r = f.get();
                asyncLoads++;
            } else {
                r = load(rx, ry);
                syncLoads++;
            }
        } catch (Exception e) {
            r = load(rx, ry);
        }
        install(k, r);
        return r;
    }

    private Region load(int rx, int ry) {
        byte[][] layers = WorldFormat.readRegion(info.dir, rx, ry);
        return new Region(layers);
    }

    private void install(long k, Region r) {
        // Opened gates (defeated bosses and mini bosses)
        for (int i = 0; i < R * R; i++) {
            if ((r.obstacle[i] & 255) == Tiles.GATE && openedGates.contains(gateIdOf(r.zone[i] & 255))) {
                r.obstacle[i] = 0;
            }
        }
        computeSolid(r);
        r.index = (int) (k >> 32) + (int) k * gridCols;
        r.used = ++clock;
        Region prev = cache[r.index];
        if (prev != null) {
            cached.remove(prev);     // replaced (not expected: a region is only installed when missing), nothing dropped, as before
        }
        cache[r.index] = r;
        cached.add(r);
        if (prev == null && cached.size() > MAX_CACHED) {
            // The least recently used one goes (never the one just installed)
            int old = 0;
            for (int j = 1; j < cached.size(); j++) {
                if (cached.get(j).used < cached.get(old).used) {
                    old = j;
                }
            }
            cache[cached.get(old).index] = null;
            cached.remove(old);
        }
    }

    private void computeSolid(Region r) {
        for (int i = 0; i < R * R; i++) {
            r.solid[i] = solidById[r.ground[i] & 255] || solidById[r.decor[i] & 255] || solidById[r.obstacle[i] & 255];
        }
    }

    private boolean inside(int col, int row) {
        return col >= 0 && row >= 0 && col < info.cols && row < info.rows;
    }

    public int get(int col, int row, int layer) {
        if (!inside(col, row)) {
            return 0;
        }
        Region r = region(col, row);
        int i = (col % R) + (row % R) * R;
        return switch (layer) {
            case 0 -> r.ground[i] & 255;
            case 1 -> r.decor[i] & 255;
            default -> r.obstacle[i] & 255;
        };
    }

    /** Gate id of a zone byte, -1 if it is not a gate tile. */
    private static int gateIdOf(int zoneByte) {
        return zoneByte >= WorldInfo.GATE_BASE && zoneByte != 255 ? zoneByte - WorldInfo.GATE_BASE : -1;
    }

    /** Zone of a tile, -1 for none (sea, walls, islets). A gate tile belongs to the lower of its two zones. */
    public int zone(int col, int row) {
        if (!inside(col, row)) {
            return -1;
        }
        int z = region(col, row).zone[(col % R) + (row % R) * R] & 255;
        if (z == 255) {
            return -1;
        }
        int g = gateIdOf(z);
        if (g < 0) {
            return z;
        }
        WorldInfo.Gate gate = info.gateById(g);
        return gate == null ? -1 : gate.a;
    }

    /** Gate id of a tile (open or closed), -1 if none. */
    public int gateAt(int col, int row) {
        return inside(col, row) ? gateIdOf(region(col, row).zone[(col % R) + (row % R) * R] & 255) : -1;
    }

    public boolean isSolid(int col, int row) {
        if (!inside(col, row)) {
            return true;
        }
        return region(col, row).solid[(col % R) + (row % R) * R];
    }

    public void set(int col, int row, int layer, int id) {
        if (!inside(col, row)) {
            return;
        }
        Region r = region(col, row);
        int i = (col % R) + (row % R) * R;
        byte b = (byte) id;
        switch (layer) {
            case 0 -> r.ground[i] = b;
            case 1 -> r.decor[i] = b;
            default -> r.obstacle[i] = b;
        }
        r.solid[i] = solidById[r.ground[i] & 255] || solidById[r.decor[i] & 255] || solidById[r.obstacle[i] & 255];
    }

    // ------------------------------------------------------------------ STREAMING

    /** Queue the regions around a tile for background loading and drop the far ones. */
    public void prefetchAround(int col, int row, int radiusRegions) {
        int rx0 = col / R, ry0 = row / R;
        for (int dy = -radiusRegions; dy <= radiusRegions; dy++) {
            for (int dx = -radiusRegions; dx <= radiusRegions; dx++) {
                int rx = rx0 + dx, ry = ry0 + dy;
                if (rx < 0 || ry < 0 || rx * R >= info.cols || ry * R >= info.rows) {
                    continue;
                }
                long k = key(rx, ry);
                if (cache[rx + ry * gridCols] == null && !pending.containsKey(k)) {
                    pending.put(k, loader.submit(() -> load(rx, ry)));
                }
            }
        }
        // Install finished background loads
        Iterator<Map.Entry<Long, Future<Region>>> it = pending.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Long, Future<Region>> e = it.next();
            if (e.getValue().isDone()) {
                it.remove();
                try {
                    install(e.getKey(), e.getValue().get());
                    asyncLoads++;
                } catch (Exception ignored) {
                    // read again synchronously when needed
                }
            }
        }
    }

    public int loadedRegions() {
        return cached.size();
    }

    // ------------------------------------------------------------------ GATES

    /** Open the route gate owned by a zone (its boss is defeated), now and in regions loaded later. */
    public void openZoneGates(int zone) {
        openGate(zone);
    }

    public boolean isGateOpen(int id) {
        return openedGates.contains(id);
    }

    /** Open one gate (route id = its zone, side gates after), now and in regions loaded later. */
    public void openGate(int id) {
        if (!openedGates.add(id)) {
            return;
        }
        for (Region r : cached) {
            boolean changed = false;
            for (int i = 0; i < R * R; i++) {
                if ((r.obstacle[i] & 255) == Tiles.GATE && gateIdOf(r.zone[i] & 255) == id) {
                    r.obstacle[i] = 0;
                    changed = true;
                }
            }
            if (changed) {
                computeSolid(r);
            }
        }
    }

    public void shutdown() {
        loader.shutdownNow();
    }
}
