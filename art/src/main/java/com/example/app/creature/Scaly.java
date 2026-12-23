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

/** Four-legged reptiles: lizards, salamanders, crocodiles, basilisks and turtles. */
final class Scaly {

    private final Plate p;
    private final Look k;
    private final Coat c;

    private Scaly(Plate p, Look k) {
        this.p = p;
        this.k = k;
        c = new Coat(p, k, k.has("scales") ? Grain.SCALES : Grain.WARTS);
    }

    // ---------------------------------------------------------------- lizards

    static void lizard(Plate p, Look k) {
        Scaly a = new Scaly(p, k);
        boolean jaws = k.has("snout_long");
        double fat = jaws ? 1.12 : 1, tip = k.pose(0, 0.02) + 0.035 * k.at().wave(0.10), swish = 0.015 * k.at().wave(0.30);
        a.leg(0.38, 0.80, a.c.main.far(), true, k.foot(Gait.FAR_HIND));
        a.leg(0.71, 0.80, a.c.main.far(), false, k.foot(Gait.FAR_FORE));
        double[] body = {0.025, 0.87 + tip, 0.010, 0.10, 0.895 + swish, 0.030, 0.22, 0.83, 0.062 * fat, 0.38, 0.755, 0.108 * fat, 0.56, 0.745, 0.108 * fat, 0.70, 0.735, 0.075 * fat};
        p.fresh();
        p.part(tube(body), a.c.main);
        p.mark(blob(0.16, 0.89, 0.36, 0.83, 0.56, 0.82, 0.74, 0.78, 0.74, 0.95, 0.20, 0.98), a.c.light.tones(), 1);
        a.bands(body);
        a.c.pattern(0.46, 0.735, 0.24, 0.12);
        if (jaws || k.has("spikes")) {
            a.c.thorns(ridge(body), 0.10, 0.98, k.has("spikes") ? 0.10 : 0.045, k.has("spikes") ? a.c.accent : a.c.dark);
        }
        if (k.has("fire")) {
            a.c.flames(0.45, 0.68, 0.12, 0.17);
        }
        a.leg(0.35, 0.80, a.c.main, true, k.foot(Gait.NEAR_HIND));
        a.leg(0.59, 0.79, a.c.main, false, k.foot(Gait.NEAR_FORE));
        if (jaws) {
            a.crocodileHead();
        } else {
            a.lizardHead();
        }
    }

    /** The upper edge of a tube. */
    private static double[] ridge(double[] tube) {
        double[] top = tube.clone();
        for (int i = 0; i < top.length; i += 3) {
            top[i + 1] -= top[i + 2] * 0.85;
        }
        return top;
    }

    /** Darker bands across the tail and the back. */
    private void bands(double[] body) {
        for (int i = 0; i < 7; i++) {
            double[] at = along(body, 0.12 + i * 0.12);
            double w = 0.35 / 7 * 0.35;
            p.mark(poly(at[0] - w, at[1] - at[2] * 1.2, at[0] + w, at[1] - at[2] * 1.2, at[0] + w * 0.2, at[1] + at[2] * 0.1), c.dark.tones(), 0.4);
        }
    }

    private void leg(double x, double hip, Skin skin, boolean hind, Moment.Step s) {
        double way = hind ? -1 : 1, one = 1.0 / p.n, fx = s.x(), up = s.up();
        p.part(tube(x + fx * 0.1, hip, 0.050, x + way * 0.045 + fx * 0.5, hip + 0.055 - up * 0.5, 0.032, x + way * 0.02 + fx, 0.93 - up, 0.022, x + 0.045 + fx, 0.95 - up, 0.018), skin.soft());
        p.sole(s.leg());
        for (int i = 0; i < 3 && k.any("scales", "claws"); i++) {
            p.square(x + 0.04 + i * 1.5 * one + fx, 0.962 - up, Tones.BONE);
        }
    }

    private void lizardHead() {
        double hx = 0.80, hy = 0.69;
        p.fresh();
        if (k.has("crest")) {
            for (int i = 0; i < 4; i++) {
                double x = 0.71 + i * 0.035;
                p.part(tube(x, 0.66, 0.016, x - 0.04 + i * 0.006, 0.53 - 0.02 * (i % 2), 0.007), c.accent);
            }
        }
        c.jaw(0.78, 0.765, 0.92, 0.77, 0.028, c.light.lift(-1));
        p.part(blob(0.68, 0.70, 0.76, 0.625, 0.85, 0.635, 0.95, 0.70, 0.95, 0.745, 0.85, 0.785, 0.72, 0.785), c.main);
        p.mark(blob(0.72, 0.755, 0.86, 0.745, 0.96, 0.74, 0.90, 0.82, 0.72, 0.82), c.light.tones(), 0.8);
        p.mark(tube(0.80, 0.742, 0.5 / p.n, 0.955, 0.728, 0.5 / p.n), Tones.of(Tones.times(k.dark(), 0.5)), -1);
        p.speck(0.935, 0.695, Tones.BLACK);
        c.eye(hx + 0.02, hy - 0.022, 0.024, Tones.mix(k.accent(), 0xF0C040, 0.3));
        if (k.has("venom") || p.n >= 40) {
            p.part(tube(0.95, 0.74, 0.5 / p.n, 0.99, 0.75 + k.pose(0, 0.015), 0.5 / p.n), Skin.of(0xD03848));
        }
        c.headgear(0.78, 0.67, 0.07);
    }

    private void crocodileHead() {
        double open = k.at().going() ? k.pose(0, 0.015) : 0.11 * k.bite();
        p.fresh();
        p.part(tube(0.72, 0.785, 0.050, 0.85, 0.805 + open * 0.6, 0.032, 0.965, 0.805 + open, 0.020), c.light.lift(-1));
        for (int i = 0; i < 6; i++) {
            double x = 0.775 + i * 0.035, drop = open * (0.25 + 0.15 * i);
            p.part(poly(x, 0.80 + drop, x + 0.012, 0.755 + drop, x + 0.024, 0.80 + drop), Skin.of(Tones.WHITE).round(0.01));
        }
        p.fresh();
        p.part(blob(0.66, 0.72, 0.72, 0.645, 0.79, 0.665, 0.90, 0.72, 0.975, 0.715, 0.985, 0.755, 0.88, 0.78, 0.72, 0.785), c.main);
        for (int i = 0; i < 5; i++) {
            double x = 0.80 + i * 0.037;
            p.part(poly(x, 0.765, x + 0.010, 0.80, x + 0.020, 0.765), Skin.of(Tones.WHITE).round(0.01));
        }
        p.speck(0.965, 0.72, Tones.BLACK);
        p.part(oval(0.745, 0.65, 0.036, 0.032), c.main);
        c.eye(0.755, 0.648, 0.018, 0xE8C030);
    }

    // ---------------------------------------------------------------- turtles

    static void turtle(Plate p, Look k) {
        Scaly a = new Scaly(p, k);
        double s = k.pose(0, 0.04);
        p.part(poly(0.16, 0.84, 0.03, 0.88 + s, 0.16, 0.90), a.c.main);
        a.stump(0.30, a.c.main.far(), k.foot(Gait.FAR_HIND));
        a.stump(0.62, a.c.main.far(), k.foot(Gait.FAR_FORE));
        a.turtleHead(k.pose(0, 0.02));
        p.fresh();
        p.part(blob(0.10, 0.80, 0.14, 0.62, 0.28, 0.46, 0.44, 0.41, 0.58, 0.48, 0.68, 0.64, 0.71, 0.79, 0.42, 0.84), a.c.dark.lift(1).grain(Grain.NONE).round(0.2));
        a.plates();
        p.part(tube(0.10, 0.81, 0.028, 0.40, 0.85, 0.032, 0.71, 0.80, 0.028), a.c.accent.round(0.03));
        a.c.thorns(new double[]{0.16, 0.62, 0.02, 0.28, 0.48, 0.02, 0.44, 0.42, 0.02, 0.60, 0.50, 0.02}, 0.05, 0.95, 0.055, a.c.accent);
        a.stump(0.20, a.c.main, k.foot(Gait.NEAR_HIND));
        a.stump(0.56, a.c.main, k.foot(Gait.NEAR_FORE));
    }

    /** The shell's plates: each one lighter in its middle, dark where they meet. */
    private void plates() {
        double[][] at = {{0.20, 0.72}, {0.36, 0.74}, {0.52, 0.74}, {0.64, 0.72}, {0.28, 0.58}, {0.44, 0.57}, {0.58, 0.59}};
        for (double[] a : at) {
            p.mark(blob(a[0] - 0.068, a[1], a[0] - 0.035, a[1] - 0.062, a[0] + 0.035, a[1] - 0.062, a[0] + 0.068, a[1], a[0] + 0.035, a[1] + 0.062, a[0] - 0.035, a[1] + 0.062), c.main.tones());
            p.mark(oval(a[0], a[1] - 0.008, 0.036, 0.032), c.light.tones(), 0);
        }
    }

    private void stump(double x, Skin skin, Moment.Step s) {
        p.part(tube(x + s.x() * 0.3, 0.83, 0.055, x + 0.01 + s.x(), 0.92 - s.up(), 0.045), skin);
        p.sole(s.leg());
        for (int i = 0; i < 3; i++) {
            p.square(x + i * 0.028 + s.x(), 0.957 - s.up(), Tones.BONE);
        }
    }

    private void turtleHead(double out) {
        p.part(tube(0.64, 0.76, 0.07, 0.76 + out, 0.70, 0.058), c.main);
        c.jaw(0.82 + out, 0.745, 0.925 + out, 0.755, 0.026, c.light.lift(-1));
        p.fresh();
        p.part(blob(0.72 + out, 0.66, 0.79 + out, 0.575, 0.89 + out, 0.60, 0.965 + out, 0.70, 0.95 + out, 0.765, 0.80 + out, 0.78, 0.73 + out, 0.74), c.main);
        p.mark(blob(0.76 + out, 0.74, 0.96 + out, 0.72, 0.95 + out, 0.82, 0.76 + out, 0.82), c.light.tones(), 0.6);
        p.part(poly(0.92 + out, 0.655, 0.985 + out, 0.72, 0.955 + out, 0.775, 0.92 + out, 0.725), Skin.of(Tones.mix(k.accent(), Tones.BONE, 0.5)));
        p.mark(tube(0.82 + out, 0.722, 0.5 / p.n, 0.93 + out, 0.722, 0.5 / p.n), c.dark.tones(), -2);
        c.eye(0.855 + out, 0.655, 0.020, 0xE8B030);
    }
}
