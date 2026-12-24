package com.example.app.creature;

import com.example.app.paint.Grain;
import com.example.app.paint.Plate;
import com.example.app.paint.Skin;
import com.example.app.paint.Tones;

import static com.example.app.paint.Shapes.blob;
import static com.example.app.paint.Shapes.oval;
import static com.example.app.paint.Shapes.poly;
import static com.example.app.paint.Shapes.tube;

/** Beasts that walk on paws: dogs, wolves and foxes, cats, bears; and the sphinx, a lion with wings and the head of a king. */
final class Paws {

    /** Where a body's lines are: its back and belly, rump and chest, how much its waist is drawn in, its head, its legs' half widths. */
    private record Build(double back, double belly, double rump, double chest, double waist, double hx, double hy, double hr, double thigh, double shank) {
    }

    private static final Build DOG = new Build(0.50, 0.74, 0.17, 0.69, 0.06, 0.785, 0.435, 0.108, 0.085, 0.031);
    private static final Build CAT = new Build(0.53, 0.75, 0.17, 0.68, 0.04, 0.77, 0.45, 0.115, 0.080, 0.032);
    private static final Build BEAR = new Build(0.42, 0.79, 0.12, 0.73, 0.01, 0.80, 0.45, 0.125, 0.115, 0.055);
    private static final Build BADGER = new Build(0.55, 0.84, 0.13, 0.70, 0.01, 0.79, 0.66, 0.115, 0.095, 0.045);

    private final Plate p;
    private final Look k;
    private final Coat c;
    private final Build b;
    private final Skin legs;

    private Paws(Plate p, Look k, Build b) {
        this.p = p;
        this.k = k;
        this.b = b;
        c = new Coat(p, k, Grain.FUR);
        legs = k.has("socks") ? c.main.colour(0x3A2A20) : c.main;
    }

    static void dog(Plate p, Look k) {
        Paws a = new Paws(p, k, DOG);
        a.body();
        a.ruff();
        a.dogHead();
    }

    static void cat(Plate p, Look k) {
        Paws a = new Paws(p, k, CAT);
        if (k.has("sphinx")) {
            a.sphinx();
            return;
        }
        a.body();
        if (k.has("mane")) {
            a.lionMane();
        }
        a.catHead();
    }

    static void bear(Plate p, Look k) {
        Paws a = new Paws(p, k, k.has("short_legs") ? BADGER : BEAR);
        a.body();
        a.bearHead();
    }

    // ---------------------------------------------------------------- the body

    private void body() {
        double back = b.back, belly = b.belly;
        frontLeg(b.chest - 0.03, c.main.far(), k.foot(Gait.FAR_FORE));
        hindLeg(b.rump + 0.17, c.main.far(), k.foot(Gait.FAR_HIND));
        tail();
        p.fresh();
        p.part(blob(b.rump, back + 0.11, b.rump + 0.06, back + 0.02, 0.42, back + 0.02, b.chest - 0.13, back - 0.015, b.chest, back + 0.09, b.chest - 0.02, belly - 0.06,
                b.chest - 0.10, belly, 0.44, belly - b.waist, b.rump + 0.12, belly - b.waist, b.rump + 0.015, back + 0.19), c.main);
        p.mark(blob(b.chest + 0.01, back + 0.15, b.chest - 0.09, belly - 0.07, 0.42, belly - b.waist - 0.05, b.rump + 0.12, belly - b.waist - 0.03, 0.3, belly + 0.05, b.chest, belly + 0.05),
                c.light.tones(), 1);
        double mid = (back + belly) / 2;
        c.pattern((b.rump + b.chest) / 2, mid - 0.01, (b.chest - b.rump) / 2, (belly - back) / 2);
        hindLeg(b.rump + 0.09, c.main, k.foot(Gait.NEAR_HIND));
        // Cats and bears strike with a paw
        frontLeg(b.chest - 0.10, c.main, k.bite() > 0 && b != DOG ? new Moment.Step(0.15 * k.bite(), 0.19 * k.bite()) : k.foot(Gait.NEAR_FORE));
        c.spine(b.rump + 0.05, back + 0.05, 0.02, 0.42, back + 0.03, 0.02, b.chest - 0.10, back, 0.02, b.hx - b.hr * 0.9, b.hy + 0.02, 0.02);
    }

    private void frontLeg(double x, Skin skin, Moment.Step s) {
        double top = b.belly - 0.09, fx = s.x(), up = s.up();
        p.part(tube(x - 0.01 + fx * 0.15, top, b.shank * 1.7, x - 0.015 + fx * 0.45 + up * 0.5, (top + 0.9) / 2 - up * 0.35, b.shank * 1.15, x + 0.005 + fx, 0.89 - up, b.shank * 0.9),
                k.has("socks") ? skin : skin.soft());
        paw(x + 0.015 + fx, up, skin);
        p.sole(s.leg());
    }

    private void hindLeg(double x, Skin skin, Moment.Step s) {
        double fx = s.x(), up = s.up();
        p.part(tube(x + fx * 0.12, b.back + 0.15, b.thigh, x + 0.045 + fx * 0.35 + up * 0.5, b.belly - up * 0.2, b.thigh * 0.62, x - 0.035 + fx * 0.85, 0.84 - up * 0.9, b.shank * 1.05,
                x - 0.015 + fx, 0.90 - up, b.shank * 0.95), skin.soft());
        paw(x + fx, up, skin);
        p.sole(s.leg());
    }

    private void paw(double x, double lift, Skin near) {
        double r = b.shank;
        p.fresh();
        Skin foot = legs == c.main ? near : legs.lift(near.shift());
        if (legs != c.main) {
            p.part(tube(x - 0.015, 0.80 - lift, r, x - 0.01, 0.90 - lift, r), foot.soft());
        }
        p.part(oval(x + r * 0.3, 0.942 - lift, r * 1.25, r * 0.8), foot.soft());
        double one = 1.0 / p.n;
        for (int i = 0; i < 2 && p.n >= 30; i++) {
            p.speck(x + r * (0.4 + i * 0.9), 0.955 - lift, Tones.times(foot.tones()[1], 0.9));
        }
        for (int i = 0; i < 3 && k.has("claws"); i++) {
            p.square(x + r * (0.6 + i * 0.7) + one * 0.5, 0.958 - lift, Tones.BONE);
        }
    }

    private void tail() {
        double x = b.rump + 0.03, y = b.back + 0.07, s = k.pose(0, 0.025);
        p.fresh();
        if (k.has("tail_bushy") && k.has("ears_round")) {
            // The long thick tail of a cat of the snows
            p.part(tube(x + 0.02, y, 0.034, x - 0.07, y + 0.11, 0.045, x - 0.125, y + 0.22 - s, 0.050, x - 0.155, y + 0.10 - s * 2, 0.040), c.main);
            for (int i = 0; i < 3; i++) {
                p.mark(oval(x - 0.05 - i * 0.045, y + 0.09 + i * 0.06 - s, 0.014, 0.05), c.dark.tones(), -1);
            }
        } else if (k.has("tail_bushy")) {
            p.part(tube(x, y, 0.028, x - 0.07, y + 0.03 - s, 0.05, x - 0.125, y + 0.13 - s, 0.062, x - 0.15, y + 0.26 - s * 2, 0.018), c.main.fringe(1));
            p.mark(oval(x - 0.15, y + 0.27 - s * 2, 0.065, 0.075), c.light.tones());
        } else if (k.has("tail_up")) {
            p.part(tube(x + 0.02, y, 0.028, x - 0.08, y - 0.03, 0.026, x - 0.12, y - 0.15 + s, 0.026, x - 0.07 - s, y - 0.27, 0.024), c.main);
            p.mark(oval(x - 0.07 - s, y - 0.28, 0.05, 0.05), c.dark.tones());
        } else if (k.has("tail_thin")) {
            double[] line = {x + 0.02, y, 0.02, x - 0.06, y + 0.10, 0.017, x - 0.11, y + 0.22, 0.016, x - 0.15, y + 0.20 - s * 2, 0.015};
            p.part(tube(line), c.main);
            p.part(oval(x - 0.145, y + 0.19 - s * 2, 0.035, 0.03), c.dark);
        } else if (k.has("tail_puff")) {
            p.part(oval(x - 0.01, y, 0.05, 0.05), Skin.of(Tones.WHITE).grain(Grain.FUR));
        } else {
            p.part(oval(x - 0.01, y + 0.02, 0.045, 0.04), c.main);
        }
    }

    // ---------------------------------------------------------------- heads

    private void neck(double width) {
        p.part(tube(b.chest - 0.12, b.back + 0.10, width * 1.25, b.hx - 0.04, b.hy + 0.03, width), c.main.soft());
    }

    /** The thick fur of a dog's throat and chest. */
    private void ruff() {
        neck(b.hr * 1.08);
        p.mark(blob(b.hx, b.hy + 0.07, b.chest + 0.01, b.back + 0.10, b.chest - 0.02, b.belly - 0.06, b.chest - 0.09, b.back + 0.16, b.hx - 0.08, b.hy + 0.10), c.light.tones(), 0.6);
        if (k.has("fur")) {
            p.part(blob(b.hx - 0.16, b.hy + 0.02, b.hx - 0.02, b.hy + 0.02, b.chest + 0.02, b.back + 0.14, b.chest - 0.10, b.back + 0.20), c.light.grain(Grain.LOCKS).fringe(2));
        }
    }

    private void dogHead() {
        double hx = b.hx, hy = b.hy, hr = b.hr;
        double nose = k.has("snout_long") ? 1.80 : 1.5;
        ear(hx - hr * 0.05, hy - hr * 0.55, hr, true);
        c.jaw(hx + hr * 0.35, hy + hr * 0.50, hx + hr * (nose - 0.1), hy + hr * 0.62, hr * 0.30, c.light.lift(-1));
        p.fresh();
        p.part(oval(hx, hy, hr, hr * 0.92), c.main);
        p.part(tube(hx + hr * 0.45, hy + hr * 0.30, hr * 0.52, hx + hr * nose, hy + hr * 0.52, hr * 0.27), c.main.soft());
        p.mark(blob(hx - hr * 0.7, hy + hr * 0.4, hx + hr * 0.3, hy + hr * 0.42, hx + hr * nose, hy + hr * 0.62, hx + hr * nose, hy + hr, hx, hy + hr * 1.2), c.light.tones());
        mouth(hx + hr * 0.75, hy + hr * 0.72, hx + hr * (nose + 0.05), hy + hr * 0.68);
        p.flat(oval(hx + hr * (nose + 0.12), hy + hr * 0.36, p.least(hr * 0.19, 0.8), p.least(hr * 0.16, 0.7)), Tones.BLACK);
        ear(hx - hr * 0.35, hy - hr * 0.5, hr, false);
        if (k.has("stripe_head")) {
            p.mark(tube(hx - hr, hy - hr * 0.35, hr * 0.2, hx + hr * 1.6, hy + hr * 0.25, hr * 0.14), Tones.of(Tones.WHITE));
        }
        c.eye(hx + hr * 0.42, hy - hr * 0.02, Math.min(0.022, hr * 0.2), 0xD89A2C);
        jaws(hx + hr * 0.9, hx + hr * nose, hy + hr * 0.78);
        c.headgear(hx, hy, hr);
    }

    private void mouth(double x0, double y0, double x1, double y1) {
        p.mark(tube(x0, y0, 0.5 / p.n, x1, y1, 0.5 / p.n), Tones.of(Tones.times(k.dark(), 0.45)), -1);
    }

    /** The fangs of what hunts by night: only the creatures with burning eyes show them. */
    private void jaws(double x0, double x1, double y) {
        if (k.has("glow_eyes") && p.n >= 30) {
            for (int i = 0; i < 2; i++) {
                double x = x0 + (x1 - x0) * (0.35 + 0.45 * i);
                p.square(x, y + 0.5 / p.n, Tones.WHITE);
            }
        }
    }

    private void ear(double x, double y, double hr, boolean far) {
        Skin skin = far ? c.main.far() : c.main;
        double big = k.has("ears_big") ? 1.75 : 1;
        if (k.any("ears_pointy", "ears_big")) {
            double w = hr * 0.42 * Math.sqrt(big), h = hr * 1.05 * big;
            p.fresh();
            p.part(poly(x - w, y + hr * 0.15, x - w * 0.55, y - h, x + w * 0.35, y - h * 0.5, x + w, y + hr * 0.1), skin);
            if (!far) {
                p.mark(poly(x - w * 0.45, y + hr * 0.05, x - w * 0.42, y - h * 0.62, x + w * 0.4, y), Tones.of(Tones.mix(k.dark(), 0xD89090, 0.35)));
            }
            if (k.has("tufts")) {
                p.part(tube(x - w * 0.5, y - h * 0.9, 0.5 / p.n, x - w * 0.75, y - h * 1.35, 0.5 / p.n), c.dark);
            }
        } else if (k.has("ears_round")) {
            p.fresh();
            p.part(oval(x - hr * 0.1, y - hr * 0.15, hr * 0.38, hr * 0.38), skin);
            if (!far) {
                p.mark(oval(x - hr * 0.06, y - hr * 0.08, hr * 0.2, hr * 0.2), Tones.of(Tones.mix(k.dark(), 0xD89090, 0.35)));
            }
        } else if (k.has("ears_flop") && !far) {
            p.part(tube(x + hr * 0.05, y + hr * 0.1, hr * 0.25, x - hr * 0.35, y + hr * 0.45, hr * 0.30, x - hr * 0.3, y + hr * 1.05, hr * 0.2), c.dark);
        }
    }

    private void lionMane() {
        neck(b.hr);
        double x = b.hx - b.hr * 0.45, y = b.hy + b.hr * 0.25;
        p.part(oval(x, y, b.hr * 1.65, b.hr * 1.75), c.dark.grain(Grain.LOCKS).fringe(2));
        p.part(oval(x + b.hr * 0.2, y, b.hr * 1.2, b.hr * 1.3), c.accent.grain(Grain.LOCKS).soft());
    }

    private void catHead() {
        double hx = b.hx, hy = b.hy, hr = b.hr;
        if (!k.has("mane")) {
            neck(hr * 0.75);
        }
        ear(hx + hr * 0.30, hy - hr * 0.55, hr * 0.9, true);
        p.fresh();
        p.part(oval(hx, hy, hr, hr * 0.92), c.main);
        if (k.has("tufts")) {
            p.part(poly(hx - hr * 0.7, hy + hr * 0.1, hx - hr * 0.1, hy + hr * 0.5, hx - hr * 0.55, hy + hr * 1.35, hx - hr * 1.0, hy + hr * 0.8), c.light.soft());
        }
        c.jaw(hx + hr * 0.45, hy + hr * 0.55, hx + hr * 1.0, hy + hr * 0.62, hr * 0.26, c.light.lift(-1));
        p.part(oval(hx + hr * 0.62, hy + hr * 0.38, hr * 0.52, hr * 0.42), c.light.soft());
        p.mark(oval(hx + hr * 0.1, hy + hr * 0.95, hr * 0.8, hr * 0.35), c.light.tones());
        if (k.any("stripe", "spots")) {
            for (int i = 0; i < 3; i++) {
                p.mark(tube(hx - hr * (0.55 - i * 0.35), hy - hr * 0.95, 0.6 / p.n, hx - hr * (0.45 - i * 0.35), hy - hr * 0.45, 0.4 / p.n), c.dark.tones());
            }
        }
        ear(hx - hr * 0.40, hy - hr * 0.5, hr * 0.9, false);
        p.flat(oval(hx + hr * 1.02, hy + hr * 0.18, p.least(hr * 0.16, 0.7), p.least(hr * 0.13, 0.5)), 0xC86A72);
        mouth(hx + hr * 0.62, hy + hr * 0.58, hx + hr * 1.02, hy + hr * 0.48);
        c.eye(hx + hr * 0.38, hy - hr * 0.08, Math.min(0.024, hr * 0.21), 0xB8D040);
        whiskers(hx + hr * 0.7, hy + hr * 0.45, hr);
        jaws(hx + hr * 0.5, hx + hr * 1.1, hy + hr * 0.62);
        c.headgear(hx, hy, hr);
    }

    // ---------------------------------------------------------------- the sphinx

    /** Its wings half raised, moving as it breathes and thrown down as it strikes. */
    private void sphinx() {
        Wings wings = new Wings(p);
        Beat held = new Beat(0.62 + k.pose(0, 0.14) - 1.2 * k.bite(), 0.10, 0.92, 0);
        wings.feathered(0.52, 0.55, held.far(), 0.36, c.dark.far(), c.dark.far());
        body();
        kingHead();
        wings.feathered(0.44, 0.57, held.near(), 0.40, c.dark, c.accent);
    }

    /** A calm face under a striped headcloth, a gold band on the brow and the narrow beard of a king. */
    private void kingHead() {
        double hx = b.hx, hy = b.hy - 0.03, hr = b.hr * 0.95;
        neck(hr * 0.85);
        p.fresh();
        p.part(blob(hx + hr * 0.45, hy - hr * 0.95, hx - hr * 0.35, hy - hr * 1.15, hx - hr * 1.15, hy - hr * 0.45, hx - hr * 1.55, hy + hr * 0.9, hx - hr * 1.35, hy + hr * 2.0,
                hx - hr * 0.35, hy + hr * 2.1, hx + hr * 0.1, hy + hr * 1.0), c.accent);
        for (int i = 0; i < 5; i++) {
            double y = hy - hr * 0.55 + i * hr * 0.58;
            p.mark(tube(hx - hr * 1.6, y + hr * 0.25, hr * 0.13, hx - hr * 0.7, y + hr * 0.05, hr * 0.13, hx + hr * 0.1, y + hr * 0.2, hr * 0.13), c.dark.tones());
        }
        c.jaw(hx + hr * 0.2, hy + hr * 0.62, hx + hr * 0.72, hy + hr * 0.72, hr * 0.24, c.light.lift(-1));
        p.fresh();
        p.part(blob(hx - hr * 0.35, hy - hr * 0.6, hx + hr * 0.45, hy - hr * 0.75, hx + hr * 0.82, hy - hr * 0.1, hx + hr * 0.78, hy + hr * 0.55, hx + hr * 0.35, hy + hr * 0.95,
                hx - hr * 0.25, hy + hr * 0.55), c.light.grain(Grain.NONE));
        p.part(oval(hx + hr * 0.90, hy + hr * 0.18, hr * 0.14, hr * 0.17), c.light.grain(Grain.NONE));
        p.part(tube(hx + hr * 0.45, hy + hr * 0.95, hr * 0.16, hx + hr * 0.52, hy + hr * 1.6, hr * 0.12), c.dark);
        p.part(tube(hx - hr * 0.45, hy - hr * 0.62, hr * 0.15, hx + hr * 0.2, hy - hr * 0.82, hr * 0.15, hx + hr * 0.72, hy - hr * 0.5, hr * 0.13), Skin.of(Tones.GOLD).round(0.03));
        p.part(tube(hx + hr * 0.68, hy - hr * 0.6, hr * 0.13, hx + hr * 0.92, hy - hr * 1.1, hr * 0.10), Skin.of(Tones.GOLD).round(0.03));
        mouth(hx + hr * 0.42, hy + hr * 0.60, hx + hr * 0.80, hy + hr * 0.56);
        p.mark(tube(hx + hr * 0.05, hy + hr * 0.02, 0.6 / p.n, hx + hr * 0.62, hy - hr * 0.02, 0.6 / p.n), c.dark.tones(), -1);
        c.eye(hx + hr * 0.42, hy - hr * 0.02, Math.min(0.022, hr * 0.2), 0x40C8E8);
    }

    private void whiskers(double x, double y, double hr) {
        c.whiskers(x, y, hr * 0.28);
    }

    private void bearHead() {
        double hx = b.hx, hy = b.hy, hr = b.hr;
        neck(hr * 1.15);
        ear(hx + hr * 0.25, hy - hr * 0.65, hr, true);
        p.fresh();
        p.part(oval(hx, hy, hr, hr * 0.93), c.main);
        c.jaw(hx + hr * 0.5, hy + hr * 0.50, hx + hr * 1.25, hy + hr * 0.62, hr * 0.30, c.light.lift(-1));
        p.part(oval(hx + hr * 0.78, hy + hr * 0.36, hr * 0.58, hr * 0.42), c.light.soft());
        if (k.has("stripe_head")) {
            p.mark(oval(hx, hy, hr * 1.5, hr * 1.2), c.light.tones());
            p.mark(tube(hx - hr * 1.1, hy - hr * 0.1, hr * 0.34, hx + hr * 0.4, hy - hr * 0.1, hr * 0.26, hx + hr * 1.2, hy + hr * 0.2, hr * 0.1), c.dark.tones(), 0.5);
        }
        ear(hx - hr * 0.45, hy - hr * 0.6, hr, false);
        p.flat(oval(hx + hr * 1.28, hy + hr * 0.16, p.least(hr * 0.17, 0.9), p.least(hr * 0.14, 0.7)), Tones.BLACK);
        mouth(hx + hr * 0.65, hy + hr * 0.6, hx + hr * 1.25, hy + hr * 0.55);
        c.eye(hx + hr * 0.42, hy - hr * 0.08, Math.min(0.018, hr * 0.15), 0x5A3414);
        c.headgear(hx, hy, hr);
    }
}
