package com.example.app.game;

import com.example.app.tile.TileManager;
import com.example.app.tile.Tiles;
import com.example.app.utils.FileUtils;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * Zones of an adventure map, read from two files next to the map:
 * <ul>
 *   <li>{@code <map>.zones}: one line per map row, one character per tile:
 *       '0'..'3' = zone of the tile, '.' = no zone (walls, outside).</li>
 *   <li>{@code <map>.layout}: properties {@code start=col,row}, {@code boss.0=col,row} ... {@code boss.3=col,row},
 *       optional {@code name.0=Zone name}.</li>
 * </ul>
 * Gates are the GATE tiles (id 13) of the map; a gate opens when the boss of the zone written on its tile dies.
 * Any layout works (straight, circular, spiral...) as long as the files agree with the map.
 */
public final class ZoneMap {

    public static final int ZONES = 4;

    public final int cols, rows;
    private final byte[] zone;
    public int startCol, startRow;
    public final int[][] bossTile = new int[ZONES][];
    public final String[] names = AdventureLayout.ZONE_NAMES.clone();

    private final List<List<int[]>> gates = new ArrayList<>();      // {col, row, layer}
    private final List<int[]> walkable = new ArrayList<>();         // tile indices per zone

    private ZoneMap(int cols, int rows) {
        this.cols = cols;
        this.rows = rows;
        this.zone = new byte[cols * rows];
        java.util.Arrays.fill(zone, (byte) -1);
    }

    public static ZoneMap load(String mapName, TileManager tm) {
        ZoneMap zm = new ZoneMap(tm.getMaxWorldCol(), tm.getMaxWorldRow());
        try (InputStream is = FileUtils.loadFile("maps", mapName + ".zones");
             BufferedReader br = new BufferedReader(new InputStreamReader(is))) {
            String line;
            int row = 0;
            while ((line = br.readLine()) != null && row < zm.rows) {
                line = line.strip();
                for (int col = 0; col < Math.min(line.length(), zm.cols); col++) {
                    char ch = line.charAt(col);
                    if (ch >= '0' && ch < '0' + ZONES) {
                        zm.zone[col + row * zm.cols] = (byte) (ch - '0');
                    }
                }
                row++;
            }
        } catch (Exception e) {
            throw new IllegalStateException("Missing or invalid maps/" + mapName + ".zones", e);
        }
        try (InputStream is = FileUtils.loadFile("maps", mapName + ".layout")) {
            Properties p = new Properties();
            p.load(is);
            int[] start = parse(p.getProperty("start"));
            zm.startCol = start[0];
            zm.startRow = start[1];
            for (int z = 0; z < ZONES; z++) {
                String b = p.getProperty("boss." + z);
                zm.bossTile[z] = b == null ? null : parse(b);
                zm.names[z] = p.getProperty("name." + z, zm.names[z]);
            }
        } catch (Exception e) {
            throw new IllegalStateException("Missing or invalid maps/" + mapName + ".layout", e);
        }
        zm.index(tm);
        return zm;
    }

    private static int[] parse(String s) {
        String[] parts = s.split(",");
        return new int[]{Integer.parseInt(parts[0].trim()), Integer.parseInt(parts[1].trim())};
    }

    private void index(TileManager tm) {
        for (int z = 0; z < ZONES; z++) {
            gates.add(new ArrayList<>());
        }
        List<List<Integer>> perZone = new ArrayList<>();
        for (int z = 0; z < ZONES; z++) {
            perZone.add(new ArrayList<>());
        }
        int layers = tm.getLayerCount();
        for (int row = 0; row < rows; row++) {
            for (int col = 0; col < cols; col++) {
                int z = zoneAt(col, row);
                if (z < 0) {
                    continue;
                }
                for (int l = 0; l < layers; l++) {
                    if (tm.tileMap.getTileNum(col, row, l) == Tiles.GATE) {
                        gates.get(z).add(new int[]{col, row, l});
                    }
                }
                if (!tm.isSolidTile(col, row)) {
                    perZone.get(z).add(col + row * cols);
                }
            }
        }
        for (List<Integer> list : perZone) {
            walkable.add(list.stream().mapToInt(Integer::intValue).toArray());
        }
    }

    public int zoneAt(int col, int row) {
        if (col < 0 || row < 0 || col >= cols || row >= rows) {
            return -1;
        }
        return zone[col + row * cols];
    }

    public int zoneAtWorld(double x, double y, int ts) {
        return zoneAt((int) (x / ts), (int) (y / ts));
    }

    /** Walkable tile indices (col + row * cols) of a zone. */
    public int[] walkableTiles(int z) {
        return walkable.get(z);
    }

    /** Gate tiles {col, row, layer} opened by the boss of zone z. */
    public List<int[]> gateTiles(int z) {
        return gates.get(z);
    }

    /** Center of the gates of zone z in tiles, or null when the zone has no gate. */
    public double[] gateCenter(int z) {
        List<int[]> g = gates.get(z);
        if (g.isEmpty()) {
            return null;
        }
        double c = 0, r = 0;
        for (int[] t : g) {
            c += t[0];
            r += t[1];
        }
        return new double[]{c / g.size(), r / g.size()};
    }
}
