package com.example.app.screen;

import com.example.app.core.Action;
import com.example.app.core.Gfx;
import com.example.app.core.Rgb;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;
import com.example.app.game.AdventureMode;
import com.example.app.game.Quests;
import com.example.app.game.Shown;
import com.example.app.game.World;
import com.example.app.handler.Keybinds;

import java.util.List;

/** The journal (J): the quests accepted on the left, on the right what the chosen one asks, what was found out, and whether it is followed. */
final class JournalPanel {

    private static final int WIDE = 720, HIGH = 440, LIST = 250, ROW = 34, GAP = 6, LINE = 20;
    private static final Rgb DONE = Rgb.of(140, 220, 140), LOST = Rgb.of(235, 120, 105);

    /** The quest shown on the right; null: the one followed, else the first. */
    private static String chosen;

    private JournalPanel() {
    }

    static void open() {
        chosen = null;
    }

    static void draw(App app, Gfx g, World w, Runnable close) {
        Quests quests = ((AdventureMode) w.mode).quests();
        List<String> known = quests.known();
        int pw = Math.min(WIDE, app.screenWidth - 24), px = (app.screenWidth - pw) / 2, py = Math.max(10, (app.screenHeight - HIGH) / 2);
        Ui.panel(g, px, py, pw, HIGH);
        Ui.text(g, "Journal", px + 20, py + 38, TextStyle.H1, Ui.GOLD);
        Ui.button(g, app.keyH, px + pw - 104, py + 14, 90, 28, "Close", true, close);
        if (known.isEmpty()) {
            Ui.textCentered(g, "No quest yet: talk to the people of the village.", px + pw / 2, py + HIGH / 2, TextStyle.BODY, Ui.TEXT);
            return;
        }
        String shown = known.contains(chosen) ? chosen : quests.followed() != null ? quests.followed() : known.get(0);
        int y = py + 62;
        for (String q : known) {
            row(app, g, quests, q, q.equals(shown), px + 14, y);
            y += ROW + GAP;
        }
        details(app, g, w, quests, shown, px + LIST + 34, py + 80, pw - LIST - 54, py + HIGH);
        if (Shown.is("show.journal_hint", w)) {
            Ui.text(g, "Esc or " + Keybinds.first(Action.JOURNAL) + " closes", px + 20, py + HIGH - 14, TextStyle.SMALL, Ui.MUTED);
        }
    }

    private static void row(App app, Gfx g, Quests quests, String q, boolean shown, int x, int y) {
        Ui.button(g, app.keyH, x, y, LIST, ROW, Quests.name(q), !shown, () -> chosen = q);
        g.setColor(color(quests.stage(q)));
        g.fillRoundRect(x + 4, y + 6, 5, ROW - 12, 3, 3);
        if (q.equals(quests.followed())) {
            star(g, x + LIST - 14, y + ROW / 2, 6);
        }
    }

    private static Rgb color(Quests.Stage s) {
        return switch (s) {
            case DONE -> DONE;
            case LOST -> LOST;
            case READY -> Ui.GOLD;
            default -> Ui.MUTED;
        };
    }

    private static void star(Gfx g, int x, int y, int r) {
        g.setColor(Ui.GOLD);
        g.fillPolygon(new int[]{x - r, x, x + r, x}, new int[]{y, y - r, y, y + r}, 4);
    }

    private static void details(App app, Gfx g, World w, Quests quests, String q, int x, int y, int width, int bottom) {
        Quests.Stage stage = quests.stage(q);
        Ui.text(g, Quests.name(q), x, y, TextStyle.H2, Ui.WHITE);
        String of = Quests.from(q).displayName();
        Ui.text(g, stage == Quests.Stage.DONE ? of + ", done" : stage == Quests.Stage.LOST ? of + ", lost" : of, x, y + 20, TextStyle.SMALL_BOLD, Quests.from(q).color);
        int line = paragraph(g, quests.why(q), x, y + 48, width, Ui.TEXT);
        line = paragraph(g, quests.now(q), x, line + 8, width, color(stage) == Ui.MUTED ? Ui.WHITE : color(stage));
        if (Shown.is("show.journal_notes", w)) {
            for (String note : quests.notes(q)) {
                line = paragraph(g, "- " + note, x, line + 6, width, Ui.TEXT);
            }
        }
        if (stage == Quests.Stage.OPEN || stage == Quests.Stage.READY) {
            boolean followed = q.equals(quests.followed());
            Ui.button(g, app.keyH, x, bottom - 46, 260, 30, followed ? "Do not follow it any more" : "Follow it on the map", true, () -> quests.follow(q));
        }
    }

    /** That text on as many lines as it takes; the height of the next one. */
    private static int paragraph(Gfx g, String text, int x, int y, int width, Rgb color) {
        for (String line : text.isEmpty() ? List.<String>of() : Ui.wrap(g, text, TextStyle.BODY, width)) {
            Ui.text(g, line, x, y, TextStyle.BODY, color);
            y += LINE;
        }
        return y;
    }
}
