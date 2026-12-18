package com.example.app.game;

import com.example.app.core.Art;
import com.example.app.core.Gfx;
import com.example.app.core.Rgb;
import com.example.app.core.Sprite;

/**
 * Drawing of {@link Merchants} (5.0.x, phone port step 1d: the rules keep no drawing; 5.1.0: through {@code core.Gfx},
 * on every platform; FEATURE-PHONE.md).
 */
public final class MerchantsRenderer {
    private MerchantsRenderer() {
    }

    private static final Rgb NEST = Rgb.of(110, 80, 50), NEST_DARK = Rgb.of(70, 48, 30), SHADOW = Rgb.of(0, 0, 0, 70);

    /** Nests at every roost, birds at the roosts, shadows of the flocks in flight. */
    public static void drawGround(Merchants self, Gfx g2, int camX, int camY) {
        int ts = self.w.ts;
        for (int[][] zoneRoosts : self.info.roosts) {
            if (zoneRoosts == null) {
                continue;
            }
            for (int[] r : zoneRoosts) {
                double nx = self.px(r[0]), ny = self.py(r[1]);
                if (self.w.isOnScreen(nx, ny, ts * 2)) {
                    drawNest(g2, (int) nx - camX, (int) ny - camY - ts / 4);
                }
            }
        }
        for (Merchants.Flock fl : self.flocks) {
            if (fl.zone < 0) {
                continue;
            }
            if (fl.flying) {
                self.forEachInFlight(fl, (bx, by, i) -> {
                    if (self.w.isOnScreen(bx, by, ts * 2)) {
                        int s = fl.id == 0 ? 8 : fl.id == 1 ? 16 : fl.id == 3 ? 12 : 20;
                        g2.setColor(SHADOW);
                        g2.fillOval((int) bx - camX - s / 2, (int) by - camY - s / 4, s, s / 2);
                    }
                });
                continue;
            }
            if (!self.w.isOnScreen(fl.x, fl.y, ts * 4)) {
                continue;
            }
            for (int i = 0; i < Merchants.ON_GROUND; i++) {
                Sprite img = g2.art().birdGround(fl.id, fl.pose[i], fl.left[i]);
                int bx = (int) (fl.x + fl.bx[i]) - camX, by = (int) (fl.y + fl.by[i]) - camY;
                g2.setColor(SHADOW);
                g2.fillOval(bx - img.getWidth() / 4, by - 4, img.getWidth() / 2, 7);
                g2.drawImage(img, bx - img.getWidth() / 2, by - img.getHeight());
            }
        }
    }

    private static void drawNest(Gfx g2, int cx, int cy) {
        g2.setColor(NEST_DARK);
        g2.fillOval(cx - 15, cy - 6, 30, 13);
        g2.setColor(NEST);
        g2.setStroke(2f);
        g2.drawOval(cx - 15, cy - 6, 30, 13);
        g2.drawLine(cx - 17, cy - 1, cx - 7, cy + 4);
        g2.drawLine(cx + 6, cy - 6, cx + 17, cy);
        g2.setColor(240, 230, 200);
        g2.fillOval(cx - 4, cy - 2, 5, 4);
        g2.fillOval(cx + 2, cy - 1, 5, 4);
    }

    /** Flocks in flight, over the night. */
    public static void drawSky(Merchants self, Gfx g2, int camX, int camY) {
        int ts = self.w.ts;
        for (Merchants.Flock fl : self.flocks) {
            if (!fl.flying) {
                continue;
            }
            boolean left = fl.toX < fl.fromX;
            self.forEachInFlight(fl, (bx, by, i) -> {
                double ay = by - Merchants.ALTITUDE_TILES * ts;
                if (!self.w.isOnScreen(bx, ay, ts * 2)) {
                    return;
                }
                // each bird flaps for a while, then glides
                double cycle = self.time + i * 0.37;
                int frame = (cycle % 3.2) < 2.0 ? (int) (cycle * (fl.id == 2 ? 7 : fl.id == 1 ? 9 : fl.id == 3 ? 11 : 14)) % Art.FLAP_FRAMES : Art.GLIDE;
                Sprite img = g2.art().birdFlying(fl.id, frame, left);
                g2.drawImage(img, (int) bx - camX - img.getWidth() / 2, (int) ay - camY - img.getHeight() / 2);
            });
        }
    }
}
