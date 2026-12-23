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

/** The camp hut: plank walls under a thatched roof, a hide at the door, light in the window, a painted totem beside it. */
public final class Hut {

    private static final int SQUARES = 68;
    private static final int PLANK = 0x8A5C36, STRAW = 0xD2AA58, POLE = 0x6E4828, HIDE = 0xB4885C, TOTEM = 0x7A5030, LIT = 0xFFC860;

    private final Plate p = new Plate(SQUARES, null);

    private Hut() {
    }

    /** 68 squares a side; its foot is the lowest row, and the upper eighth is empty. */
    public static BufferedImage draw() {
        Hut h = new Hut();
        h.walls();
        h.door();
        h.window();
        h.roof();
        h.totem();
        return h.p.image();
    }

    private void walls() {
        double top = 0.54, foot = 0.985;
        for (int i = 0; i < 9; i++) {
            double x = 0.185 + i * 0.0705;
            p.fresh();
            p.part(poly(x, top, x + 0.0705, top, x + 0.0705, foot - i % 2 * 0.012, x, foot - i % 2 * 0.012), Skin.of(Tones.times(PLANK, 0.92 + 0.06 * (i * 5 % 4))).grain(Grain.BARK).round(0.02));
        }
        // Corner posts
        for (double x : new double[]{0.185, 0.820}) {
            p.fresh();
            p.part(tube(x, top, 0.022, x, foot - 0.01, 0.024), Skin.of(POLE).grain(Grain.BARK).round(0.03));
        }
    }

    private void door() {
        p.fresh();
        p.part(poly(0.395, 0.985, 0.395, 0.72, 0.43, 0.675, 0.585, 0.675, 0.62, 0.72, 0.62, 0.985), Skin.of(POLE).round(0.03));
        p.flat(poly(0.42, 0.985, 0.42, 0.73, 0.445, 0.70, 0.57, 0.70, 0.595, 0.73, 0.595, 0.985), 0x1E140E);
        // The fire inside shows on the floor
        p.flat(poly(0.50, 0.985, 0.53, 0.93, 0.585, 0.93, 0.595, 0.985), 0x5A3016);
        p.fresh();
        p.part(blob(0.415, 0.70, 0.50, 0.695, 0.515, 0.80, 0.475, 0.90, 0.485, 0.955, 0.415, 0.965), Skin.of(HIDE).grain(Grain.HIDE).round(0.05).fringe(1));
        p.mark(tube(0.42, 0.755, 0.008, 0.50, 0.75, 0.008), Tones.of(0xA8402C));
    }

    private void window() {
        p.fresh();
        p.part(poly(0.660, 0.665, 0.785, 0.665, 0.785, 0.785, 0.660, 0.785), Skin.of(POLE).round(0.02));
        p.flat(poly(0.682, 0.687, 0.763, 0.687, 0.763, 0.763, 0.682, 0.763), LIT);
        p.flat(oval(0.722, 0.735, 0.020, 0.018), 0xFFE8A0);
        p.flat(poly(0.716, 0.687, 0.729, 0.687, 0.729, 0.763, 0.716, 0.763), 0x5A3A20);
        p.glow(0.722, 0.725, 0.12, LIT);
    }

    /** Bundles of straw in rows from the eaves up, each over the one under it, and the poles crossed at the top. */
    private void roof() {
        for (int way = -1; way <= 1; way += 2) {
            p.part(tube(0.50 + way * 0.085, 0.150, 0.013, 0.50 - way * 0.035, 0.26, 0.015), Skin.of(POLE).round(0.02));
        }
        int rows = 5;
        for (int r = 0; r < rows; r++) {
            double foot = 0.625 - r * 0.082, top = foot - 0.13, half = 0.455 - r * 0.083, in = half - 0.105;
            p.fresh();
            p.part(blob(0.50 - half, foot, 0.50 - in, top, 0.50, top - 0.015, 0.50 + in, top, 0.50 + half, foot, 0.50 + half * 0.5, foot + 0.014, 0.50, foot + 0.020, 0.50 - half * 0.5, foot + 0.014),
                    Skin.of(Tones.times(STRAW, 0.96 + 0.02 * r)).grain(Grain.LOCKS).round(0.05).fringe(3));
        }
        // The hole for the smoke
        p.flat(oval(0.50, 0.208, 0.040, 0.020), 0x3A281C);
        p.fresh();
        p.part(tube(0.445, 0.232, 0.012, 0.50, 0.240, 0.013, 0.555, 0.232, 0.012), Skin.of(0xA8402C).round(0.02));
    }

    private void totem() {
        double x = 0.082;
        feather(x - 0.035, 0.445, -0.030, 0xF0ECE4);
        feather(x + 0.035, 0.445, 0.030, 0xC8402E);
        p.fresh();
        p.part(tube(x, 0.47, 0.050, x, 0.95, 0.054), Skin.of(TOTEM).grain(Grain.BARK).round(0.06));
        p.part(blob(x - 0.062, 0.54, x - 0.055, 0.44, x, 0.415, x + 0.055, 0.44, x + 0.062, 0.54, x, 0.565), Skin.of(TOTEM).lift(1).round(0.05));
        p.mark(poly(x - 0.07, 0.565, x + 0.07, 0.565, x + 0.07, 0.595, x - 0.07, 0.595), Tones.of(0xC8402E));
        p.mark(poly(x - 0.07, 0.765, x + 0.07, 0.765, x + 0.07, 0.795, x - 0.07, 0.795), Tones.of(0x3C8CC8));
        p.mark(poly(x - 0.07, 0.880, x + 0.07, 0.880, x + 0.07, 0.900, x - 0.07, 0.900), Tones.of(Tones.GOLD));
        face(x, 0.490);
        face(x, 0.690);
    }

    private void feather(double x, double y, double lean, int colour) {
        p.fresh();
        p.part(tube(x, y, 0.010, x + lean * 0.6, y - 0.055, 0.017, x + lean, y - 0.105, 0.007), Skin.of(colour).round(0.02));
    }

    /** Two eyes, a beak and a wide mouth. */
    private void face(double x, double y) {
        for (int way = -1; way <= 1; way += 2) {
            p.flat(oval(x + way * 0.026, y, 0.016, 0.016), 0xF4ECD8);
            p.square(x + way * 0.024, y + 0.002, 0x241810);
        }
        p.flat(poly(x - 0.030, y + 0.040, x + 0.030, y + 0.040, x + 0.020, y + 0.056, x - 0.020, y + 0.056), 0x2E1A12);
        p.flat(oval(x, y + 0.022, 0.009, 0.014), Tones.GOLD);
    }
}
