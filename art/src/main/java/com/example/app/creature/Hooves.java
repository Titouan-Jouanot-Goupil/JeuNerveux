package com.example.app.creature;

import com.example.app.paint.Grain;
import com.example.app.paint.Plate;
import com.example.app.paint.Skin;
import com.example.app.paint.Tones;

import static com.example.app.paint.Shapes.blob;
import static com.example.app.paint.Shapes.oval;
import static com.example.app.paint.Shapes.poly;
import static com.example.app.paint.Shapes.tube;

/** Beasts that walk on hooves: deer, camels, sheep and goats, bison and yaks, boars. */
final class Hooves {

    private final Plate p;
    private final Look k;
    private final Coat c;

    private Hooves(Plate p, Look k, Grain grain) {
        this.p = p;
        this.k = k;
        c = new Coat(p, k, grain);
    }

    // ---------------------------------------------------------------- legs and tail

    /** The far legs, then what the body is, then the near legs. */
    private void legs(boolean far, double hind, double front, double hip, double w) {
        Skin skin = far ? c.main.far() : c.main;
        hindLeg(hind + (far ? 0.07 : 0), hip, w, skin, k.foot(far ? Gait.FAR_HIND : Gait.NEAR_HIND));
        frontLeg(front + (far ? 0.06 : 0), hip, w, skin, k.foot(far ? Gait.FAR_FORE : Gait.NEAR_FORE));
    }

    private void frontLeg(double x, double hip, double w, Skin skin, Moment.Step s) {
        double fx = s.x(), up = s.up();
        p.part(tube(x - 0.005 + fx * 0.12, hip, w * 2.1, x + fx * 0.5 + up * 0.6, (hip + 0.93) / 2 - up * 0.35, w * 1.25, x + 0.004 + fx, 0.90 - up, w * 0.95), skin.soft());
        hoof(x + 0.006 + fx, up, w);
        p.sole(s.leg());
    }

    private void hindLeg(double x, double hip, double w, Skin skin, Moment.Step s) {
        double knee = hip + (0.93 - hip) * 0.45, fx = s.x(), up = s.up();
        p.part(tube(x + 0.01 + fx * 0.10, hip - 0.02, w * 3.0, x + 0.03 + fx * 0.40 + up * 0.5, knee - up * 0.2, w * 1.6, x - 0.025 + fx * 0.80, knee + 0.10 - up * 0.8, w * 1.1, x + fx, 0.90 - up, w * 0.95), skin.soft());
        hoof(x + 0.004 + fx, up, w);
        p.sole(s.leg());
    }

    private void hoof(double x, double lift, double w) {
        double r = p.least(w * 1.2, 1);
        p.part(poly(x - r, 0.90 - lift, x + r * 0.9, 0.90 - lift, x + r * 1.35, 0.965 - lift, x - r * 1.1, 0.965 - lift), Skin.of(Tones.mix(k.dark(), 0x2A2020, 0.6)).round(0.02));
    }

    private void tail(double x, double y) {
        double s = k.pose(0, 0.03);
        p.fresh();
        if (k.has("tail_puff")) {
            p.part(oval(x, y, 0.045, 0.055), Skin.of(Tones.WHITE).grain(Grain.FUR));
        } else {
            p.part(tube(x + 0.03, y, p.least(0.014, 0.7), x - 0.02, y + 0.06, p.least(0.012, 0.6), x - 0.03 - s, y + 0.19, p.least(0.010, 0.6)), c.main);
            p.part(oval(x - 0.03 - s, y + 0.21, 0.022, 0.04), c.dark);
        }
    }

    private void nostril(double x, double y) {
        p.speck(x, y, Tones.BLACK);
    }

    private void leaf(double x, double y, double hr, boolean far) {
        p.fresh();
        p.part(tube(x, y, hr * 0.2, x - hr * 0.55, y - hr * 0.28, hr * 0.30, x - hr * 1.05, y - hr * 0.35, hr * 0.12), far ? c.main.far() : c.main);
        if (!far) {
            p.mark(tube(x - hr * 0.25, y - hr * 0.1, hr * 0.12, x - hr * 0.8, y - hr * 0.28, hr * 0.12), c.dark.tones());
        }
    }

    // ---------------------------------------------------------------- deer

    static void deer(Plate p, Look k) {
        Hooves h = new Hooves(p, k, Grain.FUR);
        h.legs(true, 0.23, 0.58, 0.58, 0.022);
        h.tail(0.15, 0.49);
        p.fresh();
        p.part(blob(0.15, 0.53, 0.20, 0.445, 0.40, 0.455, 0.58, 0.44, 0.68, 0.50, 0.67, 0.61, 0.56, 0.66, 0.40, 0.63, 0.24, 0.63, 0.16, 0.60), h.c.main);
        p.mark(blob(0.24, 0.60, 0.42, 0.59, 0.58, 0.62, 0.60, 0.72, 0.24, 0.70), h.c.light.tones(), 1);
        p.mark(oval(0.15, 0.57, 0.045, 0.07), h.c.light.tones(), 0.6);
        if (k.has("spots")) {
            for (int i = 0; i < 8; i++) {
                p.mark(oval(0.22 + 0.055 * i, 0.49 + 0.035 * (i % 3), p.least(0.013, 0.6), p.least(0.011, 0.6)), h.c.light.tones(), 0.5);
            }
        }
        h.legs(false, 0.23, 0.58, 0.58, 0.022);
        h.deerHead();
    }

    private void deerHead() {
        double hx = 0.79, hy = 0.265, hr = 0.070;
        p.part(tube(0.60, 0.55, 0.105, 0.68, 0.42, 0.072, hx - 0.025, hy + 0.02, 0.046), c.main.soft());
        p.mark(tube(0.72, 0.50, 0.03, 0.77, 0.36, 0.022, 0.80, 0.28, 0.02), c.light.tones(), 0.5);
        c.spine(0.35, 0.47, 0.02, 0.55, 0.46, 0.02, 0.62, 0.42, 0.02, hx - 0.07, hy + 0.05, 0.02);
        leaf(hx - hr * 0.2, hy - hr * 0.5, hr * 1.1, true);
        c.headgear(hx, hy, hr);
        p.fresh();
        p.part(tube(hx, hy, hr, hx + hr * 0.9, hy + hr * 0.45, hr * 0.62, hx + hr * 1.75, hy + hr * 0.95, hr * 0.42), c.main);
        p.mark(oval(hx + hr * 1.6, hy + hr * 1.3, hr * 0.75, hr * 0.45), c.light.tones(), 0.6);
        p.flat(oval(hx + hr * 2.0, hy + hr * 0.8, p.least(hr * 0.2, 0.7), p.least(hr * 0.2, 0.6)), Tones.BLACK);
        leaf(hx - hr * 0.35, hy - hr * 0.35, hr * 1.2, false);
        c.eye(hx + hr * 0.4, hy - hr * 0.05, 0.016, 0x4A2A14);
        if (k.has("glow")) {
            p.shine(k.accent());
        }
    }

    // ---------------------------------------------------------------- camels

    static void camel(Plate p, Look k) {
        Hooves h = new Hooves(p, k, Grain.FUR);
        h.legs(true, 0.22, 0.55, 0.63, 0.028);
        h.tail(0.12, 0.52);
        p.part(blob(0.26, 0.50, 0.33, 0.30, 0.41, 0.26, 0.49, 0.31, 0.57, 0.50), h.c.main.fringe(0));
        p.part(blob(0.30, 0.36, 0.36, 0.27, 0.41, 0.24, 0.47, 0.28, 0.51, 0.37, 0.41, 0.33), h.c.dark.grain(Grain.LOCKS).soft());
        p.fresh();
        p.part(blob(0.12, 0.56, 0.20, 0.47, 0.42, 0.45, 0.60, 0.49, 0.67, 0.57, 0.62, 0.69, 0.42, 0.72, 0.22, 0.67), h.c.main);
        p.mark(blob(0.24, 0.65, 0.42, 0.66, 0.60, 0.65, 0.58, 0.78, 0.26, 0.78), h.c.light.tones(), 1);
        h.legs(false, 0.22, 0.55, 0.63, 0.028);
        p.part(tube(0.60, 0.57, 0.085, 0.72, 0.58, 0.058, 0.79, 0.44, 0.045, 0.80, 0.29, 0.042), h.c.main.soft());
        p.part(blob(0.64, 0.63, 0.75, 0.60, 0.80, 0.48, 0.79, 0.62, 0.70, 0.70), h.c.dark.grain(Grain.LOCKS).soft().fringe(1));
        h.leaf(0.79, 0.225, 0.05, true);
        p.fresh();
        p.part(tube(0.80, 0.255, 0.058, 0.87, 0.275, 0.044, 0.935, 0.315, 0.038), h.c.main);
        p.mark(oval(0.93, 0.36, 0.05, 0.035), h.c.light.tones(), 0.6);
        p.mark(tube(0.88, 0.325, 0.5 / p.n, 0.965, 0.33, 0.5 / p.n), h.c.dark.tones(), -1.5);
        h.nostril(0.955, 0.295);
        h.leaf(0.775, 0.215, 0.055, false);
        h.c.eye(0.835, 0.235, 0.016, 0x4A2A14);
    }

    // ---------------------------------------------------------------- sheep and goats

    static void sheep(Plate p, Look k) {
        boolean goat = k.has("beard");
        Hooves h = new Hooves(p, k, goat ? Grain.FUR : k.has("stone") ? Grain.STONE : Grain.WOOL);
        h.legs(true, 0.24, 0.55, 0.66, 0.030);
        p.fresh();
        if (goat) {
            p.part(blob(0.13, 0.57, 0.18, 0.46, 0.42, 0.47, 0.60, 0.44, 0.70, 0.52, 0.67, 0.66, 0.56, 0.74, 0.40, 0.72, 0.22, 0.71, 0.14, 0.66), h.c.main.fringe(2));
        } else {
            h.wool();
        }
        h.c.pattern(0.42, 0.57, 0.28, 0.15);
        h.tailStub(goat);
        h.legs(false, 0.24, 0.55, 0.66, 0.030);
        h.c.spine(0.2, 0.47, 0.02, 0.42, 0.44, 0.02, 0.62, 0.43, 0.02);
        h.sheepHead(goat);
    }

    private void tailStub(boolean up) {
        p.part(up ? tube(0.16, 0.50, 0.03, 0.11, 0.43, 0.025) : oval(0.13, 0.57, 0.045, 0.06), c.main);
    }

    /** Puffs of wool around the body, then the body. */
    private void wool() {
        for (int i = 0; i < 12; i++) {
            double a = 2 * Math.PI * i / 12;
            p.part(oval(0.41 + 0.255 * Math.cos(a), 0.56 + 0.145 * Math.sin(a), 0.075, 0.07), c.main.soft());
        }
        p.part(oval(0.41, 0.56, 0.27, 0.165), c.main.soft());
    }

    private void sheepHead(boolean goat) {
        double hx = 0.76, hy = 0.40, hr = 0.085;
        Skin face = goat ? c.main : c.dark.lift(1).grain(Grain.FUR);
        p.part(tube(0.60, 0.54, 0.12, hx - 0.03, hy + 0.04, 0.075), c.main.soft());
        leaf(hx - hr * 0.2, hy, hr * 0.9, true);
        if (goat && k.has("horns")) {
            goatHorn(hx + 0.01, hy - hr * 0.6, hr, c.main.far().shift());
        }
        p.fresh();
        p.part(tube(hx, hy, hr, hx + hr * 0.8, hy + hr * 0.6, hr * 0.7, hx + hr * 1.45, hy + hr * 1.25, hr * 0.45), face);
        p.flat(oval(hx + hr * 1.75, hy + hr * 1.2, p.least(hr * 0.14, 0.6), p.least(hr * 0.14, 0.5)), Tones.BLACK);
        p.mark(tube(hx + hr * 1.0, hy + hr * 1.5, 0.5 / p.n, hx + hr * 1.8, hy + hr * 1.6, 0.5 / p.n), c.dark.tones(), -2);
        if (goat) {
            p.part(poly(hx + hr * 0.95, hy + hr * 1.5, hx + hr * 1.5, hy + hr * 1.6, hx + hr * 1.1, hy + hr * 2.6), c.light.grain(Grain.LOCKS));
        } else {
            p.part(oval(hx - hr * 0.35, hy - hr * 0.55, hr * 0.75, hr * 0.5), c.main.grain(k.has("stone") ? Grain.STONE : Grain.WOOL));
        }
        c.eye(hx + hr * 0.5, hy + hr * 0.12, 0.02, 0xE0B040);
        leaf(hx - hr * 0.2, hy + hr * 0.25, hr * 0.9, false);
        if (goat && k.has("horns")) {
            goatHorn(hx - 0.02, hy - hr * 0.6, hr, 0);
        } else if (k.has("horns")) {
            c.ramHorn(hx - hr * 0.05, hy - hr * 0.1, hr * 1.35);
        }
        if (k.has("crown")) {
            c.crown(hx, hy - hr * 0.9, hr * 0.8);
        }
    }

    /** A goat's horn: long, swept back. */
    private void goatHorn(double x, double y, double hr, int shift) {
        double[] line = {x, y + hr * 0.2, hr * 0.24, x - hr * 0.35, y - hr * 1.1, hr * 0.19, x - hr * 1.3, y - hr * 1.75, hr * 0.10};
        p.fresh();
        p.part(tube(line), Skin.of(Tones.mix(k.dark(), Tones.BONE, 0.35)).lift(shift).round(0.03));
        c.rings(line, 6, Tones.of(Tones.times(k.dark(), 0.8)));
    }

    // ---------------------------------------------------------------- bison, yaks

    static void ox(Plate p, Look k) {
        Hooves h = new Hooves(p, k, Grain.FUR);
        boolean shaggy = k.has("fur");
        h.legs(true, 0.20, 0.56, 0.68, 0.036);
        h.tail(0.10, 0.52);
        p.fresh();
        p.part(blob(0.09, 0.58, 0.15, 0.47, 0.32, 0.42, 0.48, 0.30, 0.62, 0.30, 0.73, 0.44, 0.71, 0.66, 0.60, 0.78, 0.40, 0.74, 0.20, 0.73, 0.11, 0.68),
                shaggy ? h.c.main.grain(Grain.LOCKS).fringe(5) : h.c.main);
        h.legs(false, 0.20, 0.56, 0.70, 0.036);
        p.part(blob(0.42, 0.40, 0.52, 0.28, 0.64, 0.29, 0.76, 0.44, 0.74, 0.70, 0.62, 0.80, 0.50, 0.72, 0.45, 0.56), h.c.dark.lift(1).grain(Grain.LOCKS).soft().fringe(3));
        h.c.spine(0.2, 0.47, 0.02, 0.45, 0.35, 0.02, 0.60, 0.31, 0.02, 0.72, 0.42, 0.02);
        h.oxHead();
    }

    private void oxHead() {
        double hx = 0.79, hy = 0.54, hr = 0.115;
        bullHorn(hx + hr * 0.25, hy - hr * 0.55, hr, -1);
        leaf(hx - hr * 0.45, hy - hr * 0.15, hr * 0.8, false);
        p.fresh();
        p.part(blob(hx - hr * 0.9, hy - hr * 0.2, hx - hr * 0.3, hy - hr * 0.95, hx + hr * 0.6, hy - hr * 0.75, hx + hr * 1.15, hy + hr * 0.3, hx + hr * 1.2, hy + hr * 1.05,
                hx + hr * 0.6, hy + hr * 1.35, hx - hr * 0.4, hy + hr * 0.9), c.main);
        p.part(oval(hx + hr * 0.95, hy + hr * 0.95, hr * 0.48, hr * 0.42), Skin.of(Tones.mix(k.dark(), 0x8A7070, 0.4)).soft());
        p.part(oval(hx - hr * 0.1, hy - hr * 0.65, hr * 0.7, hr * 0.42), c.dark.grain(Grain.LOCKS).fringe(2));
        nostril(hx + hr * 1.15, hy + hr * 0.85);
        p.part(poly(hx - hr * 0.2, hy + hr * 0.95, hx + hr * 0.7, hy + hr * 1.25, hx + hr * 0.15, hy + hr * 2.1), c.dark.grain(Grain.LOCKS));
        c.eye(hx + hr * 0.45, hy + hr * 0.05, 0.018, 0x8A4A1C);
        bullHorn(hx - hr * 0.35, hy - hr * 0.55, hr, 0);
        if (k.has("crown")) {
            c.crown(hx, hy - hr * 0.9, hr * 0.7);
        }
    }

    private void bullHorn(double x, double y, double hr, int shift) {
        p.part(tube(x, y, hr * 0.22, x - hr * 0.55, y - hr * 0.15, hr * 0.20, x - hr * 0.75, y - hr * 0.75, hr * 0.15, x - hr * 0.4, y - hr * 1.2, hr * 0.07),
                Skin.of(Tones.BONE).lift(shift).round(0.03));
    }

    // ---------------------------------------------------------------- boars

    static void boar(Plate p, Look k) {
        Hooves h = new Hooves(p, k, Grain.FUR);
        h.legs(true, 0.24, 0.52, 0.74, 0.030);
        h.tail(0.12, 0.56);
        p.fresh();
        p.part(blob(0.11, 0.63, 0.17, 0.51, 0.36, 0.44, 0.56, 0.41, 0.70, 0.50, 0.70, 0.70, 0.56, 0.83, 0.34, 0.83, 0.17, 0.78), h.c.main.fringe(1));
        p.mark(blob(0.2, 0.76, 0.40, 0.77, 0.62, 0.74, 0.55, 0.9, 0.24, 0.9), h.c.light.tones(), 0.6);
        h.c.pattern(0.40, 0.62, 0.28, 0.18);
        h.legs(false, 0.24, 0.52, 0.76, 0.030);
        h.c.locks(new double[]{0.18, 0.52, 0.02, 0.40, 0.44, 0.02, 0.58, 0.42, 0.02, 0.70, 0.50, 0.02}, 0, 1, 0.07, h.c.dark);
        h.boarHead();
    }

    private void boarHead() {
        double hx = 0.74, hy = 0.60;
        p.fresh();
        p.part(blob(0.60, 0.52, 0.72, 0.47, 0.83, 0.57, 0.93, 0.66, 0.945, 0.735, 0.87, 0.765, 0.74, 0.775, 0.62, 0.72), c.main);
        p.mark(blob(0.70, 0.71, 0.82, 0.70, 0.93, 0.74, 0.85, 0.82, 0.70, 0.82), c.light.tones());
        p.part(oval(0.945, 0.70, 0.026, 0.045), Skin.of(0xC08878));
        nostril(0.945, 0.695);
        p.part(tube(0.875, 0.755, 0.016, 0.905, 0.715, 0.014, 0.895, 0.655, 0.008), Skin.of(Tones.BONE));
        c.eye(hx + 0.06, hy - 0.035, 0.017, 0x6A2A14);
        p.part(poly(hx - 0.09, hy - 0.05, hx - 0.09, hy - 0.19, hx + 0.015, hy - 0.09), c.main);
        p.mark(poly(hx - 0.075, hy - 0.07, hx - 0.075, hy - 0.15, hx - 0.015, hy - 0.09), Tones.of(0x9A6A60));
    }
}
