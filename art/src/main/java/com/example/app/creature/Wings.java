package com.example.app.creature;

import static com.example.app.paint.Shapes.along;
import static com.example.app.paint.Shapes.poly;
import static com.example.app.paint.Shapes.tube;
import com.example.app.paint.Grain;
import com.example.app.paint.Plate;
import com.example.app.paint.Skin;
import com.example.app.paint.Tones;

import java.awt.geom.Path2D;

/** Wings: of feathers, for the birds, and of skin between long fingers, for bats and dragons. */
final class Wings {

    private final Plate p;

    Wings(Plate p) {
        this.p = p;
    }

    /**
     * A wing of feathers from the shoulder, `size` long: long flight feathers behind, a row of shorter ones over them, small ones
     * along the arm. Between up and down the wing comes towards the eye, so it looks shorter.
     */
    void feathered(double x, double y, Beat b, double size, Skin flight, Skin cover) {
        double long1 = size * b.open();
        double wx = x - long1 * between(b.lift(), 0.18, 0.10), wy = y + long1 * between(b.lift(), -0.40, 0.42);
        p.fresh();
        feathers(x, y, wx, wy, b.ends(), long1, 9, flight);
        feathers(x, y, wx, wy, b.ends(), long1 * 0.55, 7, cover.lift(-1));
        p.part(tube(x + size * 0.02, y, size * 0.13, (x + wx) / 2 + size * 0.03, (y + wy) / 2, size * 0.12, wx, wy, size * 0.075), cover.grain(Grain.FEATHERS).soft());
    }

    private static double between(double lift, double up, double down) {
        double t = (1 - lift) / 2;
        return up * (1 - t) + down * t;
    }

    /** One row: each feather starts on the arm; the first point to the tail, the last where the wing ends. */
    private void feathers(double x, double y, double wx, double wy, double lift, double length, int many, Skin skin) {
        int count = p.n < 36 ? Math.max(4, many * 2 / 3) : many;
        for (int i = 0; i < count; i++) {
            double t = i / (double) (count - 1), l = length * (0.52 + 0.30 * t), up = Math.toRadians(185 + 45 * t), down = Math.toRadians(165 - 53 * t);
            double fx = x + (wx - x) * t, fy = y + (wy - y) * t;
            double ex = fx + between(lift, Math.cos(up), Math.cos(down)) * l, ey = fy + between(lift, Math.sin(up), Math.sin(down)) * l;
            double w = p.least(length * 0.085, 0.8);
            p.part(tube(fx, fy, w * 0.8, (fx + ex) / 2, (fy + ey) / 2, w, ex, ey, w * 0.5), skin.lift(i % 2 == 0 ? 0 : -1).round(0.03));
        }
    }

    /** A long narrow wing, for a bird that glides for days: short feathers all along a thin arm, to a pointed end. */
    void narrow(double x, double y, Beat b, double reach, double chord, Skin flight, Skin cover) {
        double l = reach * b.open(), end = b.ends();
        double[] arm = {x, y, chord * 0.55, x + l * 0.05, y - b.lift() * l * 0.48, chord * 0.42, x - l * (0.42 - 0.18 * Math.abs(end)), y - end * l, p.least(0.008, 0.5)};
        p.fresh();
        int many = Math.max(6, p.n / 4);
        for (int i = many - 1; i >= 0; i--) {
            double t = i / (double) (many - 1);
            double[] at = along(arm, t);
            double reachBack = chord * (1.25 - 0.55 * t), slant = end * chord * (0.10 + 0.75 * t);
            p.part(tube(at[0], at[1], p.least(0.012, 0.7), at[0] - reachBack, at[1] - slant, p.least(0.010, 0.6)), flight.lift(i % 2 == 0 ? 0 : -1).round(0.03));
        }
        p.part(tube(arm), cover.grain(Grain.FEATHERS).soft());
    }

    /**
     * A wing of skin: the arm goes to a wrist, long fingers open from it and the skin hangs between their tips in curves.
     *
     * @param up   where each finger ends when the wing is raised, from the farthest one to the one nearest the body, in shares of
     *             the size; `down`: when it is lowered
     */
    void skin(double x, double y, double size, Beat b, double[] wristUp, double[] wristDown, double[][] up, double[][] down, Skin bone, Skin skin) {
        double[][] tips = new double[up.length][];
        for (int i = 0; i < up.length; i++) {
            tips[i] = between(up[i], down[i], (1 - b.ends()) / 2, b.open());
        }
        skin(x, y, size, between(wristUp, wristDown, b.lowered(), 1), tips, bone, skin);
    }

    private static double[] between(double[] from, double[] to, double part, double open) {
        return new double[]{(from[0] + (to[0] - from[0]) * part) * open, (from[1] + (to[1] - from[1]) * part) * open};
    }

    private void skin(double x, double y, double size, double[] wrist, double[][] tips, Skin bone, Skin skin) {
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
