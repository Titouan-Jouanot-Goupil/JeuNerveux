package com.example.app.game;

import com.example.app.core.Gfx;

/**
 * Drawing of {@link Behaviors} (5.0.x, phone port step 1d: the rules keep no drawing; 5.1.0: through {@code core.Gfx},
 * on every platform; FEATURE-PHONE.md).
 */
public final class BehaviorsRenderer {
    private BehaviorsRenderer() {
    }

    public static void draw(Behaviors self, Gfx g2, int camX, int camY) {
        for (Projectile p : self.projectiles) {
            if (self.w.isOnScreen(p.x, p.y, self.ts)) {
                ProjectileRenderer.draw(p, g2, camX, camY);
            }
        }
        for (Unit u : self.w.units) {
            if (u.dead || (u.kind != Behaviors.DRAGON && u.kind != Behaviors.PHOENIX) || !self.w.isOnScreen(u.x, u.y, self.ts * 8)) {
                continue;
            }
            if (u.breathTime >= 0 || u.breathFx > 0) {
                double range = self.ts * Behaviors.BREATH_TILES + u.radius;
                double hx = u.x - camX, hy = u.y - u.px * 0.3 - camY;
                double start = -Math.toDegrees(u.breathAngle + Behaviors.BREATH_HALF_ANGLE);
                double extent = Math.toDegrees(Behaviors.BREATH_HALF_ANGLE * 2);     // the cone: a pie slice
                if (u.breathTime >= 0) {
                    double k = 1 - u.breathTime / Behaviors.BREATH_WARN;
                    g2.setColor(255, 80, 30, (int) (40 + 60 * k));
                    g2.fillPie(hx - range, hy - range, range * 2, range * 2, start, extent);
                    g2.setColor(255, 200, 80, 160);
                    g2.setStroke(2f);
                    g2.drawPie(hx - range, hy - range, range * 2, range * 2, start, extent);
                } else {
                    float a = (float) Math.min(1, u.breathFx / 0.45);
                    g2.setColor(255, 150, 40, (int) (200 * a));
                    g2.fillPie(hx - range, hy - range, range * 2, range * 2, start, extent);
                    g2.setColor(255, 235, 140, (int) (220 * a));
                    g2.fillPie(hx - range * 0.6, hy - range * 0.6, range * 1.2, range * 1.2, start, extent);
                }
            }
        }
    }
}
