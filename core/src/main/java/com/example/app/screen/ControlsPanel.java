package com.example.app.screen;

import com.example.app.core.Gfx;
import com.example.app.core.Keys;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;
import com.example.app.core.Action;
import com.example.app.handler.Keybinds;


/**
 * Key mapping overlay (title screen and pause menu): click a slot, press a key. Escape cancels, Backspace or
 * Delete empties the slot. A key used by another action moves to the new one. Saved when closed.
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

    private void close(App gc) {
        Keybinds.save();
        open = false;
        waitingAction = null;
        gc.keyH.capturing = false;
    }

    /** Draws the panel and handles its clicks and keys. */
    public void draw(App gc, Gfx g) {
        if (!open) {
            return;
        }
        // Key capture first: the frame's key belongs to the slot, not to the game
        if (waitingAction != null) {
            int code = gc.keyH.firstPressed();
            if (code == Keys.VK_ESCAPE) {
                message = "Cancelled";
                waitingAction = null;
            } else if (code == Keys.VK_BACK_SPACE || code == Keys.VK_DELETE) {
                Keybinds.bind(waitingAction, waitingSlot, 0);
                message = waitingAction.label + ": key removed";
                waitingAction = null;
            } else if (code > 0) {
                Action from = Keybinds.bind(waitingAction, waitingSlot, code);
                message = Keybinds.name(code) + " -> " + waitingAction.label
                        + (from != null ? "  (removed from " + from.label + ")" : "");
                waitingAction = null;
            }
            gc.keyH.capturing = waitingAction != null;
        } else if (gc.keyH.isPressed(Keys.VK_ESCAPE)) {
            close(gc);
            return;
        }

        // The leaderboard key is listed in debug mode only, like the leaderboard (4.20.1, #22)
        Action[] actions = java.util.Arrays.stream(Action.values())
                .filter(a -> a != Action.LEADERBOARD || com.example.app.debug.DevMode.available())
                .toArray(Action[]::new);
        int rowH = Math.min(28, (gc.screenHeight - 20 - 156) / actions.length), slotW = 120, labelW = 250;
        int pw = labelW + Keybinds.SLOTS * (slotW + 8) + 40, ph = 76 + actions.length * rowH + 80;
        int px = (gc.screenWidth - pw) / 2, py = Math.max(10, (gc.screenHeight - ph) / 2);
        Ui.panel(g, px, py, pw, ph, Ui.PANEL_SEE);
        Ui.textCentered(g, "Controls", gc.screenWidth / 2, py + 38, TextStyle.H1, Ui.GOLD);
        Ui.textCentered(g, "Click a key, then press the new one.  Esc: cancel   Backspace: remove",
                gc.screenWidth / 2, py + 62, TextStyle.SMALL, Ui.MUTED);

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
                } else if (Ui.button(g, gc.keyH, bx, y + 2, slotW, rowH - 6, label, true)) {
                    waitingAction = a;
                    waitingSlot = s;
                    message = "";
                    gc.keyH.capturing = true;
                }
            }
            y += rowH;
        }
        Ui.textCentered(g, message, gc.screenWidth / 2, y + 18, TextStyle.SMALL_BOLD, Ui.GOLD);
        int by = py + ph - 52;
        if (Ui.button(g, gc.keyH, px + 24, by, 200, 38, "Default keys", true)) {
            Keybinds.reset();
            waitingAction = null;
            gc.keyH.capturing = false;
            message = "Default keys restored";
        }
        if (Ui.button(g, gc.keyH, px + pw - 224, by, 200, 38, "Done", true)) {
            close(gc);
        }
    }
}
