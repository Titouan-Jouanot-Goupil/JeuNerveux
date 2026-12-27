package com.example.app.game;

import java.util.ArrayList;

/**
 * A group of wild animals sharing a home, an aggro state and a leash. Roaming packs (every pack but a boss's
 * and the elite of an elite spot) walk around on their own: their leader heads to a new spot every so often and the home follows it; once
 * angry they chase what they see and never go back home (see World.roamPack).
 */
public class WildPack {

    public final AnimalType type;
    public final ArrayList<Unit> members = new ArrayList<>();
    public double homeX, homeY;
    public boolean aggro;
    /** The pack is angry at the shaman's side (not only fighting another species): it looks for him farther. */
    public boolean angryAtPlayer;
    /**
     * Forgetting a shaman's side: closedIn once one of that side was within World.FORGET_TILES of the pack's attack reach,
     * nearTime the last time one was near enough to keep chasing, gaveUp once the pack forgot (it then ignores that side until
     * attacked or within FORGET_TILES of it).
     */
    boolean closedIn, gaveUp;
    double nearTime;
    /** World time when one of it last hurt the player's side. */
    double struckAt = Double.NEGATIVE_INFINITY;
    public boolean returning;
    public double leash;
    public int zone = -1;
    public boolean hunting;   // endless waves: chase the player anywhere, never leash
    /** Walks around and has no leash (false for a boss and its escort, which guard their gate, and for the elite of a spot). */
    public boolean roams;
    /** The elite of a spot lives in an enclosure: it never leaves it to hunt. */
    public boolean shutIn;
    /** Spot the leader walks to (when hasRoamGoal) and seconds before the next pick. */
    public double roamX, roamY, roamTimer;
    public boolean hasRoamGoal;
    /** Stuck check: where the leader was a moment ago. */
    double stuckX, stuckY, stuckTimer;
    /** Where an angry pack last saw its target, and seconds left to look for it there. */
    public double lastSeenX, lastSeenY, searchTimer;
    /** World time when the pack started walking home past its leash, and its leader's health share then (log). */
    public double returnStart, returnHp;

    /**
     * Hunger: world time of the last meal, creatures killed since it is hungry, the pack it goes after and the seconds it keeps
     * after it (or waits for another look). See {@link World#isHungry}.
     */
    double fedAt, huntTimer;
    int meals;
    WildPack prey;
    /** A pack with a spot (boss, mini boss, elite of a spot) left it to hunt: no short leash until it is back. */
    public boolean away;

    public WildPack(AnimalType type, double homeX, double homeY, double leash) {
        this.type = type;
        this.homeX = homeX;
        this.homeY = homeY;
        this.leash = leash;
        this.roams = !type.boss;
    }

    /** A shaman's side was noticed or attacked the pack: it chases them from now (world time `now`). */
    public void angerAtShaman(double now) {
        aggro = true;
        angryAtPlayer = true;
        closedIn = false;
        gaveUp = false;
        nearTime = now;
    }

    /** Its leader walks there now, for so many seconds at most. */
    void roamTo(double x, double y, double seconds) {
        roamX = x;
        roamY = y;
        roamTimer = seconds;
        hasRoamGoal = true;
        stuckX = leader().x;
        stuckY = leader().y;
        stuckTimer = 0;
    }

    public boolean isEmpty() {
        return members.isEmpty();
    }

    /** The first living member: it leads the walk. */
    public Unit leader() {
        for (Unit m : members) {
            if (!m.dead) {
                return m;
            }
        }
        return null;
    }
}
