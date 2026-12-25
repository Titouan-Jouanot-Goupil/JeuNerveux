package com.example.app.game.bots;

import com.example.app.game.NearPath;
import com.example.app.game.Unit;
import com.example.app.game.World;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Locale;

/**
 * How a live rival walks to the goal its {@link BotBrain} picked: straight, along the zone's road, or by a long path
 * around what blocks it; never deeper into a zone it has not earned, and out of reach of the packs it keeps away from.
 */
final class BotWalk {

    /**
     * A goal further than ROAD_TILES is walked to along the zone's road (aiming ROAD_AHEAD tiles ahead on it) when the road is
     * at most ROAD_RATIO times the straight distance, or once it got no closer walking straight for ROAD_STUCK seconds. Every
     * far goal by road slowed zone 1 by 20 min (open ground: straight is shorter); never by road, bots stood against the walls
     * of zones 3 and 4; straight unless stuck, zone 3 cost a death more a bot.
     */
    static final double ROAD_TILES = Double.parseDouble(System.getProperty("jn.roadTiles", "20")), ROAD_AHEAD = 12, ROAD_PAST = 40,
            ROAD_STUCK = Double.parseDouble(System.getProperty("jn.roadStuck", "10")),
            ROAD_RATIO = Double.parseDouble(System.getProperty("jn.roadRatio", "1.3"));
    /** The far goal it is walking to, its best distance to it so far (px) and how long since it got a tile closer. */
    private double trackX = Double.NaN, trackY, trackBest, trackStuck, trackT;
    /** That goal is walked to by road from the start (the road is at most ROAD_RATIO times the straight way). */
    private boolean trackRoad;
    /** The goal it got stuck walking straight to: it takes the road to it (and near it) from then on. */
    private double roadGoalX = Double.NaN, roadGoalY;
    /**
     * Stuck on the road walk too (ROAD_STUCK seconds more), it searches a path to its goal over up to PATH_R tiles around it
     * and follows it: a bot 58 tiles off the road in a pocket of zone 3 stood 4 hours against a wall (the road waypoint it
     * aimed at was outside the 40-tile path search; its camp: 76 tiles straight, 310 by the way out of the pocket, found with
     * 80 tiles of margin, not 40). `jn.longPath=false` turns it off.
     */
    static final boolean LONG_PATH = Boolean.parseBoolean(System.getProperty("jn.longPath", "true"));
    /**
     * Elite spots stand 40-60 tiles off the road, past packs it keeps away from; this many stuck spells in a row (10 s each,
     * about a minute) on the way to one and it leaves that elite for SPOT_BLOCKED_WAIT seconds instead of standing there (two
     * bots of 48 stood 10-15 minutes that way).
     */
    static final int BLOCKED_SPELLS = 6;
    private int blockedSpells;
    private double blockedX = Double.NaN, blockedY, blockedGoalX = Double.NaN, blockedGoalY;
    /**
     * HELD_S seconds of walking to far goals without leaving the HELD_TILES around one spot: held there by the berth it gives a guard (the
     * only way out of a dead end led by its lair, and the player's bot stood there for an hour), it walks past the guard for PASS_S seconds.
     */
    static final double HELD_S = 75, HELD_TILES = 12, PASS_S = 60;
    private double passUntil = -1, heldX, heldY, heldTime, heldSeen;
    private static final int PATH_R = 200, PATH_MARGIN = 80, PATH_STILL = 6;
    /**
     * No way found in that box, it searches again over the box around both plus this many tiles, however far: the Goblin Chief
     * stands behind a lake (71 tiles straight, the way round goes 160 tiles south first) and the bay west of zone 2 lies 500
     * tiles from its camp. Bots stood on those shores for a third of their time in zone 2, and none of the 192 in the tests
     * before this fought the Goblin Chief.
     */
    private static final int PATH_WIDE = 300;
    /** Where it stood when its last ROAD_STUCK seconds without a gain began (stood still: within PATH_STILL tiles). */
    private double spellX, spellY;
    /** That path: tile col, row pairs from where it stood to its goal (or the closest point it could reach). */
    private int[] pathCells;
    private int pathIdx;
    private double pathGoalX = Double.NaN, pathGoalY;

    private final BotShaman b;
    private final NearPath near = new NearPath();
    /** Current goal point (world pixels) and how close to get; NaN when none. */
    double goalX = Double.NaN, goalY;
    private double goalRange;
    private double[] step;
    private double stuckTimer, lastX, lastY;
    private double paceTime, paceCool;

    /** The packs it keeps away from (BotBrain.dangerousPack): x, y and radius of each, in world pixels. */
    static final int MAX_AVOID = 16;
    final double[] avoidZones = new double[3 * MAX_AVOID];
    int avoidCount;

    BotWalk(BotShaman b) {
        this.b = b;
    }

    void to(double x, double y, double range) {
        goalX = x;
        goalY = y;
        goalRange = range;
        step = null;
    }

    /** No goal: it stands where it is. */
    void stay() {
        goalX = Double.NaN;
        step = null;
    }

    /** The place it walks to is in zone z or a later one. */
    boolean goesTo(int z) {
        return !Double.isNaN(goalX) && b.adv.zoneAt(goalX, goalY) >= z;
    }

    /** Stuck BLOCKED_SPELLS times in a row on the way to about (x, y): true once, then counted again from 0. */
    boolean blockedNear(double x, double y, int ts) {
        if (blockedSpells < BLOCKED_SPELLS || Math.hypot(blockedGoalX - x, blockedGoalY - y) >= ts * 22) {
            return false;
        }
        blockedSpells = 0;
        heldTime = 0;
        return true;
    }

    /** It walks past the guards it otherwise keeps far from, the only way on. */
    boolean passes(World w) {
        return w.time < passUntil;
    }

    /** On its way to a far goal: does a guard hold it at one spot? Pushed away again and again, it is never quite still, and changes its mind. */
    private void noteHeld(World w, Unit u, double dt) {
        heldTime += dt;
        if (u.distanceTo(heldX, heldY) > w.ts * HELD_TILES || w.time - heldSeen > PASS_S) {
            heldX = u.x;
            heldY = u.y;
            heldTime = 0;
        } else if (heldTime > HELD_S && !stronger.isEmpty()) {
            heldTime = 0;
            passUntil = w.time + PASS_S;
            pathCells = null;
            if (BotBrain.FIGHT_LOG) {
                System.out.printf(Locale.ROOT, "[ROAD] %s t=%.0f zone %d held at %d,%d by %s (%s): walks past it%n", b.name, w.time, b.zone + 1,
                        (int) (u.x / w.ts), (int) (u.y / w.ts), stronger.get(0).type.displayName, b.goal);
            }
        }
        heldSeen = w.time;
    }

    /** One step towards its goal, around lakes, cliffs and the packs it keeps away from. */
    void step(World w, Unit u, double dt) {
        if (Double.isNaN(goalX)) {
            u.stop();
            return;
        }
        double d = Math.hypot(goalX - u.x, goalY - u.y);
        if (d <= goalRange) {
            u.stop();
            return;
        }
        boolean far = d > w.ts * ROAD_TILES, road = far && roadNeeded(w, u, d, dt);
        if (far) {
            noteHeld(w, u, dt);
        }
        // Path finding around obstacles (recomputed with every thought or when the step is reached)
        if (step == null || Math.hypot(step[0] - u.x, step[1] - u.y) < w.ts * 0.4) {
            // The path search only sees 40 tiles around it: walking straight at grounds or a camp beyond a bend of the zone, a
            // bot would stand against a wall. Stuck that way, it follows the zone's road. Its long path serves while the goal
            // is far, like the road (up close, a path kept for grounds near its camp would leave it standing at the path's end,
            // 5-18 tiles from the camp)
            boolean path = pathCells != null && d > w.ts * ROAD_TILES
                    && Math.hypot(goalX - pathGoalX, goalY - pathGoalY) < w.ts * 10;
            double[] via = path ? pathVia(u, w.ts) : null;
            // No road from a zone it has not earned (one chain through every zone, it led back through the zones between): its
            // path searches, which keep out of them, find the side gate it came by
            if (via == null && road && !astray(u)) {
                via = roadVia(u);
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
     * True when it walks to its far goal (distance d, px) along the road: the road is at most ROAD_RATIO times the straight
     * way, or it got no tile closer to that goal (or to one within 10 tiles of it) for ROAD_STUCK seconds of walking straight.
     * Stuck as long again on the road (or on its path), standing within PATH_STILL tiles, it searches a long path. Called every
     * frame the goal is far.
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
                // On the road (or its path): a long path only when it stood still (walking a bend of the road away from its
                // goal is no reason: 1,758 long paths in a check that way)
                if (!LONG_PATH || !still) {
                    trackT = w.time;
                    return true;
                }
                // Stuck spells in a row by the same spot on the way to the same goal (its long path no help)
                if (Math.hypot(goalX - blockedGoalX, goalY - blockedGoalY) < ts * 3
                        && Math.hypot(u.x - blockedX, u.y - blockedY) < ts * PATH_STILL) {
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
                // Astray, its long path (out of the zones it has not earned) rather than the road
                longPath(w, u);
                how = "a path of " + pathCells.length / 2 + " tiles (astray)";
            } else {
                roadGoalX = goalX;
                roadGoalY = goalY;
                byRoad = true;
                how = "the road";
            }
            if (BotBrain.FIGHT_LOG) {
                System.out.printf(Locale.ROOT, "[ROAD] %s t=%.0f zone %d stuck at %d,%d %.0f tiles from its goal %d,%d (%s): takes %s%n",
                        b.name, w.time, b.zone + 1, (int) (u.x / ts), (int) (u.y / ts), d / ts, (int) (goalX / ts),
                                (int) (goalY / ts), b.goal, how);
            }
        }
        trackT = w.time;
        return trackRoad || byRoad;
    }

    /**
     * Searches a walkable path (4-way, ignoring the packs it keeps away from) from its tile to its goal's, over the box around
     * both plus PATH_MARGIN tiles, at most PATH_R tiles from it, then (no way there) over the box plus PATH_WIDE tiles, and
     * keeps it (pathCells); clear of the guards that would beat it when there is such a way (in zone 8 the straight one leads
     * through the boss's lair); out of reach, the path to the closest point it can reach. Rare (once a stuck spell), so its cost
     * does not matter.
     */
    private void longPath(World w, Unit u) {
        double[] clear = new double[stronger.size()];
        for (int i = 0; i < clear.length; i++) {
            clear[i] = Math.min(CLEAR_TILES * w.ts, stronger.get(i).distanceTo(u) - w.ts);
        }
        if (clear.length > 0 && (longPath(w, u, PATH_MARGIN, PATH_R, clear) || longPath(w, u, PATH_WIDE, Integer.MAX_VALUE / 4, clear))) {
            return;
        }
        double[] through = {};
        if (!longPath(w, u, PATH_MARGIN, PATH_R, through)) {
            longPath(w, u, PATH_WIDE, Integer.MAX_VALUE / 4, through);
        }
    }

    /** The guards around it that would beat it, and how far from them its ways pass (tiles). */
    final ArrayList<Unit> stronger = new ArrayList<>();
    static final double CLEAR_TILES = 15.5;

    /** True when this tile is too close to one of the guards that would beat it (`clear`: how far to stay from each, none: anywhere). */
    private boolean besideGuard(int col, int row, double[] clear, int ts) {
        for (int i = 0; i < clear.length; i++) {
            if (stronger.get(i).distanceTo((col + 0.5) * ts, (row + 0.8) * ts) < clear[i]) {
                return true;
            }
        }
        return false;
    }

    /**
     * One search of {@link #longPath(World, Unit)}: the box's margin and reach in tiles, how far to stay from each guard that would
     * beat it. True when it reaches its goal.
     */
    private boolean longPath(World w, Unit u, int margin, int reach, double[] clear) {
        int ts = w.ts;
        var tm = w.host.tileM;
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
                if (prev[idx] != -2 || tm.isSolidTile(x0 + nx, y0 + ny) || tm.zoneAt(x0 + nx, y0 + ny) > zl
                        || besideGuard(x0 + nx, y0 + ny, clear, ts)) {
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
        keepPath(prev, best, wd, x0, y0);
        pathGoalX = goalX;
        pathGoalY = goalY;
        // Within 3 tiles counts: the goal tile itself can be solid
        return Math.abs(x0 + best % wd - gc) + Math.abs(y0 + best / wd - gr) <= 3;
    }

    /** Keeps the path a search found (its tiles' `prev` chain, from tile (x0, y0) on, wd tiles wide) as its long path. */
    private void keepPath(int[] prev, int end, int wd, int x0, int y0) {
        int n = 0;
        for (int c = end; c >= 0; c = prev[c]) {
            n++;
        }
        pathCells = new int[n * 2];
        for (int c = end, i = n - 1; c >= 0; c = prev[c], i--) {
            pathCells[i * 2] = x0 + c % wd;
            pathCells[i * 2 + 1] = y0 + c / wd;
        }
        pathIdx = 0;
    }

    /** It stands in a zone it has not earned (past a side gate the player opened, after a chase). */
    private boolean astray(Unit u) {
        return b.adv.zoneAt(u.x, u.y) > b.earnedZone();
    }

    /**
     * The highest zone its path searches cross: the one it earned, or the one it strayed into (it walks out of it,
     * never deeper). A rival hunting zone 1 crossed zones 2 and 3 when that was shorter, through the side gate the player
     * opened. Any zone while it follows or helps the player it is allied to, or goes after the rival it is paid to fight.
     */
    private int pathZoneLimit(Unit u) {
        if (b.act == Act.FOLLOW || b.act == Act.HELP || b.w.diplomacy.huntJob(b.team) >= 0) {
            return Integer.MAX_VALUE;
        }
        return Math.max(b.earnedZone(), b.adv.zoneAt(u.x, u.y));
    }

    /** How many tiles past the border of its own zones it walks back to. */
    static final int BACK_INSIDE = 3;

    /**
     * Its way back when it is astray: the shortest walkable path (4-way, never deeper into the zones it has not
     * earned, at most PATH_R tiles from it) to BACK_INSIDE tiles inside a zone from `from` to `earned`, kept as its long path. The point
     * to walk to (world pixels), or null when there is none. Rare (astray, every BACK_SEARCH s at most), so its cost does not
     * matter.
     */
    double[] wayBack(World w, Unit u, int from, int earned) {
        int ts = w.ts;
        var tm = w.host.tileM;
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
                inside[idx] = (byte) (z >= from && z <= earned ? inside[cur] + 1 : 0);
                queue[tail++] = idx;
            }
        }
        if (found < 0) {
            return null;
        }
        keepPath(prev, found, wd, pc - r, pr - r);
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
        while (k < n - 1 && (Math.hypot(pathCells[k * 2] - c, pathCells[k * 2 + 1] - r) < ROAD_AHEAD
                || k < near + 2 * ROAD_PAST && kept((pathCells[k * 2] + 0.5) * ts, (pathCells[k * 2 + 1] + 0.8) * ts))) {
            k++;
        }
        if (k == n - 1 && Math.hypot(pathCells[k * 2] - c, pathCells[k * 2 + 1] - r) < ROAD_AHEAD) {
            pathCells = null;
            pathGoalX = Double.NaN;
            return null;
        }
        return new double[]{(pathCells[k * 2] + 0.5) * ts, (pathCells[k * 2 + 1] + 0.8) * ts};
    }

    /**
     * The point of the road it walks to next: the first one ROAD_AHEAD tiles ahead where no pack it keeps away from stands. The
     * road runs through the lairs of bosses: aiming at a point in there, it stood at the edge, then walked in.
     */
    private double[] roadVia(Unit u) {
        double[] via = b.adv.roadVia(u.x, u.y, goalX, goalY, ROAD_AHEAD);
        for (double ahead = ROAD_AHEAD + 4; via != null && kept(via[0], via[1]) && ahead <= ROAD_PAST; ahead += 4) {
            via = b.adv.roadVia(u.x, u.y, goalX, goalY, ahead);
        }
        return via;
    }

    /** True when a pack it keeps away from stands by (x, y). */
    private boolean kept(double x, double y) {
        for (int a = 0; a < avoidCount; a++) {
            if (Math.hypot(x - avoidZones[a * 3], y - avoidZones[a * 3 + 1]) < avoidZones[a * 3 + 2]) {
                return true;
            }
        }
        return false;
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

    /**
     * Next point (world pixels) on a walkable path toward (tx, ty): not into zones it has not earned, nor closer to the packs
     * it keeps away from (no step that gets closer to one inside its radius; it may leave one).
     */
    private double[] navStep(World w, Unit u, double tx, double ty) {
        int ts = w.ts, limit = pathZoneLimit(u);
        var tm = w.host.tileM;
        double[] startD = new double[avoidCount];
        for (int a = 0; a < avoidCount; a++) {
            startD[a] = Math.hypot(u.x - avoidZones[a * 3], u.y - avoidZones[a * 3 + 1]) - ts * 0.5;
        }
        return near.next(w, u, tx, ty, (c, r) -> tm.isSolidTile(c, r) || tm.zoneAt(c, r) > limit
                || inAvoidZone((c + 0.5) * ts, (r + 0.8) * ts, startD));
    }

    /**
     * Cohesion: its creatures walk straight at their place and stick on walls, and slow ones (hedgehogs, beetles: 95, 209 at
     * full catch up) cannot keep up with its shaman (215): out of a fight it walks at half pace while a quarter of them trail
     * over 6 tiles, 4 s at most (stuck ones then fall past 20 tiles and jump back), then 10 s at full pace. Fights that started
     * with such stragglers cost 1.4 creatures (1.0) and wiped armies 10x as often.
     */
    private void pace(World w, Unit u, double dt) {
        if (paceCool > 0) {
            paceCool -= dt;
            return;
        }
        if (b.act.waitsForArmy && trailing(u, w.ts * 6) >= 0.25) {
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
    double trailing(Unit u, double d) {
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
    double armySpread(Unit u) {
        double far = 0;
        for (Unit m : b.army.minions) {
            if (!m.dead) {
                far = Math.max(far, m.distanceTo(u));
            }
        }
        return far;
    }
}
