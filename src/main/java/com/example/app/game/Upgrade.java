package com.example.app.game;

/** Permanent upgrades bought with Spirit Essence in the Shaman Camp. */
public enum Upgrade {
    //          name           description per rank                       max  base  growth
    VITALITY   ("Vitality",    "+12% shaman health",                       25,  25,   1.21),
    STRENGTH   ("Strength",    "+10% shaman damage",                       25,  25,   1.21),
    LEADERSHIP ("Leadership",  "+1 army size",                             20,  40,   1.26),
    PACK_BOND  ("Pack Bond",   "+8% army health and damage",               25,  30,   1.21),
    COMPANIONS ("Companions",  "Start each run with +1 tamed rabbit",       5,  60,   1.70),
    SWIFTNESS  ("Swiftness",   "+5% move speed, faster dash",               5,  30,   1.60),
    WISDOM     ("Wisdom",      "+10% experience",                           5,  40,   1.70),
    FORTUNE    ("Fortune",     "+10% Spirit Essence",                       5,  50,   1.70),
    HERBALISM  ("Herbalism",   "+2% potion drop chance",                    5,  40,   1.60),
    TAMING     ("Taming",      "+5% chance to tame a defeated animal",     10,  30,   1.50),
    WAR_CRY    ("War Cry",     "Unlock ability 2: army +50% damage for 6 s", 1, 150,   1.00),
    SPIRIT_BOLT("Spirit Bolt", "Unlock ability 3: spirit blast around you",  1, 300,   1.00);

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
