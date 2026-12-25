package com.example.app.game;

import com.example.app.core.Rgb;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * What a boss teaches a shaman: something to call out by hand, that lasts a few seconds, then recharges. Each class has its own. The words
 * are in {@link Story}, the numbers in {@link Balance}.
 */
public enum Power {

    PIERCING(ShamanClass.HUNTER, Rgb.of(255, 235, 140), 8, 30),
    HOMING(ShamanClass.HUNTER, Rgb.of(150, 220, 255), 10, 30),
    TAUNT(ShamanClass.WARRIOR, Rgb.of(255, 120, 90), 8, 30),
    THORNS(ShamanClass.WARRIOR, Rgb.of(170, 230, 110), 8, 30);

    /** The bosses that teach one: those of the first zones, one lesson each. */
    static final int TEACHERS = 2;

    public final ShamanClass of;
    public final Rgb color;
    private final String id = name().toLowerCase(Locale.ROOT);
    private final double usualSeconds, usualRecharge;
    private double seconds, recharge;

    /** Less damage for a party that taunts, and how far it is heard (tiles). */
    static double tauntShield, tauntTiles;
    /** How far a shooter shoots, times its own reach, while its shots home. */
    static double homingReach;
    /** What a creature bites back with, times its own attack. */
    static double thornsShare;

    static {
        balance();
    }

    Power(ShamanClass of, Rgb color, double usualSeconds, double usualRecharge) {
        this.of = of;
        this.color = color;
        this.usualSeconds = usualSeconds;
        this.usualRecharge = usualRecharge;
    }

    /** The numbers of balance.properties: at the start, and again at a live save (debug mode). */
    static void balance() {
        for (Power p : values()) {
            p.seconds = Balance.number("power." + p.id + "_seconds", p.usualSeconds, 0, 600);
            p.recharge = Balance.number("power." + p.id + "_recharge", p.usualRecharge, 0, 600);
        }
        tauntShield = Balance.number("power.taunt_shield", 0.3, 0, 1);
        tauntTiles = Balance.number("power.taunt_tiles", 8, 0, 50);
        homingReach = Balance.number("power.homing_reach", 1.5, 1, 5);
        thornsShare = Balance.number("power.thorns_share", 1, 0, 100);
    }

    public String displayName() {
        return Story.text("power." + id + ".name");
    }

    /** What it does while it lasts, in a sentence. */
    public String does() {
        return Story.text("power." + id + ".does");
    }

    /** How long it lasts. */
    public double seconds() {
        return seconds;
    }

    /** From the moment it is used to the next time. */
    public double recharge() {
        return recharge;
    }

    /** Those of a class, in the order they are offered. */
    public static List<Power> of(ShamanClass c) {
        return Arrays.stream(values()).filter(p -> p.of == c).toList();
    }

    /** The boss of that zone has a lesson to give. */
    public static boolean taughtIn(int zone) {
        return zone >= 0 && zone < TEACHERS;
    }

    static Power named(String name) {
        return Arrays.stream(values()).filter(p -> p.name().equals(name)).findFirst().orElse(null);
    }
}
