package com.example.app.screen;

import com.example.app.core.Action;
import com.example.app.core.Art;
import com.example.app.core.Gfx;
import com.example.app.core.Keys;
import com.example.app.core.Marked;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;
import com.example.app.game.Shown;
import com.example.app.game.Talk;
import com.example.app.game.World;
import com.example.app.handler.Keybinds;

import java.util.List;

/**
 * A talk with one of the village, at the foot of the screen: who speaks, what they say page by page, and with the last page the answers with
 * their numbers. The game is paused meanwhile.
 */
final class PeoplePanel {

    private static final int WIDE = 748, FACE = Art.PORTRAIT, LINE = 24, LINES = 5, GAP = 8;
    /** Under the height that takes larger letters: the long answers would not have them, and those of one talk are read together. */
    private static final int ANSWER = 38;

    /** The talk shown and how many pages what is said now takes, as last drawn. */
    private static int pages = 1;

    private PeoplePanel() {
    }

    /** The number keys answer as the buttons do; the first one, Enter and the dash key turn the page. */
    static void keys(App app, Talk talk, Runnable close) {
        if (talk.page() < pages - 1) {
            if (app.keyH.isPressed(Keys.VK_1) || app.keyH.isPressed(Keys.VK_NUMPAD1) || app.keyH.isPressed(Keys.VK_ENTER) || app.keyH.isPressed(Action.DASH)) {
                talk.turnPage();
            }
            return;
        }
        for (int i = 0; i < talk.answers().size(); i++) {
            if (app.keyH.isPressed(Keys.VK_1 + i) || app.keyH.isPressed(Keys.VK_NUMPAD1 + i)) {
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
        int pw = Math.min(WIDE, app.screenWidth - 20), inner = pw - FACE - 44;
        List<List<Marked.Line>> told = Marked.pages(g, talk.says(), TextStyle.STORY, inner, LINES);
        pages = told.size();
        int page = Math.min(talk.page(), pages - 1);
        boolean last = page == pages - 1;
        int most = told.stream().mapToInt(List::size).max().orElse(1), said = Math.max(FACE + 14, 50 + most * LINE);
        int rows = last ? talk.answers().size() * (ANSWER + GAP) : LINE, ph = said + 14 + rows + 18;
        int px = (app.screenWidth - pw) / 2, py = app.screenHeight - ph - 10;
        Ui.panel(g, px, py, pw, ph);
        drawFace(g, talk, px + 14, py + 14);

        int x = px + FACE + 30;
        Ui.text(g, talk.who.displayName(), x, py + 34, TextStyle.STORY, talk.who.color);
        if (Shown.is("show.people_role", w)) {
            Ui.textRight(g, talk.who.role(), px + pw - 16, py + 30, TextStyle.SMALL, Ui.MUTED);
        }
        int y = py + 64;
        for (Marked.Line line : told.get(page)) {
            Marked.draw(g, line, x, y, TextStyle.STORY, Ui.WHITE, Ui.GOLD);
            y += LINE;
        }
        y = py + said + 14;
        if (!last) {
            Ui.textRight(g, "continue (" + app.keyH.click() + ")", px + pw - 16, py + ph - 14, TextStyle.BODY, Ui.GOLD);
            turnOnClick(app, talk);
        }
        for (int i = 0; last && i < talk.answers().size(); i++) {
            Talk.Answer a = talk.answers().get(i);
            int number = i;
            Runnable gives = () -> answer(talk, number, close);
            if (a.best()) {
                Ui.bestButton(g, app.keyH, px + 14, y, pw - 28, ANSWER, (i + 1) + ". " + a.text(), a.may(), gives);
            } else {
                Ui.button(g, app.keyH, px + 14, y, pw - 28, ANSWER, (i + 1) + ". " + a.text(), a.worth() == null ? Ui.TEXT : a.worth().color(), a.may(), gives);
            }
            y += ANSWER + GAP;
        }
        if (Shown.is("show.people_hint", w)) {
            String does = last ? "The numbers answer" : "1, Enter or " + Keybinds.first(Action.DASH) + " goes on";
            Ui.keysHint(g, app.keyH, does + ", Esc or " + Keybinds.first(Action.TALK) + " leaves", px + pw / 2, py + ph - 5);
        }
    }

    /** A click anywhere: there is no button to find. */
    private static void turnOnClick(App app, Talk talk) {
        if (app.keyH.pointer.clicked()) {
            app.keyH.pointer.consumeClick();
            app.keyH.later(talk::turnPage);
        }
    }

    private static void drawFace(Gfx g, Talk talk, int x, int y) {
        g.setColor(Ui.ROW_SEE);
        g.fillRoundRect(x, y, FACE, FACE, 10, 10);
        g.drawImage(g.art().portrait(talk.who), x, y, FACE, FACE);
    }
}
