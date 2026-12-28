package com.example.app.game;

import java.util.ArrayList;
import java.util.function.ToDoubleFunction;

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

    /** However full it is, that one gets in: an elite, and the first mini boss or boss of its species. */
    public boolean alwaysTakes(AnimalType t) {
        return t.isElite() || t.alwaysTamed && minions.stream().noneMatch(u -> u.type == t);
    }

    public Unit weakest() {
        return least(Army::power);
    }

    /** The creature worth the least, counted this way. */
    public Unit least(ToDoubleFunction<Unit> worth) {
        Unit least = null;
        double best = Double.POSITIVE_INFINITY;
        for (Unit u : minions) {
            double p = worth.applyAsDouble(u);
            if (p < best) {
                best = p;
                least = u;
            }
        }
        return least;
    }

    public static double power(Unit u) {
        return Progression.power(u.maxToughness(), u.force() / u.atkInterval);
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
