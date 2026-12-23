package com.example.app.tools;

import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Random;

/**
 * Dev tool part of {@link TileGenerator}: the 16x16 pixel-art tiles of the ten biomes (ids 19-40 of TileRegistry).
 * Ground tiles are opaque; decorations have a transparent background (drawn over the ground).
 */
final class BiomeTiles {

    private static final int S = 16;

    private BiomeTiles() {
    }

    static void writeAll(File dir) throws Exception {
        TileGenerator.writeTile(dir, "swamp_mud", TileGenerator.groundTile(0x4E5A2A, 0x3A4420, 0x667236, 23));
        TileGenerator.writeTile(dir, "bog", bog());
        TileGenerator.writeTile(dir, "reeds", reeds());
        TileGenerator.writeTile(dir, "dune_sand", dunes());
        TileGenerator.writeTile(dir, "red_rock", TileGenerator.groundTile(0xB8643A, 0x9A4E2A, 0xCC7A4A, 37));
        TileGenerator.writeTile(dir, "snow", TileGenerator.groundTile(0xE8F0F4, 0xD0DDE6, 0xFFFFFF, 41));
        TileGenerator.writeTile(dir, "ice_floor", iceFloor());
        TileGenerator.writeTile(dir, "moss", TileGenerator.groundTile(0x3E2E52, 0x2E2240, 0x56407A, 47));
        TileGenerator.writeTile(dir, "glow_shroom", glowShroom());
        TileGenerator.writeTile(dir, "ash", TileGenerator.groundTile(0x55525A, 0x45424A, 0x6A6670, 53));
        TileGenerator.writeTile(dir, "lava", lava());
        TileGenerator.writeTile(dir, "scorched", scorched());
        TileGenerator.writeTile(dir, "pebbles", pebbles());
    }

    private static BufferedImage img() {
        return new BufferedImage(S, S, BufferedImage.TYPE_INT_ARGB);
    }

    private static int argb(int rgb) {
        return 0xFF000000 | rgb;
    }

    private static void px(BufferedImage im, int x, int y, int rgb) {
        if (x >= 0 && y >= 0 && x < S && y < S) {
            im.setRGB(x, y, argb(rgb));
        }
    }

    private static BufferedImage bog() {
        BufferedImage im = TileGenerator.groundTile(0x3E4E2A, 0x2E3A1E, 0x4E6236, 29);
        int[][] bubbles = {{4, 5}, {11, 9}, {7, 13}};
        for (int[] b : bubbles) {
            px(im, b[0], b[1], 0x8AA060);
            px(im, b[0] + 1, b[1], 0x6E8448);
        }
        return im;
    }

    private static BufferedImage reeds() {
        BufferedImage im = img();
        int[] xs = {3, 6, 9, 12};
        for (int k = 0; k < xs.length; k++) {
            int top = 4 + (k % 2) * 3;
            for (int y = top; y < 15; y++) {
                px(im, xs[k], y, y < top + 3 ? 0x7A5A2A : 0x5E8A3A);
            }
            px(im, xs[k] + 1, top + 1, 0x8A6A3A);
        }
        return im;
    }

    private static BufferedImage dunes() {
        BufferedImage im = TileGenerator.groundTile(0xE2C27A, 0xC9A85E, 0xF0D896, 31);
        for (int x = 0; x < S; x++) {
            int y = 5 + (int) Math.round(Math.sin(x * 0.6) * 1.5);
            px(im, x, y, 0xC9A85E);
            px(im, x, y + 7 > 15 ? 15 : y + 7, 0xC9A85E);
        }
        return im;
    }

    private static BufferedImage iceFloor() {
        BufferedImage im = TileGenerator.groundTile(0xA9D6E5, 0x8CC0D4, 0xD8F0F8, 43);
        int[][] crack = {{2, 3}, {3, 4}, {4, 4}, {5, 5}, {10, 9}, {11, 10}, {12, 10}, {13, 11}, {9, 2}, {9, 3}};
        for (int[] c : crack) {
            px(im, c[0], c[1], 0xFFFFFF);
        }
        return im;
    }

    private static BufferedImage glowShroom() {
        BufferedImage im = img();
        int[][] spots = {{3, 11}, {9, 6}, {12, 13}};
        for (int[] s : spots) {
            px(im, s[0], s[1], 0x7AF0E0);
            px(im, s[0] + 1, s[1], 0x7AF0E0);
            px(im, s[0] - 1, s[1], 0x4ACBC0);
            px(im, s[0], s[1] + 1, 0xD0C8B0);
            px(im, s[0], s[1] + 2, 0xD0C8B0);
        }
        return im;
    }

    private static BufferedImage lava() {
        BufferedImage im = TileGenerator.groundTile(0xE0501A, 0xB8380E, 0xFF7A2A, 59);
        Random r = new Random(5);
        for (int k = 0; k < 10; k++) {
            int x = r.nextInt(S), y = r.nextInt(S);
            px(im, x, y, 0xFFD060);
            px(im, (x + 1) % S, y, 0xFFB040);
        }
        return im;
    }

    private static BufferedImage scorched() {
        BufferedImage im = TileGenerator.groundTile(0x3A2420, 0x2A1814, 0x4E3028, 61);
        px(im, 4, 9, 0xE06020);
        px(im, 11, 4, 0xE06020);
        px(im, 8, 13, 0xC04018);
        return im;
    }

    private static BufferedImage pebbles() {
        BufferedImage im = img();
        int[][] stones = {{3, 4}, {10, 3}, {6, 10}, {12, 12}, {2, 13}};
        for (int[] s : stones) {
            px(im, s[0], s[1], 0x9A948A);
            px(im, s[0] + 1, s[1], 0x7A7468);
            px(im, s[0], s[1] + 1, 0x5E5850);
        }
        return im;
    }
}
