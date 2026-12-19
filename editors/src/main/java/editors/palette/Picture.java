package editors.palette;

import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * The edited picture: RGB pixels (no alpha) in an image the canvas draws directly, the drawing tools, and undo by
 * changed rectangle (a stroke keeps only the pixels it changed, before and after).
 */
final class Picture {

    final int w, h;
    final BufferedImage image;
    final int[] px;

    private record Change(int x0, int y0, int x1, int y1, int[] before, int[] after) {
    }

    private final Deque<Change> undo = new ArrayDeque<>(), redo = new ArrayDeque<>();
    private static final int MAX_UNDO = 300;
    private int[] strokeStart;
    private int bx0, by0, bx1, by1;
    private boolean dirty;

    Picture(BufferedImage src) {
        w = src.getWidth();
        h = src.getHeight();
        image = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        px = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                px[y * w + x] = src.getRGB(x, y) & 0xFFFFFF;
            }
        }
    }

    boolean inside(int x, int y) {
        return x >= 0 && y >= 0 && x < w && y < h;
    }

    int get(int x, int y) {
        return px[y * w + x];
    }

    boolean dirty() {
        return dirty;
    }

    void saved() {
        dirty = false;
    }

    /** Starts a stroke: everything drawn until {@link #end} is one undo step. */
    void begin() {
        if (strokeStart == null) {
            strokeStart = px.clone();
            bx0 = w;
            by0 = h;
            bx1 = -1;
            by1 = -1;
        }
    }

    /** Ends the stroke; returns whether it changed a pixel. */
    boolean end() {
        if (strokeStart == null) {
            return false;
        }
        int[] start = strokeStart;
        strokeStart = null;
        if (bx1 < bx0) {
            return false;
        }
        int cw = bx1 - bx0 + 1, ch = by1 - by0 + 1;
        int[] before = new int[cw * ch], after = new int[cw * ch];
        boolean changed = false;
        for (int y = 0; y < ch; y++) {
            System.arraycopy(start, (by0 + y) * w + bx0, before, y * cw, cw);
            System.arraycopy(px, (by0 + y) * w + bx0, after, y * cw, cw);
        }
        for (int i = 0; i < before.length && !changed; i++) {
            changed = before[i] != after[i];
        }
        if (changed) {
            undo.push(new Change(bx0, by0, bx1, by1, before, after));
            while (undo.size() > MAX_UNDO) {
                undo.removeLast();
            }
            redo.clear();
            dirty = true;
        }
        return changed;
    }

    boolean undo() {
        return move(undo, redo, true);
    }

    boolean redo() {
        return move(redo, undo, false);
    }

    private boolean move(Deque<Change> from, Deque<Change> to, boolean back) {
        if (from.isEmpty()) {
            return false;
        }
        Change c = from.pop();
        int cw = c.x1 - c.x0 + 1;
        int[] src = back ? c.before : c.after;
        for (int y = c.y0; y <= c.y1; y++) {
            System.arraycopy(src, (y - c.y0) * cw, px, y * w + c.x0, cw);
        }
        to.push(c);
        dirty = true;
        return true;
    }

    private void set(int x, int y, int rgb) {
        if (inside(x, y)) {
            px[y * w + x] = rgb;
            bx0 = Math.min(bx0, x);
            by0 = Math.min(by0, y);
            bx1 = Math.max(bx1, x);
            by1 = Math.max(by1, y);
        }
    }

    /** A round dot of the given size (1 = one pixel) centred on x, y. */
    void dot(int x, int y, int size, int rgb) {
        if (size <= 1) {
            set(x, y, rgb);
            return;
        }
        double r = size / 2.0;
        int lo = -(size / 2), hi = lo + size - 1;
        for (int dy = lo; dy <= hi; dy++) {
            for (int dx = lo; dx <= hi; dx++) {
                double cx = dx + (size % 2 == 0 ? 0.5 : 0), cy = dy + (size % 2 == 0 ? 0.5 : 0);
                if (cx * cx + cy * cy <= r * r) {
                    set(x + dx, y + dy, rgb);
                }
            }
        }
    }

    /** A line of dots from (x0, y0) to (x1, y1). */
    void line(int x0, int y0, int x1, int y1, int size, int rgb) {
        int dx = Math.abs(x1 - x0), dy = -Math.abs(y1 - y0), sx = x0 < x1 ? 1 : -1, sy = y0 < y1 ? 1 : -1, err = dx + dy;
        while (true) {
            dot(x0, y0, size, rgb);
            if (x0 == x1 && y0 == y1) {
                return;
            }
            int e2 = 2 * err;
            if (e2 >= dy) {
                err += dy;
                x0 += sx;
            }
            if (e2 <= dx) {
                err += dx;
                y0 += sy;
            }
        }
    }

    void rect(int x0, int y0, int x1, int y1, int rgb) {
        for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) {
            for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
                set(x, y, rgb);
            }
        }
    }

    /** Fills the area of one exact colour around (x, y), through its four sides. */
    void fill(int x, int y, int rgb) {
        if (!inside(x, y)) {
            return;
        }
        int old = get(x, y);
        if (old == rgb) {
            return;
        }
        Deque<int[]> todo = new ArrayDeque<>();
        todo.push(new int[]{x, y});
        while (!todo.isEmpty()) {
            int[] p = todo.pop();
            int l = p[0], r = p[0], row = p[1];
            if (get(l, row) != old) {
                continue;
            }
            while (l > 0 && get(l - 1, row) == old) {
                l--;
            }
            while (r < w - 1 && get(r + 1, row) == old) {
                r++;
            }
            for (int i = l; i <= r; i++) {
                set(i, row, rgb);
                if (row > 0 && get(i, row - 1) == old) {
                    todo.push(new int[]{i, row - 1});
                }
                if (row < h - 1 && get(i, row + 1) == old) {
                    todo.push(new int[]{i, row + 1});
                }
            }
        }
    }
}
