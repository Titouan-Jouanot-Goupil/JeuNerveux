package com.example.app.game;

import com.example.app.utils.FileUtils;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * How things are called: the list of {@code words.md}, one page a section ({@code ## Name}), one word a line of its table. The one list
 * for the game, its documents and whoever works on it.
 */
public final class Words {

    /** A word and what it is. */
    public record Entry(String word, String meaning) {
    }

    public record Page(String title, List<Entry> entries) {
    }

    public static final String FILE = "words.md";
    private static List<Page> pages;

    private Words() {
    }

    /** The pages, read once; none if the file cannot be read. */
    public static synchronized List<Page> pages() {
        if (pages == null) {
            try (InputStream in = FileUtils.loadFile(FILE)) {
                pages = parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            } catch (IOException e) {
                System.err.println("The game's words cannot be read: " + e);
                pages = List.of();
            }
        }
        return pages;
    }

    private static List<Page> parse(String text) {
        List<Page> all = new ArrayList<>();
        List<Entry> entries = null;
        for (String line : text.split("\\R")) {
            if (line.startsWith("## ")) {
                entries = new ArrayList<>();
                all.add(new Page(line.substring(3).trim(), entries));
            } else if (line.startsWith("| ") && entries != null && !line.startsWith("| Word |")) {
                String[] cells = line.split("\\|");
                entries.add(new Entry(cells[1].trim(), cells[2].trim()));
            }
        }
        return all;
    }
}
