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
        // Outmatched: what is close and hostile outweighs its army, so it falls back to its camp
        double mine = liveArmyPower(), threat = threatPower(w, u);
        if (threat > mine * 1.3 && threat > 0) {
            retreat(w, u, "retreating");
            useAbilities(w, u);
            return;
        }
        // An aggressive pack it cannot beat is close: it keeps away before the pack notices it (5 tiles)
        WildPack danger = dangerousPack(w, u, mine);
        if (danger != null && !armyEngaged()) {
            Unit l = danger.leader();
            double ax = u.x - l.x, ay = u.y - l.y, ad = Math.max(1, Math.hypot(ax, ay));
            setGoal(u.x + ax / ad * ts * 6, u.y + ay / ad * ts * 6, ts * 0.5, "avoiding " + danger.type.displayName);
            return;
        }
        useAbilities(w, u);
        // Already fighting near its shaman: stay in the fight
        Unit near = w.nearestVisibleIn(u, ts * 5, w.hostileMask(b.team), null, 0);
        if (near != null && armyEngaged()) {
            setGoal(near.x, near.y, b.army.minions.isEmpty() || u.hpRatio() > 0.7 ? u.reach : u.reach + ts * 3, "fighting");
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
                // The lair is empty here (bosses appear near the player): settle the fight like a far bot
                lairWait += THINK;
                if (lairWait > 6) {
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
        if (u.hpRatio() < (resting ? 0.9 : 0.65)) {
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
        if (prey != null) {
            Unit leader = prey.leader();
            setGoal(leader.x, leader.y, b.army.minions.isEmpty() ? u.reach : u.reach + ts * 2.5, "hunting " + prey.type.displayName);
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

    /** The pack worth the most that its army beats easily (at most 60% of its strength), nearest first. */
    private WildPack pickPrey(World w, Unit u) {
        double mine = liveArmyPower();
        // Alone, its shaman takes on small packs by itself (the way a new player starts)
        double limit = b.army.minions.isEmpty() && b.army.heroes.isEmpty() ? Army.power(u) * 0.7 * u.hpRatio() : mine * 0.6;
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
            for (WildPack q : w.packs) {
                Unit ql = q.leader();
                if (ql != null && (q == p || ql.distanceTo(l) < w.ts * 7)) {
                    for (Unit m : q.members) {
                        pp += m.dead ? 0 : Army.power(m);
                    }
                }
            }
            if (pp > limit) {
                continue;
            }
            double score = (pp + mine * 0.05) / (1 + d / (w.ts * 6));
            if (score > bestScore) {
                bestScore = score;
                best = p;
            }
        }
        return best;
    }

    /** The nearest aggressive pack within 9 tiles stronger than what its army beats safely, or null. */
    private WildPack dangerousPack(World w, Unit u, double mine) {
        double limit = b.army.minions.isEmpty() && b.army.heroes.isEmpty() ? Army.power(u) * 0.7 * u.hpRatio() : mine * 0.8;
        WildPack best = null;
        double bestD = w.ts * 9;
        for (WildPack p : w.packs) {
            Unit l = p.leader();
            if (l == null || !l.type.aggressive || p.returning) {
                continue;
            }
            double d = l.distanceTo(u);
            if (d >= bestD) {
                continue;
            }
            double pp = 0;
            for (Unit m : p.members) {
                pp += m.dead ? 0 : Army.power(m);
            }
            if (pp > limit) {
                best = p;
                bestD = d;
            }
        }
        return best;
    }

    /** Power of the hostile units close by: those already after its side count fully, the others by half. */
    private double threatPower(World w, Unit u) {
        w.grid.queryIn(u.x, u.y, w.ts * 6, w.hostileMask(b.team), scratch);
        double p = 0;
        for (Unit c : scratch) {
            if (c.dead) {
                continue;
            }
            boolean onUs = c.target != null && (c.target == u || c.target.bot == b);
            p += Army.power(c) * (onUs ? 1 : 0.5);
        }
        return p;
    }

    /** Away from the nearest threat, toward its camp when the camp is not behind the threat. */
    private void retreat(World w, Unit u, String what) {
        int ts = w.ts;
        if (!what.equals(b.goal) && !what.equals("resting") && w.time - lastCall > 20) {
            lastCall = w.time;
            b.say(what.equals("fleeing") ? "Help!" : "Fall back!");
        }
        Unit threat = w.nearestVisibleIn(u, ts * 9, w.hostileMask(b.team), null, 0);
        double[] camp = nearestCamp();
        double cx = camp[0] - u.x, cy = camp[1] - u.y, cd = Math.max(1, Math.hypot(cx, cy));
        if (threat == null) {
            setGoal(camp[0], camp[1], ts * 2, what);
            return;
        }
        double ax = u.x - threat.x, ay = u.y - threat.y, ad = Math.max(1, Math.hypot(ax, ay));
        ax /= ad;
        ay /= ad;
        if (cd < ts * 60 && (cx * ax + cy * ay) / cd > -0.2) {
            // The camp is roughly away from the threat: run there
            setGoal(camp[0], camp[1], ts * 2, what);
        } else {
            setGoal(u.x + ax * ts * 9, u.y + ay * ts * 9, ts * 0.5, what);
        }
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
    private double[] nearestCamp() {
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

    private boolean armyHurt() {
        int hurt = 0, n = 0;
        for (Unit m : b.army.minions) {
            n++;
            if (m.hpRatio() < 0.5) {
                hurt++;
            }
        }
        return n > 0 && hurt * 2 >= n;
    }

    private void setGoal(double x, double y, double range, String what) {
        goalX = x;
        goalY = y;
        goalRange = range;
        b.goal = what;
        step = null;
    }

    private void move(World w, Unit u, double dt) {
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
