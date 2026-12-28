package com.example.app.game;

import com.example.app.utils.GameVersion;
import com.example.app.utils.SafeFile;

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
            Properties props = SafeFile.properties(SaveData.dir().resolve(FILE));
            r.endlessBestScore = intOf(props, "endless.bestScore");
            r.endlessBestWave = intOf(props, "endless.bestWave");
            r.endlessRuns = intOf(props, "endless.runs");
            r.lastSlot = intOf(props, "lastSlot");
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
            SafeFile.write(SaveData.dir().resolve(FILE), true, out -> props.store(out, GameVersion.NAME + " records"));
            SaveData.wrote(true);
        } catch (Exception e) {
            SaveData.wrote(false);
            System.err.println("Could not write the records: " + e);
        }
    }
}
