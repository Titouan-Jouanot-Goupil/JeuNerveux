package com.example.app.game;

import java.awt.Color;
import java.awt.Font;

/**
 * Hero animals. Killing UNLOCK_KILLS animals of a regular species (SPECIAL_UNLOCK_KILLS for elites, mini bosses
 * and bosses) unlocks its hero: it starts at level 0 with the tamed stats of its species, does not count in the army
 * cap and levels up with further kills of that species: +8% strength a level, x9 at level 100, its last (see {@link #levelOf}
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
     * 100"; 20 levels and 694 kills before; kills exponential from a level to another): level 0 when unlocked, each level adds
     * LEVEL_STRENGTH of the tamed strength (Progression.power, as for the species) and asks for LEVEL_KILLS times the kills of the
     * level before. Elites, mini bosses and bosses keep their 3 for 8: 3 750 kills (the user's choice). Their first levels come
     * several at a time.
     */
    public static final int MAX_LEVEL = 100;
    /** Kills of a regular species for its hero's last level. */
    public static final int MAX_LEVEL_KILLS = 10_000;
    public static final double MAX_STRENGTH = 9;
    public static final double LEVEL_STRENGTH = (MAX_STRENGTH - 1) / MAX_LEVEL;
    public static final double LEVEL_KILLS = Math.pow((double) MAX_LEVEL_KILLS / UNLOCK_KILLS, 1.0 / MAX_LEVEL);
    /** Total kills to reach each level (0 to MAX_LEVEL): regular species, then elites, mini bosses and bosses. */
    private static final int[] REGULAR_KILLS = killTable(UNLOCK_KILLS), SPECIAL_KILLS = killTable(SPECIAL_UNLOCK_KILLS);

    private static int[] killTable(int unlock) {
        int[] k = new int[MAX_LEVEL + 1];
        for (int lv = 0; lv <= MAX_LEVEL; lv++) {
            k[lv] = (int) Math.ceil(unlock * Math.pow(LEVEL_KILLS, lv) - 1e-6);
        }
        return k;
    }

    public static final double SIZE_MUL = 1.3;
    public static final double SPEED_MUL = 1.1;

    private static final Color GOLD = new Color(255, 215, 60);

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

    /** Total kills of its species a hero of t needs to reach this level (0 to MAX_LEVEL). */
    public static int killsForLevel(AnimalType t, int level) {
        return (t.isRegular() ? REGULAR_KILLS : SPECIAL_KILLS)[level];
    }

    /** Level of a hero of t after this many kills of its species (0 while it is locked). */
    public static int levelOf(AnimalType t, int kills) {
        int[] table = t.isRegular() ? REGULAR_KILLS : SPECIAL_KILLS;
        int lv = 0, high = MAX_LEVEL;
        while (lv < high) {
            int mid = (lv + high + 1) / 2;
            if (kills >= table[mid]) {
                lv = mid;
            } else {
                high = mid - 1;
            }
        }
        return lv;
    }

    /** Strength of a hero of this level over a tamed creature of its species: x1 (just unlocked) to x9 (MAX_LEVEL). */
    public static double strength(int level) {
        return 1 + LEVEL_STRENGTH * level;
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
                        GOLD, new Font("Dialog", Font.BOLD, 20), here ? 2.5 : 3.5);
            }
            if (here && deployedCount() < MAX_DEPLOYED) {
                deploy(t);
            }
        } else if (levelOf(t, kills[i]) > levelOf(t, kills[i] - 1)) {
            Unit h = units[i];
            System.out.printf(java.util.Locale.ROOT, "[HERO] %s reaches level %d (%d kills): strength x%.1f, health and damage x%.2f%n", t.id, level(t), kills[i], strength(level(t)), statMul(t));
            if (h != null && !h.dead) {
                applyStats(h, t);
                w.effects.text(h.x, h.y - w.ts * 1.2, t.displayName + " level " + level(t) + (level(t) == MAX_LEVEL ? " (max)" : ""), GOLD, new Font("Dialog", Font.BOLD, 16), 1.5);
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
