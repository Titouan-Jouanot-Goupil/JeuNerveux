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
    /** Id of the layout (tiles, zones, gates): the explored map and the side gates of a save belong to it. */
    public String layoutHash = "";
    public int cols, rows;
    public int zones;
    public int startCol, startRow;
    public String[] names = new String[0];
    public String[] biomes = new String[0];
    /** Boss arena center per zone (null = no boss). */
    public int[][] boss = new int[0][];
    /** Center of the gates a zone's boss opens (null = no gate, e.g. the last zone). */
    public int[][] gate = new int[0][];
    /** Every gate: route gates have the id of the zone whose boss opens them (0..zones-2), side gates come after. */
    public final java.util.List<Gate> gates = new java.util.ArrayList<>();
    /** Islets with no zone: col, row, radius (tiles). */
    public final java.util.List<int[]> islands = new java.util.ArrayList<>();
    /** Hidden merchant roosts per zone: roosts[zone][k] = {col, row} (up to 3 per zone). */
    public int[][][] roosts = new int[0][][];
    /** Tiles per pixel of overview.png. */
    public int overviewScale = 1;

    /** Zone byte of a gate tile: GATE_BASE + gate id. */
    public static final int GATE_BASE = 64;

    /**
     * A gate between zones a &lt; b. Route gates follow the zone order (opened by zone a's boss); side gates join two
     * zones that touch out of order and open when their mini boss (standing on {@code guard}, in zone a) falls.
     */
    public static final class Gate {
        public final int id, a, b;
        public final boolean route;
        public int[] center, guard;
        /** A mini boss lair (4.16.0): no tiles to open, a == b, the mini boss stands on {@code guard}. */
        public boolean lair;

        public Gate(int id, int a, int b, boolean route) {
            this.id = id;
            this.a = a;
            this.b = b;
            this.route = route;
        }
    }

    /**
     * Mini boss lairs (4.16.0): a zone with fewer side gates than mini bosses gets one lair per missing mini boss, a
     * clearing off the road chosen by the builder ({@code zone.<z>.lair.<k>}). Each is a {@link Gate} with no tiles
     * (a == b) and an id after every gate's, so the guard code treats it as a side gate that opens nothing.
     */
    public final java.util.List<Gate> lairs = new java.util.ArrayList<>();

    /**
     * Elite spots (4.17.0, the user): eliteSpots[zone][k] = {col, row}, a clearing off the road past the zone's first
     * quarter where an elite always stands (back 5 minutes after a kill), ordered along the road: spot k holds the
     * zone's k-th weakest elite ({@code zone.<z>.elite.<k>}).
     */
    public int[][][] eliteSpots = new int[0][][];

    /** Elite spots of zone z (none: an empty array). */
    public int[][] eliteSpotsOf(int z) {
        return z >= 0 && z < eliteSpots.length && eliteSpots[z] != null ? eliteSpots[z] : new int[0][];
    }

    /** Gate or lair by id, or null. */
    public Gate gateById(int id) {
        for (Gate g : gates) {
            if (g.id == id) {
                return g;
            }
        }
        for (Gate g : lairs) {
            if (g.id == id) {
                return g;
            }
        }
        return null;
    }

    /** Side gates, then the lairs (a zone's mini bosses stand in this order). */
    public java.util.List<Gate> sideGates() {
        java.util.List<Gate> list = new java.util.ArrayList<>(gates.stream().filter(g -> !g.route).toList());
        list.addAll(lairs);
        return java.util.List.copyOf(list);
    }

    /** Side gates of zone z (its mini bosses stand there, in zone z). */
    public int sideGatesOf(int z) {
        return (int) gates.stream().filter(g -> !g.route && g.a == z).count();
    }

    /** Add a lair in zone z on that tile, with the next free id. */
    public Gate addLair(int z, int col, int row) {
        int id = 0;
        for (Gate g : gates) {
            id = Math.max(id, g.id + 1);
        }
        for (Gate g : lairs) {
            id = Math.max(id, g.id + 1);
        }
        Gate lair = new Gate(id, z, z, false);
        lair.lair = true;
        lair.guard = new int[]{col, row};
        lairs.add(lair);
        return lair;
    }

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
        w.layoutHash = p.getProperty("layoutHash", "");     // worlds built before 3.7.0 have none: rebuilt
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
        int ng = Integer.parseInt(p.getProperty("gates", "0"));
        for (int k = 0; k < ng; k++) {
            String g = "gate." + k + ".";
            Gate gate = new Gate(Integer.parseInt(p.getProperty(g + "id")), Integer.parseInt(p.getProperty(g + "a")),
                    Integer.parseInt(p.getProperty(g + "b")), Boolean.parseBoolean(p.getProperty(g + "route")));
            gate.center = pair(p.getProperty(g + "center"));
            gate.guard = pair(p.getProperty(g + "guard"));
            w.gates.add(gate);
        }
        int ni = Integer.parseInt(p.getProperty("islands", "0"));
        for (int k = 0; k < ni; k++) {
            String[] s = p.getProperty("island." + k).split(",");
            w.islands.add(new int[]{Integer.parseInt(s[0].trim()), Integer.parseInt(s[1].trim()), Integer.parseInt(s[2].trim())});
        }
        w.roosts = new int[w.zones][][];
        for (int z = 0; z < w.zones; z++) {
            java.util.List<int[]> list = new java.util.ArrayList<>();
            for (int k = 0; ; k++) {
                int[] r = pair(p.getProperty("zone." + z + ".roost." + k));
                if (r == null) {
                    break;
                }
                list.add(r);
            }
            w.roosts[z] = list.toArray(new int[0][]);
        }
        for (int z = 0; z < w.zones; z++) {
            for (int k = 0; ; k++) {
                int[] l = pair(p.getProperty("zone." + z + ".lair." + k));
                if (l == null) {
                    break;
                }
                w.addLair(z, l[0], l[1]);
            }
        }
        w.eliteSpots = new int[w.zones][][];
        for (int z = 0; z < w.zones; z++) {
            java.util.List<int[]> list = new java.util.ArrayList<>();
            for (int k = 0; ; k++) {
                int[] e = pair(p.getProperty("zone." + z + ".elite." + k));
                if (e == null) {
                    break;
                }
                list.add(e);
            }
            w.eliteSpots[z] = list.toArray(new int[0][]);
        }
        return w;
    }

    public void write() throws IOException {
        Properties p = new Properties();
        p.setProperty("version", String.valueOf(version));
        p.setProperty("sourceHash", sourceHash);
        p.setProperty("layoutHash", layoutHash == null || layoutHash.isEmpty() ? sourceHash : layoutHash);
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
        p.setProperty("gates", String.valueOf(gates.size()));
        for (int k = 0; k < gates.size(); k++) {
            Gate gate = gates.get(k);
            String g = "gate." + k + ".";
            p.setProperty(g + "id", String.valueOf(gate.id));
            p.setProperty(g + "a", String.valueOf(gate.a));
            p.setProperty(g + "b", String.valueOf(gate.b));
            p.setProperty(g + "route", String.valueOf(gate.route));
            p.setProperty(g + "center", pair(gate.center));
            p.setProperty(g + "guard", pair(gate.guard));
        }
        p.setProperty("islands", String.valueOf(islands.size()));
        for (int k = 0; k < islands.size(); k++) {
            int[] s = islands.get(k);
            p.setProperty("island." + k, s[0] + "," + s[1] + "," + s[2]);
        }
        for (int z = 0; z < roosts.length; z++) {
            for (int k = 0; roosts[z] != null && k < roosts[z].length; k++) {
                p.setProperty("zone." + z + ".roost." + k, pair(roosts[z][k]));
            }
        }
        int[] lairsIn = new int[Math.max(1, zones)];
        for (Gate l : lairs) {
            p.setProperty("zone." + l.a + ".lair." + lairsIn[l.a]++, pair(l.guard));
        }
        for (int z = 0; z < eliteSpots.length; z++) {
            for (int k = 0; eliteSpots[z] != null && k < eliteSpots[z].length; k++) {
                p.setProperty("zone." + z + ".elite." + k, pair(eliteSpots[z][k]));
            }
        }
        Files.createDirectories(dir);
        try (OutputStream out = Files.newOutputStream(dir.resolve("world.properties"))) {
            p.store(out, "JeuNerveux world");
        }
    }
}
