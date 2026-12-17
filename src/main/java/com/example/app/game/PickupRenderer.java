package com.example.app.game;

import java.awt.*;

/** Desktop drawing of {@link Pickup} (5.0.x, phone port step 1d: the rules keep no drawing, FEATURE-PHONE.md). */
public final class PickupRenderer {
    private PickupRenderer() {
    }

    private static final Color GLASS = new Color(230, 240, 255, 200);
    private static final Color POTION = new Color(225, 40, 60);
    private static final Color CORK = new Color(150, 100, 50);

    public static void draw(Pickup self, Graphics2D g2, int camX, int camY, double time) {
        if (self.life < 5 && ((int) (self.life * 6)) % 2 == 0) {
            return; // blinking before disappearing
        }
        int sx = (int) self.x - camX;
        int sy = (int) self.y - camY - (int) (Math.abs(Math.sin(time * 3)) * 4);
        g2.setColor(new Color(0, 0, 0, 60));
        g2.fillOval(sx - 7, (int) self.y - camY - 2, 14, 5);
        g2.setColor(POTION);
        g2.fillOval(sx - 7, sy - 14, 14, 14);
        g2.setColor(GLASS);
        g2.fillRect(sx - 3, sy - 20, 6, 7);
        g2.setColor(CORK);
        g2.fillRect(sx - 3, sy - 23, 6, 3);
        g2.setColor(new Color(255, 255, 255, 170));
        g2.fillOval(sx - 4, sy - 11, 4, 4);
        g2.setColor(new Color(60, 10, 20));
        g2.setStroke(new BasicStroke(1.2f));
        g2.drawOval(sx - 7, sy - 14, 14, 14);
    }
}
