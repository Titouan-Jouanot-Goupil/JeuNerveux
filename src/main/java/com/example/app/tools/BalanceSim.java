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
 * Dev tool: headless brawl simulator for the species ladder. The rules it checks (and tunes):
 * <ul>
 *   <li>inside a zone, a full army of the species just below on the ladder (at the expected level and army size)
 *   beats a pack of a species about half of the time; an army two rungs below wins 10% of the time or less;</li>
 *   <li>the army copy of a boss (always tamed when it is defeated) fights like 3 creatures of its zone's strongest
 *   species (log2(3) rungs above), a mini boss's copy like 2 (1 rung above); their heroes start with the copy's stats
 *   and grow with defeats;</li>
 *   <li>a zone boss (with its escort) falls to a full army of the zone's strongest species at most ~65% of the time,
 *   and at most ~85% with its own hero and 3 copies; a mini boss ~80% (at most ~92% with its hero); the wild state
 *   keeps at least 10 times the power of that species (mini bosses 6) and the shaman with its hero alone never beats
 *   it, even after 3000 defeats; wild bosses go for the weakest creature first, and every win kills at least 60% of
 *   the zone's strongest species while the defeats before the hero stay winnable;</li>
 *   <li>a zone's weakest species sits one rung above the zone before: an army of the previous zone's strongest
 *   species wins about 65% with the previous zone boss's hero and the 3 copies tamed on the way, 25% or less
 *   without them;</li>
 *   <li>elites (packs of 1-2) only get their strength correction.</li>
 * </ul>
 * Each side attacks the other; melee attackers need a free slot around their target, ranged ones do not; bosses
 * cleave and enrage; exploders blast and die, splitters split, healers heal, chargers hit hard first, venom adds
 * damage over time. Potions, abilities, summons and dash are left out.
 * <pre>
 *   java -cp build/classes/java/main;build/resources/main com.example.app.tools.BalanceSim        (report)
 *   java -cp build/classes/java/main;build/resources/main com.example.app.tools.BalanceSim tune   (writes pack sizes
 *        and strength corrections into src/main/resources/creatures.csv and prints the boss multipliers)
 *   java ... BalanceSim solo    (the shaman and a boss hero alone against its wild boss, 3 to 3000 defeats)
 *   java ... BalanceSim cost    (every boss fight: win rate and share of the zone's strongest species lost in a win)
 *   java -Dsim.from=0.9 -Dsim.to=1.1 -Dsim.step=1.02 ... BalanceSim probe rat_king   (boss strengths around today's)
 * </pre>
 */
public final class BalanceSim {

    private static final class U {
        AnimalType type;
        String name;
        double hp, maxHp, dmg, atk, cd, healCd;
        int slots, busy;
        boolean boss, shaman, hero, wild, ranged, bomber, healer, splitter, charger, venom, child, charged, enraged;
        /** The Ashborn Phoenix: a flame nova every few seconds and one rebirth at half health. */
        boolean legend, reborn;
        double novaCd = 3;
        U target;

        boolean alive() {
            return hp > 0;
        }
    }

    private static final Random RND = new Random(1);
    /** Wild bosses and mini bosses attack the weakest creature in reach first (World.bossTarget). */
    private static final boolean WEAKEST_FIRST = !"false".equals(System.getProperty("sim.weakestFirst"));
    private static final int TRIALS = 160;
    /** Win rate of an army of the species before (the shaman alone on rung 0), most a weaker army may reach. */
    private static final double TARGET = 0.5, FIRST_TARGET = 0.75, WEAKER_MAX = 0.10;
    /** A zone's weakest species: army of the previous zone's strongest alone, and with the boss hero and army copies. */
    private static final double ENTRY_TARGET = 0.25, ENTRY_HERO_TARGET = 0.65;
    /**
     * Wild bosses and mini bosses: most a full army of the zone's strongest species may win its first defeat, and with
     * the boss's hero and its 3 army copies (beating a gate guard stays a real fight even with its hero).
     */
    private static final double BOSS_TARGET = 0.25, BOSS_HERO_MAX = 0.60, MINI_TARGET = 0.40, MINI_HERO_MAX = 0.75;
    /**
     * The defeats before the hero (army alone, then with 1 and 2 copies) must stay possible: the hero cap and LOSS_MIN
     * never push their win rates below this. Small armies (early zones) gain so much from the hero that both cannot hold
     * there.
     */
    private static final double BOSS_FLOOR = 0.15, MINI_FLOOR = 0.25;
    /**
     * Army copies fight like a tamed species this many rungs above their zone's strongest species: a boss copy is 3 times
     * as strong as that species (log2(3) rungs), a mini boss copy twice.
     */
    private static final double BOSS_COPY_RUNGS = Math.log(3) / Math.log(2), MINI_COPY_RUNGS = 1;
    /**
     * The wild state is at least this many times as strong (power) as the tamed zone's strongest species, whatever the
     * army fights give. Kept at the strength of 3.9 (10 and 6 times health x damage, health and damage each x3.16 and
     * x2.45), written in the power of 4.0.0 (sqrt(health) x damage): 10^0.75 and 6^0.75.
     */
    private static final double BOSS_WILD_MIN = Math.pow(10, 0.75), MINI_WILD_MIN = Math.pow(6, 0.75);
    /** 4.1.0: the wild state is also at least this many times as strong (power) as its own army copy. */
    private static final double BOSS_COPY_MIN = 10, MINI_COPY_MIN = 6;
    /** The shaman and a boss hero alone (no army) win at most this against the wild boss, even after SOLO_KILLS kills. */
    private static final double SOLO_MAX = 0.02;
    /**
     * Every win against a boss or mini boss kills at least this share of the zone's strongest species in the army (with
     * or without its copies and hero), so beating it again means farming that species back.
     */
    private static final double LOSS_MIN = 0.6;
    /**
     * Regular heroes added to the army at a boss and at the next zone's entrance (heroes of the zone's strongest species,
     * just unlocked). 0: like the rest of the ladder, the targets are for an army without heroes. Boss fights of big
     * armies flip from lost to won within about x1.2 of boss strength, so the first defeat (no boss hero) and the
     * fights with the boss hero cannot both be close: the floor keeps the first defeat possible.
     */
    private static final int REGULAR_HEROES = 0, REGULAR_HERO_KILLS = HeroRoster.UNLOCK_KILLS;
    /** Army copies of the boss tamed before its hero is unlocked (one per kill). */
    private static final int COPIES = HeroRoster.SPECIAL_UNLOCK_KILLS;
    /** Creatures per side when measuring a species against reference skirmishers of its rung. */
    private static final int CALIBRATION_GROUP = 16;

    // ------------------------------------------------------------------ UNITS

    private static U animal(AnimalType t, boolean wild, double mul, boolean hero, double heroPower) {
        U u = new U();
        u.type = t;
        u.name = t.id;
        u.wild = wild;
        u.hero = hero;
        double m = mul * (hero ? heroPower : 1);
        u.maxHp = u.hp = (wild ? t.hp : t.tamedHp) * m;
        u.dmg = (wild ? t.dmg : t.tamedDmg) * m;
        u.atk = t.atk;
        u.boss = t.boss;
        u.legend = t.isLegend() && wild;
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
        double size = wild ? t.size : t.tamedSize() * (hero ? HeroRoster.SIZE_MUL : 1);
        u.slots = (int) Math.round(3 + size * 3);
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
            for (U u : enemy) {
                if (u.legend && !u.reborn && !u.alive()) {
                    u.reborn = true;
                    u.hp = u.maxHp * com.example.app.game.Phoenix.REBIRTH_HP;
                    u.enraged = false;
                }
            }
            if (!shaman.alive() || enemy.stream().noneMatch(U::alive)) {
                break;
            }
        }
        if (Boolean.getBoolean("sim.trace") && enemy.stream().anyMatch(u -> u.boss)) {
            U b = enemy.stream().filter(u -> u.boss).findFirst().get();
            System.out.printf(Locale.ROOT, "  %s: %.0f s, boss hp %.0f%%, army alive %d/%d, shaman %s%n", b.name, t, 100 * Math.max(0, b.hp) / b.maxHp,
                    player.stream().filter(U::alive).count(), player.size(), shaman.alive());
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
            if (u.legend) {
                u.novaCd -= dt;
                if (u.novaCd <= 0) {
                    // Flame nova: the nearest creatures (random here) take its damage and the burn that follows
                    u.novaCd = u.enraged ? Behaviors.NOVA_ENRAGED : Behaviors.NOVA_COOLDOWN;
                    List<U> near = others(foes, null);
                    double nova = u.dmg * Behaviors.NOVA_DMG * (1 + Behaviors.BURN_SHARE * Behaviors.BURN_TIME);
                    for (int k = 0; k < Behaviors.NOVA_TARGETS && !near.isEmpty(); k++) {
                        hit(near.remove(RND.nextInt(near.size())), nova, foes);
                    }
                }
            }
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
        if (u.boss && u.wild && WEAKEST_FIRST) {
            // Wild bosses and mini bosses go for the weakest creatures first (lowest health)
            double min = free.stream().mapToDouble(f -> f.maxHp).min().orElse(0);
            free.removeIf(f -> f.maxHp > min * 1.001);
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
     * of reference skirmishers of rung `rung`. Measured with the correction removed (fixWild = fixTamed = 1).
     */
    private static double calibrate(AnimalType t, boolean wild, double rung) {
        double lo = 0.01, hi = 10;
        for (int it = 0; it < 16; it++) {
            double f = Math.sqrt(lo * hi);
            double wins = 0;
            for (int i = 0; i < TRIALS / 2; i++) {
                List<U> species = new ArrayList<>(), refs = new ArrayList<>();
                for (int k = 0; k < CALIBRATION_GROUP; k++) {
                    species.add(animal(t, wild, f, false, 1));
                    refs.add(reference(rung, !wild));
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
     * The species whose army should beat t: the previous regular species of t's zone (about half of the time), or
     * for a zone's weakest one the strongest of the zone before (25% alone, see ENTRY_TARGET).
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

    /** The expected state when species t is met (in its own zone, camp ranks of 20 minutes in the zone before): {level, army size, Vitality rank}. */
    private static int[] expected(AnimalType t) {
        int level = (int) Math.round(Progression.levelAtRung(t.rung));
        return new int[]{level, Progression.expectedArmy(level, t.zone - 1), Progression.tierRanks(t.zone - 1)[0]};
    }

    /**
     * The shaman, `count` creatures (`copies` of them army copies of `special`, the rest `kind`), when `hero` the
     * hero of `special` just unlocked (3 kills), and when heroZone >= 0 the regular heroes a player has deployed by
     * the end of that zone (heroes of its strongest species, see REGULAR_HEROES).
     */
    private static List<U> army(int level, int vitality, AnimalType kind, int count, AnimalType special, int copies, boolean hero,
                                int heroZone) {
        List<U> list = new ArrayList<>();
        list.add(shaman(level, vitality));
        int n = special == null ? count : Math.max(0, count - copies);
        for (int i = 0; i < n && kind != null; i++) {
            list.add(animal(kind, false, 1, false, 1));
        }
        for (int i = 0; special != null && i < copies; i++) {
            list.add(animal(special, false, 1, false, 1));
        }
        if (special != null && hero) {
            list.add(animal(special, false, 1, true, HeroRoster.growth(special, COPIES)));
        }
        if (heroZone >= 0) {
            List<AnimalType> natives = AnimalType.natives(heroZone);
            int n2 = Math.min(natives.size(), REGULAR_HEROES);
            for (int i = 0; i < n2; i++) {
                AnimalType h = natives.get(natives.size() - 1 - i);
                list.add(animal(h, false, 1, true, HeroRoster.growth(h, REGULAR_HERO_KILLS)));
            }
        }
        return list;
    }

    private static List<U> pack(AnimalType t, int min, int max, AnimalType boss, double bossMul) {
        List<U> list = new ArrayList<>();
        if (boss != null) {
            list.add(animal(boss, true, bossMul, false, 1));
        }
        int n = t == null ? 0 : min + RND.nextInt(max - min + 1);
        for (int i = 0; i < n; i++) {
            list.add(animal(t, true, 1, false, 1));
        }
        return list;
    }

    /** Win ratio of an army of `count` x `kind` (+ shaman) against packs of min..max x `enemy` (+ boss). */
    private static double winRate(int level, int vitality, AnimalType kind, int count, AnimalType enemy, int min, int max,
                                  AnimalType boss, double bossMul, int trials) {
        return winRate(level, vitality, kind, count, null, 0, false, -1, enemy, min, max, boss, bossMul, trials);
    }

    /** Same, the army with copies of `special`, maybe its hero, and the regular heroes of heroZone (see {@link #army}). */
    private static double winRate(int level, int vitality, AnimalType kind, int count, AnimalType special, int copies, boolean hero,
                                  int heroZone, AnimalType enemy, int min, int max, AnimalType boss, double bossMul, int trials) {
        double wins = 0;
        for (int i = 0; i < trials; i++) {
            // At a boss the army is anywhere between 80% and 100% of the expected size (Leadership, losses on the way):
            // fights this big are nearly all-or-nothing otherwise
            int n = boss == null ? count : count - RND.nextInt(Math.max(1, count / 5) + 1);
            wins += fight(army(level, vitality, kind, n, special, copies, hero, heroZone), pack(enemy, min, max, boss, bossMul))[3];
        }
        return wins / trials;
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
        while (hi < 120 && win.at(hi, hi, TRIALS / 2) >= target) {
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
     * Pack size range of a regular species t (not a zone's weakest, see {@link #tuneEntryPack}): an army of the
     * species before wins ~50% (the shaman alone ~75% on rung 0), an army two rungs below 10% or less.
     */
    private static int[] tunePack(AnimalType t) {
        int[] e = expected(t);
        AnimalType prev = before(t);
        int count = prev == null ? 0 : e[1];
        double target = prev == null ? FIRST_TARGET : TARGET;
        if (prev == null) {
            // The first species (the shaman alone): the biggest packs he still beats FIRST_TARGET of the time (the win rate
            // falls off a cliff from one creature to the next, so an average around the target would be a coin flip)
            int[] ok = {1, 1};
            for (int a = 1; a <= 12; a++) {
                if (winRate(e[0], e[2], null, 0, t, a, a + 1, null, 1, TRIALS) < target) {
                    break;
                }
                ok = new int[]{a, a + 1};
            }
            return ok;
        }
        int[] best = searchPack((a, b, n) -> winRate(e[0], e[2], prev, count, t, a, b, null, 1, n), target);
        // A weaker army (two rungs below) must stay at 10% or less: grow the pack while the species before keeps a fair chance
        AnimalType prev2 = before(prev);
        if (prev2 != null) {
            for (int guard = 0; guard < 40; guard++) {
                if (winRate(e[0], e[2], prev2, count, t, best[0], best[1], null, 1, TRIALS) <= WEAKER_MAX) {
                    break;
                }
                int step = Math.max(1, best[0] / 10);
                int[] next = {best[0] + step, best[1] + step};
                if (winRate(e[0], e[2], prev, count, t, next[0], next[1], null, 1, TRIALS) < target - 0.12) {
                    break;
                }
                best = next;
            }
        }
        return best;
    }

    /**
     * Pack size range of a zone's weakest species (zones 2-10): an army of the previous zone's strongest species
     * with the previous boss's hero and its 3 army copies wins ENTRY_HERO_TARGET; the pack then grows while the army
     * alone (no copies, no hero) still wins more than ENTRY_TARGET.
     */
    private static int[] tuneEntryPack(AnimalType t) {
        int[] e = expected(t);
        AnimalType prev = before(t), boss = AnimalType.bossOfZone(t.zone - 1);
        PackWin withHero = (a, b, n) -> winRate(e[0], e[2], prev, e[1], boss, COPIES, true, t.zone - 1, t, a, b, null, 1, n);
        int[] best = searchPack(withHero, ENTRY_HERO_TARGET);
        for (int guard = 0; guard < 40; guard++) {
            if (winRate(e[0], e[2], prev, e[1], null, 0, false, t.zone - 1, t, best[0], best[1], null, 1, TRIALS) <= ENTRY_TARGET) {
                break;
            }
            int step = Math.max(1, best[0] / 10);
            int[] next = {best[0] + step, best[1] + step};
            if (withHero.at(next[0], next[1], TRIALS) < ENTRY_HERO_TARGET - 0.12) {
                break;
            }
            best = next;
        }
        return best;
    }

    /**
     * Strength factor (hp and damage of the wild state only) of a boss or mini boss, for a full army of its zone's
     * strongest species. Boss fights flip from won to lost within a few percent of boss strength, so the tuning aims at
     * the middle of each window, with the same random draws at every strength it tries:
     * <ol>
     *   <li>the first defeat is won about halfway between `floor` and `alone` (bosses 50%, mini bosses 65%);</li>
     *   <li>weaker while a defeat before the hero (army alone, with 1 or 2 copies) is won `floor` or less, as long as
     *   the first one stays at most `alone`;</li>
     *   <li>stronger while the army wins more than `withHero` with the boss's hero and 3 copies, or a win kills less
     *   than LOSS_MIN of the zone's strongest species, as long as the defeats before the hero stay above `floor`.</li>
     * </ol>
     * In any case the wild state keeps `minRatio` times the power of the tamed zone's strongest species and `copyRatio` times
     * the power of its own army copy, and the shaman
     * with the boss's hero alone (after the most SOLO_KILLS kills) wins at most SOLO_MAX.
     */
    private static double tuneGuard(AnimalType boss, double alone, double withHero, double floor, double minRatio, double copyRatio) {
        AnimalType top = AnimalType.strongestOf(boss.zone);
        // power grows with the factor to the power 1.5 (sqrt(health) x damage)
        double minMul = Progression.statMulOfPower(Math.max(minRatio * power(top, "tamed", 0), copyRatio * power(boss, "tamed", 0)) / power(boss, "wild", 0));
        double mid = (alone + floor) / 2;
        double lo = 0.02, hi = 200;
        for (int it = 0; it < 14; it++) {
            double mul = Math.sqrt(lo * hi);
            if (mul < minMul || costs(boss, mul, TRIALS, 1)[0][0] > mid || soloWin(boss, SOLO_KILLS[SOLO_KILLS.length - 1], mul, TRIALS) > SOLO_MAX) {
                lo = mul;
            } else {
                hi = mul;
            }
        }
        double mul = hi;
        for (int i = 0; i < 30; i++) {
            double[][] c = costs(boss, mul, 2 * TRIALS, 3);
            double next = mul / 1.01;
            if (preHero(c) > floor || next < minMul || costs(boss, next, 2 * TRIALS, 1)[0][0] > alone
                    || soloWin(boss, SOLO_KILLS[SOLO_KILLS.length - 1], next, TRIALS) > SOLO_MAX) {
                break;
            }
            mul = next;
        }
        for (int i = 0; i < 30; i++) {
            double[][] c = costs(boss, mul, 2 * TRIALS, 4);
            double lost = Math.min(Math.min(c[0][2], c[1][2]), Math.min(c[2][2], c[3][2]));
            if (c[3][0] <= withHero && lost >= LOSS_MIN || preHero(costs(boss, mul * 1.01, 2 * TRIALS, 3)) <= floor) {
                break;
            }
            mul *= 1.01;
        }
        return mul;
    }

    /**
     * { #bossCost} of the first `setups` fights at a boss (army alone, with 1 copy, with 2 copies, with 3 copies and
     * the hero), each with the same random draws whatever the boss strength.
     */
    private static double[][] costs(AnimalType boss, double mul, int trials, int setups) {
        double[][] c = new double[setups][];
        for (int k = 0; k < setups; k++) {
            RND.setSeed(1000L + k);
            c[k] = bossCost(boss, k, k == COPIES, mul, trials);
        }
        return c;
    }

    /** Lowest win ratio of the defeats before the hero (the first 3 setups of { #costs}). */
    private static double preHero(double[][] c) {
        return Math.min(c[0][0], Math.min(c[1][0], c[2][0]));
    }

    /** Army copy correction (fix_tamed) of a boss or mini boss: it fights like a tamed species of rung `rung`. */
    private static void calibrateCopy(AnimalType boss, double rung) {
        boss.fixTamed = 1;
        AnimalType.layout();
        boss.fixTamed = round3(calibrate(boss, false, rung));
        AnimalType.layout();
    }

    private static AnimalType escort(AnimalType boss) {
        return boss.summonType() != null ? boss.summonType() : boss.baseType();
    }

    /** The expected state at a zone boss (end of the zone, camp ranks of 20 minutes in that zone): {level, army size, Vitality rank}. */
    private static int[] bossFight(int z) {
        int level = Progression.entryLevel(z + 1);
        return new int[]{level, Progression.expectedArmy(level, z), Progression.tierRanks(z)[0]};
    }

    /** Power (sqrt(health) x damage per second) of a species' wild state, army copy, or hero after `kills` kills. */
    private static double power(AnimalType t, String state, int kills) {
        return switch (state) {
            case "wild" -> Progression.power(t.hp, t.dmg / t.atk);
            case "tamed" -> Progression.power(t.tamedHp, t.tamedDmg / t.atk);
            default -> Progression.power(t.tamedHp, t.tamedDmg / t.atk) * Progression.powerOfStatMul(HeroRoster.growth(t, kills));
        };
    }

    // ------------------------------------------------------------------ MAIN

    public static void main(String[] args) throws Exception {
        if (args.length > 1 && args[0].equals("probe")) {
            probe(args[1]);
            return;
        }
        if (args.length > 0 && args[0].equals("camp")) {
            campTable();
            shamanTable();
            return;
        }
        if (args.length > 0 && args[0].equals("gold")) {
            gold();
            return;
        }
        if (args.length > 0 && args[0].equals("solo")) {
            solo();
            return;
        }
        if (args.length > 0 && args[0].equals("phoenix")) {
            phoenix();
            return;
        }
        if (args.length > 0 && args[0].equals("cost")) {
            cost();
            return;
        }
        if (args.length > 0 && args[0].equals("tune")) {
            tune();
        }
        report();
    }

    /** Kill counts at which a lone boss hero is matched against its wild boss. */
    private static final int[] SOLO_KILLS = {3, 30, 300, 3000};

    /** The shaman and one boss hero alone (no army) against the wild boss and its escort, per kill count. */
    private static void solo() {
        StringBuilder head = new StringBuilder("| Zone | Boss / mini boss |"), line = new StringBuilder("|---|---|");
        for (int k : SOLO_KILLS) {
            head.append(" Hero ").append(k).append(" kills |");
            line.append("---|");
        }
        System.out.println(head);
        System.out.println(line);
        for (int z = 0; z < Progression.ZONES; z++) {
            List<AnimalType> guards = new ArrayList<>(AnimalType.miniBossesOf(z));
            guards.add(AnimalType.bossOfZone(z));
            int[] e = bossFight(z);
            for (AnimalType boss : guards) {
                StringBuilder row = new StringBuilder(String.format(Locale.ROOT, "| %d | %s%s |", z + 1, boss.displayName,
                        boss.isMiniBoss() ? " (mini)" : ""));
                for (int k : SOLO_KILLS) {
                    row.append(' ').append(pct(soloWin(boss, k, 1, TRIALS))).append(" |");
                }
                System.out.println(row);
            }
        }
    }

    /**
     * At a boss or mini boss (x bossMul), a full army of its zone's strongest species with `copies` army copies and
     * maybe its hero: {win ratio, share of the army's creatures killed in the fights won (the shaman and heroes not
     * counted)}.
     */
    private static double[] bossCost(AnimalType boss, int copies, boolean hero, double bossMul, int trials) {
        int z = boss.zone;
        int[] e = bossFight(z);
        AnimalType top = AnimalType.strongestOf(z);
        double wins = 0, lost = 0, lostTop = 0;
        for (int i = 0; i < trials; i++) {
            int n = e[1] - RND.nextInt(Math.max(1, e[1] / 5) + 1);
            List<U> army = army(e[0], e[2], top, n, copies > 0 || hero ? boss : null, copies, hero, z);
            List<U> creatures = army.stream().filter(u -> !u.shaman && !u.hero).toList();
            List<U> tops = creatures.stream().filter(u -> u.type == top).toList();
            double[] r = fight(army, pack(escort(boss), 3, 3, boss, bossMul));
            if (r[3] > 0) {
                wins++;
                lost += creatures.stream().filter(u -> !u.alive()).count() / (double) creatures.size();
                lostTop += tops.stream().filter(u -> !u.alive()).count() / (double) tops.size();
            }
        }
        return new double[]{wins / trials, wins > 0 ? lost / wins : 1, wins > 0 ? lostTop / wins : 1};
    }

    /** Cost of each boss and mini boss fight: win ratio and creatures lost in a win, from the first defeat to the 4th. */
    private static void cost() {
        System.out.println("| Zone | Boss / mini boss | 1st defeat: win, army lost | 2nd (1 copy) | 3rd (2 copies) | 4th+ (3 copies and its hero) |");
        System.out.println("|---|---|---|---|---|---|");
        for (int z = 0; z < Progression.ZONES; z++) {
            List<AnimalType> guards = new ArrayList<>(AnimalType.miniBossesOf(z));
            guards.add(AnimalType.bossOfZone(z));
            for (AnimalType boss : guards) {
                StringBuilder row = new StringBuilder(String.format(Locale.ROOT, "| %d | %s%s |", z + 1, boss.displayName,
                        boss.isMiniBoss() ? " (mini)" : ""));
                for (int c = 0; c <= COPIES; c++) {
                    double[] r = bossCost(boss, c, c == COPIES, 1, TRIALS);
                    row.append(' ').append(pct(r[0])).append(", lost ").append(pct(r[1])).append(" (").append(AnimalType.strongestOf(z).displayName)
                            .append(" ").append(pct(r[2])).append(") |");
                }
                System.out.println(row);
            }
        }
    }

    /**
     * The Ashborn Phoenix against the Ember Dragon: the army of the dragon's zone (its level, the strongest species)
     * whose size beats the dragon and its escort about BOSS_TARGET of the time, against the phoenix (no escort, its
     * nova and its rebirth). The phoenix should stay at most about PHOENIX_MAX.
     */
    private static void phoenix() {
        AnimalType dragon = AnimalType.bossOfZone(Progression.ZONES - 1), phx = AnimalType.byId(com.example.app.game.Phoenix.ID);
        int[] e = bossFight(dragon.zone);
        AnimalType top = AnimalType.strongestOf(dragon.zone);
        int best = -1;
        double bestRate = 0;
        for (int n = 1; n <= 200; n++) {
            double r = vsBoss(e, top, n, dragon, TRIALS);
            if (r >= BOSS_TARGET) {
                best = n;
                bestRate = r;
                break;
            }
        }
        if (best < 0) {
            System.out.println("No army of " + top.displayName + " up to 200 beats the dragon " + pct(BOSS_TARGET));
            return;
        }
        double pm = Double.parseDouble(System.getProperty("sim.phoenixMul", "1"));
        double rp = vsBoss(e, top, best, phx, pm, TRIALS);
        double more = 0;
        for (int i = 0; i < TRIALS; i++) {
            more += fight(army(e[0], e[2], top, best, dragon, COPIES, true, -1), pack(null, 0, 0, phx, pm))[3] / TRIALS;
        }
        // Late game without gear: the dragon's 3 copies and its hero after 30 defeats, and 5 heroes of zone 10 (30 kills each)
        double late = 0;
        for (int i = 0; i < TRIALS; i++) {
            List<U> a = army(e[0], e[2], top, best, null, 0, false, -1);
            for (int k = 0; k < COPIES; k++) {
                a.add(animal(dragon, false, 1, false, 1));
            }
            a.add(animal(dragon, false, 1, true, HeroRoster.growth(dragon, LATE_KILLS)));
            List<AnimalType> natives = AnimalType.natives(dragon.zone);
            for (int k = 0; k < 5 && k < natives.size(); k++) {
                AnimalType h = natives.get(natives.size() - 1 - k);
                a.add(animal(h, false, 1, true, HeroRoster.growth(h, LATE_KILLS)));
            }
            late += fight(a, pack(null, 0, 0, phx, pm))[3] / TRIALS;
        }
        // Late game: the same, with War Paint and Bark Hide at their last rank (gear is a pure bonus)
        double geared = 0;
        double gearHp = 1 + 0.08 * com.example.app.game.Item.BARK_HIDE.max, gearDmg = 1 + 0.08 * com.example.app.game.Item.WAR_PAINT.max;
        for (int i = 0; i < TRIALS; i++) {
            List<U> a = army(e[0], e[2], top, best, dragon, COPIES, true, -1);
            for (U u : a) {
                if (!u.shaman) {
                    u.maxHp *= gearHp;
                    u.hp = u.maxHp;
                    u.dmg *= gearDmg;
                }
            }
            geared += fight(a, pack(null, 0, 0, phx, pm))[3] / TRIALS;
        }
        System.out.println("| Wild power vs the dragon | Army (level, " + top.displayName + ") | vs Ember Dragon | vs Ashborn Phoenix | Same army with the dragon's 3 copies and hero vs the phoenix | The same with War Paint and Bark Hide 5 | Late game, no gear: the dragon's copies, its hero and 5 zone 10 heroes after " + LATE_KILLS + " kills |");
        System.out.println("|---|---|---|---|---|---|---|");
        System.out.printf(Locale.ROOT, "| x%.2f (x%.2f with its rebirth) | %d, %d | %s | %s (target at most %s) | %s | %s | %s |%n",
                power(phx, "wild", 0) / power(dragon, "wild", 0), power(phx, "wild", 0) * Math.sqrt(1 + com.example.app.game.Phoenix.REBIRTH_HP) / power(dragon, "wild", 0),
                e[0], best, pct(bestRate), pct(rp), pct(PHOENIX_MAX), pct(more), pct(geared), pct(late));
        if (Boolean.getBoolean("sim.scan")) {
            for (double m = 1; m > 0.2; m -= 0.05) {
                double h = 0;
                for (int i = 0; i < 80; i++) {
                    h += fight(army(e[0], e[2], top, best, dragon, COPIES, true, -1), pack(null, 0, 0, phx, m))[3] / 80;
                }
                double gq = 0;
                for (int i = 0; i < 80; i++) {
                    List<U> a = army(e[0], e[2], top, best, dragon, COPIES, true, -1);
                    for (U u : a) {
                        if (!u.shaman) {
                            u.maxHp *= gearHp;
                            u.hp = u.maxHp;
                            u.dmg *= gearDmg;
                        }
                    }
                    gq += fight(a, pack(null, 0, 0, phx, m))[3] / 80;
                }
                System.out.printf(Locale.ROOT, "x%.2f: army %d %s, with the dragon's copies and hero %s, and gear %s%n", m, best, pct(vsBoss(e, top, best, phx, m, 80)), pct(h), pct(gq));
            }
        }
    }

    /** Kills of each hero in the late-game setup of the phoenix check. */
    private static final int LATE_KILLS = 30;

    /** Most the army that beats the Ember Dragon BOSS_TARGET of the time may win against the Ashborn Phoenix. */
    private static final double PHOENIX_MAX = 0.35;

    private static double vsBoss(int[] e, AnimalType top, int n, AnimalType boss, int trials) {
        return vsBoss(e, top, n, boss, 1, trials);
    }

    private static double vsBoss(int[] e, AnimalType top, int n, AnimalType boss, double mul, int trials) {
        double wins = 0;
        for (int i = 0; i < trials; i++) {
            AnimalType esc = boss.isLegend() ? null : escort(boss);
            wins += fight(army(e[0], e[2], top, n, null, 0, false, -1), pack(esc, 3, 3, boss, mul))[3];
        }
        return wins / trials;
    }

    /** Win ratio of the shaman and the hero of `boss` after `kills` kills, alone, against the wild boss (x bossMul). */
    private static double soloWin(AnimalType boss, int kills, double bossMul, int trials) {
        int[] e = bossFight(boss.zone);
        double wins = 0;
        for (int i = 0; i < trials; i++) {
            List<U> me = new ArrayList<>();
            me.add(shaman(e[0], e[2]));
            me.add(animal(boss, false, 1, true, HeroRoster.growth(boss, kills)));
            wins += fight(me, pack(escort(boss), 3, 3, boss, bossMul))[3];
        }
        return wins / trials;
    }

    /** Win rates of one setup over a range of pack sizes (species id) or boss strengths (boss id). */
    private static void probe(String id) {
        AnimalType t = AnimalType.byId(id);
        if (t.boss) {
            int z = t.zone;
            int[] e = bossFight(z);
            // 1st defeat: the army alone; 2nd and 3rd: 1 and 2 army copies of the boss in it; 4th: 3 copies and the hero
            AnimalType top = AnimalType.strongestOf(z);
            double from = Double.parseDouble(System.getProperty("sim.from", "0.6"));
            double to = Double.parseDouble(System.getProperty("sim.to", "2.2"));
            double step = Double.parseDouble(System.getProperty("sim.step", "1.12"));
            for (double mul = from; mul <= to; mul *= step) {
                StringBuilder row = new StringBuilder(String.format(Locale.ROOT, "boss x%.3f:", mul));
                String[] names = {"1st", "2nd", "3rd", "with its hero"};
                for (int c = 0; c <= COPIES; c++) {
                    double[] r = bossCost(t, c, c == COPIES, mul, 300);
                    row.append(String.format(Locale.ROOT, " %s %s (%s lost)", names[c], pct(r[0]), pct(r[2])));
                }
                System.out.println(row);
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
        List<AnimalType> elites = AnimalType.elites();
        List<AnimalType> calibrated = new ArrayList<>(ladder);
        calibrated.addAll(elites);
        List<AnimalType> minis = new ArrayList<>(), bosses = new ArrayList<>();
        for (int z = 0; z < Progression.ZONES; z++) {
            minis.addAll(AnimalType.miniBossesOf(z));
            bosses.add(AnimalType.bossOfZone(z));
        }
        StringBuilder csvLog = new StringBuilder();
        // 1. Strength corrections: every regular species and elite fights like a plain skirmisher of its rung (wild
        // and tamed)
        for (AnimalType t : calibrated) {
            t.fixWild = 1;
            t.fixTamed = 1;
        }
        for (AnimalType t : minis) {
            t.fixWild = 1;
        }
        for (AnimalType t : bosses) {
            t.fixWild = 1;
        }
        AnimalType.layout();
        double[][] fix = new double[calibrated.size()][];
        for (int i = 0; i < calibrated.size(); i++) {
            AnimalType t = calibrated.get(i);
            fix[i] = new double[]{round3(calibrate(t, true, t.rung)), round3(calibrate(t, false, t.rung))};
        }
        for (int i = 0; i < calibrated.size(); i++) {
            calibrated.get(i).fixWild = fix[i][0];
            calibrated.get(i).fixTamed = fix[i][1];
            csvLog.append(String.format(Locale.ROOT, "%-18s fix wild %.3f tamed %.3f%n", calibrated.get(i).id, fix[i][0], fix[i][1]));
        }
        AnimalType.layout();
        // 2. Pack sizes inside the zones: an army of the species before wins about half of the time
        for (AnimalType t : ladder) {
            if (isEntry(t)) {
                continue;
            }
            int[] r = tunePack(t);
            t.packMin = r[0];
            t.packMax = r[1];
            csvLog.append(String.format(Locale.ROOT, "%-18s rung %5.1f  pack %d-%d%n", t.id, t.rung, r[0], r[1]));
        }
        for (AnimalType t : elites) {
            t.packMin = 1;
            t.packMax = 2;
        }
        System.out.print(csvLog);
        AnimalType.layout();     // rewards per creature follow the new pack sizes

        // 3. Zone bosses: the army copy fights like a species 3 times as strong as the zone's strongest (log2(3) rungs above); the wild boss is
        // as strong as needed for the strongest species' army to win at most BOSS_TARGET alone and BOSS_HERO_MAX with
        // the boss's hero and 3 copies. The wild factor goes into BOSS_HP / BOSS_DMG, the copy stays where it is.
        StringBuilder hp = new StringBuilder("BOSS_HP = {"), dmg = new StringBuilder("BOSS_DMG = {");
        for (int z = 0; z < Progression.ZONES; z++) {
            AnimalType boss = bosses.get(z);
            calibrateCopy(boss, Progression.topRung(z) + BOSS_COPY_RUNGS);
            double s = tuneGuard(boss, BOSS_TARGET, BOSS_HERO_MAX, BOSS_FLOOR, BOSS_WILD_MIN, BOSS_COPY_MIN);
            AnimalType.BOSS_HP[z] = round3(AnimalType.BOSS_HP[z] * s);
            AnimalType.BOSS_DMG[z] = round3(AnimalType.BOSS_DMG[z] * s);
            boss.fixTamed = round3(boss.fixTamed / s);
            AnimalType.layout();
            hp.append(z > 0 ? ", " : "").append(fmt(AnimalType.BOSS_HP[z]));
            dmg.append(z > 0 ? ", " : "").append(fmt(AnimalType.BOSS_DMG[z]));
            System.out.printf(Locale.ROOT, "%-18s wild x%.3f, army copy fix %.4f%n", boss.id, s, boss.fixTamed);
        }
        // 4. Mini bosses (after the bosses: their stats are a share of BOSS_HP / BOSS_DMG): the army copy fights like a
        // species 1 rung above the zone's strongest, the wild one MINI_TARGET alone and MINI_HERO_MAX with its hero
        for (AnimalType t : minis) {
            calibrateCopy(t, Progression.topRung(t.zone) + MINI_COPY_RUNGS);
            double s = tuneGuard(t, MINI_TARGET, MINI_HERO_MAX, MINI_FLOOR, MINI_WILD_MIN, MINI_COPY_MIN);
            t.fixWild = round3(t.fixWild * s);
            AnimalType.layout();
            System.out.printf(Locale.ROOT, "%-18s fix wild %.3f, army copy fix %.4f%n", t.id, t.fixWild, t.fixTamed);
        }
        // 5. A zone's weakest species: the previous boss's hero and copies make the step into the zone
        for (AnimalType t : ladder) {
            if (!isEntry(t)) {
                continue;
            }
            int[] r = tuneEntryPack(t);
            t.packMin = r[0];
            t.packMax = r[1];
            System.out.printf(Locale.ROOT, "%-18s rung %5.1f  pack %d-%d (zone entrance)%n", t.id, t.rung, r[0], r[1]);
        }
        AnimalType.layout();

        List<AnimalType> all = new ArrayList<>(calibrated);
        all.addAll(minis);
        all.addAll(bosses);
        writePacks(all);
        System.out.println(hp + "};");
        System.out.println(dmg + "};");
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
                line = "id,name,zones,role,behavior,body,size,main,light,dark,accent,features,aggressive,pack,weight,base,summon,tint,fix_wild,fix_tamed,kind";
            } else if (!line.startsWith("#") && f.length > 14) {
                for (AnimalType t : species) {
                    if (t.id.equals(f[0].trim())) {
                        String[] g = java.util.Arrays.copyOf(f, Math.max(f.length, 20));
                        for (int k = 0; k < g.length; k++) {
                            g[k] = g[k] == null ? "" : g[k];
                        }
                        g[13] = t.packMin + "-" + t.packMax;
                        g[18] = fmt(t.fixWild);
                        g[19] = fmt(t.fixTamed);
                        line = String.join(",", g);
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
        System.out.println("| Rung | Elite | Zone | HP | Damage | Tamed HP | Tamed damage |");
        System.out.println("|---|---|---|---|---|---|---|");
        for (AnimalType t : AnimalType.elites()) {
            System.out.printf(Locale.ROOT, "| %.1f | %s | %d | %s | %s | %s | %s |%n", t.rung, t.displayName, t.zone + 1,
                    com.example.app.ui.Gui.num(t.hp), com.example.app.ui.Gui.num(t.dmg),
                    com.example.app.ui.Gui.num(t.tamedHp), com.example.app.ui.Gui.num(t.tamedDmg));
        }

        System.out.println();
        System.out.println("| Zone | Next zone's weakest | Army of the zone's strongest alone | + 3 boss copies | + 3 copies and the boss hero |");
        System.out.println("|---|---|---|---|---|");
        for (int z = 0; z < Progression.ZONES - 1; z++) {
            AnimalType boss = AnimalType.bossOfZone(z), top = AnimalType.strongestOf(z), next = AnimalType.weakestOf(z + 1);
            int[] e = expected(next);
            System.out.printf(Locale.ROOT, "| %d | %s | %s | %s | %s |%n", z + 1, next.displayName,
                    pct(winRate(e[0], e[2], top, e[1], null, 0, false, z, next, next.packMin, next.packMax, null, 1, TRIALS)),
                    pct(winRate(e[0], e[2], top, e[1], boss, COPIES, false, z, next, next.packMin, next.packMax, null, 1, TRIALS)),
                    pct(winRate(e[0], e[2], top, e[1], boss, COPIES, true, z, next, next.packMin, next.packMax, null, 1, TRIALS)));
        }

        System.out.println();
        System.out.println("| Zone | Boss / mini boss | Level | Army | Strongest species army | One Leadership rank less | With its hero and 3 copies | Second strongest army | Wild vs strongest | Copy vs strongest | Wild vs copy | Lone hero, " + SOLO_KILLS[SOLO_KILLS.length - 1] + " kills |");
        System.out.println("|---|---|---|---|---|---|---|---|---|---|---|---|");
        for (int z = 0; z < Progression.ZONES; z++) {
            List<AnimalType> guards = new ArrayList<>(AnimalType.miniBossesOf(z));
            guards.add(AnimalType.bossOfZone(z));
            List<AnimalType> natives = AnimalType.natives(z);
            AnimalType top = natives.getLast(), second = natives.get(natives.size() - 2);
            int[] e = bossFight(z);
            for (AnimalType boss : guards) {
                double w1 = winRate(e[0], e[2], top, e[1], null, 0, false, z, escort(boss), 3, 3, boss, 1, TRIALS);
                double wl = winRate(e[0], e[2], top, e[1] - 1, null, 0, false, z, escort(boss), 3, 3, boss, 1, TRIALS);
                double wh = winRate(e[0], e[2], top, e[1], boss, COPIES, true, z, escort(boss), 3, 3, boss, 1, TRIALS);
                double w2 = winRate(e[0], e[2], second, e[1], null, 0, false, z, escort(boss), 3, 3, boss, 1, TRIALS);
                double strongest = power(top, "tamed", 0);
                System.out.printf(Locale.ROOT, "| %d | %s%s | %d | %d | %s %s | %s | %s | %s %s | x%s | x%.1f | x%.1f | %s |%n", z + 1, boss.displayName,
                        boss.isMiniBoss() ? " (mini)" : "", e[0], e[1], top.displayName, pct(w1), pct(wl), pct(wh), second.displayName, pct(w2),
                        com.example.app.ui.Gui.num(power(boss, "wild", 0) / strongest), power(boss, "tamed", 0) / strongest, power(boss, "wild", 0) / power(boss, "tamed", 0),
                        pct(soloWin(boss, SOLO_KILLS[SOLO_KILLS.length - 1], 1, TRIALS)));
            }
        }
        System.out.println();
        cost();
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
            System.out.printf(Locale.ROOT, "| %d | %s | %s | %s |%n", level, com.example.app.ui.Gui.num(hp), hitsOf(level, hp), hitsOf(level + 1, hp));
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
     * item's price per rank in minutes of zone 1 income (consumables) or of the zone the price is set on (gear).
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
    }
}
