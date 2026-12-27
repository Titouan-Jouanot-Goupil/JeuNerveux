package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.game.AdventureMode;
import com.example.app.game.AnimalType;
import com.example.app.game.Equipment;
import com.example.app.game.HeroRoster;
import com.example.app.game.Points;
import com.example.app.game.Progression;
import com.example.app.game.SaveData;
import com.example.app.game.Stats;
import com.example.app.game.Unit;
import com.example.app.game.World;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.near;
import static com.example.app.Checks.same;

/** Defense and penetration: what they do to a blow, who has them, and that they keep health and strength small. */
final class PointsTest {

    private static final AnimalType MOLE = AnimalType.byId("mole"), GOLEM = AnimalType.byId("rock_golem"), BEAR = AnimalType.byId("bear");
    /** Above this a health no longer reads as a number one can weigh. */
    private static final double MOST = 100_000;

    private final SaveData save = SaveData.create(3);
    private World w;

    /** A creature of that side, with these stats whatever its species. */
    private Unit one(AnimalType t, int team, Stats stats) {
        Unit u = new Unit(t, team, w.ts);
        u.is(stats);
        u.setPosition(w.player.x, w.player.y);
        w.addUnit(u);
        return u;
    }

    private void open() {
        save.bots.setProperty("bots.count", "0");
        w = HeadlessApp.adventure(save).world();
    }

    @Check("a blow takes its strength when its penetration equals the defense; 10 points more double it, 10 less halve it")
    void aBlow() {
        open();
        for (double[] c : new double[][]{{20, 8}, {30, 16}, {40, 32}, {10, 4}, {0, 2}}) {
            Unit foe = one(MOLE, Unit.TEAM_WILD, new Stats(1000, 20, 1, 0)), mine = one(MOLE, Unit.TEAM_PLAYER, new Stats(1000, 0, 8, c[0]));
            w.damage(foe, mine.force(), mine);
            near("penetration " + c[0] + " against 20", 1000 - c[1], foe.hp, 1e-6);
        }
    }

    @Check("from the first species to the dragon, wild, tamed or a hero of the last level, health and strength stay under 100 000")
    void smallNumbers() {
        for (AnimalType t : AnimalType.values()) {
            Stats hero = t.heroStats();
            double grown = HeroRoster.strength(HeroRoster.MAX_LEVEL);
            for (Stats s : new Stats[]{t.wildStats(), t.tamedStats(), new Stats(hero.health() * grown, 0, hero.strength() * grown, 0)}) {
                isTrue(t.id + ": " + s, s.health() >= 1 && s.health() < MOST && s.strength() < MOST);
            }
        }
        Equipment best = new Equipment();
        best.armorZone = best.staffZone = Progression.ZONES - 1;
        best.armorLevel = best.staffLevel = Equipment.MAX_LEVEL;
        int last = Progression.ZONES * Progression.LEVELS_PER_ZONE;
        Stats shaman = Stats.of(AdventureMode.SHAMAN_HP * Progression.shamanToughness(last) * best.shamanToughness(), best.shamanForce(), best.shamanPoints(last));
        isTrue("the shaman: " + shaman, shaman.health() < MOST && shaman.strength() < MOST);
    }

    @Check("the power of a creature is the square root of health x defense, x strength, x penetration, for every species too")
    void power() {
        near("by hand", Math.sqrt(100 * 4) * 6 * 2, new Stats(100, 20, 6, 10).power(1), 1e-9);
        for (AnimalType t : AnimalType.values()) {
            near(t.id, 1, t.wildStats().power(t.atk) / t.power(), 1e-9);
        }
    }

    @Check("a shell is defense in place of health: a golem has more defense than its rung and less health, a bear the reverse, both as tough as before")
    void shells() {
        isTrue("the golem", GOLEM.shell > 0 && GOLEM.tamedStats().defense() > GOLEM.tamedStats().penetration());
        isTrue("the bear", BEAR.shell < 0 && BEAR.tamedStats().defense() < BEAR.tamedStats().penetration());
        for (AnimalType t : AnimalType.values()) {
            Stats s = t.tamedStats();
            near(t.id, 1, s.health() * Points.factor(s.defense()) / t.tamedToughness, 1e-9);
        }
    }

    @Check("a boss has more health than any ordinary species of its zone, wild, tamed or a hero; an elite and a mini boss more than its weakest")
    void bossesHaveMuchHealth() {
        for (AnimalType t : AnimalType.values()) {
            for (AnimalType other : AnimalType.values()) {
                boolean everyOne = t.isZoneBoss() || t.isLegend();
                if (t.isRegular() || !other.isRegular() || other.zone != t.zone || !everyOne && !isWeakest(other)) {
                    continue;
                }
                String who = t.id + " and " + other.id;
                isTrue(who + " in the wild", t.wildStats().health() > other.wildStats().health());
                isTrue(who + " in an army", t.tamedStats().health() > other.tamedStats().health());
                isTrue(who + " as heroes", t.heroStats().health() > other.heroStats().health());
            }
        }
    }

    /** No ordinary species of its zone has less health. */
    private static boolean isWeakest(AnimalType t) {
        for (AnimalType o : AnimalType.values()) {
            if (o.isRegular() && o.zone == t.zone && o.tamedStats().health() < t.tamedStats().health()) {
                return false;
            }
        }
        return true;
    }

    @Check("venom goes through half of a shell, and does no more to one without")
    void venom() {
        open();
        AnimalType viper = AnimalType.byId("viper");
        isTrue("it has venom", viper.has("venom"));
        Unit biter = new Unit(viper, Unit.TEAM_PLAYER, w.ts);
        double[] dose = new double[2];
        AnimalType[] bitten = {GOLEM, BEAR};
        for (int i = 0; i < 2; i++) {
            Unit foe = one(bitten[i], Unit.TEAM_WILD, bitten[i].wildStats());
            w.behaviors.onHit(biter, foe, 100);
            dose[i] = foe.poisonDps;
        }
        near("on the golem", dose[1] * Points.factor(GOLEM.shell / 2), dose[0], 1e-9);
    }

    @Check("an armor gives defense and a staff penetration, half of what they bring; the other half is health and strength, and the whole is as before")
    void gear() {
        open();
        Unit mole = w.addStartingMinion(MOLE);
        Stats bare = Stats.of(mole);
        w.equipment.armorZone = w.equipment.staffZone = 4;
        w.equipment.armorLevel = w.equipment.staffLevel = 10;
        double armor = w.equipment.armyToughness(), staff = w.equipment.armyForce();
        isTrue("they bring something", armor > 1.1 && staff > 1.1);
        w.applyGear(w.gear);
        Stats worn = Stats.of(mole);
        near("health", Math.sqrt(armor), worn.health() / bare.health(), 1e-6);
        near("defense", Points.of(armor) / 2, worn.defense() - bare.defense(), 1e-6);
        near("strength", Math.sqrt(staff), worn.strength() / bare.strength(), 1e-6);
        near("penetration", Points.of(staff) / 2, worn.penetration() - bare.penetration(), 1e-6);
    }

    @Check("points are told whole, with a tenth under 10 where it counts")
    void told() {
        same("38", "38", Points.told(38.2));
        same("2.4", "2.4", Points.told(2.41));
        same("3", "3", Points.told(3.01));
        same("0", "0", Points.told(0));
        same("one line", "Def 38   Str 6.6   Pen 38", new Stats(60, 38, 6.6, 38).line("   "));
    }
}
