package com.example.app.creature;

import com.example.app.paint.Grain;
import com.example.app.paint.Plate;
import com.example.app.paint.Skin;
import com.example.app.paint.Tones;

import static com.example.app.paint.Shapes.blob;
import static com.example.app.paint.Shapes.oval;
import static com.example.app.paint.Shapes.poly;
import static com.example.app.paint.Shapes.tube;

/** The heavy beasts: mammoths and elephants, walruses. */
final class Giants {

    private final Plate p;
    private final Look k;
    private final Coat c;

    private Giants(Plate p, Look k, Grain grain) {
        this.p = p;
        this.k = k;
        c = new Coat(p, k, grain);
    }

    // ---------------------------------------------------------------- mammoths

    static void mammoth(Plate p, Look k) {
        boolean hairy = k.has("fur");
        Giants a = new Giants(p, k, hairy ? Grain.LOCKS : Grain.HIDE);
        int hang = hairy ? Math.max(2, p.n / 14) : 0;
        a.column(0.27, a.c.main.far(), k.foot(Gait.FAR_HIND));
        a.column(0.59, a.c.main.far(), k.foot(Gait.FAR_FORE));
        p.part(tube(0.09, 0.42, 0.018, 0.05, 0.55, 0.014, 0.06 - k.pose(0, 0.025), 0.64, 0.02), a.c.main);
        p.fresh();
        p.part(blob(0.07, 0.52, 0.10, 0.37, 0.24, 0.27, 0.40, 0.24, 0.54, 0.22, 0.68, 0.30, 0.70, 0.55, 0.62, 0.70, 0.36, 0.72, 0.13, 0.70), a.c.main.fringe(hang));
        p.mark(blob(0.12, 0.63, 0.36, 0.64, 0.64, 0.60, 0.66, 0.85, 0.12, 0.85), a.c.dark.tones(), 0.7);
        a.column(0.18, a.c.main, k.foot(Gait.NEAR_HIND));
        a.column(0.52, a.c.main, k.foot(Gait.NEAR_FORE));
        a.mammothHead(hairy, hang);
    }

    private void column(double x, Skin skin, Moment.Step s) {
        double fx = s.x(), up = s.up();
        p.part(tube(x + fx * 0.08, 0.62, 0.075, x + fx * 0.5 + up * 0.5, 0.78 - up * 0.4, 0.060, x + 0.004 + fx, 0.915 - up, 0.062), skin.soft());
        for (int i = 0; i < 3; i++) {
            p.part(oval(x - 0.012 + i * 0.030 + fx, 0.952 - up, 0.014, 0.013), Skin.of(Tones.mix(k.light(), Tones.BONE, 0.5)).lift(skin.shift()).round(0.01));
        }
        p.sole(s.leg());
    }

    private void mammothHead(boolean hairy, int hang) {
        double bite = k.bite(), sway = bite > 0 ? 0 : k.pose(0, 0.03);
        tusk(0.80, 0.52, -1);
        p.fresh();
        p.part(blob(0.58, 0.40, 0.62, 0.22, 0.72, 0.145, 0.82, 0.19, 0.88, 0.34, 0.88, 0.50, 0.78, 0.58, 0.64, 0.54), c.main);
        // It strikes with its trunk thrown up
        double[] trunk = {0.86, 0.44, 0.062, 0.915 + 0.01 * bite, 0.60 - 0.09 * bite, 0.044, 0.90 + sway + 0.05 * bite, 0.76 - 0.27 * bite, 0.034, 0.93 + sway + 0.015 * bite, 0.87 - 0.51 * bite, 0.027,
                0.97 + sway * 0.5 - 0.055 * bite, 0.855 - 0.59 * bite, 0.022};
        p.part(tube(trunk), c.main.grain(Grain.HIDE).soft());
        c.rings(trunk, 12, c.dark.tones());
        if (hairy) {
            p.part(blob(0.64, 0.22, 0.72, 0.125, 0.81, 0.165, 0.80, 0.25, 0.70, 0.27), c.dark.grain(Grain.LOCKS).fringe(Math.max(1, hang / 2)));
        }
        p.fresh();
        p.part(blob(0.57, 0.36, 0.64, 0.28, 0.72, 0.33, 0.71, 0.48, 0.63, 0.57, 0.57, 0.50), c.main.fringe(hang / 2));
        p.mark(oval(0.645, 0.43, 0.04, 0.075), c.light.tones(), -0.8);
        c.eye(0.80, 0.345, 0.015, 0x8A5020);
        tusk(0.795, 0.55, 0);
        c.headgear(0.74, 0.27, 0.12);
    }

    private void tusk(double x, double y, int shift) {
        double w = k.has("tusks") ? 0.024 : 0.012;
        p.part(tube(x, y, w, x + 0.02, y + 0.17, w, x + 0.10, y + 0.24, w * 0.8, x + 0.17, y + 0.13, w * 0.35), Skin.of(Tones.BONE).lift(shift).round(0.03));
    }

    // ---------------------------------------------------------------- walruses

    static void walrus(Plate p, Look k) {
        Giants a = new Giants(p, k, Grain.HIDE);
        double s = k.pose(0, 0.03);
        p.part(blob(0.02, 0.83 - s, 0.10, 0.84, 0.17, 0.90, 0.10, 0.955, 0.02, 0.95), a.c.dark.lift(1));
        a.flipper(0.70 - s, a.c.dark);
        p.fresh();
        p.part(blob(0.08, 0.88, 0.15, 0.72, 0.32, 0.58, 0.50, 0.46, 0.66, 0.40, 0.76, 0.52, 0.76, 0.74, 0.70, 0.90, 0.45, 0.955, 0.20, 0.955), a.c.main);
        p.mark(blob(0.30, 0.90, 0.55, 0.86, 0.72, 0.70, 0.80, 0.90, 0.5, 1.02), a.c.light.tones(), 0.7);
        a.flipper(0.56 + s, a.c.dark.lift(1));
        a.walrusHead();
    }

    private void flipper(double x, Skin skin) {
        p.fresh();
        p.part(tube(x, 0.80, 0.06, x + 0.05, 0.90, 0.045, x + 0.14, 0.945, 0.022), skin);
        p.sole(Gait.NEAR_FORE);
        for (int i = 0; i < 3; i++) {
            p.mark(tube(x + 0.06 + i * 0.03, 0.915, 0.4 / p.n, x + 0.09 + i * 0.03, 0.955, 0.4 / p.n), c.dark.tones(), -1.5);
        }
    }

    private void walrusHead() {
        double hx = 0.75, hy = 0.42;
        p.fresh();
        p.part(oval(hx, hy, 0.115, 0.115), c.main);
        c.eye(hx + 0.045, hy - 0.035, 0.018, 0x2A1810);
        for (int i = 0; i < 2; i++) {
            double x = hx + 0.045 + i * 0.075;
            p.part(tube(x, hy + 0.08, 0.020, x + 0.008, hy + 0.20, 0.017, x - 0.012, hy + 0.30, 0.007), Skin.of(Tones.BONE).round(0.02));
        }
        p.part(oval(hx + 0.085, hy + 0.055, 0.085, 0.06), c.light);
        p.flat(poly(hx + 0.115, hy - 0.01, hx + 0.175, hy - 0.01, hx + 0.15, hy + 0.03), Tones.BLACK);
        for (int i = 0; i < 7; i++) {
            p.speck(hx + 0.03 + 0.045 * (i % 4), hy + 0.05 + 0.03 * (i / 4), Tones.times(k.dark(), 0.8));
        }
        c.whiskers(hx + 0.02, hy + 0.07, 0.03);
    }
}
