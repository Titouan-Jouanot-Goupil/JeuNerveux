package editors.tile;

import java.awt.Graphics;
import java.util.List;
import java.util.stream.IntStream;

/** Draws a piece of ground as the project does: each tile whole, then every corner where two grounds meet. */
final class Scene {

    /** The ground at a place; outside, that of the nearest place. */
    interface Cells {
        Ground at(int col, int row);
    }

    private Scene() {
    }

    /** A number that goes with a place, the same each time, to mix the looks. */
    static int place(int col, int row) {
        int h = col * 73856093 ^ row * 19349663;
        return (h ^ h >>> 13) * 0x5bd1e995 >>> 8;
    }

    static void draw(Graphics g, Cells cells, int cols, int rows, int dots, long ms) {
        for (int i = 0; i < cols * rows; i++) {
            int c = i % cols, r = i / cols;
            Ground own = cells.at(c, r);
            boolean alone = IntStream.range(0, 9).allMatch(k -> cells.at(c + k % 3 - 1, r + k / 3 - 1) == own);
            g.drawImage(own.tile(alone ? place(c, r) : -1, ms), c * dots, r * dots, null);
        }
        for (int i = 0; i < (cols + 1) * (rows + 1); i++) {
            corner(g, cells, i % (cols + 1), i / (cols + 1), dots, ms);
        }
        for (int i = 0; i < cols * rows; i++) {
            Ground own = cells.at(i % cols, i / cols);
            if (own.height < 0) {
                g.drawImage(own.tile(place(i % cols, i / cols), ms), i % cols * dots, i / cols * dots, null);
            }
        }
    }

    /** The lowest ground whole with its shore, then each higher one through the border of its corner. */
    private static void corner(Graphics g, Cells cells, int col, int row, int dots, long ms) {
        Ground[] four = {cells.at(col - 1, row - 1), cells.at(col, row - 1), cells.at(col - 1, row), cells.at(col, row)};
        List<Ground> kinds = IntStream.range(0, 4).mapToObj(i -> four[i]).filter(k -> k.height >= 0).distinct()
                .sorted((a, b) -> Integer.compare(a.height, b.height)).toList();
        int x = col * dots - dots / 2, y = row * dots - dots / 2, place = place(col, row);
        for (int k = 0; kinds.size() > 1 && k < kinds.size(); k++) {
            Ground own = kinds.get(k);
            int from = own.height + (k == 0 ? 1 : 0);
            int around = IntStream.range(0, 4).filter(i -> four[i].height >= from).map(i -> 1 << i).sum();
            if (k == 0) {
                g.drawImage(own.corner(Ground.Part.PICTURE, "", 15, 0, ms), x, y, null);
            }
            if (k > 0 || own.hasShore()) {
                String beside = kinds.size() == 2 ? kinds.getFirst().name : "";
                g.drawImage(own.corner(k == 0 ? Ground.Part.SHORE : Ground.Part.EDGE, beside, around, place, ms), x, y, null);
            }
        }
    }
}
