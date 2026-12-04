package com.example.app.game.bots;

import com.example.app.game.Unit;
import com.example.app.game.World;

/**
 * Relations between the shamans of a world (team 0 = the player, bots from Unit.FIRST_BOT_TEAM). Two sides fight
 * only while they are hostile; a shaman side hit by another one turns hostile to it for a while (it defends itself).
 */
public final class Diplomacy {

    public static final int TEAMS = 8;
    /** A side hit by another one fights back this long (seconds since the last hit). */
    public static final double DEFEND_SECONDS = 25;

    private final World w;
    /** Run time until which side a is hostile to side b. */
    private final double[][] hostileUntil = new double[TEAMS][TEAMS];

    public Diplomacy(World w) {
        this.w = w;
    }

    public boolean hostile(int a, int b) {
        return a != b && a >= 0 && b >= 0 && a < TEAMS && b < TEAMS && hostileUntil[a][b] > w.time;
    }

    /** Makes a and b hostile to each other for this many seconds (at least). */
    public void setHostile(int a, int b, double seconds) {
        double until = w.time + seconds;
        hostileUntil[a][b] = Math.max(hostileUntil[a][b], until);
        hostileUntil[b][a] = Math.max(hostileUntil[b][a], until);
    }

    /** Ends any hostility between a and b. */
    public void makePeace(int a, int b) {
        hostileUntil[a][b] = 0;
        hostileUntil[b][a] = 0;
    }

    /** A unit of side `attacker` hit a unit of side `victim`: both fight on for a while. */
    public void onAttack(int attacker, int victim) {
        boolean was = hostile(attacker, victim);
        setHostile(attacker, victim, DEFEND_SECONDS);
        if (!was) {
            System.out.printf("[BOT] %s attacked %s%n", name(attacker), name(victim));
        }
    }

    public void update(double dt) {
    }

    public String name(int team) {
        if (team == Unit.TEAM_PLAYER) {
            return "the player";
        }
        BotShaman b = w.botOfTeam(team);
        return b != null ? b.name : "team " + team;
    }
}
