package com.example.app.scenery;

import com.example.app.paint.Grain;
import com.example.app.paint.Plate;
import com.example.app.paint.Skin;
import com.example.app.paint.Tones;

import static com.example.app.paint.Shapes.blob;
import static com.example.app.paint.Shapes.poly;
import static com.example.app.paint.Shapes.tube;

/** Rocks: boulders, sandstone, crags under snow, ice, volcanic glass, basalt columns and crystals. Each has a lit side and a dark one. */
final class Rocks {

    private static final double FOOT = 0.94;
    private static final int[] GREY = {0x858A90, 0x7C7F88, 0x8E8C88}, RED = {0xB4603A, 0xA85638, 0xBC6C44}, CRAG = {0x737A86, 0x6A707C, 0x7C828C};
    private static final int SNOW = 0xEEF5FC, MOSS = 0x5E8A3C, ICE = 0x8CC8E4, GLASS = 0x2C2638, GLINT = 0x8A74C8, BASALT = 0x4C4E5A, CRYSTAL = 0x8E68E0;

    private final Plate p;
    private final Dice dice;

    private Rocks(Plate p, Dice dice) {
        this.p = p;
        this.dice = dice;
    }

    // ---------------------------------------------------------------- round and layered stone

    static void boulder(Plate p, Dice dice, boolean amid) {
        Rocks r = new Rocks(p, dice);
        int stone = dice.of(GREY);
        if (amid) {
            int way = dice.next() < 0.5 ? -1 : 1;
            r.stone(0.50 + way * dice.near(0.20, 0.03), dice.near(0.58, 0.04), dice.near(0.20, 0.03), dice.near(0.42, 0.05), dice.any(GREY), 0.35);
            r.stone(0.50 - way * dice.near(0.12, 0.03), dice.near(0.78, 0.04), dice.near(0.29, 0.03), dice.near(0.56, 0.08), stone, 0.4);
            r.stone(0.50 + way * dice.near(0.24, 0.03), dice.near(0.84, 0.03), dice.near(0.14, 0.02), dice.near(0.24, 0.04), dice.any(GREY), 0.3);
            return;
        }
        r.stone(dice.near(0.52, 0.02), FOOT - 0.04, dice.near(0.31, 0.02), dice.near(0.58, 0.05), stone, 0.4);
        r.stone(dice.near(0.29, 0.03), FOOT, 0.13, dice.near(0.22, 0.03), stone, 0.3);
        if (dice.next() < 0.7) {
            r.stone(dice.near(0.73, 0.03), FOOT + 0.005, 0.10, 0.15, stone, 0.3);
        }
        if (dice.next() < 0.6) {
            r.moss(dice.near(0.46, 0.06), 0.55);
        }
    }

    /** One stone on its foot: an uneven outline, its top lit, its right side in the dark, a crack. */
    private void stone(double x, double foot, double half, double high, int colour, double flat) {
        double top = foot - high, l = dice.near(0.80, 0.08), r = dice.near(0.80, 0.08);
        p.fresh();
        p.part(poly(x - half * 0.92, foot, x - half, foot - high * 0.38, x - half * l, top + high * 0.24, x - half * flat, top + high * 0.03, x + half * 0.18, top,
                x + half * flat * 1.4, top + high * 0.09, x + half * r, top + high * 0.32, x + half, foot - high * 0.30, x + half * 0.86, foot), Skin.of(colour).grain(Grain.GRIT).round(0.07));
        double ridge = x + half * dice.near(0.22, 0.10);
        p.mark(poly(x + half * 0.18, top - 0.02, x + half * flat * 1.4, top + high * 0.05, x + half * 1.1, top + high * 0.30, x + half * 1.1, foot + 0.02, ridge + half * 0.18, foot + 0.02,
                ridge, top + high * 0.52), Tones.of(colour), -1.2);
        p.mark(poly(x - half * l, top + high * 0.22, x - half * flat, top - 0.01, x + half * 0.2, top - 0.02, ridge, top + high * 0.50, x - half * 0.45, top + high * 0.36), Tones.of(colour), 0.9);
        if (half * p.n > 7) {
            double cx = x - half * dice.near(0.35, 0.15), cy = top + high * 0.50;
            p.mark(tube(cx, cy, 0.5 / p.n, cx + 0.03, cy + high * 0.14, 0.5 / p.n, cx + 0.01, cy + high * 0.30, 0.45 / p.n), Tones.of(colour), -2.6);
        }
    }

    private void moss(double x, double y) {
        p.mark(blob(x - 0.15, y - 0.03, x - 0.04, y - 0.16, x + 0.10, y - 0.17, x + 0.09, y - 0.08, x + 0.02, y - 0.03, x - 0.06, y + 0.05), Tones.of(MOSS), 0.2);
    }

    static void sandstone(Plate p, Dice dice, boolean amid) {
        Rocks r = new Rocks(p, dice);
        int stone = dice.of(RED);
        if (amid) {
            int way = dice.next() < 0.5 ? -1 : 1;
            r.butte(0.50 + way * dice.near(0.20, 0.04), dice.near(0.60, 0.04), dice.near(0.23, 0.03), dice.near(0.46, 0.06), dice.any(RED));
            r.butte(0.50 - way * dice.near(0.10, 0.04), dice.near(0.84, 0.04), dice.near(0.33, 0.03), dice.near(0.60, 0.08), stone);
            return;
        }
        r.butte(dice.near(0.51, 0.015), FOOT - 0.02, dice.near(0.36, 0.02), dice.near(0.70, 0.04), stone);
        if (dice.next() < 0.6) {
            r.butte(dice.near(0.26, 0.03), FOOT, 0.12, dice.near(0.26, 0.05), stone);
        }
        if (dice.next() < 0.4) {
            r.butte(dice.near(0.77, 0.02), FOOT + 0.005, 0.09, 0.18, stone);
        }
    }

    /** A flat-topped block, in layers worn by the wind. */
    private void butte(double x, double foot, double half, double high, int colour) {
        double top = foot - high, cap = Math.min(0.13, high * 0.28);
        double[] right = new double[12], xy = new double[24];
        for (int i = 0; i < 6; i++) {
            double y = top + cap * 0.6 + (high - cap * 0.6) * i / 5, w = half * (0.80 + 0.20 * i / 5 + (i % 2 == 0 ? 0.05 : -0.05));
            right[2 * i] = x + w * dice.near(1, 0.03);
            right[2 * i + 1] = y;
            xy[2 * i] = x - w * dice.near(1, 0.03);
            xy[2 * i + 1] = y;
        }
        for (int i = 0; i < 6; i++) {
            xy[12 + 2 * i] = right[10 - 2 * i];
            xy[13 + 2 * i] = right[11 - 2 * i];
        }
        p.fresh();
        p.part(poly(xy), Skin.of(colour).grain(Grain.GRIT).round(0.06));
        for (int i = 1; i < 5; i++) {
            double y = top + cap + (high - cap) * (i - 0.4) / 4.4 + dice.near(0, 0.008), h = i % 2 == 0 ? 0.013 : 0.024;
            p.mark(blob(x - half * 1.1, y - h, x, y - h + 0.018, x + half * 1.1, y - h, x + half * 1.1, y + h, x, y + h + 0.018, x - half * 1.1, y + h), Tones.of(i % 2 == 0 ? Tones.mix(colour, 0xF0C090, 0.45) : Tones.times(colour, 0.80)));
        }
        p.mark(poly(x + half * 0.35, top, x + half * 1.2, top, x + half * 1.2, foot + 0.02, x + half * 0.5, foot + 0.02, x + half * 0.42, top + high * 0.5), Tones.of(Tones.times(colour, 0.86)), -1);
        p.fresh();
        p.part(blob(x - half * 0.86, top + cap * 0.55, x - half * 0.45, top + 0.01, x + half * 0.40, top, x + half * 0.86, top + cap * 0.5, x + half * 0.4, top + cap, x - half * 0.45, top + cap), Skin.of(Tones.mix(colour, 0xF0B080, 0.35)).lift(1).round(0.03));
    }

    static void crag(Plate p, Dice dice, boolean amid) {
        Rocks r = new Rocks(p, dice);
        int stone = dice.of(CRAG);
        if (amid) {
            int way = dice.next() < 0.5 ? -1 : 1;
            r.peak(0.50 + way * dice.near(0.20, 0.04), dice.near(0.62, 0.04), dice.near(0.24, 0.03), dice.near(0.52, 0.06), dice.any(CRAG));
            r.peak(0.50 - way * dice.near(0.10, 0.04), dice.near(0.84, 0.04), dice.near(0.33, 0.04), dice.near(0.74, 0.07), stone);
            return;
        }
        r.peak(dice.near(0.70, 0.02), FOOT - 0.05, 0.19, dice.near(0.50, 0.05), stone);
        r.peak(dice.near(0.44, 0.03), FOOT, 0.30, dice.near(0.80, 0.05), stone);
        r.stone(dice.near(0.74, 0.03), FOOT + 0.005, 0.10, 0.17, stone, 0.3);
    }

    /** A steep rock that ends in a point, snow on it. */
    private void peak(double x, double foot, double half, double high, int colour) {
        double top = foot - high, tip = x + half * dice.near(-0.05, 0.2), l = dice.near(0.62, 0.08), r = dice.near(0.55, 0.08);
        p.fresh();
        p.part(poly(x - half, foot, x - half * 0.88, foot - high * 0.34, x - half * l, foot - high * 0.52, x - half * 0.38, top + high * 0.20, tip, top, x + half * 0.26, top + high * 0.16,
                x + half * r, foot - high * 0.56, x + half * 0.92, foot - high * 0.30, x + half, foot), Skin.of(colour).grain(Grain.GRIT).round(0.06));
        double ridge = x + half * 0.10;
        p.mark(poly(tip, top - 0.02, x + half * 0.3, top + high * 0.14, x + half * 1.1, foot - high * 0.3, x + half * 1.1, foot + 0.02, ridge + half * 0.2, foot + 0.02, ridge - half * 0.16, foot - high * 0.38,
                ridge + half * 0.05, foot - high * 0.62), Tones.of(colour), -1.3);
        p.mark(tube(x - half * 0.5, foot - high * 0.40, 0.5 / p.n, x - half * 0.34, foot - high * 0.22, 0.5 / p.n, x - half * 0.44, foot - high * 0.06, 0.45 / p.n), Tones.of(colour), -2.4);
        p.mark(poly(tip, top - 0.03, x + half * 0.34, top + high * 0.20, x + half * 0.22, top + high * 0.30, x + half * 0.10, top + high * 0.21, x - half * 0.06, top + high * 0.36, x - half * 0.20, top + high * 0.24,
                x - half * 0.46, top + high * 0.38, x - half * 0.44, top + high * 0.18), Tones.of(SNOW), 0.4);
    }

    // ---------------------------------------------------------------- what shines

    static void ice(Plate p, Dice dice, boolean amid) {
        Rocks r = new Rocks(p, dice);
        r.shards(5, amid ? dice.near(0.80, 0.05) : FOOT, amid ? dice.near(0.60, 0.12) : 0.72, ICE, 0xFFFFFF, amid ? 1.2 : 0.9);
        if (!amid) {
            p.fresh();
            p.part(blob(0.17, FOOT, 0.26, FOOT - 0.07, 0.42, FOOT - 0.045, 0.58, FOOT - 0.08, 0.76, FOOT - 0.05, 0.84, FOOT, 0.50, FOOT + 0.025), Skin.of(SNOW).round(0.03));
        }
    }

    static void glass(Plate p, Dice dice, boolean amid) {
        new Rocks(p, dice).shards(5, amid ? dice.near(0.80, 0.05) : FOOT, amid ? dice.near(0.55, 0.12) : 0.66, GLASS, GLINT, 1.6);
    }

    static void crystal(Plate p, Dice dice, boolean amid) {
        Rocks r = new Rocks(p, dice);
        double foot = amid ? dice.near(0.80, 0.05) : FOOT;
        r.stone(0.50, foot, 0.28, 0.20, 0x5A4C74, 0.5);
        r.shards(5, foot - 0.05, amid ? dice.near(0.55, 0.12) : 0.70, CRYSTAL, amid ? 0xD8C4FF : 0xFFF4FF, amid ? 1.15 : 0.95);
    }

    /** Pointed blades fanning out of one foot, the far ones first: a lit face, a dark one, a bright edge between them. */
    private void shards(int count, double foot, double high, int colour, int edge, double wide) {
        for (int i = 0; i < count; i++) {
            // The middle one, the tallest, is the nearest but for two small ones
            double side = (i % 2 == 0 ? -1 : 1) * (count - 1 - i) / (double) count, far = Math.abs(side);
            double x = 0.50 + side * 0.24 + dice.near(0, 0.015), tall = high * (1 - 0.50 * far) * dice.near(1, 0.06), half = (0.085 - 0.025 * far) * wide, lean = side * 0.20 + dice.near(0, 0.03);
            double tx = x + lean, ty = foot - tall, sx = x + lean * 0.72, sy = foot - tall * 0.74;
            p.fresh();
            p.part(poly(x - half * 0.8, foot, sx - half, sy, tx, ty, sx + half, sy + 0.02, x + half * 0.8, foot), Skin.of(colour).round(0.03).lift(far > 0.5 ? -1 : 0));
            p.mark(poly(tx, ty - 0.02, sx + half * 1.2, sy, x + half, foot + 0.01, x + half * 0.1, foot + 0.01, sx + half * 0.15, sy + 0.03), Tones.of(colour), -1.4);
            p.mark(poly(tx, ty - 0.02, sx - half * 1.2, sy, sx - half * 0.8, foot - tall * 0.45, sx - half * 0.1, sy + 0.03), Tones.of(colour), 1.2);
            p.mark(tube(tx, ty + 0.02, 0.5 / p.n, sx + half * 0.12, sy + 0.02, 0.5 / p.n, (sx + x) / 2 + half * 0.1, foot - tall * 0.34, 0.4 / p.n), Tones.of(edge));
        }
    }

    static void basalt(Plate p, Dice dice, boolean amid) {
        Rocks r = new Rocks(p, dice);
        double foot = amid ? 0.84 : FOOT;
        double[][] columns = {{0.36, -0.10, 0.52}, {0.62, -0.10, 0.62}, {0.24, -0.04, 0.34}, {0.49, -0.045, 0.60}, {0.74, -0.04, 0.38}, {0.36, 0, 0.30}, {0.61, 0, 0.26}};
        for (double[] c : columns) {
            r.column(c[0], foot + c[1], amid ? dice.near(0.46, 0.13) : dice.near(c[2], 0.06));
        }
    }

    /** A six-sided column: three faces and its top. */
    private void column(double x, double foot, double high) {
        double w = 0.125, top = foot - high, s = 0.036;
        p.fresh();
        p.part(poly(x - w, top, x + w, top, x + w, foot - s, x + w * 0.5, foot, x - w * 0.5, foot, x - w, foot - s), Skin.of(BASALT).grain(Grain.GRIT).round(0.02));
        p.mark(poly(x + w * 0.5, top, x + w * 1.1, top, x + w * 1.1, foot, x + w * 0.5, foot + 0.01), Tones.of(BASALT), -1.3);
        p.mark(poly(x - w * 1.1, top, x - w * 0.5, top, x - w * 0.5, foot + 0.01, x - w * 1.1, foot), Tones.of(BASALT), 0.8);
        p.fresh();
        p.part(poly(x - w, top, x - w * 0.5, top - s, x + w * 0.5, top - s, x + w, top, x + w * 0.5, top + s, x - w * 0.5, top + s), Skin.of(Tones.mix(BASALT, 0xA0A4B4, 0.35)).lift(1).round(0.02));
    }
}
