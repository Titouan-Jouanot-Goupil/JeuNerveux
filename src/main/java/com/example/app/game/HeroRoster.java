package com.example.app.game;

import java.awt.Color;
import java.awt.Font;

/**
 * Hero animals. Killing UNLOCK_KILLS animals of a regular species (SPECIAL_UNLOCK_KILLS for elites, mini bosses
 * and bosses) unlocks its hero: a much stronger version (the tamed stats x2.5 health, x2 damage)
 * that does not count in the army cap and grows with every further kill of that type.
 * At most MAX_DEPLOYED heroes fight at the same time; a dead hero comes back after RESPAWN seconds.
 */
public class HeroRoster {

    public static final int MAX_DEPLOYED = 5;
    public static final int UNLOCK_KILLS = 8;
    /** Elites, mini bosses and bosses: hero after 3 kills. */
    public static final int SPECIAL_UNLOCK_KILLS = 3;
    public static final double RESPAWN = 30;

    public static final double HP_MUL = 2.5;
    public static final double DMG_MUL = 2.0;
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

    /** Strength multiplier from kills (diminishing returns). */
    public double power(AnimalType t) {
        return powerAt(kills[t.ordinal()]);
    }

    /** Hero health and damage multiplier after this many kills of its species: 1 + 0.25 x log2(1 + kills / 3). */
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
            if (w.player != null) {
                w.effects.text(w.player.x, w.player.y - w.ts * 2.2, "Hero " + t.displayName + " unlocked!", GOLD,
                        new Font("Dialog", Font.BOLD, 20), 2.5);
            }
            if (deployedCount() < MAX_DEPLOYED) {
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
        h.baseMaxHp = t.tamedHp * HP_MUL;
        h.baseDmg = t.tamedDmg * DMG_MUL;
        h.speed = t.speed * SPEED_MUL;
        h.maxHp = 1;
        h.hp = 1;
        applyStats(h, t);
        h.hp = h.maxHp;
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
        double mul = w.minionMul() * power(t);
        h.rescale(mul, mul);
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
