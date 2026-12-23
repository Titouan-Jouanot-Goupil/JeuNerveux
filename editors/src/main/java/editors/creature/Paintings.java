package editors.creature;

import editors.pixel.Drawing;
import editors.pixel.Sheet;
import editors.table.Table;

import java.awt.Component;
import java.io.IOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The paintings on disk, each under the key its row had when the table was last read or saved: a row renamed or deleted since
 * takes its painting along at the next save, not before.
 */
final class Paintings {

    private final Path folder;
    private final Map<String, Double> strips;
    private final Map<Table.Row, String> keys = new IdentityHashMap<>();

    Paintings(Path folder, Map<String, Double> strips) {
        this.folder = folder;
        this.strips = strips;
    }

    /** The table was just read or saved: its keys are those on disk. */
    void read(Table table) {
        keys.clear();
        table.rows.forEach(r -> keys.put(r, table.key(r)));
    }

    /** The key a row has on disk; null for a row never saved. */
    String key(Table.Row r) {
        return keys.get(r);
    }

    boolean has(Table.Row r) {
        return keys.containsKey(r) && Sheet.exists(folder, keys.get(r));
    }

    /** Null when each row can have a painting of its own on any system, else why not. */
    static String problem(Table table) {
        Map<String, String> seen = new HashMap<>();
        for (Table.Row r : table.rows) {
            String key = table.key(r), other = seen.put(key.toLowerCase(Locale.ROOT), key);
            if (!Sheet.mayName(key)) {
                return "\"" + key + "\" cannot be the name of a file: no \\ / : * ? \" < > | and no dot or space at the end";
            }
            if (other != null) {
                return key + " and " + other + " differ by their capitals only: their paintings would be the same file";
            }
        }
        return null;
    }

    /** True while a row renamed or deleted has its painting under the name it had: the next save moves or deletes it. */
    boolean behind(Table table) {
        return !renamed(table).isEmpty() || !gone(table).isEmpty();
    }

    /** Opens a row's painting to change it; null when it has none. */
    Sheet.Read open(Table.Row r) throws IOException {
        String key = keys.get(r);
        if (key == null || !Sheet.mayName(key)) {
            return null;
        }
        Sheet.opens(folder, key);
        try {
            return has(r) ? of(r) : null;
        } catch (IOException | RuntimeException e) {
            Sheet.notRead(folder, key);
            throw e;
        }
    }

    Sheet.Read of(Table.Row r) throws IOException {
        return Sheet.read(folder, keys.get(r), strips);
    }

    void delete(Table.Row r) throws IOException {
        Sheet.delete(folder, keys.get(r));
    }

    private Map<String, String> renamed(Table table) {
        Map<String, String> out = new LinkedHashMap<>();
        for (Table.Row r : table.rows) {
            if (key(r) != null && !key(r).equals(table.key(r)) && has(r)) {
                out.put(key(r), table.key(r));
            }
        }
        return out;
    }

    private List<Table.Row> gone(Table table) {
        return keys.keySet().stream().filter(r -> !table.rows.contains(r) && has(r)).toList();
    }

    /** True when the files of the rows renamed, and of the one painted (or null), may be written. */
    boolean mayWrite(Component parent, Table table, Table.Row painted) {
        return renamed(table).values().stream().allMatch(k -> Sheet.mayWrite(parent, folder, k))
                && (painted == null || Sheet.mayWrite(parent, folder, table.key(painted)));
    }

    /** The paintings of the rows deleted go, those of the rows renamed change names. */
    void follow(Table table) throws IOException {
        for (Table.Row r : gone(table)) {
            delete(r);
        }
        Sheet.rename(folder, renamed(table));
        read(table);
    }

    /** Writes a row's painting; an empty one takes the painting away. */
    void write(Table.Row r, Drawing d, Map<String, String> options) throws IOException {
        if (d.blank()) {
            delete(r);
        } else {
            Sheet.write(folder, keys.get(r), d, options, "Painted in the creature designer: first frame, frames, frames a second");
        }
    }
}
