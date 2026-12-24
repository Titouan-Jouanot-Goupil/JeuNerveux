package com.example.app.game;

import com.example.app.core.Action;
import com.example.app.core.Gfx;
import com.example.app.core.Rgb;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;

import java.util.Arrays;

/**
 * The game modes' HUD: the boss bar or a boss call's timer, the banners, the trade and camp prompts, the cycle lines, the
 * Endless panel. Moved word for word from the modes' renderers; drawn through {@code core.Gfx}, so every platform shows it.
 */
public final class ModeHud {
    private ModeHud() {
    }

    /** Extra HUD drawn on top of the world. */
    public static void drawHud(GameMode self, Gfx g) {
        if (self instanceof AdventureMode a) {
            drawHud(a, g);
        } else if (self instanceof EndlessMode e) {
            drawHud(e, g);
        }
    }

    private static void drawHud(AdventureMode self, Gfx g) {
        int cx = self.w.host.screenWidth / 2;

        // Boss health bar when a boss or a side gate's mini boss is close or fighting
        Unit[] big = Arrays.copyOf(self.spawner.bosses, self.spawner.bosses.length + self.spawner.guards.length + 1);
        System.arraycopy(self.spawner.guards, 0, big, self.spawner.bosses.length, self.spawner.guards.length);
        big[big.length - 1] = self.phoenix.unit();
        boolean bar = false;
        for (Unit b : big) {
            if (b != null && !b.dead && self.w.player != null && Shown.is("show.hud_boss_bar", self.w)
                    && (b.distanceTo(self.w.player) < self.w.ts * 11 || (b.pack != null && b.pack.angryAtPlayer))) {
                int bx = 274, bw = self.w.host.screenWidth - bx - 22, by = 18;
                Ui.panel(g, bx - 10, by - 6, bw + 20, 44);
                Ui.textCentered(g, self.w.nameOf(b.type), bx + bw / 2, by + 12, TextStyle.BODY_BOLD, Rgb.of(255, 140, 120));
                Ui.bar(g, bx, by + 18, bw, 12, b.hpRatio(), Rgb.of(200, 40, 40), Rgb.of(50, 15, 15, 220));
                bar = true;
                break;
            }
        }
        if (!bar && Shown.is("show.hud_boss_timer", self.w)) {
            drawHud(self.bossCall, g);     // the timer of a boss being called back
        }

        if (self.bannerTimer > 0 && self.bannerTitle != null && Shown.is("show.hud_banners", self.w)) {
            float alpha = (float) Math.min(1, self.bannerTimer);
            Object old = g.getComposite();
            g.setAlpha(alpha);
            Ui.textCentered(g, self.bannerTitle, cx, 130,
                    Ui.fitting(g, self.bannerTitle, self.w.host.screenWidth - 40, TextStyle.H1, TextStyle.H2), Ui.GOLD);
            Ui.textCentered(g, self.bannerSub, cx, 158,
                    Ui.fitting(g, self.bannerSub, self.w.host.screenWidth - 40, TextStyle.BODY_BOLD, TextStyle.SMALL_BOLD), Ui.TEXT);
            g.setComposite(old);
        }

        if (!self.w.ending && !Minimap.of(self.w).isWorldMap() && Shown.is("show.hud_prompts", self.w)) {
            drawPrompt(self, g, cx);
        }
        if (Shown.is("show.hud_cycle", self.w)) {
            drawCycle(self, g);
        }
    }

    /** What a key does here: trade with the merchants close by, else what a camp hut is for. */
    private static void drawPrompt(AdventureMode self, Gfx g, int cx) {
        int flock = self.merchants.tradeable();
        if (flock >= 0) {
            String prompt = "[" + self.w.host.input.name(Action.INTERACT) + "] Trade with the " + Merchants.NAMES[flock];
            Ui.panel(g, cx - 170, self.w.host.screenHeight - 118, 340, 30);
            Ui.textCentered(g, prompt, cx, self.w.host.screenHeight - 98, TextStyle.BODY_BOLD, Merchants.COLORS[flock]);
        } else if (self.atCampHut()) {
            String camp = "[" + self.w.host.input.name(Action.CAMP) + "] Camp upgrades";
            String prompt = self.w.heroes.unlockedCount() > 0 && Shown.is("show.heroes_menu", self.w)
                    ? "[" + self.w.host.input.name(Action.HEROES) + "] Heroes   " + camp
                    : camp + " at the camp hut";
            Ui.panel(g, cx - 170, self.w.host.screenHeight - 118, 340, 30);
            Ui.textCentered(g, prompt, cx, self.w.host.screenHeight - 98, TextStyle.BODY_BOLD, Rgb.of(140, 220, 140));
        }
    }

    private static void drawCycle(AdventureMode self, Gfx g) {
        SaveData save = SaveData.get();
        int ly = Hud.belowPanel(self.w);
        if (save.cycleWon) {
            Ui.text(g, "Victory! Cycle " + (save.cycle + 2) + " starts when this run ends", 16, ly + 38, TextStyle.SMALL_BOLD, Ui.GOLD);
        }
        if (save.cycle > 0) {
            Ui.text(g, "Cycle " + (save.cycle + 1) + "  (enemies +" + (int) Math.round((self.w.enemyMul - 1) * 100) + "%)", 16,
                    ly + 20, TextStyle.SMALL_BOLD, Rgb.of(255, 120, 90));
        }
    }

    private static void drawHud(EndlessMode self, Gfx g) {
        if (Shown.is("show.hud_wave", self.w)) {
            drawWave(self, g);
        }
        if (self.bannerTimer > 0 && self.banner != null && Shown.is("show.hud_banners", self.w)) {
            Object old = g.getComposite();
            g.setAlpha((float) Math.min(1, self.bannerTimer));
            Ui.textCentered(g, self.banner, self.w.host.screenWidth / 2, 140,
                    Ui.fitting(g, self.banner, self.w.host.screenWidth - 40, TextStyle.H1, TextStyle.H2), Ui.GOLD);
            g.setComposite(old);
        }
    }

    private static void drawWave(EndlessMode self, Gfx g) {
        String wave = "Wave " + Math.max(1, self.wave);
        String next = self.clearTimer >= 0 ? "Next wave soon" : "Next wave " + (int) Math.ceil(Math.max(0, self.waveTimer)) + "s";
        String counts = "Enemies " + self.waveAlive + "   Score " + self.score();
        // 180 pixels wide, wider to the left for a wider font (libGDX's pixel font)
        int width = Math.max(180,
                24 + Math.max(g.stringWidth(TextStyle.H2, wave),
                Math.max(g.stringWidth(TextStyle.SMALL, next), g.stringWidth(TextStyle.SMALL, counts))));
        int x = self.w.host.screenWidth - 10 - width, y = 10;
        Ui.panel(g, x, y, width, 74);
        Ui.text(g, wave, x + 12, y + 26, TextStyle.H2, Ui.GOLD);
        Ui.text(g, next, x + 12, y + 46, TextStyle.SMALL, Ui.TEXT);
        Ui.text(g, counts, x + 12, y + 64, TextStyle.SMALL, Ui.MUTED);
    }

    /** The timer, where the boss's health bar will be. */
    private static void drawHud(BossCall self, Gfx g) {
        if (self.at() == null) {
            return;
        }
        double left = self.left();
        int bx = 274, bw = self.w.host.screenWidth - bx - 22, by = 18;
        Ui.panel(g, bx - 10, by - 6, bw + 20, 44);
        Ui.textCentered(g, self.w.nameOf(self.type(self.at())) + " appears in " + (int) Math.ceil(left) + " s", bx + bw / 2,
                by + 12, TextStyle.BODY_BOLD, self.at().boss() ? Rgb.of(255, 140, 120) : BossCall.MINI);
        Ui.bar(g, bx, by + 18, bw, 12, 1 - left / BossCall.SECONDS, self.at().boss() ? BossCall.BOSS
                : BossCall.MINI, Rgb.of(50, 25, 15, 220));
    }
}
