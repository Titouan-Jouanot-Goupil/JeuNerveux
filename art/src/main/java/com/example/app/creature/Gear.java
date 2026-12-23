package com.example.app.creature;

import com.example.app.paint.Grain;
import com.example.app.paint.Plate;
import com.example.app.paint.Skin;
import com.example.app.paint.Tones;

import static com.example.app.paint.Shapes.blob;
import static com.example.app.paint.Shapes.oval;
import static com.example.app.paint.Shapes.poly;
import static com.example.app.paint.Shapes.tube;

/** What a two-legged creature carries: in its near hand a club, a spear, a staff, a bow, a bomb or a sword; a shield before it. */
final class Gear {

    private final Plate p;
    private final Look k;
    private final Skin wood, steel;

    Gear(Plate p, Look k) {
        this.p = p;
        this.k = k;
        wood = Skin.of(Tones.WOOD).grain(Grain.BARK).round(0.03);
        steel = Skin.of(Tones.STEEL).round(0.03);
    }

    /** How a weapon is swung: how long it is, how far it leans at rest, how far it is turned back, then forward. */
    private enum Swing {
        CLUB(0.36, 0.30, 0.55, 0.85), SWORD(0.43, 0.12, 0.50, 0.90), SPEAR(0.48, 0.31, 0.10, 0.45), STAFF(0.40, 0, 0.15, 0.38), NONE(0, 0, 0, 0);

        final double length, lean, back, forward;

        Swing(double length, double lean, double back, double forward) {
            this.length = length;
            this.lean = lean;
            this.back = back;
            this.forward = forward;
        }
    }

    private Swing swing() {
        return k.has("club") ? Swing.CLUB : k.has("spear") ? Swing.SPEAR : k.has("staff") ? Swing.STAFF
                : k.any("bow", "bomb") ? Swing.NONE : k.has("shield") ? Swing.SWORD : Swing.NONE;
    }

    /** The weapon's turn at this moment. */
    private double angle() {
        double blow = k.at().blow();
        return blow < 0 ? blow * swing().back : blow * swing().forward;
    }

    /** Where the hand that holds the weapon, or strikes with none, is at this moment, from its place at rest. */
    double[] hand(double x, double y, double size) {
        double blow = k.at().blow();
        Swing s = swing();
        if (blow == 0 || k.has("bow")) {
            return new double[]{x, y};
        }
        if (blow < 0) {
            return new double[]{x + 0.13 * blow, y + (s == Swing.CLUB || s == Swing.SWORD || k.has("bomb") ? 0.13 : 0) * blow};
        }
        // Forward, but no farther than leaves the weapon in the picture
        double far = s == Swing.NONE ? x + 0.14 : Math.min(x + 0.10, 0.955 - s.length * size * Math.sin(s.lean + s.forward));
        return new double[]{x + (far - x) * blow, y - (s == Swing.NONE ? 0.07 : 0) * blow};
    }

    /** The weapon its words name, in a hand at x, y; `size` is 1 for a creature as tall as the picture. */
    void weapon(double x, double y, double size) {
        p.turned(angle(), x, y, () -> held(x, y, size));
    }

    private void held(double x, double y, double size) {
        p.fresh();
        if (k.has("club")) {
            club(x, y, size);
        } else if (k.has("spear")) {
            spear(x, y);
        } else if (k.has("staff")) {
            staff(x, y);
        } else if (k.has("bow")) {
            bow(x, y);
        } else if (k.has("bomb")) {
            bomb(x, y);
        } else if (k.has("shield")) {
            sword(x, y);
        }
    }

    private void club(double x, double y, double s) {
        double lean = 0.10 * s + (k.at().going() ? k.pose(0, 0.02) : 0), top = y - 0.30 * s;
        Skin head = k.has("ice") ? Skin.of(0xBFE4F8).grain(Grain.STONE).round(0.04) : k.has("golem") ? Skin.of(k.dark()).grain(Grain.STONE).lift(1) : wood;
        p.part(tube(x - lean * 0.45, y + 0.09 * s, p.least(0.018 * s, 0.7), x, y, p.least(0.020 * s, 0.7), x + lean * 0.4, y - 0.10 * s, 0.030 * s), wood);
        p.part(tube(x + lean * 0.4, y - 0.10 * s, 0.034 * s, x + lean * 0.8, y - 0.21 * s, 0.056 * s, x + lean * 1.05, top, 0.052 * s), head.soft());
        double[][] studs = {{0.055, -0.17}, {0.13, -0.22}, {0.065, -0.29}, {0.155, -0.31}};
        for (double[] at : studs) {
            double sx = x + at[0] * s + (lean - 0.10 * s), sy = y + at[1] * s;
            if (k.has("ice")) {
                p.part(poly(sx - 0.02 * s, sy, sx + (at[0] > 0.1 ? 0.07 : -0.05) * s, sy - 0.035 * s, sx, sy - 0.03 * s), Skin.of(0xE8F8FF).round(0.02));
            } else {
                p.mark(oval(sx, sy, p.least(0.012 * s, 0.6), p.least(0.012 * s, 0.6)), k.has("shield") || k.has("ears_pointy") ? steel.tones() : Tones.of(0x4A3020), 1);
            }
        }
        if (k.has("fire")) {
            new Coat(p, k, Grain.NONE).flames(x + lean, top - 0.02 * s, 0.06 * s, 0.13 * s);
        }
    }

    private void spear(double x, double y) {
        double r = p.least(0.013, 0.55);
        p.part(tube(x - 0.11, Math.min(0.94, y + 0.30), r, x, y, r, x + 0.115, y - 0.33, r), wood);
        p.part(tube(x + 0.075, y - 0.235, r * 1.5, x + 0.09, y - 0.265, r * 1.5), Skin.of(0xB03030).round(0.02));
        p.part(poly(x + 0.085, y - 0.29, x + 0.075, y - 0.355, x + 0.15, y - 0.46, x + 0.155, y - 0.335, x + 0.125, y - 0.285), steel);
    }

    /** A staff with a stone held in its crook. */
    private void staff(double x, double y) {
        double r = p.least(0.014, 0.55), top = y - 0.33, stone = p.least(0.042, 1.3);
        p.part(tube(x - 0.01, 0.955, r, x + 0.005, y, r * 1.1, x, top + 0.04, r), wood);
        p.part(tube(x, top + 0.05, r, x - 0.05, top, r, x - 0.035, top - 0.055, r * 0.8), wood.soft());
        p.part(tube(x, top + 0.05, r, x + 0.055, top, r, x + 0.04, top - 0.055, r * 0.8), wood.soft());
        p.part(oval(x + 0.003, top - 0.015, stone, stone), Skin.of(k.accent()).round(0.04));
        p.square(x - stone * 0.35, top - 0.02 - stone * 0.35, Tones.WHITE);
        p.glow(x, top - 0.015, stone * 2.6 + k.pose(0, 0.015) + 0.05 * k.bite(), k.accent());
    }

    private void bow(double x, double y) {
        // Drawn before it strikes, then the arrow is gone
        double r = p.least(0.015, 0.6), string = 0.4 / p.n, blow = k.at().blow(), pull = blow == 0 ? k.pose(0, 0.02) : 0.12 * Math.max(0, -blow);
        p.flat(tube(x - 0.055, y - 0.265, string, x - 0.06 - pull, y, string, x - 0.055, y + 0.265, string), 0xE8E0D0);
        p.part(tube(x - 0.06, y - 0.28, r * 0.7, x + 0.015, y - 0.20, r, x + 0.05, y, r * 1.25, x + 0.015, y + 0.20, r, x - 0.06, y + 0.28, r * 0.7), wood);
        if (blow <= 0) {
            p.part(tube(x - 0.10 - pull, y, string * 1.3, x + 0.12 - pull, y, string * 1.3), Skin.of(0xD8C090).round(0.02));
            p.part(poly(x + 0.11 - pull, y - 0.03, x + 0.175 - pull, y, x + 0.11 - pull, y + 0.03), steel);
        }
    }

    private void bomb(double x, double y) {
        double by = y - 0.09, r = 0.105;
        p.part(oval(x + 0.02, by, r, r), Skin.of(k.accent()).round(0.12));
        p.mark(oval(x - 0.02, by - 0.045, 0.028, 0.020), Tones.of(0x9AA0B0), 1.5);
        p.part(oval(x + 0.05, by - r + 0.005, 0.032, 0.022), steel);
        p.part(tube(x + 0.05, by - r, p.least(0.009, 0.5), x + 0.08, by - r - 0.06, p.least(0.009, 0.5)), Skin.of(0xC8B080).round(0.02));
        double sx = x + 0.085, sy = by - r - 0.075 + k.pose(0, 0.012), one = 1.0 / p.n;
        p.glow(sx, sy, 0.10, Tones.SPARK);
        p.square(sx, sy, Tones.WHITE);
        for (int i = 0; i < 4; i++) {
            p.square(sx + (i % 2 * 2 - 1) * one * k.flutter(2, 1), sy + (i / 2 * 2 - 1) * one, i % 2 == 0 ? Tones.SPARK : Tones.FLAME);
        }
    }

    /** A broad dark blade with a burning edge. */
    private void sword(double x, double y) {
        double lean = k.at().going() ? k.pose(0.05, 0.08) : 0.05;
        p.part(tube(x - lean * 0.35, y + 0.07, p.least(0.015, 0.6), x, y, p.least(0.015, 0.6)), wood);
        p.part(poly(x - 0.025, y - 0.03, x + lean * 0.9 - 0.035, y - 0.36, x + lean * 1.1 + 0.015, y - 0.43, x + lean + 0.045, y - 0.33, x + 0.045, y - 0.03), Skin.of(Tones.mix(k.dark(), k.light(), 0.6)).round(0.03));
        p.mark(tube(x + 0.042, y - 0.03, 0.6 / p.n, x + lean + 0.042, y - 0.34, 0.6 / p.n, x + lean * 1.1 + 0.015, y - 0.43, 0.6 / p.n), Tones.of(k.accent()), 1.5);
        p.part(tube(x - 0.055, y - 0.015, p.least(0.016, 0.6), x + 0.065, y - 0.03, p.least(0.016, 0.6)), Skin.of(Tones.GOLD).round(0.02));
    }

    /** A shield on the far arm: a rim of steel, its owner's colours, a boss in its middle. */
    void shield(double x, double y, double s) {
        if (!k.has("shield")) {
            return;
        }
        p.fresh();
        p.part(blob(x - 0.13 * s, y - 0.17 * s, x, y - 0.20 * s, x + 0.13 * s, y - 0.17 * s, x + 0.125 * s, y + 0.05 * s, x, y + 0.22 * s, x - 0.125 * s, y + 0.05 * s), steel.round(0.05));
        p.mark(blob(x - 0.095 * s, y - 0.135 * s, x, y - 0.16 * s, x + 0.095 * s, y - 0.135 * s, x + 0.09 * s, y + 0.04 * s, x, y + 0.17 * s, x - 0.09 * s, y + 0.04 * s), Tones.of(Tones.mix(k.main(), 0x8A2A2A, 0.45)));
        p.mark(tube(x, y - 0.15 * s, 0.016 * s, x, y + 0.15 * s, 0.016 * s), steel.tones(), -0.5);
        p.mark(tube(x - 0.09 * s, y - 0.02 * s, 0.016 * s, x + 0.09 * s, y - 0.02 * s, 0.016 * s), steel.tones(), -0.5);
        p.part(oval(x, y - 0.02 * s, p.least(0.035 * s, 1), p.least(0.035 * s, 1)), Skin.of(k.has("glow_eyes") ? k.accent() : Tones.GOLD).round(0.03));
    }
}
