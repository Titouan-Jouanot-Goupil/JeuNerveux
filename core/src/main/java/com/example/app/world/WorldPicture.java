package com.example.app.world;

import com.example.app.core.Pixels;

import java.io.IOException;
import java.nio.file.Path;
import java.util.*;
import java.util.function.IntPredicate;

import static com.example.app.world.WorldBuilder.BIOMES;
import static com.example.app.world.WorldBuilder.BIOME_RGB;
import static com.example.app.world.WorldBuilder.MAX_TILES;
import static com.example.app.world.WorldBuilder.TARGET_ROAD_TILES;

/**
 * What {@link WorldBuilder} reads in the picture of a world, pixel by pixel: sea, walls, gates, roads and land, the zones
 * (their order, biome and gates), the road's centerline, and how many tiles a pixel makes.
 */
final class WorldPicture {

    // Picture classes
    static final byte SEA = 0, WALL = 1, GATE = 2, ROAD = 3, START = 4, BOSS = 5, LAND = 6;
    private static final int[] SPECIAL_RGB = {0x2F6FD6, 0x000000, 0xFF00FF, 0xFFFFFF, 0xFFFF00, 0xFF0000};
    private static final int SIDE_RGB = 0x00FFFF;

    private final List<String> report;
    int pw, ph;
    byte[] pcls;
    private byte[] pbiome;
    int[] pcomp;                    // land component id, -1 = none
    int[] pgate;                    // gate component id, -1 = none
    private int[] pnear;            // nearest land component (for walls, gates, lakes)
    boolean[] pskel;                // road centerline
    boolean[] pocean;               // sea connected to the picture border
    private int[] zoneOfComp;
    int zones;
    int[] zoneBiome;
    int[] gateOwner;                // per gate component
    private boolean[] pside;        // picture pixel drawn in the side gate color (cyan)
    private boolean[] gateSide;     // per gate component: a side gate
    int[] gateId;                   // per gate component: id of the gate in the world (route = owner zone)
    final List<int[]> sidePairs = new ArrayList<>();   // per side gate id - (zones - 1): {a, b}
    int[] isletBiome;               // per land component: biome of an islet (no zone), -1 otherwise
    final List<double[]> bossDots = new ArrayList<>();
    double[] startDot;
    /** Tiles per pixel, and the size of the world in tiles. */
    double scale;
    int cols, rows;

    WorldPicture(Pixels img, WorldBuilder.Progress progress, List<String> report, Path dir) throws IOException {
        this.report = report;
        progress.step("Reading the map", 0.02);
        classify(img);
        progress.step("Closing the walls", 0.05);
        removeSpecks();
        colorBorders();
        closeWallGaps();
        progress.step("Finding the zones", 0.08);
        findZones();
        progress.step("Tracing the roads", 0.15);
        thinRoads();
        if (Boolean.getBoolean("jn.debugWorld")) {
            drawDebug(dir);
        }
        computeScale();
        progress.step("Shaping the walls", 0.22);
        thinWalls();
    }

    /** Dev pictures next to the world (-Djn.debugWorld=true): classes and centerline, zones with the road drawn in each. */
    private void drawDebug(Path dir) throws IOException {
        Pixels classes = new Pixels(pw, ph), byZone = new Pixels(pw, ph);
        int[] colors = {0x2F6FD6, 0x000000, 0xFF00FF, 0xFFFFFF, 0xFFFF00, 0xFF0000, 0x50A050};
        double[] roadLen = new double[zones], cx = new double[zones], cy = new double[zones];
        int[] area = new int[zones];
        for (int i = 0; i < pw * ph; i++) {
            int x = i % pw, y = i / pw, z = pcomp[i] >= 0 ? zoneOfComp[pcomp[i]] : -1;
            classes.set(x, y, pskel[i] ? 0xFF0000 : colors[pcls[i]]);
            int rgb = pcls[i] == SEA ? 0x2F6FD6 : z < 0 ? 0x000000
                    : BIOME_RGB[(z * 3) % BIOME_RGB.length] ^ (z >= BIOME_RGB.length ? 0x303030 : 0);
            byZone.set(x, y, pskel[i] ? 0xFFFFFF : rgb);
            if (z >= 0) {
                area[z]++;
                cx[z] += x;
                cy[z] += y;
                roadLen[z] += pskel[i] ? 1.1 : 0;     // centerline pixels, diagonal steps included
            }
        }
        Pixels.png().write(classes, dir.resolveSibling("debug_skeleton.png"));
        Pixels.png().write(byZone, dir.resolveSibling("debug_zones.png"));
        for (int z = 0; z < zones; z++) {
            report.add(String.format("  debug zone %d: center %.0f,%.0f, area %d px, road drawn %.0f px",
                    z + 1, cx[z] / Math.max(1, area[z]), cy[z] / Math.max(1, area[z]), area[z], roadLen[z]));
        }
    }

    int pidx(int x, int y) {
        return x + y * pw;
    }

    /** The first pixel around pixel i (at most r away, row by row) that is such, or -1. */
    private int around(int i, int r, IntPredicate such) {
        int x0 = i % pw, y0 = i / pw;
        for (int y = Math.max(0, y0 - r); y <= Math.min(ph - 1, y0 + r); y++) {
            for (int x = Math.max(0, x0 - r); x <= Math.min(pw - 1, x0 + r); x++) {
                if (such.test(pidx(x, y))) {
                    return pidx(x, y);
                }
            }
        }
        return -1;
    }

    /** The nearest pixel to (x, y) that is such, less than r away, or -1. */
    int nearest(int x, int y, int r, IntPredicate such) {
        int found = -1;
        for (int k = 0; k < r && found < 0; k++) {
            found = around(pidx(x, y), k, such);
        }
        return found;
    }

    // ================================================================== 1. CLASSIFY

    private static long dist2(int a, int b) {
        int ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
        int br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
        return 2L * (ar - br) * (ar - br) + 4L * (ag - bg) * (ag - bg) + 3L * (ab - bb) * (ab - bb);
    }

    private void classify(Pixels img) {
        pw = img.width;
        ph = img.height;
        int n = pw * ph;
        pcls = new byte[n];
        pbiome = new byte[n];
        pside = new boolean[n];
        byte[] raw = nearestColors(img);
        // Markers are small: collect them before cleaning
        List<Integer> startPx = pixelsOf(raw, START), bossPx = pixelsOf(raw, BOSS);
        clean(raw);
        // Dots: a dot touching a road becomes road (so it never cuts it), otherwise land
        List<Integer> markerPx = new ArrayList<>(startPx);
        markerPx.addAll(bossPx);
        for (List<Integer> blob : blobs(markerPx)) {
            boolean onRoad = blob.stream().anyMatch(i -> around(i, 1, j -> raw[j] == ROAD) >= 0);
            for (int i : blob) {
                if (pcls[i] == -1) {
                    pcls[i] = onRoad ? ROAD : LAND;
                }
            }
        }
        // Border of the picture is sea
        for (int i = 0; i < n; i++) {
            if (onBorder(i)) {
                pcls[i] = SEA;
            }
        }
        startDot = centroidOfLargestBlob(startPx);
        for (List<Integer> blob : blobs(bossPx)) {
            if (blob.size() >= 6) {
                bossDots.add(centroid(blob));
            }
        }
        int[] hist = new int[7];
        for (byte c : pcls) {
            hist[c]++;
        }
        report.add(String.format("Picture %dx%d: sea %d%%, walls %d%%, gates %d px, road %d px, land %d%%; start dot %s, %d boss dots",
                pw, ph, hist[SEA] * 100 / n, hist[WALL] * 100 / n, hist[GATE], hist[ROAD], hist[LAND] * 100 / n,
                startDot == null ? "missing" : "found", bossDots.size()));
    }

    private boolean onBorder(int i) {
        int x = i % pw, y = i / pw;
        return x == 0 || y == 0 || x == pw - 1 || y == ph - 1;
    }

    private static List<Integer> pixelsOf(byte[] classes, byte cls) {
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < classes.length; i++) {
            if (classes[i] == cls) {
                out.add(i);
            }
        }
        return out;
    }

    /** The class of each pixel by the nearest color of the legend; its biome and side gates are noted too. */
    private byte[] nearestColors(Pixels img) {
        byte[] raw = new byte[pcls.length];
        for (int i = 0; i < raw.length; i++) {
            int rgb = img.get(i % pw, i / pw) & 0xFFFFFF, cls = LAND, biome = 0;
            long best = Long.MAX_VALUE;
            for (int k = 0; k < SPECIAL_RGB.length; k++) {
                long d = dist2(rgb, SPECIAL_RGB[k]);
                if (d < best) {
                    best = d;
                    cls = k;
                }
            }
            for (int k = 0; k < BIOME_RGB.length; k++) {
                long d = dist2(rgb, BIOME_RGB[k]);
                if (d < best) {
                    best = d;
                    cls = LAND;
                    biome = k;
                }
            }
            if (dist2(rgb, SIDE_RGB) < best) {
                cls = GATE;     // side gate: a gate, flagged
                pside[i] = true;
            }
            raw[i] = (byte) cls;
            pbiome[i] = (byte) biome;
        }
        return raw;
    }

    /**
     * Majority filter against anti-aliasing. Markers do not vote: a marker pixel next to a wall or gate is part of it, so a
     * dot touching a wall never opens a passage through it; the others are decided per dot (-1 until then).
     */
    private void clean(byte[] raw) {
        for (int i = 0; i < raw.length; i++) {
            if (raw[i] == START || raw[i] == BOSS) {
                int wall = around(i, 2, j -> raw[j] == WALL || raw[j] == GATE);
                pcls[i] = wall >= 0 ? raw[wall] : -1;
            } else {
                pcls[i] = majority(raw, i);
            }
        }
    }

    /** The class most of the pixels around have (3x3, those past the picture's edge count as the edge). */
    private byte majority(byte[] raw, int i) {
        int[] count = new int[7];
        int x = i % pw, y = i / pw, self = raw[i], best = self;
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                int c = raw[pidx(Math.max(0, Math.min(pw - 1, x + dx)), Math.max(0, Math.min(ph - 1, y + dy)))];
                if (c != START && c != BOSS) {
                    count[c]++;
                }
            }
        }
        for (int k = 0; k < count.length; k++) {
            if (count[k] > count[best]) {
                best = k;
            }
        }
        return (byte) (count[self] >= 3 ? self : best);
    }

    /**
     * Pictures drawn by an AI often carry black text (zone names, color codes): small wall blobs that touch no
     * gate become land of the biome around them.
     */
    private void removeSpecks() {
        int n = pw * ph;
        int minWall = Math.max(60, (int) (400L * n / (1024 * 1024)));
        List<Integer> wall = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            if (pcls[i] == WALL) {
                wall.add(i);
            }
        }
        int removed = 0, blobs = 0;
        for (List<Integer> blob : blobs(wall)) {
            if (blob.size() >= minWall || touches(blob, GATE) || touches(blob, SEA)) {
                continue;
            }
            blobs++;
            for (int i : blob) {
                pcls[i] = LAND;
                pbiome[i] = (byte) nearbyBiome(i);
                removed++;
            }
        }
        if (blobs > 0) {
            report.add("Removed " + blobs + " specks (" + removed + " px of text or dots on the land)");
        }
    }

    private boolean touches(List<Integer> blob, byte cls) {
        return blob.stream().anyMatch(i -> around(i, 1, j -> pcls[j] == cls) >= 0);
    }

    /**
     * Two big areas of different biome colors touching without a black line between them (AI pictures) are two
     * zones: their border becomes a wall, and a gate where a road crosses it. Small color patches (anti-aliasing,
     * shading) take the color around them first.
     */
    private void colorBorders() {
        int n = pw * ph, minArea = Math.max(200, n / 400);
        Flood.Areas colors = Flood.areas(pw, ph, i -> pcls[i] == LAND ? pbiome[i] : -1);
        // Every land or road pixel takes the color of the nearest big area
        int[] big = new Flood(pw, ph).sources(i -> colors.sizeAt(i) >= minArea).spread(i -> pcls[i] == LAND
                || pcls[i] == ROAD).nearestSource();
        byte[] biome = pbiome.clone(), before = pcls.clone();
        for (int i = 0; i < n; i++) {
            if (before[i] == LAND && big[i] >= 0) {
                pbiome[i] = biome[big[i]];
            }
        }
        int walls = 0, gates = 0;
        for (int i = 0; i < n; i++) {
            for (int j : new int[]{i % pw < pw - 1 ? i + 1 : -1, i / pw < ph - 1 ? i + pw : -1}) {
                if (j < 0 || big[i] < 0 || big[j] < 0 || biome[big[i]] == biome[big[j]]) {
                    continue;
                }
                for (int k : new int[]{i, j}) {
                    if (before[k] == ROAD && pcls[k] != GATE) {
                        pcls[k] = GATE;
                        gates++;
                    } else if (before[k] == LAND && pcls[k] != WALL) {
                        pcls[k] = WALL;
                        walls++;
                    }
                }
            }
        }
        if (walls + gates > 0) {
            report.add("Color borders: " + walls + " wall px, " + gates + " gate px (zones touching without a black line)");
        }
    }

    /**
     * Walls that stop just short of the coast or of another wall (common in AI pictures) would merge two zones:
     * every loose wall end is extended straight ahead to the nearest sea or other wall within a short distance.
     * Where the extension crosses a road it becomes a gate.
     */
    private void closeWallGaps() {
        boolean[] mask = walls();
        boolean[] skel = zhangSuen(mask);
        int reach = Math.max(20, (int) Math.round(0.045 * Math.max(pw, ph)));
        int closed = 0;
        for (int e = 0; e < mask.length; e++) {
            if (onBorder(e) || !skel[e] || skelNeighbours(skel, e) != 1 || around(e, 3, j -> pcls[j] == SEA) >= 0) {
                continue;
            }
            double[] ahead = aheadOfWallEnd(mask, e);
            int target = ahead == null ? -1 : wallAhead(mask, e, ahead, reach);
            if (target >= 0) {
                drawWallLine(e % pw, e / pw, target % pw, target / pw);
                closed++;
            }
        }
        if (closed > 0) {
            report.add("Closed " + closed + " wall gaps (walls stopping short of the coast or of another wall)");
        }
    }

    private boolean[] walls() {
        boolean[] mask = new boolean[pcls.length];
        for (int i = 0; i < mask.length; i++) {
            mask[i] = pcls[i] == WALL || pcls[i] == GATE;
        }
        return mask;
    }

    /**
     * The direction a wall would go on in past its end e, or null when e is no real end: a real one has wall only behind it,
     * fewer wall pixels around it than in the middle of a wall, and their centroid sits behind. Thinning spurs on the side of
     * a wall are surrounded by wall.
     */
    private double[] aheadOfWallEnd(boolean[] mask, int e) {
        int x = e % pw, y = e / pw, r = 12, around = 0, full = 0;
        double sx = 0, sy = 0;
        for (int oy = -r; oy <= r; oy++) {
            for (int ox = -r; ox <= r; ox++) {
                int xx = x + ox, yy = y + oy;
                if (ox * ox + oy * oy > r * r || xx < 0 || yy < 0 || xx >= pw || yy >= ph) {
                    continue;
                }
                full++;
                if (mask[pidx(xx, yy)]) {
                    sx += ox;
                    sy += oy;
                    around++;
                }
            }
        }
        if (around == 0) {
            return null;
        }
        double dx = -sx / around, dy = -sy / around, len = Math.hypot(dx, dy);
        return len < r * 0.4 || around > full * 0.33 ? null : new double[]{dx / len, dy / len};
    }

    /** The nearest sea or other wall ahead of a wall's end, at most reach away, or -1. */
    private int wallAhead(boolean[] mask, int e, double[] ahead, int reach) {
        Set<Integer> own = alongWall(mask, e, reach * 3);
        int x = e % pw, y = e / pw, target = -1;
        double bestD = Double.MAX_VALUE;
        for (int ty = Math.max(0, y - reach); ty <= Math.min(ph - 1, y + reach); ty++) {
            for (int tx = Math.max(0, x - reach); tx <= Math.min(pw - 1, x + reach); tx++) {
                int t = pidx(tx, ty);
                if (pcls[t] != SEA && !(mask[t] && !own.contains(t))) {
                    continue;
                }
                double vx = tx - x, vy = ty - y, d = Math.hypot(vx, vy);
                if (d <= reach && d >= 1 && (vx * ahead[0] + vy * ahead[1]) / d >= 0.5 && d < bestD) {
                    bestD = d;
                    target = t;
                }
            }
        }
        return target;
    }

    /** The wall pixels at most that many steps from e along the wall itself. */
    private Set<Integer> alongWall(boolean[] mask, int e, int steps) {
        Map<Integer, Integer> depth = new HashMap<>();
        ArrayDeque<Integer> q = new ArrayDeque<>();
        q.add(e);
        depth.put(e, 0);
        while (!q.isEmpty()) {
            int i = q.poll(), d = depth.get(i);
            if (d >= steps) {
                continue;
            }
            for (int j : neighbours8(i)) {
                if (mask[j] && depth.putIfAbsent(j, d + 1) == null) {
                    q.add(j);
                }
            }
        }
        return depth.keySet();
    }

    private int nearbyBiome(int i) {
        int x0 = i % pw, y0 = i / pw;
        int[] count = new int[BIOMES.length];
        for (int dy = -6; dy <= 6; dy++) {
            for (int dx = -6; dx <= 6; dx++) {
                int x = x0 + dx, y = y0 + dy;
                if (x >= 0 && y >= 0 && x < pw && y < ph && pcls[pidx(x, y)] == LAND) {
                    count[pbiome[pidx(x, y)]]++;
                }
            }
        }
        int best = pbiome[i];
        for (int b = 0; b < count.length; b++) {
            if (count[b] > count[best]) {
                best = b;
            }
        }
        return best;
    }

    private void drawWallLine(int x0, int y0, int x1, int y1) {
        int steps = (int) Math.ceil(Math.hypot(x1 - x0, y1 - y0)) + 1;
        for (int s = 0; s <= steps; s++) {
            double t = s / (double) steps;
            int cx = (int) Math.round(x0 + (x1 - x0) * t), cy = (int) Math.round(y0 + (y1 - y0) * t);
            for (int dy = -2; dy <= 2; dy++) {
                for (int dx = -2; dx <= 2; dx++) {
                    int x = cx + dx, y = cy + dy;
                    if (dx * dx + dy * dy > 5 || x < 0 || y < 0 || x >= pw || y >= ph) {
                        continue;
                    }
                    int i = pidx(x, y);
                    if (pcls[i] == LAND) {
                        pcls[i] = WALL;
                    } else if (pcls[i] == ROAD) {
                        pcls[i] = GATE;
                    }
                }
            }
        }
    }

    private int skelNeighbours(boolean[] skel, int i) {
        int c = 0;
        for (int j : neighbours8(i)) {
            if (skel[j]) {
                c++;
            }
        }
        return c;
    }

    private int[] neighbours8(int i) {
        int x = i % pw, y = i / pw;
        int[] out = new int[8];
        int k = 0;
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                int xx = x + dx, yy = y + dy;
                if ((dx != 0 || dy != 0) && xx >= 0 && yy >= 0 && xx < pw && yy < ph) {
                    out[k++] = pidx(xx, yy);
                }
            }
        }
        return Arrays.copyOf(out, k);
    }

    private List<List<Integer>> blobs(List<Integer> pixels) {
        Set<Integer> set = new HashSet<>(pixels);
        List<List<Integer>> out = new ArrayList<>();
        Set<Integer> seen = new HashSet<>();
        for (int p : pixels) {
            if (seen.contains(p)) {
                continue;
            }
            List<Integer> blob = new ArrayList<>();
            ArrayDeque<Integer> q = new ArrayDeque<>();
            q.add(p);
            seen.add(p);
            while (!q.isEmpty()) {
                int i = q.poll();
                blob.add(i);
                int x = i % pw, y = i / pw;
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        int j = pidx(x + dx, y + dy);
                        if (x + dx >= 0 && y + dy >= 0 && x + dx < pw && y + dy < ph && set.contains(j) && seen.add(j)) {
                            q.add(j);
                        }
                    }
                }
            }
            out.add(blob);
        }
        return out;
    }

    private double[] centroid(List<Integer> blob) {
        double sx = 0, sy = 0;
        for (int i : blob) {
            sx += i % pw;
            sy += i / pw;
        }
        return new double[]{sx / blob.size(), sy / blob.size()};
    }

    private double[] centroidOfLargestBlob(List<Integer> pixels) {
        List<Integer> best = null;
        for (List<Integer> b : blobs(pixels)) {
            if (best == null || b.size() > best.size()) {
                best = b;
            }
        }
        return best == null || best.size() < 6 ? null : centroid(best);
    }

    // ================================================================== 2. ZONES

    private void findZones() {
        Flood.Areas land = Flood.areas(pw, ph, i -> pcls[i] == LAND || pcls[i] == ROAD ? 0 : -1);
        pcomp = land.of();
        int minSize = Math.max(50, land.sizes().stream().mapToInt(s -> s).sum() / 500);
        List<int[]> gateTouches = findGates(land, minSize);
        List<Integer> order = zoneOrder(land, minSize, gateTouches);
        List<Integer> islets = addOrphans(land, minSize, gateTouches, order);
        zones = Math.min(WorldBuilder.MAX_ZONES, order.size());
        zoneOfComp = new int[land.sizes().size()];
        Arrays.fill(zoneOfComp, -1);
        for (int z = 0; z < zones; z++) {
            zoneOfComp[order.get(z)] = z;
        }
        if (order.size() > WorldBuilder.MAX_ZONES) {
            report.add("WARNING: more than " + WorldBuilder.MAX_ZONES + " zones, the extra ones become wild land without enemies");
        }
        numberGates(gateTouches);
        if (!islets.isEmpty()) {
            report.add(islets.size() + " islets (land with no zone), " + sidePairs.size() + " side gates");
        }
        findBiomes(order, islets);
        // Nearest zone of every pixel, and the sea around the world
        int[] near = new Flood(pw, ph).sources(i -> pcomp[i] >= 0 && zoneOfComp[pcomp[i]] >= 0).spread(i -> true).nearestSource();
        pnear = Arrays.stream(near).map(i -> i < 0 ? -1 : pcomp[i]).toArray();
        Flood sea = new Flood(pw, ph).sources(i -> onBorder(i) && pcls[i] == SEA).spread(i -> pcls[i] == SEA);
        pocean = new boolean[pcls.length];
        for (int i = 0; i < pocean.length; i++) {
            pocean[i] = sea.dist[i] >= 0;
        }
        StringBuilder sb = new StringBuilder("Zones (" + zones + "):");
        for (int z = 0; z < zones; z++) {
            sb.append(' ').append(z + 1).append('=').append(BIOMES[zoneBiome[z]]);
        }
        report.add(sb + "; " + gateSide.length + " gates");
    }

    /** Gate components, whether each is a side gate (drawn mostly in cyan), and the two land components each touches most. */
    private List<int[]> findGates(Flood.Areas land, int minSize) {
        List<List<Integer>> gates = blobs(pixelsOf(pcls, GATE));
        pgate = new int[pcls.length];
        Arrays.fill(pgate, -1);
        gateSide = new boolean[gates.size()];
        List<int[]> touches = new ArrayList<>();   // {compA, compB}
        for (int g = 0; g < gates.size(); g++) {
            int side = 0;
            Map<Integer, Integer> touch = new HashMap<>();
            for (int i : gates.get(g)) {
                pgate[i] = g;
                side += pside[i] ? 1 : 0;
                around(i, 4, j -> {
                    if (land.sizeAt(j) >= minSize) {
                        touch.merge(pcomp[j], 1, Integer::sum);
                    }
                    return false;
                });
            }
            gateSide[g] = side * 2 > gates.get(g).size();
            List<Map.Entry<Integer, Integer>> sorted = new ArrayList<>(touch.entrySet());
            sorted.sort((a, b) -> b.getValue() - a.getValue());
            touches.add(new int[]{sorted.size() > 0 ? sorted.get(0).getKey() : -1, sorted.size() > 1 ? sorted.get(1).getKey() : -1});
        }
        return touches;
    }

    /** The zones' order: from the start's component through the route gates (breadth first). */
    private List<Integer> zoneOrder(Flood.Areas land, int minSize, List<int[]> gateTouches) {
        List<Integer> sizes = land.sizes();
        int at = startDot == null ? -1 : nearest((int) startDot[0], (int) startDot[1], 40, i -> land.sizeAt(i) >= minSize);
        int start = at < 0 ? -1 : pcomp[at];
        for (int c = 0; c < sizes.size() && at < 0; c++) {
            if (start < 0 || sizes.get(c) > sizes.get(start)) {
                start = c;
            }
        }
        List<Integer> order = new ArrayList<>();
        if (start >= 0) {
            order.add(start);
        }
        for (int k = 0; k < order.size(); k++) {
            int c = order.get(k);
            for (int g = 0; g < gateTouches.size(); g++) {
                int[] t = gateTouches.get(g);
                int other = t[0] == c ? t[1] : t[1] == c ? t[0] : -1;
                if (!gateSide[g] && other >= 0 && !order.contains(other)) {
                    order.add(other);
                }
            }
        }
        return order;
    }

    /**
     * Big components without any gate are zones too, after the others (a passage is carved later). Smaller ones that no gate
     * touches are islets, returned: land with no zone (no spawns, no obstacles filling them), kept in their own color.
     */
    private List<Integer> addOrphans(Flood.Areas land, int minSize, List<int[]> gateTouches, List<Integer> order) {
        List<Integer> sizes = land.sizes(), orphans = new ArrayList<>(), islets = new ArrayList<>();
        List<Integer> sizesInOrder = new ArrayList<>(order.stream().map(sizes::get).sorted().toList());
        int isletMax = sizesInOrder.isEmpty() ? 0 : sizesInOrder.get(sizesInOrder.size() / 2) / 4;
        Set<Integer> gated = new HashSet<>();
        for (int[] g : gateTouches) {
            gated.add(g[0]);
            gated.add(g[1]);
        }
        for (int c = 0; c < sizes.size(); c++) {
            if (!order.contains(c)) {
                (sizes.get(c) >= minSize && (gated.contains(c) || sizes.get(c) > isletMax) ? orphans : islets).add(c);
            }
        }
        orphans.sort((a, b) -> sizes.get(b) - sizes.get(a));
        order.addAll(orphans);
        if (!orphans.isEmpty()) {
            report.add("WARNING: " + orphans.size() + " zone(s) have no gate to the others; passages will be carved");
        }
        return islets;
    }

    /**
     * Gate ids in the world: a route gate takes its owner zone's id; each pair of zones joined by side gates gets one id after
     * the route ones (zones - 1, zones,...).
     */
    private void numberGates(List<int[]> gateTouches) {
        int gates = gateTouches.size();
        gateOwner = new int[gates];
        gateId = new int[gates];
        for (int g = 0; g < gates; g++) {
            int a = gateTouches.get(g)[0], b = gateTouches.get(g)[1];
            int za = a >= 0 ? zoneOfComp[a] : -1, zb = b >= 0 ? zoneOfComp[b] : -1;
            boolean two = za >= 0 && zb >= 0;
            gateOwner[g] = two ? Math.min(za, zb) : Math.max(za, zb);
            report.add("  gate " + g + " joins zones " + (za + 1) + " and " + (zb + 1)
                    + (gateSide[g] ? " (side gate)" : " -> opened by boss " + (gateOwner[g] + 1)));
            gateSide[g] &= two && za != zb;
            gateId[g] = gateSide[g] ? zones - 1 + sidePair(Math.min(za, zb), Math.max(za, zb))
                    : Math.max(0, Math.min(zones - 2, gateOwner[g]));
        }
    }

    private int sidePair(int lo, int hi) {
        for (int k = 0; k < sidePairs.size(); k++) {
            if (sidePairs.get(k)[0] == lo && sidePairs.get(k)[1] == hi) {
                return k;
            }
        }
        sidePairs.add(new int[]{lo, hi});
        return sidePairs.size() - 1;
    }

    /** Biome of each zone and islet: the most frequent color of its land. */
    private void findBiomes(List<Integer> order, List<Integer> islets) {
        int[][] hist = new int[zoneOfComp.length][BIOMES.length];
        for (int i = 0; i < pcomp.length; i++) {
            if (pcomp[i] >= 0 && pcls[i] == LAND) {
                hist[pcomp[i]][pbiome[i]]++;
            }
        }
        isletBiome = new int[zoneOfComp.length];
        Arrays.fill(isletBiome, -1);
        for (int c : islets) {
            isletBiome[c] = mostFrequent(hist[c], 0);
        }
        zoneBiome = new int[zones];
        for (int z = 0; z < zones; z++) {
            zoneBiome[z] = mostFrequent(hist[order.get(z)], Math.min(z, BIOMES.length - 1));
        }
    }

    private static int mostFrequent(int[] count, int whenNone) {
        int best = whenNone, most = 0;
        for (int b = 0; b < count.length; b++) {
            if (count[b] > most) {
                most = count[b];
                best = b;
            }
        }
        return best;
    }

    int zoneOfPixel(int i) {
        int c = pnear[i];
        return c >= 0 ? zoneOfComp[c] : -1;
    }

    /** The gate drawn close to a pixel of the road, or -1. */
    int gateNear(int pixel) {
        int i = nearest(pixel % pw, pixel / pw, 7, j -> pgate[j] >= 0);
        return i < 0 ? -1 : pgate[i];
    }

    private int nearestSkeleton(double[] p) {
        return nearest((int) p[0], (int) p[1], 30, i -> pskel[i]);
    }

    // ================================================================== 3. ROADS AND SCALE

    /** Zhang-Suen thinning of the road (gates included so the centerline goes through them). */
    private void thinRoads() {
        int n = pw * ph;
        boolean[] m = new boolean[n];
        for (int i = 0; i < n; i++) {
            m[i] = pcls[i] == ROAD || pcls[i] == GATE;
        }
        pskel = zhangSuen(m);
    }

    /** Length (pixels) of the road centerline inside each zone, between its entry and its exit. */
    private void computeScale() {
        double[] lengths = new double[zones];
        Arrays.fill(lengths, Double.NaN);
        for (int z = 0; z < zones; z++) {
            double[] from = z == 0 ? startDot : gateCenterPx(z - 1);
            double[] to = z < zones - 1 ? gateCenterPx(z) : farthestBossDot(z);
            if (from == null || to == null) {
                continue;
            }
            int a = nearestSkeleton(from), b = nearestSkeleton(to);
            if (a < 0 || b < 0) {
                continue;
            }
            lengths[z] = skeletonPath(a, b, z);
            if (Boolean.getBoolean("jn.debugWorld")) {
                report.add(String.format("  debug zone %d: from %.0f,%.0f (skel %d,%d) to %.0f,%.0f (skel %d,%d) zoneA=%d zoneB=%d len=%.0f",
                        z + 1, from[0], from[1], a % pw, a / pw, to[0], to[1], b % pw, b / pw, zoneOfPixel(a), zoneOfPixel(b), lengths[z]));
            }
        }
        List<Double> valid = new ArrayList<>();
        for (double l : lengths) {
            if (!Double.isNaN(l) && l > 10) {
                valid.add(l);
            }
        }
        if (valid.isEmpty()) {
            scale = 2000.0 / Math.max(pw, ph);
            report.add("WARNING: no usable road found; default scale");
        } else {
            Collections.sort(valid);
            double median = valid.get(valid.size() / 2);
            scale = TARGET_ROAD_TILES / median;
        }
        scale = Math.max(1.0, Math.min(scale, (double) MAX_TILES / Math.max(pw, ph)));
        cols = (int) Math.round(pw * scale);
        rows = (int) Math.round(ph * scale);
        StringBuilder sb = new StringBuilder(String.format("Scale %.2f tiles per pixel -> %dx%d tiles. Road per zone:", scale, cols, rows));
        for (int z = 0; z < zones; z++) {
            if (Double.isNaN(lengths[z])) {
                sb.append(String.format("%n  zone %d (%s): no road found", z + 1, BIOMES[zoneBiome[z]]));
            } else {
                double tiles = lengths[z] * scale;
                sb.append(String.format("%n  zone %d (%s): %.0f tiles = %.0f s of running", z + 1, BIOMES[zoneBiome[z]], tiles,
                        tiles / 4.48));
            }
        }
        report.add(sb.toString());
    }

    private double[] gateCenterPx(int owner) {
        double sx = 0, sy = 0;
        int count = 0;
        for (int i = 0; i < pw * ph; i++) {
            if (pgate[i] >= 0 && gateOwner[pgate[i]] == owner && !gateSide[pgate[i]]) {
                sx += i % pw;
                sy += i / pw;
                count++;
            }
        }
        return count == 0 ? null : new double[]{sx / count, sy / count};
    }

    double[] farthestBossDot(int z) {
        for (double[] d : bossDots) {
            int i = pidx((int) d[0], (int) d[1]);
            if (zoneOfPixel(i) == z) {
                return d;
            }
        }
        return null;
    }

    /** Shortest path along the centerline (8-neighbours) staying in zone z (or its gates). */
    private double skeletonPath(int a, int b, int z) {
        int n = pw * ph;
        double[] dist = new double[n];
        Arrays.fill(dist, Double.MAX_VALUE);
        PriorityQueue<double[]> pq = new PriorityQueue<>(Comparator.comparingDouble(o -> o[0]));
        dist[a] = 0;
        pq.add(new double[]{0, a});
        while (!pq.isEmpty()) {
            double[] cur = pq.poll();
            int i = (int) cur[1];
            if (cur[0] > dist[i]) {
                continue;
            }
            if (i == b) {
                return dist[i];
            }
            int x = i % pw, y = i / pw;
            for (int dy = -1; dy <= 1; dy++) {
                for (int dx = -1; dx <= 1; dx++) {
                    int xx = x + dx, yy = y + dy;
                    if ((dx == 0 && dy == 0) || xx < 0 || yy < 0 || xx >= pw || yy >= ph) {
                        continue;
                    }
                    int j = pidx(xx, yy);
                    if (!pskel[j] || (zoneOfPixel(j) != z && pgate[j] < 0)) {
                        continue;
                    }
                    double nd = dist[i] + (dx != 0 && dy != 0 ? 1.414 : 1);
                    if (nd < dist[j]) {
                        dist[j] = nd;
                        pq.add(new double[]{nd, j});
                    }
                }
            }
        }
        return Double.NaN;
    }

    // ================================================================== 4. WALLS

    /**
     * Walls (and gates) become a continuous band about 5 pixels wide along their centerline: topology-preserving
     * thinning (Zhang-Suen) then a dilation of radius 2, so thinning never opens a hole. Wall pixels left out go
     * to the nearest zone; land touched by the band becomes wall.
     */
    private void thinWalls() {
        int n = pw * ph;
        boolean[] mask = walls(), skel = zhangSuen(mask);
        boolean[] band = new boolean[n];
        for (int y = 0; y < ph; y++) {
            for (int x = 0; x < pw; x++) {
                if (!skel[pidx(x, y)]) {
                    continue;
                }
                for (int dy = -2; dy <= 2; dy++) {
                    for (int dx = -2; dx <= 2; dx++) {
                        int xx = x + dx, yy = y + dy;
                        if (dx * dx + dy * dy <= 5 && xx >= 0 && yy >= 0 && xx < pw && yy < ph) {
                            band[pidx(xx, yy)] = true;
                        }
                    }
                }
            }
        }
        int converted = 0;
        for (int i = 0; i < n; i++) {
            if (band[i]) {
                if (pcls[i] != GATE && pcls[i] != SEA) {
                    pcls[i] = WALL;
                }
            } else if (mask[i] && pnear[i] >= 0) {
                pcls[i] = LAND;
                pcomp[i] = pnear[i];
                pbiome[i] = (byte) zoneBiome[zoneOfComp[pnear[i]]];
                converted++;
            }
        }
        report.add("Walls thinned: " + converted + " pixels given back to the zones");
    }

    /** Zhang-Suen thinning of a mask (keeps its connectivity). */
    private boolean[] zhangSuen(boolean[] source) {
        boolean[] m = source.clone();
        List<Integer> remove = new ArrayList<>();
        boolean changed = true;
        for (int iter = 0; changed && iter < 200; iter++) {
            changed = false;
            for (int pass = 0; pass < 2; pass++) {
                remove.clear();
                for (int y = 1; y < ph - 1; y++) {
                    for (int x = 1; x < pw - 1; x++) {
                        int i = pidx(x, y);
                        if (m[i] && thinnable(m, i, pass)) {
                            remove.add(i);
                        }
                    }
                }
                for (int i : remove) {
                    m[i] = false;
                }
                changed |= !remove.isEmpty();
            }
        }
        return m;
    }

    /** Whether this pass may take the pixel away: on an edge, with 2 to 6 neighbours in one group. */
    private boolean thinnable(boolean[] m, int i, int pass) {
        // Around the pixel from the one above, clockwise, and the first again
        boolean[] near = {m[i - pw], m[i - pw + 1], m[i + 1], m[i + pw + 1], m[i + pw], m[i + pw - 1], m[i - 1], m[i - pw - 1], m[i - pw]};
        int count = 0, groups = 0;
        for (int k = 0; k < 8; k++) {
            count += near[k] ? 1 : 0;
            groups += !near[k] && near[k + 1] ? 1 : 0;
        }
        if (count < 2 || count > 6 || groups != 1) {
            return false;
        }
        boolean up = near[0], right = near[2], down = near[4], left = near[6];
        return pass == 0 ? !(right && down && (up || left)) : !(up && left && (right || down));
    }
}
