package com.example.app.screen;

import com.example.app.core.Action;
import com.example.app.ui.AwtColor;
import com.example.app.GameCanvas;
import com.example.app.game.AdventureMode;
import com.example.app.game.SaveData;
import com.example.app.game.Unit;
import com.example.app.game.World;
import com.example.app.game.bots.BotShaman;
import com.example.app.handler.Keybinds;
import com.example.app.ui.Gui;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/**
 * The rival shamans' leaderboard (Adventure): the player and the bots (up to 5), ranked by bosses beaten, then level, then
 * power, with their personality, zone, kills, rivals beaten, deaths and their relation with the player. Opened with
 * [L] or from the pause menu, in debug mode only (4.20.1, the user, #22); the game keeps running while it is open.
 */
public final class LeaderboardPanel {

    private static final Color ROW = new Color(36, 42, 58, 120);
    private static final Color YOU = new Color(70, 62, 34, 160);

    private LeaderboardPanel() {
    }

    /** color: the shaman's own colour (map, name over its head, news: 4.20.4, #14); personalityColor: its personality's. */
    private record Row(String name, String personality, Color color, Color personalityColor, int level, int zone, int bosses, double power,
                       int kills, int rivals, String deaths, String relation, boolean you, boolean fallen) {
    }

    public static void draw(GameCanvas gc, Graphics2D g2, World w) {
        int sw = gc.screenWidth, sh = gc.screenHeight;
        // 4.14.0: no backdrop and a see-through panel, so the game behind stays visible
        List<Row> rows = rows(w);
        int rowH = 42, pw = 740, ph = 112 + rows.size() * rowH + 40, px = (sw - pw) / 2, py = Math.max(10, (sh - ph) / 2);
        Gui.panel(g2, px, py, pw, ph, Gui.PANEL_SEE);
        Gui.text(g2, "Rival shamans", px + 20, py + 38, Gui.H1, Gui.GOLD);
        // 4.20.50, the user: "The leader board should not show total power in game (only in debug)": the debug numbers (F10), as since 4.20.45
        boolean power = com.example.app.debug.DevMode.numbers();
        Gui.textRight(g2, power ? "Ranked by bosses beaten, level, power" : "Ranked by bosses beaten, then level", px + pw - 20, py + 36, Gui.SMALL, Gui.MUTED);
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
            Gui.text(g2, head[i], cx[i], y, Gui.SMALL_BOLD, Gui.MUTED);
        }
        y += 10;
        int rank = 1;
        for (Row r : rows) {
            g2.setColor(r.you ? YOU : ROW);
            g2.fillRoundRect(px + 14, y, pw - 28, rowH - 6, 8, 8);
            int ty = y + 23;
            Gui.text(g2, rank++ + ".", px + 22, ty, Gui.BODY_BOLD, r.you ? Gui.GOLD : Gui.TEXT);
            g2.setColor(r.color);
            g2.fillRoundRect(cx[0] - 8, y + 9, 4, rowH - 24, 2, 2);
            Gui.text(g2, Gui.fit(g2, r.name, Gui.BODY_BOLD, 108), cx[0], ty, Gui.BODY_BOLD, r.fallen ? Gui.MUTED : r.color);
            Gui.text(g2, r.personality, cx[1], ty, Gui.SMALL_BOLD, r.personalityColor);
            Gui.text(g2, String.valueOf(r.level), cx[2], ty, Gui.SMALL_BOLD, Gui.TEXT);
            Gui.text(g2, String.valueOf(r.zone + 1), cx[3], ty, Gui.SMALL_BOLD, Gui.TEXT);
            Gui.text(g2, String.valueOf(r.bosses), cx[4], ty, Gui.SMALL_BOLD, Gui.GOLD);
            if (power) {
                Gui.text(g2, Gui.num(r.power), cx[5], ty, Gui.SMALL_BOLD, Gui.TEXT);
            }
            Gui.text(g2, String.valueOf(r.kills), cx[6], ty, Gui.SMALL_BOLD, Gui.TEXT);
            Gui.text(g2, String.valueOf(r.rivals), cx[7], ty, Gui.SMALL_BOLD, Gui.TEXT);
            Gui.text(g2, r.deaths, cx[8], ty, Gui.SMALL_BOLD, Gui.TEXT);
            boolean friend = r.relation.startsWith("ally") || r.relation.startsWith("hired") || r.relation.startsWith("offers");
            boolean foe = r.relation.startsWith("hostile") || r.relation.startsWith("grudge") || r.relation.startsWith("challenging");
            Gui.text(g2, Gui.fit(g2, r.relation, Gui.SMALL, pw - (cx[9] - px) - 20), cx[9], ty, Gui.SMALL,
                    friend ? new Color(130, 230, 140) : foe ? new Color(255, 110, 90) : Gui.MUTED);
            y += rowH;
        }
        Gui.textCentered(g2, "Esc / " + Keybinds.first(Action.LEADERBOARD) + ": close   Kills of all runs (a death keeps them)",
                sw / 2, py + ph - 14, Gui.SMALL, Gui.MUTED);
    }

    private static List<Row> rows(World w) {
        List<Row> rows = new ArrayList<>();
        SaveData save = SaveData.get();
        int zone = w.mode instanceof AdventureMode adv && w.player != null ? Math.max(0, adv.zoneAt(w.player.x, w.player.y)) : 0;
        rows.add(new Row("You", "-", Gui.GOLD, Gui.GOLD, w.level, zone, save.bossesDefeated(), w.diplomacy.power(Unit.TEAM_PLAYER),
                save.totalKills + w.stats.kills, w.rivalsBeaten, "-", "", true, w.player == null || w.player.dead));
        for (BotShaman b : w.bots) {
            int bosses = 0;
            for (boolean x : b.bossBeaten) {
                bosses += x ? 1 : 0;
            }
            rows.add(new Row(b.name, b.personality.displayName, AwtColor.of(b.color), AwtColor.of(b.personality.color), b.level, b.zone, bosses, b.power(), b.kills,
                    b.shamanKills, String.valueOf(b.deaths), w.diplomacy.relationWithPlayer(b.team), false, b.dead));
        }
        rows.sort((a, b) -> a.bosses != b.bosses ? b.bosses - a.bosses : a.level != b.level ? b.level - a.level : Double.compare(b.power, a.power));
        return rows;
    }
}
