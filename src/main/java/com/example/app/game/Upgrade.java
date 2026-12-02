package com.example.app.game;

/** Permanent upgrades bought with Spirit Essence in the Shaman Camp. */
public enum Upgrade {
    //          name           description per rank                       max  base  growth
    VITALITY   ("Vitality",    "+10% shaman health",                       10,  15,   1.45),
    STRENGTH   ("Strength",    "+8% shaman damage",                        10,  15,   1.45),
    LEADERSHIP ("Leadership",  "+1 army size",                             10,  25,   1.50),
    PACK_BOND  ("Pack Bond",   "+6% army health and damage",               10,  20,   1.45),
    COMPANIONS ("Companions",  "Start each run with +1 tamed rabbit",       5,  30,   1.60),
    SWIFTNESS  ("Swiftness",   "+5% move speed, faster dash",               5,  20,   1.55),
    WISDOM     ("Wisdom",      "+10% experience",                           5,  25,   1.60),
    FORTUNE    ("Fortune",     "+10% Spirit Essence",                       5,  30,   1.60),
    HERBALISM  ("Herbalism",   "+2% potion drop chance",                    5,  30,   1.50),
    WAR_CRY    ("War Cry",     "Unlock ability 2: army +50% damage for 6 s", 1,  80,   1.00),
    SPIRIT_BOLT("Spirit Bolt", "Unlock ability 3: spirit blast around you",  1, 160,   1.00);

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

    /** Cost of buying the next rank when the current rank is `rank`. */
    public int cost(int rank) {
        return (int) Math.round(baseCost * Math.pow(growth, rank));
    }
}
