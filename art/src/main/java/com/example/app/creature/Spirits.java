package com.example.app.creature;

import com.example.app.paint.Grain;
import com.example.app.paint.Plate;
import com.example.app.paint.Skin;
import com.example.app.paint.Tones;

import static com.example.app.paint.Shapes.blob;
import static com.example.app.paint.Shapes.oval;
import static com.example.app.paint.Shapes.poly;
import static com.example.app.paint.Shapes.tube;

/** What floats: wisps, sprites, lanterns, djinns, wraiths, whirls of dust, living ice and living fire. */
final class Spirits {

    private final Plate p;
    private final Look k;
    private final Coat c;
    /** Up at the first picture, lower at the second. */
    private final double bob;

    private Spirits(Plate p, Look k) {
        this.p = p;
        this.k = k;
        c = new Coat(p, k, Grain.NONE);
        bob = k.pose(-0.015, 0.02);
    }

    static void draw(Plate p, Look k) {
        Spirits a = new Spirits(p, k);
        if (k.has("dust")) {
            a.whirl();
        } else if (k.has("ice")) {
            a.shard();
        } else if (k.has("hood")) {
            a.wraith();
        } else if (k.has("fire")) {
            a.elemental();
        } else if (k.has("djinn")) {
            a.djinn();
        } else if (k.has("lantern")) {
            a.lantern();
        } else {
            a.wisp();
        }
        if (k.has("glow")) {
            p.shine(k.light());
        }
    }

    private void eyes(double x, double y, double apart, double r, int colour) {
        double e = p.least(r, 0.9);
        p.pinned(x, y, () -> {
            for (int i = 0; i < 2; i++) {
                p.flat(oval(x + i * apart, y, e, e * 1.35), colour);
            }
        });
    }

    // ---------------------------------------------------------------- wisps and sprites

    /** A drop of light with a tail, its heart almost white; a sprite has wings like leaves. */
    private void wisp() {
        double y = 0.56 + bob, sway = k.pose(-0.05, 0.05);
        if (k.has("flower")) {
            for (int i = -1; i <= 1; i += 2) {
                double up = k.pose(0.17, 0.02);
                p.part(blob(0.5 + i * 0.10, y, 0.5 + i * 0.26, y - 0.10 - up, 0.5 + i * 0.44, y - 0.12 - up, 0.5 + i * 0.36, y + 0.06 - up * 0.4), c.dark.lift(1).round(0.05));
                p.mark(tube(0.5 + i * 0.12, y, 0.5 / p.n, 0.5 + i * 0.40, y - 0.10 - up, 0.5 / p.n), c.light.tones());
            }
        }
        p.fresh();
        p.part(blob(0.26, y + 0.04, 0.33, y - 0.15, 0.43, y - 0.27, 0.50 + sway, y - 0.46, 0.57, y - 0.27, 0.68, y - 0.15, 0.74, y + 0.04, 0.66, y + 0.20, 0.5, y + 0.26, 0.34, y + 0.20), c.main.round(0.2));
        p.mark(blob(0.33, y + 0.05, 0.42, y - 0.12, 0.5 + sway * 0.5, y - 0.26, 0.58, y - 0.12, 0.67, y + 0.05, 0.5, y + 0.19), c.light.tones(), 0.5);
        p.mark(oval(0.5, y + 0.06, 0.12 + 0.06 * k.bite(), 0.11 + 0.06 * k.bite()), Tones.of(Tones.WHITE), 1);
        eyes(0.46, y + 0.01, 0.15, 0.028, Tones.times(k.dark(), 0.45));
        for (int i = 0; i < 4; i++) {
            double a = i * 1.7 + k.pose(0, 0.6), r = 1 + 0.25 * k.bite();
            p.square(0.5 + Math.cos(a) * 0.36 * r, y - 0.02 + Math.sin(a) * 0.30 * r, k.light());
        }
        if (k.has("flower")) {
            p.part(tube(0.47, y - 0.24, p.least(0.014, 0.5), 0.40, y - 0.36, p.least(0.012, 0.5)), c.dark.lift(1));
            p.flat(oval(0.39, y - 0.38, p.least(0.035, 1), p.least(0.035, 1)), 0xF8C8E0);
        }
    }

    // ---------------------------------------------------------------- lanterns

    private void lantern() {
        double y = 0.58 + bob, swing = k.pose(-0.015, 0.015);
        Skin iron = Skin.of(0x4A4650).round(0.03);
        p.part(tube(0.38 + swing, y - 0.22, p.least(0.014, 0.6), 0.5, y - 0.36, p.least(0.014, 0.6), 0.62 + swing, y - 0.22, p.least(0.014, 0.6)), iron);
        p.part(poly(0.29 + swing, y - 0.14, 0.40 + swing, y - 0.25, 0.60 + swing, y - 0.25, 0.71 + swing, y - 0.14), iron.lift(1));
        p.fresh();
        p.part(blob(0.32 + swing, y - 0.14, 0.68 + swing, y - 0.14, 0.72 + swing, y + 0.06, 0.65 + swing, y + 0.21, 0.35 + swing, y + 0.21, 0.28 + swing, y + 0.06), c.main.round(0.2));
        p.mark(oval(0.5 + swing, y + 0.05, 0.17, 0.15), c.light.tones(), 1);
        p.mark(blob(0.42 + swing, y + 0.12, 0.44 + swing, y, 0.5 - swing, y - 0.11, 0.57 + swing, y, 0.59 + swing, y + 0.12, 0.5 + swing, y + 0.16), c.accent.tones(), 1.5);
        eyes(0.455 + swing, y + 0.065, 0.10, 0.022, 0x2A3A20);
        for (int i = -1; i <= 1; i += 2) {
            p.part(tube(0.5 + i * 0.19 + swing, y - 0.14, p.least(0.013, 0.55), 0.5 + i * 0.205 + swing, y + 0.05, p.least(0.013, 0.55), 0.5 + i * 0.16 + swing, y + 0.21, p.least(0.013, 0.55)), iron);
        }
        p.part(poly(0.32 + swing, y + 0.19, 0.68 + swing, y + 0.19, 0.61 + swing, y + 0.27, 0.39 + swing, y + 0.27), iron.lift(1));
        double[] ghost = {0.5 + swing, y + 0.26, p.least(0.05, 1), 0.46 - swing, y + 0.33, p.least(0.034, 0.8), 0.53 + swing * 2, y + 0.39, p.least(0.014, 0.5)};
        p.part(tube(ghost), c.accent);
    }

    // ---------------------------------------------------------------- djinns

    /** Smoke below, broad shoulders above, arms crossed, a turban with a jewel. */
    private void djinn() {
        double y = bob, s = k.pose(-0.03, 0.03);
        p.part(tube(0.56 + s, 0.95 + y, 0.012, 0.42 - s, 0.90 + y, 0.040, 0.52 + s, 0.80 + y, 0.062, 0.47 - s * 0.5, 0.70 + y, 0.088, 0.50, 0.58 + y, 0.115), c.main.round(0.08));
        p.mark(tube(0.44 - s, 0.90 + y, 0.012, 0.51 + s, 0.81 + y, 0.018, 0.45, 0.68 + y, 0.02), c.light.tones(), 0.5);
        p.fresh();
        p.part(blob(0.27, 0.45 + y, 0.33, 0.36 + y, 0.50, 0.34 + y, 0.67, 0.36 + y, 0.73, 0.45 + y, 0.64, 0.60 + y, 0.50, 0.66 + y, 0.36, 0.60 + y), c.main);
        p.mark(tube(0.38, 0.605 + y, 0.022, 0.50, 0.635 + y, 0.022, 0.62, 0.605 + y, 0.022), c.accent.tones());
        for (int i = -1; i <= 1; i += 2) {
            p.part(tube(0.5 + i * 0.205, 0.43 + y, 0.062, 0.5 + i * 0.21, 0.53 + y, 0.050, 0.5 - i * 0.05, 0.535 + y + i * 0.018, 0.040), c.main.lift(i < 0 ? 0 : -1));
            p.mark(oval(0.5 + i * 0.09, 0.535 + y + i * 0.01, 0.018, 0.05), c.accent.tones());
        }
        p.fresh();
        p.part(oval(0.52, 0.255 + y, 0.105, 0.115), c.main);
        eyes(0.52, 0.255 + y, 0.075, 0.018, Tones.WHITE);
        p.mark(tube(0.52, 0.32 + y, 0.5 / p.n, 0.60, 0.315 + y, 0.5 / p.n), c.dark.tones(), -1);
        p.part(poly(0.52, 0.35 + y, 0.60, 0.35 + y, 0.57, 0.43 + y), c.dark);
        p.part(blob(0.39, 0.215 + y, 0.40, 0.11 + y, 0.52, 0.055 + y, 0.64, 0.11 + y, 0.65, 0.205 + y, 0.52, 0.18 + y), Skin.of(Tones.WHITE).grain(Grain.CLOTH));
        p.part(oval(0.545, 0.155 + y, p.least(0.026, 0.9), p.least(0.030, 0.9)), c.accent.round(0.03));
        p.part(tube(0.545, 0.11 + y, p.least(0.014, 0.6), 0.51, 0.02 + y, p.least(0.018, 0.6)), c.accent.round(0.03));
    }

    // ---------------------------------------------------------------- whirls

    /** A funnel of turning rings, two eyes in it, grit flying round. */
    private void whirl() {
        double turn = k.pose(-0.022, 0.022);
        int rings = p.n < 30 ? 6 : 8;
        for (int i = 0; i < rings; i++) {
            double t = i / (double) (rings - 1), y = 0.92 - t * 0.68, w = 0.055 + 0.30 * Math.pow(t, 1.25), x = 0.5 + turn * (i % 2 * 2 - 1) + 0.03 * Math.sin(i * 1.9);
            p.fresh();
            p.part(blob(x - w, y, x - w * 0.6, y - 0.055, x + w * 0.6, y - 0.060, x + w, y - 0.010, x + w * 0.55, y + 0.050, x - w * 0.55, y + 0.052), (i % 2 == 0 ? c.main : c.main.lift(-1)).round(0.05));
            p.mark(tube(x - w * 0.8, y - 0.012, p.least(0.010, 0.5), x + turn * 4, y + 0.020, p.least(0.012, 0.6), x + w * 0.8, y - 0.02, p.least(0.008, 0.5)), c.light.tones(), 0.7);
        }
        p.mark(oval(0.5, 0.215, 0.25, 0.022), c.dark.tones(), 0.5);
        double y = 0.42;
        p.fresh();
        for (int i = 0; i < 2; i++) {
            double x = 0.47 + i * 0.15, r = p.least(0.040, 1.2);
            p.flat(oval(x, y, r, r * 1.1), Tones.times(k.dark(), 0.45));
            p.square(x, y - 0.3 / p.n, k.has("glow") ? k.accent() : k.light());
        }
        p.flat(oval(0.54, y + 0.12, p.least(0.045, 1.2) + 0.03 * k.bite(), p.least(0.028, 0.8) + 0.03 * k.bite()), Tones.times(k.dark(), 0.45));
        for (int i = 0; i < 7; i++) {
            double a = i * 0.95 + 2 * Math.PI * k.at().turn(), r = 0.36 + 0.07 * (i % 3);
            p.square(0.5 + Math.cos(a) * r, 0.52 + Math.sin(a) * r * 0.75, i % 2 == 0 ? k.light() : k.dark());
        }
    }

    // ---------------------------------------------------------------- living ice

    private void shard() {
        // Its six splinters turn around it, two places a round; they fly out when it strikes
        double y = 0.52 + bob, turn = k.at().going() ? 2 * Math.PI / 3 * k.at().turn() : 0;
        for (int i = 0; i < 6; i++) {
            double a = Math.PI * i / 3 + 0.52 + turn, r = 0.34 + 0.05 * k.bite(), x = 0.5 + Math.cos(a) * r, sy = y + Math.sin(a) * r * 0.95, w = 0.045;
            p.part(poly(x + Math.cos(a) * 0.10, sy + Math.sin(a) * 0.10, x - Math.sin(a) * w, sy + Math.cos(a) * w, x - Math.cos(a) * 0.08, sy - Math.sin(a) * 0.08, x + Math.sin(a) * w, sy - Math.cos(a) * w), c.light.lift(-(i % 2)).round(0.03));
        }
        p.fresh();
        p.part(poly(0.5, y - 0.36, 0.67, y - 0.12, 0.68, y + 0.10, 0.5, y + 0.37, 0.32, y + 0.10, 0.33, y - 0.12), c.main.round(0.05));
        p.mark(poly(0.5, y - 0.36, 0.33, y - 0.12, 0.42, y - 0.05, 0.5, y - 0.12), c.light.tones(), 1);
        p.mark(poly(0.33, y - 0.12, 0.42, y - 0.05, 0.40, y + 0.12, 0.32, y + 0.10), c.light.tones());
        p.mark(poly(0.67, y - 0.12, 0.60, y - 0.05, 0.62, y + 0.12, 0.68, y + 0.10), c.dark.tones(), 0.7);
        p.mark(poly(0.5, y + 0.37, 0.62, y + 0.12, 0.68, y + 0.10), c.dark.tones());
        p.mark(poly(0.5, y + 0.37, 0.40, y + 0.12, 0.5, y + 0.18, 0.62, y + 0.12), c.main.tones(), -1);
        eyes(0.47, y + 0.01, 0.12, 0.028, Tones.times(k.dark(), 0.4));
        p.square(0.44, y - 0.17, Tones.WHITE);
        p.square(0.45, y - 0.20, Tones.WHITE);
    }

    // ---------------------------------------------------------------- living fire

    private void elemental() {
        double s = k.pose(-0.035, 0.035);
        Skin deep = c.dark.round(0.05).lift(1);
        p.shine(Tones.FLAME);
        p.fresh();
        p.part(blob(0.40, 0.95, 0.30, 0.84, 0.25, 0.66, 0.29, 0.48, 0.27 + s, 0.30, 0.38, 0.38, 0.42 - s, 0.16, 0.51 + s, 0.03, 0.58, 0.20, 0.64 - s, 0.35, 0.74 + s, 0.26, 0.72, 0.48, 0.76, 0.66, 0.70, 0.84, 0.60, 0.95), deep);
        for (int i = -1; i <= 1; i += 2) {
            // Its arms, thrown up as it strikes
            double up = s * i + 0.10 * k.bite();
            p.part(tube(0.5 + i * 0.18, 0.56, 0.060, 0.5 + i * 0.33, 0.58 + s * i, 0.052, 0.5 + i * 0.41, 0.44 + up, 0.036, 0.5 + i * 0.40 + 0.04 * k.bite(), 0.34 + up, 0.010), c.main.round(0.05).lift(i < 0 ? 0 : -1));
        }
        p.fresh();
        p.part(blob(0.42, 0.93, 0.34, 0.80, 0.32, 0.62, 0.38, 0.46, 0.44 - s, 0.28, 0.51 + s, 0.16, 0.57, 0.32, 0.64, 0.46, 0.68, 0.62, 0.65, 0.80, 0.58, 0.93), c.main.round(0.10));
        p.part(blob(0.45, 0.90, 0.40, 0.78, 0.41, 0.62, 0.50 + s * 0.5, 0.44, 0.60, 0.62, 0.60, 0.78, 0.55, 0.90), Skin.of(k.light()).soft().round(0.08));
        p.mark(oval(0.505, 0.78, 0.055, 0.09), Tones.of(Tones.WHITE), 1);
        double y = 0.50, r = p.least(0.034, 1);
        for (int i = 0; i < 2; i++) {
            p.flat(poly(0.43 + i * 0.12, y - r * (i == 0 ? 1.1 : 0.4), 0.43 + i * 0.12 + r * 2, y - r * (i == 0 ? 0.4 : 1.1), 0.43 + i * 0.12 + r * 1.6, y + r, 0.43 + i * 0.12 + r * 0.3, y + r), Tones.times(k.dark(), 0.35));
        }
        p.flat(blob(0.45, y + 0.10, 0.52, y + 0.085, 0.61, y + 0.10, 0.57, y + 0.16, 0.49, y + 0.16), Tones.times(k.dark(), 0.35));
        for (int i = 0; i < 6; i++) {
            p.square(0.20 + 0.12 * i, 0.12 + 0.10 * ((i + k.at().flicker()) % 3), i % 2 == 0 ? Tones.SPARK : Tones.FLAME);
        }
    }

    // ---------------------------------------------------------------- wraiths

    /** A burning cloak with nobody in it: claws, two eyes in the dark of its hood. */
    private void wraith() {
        double y = bob, s = k.pose(0, 0.03), reach = k.at().blow();
        Skin cloak = c.dark.grain(Grain.CLOTH).lift(1);
        claw(0.66, 0.47 + y, 0.83 + 0.04 * reach, 0.52 + y - s - 0.05 * reach, cloak.far());
        p.fresh();
        p.part(blob(0.34, 0.42 + y, 0.50, 0.32 + y, 0.66, 0.42 + y, 0.70, 0.62 + y, 0.74 + s, 0.84 + y, 0.62, 0.78 + y, 0.56 + s, 0.95 + y, 0.47, 0.80 + y, 0.36 + s, 0.93 + y, 0.33, 0.78 + y, 0.20 + s, 0.82 + y, 0.29, 0.62 + y), cloak);
        for (int i = 0; i < 4; i++) {
            double x = 0.29 + i * 0.13 + s;
            p.mark(oval(x, 0.86 + y - 0.03 * (i % 2), 0.05, 0.075), c.light.tones(), 0.6);
            p.mark(oval(x, 0.90 + y - 0.03 * (i % 2), 0.028, 0.045), c.accent.tones(), 1);
        }
        p.fresh();
        p.part(blob(0.34, 0.33 + y, 0.33, 0.17 + y, 0.42, 0.05 + y, 0.56, 0.05 + y, 0.69, 0.18 + y, 0.70, 0.34 + y, 0.58, 0.42 + y, 0.42, 0.42 + y), cloak.lift(1));
        p.flat(blob(0.45, 0.31 + y, 0.46, 0.18 + y, 0.56, 0.11 + y, 0.66, 0.20 + y, 0.67, 0.32 + y, 0.56, 0.385 + y), 0x140408);
        eyes(0.52, 0.245 + y, 0.095, 0.024, k.accent());
        claw(0.36, 0.48 + y, 0.60 + 0.20 * reach, 0.60 + y + s - 0.13 * reach, cloak);
        c.flames(0.46, 0.10 + y, 0.10, 0.11);
    }

    private void claw(double x, double y, double hx, double hy, Skin sleeve) {
        p.fresh();
        for (int i = 0; i < 3; i++) {
            p.part(tube(hx - 0.02, hy, p.least(0.014, 0.6), hx + 0.05, hy - 0.02 + i * 0.03, p.least(0.012, 0.5), hx + 0.085, hy + 0.02 + i * 0.03, p.least(0.008, 0.45)), Skin.of(Tones.mix(k.light(), Tones.BONE, 0.4)).round(0.02));
        }
        p.part(blob(x - 0.05, y - 0.04, x + 0.03, y - 0.05, hx, hy - 0.05, hx + 0.005, hy + 0.09, (x + hx) / 2, (y + hy) / 2 + 0.06, x - 0.04, y + 0.05), sleeve);
    }
}
