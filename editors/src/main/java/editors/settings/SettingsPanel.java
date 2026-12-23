package editors.settings;

import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JColorChooser;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSlider;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;

/**
 * The form of one settings file ({@link Settings}): a tab per group, a line per setting with a widget for its type
 * (colour picker with hex and opacity, number, choice, ticks), a mark when changed or wrong. The settings editor shows
 * one; other editors can add one next to their own work (the creature designer's spawn numbers).
 */
@SuppressWarnings("serial")
public final class SettingsPanel extends JPanel {

    private final Path file;
    private final Consumer<String> status;
    private final Runnable onChange;
    private Settings settings;
    private final JTabbedPane tabs = new JTabbedPane();
    private final List<Row> rows = new ArrayList<>();
    private String filterText = "";

    /** status: shows a line to the user; onChange: called when a value changes (a window title's star). */
    public SettingsPanel(Path file, Consumer<String> status, Runnable onChange) throws IOException {
        super(new BorderLayout());
        this.file = file;
        this.status = status;
        this.onChange = onChange;
        settings = Settings.read(file);
        add(tabs, BorderLayout.CENTER);
        build();
    }

    public Path file() {
        return file;
    }

    public boolean changed() {
        return settings.changed();
    }

    /** Null if every value fits its type, else the first problem. */
    public String problem() {
        for (Row r : rows) {
            String why = r.s.problem(r.s.value);
            if (why != null) {
                return r.s.key + ": " + why;
            }
        }
        return null;
    }

    /** Saves if every value fits; returns whether it saved. */
    public boolean save() throws IOException {
        String why = problem();
        if (why != null) {
            status.accept(why + " - not saved");
            return false;
        }
        settings.save();
        for (Row r : rows) {
            r.mark();
        }
        onChange.run();
        return true;
    }

    /** Reads the file again, dropping the changes not saved. */
    public void revert() throws IOException {
        settings = Settings.read(file);
        build();
        filter(filterText);
        onChange.run();
    }

    private void build() {
        tabs.removeAll();
        rows.clear();
        for (String g : settings.groups()) {
            JPanel form = new JPanel(new GridBagLayout());
            GridBagConstraints c = new GridBagConstraints();
            c.insets = new Insets(3, 8, 3, 8);
            c.anchor = GridBagConstraints.WEST;
            int y = 0;
            String note = settings.groupNotes.getOrDefault(g, "");
            if (!note.isEmpty()) {
                JLabel n = new JLabel("<html><i>" + escape(note) + "</i></html>");
                c.gridx = 0;
                c.gridy = y++;
                c.gridwidth = 3;
                c.fill = GridBagConstraints.HORIZONTAL;
                form.add(n, c);
                c.gridwidth = 1;
                c.fill = GridBagConstraints.NONE;
            }
            for (Settings.Setting s : settings.settings) {
                if (s.group.equals(g)) {
                    Row r = new Row(s);
                    rows.add(r);
                    r.place(form, c, y++);
                }
            }
            c.gridy = y;
            c.weighty = 1;
            form.add(Box.createVerticalGlue(), c);
            JPanel wrap = new JPanel(new BorderLayout());
            wrap.add(form, BorderLayout.NORTH);
            JScrollPane sp = new JScrollPane(wrap);
            sp.getVerticalScrollBar().setUnitIncrement(16);
            tabs.add(g, sp);
        }
    }

    static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /** Shows only the settings whose key or description has this text, greys the tabs without one, brings a tab with one to the front. */
    public void filter(String text) {
        filterText = text;
        String f = text.trim().toLowerCase(Locale.ROOT);
        String now = tabs.getSelectedIndex() >= 0 ? tabs.getTitleAt(tabs.getSelectedIndex()) : "";
        Set<String> found = new LinkedHashSet<>();
        int n = 0;
        for (Row r : rows) {
            boolean on = f.isEmpty() || r.s.key.toLowerCase(Locale.ROOT).contains(f)
                    || r.s.description.toLowerCase(Locale.ROOT).contains(f);
            r.show(on);
            if (on) {
                found.add(r.s.group);
                n++;
            }
        }
        for (int i = 0; i < tabs.getTabCount(); i++) {
            tabs.setEnabledAt(i, found.isEmpty() || found.contains(tabs.getTitleAt(i)));
        }
        if (!found.isEmpty() && !found.contains(now)) {
            tabs.setSelectedIndex(tabs.indexOfTab(found.iterator().next()));
        }
        status.accept(f.isEmpty() ? " " : found.isEmpty() ? "No setting has " + f : n + " found: " + String.join(", ", found));
        tabs.revalidate();
        tabs.repaint();
    }

    /** One setting's line in the form: its description, its widget, a mark when changed, its key. */
    private final class Row {
        final Settings.Setting s;
        final JLabel label;
        final JComponent widget;
        final JLabel mark = new JLabel(" ");
        final JLabel key;
        private boolean updating;

        Row(Settings.Setting s) {
            this.s = s;
            // A long description wraps, so the widgets and keys stay in the window
            label = new JLabel(s.description.length() > 52
                    ? "<html><div style='width:340px'>" + escape(s.description) + "</div></html>" : s.description);
            label.setToolTipText(s.key + "  (" + s.typeText() + ")");
            key = new JLabel(s.key);
            key.setForeground(Color.GRAY);
            key.setFont(key.getFont().deriveFont(Font.PLAIN, 11f));
            mark.setForeground(new Color(200, 120, 0));
            widget = widget();
            mark();
        }

        void place(JPanel form, GridBagConstraints c, int y) {
            c.gridy = y;
            c.gridx = 0;
            c.weightx = 0;
            form.add(label, c);
            c.gridx = 1;
            form.add(widget, c);
            c.gridx = 2;
            c.weightx = 1;
            JPanel end = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
            end.add(mark);
            end.add(key);
            form.add(end, c);
            c.weightx = 0;
        }

        void show(boolean on) {
            label.setVisible(on);
            widget.setVisible(on);
            key.getParent().setVisible(on);
        }

        void mark() {
            String why = s.problem(s.value);
            mark.setText(why != null ? "! " + why : s.changed() ? "changed (was " + s.original + ")" : " ");
            mark.setForeground(why != null ? Color.RED : new Color(200, 120, 0));
        }

        void set(String v) {
            if (updating) {
                return;
            }
            s.value = v;
            mark();
            onChange.run();
        }

        private JComponent widget() {
            return switch (s.kind) {
                case COLOUR, COLOUR_ALPHA -> colour();
                case INT, NUMBER -> text(8);
                case CHOICE -> {
                    JComboBox<String> box = new JComboBox<>(s.words.toArray(String[]::new));
                    box.setSelectedItem(s.value);
                    box.addActionListener(e -> set((String) box.getSelectedItem()));
                    yield box;
                }
                case FLAGS -> flags();
                case BOOL -> {
                    JCheckBox b = new JCheckBox();
                    b.setSelected(s.value.equals("true"));
                    b.addActionListener(e -> set(String.valueOf(b.isSelected())));
                    yield b;
                }
                case TEXT -> text(24);
            };
        }

        private JTextField text(int cols) {
            JTextField f = new JTextField(s.value, cols);
            f.getDocument().addDocumentListener(listener(() -> set(f.getText())));
            return f;
        }

        private JComponent flags() {
            JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 2, 0));
            Set<String> on = new LinkedHashSet<>();
            for (String w : s.value.split("\\|")) {
                on.add(w.trim());
            }
            List<JCheckBox> boxes = new ArrayList<>();
            JLabel none = new JLabel(settings.textOf("never"));
            none.setForeground(new Color(180, 60, 40));
            for (String w : s.words) {
                JCheckBox b = new JCheckBox(settings.textOf(w), on.contains(w));
                b.setActionCommand(w);
                boxes.add(b);
                p.add(b);
            }
            p.add(none);
            showUse(boxes, none);
            for (JCheckBox b : boxes) {
                b.addActionListener(e -> {
                    List<String> picked = boxes.stream().filter(JCheckBox::isSelected).map(JCheckBox::getActionCommand).toList();
                    showUse(boxes, none);
                    set(picked.isEmpty() ? "never" : String.join("|", picked));
                });
            }
            return p;
        }

        /** Always ticked: the other ticks are greyed, they add nothing. No tick: the word for never. */
        private void showUse(List<JCheckBox> boxes, JLabel none) {
            boolean always = boxes.stream().anyMatch(b -> b.isSelected() && b.getActionCommand().equals("always"));
            for (JCheckBox b : boxes) {
                b.setEnabled(!always || b.getActionCommand().equals("always"));
            }
            none.setVisible(boxes.stream().noneMatch(JCheckBox::isSelected));
        }

        private JComponent colour() {
            boolean alpha = s.kind == Settings.Kind.COLOUR_ALPHA;
            JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
            JButton swatch = new JButton() {
                @Override
                protected void paintComponent(Graphics g) {
                    paintSwatch(g, getWidth(), getHeight(), parse(s.value, alpha));
                }
            };
            swatch.setPreferredSize(new Dimension(44, 24));
            swatch.setToolTipText("Choose a colour");
            JTextField hex = new JTextField(s.value, alpha ? 8 : 6);
            JSlider opacity = alpha ? new JSlider(0, 255, alphaOf(s.value)) : null;
            hex.getDocument().addDocumentListener(listener(() -> {
                set(hex.getText().trim().toUpperCase(Locale.ROOT));
                if (opacity != null && s.problem(s.value) == null) {
                    updating = true;
                    opacity.setValue(alphaOf(s.value));
                    updating = false;
                }
                swatch.repaint();
            }));
            swatch.addActionListener(e -> {
                Color now = parse(s.value, false);
                Color picked = JColorChooser.showDialog(SwingUtilities.getWindowAncestor(SettingsPanel.this), s.description,
                        now != null ? now : Color.WHITE);
                if (picked != null) {
                    String rgb = String.format("%02X%02X%02X", picked.getRed(), picked.getGreen(), picked.getBlue());
                    hex.setText(alpha ? rgb + String.format("%02X", opacity.getValue()) : rgb);
                }
            });
            p.add(swatch);
            p.add(hex);
            if (opacity != null) {
                opacity.setPreferredSize(new Dimension(120, 24));
                opacity.setToolTipText("Opacity: clear on the left, solid on the right");
                opacity.addChangeListener(e -> {
                    if (!updating && s.value.length() >= 6) {
                        hex.setText(s.value.substring(0, 6) + String.format("%02X", opacity.getValue()));
                    }
                });
                p.add(new JLabel("opacity"));
                p.add(opacity);
            }
            return p;
        }
    }

    public static DocumentListener listener(Runnable r) {
        return new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                r.run();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                r.run();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                r.run();
            }
        };
    }

    /** A colour swatch over a checkerboard (so see-through colours show as such). */
    public static void paintSwatch(Graphics g, int w, int h, Color c) {
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, w, h);
        g.setColor(Color.LIGHT_GRAY);
        for (int y = 0; y < h; y += 6) {
            for (int x = (y / 6 % 2) * 6; x < w; x += 12) {
                g.fillRect(x, y, 6, 6);
            }
        }
        if (c != null) {
            g.setColor(c);
            g.fillRect(0, 0, w, h);
        }
        g.setColor(Color.DARK_GRAY);
        g.drawRect(0, 0, w - 1, h - 1);
    }

    private static int alphaOf(String v) {
        try {
            return v.length() == 8 ? Integer.parseInt(v.substring(6), 16) : 255;
        } catch (NumberFormatException e) {
            return 255;
        }
    }

    /** RRGGBB or RRGGBBAA (with its opacity when alpha), else null. */
    public static Color parse(String v, boolean alpha) {
        try {
            String t = v.trim();
            if (t.length() == 6) {
                return new Color(Integer.parseInt(t, 16));
            }
            if (t.length() == 8) {
                long x = Long.parseLong(t, 16);
                return new Color((int) (x >> 24 & 255), (int) (x >> 16 & 255), (int) (x >> 8 & 255), alpha ? (int) (x & 255) : 255);
            }
        } catch (NumberFormatException e) {
            // not a colour
        }
        return null;
    }
}
