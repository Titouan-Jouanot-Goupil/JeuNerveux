package com.example.app.creature;

import com.example.app.paint.Grain;
import com.example.app.paint.Plate;
import com.example.app.paint.Skin;
import com.example.app.paint.Tones;

import static com.example.app.paint.Shapes.blob;
import static com.example.app.paint.Shapes.oval;
import static com.example.app.paint.Shapes.poly;
import static com.example.app.paint.Shapes.tube;

/** Spiders and scorpions. */
final class Crawlers {

    private final Plate p;
    private final Look k;
    private final Coat c;

    private Crawlers(Plate p, Look k) {
        this.p = p;
        this.k = k;
        c = new Coat(p, k, Grain.NONE);
    }

    // ---------------------------------------------------------------- spiders

    static void spider(Plate p, Look k) {
        Crawlers a = new Crawlers(p, k);
        double y = 0.68;
        if (p.n >= 44) {
            // On a small spider the far legs would only be a tangle
            a.spiderLegs(y, 0.05, a.c.dark.far());
        }
        a.spiderLegs(y, 0, a.c.dark.lift(1));
        a.abdomen(y);
        a.spiderHead(y);
        if (k.has("glow")) {
            p.shine(k.accent());
        }
    }

    /** Four legs from under the body: up to a knee higher than its back, down to a thin foot, a pale band at each joint. */
    private void spiderLegs(double y, double in, Skin skin) {
        double w = p.least(0.018, 0.75);
        double[][] legs = {{0.14, 0.26, 0.07}, {0.31, 0.35, 0.25}, {0.73, 0.35, 0.79}, {0.86, 0.27, 0.93}};
        for (int i = 0; i < 4; i++) {
            boolean first = i % 2 == 0 ^ in > 0;
            // It strikes with its front legs in the air
            Moment.Step f = i == 3 && k.bite() > 0 ? new Moment.Step(-0.03 * k.bite(), 0.24 * k.bite()) : k.foot(first ? Gait.NEAR_HIND : Gait.FAR_HIND);
            double s = f.x() + (first ? 0.018 : -0.018), up = f.up(), way = i < 2 ? in : -in;
            double knee = legs[i][0] + way + s * 0.6, high = y - legs[i][1] - in * 0.6 - up * 0.3, foot = legs[i][2] + way * 1.6 + s;
            p.fresh();
            p.part(tube(0.50 + i * 0.03, y - 0.02, w * 1.2, (0.50 + knee) / 2, high + 0.045, w, knee, high + 0.02, w * 1.1, (knee + foot) / 2 + (i < 2 ? -0.02 : 0.02), (high + 0.95) / 2 - up * 0.4, w * 0.8, foot, 0.945 - in * 0.4 - up, p.least(w * 0.5, 0.5)), skin.round(0.03));
            p.sole(f.leg());
            p.mark(oval(knee, high + 0.02, w * 1.7, w * 1.5), c.light.tones(), skin.shift());
        }
    }

    private void abdomen(double y) {
        if (k.has("crystals")) {
            for (int i = 0; i < 5; i++) {
                double x = 0.16 + i * 0.075, h = 0.15 + 0.07 * (i % 2) + (i == 2 ? 0.04 : 0), lean = (i - 2) * 0.03, foot = y - 0.07;
                p.part(poly(x - 0.035, foot, x - 0.04 + lean, foot - h * 0.7, x + lean * 1.4, foot - h, x + 0.035 + lean, foot - h * 0.6, x + 0.035, foot), c.light.round(0.02));
                p.part(poly(x - 0.035, foot, x - 0.04 + lean, foot - h * 0.7, x + lean * 1.4, foot - h, x, foot), c.accent.soft().round(0.02));
            }
        }
        p.fresh();
        p.part(blob(0.10, y - 0.01, 0.14, y - 0.14, 0.28, y - 0.20, 0.43, y - 0.16, 0.52, y - 0.02, 0.43, y + 0.11, 0.27, y + 0.15, 0.14, y + 0.10), c.main.grain(Grain.FUR).round(0.16));
        p.mark(tube(0.17, y - 0.10, 0.010, 0.29, y - 0.15, 0.012, 0.43, y - 0.09, 0.010), c.light.tones(), -0.3);
        if (k.has("venom")) {
            // The sign of the poisonous ones: an hourglass
            p.mark(poly(0.245, y - 0.12, 0.355, y - 0.12, 0.315, y - 0.03, 0.355, y + 0.06, 0.245, y + 0.06, 0.285, y - 0.03), c.accent.tones(), 0.4);
        }
        for (int i = 0; i < 3; i++) {
            p.mark(oval(0.175 + i * 0.012, y - 0.05 + i * 0.05, p.least(0.016, 0.6), p.least(0.013, 0.5)), k.has("glow") ? c.accent.tones() : c.light.tones());
            p.mark(oval(0.435 - i * 0.012, y - 0.05 + i * 0.05, p.least(0.016, 0.6), p.least(0.013, 0.5)), k.has("glow") ? c.accent.tones() : c.light.tones());
        }
        p.part(poly(0.115, y + 0.03, 0.065, y + 0.08, 0.145, y + 0.08), c.dark);
    }

    private void spiderHead(double y) {
        p.fresh();
        p.part(blob(0.50, y, 0.54, y - 0.12, 0.66, y - 0.14, 0.78, y - 0.06, 0.79, y + 0.05, 0.66, y + 0.10, 0.54, y + 0.08), c.dark.lift(1).grain(Grain.FUR));
        for (int i = 0; i < 2; i++) {
            p.part(tube(0.75 - i * 0.05, y + 0.05, 0.026, 0.785 - i * 0.05, y + 0.12, 0.020), c.dark.lift(1));
            p.part(poly(0.77 - i * 0.05, y + 0.12, 0.805 - i * 0.05, y + 0.12, 0.775 - i * 0.05, y + 0.20), Skin.of(Tones.BONE).round(0.02));
        }
        double r = p.least(0.018, 0.55);
        double[][] eyes = {{0.725, -0.035, 1.35}, {0.665, -0.05, 1.1}, {0.77, -0.01, 0.9}, {0.70, -0.085, 0.8}, {0.64, -0.095, 0.7}};
        for (double[] e : eyes) {
            p.flat(oval(e[0], y + e[1], r * e[2], r * e[2]), k.accent());
        }
        p.square(0.72, y - 0.045, Tones.WHITE);
        if (k.has("crown")) {
            c.crown(0.645, y - 0.115, 0.07);
        }
    }

    // ---------------------------------------------------------------- scorpions

    static void scorpion(Plate p, Look k) {
        Crawlers a = new Crawlers(p, k);
        double y = 0.80;
        a.claw(0.80, y - 0.13, a.c.main.far(), -0.02);
        a.scorpionLegs(y, true);
        a.sting(y);
        p.fresh();
        for (int i = 0; i < 5; i++) {
            double x = 0.26 + i * 0.075;
            p.part(oval(x, y - 0.01 * Math.sin(i), 0.072, 0.075 + 0.012 * Math.sin(i * 0.8)), a.c.main.lift(i % 2 == 0 ? 0 : -1).round(0.06));
        }
        p.mark(tube(0.24, y - 0.045, p.least(0.010, 0.5), 0.42, y - 0.055, p.least(0.012, 0.5), 0.58, y - 0.05, p.least(0.010, 0.5)), a.c.light.tones(), 0.5);
        p.part(blob(0.55, y - 0.06, 0.64, y - 0.09, 0.73, y - 0.05, 0.75, y + 0.03, 0.65, y + 0.07, 0.56, y + 0.05), a.c.main);
        p.part(tube(0.74, y + 0.03, 0.016, 0.78, y + 0.05, 0.012), a.c.dark);
        a.c.eye(0.70, y - 0.035, Math.max(0.016, 0.5 / p.n), Tones.BLACK);
        a.scorpionLegs(y, false);
        a.claw(0.80, y - 0.03, a.c.main, 0);
    }

    private void scorpionLegs(double y, boolean far) {
        double w = p.least(0.015, 0.65);
        for (int i = 0; i < 4; i++) {
            boolean first = i % 2 == 0 ^ far;
            Moment.Step f = k.foot(first ? Gait.NEAR_HIND : Gait.FAR_HIND);
            double x = 0.33 + i * 0.075, foot = x - 0.10 + i * 0.05 + f.x() + (first ? 0.02 : -0.02);
            p.part(tube(x, y + 0.02, w * 1.3, (x + foot) / 2 - 0.01, y - (far ? 0.02 : -0.005) - f.up() * 0.5, w, foot, 0.95 - (far ? 0.015 : 0) - f.up(), w * 0.7), far ? c.dark.far() : c.dark.lift(1).round(0.02));
            p.sole(f.leg());
        }
    }

    /** The tail over the back, bead after bead, and its sting. */
    private void sting(double y) {
        // It strikes over its own head: the farther a bead is along the tail, the farther it goes
        double blow = k.at().blow(), s = blow == 0 ? k.pose(0, 0.02) : 0;
        double[][] beads = {{0.17, y - 0.03, 0.062}, {0.09, y - 0.13, 0.058}, {0.065, y - 0.25, 0.054}, {0.10, y - 0.37, 0.050}, {0.19, y - 0.455, 0.047}, {0.30, y - 0.475, 0.046}};
        double x = 0.40 + 0.19 * blow, top = y - 0.45 + s * 1.5 + 0.06 * blow;
        for (int i = 0; i < beads.length; i++) {
            double far = i * i / 25.0;
            beads[i][0] += 0.16 * far * blow;
            beads[i][1] += s * i / 4 + 0.02 * far * blow;
        }
        if (blow > 0) {
            // Stretched, it shows what holds its beads together
            p.part(tube(beads[3][0], beads[3][1], 0.040, beads[4][0], beads[4][1], 0.040, beads[5][0], beads[5][1], 0.040, x, top, 0.036), c.main.lift(-1).round(0.05));
        }
        for (int i = 0; i < beads.length; i++) {
            p.part(oval(beads[i][0], beads[i][1], beads[i][2], beads[i][2]), c.main.lift(i % 2 == 0 ? 0 : -1).round(0.05));
        }
        p.part(oval(x, top, 0.055, 0.050), c.accent.round(0.05));
        p.part(tube(x + 0.03, top + 0.01, 0.022, x + 0.09, top + 0.045, 0.014, x + 0.105, top + 0.12, 0.005), k.has("glow_eyes") ? c.accent.lift(1) : c.dark);
        if (k.has("venom")) {
            p.square(x + 0.105, top + 0.16, Tones.mix(k.accent(), 0xA0F040, 0.4));
        }
    }

    private void claw(double x, double y, Skin skin, double off) {
        double open = k.at().blow() < 0 ? 0.045 : k.pose(0.02, 0.0);
        p.part(tube(0.68, 0.79, 0.026, x - 0.06, y + 0.055 + off, 0.024, x, y, 0.030), skin);
        p.fresh();
        p.part(blob(x - 0.05, y + 0.01, x, y - 0.075, x + 0.09, y - 0.085 - open, x + 0.175, y - 0.045 - open, x + 0.09, y - 0.020, x + 0.07, y + 0.02), skin);
        p.part(tube(x + 0.01, y + 0.015, 0.032, x + 0.09, y + 0.035 + open, 0.022, x + 0.165, y - 0.005 + open, 0.008), skin);
        p.mark(tube(x - 0.01, y - 0.045, 0.5 / p.n, x + 0.08, y - 0.062 - open, 0.5 / p.n), c.light.tones(), 0.5);
    }
}
