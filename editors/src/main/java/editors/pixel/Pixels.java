package editors.pixel;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntBinaryOperator;
import java.util.function.IntUnaryOperator;

/**
 * A picture of squares (0xAARRGGBB, 0 = see-through). It never changes: every tool gives a new picture, so an undo step is the
 * picture before and an animation's frames may share one. Pictures here are small (a creature, a tile).
 */
public final class Pixels {

    public final int w, h;
    private final int[] px;

    /**
     * What a stroke draws with: a colour (0 rubs out), a round tip of some squares, the same stroke mirrored left to right or top
     * to bottom, and the only part it may touch (null: the whole picture).
     */
    public record Brush(int argb, int size, boolean mirrorX, boolean mirrorY, Rectangle only) {
        public static Brush of(int argb) {
            return new Brush(argb, 1, false, false, null);
        }
    }

    private Pixels(int w, int h, int[] px) {
        this.w = w;
        this.h = h;
        this.px = px;
    }

    public static Pixels empty(int w, int h) {
        return new Pixels(w, h, new int[w * h]);
    }

    public static Pixels of(BufferedImage image) {
        int w = image.getWidth(), h = image.getHeight();
        int[] px = image.getRGB(0, 0, w, h, null, 0, w);
        for (int i = 0; i < px.length; i++) {
            px[i] = px[i] >>> 24 == 0 ? 0 : px[i];
        }
        return new Pixels(w, h, px);
    }

    /** A picture made square by square. */
    public static Pixels made(int w, int h, IntBinaryOperator colour) {
        Pixels p = empty(w, h);
        for (int i = 0; i < p.px.length; i++) {
            p.px[i] = colour.applyAsInt(i % w, i / w);
        }
        return p;
    }

    public BufferedImage image() {
        BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0, 0, w, h, px, 0, w);
        return image;
    }

    public boolean inside(int x, int y) {
        return x >= 0 && y >= 0 && x < w && y < h;
    }

    /** The colour at a square, 0 outside. */
    public int get(int x, int y) {
        return inside(x, y) ? px[y * w + x] : 0;
    }

    public Rectangle all() {
        return new Rectangle(w, h);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Pixels p && p.w == w && p.h == h && Arrays.equals(p.px, px);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(px);
    }

    // ---------------------------------------------------------------- strokes

    /** A square set on a copy being drawn, with its mirrored ones. */
    private void put(int x, int y, Brush b) {
        one(x, y, b);
        if (b.mirrorX) {
            one(w - 1 - x, y, b);
        }
        if (b.mirrorY) {
            one(x, h - 1 - y, b);
        }
        if (b.mirrorX && b.mirrorY) {
            one(w - 1 - x, h - 1 - y, b);
        }
    }

    private void one(int x, int y, Brush b) {
        if (inside(x, y) && (b.only == null || b.only.contains(x, y))) {
            px[y * w + x] = b.argb;
        }
    }

    private void tip(int x, int y, Brush b) {
        double r = b.size / 2.0, half = b.size % 2 == 0 ? 0.5 : 0;
        int lo = -(b.size / 2);
        for (int dy = lo; dy < lo + b.size; dy++) {
            for (int dx = lo; dx < lo + b.size; dx++) {
                if (b.size < 3 || (dx + half) * (dx + half) + (dy + half) * (dy + half) <= r * r) {
                    put(x + dx, y + dy, b);
                }
            }
        }
    }

    /** A line between two squares, both included (the same square twice: a dot). */
    public Pixels line(int x0, int y0, int x1, int y1, Brush b) {
        Pixels p = copy();
        int n = Math.max(1, Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0)));
        for (int i = 0; i <= n; i++) {
            p.tip((int) Math.round(x0 + (x1 - x0) * i / (double) n), (int) Math.round(y0 + (y1 - y0) * i / (double) n), b);
        }
        return p;
    }

    /** A rectangle between two corners, full or only its border. */
    public Pixels rect(int x0, int y0, int x1, int y1, boolean full, Brush b) {
        Pixels p = copy();
        int l = Math.min(x0, x1), r = Math.max(x0, x1), t = Math.min(y0, y1), d = Math.max(y0, y1);
        for (int y = t; y <= d; y++) {
            for (int x = l; x <= r; x++) {
                if (full || x == l || x == r || y == t || y == d) {
                    p.put(x, y, b);
                }
            }
        }
        return p;
    }

    /** An oval between two corners, full or only its border. */
    public Pixels oval(int x0, int y0, int x1, int y1, boolean full, Brush b) {
        Pixels p = copy();
        int l = Math.min(x0, x1), r = Math.max(x0, x1), t = Math.min(y0, y1), d = Math.max(y0, y1);
        double cx = (l + r) / 2.0, cy = (t + d) / 2.0, rx = (r - l + 1) / 2.0, ry = (d - t + 1) / 2.0;
        for (int y = t; y <= d; y++) {
            for (int x = l; x <= r; x++) {
                if (inOval(x, y, cx, cy, rx, ry) && (full || !inOval(x - 1, y, cx, cy, rx, ry) || !inOval(x + 1, y, cx, cy, rx, ry)
                        || !inOval(x, y - 1, cx, cy, rx, ry) || !inOval(x, y + 1, cx, cy, rx, ry))) {
                    p.put(x, y, b);
                }
            }
        }
        return p;
    }

    private static boolean inOval(int x, int y, double cx, double cy, double rx, double ry) {
        double dx = (x - cx) / rx, dy = (y - cy) / ry;
        return dx * dx + dy * dy <= 1;
    }

    /** The area of one colour around a square, through its four sides, in the brush's colour; its mirrored areas too. */
    public Pixels fill(int x, int y, Brush b) {
        Pixels p = copy();
        p.flood(x, y, b);
        if (b.mirrorX) {
            p.flood(w - 1 - x, y, b);
        }
        if (b.mirrorY) {
            p.flood(x, h - 1 - y, b);
        }
        if (b.mirrorX && b.mirrorY) {
            p.flood(w - 1 - x, h - 1 - y, b);
        }
        return p;
    }

    private void flood(int x, int y, Brush b) {
        int old = get(x, y);
        if (!inside(x, y) || old == b.argb) {
            return;
        }
        Deque<int[]> todo = new ArrayDeque<>();
        todo.push(new int[]{x, y});
        while (!todo.isEmpty()) {
            int[] p = todo.pop();
            if (!inside(p[0], p[1]) || get(p[0], p[1]) != old || b.only != null && !b.only.contains(p[0], p[1])) {
                continue;
            }
            px[p[1] * w + p[0]] = b.argb;
            todo.push(new int[]{p[0] - 1, p[1]});
            todo.push(new int[]{p[0] + 1, p[1]});
            todo.push(new int[]{p[0], p[1] - 1});
            todo.push(new int[]{p[0], p[1] + 1});
        }
    }

    /** Every square of one colour in another one, wherever it is. */
    public Pixels recolour(int from, int to, Rectangle only) {
        return map(only, c -> c == from ? to : c);
    }

    /** Lighter (above 0) or darker (below 0) by a share of the way to white or black; see-through squares stay so. */
    public Pixels shade(double by, Rectangle only) {
        return map(only, c -> shaded(c, by));
    }

    /** How a colour is made lighter (by above 0) or darker. */
    public interface Shade {
        int of(int argb, double by);
    }

    /** The same under a brush: each square of the stroke once. */
    public Pixels shadeLine(int x0, int y0, int x1, int y1, double by, Brush b, Pixels before, Shade shade) {
        Pixels touched = line(x0, y0, x1, y1, new Brush(TOUCHED, b.size, b.mirrorX, b.mirrorY, b.only)), p = copy();
        for (int i = 0; i < px.length; i++) {
            if (touched.px[i] == TOUCHED) {
                p.px[i] = shade.of(before.px[i], by);
            }
        }
        return p;
    }

    /** A colour no picture holds: it marks a stroke's squares. */
    private static final int TOUCHED = 0x01FE00FD;

    public static int shaded(int c, double by) {
        if (c >>> 24 == 0) {
            return c;
        }
        int to = by > 0 ? 255 : 0;
        double k = Math.abs(by);
        int r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255;
        return c & 0xFF000000 | mix(r, to, k) << 16 | mix(g, to, k) << 8 | mix(b, to, k);
    }

    private static int mix(int from, int to, double k) {
        return (int) Math.round(from + (to - from) * k);
    }

    private Pixels map(Rectangle only, IntUnaryOperator of) {
        Pixels p = copy();
        Rectangle r = only == null ? all() : only.intersection(all());
        for (int y = r.y; y < r.y + r.height; y++) {
            for (int x = r.x; x < r.x + r.width; x++) {
                p.px[y * w + x] = of.applyAsInt(px[y * w + x]);
            }
        }
        return p;
    }

    // ---------------------------------------------------------------- the whole picture or a part of it

    /** Where a square of the new picture comes from, in the part being turned or moved. */
    private interface From {
        int[] at(int x, int y);
    }

    private Pixels moved(Rectangle part, From from) {
        Rectangle r = part == null ? all() : part.intersection(all());
        Pixels p = copy();
        for (int y = 0; y < r.height; y++) {
            for (int x = 0; x < r.width; x++) {
                int[] s = from.at(x, y);
                boolean in = s[0] >= 0 && s[1] >= 0 && s[0] < r.width && s[1] < r.height;
                p.px[(r.y + y) * w + r.x + x] = in ? get(r.x + s[0], r.y + s[1]) : 0;
            }
        }
        return p;
    }

    private Rectangle part(Rectangle part) {
        return part == null ? all() : part.intersection(all());
    }

    /** Mirrored left to right. */
    public Pixels flipX(Rectangle part) {
        int last = part(part).width - 1;
        return moved(part, (x, y) -> new int[]{last - x, y});
    }

    /** Mirrored top to bottom. */
    public Pixels flipY(Rectangle part) {
        int last = part(part).height - 1;
        return moved(part, (x, y) -> new int[]{x, last - y});
    }

    /** Turned a quarter clockwise around its middle; what leaves a part that is not square is cut. */
    public Pixels turn(Rectangle part) {
        Rectangle r = part(part);
        // Around the middle, in half squares: (x, y) comes from (y, -x)
        int cx = r.width - 1, cy = r.height - 1;
        return moved(part, (x, y) -> new int[]{Math.floorDiv(cx + (2 * y - cy), 2), Math.floorDiv(cy - (2 * x - cx) + 1, 2)});
    }

    /** Pushed by some squares: what leaves one side is lost, or comes back by the other. */
    public Pixels shift(int dx, int dy, boolean around, Rectangle part) {
        Rectangle r = part(part);
        return moved(part, (x, y) -> around ? new int[]{Math.floorMod(x - dx, r.width), Math.floorMod(y - dy, r.height)}
                : new int[]{x - dx, y - dy});
    }

    /** A copy of a part. */
    public Pixels cut(Rectangle part) {
        Rectangle r = part(part);
        Pixels p = empty(Math.max(1, r.width), Math.max(1, r.height));
        for (int y = 0; y < r.height; y++) {
            System.arraycopy(px, (r.y + y) * w + r.x, p.px, y * p.w, r.width);
        }
        return p;
    }

    /** A part emptied. */
    public Pixels clear(Rectangle part) {
        return map(part, c -> 0);
    }

    /** Another picture laid on this one, its see-through squares leaving what is under. */
    public Pixels paste(Pixels top, int x0, int y0) {
        Pixels p = copy();
        for (int y = 0; y < top.h; y++) {
            for (int x = 0; x < top.w; x++) {
                if (inside(x0 + x, y0 + y) && top.get(x, y) != 0) {
                    p.px[(y0 + y) * w + x0 + x] = top.get(x, y);
                }
            }
        }
        return p;
    }

    /** A line of one colour around the drawing in a part, on the see-through squares that touch it. */
    public Pixels outline(int argb, Rectangle part) {
        Rectangle r = part(part);
        Pixels p = copy();
        for (int y = r.y; y < r.y + r.height; y++) {
            for (int x = r.x; x < r.x + r.width; x++) {
                if (get(x, y) == 0 && (get(x - 1, y) != 0 || get(x + 1, y) != 0 || get(x, y - 1) != 0 || get(x, y + 1) != 0)) {
                    p.px[y * w + x] = argb;
                }
            }
        }
        return p;
    }

    /** The same drawing with more or fewer squares: each new square takes the one under its middle. */
    public Pixels resized(int nw, int nh) {
        Pixels p = empty(nw, nh);
        for (int y = 0; y < nh; y++) {
            for (int x = 0; x < nw; x++) {
                p.px[y * nw + x] = get((int) ((x + 0.5) * w / nw), (int) ((y + 0.5) * h / nh));
            }
        }
        return p;
    }

    /**
     * The same drawing on more or fewer dots, as the game shows it: each dot is the mean of the squares under it, a see-through one
     * counting for less; nothing when less than half of it is painted, so the edges stay sharp.
     */
    public Pixels smooth(int nw, int nh) {
        Pixels p = empty(nw, nh);
        for (int y = 0; y < nh; y++) {
            for (int x = 0; x < nw; x++) {
                p.px[y * nw + x] = mean((double) x * w / nw, (double) y * h / nh, (double) (x + 1) * w / nw, (double) (y + 1) * h / nh);
            }
        }
        return p;
    }

    private int mean(double x0, double y0, double x1, double y1) {
        double a = 0, r = 0, g = 0, b = 0, painted = 0;
        for (int y = (int) y0; y < y1 && y < h; y++) {
            for (int x = (int) x0; x < x1 && x < w; x++) {
                int c = px[y * w + x];
                double part = c >>> 24 == 0 ? 0 : (Math.min(x1, x + 1) - Math.max(x0, x)) * (Math.min(y1, y + 1) - Math.max(y0, y));
                double solid = part * (c >>> 24);
                painted += part;
                a += solid;
                r += solid * (c >> 16 & 255);
                g += solid * (c >> 8 & 255);
                b += solid * (c & 255);
            }
        }
        if (painted * 2 < (x1 - x0) * (y1 - y0) - 1e-9) {
            return 0;
        }
        return (int) Math.round(a / painted) << 24 | (int) Math.round(r / a) << 16 | (int) Math.round(g / a) << 8 | (int) Math.round(b / a);
    }

    /** Its mean colour; of an empty picture, grey. */
    public int mean() {
        long[] sum = new long[4];
        for (int c : px) {
            if (c >>> 24 != 0) {
                sum[3]++;
                for (int i = 0; i < 3; i++) {
                    sum[i] += c >> 8 * i & 255;
                }
            }
        }
        long n = sum[3];
        return n == 0 ? 0xFF808080 : (int) (0xFF000000L | sum[2] / n << 16 | sum[1] / n << 8 | sum[0] / n);
    }

    /** Its colours, the most used first (see-through left out). */
    public List<Integer> colours() {
        Map<Integer, Integer> n = new HashMap<>();
        for (int c : px) {
            if (c != 0) {
                n.merge(c, 1, Integer::sum);
            }
        }
        List<Integer> out = new ArrayList<>(n.keySet());
        out.sort((a, b) -> n.get(b).equals(n.get(a)) ? Integer.compareUnsigned(a, b) : n.get(b) - n.get(a));
        return out;
    }

    public boolean full() {
        return Arrays.stream(px).allMatch(c -> c >>> 24 != 0);
    }

    public boolean blank() {
        return Arrays.stream(px).allMatch(c -> c == 0);
    }

    private Pixels copy() {
        return new Pixels(w, h, px.clone());
    }
}
