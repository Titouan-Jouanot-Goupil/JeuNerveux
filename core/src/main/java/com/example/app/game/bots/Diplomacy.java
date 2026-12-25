package com.example.app.game.bots;

import com.example.app.core.Action;
import com.example.app.core.Rgb;
import com.example.app.game.Achievements;
import com.example.app.game.Army;
import com.example.app.game.Item;
import com.example.app.game.SaveData;
import com.example.app.game.Unit;
import com.example.app.game.World;

import java.util.Arrays;
import java.util.Locale;
import java.util.Properties;

/**
 * Relations between the shamans of a world (team 0 = the player, bots from Unit.FIRST_BOT_TEAM), and the rules of the
 * bots' personalities:
 * <ul>
 *   <li>Kind: never starts a fight; attacked, it flees and avoids its attacker for 4 minutes; offers alliances and
 *       accepts them from anyone it does not avoid;</li>
 *   <li>Traitor: attacks a shaman whose total power is under 90% of its own, or whose shaman is under 40% health;
 *       offers an alliance when under half the other's power, and breaks it once 1.5 times stronger;</li>
 *   <li>Honorable: never attacks a lower level shaman; challenges equal or higher level ones it can face (a
 *       warning first: 3 s, 10 s for the player) and never runs from that fight; never breaks a truce; refuses traitors
 *       and whoever attacked it;</li>
 *   <li>Vengeful: ignores everyone until hit, then holds a grudge until one of them falls (it hunts its enemy across
 *       the map);</li>
 *   <li>Mercenary: works for gold (hired 5 minutes); a bot that offers half again what it was paid turns it.</li>
 * </ul>
 * Two sides fight while they are hostile and not allied. A side hit by another one fights back for 25 s. The player's order
 * to attack makes no enemy by itself: a rival answers the first hit.
 */
public final class Diplomacy {

    public static final int TEAMS = 8;
    /** A side hit by another one fights back this long (seconds since the last hit). */
    public static final double DEFEND_SECONDS = 25;
    /** An attack a bot decides on lasts this long unless renewed. */
    public static final double ATTACK_SECONDS = 90;
    public static final double ALLIANCE_SECONDS = 300, HIRE_SECONDS = 300, AVOID_SECONDS = 240;
    /** Shamans closer than this (tiles) notice each other (attacks, offers, challenges). */
    public static final double ENCOUNTER_TILES = 20;
    /** The player talks to a rival shaman closer than this (tiles; was the desktop's TalkPanel.REACH_TILES). */
    public static final double TALK_TILES = 5;
    public static final double DECIDE_SECONDS = 1;
    /** An ally's war is shared for this long, again at each decision. */
    private static final double SHARED_SECONDS = 3;
    private static final Rgb ALLY = Rgb.of(130, 230, 140), DANGER = Rgb.of(255, 110, 90),
            NEWS = Rgb.of(220, 220, 230);
    /** The player's attack order reaches the rivals this close (tiles). */
    public static final double ORDER_TILES = 12;

    private final World w;
    /** Run time until which side a is hostile to side b. */
    private final double[][] hostileUntil = new double[TEAMS][TEAMS];
    /** Run time until which a and b are allied (both ways). */
    private final double[][] allyUntil = new double[TEAMS][TEAMS];
    /** A vengeful side's grudge against another, until one of them falls. */
    private final boolean[][] grudge = new boolean[TEAMS][TEAMS];
    /** A kind side avoids another until then; a side refuses alliances with another until then. */
    private final double[][] avoidUntil = new double[TEAMS][TEAMS];
    private final double[][] refuseUntil = new double[TEAMS][TEAMS];
    /** Peace was just made: arrows in flight and venom from before it do not start the war again. */
    private final double[][] truceUntil = new double[TEAMS][TEAMS];
    private static final double TRUCE_SECONDS = 5;
    /** Next time a may offer, challenge or decide to attack b again. */
    private final double[][] nextMove = new double[TEAMS][TEAMS];
    /** Who hired a mercenary side (-1 none), until when, and for how much gold. */
    private final int[] hiredBy = new int[TEAMS];
    private final double[] hiredUntil = new double[TEAMS], hirePaid = new double[TEAMS];
    /** The rival a mercenary was hired to hunt (-1: it guards its employer), 4.9.0. */
    private final int[] huntOrder = new int[TEAMS];
    /** An honorable bot's challenge: the side it challenged and when the fight starts (-1 none). */
    private final int[] challenged = new int[TEAMS];
    private final double[] challengeAt = new double[TEAMS];
    /** From a challenge to its fight: the player needs the time to read it and to give his army the order. */
    private static final double WARNING_SECONDS = 3, PLAYER_WARNING_SECONDS = 10;
    /** The rivals the player's order sends his army against now, as a bit mask of their sides. */
    private int ordered;
    /** A bot's offer of alliance to the player, waiting for an answer in the talk panel (until then). */
    private final double[] offerUntil = new double[TEAMS];
    private double decideTimer;
    /** How the rivals of this save treat the player and each other. */
    public Difficulty difficulty = Difficulty.NORMAL;

    public Diplomacy(World w) {
        this.w = w;
        Arrays.fill(hiredBy, -1);
        Arrays.fill(huntOrder, -1);
        Arrays.fill(challenged, -1);
    }

    // ------------------------------------------------------------------ a run left in the middle

    /** Alliances and wars (the seconds left), grudges and contracts under way. Offers, challenges and refusals are forgotten. */
    public void save(Properties p) {
        for (int a = 0; a < TEAMS; a++) {
            for (int b = 0; b < TEAMS; b++) {
                if (a < b && allyUntil[a][b] > w.time) {
                    p.setProperty("ally." + a + "." + b, String.valueOf(allyUntil[a][b] - w.time));
                }
                if (a < b && hostileUntil[a][b] > w.time) {
                    p.setProperty("war." + a + "." + b, String.valueOf(hostileUntil[a][b] - w.time));
                }
                if (grudge[a][b]) {
                    p.setProperty("grudge." + a + "." + b, "1");
                }
            }
            if (employer(a) >= 0) {
                p.setProperty("hired." + a + "." + hiredBy[a], String.valueOf(hiredUntil[a] - w.time));
                p.setProperty("paid." + a + "." + hiredBy[a], String.valueOf(hirePaid[a]));
                if (huntOrder[a] >= 0) {
                    p.setProperty("hunt." + a + "." + huntOrder[a], "1");
                }
            }
        }
    }

    /** Takes up what {@link #save} kept; a line that cannot be read is left out. */
    public void load(Properties p) {
        for (String key : p.stringPropertyNames()) {
            String[] k = key.split("\\.");
            try {
                int a = Integer.parseInt(k[1]), b = Integer.parseInt(k[2]);
                double value = Double.parseDouble(p.getProperty(key));
                if (valid(a, b)) {
                    take(k[0], a, b, value);
                }
            } catch (NumberFormatException | ArrayIndexOutOfBoundsException e) {
                System.err.println("Pact left out of the save: " + key);
            }
        }
    }

    private void take(String what, int a, int b, double value) {
        switch (what) {
            case "ally" -> allyUntil[a][b] = allyUntil[b][a] = w.time + value;
            case "war" -> hostileUntil[a][b] = hostileUntil[b][a] = w.time + value;
            case "grudge" -> grudge[a][b] = true;
            case "hired" -> {
                hiredBy[a] = b;
                hiredUntil[a] = w.time + value;
            }
            case "paid" -> hirePaid[a] = value;
            case "hunt" -> huntOrder[a] = b;
            default -> {
            }
        }
    }

    // ------------------------------------------------------------------ state

    public boolean allied(int a, int b) {
        return valid(a, b) && allyUntil[a][b] > w.time;
    }

    public boolean hostile(int a, int b) {
        return valid(a, b) && !allied(a, b) && (hostileUntil[a][b] > w.time || grudge[a][b] || grudge[b][a]);
    }

    /** Side a may start a fight with side b, or go on with one: on Easy no rival with the player, on Hard no rival with another. */
    private boolean mayAttack(int a, int b) {
        return a == Unit.TEAM_PLAYER || (b == Unit.TEAM_PLAYER ? difficulty != Difficulty.EASY : !difficulty.rivalsUnited());
    }

    /** Rival b goes for the shaman of that side: it has creatures, and about its foe's power (on Abomination, whatever the player's). */
    boolean dares(BotShaman b, int foe) {
        return duels(b) && challenged[b.team] == foe || b.armySize() > 0 && (sworn(foe) || power(b.team) >= power(foe) * 0.8);
    }

    /** Bot b (Honorable) is in the fight of its challenge, its foe close by: it sees it through, even when it loses. */
    boolean duels(BotShaman b) {
        int foe = challenged[b.team];
        return foe >= 0 && hostile(b.team, foe) && tilesBetween(b.team, foe) < ENCOUNTER_TILES;
    }

    /** That side is the player and every rival is his enemy for good. */
    private boolean sworn(int side) {
        return side == Unit.TEAM_PLAYER && difficulty == Difficulty.ABOMINATION;
    }

    public boolean grudge(int a, int b) {
        return valid(a, b) && grudge[a][b];
    }

    public boolean avoids(int a, int b) {
        return valid(a, b) && avoidUntil[a][b] > w.time;
    }

    /** The rival mercenary side t hunts for its employer now (a contract still running), or -1. */
    public int huntJob(int t) {
        return t >= 0 && t < TEAMS && employer(t) >= 0 ? huntOrder[t] : -1;
    }

    /** The side that challenged bot side t is fighting (Honorable), or -1. */
    public int challengeOf(int t) {
        return t >= 0 && t < TEAMS ? challenged[t] : -1;
    }

    /** The side bot side t challenged and whose fight with it has not started yet, or -1. */
    public int awaited(int t) {
        return challengeAt[t] > w.time ? challenged[t] : -1;
    }

    /** Seconds before a rival that challenged the player attacks him, or -1 when none did. */
    public double challengeLeft() {
        double left = -1;
        for (int t = 0; t < TEAMS; t++) {
            if (challenged[t] == Unit.TEAM_PLAYER && challengeAt[t] > w.time && (left < 0 || challengeAt[t] - w.time < left)) {
                left = challengeAt[t] - w.time;
            }
        }
        return left;
    }

    /** True while the player's order sends his army against side t, at war with him or not yet. */
    public boolean ordered(int t) {
        return (ordered & 1 << t) != 0 && !allied(t, Unit.TEAM_PLAYER);
    }

    /** The side that hired mercenary side m, or -1. */
    public int employer(int m) {
        return m >= 0 && m < TEAMS && hiredUntil[m] > w.time ? hiredBy[m] : -1;
    }

    public double allianceLeft(int a, int b) {
        return valid(a, b) ? Math.max(0, allyUntil[a][b] - w.time) : 0;
    }

    /** True while bot side t offers the player an alliance. */
    public boolean offersAlliance(int t) {
        return t >= 0 && t < TEAMS && offerUntil[t] > w.time;
    }

    private static boolean valid(int a, int b) {
        return a != b && a >= 0 && b >= 0 && a < TEAMS && b < TEAMS;
    }

    /** Makes a and b hostile to each other for this many seconds (at least). */
    public void setHostile(int a, int b, double seconds) {
        if (!valid(a, b)) {
            return;
        }
        double until = w.time + seconds;
        hostileUntil[a][b] = Math.max(hostileUntil[a][b], until);
        hostileUntil[b][a] = Math.max(hostileUntil[b][a], until);
    }

    /**
     * Kind bot k got away from hunter h far from the player: the attack ends (a grudge stays), k avoids h for 4 minutes
     * and h leaves it alone as long.
     */
    public void kindEscapes(int k, int h) {
        if (!valid(k, h)) {
            return;
        }
        hostileUntil[k][h] = 0;
        hostileUntil[h][k] = 0;
        avoidUntil[k][h] = w.time + AVOID_SECONDS;
        refuseUntil[k][h] = w.time + AVOID_SECONDS;
        nextMove[h][k] = w.time + AVOID_SECONDS;
    }

    /**
     * Bot l's army fell in its fight with rival bot v close by: like the loser of a duel far away, it is beaten and the fight
     * is over. Their war ends (a grudge too: revenge taken, or given up), l keeps away from v for 4 minutes (an Honorable does not:
     * it lost fairly) and neither picks a fight with the other as long. Live shamans run once their creatures fall, so two rivals of the same strength fought on
     * for 30 minutes and neither grew; far away the first duel settles it. Fights with the player are not settled this way.
     */
    public void beaten(int l, int v) {
        if (!valid(l, v) || l == Unit.TEAM_PLAYER || v == Unit.TEAM_PLAYER || !hostile(l, v)) {
            return;
        }
        BotShaman lb = w.botOfTeam(l), vb = w.botOfTeam(v);
        if (lb == null || vb == null) {
            return;
        }
        makePeace(l, v);
        if (challenged[l] == v) {
            challenged[l] = -1;
        }
        if (challenged[v] == l) {
            challenged[v] = -1;
        }
        boolean honorable = lb.personality == Personality.HONORABLE;
        if (!honorable) {
            avoidUntil[l][v] = w.time + AVOID_SECONDS;
        }
        refuseUntil[l][v] = w.time + AVOID_SECONDS;
        nextMove[l][v] = w.time + 600;     // the loser does not challenge its victor again for 10 minutes
        nextMove[v][l] = w.time + 600;     // nor the victor its loser (an Honorable challenged again 4 minutes later)
        lb.say(honorable ? "Well fought." : "Enough...");
        System.out.printf("[BOT] %s beats %s (its army fell): the fight is over%n", vb.name, lb.name);
        w.event(vb.name + " (" + vb.personality.displayName + ") beat " + lb.name + " (" + lb.personality.displayName + ")", vb.color);
    }

    /** Ends any hostility (and grudge) between a and b. */
    public void makePeace(int a, int b) {
        if (!valid(a, b)) {
            return;
        }
        hostileUntil[a][b] = 0;
        hostileUntil[b][a] = 0;
        grudge[a][b] = false;
        grudge[b][a] = false;
        truceUntil[a][b] = truceUntil[b][a] = w.time + TRUCE_SECONDS;
    }

    public void ally(int a, int b, double seconds) {
        if (!valid(a, b)) {
            return;
        }
        makePeace(a, b);
        allyUntil[a][b] = allyUntil[b][a] = w.time + seconds;
        offerUntil[a] = offerUntil[b] = 0;
        System.out.printf("[BOT] %s and %s are allied%n", name(a), name(b));
        if (a == Unit.TEAM_PLAYER || b == Unit.TEAM_PLAYER) {
            w.event(name(a == Unit.TEAM_PLAYER ? b : a) + " is your ally for 5 minutes: you share every kill", ALLY);
            BotShaman ab = w.botOfTeam(a == Unit.TEAM_PLAYER ? b : a);
            if (ab != null && ab.personality == Personality.TRAITOR) {
                Achievements.unlock(w, Achievements.Id.TRAITOR_ALLY);
            }
        } else {
            w.event(name(a) + " and " + name(b) + " are allied", NEWS);
        }
    }

    public void breakAlliance(int a, int b) {
        if (valid(a, b) && allied(a, b)) {
            allyUntil[a][b] = allyUntil[b][a] = 0;
            System.out.printf("[BOT] %s ends the alliance with %s%n", name(a), name(b));
            if (a == Unit.TEAM_PLAYER || b == Unit.TEAM_PLAYER) {
                w.event("The alliance with " + name(a == Unit.TEAM_PLAYER ? b : a) + " is over", NEWS);
            }
        }
        if (employer(a) == b) {
            hiredUntil[a] = 0;
        }
        if (employer(b) == a) {
            hiredUntil[b] = 0;
        }
    }

    // ------------------------------------------------------------------ events

    /** A unit of side `attacker` hit a unit of side `victim`: both fight on for a while (allies forgive a stray hit). */
    public void onAttack(int attacker, int victim) {
        if (!valid(attacker, victim) || allied(attacker, victim) || truceUntil[attacker][victim] > w.time || !mayAttack(attacker, victim)) {
            return;
        }
        boolean was = hostile(attacker, victim);
        setHostile(attacker, victim, DEFEND_SECONDS);
        if (!was) {
            System.out.printf("[BOT] %s attacked %s%n", name(attacker), name(victim));
            onAggression(attacker, victim);
        }
    }

    /** Side `attacker` starts a fight with `victim` (a decision, or a first hit). */
    private void declareAttack(int attacker, int victim, String line) {
        if (!mayAttack(attacker, victim)) {
            return;
        }
        BotShaman a = w.botOfTeam(attacker);
        if (a != null && line != null) {
            a.say(line);
        }
        breakAlliance(attacker, victim);
        setHostile(attacker, victim, ATTACK_SECONDS);
        System.out.printf("[BOT] %s attacks %s%n", name(attacker), name(victim));
        if (victim == Unit.TEAM_PLAYER) {
            w.event(name(attacker) + " attacks you!", DANGER);
        }
        onAggression(attacker, victim);
    }

    /** How the victim's personality answers an aggression. */
    private void onAggression(int attacker, int victim) {
        refuseUntil[victim][attacker] = w.time + AVOID_SECONDS;
        offerUntil[victim] = 0;
        BotShaman v = w.botOfTeam(victim);
        if (v == null || v.dead || sworn(attacker)) {
            return;
        }
        switch (v.personality) {
            case KIND -> {
                avoidUntil[victim][attacker] = w.time + AVOID_SECONDS;
                v.say("Leave me alone!");
            }
            case VENGEFUL -> {
                if (!grudge[victim][attacker] && mayAttack(victim, attacker)) {
                    grudge[victim][attacker] = true;
                    v.say("You will pay for this!");
                    System.out.printf("[BOT] %s holds a grudge against %s%n", v.name, name(attacker));
                    if (attacker == Unit.TEAM_PLAYER) {
                        w.event(v.name + " swears revenge on you", DANGER);
                    }
                }
            }
            case HONORABLE -> v.say(challenged[victim] == attacker ? "Fight well!" : "Dishonour!");
            case TRAITOR -> v.say("Big mistake.");
            case MERCENARY -> v.say("That will cost you.");
        }
    }

    /** A shaman fell: grudges, challenges and offers around it end; so do its alliances and contracts. */
    public void onShamanDeath(int team) {
        for (int o = 0; o < TEAMS; o++) {
            if (o == team) {
                continue;
            }
            grudge[o][team] = grudge[team][o] = false;
            hostileUntil[o][team] = hostileUntil[team][o] = 0;
            allyUntil[o][team] = allyUntil[team][o] = 0;
            if (challenged[o] == team) {
                challenged[o] = -1;
            }
            if (hiredBy[o] == team) {
                hiredUntil[o] = 0;
            }
        }
        challenged[team] = -1;
        hiredUntil[team] = 0;
        offerUntil[team] = 0;
    }

    // ------------------------------------------------------------------ power

    /** What a side is worth in a fight now: its full power, or the share of it that its allies beside it leave. */
    public double power(int team) {
        return fullPower(team) * w.allies.powerKept(team);
    }

    /** Total power of a side by itself: its shaman (times its health) plus its army and heroes. */
    public double fullPower(int team) {
        if (team == Unit.TEAM_PLAYER) {
            Unit p = w.player;
            if (p == null || p.dead) {
                return 0;
            }
            double s = Army.power(p) * p.hpRatio();
            for (Unit m : w.army.minions) {
                s += Army.power(m);
            }
            for (Unit h : w.army.heroes) {
                s += Army.power(h);
            }
            return s;
        }
        BotShaman b = w.botOfTeam(team);
        return b == null || b.dead ? 0 : b.power();
    }

    public int level(int team) {
        if (team == Unit.TEAM_PLAYER) {
            return w.level;
        }
        BotShaman b = w.botOfTeam(team);
        return b == null ? 0 : b.level;
    }

    /** Health ratio of a side's shaman (1 when far, 0 when fallen). */
    public double shamanHp(int team) {
        Unit u = shamanUnit(team);
        if (u != null) {
            return u.hpRatio();
        }
        BotShaman b = w.botOfTeam(team);
        return b != null && !b.dead ? 1 : 0;
    }

    /** A side's shaman unit when it is in the world, else null. */
    public Unit shamanUnit(int team) {
        if (team == Unit.TEAM_PLAYER) {
            return w.player != null && !w.player.dead ? w.player : null;
        }
        BotShaman b = w.botOfTeam(team);
        return b != null && !b.dead ? b.unit : null;
    }

    /** Position of a side's shaman (on paper for a far bot), or null when fallen. */
    public double[] position(int team) {
        Unit u = shamanUnit(team);
        if (u != null) {
            return new double[]{u.x, u.y};
        }
        BotShaman b = w.botOfTeam(team);
        return b != null && !b.dead && team != Unit.TEAM_PLAYER ? new double[]{b.x, b.y} : null;
    }

    private double tilesBetween(int a, int b) {
        double[] pa = position(a), pb = position(b);
        return pa == null || pb == null ? Double.MAX_VALUE : Math.hypot(pa[0] - pb[0], pa[1] - pb[1]) / w.ts;
    }

    /** Gold a mercenary bot asks for 5 minutes: 3 minutes of its zone's gold income, more with its level. */
    public static int hirePrice(BotShaman m) {
        return (int) Math.round(Item.goldPerMinute(m.zone) * 3 * (1 + m.level * 0.05));
    }

    // ------------------------------------------------------------------ decisions

    public void update(double dt) {
        decideTimer -= dt;
        if (decideTimer > 0) {
            return;
        }
        decideTimer = DECIDE_SECONDS;
        for (BotShaman b : w.bots) {
            if (hiredBy[b.team] >= 0 && hiredUntil[b.team] <= w.time) {
                if (!b.dead) {
                    b.say("Contract's over.");
                }
                System.out.printf("[BOT] %s's contract with %s is over%n", b.name, name(hiredBy[b.team]));
                endContract(b.team);
            }
            if (huntOrder[b.team] >= 0) {
                followHuntOrder(b);
            }
            if (challenged[b.team] >= 0) {
                followChallenge(b);
            }
        }
        for (BotShaman b : w.bots) {
            if (!b.dead && b.personality != Personality.KIND) {
                shareEnemies(b.team);
            }
        }
        for (BotShaman b : w.bots) {
            if (!b.dead) {
                decide(b);
            }
        }
        ordered = w.attackRivals && w.player != null && !w.player.dead ? closeRivals() : 0;
    }

    private void endContract(int t) {
        allyUntil[t][hiredBy[t]] = allyUntil[hiredBy[t]][t] = 0;
        hiredBy[t] = -1;
    }

    /** A hunting contract: the target stays its enemy until it falls or the contract ends. */
    private void followHuntOrder(BotShaman b) {
        int t = b.team;
        BotShaman target = w.botOfTeam(huntOrder[t]);
        if (employer(t) < 0) {
            huntOrder[t] = -1;
        } else if (target != null && !target.dead) {
            setHostile(t, huntOrder[t], ATTACK_SECONDS);
        } else {
            if (!b.dead) {
                b.say("Job done.");
            }
            w.event((target != null ? target.name + " fell: " : "") + b.name + "'s job is done", ALLY);
            huntOrder[t] = -1;
            // The job done, the contract ends at once
            if (hiredBy[t] >= 0) {
                System.out.printf("[BOT] %s's contract with %s ends: job done%n", b.name, name(hiredBy[t]));
                hiredUntil[t] = 0;
                endContract(t);
            }
        }
    }

    /** A challenge starts after its warning, and is over when its fight is (else no new challenge would come). */
    private void followChallenge(BotShaman b) {
        int t = b.team;
        if (challengeAt[t] > 0 && w.time >= challengeAt[t]) {
            challengeAt[t] = 0;
            if (challenged[t] == Unit.TEAM_PLAYER && hostile(t, Unit.TEAM_PLAYER)) {
                setHostile(t, Unit.TEAM_PLAYER, ATTACK_SECONDS);        // he took it up before the end of the warning
            } else if (!b.dead && !allied(t, challenged[t]) && tilesBetween(t, challenged[t]) < ENCOUNTER_TILES * 1.5) {
                declareAttack(t, challenged[t], "En garde!");
            } else {
                if (challenged[t] == Unit.TEAM_PLAYER && !b.dead) {
                    b.say("Another time, then.");
                    w.event(b.name + "'s challenge is over: you did not come", ALLY);
                }
                challenged[t] = -1;
            }
        }
        if (challenged[t] >= 0 && challengeAt[t] == 0 && !hostile(t, challenged[t])) {
            challenged[t] = -1;
        }
    }

    /** A war of side a's own, not one it only shares with an ally: two allies would keep each other's war going for good. */
    private boolean ownWar(int a, int x) {
        return hostile(a, x) && (hostileUntil[a][x] - w.time > SHARED_SECONDS || grudge[a][x] || grudge[x][a]);
    }

    /** Allies and hired swords share their enemies (a kind ally only defends itself). */
    private void shareEnemies(int t) {
        for (int f = 0; f < TEAMS; f++) {
            if (f == t || !allied(t, f)) {
                continue;
            }
            for (int x = 0; x < TEAMS; x++) {
                if (x != t && x != f && ownWar(f, x) && !allied(t, x) && side(x) && mayAttack(t, x)) {
                    setHostile(t, x, SHARED_SECONDS);
                }
            }
        }
    }

    /** The rivals the player's order is about, as a bit mask: every one close to him that is not his ally. */
    private int closeRivals() {
        int close = 0;
        for (BotShaman b : w.bots) {
            if (!b.dead && b.unit != null && !allied(b.team, Unit.TEAM_PLAYER) && tilesBetween(b.team, Unit.TEAM_PLAYER) < ORDER_TILES) {
                close |= 1 << b.team;
            }
        }
        return close;
    }

    /** True for the player's side and the bots' sides. */
    private boolean side(int t) {
        return t == Unit.TEAM_PLAYER || w.botOfTeam(t) != null;
    }

    /** What bot b does about each side close to it, by its personality. */
    private void decide(BotShaman b) {
        int t = b.team;
        if (sworn(Unit.TEAM_PLAYER)) {
            huntThePlayer(b);
        }
        double mine = power(t);
        for (int o = 0; o < TEAMS; o++) {
            if (o == t || !side(o) || power(o) <= 0 || tilesBetween(t, o) > ENCOUNTER_TILES) {
                continue;
            }
            if (difficulty.rivalsUnited() && o != Unit.TEAM_PLAYER) {
                if (!allied(t, o)) {
                    ally(t, o, ALLIANCE_SECONDS);
                }
                allyUntil[t][o] = allyUntil[o][t] = w.time + ALLIANCE_SECONDS;      // together, it goes on without a word
                continue;
            }
            // Gold talks at any time: a rich bot at war hires a mercenary close by, or outbids its employer
            hireOrOutbid(b, w.botOfTeam(o));
            if (nextMove[t][o] > w.time) {
                continue;
            }
            switch (b.personality) {
                case TRAITOR -> traitorMeets(b, o, mine, power(o));
                case HONORABLE -> honorableMeets(b, o, mine, power(o));
                case KIND -> {
                    nextMove[t][o] = w.time + 240;
                    if (!allied(t, o) && !hostile(t, o) && !avoids(t, o)) {
                        offer(b, o, "Hello, friend! Allies?");
                    }
                }
                case MERCENARY -> {
                    nextMove[t][o] = w.time + 120;
                    if (employer(t) < 0 && o == Unit.TEAM_PLAYER && !difficulty.rivalsUnited()) {
                        b.say("Need a sword? " + hirePrice(b) + " gold.");
                    }
                }
                case VENGEFUL -> nextMove[t][o] = w.time + 60;
            }
        }
    }

    /** Abomination: he is its enemy everywhere, and seen by it, its prey. */
    private void huntThePlayer(BotShaman b) {
        int t = b.team, him = Unit.TEAM_PLAYER;
        boolean seen = armed(b) && tilesBetween(t, him) <= ENCOUNTER_TILES;
        if (seen && nextMove[t][him] <= w.time) {
            nextMove[t][him] = w.time + 240;
            declareAttack(t, him, "There you are!");
        }
        setHostile(t, him, seen ? ATTACK_SECONDS : 2 * DECIDE_SECONDS);
    }

    /** A shaman with no army starts no fight: a level-1 duel only throws away both starts. */
    private static boolean armed(BotShaman b) {
        return b.armySize() > 0;
    }

    private void traitorMeets(BotShaman b, int o, double mine, double theirs) {
        int t = b.team;
        if (allied(t, o)) {
            if (armed(b) && mine > theirs * 1.5) {
                nextMove[t][o] = w.time + 60;
                declareAttack(t, o, "Nothing personal.");
                if (o == Unit.TEAM_PLAYER && !allied(t, o)) {
                    Achievements.unlock(w, Achievements.Id.BETRAYED);
                }
            }
        } else if (hostile(t, o)) {
            return;
        } else if (armed(b) && (theirs < mine * 0.9 || shamanHp(o) < 0.4)) {
            nextMove[t][o] = w.time + 60;
            declareAttack(t, o, shamanHp(o) < 0.4 ? "You look tired..." : "You look weak...");
        } else if (mine < theirs * 0.5) {
            nextMove[t][o] = w.time + 120;
            offer(b, o, "Friends? For now...");
        }
    }

    private void honorableMeets(BotShaman b, int o, double mine, double theirs) {
        int t = b.team;
        BotShaman ob = w.botOfTeam(o);
        boolean neutral = !allied(t, o) && !hostile(t, o);
        if (armed(b) && neutral && mayAttack(t, o) && challenged[t] < 0 && level(o) >= b.level && (ob == null || ob.personality != Personality.KIND)
                && mine >= theirs * 0.7 && Math.random() < 0.5) {
            nextMove[t][o] = w.time + 180;
            challenged[t] = o;
            challengeAt[t] = w.time + (o == Unit.TEAM_PLAYER ? PLAYER_WARNING_SECONDS : WARNING_SECONDS);
            b.say("I challenge you, " + shortName(o) + "!");
            System.out.printf("[BOT] %s challenges %s%n", b.name, name(o));
            if (o == Unit.TEAM_PLAYER) {
                w.event(b.name + " challenges you! " + (int) PLAYER_WARNING_SECONDS + " s to get ready", DANGER);
            }
        } else if (neutral && (ob == null || ob.personality != Personality.TRAITOR) && refuseUntil[t][o] <= w.time) {
            nextMove[t][o] = w.time + 180;
            if (Math.random() < 0.3) {
                offer(b, o, "Shall we stand together?");
            }
        } else {
            nextMove[t][o] = w.time + 60;
        }
    }

    /** Bot b, at war, hires mercenary bot ob close by (or outbids its employer, an enemy of b) when it can afford it. */
    private void hireOrOutbid(BotShaman b, BotShaman ob) {
        int t = b.team;
        if (ob == null || ob.dead || ob.personality != Personality.MERCENARY || b.personality == Personality.KIND) {
            return;
        }
        int o = ob.team;
        int boss = employer(o);
        boolean atWar = false;
        for (int x = 0; x < TEAMS; x++) {
            atWar |= x != o && hostile(t, x) && side(x);
        }
        double price = Math.max(hirePrice(ob), boss >= 0 ? hirePaid[o] * 1.5 : 0);
        if (atWar && boss != t && b.gold >= price * 1.2 && (boss < 0 || hostile(t, boss))) {
            if (boss >= 0) {
                ob.say("Better offer. Sorry, " + shortName(boss) + ".");
                breakAlliance(o, boss);
            }
            b.gold -= price;
            hire(o, t, price);
        }
    }

    /** Bot b offers an alliance to side o: a bot answers at once, the player in the talk panel. */
    private void offer(BotShaman b, int o, String line) {
        if (refuseUntil[b.team][o] > w.time) {
            return;
        }
        if (o == Unit.TEAM_PLAYER) {
            if (difficulty.rivalsUnited()) {
                return;
            }
            offerUntil[b.team] = w.time + 30;
            b.say(line + " [" + w.host.input.name(Action.TALK) + "]");
            System.out.printf("[BOT] %s offers the player an alliance%n", b.name);
            return;
        }
        BotShaman other = w.botOfTeam(o);
        b.say(line);
        if (other != null && accepts(other, b.team)) {
            ally(b.team, o, ALLIANCE_SECONDS);
            other.say("Agreed.");
        } else if (other != null) {
            other.say("No.");
            refuseUntil[b.team][o] = w.time + 180;
        }
    }

    /** Whether bot b accepts an alliance with side o. */
    public boolean accepts(BotShaman b, int o) {
        int t = b.team;
        if (o == Unit.TEAM_PLAYER && difficulty != Difficulty.NORMAL) {
            return difficulty == Difficulty.EASY;
        }
        if (hostile(t, o) || refuseUntil[t][o] > w.time || avoids(t, o)) {
            return false;
        }
        BotShaman ob = w.botOfTeam(o);
        return switch (b.personality) {
            case KIND -> true;
            case HONORABLE -> challenged[t] != o && (ob == null || ob.personality != Personality.TRAITOR);
            case TRAITOR -> power(t) < power(o);
            case VENGEFUL -> !grudge[t][o] && Math.random() < 0.6;
            case MERCENARY -> false;
        };
    }

    private void hire(int merc, int by, double gold) {
        huntOrder[merc] = -1;
        hiredBy[merc] = by;
        hiredUntil[merc] = w.time + HIRE_SECONDS;
        hirePaid[merc] = gold;
        if (by == Unit.TEAM_PLAYER) {
            Achievements.unlock(w, Achievements.Id.HIRED);
        }
        makePeace(merc, by);
        allyUntil[merc][by] = allyUntil[by][merc] = hiredUntil[merc];
        System.out.printf(Locale.ROOT, "[BOT] %s hires %s for %.0f gold%n", name(by), name(merc), gold);
        w.event(by == Unit.TEAM_PLAYER ? name(merc) + " works for you for 5 minutes"
                : name(by) + " hired " + name(merc), by == Unit.TEAM_PLAYER ? ALLY : NEWS);
    }

    // ------------------------------------------------------------------ the player's talk panel

    /** The player asks bot b for an alliance (or accepts its offer): its answer. */
    public String playerOffersAlliance(BotShaman b) {
        int t = b.team;
        if (allied(t, Unit.TEAM_PLAYER)) {
            return "We are already allies.";
        }
        if (offersAlliance(t) || accepts(b, Unit.TEAM_PLAYER)) {
            ally(t, Unit.TEAM_PLAYER, ALLIANCE_SECONDS);
            return switch (b.personality) {
                case KIND -> "Gladly, friend!";
                case HONORABLE -> "You have my word.";
                case TRAITOR -> "Of course... friend.";
                default -> "Agreed. For now.";
            };
        }
        refuseUntil[t][Unit.TEAM_PLAYER] = Math.max(refuseUntil[t][Unit.TEAM_PLAYER], w.time + 30);
        if (difficulty.rivalsUnited()) {
            return "We stand together, against you.";
        }
        return switch (b.personality) {
            case MERCENARY -> "I don't do favours. Hire me.";
            case KIND -> "Stay away from me!";
            case HONORABLE -> hostile(t, Unit.TEAM_PLAYER) || refuseUntil[t][Unit.TEAM_PLAYER] > w.time ? "You have no honour." : "No.";
            case TRAITOR -> "Why would I need you?";
            case VENGEFUL -> grudge[t][Unit.TEAM_PLAYER] ? "Never. You will pay." : "Not today.";
        };
    }

    /** The player hires mercenary bot b to guard him: its answer (the gold is paid on success). */
    public String playerHires(BotShaman b) {
        return playerHires(b, -1);
    }

    /**
     * The player hires mercenary bot b, to guard him (target -1) or to hunt rival side target across the map for the 5 minutes:
     * it takes that job only against a shaman weaker than itself.
     */
    public String playerHires(BotShaman b, int target) {
        int t = b.team;
        if (b.personality != Personality.MERCENARY) {
            return "I'm not for sale.";
        }
        if (difficulty.rivalsUnited()) {
            return "Not to you. Not for any price.";
        }
        BotShaman tb = target >= 0 ? w.botOfTeam(target) : null;
        if (target >= 0 && (tb == null || tb.dead || target == t)) {
            return "Nobody to hunt there.";
        }
        if (tb != null && power(target) >= power(t)) {
            return tb.name + "? Too strong for me. Pick someone weaker.";
        }
        if (employer(t) == Unit.TEAM_PLAYER) {
            return "You already pay me.";
        }
        if (hostile(t, Unit.TEAM_PLAYER) && employer(t) < 0) {
            return "Not after what you did.";
        }
        int boss = employer(t);
        double price = Math.max(hirePrice(b), boss >= 0 ? hirePaid[t] * 1.5 : 0);
        SaveData save = SaveData.get();
        if (save.gold < price) {
            return "Come back with " + (int) Math.ceil(price) + " gold.";
        }
        save.gold -= price;
        if (boss >= 0) {
            breakAlliance(t, boss);
        }
        hire(t, Unit.TEAM_PLAYER, price);
        if (tb != null) {
            huntOrder[t] = target;
            declareAttack(t, target, "On my way, " + shortName(target) + ".");
            System.out.printf("[BOT] %s hunts %s for the player%n", b.name, tb.name);
            w.event(b.name + " hunts " + tb.name + " for you", ALLY);
            return "Consider " + tb.name + " done. Five minutes.";
        }
        return "Deal. Five minutes.";
    }

    public String playerEndsAlliance(BotShaman b) {
        int t = b.team;
        if (!allied(t, Unit.TEAM_PLAYER)) {
            return "We were not allies.";
        }
        breakAlliance(t, Unit.TEAM_PLAYER);
        refuseUntil[t][Unit.TEAM_PLAYER] = w.time + 120;
        return b.personality == Personality.KIND ? "Oh... farewell then." : "As you wish.";
    }

    /** The player challenges (or attacks) bot b: the fight starts at once; its answer. */
    public String playerChallenges(BotShaman b) {
        int t = b.team;
        String reply = switch (b.personality) {
            case HONORABLE -> "I accept. Fight well!";
            case KIND -> "Please, no!";
            case TRAITOR -> power(t) >= power(Unit.TEAM_PLAYER) ? "Your funeral." : "Another time...";
            case VENGEFUL -> "You'll regret this.";
            case MERCENARY -> "Free fights cost extra.";
        };
        if (b.personality == Personality.HONORABLE) {
            challenged[t] = Unit.TEAM_PLAYER;
        }
        w.attackRivals = true;     // a challenge is an order to fight
        declareAttack(Unit.TEAM_PLAYER, t, null);
        return reply;
    }

    // ------------------------------------------------------------------ names

    public String name(int team) {
        if (team == Unit.TEAM_PLAYER) {
            return "the player";
        }
        BotShaman b = w.botOfTeam(team);
        return b != null ? b.name : "team " + team;
    }

    private String shortName(int team) {
        return team == Unit.TEAM_PLAYER ? "shaman" : name(team);
    }

    /** The relation of bot side t with the player, in a word (talk panel, debug, leaderboard). */
    public String relationWithPlayer(int t) {
        if (employer(t) == Unit.TEAM_PLAYER) {
            return "hired (" + (int) (hiredUntil[t] - w.time) + " s)";
        }
        if (allied(t, Unit.TEAM_PLAYER)) {
            return "ally (" + (int) allianceLeft(t, Unit.TEAM_PLAYER) + " s)";
        }
        if (grudge[t][Unit.TEAM_PLAYER]) {
            return "grudge";
        }
        if (hostile(t, Unit.TEAM_PLAYER)) {
            return "hostile";
        }
        if (avoids(t, Unit.TEAM_PLAYER)) {
            return "avoids you";
        }
        if (challenged[t] == Unit.TEAM_PLAYER) {
            return "challenging you";
        }
        return offersAlliance(t) ? "offers an alliance" : "neutral";
    }

    /**
     * The side bot b wants to fight now (its brain goes after its shaman), or -1: a declared attack or challenge, a
     * grudge, or its employer's enemy.
     */
    public int huntTarget(BotShaman b) {
        int t = b.team, best = -1;
        double bestD = Double.MAX_VALUE;
        int job = huntJob(t);
        if (job >= 0 && hostile(t, job) && power(job) > 0) {
            return job;     // a contract: hunted across the whole map
        }
        for (int o = 0; o < TEAMS; o++) {
            if (o == t || !side(o) || !hostile(t, o) || power(o) <= 0 || b.personality == Personality.KIND && !sworn(o)) {
                continue;
            }
            // Self-defence fights only last while the enemy is close; grudges and declared attacks go further
            boolean chase = grudge[t][o] || hostileUntil[t][o] - w.time > DEFEND_SECONDS;
            if (!dares(b, o)) {
                // With no army, or much weaker, it does not go after its enemy (it rebuilds first; it still defends itself
                // close by): a vengeful bot chased its foe alone for 20 minutes, beaten back again and again
                chase = false;
            }
            double d = tilesBetween(t, o);
            double reach = chase ? (grudge[t][o] ? 1e9 : ENCOUNTER_TILES * 2) : 10;
            if (d < reach && d < bestD) {
                bestD = d;
                best = o;
            }
        }
        return best;
    }

    /** The side kind bot b avoids now (its shaman within 20 tiles), or -1. */
    public int avoiding(BotShaman b) {
        for (int o = 0; o < TEAMS; o++) {
            if (o != b.team && avoids(b.team, o) && tilesBetween(b.team, o) < ENCOUNTER_TILES) {
                return o;
            }
        }
        return -1;
    }

    /** The side bot b follows (the player it is allied with or works for, within 40 tiles), or -1. */
    public int following(BotShaman b) {
        int t = b.team;
        if (allied(t, Unit.TEAM_PLAYER) && tilesBetween(t, Unit.TEAM_PLAYER) < 40) {
            return Unit.TEAM_PLAYER;
        }
        return -1;
    }
}
