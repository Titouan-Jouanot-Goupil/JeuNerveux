package com.example.app.game;

import java.awt.*;

/** Desktop drawing of {@link Mistral} (5.0.x, phone port step 1d: the rules keep no drawing, FEATURE-PHONE.md). */
public final class MistralRenderer {
    private MistralRenderer() {
    }

    private static final Color STREAK = new Color(255, 255, 255);

    /** White wind streaks over the sea (screen space from the camera). */
    public static void draw(Mistral self, Graphics2D g2, int camX, int camY, double darkness) {
        if (self.count == 0) {
            return;
        }
        Stroke old = g2.getStroke();
        g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int i = 0; i < self.count; i++) {
            double k = self.life[i] / self.maxLife[i];
            double fade = Math.sin(k * Math.PI);     // in and out
            int a = (int) (150 * fade * self.gust / Mistral.GUST_MAX * (1 - 0.6 * darkness));
            if (a <= 4) {
                continue;
            }
            double[] v = self.direction(self.sx[i], self.sy[i], 1);
            double x0 = self.sx[i] - camX, y0 = self.sy[i] - camY;
            double l = self.len[i] * (0.5 + 0.5 * self.gust);
            // A slightly bent stroke, like the wind curling
            double bx = -v[1] * self.w.ts * 0.08, by = v[0] * self.w.ts * 0.08;
            g2.setColor(new Color(STREAK.getRed(), STREAK.getGreen(), STREAK.getBlue(), Math.min(255, a)));
            g2.draw(new java.awt.geom.QuadCurve2D.Double(x0 - v[0] * l, y0 - v[1] * l, x0 - v[0] * l * 0.5 + bx, y0 - v[1] * l * 0.5 + by, x0, y0));
        }
        g2.setStroke(old);
    }
}
