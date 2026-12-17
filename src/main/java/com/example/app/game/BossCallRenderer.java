package com.example.app.game;

import com.example.app.ui.AwtColor;
import com.example.app.ui.Gui;

import java.awt.*;

/** Desktop drawing of {@link BossCall} (5.0.x, phone port step 1d: the rules keep no drawing, FEATURE-PHONE.md). */
public final class BossCallRenderer {
    private BossCallRenderer() {
    }

    /** On the ground: a circle that closes around the structure while the timer runs. */
    static void drawGround(BossCall self, Graphics2D g2, int camX, int camY) {
        if (self.at == null) {
            return;
        }
        Color c = AwtColor.of(self.at.boss() ? BossCall.BOSS : BossCall.MINI);
        int rx = (int) self.at.radius(), ry = (int) (self.at.radius() * SpotShrines.FLAT), x = (int) self.at.x() - camX, y = (int) self.at.y() - camY;
        g2.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), 28));
        g2.fillOval(x - rx, y - ry, 2 * rx, 2 * ry);
        g2.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), 200));
        g2.setStroke(new BasicStroke(3f));
        g2.drawArc(x - rx, y - ry, 2 * rx, 2 * ry, 90, -(int) Math.round(360 * (1 - self.left() / BossCall.SECONDS)));
        g2.setStroke(new BasicStroke(1f));
    }

    /** The timer, where the boss's health bar will be. */
    static void drawHud(BossCall self, Graphics2D g2) {
        if (self.at == null) {
            return;
        }
        double left = self.left();
        int bx = 274, bw = self.w.gc.screenWidth - bx - 22, by = 18;
        Gui.panel(g2, bx - 10, by - 6, bw + 20, 44);
        Gui.textCentered(g2, self.w.nameOf(self.type(self.at)) + " appears in " + (int) Math.ceil(left) + " s", bx + bw / 2, by + 12, Gui.BODY_BOLD, self.at.boss() ? new Color(255, 140, 120) : AwtColor.of(BossCall.MINI));
        Gui.bar(g2, bx, by + 18, bw, 12, 1 - left / BossCall.SECONDS, AwtColor.of(self.at.boss() ? BossCall.BOSS : BossCall.MINI), new Color(50, 25, 15, 220));
    }
}
