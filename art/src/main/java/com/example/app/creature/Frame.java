package com.example.app.creature;

import com.example.app.paint.Plate;

import java.util.List;
import java.util.function.Function;

/**
 * How a creature is fitted into its square: made a little smaller and moved aside when a tail, an ear or a leg would be cut by
 * the edge in one of its pictures. All of them are fitted alike, on the same ground, so nothing jumps from one to the next.
 *
 * @param scale how much smaller it is drawn, 1 as it is
 * @param aside how far it is moved to the right, in shares of the square
 */
record Frame(double scale, double aside) {

    static final Frame WHOLE = new Frame(1, 0);
    /** Where the feet stand: the one height that stays. */
    static final double GROUND = 0.965;
    /** Kept free at each side for the outline; squares a side of the pictures it is measured on. */
    private static final double EDGE = 0.01;
    static final int SQUARES = 48;

    /** The frame that holds all these pictures whole. */
    static Frame around(List<Moment> moments, Function<Moment, Plate> drawing) {
        double left = 0, right = 1, top = 0;
        for (Moment m : moments) {
            Plate p = drawing.apply(m);
            left = Math.min(left, p.left());
            right = Math.max(right, p.right());
            top = Math.min(top, p.top());
        }
        double scale = Math.min(1, (GROUND - EDGE) / (GROUND - top));
        if (left < 0 || right > 1) {
            scale = Math.min(scale, (1 - 2 * EDGE) / (right - left));
        }
        double from = 0.5 + (left - 0.5) * scale, to = 0.5 + (right - 0.5) * scale;
        return scale == 1 ? WHOLE : new Frame(scale, left < 0 && from < EDGE ? EDGE - from : right > 1 && to > 1 - EDGE ? 1 - EDGE - to : 0);
    }

    /** Moves a point (x, y at i, i + 1) to where it is in the square. */
    void fit(double[] xy, int i) {
        xy[i] = 0.5 + (xy[i] - 0.5) * scale + aside;
        xy[i + 1] = GROUND - (GROUND - xy[i + 1]) * scale;
    }
}
