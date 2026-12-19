package com.example.app.tools;

import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Random;

/**
 * Dev tool part of {@link TileGenerator}: the 16x16 pixel-art tiles of the ten biomes (ids 19-40 of TileRegistry).
 * Ground tiles are opaque; obstacles and decorations have a transparent background (drawn over the ground).
 */
final class BiomeTiles {

    private static final int S = 16;

    private BiomeTiles() {
    }

    static void writeAll(File dir) throws Exception {
        TileGenerator.writeTile(dir, "swamp_mud", TileGenerator.groundTile(0x4E5A2A, 0x3A4420, 0x667236, 23));
        TileGenerator.writeTile(dir, "bog", bog());
        TileGenerator.writeTile(dir, "reeds", reeds());
        TileGenerator.writeTile(dir, "dead_tree", deadTree());
        TileGenerator.writeTile(dir, "dune_sand", dunes());
        TileGenerator.writeTile(dir, "cactus", cactus());
        TileGenerator.writeTile(dir, "red_rock", TileGenerator.groundTile(0xB8643A, 0x9A4E2A, 0xCC7A4A, 37));
        TileGenerator.writeTile(dir, "mesa", rock(0x7E3A22, 0xA85434, 0xC8744A, 0x4A1E10));
        TileGenerator.writeTile(dir, "snow", TileGenerator.groundTile(0xE8F0F4, 0xD0DDE6, 0xFFFFFF, 41));
        TileGenerator.writeTile(dir, "ice_floor", iceFloor());
        TileGenerator.writeTile(dir, "snow_pine", snowPine());
        TileGenerator.writeTile(dir, "ice_rock", rock(0x7FA9C0, 0xA8D0E2, 0xE0F4FF, 0x3E6A82));
        TileGenerator.writeTile(dir, "moss", TileGenerator.groundTile(0x3E2E52, 0x2E2240, 0x56407A, 47));
        TileGenerator.writeTile(dir, "mushroom", mushroom());
        TileGenerator.writeTile(dir, "crystal", crystal());
        TileGenerator.writeTile(dir, "glow_shroom", glowShroom());
        TileGenerator.writeTile(dir, "ash", TileGenerator.groundTile(0x55525A, 0x45424A, 0x6A6670, 53));
        TileGenerator.writeTile(dir, "obsidian", rock(0x1E1A26, 0x3A3448, 0x6A5E8A, 0x0A080E));
        TileGenerator.writeTile(dir, "lava", lava());
        TileGenerator.writeTile(dir, "scorched", scorched());
        TileGenerator.writeTile(dir, "basalt", basalt());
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

    private static BufferedImage deadTree() {
        BufferedImage im = img();
        int bark = 0x4A3A28, dark = 0x2A2018;
        for (int y = 5; y < 16; y++) {
            px(im, 7, y, bark);
            px(im, 8, y, dark);
        }
        int[][] branches = {{6, 6}, {5, 5}, {4, 4}, {3, 4}, {9, 7}, {10, 6}, {11, 5}, {12, 4}, {7, 4}, {7, 3}, {8, 2}, {5, 8}, {4, 9}};
        for (int[] b : branches) {
            px(im, b[0], b[1], bark);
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

    private static BufferedImage cactus() {
        BufferedImage im = img();
        int g = 0x3F8A3A, dark = 0x2A5E28, light = 0x6AB860;
        for (int y = 2; y < 16; y++) {
            px(im, 7, y, g);
            px(im, 8, y, dark);
            px(im, 6, y, light);
        }
        for (int y = 6; y < 10; y++) {
            px(im, 3, y, g);
            px(im, 12, y - 2, g);
        }
        for (int x = 3; x < 6; x++) {
            px(im, x, 10, g);
        }
        for (int x = 9; x < 13; x++) {
            px(im, x, 8, g);
        }
        px(im, 3, 5, light);
        px(im, 12, 3, light);
        return im;
    }

    /** Generic rock obstacle (boulder shape) in four tones. */
    private static BufferedImage rock(int mid, int light, int highlight, int dark) {
        BufferedImage im = img();
        for (int y = 0; y < S; y++) {
            for (int x = 0; x < S; x++) {
                double dx = (x - 7.5) / 7.4, dy = (y - 8.5) / 6.6;
                double d = dx * dx + dy * dy;
                if (d < 1) {
                    int c;
                    if (d > 0.8) {
                        c = dark;
                    } else if (dy < -0.35 && dx < 0.1) {
                        c = highlight;
                    } else if (dy < 0.2) {
                        c = light;
                    } else {
                        c = mid;
                    }
                    px(im, x, y, c);
                }
            }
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

    private static BufferedImage snowPine() {
        BufferedImage im = img();
        int dark = 0x1E4A34, mid = 0x2E5A44, snow = 0xF4FAFF, trunk = 0x4A3420;
        for (int y = 13; y < 16; y++) {
            px(im, 7, y, trunk);
            px(im, 8, y, trunk);
        }
        for (int y = 0; y < 14; y++) {
            int half = Math.min(7, 1 + (y % 5) + y / 3);
            for (int x = 8 - half; x < 8 + half; x++) {
                boolean edge = x == 8 - half || x == 8 + half - 1;
                px(im, x, y, edge ? dark : ((y % 5 == 0 || y % 5 == 1) && x < 9 ? snow : mid));
            }
        }
        return im;
    }

    private static BufferedImage mushroom() {
        BufferedImage im = img();
        int stem = 0xE8DCC8, cap = 0xB0408A, dark = 0x6E1E56, spot = 0xF4E8F0;
        for (int y = 8; y < 16; y++) {
            for (int x = 6; x < 10; x++) {
                px(im, x, y, x == 9 ? 0xC0B4A0 : stem);
            }
        }
        for (int y = 1; y < 9; y++) {
            for (int x = 0; x < S; x++) {
                double dx = (x - 7.5) / 7.5, dy = (y - 8) / 7.0;
                if (dx * dx + dy * dy < 1) {
                    px(im, x, y, y == 8 ? dark : cap);
                }
            }
        }
        int[][] spots = {{4, 4}, {9, 3}, {12, 6}, {6, 6}};
        for (int[] s : spots) {
            px(im, s[0], s[1], spot);
            px(im, s[0] + 1, s[1], spot);
        }
        return im;
    }

    private static BufferedImage crystal() {
        BufferedImage im = img();
        int[][] shards = {{4, 6, 3}, {8, 1, 4}, {12, 5, 3}};
        for (int[] sh : shards) {
            int cx = sh[0], top = sh[1], half = sh[2] / 2 + 1;
            for (int y = top; y < 16; y++) {
                int w = Math.min(half, 1 + (y - top) / 2);
                for (int x = cx - w; x <= cx + w; x++) {
                    int c = x < cx ? 0xC8B4FF : (x == cx ? 0xA88CF0 : 0x6A4ED0);
                    if (y == top) {
                        c = 0xFFFFFF;
                    }
                    px(im, x, y, c);
                }
            }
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

    private static BufferedImage basalt() {
        BufferedImage im = img();
        int[] tops = {3, 1, 4, 2};
        for (int col = 0; col < 4; col++) {
            for (int y = tops[col]; y < 16; y++) {
                for (int x = col * 4; x < col * 4 + 4; x++) {
                    int c = x == col * 4 ? 0x14141A : (y == tops[col] ? 0x5A5A66 : 0x2A2A2E);
                    px(im, x, y, c);
                }
            }
        }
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
