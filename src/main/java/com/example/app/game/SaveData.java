package com.example.app.game;

import com.example.app.utils.FileUtils;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Everything kept between runs, saved in <user home>/.myapp/jeuNerveux/save.properties.
 * Loaded once at startup ({@link #get()}), saved after every run and every purchase.
 */
public final class SaveData {

    private static final String FILE = "save.properties";
    private static SaveData instance;

    public int essence;
    public int totalEssence;
    public final int[] upgrades = new int[Upgrade.values().length];

    // Adventure heroes (Endless starts every run without heroes)
    public final int[] heroKills = new int[AnimalType.values().length];
    public final boolean[] heroDeployed = new boolean[AnimalType.values().length];

    // Adventure world progress
    public final boolean[] bossDefeated = new boolean[16];
    public int victories;
    public int cycle;               // adventure victories make the next cycle harder
    public int waystone;            // zone the next adventure starts in (entrance of an unlocked zone)

    // Endless
    public int endlessBestScore;
    public int endlessBestWave;

    // Stats
    public int runs;
    public int totalKills;

    private SaveData() {
    }

    public static SaveData get() {
        if (instance == null) {
            instance = load();
        }
        return instance;
    }

    public int rank(Upgrade u) {
        return upgrades[u.ordinal()];
    }

    public boolean canBuy(Upgrade u) {
        int r = rank(u);
        return r < u.maxRank && essence >= u.cost(r);
    }

    public boolean buy(Upgrade u) {
        if (!canBuy(u)) {
            return false;
        }
        essence -= u.cost(rank(u));
        upgrades[u.ordinal()]++;
        save();
        return true;
    }

    private static Path path() throws java.io.IOException {
        String override = System.getProperty("jn.save");
        if (override != null) {
            return Path.of(override);
        }
        return FileUtils.getUserGameDir().resolve(FILE);
    }

    private static SaveData load() {
        SaveData d = new SaveData();
        try {
            Path p = path();
            if (!Files.exists(p)) {
                return d;
            }
            Properties props = new Properties();
            try (InputStream in = Files.newInputStream(p)) {
                props.load(in);
            }
            d.essence = intOf(props, "essence");
            d.totalEssence = intOf(props, "totalEssence");
            for (Upgrade u : Upgrade.values()) {
                d.upgrades[u.ordinal()] = Math.min(u.maxRank, intOf(props, "upgrade." + u.name()));
            }
            for (AnimalType t : AnimalType.values()) {
                d.heroKills[t.ordinal()] = intOf(props, "hero.kills." + t.name());
                d.heroDeployed[t.ordinal()] = "true".equals(props.getProperty("hero.deployed." + t.name()));
            }
            for (int i = 0; i < d.bossDefeated.length; i++) {
                d.bossDefeated[i] = "true".equals(props.getProperty("boss." + i));
            }
            d.victories = intOf(props, "victories");
            d.cycle = intOf(props, "cycle");
            d.waystone = intOf(props, "waystone");
            d.endlessBestScore = intOf(props, "endless.bestScore");
            d.endlessBestWave = intOf(props, "endless.bestWave");
            d.runs = intOf(props, "runs");
            d.totalKills = intOf(props, "totalKills");
        } catch (Exception e) {
            System.err.println("Could not read save file, starting fresh: " + e);
        }
        return d;
    }

    private static int intOf(Properties props, String key) {
        try {
            return Integer.parseInt(props.getProperty(key, "0").trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public void save() {
        Properties props = new Properties();
        props.setProperty("essence", String.valueOf(essence));
        props.setProperty("totalEssence", String.valueOf(totalEssence));
        for (Upgrade u : Upgrade.values()) {
            props.setProperty("upgrade." + u.name(), String.valueOf(upgrades[u.ordinal()]));
        }
        for (AnimalType t : AnimalType.values()) {
            if (heroKills[t.ordinal()] > 0) {
                props.setProperty("hero.kills." + t.name(), String.valueOf(heroKills[t.ordinal()]));
            }
            if (heroDeployed[t.ordinal()]) {
                props.setProperty("hero.deployed." + t.name(), "true");
            }
        }
        for (int i = 0; i < bossDefeated.length; i++) {
            props.setProperty("boss." + i, String.valueOf(bossDefeated[i]));
        }
        props.setProperty("victories", String.valueOf(victories));
        props.setProperty("cycle", String.valueOf(cycle));
        props.setProperty("waystone", String.valueOf(waystone));
        props.setProperty("endless.bestScore", String.valueOf(endlessBestScore));
        props.setProperty("endless.bestWave", String.valueOf(endlessBestWave));
        props.setProperty("runs", String.valueOf(runs));
        props.setProperty("totalKills", String.valueOf(totalKills));
        try {
            Path p = path();
            Path tmp = p.resolveSibling(FILE + ".tmp");
            try (OutputStream out = Files.newOutputStream(tmp)) {
                props.store(out, "JeuNerveux save");
            }
            Files.move(tmp, p, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            System.err.println("Could not write save file: " + e);
        }
    }

    /** Furthest zone reachable: every boss before it is defeated (waystones up to it are open). */
    public int furthestZone(int zones) {
        int z = 0;
        while (z < zones - 1 && z < bossDefeated.length && bossDefeated[z]) {
            z++;
        }
        return z;
    }

    /** Waystone the next adventure starts at (clamped to the unlocked ones). */
    public int startZone(int zones) {
        return Math.max(0, Math.min(waystone, furthestZone(zones)));
    }

    /** Reset everything (used by the "reset progress" button). */
    public void reset() {
        SaveData fresh = new SaveData();
        essence = fresh.essence;
        totalEssence = 0;
        java.util.Arrays.fill(upgrades, 0);
        java.util.Arrays.fill(heroKills, 0);
        java.util.Arrays.fill(heroDeployed, false);
        java.util.Arrays.fill(bossDefeated, false);
        victories = 0;
        cycle = 0;
        waystone = 0;
        endlessBestScore = 0;
        endlessBestWave = 0;
        runs = 0;
        totalKills = 0;
        save();
    }
}
