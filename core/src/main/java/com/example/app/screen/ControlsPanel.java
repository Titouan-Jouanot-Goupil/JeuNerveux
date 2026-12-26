package com.example.app.screen;

import com.example.app.core.Gfx;
import com.example.app.core.Keys;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;
import com.example.app.core.Action;
import com.example.app.handler.Keybinds;


/**
 * Key mapping overlay (title screen and pause menu): click a slot, press a key. Escape cancels, Backspace or
 * Delete empties the slot. A key used by another action moves to the new one. Every change is saved at once.
 */
public final class ControlsPanel {

    private Action waitingAction;
    private int waitingSlot;
    private String message = "";
    private boolean open;

    public boolean isOpen() {
        return open;
    }

    public void open() {
        open = true;
        waitingAction = null;
        message = "";
    }

    private void close(App app) {
        open = false;
        waitingAction = null;
        app.keyH.capturing = false;
    }

    /** Draws the panel and handles its clicks and keys. */
    public void draw(App app, Gfx g) {
        if (!open) {
            return;
        }
        if (app.keyH.touch) {
            if (app.keyH.isPressed(Keys.VK_ESCAPE)) {
                close(app);
            }
            TouchHelp.draw(app, g, () -> close(app));
            return;
        }
        // Key capture first: the frame's key belongs to the slot, not to the game
        if (waitingAction != null) {
            int code = app.keyH.firstPressed();
            if (code == Keys.VK_ESCAPE) {
                message = "Cancelled";
                waitingAction = null;
            } else if (code == Keys.VK_BACK_SPACE || code == Keys.VK_DELETE) {
                Keybinds.bind(waitingAction, waitingSlot, 0);
                Keybinds.save();
                message = waitingAction.label + ": key removed";
                waitingAction = null;
            } else if (code > 0) {
                Action from = Keybinds.bind(waitingAction, waitingSlot, code);
                Keybinds.save();
                message = Keybinds.name(code) + " -> " + waitingAction.label
                        + (from != null ? "  (removed from " + from.label + ")" : "");
                waitingAction = null;
            }
            app.keyH.capturing = waitingAction != null;
        } else if (app.keyH.isPressed(Keys.VK_ESCAPE)) {
            close(app);
            return;
        }

        // Every action: the leaderboard key too since the leaderboard opens at a camp hut (debug mode only from 4.20.1, #22)
        Action[] actions = Action.values();
        int rowH = Math.min(28, (app.screenHeight - 20 - 156) / actions.length), slotW = 120, labelW = 250;
        int pw = labelW + Keybinds.SLOTS * (slotW + 8) + 40, ph = 76 + actions.length * rowH + 80;
        int px = (app.screenWidth - pw) / 2, py = Math.max(10, (app.screenHeight - ph) / 2);
        Ui.panel(g, px, py, pw, ph, Ui.PANEL_SEE);
        Ui.textCentered(g, "Controls", app.screenWidth / 2, py + 38, TextStyle.H1, Ui.GOLD);
        Ui.textCentered(g, "Click a key, then press the new one.  Esc: cancel   Backspace: remove",
                app.screenWidth / 2, py + 62, TextStyle.SMALL, Ui.MUTED);

        int y = py + 74;
        for (Action a : actions) {
            TextStyle labelFont = rowH < 26 ? TextStyle.SMALL : TextStyle.BODY;
            Ui.text(g, Ui.fit(g, a.label, labelFont, labelW - 6), px + 24, y + rowH - 9, labelFont, Ui.TEXT);
            for (int s = 0; s < Keybinds.SLOTS; s++) {
                int bx = px + 24 + labelW + s * (slotW + 8);
                boolean waiting = a == waitingAction && s == waitingSlot;
                String label = waiting ? "press a key..." : Keybinds.name(Keybinds.key(a, s));
                if (waiting) {
                    g.setColor(90, 76, 30);
                    g.fillRoundRect(bx, y + 2, slotW, rowH - 6, 10, 10);
                    g.setColor(Ui.GOLD);
                    g.drawRoundRect(bx, y + 2, slotW, rowH - 6, 10, 10);
                    Ui.textCentered(g, label, bx + slotW / 2, y + rowH - 10, TextStyle.SMALL_BOLD, Ui.GOLD);
                } else if (Ui.button(g, app.keyH, bx, y + 2, slotW, rowH - 6, label, true)) {
                    waitingAction = a;
                    waitingSlot = s;
                    message = "";
                    app.keyH.capturing = true;
                }
            }
            y += rowH;
        }
        Ui.textCentered(g, message, app.screenWidth / 2, y + 18, TextStyle.SMALL_BOLD, Ui.GOLD);
        int by = py + ph - 52;
        if (Ui.button(g, app.keyH, px + 24, by, 200, 38, "Default keys", true)) {
            Keybinds.reset();
            Keybinds.save();
            waitingAction = null;
            app.keyH.capturing = false;
            message = "Default keys restored";
        }
        if (Ui.button(g, app.keyH, px + pw - 224, by, 200, 38, "Done", true)) {
            close(app);
        }
    }
}
