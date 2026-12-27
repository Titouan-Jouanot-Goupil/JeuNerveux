package com.example.app.game;

import com.example.app.core.Gfx;
import com.example.app.core.Rgb;

/** Drawing of {@link Pickup} (the rules keep no drawing; through {@code core.Gfx}, on every platform; FEATURE-PHONE.md). */
public final class PickupRenderer {
    private PickupRenderer() {
    }

    private static final Rgb GLASS = Rgb.of(230, 240, 255, 200);
    private static final Rgb POTION = Rgb.of(225, 40, 60);
    private static final Rgb CORK = Rgb.of(150, 100, 50);

    public static void draw(Pickup self, Gfx g2, int camX, int camY, double time) {
        if (self.life < 5 && ((int) (self.life * 6)) % 2 == 0) {
            return; // blinking before disappearing
        }
        int sx = (int) self.x - camX;
        int sy = (int) self.y - camY - (int) (Math.abs(Math.sin(time * 3)) * 4);
        g2.setColor(0, 0, 0, 60);
        g2.fillOval(sx - 7, (int) self.y - camY - 2, 14, 5);
        flask(g2, sx, sy);
    }

    /** The flask alone, standing there. */
    static void flask(Gfx g2, int sx, int sy) {
        g2.setColor(POTION);
        g2.fillOval(sx - 7, sy - 14, 14, 14);
        g2.setColor(GLASS);
        g2.fillRect(sx - 3, sy - 20, 6, 7);
        g2.setColor(CORK);
        g2.fillRect(sx - 3, sy - 23, 6, 3);
        g2.setColor(255, 255, 255, 170);
        g2.fillOval(sx - 4, sy - 11, 4, 4);
        g2.setColor(60, 10, 20);
        g2.setStroke(1.2f);
        g2.drawOval(sx - 7, sy - 14, 14, 14);
    }
}
