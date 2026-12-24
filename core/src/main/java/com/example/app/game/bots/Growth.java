package com.example.app.game.bots;

import com.example.app.game.AnimalType;
import com.example.app.game.Army;
import com.example.app.game.BossCall;
import com.example.app.game.HeroRoster;
import com.example.app.game.Unit;
import com.example.app.game.World;

/**
 * How much stronger each kill makes a rival, and how fast: between the guards it can beat it goes for the one worth the most a
 * minute. A mini boss called back on the spot fills an army in minutes, where two of them in turn cost a walk each time.
 */
final class Growth {

    /** What a level is worth: this share of its power for a whole level's experience. */
    static final double LEVEL_WORTH = Double.parseDouble(System.getProperty("jn.levelWorth", "0.3"));
    /** Seconds a fight against a guard takes, with the rest after it. */
    private static final double GUARD_SECONDS = 40;

    private final BotShaman b;

    Growth(BotShaman b) {
        this.b = b;
    }

    /**
     * What killing one creature of species t brings its army and its level, in power: its capture chance times what it adds (into
     * a free slot, or over the weakest creature), plus its experience.
     */
    double ofCreature(AnimalType t, boolean room, double weakest) {
        if (t == null) {
            return 0;
        }
        double tamed = BotShaman.tamedPower(t), xp = b.xpOf(t) / World.xpToNext(b.level) * LEVEL_WORTH * b.power();
        return b.captureChance(t) * (room ? tamed : Math.max(0, tamed - weakest)) + xp;
    }

    /** The same with room or not as its army is now, and the share of its hero's next step that the kill pays for. */
    private double ofKill(AnimalType t) {
        return ofCreature(t, b.armySize() < b.armyCap(), weakestPower()) + heroStep(t);
    }

    /** Its weakest creature's power (0 with none). */
    double weakestPower() {
        if (b.unit != null) {
            Unit weakest = b.army.weakest();
            return weakest == null ? 0 : Army.power(weakest);
        }
        return b.stored.stream().mapToDouble(BotShaman::tamedPower).min().orElse(0);
    }

    /** One kill's share of what the hero of species t gains at its next step: its unlocking, then each of its levels. */
    private double heroStep(AnimalType t) {
        int kills = b.heroKills[t.ordinal()], level = HeroRoster.levelOf(t, kills);
        if (level >= HeroRoster.MAX_LEVEL) {
            return 0;
        }
        boolean unlocked = b.heroUnlocked(t);
        int from = unlocked ? HeroRoster.killsForLevel(t, level) : 0;
        int to = unlocked ? HeroRoster.killsForLevel(t, level + 1) : HeroRoster.killsToUnlock(t);
        double then = BotShaman.tamedPower(t) * HeroRoster.strength(unlocked ? level + 1 : 0);
        return Math.max(0, then - (b.deployed.contains(t) ? b.heroPower(t) : weakestHero())) / (to - from);
    }

    /** The power of the hero a new one would replace (0 while it has room for one more). */
    private double weakestHero() {
        return b.deployed.size() < HeroRoster.MAX_DEPLOYED ? 0 : b.deployed.stream().mapToDouble(b::heroPower).min().orElse(0);
    }

    /**
     * How fast it grows by going for this mini boss or boss `tiles` away, as a share of its power a minute: the odds count, and so do the
     * walk there and the time to call it back when it is away for `back` seconds.
     */
    double perMinute(AnimalType guard, double odds, double tiles, double back) {
        double walk = tiles * b.w.ts / World.SHAMAN_SPEED, wait = Math.min(back, BossCall.SECONDS);
        return odds * ofKill(guard) / Math.max(1, b.power()) * 60 / (walk + wait + GUARD_SECONDS);
    }
}
