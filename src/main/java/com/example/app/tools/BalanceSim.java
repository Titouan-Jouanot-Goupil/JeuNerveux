package com.example.app.tools;

import com.example.app.game.AdventureMode;
import com.example.app.game.AnimalType;
import com.example.app.game.HeroRoster;
import com.example.app.game.Progression;
import com.example.app.game.World;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static com.example.app.game.AnimalType.*;

/**
 * Dev tool: headless brawl simulator used to tune the balance table (AnimalType) at the key checkpoints
 * of an adventure. Each side attacks the other; a target can only be reached by a limited number of
 * attackers at once (melee slots); bosses cleave. Regeneration, potions, abilities, dash and camp upgrades
 * are ignored, so real fights are a bit easier than the numbers here.
 *   java -cp build/classes/java/main com.example.app.tools.BalanceSim
 */
public final class BalanceSim {

    private static final class U {
        String name;
        double hp, maxHp, dmg, atk, cd;
        int slots, busy;
        boolean boss;
        U target;

        boolean alive() {
            return hp > 0;
        }
    }

    private static final Random RND = new Random(1);

    /** Camp upgrade tiers: {Vitality, Strength, Pack Bond, Leadership} ranks (Progression.tierRanks). */
    private static final int[][] TIERS = new int[11][];

    static {
        for (int k = 0; k < TIERS.length; k++) {
            TIERS[k] = com.example.app.game.Progression.tierRanks(k);
        }
    }
    private static int tier;

    private static U animal(AnimalType t, double mul, boolean hero, double heroPower) {
        U u = new U();
        u.name = (hero ? "Hero " : "") + t.displayName;
        double hpMul = mul * (hero ? HeroRoster.HP_MUL * heroPower : 1);
        double dmgMul = mul * (hero ? HeroRoster.DMG_MUL * heroPower : 1);
        u.maxHp = u.hp = t.hp * hpMul;
        u.dmg = t.dmg * dmgMul;
        u.atk = t.atk;
        u.cd = RND.nextDouble() * t.atk;
        u.slots = (int) Math.round(3 + t.size * 3);
        u.boss = t.boss;
        return u;
    }

    private static U shaman(int level) {
        U u = new U();
        u.name = "Shaman";
        u.maxHp = u.hp = AdventureMode.SHAMAN_HP * Math.pow(1 + World.HP_PER_LEVEL, level - 1) * (1 + 0.12 * TIERS[tier][0]);
        u.dmg = AdventureMode.SHAMAN_DMG * Math.pow(1 + World.DMG_PER_LEVEL, level - 1) * (1 + 0.10 * TIERS[tier][1]);
        u.atk = 0.6;
        u.slots = 6;
        return u;
    }

    private static double minionMul(int level) {
        return (1 + World.MINION_PER_LEVEL * (level - 1)) * (1 + 0.08 * TIERS[tier][2]);
    }

    private static double heroPower(int kills) {
        return 1 + 0.25 * (Math.log(1 + kills / 3.0) / Math.log(2));
    }

    /** Returns {seconds, playerSurvivorsRatio, shamanHpRatio, won(1/0)}. */
    private static double[] fight(List<U> player, List<U> enemy) {
        double dt = 0.05, t = 0;
        U shaman = player.isEmpty() ? null : player.getFirst();
        while (t < 180) {
            t += dt;
            step(player, enemy, dt);
            step(enemy, player, dt);
            boolean playerAlive = shaman != null && shaman.alive();
            boolean enemyAlive = enemy.stream().anyMatch(U::alive);
            if (!playerAlive || !enemyAlive) {
                break;
            }
        }
        long alive = player.stream().filter(U::alive).count();
        boolean won = shaman != null && shaman.alive() && enemy.stream().noneMatch(U::alive);
        return new double[]{t, alive / (double) player.size(), shaman == null ? 0 : Math.max(0, shaman.hp) / shaman.maxHp, won ? 1 : 0};
    }

    private static void step(List<U> side, List<U> foes, double dt) {
        for (U f : foes) {
            f.busy = 0;
        }
        for (U u : side) {
            if (u.alive() && u.target != null && u.target.alive()) {
                u.target.busy++;
            }
        }
        for (U u : side) {
            if (!u.alive()) {
                continue;
            }
            if (u.target == null || !u.target.alive()) {
                u.target = null;
                // Prefer targets with a free melee slot
                // The shaman stays behind its army: only targeted when few allies are left
                long guards = foes.stream().filter(f -> f.alive() && !f.name.equals("Shaman")).count();
                List<U> free = new ArrayList<>();
                for (U f : foes) {
                    if (f.alive() && f.busy < f.slots && (guards < 3 || !f.name.equals("Shaman"))) {
                        free.add(f);
                    }
                }
                if (!free.isEmpty()) {
                    u.target = free.get(RND.nextInt(free.size()));
                    u.target.busy++;
                }
            }
            u.cd -= dt;
            if (u.target != null && u.cd <= 0) {
                u.cd = u.atk;
                u.target.hp -= u.dmg;
                if (u.boss) {
                    // Cleave hits two random units fighting next to the target (the shaman stays behind)
                    List<U> near = new ArrayList<>();
                    for (U f : foes) {
                        if (f != u.target && f.alive() && !f.name.equals("Shaman")) {
                            near.add(f);
                        }
                    }
                    for (int k = 0; k < 2 && !near.isEmpty(); k++) {
                        near.remove(RND.nextInt(near.size())).hp -= u.dmg * 0.6;
                    }
                }
            }
        }
    }

    private static List<U> army(int level, AnimalType[] kinds, int count, AnimalType[] heroes, int heroKills) {
        List<U> list = new ArrayList<>();
        list.add(shaman(level));
        for (int i = 0; i < count; i++) {
            list.add(animal(kinds[i % kinds.length], minionMul(level), false, 1));
        }
        for (AnimalType h : heroes) {
            list.add(animal(h, minionMul(level), true, heroPower(heroKills)));
        }
        return list;
    }

    private static double bossMul = 1;

    private static List<U> pack(AnimalType t, int n, AnimalType boss) {
        List<U> list = new ArrayList<>();
        if (boss != null) {
            list.add(animal(boss, bossMul, false, 1));
        }
        for (int i = 0; i < n; i++) {
            list.add(animal(t, 1, false, 1));
        }
        return list;
    }

    /** Win ratio of a fight setup (army size from the game rule, or `count` when >= 0). */
    private static double winRate(int level, int t, int count, AnimalType[] kinds, AnimalType[] heroes, int heroKills,
                                  AnimalType enemy, int n, AnimalType boss, int trials) {
        tier = t;
        int armySize = count >= 0 ? count : Math.min(World.MAX_ARMY, World.BASE_ARMY + level + TIERS[t][3]);
        double wins = 0;
        for (int i = 0; i < trials; i++) {
            wins += fight(army(level, kinds, armySize, heroes, heroKills), pack(enemy, n, boss))[3];
        }
        return wins / trials;
    }

    /** Boss strength factor (hp and damage) at which upgrade tier z+1 wins ~75% of the fights. */
    private static double tune(int level, int z, AnimalType[] kinds, AnimalType[] heroes, AnimalType escort, AnimalType boss) {
        double lo = 0.05, hi = 80;
        for (int it = 0; it < 16; it++) {
            bossMul = Math.sqrt(lo * hi);
            if (winRate(level, z + 1, -1, kinds, heroes, 20, escort, 3, boss, 80) > 0.75) {
                lo = bossMul;
            } else {
                hi = bossMul;
            }
        }
        bossMul = 1;
        return Math.sqrt(lo * hi);
    }

    /** Army size follows the game rule: 3 + level + Leadership (0 = shaman alone). */
    private static void run(String label, int level, int t, int count, AnimalType[] kinds, AnimalType[] heroes, int heroKills,
                            AnimalType enemy, int n, AnimalType boss) {
        tier = t;
        int armySize = count >= 0 ? count : Math.min(World.MAX_ARMY, World.BASE_ARMY + level + TIERS[t][3]);
        label = label + " (T" + t + ", army " + armySize + ")";
        int trials = 200;
        double time = 0, surv = 0, hp = 0, wins = 0;
        for (int i = 0; i < trials; i++) {
            double[] r = fight(army(level, kinds, armySize, heroes, heroKills), pack(enemy, n, boss));
            time += r[0];
            surv += r[1];
            hp += r[2];
            wins += r[3];
        }
        System.out.printf("| %-52s | %3d%% | %5.1f s | %3.0f%% | %3.0f%% |%n", label,
                Math.round(wins / trials * 100), time / trials, surv / trials * 100, hp / trials * 100);
    }

    public static void main(String[] args) {
        boolean tuneMode = args.length > 0 && args[0].equals("tune");
        StringBuilder hpOut = new StringBuilder("BOSS_HP = {"), dmgOut = new StringBuilder("BOSS_DMG = {");
        System.out.println("| Checkpoint | Win | Time | Army alive | Shaman HP |");
        System.out.println("|---|---|---|---|---|");
        AnimalType[] none = {};
        AnimalType[] z0 = AnimalType.ofZone(0).toArray(new AnimalType[0]);
        run("Lv1 alone vs 3 mice", 1, 0, 0, z0, none, 0, MOUSE, 3, null);
        run("Lv1 alone vs 3 rats", 1, 0, 0, z0, none, 0, RAT, 3, null);
        run("Lv3 + zone 1 army vs 4 rats", 3, 0, -1, z0, none, 0, RAT, 4, null);
        for (int z = 0; z < Progression.ZONES; z++) {
            AnimalType[] kinds = AnimalType.ofZone(z).toArray(new AnimalType[0]);
            AnimalType[] prev = z == 0 ? z0 : AnimalType.ofZone(z - 1).toArray(new AnimalType[0]);
            AnimalType[] heroes = new AnimalType[Math.min(5, z == 0 ? 3 : 5)];
            for (int i = 0; i < heroes.length; i++) {
                heroes[i] = prev[i % prev.length];
            }
            int entry = Progression.entryLevel(z);
            AnimalType typical = median(kinds);
            AnimalType boss = AnimalType.bossOfZone(z);
            AnimalType escort = boss.summonType() != null ? boss.summonType() : boss.baseType();
            String zn = "Z" + (z + 1) + " ";
            if (tuneMode) {
                double s = tune(entry + 4, z, kinds, heroes, escort, boss);
                hpOut.append(String.format(java.util.Locale.ROOT, "%.0f, ", AnimalType.BOSS_HP[z] * s));
                dmgOut.append(String.format(java.util.Locale.ROOT, "%.1f, ", AnimalType.BOSS_DMG[z] * s));
                System.out.printf("zone %d: boss x%.2f%n", z + 1, s);
                continue;
            }
            if (z > 0) {
                // Waystone start: entry level, a band of 3 creatures of the previous zone and 5 heroes
                run(zn + "waystone: Lv" + entry + ", band 3 + heroes vs 4 " + typical.id, entry, z, 3, prev, heroes, 20, typical, 4, null);
            }
            run(zn + boss.displayName + ", Lv" + (entry + 4), entry + 4, z, -1, kinds, heroes, 20, escort, 3, boss);
            run(zn + boss.displayName + ", Lv" + (entry + 4), entry + 4, z + 1, -1, kinds, heroes, 20, escort, 3, boss);
        }
        if (tuneMode) {
            System.out.println(hpOut + "}");
            System.out.println(dmgOut + "}");
        } else {
            economy();
        }
    }

    /** Kills needed per zone to gain its 4 levels and to buy its camp tier (main upgrades). */
    private static void economy() {
        System.out.println();
        System.out.println("| Zone | XP / kill | Kills for 4 levels | Essence / kill | Tier cost | Kills for the tier |");
        System.out.println("|---|---|---|---|---|---|");
        com.example.app.game.Upgrade[] main = {com.example.app.game.Upgrade.VITALITY, com.example.app.game.Upgrade.STRENGTH,
                com.example.app.game.Upgrade.PACK_BOND, com.example.app.game.Upgrade.LEADERSHIP};
        for (int z = 0; z < Progression.ZONES; z++) {
            double w = 0, xp = 0, ess = 0;
            for (AnimalType t : AnimalType.ofZone(z)) {
                w += t.weight;
                xp += t.weight * t.xp;
                ess += t.weight * t.essence;
            }
            xp /= w;
            ess /= w;
            int entry = Progression.entryLevel(z);
            double need = 0;
            for (int l = entry; l < entry + Progression.LEVELS_PER_ZONE; l++) {
                need += World.xpToNext(l);
            }
            int[] from = Progression.tierRanks(z), to = Progression.tierRanks(z + 1);
            double cost = 0;
            for (int i = 0; i < main.length; i++) {
                for (int r = from[i]; r < Math.min(to[i], main[i].maxRank); r++) {
                    cost += main[i].cost(r);
                }
            }
            System.out.printf("| %d | %.1f | %.0f | %.1f | %.0f | %.0f |%n", z + 1, xp, need / xp, ess, cost, cost / ess);
        }
    }

    /** The creature of median strength of a zone (pack test). */
    private static AnimalType median(AnimalType[] kinds) {
        AnimalType[] sorted = kinds.clone();
        java.util.Arrays.sort(sorted, java.util.Comparator.comparingDouble(AnimalType::power));
        return sorted[sorted.length / 2];
    }
}
