package com.example.app.game;

/**
 * The expected progression through the 10 zones, shared by the game (waystone starts) and the balance
 * simulator: the shaman enters zone z around level {@link #entryLevel(int)} and needs camp upgrade tier z+1
 * (see {@link #tierRanks(int)}) to beat its boss.
 */
public final class Progression {

    public static final int LEVELS_PER_ZONE = 4;
    public static final int ZONES = 10;

    private Progression() {
    }

    /** Level of a run started at the entrance of zone z (waystone), and the expected level when entering it. */
    public static int entryLevel(int z) {
        return 1 + LEVELS_PER_ZONE * Math.max(0, z);
    }

    /** Creature tier (0..9) of zone `zone` in a world of `zones` zones: other sizes are stretched over the 10 tiers. */
    public static int tierOf(int zone, int zones) {
        int last = ZONES - 1;
        if (zones <= 1 || zones == ZONES) {
            return Math.max(0, Math.min(zone, last));
        }
        return Math.max(0, Math.min(last, (int) Math.round(zone * (double) last / (zones - 1))));
    }

    /** Camp upgrade tier k (0..10): ranks of {Vitality, Strength, Pack Bond, Leadership}. Boss z needs tier z+1. */
    public static int[] tierRanks(int k) {
        int main = (int) Math.round(2.5 * k);
        return new int[]{main, main, main, 2 * k};
    }
}
