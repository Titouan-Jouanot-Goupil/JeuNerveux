package com.example.app.screen;

import com.example.app.core.Action;
import com.example.app.core.Gfx;
import com.example.app.core.Keys;
import com.example.app.core.Rgb;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;
import com.example.app.game.Abilities;
import com.example.app.game.Hud;
import com.example.app.game.Item;
import com.example.app.game.Power;
import com.example.app.game.PowerIcon;
import com.example.app.game.SaveData;
import com.example.app.game.World;
import com.example.app.handler.Keybinds;
import com.example.app.handler.Lens;
import com.example.app.handler.TouchPad;
import com.example.app.handler.TouchPad.Button;
import com.example.app.handler.TouchPointer;

import java.util.ArrayList;
import java.util.List;

/**
 * The controls of a touch screen, beside the game's picture: on the left the stick, and over it what can be done here (talk, trade...);
 * on the right the dash, the abilities, the power and the items, or the list of the menus. Out of a run there are none: menus answer to
 * a finger as to a mouse.
 */
public final class TouchControls {

    /** The button that opens the list of the menus: no key does. */
    private static final int LIST = 1000;
    private static final int DASH = 46, ROUND = 38, SMALL = 33, ROW = 23, STEP = 54, EDGE = 10;
    private static final Rgb FACE = Rgb.of(25, 30, 42, 200), HELD = Rgb.of(78, 92, 120, 230), IDLE = Rgb.of(80, 80, 90),
            WAITING = Rgb.of(0, 0, 0, 150), STICK = Rgb.of(170, 210, 255, 90), KNOB = Rgb.of(170, 210, 255, 190);
    private static final Action[] ABILITIES = {Action.RALLY, Action.WAR_CRY, Action.SPIRIT_BOLT},
            ITEMS = {Action.ITEM_1, Action.ITEM_2, Action.ITEM_3};
    /** The stick is found under this height, and stands in the lower half when nobody holds it. */
    private static final int STICK_TOP = 290;

    private final App app;
    private final TouchPad pad;
    private final TouchPointer pointer;
    private final Lens lens;
    /** The screen the lens was last used on: another one opens whole. */
    private Screen seen;
    /** The first and the last pixel fingers may use, in those of the picture: beyond its edges. */
    private int left, right;
    private boolean list;
    private List<Button> buttons = List.of();

    public TouchControls(App app, Lens lens) {
        this.app = app;
        this.lens = lens;
        pad = new TouchPad(app.keyH);
        pointer = new TouchPointer(app.mouseH, lens);
    }

    public void room(int left, int right) {
        this.left = left;
        this.right = right;
    }

    /** The run played now, null out of a run. */
    private PlayScreen run() {
        return app.getScreen() instanceof PlayScreen p && p.world.player != null && !p.world.ending ? p : null;
    }

    // ------------------------------------------------------------------ THE BUTTONS

    /** The buttons for the picture that comes. */
    public void refresh() {
        PlayScreen run = run();
        List<Button> now = new ArrayList<>();
        if (run == null || run.menuOpen()) {
            list = false;
        }
        if (app.getScreen() != seen || run != null && !run.menuOpen()) {
            lens.reset();
            seen = app.getScreen();
        }
        if (run != null && run.menuOpen()) {
            now.add(wide(Keys.VK_ESCAPE, -1));
        } else if (run != null) {
            List<Action> here = run.doableHere();
            for (int i = 0; i < here.size(); i++) {
                now.add(wide(key(here.get(i)), -1 - i));
            }
        }
        boolean moves = run != null && !run.world.paused;
        if (moves && !run.menuOpen()) {
            now.add(new Button(LIST, right - 52, 42, ROUND, 28));
            now.add(new Button(key(Action.MAP), right - 140, 42, ROUND, 28));
        }
        if (moves) {
            if (list) {
                addList(run, now);
            } else {
                addFight(run.world, now);
            }
        }
        buttons = now;
        pad.show(moves ? new TouchPad.Zone(left, STICK_TOP, Math.max(2 * TouchPad.REACH, -left), app.screenHeight - STICK_TOP) : null, now);
    }

    private static int key(Action a) {
        return Keybinds.firstKey(a);
    }

    /** A wide button in the middle of a side: on the right from 0 down, on the left from -1 down. */
    private Button wide(int key, int row) {
        boolean onLeft = row < 0;
        int from = onLeft ? left : app.screenWidth, to = onLeft ? 0 : right;
        return new Button(key, (from + to) / 2, onLeft ? 34 + (-1 - row) * STEP : 104 + row * STEP, (to - from) / 2 - EDGE, ROW);
    }

    private void addList(PlayScreen run, List<Button> to) {
        List<Action> menus = run.menus();
        for (int i = 0; i < menus.size(); i++) {
            to.add(wide(key(menus.get(i)), i));
        }
    }

    /** From the bottom up, the outer ones under the thumb: the dash and the abilities, then the power and the items. */
    private void addFight(World w, List<Button> to) {
        int out = right - 52, in = right - 140, low = app.screenHeight - 58;
        to.add(new Button(key(Action.DASH), out, low, DASH, DASH));
        to.add(new Button(key(ABILITIES[0]), in, low + 4, ROUND, ROUND));
        to.add(new Button(key(ABILITIES[1]), in, low - 82, ROUND, ROUND));
        to.add(new Button(key(ABILITIES[2]), out, low - 96, ROUND, ROUND));
        if (w.bonus.build().power() != null) {
            to.add(new Button(key(Action.POWER), out, low - 182, ROUND, ROUND));
        }
        if (w.mode.hasEconomy()) {
            to.add(new Button(key(ITEMS[0]), in, low - 164, SMALL, SMALL));
            to.add(new Button(key(ITEMS[1]), in, low - 238, SMALL, SMALL));
            to.add(new Button(key(ITEMS[2]), in, low - 312, SMALL, SMALL));
        }
    }

    // ------------------------------------------------------------------ THE FINGERS

    /** A finger lands on the stick, on a button, else on the picture. */
    public void down(int finger, int x, int y) {
        Button b = pad.down(finger, x, y);
        if (b != null) {
            list = b.key() == LIST && !list;       // a choice made closes the list
        }
        if (!pad.has(finger)) {
            PlayScreen run = run();
            pointer.down(finger, x, y, run != null && !run.menuOpen() && run.mapOpen());
        }
    }

    public void move(int finger, int x, int y) {
        pad.move(finger, x, y);
        pointer.move(finger, x, y);
    }

    public void up(int finger) {
        pad.up(finger);
        pointer.up(finger);
    }

    /** The game is left with fingers on the screen. */
    public void letGo() {
        pad.letGo();
        pointer.letGo();
    }

    // ------------------------------------------------------------------ THE PICTURE

    public void draw(Gfx g) {
        PlayScreen run = run();
        if (run == null) {
            return;
        }
        int[] stick = pad.stick();
        if (stick != null) {
            circle(g, stick[0], stick[1], TouchPad.REACH, WAITING, STICK);
            circle(g, stick[0] + stick[2], stick[1] + stick[3], 30, STICK, KNOB);
        }
        for (Button b : buttons) {
            drawButton(g, run.world, b);
        }
    }

    private static void circle(Gfx g, int x, int y, int r, Rgb fill, Rgb edge) {
        g.setColor(fill);
        g.fillOval(x - r, y - r, 2 * r, 2 * r);
        g.setStroke(3f);
        g.setColor(edge);
        g.drawOval(x - r, y - r, 2 * r, 2 * r);
    }

    private void drawButton(Gfx g, World w, Button b) {
        Rgb face = pad.isHeld(b.key()) ? HELD : FACE;
        for (int i = 0; i < ABILITIES.length; i++) {
            if (b.key() == key(ABILITIES[i])) {
                ability(g, w, b, face, i);
                return;
            }
            if (b.key() == key(ITEMS[i])) {
                item(g, w, b, face, i);
                return;
            }
        }
        if (b.key() == key(Action.DASH)) {
            boolean ready = w.dashCooldown <= 0;
            circle(g, b.x(), b.y(), DASH, face, ready ? Ui.DASH : IDLE);
            waiting(g, b, w.dashCooldown / w.dashCooldownMax);
            Ui.textCentered(g, "Dash", b.x(), b.y() + 7, TextStyle.H2, ready ? Ui.WHITE : Ui.MUTED);
        } else if (b.key() == key(Action.POWER)) {
            // Lent for a trial, it may have been taken back since the fingers were read
            if (w.bonus.build().power() != null) {
                power(g, w, b, face);
            }
        } else {
            named(g, b, face, b.key() == LIST ? list : b.key() == key(Action.MAP) && run().mapOpen());
        }
    }

    /** The part of its face that is still dark while it recharges, from the top. */
    private static void waiting(Gfx g, Button b, double part) {
        if (part > 0) {
            int r = b.halfWidth() - 2;
            g.setColor(WAITING);
            g.fillPie(b.x() - r, b.y() - r, 2 * r, 2 * r, 90, 360 * Math.min(1, part));
        }
    }

    private static void ability(Gfx g, World w, Button b, Rgb face, int i) {
        Abilities a = w.abilities;
        boolean mine = a.unlocked[i], ready = mine && a.cooldown[i] <= 0;
        circle(g, b.x(), b.y(), b.halfWidth(), face, ready ? Ui.ABILITIES[i] : IDLE);
        Hud.abilityIcon(g, i, b.x(), b.y(), mine ? Ui.ABILITIES[i] : IDLE);
        if (!mine) {
            Ui.textCentered(g, "Camp", b.x(), b.y() + 26, TextStyle.SMALL, Ui.MUTED);
        } else if (!ready) {
            waiting(g, b, a.cooldown[i] / Abilities.COOLDOWN[i]);
            Ui.textCentered(g, String.valueOf((int) Math.ceil(a.cooldown[i])), b.x(), b.y() + 7, TextStyle.H2, Ui.WHITE);
        }
    }

    private static void item(Gfx g, World w, Button b, Rgb face, int i) {
        int carried = SaveData.get().count(Item.ofSlot(i));
        circle(g, b.x(), b.y(), b.halfWidth(), face, carried > 0 ? Hud.ITEM_COLORS[i] : IDLE);
        Hud.itemIcon(g, i, b.x(), b.y() - 3, carried > 0 ? Hud.ITEM_COLORS[i] : IDLE);
        Ui.textCentered(g, String.valueOf(carried), b.x(), b.y() + 26, TextStyle.SMALL_BOLD, carried > 0 ? Ui.WHITE : Ui.MUTED);
        String running = Hud.running(w, i);
        if (running != null) {
            Ui.textCentered(g, running, b.x() - SMALL - 12, b.y() + 5, TextStyle.SMALL_BOLD, Hud.ITEM_COLORS[i]);
        }
    }

    private static void power(Gfx g, World w, Button b, Rgb face) {
        Power p = w.bonus.build().power();
        double works = w.bonus.power.left(), wait = works > 0 ? 0 : w.bonus.power.recharge();
        circle(g, b.x(), b.y(), b.halfWidth(), works > 0 ? p.color.darker() : face, wait > 0 ? IDLE : p.color);
        PowerIcon.draw(g, p, b.x(), b.y(), works > 0 ? Ui.WHITE : p.color);
        waiting(g, b, wait / Math.max(1e-9, p.recharge() - p.seconds()));
        if (works > 0 || wait > 0) {
            Ui.textCentered(g, String.valueOf((int) Math.ceil(works > 0 ? works : wait)), b.x(), b.y() + 7, TextStyle.H2, Ui.WHITE);
        }
    }

    /** open: what it opens is open, and it closes it again. */
    private void named(Gfx g, Button b, Rgb face, boolean open) {
        int w = 2 * b.halfWidth(), h = 2 * b.halfHeight(), x = b.x() - b.halfWidth(), y = b.y() - b.halfHeight();
        g.setColor(face);
        g.fillRoundRect(x, y, w, h, 14, 14);
        g.setStroke(2f);
        g.setColor(open ? Ui.WHITE : Ui.PANEL_BORDER);
        g.drawRoundRect(x, y, w, h, 14, 14);
        String name = b.key() == LIST ? "Menu" : b.key() == Keys.VK_ESCAPE ? "Back" : name(b.key());
        TextStyle font = Ui.fitting(g, name, w - 8, TextStyle.H2, TextStyle.BODY_BOLD);
        Ui.textCentered(g, Ui.fit(g, name, font, w - 8), b.x(), b.y() + g.ascent(font) / 2, font, Ui.TEXT);
    }

    private String name(int key) {
        for (Action a : Action.values()) {
            if (key(a) == key) {
                return app.keyH.name(a);
            }
        }
        return "";
    }
}
