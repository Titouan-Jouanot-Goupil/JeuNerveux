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

    @Check("a hero grows at every level, to x9 strength at level 100, the last, after 10 000 kills")
    void heroes() {
        near("fresh", 1, HeroRoster.strength(0), 1e-9);
        near("level 100", 9, HeroRoster.strength(100), 1e-9);
        AnimalType t = AnimalType.MOUSE;
        int before = 0;
        for (int l = 1; l <= HeroRoster.MAX_LEVEL; l++) {
            isTrue("level " + l + " is stronger", HeroRoster.strength(l) > HeroRoster.strength(l - 1));
            int kills = HeroRoster.killsForLevel(t, l);
            isTrue("level " + l + " takes more kills", kills > before);
            same("level after " + kills + " kills", l, HeroRoster.levelOf(t, kills));
            before = kills;
        }
        same("kills for level 100", 10_000, before);
        same("no level 101", 100, HeroRoster.levelOf(t, 1_000_000));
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
