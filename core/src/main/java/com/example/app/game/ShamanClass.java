package com.example.app.game;

import com.example.app.core.Rgb;

/** What a shaman may be. Each class has its family: the species that fight its way, and answer it better than the others. */
public enum ShamanClass {

    WARRIOR("Warrior", "close fighters", "Its army stands before it, and holds.",
            "You have " + percent(ClassBonus.WARRIOR_HEALTH - 1) + " more health.",
            "Your party takes " + percent(ClassBonus.WARRIOR_EACH) + " less damage.",
            "They hold the line: foes go for them, not for you.",
            "A charging one throws down what it hits.", Rgb.of(255, 140, 100)),
    HUNTER("Hunter", "shooters", "Its army shoots, and falls when caught.",
            "You walk " + percent(ClassBonus.HUNTER_WALK - 1) + " faster.",
            "Your party attacks " + percent(ClassBonus.HUNTER_EACH) + " faster.",
            "Their shots go through the first foe they hit.",
            "They keep shooting while they walk back with you.", Rgb.of(140, 225, 130));

    public final String displayName;
    /** Its family, in the plural, as the game calls it. */
    public final String family;
    public final String motto;
    /** What it gives, in words (see ClassBonus): for being it, for each creature of the family, then for the first and the second number of them. */
    public final String atOnce, each, first, second;
    public final Rgb color;

    ShamanClass(String displayName, String family, String motto, String atOnce, String each, String first, String second, Rgb color) {
        this.displayName = displayName;
        this.family = family;
        this.motto = motto;
        this.atOnce = atOnce;
        this.each = each;
        this.first = first;
        this.second = second;
        this.color = color;
    }

    private static String percent(double share) {
        long tenths = Math.round(share * 1000);
        return tenths / 10 + (tenths % 10 == 0 ? "" : "." + tenths % 10) + "%";
    }

    /** The class whose family that species is of; null: of none, it follows any shaman alike. */
    public static ShamanClass of(AnimalType t) {
        return t == null ? null : switch (Behaviors.kindOf(t)) {
            case Behaviors.MELEE, Behaviors.CHARGER -> WARRIOR;
            case Behaviors.RANGED -> HUNTER;
            default -> null;
        };
    }

    /** So many creatures of its family, in words: "1 shooter", "5 shooters". */
    public String count(int n) {
        return n + " " + (n == 1 ? family.substring(0, family.length() - 1) : family);
    }

    public boolean leads(AnimalType t) {
        return of(t) == this;
    }

    /** The class of that name in a save; null when there is none. */
    static ShamanClass named(String name) {
        for (ShamanClass c : values()) {
            if (c.name().equals(name)) {
                return c;
            }
        }
        return null;
    }
}
