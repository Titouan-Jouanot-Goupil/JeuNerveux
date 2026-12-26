package com.example.app.game;

import java.util.Comparator;
import java.util.List;

/**
 * The wild around the village: every so often a calm pack that roams not far comes up to the fence, and now and then one tries a gate, where
 * the guards meet it. Not while the Trainer's creatures fight, whom nobody may disturb.
 */
final class Prowlers {

    /** Somebody is near enough to the village to see them, and a pack to come (tiles). */
    private static final double SEEN_TILES = 40, COMES_TILES = 30;
    /** Seconds between two of them, and how many out of 100 try a gate. */
    private static final double WAITS = 9, WAITS_MORE = 10;
    private static final int TRY_GATE = 12;
    /** How near to the fence they come (tiles), and for how long they are on their way at most (seconds). */
    private static final double FROM = 1.5, TO = 6, WAY_SECONDS = 45;
    /** How far from the army's camp they stay (tiles). */
    private static final double OFF_CAMP = 3;

    private final World w;
    private final Fence fence;
    private final ArmyCamp camp;
    private final List<double[]> inside;
    private final double x, y;
    private double wait = WAITS;

    /** Around that fence, whose middle is there (pixels), not in that camp; who gets in goes to one of these places. */
    Prowlers(World w, Fence fence, ArmyCamp camp, List<double[]> inside, double x, double y) {
        this.w = w;
        this.fence = fence;
        this.camp = camp;
        this.inside = inside;
        this.x = x;
        this.y = y;
    }

    void update(double dt) {
        wait -= dt;
        if (wait > 0 || w.mode.trial() != null || w.player == null || w.player.distanceTo(x, y) > SEEN_TILES * w.ts) {
            return;
        }
        wait = WAITS + Math.random() * WAITS_MORE;
        List<WildPack> calm = calm();
        if (!inside.isEmpty() && Math.random() * 100 < TRY_GATE) {
            double[] to = inside.get((int) (Math.random() * inside.size()));
            calm.stream().filter(p -> seesGate(p.leader(), to)).findFirst().ifPresent(p -> p.roamTo(to[0], to[1], WAY_SECONDS));
        } else if (!calm.isEmpty()) {
            comeNear(calm.get(0));
        }
    }

    /** Nothing stands between it and the gate it would take to go there. */
    private boolean seesGate(Unit first, double[] to) {
        double[] gate = fence.way(first.x, first.y, to[0], to[1]);
        return gate != null && w.clearLine(first.x, first.y, gate[0], gate[1]);
    }

    /** The Trainer's fight begins: whoever was on its way in goes elsewhere. */
    void callOff() {
        for (WildPack p : w.packs) {
            if (p.hasRoamGoal && fence.isIn(p.roamX, p.roamY, 0)) {
                p.hasRoamGoal = false;
            }
        }
    }

    /** The packs of ordinary creatures that roam about outside, the nearest first. */
    private List<WildPack> calm() {
        return w.packs.stream().filter(this::isCalm).sorted(Comparator.comparingDouble((WildPack p) -> p.leader().distanceTo(x, y))).toList();
    }

    private boolean isCalm(WildPack p) {
        Unit first = p.leader();
        return first != null && first.active && p.roams && !p.hunting && !p.aggro && !p.returning && p.prey == null
                && first.distanceTo(x, y) < COMES_TILES * w.ts && !fence.isIn(first.x, first.y, 0) && p.members.stream().noneMatch(m -> m.elite || m.boss);
    }

    /** To some open ground before the fence, that it walks straight to. */
    private void comeNear(WildPack pack) {
        Unit first = pack.leader();
        for (int tries = 0; tries < 40; tries++) {
            double turn = Math.random() * 2 * Math.PI, far = Math.random() * COMES_TILES * w.ts, toX = x + Math.cos(turn) * far, toY = y + Math.sin(turn) * far;
            if (fence.isIn(toX, toY, TO) && !fence.isIn(toX, toY, FROM) && !camp.isIn(toX, toY, OFF_CAMP) && !w.isBlocked(toX, toY, first) && w.clearLine(first.x, first.y, toX, toY)) {
                pack.roamTo(toX, toY, WAY_SECONDS);
                return;
            }
        }
    }
}
