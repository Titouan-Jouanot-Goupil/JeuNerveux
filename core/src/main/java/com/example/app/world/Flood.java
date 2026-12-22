package com.example.app.world;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.IntPredicate;
import java.util.function.IntUnaryOperator;

/**
 * A flood over a grid of cells (index = x + y * width): from its sources it spreads by the 4 sides through the cells it may
 * enter, the nearest first. Walking distances, shortest ways, connected areas and "the nearest one" all come from it.
 */
final class Flood {

    /** Steps from the nearest source, -1 where it did not get. */
    final int[] dist;
    private final int width;
    private final int[] from, order;
    private int head, count;

    Flood(int width, int height) {
        this.width = width;
        dist = new int[width * height];
        from = new int[dist.length];
        order = new int[dist.length];
        Arrays.fill(dist, -1);
    }

    Flood source(int cell) {
        if (dist[cell] < 0) {
            reach(cell, -1, 0);
        }
        return this;
    }

    Flood sources(IntPredicate which) {
        for (int i = 0; i < dist.length; i++) {
            if (which.test(i)) {
                source(i);
            }
        }
        return this;
    }

    Flood spread(IntPredicate enters) {
        return spread(Integer.MAX_VALUE, enters);
    }

    /** Spreads at most that many steps away; called again after new sources, it goes on from them. */
    Flood spread(int steps, IntPredicate enters) {
        while (head < count) {
            int i = order[head++], x = i % width;
            if (dist[i] >= steps) {
                continue;
            }
            if (x > 0) {
                enter(i - 1, i, enters);
            }
            if (x < width - 1) {
                enter(i + 1, i, enters);
            }
            if (i >= width) {
                enter(i - width, i, enters);
            }
            if (i + width < dist.length) {
                enter(i + width, i, enters);
            }
        }
        return this;
    }

    private void enter(int cell, int by, IntPredicate enters) {
        if (dist[cell] < 0 && enters.test(cell)) {
            reach(cell, by, dist[by] + 1);
        }
    }

    private void reach(int cell, int by, int steps) {
        dist[cell] = steps;
        from[cell] = by;
        order[count++] = cell;
    }

    /** How many cells it reached, and the k-th of them: sources first, then nearest first. */
    int reached() {
        return count;
    }

    int cell(int k) {
        return order[k];
    }

    /** The first cell reached that is such, or -1. */
    int first(IntPredicate such) {
        for (int k = 0; k < count; k++) {
            if (such.test(order[k])) {
                return order[k];
            }
        }
        return -1;
    }

    /** The farthest cell (the first reached at that distance), or -1 when it did not leave its sources. */
    int farthest() {
        int most = count == 0 ? 0 : dist[order[count - 1]];
        return most == 0 ? -1 : first(i -> dist[i] == most);
    }

    /** The last cell reached, or -1 when it did not leave its sources. */
    int last() {
        return count == 0 || dist[order[count - 1]] == 0 ? -1 : order[count - 1];
    }

    /** The way to a cell it reached: from its source to the cell. */
    int[] way(int cell) {
        int[] cells = new int[dist[cell] + 1];
        for (int i = cell; i >= 0; i = from[i]) {
            cells[dist[i]] = i;
        }
        return cells;
    }

    /** For each cell, the source it was reached from (its nearest one), or -1. */
    int[] nearestSource() {
        int[] source = new int[dist.length];
        Arrays.fill(source, -1);
        for (int k = 0; k < count; k++) {
            int i = order[k];
            source[i] = from[i] < 0 ? i : source[from[i]];
        }
        return source;
    }

    /** Connected areas of a grid: the area of each cell (-1: none), and the size of each area. */
    record Areas(int[] of, List<Integer> sizes) {
        int sizeAt(int cell) {
            return of[cell] < 0 ? 0 : sizes.get(of[cell]);
        }
    }

    /** The areas of neighbour cells of the same kind (a negative kind belongs to none), numbered from the first cell on. */
    static Areas areas(int width, int height, IntUnaryOperator kind) {
        Flood f = new Flood(width, height);
        int[] of = new int[f.dist.length];
        Arrays.fill(of, -1);
        List<Integer> sizes = new ArrayList<>();
        for (int s = 0; s < of.length; s++) {
            int k = kind.applyAsInt(s), before = f.count;
            if (k < 0 || of[s] >= 0) {
                continue;
            }
            f.source(s).spread(i -> kind.applyAsInt(i) == k);
            for (int c = before; c < f.count; c++) {
                of[f.order[c]] = sizes.size();
            }
            sizes.add(f.count - before);
        }
        return new Areas(of, sizes);
    }
}
