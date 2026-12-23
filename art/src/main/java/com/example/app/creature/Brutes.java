package com.example.app.creature;

import com.example.app.paint.Grain;
import com.example.app.paint.Plate;
import com.example.app.paint.Skin;
import com.example.app.paint.Tones;

import static com.example.app.paint.Shapes.blob;
import static com.example.app.paint.Shapes.oval;
import static com.example.app.paint.Shapes.poly;
import static com.example.app.paint.Shapes.tube;

/** The big ones on two legs: trolls, ogres, yetis and giants, broad and stooped; golems of stone, bark, crystal and lava. */
final class Brutes {

    private final Plate p;
    private final Look k;
    private final Coat c;
    private final Gear gear;

    private Brutes(Plate p, Look k, Grain grain) {
        this.p = p;
        this.k = k;
        c = new Coat(p, k, grain);
        gear = new Gear(p, k);
    }

    // ---------------------------------------------------------------- trolls, ogres, yetis, giants

    static void brute(Plate p, Look k) {
        boolean hairy = k.has("fur"), giant = k.any("ice", "fire");
        Brutes a = new Brutes(p, k, hairy && !giant ? Grain.LOCKS : Grain.HIDE);
        int hang = hairy && !giant ? Math.max(2, p.n / 18) : 0;
        a.leg(0.57, a.c.main.far(), hang, k.foot(Gait.FAR_HIND));
        a.leg(0.37, a.c.main, hang, k.foot(Gait.NEAR_HIND));
        a.farArm(hang);
        p.fresh();
        p.part(blob(0.22, 0.40, 0.28, 0.26, 0.42, 0.20, 0.60, 0.22, 0.73, 0.33, 0.74, 0.50, 0.70, 0.67, 0.58, 0.77, 0.38, 0.77, 0.27, 0.66), a.c.main.fringe(hang));
        a.belly(hairy);
        if (!hairy || giant) {
            a.loincloth(giant);
        }
        a.bruteHead(hairy, giant);
        boolean armed = k.any("club", "spear", "staff", "bow", "bomb", "shield");
        double swing = -0.4 * k.foot(Gait.NEAR_HIND).x();
        double[] h = a.gear.hand(armed ? 0.765 + swing * 0.4 : 0.66 + swing, armed ? 0.60 + k.pose(0, 0.02) : 0.74 - 0.14 * k.bite(), 1.25);
        if (armed) {
            a.gear.weapon(h[0], h[1], 1.25);
        }
        a.nearArm(h[0], h[1], hang, giant);
    }

    private void leg(double at, Skin skin, int hang, Moment.Step s) {
        double x = at + s.x(), up = s.up();
        p.part(tube((at + 0.47) / 2, 0.70, 0.085, at + s.x() * 0.5 + up * 0.5, 0.82 - up * 0.4, 0.070, x, 0.90 - up, 0.060), skin.fringe(hang));
        p.part(blob(x - 0.07, 0.90 - up, x + 0.05, 0.885 - up, x + 0.125, 0.93 - up, x + 0.12, 0.965 - up, x - 0.07, 0.965 - up), skin.grain(Grain.HIDE));
        p.sole(s.leg());
        for (int i = 0; i < 3; i++) {
            p.square(x + 0.05 + i * 0.032, 0.955 - up, Tones.BONE);
        }
    }

    private void farArm(int hang) {
        double s = k.at().going() ? 0.4 * k.foot(Gait.FAR_HIND).x() : k.pose(0, 0.03);
        p.part(tube(0.66, 0.33, 0.075, 0.80, 0.50, 0.060, 0.83 - s, 0.66, 0.055), c.main.far().fringe(hang));
        fist(0.835 - s, 0.715, c.main.far());
    }

    private void nearArm(double hx, double hy, int hang, boolean bracer) {
        p.fresh();
        p.part(tube(0.31, 0.36, 0.105, 0.36, 0.56, 0.080, (0.36 + hx) / 2, (0.60 + hy) / 2 + 0.03, 0.068, hx - 0.05, hy + 0.01, 0.058), c.main.fringe(hang));
        if (bracer) {
            double[] at = {(0.36 + hx) / 2 + 0.05, (0.60 + hy) / 2 + 0.03};
            p.part(tube(at[0] - 0.02, at[1], 0.075, at[0] + 0.05, at[1] - 0.01, 0.068), Skin.of(k.has("ice") ? 0x6A7A90 : 0x3A3034).round(0.05));
        }
        fist(hx, hy, c.main);
    }

    /** A hand as big as a head, with its knuckles. */
    private void fist(double x, double y, Skin skin) {
        p.part(oval(x, y, 0.068, 0.062), skin.grain(Grain.HIDE));
        for (int i = 0; i < 3; i++) {
            p.speck(x + 0.035, y - 0.03 + i * 0.03, Tones.times(k.dark(), 0.9));
        }
    }

    private void belly(boolean hairy) {
        p.mark(blob(0.44, 0.40, 0.58, 0.36, 0.70, 0.45, 0.68, 0.64, 0.56, 0.72, 0.42, 0.64), c.light.tones(), hairy ? 0.3 : 0);
        if (!hairy) {
            p.mark(tube(0.52, 0.40, 0.6 / p.n, 0.60, 0.455, 0.6 / p.n, 0.71, 0.41, 0.6 / p.n), c.main.tones(), -1);
            p.speck(0.59, 0.585, Tones.times(k.dark(), 0.8));
        } else if (k.has("ice") || k.has("fire")) {
            p.mark(tube(0.44, 0.41, 0.6 / p.n, 0.56, 0.455, 0.6 / p.n, 0.69, 0.41, 0.6 / p.n), c.main.tones(), -1);
        }
    }

    private void loincloth(boolean giant) {
        Skin hide = Skin.of(giant ? Tones.mix(0x5A4030, k.dark(), 0.3) : 0x7A5634).grain(Grain.LOCKS);
        p.fresh();
        p.part(blob(0.27, 0.655, 0.48, 0.70, 0.715, 0.64, 0.72, 0.78, 0.60, 0.835, 0.44, 0.815, 0.29, 0.80), hide.fringe(Math.max(2, p.n / 16)));
        p.mark(tube(0.26, 0.665, 0.022, 0.48, 0.705, 0.022, 0.72, 0.655, 0.022), Tones.of(0x3E2818));
        p.part(oval(0.585, 0.69, 0.034, 0.032), Skin.of(giant ? Tones.GOLD : Tones.BONE).round(0.03));
    }

    // ---------------------------------------------------------------- their heads

    private void bruteHead(boolean hairy, boolean giant) {
        double x = 0.605, y = giant ? 0.185 : 0.225, r = 0.115;
        boolean yeti = hairy && !k.has("club") && !giant;
        Skin skin = yeti ? Skin.of(Tones.mix(k.accent(), k.light(), 0.15)) : c.main.grain(Grain.HIDE);
        p.part(tube(0.52, 0.34, 0.125, x - 0.02, y + 0.03, 0.10), c.main.soft());
        ear(x - r * 0.75, y - r * 0.05, skin);
        p.fresh();
        if (yeti) {
            p.part(blob(x - r * 1.15, y + r * 0.2, x - r * 0.85, y - r * 1.0, x, y - r * 1.45, x + r * 0.85, y - r * 0.95, x + r * 1.15, y + r * 0.2, x + r * 0.75, y + r * 1.25, x - r * 0.75, y + r * 1.25), c.main.fringe(Math.max(1, p.n / 24)));
            p.part(blob(x - r * 0.35, y - r * 0.35, x + r * 0.35, y - r * 0.70, x + r * 1.0, y - r * 0.25, x + r * 1.0, y + r * 0.55, x + r * 0.45, y + r * 0.85, x - r * 0.25, y + r * 0.55), skin);
        } else {
            p.part(blob(x - r * 0.95, y + r * 0.1, x - r * 0.65, y - r * 0.8, x + r * 0.35, y - r * 0.95, x + r * 0.95, y - r * 0.35, x + r * 1.15, y + r * 0.6, x + r * 0.65, y + r * 1.1, x - r * 0.4, y + r * 0.95), skin);
        }
        mouth(x + r * 0.55, y + r * 0.62, r * 0.45);
        c.eye(x + r * 0.42, y - r * 0.12, Math.max(0.016, 0.8 / p.n), yeti ? 0xA0E0FF : 0xF0C030);
        p.part(tube(x + r * 0.0, y - r * 0.42, r * 0.17, x + r * 0.85, y - r * 0.33, r * 0.15), skin);
        p.part(blob(x + r * 0.75, y - r * 0.15, x + r * 1.25, y + r * 0.05, x + r * (hairy && !yeti ? 1.75 : 1.40), y + r * 0.45, x + r * 0.85, y + r * 0.40), skin);
        hair(x, y, r, giant, yeti);
        if (k.has("crown")) {
            c.crown(x, y - r * 1.05, r * 0.85);
        }
    }

    private void ear(double x, double y, Skin skin) {
        p.part(k.has("ears_pointy") ? poly(x + 0.03, y - 0.03, x - 0.11, y - 0.08, x + 0.02, y + 0.05) : oval(x, y, 0.035, 0.045), skin);
    }

    /** A wide mouth, the lower tusks out of it. */
    private void mouth(double x, double y, double wide) {
        p.mark(tube(x - wide, y + 0.008, 0.6 / p.n, x, y - 0.004, 0.6 / p.n, x + wide, y + 0.006, 0.6 / p.n), Tones.of(0x3A1820), -1);
        double w = p.least(0.012, 0.6);
        for (int i = -1; i <= 1; i += 2) {
            double tx = x + i * wide * 0.55, tall = k.has("tusks") ? 0.055 : 0.03;
            p.part(poly(tx - w, y + 0.012, tx, y - tall, tx + w, y + 0.012), Skin.of(Tones.BONE).round(0.02));
        }
    }

    private void hair(double x, double y, double r, boolean giant, boolean yeti) {
        if (yeti) {
            for (int i = -1; i <= 1 && p.n >= 44; i += 2) {
                p.part(tube(x + i * r * 0.55, y - r * 0.95, r * 0.18, x + i * r * 1.05, y - r * 1.25, r * 0.14, x + i * r * 1.15, y - r * 1.75, r * 0.05), Skin.of(Tones.mix(k.dark(), Tones.BONE, 0.3)).round(0.03));
            }
        } else if (giant) {
            Skin beard = Skin.of(k.has("ice") ? 0xEAF6FF : 0xE86020).grain(Grain.LOCKS);
            p.part(blob(x - r * 0.35, y + r * 0.35, x + r * 0.25, y + r * 0.75, x + r * 1.05, y + r * 0.72, x + r * 0.95, y + r * 1.7, x + r * 0.45, y + r * 2.6, x - r * 0.25, y + r * 1.7), beard.fringe(Math.max(1, p.n / 20)));
            if (k.has("fire")) {
                c.flames(x - r * 0.05, y - r * 0.60, r * 1.0, r * 1.35);
            } else {
                iceCrest(x, y, r);
            }
        } else if (k.has("fur")) {
            c.locks(new double[]{x - r * 0.95, y + r * 0.2, 0.02, x - r * 0.6, y - r * 0.6, 0.02, x + r * 0.3, y - r * 0.85, 0.02}, 0, 1, 0.055, c.dark.lift(1));
        } else {
            p.part(tube(x - r * 0.35, y - r * 0.75, r * 0.22, x - r * 0.6, y - r * 1.35, r * 0.20, x - r * 1.15, y - r * 1.35, r * 0.08), Skin.of(0x2E2424).grain(Grain.LOCKS));
            p.part(tube(x - r * 0.52, y - r * 1.0, r * 0.22, x - r * 0.40, y - r * 0.95, r * 0.22), Skin.of(Tones.BONE).round(0.02));
        }
    }

    private void iceCrest(double x, double y, double r) {
        for (int i = 0; i < 5; i++) {
            double cx = x + r * (-0.8 + 0.35 * i), h = r * (0.65 + 0.45 * (i % 2));
            p.part(poly(cx - r * 0.22, y - r * 0.55, cx - r * 0.12, y - r * 0.75 - h, cx + r * 0.24, y - r * 0.6), Skin.of(0xD8F2FF).round(0.02));
        }
    }

    // ---------------------------------------------------------------- golems

    static void golem(Plate p, Look k) {
        boolean bark = k.has("flower");
        Brutes a = new Brutes(p, k, bark ? Grain.BARK : k.has("crystals") ? Grain.NONE : Grain.STONE);
        a.pillar(0.61, a.c.main.far(), k.foot(Gait.FAR_HIND));
        a.pillar(0.35, a.c.main, k.foot(Gait.NEAR_HIND));
        a.boulderArm(0.75, 0.84 - 0.35 * k.foot(Gait.FAR_HIND).x(), 0, a.c.main.far());
        if (k.has("crystals")) {
            a.shards(0.24, 0.72, 0.27, 0.20);
        }
        p.fresh();
        p.part(blob(0.22, 0.34, 0.33, 0.22, 0.52, 0.19, 0.70, 0.24, 0.79, 0.37, 0.73, 0.56, 0.64, 0.70, 0.38, 0.71, 0.27, 0.57), a.c.main.round(0.14));
        a.veins();
        a.golemHead(bark);
        if (k.any("club", "spear", "staff", "bow", "bomb")) {
            double[] h = a.gear.hand(0.77, 0.66, 1.05);
            a.gear.weapon(h[0], h[1], 1.05);
            p.part(tube(0.27, 0.42, 0.105, (h[0] + 0.11) / 2, h[1] - 0.04, 0.080, h[0] - 0.10, h[1] + 0.01, 0.075), a.c.main);
            p.part(oval(h[0] - 0.005, h[1] + 0.005, 0.078, 0.072), a.c.main.round(0.06));
        } else {
            // It strikes with its fist, thrown across from its side
            double blow = k.at().blow();
            a.boulderArm(0.20, 0.15 - 0.35 * k.foot(Gait.NEAR_HIND).x() + (blow > 0 ? 0.60 : 0.05) * blow, 0.13 * k.bite(), a.c.main);
        }
        if (bark) {
            a.leaves();
        }
        if (k.has("fire")) {
            a.c.flames(0.36, 0.255, 0.11, 0.17);
        }
    }

    private void pillar(double at, Skin skin, Moment.Step s) {
        double x = at + s.x(), up = s.up(), hip = at + s.x() * 0.25, knee = at + s.x() * 0.75;
        p.fresh();
        p.part(blob(hip - 0.08, 0.66, hip + 0.08, 0.66, knee + 0.085, 0.80 - up * 0.7, knee - 0.085, 0.80 - up * 0.7), skin);
        p.part(blob(x - 0.10, 0.82 - up, x - 0.05, 0.785 - up, x + 0.07, 0.785 - up, x + 0.125, 0.86 - up, x + 0.13, 0.965 - up, x - 0.11, 0.965 - up), skin.round(0.07));
        p.sole(s.leg());
        cracks(x, 0.87 - up, 0.07, skin.shift());
    }

    /** A shoulder, a forearm and a fist raised by so much, each its own stone. */
    private void boulderArm(double sx, double hx, double up, Skin skin) {
        double arm = up * 0.5;
        p.fresh();
        p.part(tube(sx, 0.40, 0.075, (sx + hx) / 2, 0.52 - arm, 0.060), skin);
        p.part(blob(sx - 0.115, 0.36, sx - 0.07, 0.24, sx + 0.06, 0.23, sx + 0.115, 0.34, sx + 0.07, 0.45, sx - 0.07, 0.46), skin.round(0.08));
        double ex = hx + (sx - hx) * Math.min(0.45, up * 3.5);
        p.part(blob(ex - 0.085, 0.55 - arm, ex + 0.02, 0.50 - arm, ex + 0.095, 0.56 - arm, ex + 0.10, 0.70 - arm, ex - 0.09, 0.70 - arm), skin.round(0.08));
        p.part(blob(hx - 0.105, 0.74 - up, hx - 0.05, 0.68 - up, hx + 0.07, 0.68 - up, hx + 0.115, 0.76 - up, hx + 0.07, 0.85 - up, hx - 0.07, 0.85 - up), skin.round(0.08));
        cracks(ex, 0.64 - arm, 0.07, skin.shift());
        for (int i = 0; i < 3; i++) {
            p.mark(tube(hx - 0.04 + i * 0.04, 0.80 - up, 0.5 / p.n, hx - 0.04 + i * 0.04, 0.85 - up, 0.5 / p.n), c.dark.tones(), -1.5);
        }
    }

    /** What runs in the cracks of its chest: lava, sap or light; a stone golem has a rune instead. */
    private void veins() {
        double w = p.least(0.008, 0.6);
        double[][] lines = {{0.50, 0.30, 0.55, 0.40, 0.49, 0.50, 0.56, 0.63}, {0.55, 0.40, 0.65, 0.45, 0.68, 0.55, 0.64, 0.60}, {0.49, 0.50, 0.39, 0.52, 0.36, 0.61, 0.40, 0.66}, {0.55, 0.40, 0.62, 0.33, 0.70, 0.34, 0.74, 0.40},
                {0.50, 0.30, 0.41, 0.33, 0.34, 0.41, 0.30, 0.45}};
        if (k.has("fire")) {
            for (double[] l : lines) {
                p.mark(tube(l[0], l[1], w * 2.2, l[2], l[3], w * 2.4, l[4], l[5], w * 2.1, l[6], l[7], w * 1.2), Tones.of(Tones.mix(k.accent(), 0x801008, 0.55)), 0.5);
                p.mark(tube(l[0], l[1], w, l[2], l[3], w * 1.2, l[4], l[5], w, l[6], l[7], w * 0.6), Tones.of(k.accent()), 1.6);
            }
            p.mark(oval(0.535, 0.41, 0.038, 0.042), Tones.of(Tones.SPARK), 1.5);
        } else if (k.has("crystals")) {
            for (double[] l : lines) {
                p.mark(poly(l[0], l[1], l[2], l[3], l[4], l[5]), c.light.tones(), 0.4);
                p.mark(poly(l[2], l[3], l[4], l[5], l[6], l[7]), c.dark.tones(), 1);
            }
        } else if (!k.has("flower")) {
            p.mark(oval(0.55, 0.42, 0.075, 0.075), c.dark.tones(), -0.5);
            p.mark(oval(0.55, 0.42, 0.050, 0.050), c.main.tones());
            p.mark(poly(0.55, 0.375, 0.585, 0.42, 0.55, 0.465, 0.515, 0.42), c.accent.tones(), 1);
        } else {
            p.flat(oval(0.55, 0.46, 0.050, 0.065), Tones.times(k.dark(), 0.45));
            p.mark(tube(0.49, 0.46, 0.012, 0.55, 0.385, 0.012, 0.61, 0.46, 0.012, 0.55, 0.535, 0.012), c.light.tones(), 0.5);
        }
    }

    private void cracks(double x, double y, double r, int shift) {
        if (k.has("fire")) {
            double w = p.least(0.007, 0.55);
            p.mark(tube(x - r * 0.8, y - r * 0.6, w, x, y, w * 1.4, x + r * 0.2, y + r, w), Tones.of(k.accent()), 1 + shift);
            p.mark(tube(x, y, w, x + r * 0.8, y - r * 0.3, w), Tones.of(k.accent()), 1 + shift);
        } else if (k.has("crystals")) {
            p.mark(poly(x - r, y - r, x + r * 0.2, y - r * 0.8, x - r * 0.3, y + r), c.light.tones(), 0.5 + shift);
        }
    }

    private void golemHead(boolean bark) {
        double x = 0.60, y = 0.215, r = 0.105;
        p.fresh();
        p.part(blob(x - r, y + r * 0.1, x - r * 0.8, y - r * 0.85, x + r * 0.2, y - r * 1.1, x + r * 0.95, y - r * 0.6, x + r * 1.1, y + r * 0.4, x + r * 0.6, y + r * 1.0, x - r * 0.7, y + r * 0.95), c.main.round(0.08));
        p.mark(tube(x - r * 0.3, y - r * 0.28, r * 0.17, x + r * 1.0, y - r * 0.22, r * 0.15), c.dark.tones(), -0.5);
        double e = Math.max(0.017, 0.6 / p.n);
        c.eye(x + r * 0.05, y - r * 0.02, e, k.accent());
        c.eye(x + r * 0.70, y + r * 0.02, e, k.accent());
        p.mark(tube(x - r * 0.05, y + r * 0.55, 0.6 / p.n, x + r * 0.8, y + r * 0.52, 0.6 / p.n), c.dark.tones(), -1.5);
        if (bark) {
            for (int i = -1; i <= 1; i += 2) {
                p.part(tube(x + i * r * 0.45, y - r * 0.75, 0.018, x + i * r * 0.95, y - r * 1.35, 0.014, x + i * r * 0.7, y - r * 1.9, 0.007), c.main.lift(i < 0 ? 0 : -1));
            }
        } else if (k.has("crystals")) {
            shards(x - r * 0.8, x + r * 0.7, y - r * 0.55, 0.10);
        } else if (k.has("fire")) {
            c.flames(x - r * 0.05, y - r * 0.75, r * 0.95, r * 1.25);
        } else if (k.has("club")) {
            p.part(poly(x - r * 0.7, y - r * 0.6, x - r * 0.4, y - r * 1.5, x + r * 0.1, y - r * 0.85), c.dark.lift(1));
        }
        if (k.has("crown")) {
            c.crown(x, y - r, r * 0.8);
        }
    }

    /** A row of crystals, each with a lit and a dark face. */
    private void shards(double x0, double x1, double foot, double tall) {
        for (int i = 0; i < 5; i++) {
            double t = i / 4.0, x = x0 + (x1 - x0) * t, h = tall * (0.65 + 0.35 * (i % 2)), lean = (t - 0.5) * 0.12, w = Math.max(0.024, (x1 - x0) * 0.10);
            p.part(poly(x - w, foot + 0.05, x - w + lean * 0.6, foot - h * 0.7, x + lean, foot - h, x + w + lean * 0.6, foot - h * 0.6, x + w, foot + 0.05), c.light.round(0.02));
            p.part(poly(x + w * 0.1, foot + 0.05, x + lean, foot - h, x + w + lean * 0.6, foot - h * 0.6, x + w, foot + 0.05), c.main.soft().round(0.02));
        }
    }

    /** Moss and leaves on the shoulders, a flower on the head. */
    private void leaves() {
        Skin leaf = Skin.of(k.accent()).round(0.03);
        double[][] at = {{0.13, 0.27}, {0.20, 0.22}, {0.28, 0.23}, {0.36, 0.20}, {0.24, 0.29}, {0.72, 0.24}, {0.80, 0.29}, {0.50, 0.10}, {0.58, 0.075}, {0.66, 0.10}, {0.15, 0.34}};
        for (int i = 0; i < at.length; i++) {
            double r = 0.045 + 0.012 * (i % 3), sway = k.pose(0, 0.006) * (i % 2 * 2 - 1);
            p.part(blob(at[i][0] - r + sway, at[i][1] + r * 0.4, at[i][0] + sway, at[i][1] - r * 0.75, at[i][0] + r + sway, at[i][1] + r * 0.35, at[i][0], at[i][1] + r * 0.7), leaf.lift(-(i % 2)));
        }
        double fx = 0.28, fy = 0.17, r = p.least(0.022, 0.9);
        for (int i = 0; i < 5; i++) {
            double a = 2 * Math.PI * i / 5 - 1.57;
            p.flat(oval(fx + Math.cos(a) * r * 1.4, fy + Math.sin(a) * r * 1.4, r, r), i % 2 == 0 ? 0xF8D0E0 : 0xF0A8C8);
        }
        p.flat(oval(fx, fy, r * 0.8, r * 0.8), Tones.GOLD);
    }
}
