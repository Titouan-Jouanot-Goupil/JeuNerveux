package com.example.app.game;

import com.example.app.ui.Gui;

import java.awt.*;

/** Heads-up display shared by every mode: health, army, time, dash. */
public final class Hud {

    private static final Color HP = new Color(210, 50, 50);
    private static final Color HP_BACK = new Color(60, 20, 20, 220);
    private static final Color DASH = new Color(170, 210, 255);

    private Hud() {
    }

    public static void draw(Graphics2D g2, World w) {
        Unit p = w.player;
        if (p == null) {
            return;
        }
        int x = 10, y = 10, width = 230;
        Gui.panel(g2, x, y, width, 74);

        // Health
        Gui.bar(g2, x + 10, y + 10, width - 20, 16, p.hpRatio(), HP, HP_BACK);
        Gui.textCentered(g2, Math.max(0, Math.round(p.hp)) + " / " + Math.round(p.maxHp), x + width / 2, y + 23, Gui.SMALL_BOLD, Color.WHITE);

        // Army and time
        Gui.text(g2, "Army " + w.army.size() + "/" + w.army.cap, x + 10, y + 46, Gui.BODY_BOLD, new Color(140, 255, 150));
        Gui.textRight(g2, RunStats.formatTime(w.stats.time), x + width - 10, y + 46, Gui.BODY_BOLD, Gui.TEXT);
        Gui.text(g2, "Kills " + w.stats.kills, x + 10, y + 66, Gui.SMALL, Gui.MUTED);

        // Dash cooldown (bottom left)
        int dx = 14, dy = w.gc.screenHeight - 30;
        double ready = 1 - Math.max(0, w.dashCooldown) / World.DASH_COOLDOWN;
        Gui.bar(g2, dx, dy, 90, 10, ready, DASH, new Color(30, 40, 60, 200));
        Gui.text(g2, ready >= 1 ? "Dash [Space]" : "Dash", dx, dy - 4, Gui.SMALL, ready >= 1 ? Color.WHITE : Gui.MUTED);
    }
}
