package com.example.app.game;

/**
 * Permanent upgrades bought with Spirit Essence in the Shaman Camp. Every rank costs `growth` times the one before
 * (4.1.0: Leadership x3), so the rank reachable with {@link Progression#CAMP_MINUTES} minutes of a zone's essence is
 * known ({@link Progression#campRank}). None of them makes the army stronger:
 * only items will (shop). Strength and Pack Bond were removed in 3.2.0 and refunded ({@link SaveData}).
 */
public enum Upgrade {
    //          name           description per rank                       max  base  growth
    VITALITY   ("Vitality",    "+12% shaman health",                       25,  20,   1.50),
    LEADERSHIP ("Leadership",  "+1 army every 2 ranks; from level " + World.LEADERSHIP_LEVEL + ", +1 a rank", 20,  20,   3.00),
    COMPANIONS ("Companions",  "Start each run with +1 creature of your level", 5, 60, 2.50),
    SWIFTNESS  ("Swiftness",   "+5% move speed, faster dash",               5,  30,   2.00),
    WISDOM     ("Wisdom",      "+10% experience",                           5,  40,   2.20),
    FORTUNE    ("Fortune",     "+10% Spirit Essence",                       5,  50,   2.20),
    HERBALISM  ("Herbalism",   "+2% potion drop chance",                    5,  40,   2.00),
    TAMING     ("Taming",      "+5% chance to tame a defeated animal",     10,  30,   1.80),
    WAR_CRY    ("War Cry",     "Unlock ability 2: army +50% damage for 6 s", 1, 150,   1.00),
    SPIRIT_BOLT("Spirit Bolt", "Unlock ability 3: blast of 10% of your health", 1, 300,   1.00);

    public final String displayName;
    public final String description;
    public final int maxRank;
    public final int baseCost;
    public final double growth;

    Upgrade(String displayName, String description, int maxRank, int baseCost, double growth) {
        this.displayName = displayName;
        this.description = description;
        this.maxRank = maxRank;
        this.baseCost = baseCost;
        this.growth = growth;
    }

    /**
     * Leadership past its 3rd rank (4.20.55, the user: "Reintroduce leadership (still 30 max and +2.6 average per zone)"): the 4th costs as
     * much as the 3rd (180, 540 before), each next one this much more, so that 20 minutes of each zone's essence (x1.6 a zone) buy what the
     * army limit adds there (World.armyCap): 4, 5, 7, 10, 12, 15, 19, 20 ranks in zones 2 to 9. At x3 a rank they bought half a rank a zone.
     */
    public static final int LEADERSHIP_BEND = 3;
    public static final double LEADERSHIP_LATE_GROWTH = 1.122;

    /** Cost of buying the next rank when the current rank is `rank`. */
    public int cost(int rank) {
        if (this == LEADERSHIP && rank >= LEADERSHIP_BEND) {
            return (int) Math.round(baseCost * Math.pow(growth, LEADERSHIP_BEND - 1) * Math.pow(LEADERSHIP_LATE_GROWTH, rank - LEADERSHIP_BEND));
        }
        return (int) Math.round(baseCost * Math.pow(growth, rank));
    }

    /** Cost of the next rank at the prices before 4.20.55 (a rank cost `growth` times the one before), for old saves. */
    public int oldCost(int rank) {
        return (int) Math.round(baseCost * Math.pow(growth, rank));
    }

    /** Spirit Essence for the first `ranks` ranks. */
    public long totalCost(int ranks) {
        long sum = 0;
        for (int r = 0; r < ranks; r++) {
            sum += cost(r);
        }
        return sum;
    }
}
