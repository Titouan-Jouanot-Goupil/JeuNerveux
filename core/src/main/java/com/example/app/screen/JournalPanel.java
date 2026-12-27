package com.example.app.screen;

import com.example.app.core.Action;
import com.example.app.core.Gfx;
import com.example.app.core.Marked;
import com.example.app.core.Rgb;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;
import com.example.app.game.AdventureMode;
import com.example.app.game.DarkPath;
import com.example.app.game.Person;
import com.example.app.game.Quests;
import com.example.app.game.Shown;
import com.example.app.game.World;
import com.example.app.handler.Keybinds;

import java.util.List;

/** The journal (J): the quests accepted on the left, on the right what the chosen one asks, what was found out, and whether it is followed. */
final class JournalPanel {

    private static final int WIDE = 748, HIGH = 548, LIST = 290, ROW = 40, GAP = 6, LINE = 22;
    private static final Rgb DONE = Rgb.of(140, 220, 140), LOST = Rgb.of(235, 120, 105);

    /** The quest shown on the right; null: the one followed, else the first. */
    private static String chosen;
    /** What was found out is read instead of the quest: both in large letters do not fit under each other. */
    private static boolean notes;

    private JournalPanel() {
    }

    static void open() {
        chosen = null;
        notes = false;
    }

    static void draw(App app, Gfx g, World w, Runnable close) {
        Quests quests = ((AdventureMode) w.mode).quests();
        List<String> known = quests.known();
        int pw = Math.min(WIDE, app.screenWidth - 24), px = (app.screenWidth - pw) / 2, py = Math.max(8, (app.screenHeight - HIGH) / 2);
        Ui.panel(g, px, py, pw, HIGH);
        Ui.text(g, "Journal", px + 20, py + 38, TextStyle.H1, Ui.GOLD);
        Ui.button(g, app.keyH, px + pw - 104, py + 14, 90, 28, "Close", true, close);
        DarkPath dark = ((AdventureMode) w.mode).darkPath();
        if (dark.zones() > 0) {
            Ui.text(g, dark.told(), px + 36 + g.stringWidth(TextStyle.H1, "Journal"), py + 37, TextStyle.SMALL_BOLD, DarkPath.COLOR);
        }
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
        details(app, g, w, quests, shown, px + LIST + 30, py + 82, pw - LIST - 44, py + HIGH);
        if (!app.keyH.touch && Shown.is("show.journal_hint", w)) {
            Ui.text(g, "Esc or " + Keybinds.first(Action.JOURNAL) + " closes", px + 20, py + HIGH - 14, TextStyle.SMALL, Ui.MUTED);
        }
    }

    private static void row(App app, Gfx g, Quests quests, String q, boolean shown, int x, int y) {
        Ui.button(g, app.keyH, x, y, LIST, ROW, Quests.name(q), !shown, () -> {
            chosen = q;
            notes = false;
        });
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
        Ui.text(g, Quests.name(q), x, y, TextStyle.STORY, Ui.WHITE);
        Person giver = Quests.from(q);
        String of = giver == null ? "Found on the way" : giver.displayName();
        Ui.text(g, stage == Quests.Stage.DONE ? of + ", done" : stage == Quests.Stage.LOST ? of + ", lost" : of, x, y + 20, TextStyle.SMALL_BOLD,
                giver == null ? Ui.MUTED : giver.color);
        List<String> found = Shown.is("show.journal_notes", w) ? quests.notes(q) : List.of();
        int line = y + 48;
        if (notes && !found.isEmpty()) {
            for (String note : found) {
                line = Marked.paragraph(g, "- " + note, x, line, width, 20, TextStyle.STORY, Ui.TEXT, Ui.GOLD) + 6;
            }
        } else {
            line = paragraph(g, quests.why(q), x, line, width, Ui.TEXT);
            line = paragraph(g, quests.now(q), x, line + 8, width, color(stage) == Ui.MUTED ? Ui.WHITE : color(stage));
            paragraph(g, quests.once(q), x, line + 8, width, Ui.TEXT);
        }
        int half = (width - 10) / 2;
        if (stage == Quests.Stage.OPEN || stage == Quests.Stage.READY) {
            Ui.button(g, app.keyH, x, bottom - 46, half, 30, q.equals(quests.followed()) ? "Stop following" : "Follow it", true, () -> quests.follow(q));
        }
        if (!found.isEmpty()) {
            Ui.button(g, app.keyH, x + half + 10, bottom - 46, half, 30, notes ? "The quest" : "What you know", true, () -> notes = !notes);
        }
    }

    /** That text on as many lines as it takes, its important words in gold; the height of the next one. */
    private static int paragraph(Gfx g, String text, int x, int y, int width, Rgb color) {
        return Marked.paragraph(g, text, x, y, width, LINE, TextStyle.STORY, color, Ui.GOLD);
    }
}
