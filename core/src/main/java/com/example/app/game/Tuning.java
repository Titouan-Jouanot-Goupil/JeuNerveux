package com.example.app.game;

import com.example.app.utils.FileUtils;

import java.io.BufferedReader;
import java.io.FileNotFoundException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Hand tuning of the species. Per species, six multipliers over its ladder stats (wild health and damage, army copy health and
 * damage, hero health and damage when just unlocked; heroes still level up with kills) four more for its three states together
 * (attack speed, movement speed, reach, size), and a wild pack size that replaces the one of creatures.csv. Set in the debug
 * panel (Tune tab), applied at once to the creatures already in the world, saved in {@code tuning.csv}: src/main/resources when
 * the game runs from the project folder (it ships with the game), else the user's game folder (loaded before the packaged one,
 * see FileUtils.loadFile).
 */
public final class Tuning {

    public static final String FILE = "tuning.csv";
    /**
     * The start, zones 1-2, is set in creatures.csv by whole games measured: tools.BalanceSim tune leaves it as it is, and gives zones
     * 3-10 their win rates (the same difficulty slope).
     */
    public static final int SANDBOX_ZONES = 2;
    public static final int WILD_HP = 0, WILD_DMG = 1, ARMY_HP = 2, ARMY_DMG = 3, HERO_HP = 4, HERO_DMG = 5,
            ATTACK_SPEED = 6, SPEED = 7, REACH = 8, SIZE = 9;
    public static final String[] NAMES = {"wild_hp", "wild_dmg", "army_hp", "army_dmg", "hero_hp", "hero_dmg", "attack_speed",
            "speed", "reach", "size"};
    /** Multipliers written before the pack column of tuning.csv; the others come after it (older files stay valid). */
    private static final int BEFORE_PACK = 6;
    /** Range of the attack speed, speed, reach and size multipliers. */
    public static final double BODY_MIN = 0.1, BODY_MAX = 10, SIZE_MIN = 0.25, SIZE_MAX = 4;
    /**
     * tools.BalanceSim tune sets this to 2 while it tunes: the hand tuning of zones 1-2 (which the tune leaves alone and
     * measures) stays on, the one of later zones is left out (it goes on top of the tune after).
     */
    public static int onBelowZone = Integer.MAX_VALUE;
    /** Range of a multiplier (1000 at most before, too low for the zone 2 guards now that the Stag is x1555 in health and damage). */
    public static final double MUL_MIN = 1e-3, MUL_MAX = 1e6;
    /** Off: no hand tuning at all. */
    public static boolean on = true;
    /** Where the last save went (shown in the debug panel), or the error. */
    public static String lastSave = "";

    private Tuning() {
    }

    /** True when the hand tuning of t applies now (see on, onBelowZone). */
    public static boolean active(AnimalType t) {
        return on && t.zone < onBelowZone;
    }

    /** Multiplier i of t (1 when its tuning is off). */
    public static double mul(AnimalType t, int i) {
        return active(t) ? t.tune[i] : 1;
    }

    /** True when t has any hand tuning. */
    public static boolean tuned(AnimalType t) {
        for (double m : t.tune) {
            if (m != 1) {
                return true;
            }
        }
        return t.tunePackMin > 0;
    }

    /** Read tuning.csv (user game folder first, then the packaged one); missing file = no tuning. */
    static void load() {
        try (InputStream in = FileUtils.loadFile("", FILE);
             BufferedReader br = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            int n = 0;
            while ((line = br.readLine()) != null) {
                line = line.strip();
                if (line.isEmpty() || line.startsWith("#") || line.startsWith("id,")) {
                    continue;
                }
                String[] f = line.split(",", -1);
                AnimalType t;
                try {
                    t = AnimalType.byId(f[0].trim());
                } catch (IllegalArgumentException e) {
                    System.out.println("[TUNING] unknown species " + f[0] + ", skipped");
                    continue;
                }
                try {
                    readLine(t, f);
                    n++;
                } catch (NumberFormatException e) {
                    System.out.println("[TUNING] a number of " + t.id + " cannot be read, the rest of its line skipped: " + e.getMessage());
                }
            }
            applyPacks();
            if (n > 0) {
                System.out.println("[TUNING] " + n + " species tuned by hand (" + FILE + ")");
            }
        } catch (FileNotFoundException e) {
            // no hand tuning
        } catch (Exception e) {
            System.out.println("[TUNING] cannot read " + FILE + ": " + e);
        }
    }

    private static void readLine(AnimalType t, String[] f) {
        for (int i = 0; i < NAMES.length; i++) {
            int c = i < BEFORE_PACK ? i + 1 : i + 2;
            if (c < f.length && !f[c].isBlank()) {
                t.tune[i] = Double.parseDouble(f[c].trim());
            }
        }
        if (f.length > 7 && !f[7].isBlank()) {
            String[] p = f[7].trim().split("-");
            t.tunePackMin = Integer.parseInt(p[0]);
            t.tunePackMax = Integer.parseInt(p.length > 1 ? p[1] : p[0]);
        }
    }

    /** Wild pack sizes: the hand-tuned one where set, else the one of creatures.csv. */
    public static void applyPacks() {
        for (AnimalType t : AnimalType.values()) {
            if (active(t) && t.tunePackMin > 0) {
                t.packMin = t.tunePackMin;
                t.packMax = Math.max(t.tunePackMin, t.tunePackMax);
            } else {
                t.packMin = t.csvPackMin;
                t.packMax = t.csvPackMax;
            }
        }
    }

    /**
     * Change multiplier i of t by `factor` (or set it to 1 when factor is 0), recompute every stat and rescale the
     * creatures of that species already in the world (wild, army and heroes, the bots' too), keeping their health ratio.
     */
    public static void change(World w, AnimalType t, int i, double factor) {
        double[] before = stats(t);
        double min = i == SIZE ? SIZE_MIN : i >= ATTACK_SPEED ? BODY_MIN : MUL_MIN, max = i == SIZE ? SIZE_MAX
                : i >= ATTACK_SPEED ? BODY_MAX : MUL_MAX;
        t.tune[i] = factor == 0 ? 1 : Math.max(min, Math.min(max, t.tune[i] * factor));
        AnimalType.layout();
        rescaleLive(w, t, before);
    }

    /** Every multiplier of t back to 1 and its pack to the one of creatures.csv. */
    public static void reset(World w, AnimalType t) {
        double[] before = stats(t);
        Arrays.fill(t.tune, 1);
        t.tunePackMin = t.tunePackMax = 0;
        AnimalType.layout();
        applyPacks();
        rescaleLive(w, t, before);
    }

    /** Wild pack size of t (min, max; clamped 1-40, max at least min). */
    public static void setPack(AnimalType t, int min, int max) {
        t.tunePackMin = Math.max(1, Math.min(40, min));
        t.tunePackMax = Math.max(t.tunePackMin, Math.min(40, max));
        applyPacks();
        System.out.printf(Locale.ROOT, "[TUNING] %s: wild pack %d-%d (creatures.csv %d-%d)%n", t.id, t.packMin, t.packMax,
                t.csvPackMin, t.csvPackMax);
    }

    /** Every stat the tuning changes, in the order of NAMES (attack speed: the seconds between attacks). */
    static double[] stats(AnimalType t) {
        return new double[]{t.toughness, t.force, t.tamedToughness, t.tamedForce, t.heroToughness, t.heroForce, t.atk, t.speed, t.reach, t.size};
    }

    private static void rescaleLive(World w, AnimalType t, double[] before) {
        rescaleLive(w, t, before, "[TUNING]");
    }

    /**
     * The creatures of t alive in the world (wild, army, heroes, the bots' too) from its stats `before` to its stats now,
     * health share kept; also used by a live save of creatures.csv (AnimalType.reload). Prints t's new stats under `tag` (null:
     * nothing). Returns how many were rescaled.
     */
    static int rescaleLive(World w, AnimalType t, double[] before, String tag) {
        int n = 0;
        for (Unit u : w == null ? List.<Unit>of() : w.units) {
            if (u.type != t || u.dead) {
                continue;
            }
            int k = u.hero ? 4 : u.team != Unit.TEAM_WILD ? 2 : 0;
            double now = k == 0 ? t.toughness : k == 2 ? t.tamedToughness : t.heroToughness, nowDmg = k == 0 ? t.force : k == 2 ? t.tamedForce : t.heroForce;
            Points were = u.ownPoints, are = k == 0 ? t.wildPoints : k == 2 ? t.tamedPoints : t.heroPoints;
            double rh = (before[k] > 0 ? now / before[k] : 1) * were.hard / are.hard, rd = (before[k + 1] > 0 ? nowDmg / before[k + 1] : 1) * were.sharp / are.sharp;
            u.ownPoints = are;
            u.points = new Points(u.points.defense + are.defense - were.defense, u.points.penetration + are.penetration - were.penetration);
            double ratio = u.maxHp > 0 ? u.hp / u.maxHp : 1;
            u.baseMaxHp *= rh;
            u.maxHp *= rh;
            u.hp = u.maxHp * ratio;
            u.baseDmg *= rd;
            u.dmg *= rd;
            u.atkInterval *= t.atk / before[ATTACK_SPEED];
            u.speed *= t.speed / before[SPEED];
            u.reach += (t.reach - before[REACH]) * w.ts;       // a hero keeps its longer reach
            if (t.size != before[SIZE]) {
                // From the species' own size, so that many small steps never drift; split copies stay smaller than it
                double old = before[SIZE] * (k == 0 ? 1 : t.tamedSize() / t.size) * (k == 4 ? HeroRoster.SIZE_MUL : 1);
                double share = u.px / (old * w.ts);
                u.setSize(old * (Math.abs(share - 1) < 0.1 ? 1 : share) * t.size / before[SIZE], w.ts);
            }
            n++;
        }
        if (tag != null) {
            System.out.printf(Locale.ROOT,
                    "%s %s: wild %s / %s, army %s / %s, hero %s / %s (toughness / force), attack every %.2f s, speed %.0f, reach %.2f, size %.2f, x%s; pack %d-%d; %d alive rescaled%n",
                    tag, t.id, num(t.toughness), num(t.force), num(t.tamedToughness), num(t.tamedForce), num(t.heroToughness), num(t.heroForce), t.atk,
                            t.speed, t.reach, t.size,
                    String.join(" ", Arrays.stream(t.tune).mapToObj(m -> String.format(Locale.ROOT, "%.3g", m)).toList()),
                    t.packMin, t.packMax, n);
        }
        return n;
    }

    private static String num(double v) {
        return String.format(Locale.ROOT, "%.4g", v);
    }

    /**
     * Write every hand-tuned species to tuning.csv: the project's src/main/resources (and the built copy the game reads)
     * when the game runs in the project, else the user's game folder. Returns where it went.
     */
    public static String save() {
        List<String> out = new ArrayList<>();
        out.add("# Hand tuning of the species (4.19.0): written by the debug panel's Tune tab (F12), read when the game starts.");
        out.add("# Multipliers over each species' ladder stats (1 = untouched): wild health and damage, army copy health and damage,");
        out.add("# hero health and damage when just unlocked (heroes still level up with kills). pack: wild pack size, min-max (empty = the");
        out.add("# one of creatures.csv). tools/BalanceSim reports with it and tunes without it.");
        out.add("# Then, for the three states together: attack speed, movement speed, reach and size (4.20.44).");
        List<String> names = List.of(NAMES);
        out.add("id," + String.join(",", names.subList(0, BEFORE_PACK)) + ",pack,"
                + String.join(",", names.subList(BEFORE_PACK, NAMES.length)));
        int n = 0;
        for (AnimalType t : AnimalType.values()) {
            if (!tuned(t)) {
                continue;
            }
            StringBuilder sb = new StringBuilder(t.id);
            for (int i = 0; i < NAMES.length; i++) {
                if (i == BEFORE_PACK) {
                    sb.append(',').append(t.tunePackMin > 0 ? t.tunePackMin + "-" + t.tunePackMax : "");
                }
                sb.append(',').append(t.tune[i] == 1 ? "1" : String.format(Locale.ROOT, "%.4g", t.tune[i]));
            }
            out.add(sb.toString());
            n++;
        }
        try {
            Path src = FileUtils.projectResources();
            Path target, user = FileUtils.getUserGameDir().resolve(FILE);
            String where;
            if (src != null) {
                target = src.resolve(FILE);
                where = "src/main/resources/" + FILE + (Files.exists(user) ? " (but " + user + " overrides it: delete that one)" : "");
                Files.write(target, out, StandardCharsets.UTF_8);
                Path build = src.resolve("../../../desktop-gdx/build/resources/main").normalize();
                if (Files.isDirectory(build)) {
                    Files.write(build.resolve(FILE), out, StandardCharsets.UTF_8);
                }
            } else {
                target = user;
                where = "your game folder (" + FileUtils.GAME_PATH + FILE + ")";
                Files.write(target, out, StandardCharsets.UTF_8);
            }
            lastSave = n + " species saved: " + where;
            System.out.println("[TUNING] written to " + target.toAbsolutePath().normalize());
        } catch (Exception e) {
            lastSave = "Save failed: " + e.getMessage();
        }
        System.out.println("[TUNING] " + lastSave);
        return lastSave;
    }
}
