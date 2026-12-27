package com.example.app.game;

import com.example.app.core.Gfx;
import com.example.app.core.Sprite;

/**
 * Drawing of {@link AdventureMode} (the rules keep no drawing; through {@code core.Gfx}, on every platform; FEATURE-PHONE.md).
 */
public final class AdventureModeRenderer {
    private AdventureModeRenderer() {
    }

    /** How dark a zone in the shadow is by day, 0 to 255: a night is 1.6 times as dark. */
    private static final int SHADOW_ALPHA = 105;

    public static void drawGround(AdventureMode self, Gfx g2, int camX, int camY) {
        // Little structures around the elite spots, mini bosses and bosses
        if (self.shrines == null && self.w.host.tileM.isStreamed()) {
            self.shrines = new SpotShrines(self.w.host.tileM.regions.info, self.w.ts);
        }
        if (self.shrines != null) {
            BossCallRenderer.drawGround(self.bossCall, g2, camX, camY);
            SpotShrinesRenderer.draw(self.shrines, g2, self.w, camX, camY);
        }
        for (double[] h : self.huts) {
            if (self.w.isOnScreen(h[0], h[1] - self.w.ts, self.w.ts * 3)) {
                drawHut(g2, (int) h[0] - camX, (int) h[1] - camY, self.w.time);
            }
        }
        VillageRenderer.drawGround(self.village(), self.w, g2, camX, camY);
        VillageRenderer.drawLostPet(self.quests().pet, self.w, g2, camX, camY);
        drawTrail(self.quests().stranger.trail(), self.w, g2, camX, camY);
        MerchantsRenderer.drawGround(self.merchants, g2, camX, camY);
        PhoenixRenderer.drawGround(self.phoenix, g2, camX, camY);
    }

    public static void drawWeather(AdventureMode self, Gfx g2, int camX, int camY) {
        WeatherRenderer.drawUnder(self.weather, g2, self.w.host.screenWidth, self.w.host.screenHeight);
        drawShadow(self, g2);
    }

    public static void drawSky(AdventureMode self, Gfx g2, int camX, int camY) {
        MistralRenderer.draw(self.w.mistral, g2, camX, camY, self.w.darkness());
        WeatherRenderer.drawOver(self.weather, g2, self.w.darkness());
        MerchantsRenderer.drawSky(self.merchants, g2, camX, camY);
        PhoenixRenderer.drawSky(self.phoenix, g2, camX, camY);
    }

    /** The shadow over a zone the player emptied: by day too, but never so dark that one cannot see who comes. */
    private static void drawShadow(AdventureMode self, Gfx g2) {
        int dark = (int) (SHADOW_ALPHA * self.darkPath().around());
        if (dark > 0) {
            g2.setColor(30, 8, 46, dark);
            g2.fillRect(0, 0, self.w.host.screenWidth, self.w.host.screenHeight);
        }
    }

    private static void drawBoot(Gfx g2, int x, int y, Trail.Print p, int sole, int heel, int r, int g, int b, int a) {
        g2.setColor(r, g, b, a);
        for (int k = 0; k <= 4; k += 2) {
            g2.fillOval(x + (int) (p.dx() * (2 + k)) - sole, y + (int) (p.dy() * (2 + k)) - sole, 2 * sole, 2 * sole);
        }
        g2.fillOval(x - (int) (p.dx() * 9) - heel, y - (int) (p.dy() * 9) - heel, 2 * heel, 2 * heel);
    }

    /** Boot prints in the ground, and the fire they lead to. */
    private static void drawTrail(Trail trail, World w, Gfx g2, int camX, int camY) {
        if (trail == null) {
            return;
        }
        for (Trail.Print p : trail.prints) {
            if (p != trail.end() && w.isOnScreen(p.x(), p.y(), w.ts)) {
                int x = (int) p.x() - camX, y = (int) p.y() - camY;
                // The sole, a gap, the heel; a lighter edge of pressed ground, to be seen on grass as on earth
                drawBoot(g2, x, y, p, 7, 5, 150, 120, 80, 120);
                drawBoot(g2, x, y, p, 5, 4, 34, 22, 14, 230);
            }
        }
        if (w.isOnScreen(trail.end().x(), trail.end().y(), w.ts)) {
            drawFire(g2, (int) trail.end().x() - camX, (int) trail.end().y() - camY, w.time);
        }
    }

    /**
     * Draws a hut whose door stands at (x, y) on screen, with a flickering fire to its right.
     * @param time world time in seconds (fire flicker and smoke)
     */
    private static void drawHut(Gfx g2, int x, int y, double time) {
        Sprite img = g2.art().campHut();
        int iw = img.getWidth(), ih = img.getHeight();
        g2.setColor(0, 0, 0, 70);
        g2.fillOval(x - iw / 2 + 6, y - 10, iw - 12, 18);
        g2.drawImage(img, x - iw / 2, y - ih);
        drawFire(g2, x + iw / 2 - 6, y + 2, time);
        // Smoke from the roof hole
        int sx = x, sy = y - ih + 9;
        for (int i = 0; i < 3; i++) {
            double t = (time * 0.6 + i / 3.0) % 1.0;
            int a = (int) (90 * (1 - t));
            g2.setColor(200, 200, 205, a);
            int r = 6 + (int) (t * 10);
            g2.fillOval(sx + (int) (Math.sin(time + i) * 4 + t * 8) - r / 2, sy - (int) (t * 40) - r / 2, r, r);
        }
    }

    /** Stones, then two flames that flicker. */
    static void drawFire(Gfx g2, int fx, int fy, double time) {
        g2.setColor(0, 0, 0, 60);
        g2.fillOval(fx - 12, fy - 4, 24, 9);
        g2.setColor(110, 110, 118);
        for (int i = 0; i < 6; i++) {
            double a = i * Math.PI / 3;
            g2.fillRect(fx + (int) Math.round(Math.cos(a) * 9) - 3, fy + (int) Math.round(Math.sin(a) * 4) - 2, 6, 4);
        }
        double f = 0.75 + 0.25 * Math.sin(time * 11) * Math.sin(time * 7.3 + 1);
        int fh = (int) (18 * f);
        g2.setColor(235, 90, 30);
        g2.fillPolygon(new int[]{fx - 7, fx, fx + 7}, new int[]{fy, fy - fh, fy}, 3);
        g2.setColor(255, 200, 70);
        g2.fillPolygon(new int[]{fx - 4, fx + 1, fx + 4}, new int[]{fy, fy - fh * 2 / 3, fy}, 3);
    }
}
