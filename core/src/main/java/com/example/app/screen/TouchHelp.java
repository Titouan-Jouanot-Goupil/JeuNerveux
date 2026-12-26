package com.example.app.screen;

import com.example.app.core.Gfx;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;

/** What the fingers do, in place of the table of keys on a touch screen, and the music, which has no key there. */
final class TouchHelp {

    private static final int WIDTH = 640, HEIGHT = 430, ROW = 42, EDGE = 24;
    private static final String[][] LINES = {
            {"Walk", "Put a finger on the left side and slide it."},
            {"Fight", "On the right side: the dash, the abilities, your power, your items."},
            {"Talk, trade, camp", "Their buttons come on the left when you are near."},
            {"Everything else", "Behind Menu, at the top right."},
            {"Small letters", "Two fingers enlarge any menu, one finger then slides it."},
            {"World map", "One finger moves it, two fingers zoom."},
            {"Leave", "At any time: an adventure is saved as it is."}};

    private TouchHelp() {
    }

    static void draw(App app, Gfx g, Runnable close) {
        int x = (app.screenWidth - WIDTH) / 2, y = (app.screenHeight - HEIGHT) / 2, line = y + 80;
        Ui.panel(g, x, y, WIDTH, HEIGHT);
        Ui.textCentered(g, "Controls", app.screenWidth / 2, y + 44, TextStyle.H1, Ui.GOLD);
        for (String[] l : LINES) {
            Ui.text(g, l[0], x + EDGE, line, TextStyle.BODY_BOLD, Ui.GOLD);
            Ui.text(g, l[1], x + EDGE, line + 18, TextStyle.BODY, Ui.TEXT);
            line += ROW;
        }
        int half = (WIDTH - 2 * EDGE - 12) / 2, by = y + HEIGHT - 60;
        Ui.button(g, app.keyH, x + EDGE, by, half, 44, app.isMusicOn() ? "Music: on" : "Music: off", true, app::switchMusic);
        Ui.button(g, app.keyH, x + EDGE + half + 12, by, half, 44, "Done", true, close);
    }
}
