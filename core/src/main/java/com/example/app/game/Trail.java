package com.example.app.game;

import com.example.app.world.WorldInfo;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Boot prints beside the second zone's road, which leave it for a fire away from it: who walks along the road cannot miss them. A way that can
 * be walked, found in the land itself, so that it stands on any island. The same all along a save, another in another one.
 */
final class Trail {

    static final int ZONE = 1;
    /** They begin this far along the zone's road (a share of it), or up to that much farther. */
    private static final double FIRST = 0.1, SPREAD = 0.2;
    /** They go beside the road, this far from its middle (tiles), for that many tiles; then they leave it. */
    private static final double BESIDE = 2.5, STILL_BESIDE = 5, ALONG = 14;
    /** This near the place where they leave it they may still be seen from the road (tiles). */
    private static final double LEAVING = 10;
    /** Tiles walked from the road to the fire, at least and at most. */
    private static final int NEAR = 45, FAR = 65;
    /** The fire burns this far from the road, from where they begin and leave it, and from every altar (tiles): only the prints lead to it. */
    private static final double OFF_ROAD = 18, AWAY = 28, OFF_ALTARS = 16;
    /** Prints are this many tiles of the way apart, are seen from this near, and noticed from that near (tiles). */
    private static final int APART = 1;
    /** The way is rounded over this many tiles before and after, and swings up to this far from it (tiles). */
    private static final int ROUND = 4;
    private static final double SWING = 0.9;
    private static final double SEEN_TILES = 8, NOTICED_TILES = 6;
    private static final int[] DC = {1, -1, 0, 0, 1, 1, -1, -1}, DR = {0, 0, 1, -1, 1, -1, 1, -1};

    /** One print: where (pixels) and which way it goes. */
    record Print(double x, double y, double dx, double dy) {
    }

    private final AdventureMode mode;
    private final int ts;
    final List<Print> prints = new ArrayList<>();
    /** How many of them were followed since the game was opened. */
    private int followed;

    Trail(AdventureMode mode) {
        this.mode = mode;
        ts = mode.w.ts;
        long chosen = SaveData.get().created / 1000;
        int[] road = mode.roadTile(ZONE, FIRST + SPREAD * (chosen % 10) / 10);
        int[] from = road == null ? null : beside(road);
        if (from != null) {
            Map<Long, long[]> besideRoad = walk(key(from[0], from[1]), 4 * (int) ALONG, this::isBeside);
            long leaves = besideRoad.keySet().stream().filter(at -> isFarther(at, from)).findFirst().orElse(key(from[0], from[1]));
            Map<Long, long[]> away = walk(leaves, FAR, (col, row) -> isOffRoad(col, row, leaves));
            List<Long> fires = away.keySet().stream().filter(at -> away.get(at)[1] >= NEAR && isAway(at, leaves) && isAway(at, key(from[0], from[1])) && isHidden(col(at), row(at))).toList();
            if (!fires.isEmpty()) {
                List<int[]> way = back(besideRoad, leaves);
                way.addAll(back(away, fires.get((int) Math.floorMod(chosen, (long) fires.size()))));
                lay(way, new Random(chosen));
            }
        }
    }

    /** The nearest tile beside that one of the road, or null. */
    private int[] beside(int[] road) {
        int[] best = null;
        for (int row = road[1] - 6; row <= road[1] + 6; row++) {
            for (int col = road[0] - 6; col <= road[0] + 6; col++) {
                double d = Math.hypot(col - road[0], row - road[1]);
                if (isBeside(col, row) && (best == null || d < Math.hypot(best[0] - road[0], best[1] - road[1]))) {
                    best = new int[]{col, row};
                }
            }
        }
        return best;
    }

    private boolean isBeside(int col, int row) {
        double tiles = open(col, row) ? mode.tilesFromRoad(ZONE, col, row) : 0;
        return tiles >= BESIDE && tiles <= STILL_BESIDE;
    }

    /** Out of sight of who walks along the road, but where they leave it: come upon farther on, they would be found by their end. */
    private boolean isOffRoad(int col, int row, long leaves) {
        double road = mode.tilesFromRoad(ZONE, col, row);
        return open(col, row) && (road > NOTICED_TILES || road >= BESIDE && Math.hypot(col - col(leaves), row - row(leaves)) <= LEAVING);
    }

    /** Nobody who stands there sees a fire on that tile. */
    private static boolean isAway(long fire, long from) {
        return Math.hypot(col(fire) - col(from), row(fire) - row(from)) >= AWAY;
    }

    /** That tile is far enough along the road from there, on the way to the next zone. */
    private boolean isFarther(long at, int[] from) {
        return Math.hypot(col(at) - from[0], row(at) - from[1]) >= ALONG && mode.roadProgress(ZONE, col(at), row(at)) > mode.roadProgress(ZONE, from[0], from[1]);
    }

    /** Ground the way may take. */
    private interface Ground {
        boolean takes(int col, int row);
    }

    /** Every tile walked to from there over such ground, the nearest first, with the tile before it and the steps to it. */
    private Map<Long, long[]> walk(long from, int most, Ground ground) {
        Map<Long, long[]> cameFrom = new LinkedHashMap<>();
        Deque<Long> next = new ArrayDeque<>(List.of(from));
        cameFrom.put(from, new long[]{-1, 0});
        while (!next.isEmpty()) {
            long at = next.poll();
            int col = col(at), row = row(at);
            long steps = cameFrom.get(at)[1];
            for (int k = 0; steps < most && k < 8; k++) {
                int dc = DC[k], dr = DR[k];
                long to = key(col + dc, row + dr);
                if (!cameFrom.containsKey(to) && ground.takes(col + dc, row + dr) && (dc == 0 || dr == 0 || open(col + dc, row) && open(col, row + dr))) {
                    cameFrom.put(to, new long[]{at, steps + 1});
                    next.add(to);
                }
            }
        }
        return cameFrom;
    }

    private static List<int[]> back(Map<Long, long[]> cameFrom, long fire) {
        List<int[]> way = new ArrayList<>();
        for (long at = fire; at != -1; at = cameFrom.get(at)[0]) {
            way.add(new int[]{col(at), row(at)});
        }
        Collections.reverse(way);
        return way;
    }

    private static long key(int col, int row) {
        return (long) col << 32 | row;
    }

    private static int col(long key) {
        return (int) (key >> 32);
    }

    private static int row(long key) {
        return (int) key;
    }

    private boolean open(int col, int row) {
        var map = mode.w.host.tileM;
        return map.zoneAt(col, row) == ZONE && !map.isSolidTile(col, row) && !map.isSolidTile(col, row - 1);
    }

    /** Open ground around, away from the road and from what sleeps on an altar. */
    private boolean isHidden(int col, int row) {
        for (int k = 0; k < 9; k++) {
            if (!open(col + k % 3 * 2 - 2, row + k / 3 * 2 - 2)) {
                return false;
            }
        }
        return mode.tilesFromRoad(ZONE, col, row) > OFF_ROAD && altars().stream().allMatch(a -> Math.hypot(a[0] - col, a[1] - row) > OFF_ALTARS);
    }

    private List<int[]> altars() {
        WorldInfo info = mode.info();
        List<int[]> altars = new ArrayList<>(List.of(info.eliteSpotsOf(ZONE)));
        altars.add(info.boss[ZONE]);
        for (WorldInfo.Gate g : info.sideGates()) {
            if (g.guard != null) {
                altars.add(g.guard);
            }
        }
        return altars;
    }

    /** A foot on each side of the way, no two steps the same. */
    private void lay(List<int[]> tiles, Random dice) {
        List<double[]> way = wander(tiles, dice);
        for (int i = 0; i < way.size(); i += APART) {
            double[] at = way.get(i), before = way.get(Math.max(0, i - APART)), after = way.get(Math.min(way.size() - 1, i + APART));
            double dx = after[0] - before[0], dy = after[1] - before[1], d = Math.max(1e-9, Math.hypot(dx, dy));
            double side = (i / APART % 2 == 0 ? 1 : -1) * (0.1 + 0.08 * dice.nextDouble()), turned = (dice.nextDouble() - 0.5) * 0.5;
            double c = Math.cos(turned), s = Math.sin(turned), onward = (dice.nextDouble() - 0.5) * 0.3;
            prints.add(new Print((at[0] + 0.5 + (dx * onward - dy * side) / d) * ts, (at[1] + 0.7 + (dy * onward + dx * side) / d) * ts, (dx * c - dy * s) / d, (dy * c + dx * s) / d));
        }
    }

    /**
     * Nobody walks from the middle of a tile to the middle of the next: the corners are round, and the way swings slowly from side to side. It
     * begins and ends where it did, and stays on ground that is open.
     */
    private List<double[]> wander(List<int[]> tiles, Random dice) {
        List<double[]> out = new ArrayList<>();
        double first = dice.nextDouble() * 6, second = dice.nextDouble() * 6;
        int last = tiles.size() - 1;
        for (int i = 0; i <= last; i++) {
            int reach = Math.min(ROUND, Math.min(i, last - i));
            double x = 0, y = 0;
            for (int k = i - reach; k <= i + reach; k++) {
                x += tiles.get(k)[0] / (2.0 * reach + 1);
                y += tiles.get(k)[1] / (2.0 * reach + 1);
            }
            int[] a = tiles.get(i - reach), b = tiles.get(i + reach), own = tiles.get(i);
            double dx = b[0] - a[0], dy = b[1] - a[1], d = Math.max(1, Math.hypot(dx, dy));
            double swing = SWING * reach / ROUND * (0.6 * Math.sin(i / 3.1 + first) + 0.4 * Math.sin(i / 1.7 + second));
            double[] at = {x - dy / d * swing, y + dx / d * swing};
            boolean isOpen = open((int) Math.round(at[0]), (int) Math.round(at[1])) && mode.tilesFromRoad(ZONE, (int) Math.round(at[0]), (int) Math.round(at[1])) >= BESIDE;
            out.add(isOpen ? at : new double[]{own[0], own[1]});
        }
        return out;
    }

    /** Where it ends, or null when no such place was found on this island. */
    Print end() {
        return prints.isEmpty() ? null : prints.get(prints.size() - 1);
    }

    /** The shaman is near enough to notice them. */
    boolean isNoticedBy(Unit shaman) {
        return prints.stream().anyMatch(p -> shaman.distanceTo(p.x, p.y) < NOTICED_TILES * ts);
    }

    /** The shaman walks along it. */
    void update(Unit shaman) {
        for (int i = prints.size() - 1; i > followed; i--) {
            if (shaman.distanceTo(prints.get(i).x, prints.get(i).y) < SEEN_TILES * ts) {
                followed = i;
                return;
            }
        }
    }

    /** As far as it was followed. */
    Print last() {
        return prints.isEmpty() ? null : prints.get(followed);
    }
}
