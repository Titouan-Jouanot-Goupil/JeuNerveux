package com.example.app.game;

import com.example.app.core.Art;
import com.example.app.core.Gfx;
import com.example.app.core.Motion;
import com.example.app.core.Rgb;
import com.example.app.core.Sprite;

/** Drawing of {@link Phoenix} (the rules keep no drawing; through {@code core.Gfx}, on every platform; FEATURE-PHONE.md). */
public final class PhoenixRenderer {
    private PhoenixRenderer() {
    }

    private static final Rgb GLOW = Rgb.of(255, 150, 40);

    /** Ground layer: the flight shadow, and a glow under the perched phoenix. */
    public static void drawGround(Phoenix self, Gfx g2, int camX, int camY) {
        if (self.state == Phoenix.State.DEAD) {
            return;
        }
        int sx = (int) self.x - camX, sy = (int) self.y - camY;
        if (sx < -300 || sy < -300 || sx > self.w.host.screenWidth + 300 || sy > self.w.host.screenHeight + 300) {
            return;
        }
        if (self.state == Phoenix.State.FLYING) {
            double k = 1 - 0.4 * self.alt / (Phoenix.ALTITUDE_TILES * self.w.ts);
            int sw = (int) (self.w.ts * 2.2 * k), sh = (int) (self.w.ts * 0.6 * k);
            g2.setColor(0, 0, 0, 70);
            g2.fillOval(sx - sw / 2, sy - sh / 2, sw, sh);
            return;
        }
        // Perched: a warm glow on the ground
        int r = (int) (self.w.ts * 2.2);
        g2.setRadial(sx, sy, r, new float[]{0f, 1f},
                new Rgb[]{Rgb.of(255, 140, 40, 90), Rgb.of(255, 140, 40, 0)});
        g2.fillOval(sx - r, sy - r, r * 2, r * 2);
        if (self.unit == null) {
            // Not a unit (the shaman is far): its sprite, without a health bar
            int px = (int) (self.type.size * self.w.ts);
            Motion m = g2.art().motion(self.type);
            int frame = m == Motion.DRAWN ? (int) (self.w.time * 3) % 2 : m.loop(Motion.State.IDLE, self.w.time);
            Sprite img = g2.art().animal(self.type, self.left, Art.V_NORMAL, px, frame);
            g2.drawImage(img, sx - img.getWidth() / 2, sy - (int) (img.getHeight() * 0.95));
        }
    }

    /** Sky layer: the flying phoenix, its glow and its tail of flames. */
    public static void drawSky(Phoenix self, Gfx g2, int camX, int camY) {
        for (double[] e : self.embers) {
            int ex = (int) e[0] - camX, ey = (int) e[1] - camY;
            double k = 1 - e[3] / e[2];
            int size = (int) (3 + 5 * k);
            g2.setColor(255, (int) (120 + 120 * e[4] * k), 40, (int) (220 * k));
            g2.fillRect(ex - size / 2, ey - size / 2, size, size);
        }
        if (self.state != Phoenix.State.FLYING) {
            return;
        }
        int sx = (int) self.x - camX, sy = (int) (self.y - self.alt) - camY;
        if (sx < -200 || sy < -200 || sx > self.w.host.screenWidth + 200 || sy > self.w.host.screenHeight + 200) {
            return;
        }
        int r = (int) (self.w.ts * 2.6);
        g2.setRadial(sx, sy, r, new float[]{0f, 1f},
                new Rgb[]{Rgb.of(GLOW.red(), GLOW.green(), GLOW.blue(), 120), Rgb.of(GLOW.red(), GLOW.green(), GLOW.blue(), 0)});
        g2.fillOval(sx - r, sy - r, r * 2, r * 2);
        boolean flapping = !self.gliding || self.t < 0.12 || self.t > 0.9;
        int frame = flapping ? ((int) (self.flapClock * 14)) % Art.PHOENIX_FRAMES : Art.PHOENIX_GLIDE;
        Sprite img = g2.art().phoenix(frame, self.left);
        g2.drawImage(img, sx - img.getWidth() / 2, sy - img.getHeight() / 2);
    }
}
