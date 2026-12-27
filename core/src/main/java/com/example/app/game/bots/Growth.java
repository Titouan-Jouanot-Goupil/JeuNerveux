package com.example.app.game.bots;

import com.example.app.game.AnimalType;
import com.example.app.game.Army;
import com.example.app.game.Equipment;
import com.example.app.game.HeroRoster;
import com.example.app.game.Unit;
import com.example.app.game.Upgrade;
import com.example.app.game.World;

import java.util.stream.DoubleStream;

/**
 * How much stronger each kill makes a rival, and how fast: it hunts, or goes for the elite or mini boss it can beat that is worth
 * more a minute. In zone 1 a mini boss called back on the spot fills an army in minutes; in zone 6 the same fights cost more
 * creatures than they bring, and the elites, beaten without a loss, bring more.
 */
final class Growth {

    /** What a level is worth: this share of its power for a whole level's experience. */
    static final double LEVEL_WORTH = Double.parseDouble(System.getProperty("jn.levelWorth", "0.3"));
    /** What a camp rank, or a level of its armor or staff, is worth: this share of its power. */
    static final double RANK_WORTH = 0.05;
    /**
     * What a rival that stands in the world hunts a minute, in packs of the species it looks for. Measured: 3 to 5 fights a minute, a third
     * of them with that species, the others with weaker ones on its way.
     */
    private static final double LIVE_PACKS_PER_MINUTE = 2.5;

    /**
     * Real fights go better than the simulator's odds: rivals won 78% of the 307 mini boss fights it put at 40 to 50%, and 81% of the 536 at
     * 50 to 60% (allies near, potions, a second go at a hurt mini boss).
     */
    static final double BETTER_THAN_SIMULATED = 0.3;

    private final BotShaman b;

    /** Its creature that makes room for a better one: its power, and what it is worth to a shaman of its class (0 with none). */
    record Weakest(double power, double worth) {
    }

    Growth(BotShaman b) {
        this.b = b;
    }

    /**
     * What killing one creature of species t brings its army and its level, in power: its capture chance times what it adds (into
     * a free slot, or over the weakest creature), plus its experience and what its shooters learn from it.
     */
    double ofCreature(AnimalType t, boolean room, Weakest weakest) {
        if (t == null) {
            return 0;
        }
        double xp = b.xpOf(t) / World.xpToNext(b.level) * LEVEL_WORTH * b.power();
        double joins = room ? b.tamed(t) : b.worth(t) > weakest.worth ? Math.max(0, b.tamed(t) - weakest.power) : 0;
        return b.captureChance(t) * joins + xp + b.learnt(t);
    }

    /** The same for an average pack of it. */
    double ofPack(AnimalType t) {
        return ofCreature(t, b.armySize() < b.armyCap(), weakest()) * Math.max(1, t.averagePack());
    }

    /** What the essence and gold of a kill are worth, in power: their share of the next camp rank and of the next level of its gear. */
    private double spoils(AnimalType t) {
        Upgrade next = b.nextPurchase();
        double ranks = next == null ? 0 : t.essence / next.cost(b.rank(next));
        int level = Integer.MAX_VALUE;
        for (Equipment.Kind k : Equipment.Kind.values()) {
            int price = b.equipment.nextLevelPrice(k);
            level = price > 0 ? Math.min(level, price) : level;
        }
        return (ranks + t.gold / level) * RANK_WORTH * b.power();
    }

    /** The power of each of its creatures. */
    private DoubleStream creatures() {
        return b.unit != null ? b.army.minions.stream().mapToDouble(Army::power) : b.stored.stream().mapToDouble(b::tamed);
    }

    Weakest weakest() {
        if (b.unit != null) {
            Unit weakest = b.army.least(b.bonus()::worth);
            return weakest == null ? new Weakest(0, 0) : new Weakest(Army.power(weakest), b.bonus().worth(weakest));
        }
        double power = creatures().min().orElse(0);
        return new Weakest(power, power);
    }

    /** One kill's share of what the hero of species t gains at its next step: its unlocking, then each of its levels. */
    private double heroStep(AnimalType t) {
        int level = HeroRoster.levelOf(t, b.heroKills[t.ordinal()]);
        if (level >= HeroRoster.MAX_LEVEL) {
            return 0;
        }
        boolean unlocked = b.heroUnlocked(t);
        int from = unlocked ? HeroRoster.killsForLevel(t, level) : 0;
        int to = unlocked ? HeroRoster.killsForLevel(t, level + 1) : HeroRoster.killsToUnlock(t);
        double then = BotShaman.newHeroPower(t) * HeroRoster.strength(unlocked ? level + 1 : 0);
        return Math.max(0, then - (b.deployed.contains(t) ? b.heroPower(t) : weakestHero())) * b.gearPowerMul() / (to - from);
    }

    /** The power of the hero a new one would replace (0 while it has room for one more). */
    private double weakestHero() {
        return b.deployed.size() < HeroRoster.MAX_DEPLOYED ? 0 : b.deployed.stream().mapToDouble(b::heroPower).min().orElse(0);
    }

    /** Kills a minute when it hunts that species. */
    private double killsPerMinute(AnimalType prey) {
        return (b.unit != null ? LIVE_PACKS_PER_MINUTE : BotShaman.FAR_PACKS_PER_MINUTE) * Math.max(1, prey.averagePack());
    }

    /** How fast it grows by hunting in its zone, as a share of its power a minute: its free slots first, then better creatures. */
    double hunting() {
        AnimalType prey = b.farmSpecies(b.zone);
        Weakest weakest = weakest();
        double kills = killsPerMinute(prey);
        double filled = Math.min(kills * b.captureChance(prey), b.armyCap() - b.armySize());
        return (kills * (ofCreature(prey, false, weakest) + heroStep(prey) + spoils(prey)) + Math.max(0, filled) * Math.min(weakest.power, b.tamed(prey)))
                / Math.max(1, b.power());
    }

    /**
     * How fast it grows by going for this elite or mini boss, which takes `seconds`, as a share of its power a minute. The odds count, and so
     * do the creatures the fight costs (`lost`, a share of them, and `lostPower`, of their power): it hunts as many new ones afterwards,
     * which takes time, and those it catches are worth less than the copies of guards that fell.
     */
    double perMinute(AnimalType guard, double odds, double lost, double lostPower, double seconds) {
        AnimalType prey = b.farmSpecies(b.zone);
        double fallen = lost * b.armySize(), hunts = fallen / (killsPerMinute(prey) * b.captureChance(prey));
        double gain = odds * (ofCreature(guard, b.armySize() < b.armyCap(), weakest()) + heroStep(guard) + spoils(guard));
        double cost = Math.max(0, lostPower * creatures().sum() - fallen * b.tamed(prey));
        return (gain - cost) / Math.max(1, b.power()) / (seconds / 60 + hunts);
    }
}
