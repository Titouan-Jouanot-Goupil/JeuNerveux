package com.example.app.game;

import java.awt.*;
import java.awt.image.BufferedImage;

/**
 * The camp hut's picture on the desktop (5.0.x, phone port step 1d, FEATURE-PHONE.md): a sprite maker. Its drawing on
 * the ground (shadow, fire, smoke) moved to {@link AdventureModeRenderer} in 5.1.0, which takes the picture through
 * {@code core.Art}.
 */
public final class CampHutRenderer {
    private CampHutRenderer() {
    }

    private static final int W = 34, H = 30, SCALE = 3;
    private static BufferedImage image;

    /** Hut picture, its bottom centre at the hut's spot. */
    public static BufferedImage image() {
        if (image == null) {
            image = paint();
        }
        return image;
    }

    private static BufferedImage paint() {
        BufferedImage px = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = px.createGraphics();
        Color plank = new Color(132, 88, 52), plankDark = new Color(92, 58, 34), plankLight = new Color(160, 112, 68);
        Color straw = new Color(214, 176, 92), strawDark = new Color(168, 128, 60), strawLight = new Color(240, 210, 130);
        Color outline = new Color(40, 26, 18);
        // Walls (x 6..27, y 15..29)
        g.setColor(plank);
        g.fillRect(6, 15, 22, 15);
        g.setColor(plankDark);
        for (int x = 9; x < 28; x += 4) {
            g.fillRect(x, 15, 1, 15);
        }
        g.setColor(plankLight);
        g.fillRect(6, 15, 22, 1);
        // Door, dark, with a hide curtain
        g.setColor(new Color(30, 20, 14));
        g.fillRect(14, 20, 7, 10);
        g.setColor(new Color(176, 132, 90));
        g.fillRect(14, 20, 3, 8);
        // Window with warm light
        g.setColor(new Color(255, 196, 90));
        g.fillRect(23, 19, 3, 3);
        g.setColor(outline);
        g.drawRect(22, 18, 4, 4);
        // Thatched roof: a wide triangle, rows of straw
        for (int y = 2; y <= 16; y++) {
            int half = 2 + (y - 2) * 15 / 14;
            int x0 = 17 - half, x1 = 16 + half;
            for (int x = x0; x <= x1; x++) {
                Color c = (x + y * 3) % 5 == 0 ? strawDark : (x + y) % 7 == 0 ? strawLight : straw;
                if (y % 4 == 0) {
                    c = strawDark;
                }
                px.setRGB(x, y, c.getRGB());
            }
            px.setRGB(x0, y, outline.getRGB());
            px.setRGB(x1, y, outline.getRGB());
        }
        g.setColor(outline);
        g.drawLine(2, 17, 31, 17);
        // Smoke hole and crossed poles at the top
        g.setColor(new Color(60, 40, 26));
        g.fillRect(15, 3, 3, 2);
        g.setColor(plankDark);
        g.drawLine(13, 0, 17, 4);
        g.drawLine(20, 0, 16, 4);
        // Totem on the left: a carved pole with a painted face and feathers
        g.setColor(new Color(110, 72, 40));
        g.fillRect(1, 12, 4, 18);
        g.setColor(new Color(200, 60, 50));
        g.fillRect(1, 15, 4, 1);
        g.setColor(new Color(240, 230, 210));
        g.fillRect(1, 17, 1, 1);
        g.fillRect(4, 17, 1, 1);
        g.setColor(new Color(60, 140, 200));
        g.fillRect(1, 21, 4, 1);
        g.setColor(new Color(240, 240, 240));
        g.fillRect(0, 10, 1, 3);
        g.setColor(new Color(220, 70, 60));
        g.fillRect(5, 10, 1, 3);
        g.setColor(new Color(110, 72, 40));
        g.fillRect(2, 10, 2, 2);
        // Outline of the walls
        g.setColor(outline);
        g.drawLine(6, 17, 6, 29);
        g.drawLine(27, 17, 27, 29);
        g.dispose();

        BufferedImage out = new BufferedImage(W * SCALE, H * SCALE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D o = out.createGraphics();
        o.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        o.drawImage(px, 0, 0, W * SCALE, H * SCALE, null);
        o.dispose();
        return out;
    }
}
