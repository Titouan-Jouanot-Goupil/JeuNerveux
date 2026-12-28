package com.example.app.game;

import com.example.app.core.Palette;
import com.example.app.game.bots.Diplomacy;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The guards of the village at work: they run at the wild creatures that get inside the fence or in the army's camp, stand in a gate or attack somebody
 * who is in there, and at the side of a shaman that hurt somebody there. They hit as hard as the strongest ordinary creature of their zone. The last blow
 * on a creature that a shaman fights is not for them; what they bring down brings nobody anything.
 */
final class Watch {

    /** How far a guard sees, how near to a gate the wild may come, how far from the fence they follow somebody (tiles). */
    private static final double SEES = 24, GATE = 1.8, FOLLOWS = 6;
    /** How near to the army's camp the wild may come (tiles). */
    private static final double CAMP = 2;
    /** For how long they run at a side that hurt one of theirs, in seconds. */
    private static final double ANGRY = 20;

    private final World w;
    private final Fence fence;
    private final ArmyCamp camp;
    private final GravelRoads roads;
    private final List<Village.Villager> people;
    /** Until when they are at each shaman's side (world time), by team. */
    private final double[] angryUntil = new double[Diplomacy.TEAMS];
    private final ArrayList<Unit> close = new ArrayList<>();

    /** Of those people, the guards. */
    Watch(World w, Fence fence, ArmyCamp camp, GravelRoads roads, List<Village.Villager> people) {
        this.w = w;
        this.fence = fence;
        this.camp = camp;
        this.roads = roads;
        this.people = people;
        Arrays.fill(angryUntil, Double.NEGATIVE_INFINITY);
    }

    void update(double dt) {
        for (Village.Villager v : people) {
            if (v instanceof Guard g && g.isUp() && g.body.active) {
                g.foe = foeOf(g);
                g.act(w, roads, dt);
                if (g.foe != null && g.body.atkTimer <= 0 && g.body.inReach(g.foe)) {
                    strike(g);
                }
            }
        }
    }

    /** That side hurt somebody of the village. */
    void remember(int team) {
        angryUntil[team] = w.time + ANGRY;
    }

    boolean isAngryAt(int team) {
        return angryUntil[team] > w.time;
    }

    private Unit foeOf(Guard guard) {
        int foes = 1 << Unit.TEAM_WILD;
        for (int team = 0; team < angryUntil.length; team++) {
            foes |= isAngryAt(team) ? 1 << team : 0;
        }
        w.grid.queryIn(guard.x(), guard.y(), SEES * w.ts, foes, close);
        Unit best = null;
        for (Unit u : close) {
            if (!u.dead && !u.lent && !camp.waits(u) && isIts(guard, u) && (best == null || guard.body.distanceTo(u) < guard.body.distanceTo(best))) {
                best = u;
            }
        }
        return best;
    }

    /** One of those this guard runs at, where a sword can reach it: not over the water. Those of the camp stay near it, the others come to help. */
    private boolean isIts(Guard guard, Unit u) {
        if (w.host.tileM.isSolidTile((int) (u.x / w.ts), (int) (u.y / w.ts))) {
            return false;
        }
        boolean attacks = u.team != Unit.TEAM_WILD || u.target != null && (u.target.isVillager() || fence.isIn(u.target.x, u.target.y, 0) || camp.isIn(u.target.x, u.target.y, 0));
        boolean atCamp = camp.isIn(u.x, u.y, attacks ? FOLLOWS : CAMP);
        if (camp.guards.contains(guard)) {
            return atCamp;
        }
        return atCamp && attacks || fence.isIn(u.x, u.y, attacks ? FOLLOWS : 0) || fence.isAtGate(u.x, u.y, GATE);
    }

    private void strike(Guard g) {
        Unit foe = g.foe;
        double blow = g.body.blow();
        g.body.atkTimer = g.body.atkInterval;
        // The last blow is left to the shaman who fights it, not to one who has long gone: it would never fall
        w.damage(foe, foe.isFought(w.time) ? Math.max(0, Math.min(blow, foe.toughness() - 1)) : blow, g.body);
        w.effects.ring(foe.x, foe.y - foe.px * 0.3, 2, foe.px * 0.4, Palette.WHITE, 0.2);
    }
}
