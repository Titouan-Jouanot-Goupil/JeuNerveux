package com.example.app.game;

import com.example.app.core.Lang;
import com.example.app.core.Phrases;
import com.example.app.utils.FileUtils;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The words of the story, {@code story.properties}: changed without touching the code. The user's game folder first, else the game's own
 * resources, as creatures.csv.
 */
public final class Story {

    public static final String FILE = "story.properties";
    private static final Map<String, String> WRITTEN = read("");
    /** The line of an answer: what holds for it, its words, what comes next. */
    private static final Pattern ANSWER = Pattern.compile("((?:\\[[^\\]]*]\\s*)?)(.*?)(\\s*>.*)");
    private static Map<String, String> texts = WRITTEN;

    private Story() {
    }

    private static Map<String, String> read(String folder) {
        try (InputStream in = FileUtils.loadFile(folder, FILE)) {
            return FileUtils.properties(in);
        } catch (IOException e) {
            System.out.println("[STORY] " + FILE + " cannot be read: " + e.getMessage());
            return Map.of();
        }
    }

    /**
     * From now on in the language of now: its own file has the words, the game's has what they do. A line that is not told there stays in
     * English.
     */
    static void speak() {
        String folder = Language.now().folder;
        texts = WRITTEN;
        if (!folder.isEmpty()) {
            texts = new HashMap<>(WRITTEN);
            read(folder).forEach((key, told) -> texts.computeIfPresent(key, (k, english) -> withWords(english, Phrases.typeset(told))));
        }
    }

    /** The line with these words in place of its own. */
    private static String withWords(String english, String words) {
        Matcher answer = ANSWER.matcher(english);
        return answer.matches() ? answer.group(1) + words + answer.group(3) : Lang.own(words);
    }

    /** The text of that key; the key itself when the file has none, so that the hole is seen. */
    public static String text(String key) {
        return texts.getOrDefault(key, key);
    }

    /** That text as a number; 10, and a word in the log, when a player's own copy of the file has none there. */
    static double number(String key) {
        try {
            return Double.parseDouble(text(key).trim());
        } catch (NumberFormatException e) {
            System.out.println("[STORY] " + key + " is no number: 10 instead");
            return 10;
        }
    }

    /** The same, with these in the places {0}, {1}... */
    public static String text(String key, String... with) {
        String text = text(key);
        for (int i = 0; i < with.length; i++) {
            text = text.replace("{" + i + "}", with[i]);
        }
        return Lang.asIs(text);
    }

    /** The keys that start like this. */
    static List<String> keys(String start) {
        return texts.keySet().stream().filter(k -> k.startsWith(start)).sorted().toList();
    }

    public static boolean has(String key) {
        return texts.containsKey(key);
    }
}
