package com.example.app.paint;

/** How a whole picture gives as it is painted: a body that breathes or leaps, a crown that leans. */
public interface Warp {

    /** Moves a point of the picture (x, y at i, i + 1), in shares of its side. */
    void move(double[] xy, int i);
}
