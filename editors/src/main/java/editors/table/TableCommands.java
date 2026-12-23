package editors.table;

import editors.common.EditorConfig;
import editors.settings.SettingsEditor;

import java.io.IOException;
import java.util.List;

/**
 * A table and its settings without a window, for scripts: {@code --check} (every wrong cell; 1 if any), {@code --set <row key>
 * <column>=<value> ...} (saves only if every value fits), {@code --settings --list} and {@code --settings --set key=value ...}.
 */
public final class TableCommands {

    private TableCommands() {
    }

    /** @return how the program ends: 0 done, 1 something is wrong, 2 the command is not one */
    public static int run(EditorConfig config, List<String> args) throws Exception {
        return switch (args.getFirst()) {
            case "--check" -> check(Table.read(config));
            case "--set" -> args.size() < 3 ? say(2, "--set <key> <column>=<value> ...") : set(Table.read(config), args.get(1), args.subList(2, args.size()));
            case "--settings" -> !config.has("settings") ? say(2, "No settings file in the config")
                    : args.size() < 2 ? say(2, "--settings --list | --set key=value ...")
                    : SettingsEditor.headless(config.path("settings"), args.subList(1, args.size()));
            default -> say(2, "Unknown option " + args.getFirst() + " (--check, --set, --settings)");
        };
    }

    private static int say(int end, String line) {
        System.out.println(line);
        return end;
    }

    private static int check(Table t) {
        List<String> p = t.problems();
        p.forEach(System.out::println);
        return say(p.isEmpty() ? 0 : 1, t.rows.size() + " rows, " + t.columns.size() + " columns, " + p.size() + " problems");
    }

    private static int set(Table t, String key, List<String> values) throws IOException {
        Table.Row r = t.row(key);
        if (r == null) {
            return say(1, "No row has the key " + key);
        }
        int bad = 0;
        for (String kv : values) {
            int eq = kv.indexOf('='), col = eq > 0 ? t.column(kv.substring(0, eq).trim()) : -1;
            String why = "no such column";
            if (col >= 0) {
                t.set(r, col, kv.substring(eq + 1));
                why = t.problem(r, col);
            }
            bad += why == null ? 0 : say(1, kv + ": " + why);
        }
        if (bad > 0) {
            return say(1, "Nothing saved.");
        }
        t.save();
        return say(0, "Saved " + t.file);
    }
}
