package com.example.app.screen;

import com.example.app.core.Gfx;
import com.example.app.core.Rgb;
import com.example.app.core.Text;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;
import com.example.app.core.Action;
import com.example.app.game.AdventureMode;
import com.example.app.game.Shown;
import com.example.app.game.SaveData;
import com.example.app.game.Unit;
import com.example.app.game.World;
import com.example.app.game.bots.BotShaman;
import com.example.app.handler.Keybinds;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The rival shamans' leaderboard (Adventure): the player and the bots (up to 5), ranked by bosses beaten, then level, then
 * power, with their personality, zone, kills, rivals beaten, deaths and their relation with the player. Opened with [L] or from
 * the pause menu, when its rule of ui.properties says so (at a camp hut or in debug mode); the game keeps running while it is open and shows through it, darkened only
 * behind the texts.
 */
public final class LeaderboardPanel {

    private static final Rgb ROW = Rgb.of(36, 42, 58, 120);
    private static final Rgb YOU = Rgb.of(70, 62, 34, 160);

    private LeaderboardPanel() {
    }

    /** color: the shaman's own colour (map, name over its head, news: #14); personalityColor: its personality's. */
    private record Row(String name, String personality, Rgb color, Rgb personalityColor, int level, int zone, int bosses, double power,
                       int kills, int rivals, String deaths, String relation, boolean you, boolean fallen) {
    }

    /** The columns after the rank, from left to right: title, rule (Shown; the name always shows) and width, the last one the rest. */
    private enum Column {
        NAME("Shaman", null, 114), PERSONALITY("Personality", "personality", 102), LEVEL("Lv", "level", 34), ZONE("Zone", "zone", 46),
        BOSSES("Bosses", "bosses", 60), POWER("Strength", "power", 68), KILLS("Kills", "kills", 50), RIVALS("Rivals", "rivals", 54),
        DEATHS("Deaths", "deaths", 60), RELATION("Relation", "relation", 86);

        private final String title, rule;
        private final int width;

        Column(String title, String rule, int width) {
            this.title = title;
            this.rule = rule;
            this.width = width;
        }

        private boolean shows(World w) {
            return rule == null || Shown.is("show.leaderboard_" + rule, w);
        }
    }

    public static void draw(App app, Gfx g, World w) {
        int sw = app.screenWidth, sh = app.screenHeight;
        // No backdrop and a see-through panel, so the game behind stays visible
        List<Row> rows = rows(w);
        int rowH = 42, pw = 740, ph = 112 + rows.size() * rowH + 40, px = (sw - pw) / 2, py = Math.max(10, (sh - ph) / 2);
        // ("the screen is darker everywhere... not good"): the dark only behind the title and rows, and the footer
        Ui.frame(g, px, py, pw, ph);
        Ui.strip(g, px, pw, py + 4, 78 + rows.size() * rowH);
        Ui.strip(g, px, pw, py + ph - 30, 26);
        Ui.text(g, "Rival shamans", px + 20, py + 38, TextStyle.H1, Ui.GOLD);
        // "The leader board should not show total power in game (only in debug)": the debug numbers (F10), as
        Ui.textRight(g, Column.POWER.shows(w) ? "Ranked by bosses beaten, level, strength"
                : "Ranked by bosses beaten, then level", px + pw - 20, py + 36, TextStyle.SMALL, Ui.MUTED);
        List<Column> columns = Arrays.stream(Column.values()).filter(c -> c.shows(w)).toList();
        int y = py + 70, x = px + 46;
        for (Column c : columns) {
            Ui.text(g, c.title, x, y, TextStyle.SMALL_BOLD, Ui.MUTED);
            x += c.width;      // a column that does not show: the next ones move left
        }
        y += 10;
        int rank = 1;
        for (Row r : rows) {
            g.setColor(r.you ? YOU : ROW);
            g.fillRoundRect(px + 14, y, pw - 28, rowH - 6, 8, 8);
            Ui.text(g, rank++ + ".", px + 22, y + 23, TextStyle.BODY_BOLD, r.you ? Ui.GOLD : Ui.TEXT);
            g.setColor(r.color);
            g.fillRoundRect(px + 38, y + 9, 4, rowH - 24, 2, 2);
            x = px + 46;
            for (Column c : columns) {
                drawCell(g, r, c, x, y + 23, px + pw - 20);
                x += c.width;
            }
            y += rowH;
        }
        Ui.textCentered(g, (app.keyH.touch ? "" : "Esc / " + Keybinds.first(Action.LEADERBOARD) + ": close   ") + "Kills of all runs (a death keeps them)",
                sw / 2, py + ph - 14, TextStyle.SMALL, Ui.MUTED);
    }

    private static void drawCell(Gfx g, Row r, Column c, int x, int y, int right) {
        switch (c) {
            case NAME -> Ui.text(g, Ui.fit(g, r.name, TextStyle.BODY_BOLD, 108), x, y, TextStyle.BODY_BOLD, r.fallen ? Ui.MUTED : r.color);
            case PERSONALITY -> Ui.text(g, r.personality, x, y, TextStyle.SMALL_BOLD, r.personalityColor);
            case LEVEL -> Ui.text(g, String.valueOf(r.level), x, y, TextStyle.SMALL_BOLD, Ui.TEXT);
            case ZONE -> Ui.text(g, String.valueOf(r.zone + 1), x, y, TextStyle.SMALL_BOLD, Ui.TEXT);
            case BOSSES -> Ui.text(g, String.valueOf(r.bosses), x, y, TextStyle.SMALL_BOLD, Ui.GOLD);
            case POWER -> Ui.text(g, Text.num(r.power), x, y, TextStyle.SMALL_BOLD, Ui.TEXT);
            case KILLS -> Ui.text(g, String.valueOf(r.kills), x, y, TextStyle.SMALL_BOLD, Ui.TEXT);
            case RIVALS -> Ui.text(g, String.valueOf(r.rivals), x, y, TextStyle.SMALL_BOLD, Ui.TEXT);
            case DEATHS -> Ui.text(g, r.deaths, x, y, TextStyle.SMALL_BOLD, Ui.TEXT);
            case RELATION -> {
                boolean friend = r.relation.startsWith("ally") || r.relation.startsWith("hired") || r.relation.startsWith("offers");
                boolean foe = r.relation.startsWith("hostile") || r.relation.startsWith("grudge") || r.relation.startsWith("challenging");
                Ui.text(g, Ui.fit(g, r.relation, TextStyle.SMALL, right - x), x, y, TextStyle.SMALL,
                        friend ? Rgb.of(130, 230, 140) : foe ? Rgb.of(255, 110, 90) : Ui.MUTED);
            }
        }
    }

    private static List<Row> rows(World w) {
        List<Row> rows = new ArrayList<>();
        SaveData save = SaveData.get();
        int zone = w.mode instanceof AdventureMode adv && w.player != null ? Math.max(0, adv.zoneAt(w.player.x, w.player.y)) : 0;
        rows.add(new Row("You", "-", Ui.GOLD, Ui.GOLD, w.level, zone, save.bossesDefeated(), w.diplomacy.fullPower(Unit.TEAM_PLAYER),
                save.totalKills + Text.whole(w.stats.kills), w.rivalsBeaten, "-", "", true, w.player == null || w.player.dead));
        for (BotShaman b : w.bots) {
            int bosses = 0;
            for (boolean x : b.bossBeaten) {
                bosses += x ? 1 : 0;
            }
            rows.add(new Row(b.name, b.personality.displayName, b.color, b.personality.color, b.level, b.zone, bosses, b.power(), Text.whole(b.kills),
                    b.shamanKills, String.valueOf(b.deaths), w.diplomacy.relationWithPlayer(b.team), false, b.dead));
        }
        rows.sort((a, b) -> a.bosses != b.bosses ? b.bosses - a.bosses : a.level != b.level ? b.level - a.level
                : Double.compare(b.power, a.power));
        return rows;
    }
}
