package com.example.app.game;

import com.example.app.core.Gfx;
import com.example.app.world.ZoneCells;

/**
 * What the small map shows when the player beats a zone's boss: it opens on the whole zone, the fog lifts from the boss's place outwards,
 * then it goes back to the shaman. Only the look of it: the zone is known at once ({@link Exploration#bossFell}).
 */
public final class ZoneReveal {

    /** Seconds: the map opens (and closes) in OPEN, the fog lifts in LIFT, the zone stays in sight for HOLD. */
    private static final double OPEN = 0.7, LIFT = 3, HOLD = 1.3;
    public static final double SECONDS = 2 * OPEN + LIFT + HOLD;
    /** Squares of fog along the map's side, and how many of them the edge of the lifting fog takes. */
    private static final int SQUARES = 44, EDGE = 5;
    /** Land around the zone in the picture, as a share of it. */
    private static final double MARGIN = 0.06;

    /** The part of the island shown: its first tile, and its side in tiles. */
    private double col = Double.MAX_VALUE, row = Double.MAX_VALUE, side;
    private final double start, bossCol, bossRow;
    /** The squares that were in the dark before the boss fell. */
    private final boolean[] dark = new boolean[SQUARES * SQUARES];
    /** From the boss to the farthest of them, tiles. */
    private double farthest = 1;

    /** Before the zone is glimpsed: what is dark now is what will be uncovered. */
    ZoneReveal(FogMap fog, ZoneCells cells, int zone, int[] boss, double time) {
        start = time;
        bossCol = boss[0];
        bossRow = boss[1];
        frame(fog, cells, zone);
        for (int i = 0; i < dark.length; i++) {
            double c = col + (i % SQUARES + 0.5) * square(), r = row + (i / SQUARES + 0.5) * square();
            dark[i] = !fog.isGlimpsedTile((int) c, (int) r);
            farthest = dark[i] ? Math.max(farthest, away(i)) : farthest;
        }
    }

    /** The smallest square around the zone's land, and a little more. */
    private void frame(FogMap fog, ZoneCells cells, int zone) {
        int right = 0, bottom = 0;
        for (int i = 0; i < cells.count(); i++) {
            if (cells.zoneOf(i) == zone) {
                int x = i % fog.cols * FogMap.CELL, y = i / fog.cols * FogMap.CELL;
                col = Math.min(col, x);
                row = Math.min(row, y);
                right = Math.max(right, x + FogMap.CELL);
                bottom = Math.max(bottom, y + FogMap.CELL);
            }
        }
        double width = right - col, height = bottom - row;
        side = Math.max(width, height) * (1 + 2 * MARGIN);
        col -= (side - width) / 2;
        row -= (side - height) / 2;
    }

    private double square() {
        return side / SQUARES;
    }

    private double away(int i) {
        return Math.hypot(col + (i % SQUARES + 0.5) * square() - bossCol, row + (i / SQUARES + 0.5) * square() - bossRow);
    }

    boolean isOver(double time) {
        return time - start >= SECONDS;
    }

    /** How far the map is open on the zone at that time: 0 on the shaman, 1 on the whole zone. */
    double open(double time) {
        double t = time - start, share = Math.max(0, Math.min(1, Math.min(t, SECONDS - t) / OPEN));
        return share * share * (3 - 2 * share);
    }

    /** From this part of the island {first column, first row, columns, rows} to the zone, as far as the map is open. */
    double[] window(double[] from, double time) {
        double[] zone = {col, row, side, side};
        for (int i = 0; i < zone.length; i++) {
            zone[i] = from[i] + (zone[i] - from[i]) * open(time);
        }
        return zone;
    }

    /** How dark that square still is: 1 before the edge of the lifting fog comes by, 0 after it. */
    private double veil(int i, double time) {
        double lifted = (time - start - OPEN) / LIFT * (farthest + EDGE * square());
        return dark[i] ? Math.max(0, Math.min(1, (away(i) - lifted) / (EDGE * square()) + 1)) : 0;
    }

    /** How much of the zone's dark is still there, 0 to 1. */
    public double left(double time) {
        double all = 0, left = 0;
        for (int i = 0; i < dark.length; i++) {
            all += dark[i] ? 1 : 0;
            left += veil(i, time);
        }
        return all == 0 ? 0 : left / all;
    }

    /** The fog not lifted yet, gold where it goes; the island's tile (0, 0) is at (ox, oy), `scale` pixels a tile. */
    void draw(Gfx g, double ox, double oy, double scale, double time) {
        for (int i = 0; i < dark.length; i++) {
            double veil = veil(i, time);
            if (veil > 0) {
                int x = (int) Math.round(ox + (col + i % SQUARES * square()) * scale), y = (int) Math.round(oy + (row + i / SQUARES * square()) * scale);
                int right = (int) Math.round(ox + (col + (i % SQUARES + 1) * square()) * scale);
                int bottom = (int) Math.round(oy + (row + (i / SQUARES + 1) * square()) * scale);
                boolean edge = veil < 1;
                g.setColor(edge ? 120 : 22, edge ? 104 : 24, edge ? 60 : 32, (int) (255 * veil));
                g.fillRect(x, y, right - x, bottom - y);
            }
        }
    }
}
