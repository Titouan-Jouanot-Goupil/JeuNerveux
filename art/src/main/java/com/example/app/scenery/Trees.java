package com.example.app.scenery;

import com.example.app.paint.Grain;
import com.example.app.paint.Plate;
import com.example.app.paint.Skin;
import com.example.app.paint.Tones;

import static com.example.app.paint.Shapes.blob;
import static com.example.app.paint.Shapes.oval;
import static com.example.app.paint.Shapes.poly;
import static com.example.app.paint.Shapes.tube;

/** Trees: broad crowns of leaves, pines with or without snow, and dead ones. */
final class Trees {

    private static final double FOOT = 0.93;
    private static final int[] LEAVES = {0x2F8A34, 0x37943A, 0x2A7F3C, 0x46983A};
    private static final int[] NEEDLES = {0x1F6A3C, 0x276F38, 0x1B6044, 0x2B7540};
    private static final int SNOW = 0xEEF5FC, BARK = 0x6E4A2C, GREY_BARK = 0x5C4C3C, MOSS = 0x6C7F3A;

    private final Plate p;
    private final Dice dice;

    private Trees(Plate p, Dice dice) {
        this.p = p;
        this.dice = dice;
    }

    // ---------------------------------------------------------------- leaves

    static void leafy(Plate p, Dice dice, boolean amid) {
        Trees t = new Trees(p, dice);
        int leaf = dice.of(LEAVES);
        if (amid) {
            t.crown(0.50, 0.45, dice.near(0.40, 0.05), dice.near(0.34, 0.04), Tones.mix(LEAVES[0], leaf, 0.7));
            return;
        }
        double lean = dice.near(0, 0.03), wide = dice.near(0.39, 0.03), tall = dice.near(0.33, 0.025);
        t.trunk(0.50, 0.50 + lean, 0.62, 0.060, BARK);
        t.crown(0.50 + lean, 0.73 - tall, wide, tall, leaf);
    }

    /** A trunk with its roots, from the ground up. */
    private void trunk(double foot, double top, double high, double half, int bark) {
        Skin skin = Skin.of(bark).grain(Grain.BARK).round(0.05);
        for (int side : new int[]{-1, 1}) {
            p.part(tube(foot + side * half * 0.5, FOOT - 0.06, half * 0.5, foot + side * half * 1.9, FOOT + 0.005, half * 0.3), skin.soft());
        }
        p.part(tube(foot, FOOT - 0.01, half * 1.2, (foot + top) / 2, (FOOT + high) / 2, half * 0.85, top, high, half * 0.8), skin.soft());
    }

    /** A crown: a dark mass, then clumps of leaves from its far lower rim to its lit top, the higher the lighter. */
    private void crown(double cx, double cy, double rx, double ry, int leaf) {
        double[] rim = new double[28];
        for (int i = 0; i < 14; i++) {
            double a = 2 * Math.PI * i / 14, far = i % 2 == 0 ? 1 : 0.90 + dice.next() * 0.04;
            rim[2 * i] = cx + Math.cos(a) * rx * far;
            rim[2 * i + 1] = cy + Math.sin(a) * ry * far;
        }
        Skin skin = Skin.of(leaf).grain(Grain.LEAVES).round(0.09);
        p.part(blob(rim), skin.lift(-2));
        clumps(cx, cy + ry * 0.12, rx * 0.70, ry * 0.68, 8, rx * 0.34, skin.lift(-1));
        clumps(cx - rx * 0.04, cy - ry * 0.12, rx * 0.46, ry * 0.46, 6, rx * 0.33, skin);
        clumps(cx - rx * 0.16, cy - ry * 0.34, rx * 0.26, ry * 0.24, 3, rx * 0.28, skin.lift(1));
    }

    private void clumps(double cx, double cy, double rx, double ry, int count, double size, Skin skin) {
        double from = dice.next() * 2 * Math.PI;
        for (int i = 0; i < count; i++) {
            double a = from + 2 * Math.PI * i / count, r = size * dice.near(1, 0.16);
            p.part(oval(cx + Math.cos(a) * rx, cy + Math.sin(a) * ry, r, r * 0.80), skin);
        }
    }

    // ---------------------------------------------------------------- needles

    static void pine(Plate p, Dice dice, boolean amid) {
        new Trees(p, dice).conifers(amid, false);
    }

    static void snowPine(Plate p, Dice dice, boolean amid) {
        new Trees(p, dice).conifers(amid, true);
    }

    private void conifers(boolean amid, boolean snow) {
        if (amid) {
            int way = dice.next() < 0.5 ? -1 : 1;
            conifer(0.50 + way * dice.near(0.20, 0.04), dice.near(0.08, 0.04), dice.near(0.60, 0.03), dice.near(0.24, 0.02), 4, snow);
            conifer(0.50 - way * dice.near(0.10, 0.04), dice.near(0.12, 0.05), dice.near(0.80, 0.03), dice.near(0.33, 0.03), 5, snow);
            return;
        }
        double x = dice.near(0.50, 0.015);
        trunk(x, x, 0.70, 0.050, BARK);
        conifer(x, dice.near(0.04, 0.03), 0.83, dice.near(0.36, 0.03), 5, snow);
    }

    private void conifer(double x, double top, double low, double wide, int tiers, boolean snow) {
        int needle = snow ? Tones.mix(dice.any(NEEDLES), 0x3A6A7A, 0.35) : dice.any(NEEDLES);
        for (int i = 0; i < tiers; i++) {
            double at = (i + 1.0) / tiers, y = low - (low - top) * i / (tiers + 0.35), half = wide * (1 - 0.80 * i / tiers), high = (low - top) / tiers * 1.75;
            tier(x + dice.near(0, 0.012), y, half, high, needle, snow, at);
        }
    }

    /** One round of branches: its lower edge in drooping tips, the snow on its shoulders. */
    private void tier(double x, double y, double half, double high, int needle, boolean snow, double at) {
        int tips = 5;
        double[] xy = new double[2 * (2 * tips + 2)];
        xy[0] = x - half * 0.14;
        xy[1] = y - high;
        xy[2] = x + half * 0.14;
        xy[3] = y - high;
        for (int i = 0; i < 2 * tips; i++) {
            double u = 1 - 2.0 * i / (2 * tips - 1), sag = 0.055 * (1 - u * u);
            boolean tip = i % 2 == 0;
            xy[4 + 2 * i] = x + half * u * (tip ? 1 : 0.94);
            xy[5 + 2 * i] = y + sag + (tip ? dice.next() * 0.02 : -0.045);
        }
        Skin skin = Skin.of(needle).grain(Grain.NEEDLES).round(0.10);
        p.fresh();
        p.part(poly(xy), skin.lift(at > 0.7 ? 0 : -1));
        p.mark(poly(x - half * 0.1, y - high, x + half * 0.15, y - high, x + half * 0.05, y, x - half * 0.8, y), skin.tones(), 1);
        if (snow) {
            p.mark(blob(x - half * 0.10, y - high, x + half * 0.16, y - high, x + half * 0.34, y - high * 0.42, x + half * 0.05, y - high * 0.52, x - half * 0.22, y - high * 0.26,
                    x - half * 0.44, y - high * 0.36, x - half * 0.86, y - high * 0.02, x - half * 0.58, y - high * 0.40), Tones.of(SNOW), 0.6);
        }
    }

    // ---------------------------------------------------------------- dead wood

    static void dead(Plate p, Dice dice, boolean amid) {
        Trees t = new Trees(p, dice);
        double lean = dice.near(0, 0.05);
        if (amid) {
            t.thicket(dice.next() < 0.5);
            return;
        }
        Skin bark = Skin.of(Tones.mix(GREY_BARK, 0x4A3A30, dice.next())).grain(Grain.BARK).round(0.05);
        double top = dice.near(0.20, 0.04);
        t.branch(0.51, 0.52, 1, dice.near(0.27, 0.03), dice.near(0.20, 0.04), bark.far());
        t.branch(0.50 + lean * 0.5, 0.60, -1, dice.near(0.26, 0.03), dice.near(0.16, 0.04), bark);
        t.trunk(0.50, 0.50 + lean * 0.5, 0.58, 0.060, GREY_BARK);
        p.part(tube(0.50, 0.70, 0.058, 0.50 + lean * 0.4, 0.46, 0.046, 0.50 + lean, top + 0.10, 0.026, 0.52 + lean * 1.4, top, 0.010), bark.soft());
        t.branch(0.50 + lean, top + 0.20, dice.next() < 0.5 ? 1 : -1, 0.16, 0.12, bark);
        for (int i = 0; i < 3; i++) {
            t.moss(0.31 + 0.17 * i + dice.near(0, 0.02), 0.44 + 0.05 * (i % 2) + dice.near(0, 0.02));
        }
    }

    /** A bare branch with two twigs. */
    private void branch(double x, double y, int way, double far, double up, Skin skin) {
        double ex = x + way * far, ey = y - up;
        p.part(tube(x, y, 0.034, x + way * far * 0.55, y - up * 0.30, 0.024, ex, ey, 0.010), skin.soft());
        p.part(tube(x + way * far * 0.50, y - up * 0.28, 0.018, x + way * far * 0.62, y - up * 1.05, 0.009), skin.soft());
        p.part(tube(x + way * far * 0.72, y - up * 0.52, 0.014, x + way * far * 1.10, y - up * 0.42, 0.008), skin.soft());
    }

    private void moss(double x, double y) {
        p.part(blob(x - 0.035, y, x, y - 0.012, x + 0.035, y, x + 0.018, y + 0.07, x - 0.006, y + 0.13, x - 0.022, y + 0.06), Skin.of(MOSS).grain(Grain.LOCKS));
    }

    /** Deep in the swamp: heaps of moss, and now and then a dead trunk that stands out of them. */
    private void thicket(boolean trunk) {
        heap(0.50, 0.40, 0.36, 4);
        if (trunk) {
            Skin bark = Skin.of(Tones.mix(GREY_BARK, 0x4A3A30, dice.next())).grain(Grain.BARK).round(0.05);
            double x = dice.near(0.50, 0.10), lean = dice.near(0, 0.06), top = dice.near(0.12, 0.05);
            branch(x + lean * 0.5, 0.38, 1, dice.near(0.22, 0.04), 0.17, bark.far());
            branch(x + lean * 0.4, 0.44, -1, dice.near(0.22, 0.04), 0.15, bark);
            p.part(tube(x, 0.66, 0.060, x + lean * 0.4, 0.42, 0.046, x + lean, top, 0.012), bark.soft());
        }
        heap(0.50, 0.64, 0.38, 5);
    }

    private void heap(double cx, double cy, double wide, int count) {
        for (int i = 0; i < count; i++) {
            double at = 2.0 * i / (count - 1) - 1, r = dice.near(0.135, 0.02);
            Skin moss = Skin.of(Tones.mix(MOSS, 0x37431F, 0.45 + 0.4 * dice.next())).grain(Grain.LEAVES);
            p.part(oval(cx + (wide - r) * at, cy - 0.05 * (1 - at * at) + dice.near(0, 0.03), r, r * 0.75), moss.lift(i % 2 - 1).soft());
        }
    }
}
