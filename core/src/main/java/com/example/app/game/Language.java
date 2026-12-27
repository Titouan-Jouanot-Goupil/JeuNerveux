package com.example.app.game;

import com.example.app.core.Lang;
import com.example.app.core.Phrases;
import com.example.app.utils.FileUtils;
import com.example.app.utils.GameVersion;
import com.example.app.utils.SafeFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;

/** The languages of the game, and the one the player chose. Kept in the saves folder (language.properties), the same for every save. */
public enum Language {
    ENGLISH("English", ""), FRENCH("Français", "fr");

    private static final String FILE = "language.properties", KEY = "language";
    private static Language now = ENGLISH;

    /** Its name, in itself. */
    public final String label;
    /** Where its files are: texts.txt, names.txt, story.properties, words.md. English: beside the game's other files, no texts nor names. */
    final String folder;

    Language(String label, String folder) {
        this.label = label;
        this.folder = folder;
    }

    public static Language now() {
        return now;
    }

    /** The next one of the list. */
    public Language other() {
        return values()[(ordinal() + 1) % values().length];
    }

    private static Path file() throws IOException {
        return SaveData.dir().resolve(FILE);
    }

    /**
     * The language kept. When the player has not chosen yet, the one the program was packed with (-Djn.first, desktop-gdx/build.gradle), else
     * English; English too for a wrong word.
     */
    public static void load() {
        Language kept = ENGLISH;
        try {
            String word = System.getProperty("jn.language", SafeFile.properties(file()).getProperty(KEY, System.getProperty("jn.first", ""))).trim();
            for (Language l : values()) {
                kept = l.name().equalsIgnoreCase(word) ? l : kept;
            }
        } catch (IOException e) {
            System.err.println("Could not read the language, the game is in English: " + e);
        }
        kept.speak();
    }

    /** From now on in this language; false when the choice could not be kept. */
    public boolean choose() {
        speak();
        Properties p = new Properties();
        p.setProperty(KEY, now.name().toLowerCase(Locale.ROOT));
        try {
            SafeFile.write(file(), false, out -> p.store(out, GameVersion.NAME + " language (english or french)"));
            return true;
        } catch (IOException e) {
            System.err.println("Could not write the language: " + e);
            return false;
        }
    }

    /** The game in this language, without keeping the choice; in English when its files cannot be read. */
    public void speak() {
        now = this;
        try {
            Lang.speak(folder.isEmpty() ? null : new Phrases(read("texts.txt"), read("names.txt")));
        } catch (IOException e) {
            System.err.println("The game's texts cannot be read, it stays in English: " + e);
            now = ENGLISH;
            Lang.speak(null);
        }
        Story.speak();
        Words.speak();
    }

    private String read(String name) throws IOException {
        try (InputStream in = FileUtils.loadFile(folder, name)) {
            return FileUtils.text(in);
        }
    }
}
