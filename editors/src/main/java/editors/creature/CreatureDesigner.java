package editors.creature;

import editors.common.EditorConfig;
import editors.common.Help;
import editors.common.OpenFiles;
import editors.common.Play;
import editors.pixel.Drawing;
import editors.pixel.Painter;
import editors.pixel.Pixels;
import editors.pixel.Sheet;
import editors.table.Table;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JToolBar;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.WindowConstants;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Creature designer: the creatures of a project's table, each painted square by square and frame by frame, with its numbers and a
 * preview that moves.
 * <pre>
 *   java -jar creature-designer.jar &lt;config.properties&gt;
 * </pre>
 * Config: {@code table.config} (the table editor's config: file, columns), {@code painted} (the folder of the sheets), {@code
 * squares} (for a creature of size 1, from {@code squares.column}), {@code strip.1 = walk 7 Walk} and so on ({@code once} names
 * those that play one time), {@code option.1 = hop true A small hop while walking}, {@code looks.command} (see {@link Looks}),
 * {@code ground.1 = grass.png Grass}, {@code palette} (colours) and {@code palette.columns}.
 */
public final class CreatureDesigner {

    private final EditorConfig config;
    private Table table;
    private final Path painted;
    private final Map<String, Double> strips = new LinkedHashMap<>();
    private final Map<String, JCheckBox> options = new LinkedHashMap<>();
    private final Looks looks;
    private final JFrame frame = new JFrame();
    private final JLabel status = new JLabel(" ");
    private final JTabbedPane tabs = new JTabbedPane();
    private final Painter painter;
    private final SpeciesList list;
    private final Numbers numbers;
    private final Preview preview;
    private Table.Row row;
    /** The key its sheet has on disk (its row may have been renamed since). */
    private String openKey;
    private boolean optionsChanged;
    /** The numbers changed: the project is asked for its drawing again once the typing stops. */
    private final Timer lookSoon = new Timer(700, e -> lookIfRight());

    public static void main(String[] args) throws Exception {
        String cfg = args.length > 0 ? args[0] : choose();
        if (cfg == null) {
            return;
        }
        EditorConfig c = EditorConfig.load(Path.of(cfg));
        SwingUtilities.invokeLater(() -> {
            try {
                new CreatureDesigner(c).open();
            } catch (Exception e) {
                JOptionPane.showMessageDialog(null, e.getMessage(), "Creature designer", JOptionPane.ERROR_MESSAGE);
                System.exit(1);
            }
        });
    }

    private static String choose() {
        JFileChooser ch = new JFileChooser(new File("."));
        ch.setDialogTitle("Creature designer: choose a config");
        ch.setFileFilter(new FileNameExtensionFilter("Editor config (.properties)", "properties"));
        return ch.showOpenDialog(null) == JFileChooser.APPROVE_OPTION ? ch.getSelectedFile().getPath() : null;
    }

    CreatureDesigner(EditorConfig config) throws IOException {
        this.config = config;
        table = Table.read(EditorConfig.load(config.path("table.config")));
        painted = config.path("painted");
        Map<String, String> titles = new LinkedHashMap<>();
        for (String s : config.list("strip")) {
            String[] f = s.split("\\s+", 3);
            strips.put(f[0], Double.parseDouble(f[1]));
            titles.put(f[0], f[2]);
        }
        looks = new Looks(config, strips);
        lookSoon.setRepeats(false);
        painter = new Painter(titles, this::changed, status::setText);
        painter.canvas().guide = Double.parseDouble(config.get("feet", "-1"));
        list = new SpeciesList(this::picture, this::choose);
        numbers = new Numbers(this::numberChanged);
        String[] order = config.get("order", "").split("\\|", 3);
        if (order.length == 3) {
            numbers.order(order[0].trim(), order[1].trim(), order[2].trim(), this::move);
        }
        preview = new Preview(config, new Shown(), Set.of(config.get("once", "").split("\\s+")), strips.keySet().iterator().next());
    }

    // ---------------------------------------------------------------- window

    void open() {
        frame.getContentPane().add(bar(), BorderLayout.NORTH);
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
        JSplitPane all = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, list, east);
        Help help = Help.of(config, "creature");
        ((JToolBar) frame.getContentPane().getComponent(0)).add(help.button(frame.getRootPane()));
        frame.getContentPane().add(help.dock(all), BorderLayout.CENTER);
        status.setBorder(BorderFactory.createEmptyBorder(3, 8, 3, 8));
        frame.getContentPane().add(status, BorderLayout.SOUTH);
        painter.keys(frame.getRootPane());
        key("ctrl S", this::save);
        frame.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                if (keepChanges()) {
                    frame.dispose();
                    System.exit(0);
                }
            }
        });
        frame.setSize(1560, 960);
        frame.setLocationRelativeTo(null);
        items();
        show(table.rows.getFirst());
        if (!Boolean.getBoolean("editors.offscreen")) {
            frame.setVisible(true);
            SwingUtilities.invokeLater(painter.canvas()::fit);
            look(List.of());
        }
    }

    private JToolBar bar() {
        JToolBar bar = new JToolBar();
        bar.setFloatable(false);
        bar.add(button("Save", "Saves the painting and the numbers (Ctrl+S)", this::save));
        bar.addSeparator();
        bar.add(button("Undo", "Takes the last change of the painting back (Ctrl+Z)", painter::undo));
        bar.add(button("Redo", "Does it again (Ctrl+Y)", painter::redo));
        bar.addSeparator();
        bar.add(button("New creature", "A new creature, with the numbers of the one open to start from", this::create));
        if (looks.configured()) {
            bar.add(button("Start from today's look", "Paints over the squares the game shows now", () -> start(false)));
            bar.add(button("... drawn finer", "The same creature drawn again by the game with twice the squares", () -> start(true)));
        }
        bar.add(button("Remove the painting", "The game draws this creature its own way again", this::unpaint));
        if (Play.configured(config)) {
            bar.addSeparator();
            bar.add(button("Play", "Saves, then starts the game", () -> {
                if (save()) {
                    Play.start(config, Map.of(), status::setText);
                }
            }));
        }
        bar.add(Box.createHorizontalGlue());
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
                changed();
            });
            options.put(f[0], b);
            box.add(b);
        }
        return box;
    }

    private static JButton button(String text, String tip, Runnable r) {
        JButton b = new JButton(text);
        b.setToolTipText(tip);
        b.addActionListener(e -> r.run());
        return b;
    }

    private void key(String stroke, Runnable r) {
        JComponent root = frame.getRootPane();
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(stroke), stroke);
        root.getActionMap().put(stroke, new AbstractAction() {
            private static final long serialVersionUID = 1;

            @Override
            public void actionPerformed(ActionEvent e) {
                r.run();
            }
        });
    }

    // ---------------------------------------------------------------- the creature open

    private String cell(Table.Row r, String column) {
        int c = table.column(column);
        return c < 0 ? "" : r.cells.get(c);
    }

    private void items() {
        String name = config.get("name.column", ""), group = config.get("group.column", "");
        list.show(table.rows.stream().map(r -> new SpeciesList.Item(table.key(r),
                (cell(r, name).isEmpty() ? table.key(r) : cell(r, name)) + (group.isEmpty() ? "" : "  (" + cell(r, group) + ")"),
                Sheet.exists(painted, table.key(r)))).toList());
    }

    /** A creature's first picture: as it is painted, else as the project draws it. */
    private Pixels picture(String key) {
        try {
            Drawing d = Sheet.exists(painted, key) ? Sheet.read(painted, key, strips).drawing() : looks.drawing(key);
            return d == null ? null : first(d);
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    private static Pixels first(Drawing d) {
        return d.strips().stream().flatMap(s -> s.frames().stream()).findFirst().orElse(null);
    }

    private void choose(String key) {
        if (keepChanges()) {
            Table.Row r = table.row(key);
            show(r == null ? table.rows.getFirst() : r);     // a new creature nobody saved is gone
        } else {
            list.select(table.key(row));
        }
    }

    private void show(Table.Row r) {
        row = r;
        openKey = table.key(r);
        Map<String, String> own = Map.of();
        Drawing d = blank();
        if (Sheet.exists(painted, openKey)) {
            try {
                Sheet.Read read = Sheet.read(painted, openKey, strips);
                d = read.drawing();
                own = read.options();
            } catch (IOException | RuntimeException e) {
                status.setText("Cannot read the painting of " + openKey + ": " + e.getMessage());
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
        list.select(openKey);
        title();
    }

    private Drawing blank() {
        int n = squares();
        return new Drawing(n, n, strips.entrySet().stream().map(s -> new Drawing.Strip(s.getKey(), s.getValue(), List.of())).toList());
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

    private void changed() {
        title();
    }

    private boolean dirty() {
        return painter.dirty() || optionsChanged && !painter.drawing().blank();
    }

    private void title() {
        frame.setTitle((dirty() || table.changed() ? "* " : "") + table.key(row) + " - " + config.get("title", "Creature designer"));
    }

    private void numberChanged(int column) {
        String name = table.columns.get(column).name;
        if (name.equals(config.get("squares.column", "")) && painter.drawing().blank()) {
            painter.open(blank());
        }
        if (config.get("palette.columns", "").contains(name)) {
            palette();
        }
        lookSoon.restart();
        title();
    }

    /** The row one place earlier or later in the table. */
    private void move(int by) {
        if (table.move(row, by)) {
            items();
            list.select(table.key(row));
            status.setText(table.key(row) + " is now row " + (table.rows.indexOf(row) + 1) + " of " + table.rows.size());
            title();
            lookSoon.restart();
        }
    }

    private void create() {
        if (!keepChanges()) {
            return;
        }
        String name = JOptionPane.showInputDialog(frame, "Name of the new creature (its numbers start as those of " + table.key(row) + "):",
                "New creature", JOptionPane.QUESTION_MESSAGE);
        if (name == null || name.isBlank()) {
            return;
        }
        create(name.strip());
    }

    /** A copy of the row open under another name; what belongs to one creature only ({@code new.empty}) starts empty. */
    void create(String name) {
        String key = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_").replaceAll("^_|_$", "");
        if (key.isEmpty() || table.row(key) != null) {
            status.setText(key.isEmpty() ? "A name needs a letter or a figure" : "There is a " + key + " already");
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
        show(r);
        look(List.of(key));
        status.setText(name + " is new: paint it, set its numbers, then save");
    }

    /** Paints over what the project shows today: its squares doubled, or the project's own finer drawing. */
    void start(boolean fine) {
        Sheet.Read r = looks.of(openKey, fine);
        if (r == null) {
            status.setText("The game's drawing of " + openKey + " is not ready");
            return;
        }
        if (!painter.drawing().blank() && !yes("Replace the painting of " + openKey + " with the game's drawing? (Ctrl+Z brings it back)")) {
            return;
        }
        int n = squares();
        painter.replace(r.drawing().resized(n, n));
    }

    private void unpaint() {
        if (!Sheet.exists(painted, openKey) && painter.drawing().blank()) {
            status.setText(openKey + " is not painted");
            return;
        }
        if (!yes("Delete the painting of " + openKey + "? The game draws it its own way again. This cannot be undone.")) {
            return;
        }
        try {
            Sheet.delete(painted, openKey);
            show(row);
            items();
            list.redraw(openKey);
        } catch (IOException e) {
            status.setText("Not deleted: " + e.getMessage());
        }
    }

    private boolean yes(String question) {
        return Boolean.getBoolean("editors.offscreen") || JOptionPane.showConfirmDialog(frame, question, "Creature designer",
                JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION;
    }

    /** True when nothing would be lost: saved, dropped on purpose, or nothing changed. */
    private boolean keepChanges() {
        painter.canvas().drop();
        if (!dirty() && !table.changed()) {
            return true;
        }
        int a = JOptionPane.showConfirmDialog(frame, "Save the changes of " + table.key(row) + "?", "Creature designer",
                JOptionPane.YES_NO_CANCEL_OPTION);
        return a == JOptionPane.NO_OPTION ? forget() : a == JOptionPane.YES_OPTION && save();
    }

    /** Drops the changes: the painting's and the table's, read again from their files. */
    boolean forget() {
        lookSoon.stop();
        try {
            table = Table.read(EditorConfig.load(config.path("table.config")));
        } catch (IOException | RuntimeException e) {
            status.setText("Cannot read the table again: " + e.getMessage());
            return false;
        }
        Table.Row r = table.row(openKey);
        items();
        show(r == null ? table.rows.getFirst() : r);
        return true;
    }

    /** The numbers first, then the painting; false when a problem stopped it (the status line says which). */
    boolean save() {
        painter.canvas().drop();
        List<String> wrong = table.problems();
        if (!wrong.isEmpty()) {
            status.setText("Not saved: " + wrong.getFirst());
            return false;
        }
        String key = table.key(row);
        try {
            if (table.changed()) {
                if (!OpenFiles.mayWrite(frame, table.file)) {
                    return false;
                }
                table.save();
            }
            if ((dirty() || !key.equals(openKey)) && !painter.drawing().blank()) {
                if (!Sheet.mayWrite(frame, painted, key)) {
                    return false;
                }
                Map<String, String> own = new LinkedHashMap<>();
                options.forEach((o, b) -> own.put(o, String.valueOf(b.isSelected())));
                Sheet.write(painted, key, painter.drawing(), own, "Painted in the creature designer: first frame, frames, frames a second");
                if (!key.equals(openKey)) {
                    Sheet.delete(painted, openKey);
                }
            }
        } catch (IOException e) {
            status.setText("Not saved: " + e.getMessage());
            return false;
        }
        openKey = key;
        painter.saved();
        optionsChanged = false;
        items();
        list.select(key);
        list.redraw(key);
        title();
        look(List.of(key));
        status.setText("Saved " + key);
        return true;
    }

    // ---------------------------------------------------------------- the project's own drawings

    /** Asks the project to draw some creatures again (all when empty), in the background. */
    private void look(List<String> keys) {
        if (!looks.configured() || Boolean.getBoolean("editors.offscreen")) {
            return;
        }
        String csv = table.content();
        if (keys.isEmpty()) {
            status.setText("Asking the game for its drawings...");
        }
        Thread t = new Thread(() -> {
            String why = looks.make(csv, keys);
            SwingUtilities.invokeLater(() -> looked(keys, why));
        }, "looks");
        t.setDaemon(true);
        t.start();
    }

    private void lookIfRight() {
        if (table.problems().isEmpty()) {
            look(List.of(table.key(row)));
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
            status.setText("The game's drawings are not there: " + why);
        } else if (keys.isEmpty()) {
            status.setText("Ready: choose a creature, then paint, or start from today's look");
        }
        list.redraw(keys.isEmpty() ? null : keys.getFirst());
        said();
    }

    private void said() {
        Sheet.Read r = looks.of(openKey, false);
        numbers.info(r == null ? "" : r.options().get(Looks.INFO));
    }

    /** What the preview shows. */
    private final class Shown implements Preview.Model {
        @Override
        public Drawing drawing() {
            Drawing d = painter.drawing();
            Drawing game = d.blank() ? looks.drawing(openKey) : null;
            return game == null ? d : game;
        }

        @Override
        public String strip() {
            return painter.strip();
        }

        @Override
        public Map<String, Integer> views() {
            Map<String, Integer> out = new LinkedHashMap<>();
            Sheet.Read r = looks.of(openKey, false);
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
            Set<String> seen = new HashSet<>(Set.of(openKey));
            for (int i : new int[]{at - 1, at + 1, at + 2, at - 2}) {
                if (out.size() < 2 && i >= 0 && i < table.rows.size() && seen.add(table.key(table.rows.get(i)))) {
                    String key = table.key(table.rows.get(i));
                    Sheet.Read r = looks.of(key, false);
                    if (r != null) {
                        out.add(new Preview.Neighbour(key, picture(key), Integer.parseInt(r.options()
                                .getOrDefault(Looks.VIEW + config.get("views", "").split("\\s+")[0], "48"))));
                    }
                }
            }
            return out;
        }
    }
}
