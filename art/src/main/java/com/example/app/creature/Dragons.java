package com.example.app.creature;

import com.example.app.paint.Grain;
import com.example.app.paint.Plate;
import com.example.app.paint.Skin;
import com.example.app.paint.Tones;

import static com.example.app.paint.Shapes.along;
import static com.example.app.paint.Shapes.blob;
import static com.example.app.paint.Shapes.oval;
import static com.example.app.paint.Shapes.poly;
import static com.example.app.paint.Shapes.tube;

/** Drakes, on two legs, and the great dragon, on four: scales, a belly of plates, wings of skin. */
final class Dragons {

    private static final double[] WRIST_UP = {-0.02, -0.62}, WRIST_DOWN = {-0.26, -0.36};
    private static final double[][] UP = {{-0.42, -1.02}, {-0.82, -0.72}, {-0.92, -0.28}, {-0.62, 0.06}}, DOWN = {{-0.86, -0.44}, {-0.93, 0.0}, {-0.74, 0.32}, {-0.40, 0.34}};

    private final Plate p;
    private final Look k;
    private final Coat c;
    private final Wings wings;
    private final Skin web;

    private Dragons(Plate p, Look k) {
        this.p = p;
        this.k = k;
        c = new Coat(p, k, Grain.SCALES);
        wings = new Wings(p);
        web = Skin.of(Tones.mix(k.main(), k.light(), 0.55)).grain(Grain.HIDE);
    }

    private void wing(double x, double y, double size, Skin bone, Skin skin) {
        wings.skin(x, y, size, k.beat(), WRIST_UP, WRIST_DOWN, UP, DOWN, bone, skin);
    }

    /** Pale plates across a belly or a throat. */
    private void plates(double[] line, int many) {
        p.mark(tube(line), c.light.tones(), 0.3);
        for (int i = 0; i <= many && p.n >= 32; i++) {
            double[] at = along(line, i / (double) many);
            p.mark(tube(at[0] - at[2], at[1] - 0.004, 0.45 / p.n, at[0] + at[2], at[1] + 0.004, 0.45 / p.n), c.light.tones(), -1.4);
        }
    }

    private void ridge(double[] line, double from, double to, double tall) {
        c.thorns(line, from, to, k.has("spikes") ? tall : tall * 0.55, k.has("spikes") ? c.accent.lift(-1) : c.dark);
    }

    // ---------------------------------------------------------------- drakes

    static void drake(Plate p, Look k) {
        new Dragons(p, k).drake();
    }

    private void drake() {
        double s = k.pose(0, 0.03);
        boolean young = k.has("small");
        double size = young ? 0.38 : 0.50;
        wing(0.55, 0.50, size * 0.92, c.dark.far(), web.far());
        double[] tail = {0.36, 0.64, 0.085, 0.24, 0.78, 0.055, 0.12, 0.80 - s, 0.034, 0.045, 0.70 - s, 0.012};
        ridge(tail, 0.05, 0.85, 0.06);
        p.part(tube(tail), c.main);
        p.part(poly(0.055, 0.72 - s, 0.02, 0.60 - s, 0.12, 0.64 - s), c.accent);
        leg(0.53, 0.66, 0.050, c.main.far(), k.foot(Gait.FAR_HIND));
        double[] neck = young ? new double[]{0.52, 0.56, 0.105, 0.63, 0.45, 0.082, 0.69, 0.36, 0.080} : new double[]{0.53, 0.55, 0.105, 0.67, 0.49, 0.066, 0.68, 0.36, 0.054, 0.74, 0.275, 0.052};
        ridge(neck, 0.05, 0.95, 0.075);
        p.fresh();
        p.part(tube(neck), c.main.soft());
        p.part(blob(0.30, 0.64, 0.34, 0.51, 0.48, 0.45, 0.62, 0.50, 0.65, 0.62, 0.57, 0.74, 0.42, 0.76), c.main.soft());
        plates(young ? new double[]{0.47, 0.73, 0.055, 0.62, 0.63, 0.055, 0.72, 0.46, 0.04} : new double[]{0.46, 0.73, 0.055, 0.62, 0.63, 0.055, 0.72, 0.51, 0.026, 0.725, 0.38, 0.020}, 8);
        leg(0.42, 0.66, 0.060, c.main, k.foot(Gait.NEAR_HIND));
        if (young) {
            head(0.74, 0.31, 0.105);
        } else {
            head(0.79, 0.245, 0.078);
        }
        if (k.has("fire")) {
            c.flames(0.10, 0.64 - s, 0.07, 0.11);
        }
        wing(0.46, 0.51, size, c.dark.lift(1), web);
    }

    private void leg(double at, double hip, double w, Skin skin, Moment.Step s) {
        double fx = s.x(), up = s.up(), x = at + fx * 0.25, foot = at + w * 0.1 + fx;
        p.fresh();
        p.part(blob(x - w * 1.6, hip, x, hip - w * 1.5, x + w * 1.5, hip, x + w, hip + w * 1.9, x - w * 0.8, hip + w * 1.8), skin);
        p.part(tube(x + w * 0.2, hip + w * 1.6, w * 0.75, at - w * 0.5 + fx * 0.8, (hip + 0.94) / 2 + w - up * 0.7, w * 0.6, foot, 0.925 - up, w * 0.55), skin);
        foot(foot, up, w, skin);
        p.sole(s.leg());
    }

    private void foot(double x, double up, double w, Skin skin) {
        for (int i = 0; i < 3; i++) {
            double tx = x + w * (0.2 + i * 0.85);
            p.part(oval(tx, 0.940 - up, w * 0.55, 0.022), skin);
            p.part(poly(tx + w * 0.25, 0.925 - up, tx + w * 0.95, 0.965 - up, tx + w * 0.1, 0.965 - up), Skin.of(Tones.BONE).round(0.02));
        }
    }

    /** Horns, a brow, a long muzzle with teeth, the jaw a little open. */
    private void head(double x, double y, double r) {
        double open = (k.at().going() ? k.pose(0.25, 0.32) : 0.25 + 0.65 * k.bite()) * r;
        Skin horn = Skin.of(Tones.BONE).round(0.03);
        if (k.has("horns")) {
            horn(x, y, r, horn.far(), 0.35);
        }
        p.part(tube(x + r * 0.1, y + r * 0.55, r * 0.42, x + r * 1.5, y + r * 0.72 + open, r * 0.22), c.dark.lift(1));
        if (p.n >= 40) {
            p.part(tube(x + r * 0.5, y + r * 0.55 + open * 0.4, r * 0.12, x + r * 1.4, y + r * 0.58 + open * 0.7, r * 0.08), Skin.of(0xC83848).round(0.02));
        }
        p.fresh();
        p.part(blob(x - r * 0.95, y + r * 0.2, x - r * 0.7, y - r * 0.65, x + r * 0.2, y - r * 0.85, x + r * 0.85, y - r * 0.35, x + r * 1.7, y - r * 0.25, x + r * 2.0, y + r * 0.15, x + r * 1.75, y + r * 0.45, x + r * 0.7, y + r * 0.5, x - r * 0.3, y + r * 0.85), c.main);
        for (int i = 0; i < 4; i++) {
            double tx = x + r * (0.75 + 0.30 * i);
            if (p.n >= 40) {
                p.part(poly(tx, y + r * 0.40, tx + r * 0.10, y + r * 0.78, tx + r * 0.22, y + r * 0.40), Skin.of(Tones.WHITE).round(0.01));
            } else if (i % 2 == 0) {
                p.square(tx, y + r * 0.5, Tones.WHITE);
            }
        }
        p.speck(x + r * 1.75, y - r * 0.05, Tones.BLACK);
        p.part(tube(x - r * 0.1, y - r * 0.50, r * 0.16, x + r * 0.65, y - r * 0.32, r * 0.12), c.dark.lift(1));
        c.eye(x + r * 0.35, y - r * 0.10, Math.max(r * 0.27, 0.8 / p.n), k.accent());
        for (int i = 0; i < 3 && k.any("horns", "spikes"); i++) {
            p.part(poly(x - r * 0.75, y + r * (0.05 + 0.3 * i), x - r * 1.35, y + r * (0.0 + 0.42 * i), x - r * 0.65, y + r * (0.3 + 0.3 * i)), c.accent.lift(-1).round(0.02));
        }
        if (k.has("horns")) {
            horn(x - r * 0.35, y, r, horn, 0);
        }
        if (k.has("crown")) {
            c.crown(x, y - r * 0.7, r * 0.7);
        }
    }

    private void horn(double x, double y, double r, Skin skin, double off) {
        double[] line = {x, y - r * 0.45, r * 0.24, x - r * 0.85, y - r * (0.95 + off), r * 0.19, x - r * 1.75, y - r * (0.95 + off), r * 0.13, x - r * 2.25, y - r * (1.4 + off), r * 0.05};
        p.fresh();
        p.part(tube(line), skin);
        c.rings(line, 9, Tones.of(Tones.times(Tones.BONE, 0.72)));
    }

    // ---------------------------------------------------------------- the great dragon

    static void dragon(Plate p, Look k) {
        new Dragons(p, k).dragon();
    }

    private void dragon() {
        double s = k.pose(0, 0.025);
        wing(0.60, 0.49, 0.47, c.dark.far(), web.far());
        double[] tail = {0.30, 0.68, 0.095, 0.17, 0.80, 0.066, 0.07, 0.86 - s, 0.044, 0.035, 0.74 - s, 0.028, 0.095, 0.655 - s, 0.012};
        ridge(tail, 0.02, 0.92, 0.055);
        p.part(tube(tail), c.main);
        p.part(poly(0.085, 0.67 - s, 0.10, 0.56 - s, 0.185, 0.615 - s, 0.12, 0.665 - s), c.accent.lift(-1));
        leg(0.37, 0.72, 0.052, c.main.far(), k.foot(Gait.FAR_HIND));
        foreleg(0.66, c.main.far(), k.foot(Gait.FAR_FORE));
        double[] neck = {0.56, 0.60, 0.135, 0.69, 0.51, 0.095, 0.71, 0.38, 0.068, 0.755, 0.28, 0.060};
        ridge(neck, 0.02, 0.98, 0.075);
        ridge(new double[]{0.24, 0.62, 0.02, 0.38, 0.52, 0.02, 0.54, 0.49, 0.02}, 0, 1, 0.085);
        p.fresh();
        p.part(tube(neck), c.main.soft());
        p.part(blob(0.20, 0.70, 0.25, 0.57, 0.40, 0.50, 0.58, 0.48, 0.69, 0.57, 0.67, 0.72, 0.56, 0.82, 0.38, 0.83, 0.25, 0.80), c.main.soft().round(0.14));
        plates(new double[]{0.34, 0.82, 0.045, 0.52, 0.80, 0.060, 0.66, 0.68, 0.070, 0.755, 0.53, 0.042, 0.755, 0.40, 0.028, 0.79, 0.31, 0.022}, 16);
        p.part(blob(0.22, 0.72, 0.27, 0.60, 0.38, 0.60, 0.43, 0.71, 0.38, 0.84, 0.26, 0.84), c.main);
        leg(0.32, 0.74, 0.058, c.main, k.foot(Gait.NEAR_HIND));
        foreleg(0.58, c.main, k.foot(Gait.NEAR_FORE));
        head(0.815, 0.235, 0.073);
        if (k.has("fire")) {
            c.flames(0.135, 0.60 - s, 0.055, 0.10);
            breath(0.965, 0.29);
        }
        wing(0.50, 0.52, 0.52, c.dark.lift(1), web);
    }

    private void foreleg(double x, Skin skin, Moment.Step s) {
        double fx = s.x(), up = s.up();
        p.fresh();
        p.part(tube(x + fx * 0.12, 0.66, 0.072, x + 0.035 + fx * 0.5 + up * 0.5, 0.79 - up * 0.4, 0.045, x + 0.005 + fx, 0.92 - up, 0.036), skin);
        foot(x + 0.01 + fx, up, 0.046, skin);
        p.sole(s.leg());
    }

    /** Fire waiting in the open mouth. */
    private void breath(double x, double y) {
        double bite = k.bite();
        p.glow(x - 0.03, y, 0.09, Tones.FLAME);
        for (int i = 0; i < 7 + 30 * bite; i++) {
            double h = (i * 0.37 + k.at().turn()) % 1;
            p.square(x - 0.045 + 0.06 * h - 0.02 * bite, y - 0.012 + (0.03 + 0.05 * bite) * ((i * 0.61) % 1) - 0.05 * h * h * (1 - bite), i % 3 == 0 ? Tones.SPARK : Tones.FLAME);
        }
    }
}
