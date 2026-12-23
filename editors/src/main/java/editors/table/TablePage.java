package editors.table;

import editors.common.Fields;
import editors.pixel.Desk;
import editors.settings.SettingsPanel;

import javax.swing.BorderFactory;
import javax.swing.DefaultCellEditor;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.JToolBar;
import javax.swing.ListSelectionModel;
import javax.swing.RowFilter;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableColumn;
import javax.swing.table.TableRowSorter;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/**
 * Every row of a {@link Table} with its typed columns: sorted by a column (the file keeps its order), narrowed down to a text,
 * cells edited in place (choices from a list), rows duplicated and deleted. Wrong cells are red with the reason.
 */
@SuppressWarnings("serial")
public final class TablePage extends JPanel {

    /** The window around the table. */
    public interface Owner {
        /** A row changed, is new or was deleted. */
        void changed(Table.Row r);

        /** Has a row a page of its own, opened from its key? */
        boolean opens();

        void open(Table.Row r);

        /** What else goes with a row that is deleted, as a sentence; empty when nothing does. */
        String goesWith(Table.Row r);
    }

    private static final Color WRONG = new Color(255, 190, 190), WRONG_SELECTED = new Color(230, 120, 120), CHANGED = new Color(255, 248, 205);

    private final Owner owner;
    private final Consumer<String> status;
    private Table table;
    private final Model model = new Model();
    private final JTable grid = new JTable(model);
    private final TableRowSorter<Model> sorter = new TableRowSorter<>(model);
    private final JTextField search = new JTextField(16);

    public TablePage(Owner owner, Consumer<String> status) {
        super(new BorderLayout());
        this.owner = owner;
        this.status = status;
        add(bar(), BorderLayout.NORTH);
        grid.setRowSorter(sorter);
        grid.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        grid.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        grid.setRowHeight(22);
        grid.putClientProperty("terminateEditOnFocusLost", true);
        grid.setDefaultRenderer(Object.class, new Cells());
        grid.setTableHeader(new JTableHeader(grid.getColumnModel()) {
            @Override
            public String getToolTipText(MouseEvent e) {
                int v = columnAtPoint(e.getPoint());
                return v < 0 ? null : columnTip(TablePage.this.table.columns.get(grid.convertColumnIndexToModel(v)));
            }
        });
        grid.getTableHeader().setReorderingAllowed(false);
        grid.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && owner.opens() && onKey(e)) {
                    openSelected();
                }
            }
        });
        add(new JScrollPane(grid), BorderLayout.CENTER);
    }

    private JToolBar bar() {
        JToolBar bar = new JToolBar();
        bar.setFloatable(false);
        if (owner.opens()) {
            bar.add(Desk.button("Open its painting", "The painting of the row selected (or double-click its key)", this::openSelected));
            bar.addSeparator();
        }
        bar.add(Desk.button("Duplicate row", "A copy of the selected row under it, to make a new one", this::duplicate));
        bar.add(Desk.button("Delete row", "Deletes the selected row", this::delete));
        bar.addSeparator();
        bar.add(new JLabel("Find "));
        search.setMaximumSize(new Dimension(220, 28));
        search.setToolTipText("Shows the rows with this text in a cell");
        search.getDocument().addDocumentListener(Fields.typed(this::filter));
        bar.add(search);
        return bar;
    }

    // ---------------------------------------------------------------- what it shows

    /** Shows a table just read. */
    public void show(Table t) {
        table = t;
        model.fireTableStructureChanged();
        columns();
        filter();
    }

    /** The rows may have changed elsewhere: shown again, with this one selected. */
    public void refresh(Table.Row selected) {
        stopEditing();
        model.fireTableDataChanged();
        select(selected);
        counts();
    }

    /** A value being typed goes in the table. */
    public void stopEditing() {
        if (grid.isEditing() && !grid.getCellEditor().stopCellEditing()) {
            grid.getCellEditor().cancelCellEditing();
        }
    }

    /** Column widths from the header and the longest cell, and an editor per type. */
    private void columns() {
        var fm = grid.getFontMetrics(grid.getFont());
        for (int i = 0; i < table.columns.size(); i++) {
            Table.Column c = table.columns.get(i);
            int w = fm.stringWidth(c.name) + 24;
            for (Table.Row r : table.rows) {
                w = Math.max(w, fm.stringWidth(r.cells.get(i)) + 16);
            }
            TableColumn tc = grid.getColumnModel().getColumn(i);
            tc.setPreferredWidth(Math.min(260, w + (c.kind == Table.Kind.COLOUR ? 24 : 0)));
            if (!c.choices().isEmpty()) {
                tc.setCellEditor(new DefaultCellEditor(new JComboBox<>(c.choices().toArray(String[]::new))));
            } else if (i == table.keyColumn && owner.opens()) {
                DefaultCellEditor typed = new DefaultCellEditor(new JTextField());
                typed.setClickCountToStart(3);      // two clicks open its page
                tc.setCellEditor(typed);
            }
        }
    }

    private static String columnTip(Table.Column c) {
        return "<html><b>" + esc(c.name) + "</b>: " + esc(c.typeText()) + (c.help.isEmpty() ? "" : "<br>" + esc(c.help)) + "</html>";
    }

    private static String esc(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private void filter() {
        String f = search.getText().trim();
        sorter.setRowFilter(f.isEmpty() ? null : RowFilter.regexFilter("(?i)" + Pattern.quote(f)));
        counts();
    }

    private void counts() {
        List<String> p = table.problems();
        status.accept(grid.getRowCount() + " of " + table.rows.size() + " rows shown, " + p.size() + " problem" + (p.size() == 1 ? "" : "s")
                + (p.isEmpty() ? "" : ": " + p.getFirst()));
    }

    // ---------------------------------------------------------------- rows

    private Table.Row selected() {
        int v = grid.getSelectedRow();
        if (v < 0) {
            status.accept("Select a row first");
            return null;
        }
        return table.rows.get(grid.convertRowIndexToModel(v));
    }

    private void select(Table.Row r) {
        int at = r == null ? -1 : table.rows.indexOf(r), v = at < 0 ? -1 : grid.convertRowIndexToView(at);
        if (v >= 0) {
            grid.setRowSelectionInterval(v, v);
            grid.scrollRectToVisible(grid.getCellRect(v, 0, true));
        }
    }

    private boolean onKey(MouseEvent e) {
        int v = grid.columnAtPoint(e.getPoint());
        return v >= 0 && grid.convertColumnIndexToModel(v) == table.keyColumn;
    }

    private void openSelected() {
        Table.Row r = selected();
        if (r != null) {
            stopEditing();
            owner.open(r);
        }
    }

    void duplicate() {
        Table.Row r = selected();
        if (r != null) {
            stopEditing();
            Table.Row copy = table.duplicate(r);
            owner.changed(copy);
            refresh(copy);
        }
    }

    void delete() {
        Table.Row r = selected();
        if (r == null) {
            return;
        }
        if (table.rows.size() == 1) {
            status.accept("A table keeps one row at least");
        } else if (Desk.yes(this, ("Delete " + table.key(r) + "? " + owner.goesWith(r)).strip())) {
            stopEditing();
            table.delete(r);
            owner.changed(r);
            refresh(null);
        }
    }

    /** The help's part made from the columns: what each one holds. */
    public static String columnsHelp(Table table) {
        StringBuilder b = new StringBuilder("## Columns of the table\n\nRows are told apart by **" + table.columns.get(table.keyColumn).name
                + "**: each value once. A column marked required cannot be left empty.\n\n");
        for (Table.Column c : table.columns) {
            b.append("- **").append(c.name).append("** (").append(c.typeText()).append(")").append(c.help.isEmpty() ? "" : ": " + c.help)
                    .append('\n');
        }
        return b.toString();
    }

    /** The rows as the file has them; the view sorts and filters them. */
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
            Table.Row row = table.rows.get(r);
            table.set(row, c, v == null ? "" : v.toString());
            fireTableRowsUpdated(r, r);
            grid.repaint();         // another row's cell may be right or wrong now
            owner.changed(row);
            counts();
        }
    }

    /** Wrong cells red (why in the tooltip), changed rows pale yellow, colours with a swatch. */
    private final class Cells extends DefaultTableCellRenderer {
        private Color swatch;

        @Override
        public Component getTableCellRendererComponent(JTable t, Object value, boolean selected, boolean focus, int row, int col) {
            super.getTableCellRendererComponent(t, value, selected, focus, row, col);
            int c = t.convertColumnIndexToModel(col);
            Table.Row r = table.rows.get(t.convertRowIndexToModel(row));
            Table.Column column = table.columns.get(c);
            String why = table.problem(r, c);
            setToolTipText(why != null ? why : column.name + ": " + column.typeText() + (column.help.isEmpty() ? "" : " - " + column.help)
                    + (c == table.keyColumn && owner.opens() ? " - two clicks open its painting" : ""));
            if (why != null) {
                setBackground(selected ? WRONG_SELECTED : WRONG);
            } else if (!selected) {
                setBackground(r.dirty ? CHANGED : Color.WHITE);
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
