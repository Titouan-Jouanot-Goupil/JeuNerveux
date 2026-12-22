package editors.table;

import editors.common.Command;
import editors.common.EditorConfig;
import editors.common.Help;
import editors.common.OpenFiles;
import editors.common.Play;
import editors.settings.SettingsEditor;
import editors.settings.SettingsPanel;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.DefaultCellEditor;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JToolBar;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.RowFilter;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.WindowConstants;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableColumn;
import javax.swing.table.TableRowSorter;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.event.ActionEvent;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Table editor: a CSV-like file with a typed column schema ({@link Table}) shown as a table: sort by a column (the
 * file keeps its order), filter, edit a cell (choices and true/false from a list), duplicate or delete a row. Wrong
 * cells are red and nothing is saved until they are fixed. Optional: a settings file next to it ({@code settings},
 * shown with the settings editor's form) and a check command run on the table as it is ({@code check.command}).
 * <pre>
 *   java -jar table-editor.jar &lt;config.properties&gt;                         the editor
 *   java -jar table-editor.jar &lt;config.properties&gt; --check                 problems; exit 1 if any
 *   java -jar table-editor.jar &lt;config.properties&gt; --set key col=value ...  checks and saves cells of a row
 *   java -jar table-editor.jar &lt;config.properties&gt; --settings --list|--set  the settings file
 * </pre>
 */
public final class TableEditor {

    private final EditorConfig config;
    private Table table;
    private SettingsPanel numbers;
    private final JFrame frame = new JFrame();
    private final JLabel status = new JLabel(" ");
    private final JTextField search = new JTextField(16);
    private final JTabbedPane tabs = new JTabbedPane();
    private Help help;
    private final Model model = new Model();
    private final JTable grid = new JTable(model);
    private final TableRowSorter<Model> sorter = new TableRowSorter<>(model);
    private final JTextArea report = new JTextArea();
    private JButton checkButton;

    public static void main(String[] args) throws Exception {
        String cfg = args.length > 0 && !args[0].startsWith("--") ? args[0] : null;
        List<String> rest = cfg == null ? List.of(args) : List.of(args).subList(1, args.length);
        if (cfg == null && !rest.isEmpty()) {
            System.out.println("Usage: table-editor <config.properties> [--check | --set key col=value ... | --settings --list | --settings --set k=v ...]");
            System.exit(2);
        }
        if (cfg == null) {
            JFileChooser ch = new JFileChooser(new File("."));
            ch.setDialogTitle("Table editor: choose a config");
            ch.setFileFilter(new FileNameExtensionFilter("Editor config (.properties)", "properties"));
            if (ch.showOpenDialog(null) != JFileChooser.APPROVE_OPTION) {
                return;
            }
            cfg = ch.getSelectedFile().getPath();
        }
        EditorConfig c = EditorConfig.load(Path.of(cfg));
        if (!rest.isEmpty()) {
            System.exit(headless(c, rest));
        }
        SwingUtilities.invokeLater(() -> {
            try {
                new TableEditor(c).open();
            } catch (Exception e) {
                JOptionPane.showMessageDialog(null, e.getMessage(), "Table editor", JOptionPane.ERROR_MESSAGE);
                System.exit(1);
            }
        });
    }

    static int headless(EditorConfig c, List<String> args) throws Exception {
        if (args.getFirst().equals("--settings")) {
            if (!c.has("settings") || args.size() < 2) {
                System.out.println(c.has("settings") ? "--settings --list | --set key=value ..." : "No settings file in the config");
                return 2;
            }
            return SettingsEditor.headless(c.path("settings"), args.subList(1, args.size()));
        }
        Table t = Table.read(c);
        switch (args.getFirst()) {
            case "--check" -> {
                List<String> p = t.problems();
                p.forEach(System.out::println);
                System.out.println(t.rows.size() + " rows, " + t.columns.size() + " columns, " + p.size() + " problems");
                return p.isEmpty() ? 0 : 1;
            }
            case "--set" -> {
                if (args.size() < 3) {
                    System.out.println("--set <key> <column>=<value> ...");
                    return 2;
                }
                Table.Row r = t.row(args.get(1));
                if (r == null) {
                    System.out.println("No row has the key " + args.get(1));
                    return 1;
                }
                int bad = 0;
                for (String kv : args.subList(2, args.size())) {
                    int eq = kv.indexOf('='), col = eq > 0 ? t.column(kv.substring(0, eq).trim()) : -1;
                    if (col < 0) {
                        System.out.println(kv + ": no such column");
                        bad++;
                        continue;
                    }
                    t.set(r, col, kv.substring(eq + 1));
                    String why = t.problem(r, col);
                    if (why != null) {
                        System.out.println(kv + ": " + why);
                        bad++;
                    }
                }
                if (bad > 0) {
                    System.out.println("Nothing saved.");
                    return 1;
                }
                t.save();
                System.out.println("Saved " + t.file);
                return 0;
            }
            default -> {
                System.out.println("Unknown option " + args.getFirst());
                return 2;
            }
        }
    }

    TableEditor(EditorConfig c) {
        config = c;
    }

    private void open() throws Exception {
        table = Table.read(config);
        JToolBar bar = new JToolBar();
        bar.setFloatable(false);
        bar.add(button("Save", "Saves the table" + (config.has("settings") ? " and the numbers" : "") + " (Ctrl+S)", this::save));
        bar.add(button("Revert", "Reads the files again (drops the changes not saved)", this::revert));
        bar.addSeparator();
        bar.add(button("Duplicate row", "A copy of the selected row under it, to make a new one", this::duplicate));
        bar.add(button("Delete row", "Deletes the selected row", this::delete));
        bar.addSeparator();
        bar.add(new JLabel("Find "));
        search.setMaximumSize(new Dimension(220, 28));
        search.setToolTipText("Shows the rows with this text in a cell, and the numbers with it in their name");
        search.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                filter();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                filter();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                filter();
            }
        });
        bar.add(search);
        if (config.has("check.command")) {
            bar.addSeparator();
            checkButton = button("Check", "Runs the project's check on the table as it is (unsaved changes too)", this::check);
            bar.add(checkButton);
        }
        if (Play.configured(config)) {
            bar.addSeparator();
            bar.add(button("Play", "Saves, then starts the game on the saved files (play.command)", this::play));
        }
        bar.add(Box.createHorizontalGlue());
        bar.add(new JLabel(table.file.getFileName() + "  "));
        help = Help.of(config, "table").add(columnsHelp());
        bar.add(help.button(frame.getRootPane()));

        grid.setRowSorter(sorter);
        model.fireTableStructureChanged();     // the table is read: the view and the sorter learn its rows and columns
        grid.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        grid.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        grid.setRowHeight(22);
        grid.putClientProperty("terminateEditOnFocusLost", true);
        grid.setDefaultRenderer(Object.class, new Cells());
        grid.setTableHeader(new JTableHeader(grid.getColumnModel()) {
            @Override
            public String getToolTipText(MouseEvent e) {
                int v = columnAtPoint(e.getPoint());
                return v < 0 ? null : columnTip(TableEditor.this.table.columns.get(grid.convertColumnIndexToModel(v)));
            }
        });
        grid.getTableHeader().setReorderingAllowed(false);
        columns();
        tabs.add(config.get("table.title", table.file.getFileName().toString()), new JScrollPane(grid));
        if (config.has("settings")) {
            numbers = new SettingsPanel(config.path("settings"), this::say, this::title);
            tabs.add(config.get("settings.title", config.path("settings").getFileName().toString()), numbers);
        }
        if (config.has("check.command")) {
            report.setEditable(false);
            report.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
            tabs.add("Check", new JScrollPane(report));
        }

        status.setBorder(BorderFactory.createEmptyBorder(3, 8, 3, 8));
        frame.getContentPane().add(bar, BorderLayout.NORTH);
        frame.getContentPane().add(help.dock(tabs), BorderLayout.CENTER);
        frame.getContentPane().add(status, BorderLayout.SOUTH);
        JComponent root = frame.getRootPane();
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("ctrl S"), "save");
        root.getActionMap().put("save", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                save();
            }
        });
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
        frame.setSize(1280, 800);
        frame.setLocationRelativeTo(null);
        title();
        counts();
        if (!Boolean.getBoolean("editors.offscreen")) {
            frame.setVisible(true);
        }
    }

    private static JButton button(String text, String tip, Runnable r) {
        JButton b = new JButton(text);
        b.setToolTipText(tip);
        b.addActionListener(e -> r.run());
        return b;
    }

    /** Column widths from the header and the longest cell, and an editor per type. */
    private void columns() {
        Font f = grid.getFont();
        var fm = grid.getFontMetrics(f);
        for (int i = 0; i < table.columns.size(); i++) {
            Table.Column c = table.columns.get(i);
            int w = fm.stringWidth(c.name) + 24;
            for (Table.Row r : table.rows) {
                w = Math.max(w, fm.stringWidth(r.cells.get(i)) + 16);
            }
            TableColumn tc = grid.getColumnModel().getColumn(i);
            tc.setPreferredWidth(Math.min(260, w + (c.kind == Table.Kind.COLOUR ? 24 : 0)));
            if (c.kind == Table.Kind.CHOICE || c.kind == Table.Kind.BOOL) {
                List<String> items = new ArrayList<>();
                if (!c.required) {
                    items.add("");
                }
                items.addAll(c.kind == Table.Kind.BOOL ? List.of("true", "false") : c.words);
                tc.setCellEditor(new DefaultCellEditor(new JComboBox<>(items.toArray(String[]::new))));
            }
        }
    }

    /** A column's header tooltip: its name, type and what the config says of it. */
    private static String columnTip(Table.Column c) {
        return "<html><b>" + esc(c.name) + "</b>: " + esc(c.typeText()) + (c.help.isEmpty() ? "" : "<br>" + esc(c.help)) + "</html>";
    }

    private static String esc(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /** The help's part made from the config: every column, its type and what it holds. */
    private String columnsHelp() {
        StringBuilder b = new StringBuilder("## Columns of this table\n\nRows are told apart by **"
                + table.columns.get(table.keyColumn).name
                + "**: each value once. A column marked required cannot be left empty.\n\n");
        for (Table.Column c : table.columns) {
            b.append("- **").append(c.name).append("** (").append(c.typeText()).append(")").append(c.help.isEmpty() ? ""
                    : ": " + c.help).append('\n');
        }
        return b.toString();
    }

    private void filter() {
        String f = search.getText().trim();
        sorter.setRowFilter(f.isEmpty() ? null : RowFilter.regexFilter("(?i)" + Pattern.quote(f)));
        if (numbers != null) {
            numbers.filter(f);
        }
        counts();
    }

    private void say(String s) {
        status.setText(s);
    }

    private void title() {
        boolean changed = table != null && table.changed() || numbers != null && numbers.changed();
        frame.setTitle((changed ? "* " : "") + config.get("title", "Table editor"));
    }

    private void counts() {
        List<String> p = table.problems();
        status.setText(grid.getRowCount() + " of " + table.rows.size() + " rows shown, " + p.size() + " problem"
                + (p.size() == 1 ? "" : "s")
                + (p.isEmpty() ? "" : ": " + p.getFirst()));
    }

    private Table.Row selected() {
        int v = grid.getSelectedRow();
        return v < 0 ? null : table.rows.get(grid.convertRowIndexToModel(v));
    }

    private void duplicate() {
        Table.Row r = selected();
        if (r == null) {
            status.setText("Select a row first");
            return;
        }
        Table.Row copy = table.duplicate(r);
        model.fireTableDataChanged();
        int at = grid.convertRowIndexToView(table.rows.indexOf(copy));
        if (at >= 0) {
            grid.setRowSelectionInterval(at, at);
            grid.scrollRectToVisible(grid.getCellRect(at, 0, true));
        }
        title();
        counts();
    }

    private void delete() {
        Table.Row r = selected();
        if (r == null) {
            status.setText("Select a row first");
            return;
        }
        if (!Boolean.getBoolean("editors.offscreen") && JOptionPane.showConfirmDialog(frame, "Delete " + table.key(r) + "?", "Table editor",
                JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) {
            return;
        }
        table.delete(r);
        model.fireTableDataChanged();
        title();
        counts();
    }

    /** Saves the table and the settings; false when a problem stopped it (the status line says which). */
    private boolean save() {
        if (grid.isEditing()) {
            grid.getCellEditor().stopCellEditing();
        }
        List<String> p = table.problems();
        if (!p.isEmpty()) {
            status.setText(p.size() + " problem" + (p.size() == 1 ? "" : "s") + ", not saved: " + p.getFirst());
            return false;
        }
        try {
            if (numbers != null && numbers.problem() != null) {
                status.setText(numbers.problem() + " - not saved");
                return false;
            }
            if (table.changed() && !OpenFiles.mayWrite(frame, table.file)
                    || numbers != null && numbers.changed() && !OpenFiles.mayWrite(frame, numbers.file())) {
                status.setText("Not saved");
                return false;
            }
            boolean any = false;
            if (table.changed()) {
                table.save();
                any = true;
            }
            if (numbers != null && numbers.changed()) {
                numbers.save();
                any = true;
            }
            model.fireTableDataChanged();
            title();
            status.setText(any ? "Saved" : "Nothing to save");
            return true;
        } catch (Exception e) {
            JOptionPane.showMessageDialog(frame, "Cannot save: " + e.getMessage(), "Table editor", JOptionPane.ERROR_MESSAGE);
            return false;
        }
    }

    /** The Play button: saves, then starts the project's program on the saved files (play.command). */
    private void play() {
        if (save()) {
            Map<String, String> names = new HashMap<>();
            names.put("file", table.file.toString());
            names.put("name", table.file.getFileName().toString());
            Play.start(config, names, status::setText);
        }
    }

    private void revert() {
        try {
            table = Table.read(config);
            model.fireTableStructureChanged();
            columns();
            if (numbers != null) {
                numbers.revert();
            }
            filter();
            title();
        } catch (Exception e) {
            JOptionPane.showMessageDialog(frame, e.getMessage(), "Table editor", JOptionPane.ERROR_MESSAGE);
        }
    }

    private boolean keepChanges() {
        if (!(table.changed() || numbers != null && numbers.changed())) {
            return true;
        }
        int a = JOptionPane.showConfirmDialog(frame, "Save the changes?", "Table editor", JOptionPane.YES_NO_CANCEL_OPTION);
        if (a == JOptionPane.YES_OPTION) {
            save();
            return !(table.changed() || numbers != null && numbers.changed());
        }
        return a == JOptionPane.NO_OPTION;
    }

    /**
     * Runs check.command on the table as it is: written to a temporary folder under its own file name. Placeholders:
     * {file} (that copy), {tmp} (the folder), {name} (the file name without extension), {settings} (the settings file
     * as it is, if any). The report shows in the Check tab; lines with check.warning (default WARNING) are counted.
     */
    private void check() {
        checkButton.setEnabled(false);
        report.setText("");
        tabs.setSelectedIndex(tabs.getTabCount() - 1);
        String content = table.content();
        new SwingWorker<int[], String>() {
            @Override
            protected int[] doInBackground() throws Exception {
                Path tmp = Files.createTempDirectory("table-check");
                try {
                    Path copy = tmp.resolve(table.file.getFileName().toString());
                    Files.writeString(copy, content, StandardCharsets.UTF_8);
                    Map<String, String> names = new HashMap<>();
                    names.put("file", copy.toString());
                    names.put("tmp", tmp.toString());
                    names.put("name", copy.getFileName().toString().replaceFirst("\\.[^.]+$", ""));
                    if (numbers != null) {
                        names.put("settings", numbers.file().toString());
                    }
                    String warn = config.get("check.warning", "WARNING");
                    int[] warnings = {0};
                    int exit = Command.run(Command.split(config.expand(config.require("check.command"), names)), config.dir(), line -> {
                        if (line.contains(warn)) {
                            warnings[0]++;
                        }
                        publish(line);
                    });
                    return new int[]{exit, warnings[0]};
                } finally {
                    try (Stream<Path> all = Files.walk(tmp)) {
                        all.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
                    }
                }
            }

            @Override
            protected void process(List<String> lines) {
                for (String l : lines) {
                    report.append(l + "\n");
                }
            }

            @Override
            protected void done() {
                checkButton.setEnabled(true);
                try {
                    int[] r = get();
                    status.setText("Check: exit " + r[0] + ", " + r[1] + " warning" + (r[1] == 1 ? "" : "s"));
                } catch (Exception e) {
                    status.setText("Check failed: " + (e.getCause() != null ? e.getCause().getMessage() : e.getMessage()));
                }
                report.setCaretPosition(0);
            }
        }.execute();
    }

    /** The rows as the file has them; the table view sorts and filters them. */
    @SuppressWarnings("serial")
    private final class Model extends AbstractTableModel {
        @Override
        public int getRowCount() {
            return table == null ? 0 : table.rows.size();
        }

        @Override
        public int getColumnCount() {
            return table == null ? 0 : table.columns.size();
        }

        @Override
        public String getColumnName(int c) {
            return table.columns.get(c).name;
        }

        @Override
        public Object getValueAt(int r, int c) {
            return table.rows.get(r).cells.get(c);
        }

        @Override
        public boolean isCellEditable(int r, int c) {
            return true;
        }

        @Override
        public void setValueAt(Object v, int r, int c) {
            table.set(table.rows.get(r), c, v == null ? "" : v.toString());
            fireTableRowsUpdated(r, r);
            if (c == table.keyColumn) {
                fireTableDataChanged();
            }
            title();
            counts();
        }
    }

    /** Wrong cells red (why in the tooltip), changed rows pale yellow, colours with a swatch. */
    @SuppressWarnings("serial")
    private final class Cells extends DefaultTableCellRenderer {
        private Color swatch;

        @Override
        public Component getTableCellRendererComponent(JTable t, Object value, boolean selected, boolean focus, int row, int col) {
            super.getTableCellRendererComponent(t, value, selected, focus, row, col);
            int m = t.convertRowIndexToModel(row), c = t.convertColumnIndexToModel(col);
            Table.Row r = table.rows.get(m);
            Table.Column column = table.columns.get(c);
            String why = table.problem(r, c);
            setToolTipText(why != null ? why : column.name + ": " + column.typeText() + (column.help.isEmpty() ? "" : " - " + column.help));
            if (why != null) {
                setBackground(selected ? new Color(230, 120, 120) : new Color(255, 190, 190));
            } else if (!selected) {
                setBackground(r.dirty ? new Color(255, 248, 205) : Color.WHITE);
            }
            swatch = column.kind == Table.Kind.COLOUR ? SettingsPanel.parse(String.valueOf(value), false) : null;
            setBorder(BorderFactory.createEmptyBorder(0, swatch != null ? 26 : 4, 0, 4));
            return this;
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (swatch != null) {
                SettingsPanel.paintSwatch(g.create(3, 3, 18, getHeight() - 6), 18, getHeight() - 6, swatch);
            }
        }
    }
}
