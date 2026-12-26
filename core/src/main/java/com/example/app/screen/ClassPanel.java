package com.example.app.screen;

import com.example.app.core.Action;
import com.example.app.core.Art;
import com.example.app.core.Gfx;
import com.example.app.core.Rgb;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;
import com.example.app.game.AnimalType;
import com.example.app.game.Build;
import com.example.app.game.Camp;
import com.example.app.game.ClassBonus;
import com.example.app.game.SaveData;
import com.example.app.game.ShamanClass;
import com.example.app.game.Shown;
import com.example.app.game.World;
import com.example.app.handler.Keybinds;

import java.util.List;

/**
 * The classes side by side: what each gives, how much of it the army brings now, and the one the shaman is; on another page, the powers of
 * its class. Read anywhere, chosen and changed at a camp hut. The game is paused while it is open.
 */
public final class ClassPanel {

    private static final int GAP = 12, MARGIN = 12, CARD_H = 416, LINE = 17, ICON = 30;
    /** The page shown, kept from one opening to the next. */
    private static boolean powers;
    private static final Rgb CARD = Rgb.of(48, 56, 74, 150), MINE = Rgb.of(70, 62, 30, 170);

    private final App app;
    private final Gfx g;
    private final World w;
    private final SaveData save = SaveData.get();
    private final Build build = save.build;

    private ClassPanel(App app, Gfx g, World w) {
        this.app = app;
        this.g = g;
        this.w = w;
    }

    /** Its key was pressed: on the powers when a boss taught one that waits for a choice. */
    public static void open() {
        powers = SaveData.get().build.hasToChoose();
    }

    public static void draw(App app, Gfx g, World w, Runnable close) {
        new ClassPanel(app, g, w).draw(close);
    }

    private void draw(Runnable close) {
        int pw = Math.min(740, app.screenWidth - 24), ph = 70 + CARD_H + 48;
        int px = (app.screenWidth - pw) / 2, py = Math.max(6, (app.screenHeight - ph) / 2);
        Ui.panel(g, px, py, pw, ph, Ui.PANEL_SEE);
        Ui.text(g, title(), px + 20, py + 38, TextStyle.H1, Ui.GOLD);
        if (Shown.is("show.class_essence", w)) {
            Ui.textRight(g, "Essence  " + w.essenceAtHut(save), px + pw - 20, py + 38, TextStyle.H2, Ui.ESSENCE);
        }
        if (Shown.is("show.class_hint", w)) {
            Ui.textFit(g, hint(), px + 22, py + 60, pw - 44, TextStyle.SMALL, Ui.MUTED);
        }
        if (onPowers()) {
            new PowersPage(app, g, w).draw(px + MARGIN, py + 70, pw - 2 * MARGIN);
        } else {
            classes(px, py + 70, pw);
        }
        if (Shown.is("show.class_powers", w)) {
            Ui.button(g, app.keyH, px + MARGIN, py + ph - 41, 200, 34, powers ? "The classes" : "Your powers", true, () -> powers = !powers);
        }
        Ui.button(g, app.keyH, px + pw - 216, py + ph - 41, 200, 34, app.keyH.touch ? "Close" : "Close  [" + Keybinds.first(Action.CLASS) + " / Esc]", true, close);
    }

    private void classes(int px, int y, int pw) {
        ShamanClass[] all = ShamanClass.values();
        int cw = (pw - 2 * MARGIN - (all.length - 1) * GAP) / all.length;
        for (int i = 0; i < all.length; i++) {
            card(all[i], px + MARGIN + i * (cw + GAP), y, cw);
        }
    }

    private boolean onPowers() {
        return powers && Shown.is("show.class_powers", w);
    }

    private String title() {
        return build.shamanClass() == null ? "Choose your class" : onPowers() ? build.shamanClass().displayName + "'s powers" : "Your class";
    }

    private String hint() {
        String where = w.mode.canChangeHeroes() ? "" : "at a camp hut only: ";
        if (onPowers()) {
            return capital(where + "one of them at a time.");
        }
        return capital(where + (build.shamanClass() == null ? "the first choice is free. It stays with you after a death."
                : "another class costs " + build.price() + " essence. Yours stays with you after a death."));
    }

    private void card(ShamanClass c, int x, int y, int cw) {
        boolean mine = c == build.shamanClass();
        int with = mine ? w.bonus.family() : 0, tx = x + 12, room = cw - 24;
        g.setColor(mine ? MINE : CARD);
        g.fillRoundRect(x, y, cw, CARD_H, 10, 10);
        g.setStroke(2f);
        g.setColor(mine ? c.color : c.color.darker());
        g.drawRoundRect(x, y, cw, CARD_H, 10, 10);

        Ui.text(g, c.displayName, tx, y + 28, TextStyle.H2, c.color);
        if (mine && Shown.is("show.class_family", w)) {
            Ui.textRight(g, c.count(with) + " with you", x + cw - 12, y + 26, TextStyle.SMALL_BOLD, Ui.TEXT);
        }
        int line = lines(c.motto, tx, y + 50, room, Ui.MUTED);
        line = gift("At once", c.atOnce + " " + capital(c.family) + " join you more often.", mine, c, tx, line + 8, room);
        line = gift("Each of your " + c.family + ", up to " + ClassBonus.MOST, c.each, mine && with > 0, c, tx, line, room);
        line = gift(c.count(ClassBonus.FIRST_WAY), c.first, mine && with >= ClassBonus.FIRST_WAY, c, tx, line, room);
        if (c.second != null) {
            line = gift(c.count(ClassBonus.SECOND_WAY), c.second, mine && with >= ClassBonus.SECOND_WAY, c, tx, line, room);
        }
        if (c == ShamanClass.HUNTER && Shown.is("show.class_training", w)) {
            training(mine, tx, line, room);
        }
        if (Shown.is("show.class_species", w)) {
            species(c, tx, y + CARD_H - 82, room);
        }
        String label = mine ? "You are a " + c.displayName : "Become a " + c.displayName + (build.price() > 0 ? ": " + build.price() + " essence" : "");
        Ui.button(g, app.keyH, tx, y + CARD_H - 42, room, 32, label, Camp.canBecome(w, save, c), () -> Camp.become(w, save, c));
    }

    private static String capital(String text) {
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }

    /** Something the class gives and when, in its colour while the shaman has it; where the next one starts. */
    private int gift(String when, String what, boolean has, ShamanClass c, int x, int y, int room) {
        Ui.text(g, Ui.fit(g, when, TextStyle.SMALL_BOLD, room), x, y, TextStyle.SMALL_BOLD, has ? c.color : Ui.GOLD);
        return lines(what, x, y + LINE, room, has ? Ui.WHITE : Ui.TEXT) + 6;
    }

    private int lines(String text, int x, int y, int room, Rgb color) {
        for (String line : Ui.wrap(g, text, TextStyle.SMALL, room)) {
            Ui.text(g, line, x, y, TextStyle.SMALL, color);
            y += LINE;
        }
        return y;
    }

    /** How far the shooters are trained: the whole bar is the shaman's level. */
    private void training(boolean mine, int x, int y, int room) {
        double trained = mine ? build.training(w.level) / w.level : 0;
        Ui.text(g, "Training", x, y, TextStyle.SMALL_BOLD, trained > 0 ? ShamanClass.HUNTER.color : Ui.GOLD);
        if (mine) {
            Ui.bar(g, x + 70, y - 10, room - 70, 11, trained, ShamanClass.HUNTER.color, Ui.XP_BACK);
        }
        lines("It grows as you beat wild shooters.", x, y + LINE, room, Ui.TEXT);
    }

    /** Pictures of the species of its family met so far, the last ones when they are many. */
    private void species(ShamanClass c, int x, int y, int room) {
        List<AnimalType> met = AnimalType.BY_ZONE.stream().filter(t -> c.leads(t) && w.isDiscovered(t)).toList();
        int fit = room / ICON;
        for (AnimalType t : met.subList(Math.max(0, met.size() - fit), met.size())) {
            g.drawImage(g.art().animal(t, false, Art.V_NORMAL, ICON - 2, 0), x, y);
            x += ICON;
        }
    }
}
