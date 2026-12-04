package com.example.app.screen;

import com.example.app.GameCanvas;
import com.example.app.game.SaveData;
import com.example.app.game.Unit;
import com.example.app.game.World;
import com.example.app.game.bots.BotShaman;
import com.example.app.game.bots.Diplomacy;
import com.example.app.game.bots.Personality;
import com.example.app.handler.Keybinds;
import com.example.app.ui.Gui;

import java.awt.*;

/**
 * Talk with a rival shaman ([T] next to it, Adventure): its personality, level and power against yours, your
 * relation, and the offers: alliance (5 minutes), hire a mercenary, end the alliance, challenge. Its answer depends
 * on its personality (see {@link Diplomacy}). The game is paused while it is open.
 */
public final class TalkPanel {

    /** Talk reach (tiles from the bot's shaman). */
    public static final double REACH_TILES = 5;
    private static String reply = "";
    private static BotShaman replyFrom;

    private TalkPanel() {
    }

    /** The bot shaman close enough to talk to, or null. */
    public static BotShaman nearest(World w) {
        if (w.player == null || w.player.dead) {
            return null;
        }
        BotShaman best = null;
        double bestD = REACH_TILES * w.ts;
        for (BotShaman b : w.bots) {
            if (b.unit != null && !b.dead) {
                double d = b.unit.distanceTo(w.player);
                if (d < bestD) {
                    bestD = d;
                    best = b;
                }
            }
        }
        return best;
    }

    public static void open(BotShaman b) {
        reply = b.personality == Personality.KIND ? "Hello, friend!" : b.personality == Personality.TRAITOR ? "Well, well..."
                : b.personality == Personality.HONORABLE ? "Greetings, shaman." : b.personality == Personality.VENGEFUL ? "What do you want?"
                : "Looking for a sword?";
        replyFrom = b;
    }

    /** Draws the panel; returns false when it should close (after a challenge). */
    public static boolean draw(GameCanvas gc, Graphics2D g2, World w, BotShaman b) {
        Diplomacy dip = w.diplomacy;
        int sw = gc.screenWidth, sh = gc.screenHeight;
        Gui.dim(g2, sw, sh, 140);
        int pw = 520, ph = 366, px = (sw - pw) / 2, py = (sh - ph) / 2;
        Gui.panel(g2, px, py, pw, ph);
        g2.setColor(b.color);
        g2.fillRoundRect(px + 20, py + 18, 10, 30, 4, 4);
        Gui.text(g2, b.name, px + 40, py + 42, Gui.H1, b.color);
        Gui.textRight(g2, "Level " + b.level + ", zone " + (b.zone + 1), px + pw - 20, py + 40, Gui.BODY_BOLD, Gui.GOLD);
        Gui.text(g2, b.personality.displayName, px + 22, py + 72, Gui.BODY_BOLD, b.personality.color);
        Gui.text(g2, Gui.fit(g2, b.personality.description, Gui.SMALL, pw - 44), px + 22, py + 92, Gui.SMALL, Gui.MUTED);
        double theirs = dip.power(b.team), mine = dip.power(Unit.TEAM_PLAYER);
        Gui.text(g2, "Power " + Gui.num(theirs) + "   (yours " + Gui.num(mine) + ")", px + 22, py + 118, Gui.SMALL_BOLD,
                theirs > mine ? new Color(240, 120, 100) : new Color(140, 220, 140));
        Gui.textRight(g2, "Relation: " + dip.relationWithPlayer(b.team), px + pw - 22, py + 118, Gui.SMALL_BOLD, Gui.TEXT);

        // Its answer
        g2.setColor(new Color(36, 42, 58, 230));
        g2.fillRoundRect(px + 16, py + 132, pw - 32, 46, 10, 10);
        if (replyFrom == b) {
            Gui.textCentered(g2, "\"" + reply + "\"", sw / 2, py + 161, Gui.BODY_BOLD, b.color);
        }

        boolean allied = dip.allied(b.team, Unit.TEAM_PLAYER);
        int bw = (pw - 52) / 2, bh = 40, x1 = px + 20, x2 = px + 32 + bw, y = py + 194;
        String ally = dip.offersAlliance(b.team) ? "Accept the alliance" : "Offer an alliance";
        if (Gui.button(gc, g2, x1, y, bw, bh, ally, !allied)) {
            say(b, dip.playerOffersAlliance(b));
        }
        boolean merc = b.personality == Personality.MERCENARY;
        String hire = merc ? "Hire (" + Diplomacy.hirePrice(b) + " gold)" : "Hire";
        if (Gui.button(gc, g2, x2, y, bw, bh, hire, merc && dip.employer(b.team) != Unit.TEAM_PLAYER)) {
            say(b, dip.playerHires(b));
        }
        y += bh + 10;
        if (Gui.button(gc, g2, x1, y, bw, bh, "End the alliance", allied)) {
            say(b, dip.playerEndsAlliance(b));
        }
        if (Gui.button(gc, g2, x2, y, bw, bh, "Challenge", true)) {
            String r = dip.playerChallenges(b);
            b.say(r);
            reply = "";
            return false;
        }
        y += bh + 10;
        Gui.textCentered(g2, "Gold " + (int) SaveData.get().gold + "   Alliances last 5 minutes; a challenge starts the fight at once.",
                sw / 2, y + 14, Gui.SMALL, Gui.MUTED);
        if (Gui.button(gc, g2, sw / 2 - 80, py + ph - 56, 160, 38, "Leave", true)) {
            return false;
        }
        Gui.textCentered(g2, "Esc / " + Keybinds.first(Keybinds.Action.TALK) + ": leave", sw / 2, py + ph - 8, Gui.SMALL, Gui.MUTED);
        return true;
    }

    private static void say(BotShaman b, String r) {
        reply = r;
        replyFrom = b;
        System.out.println("[BOT] " + b.name + " answers: " + r);
    }
}
