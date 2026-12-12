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
    public boolean returning;
    public double leash;
    public int zone = -1;
    public boolean hunting;   // endless waves: chase the player anywhere, never leash
    /** Walks around and has no leash (false for a boss and its escort, which guard their gate, and for the elite of a spot). */
    public boolean roams;
    /** Spot the leader walks to (when hasRoamGoal) and seconds before the next pick. */
    public double roamX, roamY, roamTimer;
    public boolean hasRoamGoal;
    /** Stuck check: where the leader was a moment ago. */
    double stuckX, stuckY, stuckTimer;
    /** Where an angry pack last saw its target, and seconds left to look for it there. */
    public double lastSeenX, lastSeenY, searchTimer;
    /** World time when the pack started walking home past its leash, and its leader's health share then (log). */
    public double returnStart, returnHp;

    public WildPack(AnimalType type, double homeX, double homeY, double leash) {
        this.type = type;
        this.homeX = homeX;
        this.homeY = homeY;
        this.leash = leash;
        this.roams = !type.boss;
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
