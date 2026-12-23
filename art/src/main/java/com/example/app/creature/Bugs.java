package com.example.app.creature;

import com.example.app.paint.Grain;
import com.example.app.paint.Plate;
import com.example.app.paint.Shapes;
import com.example.app.paint.Skin;
import com.example.app.paint.Tones;

import static com.example.app.paint.Shapes.blob;
import static com.example.app.paint.Shapes.oval;
import static com.example.app.paint.Shapes.poly;
import static com.example.app.paint.Shapes.tube;

/** Insects: bees and hornets, mosquitoes, moths, beetles, ants. */
final class Bugs {

    private final Plate p;
    private final Look k;
    private final Coat c;
    private final double thin;

    private Bugs(Plate p, Look k) {
        this.p = p;
        this.k = k;
        c = new Coat(p, k, Grain.NONE);
        thin = p.least(0.012, p.n < 26 ? 0.45 : 0.6);
    }

    static void draw(Plate p, Look k) {
        Bugs b = new Bugs(p, k);
        if (!k.has("wings_bug")) {
            if (k.has("shell")) {
                b.beetle();
            } else {
                b.ant();
            }
        } else if (!k.has("stinger")) {
            b.moth();
        } else if (k.has("stripes")) {
            b.bee();
        } else {
            b.mosquito();
        }
    }

    /** A leg with a knee; every other one is on the ground while the rest go forward. */
    private void leg(double x, double y, double reach, double knee, double foot, int i, Skin skin) {
        Moment.Step f = k.foot(i % 2 == 0 ? Gait.NEAR_HIND : Gait.FAR_HIND);
        double s = f.x() + (i % 2 == 0 ? 0.02 : -0.02);
        p.part(tube(x, y, thin * 1.5, x + reach * 0.55 + s * 0.5, knee - f.up() * 0.6, thin * 1.2, x + reach + s, foot - f.up(), thin), skin.round(0.02));
        p.sole(f.leg());
    }

    private void antennae(double x, double y, double reach, double rise) {
        for (int i = 0; i < 2; i++) {
            p.part(tube(x - i * 0.03, y, thin, x + reach * 0.4 - i * 0.03, y - rise, thin * 0.9, x + reach - i * 0.05, y - rise * 0.75 - i * 0.03, thin), c.dark.round(0.02).lift(-i));
        }
    }

    // ---------------------------------------------------------------- bees, hornets

    private void bee() {
        double y = 0.60 + k.pose(0.01, -0.01);
        beeWing(0.55, y - 0.14, true);
        for (int i = 0; i < 3; i++) {
            p.part(tube(0.50 + i * 0.05, y + 0.08, thin * 1.4, 0.48 + i * 0.06, y + 0.17, thin * 1.1, 0.45 + i * 0.07 + k.pose(0, 0.015), y + 0.25, thin), c.dark.round(0.02));
        }
        p.part(poly(0.13, y + 0.10, 0.005, y + 0.20, 0.16, y + 0.17), Skin.of(k.dark()).round(0.02));
        p.fresh();
        p.part(blob(0.09, y + 0.13, 0.13, y - 0.01, 0.27, y - 0.10, 0.42, y - 0.08, 0.48, y + 0.02, 0.42, y + 0.12, 0.26, y + 0.19, 0.14, y + 0.20), c.main.grain(p.n >= 26 ? Grain.FUR : Grain.NONE));
        for (int i = 0; i < 4; i++) {
            double x = 0.15 + i * 0.085;
            p.mark(blob(x, y - 0.14, x + 0.042, y - 0.14, x + 0.055, y + 0.03, x + 0.030, y + 0.25, x - 0.012, y + 0.25, x + 0.012, y + 0.03), c.dark.tones(), 0.5);
        }
        p.part(oval(0.545, y - 0.01, 0.115, 0.115), Skin.of(Tones.mix(k.main(), k.light(), 0.35)).grain(Grain.FUR).fringe(1));
        p.fresh();
        p.part(oval(0.715, y + 0.015, 0.088, 0.092), c.dark.lift(1));
        p.mark(oval(0.76, y + 0.05, 0.04, 0.05), c.main.tones());
        c.eye(0.725, y - 0.01, Math.max(0.038, 1.0 / p.n), 0x3A2418);
        antennae(0.75, y - 0.065, 0.13, 0.12);
        p.part(tube(0.77, y + 0.085, thin, 0.79, y + 0.13, thin), c.dark);
        beeWing(0.50, y - 0.10, false);
        if (k.has("crown") || p.n >= 44) {
            c.crown(0.69, y - 0.075, 0.06);
        }
    }

    /** A clear wing with veins. */
    private void beeWing(double x, double y, boolean far) {
        double up = k.flutter(1, 0.45), off = far ? 0.08 : 0;
        Skin glass = Skin.of(far ? 0xB8CCE0 : 0xDCEAF8).round(0.03);
        p.fresh();
        p.part(tube(x + off, y, 0.02, x - 0.08 + off, y - 0.17 * up, 0.060, x - 0.21 + off, y - 0.30 * up, 0.055), glass);
        p.part(tube(x + off, y, 0.015, x - 0.13 + off, y - 0.07 * up, 0.040, x - 0.22 + off, y - 0.12 * up, 0.035), glass.lift(-1));
        if (p.n >= 26) {
            p.mark(tube(x + off, y, 0.4 / p.n, x - 0.08 + off, y - 0.17 * up, 0.4 / p.n, x - 0.22 + off, y - 0.31 * up, 0.4 / p.n), Tones.of(0x8AA0B8));
        }
    }

    // ---------------------------------------------------------------- mosquitoes

    private void mosquito() {
        double y = 0.50 + k.pose(0.01, -0.01);
        beeWing(0.54, y - 0.06, true);
        for (int i = p.n < 26 ? 3 : 0; i < 6; i++) {
            double x = 0.50 + i % 3 * 0.05, reach = -0.22 + i % 3 * 0.20 + i / 3 * 0.05;
            leg(x, y + 0.05, reach, y + (i % 3 == 1 ? 0.12 : 0.0), 0.93, i, i < 3 ? c.dark.far() : c.dark.lift(1));
        }
        double[] belly = {0.53, y + 0.02, 0.035, 0.36, y + 0.10, 0.052, 0.19, y + 0.21, 0.030};
        p.fresh();
        p.part(tube(belly), Skin.of(Tones.mix(k.main(), k.accent(), 0.45)));
        c.rings(belly, 6, c.dark.tones());
        p.part(oval(0.56, y, 0.075, 0.07), c.main.grain(Grain.FUR));
        p.part(tube(0.72, y + 0.06, thin * 1.2, 0.80, y + 0.18, thin, 0.86, y + 0.33, thin * 0.8), c.dark.lift(1).round(0.02));
        p.part(oval(0.68, y + 0.03, 0.058, 0.055), c.dark.lift(1));
        c.eye(0.695, y + 0.02, Math.max(0.03, 1.0 / p.n), k.accent());
        antennae(0.71, y - 0.01, 0.12, 0.08);
        beeWing(0.50, y - 0.05, false);
    }

    // ---------------------------------------------------------------- moths

    private void moth() {
        double y = 0.55 + k.pose(0.01, -0.01);
        mothWing(y, true);
        double[] belly = {0.47, y + 0.02, 0.055, 0.36, y + 0.13, 0.060, 0.25, y + 0.25, 0.028};
        p.fresh();
        p.part(tube(belly), c.light.lift(-1).grain(Grain.FUR));
        c.rings(belly, 6, c.main.tones());
        for (int i = 0; i < 3; i++) {
            p.part(tube(0.52 + i * 0.03, y + 0.06, thin * 1.2, 0.54 + i * 0.045, y + 0.21, thin), c.dark);
        }
        p.part(oval(0.54, y - 0.01, 0.095, 0.095), c.light.grain(Grain.FUR).fringe(1));
        p.part(oval(0.655, y - 0.05, 0.068, 0.066), c.main.grain(Grain.FUR));
        c.eye(0.675, y - 0.06, Math.max(0.028, 1.0 / p.n), k.accent());
        for (int i = 0; i < 2; i++) {
            double[] feeler = {0.68 - i * 0.03, y - 0.10, thin, 0.74 - i * 0.05, y - 0.23, thin, 0.85 - i * 0.09, y - 0.30, thin};
            p.part(tube(feeler), c.light.round(0.02).lift(-i));
            for (int j = 1; j < 6; j++) {
                double[] at = Shapes.along(feeler, j / 6.0);
                p.square(at[0] + 0.02, at[1] + 0.02, k.light());
            }
        }
        mothWing(y, false);
        if (k.has("glow")) {
            p.shine(k.accent());
        }
    }

    /** Two broad wings with an eye drawn on each. */
    private void mothWing(double y, boolean far) {
        double up = k.pose(1, 0.55), x = far ? 0.60 : 0.50;
        Skin skin = far ? c.main.far().grain(Grain.FUR) : c.main.grain(Grain.FUR);
        p.fresh();
        p.part(blob(x - 0.02, y - 0.02, x - 0.16, y + 0.06, x - 0.30, y + 0.22 * up, x - 0.36, y + 0.12, x - 0.30, y - 0.04), skin.lift(-1));
        p.part(blob(x, y - 0.03, x - 0.05, y - 0.26 * up, x - 0.20, y - 0.46 * up, x - 0.40, y - 0.47 * up, x - 0.40, y - 0.24 * up, x - 0.26, y - 0.04), skin);
        p.mark(tube(x - 0.10, y - 0.42 * up, 0.012, x - 0.27, y - 0.34 * up, 0.014, x - 0.36, y - 0.16 * up, 0.012), c.light.tones());
        p.mark(oval(x - 0.25, y - 0.27 * up, 0.062, 0.062 * up), c.dark.tones(), -0.5);
        p.mark(oval(x - 0.25, y - 0.27 * up, 0.040, 0.040 * up), c.accent.tones(), 1);
        p.mark(oval(x - 0.245, y - 0.27 * up, 0.018, 0.018 * up), Tones.of(Tones.BLACK));
        p.mark(oval(x - 0.27, y + 0.09, 0.035, 0.03), c.accent.tones(), 0.5);
    }

    // ---------------------------------------------------------------- beetles

    private void beetle() {
        double y = 0.76;
        for (int i = 0; i < 3; i++) {
            leg(0.30 + i * 0.16, y + 0.04, 0.06 + (i - 1) * 0.06, y + 0.02, 0.945, i + 1, c.dark.far());
        }
        if (k.has("crystals")) {
            crystals(0.18, 0.52, y - 0.14);
        }
        p.fresh();
        p.part(blob(0.08, y + 0.09, 0.10, y - 0.07, 0.22, y - 0.20, 0.38, y - 0.23, 0.52, y - 0.17, 0.59, y - 0.02, 0.58, y + 0.09, 0.32, y + 0.13), c.main.round(0.16));
        shine(y);
        p.part(blob(0.50, y + 0.09, 0.51, y - 0.11, 0.59, y - 0.16, 0.69, y - 0.08, 0.71, y + 0.06, 0.62, y + 0.10), c.main.lift(-1));
        p.part(blob(0.67, y + 0.07, 0.68, y - 0.06, 0.76, y - 0.08, 0.83, y, 0.80, y + 0.08), c.dark.lift(1));
        p.part(tube(0.80, y + 0.05, 0.016, 0.87, y + 0.06, 0.014, 0.89, y + 0.02, 0.008), c.dark.lift(1).round(0.02));
        if (k.has("horn")) {
            p.part(tube(0.77, y - 0.06, 0.030, 0.88, y - 0.13, 0.024, 0.90, y - 0.27, 0.010), c.accent.round(0.03));
            p.part(tube(0.60, y - 0.14, 0.024, 0.68, y - 0.21, 0.018, 0.75, y - 0.23, 0.008), c.accent.round(0.03));
        } else {
            antennae(0.77, y - 0.06, 0.13, 0.10);
        }
        c.eye(0.765, y - 0.02, Math.max(0.018, 0.5 / p.n), k.accent());
        for (int i = 0; i < 3; i++) {
            leg(0.26 + i * 0.17, y + 0.07, 0.02 + (i - 1) * 0.09, y + 0.06, 0.955, i, c.dark.lift(1));
        }
        if (k.has("fire")) {
            c.flames(0.32, y - 0.17, 0.12, 0.17);
        }
        if (k.has("glow")) {
            p.shine(k.accent());
        }
    }

    /** The two wing cases: the line between them, their dimples and the light on them. */
    private void shine(double y) {
        p.mark(tube(0.10, y - 0.05, 0.5 / p.n, 0.34, y - 0.11, 0.5 / p.n, 0.56, y - 0.06, 0.5 / p.n), c.dark.tones(), -0.5);
        p.mark(tube(0.09, y + 0.075, 0.016, 0.32, y + 0.10, 0.018, 0.57, y + 0.075, 0.016), c.dark.tones());
        for (int i = 0; i < 6 && p.n >= 24; i++) {
            p.mark(oval(0.17 + i * 0.065, y + 0.005 + 0.02 * (i % 2), 0.5 / p.n, 0.5 / p.n), c.dark.tones(), 0.5);
        }
        p.mark(tube(0.20, y - 0.145, p.least(0.012, 0.5), 0.30, y - 0.18, p.least(0.016, 0.5), 0.40, y - 0.18, p.least(0.010, 0.5)), c.light.tones(), 0.6);
        p.speck(0.25, y - 0.155, Tones.WHITE);
        if (k.has("fire")) {
            p.mark(tube(0.16, y - 0.02, 0.6 / p.n, 0.28, y + 0.03, 0.6 / p.n, 0.44, y - 0.01, 0.6 / p.n), Tones.of(k.accent()), 1);
        }
    }

    private void crystals(double x0, double x1, double foot) {
        for (int i = 0; i < 4; i++) {
            double x = x0 + (x1 - x0) * i / 3, h = 0.13 + 0.09 * (i % 2);
            p.part(poly(x - 0.035, foot + 0.09, x - 0.045, foot - h * 0.6, x - 0.01, foot - h, x + 0.035, foot - h * 0.5, x + 0.04, foot + 0.09), c.light.round(0.02));
            p.part(poly(x - 0.045, foot - h * 0.6, x - 0.01, foot - h, x - 0.005, foot + 0.09, x - 0.035, foot + 0.09), c.accent.soft().round(0.02));
        }
    }

    // ---------------------------------------------------------------- ants

    private void ant() {
        double y = 0.74;
        for (int i = 0; i < 3; i++) {
            leg(0.44 + i * 0.05, y + 0.02, -0.16 + i * 0.17, y - 0.06, 0.945, i + 1, c.dark.far());
        }
        p.fresh();
        p.part(blob(0.03, y + 0.05, 0.09, y - 0.10, 0.23, y - 0.13, 0.35, y - 0.03, 0.30, y + 0.10, 0.14, y + 0.13), c.main);
        for (int i = 0; i < 3; i++) {
            p.mark(blob(0.10 + i * 0.07, y - 0.16, 0.13 + i * 0.07, y - 0.16, 0.16 + i * 0.06, y, 0.12 + i * 0.07, y + 0.15, 0.09 + i * 0.07, y + 0.15, 0.12 + i * 0.07, y), c.dark.tones(), 0.7);
        }
        p.part(oval(0.39, y + 0.02, 0.035, 0.035), c.dark.lift(1));
        p.part(oval(0.50, y - 0.02, 0.095, 0.062), c.main.lift(-1));
        p.fresh();
        p.part(blob(0.60, y - 0.04, 0.68, y - 0.13, 0.79, y - 0.10, 0.83, y - 0.01, 0.76, y + 0.06, 0.64, y + 0.05), c.main);
        double open = 0.045 * k.bite();
        p.part(tube(0.79, y + 0.03, 0.020, 0.88, y + 0.05 - open, 0.018, 0.90, y - 0.01 - open, 0.008), c.dark.lift(1).round(0.02));
        p.part(tube(0.77, y + 0.05, 0.018, 0.84, y + 0.10 + open, 0.016, 0.89, y + 0.08 + open, 0.008), c.dark.lift(1).round(0.02));
        c.eye(0.74, y - 0.045, Math.max(0.024, 1.0 / p.n), 0x1A1010);
        antennae(0.75, y - 0.11, 0.17, 0.10);
        for (int i = 0; i < 3; i++) {
            leg(0.44 + i * 0.05, y + 0.03, -0.20 + i * 0.17, y - 0.04, 0.955, i, c.dark.lift(1));
        }
        if (k.has("crystals")) {
            crystals(0.10, 0.28, y - 0.08);
        }
        if (k.has("fire")) {
            c.flames(0.20, y - 0.09, 0.09, 0.14);
        }
    }
}
