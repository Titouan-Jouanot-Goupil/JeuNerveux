package com.example.app.game;

import com.example.app.game.bots.BotShaman;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Where a shaman's army waits while he is in the village, the player's as well as a rival's: a fire and tents along the fence, far from its gates, with
 * two guards of its own. Only his strongest creature, hero or not, walks in with him ({@link Visit}). The others are healed there as at a camp hut, and
 * fight nobody as long as a guard stands to defend them. When he attacks the village they all go in.
 */
public final class ArmyCamp {

    /** Its ground, that far from the fire each way (tiles). */
    private static final int WIDE = 4, HIGH = 3;
    /** Between it and the fence, at least and at most (tiles). */
    private static final int YARD = 2, BESIDE = 3;
    /** A rival this near to the fire leads its army round the village (tiles). */
    private static final double NEAR = 45;
    /** Where the guards stand, from the fire (tiles). */
    private static final double[][] POSTS = {{-3.4, 0.8}, {3.4, 0.8}};
    /** Where they walk to and look around, from the fire (tiles). */
    private static final double[][] ROUNDS = {{-3.6, 2.6}, {0, 2.9}, {3.6, 2.6}, {3.6, -2.4}, {-3.6, -2.4}};
    /** Where the tents and the banner stand, from the fire (tiles). */
    private static final double[][] TENTS = {{-2.7, -1.5}, {0, -2.2}, {2.7, -1.5}};
    private static final double[] BANNER = {1.35, -1.9};

    private final World w;
    private final Fence fence;
    /** Its middle: who waits stands around it as around a shaman. */
    public final Unit fire;
    public final List<Village.Place> places = new ArrayList<>();
    final List<Guard> guards = new ArrayList<>();
    private final Visit player;
    private final Map<BotShaman, Visit> rivals = new HashMap<>();
    private boolean told;

    ArmyCamp(World w, Fence fence) {
        this.w = w;
        this.fence = fence;
        player = new Visit(w, null);
        fire = Unit.villager(1, false, w.ts);
        double[] at = ground();
        fire.setPosition(at[0], at[1]);
        places.add(at(Building.BANNER, BANNER));
        for (double[] tent : TENTS) {
            places.add(at(Building.TENT, tent));
        }
        for (double[] post : POSTS) {
            guards.add(new Guard(fire.x + post[0] * w.ts, fire.y + post[1] * w.ts, w.ts));
        }
        guards.get(0).other = guards.get(1);
        guards.get(1).other = guards.get(0);
        List<double[]> rounds = Stream.of(ROUNDS).map(r -> new double[]{fire.x + r[0] * w.ts, fire.y + r[1] * w.ts}).toList();
        guards.forEach(g -> g.rounds = rounds);
    }

    private Village.Place at(Building what, double[] from) {
        return new Village.Place(what, fire.x + from[0] * w.ts, fire.y + from[1] * w.ts);
    }

    // ------------------------------------------------------------------ ITS GROUND

    /** The open ground along the fence that is the farthest from any gate, so that its guards leave the wild that comes to the village alone; where there is none, right before a gate. */
    private double[] ground() {
        double[] best = {fire.x, fire.y};
        double farthest = -1;
        for (Fence.Gate g : fence.gates) {
            best = new double[]{g.x() - g.inX() * (WIDE + YARD) * w.ts, g.y() - g.inY() * (HIGH + YARD) * w.ts};
        }
        for (int row = fence.top - HIGH - BESIDE; row <= fence.bottom + HIGH + BESIDE; row++) {
            for (int col = fence.left - WIDE - BESIDE; col <= fence.right + WIDE + BESIDE; col++) {
                double x = (col + 0.5) * w.ts, y = (row + 0.8) * w.ts, far = fence.toGate(x, y);
                if (far > farthest && isOpen(col, row)) {
                    farthest = far;
                    best = new double[]{x, y};
                }
            }
        }
        return best;
    }

    /** Around there it is all open ground one can walk to, off the fence. */
    private boolean isOpen(int col, int row) {
        for (int y = row - HIGH; y <= row + HIGH; y++) {
            for (int x = col - WIDE; x <= col + WIDE; x++) {
                if (!fence.isWalked(x, y) || fence.isIn((x + 0.5) * w.ts, (y + 0.5) * w.ts, YARD)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** These tiles (the first column and row, the last ones) and those of the camp. */
    int[] with(int[] box) {
        int c = (int) (fire.x / w.ts), r = (int) (fire.y / w.ts);
        return new int[]{Math.min(box[0], c - WIDE), Math.min(box[1], r - HIGH), Math.max(box[2], c + WIDE), Math.max(box[3], r + HIGH)};
    }

    /** In the camp, or this near to it (tiles). */
    public boolean isIn(double x, double y, double around) {
        return Math.abs(x - fire.x) < (WIDE + 0.5 + around) * w.ts && Math.abs(y - fire.y) < (HIGH + 0.5 + around) * w.ts;
    }

    // ------------------------------------------------------------------ WHO WAITS

    /** The shamans go in and out; attacked: the player's whole army goes in, on his order. A rival at war with him brings its own in to fight him there. */
    void update(boolean attacked) {
        boolean cameIn = player.update(fence, attacked);
        player.lead(fire);
        for (BotShaman b : w.bots) {
            Visit v = visitOf(b);
            v.update(fence, player.isInside() && w.diplomacy.hostile(b.team, Unit.TEAM_PLAYER));
            v.lead(fire);
        }
        if (cameIn && !told && player.own().stream().anyMatch(this::waits)) {
            told = true;
            w.event("Your army rests at its camp, " + player.companion().type.displayName + " walks with you", Village.KIND);
        }
    }

    private Visit visitOf(BotShaman b) {
        return rivals.computeIfAbsent(b, one -> new Visit(w, one));
    }

    /** That of its side. */
    private Visit visitOf(Unit u) {
        return u.bot != null ? visitOf(u.bot) : player;
    }

    /** It is to be here, not in the village with its shaman. */
    public boolean waits(Unit u) {
        Visit v = visitOf(u);
        return v.leavesOut(u) && !isCalledIn(u);
    }

    /** The companion called it for a moment in there, in a fight; whom anybody called before, outside, stays outside. */
    private boolean isCalledIn(Unit u) {
        return u.lifeTimer > 0 && fence.isIn(u.homeX, u.homeY, 0);
    }

    /** It fights nobody: the guards do. */
    boolean rests(Unit u) {
        return waits(u) && guards.stream().anyMatch(Guard::isUp);
    }

    /**
     * It is healed as at a camp hut: who waits here, or who sits here with its shaman. Who is in the village with him is not, nor who attacks it.
     * Null: the village has no say, far from it.
     */
    Boolean heals(Unit u) {
        Visit v = visitOf(u);
        if (u.team != v.team || v.shaman() == null || v.shaman().dead || u == v.shaman()) {
            return null;
        }
        Unit p = v.shaman();
        boolean sitsHere = isIn(p.x, p.y, 0);
        return !v.isInside() && !sitsHere ? null : !u.lent && isIn(u.x, u.y, 1) && (sitsHere || waits(u));
    }

    /** Whom a creature of a shaman's stands around. */
    Unit leaderOf(Unit u) {
        return waits(u) ? fire : visitOf(u).shaman();
    }

    /** How a creature that follows that one finds its way; null: straight on, as a rival's do far from the village. */
    ArmyWay ways(Unit u) {
        Visit v = visitOf(u);
        boolean near = v.shaman() != null && v.shaman().distanceTo(fire) < NEAR * w.ts;
        return waits(u) || u.bot != null && near ? v.ways : null;
    }

    /** All who wait stand here at once: at the start of a run, and after a fight of the Trainer's. */
    void gather() {
        update(false);
        double[] place = new double[2];
        for (Unit u : player.own().stream().filter(this::waits).toList()) {
            Army.slotOffset(u.slot, w.ts, place);
            boolean blocked = w.isBlocked(fire.x + place[0], fire.y + place[1], u);
            u.setPosition(fire.x + (blocked ? 0 : place[0]), fire.y + (blocked ? 0 : place[1]));
        }
    }

    // ------------------------------------------------------------------ OUT OF THE VILLAGE

    /** It has no business in the village now. */
    private boolean keepsOut(Unit u) {
        Visit v = visitOf(u);
        return v.isInside() ? waits(u) : !v.attacks() && !u.lent && w.host.tileM.hasFence();
    }

    /** Where it stands instead of there: before the fence, unless it may go in; who is in there with the shaman keeps to his side of it. */
    double[] place(Unit u, double x, double y) {
        if (keepsOut(u)) {
            return fence.outOf(x, y);
        }
        Visit v = visitOf(u);
        boolean beyond = v.isInside() && !v.attacks() && !fence.isIn(x, y, 0);
        return beyond ? new double[]{2 * v.shaman().x - x, 2 * v.shaman().y - y} : new double[]{x, y};
    }

    /** Where it goes first when it is still in the village and has no business there: out through a gate, off the fence. Null: it is out, or may stay. */
    double[] wayOut(Unit u, double[] place) {
        if (!isShut(u, u.x, u.y)) {
            return null;
        }
        double[] gate = fence.isIn(u.x, u.y, 0) ? fence.way(u.x, u.y, place[0], place[1]) : fence.outOf(u.x, u.y);
        return gate != null ? gate : place;
    }

    /** It goes round that ground: the village, for who has no business there. */
    boolean isShut(Unit u, double x, double y) {
        return keepsOut(u) && fence.isIn(x, y, Fence.SHUT);
    }

    /** It does not run into the village after that one. */
    boolean leaves(Unit u, Unit foe) {
        return keepsOut(u) && fence.isIn(foe.x, foe.y, 0) && !u.inReach(foe);
    }
}
