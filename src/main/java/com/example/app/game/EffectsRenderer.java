package com.example.app.game;

import com.example.app.ui.AwtFont;

import java.awt.*;

/** Desktop drawing of {@link Effects} (5.0.x, phone port step 1d: the rules keep no drawing, FEATURE-PHONE.md). */
public final class EffectsRenderer {
    private EffectsRenderer() {
    }

    public static void drawGround(Effects self, Graphics2D g2, int camX, int camY) {
        Stroke old = g2.getStroke();
        g2.setStroke(new BasicStroke(3f));
        for (Effects.Ring r : self.rings) {
            double k = 1 - r.life / r.maxLife;
            double radius = r.r0 + (r.r1 - r.r0) * k;
            int alpha = (int) (220 * (1 - k));
            g2.setColor(new Color(r.color.red(), r.color.green(), r.color.blue(), Math.max(0, alpha)));
            g2.drawOval((int) (r.x - radius) - camX, (int) (r.y - radius * 0.6) - camY, (int) (radius * 2), (int) (radius * 1.2));
        }
        g2.setStroke(old);
    }

    public static void drawTop(Effects self, Graphics2D g2, int camX, int camY) {
        for (Effects.FloatText t : self.texts) {
            float a = (float) Math.min(1, t.life / (t.maxLife * 0.5));
            g2.setFont(AwtFont.of(t.style));
            FontMetrics fm = g2.getFontMetrics();
            int w = fm.stringWidth(t.text);
            int sx = (int) t.x - camX - w / 2;
            int sy = (int) t.y - camY;
            g2.setColor(new Color(0, 0, 0, (int) (180 * a)));
            g2.drawString(t.text, sx + 1, sy + 1);
            g2.setColor(new Color(t.color.red(), t.color.green(), t.color.blue(), (int) (255 * a)));
            g2.drawString(t.text, sx, sy);
        }
    }
}
