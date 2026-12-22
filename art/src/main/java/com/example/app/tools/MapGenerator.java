package com.example.app.tools;

import java.io.File;
import java.io.PrintWriter;
import java.util.ArrayDeque;
import java.util.Random;

import static com.example.app.tile.Tiles.*;

/**
 * Dev tool: generates the Endless Survival arena (same text format as the editor: "ground:decor:obstacle").
 * {@code java -cp art/build/libs/art.jar;<the game jar> com.example.app.tools.MapGenerator src/main/resources/maps}
 * The adventure world is built from a picture instead (see world/WorldBuilder and tools/SampleWorldImage).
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
        MapGenerator arena = new MapGenerator(40, 34, 777);
        arena.buildArena();
        arena.write(new File(dir, "arena"));
        System.out.println("Arena written to " + dir.getAbsolutePath());
    }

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

    private double fractal(int col, int row, double scale, int salt) {
        return noise(col * scale, row * scale, salt) * 0.65 + noise(col * scale * 2.3, row * scale * 2.3, salt + 50) * 0.35;
    }

    private boolean walkable(int c, int r) {
        return obstacle[c][r] == EMPTY && ground[c][r] != WATER;
    }

    /** Pockets that cannot be reached from the center are filled, so nothing spawns there. */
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
                    obstacle[c][r] = TREE;
                    decor[c][r] = EMPTY;
                }
            }
        }
    }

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
