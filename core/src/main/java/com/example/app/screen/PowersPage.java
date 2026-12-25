package com.example.app.screen;

import com.example.app.core.Action;
import com.example.app.core.Gfx;
import com.example.app.core.Rgb;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;
import com.example.app.game.AnimalType;
import com.example.app.game.Build;
import com.example.app.game.Power;
import com.example.app.game.PowerIcon;
import com.example.app.game.SaveData;
import com.example.app.game.ShamanClass;
import com.example.app.game.World;
import com.example.app.handler.Keybinds;

import java.util.List;
import java.util.stream.Collectors;

/** The powers of the shaman's class, side by side: what each does, those the bosses taught, and the one it has with it. */
final class PowersPage {

    private static final int GAP = 12, CARD_H = 250, LINE = 17;
    private static final Rgb CARD = Rgb.of(48, 56, 74, 150), MINE = Rgb.of(70, 62, 30, 170), SHUT = Rgb.of(110, 112, 122);

    private final App app;
    private final Gfx g;
    private final World w;
    private final Build build = SaveData.get().build;

    PowersPage(App app, Gfx g, World w) {
        this.app = app;
        this.g = g;
        this.w = w;
    }

    void draw(int x, int y, int width) {
        ShamanClass c = build.shamanClass();
        if (c == null) {
            Ui.textFit(g, "Choose a class first: each has its own powers.", x + 8, y + 24, width - 16, TextStyle.BODY, Ui.TEXT);
            return;
        }
        List<Power> powers = Power.of(c);
        int cw = (width - (powers.size() - 1) * GAP) / powers.size();
        for (int i = 0; i < powers.size(); i++) {
            card(powers.get(i), x + i * (cw + GAP), y, cw);
        }
        int below = y + CARD_H + 26;
        for (String line : Ui.wrap(g, hint(), TextStyle.SMALL, width - 16)) {
            Ui.text(g, line, x + 8, below, TextStyle.SMALL, Ui.TEXT);
            below += LINE;
        }
    }

    /** How a power is learnt, and used. */
    private String hint() {
        List<AnimalType> teachers = build.teachersLeft();
        String learn = teachers.isEmpty() ? "" : teachers.stream().map(t -> "the " + t.displayName).collect(Collectors.joining(" and "))
                + (teachers.size() == 1 ? " teaches" : " teach") + " one more" + (teachers.size() == 1 ? "" : " each") + ", if you are in the fight. ";
        return (learn.isEmpty() ? "" : Character.toUpperCase(learn.charAt(0)) + learn.substring(1))
                + "You take one along at a time, changed at a camp hut, and call it out with " + Keybinds.first(Action.POWER)
                + ". It stays with you after a death. Another class has its own powers, from the same bosses.";
    }

    private void card(Power p, int x, int y, int cw) {
        boolean with = p == build.power(), known = build.mayChoose(p);
        Rgb color = known ? p.color : SHUT;
        g.setColor(with ? MINE : CARD);
        g.fillRoundRect(x, y, cw, CARD_H, 10, 10);
        g.setStroke(2f);
        g.setColor(with ? color : color.darker());
        g.drawRoundRect(x, y, cw, CARD_H, 10, 10);
        PowerIcon.draw(g, p, x + 34, y + 36, color);
        Ui.text(g, p.displayName(), x + 66, y + 43, TextStyle.H2, color);
        int line = y + 80;
        for (String text : Ui.wrap(g, p.does(), TextStyle.BODY, cw - 24)) {
            Ui.text(g, text, x + 12, line, TextStyle.BODY, known ? Ui.WHITE : Ui.TEXT);
            line += LINE + 3;
        }
        Ui.text(g, "Lasts " + Math.round(p.seconds()) + " seconds, once every " + Math.round(p.recharge()) + ".", x + 12, line + 8, TextStyle.SMALL, Ui.MUTED);
        String label = with ? "With you" : build.knows(p) ? "Take it with you" : known ? "Learn it" : "Not learnt";
        Ui.button(g, app.keyH, x + 12, y + CARD_H - 42, cw - 24, 32, label, !with && known && w.mode.canChangeHeroes(), () -> take(p));
    }

    private void take(Power p) {
        if (w.choosePower(p)) {
            w.mode.saveRun();
        }
    }
}
