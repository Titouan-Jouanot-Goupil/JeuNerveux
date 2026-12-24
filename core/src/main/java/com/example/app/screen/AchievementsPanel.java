package com.example.app.screen;

import com.example.app.core.Gfx;
import com.example.app.core.Rgb;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;
import com.example.app.game.Achievements;
import com.example.app.game.Shown;
import com.example.app.game.World;

import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * The achievements, earned once for the whole game: two columns, gold when earned (with the date), grey and locked otherwise.
 * Opened from the title screen and the pause menu.
 */
public final class AchievementsPanel {

    private static final Rgb EARNED = Rgb.of(70, 62, 34, 160);
    private static final Rgb LOCKED = Rgb.of(30, 34, 46, 120);
    private static final SimpleDateFormat DATE = new SimpleDateFormat("d MMM yyyy", Locale.ENGLISH);

    private AchievementsPanel() {
    }

    /** w: the run it is opened over, null on the title screen. */
    public static void draw(App app, Gfx g, World w, Runnable close) {
        int sw = app.screenWidth, sh = app.screenHeight;
        Achievements a = Achievements.get();
        Achievements.Id[] all = Achievements.Id.values();
        boolean locked = Shown.is("show.achievements_locked", w), dates = Shown.is("show.achievements_date", w);
        boolean how = Shown.is("show.achievements_how", w);
        List<Achievements.Id> list = Arrays.stream(all).filter(id -> locked || a.has(id)).toList();
        // Rows of 42 px, tighter when they would not fit the screen
        int rows = (all.length + 1) / 2, rowH = Math.min(42, (sh - 76 - 56 - 12) / rows), colW = 352;
        int pw = 2 * colW + 36, ph = 76 + rows * rowH + 56, px = (sw - pw) / 2, py = Math.max(6, (sh - ph) / 2);
        Ui.panel(g, px, py, pw, ph, Ui.PANEL_SEE);
        Ui.text(g, "Achievements", px + 20, py + 38, TextStyle.H1, Ui.GOLD);
        Ui.textRight(g, a.count() + " / " + all.length + " earned (for every save)", px + pw - 20, py + 36, TextStyle.SMALL_BOLD,
                a.count() > 0 ? Ui.GOLD : Ui.MUTED);
        for (int i = 0; i < list.size(); i++) {
            Achievements.Id id = list.get(i);
            boolean on = a.has(id);
            int x = px + 14 + (i / rows) * (colW + 8), y = py + 60 + (i % rows) * rowH;
            g.setColor(on ? EARNED : LOCKED);
            g.fillRoundRect(x, y, colW, rowH - 5, 8, 8);
            // A gold star when earned, a grey dot otherwise
            g.setColor(on ? Ui.GOLD : Rgb.of(80, 84, 96));
            if (on) {
                star(g, x + 18, y + rowH * 3 / 7, 9);
            } else {
                g.fillOval(x + 12, y + rowH * 3 / 7 - 6, 12, 12);
            }
            String title = id.title + (on && dates ? "   " + DATE.format(new Date(a.earnedAt(id))) : "");
            Ui.text(g, Ui.fit(g, title, TextStyle.SMALL_BOLD, colW - 46), x + 36, y + rowH * 16 / 42, TextStyle.SMALL_BOLD,
                    on ? Ui.GOLD : Ui.TEXT);
            if (how) {
                String said = id.description + (on ? "" : Achievements.progress(w, id));
                Ui.text(g, Ui.fit(g, said, TextStyle.SMALL, colW - 46), x + 36, y + rowH * 31 / 42, TextStyle.SMALL, on ? Ui.TEXT : Ui.MUTED);
            }
        }
        Ui.button(g, app.keyH, sw / 2 - 80, py + ph - 48, 160, 38, "Close", true, close);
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
