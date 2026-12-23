package com.example.app.tile;

import com.example.app.utils.Scatter;

/**
 * Where the pictures of trees and rocks go. Alone or at the edge of a wood, each stands on its tile, a little taller and wider than it.
 * Amid others of its family there are no single trees any more: pieces of one mass, on the tiles and between them, that melt into each
 * other, moved about so that no row shows. A soft shade lies under all. Only the look: one walks tile by tile.
 */
public final class Groves {

    /** The side of a picture, in tiles, and where the tile starts in it from the left and from the top. */
    public static final double SIDE = 1.5, LEFT = 0.25, TOP = 0.4375;
    /** How far a picture may be from the middle of its place, in tiles: one alone, and amid others. */
    private static final double ALONE = 0.07, AMID = 0.20;

    /** What is laid: the shade under a tree, a piece of what is amid others, a whole tree. */
    public enum Part {
        SHADE, AMID, WHOLE
    }

    /** What stands on a tile, 0: nothing. */
    public interface Ground {
        int standing(int col, int row);
    }

    public interface Pen {
        /** @param col where the picture starts, in tiles from the map's corner */
        void lay(int id, Part part, int look, double col, double row);
    }

    private final TileDress dress;

    public Groves(TileDress dress) {
        this.dress = dress;
    }

    /** Everything that reaches into these tiles: the shades first, then row after row, the nearest last. */
    public void draw(Ground ground, int left, int top, int right, int bottom, Pen pen) {
        for (int row = top - 1; row <= bottom + 1; row++) {
            for (int col = left - 1; col <= right + 1; col++) {
                int id = ground.standing(col, row);
                if (id != 0) {
                    pen.lay(id, Part.SHADE, 0, col - LEFT, row - TOP);
                }
            }
        }
        // Those between tiles start half a tile higher: one row more of them reaches into the view
        for (int row = top - 1; row <= bottom + 2; row++) {
            for (int col = left; col <= right + 1; col++) {
                between(ground, col, row, pen);
            }
            for (int col = left - 1; col <= right + 1 && row <= bottom + 1; col++) {
                int id = ground.standing(col, row);
                if (id != 0) {
                    own(ground, col, row, id, pen);
                }
            }
        }
    }

    /** What stands on a tile: whole where its foot shows, a piece of the mass where others stand below it and beside it. */
    private void own(Ground ground, int col, int row, int id, Pen pen) {
        boolean west = same(ground, id, col - 1, row) && same(ground, id, col - 1, row + 1), east = same(ground, id, col + 1, row) && same(ground, id, col + 1, row + 1);
        int look = look(id, col, row, 8);
        if (same(ground, id, col, row + 1) && (west || east)) {
            // Only towards its own: the mass keeps to its tiles
            pen.lay(id, Part.AMID, look, col - LEFT + moved(col, row, 9, west, east), row - TOP + moved(col, row, 10, same(ground, id, col, row - 1), true));
        } else {
            pen.lay(id, Part.WHOLE, look, col - LEFT + (Scatter.at(col, row, 9) * 2 - 1) * ALONE, row - TOP + (Scatter.at(col, row, 10) * 2 - 1) * ALONE);
        }
    }

    /** One more piece where four tiles of a family meet, of the kind of one of them. */
    private void between(Ground ground, int col, int row, Pen pen) {
        int one = (int) (Scatter.at(col, row, 16) * 4), id = ground.standing(col - 1 + one % 2, row - 1 + one / 2);
        for (int i = 0; i < 4; i++) {
            if (id == 0 || !same(ground, id, col - 1 + i % 2, row - 1 + i / 2)) {
                return;
            }
        }
        pen.lay(id, Part.AMID, look(id, col, row, 17), col - 0.5 - LEFT + moved(col, row, 18, true, true), row - 0.5 - TOP + moved(col, row, 19, true, true));
    }

    private boolean same(Ground ground, int id, int col, int row) {
        int other = ground.standing(col, row);
        return other != 0 && dress.stand(other).family() == dress.stand(id).family();
    }

    private int look(int id, int col, int row, int salt) {
        return (int) (Scatter.at(col, row, salt) * dress.stand(id).looks());
    }

    /** How far a piece is from the middle of its place, left or up below 0, where it may go. */
    private static double moved(int col, int row, int salt, boolean less, boolean more) {
        double at = Scatter.at(col, row, salt) * 2 - 1;
        return AMID * (less && more ? at : less ? -Math.abs(at) : Math.abs(at));
    }
}
