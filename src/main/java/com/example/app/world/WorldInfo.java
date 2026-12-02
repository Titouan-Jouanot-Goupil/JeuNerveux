package com.example.app.world;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Description of a streamed world ({@code world.properties}). Tile coordinates are (col, row). */
public final class WorldInfo {

    public final Path dir;
    public int version = WorldFormat.VERSION;
    public String sourceHash = "";
    public int cols, rows;
    public int zones;
    public int startCol, startRow;
    public String[] names = new String[0];
    public String[] biomes = new String[0];
    /** Boss arena center per zone (null = no boss). */
    public int[][] boss = new int[0][];
    /** Center of the gates a zone's boss opens (null = no gate, e.g. the last zone). */
    public int[][] gate = new int[0][];
    /** Tiles per pixel of overview.png. */
    public int overviewScale = 1;

    public WorldInfo(Path dir) {
        this.dir = dir;
    }

    public void setZones(int n) {
        zones = n;
        names = new String[n];
        biomes = new String[n];
        boss = new int[n][];
        gate = new int[n][];
    }

    private static int[] pair(String s) {
        if (s == null || s.isBlank()) {
            return null;
        }
        String[] p = s.split(",");
        return new int[]{Integer.parseInt(p[0].trim()), Integer.parseInt(p[1].trim())};
    }

    private static String pair(int[] p) {
        return p == null ? "" : p[0] + "," + p[1];
    }

    public static WorldInfo read(Path dir) throws IOException {
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(dir.resolve("world.properties"))) {
            p.load(in);
        }
        WorldInfo w = new WorldInfo(dir);
        w.version = Integer.parseInt(p.getProperty("version", "0"));
        w.sourceHash = p.getProperty("sourceHash", "");
        w.cols = Integer.parseInt(p.getProperty("cols"));
        w.rows = Integer.parseInt(p.getProperty("rows"));
        w.overviewScale = Integer.parseInt(p.getProperty("overviewScale", "1"));
        int[] start = pair(p.getProperty("start"));
        w.startCol = start[0];
        w.startRow = start[1];
        w.setZones(Integer.parseInt(p.getProperty("zones")));
        for (int z = 0; z < w.zones; z++) {
            w.names[z] = p.getProperty("zone." + z + ".name", "Zone " + (z + 1));
            w.biomes[z] = p.getProperty("zone." + z + ".biome", "meadow");
            w.boss[z] = pair(p.getProperty("zone." + z + ".boss"));
            w.gate[z] = pair(p.getProperty("zone." + z + ".gate"));
        }
        return w;
    }

    public void write() throws IOException {
        Properties p = new Properties();
        p.setProperty("version", String.valueOf(version));
        p.setProperty("sourceHash", sourceHash);
        p.setProperty("cols", String.valueOf(cols));
        p.setProperty("rows", String.valueOf(rows));
        p.setProperty("overviewScale", String.valueOf(overviewScale));
        p.setProperty("start", startCol + "," + startRow);
        p.setProperty("zones", String.valueOf(zones));
        for (int z = 0; z < zones; z++) {
            p.setProperty("zone." + z + ".name", names[z] == null ? "Zone " + (z + 1) : names[z]);
            p.setProperty("zone." + z + ".biome", biomes[z] == null ? "meadow" : biomes[z]);
            p.setProperty("zone." + z + ".boss", pair(boss[z]));
            p.setProperty("zone." + z + ".gate", pair(gate[z]));
        }
        Files.createDirectories(dir);
        try (OutputStream out = Files.newOutputStream(dir.resolve("world.properties"))) {
            p.store(out, "JeuNerveux world");
        }
    }
}
