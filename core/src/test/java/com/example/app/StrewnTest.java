package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.tile.Strewn;
import com.example.app.tile.TileDress;

import java.util.ArrayList;
import java.util.List;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.same;

/** What lies about on the grounds, and where. */
final class StrewnTest {

    private static final int SIDE = 40, GRASS = 1, SAND = 4, LOOKS = 6;

    private record Laid(int id, int look, double col, double row) {
        /** Whether it covers something of these tiles. */
        boolean in(int left, int top, int right, int bottom) {
            return col + Strewn.SIDE > left && col < right + 1 && row + Strewn.SIDE > top && row < bottom + 1;
        }
    }

    /** What is laid for these tiles: sand from column 20 on, grass before. */
    private static List<Laid> laid(int share, int left, int top, int right, int bottom) {
        List<Laid> out = new ArrayList<>();
        Strewn.Ground ground = (col, row) -> {
            isTrue("the ground is asked two tiles around the view, no further: " + col + " " + row,
                    col >= left - 2 && col <= right + 2 && row >= top - 2 && row <= bottom + 2);
            return col < SIDE / 2 ? GRASS : SAND;
        };
        Strewn.draw(new TileDress("litter 1 " + LOOKS + " " + share + "\n"), ground, left, top, right, bottom,
                (id, look, col, row) -> out.add(new Laid(id, look, col, row)));
        return out;
    }

    @Check("what lies on the ground is the same wherever one stands, and what reaches into the view is drawn")
    void views() {
        List<Laid> all = laid(50, 0, 0, SIDE - 1, SIDE - 1);
        for (int left = 2; left < 24; left += 3) {
            int l = left, r = left + 7, t = left / 2 + 1, b = t + 5;
            List<Laid> seen = all.stream().filter(p -> p.in(l, t, r, b)).toList();
            same("from column " + left + ", in the same order", seen, laid(50, l, t, r, b).stream().filter(p -> p.in(l, t, r, b)).toList());
        }
    }

    @Check("it keeps to its own ground: none reaches over a border, none lies on a ground that has none")
    void border() {
        for (Laid p : laid(100, 0, 0, SIDE - 1, SIDE - 1)) {
            isTrue("on the grass alone: " + p, p.id == GRASS && p.look >= 0 && p.look < LOOKS && p.col + Strewn.SIDE <= SIDE / 2.0);
        }
    }

    @Check("it lies on as many tiles as its ground says")
    void share() {
        // Rows and columns -1 to 40 are looked at; the grass has open ground up to column 18
        same("everywhere", 20L * 42, (long) laid(100, 0, 0, SIDE - 1, SIDE - 1).size());
        double part = laid(30, 0, 0, SIDE - 1, SIDE - 1).size() / (20.0 * 42);
        isTrue("on three tiles out of ten: " + part, part > 0.25 && part < 0.35);
        same("nowhere", 0L, (long) laid(0, 0, 0, SIDE - 1, SIDE - 1).size());
    }
}
