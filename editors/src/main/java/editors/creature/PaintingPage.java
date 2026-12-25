package editors.creature;

import editors.common.Ask;
import editors.common.EditorConfig;
import editors.common.Fields;
import editors.pixel.Desk;
import editors.pixel.Drawing;
import editors.pixel.Painter;
import editors.pixel.PictureList;
import editors.pixel.Pixels;
import editors.pixel.Sheet;
import editors.table.Table;

import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JToolBar;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** One creature of the table: painted square by square and frame by frame, moving in a preview, with its row's numbers. */
@SuppressWarnings("serial")
final class PaintingPage extends JPanel {

    /** The window around the page. */
    interface Owner {
        void say(String line);

        /** Something is to save, or another creature is open: for the window's title. */
        void changed();

        boolean save();
    }

    private final EditorConfig config;
    private final Owner owner;
    private Table table;
    private final Paintings paintings;
    private final Map<String, Double> strips = new LinkedHashMap<>();
    private final Options options;
    /** The animations of steps, each with the option that says how far a round of them goes. */
    private final Map<String, String> steps = new LinkedHashMap<>();
    private final FeetPage feet;
    private final Looks looks;
    private final JTabbedPane tabs = new JTabbedPane();
    private final Painter painter;
    private final PictureList list;
    private final Numbers numbers;
    private Table.Row row;
    /** The first picture of each creature, for the list and the preview's neighbours, which ask for it at each of their pictures. */
    private final Map<String, Pixels> firsts = new HashMap<>();
    /** The drawing at the last change, and the last time the project's own drawing was taken over (null: not since this creature opened). */
    private Drawing seen;
    private Taken today;

    /** The drawing and the options before the project's were taken over, and after: undo and redo carry both. */
    private record Taken(Drawing before, Map<String, String> options, Drawing after, Map<String, String> own) {
    }

    /** Rows changed since the project last drew them. */
    private final Set<Table.Row> stale = new LinkedHashSet<>();
    /** The numbers changed: the project is asked for its drawing again once the typing stops. */
    private final Timer lookSoon = new Timer(700, e -> lookIfRight());

    PaintingPage(EditorConfig config, Owner owner) throws IOException {
        super(new BorderLayout());
        this.config = config;
        this.owner = owner;
        Map<String, String> titles = new LinkedHashMap<>();
        for (String s : config.list("strip")) {
            String[] f = s.split("\\s+", 3);
            strips.put(f[0], Double.parseDouble(f[1]));
            titles.put(f[0], f[2]);
        }
        paintings = new Paintings(config.path("painted"), strips);
        looks = new Looks(config, strips);
        lookSoon.setRepeats(false);
        painter = new Painter(titles, this::drawn, owner::say);
        options = new Options(config.list("option"), owner::changed, owner::say);
        for (String s : config.get("steps", "").isBlank() ? new String[0] : config.get("steps", "").trim().split("\\s+")) {
            String[] f = s.split(":", 2);
            if (f.length < 2 || !strips.containsKey(f[0]) || !options.has(f[1])) {
                throw new IOException("steps: " + s + " is not an animation and one of the options (walk:stride)");
            }
            steps.put(f[0], f[1]);
        }
        feet = new FeetPage(painter, steps, titles, options, owner::say);
        painter.turned = feet::tell;
        painter.canvas().guide = Double.parseDouble(config.get("feet", "-1"));
        list = new PictureList("Shows the creatures with this text in their name or zone", this::picture, k -> choose(table.row(k)));
        numbers = new Numbers(this::numberChanged);
        String[] order = config.get("order", "").split("\\|", 3);
        if (order.length == 3) {
            numbers.order(order[0].trim(), order[1].trim(), order[2].trim(), this::move);
        }
        lay(new Preview(config, new Shown(), Set.of(config.get("once", "").split("\\s+")), strips.keySet().iterator().next()));
    }

    // ---------------------------------------------------------------- the page

    private void lay(Preview preview) {
        JPanel right = new JPanel(new BorderLayout());
        right.add(preview, BorderLayout.CENTER);
        right.add(options, BorderLayout.SOUTH);
        tabs.add("Preview", right);
        if (!steps.isEmpty()) {
            tabs.add("Feet", feet);
        }
        tabs.add("Numbers", numbers);
        tabs.setPreferredSize(new Dimension(380, 600));
        tabs.setMinimumSize(new Dimension(330, 200));
        painter.setMinimumSize(new Dimension(640, 400));
        JSplitPane east = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, painter, tabs);
        east.setResizeWeight(1);
        add(bar(), BorderLayout.NORTH);
        add(new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, list, east), BorderLayout.CENTER);
        painter.keys(this);         // its keys sleep while another page shows
    }

    private JToolBar bar() {
        JToolBar bar = new JToolBar();
        bar.setFloatable(false);
        bar.add(Desk.button("Undo", "Takes the last change of the painting back (Ctrl+Z)", painter::undo));
        bar.add(Desk.button("Redo", "Does it again (Ctrl+Y)", painter::redo));
        bar.addSeparator();
        bar.add(Desk.button("New creature", "A new creature, with the numbers of the one open to start from", this::create));
        if (looks.configured()) {
            bar.add(Desk.button("Start from today's look", "Paints over the squares the game shows now", this::startFromToday));
        }
        bar.add(Desk.button("Remove the painting", "The game draws this creature its own way again", this::unpaint));
        return bar;
    }

    /** The window is on screen: the project draws its creatures. */
    void start() {
        SwingUtilities.invokeLater(painter.canvas()::fit);
        look(List.of());
    }

    // ---------------------------------------------------------------- the creature open

    /** Shows a table just read; what was painted and not saved is dropped. */
    void show(Table t) {
        t.first();
        String key = row == null ? null : paintings.key(row);
        lookSoon.stop();
        stale.clear();
        table = t;
        paintings.read(t);
        redraw(null);
        items();
        Table.Row same = key == null ? null : t.row(key);
        open(same == null ? t.first() : same);
    }

    /** The table may have changed on its own page. */
    void refresh() {
        settle();
        numbers.show(table, row);
        palette();
        emptySize();
        stale.forEach(r -> redraw(table.key(r)));
        items();
        list.select(table.key(row));
        lookIfRight();
    }

    /** What is typed and what the mouse holds go in the painting. */
    void putDown() {
        Fields.commitNumbers(this);
        painter.canvas().drop();
    }

    /** Nothing is held any more; the row open may be gone. */
    private void settle() {
        putDown();
        if (!table.rows.contains(row)) {
            open(table.first());
        }
        stale.retainAll(table.rows);
    }

    /** A row was changed on the table's page. */
    void changed(Table.Row r) {
        stale.add(r);
    }

    Table.Row row() {
        return row;
    }

    String title() {
        return table.key(row);
    }

    boolean painted(Table.Row r) {
        return paintings.has(r) || r == row && dirty();
    }

    private String cell(Table.Row r, String column) {
        int c = table.column(column);
        return c < 0 ? "" : r.cells.get(c);
    }

    private void items() {
        String name = config.get("name.column", ""), group = config.get("group.column", "");
        list.show(table.rows.stream().map(r -> new PictureList.Item(table.key(r),
                (cell(r, name).isEmpty() ? table.key(r) : cell(r, name)) + (group.isEmpty() ? "" : "  (" + cell(r, group) + ")"),
                paintings.has(r))).toList());
    }

    /** A creature's first picture: as it is painted, else as the project draws it. */
    private Pixels picture(String key) {
        if (!firsts.containsKey(key)) {
            firsts.put(key, first(key));
        }
        return firsts.get(key);
    }

    /** One looks different now (null: all of them). */
    private void redraw(String key) {
        if (key == null) {
            firsts.clear();
        } else {
            firsts.remove(key);
        }
        list.redraw(key);
    }

    private Pixels first(String key) {
        try {
            Table.Row r = table.row(key);
            Sheet.Read s = r == null ? null : paintings.has(r) ? paintings.of(r) : look(r);
            return s == null ? null : s.drawing().strips().stream().flatMap(f -> f.frames().stream()).findFirst().orElse(null);
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    /** Opens another creature, unless the painting open keeps the user here. */
    void choose(Table.Row r) {
        if (r != row && mayLeave()) {
            open(r);
        } else {
            list.select(table.key(row));
        }
    }

    private void open(Table.Row r) {
        row = r;
        Map<String, String> own = Map.of();
        Drawing d = blank();
        try {
            Sheet.Read read = paintings.open(r);
            if (read != null) {
                d = read.drawing();
                own = read.options();
            }
        } catch (IOException | RuntimeException e) {
            owner.say("Cannot read the painting of " + table.key(r) + ": " + e.getMessage());
        }
        options.show(own);
        painter.open(d);
        seen = painter.drawing();
        today = null;
        feet.opened();
        numbers.show(table, r);
        said();
        palette();
        list.select(table.key(r));
        owner.changed();
    }

    private Drawing blank() {
        int n = squares();
        return new Drawing(n, n, strips.entrySet().stream().map(s -> new Drawing.Strip(s.getKey(), s.getValue(), List.of())).toList());
    }

    /** An empty canvas is as large as the creature's size asks. */
    private void emptySize() {
        if (painter.drawing().blank() && !painter.dirty() && painter.drawing().w() != squares()) {
            painter.open(blank());
        }
    }

    /** How many squares a side a creature of this size is painted with; an even number, so a mirror has a middle. */
    private int squares() {
        try {
            double size = Double.parseDouble(cell(row, config.get("squares.column", "")));
            return Math.max(8, 2 * (int) Math.round(size * config.getInt("squares", 32) / 2));
        } catch (NumberFormatException e) {
            return config.getInt("squares", 32);
        }
    }

    private void palette() {
        List<Integer> own = new ArrayList<>();
        for (String c : config.get("palette.columns", "").split("\\s+")) {
            hex(cell(row, c), own);
        }
        painter.colours().show("This creature's", own);
        List<Integer> all = new ArrayList<>();
        for (String c : config.get("palette", "").split("\\s+")) {
            hex(c, all);
        }
        painter.colours().show("Palette", all);
    }

    private static void hex(String c, List<Integer> to) {
        if (c.matches("[0-9A-Fa-f]{6}")) {
            to.add(0xFF000000 | Integer.parseInt(c, 16));
        }
    }

    // ---------------------------------------------------------------- changes

    /** Is something painted to save? The numbers are the table's to tell. */
    boolean dirty() {
        return painter.dirty() || options.changed() && !painter.drawing().blank();
    }

    /** The painting, or a painting whose row changed names and that did not follow yet. */
    boolean toSave() {
        return dirty() || paintings.behind(table);
    }

    String problem() {
        return Paintings.problem(table);
    }

    /** The drawing changed. Undone past the project's drawing taken over, it has the options it had before too; redone, the project's. */
    private void drawn() {
        Drawing now = painter.drawing();
        if (today != null && seen == today.after && now == today.before) {
            options.take(today.options);
        } else if (today != null && seen == today.before && now == today.after) {
            options.take(today.own);
        } else {
            feet.drawn(seen, now);
        }
        seen = now;
        feet.tell();
        owner.changed();
    }

    private void numberChanged(int column) {
        String name = table.columns.get(column).name;
        if (name.equals(config.get("squares.column", ""))) {
            emptySize();
        }
        if (config.get("palette.columns", "").contains(name)) {
            palette();
        }
        stale.add(row);
        lookSoon.restart();
        owner.changed();
    }

    /** The row one place earlier or later in the table. */
    private void move(int by) {
        if (table.move(row, by)) {
            items();
            list.select(table.key(row));
            owner.say(table.key(row) + " is now row " + (table.rows.indexOf(row) + 1) + " of " + table.rows.size());
            owner.changed();
            stale.add(row);
            lookSoon.restart();
        }
    }

    private void create() {
        if (!mayLeave()) {
            return;
        }
        String name = JOptionPane.showInputDialog(this, "Name of the new creature (its numbers start as those of " + table.key(row) + "):",
                "New creature", JOptionPane.QUESTION_MESSAGE);
        if (name != null && !name.isBlank()) {
            create(name.strip());
        }
    }

    /** A copy of the row open under another name; what belongs to one creature only ({@code new.empty}) starts empty. */
    void create(String name) {
        String key = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_").replaceAll("^_|_$", "");
        if (key.isEmpty() || table.row(key) != null) {
            owner.say(key.isEmpty() ? "A name needs a letter or a figure" : "There is a " + key + " already");
            return;
        }
        Table.Row r = table.duplicate(row);
        table.set(r, table.keyColumn(), key);
        if (table.column(config.get("name.column", "")) >= 0) {
            table.set(r, table.column(config.get("name.column", "")), name);
        }
        for (String c : config.get("new.empty", "").split("\\s+")) {
            if (table.column(c) >= 0) {
                table.set(r, table.column(c), "");
            }
        }
        items();
        open(r);
        look(List.of(r));
        owner.say(name + " is new: paint it, set its numbers, then save");
    }

    /** Paints over what the project shows today. */
    void startFromToday() {
        Sheet.Read r = looks.of(table.key(row));
        if (r == null) {
            owner.say("The game's drawing of " + table.key(row) + " is not ready");
        } else if (painter.drawing().blank() || Desk.yes(this, "Replace the painting of " + table.key(row)
                + " with the game's drawing? (Ctrl+Z brings it back)")) {
            painter.canvas().drop();
            Drawing before = painter.drawing();
            Map<String, String> old = options.values();
            painter.replace(r.drawing().resized(squares(), squares()));
            options.take(r.options());
            today = new Taken(before, old, painter.drawing(), options.values());
            owner.changed();
        }
    }

    private void unpaint() {
        String key = table.key(row);
        if (!painted(row)) {
            owner.say(key + " is not painted");
        } else if (Desk.yes(this, "Delete the painting of " + key + "? The game draws it its own way again. This cannot be undone.")) {
            try {
                if (paintings.has(row)) {
                    paintings.delete(row);
                }
                open(row);
                items();
                redraw(key);
            } catch (IOException e) {
                owner.say("Not deleted: " + e.getMessage());
            }
        }
    }

    /** True when no painting would be lost: saved, dropped on purpose, or not changed. The numbers wait in the table. */
    private boolean mayLeave() {
        putDown();
        if (!dirty()) {
            return true;
        }
        int a = Ask.choice(this, "Save the painting of " + table.key(row) + "?", "Creature designer");
        if (a == JOptionPane.NO_OPTION) {
            open(row);
            return true;
        }
        return a == JOptionPane.YES_OPTION && owner.save();
    }

    /** True when the files a save would write may be written. */
    boolean mayWrite() {
        settle();
        return paintings.mayWrite(this, table, dirty() ? row : null);
    }

    /** Once the table is saved: the paintings follow their rows, then the one open is written. */
    void save() throws IOException {
        paintings.follow(table);
        if (dirty()) {
            paintings.write(row, painter.drawing(), options.values());
        }
        painter.saved();
        options.saved();
        redraw(null);
        items();
        list.select(table.key(row));
        lookIfRight();
    }

    // ---------------------------------------------------------------- the project's own drawings

    /** Asks the project to draw some creatures again (all when empty), in the background. */
    private void look(List<Table.Row> rows) {
        if (!looks.configured() || Desk.offscreen()) {
            return;
        }
        String csv = table.content();
        List<String> keys = rows.stream().map(table::key).toList();
        if (keys.isEmpty()) {
            owner.say("Asking the game for its drawings...");
        }
        Thread t = new Thread(() -> {
            String why = looks.make(csv, keys);
            SwingUtilities.invokeLater(() -> looked(keys, why));
        }, "looks");
        t.setDaemon(true);
        t.start();
    }

    /** The rows changed, once no cell is wrong. */
    private void lookIfRight() {
        stale.retainAll(table.rows);
        if (!stale.isEmpty() && table.problems().isEmpty()) {
            look(List.copyOf(stale));
            stale.clear();
        }
    }

    private void looked(List<String> keys, String why) {
        if (why != null) {
            owner.say("The game's drawings are not there: " + why);
        } else if (keys.isEmpty()) {
            owner.say("Ready: choose a creature, then paint, or start from today's look");
        }
        if (keys.isEmpty()) {
            redraw(null);
        }
        keys.forEach(this::redraw);
        said();
    }

    /** The project's drawing of a row; under its key on disk while the new one is not drawn yet. */
    private Sheet.Read look(Table.Row r) {
        Sheet.Read now = looks.of(table.key(r));
        return now != null || paintings.key(r) == null ? now : looks.of(paintings.key(r));
    }

    private void said() {
        Sheet.Read r = look(row);
        numbers.info(r == null ? "" : r.options().get(Looks.INFO));
    }

    /** What the preview shows. */
    private final class Shown implements Preview.Model {
        @Override
        public Drawing drawing() {
            Drawing d = painter.drawing();
            Sheet.Read game = d.blank() ? look(row) : null;
            return game == null ? d : game.drawing();
        }

        @Override
        public String strip() {
            return painter.strip();
        }

        @Override
        public double way() {
            String option = steps.get(painter.strip());
            Sheet.Read game = painter.drawing().blank() ? look(row) : null;
            Map<String, String> own = game == null ? options.values() : game.options();
            return option == null ? 0 : Double.parseDouble(own.getOrDefault(option, "0"));
        }

        @Override
        public Map<String, Integer> views() {
            Map<String, Integer> out = new LinkedHashMap<>();
            Sheet.Read r = look(row);
            if (r == null) {
                out.put("Size", squares() * config.getInt("tile", 48) / config.getInt("squares", 32));
            } else {
                for (String v : config.get("views", "").split("\\s+")) {
                    out.put(v, Integer.parseInt(r.options().getOrDefault(Looks.VIEW + v, "48")));
                }
            }
            return out;
        }

        @Override
        public List<Preview.Neighbour> neighbours() {
            List<Preview.Neighbour> out = new ArrayList<>();
            int at = table.rows.indexOf(row);
            for (int i : new int[]{at - 1, at + 1, at + 2, at - 2}) {
                Sheet.Read r = out.size() < 2 && i >= 0 && i < table.rows.size() ? look(table.rows.get(i)) : null;
                if (r != null) {
                    String key = table.key(table.rows.get(i));
                    out.add(new Preview.Neighbour(key, picture(key), Integer.parseInt(r.options()
                            .getOrDefault(Looks.VIEW + config.get("views", "").split("\\s+")[0], "48"))));
                }
            }
            return out;
        }
    }
}
