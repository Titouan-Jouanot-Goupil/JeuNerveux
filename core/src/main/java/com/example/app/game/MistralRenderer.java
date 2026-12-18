package com.example.app.game;

import com.example.app.core.Gfx;
import com.example.app.core.Rgb;

/**
 * Drawing of {@link Mistral} (5.0.x, phone port step 1d: the rules keep no drawing; 5.1.0: through {@code core.Gfx}, on
 * every platform; FEATURE-PHONE.md).
 */
public final class MistralRenderer {
    private MistralRenderer() {
    }

    private static final Rgb STREAK = Rgb.of(255, 255, 255);

    /** White wind streaks over the sea (screen space from the camera). */
    public static void draw(Mistral self, Gfx g2, int camX, int camY, double darkness) {
        if (self.count == 0) {
            return;
        }
        Object old = g2.getStroke();
        g2.setStrokeRound(2f);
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
            g2.setColor(STREAK.red(), STREAK.green(), STREAK.blue(), Math.min(255, a));
            g2.drawQuadCurve(x0 - v[0] * l, y0 - v[1] * l, x0 - v[0] * l * 0.5 + bx, y0 - v[1] * l * 0.5 + by, x0, y0);
        }
        g2.setStroke(old);
    }
}
