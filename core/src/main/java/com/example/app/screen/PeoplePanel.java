package com.example.app.screen;

import com.example.app.core.Action;
import com.example.app.core.Art;
import com.example.app.core.Gfx;
import com.example.app.core.Keys;
import com.example.app.core.Sprite;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;
import com.example.app.game.Shown;
import com.example.app.game.Talk;
import com.example.app.game.World;
import com.example.app.handler.Keybinds;

import java.util.List;

/** A talk with one of the village, at the foot of the screen: who speaks, what they say, the answers with their numbers. The game is paused meanwhile. */
final class PeoplePanel {

    private static final int WIDE = 720, FACE = 116, LINE = 20, ANSWER = 30, GAP = 6;

    private PeoplePanel() {
    }

    /** The number keys answer as the buttons do. */
    static void keys(App app, Talk talk, Runnable close) {
        for (int i = 0; i < talk.answers().size(); i++) {
            if (app.keyH.isPressed(Keys.VK_1 + i)) {
                answer(talk, i, close);
                return;
            }
        }
    }

    private static void answer(Talk talk, int i, Runnable close) {
        if (!talk.answer(i)) {
            close.run();
        }
    }

    static void draw(App app, Gfx g, World w, Talk talk, Runnable close) {
        int pw = Math.min(WIDE, app.screenWidth - 24), inner = pw - FACE - 40;
        List<String> lines = Ui.wrap(g, talk.says(), TextStyle.BODY, inner);
        int said = Math.max(FACE, 48 + lines.size() * LINE), ph = said + 24 + talk.answers().size() * (ANSWER + GAP) + 18;
        int px = (app.screenWidth - pw) / 2, py = app.screenHeight - ph - 12;
        Ui.panel(g, px, py, pw, ph);
        Sprite face = g.art().villager(talk.who, Art.VILLAGER_REST, false);
        g.setColor(Ui.ROW_SEE);
        g.fillRoundRect(px + 14, py + 14, FACE, FACE, 10, 10);
        // Twice as large: the head and the shoulders
        int half = FACE / 2, middle = face.getWidth() / 2, from = Math.max(0, middle - half / 2 - 4);
        g.drawImage(face, px + 14, py + 14, px + 14 + FACE, py + 14 + FACE, from, 0, from + half, half);

        int x = px + FACE + 28;
        Ui.text(g, talk.who.displayName(), x, py + 32, TextStyle.H2, talk.who.color);
        if (Shown.is("show.people_role", w)) {
            Ui.textRight(g, talk.who.role(), px + pw - 16, py + 30, TextStyle.SMALL, Ui.MUTED);
        }
        int y = py + 58;
        for (String line : lines) {
            Ui.text(g, line, x, y, TextStyle.BODY, Ui.WHITE);
            y += LINE;
        }
        y = py + said + 24;
        for (int i = 0; i < talk.answers().size(); i++) {
            Talk.Answer a = talk.answers().get(i);
            int number = i;
            Ui.button(g, app.keyH, px + 14, y, pw - 28, ANSWER, (i + 1) + ".  " + a.text(), a.may(), () -> answer(talk, number, close));
            y += ANSWER + GAP;
        }
        if (Shown.is("show.people_hint", w)) {
            Ui.textCentered(g, "The numbers answer, Esc or " + Keybinds.first(Action.TALK) + " leaves", px + pw / 2, py + ph - 6, TextStyle.SMALL, Ui.MUTED);
        }
    }
}
