package com.example.app.screen;

import com.example.app.core.Action;
import com.example.app.core.Gfx;
import com.example.app.core.Rgb;
import com.example.app.core.Text;
import com.example.app.core.TextStyle;
import com.example.app.core.Ui;
import com.example.app.game.SaveData;
import com.example.app.game.Shown;
import com.example.app.game.Unit;
import com.example.app.game.World;
import com.example.app.game.bots.BotShaman;
import com.example.app.game.bots.Diplomacy;
import com.example.app.game.bots.Personality;
import com.example.app.handler.Keybinds;

import java.util.ArrayList;
import java.util.List;

/**
 * Talk with a rival shaman ([T] next to it, Adventure): its personality, level and power against yours, your
 * relation, and the offers: alliance (5 minutes), hire a mercenary, end the alliance, challenge. Its answer depends
 * on its personality (see {@link Diplomacy}). The game is paused while it is open.
 */
public final class TalkPanel {

    /** Talk reach (tiles from the bot's shaman). */
    public static final double REACH_TILES = Diplomacy.TALK_TILES;
    private static String reply = "";
    private static BotShaman replyFrom;
    /** A mercenary's job when hired: -1 guard the player, else the rival side it hunts. */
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
                : b.personality == Personality.HONORABLE ? "Greetings, shaman." : b.personality == Personality.VENGEFUL
                        ? "What do you want?"
                : "Looking for a sword?";
        job = -1;
        replyFrom = b;
    }

    public static void draw(App app, Gfx g, World w, BotShaman b, Runnable close) {
        Diplomacy dip = w.diplomacy;
        int sw = app.screenWidth, sh = app.screenHeight;
        int pw = 520, ph = 410, px = (sw - pw) / 2, py = (sh - ph) / 2;
        Ui.panel(g, px, py, pw, ph, Ui.PANEL_SEE);
        g.setColor(b.color);
        g.fillRoundRect(px + 20, py + 18, 10, 30, 4, 4);
        Ui.text(g, b.name, px + 40, py + 42, TextStyle.H1, b.color);
        drawRival(g, w, b, px, py, pw);

        // Its answer
        g.setColor(Ui.ROW_SEE);
        g.fillRoundRect(px + 16, py + 132, pw - 32, 46, 10, 10);
        if (replyFrom == b) {
            Ui.textCentered(g, "\"" + reply + "\"", sw / 2, py + 161, TextStyle.BODY_BOLD, b.color);
        }

        boolean allied = dip.allied(b.team, Unit.TEAM_PLAYER), may = !dip.difficulty.rivalsUnited();
        int bw = (pw - 52) / 2, bh = 40, x1 = px + 20, x2 = px + 32 + bw, y = py + 194;
        String ally = dip.offersAlliance(b.team) ? "Accept the alliance" : "Offer an alliance";
        Ui.button(g, app.keyH, x1, y, bw, bh, ally, !allied && may, () -> say(b, dip.playerOffersAlliance(b)));
        boolean merc = b.personality == Personality.MERCENARY && may;
        String hire = merc ? "Hire (" + Diplomacy.hirePrice(b) + " gold)" : "Hire";
        Ui.button(g, app.keyH, x2, y, bw, bh, hire, merc
                && dip.employer(b.team) != Unit.TEAM_PLAYER, () -> say(b, dip.playerHires(b, job)));
        y += bh + 10;
        Ui.button(g, app.keyH, x1, y, bw, bh, "End the alliance", allied, () -> say(b, dip.playerEndsAlliance(b)));
        Ui.button(g, app.keyH, x2, y, bw, bh, "Challenge", true, () -> {
            b.say(dip.playerChallenges(b));
            reply = "";
            close.run();
        });
        y += bh + 10;
        if (merc) {
            // The job: guard you, or hunt a rival that is not your ally (it refuses one stronger than itself)
            BotShaman target = job >= 0 ? w.botOfTeam(job) : null;
            if (job >= 0 && (target == null || target.dead || dip.allied(job, Unit.TEAM_PLAYER))) {
                job = -1;
                target = null;
            }
            String label = target == null ? "Job: guard you"
                    : "Job: hunt " + target.name + " (" + target.personality.displayName + ", power " + Text.num(dip.power(job)) + ")";
            Ui.button(g, app.keyH, x1, y, pw - 40, 34, label, dip.employer(b.team) != Unit.TEAM_PLAYER, () -> job = nextJob(w, b, job));
            y += 44;
        }
        y += bh + 10;
        if (Shown.is("show.talk_hint", w)) {
            int hint = Math.min(y + 6, py + ph - 70);
            Ui.textCenteredFit(g, "Gold " + (int) SaveData.get().gold + (may ? "   Alliance: 5 minutes." : "") + "   A challenge starts at once.",
                    sw / 2, hint, pw - 24, TextStyle.SMALL, Ui.MUTED);
            Ui.textCenteredFit(g, may ? allianceHint(w, b) : dip.difficulty.displayName + ": rivals never ally with you.",
                    sw / 2, hint + 12, pw - 24, TextStyle.SMALL, Ui.MUTED);
        }
        Ui.button(g, app.keyH, sw / 2 - 80, py + ph - 56, 160, 38, "Leave", true, close);
        Ui.textCentered(g, "Esc / " + Keybinds.first(Action.TALK) + ": leave", sw / 2, py + ph - 8, TextStyle.SMALL, Ui.MUTED);
    }

    /** What an alliance brings and costs, with this rival as it is now. */
    private static String allianceHint(World w, BotShaman b) {
        long kept = Math.round(w.allies.powerKeptWith(Unit.TEAM_PLAYER, b.team) * 100);
        return "In one zone, allies share gains and keep " + kept + "% of their power.";
    }

    /** Who it is: its level and zone, personality, power against yours, relation with you; each by its rule (Shown). */
    private static void drawRival(Gfx g, World w, BotShaman b, int px, int py, int pw) {
        Diplomacy dip = w.diplomacy;
        if (Shown.is("show.talk_level", w)) {
            Ui.textRight(g, "Level " + b.level + ", zone " + (b.zone + 1), px + pw - 20, py + 40, TextStyle.BODY_BOLD, Ui.GOLD);
        }
        if (Shown.is("show.talk_personality", w)) {
            Ui.text(g, b.personality.displayName, px + 22, py + 72, TextStyle.BODY_BOLD, b.personality.color);
            Ui.text(g, Ui.fit(g, b.personality.description, TextStyle.SMALL, pw - 44), px + 22, py + 92, TextStyle.SMALL, Ui.MUTED);
        }
        if (Shown.is("show.talk_power", w)) {
            double theirs = dip.power(b.team), mine = dip.power(Unit.TEAM_PLAYER);
            Ui.text(g, "Power " + Text.num(theirs) + "   (yours " + Text.num(mine) + ")", px + 22, py + 118, TextStyle.SMALL_BOLD,
                    theirs > mine ? Rgb.of(240, 120, 100) : Rgb.of(140, 220, 140));
        }
        if (Shown.is("show.talk_relation", w)) {
            Ui.textRight(g, "Relation: " + dip.relationWithPlayer(b.team), px + pw - 22, py + 118, TextStyle.SMALL_BOLD, Ui.TEXT);
        }
    }

    /** The next job in the cycle: guard you, then each living rival that is not mercenary b and not your ally. */
    private static int nextJob(World w, BotShaman b, int current) {
        List<Integer> jobs = new ArrayList<>();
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
