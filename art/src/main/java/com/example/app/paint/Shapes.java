package com.example.app.paint;

import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;

/** The shapes parts are cut from, in shares of the picture: 0, 0 is its top left corner and 1, 1 its bottom right one. */
public final class Shapes {

    private static final int FINE = 14;

    private Shapes() {
    }

    public static Shape oval(double cx, double cy, double rx, double ry) {
        return new Ellipse2D.Double(cx - rx, cy - ry, 2 * rx, 2 * ry);
    }

    /** Straight sides from corner to corner. */
    public static Shape poly(double... xy) {
        Path2D p = new Path2D.Double();
        p.moveTo(xy[0], xy[1]);
        for (int i = 2; i < xy.length; i += 2) {
            p.lineTo(xy[i], xy[i + 1]);
        }
        p.closePath();
        return p;
    }

    /** A smooth outline through every point. */
    public static Shape blob(double... xy) {
        int n = xy.length / 2;
        Path2D p = new Path2D.Double();
        p.moveTo(xy[0], xy[1]);
        for (int i = 0; i < n; i++) {
            double[] a = at(xy, i - 1, n), b = at(xy, i, n), c = at(xy, i + 1, n), d = at(xy, i + 2, n);
            p.curveTo(b[0] + (c[0] - a[0]) / 6, b[1] + (c[1] - a[1]) / 6, c[0] - (d[0] - b[0]) / 6, c[1] - (d[1] - b[1]) / 6, c[0], c[1]);
        }
        p.closePath();
        return p;
    }

    private static double[] at(double[] xy, int i, int n) {
        int k = Math.floorMod(i, n);
        return new double[]{xy[2 * k], xy[2 * k + 1]};
    }

    /** A limb, a tail or a neck: a smooth line through points, each with its own half width (x, y, half width, ...). */
    public static Shape tube(double... xyr) {
        int n = xyr.length / 3;
        Path2D p = new Path2D.Double(Path2D.WIND_NON_ZERO);
        for (int i = 0; i < n - 1; i++) {
            for (int s = 0; s <= FINE; s++) {
                double t = s / (double) FINE;
                double r = curve(xyr, i, t, 2, n);
                p.append(oval(curve(xyr, i, t, 0, n), curve(xyr, i, t, 1, n), r, r), false);
            }
        }
        return p;
    }

    /** Where a smooth line through points (x, y, half width, ...) is, from 0 at its first point to 1 at its last: x, y. */
    public static double[] along(double[] xyr, double t) {
        int n = xyr.length / 3;
        double at = t * (n - 1);
        int i = Math.min(n - 2, (int) at);
        return new double[]{curve(xyr, i, at - i, 0, n), curve(xyr, i, at - i, 1, n), curve(xyr, i, at - i, 2, n)};
    }

    private static double curve(double[] v, int i, double t, int part, int n) {
        double a = v[3 * Math.max(0, i - 1) + part], b = v[3 * i + part], c = v[3 * (i + 1) + part], d = v[3 * Math.min(n - 1, i + 2) + part];
        double out = 0.5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t * t * t);
        return part == 2 ? Math.max(Math.min(b, c), Math.min(Math.max(b, c), out)) : out;
    }
}
