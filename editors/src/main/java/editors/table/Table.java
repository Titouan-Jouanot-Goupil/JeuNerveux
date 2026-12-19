package editors.table;

import editors.common.EditorConfig;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * A table file (CSV and the like): a header line naming the columns, one line per row, comment and blank lines
 * anywhere (kept where they are). The config gives each column a type; saving rewrites only the rows that changed
 * (comments, order, untouched rows and line endings stay as they were). Cells are split on the separator, with no
 * quoting: a value that holds the separator is refused.
 * <p>
 * Column types ({@code column.<name>}): {@code text}, {@code int a..b}, {@code number a..b}, {@code choice a b c},
 * {@code bool}, {@code colour} (RRGGBB), {@code list <sep> a b c} (some of the words, joined by sep),
 * {@code range a..b} (min-max, both whole numbers in a..b), {@code ref} (the key of another row). An empty cell is
 * allowed unless the column is in {@code required}.
 */
final class Table {

    enum Kind { TEXT, INT, NUMBER, CHOICE, BOOL, COLOUR, LIST, RANGE, REF }

    static final class Column {
        final String name;
        final Kind kind;
        final double min, max;
        final List<String> words;
        final String listSep;
        final boolean required;
        final String help;

        Column(String name, String type, boolean required, String help) {
            this.name = name;
            this.required = required;
            this.help = help;
            String[] w = type.trim().isEmpty() ? new String[]{"text"} : type.trim().split("\\s+");
            String k = w[0].toLowerCase(Locale.ROOT);
            List<String> rest = w.length > 1 ? Arrays.asList(Arrays.copyOfRange(w, 1, w.length)) : List.of();
            double lo = -Double.MAX_VALUE, hi = Double.MAX_VALUE;
            String sep = "|";
            List<String> words = rest;
            switch (k) {
                case "int", "number", "range" -> {
                    if (!rest.isEmpty() && rest.getFirst().contains("..")) {
                        String[] r = rest.getFirst().split("\\.\\.");
                        lo = Double.parseDouble(r[0]);
                        hi = Double.parseDouble(r[1]);
                    }
                }
                case "list" -> {
                    sep = rest.isEmpty() ? "|" : rest.getFirst();
                    words = rest.size() > 1 ? rest.subList(1, rest.size()) : List.of();
                }
                default -> {
                }
            }
            this.kind = switch (k) {
                case "int" -> Kind.INT;
                case "number" -> Kind.NUMBER;
                case "choice" -> Kind.CHOICE;
                case "bool", "boolean" -> Kind.BOOL;
                case "colour", "color" -> Kind.COLOUR;
                case "list" -> Kind.LIST;
                case "range" -> Kind.RANGE;
                case "ref" -> Kind.REF;
                default -> Kind.TEXT;
            };
            this.min = lo;
            this.max = hi;
            this.words = words;
            this.listSep = sep;
        }

        String typeText() {
            return switch (kind) {
                case INT -> "int" + bounds();
                case NUMBER -> "number" + bounds();
                case RANGE -> "range min-max" + bounds();
                case CHOICE -> "choice " + String.join(" ", words);
                case LIST -> "list of " + (words.isEmpty() ? "words" : String.join(" ", words)) + " joined by " + listSep;
                case BOOL -> "true or false";
                case COLOUR -> "colour RRGGBB";
                case REF -> "a key of another row";
                case TEXT -> "text";
            } + (required ? ", required" : "");
        }

        private String bounds() {
            return min == -Double.MAX_VALUE ? "" : " " + num(min) + ".." + num(max);
        }
    }

    static final class Row {
        String original;
        int fields;
        final List<String> cells;
        boolean dirty;

        Row(String original, int fields, List<String> cells) {
            this.original = original;
            this.fields = fields;
            this.cells = cells;
        }
    }

    final Path file;
    final String separator;
    final List<Column> columns = new ArrayList<>();
    final int keyColumn;
    /** The file's lines in order: a String for a line kept as it is (comment, blank, header), a Row for a row. */
    private final List<Object> layout = new ArrayList<>();
    final List<Row> rows = new ArrayList<>();
    private String newline = System.lineSeparator();
    private boolean endsWithNewline = true;
    private boolean structureChanged;

    private Table(Path file, String separator, int keyColumn) {
        this.file = file;
        this.separator = separator;
        this.keyColumn = keyColumn;
    }

    static Table read(EditorConfig c) throws IOException {
        Path file = c.path("file");
        String sep = c.get("separator", ",");
        String comment = c.get("comment", "#");
        String text = Files.readString(file, StandardCharsets.UTF_8);
        List<String> lines = new ArrayList<>(List.of(text.split("\r?\n", -1)));
        boolean endsWithNewline = !lines.isEmpty() && lines.getLast().isEmpty();
        if (endsWithNewline) {
            lines.removeLast();
        }
        List<String> header = null;
        List<String> before = new ArrayList<>();
        Table t = null;
        for (String line : lines) {
            String s = line.strip();
            if (s.isEmpty() || s.startsWith(comment)) {
                if (t != null) {
                    t.layout.add(line);
                } else {
                    before.add(line);
                }
                continue;
            }
            if (header == null) {
                header = List.of(s.split(java.util.regex.Pattern.quote(sep), -1));
                String key = c.get("key", header.getFirst());
                int k = Math.max(0, header.indexOf(key));
                t = new Table(file, sep, k);
                t.layout.addAll(before);
                t.layout.add(line);
                Set<String> required = new HashSet<>(Arrays.asList(c.get("required", "").trim().split("\\s+")));
                for (String h : header) {
                    String name = h.trim();
                    t.columns.add(new Column(name, c.get("column." + name, "text"), required.contains(name) || t.columns.size() == k, c.get("help." + name, "")));
                }
                continue;
            }
            String[] f = line.split(java.util.regex.Pattern.quote(sep), -1);
            List<String> cells = new ArrayList<>();
            for (int i = 0; i < Math.max(f.length, header.size()); i++) {
                cells.add(i < f.length ? f[i].trim() : "");
            }
            Row r = new Row(line, f.length, cells);
            t.rows.add(r);
            t.layout.add(r);
        }
        if (t == null) {
            throw new IOException(file.getFileName() + " has no header line");
        }
        t.endsWithNewline = endsWithNewline;
        t.newline = text.contains("\r\n") ? "\r\n" : text.contains("\n") ? "\n" : System.lineSeparator();
        return t;
    }

    String key(Row r) {
        return r.cells.get(keyColumn);
    }

    Row row(String key) {
        for (Row r : rows) {
            if (key(r).equals(key)) {
                return r;
            }
        }
        return null;
    }

    int column(String name) {
        for (int i = 0; i < columns.size(); i++) {
            if (columns.get(i).name.equals(name)) {
                return i;
            }
        }
        return -1;
    }

    void set(Row r, int col, String value) {
        String v = value.trim();
        if (!r.cells.get(col).equals(v)) {
            r.cells.set(col, v);
            r.dirty = true;
        }
    }

    /** A copy of row r, right under it, its key followed by _copy (and a number if needed). */
    Row duplicate(Row r) {
        Row copy = new Row(null, r.fields, new ArrayList<>(r.cells));
        String base = key(r) + "_copy", k = base;
        for (int i = 2; row(k) != null; i++) {
            k = base + i;
        }
        copy.cells.set(keyColumn, k);
        copy.dirty = true;
        rows.add(rows.indexOf(r) + 1, copy);
        layout.add(layout.indexOf(r) + 1, copy);
        structureChanged = true;
        return copy;
    }

    void delete(Row r) {
        rows.remove(r);
        layout.remove(r);
        structureChanged = true;
    }

    boolean changed() {
        if (structureChanged) {
            return true;
        }
        for (Row r : rows) {
            if (r.dirty) {
                return true;
            }
        }
        return false;
    }

    /** Null if the cell fits its column, else why not. */
    String problem(Row r, int col) {
        Column c = columns.get(col);
        String v = r.cells.get(col);
        if (v.contains(separator)) {
            return "holds the separator " + separator;
        }
        if (v.isEmpty()) {
            return c.required ? "required" : null;
        }
        if (col == keyColumn) {
            for (Row o : rows) {
                if (o != r && key(o).equals(v)) {
                    return "another row has this key";
                }
            }
        }
        try {
            switch (c.kind) {
                case INT -> {
                    long n = Long.parseLong(v);
                    if (n < c.min || n > c.max) {
                        return "between " + num(c.min) + " and " + num(c.max);
                    }
                }
                case NUMBER -> {
                    double n = Double.parseDouble(v);
                    if (n < c.min || n > c.max) {
                        return "between " + num(c.min) + " and " + num(c.max);
                    }
                }
                case RANGE -> {
                    String[] p = v.split("-");
                    if (p.length != 2) {
                        return "write min-max";
                    }
                    long a = Long.parseLong(p[0].trim()), b = Long.parseLong(p[1].trim());
                    if (a > b) {
                        return "min above max";
                    }
                    if (a < c.min || b > c.max) {
                        return "from " + num(c.min) + " to " + num(c.max);
                    }
                }
                case CHOICE -> {
                    if (!c.words.contains(v)) {
                        return "one of " + String.join(", ", c.words);
                    }
                }
                case BOOL -> {
                    if (!v.equals("true") && !v.equals("false")) {
                        return "true or false";
                    }
                }
                case COLOUR -> {
                    if (v.length() != 6 || !v.matches("[0-9A-Fa-f]+")) {
                        return "write RRGGBB";
                    }
                }
                case LIST -> {
                    if (!c.words.isEmpty()) {
                        for (String w : v.split(java.util.regex.Pattern.quote(c.listSep), -1)) {
                            if (!c.words.contains(w.trim())) {
                                return w.trim() + " is not one of " + String.join(" ", c.words);
                            }
                        }
                    }
                }
                case REF -> {
                    if (row(v) == null) {
                        return "no row has the key " + v;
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

    /** Every cell that does not fit: "key, column: why". */
    List<String> problems() {
        List<String> out = new ArrayList<>();
        for (Row r : rows) {
            for (int i = 0; i < columns.size(); i++) {
                String why = problem(r, i);
                if (why != null) {
                    out.add(key(r) + ", " + columns.get(i).name + ": " + why);
                }
            }
        }
        return out;
    }

    private String text(Row r) {
        if (!r.dirty && r.original != null) {
            return r.original;
        }
        int n = r.cells.size();
        while (n > r.fields && r.cells.get(n - 1).isEmpty()) {
            n--;
        }
        return String.join(separator, r.cells.subList(0, n));
    }

    /** The file as it is in the editor (unsaved changes included). */
    String content() {
        List<String> out = new ArrayList<>();
        for (Object o : layout) {
            out.add(o instanceof Row r ? text(r) : (String) o);
        }
        return String.join(newline, out) + (endsWithNewline ? newline : "");
    }

    void save() throws IOException {
        Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
        Files.writeString(tmp, content(), StandardCharsets.UTF_8);
        Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        for (Row r : rows) {
            r.original = text(r);
            r.fields = r.original.split(java.util.regex.Pattern.quote(separator), -1).length;
            r.dirty = false;
        }
        structureChanged = false;
    }

    /** How many rows each value of a column has (for the status line). */
    Map<String, Integer> counts(int col) {
        Map<String, Integer> m = new HashMap<>();
        for (Row r : rows) {
            m.merge(r.cells.get(col), 1, Integer::sum);
        }
        return m;
    }

    static String num(double d) {
        return d == Math.rint(d) && Math.abs(d) < 1e15 ? String.valueOf((long) d) : String.valueOf(d);
    }
}
