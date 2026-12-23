package com.example.app.creature;

import static com.example.app.creature.Shapes.poly;
import static com.example.app.creature.Shapes.tube;

import java.awt.geom.Path2D;

/** Wings: of feathers, for the birds, and of skin between long fingers, for bats and dragons. */
final class Wings {

    private final Plate p;

    Wings(Plate p) {
        this.p = p;
    }

    /**
     * A wing of feathers from the shoulder, raised or lowered, `size` long: long flight feathers behind, a row of shorter ones over
     * them, small ones along the arm.
     */
    void feathered(double x, double y, boolean up, double size, Skin flight, Skin cover) {
        double wx = x - size * (up ? 0.18 : 0.10), wy = y + size * (up ? -0.40 : 0.42);
        p.fresh();
        feathers(x, y, wx, wy, up, size, 9, flight);
        feathers(x, y, wx, wy, up, size * 0.55, 7, cover.lift(-1));
        p.part(tube(x + size * 0.02, y, size * 0.13, (x + wx) / 2 + size * 0.03, (y + wy) / 2, size * 0.12, wx, wy, size * 0.075), cover.grain(Grain.FEATHERS).soft());
    }

    /** One row: each feather starts on the arm; the first point to the tail, the last where the wing ends. */
    private void feathers(double x, double y, double wx, double wy, boolean up, double length, int many, Skin skin) {
        double back = Math.toRadians(up ? 185 : 165), tip = Math.toRadians(up ? 230 : 112);
        int count = p.n < 36 ? Math.max(4, many * 2 / 3) : many;
        for (int i = 0; i < count; i++) {
            double t = i / (double) (count - 1), a = back + (tip - back) * t, l = length * (0.52 + 0.30 * t);
            double fx = x + (wx - x) * t, fy = y + (wy - y) * t, ex = fx + Math.cos(a) * l, ey = fy + Math.sin(a) * l;
            double w = p.least(length * 0.085, 0.8);
            p.part(tube(fx, fy, w * 0.8, (fx + ex) / 2, (fy + ey) / 2, w, ex, ey, w * 0.5), skin.lift(i % 2 == 0 ? 0 : -1).round(0.03));
        }
    }

    /**
     * A wing of skin: the arm goes to a wrist, long fingers open from it and the skin hangs between their tips in curves.
     *
     * @param tips where each finger ends, from the farthest one to the one nearest the body, in shares of the size
     */
    void skin(double x, double y, double size, double[] wrist, double[][] tips, Skin bone, Skin skin) {
        double wx = x + wrist[0] * size, wy = y + wrist[1] * size;
        Path2D web = new Path2D.Double();
        web.moveTo(x, y);
        web.lineTo(wx, wy);
        double px = wx, py = wy;
        for (int i = 0; i < tips.length; i++) {
            double tx = x + tips[i][0] * size, ty = y + tips[i][1] * size;
            if (i == 0) {
                web.lineTo(tx, ty);
            } else {
                // The edge hangs towards the wrist between two fingers
                web.quadTo((px + tx) / 2 * 0.72 + wx * 0.28, (py + ty) / 2 * 0.72 + wy * 0.28, tx, ty);
            }
            px = tx;
            py = ty;
        }
        web.quadTo((px + x) / 2 * 0.8 + wx * 0.2, (py + y) / 2 * 0.8 + wy * 0.2, x, y + size * 0.10);
        web.closePath();
        p.fresh();
        p.part(web, skin.round(0.05));
        double thin = p.least(size * 0.016, 0.55);
        for (double[] t : tips) {
            double tx = x + t[0] * size, ty = y + t[1] * size;
            p.part(tube(wx, wy, thin * 1.5, (wx + tx) / 2 + size * 0.015, (wy + ty) / 2 - size * 0.02, thin * 1.2, tx, ty, thin), bone.grain(Grain.NONE).round(0.02).soft());
        }
        p.part(tube(x, y, size * 0.055, (x + wx) / 2 + size * 0.03, (y + wy) / 2, size * 0.04, wx, wy, size * 0.032), bone.round(0.03));
        p.part(poly(wx - size * 0.02, wy, wx + size * 0.035, wy - size * 0.09, wx + size * 0.035, wy), Skin.of(Tones.BONE).round(0.02));
    }
}
