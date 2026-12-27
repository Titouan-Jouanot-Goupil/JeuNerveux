package com.example.app.game;

import com.example.app.world.WorldInfo;
import com.example.app.world.ZoneCells;

/**
 * What the shaman knows of the island as a whole: a zone whose boss fell is glimpsed from end to end, and how much of the land
 * was seen (the explorer's achievements).
 */
public final class Exploration {

    /** Enough of the land to have seen it all: 2% of it stands too far inside the mountains to be seen on foot. */
    public static final double ALL_EXPLORED = 0.97, ALL_GLIMPSED = 0.99;
    /** A beaten zone is glimpsed this many cells beyond its land: its walls, lakes and shore. */
    private static final int BEYOND = 3;

    private final FogMap fog;
    /** Read off the game's thread, null until then. */
    private volatile ZoneCells cells;
    private volatile boolean unreadable;
    private boolean caughtUp;
    private int countedAt = -1;
    private double explored, glimpsed;
    private ZoneReveal reveal;

    Exploration(FogMap fog, WorldInfo info) {
        this.fog = fog;
        Thread t = new Thread(() -> read(info), "zone-cells");
        t.setDaemon(true);
        t.start();
    }

    private void read(WorldInfo info) {
        try {
            cells = ZoneCells.read(info, FogMap.CELL);
        } catch (RuntimeException e) {
            System.err.println("Could not read the island's zones: " + e);
            unreadable = true;
        }
    }

    /** Once: the island's files could not be read, so nothing of this is known (the caller tells the player). */
    boolean failed() {
        boolean now = unreadable;
        unreadable = false;
        return now;
    }

    /** Every step: once the zones are known, those beaten before are glimpsed (a save from before this rule, or a new island). */
    void update(boolean[] bossDefeated) {
        if (caughtUp || cells == null) {
            return;
        }
        caughtUp = true;
        for (int z = 0; z < bossDefeated.length; z++) {
            if (bossDefeated[z]) {
                bossFell(z);
            }
        }
    }

    /** The player beat the boss of zone z, who stood on that tile: its whole zone is glimpsed, and the map shows it. */
    void won(int z, int[] boss, double time) {
        if (cells != null) {
            reveal = new ZoneReveal(fog, cells, z, boss, time);
        }
        bossFell(z);
    }

    /** What the small map shows of a zone just won, or null. */
    public ZoneReveal reveal(double time) {
        if (reveal != null && reveal.isOver(time)) {
            reveal = null;
        }
        return reveal;
    }

    /** The boss of zone z fell: its whole zone is glimpsed. */
    private void bossFell(int z) {
        ZoneCells c = cells;
        if (c == null) {
            return;      // still read: update() does it as soon as it is known
        }
        fog.glimpse(i -> c.zoneOf(i) == z, BEYOND);
    }

    /** The share of the land seen clear, 0 to 1. */
    public double explored() {
        count();
        return explored;
    }

    /** The share of the land seen, clear or through the fog, 0 to 1. */
    public double glimpsed() {
        count();
        return glimpsed;
    }

    private void count() {
        ZoneCells c = cells;
        if (c == null || countedAt == fog.version()) {
            return;
        }
        countedAt = fog.version();
        int clear = 0, seen = 0;
        for (int i = 0; i < c.count(); i++) {
            if (c.zoneOf(i) != ZoneCells.NONE) {
                boolean e = fog.isExploredCell(i % fog.cols, i / fog.cols);
                clear += e ? 1 : 0;
                seen += e || fog.isGlimpsedCell(i % fog.cols, i / fog.cols) ? 1 : 0;
            }
        }
        explored = clear / (double) Math.max(1, c.land());
        glimpsed = seen / (double) Math.max(1, c.land());
    }
}
