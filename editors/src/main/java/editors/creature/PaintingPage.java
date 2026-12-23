package editors.creature;

import editors.common.EditorConfig;
import editors.pixel.Desk;
import editors.pixel.Drawing;
import editors.pixel.Painter;
import editors.pixel.PictureList;
import editors.pixel.Pixels;
import editors.pixel.Sheet;
import editors.table.Table;

import javax.swing.BorderFactory;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JToolBar;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.io.IOException;
import java.util.ArrayList;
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
    private final Map<String, JCheckBox> options = new LinkedHashMap<>();
    private final Looks looks;
    private final JTabbedPane tabs = new JTabbedPane();
    private final Painter painter;
    private final PictureList list;
    private final Numbers numbers;
    private Table.Row row;
    private boolean optionsChanged;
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
        painter = new Painter(titles, owner::changed, owner::say);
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
        right.add(optionBoxes(), BorderLayout.SOUTH);
        tabs.add("Preview", right);
        tabs.add("Numbers", numbers);
        tabs.setPreferredSize(new Dimension(380, 600));
        tabs.setMinimumSize(new Dimension(330, 200));
        painter.setMinimumSize(new Dimension(640, 400));
        list.setMinimumSize(new Dimension(200, 200));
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
            bar.add(Desk.button("Start from today's look", "Paints over the squares the game shows now", () -> start(false)));
            bar.add(Desk.button("... drawn finer", "The same creature drawn again by the game with twice the squares", () -> start(true)));
        }
        bar.add(Desk.button("Remove the painting", "The game draws this creature its own way again", this::unpaint));
        return bar;
    }

    private JComponent optionBoxes() {
        JPanel box = new JPanel(new GridLayout(0, 1));
        box.setBorder(BorderFactory.createTitledBorder("In the game"));
        for (String o : config.list("option")) {
            String[] f = o.split("\\s+", 3);
            JCheckBox b = new JCheckBox(f[2], Boolean.parseBoolean(f[1]));
            b.addActionListener(e -> {
                optionsChanged = true;
                owner.changed();
            });
            options.put(f[0], b);
            box.add(b);
        }
        return box;
    }

    /** The window is on screen: the project draws its creatures. */
    void start() {
        SwingUtilities.invokeLater(painter.canvas()::fit);
        look(List.of());
    }

    // ---------------------------------------------------------------- the creature open

    /** Shows a table just read; what was painted and not saved is dropped. */
    void show(Table t) {
        String key = row == null ? null : paintings.key(row);
        lookSoon.stop();
        stale.clear();
        table = t;
        paintings.read(t);
        list.redraw(null);
        items();
        Table.Row same = key == null ? null : t.row(key);
        open(same == null ? t.rows.getFirst() : same);
    }

    /** The table may have changed on its own page. */
    void refresh() {
        settle();
        numbers.show(table, row);
        palette();
        emptySize();
        stale.forEach(r -> list.redraw(table.key(r)));
        items();
        list.select(table.key(row));
        lookIfRight();
    }

    /** What the mouse still holds goes in the painting; the row open may be gone. */
    private void settle() {
        painter.canvas().drop();
        if (!table.rows.contains(row)) {
            open(table.rows.getFirst());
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
        if (paintings.has(r)) {
            try {
                Sheet.Read read = paintings.of(r);
                d = read.drawing();
                own = read.options();
            } catch (IOException | RuntimeException e) {
                owner.say("Cannot read the painting of " + table.key(r) + ": " + e.getMessage());
            }
        }
        for (String o : config.list("option")) {
            String[] f = o.split("\\s+", 3);
            options.get(f[0]).setSelected(Boolean.parseBoolean(own.getOrDefault(f[0], f[1])));
        }
        optionsChanged = false;
        painter.open(d);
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
        return painter.dirty() || optionsChanged && !painter.drawing().blank();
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

    /** Paints over what the project shows today: its squares doubled, or the project's own finer drawing. */
    void start(boolean fine) {
        Sheet.Read r = looks.of(table.key(row), fine);
        if (r == null) {
            owner.say("The game's drawing of " + table.key(row) + " is not ready");
        } else if (painter.drawing().blank() || Desk.yes(this, "Replace the painting of " + table.key(row)
                + " with the game's drawing? (Ctrl+Z brings it back)")) {
            painter.replace(r.drawing().resized(squares(), squares()));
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
                list.redraw(key);
            } catch (IOException e) {
                owner.say("Not deleted: " + e.getMessage());
            }
        }
    }

    /** True when no painting would be lost: saved, dropped on purpose, or not changed. The numbers wait in the table. */
    private boolean mayLeave() {
        painter.canvas().drop();
        if (!dirty()) {
            return true;
        }
        int a = JOptionPane.showConfirmDialog(this, "Save the painting of " + table.key(row) + "?", "Creature designer", JOptionPane.YES_NO_CANCEL_OPTION);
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
            Map<String, String> own = new LinkedHashMap<>();
            options.forEach((o, b) -> own.put(o, String.valueOf(b.isSelected())));
            paintings.write(row, painter.drawing(), own);
        }
        painter.saved();
        optionsChanged = false;
        list.redraw(null);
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

    /** For tests: the same without a thread. */
    String lookNow(List<String> keys) {
        String why = looks.make(table.content(), keys);
        looked(keys, why);
        return why;
    }

    private void looked(List<String> keys, String why) {
        if (why != null) {
            owner.say("The game's drawings are not there: " + why);
        } else if (keys.isEmpty()) {
            owner.say("Ready: choose a creature, then paint, or start from today's look");
        }
        if (keys.isEmpty()) {
            list.redraw(null);
        }
        keys.forEach(list::redraw);
        said();
    }

    /** The project's drawing of a row; under its key on disk while the new one is not drawn yet. */
    private Sheet.Read look(Table.Row r) {
        Sheet.Read now = looks.of(table.key(r), false);
        return now != null || paintings.key(r) == null ? now : looks.of(paintings.key(r), false);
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
