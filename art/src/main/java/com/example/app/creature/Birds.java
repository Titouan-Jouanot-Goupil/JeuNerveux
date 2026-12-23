package com.example.app.creature;

import com.example.app.paint.Grain;
import com.example.app.paint.Plate;
import com.example.app.paint.Skin;
import com.example.app.paint.Tones;

import static com.example.app.paint.Shapes.blob;
import static com.example.app.paint.Shapes.oval;
import static com.example.app.paint.Shapes.poly;
import static com.example.app.paint.Shapes.tube;

/** Birds in flight, their wings up then down: songbirds, birds of prey, herons, vultures, owls, harpies; penguins and bats. */
final class Birds {

    /** Where the fingers of a bat's left wing end, raised and lowered. */
    private static final double[][] BAT_UP = {{-1.0, -0.62}, {-0.92, -0.05}, {-0.62, 0.22}, {-0.28, 0.32}}, BAT_DOWN = {{-0.98, 0.30}, {-0.78, 0.62}, {-0.45, 0.66}, {-0.20, 0.50}};

    private final Plate p;
    private final Look k;
    private final Coat c;
    private final Wings wings;
    /** The wings push the body up on their way down: it is lowest when they are raised. */
    private final double bob;

    private Birds(Plate p, Look k) {
        this.p = p;
        this.k = k;
        c = new Coat(p, k, Grain.FEATHERS);
        wings = new Wings(p);
        bob = k.pose(0.01, -0.01);
    }

    static void draw(Plate p, Look k) {
        Birds b = new Birds(p, k);
        if (k.has("griffin")) {
            Fabled.griffin(p, k);
        } else if (k.has("penguin")) {
            b.penguin();
        } else if (k.has("bat")) {
            b.bat();
        } else {
            b.flier();
        }
    }

    private void flier() {
        boolean owl = k.has("big_eyes");
        Beat beat = k.beat();
        double size = k.has("small") ? 0.42 : 0.50, y = 0.58 + bob;
        wings.feathered(0.55, y - 0.09, beat.far(), size * 0.95, c.dark.far(), c.dark);
        tail(y);
        feet(y);
        p.fresh();
        p.part(blob(0.20, y + 0.01, 0.32, y - 0.10, 0.50, y - 0.13, 0.64, y - 0.10, 0.68, y + 0.01, 0.58, y + 0.12, 0.42, y + 0.13, 0.28, y + 0.08), c.main);
        p.mark(blob(0.30, y + 0.06, 0.50, y + 0.02, 0.66, y - 0.05, 0.70, y + 0.05, 0.56, y + 0.2, 0.32, y + 0.2), c.light.tones(), 0.8);
        if (k.any("spots", "hooked_beak", "big_eyes")) {
            for (int i = 0; i < 9; i++) {
                p.mark(oval(0.38 + 0.03 * i, y + 0.045 + 0.028 * (i % 3), p.least(0.011, 0.6), p.least(0.009, 0.5)), c.main.tones(), -0.8);
            }
        }
        if (owl) {
            owlHead(0.70, y - 0.17);
        } else if (k.has("harpy")) {
            harpyHead(0.70, y - 0.20);
        } else {
            head(y);
        }
        wings.feathered(0.50, y - 0.06, beat.near(), size, c.dark, c.main);
        if (k.has("fire")) {
            c.flames(0.13, y + 0.03, 0.10, 0.13);
        }
        if (k.has("glow")) {
            p.shine(k.accent());
        }
    }

    private void tail(double y) {
        double s = k.pose(0, 0.02);
        for (int i = 0; i < 4; i++) {
            p.part(tube(0.27, y, 0.030, 0.15, y - 0.01 + i * 0.022 + s, 0.028, 0.045 + i * 0.012, y - 0.055 + i * 0.045 + s, 0.017), i % 2 == 0 ? c.dark : c.main);
        }
    }

    private void feet(double y) {
        double thin = p.least(0.012, 0.6), reach = 0.12 * k.bite();
        if (k.has("long_legs")) {
            for (int i = 0; i < 2; i++) {
                double x = 0.42 + i * 0.09, s = k.pose(0.01, -0.01) * (i * 2 - 1);
                p.part(tube(x, y + 0.08, 0.024, x + 0.012, y + 0.20, thin, x + s, 0.95, thin), i == 0 ? c.accent.far() : c.accent);
                p.part(tube(x + s, 0.955, thin, x + s + 0.06, 0.96, thin), i == 0 ? c.accent.far() : c.accent);
            }
            return;
        }
        for (int i = 0; i < 2; i++) {
            // It strikes claws first
            double x = 0.42 + i * 0.09, foot = x + reach;
            p.part(tube(x, y + 0.09, 0.03, foot - 0.01, y + 0.17, 0.02), c.main.lift(i - 1));
            for (int t = 0; t < 3; t++) {
                p.part(tube(foot - 0.01, y + 0.18, thin, foot - 0.03 + t * 0.028 + reach * 0.6, y + 0.235, thin * 0.8), c.accent.lift(i - 1).round(0.02));
            }
        }
    }

    private void head(double y) {
        boolean heron = k.has("long_beak"), bald = k.has("bald");
        double hx = heron ? 0.76 : 0.735, hy = heron ? y - 0.27 : y - 0.16, hr = heron ? 0.062 : k.has("small") ? 0.105 : 0.092;
        Skin skin = k.has("white_head") ? c.main.colour(Tones.WHITE) : bald ? Skin.of(0xE09C98).grain(Grain.HIDE) : c.main;
        if (heron) {
            p.part(tube(0.60, y - 0.05, 0.075, 0.70, y - 0.06, 0.045, 0.69, y - 0.18, 0.034, hx - 0.01, hy, 0.036), c.main.soft());
            p.mark(tube(0.66, y - 0.02, 0.02, 0.74, y - 0.07, 0.016, 0.715, y - 0.18, 0.012), c.light.tones(), 1);
        } else {
            p.part(tube(0.60, y - 0.05, 0.095, hx - 0.02, hy + 0.03, hr * (bald ? 0.65 : 0.85)), skin.soft());
        }
        if (bald) {
            p.part(blob(0.56, y - 0.13, 0.66, y - 0.15, 0.735, y - 0.07, 0.70, y + 0.01, 0.60, y - 0.02), c.light.grain(Grain.LOCKS).fringe(1));
        }
        if (k.has("crest")) {
            crest(hx, hy, hr);
        }
        p.fresh();
        p.part(oval(hx, hy, hr, hr * 0.92), skin);
        if (k.has("small")) {
            p.mark(oval(hx + hr * 0.25, hy + hr * 0.5, hr * 0.8, hr * 0.5), c.light.tones(), 0.5);
            p.mark(tube(hx - hr * 0.6, hy - hr * 0.1, hr * 0.16, hx + hr * 0.9, hy - hr * 0.1, hr * 0.1), c.dark.tones(), 0.4);
        }
        beak(hx + hr * 0.8, hy + hr * 0.12, hr);
        c.eye(hx + hr * 0.35, hy - hr * 0.12, Math.min(0.02, hr * 0.24), k.any("hooked_beak", "bald") ? 0xF0B828 : 0x2A1810);
        if (k.has("hooked_beak")) {
            p.mark(tube(hx + hr * 0.1, hy - hr * 0.5, 0.5 / p.n, hx + hr * 0.8, hy - hr * 0.2, 0.5 / p.n), Tones.of(Tones.times(k.dark(), 0.7)), -1);
        }
        if (k.has("crown")) {
            c.crown(hx, hy - hr * 0.8, hr * 0.8);
        }
    }

    private void crest(double hx, double hy, double hr) {
        for (int i = 0; i < 3; i++) {
            p.part(tube(hx - hr * 0.1, hy - hr * 0.5, hr * 0.22, hx - hr * (0.75 + 0.2 * i), hy - hr * (1.3 - 0.3 * i), hr * 0.17, hx - hr * (1.4 + 0.15 * i), hy - hr * (1.75 - 0.65 * i), p.least(hr * 0.06, 0.5)),
                    k.has("fire") ? Skin.of(i == 1 ? Tones.SPARK : Tones.FLAME) : c.accent);
        }
    }

    private void beak(double x, double y, double hr) {
        Skin horn = (k.has("bald") ? Skin.of(0xD8C8A8) : c.accent).round(0.03);
        p.fresh();
        if (k.has("long_beak")) {
            p.part(poly(x - 0.01, y - hr * 0.45, x + hr * 3.2, y + hr * 0.1, x - 0.01, y + hr * 0.45), horn);
            if (p.n >= 40) {
                p.mark(tube(x, y + hr * 0.05, 0.4 / p.n, x + hr * 3, y + hr * 0.1, 0.4 / p.n), c.dark.tones(), -1);
            }
        } else if (k.any("hooked_beak", "bald")) {
            p.part(blob(x - hr * 0.1, y - hr * 0.45, x + hr * 0.65, y - hr * 0.38, x + hr * 1.12, y + hr * 0.05, x + hr * 0.98, y + hr * 0.68, x + hr * 0.7, y + hr * 0.25, x - hr * 0.05, y + hr * 0.42), horn);
            p.mark(poly(x + hr * 0.75, y + hr * 0.05, x + hr * 1.3, y, x + hr * 1.0, y + hr * 0.8), Tones.of(Tones.times(k.dark(), 0.8)));
        } else {
            p.part(poly(x - 0.01, y - hr * 0.35, x + hr * 0.95, y + hr * 0.05, x - 0.01, y + hr * 0.4), horn);
            p.mark(tube(x, y + hr * 0.05, 0.4 / p.n, x + hr * 0.8, y + hr * 0.06, 0.4 / p.n), c.dark.tones(), -1);
        }
    }

    /** An owl looks at you: a face like a dish, two great eyes. */
    private void owlHead(double hx, double hy) {
        double hr = 0.165;
        p.part(tube(0.58, hy + 0.13, 0.11, hx - 0.02, hy + 0.05, 0.13), c.main.soft());
        if (k.has("crest")) {
            p.part(poly(hx - hr * 0.95, hy - hr * 0.3, hx - hr * 1.0, hy - hr * 1.45, hx - hr * 0.25, hy - hr * 0.75), c.dark);
            p.part(poly(hx + hr * 0.95, hy - hr * 0.3, hx + hr * 1.0, hy - hr * 1.45, hx + hr * 0.25, hy - hr * 0.75), c.dark);
        }
        p.fresh();
        p.part(oval(hx, hy, hr, hr * 0.92), c.main);
        p.mark(oval(hx - hr * 0.40, hy + hr * 0.08, hr * 0.48, hr * 0.62), c.light.tones());
        p.mark(oval(hx + hr * 0.40, hy + hr * 0.08, hr * 0.48, hr * 0.62), c.light.tones());
        p.mark(poly(hx - hr * 0.35, hy - hr * 0.85, hx + hr * 0.35, hy - hr * 0.85, hx, hy + hr * 0.1), c.dark.tones(), 0.5);
        c.eye(hx - hr * 0.40, hy, Math.max(0.045, 1.5 / p.n), k.accent());
        c.eye(hx + hr * 0.42, hy, Math.max(0.045, 1.5 / p.n), k.accent());
        p.part(poly(hx - hr * 0.16, hy + hr * 0.10, hx + hr * 0.18, hy + hr * 0.10, hx + hr * 0.02, hy + hr * 0.55), Skin.of(0xE0A040).round(0.02));
    }

    /** A harpy: a woman's stern face and wild hair on the body of a bird. */
    private void harpyHead(double hx, double hy) {
        double hr = 0.095, s = k.pose(0, 0.015);
        Skin hair = c.dark.grain(Grain.LOCKS), face = Skin.of(0xD8A888);
        p.part(blob(hx - 0.13, hy + 0.02, hx - 0.07, hy - 0.12, hx + 0.05, hy - 0.12, hx + 0.02, hy + 0.06, hx - 0.05, hy + 0.17, hx - 0.15 - s, hy + 0.20), hair);
        p.part(tube(0.60, hy + 0.17, 0.10, hx - 0.01, hy + 0.09, 0.05), c.main.soft());
        p.part(blob(0.55, hy + 0.11, 0.66, hy + 0.09, 0.75, hy + 0.13, 0.73, hy + 0.21, 0.60, hy + 0.21), c.light.fringe(2));
        p.fresh();
        p.part(oval(hx + 0.01, hy, hr * 0.92, hr), face);
        p.part(poly(hx + hr * 0.85, hy - hr * 0.1, hx + hr * 1.35, hy + hr * 0.3, hx + hr * 0.8, hy + hr * 0.35), face.soft());
        p.part(blob(hx - hr * 1.05, hy + hr * 0.3, hx - hr * 0.7, hy - hr * 1.05, hx + hr * 0.5, hy - hr * 1.15, hx + hr * 0.95, hy - hr * 0.55, hx + hr * 0.2, hy - hr * 0.55, hx - hr * 0.3, hy + hr * 0.1), hair);
        p.mark(tube(hx + hr * 0.4, hy + hr * 0.6, 0.5 / p.n, hx + hr * 0.85, hy + hr * 0.55, 0.5 / p.n), Tones.of(0x8A2A3A));
        c.eye(hx + hr * 0.5, hy - hr * 0.02, 0.018, k.accent());
        for (int i = 0; i < 3 && k.has("crest"); i++) {
            p.part(tube(hx - hr * 0.3 + i * 0.025, hy - hr * 0.8, 0.016, hx - hr * 0.9 + i * 0.045, hy - hr * 1.7 - 0.01 * i, 0.012), c.accent);
        }
        if (k.has("crown")) {
            c.crown(hx + 0.01, hy - hr * 0.85, hr * 0.85);
        }
    }

    // ---------------------------------------------------------------- penguins

    private void penguin() {
        double s = k.pose(0, 0.025);
        for (int i = 0; i < 2; i++) {
            Moment.Step f = k.foot(i == 0 ? Gait.NEAR_HIND : Gait.FAR_HIND);
            double x = 0.42 + i * 0.15 + f.x(), up = f.up();
            p.part(blob(x - 0.05, 0.94 - up, x, 0.90 - up, x + 0.09, 0.925 - up, x + 0.10, 0.96 - up, x - 0.04, 0.965 - up), c.accent.lift(i - 1));
            p.sole(f.leg());
        }
        p.part(poly(0.30, 0.80, 0.19, 0.93, 0.36, 0.91), c.dark);
        p.part(tube(0.62 + s, 0.50, 0.04, 0.74 + s * 2, 0.62, 0.035, 0.76 + s * 2, 0.74, 0.015), c.main.far());
        p.fresh();
        p.part(blob(0.30 + s, 0.62, 0.35 + s, 0.42, 0.50 + s, 0.35, 0.66 + s, 0.44, 0.71 + s * 0.5, 0.68, 0.65, 0.88, 0.50, 0.94, 0.35, 0.88), c.main.grain(Grain.FUR));
        p.mark(blob(0.52 + s, 0.46, 0.65 + s, 0.46, 0.74, 0.70, 0.66, 0.90, 0.50, 0.925, 0.43, 0.72), c.light.tones(), 0.6);
        p.fresh();
        p.part(oval(0.54 + s, 0.29, 0.145, 0.135), c.main.grain(Grain.FUR));
        p.mark(oval(0.63 + s, 0.33, 0.085, 0.085), c.light.tones(), 0.5);
        p.mark(oval(0.49 + s, 0.36, 0.035, 0.05), Tones.of(0xF0C040), 0.5);
        p.part(poly(0.66 + s, 0.29, 0.81 + s, 0.335, 0.66 + s, 0.375), c.accent.round(0.03));
        c.eye(0.60 + s, 0.265, 0.024, 0x3A1A10);
        p.fresh();
        p.part(tube(0.38 + s, 0.50, 0.045, 0.27 + s - k.pose(0, 0.04), 0.64, 0.045, 0.25 - k.pose(0, 0.05), 0.78, 0.018), c.main.grain(Grain.FUR));
    }

    // ---------------------------------------------------------------- bats

    private static double[][] sided(double[][] tips, int side) {
        double[][] out = new double[tips.length][];
        for (int i = 0; i < tips.length; i++) {
            out[i] = new double[]{tips[i][0] * side, tips[i][1]};
        }
        return out;
    }

    private void bat() {
        double y = 0.52 - bob;
        Skin web = Skin.of(Tones.mix(k.dark(), k.light(), 0.35));
        for (int side = 1; side >= -1; side -= 2) {
            wings.skin(0.5 - side * 0.03, y - 0.02, 0.46, k.beat(), new double[]{-0.42 * side, -0.45}, new double[]{-0.42 * side, 0.20}, sided(BAT_UP, side), sided(BAT_DOWN, side), c.dark, web);
        }
        p.fresh();
        p.part(oval(0.5, y + 0.07, 0.095, 0.145), c.main.grain(Grain.FUR));
        p.mark(oval(0.5, y + 0.11, 0.055, 0.09), c.light.tones(), 0.3);
        for (int i = -1; i <= 1; i += 2) {
            p.part(tube(0.5 + i * 0.03, y + 0.20, 0.012, 0.5 + i * 0.035, y + 0.26, 0.010), c.dark);
            p.fresh();
            p.part(poly(0.5 + i * 0.02, y - 0.12, 0.5 + i * 0.12, y - 0.29, 0.5 + i * 0.115, y - 0.09), c.main.grain(Grain.NONE));
            p.mark(poly(0.5 + i * 0.05, y - 0.13, 0.5 + i * 0.105, y - 0.23, 0.5 + i * 0.095, y - 0.10), Tones.of(0xB07078));
        }
        p.part(oval(0.5, y - 0.07, 0.115, 0.10), c.main.grain(Grain.FUR));
        c.eye(0.455, y - 0.085, 0.022, k.accent());
        c.eye(0.55, y - 0.085, 0.022, k.accent());
        p.flat(oval(0.5, y - 0.035, p.least(0.016, 0.6), p.least(0.012, 0.5)), Tones.BLACK);
        p.square(0.475, y - 0.005, Tones.WHITE);
        p.square(0.53, y - 0.005, Tones.WHITE);
    }
}
