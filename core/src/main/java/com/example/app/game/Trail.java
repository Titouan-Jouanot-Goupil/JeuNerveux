package com.example.app.game;

import com.example.app.world.WorldInfo;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Boot prints from the second zone's entrance to a fire off its road: a way that can be walked, found in the land itself, so that it stands
 * on any island. The same all along a save, another in another one.
 */
final class Trail {

    static final int ZONE = 1;
    /** Tiles walked from the entrance to the fire, at least and at most. */
    private static final int NEAR = 80, FAR = 105;
    /** The fire burns this far from the road and from every altar (tiles), so that nobody finds it by chance. */
    private static final double OFF_ROAD = 12, OFF_ALTARS = 16;
    /** Prints are this many tiles of the way apart, and are seen from this near (tiles). */
    private static final int APART = 1;
    private static final double SEEN_TILES = 8;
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
        int[] from = mode.entrance(ZONE);
        if (from != null) {
            lay(wayFrom(from));
        }
    }

    /** The tiles {col, row} walked from there to where the fire burns, or none. */
    private List<int[]> wayFrom(int[] from) {
        Map<Long, long[]> cameFrom = new HashMap<>();
        List<Long> fires = new ArrayList<>();
        Deque<Long> next = new ArrayDeque<>(List.of(key(from[0], from[1])));
        cameFrom.put(next.peek(), new long[]{-1, 0});
        while (!next.isEmpty()) {
            long at = next.poll();
            int col = col(at), row = row(at);
            long steps = cameFrom.get(at)[1];
            if (steps >= NEAR && isHidden(col, row)) {
                fires.add(at);
            }
            for (int k = 0; steps < FAR && k < 8; k++) {
                int dc = DC[k], dr = DR[k];
                long to = key(col + dc, row + dr);
                if (!cameFrom.containsKey(to) && open(col + dc, row + dr) && (dc == 0 || dr == 0 || open(col + dc, row) && open(col, row + dr))) {
                    cameFrom.put(to, new long[]{at, steps + 1});
                    next.add(to);
                }
            }
        }
        return fires.isEmpty() ? List.of() : back(cameFrom, fires.get((int) Math.floorMod(SaveData.get().created / 1000, (long) fires.size())));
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

    private void lay(List<int[]> way) {
        for (int i = 0; i < way.size(); i += APART) {
            int[] at = way.get(i), before = way.get(Math.max(0, i - APART)), after = way.get(Math.min(way.size() - 1, i + APART));
            double dx = after[0] - before[0], dy = after[1] - before[1], d = Math.max(1e-9, Math.hypot(dx, dy));
            double side = i / APART % 2 == 0 ? 0.13 : -0.13;
            prints.add(new Print((at[0] + 0.5 - dy / d * side) * ts, (at[1] + 0.7 + dx / d * side) * ts, dx / d, dy / d));
        }
    }

    /** Where it ends, or null when no such place was found on this island. */
    Print end() {
        return prints.isEmpty() ? null : prints.get(prints.size() - 1);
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

    /** As far as it was followed; the entrance at first. */
    Print last() {
        return prints.isEmpty() ? null : prints.get(followed);
    }
}
