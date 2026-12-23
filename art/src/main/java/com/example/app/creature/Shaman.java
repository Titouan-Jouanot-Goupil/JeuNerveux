package com.example.app.creature;

import static com.example.app.paint.Shapes.along;
import static com.example.app.paint.Shapes.blob;
import static com.example.app.paint.Shapes.oval;
import static com.example.app.paint.Shapes.poly;
import static com.example.app.paint.Shapes.tube;
import com.example.app.paint.Grain;
import com.example.app.paint.Plate;
import com.example.app.paint.Skin;
import com.example.app.paint.Tones;

import java.awt.image.BufferedImage;
import java.util.Set;

/** The shaman: a teal robe under a collar of fur, a hood with antlers and red feathers, a staff that holds a blue light. */
public final class Shaman {


    private static final int ROBE = 0x2F7E78, SASH = 0xD9732B, FUR = 0xD8CBB0, HOOD = 0x6A4630, LIGHT = 0x6FD8FF, FEATHER = 0xC8352E, HIDE = 0x7A5438;

    private final Plate p;
    private final Coat c;
    private final Skin robe = Skin.of(ROBE).grain(Grain.CLOTH), hand = Skin.of(0xC98E62), bone = Skin.of(Tones.BONE).round(0.03), wood = Skin.of(Tones.WOOD).grain(Grain.BARK).round(0.03);
    /** How far a foot swings under the robe, and how many rounds of steps a second at the usual speed: those of someone who jogs. */
    private static final double REACH = 0.150, ROUNDS = 2.1;

    private final Moment at;
    /** How far the staff is thrust forward, from 0 to 1; how far the hem and the arms sway. */
    private final double thrust, sway;
    /** Where the legs come out of the hips: side by side at a run. */
    private final double farHip, nearHip;
    /** How far the legs push the hem forward and back, and how much of it lifts. */
    private final double front, back, raised;

    private Shaman(Plate p, Look k) {
        this.p = p;
        c = new Coat(p, k, Grain.CLOTH);
        at = k.at();
        thrust = at.bite();
        sway = at.going() ? 0.02 * at.wave(0.10) : -0.03 * thrust + 0.008 * (thrust > 0 ? 0 : at.part());
        farHip = at.going() ? 0.515 : 0.555 + 0.05 * thrust;
        nearHip = at.going() ? 0.475 : 0.425 - 0.05 * thrust;
        double far = at.foot(Gait.FAR_HIND).x(), near = at.foot(Gait.NEAR_HIND).x();
        front = 0.40 * Math.max(far, near);
        back = -0.40 * Math.min(far, near);
        raised = at.going() ? 0.030 : 0;
    }

    /** The shaman's pictures: like a creature's, from the size on screen and the way covered in a second, in that size. */
    public static Moves moves(double speed, int px) {
        return Moves.jogging(Gait.level(REACH, speed, ROUNDS), speed, px, squares -> at -> plate(squares, at));
    }

    /** Facing right, on squares x squares. */
    public static BufferedImage draw(int squares, Moment at) {
        return plate(squares, at).image();
    }

    static Plate plate(int squares, Moment at) {
        Look k = new Look("biped", ROBE, FUR, HOOD, LIGHT, Set.of(), at, 1);
        Shaman s = new Shaman(new Plate(squares, Bend.of(k, squares)), k);
        s.antler(0.590, 0.190, 1);
        s.leg(s.farHip, at.foot(Gait.FAR_HIND), true);
        s.leg(s.nearHip, at.foot(Gait.NEAR_HIND), false);
        s.farArm();
        s.robe();
        s.belt();
        s.collar();
        s.head();
        s.staff();
        s.nearArm();
        return s.p;
    }

    // ---------------------------------------------------------------- the body

    /** A boot, and at a run the leg that comes out from under the robe. */
    private void leg(double hip, Moment.Step step, boolean far) {
        double x = hip + step.x(), up = step.up();
        Skin hide = Skin.of(HIDE).grain(Grain.HIDE), cloth = Skin.of(0x5A4A3C).grain(Grain.CLOTH);
        if (at.going()) {
            p.part(tube(hip, 0.72, 0.050, (hip + x) / 2 + 0.20 * up, 0.80 - up / 2, 0.045, x, 0.88 - up, 0.040), far ? cloth.far() : cloth);
        }
        p.part(blob(x - 0.045, 0.86 - up, x + 0.045, 0.86 - up, x + 0.10, 0.925 - up, x + 0.095, 0.965 - up, x - 0.05, 0.965 - up), far ? hide.far() : hide);
        p.sole(step.leg());
        p.mark(tube(x - 0.05, 0.885 - up, 0.012, x + 0.05, 0.885 - up, 0.012), Tones.of(FUR), far ? -1 : 0);
    }

    private void robe() {
        double s = sway, f = s + front, b = s + back, up = raised;
        p.fresh();
        p.part(blob(0.375, 0.445, 0.47, 0.405, 0.60, 0.42, 0.645, 0.50, 0.66, 0.64, 0.705 + f, 0.86 - up, 0.66 + f, 0.905 - up, 0.50, 0.925 - up, 0.335 - b, 0.91 - up, 0.275 - b, 0.87 - up, 0.335, 0.62), robe);
        // The robe is open in front, over a lighter tunic
        p.mark(blob(0.565, 0.44, 0.615, 0.45, 0.60, 0.66, 0.635 + f, 0.93 - up, 0.545 + f, 0.93 - up, 0.565, 0.66), Tones.of(0x57A89C), 0.3);
        p.mark(tube(0.565, 0.44, 0.45 / p.n, 0.562, 0.66, 0.45 / p.n, 0.545 + f, 0.92 - up, 0.45 / p.n), robe.tones(), -2);
        // A band with teeth along the hem
        p.mark(tube(0.25 - b, 0.875 - up, 0.021, 0.48, 0.90 - up, 0.021, 0.73 + f, 0.865 - up, 0.021), Tones.of(0xE8C878));
        for (int i = 0; i < 9; i++) {
            double x = 0.30 - b + i * (0.05 + (f + b) * 0.11), y = 0.880 - up + 0.018 * Math.sin(Math.PI * i / 8);
            p.mark(poly(x - 0.016, y + 0.018, x, y - 0.014, x + 0.016, y + 0.018), Tones.of(0x9A3428));
        }
    }

    private void belt() {
        p.mark(tube(0.31, 0.635, 0.026, 0.48, 0.655, 0.026, 0.68, 0.635, 0.026), Tones.of(SASH));
        p.mark(tube(0.31, 0.612, 0.4 / p.n, 0.48, 0.632, 0.4 / p.n, 0.68, 0.612, 0.4 / p.n), Tones.of(Tones.GOLD), 0.5);
        p.fresh();
        p.part(blob(0.555, 0.65, 0.60, 0.65, 0.615 + sway, 0.79, 0.565 + sway, 0.80), Skin.of(SASH).grain(Grain.CLOTH).fringe(1));
        p.part(oval(0.578, 0.65, 0.026, 0.024), Skin.of(Tones.GOLD).round(0.03));
        // A pouch of herbs on the hip
        p.part(blob(0.375, 0.665, 0.45, 0.665, 0.468, 0.735, 0.415, 0.765, 0.360, 0.735), Skin.of(0x8A5E38).grain(Grain.HIDE));
        p.mark(tube(0.365, 0.695, 0.5 / p.n, 0.46, 0.695, 0.5 / p.n), Tones.of(0x4A301C));
        p.square(0.40, 0.655, 0x7FB04A);
        p.square(0.425, 0.645, 0x9CCB5A);
    }

    private void collar() {
        p.fresh();
        p.part(blob(0.325, 0.47, 0.37, 0.395, 0.50, 0.375, 0.635, 0.395, 0.68, 0.46, 0.60, 0.495, 0.48, 0.505, 0.38, 0.505), Skin.of(FUR).grain(Grain.LOCKS).fringe(2));
        // Teeth and a blue stone on a string
        double[] string = {0.46, 0.51, 0.4 / p.n, 0.555, 0.565, 0.4 / p.n, 0.645, 0.505, 0.4 / p.n};
        p.flat(tube(string), 0x3A2418);
        for (int i = 0; i < 5; i++) {
            double[] at = along(string, 0.08 + i * 0.21);
            p.square(at[0], at[1] + 1.0 / p.n, Tones.BONE);
            p.square(at[0], at[1] + 2.0 / p.n, i == 2 ? LIGHT : 0xC8B890);
        }
    }

    // ---------------------------------------------------------------- the head

    private void head() {
        double x = 0.525, y = 0.295;
        Skin hood = Skin.of(HOOD).grain(Grain.FUR);
        // Red feathers stand between the antlers, their feet under the hood
        feather(x - 0.075, y - 0.10, x - 0.120, y - 0.235, Skin.of(FEATHER).lift(-1));
        feather(x + 0.005, y - 0.11, x + 0.012, y - 0.245, Skin.of(FEATHER).lift(-1));
        feather(x - 0.035, y - 0.11, x - 0.052, y - 0.268, Skin.of(FEATHER));
        p.fresh();
        p.part(blob(x - 0.06, y - 0.08, x + 0.05, y - 0.095, x + 0.118, y - 0.045, x + 0.122, y + 0.035, x + 0.085, y + 0.100, x + 0.01, y + 0.115, x - 0.06, y + 0.07), hand);
        p.part(blob(x + 0.105, y - 0.010, x + 0.150, y + 0.030, x + 0.108, y + 0.044), hand.soft());
        p.mark(tube(x + 0.050, y - 0.050, 0.55 / p.n, x + 0.118, y - 0.042, 0.55 / p.n), Tones.of(0x3A2418), -0.5);
        p.mark(poly(x - 0.01, y + 0.028, x + 0.095, y + 0.018, x + 0.090, y + 0.046, x - 0.01, y + 0.058), Tones.of(FEATHER));
        p.mark(tube(x + 0.070, y + 0.078, 0.5 / p.n, x + 0.110, y + 0.074, 0.5 / p.n), Tones.of(0x6A3028), -1);
        c.eye(x + 0.075, y - 0.005, 0.020, 0x2A1810);
        // The hood frames the face; its near ear, then the near antler
        p.fresh();
        p.part(blob(x + 0.110, y - 0.075, x + 0.035, y - 0.150, x - 0.080, y - 0.135, x - 0.150, y - 0.050, x - 0.152, y + 0.065, x - 0.105, y + 0.135, x + 0.025, y + 0.145, x - 0.020, y + 0.070, x - 0.010, y - 0.035), hood);
        p.mark(tube(x + 0.105, y - 0.072, 0.8 / p.n, x - 0.004, y - 0.032, 0.8 / p.n, x - 0.014, y + 0.070, 0.8 / p.n, x + 0.026, y + 0.138, 0.8 / p.n), Tones.of(FUR));
        antler(0.420, 0.180, -1);
        p.part(blob(x - 0.130, y - 0.070, x - 0.150, y - 0.150, x - 0.065, y - 0.115), hood.lift(1));
    }

    private void feather(double x, double y, double ex, double ey, Skin skin) {
        p.fresh();
        double lean = ex - sway * 0.8;
        p.part(tube(x, y, 0.014, (x + lean) / 2, (y + ey) / 2, 0.024, lean, ey, 0.010), skin.round(0.03));
        p.mark(oval(lean, ey, 0.030, 0.030), Tones.of(0xF0E6D0));
    }

    /** An antler with two points, to the front (1) or to the back (-1). */
    private void antler(double x, double y, int way) {
        Skin skin = way > 0 ? bone.far() : bone;
        double thin = p.least(0.013, 0.65);
        double[] beam = {x, y, thin * 1.4, x + way * 0.055, y - 0.07, thin * 1.2, x + way * 0.075, y - 0.155, thin * 0.8};
        p.fresh();
        p.part(tube(beam), skin);
        double[] low = along(beam, 0.35), high = along(beam, 0.70);
        p.part(tube(low[0], low[1], thin, low[0] + way * 0.075, low[1] - 0.030, thin * 0.7), skin.soft());
        p.part(tube(high[0], high[1], thin, high[0] - way * 0.050, high[1] - 0.045, thin * 0.7), skin.soft());
    }

    // ---------------------------------------------------------------- the arms and the staff

    /** Where the near hand holds the staff. */
    private double[] grip() {
        return new double[]{thrust(0.755, 0.775), thrust(0.590 - sway * 0.5, 0.500)};
    }

    /** A value at rest, another with the staff thrust forward. */
    private double thrust(double rest, double forward) {
        return rest + (forward - rest) * thrust;
    }

    private void farArm() {
        double hx = thrust(0.690 + sway, 0.735), hy = thrust(0.610 + sway, 0.600);
        p.part(tube(0.595, 0.470, 0.050, 0.650, 0.560, 0.045, hx, hy, 0.038), robe.far());
        p.part(oval(hx + 0.025, hy + 0.010, 0.027, 0.027), hand.far());
    }

    private void nearArm() {
        double[] h = grip();
        p.fresh();
        p.part(oval(h[0], h[1], 0.033, 0.033), hand);
        p.part(blob(0.385, 0.500, 0.440, 0.445, 0.530, 0.480, 0.620, h[1] - 0.045, h[0] - 0.030, h[1] - 0.042, h[0] - 0.045, h[1] + 0.062, 0.600, h[1] + 0.050, 0.460, 0.590), robe.lift(1));
        p.mark(tube(h[0] - 0.040, h[1] - 0.050, 0.013, h[0] - 0.052, h[1] + 0.070, 0.013), Tones.of(0xE8C878));
    }

    private void staff() {
        double[] h = grip();
        // Carried at a run: a staff that touched the ground would slide along it
        double carried = at.going() ? 0.060 : 0, swung = at.going() ? carried + sway : 0;
        double footX = thrust(0.745 - swung, 0.600), footY = thrust(0.955 - carried, 0.850), topX = thrust(0.775 + carried / 2, 0.860), topY = thrust(0.215, 0.300);
        double r = p.least(0.015, 0.7), stone = thrust(0.044, 0.050);
        p.fresh();
        p.part(tube(footX, footY, r, h[0], h[1], r * 1.1, topX, topY, r), wood);
        // Its head: two arms of wood closed around the light
        double lx = topX + thrust(0.005, 0.020), ly = topY - 0.065;
        p.part(tube(topX, topY + 0.01, r * 1.1, lx - 0.062, ly + 0.035, r, lx - 0.050, ly - 0.045, r * 0.7), wood.soft());
        p.part(tube(topX, topY + 0.01, r * 1.1, lx + 0.058, ly + 0.030, r, lx + 0.046, ly - 0.045, r * 0.7), wood.soft());
        p.part(oval(lx, ly, stone, stone), Skin.of(LIGHT).round(0.05).lift(thrust > 0 ? 1 : 0));
        p.square(lx - stone * 0.4, ly - stone * 0.45, Tones.WHITE);
        p.glow(lx, ly, thrust(0.12 + sway, 0.17), LIGHT);
        if (thrust > 0.5) {
            p.flat(oval(lx, ly, 0.024, 0.024), Tones.WHITE);
            for (int i = 0; i < 6; i++) {
                double a = Math.PI / 3 * i + 0.4;
                p.square(lx + 0.085 * Math.cos(a), ly + 0.085 * Math.sin(a), i % 2 == 0 ? Tones.WHITE : LIGHT);
            }
        }
        // A red feather and beads tied under the head
        double tx = topX - thrust(0.002, 0.022), ty = topY + 0.055;
        p.part(tube(tx - 0.03, ty, r, tx + 0.03, ty, r), Skin.of(SASH).round(0.02));
        p.part(tube(tx - 0.022, ty + 0.01, 0.010, tx - 0.045 - sway, ty + 0.055, 0.017, tx - 0.050 - sway * 2, ty + 0.105, 0.008), Skin.of(FEATHER).round(0.03));
        p.square(tx + 0.030, ty + 0.025, LIGHT);
        p.square(tx + 0.030, ty + 0.045, Tones.BONE);
    }
}
