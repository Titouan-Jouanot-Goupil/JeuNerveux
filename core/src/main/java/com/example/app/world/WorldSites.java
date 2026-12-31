package com.example.app.world;

import java.io.IOException;
import java.nio.file.Files;
import java.util.*;
import java.util.function.IntPredicate;

import static com.example.app.world.WorldPicture.LAND;

/**
 * What stands on a {@link WorldLand}: the start, the bosses, the gates with their guards, the islands, the merchants' roosts,
 * the mini bosses' lairs, the elites' spots, and the waypoints of the road.
 */
final class WorldSites {

    private final WorldPicture pic;
    private final WorldLand land;
    private final WorldInfo info;
    private final List<String> report;
    private final int cols, rows, zones;

    WorldSites(WorldPicture pic, WorldLand land, WorldInfo info, List<String> report) {
        this.pic = pic;
        this.land = land;
        this.info = info;
        this.report = report;
        cols = land.cols;
        rows = land.rows;
        zones = pic.zones;
    }

    // ================================================================== START AND BOSSES

    void placeStartAndBosses() {
        info.setZones(zones);
        nameZones();
        int[] start;
        if (pic.startDot != null) {
            start = land.nearestWalkable(pic.startDot[0] * pic.scale, pic.startDot[1] * pic.scale, 0, true);
        } else {
            int t = roadTileBeforeGate(0, 400);
            start = t >= 0 ? new int[]{t % cols, t / cols} : land.nearestWalkable(cols / 2.0, rows / 2.0, 0, false);
        }
        info.startCol = start[0];
        info.startRow = start[1];
        land.clearCircle(start[0], start[1], 6);
        for (int z = 0; z < zones; z++) {
            placeBoss(z);
        }
    }

    private void nameZones() {
        for (int z = 0; z < zones; z++) {
            int b = pic.zoneBiome[z], same = 0;
            info.biomes[z] = WorldBuilder.BIOMES[b];
            for (int k = 0; k < z; k++) {
                if (pic.zoneBiome[k] == b) {
                    same++;
                }
            }
            info.names[z] = WorldBuilder.BIOME_NAMES[b] + (same > 0 ? " " + "II III IV V VI".split(" ")[Math.min(4, same - 1)] : "");
        }
    }

    /** By its dot when the picture has one, else on the road before the exit gate (final zone: far end). */
    private void placeBoss(int z) {
        double[] dot = pic.farthestBossDot(z);
        int[] pos;
        if (dot != null) {
            pos = land.nearestWalkable(dot[0] * pic.scale, dot[1] * pic.scale, z, false);
        } else if (z < zones - 1) {
            int t = roadTileBeforeGate(z, 18);
            pos = t >= 0 ? new int[]{t % cols, t / cols} : null;
        } else {
            pos = farthestFromEntry(z);
        }
        if (pos == null) {
            report.add("WARNING: no place for the boss of zone " + (z + 1));
            return;
        }
        info.boss[z] = pos;
        land.clearCircle(pos[0], pos[1], z == zones - 1 ? 14 : 9);
        report.add("Boss " + (z + 1) + (dot != null ? " (dot)" : " (auto)") + " at " + pos[0] + "," + pos[1]);
    }

    /** A gate tile of the route gate owned by a zone (side gates excluded). */
    private boolean isRouteGate(int i, int zone) {
        return land.isGate(i) && land.zone(i) == zone && land.tgate[i] < zones - 1;
    }

    /** The walkable tiles of a zone, by their walking distance from a gate. */
    private Flood fromGate(int gateOf, int zone) {
        return land.flood().sources(i -> isRouteGate(i, gateOf)).spread(i -> land.walkable(i) && land.zone(i) == zone);
    }

    /** Road tiles of a zone at a given walking distance from the gates of its owner zone. */
    private int roadTileBeforeGate(int zone, int wanted) {
        Flood f = fromGate(zone, zone);
        int tile = f.first(i -> land.zone(i) == zone && land.road[i] && f.dist[i] >= wanted);
        return tile >= 0 ? tile : f.farthest();
    }

    private int[] farthestFromEntry(int z) {
        int far = fromGate(z - 1, z).farthest();
        // step back a bit from the very end so the arena fits
        return far < 0 ? null : land.nearestWalkable(far % cols, far / cols, z, false);
    }

    // ================================================================== GATES AND ISLANDS

    /**
     * Gate list of the world: centers, the mini boss spot of each side gate (in its lower zone, about 12 tiles in),
     * and the zone byte of every gate tile set to {@link WorldInfo#GATE_BASE} + gate id. Islets big enough for a
     * fight are listed as islands.
     */
    void finishGates() {
        int total = zones - 1 + pic.sidePairs.size();
        int[][] centers = gateCenters(total);
        info.gates.clear();
        for (int id = 0; id < total; id++) {
            if (centers[id] != null) {
                addGate(id, centers[id]);
            }
        }
        for (int i = 0; i < land.tgate.length; i++) {
            if (land.isGate(i) && land.tgate[i] >= 0 && land.tgate[i] < total) {
                land.tzone[i] = (byte) (WorldInfo.GATE_BASE + land.tgate[i]);
            }
        }
        listIslands();
    }

    /** The middle of each gate's tiles, null for one without any; a gate tile with no id takes its zone's gate. */
    private int[][] gateCenters(int total) {
        long[] sx = new long[total], sy = new long[total], cnt = new long[total];
        for (int i = 0; i < land.tgate.length; i++) {
            if (!land.isGate(i)) {
                continue;
            }
            if (land.tgate[i] < 0) {
                int z = land.zone(i);
                if (z >= zones || zones < 2) {
                    continue;
                }
                land.tgate[i] = Math.max(0, Math.min(zones - 2, z));
            }
            int id = land.tgate[i];
            if (id < total) {
                sx[id] += i % cols;
                sy[id] += i / cols;
                cnt[id]++;
            }
        }
        int[][] centers = new int[total][];
        for (int id = 0; id < total; id++) {
            centers[id] = cnt[id] == 0 ? null : new int[]{(int) (sx[id] / cnt[id]), (int) (sy[id] / cnt[id])};
        }
        return centers;
    }

    private void addGate(int id, int[] center) {
        boolean route = id < zones - 1;
        int[] joins = route ? new int[]{id, id + 1} : pic.sidePairs.get(id - (zones - 1));
        WorldInfo.Gate g = new WorldInfo.Gate(id, joins[0], joins[1], route);
        g.center = center;
        if (route) {
            info.gate[id] = center;
        } else {
            g.guard = guardSpot(id, joins[0]);
            if (g.guard != null) {
                land.clearCircle(g.guard[0], g.guard[1], 5);
            }
            report.add(String.format("Side gate %d: zones %d-%d at %d,%d, mini boss at %s", id, joins[0] + 1, joins[1] + 1,
                    center[0], center[1],
                    g.guard == null ? "none" : g.guard[0] + "," + g.guard[1]));
        }
        info.gates.add(g);
    }

    /** A mini boss of a gate has at most this share of rock around it, this far (tiles): its altar would stand in the wall. */
    private static final double ROCK_AROUND = 0.15;
    private static final int ROOM_AROUND = 7, GUARD_AWAY = 12;

    /** The share of the ground around a tile that nobody can walk on, trees and stones left out: those are cleared. */
    private double rockAround(int spot) {
        int all = 0, rock = 0;
        for (int r = -ROOM_AROUND; r <= ROOM_AROUND; r++) {
            for (int c = -ROOM_AROUND; c <= ROOM_AROUND; c++) {
                int col = spot % cols + c, row = spot / cols + r;
                if (c * c + r * r <= ROOM_AROUND * ROOM_AROUND) {
                    all++;
                    rock += col < 0 || row < 0 || col >= cols || row >= rows || land.tcls[land.idx(col, row)] != LAND ? 1 : 0;
                }
            }
        }
        return (double) rock / all;
    }

    /** The mini bosses of the gates whose altar would stand in the rock go a little farther from it. The last of all: no other place is found from here. */
    void giveMiniBossesRoom() {
        for (WorldInfo.Gate g : info.gates) {
            if (g.guard == null || rockAround(land.idx(g.guard[0], g.guard[1])) <= ROCK_AROUND) {
                continue;
            }
            Flood f = walkedFrom(g.id, g.a);
            int spot = f.first(i -> f.dist[i] >= GUARD_AWAY && land.walkableClosed(i) && rockAround(i) <= ROCK_AROUND);
            if (spot >= 0) {
                g.guard = new int[]{spot % cols, spot / cols};
                land.clearCircle(g.guard[0], g.guard[1], 5);
                report.add("The mini boss of side gate " + g.id + " stands at " + g.guard[0] + "," + g.guard[1] + ", out of the rock");
            }
        }
    }

    /** Zone a, walked from the tiles of a gate. */
    private Flood walkedFrom(int id, int a) {
        return land.flood().sources(i -> land.tgate[i] == id && land.isGate(i))
                .spread(i -> land.walkable(i) && land.zone(i) == a && land.tgate[i] < 0);
    }

    /** A walkable tile of zone a about 12 tiles (walking) from the gate tiles of a gate. */
    private int[] guardSpot(int id, int a) {
        Flood f = walkedFrom(id, a);
        int spot = f.first(i -> f.dist[i] >= GUARD_AWAY && land.walkableClosed(i));
        if (spot < 0) {
            spot = f.last();
        }
        return spot < 0 ? null : new int[]{spot % cols, spot / cols};
    }

    private void listIslands() {
        int nc = pic.isletBiome.length;
        double[] cx = new double[nc], cy = new double[nc];
        int[] size = new int[nc];
        for (int i = 0; i < pic.pcomp.length; i++) {
            int c = pic.pcomp[i];
            if (c >= 0 && pic.isletBiome[c] >= 0) {
                cx[c] += i % pic.pw;
                cy[c] += i / pic.pw;
                size[c]++;
            }
        }
        info.islands.clear();
        for (int c = 0; c < nc; c++) {
            int radius = (int) Math.round(Math.sqrt(size[c] / Math.PI) * pic.scale);
            if (radius < 10) {
                continue;
            }
            land.clearIslet((int) Math.round(cx[c] / size[c] * pic.scale), (int) Math.round(cy[c] / size[c] * pic.scale), radius);
            int[] at = land.nearestWalkable(cx[c] / size[c] * pic.scale, cy[c] / size[c] * pic.scale, -1, false);
            info.islands.add(new int[]{at[0], at[1], radius});
        }
        report.add(info.islands.size() + " islands big enough for a fight");
    }

    // ================================================================== ROOSTS, LAIRS, ELITE SPOTS

    /** Roosts per zone, how far (tiles) from the road, gates, bosses and the start, and from each other. */
    static final int ROOSTS = 3, ROOST_AWAY = 25, ROOST_APART = 40;

    /**
     * Hidden roosts of the merchant flocks: 3 walkable clearings per zone, far from the road, the gates, the bosses
     * and the start (25 tiles or more when the zone has room), cleared to a radius of 4.
     */
    void placeRoosts() {
        int[] dist = awayField(List.of());
        info.roosts = new int[zones][][];
        Random pick = new Random(sourceHashSeed(info.layoutHash));
        for (int z = 0; z < zones; z++) {
            List<int[]> chosen = pickClearings(z, ROOSTS, ROOST_AWAY, ROOST_APART, dist, pick, i -> true);
            info.roosts[z] = chosen.toArray(new int[0][]);
            for (int[] s : chosen) {
                land.clearCircle(s[0], s[1], 4);
                report.add(String.format("Roost zone %d: %d,%d (%d tiles from the road)", z + 1, s[0], s[1], dist[land.idx(s[0], s[1])]));
            }
        }
    }

    /** Mini bosses per zone (all but the last zone), how far a lair stands from the road and everything above, and apart. */
    static final int LAIR_MINIS = 2, LAIR_AWAY = 15, LAIR_APART = 30, LAIR_CLEAR = 6;

    /**
     * Mini boss lairs: a zone with fewer side gates than {@link #LAIR_MINIS} gets a clearing per missing mini boss, 15 tiles or
     * more from the road, the gates, the bosses, the start, the gate guards and the roosts when the zone has room, cleared to a
     * radius of 6 for the fight.
     */
    void placeLairs() {
        List<int[]> roosts = new ArrayList<>();
        for (int[][] zr : info.roosts) {
            roosts.addAll(Arrays.asList(zr));
        }
        int[] dist = awayField(roosts);
        Random pick = new Random(sourceHashSeed(info.layoutHash) * 13 + 5);
        for (int z = 0; z < zones - 1; z++) {
            int missing = LAIR_MINIS - info.sideGatesOf(z);
            if (missing <= 0) {
                continue;
            }
            for (int[] s : pickClearings(z, missing, LAIR_AWAY, LAIR_APART, dist, pick, i -> true)) {
                info.addLair(z, s[0], s[1]);
                land.clearCircle(s[0], s[1], LAIR_CLEAR);
                report.add(String.format("Lair zone %d: %d,%d (%d tiles from the road)", z + 1, s[0], s[1], dist[land.idx(s[0], s[1])]));
            }
        }
    }

    /**
     * Elite spots per zone (one per elite species), how far one stands from the road and everything above (lairs included), how
     * far apart, the radius cleared for the fight, and the share of the way from the zone's entrance to its boss before the
     * first one (random elites: {@code AdventureMode.ELITE_MIN_PROGRESS}).
     */
    static final int ELITE_SPOTS = 3, ELITE_AWAY = 40, ELITE_APART = 25, ELITE_CLEAR = 5;
    static final double ELITE_FROM = 0.25;
    /**
     * An elite spot stands at most this many tiles from the road when the zone has room: 40-60 tiles in a straight line, out of
     * sight from the road.
     */
    static final int ELITE_NEAR = 60;
    /** ... and at most this many tiles to walk from the road when the zone has room (no detour round a lake). */
    static final int ELITE_WALK = 90;

    /**
     * Elite spots: in every zone, {@link #ELITE_SPOTS} clearings off the road where an elite always stands, spread along the
     * zone past its first quarter (spot k in the k-th third of the way from the entrance to the boss, measured by walking
     * distance), so the weakest elite stands nearest the entrance.
     */
    void placeEliteSpots() {
        List<int[]> more = new ArrayList<>();
        for (int[][] zr : info.roosts) {
            more.addAll(Arrays.asList(zr));
        }
        for (WorldInfo.Gate l : info.lairs) {
            more.add(l.guard);
        }
        int[] dist = straightAway(awayField(more));
        Random pick = new Random(sourceHashSeed(info.layoutHash) * 17 + 11);
        info.eliteSpots = new int[zones][][];
        for (int z = 0; z < zones; z++) {
            int[] in = z == 0 ? new int[]{info.startCol, info.startRow} : info.gate[z - 1], out = info.boss[z];
            List<int[]> spots = new ArrayList<>();
            if (in != null && out != null) {
                int[] dIn = zoneDistance(z, in), dOut = zoneDistance(z, out), walk = roadWalk(z);
                for (int k = 0; k < ELITE_SPOTS; k++) {
                    double lo = ELITE_FROM + (1 - ELITE_FROM) * k / ELITE_SPOTS, hi = ELITE_FROM + (1 - ELITE_FROM) * (k + 1) / ELITE_SPOTS;
                    // Its third of the way, 40-60 tiles from the road and a short walk, else its third, else anywhere past
                    // the first quarter
                    List<int[]> c = pickClearings(z, 1, ELITE_AWAY, 0, dist, pick,
                            i -> dist[i] <= ELITE_NEAR && walk[i] >= 0 && walk[i] <= ELITE_WALK && inShare(i, dIn, dOut, lo, hi)
                                    && apart(i, spots, ELITE_APART));
                    if (c.isEmpty()) {
                        c = pickClearings(z, 1, ELITE_AWAY, 0, dist, pick, i -> inShare(i, dIn, dOut, lo, hi)
                                && apart(i, spots, ELITE_APART));
                    }
                    if (c.isEmpty()) {
                        c = pickClearings(z, 1, ELITE_AWAY, 0, dist, pick, i -> inShare(i, dIn, dOut, ELITE_FROM, 1)
                                && apart(i, spots, ELITE_APART / 2));
                    }
                    if (!c.isEmpty()) {
                        int[] s = c.get(0);
                        spots.add(s);
                        land.clearCircle(s[0], s[1], ELITE_CLEAR);
                        report.add(String.format("Elite spot zone %d #%d: %d,%d (%d tiles from the road, %d to walk, %.0f%% of the way)", z + 1, k,
                                s[0], s[1], dist[land.idx(s[0], s[1])], walk[land.idx(s[0], s[1])],
                                        100 * share(land.idx(s[0], s[1]), dIn, dOut)));
                    }
                }
            }
            info.eliteSpots[z] = spots.toArray(new int[0][]);
        }
    }

    /**
     * Straight-line distance (tiles, within about 8%) from every tile to the nearest tile where a grid field is 0 (elite spots:
     * the grid field counts a diagonal step as two, so 40 grid steps can be 28 tiles away). Chamfer 3-4 in two passes.
     */
    private int[] straightAway(int[] grid) {
        int n = cols * rows, far = Integer.MAX_VALUE / 2;
        int[] d = new int[n];
        for (int i = 0; i < n; i++) {
            d[i] = grid[i] == 0 ? 0 : far;
        }
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                int i = r * cols + c, v = d[i];
                if (c > 0) {
                    v = Math.min(v, d[i - 1] + 3);
                }
                if (r > 0) {
                    v = Math.min(v, d[i - cols] + 3);
                    if (c > 0) {
                        v = Math.min(v, d[i - cols - 1] + 4);
                    }
                    if (c < cols - 1) {
                        v = Math.min(v, d[i - cols + 1] + 4);
                    }
                }
                d[i] = v;
            }
        }
        for (int r = rows - 1; r >= 0; r--) {
            for (int c = cols - 1; c >= 0; c--) {
                int i = r * cols + c, v = d[i];
                if (c < cols - 1) {
                    v = Math.min(v, d[i + 1] + 3);
                }
                if (r < rows - 1) {
                    v = Math.min(v, d[i + cols] + 3);
                    if (c < cols - 1) {
                        v = Math.min(v, d[i + cols + 1] + 4);
                    }
                    if (c > 0) {
                        v = Math.min(v, d[i + cols - 1] + 4);
                    }
                }
                d[i] = v;
            }
        }
        for (int i = 0; i < n; i++) {
            d[i] = d[i] >= far ? -1 : (d[i] + 1) / 3;
        }
        return d;
    }

    /** Share (0..1) of the way from the zone's entrance to its boss at tile i, -1 where either cannot be walked to. */
    private static double share(int i, int[] dIn, int[] dOut) {
        return dIn[i] < 0 || dOut[i] < 0 ? -1 : dIn[i] / (double) Math.max(1, dIn[i] + dOut[i]);
    }

    private static boolean inShare(int i, int[] dIn, int[] dOut, double lo, double hi) {
        double s = share(i, dIn, dOut);
        return s >= lo && s <= hi;
    }

    private boolean apart(int i, List<int[]> spots, int tiles) {
        for (int[] o : spots) {
            if (Math.hypot(o[0] - i % cols, o[1] - i / cols) < tiles) {
                return false;
            }
        }
        return true;
    }

    /**
     * Clearings of zone z: walkable spots at least {@code away} tiles from everything in the field (less when the zone
     * has no room, down to 6), {@code apart} tiles from each other when possible, among the tiles {@code accept} takes.
     */
    private List<int[]> pickClearings(int z, int count, int away, int apart0, int[] dist, Random pick, IntPredicate accept) {
        int n = cols * rows;
        List<Integer> cand = new ArrayList<>();
        int need = away;
        while (true) {
            cand.clear();
            for (int i = 0; i < n; i++) {
                if (land.zone(i) == z && land.tcls[i] == LAND && dist[i] >= need && roostable(i) && accept.test(i)) {
                    cand.add(i);
                }
            }
            if (cand.size() >= 60 || need <= 8) {
                break;
            }
            need -= 4;
        }
        Collections.shuffle(cand, pick);
        List<int[]> chosen = new ArrayList<>();
        for (int apart = apart0; apart >= 0 && chosen.size() < count; apart -= 10) {
            for (int i : cand) {
                if (chosen.size() >= count) {
                    break;
                }
                int c = i % cols, r = i / cols;
                boolean ok = true;
                for (int[] o : chosen) {
                    if (Math.hypot(o[0] - c, o[1] - r) < Math.max(1, apart)) {
                        ok = false;
                        break;
                    }
                }
                if (ok) {
                    chosen.add(new int[]{c, r});
                }
            }
        }
        return chosen;
    }

    /** A clearing spot: the tile and its 8 neighbours are walkable with no obstacle. */
    private boolean roostable(int i) {
        int c = i % cols, r = i / cols;
        if (c < 2 || r < 2 || c >= cols - 2 || r >= rows - 2) {
            return false;
        }
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                int j = land.idx(c + dx, r + dy);
                if (!land.walkableClosed(j) || land.tcls[j] != LAND || land.zone(j) != land.zone(i)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static long sourceHashSeed(String hash) {
        return hash == null ? 7 : hash.hashCode() * 31L + 7;
    }

    /** Walking distance (tiles) inside zone z from a tile (a gate tile at its edge counts), -1 where it cannot go. */
    private int[] zoneDistance(int z, int[] from) {
        return land.flood().source(tile(from)).spread(i -> land.walkable(i) && (land.zone(i) == z || land.isGate(i))).dist;
    }

    /** Walking distance (tiles) inside zone z from its road (the world report's elite spots), -1 where it cannot go. */
    private int[] roadWalk(int z) {
        return land.flood().sources(i -> land.road[i] && land.zone(i) == z).spread(i -> land.walkable(i) && land.zone(i) == z).dist;
    }

    /** The tile at a column and row, kept inside the world. */
    private int tile(int[] at) {
        return land.idx(Math.max(0, Math.min(cols - 1, at[0])), Math.max(0, Math.min(rows - 1, at[1])));
    }

    /** Grid distance (tiles) of every tile to the road, the gates, the start, the bosses, the gate guards and more. */
    private int[] awayField(List<int[]> more) {
        Flood f = land.flood().sources(i -> land.road[i] || land.isGate(i));
        List<int[]> spots = new ArrayList<>(more);
        spots.add(new int[]{info.startCol, info.startRow});
        spots.addAll(Arrays.asList(info.boss));
        for (WorldInfo.Gate g : info.gates) {
            spots.add(g.guard);
        }
        for (int[] s : spots) {
            if (s != null) {
                f.source(tile(s));
            }
        }
        return f.spread(i -> true).dist;
    }

    // ================================================================== ROAD WAYPOINTS

    /** Path along the road (gates passable) from the start to the final boss, every 8 tiles. */
    void writeRoadWaypoints() throws IOException {
        int[] last = info.boss[zones - 1];
        if (last == null) {
            return;
        }
        int start = land.idx(info.startCol, info.startRow), goal = land.idx(last[0], last[1]);
        // By the road and the gates when they lead there, else over everything walkable
        IntPredicate open = i -> land.walkable(i) && land.tgate[i] < zones - 1;
        Flood f = land.flood().source(start).spread(i -> open.test(i) && (land.road[i] || land.isGate(i)
                || Math.hypot(i % cols - info.startCol, i / cols - info.startRow) < 8
                        || Math.hypot(i % cols - last[0], i / cols - last[1]) < 16));
        if (f.dist[goal] < 0) {
            f = land.flood().source(start).spread(open);
        }
        if (f.dist[goal] < 0) {
            report.add("WARNING: no path from the start to the final boss");
            return;
        }
        int[] path = f.way(goal);
        List<String> lines = new ArrayList<>();
        for (int k = 0; k < path.length; k += 8) {
            lines.add(path[k] % cols + "," + path[k] / cols);
        }
        lines.add(last[0] + "," + last[1]);
        Files.createDirectories(info.dir);
        Files.write(info.dir.resolve("road.txt"), lines);
        report.add(String.format("Road from start to the final boss: %d tiles (%.1f min of running)", path.length,
                path.length / 4.48 / 60));
    }
}
