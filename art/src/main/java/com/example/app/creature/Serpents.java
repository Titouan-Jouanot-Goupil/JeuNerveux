package com.example.app.creature;

import com.example.app.paint.Grain;
import com.example.app.paint.Plate;
import com.example.app.paint.Skin;
import com.example.app.paint.Tones;

import static com.example.app.paint.Shapes.along;
import static com.example.app.paint.Shapes.blob;
import static com.example.app.paint.Shapes.oval;
import static com.example.app.paint.Shapes.poly;
import static com.example.app.paint.Shapes.tube;

/** What has no legs: snakes and eels, great worms, hydras. */
final class Serpents {

    private final Plate p;
    private final Look k;
    private final Coat c;

    private Serpents(Plate p, Look k, Grain grain) {
        this.p = p;
        this.k = k;
        c = new Coat(p, k, grain);
    }

    static void draw(Plate p, Look k) {
        if (k.has("worm")) {
            new Serpents(p, k, Grain.HIDE).worm();
        } else if (k.has("multi")) {
            new Serpents(p, k, Grain.SCALES).hydra();
        } else {
            new Serpents(p, k, k.has("fins") ? Grain.NONE : Grain.SCALES).snake();
        }
    }

    // ---------------------------------------------------------------- snakes, eels

    private void snake() {
        double fat = 0.062;
        double[] tail = {0.015, 0.83, 0.010, 0.09, 0.92, 0.026, 0.20, 0.90, 0.042, 0.29, 0.80, 0.052};
        double[] body = {0.27, 0.82, 0.052, 0.38, 0.755, fat, 0.50, 0.88, fat, 0.63, 0.885, fat, 0.72, 0.76, 0.056, 0.72, 0.62, 0.050, 0.78, 0.53, 0.048};
        if (k.at().going()) {
            ripple(tail);
            ripple(body);
        }
        if (k.has("fins")) {
            fin(body);
        }
        p.fresh();
        p.part(tube(tail), c.main);
        if (k.has("rattle")) {
            for (int i = 0; i < 4; i++) {
                p.part(oval(0.045 - i * 0.003 + 0.012 * k.flutter(0, 1), tail[1] + 0.03 - i * 0.045, 0.028 - i * 0.004, 0.026), c.light.round(0.03));
            }
        }
        p.part(tube(body), c.main);
        p.mark(tube(0.38, body[4] + 0.055, 0.018, 0.50, body[7] + 0.06, 0.018, 0.65, body[10] + 0.055, 0.018, 0.775, 0.77, 0.020, 0.77, 0.62, 0.020, 0.83, 0.56, 0.02), c.light.tones(), 0.8);
        diamonds(tail, 3);
        diamonds(body, 8);
        if (k.has("crystals")) {
            shards(body);
        }
        snakeHead();
    }

    /** On the move, what lies on the ground takes the form of a wave that runs back along the body, and so stays where it is on the ground. */
    private void ripple(double[] line) {
        for (int i = 0; i < line.length; i += 3) {
            double part = Math.max(0, Math.min(1, (0.74 - line[i]) / 0.10));
            line[i + 1] += part * (0.843 + 0.060 * k.at().wave(-line[i] / k.at().gait().stride()) - line[i + 1]);
        }
    }

    /** The pattern along the back. */
    private void diamonds(double[] line, int many) {
        for (int i = 0; i < many; i++) {
            double[] at = along(line, (i + 0.5) / many);
            double r = at[2] * 0.62, y = at[1] - at[2] * 0.25;
            p.mark(poly(at[0] - r, y, at[0], y - r * 0.9, at[0] + r, y, at[0], y + r * 0.8), c.dark.tones(), 0.2);
            if (p.n >= 30) {
                p.mark(oval(at[0], y, r * 0.35, r * 0.3), k.has("venom") ? c.accent.tones() : c.light.tones());
            }
        }
    }

    private void fin(double[] body) {
        for (int i = 0; i < 12; i++) {
            double[] at = along(body, 0.04 + 0.88 * i / 11);
            p.part(poly(at[0] - 0.045, at[1], at[0] - 0.05, at[1] - at[2] - 0.075, at[0] + 0.035, at[1] - at[2] * 0.6), c.accent.lift(i % 2 - 1).round(0.03));
        }
    }

    private void shards(double[] body) {
        for (int i = 0; i < 7; i++) {
            double[] at = along(body, 0.06 + 0.8 * i / 6);
            double h = 0.10 + 0.05 * (i % 2), y = at[1] - at[2] * 0.5;
            p.part(poly(at[0] - 0.026, y, at[0] - 0.03, y - h, at[0] + 0.026, y), Skin.of(Tones.mix(k.light(), k.main(), 0.25)).round(0.02));
        }
    }

    private void snakeHead() {
        double hx = 0.83, hy = 0.49, flick = k.pose(0, 0.02);
        p.part(tube(0.95, hy + 0.045, 0.5 / p.n, 0.985, hy + 0.05 + flick, 0.5 / p.n), Skin.of(0xD83040));
        p.square(0.99, hy + 0.025 + flick, 0xD83040);
        c.jaw(hx - 0.03, hy + 0.055, hx + 0.09, hy + 0.055, 0.026, c.light.lift(-1));
        p.fresh();
        p.part(blob(hx - 0.11, hy + 0.01, hx - 0.07, hy - 0.075, hx + 0.03, hy - 0.075, hx + 0.125, hy + 0.0, hx + 0.125, hy + 0.045, hx + 0.01, hy + 0.085, hx - 0.08, hy + 0.075), c.main);
        p.mark(blob(hx - 0.08, hy + 0.05, hx + 0.02, hy + 0.045, hx + 0.13, hy + 0.035, hx + 0.08, hy + 0.12, hx - 0.08, hy + 0.12), c.light.tones(), 0.8);
        p.mark(tube(hx - 0.04, hy + 0.042, 0.5 / p.n, hx + 0.12, hy + 0.032, 0.5 / p.n), c.dark.tones(), -2);
        p.mark(tube(hx - 0.10, hy - 0.01, 0.6 / p.n, hx + 0.03, hy - 0.03, 0.6 / p.n), c.dark.tones(), 0);
        c.eye(hx + 0.04, hy - 0.025, Math.max(0.024, 0.8 / p.n), k.accent());
        p.speck(hx + 0.115, hy, Tones.BLACK);
        if (k.has("venom")) {
            p.square(hx + 0.085, hy + 0.055, Tones.WHITE);
        }
        if (k.has("horns")) {
            p.part(tube(hx - 0.03, hy - 0.06, 0.018, hx - 0.09, hy - 0.14, 0.008), Skin.of(Tones.BONE));
        }
        if (k.has("fins")) {
            p.part(poly(hx - 0.05, hy + 0.02, hx - 0.15, hy - 0.05, hx - 0.14, hy + 0.10), c.accent);
        }
    }

    // ---------------------------------------------------------------- great worms

    private void worm() {
        double[] body = {0.02, 0.93, 0.022, 0.12, 0.885, 0.075, 0.26, 0.85, 0.105, 0.42, 0.83, 0.120, 0.58, 0.76, 0.128, 0.70, 0.62, 0.128, 0.77, 0.47, 0.125};
        // It draws itself along: a swelling runs back through its body
        for (int i = 3; i < body.length - 6; i += 3) {
            double w = k.at().wave(-body[i] / k.at().gait().stride());
            body[i + 1] -= 0.028 * w;
            body[i + 2] *= 1 + 0.11 * w;
        }
        int rings = Math.max(8, Math.min(17, p.n / 4));
        if (k.has("ice")) {
            for (int i = 0; i < 8; i++) {
                double[] at = along(body, 0.12 + 0.10 * i);
                double h = 0.13 + 0.05 * (i % 2);
                p.part(poly(at[0] - 0.05, at[1] - at[2] * 0.6, at[0] - 0.09, at[1] - at[2] - h, at[0] + 0.035, at[1] - at[2] * 0.7), Skin.of(Tones.mix(k.light(), Tones.WHITE, 0.4)).round(0.02));
            }
        }
        p.fresh();
        p.part(tube(body), c.main.round(0.13));
        p.mark(tube(0.10, 0.95, 0.03, 0.42, 0.94, 0.045, 0.66, 0.84, 0.045, 0.85, 0.60, 0.04, 0.89, 0.50, 0.03), c.light.tones(), 0.8);
        c.rings(body, rings, c.dark.tones());
        for (int i = 1; i < rings && k.has("glow_eyes"); i++) {
            double[] at = along(body, (i + 0.5) / rings);
            p.mark(oval(at[0] - at[2] * 0.1, at[1] - at[2] * 0.15, p.least(0.012, 0.6), p.least(0.012, 0.6)), c.accent.tones(), 1);
        }
        for (int i = 0; i < 5 && k.has("horns"); i++) {
            double[] at = along(body, 0.30 + 0.12 * i);
            p.part(poly(at[0] - 0.035, at[1] - at[2] * 0.7, at[0] - 0.09, at[1] - at[2] - 0.075, at[0] + 0.03, at[1] - at[2] * 0.75), Skin.of(Tones.BONE).round(0.02));
        }
        maw(0.80, 0.41);
    }

    /** A round mouth, ring in ring of teeth. */
    private void maw(double x, double y) {
        for (int i = -1; i <= 1 && k.has("horns"); i += 2) {
            p.part(tube(x + i * 0.05 - 0.02, y - 0.10, 0.032, x + i * 0.14 - 0.02, y - 0.22, 0.022, x + i * 0.10, y - 0.35, 0.007), Skin.of(Tones.BONE).round(0.03));
        }
        p.fresh();
        double open = 1 + 0.16 * k.bite() - 0.22 * Math.max(0, -k.at().blow());
        p.part(oval(x, y, 0.155 * open, 0.150 * open), c.main.round(0.06));
        p.part(oval(x + 0.025, y + 0.005, 0.120 * open, 0.115 * open), Skin.of(Tones.mix(k.accent(), 0xA04050, 0.6)).round(0.05));
        p.flat(oval(x + 0.035, y + 0.01, 0.072 * open, 0.068 * open), 0x24101C);
        double r = p.least(0.017, 0.6);
        for (int ring = 0; ring < (p.n < 40 ? 1 : 2); ring++) {
            int many = p.n < 40 ? 7 : 12 - ring * 4;
            double wide = (0.100 - ring * 0.045) * open;
            for (int i = 0; i < many; i++) {
                double a = 2 * Math.PI * (i + 0.5 * ring + k.pose(0, 0.3)) / many, cx = x + 0.028, cy = y + 0.008;
                double ox = cx + Math.cos(a) * wide, oy = cy + Math.sin(a) * wide, ix = cx + Math.cos(a) * (wide - 0.038), iy = cy + Math.sin(a) * (wide - 0.038);
                p.flat(poly(ox - Math.sin(a) * r, oy + Math.cos(a) * r, ix, iy, ox + Math.sin(a) * r, oy - Math.cos(a) * r), 0xF4ECD4);
            }
        }
        if (k.has("glow_eyes")) {
            c.eye(x - 0.06, y - 0.105, 0.018, k.accent());
            c.eye(x + 0.03, y - 0.13, 0.018, k.accent());
        }
    }

    // ---------------------------------------------------------------- hydras

    private void hydra() {
        double s = k.pose(-0.015, 0.015);
        p.part(tube(0.30, 0.80, 0.09, 0.14, 0.88, 0.055, 0.03, 0.80 + s, 0.012), c.main);
        hydraNeck(new double[]{0.44, 0.66, 0.075, 0.32, 0.50, 0.055, 0.35 - s, 0.32, 0.046, 0.42 - s, 0.22, 0.042}, c.main.far());
        hydraNeck(new double[]{0.52, 0.64, 0.080, 0.53, 0.45, 0.058, 0.60 + s, 0.29, 0.048, 0.66 + s, 0.16, 0.044}, c.main);
        for (int i = 0; i < 2; i++) {
            Moment.Step f = k.foot(i == 0 ? Gait.NEAR_HIND : Gait.FAR_HIND);
            p.part(tube(0.34 + i * 0.24, 0.84, 0.055, 0.35 + i * 0.24 + f.x(), 0.93 - f.up(), 0.045), c.main.far());
            p.sole(f.leg());
        }
        p.fresh();
        p.part(blob(0.17, 0.80, 0.24, 0.66, 0.42, 0.60, 0.60, 0.62, 0.70, 0.74, 0.66, 0.88, 0.44, 0.93, 0.24, 0.91), c.main);
        p.mark(blob(0.34, 0.90, 0.50, 0.78, 0.66, 0.68, 0.76, 0.80, 0.60, 1, 0.34, 1), c.light.tones(), 0.8);
        c.thorns(new double[]{0.20, 0.72, 0.02, 0.32, 0.64, 0.02, 0.46, 0.61, 0.02}, 0, 1, 0.07, c.accent);
        for (int i = 0; i < 2; i++) {
            Moment.Step f = k.foot(i == 0 ? Gait.FAR_HIND : Gait.NEAR_HIND);
            double x = 0.27 + i * 0.27, foot = x + f.x();
            p.part(tube(x, 0.82, 0.065, foot + 0.02, 0.925 - f.up(), 0.050), c.main);
            p.sole(f.leg());
            for (int t = 0; t < 3; t++) {
                p.square(foot + t * 0.03, 0.965 - f.up(), Tones.BONE);
            }
        }
        hydraNeck(new double[]{0.60, 0.72, 0.082, 0.72, 0.62, 0.060, 0.70 - s, 0.48, 0.050, 0.78 - s, 0.40, 0.046}, c.main);
    }

    private void hydraNeck(double[] line, Skin skin) {
        int e = line.length - 3;
        double hx = line[e] + 0.045, hy = line[e + 1];
        p.fresh();
        p.part(tube(line), skin);
        c.rings(line, 9, c.dark.tones());
        c.thorns(line, 0.25, 0.95, 0.045, c.accent.lift(skin.shift()));
        double open = 0.022 + 0.055 * k.bite();
        p.part(tube(hx - 0.02, hy + 0.035, 0.028, hx + 0.09, hy + 0.055 + open, 0.014), c.light.lift(skin.shift() - 1));
        p.fresh();
        p.part(blob(hx - 0.075, hy, hx - 0.03, hy - 0.06, hx + 0.045, hy - 0.05, hx + 0.12, hy + 0.005, hx + 0.11, hy + 0.04, hx - 0.02, hy + 0.05), skin);
        for (int i = 0; i < 2; i++) {
            p.square(hx + 0.055 + i * 0.045, hy + 0.05, Tones.WHITE);
        }
        c.eye(hx + 0.025, hy - 0.018, 0.017, k.accent());
        p.part(tube(hx - 0.03, hy - 0.045, 0.014, hx - 0.09, hy - 0.10, 0.006), c.accent.lift(skin.shift()));
    }
}
