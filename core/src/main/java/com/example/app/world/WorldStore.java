package com.example.app.world;

import com.example.app.core.Pixels;
import com.example.app.tile.Tiles;
import com.example.app.utils.FileUtils;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;

/**
 * Builds streamed worlds from their source and caches them in the user folder.
 * A world is rebuilt only when its source (or the format version) changes.
 */
public final class WorldStore {

    private WorldStore() {
    }

    static String hash(byte[]... parts) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update(String.valueOf(WorldFormat.VERSION).getBytes());
            for (byte[] p : parts) {
                md.update(p);
            }
            return HexFormat.of().formatHex(md.digest()).substring(0, 16);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    static byte[] resource(String dir, String name) throws IOException {
        try (InputStream in = FileUtils.loadFile(dir, name)) {
            return in.readAllBytes();
        }
    }

    /** Cached world if it was built from the same source, else null. */
    static WorldInfo cached(String name, String sourceHash) throws IOException {
        Path dir = WorldFormat.worldDir(name);
        if (!Files.exists(dir.resolve("world.properties"))) {
            return null;
        }
        WorldInfo info;
        try {
            info = WorldInfo.read(dir);
        } catch (RuntimeException e) {
            System.err.println("The built world in " + dir + " is damaged, it is built again: " + e);
            return null;
        }
        if (info.version != WorldFormat.VERSION || !info.sourceHash.equals(sourceHash) || info.layoutHash.isEmpty()) {
            return null;
        }
        return info;
    }

    // ------------------------------------------------------------------ PICTURE WORLD

    /** Name of the adventure world (folder in the cache, picture maps/world.png). */
    public static final String WORLD = "world";

    /** The world picture: the user folder copy (maps/world.png) wins over the one in the game. */
    public static byte[] pictureBytes() throws IOException {
        return resource("maps", WORLD + ".png");
    }

    private static String pictureHash(byte[] bytes) {
        return hash(bytes, String.valueOf(WorldBuilder.VERSION).getBytes());
    }

    /** Layout id: the picture and the last builder version that changed the layout (the world id of older saves). */
    private static String layoutHash(byte[] bytes) {
        return hash(bytes, String.valueOf(WorldBuilder.LAYOUT_VERSION).getBytes());
    }

    /**
     * Debug mode: the island built from a world.png saved while the game runs (5.4.7, debug.LiveWorld), used instead of the
     * picture's for the rest of the run. Null without the debug mode. Set on the game thread.
     */
    private static volatile WorldInfo live;

    /** Debug mode, game thread: the island of a live world.png save, used from now on. */
    public static void useLive(WorldInfo info) {
        live = info;
    }

    /** Debug mode: the island the game uses now (a live one, else the picture's if built), never built here; or null. */
    public static WorldInfo current() throws IOException {
        WorldInfo l = live;
        return l != null ? l : cached(WORLD, pictureHash(pictureBytes()));
    }

    /** Debug mode, off the game thread: an island built from these picture bytes into the cache folder `name` (seconds). */
    public static WorldInfo buildLive(byte[] bytes, String name, java.util.List<String> report) throws IOException {
        Pixels img = Pixels.png().read(bytes);
        return WorldBuilder.build(img, WorldFormat.worldDir(name), pictureHash(bytes), layoutHash(bytes), null, report);
    }

    /** The layout id an island built from these picture bytes would have. */
    public static String layoutOf(byte[] bytes) {
        return layoutHash(bytes);
    }

    /** The adventure world if it is already built from the current picture, else null. */
    public static WorldInfo cachedWorld() throws IOException {
        WorldInfo l = live;
        if (l != null) {
            return l;
        }
        return cached(WORLD, pictureHash(pictureBytes()));
    }

    /** Build the adventure world from the picture (a few seconds); the report is saved next to it. */
    public static WorldInfo buildWorld(WorldBuilder.Progress progress, java.util.List<String> report) throws IOException {
        byte[] bytes = pictureBytes();
        Pixels img = Pixels.png().read(bytes);
        WorldInfo info = WorldBuilder.build(img, WorldFormat.worldDir(WORLD), pictureHash(bytes), layoutHash(bytes), progress, report);
        Files.write(info.dir.resolve("build_report.txt"), report);
        return info;
    }

    /** Cached world, or built now (blocking). */
    public static WorldInfo ensureWorld() throws IOException {
        WorldInfo info = cachedWorld();     // a live island (debug mode) first
        return info != null ? info : buildWorld(null, new java.util.ArrayList<>());
    }

    /** Center of the gate tiles of each zone. */
    public static int[][] gateCenters(int cols, int rows, byte[] obstacle, byte[] zone, int zones) {
        long[] sx = new long[zones], sy = new long[zones], count = new long[zones];
        for (int i = 0; i < cols * rows; i++) {
            if ((obstacle[i] & 255) == Tiles.GATE && zone[i] != (byte) 255) {
                int z = zone[i] & 255;
                if (z < zones) {
                    sx[z] += i % cols;
                    sy[z] += i / cols;
                    count[z]++;
                }
            }
        }
        int[][] out = new int[zones][];
        for (int z = 0; z < zones; z++) {
            if (count[z] > 0) {
                out[z] = new int[]{(int) (sx[z] / count[z]), (int) (sy[z] / count[z])};
            }
        }
        return out;
    }

    /** Write regions, overview and world.properties. */
    public static void save(WorldInfo w, byte[] ground, byte[] decor, byte[] obstacle, byte[] zone) throws IOException {
        WorldFormat.writeRegions(w.dir, w.cols, w.rows, ground, decor, obstacle, zone);
        w.overviewScale = Math.max(1, (int) Math.ceil(Math.max(w.cols, w.rows) / 700.0));
        WorldFormat.writeOverview(w.dir, overview(w.cols, w.rows, w.overviewScale, ground, decor, obstacle));
        w.write();
    }

    /** Small picture of the world, one pixel per `scale` tiles. */
    public static Pixels overview(int cols, int rows, int scale, byte[] ground, byte[] decor, byte[] obstacle) {
        int w = (cols + scale - 1) / scale, h = (rows + scale - 1) / scale;
        Pixels img = new Pixels(w, h);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int c = Math.min(cols - 1, x * scale + scale / 2), r = Math.min(rows - 1, y * scale + scale / 2);
                int i = c + r * cols;
                int id = obstacle[i] != 0 ? obstacle[i] & 255 : (decor[i] != 0 && (decor[i] & 255) != Tiles.FLOWERS ? decor[i] & 255 : ground[i] & 255);
                img.set(x, y, TileColors.of(id));
            }
        }
        return img;
    }
}
