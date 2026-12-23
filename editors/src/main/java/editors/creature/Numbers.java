package editors.creature;

import editors.table.Table;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

/** One row of the project's table as a form: a line a column, red with the reason when its value does not fit. */
@SuppressWarnings("serial")
final class Numbers extends JPanel {

    private static final Color WRONG = new Color(200, 40, 40);

    private Table table;
    private final IntConsumer changed;
    private final JTextArea info = new JTextArea();
    private final JPanel head = new JPanel(new BorderLayout());
    private final JPanel form = new JPanel(new GridBagLayout());
    private final List<Runnable> checks = new ArrayList<>();
    private Table.Row row;

    /** @param changed told the column that changed */
    Numbers(IntConsumer changed) {
        super(new BorderLayout());
        this.changed = changed;
        info.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        info.setEditable(false);
        info.setLineWrap(true);
        info.setWrapStyleWord(true);
        info.setOpaque(false);
        info.setFont(new JLabel().getFont());
        head.add(info, BorderLayout.CENTER);
        add(head, BorderLayout.NORTH);
        JPanel top = new JPanel(new BorderLayout());
        top.add(form, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(top);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        add(scroll, BorderLayout.CENTER);
    }

    /** What the project makes of the row, on top. */
    void info(String s) {
        info.setText(s == null ? "" : s);
    }

    /** Two buttons that move the row one place earlier or later, for a table whose order means something. */
    void order(String earlier, String later, String tip, IntConsumer move) {
        JPanel box = new JPanel(new FlowLayout(FlowLayout.LEFT));
        for (int by : new int[]{-1, 1}) {
            JButton b = new JButton(by < 0 ? earlier : later);
            b.setToolTipText(tip);
            b.addActionListener(e -> move.accept(by));
            box.add(b);
        }
        head.add(box, BorderLayout.SOUTH);
    }

    void show(Table table, Table.Row r) {
        this.table = table;
        row = r;
        form.removeAll();
        checks.clear();
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(2, 6, 2, 6);
        c.anchor = GridBagConstraints.WEST;
        for (int i = 0; i < table.columns.size(); i++) {
            line(i, c);
        }
        checks.forEach(Runnable::run);
        form.revalidate();
        form.repaint();
    }

    private void line(int col, GridBagConstraints c) {
        Table.Column column = table.columns.get(col);
        JLabel name = new JLabel(column.name), why = new JLabel();
        String tip = column.typeText() + (column.help.isEmpty() ? "" : ": " + column.help);
        name.setToolTipText(tip);
        why.setForeground(WRONG);
        Runnable check = () -> {
            String p = table.problem(row, col);
            why.setText(p);
            why.setVisible(p != null);
            name.setForeground(p == null ? null : WRONG);
        };
        checks.add(check);
        JComponent field = field(column, col, check);
        field.setToolTipText(tip);
        c.gridy = 2 * col;
        c.gridx = 0;
        c.weightx = 0;
        c.fill = GridBagConstraints.NONE;
        form.add(name, c);
        c.gridx = 1;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        form.add(field, c);
        c.gridy++;
        form.add(why, c);
    }

    private JComponent field(Table.Column column, int col, Runnable check) {
        String now = row.cells.get(col);
        if (column.kind == Table.Kind.CHOICE || column.kind == Table.Kind.BOOL) {
            JComboBox<String> box = new JComboBox<>();
            if (!column.required) {
                box.addItem("");
            }
            (column.kind == Table.Kind.BOOL ? List.of("true", "false") : column.words).forEach(box::addItem);
            box.setSelectedItem(now);
            box.addActionListener(e -> set(col, (String) box.getSelectedItem(), check));
            return box;
        }
        JTextField text = new JTextField(now);
        text.setPreferredSize(new Dimension(120, 26));
        text.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                set(col, text.getText(), check);
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                set(col, text.getText(), check);
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                set(col, text.getText(), check);
            }
        });
        return text;
    }

    private void set(int col, String value, Runnable check) {
        if (value == null || value.trim().equals(row.cells.get(col))) {
            return;
        }
        table.set(row, col, value);
        check.run();
        changed.accept(col);
    }
}
