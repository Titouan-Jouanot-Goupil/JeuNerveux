package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.game.AnimalType;
import com.example.app.game.Progression;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.same;

final class SpeciesTest {

    @Check("153 species, each found by its id")
    void ids() {
        same("species", 153, AnimalType.count());
        for (AnimalType t : AnimalType.values()) {
            same("by id", t, AnimalType.byId(t.id));
        }
    }

    @Check("every species has health, damage and speed")
    void numbers() {
        for (AnimalType t : AnimalType.values()) {
            isTrue(t.id + " health", t.toughness > 0 && Double.isFinite(t.toughness));
            isTrue(t.id + " damage", t.force > 0 && Double.isFinite(t.force));
            isTrue(t.id + " speed", t.speed > 0 && t.atk > 0);
            isTrue(t.id + " tamed", t.tamedToughness > 0 && t.tamedForce > 0);
        }
    }

    @Check("each zone's regular species are stronger than those of the zone before")
    void ladder() {
        double before = 0;
        for (int z = 0; z < Progression.ZONES; z++) {
            double strongest = 0, weakest = Double.MAX_VALUE;
            for (AnimalType t : AnimalType.values()) {
                if (t.zone == z && !t.boss && !t.isElite()) {
                    double p = Progression.power(t.toughness, t.force / t.atk);
                    strongest = Math.max(strongest, p);
                    weakest = Math.min(weakest, p);
                }
            }
            isTrue("zone " + (z + 1) + " weakest " + weakest + " above zone " + z + " strongest " + before, weakest > before);
            before = strongest;
        }
    }
}
