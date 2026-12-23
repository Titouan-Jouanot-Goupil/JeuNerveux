package editors.tile;

import java.util.ArrayList;
import java.util.List;

/** A text of {@code key = value} lines changed line by line: its comments and its order stay. */
final class TileText {

    private final List<String> lines;

    TileText(String text) {
        lines = new ArrayList<>(text.lines().toList());
    }

    private static String key(String line) {
        int at = line.indexOf('=');
        return at < 0 || line.startsWith("#") ? null : line.substring(0, at).trim();
    }

    private int at(String key) {
        for (int i = 0; i < lines.size(); i++) {
            if (key.equals(key(lines.get(i)))) {
                return i;
            }
        }
        return -1;
    }

    String get(String key, String none) {
        int i = at(key);
        return i < 0 ? none : lines.get(i).substring(lines.get(i).indexOf('=') + 1).trim();
    }

    /** The keys that start so, in the order of the text. */
    List<String> keys(String start) {
        return lines.stream().map(TileText::key).filter(k -> k != null && k.startsWith(start)).toList();
    }

    /** A new key goes after the last one of its family ({@code height.}, {@code zone.}), under its comment if it is the first. */
    void set(String key, String value) {
        String line = key + " = " + value, family = key.substring(0, key.indexOf('.') + 1);
        int i = at(key);
        if (i >= 0) {
            lines.set(i, line);
            return;
        }
        int after = -1;
        for (int k = 0; k < lines.size(); k++) {
            boolean told = after >= 0 && after == k - 1 && lines.get(k).startsWith("# ");     // the rest of its comment
            if (key(lines.get(k)) != null && key(lines.get(k)).startsWith(family) || lines.get(k).startsWith("# " + family) || told) {
                after = k;
            }
        }
        lines.add(after < 0 ? lines.size() : after + 1, line);
    }

    void remove(String key) {
        lines.removeIf(l -> key.equals(key(l)));
    }

    String text() {
        return String.join("\n", lines) + "\n";
    }
}
