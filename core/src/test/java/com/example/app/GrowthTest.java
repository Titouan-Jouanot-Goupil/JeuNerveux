package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.game.AnimalType;
import com.example.app.game.HeroRoster;
import com.example.app.game.Progression;
import com.example.app.game.World;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.near;
import static com.example.app.Checks.same;

/** How creatures, heroes and armies grow: numbers the player asked for. */
final class GrowthTest {

    @Check("a regular species is as strong wild, tamed and as a fresh hero")
    void regularSpecies() {
        for (AnimalType t : AnimalType.values()) {
            if (t.isRegular()) {
                near(t.id + " tamed health", 1, t.tamedHp / t.hp, 1e-9);
                near(t.id + " tamed damage", 1, t.tamedDmg / t.dmg, 1e-9);
                near(t.id + " hero health", 1, t.heroHp / t.hp, 1e-9);
                near(t.id + " hero damage", 1, t.heroDmg / t.dmg, 1e-9);
            }
        }
    }

    @Check("each zone climbs in bigger steps than the one before: harder and harder")
    void zoneSteps() {
        for (int z = 1; z < Progression.ZONES; z++) {
            isTrue("zone " + (z + 1), Progression.zoneStep(z) > Progression.zoneStep(z - 1));
        }
    }

    @Check("a zone's boss is stronger than each of its mini bosses, wild and tamed")
    void bossAboveMinis() {
        for (int z = 0; z < Progression.ZONES; z++) {
            AnimalType boss = null;
            for (AnimalType t : AnimalType.values()) {
                if (t.zone == z && t.boss && !AnimalType.miniBossesOf(z).contains(t) && !t.id.equals("ashborn_phoenix")) {
                    boss = t;
                }
            }
            for (AnimalType mini : AnimalType.miniBossesOf(z)) {
                isTrue(boss.id + " over " + mini.id,
                        Progression.power(boss.hp, boss.dmg / boss.atk) > Progression.power(mini.hp, mini.dmg / mini.atk));
                isTrue(boss.id + " tamed over " + mini.id,
                        Progression.power(boss.tamedHp, boss.tamedDmg / boss.atk) > Progression.power(mini.tamedHp,
                                mini.tamedDmg / mini.atk));
            }
        }
    }

    @Check("a hero gains the same strength at every level, to x9 at level 20, the last")
    void heroes() {
        near("fresh", 1, HeroRoster.strength(0), 1e-9);
        near("level 20", 9, HeroRoster.strength(20), 1e-9);
        for (int l = 1; l <= 20; l++) {
            near("gain of level " + l, 0.4, HeroRoster.strength(l) - HeroRoster.strength(l - 1), 1e-9);
        }
        near("no level 21", 9, HeroRoster.strength(21), 1e-9);
    }

    @Check("a kill never gives a hero two levels; the last takes 800 kills, 60 of a boss or mini boss, 23 of an elite")
    void heroKills() {
        for (AnimalType t : AnimalType.values()) {
            same(t.id + " just unlocked", 0, HeroRoster.levelOf(t, HeroRoster.killsToUnlock(t)));
            int last = t.isRegular() ? 800 : t.isMiniBoss() || t.isZoneBoss() ? 60 : 23;
            for (int kills = 1; kills <= last; kills++) {
                int more = HeroRoster.levelOf(t, kills) - HeroRoster.levelOf(t, kills - 1);
                isTrue(t.id + " kill " + kills + " gives " + more + " levels", more == 0 || more == 1);
            }
            same(t.id + " before the last kill", 19, HeroRoster.levelOf(t, last - 1));
            same(t.id + " at the last kill", 20, HeroRoster.levelOf(t, last));
            same(t.id + " long after", 20, HeroRoster.levelOf(t, 1_000_000));
            for (int l = 0; l <= 20; l++) {
                same(t.id + " kills for level " + l, l, HeroRoster.levelOf(t, HeroRoster.killsForLevel(t, l)));
            }
        }
    }

    @Check("the army's limit: 12 at most in zones 1-2, 30 from zone 10, one more every 2 Leadership ranks at first")
    void army() {
        same("level 1", 4, World.armyCap(1, 0));
        same("level 1, 2 ranks", 5, World.armyCap(1, 2));
        same("level 8, 20 ranks", 12, World.armyCap(8, 20));
        same("level 9, 3 ranks", 12, World.armyCap(9, 3));
        same("level 13, 5 ranks", 15, World.armyCap(13, 5));
        same("level 37, 3 ranks", 13, World.armyCap(37, 3));
        same("level 37, 20 ranks", 30, World.armyCap(37, 20));
        same("level 200", 30, World.armyCap(200, 20));
        int[] limits = {12, 15, 17, 20, 22, 25, 27, 30};
        for (int z = 2; z < Progression.ZONES; z++) {
            same("limit entering zone " + (z + 1), limits[z - 2], World.armyLimit(Progression.entryLevel(z)));
        }
        same("limit at level 200", 30, World.armyLimit(200));
    }

    @Check("Companions are of the shaman's level in zone 1, the zone before's strongest at a waystone")
    void companions() {
        same("a new shaman", AnimalType.MOUSE, Progression.startCompanion(0, 1));
        for (int z = 1; z < Progression.ZONES; z++) {
            same("zone " + (z + 1), AnimalType.strongestOf(z - 1), Progression.startCompanion(z, Progression.entryLevel(z)));
        }
    }
}
