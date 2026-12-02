package com.example.app.game;

/**
 * Geometry of the adventure map (shared by the map generator and the game):
 * four zones from west to east, separated by walls with a gate guarded by the zone's boss.
 */
public final class AdventureLayout {

    public static final String MAP = "adventure";
    public static final int COLS = 150;
    public static final int ROWS = 64;

    public static final int ZONES = 4;
    public static final int[] ZONE_START = {1, 41, 81, 121};
    public static final int[] ZONE_END = {39, 79, 119, 148};
    /** Wall column east of zone i (zones 0..2). */
    public static final int[] DIVIDER = {40, 80, 120};
    public static final int GATE_ROW0 = 29;
    public static final int GATE_ROW1 = 34;

    public static final int START_COL = 5;
    public static final int START_ROW = 31;
    /** Boss arena center of each zone (col, row), in front of the gate. */
    public static final int[][] BOSS_TILE = {{33, 31}, {73, 31}, {113, 31}, {138, 31}};

    public static final String[] ZONE_NAMES = {"Whisper Meadow", "Thornwood Forest", "Howling Peaks", "Bear Den"};
    public static final AnimalType[] BOSSES = {AnimalType.RAT_KING, AnimalType.ALPHA_FOX, AnimalType.WOLF_ALPHA, AnimalType.GREAT_BEAR};

    private AdventureLayout() {
    }

    /** Zone of a tile column (dividers belong to the zone on their west side). */
    public static int zoneOfCol(int col) {
        for (int z = 0; z < ZONES - 1; z++) {
            if (col <= DIVIDER[z]) {
                return z;
            }
        }
        return ZONES - 1;
    }
}
