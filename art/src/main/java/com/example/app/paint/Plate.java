package com.example.app.paint;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.geom.PathIterator;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A picture while it is painted, part over part, the far ones first. Each part is lit from above as if it were
 * round, takes the grain of its skin, and leaves a dark seam and a little shade on the parts it covers.
 */
public final class Plate {

    /**
     * A landmark on a foot: the middle of what it puts on the ground, in shares of the picture.
     *
     * @param leg whose foot it is
     */
    public record Sole(int leg, double x, double y) {
    }

    /** How thick the sole of a foot is, in shares of the picture. */
    private static final double SOLE = 0.012;

    public final int n;
    private final int[] rgb;
    /** The tone each square was painted with, and which layer painted it (0: nothing yet). */
    private final double[] tone;
    private final int[] layer;
    /** A light around the creature, by square: its colour with how strong it is. */
    private final int[] halo;
    private int current = 1;
    /** The colour of the light around the whole creature, or none. */
    private int shine = -1;
    private boolean lined = true;
    /** How the body gives at this moment, or null; a part held in a hand is turned first. */
    private final Warp bend;
    private AffineTransform turned;
    /** The space the parts take, edges of the picture passed or not: left, top, right. */
    private double left = 1, top = 1, right;
    /** The last part painted, and the marks left on the feet. */
    private boolean[] last;
    private final List<Sole> soles = new ArrayList<>();
    /** While a thing that must keep its form is drawn (an eye): how far it is moved as a whole. */
    private double[] pinned;

    /** @param bend how the whole body gives, or null: everything where it is drawn */
    public Plate(int n, Warp bend) {
        this.n = n;
        this.bend = bend;
        rgb = new int[n * n];
        tone = new double[n * n];
        layer = new int[n * n];
        halo = new int[n * n];
    }

    /** At least that many squares, as a share of the picture. */
    public double least(double share, double squares) {
        return Math.max(share, squares / n);
    }

    /** From now on, marks touch only the parts painted after this. */
    public void fresh() {
        current++;
    }

    private boolean in(int x, int y) {
        return x >= 0 && y >= 0 && x < n && y < n;
    }

    private boolean painted(int x, int y) {
        return in(x, y) && layer[y * n + x] > 0;
    }

    // ---------------------------------------------------------------- movement

    /** Draws something turned around a point, by an angle in radians: forward (to the right at the top) above 0. */
    public void turned(double angle, double x, double y, Runnable drawing) {
        turned = angle == 0 ? null : AffineTransform.getRotateInstance(angle, x, y);
        drawing.run();
        turned = null;
    }

    /** Draws something that keeps its form, moved with the body by whole squares: a bent eye would lose some of its few squares. */
    public void pinned(double x, double y, Runnable drawing) {
        double[] at = moved(x, y);
        pinned = new double[]{Math.round((at[0] - x) * n) / (double) n, Math.round((at[1] - y) * n) / (double) n};
        drawing.run();
        pinned = null;
    }

    /** Where a point is once the body has moved. */
    private double[] moved(double x, double y) {
        double[] at = {x, y};
        if (pinned != null) {
            return new double[]{x + pinned[0], y + pinned[1]};
        }
        if (turned != null) {
            turned.transform(at, 0, at, 0, 1);
        }
        if (bend != null) {
            bend.move(at, 0);
        }
        return at;
    }

    private Shape moved(Shape shape) {
        if (bend == null && turned == null && pinned == null) {
            return shape;
        }
        Path2D out = new Path2D.Double(Path2D.WIND_NON_ZERO);
        double[] xy = new double[6];
        for (PathIterator i = shape.getPathIterator(null); !i.isDone(); i.next()) {
            int kind = i.currentSegment(xy);
            for (int at = 0; at < 6; at += 2) {
                double[] to = moved(xy[at], xy[at + 1]);
                xy[at] = to[0];
                xy[at + 1] = to[1];
            }
            switch (kind) {
                case PathIterator.SEG_MOVETO -> out.moveTo(xy[0], xy[1]);
                case PathIterator.SEG_LINETO -> out.lineTo(xy[0], xy[1]);
                case PathIterator.SEG_QUADTO -> out.quadTo(xy[0], xy[1], xy[2], xy[3]);
                case PathIterator.SEG_CUBICTO -> out.curveTo(xy[0], xy[1], xy[2], xy[3], xy[4], xy[5]);
                default -> out.closePath();
            }
        }
        return out;
    }

    // ---------------------------------------------------------------- parts

    public void part(Shape shape, Skin skin) {
        boolean[] mask = mask(shape);
        last = mask;
        reach(shape);
        if (skin.fringe() > 0) {
            fringe(mask, skin.fringe());
        }
        double[] depth = depth(mask);
        double[] height = height(mask, depth, skin.round() * n);
        shade(mask);
        int top = n, bottom = 0;
        for (int i = 0; i < mask.length; i++) {
            if (mask[i]) {
                top = Math.min(top, i / n);
                bottom = Math.max(bottom, i / n);
            }
        }
        boolean[] before = new boolean[n * n];
        for (int i = 0; i < mask.length; i++) {
            before[i] = layer[i] > 0;
        }
        for (int i = 0; i < mask.length; i++) {
            if (!mask[i]) {
                continue;
            }
            int x = i % n, y = i / n;
            double t = lit(height, mask, x, y) + (0.5 - (y - top + 0.5) / (bottom - top + 1)) * 0.9 + skin.shift();
            boolean seam = skin.seam() && seam(mask, before, x, y);
            t += seam ? -2.2 : n < 22 ? 0 : skin.grain().at(x, y, n);
            put(i, skin.tones(), t);
        }
    }

    private void reach(Shape shape) {
        Rectangle2D r = moved(shape).getBounds2D();
        left = Math.min(left, r.getMinX());
        top = Math.min(top, r.getMinY());
        right = Math.max(right, r.getMaxX());
    }

    /** The part just painted is what this leg puts on the ground: marks the middle of its lowest squares. */
    public void sole(int leg) {
        int low = last.length - 1;
        while (low >= 0 && !last[low]) {
            low--;
        }
        if (leg < 0 || low < 0) {
            return;
        }
        double sum = 0, count = 0;
        for (int i = Math.max(0, (int) (low / n - SOLE * n)) * n; i < last.length; i++) {
            if (last[i]) {
                sum += i % n + 0.5;
                count++;
            }
        }
        soles.add(new Sole(leg, sum / count / n, (low / n + 1.0) / n));
    }

    /** The landmarks on its feet, in the order they were painted: the same in every picture of its steps. */
    public List<Sole> soles() {
        return soles;
    }

    /** Where what is painted begins and ends, in shares of the picture: below 0 or above 1, its edge cuts it. */
    public double left() {
        return left;
    }

    public double top() {
        return top;
    }

    public double right() {
        return right;
    }

    private void put(int i, int[] tones, double t) {
        tone[i] = t;
        layer[i] = current;
        rgb[i] = tones[(int) Math.max(0, Math.min(Skin.LAST, Math.round(t)))];
    }

    private boolean[] mask(Shape shape) {
        BufferedImage image = new BufferedImage(n, n, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.fill(AffineTransform.getScaleInstance(n, n).createTransformedShape(moved(shape)));
        g.dispose();
        byte[] dots = ((java.awt.image.DataBufferByte) image.getRaster().getDataBuffer()).getData();
        boolean[] mask = new boolean[n * n];
        for (int i = 0; i < mask.length; i++) {
            mask[i] = dots[i] != 0;
        }
        return mask;
    }

    /** Locks of uneven length under the lower edge. */
    private void fringe(boolean[] mask, int longest) {
        boolean[] from = mask.clone();
        for (int x = 0; x < n; x++) {
            int length = (int) Math.round(Grain.chance(x / 2, 0, 17) * longest * 0.6 + (x % 2 == 0 ? 0.4 : 0) * longest);
            for (int y = 0; y < n - 1; y++) {
                if (from[y * n + x] && !from[(y + 1) * n + x]) {
                    for (int d = 1; d <= length && y + d < n; d++) {
                        mask[(y + d) * n + x] = true;
                    }
                }
            }
        }
    }

    /** How far each square of the part is from its edge, in squares. */
    private double[] depth(boolean[] mask) {
        double[] d = new double[n * n];
        for (int i = 0; i < d.length; i++) {
            d[i] = mask[i] ? 1e6 : 0;
        }
        for (int i = 0; i < d.length; i++) {
            nearer(d, i, -1);
        }
        for (int i = d.length - 1; i >= 0; i--) {
            nearer(d, i, 1);
        }
        return d;
    }

    private void nearer(double[] d, int i, int way) {
        int x = i % n, y = i / n;
        double best = Math.min(at(d, x + way, y) + 1, at(d, x, y + way) + 1);
        best = Math.min(best, Math.min(at(d, x + way, y + way), at(d, x - way, y + way)) + 1.414);
        d[i] = Math.min(d[i], best);
    }

    private double at(double[] d, int x, int y) {
        return in(x, y) ? d[y * n + x] : 0;
    }

    /** The part as a cushion: steep at its edge, flat in the middle, smoothed. */
    private double[] height(boolean[] mask, double[] depth, double round) {
        double most = Math.max(1.5, Math.min(round, Arrays.stream(depth).max().orElse(1)));
        double[] h = new double[n * n];
        for (int i = 0; i < h.length; i++) {
            double in = Math.min(1, (depth[i] - 0.5) / most);
            h[i] = mask[i] ? Math.sqrt(Math.max(0, 1 - (1 - in) * (1 - in))) * most : 0;
        }
        double[] soft = new double[n * n];
        for (int i = 0; i < h.length; i++) {
            if (mask[i]) {
                double sum = 0, count = 0;
                for (int k = 0; k < 9; k++) {
                    int x = i % n + k % 3 - 1, y = i / n + k / 3 - 1;
                    if (in(x, y)) {
                        sum += h[y * n + x];
                        count++;
                    }
                }
                soft[i] = sum / count;
            }
        }
        return soft;
    }

    /** The tone the light from above, a little from the front, gives a square. */
    private double lit(double[] height, boolean[] mask, int x, int y) {
        double here = height[y * n + x];
        double dx = (side(height, mask, x + 1, y, here) - side(height, mask, x - 1, y, here)) / 2;
        double dy = (side(height, mask, x, y + 1, here) - side(height, mask, x, y - 1, here)) / 2;
        double long3 = Math.sqrt(dx * dx + dy * dy + 0.5);
        return Skin.BASE + (dy * 2.1 - dx * 0.75) / long3;
    }

    private double side(double[] height, boolean[] mask, int x, int y, double here) {
        return in(x, y) && mask[y * n + x] ? height[y * n + x] : here - 0.9;
    }

    /** Whether this square is where the part ends over another one, but for its lit upper edge. */
    private boolean seam(boolean[] mask, boolean[] before, int x, int y) {
        return over(mask, before, x, y + 1) || over(mask, before, x - 1, y) || over(mask, before, x + 1, y);
    }

    private boolean over(boolean[] mask, boolean[] before, int x, int y) {
        return in(x, y) && !mask[y * n + x] && before[y * n + x];
    }

    /** The shade a part throws on what lies just under it. */
    private void shade(boolean[] mask) {
        for (int i = n; i < mask.length; i++) {
            if (!mask[i] && layer[i] > 0 && mask[i - n]) {
                rgb[i] = Tones.mix(rgb[i] & 0xFFFFFF, 0x1C1430, 0.28);
            }
        }
    }

    // ---------------------------------------------------------------- marks

    /** Another colour on the parts of this layer, with the light they already have. */
    public void mark(Shape shape, int[] tones) {
        mark(shape, tones, 0);
    }

    public void mark(Shape shape, int[] tones, double lift) {
        boolean[] mask = mask(shape);
        for (int i = 0; i < mask.length; i++) {
            if (mask[i] && layer[i] == current) {
                rgb[i] = tones[(int) Math.max(0, Math.min(Skin.LAST, Math.round(tone[i] + lift)))];
            }
        }
    }

    /** One square of a plain colour. */
    public void square(double x, double y, int colour) {
        double[] at = moved(x, y);
        int sx = (int) Math.floor(at[0] * n), sy = (int) Math.floor(at[1] * n);
        if (in(sx, sy)) {
            rgb[sy * n + sx] = colour;
            layer[sy * n + sx] = Math.max(1, layer[sy * n + sx]);
        }
    }

    /** One square of a plain colour, only where the creature is. */
    public void speck(double x, double y, int colour) {
        double[] at = moved(x, y);
        if (painted((int) Math.floor(at[0] * n), (int) Math.floor(at[1] * n))) {
            square(x, y, colour);
        }
    }

    /** A plain shape, neither lit nor grained (a glint, a pupil, a flame's heart). */
    public void flat(Shape shape, int colour) {
        boolean[] mask = mask(shape);
        reach(shape);
        for (int i = 0; i < mask.length; i++) {
            if (mask[i]) {
                rgb[i] = colour;
                tone[i] = Skin.BASE;
                layer[i] = current;
            }
        }
    }

    /** A light around a place, seen where nothing is painted. */
    public void glow(double x, double y, double reach, int colour) {
        double[] at = moved(x, y);
        double cx = at[0], cy = at[1];
        // Never cut by the edge of the picture
        double r = Math.min(reach, Math.min(Math.min(cx, 1 - cx), Math.min(cy, 1 - cy)));
        for (int i = 0; i < halo.length; i++) {
            double d = Math.hypot((i % n + 0.5) / n - cx, (i / n + 0.5) / n - cy) / r;
            int strength = d < 0.72 ? 95 : d < 1 ? 45 : 0;
            if (strength > halo[i] >>> 24) {
                halo[i] = strength << 24 | colour & 0xFFFFFF;
            }
        }
    }

    /** The whole creature shines: a light that follows its outline. */
    public void shine(int colour) {
        shine = colour;
    }

    /** No line around it: a shade that fades away instead, so that it melts into what lies behind. */
    public void melt(int shade) {
        shine = shade;
        lined = false;
    }

    // ---------------------------------------------------------------- the end

    /** The picture, with an outline darker than what it runs along, and the lights around it. */
    public BufferedImage image() {
        BufferedImage out = new BufferedImage(n, n, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                int i = y * n + x;
                out.setRGB(x, y, layer[i] > 0 ? 0xFF000000 | rgb[i] : outline(x, y));
            }
        }
        return out;
    }

    /** The light around the whole creature, fainter with each step away from it and towards the edge, so that nothing cuts it. */
    private int aura(int x, int y) {
        int reach = shine < 0 ? 0 : Math.max(2, Math.min(6, n / 14));
        double near = reach + 1;
        for (int j = -reach; j <= reach; j++) {
            for (int i = -reach; i <= reach; i++) {
                if (painted(x + i, y + j)) {
                    near = Math.min(near, Math.hypot(i, j));
                }
            }
        }
        double edge = Math.min(1, (1 + Math.min(Math.min(x, y), n - 1 - Math.max(x, y))) / (reach + 1.0));
        return near > reach + 0.5 ? 0 : (int) (edge * (40 + 90 * (reach + 0.5 - near) / reach)) << 24 | shine & 0xFFFFFF;
    }

    private int outline(int x, int y) {
        int[][] around = {{0, -1}, {-1, 0}, {1, 0}, {0, 1}};
        for (int[] d : around) {
            if (lined && painted(x + d[0], y + d[1])) {
                return 0xFF000000 | Tones.mix(Tones.times(rgb[(y + d[1]) * n + x + d[0]], 0.34), 0x140C20, 0.35);
            }
        }
        return halo[y * n + x] != 0 ? halo[y * n + x] : aura(x, y);
    }
}
