package com.example.app.game;

import com.example.app.core.Gfx;
import com.example.app.core.Rgb;

/**
 * Drawing of {@link BossCall} (5.0.x, phone port step 1d: the rules keep no drawing; 5.1.0: through {@code core.Gfx},
 * on every platform; FEATURE-PHONE.md).
 */
public final class BossCallRenderer {
    private BossCallRenderer() {
    }

    /** On the ground: a circle that closes around the structure while the timer runs. */
    static void drawGround(BossCall self, Gfx g2, int camX, int camY) {
        if (self.at == null) {
            return;
        }
        Rgb c = self.at.boss() ? BossCall.BOSS : BossCall.MINI;
        int rx = (int) self.at.radius(), ry = (int) (self.at.radius() * SpotShrines.FLAT), x = (int) self.at.x() - camX, y = (int) self.at.y() - camY;
        g2.setColor(c.red(), c.green(), c.blue(), 28);
        g2.fillOval(x - rx, y - ry, 2 * rx, 2 * ry);
        g2.setColor(c.red(), c.green(), c.blue(), 200);
        g2.setStroke(3f);
        g2.drawArc(x - rx, y - ry, 2 * rx, 2 * ry, 90, -(int) Math.round(360 * (1 - self.left() / BossCall.SECONDS)));
        g2.setStroke(1f);
    }

}
