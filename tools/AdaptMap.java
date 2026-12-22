import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;

/**
 * Turns Gemini's second world picture (docs/maps/gemini_world_v2.jpg) into a clean 10-zone world picture for the
 * world builder. Run from the project root:
 * <pre>  java tools/AdaptMap.java [input] [output]</pre>
 * Steps: snap to the palette, erase labels and specks, find the regions, merge two of them, recolour by route
 * order, rebuild walls, place route gates (magenta) and side gates (cyan), redraw the road from hand-picked
 * waypoints, place the start, boss and dragon dots. Prints the road length per zone and writes a debug picture.
 */
public class AdaptMap {

    static final int SEA = 0x2F6FD6, BLACK = 0, WHITE = 0xFFFFFF, MAGENTA = 0xFF00FF, CYAN = 0x00FFFF, YELLOW = 0xFFFF00, RED = 0xFF0000;
    static final int[] BIOME_RGB = {0x7CCB5A, 0x1F6B2A, 0x5E6B2E, 0xE6CF7A, 0xC8743A, 0x8C8C8C, 0xA9D6E5, 0x8E44AD, 0x4D4D57, 0x8B1E1E};

    // Snapped classes
    static final int C_SEA = -1, C_WALL = -2, C_ROAD = -3, C_GATE = -4, C_SIDE = -5, C_START = -6, C_BOSS = -7, C_FREE = -8;

    /** Label boxes to erase (x0, y0, x1, y1). */
    static final int[][] LABELS = {
            {275, 255, 405, 305}, {520, 235, 625, 280}, {725, 175, 850, 220}, {730, 400, 870, 445}, {435, 528, 580, 572},
            {120, 580, 260, 625}, {365, 607, 500, 635}, {415, 650, 490, 677}, {770, 610, 900, 655}, {143, 782, 290, 827},
            {705, 763, 870, 810},
    };

    /** Region seeds: letter, x, y, zone (1-based). */
    static final Object[][] SEEDS = {
            {"A", 200, 860, 1}, {"B", 180, 650, 2}, {"B2", 330, 450, 2}, {"C", 420, 710, 3}, {"C2", 530, 830, 3}, {"F", 520, 470, 4},
            {"E", 360, 340, 5}, {"G", 560, 190, 6}, {"D", 150, 260, 6}, {"H", 800, 250, 7}, {"I", 790, 470, 8},
            {"J", 820, 600, 9}, {"K", 860, 880, 10},
    };

    /** Pairs that touch but get no side gate (too close to another one). */
    static final Set<String> SKIP = Set.of("2-4");

    /** Preferred gate spots (Gemini's) per zone pair, "a-b" with a < b. */
    static final Map<String, int[]> GATE_HINT = new HashMap<>();

    static {
        GATE_HINT.put("1-2", new int[]{165, 720});
        GATE_HINT.put("2-3", new int[]{320, 600});
        GATE_HINT.put("3-4", new int[]{525, 620});
        GATE_HINT.put("4-5", new int[]{430, 455});
        GATE_HINT.put("5-6", new int[]{470, 283});
        GATE_HINT.put("6-7", new int[]{660, 185});
        GATE_HINT.put("7-8", new int[]{800, 375});
        GATE_HINT.put("8-9", new int[]{860, 468});
        GATE_HINT.put("9-10", new int[]{700, 715});
        GATE_HINT.put("1-3", new int[]{325, 755});
        GATE_HINT.put("2-6", new int[]{265, 390});
        GATE_HINT.put("4-6", new int[]{565, 418});
        GATE_HINT.put("6-8", new int[]{705, 410});
        GATE_HINT.put("4-9", new int[]{715, 575});
        GATE_HINT.put("3-9", new int[]{590, 718});
        GATE_HINT.put("4-8", new int[]{650, 530});
    }

    /** Road waypoints per zone (between the entry and the exit), and dead-end spurs. */
    static final int[][][] WAYPOINTS = new int[11][][];
    static final int[][][] SPURS = new int[11][][];

    static {
        WAYPOINTS[1] = new int[][]{{220, 870}, {270, 815}, {200, 780}};
        WAYPOINTS[2] = new int[][]{{150, 650}, {200, 580}, {270, 600}};
        WAYPOINTS[3] = new int[][]{{360, 670}, {430, 705}, {500, 685}};
        WAYPOINTS[4] = new int[][]{{600, 600}, {560, 520}, {480, 520}};
        WAYPOINTS[5] = new int[][]{{390, 420}, {330, 330}, {400, 300}};
        WAYPOINTS[6] = new int[][]{{540, 330}, {620, 300}, {600, 230}};
        WAYPOINTS[7] = new int[][]{{740, 280}};
        WAYPOINTS[8] = new int[][]{{710, 440}, {760, 490}};
        WAYPOINTS[9] = new int[][]{{850, 570}, {790, 625}, {740, 680}};
        WAYPOINTS[10] = new int[][]{{780, 790}, {850, 860}};
        for (int z = 1; z <= 10; z++) {
            SPURS[z] = new int[][]{};
        }
        SPURS[3] = new int[][]{{520, 840}};
        SPURS[6] = new int[][]{{480, 150}};
        SPURS[7] = new int[][]{{880, 130}};
        SPURS[8] = new int[][]{{920, 470}};
        SPURS[9] = new int[][]{{640, 830}};
    }

    static final int[] START = {130, 880};
    static final int[] DRAGON = {930, 930};

    static int w, h, n;
    static int[] cls;
    static int[] zone;     // 1..10, 0 none, -1 islet
    static int[] comp;     // each pixel's piece of land, -1 none
    static List<Integer> sizes;     // pixels of each piece
    /** Gates by zone pair "a-b": x, y, 1 on the route or 0 on the side; and their pixels. */
    static final Map<String, int[]> gates = new LinkedHashMap<>();
    static final Map<String, Set<Integer>> gatePx = new HashMap<>();
    static boolean[] road;
    static final List<int[]> bossDots = new ArrayList<>();

    public static void main(String[] args) throws Exception {
        String in = args.length > 0 ? args[0] : "docs/maps/gemini_world_v2.jpg";
        String out = args.length > 1 ? args[1] : "build/adapt/world_v2.png";
        BufferedImage img = ImageIO.read(new File(in));
        w = img.getWidth();
        h = img.getHeight();
        n = w * h;
        road = new boolean[n];
        readPicture(img);
        findRegions();
        rebuildWalls();
        placeGates();
        for (int z = 1; z < 10; z++) {
            if (!gates.containsKey(z + "-" + (z + 1))) {
                System.out.println("WARNING: no route gate between " + z + " and " + (z + 1));
            }
        }
        double total = 0;
        for (int z = 1; z <= 10; z++) {
            total += drawRoads(z);
        }
        System.out.printf("Total route road %.0f px%n", total);
        BufferedImage o = picture();
        new File(out).getAbsoluteFile().getParentFile().mkdirs();
        ImageIO.write(o, "png", new File(out));
        ImageIO.write(withGrid(o), "png", new File(out.replace(".png", "_grid.png")));
        ImageIO.write(withoutSideGates(o), "png", new File(out.replace(".png", "_legacy.png")));
        System.out.println("Wrote " + out);
    }

    // ------------------------------------------------------------------ 1. THE PICTURE, SNAPPED TO THE PALETTE

    static void readPicture(BufferedImage img) {
        int[] raw = new int[n];
        for (int i = 0; i < n; i++) {
            raw[i] = snap(img.getRGB(i % w, i / w) & 0xFFFFFF);
        }
        cls = majority(raw);
        for (int[] b : LABELS) {
            for (int y = b[1]; y <= b[3]; y++) {
                for (int x = b[0]; x <= b[2]; x++) {
                    int i = x + y * w;
                    if (cls[i] != C_SEA) {
                        cls[i] = C_FREE;
                    }
                }
            }
        }
        // Gates and dots become wall; roads and leftovers get the nearest biome
        for (int i = 0; i < n; i++) {
            if (cls[i] == C_GATE || cls[i] == C_SIDE || cls[i] == C_START || cls[i] == C_BOSS) {
                cls[i] = C_WALL;
            } else if (cls[i] == C_ROAD) {
                cls[i] = C_FREE;
            }
        }
        removeSpecks(300);
        fillFree();
        smoothColours(1500);
        bordersToWalls();
    }

    // ------------------------------------------------------------------ 2. REGIONS

    /** The zone of every pixel, from the hand-picked seeds; land without a seed is an islet. */
    static void findRegions() {
        comp = new int[n];
        Arrays.fill(comp, -1);
        sizes = components(comp);
        zone = new int[n];
        int[] compZone = new int[sizes.size()];
        for (Object[] s : SEEDS) {
            int c = comp[(int) s[1] + (int) s[2] * w];
            if (c < 0) {
                System.out.println("Seed " + s[0] + " is not on land");
                continue;
            }
            if (compZone[c] != 0 && compZone[c] != (int) s[3]) {
                System.out.println("Seed " + s[0] + " shares its region with zone " + compZone[c]);
            }
            compZone[c] = (int) s[3];
            System.out.println("Region " + s[0] + ": " + sizes.get(c) + " px -> zone " + s[3]);
        }
        for (int i = 0; i < n; i++) {
            if (comp[i] >= 0) {
                zone[i] = compZone[comp[i]] > 0 ? compZone[comp[i]] : -1;
            }
        }
        int islets = 0;
        for (int c = 0; c < sizes.size(); c++) {
            if (compZone[c] == 0) {
                islets++;
                if (sizes.get(c) > 3000) {
                    System.out.println("WARNING: unseeded region of " + sizes.get(c) + " px");
                }
            }
        }
        System.out.println(islets + " islets");
    }

    // ------------------------------------------------------------------ 3. WALLS

    /**
     * Every wall pixel joins the nearest land (merges C2/C and D/G on the way, drops the coast outline and Gemini's gate blocks),
     * then a 3 px wall wherever two zones (or a zone and an islet) touch.
     */
    static void rebuildWalls() {
        growOverWalls();
        joinCoastSpecks();
        for (int i = 0; i < n; i++) {
            if (zone[i] > 0) {
                cls[i] = zone[i] - 1;     // recolour by route order
            }
        }
        boolean[] wall = new boolean[n];
        for (int y = 1; y < h - 2; y++) {
            for (int x = 1; x < w - 2; x++) {
                int i = x + y * w;
                if (cls[i] >= 0 && (borders(i, i + 1) || borders(i, i + w))) {
                    for (int k = 0; k < 9; k++) {
                        wall[i + k % 3 - 1 + (k / 3 - 1) * w] = true;
                    }
                }
            }
        }
        for (int i = 0; i < n; i++) {
            if (wall[i] && cls[i] >= 0) {
                cls[i] = C_WALL;
                zone[i] = 0;
            }
        }
    }

    static boolean borders(int i, int j) {
        return cls[j] >= 0 && key(i, comp) != key(j, comp);
    }

    static void growOverWalls() {
        int[] q = new int[n];
        int head = 0, tail = 0;
        for (int i = 0; i < n; i++) {
            if (cls[i] >= 0) {
                q[tail++] = i;
            }
        }
        while (head < tail) {
            int i = q[head++];
            for (int j : nb4(i)) {
                if (j >= 0 && cls[j] == C_WALL) {
                    cls[j] = cls[i];
                    comp[j] = comp[i];
                    zone[j] = zone[i];
                    q[tail++] = j;
                }
            }
        }
    }

    /** Small islets that now touch a zone (bits of coast cut off by Gemini's outline) join it. */
    static void joinCoastSpecks() {
        Map<Integer, Integer> joins = new HashMap<>();
        for (int i = 0; i < n; i++) {
            if (zone[i] == -1 && sizes.get(comp[i]) < 3000) {
                for (int j : nb4(i)) {
                    if (j >= 0 && zone[j] > 0) {
                        joins.put(comp[i], zone[j]);
                    }
                }
            }
        }
        for (int i = 0; i < n; i++) {
            if (zone[i] == -1 && joins.containsKey(comp[i])) {
                zone[i] = joins.get(comp[i]);
            }
        }
        System.out.println(joins.size() + " coast specks joined their zone");
    }

    // ------------------------------------------------------------------ 4. GATES

    /** A gate in every wall two zones share, but the short ones, the dragon's and those of SKIP. */
    static void placeGates() {
        for (Map.Entry<String, List<Integer>> e : sharedWalls().entrySet()) {
            String pair = e.getKey();
            List<Integer> border = e.getValue();
            int a = zoneOf(pair, 0), b = zoneOf(pair, 1);
            boolean route = b == a + 1;
            System.out.printf("Shared wall %s: %d px%s%n", pair, border.size(), route ? " (route)" : "");
            if (border.size() < 60 || (b == 10 && !route) || SKIP.contains(pair)) {
                continue;
            }
            int[] hint = GATE_HINT.get(pair);
            double hx = hint != null ? hint[0] : border.stream().mapToDouble(i -> i % w).sum() / border.size();
            double hy = hint != null ? hint[1] : border.stream().mapToDouble(i -> i / w).sum() / border.size();
            int best = -1;
            double bd = 1e18;
            for (int i : border) {
                double d = Math.hypot(i % w - hx, i / w - hy);
                if (d < bd) {
                    bd = d;
                    best = i;
                }
            }
            gates.put(pair, new int[]{best % w, best / w, route ? 1 : 0});
            gatePx.put(pair, gatePixels(border, best, a, b));
            System.out.printf("  %s gate %s at %d,%d (hint %s, %.0f px away)%n", route ? "route" : "side", pair, best % w, best / w,
                    hint == null ? "none" : hint[0] + "," + hint[1], bd);
        }
    }

    /** The first (0) or second (1) zone of a pair "a-b". */
    static int zoneOf(String pair, int side) {
        return Integer.parseInt(pair.split("-")[side]);
    }

    /** The wall pixels between each pair of zones, away from the sea and from a third zone. */
    static Map<String, List<Integer>> sharedWalls() {
        Map<String, List<Integer>> shared = new TreeMap<>();
        for (int i = 0; i < n; i++) {
            if (cls[i] != C_WALL || nearSea(i, 2)) {
                continue;
            }
            Set<Integer> near = near(i, 6);
            near.remove(-1);
            if (near.size() == 2) {
                Iterator<Integer> it = near.iterator();
                int a = it.next(), b = it.next();
                shared.computeIfAbsent(Math.min(a, b) + "-" + Math.max(a, b), k -> new ArrayList<>()).add(i);
            }
        }
        return shared;
    }

    /**
     * The gate sticks out 2 px on both sides of the wall (like Gemini's blocks): once scaled, the builder's edge noise would
     * otherwise leave wall tiles in front of it and narrow the way through.
     */
    static Set<Integer> gatePixels(List<Integer> border, int best, int a, int b) {
        Set<Integer> px = new HashSet<>();
        for (int i : border) {
            if (inGate(i, best)) {
                px.add(i);
            }
        }
        Set<Integer> grown = new HashSet<>(px);
        for (int i : px) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dx = -2; dx <= 2; dx++) {
                    int j = i + dx + dy * w;
                    if ((zone[j] == a || zone[j] == b) && inGate(j, best)) {
                        grown.add(j);
                    }
                }
            }
        }
        return grown;
    }

    static boolean inGate(int i, int best) {
        return Math.hypot(i % w - best % w, i / w - best / w) <= 9;
    }

    // ------------------------------------------------------------------ 5. ROADS

    /** A zone's route road, its spurs, the branches to its side gates and its boss dot; the route road's length. */
    static double drawRoads(int z) {
        int[] from = z == 1 ? START : gates.get((z - 1) + "-" + z);
        int[] to = z == 10 ? DRAGON : gates.get(z + "-" + (z + 1));
        if (from == null || to == null) {
            return 0;
        }
        Set<Integer> extra = new HashSet<>();
        if (z > 1) {
            extra.addAll(gatePx.get((z - 1) + "-" + z));
        }
        if (z < 10) {
            extra.addAll(gatePx.get(z + "-" + (z + 1)));
        }
        double[] clear = clearance(z, extra);
        List<Integer> path = smooth(routeRoad(z, from, to, extra, clear), z, extra, clear);
        double len = length(path, z);
        paint(road, path, z, extra);
        double branches = 0;
        for (int[] s : SPURS[z]) {
            branches += drawBranch(z, extra, clear, s);
        }
        for (Map.Entry<String, int[]> g : gates.entrySet()) {
            boolean route = g.getValue()[2] == 1;
            if (!route && (zoneOf(g.getKey(), 0) == z || zoneOf(g.getKey(), 1) == z)) {
                Set<Integer> withGate = new HashSet<>(extra);
                withGate.addAll(gatePx.get(g.getKey()));
                branches += drawBranch(z, withGate, clearance(z, withGate), g.getValue());
            }
        }
        int dot = bossDot(path, z);
        bossDots.add(new int[]{dot % w, dot / w});
        System.out.printf("Zone %d: route road %.0f px, branches %.0f px%n", z, len, branches);
        return len;
    }

    /** From the entry to the exit by the zone's waypoints. */
    static List<Integer> routeRoad(int z, int[] from, int[] to, Set<Integer> extra, double[] clear) {
        List<int[]> pts = new ArrayList<>();
        pts.add(from);
        pts.addAll(Arrays.asList(WAYPOINTS[z]));
        pts.add(to);
        List<Integer> path = new ArrayList<>();
        for (int k = 0; k + 1 < pts.size(); k++) {
            List<Integer> seg = route(z, extra, clear, pts.get(k), pts.get(k + 1));
            if (seg == null) {
                System.out.println("WARNING: zone " + z + " no path " + Arrays.toString(pts.get(k)) + " -> "
                        + Arrays.toString(pts.get(k + 1)));
                continue;
            }
            path.addAll(seg);
        }
        return path;
    }

    /** A road from the ones already drawn to a point; its length, 0 without a way. */
    static double drawBranch(int z, Set<Integer> extra, double[] clear, int[] to) {
        List<Integer> seg = routeFromRoad(z, extra, clear, road, to);
        if (seg == null) {
            return 0;
        }
        seg = smooth(seg, z, extra, clear);
        paint(road, seg, z, extra);
        return length(seg, z);
    }

    /** On the road about 22 px before the exit (the dragon: at its end). */
    static int bossDot(List<Integer> path, int z) {
        double acc = 0;
        for (int k = path.size() - 1; k > 0; k--) {
            int p = path.get(k), before = path.get(k - 1);
            if (zone[p] == z) {
                acc += Math.hypot(p % w - before % w, p / w - before / w);
            }
            if (acc >= (z == 10 ? 0 : 22)) {
                return before;
            }
        }
        return 0;
    }

    // ------------------------------------------------------------------ 6. OUTPUT

    static BufferedImage picture() {
        BufferedImage o = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        for (int i = 0; i < n; i++) {
            int land = cls[i] == C_SEA ? SEA : cls[i] == C_WALL ? BLACK : BIOME_RGB[cls[i]];
            o.setRGB(i % w, i / w, road[i] ? WHITE : land);
        }
        for (Map.Entry<String, Set<Integer>> g : gatePx.entrySet()) {
            int rgb = gates.get(g.getKey())[2] == 1 ? MAGENTA : CYAN;
            for (int i : g.getValue()) {
                o.setRGB(i % w, i / w, rgb);
            }
        }
        dot(o, START, YELLOW);
        for (int[] d : bossDots) {
            dot(o, d, RED);
        }
        return o;
    }

    /** The debug picture: a grid with its coordinates. */
    static BufferedImage withGrid(BufferedImage o) {
        BufferedImage grid = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        java.awt.Graphics2D g2 = grid.createGraphics();
        g2.drawImage(o, 0, 0, null);
        g2.setColor(new java.awt.Color(255, 255, 255, 90));
        for (int k = 50; k < w; k += 50) {
            g2.drawLine(k, 0, k, h);
            g2.drawLine(0, k, w, k);
        }
        g2.setColor(java.awt.Color.WHITE);
        g2.setFont(new java.awt.Font("SansSerif", java.awt.Font.PLAIN, 10));
        for (int k = 100; k < w; k += 100) {
            g2.drawString("" + k, k + 2, 10);
            g2.drawString("" + k, 2, k - 2);
        }
        g2.dispose();
        return grid;
    }

    /** Variant for builders older than 3.6.0 (side gates read as walls). */
    static BufferedImage withoutSideGates(BufferedImage o) {
        BufferedImage legacy = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        for (int i = 0; i < n; i++) {
            int rgb = o.getRGB(i % w, i / w) & 0xFFFFFF;
            legacy.setRGB(i % w, i / w, rgb == CYAN ? BLACK : rgb);
        }
        return legacy;
    }

    static void dot(BufferedImage o, int[] p, int rgb) {
        for (int dy = -4; dy <= 4; dy++) {
            for (int dx = -4; dx <= 4; dx++) {
                if (dx * dx + dy * dy <= 16) {
                    o.setRGB(p[0] + dx, p[1] + dy, rgb);
                }
            }
        }
    }

    static int snap(int rgb) {
        int[] spec = {SEA, BLACK, WHITE, MAGENTA, CYAN, YELLOW, RED};
        int[] sc = {C_SEA, C_WALL, C_ROAD, C_GATE, C_SIDE, C_START, C_BOSS};
        long best = Long.MAX_VALUE;
        int c = C_SEA;
        for (int k = 0; k < spec.length; k++) {
            long d = dist2(rgb, spec[k]);
            if (d < best) {
                best = d;
                c = sc[k];
            }
        }
        for (int k = 0; k < BIOME_RGB.length; k++) {
            long d = dist2(rgb, BIOME_RGB[k]);
            if (d < best) {
                best = d;
                c = k;
            }
        }
        return c;
    }

    static long dist2(int a, int b) {
        int ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
        int br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
        return 2L * (ar - br) * (ar - br) + 4L * (ag - bg) * (ag - bg) + 3L * (ab - bb) * (ab - bb);
    }

    static int[] majority(int[] raw) {
        int[] out = raw.clone();
        Map<Integer, Integer> count = new HashMap<>();
        for (int y = 1; y < h - 1; y++) {
            for (int x = 1; x < w - 1; x++) {
                count.clear();
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        count.merge(raw[x + dx + (y + dy) * w], 1, Integer::sum);
                    }
                }
                int self = raw[x + y * w];
                if (count.get(self) >= 3) {
                    continue;
                }
                int best = self, bc = 0;
                for (Map.Entry<Integer, Integer> e : count.entrySet()) {
                    if (e.getValue() > bc) {
                        bc = e.getValue();
                        best = e.getKey();
                    }
                }
                out[x + y * w] = best;
            }
        }
        for (int x = 0; x < w; x++) {
            out[x] = C_SEA;
            out[x + (h - 1) * w] = C_SEA;
        }
        for (int y = 0; y < h; y++) {
            out[y * w] = C_SEA;
            out[w - 1 + y * w] = C_SEA;
        }
        return out;
    }

    static int[] nb4(int i) {
        int x = i % w, y = i / w;
        return new int[]{x > 0 ? i - 1 : -1, x < w - 1 ? i + 1 : -1, y > 0 ? i - w : -1, y < h - 1 ? i + w : -1};
    }

    /** Small black blobs (text, marks) that do not touch the sea become free. */
    static void removeSpecks(int min) {
        int n = w * h;
        boolean[] seen = new boolean[n];
        for (int s = 0; s < n; s++) {
            if (seen[s] || cls[s] != C_WALL) {
                continue;
            }
            List<Integer> blob = new ArrayList<>();
            ArrayDeque<Integer> q = new ArrayDeque<>();
            q.add(s);
            seen[s] = true;
            boolean sea = false;
            while (!q.isEmpty()) {
                int i = q.poll();
                blob.add(i);
                for (int j : nb4(i)) {
                    if (j < 0) {
                        continue;
                    }
                    if (cls[j] == C_SEA) {
                        sea = true;
                    }
                    if (!seen[j] && cls[j] == C_WALL) {
                        seen[j] = true;
                        q.add(j);
                    }
                }
            }
            if (blob.size() < min && !sea) {
                for (int i : blob) {
                    cls[i] = C_FREE;
                }
            }
        }
    }

    /** Free pixels take the biome of the nearest biome pixel (not through walls or sea). */
    static void fillFree() {
        int n = w * h;
        int[] q = new int[n];
        int head = 0, tail = 0;
        for (int i = 0; i < n; i++) {
            if (cls[i] >= 0) {
                q[tail++] = i;
            }
        }
        while (head < tail) {
            int i = q[head++];
            for (int j : nb4(i)) {
                if (j >= 0 && cls[j] == C_FREE) {
                    cls[j] = cls[i];
                    q[tail++] = j;
                }
            }
        }
        for (int i = 0; i < n; i++) {
            if (cls[i] == C_FREE) {
                cls[i] = C_WALL;
            }
        }
    }

    /** Colour areas smaller than min take the colour of the nearest big area. */
    static void smoothColours(int min) {
        int n = w * h;
        int[] area = new int[n];
        Arrays.fill(area, -1);
        List<Integer> sz = new ArrayList<>();
        int[] q = new int[n];
        for (int s = 0; s < n; s++) {
            if (area[s] >= 0 || cls[s] < 0) {
                continue;
            }
            int id = sz.size(), head = 0, tail = 0;
            q[tail++] = s;
            area[s] = id;
            while (head < tail) {
                int i = q[head++];
                for (int j : nb4(i)) {
                    if (j >= 0 && area[j] < 0 && cls[j] == cls[s]) {
                        area[j] = id;
                        q[tail++] = j;
                    }
                }
            }
            sz.add(tail);
        }
        boolean[] done = new boolean[n];
        int head = 0, tail = 0;
        for (int i = 0; i < n; i++) {
            if (cls[i] >= 0 && sz.get(area[i]) >= min) {
                done[i] = true;
                q[tail++] = i;
            }
        }
        while (head < tail) {
            int i = q[head++];
            for (int j : nb4(i)) {
                if (j >= 0 && !done[j] && cls[j] >= 0) {
                    done[j] = true;
                    cls[j] = cls[i];
                    q[tail++] = j;
                }
            }
        }
    }

    /** Where two land colours touch, a wall 3 px thick. */
    static void bordersToWalls() {
        int n = w * h;
        boolean[] wall = new boolean[n];
        for (int y = 0; y < h - 1; y++) {
            for (int x = 0; x < w - 1; x++) {
                int i = x + y * w;
                if (cls[i] < 0) {
                    continue;
                }
                for (int j : new int[]{i + 1, i + w}) {
                    if (cls[j] >= 0 && cls[j] != cls[i]) {
                        for (int dy = -1; dy <= 1; dy++) {
                            for (int dx = -1; dx <= 1; dx++) {
                                wall[Math.max(0, Math.min(n - 1, i + dx + dy * w))] = true;
                            }
                        }
                    }
                }
            }
        }
        for (int i = 0; i < n; i++) {
            if (wall[i] && cls[i] >= 0) {
                cls[i] = C_WALL;
            }
        }
    }

    static List<Integer> components(int[] comp) {
        int n = w * h;
        List<Integer> sizes = new ArrayList<>();
        int[] q = new int[n];
        for (int s = 0; s < n; s++) {
            if (comp[s] >= 0 || cls[s] < 0) {
                continue;
            }
            int id = sizes.size(), head = 0, tail = 0;
            q[tail++] = s;
            comp[s] = id;
            while (head < tail) {
                int i = q[head++];
                for (int j : nb4(i)) {
                    if (j >= 0 && comp[j] < 0 && cls[j] >= 0) {
                        comp[j] = id;
                        q[tail++] = j;
                    }
                }
            }
            sizes.add(tail);
        }
        return sizes;
    }

    static int key(int i, int[] comp) {
        return zone[i] > 0 ? zone[i] : 1000 + comp[i];
    }

    /**
     * Rounds a pixel path: each point moves towards the middle of its neighbours (many passes, with a wide window)
     * as long as it stays on allowed land with some clearance. Ends stay. Returned as a dense pixel path again.
     */
    static List<Integer> smooth(List<Integer> path, int z, Set<Integer> extra, double[] clear) {
        int m = path.size();
        if (m < 5) {
            return path;
        }
        double[] xs = new double[m], ys = new double[m];
        for (int k = 0; k < m; k++) {
            xs[k] = path.get(k) % w;
            ys[k] = path.get(k) / w;
        }
        int win = 6;
        for (int pass = 0; pass < 60; pass++) {
            double[] nx = xs.clone(), ny = ys.clone();
            for (int k = win; k < m - win; k++) {
                double sx = 0, sy = 0;
                for (int o = -win; o <= win; o++) {
                    sx += xs[k + o];
                    sy += ys[k + o];
                }
                double tx = sx / (2 * win + 1), ty = sy / (2 * win + 1);
                int ti = (int) Math.round(tx) + (int) Math.round(ty) * w;
                if (allowed(ti, z, extra) && clear[ti] >= 3) {
                    nx[k] = tx;
                    ny[k] = ty;
                }
            }
            xs = nx;
            ys = ny;
        }
        List<Integer> out = new ArrayList<>();
        for (int k = 0; k + 1 < m; k++) {
            double d = Math.hypot(xs[k + 1] - xs[k], ys[k + 1] - ys[k]);
            int steps = Math.max(1, (int) Math.ceil(d * 2));
            for (int s = 0; s < steps; s++) {
                double t = s / (double) steps;
                int p = (int) Math.round(xs[k] + (xs[k + 1] - xs[k]) * t) + (int) Math.round(ys[k] + (ys[k + 1] - ys[k]) * t) * w;
                if (out.isEmpty() || out.get(out.size() - 1) != p) {
                    out.add(p);
                }
            }
        }
        out.add(path.get(m - 1));
        return out;
    }

    static Set<Integer> near(int i, int r) {
        Set<Integer> s = new TreeSet<>();
        int x0 = i % w, y0 = i / w;
        for (int dy = -r; dy <= r; dy++) {
            for (int dx = -r; dx <= r; dx++) {
                int x = x0 + dx, y = y0 + dy;
                if (x >= 0 && y >= 0 && x < w && y < h && dx * dx + dy * dy <= r * r) {
                    int z = zone[x + y * w];
                    if (z != 0) {
                        s.add(z);
                    }
                }
            }
        }
        return s;
    }

    static boolean nearSea(int i, int r) {
        int x0 = i % w, y0 = i / w;
        for (int dy = -r; dy <= r; dy++) {
            for (int dx = -r; dx <= r; dx++) {
                int x = x0 + dx, y = y0 + dy;
                if (x >= 0 && y >= 0 && x < w && y < h && cls[x + y * w] == C_SEA) {
                    return true;
                }
            }
        }
        return false;
    }

    static boolean allowed(int i, int z, Set<Integer> extra) {
        return (zone[i] == z && cls[i] >= 0) || extra.contains(i);
    }

    /** Distance (px) to the nearest pixel the road may not use. */
    static double[] clearance(int z, Set<Integer> extra) {
        int n = w * h;
        double[] d = new double[n];
        int[] q = new int[n];
        int head = 0, tail = 0;
        for (int i = 0; i < n; i++) {
            if (allowed(i, z, extra)) {
                d[i] = -1;
            } else {
                q[tail++] = i;
            }
        }
        while (head < tail) {
            int i = q[head++];
            for (int j : nb4(i)) {
                if (j >= 0 && d[j] < 0) {
                    d[j] = d[i] + 1;
                    q[tail++] = j;
                }
            }
        }
        for (int i : extra) {
            d[i] = Math.max(d[i], 4);    // gates are narrow: do not avoid them
        }
        return d;
    }

    static double cost(double clear) {
        return 1 + 30.0 / (clear * clear);
    }

    static List<Integer> route(int z, Set<Integer> extra, double[] clear, int[] a, int[] b) {
        int s = nearestAllowed(a, z, extra), t = nearestAllowed(b, z, extra);
        return dijkstra(z, extra, clear, Set.of(s), t);
    }

    static List<Integer> routeFromRoad(int z, Set<Integer> extra, double[] clear, boolean[] road, int[] b) {
        Set<Integer> src = new HashSet<>();
        for (int i = 0; i < w * h; i++) {
            if (road[i] && zone[i] == z) {
                src.add(i);
            }
        }
        if (src.isEmpty()) {
            return null;
        }
        return dijkstra(z, extra, clear, src, nearestAllowed(b, z, extra));
    }

    static int nearestAllowed(int[] p, int z, Set<Integer> extra) {
        for (int r = 0; r < 60; r++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dx = -r; dx <= r; dx++) {
                    int x = p[0] + dx, y = p[1] + dy;
                    if (x >= 0 && y >= 0 && x < w && y < h && allowed(x + y * w, z, extra)) {
                        return x + y * w;
                    }
                }
            }
        }
        throw new IllegalStateException("nothing near " + Arrays.toString(p) + " in zone " + z);
    }

    static List<Integer> dijkstra(int z, Set<Integer> extra, double[] clear, Set<Integer> src, int t) {
        int n = w * h;
        double[] dist = new double[n];
        Arrays.fill(dist, Double.MAX_VALUE);
        int[] prev = new int[n];
        PriorityQueue<double[]> pq = new PriorityQueue<>(Comparator.comparingDouble(a -> a[0]));
        for (int s : src) {
            dist[s] = 0;
            prev[s] = -1;
            pq.add(new double[]{0, s});
        }
        while (!pq.isEmpty()) {
            double[] cur = pq.poll();
            int i = (int) cur[1];
            if (cur[0] > dist[i]) {
                continue;
            }
            if (i == t) {
                break;
            }
            int x = i % w, y = i / w;
            for (int dy = -1; dy <= 1; dy++) {
                for (int dx = -1; dx <= 1; dx++) {
                    int xx = x + dx, yy = y + dy;
                    if ((dx == 0 && dy == 0) || xx < 0 || yy < 0 || xx >= w || yy >= h) {
                        continue;
                    }
                    int j = xx + yy * w;
                    if (!allowed(j, z, extra)) {
                        continue;
                    }
                    double nd = dist[i] + Math.hypot(dx, dy) * cost(clear[j]);
                    if (nd < dist[j]) {
                        dist[j] = nd;
                        prev[j] = i;
                        pq.add(new double[]{nd, j});
                    }
                }
            }
        }
        if (dist[t] == Double.MAX_VALUE) {
            return null;
        }
        LinkedList<Integer> path = new LinkedList<>();
        for (int i = t; i >= 0; i = prev[i]) {
            path.addFirst(i);
        }
        return path;
    }

    static double length(List<Integer> path, int z) {
        double len = 0;
        for (int k = 1; k < path.size(); k++) {
            int p = path.get(k), q = path.get(k - 1);
            if (zone[p] == z) {
                len += Math.hypot(p % w - q % w, p / w - q / w);
            }
        }
        return len;
    }

    static void paint(boolean[] road, List<Integer> path, int z, Set<Integer> extra) {
        for (int p : path) {
            int x0 = p % w, y0 = p / w;
            for (int dy = -2; dy <= 2; dy++) {
                for (int dx = -2; dx <= 2; dx++) {
                    int x = x0 + dx, y = y0 + dy;
                    if (dx * dx + dy * dy <= 5 && x >= 0 && y >= 0 && x < w && y < h && zone[x + y * w] == z && cls[x + y * w] >= 0) {
                        road[x + y * w] = true;
                    }
                }
            }
        }
    }
}
