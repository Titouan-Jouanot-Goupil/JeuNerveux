package editors.tile;

import editors.pixel.Drawing;
import editors.pixel.Pixels;

import java.util.List;
import java.util.stream.IntStream;

/**
 * Borders made by the editor: round corners and waves, to keep or to paint over. Two corners side by side must meet: the line
 * they share is the same in every case (the waves that go round with each tile), and only the inside of a corner has waves of its own.
 */
final class Waves {

    /**
     * @param height how far the waves go, in tiles
     * @param rim    squares of the tile's darker line along the border
     */
    record Style(double height, int rim) {
    }

    private static final double ROUND = 0.3;
    private static final int LOOKS = 2, STEPS = 4;

    private Waves() {
    }

    /** Is the tile itself there? u and v go from the middle of the first tile to the middle of the next, across a corner. */
    private static boolean own(int around, double u, double v, double height, int look) {
        double su = rounded(u), sv = rounded(v);
        double top = (around & 1) * (1 - su) + (around >> 1 & 1) * su, bottom = (around >> 2 & 1) * (1 - su) + (around >> 3 & 1) * su;
        double full = top * (1 - sv) + bottom * sv;
        double shared = Math.sin(2 * Math.PI * u) - Math.sin(2 * Math.PI * v) * 0.8 + 0.2 * Math.sin(4 * Math.PI * (u + v));
        double inside = 16 * u * (1 - u) * v * (1 - v) * (noise(u * 2, v * 2, around * 31 + look * 977) - 0.5) * 4;
        return full > 0.5 + height * (shared * 0.55 + inside);
    }

    /** Between a slant (a diagonal shore is a line, a lone tile is pointed) and a step (it is round, the shore a stair). */
    private static double rounded(double t) {
        return t + (t * t * (3 - 2 * t) - t) * ROUND;
    }

    /** The whole border picture as a map: is the tile itself on this square? */
    private static boolean[][] map(int n, double height, int look) {
        int all = Edge.SIDE * n;
        boolean[][] own = new boolean[all][all];
        for (int y = 0; y < all; y++) {
            for (int x = 0; x < all; x++) {
                double cx = (x + 0.5) / n - 0.5, cy = (y + 0.5) / n - 0.5;      // from the middle of the first tile
                int col = (int) Math.floor(cx), row = (int) Math.floor(cy);
                own[y][x] = own(Edge.around(col, row), cx - col, cy - row, height, look);
            }
        }
        return own;
    }

    /** Squares from this one to the nearest of the other side, going round; `far` when there is none that near. */
    private static double distance(boolean[][] own, int x, int y, int far) {
        int n = own.length;
        double best = far;
        for (int dy = -far; dy <= far; dy++) {
            for (int dx = -far; dx <= far; dx++) {
                if (own[Math.floorMod(y + dy, n)][Math.floorMod(x + dx, n)] != own[y][x]) {
                    best = Math.min(best, Math.hypot(dx, dy));
                }
            }
        }
        return best;
    }

    /** Two looks of a border, so that a long straight line does not repeat at each tile. */
    static Drawing border(int n, Style s) {
        return Tiles.drawing(Edge.SIDE * n, 4, IntStream.range(0, LOOKS).mapToObj(look -> List.of(edge(n, s, look))).toList());
    }

    /** The same waves with foam that comes and goes, for a liquid along what covers it. */
    static Drawing shore(int n, Style s, int colour) {
        return Tiles.drawing(Edge.SIDE * n, 4, IntStream.range(0, LOOKS).mapToObj(look ->
                IntStream.range(0, STEPS).mapToObj(step -> shore(n, s.height, colour, look, step, STEPS)).toList()).toList());
    }

    /** A picture that sways and comes back: the frames of a liquid. They still meet their neighbours, since the sway goes round. */
    static List<Pixels> flow(Pixels p) {
        return IntStream.range(0, STEPS).mapToObj(step -> Pixels.made(p.w, p.h, (x, y) -> {
            double turn = 2 * Math.PI * step / STEPS;
            int dx = (int) Math.round(p.w / 14.0 * (Math.sin(2 * Math.PI * y / p.h + turn) - Math.sin(2 * Math.PI * y / p.h)));
            int dy = (int) Math.round(p.h / 20.0 * (Math.cos(2 * Math.PI * x / p.w + turn) - Math.cos(2 * Math.PI * x / p.w)));
            return p.get(Math.floorMod(x + dx, p.w), Math.floorMod(y + dy, p.h));
        })).toList();
    }

    /** The border of a tile over the ground beside it. */
    private static Pixels edge(int n, Style s, int look) {
        boolean[][] own = map(n, s.height, look);
        return Pixels.made(Edge.SIDE * n, Edge.SIDE * n, (x, y) ->
                !own[y][x] ? 0 : distance(own, x, y, s.rim + 2) < s.rim + 0.5 ? Edge.OWN_DARKER : Edge.OWN);
    }

    /** What a liquid shows along the ground that covers it: foam at the line, then a ripple that goes away, a picture a step. */
    private static Pixels shore(int n, double height, int colour, int look, int step, int steps) {
        boolean[][] own = map(n, height, look);
        double reach = n * 0.3, ripple = 1.5 + reach * step / steps;
        return Pixels.made(Edge.SIDE * n, Edge.SIDE * n, (x, y) -> {
            if (own[y][x]) {
                return colour | 0xFF000000;      // under the ground beside: no gap where its border was painted narrower
            }
            double d = distance(own, x, y, (int) reach + 3), broken = noise(x * 6.0 / n, y * 6.0 / n, 71 + look);
            if (d < 1.2 + n / 32.0 + broken) {
                return colour & 0xFFFFFF | 0xE0000000;
            }
            boolean line = Math.abs(d - ripple) < n / 30.0 && broken > 0.3;
            return line ? colour & 0xFFFFFF | (int) (0xA0 * (1 - step / (double) steps)) << 24 : 0;
        });
    }

    /** Smooth chance between 0 and 1. */
    private static double noise(double x, double y, int seed) {
        int x0 = (int) Math.floor(x), y0 = (int) Math.floor(y);
        double fx = x - x0, fy = y - y0;
        fx = fx * fx * (3 - 2 * fx);
        fy = fy * fy * (3 - 2 * fy);
        return (chance(x0, y0, seed) * (1 - fx) + chance(x0 + 1, y0, seed) * fx) * (1 - fy)
                + (chance(x0, y0 + 1, seed) * (1 - fx) + chance(x0 + 1, y0 + 1, seed) * fx) * fy;
    }

    private static double chance(int x, int y, int seed) {
        long h = seed * 0x9E3779B97F4A7C15L + x * 0x632BE59BD9B4E019L + y * 0x85157AF5L;
        h = (h ^ h >>> 31) * 0xBF58476D1CE4E5B9L;
        return ((h ^ h >>> 29) & 0xFFFFFF) / (double) 0xFFFFFF;
    }
}
