package com.example.app.game;

import com.example.app.core.TextStyle;
import com.example.app.core.Rgb;

/**
 * Hero animals. Killing UNLOCK_KILLS animals of a regular species (SPECIAL_UNLOCK_KILLS for elites, mini bosses
 * and bosses) unlocks its hero: it starts at level 0 with the tamed stats of its species, does not count in the army
 * cap and levels up with further kills of that species, quickly at first: x3 at level 10, x9 at level 100, its last (see {@link #levelOf}
 * and {@link #strength}).
 * At most MAX_DEPLOYED heroes fight at the same time; a dead hero comes back after RESPAWN seconds.
 */
public class HeroRoster {

    public static final int MAX_DEPLOYED = 5;
    public static final int UNLOCK_KILLS = 8;
    /** Elites, mini bosses and bosses: hero after 3 kills. */
    public static final int SPECIAL_UNLOCK_KILLS = 3;
    public static final double RESPAWN = 30;

    /**
     * Hero levels (4.20.43, the user, #40: "now i want 100 levels to reach x9 power, have to kill 10 000 species to reach level
     * 100"; 20 levels and 694 kills before): level 0 when unlocked, each level adds strength (+8% of the tamed strength until 4.20.59)
     * (Progression.power, as for the species). 4.20.46 (the user: "the number of creatures required killed to increase a level
     * should be the same for every level : 100 kill to unlock one level"; each level asked for 7% more kills before): a level every
     * KILLS_PER_LEVEL kills of the species, counted from the first one. Elites, mini bosses and bosses: 38, so 3 800 for the last
     * level (the user chose 3 750 in 4.20.43, 37.5 a level).
     * 4.20.59 (the user: "i want the hero leveling up to be a little quicker at the start: still 10 000 kill for max level, the
     * amount required per level should increase like a logarithme"): level n takes kills in proportion to ln(1 + n), scaled so
     * that level 100 still takes MAX_KILLS in all (SPECIAL_MAX_KILLS for elites, mini bosses and bosses): 19 kills for level 1,
     * 65 for level 10, 107 for level 50, 125 for level 100; level 10 after 475 kills (1 000 before), level 50 after 4 138 (5 000).
     * 4.20.60 (the user: "it should be faster to reach x3 power for a heroe, like only 500 kills needed, still 10 000 to reach x9
     * power"): each level is worth less than the one before, see strength: x3 at level 10 (475 kills), x9 at level 100 (10 000).
     */
    public static final int MAX_LEVEL = 100;
    /** Kills of its species for level 100 in all: regular species, then elites, mini bosses and bosses. */
    public static final int MAX_KILLS = 10_000, SPECIAL_MAX_KILLS = 3_800;
    public static final double MAX_STRENGTH = 9;
    /** Strength by level grows like ln(1 + level / STRENGTH_SCALE): 15 puts x3.0 at level 10, the level 500 kills give (4.20.60). */
    public static final double STRENGTH_SCALE = 15;
    /** Kills of its species a hero needs for each level 0..MAX_LEVEL, counted from the first one (4.20.59). */
    private static final int[] LEVEL_KILLS = levelKills(MAX_KILLS), SPECIAL_LEVEL_KILLS = levelKills(SPECIAL_MAX_KILLS);

    /** Total kills for each level: level n takes total x ln(1 + n) / (ln 2 + ln 3 + ... + ln 101). */
    static int[] levelKills(int total) {
        double all = 0;
        for (int n = 1; n <= MAX_LEVEL; n++) {
            all += Math.log(1 + n);
        }
        int[] k = new int[MAX_LEVEL + 1];
        double sum = 0;
        for (int n = 1; n <= MAX_LEVEL; n++) {
            sum += Math.log(1 + n);
            k[n] = (int) Math.round(total * sum / all);     // the same sum at n = 100: exactly total
        }
        return k;
    }

    private static int[] levelKills(AnimalType t) {
        return t.isRegular() ? LEVEL_KILLS : SPECIAL_LEVEL_KILLS;
    }

    public static final double SIZE_MUL = 1.3;
    public static final double SPEED_MUL = 1.1;

    private static final Rgb GOLD = Rgb.of(255, 215, 60);
    private static final TextStyle HERO_UNLOCKED = TextStyle.bold(20), HERO_LEVEL = TextStyle.bold(16);

    private final World w;
    public final int[] kills = new int[AnimalType.values().length];
    public final boolean[] deployed = new boolean[AnimalType.values().length];
    private final Unit[] units = new Unit[AnimalType.values().length];
    private final double[] respawn = new double[AnimalType.values().length];

    public HeroRoster(World w) {
        this.w = w;
    }

    /** Every species can become a hero (bosses and mini bosses too, since 3.4.0). */
    public static boolean canBeHero(AnimalType t) {
        return t != null;
    }

    /** Kills of a species needed for its hero: 8 for regular species, 3 for elites, mini bosses and bosses. */
    public static int killsToUnlock(AnimalType t) {
        return t.isRegular() ? UNLOCK_KILLS : SPECIAL_UNLOCK_KILLS;
    }

    public boolean isUnlocked(AnimalType t) {
        return canBeHero(t) && kills[t.ordinal()] >= killsToUnlock(t);
    }

    /** Level of this hero: 0 (just unlocked, or still locked) to MAX_LEVEL. */
    public int level(AnimalType t) {
        return levelOf(t, kills[t.ordinal()]);
    }

    /** Health and damage multiplier of this hero over its tamed stats (1 when just unlocked). */
    public double statMul(AnimalType t) {
        return growth(t, kills[t.ordinal()]);
    }

    /** Health this hero has when it is deployed, full: its hero base, its level and the shaman's armor (as {@link #spawn}). */
    public double heroHp(AnimalType t) {
        return t.heroHp * w.minionHpMul() * statMul(t);
    }

    /** Damage of one hit of this hero when it is deployed: its hero base, its level and the shaman's staff, without buffs. */
    public double heroDmg(AnimalType t) {
        return t.heroDmg * w.minionDmgMul() * statMul(t);
    }

    /** Total kills of its species a hero of t needs to reach this level (0 to MAX_LEVEL). */
    public static int killsForLevel(AnimalType t, int level) {
        return level <= 0 ? killsToUnlock(t) : levelKills(t)[Math.min(MAX_LEVEL, level)];
    }

    /** Level of a hero of t after this many kills of its species (0 while it is locked): the highest level it has the kills for. */
    public static int levelOf(AnimalType t, int kills) {
        int[] k = levelKills(t);
        if (kills >= k[MAX_LEVEL]) {
            return MAX_LEVEL;
        }
        int i = java.util.Arrays.binarySearch(k, 1, MAX_LEVEL + 1, Math.max(0, kills));
        return i >= 0 ? i : -i - 2;
    }

    /**
     * Strength of a hero of this level over a tamed creature of its species: x1 (just unlocked) to x9 (MAX_LEVEL), quick at first
     * (4.20.60): x1.25 at level 1, x2.1 at 5, x3.0 at 10, x4.9 at 25, x6.8 at 50, x9 at 100; +8% every level before.
     */
    public static double strength(int level) {
        int l = Math.max(0, Math.min(MAX_LEVEL, level));
        return 1 + (MAX_STRENGTH - 1) * Math.log1p(l / STRENGTH_SCALE) / Math.log1p(MAX_LEVEL / STRENGTH_SCALE);
    }

    /** Health and damage (each) of a hero of t over the tamed stats of its species after this many kills: x1 to x4.33. */
    public static double growth(AnimalType t, int kills) {
        return Progression.statMulOfPower(strength(levelOf(t, kills)));
    }

    /** Debug panel (4.20.44, #39): the hero of t gets this level (0 to MAX_LEVEL) and the kills it takes; a locked one is unlocked. */
    public void setLevel(AnimalType t, int level) {
        kills[t.ordinal()] = killsForLevel(t, Math.max(0, Math.min(MAX_LEVEL, level)));
        Unit h = units[t.ordinal()];
        if (h != null && !h.dead) {
            applyStats(h, t);
        }
    }

    public int deployedCount() {
        int n = 0;
        for (boolean d : deployed) {
            if (d) {
                n++;
            }
        }
        return n;
    }

    public int unlockedCount() {
        int n = 0;
        for (AnimalType t : AnimalType.values()) {
            if (isUnlocked(t)) {
                n++;
            }
        }
        return n;
    }

    public Unit unitOf(AnimalType t) {
        return units[t.ordinal()];
    }

    public double respawnLeft(AnimalType t) {
        return respawn[t.ordinal()];
    }

    /** A wild animal of this species was killed by the player's team. */
    public void onKill(AnimalType t) {
        if (!canBeHero(t)) {
            return;
        }
        int i = t.ordinal();
        kills[i]++;
        if (kills[i] == killsToUnlock(t)) {
            w.stats.heroesUnlocked++;
            // Adventure: a new hero joins only at a camp hut (it waits in the hero panel until then)
            boolean here = w.mode.canChangeHeroes();
            if (w.player != null) {
                w.effects.text(w.player.x, w.player.y - w.ts * 2.2, "Hero " + t.displayName + " unlocked!" + (here ? "" : " Deploy it at a camp hut"),
                        GOLD, HERO_UNLOCKED, here ? 2.5 : 3.5);
            }
            if (here && deployedCount() < MAX_DEPLOYED) {
                deploy(t);
            }
        } else if (levelOf(t, kills[i]) > levelOf(t, kills[i] - 1)) {
            Unit h = units[i];
            System.out.printf(java.util.Locale.ROOT, "[HERO] %s reaches level %d (%d kills): strength x%.1f, health and damage x%.2f%n", t.id, level(t), kills[i], strength(level(t)), statMul(t));
            if (h != null && !h.dead) {
                applyStats(h, t);
                w.effects.text(h.x, h.y - w.ts * 1.2, t.displayName + " level " + level(t) + (level(t) == MAX_LEVEL ? " (max)" : ""), GOLD, HERO_LEVEL, 1.5);
            }
        }
    }

    public boolean deploy(AnimalType t) {
        int i = t.ordinal();
        if (!isUnlocked(t) || deployed[i] || deployedCount() >= MAX_DEPLOYED) {
            return false;
        }
        deployed[i] = true;
        respawn[i] = 0;
        spawn(t);
        return true;
    }

    public void recall(AnimalType t) {
        int i = t.ordinal();
        deployed[i] = false;
        respawn[i] = 0;
        Unit u = units[i];
        if (u != null && !u.dead) {
            w.removeUnit(u);
            w.effects.ring(u.x, u.y, 4, w.ts, GOLD, 0.4);
        }
        units[i] = null;
    }

    /** Spawn every deployed hero next to the shaman (start of a run). */
    public void spawnDeployed() {
        for (AnimalType t : AnimalType.values()) {
            if (deployed[t.ordinal()] && isUnlocked(t)) {
                spawn(t);
            } else {
                deployed[t.ordinal()] = false;
            }
        }
    }

    private void spawn(AnimalType t) {
        if (w.player == null || w.player.dead) {
            return;
        }
        Unit h = new Unit(t, Unit.TEAM_PLAYER, w.ts);
        h.hero = true;
        h.setSize(t.tamedSize() * SIZE_MUL, w.ts);
        h.baseMaxHp = t.heroHp;     // 4.19.0: the army copy unless tuned by hand (Tuning)
        h.baseDmg = t.heroDmg;
        h.speed = t.speed * SPEED_MUL;
        h.maxHp = 1;
        h.hp = 1;
        applyStats(h, t);
        h.hp = h.maxHp;
        System.out.printf(java.util.Locale.ROOT, "[HERO] %s level %d, x%.2f (%d kills): health %.0f, damage %.1f (hero base %.0f, %.1f)%n", t.id,
                level(t), statMul(t), kills[t.ordinal()], h.maxHp, h.dmg, t.heroHp, t.heroDmg);
        double angle = Math.random() * Math.PI * 2;
        h.setPosition(w.player.x + Math.cos(angle) * w.ts, w.player.y + Math.sin(angle) * w.ts * 0.6);
        if (w.isBlocked(h.x, h.y, h)) {
            h.setPosition(w.player.x, w.player.y);
        }
        units[t.ordinal()] = h;
        w.army.heroes.add(h);
        w.army.assignSlots();
        w.addUnit(h);
        w.effects.ring(h.x, h.y, 4, w.ts * 1.3, GOLD, 0.5);
    }

    /** Recompute a hero's stats from its level (the shaman's level does not count). */
    public void applyStats(Unit h, AnimalType t) {
        double mul = statMul(t);
        h.rescale(w.minionHpMul() * mul, w.minionDmgMul() * mul);
    }

    public void refreshAll() {
        for (AnimalType t : AnimalType.values()) {
            Unit u = units[t.ordinal()];
            if (u != null && !u.dead) {
                applyStats(u, t);
            }
        }
    }

    public void onHeroDeath(Unit u) {
        int i = u.type.ordinal();
        if (units[i] == u) {
            units[i] = null;
            if (deployed[i]) {
                respawn[i] = RESPAWN;
            }
        }
    }

    public void update(double dt) {
        for (AnimalType t : AnimalType.values()) {
            int i = t.ordinal();
            if (deployed[i] && units[i] == null && respawn[i] > 0) {
                respawn[i] -= dt;
                if (respawn[i] <= 0) {
                    respawn[i] = 0;
                    spawn(t);
                }
            }
        }
    }
}
