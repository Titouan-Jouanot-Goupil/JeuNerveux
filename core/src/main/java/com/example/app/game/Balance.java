package com.example.app.game;

import com.example.app.utils.FileUtils;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

/**
 * The spawn numbers' file, {@code balance.properties} (5.3.2, the user chose "Balance values": species and spawn numbers
 * tuned without code; the balance editor, editors/configs/balance.properties, writes it next to creatures.csv). Read once
 * when the game starts, like creatures.csv: the user's game folder first, else the game's own resources;
 * {@code -Djn.balance=<file>} reads another file. A missing or wrong line keeps the value in the code.
 */
public final class Balance {

    public static final String FILE = "balance.properties";
    private static final Map<String, String> values = read();

    private Balance() {
    }

    private static Map<String, String> read() {
        String forced = System.getProperty("jn.balance");
        Properties p = new Properties();
        try (InputStream in = forced != null ? Files.newInputStream(Path.of(forced)) : FileUtils.loadFile("", FILE)) {
            p.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (IOException e) {
            return Map.of();
        }
        Map<String, String> m = new HashMap<>();
        for (String k : p.stringPropertyNames()) {
            m.put(k, p.getProperty(k).trim());
        }
        return m;
    }

    /** A number between min and max; the default if missing or wrong (a wrong one is reported). */
    public static double number(String key, double def, double min, double max) {
        String v = values.get(key);
        if (v == null || v.isEmpty()) {
            return def;
        }
        try {
            double d = Double.parseDouble(v);
            if (d >= min && d <= max) {
                return d;
            }
        } catch (NumberFormatException e) {
            // reported below
        }
        System.out.println("[BALANCE] " + key + " = " + v + ": not a number from " + min + " to " + max + ", kept " + def);
        return def;
    }

    /** A whole number between min and max; the default if missing or wrong. */
    public static int whole(String key, int def, int min, int max) {
        double d = number(key, def, min, max);
        if (d != Math.rint(d)) {
            System.out.println("[BALANCE] " + key + " = " + values.get(key) + ": not a whole number, kept " + def);
            return def;
        }
        return (int) d;
    }
}
