package com.example.app.screen;

import com.example.app.GameCanvas;
import com.example.app.game.SaveData;
import com.example.app.game.Upgrade;
import com.example.app.game.World;
import com.example.app.handler.Keybinds;
import com.example.app.ui.Gui;

import java.awt.*;

/**
 * The camp upgrades during a run, at a camp hut (4.20.13, the user, GitHub #12: "upgrade camp essence without dying",
 * answer "at camp without dying"). The same rows as the Shaman Camp; this run's essence is spent first, then the
 * camp's. A rank applies at once (Companions from the next run). The game is paused while it is open.
 */
public final class CampPanel {

    private static String flash;
    private static double flashUntil;

    private CampPanel() {
    }

    /** Draws the panel; returns false when it is closed this frame. */
    public static boolean draw(GameCanvas gc, Graphics2D g2, World world) {
        SaveData save = SaveData.get();
        int sw = gc.screenWidth, sh = gc.screenHeight;
        Gui.dim(g2, sw, sh, 150);
        int rows = Upgrade.values().length, pw = sw - 24, ph = 96 + rows * 31 + 58;
        int px = (sw - pw) / 2, py = Math.max(10, (sh - ph) / 2);
        Gui.panel(g2, px, py, pw, ph);
        Gui.text(g2, "Camp upgrades", px + 20, py + 38, Gui.H1, Gui.GOLD);
        int run = (int) world.essenceEarned;
        Gui.textRight(g2, "Essence  " + world.essenceAtHut(save), px + pw - 20, py + 38, Gui.H2, Gui.ESSENCE);
        Gui.text(g2, "This run's essence (" + run + ") is spent first, then the camp's (" + save.essence
                + "). Ranks apply at once; Companions from the next run.", px + 22, py + 62, Gui.SMALL, Gui.MUTED);

        Upgrade bought = CampScreen.drawUpgradeRows(gc, g2, px + 8, py + 76, pw - 16, world);
        double now = System.nanoTime() / 1e9;
        if (bought != null) {
            flash = bought.displayName + " rank " + save.rank(bought) + "!"
                    + (bought == Upgrade.COMPANIONS ? " (from the next run)" : "");
            flashUntil = now + 1.5;
        }
        int by = py + ph - 48;
        if (flash != null && now < flashUntil) {
            Gui.text(g2, flash, px + 22, by + 26, Gui.BODY_BOLD, Gui.GOLD);
        }
        int bw = 200;
        return !Gui.button(gc, g2, px + pw - bw - 16, by, bw, 36,
                "Close  [" + Keybinds.first(Keybinds.Action.CAMP) + " / Esc]", true);
    }
}
