package com.example.app.world;

import com.example.app.tile.TileRegistry;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

import static com.example.app.tile.Tiles.*;

/**
 * Turns a flat color-coded picture into a huge streamed world (used by the game on first launch and by
 * the dev command {@code main}). Colors of the picture:
 * <pre>
 *   sea / lakes #2F6FD6   walls #000000   gates #FF00FF   side gates #00FFFF   road #FFFFFF   start #FFFF00   bosses #FF0000
 *   biomes: meadow #7CCB5A, forest #1F6B2A, swamp #5E6B2E, dunes #E6CF7A, canyon #C8743A, peaks #8C8C8C,
 *           tundra #A9D6E5, grotto #8E44AD, ash #4D4D57, dragon lair #8B1E1E
 * </pre>
 * Zones are the land areas separated by walls (their color only picks the biome). Their order is the
 * order of the gates from the start; the last one is the final (dragon) zone. The map is scaled so that
 * the road of a zone, from its entry gate to its exit gate, is about {@link #TARGET_ROAD_TILES} tiles
 * (2 minutes of running). Walls are thinned to ridges, roads re-drawn 3 tiles wide along their centerline,
 * every zone is dressed in its biome style, then connectivity is checked (and fixed when needed).
 */
public final class WorldBuilder {

    /** Bump when the builder changes: cached worlds are rebuilt. */
    public static final int VERSION = 9;
    /**
     * Last builder version that changed the layout (tiles, zones, gates). Saves keep their explored map and side
     * gates while it stays the same (4 only added the merchant roosts, 5 cleared the islets, 6 added the mini boss
     * lairs, 7 the elite spots, 8 moved them further from the road and 9 thinned the forest, so it is still 3).
     */
    public static final int LAYOUT_VERSION = 3;
    public static final double TARGET_ROAD_TILES = 540;
    public static final int MAX_TILES = 2800;
    public static final int MAX_ZONES = 16;

    /** Progress callback (0..1). */
    public interface Progress {
        void step(String what, double fraction);
    }

    // Picture classes
    private static final byte SEA = 0, WALL = 1, GATE = 2, ROAD = 3, START = 4, BOSS = 5, LAND = 6;
    private static final int[] SPECIAL_RGB = {0x2F6FD6, 0x000000, 0xFF00FF, 0xFFFFFF, 0xFFFF00, 0xFF0000};
    private static final int SIDE_RGB = 0x00FFFF;

    public static final String[] BIOMES = {"meadow", "forest", "swamp", "dunes", "canyon", "peaks", "tundra", "grotto", "ash", "lair"};
    public static final int[] BIOME_RGB = {0x7CCB5A, 0x1F6B2A, 0x5E6B2E, 0xE6CF7A, 0xC8743A, 0x8C8C8C, 0xA9D6E5, 0x8E44AD, 0x4D4D57, 0x8B1E1E};
    public static final String[] BIOME_NAMES = {"Whisper Meadow", "Thornwood Forest", "Mirefen Swamp", "Sunscorch Dunes",
            "Redrock Canyon", "Howling Peaks", "Frostveil Tundra", "Glimmer Grotto", "Ashen Wastes", "Dragon's Maw"};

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
            new Biome(ROCK_FLOOR, SNOW, 0.76, BOULDER, 0.60, WALL, 0.72, PEBBLES, 0.03, 0, 0, WALL, WATER, 0, 0, 2),
            new Biome(SNOW, ICE_FLOOR, 0.68, SNOW_PINE, 0.60, ICE_ROCK, 0.72, PEBBLES, 0.01, 0, 0, ICE_ROCK, ICE_FLOOR, 0, 0, 2),
            new Biome(MOSS, ROCK_FLOOR, 0.72, MUSHROOM, 0.62, CRYSTAL, 0.72, GLOW_SHROOM, 0.06, PEBBLES, 0.01, CRYSTAL, WATER, 0, 0, 2),
            new Biome(ASH, SCORCHED, 0.66, OBSIDIAN, 0.66, BASALT, 0.80, PEBBLES, 0.03, BONES, 0.01, BASALT, LAVA, 0, LAVA, 0.78),
            new Biome(SCORCHED, ASH, 0.60, BASALT, 0.64, OBSIDIAN, 0.78, BONES, 0.04, PEBBLES, 0.02, BASALT, LAVA, 0, LAVA, 0.74),
    };

    private final List<String> report;
    private final Progress progress;
    private final long seed = 20261202L;
    private final Random rnd = new Random(seed);

    // Picture level
    private int pw, ph;
    private byte[] pcls;
    private byte[] pbiome;
    private int[] pcomp;          // land component id, -1 = none
    private int[] pgate;          // gate component id, -1 = none
    private int[] pnear;          // nearest land component (for walls, gates, lakes)
    private boolean[] pskel;      // road centerline
    private boolean[] pocean;     // sea connected to the picture border
    private int[] zoneOfComp;
    private int zones;
    private int[] zoneBiome;
    private int[] gateOwner;      // per gate component
    private boolean[] pside;      // picture pixel drawn in the side gate color (cyan)
    private boolean[] gateSide;   // per gate component: a side gate
    private int[] gateId;         // per gate component: id of the gate in the world (route = owner zone)
    private final List<int[]> sidePairs = new ArrayList<>();   // per side gate id - (zones - 1): {a, b}
    private int[] isletBiome;     // per land component: biome of an islet (no zone), -1 otherwise
    private int[] tgate;          // per tile: gate id, -1 none
    private final List<double[]> bossDots = new ArrayList<>();
    private double[] startDot;

    // Map level
    private double scale;
    private int cols, rows;
    private byte[] tcls, tzone, tbiome, ground, decor, obstacle;
    private boolean[] road;
    /** Tiles whose tree or rock comes from the biome (its noise in dressLand, or a filled pocket): the only ones thinForest may cut. */
    private boolean[] grown;

    private WorldBuilder(Progress progress, List<String> report) {
        this.progress = progress == null ? (w, f) -> { } : progress;
        this.report = report;
    }

    // ================================================================== ENTRY POINTS

    public static WorldInfo build(BufferedImage picture, Path dir, String sourceHash, Progress progress, List<String> report) throws IOException {
        return build(picture, dir, sourceHash, sourceHash, progress, report);
    }

    /** Build a world; layoutHash identifies its layout for the saves (see {@link #LAYOUT_VERSION}). */
    public static WorldInfo build(BufferedImage picture, Path dir, String sourceHash, String layoutHash, Progress progress,
                                  List<String> report) throws IOException {
        WorldBuilder b = new WorldBuilder(progress, report);
        b.layoutHash = layoutHash;
        return b.run(picture, dir, sourceHash);
    }

    private String layoutHash;

    /** Dev command: build a world from a picture into a folder, with a preview and a report. */
    public static void main(String[] args) throws Exception {
        if (args.length < 2) {
            System.out.println("Usage: WorldBuilder <picture.png> <out dir>");
            return;
        }
        File pic = new File(args[0]).getAbsoluteFile();
        List<String> rep = new ArrayList<>();
        WorldInfo info = build(ImageIO.read(pic), Path.of(args[1]), "dev", (w, f) -> System.out.printf("  %3.0f%% %s%n", f * 100, w), rep);
        rep.forEach(System.out::println);
        File preview = new File(pic.getParentFile(), pic.getName().replaceFirst("\\.[^.]+$", "") + "_world.png");
        Files.copy(info.dir.resolve("overview.png"), preview.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        System.out.println("World " + info.cols + "x" + info.rows + ", " + info.zones + " zones -> " + info.dir + " (preview " + preview + ")");
    }

    private WorldInfo run(BufferedImage img, Path dir, String sourceHash) throws IOException {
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
            BufferedImage dbg = new BufferedImage(pw, ph, BufferedImage.TYPE_INT_RGB);
            int[] colors = {0x2F6FD6, 0x000000, 0xFF00FF, 0xFFFFFF, 0xFFFF00, 0xFF0000, 0x50A050};
            for (int i = 0; i < pw * ph; i++) {
                dbg.setRGB(i % pw, i / pw, pskel[i] ? 0xFF0000 : colors[pcls[i]]);
            }
            ImageIO.write(dbg, "png", dir.resolveSibling("debug_skeleton.png").toFile());
            // Zones in color, and the road drawn in each one (whatever the gate order)
            BufferedImage zimg = new BufferedImage(pw, ph, BufferedImage.TYPE_INT_RGB);
            double[] roadLen = new double[zones], cx = new double[zones], cy = new double[zones];
            int[] area = new int[zones];
            for (int i = 0; i < pw * ph; i++) {
                int z = pcomp[i] >= 0 ? zoneOfComp[pcomp[i]] : -1;
                int rgb = pcls[i] == SEA ? 0x2F6FD6 : z < 0 ? 0x000000 : BIOME_RGB[(z * 3) % BIOME_RGB.length] ^ (z >= BIOME_RGB.length ? 0x303030 : 0);
                zimg.setRGB(i % pw, i / pw, pskel[i] ? 0xFFFFFF : rgb);
                if (z >= 0) {
                    area[z]++;
                    cx[z] += i % pw;
                    cy[z] += i / pw;
                    if (pskel[i]) {
                        roadLen[z] += 1.1;     // centerline pixels, diagonal steps included
                    }
                }
            }
            ImageIO.write(zimg, "png", dir.resolveSibling("debug_zones.png").toFile());
            for (int z = 0; z < zones; z++) {
                report.add(String.format("  debug zone %d: center %.0f,%.0f, area %d px, road drawn %.0f px",
                        z + 1, cx[z] / Math.max(1, area[z]), cy[z] / Math.max(1, area[z]), area[z], roadLen[z]));
            }
        }
        computeScale();
        progress.step("Shaping the walls", 0.22);
        thinWalls();
        progress.step("Drawing the land", 0.30);
        sampleMap();
        progress.step("Building the roads", 0.45);
        drawRoads();
        progress.step("Growing forests and rocks", 0.55);
        dress();
        progress.step("Placing the bosses", 0.70);
        WorldInfo info = new WorldInfo(dir);
        placeStartAndBosses(info);
        progress.step("Checking every path", 0.78);
        ensureConnected(info);
        progress.step("Writing the world", 0.88);
        info.sourceHash = sourceHash;
        info.layoutHash = layoutHash == null ? sourceHash : layoutHash;
        info.cols = cols;
        info.rows = rows;
        finishGates(info);
        placeRoosts(info);
        placeLairs(info);
        placeEliteSpots(info);
        writeRoadWaypoints(info);
        thinForest(info);
        reportCover();
        WorldStore.save(info, ground, decor, obstacle, tzone);
        progress.step("Done", 1.0);
        return info;
    }

    private int pidx(int x, int y) {
        return x + y * pw;
    }

    private int idx(int c, int r) {
        return c + r * cols;
    }

    // ================================================================== 1. CLASSIFY

    private static long dist2(int a, int b) {
        int ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
        int br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
        return 2L * (ar - br) * (ar - br) + 4L * (ag - bg) * (ag - bg) + 3L * (ab - bb) * (ab - bb);
    }

    private void classify(BufferedImage img) {
        pw = img.getWidth();
        ph = img.getHeight();
        int n = pw * ph;
        pcls = new byte[n];
        pbiome = new byte[n];
        byte[] raw = new byte[n];
        pside = new boolean[n];
        for (int y = 0; y < ph; y++) {
            for (int x = 0; x < pw; x++) {
                int rgb = img.getRGB(x, y) & 0xFFFFFF;
                long best = Long.MAX_VALUE;
                int cls = LAND, biome = 0;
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
                int i = pidx(x, y);
                if (dist2(rgb, SIDE_RGB) < best) {
                    cls = GATE;     // side gate: a gate, flagged below
                    pside[i] = true;
                }
                raw[i] = (byte) cls;
                pbiome[i] = (byte) biome;
            }
        }
        // Markers are small: collect them before cleaning
        List<Integer> startPx = new ArrayList<>(), bossPx = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            if (raw[i] == START) {
                startPx.add(i);
            } else if (raw[i] == BOSS) {
                bossPx.add(i);
            }
        }
        // Majority filter against anti-aliasing. Markers do not vote: a marker pixel takes the majority of what
        // surrounds it (7x7), so a dot touching a wall never opens a passage through it.
        int[] count = new int[7];
        for (int y = 0; y < ph; y++) {
            for (int x = 0; x < pw; x++) {
                Arrays.fill(count, 0);
                int self = raw[pidx(x, y)];
                boolean marker = self == START || self == BOSS;
                int rad = marker ? 3 : 1;
                for (int dy = -rad; dy <= rad; dy++) {
                    for (int dx = -rad; dx <= rad; dx++) {
                        int xx = Math.max(0, Math.min(pw - 1, x + dx)), yy = Math.max(0, Math.min(ph - 1, y + dy));
                        int c = raw[pidx(xx, yy)];
                        if (c != START && c != BOSS) {
                            count[c]++;
                        }
                    }
                }
                if (marker) {
                    // next to a wall or gate: part of it; otherwise road if the dot sits on a road, else land
                    int near = LAND;
                    for (int dy = -2; dy <= 2 && near == LAND; dy++) {
                        for (int dx = -2; dx <= 2; dx++) {
                            int xx = Math.max(0, Math.min(pw - 1, x + dx)), yy = Math.max(0, Math.min(ph - 1, y + dy));
                            int c = raw[pidx(xx, yy)];
                            if (c == WALL || c == GATE) {
                                near = c;
                                break;
                            }
                        }
                    }
                    pcls[pidx(x, y)] = (byte) (near != LAND ? near : -1);   // -1: decided per dot below
                    continue;
                }
                int best = self;
                for (int k = 0; k < count.length; k++) {
                    if (count[k] > count[best]) {
                        best = k;
                    }
                }
                pcls[pidx(x, y)] = (byte) (count[self] >= 3 ? self : best);
            }
        }
        // Dots: a dot touching a road becomes road (so it never cuts it), otherwise land
        List<Integer> markerPx = new ArrayList<>(startPx);
        markerPx.addAll(bossPx);
        for (List<Integer> blob : blobs(markerPx)) {
            boolean onRoad = false;
            for (int i : blob) {
                int x = i % pw, y = i / pw;
                for (int dy = -1; dy <= 1 && !onRoad; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        int xx = Math.max(0, Math.min(pw - 1, x + dx)), yy = Math.max(0, Math.min(ph - 1, y + dy));
                        if (raw[pidx(xx, yy)] == ROAD) {
                            onRoad = true;
                            break;
                        }
                    }
                }
            }
            for (int i : blob) {
                if (pcls[i] == -1) {
                    pcls[i] = onRoad ? ROAD : LAND;
                }
            }
        }
        // Border of the picture is sea
        for (int x = 0; x < pw; x++) {
            pcls[pidx(x, 0)] = SEA;
            pcls[pidx(x, ph - 1)] = SEA;
        }
        for (int y = 0; y < ph; y++) {
            pcls[pidx(0, y)] = SEA;
            pcls[pidx(pw - 1, y)] = SEA;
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

    /**
     * Two big areas of different biome colors touching without a black line between them (AI pictures) are two
     * zones: their border becomes a wall, and a gate where a road crosses it. Small color patches (anti-aliasing,
     * shading) take the color around them first.
     */
    private void colorBorders() {
        int n = pw * ph;
        int minArea = Math.max(200, n / 400);
        // Biome areas (4-connected land of one color)
        int[] area = new int[n];
        Arrays.fill(area, -1);
        List<Integer> areaSize = new ArrayList<>();
        int[] queue = new int[n];
        for (int s = 0; s < n; s++) {
            if (area[s] >= 0 || pcls[s] != LAND) {
                continue;
            }
            int id = areaSize.size(), head = 0, tail = 0;
            queue[tail++] = s;
            area[s] = id;
            while (head < tail) {
                int i = queue[head++];
                int x = i % pw, y = i / pw;
                int[] nb = {x > 0 ? i - 1 : -1, x < pw - 1 ? i + 1 : -1, y > 0 ? i - pw : -1, y < ph - 1 ? i + pw : -1};
                for (int j : nb) {
                    if (j >= 0 && area[j] < 0 && pcls[j] == LAND && pbiome[j] == pbiome[s]) {
                        area[j] = id;
                        queue[tail++] = j;
                    }
                }
            }
            areaSize.add(tail);
        }
        // Every land or road pixel takes the color of the nearest big area
        byte[] color = new byte[n];
        Arrays.fill(color, (byte) -1);
        int head = 0, tail = 0;
        for (int i = 0; i < n; i++) {
            if (pcls[i] == LAND && areaSize.get(area[i]) >= minArea) {
                color[i] = pbiome[i];
                queue[tail++] = i;
            }
        }
        while (head < tail) {
            int i = queue[head++];
            int x = i % pw, y = i / pw;
            int[] nb = {x > 0 ? i - 1 : -1, x < pw - 1 ? i + 1 : -1, y > 0 ? i - pw : -1, y < ph - 1 ? i + pw : -1};
            for (int j : nb) {
                if (j >= 0 && color[j] < 0 && (pcls[j] == LAND || pcls[j] == ROAD)) {
                    color[j] = color[i];
                    queue[tail++] = j;
                }
            }
        }
        int walls = 0, gates = 0;
        byte[] next = pcls.clone();
        for (int y = 0; y < ph; y++) {
            for (int x = 0; x < pw; x++) {
                int i = pidx(x, y);
                if (pcls[i] == LAND) {
                    pbiome[i] = color[i] >= 0 ? color[i] : pbiome[i];
                }
                if (color[i] < 0) {
                    continue;
                }
                int[] nb = {x < pw - 1 ? i + 1 : -1, y < ph - 1 ? i + pw : -1};
                for (int j : nb) {
                    if (j < 0 || color[j] < 0 || color[j] == color[i]) {
                        continue;
                    }
                    for (int k : new int[]{i, j}) {
                        if (pcls[k] == ROAD && next[k] != GATE) {
                            next[k] = GATE;
                            gates++;
                        } else if (pcls[k] == LAND && next[k] != WALL) {
                            next[k] = WALL;
                            walls++;
                        }
                    }
                }
            }
        }
        System.arraycopy(next, 0, pcls, 0, n);
        if (walls + gates > 0) {
            report.add("Color borders: " + walls + " wall px, " + gates + " gate px (zones touching without a black line)");
        }
    }

    private boolean touches(List<Integer> blob, byte cls) {
        for (int i : blob) {
            int x = i % pw, y = i / pw;
            for (int dy = -1; dy <= 1; dy++) {
                for (int dx = -1; dx <= 1; dx++) {
                    int xx = x + dx, yy = y + dy;
                    if (xx >= 0 && yy >= 0 && xx < pw && yy < ph && pcls[pidx(xx, yy)] == cls) {
                        return true;
                    }
                }
            }
        }
        return false;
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

    /**
     * Walls that stop just short of the coast or of another wall (common in AI pictures) would merge two zones:
     * every loose wall end is extended straight ahead to the nearest sea or other wall within a short distance.
     * Where the extension crosses a road it becomes a gate.
     */
    private void closeWallGaps() {
        int n = pw * ph;
        boolean[] mask = new boolean[n];
        for (int i = 0; i < n; i++) {
            mask[i] = pcls[i] == WALL || pcls[i] == GATE;
        }
        boolean[] skel = zhangSuen(mask);
        int reach = Math.max(20, (int) Math.round(0.045 * Math.max(pw, ph)));
        int minBranch = 12;
        int closed = 0;
        int[] depth = new int[n];
        Arrays.fill(depth, -1);
        List<Integer> touched = new ArrayList<>();
        for (int y = 1; y < ph - 1; y++) {
            for (int x = 1; x < pw - 1; x++) {
                int e = pidx(x, y);
                if (!skel[e] || skelNeighbours(skel, e) != 1 || nearClass(e, SEA, 3)) {
                    continue;
                }
                // A real wall end has wall only behind it: fewer wall pixels around it than in the middle of a
                // wall, and their centroid sits behind. Thinning spurs on the side of a wall are surrounded by wall.
                double sx = 0, sy = 0;
                int around = 0, full = 0;
                for (int oy = -minBranch; oy <= minBranch; oy++) {
                    for (int ox = -minBranch; ox <= minBranch; ox++) {
                        int xx = x + ox, yy = y + oy;
                        if (ox * ox + oy * oy > minBranch * minBranch || xx < 0 || yy < 0 || xx >= pw || yy >= ph) {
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
                    continue;
                }
                double dx = -sx / around, dy = -sy / around;
                double len = Math.hypot(dx, dy);
                if (len < minBranch * 0.4 || around > full * 0.33) {
                    continue;
                }
                dx /= len;
                dy /= len;
                // Wall pixels close to this end along the wall itself are not a target
                for (int t : touched) {
                    depth[t] = -1;
                }
                touched.clear();
                ArrayDeque<Integer> q = new ArrayDeque<>();
                q.add(e);
                depth[e] = 0;
                touched.add(e);
                while (!q.isEmpty()) {
                    int i = q.poll();
                    if (depth[i] >= reach * 3) {
                        continue;
                    }
                    for (int j : neighbours8(i)) {
                        if (mask[j] && depth[j] < 0) {
                            depth[j] = depth[i] + 1;
                            touched.add(j);
                            q.add(j);
                        }
                    }
                }
                int target = -1;
                double bestD = Double.MAX_VALUE;
                for (int ty = Math.max(0, y - reach); ty <= Math.min(ph - 1, y + reach); ty++) {
                    for (int tx = Math.max(0, x - reach); tx <= Math.min(pw - 1, x + reach); tx++) {
                        int t = pidx(tx, ty);
                        boolean ok = pcls[t] == SEA || (mask[t] && depth[t] < 0);
                        if (!ok) {
                            continue;
                        }
                        double vx = tx - x, vy = ty - y, d = Math.hypot(vx, vy);
                        if (d > reach || d < 1 || (vx * dx + vy * dy) / d < 0.5) {
                            continue;
                        }
                        if (d < bestD) {
                            bestD = d;
                            target = t;
                        }
                    }
                }
                if (target < 0) {
                    continue;
                }
                drawWallLine(x, y, target % pw, target / pw);
                closed++;
            }
        }
        if (closed > 0) {
            report.add("Closed " + closed + " wall gaps (walls stopping short of the coast or of another wall)");
        }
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

    private boolean nearClass(int i, byte cls, int r) {
        int x0 = i % pw, y0 = i / pw;
        for (int dy = -r; dy <= r; dy++) {
            for (int dx = -r; dx <= r; dx++) {
                int x = x0 + dx, y = y0 + dy;
                if (x >= 0 && y >= 0 && x < pw && y < ph && pcls[pidx(x, y)] == cls) {
                    return true;
                }
            }
        }
        return false;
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

    private boolean passable(byte c) {
        return c == LAND || c == ROAD;
    }

    private void findZones() {
        int n = pw * ph;
        pcomp = new int[n];
        Arrays.fill(pcomp, -1);
        List<Integer> compSize = new ArrayList<>();
        int[] queue = new int[n];
        for (int s = 0; s < n; s++) {
            if (pcomp[s] >= 0 || !passable(pcls[s])) {
                continue;
            }
            int id = compSize.size();
            int head = 0, tail = 0;
            queue[tail++] = s;
            pcomp[s] = id;
            while (head < tail) {
                int i = queue[head++];
                int x = i % pw, y = i / pw;
                int[] nb = {x > 0 ? i - 1 : -1, x < pw - 1 ? i + 1 : -1, y > 0 ? i - pw : -1, y < ph - 1 ? i + pw : -1};
                for (int j : nb) {
                    if (j >= 0 && pcomp[j] < 0 && passable(pcls[j])) {
                        pcomp[j] = id;
                        queue[tail++] = j;
                    }
                }
            }
            compSize.add(tail);
        }
        int land = 0;
        for (int sz : compSize) {
            land += sz;
        }
        int minSize = Math.max(50, land / 500);

        // Gate components and the land components they touch
        pgate = new int[n];
        Arrays.fill(pgate, -1);
        List<int[]> gateTouches = new ArrayList<>();   // {compA, compB}
        int gates = 0;
        for (int s = 0; s < n; s++) {
            if (pgate[s] >= 0 || pcls[s] != GATE) {
                continue;
            }
            int id = gates++;
            Map<Integer, Integer> touch = new HashMap<>();
            int head = 0, tail = 0;
            queue[tail++] = s;
            pgate[s] = id;
            while (head < tail) {
                int i = queue[head++];
                int x = i % pw, y = i / pw;
                for (int dy = -4; dy <= 4; dy++) {
                    for (int dx = -4; dx <= 4; dx++) {
                        int xx = x + dx, yy = y + dy;
                        if (xx < 0 || yy < 0 || xx >= pw || yy >= ph) {
                            continue;
                        }
                        int j = pidx(xx, yy);
                        if (Math.abs(dx) <= 1 && Math.abs(dy) <= 1 && pgate[j] < 0 && pcls[j] == GATE) {
                            pgate[j] = id;
                            queue[tail++] = j;
                        }
                        if (pcomp[j] >= 0 && compSize.get(pcomp[j]) >= minSize) {
                            touch.merge(pcomp[j], 1, Integer::sum);
                        }
                    }
                }
            }
            List<Map.Entry<Integer, Integer>> sorted = new ArrayList<>(touch.entrySet());
            sorted.sort((a, b) -> b.getValue() - a.getValue());
            gateTouches.add(new int[]{sorted.size() > 0 ? sorted.get(0).getKey() : -1, sorted.size() > 1 ? sorted.get(1).getKey() : -1});
        }
        // Side gates: gate components drawn mostly in cyan
        gateSide = new boolean[gates];
        int[] sideCount = new int[gates], allCount = new int[gates];
        for (int i = 0; i < n; i++) {
            if (pgate[i] >= 0) {
                allCount[pgate[i]]++;
                if (pside[i]) {
                    sideCount[pgate[i]]++;
                }
            }
        }
        for (int g = 0; g < gates; g++) {
            gateSide[g] = sideCount[g] * 2 > allCount[g];
        }

        // Order zones: from the start component through the gates (breadth first)
        int startComp = -1;
        if (startDot != null) {
            startComp = nearestComp((int) startDot[0], (int) startDot[1], compSize, minSize);
        }
        if (startComp < 0) {
            for (int c = 0; c < compSize.size(); c++) {
                if (startComp < 0 || compSize.get(c) > compSize.get(startComp)) {
                    startComp = c;
                }
            }
        }
        zoneOfComp = new int[compSize.size()];
        Arrays.fill(zoneOfComp, -1);
        List<Integer> order = new ArrayList<>();
        ArrayDeque<Integer> bfs = new ArrayDeque<>();
        if (startComp >= 0) {
            bfs.add(startComp);
            zoneOfComp[startComp] = 0;
        }
        while (!bfs.isEmpty()) {
            int c = bfs.poll();
            order.add(c);
            for (int gi = 0; gi < gateTouches.size(); gi++) {
                int[] g = gateTouches.get(gi);
                if (gateSide[gi]) {
                    continue;     // the zone order follows the route gates only
                }
                int other = g[0] == c ? g[1] : (g[1] == c ? g[0] : -1);
                if (other >= 0 && zoneOfComp[other] < 0) {
                    zoneOfComp[other] = 0;
                    bfs.add(other);
                }
            }
        }
        // Big components without any gate: appended (a passage is carved later). Smaller ones that no gate touches
        // are islets: land with no zone (no spawns, no obstacles filling them), kept in their own color.
        List<Integer> sizesInOrder = new ArrayList<>();
        for (int c : order) {
            sizesInOrder.add(compSize.get(c));
        }
        Collections.sort(sizesInOrder);
        int isletMax = sizesInOrder.isEmpty() ? 0 : sizesInOrder.get(sizesInOrder.size() / 2) / 4;
        Set<Integer> gated = new HashSet<>();
        for (int[] g : gateTouches) {
            gated.add(g[0]);
            gated.add(g[1]);
        }
        List<Integer> orphans = new ArrayList<>();
        List<Integer> islets = new ArrayList<>();
        for (int c = 0; c < compSize.size(); c++) {
            if (zoneOfComp[c] >= 0) {
                continue;
            }
            if (compSize.get(c) >= minSize && (gated.contains(c) || compSize.get(c) > isletMax)) {
                orphans.add(c);
            } else {
                islets.add(c);
            }
        }
        orphans.sort((a, b) -> compSize.get(b) - compSize.get(a));
        order.addAll(orphans);
        if (!orphans.isEmpty()) {
            report.add("WARNING: " + orphans.size() + " zone(s) have no gate to the others; passages will be carved");
        }
        Arrays.fill(zoneOfComp, -1);
        zones = Math.min(MAX_ZONES, order.size());
        for (int z = 0; z < zones; z++) {
            zoneOfComp[order.get(z)] = z;
        }
        if (order.size() > MAX_ZONES) {
            report.add("WARNING: more than " + MAX_ZONES + " zones, the extra ones become wild land without enemies");
        }

        gateOwner = new int[gates];
        for (int g = 0; g < gates; g++) {
            int a = gateTouches.get(g)[0], b = gateTouches.get(g)[1];
            int za = a >= 0 ? zoneOfComp[a] : -1, zb = b >= 0 ? zoneOfComp[b] : -1;
            gateOwner[g] = (za >= 0 && zb >= 0) ? Math.min(za, zb) : Math.max(za, zb);
            report.add("  gate " + g + " joins zones " + (za + 1) + " and " + (zb + 1) + (gateSide[g] ? " (side gate)" : " -> opened by boss " + (gateOwner[g] + 1)));
        }
        // Gate ids in the world: a route gate takes its owner zone's id; each pair of zones joined by side gates
        // gets one id after the route ones (zones - 1, zones, ...)
        gateId = new int[gates];
        for (int g = 0; g < gates; g++) {
            int a = gateTouches.get(g)[0], b = gateTouches.get(g)[1];
            int za = a >= 0 ? zoneOfComp[a] : -1, zb = b >= 0 ? zoneOfComp[b] : -1;
            if (!gateSide[g] || za < 0 || zb < 0 || za == zb) {
                gateSide[g] = false;
                gateId[g] = Math.max(0, Math.min(zones - 2, gateOwner[g]));
                continue;
            }
            int lo = Math.min(za, zb), hi = Math.max(za, zb), id = -1;
            for (int k = 0; k < sidePairs.size(); k++) {
                if (sidePairs.get(k)[0] == lo && sidePairs.get(k)[1] == hi) {
                    id = zones - 1 + k;
                }
            }
            if (id < 0) {
                sidePairs.add(new int[]{lo, hi});
                id = zones - 1 + sidePairs.size() - 1;
            }
            gateId[g] = id;
        }
        // Islets keep the biome of their color
        isletBiome = new int[compSize.size()];
        Arrays.fill(isletBiome, -1);
        int[][] ihist = new int[compSize.size()][];
        for (int c : islets) {
            ihist[c] = new int[BIOMES.length];
        }
        for (int i = 0; i < n; i++) {
            if (pcomp[i] >= 0 && ihist[pcomp[i]] != null && pcls[i] == LAND) {
                ihist[pcomp[i]][pbiome[i]]++;
            }
        }
        for (int c : islets) {
            int best = 0;
            for (int b = 1; b < BIOMES.length; b++) {
                if (ihist[c][b] > ihist[c][best]) {
                    best = b;
                }
            }
            isletBiome[c] = best;
        }
        if (!islets.isEmpty()) {
            report.add(islets.size() + " islets (land with no zone), " + sidePairs.size() + " side gates");
        }

        // Biome of each zone (most frequent color), nearest component of every pixel
        zoneBiome = new int[zones];
        int[][] hist = new int[zones][BIOMES.length];
        for (int i = 0; i < n; i++) {
            if (pcomp[i] >= 0 && zoneOfComp[pcomp[i]] >= 0 && pcls[i] == LAND) {
                hist[zoneOfComp[pcomp[i]]][pbiome[i]]++;
            }
        }
        for (int z = 0; z < zones; z++) {
            int best = Math.min(z, BIOMES.length - 1);
            int bestCount = 0;
            for (int b = 0; b < BIOMES.length; b++) {
                if (hist[z][b] > bestCount) {
                    bestCount = hist[z][b];
                    best = b;
                }
            }
            zoneBiome[z] = best;
        }
        computeNearest();
        pocean = new boolean[n];
        int head = 0, tail = 0;
        for (int i = 0; i < n; i++) {
            int x = i % pw, y = i / pw;
            if ((x == 0 || y == 0 || x == pw - 1 || y == ph - 1) && pcls[i] == SEA) {
                pocean[i] = true;
                queue[tail++] = i;
            }
        }
        while (head < tail) {
            int i = queue[head++];
            int x = i % pw, y = i / pw;
            int[] nb = {x > 0 ? i - 1 : -1, x < pw - 1 ? i + 1 : -1, y > 0 ? i - pw : -1, y < ph - 1 ? i + pw : -1};
            for (int j : nb) {
                if (j >= 0 && !pocean[j] && pcls[j] == SEA) {
                    pocean[j] = true;
                    queue[tail++] = j;
                }
            }
        }
        StringBuilder sb = new StringBuilder("Zones (" + zones + "):");
        for (int z = 0; z < zones; z++) {
            sb.append(' ').append(z + 1).append('=').append(BIOMES[zoneBiome[z]]);
        }
        report.add(sb.toString() + "; " + gates + " gates");
    }

    private int nearestComp(int x, int y, List<Integer> compSize, int minSize) {
        for (int r = 0; r < 40; r++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dx = -r; dx <= r; dx++) {
                    int xx = x + dx, yy = y + dy;
                    if (xx >= 0 && yy >= 0 && xx < pw && yy < ph) {
                        int c = pcomp[pidx(xx, yy)];
                        if (c >= 0 && compSize.get(c) >= minSize) {
                            return c;
                        }
                    }
                }
            }
        }
        return -1;
    }

    /** Nearest zone component of every pixel (multi-source BFS from zone pixels). */
    private void computeNearest() {
        int n = pw * ph;
        pnear = new int[n];
        Arrays.fill(pnear, -1);
        int[] queue = new int[n];
        int head = 0, tail = 0;
        for (int i = 0; i < n; i++) {
            if (pcomp[i] >= 0 && zoneOfComp[pcomp[i]] >= 0) {
                pnear[i] = pcomp[i];
                queue[tail++] = i;
            }
        }
        while (head < tail) {
            int i = queue[head++];
            int x = i % pw, y = i / pw;
            int[] nb = {x > 0 ? i - 1 : -1, x < pw - 1 ? i + 1 : -1, y > 0 ? i - pw : -1, y < ph - 1 ? i + pw : -1};
            for (int j : nb) {
                if (j >= 0 && pnear[j] < 0) {
                    pnear[j] = pnear[i];
                    queue[tail++] = j;
                }
            }
        }
    }

    private int zoneOfPixel(int i) {
        int c = pnear[i];
        return c >= 0 ? zoneOfComp[c] : -1;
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
                sb.append(String.format("%n  zone %d (%s): %.0f tiles = %.0f s of running", z + 1, BIOMES[zoneBiome[z]], tiles, tiles / 4.48));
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

    private double[] farthestBossDot(int z) {
        for (double[] d : bossDots) {
            int i = pidx((int) d[0], (int) d[1]);
            if (zoneOfPixel(i) == z) {
                return d;
            }
        }
        return null;
    }

    private int nearestSkeleton(double[] p) {
        int x0 = (int) p[0], y0 = (int) p[1];
        for (int r = 0; r < 30; r++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dx = -r; dx <= r; dx++) {
                    int x = x0 + dx, y = y0 + dy;
                    if (x >= 0 && y >= 0 && x < pw && y < ph && pskel[pidx(x, y)]) {
                        return pidx(x, y);
                    }
                }
            }
        }
        return -1;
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
        boolean[] mask = new boolean[n];
        for (int i = 0; i < n; i++) {
            mask[i] = pcls[i] == WALL || pcls[i] == GATE;
        }
        boolean[] skel = zhangSuen(mask);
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
        int iter = 0;
        while (changed && iter++ < 200) {
            changed = false;
            for (int pass = 0; pass < 2; pass++) {
                remove.clear();
                for (int y = 1; y < ph - 1; y++) {
                    for (int x = 1; x < pw - 1; x++) {
                        int i = pidx(x, y);
                        if (!m[i]) {
                            continue;
                        }
                        boolean p2 = m[i - pw], p3 = m[i - pw + 1], p4 = m[i + 1], p5 = m[i + pw + 1];
                        boolean p6 = m[i + pw], p7 = m[i + pw - 1], p8 = m[i - 1], p9 = m[i - pw - 1];
                        int b = (p2 ? 1 : 0) + (p3 ? 1 : 0) + (p4 ? 1 : 0) + (p5 ? 1 : 0) + (p6 ? 1 : 0) + (p7 ? 1 : 0) + (p8 ? 1 : 0) + (p9 ? 1 : 0);
                        if (b < 2 || b > 6) {
                            continue;
                        }
                        boolean[] seq = {p2, p3, p4, p5, p6, p7, p8, p9, p2};
                        int a = 0;
                        for (int k = 0; k < 8; k++) {
                            if (!seq[k] && seq[k + 1]) {
                                a++;
                            }
                        }
                        if (a != 1) {
                            continue;
                        }
                        if (pass == 0 ? (!(p2 && p4 && p6) && !(p4 && p6 && p8)) : (!(p2 && p4 && p8) && !(p2 && p6 && p8))) {
                            remove.add(i);
                        }
                    }
                }
                for (int i : remove) {
                    m[i] = false;
                }
                if (!remove.isEmpty()) {
                    changed = true;
                }
            }
        }
        return m;
    }

    // ================================================================== 5. MAP SAMPLING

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

    private double fractal(int c, int r, double s, int salt) {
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
                double px = (c + 0.5) / scale + (noise(c * 0.05, r * 0.05, 91) - 0.5) * 2 * warp;
                double py = (r + 0.5) / scale + (noise(c * 0.05, r * 0.05, 92) - 0.5) * 2 * warp;
                int x = Math.max(0, Math.min(pw - 1, (int) px)), y = Math.max(0, Math.min(ph - 1, (int) py));
                int pi = pidx(x, y);
                int i = idx(c, r);
                byte cls = pcls[pi];
                if (cls == ROAD) {
                    cls = LAND;   // roads are re-drawn from the centerline
                }
                int z = zoneOfPixel(pi);
                if (cls == GATE && pgate[pi] >= 0) {
                    z = gateOwner[pgate[pi]];
                    tgate[i] = gateId[pgate[pi]];
                }
                if (cls == SEA && pocean[pi]) {
                    z = -1;
                }
                int islet = pcomp[pi] >= 0 ? isletBiome[pcomp[pi]] : -1;
                if (islet >= 0) {
                    z = -1;
                }
                tcls[i] = cls;
                tzone[i] = (byte) (z < 0 ? 255 : z);
                tbiome[i] = (byte) (islet >= 0 ? islet : z < 0 ? 0 : zoneBiome[z]);
            }
        }
    }

    // ================================================================== 6. ROADS ON THE MAP

    private void drawRoads() {
        for (int y = 1; y < ph - 1; y++) {
            for (int x = 1; x < pw - 1; x++) {
                int i = pidx(x, y);
                if (!pskel[i]) {
                    continue;
                }
                // link to the next skeleton neighbours (each pair once)
                int[][] dirs = {{1, 0}, {0, 1}, {1, 1}, {-1, 1}};
                boolean any = false;
                for (int[] d : dirs) {
                    if (pskel[pidx(x + d[0], y + d[1])]) {
                        roadLine((x + 0.5) * scale, (y + 0.5) * scale, (x + d[0] + 0.5) * scale, (y + d[1] + 0.5) * scale, pi(i));
                        any = true;
                    }
                }
                if (!any) {
                    roadLine((x + 0.5) * scale, (y + 0.5) * scale, (x + 0.5) * scale, (y + 0.5) * scale, pi(i));
                }
            }
        }
    }

    private int pi(int i) {
        return i;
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
                    if (tcls[i] == WALL) {
                        // The road crosses a wall: a gate if the picture had one here
                        int gate = nearbyGate(pixel);
                        if (gate >= 0) {
                            tcls[i] = GATE;
                            tzone[i] = (byte) gateOwner[gate];
                            tgate[i] = gateId[gate];
                        } else {
                            continue;
                        }
                    }
                    if (tcls[i] == SEA) {
                        tcls[i] = LAND;   // causeway across a lake
                        int z = tzone[i] == (byte) 255 ? zoneOfPixel(pixel) : tzone[i] & 255;
                        if (z >= 0) {
                            tzone[i] = (byte) z;
                            tbiome[i] = (byte) zoneBiome[z];
                        }
                    }
                    road[i] = true;
                }
            }
        }
    }

    private int nearbyGate(int pixel) {
        int x0 = pixel % pw, y0 = pixel / pw;
        for (int r = 0; r <= 6; r++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dx = -r; dx <= r; dx++) {
                    int x = x0 + dx, y = y0 + dy;
                    if (x >= 0 && y >= 0 && x < pw && y < ph && pgate[pidx(x, y)] >= 0) {
                        return pgate[pidx(x, y)];
                    }
                }
            }
        }
        return -1;
    }

    // ================================================================== 7. DRESSING

    private void dress() {
        // Distance to the road (small, capped) to keep its sides clear
        int n = cols * rows;
        byte[] near = new byte[n];
        Arrays.fill(near, (byte) 9);
        int[] queue = new int[n];
        int head = 0, tail = 0;
        for (int i = 0; i < n; i++) {
            if (road[i] || tcls[i] == GATE) {
                near[i] = 0;
                queue[tail++] = i;
            }
        }
        while (head < tail) {
            int i = queue[head++];
            if (near[i] >= 3) {
                continue;
            }
            int c = i % cols, r = i / cols;
            int[] nb = {c > 0 ? i - 1 : -1, c < cols - 1 ? i + 1 : -1, r > 0 ? i - cols : -1, r < rows - 1 ? i + cols : -1};
            for (int j : nb) {
                if (j >= 0 && near[j] > near[i] + 1) {
                    near[j] = (byte) (near[i] + 1);
                    queue[tail++] = j;
                }
            }
        }
        for (int r = 0; r < rows; r++) {
            if (r % 64 == 0) {
                progress.step("Growing forests and rocks", 0.55 + 0.15 * r / rows);
            }
            for (int c = 0; c < cols; c++) {
                int i = idx(c, r);
                Biome b = STYLE[tbiome[i]];
                switch (tcls[i]) {
                    case SEA -> {
                        if (tzone[i] == (byte) 255) {
                            ground[i] = (byte) WATER;
                        } else {
                            ground[i] = (byte) b.lake();
                        }
                    }
                    case WALL -> {
                        ground[i] = (byte) b.ground();
                        obstacle[i] = (byte) b.wall();
                        tzone[i] = (byte) 255;
                    }
                    case GATE -> {
                        ground[i] = (byte) com.example.app.tile.Tiles.ROAD;
                        obstacle[i] = (byte) com.example.app.tile.Tiles.GATE;
                    }
                    default -> {
                        if (road[i]) {
                            ground[i] = (byte) com.example.app.tile.Tiles.ROAD;
                            continue;
                        }
                        if (tzone[i] == (byte) 255) {
                            // Islets: open ground of their biome (the party lands there with Wind Feathers, the phoenix perches)
                            dressLand(c, r, i, b, true);
                            if (rnd.nextDouble() < 0.025 && b.obst1() != 0) {
                                obstacle[i] = (byte) b.obst1();
                            }
                            continue;
                        }
                        dressLand(c, r, i, b, near[i] <= 2);
                    }
                }
            }
        }
        // Shores (sand around water in biomes that have one)
        for (int r = 1; r < rows - 1; r++) {
            for (int c = 1; c < cols - 1; c++) {
                int i = idx(c, r);
                if (tcls[i] != LAND || road[i]) {
                    continue;
                }
                Biome b = STYLE[tbiome[i]];
                if (b.shore() == 0) {
                    continue;
                }
                if (tcls[i - 1] == SEA || tcls[i + 1] == SEA || tcls[i - cols] == SEA || tcls[i + cols] == SEA) {
                    ground[i] = (byte) b.shore();
                    obstacle[i] = 0;
                    decor[i] = 0;
                }
            }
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

    // ================================================================== 8. START AND BOSSES

    private boolean walkable(int i) {
        return !TileRegistry.isSolid(ground[i] & 255) && !TileRegistry.isSolid(decor[i] & 255)
                && (obstacle[i] == 0 || (obstacle[i] & 255) == com.example.app.tile.Tiles.GATE);
    }

    /** A gate tile of the route gate owned by a zone (side gates excluded). */
    private boolean isRouteGate(int i, int zone) {
        return (obstacle[i] & 255) == com.example.app.tile.Tiles.GATE && (tzone[i] & 255) == zone && tgate[i] < zones - 1;
    }

    private boolean walkableClosed(int i) {
        return !TileRegistry.isSolid(ground[i] & 255) && !TileRegistry.isSolid(decor[i] & 255) && obstacle[i] == 0;
    }

    private int[] nearestWalkable(double c0, double r0, int zone, boolean preferRoad) {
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
                    if (walkableClosed(i) && (zone < 0 || (tzone[i] & 255) == zone) && (!preferRoad || road[i] || rad > 25)) {
                        best = i;
                        break;
                    }
                }
            }
        }
        return best < 0 ? new int[]{cx, cy} : new int[]{best % cols, best / cols};
    }

    private void clearCircle(int cc, int cr, int radius) {
        for (int r = cr - radius; r <= cr + radius; r++) {
            for (int c = cc - radius; c <= cc + radius; c++) {
                if (c <= 0 || r <= 0 || c >= cols - 1 || r >= rows - 1 || (c - cc) * (c - cc) + (r - cr) * (r - cr) > radius * radius) {
                    continue;
                }
                int i = idx(c, r);
                if (tcls[i] == WALL || tcls[i] == GATE || tzone[i] == (byte) 255) {
                    continue;
                }
                obstacle[i] = 0;
                if (TileRegistry.isSolid(ground[i] & 255)) {
                    ground[i] = (byte) STYLE[tbiome[i]].ground();
                }
            }
        }
    }

    /** Road tiles of a zone at a given walking distance from the gates of its owner zone. */
    private int roadTileBeforeGate(int zone, int wanted) {
        int n = cols * rows;
        int[] dist = new int[n];
        Arrays.fill(dist, -1);
        int[] queue = new int[n];
        int head = 0, tail = 0;
        for (int i = 0; i < n; i++) {
            if (isRouteGate(i, zone)) {
                dist[i] = 0;
                queue[tail++] = i;
            }
        }
        int best = -1;
        while (head < tail) {
            int i = queue[head++];
            if ((tzone[i] & 255) == zone && road[i] && dist[i] >= wanted) {
                return i;
            }
            int c = i % cols, r = i / cols;
            int[] nb = {c > 0 ? i - 1 : -1, c < cols - 1 ? i + 1 : -1, r > 0 ? i - cols : -1, r < rows - 1 ? i + cols : -1};
            for (int j : nb) {
                if (j >= 0 && dist[j] < 0 && walkable(j) && (tzone[j] & 255) == zone) {
                    dist[j] = dist[i] + 1;
                    queue[tail++] = j;
                    if (best < 0 || dist[j] > dist[best]) {
                        best = j;
                    }
                }
            }
        }
        return best;
    }

    private void placeStartAndBosses(WorldInfo info) {
        info.setZones(zones);
        for (int z = 0; z < zones; z++) {
            int b = zoneBiome[z];
            info.biomes[z] = BIOMES[b];
            int same = 0;
            for (int k = 0; k < z; k++) {
                if (zoneBiome[k] == b) {
                    same++;
                }
            }
            info.names[z] = BIOME_NAMES[b] + (same > 0 ? " " + "II III IV V VI".split(" ")[Math.min(4, same - 1)] : "");
        }
        // Start
        int[] start;
        if (startDot != null) {
            start = nearestWalkable(startDot[0] * scale, startDot[1] * scale, 0, true);
        } else {
            int t = roadTileBeforeGate(0, 400);
            start = t >= 0 ? new int[]{t % cols, t / cols} : nearestWalkable(cols / 2.0, rows / 2.0, 0, false);
        }
        info.startCol = start[0];
        info.startRow = start[1];
        clearCircle(start[0], start[1], 6);

        // Bosses: dots when present, else on the road before the exit gate (final zone: far end)
        for (int z = 0; z < zones; z++) {
            double[] dot = null;
            for (double[] d : bossDots) {
                if (zoneOfPixel(pidx((int) d[0], (int) d[1])) == z) {
                    dot = d;
                    break;
                }
            }
            int[] pos;
            if (dot != null) {
                pos = nearestWalkable(dot[0] * scale, dot[1] * scale, z, false);
            } else if (z < zones - 1) {
                int t = roadTileBeforeGate(z, 18);
                pos = t >= 0 ? new int[]{t % cols, t / cols} : null;
            } else {
                pos = farthestFromEntry(z);
            }
            if (pos == null) {
                report.add("WARNING: no place for the boss of zone " + (z + 1));
                continue;
            }
            info.boss[z] = pos;
            clearCircle(pos[0], pos[1], z == zones - 1 ? 14 : 9);
            report.add("Boss " + (z + 1) + (dot != null ? " (dot)" : " (auto)") + " at " + pos[0] + "," + pos[1]);
        }
    }

    private int[] farthestFromEntry(int z) {
        int n = cols * rows;
        int[] dist = new int[n];
        Arrays.fill(dist, -1);
        int[] queue = new int[n];
        int head = 0, tail = 0;
        for (int i = 0; i < n; i++) {
            if (isRouteGate(i, z - 1)) {
                dist[i] = 0;
                queue[tail++] = i;
            }
        }
        int best = -1;
        while (head < tail) {
            int i = queue[head++];
            int c = i % cols, r = i / cols;
            int[] nb = {c > 0 ? i - 1 : -1, c < cols - 1 ? i + 1 : -1, r > 0 ? i - cols : -1, r < rows - 1 ? i + cols : -1};
            for (int j : nb) {
                if (j >= 0 && dist[j] < 0 && walkable(j) && (tzone[j] & 255) == z) {
                    dist[j] = dist[i] + 1;
                    queue[tail++] = j;
                    if (best < 0 || dist[j] > dist[best]) {
                        best = j;
                    }
                }
            }
        }
        if (best < 0) {
            return null;
        }
        // step back a bit from the very end so the arena fits
        return nearestWalkable(best % cols, best / cols, z, false);
    }

    // ================================================================== 9. CONNECTIVITY

    private int[] reach(int startIndex, boolean gatesOpen) {
        int n = cols * rows;
        int[] dist = new int[n];
        Arrays.fill(dist, -1);
        int[] queue = new int[n];
        int head = 0, tail = 0;
        dist[startIndex] = 0;
        queue[tail++] = startIndex;
        while (head < tail) {
            int i = queue[head++];
            int c = i % cols, r = i / cols;
            int[] nb = {c > 0 ? i - 1 : -1, c < cols - 1 ? i + 1 : -1, r > 0 ? i - cols : -1, r < rows - 1 ? i + cols : -1};
            for (int j : nb) {
                if (j >= 0 && dist[j] < 0 && (gatesOpen ? walkable(j) : walkableClosed(j))) {
                    dist[j] = dist[i] + 1;
                    queue[tail++] = j;
                }
            }
        }
        return dist;
    }

    private void ensureConnected(WorldInfo info) {
        int start = idx(info.startCol, info.startRow);
        sealLeaks(start);
        for (int z = 1; z < zones; z++) {
            int[] dist = reach(start, true);
            boolean reached = false;
            for (int i = 0; i < dist.length; i++) {
                if (dist[i] >= 0 && (tzone[i] & 255) == z && obstacle[i] == 0) {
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
        int[] leakAt = new int[zones];
        Arrays.fill(leakAt, -1);
        for (int i = 0; i < closed.length; i++) {
            int z = tzone[i] & 255;
            if (closed[i] >= 0 && z != 255 && z > 0 && z < zones && (leakAt[z] < 0 || closed[i] < closed[leakAt[z]])) {
                leakAt[z] = i;
            }
        }
        for (int z = 1; z < zones; z++) {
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

    /** Biome of the forest (zone 2, Thornwood Forest) in {@link #STYLE}. */
    private static final int FOREST = 1;
    /**
     * 4.20.14 (the user, GitHub #21: "put less trees to allow to move more easily"): the forest keeps its pines only
     * where the noise is above 0.61 (0.55 when grown) and its leafy trees above 0.68 (0.63), about 25% of its land
     * instead of 42%. Done by {@link #thinForest} after every placement, so roosts, lairs and elite spots stay where
     * they were.
     */
    private static final double FOREST_PINE_THR = 0.61, FOREST_TREE_THR = 0.68;

    /** Thins the forest's grown trees (see {@link #FOREST_PINE_THR}); a tree comes back where clearing it would open a way. */
    private void thinForest(WorldInfo info) {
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
    private void reportCover() {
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

    /** Close every spot where two zones touch without a wall (holes), then let the gates be the only ways. */
    private void sealLeaks(int start) {
        int sealed = 0;
        for (int iter = 0; iter < 4; iter++) {
            int[] closed = reach(start, false);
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
            if (spots.isEmpty()) {
                break;
            }
            for (int s : spots) {
                int sc = s % cols, sr = s / cols;
                for (int dy = -2; dy <= 2; dy++) {
                    for (int dx = -2; dx <= 2; dx++) {
                        int c = sc + dx, r = sr + dy;
                        if (c <= 0 || r <= 0 || c >= cols - 1 || r >= rows - 1) {
                            continue;
                        }
                        int k = idx(c, r);
                        if ((obstacle[k] & 255) == com.example.app.tile.Tiles.GATE || tcls[k] == SEA) {
                            continue;
                        }
                        obstacle[k] = (byte) STYLE[tbiome[k]].wall();
                        decor[k] = 0;
                        road[k] = false;
                        tcls[k] = WALL;
                        tzone[k] = (byte) 255;
                    }
                }
                sealed++;
            }
        }
        if (sealed > 0) {
            report.add("Sealed " + sealed + " spots where two zones touched without a wall");
        }
    }

    /** Shortest passage from the reachable world to zone z, gated by the previous zone's boss. */
    private void carvePassage(int[] dist, int z) {
        int n = cols * rows;
        int[] prev = new int[n];
        Arrays.fill(prev, -2);
        int[] queue = new int[n];
        int head = 0, tail = 0;
        for (int i = 0; i < n; i++) {
            if (dist[i] >= 0) {
                prev[i] = -1;
                queue[tail++] = i;
            }
        }
        int target = -1;
        while (head < tail && target < 0) {
            int i = queue[head++];
            int c = i % cols, r = i / cols;
            int[] nb = {c > 1 ? i - 1 : -1, c < cols - 2 ? i + 1 : -1, r > 1 ? i - cols : -1, r < rows - 2 ? i + cols : -1};
            for (int j : nb) {
                if (j < 0 || prev[j] != -2) {
                    continue;
                }
                prev[j] = i;
                if ((tzone[j] & 255) == z && tcls[j] == LAND && walkable(j)) {
                    target = j;
                    break;
                }
                queue[tail++] = j;
            }
        }
        if (target < 0) {
            report.add("WARNING: zone " + (z + 1) + " cannot be connected");
            return;
        }
        int carved = 0;
        for (int i = target; i >= 0 && prev[i] >= 0; i = prev[i]) {
            int c = i % cols, r = i / cols;
            for (int dy = -1; dy <= 1; dy++) {
                for (int dx = -1; dx <= 1; dx++) {
                    int j = idx(c + dx, r + dy);
                    if (tcls[j] == WALL || tzone[j] == (byte) 255 && tcls[j] != SEA) {
                        tcls[j] = GATE;
                        tzone[j] = (byte) (z - 1);
                        tgate[j] = z - 1;
                        ground[j] = (byte) com.example.app.tile.Tiles.ROAD;
                        obstacle[j] = (byte) com.example.app.tile.Tiles.GATE;
                    } else if ((obstacle[j] & 255) != com.example.app.tile.Tiles.GATE) {
                        obstacle[j] = 0;
                        if (TileRegistry.isSolid(ground[j] & 255)) {
                            ground[j] = (byte) com.example.app.tile.Tiles.ROAD;
                        }
                        road[j] = true;
                    }
                }
            }
            carved++;
        }
        report.add("Carved a gated passage of " + carved + " tiles into zone " + (z + 1));
    }

    // ================================================================== 10. GATES AND ISLANDS

    /**
     * Gate list of the world: centers, the mini boss spot of each side gate (in its lower zone, about 12 tiles in),
     * and the zone byte of every gate tile set to {@link WorldInfo#GATE_BASE} + gate id. Islets big enough for a
     * fight are listed as islands.
     */
    private void finishGates(WorldInfo info) {
        int n = cols * rows;
        int total = zones - 1 + sidePairs.size();
        long[] sx = new long[total], sy = new long[total], cnt = new long[total];
        for (int i = 0; i < n; i++) {
            if ((obstacle[i] & 255) != com.example.app.tile.Tiles.GATE) {
                continue;
            }
            if (tgate[i] < 0) {
                int z = tzone[i] & 255;
                if (z >= zones || zones < 2) {
                    continue;
                }
                tgate[i] = Math.max(0, Math.min(zones - 2, z));
            }
            int id = tgate[i];
            if (id >= total) {
                continue;
            }
            sx[id] += i % cols;
            sy[id] += i / cols;
            cnt[id]++;
        }
        info.gates.clear();
        for (int id = 0; id < total; id++) {
            if (cnt[id] == 0) {
                continue;
            }
            boolean route = id < zones - 1;
            int a = route ? id : sidePairs.get(id - (zones - 1))[0];
            int b = route ? id + 1 : sidePairs.get(id - (zones - 1))[1];
            WorldInfo.Gate g = new WorldInfo.Gate(id, a, b, route);
            g.center = new int[]{(int) (sx[id] / cnt[id]), (int) (sy[id] / cnt[id])};
            if (route) {
                info.gate[id] = g.center;
            } else {
                g.guard = guardSpot(id, a);
                if (g.guard != null) {
                    clearCircle(g.guard[0], g.guard[1], 5);
                }
                report.add(String.format("Side gate %d: zones %d-%d at %d,%d, mini boss at %s", id, a + 1, b + 1, g.center[0], g.center[1],
                        g.guard == null ? "none" : g.guard[0] + "," + g.guard[1]));
            }
            info.gates.add(g);
        }
        for (int i = 0; i < n; i++) {
            if ((obstacle[i] & 255) == com.example.app.tile.Tiles.GATE && tgate[i] >= 0 && tgate[i] < total) {
                tzone[i] = (byte) (WorldInfo.GATE_BASE + tgate[i]);
            }
        }
        // Islands
        int nc = isletBiome.length;
        double[] cx = new double[nc], cy = new double[nc];
        int[] size = new int[nc];
        for (int i = 0; i < pw * ph; i++) {
            int c = pcomp[i];
            if (c >= 0 && isletBiome[c] >= 0) {
                cx[c] += i % pw;
                cy[c] += i / pw;
                size[c]++;
            }
        }
        info.islands.clear();
        for (int c = 0; c < nc; c++) {
            if (size[c] == 0) {
                continue;
            }
            int radius = (int) Math.round(Math.sqrt(size[c] / Math.PI) * scale);
            if (radius < 10) {
                continue;
            }
            clearIslet((int) Math.round(cx[c] / size[c] * scale), (int) Math.round(cy[c] / size[c] * scale), radius);
            int[] at = nearestWalkable(cx[c] / size[c] * scale, cy[c] / size[c] * scale, -1, false);
            info.islands.add(new int[]{at[0], at[1], radius});
        }
        report.add(info.islands.size() + " islands big enough for a fight");
    }

    /**
     * An islet is open ground of its biome: its land and the border the picture drew around it (walls) lose their
     * forests and rocks, but for a few trees (the party lands there with Wind Feathers, the phoenix perches there).
     */
    private void clearIslet(int col, int row, int radius) {
        int max = (int) (radius * 1.6) + 3;
        int n = cols * rows;
        boolean[] seen = new boolean[n];
        java.util.ArrayDeque<Integer> queue = new java.util.ArrayDeque<>();
        int start = idx(Math.max(1, Math.min(cols - 2, col)), Math.max(1, Math.min(rows - 2, row)));
        if (tcls[start] == SEA || tzone[start] != (byte) 255) {
            return;
        }
        queue.add(start);
        seen[start] = true;
        int cleared = 0;
        while (!queue.isEmpty()) {
            int i = queue.poll();
            int c = i % cols, r = i / cols;
            Biome b = STYLE[tbiome[i]];
            if (tcls[i] == WALL || obstacle[i] != 0) {
                cleared++;
            }
            tcls[i] = LAND;
            obstacle[i] = 0;
            road[i] = false;
            if (TileRegistry.isSolid(ground[i] & 255)) {
                ground[i] = (byte) b.ground();
            }
            if (rnd.nextDouble() < 0.025 && b.obst1() != 0) {
                obstacle[i] = (byte) b.obst1();
            }
            int[] nb = {c > 1 ? i - 1 : -1, c < cols - 2 ? i + 1 : -1, r > 1 ? i - cols : -1, r < rows - 2 ? i + cols : -1};
            for (int j : nb) {
                if (j >= 0 && !seen[j] && tcls[j] != SEA && tzone[j] == (byte) 255
                        && Math.hypot(j % cols - col, j / cols - row) <= max) {
                    seen[j] = true;
                    queue.add(j);
                }
            }
        }
        report.add("Islet at " + col + "," + row + ": " + cleared + " tiles of forest or rock cleared");
    }

    /** A walkable tile of zone a about 12 tiles (walking) from the gate tiles of a gate. */
    private int[] guardSpot(int id, int a) {
        int n = cols * rows;
        int[] dist = new int[n];
        Arrays.fill(dist, -1);
        int[] queue = new int[n];
        int head = 0, tail = 0;
        for (int i = 0; i < n; i++) {
            if (tgate[i] == id && (obstacle[i] & 255) == com.example.app.tile.Tiles.GATE) {
                dist[i] = 0;
                queue[tail++] = i;
            }
        }
        int fallback = -1;
        while (head < tail) {
            int i = queue[head++];
            if (dist[i] >= 12 && walkableClosed(i)) {
                return new int[]{i % cols, i / cols};
            }
            int c = i % cols, r = i / cols;
            int[] nb = {c > 0 ? i - 1 : -1, c < cols - 1 ? i + 1 : -1, r > 0 ? i - cols : -1, r < rows - 1 ? i + cols : -1};
            for (int j : nb) {
                if (j >= 0 && dist[j] < 0 && walkable(j) && (tzone[j] & 255) == a && tgate[j] < 0) {
                    dist[j] = dist[i] + 1;
                    queue[tail++] = j;
                    fallback = j;
                }
            }
        }
        return fallback < 0 ? null : new int[]{fallback % cols, fallback / cols};
    }


    // ================================================================== 10b. MERCHANT ROOSTS

    /** Roosts per zone, how far (tiles) from the road, gates, bosses and the start, and from each other. */
    public static final int ROOSTS = 3, ROOST_AWAY = 25, ROOST_APART = 40;

    /**
     * Hidden roosts of the merchant flocks: 3 walkable clearings per zone, far from the road, the gates, the bosses
     * and the start (25 tiles or more when the zone has room), cleared to a radius of 4.
     */
    private void placeRoosts(WorldInfo info) {
        int[] dist = awayField(info, List.of());
        info.roosts = new int[zones][][];
        Random pick = new Random(sourceHashSeed(info.layoutHash));
        for (int z = 0; z < zones; z++) {
            List<int[]> chosen = pickClearings(z, ROOSTS, ROOST_AWAY, ROOST_APART, dist, pick, i -> true);
            info.roosts[z] = chosen.toArray(new int[0][]);
            for (int[] s : chosen) {
                clearCircle(s[0], s[1], 4);
                report.add(String.format("Roost zone %d: %d,%d (%d tiles from the road)", z + 1, s[0], s[1], dist[idx(s[0], s[1])]));
            }
        }
    }

    /** Mini bosses per zone (all but the last zone), how far a lair stands from the road and everything above, and apart. */
    public static final int LAIR_MINIS = 2, LAIR_AWAY = 15, LAIR_APART = 30, LAIR_CLEAR = 6;

    /**
     * Mini boss lairs (4.16.0): a zone with fewer side gates than {@link #LAIR_MINIS} gets a clearing per missing mini
     * boss, 15 tiles or more from the road, the gates, the bosses, the start, the gate guards and the roosts when the
     * zone has room, cleared to a radius of 6 for the fight.
     */
    private void placeLairs(WorldInfo info) {
        List<int[]> roosts = new ArrayList<>();
        for (int[][] zr : info.roosts) {
            roosts.addAll(Arrays.asList(zr));
        }
        int[] dist = awayField(info, roosts);
        Random pick = new Random(sourceHashSeed(info.layoutHash) * 13 + 5);
        for (int z = 0; z < zones - 1; z++) {
            int missing = LAIR_MINIS - info.sideGatesOf(z);
            if (missing <= 0) {
                continue;
            }
            for (int[] s : pickClearings(z, missing, LAIR_AWAY, LAIR_APART, dist, pick, i -> true)) {
                info.addLair(z, s[0], s[1]);
                clearCircle(s[0], s[1], LAIR_CLEAR);
                report.add(String.format("Lair zone %d: %d,%d (%d tiles from the road)", z + 1, s[0], s[1], dist[idx(s[0], s[1])]));
            }
        }
    }

    /**
     * Elite spots per zone (4.17.0, the user: one per elite species), how far one stands from the road and everything
     * above (lairs included), how far apart, the radius cleared for the fight, and the share of the way from the
     * zone's entrance to its boss before the first one (random elites: {@code AdventureMode.ELITE_MIN_PROGRESS}).
     */
    public static final int ELITE_SPOTS = 3, ELITE_AWAY = 40, ELITE_APART = 25, ELITE_CLEAR = 5;
    public static final double ELITE_FROM = 0.25;
    /**
     * An elite spot stands at most this many tiles from the road when the zone has room: 40-60 tiles in a straight line,
     * out of sight from the road (4.18.1, the user: "too many elites around the path"; was 12-30 grid steps).
     */
    public static final int ELITE_NEAR = 60;
    /** ... and at most this many tiles to walk from the road when the zone has room (no detour round a lake). */
    public static final int ELITE_WALK = 90;

    /**
     * Elite spots (4.17.0, the user): in every zone, {@link #ELITE_SPOTS} clearings off the road where an elite always
     * stands, spread along the zone past its first quarter (spot k in the k-th third of the way from the entrance to
     * the boss, measured by walking distance), so the weakest elite stands nearest the entrance.
     */
    private void placeEliteSpots(WorldInfo info) {
        List<int[]> more = new ArrayList<>();
        for (int[][] zr : info.roosts) {
            more.addAll(Arrays.asList(zr));
        }
        for (WorldInfo.Gate l : info.lairs) {
            more.add(l.guard);
        }
        int[] dist = straightAway(awayField(info, more));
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
                        c = pickClearings(z, 1, ELITE_AWAY, 0, dist, pick, i -> inShare(i, dIn, dOut, lo, hi) && apart(i, spots, ELITE_APART));
                    }
                    if (c.isEmpty()) {
                        c = pickClearings(z, 1, ELITE_AWAY, 0, dist, pick, i -> inShare(i, dIn, dOut, ELITE_FROM, 1) && apart(i, spots, ELITE_APART / 2));
                    }
                    if (!c.isEmpty()) {
                        int[] s = c.getFirst();
                        spots.add(s);
                        clearCircle(s[0], s[1], ELITE_CLEAR);
                        report.add(String.format("Elite spot zone %d #%d: %d,%d (%d tiles from the road, %d to walk, %.0f%% of the way)", z + 1, k,
                                s[0], s[1], dist[idx(s[0], s[1])], walk[idx(s[0], s[1])], 100 * share(idx(s[0], s[1]), dIn, dOut)));
                    }
                }
            }
            info.eliteSpots[z] = spots.toArray(new int[0][]);
        }
    }

    /** Walking distance (tiles) inside zone z from a tile (a gate tile at its edge counts), -1 where it cannot go. */
    private int[] zoneDistance(int z, int[] from) {
        int n = cols * rows;
        int[] dist = new int[n];
        Arrays.fill(dist, -1);
        int[] queue = new int[n];
        int head = 0, tail = 0;
        int s = idx(Math.max(0, Math.min(cols - 1, from[0])), Math.max(0, Math.min(rows - 1, from[1])));
        dist[s] = 0;
        queue[tail++] = s;
        while (head < tail) {
            int i = queue[head++];
            int c = i % cols, r = i / cols;
            int[] nb = {c > 0 ? i - 1 : -1, c < cols - 1 ? i + 1 : -1, r > 0 ? i - cols : -1, r < rows - 1 ? i + cols : -1};
            for (int j : nb) {
                if (j >= 0 && dist[j] < 0 && walkable(j) && ((tzone[j] & 255) == z || (obstacle[j] & 255) == com.example.app.tile.Tiles.GATE)) {
                    dist[j] = dist[i] + 1;
                    queue[tail++] = j;
                }
            }
        }
        return dist;
    }

    /** Walking distance (tiles) inside zone z from its road (the world report's elite spots, 4.18.1), -1 where it cannot go. */
    private int[] roadWalk(int z) {
        int n = cols * rows;
        int[] dist = new int[n];
        Arrays.fill(dist, -1);
        int[] queue = new int[n];
        int head = 0, tail = 0;
        for (int i = 0; i < n; i++) {
            if (road[i] && (tzone[i] & 255) == z) {
                dist[i] = 0;
                queue[tail++] = i;
            }
        }
        while (head < tail) {
            int i = queue[head++];
            int c = i % cols, r = i / cols;
            int[] nb = {c > 0 ? i - 1 : -1, c < cols - 1 ? i + 1 : -1, r > 0 ? i - cols : -1, r < rows - 1 ? i + cols : -1};
            for (int j : nb) {
                if (j >= 0 && dist[j] < 0 && walkable(j) && (tzone[j] & 255) == z) {
                    dist[j] = dist[i] + 1;
                    queue[tail++] = j;
                }
            }
        }
        return dist;
    }

    /**
     * Straight-line distance (tiles, within about 8%) from every tile to the nearest tile where a grid field is 0
     * (4.18.1, elite spots: the grid field counts a diagonal step as two, so 40 grid steps can be 28 tiles away).
     * Chamfer 3-4 in two passes.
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
    private List<int[]> pickClearings(int z, int count, int away, int apart0, int[] dist, Random pick, java.util.function.IntPredicate accept) {
        int n = cols * rows;
        List<Integer> cand = new ArrayList<>();
        int need = away;
        while (true) {
            cand.clear();
            for (int i = 0; i < n; i++) {
                if ((tzone[i] & 255) == z && tcls[i] == LAND && dist[i] >= need && roostable(i) && accept.test(i)) {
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

    /** Grid distance (tiles) of every tile to the road, the gates, the start, the bosses, the gate guards and more. */
    private int[] awayField(WorldInfo info, List<int[]> more) {
        int n = cols * rows;
        int[] dist = new int[n];
        Arrays.fill(dist, -1);
        int[] queue = new int[n];
        int head = 0, tail = 0;
        for (int i = 0; i < n; i++) {
            if (road[i] || (obstacle[i] & 255) == com.example.app.tile.Tiles.GATE) {
                dist[i] = 0;
                queue[tail++] = i;
            }
        }
        List<int[]> spots = new ArrayList<>(more);
        spots.add(new int[]{info.startCol, info.startRow});
        for (int[] b : info.boss) {
            if (b != null) {
                spots.add(b);
            }
        }
        for (WorldInfo.Gate g : info.gates) {
            if (g.guard != null) {
                spots.add(g.guard);
            }
        }
        for (int[] s : spots) {
            int i = idx(Math.max(0, Math.min(cols - 1, s[0])), Math.max(0, Math.min(rows - 1, s[1])));
            if (dist[i] < 0) {
                dist[i] = 0;
                queue[tail++] = i;
            }
        }
        while (head < tail) {
            int i = queue[head++];
            int c = i % cols, r = i / cols;
            int[] nb = {c > 0 ? i - 1 : -1, c < cols - 1 ? i + 1 : -1, r > 0 ? i - cols : -1, r < rows - 1 ? i + cols : -1};
            for (int j : nb) {
                if (j >= 0 && dist[j] < 0) {
                    dist[j] = dist[i] + 1;
                    queue[tail++] = j;
                }
            }
        }
        return dist;
    }

    /** A clearing spot: the tile and its 8 neighbours are walkable with no obstacle. */
    private boolean roostable(int i) {
        int c = i % cols, r = i / cols;
        if (c < 2 || r < 2 || c >= cols - 2 || r >= rows - 2) {
            return false;
        }
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                int j = idx(c + dx, r + dy);
                if (!walkableClosed(j) || tcls[j] != LAND || (tzone[j] & 255) != (tzone[i] & 255)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static long sourceHashSeed(String hash) {
        return hash == null ? 7 : hash.hashCode() * 31L + 7;
    }

    // ================================================================== 11. ROAD WAYPOINTS

    /** Path along the road (gates passable) from the start to the final boss, every 8 tiles. */
    private void writeRoadWaypoints(WorldInfo info) throws IOException {
        int[] last = info.boss[zones - 1];
        if (last == null) {
            return;
        }
        int n = cols * rows;
        int[] prev = new int[n];
        Arrays.fill(prev, -2);
        int[] queue = new int[n];
        int head = 0, tail = 0;
        int s = idx(info.startCol, info.startRow), goal = idx(last[0], last[1]);
        prev[s] = -1;
        queue[tail++] = s;
        // First pass prefers road tiles: BFS over road + gates; fallback over everything walkable
        for (int pass = 0; pass < 2 && prev[goal] == -2; pass++) {
            Arrays.fill(prev, -2);
            head = 0;
            tail = 0;
            prev[s] = -1;
            queue[tail++] = s;
            while (head < tail) {
                int i = queue[head++];
                if (i == goal) {
                    break;
                }
                int c = i % cols, r = i / cols;
                int[] nb = {c > 0 ? i - 1 : -1, c < cols - 1 ? i + 1 : -1, r > 0 ? i - cols : -1, r < rows - 1 ? i + cols : -1};
                for (int j : nb) {
                    if (j >= 0 && prev[j] == -2 && walkable(j) && tgate[j] < zones - 1
                            && (pass == 1 || road[j] || (obstacle[j] & 255) == com.example.app.tile.Tiles.GATE || Math.hypot(j % cols - info.startCol, j / cols - info.startRow) < 8
                            || Math.hypot(j % cols - last[0], j / cols - last[1]) < 16)) {
                        prev[j] = i;
                        queue[tail++] = j;
                    }
                }
            }
        }
        if (prev[goal] == -2) {
            report.add("WARNING: no path from the start to the final boss");
            return;
        }
        List<int[]> path = new ArrayList<>();
        for (int i = goal; i >= 0; i = prev[i]) {
            path.add(new int[]{i % cols, i / cols});
        }
        Collections.reverse(path);
        List<String> lines = new ArrayList<>();
        for (int k = 0; k < path.size(); k += 8) {
            lines.add(path.get(k)[0] + "," + path.get(k)[1]);
        }
        lines.add(last[0] + "," + last[1]);
        Files.createDirectories(info.dir);
        Files.write(info.dir.resolve("road.txt"), lines);
        report.add(String.format("Road from start to the final boss: %d tiles (%.1f min of running)", path.size(), path.size() / 4.48 / 60));
    }
}
