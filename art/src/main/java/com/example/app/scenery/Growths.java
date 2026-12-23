package com.example.app.scenery;

import com.example.app.paint.Grain;
import com.example.app.paint.Plate;
import com.example.app.paint.Skin;
import com.example.app.paint.Tones;

import static com.example.app.paint.Shapes.blob;
import static com.example.app.paint.Shapes.oval;
import static com.example.app.paint.Shapes.tube;

/** What stands where no tree grows: cactuses and giant mushrooms. */
final class Growths {

    private static final double FOOT = 0.94;
    private static final int CACTUS = 0x4C9444, SPINE = 0xF4ECCC, STEM = 0xE4D4C4, SPOT = 0xF8E8F8, GILLS = 0xC89AB8;
    private static final int[] CAPS = {0xB0408A, 0x9A3C9E, 0xC04C78}, FLOWERS = {0xF078A8, 0xF2C84C, 0xF07048};

    private final Plate p;
    private final Dice dice;

    private Growths(Plate p, Dice dice) {
        this.p = p;
        this.dice = dice;
    }

    // ---------------------------------------------------------------- cactuses

    static void cactus(Plate p, Dice dice, boolean amid) {
        Growths g = new Growths(p, dice);
        Skin skin = Skin.of(CACTUS).round(0.07);
        if (amid) {
            int way = dice.next() < 0.5 ? -1 : 1;
            g.arm(0.44, 0.52, way, dice.near(0.24, 0.05), skin.far());
            g.barrel(0.50 - way * 0.16, dice.near(0.66, 0.04), 0.11, skin.far());
            g.barrel(0.50 + way * 0.06, dice.near(0.80, 0.04), dice.near(0.15, 0.02), skin);
            return;
        }
        double top = dice.near(0.16, 0.04), left = dice.near(0.62, 0.04), right = dice.near(0.52, 0.04);
        g.arm(0.50, right, 1, dice.near(0.25, 0.04), skin.far());
        p.fresh();
        p.part(tube(0.50, FOOT - 0.09, 0.098, 0.50, 0.55, 0.105, 0.50, top + 0.09, 0.092), skin);
        g.ribs(0.50, top + 0.03, FOOT - 0.03, 0.10);
        g.arm(0.50, left, -1, dice.near(0.22, 0.04), skin);
        if (dice.next() < 0.6) {
            g.barrel(0.72, FOOT, 0.085, skin);
        }
        g.flower(0.50, top - 0.005);
    }

    private void arm(double x, double y, int way, double up, Skin skin) {
        p.fresh();
        p.part(tube(x + way * 0.05, y, 0.045, x + way * 0.17, y - 0.01, 0.055, x + way * 0.225, y - 0.08, 0.056, x + way * 0.23, y - up, 0.050), skin);
        ribs(x + way * 0.23, y - up - 0.02, y, 0.05);
    }

    /** Dark furrows down the plant, spines between them. */
    private void ribs(double x, double top, double foot, double half) {
        for (int i = -1; i <= 1; i++) {
            p.mark(tube(x + i * half * 0.52, top + 0.02 * Math.abs(i), 0.45 / p.n, x + i * half * 0.56, foot, 0.45 / p.n), Tones.of(CACTUS), -1.3);
        }
        for (double y = top + 0.03; y < foot - 0.02; y += 0.085) {
            p.speck(x - half * 0.80, y, SPINE);
            p.speck(x + half * 0.26, y + 0.035, SPINE);
            p.square(x + half * 1.02, y, SPINE);
        }
    }

    private void barrel(double x, double foot, double r, Skin skin) {
        p.fresh();
        p.part(oval(x, foot - r, r, r), skin);
        ribs(x, foot - 2 * r + 0.01, foot - 0.02, r * 0.95);
        flower(x, foot - 2 * r - 0.005);
    }

    private void flower(double x, double y) {
        int colour = dice.of(FLOWERS);
        for (int i = -1; i <= 1; i++) {
            p.part(oval(x + i * 0.028, y - (i == 0 ? 0.012 : 0), 0.020, 0.020), Skin.of(colour).lift(i == 0 ? 1 : 0).round(0.02));
        }
    }

    // ---------------------------------------------------------------- mushrooms

    static void mushroom(Plate p, Dice dice, boolean amid) {
        Growths g = new Growths(p, dice);
        int cap = dice.of(CAPS);
        if (amid) {
            int way = dice.next() < 0.5 ? -1 : 1;
            g.toadstool(0.50 + way * dice.near(0.20, 0.04), dice.near(0.66, 0.04), dice.near(0.23, 0.03), dice.near(0.52, 0.06), dice.any(CAPS));
            g.toadstool(0.50 - way * dice.near(0.12, 0.04), dice.near(0.84, 0.04), dice.near(0.31, 0.04), dice.near(0.62, 0.08), cap);
            return;
        }
        if (dice.next() < 0.6) {
            g.toadstool(dice.near(0.76, 0.02), FOOT - 0.03, 0.12, 0.28, cap);
        }
        g.toadstool(dice.near(0.49, 0.02), FOOT, dice.near(0.34, 0.025), dice.near(0.82, 0.05), cap);
        g.toadstool(dice.near(0.26, 0.02), FOOT + 0.01, 0.095, dice.near(0.20, 0.03), cap);
    }

    /** A stem, the gills in the shade of the cap, the cap with its pale warts. */
    private void toadstool(double x, double foot, double half, double high, int cap) {
        double top = foot - high, rim = top + Math.min(high * 0.55, half * 1.05), stem = half * 0.30;
        p.fresh();
        p.part(tube(x, foot - stem * 0.6, stem * 1.15, x + half * 0.04, (foot + rim) / 2, stem * 0.85, x, rim, stem * 0.95), Skin.of(STEM).grain(Grain.BARK).round(0.05));
        p.fresh();
        p.part(oval(x, rim, half * 0.80, half * 0.22), Skin.of(GILLS).lift(-1).round(0.02));
        p.fresh();
        p.part(blob(x - half, rim, x - half * 0.86, rim - (rim - top) * 0.55, x - half * 0.40, top + (rim - top) * 0.08, x + half * 0.10, top, x + half * 0.62, top + (rim - top) * 0.20, x + half * 0.94, rim - (rim - top) * 0.45,
                x + half, rim, x + half * 0.5, rim + half * 0.10, x, rim + half * 0.13, x - half * 0.5, rim + half * 0.10), Skin.of(cap).round(0.13));
        double[][] warts = {{-0.52, 0.52, 0.15}, {-0.08, 0.22, 0.17}, {0.36, 0.50, 0.14}, {0.70, 0.74, 0.10}, {-0.18, 0.80, 0.10}, {-0.78, 0.82, 0.08}};
        for (double[] w : warts) {
            double r = Math.max(half * w[2], 0.8 / p.n);
            p.mark(oval(x + half * w[0], top + (rim - top) * w[1], r, r * 0.75), Tones.of(SPOT), 0.2);
        }
    }
}
