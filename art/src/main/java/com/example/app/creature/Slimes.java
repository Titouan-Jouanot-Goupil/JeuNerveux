package com.example.app.creature;

import com.example.app.paint.Grain;
import com.example.app.paint.Plate;
import com.example.app.paint.Skin;
import com.example.app.paint.Tones;

import static com.example.app.paint.Shapes.blob;
import static com.example.app.paint.Shapes.oval;
import static com.example.app.paint.Shapes.poly;
import static com.example.app.paint.Shapes.tube;

/** Slimes, tall then squashed; frogs and toads, sitting then leaping. */
final class Slimes {

    private final Plate p;
    private final Look k;
    private final Coat c;

    private Slimes(Plate p, Look k, Grain grain) {
        this.p = p;
        this.k = k;
        c = new Coat(p, k, grain);
    }

    // ---------------------------------------------------------------- slimes

    static void slime(Plate p, Look k) {
        Slimes a = new Slimes(p, k, Grain.NONE);
        // On its way it leaps, and its whole body gives: only at rest does it swell and sink here
        boolean calm = !k.at().going();
        double w = calm ? k.pose(0.36, 0.41) : 0.36, h = calm ? k.pose(0.50, 0.41) + 0.12 * k.bite() : 0.50, top = 0.965 - h, mid = 0.965 - h * 0.45;
        if (k.has("crystals")) {
            a.crystals(top);
        }
        p.fresh();
        p.part(blob(0.5 - w, 0.90, 0.5 - w * 0.88, mid, 0.5 - w * 0.5, top + 0.05, 0.5, top, 0.5 + w * 0.5, top + 0.05, 0.5 + w * 0.88, mid, 0.5 + w, 0.90, 0.5 + w * 0.7, 0.965, 0.5 - w * 0.7, 0.965),
                a.c.main.round(0.14));
        p.sole(Gait.NEAR_HIND);
        a.inside(w, h, top, mid);
        if (k.has("eyes")) {
            a.face(mid - 0.03);
        }
        if (k.has("fire")) {
            a.crust(w, mid);
            a.c.flames(0.5, top + 0.06, 0.16, 0.20);
        }
        if (k.has("mushroom_cap")) {
            a.cap(w, top);
        }
        if (k.has("glow")) {
            p.shine(k.light());
        }
    }

    /** Clear jelly: brighter low down where the light comes out, a dark heart, bubbles, a wet shine. */
    private void inside(double w, double h, double top, double mid) {
        p.mark(oval(0.5, 0.93, w * 0.86, h * 0.20), c.light.tones(), 0.2);
        p.mark(oval(0.5, 0.97, w * 0.95, h * 0.09), c.dark.tones(), 1);
        p.mark(oval(0.47, mid + h * 0.06, w * 0.42, h * 0.20), Tones.of(Tones.mix(k.main(), k.dark(), 0.45)), 0.2);
        double r = p.least(0.022, 0.7);
        double[][] bubbles = {{0.27, 0.80, 1}, {0.70, 0.86, 1.2}, {0.76, 0.72, 0.8}, {0.37, 0.90, 0.8}, {0.58, 0.76, 0.7}};
        for (double[] b : bubbles) {
            p.mark(oval(b[0], b[1], r * b[2], r * b[2]), c.light.tones(), 0.8);
        }
        p.mark(tube(0.5 - w * 0.62, mid - h * 0.05, p.least(0.020, 0.6), 0.5 - w * 0.48, top + h * 0.20, p.least(0.026, 0.8), 0.5 - w * 0.20, top + h * 0.11, p.least(0.018, 0.6)), Tones.of(Tones.mix(k.light(), Tones.WHITE, 0.5)), 1);
        p.speck(0.5 - w * 0.66, mid + h * 0.10, Tones.WHITE);
    }

    private void face(double y) {
        double r = Math.max(0.048, 1.4 / p.n), one = 1.0 / p.n, open = k.bite();
        for (double x : new double[]{0.52, 0.72}) {
            p.pinned(x, y, () -> {
                p.flat(oval(x, y, r, r * 1.25), Tones.WHITE);
                p.flat(oval(x + r * 0.35, y + r * 0.2, r * 0.6, r * 0.8), Tones.BLACK);
                p.square(x + r * 0.1, y - r * 0.3, Tones.WHITE);
            });
        }
        if (open > 0) {
            p.flat(oval(0.62, y + 0.14, 0.085, 0.03 + 0.05 * open), Tones.times(k.dark(), 0.45));
            return;
        }
        p.flat(tube(0.56, y + 0.11, one * 0.5, 0.62, y + 0.135, one * 0.6, 0.68, y + 0.11, one * 0.5), Tones.times(k.dark(), 0.55));
    }

    private void crystals(double top) {
        for (int i = 0; i < 5; i++) {
            double x = 0.30 + i * 0.10, h = 0.13 + 0.08 * (i % 2) + (i == 2 ? 0.03 : 0), lean = (i - 2) * 0.03, foot = top + 0.10;
            p.part(poly(x - 0.035, foot, x - 0.04 + lean, foot - h * 0.7, x + lean * 1.5, foot - h, x + 0.035 + lean, foot - h * 0.6, x + 0.035, foot), Skin.of(Tones.mix(k.light(), k.main(), 0.3)).round(0.02));
            p.part(poly(x - 0.035, foot, x - 0.04 + lean, foot - h * 0.7, x + lean * 1.5, foot - h, x, foot), c.accent.soft().round(0.02));
        }
    }

    /** Lava cools on the outside: dark plates with fire between them. */
    private void crust(double w, double mid) {
        double[][] plates = {{-0.75, 0.10, 0.17}, {-0.40, -0.12, 0.15}, {0.72, -0.02, 0.14}, {0.02, 0.24, 0.17}, {0.62, 0.24, 0.16}, {-0.45, 0.26, 0.13}, {0.12, -0.17, 0.12}};
        for (double[] a : plates) {
            double x = 0.5 + a[0] * w, y = mid + a[1], r = a[2] * 0.42;
            p.mark(blob(x - r, y, x - r * 0.4, y - r * 0.8, x + r * 0.6, y - r * 0.7, x + r, y + r * 0.1, x + r * 0.3, y + r * 0.8, x - r * 0.6, y + r * 0.7), c.dark.tones(), -0.3);
        }
    }

    private void cap(double w, double top) {
        p.fresh();
        p.part(blob(0.5 - w * 1.05, top + 0.13, 0.5 - w * 0.75, top - 0.06, 0.5, top - 0.17, 0.5 + w * 0.75, top - 0.06, 0.5 + w * 1.05, top + 0.13, 0.5, top + 0.17), c.accent.round(0.13));
        p.mark(tube(0.5 - w, top + 0.13, 0.014, 0.5, top + 0.165, 0.016, 0.5 + w, top + 0.13, 0.014), Tones.of(Tones.mix(k.accent(), k.dark(), 0.6)));
        double[][] spots = {{-0.55, 0.03, 0.05}, {-0.05, -0.08, 0.062}, {0.45, 0.0, 0.048}, {0.15, 0.08, 0.034}, {-0.28, 0.10, 0.030}, {0.75, 0.09, 0.028}};
        for (double[] s : spots) {
            p.mark(oval(0.5 + s[0] * w, top + s[1], s[2], s[2] * 0.75), Tones.of(0xF6F0FF), 0.3);
        }
        for (int i = 0; i < 4; i++) {
            p.square(0.20 + 0.2 * i, top - 0.21 + (i % 2 == 0 ? k.pose(0, 0.05) : k.pose(0.05, 0)), Tones.mix(k.accent(), Tones.WHITE, 0.4));
        }
        double one = 1.0 / p.n;
        for (double x : new double[]{0.55, 0.70}) {
            p.flat(oval(x, top + 0.26, Math.max(0.026, one), Math.max(0.034, one)), Tones.BLACK);
            p.square(x - one * 0.6, top + 0.245, Tones.WHITE);
        }
    }

    // ---------------------------------------------------------------- frogs, toads

    static void frog(Plate p, Look k) {
        Slimes a = new Slimes(p, k, k.has("venom") ? Grain.WARTS : Grain.NONE);
        double far = k.at().flight();
        if (far > 0 && far < 0.6 || k.bite() > 0.5) {
            a.leap();
        } else {
            a.sit(0.10 * Math.sin(Math.PI * far));
        }
    }

    /** On its haunches, on the ground or about to land, its forelegs reaching for it. */
    private void sit(double reach) {
        p.part(tube(0.66, 0.78, 0.045, 0.72 + reach * 0.5, 0.89, 0.028, 0.77 + reach, 0.95, 0.022), c.main.far());
        torso(0, 0);
        p.fresh();
        p.part(blob(0.14, 0.86, 0.20, 0.72, 0.34, 0.70, 0.44, 0.80, 0.40, 0.92, 0.22, 0.95), c.main);
        p.mark(tube(0.20, 0.80, 0.016, 0.30, 0.765, 0.018, 0.38, 0.80, 0.014), c.dark.tones(), 0.4);
        toes(0.22, 0.945, 0.20, c.main);
        p.part(tube(0.60, 0.80, 0.045, 0.60 + reach * 0.5, 0.90, 0.028, 0.63 + reach, 0.94, 0.024), c.main);
        toes(0.60 + reach, 0.95, 0.12, c.main);
    }

    private void leap() {
        p.part(tube(0.30, 0.66, 0.065, 0.17, 0.74, 0.040, 0.14, 0.87, 0.026, 0.03, 0.95, 0.020), c.main.far());
        torso(0.02, -0.12);
        p.part(tube(0.34, 0.66, 0.070, 0.22, 0.78, 0.045, 0.24, 0.89, 0.030, 0.10, 0.955, 0.022), c.main);
        p.part(tube(0.62, 0.68, 0.045, 0.72, 0.75, 0.030, 0.82, 0.74, 0.022), c.main);
        toes(0.80, 0.745, 0.10, c.main);
    }

    private void toes(double x, double y, double wide, Skin skin) {
        p.part(tube(x, y, 0.018, x + wide, y + 0.008, 0.016), skin.round(0.02));
        p.sole(Gait.NEAR_HIND);
        for (int i = 0; i < 3; i++) {
            p.square(x + wide * (0.5 + 0.28 * i), y + 0.015, k.light());
        }
    }

    private void torso(double dx, double dy) {
        p.fresh();
        p.part(blob(0.19 + dx, 0.82 + dy, 0.28 + dx, 0.65 + dy, 0.46 + dx, 0.55 + dy, 0.64 + dx, 0.51 + dy, 0.82 + dx, 0.57 + dy, 0.88 + dx, 0.66 + dy, 0.78 + dx, 0.77 + dy, 0.62 + dx, 0.88 + dy, 0.36 + dx, 0.91 + dy), c.main);
        p.mark(blob(0.44 + dx, 0.86 + dy, 0.66 + dx, 0.70 + dy, 0.90 + dx, 0.67 + dy, 0.80 + dx, 0.84 + dy, 0.60 + dx, 0.98 + dy, 0.40 + dx, 0.98 + dy), c.light.tones(), 0.9);
        double[][] spots = {{0.33, 0.68, 0.032}, {0.43, 0.61, 0.030}, {0.54, 0.60, 0.024}, {0.29, 0.77, 0.024}, {0.46, 0.70, 0.030}, {0.57, 0.67, 0.020}};
        for (double[] s : spots) {
            if (k.has("spots")) {
                p.mark(oval(s[0] + dx, s[1] + dy, s[2] * 1.2, s[2]), c.dark.tones(), 0.1);
            }
            if (k.has("venom") && p.n >= 26) {
                p.mark(oval(s[0] + dx, s[1] + dy, s[2] * 0.5, s[2] * 0.45), c.accent.tones(), 0.5);
            }
        }
        p.mark(tube(0.64 + dx, 0.700 + dy, 0.5 / p.n, 0.78 + dx, 0.675 + dy, 0.5 / p.n, 0.885 + dx, 0.655 + dy, 0.5 / p.n), c.dark.tones(), -2);
        p.speck(0.865 + dx, 0.605 + dy, Tones.times(k.dark(), 0.6));
        if (k.bite() > 0) {
            // Its tongue
            p.part(tube(0.80 + dx, 0.69 + dy, 0.016, 0.93 + dx, 0.70 + dy, 0.014, 0.965, 0.74 + dy, 0.024), Skin.of(0xE05070).round(0.02));
        }
        p.fresh();
        p.part(oval(0.70 + dx, 0.515 + dy, 0.072, 0.068), c.main.grain(Grain.NONE));
        c.eye(0.715 + dx, 0.505 + dy, Math.max(0.042, 1.0 / p.n), k.accent());
    }
}
