package com.example.app.game;

import java.awt.Color;
import java.awt.Font;

/**
 * Hero animals. Killing UNLOCK_KILLS animals of a regular species (SPECIAL_UNLOCK_KILLS for elites, mini bosses
 * and bosses) unlocks its hero: it starts with the tamed stats of its species, does not count in the army cap and
 * grows with every further kill of that type (see {@link #growth}).
 * At most MAX_DEPLOYED heroes fight at the same time; a dead hero comes back after RESPAWN seconds.
 */
public class HeroRoster {

    public static final int MAX_DEPLOYED = 5;
    public static final int UNLOCK_KILLS = 8;
    /** Elites, mini bosses and bosses: hero after 3 kills. */
    public static final int SPECIAL_UNLOCK_KILLS = 3;
    public static final double RESPAWN = 30;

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

    /** Health and damage multiplier of this hero over its tamed stats (1 when just unlocked). */
    public double statMul(AnimalType t) {
        return growth(t, kills[t.ordinal()]);
    }

    /** Power of the hero over the tamed species (sqrt(health) x damage per second): growth to the power 1.5. */
    public double power(AnimalType t) {
        return Progression.powerOfStatMul(growth(t, kills[t.ordinal()]));
    }

    /**
     * Health and damage of a hero of t over the tamed stats of its species after this many kills: 1 when just unlocked,
     * then powerAt(kills) / powerAt(unlock) (each doubling of the kills adds about a fifth of the tamed health and damage).
     */
    public static double growth(AnimalType t, int kills) {
        return powerAt(Math.max(kills, killsToUnlock(t))) / powerAt(killsToUnlock(t));
    }

    /** Growth curve of heroes: 1 + 0.25 x log2(1 + kills / 3) (see {@link #growth}). */
    public static double powerAt(int kills) {
        return 1 + 0.25 * (Math.log(1 + kills / 3.0) / Math.log(2));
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
        } else if (units[i] != null && !units[i].dead) {
            applyStats(units[i], t);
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
        System.out.printf(java.util.Locale.ROOT, "[HERO] %s x%.2f (%d kills): health %.0f, damage %.1f (hero base %.0f, %.1f)%n", t.id,
                power(t), kills[t.ordinal()], h.maxHp, h.dmg, t.heroHp, t.heroDmg);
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

    /** Recompute a hero's stats from its kills (the shaman's level does not count). */
    public void applyStats(Unit h, AnimalType t) {
        double mul = power(t);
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
