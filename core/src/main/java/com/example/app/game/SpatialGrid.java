package com.example.app.game;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Uniform grids rebuilt every tick. Neighbour queries only look at nearby cells,
 * which replaces the old "every entity scans every entity" loops (attack lag).
 * Cells are linked lists stored in int arrays: no allocation per tick.
 * <p>
 * There is one window per simulation centre (the player, and each live bot shaman): windows that overlap or nearly touch are
 * merged into their bounding rectangle, so a query never falls into a seam. A query uses the window that holds its point; units
 * outside every window are inactive (frozen).
 */
public final class SpatialGrid {

    /** Windows closer than this (pixels, in cells: 8 cells = 16 tiles) are merged. */
    private static final int MERGE_CELLS = 8;

    private static final class Win {
        double originX, originY;
        int cols = 1, rows = 1;
        int[] head = new int[1];
    }

    private final int cellSize;
    private final ArrayList<Win> wins = new ArrayList<>();
    private int winCount;
    private Unit[] units = new Unit[0];

    public SpatialGrid(int cellSize) {
        this.cellSize = cellSize;
    }

    /** Rebuild for one active window (x, y, width, height in world pixels). */
    public void rebuild(List<Unit> list, double x, double y, int width, int height) {
        rebuild(list, List.of(new double[]{x, y, width, height}));
    }

    /**
     * Rebuild for these active windows ({x, y, width, height} in world pixels each). Units outside every window
     * are not inserted and are flagged inactive: they are frozen until a shaman comes close.
     */
    public void rebuild(List<Unit> list, List<double[]> rects) {
        // Merge windows that overlap or nearly touch (bounding rectangles), until none do
        ArrayList<double[]> merged = new ArrayList<>();
        for (double[] r : rects) {
            merged.add(new double[]{r[0], r[1], r[0] + r[2], r[1] + r[3]});
        }
        double gap = MERGE_CELLS * (double) cellSize;
        boolean again = true;
        while (again) {
            again = false;
            outer:
            for (int i = 0; i < merged.size(); i++) {
                for (int j = i + 1; j < merged.size(); j++) {
                    double[] a = merged.get(i), b = merged.get(j);
                    if (a[0] - gap < b[2] && b[0] - gap < a[2] && a[1] - gap < b[3] && b[1] - gap < a[3]) {
                        a[0] = Math.min(a[0], b[0]);
                        a[1] = Math.min(a[1], b[1]);
                        a[2] = Math.max(a[2], b[2]);
                        a[3] = Math.max(a[3], b[3]);
                        merged.remove(j);
                        again = true;
                        break outer;
                    }
                }
            }
        }
        winCount = merged.size();
        while (wins.size() < winCount) {
            wins.add(new Win());
        }
        for (int k = 0; k < winCount; k++) {
            double[] r = merged.get(k);
            Win wn = wins.get(k);
            wn.originX = r[0];
            wn.originY = r[1];
            int newCols = Math.max(1, (int) (r[2] - r[0]) / cellSize + 1);
            int newRows = Math.max(1, (int) (r[3] - r[1]) / cellSize + 1);
            if (newCols != wn.cols || newRows != wn.rows) {
                wn.cols = newCols;
                wn.rows = newRows;
                wn.head = new int[newCols * newRows];
            }
            Arrays.fill(wn.head, -1);
        }
        if (units.length < list.size()) {
            units = new Unit[list.size() * 2];
        }
        for (int i = 0; i < list.size(); i++) {
            Unit u = list.get(i);
            units[i] = u;
            Win wn = winAt(u.x, u.y);
            u.active = wn != null;
            if (wn == null) {
                u.gridNext = -1;
                continue;
            }
            int cell = cellOf(wn, u.x, u.y);
            u.gridNext = wn.head[cell];
            wn.head[cell] = i;
        }
    }

    /** The window holding (x, y), or null. */
    private Win winAt(double x, double y) {
        for (int k = 0; k < winCount; k++) {
            Win wn = wins.get(k);
            double lx = x - wn.originX, ly = y - wn.originY;
            if (lx >= 0 && ly >= 0 && lx < wn.cols * (double) cellSize && ly < wn.rows * (double) cellSize) {
                return wn;
            }
        }
        return null;
    }

    private int cellOf(Win wn, double x, double y) {
        int c = clamp((int) ((x - wn.originX) / cellSize), wn.cols);
        int r = clamp((int) ((y - wn.originY) / cellSize), wn.rows);
        return r * wn.cols + c;
    }

    private static int clamp(int v, int max) {
        return v < 0 ? 0 : (v >= max ? max - 1 : v);
    }
    /**
     * Nearest living unit of the given team within maxDist of (x, y), optionally also within
     * leashDist of (lx, ly). Returns null when none.
     */
    public Unit nearest(double x, double y, double maxDist, int team, double lx, double ly, double leashDist) {
        return nearestIn(x, y, maxDist, 1 << team, lx, ly, leashDist);
    }

    /** Nearest living unit whose team is in the bit mask (bit t = team t), optionally within leashDist of (lx, ly). */
    public Unit nearestIn(double x, double y, double maxDist, int teamMask, double lx, double ly, double leashDist) {
        Win wn = winAt(x, y);
        if (wn == null) {
            return null;
        }
        int c0 = clamp((int) ((x - maxDist - wn.originX) / cellSize), wn.cols);
        int c1 = clamp((int) ((x + maxDist - wn.originX) / cellSize), wn.cols);
        int r0 = clamp((int) ((y - maxDist - wn.originY) / cellSize), wn.rows);
        int r1 = clamp((int) ((y + maxDist - wn.originY) / cellSize), wn.rows);
        double best = maxDist * maxDist;
        double leash2 = leashDist * leashDist;
        Unit found = null;
        for (int r = r0; r <= r1; r++) {
            for (int c = c0; c <= c1; c++) {
                for (int i = wn.head[r * wn.cols + c]; i != -1; i = units[i].gridNext) {
                    Unit u = units[i];
                    if (((teamMask >> u.team) & 1) == 0 || u.dead) {
                        continue;
                    }
                    double dx = u.x - x;
                    double dy = u.y - y;
                    double d2 = dx * dx + dy * dy;
                    if (d2 < best) {
                        if (leashDist > 0) {
                            double lx2 = u.x - lx;
                            double ly2 = u.y - ly;
                            if (lx2 * lx2 + ly2 * ly2 > leash2) {
                                continue;
                            }
                        }
                        best = d2;
                        found = u;
                    }
                }
            }
        }
        return found;
    }

    public Unit nearest(double x, double y, double maxDist, int team) {
        return nearest(x, y, maxDist, team, 0, 0, -1);
    }

    /** Fill out with every living unit (any team, or the given team if team >= 0) within radius. */
    public void query(double x, double y, double radius, int team, ArrayList<Unit> out) {
        queryIn(x, y, radius, team >= 0 ? 1 << team : -1, out);
    }

    /** Fill out with every living unit whose team is in the bit mask (-1: any team) within radius. */
    public void queryIn(double x, double y, double radius, int teamMask, ArrayList<Unit> out) {
        out.clear();
        Win wn = winAt(x, y);
        if (wn == null) {
            return;
        }
        int c0 = clamp((int) ((x - radius - wn.originX) / cellSize), wn.cols);
        int c1 = clamp((int) ((x + radius - wn.originX) / cellSize), wn.cols);
        int r0 = clamp((int) ((y - radius - wn.originY) / cellSize), wn.rows);
        int r1 = clamp((int) ((y + radius - wn.originY) / cellSize), wn.rows);
        double r2 = radius * radius;
        for (int r = r0; r <= r1; r++) {
            for (int c = c0; c <= c1; c++) {
                for (int i = wn.head[r * wn.cols + c]; i != -1; i = units[i].gridNext) {
                    Unit u = units[i];
                    if (u.dead || ((teamMask >> u.team) & 1) == 0) {
                        continue;
                    }
                    double dx = u.x - x;
                    double dy = u.y - y;
                    if (dx * dx + dy * dy <= r2) {
                        out.add(u);
                    }
                }
            }
        }
    }

    /**
     * Push overlapping units apart (soft collision between creatures). A shaman, the player's or a rival's, is not pushed by
     * the creatures and heroes of its friends (bit t: side t, its own and its allies'); they still step aside for it. In a dead
     * end of zone 7, 12 creatures crowding the tiles below a rival pushed it into the rock harder than it walked out, for up to
     * 9 game hours; then two allies who walked in together held each other there for 5. No more is a creature of the player's in a narrow place.
     */
    public void separate(Unit u, double strength, int friends) {
        Win wn = winAt(u.x, u.y);
        if (wn == null) {
            return;
        }
        double range = u.radius * 2 + 4;
        int c0 = clamp((int) ((u.x - range - wn.originX) / cellSize), wn.cols);
        int c1 = clamp((int) ((u.x + range - wn.originX) / cellSize), wn.cols);
        int r0 = clamp((int) ((u.y - range - wn.originY) / cellSize), wn.rows);
        int r1 = clamp((int) ((u.y + range - wn.originY) / cellSize), wn.rows);
        for (int r = r0; r <= r1; r++) {
            for (int c = c0; c <= c1; c++) {
                for (int i = wn.head[r * wn.cols + c]; i != -1; i = units[i].gridNext) {
                    Unit o = units[i];
                    // isPlayer: any shaman (type == null), a rival's too
                    if (o == u || o.dead || o.isVillager() || !o.isPlayer && (friends & 1 << o.team) != 0) {
                        continue;
                    }
                    double minDist = (u.radius + o.radius) * 0.8;
                    double dx = u.x - o.x;
                    double dy = u.y - o.y;
                    double d2 = dx * dx + dy * dy;
                    if (d2 < minDist * minDist) {
                        double d = Math.sqrt(d2);
                        if (d < 0.01) {
                            dx = (u.id % 7) - 3;
                            dy = (u.id % 5) - 2;
                            d = Math.max(0.5, Math.sqrt(dx * dx + dy * dy));
                        }
                        double push = (minDist - d) / d * strength;
                        // Heavier (bigger) units are pushed less
                        double w = o.px / (double) (u.px + o.px);
                        u.sepX += dx * push * w;
                        u.sepY += dy * push * w;
                    }
                }
            }
        }
    }
}
