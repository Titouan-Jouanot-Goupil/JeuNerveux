package com.example.app.tools;

import com.example.app.game.AdventureMode;
import com.example.app.game.AnimalType;
import com.example.app.game.Behaviors;
import com.example.app.game.HeroRoster;
import com.example.app.game.Progression;
import com.example.app.game.Upgrade;
import com.example.app.game.World;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Dev tool: headless brawl simulator for the species ladder. The rule it checks (and tunes):
 * <ul>
 *   <li>a full army of the species just below on the ladder (at the expected level and army size) beats a pack of
 *   a species about half of the time;</li>
 *   <li>an army of the species two rungs below wins 10% of the time or less;</li>
 *   <li>a zone boss (with its escort) is the same coin flip for a full army of the zone's strongest species.</li>
 * </ul>
 * Each side attacks the other; melee attackers need a free slot around their target, ranged ones do not; bosses
 * cleave and enrage; exploders blast and die, splitters split, healers heal, chargers hit hard first, venom adds
 * damage over time. Wild packs have their share of elites. Heroes, potions, abilities and dash are left out.
 * <pre>
 *   java -cp build/classes/java/main;build/resources/main com.example.app.tools.BalanceSim        (report)
 *   java -cp build/classes/java/main;build/resources/main com.example.app.tools.BalanceSim tune   (writes pack sizes
 *        into src/main/resources/creatures.csv and prints the boss multipliers)
 * </pre>
 */
public final class BalanceSim {

    private static final class U {
        AnimalType type;
        String name;
        double hp, maxHp, dmg, atk, cd, healCd;
        int slots, busy;
        boolean boss, shaman, wild, ranged, bomber, healer, splitter, charger, venom, child, charged, enraged;
        U target;

        boolean alive() {
            return hp > 0;
        }
    }

    private static final Random RND = new Random(1);
    private static final int TRIALS = 160;
    /** Win rate of an army of the species before (the shaman alone on rung 0), most a weaker army may reach,
     * least the species before may fall to while the pack grows to keep the weaker army under its limit. */
    private static final double TARGET = 0.5, FIRST_TARGET = 0.75, WEAKER_MAX = 0.10, TARGET_FLOOR = 0.38;
    /** Boss fights of big armies are nearly all-or-nothing: tune bosses just on the winning side of the edge. */
    private static final double BOSS_TARGET = 0.7;
    /** Wild packs have elites (off while measuring the strength corrections). */
    private static boolean elites = true;
    /** Creatures per side when measuring a species against reference skirmishers of its rung. */
    private static final int CALIBRATION_GROUP = 16;

    // ------------------------------------------------------------------ UNITS

    private static U animal(AnimalType t, boolean wild, double mul, boolean hero, double heroPower) {
        U u = new U();
        u.type = t;
        u.name = t.id;
        u.wild = wild;
        boolean elite = elites && wild && !t.boss && RND.nextDouble() < World.ELITE_CHANCE;
        double hpMul = mul * (elite ? World.ELITE_HP : 1) * (hero ? HeroRoster.HP_MUL * heroPower : 1);
        double dmgMul = mul * (elite ? World.ELITE_DMG : 1) * (hero ? HeroRoster.DMG_MUL * heroPower : 1);
        u.maxHp = u.hp = (wild ? t.hp : t.tamedHp) * hpMul;
        u.dmg = (wild ? t.dmg : t.tamedDmg) * dmgMul;
        u.atk = t.atk;
        u.boss = t.boss;
        u.ranged = t.reach >= 2;
        u.bomber = t.behavior.equals("exploder");
        u.healer = t.behavior.equals("healer");
        u.splitter = t.behavior.equals("splitter");
        u.charger = t.behavior.equals("charger");
        u.venom = t.has("venom");
        if (u.bomber && !wild) {
            u.atk = Behaviors.TAMED_BLAST_COOLDOWN;      // tamed exploders blast every 6 s and survive
        }
        u.cd = RND.nextDouble() * u.atk;
        u.slots = (int) Math.round(3 + t.size * 3);
        return u;
    }

    private static U shaman(int level, int vitality) {
        U u = new U();
        u.name = "Shaman";
        u.shaman = true;
        u.maxHp = u.hp = AdventureMode.SHAMAN_HP * Progression.shamanHpMul(level) * (1 + 0.12 * vitality);
        u.dmg = AdventureMode.SHAMAN_DMG;
        u.atk = 0.6;
        u.slots = 6;
        return u;
    }

    // ------------------------------------------------------------------ FIGHT

    /** Returns {seconds, playerSurvivorsRatio, shamanHpRatio, won(1/0)}. */
    private static double[] fight(List<U> player, List<U> enemy) {
        double dt = 0.05, t = 0;
        U shaman = player.getFirst();
        int start = player.size();
        while (t < 240) {
            t += dt;
            step(player, enemy, dt);
            step(enemy, player, dt);
            if (!shaman.alive() || enemy.stream().noneMatch(U::alive)) {
                break;
            }
        }
        long alive = player.stream().filter(U::alive).count();
        boolean won = shaman.alive() && enemy.stream().noneMatch(U::alive);
        return new double[]{t, alive / (double) start, Math.max(0, shaman.hp) / shaman.maxHp, won ? 1 : 0};
    }

    private static void step(List<U> side, List<U> foes, double dt) {
        for (U f : foes) {
            f.busy = 0;
        }
        for (U u : side) {
            if (u.alive() && !u.ranged && u.target != null && u.target.alive()) {
                u.target.busy++;
            }
        }
        long guards = foes.stream().filter(f -> f.alive() && !f.shaman).count();
        List<U> spawned = null;
        for (U u : side) {
            if (!u.alive()) {
                continue;
            }
            if (u.target == null || !u.target.alive()) {
                u.target = pickTarget(u, foes, guards);
            }
            u.cd -= dt;
            u.healCd -= dt;
            if (u.healer && u.healCd <= 0) {
                U hurt = null;
                for (U a : side) {
                    if (a.alive() && a.hp < a.maxHp * 0.9 && (hurt == null || a.hp / a.maxHp < hurt.hp / hurt.maxHp)) {
                        hurt = a;
                    }
                }
                if (hurt != null) {
                    u.healCd = Behaviors.HEAL_COOLDOWN;
                    u.cd = Math.max(u.cd, 0.6);
                    double heal = hurt.maxHp * Behaviors.HEAL_MAX_SHARE + u.dmg * Behaviors.HEAL_DMG_MUL;
                    hurt.hp = Math.min(hurt.maxHp, hurt.hp + Math.min(heal, hurt.maxHp * Behaviors.HEAL_CAP));
                }
            }
            if (u.target == null || u.cd > 0) {
                continue;
            }
            u.cd = u.atk;
            double dmg = u.dmg * (u.venom ? 1.5 : 1);
            if (u.charger && !u.charged) {
                u.charged = true;
                dmg *= Behaviors.DASH_DMG;
            }
            if (u.bomber) {
                // Blast: the target and up to 3 creatures around it
                hit(u.target, dmg, foes);
                List<U> near = others(foes, u.target);
                for (int k = 1; k < Behaviors.BLAST_TARGETS && !near.isEmpty(); k++) {
                    hit(near.remove(RND.nextInt(near.size())), dmg, foes);
                }
                if (u.wild) {
                    u.hp = 0;
                }
                continue;
            }
            hit(u.target, dmg, foes);
            if (u.boss) {
                // Cleave: two more creatures next to the target (the shaman stays behind)
                List<U> near = others(foes, u.target);
                for (int k = 0; k < 2 && !near.isEmpty(); k++) {
                    hit(near.remove(RND.nextInt(near.size())), dmg * 0.6, foes);
                }
                if (!u.enraged && u.hp < u.maxHp * 0.3) {
                    u.enraged = true;
                    u.atk *= 0.75;
                }
            }
        }
        // Splitters split when they die
        for (U f : foes) {
            if (f.splitter && !f.child && !f.alive()) {
                f.splitter = false;
                for (int k = 0; k < 2; k++) {
                    U c = new U();
                    c.type = f.type;
                    c.name = f.name;
                    c.wild = f.wild;
                    c.child = true;
                    c.maxHp = c.hp = f.maxHp * Behaviors.SPLIT_HP;
                    c.dmg = f.dmg * Behaviors.SPLIT_DMG;
                    c.atk = f.atk;
                    c.cd = f.atk;
                    c.slots = f.slots;
                    if (spawned == null) {
                        spawned = new ArrayList<>();
                    }
                    spawned.add(c);
                }
            }
        }
        if (spawned != null) {
            foes.addAll(spawned);
        }
    }

    private static void hit(U v, double dmg, List<U> team) {
        v.hp -= dmg;
    }

    private static List<U> others(List<U> foes, U skip) {
        List<U> near = new ArrayList<>();
        for (U f : foes) {
            if (f != skip && f.alive() && !f.shaman) {
                near.add(f);
            }
        }
        return near;
    }

    /** Melee attackers prefer a target with a free slot; the shaman is only reached when few guards are left. */
    private static U pickTarget(U u, List<U> foes, long guards) {
        List<U> free = new ArrayList<>();
        for (U f : foes) {
            if (f.alive() && (u.ranged || f.busy < f.slots) && (guards < 3 || !f.shaman)) {
                free.add(f);
            }
        }
        if (free.isEmpty()) {
            return null;
        }
        U t = free.get(RND.nextInt(free.size()));
        if (!u.ranged) {
            t.busy++;
        }
        return t;
    }

    // ------------------------------------------------------------------ STRENGTH CORRECTIONS

    /** A plain melee skirmisher of a rung: the yardstick every species is measured against. */
    private static U reference(double rung, boolean wild) {
        U u = new U();
        u.name = "reference";
        u.wild = wild;
        double m = Progression.rungMul(rung);
        u.maxHp = u.hp = AnimalType.BASE_HP * m;
        u.dmg = AnimalType.BASE_DMG * m;
        u.atk = 0.9;
        u.cd = RND.nextDouble() * u.atk;
        u.slots = 6;
        return u;
    }

    /** 1 when side a wins (b wiped out), 0 when it loses; no shaman on either side. */
    private static double duel(List<U> a, List<U> b) {
        double dt = 0.05;
        for (double t = 0; t < 240; t += dt) {
            step(a, b, dt);
            step(b, a, dt);
            boolean aAlive = a.stream().anyMatch(U::alive), bAlive = b.stream().anyMatch(U::alive);
            if (!aAlive || !bAlive) {
                return aAlive ? 1 : 0;
            }
        }
        double ha = a.stream().filter(U::alive).mapToDouble(u -> u.hp).sum();
        double hb = b.stream().filter(U::alive).mapToDouble(u -> u.hp).sum();
        return ha > hb ? 1 : 0;
    }

    /**
     * Multiplier of hp and damage at which a group of species t (wild, or tamed) is an even match for the same number
     * of reference skirmishers of its rung. Measured with the correction removed (fixWild = fixTamed = 1).
     */
    private static double calibrate(AnimalType t, boolean wild) {
        double lo = 0.1, hi = 10;
        for (int it = 0; it < 14; it++) {
            double f = Math.sqrt(lo * hi);
            double wins = 0;
            for (int i = 0; i < TRIALS / 2; i++) {
                List<U> species = new ArrayList<>(), refs = new ArrayList<>();
                for (int k = 0; k < CALIBRATION_GROUP; k++) {
                    species.add(animal(t, wild, f, false, 1));
                    refs.add(reference(t.rung, !wild));
                }
                wins += duel(species, refs);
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
     * The species whose army should beat t half of the time: the previous species of t's zone, or for a zone's
     * weakest one the second strongest of the zone before (it sits between that one and the strongest).
     */
    private static AnimalType before(AnimalType t) {
        if (t == null) {
            return null;
        }
        List<AnimalType> natives = AnimalType.natives(t.zone);
        int i = natives.indexOf(t);
        if (i > 0) {
            return natives.get(i - 1);
        }
        if (t.zone == 0) {
            return null;
        }
        List<AnimalType> prev = AnimalType.natives(t.zone - 1);
        return prev.size() >= 2 ? prev.get(prev.size() - 2) : prev.getLast();
    }

    // ------------------------------------------------------------------ SETUPS

    /** The expected state when species t is met (in its own zone): {level, army size, Vitality rank}. */
    private static int[] expected(AnimalType t) {
        int level = (int) Math.round(Progression.levelAtRung(t.rung));
        return new int[]{level, Progression.expectedArmy(level, t.zone), Progression.tierRanks(t.zone)[0]};
    }

    private static List<U> army(int level, int vitality, AnimalType kind, int count) {
        List<U> list = new ArrayList<>();
        list.add(shaman(level, vitality));
        for (int i = 0; i < count && kind != null; i++) {
            list.add(animal(kind, false, 1, false, 1));
        }
        return list;
    }

    private static List<U> pack(AnimalType t, int min, int max, AnimalType boss, double bossMul) {
        List<U> list = new ArrayList<>();
        if (boss != null) {
            list.add(animal(boss, true, bossMul, false, 1));
        }
        int n = min + RND.nextInt(max - min + 1);
        for (int i = 0; i < n; i++) {
            list.add(animal(t, true, 1, false, 1));
        }
        return list;
    }

    /** Win ratio of an army of `count` x `kind` (+ shaman) against packs of min..max x `enemy` (+ boss). */
    private static double winRate(int level, int vitality, AnimalType kind, int count, AnimalType enemy, int min, int max,
                                  AnimalType boss, double bossMul, int trials) {
        double wins = 0;
        for (int i = 0; i < trials; i++) {
            // At a boss the army is anywhere between 80% and 100% of the expected size (Leadership, losses on the way):
            // fights this big are nearly all-or-nothing otherwise
            int n = boss == null ? count : count - RND.nextInt(Math.max(1, count / 5) + 1);
            wins += fight(army(level, vitality, kind, n), pack(enemy, min, max, boss, bossMul))[3];
        }
        return wins / trials;
    }

    // ------------------------------------------------------------------ TUNING

    /** Pack size range of species t: an army of the species before wins ~50% (the shaman alone ~75% on rung 0). */
    private static int[] tunePack(AnimalType t) {
        int[] e = expected(t);
        AnimalType prev = before(t);
        int count = prev == null ? 0 : e[1];
        double target = prev == null ? FIRST_TARGET : TARGET;
        // Largest pack size the army still beats at least half of the time (win rate falls as the pack grows)
        int lo = 1, hi = 1;
        while (hi < 120 && winRate(e[0], e[2], prev, count, t, hi, hi, null, 1, TRIALS / 2) >= target) {
            lo = hi;
            hi *= 2;
        }
        while (hi - lo > 1) {
            int mid = (lo + hi) / 2;
            if (winRate(e[0], e[2], prev, count, t, mid, mid, null, 1, TRIALS / 2) >= target) {
                lo = mid;
            } else {
                hi = mid;
            }
        }
        // A small range around it whose average win rate is the closest to the target
        int from = Math.max(1, lo - 2), to = lo + 3;
        double[] w = new double[to + 1];
        for (int p = from; p <= to; p++) {
            w[p] = winRate(e[0], e[2], prev, count, t, p, p, null, 1, TRIALS);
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
        // A weaker army (two rungs below) must stay at 10% or less: grow the pack while the species before keeps a fair chance
        AnimalType prev2 = before(prev);
        if (prev2 != null) {
            for (int guard = 0; guard < 40; guard++) {
                double weaker = winRate(e[0], e[2], prev2, count, t, best[0], best[1], null, 1, TRIALS);
                if (weaker <= WEAKER_MAX) {
                    break;
                }
                int step = Math.max(1, best[0] / 10);
                int[] next = {best[0] + step, best[1] + step};
                if (winRate(e[0], e[2], prev, count, t, next[0], next[1], null, 1, TRIALS) < TARGET_FLOOR) {
                    break;
                }
                best = next;
            }
        }
        return best;
    }

    /** Boss strength factor (hp and damage) at which a full army of the zone's strongest species just wins (BOSS_TARGET). */
    private static double tuneBoss(int z) {
        AnimalType boss = AnimalType.bossOfZone(z);
        AnimalType top = AnimalType.strongestOf(z);
        AnimalType escort = escort(boss);
        int[] e = bossFight(z);
        double lo = 0.02, hi = 200;
        for (int it = 0; it < 18; it++) {
            double mul = Math.sqrt(lo * hi);
            if (winRate(e[0], e[2], top, e[1], escort, 3, 3, boss, mul, TRIALS / 2) > BOSS_TARGET) {
                lo = mul;
            } else {
                hi = mul;
            }
        }
        return Math.sqrt(lo * hi);
    }

    private static AnimalType escort(AnimalType boss) {
        return boss.summonType() != null ? boss.summonType() : boss.baseType();
    }

    /** The expected state at a zone boss (end of the zone): {level, army size, Vitality rank}. */
    private static int[] bossFight(int z) {
        int level = Progression.entryLevel(z + 1);
        return new int[]{level, Progression.expectedArmy(level, z), Progression.tierRanks(z)[0]};
    }

    // ------------------------------------------------------------------ MAIN

    public static void main(String[] args) throws Exception {
        if (args.length > 1 && args[0].equals("probe")) {
            probe(args[1]);
            return;
        }
        if (args.length > 0 && args[0].equals("tune")) {
            tune();
        }
        report();
    }

    /** Win rates of one setup over a range of pack sizes (species id) or boss strengths (boss id). */
    private static void probe(String id) {
        AnimalType t = AnimalType.byId(id);
        if (t.boss) {
            int z = t.zone;
            int[] e = bossFight(z);
            for (double mul = 0.25; mul <= 4; mul *= 1.41) {
                System.out.printf(Locale.ROOT, "boss x%.2f: %s%n", mul, pct(winRate(e[0], e[2], AnimalType.strongestOf(z), e[1], escort(t), 3, 3, t, mul, 300)));
            }
            return;
        }
        int[] e = expected(t);
        AnimalType prev = before(t), prev2 = before(prev);
        for (int p = 1; p <= 12 || p <= t.packMax + 6; p++) {
            System.out.printf(Locale.ROOT, "pack %d: %s army %s, %s army %s%n", p, prev == null ? "-" : prev.id,
                    pct(winRate(e[0], e[2], prev, prev == null ? 0 : e[1], t, p, p, null, 1, 300)),
                    prev2 == null ? "-" : prev2.id, prev2 == null ? "-" : pct(winRate(e[0], e[2], prev2, e[1], t, p, p, null, 1, 300)));
        }
    }

    private static void tune() throws Exception {
        List<AnimalType> ladder = AnimalType.ladder();
        StringBuilder csvLog = new StringBuilder();
        // 1. Strength corrections: every species fights like a plain skirmisher of its rung (wild and tamed)
        elites = false;
        for (AnimalType t : ladder) {
            t.fixWild = 1;
            t.fixTamed = 1;
        }
        AnimalType.layout();
        double[][] fix = new double[ladder.size()][];
        for (int i = 0; i < ladder.size(); i++) {
            AnimalType t = ladder.get(i);
            fix[i] = new double[]{round3(calibrate(t, true)), round3(calibrate(t, false))};
        }
        for (int i = 0; i < ladder.size(); i++) {
            ladder.get(i).fixWild = fix[i][0];
            ladder.get(i).fixTamed = fix[i][1];
            csvLog.append(String.format(Locale.ROOT, "%-18s fix wild %.3f tamed %.3f%n", ladder.get(i).id, fix[i][0], fix[i][1]));
        }
        elites = true;
        AnimalType.layout();
        // 2. Pack sizes: an army of the species before wins about half of the time
        for (AnimalType t : ladder) {
            int[] r = tunePack(t);
            t.packMin = r[0];
            t.packMax = r[1];
            csvLog.append(String.format(Locale.ROOT, "%-18s rung %5.1f  pack %d-%d%n", t.id, t.rung, r[0], r[1]));
        }
        System.out.print(csvLog);
        AnimalType.layout();     // rewards per creature follow the new pack sizes
        writePacks(ladder);

        StringBuilder hp = new StringBuilder("BOSS_HP = {"), dmg = new StringBuilder("BOSS_DMG = {");
        for (int z = 0; z < Progression.ZONES; z++) {
            double s = tuneBoss(z);
            AnimalType.BOSS_HP[z] = round3(AnimalType.BOSS_HP[z] * s);
            AnimalType.BOSS_DMG[z] = round3(AnimalType.BOSS_DMG[z] * s);
            hp.append(z > 0 ? ", " : "").append(fmt(AnimalType.BOSS_HP[z]));
            dmg.append(z > 0 ? ", " : "").append(fmt(AnimalType.BOSS_DMG[z]));
            System.out.printf(Locale.ROOT, "zone %d boss x%.3f%n", z + 1, s);
        }
        AnimalType.layout();
        System.out.println(hp + "};");
        System.out.println(dmg + "};");
        System.out.println();
    }

    private static double round3(double v) {
        double mag = Math.pow(10, Math.floor(Math.log10(Math.abs(v))) - 2);
        return Math.round(v / mag) * mag;
    }

    private static String fmt(double v) {
        String s = String.format(Locale.ROOT, "%.4f", v).replaceAll("0+$", "");
        return s.endsWith(".") ? s.substring(0, s.length() - 1) : s;
    }

    /** Rewrite the pack and strength correction columns of creatures.csv (run from the project folder). */
    private static void writePacks(List<AnimalType> ladder) throws Exception {
        Path csv = Path.of("src/main/resources/creatures.csv");
        List<String> out = new ArrayList<>();
        for (String line : Files.readAllLines(csv, StandardCharsets.UTF_8)) {
            String[] f = line.split(",", -1);
            if (line.startsWith("id,")) {
                line = "id,name,zones,role,behavior,body,size,main,light,dark,accent,features,aggressive,pack,weight,base,summon,tint,fix_wild,fix_tamed";
            } else if (!line.startsWith("#") && f.length > 14) {
                for (AnimalType t : ladder) {
                    if (t.id.equals(f[0].trim())) {
                        String[] g = java.util.Arrays.copyOf(f, Math.max(f.length, 20));
                        for (int k = 0; k < g.length; k++) {
                            g[k] = g[k] == null ? "" : g[k];
                        }
                        g[13] = t.packMin + "-" + t.packMax;
                        g[18] = fmt(t.fixWild);
                        g[19] = fmt(t.fixTamed);
                        line = String.join(",", java.util.Arrays.copyOf(g, 20));
                    }
                }
            }
            out.add(line);
        }
        Files.write(csv, out, StandardCharsets.UTF_8);
        System.out.println("Pack sizes and strength corrections written to " + csv);
    }

    private static void report() {
        System.out.println("| Rung | Species | Zone | HP | Damage | Level | Army | Pack | Army of the species before | Two rungs below |");
        System.out.println("|---|---|---|---|---|---|---|---|---|---|");
        for (AnimalType t : AnimalType.ladder()) {
            int[] e = expected(t);
            AnimalType prev = before(t);
            AnimalType prev2 = before(prev);
            double w1 = winRate(e[0], e[2], prev, prev == null ? 0 : e[1], t, t.packMin, t.packMax, null, 1, TRIALS);
            String w2 = prev == null ? "-" : pct(winRate(e[0], e[2], prev2, prev2 == null ? 0 : e[1], t, t.packMin, t.packMax, null, 1, TRIALS));
            System.out.printf(Locale.ROOT, "| %.1f | %s | %d | %s | %s | %d | %d | %d-%d | %s %s | %s |%n", t.rung, t.displayName, t.zone + 1,
                    com.example.app.ui.Gui.num(t.hp), com.example.app.ui.Gui.num(t.dmg),
                    e[0], prev == null ? 0 : e[1], t.packMin, t.packMax, prev == null ? "shaman alone" : prev.displayName, pct(w1), w2);
        }
        System.out.println();
        System.out.println("| Zone | Boss | Level | Army | Strongest species army | Second strongest army |");
        System.out.println("|---|---|---|---|---|---|");
        for (int z = 0; z < Progression.ZONES; z++) {
            AnimalType boss = AnimalType.bossOfZone(z);
            List<AnimalType> natives = AnimalType.natives(z);
            AnimalType top = natives.getLast(), second = natives.get(natives.size() - 2);
            int[] e = bossFight(z);
            double w1 = winRate(e[0], e[2], top, e[1], escort(boss), 3, 3, boss, 1, TRIALS);
            double w2 = winRate(e[0], e[2], second, e[1], escort(boss), 3, 3, boss, 1, TRIALS);
            System.out.printf(Locale.ROOT, "| %d | %s | %d | %d | %s %s | %s %s |%n", z + 1, boss.displayName, e[0], e[1],
                    top.displayName, pct(w1), second.displayName, pct(w2));
        }
        shamanTable();
        economy();
    }

    private static String pct(double w) {
        return Math.round(w * 100) + "%";
    }

    /** Shaman health against the creatures he meets: hits of the expected species he survives. */
    private static void shamanTable() {
        System.out.println();
        System.out.println("| Level | Shaman HP | Expected species | Its damage | Hits to kill the shaman |");
        System.out.println("|---|---|---|---|---|");
        for (int level = 1; level <= 45; level += 4) {
            double hp = AdventureMode.SHAMAN_HP * Progression.shamanHpMul(level);
            AnimalType t = AnimalType.nearestRung(Progression.rungAtLevel(level));
            System.out.printf(Locale.ROOT, "| %d | %s | %s | %s | %.0f |%n", level, com.example.app.ui.Gui.num(hp), t.displayName,
                    com.example.app.ui.Gui.num(t.dmg), hp / t.dmg);
        }
    }

    /** Packs needed per zone for its 4 levels and for its camp tier (Vitality + Leadership). */
    private static void economy() {
        System.out.println();
        System.out.println("| Zone | Packs for 4 levels | Essence / pack | Tier cost | Packs for the tier |");
        System.out.println("|---|---|---|---|---|");
        Upgrade[] main = {Upgrade.VITALITY, Upgrade.LEADERSHIP};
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
            int[] from = Progression.tierRanks(z), to = Progression.tierRanks(z + 1);
            double cost = 0;
            for (int i = 0; i < main.length; i++) {
                for (int r = from[i]; r < Math.min(to[i], main[i].maxRank); r++) {
                    cost += main[i].cost(r);
                }
            }
            System.out.printf(Locale.ROOT, "| %d | %.0f | %.1f | %.0f | %.0f |%n", z + 1, packs, ess, cost, cost / ess);
        }
    }
}
