package com.example.app.game;

import com.example.app.ui.AwtColor;
import com.example.app.ui.Gui;

import java.awt.*;

/**
 * The game modes' HUD on the desktop (5.1.0, phone port step 2): the boss bar or a boss call's timer, the banners, the
 * trade and camp prompts, the cycle lines, the Endless panel. Moved word for word from the modes' renderers, which now
 * draw the world through {@code core.Gfx}; the HUD moves to it with the menus later (FEATURE-PHONE.md).
 */
public final class ModeHud {
    private ModeHud() {
    }

    /** Extra HUD drawn on top of the world. */
    public static void drawHud(GameMode self, Graphics2D g2) {
        if (self instanceof AdventureMode a) {
            drawHud(a, g2);
        } else if (self instanceof EndlessMode e) {
            drawHud(e, g2);
        }
    }

    private static void drawHud(AdventureMode self, Graphics2D g2) {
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
            drawHud(self.bossCall, g2);     // the timer of a boss being called back (4.20.42)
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
        if (flock >= 0 && !self.w.ending && !Minimap.of(self.w).isWorldMap()) {
            String prompt = "[" + com.example.app.handler.Keybinds.first(com.example.app.core.Action.INTERACT) + "] Trade with the " + Merchants.NAMES[flock];
            Gui.panel(g2, cx - 170, self.w.gc.screenHeight - 118, 340, 30);
            Gui.textCentered(g2, prompt, cx, self.w.gc.screenHeight - 98, Gui.BODY_BOLD, AwtColor.of(Merchants.COLORS[flock]));
        }

        // Camp hut: heroes are changed and camp upgrades bought here (4.20.13, #12)
        if (flock < 0 && !self.w.ending && !Minimap.of(self.w).isWorldMap() && self.atCampHut()) {
            String camp = "[" + com.example.app.handler.Keybinds.first(com.example.app.core.Action.CAMP) + "] Camp upgrades";
            String prompt = self.w.heroes.unlockedCount() > 0
                    ? "[" + com.example.app.handler.Keybinds.first(com.example.app.core.Action.HEROES) + "] Heroes   " + camp
                    : camp + " at the camp hut";
            Gui.panel(g2, cx - 170, self.w.gc.screenHeight - 118, 340, 30);
            Gui.textCentered(g2, prompt, cx, self.w.gc.screenHeight - 98, Gui.BODY_BOLD, new Color(140, 220, 140));
        }

        SaveData save = SaveData.get();
        int ly = Hud.belowPanel(self.w);
        if (save.cycleWon) {
            Gui.text(g2, "Victory! Cycle " + (save.cycle + 2) + " starts when this run ends", 16, ly + 38, Gui.SMALL_BOLD, Gui.GOLD);
        }
        if (save.cycle > 0) {
            Gui.text(g2, "Cycle " + (save.cycle + 1) + "  (enemies +" + (int) Math.round((self.w.enemyMul - 1) * 100) + "%)", 16, ly + 20, Gui.SMALL_BOLD, new Color(255, 120, 90));
        }
    }

    private static void drawHud(EndlessMode self, Graphics2D g2) {
        int x = self.w.gc.screenWidth - 190, y = 10;
        Gui.panel(g2, x, y, 180, 74);
        Gui.text(g2, "Wave " + Math.max(1, self.wave), x + 12, y + 26, Gui.H2, Gui.GOLD);
        String next = self.clearTimer >= 0 ? "Next wave soon" : "Next wave " + (int) Math.ceil(Math.max(0, self.waveTimer)) + "s";
        Gui.text(g2, next, x + 12, y + 46, Gui.SMALL, Gui.TEXT);
        Gui.text(g2, "Enemies " + self.waveAlive + "   Score " + self.score(), x + 12, y + 64, Gui.SMALL, Gui.MUTED);

        if (self.bannerTimer > 0 && self.banner != null) {
            Composite old = g2.getComposite();
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Math.min(1, self.bannerTimer)));
            Gui.textCentered(g2, self.banner, self.w.gc.screenWidth / 2, 140, Gui.H1, Gui.GOLD);
            g2.setComposite(old);
        }
    }

    /** The timer, where the boss's health bar will be. */
    private static void drawHud(BossCall self, Graphics2D g2) {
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
