package com.example.app.debug;

import com.example.app.core.Action;
import com.example.app.game.AdventureMode;
import com.example.app.game.World;
import com.example.app.game.bots.PlayerBot;
import com.example.app.handler.Keybinds;

/** The whole game played as a rival plays it ({@link PlayerBot}), with the player's keys: walking and the dash. */
final class PilotPlay {
    private static final double LOG_EVERY = 30;
    /** Past this share of a direction, its key is held: the nearest of the 8 ways the keys can walk. */
    private static final double EIGHTH = Math.sin(Math.PI / 8);
    private final Pilot pilot;
    private World world;
    private PlayerBot bot;
    private double logTimer;
    /** How far the shaman is from the line he should follow, in steps, and the most it makes up for. */
    private double offX, offY;
    private static final double MAX_OFF = 3;

    PilotPlay(Pilot pilot) {
        this.pilot = pilot;
    }

    /**
     * The keys walk 8 ways only: each step takes the one that brings the shaman back to the line he should follow, or he would
     * catch on every corner his path goes around.
     */
    private void walk(double wantX, double wantY) {
        if (wantX == 0 && wantY == 0) {
            offX = 0;
            offY = 0;
            pilot.walk(0, 0);
            return;
        }
        double x = wantX + offX, y = wantY + offY, far = Math.max(1e-9, Math.hypot(x, y));
        int dx = Pilot.direction(x / far, EIGHTH), dy = Pilot.direction(y / far, EIGHTH);
        double length = Math.hypot(dx, dy);
        offX = x - dx / length;
        offY = y - dy / length;
        double off = Math.hypot(offX, offY);
        if (off > MAX_OFF) {
            offX *= MAX_OFF / off;
            offY *= MAX_OFF / off;
        }
        pilot.walk(dx, dy);
    }

    String doing() {
        return bot == null ? "" : bot.goal;
    }

    void drive(World w, AdventureMode adventure, double dt) {
        if (w != world) {       // a new run
            world = w;
            bot = new PlayerBot(w, adventure);
        }
        bot.play(dt);
        walk(bot.moveX(), bot.moveY());
        pilot.press(Keybinds.firstKey(Action.DASH), bot.dashes());
        logTimer -= dt;
        if (logTimer <= 0) {
            logTimer = LOG_EVERY;
            System.out.println("[BOT] " + bot.summary());
        }
    }
}
