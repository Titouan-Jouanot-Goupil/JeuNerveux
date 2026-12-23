package com.example.app.creature;

import static com.example.app.creature.Shapes.blob;
import static com.example.app.creature.Shapes.oval;
import static com.example.app.creature.Shapes.poly;
import static com.example.app.creature.Shapes.tube;

/** Small beasts close to the ground: mice and rats, moles, hedgehogs; hares and squirrels sitting on their haunches. */
final class Low {

    private static final int PINK = 0xE0A0A0;

    private final Plate p;
    private final Look k;
    private final Coat c;

    private Low(Plate p, Look k) {
        this.p = p;
        this.k = k;
        c = new Coat(p, k, Grain.FUR);
    }

    // ---------------------------------------------------------------- mice, rats

    static void rat(Plate p, Look k) {
        Low a = new Low(p, k);
        a.wormTail();
        a.feet(0.62, 0.30, a.c.accent);
        p.fresh();
        p.part(blob(0.13, 0.80, 0.17, 0.65, 0.33, 0.55, 0.52, 0.57, 0.67, 0.60, 0.78, 0.67, 0.93, 0.80, 0.86, 0.86, 0.70, 0.90, 0.40, 0.94, 0.18, 0.92), a.c.main);
        p.mark(blob(0.24, 0.88, 0.50, 0.86, 0.72, 0.83, 0.93, 0.84, 0.80, 1, 0.24, 1), a.c.light.tones(), 1);
        a.c.pattern(0.40, 0.74, 0.25, 0.16);
        p.part(blob(0.16, 0.82, 0.22, 0.70, 0.34, 0.70, 0.40, 0.82, 0.34, 0.93, 0.20, 0.93), a.c.main);
        a.c.spine(0.2, 0.63, 0.02, 0.35, 0.57, 0.02, 0.55, 0.58, 0.02);
        a.ratHead();
    }

    private void wormTail() {
        double s = k.pose(0, 0.03);
        double[] line = {0.20, 0.86, 0.030, 0.09, 0.90, 0.022, 0.04, 0.78 + s, 0.018, 0.10, 0.66 + s, 0.014};
        p.fresh();
        p.part(tube(line), k.has("tail_thin") ? Skin.of(k.accent()) : c.dark);
        c.rings(line, 9, Tones.of(Tones.times(k.accent(), 0.75)));
    }

    private void feet(double front, double hind, Skin skin) {
        double s = k.pose(0, 0.06);
        p.part(tube(front - s * 0.6, 0.90, 0.022, front + 0.04 - s, 0.95, 0.018), skin.far());
        p.part(tube(front + 0.06 + s * 0.6, 0.89, 0.022, front + 0.11 + s, 0.95, 0.020), skin);
        p.part(tube(hind - s, 0.93, 0.024, hind + 0.10 - s, 0.95, 0.020), skin);
    }

    private void ratHead() {
        p.part(oval(0.60, 0.57, 0.055, 0.06), c.main.far());
        p.fresh();
        p.part(oval(0.655, 0.585, 0.075, 0.08), c.main);
        p.mark(oval(0.662, 0.592, 0.045, 0.052), Tones.of(k.accent()));
        c.eye(0.775, 0.70, 0.026, 0x3A1414);
        p.flat(oval(0.93, 0.79, p.least(0.022, 0.8), p.least(0.02, 0.7)), Tones.mix(k.accent(), 0xE07080, 0.4));
        p.speck(0.88, 0.855, Tones.times(k.dark(), 0.6));
        if (p.n >= 26) {
            p.square(0.885, 0.875, Tones.WHITE);
        }
        c.whiskers(0.86, 0.80, 0.045);
        if (k.has("crown")) {
            c.crown(0.71, 0.565, 0.085);
        }
    }

    // ---------------------------------------------------------------- moles

    static void mole(Plate p, Look k) {
        Low a = new Low(p, k);
        double s = k.pose(0, 0.05);
        p.part(tube(0.16, 0.84, 0.022, 0.07, 0.80 - s * 0.5, 0.016), Skin.of(PINK));
        a.spade(0.60 - s, a.c.accent.far());
        p.part(tube(0.24 - s, 0.93, 0.024, 0.32 - s, 0.95, 0.020), a.c.accent);
        p.fresh();
        p.part(blob(0.11, 0.80, 0.17, 0.63, 0.36, 0.54, 0.58, 0.57, 0.76, 0.68, 0.86, 0.79, 0.80, 0.88, 0.58, 0.94, 0.30, 0.95, 0.15, 0.92), a.c.main);
        p.mark(blob(0.22, 0.90, 0.50, 0.89, 0.78, 0.85, 0.70, 1, 0.22, 1), a.c.light.tones(), 0.8);
        a.c.pattern(0.42, 0.74, 0.28, 0.16);
        p.part(tube(0.80, 0.79, 0.055, 0.88, 0.80, 0.036, 0.94, 0.79, 0.026), a.c.accent.soft());
        p.speck(0.95, 0.785, Tones.BLACK);
        a.c.eye(0.745, 0.715, k.has("glow_eyes") ? 0.018 : 0.012, 0x1A1010);
        a.c.whiskers(0.84, 0.82, 0.04);
        a.spade(0.62 + s, a.c.accent);
    }

    /** A hand made for digging. */
    private void spade(double x, Skin skin) {
        p.fresh();
        p.part(oval(x + 0.04, 0.91, 0.075, 0.05), skin.round(0.04));
        for (int i = 0; i < 4; i++) {
            p.part(tube(x + 0.055 + i * 0.018, 0.88 + i * 0.022, 0.014, x + 0.115 + i * 0.012, 0.895 + i * 0.024, 0.008), Skin.of(Tones.BONE));
        }
    }

    // ---------------------------------------------------------------- hedgehogs

    static void hedgehog(Plate p, Look k) {
        Low a = new Low(p, k);
        a.feet(0.60, 0.28, a.c.light.lift(-1));
        p.fresh();
        // It sniffs as it goes: its feet hardly show under the quills
        double up = k.pose(0, p.least(0.025, 1));
        p.part(blob(0.55, 0.62, 0.70, 0.64, 0.82, 0.76 - up / 2, 0.94, 0.835 - up, 0.90, 0.885 - up, 0.70, 0.93, 0.30, 0.94, 0.25, 0.80), a.c.light);
        a.quills();
        p.part(oval(0.655, 0.68, 0.045, 0.05), a.c.light.lift(-1));
        a.c.eye(0.765, 0.775 - up / 2, 0.022, 0x1A1010);
        p.flat(oval(0.94, 0.84 - up, p.least(0.024, 0.8), p.least(0.022, 0.7)), Tones.BLACK);
        p.speck(0.86, 0.885 - up, Tones.times(k.dark(), 0.7));
    }

    /** Rows of quills, the far ones first, dark with pale tips. */
    private void quills() {
        p.part(blob(0.08, 0.84, 0.12, 0.66, 0.30, 0.52, 0.52, 0.51, 0.66, 0.60, 0.62, 0.76, 0.52, 0.90, 0.28, 0.93, 0.12, 0.92), c.dark);
        for (int row = 0; row < 4; row++) {
            int many = 9 - row;
            for (int i = 0; i < many; i++) {
                double a = Math.PI * (1.08 - 0.92 * (i + 0.5 * (row % 2)) / (many - 1)), r = 1.0 - row * 0.24;
                double x = 0.37 + 0.27 * r * Math.cos(a), y = 0.80 - 0.27 * r * Math.sin(a), s = 0.085;
                double tx = x - 0.05 + 0.6 * s * Math.cos(a), ty = y - s * (0.45 + 0.55 * Math.sin(a));
                p.part(tube(x, y, p.least(0.016, 0.6), tx, ty, p.least(0.007, 0.5)), c.main.grain(Grain.NONE).lift(row % 2));
                p.square(tx, ty, k.light());
            }
        }
    }

    // ---------------------------------------------------------------- hares, squirrels

    static void hare(Plate p, Look k) {
        Low a = new Low(p, k);
        double s = k.pose(0, 1), up = 0.03 * s;
        a.sittingTail(up);
        p.part(tube(0.60, 0.72, 0.045, 0.64 + 0.05 * s, 0.84, 0.028, 0.66 + 0.06 * s, 0.94, 0.024), a.c.main.far());
        p.fresh();
        p.part(blob(0.17, 0.80 - up, 0.24, 0.60 - up, 0.42, 0.49 - up, 0.58, 0.47 - up, 0.67, 0.58 - up, 0.66, 0.76, 0.58, 0.90, 0.36, 0.95, 0.21, 0.92), a.c.main);
        p.mark(blob(0.60, 0.56, 0.70, 0.60, 0.68, 0.88, 0.50, 0.96, 0.52, 0.80), a.c.light.tones(), 0.8);
        a.c.pattern(0.38, 0.68, 0.20, 0.17);
        a.c.spine(0.24, 0.62 - up, 0.02, 0.36, 0.53 - up, 0.02, 0.50, 0.48 - up, 0.02);
        p.part(blob(0.18, 0.80, 0.26, 0.67, 0.40, 0.67, 0.48, 0.80, 0.42, 0.93, 0.24, 0.94), a.c.main);
        p.part(tube(0.30 - 0.06 * s, 0.945, 0.028, 0.50 - 0.06 * s, 0.945, 0.024), a.c.light);
        p.part(tube(0.57, 0.72, 0.045, 0.60 + 0.03 * s, 0.84, 0.028, 0.63 + 0.03 * s, 0.945, 0.024), a.c.main);
        a.hareHead(0.70, 0.43 - up);
    }

    private void sittingTail(double up) {
        p.fresh();
        if (k.has("tail_bushy")) {
            p.part(tube(0.24, 0.88, 0.05, 0.10, 0.76, 0.075, 0.10, 0.54 - up, 0.095, 0.22, 0.36 - up, 0.085, 0.15, 0.24 - up, 0.05), c.main.grain(Grain.LOCKS));
            p.mark(tube(0.03, 0.72, 0.03, 0.02, 0.50, 0.035, 0.10, 0.27, 0.035), c.light.tones(), 0.3);
        } else {
            p.part(oval(0.16, 0.84, 0.06, 0.06), Skin.of(Tones.WHITE).grain(Grain.FUR));
        }
    }

    private void hareHead(double hx, double hy) {
        double hr = 0.115;
        hareEar(hx + 0.01, hy - hr * 0.7, true);
        p.fresh();
        p.part(blob(hx - hr, hy + hr * 0.1, hx - hr * 0.4, hy - hr * 0.85, hx + hr * 0.5, hy - hr * 0.6, hx + hr * 1.3, hy + hr * 0.25, hx + hr * 1.1, hy + hr * 0.75, hx, hy + hr * 0.95), c.main);
        p.mark(oval(hx + hr * 0.8, hy + hr * 0.75, hr * 0.8, hr * 0.42), c.light.tones(), 0.8);
        p.mark(oval(hx + hr * 0.35, hy - hr * 0.05, hr * 0.38, hr * 0.38), c.light.tones());
        hareEar(hx - 0.05, hy - hr * 0.6, false);
        c.eye(hx + hr * 0.35, hy - hr * 0.05, 0.026, 0x4A2010);
        p.flat(oval(hx + hr * 1.28, hy + hr * 0.28, p.least(0.018, 0.7), p.least(0.014, 0.5)), 0xD87880);
        c.whiskers(hx + hr * 1.0, hy + hr * 0.5, 0.04);
        c.headgear(hx, hy, hr);
    }

    private void hareEar(double x, double y, boolean far) {
        Skin skin = far ? c.main.far() : c.main;
        p.fresh();
        if (k.has("ears_long")) {
            double lean = k.pose(0, 0.05) + (far ? -0.02 : 0);
            p.part(tube(x, y + 0.03, 0.026, x - 0.03 - lean, y - 0.13, 0.036, x - 0.07 - lean * 1.6, y - 0.29, 0.014), skin);
            if (!far) {
                p.mark(tube(x - 0.005, y - 0.04, 0.010, x - 0.03 - lean, y - 0.14, 0.017, x - 0.06 - lean * 1.5, y - 0.24, 0.007), Tones.of(Tones.mix(k.accent(), PINK, 0.5)));
            }
        } else {
            p.part(poly(x - 0.035, y + 0.04, x - 0.03, y - 0.09, x + 0.035, y + 0.02), skin);
            p.part(tube(x - 0.028, y - 0.07, 0.5 / p.n, x - 0.04, y - 0.13, 0.5 / p.n), c.dark);
        }
    }
}
