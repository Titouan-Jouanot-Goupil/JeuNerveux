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

/** Birds of legend: the phoenix, all fire, and griffins, eagles before and lions behind. */
final class Fabled {

    private final Plate p;
    private final Look k;
    private final Coat c;
    private final Wings wings;

    private Fabled(Plate p, Look k) {
        this.p = p;
        this.k = k;
        c = new Coat(p, k, Grain.FEATHERS);
        wings = new Wings(p);
    }

    // ---------------------------------------------------------------- the phoenix

    static void phoenix(Plate p, Look k) {
        new Fabled(p, k).phoenix();
    }

    private void phoenix() {
        Beat beat = k.beat();
        double bob = k.pose(0.008, -0.008), y = 0.55 + bob, sway = k.pose(-0.02, 0.02);
        p.shine(Tones.FLAME);
        wings.feathered(0.60, y - 0.09, beat.far(), 0.42, c.dark, c.main.lift(-1));
        plumes(y, sway);
        for (int i = 0; i < 2; i++) {
            talon(0.47 + i * 0.075 + 0.05 * k.bite(), y + 0.10, c.accent.lift(i - 1));
        }
        double[] neck = {0.60, y - 0.02, 0.095, 0.70, y - 0.09, 0.062, 0.70, y - 0.21, 0.045, 0.76, y - 0.29, 0.044};
        p.fresh();
        p.part(tube(neck), c.main.soft());
        p.part(blob(0.32, y + 0.06, 0.40, y - 0.08, 0.56, y - 0.13, 0.69, y - 0.07, 0.70, y + 0.05, 0.60, y + 0.14, 0.44, y + 0.14), c.main.soft().round(0.14));
        p.mark(blob(0.46, y + 0.09, 0.60, y + 0.03, 0.72, y - 0.06, 0.75, y - 0.19, 0.80, y - 0.20, 0.78, y - 0.04, 0.70, y + 0.14, 0.52, y + 0.20), c.light.tones(), 0.7);
        phoenixHead(0.785, y - 0.315, 0.058);
        c.flames(0.33, y + 0.02, 0.07, 0.12);
        wings.feathered(0.52, y - 0.07, beat.near(), 0.50, c.main.lift(-1), c.light);
        embers(beat.lift() > 0, y);
    }

    /** The same bird on its way across the sky: stretched out, its talons tucked in, its long tail rippling behind. */
    static void phoenixFlying(Plate p, Look k, Beat b) {
        new Fabled(p, k).phoenixFlying(b);
    }

    private void phoenixFlying(Beat b) {
        double y = 0.52 + 0.016 * b.heave();
        p.shine(Tones.FLAME);
        wings.feathered(0.63, y - 0.045, b.far(), 0.41, c.dark.lift(1), c.main.lift(-1));
        streamers(b, y + 0.015);
        for (int i = 0; i < 2; i++) {
            p.part(tube(0.52 + i * 0.05, y + 0.065, 0.024, 0.45 + i * 0.05, y + 0.100, p.least(0.011, 0.6), 0.40 + i * 0.05, y + 0.092, p.least(0.009, 0.5)), c.accent.lift(i - 1));
        }
        double hx = 0.845, hy = y - 0.080 - 0.006 * b.heave();
        p.fresh();
        p.part(tube(0.67, y - 0.01, 0.080, 0.74, y - 0.030, 0.053, 0.79, y - 0.062, 0.042, hx - 0.01, hy, 0.040), c.main.soft());
        p.part(blob(0.38, y + 0.010, 0.48, y - 0.065, 0.61, y - 0.090, 0.73, y - 0.060, 0.755, y + 0.01, 0.67, y + 0.080, 0.53, y + 0.088, 0.43, y + 0.055), c.main.soft().round(0.12));
        p.mark(blob(0.48, y + 0.055, 0.64, y + 0.02, 0.79, y - 0.040, 0.85, y - 0.045, 0.77, y + 0.05, 0.60, y + 0.14), c.light.tones(), 0.7);
        phoenixHead(hx, hy, 0.050);
        wings.feathered(0.57, y - 0.030, b.near(), 0.45, c.main, c.light.lift(1));
    }

    /** The tail in flight: long feathers that wave one after the other and turn to flame at their ends, the middle one the longest. */
    private void streamers(Beat b, double y) {
        for (int i : new int[]{0, 4, 1, 3, 2}) {
            int side = i - 2, out = Math.abs(side);
            double w = 0.034 * b.wave(0.10 + 0.12 * i), end = 0.030 + 0.070 * out;
            double[] line = {0.47, y + side * 0.010, 0.032, 0.34, y + side * 0.024 + w * 0.3, 0.034, 0.17 + end * 0.5, y + side * 0.046 - w * 0.5, 0.028, end, y + side * 0.066 - w, p.least(0.006, 0.5)};
            p.fresh();
            p.part(tube(line), (out == 1 ? c.main : c.dark.lift(1)).round(0.03));
            for (int step = 0; step < 3; step++) {
                double[] at = along(line, 0.80 + 0.07 * step);
                p.mark(oval(at[0] - 0.05, at[1], 0.075 - 0.012 * step, 0.05), Tones.of(step == 0 ? Tones.FLAME : step == 1 ? k.light() : Tones.SPARK), 0.5);
            }
            p.mark(tube(line[0], line[1], 0.4 / p.n, line[3], line[4], 0.4 / p.n, line[6], line[7], 0.4 / p.n), c.light.tones(), 0.5);
        }
    }

    /** Long tail feathers, each with a glowing eye at its end. */
    private void plumes(double y, double sway) {
        for (int i = 0; i < 5; i++) {
            double end = y + 0.07 + i * 0.088, x = 0.055 + 0.04 * i * i * 0.55;
            double[] line = {0.40, y + 0.05, 0.030, 0.27 + i * 0.012, y + 0.045 + i * 0.048, 0.026, x + 0.07, end + sway * 0.6, 0.021, x, end - 0.035 + sway, 0.010};
            p.fresh();
            p.part(tube(line), (i % 2 == 0 ? c.dark.lift(1) : c.main).grain(Grain.FEATHERS));
            p.mark(tube(0.40, y + 0.05, 0.5 / p.n, 0.27 + i * 0.012, y + 0.045 + i * 0.048, 0.5 / p.n, x + 0.07, end + sway * 0.6, 0.5 / p.n), c.light.tones(), 1);
            double[] at = along(line, 0.86);
            p.part(oval(at[0], at[1], 0.034, 0.028), c.light.grain(Grain.NONE));
            p.mark(oval(at[0], at[1], 0.021, 0.017), c.dark.tones());
            p.mark(oval(at[0], at[1], 0.011, 0.010), c.accent.tones(), 1);
        }
    }

    private void talon(double x, double y, Skin skin) {
        double w = p.least(0.011, 0.6);
        p.part(blob(x - 0.04, y - 0.02, x + 0.04, y - 0.02, x + 0.022, y + 0.085, x - 0.018, y + 0.085), c.main.lift(-1));
        p.part(tube(x, y + 0.08, w, x + 0.01, y + 0.17, w), skin);
        for (int i = 0; i < 3; i++) {
            p.part(tube(x + 0.01, y + 0.17, w, x - 0.025 + i * 0.035, y + 0.205, w * 0.8, x - 0.02 + i * 0.045, y + 0.235, w * 0.5), skin);
        }
    }

    private void phoenixHead(double x, double y, double r) {
        for (int i = 0; i < 5; i++) {
            double lean = k.pose(0, 0.012) * (i % 2 * 2 - 1);
            p.part(tube(x - r * 0.2, y - r * 0.5, r * 0.20, x - r * (0.7 + 0.32 * i), y - r * (1.75 - 0.24 * i) + lean, r * 0.18, x - r * (1.0 + 0.55 * i), y - r * (2.75 - 0.52 * i) + lean, r * 0.05), Skin.of(i % 2 == 0 ? Tones.SPARK : Tones.FLAME).round(0.02));
        }
        p.fresh();
        p.part(oval(x, y, r, r * 0.92), c.main);
        p.mark(oval(x + r * 0.35, y + r * 0.35, r * 0.6, r * 0.5), c.light.tones());
        Skin beak = Skin.of(0xF8D048).round(0.03);
        p.part(blob(x + r * 0.70, y - r * 0.35, x + r * 1.5, y - r * 0.25, x + r * 1.95, y + r * 0.25, x + r * 1.75, y + r * 0.75, x + r * 1.4, y + r * 0.32, x + r * 0.75, y + r * 0.42), beak);
        p.mark(tube(x + r * 0.8, y + r * 0.10, 0.45 / p.n, x + r * 1.5, y + r * 0.12, 0.45 / p.n), Tones.of(0x9A5A18));
        c.eye(x + r * 0.35, y - r * 0.12, Math.max(r * 0.24, 0.8 / p.n), 0x3A1408);
        if (k.has("crown")) {
            c.crown(x, y - r * 0.8, r * 0.8);
        }
    }

    /** Sparks around it, others at each picture. */
    private void embers(boolean up, double y) {
        for (int i = 0; i < 14; i++) {
            double t = Grain.chance(i, k.at().flicker(), 61), u = Grain.chance(i, k.at().flicker(), 67);
            p.square(0.08 + 0.80 * t, up ? 0.04 + 0.42 * u : y + 0.38 * u, i % 3 == 0 ? Tones.WHITE : i % 3 == 1 ? Tones.SPARK : Tones.FLAME);
        }
    }

    // ---------------------------------------------------------------- griffins

    static void griffin(Plate p, Look k) {
        new Fabled(p, k).griffin();
    }

    private void griffin() {
        double s = k.pose(0, 0.045);
        Beat beat = k.beat();
        Skin hide = c.main.grain(Grain.FUR), white = c.main.colour(Tones.WHITE);
        wings.feathered(0.55, 0.47, beat.far(), 0.36, c.dark.far(), c.dark);
        double[] tail = {0.20, 0.58, 0.026, 0.08, 0.62, 0.020, 0.05, 0.46 + s, 0.018, 0.11, 0.38 + s, 0.016};
        p.part(tube(tail), hide);
        p.part(oval(0.125, 0.355 + s, 0.040, 0.045), c.dark.grain(Grain.LOCKS));
        hindLeg(0.33, hide.far(), k.foot(Gait.FAR_HIND));
        eagleLeg(0.66, c.accent.far(), white.far(), k.foot(Gait.FAR_FORE));
        p.fresh();
        p.part(blob(0.15, 0.64, 0.19, 0.52, 0.36, 0.48, 0.54, 0.46, 0.68, 0.50, 0.70, 0.62, 0.60, 0.70, 0.40, 0.68, 0.23, 0.73), hide);
        p.mark(blob(0.28, 0.66, 0.46, 0.63, 0.60, 0.66, 0.50, 0.76, 0.28, 0.76), c.light.tones(), 0.8);
        hindLeg(0.23, hide, k.foot(Gait.NEAR_HIND));
        eagleLeg(0.58, c.accent, white, k.bite() > 0 ? new Moment.Step(0.14 * k.bite(), 0.17 * k.bite()) : k.foot(Gait.NEAR_FORE));
        p.fresh();
        p.part(blob(0.53, 0.60, 0.55, 0.46, 0.64, 0.34, 0.72, 0.25, 0.80, 0.33, 0.77, 0.50, 0.70, 0.66, 0.60, 0.69), white.fringe(Math.max(1, p.n / 24)));
        griffinHead(0.755, 0.255, 0.092, white);
        wings.feathered(0.47, 0.49, beat.near(), 0.41, c.dark, c.main);
    }

    private void hindLeg(double at, Skin skin, Moment.Step s) {
        double fx = s.x(), up = s.up(), x = at + fx * 0.25;
        p.fresh();
        p.part(blob(x - 0.075, 0.62, x, 0.54, x + 0.085, 0.62, x + 0.05, 0.75, x - 0.03, 0.77), skin);
        p.part(tube(x + fx * 0.15, 0.73 - up * 0.2, 0.042, at - 0.035 + fx * 0.85, 0.82 - up * 0.8, 0.030, at - 0.005 + fx, 0.925 - up, 0.028), skin.soft());
        p.part(oval(at + 0.018 + fx, 0.942 - up, 0.045, 0.024), skin);
        p.sole(s.leg());
    }

    private void eagleLeg(double x, Skin claw, Skin feathers, Moment.Step s) {
        double w = p.least(0.016, 0.7), knee = x + 0.005 + s.x() * 0.5 + s.up() * 0.5, high = 0.76 - s.up() * 0.4, foot = x + s.x(), low = 0.92 - s.up();
        p.part(tube(knee, high, w * 1.1, foot, low, w), claw);
        for (int i = 0; i < 3; i++) {
            p.part(tube(foot, low, w, foot + 0.025 + i * 0.028, low + 0.035, w * 0.7), claw);
        }
        p.sole(s.leg());
        p.part(tube(x + s.x() * 0.12, 0.62, 0.060, knee, high, 0.034), feathers.fringe(1));
    }

    private void griffinHead(double x, double y, double r, Skin white) {
        p.part(poly(x - r * 0.35, y - r * 0.55, x - r * 0.95, y - r * 1.55, x + r * 0.15, y - r * 0.8), white.far());
        p.fresh();
        p.part(oval(x, y, r, r * 0.92), white);
        p.part(blob(x + r * 0.55, y - r * 0.45, x + r * 1.25, y - r * 0.40, x + r * 1.70, y + r * 0.10, x + r * 1.55, y + r * 0.75, x + r * 1.20, y + r * 0.30, x + r * 0.55, y + r * 0.45), Skin.of(0xF0B830).round(0.03));
        p.mark(tube(x + r * 0.1, y - r * 0.42, 0.55 / p.n, x + r * 0.75, y - r * 0.22, 0.55 / p.n), Tones.of(0x5A4020), -0.5);
        c.eye(x + r * 0.35, y - r * 0.08, Math.max(r * 0.2, 0.8 / p.n), 0xF0B020);
        p.part(poly(x - r * 0.65, y - r * 0.45, x - r * 1.35, y - r * 1.35, x - r * 0.1, y - r * 0.75), white);
        if (k.has("crown")) {
            c.crown(x, y - r * 0.8, r * 0.8);
        }
    }
}
