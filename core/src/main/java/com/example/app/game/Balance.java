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
import java.util.Objects;
import java.util.Properties;
import java.util.TreeSet;

/**
 * The spawn numbers' file, {@code balance.properties} (the user chose "Balance values": species and spawn numbers tuned without
 * code; the creature designer, editors/configs/balance.properties, writes it next to creatures.csv). Read once when the game
 * starts, like creatures.csv: the user's game folder first, else the game's own resources; {@code -Djn.balance=<file>} reads
 * another file. A missing or wrong line keeps the value in the code.
 * <p>
 * Debug mode: a save of the project's file shows in the running game (debug.LiveFiles reads it off the game thread, {@link
 * #apply} gives the numbers to the game), as if the game had started with it.
 */
public final class Balance {

    public static final String FILE = "balance.properties";
    private static Map<String, String> values = start();

    private Balance() {
    }

    private static Map<String, String> start() {
        String forced = System.getProperty("jn.balance");
        try (InputStream in = forced != null ? Files.newInputStream(Path.of(forced)) : FileUtils.loadFile("", FILE)) {
            return parse(in);
        } catch (IOException e) {
            return Map.of();
        }
    }

    /** Debug mode, off the game thread (debug.LiveFiles): the file's values, to {@link #apply} on the game thread. */
    public static Map<String, String> read(Path file) throws IOException {
        try (InputStream in = Files.newInputStream(file)) {
            return parse(in);
        }
    }

    /**
     * Game thread, between two steps: the file's new values given to what reads them (spawns, Endless waves, elites);
     * the next pack, wave or elite draw uses them. Prints the lines that changed.
     */
    public static void apply(Map<String, String> read) {
        Map<String, String> old = values;
        values = read;
        OpenWorldSpawner.balance();
        EndlessMode.balance();
        World.balance();
        StringBuilder changed = new StringBuilder();
        TreeSet<String> keys = new TreeSet<>(old.keySet());
        keys.addAll(read.keySet());
        for (String k : keys) {
            String a = old.get(k), b = read.get(k);
            if (!Objects.equals(a, b)) {
                changed.append(changed.isEmpty() ? "" : ", ").append(k).append(' ')
                        .append(a == null ? "(none)" : a).append(" -> ").append(b == null ? "(none)" : b);
            }
        }
        System.out.println("[BALANCE] " + FILE + " read again: " + (changed.isEmpty() ? "no number changed" : changed));
    }

    private static Map<String, String> parse(InputStream in) throws IOException {
        Properties p = new Properties();
        p.load(new InputStreamReader(in, StandardCharsets.UTF_8));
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
