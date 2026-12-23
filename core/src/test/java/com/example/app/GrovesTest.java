package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.tile.Groves;
import com.example.app.tile.Groves.Part;
import com.example.app.tile.TileDress;

import java.util.ArrayList;
import java.util.List;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.same;

/** Which pictures of trees and rocks are laid, and where. */
final class GrovesTest {

    private static final int SIDE = 12, TREE = 9, PINE = 16, ROCK = 15;

    private record Laid(int id, Part part, int look, double col, double row) {
    }

    /** What is laid for these tiles of a map: t tree, p pine, r rock, all else open ground. */
    private static List<Laid> laid(String map, int left, int top, int right, int bottom) {
        List<Laid> out = new ArrayList<>();
        Groves.Ground ground = (col, row) -> {
            boolean in = col >= 0 && row >= 0 && col < SIDE && row < SIDE;
            return switch (in ? map.charAt(row * SIDE + col) : '.') {
                case 't' -> TREE;
                case 'p' -> PINE;
                case 'r' -> ROCK;
                default -> 0;
            };
        };
        new Groves(new TileDress("stand 9 0 6\nstand 16 0 6\nstand 15 3 6\n")).draw(ground, left, top, right, bottom,
                (id, part, look, col, row) -> out.add(new Laid(id, part, look, col, row)));
        return out;
    }

    private static long count(List<Laid> all, Part part) {
        return all.stream().filter(l -> l.part == part).count();
    }

    /** A block of one kind in the middle of open ground. */
    private static String block(char kind, int left, int top, int right, int bottom) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < SIDE * SIDE; i++) {
            int col = i % SIDE, row = i / SIDE;
            s.append(col >= left && col <= right && row >= top && row <= bottom ? kind : '.');
        }
        return s.toString();
    }

    @Check("a wood is one mass, its lowest row shows whole trees; a tree alone or a single line is whole too")
    void wood() {
        List<Laid> wood = laid(block('t', 3, 3, 6, 6), 0, 0, 11, 11);
        same("whole trees along the lower edge", 4L, count(wood, Part.WHOLE));
        same("pieces: the other tiles, and the gaps between four", 12L + 9, count(wood, Part.AMID));
        same("one shade a tile", 16L, count(wood, Part.SHADE));
        // Four across and three down, then only the two on the left for two rows more: the feet of the two on the right show
        String step = block('t', 3, 3, 6, 5).substring(0, 6 * SIDE) + block('t', 3, 6, 4, 7).substring(6 * SIDE);
        same("whole trees along an edge with a step", 4L, count(laid(step, 0, 0, 11, 11), Part.WHOLE));
        same("a line across", 5L, count(laid(block('t', 3, 3, 7, 3), 0, 0, 11, 11), Part.WHOLE));
        same("a line down", 5L, count(laid(block('t', 3, 3, 3, 7), 0, 0, 11, 11), Part.WHOLE));
    }

    @Check("trees grow into each other whatever their kind, trees and rocks do not")
    void families() {
        String trees = block('t', 3, 3, 6, 6);
        same("half of it pines", 21L, count(laid(trees.substring(0, 60) + trees.substring(60).replace('t', 'p'), 0, 0, 11, 11), Part.AMID));
        // Four trees across and two down over as much rock: each keeps its own lower edge, and no piece lies between them
        List<Laid> half = laid(trees.substring(0, 60) + trees.substring(60).replace('t', 'r'), 0, 0, 11, 11);
        same("whole ones, of both", 8L, count(half, Part.WHOLE));
        same("pieces, of both", 2 * (4L + 3), count(half, Part.AMID));
    }

    @Check("a wood looks the same wherever one stands, and what reaches into the view is drawn")
    void views() {
        String map = block('t', 1, 1, 10, 9);
        List<Laid> all = laid(map, 0, 0, 11, 11), view = laid(map, 4, 4, 7, 6);
        isTrue("the view shows the same pictures", all.containsAll(view));
        List<Laid> seen = all.stream().filter(l -> l.col + Groves.SIDE > 4 && l.col < 8 && l.row + Groves.SIDE > 4 && l.row < 7).toList();
        isTrue("none is missing", view.containsAll(seen));
        List<Laid> shown = view.stream().filter(seen::contains).toList();
        same("in the same order", seen, shown);
    }

    @Check("a wood keeps to its tiles: it reaches less than half a tile over the ground beside it")
    void reach() {
        for (Laid l : laid(block('t', 3, 3, 8, 8), 0, 0, 11, 11)) {
            isTrue("left and right: " + l, l.col >= 3 - 0.5 && l.col + Groves.SIDE <= 9 + 0.5);
            isTrue("above and below: " + l, l.row >= 3 - 0.52 && l.row + Groves.SIDE <= 9 + 0.15);
        }
    }
}
