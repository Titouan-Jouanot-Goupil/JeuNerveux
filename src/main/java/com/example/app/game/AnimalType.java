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
 * Stats come from one formula: a <b>role profile</b> (swarm, brute, ranged...) times the <b>tier</b> of the
 * creature's first zone, so all creatures stay balanced together; a CSV line may override hp / damage.
 * The CSV also gives the look (body plan, colors, features), the behavior, the pack size and spawn weight.
 */
public final class AnimalType {

    // ------------------------------------------------------------------ BALANCE (tier and role formula)

    /** Stats of a skirmisher of zone 0; every zone multiplies them. */
    public static double BASE_HP = 40, BASE_DMG = 5, BASE_XP = 4, BASE_ESSENCE = 1.5;
    public static double TIER_HP = 1.6, TIER_DMG = 1.5, TIER_XP = 1.58, TIER_ESSENCE = 1.6;
    /** Boss multipliers over a skirmisher of its zone, per zone (tuned with the balance simulator). */
    public static double[] BOSS_HP = {61, 87, 141, 192, 228, 263, 377, 465, 616, 776};
    public static double[] BOSS_DMG = {5.5, 7.2, 11.3, 14.8, 17, 19.1, 26.6, 32, 41.5, 44.3};

    /** Role profile: hp, damage, seconds between attacks, speed, reach (tiles), xp/essence. */
    private record Role(double hp, double dmg, double atk, double speed, double reach, double reward) {
    }

    private static final Map<String, Role> ROLES = Map.of(
            "swarm", new Role(0.5, 0.6, 0.8, 115, 0.4, 0.5),
            "skirmisher", new Role(1.0, 1.0, 0.9, 145, 0.5, 1.0),
            "brute", new Role(1.7, 1.5, 1.2, 120, 0.6, 1.6),
            "tank", new Role(2.8, 0.9, 1.3, 95, 0.6, 1.8),
            "assassin", new Role(0.8, 1.8, 0.8, 175, 0.5, 1.4),
            "ranged", new Role(0.7, 1.1, 1.6, 115, 5.0, 1.2),
            "flyer", new Role(0.7, 0.9, 0.9, 185, 0.5, 1.0),
            "support", new Role(0.8, 0.6, 1.5, 115, 4.0, 1.3),
            "bomber", new Role(0.6, 3.0, 0.6, 165, 0.5, 1.0),
            "boss", new Role(1, 1, 1.1, 125, 0.9, 25));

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
    /** Every capturable creature, sorted by zone. */
    public static final List<AnimalType> CAPTURABLE = capturable();

    // ------------------------------------------------------------------ FIELDS

    private final int index;
    public final String id;
    public final String displayName;
    public final String sprite;          // original PNG name (classic art), if any
    public final int[] zones;
    public final int zone;               // first zone = tier
    public final String role, behavior, body;
    public final double size, hp, dmg, atk, speed, reach;
    public final int xp, essence;
    public final boolean aggressive, boss;
    public final int main, light, dark, accent;
    public final Set<String> features;
    public final int packMin, packMax, weight;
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
        boss = role.equals("boss");

        Role r = ROLES.getOrDefault(role, ROLES.get("skirmisher"));
        double tierHp = BASE_HP * Math.pow(TIER_HP, zone), tierDmg = BASE_DMG * Math.pow(TIER_DMG, zone);
        double hpMul = boss ? BOSS_HP[Math.min(zone, BOSS_HP.length - 1)] : r.hp();
        double dmgMul = boss ? BOSS_DMG[Math.min(zone, BOSS_DMG.length - 1)] : r.dmg();
        String hpOverride = opt(f, 18), dmgOverride = opt(f, 19);
        hp = hpOverride != null ? Double.parseDouble(hpOverride) : Math.round(tierHp * hpMul);
        dmg = dmgOverride != null ? Double.parseDouble(dmgOverride) : Math.round(tierDmg * dmgMul * 10) / 10.0;
        atk = r.atk();
        speed = r.speed() * (features.contains("slow") ? 0.75 : 1) * (features.contains("fast") ? 1.25 : 1);
        reach = r.reach();
        xp = (int) Math.max(1, Math.round(BASE_XP * Math.pow(TIER_XP, zone) * r.reward()));
        essence = (int) Math.max(1, Math.round(BASE_ESSENCE * Math.pow(TIER_ESSENCE, zone) * r.reward()));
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
        } catch (Exception e) {
            throw new IllegalStateException("Cannot read creatures.csv", e);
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

    /** All capturable creatures, sorted by zone (hero panel). */
    public static List<AnimalType> capturable() {
        List<AnimalType> out = new ArrayList<>();
        for (AnimalType t : ALL) {
            if (!t.boss) {
                out.add(t);
            }
        }
        out.sort(Comparator.comparingInt(t -> t.zone));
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
