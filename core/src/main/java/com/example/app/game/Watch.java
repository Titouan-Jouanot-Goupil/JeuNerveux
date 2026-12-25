package com.example.app.game;

import com.example.app.core.Palette;
import com.example.app.game.bots.Diplomacy;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The guards of the village, two at each gate: they shoot at the wild creatures that come to the fence or inside it, and at the side of a shaman
 * that hurt somebody of the village. They hit as hard as the strongest ordinary creature of their zone. The last blow on a creature that a shaman
 * fights is not for them; what they bring down brings nobody anything.
 */
final class Watch {

    /** How far a guard shoots, and how far from the fence a wild creature may be (tiles). */
    private static final double REACH_TILES = 8.5, NEAR_TILES = 1.5;
    /** How long an arrow flies, how long the bow is seen drawn, and for how long they shoot at a side that hurt one of theirs, in seconds. */
    private static final double FLIGHT = 0.22, DRAWN = 0.35, ANGRY = 20;

    /** An arrow in the air: from whom, at whom, for how long still. */
    static final class Arrow {
        final double x, y;
        final Unit from, at;
        double left = FLIGHT;

        private Arrow(Unit from, double y, Unit at) {
            this.from = from;
            x = from.x;
            this.y = y;
            this.at = at;
        }

        /** How far it is on its way, 0 to 1. */
        double way() {
            return 1 - Math.max(0, left) / FLIGHT;
        }
    }

    private final World w;
    /** The tiles inside the fence and that one: first column and row, last ones. */
    private final int[] box;
    private final List<Village.Villager> people;
    /** Until when they shoot at each shaman's side (world time), by team. */
    private final double[] angryUntil = new double[Diplomacy.TEAMS];
    final List<Arrow> arrows = new ArrayList<>();
    private final ArrayList<Unit> close = new ArrayList<>();

    /** Of those people, the guards. */
    Watch(World w, int[] box, List<Village.Villager> people) {
        this.w = w;
        this.box = box;
        this.people = people;
        Arrays.fill(angryUntil, Double.NEGATIVE_INFINITY);
    }

    void update(double dt) {
        for (Village.Villager v : people) {
            if (v.who() == Person.GUARD && v.isUp() && v.body.atkTimer <= 0) {
                Unit foe = foeOf(v);
                if (foe != null) {
                    v.body.atkTimer = v.body.atkInterval;
                    arrows.add(new Arrow(v.body, v.y() - w.ts * 0.8, foe));
                }
            }
        }
        for (Arrow a : arrows) {
            a.left -= dt;
            if (a.left <= 0 && !a.at.dead) {
                hit(a);
            }
        }
        arrows.removeIf(a -> a.left <= 0 || a.at.dead);
    }

    /** That side hurt somebody of the village. */
    void remember(int team) {
        angryUntil[team] = w.time + ANGRY;
    }

    boolean isAngryAt(int team) {
        return angryUntil[team] > w.time;
    }

    private Unit foeOf(Village.Villager guard) {
        int foes = 1 << Unit.TEAM_WILD;
        for (int team = 0; team < angryUntil.length; team++) {
            foes |= isAngryAt(team) ? 1 << team : 0;
        }
        w.grid.queryIn(guard.x(), guard.y(), REACH_TILES * w.ts, foes, close);
        Unit best = null;
        for (Unit u : close) {
            if (!u.dead && !u.lent && (u.team != Unit.TEAM_WILD || isIn(u)) && (best == null || u.distanceTo(guard.x(), guard.y()) < best.distanceTo(guard.x(), guard.y()))) {
                best = u;
            }
        }
        return best;
    }

    private boolean isIn(Unit u) {
        double c = u.x / w.ts, r = u.y / w.ts;
        return c > box[0] - NEAR_TILES && c < box[2] + 1 + NEAR_TILES && r > box[1] - NEAR_TILES && r < box[3] + 1 + NEAR_TILES;
    }

    private void hit(Arrow a) {
        double blow = a.from.effectiveDamage();
        w.damage(a.at, a.at.isFought() ? Math.max(0, Math.min(blow, a.at.hp - 1)) : blow, a.from);
        w.effects.ring(a.at.x, a.at.y - a.at.px * 0.3, 2, a.at.px * 0.4, Palette.WHITE, 0.2);
    }

    /** What that one does with its bow: 1 drawn, -1 just let go, 0 neither. */
    int bow(Village.Villager guard) {
        double since = guard.body.atkInterval - Math.max(0, guard.body.atkTimer);
        return since < DRAWN / 2 ? 1 : since < DRAWN ? -1 : 0;
    }
}
