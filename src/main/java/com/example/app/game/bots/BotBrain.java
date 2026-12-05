package com.example.app.game.bots;

import com.example.app.game.Abilities;
import com.example.app.game.AnimalType;
import com.example.app.game.Army;
import com.example.app.game.Unit;
import com.example.app.game.WildPack;
import com.example.app.game.World;
import com.example.app.world.WorldInfo;

import java.util.ArrayList;
import java.util.Arrays;

/**
 * The real-time player of a bot shaman (while it is near the player), grown out of the debug autopilot: every
 * {@link #THINK} seconds it picks a goal in this order:
 * <ol>
 *   <li>survive: drink a potion, or flee from what hits it when its health is low;</li>
 *   <li>camp: walk to its nearest camp (start or waystone) to buy ranks and deploy heroes;</li>
 *   <li>boss: walk to its zone boss's lair when its army is strong enough, and fight it;</li>
 *   <li>travel: through the gate of a beaten boss to the next zone;</li>
 *   <li>hunt: the best pack its army beats easily (path finding around lakes and cliffs);</li>
 *   <li>roam: a random spot of its zone.</li>
 * </ol>
 * Its shaman attacks the nearest enemy in reach like the player's, and it casts War Cry and Spirit Bolt when it
 * has them.
 */
public final class BotBrain {

    public static final double THINK = 0.4;
    /** It falls back when what is close and hostile has this fight ratio against its side (current health). */
    static final double RETREAT_RATIO = Double.parseDouble(System.getProperty("jn.retreatAt", "1.2"));
    /** It rests (out of reach, waiting for Rally) when its army falls under REST_BELOW of its health, until REST_UNTIL. */
    static final double REST_BELOW = Double.parseDouble(System.getProperty("jn.restBelow", "0.6")),
            REST_UNTIL = Double.parseDouble(System.getProperty("jn.restUntil", "0.75"));
    /**
     * Fights a live bot picks (4.11.0): their side at most this share of its own (Lanchester), about 23% of its
     * health lost. Live losses are real (creatures fall, the army heals only with Rally), so it picks easier fights
     * than the paper rule {@link BotShaman#FIGHT_RATIO}.
     */
    static double LIVE_FIGHT_RATIO = Double.parseDouble(System.getProperty("jn.liveRatio", "0.4"));
    private static final int NAV_R = 40, NAV_N = NAV_R * 2 + 1;

    private final BotShaman b;
    private final int[] navPrev = new int[NAV_N * NAV_N];
    private final int[] navQueue = new int[NAV_N * NAV_N];
    private double thinkTimer, lairWait, stuckTimer, lastX, lastY;
    /** Current goal point (world pixels) and how close to get; NaN when none. */
    public double goalX = Double.NaN, goalY;
    private double goalRange;
    private double[] step;
    private WildPack prey;
    private final ArrayList<Unit> scratch = new ArrayList<>();
    private double roamTimer;
    private boolean resting;
    private double lastCall = -99;
    private double traceT;

    BotBrain(BotShaman b) {
        this.b = b;
    }

    public void reset() {
        goalX = Double.NaN;
        prey = null;
        step = null;
        lairWait = 0;
    }

    public void update(double dt) {
        Unit u = b.unit;
        if (u == null || u.dead) {
            return;
        }
        World w = b.w;
        // Auto attack: the nearest enemy in reach, like the player's shaman
        Unit t = w.nearestVisibleIn(u, u.reach + w.ts * 1.2, w.hostileMask(b.team), null, 0);
        u.target = t != null && u.inReach(t) ? t : null;
        if (u.target != null) {
            u.facingLeft = u.target.x < u.x;
        }
        thinkTimer -= dt;
        if (thinkTimer <= 0) {
            thinkTimer = THINK;
            think(w, u);
        }
        move(w, u, dt);
    }

    private void think(World w, Unit u) {
        int ts = w.ts;
        if (Integer.getInteger("jn.botTrace", -1) == b.index && ((traceT -= THINK) <= 0 || u.hpRatio() < 0.6)) { // test log: -Djn.botTrace=<bot index>, every second (every thought under 60% health)
            traceT = 1;
            Unit tn = w.nearestVisibleIn(u, ts * 12, w.hostileMask(b.team), null, 0);
            System.out.printf(java.util.Locale.ROOT, "[TRACE] t=%.1f %s pos=%.1f,%.1f goal=%.1f,%.1f hp=%.2f army=%d ah=%.2f threat=%.2f near=%s@%.1f side=%.0fx%.0f%n", w.time, b.goal, u.x / ts, u.y / ts, goalX / ts, goalY / ts, u.hpRatio(),
                    b.army.minions.size(), armyHealth(), threatRatio(w, u), tn == null ? "-" : tn.type == null ? "shaman" : tn.type.id,
                    tn == null ? 0 : tn.distanceTo(u) / ts, b.side()[0], b.side()[1]);
        }
        // 1. Survive
        if (u.hpRatio() < 0.35) {
            if (b.potions > 0) {
                b.potions--;
                u.hp = Math.min(u.maxHp, u.hp + u.maxHp * 0.4);
                w.effects.ring(u.x, u.y, 4, ts * 1.2, new java.awt.Color(120, 255, 150), 0.4);
            } else {
                Unit threat = w.nearestVisibleIn(u, ts * 8, w.hostileMask(b.team), null, 0);
                if (threat != null) {
                    retreat(w, u, "fleeing");
                    useAbilities(w, u);
                    return;
                }
            }
        }
        // A kind bot keeps away from whoever attacked it
        Diplomacy dip = w.diplomacy;
        int avoid = dip.avoiding(b);
        if (avoid >= 0) {
            double[] p = dip.position(avoid);
            double ax = u.x - p[0], ay = u.y - p[1], ad = Math.max(1, Math.hypot(ax, ay));
            setGoal(u.x + ax / ad * ts * 8, u.y + ay / ad * ts * 8, ts * 0.5, "avoiding " + dip.name(avoid));
            useAbilities(w, u);
            return;
        }
        // Outmatched: what is close and hostile would beat it (4.11.0: the fight ratio, with a margin over the hunts
        // it picks so a hunt never turns into a retreat), so it falls back to its camp
        boolean alone = b.army.minions.isEmpty() && b.army.heroes.isEmpty();
        if (threatRatio(w, u) > RETREAT_RATIO) {
            retreat(w, u, "retreating");
            useAbilities(w, u);
            return;
        }
        // An aggressive pack it cannot beat is close: it keeps away before the pack notices it (5 tiles)
        WildPack danger = dangerousPack(w, u);
        if (danger != null && (alone || !armyEngaged())) {
            if (alone) {
                // Alone it runs for its camp (roaming packs keep out of the camp area) and dashes when caught
                retreat(w, u, "avoiding " + danger.type.displayName);
                return;
            }
            double[] e = escapePoint(w, u);
            setGoal(e[0], e[1], ts * 0.5, "avoiding " + danger.type.displayName);
            return;
        }
        useAbilities(w, u);
        // Already fighting near its shaman: stay in the fight
        Unit near = w.nearestVisibleIn(u, ts * 5, w.hostileMask(b.team), null, 0);
        if (near != null && armyEngaged()) {
            // With an army its shaman stays behind it (the way a player plays); alone it fights in reach
            setGoal(near.x, near.y, alone ? u.reach : u.reach + ts * (u.hpRatio() > 0.7 ? 2.5 : 4), "fighting");
            return;
        }
        // A rival shaman it attacks, challenged, holds a grudge against, or its employer's enemy: after its shaman
        int foe = dip.huntTarget(b);
        Unit foeUnit = foe >= 0 ? dip.shamanUnit(foe) : null;
        if (foeUnit != null && foeUnit.distanceTo(u) < ts * 40) {
            setGoal(foeUnit.x, foeUnit.y, u.reach * 0.9, "attacking " + dip.name(foe));
            return;
        }
        // An ally of the player stays close to him and fights at his side
        int lead = dip.following(b);
        Unit ally = lead >= 0 ? dip.shamanUnit(lead) : null;
        if (ally != null) {
            Unit foeNear = w.nearestVisibleIn(ally, ts * 7, w.hostileMask(b.team), null, 0);
            if (foeNear != null) {
                setGoal(foeNear.x, foeNear.y, u.reach, "helping " + dip.name(lead));
                return;
            }
            if (ally.distanceTo(u) > ts * 5) {
                setGoal(ally.x, ally.y, ts * 3, "following " + dip.name(lead));
                return;
            }
        }
        // 2. Camp: ranks to buy or heroes to deploy
        if (b.canBuy() || b.heroesToDeploy()) {
            double[] camp = nearestCamp();
            if (camp != null && Math.hypot(camp[0] - u.x, camp[1] - u.y) < ts * 70) {
                if (Math.hypot(camp[0] - u.x, camp[1] - u.y) < ts * 3) {
                    b.buyUpgrades();
                    b.deployHeroes();
                } else {
                    setGoal(camp[0], camp[1], ts * 2, "going to its camp");
                    return;
                }
            }
        }
        // 3. Boss
        int z = b.zone;
        WorldInfo info = b.adv.info();
        if (b.bossReady() && z < info.boss.length && info.boss[z] != null) {
            double lx = (info.boss[z][0] + 0.5) * ts, ly = (info.boss[z][1] + 0.5) * ts;
            Unit boss = bossNear(w, lx, ly);
            if (boss != null) {
                setGoal(boss.x, boss.y, u.reach, "fighting " + boss.type.displayName);
                return;
            }
            if (Math.hypot(lx - u.x, ly - u.y) < ts * 8) {
                // The lair stays empty (a boss appears near a simulation centre, so this is rare since 4.11.0): settle it on paper
                lairWait += THINK;
                if (lairWait > 20) {
                    lairWait = 0;
                    b.farBossFight(z);
                    return;
                }
            }
            setGoal(lx, ly + ts * 3, ts * 2, "going to the boss of zone " + (z + 1));
            return;
        }
        // 4. Travel to the next zone
        if (b.wantsNextZone()) {
            int[] e = b.adv.entrance(z + 1);
            if (e != null) {
                setGoal((e[0] + 0.5) * ts, (e[1] + 0.8) * ts, ts * 2, "travelling to zone " + (z + 2));
                return;
            }
        }
        // Rest: the shaman heals out of combat, so it waits before the next hunt
        // (4.11.0) also while its army is worn: it waits for Rally before the next hunt, as a player does
        double ah = armyHealth();
        if (u.hpRatio() < (resting ? 0.8 : 0.45) || ah < (resting ? REST_UNTIL : REST_BELOW)) {
            resting = true;
            Unit r = w.nearestVisibleIn(u, ts * 9, w.hostileMask(b.team), null, 0);
            if (r != null) {
                retreat(w, u, "resting");
            } else {
                goalX = Double.NaN;
                b.goal = "resting";
            }
            return;
        }
        resting = false;
        // 5. Hunt
        if (prey == null || prey.isEmpty() || prey.leader() == null || !w.packs.contains(prey)) {
            prey = pickPrey(w, u);
        }
        // Species live along the zone's road, the weakest at its entrance: like a player it walks on to the grounds of
        // the strongest species it beats (the paper rule) when what is around is much weaker (4.11.0)
        AnimalType want = b.farmSpecies(z, LIVE_FIGHT_RATIO);
        int[] grounds = want != null ? b.adv.groundsOf(want, z) : null;
        double gx = grounds != null ? (grounds[0] + 0.5) * ts : u.x, gy = grounds != null ? (grounds[1] + 0.8) * ts : u.y;
        boolean farFromGrounds = Math.hypot(gx - u.x, gy - u.y) > ts * 15;
        if (prey != null && !(farFromGrounds && prey.type.rung < want.rung - 1.5)) {
            Unit leader = prey.leader();
            setGoal(leader.x, leader.y, b.army.minions.isEmpty() ? u.reach : u.reach + ts * 3.5, "hunting " + prey.type.displayName);
            return;
        }
        if (farFromGrounds) {
            setGoal(gx, gy, ts * 4, "heading to the " + want.displayName + " grounds");
            return;
        }
        // 6. Roam
        roamTimer -= THINK;
        if (Double.isNaN(goalX) || roamTimer <= 0 || Math.hypot(goalX - u.x, goalY - u.y) < ts) {
            roamTimer = 8;
            double a = Math.random() * Math.PI * 2, r = ts * (6 + Math.random() * 10);
            double ox = u.x, oy = u.y;
            if (b.army.minions.isEmpty()) {
                // No army yet: it stays around its camp, away from the dangerous packs
                double[] camp = nearestCamp();
                if (Math.hypot(camp[0] - u.x, camp[1] - u.y) > ts * 12) {
                    ox = camp[0];
                    oy = camp[1];
                    r = ts * 4;
                }
            }
            setGoal(ox + Math.cos(a) * r, oy + Math.sin(a) * r, ts, "roaming");
        }
    }

    private boolean armyEngaged() {
        for (Unit m : b.army.minions) {
            if (m.target != null && !m.target.dead) {
                return true;
            }
        }
        for (Unit h : b.army.heroes) {
            if (h.target != null && !h.target.dead) {
                return true;
            }
        }
        return b.unit.target != null;
    }

    /**
     * The pack worth the most that it takes on, nearest first: the fight against it and the packs within 7 tiles of
     * it (they join in) has a ratio of at most {@link BotShaman#FIGHT_RATIO}, the paper rule (4.11.0).
     */
    private WildPack pickPrey(World w, Unit u) {
        double[] mine = b.side();
        WildPack best = null;
        double bestScore = 0;
        for (WildPack p : w.packs) {
            Unit l = p.leader();
            if (l == null || p.returning || !p.roams || l.boss) {
                continue;
            }
            double d = l.distanceTo(u);
            if (d > w.ts * 28) {
                continue;
            }
            double pp = 0;
            foes.reset();
            for (WildPack q : w.packs) {
                Unit ql = q.leader();
                if (ql != null && (q == p || ql.distanceTo(l) < w.ts * 7)) {
                    for (Unit m : q.members) {
                        if (!m.dead) {
                            foes.add(m, 1);
                            pp += Army.power(m);
                        }
                    }
                }
            }
            if (foes.ratio(mine, u) > LIVE_FIGHT_RATIO) {
                continue;
            }
            double score = (pp + 1) / (1 + d / (w.ts * 6));
            if (score > bestScore) {
                bestScore = score;
                best = p;
            }
        }
        return best;
    }

    /** The nearest aggressive pack about to notice it (6.5 tiles) or chasing it (12), that it would not beat, or null. */
    private WildPack dangerousPack(World w, Unit u) {
        double[] mine = b.side();
        WildPack best = null;
        double bestD = Double.MAX_VALUE;
        for (WildPack p : w.packs) {
            Unit l = p.leader();
            if (l == null || !l.type.aggressive || p.returning) {
                continue;
            }
            // 4.11.0: it was any such pack within 9 tiles, and a lone shaman did nothing but avoid rats
            double d = l.distanceTo(u);
            boolean chasing = p.aggro && p.angryAtPlayer && l.target != null && (l.target == u || l.target.bot == b);
            if (d >= bestD || (d > w.ts * 6.5 && !(chasing && d < w.ts * 12))) {
                continue;
            }
            foes.reset();
            for (Unit m : p.members) {
                if (!m.dead) {
                    foes.add(m, 1);
                }
            }
            if (foes.ratio(mine, u) > 1) {
                best = p;
                bestD = d;
            }
        }
        return best;
    }

    /** Fight ratio against the hostile units within 6 tiles: those already after its side count fully, the others by half. */
    double threatRatio(World w, Unit u) {
        w.grid.queryIn(u.x, u.y, w.ts * 6, w.hostileMask(b.team), scratch);
        foes.reset();
        for (Unit c : scratch) {
            if (!c.dead) {
                foes.add(c, c.target != null && (c.target == u || c.target.bot == b) ? 1 : 0.5);
            }
        }
        return foes.hp <= 0 ? 0 : foes.ratio(b.side(), u);
    }

    /** Share of a melee pack's damage that reaches a lone shaman kiting it (only the front creature, now and then). */
    static final double KITE_SHARE = 0.4;
    private final Foes foes = new Foes();

    /**
     * The enemy side of a fight (4.11.0): total health and damage per second, and whether a lone shaman can kite all
     * of it. A shaman alone backs away from creatures slower than it is (melee and flyers, no bosses, no ranged or
     * healers): only the front one bites, so the pack's damage counts as {@link #KITE_SHARE} of its strongest
     * member's. That is how a player kills rats with no army; without it a lone bot fled from every rat pack.
     */
    private final class Foes {
        double hp, dps, maxDps;
        boolean kiteable;

        void reset() {
            hp = dps = maxDps = 0;
            kiteable = true;
        }

        void add(Unit c, double k) {
            double d = c.dmg / c.atkInterval;
            hp += c.hp * k;
            dps += d * k;
            maxDps = Math.max(maxDps, d);
            int kind = c.type == null ? -1 : com.example.app.game.Behaviors.kindOf(c.type);
            if (c.type == null || c.boss || kind == com.example.app.game.Behaviors.RANGED || kind == com.example.app.game.Behaviors.HEALER
                    || kind == com.example.app.game.Behaviors.EXPLODER || c.speed >= b.unit.speed * 0.92) {
                kiteable = false;
            }
        }

        double ratio(double[] mine, Unit u) {
            boolean alone = b.army.minions.isEmpty() && b.army.heroes.isEmpty();
            double their = alone && kiteable && u.hpRatio() > 0.5 ? Math.min(dps, maxDps * KITE_SHARE) : dps;
            return BotShaman.fightRatio(mine[0], mine[1], hp, their);
        }
    }

    /** Away from the nearest threat, toward its camp when the camp is not behind the threat. */
    private void retreat(World w, Unit u, String what) {
        int ts = w.ts;
        if (!what.equals(b.goal) && !what.equals("resting") && w.time - lastCall > 20) {
            lastCall = w.time;
            b.say(what.equals("fleeing") ? "Help!" : "Fall back!");
        }
        Unit threat = w.nearestVisibleIn(u, ts * 9, w.hostileMask(b.team), null, 0);
        // Caught (something hostile within 2.5 tiles): it dashes away, like the player (4.11.0)
        if (threat != null && threat.distanceTo(u) < ts * 2.5 && b.dashCooldown <= 0) {
            b.dashTimer = 0.2;
            b.dashCooldown = World.DASH_COOLDOWN * (1 - 0.08 * b.rank(com.example.app.game.Upgrade.SWIFTNESS));
            w.effects.ring(u.x, u.y, 4, ts * 0.9, new java.awt.Color(200, 230, 255), 0.3);
        }
        if (threat == null) {
            double[] camp = nearestCamp();
            setGoal(camp[0], camp[1], ts * 2, what);
            return;
        }
        double[] e = escapePoint(w, u);
        setGoal(e[0], e[1], ts * 0.5, what);
    }

    private static final int ESCAPE_DIRS = 24;
    /** The direction it last ran away in (radians), kept while it stays good so it does not turn back and forth. */
    private double escapeAngle = Double.NaN;

    /**
     * Where to run (4.11.0): of 24 directions, the one with open ground ahead (up to 8 tiles, no wall), leading away
     * from every hostile unit within 10 tiles (the near ones and those chasing it count most), a little toward its
     * camp, and close to the way it was already running. Running from the nearest creature only pushed it into
     * walls and into the next pack.
     */
    private double[] escapePoint(World w, Unit u) {
        int ts = w.ts;
        var tm = w.gc.tileM;
        w.grid.queryIn(u.x, u.y, ts * 10, w.hostileMask(b.team), scratch);
        double[] camp = nearestCamp();
        double cx = camp[0] - u.x, cy = camp[1] - u.y, cd = Math.max(1, Math.hypot(cx, cy));
        double campPull = cd < ts * 4 ? 0 : cd < ts * 80 ? 0.6 : 0.2;
        double best = -Double.MAX_VALUE, bestA = 0, bestFree = 0;
        for (int k = 0; k < ESCAPE_DIRS; k++) {
            double a = k * Math.PI * 2 / ESCAPE_DIRS, dx = Math.cos(a), dy = Math.sin(a);
            // Open ground ahead: the centre line and both shoulders of its body
            double free = 0, side = u.radius * 0.9;
            for (double s = 0.5; s <= 8; s += 0.5) {
                double px = u.x + dx * s * ts, py = u.y + dy * s * ts - 2;
                if (tm.isSolidTile((int) (px / ts), (int) (py / ts))
                        || tm.isSolidTile((int) ((px - dy * side) / ts), (int) ((py + dx * side) / ts))
                        || tm.isSolidTile((int) ((px + dy * side) / ts), (int) ((py - dx * side) / ts))) {
                    break;
                }
                free = s;
            }
            double danger = 0;
            for (Unit c : scratch) {
                if (c.dead) {
                    continue;
                }
                double ex = c.x - u.x, ey = c.y - u.y, d = Math.max(ts * 0.3, Math.hypot(ex, ey));
                double toward = (dx * ex + dy * ey) / d;          // 1 = straight at it, -1 = straight away
                boolean after = c.target != null && (c.target == u || c.target.bot == b);
                boolean biter = after || (c.type != null && c.type.aggressive);
                double weight = (biter ? 1 : 0.25) * ts / d;
                double t = (toward + 1) / 2;
                danger += weight * t * t;
            }
            double score = Math.min(free, 6) * 0.5 - danger * 4 + campPull * (dx * cx + dy * cy) / cd;
            if (free < 1.5) {
                score -= 6;                                        // a wall right ahead: a dead end
            }
            if (!Double.isNaN(escapeAngle) && Math.cos(a - escapeAngle) > 0.9) {
                score += 0.8;
            }
            if (score > best) {
                best = score;
                bestA = a;
                bestFree = free;
            }
        }
        escapeAngle = bestA;
        double run = Math.max(1, Math.min(8, bestFree)) * ts;
        return new double[]{u.x + Math.cos(bestA) * run, u.y + Math.sin(bestA) * run};
    }

    private double liveArmyPower() {
        double p = Army.power(b.unit) * 0.5;
        for (Unit m : b.army.minions) {
            p += Army.power(m);
        }
        for (Unit h : b.army.heroes) {
            p += Army.power(h);
        }
        return p;
    }

    private Unit bossNear(World w, double lx, double ly) {
        w.grid.query(lx, ly, w.ts * 14, Unit.TEAM_WILD, scratch);
        for (Unit c : scratch) {
            if (c.boss && !c.dead && c.type == AnimalType.bossOfZone(b.zone)) {
                return c;
            }
        }
        return null;
    }

    /** Its start camp or the waystone camp of a zone whose boss it beat, the nearest one. */
    double[] nearestCamp() {
        World w = b.w;
        WorldInfo info = b.adv.info();
        double[] best = {(info.startCol + 0.5) * w.ts, (info.startRow + 0.9) * w.ts};
        double bestD = Math.hypot(best[0] - b.x, best[1] - b.y);
        for (int z = 1; z < info.zones; z++) {
            if (b.bossBeaten[z - 1] || z == b.homeZone) {
                int[] e = b.adv.entrance(z);
                if (e != null) {
                    double cx = (e[0] + 0.5) * w.ts, cy = (e[1] + 0.9) * w.ts, d = Math.hypot(cx - b.x, cy - b.y);
                    if (d < bestD) {
                        bestD = d;
                        best = new double[]{cx, cy};
                    }
                }
            }
        }
        return best;
    }

    private void useAbilities(World w, Unit u) {
        w.grid.queryIn(u.x, u.y, w.ts * 5, w.hostileMask(b.team), scratch);
        int enemies = scratch.size();
        boolean boss = false;
        for (Unit c : scratch) {
            boss |= c.boss;
        }
        if (b.rank(com.example.app.game.Upgrade.WAR_CRY) > 0 && b.abilityCooldown[Abilities.WAR_CRY] <= 0 && (enemies >= 4 || boss)) {
            b.abilityCooldown[Abilities.WAR_CRY] = Abilities.COOLDOWN[Abilities.WAR_CRY];
            w.abilities.cast(Abilities.WAR_CRY, u, b.army);
        }
        if (b.abilityCooldown[Abilities.RALLY] <= 0 && (u.hpRatio() < 0.5 || armyHurt())) {
            b.abilityCooldown[Abilities.RALLY] = Abilities.COOLDOWN[Abilities.RALLY];
            w.abilities.cast(Abilities.RALLY, u, b.army);
        }
        if (b.rank(com.example.app.game.Upgrade.SPIRIT_BOLT) > 0 && b.abilityCooldown[Abilities.SPIRIT_BOLT] <= 0) {
            w.grid.queryIn(u.x, u.y, Abilities.BOLT_RADIUS_TILES * w.ts, w.hostileMask(b.team), scratch);
            if (scratch.size() >= 3 || (boss && !scratch.isEmpty())) {
                b.abilityCooldown[Abilities.SPIRIT_BOLT] = Abilities.COOLDOWN[Abilities.SPIRIT_BOLT];
                w.abilities.cast(Abilities.SPIRIT_BOLT, u, b.army);
            }
        }
    }

    /** Health share of its creatures and heroes (1 with none). */
    private double armyHealth() {
        double hp = 0, max = 0;
        for (Unit m : b.army.minions) {
            hp += m.dead ? 0 : m.hp;
            max += m.dead ? 0 : m.maxHp;
        }
        for (Unit h : b.army.heroes) {
            hp += h.dead ? 0 : h.hp;
            max += h.dead ? 0 : h.maxHp;
        }
        return max <= 0 ? 1 : hp / max;
    }

    /** Rally heals the army a quarter: it casts it as soon as the army is below 85% (4.11.0, it was half under 50%). */
    private boolean armyHurt() {
        return armyHealth() < Math.max(0.85, REST_UNTIL + 0.05);
    }

    private void setGoal(double x, double y, double range, String what) {
        goalX = x;
        goalY = y;
        goalRange = range;
        b.goal = what;
        step = null;
    }

    /**
     * Kiting, the way a player fights a melee pack (4.11.0): while creatures close in on its shaman (within 2.5
     * tiles, not when it is running away), it backs off from their centre at the speed of the nearest one. That keeps
     * the nearest just inside its reach, so its auto attack keeps hitting while the rest of the pack strings out
     * behind and cannot reach it. Every frame (the brain only thinks every 0.4 s). True when it moved.
     * Only a lone shaman kites: with an army it stays behind its creatures and fights with them.
     */
    private boolean kite(World w, Unit u) {
        String g = b.goal;
        if (!b.army.minions.isEmpty() || !b.army.heroes.isEmpty()) {
            return false;
        }
        if (g.startsWith("fleeing") || g.startsWith("retreating") || g.startsWith("avoiding") || g.startsWith("going")
                || g.startsWith("travelling")) {
            return false;
        }
        int ts = w.ts;
        w.grid.queryIn(u.x, u.y, ts * 2.5, w.hostileMask(b.team), scratch);
        Unit near = null;
        double nd = Double.MAX_VALUE, cx = 0, cy = 0;
        int n = 0;
        for (Unit c : scratch) {
            int kind = com.example.app.game.Behaviors.kindOf(c.type);
            if (c.dead || c.boss || kind == com.example.app.game.Behaviors.RANGED || kind == com.example.app.game.Behaviors.HEALER) {
                continue;
            }
            n++;
            cx += c.x;
            cy += c.y;
            double d = c.distanceTo(u);
            if (d < nd) {
                nd = d;
                near = c;
            }
        }
        if (near == null) {
            return false;
        }
        cx /= n;
        cy /= n;
        double hold = u.reach + near.radius;
        if (nd > hold * 0.9) {
            // The nearest is at the edge of its reach: stand and hit (a step in when it drifts out of reach)
            if (nd > hold * 1.1) {
                u.moveToward(near.x, near.y);
            } else {
                u.stop();
            }
            return true;
        }
        // Too close: back off from the pack's centre at the nearest creature's speed
        double ax = u.x - cx, ay = u.y - cy, ad = Math.hypot(ax, ay);
        if (ad < 1) {
            ax = u.x - near.x;
            ay = u.y - near.y;
            ad = Math.max(1, Math.hypot(ax, ay));
        }
        double tx = u.x + ax / ad * ts * 2, ty = u.y + ay / ad * ts * 2;
        if (w.gc.tileM.isSolidTile((int) (tx / ts), (int) ((ty - 2) / ts))) {
            // A wall behind: slide along it (perpendicular, the side away from the nearest)
            double px = -ay / ad, py = ax / ad;
            if ((near.x - u.x) * px + (near.y - u.y) * py > 0) {
                px = -px;
                py = -py;
            }
            tx = u.x + px * ts * 2;
            ty = u.y + py * ts * 2;
        }
        u.moveToward(tx, ty);
        u.moveSpeedMul *= Math.min(1, Math.max(0.4, near.effectiveSpeed() / Math.max(1, u.speed)));
        return true;
    }

    private void move(World w, Unit u, double dt) {
        if (b.dashTimer > 0) {
            b.dashTimer -= dt;
            u.moveSpeedMul *= 3.2;
        } else if (kite(w, u)) {
            return;
        }
        if (Double.isNaN(goalX)) {
            u.stop();
            return;
        }
        double d = Math.hypot(goalX - u.x, goalY - u.y);
        if (d <= goalRange) {
            u.stop();
            return;
        }
        // Path finding around obstacles (recomputed with every thought or when the step is reached)
        if (step == null || Math.hypot(step[0] - u.x, step[1] - u.y) < w.ts * 0.4) {
            step = navStep(w, u, goalX, goalY);
        }
        u.moveToward(step[0], step[1]);
        // Stuck: walk sideways for a moment, then try again
        stuckTimer += dt;
        if (stuckTimer > 1.5) {
            if (Math.hypot(u.x - lastX, u.y - lastY) < w.ts * 0.5) {
                double a = Math.random() * Math.PI * 2;
                step = new double[]{u.x + Math.cos(a) * w.ts * 2, u.y + Math.sin(a) * w.ts * 2};
            }
            stuckTimer = 0;
            lastX = u.x;
            lastY = u.y;
        }
    }

    /** Next point (world pixels) on a walkable path toward (tx, ty), or toward the closest reachable point. */
    private double[] navStep(World w, Unit u, double tx, double ty) {
        int ts = w.ts;
        var tm = w.gc.tileM;
        int pc = (int) (u.x / ts), pr = (int) ((u.y - 2) / ts);
        int gx = Math.max(0, Math.min(NAV_N - 1, (int) (tx / ts) - pc + NAV_R));
        int gy = Math.max(0, Math.min(NAV_N - 1, (int) ((ty - 2) / ts) - pr + NAV_R));
        Arrays.fill(navPrev, -2);
        int start = NAV_R + NAV_R * NAV_N, goal = gx + gy * NAV_N;
        navPrev[start] = -1;
        int head = 0, tail = 0, best = start, bestD = Math.abs(gx - NAV_R) + Math.abs(gy - NAV_R);
        navQueue[tail++] = start;
        int[] ddx = {1, -1, 0, 0}, ddy = {0, 0, 1, -1};
        while (head < tail) {
            int cur = navQueue[head++];
            if (cur == goal) {
                best = goal;
                break;
            }
            int cx = cur % NAV_N, cy = cur / NAV_N;
            for (int k = 0; k < 4; k++) {
                int nx = cx + ddx[k], ny = cy + ddy[k];
                if (nx < 0 || ny < 0 || nx >= NAV_N || ny >= NAV_N) {
                    continue;
                }
                int idx = nx + ny * NAV_N;
                if (navPrev[idx] != -2 || tm.isSolidTile(pc + nx - NAV_R, pr + ny - NAV_R)) {
                    continue;
                }
                navPrev[idx] = cur;
                navQueue[tail++] = idx;
                int dd = Math.abs(nx - gx) + Math.abs(ny - gy);
                if (dd < bestD) {
                    bestD = dd;
                    best = idx;
                }
            }
        }
        int pick = best, count = 0;
        int[] chain = new int[4];
        for (int c = best; c >= 0; c = navPrev[c]) {
            chain[count % 4] = c;
            count++;
        }
        // The cell 3 steps after the start (or the goal when closer)
        pick = count <= 4 ? best : chain[(count - 4) % 4];
        if (pick == start) {
            return new double[]{tx, ty};
        }
        return new double[]{(pc + pick % NAV_N - NAV_R + 0.5) * ts, (pr + pick / NAV_N - NAV_R + 0.8) * ts};
    }
}
