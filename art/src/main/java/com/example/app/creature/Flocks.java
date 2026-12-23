package com.example.app.creature;

import static com.example.app.paint.Shapes.blob;
import static com.example.app.paint.Shapes.oval;
import static com.example.app.paint.Shapes.poly;
import static com.example.app.paint.Shapes.tube;
import com.example.app.paint.Grain;
import com.example.app.paint.Plate;
import com.example.app.paint.Skin;
import com.example.app.paint.Tones;

import java.awt.image.BufferedImage;

/**
 * Birds that travel together, seen from the side: in the air through a whole wing beat, on the ground in a few poses. The body plan
 * names the bird: "finch", "raven", "crane" or "albatross"; the colours are its body, its belly, its wings and its beak.
 */
public final class Flocks {

    /** What a bird does on the ground. */
    public enum Pose { STAND, PECK, HOP, FLAP }

    private static final int LEG = 0x6A4A30, PINK = 0xD8A898;

    private final Plate p;
    private final Look k;
    private final Coat c;
    private final Wings wings;
    /** Its long feathers: a raven's black shines blue, or nothing of it could be told apart. */
    private final Skin flight;

    private Flocks(int squares, Look k) {
        this.k = k;
        p = new Plate(squares, null);
        c = new Coat(p, k, Grain.FEATHERS);
        wings = new Wings(p);
        flight = (raven() ? c.dark.colour(Tones.mix(k.dark(), 0x5A5E96, 0.42)) : c.dark).lift(1);
    }

    /** One of the pictures of a wing beat of so many; the one after the last is the glide. */
    public static BufferedImage flying(Look k, int squares, int frame, int frames) {
        Flocks f = new Flocks(squares, k);
        Beat beat = Beat.at(frame, frames);
        double y = 0.53 + 0.018 * beat.heave();
        switch (k.body()) {
            case "crane" -> f.crane(beat, y);
            case "albatross" -> f.albatross(beat, y);
            default -> f.songbird(beat, y);
        }
        return f.p.image();
    }

    public static BufferedImage standing(Look k, int squares, Pose pose) {
        Flocks f = new Flocks(squares, k);
        double up = pose == Pose.HOP ? 0.09 : 0;
        switch (k.body()) {
            case "crane" -> f.craneStanding(pose, up);
            case "albatross" -> f.albatrossStanding(pose, up);
            default -> f.songbirdStanding(pose, up);
        }
        return f.p.image();
    }

    private boolean raven() {
        return k.body().equals("raven");
    }

    // ---------------------------------------------------------------- finches and ravens

    private void songbird(Beat b, double y) {
        double size = raven() ? 0.48 : 0.43;
        wings.feathered(0.55, y - 0.05, b.far(), size * 0.92, flight.far(), flight.far());
        double s = 0.012 * b.wave(0.2);
        for (int i = 0; i < 3; i++) {
            p.part(tube(0.32, y + 0.01, 0.035, 0.20, y - 0.005 + i * 0.018 + s, 0.030, raven() ? 0.05 + 0.03 * Math.abs(i - 1) : 0.08, y - 0.045 + i * 0.05 + s, 0.020), i == 1 ? flight : flight.far());
        }
        p.fresh();
        p.part(blob(0.24, y + 0.005, 0.36, y - 0.085, 0.56, y - 0.105, 0.72, y - 0.085, 0.78, y, 0.66, y + 0.085, 0.46, y + 0.105, 0.32, y + 0.065), c.main);
        p.mark(blob(0.34, y + 0.065, 0.56, y + 0.025, 0.80, y + 0.005, 0.72, y + 0.12, 0.44, y + 0.16), c.light.tones(), 0.6);
        songbirdHead(0.775, y - 0.055, raven() ? 0.088 : 0.105, 0);
        wings.feathered(0.51, y - 0.025, b.near(), size, flight, raven() ? c.main.lift(1) : c.main);
    }

    private void songbirdHead(double x, double y, double r, double down) {
        p.fresh();
        p.part(oval(x, y, r, r * 0.94), c.main);
        double bx = x + r * 0.75, by = y + r * (0.10 + down);
        if (raven()) {
            // A strong beak, and the shaggy throat of its kind
            p.part(blob(x - r * 0.3, y + r * 0.6, x + r * 0.6, y + r * 0.5, x + r * 0.35, y + r * 1.35, x - r * 0.25, y + r * 1.45), c.light.grain(Grain.LOCKS).fringe(1));
            p.part(blob(bx, by - r * 0.42, bx + r * 0.75, by - r * 0.30 + r * down, bx + r * 1.35, by + r * (0.22 + down), bx + r * 0.7, by + r * (0.28 + down), bx, by + r * 0.35), Skin.of(0x3C3640).round(0.04));
            p.mark(tube(bx, by + r * 0.05, 0.4 / p.n, bx + r * 1.1, by + r * (0.12 + down), 0.4 / p.n), c.accent.tones(), 1);
        } else {
            p.mark(oval(x + r * 0.35, y + r * 0.55, r * 0.75, r * 0.5), c.light.tones(), 0.6);
            p.mark(tube(x + r * 0.1, y - r * 0.10, r * 0.20, x + r, y + r * 0.05, r * 0.16), c.dark.tones(), 0);
            p.part(poly(bx, by - r * 0.38, bx + r * 0.95, by + r * (0.10 + down), bx, by + r * 0.42), c.accent.round(0.04));
        }
        c.eye(x + r * 0.30, y - r * 0.18, Math.max(0.018, 0.5 / p.n), k.accent());
        if (raven()) {
            p.square(x + r * 0.30, y - r * 0.18, k.accent());
        }
    }

    private void songbirdStanding(Pose pose, double up) {
        double y = 0.63 - up, foot = 0.965 - up;
        leg(0.44, y + 0.16, foot, 0.022, Skin.of(raven() ? 0x4A424C : LEG).far());
        leg(0.56, y + 0.16, foot, 0.022, Skin.of(raven() ? 0x4A424C : LEG));
        double tip = pose == Pose.HOP ? -0.05 : 0;
        for (int i = 0; i < 2; i++) {
            p.part(tube(0.28, y + 0.03, 0.055, 0.16, y + 0.05 + tip + i * 0.02, 0.045, 0.045, y + 0.055 + tip * 2 + i * 0.045, 0.030), i == 0 ? flight.far() : flight);
        }
        if (pose == Pose.FLAP) {
            wings.feathered(0.52, y - 0.06, new Beat(0.95, 0, 1, 0), 0.40, flight.far(), flight.far());
        }
        p.fresh();
        p.part(blob(0.18, y + 0.03, 0.30, y - 0.12, 0.52, y - 0.20, 0.72, y - 0.17, 0.80, y - 0.02, 0.70, y + 0.15, 0.50, y + 0.20, 0.30, y + 0.14), c.main.round(0.18));
        p.mark(blob(0.42, y + 0.12, 0.62, y, 0.84, y - 0.10, 0.84, y + 0.14, 0.60, y + 0.26, 0.40, y + 0.24), c.light.tones(), 0.6);
        boolean peck = pose == Pose.PECK;
        double r = raven() ? 0.150 : 0.175, hx = peck ? 0.80 : 0.70, hy = peck ? foot - 0.21 : y - 0.215;
        if (peck) {
            p.part(tube(0.64, y - 0.04, 0.14, hx - 0.03, hy - 0.02, r * 0.85), c.main.soft());
        }
        songbirdHead(hx, hy, r, peck ? 0.45 : 0);
        if (pose == Pose.FLAP) {
            wings.feathered(0.42, y - 0.03, new Beat(0.70, 0, 1, 0), 0.42, flight, raven() ? c.main.lift(1) : c.main);
        } else {
            foldedWing(0.24, y - 0.09, 0.40, 0.21, raven() ? c.main.lift(1) : c.main);
        }
    }

    /** A wing at rest along the body: short feathers at the shoulder, long ones to the tail. */
    private void foldedWing(double x, double y, double wide, double tall, Skin cover) {
        p.fresh();
        for (int i = 0; i < 4; i++) {
            double drop = tall * (0.92 - 0.20 * i);
            p.part(tube(x + wide * 0.75, y + drop * 0.62, tall * 0.16, x + wide * 0.35, y + drop * 0.95, tall * 0.15, x - wide * (0.02 + 0.10 * i), y + drop * 1.05, p.least(tall * 0.07, 0.6)), flight.lift(-(i % 2)).round(0.04));
        }
        p.part(blob(x + wide * 0.30, y + tall * 0.22, x + wide * 0.70, y - tall * 0.02, x + wide, y + tall * 0.28, x + wide * 0.90, y + tall * 0.66, x + wide * 0.50, y + tall * 0.70), cover);
        if (k.body().equals("finch")) {
            p.mark(tube(x + wide * 0.28, y + tall * 0.42, 0.6 / p.n, x + wide * 0.62, y + tall * 0.72, 0.6 / p.n), c.light.tones(), 1);
        }
    }

    /** A thin leg with three toes. */
    private void leg(double x, double top, double foot, double thick, Skin skin) {
        double r = p.least(thick, 0.6);
        p.part(tube(x, top, r, x + 0.01, (top + foot) / 2, r, x, foot - r, r), skin.round(0.02));
        p.part(tube(x - 0.05, foot, r * 0.8, x + 0.085, foot, r * 0.8), skin.round(0.02));
    }

    // ---------------------------------------------------------------- cranes

    private void crane(Beat b, double y) {
        Skin white = c.main, ink = c.dark;
        wings.feathered(0.52, y - 0.04, b.far(), 0.43, ink.far(), white.far());
        double s = 0.012 * b.wave(0.25), thin = p.least(0.010, 0.6);
        for (int i = 0; i < 2; i++) {
            p.part(tube(0.33, y + 0.025, 0.022, 0.18, y + 0.035 + i * 0.02 + s * 0.5, thin, 0.03, y + 0.045 + i * 0.028 + s, thin), Skin.of(0x4A4248).lift(i - 1).round(0.02));
        }
        // The long dark plumes that hide its tail
        p.part(blob(0.40, y - 0.05, 0.28, y - 0.045 + s, 0.17, y + 0.015 + s, 0.27, y + 0.045, 0.40, y + 0.05), ink);
        double hx = 0.865, hy = y - 0.045 - s * 0.5;
        p.fresh();
        p.part(tube(0.60, y - 0.01, 0.060, 0.70, y - 0.015, 0.032, 0.79, y - 0.025, 0.026, hx, hy, 0.028), white.soft());
        p.mark(tube(0.72, y + 0.01, 0.018, 0.80, y + 0.002, 0.014, hx - 0.02, hy + 0.028, 0.012), ink.tones(), 1);
        p.part(blob(0.31, y, 0.42, y - 0.075, 0.57, y - 0.075, 0.68, y - 0.020, 0.62, y + 0.05, 0.46, y + 0.075), white);
        craneHead(hx, hy, 0.036, 0);
        wings.feathered(0.50, y - 0.02, b.near(), 0.46, ink, white);
    }

    /** `down`: 0 looking ahead, 1 with its beak to the ground. */
    private void craneHead(double x, double y, double r, double down) {
        p.fresh();
        double ex = x + r * (2.9 - 2.1 * down), ey = y + r * (0.25 + 2.9 * down);
        p.part(tube(x + r * 0.5, y + r * 0.1, r * 0.55, ex, ey, p.least(r * 0.15, 0.55)), Skin.of(0xE0B030).round(0.03));
        p.part(oval(x, y, r * 1.15, r), c.main);
        p.mark(blob(x - r * 1.3, y - r * 1.2, x + r * 1.0, y - r * 1.2, x + r * 0.7, y - r * 0.30, x - r * 1.0, y - r * 0.20), c.accent.tones(), 0.5);
        p.square(x + r * 0.35, y + r * 0.05, Tones.BLACK);
    }

    private void craneStanding(Pose pose, double up) {
        double y = 0.50 - up, foot = 0.965 - up, thin = p.least(0.013, 0.6);
        Skin shin = Skin.of(0x5A5058);
        leg(0.47, y + 0.08, foot, thin, shin.far());
        if (pose == Pose.HOP) {
            // One leg folded under it: a crane dances
            p.part(tube(0.40, y + 0.08, thin, 0.50, y + 0.22, thin, 0.36, y + 0.27, thin), shin.round(0.02));
        } else {
            leg(0.39, y + 0.08, foot, thin, shin);
        }
        if (pose == Pose.FLAP) {
            wings.feathered(0.48, y - 0.05, new Beat(0.95, 0, 1, 0), 0.42, c.dark.far(), c.main.far());
        }
        p.part(blob(0.32, y - 0.02, 0.17, y - 0.03, 0.05, y + 0.09, 0.09, y + 0.16, 0.22, y + 0.12, 0.34, y + 0.08), c.dark.grain(Grain.LOCKS).fringe(2));
        boolean peck = pose == Pose.PECK;
        double[] neck = peck ? new double[]{0.56, y - 0.01, 0.065, 0.71, y - 0.03, 0.036, 0.79, y + 0.12, 0.029, 0.775, foot - 0.17, 0.028}
                : new double[]{0.56, y - 0.02, 0.065, 0.655, y - 0.09, 0.040, 0.625, y - 0.22, 0.030, 0.670, y - 0.345, 0.030};
        p.fresh();
        p.part(tube(neck), c.main.soft());
        p.mark(tube(neck[3] + 0.03, neck[4], 0.018, neck[6] + 0.02, neck[7], 0.018, neck[9] + 0.015, neck[10], 0.016), c.dark.tones(), 1);
        p.part(blob(0.19, y + 0.02, 0.32, y - 0.10, 0.50, y - 0.11, 0.63, y - 0.045, 0.61, y + 0.06, 0.46, y + 0.115, 0.30, y + 0.105), c.main);
        craneHead(neck[9] + 0.005, neck[10], 0.044, peck ? 1 : 0);
        if (pose == Pose.FLAP) {
            wings.feathered(0.43, y - 0.03, new Beat(0.70, 0, 1, 0), 0.46, c.dark, c.main);
        } else {
            p.fresh();
            p.part(blob(0.14, y + 0.045, 0.30, y - 0.075, 0.48, y - 0.075, 0.54, y, 0.40, y + 0.065, 0.24, y + 0.095), c.main.lift(-1));
        }
    }

    // ---------------------------------------------------------------- albatrosses

    private void albatross(Beat b, double y) {
        wings.narrow(0.54, y - 0.035, b.far(), 0.46, 0.085, c.dark.far(), c.dark.lift(-1));
        double s = 0.008 * b.wave(0.2);
        p.part(blob(0.34, y - 0.03, 0.17, y - 0.035 + s, 0.13, y + 0.005 + s, 0.18, y + 0.035 + s, 0.34, y + 0.04), c.main);
        p.mark(oval(0.14, y + s, 0.045, 0.06), c.dark.tones());
        p.fresh();
        p.part(blob(0.26, y + 0.005, 0.38, y - 0.065, 0.56, y - 0.080, 0.70, y - 0.070, 0.76, y - 0.015, 0.66, y + 0.055, 0.48, y + 0.075, 0.34, y + 0.055), c.main);
        p.mark(blob(0.34, y + 0.06, 0.54, y + 0.03, 0.74, y + 0.01, 0.60, y + 0.12, 0.40, y + 0.12), c.light.tones(), -0.6);
        albatrossHead(0.770, y - 0.045, 0.062, 0);
        wings.narrow(0.50, y - 0.015, b.near(), 0.49, 0.095, c.dark, c.dark.lift(1));
    }

    private void albatrossHead(double x, double y, double r, double down) {
        p.fresh();
        double bx = x + r * 0.7, by = y + r * 0.15, ex = bx + r * (1.9 - 0.9 * down), ey = by + r * (0.15 + 1.6 * down);
        p.part(tube(bx, by, r * 0.42, (bx + ex) / 2, (by + ey) / 2, r * 0.34, ex, ey, r * 0.32, ex + r * 0.05, ey + r * 0.45, p.least(r * 0.14, 0.5)), c.accent.round(0.04));
        p.mark(oval(ex + r * 0.1, ey + r * 0.35, r * 0.40, r * 0.35), Tones.of(0xD88050));
        p.part(oval(x, y, r * 1.08, r), c.main);
        // A dark brow over the eye gives it its stern look
        p.mark(tube(x + r * 0.05, y - r * 0.45, p.least(r * 0.16, 0.6), x + r * 0.75, y - r * 0.25, p.least(r * 0.14, 0.5)), c.dark.tones(), 0.4);
        c.eye(x + r * 0.42, y - r * 0.05, Math.max(0.012, 0.5 / p.n), 0x2A1810);
    }

    private void albatrossStanding(Pose pose, double up) {
        double y = 0.63 - up, foot = 0.960 - up;
        for (int i = 0; i < 2; i++) {
            double x = 0.42 + i * 0.13;
            Skin web = Skin.of(PINK).lift(i - 1);
            p.part(tube(x, y + 0.14, 0.024, x, foot - 0.02, 0.020), web);
            p.part(poly(x - 0.03, foot - 0.03, x + 0.03, foot - 0.03, x + 0.12, foot + 0.012, x - 0.03, foot + 0.012), web.round(0.02));
        }
        if (pose == Pose.FLAP) {
            wings.narrow(0.50, y - 0.10, new Beat(0.95, 0, 1, 0), 0.46, 0.12, c.dark.far(), c.dark.lift(-1));
        }
        p.part(blob(0.26, y - 0.02, 0.08, y + 0.01, 0.05, y + 0.06, 0.14, y + 0.10, 0.30, y + 0.10), c.dark);
        boolean peck = pose == Pose.PECK;
        double hx = peck ? 0.785 : 0.730, hy = peck ? foot - 0.225 : y - 0.300;
        p.fresh();
        p.part(tube(0.60, y - 0.04, 0.130, peck ? 0.74 : 0.69, y - (peck ? 0.05 : 0.17), 0.085, hx - 0.01, hy + 0.01, 0.085), c.main.soft());
        p.part(blob(0.17, y + 0.02, 0.32, y - 0.12, 0.54, y - 0.16, 0.71, y - 0.11, 0.75, y + 0.02, 0.62, y + 0.15, 0.44, y + 0.18, 0.27, y + 0.13), c.main.round(0.16));
        albatrossHead(hx, hy, 0.105, peck ? 1 : 0);
        if (pose == Pose.FLAP) {
            wings.narrow(0.42, y - 0.06, new Beat(0.72, 0, 1, 0), 0.60, 0.13, c.dark, c.dark.lift(1));
        } else {
            foldedWing(0.16, y - 0.09, 0.44, 0.17, c.dark.lift(1));
        }
    }
}
