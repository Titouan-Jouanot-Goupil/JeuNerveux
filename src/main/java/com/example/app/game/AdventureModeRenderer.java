package com.example.app.game;

import com.example.app.ui.AwtColor;
import com.example.app.ui.Gui;

import java.awt.*;

/** Desktop drawing of {@link AdventureMode} (5.0.x, phone port step 1d: the rules keep no drawing, FEATURE-PHONE.md). */
public final class AdventureModeRenderer {
    private AdventureModeRenderer() {
    }

    public static void drawGround(AdventureMode self, Graphics2D g2, int camX, int camY) {
        // Little structures around the elite spots, mini bosses and bosses (4.20.16, #27)
        if (self.shrines == null && self.w.gc.tileM.isStreamed()) {
            self.shrines = new SpotShrines(self.w.gc.tileM.regions.info, self.w.ts);
        }
        if (self.shrines != null) {
            BossCallRenderer.drawGround(self.bossCall, g2, camX, camY);
            SpotShrinesRenderer.draw(self.shrines, g2, self.w, camX, camY);
        }
        for (double[] h : self.huts) {
            if (self.w.isOnScreen(h[0], h[1] - self.w.ts, self.w.ts * 3)) {
                CampHutRenderer.draw(g2, (int) h[0] - camX, (int) h[1] - camY, self.w.time);
            }
        }
        MerchantsRenderer.drawGround(self.merchants, g2, camX, camY);
        PhoenixRenderer.drawGround(self.phoenix, g2, camX, camY);
    }

    public static void drawWeather(AdventureMode self, Graphics2D g2, int camX, int camY) {
        WeatherRenderer.drawUnder(self.weather, g2, self.w.gc.screenWidth, self.w.gc.screenHeight);
    }

    public static void drawSky(AdventureMode self, Graphics2D g2, int camX, int camY) {
        MistralRenderer.draw(self.w.mistral, g2, camX, camY, self.w.darkness());
        WeatherRenderer.drawOver(self.weather, g2, self.w.darkness());
        MerchantsRenderer.drawSky(self.merchants, g2, camX, camY);
        PhoenixRenderer.drawSky(self.phoenix, g2, camX, camY);
    }

    public static void drawHud(AdventureMode self, Graphics2D g2) {
        int cx = self.w.gc.screenWidth / 2;

        // Boss health bar when a boss or a side gate's mini boss is close or fighting
        Unit[] big = java.util.Arrays.copyOf(self.spawner.bosses, self.spawner.bosses.length + self.spawner.guards.length + 1);
        System.arraycopy(self.spawner.guards, 0, big, self.spawner.bosses.length, self.spawner.guards.length);
        big[big.length - 1] = self.phoenix.unit();
        boolean bar = false;
        for (Unit b : big) {
            if (b != null && !b.dead && self.w.player != null
                    && (b.distanceTo(self.w.player) < self.w.ts * 11 || (b.pack != null && b.pack.angryAtPlayer))) {
                int bx = 274, bw = self.w.gc.screenWidth - bx - 22, by = 18;
                Gui.panel(g2, bx - 10, by - 6, bw + 20, 44);
                Gui.textCentered(g2, self.w.nameOf(b.type), bx + bw / 2, by + 12, Gui.BODY_BOLD, new Color(255, 140, 120));
                Gui.bar(g2, bx, by + 18, bw, 12, b.hpRatio(), new Color(200, 40, 40), new Color(50, 15, 15, 220));
                bar = true;
                break;
            }
        }
        if (!bar) {
            BossCallRenderer.drawHud(self.bossCall, g2);     // the timer of a boss being called back (4.20.42)
        }

        if (self.bannerTimer > 0 && self.bannerTitle != null) {
            float alpha = (float) Math.min(1, self.bannerTimer);
            Composite old = g2.getComposite();
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
            Gui.textCentered(g2, self.bannerTitle, cx, 130, Gui.H1, Gui.GOLD);
            Gui.textCentered(g2, self.bannerSub, cx, 158, Gui.BODY_BOLD, Gui.TEXT);
            g2.setComposite(old);
        }

        // Merchants: the trade prompt
        int flock = self.merchants.tradeable();
        if (flock >= 0 && !self.w.ending && !self.w.minimap.isWorldMap()) {
            String prompt = "[" + com.example.app.handler.Keybinds.first(com.example.app.handler.Keybinds.Action.INTERACT) + "] Trade with the " + Merchants.NAMES[flock];
            Gui.panel(g2, cx - 170, self.w.gc.screenHeight - 118, 340, 30);
            Gui.textCentered(g2, prompt, cx, self.w.gc.screenHeight - 98, Gui.BODY_BOLD, AwtColor.of(Merchants.COLORS[flock]));
        }

        // Camp hut: heroes are changed and camp upgrades bought here (4.20.13, #12)
        if (flock < 0 && !self.w.ending && !self.w.minimap.isWorldMap() && self.atCampHut()) {
            String camp = "[" + com.example.app.handler.Keybinds.first(com.example.app.handler.Keybinds.Action.CAMP) + "] Camp upgrades";
            String prompt = self.w.heroes.unlockedCount() > 0
                    ? "[" + com.example.app.handler.Keybinds.first(com.example.app.handler.Keybinds.Action.HEROES) + "] Heroes   " + camp
                    : camp + " at the camp hut";
            Gui.panel(g2, cx - 170, self.w.gc.screenHeight - 118, 340, 30);
            Gui.textCentered(g2, prompt, cx, self.w.gc.screenHeight - 98, Gui.BODY_BOLD, new Color(140, 220, 140));
        }

        SaveData save = SaveData.get();
        int ly = Hud.belowPanel(self.w);
        if (save.cycleWon) {
            Gui.text(g2, "Victory! Cycle " + (save.cycle + 2) + " starts when self run ends", 16, ly + 38, Gui.SMALL_BOLD, Gui.GOLD);
        }
        if (save.cycle > 0) {
            Gui.text(g2, "Cycle " + (save.cycle + 1) + "  (enemies +" + (int) Math.round((self.w.enemyMul - 1) * 100) + "%)", 16, ly + 20, Gui.SMALL_BOLD, new Color(255, 120, 90));
        }
    }
}
