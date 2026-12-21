package com.example.app.game.bots;

import com.example.app.core.Rgb;
import com.example.app.game.Abilities;
import com.example.app.game.AnimalType;
import com.example.app.game.Army;
import com.example.app.game.Progression;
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
     * Fights a live bot picks (4.11.0): their side at most this share of its own (Lanchester), about 37% of its
     * health lost. Live losses are real (creatures fall, the army heals only with Rally), so it picks easier fights
     * than the paper rule {@link BotShaman#FIGHT_RATIO} (4.11.1: 0.6, was 0.4: at 0.4 level-2 bots fought rats and
     * mice in 7 fights of 10 and never reached the sparrows and bees).
     */
    static double LIVE_FIGHT_RATIO = Double.parseDouble(System.getProperty("jn.liveRatio", "0.6"));
    /** Fights against a calm passive pack with no neighbour, its army healthy (4.11.1). */
    static double PASSIVE_FIGHT_RATIO = Double.parseDouble(System.getProperty("jn.passiveRatio", "0.65"));
    private static final int NAV_R = 40, NAV_N = NAV_R * 2 + 1;
    /**
     * 4.14.1: a goal further than ROAD_TILES is walked to along the zone's road (aiming ROAD_AHEAD tiles ahead on it)
     * when the road is at most ROAD_RATIO times the straight distance, or once it got no closer walking straight for
     * ROAD_STUCK seconds. Every far goal by road slowed zone 1 by 20 min (open ground: straight is shorter); never by
     * road, bots stood against the walls of zones 3 and 4; straight unless stuck, zone 3 cost a death more a bot.
     */
    static final double ROAD_TILES = Double.parseDouble(System.getProperty("jn.roadTiles", "20")), ROAD_AHEAD = 12,
            ROAD_STUCK = Double.parseDouble(System.getProperty("jn.roadStuck", "10")),
            ROAD_RATIO = Double.parseDouble(System.getProperty("jn.roadRatio", "1.3"));
    /** The far goal it is walking to, its best distance to it so far (px) and how long since it got a tile closer. */
    private double trackX = Double.NaN, trackY, trackBest, trackStuck, trackT;
    /** That goal is walked to by road from the start (the road is at most ROAD_RATIO times the straight way). */
    private boolean trackRoad;
    /** The goal it got stuck walking straight to: it takes the road to it (and near it) from then on. */
    private double roadGoalX = Double.NaN, roadGoalY;
    /**
     * 4.14.2: stuck on the road walk too (ROAD_STUCK seconds more), it searches a path to its goal over up to PATH_R
     * tiles around it and follows it: a bot 58 tiles off the road in a pocket of zone 3 stood 4 hours against a wall
     * (the road waypoint it aimed at was outside the 40-tile path search; its camp: 76 tiles straight, 310 by the way
     * out of the pocket, found with 80 tiles of margin, not 40). `jn.longPath=false` turns it off.
     */
    static final boolean LONG_PATH = Boolean.parseBoolean(System.getProperty("jn.longPath", "true"));
    /**
     * 4.18.1: elite spots stand 40-60 tiles off the road, past packs it keeps away from; this many stuck spells in a
     * row (10 s each, about a minute) on the way to one and it leaves that elite for SPOT_BLOCKED_WAIT seconds instead
     * of standing there (two bots of 48 stood 10-15 minutes that way).
     */
    static final int BLOCKED_SPELLS = 6;
    static final double SPOT_BLOCKED_WAIT = 300;
    private int blockedSpells;
    private double blockedX = Double.NaN, blockedY, blockedGoalX = Double.NaN, blockedGoalY;
    private static final int PATH_R = 200, PATH_MARGIN = 80, PATH_STILL = 6;
    /**
     * 4.20.21: no way found in that box, it searches again over the box around both plus this many tiles, however far:
     * the Goblin Chief stands behind a lake (71 tiles straight, the way round goes 160 tiles south first) and the bay
     * west of zone 2 lies 500 tiles from its camp. Bots stood on those shores for a third of their time in zone 2, and
     * none of the 192 in the tests before this fought the Goblin Chief.
     */
    private static final int PATH_WIDE = 300;
    /** Where it stood when its last ROAD_STUCK seconds without a gain began (stood still: within PATH_STILL tiles). */
    private double spellX, spellY;
    /** That path: tile col, row pairs from where it stood to its goal (or the closest point it could reach). */
    private int[] pathCells;
    private int pathIdx;
    private double pathGoalX = Double.NaN, pathGoalY;
    /**
     * 5.4.13 (GitHub #51): astray in a zone it has not earned, the point inside its own zone it walks back to (NaN: not
     * astray, or no way back found), and when it searches again (every BACK_SEARCH s, or once it is there).
     */
    private double backX = Double.NaN, backY, backAt;
    static final double BACK_SEARCH = 10;

    private final BotShaman b;
    private final int[] navPrev = new int[NAV_N * NAV_N];
    private final int[] navQueue = new int[NAV_N * NAV_N];
    private double thinkTimer, lairWait, stuckTimer, lastX, lastY;
    /** Current goal point (world pixels) and how close to get; NaN when none. */
    public double goalX = Double.NaN, goalY;
    private double goalRange;
    private double[] step;
    private WildPack prey;
    /** 5.4.18: the prey it stands by with no fight, since when. */
    private WildPack stallPrey;
    private double stallSince;
    private final ArrayList<Unit> scratch = new ArrayList<>();
    private double roamTimer, gatherTime, lastCampVisit;
    /** 4.20.62: when it set off to a flock (-1: not on the way), and when it may try again after giving up. */
    private double shopSince = -1, shopRetry;
    static final double SHOP_GIVE_UP = 300;
    /** 4.20.63: at an empty lair or altar it waits for a guard back within LAIR_WAIT s, gives up after LAIR_GIVE_UP s and
     * comes back LAIR_RETRY s later (never a fight on paper while live). */
    static final double LAIR_WAIT = 15, LAIR_GIVE_UP = 60, LAIR_RETRY = 120;
    /** Within this many tiles of the grounds of the species it wants, it hunts what is around (beyond: only what is worth it). */
    static final double GROUNDS_TILES = 15;
    /** It looks for packs within PREY_TILES, and keeps the one it goes for up to PREY_KEEP_TILES (4.20.64). */
    static final double PREY_TILES = 28, PREY_KEEP_TILES = 32;

    /** Waits at an empty lair; true (and logged) once it gives up. */
    private boolean lairCheck(BotShaman b, AnimalType guard) {
        lairWait += THINK;
        if (lairWait <= LAIR_GIVE_UP) {
            return false;
        }
        lairWait = 0;
        lairLog(b, guard, "not there after " + Math.round(LAIR_GIVE_UP) + " s, back in " + Math.round(LAIR_RETRY) + " s");
        return true;
    }

    private void lairLog(BotShaman b, AnimalType guard, String what) {
        System.out.printf("[BOT] %s at the lair of %s: %s%n", b.name, guard == null ? "?" : guard.displayName, what);
    }
    /** Its creatures and heroes at its last thought (4.11.1: a rival that wipes them out beats it). */
    private int lastArmy;
    private boolean resting;
    private double lastCall = -99;
    private double traceT;

    BotBrain(BotShaman b) {
        this.b = b;
    }

    public void reset() {
        goalX = Double.NaN;
        sacrifice = false;
        sacrificePack = null;
        noSacrificeUntil = b.w.time + BotShaman.RESPAWN_SECONDS + SACRIFICE_PAUSE;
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
        Unit t = w.nearestFoe(u, u.reach + w.ts * 1.2, w.hostileMask(b.team), null, 0);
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
        if (DODGE && !sacrifice) {
            dodge(w, u);
        }
    }

    // ------------------------------------------------------------------ dying to reach its camp (user's strategy)

    /**
     * Test switch (-Djn.dieToCamp=1): far from its camp with ranks to buy, it lets a strong pack kill its shaman instead
     * of walking back. Since 4.14.0 a death keeps its level: it costs its army (it comes back with a full one of the
     * zone before's strongest species) and the respawn wait (10 s), and it comes back at its waystone camp at once to buy.
     * 2 = only when its army is down to half its cap or less (a death costs it little).
     */
    static final int DIE_TO_CAMP = Integer.getInteger("jn.dieToCamp", 0);
    /** Packs looked at (tiles), the longest it may take to kill its shaman (s) and to get it done (s). */
    private static final double SACRIFICE_TILES = 25, SACRIFICE_KILL = 25, SACRIFICE_MAX = 90;
    /** Only for a camp this far (tiles), and not within SACRIFICE_PAUSE seconds of a death. */
    private static final double SACRIFICE_MIN_TILES = 60, SACRIFICE_PAUSE = 300;
    private double noSacrificeUntil;
    private boolean sacrifice;
    private double sacrificeT;
    private WildPack sacrificePack;
    public int sacrifices;

    /** Starts a sacrifice when it would come back at that camp and a pack close by can kill its shaman quickly. */
    private boolean startSacrifice(World w, Unit u, double[] camp) {
        // Not again right after coming back (15-45 tiles from the camp: it walks the rest), nor for a short trip
        if (w.time < noSacrificeUntil || camp[2] < SACRIFICE_MIN_TILES) {
            return false;
        }
        // It comes back 15-45 tiles from the waystone of its furthest zone (BotShaman.spawnSpot): that one must be this camp
        // 4.14.1: past zone 1 only, where it comes back with a full army (in zone 1 a death left 2 companions: zone 1
        // took 63 minutes, 47 without sacrifices)
        int fz = b.furthestWaystone();
        if (fz < 1) {
            return false;
        }
        int[] e = b.adv.entrance(fz);
        if (e == null ||Math.hypot((e[0] + 0.5) * w.ts - camp[0], (e[1] + 0.9) * w.ts - camp[1]) > w.ts * 6) {
            return false;
        }
        if (DIE_TO_CAMP == 2 && b.army.minions.size() > b.armyCap() / 2) {
            return false;
        }
        WildPack p = killerPack(w, u);
        if (p == null) {
            return false;
        }
        sacrifice = true;
        sacrificeT = w.time;
        sacrificePack = p;
        sacrifices++;
        if (FIGHT_LOG) {
            System.out.printf(java.util.Locale.ROOT, "[SACRIFICE] %s t=%.0f lv=%d army=%d camp=%.0f tiles pack=%s x%d%n", b.name, w.time,
                    b.level, b.army.minions.size(), camp[2], p.type.id, p.members.size());
        }
        return sacrificeStep(w, u);
    }

    /** Walks its shaman into the pack (no dodging, kiting, stepping back or potion); gives up after SACRIFICE_MAX. */
    private boolean sacrificeStep(World w, Unit u) {
        if (w.time - sacrificeT > SACRIFICE_MAX || !(b.canBuy() || b.heroesToDeploy())) {
            sacrifice = false;
            sacrificePack = null;
            return false;
        }
        Unit target = nearestMember(sacrificePack, u);
        if (target == null) {
            sacrificePack = killerPack(w, u);
            target = nearestMember(sacrificePack, u);
        }
        if (target == null) {
            sacrifice = false;
            return false;
        }
        avoidCount = 0;
        setGoal(target.x, target.y, 0, "dying to reach its camp");
        return true;
    }

    private static Unit nearestMember(WildPack p, Unit u) {
        Unit best = null;
        if (p != null) {
            for (Unit m : p.members) {
                if (!m.dead && (best == null || m.distanceTo(u) < best.distanceTo(u))) {
                    best = m;
                }
            }
        }
        return best;
    }

    /** The pack within SACRIFICE_TILES that kills its shaman fastest, if within SACRIFICE_KILL seconds (no boss). */
    private WildPack killerPack(World w, Unit u) {
        WildPack best = null;
        double bestDps = u.hp / SACRIFICE_KILL;
        for (WildPack p : w.packs) {
            Unit l = p.leader();
            if (l == null || l.boss || p.returning || l.distanceTo(u) > w.ts * SACRIFICE_TILES) {
                continue;
            }
            double dps = 0;
            for (Unit m : p.members) {
                if (!m.dead) {
                    dps += m.effectiveDamage() / m.atkInterval;
                }
            }
            if (dps > bestDps) {
                bestDps = dps;
                best = p;
            }
        }
        return best;
    }

    /**
     * Test switches (goal 2): a camp trip for ranks from within this many tiles, or from anywhere this long after the last
     * (12 minutes since 4.20.21, was 4: the camp is up to 1,100 tiles from the far end of zone 2, 8 minutes there and back).
     */
    static final double CAMP_TILES = Double.parseDouble(System.getProperty("jn.campTiles", "70"));
    static final double CAMP_EVERY = Double.parseDouble(System.getProperty("jn.campEvery", "720"));

    // ------------------------------------------------------------------ dodging shots (4.14.0)

    /** Its shaman steps aside from foe shots, which fly straight since 4.14.0 (-Djn.dodge=false to test without). */
    static final boolean DODGE = !"false".equals(System.getProperty("jn.dodge"));
    /** Shots looked at: within this many tiles, and their course over the next DODGE_HORIZON seconds. */
    private static final double DODGE_TILES = 7, DODGE_HORIZON = 0.9;
    /** Extra room kept from a shot's path, in tiles. */
    private static final double DODGE_MARGIN = 0.25;
    private static final int DODGE_DIRS = 16;
    private final ArrayList<com.example.app.game.Projectile> shots = new ArrayList<>();
    public int dodges;

    /**
     * When a foe shot would hit its shaman on its way this frame, it takes the way (16 directions at full speed, or
     * standing still) that the fewest shots would hit, the closest to its way on a tie. Shots fly straight: their course
     * and its shaman's are straight lines over the next moment, so each check is a closest approach.
     */
    private void dodge(World w, Unit u) {
        int bit = 1 << b.team;
        double ts = w.ts, bodyY = u.y - u.px * 0.35, near = ts * DODGE_TILES;
        shots.clear();
        for (com.example.app.game.Projectile p : w.behaviors.projectiles) {
            if (!p.heal && (w.hostileMask(p.team) & bit) != 0 && Math.abs(p.x - u.x) < near && Math.abs(p.y - bodyY) < near) {
                shots.add(p);
            }
        }
        if (shots.isEmpty()) {
            return;
        }
        double speed = u.speed * u.buffSpeedMul;
        double cur = shotDamage(u, bodyY, u.moveX * speed * u.moveSpeedMul, u.moveY * speed * u.moveSpeedMul, ts);
        if (cur <= 0) {
            return;
        }
        double bestX = 0, bestY = 0, best = shotDamage(u, bodyY, 0, 0, ts) * 1000;
        for (int k = 0; k < DODGE_DIRS; k++) {
            double a = Math.PI * 2 * k / DODGE_DIRS, dx = Math.cos(a), dy = Math.sin(a);
            if (w.isBlocked(u.x + dx * ts * 0.45, u.y + dy * ts * 0.45, u)) {
                continue;
            }
            double s = shotDamage(u, bodyY, dx * speed, dy * speed, ts) * 1000 - (dx * u.moveX + dy * u.moveY);
            if (s < best) {
                best = s;
                bestX = dx;
                bestY = dy;
            }
        }
        if (best >= cur * 1000) {
            return;
        }
        u.moveX = bestX;
        u.moveY = bestY;
        u.moveSpeedMul = Math.max(1, u.moveSpeedMul);
        dodges++;
    }

    /** Damage of the shots that would hit its shaman moving at (vx, vy) over the next DODGE_HORIZON seconds. */
    private double shotDamage(Unit u, double bodyY, double vx, double vy, double ts) {
        double sum = 0;
        for (com.example.app.game.Projectile p : shots) {
            double rx = p.x - u.x, ry = p.y - bodyY, wx = p.vx - vx, wy = p.vy - vy;
            double w2 = wx * wx + wy * wy;
            double t = w2 < 1e-6 ? 0 : Math.max(0, Math.min(Math.min(p.life, DODGE_HORIZON), -(rx * wx + ry * wy) / w2));
            double hx = rx + wx * t, hy = ry + wy * t;
            double r = Math.max(u.radius + p.radius + 6, ts * 0.45) + ts * DODGE_MARGIN;
            if (hx * hx + hy * hy < r * r) {
                sum += p.damage;
            }
        }
        return sum;
    }

    // Test log (autopilot only): one [FIGHT] line per fight with what it predicted and what it cost
    private static final boolean FIGHT_LOG = System.getProperty("jn.autopilot") != null;
    private boolean fightOn;
    private int fightQuiet, fK, fT, fL, fA;
    private double fT0, fHp, fRatio;
    private String fWhat;

    private void fightLog(World w, Unit u) {
        w.grid.queryIn(u.x, u.y, w.ts * 7, w.hostileMask(b.team), scratch);
        int n = 0;
        for (Unit c : scratch) {
            n += c.dead ? 0 : 1;
        }
        if (!fightOn && n > 0 && (armyEngaged() || u.target != null)) {
            fightOn = true;
            fightQuiet = 0;
            fT0 = w.time;
            fK = b.kills;
            fT = b.dbgTamed;
            fL = b.dbgLost;
            fA = b.army.minions.size();
            fHp = u.hp;
            java.util.TreeMap<String, Integer> sp = new java.util.TreeMap<>();
            foes.reset();
            for (Unit c : scratch) {
                if (!c.dead) {
                    sp.merge(c.type == null ? "shaman" : c.type.id, 1, Integer::sum);
                    foes.add(c, 1);
                }
            }
            fRatio = foes.ratio(b.side(), u);
            fWhat = sp.toString();
            simMine(u);
            for (Unit c : scratch) {
                if (!c.dead) {
                    sim.addFoe(c.hp, c.dmg / c.atkInterval, c.type);
                }
            }
            double v = simValue(u);
            fWhat += String.format(java.util.Locale.ROOT, " sim[lost=%d won=%b v=%.0f]", sim.lost, sim.won, v);
        } else if (fightOn) {
            fightQuiet = n == 0 ? fightQuiet + 1 : 0;
            if (fightQuiet >= 3 || u.dead) {
                fightOn = false;
                System.out.printf(java.util.Locale.ROOT, "[FIGHT] %s t=%.0f lv=%d %s r=%.2f army %d->%d kills=%d tamed=%d lost=%d hp %.0f->%.0f/%.0f %.0fs %s%n",
                        b.name, w.time, b.level, fWhat, fRatio, fA, b.army.minions.size(), b.kills - fK, b.dbgTamed - fT,
                        b.dbgLost - fL, fHp, u.hp, u.maxHp, w.time - fT0, b.goal);
            }
        }
    }

    /**
     * 4.11.1: its last creatures fell with a hostile rival bot close by that still has some: it is beaten and their
     * fight is over (Diplomacy.beaten), as the loser of a duel far away.
     */
    private void armyFell(World w, Unit u) {
        int now = b.army.minions.size() + b.army.heroes.size();
        if (lastArmy > 0 && now == 0) {
            Diplomacy dip = w.diplomacy;
            for (int o = 0; o < Diplomacy.TEAMS; o++) {
                BotShaman ob = o == b.team ? null : w.botOfTeam(o);
                Unit ou = ob == null ? null : ob.unit;
                if (ou != null && !ou.dead && dip.hostile(b.team, o) && ob.armySize() > 0 && ou.distanceTo(u) < w.ts * 15) {
                    dip.beaten(b.team, o);
                    break;
                }
            }
        }
        lastArmy = now;
    }

    private void think(World w, Unit u) {
        int ts = w.ts;
        if (FIGHT_LOG) {
            fightLog(w, u);
        }
        WildPack danger = dangerousPack(w, u);
        armyFell(w, u);
        // 4.16.0: the [LUCK] log of its fights with its zone's elites, mini bosses and boss
        b.checkLuck(THINK);
        for (WildPack p : w.packs) {
            Unit l = p.leader();
            if (l != null && p.aggro && (l.type.isElite() || l.boss) && !l.type.isLegend() && l.type.zone == b.zone && l.distanceTo(u) < ts * 7) {
                b.noteSpecialFight(l);
                break;
            }
        }
        if (sacrifice && sacrificeStep(w, u)) {
            return;
        }
        if (Integer.getInteger("jn.botTrace", -1) == b.index && ((traceT -= THINK) <= 0 || u.hpRatio() < 0.6)) { // test log: -Djn.botTrace=<bot index>, every second (every thought under 60% health)
            traceT = 1;
            Unit tn = w.nearestFoe(u, ts * 12, w.hostileMask(b.team), null, 0);
            System.out.printf(java.util.Locale.ROOT, "[TRACE] t=%.1f %s pos=%.1f,%.1f goal=%.1f,%.1f hp=%.2f army=%d ah=%.2f threat=%.2f near=%s@%.1f side=%.0fx%.0f%n", w.time, b.goal, u.x / ts, u.y / ts, goalX / ts, goalY / ts, u.hpRatio(),
                    b.army.minions.size(), armyHealth(), threatRatio(w, u), tn == null ? "-" : tn.type == null ? "shaman" : tn.type.id,
                    tn == null ? 0 : tn.distanceTo(u) / ts, b.side()[0], b.side()[1]);
        }
        // 1. Survive
        if (u.hpRatio() < 0.35) {
            if (b.potions > 0) {
                b.potions--;
                u.hp = Math.min(u.maxHp, u.hp + u.maxHp * 0.4);
                w.effects.ring(u.x, u.y, 4, ts * 1.2, Rgb.of(120, 255, 150), 0.4);
            } else {
                Unit threat = w.nearestFoe(u, ts * 8, w.hostileMask(b.team), null, 0);
                if (threat != null) {
                    retreat(w, u, "fleeing");
                    useAbilities(w, u);
                    return;
                }
            }
        }
        // Hit while its army fights (4.11.1): its shaman steps back behind its creatures before it is in danger. A
        // level 1-2 shaman has 100 health: two sparrows or bees kill it in a few seconds, even in a fight it wins.
        boolean armed = !b.army.minions.isEmpty() || !b.army.heroes.isEmpty();
        double incoming = incomingDps(w, u);
        double tr = threatRatio(w, u);
        if (armed && incoming > 0 && (u.hp / incoming < 6 || u.hpRatio() < 0.6)) {
            double[] p = behindArmy(w, u);
            if (p != null) {
                if (u.hp / incoming < 1.5 && b.dashCooldown <= 0) {
                    dash(w, u);
                }
                setGoal(p[0], p[1], ts * 0.4, "stepping back");
                useAbilities(w, u);
                return;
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
        // 4.11.1: only when its creatures can outrun what is after them (or it is alone): slow creatures falling back
        // are caught and die without hitting back, so they fight on (its shaman steps back, and runs once they fall)
        // 4.17.0: not in a special fight it chose at fair odds while its army stands (it fights it out like a player)
        if (tr > RETREAT_RATIO && (alone || tr > 3 || armyOutruns(w, u)) && (alone || !b.committed())) {
            retreat(w, u, "retreating");
            useAbilities(w, u);
            return;
        }
        // An aggressive pack it cannot beat is close: it keeps away before the pack notices it (5 tiles)
        if (danger != null && (alone || !armyEngaged() && fightFoe(w, u) == null)) {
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
        // 4.11.1: the foe its creatures fight (or that hit them in the last 3 s) wherever it is, so its shaman never walks
        // off mid-fight (to its camp, to the next hunt): its creatures are leashed after it and die from behind
        Unit near = fightFoe(w, u);
        if (near == null && armyEngaged()) {
            near = w.nearestFoe(u, ts * 8, w.hostileMask(b.team), null, 0);   // 8 tiles (was 5), its creatures fight up to 8.5 tiles from it
            if (near != null && outOfReach(w, near)) {
                near = null;
            }
        }
        if (near != null && futile(w, near)) {
            if (FIGHT_LOG) {
                System.out.printf(java.util.Locale.ROOT, "[BOT] %s t=%.0f leaves %s at %d,%d alone: not hurt for %.0f s, out of reach%n",
                        b.name, w.time, near.type != null ? near.type.displayName : "a shaman", (int) (near.x / ts), (int) (near.y / ts), FUTILE_S);
            }
            near = null;
        }
        if (near != null) {
            // With an army its shaman stays just behind it (the way a player plays), alone it fights in reach.
            // 4.11.1: half a tile behind its reach (was 2.5 tiles), so its whole army is in reach of the foe: creatures
            // engage hostiles within 5.5 tiles of themselves and its rear ranks stood out of the fight. Hurt, 2 tiles.
            double stand = alone ? u.reach : u.reach + ts * (u.hpRatio() > 0.7 ? STAND_TILES : STAND_HURT_TILES);
            setGoal(near.x, near.y, stand, "fighting");
            return;
        }
        // A rival shaman it attacks, challenged, holds a grudge against, or its employer's enemy: after its shaman
        int foe = dip.huntTarget(b);
        Unit foeUnit = foe >= 0 ? dip.shamanUnit(foe) : null;
        // 4.11.1: only with creatures and about its foe's power (it rebuilds first; close by it still defends itself)
        boolean able = !b.army.minions.isEmpty() && (b.power() >= dip.power(foe) * 0.8 || foeUnit != null && foeUnit.distanceTo(u) < ts * 4);
        if (foeUnit != null && foeUnit.distanceTo(u) < ts * 40 && able) {
            setGoal(foeUnit.x, foeUnit.y, u.reach * 0.9, "attacking " + dip.name(foe));
            return;
        }
        // An ally of the player stays close to him and fights at his side
        int lead = dip.following(b);
        Unit ally = lead >= 0 ? dip.shamanUnit(lead) : null;
        if (ally != null) {
            Unit foeNear = w.nearestFoe(ally, ts * 7, w.hostileMask(b.team), null, 0);
            if (foeNear != null) {
                setGoal(foeNear.x, foeNear.y, u.reach, "helping " + dip.name(lead));
                return;
            }
            if (ally.distanceTo(u) > ts * 5) {
                setGoal(ally.x, ally.y, ts * 3, "following " + dip.name(lead));
                return;
            }
        }
        // 1d. Astray (5.4.13, GitHub #51, the user: « they want to go to the mole ground but wander in zone 3 instead »): in a
        // zone it has not earned (past a side gate the player opened, after a chase) it walks back to its own zone by the
        // shortest way before anything else. It only logged « walks back »: the road, one chain through every zone, took it
        // from zone 3 to zone 1 through zones 3 and 2, and on the way it hunted there (900 s of a replay of the user's save
        // spent in zones 2 and 3, its army lost to a wildcat). Not while it follows the player it is allied to
        int here = b.adv.zoneAt(u.x, u.y), earned = b.earnedZone();
        if (here > earned && ally == null) {
            if (w.time >= backAt) {
                backAt = w.time + BACK_SEARCH;
                double[] p = wayBack(w, u, earned);
                backX = p == null ? Double.NaN : p[0];
                backY = p == null ? 0 : p[1];
            }
            if (!Double.isNaN(backX)) {
                setGoal(backX, backY, ts * 0.6, "walking back to zone " + (b.adv.zoneAt(backX, backY) + 1));
                return;
            }
        } else {
            backX = Double.NaN;
            backAt = 0;
        }
        // 2. Camp: ranks to buy or heroes to deploy
        if (b.canBuy() || b.heroesToDeploy()) {
            double[] camp = nearestCamp();
            double cd = camp == null ? Double.MAX_VALUE : camp[2] * ts;   // 4.14.1: along the road
            // 4.11.1: from anywhere in its zone too when the trip is worth it (new heroes adding a fifth of its power, or
            // ranks to buy 12 minutes after its last visit): far bots on paper deploy and buy at once, live bots
            // hunting at the far end of zone 1 never went back (rabbit and squirrel heroes left unused)
            boolean worth = cd < ts * CAMP_TILES || b.heroGain() > 0.2 * b.power() || (b.canBuy() && w.time - lastCampVisit > CAMP_EVERY);
            if (camp != null && worth) {
                if (cd < ts * 3) {
                    lastCampVisit = w.time;
                    b.buyUpgrades();
                    b.deployHeroes();
                } else if (DIE_TO_CAMP > 0 && cd > ts * CAMP_TILES && startSacrifice(w, u, camp)) {
                    return;
                } else {
                    setGoal(camp[0], camp[1], ts * 2, "going to its camp");
                    return;
                }
            }
        }
        // 2b. Armor and staff (4.20.62): a flock roosting in its zone sells a piece it wants and can pay for; it gives up
        // after SHOP_GIVE_UP seconds on the way (a roost it cannot reach) and tries again later
        int shop = w.time < shopRetry ? -1 : b.shopFlock();
        if (shop >= 0) {
            com.example.app.game.Merchants m = b.adv.merchants();
            double fx = m.x(shop), fy = m.y(shop);
            if (u.distanceTo(fx, fy) < com.example.app.game.Merchants.TRADE_TILES * ts) {
                b.buyPieces(b.zone);
                shopSince = -1;
            } else {
                if (shopSince < 0) {
                    shopSince = w.time;
                }
                if (w.time - shopSince < SHOP_GIVE_UP) {
                    setGoal(fx, fy, ts * 2, "going to the " + com.example.app.game.Merchants.NAMES[shop]);
                    return;
                }
                System.out.printf("[BOT] %s gave up reaching the %s%n", b.name, com.example.app.game.Merchants.NAMES[shop]);
                shopSince = -1;
                shopRetry = w.time + SHOP_GIVE_UP * 3;
            }
        } else {
            shopSince = -1;
        }
        // 3. Boss
        int z = b.zone;
        WorldInfo info = b.adv.info();
        if ((b.bossReady() || b.bossAgain()) && z < info.boss.length && info.boss[z] != null) {
            double lx = (info.boss[z][0] + 0.5) * ts, ly = (info.boss[z][1] + 0.5) * ts;
            Unit boss = bossNear(w, lx, ly);
            if (boss != null) {
                lairWait = 0;
                setGoal(boss.x, boss.y, u.reach, "fighting " + boss.type.displayName);
                return;
            }
            if (Math.hypot(lx - u.x, ly - u.y) < ts * 8) {
                // 4.20.63: an empty lair is waited at, never settled on paper (the user: rivals that are live do everything the
                // player does); the boss appears beside a live shaman once its 5 minutes are over
                double left = b.adv.bossRespawnLeft(z);
                if (left > LAIR_WAIT) {
                    lairWait = 0;
                    b.bossLater(left);
                    lairLog(b, AnimalType.bossOfZone(z), "back in " + Math.round(left) + " s");
                    return;
                }
                if (lairCheck(b, AnimalType.bossOfZone(z))) {
                    b.bossLater(LAIR_RETRY);
                    return;
                }
            }
            setGoal(lx, ly + ts * 3, ts * 2, "going to the boss of zone " + (z + 1));
            return;
        }
        // 3b. Mini boss (4.16.0): at fair odds, the one it has beaten least, at its side gate or lair
        if (b.miniReady()) {
            AnimalType mini = b.nextMini();
            int[] spot = b.adv.guardSpot(z, mini);
            if (spot != null) {
                double mx = (spot[1] + 0.5) * ts, my = (spot[2] + 0.8) * ts;
                Unit g = b.adv.guardUnit(spot[0]);
                if (g != null && Math.hypot(g.x - mx, g.y - my) < ts * (World.HUNT_AWAY_TILES + 2)) {
                    lairWait = 0;
                    setGoal(g.x, g.y, u.reach, "fighting " + g.type.displayName);
                    return;
                }
                if (Math.hypot(mx - u.x, my - u.y) < ts * 8) {
                    // 4.20.63: beaten by someone else, back later; else waited for, never settled on paper
                    double left = b.adv.guardRespawnLeft(spot[0]);
                    if (left > LAIR_WAIT) {
                        lairWait = 0;
                        b.miniLater(left);
                        lairLog(b, mini, "back in " + Math.round(left) + " s");
                        return;
                    }
                    if (lairCheck(b, mini)) {
                        b.miniLater(LAIR_RETRY);
                        return;
                    }
                }
                setGoal(mx, my + ts * 3, ts * 2, "going to " + mini.displayName);
                return;
            }
        }
        // 3c. Elite at its spot (4.17.0, the user): at fair odds, the one whose hero is locked it has beaten least
        if (b.spotEliteReady()) {
            AnimalType elite = b.nextSpotElite();
            int[] spot = b.adv.spotOfElite(z, elite);
            // 4.18.1: packs it keeps away from block every way there (a minute of stuck spells): that elite later
            if (spot != null && blockedSpells >= BLOCKED_SPELLS
                    && Math.hypot(blockedGoalX - (spot[1] + 0.5) * ts, blockedGoalY - (spot[2] + 0.8) * ts) < ts * 22) {
                blockedSpells = 0;
                b.spotEliteLater(elite, SPOT_BLOCKED_WAIT);
                if (FIGHT_LOG) {
                    System.out.printf(java.util.Locale.ROOT, "[ROAD] %s t=%.0f zone %d blocked on the way to %s: back to it in %.0f s%n",
                            b.name, w.time, b.zone + 1, elite.displayName, SPOT_BLOCKED_WAIT);
                }
                elite = b.nextSpotElite();
                spot = elite != null ? b.adv.spotOfElite(z, elite) : null;
            }
            if (spot != null) {
                double ex = (spot[1] + 0.5) * ts, ey = (spot[2] + 0.8) * ts;
                Unit e = b.adv.spotEliteUnit(spot[0]);
                if (e != null && Math.hypot(e.x - ex, e.y - ey) < ts * (World.HUNT_AWAY_TILES + 2)) {
                    lairWait = 0;
                    setGoal(e.x, e.y, u.reach, "fighting " + e.type.displayName);
                    return;
                }
                if (Math.hypot(ex - u.x, ey - u.y) < ts * 8) {
                    // 4.20.63 (the user: « Elites must be found at their altar or during night »): an elite is fought only
                    // where it really is, at its altar or roaming at night; an empty altar is never settled on paper
                    double left = b.adv.spotEliteRespawnLeft(spot[0]);
                    if (left > LAIR_WAIT) {
                        lairWait = 0;
                        b.spotEliteLater(elite, left);
                        lairLog(b, elite, "back in " + Math.round(left) + " s");
                        return;
                    }
                    if (lairCheck(b, elite)) {
                        b.spotEliteLater(elite, LAIR_RETRY);
                        return;
                    }
                }
                setGoal(ex, ey + ts * 3, ts * 2, "going to " + elite.displayName);
                return;
            }
        }
        // 4. Travel to the next zone
        if (b.wantsNextZone()) {
            int[] e = b.adv.entrance(z + 1);
            if (e != null) {
                // 4.14.1: onto the entrance tile itself (within 2 tiles, it often stopped on the near side of the border
                // and stood there, still in the zone before)
                setGoal((e[0] + 0.5) * ts, (e[1] + 0.5) * ts, ts * 0.35, "travelling to zone " + (z + 2));
                return;
            }
        }
        // Rest: the shaman heals out of combat, so it waits before the next hunt
        // (4.11.0) also while its army is worn: it waits for Rally before the next hunt, as a player does
        double ah = armyHealth();
        if (u.hpRatio() < (resting ? 0.8 : 0.45) || ah < (resting ? REST_UNTIL : REST_BELOW)) {
            resting = true;
            Unit r = w.nearestFoe(u, ts * 9, w.hostileMask(b.team), null, 0);
            if (r != null) {
                retreat(w, u, "resting");
            } else {
                goalX = Double.NaN;
                b.goal = "resting";
            }
            return;
        }
        resting = false;
        // 4b. (4.16.0) Nothing in its zone it can farm (back at a waystone without the boss copies): it walks back to
        // the grounds of the strongest species it beats in the nearest zone before (the user's #20)
        int fz = b.farmZone();
        if (fz < z) {
            AnimalType back = b.farmSpecies(fz, LIVE_FIGHT_RATIO, PASSIVE_FIGHT_RATIO);
            int[] g = b.adv.groundsOf(back, fz);
            if (g != null) {
                setGoal((g[0] + 0.5) * ts, (g[1] + 0.8) * ts, ts * 4, "walking back to zone " + (fz + 1));
                return;
            }
        }
        // 5. Hunt
        // 4.11.1: picked again at every thought out of a fight (the best one changes as it walks)
        // Species live along the zone's road, the weakest at its entrance: like a player it walks on to the grounds of
        // the strongest species it beats (the paper rule) when what is around is much weaker (4.11.0)
        AnimalType want = b.farmSpecies(z, LIVE_FIGHT_RATIO, PASSIVE_FIGHT_RATIO);
        if (prey == null || prey.isEmpty() || prey.leader() == null || !w.packs.contains(prey) || !armyEngaged()) {
            prey = pickPrey(w, u);
        }
        int[] grounds = want != null ? b.adv.groundsOf(want, z) : null;
        double gx = grounds != null ? (grounds[0] + 0.5) * ts : u.x, gy = grounds != null ? (grounds[1] + 0.8) * ts : u.y;
        boolean farFromGrounds = Math.hypot(gx - u.x, gy - u.y) > ts * GROUNDS_TILES;
        // 4.20.64 (the user: « the bot is alternating between hunting mouse and heading to the rat ground... really quickly, thus
        // it is stuck »): a weak pack is judged by where it stands, not where the shaman stands. Judged by the shaman, a weak
        // pack just past the limit was hunted from inside it and dropped from outside, every 0.4 s, for seconds on end
        Unit pl = prey != null ? prey.leader() : null;
        boolean preyFarFromGrounds = grounds != null && pl != null && Math.hypot(gx - pl.x, gy - pl.y) > ts * GROUNDS_TILES;
        // 4.11.1: it leaves for the grounds when what is around is worth less than a quarter of a pack there (it compared
        // rungs: a rat pack 1.5 rungs under the frogs kept it among the mice and rats); a pack after it is fought
        boolean poor = prey != null && !(prey.aggro && prey.angryAtPlayer)
                && preyValue < 0.25 * Math.max(1, Math.round(want.averagePack())) * creatureValue(want, b.army.minions.size() < b.armyCap(), weakestPower());
        if (prey != null && !(preyFarFromGrounds && (poor || prey.type.rung < want.rung - 1.5 * Progression.meanStep(z)))) {
            Unit leader = prey.leader();
            double ld = leader.distanceTo(u);
            // Gather first (4.11.1): its creatures string out behind it on the way, and the first to arrive took the
            // whole pack's bites; it waits (3 s at most) out of their reach so they arrive together
            boolean calmPrey = !(prey.aggro && prey.angryAtPlayer);
            if (ld > ts * 14) {
                gatherTime = 0;
            } else if (calmPrey && ld > ts * 6 && trailing(u, ts * 6) >= 0.25 && gatherTime < 5
                    || ld > ts * 7 && ld <= ts * 10 && !b.army.minions.isEmpty() && armySpread(u) > ts * 2.5 && gatherTime < 3) {
                gatherTime += THINK;
                goalX = Double.NaN;
                b.goal = "gathering for " + prey.type.displayName;
                return;
            }
            double stop = b.army.minions.isEmpty() ? u.reach : u.reach + ts * 3.5;
            // 5.4.18: by its prey for FUTILE_S with no fight: the pack is out of reach and left alone for OUT_OF_REACH_S. A rival stood 4
            // tiles from a Troll across a rock wall in zone 6 for 33 game hours, "hunting Troll": no line of sight, so its creatures never
            // went for it, and no fight began for the rule of fights (futile) to end
            if (ld <= stop + ts && !armyEngaged()) {
                if (stallPrey != prey) {
                    stallPrey = prey;
                    stallSince = w.time;
                } else if (w.time - stallSince >= FUTILE_S) {
                    if (FIGHT_LOG) {
                        System.out.printf(java.util.Locale.ROOT, "[BOT] %s t=%.0f leaves %s at %d,%d alone: no fight by it for %.0f s, out of reach%n",
                                b.name, w.time, leader.type.displayName, (int) (leader.x / ts), (int) (leader.y / ts), FUTILE_S);
                    }
                    leaveAlone(w, leader);
                    stallPrey = null;
                    prey = null;
                    return;
                }
            } else {
                stallPrey = null;
            }
            setGoal(leader.x, leader.y, stop, "hunting " + prey.type.displayName);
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
            } else if (grounds != null) {
                // 4.20.64: near the grounds it wants, it wanders among them (around itself it crossed the limit and turned back)
                ox = gx;
                oy = gy;
                r = ts * (3 + Math.random() * 9);
            }
            setGoal(ox + Math.cos(a) * r, oy + Math.sin(a) * r, ts, "roaming");
        }
    }

    /** The hostile nearest its shaman that one of its creatures fights, or that hit one of them in the last 3 s (4.11.1). */
    private Unit fightFoe(World w, Unit u) {
        Unit best = null;
        double bd = w.ts * 14;
        for (int i = 0; i < b.army.minions.size() + b.army.heroes.size(); i++) {
            Unit m = i < b.army.minions.size() ? b.army.minions.get(i) : b.army.heroes.get(i - b.army.minions.size());
            Unit t = m.target != null && !m.target.dead ? m.target
                    : m.combatTimer < 3 && m.lastAttacker != null && !m.lastAttacker.dead && m.lastAttacker.team != b.team ? m.lastAttacker : null;
            if (t != null && t.distanceTo(u) < bd && !outOfReach(w, t)) {
                bd = t.distanceTo(u);
                best = t;
            }
        }
        return best;
    }

    /** 5.4.16: seconds of a fight in which its foe is never hurt before it leaves that foe (5.4.16: nobody hurt; since 5.4.18 the foe may hit back). */
    static final double FUTILE_S = 20;
    /** 5.4.16: seconds it then leaves that foe alone. */
    static final double OUT_OF_REACH_S = 120;
    private final Unit[] outOfReach = new Unit[4];
    private final double[] outOfReachUntil = new double[4];
    private Unit fightUnit;
    private double fightSince, fightSeen = -99;

    /** 5.4.16: a foe it left alone a short while ago ({@link #futile}). */
    private boolean outOfReach(World w, Unit t) {
        for (int i = 0; i < outOfReach.length; i++) {
            // With it the rest of its pack that nobody hurts either: a large pack across a wall held it one by one for good
            Unit far = outOfReach[i];
            if (far != null && w.time < outOfReachUntil[i] && (far == t || t.pack != null && t.pack == far.pack && t.hurtTimer >= FUTILE_S)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 5.4.16: it has fought this foe for FUTILE_S without anyone hurt: the foe is out of reach and it leaves it alone for
     * OUT_OF_REACH_S (true). A wild bear across a thin diagonal rock wall in zone 6 held two rivals about 60 game hours:
     * their creatures went for it and stopped at the wall, it stopped at the wall too, and its shaman stayed "fighting".
     * 5.4.18: the foe's own hits no longer count (its {@link Unit#hurtTimer}, was its combat timer): a wild Harpy, a ranged
     * creature, shot a rival's army from a spot they never reached in zone 6 and held the rival 27 game hours (army full,
     * level fixed: no fight ever ended).
     */
    private boolean futile(World w, Unit near) {
        if (near != fightUnit || w.time - fightSeen > 2) {
            fightUnit = near;
            fightSince = w.time;
        }
        fightSeen = w.time;
        if (w.time - fightSince < FUTILE_S || near.hurtTimer < FUTILE_S) {
            return false;
        }
        leaveAlone(w, near);
        fightUnit = null;
        return true;
    }

    /** 5.4.16: it leaves this foe alone for OUT_OF_REACH_S (its oldest such foe is forgotten). */
    private void leaveAlone(World w, Unit t) {
        int k = 0;
        for (int i = 1; i < outOfReach.length; i++) {
            if (outOfReachUntil[i] < outOfReachUntil[k]) {
                k = i;
            }
        }
        outOfReach[k] = t;
        outOfReachUntil[k] = w.time + OUT_OF_REACH_S;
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
        double ah = armyHealth();
        boolean room = b.army.minions.size() < b.armyCap();
        double weakest = weakestPower();
        preyValue = 0;
        WildPack best = null;
        double bestScore = 0;
        boolean eliteOk = b.eliteFair();    // 4.16.0: an elite of its zone at fair odds is fought whatever the ratio says
        int earned = b.earnedZone();
        for (WildPack p : w.packs) {
            Unit l = p.leader();
            if (l == null || p.returning || p.type.boss || l.boss) {
                continue;
            }
            double d = l.distanceTo(u);
            // 4.20.64: the pack it already goes for is kept up to 32 tiles (a pack drifting about 28 tiles off was picked and
            // dropped every 0.4 s)
            if (d > w.ts * (p == prey ? PREY_KEEP_TILES : PREY_TILES) || w.ignores(l, u)) {
                continue;       // (4.20.30: what ignores its side heals faster than it can hurt it)
            }
            if (b.adv.zoneAt(l.x, l.y) > earned) {
                continue;       // 5.4.13 (#51): never a hunt across the border of a zone it has not earned
            }
            if (outOfReach(w, l)) {
                continue;       // 5.4.18: a pack it left alone a short while ago (out of reach)
            }
            double pp = 0;
            boolean calm = !p.aggro;
            foes.reset();
            for (WildPack q : w.packs) {
                Unit ql = q.leader();
                if (ql != null && (q == p || ql.distanceTo(l) < w.ts * 9 && !w.ignores(ql, u))) {
                    calm &= q == p && !ql.type.aggressive && !ql.type.isElite();
                    for (Unit m : q.members) {
                        if (!m.dead) {
                            foes.add(m, 1);
                            pp += Army.power(m);
                        }
                    }
                }
            }
            // A calm passive pack alone (no neighbour joins, it does not come at it) is fought on its own terms, with its
            // army gathered and healthy: a higher ratio (4.11.1)
            double limit = calm && ah >= 0.8 ? PASSIVE_FIGHT_RATIO : LIVE_FIGHT_RATIO;
            boolean elite = eliteOk && l.type.isElite() && l.type.zone == b.zone && ah >= 0.8;
            if (foes.ratio(mine, u) > limit && !elite) {
                continue;
            }
            // 4.11.1: worth = what the fight brings (tamed power over its weakest creature, experience), not the pack's
            // power: mice and rats bring nothing to an army of sparrows, and it hunted them three fights in four
            double value = 0;
            for (WildPack q : w.packs) {
                Unit ql = q.leader();
                if (ql != null && (q == p || ql.distanceTo(l) < w.ts * 9 && !w.ignores(ql, u))) {
                    for (Unit m : q.members) {
                        if (!m.dead) {
                            value += creatureValue(m.type, room, weakest);
                        }
                    }
                }
            }
            double score = (value + pp * 0.001) / (1 + d / (w.ts * 6));
            if (score > bestScore) {
                bestScore = score;
                best = p;
                preyValue = value;
            }
        }
        return best;
    }

    /** 4.11.1: the fight estimate says its army loses to pack p alone, or loses more than half its creatures. */
    private boolean simLoses(Unit u, WildPack p) {
        simMine(u);
        int n = sim.mine;
        if (n == 0) {
            return false;
        }
        for (Unit m : p.members) {
            if (!m.dead) {
                sim.addFoe(m.hp, m.dmg / m.atkInterval, m.type);
            }
        }
        sim.run();
        return !sim.won || sim.lost + sim.heroesLost > Math.max(2, n * 0.5);
    }



    /** What the best prey found is worth ({@link #creatureValue} of its creatures). */
    private double preyValue;


    /**
     * What killing one creature of species t brings (4.11.1): its capture chance times the tamed power it adds (into a
     * free slot, or over its weakest creature), plus its experience as a share of the next level x LEVEL_WORTH x power.
     */
    private double creatureValue(AnimalType t, boolean room, double weakest) {
        if (t == null) {
            return 0;
        }
        double tp = BotShaman.tamedPower(t), c = b.captureChance(t);
        double xp = t.xp * World.xpLevelMul(t.level(), b.level) / World.xpToNext(b.level) * LEVEL_WORTH * b.power();
        return c * (room ? tp : Math.max(0, tp - weakest)) + xp;
    }

    /** Its weakest creature's power (0 with none). */
    private double weakestPower() {
        Unit m = b.army.weakest();
        return m == null ? 0 : Army.power(m);
    }

    /** What a level is worth when it weighs a fight: this share of its power for a whole level's experience. */
    static final double LEVEL_WORTH = Double.parseDouble(System.getProperty("jn.levelWorth", "0.3"));
    private final FightSim sim = new FightSim();

    /** Loads its side (current health) into the fight estimate: its shaman stays behind its creatures. */
    private void simMine(Unit u) {
        sim.clear();
        for (Unit m : b.army.minions) {
            if (!m.dead) {
                sim.addMine(m.hp, m.dmg / m.atkInterval, Army.power(m), false);
            }
        }
        for (Unit h : b.army.heroes) {
            if (!h.dead) {
                sim.addMine(h.hp, h.dmg / h.atkInterval, Army.power(h), true);
            }
        }
        sim.shamanHp = u.hp;
        sim.shamanDps = sim.mine == 0 ? u.dmg / u.atkInterval : 0;
    }

    /**
     * What a fight against the foes loaded in the estimate is worth (4.11.1): the power of the creatures it expects to
     * tame (its capture chance on each kill, into a free slot or over its weakest creature) minus the power of the
     * creatures it expects to lose (a hero comes back: a fifth), plus the experience as a share of its next level.
     * NaN when it would not take the fight: lost, its shaman hit for 30% of its health, or 40% of its creatures lost.
     */
    private double simValue(Unit u) {
        int n = 0;
        double weakest = Double.MAX_VALUE;
        for (int i = 0; i < sim.mine; i++) {
            if (!sim.myHero[i]) {
                n++;
                weakest = Math.min(weakest, sim.myPow[i]);
            }
        }
        sim.run();
        if (!sim.won || sim.shamanLoss > u.hp * 0.3 || sim.lost > Math.max(1, n * 0.4)) {
            return Double.NaN;
        }
        double lostPower = 0;
        for (int i = 0; i < sim.mine; i++) {
            if (sim.myDead[i]) {
                lostPower += sim.myPow[i] * (sim.myHero[i] ? 0.2 : 1);
                if (!sim.myHero[i] && sim.myPow[i] <= weakest) {
                    weakest = Double.MAX_VALUE;
                }
            }
        }
        if (weakest == Double.MAX_VALUE) {
            weakest = 0;
        }
        double slots = b.armyCap() - (n - sim.lost), tame = 0, xp = 0;
        for (int j = 0; j < sim.foes; j++) {
            AnimalType t = sim.foeType[j];
            if (!sim.foeDead[j] || t == null) {
                continue;
            }
            xp += t.xp * World.xpLevelMul(t.level(), b.level);
            double tp = BotShaman.tamedPower(t), c = b.captureChance(t);
            if (slots > 0) {
                tame += c * tp;
                slots -= c;
            } else {
                tame += c * Math.max(0, tp - weakest);
            }
        }
        return tame - lostPower + xp / World.xpToNext(b.level) * LEVEL_WORTH * b.power();
    }

    /** Where it does not walk (4.11.1): {x, y, radius} in pixels of the packs it keeps away from, every thought. */
    private static final int MAX_AVOID = 16;
    private final double[] avoidZones = new double[3 * MAX_AVOID];
    private int avoidCount;

    /**
     * The pack it must get away from now, or null: an aggressive pack it would not beat about to notice it (6.5 tiles)
     * or chasing it (12), or an elite or mini boss (9 tiles, chasing 16: they are fast and strong). It also notes
     * where not to walk (4.11.1): around elites and mini bosses (14 tiles), and around any other pack it would not
     * beat easily (7-8 tiles), passive species too, since its creatures attack whatever comes within 5.5 tiles of
     * them. Elites caused about half the deaths of live bots.
     */
    private WildPack dangerousPack(World w, Unit u) {
        double[] mine = b.side();
        WildPack best = null;
        double bestD = Double.MAX_VALUE;
        avoidCount = 0;
        AnimalType ownBoss = b.bossReady() || b.bossAgain() ? AnimalType.bossOfZone(b.zone) : null;
        // 4.16.0: its zone's elites and mini bosses are prey, not danger, once its odds against them are fair
        boolean eliteOk = b.eliteFair(), miniOk = b.miniReady();
        for (WildPack p : w.packs) {
            Unit l = p.leader();
            if (l == null || p.returning || p == prey || (ownBoss != null && l.type == ownBoss)
                    || l.type.zone == b.zone && (eliteOk && l.type.isElite() || miniOk && l.type.isMiniBoss())) {
                continue;
            }
            double d = l.distanceTo(u);
            if (d > w.ts * 20) {
                continue;
            }
            boolean special = l.type.isElite() || l.boss;
            boolean aggressive = l.type.aggressive || (p.aggro && p.angryAtPlayer);
            foes.reset();
            for (Unit m : p.members) {
                if (!m.dead && !w.ignores(m, u)) {
                    foes.add(m, 1);
                }
            }
            if (foes.hp <= 0) {
                continue;       // 4.20.30: they ignore its side
            }
            double r = foes.ratio(mine, u);
            if (aggressive && !special && r > 0.3 && r <= 1 && simLoses(u, p)) {
                r = 1.01;   // 4.11.1: a rat or sparrow pack its weak creatures lose to (level 2) is kept away from like a stronger one
            }
            // 4.11.1: wide enough for its creatures too, which go for anything within 5.5 tiles
            // of themselves and walk up to 3 tiles around it (a frog at the edge of its army poked a rabbit pack as strong as
            // the whole army, 8 frogs fell in 6 s), and from a lower ratio (real fights cost more than the ratio says)
            double radius = special ? (r > 0.4 ? 14 : 0) : r > 0.45 ? (aggressive ? 10 : 9.5) : 0;
            if (radius > 0 && avoidCount < MAX_AVOID) {
                avoidZones[avoidCount * 3] = l.x;
                avoidZones[avoidCount * 3 + 1] = l.y;
                avoidZones[avoidCount * 3 + 2] = radius * w.ts;
                avoidCount++;
            }
            if (!aggressive && !special) {
                continue;               // a passive pack does not come at it: walking around it is enough
            }
            // 4.11.0: it was any such pack within 9 tiles, and a lone shaman did nothing but avoid rats
            boolean chasing = p.aggro && p.angryAtPlayer && l.target != null && (l.target == u || l.target.bot == b);
            double near = special ? 9 : 6.5, chase = special ? 16 : 12;
            if (d >= bestD || (d > w.ts * near && !(chasing && d < w.ts * chase))) {
                continue;
            }
            if (r > (special ? 0.4 : 1)) {
                best = p;
                bestD = d;
            }
        }
        return best;
    }

    /**
     * True when most of its creatures are faster than the hostile units after its side within 8 tiles (4.11.1), so
     * falling back saves them; slower ones are caught from behind.
     */
    private boolean armyOutruns(World w, Unit u) {
        w.grid.queryIn(u.x, u.y, w.ts * 8, w.hostileMask(b.team), scratch);
        double chaser = 0;
        for (Unit c : scratch) {
            if (!c.dead && (c.target != null && (c.target == u || c.target.bot == b))) {
                chaser = Math.max(chaser, c.effectiveSpeed());
            }
        }
        if (chaser <= 0) {
            return true;
        }
        int faster = 0, n = 0;
        for (Unit m : b.army.minions) {
            if (!m.dead) {
                n++;
                faster += m.speed > chaser * 1.05 ? 1 : 0;
            }
        }
        return n == 0 || faster * 2 > n;
    }

    /** (4.11.1, dev switches -Djn.standTiles, -Djn.standHurtTiles) its shaman stands this far beyond its reach from the foe its creatures fight (healthy / under 70% health). */
    static final double STAND_TILES = Double.parseDouble(System.getProperty("jn.standTiles", "0.5")),
            STAND_HURT_TILES = Double.parseDouble(System.getProperty("jn.standHurtTiles", "2"));
    private double paceTime, paceCool;

    /**
     * Cohesion (4.11.1): its creatures walk straight at their place and stick on walls, and slow ones
     * (hedgehogs, beetles: 95, 209 at full catch up) cannot keep up with its shaman (215): out of a fight it walks at half
     * pace while a quarter of them trail over 6 tiles, 4 s at most (stuck ones then fall past 20 tiles and jump back), then
     * 10 s at full pace. Fights that started with such stragglers cost 1.4 creatures (1.0) and wiped armies 10x as often.
     */
    private void pace(World w, Unit u, double dt) {
        String g = b.goal;
        boolean calm = g.startsWith("going") || g.startsWith("heading") || g.startsWith("hunting") || g.startsWith("roaming")
                || g.startsWith("travelling") || g.startsWith("following") || g.startsWith("gathering");
        if (paceCool > 0) {
            paceCool -= dt;
            return;
        }
        if (calm && trailing(u, w.ts * 6) >= 0.25) {
            u.moveSpeedMul *= 0.5;
            paceTime += dt;
            if (paceTime > 4) {
                paceTime = 0;
                paceCool = 10;
            }
        } else {
            paceTime = Math.max(0, paceTime - dt);
        }
    }

    /** Share of its creatures and heroes farther than d from its shaman (0 with none). */
    private double trailing(Unit u, double d) {
        int n = 0, far = 0;
        for (int i = 0; i < b.army.minions.size() + b.army.heroes.size(); i++) {
            Unit m = i < b.army.minions.size() ? b.army.minions.get(i) : b.army.heroes.get(i - b.army.minions.size());
            if (!m.dead) {
                n++;
                far += m.distanceTo(u) > d ? 1 : 0;
            }
        }
        return n == 0 ? 0 : far / (double) n;
    }

    /** Farthest distance of its creatures from its shaman. */
    private double armySpread(Unit u) {
        double far = 0;
        for (Unit m : b.army.minions) {
            if (!m.dead) {
                far = Math.max(far, m.distanceTo(u));
            }
        }
        return far;
    }

    /** Fight ratio against the hostile units within 6 tiles: those already after its side count fully, the others by half. */
    double threatRatio(World w, Unit u) {
        w.grid.queryIn(u.x, u.y, w.ts * 6, w.hostileMask(b.team), scratch);
        foes.reset();
        for (Unit c : scratch) {
            if (!c.dead && !w.ignores(c, u)) {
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
        Unit threat = w.nearestFoe(u, ts * 9, w.hostileMask(b.team), null, 0);
        // Caught (something hostile within 2.5 tiles): it dashes away, like the player (4.11.0)
        if (threat != null && threat.distanceTo(u) < ts * 2.5 && b.dashCooldown <= 0) {
            dash(w, u);
        }
        if (threat == null) {
            double[] camp = nearestCamp();
            setGoal(camp[0], camp[1], ts * 2, what);
            return;
        }
        double[] e = escapePoint(w, u);
        setGoal(e[0], e[1], ts * 0.5, what);
    }

    /** The player's dash: a 0.2 s burst, unhurt (4.11.0). */
    private void dash(World w, Unit u) {
        b.dashTimer = 0.2;
        b.dashCooldown = World.DASH_COOLDOWN * (1 - 0.08 * b.rank(com.example.app.game.Upgrade.SWIFTNESS));
        w.effects.ring(u.x, u.y, 4, w.ts * 0.9, Rgb.of(200, 230, 255), 0.3);
    }

    /** Damage per second of the hostile units hitting its shaman now (in reach of it and after it). */
    private double incomingDps(World w, Unit u) {
        w.grid.queryIn(u.x, u.y, w.ts * 7, w.hostileMask(b.team), scratch);
        double dps = 0;
        for (Unit c : scratch) {
            if (!c.dead && c.target == u && c.distanceTo(u) <= c.reach + u.radius + w.ts * 0.6) {
                dps += c.dmg / c.atkInterval;
            }
        }
        return dps;
    }

    /**
     * A spot behind its army, away from what hits its shaman (4.11.1): the far side of its creatures' centre, so the
     * attackers turn to the creatures in between. Null when it has no creature or the spot is in a wall.
     */
    private double[] behindArmy(World w, Unit u) {
        double ax = 0, ay = 0, tx = 0, ty = 0;
        int n = 0, m = 0;
        for (java.util.List<Unit> side : java.util.List.of(b.army.minions, b.army.heroes)) {
            for (Unit c : side) {
                if (!c.dead) {
                    ax += c.x;
                    ay += c.y;
                    n++;
                }
            }
        }
        for (Unit c : scratch) {
            if (!c.dead && c.target == u) {
                tx += c.x;
                ty += c.y;
                m++;
            }
        }
        if (n == 0 || m == 0) {
            return null;
        }
        ax /= n;
        ay /= n;
        tx /= m;
        ty /= m;
        double dx = ax - tx, dy = ay - ty, d = Math.hypot(dx, dy);
        if (d < 1) {
            dx = u.x - tx;
            dy = u.y - ty;
            d = Math.max(1, Math.hypot(dx, dy));
        }
        int ts = w.ts;
        // 4.11.1: at least 4 tiles from what hits it (2.5 tiles behind a spread army could still be in a mole's reach)
        double away = ts * 4;
        for (double k = 2.5; k <= 8; k += 0.5) {
            double px = ax + dx / d * ts * k, py = ay + dy / d * ts * k;
            if (!w.gc.tileM.isSolidTile((int) (px / ts), (int) ((py - 2) / ts)) && Math.hypot(px - tx, py - ty) >= away) {
                return new double[]{px, py};
            }
        }
        return escapePoint(w, u);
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
        w.grid.query(lx, ly, w.ts * (World.HUNT_AWAY_TILES + 2), Unit.TEAM_WILD, scratch);     // 4.20.31: it may be out hunting
        for (Unit c : scratch) {
            if (c.boss && !c.dead && c.type == AnimalType.bossOfZone(b.zone)) {
                return c;
            }
        }
        return null;
    }

    /**
     * Its start camp or the waystone camp of a zone whose boss it beat, the nearest one along the road: {x, y, tiles}.
     * 4.14.1: by road (was a straight line: in zone 4 the zone 2 camp looked nearer, across a wall it never got past).
     */
    double[] nearestCamp() {
        World w = b.w;
        WorldInfo info = b.adv.info();
        double sx = (info.startCol + 0.5) * w.ts, sy = (info.startRow + 0.9) * w.ts;
        double bestD = b.adv.roadTiles(b.x, b.y, sx, sy);
        double[] best = {sx, sy, bestD};
        for (int z = 1; z < info.zones; z++) {
            if (b.bossBeaten[z - 1] || z == b.homeZone) {
                int[] e = b.adv.entrance(z);
                if (e != null) {
                    double cx = (e[0] + 0.5) * w.ts, cy = (e[1] + 0.9) * w.ts, d = b.adv.roadTiles(b.x, b.y, cx, cy);
                    if (d < bestD) {
                        bestD = d;
                        best = new double[]{cx, cy, d};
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
        if (b.rank(com.example.app.game.Upgrade.WAR_CRY) > 0 && b.abilityCooldown[Abilities.WAR_CRY] <= 0 && (boss || (enemies >= 2 && armyEngaged()))) { // 4.11.1: every real fight (was 4+ foes)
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
        if (sacrifice) {
            return false;
        }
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
        boolean road = d > w.ts * ROAD_TILES && roadNeeded(w, u, d, dt);
        // Path finding around obstacles (recomputed with every thought or when the step is reached)
        if (step == null || Math.hypot(step[0] - u.x, step[1] - u.y) < w.ts * 0.4) {
            // 4.14.1: the path search only sees 40 tiles around it: walking straight at grounds or a camp beyond a bend
            // of the zone, bots stood against a wall for up to an hour. Stuck that way, it follows the zone's road
            // 4.14.2: its long path while the goal is far, like the road (a path kept for grounds near its camp, used
            // for the camp up close, left bots standing at its end 5-18 tiles from the camp for hours)
            boolean path = pathCells != null && d > w.ts * ROAD_TILES
                    && Math.hypot(goalX - pathGoalX, goalY - pathGoalY) < w.ts * 10;
            double[] via = path ? pathVia(u, w.ts) : null;
            // 5.4.13 (#51): no road from a zone it has not earned (one chain through every zone, it led back through the
            // zones between): its path searches, which keep out of them, find the side gate it came by
            if (via == null && road && !astray(u)) {
                via = b.adv.roadVia(u.x, u.y, goalX, goalY, ROAD_AHEAD);
            }
            step = via != null ? navStep(w, u, via[0], via[1]) : navStep(w, u, goalX, goalY);
        }
        u.moveToward(step[0], step[1]);
        pace(w, u, dt);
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

    /**
     * True when it walks to its far goal (distance d, px) along the road: the road is at most ROAD_RATIO times the
     * straight way, or it got no tile closer to that goal (or to one within 10 tiles of it) for ROAD_STUCK seconds of
     * walking straight. Stuck as long again on the road (or on its path), standing within PATH_STILL tiles, it searches
     * a long path (4.14.2). Called every frame the goal is far.
     */
    private boolean roadNeeded(World w, Unit u, double d, double dt) {
        int ts = w.ts;
        if (ROAD_STUCK <= 0) {
            return true;
        }
        boolean byRoad = !Double.isNaN(roadGoalX) && Math.hypot(goalX - roadGoalX, goalY - roadGoalY) < ts * 10;
        // A new goal, or back to walking after a while (fight, rest): count from here
        if (Double.isNaN(trackX) || Math.hypot(goalX - trackX, goalY - trackY) > ts * 3 || w.time - trackT > 1) {
            trackX = goalX;
            trackY = goalY;
            trackBest = d;
            trackStuck = 0;
            trackRoad = !astray(u) && ROAD_RATIO > 0 && b.adv.roadTiles(u.x, u.y, goalX, goalY) <= ROAD_RATIO * d / ts;
            spellX = u.x;
            spellY = u.y;
        } else if (d < trackBest - ts) {
            trackBest = d;
            trackStuck = 0;
            spellX = u.x;
            spellY = u.y;
        } else if ((trackStuck += dt) > ROAD_STUCK) {
            trackStuck = 0;
            trackBest = d;
            boolean still = Math.hypot(u.x - spellX, u.y - spellY) < ts * PATH_STILL;
            spellX = u.x;
            spellY = u.y;
            String how;
            if (trackRoad || byRoad) {
                // On the road (or its path): a long path only when it stood still (walking a bend of the road away
                // from its goal is no reason: 1,758 long paths in a check that way, against 808 road walks before)
                if (!LONG_PATH || !still) {
                    trackT = w.time;
                    return true;
                }
                // 4.18.1: stuck spells in a row by the same spot on the way to the same goal (its long path no help)
                if (Math.hypot(goalX - blockedGoalX, goalY - blockedGoalY) < ts * 3 && Math.hypot(u.x - blockedX, u.y - blockedY) < ts * PATH_STILL) {
                    blockedSpells++;
                } else {
                    blockedSpells = 1;
                    blockedX = u.x;
                    blockedY = u.y;
                    blockedGoalX = goalX;
                    blockedGoalY = goalY;
                }
                longPath(w, u);
                int n = pathCells.length / 2;
                how = "a path of " + n + " tiles to " + pathCells[n * 2 - 2] + "," + pathCells[n * 2 - 1];
            } else if (LONG_PATH && astray(u)) {
                // 5.4.13 (#51): astray, its long path (out of the zones it has not earned) rather than the road
                longPath(w, u);
                how = "a path of " + pathCells.length / 2 + " tiles (astray)";
            } else {
                roadGoalX = goalX;
                roadGoalY = goalY;
                byRoad = true;
                how = "the road";
            }
            if (FIGHT_LOG) {
                System.out.printf(java.util.Locale.ROOT, "[ROAD] %s t=%.0f zone %d stuck at %d,%d %.0f tiles from its goal %d,%d (%s): takes %s%n",
                        b.name, w.time, b.zone + 1, (int) (u.x / ts), (int) (u.y / ts), d / ts, (int) (goalX / ts), (int) (goalY / ts), b.goal, how);
            }
        }
        trackT = w.time;
        return trackRoad || byRoad;
    }

    /**
     * Searches a walkable path (4-way, ignoring the packs it keeps away from) from its tile to its goal's, over the
     * box around both plus PATH_MARGIN tiles, at most PATH_R tiles from it, then (4.20.21, no way there) over the box
     * plus PATH_WIDE tiles, and keeps it (pathCells); out of reach, the path to the closest point it can reach. Rare
     * (once a stuck spell), so its cost does not matter.
     */
    private void longPath(World w, Unit u) {
        if (!longPath(w, u, PATH_MARGIN, PATH_R)) {
            longPath(w, u, PATH_WIDE, Integer.MAX_VALUE / 4);
        }
    }

    /** One search of {@link #longPath(World, Unit)}: the box's margin and reach in tiles. True when it reaches its goal. */
    private boolean longPath(World w, Unit u, int margin, int reach) {
        int ts = w.ts;
        var tm = w.gc.tileM;
        int zl = pathZoneLimit(u);
        int pc = (int) (u.x / ts), pr = (int) ((u.y - 2) / ts), gc = (int) (goalX / ts), gr = (int) ((goalY - 2) / ts);
        int x0 = Math.max(pc - reach, Math.min(pc, gc) - margin), x1 = Math.min(pc + reach, Math.max(pc, gc) + margin);
        int y0 = Math.max(pr - reach, Math.min(pr, gr) - margin), y1 = Math.min(pr + reach, Math.max(pr, gr) + margin);
        int wd = x1 - x0 + 1, ht = y1 - y0 + 1;
        int tx = Math.max(x0, Math.min(x1, gc)) - x0, ty = Math.max(y0, Math.min(y1, gr)) - y0;
        int[] prev = new int[wd * ht], queue = new int[wd * ht];
        Arrays.fill(prev, -2);
        int start = (pc - x0) + (pr - y0) * wd, goal = tx + ty * wd, best = start;
        int bestD = Math.abs(pc - x0 - tx) + Math.abs(pr - y0 - ty);
        prev[start] = -1;
        int head = 0, tail = 0;
        queue[tail++] = start;
        int[] ddx = {1, -1, 0, 0}, ddy = {0, 0, 1, -1};
        while (head < tail) {
            int cur = queue[head++];
            if (cur == goal) {
                best = goal;
                break;
            }
            int cx = cur % wd, cy = cur / wd;
            for (int k = 0; k < 4; k++) {
                int nx = cx + ddx[k], ny = cy + ddy[k];
                if (nx < 0 || ny < 0 || nx >= wd || ny >= ht) {
                    continue;
                }
                int idx = nx + ny * wd;
                if (prev[idx] != -2 || tm.isSolidTile(x0 + nx, y0 + ny) || tm.zoneAt(x0 + nx, y0 + ny) > zl) {
                    continue;
                }
                prev[idx] = cur;
                queue[tail++] = idx;
                int dd = Math.abs(nx - tx) + Math.abs(ny - ty);
                if (dd < bestD) {
                    bestD = dd;
                    best = idx;
                }
            }
        }
        int n = 0;
        for (int c = best; c >= 0; c = prev[c]) {
            n++;
        }
        pathCells = new int[n * 2];
        int i = n - 1;
        for (int c = best; c >= 0; c = prev[c], i--) {
            pathCells[i * 2] = x0 + c % wd;
            pathCells[i * 2 + 1] = y0 + c / wd;
        }
        pathIdx = 0;
        pathGoalX = goalX;
        pathGoalY = goalY;
        // Within 3 tiles counts: the goal tile itself can be solid
        return Math.abs(x0 + best % wd - gc) + Math.abs(y0 + best / wd - gr) <= 3;
    }

    /** 5.4.13 (GitHub #51): it stands in a zone it has not earned (past a side gate the player opened, after a chase). */
    private boolean astray(Unit u) {
        return b.adv.zoneAt(u.x, u.y) > b.earnedZone();
    }

    /**
     * 5.4.13 (GitHub #51): the highest zone its path searches cross: the one it earned, or the one it strayed into (it
     * walks out of it, never deeper). A rival hunting zone 1 crossed zones 2 and 3 when that was shorter, through the
     * side gate the player opened. Any zone while it follows or helps the player it is allied to.
     */
    private int pathZoneLimit(Unit u) {
        String g = b.goal;
        if (g != null && (g.startsWith("following") || g.startsWith("helping"))) {
            return Integer.MAX_VALUE;
        }
        return Math.max(b.earnedZone(), b.adv.zoneAt(u.x, u.y));
    }

    /** How many tiles past the border of its own zones it walks back to (5.4.13). */
    static final int BACK_INSIDE = 3;

    /**
     * 5.4.13 (GitHub #51): its way back from a zone it has not earned: the shortest walkable path (4-way, never deeper
     * into the zones it has not earned, at most PATH_R tiles from it) to BACK_INSIDE tiles inside one of its own zones,
     * kept as its long path. The point to walk to (world pixels), or null when there is none. Rare (astray, every
     * BACK_SEARCH s at most), so its cost does not matter.
     */
    private double[] wayBack(World w, Unit u, int earned) {
        int ts = w.ts;
        var tm = w.gc.tileM;
        int zl = Math.max(earned, b.adv.zoneAt(u.x, u.y));
        int r = PATH_R, wd = 2 * r + 1, pc = (int) (u.x / ts), pr = (int) ((u.y - 2) / ts);
        int[] prev = new int[wd * wd], queue = new int[wd * wd];
        byte[] inside = new byte[wd * wd];
        Arrays.fill(prev, -2);
        int start = r + r * wd, found = -1, head = 0, tail = 0;
        prev[start] = -1;
        queue[tail++] = start;
        int[] ddx = {1, -1, 0, 0}, ddy = {0, 0, 1, -1};
        while (head < tail) {
            int cur = queue[head++];
            if (inside[cur] >= BACK_INSIDE) {
                found = cur;
                break;
            }
            int cx = cur % wd, cy = cur / wd;
            for (int k = 0; k < 4; k++) {
                int nx = cx + ddx[k], ny = cy + ddy[k];
                if (nx < 0 || ny < 0 || nx >= wd || ny >= wd) {
                    continue;
                }
                int idx = nx + ny * wd, col = pc + nx - r, row = pr + ny - r;
                if (prev[idx] != -2 || tm.isSolidTile(col, row)) {
                    continue;
                }
                int z = tm.zoneAt(col, row);
                if (z > zl) {
                    continue;
                }
                prev[idx] = cur;
                inside[idx] = (byte) (z >= 0 && z <= earned ? inside[cur] + 1 : 0);
                queue[tail++] = idx;
            }
        }
        if (found < 0) {
            return null;
        }
        int n = 0;
        for (int c = found; c >= 0; c = prev[c]) {
            n++;
        }
        pathCells = new int[n * 2];
        int i = n - 1;
        for (int c = found; c >= 0; c = prev[c], i--) {
            pathCells[i * 2] = pc + c % wd - r;
            pathCells[i * 2 + 1] = pr + c / wd - r;
        }
        pathIdx = 0;
        pathGoalX = (pc + found % wd - r + 0.5) * ts;
        pathGoalY = (pr + found / wd - r + 0.8) * ts;
        return new double[]{pathGoalX, pathGoalY};
    }

    /**
     * Where to walk next on its long path:the first point ROAD_AHEAD tiles ahead of the path point nearest it; null
     * (and the path is dropped) once it is 20 tiles away from the path (a fight or a later trip took it elsewhere) or
     * within ROAD_AHEAD tiles of its end (from there it walks at its goal itself).
     */
    private double[] pathVia(Unit u, int ts) {
        double c = u.x / ts - 0.5, r = (u.y - 2) / ts - 0.5;
        int n = pathCells.length / 2, near = pathIdx;
        double nearD = Double.MAX_VALUE;
        for (int i = Math.max(0, pathIdx - 10); i < Math.min(n, pathIdx + 80); i++) {
            double dd = Math.hypot(pathCells[i * 2] - c, pathCells[i * 2 + 1] - r);
            if (dd < nearD) {
                nearD = dd;
                near = i;
            }
        }
        if (nearD > 20) {
            pathCells = null;
            pathGoalX = Double.NaN;
            return null;
        }
        pathIdx = near;
        int k = near;
        while (k < n - 1 && Math.hypot(pathCells[k * 2] - c, pathCells[k * 2 + 1] - r) < ROAD_AHEAD) {
            k++;
        }
        if (k == n - 1 && Math.hypot(pathCells[k * 2] - c, pathCells[k * 2 + 1] - r) < ROAD_AHEAD) {
            pathCells = null;
            pathGoalX = Double.NaN;
            return null;
        }
        return new double[]{(pathCells[k * 2] + 0.5) * ts, (pathCells[k * 2 + 1] + 0.8) * ts};
    }

    /** True when (x, y) is inside the radius of a pack it keeps away from and closer to it than it is now. */
    private boolean inAvoidZone(double x, double y, double[] startD) {
        for (int a = 0; a < startD.length; a++) {
            double d = Math.hypot(x - avoidZones[a * 3], y - avoidZones[a * 3 + 1]);
            if (d < avoidZones[a * 3 + 2] && d < startD[a]) {
                return true;
            }
        }
        return false;
    }

    /** Next point (world pixels) on a walkable path toward (tx, ty), or toward the closest reachable point. */
    private double[] navStep(World w, Unit u, double tx, double ty) {
        int ts = w.ts;
        var tm = w.gc.tileM;
        int zl = pathZoneLimit(u);
        int pc = (int) (u.x / ts), pr = (int) ((u.y - 2) / ts);
        int gx = Math.max(0, Math.min(NAV_N - 1, (int) (tx / ts) - pc + NAV_R));
        int gy = Math.max(0, Math.min(NAV_N - 1, (int) ((ty - 2) / ts) - pr + NAV_R));
        Arrays.fill(navPrev, -2);
        // Packs it keeps away from (4.11.1): no step that gets closer to one inside its radius (it may leave one)
        double[] startD = new double[avoidCount];
        for (int a = 0; a < avoidCount; a++) {
            startD[a] = Math.hypot(u.x - avoidZones[a * 3], u.y - avoidZones[a * 3 + 1]) - ts * 0.5;
        }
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
                if (navPrev[idx] != -2 || tm.isSolidTile(pc + nx - NAV_R, pr + ny - NAV_R) || tm.zoneAt(pc + nx - NAV_R, pr + ny - NAV_R) > zl
                        || inAvoidZone((pc + nx - NAV_R + 0.5) * ts, (pr + ny - NAV_R + 0.8) * ts, startD)) {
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
