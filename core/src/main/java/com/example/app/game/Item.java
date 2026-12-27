package com.example.app.game;

/**
 * Items sold by the merchant flocks for gold (Adventure). Consumables are kept in the save and used with the item keys (4, 5,
 * 6); gear ranks are permanent. Gear is a pure bonus: no creature or boss is made stronger for it. Prices are set in minutes of
 * play ({@link #INCOME_PACKS_PER_MINUTE} packs a minute, see {@link #goldPerMinute}). War Paint, Bark Hide and Shaman's Mantle
 * (the Saffron Cranes' army gear) left the shop for the armor and staff ({@link Equipment}, the user chose "Replace them"); a
 * save that had ranks gets the gold back ({@link #oldGearRefund}).
 */
public enum Item {
    //               name description flock kind max slot
    HEALING_DRAUGHT ("Healing Draught", "Shaman +60% health, army and heroes +30%",                0, Kind.CONSUMABLE, 99, 0),
    TAMING_BELL     ("Taming Bell",     "The next 3 creatures defeated join the army for sure",    0, Kind.CONSUMABLE, 99, 1),
    CALMING_INCENSE ("Calming Incense", "Wild packs ignore the party for 30 s (not bosses)",       0, Kind.CONSUMABLE, 99, 2),
    ROOST_CHART     ("Roost Chart",     "Shows this season's four roosts on the world map",       0, Kind.INSTANT,    1, -1),
    SPIRIT_LANTERN  ("Spirit Lantern",  "The night light around the shaman twice as wide",         2, Kind.GEAR,       1, -1),
    SWIFT_SANDALS   ("Swift Sandals",   "Shaman, army and heroes +6% speed per rank",              2, Kind.GEAR,       3, -1),
    WIND_FEATHERS   ("Wind Feathers",   "The party flies over water; the sea wind carries it",      2, Kind.GEAR,       1, -1);

    public enum Kind { CONSUMABLE, INSTANT, GEAR }

    /** Packs defeated a minute when farming a zone (pricing assumption; the autopilot defeats 4 to 5.5 in zone 1). */
    public static final double INCOME_PACKS_PER_MINUTE = 4;
    /** Gold of a whole pack in zone 1, x ZONE_GOLD per zone (like Spirit Essence). */
    public static final double PACK_GOLD = 5, ZONE_GOLD = 1.6;
    /** Consumables cost this many minutes of income in zone 1, gear rank r this many in zone 2r (+ the flock's offset). */
    public static final double CONSUMABLE_MINUTES = 2, CHART_MINUTES = 3, GEAR_MINUTES = 12;
    /** Wind Feathers cost this many minutes of zone 6 income (the Storm Albatrosses fly over zones 5 to 8). */
    public static final double FEATHER_MINUTES = 40;
    public static final int FEATHER_ZONE = 5;
    /** Consumable key slots (4, 5, 6). */
    public static final int SLOTS = 3;
    private static final Item[] BY_SLOT = new Item[SLOTS];

    static {
        for (Item i : values()) {
            if (i.slot >= 0) {
                BY_SLOT[i.slot] = i;
            }
        }
    }

    public final String displayName, description;
    /** Flock selling it: 0 Hearth Finches, 1 Saffron Cranes, 2 Storm Albatrosses. */
    public final int flock;
    public final Kind kind;
    /** Most a consumable can be carried, or the gear's last rank. */
    public final int max;
    /** Consumable key slot (0-2), -1 for other items. */
    public final int slot;

    Item(String displayName, String description, int flock, Kind kind, int max, int slot) {
        this.displayName = displayName;
        this.description = description;
        this.flock = flock;
        this.kind = kind;
        this.max = max;
        this.slot = slot;
    }

    public static Item ofSlot(int slot) {
        return slot >= 0 && slot < SLOTS ? BY_SLOT[slot] : null;
    }

    /** Null: no item has that name. */
    static Item named(String name) {
        for (Item it : values()) {
            if (it.name().equalsIgnoreCase(name)) {
                return it;
            }
        }
        return null;
    }

    /** Gold a minute farming zone z (0-based) of the first cycle. */
    public static double goldPerMinute(int z) {
        return INCOME_PACKS_PER_MINUTE * PACK_GOLD * Math.pow(ZONE_GOLD, z);
    }

    /**
     * Price of the next one (rank = gear rank owned, ignored for consumables): consumables 2 minutes of zone 1
     * income, gear rank r 12 minutes of zone 2r income; the Storm Albatrosses' gear, found late, is priced 2 ranks up.
     */
    public int price(int rank) {
        double minutes = switch (kind) {
            case CONSUMABLE -> CONSUMABLE_MINUTES * goldPerMinute(0);
            case INSTANT -> CHART_MINUTES * goldPerMinute(0);
            case GEAR -> {
                if (this == WIND_FEATHERS) {
                    yield FEATHER_MINUTES * goldPerMinute(FEATHER_ZONE);
                }
                int r = rank + 1 + (flock == 2 ? 2 : 0);
                yield GEAR_MINUTES * goldPerMinute(Math.min(9, 2 * r - 1));
            }
        };
        return roundPrice(minutes);
    }

    public boolean isGear() {
        return kind == Kind.GEAR;
    }

    /** Prices rounded to 5 gold under 100, to 10 above (at least 5). */
    public static int roundPrice(double gold) {
        double rounded = gold < 100 ? Math.round(gold / 5) * 5 : Math.round(gold / 10) * 10;
        return (int) Math.max(5, rounded);
    }

    /**
     * The army gear old saves may hold (no longer sold), with its last rank, and the gold its ranks cost (the Saffron Cranes'
     * price list).
     */
    public static final String[] OLD_GEAR = {"WAR_PAINT", "BARK_HIDE", "SHAMANS_MANTLE"};
    public static final int[] OLD_GEAR_MAX = {5, 5, 3};

    /** Gold paid for the first `ranks` ranks of one of OLD_GEAR: rank r cost 12 minutes of zone 2r's income. */
    public static int oldGearRefund(int ranks) {
        int gold = 0;
        for (int r = 0; r < ranks; r++) {
            gold += roundPrice(GEAR_MINUTES * goldPerMinute(Math.min(9, 2 * (r + 1) - 1)));
        }
        return gold;
    }
}
