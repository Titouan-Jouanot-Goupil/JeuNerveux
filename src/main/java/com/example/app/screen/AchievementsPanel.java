package com.example.app.screen;

import com.example.app.GameCanvas;
import com.example.app.game.Achievements;
import com.example.app.ui.Gui;

import java.awt.*;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * The achievements (4.8.0), earned once for the whole game: two columns, gold when earned (with the date), grey and
 * locked otherwise. Opened from the title screen and the pause menu.
 */
public final class AchievementsPanel {

    private static final Color EARNED = new Color(70, 62, 34, 160);
    private static final Color LOCKED = new Color(30, 34, 46, 120);
    private static final SimpleDateFormat DATE = new SimpleDateFormat("d MMM yyyy", Locale.ENGLISH);

    private AchievementsPanel() {
    }

    /** Draws the panel; false once its Close button is clicked. */
    public static boolean draw(GameCanvas gc, Graphics2D g2) {
        int sw = gc.screenWidth, sh = gc.screenHeight;
        Achievements a = Achievements.get();
        Achievements.Id[] all = Achievements.Id.values();
        // Rows of 42 px, tighter when they would not fit the screen (21 achievements since 4.20.59: 39 px)
        int rows = (all.length + 1) / 2, rowH = Math.min(42, (sh - 76 - 56 - 12) / rows), colW = 352;
        int pw = 2 * colW + 36, ph = 76 + rows * rowH + 56, px = (sw - pw) / 2, py = Math.max(6, (sh - ph) / 2);
        Gui.panel(g2, px, py, pw, ph, Gui.PANEL_SEE);
        Gui.text(g2, "Achievements", px + 20, py + 38, Gui.H1, Gui.GOLD);
        Gui.textRight(g2, a.count() + " / " + all.length + " earned (for every save)", px + pw - 20, py + 36, Gui.SMALL_BOLD,
                a.count() > 0 ? Gui.GOLD : Gui.MUTED);
        for (int i = 0; i < all.length; i++) {
            Achievements.Id id = all[i];
            boolean on = a.has(id);
            int x = px + 14 + (i / rows) * (colW + 8), y = py + 60 + (i % rows) * rowH;
            g2.setColor(on ? EARNED : LOCKED);
            g2.fillRoundRect(x, y, colW, rowH - 5, 8, 8);
            // A gold star when earned, a grey dot otherwise
            g2.setColor(on ? Gui.GOLD : new Color(80, 84, 96));
            if (on) {
                star(g2, x + 18, y + 18, 9);
            } else {
                g2.fillOval(x + 12, y + 12, 12, 12);
            }
            String title = id.title + (on ? "   " + DATE.format(new Date(a.earnedAt(id))) : "");
            Gui.text(g2, Gui.fit(g2, title, Gui.SMALL_BOLD, colW - 46), x + 36, y + 16, Gui.SMALL_BOLD, on ? Gui.GOLD : Gui.TEXT);
            Gui.text(g2, Gui.fit(g2, id.description, Gui.SMALL, colW - 46), x + 36, y + 31, Gui.SMALL, on ? Gui.TEXT : Gui.MUTED);
        }
        return !Gui.button(gc, g2, sw / 2 - 80, py + ph - 48, 160, 38, "Close", true);
    }

    private static void star(Graphics2D g2, int cx, int cy, int r) {
        int[] xs = new int[10], ys = new int[10];
        for (int i = 0; i < 10; i++) {
            double a = -Math.PI / 2 + i * Math.PI / 5, rr = i % 2 == 0 ? r : r * 0.45;
            xs[i] = (int) Math.round(cx + Math.cos(a) * rr);
            ys[i] = (int) Math.round(cy + Math.sin(a) * rr);
        }
        g2.fillPolygon(xs, ys, 10);
    }
}
