package com.example.app.paint;

import com.example.app.utils.Scatter;

/** The grain of a skin: how many tones lighter or darker each square is, from its place in squares and the picture's size. */
public interface Grain {

    Grain NONE = (x, y, n) -> 0;

    /** Short hairs, lying down and back. */
    Grain FUR = (x, y, n) -> {
        double h = chance(x + y / 2, y / 3, 11);
        return h < 0.17 ? -0.9 : h > 0.86 ? 0.8 : 0;
    };

    /** Long locks hanging down. */
    Grain LOCKS = (x, y, n) -> {
        double h = chance(x + wave(y, 5), y / 6, 23);
        return h < 0.30 ? -1.1 : h > 0.78 ? 0.9 : 0;
    };

    /** Small leaves in heaps, light above and dark between them. */
    Grain LEAVES = (x, y, n) -> {
        double[] near = cell(x, y, 3.1);
        return near[1] - near[0] < 0.55 ? -1.1 : near[2] > 0.72 ? 0.9 : near[2] < 0.15 ? -0.6 : 0;
    };

    /** Needles, slanting down on both sides. */
    Grain NEEDLES = (x, y, n) -> {
        double h = chance((2 * x < n ? x + y : x - y) / 2, y / 2, 13);
        return h < 0.28 ? -1 : h > 0.82 ? 0.9 : 0;
    };

    /** Curls of wool. */
    Grain WOOL = (x, y, n) -> {
        double[] near = cell(x, y, Math.max(3.2, n / 11.0));
        return near[1] - near[0] < 0.7 ? -1.2 : near[0] < 1 ? 0.7 : 0;
    };

    /** Rows of round scales, each one lit at its top. */
    Grain SCALES = (x, y, n) -> tiles(x, y, n < 40 ? 3 : n < 90 ? 4 : 6, n < 40 ? 2 : n < 90 ? 3 : 4);

    /** Rows of feathers, longer than scales. */
    Grain FEATHERS = (x, y, n) -> tiles(x, y, n < 40 ? 3 : n < 90 ? 5 : 7, n < 40 ? 3 : n < 90 ? 4 : 6);

    /** Rough stone: scattered pits and bright grains. */
    Grain GRIT = (x, y, n) -> {
        double h = chance(x, y, 19), patch = chance(x / 3, y / 2, 29);
        return (h < 0.07 ? -0.8 : h > 0.95 ? 0.7 : 0) + (patch < 0.18 ? -0.6 : patch > 0.85 ? 0.5 : 0);
    };

    /** Blocks of stone with dark cracks between them. */
    Grain STONE = (x, y, n) -> {
        double[] near = cell(x, y, Math.max(4, n / 9.0));
        return near[1] - near[0] < 0.9 ? -1.5 : (near[2] - 0.5) * 1.6 + (chance(x, y, 3) > 0.93 ? -0.8 : 0);
    };

    /** Bark: long upright furrows. */
    Grain BARK = (x, y, n) -> {
        double h = chance(x + wave(y, 7), y / 9, 31);
        return h < 0.28 ? -1.5 : h > 0.8 ? 0.9 : 0;
    };

    /** Cloth: soft folds falling down. */
    Grain CLOTH = (x, y, n) -> {
        double f = Math.sin((x + y * 0.15) * (n < 40 ? 1.6 : 40.0 / n * 1.3));
        return f > 0.75 ? 0.7 : f < -0.6 ? -0.8 : 0;
    };

    /** Warty hide. */
    Grain WARTS = (x, y, n) -> {
        double[] near = cell(x, y, Math.max(4, n / 10.0));
        return near[0] < 1 ? 1 : near[0] < 1.7 ? -0.8 : 0;
    };

    /** Wrinkles across a thick hide. */
    Grain HIDE = (x, y, n) -> {
        double h = chance((x + wave(y, 4)) / 5, y, 41);
        return h < 0.16 ? -0.9 : h > 0.94 ? 0.6 : 0;
    };

    double at(int x, int y, int n);

    private static double tiles(int x, int y, int wide, int tall) {
        int row = Math.floorDiv(y, tall), in = Math.floorMod(y, tall), across = Math.floorMod(x + row % 2 * (wide / 2 + 1), wide);
        if (wide > 5) {
            // Room enough for a round edge
            double side = 2.0 * across / wide - 1, edge = Math.sqrt(1 - side * side) * (tall - 1);
            return in == Math.round(edge) ? -0.9 : in == 1 && Math.abs(side) < 0.4 ? 0.8 : 0;
        }
        if (in == tall - 1) {
            return across == wide / 2 ? 0 : -0.9;
        }
        return across == 0 ? -0.8 : in == 0 && across == wide / 2 + 1 ? 0.8 : 0;
    }

    private static int wave(int y, int period) {
        return (int) Math.round(Math.sin(y * 2 * Math.PI / (period * 2)) * 0.9);
    }

    /** The two nearest seeds of a loose grid (distances in squares), then a number of the nearest one, from 0 to 1. */
    private static double[] cell(int x, int y, double size) {
        double best = 99, second = 99, own = 0;
        int cx = (int) Math.floor(x / size), cy = (int) Math.floor(y / size);
        for (int j = cy - 1; j <= cy + 1; j++) {
            for (int i = cx - 1; i <= cx + 1; i++) {
                double d = Math.hypot((i + 0.15 + 0.7 * chance(i, j, 5)) * size - x, (j + 0.15 + 0.7 * chance(i, j, 7)) * size - y);
                if (d < best) {
                    second = best;
                    best = d;
                    own = chance(i, j, 9);
                } else if (d < second) {
                    second = d;
                }
            }
        }
        return new double[]{best, second, own};
    }

    /** Always the same number between 0 and 1 for a place. */
    static double chance(int x, int y, int salt) {
        return Scatter.at(x, y, salt);
    }
}
