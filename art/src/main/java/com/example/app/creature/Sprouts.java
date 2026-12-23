package com.example.app.creature;

import com.example.app.paint.Grain;
import com.example.app.paint.Plate;
import com.example.app.paint.Skin;
import com.example.app.paint.Tones;

import static com.example.app.paint.Shapes.blob;
import static com.example.app.paint.Shapes.oval;
import static com.example.app.paint.Shapes.poly;
import static com.example.app.paint.Shapes.tube;

/** Plants that walk: mushroom folk under their caps, little cactuses. */
final class Sprouts {

    private final Plate p;
    private final Look k;
    private final Coat c;

    private Sprouts(Plate p, Look k) {
        this.p = p;
        this.k = k;
        c = new Coat(p, k, Grain.NONE);
    }

    // ---------------------------------------------------------------- mushroom folk

    static void mushroom(Plate p, Look k) {
        Sprouts a = new Sprouts(p, k);
        double bob = 0.02 * k.at().wave(0);
        a.foot(0.58, a.c.main.far(), k.foot(Gait.FAR_HIND));
        a.foot(0.42, a.c.main, k.foot(Gait.NEAR_HIND));
        a.root(0.61, 0.60 + bob, 0.74, 0.72 + bob, a.c.main.far());
        p.fresh();
        p.part(blob(0.36, 0.44 + bob, 0.50, 0.40 + bob, 0.64, 0.44 + bob, 0.66, 0.62, 0.71, 0.82, 0.60, 0.90, 0.40, 0.90, 0.29, 0.82, 0.34, 0.62), a.c.main.grain(Grain.BARK).round(0.14));
        p.mark(blob(0.48, 0.48 + bob, 0.66, 0.46 + bob, 0.68, 0.72, 0.62, 0.86, 0.48, 0.84), a.c.light.tones());
        for (int i = 0; i < 4; i++) {
            p.mark(oval(0.36 + 0.02 * (i % 2), 0.60 + i * 0.065, p.least(0.016, 0.6), p.least(0.013, 0.6)), a.c.dark.tones(), 0.5);
        }
        a.mushroomFace(bob);
        a.cap(bob);
        boolean armed = k.any("staff", "club", "spear", "bow", "bomb");
        Gear gear = new Gear(p, k);
        double[] h = gear.hand(armed ? 0.76 : 0.56, (armed ? 0.66 : 0.77) + bob, 0.9);
        gear.weapon(h[0], h[1], 0.9);
        a.root(0.36, 0.60 + bob, h[0], h[1], a.c.main);
    }

    private void foot(double at, Skin skin, Moment.Step s) {
        double x = at + s.x(), up = s.up();
        p.part(blob(x - 0.055, 0.87 - up * 0.6, x + 0.05, 0.87 - up * 0.6, x + 0.115, 0.935 - up, x + 0.10, 0.965 - up, x - 0.07, 0.965 - up), skin);
        p.sole(s.leg());
    }

    /** An arm like a root, with three fingers. */
    private void root(double x, double y, double hx, double hy, Skin skin) {
        double w = p.least(0.026, 0.8), f = p.least(0.010, 0.5);
        p.fresh();
        p.part(tube(x, y, w * 1.25, (x + hx) / 2 - 0.02, (y + hy) / 2 + 0.05, w, hx - 0.01, hy, w * 0.9), skin);
        for (int i = 0; i < 3; i++) {
            p.part(tube(hx, hy, f, hx + 0.045, hy - 0.03 + i * 0.03, f), skin.soft());
        }
    }

    private void mushroomFace(double bob) {
        double y = 0.525 + bob, e = Math.max(0.024, 1.0 / p.n);
        for (double x : new double[]{0.50, 0.625}) {
            c.eye(x, y, e, k.has("glow_eyes") ? k.accent() : 0x3A2418);
        }
        p.mark(tube(0.52, y + 0.085, 0.55 / p.n, 0.57, y + 0.10, 0.55 / p.n, 0.62, y + 0.08, 0.55 / p.n), Tones.of(0x5A3028), -0.5);
        if (p.n >= 44) {
            // The elder's beard of moss
            p.part(blob(0.47, y + 0.11, 0.57, y + 0.13, 0.665, y + 0.10, 0.62, y + 0.24, 0.55, y + 0.31, 0.49, y + 0.22), Skin.of(0xD8D8B8).grain(Grain.LOCKS).fringe(2));
        }
    }

    /** The cap: its gills below, warts on top, spores drifting from it. */
    private void cap(double bob) {
        double y = 0.34 + bob;
        p.fresh();
        p.part(blob(0.12, y + 0.065, 0.50, y + 0.02, 0.88, y + 0.065, 0.70, y + 0.125, 0.50, y + 0.14, 0.30, y + 0.125), c.light.lift(-1));
        for (int i = 0; i < 9 && p.n >= 24; i++) {
            p.mark(tube(0.22 + i * 0.07, y + 0.05, 0.4 / p.n, 0.32 + i * 0.045, y + 0.14, 0.4 / p.n), c.light.tones(), -2);
        }
        p.fresh();
        p.part(blob(0.09, y + 0.055, 0.14, y - 0.10, 0.32, y - 0.24, 0.52, y - 0.28, 0.72, y - 0.22, 0.87, y - 0.08, 0.91, y + 0.055, 0.70, y + 0.085, 0.50, y + 0.09, 0.30, y + 0.085), c.accent.round(0.16));
        double[][] warts = {{0.26, -0.07, 0.052}, {0.45, -0.17, 0.062}, {0.63, -0.09, 0.048}, {0.78, -0.03, 0.036}, {0.42, -0.01, 0.034}, {0.17, 0.015, 0.026}, {0.62, -0.20, 0.032}};
        for (double[] w : warts) {
            p.mark(oval(w[0], y + w[1], w[2], w[2] * 0.75), Tones.of(0xF8ECDC), 0.2);
        }
        for (int i = 0; i < 5 && p.n >= 28; i++) {
            p.square(0.12 + 0.19 * i, y - 0.24 - (i % 2 == 0 ? k.pose(0, 0.05) : k.pose(0.05, 0)) + 0.09 * Math.abs(i - 2) / 2.0, Tones.mix(k.accent(), Tones.WHITE, 0.45));
        }
        if (k.has("crown")) {
            c.crown(0.52, y - 0.25, 0.10);
        }
    }

    // ---------------------------------------------------------------- cactuses

    static void cactus(Plate p, Look k) {
        Sprouts a = new Sprouts(p, k);
        a.foot(0.57, a.c.dark.lift(1), k.foot(Gait.FAR_HIND));
        a.foot(0.42, a.c.dark.lift(2), k.foot(Gait.NEAR_HIND));
        a.branch(0.62, 0.60, 1, a.c.main.far(), k.pose(0, 0.03));
        a.branch(0.36, 0.66, -1, a.c.main, k.pose(0.03, 0));
        p.fresh();
        p.part(blob(0.32, 0.36, 0.38, 0.23, 0.50, 0.185, 0.62, 0.23, 0.68, 0.36, 0.69, 0.70, 0.62, 0.90, 0.38, 0.90, 0.31, 0.70), a.c.main.round(0.16));
        for (int i = 0; i < 4; i++) {
            double x = 0.385 + i * 0.08;
            p.mark(tube(x, 0.24 + 0.03 * Math.abs(i - 1.5), 0.55 / p.n, x + (i - 1.5) * 0.012, 0.55, 0.55 / p.n, x, 0.88, 0.55 / p.n), a.c.dark.tones(), 0.6);
        }
        a.thorns();
        double e = Math.max(0.028, 1.0 / p.n);
        a.c.eye(0.50, 0.42, e, 0x2A1810);
        a.c.eye(0.64, 0.42, e, 0x2A1810);
        p.flat(oval(0.575, 0.535, p.least(0.030, 0.9), p.least(0.026, 0.7)), 0x2A3A18);
        if (k.has("flower")) {
            a.blossom(0.49, 0.165);
        }
    }

    private void branch(double x, double y, int way, Skin skin, double up) {
        p.fresh();
        p.part(tube(x, y, 0.050, x + way * 0.15, y - 0.005, 0.052, x + way * 0.185, y - 0.14 - up, 0.048), skin);
        for (int i = 0; i < 3; i++) {
            p.square(x + way * (0.20 + 0.035 * (i % 2)), y - 0.03 - i * 0.06 - up, 0xF8F0D0);
        }
    }

    private void thorns() {
        for (int i = 0; i < 12; i++) {
            double x = 0.345 + 0.08 * (i % 5) + 0.03 * (i / 5 % 2), y = 0.28 + 0.13 * (i / 5) + 0.055 * (i % 3) + (i >= 5 ? 0.20 : 0);
            p.speck(x, y, 0xF8F0D0);
        }
        for (int i = 0; i < 5; i++) {
            p.square(0.295, 0.36 + i * 0.11, 0xF8F0D0);
            p.square(0.705, 0.40 + i * 0.10, 0xF8F0D0);
        }
    }

    private void blossom(double x, double y) {
        double r = p.least(0.040, 1.1);
        for (int i = 0; i < 5; i++) {
            double a = Math.PI + Math.PI * i / 4;
            p.part(oval(x + Math.cos(a) * r * 1.5, y + Math.sin(a) * r * 1.2, r, r), Skin.of(i % 2 == 0 ? 0xF078A8 : 0xE85890).round(0.03));
        }
        p.part(poly(x - r, y - r * 0.4, x + r, y - r * 0.4, x + r * 0.7, y + r * 0.6, x - r * 0.7, y + r * 0.6), Skin.of(k.accent()).round(0.03));
    }
}
