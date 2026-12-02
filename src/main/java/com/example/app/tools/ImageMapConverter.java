package com.example.app.tools;

import com.example.app.game.AdventureLayout;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.PrintWriter;
import java.util.*;

import static com.example.app.tile.Tiles.*;

/**
 * Dev tool: turns a color-coded map picture (for example drawn by an image AI) into a playable adventure map.
 *
 * <pre>
 *   java -cp build/classes/java/main com.example.app.tools.ImageMapConverter &lt;image.png&gt; &lt;out dir&gt; [cols] [seed]
 * </pre>
 *
 * The picture only gives the big shapes with flat colors (nearest color wins, anti-aliasing is fine):
 * <pre>
 *   meadow   #7CCB5A   zone 0 (start)        sea/lake #2F6FD6   water
 *   forest   #1F6B2A   zone 1                walls    #000000   cliffs between zones
 *   peaks    #8C8C8C   zone 2                gates    #FF8C00   gaps in the walls, opened by the zone boss
 *   den      #5A2E1E   zone 3 (final boss)   roads    #E8D29A   dirt roads
 *   start    #FFFFFF   optional dot          bosses   #FF0000   optional dots (one per zone)
 * </pre>
 * The converter then dresses each zone in the game's style (trees, pines, boulders, rocks, flowers, bones,
 * sandy shores), keeps roads and gates clear, places the start and the boss arenas (from the dots, or
 * automatically), makes sure every zone can be reached through its gate (it carves one if the picture has
 * none), and fills unreachable pockets. Output: {@code adventure}, {@code adventure.zones},
 * {@code adventure.layout}; two preview PNGs are written next to the picture ({@code <name>_preview.png}: the map,
 * {@code <name>_classes.png}: how the colors were read).
 */
public final class ImageMapConverter {

    // Classes of the picture
    private static final int MEADOW = 0, FOREST = 1, PEAKS = 2, DEN = 3, SEA = 4, WALLC = 5, GATEC = 6, ROADC = 7;
    private static final int START_MARK = 8, BOSS_MARK = 9;
    private static final int[] PALETTE = {0x7CCB5A, 0x1F6B2A, 0x8C8C8C, 0x5A2E1E, 0x2F6FD6, 0x000000, 0xFF8C00, 0xE8D29A, 0xFFFFFF, 0xFF0000};
    private static final String[] CLASS_NAMES = {"meadow", "forest", "peaks", "den", "water", "wall", "gate", "road", "start", "boss"};

    private final int cols, rows;
    private final int[] cls;         // terrain class per cell
    private final int[] zone;        // zone per cell (-1 = none)
    private final int[] ground, decor, obstacle;
    private final double[] startShare, bossShare;
    private final Random rnd;
    private final long seed;
    private final List<String> report = new ArrayList<>();

    private ImageMapConverter(int cols, int rows, long seed) {
        this.cols = cols;
        this.rows = rows;
        this.seed = seed;
        int n = cols * rows;
        cls = new int[n];
        zone = new int[n];
        ground = new int[n];
        decor = new int[n];
        obstacle = new int[n];
        startShare = new double[n];
        bossShare = new double[n];
        rnd = new Random(seed);
    }

    public static void main(String[] args) throws Exception {
        if (args.length < 2) {
            System.out.println("Usage: ImageMapConverter <image.png> <out dir> [cols=128] [seed=1]");
            return;
        }
        File imageFile = new File(args[0]).getAbsoluteFile();
        BufferedImage img = ImageIO.read(imageFile);
        String base = imageFile.getName().replaceFirst("\\.[^.]+$", "");
        File previewDir = imageFile.getParentFile();
        int cols = args.length > 2 ? Integer.parseInt(args[2]) : 128;
        int rows = Math.max(16, (int) Math.round(cols * img.getHeight() / (double) img.getWidth()));
        long seed = args.length > 3 ? Long.parseLong(args[3]) : 1;
        File out = new File(args[1]);
        out.mkdirs();

        ImageMapConverter c = new ImageMapConverter(cols, rows, seed);
        c.classify(img);
        c.writeClassPreview(new File(previewDir, base + "_classes.png"));
        c.build();
        c.write(out);
        File tiles = new File("src/main/resources/tiles");
        if (tiles.isDirectory()) {
            MapPreview.main(new String[]{new File(out, AdventureLayout.MAP).getPath(), tiles.getPath(),
                    new File(previewDir, base + "_preview.png").getPath(), "6"});
        }
        c.report.forEach(System.out::println);
        System.out.println("Map " + cols + "x" + rows + " written to " + out.getAbsolutePath());
    }

    private int idx(int c, int r) {
        return c + r * cols;
    }

    private boolean inside(int c, int r) {
        return c >= 0 && r >= 0 && c < cols && r < rows;
    }

    // ------------------------------------------------------------------ 1. CLASSIFY

    private static int nearestClass(int rgb) {
        int r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, b = rgb & 255;
        int best = 0;
        long bestD = Long.MAX_VALUE;
        for (int i = 0; i < PALETTE.length; i++) {
            int pr = (PALETTE[i] >> 16) & 255, pg = (PALETTE[i] >> 8) & 255, pb = PALETTE[i] & 255;
            long d = 2L * (r - pr) * (r - pr) + 4L * (g - pg) * (g - pg) + 3L * (b - pb) * (b - pb);
            if (d < bestD) {
                bestD = d;
                best = i;
            }
        }
        return best;
    }

    private void classify(BufferedImage img) {
        double cw = img.getWidth() / (double) cols, ch = img.getHeight() / (double) rows;
        int[] counts = new int[PALETTE.length];
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                Arrays.fill(counts, 0);
                int x0 = (int) (c * cw), x1 = Math.max(x0 + 1, (int) ((c + 1) * cw));
                int y0 = (int) (r * ch), y1 = Math.max(y0 + 1, (int) ((r + 1) * ch));
                int total = 0;
                for (int y = y0; y < Math.min(y1, img.getHeight()); y++) {
                    for (int x = x0; x < Math.min(x1, img.getWidth()); x++) {
                        counts[nearestClass(img.getRGB(x, y) & 0xFFFFFF)]++;
                        total++;
                    }
                }
                int i = idx(c, r);
                startShare[i] = counts[START_MARK] / (double) Math.max(1, total);
                bossShare[i] = counts[BOSS_MARK] / (double) Math.max(1, total);
                // Terrain = most frequent non-marker class; gates and walls win ties easily (thin lines)
                int best = MEADOW;
                double bestScore = -1;
                for (int k = 0; k < START_MARK; k++) {
                    double score = counts[k] * (k == GATEC ? 2.5 : (k == WALLC ? 1.6 : (k == ROADC ? 1.3 : 1.0)));
                    if (score > bestScore) {
                        bestScore = score;
                        best = k;
                    }
                }
                cls[i] = best;
            }
        }
        // The outer border of the map is always sea
        for (int c = 0; c < cols; c++) {
            cls[idx(c, 0)] = SEA;
            cls[idx(c, rows - 1)] = SEA;
        }
        for (int r = 0; r < rows; r++) {
            cls[idx(0, r)] = SEA;
            cls[idx(cols - 1, r)] = SEA;
        }
        int[] hist = new int[START_MARK];
        for (int v : cls) {
            hist[v]++;
        }
        StringBuilder sb = new StringBuilder("Cells per class:");
        for (int k = 0; k < hist.length; k++) {
            sb.append(' ').append(CLASS_NAMES[k]).append('=').append(hist[k]);
        }
        report.add(sb.toString());
    }

    // ------------------------------------------------------------------ 2. ZONES

    private void assignZones() {
        Arrays.fill(zone, -1);
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        for (int i = 0; i < cls.length; i++) {
            if (cls[i] <= DEN) {
                zone[i] = cls[i];
                queue.add(i);
            }
        }
        // Roads, water, walls and gates take the zone of the closest zone cell
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        while (!queue.isEmpty()) {
            int i = queue.poll();
            int c = i % cols, r = i / cols;
            for (int[] d : dirs) {
                int nc = c + d[0], nr = r + d[1];
                if (inside(nc, nr) && zone[idx(nc, nr)] < 0) {
                    zone[idx(nc, nr)] = zone[i];
                    queue.add(idx(nc, nr));
                }
            }
        }
        // A gate belongs to the lowest zone it touches: its boss opens it
        boolean[] seen = new boolean[cls.length];
        for (int i = 0; i < cls.length; i++) {
            if (cls[i] != GATEC || seen[i]) {
                continue;
            }
            List<Integer> comp = component(i, seen, GATEC);
            int[] touchCount = new int[4];
            for (int g : comp) {
                int gc = g % cols, gr = g / cols;
                for (int dr = -3; dr <= 3; dr++) {
                    for (int dc = -3; dc <= 3; dc++) {
                        int nc = gc + dc, nr = gr + dr;
                        if (inside(nc, nr) && cls[idx(nc, nr)] <= DEN) {
                            touchCount[cls[idx(nc, nr)]]++;
                        }
                    }
                }
            }
            // The two zones it touches the most are the ones it joins; the lower one owns it
            Integer[] order = {0, 1, 2, 3};
            Arrays.sort(order, (a, b) -> touchCount[b] - touchCount[a]);
            List<Integer> touching = new ArrayList<>();
            for (int k = 0; k < 2; k++) {
                if (touchCount[order[k]] > 0) {
                    touching.add(order[k]);
                }
            }
            Collections.sort(touching);
            int owner = touching.isEmpty() ? zone[i] : touching.getFirst();
            for (int g : comp) {
                zone[g] = owner;
            }
            report.add("Gate of " + comp.size() + " cells between zones " + touching + " -> opened by boss " + owner);
        }
    }

    private List<Integer> component(int start, boolean[] seen, int klass) {
        List<Integer> comp = new ArrayList<>();
        ArrayDeque<Integer> q = new ArrayDeque<>();
        q.add(start);
        seen[start] = true;
        while (!q.isEmpty()) {
            int i = q.poll();
            comp.add(i);
            int c = i % cols, r = i / cols;
            for (int dr = -1; dr <= 1; dr++) {
                for (int dc = -1; dc <= 1; dc++) {
                    int nc = c + dc, nr = r + dr;
                    if (inside(nc, nr) && !seen[idx(nc, nr)] && cls[idx(nc, nr)] == klass) {
                        seen[idx(nc, nr)] = true;
                        q.add(idx(nc, nr));
                    }
                }
            }
        }
        return comp;
    }

    // ------------------------------------------------------------------ 3. DRESS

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

    private double fractal(int c, int r, double scale, int salt) {
        return noise(c * scale, r * scale, salt) * 0.65 + noise(c * scale * 2.3, r * scale * 2.3, salt + 50) * 0.35;
    }

    private static int zoneGround(int z) {
        return switch (z) {
            case 0 -> GRASS;
            case 1 -> FOREST_GRASS;
            case 2 -> ROCK_FLOOR;
            default -> DEN_FLOOR;
        };
    }

    private int zoneObstacle(int z) {
        return switch (z) {
            case 0 -> TREE;
            case 1 -> rnd.nextDouble() < 0.65 ? PINE : TREE;
            case 2 -> BOULDER;
            default -> WALL;
        };
    }

    /** Distance (in cells, max 3) to the nearest cell of a class. */
    private int nearClass(int c, int r, int klass, int max) {
        for (int d = 0; d <= max; d++) {
            for (int dr = -d; dr <= d; dr++) {
                for (int dc = -d; dc <= d; dc++) {
                    if (Math.max(Math.abs(dr), Math.abs(dc)) != d) {
                        continue;
                    }
                    int nc = c + dc, nr = r + dr;
                    if (inside(nc, nr) && cls[idx(nc, nr)] == klass) {
                        return d;
                    }
                }
            }
        }
        return max + 1;
    }

    private void dress() {
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                int i = idx(c, r);
                int z = Math.max(0, zone[i]);
                ground[i] = zoneGround(z);
                decor[i] = EMPTY;
                obstacle[i] = EMPTY;
                switch (cls[i]) {
                    case SEA -> ground[i] = WATER;
                    case WALLC -> obstacle[i] = z <= 1 ? (z == 0 ? TREE : PINE) : WALL;
                    case GATEC -> {
                        ground[i] = ROAD;
                        obstacle[i] = GATE;
                    }
                    case ROADC -> ground[i] = ROAD;
                    default -> dressZoneCell(c, r, i, z);
                }
            }
        }
        // Shores: sand next to water in the meadow
        for (int r = 1; r < rows - 1; r++) {
            for (int c = 1; c < cols - 1; c++) {
                int i = idx(c, r);
                if (zone[i] == 0 && cls[i] == MEADOW && nearClass(c, r, SEA, 1) <= 1) {
                    ground[i] = SAND;
                    obstacle[i] = EMPTY;
                }
            }
        }
    }

    private void dressZoneCell(int c, int r, int i, int z) {
        // Keep roads and gates comfortable to walk
        if (nearClass(c, r, ROADC, 1) <= 1 || nearClass(c, r, GATEC, 2) <= 2) {
            return;
        }
        double n1 = fractal(c, r, 0.11, z);
        double n2 = fractal(c, r, 0.07, z + 10);
        double roll = rnd.nextDouble();
        switch (z) {
            case 0 -> {
                if (n1 > 0.66) {
                    obstacle[i] = TREE;
                } else if (roll < 0.06) {
                    decor[i] = FLOWERS;
                }
            }
            case 1 -> {
                if (n1 > 0.55) {
                    obstacle[i] = zoneObstacle(1);
                } else if (roll < 0.03) {
                    decor[i] = FLOWERS;
                }
            }
            case 2 -> {
                if (n2 > 0.70) {
                    ground[i] = EARTH;
                }
                if (n1 > 0.72) {
                    obstacle[i] = WALL;
                } else if (n1 > 0.60) {
                    obstacle[i] = BOULDER;
                }
            }
            default -> {
                if (n2 > 0.64) {
                    ground[i] = EARTH;
                }
                if (n1 > 0.63) {
                    obstacle[i] = WALL;
                } else if (roll < 0.03) {
                    decor[i] = BONES;
                }
            }
        }
    }

    // ------------------------------------------------------------------ 4. START, BOSSES, CONNECTIVITY

    private boolean gatesClosed;

    private boolean walkable(int i) {
        if (gatesClosed && obstacle[i] == GATE) {
            return false;
        }
        return (obstacle[i] == EMPTY || obstacle[i] == GATE) && ground[i] != WATER;
    }

    /** BFS distances through walkable cells (gates passable) from the sources. -1 = unreachable. */
    private int[] distances(Collection<Integer> sources) {
        int[] dist = new int[cls.length];
        Arrays.fill(dist, -1);
        ArrayDeque<Integer> q = new ArrayDeque<>();
        for (int s : sources) {
            dist[s] = 0;
            q.add(s);
        }
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        while (!q.isEmpty()) {
            int i = q.poll();
            int c = i % cols, r = i / cols;
            for (int[] d : dirs) {
                int nc = c + d[0], nr = r + d[1];
                if (inside(nc, nr)) {
                    int j = idx(nc, nr);
                    if (dist[j] < 0 && walkable(j)) {
                        dist[j] = dist[i] + 1;
                        q.add(j);
                    }
                }
            }
        }
        return dist;
    }

    private int[] markerCenter(double[] share, int wantedZone) {
        double sx = 0, sy = 0, sw = 0;
        for (int i = 0; i < share.length; i++) {
            if (share[i] > 0.12 && (wantedZone < 0 || zone[i] == wantedZone)) {
                sx += (i % cols) * share[i];
                sy += (i / cols) * share[i];
                sw += share[i];
            }
        }
        if (sw == 0) {
            return null;
        }
        return new int[]{(int) Math.round(sx / sw), (int) Math.round(sy / sw)};
    }

    private List<Integer> gateCells(int owner) {
        List<Integer> list = new ArrayList<>();
        for (int i = 0; i < cls.length; i++) {
            if (obstacle[i] == GATE && zone[i] == owner) {
                list.add(i);
            }
        }
        return list;
    }

    /** Cell of the zone, at the given distance from the sources, with the most free space around it. */
    private int roomiestAtDistance(int z, int[] dist, int wanted) {
        int best = -1;
        double bestScore = -1e9;
        for (int i = 0; i < cls.length; i++) {
            if (zone[i] != z || dist[i] < 0 || !walkable(i) || obstacle[i] == GATE) {
                continue;
            }
            int c = i % cols, r = i / cols;
            int free = 0;
            for (int dr = -4; dr <= 4; dr++) {
                for (int dc = -4; dc <= 4; dc++) {
                    if (inside(c + dc, r + dr) && cls[idx(c + dc, r + dr)] != WALLC && cls[idx(c + dc, r + dr)] != SEA) {
                        free++;
                    }
                }
            }
            double score = free - Math.abs(dist[i] - wanted) * 3.0;
            if (score > bestScore) {
                bestScore = score;
                best = i;
            }
        }
        return best;
    }

    private int[] start;
    private final int[][] bosses = new int[4][];

    private void clearCircle(int cc, int cr, int radius) {
        for (int r = cr - radius; r <= cr + radius; r++) {
            for (int c = cc - radius; c <= cc + radius; c++) {
                if (!inside(c, r) || c == 0 || r == 0 || c == cols - 1 || r == rows - 1) {
                    continue;
                }
                if ((c - cc) * (c - cc) + (r - cr) * (r - cr) > radius * radius) {
                    continue;
                }
                int i = idx(c, r);
                if (cls[i] == WALLC || cls[i] == GATEC) {
                    continue;
                }
                obstacle[i] = EMPTY;
                if (ground[i] == WATER) {
                    ground[i] = zoneGround(Math.max(0, zone[i]));
                }
            }
        }
    }

    private void placeStartAndBosses() {
        // Start: white dot, otherwise the meadow cell farthest from the meadow gate
        start = markerCenter(startShare, -1);
        if (start == null || !walkable(idx(start[0], start[1]))) {
            List<Integer> gates = gateCells(0);
            int[] dist = distances(gates.isEmpty() ? List.of(anyCell(0)) : gates);
            int best = anyCell(0), bestD = -1;
            for (int i = 0; i < cls.length; i++) {
                if (zone[i] == 0 && dist[i] > bestD && obstacle[i] == EMPTY) {
                    bestD = dist[i];
                    best = i;
                }
            }
            start = new int[]{best % cols, best / cols};
            report.add("Start: automatic " + Arrays.toString(start));
        } else {
            report.add("Start: from the white dot " + Arrays.toString(start));
        }
        clearCircle(start[0], start[1], 4);

        for (int z = 0; z < 4; z++) {
            int[] b = markerCenter(bossShare, z);
            if (b != null) {
                report.add("Boss " + z + ": from the red dot " + Arrays.toString(b));
            } else {
                List<Integer> gates = gateCells(z);
                int cell;
                if (!gates.isEmpty()) {
                    // In front of its own gate
                    cell = roomiestAtDistance(z, distances(gates), 7);
                } else {
                    // Final zone: far from where you enter it
                    List<Integer> entry = gateCells(z - 1 >= 0 ? z - 1 : 0);
                    int[] dist = distances(entry.isEmpty() ? List.of(anyCell(z)) : entry);
                    int far = 0;
                    for (int i = 0; i < cls.length; i++) {
                        if (zone[i] == z && dist[i] > far) {
                            far = dist[i];
                        }
                    }
                    cell = roomiestAtDistance(z, dist, far - 6);
                }
                if (cell < 0) {
                    cell = anyCell(z);
                }
                b = new int[]{cell % cols, cell / cols};
                report.add("Boss " + z + ": automatic " + Arrays.toString(b));
            }
            bosses[z] = b;
            clearCircle(b[0], b[1], 6);
        }
    }

    private int anyCell(int z) {
        for (int i = 0; i < cls.length; i++) {
            if (zone[i] == z && walkable(i)) {
                return i;
            }
        }
        return idx(cols / 2, rows / 2);
    }

    /** Every zone must be reachable from the start through gates: carve a gated passage when it is not. */
    private void ensureConnected() {
        for (int z = 0; z < 3; z++) {
            int[] dist = distances(List.of(idx(start[0], start[1])));
            boolean reached = false;
            for (int i = 0; i < cls.length; i++) {
                if (zone[i] == z + 1 && dist[i] >= 0 && cls[i] != WALLC) {
                    reached = true;
                    break;
                }
            }
            if (reached) {
                continue;
            }
            // Shortest passage (through anything) from the reachable part of zone z to zone z+1
            int[] prev = new int[cls.length];
            Arrays.fill(prev, -2);
            ArrayDeque<Integer> q = new ArrayDeque<>();
            for (int i = 0; i < cls.length; i++) {
                if (dist[i] >= 0 && zone[i] == z) {
                    prev[i] = -1;
                    q.add(i);
                }
            }
            int target = -1;
            int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            while (!q.isEmpty() && target < 0) {
                int i = q.poll();
                int c = i % cols, r = i / cols;
                for (int[] d : dirs) {
                    int nc = c + d[0], nr = r + d[1];
                    if (!inside(nc, nr) || nc == 0 || nr == 0 || nc == cols - 1 || nr == rows - 1) {
                        continue;
                    }
                    int j = idx(nc, nr);
                    if (prev[j] != -2) {
                        continue;
                    }
                    prev[j] = i;
                    if (zone[j] == z + 1 && cls[j] <= DEN) {
                        target = j;
                        break;
                    }
                    q.add(j);
                }
            }
            if (target < 0) {
                report.add("WARNING: zone " + (z + 1) + " cannot be connected");
                continue;
            }
            int carved = 0;
            for (int i = target; i >= 0 && prev[i] >= -1; i = prev[i]) {
                int c = i % cols, r = i / cols;
                for (int dr = -1; dr <= 1; dr++) {
                    for (int dc = -1; dc <= 1; dc++) {
                        if (!inside(c + dc, r + dr) || c + dc == 0 || r + dr == 0 || c + dc == cols - 1 || r + dr == rows - 1) {
                            continue;
                        }
                        int j = idx(c + dc, r + dr);
                        if (cls[j] == WALLC) {
                            cls[j] = GATEC;
                            zone[j] = z;
                            ground[j] = ROAD;
                            obstacle[j] = GATE;
                        } else if (obstacle[j] != GATE) {
                            obstacle[j] = EMPTY;
                            if (ground[j] == WATER) {
                                ground[j] = zoneGround(Math.max(0, zone[j]));
                            }
                        }
                    }
                }
                carved++;
                if (prev[i] == -1) {
                    break;
                }
            }
            report.add("Carved a gated passage of " + carved + " cells from zone " + z + " to zone " + (z + 1));
        }
        // Fill pockets that cannot be reached
        int[] dist = distances(List.of(idx(start[0], start[1])));
        int filled = 0;
        for (int i = 0; i < cls.length; i++) {
            if (dist[i] < 0 && walkable(i)) {
                obstacle[i] = zoneObstacle(Math.max(0, zone[i]));
                filled++;
            }
        }
        report.add("Filled " + filled + " unreachable cells");
    }

    private void build() {
        assignZones();
        dress();
        placeStartAndBosses();
        ensureConnected();
        int[] count = new int[4];
        for (int i = 0; i < cls.length; i++) {
            if (zone[i] >= 0 && walkable(i) && obstacle[i] != GATE) {
                count[zone[i]]++;
            }
        }
        report.add("Walkable cells per zone: " + Arrays.toString(count));
        // With every gate closed, only the meadow must be reachable (otherwise a wall has a hole)
        gatesClosed = true;
        int[] closed = distances(List.of(idx(start[0], start[1])));
        gatesClosed = false;
        boolean[] leak = new boolean[4];
        for (int i = 0; i < cls.length; i++) {
            if (closed[i] >= 0 && zone[i] > 0 && cls[i] <= DEN) {
                leak[zone[i]] = true;
            }
        }
        for (int z = 1; z < 4; z++) {
            if (leak[z]) {
                report.add("WARNING: zone " + z + " can be reached without opening a gate (hole in a wall?)");
            }
        }
    }

    // ------------------------------------------------------------------ 5. OUTPUT

    private void write(File dir) throws Exception {
        try (PrintWriter out = new PrintWriter(new File(dir, AdventureLayout.MAP), "UTF-8")) {
            for (int r = 0; r < rows; r++) {
                StringBuilder line = new StringBuilder();
                for (int c = 0; c < cols; c++) {
                    int i = idx(c, r);
                    if (c > 0) {
                        line.append(' ');
                    }
                    line.append(ground[i]).append(':').append(decor[i]).append(':').append(obstacle[i]);
                }
                out.println(line);
            }
        }
        try (PrintWriter out = new PrintWriter(new File(dir, AdventureLayout.MAP + ".zones"), "UTF-8")) {
            for (int r = 0; r < rows; r++) {
                StringBuilder line = new StringBuilder();
                for (int c = 0; c < cols; c++) {
                    int i = idx(c, r);
                    boolean none = zone[i] < 0 || cls[i] == SEA || cls[i] == WALLC;
                    line.append(none ? '.' : (char) ('0' + zone[i]));
                }
                out.println(line);
            }
        }
        try (PrintWriter out = new PrintWriter(new File(dir, AdventureLayout.MAP + ".layout"), "UTF-8")) {
            out.println("# Generated by ImageMapConverter");
            out.println("start=" + start[0] + "," + start[1]);
            for (int z = 0; z < 4; z++) {
                out.println("boss." + z + "=" + bosses[z][0] + "," + bosses[z][1]);
                out.println("name." + z + "=" + AdventureLayout.ZONE_NAMES[z]);
            }
        }
    }

    private void writeClassPreview(File file) throws Exception {
        int k = 4;
        BufferedImage img = new BufferedImage(cols * k, rows * k, BufferedImage.TYPE_INT_RGB);
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                int i = idx(c, r);
                int rgb = PALETTE[cls[i]];
                if (startShare[i] > 0.12) {
                    rgb = PALETTE[START_MARK];
                } else if (bossShare[i] > 0.12) {
                    rgb = PALETTE[BOSS_MARK];
                }
                for (int y = 0; y < k; y++) {
                    for (int x = 0; x < k; x++) {
                        img.setRGB(c * k + x, r * k + y, rgb);
                    }
                }
            }
        }
        ImageIO.write(img, "png", file);
    }
}
