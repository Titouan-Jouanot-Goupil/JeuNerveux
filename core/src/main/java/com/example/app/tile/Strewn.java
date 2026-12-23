package com.example.app.tile;

import com.example.app.utils.Scatter;

/**
 * What lies about on open ground: tufts, cracks, stones, a darker hollow. Each picture is larger than a tile and lies off their grid, so
 * that a wide ground shows no squares. Only where the same ground is all around, so none reaches over a border. Only the look.
 */
public final class Strewn {

    /** The side of a picture, in tiles. */
    public static final double SIDE = 2;
    /** How far the middle of a picture may be from that of its tile, in tiles. */
    private static final double FAR = 0.25;

    /** The ground of a tile. */
    public interface Ground {
        int at(int col, int row);
    }

    public interface Pen {
        /** @param col where the picture starts, in tiles from the map's corner */
        void lay(int id, int look, double col, double row);
    }

    private Strewn() {
    }

    /** The same ground on a tile and the eight around it. */
    public static boolean open(Ground ground, int col, int row) {
        int id = ground.at(col, row);
        for (int i = 0; i < 9; i++) {
            if (ground.at(col + i % 3 - 1, row + i / 3 - 1) != id) {
                return false;
            }
        }
        return true;
    }

    /** Everything that reaches into these tiles; it asks for the ground two tiles around them. */
    public static void draw(TileDress dress, Ground ground, int left, int top, int right, int bottom, Pen pen) {
        for (int row = top - 1; row <= bottom + 1; row++) {
            for (int col = left - 1; col <= right + 1; col++) {
                int id = ground.at(col, row);
                TileDress.Litter litter = dress.litter(id);
                if (litter != null && Scatter.at(col, row, 25) * 100 < litter.share() && open(ground, col, row)) {
                    pen.lay(id, (int) (Scatter.at(col, row, 26) * litter.looks()), off(col, row, 27) + col, off(col, row, 28) + row);
                }
            }
        }
    }

    private static double off(int col, int row, int salt) {
        return (1 - SIDE) / 2 + (Scatter.at(col, row, salt) * 2 - 1) * FAR;
    }
}
