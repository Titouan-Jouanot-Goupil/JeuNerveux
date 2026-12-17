package com.example.app.game;

import com.example.app.ui.Gui;

import java.awt.*;

/** Desktop drawing of {@link EndlessMode} (5.0.x, phone port step 1d: the rules keep no drawing, FEATURE-PHONE.md). */
public final class EndlessModeRenderer {
    private EndlessModeRenderer() {
    }

    public static void drawHud(EndlessMode self, Graphics2D g2) {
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
}
