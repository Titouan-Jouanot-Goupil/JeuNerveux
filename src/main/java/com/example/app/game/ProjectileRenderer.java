package com.example.app.game;

import com.example.app.ui.AwtColor;

import java.awt.*;

/** Desktop drawing of {@link Projectile} (5.0.x, phone port step 1d: the rules keep no drawing, FEATURE-PHONE.md). */
public final class ProjectileRenderer {
    private ProjectileRenderer() {
    }

    public static void draw(Projectile self, Graphics2D g2, int camX, int camY) {
        int sx = (int) self.x - camX, sy = (int) self.y - camY;
        int r = (int) Math.max(3, self.radius);
        g2.setColor(new Color(0, 0, 0, 70));
        g2.fillOval(sx - r, sy - r + r * 3, r * 2, r);
        g2.setColor(AwtColor.of(self.color).darker().darker());
        g2.fillOval(sx - r - 1, sy - r - 1, r * 2 + 2, r * 2 + 2);
        g2.setColor(AwtColor.of(self.color));
        g2.fillOval(sx - r, sy - r, r * 2, r * 2);
        g2.setColor(Color.WHITE);
        g2.fillRect(sx - 1, sy - 1, 2, 2);
    }
}
