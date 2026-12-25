package com.example.app.game;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.IntPredicate;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * What a shaman chose to be, the powers bosses taught it, and how far it trained its shooters. The strongest species of every zone fight close, so shooters alone would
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

    private static final String LESSONS = "lessons";

    private ShamanClass of;
    /** The level its shooters are trained to; 0 before the first one beaten. */
    private double training;
    private boolean isLent;
    /** The zones whose boss taught it something: a lesson is worth a power of each class. */
    private final Set<Integer> lessons = new TreeSet<>();
    private final Set<Power> learnt = EnumSet.noneOf(Power.class);
    /** The power each class has with it. */
    private final Map<ShamanClass, Power> chosen = new EnumMap<>(ShamanClass.class);

    /** What the Trainer lends: a class with its first power, its shooters trained to that level whatever the shaman's. */
    static Build lent(ShamanClass of, double training) {
        Build b = new Build();
        b.of = of;
        b.training = training;
        b.isLent = true;
        b.chosen.put(of, Power.of(of).get(0));
        return b;
    }

    /** Null: none chosen yet. */
    public ShamanClass shamanClass() {
        return of;
    }

    public void become(ShamanClass c) {
        of = c;
    }

    // ------------------------------------------------------------------ ITS POWERS

    /** The boss of that zone fell with this shaman in the fight: true when it teaches it something, the first time only. */
    boolean taught(int zone) {
        return Power.taughtIn(zone) && lessons.add(zone);
    }

    /** A save from before the powers: the bosses it beat were its teachers. */
    void teachPast(Properties p, String prefix, IntPredicate beaten) {
        if (p.getProperty(prefix + LESSONS) == null) {
            IntStream.range(0, Power.TEACHERS).filter(beaten).forEach(this::taught);
        }
    }

    /** It has that power: chosen in a lesson, or there were as many lessons as its class has powers. */
    public boolean knows(Power p) {
        return learnt.contains(p) || lessons.size() >= Power.of(p.of).size();
    }

    /** It knows that power, or a lesson it did not use yet can be that one. A lesson serves every class: another class has its own choice. */
    public boolean mayChoose(Power p) {
        return knows(p) || Power.of(p.of).stream().filter(this::knows).count() < lessons.size();
    }

    /** Takes that power along instead of the other, and learns it first when it has to; false when no boss taught it one more. */
    boolean choose(Power p) {
        if (!mayChoose(p)) {
            return false;
        }
        learnt.add(p);
        chosen.put(p.of, p);
        return true;
    }

    /** The bosses that still have a lesson for it. */
    public List<AnimalType> teachersLeft() {
        return IntStream.range(0, Power.TEACHERS).filter(zone -> !lessons.contains(zone)).mapToObj(AnimalType::bossOfZone).toList();
    }

    /** A boss taught it something, and it has no power with it yet. */
    public boolean hasToChoose() {
        return of != null && power() == null && !lessons.isEmpty();
    }

    /** The power it has with it, one at a time; null while it knows none. */
    public Power power() {
        return of == null ? null : chosen.get(of);
    }

    /** What it costs to become another class now. */
    public int price() {
        return of == null ? 0 : CHANGE_PRICE;
    }

    /** The level its shooters are trained to, for a shaman of that level: it is their limit. */
    public double training(int level) {
        return isLent ? training : Math.min(training, level);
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
        double met = Progression.rungMul(Progression.strongestJoinedRung(training)) * Progression.statMulOfPower(TRAINED_SHARE);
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
        p.getProperty(prefix + LESSONS, "").chars().forEach(zone -> taught(zone - '0'));
        for (String name : p.getProperty(prefix + "powers", "").split(" ")) {
            if (Power.named(name) != null) {
                learnt.add(Power.named(name));
            }
        }
        for (ShamanClass c : ShamanClass.values()) {
            Power with = Power.named(p.getProperty(prefix + "power." + c.name(), ""));
            if (with != null && with.of == c && knows(with)) {
                chosen.put(c, with);
            }
        }
    }

    public void save(Properties p, String prefix) {
        if (of != null) {
            p.setProperty(prefix + "name", of.name());
        }
        if (training > 0) {
            p.setProperty(prefix + "training", String.format(Locale.ROOT, "%.4f", training));
        }
        p.setProperty(prefix + LESSONS, lessons.stream().map(String::valueOf).collect(Collectors.joining()));
        p.setProperty(prefix + "powers", learnt.stream().map(Power::name).collect(Collectors.joining(" ")));
        chosen.forEach((c, with) -> p.setProperty(prefix + "power." + c.name(), with.name()));
    }
}
