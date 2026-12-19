package editors.settings;

import editors.common.EditorConfig;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JColorChooser;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSlider;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import javax.swing.JToolBar;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Settings editor: a {@code .properties} file whose comment lines describe its settings (see {@link Settings}), shown
 * as a form, a tab per group, with a widget per type (colour picker, number, choice, ticks).
 * <pre>
 *   java -jar settings-editor.jar &lt;config.properties&gt;                      the editor
 *   java -jar settings-editor.jar &lt;config.properties&gt; --list               every setting: group, key, type, value
 *   java -jar settings-editor.jar &lt;config.properties&gt; --set key=value ...  checks and saves values
 * </pre>
 * Config: {@code title}, {@code file} (the settings file, relative to the config).
 */
public final class SettingsEditor {

    private final EditorConfig config;
    private Settings settings;
    private final JFrame frame = new JFrame();
    private final JLabel status = new JLabel(" ");
    private final JTextField search = new JTextField(16);
    private final JTabbedPane tabs = new JTabbedPane();
    private final List<Row> rows = new ArrayList<>();

    public static void main(String[] args) throws Exception {
        String cfg = args.length > 0 && !args[0].startsWith("--") ? args[0] : null;
        List<String> rest = cfg == null ? List.of(args) : List.of(args).subList(1, args.length);
        if (cfg == null && !rest.isEmpty()) {
            System.out.println("Usage: settings-editor <config.properties> [--list | --set key=value ...]");
            System.exit(2);
        }
        if (cfg == null) {
            JFileChooser ch = new JFileChooser(new File("."));
            ch.setDialogTitle("Settings editor: choose a config");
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
                new SettingsEditor(c).open();
            } catch (Exception e) {
                JOptionPane.showMessageDialog(null, e.getMessage(), "Settings editor", JOptionPane.ERROR_MESSAGE);
                System.exit(1);
            }
        });
    }

    static int headless(EditorConfig c, List<String> args) throws Exception {
        Settings s = Settings.read(c.path("file"));
        if (args.getFirst().equals("--list")) {
            for (Settings.Setting x : s.settings) {
                System.out.printf("%-16s %-28s %-24s %s%n", x.group, x.key, x.typeText(), x.value);
            }
            return 0;
        }
        if (!args.getFirst().equals("--set")) {
            System.out.println("Unknown option " + args.getFirst() + " (--list, --set key=value ...)");
            return 2;
        }
        int bad = 0;
        for (String kv : args.subList(1, args.size())) {
            int eq = kv.indexOf('=');
            Settings.Setting x = eq > 0 ? s.get(kv.substring(0, eq).trim()) : null;
            String v = eq > 0 ? kv.substring(eq + 1).trim() : "";
            String why = x == null ? "no such setting" : x.problem(v);
            if (why != null) {
                System.out.println(kv + ": " + why);
                bad++;
            } else {
                x.value = v;
            }
        }
        if (bad > 0) {
            System.out.println("Nothing saved.");
            return 1;
        }
        s.save();
        System.out.println("Saved " + s.file);
        return 0;
    }

    SettingsEditor(EditorConfig c) {
        config = c;
    }

    private void open() throws Exception {
        settings = Settings.read(config.path("file"));
        JToolBar bar = new JToolBar();
        bar.setFloatable(false);
        JButton save = new JButton("Save");
        save.addActionListener(e -> save());
        JButton revert = new JButton("Revert");
        revert.setToolTipText("Reads the file again (drops the changes not saved)");
        revert.addActionListener(e -> revert());
        bar.add(save);
        bar.add(revert);
        bar.addSeparator();
        bar.add(new JLabel("Find "));
        search.setMaximumSize(new Dimension(220, 28));
        search.setToolTipText("Shows the settings whose name or description has this text");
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
        bar.add(Box.createHorizontalGlue());
        bar.add(new JLabel(config.resolve(config.get("file", "")).getFileName().toString() + "  "));

        build();
        status.setBorder(BorderFactory.createEmptyBorder(3, 8, 3, 8));
        frame.getContentPane().add(bar, BorderLayout.NORTH);
        frame.getContentPane().add(tabs, BorderLayout.CENTER);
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
        frame.setSize(980, 760);
        frame.setLocationRelativeTo(null);
        title();
        if (!Boolean.getBoolean("editors.offscreen")) {
            frame.setVisible(true);
        }
    }

    private void build() {
        tabs.removeAll();
        rows.clear();
        for (String g : settings.groups()) {
            JPanel form = new JPanel(new GridBagLayout());
            GridBagConstraints c = new GridBagConstraints();
            c.insets = new Insets(4, 8, 4, 8);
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

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private void filter() {
        String f = search.getText().trim().toLowerCase(Locale.ROOT);
        // The tab in front shows a match if it has one, else the first tab that has one
        String now = tabs.getSelectedIndex() >= 0 ? tabs.getTitleAt(tabs.getSelectedIndex()) : "";
        String first = null;
        boolean here = false;
        for (Row r : rows) {
            boolean on = f.isEmpty() || r.s.key.toLowerCase(Locale.ROOT).contains(f) || r.s.description.toLowerCase(Locale.ROOT).contains(f);
            r.show(on);
            if (on) {
                first = first == null ? r.s.group : first;
                here |= r.s.group.equals(now);
            }
        }
        if (!here && first != null) {
            tabs.setSelectedIndex(tabs.indexOfTab(first));
        }
        status.setText(first == null ? "No setting has " + f : " ");
        tabs.revalidate();
        tabs.repaint();
    }

    private void title() {
        frame.setTitle((settings.changed() ? "* " : "") + config.get("title", "Settings editor"));
    }

    private void save() {
        for (Row r : rows) {
            String why = r.s.problem(r.s.value);
            if (why != null) {
                status.setText(r.s.key + ": " + why + " - not saved");
                return;
            }
        }
        try {
            settings.save();
            for (Row r : rows) {
                r.mark();
            }
            title();
            status.setText("Saved " + settings.file);
        } catch (Exception e) {
            JOptionPane.showMessageDialog(frame, "Cannot save: " + e.getMessage(), "Settings editor", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void revert() {
        try {
            settings = Settings.read(config.path("file"));
            build();
            filter();
            title();
            status.setText("Read " + settings.file + " again");
        } catch (Exception e) {
            JOptionPane.showMessageDialog(frame, e.getMessage(), "Settings editor", JOptionPane.ERROR_MESSAGE);
        }
    }

    private boolean keepChanges() {
        if (!settings.changed()) {
            return true;
        }
        int a = JOptionPane.showConfirmDialog(frame, "Save the changes?", "Settings editor", JOptionPane.YES_NO_CANCEL_OPTION);
        if (a == JOptionPane.YES_OPTION) {
            save();
            return !settings.changed();
        }
        return a == JOptionPane.NO_OPTION;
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
            label = new JLabel(s.description.length() > 52 ? "<html><div style='width:340px'>" + escape(s.description) + "</div></html>" : s.description);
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
            title();
        }

        private JComponent widget() {
            return switch (s.kind) {
                case COLOUR, COLOUR_ALPHA -> colour();
                case INT, NUMBER -> {
                    JTextField f = text(8);
                    yield f;
                }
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
            f.getDocument().addDocumentListener(new DocumentListener() {
                @Override
                public void insertUpdate(DocumentEvent e) {
                    set(f.getText());
                }

                @Override
                public void removeUpdate(DocumentEvent e) {
                    set(f.getText());
                }

                @Override
                public void changedUpdate(DocumentEvent e) {
                    set(f.getText());
                }
            });
            return f;
        }

        private JComponent flags() {
            JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 2, 0));
            Set<String> on = new LinkedHashSet<>();
            for (String w : s.value.split("\\|")) {
                on.add(w.trim());
            }
            List<JCheckBox> boxes = new ArrayList<>();
            for (String w : s.words) {
                JCheckBox b = new JCheckBox(w, on.contains(w));
                boxes.add(b);
                p.add(b);
            }
            for (JCheckBox b : boxes) {
                b.addActionListener(e -> {
                    List<String> picked = new ArrayList<>();
                    for (JCheckBox x : boxes) {
                        if (x.isSelected()) {
                            picked.add(x.getText());
                        }
                    }
                    set(picked.isEmpty() ? "never" : String.join("|", picked));
                });
            }
            return p;
        }

        private JComponent colour() {
            boolean alpha = s.kind == Settings.Kind.COLOUR_ALPHA;
            JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
            JButton swatch = new JButton() {
                @Override
                protected void paintComponent(Graphics g) {
                    g.setColor(Color.WHITE);
                    g.fillRect(0, 0, getWidth(), getHeight());
                    g.setColor(Color.LIGHT_GRAY);
                    for (int y = 0; y < getHeight(); y += 6) {
                        for (int x = (y / 6 % 2) * 6; x < getWidth(); x += 12) {
                            g.fillRect(x, y, 6, 6);
                        }
                    }
                    Color c = parse(s.value, alpha);
                    if (c != null) {
                        g.setColor(c);
                        g.fillRect(0, 0, getWidth(), getHeight());
                    }
                    g.setColor(Color.DARK_GRAY);
                    g.drawRect(0, 0, getWidth() - 1, getHeight() - 1);
                }
            };
            swatch.setPreferredSize(new Dimension(44, 24));
            swatch.setToolTipText("Choose a colour");
            JTextField hex = new JTextField(s.value, alpha ? 8 : 6);
            JSlider opacity = alpha ? new JSlider(0, 255, alphaOf(s.value)) : null;
            Runnable fromHex = () -> {
                set(hex.getText().trim().toUpperCase(Locale.ROOT));
                if (opacity != null && s.problem(s.value) == null) {
                    updating = true;
                    opacity.setValue(alphaOf(s.value));
                    updating = false;
                }
                swatch.repaint();
            };
            hex.getDocument().addDocumentListener(new DocumentListener() {
                @Override
                public void insertUpdate(DocumentEvent e) {
                    fromHex.run();
                }

                @Override
                public void removeUpdate(DocumentEvent e) {
                    fromHex.run();
                }

                @Override
                public void changedUpdate(DocumentEvent e) {
                    fromHex.run();
                }
            });
            swatch.addActionListener(e -> {
                Color now = parse(s.value, false);
                Color picked = JColorChooser.showDialog(frame, s.description, now != null ? now : Color.WHITE);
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

    private static int alphaOf(String v) {
        try {
            return v.length() == 8 ? Integer.parseInt(v.substring(6), 16) : 255;
        } catch (NumberFormatException e) {
            return 255;
        }
    }

    static Color parse(String v, boolean alpha) {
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
