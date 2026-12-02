package com.example.app.tools;

import com.example.app.game.AnimalType;
import com.example.app.game.HeroRoster;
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
        u.maxHp = u.hp = 120 * Math.pow(1 + World.HP_PER_LEVEL, level - 1);
        u.dmg = 14 * Math.pow(1 + World.DMG_PER_LEVEL, level - 1);
        u.atk = 0.6;
        u.slots = 6;
        return u;
    }

    private static double minionMul(int level) {
        return 1 + World.MINION_PER_LEVEL * (level - 1);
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

    private static List<U> pack(AnimalType t, int n, AnimalType boss) {
        List<U> list = new ArrayList<>();
        if (boss != null) {
            list.add(animal(boss, 1, false, 1));
        }
        for (int i = 0; i < n; i++) {
            list.add(animal(t, 1, false, 1));
        }
        return list;
    }

    private static void run(String label, int level, AnimalType[] kinds, int armySize, AnimalType[] heroes, int heroKills,
                            AnimalType enemy, int n, AnimalType boss) {
        int trials = 200;
        double time = 0, surv = 0, hp = 0, wins = 0;
        for (int i = 0; i < trials; i++) {
            double[] r = fight(army(level, kinds, armySize, heroes, heroKills), pack(enemy, n, boss));
            time += r[0];
            surv += r[1];
            hp += r[2];
            wins += r[3];
        }
        System.out.printf("| %-34s | %3d%% | %5.1f s | %3.0f%% | %3.0f%% |%n", label,
                Math.round(wins / trials * 100), time / trials, surv / trials * 100, hp / trials * 100);
    }

    public static void main(String[] args) {
        AnimalType[] none = {};
        AnimalType[] meadow = {MOUSE, RAT, RABBIT};
        AnimalType[] forest = {CAT, FOX, BOAR};
        AnimalType[] peaks = {DOG, WOLF, DEER, SNAKE};
        AnimalType[] den = {WOLF, BEAR};

        System.out.println("| Checkpoint | Win | Time | Army alive | Shaman HP |");
        System.out.println("|---|---|---|---|---|");
        run("Lv1 alone vs 4 mice", 1, meadow, 0, none, 0, MOUSE, 4, null);
        run("Lv1 alone vs 4 rats", 1, meadow, 0, none, 0, RAT, 4, null);
        run("Lv1 alone vs 3 rabbits", 1, meadow, 0, none, 0, RABBIT, 3, null);
        run("Lv2 + 4 meadow vs 3 rabbits", 2, meadow, 4, none, 0, RABBIT, 3, null);
        run("Lv5 + 11 meadow + 3 heroes vs Rat King", 5, meadow, 11, meadow, 9, RAT, 4, RAT_KING);
        run("Lv4 + 10 meadow vs Rat King (early)", 4, meadow, 10, none, 0, RAT, 4, RAT_KING);
        run("Lv5 + 11 meadow + 3 heroes vs 3 cats", 5, meadow, 11, meadow, 9, CAT, 3, null);
        run("Lv5 + 11 meadow + 3 heroes vs 3 boars", 5, meadow, 11, meadow, 9, BOAR, 3, null);
        run("Lv10 + 16 forest + 5 heroes vs Alpha Fox", 10, forest, 16, new AnimalType[]{RABBIT, RAT, CAT, FOX, BOAR}, 12, FOX, 3, ALPHA_FOX);
        run("Lv8 + 14 forest + 4 heroes vs Alpha Fox (early)", 8, forest, 14, new AnimalType[]{RABBIT, RAT, CAT, FOX}, 8, FOX, 3, ALPHA_FOX);
        run("Lv10 + 16 forest + 5 heroes vs 4 wolves", 10, forest, 16, new AnimalType[]{RABBIT, RAT, CAT, FOX, BOAR}, 12, WOLF, 4, null);
        run("Lv15 + 21 peaks + 5 heroes vs Wolf Alpha", 15, peaks, 21, new AnimalType[]{CAT, FOX, BOAR, DOG, WOLF}, 15, WOLF, 4, WOLF_ALPHA);
        run("Lv12 + 18 peaks + 5 heroes vs Wolf Alpha (early)", 12, peaks, 18, new AnimalType[]{CAT, FOX, BOAR, DOG, WOLF}, 10, WOLF, 4, WOLF_ALPHA);
        run("Lv15 + 21 peaks + 5 heroes vs 2 bears", 15, peaks, 21, new AnimalType[]{CAT, FOX, BOAR, DOG, WOLF}, 15, BEAR, 2, null);
        run("Lv20 + 26 den + 5 heroes vs Great Bear", 20, den, 26, new AnimalType[]{BOAR, DOG, WOLF, DEER, BEAR}, 20, BEAR, 2, GREAT_BEAR);
        run("Lv17 + 23 den + 5 heroes vs Great Bear", 17, den, 23, new AnimalType[]{BOAR, DOG, WOLF, DEER, BEAR}, 12, BEAR, 2, GREAT_BEAR);
    }
}
