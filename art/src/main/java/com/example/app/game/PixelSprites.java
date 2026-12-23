package com.example.app.game;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;

/**
 * The shaman (the player and the rivals), drawn from plain shapes without anti-aliasing on a small canvas (1/3 of the final size),
 * outlined, then scaled x3 with nearest neighbour: chunky pixels, 16 a tile. Faces right; two frames make its walk. The merchant
 * birds are finished the same way ({@link SkyArt}); the creatures have finer squares ({@link CreatureArt}).
 */
public final class PixelSprites {

    public static final int PIXEL = 3;

    private PixelSprites() {
    }

    // ------------------------------------------------------------------ PUBLIC

    /** The shaman: frame "walk0", "walk1" or "attack", facing right. */
    public static BufferedImage shaman(String frame, int px) {
        int c = Math.max(12, Math.round(px / (float) PIXEL));
        BufferedImage small = new BufferedImage(c, c, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = small.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        g.scale(c, c);
        drawShaman(g, c, frame);
        g.dispose();
        return finish(small);
    }

    // ------------------------------------------------------------------ HELPERS

    private static Color col(int rgb) {
        return new Color(rgb);
    }

    /** At least one canvas pixel wide (in normalized units). */
    private static double px1(double v, int c) {
        return Math.max(v, 1.0 / c);
    }

    private static void ellipse(Graphics2D g, double cx, double cy, double rx, double ry, int rgb, int c) {
        g.setColor(col(rgb));
        rx = px1(rx, c);
        ry = px1(ry, c);
        g.fill(new Ellipse2D.Double(cx - rx, cy - ry, rx * 2, ry * 2));
    }

    private static void rect(Graphics2D g, double x, double y, double w, double h, int rgb, int c) {
        g.setColor(col(rgb));
        g.fill(new Rectangle2D.Double(x, y, px1(w, c), px1(h, c)));
    }

    private static void poly(Graphics2D g, int rgb, double... pts) {
        Path2D p = new Path2D.Double();
        p.moveTo(pts[0], pts[1]);
        for (int i = 2; i < pts.length; i += 2) {
            p.lineTo(pts[i], pts[i + 1]);
        }
        p.closePath();
        g.setColor(col(rgb));
        g.fill(p);
    }

    private static void line(Graphics2D g, double x0, double y0, double x1, double y1, double width, int rgb, int c) {
        g.setColor(col(rgb));
        g.setStroke(new BasicStroke((float) px1(width, c), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Line2D.Double(x0, y0, x1, y1));
    }

    private static void dot(Graphics2D g, double x, double y, int rgb, int c) {
        g.setColor(col(rgb));
        int ix = (int) (x * c), iy = (int) (y * c);
        g.fill(new Rectangle2D.Double(ix / (double) c, iy / (double) c, 1.0 / c, 1.0 / c));
    }

    private static int darken(int rgb, double k) {
        int r = (int) (((rgb >> 16) & 255) * k), gg = (int) (((rgb >> 8) & 255) * k), b = (int) ((rgb & 255) * k);
        return (r << 16) | (gg << 8) | b;
    }

    /** Outline (darker shade of the neighbour) then scale x3. */
    static BufferedImage finish(BufferedImage small) {
        int w = small.getWidth(), h = small.getHeight();
        BufferedImage outlined = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int argb = small.getRGB(x, y);
                if ((argb >>> 24) > 0) {
                    outlined.setRGB(x, y, argb | 0xFF000000);
                    continue;
                }
                for (int[] d : dirs) {
                    int nx = x + d[0], ny = y + d[1];
                    if (nx >= 0 && ny >= 0 && nx < w && ny < h && (small.getRGB(nx, ny) >>> 24) > 0) {
                        outlined.setRGB(x, y, 0xFF000000 | darken(small.getRGB(nx, ny) & 0xFFFFFF, 0.35));
                        break;
                    }
                }
            }
        }
        BufferedImage big = new BufferedImage(w * PIXEL, h * PIXEL, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = big.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.drawImage(outlined, 0, 0, w * PIXEL, h * PIXEL, null);
        g.dispose();
        return big;
    }

    /** The same picture facing the other way. */
    static BufferedImage flipped(BufferedImage src) {
        BufferedImage out = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.drawImage(src, new AffineTransform(-1, 0, 0, 1, src.getWidth(), 0), null);
        g.dispose();
        return out;
    }

    // ------------------------------------------------------------------ SHAMAN

    private static void drawShaman(Graphics2D g, int c, String frame) {
        boolean attack = frame.equals("attack");
        boolean walk1 = frame.equals("walk1");
        int skin = 0xC98E62, robe = 0x2F6E6A, robeDark = 0x1F4C4A, sash = 0xD9732B, fur = 0xD8CBB0;
        int hood = 0x5A3A26, wood = 0x7A5230, orb = 0x7FE0FF, feather = 0xC8352E, bone = 0xEDE6D2;

        // Feet
        double fShift = walk1 ? 0.05 : 0;
        rect(g, 0.38 + fShift, 0.90, 0.09, 0.06, 0x3A2A1E, c);
        rect(g, 0.53 - fShift, 0.90, 0.09, 0.06, 0x3A2A1E, c);

        // Staff (behind the arm), tilted forward when attacking
        double sx0 = attack ? 0.62 : 0.74, sy0 = 0.95;
        double sx1 = attack ? 0.96 : 0.78, sy1 = attack ? 0.22 : 0.10;
        line(g, sx0, sy0, sx1, sy1, 0.045, wood, c);
        ellipse(g, sx1, sy1, attack ? 0.075 : 0.06, attack ? 0.075 : 0.06, orb, c);
        if (attack) {
            ellipse(g, sx1, sy1, 0.03, 0.03, 0xFFFFFF, c);
        }
        line(g, sx1 - 0.03, sy1 + 0.05, sx1 - 0.08, sy1 + 0.13, 0.03, feather, c);

        // Robe
        poly(g, robe, 0.36, 0.42, 0.64, 0.42, 0.70, 0.91, 0.30, 0.91);
        poly(g, robeDark, 0.30, 0.91, 0.36, 0.60, 0.42, 0.91);
        rect(g, 0.36, 0.60, 0.29, 0.05, sash, c);
        // Necklace of bones
        for (int i = 0; i < 4; i++) {
            dot(g, 0.42 + i * 0.05, 0.47 + (i == 1 || i == 2 ? 0.02 : 0), bone, c);
        }
        // Fur collar
        ellipse(g, 0.50, 0.42, 0.17, 0.05, fur, c);

        // Arm holding the staff
        double hx = attack ? 0.70 : 0.72, hy = attack ? 0.55 : 0.60;
        line(g, 0.58, 0.46, hx, hy, 0.08, robe, c);
        ellipse(g, hx + 0.02, hy, 0.04, 0.04, skin, c);

        // Head under a hood with a headdress
        ellipse(g, 0.50, 0.30, 0.14, 0.14, hood, c);
        ellipse(g, 0.54, 0.31, 0.09, 0.10, skin, c);
        rect(g, 0.53, 0.33, 0.08, 0.02, 0xB03A2A, c);     // war paint
        dot(g, 0.58, 0.29, 0x101010, c);
        // Antlers / feathers headdress
        line(g, 0.44, 0.20, 0.36, 0.06, 0.035, bone, c);
        line(g, 0.40, 0.12, 0.31, 0.10, 0.03, bone, c);
        line(g, 0.53, 0.18, 0.58, 0.04, 0.035, bone, c);
        line(g, 0.56, 0.10, 0.65, 0.07, 0.03, bone, c);
        line(g, 0.47, 0.18, 0.47, 0.06, 0.04, feather, c);
    }
}
