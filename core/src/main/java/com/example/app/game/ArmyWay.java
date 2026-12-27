package com.example.app.game;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * How the creatures of one shaman reach the one they follow: their shaman, or the fire of their camp. Who can walk straight to its place does. For all the others
 * together one path is searched, for the farthest of them, and they all take it ({@link SharedPath}); those who fly have one of their own, over water.
 */
final class ArmyWay {

    /** Each one looks where it goes, and a path is searched at most, this often (seconds). */
    private static final double LOOKS = 0.25, SEARCHES = 0.5;
    /** Who has no way there is left out of the search for so long (seconds); further than that it is brought to his side at once (tiles). */
    private static final double LEFT_OUT = 4, TOO_FAR = 20;
    /** Beside the one it follows it need not reach its very place, on a tree for one (tiles). */
    private static final double BESIDE = 4;
    /** A straight way is looked at this often (tiles), and the path that far ahead; who sees less of it than the last one is in a narrow place. */
    private static final double SAMPLE = 0.4;
    private static final int AHEAD = 12, NARROW = 2;

    /** Those who walk, or those who fly. */
    private static final class Kind {
        private final SharedPath path = new SharedPath();
        /** Who could not go straight there since the last search. */
        private final List<Unit> lost = new ArrayList<>();
        /** The tile the path leads to. */
        private int[] end = {0, 0};
    }

    private final World w;
    private final Kind walking = new Kind(), flying = new Kind();
    /** Who has no way at all, and until when it is left out. */
    private final Map<Unit, Double> noWay = new HashMap<>();
    private double searches;

    ArmyWay(World w) {
        this.w = w;
    }

    // ------------------------------------------------------------------ ONE CREATURE

    /** Where it goes first on its way to its place beside that one. */
    double[] first(Unit u, Unit leader, double[] place) {
        if (w.time >= u.looks || u.via != null && u.distanceTo(u.via[0], u.via[1]) < 0.3 * w.ts) {
            u.looks = w.time + LOOKS;
            u.squeezes = false;
            u.via = look(u, leader, place);
        }
        return u.via != null ? u.via : place;
    }

    /** Null: straight on. */
    private double[] look(Unit u, Unit leader, double[] place) {
        double[] out = camp() == null ? null : camp().wayOut(u, place);
        if (out != null || isClear(u, place)) {
            return out;
        }
        double[] there = {leader.x, leader.y};
        if (isClear(u, there)) {
            return u.distanceTo(leader) < BESIDE * w.ts ? null : there;
        }
        Kind kind = u.flying ? flying : walking;
        if (!kind.lost.contains(u)) {
            kind.lost.add(u);
        }
        return along(u, kind.path);
    }

    private ArmyCamp camp() {
        Village village = w.mode.village();
        return village == null ? null : village.camp;
    }

    /** It can walk straight there; not between two rocks that touch by a corner, where it moves neither aside nor on. */
    private boolean isClear(Unit u, double[] to) {
        int parts = (int) Math.ceil(u.distanceTo(to[0], to[1]) / (SAMPLE * w.ts));
        double[] last = {u.x, u.y};
        for (int i = 1; i <= parts; i++) {
            double[] next = {u.x + (to[0] - u.x) * i / parts, u.y + (to[1] - u.y) * i / parts};
            if (isShut(u, next) || isShut(u, new double[]{next[0], last[1]}) && isShut(u, new double[]{last[0], next[1]})) {
                return false;
            }
            last = next;
        }
        return true;
    }

    private boolean isShut(Unit u, double[] at) {
        return w.isBlocked(at[0], at[1], u) || camp() != null && camp().isShut(u, at[0], at[1]);
    }

    /** The farthest place of the path that it can walk straight to, the next one at least; null when it stands off the path or at its end. */
    private double[] along(Unit u, SharedPath path) {
        int[] at = tile(u.x, u.y);
        if (!path.knows(at[0], at[1])) {
            return null;
        }
        List<int[]> ahead = new ArrayList<>();
        for (int[] next = path.next(at[0], at[1]); ahead.size() < AHEAD && !Arrays.equals(next, at); next = path.next(at[0], at[1])) {
            ahead.add(next);
            at = next;
        }
        if (ahead.isEmpty()) {
            return null;
        }
        int far = ahead.size() - 1;
        while (far > 0 && !isClear(u, middle(ahead.get(far)[0], ahead.get(far)[1]))) {
            far--;
        }
        u.squeezes = far < NARROW;
        return middle(ahead.get(far)[0], ahead.get(far)[1]);
    }

    private int[] tile(double x, double y) {
        return new int[]{(int) (x / w.ts), (int) ((y - 2) / w.ts)};
    }

    /** Where one stands on a tile. */
    private double[] middle(int col, int row) {
        return new double[]{(col + 0.5) * w.ts, (row + 0.8) * w.ts};
    }

    // ------------------------------------------------------------------ THE PATH OF ALL

    /** Once a step: a path to that one when somebody needs one. */
    void update(Unit leader) {
        if (w.time < searches || leader == null) {
            return;
        }
        searches = w.time + SEARCHES;
        noWay.values().removeIf(until -> until < w.time);
        update(walking, leader);
        update(flying, leader);
    }

    private void update(Kind kind, Unit leader) {
        kind.lost.removeIf(u -> u.dead || noWay.containsKey(u));
        kind.lost.sort(Comparator.comparingDouble(u -> -u.distanceTo(leader)));
        if (!kind.lost.isEmpty()) {
            Unit farthest = kind.lost.get(0);
            double[] at = camp() == null ? new double[]{leader.x, leader.y} : camp().place(farthest, leader.x, leader.y);
            int[] end = tile(at[0], at[1]);
            List<int[]> from = kind.lost.stream().map(u -> tile(u.x, u.y)).toList();
            if (!Arrays.equals(end, kind.end) || !from.stream().allMatch(t -> kind.path.knows(t[0], t[1]))) {
                kind.end = end;
                if (!kind.path.search(end, from, (col, row) -> isShut(farthest, middle(col, row)))) {
                    leaveOut(farthest, leader);
                }
            }
        }
        kind.lost.clear();
    }

    private void leaveOut(Unit u, Unit leader) {
        noWay.put(u, w.time + LEFT_OUT);
        if (u.distanceTo(leader) > TOO_FAR * w.ts) {
            w.bring(u, leader);
        }
    }

    /** Where nothing moves any more, that far from every shaman, they would stay for good. */
    void fetch(List<Unit> army, Unit leader) {
        for (Unit u : army) {
            if (!u.active && !u.dead) {
                w.bring(u, leader);
            }
        }
    }
}
