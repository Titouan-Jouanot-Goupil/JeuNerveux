package com.example.app.game;

import java.util.ArrayList;

/** The shaman's followers: captured minions (limited by the cap) and heroes (outside the cap). */
public class Army {

    public final ArrayList<Unit> minions = new ArrayList<>();
    public final ArrayList<Unit> heroes = new ArrayList<>();
    public int cap = 10;

    public int size() {
        return minions.size();
    }

    public boolean isFull() {
        return minions.size() >= cap;
    }

    public Unit weakest() {
        Unit weakest = null;
        double best = Double.POSITIVE_INFINITY;
        for (Unit u : minions) {
            double p = power(u);
            if (p < best) {
                best = p;
                weakest = u;
            }
        }
        return weakest;
    }

    public static double power(Unit u) {
        return Progression.power(u.maxHp, u.dmg / u.atkInterval);
    }

    public void remove(Unit u) {
        minions.remove(u);
        heroes.remove(u);
    }

    /** Followers in formation order: heroes first (closest ring), then minions. */
    public void assignSlots() {
        int slot = 0;
        for (Unit u : heroes) {
            u.slot = slot++;
        }
        for (Unit u : minions) {
            u.slot = slot++;
        }
    }

    /** Offset from the shaman of formation slot i (concentric rings). */
    public static void slotOffset(int slot, int tileSize, double[] out) {
        int ring = 1;
        int index = slot;
        int perRing = 6;
        while (index >= perRing) {
            index -= perRing;
            ring++;
            perRing = 6 * ring;
        }
        double angle = (index / (double) perRing) * Math.PI * 2 + ring * 0.6;
        double radius = tileSize * (0.55 + ring * 0.75);
        out[0] = Math.cos(angle) * radius;
        out[1] = Math.sin(angle) * radius * 0.75;
    }
}
