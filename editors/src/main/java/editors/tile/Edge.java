package editors.tile;

import editors.pixel.Pixels;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Point;

/**
 * How the border of a tile is painted: one picture of 4 x 4 tiles, some of them the tile itself, the others the ground beside it.
 * Going round (the last column touches the first), its 16 corners show each way four tiles can meet, once. So a border is painted
 * as one small island, and the project cuts out of it the corner it needs, from the middle of a tile to the middle of the next.
 * <p>
 * See-through squares show the ground beside; the three colours below show the tile's own picture; any other colour is itself.
 */
final class Edge {

    static final int SIDE = 4, CASES = 16;
    static final int OWN = 0xFFFF00FF, OWN_DARKER = 0xFFC000C0, OWN_LIGHTER = 0xFFFF80FF;

    private static final double SHADE = 0.22;
    private static final String[] MAP = {"..#.", "###.", ".###", ".#.."};

    private Edge() {
    }

    /** A square of a border as it shows, where the tile's own picture has this colour. */
    static int shown(int c, int own) {
        return switch (c) {
            case OWN -> own;
            case OWN_DARKER -> Pixels.shaded(own, -SHADE);
            case OWN_LIGHTER -> Pixels.shaded(own, SHADE);
            default -> c;
        };
    }

    /** Lighter or darker: the tile's own picture has one step each way. */
    static int shade(int c, double by) {
        return switch (c) {
            case OWN -> by > 0 ? OWN_LIGHTER : OWN_DARKER;
            case OWN_DARKER -> by > 0 ? OWN : c;
            case OWN_LIGHTER -> by > 0 ? c : OWN;
            default -> Pixels.shaded(c, by);
        };
    }

    /** Is this tile of the picture the tile itself? */
    static boolean own(int col, int row) {
        return MAP[Math.floorMod(row, SIDE)].charAt(Math.floorMod(col, SIDE)) == '#';
    }

    /** A tile's picture all over the border's picture, to lie behind it. */
    static Pixels repeated(Pixels tile) {
        return Pixels.made(SIDE * tile.w, SIDE * tile.h, (x, y) -> tile.get(x % tile.w, y % tile.h));
    }

    /** The straight lines the border would follow without waves, n squares a tile. */
    static void outline(Graphics2D g, int n) {
        g.setColor(new Color(255, 255, 255, 170));
        for (int i = 0; i < CASES; i++) {
            int c = i % SIDE, r = i / SIDE;
            if (own(c, r) != own(c - 1, r)) {
                g.drawLine(c * n, r * n, c * n, r * n + n);
            }
            if (own(c, r) != own(c, r - 1)) {
                g.drawLine(c * n, r * n, c * n + n, r * n);
            }
        }
    }

    /** Which of the four tiles around the corner at the bottom right of a tile are the tile itself: 1, 2 above, 4, 8 below. */
    static int around(int col, int row) {
        return (own(col, row) ? 1 : 0) | (own(col + 1, row) ? 2 : 0) | (own(col, row + 1) ? 4 : 0) | (own(col + 1, row + 1) ? 8 : 0);
    }

    /** The tile of the picture whose bottom right corner is this case. */
    static Point of(int around) {
        for (int i = 0; i < CASES; i++) {
            if (around(i % SIDE, i / SIDE) == around) {
                return new Point(i % SIDE, i / SIDE);
            }
        }
        throw new IllegalArgumentException("case " + around);
    }
}
