package com.example.app.game;

import com.example.app.tile.Plot;

import java.util.List;

/**
 * A guard of the village, with a sword and a shield. It stands at its gate; when the other one of that gate is there, it goes along the roads
 * to a door, looks around and comes back. Those of the army's camp walk about there. It runs at whom the {@link Watch} shows it, and strikes from up close.
 */
final class Guard extends Village.Villager {

    /** Tiles a second at a walk and at a run; how far its sword reaches (tiles). */
    private static final double WALKS = 1.5, RUNS = 3.8, REACH = 0.35;
    /** Seconds between two looks for a way; this near to where it goes it walks straight on (tiles); this near to its gate it leaves the road (tiles). */
    private static final double LOOKS = 0.3, NEAR = 1.6, BESIDE = 3;
    /** How long it stands at its gate, and before a door: at least, and at most so much more (seconds). */
    private static final double AT_GATE = 7, AT_GATE_MORE = 10, AT_DOOR = 2, AT_DOOR_MORE = 4;
    /** How long its sword is seen raised, then down (seconds). */
    private static final double RAISED = 0.22, STRUCK = 0.22;

    private final double postX, postY;
    private final NearPath ways = new NearPath();
    /** The other one of its gate. */
    Guard other;
    /** Where its rounds lead, over open ground; null: to the doors of the village, along the roads. */
    List<double[]> rounds;
    /** Whom it runs at, or null. */
    Unit foe;
    /** Where it goes, and the next point on its way there; null: it stands. */
    private double[] goal, step;
    /** On its round it keeps to the roads; from a fight it comes back the shortest way. */
    private boolean onRound;
    private double look, rest = Math.random() * AT_GATE;

    Guard(double x, double y, int ts) {
        super(Person.GUARD, x, y, ts);
        postX = x;
        postY = y;
        body.speed = RUNS * ts;
        body.reach = REACH * ts;
    }

    @Override
    boolean stay(World w) {
        boolean healed = super.stay(w);
        if (healed) {
            body.setPosition(postX, postY);
            goal = null;
        }
        return healed;
    }

    /** One step: at its foe, else on its round along these roads. */
    void act(World w, GravelRoads roads, double dt) {
        body.stop();
        look -= dt;
        if (foe == null) {
            round(w, roads, dt);
        } else if (body.inReach(foe)) {
            body.facingLeft = foe.x < body.x;
            step = null;
        } else {
            walk(w, foe.x, foe.y, 1, w.host.tileM::isSolidTile);
        }
        if (foe != null) {
            goal = new double[]{postX, postY};      // once it is beaten
            onRound = false;
        }
    }

    private boolean isAtPost(double tiles, int ts) {
        return body.distanceTo(postX, postY) < tiles * ts;
    }

    private void round(World w, GravelRoads roads, double dt) {
        if (goal != null && body.distanceTo(goal[0], goal[1]) > w.ts * 0.4) {
            walk(w, goal[0], goal[1], WALKS / RUNS, (c, r) -> w.host.tileM.isSolidTile(c, r) || onRound && !isOnWay(roads.plot, c, r, w.ts));
            return;
        }
        if (goal != null) {      // there it is
            rest = isAtPost(1, w.ts) ? AT_GATE + Math.random() * AT_GATE_MORE : AT_DOOR + Math.random() * AT_DOOR_MORE;
            goal = step = null;
        }
        rest -= dt;
        if (rest > 0) {
            return;
        }
        List<double[]> stops = rounds != null ? rounds : roads.stops;
        if (!isAtPost(1, w.ts)) {
            goal = new double[]{postX, postY};
        } else if (!stops.isEmpty() && (!other.isUp() || other.goal == null && other.isAtPost(1, w.ts))) {
            goal = stops.get((int) (Math.random() * stops.size()));
            onRound = rounds == null;
        }
    }

    /** Gravel, or the few steps between the road and its place beside the gate. */
    private boolean isOnWay(Plot gravel, int col, int row, int ts) {
        return gravel.has(col, row) || Math.hypot((col + 0.5) * ts - postX, (row + 0.5) * ts - postY) < BESIDE * ts;
    }

    /** Toward there, round what is in the way, at that share of its run. */
    private void walk(World w, double x, double y, double pace, NearPath.Walls walls) {
        if (body.distanceTo(x, y) < NEAR * w.ts) {
            step = new double[]{x, y};
        } else if (step == null || look <= 0 || body.distanceTo(step[0], step[1]) < w.ts * 0.3) {
            look = LOOKS;
            step = ways.next(w, body, x, y, walls);
        }
        body.moveToward(step[0], step[1]);
        body.moveSpeedMul = pace;
    }

    /** What it does with its sword: 1 raised, -1 just struck, 0 neither. */
    int sword() {
        if (body.atkInterval - Math.max(0, body.atkTimer) < STRUCK) {
            return -1;
        }
        return foe != null && body.atkTimer < RAISED && body.inReach(foe) ? 1 : 0;
    }

    /** It walks or runs now. */
    boolean walks() {
        return body.moveX != 0 || body.moveY != 0;
    }
}
