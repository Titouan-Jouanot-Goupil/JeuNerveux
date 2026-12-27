package com.example.app.screen;

import com.example.app.core.Gfx;
import com.example.app.core.Rgb;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;
import com.example.app.game.Uses;
import com.example.app.game.Words;

import java.util.List;
import java.util.stream.Stream;

/** The guide: what one drinks, uses up or calls out, then how the game calls things, a page a subject. Opened from the title screen and the pause menu. */
final class WordsPanel {

    private static final int WIDTH = 740, HEIGHT = 552, WORD_W = 170, USE_X = 44, TAB_H = 26, GAP = 4, LINE_H = 14;
    private static final Rgb ROW = Rgb.of(36, 42, 58, 120);

    private static final String TITLE = "Guide";
    private static final List<String> USES = List.of("Potions", "Powers");

    /** The page shown, kept from one opening to the next: the potions, the powers, then those of the words. */
    private static int page;

    private WordsPanel() {
    }

    static void draw(App app, Gfx g, Runnable close) {
        int px = (app.screenWidth - WIDTH) / 2, py = (app.screenHeight - HEIGHT) / 2, w = WIDTH - 28;
        Ui.panel(g, px, py, WIDTH, HEIGHT, Ui.PANEL);
        Ui.text(g, TITLE, px + 20, py + 36, TextStyle.H1, Ui.GOLD);
        List<Words.Page> pages = Words.pages();
        tabs(app, g, pages, px + 14, py + 50, w);
        int top = py + 50 + TAB_H + 10;
        switch (page) {
            case 0 -> uses(g, Uses.carried(app.keyH), px + 14, top, w);
            case 1 -> uses(g, Uses.powers(app.keyH), px + 14, top, w);
            default -> entries(g, pages.get(page - USES.size()).entries(), px + 14, top, w);
        }
        Ui.button(g, app.keyH, px + WIDTH - 120, py + 8, 106, 34, "Close", true, close);
    }

    private static void tabs(App app, Gfx g, List<Words.Page> pages, int x, int y, int w) {
        List<String> titles = Stream.concat(USES.stream(), pages.stream().map(Words.Page::title)).toList();
        int n = titles.size(), room = (w - (n - 1) * GAP - titles.stream().mapToInt(t -> g.stringWidth(TextStyle.BODY_BOLD, t)).sum()) / n;
        for (int i = 0; i < n; i++) {
            int to = i, wide = g.stringWidth(TextStyle.BODY_BOLD, titles.get(i)) + room;       // each as wide as its word asks
            Ui.button(g, app.keyH, x, y, wide, TAB_H, titles.get(i), i != page, () -> page = to);
            x += wide + GAP;
        }
    }

    private static void uses(Gfx g, List<Uses.Use> all, int x, int y, int w) {
        for (Uses.Use u : all) {
            List<String> how = Ui.wrap(g, u.how(), TextStyle.SMALL, w - WORD_W - 14), does = Ui.wrap(g, u.does(), TextStyle.SMALL, w - USE_X - 14);
            int h = (how.size() + does.size()) * LINE_H + 11;
            g.setColor(ROW);
            g.fillRoundRect(x, y, w, h, 8, 8);
            u.picture().draw(g, x + 22, y + h / 2, u.color());
            Ui.text(g, u.name(), x + USE_X, y + 16, TextStyle.SMALL_BOLD, u.color());
            lines(g, how, x + WORD_W, y + 16, Ui.MUTED);
            lines(g, does, x + USE_X, y + 16 + how.size() * LINE_H, Ui.TEXT);
            y += h + 6;
        }
    }

    private static void lines(Gfx g, List<String> lines, int x, int y, Rgb color) {
        for (String line : lines) {
            Ui.text(g, line, x, y, TextStyle.SMALL, color);
            y += LINE_H;
        }
    }

    private static void entries(Gfx g, List<Words.Entry> entries, int x, int y, int w) {
        for (Words.Entry e : entries) {
            List<String> lines = Ui.wrap(g, e.meaning(), TextStyle.SMALL, w - WORD_W - 14);
            int h = lines.size() * LINE_H + 9;
            g.setColor(ROW);
            g.fillRoundRect(x, y, w, h, 8, 8);
            Ui.text(g, Ui.fit(g, e.word(), TextStyle.SMALL_BOLD, WORD_W - 14), x + 10, y + 16, TextStyle.SMALL_BOLD, Ui.GOLD);
            lines(g, lines, x + WORD_W, y + 16, Ui.TEXT);
            y += h + 3;
        }
    }
}
