package com.example.app.game.bots;

import com.example.app.core.Rgb;
import com.example.app.game.Abilities;
import com.example.app.game.AnimalType;
import com.example.app.game.Army;
import com.example.app.game.Behaviors;
import com.example.app.game.Merchants;
import com.example.app.game.Progression;
import com.example.app.game.Unit;
import com.example.app.game.Upgrade;
import com.example.app.game.WildPack;
import com.example.app.game.World;
import com.example.app.world.WorldInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TreeMap;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;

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
     * Fights a live bot picks: their side at most this share of its own (Lanchester), about 37% of its health lost. Live losses
     * are real (creatures fall, the army heals only with Rally), so it picks easier fights than the paper rule {@link
     * BotShaman#FIGHT_RATIO}; much lower, and it never climbs to the zone's stronger species.
     */
    static double LIVE_FIGHT_RATIO = Double.parseDouble(System.getProperty("jn.liveRatio", "0.6"));
    /** Fights against a calm passive pack with no neighbour, its army healthy. */
    static double PASSIVE_FIGHT_RATIO = Double.parseDouble(System.getProperty("jn.passiveRatio", "0.65"));
    /**
     * Astray in a zone it has not earned, the point inside its own zone it walks back to (NaN: not astray, or no way back
     * found), and when it searches again (every BACK_SEARCH s, or once it is there).
     */
    private double backX = Double.NaN, backY, backAt;
    static final double BACK_SEARCH = 10;
    /** An elite whose every way is blocked (BotWalk.blockedNear) is left for that long, seconds. */
    static final double SPOT_BLOCKED_WAIT = 300;

    private final BotShaman b;
    private double thinkTimer, lairWait;
    final BotWalk walk;
    private final BotDodge dodge;
    private WildPack prey;
    /** The elite or mini boss of its zone it would go for now (null: hunting makes it grow faster, or no odds are fair). */
    private AnimalType guard;
    /** The prey it stands by with no fight, since when. */
    private WildPack stallPrey;
    private double stallSince;
    private final ArrayList<Unit> scratch = new ArrayList<>();
    private double roamTimer, gatherTime, lastCampVisit;
    /** When it set off to a flock (-1: not on the way), and when it may try again after giving up. */
    private double shopSince = -1, shopRetry;
    static final double SHOP_GIVE_UP = 300;
    /**
     * At an empty lair or altar it waits for a guard back within LAIR_WAIT s, gives up after LAIR_GIVE_UP s and comes back
     * LAIR_RETRY s later (never a fight on paper while live).
     */
    static final double LAIR_WAIT = 15, LAIR_GIVE_UP = 60, LAIR_RETRY = 120;
    /** Tiles from the middle of a ring where it stands to call its guard back: well inside the smallest one. */
    static final double RING_STEP = 1.5;
    /** Within this many tiles of the grounds of the species it wants, it hunts what is around (beyond: only what is worth it). */
    static final double GROUNDS_TILES = 15;
    /** It looks for packs within PREY_TILES, and keeps the one it goes for up to PREY_KEEP_TILES. */
    static final double PREY_TILES = 28, PREY_KEEP_TILES = 32;

    /** Waits at an empty lair; true (and logged) once it gives up. */
    private boolean lairGivenUp(AnimalType guard) {
        lairWait += THINK;
        if (lairWait <= LAIR_GIVE_UP) {
            return false;
        }
        lairWait = 0;
        lairLog(guard, "not there after " + Math.round(LAIR_GIVE_UP) + " s, back in " + Math.round(LAIR_RETRY) + " s");
        return true;
    }

    private void lairLog(AnimalType guard, String what) {
        System.out.printf("[BOT] %s at the lair of %s: %s%n", b.name, guard == null ? "?" : guard.displayName, what);
    }
    /** Its creatures and heroes at its last thought (a rival that wipes them out beats it). */
    private int lastArmy;
    private boolean resting;
    private double lastCall = -99;
    private double traceT;
    private static final int BOT_TRACE = Integer.getInteger("jn.botTrace", -1);

    BotBrain(BotShaman b) {
        this.b = b;
        walk = new BotWalk(b);
        stronger = walk.stronger;
        dodge = new BotDodge(b);
    }

    /** Its goal point (world pixels, NaN: none), for the debug overlay. */
    public double goalX() {
        return walk.goalX;
    }

    public double goalY() {
        return walk.goalY;
    }

    public void reset() {
        walk.stay();
        sacrifice = false;
        sacrificePack = null;
        noSacrificeUntil = b.w.time + BotShaman.RESPAWN_SECONDS + SACRIFICE_PAUSE;
        prey = null;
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
        if (BotDodge.DODGE && !sacrifice) {
            if (b.dashTimer <= 0) {
                dodge.leaveBlast(w, u);
            }
            dodge.dodge(w, u);
        }
    }

    /** Its next step: through the blow about to hit its shaman hard, kiting, or on its way. */
    private void move(World w, Unit u, double dt) {
        Unit striker = b.dashCooldown <= 0 && !sacrifice ? dodge.blowArriving(w, u) : null;
        if (striker != null) {
            dash();
            dashedThrough = striker;
        }
        boolean dashes = b.dashTimer > 0;
        if (dashes) {
            b.dashTimer -= dt;
            u.moveSpeedMul *= 3.2;
        }
        if (dashes && dashedThrough != null) {
            u.moveToward(dashedThrough.x, dashedThrough.y);     // away from it, the charge would still come after the dash
        } else if (dashes || !kite(w, u)) {
            walk.step(w, u, dt);
        }
    }

    // ------------------------------------------------------------------ dying to reach its camp (user's strategy)

    /**
     * Test switch (-Djn.dieToCamp=1): far from its camp with ranks to buy, it lets a strong pack kill its shaman instead of
     * walking back. A death keeps its level: it costs its army (only its Companions come back
     * with it) and the respawn wait (10 s), and it comes back at its waystone camp at once to buy. 2 = only when its army is
     * down to half its cap or less (a death costs it little).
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
        // It comes back 15-45 tiles from the waystone of its furthest zone (BotShaman.spawnSpot): that one must be this camp.
        // Past zone 1 only: in zone 1 a death left it weaker (63 minutes for the zone, 47 without sacrifices)
        int fz = b.earnedZone();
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
            System.out.printf(Locale.ROOT, "[SACRIFICE] %s t=%.0f lv=%d army=%d camp=%.0f tiles pack=%s x%d%n", b.name, w.time,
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
        walk.avoidCount = 0;
        go(target.x, target.y, 0, Act.DIE, null);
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
        double bestDps = u.toughness() / SACRIFICE_KILL;
        for (WildPack p : w.packs) {
            Unit l = p.leader();
            if (l == null || l.boss || p.returning || l.distanceTo(u) > w.ts * SACRIFICE_TILES) {
                continue;
            }
            double dps = 0;
            for (Unit m : p.members) {
                if (!m.dead) {
                    dps += m.blow() / m.atkInterval;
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
     * Test switches (goal 2): a camp trip for ranks from within this many tiles, or from anywhere this long after the last (12
     * minutes, was 4: the camp is up to 1,100 tiles from the far end of zone 2, 8 minutes there and back).
     */
    static final double CAMP_TILES = Double.parseDouble(System.getProperty("jn.campTiles", "70"));
    static final double CAMP_EVERY = Double.parseDouble(System.getProperty("jn.campEvery", "720"));

    // Test log (autopilot only): one [FIGHT] line per fight with what it predicted and what it cost
    static final boolean FIGHT_LOG = System.getProperty("jn.autopilot") != null;
    private boolean fightOn;
    private int fightQuiet, fT, fL, fA;
    private double fK;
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
            TreeMap<String, Integer> sp = new TreeMap<>();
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
                    sim.addFoe(c);
                }
            }
            double v = simValue(u);
            fWhat += String.format(Locale.ROOT, " sim[lost=%d won=%b v=%.0f]", sim.lost, sim.won, v);
        } else if (fightOn) {
            fightQuiet = n == 0 ? fightQuiet + 1 : 0;
            if (fightQuiet >= 3 || u.dead) {
                fightOn = false;
                System.out.printf(Locale.ROOT,
                        "[FIGHT] %s t=%.0f lv=%d %s r=%.2f army %d->%d kills=%.1f tamed=%d lost=%d hp %.0f->%.0f/%.0f %.0fs %s%n",
                        b.name, w.time, b.level, fWhat, fRatio, fA, b.army.minions.size(), b.kills - fK, b.dbgTamed - fT,
                        b.dbgLost - fL, fHp, u.hp, u.maxHp, w.time - fT0, b.goal);
            }
        }
    }

    /**
     * Its last creatures fell with a hostile rival bot close by that still has some: it is beaten and their fight is over
     * (Diplomacy.beaten), as the loser of a duel far away.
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

    /** What it does until its next thought: the first of these that applies, the most urgent first. */
    private void think(World w, Unit u) {
        if (FIGHT_LOG) {
            fightLog(w, u);
        }
        guard = b.nextGuard();
        WildPack danger = dangerousPack(w, u);
        armyFell(w, u);
        noteSpecialFight(w, u);
        if (sacrifice && sacrificeStep(w, u)) {
            return;
        }
        trace(w, u);
        boolean duel = w.diplomacy.duels(b);        // the fight of its challenge: it never runs from it
        if (fetchPotion() || flee(w, u, duel) || stepBack(w, u) || avoidShaman(w, u) || !duel && fallBack(w, u)) {
            useAbilities(w, u);
            return;
        }
        if (!duel && keepAway(w, u, danger)) {
            return;
        }
        useAbilities(w, u);
        if (fight(w, u) || attackShaman(w, u)) {
            return;
        }
        int awaited = w.diplomacy.awaited(b.team);
        if (awaited >= 0) {     // it challenged that side: it stays where they met until the fight
            stay(Act.AWAIT, w.diplomacy.name(awaited));
            return;
        }
        if (goHunting(w)) {
            return;
        }
        Unit ally = w.diplomacy.shamanUnit(w.diplomacy.following(b));
        if (ally != null && helpAlly(w, u, ally) || walkBack(w, u, ally != null) || visitCamp(w, u) || visitShop(w, u)
                || goToGate(w) || goToBoss(w, u) || goToNextZone(w) || goToGuard(w, u) || rest(w, u) || goBackToFarm(w)) {
            return;
        }
        huntOrRoam(w, u);
    }

    /** The [LUCK] log of its fights with its zone's elites, mini bosses and boss. */
    private void noteSpecialFight(World w, Unit u) {
        b.checkLuck(THINK);
        for (WildPack p : w.packs) {
            Unit l = p.leader();
            if (l != null && p.aggro && (l.type.isElite() || l.boss) && !l.type.isLegend() && l.type.zone == b.zone
                    && l.distanceTo(u) < w.ts * 7) {
                b.noteSpecialFight(l);
                break;
            }
        }
    }

    /** Test log: -Djn.botTrace=<bot index>, every second (every thought under 60% health). */
    private void trace(World w, Unit u) {
        if (BOT_TRACE != b.index || (traceT -= THINK) > 0 && u.hpRatio() >= 0.6) {
            return;
        }
        traceT = 1;
        int ts = w.ts;
        Unit tn = w.nearestFoe(u, ts * 12, w.hostileMask(b.team), null, 0);
        System.out.printf(Locale.ROOT,
                "[TRACE] t=%.1f %s pos=%.1f,%.1f goal=%.1f,%.1f hp=%.2f army=%d ah=%.2f threat=%.2f near=%s@%.1f side=%.0fx%.0f%n", w.time, b.goal, u.x / ts, u.y / ts, walk.goalX / ts, walk.goalY / ts, u.hpRatio(),
                b.army.minions.size(), armyHealth(), threatRatio(w, u), tn == null ? "-" : tn.type == null ? "shaman" : tn.type.id,
                tn == null ? 0 : tn.distanceTo(u) / ts, b.side()[0], b.side()[1]);
    }

    /** Hurt, with a potion on the ground close by: it walks over it. */
    private boolean fetchPotion() {
        double[] potion = b.potionToFetch();
        if (potion == null) {
            return false;
        }
        go(potion[0], potion[1], 0, Act.GO, "a potion");
        return true;
    }

    /** Badly hurt: a potion, else away from what is close, but never out of its duel. */
    private boolean flee(World w, Unit u, boolean duel) {
        if (u.hpRatio() >= 0.35) {
            return false;
        }
        if (b.potions > 0) {
            b.potions--;
            u.hp = Math.min(u.maxHp, u.hp + u.maxHp * 0.4);
            w.effects.ring(u.x, u.y, 4, w.ts * 1.2, Rgb.of(120, 255, 150), 0.4);
            return false;
        }
        if (duel || w.nearestFoe(u, w.ts * 8, w.hostileMask(b.team), null, 0) == null) {
            return false;
        }
        retreat(w, u, Act.FLEE, null);
        return true;
    }

    /**
     * Hit while its army fights: its shaman steps back behind its creatures before it is in danger. A level 1-2 shaman has 100
     * health: two sparrows or bees kill it in a few seconds, even in a fight it wins.
     */
    private boolean stepBack(World w, Unit u) {
        double incoming = alone() ? 0 : incomingDps(w, u);
        if (incoming <= 0 || u.toughness() / incoming >= 6 && u.hpRatio() >= 0.6) {
            return false;
        }
        double[] p = behindArmy(w, u);
        if (p == null) {
            return false;
        }
        if (u.toughness() / incoming < 1.5 && b.dashCooldown <= 0) {
            dash();
        }
        go(p[0], p[1], w.ts * 0.4, Act.STEP_BACK, null);
        return true;
    }

    /** A kind bot keeps away from whoever attacked it. */
    private boolean avoidShaman(World w, Unit u) {
        int avoid = w.diplomacy.avoiding(b), ts = w.ts;
        if (avoid < 0) {
            return false;
        }
        double[] p = w.diplomacy.position(avoid);
        double ax = u.x - p[0], ay = u.y - p[1], ad = Math.max(1, Math.hypot(ax, ay));
        go(u.x + ax / ad * ts * 8, u.y + ay / ad * ts * 8, ts * 0.5, Act.AVOID, w.diplomacy.name(avoid));
        return true;
    }

    /**
     * Outmatched: what is close and hostile would beat it (the fight ratio, with a margin over the hunts it picks so a hunt
     * never turns into a retreat), so it falls back to its camp. Only when its creatures can outrun what is after them (or it
     * is alone): slow creatures falling back are caught and die without hitting back, so they fight on (its shaman steps back,
     * and runs once they fall). Not in a special fight it chose at fair odds while its army stands (it fights it out like a
     * player).
     */
    private boolean fallBack(World w, Unit u) {
        double threat = threatRatio(w, u);
        boolean alone = alone();
        if (threat <= RETREAT_RATIO || !(alone || threat > 3 || armyOutruns(w, u)) || !alone && b.committed()) {
            return false;
        }
        retreat(w, u, Act.RETREAT, null);
        return true;
    }

    /**
     * An aggressive pack it cannot beat is close: it keeps away before the pack notices it (5 tiles). In the middle of a fight
     * only from a guard that would beat it and is not after it yet: from one creature to the next, its fights led it to the
     * boss's feet.
     */
    private boolean keepAway(World w, Unit u, WildPack danger) {
        if (danger == null || !alone() && (armyEngaged() || fightFoe(w, u) != null)
                && (!stronger.contains(danger.leader()) || afterIt(danger))) {
            return false;
        }
        if (alone()) {
            // Alone it runs for its camp (roaming packs keep out of the camp area) and dashes when caught
            retreat(w, u, Act.AVOID, danger.type.displayName);
        } else {
            double[] e = escapePoint(w, u);
            go(e[0], e[1], w.ts * 0.5, Act.AVOID, danger.type.displayName);
        }
        return true;
    }

    /**
     * Already fighting near its shaman: it stays in the fight. The foe its creatures fight (or that hit them in the
     * last 3 s) wherever it is, so its shaman never walks off mid-fight (to its camp, to the next hunt): its creatures are
     * leashed after it and die from behind.
     */
    private boolean fight(World w, Unit u) {
        int ts = w.ts;
        Unit near = fightFoe(w, u);
        if (near == null && armyEngaged()) {
            near = w.nearestFoe(u, ts * 8, w.hostileMask(b.team), null, 0);   // 8 tiles, its creatures fight up to 8.5 tiles from it
            if (near != null && outOfReach(w, near)) {
                near = null;
            }
        }
        if (near == null) {
            return false;
        }
        if (futile(w, near)) {
            leavesLog(w, near, "not hurt");
            return false;
        }
        // With an army its shaman stays just behind it (the way a player plays), alone it fights in reach. Half a tile behind
        // its reach, so its whole army is in reach of the foe: creatures engage hostiles within 5.5 tiles of themselves and its
        // rear ranks stood out of the fight. Hurt, 2 tiles.
        double back = near.blow() > u.toughness() * HARD_HIT ? STAND_HARD_TILES : u.hpRatio() > 0.7 ? STAND_TILES : STAND_HURT_TILES;
        go(near.x, near.y, alone() ? u.reach : u.reach + ts * back, Act.FIGHT, null);
        return true;
    }

    private void leavesLog(World w, Unit foe, String why) {
        if (FIGHT_LOG) {
            System.out.printf(Locale.ROOT, "[BOT] %s t=%.0f leaves %s at %d,%d alone: %s for %.0f s, out of reach%n",
                    b.name, w.time, foe.type != null ? foe.type.displayName
                            : "a shaman", (int) (foe.x / w.ts), (int) (foe.y / w.ts), why, FUTILE_S);
        }
    }

    /**
     * A rival shaman it attacks, challenged, holds a grudge against, or its employer's enemy: after its shaman. Only with
     * creatures and about its foe's power (it rebuilds first; close by it still defends itself), but its own duel, to the end.
     */
    private boolean attackShaman(World w, Unit u) {
        Diplomacy dip = w.diplomacy;
        int foe = dip.huntTarget(b);
        Unit f = dip.shamanUnit(foe);
        if (f == null || f.distanceTo(u) >= w.ts * 40 || b.army.minions.isEmpty() && !dip.duels(b)
                || !dip.dares(b, foe) && f.distanceTo(u) >= w.ts * 4) {
            return false;
        }
        go(f.x, f.y, u.reach * 0.9, Act.ATTACK, dip.name(foe));
        return true;
    }

    /** Hired against a rival that is not here: it leaves its employer's side and goes to where that one is. */
    private boolean goHunting(World w) {
        int foe = w.diplomacy.huntJob(b.team);
        double[] at = foe < 0 ? null : w.diplomacy.position(foe);
        if (at == null || !w.diplomacy.dares(b, foe)) {
            return false;
        }
        go(at[0], at[1], w.ts * 3, Act.SEEK, w.diplomacy.name(foe));
        return true;
    }

    /** An ally of the player stays close to him and fights at his side. */
    private boolean helpAlly(World w, Unit u, Unit ally) {
        int ts = w.ts;
        String name = w.diplomacy.name(w.diplomacy.following(b));
        Unit foe = w.nearestFoe(ally, ts * 7, w.hostileMask(b.team), null, 0);
        if (foe != null) {
            go(foe.x, foe.y, u.reach, Act.HELP, name);
            return true;
        }
        if (ally.distanceTo(u) > ts * 5) {
            go(ally.x, ally.y, ts * 3, Act.FOLLOW, name);
            return true;
        }
        return false;
    }

    /**
     * Astray: in a zone it has not earned, or far behind its own (past an open side gate, after a chase) it walks back to its own zone by
     * the shortest way before anything else: the road, one chain through every zone, would lead it through others, where it
     * would hunt and lose its army. Not while it follows the player it is allied to.
     */
    private boolean walkBack(World w, Unit u, boolean allied) {
        int earned = b.earnedZone();
        boolean behind = b.ledBack();
        if (allied || b.adv.zoneAt(u.x, u.y) <= earned && !behind) {
            backX = Double.NaN;
            backAt = 0;
            return false;
        }
        if (w.time >= backAt) {
            backAt = w.time + BACK_SEARCH;
            double[] p = walk.wayBack(w, u, behind ? b.zone : 0, earned);
            backX = p == null ? Double.NaN : p[0];
            backY = p == null ? 0 : p[1];
        }
        if (Double.isNaN(backX)) {
            return false;
        }
        go(backX, backY, w.ts * 0.6, Act.WALK_BACK, b.adv.zoneAt(backX, backY) + 1);
        return true;
    }

    /**
     * Its camp: ranks to buy or heroes to deploy. From anywhere in its zone when the trip is worth it (new heroes adding a
     * fifth of its power, or ranks to buy 12 minutes after its last visit): far bots on paper deploy and buy at once, live bots
     * hunting at the far end of zone 1 never went back (rabbit and squirrel heroes left unused).
     */
    private boolean visitCamp(World w, Unit u) {
        double[] camp = b.canBuy() || b.heroesToDeploy() ? nearestCamp() : null;
        if (camp == null) {
            return false;
        }
        int ts = w.ts;
        double d = camp[2] * ts;   // Along the road
        if (d >= ts * CAMP_TILES && b.heroGain() <= 0.2 * b.power() && !(b.canBuy() && w.time - lastCampVisit > CAMP_EVERY)) {
            return false;
        }
        if (d < ts * 3) {
            lastCampVisit = w.time;
            b.buyUpgrades();
            b.deployHeroes();
            return false;
        }
        if (DIE_TO_CAMP <= 0 || d <= ts * CAMP_TILES || !startSacrifice(w, u, camp)) {
            go(camp[0], camp[1], ts * 2, Act.GO, "its camp");
        }
        return true;
    }

    /**
     * Armor and staff: a flock roosting in its zone sells a piece it wants and can pay for; it gives up after SHOP_GIVE_UP
     * seconds on the way (a roost it cannot reach) and tries again later.
     */
    private boolean visitShop(World w, Unit u) {
        int shop = w.time < shopRetry ? -1 : b.shopFlock();
        if (shop < 0) {
            shopSince = -1;
            return false;
        }
        Merchants m = b.adv.merchants();
        double fx = m.x(shop), fy = m.y(shop);
        if (u.distanceTo(fx, fy) < Merchants.TRADE_TILES * w.ts) {
            b.buyPieces(b.zone);
            shopSince = -1;
            return false;
        }
        if (shopSince < 0) {
            shopSince = w.time;
        }
        if (w.time - shopSince < SHOP_GIVE_UP) {
            go(fx, fy, w.ts * 2, Act.GO, "the " + Merchants.NAMES[shop]);
            return true;
        }
        System.out.printf("[BOT] %s gave up reaching the %s%n", b.name, Merchants.NAMES[shop]);
        shopSince = -1;
        shopRetry = w.time + SHOP_GIVE_UP * 3;
        return false;
    }

    /**
     * By an empty lair (rivals that are live do everything the player does): waited at, never settled on paper; the guard
     * appears beside a live shaman once its 5 minutes are over, a boss or mini boss as soon as it is called back (BossCall). An
     * elite back later, or a guard not there after LAIR_GIVE_UP: true, and `later` is told when to try again.
     */
    private boolean leavesLair(AnimalType guard, double left, DoubleConsumer later) {
        if (left > LAIR_WAIT && guard.isElite()) {
            lairWait = 0;
            later.accept(left);
            lairLog(guard, "back in " + Math.round(left) + " s");
            return true;
        }
        if (lairGivenUp(guard)) {
            later.accept(LAIR_RETRY);
            return true;
        }
        return false;
    }

    /** Fights a guard that stands by its lair at (x, y), else walks there; by the empty lair it waits, or gives up ({@link #leavesLair}). */
    private void goToLair(World w, Unit u, Unit guard, double x, double y, AnimalType type, String name, DoubleSupplier left,
                          DoubleConsumer later) {
        int ts = w.ts;
        if (guard != null) {
            lairWait = 0;
            go(guard.x, guard.y, u.reach, Act.FIGHT, guard.type.displayName);
        } else if (Math.hypot(x - u.x, y - u.y) >= ts * 8 || !leavesLair(type, left.getAsDouble(), later)) {
            // Inside the ring of stones, where a guard that fell is called back
            go(x, y + ts * RING_STEP, ts * 0.6, Act.GO, name);
        }
    }

    private boolean goToBoss(World w, Unit u) {
        int z = b.zone, ts = w.ts;
        WorldInfo info = b.adv.info();
        if (!(b.bossReady() || b.bossAgain()) || z >= info.boss.length || info.boss[z] == null) {
            return false;
        }
        double x = (info.boss[z][0] + 0.5) * ts, y = (info.boss[z][1] + 0.5) * ts;
        goToLair(w, u, bossNear(w, x, y), x, y, AnimalType.bossOfZone(z), "the boss of zone " + (z + 1),
                () -> b.adv.bossRespawnLeft(z), b::bossLater);
        return true;
    }

    /** The guard when it stands within its hunting range of its place. */
    private static Unit near(World w, Unit guard, double x, double y) {
        return guard != null && Math.hypot(guard.x - x, guard.y - y) < w.ts * (World.HUNT_AWAY_TILES + 2) ? guard : null;
    }

    /** The elite or mini boss that makes it grow faster than hunting, at its spot, side gate or lair. */
    private boolean goToGuard(World w, Unit u) {
        AnimalType type = guard;
        int[] spot = type == null ? null : b.lairOf(type);
        if (spot == null) {
            return false;
        }
        int ts = w.ts, index = spot[0];
        double x = (spot[1] + 0.5) * ts, y = (spot[2] + 0.8) * ts;
        // Packs it keeps away from block every way there (a minute of stuck spells): that one later
        if (walk.blockedNear(x, y, ts)) {
            b.guardLater(type, SPOT_BLOCKED_WAIT);
            if (FIGHT_LOG) {
                System.out.printf(Locale.ROOT, "[ROAD] %s t=%.0f zone %d blocked on the way to %s: back to it in %.0f s%n",
                        b.name, w.time, b.zone + 1, type.displayName, SPOT_BLOCKED_WAIT);
            }
            return false;
        }
        Unit there = type.isElite() ? b.adv.spotEliteUnit(index) : b.adv.guardUnit(index);
        goToLair(w, u, near(w, there, x, y), x, y, type, type.displayName,
                () -> type.isElite() ? b.adv.spotEliteRespawnLeft(index) : b.adv.guardRespawnLeft(index), s -> b.guardLater(type, s));
        return true;
    }

    /** With the key of a gate of its zone, it walks up to it ({@link GateKeys} opens it). */
    private boolean goToGate(World w) {
        WorldInfo.Gate gate = b.gateToOpen();
        int[] at = gate == null ? null : b.adv.beforeGate(gate);
        if (at == null) {
            return false;
        }
        go((at[0] + 0.5) * w.ts, (at[1] + 0.5) * w.ts, w.ts * 0.5, Act.GO, "the gate to zone " + (gate.b + 1));
        return true;
    }

    private boolean goToNextZone(World w) {
        int[] e = b.wantsNextZone() ? b.adv.entrance(b.zone + 1) : null;
        if (e == null) {
            return false;
        }
        b.goesOn();
        // Onto the entrance tile itself (within 2 tiles, it often stopped on the near side of the border and stood there)
        go((e[0] + 0.5) * w.ts, (e[1] + 0.5) * w.ts, w.ts * 0.35, Act.TRAVEL, b.zone + 2);
        return true;
    }

    /** Its shaman heals out of combat, so it waits before the next hunt; also while its army is worn, for Rally. */
    private boolean rest(World w, Unit u) {
        double army = armyHealth();
        resting = u.hpRatio() < (resting ? 0.8 : 0.45) || army < (resting ? REST_UNTIL : REST_BELOW);
        if (resting) {
            if (w.nearestFoe(u, w.ts * 9, w.hostileMask(b.team), null, 0) != null) {
                retreat(w, u, Act.REST, null);
            } else {
                stay(Act.REST, null);
            }
        }
        return resting;
    }

    /**
     * Nothing in its zone it can farm (back at a waystone without the boss copies): it walks back to the grounds of the
     * strongest species it beats in the nearest zone before.
     */
    private boolean goBackToFarm(World w) {
        int z = b.farmZone();
        int[] g = z < b.zone ? b.adv.groundsOf(b.farmSpecies(z, LIVE_FIGHT_RATIO, PASSIVE_FIGHT_RATIO), z) : null;
        if (g == null) {
            return false;
        }
        b.turnsBack();
        go((g[0] + 0.5) * w.ts, (g[1] + 0.8) * w.ts, w.ts * 4, Act.WALK_BACK, z + 1);
        return true;
    }

    /**
     * Species live along the zone's road, the weakest at its entrance: like a player it walks on to the grounds of the
     * strongest species it beats (the paper rule) when what is around is much weaker.
     */
    private void huntOrRoam(World w, Unit u) {
        int ts = w.ts;
        AnimalType want = b.farmSpecies(b.zone, LIVE_FIGHT_RATIO, PASSIVE_FIGHT_RATIO);
        // Picked again at every thought out of a fight (the best one changes as it walks)
        if (prey == null || prey.isEmpty() || prey.leader() == null || !w.packs.contains(prey) || !armyEngaged()) {
            prey = pickPrey(w, u);
        }
        int[] tile = b.adv.groundsOf(want, b.zone);
        double[] grounds = tile == null ? null : new double[]{(tile[0] + 0.5) * ts, (tile[1] + 0.8) * ts};
        if (prey != null && !tooWeak(w, want, grounds)) {
            hunt(w, u);
        } else if (grounds != null && Math.hypot(grounds[0] - u.x, grounds[1] - u.y) > ts * GROUNDS_TILES) {
            go(grounds[0], grounds[1], ts * 4, Act.HEAD, want.displayName + " grounds");
        } else {
            roam(u, grounds, ts);
        }
    }

    /**
     * Its prey is not worth staying for: it stands away from the grounds of the species it wants, and is worth less than a
     * quarter of a pack there (rungs were compared, a rat pack 1.5 rungs under the frogs kept it among the mice and rats), or
     * is much weaker. A pack after it is fought. Judged by where the pack stands, not its shaman: a weak pack just past the
     * limit was hunted from inside it and dropped from outside, every 0.4 s, for seconds on end.
     */
    private boolean tooWeak(World w, AnimalType want, double[] grounds) {
        Unit leader = prey.leader();
        if (grounds == null || leader == null || Math.hypot(grounds[0] - leader.x, grounds[1] - leader.y) <= w.ts * GROUNDS_TILES) {
            return false;
        }
        return !afterIt(prey) && preyValue < 0.25 * Math.max(1, Math.round(want.averagePack()))
                * b.growth.ofCreature(want, b.army.minions.size() < b.armyCap(), b.growth.weakest())
                || prey.type.rung < want.rung - 1.5 * Progression.meanStep(b.zone);
    }

    private static boolean afterIt(WildPack p) {
        return p.aggro && p.angryAtPlayer;
    }

    private void hunt(World w, Unit u) {
        int ts = w.ts;
        Unit leader = prey.leader();
        double d = leader.distanceTo(u);
        if (gathers(u, d, ts)) {
            gatherTime += THINK;
            stay(Act.GATHER, prey.type.displayName);
            return;
        }
        double stop = b.army.minions.isEmpty() ? u.reach : u.reach + ts * 3.5;
        // By its prey for FUTILE_S with no fight: the pack is out of reach and left alone for OUT_OF_REACH_S. A rival stood 4
        // tiles from a Troll across a rock wall in zone 6 for 33 game hours, "hunting Troll": no line of sight, so its
        // creatures never went for it, and no fight began for the rule of fights (futile) to end
        if (d > stop + ts || armyEngaged()) {
            stallPrey = null;
        } else if (stallPrey != prey) {
            stallPrey = prey;
            stallSince = w.time;
        } else if (w.time - stallSince >= FUTILE_S) {
            leavesLog(w, leader, "no fight by it");
            leaveAlone(w, leader);
            stallPrey = null;
            prey = null;
            return;
        }
        go(leader.x, leader.y, stop, Act.HUNT, prey.type.displayName);
    }

    /**
     * Gather first: its creatures string out behind it on the way, and the first to arrive took the whole pack's bites; it
     * waits (3 s at most) out of their reach so they arrive together.
     */
    private boolean gathers(Unit u, double preyDistance, int ts) {
        if (preyDistance > ts * 14) {
            gatherTime = 0;
            return false;
        }
        return !afterIt(prey) && preyDistance > ts * 6 && walk.trailing(u, ts * 6) >= 0.25 && gatherTime < 5
                || preyDistance > ts * 7 && preyDistance <= ts * 10 && !b.army.minions.isEmpty() && walk.armySpread(u) > ts * 2.5
                        && gatherTime < 3;
    }

    private void roam(Unit u, double[] grounds, int ts) {
        roamTimer -= THINK;
        if (!Double.isNaN(walk.goalX) && roamTimer > 0 && Math.hypot(walk.goalX - u.x, walk.goalY - u.y) >= ts) {
            return;
        }
        roamTimer = 8;
        double a = Math.random() * Math.PI * 2, r = ts * (6 + Math.random() * 10), ox = u.x, oy = u.y;
        if (b.army.minions.isEmpty()) {
            // No army yet: it stays around its camp, away from the dangerous packs
            double[] camp = nearestCamp();
            if (Math.hypot(camp[0] - u.x, camp[1] - u.y) > ts * 12) {
                ox = camp[0];
                oy = camp[1];
                r = ts * 4;
            }
        } else if (grounds != null) {
            // Near the grounds it wants, it wanders among them (around itself it crossed the limit and turned back)
            ox = grounds[0];
            oy = grounds[1];
            r = ts * (3 + Math.random() * 9);
        }
        go(ox + Math.cos(a) * r, oy + Math.sin(a) * r, ts, Act.ROAM, null);
    }

    private boolean alone() {
        return b.army.minions.isEmpty() && b.army.heroes.isEmpty();
    }

    private void go(double x, double y, double range, Act act, Object of) {
        walk.to(x, y, range);
        b.doing(act, of);
    }

    private void stay(Act act, Object of) {
        walk.stay();
        b.doing(act, of);
    }

    /**
     * The hostile nearest its shaman that one of its creatures fights, or that hit one of them in the last 3 s. Not one that takes no notice
     * of its side, which it cannot hurt: the player's creatures strike those too, and his bot stood by them for two hours.
     */
    private Unit fightFoe(World w, Unit u) {
        Unit best = null;
        double bd = w.ts * 14;
        for (int i = 0; i < b.army.minions.size() + b.army.heroes.size(); i++) {
            Unit m = i < b.army.minions.size() ? b.army.minions.get(i) : b.army.heroes.get(i - b.army.minions.size());
            Unit t = m.target != null && !m.target.dead ? m.target
                    : m.combatTimer < 3 && m.lastAttacker != null && !m.lastAttacker.dead && m.lastAttacker.team != b.team
                            ? m.lastAttacker : null;
            if (t != null && t.distanceTo(u) < bd && !outOfReach(w, t) && !w.ignores(t, u)) {
                bd = t.distanceTo(u);
                best = t;
            }
        }
        return best;
    }

    /** Seconds of a fight in which its foe is never hurt before it leaves that foe (nobody hurt; the foe may hit back). */
    static final double FUTILE_S = 20;
    /** Seconds it then leaves that foe alone. */
    static final double OUT_OF_REACH_S = 120;
    private final Unit[] outOfReach = new Unit[4];
    private final double[] outOfReachUntil = new double[4];
    private Unit fightUnit;
    private double fightSince, fightSeen = -99;

    /** A foe it left alone a short while ago ({@link #futile}). */
    private boolean outOfReach(World w, Unit t) {
        for (int i = 0; i < outOfReach.length; i++) {
            // With it the rest of its pack that nobody hurts either: a large pack across a wall held it one by one for good
            Unit far = outOfReach[i];
            if (far != null && w.time < outOfReachUntil[i]
                    && (far == t || t.pack != null && t.pack == far.pack && t.hurtTimer >= FUTILE_S)) {
                return true;
            }
        }
        return false;
    }

    /**
     * It has fought this foe for FUTILE_S without hurting it: the foe is out of reach (across a thin rock wall, or a ranged
     * creature shooting from a spot its creatures cannot get to), so it leaves it alone for OUT_OF_REACH_S (true). Without it,
     * rivals stood in such a fight for up to 60 game hours. The foe's own hits do not count (its {@link Unit#hurtTimer}, not
     * its combat timer).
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

    /** It leaves this foe alone for OUT_OF_REACH_S (its oldest such foe is forgotten). */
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
     * The pack worth the most that it takes on, nearest first: the fight against it and the packs within 7 tiles of it (they
     * join in) has a ratio of at most {@link BotShaman#FIGHT_RATIO}, the paper rule.
     */
    private WildPack pickPrey(World w, Unit u) {
        double[] mine = b.side();
        double ah = armyHealth();
        Growth.Weakest weakest = b.growth.weakest();
        boolean room = b.army.minions.size() < b.armyCap();
        preyValue = 0;
        WildPack best = null;
        double bestScore = 0;
        boolean eliteOk = b.eliteFair();    // An elite of its zone at fair odds is fought whatever the ratio says
        int earned = b.earnedZone();
        for (WildPack p : w.packs) {
            Unit l = p.leader();
            if (!mayHunt(w, u, p, l, earned)) {
                continue;
            }
            boolean calm = loadFight(w, u, p, l);
            // A calm passive pack alone (no neighbour joins, it does not come at it) is fought on its own terms, with its army
            // gathered and healthy: a higher ratio
            double limit = calm && ah >= 0.8 ? PASSIVE_FIGHT_RATIO : LIVE_FIGHT_RATIO;
            boolean elite = eliteOk && l.type.isElite() && l.type.zone == b.zone && ah >= 0.8;
            if (foes.ratio(mine, u) > limit && !elite) {
                continue;
            }
            // Worth = what the fight brings (tamed power over its weakest creature, experience), not the pack's power: mice and
            // rats bring nothing to an army of sparrows, and it hunted them three fights in four
            double value = 0, power = 0;
            for (WildPack q : fighting) {
                for (Unit m : q.members) {
                    if (!m.dead) {
                        value += b.growth.ofCreature(m.type, room, weakest);
                        power += Army.power(m);
                    }
                }
            }
            double score = (value + power * 0.001) / (1 + l.distanceTo(u) / (w.ts * 6));
            if (score > bestScore) {
                bestScore = score;
                best = p;
                preyValue = value;
            }
        }
        return best;
    }

    /** Whether pack p (leader l) may be its prey at all: no boss, close enough, in a zone it has earned, within its reach. */
    private boolean mayHunt(World w, Unit u, WildPack p, Unit l, int earned) {
        if (l == null || p.returning || p.type.boss || l.boss) {
            return false;
        }
        // The pack it already goes for is kept up to 32 tiles (a pack drifting about 28 tiles off was picked and
        // dropped every 0.4 s). What ignores its side heals faster than it can hurt it. Never a hunt across the border of a
        // zone it has not earned. Not a pack it left alone a short while ago (out of reach)
        return l.distanceTo(u) <= w.ts * (p == prey ? PREY_KEEP_TILES : PREY_TILES) && !w.ignores(l, u) && b.adv.zoneAt(l.x, l.y) <= earned
                && !outOfReach(w, l) && !besideStronger(w, l);
    }

    /** Pack p and those close enough to join its fight, their creatures loaded in `foes`; true when p is calm, passive and alone. */
    private boolean loadFight(World w, Unit u, WildPack p, Unit l) {
        boolean calm = !p.aggro;
        foes.reset();
        fighting.clear();
        for (WildPack q : w.packs) {
            Unit ql = q.leader();
            if (ql == null || q != p && (ql.distanceTo(l) >= w.ts * 9 || w.ignores(ql, u))) {
                continue;
            }
            calm &= q == p && !ql.type.aggressive && !ql.type.isElite();
            fighting.add(q);
            for (Unit m : q.members) {
                if (!m.dead) {
                    foes.add(m, 1);
                }
            }
        }
        return calm;
    }

    private final ArrayList<WildPack> fighting = new ArrayList<>();

    /** The fight estimate says its army loses to pack p alone, or loses more than half its creatures. */
    private boolean simLoses(Unit u, WildPack p) {
        simMine(u);
        int n = sim.mine;
        if (n == 0) {
            return false;
        }
        for (Unit m : p.members) {
            if (!m.dead) {
                sim.addFoe(m);
            }
        }
        sim.run();
        return !sim.won || sim.lost + sim.heroesLost > Math.max(2, n * 0.5);
    }

    /** What the best prey found is worth ({@link Growth#ofCreature} of its creatures). */
    private double preyValue;

    private final FightSim sim = new FightSim();

    /** Loads its side (current health) into the fight estimate: its shaman stays behind its creatures. */
    private void simMine(Unit u) {
        double lasts = 1 / b.bonus().damageTaken(), speed = b.bonus().attackSpeed();
        sim.clear();
        for (Unit m : b.army.minions) {
            if (!m.dead) {
                sim.addMine(m.toughness() * lasts, m.force() / m.atkInterval * speed, Army.power(m), false);
            }
        }
        for (Unit h : b.army.heroes) {
            if (!h.dead) {
                sim.addMine(h.toughness() * lasts, h.force() / h.atkInterval * speed, Army.power(h), true);
            }
        }
        sim.shamanHp = u.toughness() * lasts;
        sim.shamanDps = sim.mine == 0 ? u.force() / u.atkInterval * speed : 0;
    }

    /**
     * What a fight against the foes loaded in the estimate is worth: the power of the creatures it expects to tame (its capture
     * chance on each kill, into a free slot or over its weakest creature) minus the power of the creatures it expects to lose
     * (a hero comes back: a fifth), plus the experience as a share of its next level. NaN when it would not take the fight:
     * lost, its shaman hit for 30% of its health, or 40% of its creatures lost.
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
        if (!sim.won || sim.shamanLoss > u.toughness() * 0.3 || sim.lost > Math.max(1, n * 0.4)) {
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
            xp += b.xpOf(t);
            double tp = BotShaman.tamedPower(t), c = b.captureChance(t);
            if (slots > 0) {
                tame += c * tp;
                slots -= c;
            } else {
                tame += c * Math.max(0, tp - weakest);
            }
        }
        return tame - lostPower + xp / World.xpToNext(b.level) * Growth.LEVEL_WORTH * b.power();
    }

    /**
     * The pack it must get away from now, or null: an aggressive pack it would not beat about to notice it (6.5 tiles) or
     * chasing it (12), or an elite or mini boss (9 tiles, chasing 16: they are fast and strong). It also notes where not to
     * walk: around elites and mini bosses (14 tiles), and around any other pack it would not beat easily (7-8 tiles), passive
     * species too, since its creatures attack whatever comes within 5.5 tiles of them. Elites caused about half the deaths of
     * live bots.
     */
    private WildPack dangerousPack(World w, Unit u) {
        double[] mine = b.side();
        WildPack best = null;
        double bestD = Double.MAX_VALUE;
        walk.avoidCount = 0;
        stronger.clear();
        AnimalType ownBoss = b.bossReady() || b.bossAgain() ? AnimalType.bossOfZone(b.zone) : null;
        // Its zone's elites at fair odds and the guard it goes for are prey, not danger
        boolean eliteOk = b.eliteFair();
        for (WildPack p : w.packs) {
            Unit l = p.leader();
            if (l == null || p == prey || goesFor(l.type, ownBoss, eliteOk) || walksPast(w, u, p, l)) {
                continue;
            }
            double d = l.distanceTo(u);
            boolean wouldWin = l.boss && d <= w.ts * (PREY_KEEP_TILES + LAIR_TILES) && b.wouldLoseTo(l.type);
            if (wouldWin) {
                stronger.add(l);
            }
            // (A guard at its lair turns back home for a moment again and again: still there)
            if (p.returning || d > w.ts * 20) {
                continue;
            }
            boolean special = l.type.isElite() || l.boss, aggressive = l.type.aggressive || (p.aggro && p.angryAtPlayer);
            double r = wouldWin ? 1 : dangerRatio(w, u, p, mine, aggressive && !special);
            keepClearOf(w, l, r, special, aggressive);
            // (A passive pack does not come at it: walking around it is enough)
            if ((aggressive || special) && d < bestD && r > (special ? 0.4 : 1)
                    && (wouldWin && d < w.ts * LAIR_TILES || comesAtIt(w, u, p, l, d, special))) {
                best = p;
                bestD = d;
            }
        }
        return best;
    }

    /** Its zone's boss when it is ready for it, the guard it goes for, and its zone's elites at fair odds. */
    private boolean goesFor(AnimalType foe, AnimalType ownBoss, boolean eliteOk) {
        return foe == ownBoss || foe == guard || eliteOk && foe.isElite() && foe.zone == b.zone;
    }

    /** A guard it goes past, the only way out of where it stands, as long as the guard is not after it. */
    private boolean walksPast(World w, Unit u, WildPack p, Unit guard) {
        return guard.boss && walk.passes(w) && guard.distanceTo(u) > w.ts * PASS_TILES && !afterIt(p);
    }

    /**
     * The mini bosses and bosses around that would beat it, by their odds: the fight ratio, which knows nothing of a blow that
     * hits a whole army, let it hunt at the dragon's feet.
     */
    private final ArrayList<Unit> stronger;
    /** It neither hunts nor stands this close to one of them (tiles): its creatures go up to 8.5 tiles ahead of it. */
    static final double LAIR_TILES = 14;
    /** As close as it walks past one of them when there is no other way (BotWalk.passes): they notice it from 5 tiles. */
    static final double PASS_TILES = 6.5;

    private boolean besideStronger(World w, Unit prey) {
        for (Unit guard : stronger) {
            if (guard.distanceTo(prey) < w.ts * LAIR_TILES) {
                return true;
            }
        }
        return false;
    }

    /** The fight ratio of pack p alone against its side, 0 when its creatures ignore its side. */
    private double dangerRatio(World w, Unit u, WildPack p, double[] mine, boolean simulated) {
        foes.reset();
        for (Unit m : p.members) {
            if (!m.dead && !w.ignores(m, u)) {
                foes.add(m, 1);
            }
        }
        double r = foes.hp <= 0 ? 0 : foes.ratio(mine, u);
        // A rat or sparrow pack its weak creatures lose to (level 2) is kept away from like a stronger one
        return simulated && r > 0.3 && r <= 1 && simLoses(u, p) ? 1.01 : r;
    }

    /**
     * Notes the ground around a pack it does not walk on. Wide enough for its creatures too, which go for anything within 5.5
     * tiles of themselves and walk up to 3 tiles around it (a frog at the edge of its army poked a rabbit pack as strong as the
     * whole army, 8 frogs fell in 6 s), and from a lower ratio (real fights cost more than the ratio says).
     */
    private void keepClearOf(World w, Unit leader, double ratio, boolean special, boolean aggressive) {
        double tiles = special ? (ratio > 0.4 ? BotWalk.CLEAR_TILES : 0) : ratio > 0.45 ? (aggressive ? 10 : 9.5) : 0;
        if (tiles > 0 && walk.avoidCount < BotWalk.MAX_AVOID) {
            walk.avoidZones[walk.avoidCount * 3] = leader.x;
            walk.avoidZones[walk.avoidCount * 3 + 1] = leader.y;
            walk.avoidZones[walk.avoidCount * 3 + 2] = tiles * w.ts;
            walk.avoidCount++;
        }
    }

    /** About to notice it, or after it. It was any such pack within 9 tiles, and a lone shaman did nothing but avoid rats. */
    private boolean comesAtIt(World w, Unit u, WildPack p, Unit leader, double d, boolean special) {
        boolean chasing = p.aggro && p.angryAtPlayer && leader.target != null && (leader.target == u || leader.target.bot == b);
        return d <= w.ts * (special ? 9 : 6.5) || chasing && d < w.ts * (special ? 16 : 12);
    }

    /**
     * True when most of its creatures are faster than the hostile units after its side within 8 tiles, so falling back saves
     * them; slower ones are caught from behind.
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

    /**
     * (dev switches -Djn.standTiles, -Djn.standHurtTiles) its shaman stands this far beyond its reach from the foe its
     * creatures fight (healthy / under 70% health).
     */
    static final double STAND_TILES = Double.parseDouble(System.getProperty("jn.standTiles", "0.5")),
            STAND_HURT_TILES = Double.parseDouble(System.getProperty("jn.standHurtTiles", "2"));
    /** One hit that takes this share of its health: it stands this far beyond its reach, its creatures do the fighting. */
    static final double HARD_HIT = 0.2, STAND_HARD_TILES = 3;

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
     * The enemy side of a fight: total health and damage per second, and whether a lone shaman can kite all of it. A shaman
     * alone backs away from creatures slower than it is (melee and flyers, no bosses, no ranged or healers): only the front one
     * bites, so the pack's damage counts as {@link #KITE_SHARE} of its strongest member's. That is how a player kills rats with
     * no army; without it a lone bot fled from every rat pack.
     */
    private final class Foes {
        double hp, dps, maxDps;
        boolean kiteable;

        void reset() {
            hp = dps = maxDps = 0;
            kiteable = true;
        }

        void add(Unit c, double k) {
            double kept = b.w.allies.strength(c.team), d = c.force() / c.atkInterval * kept;
            hp += c.toughness() * k * kept;
            dps += d * k;
            maxDps = Math.max(maxDps, d);
            int kind = c.type == null ? -1 : Behaviors.kindOf(c.type);
            if (c.type == null || c.boss || kind == Behaviors.RANGED || kind == Behaviors.HEALER
                    || kind == Behaviors.EXPLODER || c.speed >= b.unit.speed * 0.92) {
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
    private void retreat(World w, Unit u, Act act, String of) {
        int ts = w.ts;
        if (!act.text(of).equals(b.goal) && act != Act.REST && w.time - lastCall > 20) {
            lastCall = w.time;
            b.say(act == Act.FLEE ? "Help!" : "Fall back!");
        }
        Unit threat = w.nearestFoe(u, ts * 9, w.hostileMask(b.team), null, 0);
        // Caught (something hostile within 2.5 tiles): it dashes away, like the player
        if (threat != null && threat.distanceTo(u) < ts * 2.5 && b.dashCooldown <= 0) {
            dash();
        }
        if (threat == null) {
            double[] camp = nearestCamp();
            go(camp[0], camp[1], ts * 2, act, of);
            return;
        }
        double[] e = escapePoint(w, u);
        go(e[0], e[1], ts * 0.5, act, of);
    }

    /** The creature whose blow it dashes through (null: it dashes on its way). */
    private Unit dashedThrough;

    /** Dashes on its way. */
    private void dash() {
        dashedThrough = null;
        b.dash();
    }

    /** Damage per second of the hostile units hitting its shaman now (in reach of it and after it). */
    private double incomingDps(World w, Unit u) {
        w.grid.queryIn(u.x, u.y, w.ts * 7, w.hostileMask(b.team), scratch);
        double dps = 0;
        for (Unit c : scratch) {
            if (!c.dead && c.target == u && c.distanceTo(u) <= c.reach + u.radius + w.ts * 0.6) {
                dps += c.force() / c.atkInterval;
            }
        }
        return dps;
    }

    /**
     * A spot behind its army, away from what hits its shaman: the far side of its creatures' centre, so the attackers turn to
     * the creatures in between. Null when it has no creature or the spot is in a wall.
     */
    private double[] behindArmy(World w, Unit u) {
        double ax = 0, ay = 0, tx = 0, ty = 0;
        int n = 0, m = 0;
        for (List<Unit> side : List.of(b.army.minions, b.army.heroes)) {
            for (Unit c : side) {
                if (!c.dead) {
                    ax += c.x;
                    ay += c.y;
                    n++;
                }
            }
        }
        w.grid.queryIn(u.x, u.y, w.ts * 6, w.hostileMask(b.team), scratch);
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
        // At least 4 tiles from what hits it (2.5 tiles behind a spread army could still be in a mole's reach)
        double away = ts * 4;
        for (double k = 2.5; k <= 8; k += 0.5) {
            double px = ax + dx / d * ts * k, py = ay + dy / d * ts * k;
            if (!w.host.tileM.isSolidTile((int) (px / ts), (int) ((py - 2) / ts)) && Math.hypot(px - tx, py - ty) >= away) {
                return new double[]{px, py};
            }
        }
        return escapePoint(w, u);
    }

    private static final int ESCAPE_DIRS = 24;
    /** The direction it last ran away in (radians), kept while it stays good so it does not turn back and forth. */
    private double escapeAngle = Double.NaN;

    /**
     * Where to run: of 24 directions, the one with open ground ahead (up to 8 tiles, no wall), leading away from every hostile
     * unit within 10 tiles (the near ones and those chasing it count most), a little toward its camp, and close to the way it
     * was already running. Running from the nearest creature only pushed it into walls and into the next pack.
     */
    private double[] escapePoint(World w, Unit u) {
        int ts = w.ts;
        var tm = w.host.tileM;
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
            double score = Math.min(free, 6) * 0.5 - dangerThatWay(u, dx, dy, ts) * 4 + campPull * (dx * cx + dy * cy) / cd;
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

    /** What waits for it in this direction: the hostile units around it (scratch), and the guards that would beat it. */
    private double dangerThatWay(Unit u, double dx, double dy, int ts) {
        double danger = 0;
        for (Unit c : scratch) {
            if (!c.dead) {
                boolean after = c.target != null && (c.target == u || c.target.bot == b);
                boolean biter = after || (c.type != null && c.type.aggressive);
                danger += (biter ? 1 : 0.25) * ts / Math.max(ts * 0.3, c.distanceTo(u)) * facing(u, c, dx, dy);
            }
        }
        for (Unit guard : stronger) {
            danger += guard.distanceTo(u) < ts * BotWalk.CLEAR_TILES ? facing(u, guard, dx, dy) : 0;
        }
        return danger;
    }

    /** How much this direction leads at c: 1 straight at it, 0 straight away. */
    private static double facing(Unit u, Unit c, double dx, double dy) {
        double ex = c.x - u.x, ey = c.y - u.y, t = ((dx * ex + dy * ey) / Math.max(1, Math.hypot(ex, ey)) + 1) / 2;
        return t * t;
    }

    private Unit bossNear(World w, double lx, double ly) {
        w.grid.query(lx, ly, w.ts * (World.HUNT_AWAY_TILES + 2), Unit.TEAM_WILD, scratch);     // It may be out hunting
        for (Unit c : scratch) {
            if (c.boss && !c.dead && c.type == AnimalType.bossOfZone(b.zone)) {
                return c;
            }
        }
        return null;
    }

    /**
     * Its start camp or the waystone camp of a zone whose boss it beat, the nearest one along the road: {x, y, tiles}. By road.
     */
    double[] nearestCamp() {
        double[] best = null;
        for (double[] camp : b.camps()) {
            double d = b.adv.roadTiles(b.x, b.y, camp[0], camp[1]);
            if (best == null || d < best[2]) {
                best = new double[]{camp[0], camp[1], d};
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
        // Every real fight
        if (b.rank(Upgrade.WAR_CRY) > 0 && b.abilityCooldown[Abilities.WAR_CRY] <= 0 && (boss || (enemies >= 2 && armyEngaged()))) {
            b.cast(Abilities.WAR_CRY);
        }
        if (boss || enemies >= 2 && armyEngaged()) {
            b.usePower();
        }
        if (b.abilityCooldown[Abilities.RALLY] <= 0 && (u.hpRatio() < 0.5 || armyHurt())) {
            b.cast(Abilities.RALLY);
        }
        if (b.rank(Upgrade.SPIRIT_BOLT) > 0 && b.abilityCooldown[Abilities.SPIRIT_BOLT] <= 0) {
            w.grid.queryIn(u.x, u.y, Abilities.BOLT_RADIUS_TILES * w.ts, w.hostileMask(b.team), scratch);
            if (scratch.size() >= 3 || (boss && !scratch.isEmpty())) {
                b.cast(Abilities.SPIRIT_BOLT);
            }
        }
    }

    /** Health share of its creatures and heroes (1 with none). */
    private double armyHealth() {
        double hp = 0, max = 0;
        for (Unit m : b.army.minions) {
            hp += m.dead ? 0 : m.toughness();
            max += m.dead ? 0 : m.maxToughness();
        }
        for (Unit h : b.army.heroes) {
            hp += h.dead ? 0 : h.toughness();
            max += h.dead ? 0 : h.maxToughness();
        }
        return max <= 0 ? 1 : hp / max;
    }

    /** Rally heals the army a quarter: it casts it as soon as the army is below 85% (it was half under 50%). */
    private boolean armyHurt() {
        return armyHealth() < Math.max(0.85, REST_UNTIL + 0.05);
    }

    /**
     * Kiting, the way a player fights a melee pack: while creatures close in on its shaman (within 2.5 tiles, not when it is
     * running away), it backs off from their centre at the speed of the nearest one. That keeps the nearest just inside its
     * reach, so its auto attack keeps hitting while the rest of the pack strings out behind and cannot reach it. Every frame
     * (the brain only thinks every 0.4 s). True when it moved. Only a lone shaman kites: with an army it stays behind its
     * creatures and fights with them.
     */
    private boolean kite(World w, Unit u) {
        if (sacrifice) {
            return false;
        }
        if (!b.army.minions.isEmpty() || !b.army.heroes.isEmpty()) {
            return false;
        }
        if (b.act.keepsGoing) {
            return false;
        }
        int ts = w.ts;
        w.grid.queryIn(u.x, u.y, ts * 2.5, w.hostileMask(b.team), scratch);
        Unit near = null;
        double nd = Double.MAX_VALUE, cx = 0, cy = 0;
        int n = 0;
        for (Unit c : scratch) {
            int kind = Behaviors.kindOf(c.type);
            if (c.dead || c.boss || kind == Behaviors.RANGED || kind == Behaviors.HEALER) {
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
        if (w.host.tileM.isSolidTile((int) (tx / ts), (int) ((ty - 2) / ts))) {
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

}
