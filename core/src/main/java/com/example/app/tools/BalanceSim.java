package com.example.app.tools;

import com.example.app.game.AdventureMode;
import com.example.app.game.AnimalType;
import com.example.app.game.Brawl;
import com.example.app.game.Brawl.Brawler;
import com.example.app.game.HeroRoster;
import com.example.app.game.Progression;
import com.example.app.game.Upgrade;
import com.example.app.game.Tuning;
import com.example.app.game.World;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.DoubleUnaryOperator;

/**
 * Dev tool: headless brawl simulator for the species ladder. 4.16.0, the user's new ladder, tuned in "real play":
 * the shaman casts Rally, War Cry and Spirit Bolt (once its camp has them). The rules it checks (and tunes):
 * <ul>
 *   <li>inside a zone, a full army of the species just below (at the expected level and army size) beats a pack of a
 *   species about half of the time; the shaman alone beats the first mice 75% of the time;</li>
 *   <li>an elite pack (1-2) falls to a full army of its zone's strongest regular species half of the time; a mini boss
 *   (with its escort) to the same army and the zone's elite heroes a third of the time; the zone boss to the same army,
 *   the elite and the mini boss heroes a fifth of the time;</li>
 *   <li>the next zone's weakest species falls to a full army of the zone's strongest species with one army copy of
 *   its boss (and the same heroes) a fifth of the time; without the copy it stays nearly out of reach;</li>
 *   <li>army copies: an elite has 0.4 to 7 times (4.20.55, the user: "You can make elites stronger than the best species"; at most 1 from 4.20.0, 2 to 4 before) the power of its zone's strongest species, a mini boss 2.5 or 3.5 times
 *   4 times the strongest species (where the strongest elite stood until 4.19.0), the boss 3 times the strongest mini
 *   boss (AnimalType.layout); heroes start from them.</li>
 * </ul>
 * The fights are {@link Brawl}'s, which the game uses too.
 * <pre>
 *   java -cp <the jar> com.example.app.tools.BalanceSim        (report)
 *   java -cp <the jar> com.example.app.tools.BalanceSim tune   (writes pack sizes
 *        and strength corrections into src/main/resources/creatures.csv)
 *   java ... BalanceSim solo    (the shaman and a boss hero alone against its wild boss, hero level 0 to 20)
 *   java ... BalanceSim rules [tune]   (zones 1-2: which armies beat their elites and guards, the user's rules of 4.20.39)
 *   java ... BalanceSim cost    (every elite, mini boss and boss fight: win rate and share of the army lost in a win)
 *   java -Dsim.from=0.9 -Dsim.to=1.1 -Dsim.step=1.02 ... BalanceSim probe rat_king   (strengths around today's)
 * </pre>
 */
public final class BalanceSim {

    /** Its fights: one engine, the same draws at every run of the tool. */
    private static final Brawl SIM = new Brawl(1);
    private static final int TRIALS = 160;
    /*
     * 4.16.0-4.19.0, the user's fixed targets in real play: inside a zone 1/2, an elite 1/2, a mini boss 1/3, a boss 1/5,
     * the next zone's weakest species 1/5. Since 4.20.0 zones 3-10 take theirs from the sandbox (zones 1-2), see Slope.
     */
    /** Most the army may win at the next zone's entrance without a boss copy ("nearly impossible", report only). */
    private static final double ENTRY_NO_COPY_MAX = 0.05;
    /** Army copies of the boss tamed before its hero is unlocked (one per kill). */
    private static final int COPIES = HeroRoster.SPECIAL_UNLOCK_KILLS;
    /** Creatures per side when measuring a species against reference skirmishers of its rung. */
    private static final int CALIBRATION_GROUP = 16;
    /** Fights per evaluation when a wild strength is tuned (the same random draws at every strength tried). */
    private static final int WILD_TRIALS = 400;

    // ------------------------------------------------------------------ UNITS

    /** The shaman at a level with a Vitality rank; War Cry and Spirit Bolt when 20 minutes of zone campZone buy them. */
    private static Brawler shaman(int level, int vitality, int campZone) {
        double hp = AdventureMode.SHAMAN_HP * Progression.shamanHpMul(level) * (1 + 0.12 * vitality);
        return Brawl.shaman(hp, AdventureMode.SHAMAN_DMG, Progression.campRank(Upgrade.WAR_CRY, campZone) > 0, Progression.campRank(Upgrade.SPIRIT_BOLT, campZone) > 0);
    }

    // ------------------------------------------------------------------ STRENGTH CORRECTIONS

    /** A plain melee skirmisher of a rung: the yardstick every species is measured against. */
    private static Brawler reference(double rung, boolean wild) {
        double m = Progression.rungMul(rung);
        return SIM.skirmisher(AnimalType.BASE_HP * m, AnimalType.BASE_DMG * m, wild);
    }

    /**
     * Multiplier of hp and damage at which a group of species t (wild, or tamed) is an even match for the same number
     * of reference skirmishers of rung `rung`. Measured with the correction removed (fixWild = fixTamed = 1).
     */
    private static double calibrate(AnimalType t, boolean wild, double rung) {
        double lo = 0.01, hi = 10;
        for (int it = 0; it < 16; it++) {
            double f = Math.sqrt(lo * hi);
            double wins = 0;
            for (int i = 0; i < TRIALS / 2; i++) {
                List<Brawler> species = new ArrayList<>(), refs = new ArrayList<>();
                for (int k = 0; k < CALIBRATION_GROUP; k++) {
                    species.add(SIM.animal(t, wild, f, false, 1));
                    refs.add(reference(rung, !wild));
                }
                wins += SIM.duel(species, refs);
            }
            if (wins / (TRIALS / 2.0) < 0.5) {
                lo = f;
            } else {
                hi = f;
            }
        }
        return Math.sqrt(lo * hi);
    }

    /**
     * The species whose army should beat t: the previous regular species of t's zone (about half of the time), or
     * for a zone's weakest one the strongest of the zone before.
     */
    private static AnimalType before(AnimalType t) {
        if (t == null || !t.isRegular()) {
            return null;
        }
        List<AnimalType> natives = AnimalType.natives(t.zone);
        int i = natives.indexOf(t);
        if (i > 0) {
            return natives.get(i - 1);
        }
        return t.zone == 0 ? null : AnimalType.strongestOf(t.zone - 1);
    }

    /** The weakest species of a zone after the first: the zone boss's hero is what makes that step. */
    private static boolean isEntry(AnimalType t) {
        return t.zone > 0 && t == AnimalType.weakestOf(t.zone);
    }


    // ------------------------------------------------------------------ SETUPS

    /**
     * The expected state when regular species t is met (in its own zone, camp ranks of 20 minutes in the zone before):
     * {level, army size, Vitality rank, camp zone}.
     */
    private static int[] expected(AnimalType t) {
        int level = (int) Math.round(Progression.levelAtRung(t.rung));
        return new int[]{level, Progression.expectedArmy(level, t.zone - 1), Progression.tierRanks(t.zone - 1)[0], t.zone - 1};
    }

    /**
     * The expected state at a zone's elites, mini bosses and boss, and at the next zone's entrance (the end of the zone,
     * camp ranks of 20 minutes in it): {level, army size, Vitality rank, camp zone}.
     */
    private static int[] bossFight(int z) {
        int level = Progression.entryLevel(z + 1);
        return new int[]{level, Progression.expectedArmy(level, z), Progression.tierRanks(z)[0], z};
    }

    /**
     * Heroes deployed at a zone's special fights, each just unlocked (3 kills): none at an elite, the zone's elites at a
     * mini boss, its elites and mini bosses at its boss and at the next zone's entrance (the strongest
     * HeroRoster.MAX_DEPLOYED).
     */
    private static List<AnimalType> heroesFor(AnimalType foe, int z) {
        List<AnimalType> out = new ArrayList<>();
        if (foe == null || foe.isElite()) {
            return out;
        }
        out.addAll(AnimalType.elitesOf(z));
        if (!foe.isMiniBoss()) {
            out.addAll(AnimalType.miniBossesOf(z));
        }
        out.sort((a, b) -> Double.compare(b.rung, a.rung));
        return new ArrayList<>(out.subList(0, Math.min(out.size(), HeroRoster.MAX_DEPLOYED)));
    }

    /**
     * The shaman (state e: level, Vitality, camp zone) and `count` creatures (`copies` of them army copies of `copy`,
     * the rest `kind`), plus the heroes listed (each after `heroKills` kills).
     */
    private static List<Brawler> army(int[] e, AnimalType kind, int count, AnimalType copy, int copies, List<AnimalType> heroes, int heroKills) {
        List<Brawler> list = new ArrayList<>();
        list.add(shaman(e[0], e[2], e[3]));
        int n = copy == null ? count : Math.max(0, count - copies);
        for (int i = 0; i < n && kind != null; i++) {
            list.add(SIM.animal(kind, false, 1, false, 1));
        }
        for (int i = 0; copy != null && i < copies; i++) {
            list.add(SIM.animal(copy, false, 1, false, 1));
        }
        for (AnimalType h : heroes) {
            list.add(SIM.animal(h, false, 1, true, HeroRoster.growth(h, heroKills)));
        }
        return list;
    }

    /** A wild pack of min..max creatures of t (x packMul), led by `guard` (x guardMul) when given. */
    private static List<Brawler> pack(AnimalType t, int min, int max, double packMul, AnimalType guard, double guardMul) {
        List<Brawler> list = new ArrayList<>();
        if (guard != null) {
            list.add(SIM.animal(guard, true, guardMul, false, 1));
        }
        int n = t == null ? 0 : min + SIM.rnd.nextInt(max - min + 1);
        for (int i = 0; i < n; i++) {
            if (t.isRegular()) {
                // 4.16.0 (the user): a regular species is made stronger in its health only (wild_hp)
                Brawler u = SIM.animal(t, true, 1, false, 1);
                u.maxHp = u.hp = u.hp * packMul;
                list.add(u);
            } else {
                list.add(SIM.animal(t, true, packMul, false, 1));
            }
        }
        return list;
    }

    /** At a special fight the army is anywhere between 80% and 100% of the expected size (Leadership, losses on the way). */
    private static int armyAt(int full) {
        return full - SIM.rnd.nextInt(Math.max(1, full / 5) + 1);
    }

    /**
     * Win ratio of the expected army of the species before t (the shaman alone for the first species) against packs of
     * min..max t (wild x mul).
     */
    private static double winRate(AnimalType t, int min, int max, double mul, int trials) {
        int[] e = expected(t);
        AnimalType prev = before(t);
        double wins = 0;
        for (int i = 0; i < trials; i++) {
            wins += SIM.fight(army(e, prev, prev == null ? 0 : e[1], null, 0, List.of(), 0), pack(t, min, max, mul, null, 1))[3];
        }
        return wins / trials;
    }

    private static double winRate(AnimalType t, int min, int max, int trials) {
        return winRate(t, min, max, 1, trials);
    }

    /** An elite pack (one elite since 4.16.0, wild x mul) against a full army of its zone's strongest species: win ratio. */
    private static double eliteWin(AnimalType elite, double mul, int trials) {
        return eliteWin(elite, mul, trials, AnimalType.strongestOf(elite.zone));
    }

    /** An elite against a full army of `species` (4.19.0, the user: its zone's strongest always wins, its weakest loses). */
    private static double eliteWin(AnimalType elite, double mul, int trials, AnimalType species) {
        int[] e = bossFight(elite.zone);
        AnimalType top = species;
        double wins = 0;
        for (int i = 0; i < trials; i++) {
            wins += SIM.fight(army(e, top, armyAt(e[1]), null, 0, List.of(), 0), pack(elite, elite.packMin, elite.packMax, mul, null, 1))[3];
        }
        return wins / trials;
    }

    /**
     * A mini boss or boss (wild x mul, with its 3 escorts) against a full army of its zone's strongest species and the
     * heroes of heroesFor, with `copies` army copies of the guard and, when ownHero, its hero after 3 kills:
     * {win ratio, share of the army's creatures killed in the fights won}.
     */
    private static double[] guardCost(AnimalType guard, double mul, int copies, boolean ownHero, int trials) {
        int z = guard.zone;
        int[] e = bossFight(z);
        AnimalType top = AnimalType.strongestOf(z);
        List<AnimalType> heroes = heroesFor(guard, z);
        if (ownHero) {
            if (heroes.size() >= HeroRoster.MAX_DEPLOYED) {
                heroes.remove(heroes.size() - 1);
            }
            heroes.add(0, guard);
        }
        double wins = 0, lost = 0;
        for (int i = 0; i < trials; i++) {
            List<Brawler> army = army(e, top, armyAt(e[1]), copies > 0 ? guard : null, copies, heroes, COPIES);
            List<Brawler> creatures = army.stream().filter(u -> !u.shaman && !u.hero).toList();
            double[] r = SIM.fight(army, pack(Brawl.escort(guard), 3, 3, 1, guard, mul));
            if (r[3] > 0) {
                wins++;
                lost += creatures.stream().filter(u -> !u.alive()).count() / (double) Math.max(1, creatures.size());
            }
        }
        return new double[]{wins / trials, wins > 0 ? lost / wins : 1};
    }

    /**
     * The next zone's weakest species `next` (packs of min..max) against a full army of the zone before's strongest
     * species, with one army copy of its boss when withCopy, and the heroes of that zone's boss fight (when withHeroes);
     * the pack's creatures x mul.
     */
    private static double entryWin(AnimalType next, int min, int max, double mul, boolean withCopy, boolean withHeroes, int trials) {
        int z = next.zone - 1;
        int[] e = bossFight(z);
        AnimalType top = AnimalType.strongestOf(z), boss = AnimalType.bossOfZone(z);
        List<AnimalType> heroes = withHeroes ? heroesFor(boss, z) : List.of();
        double wins = 0;
        for (int i = 0; i < trials; i++) {
            wins += SIM.fight(army(e, top, e[1], withCopy ? boss : null, withCopy ? 1 : 0, heroes, COPIES), pack(next, min, max, mul, null, 1))[3];
        }
        return wins / trials;
    }

    private static double entryWin(AnimalType next, int min, int max, boolean withCopy, boolean withHeroes, int trials) {
        return entryWin(next, min, max, 1, withCopy, withHeroes, trials);
    }

    // ------------------------------------------------------------------ THE SANDBOX'S SLOPE

    /**
     * 4.20.0, the user: "I will use the zones 1-2 as a tuning sanbox ... Then the auto tuning should use the same
     * difficulty slope as the one in zones 1-2". The user chose "same win rates" (the same fight at the same place in a
     * zone is won as often) and "their average" (zones 1 and 2 averaged). Measured on the sandbox as it is (its hand
     * tuning on), WILD_TRIALS fights each: these are the targets of zones 3-10.
     */
    private static final class Slope {
        /** Per sandbox zone: {place in the zone (0 = its weakest, 1 = its strongest), win} of each regular species but the
         * zone's weakest, against an army of the species before it. */
        final List<List<double[]>> inside = new ArrayList<>();
        /** Per elite place (weakest first): a full army of the zone's weakest species against it (the user: the rate to
         * match; the strongest species' army follows). */
        final double[] eliteWeak = new double[3];
        /** Per mini boss place (weaker first), first defeat; the boss, first defeat. */
        final double[] mini = new double[2];
        double boss;
        /** The step into a zone (army + one boss copy + heroes): only zone 2's lies in the sandbox. */
        double entry;
    }

    private static Slope slope;

    /** Mini bosses of zone z, weaker first. */
    private static List<AnimalType> minisByRung(int z) {
        List<AnimalType> out = new ArrayList<>(AnimalType.miniBossesOf(z));
        out.sort((a, b) -> Double.compare(a.rung, b.rung));
        return out;
    }

    /** Place of the i-th of n species in its zone: 0 for the weakest, 1 for the strongest. */
    private static double place(int i, int n) {
        return n <= 1 ? 1 : i / (double) (n - 1);
    }

    /** The tune's targets, measured in zones 1-2 without the pace of the game (5.4.17, AnimalType.GUARD_POWER), in the report too. */
    private static Slope measureSlope() {
        boolean pace = AnimalType.guardPace;
        AnimalType.guardPace = false;
        AnimalType.layout();
        try {
            return measureSlopeAsTuned();
        } finally {
            AnimalType.guardPace = pace;
            AnimalType.layout();
        }
    }

    private static Slope measureSlopeAsTuned() {
        Slope s = new Slope();
        int[] eliteN = new int[s.eliteWeak.length], miniN = new int[s.mini.length];
        for (int z = 0; z < SANDBOX_ZONES; z++) {
            List<AnimalType> natives = AnimalType.natives(z);
            List<double[]> curve = new ArrayList<>();
            for (int i = 1; i < natives.size(); i++) {
                AnimalType t = natives.get(i);
                curve.add(new double[]{place(i, natives.size()), winRate(t, t.packMin, t.packMax, WILD_TRIALS)});
            }
            s.inside.add(curve);
            List<AnimalType> elites = AnimalType.elitesOf(z);
            for (int k = 0; k < Math.min(elites.size(), s.eliteWeak.length); k++) {
                s.eliteWeak[k] += eliteWin(elites.get(k), 1, WILD_TRIALS, AnimalType.weakestOf(z));
                eliteN[k]++;
            }
            List<AnimalType> minis = minisByRung(z);
            for (int k = 0; k < Math.min(minis.size(), s.mini.length); k++) {
                s.mini[k] += guardCost(minis.get(k), 1, 0, false, WILD_TRIALS)[0];
                miniN[k]++;
            }
            s.boss += guardCost(AnimalType.bossOfZone(z), 1, 0, false, WILD_TRIALS)[0] / SANDBOX_ZONES;
        }
        for (int k = 0; k < eliteN.length; k++) {
            s.eliteWeak[k] /= Math.max(1, eliteN[k]);
        }
        for (int k = 0; k < miniN.length; k++) {
            s.mini[k] /= Math.max(1, miniN[k]);
        }
        AnimalType next = AnimalType.weakestOf(SANDBOX_ZONES - 1);
        s.entry = entryWin(next, next.packMin, next.packMax, true, true, WILD_TRIALS);

        System.out.println("Targets of zones 3-10, from the sandbox (zones 1-2 as tuned, without the pace of the game, AnimalType.GUARD_POWER, " + WILD_TRIALS + " fights each):");
        for (int z = 0; z < SANDBOX_ZONES; z++) {
            StringBuilder sb = new StringBuilder();
            List<AnimalType> natives = AnimalType.natives(z);
            for (int i = 0; i < s.inside.get(z).size(); i++) {
                double[] p = s.inside.get(z).get(i);
                sb.append(String.format(Locale.ROOT, " %s %s (place %.2f)", natives.get(i + 1).id, pct(p[1]), p[0]));
            }
            System.out.println("  zone " + (z + 1) + " species against the army of the one before:" + sb);
        }
        System.out.printf(Locale.ROOT, "  elites, a full army of the zone's weakest species: %s / %s / %s (weakest elite first)%n",
                pct(s.eliteWeak[0]), pct(s.eliteWeak[1]), pct(s.eliteWeak[2]));
        System.out.printf(Locale.ROOT, "  mini bosses, first defeat: %s / %s (weaker first); boss: %s; zone 2's entrance: %s%n",
                pct(s.mini[0]), pct(s.mini[1]), pct(s.boss), pct(s.entry));
        System.out.println();
        return s;
    }

    private static Slope slope() {
        if (slope == null) {
            slope = measureSlope();
        }
        return slope;
    }

    /** Target of a regular species (not a zone's weakest): the sandbox zones' win rates at its place, averaged. */
    private static double insideTarget(AnimalType t) {
        List<AnimalType> natives = AnimalType.natives(t.zone);
        double p = place(natives.indexOf(t), natives.size()), sum = 0;
        for (List<double[]> curve : slope().inside) {
            sum += at(curve, p);
        }
        return sum / slope().inside.size();
    }

    /** A curve of {place, win} points read at place p (straight lines between points, flat past the ends). */
    private static double at(List<double[]> curve, double p) {
        if (p <= curve.get(0)[0]) {
            return curve.get(0)[1];
        }
        for (int i = 1; i < curve.size(); i++) {
            double[] a = curve.get(i - 1), b = curve.get(i);
            if (p <= b[0]) {
                return a[1] + (b[1] - a[1]) * (p - a[0]) / (b[0] - a[0]);
            }
        }
        return curve.get(curve.size() - 1)[1];
    }

    /** An elite is never so strong that a full army of its zone's strongest species wins less often than this (4.20.55, POWER-07). */
    private static final double STRONGEST_BEATS_ELITE = 0.95;

    /** Target of an elite: the sandbox's elite at its place in the zone (weakest first). */
    private static double eliteTarget(AnimalType t) {
        int k = AnimalType.elitesOf(t.zone).indexOf(t);
        return slope().eliteWeak[Math.max(0, Math.min(k, slope().eliteWeak.length - 1))];
    }

    /** Target of a mini boss (by its place, weaker first) or a boss, first defeat. */
    private static double guardTarget(AnimalType t) {
        if (!t.isMiniBoss()) {
            return slope().boss;
        }
        int k = minisByRung(t.zone).indexOf(t);
        return slope().mini[Math.max(0, Math.min(k, slope().mini.length - 1))];
    }

    /** Win rates of 0% or 100% have no single strength: tune to 1% / 99% instead. */
    private static double reachable(double target) {
        return Math.max(0.01, Math.min(0.99, target));
    }

    // ------------------------------------------------------------------ TUNING

    /** Win rate of some army against packs of min..max creatures, over `trials` fights. */
    private interface PackWin {
        double at(int min, int max, int trials);
    }

    /**
     * Pack size range at which `win` is closest to `target`: the largest single size still at or above the target,
     * then a small range around it whose average is the closest (win rates fall as the pack grows).
     */
    private static int[] searchPack(PackWin win, double target) {
        int lo = 1, hi = 1;
        while (hi < 240 && win.at(hi, hi, TRIALS / 2) >= target) {
            lo = hi;
            hi *= 2;
        }
        while (hi - lo > 1) {
            int mid = (lo + hi) / 2;
            if (win.at(mid, mid, TRIALS / 2) >= target) {
                lo = mid;
            } else {
                hi = mid;
            }
        }
        int from = Math.max(1, lo - 2), to = lo + 3;
        double[] w = new double[to + 1];
        for (int p = from; p <= to; p++) {
            w[p] = win.at(p, p, TRIALS);
        }
        int maxWidth = Math.max(1, (int) Math.round(lo * 0.25));
        int[] best = {lo, lo};
        double bestErr = 9;
        for (int a = from; a <= to; a++) {
            double sum = 0;
            for (int b = a; b <= to && b - a <= maxWidth; b++) {
                sum += w[b];
                double err = Math.abs(sum / (b - a + 1) - target) - 0.01 * (b - a);
                if (err < bestErr) {
                    bestErr = err;
                    best = new int[]{a, b};
                }
            }
        }
        return best;
    }

    /**
     * Most creatures in a pack (4.20.37, the user: "make every pack and species to spawn from single to 6 max"; 10 before): a species that would need a
     * bigger pack to hit its target gets PACK_CAPPED_MIN-PACK_MAX creatures, each stronger than its tamed copy
     * (fix_wild).
     */
    private static final int PACK_MAX = 10, PACK_CAPPED_MIN = 1;     // 10 since 4.20.52 (the user: packs 1-10 in zones 3-10)

    /**
     * Pack size range and wild strength factor of a zone's weakest species (zones 2-10): the army with one boss copy and
     * the heroes wins `target` (the sandbox's zone 2 entrance, 4.20.0).
     */
    private static double[] tuneEntryPack(AnimalType t, double target) {
        return capped((a, b, n) -> entryWin(t, a, b, true, true, n), m -> entryWin(t, PACK_CAPPED_MIN, PACK_MAX, m, true, true, WILD_TRIALS), target);
    }

    /** {min, max, wild factor}: the pack search when the target fits in PACK_MAX plain creatures, else a capped stronger pack. */
    private static double[] capped(PackWin plain, DoubleUnaryOperator strong, double target) {
        if (plain.at(PACK_MAX, PACK_MAX, TRIALS) < target) {
            int[] p = searchPack(plain, target);
            return new double[]{p[0], Math.min(PACK_MAX, p[1]), 1};
        }
        return new double[]{PACK_CAPPED_MIN, PACK_MAX, tuneWild(strong, target)};
    }

    /**
     * Wild strength factor (a multiplier of fix_wild) at which win(factor) is `target`: a bisection over a wide range,
     * then a narrow one with three times the fights (win rates fall steadily as the factor grows; fights this big flip
     * from won to lost within a few percent of strength, so the noise of one evaluation matters).
     */
    private static double tuneWild(DoubleUnaryOperator win, double target) {
        double lo = 1e-3, hi = 1e4;
        for (int it = 0; it < 14; it++) {
            double mul = Math.sqrt(lo * hi);
            if (win.applyAsDouble(mul) > target) {
                lo = mul;
            } else {
                hi = mul;
            }
        }
        double mid = Math.sqrt(lo * hi);
        lo = mid / 1.25;
        hi = mid * 1.25;
        for (int it = 0; it < 7; it++) {
            double mul = Math.sqrt(lo * hi);
            double w = (win.applyAsDouble(mul) + win.applyAsDouble(mul) + win.applyAsDouble(mul)) / 3;
            if (w > target) {
                lo = mul;
            } else {
                hi = mul;
            }
        }
        return Math.sqrt(lo * hi);
    }

    /** Power (sqrt(health) x damage per second) of a species' wild state, army copy, or hero after `kills` kills. */
    private static double power(AnimalType t, String state, int kills) {
        return switch (state) {
            case "wild" -> Progression.power(t.hp, t.dmg / t.atk);
            case "tamed" -> Progression.power(t.tamedHp, t.tamedDmg / t.atk);
            default -> Progression.power(t.heroHp, t.heroDmg / t.atk) * Progression.powerOfStatMul(HeroRoster.growth(t, kills));
        };
    }

    /** Mini bosses and the boss of zone z, weakest first. */
    private static List<AnimalType> guards(int z) {
        List<AnimalType> g = new ArrayList<>(AnimalType.miniBossesOf(z));
        g.add(AnimalType.bossOfZone(z));
        return g;
    }

    // ------------------------------------------------------------------ LUCK CALIBRATION

    /** One unit of a live [LUCK] setup: side S (shaman), M (army), H (hero) or F (foe), with its health and damage. */
    private record Spec(char side, AnimalType type, double maxHp, double hp, double dmg, boolean cry, boolean bolt) {
    }

    /** Fresh sim units of one side of a setup (the shaman first), the foes' health and damage x mul. */
    private static List<Brawler> sideOf(List<Spec> specs, boolean foes, double mul) {
        List<Brawler> out = new ArrayList<>();
        for (Spec s : specs) {
            if ((s.side == 'F') != foes) {
                continue;
            }
            Brawler u = s.side == 'S' ? Brawl.shaman(s.maxHp, s.dmg, s.cry, s.bolt) : SIM.animal(s.type, foes, 1, s.side == 'H', 1);
            u.maxHp = s.maxHp * mul;
            u.hp = Math.max(1, s.hp) * mul;
            u.dmg = s.dmg * mul;
            out.add(u);
        }
        return out;
    }

    /** Natural log of the foes' stat multiplier at which this setup wins half its sim fights (bisection, capped at +-5). */
    private static double margin(List<Spec> specs, int trials) {
        double lo = -5, hi = 5;
        for (int it = 0; it < 14; it++) {
            double mid = (lo + hi) / 2, m = Math.exp(mid), wins = 0;
            for (int i = 0; i < trials; i++) {
                wins += SIM.fight(sideOf(specs, false, 1), sideOf(specs, true, m))[3];
            }
            if (wins / trials >= 0.5) {
                lo = mid;
            } else {
                hi = mid;
            }
        }
        return (lo + hi) / 2;
    }

    private static double phi(double x) {
        double t = 1 / (1 + 0.3275911 * Math.abs(x) / Math.sqrt(2));
        double y = 1 - (((((1.061405429 * t - 1.453152027) * t) + 1.421413741) * t - 0.284496736) * t + 0.254829592) * t * Math.exp(-x * x / 2);
        return x < 0 ? (1 - y) / 2 : (1 + y) / 2;
    }

    /**
     * Probit fit of live outcomes on sim margins: P(win) = L + (1 - 2L) Phi((margin - mu) / sigma), L = 0.02 (a few
     * fights go either way for reasons the setup does not show). {mu, sigma}: the sim draws the foes' stats x
     * e^N(mu, sigma) to match live play, so -Dsim.luckShift = mu and -Dsim.luck = sigma.
     */
    private static double[] probit(List<double[]> rows) {
        double best = -1e18, bm = 0, bs = 1, lapse = 0.02;
        for (int pass = 0; pass < 2; pass++) {
            double m0 = bm, s0 = bs, mStep = pass == 0 ? 0.05 : 0.005, sStep = mStep;
            double mFrom = pass == 0 ? -4 : m0 - 0.06, mTo = pass == 0 ? 4 : m0 + 0.06;
            double sFrom = pass == 0 ? 0.05 : Math.max(0.005, s0 - 0.06), sTo = pass == 0 ? 3 : s0 + 0.06;
            for (double mu = mFrom; mu <= mTo; mu += mStep) {
                for (double s = sFrom; s <= sTo; s += sStep) {
                    double ll = 0;
                    for (double[] r : rows) {
                        double p = lapse + (1 - 2 * lapse) * phi((r[0] - mu) / s);
                        ll += r[1] > 0 ? Math.log(p) : Math.log(1 - p);
                    }
                    if (ll > best) {
                        best = ll;
                        bm = mu;
                        bs = s;
                    }
                }
            }
        }
        return new double[]{bm, bs};
    }

    /**
     * luckcal <logs...> (4.16.0): replays every live special fight of the [LUCK] lines (wins and losses with a setup) in
     * the sim, finds its margin (the foes' stat multiplier at which the sim wins half, natural log: above 0 the sim
     * expects a win), then fits how live outcomes follow it, per kind and for all. -Dsim.calTrials (default 40).
     */
    private static void luckcal(String[] files) throws Exception {
        int trials = Integer.getInteger("sim.calTrials", 40);
        SIM.luckOff = true;
        java.util.Map<String, List<double[]>> byKind = new java.util.TreeMap<>();
        List<double[]> all = new ArrayList<>();
        int skipped = 0;
        for (String file : files) {
            for (String line : Files.readAllLines(Path.of(file), StandardCharsets.UTF_8)) {
                if (!line.startsWith("[LUCK] ")) {
                    continue;
                }
                String[] f = line.trim().split(" ");
                String out = f[f.length - 1], set = f[f.length - 2];
                if (!(out.equals("win") || out.equals("loss")) || !set.startsWith("set=S:")) {
                    continue;
                }
                List<Spec> specs = new ArrayList<>();
                boolean ok = true;
                for (String tok : set.substring(4).split("\\|")) {
                    String[] p = tok.split(":");
                    try {
                        if (p[0].equals("S")) {
                            specs.add(0, new Spec('S', null, Double.parseDouble(p[2]), Double.parseDouble(p[3]), Double.parseDouble(p[4]),
                                    Integer.parseInt(p[5]) > 0, Integer.parseInt(p[6]) > 0));
                        } else {
                            specs.add(new Spec(p[0].charAt(0), AnimalType.byId(p[1]), Double.parseDouble(p[2]), Double.parseDouble(p[3]),
                                    Double.parseDouble(p[4]), false, false));
                        }
                    } catch (RuntimeException e) {
                        ok = false;
                    }
                }
                if (!ok || specs.stream().noneMatch(s -> s.side == 'F')) {
                    skipped++;
                    continue;
                }
                double mg = margin(specs, trials);
                double[] row = {mg, out.equals("win") ? 1 : 0};
                byKind.computeIfAbsent(f[2], k -> new ArrayList<>()).add(row);
                all.add(row);
                if (Boolean.getBoolean("sim.verbose")) {
                    System.out.printf(Locale.ROOT, "%s %s margin %+.2f %s%n", f[2], f[3], mg, out);
                }
            }
        }
        System.out.printf(Locale.ROOT, "%d fights replayed, %d skipped%n", all.size(), skipped);
        byKind.put("all kinds", all);
        for (var e : byKind.entrySet()) {
            List<double[]> rows = e.getValue();
            long wins = rows.stream().filter(r -> r[1] > 0).count();
            System.out.printf(Locale.ROOT, "%s: %d wins, %d losses%n", e.getKey(), wins, rows.size() - wins);
            java.util.Map<Integer, double[]> bins = new java.util.TreeMap<>();
            for (double[] r : rows) {
                double[] b = bins.computeIfAbsent((int) Math.floor(r[0] / 0.25), k -> new double[2]);
                b[0]++;
                b[1] += r[1];
            }
            for (var b : bins.entrySet()) {
                System.out.printf(Locale.ROOT, "  margin %+.2f to %+.2f: %4.0f fights, won %3.0f%%%n", b.getKey() * 0.25, b.getKey() * 0.25 + 0.25,
                        b.getValue()[0], 100 * b.getValue()[1] / b.getValue()[0]);
            }
            if (rows.size() >= 10) {
                double[] fit = probit(rows);
                System.out.printf(Locale.ROOT, "  fit: -Dsim.luckShift=%.2f -Dsim.luck=%.2f (live wins half where the sim's margin is %+.2f)%n", fit[0], fit[1], fit[0]);
            }
        }
    }


    /**
     * reach <zone> <logs...> (4.20.21, "so that bots do zones 1-2 in less than 2 hours"): takes the armies live bots
     * really had (the setups of their [LUCK] lines, elites included) and finds, for each mini boss and the boss of that
     * zone (1-10), the strength (x its wild stats today, with 3 escorts) each army beats half of the time live
     * (the sim's even point less REACH_SHIFT). Prints the quartiles per 10 game minutes since the bot entered the zone.
     */
    private static void reach(int z, String[] files) throws Exception {
        SIM.luckOff = true;
        int trials = Integer.getInteger("sim.calTrials", 24);
        List<AnimalType> guards = guards(z);
        java.util.Map<Integer, List<double[]>> bins = new java.util.TreeMap<>();
        for (String file : files) {
            double t = 0;
            java.util.Map<String, Double> entered = new java.util.HashMap<>();
            java.util.Set<String> seen = new java.util.HashSet<>();
            for (String line : Files.readAllLines(Path.of(file), StandardCharsets.UTF_8)) {
                if (line.startsWith("[AP] t=")) {
                    t = Double.parseDouble(line.substring(7, line.indexOf(' ', 7)));
                } else if (line.startsWith("[BOT] ") && line.contains(", zone " + (z + 1) + ", army ")) {
                    entered.putIfAbsent(line.split(" ")[1], t);
                } else if (line.startsWith("[LUCK] ")) {
                    String[] f = line.trim().split(" ");
                    String set = f[f.length - 2];
                    double from = z == 0 ? 0 : entered.getOrDefault(f[1], -1.0);
                    if (!set.startsWith("set=S:") || from < 0) {
                        continue;
                    }
                    int bin = (int) ((t - from) / 600);
                    if (!f[5].equals(String.valueOf(z + 1)) || !seen.add(f[1] + "|" + bin)) {
                        continue;    // one setup a bot per 10 minutes, its first
                    }
                    List<Spec> specs = new ArrayList<>();
                    for (String tok : set.substring(4).split("\\|")) {
                        String[] p = tok.split(":");
                        if (p[0].equals("S")) {
                            specs.add(0, new Spec('S', null, Double.parseDouble(p[2]), Double.parseDouble(p[2]), Double.parseDouble(p[4]),
                                    Integer.parseInt(p[5]) > 0, Integer.parseInt(p[6]) > 0));
                        } else if (!p[0].equals("F")) {
                            specs.add(new Spec(p[0].charAt(0), AnimalType.byId(p[1]), Double.parseDouble(p[2]), Double.parseDouble(p[2]),
                                    Double.parseDouble(p[4]), false, false));
                        }
                    }
                    double[] row = new double[guards.size()];
                    for (int g = 0; g < row.length; g++) {
                        AnimalType guard = guards.get(g);
                        double lo = -4, hi = 4;
                        for (int it = 0; it < 12; it++) {
                            double mid = (lo + hi) / 2, wins = 0;
                            for (int i = 0; i < trials; i++) {
                                wins += SIM.fight(sideOf(specs, false, 1), pack(Brawl.escort(guard), 3, 3, 1, guard, Math.exp(mid)))[3];
                            }
                            if (wins / trials >= 0.5) {
                                lo = mid;
                            } else {
                                hi = mid;
                            }
                        }
                        row[g] = Math.exp((lo + hi) / 2 - REACH_SHIFT);
                    }
                    bins.computeIfAbsent(bin, k -> new ArrayList<>()).add(row);
                }
            }
        }
        System.out.println("zone " + (z + 1) + ": strength (x today's wild stats) bots beat half of the time, 25% / median / 75% of them");
        for (var e : bins.entrySet()) {
            StringBuilder sb = new StringBuilder(String.format(Locale.ROOT, "%3d-%3d min (%2d bots)", e.getKey() * 10, e.getKey() * 10 + 10, e.getValue().size()));
            for (int g = 0; g < guards.size(); g++) {
                final int gi = g;
                double[] v = e.getValue().stream().mapToDouble(r -> r[gi]).sorted().toArray();
                sb.append(String.format(Locale.ROOT, " | %s %.2f / %.2f / %.2f", guards.get(g).id, v[v.length / 4], v[v.length / 2], v[v.length * 3 / 4]));
            }
            System.out.println(sb);
        }
    }

    /**
     * steps <from zone> <to zone> (4.20.54, the user: "fine tune up to zone 5 accordingly to the odds in zone 1 and 2"): each zone's own step
     * between its species (Progression.setZoneStep, the same for all, like x3 in zones 1-2) at which the army of the species before wins as
     * often on average as at the same places in the sandbox (insideTarget), packs as in creatures.csv (1-10). One step per species was
     * tried first: the exploders (Will-o-Wisp, Dust Devil: wild ones die in their own blast) needed up to x15. The strength corrections
     * stay as they are (run tune after it).
     */
    private static void steps(int z0, int z1) {
        handTuning(false);
        slope = measureSlope();
        StringBuilder table = new StringBuilder();
        for (int z = z0; z <= z1; z++) {
            List<AnimalType> inside = new ArrayList<>(AnimalType.natives(z));
            inside.removeIf(BalanceSim::isEntry);
            double target = inside.stream().mapToDouble(BalanceSim::insideTarget).average().orElse(0);
            double lo = Math.log(2), hi = Math.log(16), before = meanInside(inside, TRIALS);
            double base = Progression.zoneStep(z);
            for (int it = 0; it < 14; it++) {
                double mid = (lo + hi) / 2;
                Progression.setZoneStep(z, Math.exp(mid));
                AnimalType.layout();
                if (meanInside(inside, it < 10 ? TRIALS : 3 * TRIALS) > target) {
                    lo = mid;
                } else {
                    hi = mid;
                }
            }
            double step = Math.round(Math.exp((lo + hi) / 2) * 100) / 100.0;
            Progression.setZoneStep(z, step);
            AnimalType.layout();
            System.out.printf(Locale.ROOT, "zone %d: x%.2f a species, the army of the species before wins %s on average (target %s; x%.1f: %s)%n", z + 1, step,
                    pct(meanInside(inside, 3 * TRIALS)), pct(target), base, pct(before));
            for (AnimalType t : inside) {
                System.out.printf(Locale.ROOT, "  %-16s army of %-16s wins %s (target %s)%n", t.id, before(t).id, pct(winRate(t, t.packMin, t.packMax, 1, 3 * TRIALS)),
                        pct(insideTarget(t)));
            }
            table.append("ZONE_STEP[").append(z).append("] = ").append(fmt(step)).append(";\n");
        }
        System.out.print(table);
    }

    private static double meanInside(List<AnimalType> inside, int trials) {
        return inside.stream().mapToDouble(t -> winRate(t, t.packMin, t.packMax, 1, trials)).average().orElse(0);
    }

    /** Live fights are won half where the sim's margin is this (natural log of a stat multiplier; luckcal on run T0, 543 guard fights, spread 0.19). */
    static final double REACH_SHIFT = 0.19;
    // ------------------------------------------------------------------ MAIN

    public static void main(String[] args) throws Exception {
        String tool = args.length > 0 ? args[0] : "report";
        String[] rest = args.length > 0 ? java.util.Arrays.copyOfRange(args, 1, args.length) : args;
        boolean tune = rest.length > 0 && rest[0].equals("tune");
        switch (tool) {
            case "report" -> report();
            case "tune" -> {
                withoutPace(BalanceSim::tune);
                report();
            }
            case "tuneguards" -> {
                withoutPace(BalanceSim::tuneGuardsOnly);
                report();
            }
            case "sandboxguards" -> {
                sandboxGuards();
                if (tune) {
                    withoutPace(BalanceSim::tune);
                }
                report();
            }
            case "rules" -> sandboxRules(tune);
            case "camp" -> {
                campTable();
                shamanTable();
            }
            case "gold" -> gold();
            case "solo" -> solo();
            case "phoenix" -> phoenix();
            case "cost" -> cost();
            case "elitewindow" -> eliteWindow();
            case "probe" -> probe(rest[0]);
            case "luckcal" -> luckcal(rest);
            case "wins" -> writeWins(Integer.parseInt(rest[0]), Integer.parseInt(rest[rest.length - 1]));
            case "steps" -> steps(Integer.parseInt(rest[0]) - 1, Integer.parseInt(rest[1]) - 1);
            case "reach" -> reach(Integer.parseInt(rest[0]) - 1, java.util.Arrays.copyOfRange(rest, 1, rest.length));
            default -> System.out.println("Unknown tool " + tool + ": report, tune, tuneguards, sandboxguards [tune], rules [tune], camp, gold, solo, "
                    + "phoenix, cost, elitewindow, probe <species>, luckcal <logs>, wins <from> <to>, steps <zone> <zone>, reach <zone> <logs>");
        }
    }

    private interface Step {
        void run() throws Exception;
    }

    /**
     * A tune of the guards to their odds, without the pace of the game (5.4.17, AnimalType.GUARD_POWER): the tune measures and writes the
     * guards as before, and the game moves them by its pace on top, so a tune never undoes the 24-hour curve.
     */
    private static void withoutPace(Step s) throws Exception {
        AnimalType.guardPace = false;
        AnimalType.layout();
        try {
            s.run();
        } finally {
            AnimalType.guardPace = true;
            AnimalType.layout();
        }
    }

    /**
     * Mini bosses (with the elite heroes), then bosses (with both): their wild state (fix_wild) so that the zone's
     * fight is won as often as at the same place in the sandbox (4.20.0). Alone ("tuneguards", 4.19.0): after a change that leaves the
     * attacking armies as they are, to keep the win ratios (the user), written to creatures.csv.
     */
    private static void tuneGuards(List<AnimalType> minis, List<AnimalType> bosses) {
        for (List<AnimalType> group : List.of(minis, bosses)) {
            for (AnimalType t : group) {
                double target = reachable(guardTarget(t));
                double s = tuneWild(m -> guardCost(t, m, 0, false, WILD_TRIALS)[0], target);
                t.fixWild = round3(t.fixWild * s);
                AnimalType.layout();
                System.out.printf(Locale.ROOT, "%-18s %s: copy fix %.3f, wild fix %.3f (x%.1f the copy's power)%n", t.id, t.isMiniBoss() ? "mini boss" : "boss",
                        t.fixTamed, t.fixWild, power(t, "wild", 0) / power(t, "tamed", 0));
            }
        }
    }

    /**
     * Zones 1-2 are the user's tuning sandbox (4.20.0: "the zones 1-2 tuning is mine and should not be affected by the
     * automatic tuning"): the tune keeps their creatures.csv values and fights against them with their hand tuning on.
     * The hand tuning of later zones (Tuning, the debug panel's Tune tab) is left out while tuning: the ladder is
     * calibrated without it and it applies on top again after (pack sizes written by the tune become the ones of
     * creatures.csv).
     */
    static final int SANDBOX_ZONES = Tuning.SANDBOX_ZONES;

    /** A species of the user's sandbox (zones 1-2): the auto tune leaves it as it is. */
    static boolean sandbox(AnimalType t) {
        return t.zone < SANDBOX_ZONES;
    }

    private static void handTuning(boolean on) {
        if (on) {
            for (AnimalType t : AnimalType.values()) {
                if (sandbox(t)) {
                    continue;
                }
                t.csvPackMin = t.packMin;
                t.csvPackMax = t.packMax;
            }
        }
        Tuning.on = true;
        Tuning.onBelowZone = on ? Integer.MAX_VALUE : SANDBOX_ZONES;
        Tuning.applyPacks();
        AnimalType.layout();
    }

    /**
     * Once, on the user's request (2026-12-11, « Tune them back once »): with elites no longer above their zone's best
     * species, the elite heroes got weaker and the sandbox's mini boss and boss fights harder. Their wild state is tuned
     * back to the targets they had until then (a mini boss 1 in 3, a boss 1 in 5, first defeat), as the starting point of
     * the user's own tuning; the rest of the sandbox is left alone. "sandboxguards tune" runs the tune of zones 3-10 after.
     */
    private static void sandboxGuards() throws Exception {
        handTuning(false);   // the sandbox's own hand tuning stays on
        List<AnimalType> done = new ArrayList<>();
        for (boolean boss : new boolean[]{false, true}) {
            for (int z = 0; z < SANDBOX_ZONES; z++) {
                for (AnimalType t : boss ? List.of(AnimalType.bossOfZone(z)) : minisByRung(z)) {
                    double target = boss ? 0.2 : 1 / 3.0, before = guardCost(t, 1, 0, false, WILD_TRIALS)[0];
                    double s = tuneWild(m -> guardCost(t, m, 0, false, WILD_TRIALS)[0], target);
                    t.fixWild = round3(t.fixWild * s);
                    AnimalType.layout();
                    System.out.printf(Locale.ROOT, "%-18s sandbox %s, once: wild fix %.3f (x%.2f), first defeat %s -> %s (target %s)%n", t.id,
                            boss ? "boss" : "mini boss", t.fixWild, s, pct(before), pct(guardCost(t, 1, 0, false, WILD_TRIALS)[0]), pct(target));
                    done.add(t);
                }
            }
        }
        for (AnimalType t : done) {
            t.packMin = t.csvPackMin;     // creatures.csv keeps its own pack sizes (not a hand-tuned one)
            t.packMax = t.csvPackMax;
        }
        writePacks(done);
        handTuning(true);
        System.out.println();
    }

    /**
     * sandboxRules: how often a full army of the species just too weak for them (the Bee Swarm, one below the Rabbit) beats the elites
     * of zones 1-2 (weakest first), and one of the zone's strongest species its mini bosses (weaker first) and, with the heroes of its elites and mini bosses, its boss: without
     * them in the count, half an army and those heroes would beat it 3 times in 4.
     */
    private static final double[] RULE_ELITES = {0.02, 0.01, 0.005}, RULE_MINIS = {0.45, 0.40};
    private static final double RULE_BOSS = 0.35;
    private static final int RULE_TRIALS = 4000;

    /** A full army of zone 1 or 2 for sandboxRules: 10 creatures in zone 1 (the user), and as close to the most it can be in zone 2 (14). */
    private static int ruleArmy(int z) {
        return bossFight(z)[1] - 1;
    }

    /**
     * The shaman and n creatures of `species`, with no hero, against the first fight with an elite, mini boss (2 escorts, as live) or
     * boss (3) whose wild stats are x mul: win ratio. His level: the zone's end at a mini boss or boss, one below at an elite (4 in
     * zone 1, 8 in zone 2, the first level where ruleArmy is a full army); -Dsim.ruleLevel adds to it.
     */
    private static double ruleWin(AnimalType foe, double mul, AnimalType species, int n, int trials) {
        return ruleWin(foe, mul, species, n, List.of(), trials);
    }

    /** The same fight with these heroes, just unlocked. */
    private static double ruleWin(AnimalType foe, double mul, AnimalType species, int n, List<AnimalType> heroes, int trials) {
        int[] e = bossFight(foe.zone);
        e[0] += (foe.isElite() ? -1 : 0) + Integer.getInteger("sim.ruleLevel", 0);
        double wins = 0;
        for (int i = 0; i < trials; i++) {
            List<Brawler> foes = foe.isElite() ? pack(foe, 1, 1, mul, null, 1) : pack(Brawl.escort(foe), foe.isMiniBoss() ? 2 : 3, foe.isMiniBoss() ? 2 : 3, 1, foe, mul);
            wins += SIM.fight(army(e, species, n, null, 0, heroes, COPIES), foes)[3];
        }
        return wins / trials;
    }

    /**
     * "rules" (4.20.39, the user, for zones 1-2: "The elites should not be beatable by species weaker than rabbit for zone 1",
     * "mini bosses and bosses need at least a full army of 10 mole to be beaten"): every special fight of zones 1-2 against a full
     * army of each regular species of its zone. Zone 2 at the same places: its elites from the 5th strongest species up (the
     * Wildcat, as the Rabbit), its guards from a full army of its strongest (14 Stags). "rules tune" first sets their strength:
     * the elites' (wild, army copy and hero alike, never over the zone's strongest species) against the species just below that one,
     * the guards' against the strongest one (their copy and hero move with them, as far below them as before), at the rates of RULE_*,
     * and writes creatures.csv. The hand tuning (tuning.csv) is left out;
     * -Dsim.hand=true counts it in the tables.
     */
    private static void sandboxRules(boolean tune) throws Exception {
        Tuning.on = !tune && Boolean.getBoolean("sim.hand");
        AnimalType.layout();
        List<AnimalType> done = new ArrayList<>();
        for (int z = 0; z < SANDBOX_ZONES; z++) {
            List<AnimalType> natives = AnimalType.natives(z);
            AnimalType tooWeak = natives.get(natives.size() - 6), top = natives.get(natives.size() - 1);
            int n = ruleArmy(z), i = 0;
            for (AnimalType t : tune ? AnimalType.elitesOf(z) : List.<AnimalType>of()) {
                double target = RULE_ELITES[Math.min(i++, RULE_ELITES.length - 1)];
                double s = tuneWild(m -> ruleWin(t, m, tooWeak, n, RULE_TRIALS), target);
                double most = Progression.statMulOfPower(power(top, "tamed", 0) / power(t, "tamed", 0));
                t.fixTamed = t.fixWild = round3(t.fixTamed * Math.min(s, most));
                AnimalType.layout();
                System.out.printf(Locale.ROOT, "%-16s elite: fix %.3f (x%.2f%s), x%.2f the power of %s%n", t.id, t.fixTamed, s, s > most ? " capped" : "",
                        power(t, "tamed", 0) / power(top, "tamed", 0), top.id);
                done.add(t);
            }
            i = 0;
            List<AnimalType> guards = new ArrayList<>(minisByRung(z));
            guards.add(AnimalType.bossOfZone(z));
            for (AnimalType t : tune ? guards : List.<AnimalType>of()) {
                double target = t.isMiniBoss() ? RULE_MINIS[Math.min(i++, RULE_MINIS.length - 1)] : RULE_BOSS;
                List<AnimalType> heroes = t.isMiniBoss() ? List.of() : heroesFor(t, z);
                double s = tuneWild(m -> ruleWin(t, m, top, n, heroes, RULE_TRIALS), target);
                t.fixWild = round3(t.fixWild * s);
                t.fixTamed = round3(t.fixTamed * s);
                AnimalType.layout();
                System.out.printf(Locale.ROOT, "%-16s %s: wild fix %.3f (x%.2f), wild x%.2f and copy x%.2f the power of %s%n", t.id, t.isMiniBoss() ? "mini boss" : "boss",
                        t.fixWild, s, power(t, "wild", 0) / power(top, "tamed", 0), power(t, "tamed", 0) / power(top, "tamed", 0), top.id);
                done.add(t);
            }
        }
        if (tune) {
            writePacks(done);
        }
        for (int z = 0; z < SANDBOX_ZONES; z++) {
            List<AnimalType> natives = AnimalType.natives(z), foes = new ArrayList<>(AnimalType.elitesOf(z));
            foes.addAll(minisByRung(z));
            foes.add(AnimalType.bossOfZone(z));
            AnimalType top = natives.get(natives.size() - 1);
            int n = ruleArmy(z);
            StringBuilder head = new StringBuilder(String.format(Locale.ROOT, "%n| Zone %d, %d creatures, no hero |", z + 1, n)), line = new StringBuilder("|---|");
            natives.forEach(a -> head.append(' ').append(a.displayName).append(" |"));
            for (int k : new int[]{n - 2, n / 2}) {
                head.append(' ').append(k).append(' ').append(top.displayName).append(" |");
            }
            for (int k : new int[]{n, n - 2, n / 2, 0}) {
                head.append(' ').append(k).append(' ').append(top.displayName).append(" + heroes |");
            }
            line.append("---|".repeat(natives.size() + 6));
            System.out.println(head + "\n" + line);
            for (AnimalType t : foes) {
                StringBuilder row = new StringBuilder("| " + t.displayName + " |");
                natives.forEach(a -> row.append(' ').append(pct(ruleWin(t, 1, a, n, RULE_TRIALS))).append(" |"));
                for (int k : new int[]{n - 2, n / 2}) {
                    row.append(' ').append(pct(ruleWin(t, 1, top, k, RULE_TRIALS))).append(" |");
                }
                for (int k : new int[]{n, n - 2, n / 2, 0}) {
                    row.append(' ').append(t.isElite() ? "-" : pct(ruleWin(t, 1, top, k, heroesFor(t, z), RULE_TRIALS))).append(" |");
                }
                System.out.println(row);
            }
        }
    }

    private static void tuneGuardsOnly() throws Exception {
        handTuning(false);
        slope = measureSlope();
        List<AnimalType> minis = new ArrayList<>(), bosses = new ArrayList<>();
        for (int z = SANDBOX_ZONES; z < Progression.ZONES; z++) {   // zones 1-2: the user's sandbox
            minis.addAll(AnimalType.miniBossesOf(z));
            bosses.add(AnimalType.bossOfZone(z));
        }
        tuneGuards(minis, bosses);
        List<AnimalType> all = new ArrayList<>(minis);
        all.addAll(bosses);
        writePacks(all);
        handTuning(true);
    }

    /**
     * 4.19.0, the user's elite rule: a full army of the zone's strongest species always wins, one of its weakest loses.
     * For each elite, the strength (x its wild stats, power x mul^1.5) at which the weakest species' army wins 10%, and
     * the one at which the strongest species' army still wins 95%: the rule holds between the two when the first is lower.
     */
    private static void eliteWindow() {
        System.out.println("| Zone | Elite | Weakest army wins 10% at | Strongest army wins 95% up to | Window |");
        System.out.println("|---|---|---|---|---|");
        for (AnimalType t : AnimalType.elites()) {
            double weak = tuneWild(m -> eliteWin(t, m, WILD_TRIALS, AnimalType.weakestOf(t.zone)), 0.10);
            double strong = tuneWild(m -> eliteWin(t, m, WILD_TRIALS), 0.95);
            System.out.printf(Locale.ROOT, "| %d | %s | x%.2f (power x%.1f) | x%.2f (power x%.1f) | %s |%n", t.zone + 1, t.displayName,
                    weak, Math.pow(weak, 1.5), strong, Math.pow(strong, 1.5), weak < strong ? "yes" : "no");
        }
    }

    /** Kill counts at which a lone boss hero is matched against its wild boss: hero levels 0, 25, 50 and 100 (4.20.43; of 20: 0, 5, 10, 20). */
    private static final int[] SOLO_KILLS = java.util.stream.IntStream.of(0, 25, 50, 100)
            .map(lv -> HeroRoster.killsForLevel(AnimalType.bossOfZone(0), lv)).toArray();

    /** The shaman and one boss hero alone (no army) against the wild boss and its escort, per kill count. */
    private static void solo() {
        StringBuilder head = new StringBuilder("| Zone | Boss / mini boss |"), line = new StringBuilder("|---|---|");
        for (int k : SOLO_KILLS) {
            head.append(" Hero level ").append(HeroRoster.levelOf(AnimalType.bossOfZone(0), k)).append(" (").append(k).append(" kills) |");
            line.append("---|");
        }
        System.out.println(head);
        System.out.println(line);
        for (int z = 0; z < Progression.ZONES; z++) {
            for (AnimalType boss : guards(z)) {
                StringBuilder row = new StringBuilder(String.format(Locale.ROOT, "| %d | %s%s |", z + 1, boss.displayName,
                        boss.isMiniBoss() ? " (mini)" : ""));
                for (int k : SOLO_KILLS) {
                    row.append(' ').append(pct(soloWin(boss, k, 1, TRIALS))).append(" |");
                }
                System.out.println(row);
            }
        }
    }

    /** Cost of each elite, mini boss and boss fight: win ratio and creatures lost in a win, first defeat and after 3 kills. */
    private static void cost() {
        System.out.println("| Zone | Foe | Heroes | 1st defeat: win, army lost | After 3 kills (3 copies and its hero) |");
        System.out.println("|---|---|---|---|---|");
        for (int z = 0; z < Progression.ZONES; z++) {
            for (AnimalType t : AnimalType.elitesOf(z)) {
                System.out.printf(Locale.ROOT, "| %d | %s (elite) | - | %s | - |%n", z + 1, t.displayName, pct(eliteWin(t, 1, TRIALS)));
            }
            for (AnimalType boss : guards(z)) {
                double[] a = guardCost(boss, 1, 0, false, TRIALS), b = guardCost(boss, 1, COPIES, true, TRIALS);
                System.out.printf(Locale.ROOT, "| %d | %s%s | %d | %s, lost %s | %s, lost %s |%n", z + 1, boss.displayName,
                        boss.isMiniBoss() ? " (mini)" : "", heroesFor(boss, z).size(), pct(a[0]), pct(a[1]), pct(b[0]), pct(b[1]));
            }
        }
    }

    /**
     * The Ashborn Phoenix against the Ember Dragon: the dragon's fight setup (a full army of zone 10's strongest species
     * and its elite heroes) against the phoenix (no escort, its nova and its rebirth), then with the dragon's 3 copies
     * and its hero after LATE_KILLS kills. The phoenix should stay at most about PHOENIX_MAX for the first.
     */
    private static void phoenix() {
        AnimalType dragon = AnimalType.bossOfZone(Progression.ZONES - 1), phx = AnimalType.byId(com.example.app.game.Phoenix.ID);
        int z = dragon.zone;
        int[] e = bossFight(z);
        AnimalType top = AnimalType.strongestOf(z);
        List<AnimalType> heroes = heroesFor(dragon, z);
        double pm = Double.parseDouble(System.getProperty("sim.phoenixMul", "1"));
        double vsDragon = guardCost(dragon, 1, 0, false, TRIALS)[0];
        double vsPhoenix = 0, late = 0;
        List<AnimalType> lateHeroes = new ArrayList<>(heroes);
        if (lateHeroes.size() >= HeroRoster.MAX_DEPLOYED) {
            lateHeroes.remove(lateHeroes.size() - 1);
        }
        lateHeroes.add(0, dragon);
        for (int i = 0; i < TRIALS; i++) {
            vsPhoenix += SIM.fight(army(e, top, armyAt(e[1]), null, 0, heroes, COPIES), pack(null, 0, 0, 1, phx, pm))[3] / TRIALS;
            late += SIM.fight(army(e, top, armyAt(e[1]), dragon, COPIES, lateHeroes, LATE_KILLS), pack(null, 0, 0, 1, phx, pm))[3] / TRIALS;
        }
        System.out.println("| Wild power vs the dragon | Army (level, " + top.displayName + ") | vs Ember Dragon | vs Ashborn Phoenix | With the dragon's 3 copies and heroes after " + LATE_KILLS + " kills |");
        System.out.println("|---|---|---|---|---|");
        System.out.printf(Locale.ROOT, "| x%.2f (x%.2f with its rebirth) | %d, %d | %s | %s (target at most %s) | %s |%n",
                power(phx, "wild", 0) / power(dragon, "wild", 0), power(phx, "wild", 0) * Math.sqrt(1 + com.example.app.game.Phoenix.REBIRTH_HP) / power(dragon, "wild", 0),
                e[0], e[1], pct(vsDragon), pct(vsPhoenix), pct(PHOENIX_MAX), pct(late));
    }

    /** Kills of each hero in the late-game setup of the phoenix check. */
    private static final int LATE_KILLS = 30;

    /** Most the army that beats the Ember Dragon at its first defeat may win against the Ashborn Phoenix. */
    private static final double PHOENIX_MAX = 0.35;

    /** Win ratio of the shaman and the hero of `boss` after `kills` kills, alone, against the wild boss (x bossMul). */
    private static double soloWin(AnimalType boss, int kills, double bossMul, int trials) {
        int[] e = bossFight(boss.zone);
        double wins = 0;
        for (int i = 0; i < trials; i++) {
            List<Brawler> me = new ArrayList<>();
            me.add(shaman(e[0], e[2], e[3]));
            me.add(SIM.animal(boss, false, 1, true, HeroRoster.growth(boss, kills)));
            wins += SIM.fight(me, pack(Brawl.escort(boss), 3, 3, 1, boss, bossMul))[3];
        }
        return wins / trials;
    }

    /** Win rates of one setup over a range of pack sizes (regular species) or wild strengths (elite, mini boss, boss). */
    private static void probe(String id) {
        AnimalType t = AnimalType.byId(id);
        if (!t.isRegular()) {
            double from = Double.parseDouble(System.getProperty("sim.from", "0.6"));
            double to = Double.parseDouble(System.getProperty("sim.to", "2.2"));
            double step = Double.parseDouble(System.getProperty("sim.step", "1.12"));
            for (double mul = from; mul <= to; mul *= step) {
                if (t.isElite()) {
                    SIM.timeouts = SIM.fights = 0;
                    System.out.printf(Locale.ROOT, "elite x%.3f: %s (%d of %d cut at %.0f s)%n", mul, pct(eliteWin(t, mul, 300)), SIM.timeouts, SIM.fights, Brawl.MAX_TIME);
                } else {
                    double[] a = guardCost(t, mul, 0, false, 300), b = guardCost(t, mul, COPIES, true, 300);
                    System.out.printf(Locale.ROOT, "x%.3f: 1st %s (%s lost), with 3 copies and its hero %s (%s lost)%n", mul, pct(a[0]), pct(a[1]), pct(b[0]), pct(b[1]));
                }
            }
            return;
        }
        AnimalType prev = before(t);
        if (System.getProperty("sim.from") != null) {
            // -Dsim.from / sim.to / sim.step: the win ratio of its current packs against wild x mul (capped packs)
            double from = Double.parseDouble(System.getProperty("sim.from")), to = Double.parseDouble(System.getProperty("sim.to", "2"));
            double step = Double.parseDouble(System.getProperty("sim.step", "1.12"));
            for (double mul = from; mul <= to; mul *= step) {
                System.out.printf(Locale.ROOT, "x%.3f: %s%n", mul, pct(isEntry(t) ? entryWin(t, t.packMin, t.packMax, mul, true, true, 300)
                        : winRate(t, t.packMin, t.packMax, mul, 300)));
            }
            return;
        }
        for (int p = 1; p <= 12 || p <= t.packMax + 6; p++) {
            if (t.zone > 0 && t == AnimalType.weakestOf(t.zone)) {
                System.out.printf(Locale.ROOT, "pack %d: boss copy + heroes %s, heroes only %s%n", p, pct(entryWin(t, p, p, true, true, 300)), pct(entryWin(t, p, p, false, true, 300)));
            } else {
                System.out.printf(Locale.ROOT, "pack %d: %s army %s%n", p, prev == null ? "-" : prev.id, pct(winRate(t, p, p, 300)));
            }
        }
    }

    private static void tune() throws Exception {
        handTuning(false);
        slope = measureSlope();
        // Zones 1-2 are the user's sandbox: nothing there is tuned or written
        List<AnimalType> ladder = new ArrayList<>(AnimalType.ladder());
        ladder.removeIf(BalanceSim::sandbox);
        List<AnimalType> elites = new ArrayList<>(AnimalType.elites());
        elites.removeIf(BalanceSim::sandbox);
        List<AnimalType> minis = new ArrayList<>(), bosses = new ArrayList<>();
        for (int z = SANDBOX_ZONES; z < Progression.ZONES; z++) {
            minis.addAll(AnimalType.miniBossesOf(z));
            bosses.add(AnimalType.bossOfZone(z));
        }
        StringBuilder csvLog = new StringBuilder();
        // 1. Strength corrections: every regular species fights like a plain skirmisher of its rung (wild and tamed); the
        // army copies of the special kinds like one of their own rung (their wild state is tuned below)
        for (AnimalType t : ladder) {
            t.fixWild = 1;
            t.fixTamed = 1;
            t.wildHp = 1;
        }
        List<AnimalType> specials = new ArrayList<>(elites);
        specials.addAll(minis);
        specials.addAll(bosses);
        for (AnimalType t : specials) {
            t.fixWild = 1;
            t.fixTamed = 1;
            t.wildHp = 1;
        }
        AnimalType.layout();
        double[][] fix = new double[ladder.size()][];
        for (int i = 0; i < ladder.size(); i++) {
            AnimalType t = ladder.get(i);
            // 4.19.0 (the user): a regular species fights in the wild like its army copy, one correction for both
            double tamed = round3(calibrate(t, false, t.rung));
            fix[i] = new double[]{tamed, tamed};
        }
        double[] copyFix = new double[specials.size()];
        for (int i = 0; i < specials.size(); i++) {
            copyFix[i] = round3(calibrate(specials.get(i), false, specials.get(i).rung));
        }
        for (int i = 0; i < ladder.size(); i++) {
            ladder.get(i).fixWild = fix[i][0];
            ladder.get(i).fixTamed = fix[i][1];
            csvLog.append(String.format(Locale.ROOT, "%-18s fix wild %.3f tamed %.3f%n", ladder.get(i).id, fix[i][0], fix[i][1]));
        }
        for (int i = 0; i < specials.size(); i++) {
            specials.get(i).fixTamed = copyFix[i];
        }
        AnimalType.layout();
        // 2. Pack sizes inside the zones: 4.20.52 (the user chose « x4 a species, packs 1-10 »): creatures.csv's 1-10, not tuned; the log
        // shows how often an army of the species before wins against the sandbox's rate at the same place (before: the pack tuned to it)
        for (AnimalType t : ladder) {
            if (isEntry(t)) {
                continue;
            }
            double target = insideTarget(t);
            t.wildHp = 1; // 4.19.0 (the user): no extra wild health
            csvLog.append(String.format(Locale.ROOT, "%-18s rung %5.2f  pack %d-%d kept: %s (sandbox %s)%n", t.id, t.rung, t.packMin, t.packMax,
                    pct(winRate(t, t.packMin, t.packMax, TRIALS)), pct(target)));
        }
        // 4.19.0: no wild health, so exploders take none from their neighbours
        for (AnimalType t : elites) {
            t.packMin = 1;      // the user: one elite per pack
            t.packMax = 1;
        }
        System.out.print(csvLog);
        AnimalType.layout();     // rewards per creature follow the new pack sizes

        // 3. Elites (4.20.0, the user): wild = army copy = hero, the three moved together until a full army of the zone's
        // weakest species wins against it as often as at the same place in the sandbox (the strongest species' army follows).
        // Then mini bosses (with the elite heroes) and bosses (with both): the wild state, in fix_wild
        for (AnimalType t : elites) {
            t.fixWild = t.fixTamed;
            AnimalType.layout();
            AnimalType weak = AnimalType.weakestOf(t.zone);
            double target = reachable(eliteTarget(t));
            double s = tuneWild(m -> eliteWin(t, m, WILD_TRIALS, weak), target);
            // 4.20.55, the user: "You can make elites stronger than the best species" (asked: with armies of up to 30 the weakest species'
            // army beat elites held at the zone's best species; 4.20.0-4.20.54 capped them there). They may now pass it, but a full army of
            // the zone's strongest species must still win (POWER-07, "always"): at most the strength at which it wins 95%
            AnimalType best = AnimalType.strongestOf(t.zone);
            double cap = tuneWild(m -> eliteWin(t, m, WILD_TRIALS), STRONGEST_BEATS_ELITE);
            boolean capped = s > cap;
            s = Math.min(s, cap);
            t.fixTamed = round3(t.fixTamed * s);
            t.fixWild = t.fixTamed;
            AnimalType.layout();
            System.out.printf(Locale.ROOT, "%-18s elite: x%.2f (army copy, wild and hero)%s, fix %.3f, x%.2f the best species; weakest species' army %s (target %s), strongest's %s%n",
                    t.id, s, capped ? ", capped where the strongest species' army wins " + pct(STRONGEST_BEATS_ELITE) : "", t.fixTamed, power(t, "tamed", 0) / power(best, "tamed", 0),
                    pct(eliteWin(t, 1, TRIALS, weak)), pct(target), pct(eliteWin(t, 1, TRIALS)));
        }
        tuneGuards(minis, bosses);
        // 4. A zone's weakest species: the boss copy and the heroes make the step into the zone
        for (AnimalType t : ladder) {
            if (!isEntry(t)) {
                continue;
            }
            double[] r = tuneEntryPack(t, slope().entry);
            t.packMin = (int) r[0];
            t.packMax = (int) r[1];
            t.wildHp = 1; // 4.19.0 (the user): no extra wild health
            AnimalType.layout();
            System.out.printf(Locale.ROOT, "%-18s rung %5.2f  pack %d-%d  wild health x%.2f (zone entrance)%n", t.id, t.rung, t.packMin, t.packMax, r[2]);
        }
        AnimalType.layout();

        List<AnimalType> all = new ArrayList<>(ladder);
        all.addAll(specials);
        writePacks(all);
        // 4.20.55: the win column of zones 3-10's guards with them (rival bots judge their odds on paper with it; untouched since
        // 4.20.30, it put Bog Hydra at 10% when the tune left it at 24%, and paper bots waited in zone 3)
        writeWins(SANDBOX_ZONES + 1, Progression.ZONES);
        handTuning(true);
        System.out.println();
    }

    private static double round3(double v) {
        double mag = Math.pow(10, Math.floor(Math.log10(Math.abs(v))) - 2);
        return Math.round(v / mag) * mag;
    }

    private static String fmt(double v) {
        String s = String.format(Locale.ROOT, "%.6f", v).replaceAll("0+$", "");
        return s.endsWith(".") ? s.substring(0, s.length() - 1) : s;
    }

    /** Rewrite the pack and strength correction columns of creatures.csv (run from the project folder). */
    private static void writePacks(List<AnimalType> species) throws Exception {
        Path csv = Path.of("src/main/resources/creatures.csv");
        List<String> out = new ArrayList<>();
        for (String line : Files.readAllLines(csv, StandardCharsets.UTF_8)) {
            String[] f = line.split(",", -1);
            if (line.startsWith("id,")) {
                line = "id,name,zones,role,behavior,body,size,main,light,dark,accent,features,aggressive,pack,weight,base,summon,tint,fix_wild,fix_tamed,kind,wild_hp,win";
            } else if (!line.startsWith("#") && f.length > 14) {
                for (AnimalType t : species) {
                    if (t.id.equals(f[0].trim())) {
                        String[] g = java.util.Arrays.copyOf(f, Math.max(f.length, t.wildHp != 1 ? 22 : 20));
                        for (int k = 0; k < g.length; k++) {
                            g[k] = g[k] == null ? "" : g[k];
                        }
                        g[13] = t.packMin + "-" + t.packMax;
                        g[18] = fmt(t.fixWild);
                        g[19] = fmt(t.fixTamed);
                        if (g.length > 21) {
                            g[21] = t.wildHp == 1 ? "" : fmt(t.wildHp);
                        }
                        line = String.join(",", g);
                    }
                }
            }
            out.add(line);
        }
        Files.write(csv, out, StandardCharsets.UTF_8);
        System.out.println("Pack sizes and strength corrections written to " + csv);
    }


    /**
     * wins <from> <to> (4.20.21, zones 1-10): measures how often the reference army wins the first fight with each mini
     * boss and boss of these zones and writes it to creatures.csv (column win): rival bots judge their odds with it.
     */
    private static void writeWins(int from, int to) throws Exception {
        handTuning(false);    // the bots add the hand tuning of a guard themselves (BotShaman.oddsAgainst)
        Tuning.on = false;
        AnimalType.layout();
        java.util.Map<String, String> wins = new java.util.HashMap<>();
        for (AnimalType t : AnimalType.values()) {
            if (t.zone + 1 < from || t.zone + 1 > to || !(t.isMiniBoss() || t.isZoneBoss())) {
                continue;
            }
            double w = guardCost(t, 1, 0, false, 2 * WILD_TRIALS)[0];
            wins.put(t.id, String.format(Locale.ROOT, "%.2f", Math.max(0.01, Math.min(0.99, w))));
            System.out.printf(Locale.ROOT, "zone %d %-18s first defeat %s%n", t.zone + 1, t.id, pct(w));
        }
        Path csv = Path.of("src/main/resources/creatures.csv");
        List<String> out = new ArrayList<>();
        for (String line : Files.readAllLines(csv, StandardCharsets.UTF_8)) {
            String[] f = line.split(",", -1);
            if (line.startsWith("id,") && !line.endsWith(",win")) {
                line += ",win";
            } else if (!line.startsWith("#") && wins.containsKey(f[0].trim())) {
                String[] g = java.util.Arrays.copyOf(f, 23);
                for (int k = 0; k < g.length; k++) {
                    g[k] = g[k] == null ? "" : g[k];
                }
                g[22] = wins.get(f[0].trim());
                line = String.join(",", g);
            }
            out.add(line);
        }
        Files.write(csv, out, StandardCharsets.UTF_8);
        System.out.println("Win rates written to " + csv);
    }

    private static void report() {
        slope();   // the targets of zones 3-10 (the sandbox, zones 1-2, as tuned)
        System.out.println("| Rung | Species | Zone | Step | HP | Damage | Level | Army | Pack | Army of the species before | Target |");
        System.out.println("|---|---|---|---|---|---|---|---|---|---|---|");
        AnimalType last = null;
        for (AnimalType t : AnimalType.ladder()) {
            int[] e = expected(t);
            AnimalType prev = before(t);
            String w1 = isEntry(t) ? "zone entrance, below" : pct(winRate(t, t.packMin, t.packMax, TRIALS));
            String target = sandbox(t) ? "sandbox" : isEntry(t) ? "-" : pct(insideTarget(t));
            System.out.printf(Locale.ROOT, "| %.2f | %s | %d | %s | %s | %s | %d | %d | %d-%d | %s %s | %s |%n", t.rung, t.displayName, t.zone + 1,
                    last == null ? "-" : String.format(Locale.ROOT, "x%.2f", Math.pow(2, t.rung - last.rung)),
                    com.example.app.core.Text.num(t.hp), com.example.app.core.Text.num(t.dmg),
                    e[0], prev == null ? 0 : e[1], t.packMin, t.packMax, prev == null ? "shaman alone" : prev.displayName, w1, target);
            last = t;
        }

        System.out.println();
        System.out.println("| Zone | Elite | Copy vs strongest species | Wild vs copy | Wild HP | Wild damage | Army of the strongest species | Army of the weakest species | Target |");
        System.out.println("|---|---|---|---|---|---|---|---|---|");
        for (AnimalType t : AnimalType.elites()) {
            double strongest = power(AnimalType.strongestOf(t.zone), "tamed", 0);
            System.out.printf(Locale.ROOT, "| %d | %s | x%.1f | x%.1f | %s | %s | %s | %s | %s |%n", t.zone + 1, t.displayName,
                    power(t, "tamed", 0) / strongest, power(t, "wild", 0) / power(t, "tamed", 0),
                    com.example.app.core.Text.num(t.hp), com.example.app.core.Text.num(t.dmg), pct(eliteWin(t, 1, TRIALS)),
                    pct(eliteWin(t, 1, TRIALS, AnimalType.weakestOf(t.zone))), sandbox(t) ? "sandbox" : pct(eliteTarget(t)));
        }

        System.out.println();
        System.out.println("| Zone | Mini boss / boss | Level | Army | Heroes | First defeat | Target"
                + " | With 3 copies and its hero | Copy vs strongest species | Wild vs copy | Lone hero, level " + HeroRoster.MAX_LEVEL + " |");
        System.out.println("|---|---|---|---|---|---|---|---|---|---|---|");
        for (int z = 0; z < Progression.ZONES; z++) {
            int[] e = bossFight(z);
            double strongest = power(AnimalType.strongestOf(z), "tamed", 0);
            for (AnimalType boss : guards(z)) {
                System.out.printf(Locale.ROOT, "| %d | %s%s | %d | %d | %d | %s | %s | %s | x%.1f | x%.1f | %s |%n", z + 1, boss.displayName,
                        boss.isMiniBoss() ? " (mini)" : "", e[0], e[1], heroesFor(boss, z).size(), pct(guardCost(boss, 1, 0, false, TRIALS)[0]),
                        sandbox(boss) ? "sandbox" : pct(guardTarget(boss)),
                        pct(guardCost(boss, 1, COPIES, true, TRIALS)[0]), power(boss, "tamed", 0) / strongest,
                        power(boss, "wild", 0) / power(boss, "tamed", 0), pct(soloWin(boss, SOLO_KILLS[SOLO_KILLS.length - 1], 1, TRIALS)));
            }
        }

        System.out.println();
        System.out.println("| Zone | Next zone's weakest | Pack | One boss copy + heroes | Target | Heroes, no copy (at most "
                + pct(ENTRY_NO_COPY_MAX) + ") | Army alone |");
        System.out.println("|---|---|---|---|---|---|---|");
        for (int z = 0; z < Progression.ZONES - 1; z++) {
            AnimalType next = AnimalType.weakestOf(z + 1);
            System.out.printf(Locale.ROOT, "| %d | %s | %d-%d | %s | %s | %s | %s |%n", z + 1, next.displayName, next.packMin, next.packMax,
                    pct(entryWin(next, next.packMin, next.packMax, true, true, TRIALS)), sandbox(next) ? "sandbox" : pct(slope().entry),
                    pct(entryWin(next, next.packMin, next.packMax, false, true, TRIALS)),
                    pct(entryWin(next, next.packMin, next.packMax, false, false, TRIALS)));
        }
        System.out.println();
        shamanTable();
        economy();
    }

    private static String pct(double w) {
        return Math.round(w * 100) + "%";
    }

    /** Shaman health against the creatures he meets: hits of the species of his level and of the level above. */
    private static void shamanTable() {
        System.out.println();
        System.out.println("| Level | Shaman HP | Species of that level | Hits they need | Species one level above | Hits they need |");
        System.out.println("|---|---|---|---|---|---|");
        for (int level = 1; level <= 41; level += level < 8 ? 1 : 4) {
            double hp = AdventureMode.SHAMAN_HP * Progression.shamanHpMul(level);
            System.out.printf(Locale.ROOT, "| %d | %s | %s | %s |%n", level, com.example.app.core.Text.num(hp), hitsOf(level, hp), hitsOf(level + 1, hp));
        }
    }

    /** "Weakest - Strongest | hits from the weakest to the strongest" for the regular species of a level. */
    private static String hitsOf(int level, double hp) {
        AnimalType lo = null, hi = null;
        for (AnimalType t : AnimalType.ladder()) {
            if (t.level() == level) {
                lo = lo == null ? t : lo;
                hi = t;
            }
        }
        if (lo == null) {
            return "- | -";
        }
        double most = hp / Math.max(lo.dmg, 1e-9), least = hp / Math.max(hi.dmg, 1e-9);
        return lo.displayName + (lo == hi ? "" : " - " + hi.displayName) + " | " + String.format(Locale.ROOT, "%.0f to %.0f", Math.max(most, least), Math.min(most, least));
    }

    /**
     * Packs needed per zone for its 4 levels and for its camp tier (Vitality + Leadership), then the leveling curve:
     * packs per level when farming a zone's strongest species versus the next zone's weakest (species below the
     * shaman's level give XP_BELOW_LEVEL per level of difference, so levels past them are a long grind).
     */
    private static void economy() {
        System.out.println();
        System.out.println("| Zone | Packs for 4 levels | Essence / pack |");
        System.out.println("|---|---|---|");
        for (int z = 0; z < Progression.ZONES; z++) {
            int entry = Progression.entryLevel(z);
            double packs = 0, ess = 0;
            for (int l = entry; l < entry + Progression.LEVELS_PER_ZONE; l++) {
                double rung = Progression.rungAtLevel(l);
                AnimalType t = AnimalType.nearestRung(rung);
                packs += World.xpToNext(l) / (t.xp * t.averagePack());
            }
            for (AnimalType t : AnimalType.natives(z)) {
                ess += t.essence * t.averagePack();
            }
            ess /= Math.max(1, AnimalType.natives(z).size());
            System.out.printf(Locale.ROOT, "| %d | %.0f | %.1f |%n", z + 1, packs, ess);
        }
        campTable();

        System.out.println();
        System.out.printf(Locale.ROOT, "| Level | Packs of zone 1's strongest (level %d) | Packs of zone 2's weakest (level %d) | Packs of zone 2's strongest (level %d) | Packs of zone 3's weakest (level %d) |%n",
                AnimalType.strongestOf(0).level(), AnimalType.weakestOf(1).level(), AnimalType.strongestOf(1).level(), AnimalType.weakestOf(2).level());
        System.out.println("|---|---|---|---|---|");
        AnimalType[] farm = {AnimalType.strongestOf(0), AnimalType.weakestOf(1), AnimalType.strongestOf(1), AnimalType.weakestOf(2)};
        for (int level = 1; level <= 12; level++) {
            StringBuilder row = new StringBuilder("| " + level + " |");
            for (AnimalType t : farm) {
                double perPack = t.xp * t.averagePack() * World.xpLevelMul(t.level(), level);
                row.append(String.format(Locale.ROOT, " %.0f |", World.xpToNext(level) / perPack));
            }
            System.out.println(row);
        }
        gold();
    }

    /** Camp upgrades: the rank each one reaches with Progression.CAMP_MINUTES of a zone's essence (each its own minutes). */
    private static void campTable() {
        System.out.println();
        StringBuilder head = new StringBuilder("| Zone | Essence in " + (int) Progression.CAMP_MINUTES + " min |");
        StringBuilder line = new StringBuilder("|---|---|");
        for (Upgrade u : Upgrade.values()) {
            if (u.maxRank > 1) {
                head.append(' ').append(u.displayName).append(" |");
                line.append("---|");
            }
        }
        System.out.println(head);
        System.out.println(line);
        for (int z = 0; z < Progression.ZONES; z++) {
            StringBuilder row = new StringBuilder(String.format(Locale.ROOT, "| %d | %.0f |", z + 1, Progression.campBudget(z)));
            for (Upgrade u : Upgrade.values()) {
                if (u.maxRank > 1) {
                    row.append(' ').append(Progression.campRank(u, z)).append(" |");
                }
            }
            System.out.println(row);
        }
    }

    /**
     * Gold (3.7.0): gold per pack of each zone's species and per minute at Item.INCOME_PACKS_PER_MINUTE, then every
     * item's price per rank in minutes of zone 1 income (consumables) or of the zone the price is set on (gear);
     * since 4.20.62 each zone's armor and staff and their 20 levels.
     */
    private static void gold() {
        System.out.println();
        System.out.printf(Locale.ROOT, "| Zone | Gold / pack (species average) | Gold / minute (%.0f packs) |%n", com.example.app.game.Item.INCOME_PACKS_PER_MINUTE);
        System.out.println("|---|---|---|");
        for (int z = 0; z < Progression.ZONES; z++) {
            double gold = 0;
            for (AnimalType t : AnimalType.natives(z)) {
                gold += t.gold * t.averagePack();
            }
            gold /= Math.max(1, AnimalType.natives(z).size());
            System.out.printf(Locale.ROOT, "| %d | %.1f | %.0f |%n", z + 1, gold, gold * com.example.app.game.Item.INCOME_PACKS_PER_MINUTE);
        }
        System.out.println();
        System.out.println("| Item | Flock | Price per rank (gold) | Minutes of income |");
        System.out.println("|---|---|---|---|");
        for (com.example.app.game.Item it : com.example.app.game.Item.values()) {
            StringBuilder prices = new StringBuilder(), minutes = new StringBuilder();
            int ranks = it.isGear() ? it.max : 1;
            for (int r = 0; r < ranks; r++) {
                int price = it.price(r);
                int zone = it.isGear() ? Math.min(9, 2 * (r + 1 + (it.flock == 2 ? 2 : 0)) - 1) : 0;
                prices.append(r == 0 ? "" : ", ").append(price);
                minutes.append(r == 0 ? "" : ", ").append(String.format(Locale.ROOT, "%.1f in zone %d", price / com.example.app.game.Item.goldPerMinute(zone), zone + 1));
            }
            System.out.printf(Locale.ROOT, "| %s | %s | %s | %s |%n", it.displayName, com.example.app.game.Merchants.NAMES[it.flock], prices, minutes);
        }
        // 4.20.62: each zone's armor and staff (the same prices), bought from a flock, levels at a camp hut
        System.out.println();
        System.out.println("| Zone | Armor | Staff | Piece (gold, minutes) | Level 1, level 20, all 20 levels (gold) | Minutes for the 20 levels |");
        System.out.println("|---|---|---|---|---|---|");
        for (int z = 0; z < com.example.app.game.Equipment.ZONES; z++) {
            int all = 0;
            for (int l = 1; l <= com.example.app.game.Equipment.MAX_LEVEL; l++) {
                all += com.example.app.game.Equipment.levelPrice(z, l);
            }
            int buy = com.example.app.game.Equipment.buyPrice(z);
            double gpm = com.example.app.game.Item.goldPerMinute(z);
            System.out.printf(Locale.ROOT, "| %d | %s | %s | %d (%.0f) | %d, %d, %d | %.0f |%n", z + 1,
                    com.example.app.game.Equipment.name(com.example.app.game.Equipment.Kind.ARMOR, z), com.example.app.game.Equipment.name(com.example.app.game.Equipment.Kind.STAFF, z),
                    buy, buy / gpm, com.example.app.game.Equipment.levelPrice(z, 1), com.example.app.game.Equipment.levelPrice(z, com.example.app.game.Equipment.MAX_LEVEL), all, all / gpm);
        }
    }
}
