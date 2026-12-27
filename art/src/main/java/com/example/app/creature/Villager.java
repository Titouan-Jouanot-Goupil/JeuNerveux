package com.example.app.creature;

import com.example.app.core.Art;
import com.example.app.paint.Grain;
import com.example.app.paint.Plate;
import com.example.app.paint.Skin;
import com.example.app.paint.Tones;

import java.awt.image.BufferedImage;

import static com.example.app.paint.Shapes.blob;
import static com.example.app.paint.Shapes.oval;
import static com.example.app.paint.Shapes.poly;
import static com.example.app.paint.Shapes.tube;

/** The people of the village, facing right: at rest, breathing in, and two moments of what each does with its hands; then the steps of who walks. */
public final class Villager {

    private static final int LEATHER = 0x6E4A2C, BOOT = 0x4A3220, IRON = 0x9AA0A8;

    /** The part of the picture a portrait shows: its left, its top and its side, in shares of the picture. */
    private static final double LEFT = 0.25, TOP = 0.045, SIDE = 0.56;

    private final Plate p;
    private final int pose;
    /** Seen from near: an eye has a lid, an iris and a brow, where from afar there is room for a dot. */
    private boolean near;
    /** How far the upper body stands above its rest. */
    private final double rise;

    private Villager(int squares, int pose) {
        p = new Plate(squares, null);
        this.pose = pose;
        // On a walk one is higher with a foot under the body than with the two apart
        rise = pose == Art.VILLAGER_BREATH || pose >= Art.VILLAGER_WALK && (pose - Art.VILLAGER_WALK) % 2 == 0 ? 1.0 / squares : 0;
    }

    public static BufferedImage draw(String who, int squares, int pose) {
        return new Villager(squares, pose).drawn(who);
    }

    /** The head and the shoulders, on squares x squares: drawn for that size, not made larger. */
    public static BufferedImage portrait(String who, int squares) {
        int all = (int) Math.round(squares / SIDE);
        Villager v = new Villager(all, Art.VILLAGER_REST);
        v.near = true;
        return v.drawn(who).getSubimage((int) (LEFT * all), (int) (TOP * all), squares, squares);
    }

    private BufferedImage drawn(String who) {
        switch (who) {
            case "elder" -> elder();
            case "trainer" -> trainer();
            case "smith" -> smith();
            case "keeper" -> keeper();
            case "guard" -> guard();
            case "stranger" -> stranger();
            default -> throw new IllegalArgumentException("no picture of " + who);
        }
        return p.image();
    }

    /** Where the near hand is: at rest, up or down. */
    private double[] hand(double x, double y, double upX, double upY, double downX, double downY) {
        return pose == Art.VILLAGER_UP ? new double[]{upX, upY} : pose == Art.VILLAGER_DOWN ? new double[]{downX, downY} : new double[]{x, y - rise};
    }

    // ---------------------------------------------------------------- what they share

    private void legs(Skin cloth, double wide) {
        for (int way = 1; way >= -1; way -= 2) {
            double x = 0.49 + way * 0.062 * (1 - Math.abs(swing(way)) * 0.6), foot = x + 0.10 * swing(way), up = 0.045 * lift(way);
            p.part(tube(x, 0.68, wide, (x + foot) / 2 + way * 0.005 + 0.4 * up, 0.80 - up / 2, wide * 0.9, foot + way * 0.01, 0.90 - up, wide * 0.8), way > 0 ? cloth.far() : cloth);
            Skin boot = Skin.of(BOOT).grain(Grain.HIDE);
            p.part(blob(foot - 0.045, 0.855 - up, foot + 0.05, 0.855 - up, foot + 0.10, 0.925 - up, foot + 0.095, 0.965 - up, foot - 0.05, 0.965 - up), way > 0 ? boot.far() : boot);
        }
    }

    /** How far a leg is before the body (1) or behind it (-1); way: 1 the far one, -1 the near one. */
    private double swing(int way) {
        return pose < Art.VILLAGER_WALK ? 0 : way * Math.sin(Math.PI / 2 * (pose - Art.VILLAGER_WALK));
    }

    /** How far a foot is off the ground, 0 to 1: the one that passes the other. */
    private double lift(int way) {
        return pose < Art.VILLAGER_WALK ? 0 : Math.max(0, way * Math.cos(Math.PI / 2 * (pose - Art.VILLAGER_WALK)));
    }

    private void torso(Skin cloth, double half, double foot) {
        double top = 0.415 - rise;
        p.fresh();
        p.part(blob(0.49 - half, top + 0.05, 0.49 - half * 0.4, top - 0.01, 0.49 + half * 0.6, top - 0.01, 0.49 + half, top + 0.05, 0.49 + half * 0.95, 0.60, 0.49 + half * 0.85, foot, 0.49 - half * 0.9, foot, 0.49 - half * 0.95, 0.60), cloth);
    }

    private void belt(double y, double half) {
        p.mark(poly(0.49 - half, y - 0.018, 0.49 + half, y - 0.018, 0.49 + half, y + 0.018, 0.49 - half, y + 0.018), Tones.of(0x3E2818));
        p.mark(oval(0.55, y, p.least(0.022, 0.8), p.least(0.020, 0.7)), Tones.of(Tones.GOLD));
    }

    private void arm(double sx, double[] h, double thick, Skin sleeve, Skin skin) {
        double sy = 0.475 - rise, ex = (sx + h[0]) / 2 - 0.02, ey = (sy + h[1]) / 2 + 0.045;
        p.fresh();
        p.part(tube(sx, sy, thick * 1.15, ex, ey, thick, h[0] - 0.012, h[1], thick * 0.85), sleeve);
        p.part(oval(h[0], h[1], p.least(0.034, 0.9), p.least(0.034, 0.9)), skin);
    }

    /** A face in profile and its eye; what lies over it is each one's own. */
    private void face(double x, double y, double r, Skin skin, int eye) {
        p.fresh();
        p.part(blob(x - r * 0.9, y - r * 0.4, x - r * 0.3, y - r, x + r * 0.6, y - r * 0.9, x + r, y - r * 0.2, x + r * 0.95, y + r * 0.45, x + r * 0.45, y + r * 0.95, x - r * 0.45, y + r * 0.85), skin);
        p.part(blob(x + r * 0.85, y - r * 0.05, x + r * 1.30, y + r * 0.32, x + r * 0.85, y + r * 0.42), skin.soft());
        p.part(oval(x - r * 0.30, y + r * 0.12, r * 0.20, r * 0.27), skin.soft());
        if (pose == Art.VILLAGER_DOWN) {
            p.mark(tube(x + r * 0.38, y - r * 0.02, 0.5 / p.n, x + r * 0.78, y - r * 0.02, 0.5 / p.n), Tones.of(eye), -1);
        } else if (near) {
            eye(x + r * 0.56, y - r * 0.05, r, skin, eye);
        } else {
            p.flat(oval(x + r * 0.58, y - r * 0.06, p.least(r * 0.20, 0.8), p.least(r * 0.24, 0.9)), 0xF6F0E4);
            p.square(x + r * 0.68, y - r * 0.04, eye);
        }
        p.mark(tube(x + r * 0.45, y + r * 0.60, 0.5 / p.n, x + r * 0.85, y + r * 0.56, 0.5 / p.n), Tones.of(0x7A3A30), -1);
    }

    private void eye(double x, double y, double r, Skin skin, int color) {
        p.flat(oval(x, y, r * 0.19, r * 0.14), 0xF6F0E4);
        p.flat(oval(x + r * 0.05, y + r * 0.005, r * 0.105, r * 0.125), color);
        p.flat(oval(x + r * 0.06, y + r * 0.01, r * 0.05, r * 0.06), 0x140E14);
        p.square(x + r * 0.02, y - r * 0.05, 0xFFFFFF);
        p.mark(tube(x - r * 0.20, y - r * 0.04, 0.8 / p.n, x + r * 0.02, y - r * 0.16, 1.0 / p.n, x + r * 0.22, y - r * 0.05, 0.8 / p.n), Tones.of(0x2A1A18), -1);
        p.mark(tube(x - r * 0.16, y + r * 0.13, 0.5 / p.n, x + r * 0.16, y + r * 0.13, 0.5 / p.n), skin.tones(), -1);
        p.mark(tube(x - r * 0.22, y - r * 0.30, 1.0 / p.n, x + r * 0.04, y - r * 0.38, 1.3 / p.n, x + r * 0.26, y - r * 0.30, 0.8 / p.n), Tones.of(0x3A2620), -1);
        p.square(x + r * 0.42, y + r * 0.36, 0x5A3028);      // the nostril
    }

    // ---------------------------------------------------------------- each of them

    /** A long robe under a shawl of wool, white hair in a knot and a white beard, a stick with a small light. */
    private void elder() {
        Skin robe = Skin.of(0x6C5A94).grain(Grain.CLOTH), skin = Skin.of(0xD0A078), white = Skin.of(0xE8E4DC).grain(Grain.LOCKS);
        p.part(blob(0.42, 0.90, 0.53, 0.90, 0.56, 0.965, 0.40, 0.965), Skin.of(BOOT));
        p.part(blob(0.54, 0.90, 0.64, 0.90, 0.68, 0.965, 0.54, 0.965), Skin.of(BOOT).far());
        arm(0.58, new double[]{0.655, 0.615 - rise}, 0.045, robe.far(), skin.far());
        p.fresh();
        p.part(blob(0.375, 0.45 - rise, 0.47, 0.405 - rise, 0.60, 0.42 - rise, 0.65, 0.52, 0.665, 0.70, 0.695, 0.90, 0.50, 0.930, 0.305, 0.905, 0.335, 0.66), robe);
        p.mark(tube(0.30, 0.880, 0.018, 0.50, 0.905, 0.018, 0.70, 0.875, 0.018), Tones.of(0xD8C48C));
        p.mark(tube(0.33, 0.655, 0.020, 0.50, 0.675, 0.020, 0.665, 0.650, 0.020), Tones.of(0xB8904C));
        double y = 0.300 - rise;
        face(0.545, y, 0.098, skin, 0x3A2A48);
        p.fresh();
        p.part(blob(0.415, 0.225 - rise, 0.50, 0.165 - rise, 0.60, 0.185 - rise, 0.615, 0.235 - rise, 0.530, 0.240 - rise, 0.505, 0.310 - rise, 0.500, 0.395 - rise, 0.425, 0.400 - rise, 0.405, 0.310 - rise), white);
        p.part(oval(0.418, 0.200 - rise, 0.046, 0.044), white.lift(1));
        p.mark(tube(0.435, 0.225 - rise, 0.6 / p.n, 0.462, 0.195 - rise, 0.6 / p.n), Tones.of(0xB8904C));
        p.part(blob(0.545, 0.345 - rise, 0.635, 0.335 - rise, 0.650, 0.375 - rise, 0.625, 0.470 - rise, 0.585, 0.560 - rise, 0.545, 0.470 - rise, 0.520, 0.390 - rise), white.fringe(2));
        p.mark(tube(0.585, 0.262 - rise, 0.7 / p.n, 0.640, 0.262 - rise, 0.7 / p.n), white.tones(), 0.5);
        // The shawl
        p.fresh();
        p.part(blob(0.345, 0.500 - rise, 0.385, 0.415 - rise, 0.480, 0.400 - rise, 0.545, 0.455 - rise, 0.520, 0.560 - rise, 0.430, 0.590 - rise, 0.350, 0.580 - rise), Skin.of(0xC8A46C).grain(Grain.FUR).fringe(2));
        double[] h = hand(0.735, 0.560, 0.765, 0.420, 0.735, 0.590);
        double foot = pose == Art.VILLAGER_UP ? 0.82 : 0.96, top = h[1] - 0.25;
        p.fresh();
        p.part(tube(h[0] - 0.015, foot, 0.015, h[0], h[1], 0.017, h[0] + 0.012, top, 0.015, h[0] + 0.050, top - 0.040, 0.012), Skin.of(Tones.WOOD).grain(Grain.BARK).round(0.03));
        p.part(oval(h[0] + 0.050, top + 0.020, 0.024, 0.030), Skin.of(0xFFD27A).round(0.04).lift(1));
        p.glow(h[0] + 0.050, top + 0.020, pose == Art.VILLAGER_UP ? 0.15 : 0.10, 0xFFD27A);
        arm(0.43, h, 0.050, robe.lift(1), skin);
    }

    /** Broad shoulders under a leather harness, a red shirt, a band around short dark hair, a spear, a round shield on the back. */
    private void trainer() {
        Skin shirt = Skin.of(0xA83A34).grain(Grain.CLOTH), skin = Skin.of(0x9C6842), hide = Skin.of(LEATHER).grain(Grain.HIDE), hair = Skin.of(0x2A2024).grain(Grain.FUR);
        // The shield, behind
        p.part(oval(0.335, 0.555 - rise, 0.135, 0.155), Skin.of(0x7A5030).grain(Grain.BARK).round(0.05));
        p.mark(oval(0.335, 0.555 - rise, 0.050, 0.055), Tones.of(IRON));
        legs(Skin.of(0x5C5040).grain(Grain.CLOTH), 0.056);
        arm(0.60, new double[]{0.665, 0.640 - rise}, 0.044, shirt.far(), skin.far());
        torso(shirt, 0.165, 0.715);
        p.part(blob(0.360, 0.450 - rise, 0.430, 0.405 - rise, 0.545, 0.410 - rise, 0.630, 0.445 - rise, 0.610, 0.590, 0.625, 0.700, 0.490, 0.725, 0.360, 0.705, 0.375, 0.590), hide.fringe(1));
        p.mark(tube(0.385, 0.430 - rise, 0.016, 0.500, 0.550 - rise, 0.016, 0.620, 0.660, 0.016), Tones.of(0x3E2818));
        for (int i = 0; i < 4; i++) {
            p.square(0.405 + i * 0.055, 0.455 - rise + i * 0.055, Tones.GOLD);
        }
        belt(0.665, 0.150);
        double y = 0.285 - rise;
        face(0.530, y, 0.100, skin, 0x2A1810);
        p.fresh();
        p.part(blob(0.425, 0.260 - rise, 0.455, 0.185 - rise, 0.545, 0.165 - rise, 0.625, 0.200 - rise, 0.610, 0.240 - rise, 0.520, 0.245 - rise, 0.495, 0.300 - rise, 0.470, 0.360 - rise, 0.430, 0.330 - rise), hair);
        p.part(blob(0.545, 0.355 - rise, 0.620, 0.340 - rise, 0.610, 0.385 - rise, 0.555, 0.395 - rise), hair);
        p.mark(tube(0.428, 0.250 - rise, 0.014, 0.530, 0.228 - rise, 0.014, 0.632, 0.232 - rise, 0.014), Tones.of(0xE8C050));
        p.part(tube(0.430, 0.250 - rise, 0.012, 0.375, 0.290 - rise, 0.014, 0.350, 0.350 - rise, 0.007), Skin.of(0xE8C050).round(0.02));
        double[] h = hand(0.735, 0.575, 0.745, 0.500, 0.760, 0.590);
        double foot = pose == Art.VILLAGER_UP ? 0.87 : 0.955, tip = h[1] - 0.44;
        p.fresh();
        p.part(tube(h[0] - 0.005, foot, 0.014, h[0], h[1], 0.015, h[0] + 0.005, tip + 0.07, 0.013), Skin.of(Tones.WOOD).round(0.03));
        p.part(poly(h[0] - 0.028, tip + 0.085, h[0] + 0.006, tip - 0.015, h[0] + 0.040, tip + 0.085, h[0] + 0.006, tip + 0.110), Skin.of(0xD8DEE4).round(0.03));
        p.part(tube(h[0] - 0.010, tip + 0.125, 0.016, h[0] - 0.050, tip + 0.165, 0.018, h[0] - 0.060, tip + 0.225, 0.008), Skin.of(0xC8352E).round(0.02));
        arm(0.405, h, 0.054, shirt.lift(1), skin);
        p.part(oval(0.395, 0.455 - rise, 0.070, 0.052), Skin.of(IRON).round(0.05));
    }

    /** Bare arms and a long apron, red hair tied back, a hammer. */
    private void smith() {
        Skin skin = Skin.of(0xD49A74), shirt = Skin.of(0x4E5E6C).grain(Grain.CLOTH), hair = Skin.of(0xB84E24).grain(Grain.LOCKS), apron = Skin.of(0x7C5232).grain(Grain.HIDE);
        // The tail of hair, behind
        p.part(tube(0.425, 0.235 - rise, 0.035, 0.360, 0.330 - rise, 0.042, 0.345, 0.440 - rise, 0.018), hair.lift(-1));
        legs(Skin.of(0x46464E).grain(Grain.CLOTH), 0.058);
        arm(0.605, new double[]{0.690, 0.625 - rise}, 0.050, skin.far(), Skin.of(0x5A3A24).far());
        torso(shirt, 0.170, 0.720);
        p.fresh();
        p.part(blob(0.470, 0.455 - rise, 0.600, 0.450 - rise, 0.625, 0.560, 0.655, 0.700, 0.660, 0.860, 0.560, 0.880, 0.440, 0.865, 0.435, 0.700, 0.455, 0.560), apron.fringe(1));
        p.mark(tube(0.470, 0.455 - rise, 0.6 / p.n, 0.430, 0.415 - rise, 0.6 / p.n), Tones.of(0x3E2818));
        belt(0.655, 0.160);
        p.square(0.530, 0.780, 0x4A301C);
        p.square(0.590, 0.815, 0x4A301C);
        double y = 0.285 - rise;
        face(0.530, y, 0.100, skin, 0x2E4A34);
        p.square(0.575, y + 0.045, 0x8A6A58);
        p.fresh();
        p.part(blob(0.420, 0.270 - rise, 0.440, 0.185 - rise, 0.535, 0.160 - rise, 0.635, 0.200 - rise, 0.615, 0.245 - rise, 0.530, 0.225 - rise, 0.490, 0.290 - rise, 0.455, 0.335 - rise), hair);
        p.part(oval(0.425, 0.240 - rise, 0.030, 0.030), Skin.of(0x3E2818).round(0.02));
        double[] h = hand(0.700, 0.600, 0.700, 0.385, 0.790, 0.640);
        double way = pose == Art.VILLAGER_DOWN ? 0.16 : pose == Art.VILLAGER_UP ? -0.02 : 0.05, high = pose == Art.VILLAGER_DOWN ? -0.045 : pose == Art.VILLAGER_UP ? -0.17 : -0.155;
        p.fresh();
        p.part(tube(h[0] - way * 0.5, h[1] - high * 0.45, 0.013, h[0], h[1], 0.015, h[0] + way, h[1] + high, 0.013), Skin.of(Tones.WOOD).round(0.02));
        double hx = h[0] + way, hy = h[1] + high;
        if (pose == Art.VILLAGER_DOWN) {
            p.part(poly(hx - 0.040, hy - 0.060, hx + 0.040, hy - 0.060, hx + 0.040, hy + 0.070, hx - 0.040, hy + 0.070), Skin.of(IRON).round(0.03));
        } else {
            p.part(poly(hx - 0.070, hy - 0.045, hx + 0.070, hy - 0.045, hx + 0.070, hy + 0.035, hx - 0.070, hy + 0.035), Skin.of(IRON).round(0.03));
        }
        arm(0.395, h, 0.058, skin, Skin.of(0x5A3A24));
        p.part(oval(0.390, 0.470 - rise, 0.066, 0.056), shirt.lift(1));
    }

    /** A blue coat over a mail shirt, an iron helmet with a crest, a shield before the body and a sword: on the shoulder, raised, or struck down. */
    private void guard() {
        Skin coat = Skin.of(0x3E6A9C).grain(Grain.CLOTH), mail = Skin.of(0x7C848E).grain(Grain.GRIT), skin = Skin.of(0xC48E66), iron = Skin.of(0xA8B0BA).round(0.05);
        boolean struck = pose == Art.VILLAGER_DOWN;
        legs(Skin.of(0x4C4A52).grain(Grain.CLOTH), 0.056);
        torso(mail, 0.160, 0.700);
        p.part(blob(0.375, 0.455 - rise, 0.440, 0.410 - rise, 0.550, 0.410 - rise, 0.615, 0.455 - rise, 0.600, 0.600, 0.635, 0.760, 0.490, 0.785, 0.350, 0.760, 0.385, 0.600), coat.fringe(1));
        belt(0.655, 0.140);
        double y = 0.290 - rise;
        face(0.530, y, 0.100, skin, 0x2A3444);
        p.fresh();
        p.part(blob(0.440, 0.165 - rise, 0.470, 0.080 - rise, 0.550, 0.070 - rise, 0.600, 0.120 - rise, 0.590, 0.175 - rise), Skin.of(0xB8392E).grain(Grain.LOCKS));
        p.part(blob(0.415, 0.275 - rise, 0.430, 0.190 - rise, 0.520, 0.140 - rise, 0.615, 0.180 - rise, 0.640, 0.255 - rise, 0.530, 0.245 - rise, 0.490, 0.260 - rise, 0.480, 0.350 - rise, 0.425, 0.345 - rise), iron);
        p.mark(tube(0.420, 0.262 - rise, 0.012, 0.530, 0.236 - rise, 0.012, 0.640, 0.246 - rise, 0.012), Tones.of(Tones.GOLD));
        // The shield, on the far arm: before the body, aside when the sword comes down
        double sx = struck ? 0.605 : 0.665, sy = 0.590 - rise;
        p.fresh();
        p.part(blob(sx - 0.085, sy - 0.135, sx, sy - 0.155, sx + 0.085, sy - 0.135, sx + 0.080, sy + 0.030, sx, sy + 0.165, sx - 0.080, sy + 0.030), iron);
        p.part(blob(sx - 0.060, sy - 0.108, sx, sy - 0.125, sx + 0.060, sy - 0.108, sx + 0.055, sy + 0.020, sx, sy + 0.125, sx - 0.055, sy + 0.020), Skin.of(0x3560A0).round(0.04));
        p.mark(oval(sx, sy - 0.020, 0.030, 0.034), Tones.of(Tones.GOLD));
        double walk = pose < Art.VILLAGER_WALK ? 0 : 0.035 * swing(1);
        double[] h = hand(0.475 + walk, 0.640, 0.430, 0.290, 0.720, 0.560);
        double turn = pose == Art.VILLAGER_UP ? -2.05 : struck ? 0.30 : -2.20 + 2 * walk;
        sword(h, turn, iron);
        arm(0.400, h, 0.052, coat.lift(1), skin);
        p.part(oval(0.395, 0.460 - rise, 0.064, 0.050), iron);
    }

    /** A sword held there, its blade that way (0: before it, below 0: up). */
    private void sword(double[] h, double turn, Skin iron) {
        double dx = Math.cos(turn), dy = Math.sin(turn), tip = 0.33, wide = 0.024;
        p.fresh();
        p.part(tube(h[0] - 0.050 * dx, h[1] - 0.050 * dy, 0.014, h[0] + 0.030 * dx, h[1] + 0.030 * dy, 0.014), Skin.of(0x5A3A24).round(0.02));
        p.part(poly(h[0] + 0.040 * dx - wide * dy, h[1] + 0.040 * dy + wide * dx, h[0] + (tip - 0.050) * dx - wide * dy, h[1] + (tip - 0.050) * dy + wide * dx, h[0] + tip * dx, h[1] + tip * dy,
                h[0] + (tip - 0.050) * dx + wide * dy, h[1] + (tip - 0.050) * dy - wide * dx, h[0] + 0.040 * dx + wide * dy, h[1] + 0.040 * dy - wide * dx), Skin.of(0xD8DEE4).round(0.02));
        p.part(tube(h[0] + 0.040 * dx - 0.060 * dy, h[1] + 0.040 * dy + 0.060 * dx, 0.015, h[0] + 0.040 * dx + 0.060 * dy, h[1] + 0.040 * dy - 0.060 * dx, 0.015), Skin.of(Tones.GOLD).round(0.02));
    }
    /** A long dark cloak, its hood over a face one hardly sees, a lamp whose light is not a fire's. */
    private void stranger() {
        Skin cloak = Skin.of(0x3C3050).grain(Grain.CLOTH), skin = Skin.of(0x8E7A80), dark = Skin.of(0x1C1626);
        p.part(blob(0.42, 0.90, 0.53, 0.90, 0.56, 0.965, 0.40, 0.965), Skin.of(BOOT));
        p.part(blob(0.54, 0.90, 0.64, 0.90, 0.68, 0.965, 0.54, 0.965), Skin.of(BOOT).far());
        arm(0.58, new double[]{0.640, 0.640 - rise}, 0.045, cloak.far(), skin.far());
        p.fresh();
        p.part(blob(0.370, 0.46 - rise, 0.45, 0.400 - rise, 0.60, 0.41 - rise, 0.645, 0.52, 0.655, 0.70, 0.700, 0.915, 0.60, 0.900, 0.51, 0.935, 0.40, 0.905, 0.290, 0.925, 0.325, 0.66), cloak);
        p.mark(tube(0.560, 0.440 - rise, 0.6 / p.n, 0.545, 0.650, 0.6 / p.n, 0.575, 0.895, 0.6 / p.n), dark.tones());
        p.mark(oval(0.560, 0.450 - rise, p.least(0.024, 0.8), p.least(0.024, 0.8)), Tones.of(0xB07CE8));
        double y = 0.295 - rise;
        face(0.550, y, 0.092, skin, 0x2A1838);
        p.fresh();
        // The hood: open in front, a point behind, its shadow over the brow
        p.part(blob(0.360, 0.330 - rise, 0.400, 0.200 - rise, 0.500, 0.135 - rise, 0.610, 0.150 - rise, 0.655, 0.215 - rise, 0.610, 0.232 - rise, 0.545, 0.250 - rise, 0.520, 0.320 - rise, 0.555, 0.405 - rise, 0.480, 0.450 - rise,
                0.390, 0.430 - rise), cloak.lift(1));
        p.mark(tube(0.625, 0.228 - rise, 0.9 / p.n, 0.550, 0.250 - rise, 0.9 / p.n, 0.525, 0.325 - rise, 0.9 / p.n, 0.555, 0.400 - rise, 0.7 / p.n), dark.tones());
        double[] h = hand(0.715, 0.560, 0.735, 0.440, 0.715, 0.600);
        p.fresh();
        p.part(tube(h[0], h[1], 0.010, h[0] + 0.030, h[1] + 0.060, 0.010), Skin.of(IRON).round(0.02));
        p.part(blob(h[0], h[1] + 0.070, h[0] + 0.030, h[1] + 0.050, h[0] + 0.065, h[1] + 0.070, h[0] + 0.070, h[1] + 0.160, h[0] - 0.005, h[1] + 0.160), Skin.of(0xC9A0FF).round(0.04).lift(1));
        p.glow(h[0] + 0.032, h[1] + 0.110, pose == Art.VILLAGER_UP ? 0.16 : 0.11, 0xB07CE8);
        arm(0.425, h, 0.052, cloak.lift(1), skin);
    }

    /** A child under a wide straw hat, a satchel full of leaves, a carrot held out. */
    private void keeper() {
        Skin skin = Skin.of(0xE0B088), tunic = Skin.of(0x5E9A4A).grain(Grain.CLOTH), straw = Skin.of(0xE0BC68).grain(Grain.LOCKS), hair = Skin.of(0x7A4A26).grain(Grain.FUR);
        legs(Skin.of(0x8A6A48).grain(Grain.CLOTH), 0.052);
        arm(0.600, new double[]{0.655, 0.655 - rise}, 0.044, tunic.far(), skin.far());
        torso(tunic, 0.155, 0.765);
        p.mark(tube(0.345, 0.745, 0.014, 0.500, 0.765, 0.014, 0.640, 0.745, 0.014), Tones.of(0xE8D898));
        belt(0.650, 0.150);
        // The satchel, on a strap
        p.mark(tube(0.585, 0.425 - rise, 0.012, 0.480, 0.560, 0.012, 0.390, 0.670, 0.012), Tones.of(0x6E4A2C));
        p.fresh();
        p.part(blob(0.300, 0.665, 0.425, 0.665, 0.435, 0.775, 0.365, 0.800, 0.295, 0.775), Skin.of(0x8A5E38).grain(Grain.HIDE));
        p.square(0.330, 0.650, 0x7FB04A);
        p.square(0.365, 0.640, 0x9CCB5A);
        p.square(0.395, 0.650, 0x7FB04A);
        double y = 0.305 - rise;
        p.part(blob(0.405, 0.250 - rise, 0.500, 0.210 - rise, 0.520, 0.320 - rise, 0.470, 0.410 - rise, 0.405, 0.390 - rise), hair);
        face(0.530, y, 0.122, skin, 0x2E5A2A);
        p.square(0.600, y + 0.045, 0xE88E7A);
        p.part(blob(0.415, 0.260 - rise, 0.500, 0.215 - rise, 0.560, 0.240 - rise, 0.505, 0.300 - rise, 0.475, 0.385 - rise, 0.430, 0.360 - rise), hair.lift(1));
        p.fresh();
        p.part(blob(0.415, 0.215 - rise, 0.440, 0.105 - rise, 0.530, 0.080 - rise, 0.620, 0.110 - rise, 0.645, 0.215 - rise), straw.round(0.06));
        p.part(blob(0.290, 0.235 - rise, 0.400, 0.195 - rise, 0.530, 0.185 - rise, 0.660, 0.195 - rise, 0.770, 0.235 - rise, 0.660, 0.255 - rise, 0.530, 0.250 - rise, 0.400, 0.260 - rise), straw.lift(1).fringe(1));
        p.mark(tube(0.420, 0.193 - rise, 0.014, 0.530, 0.180 - rise, 0.014, 0.640, 0.193 - rise, 0.014), Tones.of(0xC8402E));
        double[] h = hand(0.735, 0.600, 0.760, 0.480, 0.745, 0.640);
        p.fresh();
        p.part(tube(h[0] - 0.030, h[1] - 0.030, 0.034, h[0] + 0.060, h[1] - 0.020, 0.026, h[0] + 0.135, h[1] + 0.005, 0.008), Skin.of(0xF08A2C).round(0.03));
        p.part(tube(h[0] - 0.040, h[1] - 0.030, 0.014, h[0] - 0.090, h[1] - 0.085, 0.018), Skin.of(0x5FA03A).round(0.02));
        arm(0.420, h, 0.046, tunic.lift(1), skin);
    }
}
