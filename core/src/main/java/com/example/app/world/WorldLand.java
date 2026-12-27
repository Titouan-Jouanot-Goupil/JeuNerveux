package com.example.app.world;

import com.example.app.tile.TileRegistry;
import com.example.app.tile.Tiles;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import static com.example.app.tile.Tiles.*;
import static com.example.app.world.WorldBuilder.MAX_ZONES;
import static com.example.app.world.WorldPicture.LAND;
import static com.example.app.world.WorldPicture.SEA;

/**
 * The land of a world, tile by tile, made from its {@link WorldPicture}: roads drawn along their centerline, every zone
 * dressed in its biome, and every way between zones closed but the gates. {@link WorldSites} then places things on it.
 */
final class WorldLand {

    // Classes of a tile, those of the picture (Tiles has a WALL, a GATE and a ROAD of its own)
    private static final byte CLS_WALL = WorldPicture.WALL, CLS_GATE = WorldPicture.GATE;

    /** Dressing of a biome (tile ids, thresholds of the noise, probabilities). */
    private record Biome(int ground, int alt, double altThr, int obst1, double thr1, int obst2, double thr2,
                         int decor1, double p1, int decor2, double p2, int wall, int lake, int shore, int pool, double poolThr) {
    }

    private static final Biome[] STYLE = {
            new Biome(GRASS, EARTH, 0.80, TREE, 0.66, BOULDER, 0.95, FLOWERS, 0.06, PEBBLES, 0.005, TREE, WATER, SAND, 0, 2),
            new Biome(FOREST_GRASS, GRASS, 0.78, PINE, 0.55, TREE, 0.63, FLOWERS, 0.02, PEBBLES, 0.01, PINE, WATER, 0, 0, 2),
            new Biome(SWAMP_MUD, FOREST_GRASS, 0.74, DEAD_TREE, 0.64, TREE, 0.80, REEDS, 0.10, FLOWERS, 0.01, DEAD_TREE, BOG, 0, BOG, 0.70),
            new Biome(DUNE_SAND, SAND, 0.65, BOULDER, 0.76, CACTUS, 0.97, PEBBLES, 0.02, BONES, 0.008, MESA, WATER, SAND, 0, 2),
            new Biome(RED_ROCK, DUNE_SAND, 0.72, MESA, 0.62, BOULDER, 0.80, PEBBLES, 0.04, BONES, 0.004, MESA, WATER, 0, 0, 2),
            new Biome(ROCK_FLOOR, SNOW, 0.76, BOULDER, 0.60, Tiles.WALL, 0.72, PEBBLES, 0.03, 0, 0, Tiles.WALL, WATER, 0, 0, 2),
            new Biome(SNOW, ICE_FLOOR, 0.68, SNOW_PINE, 0.60, ICE_ROCK, 0.72, PEBBLES, 0.01, 0, 0, ICE_ROCK, ICE_FLOOR, 0, 0, 2),
            new Biome(MOSS, ROCK_FLOOR, 0.72, MUSHROOM, 0.62, CRYSTAL, 0.72, GLOW_SHROOM, 0.06, PEBBLES, 0.01, CRYSTAL, WATER, 0, 0, 2),
            new Biome(ASH, SCORCHED, 0.66, OBSIDIAN, 0.66, BASALT, 0.80, PEBBLES, 0.03, BONES, 0.01, BASALT, LAVA, 0, LAVA, 0.78),
            new Biome(SCORCHED, ASH, 0.60, BASALT, 0.64, OBSIDIAN, 0.78, BONES, 0.04, PEBBLES, 0.02, BASALT, LAVA, 0, LAVA, 0.74),
    };

    private final WorldPicture pic;
    private final WorldBuilder.Progress progress;
    private final List<String> report;
    private final long seed = 20261202L;
    private final Random rnd = new Random(seed);
    final int cols, rows;
    byte[] tcls, tzone, tbiome, ground, decor, obstacle;
    int[] tgate;                    // per tile: gate id, -1 none
    boolean[] road;
    /** Tiles whose tree or rock comes from the biome (its noise in dressLand, or a filled pocket): the only ones thinForest may cut. */
    private boolean[] grown;

    WorldLand(WorldPicture pic, WorldBuilder.Progress progress, List<String> report) {
        this.pic = pic;
        this.progress = progress;
        this.report = report;
        cols = pic.cols;
        rows = pic.rows;
        progress.step("Drawing the land", 0.30);
        sampleMap();
        progress.step("Building the roads", 0.45);
        drawRoads();
        progress.step("Growing forests and rocks", 0.55);
        dress();
    }

    int idx(int c, int r) {
        return c + r * cols;
    }

    Flood flood() {
        return new Flood(cols, rows);
    }

    int zone(int i) {
        return tzone[i] & 255;
    }

    boolean isGate(int i) {
        return (obstacle[i] & 255) == Tiles.GATE;
    }

    /** Not on the edge of the world. */
    boolean inside(int i) {
        int c = i % cols, r = i / cols;
        return c > 0 && r > 0 && c < cols - 1 && r < rows - 1;
    }

    double hash(int x, int y, int salt) {
        long h = seed * 0x9E3779B97F4A7C15L + x * 0x632BE59BD9B4E019L + y * 0x85157AF5L + salt * 0x27D4EB2FL;
        h ^= (h >>> 31);
        h *= 0xBF58476D1CE4E5B9L;
        h ^= (h >>> 29);
        return (h & 0xFFFFFF) / (double) 0xFFFFFF;
    }

    private double noise(double x, double y, int salt) {
        int x0 = (int) Math.floor(x), y0 = (int) Math.floor(y);
        double fx = x - x0, fy = y - y0;
        fx = fx * fx * (3 - 2 * fx);
        fy = fy * fy * (3 - 2 * fy);
        double a = hash(x0, y0, salt), b = hash(x0 + 1, y0, salt);
        double c = hash(x0, y0 + 1, salt), d = hash(x0 + 1, y0 + 1, salt);
        return (a + (b - a) * fx) * (1 - fy) + (c + (d - c) * fx) * fy;
    }

    double fractal(int c, int r, double s, int salt) {
        return noise(c * s, r * s, salt) * 0.65 + noise(c * s * 2.3, r * s * 2.3, salt + 50) * 0.35;
    }

    private void sampleMap() {
        int n = cols * rows;
        tcls = new byte[n];
        tzone = new byte[n];
        tbiome = new byte[n];
        ground = new byte[n];
        decor = new byte[n];
        obstacle = new byte[n];
        tgate = new int[n];
        Arrays.fill(tgate, -1);
        road = new boolean[n];
        grown = new boolean[n];
        double warp = 0.45;
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                double px = (c + 0.5) / pic.scale + (noise(c * 0.05, r * 0.05, 91) - 0.5) * 2 * warp;
                double py = (r + 0.5) / pic.scale + (noise(c * 0.05, r * 0.05, 92) - 0.5) * 2 * warp;
                int x = Math.max(0, Math.min(pic.pw - 1, (int) px)), y = Math.max(0, Math.min(pic.ph - 1, (int) py));
                int pi = pic.pidx(x, y);
                int i = idx(c, r);
                byte cls = pic.pcls[pi];
                if (cls == WorldPicture.ROAD) {
                    cls = LAND;   // roads are re-drawn from the centerline
                }
                int z = pic.zoneOfPixel(pi);
                if (cls == CLS_GATE && pic.pgate[pi] >= 0) {
                    z = pic.gateOwner[pic.pgate[pi]];
                    tgate[i] = pic.gateId[pic.pgate[pi]];
                }
                if (cls == SEA && pic.pocean[pi]) {
                    z = -1;
                }
                int islet = pic.pcomp[pi] >= 0 ? pic.isletBiome[pic.pcomp[pi]] : -1;
                if (islet >= 0) {
                    z = -1;
                }
                tcls[i] = cls;
                tzone[i] = (byte) (z < 0 ? 255 : z);
                tbiome[i] = (byte) (islet >= 0 ? islet : z < 0 ? 0 : pic.zoneBiome[z]);
            }
        }
    }

    private void drawRoads() {
        for (int y = 1; y < pic.ph - 1; y++) {
            for (int x = 1; x < pic.pw - 1; x++) {
                int i = pic.pidx(x, y);
                if (!pic.pskel[i]) {
                    continue;
                }
                // link to the next skeleton neighbours (each pair once)
                int[][] dirs = {{1, 0}, {0, 1}, {1, 1}, {-1, 1}};
                boolean any = false;
                for (int[] d : dirs) {
                    if (pic.pskel[pic.pidx(x + d[0], y + d[1])]) {
                        roadLine((x + 0.5) * pic.scale, (y + 0.5) * pic.scale, (x + d[0] + 0.5) * pic.scale,
                                (y + d[1] + 0.5) * pic.scale, i);
                        any = true;
                    }
                }
                if (!any) {
                    roadLine((x + 0.5) * pic.scale, (y + 0.5) * pic.scale, (x + 0.5) * pic.scale, (y + 0.5) * pic.scale, i);
                }
            }
        }
    }

    private void roadLine(double x0, double y0, double x1, double y1, int pixel) {
        double len = Math.hypot(x1 - x0, y1 - y0);
        int steps = Math.max(1, (int) Math.ceil(len));
        for (int s = 0; s <= steps; s++) {
            double t = s / (double) steps;
            int cx = (int) (x0 + (x1 - x0) * t), cy = (int) (y0 + (y1 - y0) * t);
            for (int dy = -1; dy <= 1; dy++) {
                for (int dx = -1; dx <= 1; dx++) {
                    int c = cx + dx, r = cy + dy;
                    if (c <= 0 || r <= 0 || c >= cols - 1 || r >= rows - 1) {
                        continue;
                    }
                    int i = idx(c, r);
                    if (tcls[i] == CLS_WALL) {
                        // The road crosses a wall: a gate if the picture had one here
                        int gate = pic.gateNear(pixel);
                        if (gate >= 0) {
                            tcls[i] = CLS_GATE;
                            tzone[i] = (byte) pic.gateOwner[gate];
                            tgate[i] = pic.gateId[gate];
                        } else {
                            continue;
                        }
                    }
                    if (tcls[i] == SEA) {
                        tcls[i] = LAND;   // causeway across a lake
                        int z = tzone[i] == (byte) 255 ? pic.zoneOfPixel(pixel) : tzone[i] & 255;
                        if (z >= 0) {
                            tzone[i] = (byte) z;
                            tbiome[i] = (byte) pic.zoneBiome[z];
                        }
                    }
                    road[i] = true;
                }
            }
        }
    }

    private void dress() {
        Flood byRoad = flood().sources(i -> road[i] || tcls[i] == CLS_GATE).spread(2, i -> true);   // its sides are kept clear
        for (int i = 0; i < tcls.length; i++) {
            if (i % (64 * cols) == 0) {
                progress.step("Growing forests and rocks", 0.55 + 0.15 * (i / cols) / rows);
            }
            dressTile(i, byRoad.dist[i] >= 0);
        }
        // Shores (sand around water in biomes that have one)
        for (int i = 0; i < tcls.length; i++) {
            Biome b = STYLE[tbiome[i]];
            if (tcls[i] == LAND && !road[i] && b.shore() != 0 && inside(i)
                    && (tcls[i - 1] == SEA || tcls[i + 1] == SEA || tcls[i - cols] == SEA || tcls[i + cols] == SEA)) {
                ground[i] = (byte) b.shore();
                obstacle[i] = 0;
                decor[i] = 0;
            }
        }
    }

    private void dressTile(int i, boolean nearRoad) {
        Biome b = STYLE[tbiome[i]];
        boolean wild = tzone[i] == (byte) 255;
        if (tcls[i] == SEA) {
            ground[i] = (byte) (wild ? WATER : b.lake());
        } else if (tcls[i] == CLS_WALL) {
            ground[i] = (byte) b.ground();
            obstacle[i] = (byte) b.wall();
            tzone[i] = (byte) 255;
        } else if (tcls[i] == CLS_GATE) {
            ground[i] = (byte) Tiles.ROAD;
            obstacle[i] = (byte) Tiles.GATE;
        } else if (road[i]) {
            ground[i] = (byte) Tiles.ROAD;
        } else {
            dressLand(i % cols, i / cols, i, b, wild || nearRoad);
            if (wild) {
                // Islets: open ground of their biome (the party lands there with Wind Feathers, the phoenix perches)
                fewTrees(i, b);
            }
        }
    }

    private void fewTrees(int i, Biome b) {
        if (rnd.nextDouble() < 0.025 && b.obst1() != 0) {
            obstacle[i] = (byte) b.obst1();
        }
    }

    private void dressLand(int c, int r, int i, Biome b, boolean nearRoad) {
        double n1 = fractal(c, r, 0.11, tbiome[i]);
        double n2 = fractal(c, r, 0.07, tbiome[i] + 10);
        double roll = rnd.nextDouble();
        ground[i] = (byte) (n2 > b.altThr() ? b.alt() : b.ground());
        if (nearRoad) {
            if (roll < b.p1() * 0.5 && b.decor1() != 0) {
                decor[i] = (byte) b.decor1();
            }
            return;
        }
        if (b.pool() != 0 && n2 > b.poolThr()) {
            ground[i] = (byte) b.pool();
            return;
        }
        if (n1 > b.thr2() && b.obst2() != 0) {
            obstacle[i] = (byte) b.obst2();
            grown[i] = true;
        } else if (n1 > b.thr1()) {
            obstacle[i] = (byte) b.obst1();
            grown[i] = true;
        } else if (b.obst2() == CACTUS && roll < 0.02) {
            obstacle[i] = (byte) CACTUS;
        } else if (roll < b.p1()) {
            decor[i] = (byte) b.decor1();
        } else if (roll < b.p1() + b.p2() && b.decor2() != 0) {
            decor[i] = (byte) b.decor2();
        }
    }

    boolean walkable(int i) {
        return !TileRegistry.isSolid(ground[i] & 255) && !TileRegistry.isSolid(decor[i] & 255)
                && (obstacle[i] == 0 || isGate(i));
    }

    boolean walkableClosed(int i) {
        return !TileRegistry.isSolid(ground[i] & 255) && !TileRegistry.isSolid(decor[i] & 255) && obstacle[i] == 0;
    }

    /** The biome's own ground: no shore, no floor laid for a lair. */
    boolean plain(int i) {
        Biome b = STYLE[tbiome[i]];
        return (ground[i] & 255) == b.ground() || (ground[i] & 255) == b.alt();
    }

    int[] nearestWalkable(double c0, double r0, int zone, boolean preferRoad) {
        int cx = (int) c0, cy = (int) r0;
        int best = -1;
        for (int rad = 0; rad < 80 && best < 0; rad++) {
            for (int dy = -rad; dy <= rad && best < 0; dy++) {
                for (int dx = -rad; dx <= rad; dx++) {
                    if (Math.max(Math.abs(dx), Math.abs(dy)) != rad) {
                        continue;
                    }
                    int c = cx + dx, r = cy + dy;
                    if (c <= 0 || r <= 0 || c >= cols - 1 || r >= rows - 1) {
                        continue;
                    }
                    int i = idx(c, r);
                    if (walkableClosed(i) && (zone < 0 || zone(i) == zone) && (!preferRoad || road[i] || rad > 25)) {
                        best = i;
                        break;
                    }
                }
            }
        }
        return best < 0 ? new int[]{cx, cy} : new int[]{best % cols, best / cols};
    }

    void clearCircle(int cc, int cr, int radius) {
        for (int r = cr - radius; r <= cr + radius; r++) {
            for (int c = cc - radius; c <= cc + radius; c++) {
                if (c <= 0 || r <= 0 || c >= cols - 1 || r >= rows - 1 || (c - cc) * (c - cc) + (r - cr) * (r - cr) > radius * radius) {
                    continue;
                }
                int i = idx(c, r);
                if (tzone[i] != (byte) 255) {
                    clear(i);
                }
            }
        }
    }

    /** Nothing stands on that tile any more, and one walks on it. */
    void clear(int i) {
        if (tcls[i] != CLS_WALL && tcls[i] != CLS_GATE) {
            obstacle[i] = 0;
            if (TileRegistry.isSolid(ground[i] & 255)) {
                ground[i] = (byte) STYLE[tbiome[i]].ground();
            }
        }
    }

    /** What grows or stands along the zone's borders stands on that tile too; not on a road, and where one cannot walk already nothing changes. */
    void wallOff(int i) {
        if (!road[i] && walkableClosed(i)) {
            obstacle[i] = (byte) STYLE[tbiome[i]].wall();
            decor[i] = 0;
        }
        grown[i] = false;
    }

    /** Old bones lie on that tile, open ground. */
    void leaveBones(int i) {
        if (walkableClosed(i) && !road[i]) {
            decor[i] = BONES;
        }
    }

    /** Walking distance of every tile from one, -1 where it cannot go. */
    private int[] reach(int start, boolean gatesOpen) {
        return flood().source(start).spread(i -> gatesOpen ? walkable(i) : walkableClosed(i)).dist;
    }

    void ensureConnected(WorldInfo info) {
        int start = idx(info.startCol, info.startRow);
        sealLeaks(start);
        for (int z = 1; z < pic.zones; z++) {
            int[] dist = reach(start, true);
            boolean reached = false;
            for (int i = 0; i < dist.length; i++) {
                if (dist[i] >= 0 && zone(i) == z && obstacle[i] == 0) {
                    reached = true;
                    break;
                }
            }
            if (!reached) {
                carvePassage(dist, z);
            }
        }
        // Leak check: with every gate closed, only the first zone may be reached
        int[] closed = reach(start, false);
        int[] leakAt = new int[pic.zones];
        Arrays.fill(leakAt, -1);
        for (int i = 0; i < closed.length; i++) {
            int z = tzone[i] & 255;
            if (closed[i] >= 0 && z != 255 && z > 0 && z < pic.zones && (leakAt[z] < 0 || closed[i] < closed[leakAt[z]])) {
                leakAt[z] = i;
            }
        }
        for (int z = 1; z < pic.zones; z++) {
            if (leakAt[z] >= 0) {
                report.add("WARNING: zone " + (z + 1) + " can be reached without its gate (hole in a wall near tile "
                        + (leakAt[z] % cols) + "," + (leakAt[z] / cols) + ")");
            }
        }
        // Unreachable pockets become obstacles (nothing spawns there)
        int[] dist = reach(start, true);
        int filled = 0;
        for (int i = 0; i < dist.length; i++) {
            if (dist[i] < 0 && walkable(i) && tcls[i] != SEA && tzone[i] != (byte) 255) {
                obstacle[i] = (byte) STYLE[tbiome[i]].obst1();
                grown[i] = true;
                filled++;
            }
        }
        report.add("Filled " + filled + " unreachable tiles");
    }

    /** Close every spot where two zones touch without a wall (holes): then the gates are the only ways, whichever zone one comes from. */
    private void sealLeaks(int start) {
        int sealed = 0;
        for (int z = 0; z < pic.zones; z++) {
            int from = z == 0 ? start : roadOf(z);
            for (int iter = 0; iter < 4 && from >= 0; iter++) {
                int[] closed = reach(from, false);
                // Past the first zone, a scrap of another zone on this side of the wall is no way into it
                List<Integer> spots = z == 0 || leadsOut(closed, z) ? openBorders(closed) : List.of();
                spots.forEach(this::wallAround);
                sealed += spots.size();
                if (spots.isEmpty()) {
                    break;
                }
            }
        }
        if (sealed > 0) {
            report.add("Sealed " + sealed + " spots where two zones touched without a wall");
        }
    }

    /** An open tile of a zone's road, -1 for a zone without a road. */
    private int roadOf(int z) {
        for (int i = 0; i < road.length; i++) {
            if (road[i] && zone(i) == z && walkableClosed(i)) {
                return i;
            }
        }
        return -1;
    }

    /** Do these ways, with every gate shut, reach the road of another zone? */
    private boolean leadsOut(int[] closed, int z) {
        for (int i = 0; i < closed.length; i++) {
            if (closed[i] >= 0 && road[i] && zone(i) != z && zone(i) != 255) {
                return true;
            }
        }
        return false;
    }

    /** The tiles of these ways that touch an open tile of another zone, with that tile. */
    private List<Integer> openBorders(int[] closed) {
        List<Integer> spots = new ArrayList<>();
        for (int i = 0; i < closed.length; i++) {
            int zi = tzone[i] & 255;
            if (closed[i] < 0 || zi == 255) {
                continue;
            }
            int c = i % cols, r = i / cols;
            int[] nb = {c > 0 ? i - 1 : -1, c < cols - 1 ? i + 1 : -1, r > 0 ? i - cols : -1, r < rows - 1 ? i + cols : -1};
            for (int j : nb) {
                int zj = j >= 0 ? tzone[j] & 255 : 255;
                if (zj != 255 && zj != zi && walkableClosed(j)) {
                    spots.add(i);
                    spots.add(j);
                }
            }
        }
        return spots;
    }

    private void wallAround(int spot) {
        int sc = spot % cols, sr = spot / cols;
        for (int r = Math.max(1, sr - 2); r <= Math.min(rows - 2, sr + 2); r++) {
            for (int c = Math.max(1, sc - 2); c <= Math.min(cols - 2, sc + 2); c++) {
                int k = idx(c, r);
                if (isGate(k) || tcls[k] == SEA) {
                    continue;
                }
                obstacle[k] = (byte) STYLE[tbiome[k]].wall();
                decor[k] = 0;
                road[k] = false;
                tcls[k] = CLS_WALL;
                tzone[k] = (byte) 255;
            }
        }
    }

    /** Shortest passage from the reachable world to zone z, gated by the previous zone's boss. */
    private void carvePassage(int[] reached, int z) {
        Flood f = flood().sources(i -> reached[i] >= 0).spread(this::inside);
        int target = f.first(i -> f.dist[i] > 0 && zone(i) == z && tcls[i] == LAND && walkable(i));
        if (target < 0) {
            report.add("WARNING: zone " + (z + 1) + " cannot be connected");
            return;
        }
        int[] way = f.way(target);
        for (int k = way.length - 1; k > 0; k--) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dx = -1; dx <= 1; dx++) {
                    carve(idx(way[k] % cols + dx, way[k] / cols + dy), z - 1);
                }
            }
        }
        report.add("Carved a gated passage of " + (way.length - 1) + " tiles into zone " + (z + 1));
    }

    /** One tile of a passage: a gate where it goes through a wall, else a road. */
    private void carve(int i, int gate) {
        if (tcls[i] == CLS_WALL || tzone[i] == (byte) 255 && tcls[i] != SEA) {
            tcls[i] = CLS_GATE;
            tzone[i] = (byte) gate;
            tgate[i] = gate;
            ground[i] = (byte) Tiles.ROAD;
            obstacle[i] = (byte) Tiles.GATE;
        } else if (!isGate(i)) {
            obstacle[i] = 0;
            if (TileRegistry.isSolid(ground[i] & 255)) {
                ground[i] = (byte) Tiles.ROAD;
            }
            road[i] = true;
        }
    }

    /**
     * An islet is open ground of its biome: its land and the border the picture drew around it (walls) lose their
     * forests and rocks, but for a few trees (the party lands there with Wind Feathers, the phoenix perches there).
     */
    void clearIslet(int col, int row, int radius) {
        int max = (int) (radius * 1.6) + 3;
        int start = idx(Math.max(1, Math.min(cols - 2, col)), Math.max(1, Math.min(rows - 2, row)));
        if (tcls[start] == SEA || tzone[start] != (byte) 255) {
            return;
        }
        Flood f = flood().source(start).spread(i -> tcls[i] != SEA && tzone[i] == (byte) 255 && inside(i)
                && Math.hypot(i % cols - col, i / cols - row) <= max);
        int cleared = 0;
        for (int k = 0; k < f.reached(); k++) {
            int i = f.cell(k);
            Biome b = STYLE[tbiome[i]];
            if (tcls[i] == CLS_WALL || obstacle[i] != 0) {
                cleared++;
            }
            tcls[i] = LAND;
            obstacle[i] = 0;
            road[i] = false;
            if (TileRegistry.isSolid(ground[i] & 255)) {
                ground[i] = (byte) b.ground();
            }
            fewTrees(i, b);
        }
        report.add("Islet at " + col + "," + row + ": " + cleared + " tiles of forest or rock cleared");
    }

    /** Biome of the forest (zone 2, Thornwood Forest) in {@link #STYLE}. */
    private static final int FOREST = 1;
    /**
     * The forest keeps its pines only where the noise is above 0.61 (0.55 when grown) and its leafy trees above 0.68
     * (0.63), about 25% of its land instead of 42%. Done by {@link #thinForest} after every placement, so roosts, lairs and
     * elite spots stay where they were.
     */
    private static final double FOREST_PINE_THR = 0.61, FOREST_TREE_THR = 0.68;

    /** Thins the forest's grown trees (see {@link #FOREST_PINE_THR}); a tree comes back where clearing it would open a way. */
    void thinForest(WorldInfo info) {
        Biome b = STYLE[FOREST];
        boolean[] cleared = new boolean[obstacle.length];
        int count = 0;
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                int i = idx(c, r);
                int o = obstacle[i] & 255;
                if (!grown[i] || tbiome[i] != FOREST || (o != b.obst1() && o != b.obst2())) {
                    continue;
                }
                double n1 = fractal(c, r, 0.11, tbiome[i]);
                if (n1 <= FOREST_PINE_THR) {
                    obstacle[i] = 0;
                    cleared[i] = true;
                    count++;
                } else if (n1 <= FOREST_TREE_THR && o == b.obst2()) {
                    obstacle[i] = (byte) b.obst1();
                }
            }
        }
        int start = idx(info.startCol, info.startRow), back = 0;
        // With every gate closed only the first zone is reached: a cleared tree must not open a hole into another
        int[] closed = reach(start, false);
        for (int i = 0; i < cleared.length; i++) {
            int z = tzone[i] & 255;
            if (cleared[i] && closed[i] >= 0 && z != 255 && z > 0) {
                obstacle[i] = (byte) b.obst1();
                cleared[i] = false;
                back++;
            }
        }
        // Nothing must spawn where no one can go
        int[] open = reach(start, true);
        for (int i = 0; i < cleared.length; i++) {
            if (cleared[i] && open[i] < 0) {
                obstacle[i] = (byte) b.obst1();
                back++;
            }
        }
        report.add("Forest thinned: " + (count - back) + " trees cut (" + back + " kept to close a way or a pocket)");
    }

    /** Report line: share of each zone's open land (not road, not sea) taken by obstacles (trees, rocks...). */
    void reportCover() {
        int[] land = new int[MAX_ZONES], cover = new int[MAX_ZONES];
        for (int i = 0; i < tzone.length; i++) {
            int z = tzone[i] & 0xFF;
            if (z < MAX_ZONES && tcls[i] == LAND && !road[i]) {
                land[z]++;
                if (obstacle[i] != 0) {
                    cover[z]++;
                }
            }
        }
        StringBuilder sb = new StringBuilder("Obstacle cover of the land:");
        for (int z = 0; z < MAX_ZONES; z++) {
            if (land[z] > 0) {
                sb.append(String.format(" zone %d %.0f%%", z + 1, 100.0 * cover[z] / land[z]));
            }
        }
        report.add(sb.toString());
    }
}
