package com.example.app.world;

import com.example.app.core.Pixels;
import com.example.app.tile.Tiles;
import com.example.app.utils.FileUtils;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;

/**
 * On-disk format of a streamed world, in {@code <user home>/.myapp/theDarkCultsHope/worlds/<name>/}:
 * <ul>
 *   <li>{@code world.properties}: size, zones (names, biomes, boss arenas, gate centers), start, source hash;</li>
 *   <li>{@code r_<rx>_<ry>.bin}: one 64x64 region, DEFLATE of 4 x 4096 bytes (ground, decor, obstacle, zone
 *       with 255 = no zone and 64 + gate id on gate tiles). A missing region is open sea;</li>
 *   <li>{@code overview.png}: one pixel per few tiles, for the minimap and the world map.</li>
 * </ul>
 */
public final class WorldFormat {

    public static final int REGION = 64;
    public static final int VERSION = 2;

    private WorldFormat() {
    }

    public static Path worldDir(String name) throws IOException {
        return FileUtils.getUserGameDir("worlds/" + name);
    }

    private static Path regionFile(Path dir, int rx, int ry) {
        return dir.resolve("r_" + rx + "_" + ry + ".bin");
    }

    public static byte[][] readRegion(Path dir, int rx, int ry) {
        int n = REGION * REGION;
        byte[][] layers = new byte[4][n];
        Path f = regionFile(dir, rx, ry);
        if (!Files.exists(f)) {
            Arrays.fill(layers[0], (byte) Tiles.WATER);
            Arrays.fill(layers[3], (byte) 255);
            return layers;
        }
        try (DataInputStream in = new DataInputStream(new InflaterInputStream(new BufferedInputStream(Files.newInputStream(f))))) {
            for (byte[] layer : layers) {
                in.readFully(layer);
            }
        } catch (IOException e) {
            forget(dir);
            throw new UncheckedIOException("Cannot read region " + f + ": the world is built again at the next start", e);
        }
        return layers;
    }

    /** A region is damaged: without its index, the world counts as not built and the next adventure builds it again. */
    private static void forget(Path dir) {
        try {
            Files.deleteIfExists(dir.resolve("world.properties"));
        } catch (IOException e) {
            System.err.println("Could not forget the damaged world: " + e);
        }
    }

    /**
     * Write a whole map (arrays of cols x rows, index col + row * cols) as regions. Regions that are only
     * sea are not written. zone: -1 = no zone.
     */
    public static void writeRegions(Path dir, int cols, int rows, byte[] ground, byte[] decor, byte[] obstacle,
            byte[] zone) throws IOException {
        Files.createDirectories(dir);
        try (var old = Files.list(dir)) {
            for (Path p : old.toList()) {
                if (p.getFileName().toString().startsWith("r_")) {
                    Files.delete(p);
                }
            }
        }
        int n = REGION * REGION;
        for (int ry = 0; ry * REGION < rows; ry++) {
            for (int rx = 0; rx * REGION < cols; rx++) {
                byte[][] layers = new byte[4][n];
                boolean onlySea = true;
                for (int y = 0; y < REGION; y++) {
                    for (int x = 0; x < REGION; x++) {
                        int c = rx * REGION + x, r = ry * REGION + y;
                        int li = x + y * REGION;
                        if (c >= cols || r >= rows) {
                            layers[0][li] = (byte) Tiles.WATER;
                            layers[3][li] = (byte) 255;
                            continue;
                        }
                        int i = c + r * cols;
                        layers[0][li] = ground[i];
                        layers[1][li] = decor[i];
                        layers[2][li] = obstacle[i];
                        layers[3][li] = zone[i];
                        if ((ground[i] & 255) != Tiles.WATER || decor[i] != 0 || obstacle[i] != 0 || zone[i] != (byte) 255) {
                            onlySea = false;
                        }
                    }
                }
                if (onlySea) {
                    continue;
                }
                try (DataOutputStream out = new DataOutputStream(new DeflaterOutputStream(new BufferedOutputStream(Files.newOutputStream(regionFile(dir, rx, ry)))))) {
                    for (byte[] layer : layers) {
                        out.write(layer);
                    }
                }
            }
        }
    }

    public static void writeOverview(Path dir, Pixels image) throws IOException {
        Pixels.png().write(image, overviewFile(dir));
    }

    /** The overview picture of a world (the display reads it). */
    public static Path overviewFile(Path dir) {
        return dir.resolve("overview.png");
    }
}
