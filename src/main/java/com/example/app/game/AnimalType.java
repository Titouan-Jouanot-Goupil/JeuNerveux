package com.example.app.game;

import com.example.app.utils.FileUtils;

import java.awt.Color;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Every creature of the game, loaded from {@code resources/creatures.csv} (one line per creature).
 * Stats come from the <b>species ladder</b> ({@link Progression}): inside its first zone, each species is twice
 * as strong as the line before it in the CSV (weakest first), and the next zone's weakest species sits between
 * the two strongest of the zone before. The <b>role</b> (swarm, brute, ranged...) only shapes a species (more
 * health or more damage, speed, reach): every role has the same power on the same rung.
 * The CSV also gives the look (body plan, colors, features), the behavior, the pack size and spawn weight.
 */
public final class AnimalType {

    // ------------------------------------------------------------------ BALANCE (ladder and role formula)

    /** Hp and damage of a skirmisher on rung 0 (the weakest creature); each rung multiplies them by sqrt(2). */
    public static final double BASE_HP = 40, BASE_DMG = 5;
    /** Experience of a whole pack on rung 0 (x sqrt(2) per rung, like the stats). */
    public static final double PACK_XP = 10;
    /** Spirit Essence of a whole pack in zone 1, x ZONE_ESSENCE per zone. */
    public static final double PACK_ESSENCE = 4, ZONE_ESSENCE = 1.6;
    /** A boss gives the rewards of this many packs of its zone.s strongest species. */
    public static final double BOSS_REWARD_PACKS = 8;
    /** Boss multipliers over a skirmisher on the rung of its zone's strongest species (tuned with the balance simulator). */
    public static double[] BOSS_HP = {15.8, 22.7, 25.8, 39.1, 43.7, 47.6, 55, 48.1, 69.9, 90.2};
    public static double[] BOSS_DMG = {1.42, 1.88, 2.06, 3.02, 3.26, 3.45, 3.88, 3.31, 4.71, 5.14};

    /** Role profile: hp, damage, seconds between attacks, speed, reach (tiles). Hp and damage are rescaled to the same power. */
    private record Role(double hp, double dmg, double atk, double speed, double reach) {
        double power() {
            return dmg / atk * hp;
        }
    }

    private static final Map<String, Role> ROLES = Map.of(
            "swarm", new Role(0.5, 0.6, 0.8, 115, 0.4),
            "skirmisher", new Role(1.0, 1.0, 0.9, 145, 0.5),
            "brute", new Role(1.7, 1.5, 1.2, 120, 0.6),
            "tank", new Role(2.8, 0.9, 1.3, 95, 0.6),
            "assassin", new Role(0.8, 1.8, 0.8, 175, 0.5),
            "ranged", new Role(0.7, 1.1, 1.6, 115, 5.0),
            "flyer", new Role(0.7, 0.9, 0.9, 185, 0.5),
            "support", new Role(0.8, 0.6, 1.5, 115, 4.0),
            "bomber", new Role(0.6, 3.0, 0.6, 165, 0.5),
            "boss", new Role(1, 1, 1.1, 125, 0.9));

    // ------------------------------------------------------------------ REGISTRY

    private static final List<AnimalType> ALL = new ArrayList<>();
    private static final Map<String, AnimalType> BY_ID = new HashMap<>();

    static {
        load();
    }

    public static final AnimalType MOUSE = byId("mouse");
    public static final AnimalType RAT = byId("rat");
    public static final AnimalType RABBIT = byId("rabbit");
    public static final AnimalType WOLF = byId("wolf");
    public static final AnimalType BEAR = byId("bear");
    /** Every capturable creature, by zone then weakest first. */
    public static final List<AnimalType> CAPTURABLE = capturable();

    // ------------------------------------------------------------------ FIELDS

    private final int index;
    public final String id;
    public final String displayName;
    public final String sprite;          // original PNG name (classic art), if any
    public final int[] zones;
    public final int zone;               // first zone = tier
    public final String role, behavior, body;
    public final double size, atk, speed, reach;
    private final double hpShape, dmgShape;
    /** Set by the ladder once every species is loaded: wild hp and damage, and the tamed ones (see fixWild). */
    public double rung, hp, dmg, tamedHp, tamedDmg, xp, essence;
    /**
     * Fighting strength corrections (CSV columns fix_wild, fix_tamed; measured by tools/BalanceSim tune): behaviors
     * make some species stronger or weaker than their stats (exploders die in their blast, healers and splitters
     * last longer...). Hp and damage are multiplied by these so that every species really fights like its rung,
     * in the wild and in the army.
     */
    public double fixWild = 1, fixTamed = 1;
    public final boolean aggressive, boss;
    public final int main, light, dark, accent;
    public final Set<String> features;
    public int packMin, packMax;
    public final int weight;
    public final String baseId, summonId;
    public final Color tint;

    private AnimalType(int index, String[] f) {
        this.index = index;
        id = f[0].trim();
        displayName = f[1].trim();
        sprite = id;
        String[] zs = f[2].trim().split("\\|");
        zones = new int[zs.length];
        for (int i = 0; i < zs.length; i++) {
            zones[i] = Integer.parseInt(zs[i].trim());
        }
        zone = Arrays.stream(zones).min().orElse(0);
        role = f[3].trim();
        behavior = f[4].trim();
        body = f[5].trim();
        size = Double.parseDouble(f[6].trim());
        main = Integer.parseInt(f[7].trim(), 16);
        light = Integer.parseInt(f[8].trim(), 16);
        dark = Integer.parseInt(f[9].trim(), 16);
        accent = Integer.parseInt(f[10].trim(), 16);
        features = new HashSet<>(Arrays.asList(f[11].trim().split("\\s+")));
        aggressive = Boolean.parseBoolean(f[12].trim());
        String[] pack = f[13].trim().split("-");
        packMin = Integer.parseInt(pack[0]);
        packMax = Integer.parseInt(pack.length > 1 ? pack[1] : pack[0]);
        weight = Integer.parseInt(f[14].trim());
        baseId = opt(f, 15);
        summonId = opt(f, 16);
        String tintHex = opt(f, 17);
        tint = tintHex == null ? null : new Color(Integer.parseInt(tintHex, 16));
        fixWild = parseOr(opt(f, 18), 1);
        fixTamed = parseOr(opt(f, 19), 1);
        boss = role.equals("boss");

        Role r = ROLES.getOrDefault(role, ROLES.get("skirmisher"));
        // Same power for every role: only the split between health and damage changes
        double shape = boss ? 1 : Math.sqrt(ROLES.get("skirmisher").power() / r.power());
        hpShape = r.hp() * shape;
        dmgShape = r.dmg() * shape;
        atk = r.atk();
        speed = r.speed() * (features.contains("slow") ? 0.75 : 1) * (features.contains("fast") ? 1.25 : 1);
        reach = r.reach();
    }

    /** Stats of a creature on its ladder rung (second pass, once every species is known). */
    private void place(double rung) {
        this.rung = rung;
        double mul = Progression.rungMul(rung);
        double hpMul = boss ? BOSS_HP[Math.min(zone, BOSS_HP.length - 1)] : hpShape;
        double dmgMul = boss ? BOSS_DMG[Math.min(zone, BOSS_DMG.length - 1)] : dmgShape;
        hp = BASE_HP * mul * hpMul * fixWild;
        dmg = BASE_DMG * mul * dmgMul * fixWild;
        tamedHp = BASE_HP * mul * hpMul * fixTamed;
        tamedDmg = BASE_DMG * mul * dmgMul * fixTamed;
        // A whole pack gives the rewards of its rung: big packs give less per creature
        double packs = boss ? BOSS_REWARD_PACKS : 1;
        xp = PACK_XP * mul * packs / averagePack();
        essence = PACK_ESSENCE * Math.pow(ZONE_ESSENCE, Progression.zoneFloat(rung)) * packs / averagePack();
    }

    private static double parseOr(String s, double def) {
        try {
            return s == null ? def : Double.parseDouble(s);
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static String opt(String[] f, int i) {
        return i < f.length && !f[i].isBlank() ? f[i].trim() : null;
    }

    private static void load() {
        try (InputStream in = FileUtils.loadFile("", "creatures.csv");
             BufferedReader br = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.strip();
                if (line.isEmpty() || line.startsWith("#") || line.startsWith("id,")) {
                    continue;
                }
                String[] f = line.split(",", -1);
                AnimalType t = new AnimalType(ALL.size(), f);
                ALL.add(t);
                BY_ID.put(t.id, t);
            }
            layout();
        } catch (Exception e) {
            throw new IllegalStateException("Cannot read creatures.csv", e);
        }
    }

    /** Put every species on its rung (CSV order inside its first zone, weakest first) and compute its stats. */
    public static void layout() {
        int[] natives = new int[Progression.ZONES];
        for (AnimalType t : ALL) {
            if (!t.boss) {
                natives[Math.min(t.zone, Progression.ZONES - 1)]++;
            }
        }
        Progression.setZoneSizes(natives);
        int[] rank = new int[Progression.ZONES];
        for (AnimalType t : ALL) {
            int z = Math.min(t.zone, Progression.ZONES - 1);
            t.place(t.boss ? Progression.topRung(z) : Progression.baseRung(z) + rank[z]++);
        }
    }

    // ------------------------------------------------------------------ API

    public static AnimalType byId(String id) {
        AnimalType t = BY_ID.get(id);
        if (t == null) {
            throw new IllegalArgumentException("Unknown creature: " + id);
        }
        return t;
    }

    public static AnimalType[] values() {
        return ALL.toArray(new AnimalType[0]);
    }

    public static int count() {
        return ALL.size();
    }

    public int ordinal() {
        return index;
    }

    /** Save key (upper case id, compatible with older saves). */
    public String name() {
        return id.toUpperCase(Locale.ROOT);
    }

    /** Creatures that spawn in a zone (not bosses). */
    public static List<AnimalType> ofZone(int z) {
        List<AnimalType> out = new ArrayList<>();
        for (AnimalType t : ALL) {
            if (!t.boss) {
                for (int zz : t.zones) {
                    if (zz == z) {
                        out.add(t);
                        break;
                    }
                }
            }
        }
        return out;
    }

    /** Species native to zone z (first zone in the CSV), weakest first. */
    public static List<AnimalType> natives(int z) {
        List<AnimalType> out = new ArrayList<>();
        for (AnimalType t : ALL) {
            if (!t.boss && t.zone == z) {
                out.add(t);
            }
        }
        out.sort(Comparator.comparingDouble(t -> t.rung));
        return out;
    }

    /** Every non-boss species, weakest first (the whole ladder). */
    public static List<AnimalType> ladder() {
        List<AnimalType> out = new ArrayList<>(capturable());
        out.sort(Comparator.comparingDouble(t -> t.rung));
        return out;
    }

    /** The non-boss species whose rung is the closest to v. */
    public static AnimalType nearestRung(double v) {
        AnimalType best = null;
        for (AnimalType t : ALL) {
            if (!t.boss && (best == null || Math.abs(t.rung - v) < Math.abs(best.rung - v))) {
                best = t;
            }
        }
        return best;
    }

    /**
     * A species of the pool near rung `target`: species within `range` rungs, gaussian weight of spread `spread`
     * times their spawn weight. Falls back to the closest species of the whole ladder.
     */
    public static AnimalType pickNear(List<AnimalType> pool, double target, double range, double spread) {
        double total = 0;
        double[] weights = new double[pool.size()];
        for (int i = 0; i < pool.size(); i++) {
            double d = pool.get(i).rung - target;
            if (!pool.get(i).boss && Math.abs(d) <= range) {
                weights[i] = pool.get(i).weight * Math.exp(-d * d / (2 * spread * spread));
                total += weights[i];
            }
        }
        double roll = Math.random() * total;
        for (int i = 0; i < pool.size() && total > 0; i++) {
            roll -= weights[i];
            if (roll < 0 && weights[i] > 0) {
                return pool.get(i);
            }
        }
        return nearestRung(target);
    }

    public static AnimalType weakestOf(int z) {
        List<AnimalType> n = natives(z);
        return n.isEmpty() ? null : n.getFirst();
    }

    public static AnimalType strongestOf(int z) {
        List<AnimalType> n = natives(z);
        return n.isEmpty() ? null : n.getLast();
    }

    public double averagePack() {
        return (packMin + packMax) / 2.0;
    }

    /** Boss of a zone (zones beyond the list get the strongest one). */
    public static AnimalType bossOfZone(int z) {
        AnimalType best = null;
        for (AnimalType t : ALL) {
            if (!t.boss) {
                continue;
            }
            if (t.zone == z) {
                return t;
            }
            if (t.zone < z && (best == null || t.zone > best.zone)) {
                best = t;
            }
        }
        return best;
    }

    /** All capturable creatures, by zone then weakest first (hero panel). */
    public static List<AnimalType> capturable() {
        List<AnimalType> out = new ArrayList<>();
        for (AnimalType t : ALL) {
            if (!t.boss) {
                out.add(t);
            }
        }
        out.sort(Comparator.<AnimalType>comparingInt(t -> t.zone).thenComparingDouble(t -> t.rung));
        return out;
    }

    /** The capturable type a boss counts for (hero kills). */
    public AnimalType baseType() {
        return baseId != null ? byId(baseId) : this;
    }

    public AnimalType summonType() {
        return summonId != null ? byId(summonId) : null;
    }

    public boolean has(String feature) {
        return features.contains(feature);
    }

    public int packSize() {
        return packMin + (int) (Math.random() * (packMax - packMin + 1));
    }

    /** Rough strength used to compare minions (dps * hp). */
    public double power() {
        return (dmg / atk) * hp;
    }

    @Override
    public String toString() {
        return id;
    }
}
