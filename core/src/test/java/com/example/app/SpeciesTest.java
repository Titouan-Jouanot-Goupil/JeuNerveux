package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.game.AnimalType;
import com.example.app.game.Brawl;
import com.example.app.game.Progression;

import java.util.ArrayList;
import java.util.List;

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
            isTrue(t.id + " health", t.hp > 0 && Double.isFinite(t.hp));
            isTrue(t.id + " damage", t.dmg > 0 && Double.isFinite(t.dmg));
            isTrue(t.id + " speed", t.speed > 0 && t.atk > 0);
            isTrue(t.id + " tamed", t.tamedHp > 0 && t.tamedDmg > 0);
        }
    }

    @Check("each zone's regular species are stronger than those of the zone before")
    void ladder() {
        double before = 0;
        for (int z = 0; z < Progression.ZONES; z++) {
            double strongest = 0, weakest = Double.MAX_VALUE;
            for (AnimalType t : AnimalType.values()) {
                if (t.zone == z && !t.boss && !t.isElite()) {
                    double p = Progression.power(t.hp, t.dmg / t.atk);
                    strongest = Math.max(strongest, p);
                    weakest = Math.min(weakest, p);
                }
            }
            isTrue("zone " + (z + 1) + " weakest " + weakest + " above zone " + z + " strongest " + before, weakest > before);
            before = strongest;
        }
    }

    /** How strong the boss of the zone can be (times itself) for twelve of that species to beat it half of the time. */
    private static double beats(AnimalType species, AnimalType boss) {
        double low = Math.log(0.01), high = Math.log(100);
        for (int i = 0; i < 10; i++) {
            double middle = (low + high) / 2;
            Brawl brawl = new Brawl(i);
            brawl.luckOff = true;
            int won = 0;
            for (int k = 0; k < 9; k++) {
                List<Brawl.Brawler> army = new ArrayList<>(List.of(Brawl.shaman(1e30, 0, false, false)));
                for (int n = 0; n < 12; n++) {
                    army.add(brawl.animal(species, false, 1, false, 1));
                }
                List<Brawl.Brawler> foe = new ArrayList<>(List.of(brawl.animal(boss, true, Math.exp(middle), false, 1)));
                won += brawl.fight(army, foe)[1] > 1.5 / 13 ? 1 : 0;
            }
            low = won >= 5 ? middle : low;
            high = won >= 5 ? high : middle;
        }
        return Math.exp((low + high) / 2);
    }

    @Check("against its boss, a zone's strongest species makes a better army than its mini bosses or the boss itself, whose heroes are far stronger")
    void bestArmy() {
        for (int z = 0; z < Progression.ZONES; z++) {
            AnimalType boss = AnimalType.bossOfZone(z), best = AnimalType.strongestOf(z);
            double strongest = beats(best, boss);
            List<AnimalType> big = new ArrayList<>(AnimalType.miniBossesOf(z));
            big.add(boss);
            for (AnimalType t : big) {
                double army = beats(t, boss) / strongest;
                isTrue(t.id + " " + army + " of " + best.id, army < 1);
                isTrue(t.id + "'s hero", Progression.power(t.heroHp, t.heroDmg / t.atk) > 3 * Progression.power(best.heroHp, best.heroDmg / best.atk));
            }
        }
    }
}
