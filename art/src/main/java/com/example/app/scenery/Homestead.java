package com.example.app.scenery;

import com.example.app.paint.Grain;
import com.example.app.paint.Plate;
import com.example.app.paint.Skin;
import com.example.app.paint.Tones;

import java.awt.image.BufferedImage;

import static com.example.app.paint.Shapes.blob;
import static com.example.app.paint.Shapes.oval;
import static com.example.app.paint.Shapes.poly;
import static com.example.app.paint.Shapes.tube;

/** What stands in the village: two houses, the forge and its anvil, a straw fighter to train on, a pen for small creatures, the guards' lodge, a well, a garden, the pieces of the fence, and the tent and the banner of the army's camp outside. */
public final class Homestead {

    private static final int PLASTER = 0xD8C8A4, BEAM = 0x6A4428, PLANK = 0x9A6A40, STONE = 0x868A92, STRAW = 0xD8B460, LIT = 0xFFC860, ROPE = 0x5A3A22;

    private final Plate p;

    private Homestead(int squares) {
        p = new Plate(squares, null);
    }

    /** That building in the middle of a square picture, its foot on the lowest row. */
    public static BufferedImage draw(String what, int squares) {
        Homestead h = new Homestead(squares);
        switch (what) {
            case "house" -> h.house(0xB4503A, 0xC8402E);
            case "cottage" -> h.house(0x4E7A5A, 0x3C8CC8);
            case "forge" -> h.forge();
            case "dummy" -> h.dummy();
            case "pen" -> h.pen();
            case "lodge" -> h.house(0x46648C, 0xE8C050);
            case "well" -> h.well();
            case "garden" -> h.garden();
            case "post" -> h.p.part(tube(0.5, 0.12, 0.070, 0.5, 0.95, 0.078), Skin.of(BEAM).grain(Grain.BARK).round(0.03));
            case "rail" -> h.rails();
            case "rail_down" -> h.railsDown();
            case "gatepost" -> h.gatepost();
            case "tent" -> h.tent();
            case "banner" -> h.banner();
            default -> throw new IllegalArgumentException("no picture of " + what);
        }
        return h.p.image();
    }

    // ---------------------------------------------------------------- the houses

    private void house(int roof, int cloth) {
        double top = 0.52, foot = 0.985;
        p.fresh();
        p.part(poly(0.16, top, 0.84, top, 0.84, foot, 0.16, foot), Skin.of(PLASTER).grain(Grain.GRIT).round(0.03));
        for (double x : new double[]{0.175, 0.395, 0.825}) {
            p.part(tube(x, top, 0.020, x, foot - 0.01, 0.022), Skin.of(BEAM).grain(Grain.BARK).round(0.03));
        }
        p.part(tube(0.17, 0.80, 0.017, 0.40, 0.79, 0.017), Skin.of(BEAM).round(0.03));
        p.part(tube(0.19, 0.78, 0.013, 0.38, 0.60, 0.013), Skin.of(BEAM).round(0.03));
        // The door
        p.fresh();
        p.part(poly(0.455, foot, 0.455, 0.70, 0.49, 0.665, 0.595, 0.665, 0.63, 0.70, 0.63, foot), Skin.of(BEAM).round(0.03));
        p.part(poly(0.478, foot, 0.478, 0.71, 0.50, 0.688, 0.585, 0.688, 0.607, 0.71, 0.607, foot), Skin.of(PLANK).grain(Grain.BARK).round(0.02));
        p.square(0.585, 0.835, Tones.GOLD);
        // The window and its shutters, flowers under it
        p.fresh();
        p.part(poly(0.665, 0.665, 0.795, 0.665, 0.795, 0.790, 0.665, 0.790), Skin.of(BEAM).round(0.02));
        p.flat(poly(0.685, 0.685, 0.775, 0.685, 0.775, 0.770, 0.685, 0.770), LIT);
        p.flat(poly(0.723, 0.685, 0.737, 0.685, 0.737, 0.770, 0.723, 0.770), 0x5A3A20);
        p.glow(0.73, 0.728, 0.11, LIT);
        p.part(poly(0.655, 0.795, 0.805, 0.795, 0.795, 0.835, 0.665, 0.835), Skin.of(PLANK).round(0.02));
        for (int i = 0; i < 5; i++) {
            p.square(0.672 + i * 0.030, 0.782, i % 2 == 0 ? cloth : 0xF4E070);
        }
        roof(roof);
    }

    /** Rows of wooden shingles, a chimney behind them. */
    private void roof(int colour) {
        p.part(poly(0.665, 0.42, 0.665, 0.155, 0.765, 0.155, 0.765, 0.42), Skin.of(STONE).grain(Grain.GRIT).lift(-1).round(0.03));
        int rows = 6;
        for (int r = 0; r < rows; r++) {
            double foot = 0.595 - r * 0.068, half = 0.440 - r * 0.040, up = foot - 0.085;
            p.fresh();
            p.part(poly(0.50 - half, foot, 0.50 - half + 0.045, up, 0.50 + half - 0.045, up, 0.50 + half, foot), Skin.of(Tones.times(colour, 0.94 + 0.03 * r)).round(0.03));
            for (double x = 0.50 - half + 0.05 + r % 2 * 0.035; x < 0.50 + half - 0.03; x += 0.070) {
                p.mark(tube(x, up + 0.02, 0.5 / p.n, x, foot, 0.5 / p.n), Tones.of(colour), -2);
            }
        }
        p.part(tube(0.285, 0.172, 0.016, 0.50, 0.166, 0.017, 0.715, 0.172, 0.016), Skin.of(BEAM).grain(Grain.BARK).round(0.03));
    }

    // ---------------------------------------------------------------- the forge

    private void forge() {
        // A hearth of stones, its mouth full of embers
        p.fresh();
        p.part(poly(0.06, 0.965, 0.05, 0.62, 0.10, 0.50, 0.155, 0.46, 0.165, 0.27, 0.335, 0.27, 0.345, 0.46, 0.44, 0.52, 0.47, 0.64, 0.46, 0.965), Skin.of(STONE).grain(Grain.GRIT).round(0.06));
        for (int r = 0; r < 6; r++) {
            for (int i = 0; i < 4; i++) {
                double x = 0.09 + i * 0.105 + r % 2 * 0.05, y = 0.52 + r * 0.075;
                if (x < 0.45) {
                    p.mark(tube(x, y, 0.5 / p.n, x + 0.05, y, 0.5 / p.n), Tones.of(STONE), -1.5);
                }
            }
        }
        p.flat(blob(0.145, 0.90, 0.145, 0.72, 0.20, 0.645, 0.31, 0.645, 0.365, 0.72, 0.365, 0.90), 0x1E1210);
        p.flat(blob(0.165, 0.90, 0.19, 0.79, 0.225, 0.83, 0.255, 0.735, 0.29, 0.82, 0.325, 0.78, 0.345, 0.90), Tones.FLAME);
        p.flat(blob(0.205, 0.90, 0.235, 0.84, 0.26, 0.795, 0.285, 0.85, 0.305, 0.90), Tones.SPARK);
        p.glow(0.255, 0.83, 0.20, Tones.FLAME);
        // The anvil on its block, a hammer's reach away
        p.fresh();
        p.part(poly(0.655, 0.965, 0.665, 0.79, 0.865, 0.79, 0.875, 0.965), Skin.of(PLANK).grain(Grain.BARK).round(0.05));
        p.part(poly(0.705, 0.80, 0.735, 0.72, 0.705, 0.685, 0.595, 0.665, 0.575, 0.635, 0.915, 0.635, 0.905, 0.690, 0.825, 0.715, 0.835, 0.80), Skin.of(0x6C727C).round(0.05));
        p.mark(tube(0.60, 0.642, 0.6 / p.n, 0.91, 0.642, 0.6 / p.n), Tones.of(Tones.STEEL), 0.5);
        p.part(tube(0.70, 0.618, 0.014, 0.83, 0.618, 0.014), Skin.of(0xF08A3A).round(0.02));
    }

    // ---------------------------------------------------------------- the straw fighter

    private void dummy() {
        p.fresh();
        p.part(tube(0.50, 0.40, 0.026, 0.50, 0.965, 0.030), Skin.of(BEAM).grain(Grain.BARK).round(0.03));
        p.part(tube(0.235, 0.475, 0.022, 0.765, 0.475, 0.022), Skin.of(BEAM).grain(Grain.BARK).round(0.03));
        Skin straw = Skin.of(STRAW).grain(Grain.LOCKS);
        p.fresh();
        p.part(tube(0.265, 0.475, 0.052, 0.735, 0.475, 0.052), straw.fringe(2));
        p.part(blob(0.375, 0.420, 0.625, 0.420, 0.655, 0.56, 0.625, 0.735, 0.375, 0.735, 0.345, 0.56), straw.fringe(2).round(0.08));
        for (double y : new double[]{0.455, 0.675}) {
            p.mark(tube(0.345, y, 0.013, 0.50, y + 0.015, 0.013, 0.655, y, 0.013), Tones.of(ROPE));
        }
        int[] rings = {0xF0E8D4, 0xC8352E, 0xF0E8D4, 0xC8352E};
        for (int i = 0; i < rings.length; i++) {
            p.flat(oval(0.50, 0.565, 0.092 - i * 0.024, 0.092 - i * 0.024), rings[i]);
        }
        p.part(oval(0.50, 0.305, 0.105, 0.110), Skin.of(0xC8A878).grain(Grain.CLOTH).round(0.08));
        p.mark(tube(0.395, 0.385, 0.014, 0.50, 0.400, 0.014, 0.605, 0.385, 0.014), Tones.of(ROPE));
        for (int way = -1; way <= 1; way += 2) {
            p.square(0.50 + way * 0.040 - 0.012, 0.290, 0x3A2418);
            p.square(0.50 + way * 0.040 + 0.012, 0.312, 0x3A2418);
        }
        p.part(blob(0.385, 0.245, 0.42, 0.165, 0.50, 0.140, 0.58, 0.165, 0.615, 0.245, 0.50, 0.225), Skin.of(0x8A8E98).round(0.05));
    }

    // ---------------------------------------------------------------- the pen

    /** A low fence, its back rail, then its front one; what lives in it is drawn between them by the game. */
    private void pen() {
        rail(0.660, 0.10, 0.90, 0.115);
        rail(0.955, 0.03, 0.97, 0.135);
        p.fresh();
        for (double x : new double[]{0.055, 0.945}) {
            p.part(tube(x + (0.5 - x) * 0.06, 0.60, 0.010, x, 0.93, 0.011), Skin.of(BEAM).round(0.02));
        }
        // A trough with greens
        p.fresh();
        p.part(poly(0.60, 0.720, 0.78, 0.720, 0.765, 0.780, 0.615, 0.780), Skin.of(PLANK).round(0.02));
        for (int i = 0; i < 6; i++) {
            p.square(0.62 + i * 0.028, 0.708, i % 2 == 0 ? 0x7FB04A : 0x9CCB5A);
        }
    }

    // ---------------------------------------------------------------- the well and the garden

    /** A ring of stones, a bucket on its rope under a small roof. */
    private void well() {
        p.fresh();
        for (double x : new double[]{0.24, 0.76}) {
            p.part(tube(x, 0.30, 0.026, x, 0.78, 0.028), Skin.of(BEAM).grain(Grain.BARK).round(0.03));
        }
        p.flat(oval(0.50, 0.695, 0.300, 0.085), 0x16202E);
        p.mark(tube(0.50, 0.33, 0.6 / p.n, 0.50, 0.56, 0.6 / p.n), Tones.of(STRAW));
        p.part(poly(0.425, 0.53, 0.575, 0.53, 0.555, 0.655, 0.445, 0.655), Skin.of(PLANK).grain(Grain.BARK).round(0.03));
        p.fresh();
        p.part(blob(0.17, 0.72, 0.26, 0.765, 0.50, 0.785, 0.74, 0.765, 0.83, 0.72, 0.825, 0.90, 0.72, 0.960, 0.50, 0.975, 0.28, 0.960, 0.175, 0.90), Skin.of(STONE).grain(Grain.GRIT).round(0.06));
        for (int r = 0; r < 3; r++) {
            for (int i = 0; i < 5; i++) {
                double x = 0.215 + i * 0.125 + r % 2 * 0.05, y = 0.815 + r * 0.055;
                if (x < 0.76) {
                    p.mark(tube(x, y, 0.5 / p.n, x + 0.06, y, 0.5 / p.n), Tones.of(STONE), -1.5);
                }
            }
        }
        p.fresh();
        p.part(poly(0.10, 0.345, 0.29, 0.115, 0.71, 0.115, 0.90, 0.345), Skin.of(0xB4503A).round(0.04));
        for (double x = 0.22; x < 0.80; x += 0.115) {
            p.mark(tube(0.5 + (x - 0.5) * 0.65, 0.125, 0.5 / p.n, x, 0.335, 0.5 / p.n), Tones.of(0xB4503A), -2);
        }
    }

    /** Three beds of dark soil, cabbages in two of them, flowers in the last one. */
    private void garden() {
        for (int bed = 0; bed < 3; bed++) {
            double y = 0.565 + bed * 0.165;
            p.fresh();
            p.part(blob(0.05, y, 0.12, y - 0.045, 0.88, y - 0.045, 0.95, y, 0.90, y + 0.055, 0.10, y + 0.055), Skin.of(0x5C3E28).grain(Grain.GRIT).round(0.03));
            for (int i = 0; i < 7; i++) {
                double x = 0.14 + i * 0.120, up = y - 0.030;
                if (bed < 2) {
                    p.part(oval(x, up, 0.046, 0.040), Skin.of(i % 2 == 0 ? 0x6FA84C : 0x86BC5C).round(0.04));
                    p.square(x, up - 0.008, 0xCDE6A0);
                } else {
                    p.part(tube(x, up + 0.030, 0.010, x, up - 0.020, 0.010), Skin.of(0x4E8A3C).round(0.01));
                    p.part(oval(x, up - 0.030, 0.030, 0.028), Skin.of(new int[]{0xE86A7C, 0xF4E070, 0xB08CE8}[i % 3]).round(0.03));
                }
            }
        }
    }

    // ---------------------------------------------------------------- the fence of the village

    /** From one post to the next. */
    private void rails() {
        for (double y : new double[]{0.500, 0.760}) {
            p.part(tube(-0.04, y, 0.044, 0.5, y + 0.010, 0.040, 1.04, y, 0.044), Skin.of(PLANK).grain(Grain.BARK).round(0.02));
        }
    }

    /** The same seen from its end: from the post behind to the one before it. */
    private void railsDown() {
        p.part(tube(0.5, 0.20, 0.026, 0.5, 0.86, 0.028), Skin.of(PLANK).lift(-1).round(0.02));
        p.part(tube(0.5, 0.02, 0.030, 0.5, 0.70, 0.032), Skin.of(PLANK).grain(Grain.BARK).round(0.02));
    }

    /** Taller than the others, a lantern on it. */
    private void gatepost() {
        p.part(tube(0.5, 0.30, 0.062, 0.5, 0.96, 0.070), Skin.of(BEAM).grain(Grain.BARK).round(0.03));
        p.mark(tube(0.43, 0.50, 0.018, 0.57, 0.50, 0.018), Tones.of(ROPE));
        p.fresh();
        p.part(poly(0.435, 0.150, 0.565, 0.150, 0.585, 0.300, 0.415, 0.300), Skin.of(LIT).round(0.03).lift(1));
        p.part(poly(0.400, 0.160, 0.500, 0.060, 0.600, 0.160), Skin.of(0x4A4E58).round(0.02));
        p.part(tube(0.415, 0.305, 0.018, 0.585, 0.305, 0.018), Skin.of(0x4A4E58).round(0.02));
        p.glow(0.5, 0.225, 0.13, LIT);
    }

    // ---------------------------------------------------------------- the army's camp

    /** Two sheets of hide over a pole, open in front, a blanket inside. */
    private void tent() {
        int hide = 0xC8A06A, trim = 0x7A4CA8;
        p.fresh();
        p.part(poly(0.50, 0.24, 0.93, 0.965, 0.07, 0.965), Skin.of(hide).grain(Grain.CLOTH).round(0.05));
        for (int way = -1; way <= 1; way += 2) {
            p.mark(tube(0.50 + way * 0.07, 0.36, 0.7 / p.n, 0.50 + way * 0.30, 0.95, 0.7 / p.n), Tones.of(hide), -2);
            p.mark(tube(0.50 + way * 0.255, 0.70, 0.022, 0.50 + way * 0.40, 0.935, 0.022), Tones.of(trim));
        }
        p.flat(poly(0.50, 0.42, 0.655, 0.965, 0.345, 0.965), 0x241810);
        p.flat(poly(0.41, 0.900, 0.59, 0.900, 0.625, 0.965, 0.375, 0.965), 0xA8483C);
        p.fresh();
        p.part(poly(0.50, 0.40, 0.395, 0.80, 0.315, 0.965, 0.255, 0.965), Skin.of(hide).lift(1).grain(Grain.CLOTH).round(0.02));
        p.part(poly(0.50, 0.40, 0.605, 0.80, 0.685, 0.965, 0.745, 0.965), Skin.of(hide).lift(-1).grain(Grain.CLOTH).round(0.02));
        p.fresh();
        p.part(tube(0.455, 0.175, 0.014, 0.53, 0.31, 0.016), Skin.of(BEAM).round(0.02));
        p.part(tube(0.545, 0.175, 0.014, 0.47, 0.31, 0.016), Skin.of(BEAM).round(0.02));
        for (double x : new double[]{0.055, 0.945}) {
            p.part(tube(x, 0.915, 0.012, x, 0.98, 0.012), Skin.of(BEAM).round(0.02));
        }
    }

    /** A pole with a long violet cloth, a paw on it. */
    private void banner() {
        int cloth = 0x7A4CA8;
        p.part(tube(0.42, 0.07, 0.018, 0.42, 0.975, 0.022), Skin.of(BEAM).grain(Grain.BARK).round(0.02));
        p.part(tube(0.36, 0.125, 0.014, 0.68, 0.125, 0.014), Skin.of(BEAM).round(0.02));
        p.fresh();
        p.part(poly(0.445, 0.135, 0.665, 0.135, 0.665, 0.56, 0.555, 0.49, 0.445, 0.56), Skin.of(cloth).grain(Grain.CLOTH).round(0.02));
        p.flat(oval(0.555, 0.335, 0.045, 0.038), 0xF0E0B0);
        for (int i = -1; i <= 1; i++) {
            p.square(0.555 + i * 0.045, 0.262 + Math.abs(i) * 0.018, 0xF0E0B0);
        }
        p.part(oval(0.42, 0.055, 0.032, 0.032), Skin.of(Tones.GOLD).round(0.02));
    }

    private void rail(double foot, double from, double to, double high) {
        Skin wood = Skin.of(PLANK).grain(Grain.BARK).round(0.02);
        p.fresh();
        for (double y : new double[]{foot - high * 0.80, foot - high * 0.38}) {
            p.part(tube(from, y, 0.012, 0.5, y + 0.006, 0.012, to, y, 0.012), wood);
        }
        int posts = 7;
        for (int i = 0; i < posts; i++) {
            double x = from + (to - from) * i / (posts - 1);
            p.part(tube(x, foot - high, 0.013, x, foot, 0.014), wood.lift(1));
        }
    }
}
