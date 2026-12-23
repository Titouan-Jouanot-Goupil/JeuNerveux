package editors.creature;

import editors.pixel.Drawing;
import editors.pixel.Sheet;
import editors.table.Table;

import java.awt.Component;
import java.io.IOException;
import java.nio.file.Path;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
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

    Sheet.Read of(Table.Row r) throws IOException {
        return Sheet.read(folder, keys.get(r), strips);
    }

    void delete(Table.Row r) throws IOException {
        Sheet.delete(folder, keys.get(r));
    }

    private Map<String, String> renamed(Table table) {
        Map<String, String> out = new LinkedHashMap<>();
        for (Table.Row r : table.rows) {
            if (has(r) && !key(r).equals(table.key(r))) {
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
