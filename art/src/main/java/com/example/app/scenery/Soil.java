package com.example.app.scenery;

import com.example.app.paint.Skin;
import com.example.app.paint.Tones;
import com.example.app.utils.Scatter;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A piece of ground while it is drawn, in squares. A tile goes on over its sides, and along them each of its looks is the same: any two
 * may lie side by side without a line between them. A patch is what lies about on it, see-through where nothing was drawn.
 */
final class Soil {

    /** Squares a side of a tile, like the creatures and the trees. */
    static final int TILE = 32;
    /** Squares between two points of the soft noise. */
    private static final int WAVE = 8;
    /** In place of a look: the same in all of them. */
    private static final int ALL = 0;
    /** How much of the soft noise is left along a tile's sides: all of it, the same in every tile, would show as stripes. */
    private static final double CALM = 0.3;
    /** From one tone to the next. */
    private static final int STEPS = 3;

    interface Shade {
        double at(int x, int y);
    }

    interface Thing {
        void draw(double x, double y, Dice dice);
    }

    /** Where a square is in its slab: how far from the line to the next one, the slab's own number from 0 to 1, and from its middle. */
    record Slab(double line, double own, double dx, double dy) {
    }

    /** How far a slab's middle is from its place: by the slab's number, and which way (0 across, 1 down). */
    interface Sway {
        Sway NONE = (number, way) -> 0;

        double by(double number, int way);
    }

    /** Squares a side. */
    final int n;
    private final boolean patch;
    private final int kind, look;
    private final int[] tones;
    private final double[] tone;
    /** Another colour than the ground's, by square, or null. */
    private final int[][] other;
    private final List<double[]> things = new ArrayList<>();

    /** @param kind what makes the chance of this ground its own */
    private Soil(int n, boolean patch, int kind, int look, int colour) {
        this.n = n;
        this.patch = patch;
        this.kind = kind;
        this.look = look;
        tones = Tones.of(colour);
        tone = new double[n * n];
        other = new int[n * n][];
        Arrays.fill(tone, Skin.BASE);
    }

    static Soil tile(int kind, int look, int colour) {
        return new Soil(TILE, false, kind, look, colour);
    }

    static Soil patch(int n, int kind, int look, int colour) {
        return new Soil(n, true, kind, look, colour);
    }

    private int at(double x, double y) {
        return Math.floorMod((int) Math.floor(y), n) * n + Math.floorMod((int) Math.floor(x), n);
    }

    /** Lighter or darker all over, by place. */
    Soil shade(Shade by) {
        for (int i = 0; i < n * n; i++) {
            tone[i] += by.at(i % n, i / n);
        }
        return this;
    }

    /** One square lighter or darker. */
    void touch(double x, double y, double by) {
        tone[at(x, y)] += by;
    }

    /** One square of another colour, so many tones lighter or darker than it. */
    void dot(double x, double y, int[] colour, double by) {
        int i = at(x, y);
        other[i] = colour;
        tone[i] = Skin.BASE + by;
    }

    // ---------------------------------------------------------------- chance

    /** Soft hills and hollows between 0 and 1; another salt, other hills. */
    double soft(double x, double y, int salt) {
        int i = (int) Math.floor(x / WAVE), j = (int) Math.floor(y / WAVE);
        double u = ease(x / WAVE - i), v = ease(y / WAVE - j);
        return (point(i, j, salt) * (1 - u) + point(i + 1, j, salt) * u) * (1 - v) + (point(i, j + 1, salt) * (1 - u) + point(i + 1, j + 1, salt) * u) * v;
    }

    private static double ease(double t) {
        return t * t * (3 - 2 * t);
    }

    private double point(int i, int j, int salt) {
        int across = n / WAVE, x = Math.floorMod(i, across), y = Math.floorMod(j, across);
        boolean side = !patch && (x == 0 || y == 0);
        double c = Scatter.at(x + 37 * (kind + 1), y + 41 * (side ? ALL : look + 1), salt);
        return side ? 0.5 + CALM * (c - 0.5) : c;
    }

    /** A number between 0 and 1 for one square. */
    double chance(int x, int y, int salt) {
        return Scatter.at(Math.floorMod(x, n) + 71 * (kind + 1), Math.floorMod(y, n) + 73 * (look + 1), salt);
    }

    /** Single squares, this share of them, lighter; as many darker. */
    Soil grain(double share, double by) {
        return shade((x, y) -> {
            double c = chance(x, y, 3);
            return c < share ? -by : c > 1 - share ? by : 0;
        });
    }

    /** Above 0 inside an uneven round of this radius in the middle, more towards its heart, 1 at most. */
    double inside(double x, double y, double radius) {
        double middle = (n - 1) / 2.0, far = Math.hypot(x - middle, y - middle) / radius;
        return 1 - far + 0.9 * (soft(x, y, 5) - 0.5) * Math.min(1, 2 * far);
    }

    // ---------------------------------------------------------------- things

    /** Things strewn about the middle, none nearer to another than `apart` squares nor farther out than `radius`. */
    void strew(int many, double radius, double apart, Thing thing) {
        Dice dice = new Dice(kind * 97 + things.size(), look);
        for (int tries = 0, placed = 0; tries < 60 * many && placed < many; tries++) {
            double turn = 2 * Math.PI * dice.next(), far = radius * Math.sqrt(dice.next()), x = n / 2.0 + far * Math.cos(turn), y = n / 2.0 + far * Math.sin(turn);
            if (things.stream().noneMatch(t -> Math.hypot(t[0] - x, t[1] - y) < apart)) {
                things.add(new double[]{x, y});
                thing.draw(x, y, dice);
                placed++;
            }
        }
    }

    /** The shorter way round. */
    private double round(double d) {
        return d - n * Math.rint(d / n);
    }

    /** Uneven slabs that fill the ground, so many across. */
    Slab slab(double x, double y, int across, Sway sway) {
        double best = 99, second = 99, own = 0, bx = 0, by = 0, wide = n / (double) across;
        for (int k = 0; k < across * across; k++) {
            int i = k % across, j = k / across, salt = 89 * (kind + 1) + (!patch && (i == 0 || j == 0) ? ALL : look + 1);
            double number = Scatter.at(k, salt, 23);
            double dx = round(x + 0.5 - i * wide - (Scatter.at(k, salt, 21) - 0.5) * wide * 0.8 - sway.by(number, 0));
            double dy = round(y + 0.5 - j * wide - (Scatter.at(k, salt, 22) - 0.5) * wide * 0.8 - sway.by(number, 1));
            double d = Math.hypot(dx, dy);
            if (d < best) {
                second = best;
                best = d;
                own = number;
                bx = dx;
                by = dy;
            } else if (d < second) {
                second = d;
            }
        }
        return new Slab(second - best, own, bx, by);
    }

    // ---------------------------------------------------------------- the end

    BufferedImage image() {
        BufferedImage out = new BufferedImage(n, n, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < n * n; i++) {
            if (!patch || other[i] != null || Math.abs(tone[i] - Skin.BASE) > 0.5 / STEPS) {
                out.setRGB(i % n, i / n, 0xFF000000 | colour(other[i] == null ? tones : other[i], tone[i]));
            }
        }
        return out;
    }

    /** The six tones, and steps between each two: a ground is quieter than what walks on it. */
    private static int colour(int[] tones, double t) {
        int step = (int) Math.round(STEPS * Math.max(0, Math.min(Skin.LAST, t))), low = Math.min(Skin.LAST - 1, step / STEPS);
        return Tones.mix(tones[low], tones[low + 1], step / (double) STEPS - low);
    }
}
