package com.example.app.world;

import com.example.app.tile.TileMap;
import com.example.app.tile.Tiles;
import com.example.app.utils.FileUtils;

import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Properties;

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
        WorldInfo info = WorldInfo.read(dir);
        if (info.version != WorldFormat.VERSION || !info.sourceHash.equals(sourceHash)) {
            return null;
        }
        return info;
    }

    // ------------------------------------------------------------------ CLASSIC MAP SOURCE

    /** Streamed version of a classic text map with its .zones / .layout side files. */
    public static WorldInfo ensureClassic(String mapName, String[] biomes) throws IOException {
        byte[] map = resource("maps", mapName);
        byte[] zones = resource("maps", mapName + ".zones");
        byte[] layout = resource("maps", mapName + ".layout");
        String h = hash(map, zones, layout);
        WorldInfo info = cached(mapName, h);
        if (info != null) {
            return info;
        }

        int[] dims = FileUtils.getMapDimensions(mapName);
        TileMap tm = new TileMap(dims[0], dims[1], dims[2]);
        FileUtils.loadMap(tm, mapName);
        int cols = tm.getMaxCol(), rows = tm.getMaxRow(), n = cols * rows;
        byte[] ground = new byte[n], decor = new byte[n], obstacle = new byte[n], zone = new byte[n];
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                int i = c + r * cols;
                ground[i] = (byte) tm.getTileNum(c, r, 0);
                decor[i] = (byte) (tm.getLayerCount() > 1 ? tm.getTileNum(c, r, 1) : 0);
                obstacle[i] = (byte) (tm.getLayerCount() > 2 ? tm.getTileNum(c, r, 2) : 0);
                zone[i] = (byte) 255;
            }
        }
        try (BufferedReader br = new BufferedReader(new InputStreamReader(new java.io.ByteArrayInputStream(zones)))) {
            String line;
            int r = 0;
            while ((line = br.readLine()) != null && r < rows) {
                line = line.strip();
                for (int c = 0; c < Math.min(cols, line.length()); c++) {
                    char ch = line.charAt(c);
                    if (ch >= '0' && ch <= '9') {
                        zone[c + r * cols] = (byte) (ch - '0');
                    }
                }
                r++;
            }
        }
        Properties p = new Properties();
        p.load(new java.io.ByteArrayInputStream(layout));

        WorldInfo w = new WorldInfo(WorldFormat.worldDir(mapName));
        w.sourceHash = h;
        w.cols = cols;
        w.rows = rows;
        int maxZone = 0;
        for (byte b : zone) {
            if (b != (byte) 255) {
                maxZone = Math.max(maxZone, b & 255);
            }
        }
        w.setZones(maxZone + 1);
        String[] start = p.getProperty("start").split(",");
        w.startCol = Integer.parseInt(start[0].trim());
        w.startRow = Integer.parseInt(start[1].trim());
        for (int z = 0; z < w.zones; z++) {
            w.names[z] = p.getProperty("name." + z, "Zone " + (z + 1));
            w.biomes[z] = z < biomes.length ? biomes[z] : "meadow";
            String b = p.getProperty("boss." + z);
            if (b != null) {
                String[] bp = b.split(",");
                w.boss[z] = new int[]{Integer.parseInt(bp[0].trim()), Integer.parseInt(bp[1].trim())};
            }
        }
        w.gate = gateCenters(cols, rows, obstacle, zone, w.zones);
        save(w, ground, decor, obstacle, zone);
        return w;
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
    public static BufferedImage overview(int cols, int rows, int scale, byte[] ground, byte[] decor, byte[] obstacle) {
        int w = (cols + scale - 1) / scale, h = (rows + scale - 1) / scale;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int c = Math.min(cols - 1, x * scale + scale / 2), r = Math.min(rows - 1, y * scale + scale / 2);
                int i = c + r * cols;
                int id = obstacle[i] != 0 ? obstacle[i] & 255 : (decor[i] != 0 && (decor[i] & 255) != Tiles.FLOWERS ? decor[i] & 255 : ground[i] & 255);
                img.setRGB(x, y, TileColors.of(id));
            }
        }
        return img;
    }
}
