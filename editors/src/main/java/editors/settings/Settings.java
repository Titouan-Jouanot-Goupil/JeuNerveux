package editors.settings;

import editors.common.OpenFiles;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * A {@code.properties} file that describes its own settings with comment lines (the project writes them once):
 * <pre>
 *   # @group Colours            a tab, for this setting and the next ones
 *   # Gold: titles               the last plain comment line above a setting says what it is
 *   # @type colour               colour (RRGGBB), colour+alpha (RRGGBBAA), int 1..9, number 0..1, choice a b c,
 *   color.gold = FFD250          flags a b c (any of them, joined by |; none: never; always: the others add nothing), bool, text
 *   # @word hut at a camp hut    anywhere: how the form writes a word of the flags, never included
 * </pre>
 * Other comment lines of a group's first block are the group's note. Saving changes only the values: every comment,
 * blank line and the order stay as they are.
 */
final class Settings {

    enum Kind { COLOUR, COLOUR_ALPHA, INT, NUMBER, CHOICE, FLAGS, BOOL, TEXT }

    static final class Setting {
        final String key;
        final String group;
        final String description;
        final Kind kind;
        final double min, max;
        final List<String> words;
        final int line;
        String original;
        String value;

        Setting(String key, String group, String description, Kind kind, double min, double max, List<String> words, int line,
                String value) {
            this.key = key;
            this.group = group;
            this.description = description;
            this.kind = kind;
            this.min = min;
            this.max = max;
            this.words = words;
            this.line = line;
            this.original = value;
            this.value = value;
        }

        boolean changed() {
            return !value.equals(original);
        }

        /** Null if the value fits the type, else why not. */
        String problem(String v) {
            String s = v.trim();
            try {
                switch (kind) {
                    case COLOUR, COLOUR_ALPHA -> {
                        int len = kind == Kind.COLOUR ? 6 : 8;
                        if (s.length() != len || !s.matches("[0-9A-Fa-f]+")) {
                            return "write " + len + " hex digits (" + (kind == Kind.COLOUR ? "RRGGBB" : "RRGGBBAA") + ")";
                        }
                    }
                    case INT -> {
                        long n = Long.parseLong(s);
                        if (n < min || n > max) {
                            return "between " + (long) min + " and " + (long) max;
                        }
                    }
                    case NUMBER -> {
                        double n = Double.parseDouble(s);
                        if (n < min || n > max) {
                            return "between " + num(min) + " and " + num(max);
                        }
                    }
                    case CHOICE -> {
                        if (!words.contains(s)) {
                            return "one of " + String.join(", ", words);
                        }
                    }
                    case FLAGS -> {
                        for (String w : s.split("\\|")) {
                            if (!w.isBlank() && !w.trim().equals("never") && !words.contains(w.trim())) {
                                return w.trim() + " is not one of " + String.join(", ", words);
                            }
                        }
                    }
                    case BOOL -> {
                        if (!s.equals("true") && !s.equals("false")) {
                            return "true or false";
                        }
                    }
                    default -> {
                    }
                }
            } catch (NumberFormatException e) {
                return "not a number";
            }
            return null;
        }

        String typeText() {
            return switch (kind) {
                case COLOUR -> "colour RRGGBB";
                case COLOUR_ALPHA -> "colour RRGGBBAA";
                case INT -> "int " + (long) min + ".." + (long) max;
                case NUMBER -> "number " + num(min) + ".." + num(max);
                case CHOICE -> "choice " + String.join(" ", words);
                case FLAGS -> "flags " + String.join(" ", words);
                case BOOL -> "bool";
                case TEXT -> "text";
            };
        }
    }

    static String num(double d) {
        return d == Math.rint(d) && Math.abs(d) < 1e15 ? String.valueOf((long) d) : String.valueOf(d);
    }

    final Path file;
    private final List<String> lines;
    /** The file's own line ending, kept on save. */
    private String newline = System.lineSeparator();
    private boolean endsWithNewline = true;
    final List<Setting> settings = new ArrayList<>();
    final Map<String, String> groupNotes = new LinkedHashMap<>();
    private final Map<String, String> wordTexts = new LinkedHashMap<>();

    private Settings(Path file, List<String> lines) {
        this.file = file;
        this.lines = lines;
    }

    static Settings read(Path file) throws IOException {
        return OpenFiles.read(file, Settings::load);
    }

    private static Settings load(Path file) throws IOException {
        String text = Files.readString(file, StandardCharsets.UTF_8);
        Settings s = new Settings(file, new ArrayList<>(List.of(text.split("\r?\n", -1))));
        if (!s.lines.isEmpty() && s.lines.getLast().isEmpty()) {
            s.lines.removeLast();
        } else {
            s.endsWithNewline = false;
        }
        s.newline = text.contains("\r\n") ? "\r\n" : text.contains("\n") ? "\n" : System.lineSeparator();
        s.parse();
        return s;
    }

    private void parse() {
        String group = "Settings";
        List<String> block = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            String t = lines.get(i).trim();
            if (t.isEmpty()) {
                block.clear();
                continue;
            }
            if (t.startsWith("#") || t.startsWith("!")) {
                String c = t.substring(1).trim();
                if (c.startsWith("@group")) {
                    group = c.substring(6).trim();
                    groupNotes.putIfAbsent(group, "");
                    block.clear();
                    block.add("@group");
                } else if (c.startsWith("@word ")) {
                    String[] w = c.split("\\s+", 3);
                    if (w.length == 3) {
                        wordTexts.put(w[1], w[2]);
                    }
                } else {
                    block.add(c);
                }
                continue;
            }
            int eq = indexOfSeparator(t);
            if (eq < 0) {
                block.clear();
                continue;
            }
            String key = t.substring(0, eq).trim(), value = t.substring(eq + 1).trim();
            String type = "text", description = "";
            List<String> notes = new ArrayList<>();
            boolean afterGroup = false;
            for (String c : block) {
                if (c.equals("@group")) {
                    afterGroup = true;
                } else if (c.startsWith("@type")) {
                    type = c.substring(5).trim();
                } else if (!c.startsWith("@")) {
                    if (!description.isEmpty() && afterGroup) {
                        notes.add(description);
                    }
                    description = c;
                }
            }
            if (afterGroup && !notes.isEmpty()) {
                groupNotes.put(group, String.join(" ", notes));
            }
            settings.add(make(key, group, description, type, i, value));
            block.clear();
        }
    }

    private static int indexOfSeparator(String t) {
        int a = t.indexOf('='), b = t.indexOf(':');
        return a < 0 ? b : b < 0 ? a : Math.min(a, b);
    }

    private static Setting make(String key, String group, String description, String type, int line, String value) {
        String[] w = type.trim().split("\\s+");
        String name = w[0].toLowerCase(Locale.ROOT);
        List<String> rest = w.length > 1 ? Arrays.asList(Arrays.copyOfRange(w, 1, w.length)) : List.of();
        Kind kind;
        double min = -Double.MAX_VALUE, max = Double.MAX_VALUE;
        switch (name) {
            case "colour", "color" -> kind = Kind.COLOUR;
            case "colour+alpha", "color+alpha" -> kind = Kind.COLOUR_ALPHA;
            case "int", "number" -> {
                kind = name.equals("int") ? Kind.INT : Kind.NUMBER;
                if (!rest.isEmpty() && rest.getFirst().contains("..")) {
                    String[] r = rest.getFirst().split("\\.\\.");
                    min = Double.parseDouble(r[0]);
                    max = Double.parseDouble(r[1]);
                }
            }
            case "choice" -> kind = Kind.CHOICE;
            case "flags" -> kind = Kind.FLAGS;
            case "bool", "boolean" -> kind = Kind.BOOL;
            default -> kind = Kind.TEXT;
        }
        return new Setting(key, group, description.isEmpty() ? key : description, kind, min, max, rest, line, value);
    }

    /** What the form writes for a word of a setting: the file's @word line, else the word itself. */
    String textOf(String word) {
        return wordTexts.getOrDefault(word, word);
    }

    List<String> groups() {
        List<String> g = new ArrayList<>();
        for (Setting s : settings) {
            if (!g.contains(s.group)) {
                g.add(s.group);
            }
        }
        return g;
    }

    Setting get(String key) {
        for (Setting s : settings) {
            if (s.key.equals(key)) {
                return s;
            }
        }
        return null;
    }

    boolean changed() {
        for (Setting s : settings) {
            if (s.changed()) {
                return true;
            }
        }
        return false;
    }

    /** Writes the file with the new values (only the value part of their lines changes), through a temporary file. */
    void save() throws IOException {
        List<String> out = new ArrayList<>(lines);
        for (Setting s : settings) {
            String old = lines.get(s.line);
            int eq = indexOfSeparator(old);
            String head = old.substring(0, eq + 1);
            out.set(s.line, head + (old.length() > eq + 1 && old.charAt(eq + 1) == ' ' ? " " : "") + s.value.trim());
        }
        OpenFiles.write(file, (String.join(newline, out) + (endsWithNewline ? newline : "")).getBytes(StandardCharsets.UTF_8));
        lines.clear();
        lines.addAll(out);
        for (Setting s : settings) {
            s.original = s.value;
        }
    }
}
