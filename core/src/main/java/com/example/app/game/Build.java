package com.example.app.game;

import java.util.Locale;
import java.util.Properties;

/**
 * What a shaman chose to be, and how far it trained its shooters. The strongest species of every zone fight close, so shooters alone would
 * never be worth leading: a Hunter trains its own by beating them in the wild, up to nearly the strength of the best species met at its
 * level. Kept after a fall and in the next cycle.
 */
public final class Build {

    /** Essence to change class; the first choice is free. */
    public static final int CHANGE_PRICE = 30;
    /** Shooters beaten to train the others by one level; those that taught all they know count less and less, as experience does. */
    static final double SHOOTERS_A_LEVEL = 10;
    /** Fully trained: this share of the power of the strongest species met at that level. */
    static final double TRAINED_SHARE = 0.85;

    private ShamanClass of;
    /** The level its shooters are trained to; 0 before the first one beaten. */
    private double training;

    /** Null: none chosen yet. */
    public ShamanClass shamanClass() {
        return of;
    }

    public void become(ShamanClass c) {
        of = c;
    }

    /** What it costs to become another class now. */
    public int price() {
        return of == null ? 0 : CHANGE_PRICE;
    }

    /** The level its shooters are trained to, for a shaman of that level: it is their limit. */
    public double training(int level) {
        return Math.min(training, level);
    }

    /** That share of a creature of species t was beaten by a shaman of that level: its own shooters learn from it. True when they did. */
    boolean onKill(AnimalType t, double share, int level) {
        double after = trainedBy(t, share, level);
        boolean learnt = after > training;
        training = after;
        return learnt;
    }

    /** A creature of species t still has something to teach to the shooters of a shaman of that level. */
    public boolean learnsFrom(AnimalType t, int level) {
        return of == ShamanClass.HUNTER && of.leads(t) && training < level;
    }

    private double trainedBy(AnimalType t, double share, int level) {
        if (!learnsFrom(t, level)) {
            return training;
        }
        double teacher = Progression.levelAtRung(t.wildRung()), from = training > 0 ? training : Math.min(teacher, level);
        return Math.min(level, from + share * Math.pow(World.XP_BELOW_LEVEL, Math.max(0, from - teacher)) / SHOOTERS_A_LEVEL);
    }

    /** Health and damage of its creatures of species t, times this: the greater of their own and those of the training. */
    public double trained(AnimalType t, int level) {
        return trained(t, training(level));
    }

    private double trained(AnimalType t, double training) {
        if (of != ShamanClass.HUNTER || training <= 0 || !of.leads(t)) {
            return 1;
        }
        double met = Progression.rungMul(Progression.strongestMetRung(training)) * Progression.statMulOfPower(TRAINED_SHARE);
        return Math.max(1, met / Progression.rungMul(t.rung));
    }

    /** The share of its power a creature of species `mine` gains for each one of species t beaten, over the next ten: 0, nothing is learnt. */
    public double powerLearnt(AnimalType t, AnimalType mine, int level) {
        double before = trained(mine, level), after = trained(mine, trainedBy(t, SHOOTERS_A_LEVEL, level));
        return (Progression.powerOfStatMul(after / before) - 1) / SHOOTERS_A_LEVEL;
    }

    public void load(Properties p, String prefix) {
        of = ShamanClass.named(p.getProperty(prefix + "name"));
        try {
            training = Math.max(0, Double.parseDouble(p.getProperty(prefix + "training", "0")));
        } catch (NumberFormatException e) {
            training = 0;
        }
    }

    public void save(Properties p, String prefix) {
        if (of != null) {
            p.setProperty(prefix + "name", of.name());
        }
        if (training > 0) {
            p.setProperty(prefix + "training", String.format(Locale.ROOT, "%.4f", training));
        }
    }
}
