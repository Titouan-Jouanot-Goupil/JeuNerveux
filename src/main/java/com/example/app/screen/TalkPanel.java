package com.example.app.screen;

import com.example.app.core.Action;
import com.example.app.ui.AwtColor;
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
    public static final double REACH_TILES = com.example.app.game.bots.Diplomacy.TALK_TILES;
    private static String reply = "";
    private static BotShaman replyFrom;
    /** A mercenary's job when hired: -1 guard the player, else the rival side it hunts (4.9.0). */
    private static int job = -1;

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
        job = -1;
        replyFrom = b;
    }

    /** Draws the panel; returns false when it should close (after a challenge). */
    public static boolean draw(GameCanvas gc, Graphics2D g2, World w, BotShaman b) {
        Diplomacy dip = w.diplomacy;
        int sw = gc.screenWidth, sh = gc.screenHeight;
        int pw = 520, ph = 410, px = (sw - pw) / 2, py = (sh - ph) / 2;
        Gui.panel(g2, px, py, pw, ph, Gui.PANEL_SEE);
        g2.setColor(AwtColor.of(b.color));
        g2.fillRoundRect(px + 20, py + 18, 10, 30, 4, 4);
        Gui.text(g2, b.name, px + 40, py + 42, Gui.H1, AwtColor.of(b.color));
        Gui.textRight(g2, "Level " + b.level + ", zone " + (b.zone + 1), px + pw - 20, py + 40, Gui.BODY_BOLD, Gui.GOLD);
        Gui.text(g2, b.personality.displayName, px + 22, py + 72, Gui.BODY_BOLD, AwtColor.of(b.personality.color));
        Gui.text(g2, Gui.fit(g2, b.personality.description, Gui.SMALL, pw - 44), px + 22, py + 92, Gui.SMALL, Gui.MUTED);
        double theirs = dip.power(b.team), mine = dip.power(Unit.TEAM_PLAYER);
        Gui.text(g2, "Power " + Gui.num(theirs) + "   (yours " + Gui.num(mine) + ")", px + 22, py + 118, Gui.SMALL_BOLD,
                theirs > mine ? new Color(240, 120, 100) : new Color(140, 220, 140));
        Gui.textRight(g2, "Relation: " + dip.relationWithPlayer(b.team), px + pw - 22, py + 118, Gui.SMALL_BOLD, Gui.TEXT);

        // Its answer
        g2.setColor(Gui.ROW_SEE);
        g2.fillRoundRect(px + 16, py + 132, pw - 32, 46, 10, 10);
        if (replyFrom == b) {
            Gui.textCentered(g2, "\"" + reply + "\"", sw / 2, py + 161, Gui.BODY_BOLD, AwtColor.of(b.color));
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
            say(b, dip.playerHires(b, job));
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
        if (merc) {
            // The job: guard you, or hunt a rival that is not your ally (it refuses one stronger than itself)
            BotShaman target = job >= 0 ? w.botOfTeam(job) : null;
            if (job >= 0 && (target == null || target.dead || dip.allied(job, Unit.TEAM_PLAYER))) {
                job = -1;
                target = null;
            }
            String label = target == null ? "Job: guard you" : "Job: hunt " + target.name + " (" + target.personality.displayName + ", power " + Gui.num(dip.power(job)) + ")";
            if (Gui.button(gc, g2, x1, y, pw - 40, 34, label, dip.employer(b.team) != Unit.TEAM_PLAYER)) {
                job = nextJob(w, b, job);
            }
            y += 44;
        }
        y += bh + 10;
        Gui.textCentered(g2, "Gold " + (int) SaveData.get().gold + "   Alliances last 5 minutes; a challenge starts the fight at once.",
                sw / 2, Math.min(y + 14, py + ph - 66), Gui.SMALL, Gui.MUTED);
        if (Gui.button(gc, g2, sw / 2 - 80, py + ph - 56, 160, 38, "Leave", true)) {
            return false;
        }
        Gui.textCentered(g2, "Esc / " + Keybinds.first(Action.TALK) + ": leave", sw / 2, py + ph - 8, Gui.SMALL, Gui.MUTED);
        return true;
    }

    /** The next job in the cycle: guard you, then each living rival that is not mercenary b and not your ally. */
    private static int nextJob(World w, BotShaman b, int current) {
        java.util.List<Integer> jobs = new java.util.ArrayList<>();
        jobs.add(-1);
        for (BotShaman o : w.bots) {
            if (o != b && !o.dead && !w.diplomacy.allied(o.team, Unit.TEAM_PLAYER)) {
                jobs.add(o.team);
            }
        }
        int i = jobs.indexOf(current);
        return jobs.get((i + 1) % jobs.size());
    }

    private static void say(BotShaman b, String r) {
        reply = r;
        replyFrom = b;
        System.out.println("[BOT] " + b.name + " answers: " + r);
    }
}
