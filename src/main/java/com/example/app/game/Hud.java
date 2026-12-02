package com.example.app.game;

import com.example.app.ui.Gui;

import java.awt.*;

/** Heads-up display shared by every mode: health, level, army, heroes, time, dash. */
public final class Hud {

    private static final Color HP = new Color(210, 50, 50);
    private static final Color HP_BACK = new Color(60, 20, 20, 220);
    private static final Color XP = new Color(110, 170, 255);
    private static final Color XP_BACK = new Color(20, 30, 60, 220);
    private static final Color DASH = new Color(170, 210, 255);
    private static final Color ARMY = new Color(140, 255, 150);

    private Hud() {
    }

    public static void draw(Graphics2D g2, World w) {
        Unit p = w.player;
        if (p == null) {
            return;
        }
        int x = 10, y = 10, width = 240;
        Gui.panel(g2, x, y, width, 104);

        // Health
        Gui.bar(g2, x + 10, y + 10, width - 20, 16, p.hpRatio(), HP, HP_BACK);
        Gui.textCentered(g2, Math.max(0, Math.round(p.hp)) + " / " + Math.round(p.maxHp), x + width / 2, y + 23, Gui.SMALL_BOLD, Color.WHITE);

        // Level and experience
        Gui.text(g2, "Lv " + w.level, x + 10, y + 46, Gui.BODY_BOLD, Gui.GOLD);
        int need = World.xpToNext(w.level);
        Gui.bar(g2, x + 62, y + 35, width - 72, 12, w.xp / need, XP, XP_BACK);

        // Army, heroes and time
        Gui.text(g2, "Army " + w.army.size() + "/" + w.army.cap, x + 10, y + 70, Gui.BODY_BOLD, ARMY);
        Gui.text(g2, "Heroes " + w.heroes.deployedCount() + "/" + HeroRoster.MAX_DEPLOYED, x + 120, y + 70, Gui.BODY_BOLD, Gui.GOLD);
        Gui.text(g2, "Kills " + w.stats.kills, x + 10, y + 92, Gui.SMALL, Gui.MUTED);
        Gui.textRight(g2, RunStats.formatTime(w.stats.time), x + width - 10, y + 92, Gui.SMALL_BOLD, Gui.TEXT);

        // Dash cooldown (bottom left)
        int dx = 14, dy = w.gc.screenHeight - 30;
        double ready = 1 - Math.max(0, w.dashCooldown) / w.dashCooldownMax;
        Gui.bar(g2, dx, dy, 90, 10, ready, DASH, new Color(30, 40, 60, 200));
        Gui.text(g2, ready >= 1 ? "Dash [Space]" : "Dash", dx, dy - 4, Gui.SMALL, ready >= 1 ? Color.WHITE : Gui.MUTED);
        w.minimap.draw(g2, w);
        Gui.textRight(g2, "[H] Heroes   [M] Map   [Esc] Pause", w.gc.screenWidth - 12, w.gc.screenHeight - 12, Gui.SMALL, Gui.MUTED);
    }
}
