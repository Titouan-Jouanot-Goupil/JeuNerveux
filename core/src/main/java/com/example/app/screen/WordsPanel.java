package com.example.app.screen;

import com.example.app.core.Gfx;
import com.example.app.core.Rgb;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;
import com.example.app.game.Words;

import java.util.List;

/** How the game calls things, a page a subject. Opened from the title screen and the pause menu. */
final class WordsPanel {

    private static final int WIDTH = 740, HEIGHT = 552, WORD_W = 170, TAB_H = 26, GAP = 4, LINE_H = 14;
    private static final Rgb ROW = Rgb.of(36, 42, 58, 120);

    /** The page shown, kept from one opening to the next. */
    private static int page;

    private WordsPanel() {
    }

    static void draw(App app, Gfx g, Runnable close) {
        int px = (app.screenWidth - WIDTH) / 2, py = (app.screenHeight - HEIGHT) / 2, w = WIDTH - 28;
        Ui.panel(g, px, py, WIDTH, HEIGHT, Ui.PANEL);
        Ui.text(g, "The game's words", px + 20, py + 36, TextStyle.H1, Ui.GOLD);
        List<Words.Page> pages = Words.pages();
        if (pages.isEmpty()) {
            Ui.text(g, "The list cannot be read.", px + 20, py + 80, TextStyle.BODY, Ui.TEXT);
        } else {
            tabs(app, g, pages, px + 14, py + 50, w);
            entries(g, pages.get(page).entries(), px + 14, py + 50 + TAB_H + 10, w);
        }
        Ui.button(g, app.keyH, px + WIDTH - 120, py + 8, 106, 34, "Close", true, close);
    }

    private static void tabs(App app, Gfx g, List<Words.Page> pages, int x, int y, int w) {
        int tabW = (w - (pages.size() - 1) * GAP) / pages.size();
        for (int i = 0; i < pages.size(); i++) {
            int to = i;
            Ui.button(g, app.keyH, x + i * (tabW + GAP), y, tabW, TAB_H, pages.get(i).title(), i != page, () -> page = to);
        }
    }

    private static void entries(Gfx g, List<Words.Entry> entries, int x, int y, int w) {
        for (Words.Entry e : entries) {
            List<String> lines = Ui.wrap(g, e.meaning(), TextStyle.SMALL, w - WORD_W - 14);
            int h = lines.size() * LINE_H + 9;
            g.setColor(ROW);
            g.fillRoundRect(x, y, w, h, 8, 8);
            Ui.text(g, Ui.fit(g, e.word(), TextStyle.SMALL_BOLD, WORD_W - 14), x + 10, y + 16, TextStyle.SMALL_BOLD, Ui.GOLD);
            for (int i = 0; i < lines.size(); i++) {
                Ui.text(g, lines.get(i), x + WORD_W, y + 16 + i * LINE_H, TextStyle.SMALL, Ui.TEXT);
            }
            y += h + 3;
        }
    }
}
