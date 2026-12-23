package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.core.Pixels;

import static com.example.app.Checks.same;

/** Pictures brought to their size on screen, and whitened by a hit. */
final class PixelsTest {

    private static final int RED = 0xFFC80000, BLUE = 0xFF0000C8, NOTHING = 0;

    @Check("a picture is sized dot by dot: a dot between two squares has the mean of their colours")
    void sized() {
        Pixels p = new Pixels(2, 2, new int[]{RED, BLUE, RED, BLUE}).sized(3);
        same("size", 9, p.rgb.length);
        for (int y = 0; y < 3; y++) {
            same("left", RED, p.get(0, y));
            same("between", 0xFF640064, p.get(1, y));
            same("right", BLUE, p.get(2, y));
        }
        Pixels four = new Pixels(4, 4);
        for (int i = 0; i < 16; i++) {
            four.rgb[i] = i % 2 == 0 ? RED : BLUE;
        }
        same("three parts of one, one of the other", 0xFF960032, four.sized(3).get(0, 0));
    }

    @Check("a sized picture keeps sharp edges, and a faint light beside a colour hardly changes it")
    void edges() {
        Pixels edge = new Pixels(4, 4);
        for (int y = 0; y < 4; y++) {
            edge.set(0, y, RED);
        }
        same("half painted: kept", RED, edge.sized(2).get(0, 0));
        same("nothing under it", NOTHING, edge.sized(2).get(1, 0));
        same("a third painted: left out", NOTHING, new Pixels(3, 3, new int[]{RED, 0, 0, RED, 0, 0, RED, 0, 0}).sized(1).get(0, 0));
        int faint = 0x140000C8;
        int mixed = new Pixels(2, 2, new int[]{RED, faint, RED, faint}).sized(1).get(0, 0);
        same("still red", true, (mixed >>> 16 & 255) > 180 && (mixed & 255) < 20);
    }

    @Check("a hit shows a creature nearly white, and nothing where it had nothing")
    void flash() {
        Pixels p = new Pixels(2, 1, new int[]{RED, NOTHING}).flash();
        same("red", 0xFFF1BFBF, p.get(0, 0));
        same("nothing", 0, p.get(1, 0) >>> 24);
    }
}
