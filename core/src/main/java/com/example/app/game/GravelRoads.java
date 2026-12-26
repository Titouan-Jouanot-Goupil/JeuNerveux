package com.example.app.game;

import com.example.app.tile.Plot;
import com.example.app.tile.TileManager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;
import java.util.stream.IntStream;

/**
 * The gravel roads of the village: a street from the camp hut out of each gate, and a narrower road from it to the door of each house and to
 * whatever else is built there, also to the army's camp outside. They go round the houses, on open ground, and share their way where they can.
 */
final class GravelRoads {

    /** How far the street goes on outside a gate (tiles). */
    private static final int OUT = 4;
    /** How far the gravel goes around the fire of the army's camp (tiles). */
    private static final double ROUND_FIRE = 2.4;
    /** What a step costs where there is a road already and where there is none, and what a turn does. */
    private static final int ON_ROAD = 1, NEW = 3, TURN = 2;
    private static final int[] DX = {1, 0, -1, 0}, DY = {0, 1, 0, -1};

    private final int ts, col, row, wide, high;
    private final boolean[] open, gravel;
    /** Where one stops on a walk: before each door, in pixels. */
    final List<double[]> stops = new ArrayList<>();
    final Plot plot;

    /** Inside these tiles (the first column and row, the last ones), its fence already around it. */
    GravelRoads(TileManager map, int ts, int[] box, int[] start, List<Village.Place> places, List<Fence.Gate> gates, Unit fire) {
        this.ts = ts;
        col = box[0] - OUT - 1;
        row = box[1] - OUT - 1;
        wide = box[2] - col + OUT + 2;
        high = box[3] - row + OUT + 2;
        open = new boolean[wide * high];
        gravel = new boolean[wide * high];
        for (int i = 0; i < open.length; i++) {
            int c = col + i % wide, r = row + i / wide;
            open[i] = !map.isSolidTile(c, r) && places.stream().noneMatch(p -> isUnder(p, c, r));
        }
        int from = at(start[0], start[1]);
        for (Fence.Gate g : gates) {
            // Straight through the gate, then to the hut
            int in = at(tile(g.x()), tile(g.y())), way = g.inX() + g.inY() * wide;
            for (int i = -OUT; i <= 1; i++) {
                lay(in + i * way, 2);
            }
            road(in + way, from, 2);
        }
        for (Village.Place p : places) {
            int door = before(p);
            if (door >= 0) {
                road(door, from, 1);
                stops.add(new double[]{(col + door % wide + 0.5) * ts, (row + door / wide + 0.8) * ts});
            }
        }
        int camp = at(tile(fire.x), tile(fire.y));
        road(camp, from, 1);
        for (int i = 0; i < gravel.length; i++) {
            gravel[i] |= open[i] && Math.hypot(i % wide - camp % wide, (i / wide - camp / wide) * 1.3) < ROUND_FIRE;
        }
        plot = new Plot(col, row, wide, gravel);
    }

    private int tile(double pixels) {
        return (int) Math.floor(pixels / ts);
    }

    private int at(int c, int r) {
        return Math.clamp(c - col, 0, wide - 1) + Math.clamp(r - row, 0, high - 1) * wide;
    }

    /** The open tile before its door, or beside the house when the door looks on the water; -1: none. */
    private int before(Village.Place p) {
        int c = tile(p.x()), r = tile(p.y());
        return IntStream.of(at(c, r + 1), at(c + 1, r + 1), at(c - 1, r + 1), at(c + 1, r), at(c - 1, r)).filter(i -> open[i]).findFirst().orElse(-1);
    }

    /** That tile is under what is built there, or behind its walls. */
    private boolean isUnder(Village.Place p, int c, int r) {
        double x = (c + 0.5) * ts, y = (r + 0.5) * ts;
        return Math.abs(x - p.x()) < p.what().wide / 2.0 && y < p.y() && y > p.y() - p.what().high * 0.9;
    }

    /** Gravel there, that many tiles across, where the ground is open. */
    private void lay(int at, int across) {
        for (int i = 0; i < across * across; i++) {
            int x = at % wide + i % across, y = at / wide + i / across;
            if (x < wide && y < high && open[x + y * wide]) {
                gravel[x + y * wide] = true;
            }
        }
    }

    /** The cheapest way between the two, with few turns; none where the water or a rock is in the way. */
    private void road(int from, int to, int across) {
        // A place is a tile and the way one came to it
        int[] cost = new int[open.length * 4], before = new int[open.length * 4];
        Arrays.fill(cost, Integer.MAX_VALUE);
        Arrays.fill(before, -1);
        PriorityQueue<int[]> next = new PriorityQueue<>(Comparator.comparingInt((int[] s) -> s[1]).thenComparingInt(s -> s[0]));
        for (int way = 0; way < 4; way++) {
            cost[from * 4 + way] = 0;
            next.add(new int[]{from * 4 + way, 0});
        }
        while (!next.isEmpty()) {
            int[] s = next.poll();
            int here = s[0] / 4;
            if (here == to) {
                for (int i = s[0]; i >= 0; i = before[i]) {
                    lay(i / 4, across);
                }
                return;
            }
            for (int way = 0; way < 4 && s[1] == cost[s[0]]; way++) {
                int x = here % wide + DX[way], y = here / wide + DY[way], there = x + y * wide;
                if (x < 0 || y < 0 || x >= wide || y >= high || !open[there]) {
                    continue;
                }
                int all = s[1] + (gravel[there] ? ON_ROAD : NEW) + (way == s[0] % 4 ? 0 : TURN);
                if (all < cost[there * 4 + way]) {
                    cost[there * 4 + way] = all;
                    before[there * 4 + way] = s[0];
                    next.add(new int[]{there * 4 + way, all});
                }
            }
        }
    }
}
