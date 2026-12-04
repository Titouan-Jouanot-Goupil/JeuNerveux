package com.example.app.game;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Uniform grid rebuilt every tick. Neighbour queries only look at nearby cells,
 * which replaces the old "every entity scans every entity" loops (attack lag).
 * Cells are linked lists stored in int arrays: no allocation per tick.
 */
public final class SpatialGrid {

    private final int cellSize;
    private int cols = 1, rows = 1;
    private double originX, originY;   // top-left of the active window (world pixels)
    private int[] head = new int[1];
    private Unit[] units = new Unit[0];

    public SpatialGrid(int cellSize) {
        this.cellSize = cellSize;
    }

    /**
     * Rebuild for the active window (x, y, width, height in world pixels). Units outside the window are not
     * inserted and are flagged inactive: they are frozen until the player comes close.
     */
    public void rebuild(List<Unit> list, double x, double y, int width, int height) {
        originX = x;
        originY = y;
        int newCols = Math.max(1, width / cellSize + 1);
        int newRows = Math.max(1, height / cellSize + 1);
        if (newCols != cols || newRows != rows) {
            cols = newCols;
            rows = newRows;
            head = new int[cols * rows];
        }
        Arrays.fill(head, -1);
        if (units.length < list.size()) {
            units = new Unit[list.size() * 2];
        }
        for (int i = 0; i < list.size(); i++) {
            Unit u = list.get(i);
            units[i] = u;
            double lx = u.x - originX, ly = u.y - originY;
            u.active = lx >= 0 && ly >= 0 && lx < cols * (double) cellSize && ly < rows * (double) cellSize;
            if (!u.active) {
                u.gridNext = -1;
                continue;
            }
            int cell = cellOf(u.x, u.y);
            u.gridNext = head[cell];
            head[cell] = i;
        }
    }

    private int cellOf(double x, double y) {
        int c = clamp((int) ((x - originX) / cellSize), cols);
        int r = clamp((int) ((y - originY) / cellSize), rows);
        return r * cols + c;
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
        int c0 = clamp((int) ((x - maxDist - originX) / cellSize), cols);
        int c1 = clamp((int) ((x + maxDist - originX) / cellSize), cols);
        int r0 = clamp((int) ((y - maxDist - originY) / cellSize), rows);
        int r1 = clamp((int) ((y + maxDist - originY) / cellSize), rows);
        double best = maxDist * maxDist;
        double leash2 = leashDist * leashDist;
        Unit found = null;
        for (int r = r0; r <= r1; r++) {
            for (int c = c0; c <= c1; c++) {
                for (int i = head[r * cols + c]; i != -1; i = units[i].gridNext) {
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
        int c0 = clamp((int) ((x - radius - originX) / cellSize), cols);
        int c1 = clamp((int) ((x + radius - originX) / cellSize), cols);
        int r0 = clamp((int) ((y - radius - originY) / cellSize), rows);
        int r1 = clamp((int) ((y + radius - originY) / cellSize), rows);
        double r2 = radius * radius;
        for (int r = r0; r <= r1; r++) {
            for (int c = c0; c <= c1; c++) {
                for (int i = head[r * cols + c]; i != -1; i = units[i].gridNext) {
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

    /** Push overlapping units apart (soft collision between creatures). */
    public void separate(Unit u, double strength) {
        double range = u.radius * 2 + 4;
        int c0 = clamp((int) ((u.x - range - originX) / cellSize), cols);
        int c1 = clamp((int) ((u.x + range - originX) / cellSize), cols);
        int r0 = clamp((int) ((u.y - range - originY) / cellSize), rows);
        int r1 = clamp((int) ((u.y + range - originY) / cellSize), rows);
        for (int r = r0; r <= r1; r++) {
            for (int c = c0; c <= c1; c++) {
                for (int i = head[r * cols + c]; i != -1; i = units[i].gridNext) {
                    Unit o = units[i];
                    if (o == u || o.dead) {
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
