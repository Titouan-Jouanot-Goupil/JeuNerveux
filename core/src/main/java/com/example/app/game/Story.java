package com.example.app.game;

import com.example.app.utils.FileUtils;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;

/**
 * The words of the story, {@code story.properties}: changed without touching the code. The user's game folder first, else the game's own
 * resources, as creatures.csv.
 */
public final class Story {

    public static final String FILE = "story.properties";
    private static final Map<String, String> TEXTS = read();

    private Story() {
    }

    private static Map<String, String> read() {
        try (InputStream in = FileUtils.loadFile("", FILE)) {
            return FileUtils.properties(in);
        } catch (IOException e) {
            System.out.println("[STORY] " + FILE + " cannot be read: " + e.getMessage());
            return Map.of();
        }
    }

    /** The text of that key; the key itself when the file has none, so that the hole is seen. */
    public static String text(String key) {
        return TEXTS.getOrDefault(key, key);
    }

    /** The same, with these in the places {0}, {1}... */
    public static String text(String key, String... with) {
        String text = text(key);
        for (int i = 0; i < with.length; i++) {
            text = text.replace("{" + i + "}", with[i]);
        }
        return text;
    }

    /** The keys that start like this. */
    static List<String> keys(String start) {
        return TEXTS.keySet().stream().filter(k -> k.startsWith(start)).sorted().toList();
    }

    public static boolean has(String key) {
        return TEXTS.containsKey(key);
    }
}
