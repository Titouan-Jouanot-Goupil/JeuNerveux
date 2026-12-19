package com.example.app.tools;

import com.example.app.world.WorldBuilder;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;

/**
 * Dev tool: draws the default world picture (the same kind of picture the user can ask an image AI for):
 * an irregular island with peninsulas, bays and islets, split into 10 zones of twisted shapes (strongly
 * warped Voronoi cells along an inward spiral), black walls between zones, a white road snaking through
 * every zone in order with dead-end side roads, magenta gates where it crosses walls, lakes, a yellow
 * start dot and red boss dots.
 *   java -cp build/classes/java/main com.example.app.tools.SampleWorldImage src/main/resources/maps/world.png [seed]
 */
public final class SampleWorldImage {

    private static final int W = 1024, H = 1024, ZONES = 10;
    private static final int SEA = 0x2F6FD6, WALL = 0x000000, GATE = 0xFF00FF, ROAD = 0xFFFFFF, START = 0xFFFF00, BOSS = 0xFF0000;
    private static final int ROAD_TARGET = 250;   // pixels of road per zone (the builder scales it to ~540 tiles)

    private final Random rnd;
    private String fail = "";
    private final long seed;
    private final int[] label = new int[W * H];     // zone, -1 = sea
    private final int[] depth = new int[W * H];     // distance to the zone border / coast

    private SampleWorldImage(long seed) {
        this.seed = seed;
        this.rnd = new Random(seed);
    }

    public static void main(String[] args) throws Exception {
        long seed = args.length > 1 ? Long.parseLong(args[1]) : 7;
        for (int attempt = 0; attempt < 60; attempt++) {
            SampleWorldImage s = new SampleWorldImage(seed + attempt);
            BufferedImage img = s.draw();
            if (img == null) {
                System.out.println("  seed " + (seed + attempt) + ": " + s.fail);
            }
            if (img != null) {
                ImageIO.write(img, "png", new File(args[0]));
                System.out.println("World picture written (seed " + (seed + attempt) + ") to " + new File(args[0]).getAbsolutePath());
                return;
            }
        }
        System.out.println("Could not build a valid layout");
    }

    // ------------------------------------------------------------------ NOISE

    private double hash(int x, int y, int salt) {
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

    private double fbm(double x, double y, int salt) {
        return noise(x, y, salt) * 0.55 + noise(x * 2.1, y * 2.1, salt + 1) * 0.3 + noise(x * 4.3, y * 4.3, salt + 2) * 0.15;
    }

    // ------------------------------------------------------------------ LAYOUT

    private BufferedImage draw() {
        // 1. Island: noisy radius, peninsulas, warped coast, a few islets
        double cx = W / 2.0, cy = H / 2.0;
        double[] lobes = new double[4];
        for (int k = 0; k < lobes.length; k++) {
            lobes[k] = rnd.nextDouble() * Math.PI * 2;
        }
        boolean[] land = new boolean[W * H];
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                double wx = x + (fbm(x / 140.0, y / 140.0, 1) - 0.5) * 90;
                double wy = y + (fbm(x / 140.0, y / 140.0, 2) - 0.5) * 90;
                double dx = wx - cx, dy = wy - cy;
                double ang = Math.atan2(dy, dx);
                double r = 395 + (fbm(Math.cos(ang) * 1.7 + 5, Math.sin(ang) * 1.7 + 5, 3) - 0.5) * 190;
                for (int k = 0; k < lobes.length; k++) {
                    double da = Math.atan2(Math.sin(ang - lobes[k]), Math.cos(ang - lobes[k]));
                    r += (k < 2 ? 80 : -95) * Math.exp(-da * da / (k < 2 ? 0.02 : 0.012));   // peninsulas and bays
                }
                land[x + y * W] = Math.hypot(dx, dy) < Math.min(r, 500);
            }
        }
        for (int k = 0; k < 5; k++) {
            double a = rnd.nextDouble() * Math.PI * 2, d = 440 + rnd.nextDouble() * 50;
            blob(land, (int) (cx + Math.cos(a) * d), (int) (cy + Math.sin(a) * d), 10 + rnd.nextInt(14));
        }

        // 2. Zones: warped Voronoi of seeds along an inward spiral (zone 10 in the middle)
        double[][] seeds = new double[ZONES][2];
        double a0 = rnd.nextDouble() * Math.PI * 2;
        for (int i = 0; i < ZONES; i++) {
            double t = i / (double) (ZONES - 1);
            double a = a0 + t * Math.PI * 3.1;
            double r = 385 * (1 - t) + 115 * t;
            seeds[i][0] = cx + Math.cos(a) * r + (rnd.nextDouble() - 0.5) * 50;
            seeds[i][1] = cy + Math.sin(a) * r + (rnd.nextDouble() - 0.5) * 50;
        }
        // Warped coordinates once, then a weighted Voronoi whose weights even out the zone areas
        float[] wxs = new float[W * H], wys = new float[W * H];
        int landCount = 0;
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                int i = x + y * W;
                if (!land[i]) {
                    continue;
                }
                landCount++;
                wxs[i] = (float) (x + (fbm(x / 260.0, y / 260.0, 11) - 0.5) * 330 + (noise(x / 90.0, y / 90.0, 13) - 0.5) * 110);
                wys[i] = (float) (y + (fbm(x / 260.0, y / 260.0, 12) - 0.5) * 330 + (noise(x / 90.0, y / 90.0, 14) - 0.5) * 110);
            }
        }
        double[] weight = new double[ZONES];
        Arrays.fill(weight, 1.0);
        int[] bestLabel = null;
        double bestVar = Double.MAX_VALUE;
        for (int iter = 0; iter < 10; iter++) {
            int[] size = new int[ZONES];
            for (int i = 0; i < W * H; i++) {
                if (!land[i]) {
                    label[i] = -1;
                    continue;
                }
                int best = 0;
                double bestD = Double.MAX_VALUE;
                for (int z = 0; z < ZONES; z++) {
                    double d = Math.hypot(wxs[i] - seeds[z][0], wys[i] - seeds[z][1]) * weight[z];
                    if (d < bestD) {
                        bestD = d;
                        best = z;
                    }
                }
                label[i] = best;
                size[best]++;
            }
            double mean = landCount / (double) ZONES;
            boolean touching = true;
            for (int z = 0; z < ZONES - 1 && touching; z++) {
                touching = !borderPixels(z, z + 1).isEmpty();
            }
            double var = 0;
            for (int z = 0; z < ZONES; z++) {
                var += (size[z] - mean) * (size[z] - mean);
            }
            if (touching && var < bestVar) {
                bestVar = var;
                bestLabel = label.clone();
            }
            for (int z = 0; z < ZONES; z++) {
                weight[z] *= Math.pow(Math.max(1, size[z]) / mean, 0.25);
            }
        }
        if (bestLabel == null) {
            fail = "no layout where consecutive zones touch";
            return null;
        }
        System.arraycopy(bestLabel, 0, label, 0, label.length);
        keepLargestParts();
        for (int z = 0; z < ZONES - 1; z++) {
            if (borderPixels(z, z + 1).isEmpty()) {
                fail = "zones " + (z + 1) + " and " + (z + 2) + " do not touch";
                return null;   // consecutive zones must touch: try another seed
            }
        }
        int[] sizes = new int[ZONES];
        for (int l : label) {
            if (l >= 0) {
                sizes[l]++;
            }
        }
        for (int s : sizes) {
            if (s < 9000) {
                fail = "a zone is too small (" + s + ")";
                return null;   // every zone needs room
            }
        }
        computeDepth();

        // 3. Picture: zone colors, walls on every zone border
        int[] img = new int[W * H];
        for (int i = 0; i < W * H; i++) {
            img[i] = label[i] < 0 ? SEA : WorldBuilder.BIOME_RGB[label[i]];
        }
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                int i = x + y * W;
                if (label[i] < 0) {
                    continue;
                }
                search:
                for (int dy = -5; dy <= 5; dy++) {
                    for (int dx = -5; dx <= 5; dx++) {
                        int xx = x + dx, yy = y + dy;
                        if (xx >= 0 && yy >= 0 && xx < W && yy < H) {
                            int l = label[xx + yy * W];
                            if (l >= 0 && l != label[i]) {
                                img[i] = WALL;
                                break search;
                            }
                        }
                    }
                }
            }
        }

        // 4. Lakes (away from borders), before the roads so roads go around them
        for (int z = 0; z < ZONES; z++) {
            int lakes = z == 0 ? 3 : 1 + rnd.nextInt(2);
            for (int k = 0; k < lakes; k++) {
                int p = deepPixel(z, 45);
                if (p >= 0) {
                    lake(img, p % W, p / W, 12 + rnd.nextInt(18), z);
                }
            }
        }

        // 5. Gate points (middle of each shared border) and roads
        int[][] gate = new int[ZONES - 1][];
        for (int z = 0; z < ZONES - 1; z++) {
            List<Integer> border = borderPixels(z, z + 1);
            final int za = z;
            border.sort(Comparator.comparingInt(p -> -(Math.min(depthAround(p, za), depthAround(p, za + 1)) - (thirdZoneNear(p, za, za + 1) ? 1000 : 0))));
            int p = border.get(0);
            gate[z] = new int[]{p % W, p / W};
        }
        List<int[]> boss = new ArrayList<>();
        int[] startPoint = null;
        for (int z = 0; z < ZONES; z++) {
            int[] from = z == 0 ? null : gate[z - 1];
            int[] to = z < ZONES - 1 ? gate[z] : null;
            List<int[]> path;
            if (from == null) {
                path = roadFromFreeEnd(z, to, true);      // start: a point whose road to the exit has the target length
            } else if (to == null) {
                path = roadFromFreeEnd(z, from, false);   // dragon: a point at the target length from the entry
            } else {
                path = bestRoad(z, from, to);
            }
            if (path == null) {
                fail = "no road in zone " + (z + 1);
                return null;
            }
            if (z == 0) {
                startPoint = path.getFirst();
            }
            drawPath(img, path, 4, ROAD, z);
            // one short dead-end side road
            int[] at = path.get(path.size() / 3 + rnd.nextInt(Math.max(1, path.size() / 3)));
            for (int k = 0; k < 10; k++) {
                int p = deepPixel(z, 18);
                if (p < 0) {
                    break;
                }
                List<int[]> side = route(z, at, new int[]{p % W, p / W}, 12);
                if (side != null && side.size() > 25 && side.size() < 80) {
                    drawPath(img, side, 3, ROAD, z);
                    break;
                }
            }
            int bi = Math.max(0, path.size() - (z < ZONES - 1 ? 26 : 1));
            boss.add(path.get(bi));
        }
        // Gates: big enough to reach the road on both sides
        for (int z = 0; z < ZONES - 1; z++) {
            int[] g = gate[z];
            int reachA = nearestRoad(img, g, z), reachB = nearestRoad(img, g, z + 1);
            int r = Math.max(13, Math.min(28, Math.max(reachA, reachB) + 4));
            disc(img, g[0], g[1], r, GATE, -2);
        }
        // Markers stay inside their zone (never over a wall)
        disc(img, startPoint[0], startPoint[1], 8, START, label[startPoint[0] + startPoint[1] * W]);
        for (int[] b : boss) {
            disc(img, b[0], b[1], 8, BOSS, label[b[0] + b[1] * W]);
        }

        BufferedImage out = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        out.setRGB(0, 0, W, H, img, 0, W);
        return out;
    }

    // ------------------------------------------------------------------ HELPERS

    private void blob(boolean[] land, int bx, int by, int r) {
        for (int y = by - r; y <= by + r; y++) {
            for (int x = bx - r; x <= bx + r; x++) {
                if (x >= 0 && y >= 0 && x < W && y < H && Math.hypot(x - bx, y - by) < r * (0.7 + 0.5 * noise(x / 9.0, y / 9.0, 7))) {
                    land[x + y * W] = true;
                }
            }
        }
    }

    /** Each zone keeps only its largest piece; other pieces join the neighbour they touch the most. */
    private void keepLargestParts() {
        for (int pass = 0; pass < 3; pass++) {
            int[] comp = new int[W * H];
            Arrays.fill(comp, -1);
            List<Integer> compLabel = new ArrayList<>(), compSize = new ArrayList<>();
            int[] queue = new int[W * H];
            for (int s = 0; s < W * H; s++) {
                if (label[s] < 0 || comp[s] >= 0) {
                    continue;
                }
                int id = compLabel.size();
                int head = 0, tail = 0;
                queue[tail++] = s;
                comp[s] = id;
                while (head < tail) {
                    int i = queue[head++];
                    int x = i % W, y = i / W;
                    int[] nb = {x > 0 ? i - 1 : -1, x < W - 1 ? i + 1 : -1, y > 0 ? i - W : -1, y < H - 1 ? i + W : -1};
                    for (int j : nb) {
                        if (j >= 0 && comp[j] < 0 && label[j] == label[s]) {
                            comp[j] = id;
                            queue[tail++] = j;
                        }
                    }
                }
                compLabel.add(label[s]);
                compSize.add(tail);
            }
            int[] biggest = new int[ZONES];
            Arrays.fill(biggest, -1);
            for (int c = 0; c < compLabel.size(); c++) {
                int z = compLabel.get(c);
                if (biggest[z] < 0 || compSize.get(c) > compSize.get(biggest[z])) {
                    biggest[z] = c;
                }
            }
            boolean changed = false;
            for (int c = 0; c < compLabel.size(); c++) {
                int z = compLabel.get(c);
                if (c == biggest[z]) {
                    continue;
                }
                int[] touch = new int[ZONES];
                for (int i = 0; i < W * H; i++) {
                    if (comp[i] != c) {
                        continue;
                    }
                    int x = i % W, y = i / W;
                    int[] nb = {x > 0 ? i - 1 : -1, x < W - 1 ? i + 1 : -1, y > 0 ? i - W : -1, y < H - 1 ? i + W : -1};
                    for (int j : nb) {
                        if (j >= 0 && label[j] >= 0 && label[j] != z) {
                            touch[label[j]]++;
                        }
                    }
                }
                int best = -1;
                for (int k = 0; k < ZONES; k++) {
                    if (touch[k] > 0 && (best < 0 || touch[k] > touch[best])) {
                        best = k;
                    }
                }
                for (int i = 0; i < W * H; i++) {
                    if (comp[i] == c) {
                        label[i] = best;   // -1 (sea) if it touches nothing: an islet
                    }
                }
                changed = true;
            }
            if (!changed) {
                return;
            }
        }
    }

    private List<Integer> borderPixels(int a, int b) {
        List<Integer> out = new ArrayList<>();
        for (int y = 1; y < H - 1; y++) {
            for (int x = 1; x < W - 1; x++) {
                int i = x + y * W;
                if (label[i] == a && (label[i + 1] == b || label[i - 1] == b || label[i + W] == b || label[i - W] == b)) {
                    out.add(i);
                }
            }
        }
        return out;
    }

    /** Distance of every land pixel to the closest pixel of another zone or the sea. */
    private void computeDepth() {
        Arrays.fill(depth, -1);
        int[] queue = new int[W * H];
        int head = 0, tail = 0;
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                int i = x + y * W;
                if (label[i] < 0) {
                    continue;
                }
                boolean edge = x == 0 || y == 0 || x == W - 1 || y == H - 1
                        || label[i - 1] != label[i] || label[i + 1] != label[i] || label[i - W] != label[i] || label[i + W] != label[i];
                if (edge) {
                    depth[i] = 0;
                    queue[tail++] = i;
                }
            }
        }
        while (head < tail) {
            int i = queue[head++];
            int x = i % W, y = i / W;
            int[] nb = {x > 0 ? i - 1 : -1, x < W - 1 ? i + 1 : -1, y > 0 ? i - W : -1, y < H - 1 ? i + W : -1};
            for (int j : nb) {
                if (j >= 0 && depth[j] < 0 && label[j] == label[i]) {
                    depth[j] = depth[i] + 1;
                    queue[tail++] = j;
                }
            }
        }
    }

    private int depthAround(int p, int z) {
        int x0 = p % W, y0 = p / W, best = 0;
        for (int dy = -20; dy <= 20; dy += 4) {
            for (int dx = -20; dx <= 20; dx += 4) {
                int x = x0 + dx, y = y0 + dy;
                if (x >= 0 && y >= 0 && x < W && y < H && label[x + y * W] == z) {
                    best = Math.max(best, depth[x + y * W]);
                }
            }
        }
        return best;
    }

    private boolean thirdZoneNear(int p, int a, int b) {
        int x0 = p % W, y0 = p / W;
        for (int dy = -30; dy <= 30; dy += 3) {
            for (int dx = -30; dx <= 30; dx += 3) {
                int x = x0 + dx, y = y0 + dy;
                if (x >= 0 && y >= 0 && x < W && y < H) {
                    int l = label[x + y * W];
                    if (l >= 0 && l != a && l != b) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private int deepPixel(int z, int minDepth) {
        for (int k = 0; k < 4000; k++) {
            int i = rnd.nextInt(W * H);
            if (label[i] == z && depth[i] >= minDepth) {
                return i;
            }
        }
        return -1;
    }

    private int deepestPixel(int z) {
        int best = -1;
        for (int i = 0; i < W * H; i++) {
            if (label[i] == z && (best < 0 || depth[i] > depth[best])) {
                best = i;
            }
        }
        return best;
    }

    private int farthestFrom(int z, int[] p) {
        List<int[]> any = route(z, p, null, 10);
        return any == null ? deepestPixel(z) : any.getLast()[0] + any.getLast()[1] * W;
    }

    /**
     * Shortest 8-neighbour path inside zone z keeping `margin` pixels from its border (except near the ends).
     * With a null target, returns the path to the farthest reachable pixel.
     */
    private final int[] rPrev = filled(W * H, -2);
    private final int[] rQueue = new int[W * H];

    private static int[] filled(int n, int v) {
        int[] a = new int[n];
        Arrays.fill(a, v);
        return a;
    }

    private final double[] rDist = new double[W * H];

    {
        Arrays.fill(rDist, Double.MAX_VALUE);
    }

    private List<int[]> route(int z, int[] from, int[] to, int margin) {
        // Dijkstra over a noise cost field: roads meander instead of running straight
        int[] prev = rPrev;
        double[] dist = rDist;
        List<Integer> touched = new ArrayList<>();
        PriorityQueue<double[]> pq = new PriorityQueue<>(Comparator.comparingDouble(o -> o[0]));
        int s = from[0] + from[1] * W;
        int goal = to == null ? -1 : to[0] + to[1] * W;
        dist[s] = 0;
        prev[s] = -1;
        touched.add(s);
        pq.add(new double[]{0, s});
        int far = s;
        while (!pq.isEmpty()) {
            double[] cur = pq.poll();
            int i = (int) cur[1];
            if (cur[0] > dist[i]) {
                continue;
            }
            if (i == goal) {
                break;
            }
            if (dist[i] > dist[far]) {
                far = i;
            }
            int x = i % W, y = i / W;
            for (int dy = -1; dy <= 1; dy++) {
                for (int dx = -1; dx <= 1; dx++) {
                    int xx = x + dx, yy = y + dy;
                    if ((dx == 0 && dy == 0) || xx < 1 || yy < 1 || xx >= W - 1 || yy >= H - 1) {
                        continue;
                    }
                    int j = xx + yy * W;
                    if (label[j] != z) {
                        continue;
                    }
                    boolean nearEnd = Math.hypot(xx - from[0], yy - from[1]) < 26 || (to != null && Math.hypot(xx - to[0], yy - to[1]) < 26);
                    if (depth[j] < margin && !nearEnd) {
                        continue;
                    }
                    double step = (dx != 0 && dy != 0 ? 1.414 : 1.0) * (1 + 2.5 * noise(xx / 38.0, yy / 38.0, 41 + z));
                    double nd = dist[i] + step;
                    if (nd < dist[j]) {
                        if (dist[j] == Double.MAX_VALUE) {
                            touched.add(j);
                        }
                        dist[j] = nd;
                        prev[j] = i;
                        pq.add(new double[]{nd, j});
                    }
                }
            }
        }
        int end = goal >= 0 ? goal : far;
        List<int[]> path = new ArrayList<>();
        boolean found = prev[end] != -2;
        if (found) {
            for (int i = end; i >= 0; i = prev[i]) {
                path.add(new int[]{i % W, i / W});
            }
        }
        for (int k : touched) {
            prev[k] = -2;
            dist[k] = Double.MAX_VALUE;
        }
        if (!found) {
            return null;
        }
        Collections.reverse(path);
        return smooth(path, z);
    }

    private List<int[]> smooth(List<int[]> path, int z) {
        List<int[]> out = new ArrayList<>();
        int k = 6;
        for (int i = 0; i < path.size(); i++) {
            double sx = 0, sy = 0;
            int c = 0;
            for (int j = Math.max(0, i - k); j <= Math.min(path.size() - 1, i + k); j++) {
                sx += path.get(j)[0];
                sy += path.get(j)[1];
                c++;
            }
            int x = (int) Math.round(sx / c), y = (int) Math.round(sy / c);
            out.add(label[x + y * W] == z ? new int[]{x, y} : path.get(i));
        }
        return out;
    }

    /**
     * Road from `from` to `to`: the direct meandering route, or a detour through one point when it is too short.
     * The candidate closest to the target length whose two halves do not overlap wins.
     */
    private List<int[]> bestRoad(int z, int[] from, int[] to) {
        List<int[]> direct = route(z, from, to, 14);
        if (direct == null) {
            return null;
        }
        List<int[]> best = direct;
        double bestErr = Math.abs(effectiveLength(direct) - ROAD_TARGET);
        for (int attempt = 0; attempt < 40 && bestErr > ROAD_TARGET * 0.08; attempt++) {
            int p = deepPixel(z, 24);
            if (p < 0) {
                break;
            }
            int[] via = {p % W, p / W};
            List<int[]> a = route(z, from, via, 14), b = route(z, via, to, 14);
            if (a == null || b == null) {
                continue;
            }
            List<int[]> path = new ArrayList<>(a);
            path.addAll(b);
            int eff = effectiveLength(path);
            if (eff < path.size() * 0.85) {
                continue;   // the two halves overlap: a tangle
            }
            double err = Math.abs(eff - ROAD_TARGET);
            if (err < bestErr) {
                bestErr = err;
                best = path;
            }
        }
        return best;
    }

    /** Road between a fixed end (gate) and a free end chosen so the road has the target length. */
    private List<int[]> roadFromFreeEnd(int z, int[] fixed, boolean freeIsStart) {
        List<int[]> best = null;
        double bestErr = Double.MAX_VALUE;
        for (int attempt = 0; attempt < 60; attempt++) {
            int p = deepPixel(z, 26);
            if (p < 0) {
                break;
            }
            int[] free = {p % W, p / W};
            List<int[]> path = freeIsStart ? route(z, free, fixed, 14) : route(z, fixed, free, 14);
            if (path == null) {
                continue;
            }
            double err = Math.abs(effectiveLength(path) - ROAD_TARGET);
            if (err < bestErr) {
                bestErr = err;
                best = path;
            }
        }
        return best;
    }

    /** Length of the shortest way from the first to the last point using only the path pixels (as the builder measures). */
    private int effectiveLength(List<int[]> path) {
        Set<Integer> set = new HashSet<>();
        for (int[] p : path) {
            set.add(p[0] + p[1] * W);
        }
        int s = path.getFirst()[0] + path.getFirst()[1] * W, goal = path.getLast()[0] + path.getLast()[1] * W;
        Map<Integer, Integer> dist = new HashMap<>();
        ArrayDeque<Integer> q = new ArrayDeque<>();
        dist.put(s, 0);
        q.add(s);
        while (!q.isEmpty()) {
            int i = q.poll();
            if (i == goal) {
                return dist.get(i);
            }
            int x = i % W, y = i / W;
            for (int dy = -1; dy <= 1; dy++) {
                for (int dx = -1; dx <= 1; dx++) {
                    int j = (x + dx) + (y + dy) * W;
                    if (set.contains(j) && !dist.containsKey(j)) {
                        dist.put(j, dist.get(i) + 1);
                        q.add(j);
                    }
                }
            }
        }
        return path.size();
    }

    /** Distance from a point to the closest road pixel of a zone (40 if none nearby). */
    private int nearestRoad(int[] img, int[] p, int zone) {
        int best = 40;
        for (int dy = -40; dy <= 40; dy++) {
            for (int dx = -40; dx <= 40; dx++) {
                int x = p[0] + dx, y = p[1] + dy;
                if (x >= 0 && y >= 0 && x < W && y < H && img[x + y * W] == ROAD && label[x + y * W] == zone) {
                    best = Math.min(best, (int) Math.ceil(Math.hypot(dx, dy)));
                }
            }
        }
        return best;
    }

    private void drawPath(int[] img, List<int[]> path, int radius, int color, int zone) {
        for (int[] p : path) {
            disc(img, p[0], p[1], radius, color, zone);
        }
    }

    /** Filled disc; zone >= 0 restricts it to that zone (and never over walls), -2 draws anywhere on land. */
    private void disc(int[] img, int cx, int cy, int r, int color, int zone) {
        for (int y = cy - r; y <= cy + r; y++) {
            for (int x = cx - r; x <= cx + r; x++) {
                if (x < 0 || y < 0 || x >= W || y >= H || (x - cx) * (x - cx) + (y - cy) * (y - cy) > r * r) {
                    continue;
                }
                int i = x + y * W;
                if (label[i] < 0) {
                    continue;
                }
                if (zone >= 0 && (label[i] != zone || img[i] == WALL)) {
                    continue;
                }
                img[i] = color;
            }
        }
    }

    private void lake(int[] img, int cx, int cy, int r, int zone) {
        for (int y = cy - r - 8; y <= cy + r + 8; y++) {
            for (int x = cx - r - 8; x <= cx + r + 8; x++) {
                if (x < 0 || y < 0 || x >= W || y >= H) {
                    continue;
                }
                int i = x + y * W;
                double d = Math.hypot(x - cx, y - cy) / (r * (0.75 + 0.5 * noise(x / 11.0, y / 11.0, 31)));
                if (d < 1 && label[i] == zone && depth[i] > 14 && img[i] != WALL) {
                    img[i] = SEA;
                    depth[i] = 0;   // roads keep away from it
                }
            }
        }
    }
}
