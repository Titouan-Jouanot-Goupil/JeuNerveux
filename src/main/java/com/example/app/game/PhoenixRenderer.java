package com.example.app.game;

import java.awt.*;
import java.awt.image.BufferedImage;

/** Desktop drawing of {@link Phoenix} (5.0.x, phone port step 1d: the rules keep no drawing, FEATURE-PHONE.md). */
public final class PhoenixRenderer {
    private PhoenixRenderer() {
    }

    private static final Color GLOW = new Color(255, 150, 40);

    /** Ground layer: the flight shadow, and a glow under the perched phoenix. */
    public static void drawGround(Phoenix self, Graphics2D g2, int camX, int camY) {
        if (self.state == Phoenix.State.DEAD) {
            return;
        }
        int sx = (int) self.x - camX, sy = (int) self.y - camY;
        if (sx < -300 || sy < -300 || sx > self.w.gc.screenWidth + 300 || sy > self.w.gc.screenHeight + 300) {
            return;
        }
        if (self.state == Phoenix.State.FLYING) {
            double k = 1 - 0.4 * self.alt / (Phoenix.ALTITUDE_TILES * self.w.ts);
            int sw = (int) (self.w.ts * 2.2 * k), sh = (int) (self.w.ts * 0.6 * k);
            g2.setColor(new Color(0, 0, 0, 70));
            g2.fillOval(sx - sw / 2, sy - sh / 2, sw, sh);
            return;
        }
        // Perched: a warm glow on the ground
        int r = (int) (self.w.ts * 2.2);
        g2.setPaint(new RadialGradientPaint(sx, sy, r, new float[]{0f, 1f},
                new Color[]{new Color(255, 140, 40, 90), new Color(255, 140, 40, 0)}));
        g2.fillOval(sx - r, sy - r, r * 2, r * 2);
        if (self.unit == null) {
            // Not a unit (the shaman is far): its sprite, without a health bar
            int px = (int) (self.type.size * self.w.ts);
            int frame = ((int) (self.w.time * 3)) % 2;
            BufferedImage img = Assets.animal(self.type, self.left, Assets.V_NORMAL, px, frame);
            g2.drawImage(img, sx - img.getWidth() / 2, sy - (int) (img.getHeight() * 0.95), null);
        }
    }

    /** Sky layer: the flying phoenix, its glow and its tail of flames. */
    public static void drawSky(Phoenix self, Graphics2D g2, int camX, int camY) {
        for (double[] e : self.embers) {
            int ex = (int) e[0] - camX, ey = (int) e[1] - camY;
            double k = 1 - e[3] / e[2];
            int size = (int) (3 + 5 * k);
            g2.setColor(new Color(255, (int) (120 + 120 * e[4] * k), 40, (int) (220 * k)));
            g2.fillRect(ex - size / 2, ey - size / 2, size, size);
        }
        if (self.state != Phoenix.State.FLYING) {
            return;
        }
        int sx = (int) self.x - camX, sy = (int) (self.y - self.alt) - camY;
        if (sx < -200 || sy < -200 || sx > self.w.gc.screenWidth + 200 || sy > self.w.gc.screenHeight + 200) {
            return;
        }
        int r = (int) (self.w.ts * 2.6);
        g2.setPaint(new RadialGradientPaint(sx, sy, r, new float[]{0f, 1f},
                new Color[]{new Color(GLOW.getRed(), GLOW.getGreen(), GLOW.getBlue(), 120), new Color(GLOW.getRed(), GLOW.getGreen(), GLOW.getBlue(), 0)}));
        g2.fillOval(sx - r, sy - r, r * 2, r * 2);
        boolean flapping = !self.gliding || self.t < 0.12 || self.t > 0.9;
        int frame = flapping ? ((int) (self.flapClock * 14)) % SkyArt.PHOENIX_FRAMES : SkyArt.PHOENIX_GLIDE;
        BufferedImage img = SkyArt.phoenix(frame, self.left);
        g2.drawImage(img, sx - img.getWidth() / 2, sy - img.getHeight() / 2, null);
    }
}
