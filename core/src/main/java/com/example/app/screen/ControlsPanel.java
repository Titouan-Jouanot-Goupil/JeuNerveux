package com.example.app.screen;

import com.example.app.core.Gfx;
import com.example.app.core.Keys;
import com.example.app.core.Rgb;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;
import com.example.app.core.Action;
import com.example.app.handler.Keybinds;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Key mapping overlay (title screen and pause menu): click a slot, press a key. Escape cancels, Backspace or
 * Delete empties the slot. A key that several actions have is red in each of them. Every change is saved at once.
 */
public final class ControlsPanel {

    /** All the keys on one page would be too low to be read. */
    private static final int PAGES = 2;

    private int page;
    private Action waitingAction;
    private int waitingSlot;
    private String message = "";
    private boolean open;

    public boolean isOpen() {
        return open;
    }

    public void open() {
        open = true;
        page = 0;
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
            capture(app);
        } else if (app.keyH.isPressed(Keys.VK_ESCAPE)) {
            close(app);
            return;
        }

        Action[] all = Action.values();
        int rows = (all.length + PAGES - 1) / PAGES;
        List<Action> actions = Arrays.asList(all).subList(page * rows, Math.min(all.length, (page + 1) * rows));
        int rowH = Math.min(28, (app.screenHeight - 20 - 156) / rows), slotW = 120, labelW = 250;
        int pw = labelW + Keybinds.SLOTS * (slotW + 8) + 40, ph = 76 + rows * rowH + 80;
        int px = (app.screenWidth - pw) / 2, py = Math.max(10, (app.screenHeight - ph) / 2);
        Ui.panel(g, px, py, pw, ph, Ui.PANEL_SEE);
        Ui.textCentered(g, "Controls", app.screenWidth / 2, py + 38, TextStyle.H1, Ui.GOLD);
        Ui.textCentered(g, "Click a key, then press the new one.   Esc: cancel   Backspace: remove",
                app.screenWidth / 2, py + 62, TextStyle.SMALL, Ui.MUTED);

        int y = py + 74;
        for (Action a : actions) {
            TextStyle labelFont = rowH < 26 ? TextStyle.SMALL : TextStyle.BODY;
            Ui.text(g, Ui.fit(g, a.label, labelFont, labelW - 6), px + 24, y + rowH / 2 + 4, labelFont, Ui.TEXT);
            for (int s = 0; s < Keybinds.SLOTS; s++) {
                drawSlot(app, g, a, s, new int[]{px + 24 + labelW + s * (slotW + 8), y + 2, slotW, rowH - 6});
            }
            y += rowH;
        }
        y = py + 74 + rows * rowH;
        boolean red = message.isEmpty() && Arrays.stream(all).anyMatch(ControlsPanel::shares);
        String said = red ? "Red: several controls have this key" : message;
        Ui.textCentered(g, Ui.fit(g, said, TextStyle.SMALL_BOLD, pw - 48), app.screenWidth / 2, y + 18, TextStyle.SMALL_BOLD, Ui.GOLD);
        int by = py + ph - 52;
        if (Ui.button(g, app.keyH, px + 24, by, 200, 38, "Default keys", true)) {
            Keybinds.reset();
            Keybinds.save();
            waitingAction = null;
            app.keyH.capturing = false;
            message = "Default keys restored";
        }
        if (Ui.button(g, app.keyH, px + pw / 2 - 95, by, 190, 38, "More keys (" + (page + 1) + "/" + PAGES + ")", waitingAction == null)) {
            page = (page + 1) % PAGES;
            message = "";
        }
        if (Ui.button(g, app.keyH, px + pw - 224, by, 200, 38, "Done", true)) {
            close(app);
        }
    }

    private static boolean shares(Action a) {
        return IntStream.range(0, Keybinds.SLOTS).anyMatch(s -> !Keybinds.sharing(a, Keybinds.key(a, s)).isEmpty());
    }

    /** The key pressed goes into the slot that waits for it. */
    private void capture(App app) {
        int code = app.keyH.firstPressed();
        if (code <= 0) {
            return;
        }
        if (code == Keys.VK_ESCAPE) {
            message = "Cancelled";
        } else if (code == Keys.VK_BACK_SPACE || code == Keys.VK_DELETE) {
            Keybinds.bind(waitingAction, waitingSlot, 0);
            Keybinds.save();
            message = waitingAction.label + ": key removed";
        } else {
            Keybinds.bind(waitingAction, waitingSlot, code);
            Keybinds.save();
            List<Action> others = Keybinds.sharing(waitingAction, code);
            message = Keybinds.name(code) + " -> " + waitingAction.label
                    + (others.isEmpty() ? "" : "  (also: " + others.stream().map(o -> o.label).collect(Collectors.joining(", ")) + ")");
        }
        waitingAction = null;
        app.keyH.capturing = false;
    }

    /** One key of an action, in that place (x, y, width, height); red when another action has it too. */
    private void drawSlot(App app, Gfx g, Action a, int slot, int[] at) {
        if (a == waitingAction && slot == waitingSlot) {
            g.setColor(90, 76, 30);
            g.fillRoundRect(at[0], at[1], at[2], at[3], 10, 10);
            g.setColor(Ui.GOLD);
            g.drawRoundRect(at[0], at[1], at[2], at[3], 10, 10);
            Ui.textCentered(g, "press a key...", at[0] + at[2] / 2, at[1] + at[3] - 6, TextStyle.SMALL_BOLD, Ui.GOLD);
            return;
        }
        int code = Keybinds.key(a, slot);
        Rgb fill = Keybinds.sharing(a, code).isEmpty() ? Ui.BUTTON : Ui.KEY_SHARED;
        if (Ui.filledButton(g, app.keyH, at[0], at[1], at[2], at[3], Keybinds.name(code), fill)) {
            waitingAction = a;
            waitingSlot = slot;
            message = "";
            app.keyH.capturing = true;
        }
    }
}
