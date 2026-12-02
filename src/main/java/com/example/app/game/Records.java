package com.example.app.game;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;

/**
 * What is shared by every save: the Endless Survival records (Endless always starts fresh, without a save)
 * and the last save slot played. Stored in the saves folder as records.properties.
 */
public final class Records {

    private static final String FILE = "records.properties";
    private static Records instance;

    public int endlessBestScore;
    public int endlessBestWave;
    public int endlessRuns;
    public int lastSlot;

    private Records() {
    }

    public static Records get() {
        if (instance == null) {
            instance = load();
        }
        return instance;
    }

    private static Records load() {
        Records r = new Records();
        try {
            Path p = SaveData.dir().resolve(FILE);
            if (Files.exists(p)) {
                Properties props = new Properties();
                try (InputStream in = Files.newInputStream(p)) {
                    props.load(in);
                }
                r.endlessBestScore = intOf(props, "endless.bestScore");
                r.endlessBestWave = intOf(props, "endless.bestWave");
                r.endlessRuns = intOf(props, "endless.runs");
                r.lastSlot = intOf(props, "lastSlot");
            }
        } catch (Exception e) {
            System.err.println("Could not read the records: " + e);
        }
        return r;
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
        props.setProperty("endless.bestScore", String.valueOf(endlessBestScore));
        props.setProperty("endless.bestWave", String.valueOf(endlessBestWave));
        props.setProperty("endless.runs", String.valueOf(endlessRuns));
        props.setProperty("lastSlot", String.valueOf(lastSlot));
        try {
            Path p = SaveData.dir().resolve(FILE);
            Path tmp = p.resolveSibling(FILE + ".tmp");
            try (OutputStream out = Files.newOutputStream(tmp)) {
                props.store(out, "JeuNerveux records");
            }
            Files.move(tmp, p, StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            System.err.println("Could not write the records: " + e);
        }
    }
}
