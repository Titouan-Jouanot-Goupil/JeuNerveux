package com.example.app.game;

import java.awt.Color;

/**
 * Every creature of the game and its base stats (level 1, not elite).
 * This enum is the single balance table of the game.
 *
 * size      : sprite size in tiles
 * hp, dmg   : health and damage per hit
 * atk       : seconds between two attacks
 * speed     : pixels per second
 * reach     : attack reach in tiles (added to both radii)
 * xp        : experience given to the player when killed
 * essence   : Spirit Essence given when killed
 * aggressive: attacks on sight, otherwise only fights back
 * zone      : zone where the animal lives (0 meadow, 1 forest, 2 mountains, 3 den)
 */
public enum AnimalType {
    //            name          sprite    size  hp     dmg  atk  speed reach xp    ess  aggr   zone boss   tint
    MOUSE       ("Mouse",       "mouse",  0.65, 16,    2,   0.8, 105,  0.4,  2,    1,   false, 0,   false, null),
    RAT         ("Rat",         "rat",    0.8,  28,    3,   0.8, 115,  0.4,  3,    1,   false, 0,   false, null),
    RABBIT      ("Rabbit",      "rabbit", 0.9,  44,    4,   0.9, 135,  0.4,  5,    2,   false, 0,   false, null),
    CAT         ("Cat",         "cat",    1.0,  95,    10,  0.8, 145,  0.5,  11,   3,   true,  1,   false, null),
    FOX         ("Fox",         "fox",    1.0,  125,   13,  0.9, 155,  0.5,  15,   4,   true,  1,   false, null),
    BOAR        ("Boar",        "boar",   1.15, 230,   17,  1.3, 115,  0.5,  21,   6,   true,  1,   false, null),
    DOG         ("Dog",         "dog",    1.0,  280,   22,  0.9, 165,  0.5,  30,   8,   true,  2,   false, null),
    DEER        ("Deer",        "deer",   1.3,  330,   20,  1.0, 190,  0.6,  34,   9,   false, 2,   false, null),
    SNAKE       ("Snake",       "snake",  0.9,  200,   34,  1.2, 105,  0.7,  32,   9,   true,  2,   false, null),
    WOLF        ("Wolf",        "wolf",   1.1,  360,   29,  0.9, 175,  0.5,  40,   11,  true,  2,   false, null),
    BEAR        ("Bear",        "bear",   1.8,  1100,  70,  1.4, 120,  0.8,  110,  30,  true,  3,   false, null),

    // BOSSES (one per zone, not capturable; their kills count for the hero of their base type)
    RAT_KING    ("Rat King",    "rat",    1.9,  1300,  14,  0.9, 115,  0.7,  90,   40,  true,  0,   true,  new Color(150, 60, 200)),
    ALPHA_FOX   ("Alpha Fox",   "fox",    2.1,  6000,  75,  0.9, 160,  0.8,  280,  100, true,  1,   true,  new Color(230, 60, 30)),
    WOLF_ALPHA  ("Wolf Alpha",  "wolf",   2.3,  19000, 220,  0.9, 170,  0.9,  650,  220, true,  2,   true,  new Color(40, 40, 80)),
    GREAT_BEAR  ("Great Bear",  "bear",   3.2,  65000, 480, 1.4, 130,  1.1,  2000, 600, true,  3,   true,  new Color(120, 20, 20));

    public final String displayName;
    public final String sprite;
    public final double size;
    public final double hp;
    public final double dmg;
    public final double atk;
    public final double speed;
    public final double reach;
    public final int xp;
    public final int essence;
    public final boolean aggressive;
    public final int zone;
    public final boolean boss;
    public final Color tint;

    AnimalType(String displayName, String sprite, double size, double hp, double dmg, double atk, double speed,
               double reach, int xp, int essence, boolean aggressive, int zone, boolean boss, Color tint) {
        this.displayName = displayName;
        this.sprite = sprite;
        this.size = size;
        this.hp = hp;
        this.dmg = dmg;
        this.atk = atk;
        this.speed = speed;
        this.reach = reach;
        this.xp = xp;
        this.essence = essence;
        this.aggressive = aggressive;
        this.zone = zone;
        this.boss = boss;
        this.tint = tint;
    }

    /** The capturable type a boss belongs to (used for hero kill counters). */
    public AnimalType baseType() {
        return switch (this) {
            case RAT_KING -> RAT;
            case ALPHA_FOX -> FOX;
            case WOLF_ALPHA -> WOLF;
            case GREAT_BEAR -> BEAR;
            default -> this;
        };
    }

    /** Rough strength used to compare minions (dps * hp). */
    public double power() {
        return (dmg / atk) * hp;
    }

    public static final AnimalType[] CAPTURABLE = {MOUSE, RAT, RABBIT, CAT, FOX, BOAR, DOG, DEER, SNAKE, WOLF, BEAR};
}
