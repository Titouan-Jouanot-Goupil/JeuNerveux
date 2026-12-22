package com.example.app.tools;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Random;

/**
 * Dev tool: draws the 16x16 pixel-art tiles added for the zoned adventure map. Ground tiles are opaque; overlay tiles (layer 1)
 * have a transparent background.
 * {@code java -cp art/build/libs/art.jar;<the game jar> com.example.app.tools.TileGenerator src/main/resources/tiles}
 */
public final class TileGenerator {

    private static final int S = 16;

    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : "src/main/resources/tiles");
        dir.mkdirs();
        write(dir, "forest_grass", ground(0x1E6B2A, 0x16561F, 0x2A7D35, 11));
        write(dir, "rock_floor", rockFloor());
        write(dir, "den_floor", ground(0x3E2A22, 0x2E1F19, 0x4E362B, 13));
        write(dir, "flowers", flowers());
        write(dir, "gate", gate());
        write(dir, "boulder", boulder());
        write(dir, "pine", pine());
        write(dir, "bones", bones());
        write(dir, "road", ground(0xC98943, 0xA86E33, 0xDDA05A, 19));
        BiomeTiles.writeAll(dir);
        System.out.println("Tiles written to " + dir.getAbsolutePath());
    }

    static void writeTile(File dir, String name, BufferedImage img) throws Exception {
        write(dir, name, img);
    }

    static BufferedImage groundTile(int base, int dark, int light, long seed) {
        return ground(base, dark, light, seed);
    }

    private static void write(File dir, String name, BufferedImage img) throws Exception {
        ImageIO.write(img, "png", new File(dir, name + ".png"));
    }

    private static BufferedImage img() {
        return new BufferedImage(S, S, BufferedImage.TYPE_INT_ARGB);
    }

    private static int argb(int rgb) {
        return 0xFF000000 | rgb;
    }

    private static BufferedImage ground(int base, int dark, int light, long seed) {
        BufferedImage im = img();
        Random r = new Random(seed);
        for (int y = 0; y < S; y++) {
            for (int x = 0; x < S; x++) {
                double v = r.nextDouble();
                im.setRGB(x, y, argb(v < 0.08 ? dark : (v > 0.94 ? light : base)));
            }
        }
        return im;
    }

    private static BufferedImage rockFloor() {
        BufferedImage im = ground(0x7A7468, 0x625D53, 0x8E887B, 17);
        // a couple of cracks
        int[][] crack = {{3, 4}, {4, 5}, {5, 5}, {6, 6}, {11, 10}, {12, 11}, {12, 12}, {13, 13}};
        for (int[] p : crack) {
            im.setRGB(p[0], p[1], argb(0x4F4A42));
        }
        return im;
    }

    private static BufferedImage flowers() {
        BufferedImage im = img();
        int[][] spots = {{3, 3}, {11, 5}, {6, 11}, {13, 13}, {2, 13}};
        int[] colors = {0xF2E14C, 0xE8E8F0, 0xE85C8C, 0xF2E14C, 0x9CC8FF};
        for (int i = 0; i < spots.length; i++) {
            int x = spots[i][0], y = spots[i][1];
            int c = argb(colors[i]);
            im.setRGB(x, y - 1, c);
            im.setRGB(x - 1, y, c);
            im.setRGB(x + 1, y, c);
            im.setRGB(x, y + 1, c);
            im.setRGB(x, y, argb(0xF5A623));
        }
        return im;
    }

    private static BufferedImage gate() {
        BufferedImage im = img();
        int wood = argb(0x8A5A2B), dark = argb(0x5C3A1A), light = argb(0xB07A40), rope = argb(0xD8C08A);
        for (int stake = 0; stake < 4; stake++) {
            int x0 = stake * 4;
            for (int y = 1; y < S; y++) {
                for (int x = x0; x < x0 + 3; x++) {
                    boolean tip = y < 3 && (x != x0 + 1);
                    if (!tip) {
                        im.setRGB(x, y, x == x0 ? dark : (x == x0 + 2 ? light : wood));
                    }
                }
            }
            im.setRGB(x0 + 1, 0, dark);
        }
        for (int x = 0; x < S; x++) {
            im.setRGB(x, 6, rope);
            im.setRGB(x, 11, rope);
        }
        return im;
    }

    private static BufferedImage boulder() {
        BufferedImage im = img();
        for (int y = 0; y < S; y++) {
            for (int x = 0; x < S; x++) {
                double dx = (x - 7.5) / 7.2, dy = (y - 9) / 6.0;
                double d = dx * dx + dy * dy;
                if (d < 1) {
                    int c;
                    if (d > 0.78) {
                        c = 0x3A3A3A;
                    } else if (dy < -0.3 && dx < 0.2) {
                        c = 0xA9A9A9;
                    } else if (dy > 0.4) {
                        c = 0x5E5E5E;
                    } else {
                        c = 0x808080;
                    }
                    im.setRGB(x, y, argb(c));
                }
            }
        }
        return im;
    }

    private static BufferedImage pine() {
        BufferedImage im = img();
        int dark = argb(0x0F4A22), mid = argb(0x17662E), light = argb(0x2A8A40), trunk = argb(0x5A3A1A);
        for (int y = 13; y < 16; y++) {
            im.setRGB(7, y, trunk);
            im.setRGB(8, y, trunk);
        }
        for (int y = 0; y < 14; y++) {
            int half = 1 + (y % 5) + y / 3;
            half = Math.min(half, 7);
            for (int x = 8 - half; x < 8 + half; x++) {
                if (x < 0 || x >= S) {
                    continue;
                }
                int c = (x == 8 - half || x == 8 + half - 1) ? dark : (x < 7 ? light : mid);
                im.setRGB(x, y, c);
            }
        }
        return im;
    }

    private static BufferedImage bones() {
        BufferedImage im = img();
        int bone = argb(0xE6E0D0), shade = argb(0xB0A890);
        for (int i = 0; i < 6; i++) {
            im.setRGB(4 + i, 5 + i, bone);
            im.setRGB(10 - i, 5 + i, i % 2 == 0 ? bone : shade);
        }
        im.setRGB(3, 4, bone);
        im.setRGB(11, 4, bone);
        im.setRGB(3, 11, bone);
        im.setRGB(11, 11, bone);
        // small skull
        for (int x = 11; x < 15; x++) {
            for (int y = 12; y < 15; y++) {
                im.setRGB(x, y, bone);
            }
        }
        im.setRGB(12, 13, argb(0x2A2A2A));
        im.setRGB(14, 13, argb(0x2A2A2A));
        return im;
    }
}
