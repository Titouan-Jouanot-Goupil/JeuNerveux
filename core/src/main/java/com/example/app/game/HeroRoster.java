package com.example.app.game;

import com.example.app.core.Rgb;
import com.example.app.core.Text;
import com.example.app.core.TextStyle;

import java.util.Arrays;
import java.util.Locale;

/**
 * Hero animals. Killing UNLOCK_KILLS animals of a regular species (SPECIAL_UNLOCK_KILLS for elites, mini bosses
 * and bosses) unlocks its hero: it starts at level 0 with the tamed stats of its species, does not count in the army
 * cap and levels up with further kills of that species, by the same strength each time, to x9 at level 20, its last (see
 * {@link #levelOf} and {@link #strength}).
 * At most MAX_DEPLOYED heroes fight at the same time; a dead hero comes back after RESPAWN seconds.
 */
public class HeroRoster {

    public static final int MAX_DEPLOYED = 5;
    public static final int UNLOCK_KILLS = 8;
    /** Elites, mini bosses and bosses: hero after 3 kills. */
    public static final int SPECIAL_UNLOCK_KILLS = 3;
    public static final double RESPAWN = 30;

    /** Hero levels: level 0 when unlocked, then each level takes a few more kills than the one before, and never less than one. */
    public static final int MAX_LEVEL = 20;
    /**
     * Kills of its species for the last level, unlocking included. Measured with an army of that species: 330 to 4 000 kills an
     * hour for a regular one, so 12 minutes to 2 hours and a half for a shaman who hunts nothing else; a mini boss or a boss
     * called back in its stones falls 80 to 350 times an hour, so an hour at most, but for the bosses of zones 6 to 10, which last longer.
     * The phoenix, back at once, takes as many as a boss. An elite comes back after 5 minutes: a level at each kill, the least there
     * can be, takes it 2 hours.
     */
    public static final int MAX_KILLS = 800, BOSS_MAX_KILLS = 60, ELITE_MAX_KILLS = SPECIAL_UNLOCK_KILLS + MAX_LEVEL;
    public static final double MAX_STRENGTH = 9;
    /** Kills of its species a hero needs for each level 0..MAX_LEVEL, counted from the first one. */
    private static final int[] LEVEL_KILLS = levelKills(UNLOCK_KILLS, MAX_KILLS),
            BOSS_LEVEL_KILLS = levelKills(SPECIAL_UNLOCK_KILLS, BOSS_MAX_KILLS),
            ELITE_LEVEL_KILLS = levelKills(SPECIAL_UNLOCK_KILLS, ELITE_MAX_KILLS);

    /**
     * Total kills for each level: of the kills past the unlocking, level n takes the share ln(1 + n) / (ln 2 + ... + ln 21),
     * and at least one, so that a kill never gives two levels.
     */
    private static int[] levelKills(int unlock, int total) {
        double all = 0;
        for (int n = 1; n <= MAX_LEVEL; n++) {
            all += Math.log(1 + n);
        }
        int[] k = new int[MAX_LEVEL + 1];
        k[0] = unlock;
        double sum = 0;
        for (int n = 1; n <= MAX_LEVEL; n++) {
            sum += Math.log(1 + n);
            // The same sum at the last level: exactly total
            k[n] = Math.max(k[n - 1] + 1, unlock + (int) Math.round((total - unlock) * sum / all));
        }
        return k;
    }

    private static int[] levelKills(AnimalType t) {
        return t.isRegular() ? LEVEL_KILLS : t.isElite() ? ELITE_LEVEL_KILLS : BOSS_LEVEL_KILLS;
    }

    public static final double SIZE_MUL = 1.3;
    public static final double SPEED_MUL = 1.1;
    /** A hero strikes this many tiles farther than its species: over the army, which stands around the foe. */
    public static final double REACH = 1.5;

    private static final Rgb GOLD = Rgb.of(255, 215, 60);
    private static final TextStyle HERO_UNLOCKED = TextStyle.bold(20), HERO_LEVEL = TextStyle.bold(16);

    private final World w;
    /** Kills of each species, a part of one for a kill shared with allies. */
    public final double[] kills = new double[AnimalType.values().length];
    public final boolean[] deployed = new boolean[AnimalType.values().length];
    private final Unit[] units = new Unit[AnimalType.values().length];
    private final double[] respawn = new double[AnimalType.values().length];

    public HeroRoster(World w) {
        this.w = w;
    }

    /** Every species can become a hero (bosses and mini bosses too). */
    public static boolean canBeHero(AnimalType t) {
        return t != null;
    }

    /** Kills of a species needed for its hero: 8 for regular species, 3 for elites, mini bosses and bosses. */
    public static int killsToUnlock(AnimalType t) {
        return t.isRegular() ? UNLOCK_KILLS : SPECIAL_UNLOCK_KILLS;
    }

    public boolean isUnlocked(AnimalType t) {
        return canBeHero(t) && unlockedAfter(t, kills[t.ordinal()]);
    }

    /** This many kills of a species give its hero. */
    public static boolean unlockedAfter(AnimalType t, double kills) {
        return Text.whole(kills) >= killsToUnlock(t);
    }

    /** Level of this hero: 0 (just unlocked, or still locked) to MAX_LEVEL. */
    public int level(AnimalType t) {
        return levelOf(t, kills[t.ordinal()]);
    }

    /** Health and damage multiplier of this hero over its tamed stats: its level, and its shaman's training (1 when just unlocked). */
    public double statMul(AnimalType t) {
        return growth(t, kills[t.ordinal()]) * w.bonus.build().trained(t, w.level);
    }

    /** What this hero has when it is deployed, unhurt: its hero base, its level, the shaman's armor and staff (as {@link #spawn}). */
    public Stats stats(AnimalType t) {
        double mul = statMul(t);
        return Stats.of(t.heroToughness * w.minionToughness() * mul, t.heroForce * w.minionForce() * mul, t.heroPoints.plus(more(t)));
    }

    /** The points its shaman's gear and training add. */
    private Points more(AnimalType t) {
        return w.equipment.armyPoints().plus(Points.grown(w.bonus.build().trained(t, w.level)));
    }

    /** Total kills of its species a hero of t needs to reach this level (0 to MAX_LEVEL). */
    public static int killsForLevel(AnimalType t, int level) {
        return levelKills(t)[Math.max(0, Math.min(MAX_LEVEL, level))];
    }

    /** Level of a hero of t after this many kills of its species (0 while it is locked): the highest level it has the kills for. */
    public static int levelOf(AnimalType t, double count) {
        int[] k = levelKills(t);
        int kills = Text.whole(count);
        if (kills >= k[MAX_LEVEL]) {
            return MAX_LEVEL;
        }
        int i = Arrays.binarySearch(k, 1, MAX_LEVEL + 1, Math.max(0, kills));
        return i >= 0 ? i : -i - 2;
    }

    /**
     * Strength of a hero of this level over a tamed creature of its species: x1 (just unlocked) to x9 (MAX_LEVEL), x0.4 more
     * at every level.
     */
    public static double strength(int level) {
        int l = Math.max(0, Math.min(MAX_LEVEL, level));
        return 1 + (MAX_STRENGTH - 1) * l / MAX_LEVEL;
    }

    /** Health and damage (each) of a hero of t over the tamed stats of its species after this many kills: x1 to x4.33. */
    public static double growth(AnimalType t, double kills) {
        return Progression.statMulOfPower(strength(levelOf(t, kills)));
    }

    /** Debug panel: the hero of t gets this level (0 to MAX_LEVEL) and the kills it takes; a locked one is unlocked. */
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

    /** A wild animal of this species fell to the player's team, and this share of it is his (1: no ally there). */
    public void onKill(AnimalType t, double share) {
        if (!canBeHero(t)) {
            return;
        }
        int i = t.ordinal();
        int before = level(t);
        boolean locked = !isUnlocked(t);
        kills[i] += share;
        if (locked && isUnlocked(t)) {
            w.stats.heroesUnlocked++;
            // Adventure: a new hero joins only at a camp hut (it waits in the hero panel until then)
            boolean here = w.mode.canChangeHeroes();
            if (w.player != null) {
                w.effects.text(w.player.x, w.player.y - w.ts * 2.2,
                        "Hero " + t.displayName + " unlocked!" + (here ? "" : " Deploy it at a camp hut"),
                        GOLD, HERO_UNLOCKED, here ? 2.5 : 3.5);
            }
            if (here && deployedCount() < MAX_DEPLOYED) {
                deploy(t);
            }
        } else if (level(t) > before) {
            Unit h = units[i];
            System.out.printf(Locale.ROOT, "[HERO] %s reaches level %d (%.1f kills): strength x%.1f, health and damage x%.2f%n",
                    t.id, level(t), kills[i], strength(level(t)), statMul(t));
            if (h != null && !h.dead) {
                applyStats(h, t);
                w.effects.text(h.x, h.y - w.ts * 1.2,
                        t.displayName + " level " + level(t) + (level(t) == MAX_LEVEL ? " (max)" : ""), GOLD, HERO_LEVEL, 1.5);
            }
        }
    }

    public boolean deploy(AnimalType t) {
        int i = t.ordinal();
        if (!isUnlocked(t) || deployed[i] || deployedCount() >= MAX_DEPLOYED) {
            return false;
        }
        deployed[i] = true;
        if (respawn[i] <= 0) {     // one that fell a moment ago comes back in its time
            spawn(t);
        }
        return true;
    }

    public void recall(AnimalType t) {
        int i = t.ordinal();
        deployed[i] = false;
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

    /** A hero of this species, before its level counts: bigger, quicker and with a longer reach than its army copy. */
    public static Unit hero(AnimalType t, int team, int tileSize) {
        Unit h = new Unit(t, team, tileSize);
        h.hero = true;
        h.setSize(t.tamedSize() * SIZE_MUL, tileSize);
        h.is(t.heroStats());     // the army copy unless tuned by hand (Tuning)
        h.speed = t.speed * SPEED_MUL;
        h.reach += REACH * tileSize;
        return h;
    }

    private void spawn(AnimalType t) {
        if (w.player == null || w.player.dead) {
            return;
        }
        Unit h = hero(t, Unit.TEAM_PLAYER, w.ts);
        applyStats(h, t);
        h.hp = h.maxHp;
        System.out.printf(Locale.ROOT, "[HERO] %s level %d, x%.2f (%.1f kills): health %.0f, defense %.0f, strength %.1f, penetration %.0f%n", t.id,
                level(t), statMul(t), kills[t.ordinal()], h.maxHp, h.points.defense, h.dmg, h.points.penetration);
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
        h.rescale(w.minionToughness() * mul, w.minionForce() * mul, more(t));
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
            if (respawn[i] > 0) {
                respawn[i] = Math.max(0, respawn[i] - dt);
                if (respawn[i] == 0 && deployed[i] && units[i] == null) {
                    spawn(t);
                }
            }
        }
    }
}
