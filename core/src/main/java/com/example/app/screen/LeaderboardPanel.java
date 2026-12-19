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
import java.util.List;

/**
 * The rival shamans' leaderboard (Adventure): the player and the bots (up to 5), ranked by bosses beaten, then level, then
 * power, with their personality, zone, kills, rivals beaten, deaths and their relation with the player. Opened with
 * [L] or from the pause menu, at a camp hut or in debug mode (5.2.7, #47); the game keeps running while it is open and shows
 * through it, darkened only behind the texts (5.2.9).
 */
public final class LeaderboardPanel {

    private static final Rgb ROW = Rgb.of(36, 42, 58, 120);
    private static final Rgb YOU = Rgb.of(70, 62, 34, 160);

    private LeaderboardPanel() {
    }

    /** color: the shaman's own colour (map, name over its head, news: 4.20.4, #14); personalityColor: its personality's. */
    private record Row(String name, String personality, Rgb color, Rgb personalityColor, int level, int zone, int bosses, double power,
                       int kills, int rivals, String deaths, String relation, boolean you, boolean fallen) {
    }

    public static void draw(App gc, Gfx g, World w) {
        int sw = gc.screenWidth, sh = gc.screenHeight;
        // 4.14.0: no backdrop and a see-through panel, so the game behind stays visible
        List<Row> rows = rows(w);
        int rowH = 42, pw = 740, ph = 112 + rows.size() * rowH + 40, px = (sw - pw) / 2, py = Math.max(10, (sh - ph) / 2);
        // 5.2.9, the user ("the screen is darker everywhere... not good"): the dark only behind the title and rows, and the footer
        Ui.frame(g, px, py, pw, ph);
        Ui.strip(g, px, pw, py + 4, 78 + rows.size() * rowH);
        Ui.strip(g, px, pw, py + ph - 30, 26);
        Ui.text(g, "Rival shamans", px + 20, py + 38, TextStyle.H1, Ui.GOLD);
        // 4.20.50, the user: "The leader board should not show total power in game (only in debug)": the debug numbers (F10), as since 4.20.45
        boolean power = Shown.is("show.leaderboard_power", w);
        Ui.textRight(g, power ? "Ranked by bosses beaten, level, power" : "Ranked by bosses beaten, then level", px + pw - 20, py + 36, TextStyle.SMALL, Ui.MUTED);
        int[] cx = {px + 46, px + 160, px + 262, px + 296, px + 342, px + 402, px + 470, px + 520, px + 574, px + 634};
        if (!power) {
            for (int i = 6; i < cx.length; i++) {
                cx[i] -= 68;      // no Power column: the next ones move left
            }
        }
        String[] head = {"Shaman", "Personality", "Lv", "Zone", "Bosses", "Power", "Kills", "Rivals", "Deaths", "Relation"};
        int y = py + 70;
        for (int i = 0; i < head.length; i++) {
            if (i == 5 && !power) {
                continue;
            }
            Ui.text(g, head[i], cx[i], y, TextStyle.SMALL_BOLD, Ui.MUTED);
        }
        y += 10;
        int rank = 1;
        for (Row r : rows) {
            g.setColor(r.you ? YOU : ROW);
            g.fillRoundRect(px + 14, y, pw - 28, rowH - 6, 8, 8);
            int ty = y + 23;
            Ui.text(g, rank++ + ".", px + 22, ty, TextStyle.BODY_BOLD, r.you ? Ui.GOLD : Ui.TEXT);
            g.setColor(r.color);
            g.fillRoundRect(cx[0] - 8, y + 9, 4, rowH - 24, 2, 2);
            Ui.text(g, Ui.fit(g, r.name, TextStyle.BODY_BOLD, 108), cx[0], ty, TextStyle.BODY_BOLD, r.fallen ? Ui.MUTED : r.color);
            Ui.text(g, r.personality, cx[1], ty, TextStyle.SMALL_BOLD, r.personalityColor);
            Ui.text(g, String.valueOf(r.level), cx[2], ty, TextStyle.SMALL_BOLD, Ui.TEXT);
            Ui.text(g, String.valueOf(r.zone + 1), cx[3], ty, TextStyle.SMALL_BOLD, Ui.TEXT);
            Ui.text(g, String.valueOf(r.bosses), cx[4], ty, TextStyle.SMALL_BOLD, Ui.GOLD);
            if (power) {
                Ui.text(g, Text.num(r.power), cx[5], ty, TextStyle.SMALL_BOLD, Ui.TEXT);
            }
            Ui.text(g, String.valueOf(r.kills), cx[6], ty, TextStyle.SMALL_BOLD, Ui.TEXT);
            Ui.text(g, String.valueOf(r.rivals), cx[7], ty, TextStyle.SMALL_BOLD, Ui.TEXT);
            Ui.text(g, r.deaths, cx[8], ty, TextStyle.SMALL_BOLD, Ui.TEXT);
            boolean friend = r.relation.startsWith("ally") || r.relation.startsWith("hired") || r.relation.startsWith("offers");
            boolean foe = r.relation.startsWith("hostile") || r.relation.startsWith("grudge") || r.relation.startsWith("challenging");
            Ui.text(g, Ui.fit(g, r.relation, TextStyle.SMALL, pw - (cx[9] - px) - 20), cx[9], ty, TextStyle.SMALL,
                    friend ? Rgb.of(130, 230, 140) : foe ? Rgb.of(255, 110, 90) : Ui.MUTED);
            y += rowH;
        }
        Ui.textCentered(g, "Esc / " + Keybinds.first(Action.LEADERBOARD) + ": close   Kills of all runs (a death keeps them)",
                sw / 2, py + ph - 14, TextStyle.SMALL, Ui.MUTED);
    }

    private static List<Row> rows(World w) {
        List<Row> rows = new ArrayList<>();
        SaveData save = SaveData.get();
        int zone = w.mode instanceof AdventureMode adv && w.player != null ? Math.max(0, adv.zoneAt(w.player.x, w.player.y)) : 0;
        rows.add(new Row("You", "-", Ui.GOLD, Ui.GOLD, w.level, zone, save.bossesDefeated(), w.diplomacy.power(Unit.TEAM_PLAYER),
                save.totalKills + w.stats.kills, w.rivalsBeaten, "-", "", true, w.player == null || w.player.dead));
        for (BotShaman b : w.bots) {
            int bosses = 0;
            for (boolean x : b.bossBeaten) {
                bosses += x ? 1 : 0;
            }
            rows.add(new Row(b.name, b.personality.displayName, b.color, b.personality.color, b.level, b.zone, bosses, b.power(), b.kills,
                    b.shamanKills, String.valueOf(b.deaths), w.diplomacy.relationWithPlayer(b.team), false, b.dead));
        }
        rows.sort((a, b) -> a.bosses != b.bosses ? b.bosses - a.bosses : a.level != b.level ? b.level - a.level : Double.compare(b.power, a.power));
        return rows;
    }
}
