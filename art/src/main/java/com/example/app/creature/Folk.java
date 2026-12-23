package com.example.app.creature;

import com.example.app.paint.Grain;
import com.example.app.paint.Plate;
import com.example.app.paint.Skin;
import com.example.app.paint.Tones;

import static com.example.app.paint.Shapes.blob;
import static com.example.app.paint.Shapes.oval;
import static com.example.app.paint.Shapes.poly;
import static com.example.app.paint.Shapes.tube;

/** Small people on two legs: goblins, kobolds, imps, lizard folk, bandits, elves, witches and priests, knights. */
final class Folk {

    /** Where a body's parts are: the head, the shoulders and hips, half the chest's width, half a limb's. */
    private record Frame(double hx, double hy, double hr, double shoulder, double hip, double wide, double limb) {
    }

    private static final Frame GOBLIN = new Frame(0.53, 0.37, 0.150, 0.52, 0.75, 0.135, 0.038);
    private static final Frame KOBOLD = new Frame(0.53, 0.34, 0.115, 0.48, 0.74, 0.125, 0.036);
    private static final Frame LIZARD = new Frame(0.54, 0.235, 0.090, 0.37, 0.67, 0.130, 0.040);
    private static final Frame HUMAN = new Frame(0.50, 0.255, 0.105, 0.40, 0.68, 0.125, 0.038);
    private static final int LEATHER = 0x6E4A2C;

    private final Plate p;
    private final Look k;
    private final Coat c;
    private final Gear gear;
    private final Frame b;

    private Folk(Plate p, Look k, Frame b, Grain grain) {
        this.p = p;
        this.k = k;
        this.b = b;
        c = new Coat(p, k, grain);
        gear = new Gear(p, k);
    }

    static void draw(Plate p, Look k) {
        if (k.has("tail") && k.any("horns", "hood") && !k.has("scales")) {
            Folk f = new Folk(p, k, KOBOLD, Grain.SCALES);
            if (k.has("hood")) {
                f.robed(true);
            } else if (k.has("fire")) {
                f.imp();
            } else {
                f.kobold();
            }
        } else if (k.has("scales")) {
            new Folk(p, k, LIZARD, Grain.SCALES).lizardman();
        } else if (k.any("hat", "staff")) {
            new Folk(p, k, HUMAN, Grain.CLOTH).robed(false);
        } else if (k.has("ears_pointy")) {
            new Folk(p, k, GOBLIN, Grain.NONE).goblin();
        } else if (k.any("shield", "horns")) {
            new Folk(p, k, HUMAN, Grain.NONE).knight();
        } else {
            new Folk(p, k, HUMAN, Grain.CLOTH).bandit();
        }
    }

    // ---------------------------------------------------------------- limbs

    private void legs(Skin leg, Skin boot) {
        leg(0.455 + 0.095, leg.far(), boot.far(), k.foot(Gait.FAR_HIND));
        leg(0.455, leg, boot, k.foot(Gait.NEAR_HIND));
    }

    private void leg(double at, Skin leg, Skin boot, Moment.Step s) {
        double top = b.hip - 0.02, w = b.limb, x = at + s.x(), up = s.up();
        p.part(tube((at + 0.47) / 2, top, w * 1.35, at + s.x() * 0.5 + up * 0.8, (top + 0.94) / 2 - up * 0.3, w * 1.1, x - 0.004, 0.90 - up, w * 0.9), leg);
        p.part(blob(x - w * 1.05, 0.875 - up, x + w * 1.0, 0.875 - up, x + w * 2.3, 0.935 - up, x + w * 2.2, 0.965 - up, x - w * 1.1, 0.965 - up), boot);
        p.sole(s.leg());
    }

    /** An arm swings forward as the leg on its side goes back. */
    private double swing(int leg) {
        return -0.45 * k.foot(leg).x();
    }

    /** An arm from the shoulder over the elbow to a hand. */
    private void arm(double sx, double hx, double hy, Skin sleeve, Skin hand) {
        double sy = b.shoulder + 0.045, ex = (sx + hx) / 2 - 0.03, ey = (sy + hy) / 2 + 0.055;
        p.fresh();
        p.part(tube(sx, sy, b.limb * 1.2, ex, ey, b.limb, hx - 0.015, hy + 0.005, b.limb * 0.8), sleeve);
        p.part(oval(hx, hy, p.least(b.limb, 0.9), p.least(b.limb, 0.9)), hand);
    }

    /** The two arms: the far one with the shield, the near one with the weapon. */
    private void arms(Skin sleeve, Skin hand, boolean near) {
        double s = k.pose(0, 0.015);
        if (near) {
            double[] h = gear.hand((k.any("bow", "staff", "club") ? 0.74 : 0.68) + swing(Gait.NEAR_HIND) * 0.4, b.shoulder + 0.18 + s, 0.95);
            gear.weapon(h[0], h[1], 0.95);
            arm(0.41, h[0], h[1], sleeve, hand);
        } else {
            double hx = k.has("shield") ? 0.72 : 0.66 + swing(Gait.FAR_HIND), hy = b.shoulder + 0.16 - s;
            arm(0.56, hx, hy, sleeve.far(), hand.far());
        }
    }

    private void torso(Skin skin, double belly) {
        double w = b.wide, x = 0.485, top = b.shoulder, low = b.hip + 0.03;
        p.fresh();
        p.part(blob(x - w * 0.95, top + 0.03, x - w * 0.4, top - 0.025, x + w * 0.55, top - 0.02, x + w, top + 0.05, x + w * (0.9 + belly), (top + low) / 2 + 0.02, x + w * 0.8, low, x - w * 0.8, low, x - w * 0.9, (top + low) / 2), skin);
    }

    /** A belt with its buckle. */
    private void belt(double y) {
        p.mark(poly(0.2, y - 0.018, 0.8, y - 0.018, 0.8, y + 0.018, 0.2, y + 0.018), Tones.of(0x3E2818));
        p.mark(oval(0.54, y, p.least(0.022, 0.8), p.least(0.02, 0.7)), Tones.of(Tones.GOLD));
    }

    private void tail(double s) {
        p.part(tube(0.43, b.hip - 0.02, 0.055, 0.28, 0.84, 0.045, 0.15, 0.90 - s, 0.030, 0.045, 0.83 - s * 2, 0.012), c.main);
    }

    // ---------------------------------------------------------------- goblins

    private void goblin() {
        Skin leather = Skin.of(k.has("hood") ? Tones.mix(LEATHER, k.dark(), 0.45) : LEATHER).grain(Grain.HIDE), wraps = Skin.of(0x9A8258);
        legs(c.main, Skin.of(0x4A3220));
        arms(c.main, c.main, false);
        torso(leather.fringe(2), 0.12);
        belt(b.hip - 0.04);
        p.mark(tube(0.38, b.shoulder, 0.014, 0.60, b.hip - 0.06, 0.014), Tones.of(0x3E2818));
        goblinHead();
        p.part(oval(0.41, b.shoulder + 0.035, 0.062, 0.050), k.has("shield") ? Skin.of(Tones.STEEL) : wraps.grain(Grain.FUR).fringe(1));
        gear.shield(0.72, b.shoulder + 0.15, 0.95);
        arms(c.main, c.main, true);
    }

    private void goblinHead() {
        double x = b.hx, y = b.hy, r = b.hr;
        ear(x + r * 0.55, y - r * 0.05, 1, c.main.far());
        p.fresh();
        p.part(blob(x - r * 0.95, y - r * 0.1, x - r * 0.5, y - r * 0.85, x + r * 0.4, y - r * 0.85, x + r * 0.95, y - r * 0.2, x + r * 0.95, y + r * 0.45, x + r * 0.35, y + r * 0.85, x - r * 0.55, y + r * 0.7), c.main);
        p.mark(blob(x - r * 0.1, y + r * 0.35, x + r * 0.9, y + r * 0.3, x + r * 0.7, y + r, x - r * 0.2, y + r), c.light.tones(), 0);
        grin(x + r * 0.45, y + r * 0.50, r * 0.42);
        c.eye(x + r * 0.42, y - r * 0.10, Math.max(0.026, 1.0 / p.n), 0xF0D040);
        p.mark(tube(x + r * 0.05, y - r * 0.42, 0.6 / p.n, x + r * 0.7, y - r * 0.28, 0.6 / p.n), c.dark.tones(), -0.5);
        p.part(blob(x + r * 0.75, y - r * 0.05, x + r * 1.25, y + r * 0.10, x + r * 1.55, y + r * 0.42, x + r * 1.0, y + r * 0.38), c.main);
        ear(x - r * 0.45, y, -1, c.main);
        if (k.has("hood")) {
            hood(x, y, r, Skin.of(Tones.mix(k.dark(), LEATHER, 0.35)).grain(Grain.CLOTH));
        } else if (k.has("shield")) {
            helmet(x, y, r);
        } else {
            for (int i = 0; i < 3; i++) {
                p.part(tube(x - r * 0.1, y - r * 0.75, r * 0.13, x - r * (0.45 + 0.25 * i), y - r * (1.35 - 0.2 * i), r * 0.08), Skin.of(0x2A2020));
            }
        }
    }

    /** A long ear that points out and back. */
    private void ear(double x, double y, int way, Skin skin) {
        double r = b.hr;
        p.fresh();
        p.part(blob(x, y - r * 0.28, x + way * r * 0.75, y - r * 0.50, x + way * r * 1.45, y - r * 0.75, x + way * r * 0.95, y - r * 0.02, x + way * r * 0.2, y + r * 0.28), skin);
        p.mark(tube(x + way * r * 0.2, y - r * 0.05, r * 0.10, x + way * r * 0.95, y - r * 0.40, r * 0.07), Tones.of(Tones.mix(k.main(), 0xD08080, 0.55)), skin.shift());
    }

    /** A crooked mouth with two teeth. */
    private void grin(double x, double y, double wide) {
        p.mark(tube(x - wide, y - 0.012, 0.55 / p.n, x, y + 0.012, 0.55 / p.n, x + wide, y - 0.008, 0.55 / p.n), Tones.of(0x3A1420), -1);
        p.square(x - wide * 0.45, y + 0.4 / p.n, 0xF4ECD4);
        p.square(x + wide * 0.6, y - 0.1 / p.n, 0xF4ECD4);
    }

    private void helmet(double x, double y, double r) {
        Skin steel = Skin.of(Tones.STEEL);
        p.fresh();
        p.part(blob(x - r * 1.05, y - r * 0.25, x - r * 0.8, y - r * 1.0, x, y - r * 1.25, x + r * 0.75, y - r * 0.95, x + r * 0.98, y - r * 0.30, x, y - r * 0.42), steel.round(0.10));
        p.mark(tube(x - r, y - r * 0.38, r * 0.08, x, y - r * 0.55, r * 0.08, x + r, y - r * 0.40, r * 0.08), Tones.of(Tones.GOLD));
        p.part(poly(x - r * 0.14, y - r * 1.15, x + r * 0.03, y - r * 1.75, x + r * 0.2, y - r * 1.15), steel);
        for (int i = 0; i < 4; i++) {
            p.speck(x - r * 0.6 + i * r * 0.4, y - r * 0.75, 0x6A7080);
        }
    }

    /** A hood: its peak falls behind, its edge frames the face. */
    private void hood(double x, double y, double r, Skin cloth) {
        p.fresh();
        p.part(blob(x + r * 0.60, y - r * 0.72, x + r * 0.05, y - r * 1.22, x - r * 0.75, y - r * 1.0, x - r * 1.35, y - r * 0.55, x - r * 1.12, y + r * 0.35, x - r * 0.95, y + r * 1.15, x - r * 0.05, y + r * 1.20,
                x - r * 0.25, y + r * 0.55, x - r * 0.18, y - r * 0.20), cloth);
        p.mark(tube(x + r * 0.55, y - r * 0.70, 0.7 / p.n, x - r * 0.10, y - r * 0.25, 0.7 / p.n, x - r * 0.18, y + r * 0.55, 0.7 / p.n), cloth.tones(), 1.6);
    }

    // ---------------------------------------------------------------- kobolds and imps

    private void kobold() {
        tail(k.pose(0, 0.025));
        legs(c.main, c.dark.grain(Grain.NONE).lift(1));
        arms(c.main, c.main, false);
        torso(c.main, 0.05);
        p.mark(blob(0.50, b.shoulder, 0.63, b.shoulder + 0.03, 0.62, b.hip + 0.05, 0.48, b.hip + 0.05), c.light.tones());
        kilt();
        snout(b.hx, b.hy, b.hr);
        if (k.has("shield")) {
            p.part(blob(0.33, b.shoulder + 0.05, 0.40, b.shoulder - 0.05, 0.50, b.shoulder - 0.01, 0.48, b.shoulder + 0.08), Skin.of(Tones.STEEL));
        }
        gear.shield(0.73, b.shoulder + 0.17, 0.95);
        arms(c.main, c.main, true);
    }

    private void kilt() {
        p.fresh();
        p.part(blob(0.355, b.hip - 0.05, 0.62, b.hip - 0.05, 0.645, b.hip + 0.075, 0.50, b.hip + 0.095, 0.335, b.hip + 0.075), Skin.of(LEATHER).grain(Grain.HIDE).fringe(1));
        belt(b.hip - 0.03);
    }

    /** A small dragon's head: a muzzle with teeth, horns swept back. */
    private void snout(double x, double y, double r) {
        horn(x + r * 0.1, y - r * 0.5, r, -1);
        p.part(tube(0.48, b.shoulder + 0.03, r * 0.75, x - r * 0.15, y + r * 0.35, r * 0.65), c.main.soft());
        p.part(tube(x + r * 0.4, y + r * 0.62, r * 0.32, x + r * 1.45, y + r * 0.62 + 0.5 * r * k.bite(), r * 0.20), c.light.lift(-1));
        p.fresh();
        p.part(blob(x - r * 0.95, y + r * 0.15, x - r * 0.6, y - r * 0.8, x + r * 0.35, y - r * 0.8, x + r * 1.0, y - r * 0.12, x + r * 1.85, y + r * 0.10, x + r * 1.88, y + r * 0.48, x + r * 0.7, y + r * 0.62, x - r * 0.5, y + r * 0.7), c.main);
        p.speck(x + r * 1.68, y + r * 0.12, Tones.BLACK);
        p.square(x + r * 1.45, y + r * 0.62, 0xF4ECD4);
        p.square(x + r * 0.95, y + r * 0.66, 0xF4ECD4);
        c.eye(x + r * 0.35, y - r * 0.12, Math.max(0.022, 1.0 / p.n), k.has("fire") ? k.accent() : 0xF0C830);
        horn(x - r * 0.35, y - r * 0.55, r, 0);
        if (p.n >= 26) {
            p.mark(tube(x - r * 0.55, y + r * 0.1, r * 0.12, x - r * 0.4, y + r * 0.45, r * 0.10), c.dark.tones());
        }
    }

    private void horn(double x, double y, double r, int shift) {
        p.part(tube(x, y, r * 0.24, x - r * 0.45, y - r * 0.55, r * 0.18, x - r * 0.55, y - r * 1.15, r * 0.08), Skin.of(Tones.BONE).lift(shift).round(0.03));
    }

    /** An imp: all claws and flames, with little wings. */
    private void imp() {
        double s = k.pose(0.08, -0.05);
        for (int i = 0; i < 2; i++) {
            p.part(poly(0.42 + i * 0.05, 0.54, 0.20 + i * 0.05, 0.36 - s, 0.10 + i * 0.06, 0.46 - s, 0.17 + i * 0.05, 0.53 - s * 0.5, 0.21 + i * 0.05, 0.62 - s * 0.3, 0.40 + i * 0.03, 0.62), i == 0 ? c.dark.grain(Grain.NONE).far() : c.dark.grain(Grain.NONE).lift(1));
        }
        double[] whip = {0.42, 0.74, 0.030, 0.27, 0.86, 0.022, 0.14, 0.80, 0.018, 0.13, 0.67 + s * 0.3, 0.014};
        p.part(tube(whip), c.main.grain(Grain.NONE));
        p.part(poly(0.13, 0.57 + s * 0.3, 0.06, 0.67 + s * 0.3, 0.20, 0.67 + s * 0.3), c.accent);
        legs(c.main.grain(Grain.NONE), c.dark.grain(Grain.NONE));
        arms(c.main.grain(Grain.NONE), c.main, false);
        torso(c.main.grain(Grain.NONE), 0.10);
        p.mark(oval(0.55, 0.64, 0.075, 0.11), c.light.tones());
        c.flames(0.48, b.hy - b.hr * 0.55, 0.13, 0.20);
        horn(b.hx + 0.03, b.hy - b.hr * 0.5, b.hr * 1.2, -1);
        p.fresh();
        double x = b.hx, y = b.hy, r = b.hr * 1.12;
        p.part(blob(x - r, y, x - r * 0.6, y - r * 0.8, x + r * 0.5, y - r * 0.8, x + r, y - r * 0.05, x + r * 0.75, y + r * 0.65, x + r * 0.2, y + r * 0.95, x - r * 0.6, y + r * 0.7), c.main.grain(Grain.NONE));
        c.eye(x + r * 0.42, y - r * 0.05, Math.max(0.028, 1.0 / p.n), k.accent());
        grin(x + r * 0.35, y + r * 0.5, r * 0.4);
        horn(x - r * 0.4, y - r * 0.5, b.hr * 1.2, 0);
        arms(c.main.grain(Grain.NONE), c.accent, true);
    }

    // ---------------------------------------------------------------- lizard folk

    private void lizardman() {
        double s = k.pose(0, 0.02);
        p.part(tube(0.44, 0.65, 0.075, 0.30, 0.80, 0.060, 0.16, 0.90 - s, 0.040, 0.02, 0.86 - s * 2, 0.014), c.main);
        legs(c.main, c.dark.grain(Grain.NONE).lift(1));
        arms(c.main, c.main, false);
        torso(c.main, 0.03);
        p.mark(blob(0.50, b.shoulder - 0.02, 0.63, b.shoulder + 0.02, 0.61, b.hip + 0.05, 0.49, b.hip + 0.05), c.light.tones());
        for (int i = 0; i < 5; i++) {
            p.mark(tube(0.50, b.shoulder + 0.05 + i * 0.055, 0.4 / p.n, 0.62, b.shoulder + 0.05 + i * 0.055, 0.4 / p.n), c.light.tones(), -1.2);
        }
        kilt();
        double x = b.hx, y = b.hy, r = b.hr;
        for (int i = 0; i < 4; i++) {
            p.part(poly(x - r * 0.1 - i * 0.025, y - r * 0.4 + i * 0.05, x - r * 0.9 - i * 0.035, y - r * 1.3 + i * 0.075, x - r * 0.75 - i * 0.02, y + r * 0.2 + i * 0.045), c.accent.lift(-(i % 2)).round(0.03));
        }
        snoutLizard(x, y, r);
        arms(c.main, c.main, true);
    }

    private void snoutLizard(double x, double y, double r) {
        p.part(tube(0.48, b.shoulder + 0.03, r * 0.95, x - r * 0.1, y + r * 0.3, r * 0.75), c.main.soft());
        p.part(tube(x + r * 0.4, y + r * 0.62, r * 0.32, x + r * 1.9, y + r * (0.60 + 0.6 * k.bite()), r * 0.20), c.light.lift(-1));
        p.fresh();
        p.part(blob(x - r * 0.95, y + r * 0.1, x - r * 0.5, y - r * 0.8, x + r * 0.45, y - r * 0.75, x + r * 1.1, y - r * 0.15, x + r * 2.2, y + r * 0.05, x + r * 2.2, y + r * 0.45, x + r * 0.7, y + r * 0.60, x - r * 0.5, y + r * 0.7), c.main);
        p.speck(x + r * 2.0, y + r * 0.1, Tones.BLACK);
        for (int i = 0; i < 3; i++) {
            p.square(x + r * (0.9 + 0.45 * i), y + r * 0.62, 0xF4ECD4);
        }
        c.eye(x + r * 0.42, y - r * 0.22, Math.max(0.020, 1.0 / p.n), 0xF0C030);
    }

    // ---------------------------------------------------------------- bandits

    private void bandit() {
        Skin cloth = c.main, trousers = c.dark.lift(1), hand = Skin.of(0xC89068);
        legs(trousers, Skin.of(0x4A3220));
        cape();
        arms(c.dark.lift(1), hand, false);
        torso(cloth.fringe(2), 0);
        p.mark(tube(0.37, b.shoulder, 0.018, 0.60, b.hip - 0.02, 0.018), Tones.of(LEATHER));
        belt(b.hip - 0.05);
        quiver();
        double x = b.hx, y = b.hy, r = b.hr;
        p.fresh();
        p.part(oval(x, y, r, r * 1.05), hand);
        p.mark(poly(x - r * 1.2, y + r * 0.20, x + r * 1.2, y + r * 0.10, x + r * 1.2, y + r * 1.3, x - r * 1.2, y + r * 1.3), c.accent.tones());
        p.mark(tube(x + r * 0.15, y - r * 0.38, 0.6 / p.n, x + r * 0.85, y - r * 0.30, 0.6 / p.n), Tones.of(0x3A2418), -0.5);
        c.eye(x + r * 0.50, y - r * 0.10, Math.max(0.018, 0.5 / p.n), 0x4A3018);
        hood(x, y, r, cloth);
        p.part(tube(x - r * 0.7, y + r * 1.15, 0.026, x + r * 0.6, y + r * 1.10, 0.026), c.accent);
        if (k.has("crown")) {
            c.crown(x - r * 0.1, y - r * 0.95, r * 0.9);
        }
        gear.shield(0.73, b.shoulder + 0.15, 0.95);
        arms(c.dark.lift(1), hand, true);
    }

    private void cape() {
        double s = k.pose(0, 0.03);
        p.part(blob(0.40, b.shoulder, 0.52, b.shoulder, 0.46, 0.80, 0.27 - s, 0.86, 0.23 - s, 0.80, 0.33, 0.56), Skin.of(Tones.mix(k.accent(), k.dark(), 0.45)).grain(Grain.CLOTH));
    }

    private void quiver() {
        p.fresh();
        for (int i = 0; i < 3 && k.has("bow"); i++) {
            p.part(tube(0.34, 0.44, 0.5 / p.n, 0.27 + i * 0.025, 0.33 + 0.01 * i, 0.9 / p.n), Skin.of(i == 1 ? 0xF0F0F0 : 0xC04040).round(0.02));
        }
        if (k.has("bow")) {
            p.part(tube(0.32, 0.43, 0.035, 0.39, 0.62, 0.030), Skin.of(LEATHER).grain(Grain.HIDE));
        }
    }

    // ---------------------------------------------------------------- robes: witches, elves, priests

    private void robed(boolean scaly) {
        Skin cloth = Skin.of(k.main()).grain(Grain.CLOTH), hem = Skin.of(scaly ? k.accent() : k.light());
        Skin hand = scaly ? c.light.grain(Grain.SCALES).lift(-1) : Skin.of(k.has("hat") ? 0xA8BC88 : 0xF0D8D0);
        double s = k.pose(0, 0.025);
        if (scaly) {
            tail(s);
        }
        for (int i = 0; i < 2; i++) {
            Moment.Step f = k.foot(i == 0 ? Gait.NEAR_HIND : Gait.FAR_HIND);
            double x = 0.40 + i * 0.13 + f.x(), up = f.up();
            p.part(blob(x, 0.93 - up, x + 0.10, 0.925 - up, x + 0.14, 0.965 - up, x - 0.01, 0.965 - up), Skin.of(0x3A2A20));
            p.sole(f.leg());
        }
        arms(cloth, hand, false);
        p.fresh();
        p.part(blob(0.38, b.shoulder + 0.01, 0.47, b.shoulder - 0.03, 0.58, b.shoulder + 0.02, 0.63, 0.62, 0.69 + s, 0.90, 0.62, 0.945, 0.45, 0.945, 0.28 - s, 0.93, 0.34, 0.66), cloth);
        p.mark(tube(0.26 - s, 0.915, 0.020, 0.46, 0.93, 0.020, 0.71 + s, 0.895, 0.020), hem.tones());
        p.mark(tube(0.555, b.shoulder, 0.012, 0.575, 0.66, 0.012, 0.60 + s, 0.92, 0.012), hem.tones());
        p.mark(tube(0.32, 0.655, 0.018, 0.48, 0.67, 0.018, 0.66, 0.65, 0.018), Tones.of(scaly ? Tones.GOLD : 0x3E2818));
        if (scaly) {
            snout(b.hx, b.hy, b.hr);
            hood(b.hx, b.hy, b.hr, cloth);
            horn(b.hx - b.hr * 0.45, b.hy - b.hr * 0.85, b.hr, 0);
        } else {
            face(hand);
        }
        sleeve(cloth, hem, hand);
    }

    /** The near arm in a wide sleeve, its hand on the staff. */
    private void sleeve(Skin cloth, Skin hem, Skin hand) {
        double[] h = gear.hand(0.74, b.shoulder + 0.18 + k.pose(0, 0.015), 0.95);
        double hx = h[0], hy = h[1];
        gear.weapon(hx, hy, 0.95);
        p.fresh();
        p.part(oval(hx, hy, p.least(0.030, 0.9), p.least(0.030, 0.9)), hand);
        p.part(blob(0.37, b.shoulder + 0.05, 0.44, b.shoulder + 0.01, hx - 0.14, hy - 0.055, hx - 0.025, hy - 0.03, hx - 0.04, hy + 0.085, hx - 0.20, hy + 0.05), cloth);
        p.mark(tube(hx - 0.025, hy - 0.04, 0.013, hx - 0.04, hy + 0.09, 0.013), hem.tones());
    }

    private void face(Skin skin) {
        double x = b.hx + 0.02, y = b.hy, r = b.hr * 0.95;
        boolean hat = k.has("hat");
        Skin hair = Skin.of(hat ? 0x8A8A94 : Tones.mix(k.light(), Tones.WHITE, 0.5)).grain(Grain.LOCKS);
        p.part(blob(x - r * 1.1, y - r * 0.5, x + r * 0.1, y - r * 1.05, x + r * 0.4, y, x - r * 0.2, y + r * 1.9, x - r * 1.35, y + r * 2.1), hair);
        p.fresh();
        p.part(blob(x - r * 0.75, y - r * 0.4, x, y - r * 0.95, x + r * 0.85, y - r * 0.4, x + r * 0.85, y + r * 0.35, x + r * 0.5, y + r * (hat ? 1.25 : 0.95), x - r * 0.4, y + r * 0.75), skin);
        if (hat) {
            p.part(blob(x + r * 0.7, y - r * 0.15, x + r * 1.35, y + r * 0.20, x + r * 1.55, y + r * 0.60, x + r * 0.75, y + r * 0.38), skin);
        }
        c.eye(x + r * 0.45, y - r * 0.05, Math.max(0.018, 0.5 / p.n), hat ? k.accent() : 0x3A80C0);
        p.mark(tube(x + r * 0.35, y + r * 0.60, 0.5 / p.n, x + r * 0.75, y + r * 0.55, 0.5 / p.n), Tones.of(0x7A3040));
        p.part(tube(x - r * 0.30, y - r * 0.70, r * 0.22, x - r * 0.45, y + r * 0.3, r * 0.20, x - r * 0.30, y + r * 1.3, r * 0.14), hair);
        if (k.has("ears_pointy")) {
            p.part(blob(x - r * 0.25, y + r * 0.25, x - r * 0.45, y - r * 0.15, x - r * 1.5, y - r * 0.65, x - r * 0.75, y + r * 0.25), skin);
        }
        if (hat) {
            pointedHat(x, y, r);
        } else if (k.has("hood")) {
            hood(x - r * 0.1, y, r * 1.05, c.main);
        }
    }

    /** A witch's hat: a wide brim, a bent peak, a ribbon. */
    private void pointedHat(double x, double y, double r) {
        Skin felt = Skin.of(k.dark()).grain(Grain.CLOTH).lift(1);
        p.fresh();
        p.part(blob(x - r * 0.95, y - r * 0.55, x - r * 0.55, y - r * 1.5, x - r * 0.75, y - r * 2.15, x - r * 1.35, y - r * 2.25, x - r * 0.35, y - r * 2.55, x + r * 0.45, y - r * 1.5, x + r * 0.95, y - r * 0.55), felt);
        p.mark(tube(x - r, y - r * 0.80, r * 0.17, x, y - r * 0.92, r * 0.17, x + r, y - r * 0.80, r * 0.17), Tones.of(k.accent()), -0.5);
        p.part(blob(x - r * 2.0, y - r * 0.42, x - r, y - r * 0.68, x + r, y - r * 0.68, x + r * 1.95, y - r * 0.50, x + r, y - r * 0.33, x - r, y - r * 0.33), felt);
        p.speck(x + r * 0.3, y - r * 0.88, Tones.GOLD);
    }

    // ---------------------------------------------------------------- knights

    private void knight() {
        Skin plate = c.main.round(0.06).lift(1);
        cape();
        legs(plate, c.dark.lift(1));
        arms(plate, plate, false);
        torso(plate, 0.04);
        p.mark(tube(0.50, b.shoulder, 0.5 / p.n, 0.53, b.hip, 0.5 / p.n), c.dark.tones(), -1);
        for (int i = 0; i < 3; i++) {
            p.mark(tube(0.37, b.hip - 0.09 + i * 0.05, 0.5 / p.n, 0.61, b.hip - 0.085 + i * 0.05, 0.5 / p.n), c.dark.tones(), -1);
        }
        p.mark(poly(0.555, b.shoulder + 0.05, 0.59, b.shoulder + 0.10, 0.555, b.shoulder + 0.15, 0.52, b.shoulder + 0.10), c.accent.tones(), 1);
        helm(plate);
        p.part(blob(0.31, b.shoulder + 0.075, 0.34, b.shoulder - 0.04, 0.46, b.shoulder - 0.04, 0.50, b.shoulder + 0.07), c.light.round(0.06));
        gear.shield(0.73, b.shoulder + 0.16, 1.0);
        arms(plate, plate, true);
    }

    /** A closed helm: a slit with light behind it, horns at its sides. */
    private void helm(Skin plate) {
        double x = b.hx + 0.01, y = b.hy, r = b.hr;
        if (k.has("horns")) {
            helmHorn(x + r * 0.55, y - r * 0.45, r, 1, -1);
        }
        p.fresh();
        p.part(blob(x - r, y + r * 0.1, x - r * 0.75, y - r * 0.85, x + r * 0.15, y - r * 1.15, x + r * 0.95, y - r * 0.5, x + r * 1.05, y + r * 0.35, x + r * 0.65, y + r * 1.05, x - r * 0.75, y + r * 0.95), plate);
        p.mark(tube(x + r * 0.05, y - r * 1.1, r * 0.07, x + r * 0.35, y - r * 0.2, r * 0.07, x + r * 0.45, y + r, r * 0.07), c.light.tones(), 0.5);
        p.flat(tube(x - r * 0.05, y - r * 0.08, p.least(r * 0.13, 0.7), x + r * 0.95, y - r * 0.02, p.least(r * 0.12, 0.7)), Tones.BLACK);
        c.eye(x + r * 0.42, y - r * 0.05, Math.max(0.014, 0.5 / p.n), k.accent());
        for (int i = 0; i < 3; i++) {
            p.speck(x + r * (0.35 + 0.2 * i), y + r * 0.55, Tones.BLACK);
        }
        if (k.has("horns")) {
            helmHorn(x - r * 0.65, y - r * 0.4, r, -1, 0);
        }
        if (k.has("crown")) {
            c.crown(x, y - r * 0.95, r * 0.7);
        }
    }

    private void helmHorn(double x, double y, double r, int way, int shift) {
        p.part(tube(x, y, r * 0.25, x + way * r * 0.65, y - r * 0.25, r * 0.20, x + way * r * 0.85, y - r * 1.15, r * 0.07), Skin.of(Tones.BONE).lift(shift).round(0.03));
    }
}
