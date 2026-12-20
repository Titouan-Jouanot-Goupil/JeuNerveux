package com.example.app.core;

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
 * The UI's own file, {@code ui.properties} (5.3.1, the user: "the ui (style, what is shown and when)"; the UI editor,
 * editors/configs/ui.properties, writes it): the menus' colours and text sizes ({@link Ui}, {@link TextStyle}) and when
 * each panel or HUD part shows (game.Shown). A missing key keeps the value in the code, so the game runs without it.
 * <p>
 * Read from src/main/resources when the game runs from the project folder (gradlew run: the file the editor saves; while
 * the debug mode is available, debug.LiveFiles reads it again off the game thread within a second of a save, 5.4.2), else
 * from the user's game folder or the game's own resources (FileUtils.loadFile).
 */
public final class UiFile {

    public static final String FILE = "ui.properties";
    private static Map<String, String> values = new HashMap<>();
    private static Path live;
    /** Grows at each reading, so what was made from the file (game.Shown's rules) knows when to read it again. */
    private static int version;

    static {
        load();
    }

    private UiFile() {
    }

    public static int version() {
        return version;
    }

    /** Reads the file (the values are kept as they are if it cannot be read). */
    public static synchronized void load() {
        // -Djn.ui=<file>: another file, watched the same way (tests, trying a style without touching the project's)
        String forced = System.getProperty("jn.ui");
        live = forced != null && Files.isRegularFile(Path.of(forced)) ? Path.of(forced) : null;
        for (String dir : new String[]{"src/main/resources", "../src/main/resources"}) {
            if (live != null) {
                break;
            }
            Path p = Path.of(dir, FILE);
            if (Files.isRegularFile(p)) {
                live = p;
                break;
            }
        }
        try (InputStream in = live != null ? Files.newInputStream(live) : FileUtils.loadFile("", FILE)) {
            values = parse(in);
        } catch (IOException e) {
            return;
        }
        version++;
    }

    /** The project's file the editor saves (-Djn.ui or src/main/resources), watched in the debug mode; null if none. */
    public static Path live() {
        return live;
    }

    /** Debug mode, off the game thread (debug.LiveFiles): the file's values, to {@link #apply} on the game thread. */
    public static Map<String, String> read(Path file) throws IOException {
        try (InputStream in = Files.newInputStream(file)) {
            return parse(in);
        }
    }

    /** Game thread, between two steps: the values read again, the menus given their new colours and sizes. */
    public static void apply(Map<String, String> read) {
        values = read;
        version++;
        Ui.restyle();
        TextStyle.resize();
        System.out.println("[UI] " + FILE + " read again");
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

    public static String get(String key, String def) {
        String v = values.get(key);
        return v == null || v.isEmpty() ? def : v;
    }

    /** A colour written RRGGBB, or RRGGBBAA with its opacity (00 clear to FF solid); the default if missing or wrong. */
    public static Rgb color(String key, Rgb def) {
        String v = get(key, null);
        if (v == null) {
            return def;
        }
        v = v.replace("#", "");
        try {
            if (v.length() == 6) {
                int rgb = Integer.parseInt(v, 16);
                return Rgb.of(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255);
            }
            if (v.length() == 8) {
                long x = Long.parseLong(v, 16);
                return Rgb.of((int) (x >> 24 & 255), (int) (x >> 16 & 255), (int) (x >> 8 & 255), (int) (x & 255));
            }
        } catch (NumberFormatException e) {
            // the default
        }
        System.out.println("[UI] " + key + " = " + v + ": not a colour (RRGGBB or RRGGBBAA), kept the default");
        return def;
    }

    /** A whole number between min and max; the default if missing or wrong. */
    public static int number(String key, int def, int min, int max) {
        String v = get(key, null);
        if (v == null) {
            return def;
        }
        try {
            return Math.max(min, Math.min(max, Integer.parseInt(v)));
        } catch (NumberFormatException e) {
            System.out.println("[UI] " + key + " = " + v + ": not a number, kept the default");
            return def;
        }
    }
}
