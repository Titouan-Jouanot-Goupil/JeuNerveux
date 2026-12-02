package com.example.app.tools;

import com.example.app.game.AdventureLayout;

import java.io.File;
import java.io.PrintWriter;
import java.util.ArrayDeque;
import java.util.Random;

import static com.example.app.tile.Tiles.*;

/**
 * Dev tool: generates the map files (same text format as the editor: "ground:decor:obstacle" per tile).
 *   java -cp build/classes/java/main com.example.app.tools.MapGenerator src/main/resources/maps
 * Output: "adventure" (4 zones, see AdventureLayout) and "arena" (Endless Survival).
 * Generation is seeded, so the result is always the same; the files can then be edited in the map editor.
 */
public final class MapGenerator {

    private final int cols, rows;
    private final int[][] ground, decor, obstacle;
    private final Random rnd;
    private final long seed;

    private MapGenerator(int cols, int rows, long seed) {
        this.cols = cols;
        this.rows = rows;
        this.seed = seed;
        ground = new int[cols][rows];
        decor = new int[cols][rows];
        obstacle = new int[cols][rows];
        rnd = new Random(seed);
    }

    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : "src/main/resources/maps");
        dir.mkdirs();
        MapGenerator adventure = new MapGenerator(AdventureLayout.COLS, AdventureLayout.ROWS, 4242);
        adventure.buildAdventure();
        adventure.write(new File(dir, AdventureLayout.MAP));
        adventure.writeAdventureZones(dir);

        MapGenerator arena = new MapGenerator(40, 34, 777);
        arena.buildArena();
        arena.write(new File(dir, "arena"));
        System.out.println("Maps written to " + dir.getAbsolutePath());
    }

    // ------------------------------------------------------------------ NOISE

    private double hash(int x, int y, int salt) {
        long h = seed * 0x9E3779B97F4A7C15L + x * 0x632BE59BD9B4E019L + y * 0x85157AF5L + salt * 0x27D4EB2FL;
        h ^= (h >>> 31);
        h *= 0xBF58476D1CE4E5B9L;
        h ^= (h >>> 29);
        return (h & 0xFFFFFF) / (double) 0xFFFFFF;
    }

    /** Smooth value noise in [0, 1]. */
    private double noise(double x, double y, int salt) {
        int x0 = (int) Math.floor(x), y0 = (int) Math.floor(y);
        double fx = x - x0, fy = y - y0;
        fx = fx * fx * (3 - 2 * fx);
        fy = fy * fy * (3 - 2 * fy);
        double a = hash(x0, y0, salt), b = hash(x0 + 1, y0, salt);
        double c = hash(x0, y0 + 1, salt), d = hash(x0 + 1, y0 + 1, salt);
        return (a + (b - a) * fx) * (1 - fy) + (c + (d - c) * fx) * fy;
    }

    private double fractal(int col, int row, double scale, int salt) {
        return noise(col * scale, row * scale, salt) * 0.65 + noise(col * scale * 2.3, row * scale * 2.3, salt + 50) * 0.35;
    }

    // ------------------------------------------------------------------ ADVENTURE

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

    private void buildAdventure() {
        for (int c = 0; c < cols; c++) {
            for (int r = 0; r < rows; r++) {
                int z = AdventureLayout.zoneOfCol(c);
                ground[c][r] = zoneGround(z);
                double n1 = fractal(c, r, 0.11, z);
                double n2 = fractal(c, r, 0.07, z + 10);
                double roll = rnd.nextDouble();
                switch (z) {
                    case 0 -> {
                        if (n2 > 0.74) {
                            ground[c][r] = WATER;
                        } else if (n2 > 0.68) {
                            ground[c][r] = SAND;
                        } else if (n1 > 0.66) {
                            obstacle[c][r] = TREE;
                        } else if (roll < 0.06) {
                            decor[c][r] = FLOWERS;
                        }
                    }
                    case 1 -> {
                        if (n2 > 0.80) {
                            ground[c][r] = WATER;
                        } else if (n1 > 0.56) {
                            obstacle[c][r] = zoneObstacle(1);
                        } else if (roll < 0.03) {
                            decor[c][r] = FLOWERS;
                        }
                    }
                    case 2 -> {
                        if (n2 > 0.70) {
                            ground[c][r] = EARTH;
                        }
                        if (n1 > 0.72) {
                            obstacle[c][r] = WALL;
                        } else if (n1 > 0.60) {
                            obstacle[c][r] = BOULDER;
                        }
                    }
                    default -> {
                        if (n2 > 0.64) {
                            ground[c][r] = EARTH;
                        }
                        if (n1 > 0.63) {
                            obstacle[c][r] = WALL;
                        } else if (roll < 0.03) {
                            decor[c][r] = BONES;
                        }
                    }
                }
            }
        }

        // Map border
        for (int c = 0; c < cols; c++) {
            obstacle[c][0] = zoneObstacle(AdventureLayout.zoneOfCol(c));
            obstacle[c][rows - 1] = zoneObstacle(AdventureLayout.zoneOfCol(c));
        }
        for (int r = 0; r < rows; r++) {
            obstacle[0][r] = TREE;
            obstacle[cols - 1][r] = WALL;
        }

        // Main path through every zone, wiggling between the gates
        int prevRow = -1;
        for (int c = 1; c < cols - 1; c++) {
            int z = AdventureLayout.zoneOfCol(c);
            int zs = AdventureLayout.ZONE_START[z], ze = AdventureLayout.ZONE_END[z];
            double t = Math.max(0, Math.min(1, (c - zs) / (double) (ze - zs)));
            int offset = (int) Math.round(Math.sin(Math.PI * t) * 7 * (z % 2 == 0 ? 1 : -1));
            int row = AdventureLayout.START_ROW + offset;
            if (prevRow >= 0 && prevRow != row) {
                int step = row > prevRow ? 1 : -1;
                for (int rr = prevRow; rr != row; rr += step) {
                    carvePath(c, rr, PATH_V);
                    carvePath(c, rr + 1, PATH_V);
                }
                carvePath(c, prevRow, PATH_CROSS);
            }
            carvePath(c, row, PATH_H);
            carvePath(c, row + 1, PATH_H);
            prevRow = row;
        }

        // Side paths
        for (int z = 0; z < AdventureLayout.ZONES; z++) {
            for (int k = 0; k < 2; k++) {
                int c = AdventureLayout.ZONE_START[z] + 6 + rnd.nextInt(Math.max(1, AdventureLayout.ZONE_END[z] - AdventureLayout.ZONE_START[z] - 14));
                boolean up = k == 0;
                for (int r = AdventureLayout.START_ROW; up ? r > 4 : r < rows - 5; r += up ? -1 : 1) {
                    if (decor[c][r] != PATH_H) {
                        carvePath(c, r, PATH_V);
                    }
                }
            }
        }

        // Walls between zones, with a gate on the main path
        for (int z = 0; z < AdventureLayout.ZONES - 1; z++) {
            int d = AdventureLayout.DIVIDER[z];
            for (int r = 0; r < rows; r++) {
                if (r >= AdventureLayout.GATE_ROW0 && r <= AdventureLayout.GATE_ROW1) {
                    obstacle[d][r] = GATE;
                    decor[d][r] = PATH_H;
                    ground[d][r] = zoneGround(z);
                    // keep the approach clear
                    for (int dc = -2; dc <= 2; dc++) {
                        if (dc != 0) {
                            obstacle[d + dc][r] = EMPTY;
                            if (ground[d + dc][r] == WATER) {
                                ground[d + dc][r] = zoneGround(AdventureLayout.zoneOfCol(d + dc));
                            }
                        }
                    }
                } else {
                    obstacle[d][r] = WALL;
                    decor[d][r] = EMPTY;
                }
            }
        }

        // Clearings: start and boss arenas
        clearCircle(AdventureLayout.START_COL, AdventureLayout.START_ROW, 4);
        for (int z = 0; z < AdventureLayout.ZONES; z++) {
            int[] b = AdventureLayout.BOSS_TILE[z];
            clearCircle(b[0], b[1], 6);
            if (z == 3) {
                for (int i = 0; i < 10; i++) {
                    int c = b[0] - 5 + rnd.nextInt(11), r = b[1] - 5 + rnd.nextInt(11);
                    if (decor[c][r] == EMPTY) {
                        decor[c][r] = BONES;
                    }
                }
            }
        }

        fillUnreachable(AdventureLayout.START_COL, AdventureLayout.START_ROW);
    }

    private void carvePath(int c, int r, int pathTile) {
        if (c <= 0 || r <= 0 || c >= cols - 1 || r >= rows - 1) {
            return;
        }
        obstacle[c][r] = EMPTY;
        if (ground[c][r] == WATER || ground[c][r] == SAND) {
            ground[c][r] = zoneGround(AdventureLayout.zoneOfCol(c));
        }
        decor[c][r] = pathTile;
    }

    private void clearCircle(int cc, int cr, int radius) {
        for (int c = cc - radius; c <= cc + radius; c++) {
            for (int r = cr - radius; r <= cr + radius; r++) {
                if (c <= 0 || r <= 0 || c >= cols - 1 || r >= rows - 1) {
                    continue;
                }
                if ((c - cc) * (c - cc) + (r - cr) * (r - cr) <= radius * radius) {
                    if (obstacle[c][r] != GATE) {
                        obstacle[c][r] = EMPTY;
                    }
                    if (ground[c][r] == WATER) {
                        ground[c][r] = zoneGround(AdventureLayout.zoneOfCol(c));
                    }
                }
            }
        }
    }

    private boolean walkable(int c, int r) {
        return (obstacle[c][r] == EMPTY || obstacle[c][r] == GATE) && ground[c][r] != WATER;
    }

    /** Pockets that cannot be reached from the start are filled, so nothing spawns there. */
    private void fillUnreachable(int sc, int sr) {
        boolean[][] seen = new boolean[cols][rows];
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        queue.add(new int[]{sc, sr});
        seen[sc][sr] = true;
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        while (!queue.isEmpty()) {
            int[] p = queue.poll();
            for (int[] d : dirs) {
                int c = p[0] + d[0], r = p[1] + d[1];
                if (c < 0 || r < 0 || c >= cols || r >= rows || seen[c][r] || !walkable(c, r)) {
                    continue;
                }
                seen[c][r] = true;
                queue.add(new int[]{c, r});
            }
        }
        for (int c = 0; c < cols; c++) {
            for (int r = 0; r < rows; r++) {
                if (!seen[c][r] && walkable(c, r)) {
                    obstacle[c][r] = zoneObstacle(AdventureLayout.zoneOfCol(c));
                    decor[c][r] = EMPTY;
                }
            }
        }
    }

    // ------------------------------------------------------------------ ARENA

    private void buildArena() {
        for (int c = 0; c < cols; c++) {
            for (int r = 0; r < rows; r++) {
                ground[c][r] = GRASS;
                double n = fractal(c, r, 0.18, 3);
                if (c == 0 || r == 0 || c == cols - 1 || r == rows - 1) {
                    obstacle[c][r] = WALL;
                } else if (n > 0.74 && Math.abs(c - cols / 2) > 4 && Math.abs(r - rows / 2) > 4) {
                    obstacle[c][r] = rnd.nextDouble() < 0.5 ? TREE : BOULDER;
                } else if (rnd.nextDouble() < 0.05) {
                    decor[c][r] = FLOWERS;
                } else if (fractal(c, r, 0.1, 9) > 0.66) {
                    ground[c][r] = EARTH;
                }
            }
        }
        // Cross-shaped paths from the center to the spawn edges
        for (int c = 1; c < cols - 1; c++) {
            decor[c][rows / 2] = PATH_H;
            obstacle[c][rows / 2] = EMPTY;
        }
        for (int r = 1; r < rows - 1; r++) {
            decor[cols / 2][r] = r == rows / 2 ? PATH_CROSS : PATH_V;
            obstacle[cols / 2][r] = EMPTY;
        }
        fillUnreachable(cols / 2, rows / 2);
    }

    // ------------------------------------------------------------------ OUTPUT

    /** Side files read by the game (game/ZoneMap): zone per tile, start and boss positions. */
    private void writeAdventureZones(File dir) throws Exception {
        try (PrintWriter out = new PrintWriter(new File(dir, AdventureLayout.MAP + ".zones"), "UTF-8")) {
            for (int r = 0; r < rows; r++) {
                StringBuilder line = new StringBuilder();
                for (int c = 0; c < cols; c++) {
                    boolean border = r == 0 || c == 0 || r == rows - 1 || c == cols - 1;
                    line.append(border ? '.' : (char) ('0' + AdventureLayout.zoneOfCol(c)));
                }
                out.println(line);
            }
        }
        try (PrintWriter out = new PrintWriter(new File(dir, AdventureLayout.MAP + ".layout"), "UTF-8")) {
            out.println("# Start and boss arena centers (col,row) for the adventure map");
            out.println("start=" + AdventureLayout.START_COL + "," + AdventureLayout.START_ROW);
            for (int z = 0; z < AdventureLayout.ZONES; z++) {
                out.println("boss." + z + "=" + AdventureLayout.BOSS_TILE[z][0] + "," + AdventureLayout.BOSS_TILE[z][1]);
                out.println("name." + z + "=" + AdventureLayout.ZONE_NAMES[z]);
            }
        }
    }

    private void write(File file) throws Exception {
        try (PrintWriter out = new PrintWriter(file, "UTF-8")) {
            for (int r = 0; r < rows; r++) {
                StringBuilder line = new StringBuilder();
                for (int c = 0; c < cols; c++) {
                    if (c > 0) {
                        line.append(' ');
                    }
                    line.append(ground[c][r]).append(':').append(decor[c][r]).append(':').append(obstacle[c][r]);
                }
                out.println(line);
            }
        }
    }
}
