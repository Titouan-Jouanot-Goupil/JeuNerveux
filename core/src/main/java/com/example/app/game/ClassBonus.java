package com.example.app.game;

import java.util.ArrayList;
import java.util.List;

/**
 * What a shaman's class gives its party: something for being of the class, something for each creature of its family that follows it,
 * another way of fighting from 4 of them (and from 8 for a Warrior), and the power it calls out. Any shaman may have one; without a class
 * everything here is neutral.
 */
public final class ClassBonus {

    /** No more creatures of the family count: an army grows to 30. */
    public static final int MOST = 12;
    /** Creatures of the family for the first and the second change of its way of fighting. */
    public static final int FIRST_WAY = 4, SECOND_WAY = 8;
    /**
     * Each creature of the family, for the whole party: this much less damage taken with a Warrior, this much faster attacks with a Hunter. Less
     * for the Warrior, who leads the strongest species as they are.
     */
    public static final double WARRIOR_EACH = 0.015, HUNTER_EACH = 0.02;
    public static final double WARRIOR_HEALTH = 1.2, HUNTER_WALK = 1.1;
    /** Added to the chance to tame a creature of the family. */
    public static final double TAMING = 0.10;
    /**
     * A full army lets a creature of the family go only for one this many times stronger that is not: the strongest species of the first
     * zone is 4.2 times its only shooter, and would push out all of them before they are trained.
     */
    static final double KEPT = 5;
    /** The line: creatures within this many tiles of their shaman stand between it and the foes. */
    static final double LINE_TILES = 6;

    /** The bonus of a shaman without a class. */
    static final ClassBonus NONE = new ClassBonus(new Army(), new Build());

    private final Army army;
    private final Build build;
    /** Its shaman's power, called out by hand. */
    public final PowerUse power;

    public ClassBonus(Army army, Build build) {
        this.army = army;
        this.build = build;
        power = new PowerUse(build);
    }

    public Build build() {
        return build;
    }

    /** Creatures and heroes of its family beside it, all of them. */
    public int family() {
        ShamanClass of = build.shamanClass();
        if (of == null) {
            return 0;
        }
        int n = 0;
        for (List<Unit> side : List.of(army.minions, army.heroes)) {
            for (Unit u : side) {
                n += !u.dead && of.leads(u.type) ? 1 : 0;
            }
        }
        return n;
    }

    /** What they add together, `each` one that share. */
    private double together(ShamanClass c, double each) {
        return build.shamanClass() == c ? each * Math.min(MOST, family()) : 0;
    }

    private boolean fights(ShamanClass c, int from) {
        return build.shamanClass() == c && family() >= from;
    }

    /** The damage its party takes, times this. */
    public double damageTaken() {
        return (1 - together(ShamanClass.WARRIOR, WARRIOR_EACH)) * (power.isOn(Power.TAUNT) ? 1 - Power.tauntShield : 1);
    }

    /** The attacks of its party in a given time, times this. */
    public double attackSpeed() {
        return 1 + together(ShamanClass.HUNTER, HUNTER_EACH);
    }

    public double shamanHealth() {
        return build.shamanClass() == ShamanClass.WARRIOR ? WARRIOR_HEALTH : 1;
    }

    public double shamanWalk() {
        return build.shamanClass() == ShamanClass.HUNTER ? HUNTER_WALK : 1;
    }

    /** Added to its chance to tame a creature of that species. */
    public double taming(AnimalType t) {
        return build.shamanClass() != null && build.shamanClass().leads(t) ? TAMING : 0;
    }

    /** What a creature is worth to it when its army is full: its power, more for one of the family. */
    public double worth(AnimalType t, double power) {
        return build.shamanClass() != null && build.shamanClass().leads(t) ? power * KEPT : power;
    }

    public double worth(Unit u) {
        return worth(u.type, Army.power(u));
    }

    /** Foes turn on its army, not on it. */
    public boolean holdsTheLine() {
        return fights(ShamanClass.WARRIOR, FIRST_WAY);
    }

    /** A dash throws down what it hits. */
    public boolean knocksDown() {
        return fights(ShamanClass.WARRIOR, SECOND_WAY);
    }

    /** Its shooters go back with it without a pause in their shots. */
    public boolean shootsBackwards() {
        return fights(ShamanClass.HUNTER, FIRST_WAY);
    }

    /** From how far its shooters shoot, times this. */
    public double shotReach() {
        return power.isOn(Power.HOMING) ? Power.homingReach : 1;
    }

    /** Its creatures and heroes close enough to it to hold the line. */
    List<Unit> line(Unit shaman, int tileSize) {
        List<Unit> line = new ArrayList<>();
        for (List<Unit> side : List.of(army.heroes, army.minions)) {
            for (Unit u : side) {
                if (!u.dead && u.distanceTo(shaman) <= LINE_TILES * tileSize) {
                    line.add(u);
                }
            }
        }
        return line;
    }
}
