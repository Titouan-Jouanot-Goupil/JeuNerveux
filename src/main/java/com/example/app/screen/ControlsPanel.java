package com.example.app.screen;

import com.example.app.GameCanvas;
import com.example.app.handler.Keybinds;
import com.example.app.handler.Keybinds.Action;
import com.example.app.ui.Gui;

import java.awt.*;
import java.awt.event.KeyEvent;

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

    private void close(GameCanvas gc) {
        Keybinds.save();
        open = false;
        waitingAction = null;
        gc.keyH.capturing = false;
    }

    /** Draws the panel and handles its clicks and keys. */
    public void draw(GameCanvas gc, Graphics2D g2) {
        if (!open) {
            return;
        }
        // Key capture first: the frame's key belongs to the slot, not to the game
        if (waitingAction != null) {
            int code = gc.keyH.firstPressed();
            if (code == KeyEvent.VK_ESCAPE) {
                message = "Cancelled";
                waitingAction = null;
            } else if (code == KeyEvent.VK_BACK_SPACE || code == KeyEvent.VK_DELETE) {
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
        } else if (gc.keyH.isPressed(KeyEvent.VK_ESCAPE)) {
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
        Gui.dim(g2, gc.screenWidth, gc.screenHeight, 120);
        Gui.panel(g2, px, py, pw, ph);
        Gui.textCentered(g2, "Controls", gc.screenWidth / 2, py + 38, Gui.H1, Gui.GOLD);
        Gui.textCentered(g2, "Click a key, then press the new one.  Esc: cancel   Backspace: remove",
                gc.screenWidth / 2, py + 62, Gui.SMALL, Gui.MUTED);

        int y = py + 74;
        for (Action a : actions) {
            Gui.text(g2, a.label, px + 24, y + rowH - 9, rowH < 26 ? Gui.SMALL : Gui.BODY, Gui.TEXT);
            for (int s = 0; s < Keybinds.SLOTS; s++) {
                int bx = px + 24 + labelW + s * (slotW + 8);
                boolean waiting = a == waitingAction && s == waitingSlot;
                String label = waiting ? "press a key..." : Keybinds.name(Keybinds.key(a, s));
                if (waiting) {
                    g2.setColor(new Color(90, 76, 30));
                    g2.fillRoundRect(bx, y + 2, slotW, rowH - 6, 10, 10);
                    g2.setColor(Gui.GOLD);
                    g2.drawRoundRect(bx, y + 2, slotW, rowH - 6, 10, 10);
                    Gui.textCentered(g2, label, bx + slotW / 2, y + rowH - 10, Gui.SMALL_BOLD, Gui.GOLD);
                } else if (Gui.button(gc, g2, bx, y + 2, slotW, rowH - 6, label, true)) {
                    waitingAction = a;
                    waitingSlot = s;
                    message = "";
                    gc.keyH.capturing = true;
                }
            }
            y += rowH;
        }
        Gui.textCentered(g2, message, gc.screenWidth / 2, y + 18, Gui.SMALL_BOLD, Gui.GOLD);
        int by = py + ph - 52;
        if (Gui.button(gc, g2, px + 24, by, 200, 38, "Default keys", true)) {
            Keybinds.reset();
            waitingAction = null;
            gc.keyH.capturing = false;
            message = "Default keys restored";
        }
        if (Gui.button(gc, g2, px + pw - 224, by, 200, 38, "Done", true)) {
            close(gc);
        }
    }
}
