package com.example.app.screen;

import com.example.app.core.Gfx;
import com.example.app.core.Rgb;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;
import com.example.app.game.Achievements;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * The achievements (4.8.0), earned once for the whole game: two columns, gold when earned (with the date), grey and
 * locked otherwise. Opened from the title screen and the pause menu.
 */
public final class AchievementsPanel {

    private static final Rgb EARNED = Rgb.of(70, 62, 34, 160);
    private static final Rgb LOCKED = Rgb.of(30, 34, 46, 120);
    private static final SimpleDateFormat DATE = new SimpleDateFormat("d MMM yyyy", Locale.ENGLISH);

    private AchievementsPanel() {
    }

    /** Draws the panel; false once its Close button is clicked. */
    public static boolean draw(App gc, Gfx g) {
        int sw = gc.screenWidth, sh = gc.screenHeight;
        Achievements a = Achievements.get();
        Achievements.Id[] all = Achievements.Id.values();
        // Rows of 42 px, tighter when they would not fit the screen (21 achievements since 4.20.59: 39 px)
        int rows = (all.length + 1) / 2, rowH = Math.min(42, (sh - 76 - 56 - 12) / rows), colW = 352;
        int pw = 2 * colW + 36, ph = 76 + rows * rowH + 56, px = (sw - pw) / 2, py = Math.max(6, (sh - ph) / 2);
        Ui.panel(g, px, py, pw, ph, Ui.PANEL_SEE);
        Ui.text(g, "Achievements", px + 20, py + 38, TextStyle.H1, Ui.GOLD);
        Ui.textRight(g, a.count() + " / " + all.length + " earned (for every save)", px + pw - 20, py + 36, TextStyle.SMALL_BOLD,
                a.count() > 0 ? Ui.GOLD : Ui.MUTED);
        for (int i = 0; i < all.length; i++) {
            Achievements.Id id = all[i];
            boolean on = a.has(id);
            int x = px + 14 + (i / rows) * (colW + 8), y = py + 60 + (i % rows) * rowH;
            g.setColor(on ? EARNED : LOCKED);
            g.fillRoundRect(x, y, colW, rowH - 5, 8, 8);
            // A gold star when earned, a grey dot otherwise
            g.setColor(on ? Ui.GOLD : Rgb.of(80, 84, 96));
            if (on) {
                star(g, x + 18, y + 18, 9);
            } else {
                g.fillOval(x + 12, y + 12, 12, 12);
            }
            String title = id.title + (on ? "   " + DATE.format(new Date(a.earnedAt(id))) : "");
            Ui.text(g, Ui.fit(g, title, TextStyle.SMALL_BOLD, colW - 46), x + 36, y + 16, TextStyle.SMALL_BOLD, on ? Ui.GOLD : Ui.TEXT);
            Ui.text(g, Ui.fit(g, id.description, TextStyle.SMALL, colW - 46), x + 36, y + 31, TextStyle.SMALL, on ? Ui.TEXT : Ui.MUTED);
        }
        return !Ui.button(g, gc.keyH, sw / 2 - 80, py + ph - 48, 160, 38, "Close", true);
    }

    private static void star(Gfx g, int cx, int cy, int r) {
        int[] xs = new int[10], ys = new int[10];
        for (int i = 0; i < 10; i++) {
            double a = -Math.PI / 2 + i * Math.PI / 5, rr = i % 2 == 0 ? r : r * 0.45;
            xs[i] = (int) Math.round(cx + Math.cos(a) * rr);
            ys[i] = (int) Math.round(cy + Math.sin(a) * rr);
        }
        g.fillPolygon(xs, ys, 10);
    }
}
