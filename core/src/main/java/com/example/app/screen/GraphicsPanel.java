package com.example.app.screen;

import com.example.app.core.Action;
import com.example.app.core.Gfx;
import com.example.app.core.Keys;
import com.example.app.core.Rgb;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;
import com.example.app.game.GraphicsOptions;
import com.example.app.game.GraphicsOptions.Option;
import com.example.app.game.Shown;
import com.example.app.game.World;
import com.example.app.handler.Keybinds;

/** The graphics options over the title screen and the pause menu: what is drawn lighter on a slow computer. Kept at once. */
final class GraphicsPanel {

    private static final int WIDTH = 560, ROW = 54, CHOICE = 104, GAP = 8, EDGE = 24;
    private static final Rgb CHOSEN = Rgb.of(90, 76, 30);

    private boolean open, kept = true;

    boolean isOpen() {
        return open;
    }

    void open() {
        open = true;
        kept = true;
    }

    /** w: the run it is opened over, or the title's world. */
    void draw(App app, Gfx g, World w) {
        if (app.keyH.isPressed(Keys.VK_ESCAPE)) {
            open = false;
            return;
        }
        boolean window = !app.keyH.touch;
        String machine = window ? "computer" : "phone";
        int rows = Option.values().length + (window ? 1 : 0), height = 76 + rows * ROW + 96;
        int x = (app.screenWidth - WIDTH) / 2, y = (app.screenHeight - height) / 2, cx = app.screenWidth / 2;
        Ui.panel(g, x, y, WIDTH, height, Ui.PANEL_SEE);
        Ui.textCentered(g, "Graphics", cx, y + 38, TextStyle.H1, Ui.GOLD);
        Ui.textCentered(g, "For a slow " + machine + ": only the look changes, never the game", cx, y + 62, TextStyle.SMALL, Ui.MUTED);
        int rowY = y + 80;
        for (Option o : Option.values()) {
            label(g, x, rowY, o.label, o.hint);
            choice(app, g, x + WIDTH - EDGE - 2 * CHOICE - GAP, rowY, o, false);
            choice(app, g, x + WIDTH - EDGE - CHOICE, rowY, o, true);
            rowY += ROW;
        }
        if (window) {
            label(g, x, rowY, "Screen", "A window is lighter to draw");
            Ui.button(g, app.keyH, x + WIDTH - EDGE - 2 * CHOICE - GAP, rowY, 2 * CHOICE + GAP, 38,
                    "Full screen [" + Keybinds.first(Action.FULLSCREEN) + "]", true, app::toggleFullscreen);
            rowY += ROW;
        }
        rowY += 10;
        if (!kept) {
            Ui.textCentered(g, "The choices could not be saved: is the disk full?", cx, rowY, TextStyle.SMALL_BOLD, Rgb.of(235, 90, 80));
        } else if (app.getFps() > 0 && Shown.is("show.graphics_speed", w)) {
            Ui.textCentered(g, "Now: " + app.getFps() + " pictures a second", cx, rowY, TextStyle.SMALL_BOLD, Ui.TEXT);
        }
        int bw = (WIDTH - 2 * EDGE - 2 * GAP) / 3, by = y + height - 54;
        Ui.button(g, app.keyH, x + EDGE, by, bw, 38, "Best look", true, () -> kept = GraphicsOptions.chooseAll(false));
        Ui.button(g, app.keyH, x + EDGE + bw + GAP, by, bw, 38, "Slow " + machine, true, () -> kept = GraphicsOptions.chooseAll(true));
        Ui.button(g, app.keyH, x + EDGE + 2 * (bw + GAP), by, bw, 38, "Done", true, () -> open = false);
    }

    private static void label(Gfx g, int x, int y, String label, String hint) {
        Ui.text(g, label, x + EDGE, y + 16, TextStyle.BODY_BOLD, Ui.TEXT);
        Ui.text(g, hint, x + EDGE, y + 34, TextStyle.SMALL, Ui.MUTED);
    }

    /** One of an option's two choices: the one in use in gold, the other a button. */
    private void choice(App app, Gfx g, int x, int y, Option o, boolean lighter) {
        String label = lighter ? o.light : o.full;
        if (GraphicsOptions.light(o) != lighter) {
            Ui.button(g, app.keyH, x, y, CHOICE, 38, label, true, () -> kept = GraphicsOptions.choose(o, lighter));
            return;
        }
        g.setColor(CHOSEN);
        g.fillRoundRect(x, y, CHOICE, 38, 10, 10);
        g.setStroke(2f);
        g.setColor(Ui.GOLD);
        g.drawRoundRect(x, y, CHOICE, 38, 10, 10);
        Ui.textCentered(g, label, x + CHOICE / 2, y + 24, TextStyle.BODY_BOLD, Ui.GOLD);
    }
}
