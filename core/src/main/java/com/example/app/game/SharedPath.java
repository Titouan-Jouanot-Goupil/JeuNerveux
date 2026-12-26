package com.example.app.game;

import java.util.Arrays;
import java.util.List;

/**
 * One path for many: an A* search over the tiles, from one place out to the farthest walker, that goes on for a while to meet the others. Each tile it
 * went over knows the next one back to that place, so whoever stands on such a tile has its path too, and they all end on the same one.
 */
public final class SharedPath {

    /** How far around the walkers a path may go, as far as creatures move at all, and how many tiles more than for the farthest one are looked at for the others. */
    private static final int AROUND = World.ACTIVE_TILES / 2, MORE = 2000;
    private static final int[] DC = {1, -1, 0, 0}, DR = {0, 0, 1, -1};

    private int left, top, wide, high;
    /** By tile of the ground looked at: the next one back, plus one (0: not gone over), and how many steps that makes. */
    private int[] back = {}, steps = {};
    private boolean[] wanted = {}, done = {};
    /** The tiles to go on from: those as good as the best one, and those that lead a step away first. */
    private Pile now = new Pile(), later = new Pile();

    /** Tiles put on top of each other. */
    private static final class Pile {
        private int[] tiles = new int[256];
        private int size;

        void put(int tile) {
            if (size == tiles.length) {
                tiles = Arrays.copyOf(tiles, 2 * size);
            }
            tiles[size++] = tile;
        }
    }

    /**
     * From that place (column and row) to those tiles, the farthest one first; the walkers' own tiles are open, whatever the walls say. False when there
     * is no way to the first one.
     */
    public boolean search(int[] from, List<int[]> to, NearPath.Walls walls) {
        frame(from, to);
        int start = at(from[0], from[1]), first = at(to.get(0)[0], to.get(0)[1]);
        int missing = 0;
        for (int[] t : to) {
            missing += wanted[at(t[0], t[1])] ? 0 : 1;
            wanted[at(t[0], t[1])] = true;
        }
        back[start] = start + 1;
        now.put(start);
        for (int gone = 0, most = Integer.MAX_VALUE; gone < most && missing > 0 && hasNext(); ) {
            int i = now.tiles[--now.size];
            if (done[i]) {
                continue;
            }
            done[i] = true;
            gone++;
            missing -= wanted[i] ? 1 : 0;
            most = i == first ? 2 * gone + MORE : most;
            spread(i, first, walls);
        }
        return done[first];
    }

    /** The ground looked at: all of them, and as much around. */
    private void frame(int[] from, List<int[]> to) {
        int right = from[0], bottom = from[1];
        left = from[0];
        top = from[1];
        for (int[] t : to) {
            left = Math.min(left, t[0]);
            top = Math.min(top, t[1]);
            right = Math.max(right, t[0]);
            bottom = Math.max(bottom, t[1]);
        }
        left -= AROUND;
        top -= AROUND;
        wide = right + AROUND + 1 - left;
        high = bottom + AROUND + 1 - top;
        if (back.length < wide * high) {
            back = new int[wide * high];
            steps = new int[wide * high];
            wanted = new boolean[wide * high];
            done = new boolean[wide * high];
        }
        Arrays.fill(back, 0);
        Arrays.fill(steps, 0);
        Arrays.fill(wanted, false);
        Arrays.fill(done, false);
        now.size = 0;
        later.size = 0;
    }

    /** A step leads nearer to the farthest one or away from it, never aside: the tiles are taken in the right order with two piles. */
    private boolean hasNext() {
        if (now.size == 0) {
            Pile empty = now;
            now = later;
            later = empty;
        }
        return now.size > 0;
    }

    private void spread(int i, int first, NearPath.Walls walls) {
        for (int k = 0; k < 4; k++) {
            int c = i % wide + DC[k], r = i / wide + DR[k], j = c + r * wide;
            if (c < 0 || r < 0 || c >= wide || r >= high || done[j] || back[j] != 0 && steps[j] <= steps[i] + 1
                    || !wanted[j] && walls.at(left + c, top + r)) {
                continue;
            }
            back[j] = i + 1;
            steps[j] = steps[i] + 1;
            (apart(j, first) < apart(i, first) ? now : later).put(j);
        }
    }

    private int apart(int i, int j) {
        return Math.abs(i % wide - j % wide) + Math.abs(i / wide - j / wide);
    }

    private int at(int col, int row) {
        return col - left + (row - top) * wide;
    }

    /** The search went over that tile. */
    public boolean knows(int col, int row) {
        return col >= left && row >= top && col < left + wide && row < top + high && back[at(col, row)] != 0;
    }

    /** The next tile from that one, which it {@link #knows}, on the way back; the same one at the end of it. */
    public int[] next(int col, int row) {
        int i = back[at(col, row)] - 1;
        return new int[]{left + i % wide, top + i / wide};
    }
}
