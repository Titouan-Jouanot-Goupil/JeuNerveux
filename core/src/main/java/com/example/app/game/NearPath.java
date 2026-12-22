package com.example.app.game;

import java.util.Arrays;

/**
 * Short-range path finding: a breadth-first search over the tiles around a unit, {@link #REACH} tiles each way. Used by the
 * rivals and by the test autopilot; each walker keeps its own (it reuses its tables).
 */
public final class NearPath {
    /** Tiles that cannot be walked on. */
    public interface Walls {
        boolean at(int col, int row);
    }

    private static final int REACH = 40, SIDE = REACH * 2 + 1;
    private static final int[] DC = {1, -1, 0, 0}, DR = {0, 0, 1, -1};
    /** How many steps ahead the next point is. */
    private static final int AHEAD = 3;
    private final int[] from = new int[SIDE * SIDE], queue = new int[SIDE * SIDE];

    /**
     * Next point (world pixels) on a walkable path of u toward (tx, ty), or toward the closest reachable point;
     * (tx, ty) itself when it cannot get closer.
     */
    public double[] next(World w, Unit u, double tx, double ty, Walls walls) {
        int ts = w.ts, col = (int) (u.x / ts), row = (int) ((u.y - 2) / ts);
        int goalC = clamp((int) (tx / ts) - col + REACH), goalR = clamp((int) ((ty - 2) / ts) - row + REACH);
        int start = REACH + REACH * SIDE;
        int end = search(start, goalC, goalR, col - REACH, row - REACH, walls);
        int step = stepAfterStart(end);
        if (step == start) {
            return new double[]{tx, ty};
        }
        return new double[]{(col + step % SIDE - REACH + 0.5) * ts, (row + step / SIDE - REACH + 0.8) * ts};
    }

    private static int clamp(int v) {
        return Math.max(0, Math.min(SIDE - 1, v));
    }

    /** Spreads from the start; the goal's cell, or the reached cell closest to it. (c0, r0): the map tile of cell 0. */
    private int search(int start, int goalC, int goalR, int c0, int r0, Walls walls) {
        Arrays.fill(from, -2);
        from[start] = -1;
        int goal = goalC + goalR * SIDE, best = start, bestD = Math.abs(goalC - REACH) + Math.abs(goalR - REACH);
        int head = 0, tail = 0;
        queue[tail++] = start;
        while (head < tail) {
            int cur = queue[head++];
            if (cur == goal) {
                return goal;
            }
            for (int k = 0; k < 4; k++) {
                int c = cur % SIDE + DC[k], r = cur / SIDE + DR[k], i = c + r * SIDE;
                if (c < 0 || r < 0 || c >= SIDE || r >= SIDE || from[i] != -2 || walls.at(c0 + c, r0 + r)) {
                    continue;
                }
                from[i] = cur;
                queue[tail++] = i;
                int d = Math.abs(c - goalC) + Math.abs(r - goalR);
                if (d < bestD) {
                    bestD = d;
                    best = i;
                }
            }
        }
        return best;
    }

    /** The cell AHEAD steps after the start on the way to `end`, or `end` when it is closer. */
    private int stepAfterStart(int end) {
        int length = 0;
        for (int c = end; c >= 0; c = from[c]) {
            length++;
        }
        int step = end;
        for (int k = length - 1 - AHEAD; k > 0; k--) {
            step = from[step];
        }
        return step;
    }
}
