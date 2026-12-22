package editors.palette;

import editors.common.EditorConfig;
import editors.common.Help;
import editors.common.OpenFiles;
import editors.common.Play;

import javax.imageio.ImageIO;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.JToggleButton;
import javax.swing.JToolBar;
import javax.swing.KeyStroke;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Graphics;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Palette picture editor: a PNG whose colours mean things (a world map, a level layout, a mask), edited with the colours
 * of a legend that the project's config gives, and checked by the project's own command.
 * <pre>
 *   java -jar palette-editor.jar &lt;config.properties&gt;            the editor
 *   java -jar palette-editor.jar &lt;config.properties&gt; --stats    pixels of each legend colour and the unknown ones
 *   java -jar palette-editor.jar &lt;config.properties&gt; --check    the same, then the project's check (exit code: its own)
 * </pre>
 * Config: {@code title}, {@code file} (the picture, relative to the config), {@code color.1 = RRGGBB Name} and so on,
 * optional {@code check.command}, {@code check.preview} and {@code check.warning} (see {@link Checker}).
 */
public final class PaletteEditor {

    private final EditorConfig config;
    private final Legend legend;
    private Path file;
    private Picture pic;
    private Canvas canvas;
    private final JFrame frame = new JFrame();
    private final JPanel legendRows = new JPanel();
    private final JLabel unknownLabel = new JLabel();
    private final JLabel status = new JLabel(" ");
    private final JTextArea report = new JTextArea();
    private final Preview preview = new Preview();
    private final JButton checkButton = new JButton("Check");
    private final JCheckBox showUnknown = new JCheckBox("Unknown colours");
    private final List<JToggleButton> swatches = new ArrayList<>();
    private int color;

    public static void main(String[] args) throws Exception {
        List<String> opts = List.of(args);
        String cfg = args.length > 0 && !args[0].startsWith("--") ? args[0] : null;
        boolean headless = opts.contains("--check") || opts.contains("--stats");
        if (cfg == null && headless) {
            System.out.println("Usage: palette-editor <config.properties> [--stats | --check]");
            System.exit(2);
        }
        if (cfg == null) {
            JFileChooser ch = new JFileChooser(new File("."));
            ch.setDialogTitle("Palette editor: choose a config");
            ch.setFileFilter(new FileNameExtensionFilter("Editor config (.properties)", "properties"));
            if (ch.showOpenDialog(null) != JFileChooser.APPROVE_OPTION) {
                return;
            }
            cfg = ch.getSelectedFile().getPath();
        }
        EditorConfig c = EditorConfig.load(Path.of(cfg));
        if (headless) {
            System.exit(headless(c, opts.contains("--check")));
        }
        SwingUtilities.invokeLater(() -> {
            try {
                new PaletteEditor(c).open(c.path("file"));
            } catch (Exception e) {
                JOptionPane.showMessageDialog(null, e.getMessage(), "Palette editor", JOptionPane.ERROR_MESSAGE);
                System.exit(1);
            }
        });
    }

    /** Prints the legend's pixel counts (and runs the check); returns the exit code. */
    static int headless(EditorConfig c, boolean check) throws Exception {
        Legend legend = Legend.of(c);
        Path f = c.path("file");
        Picture pic = new Picture(read(f));
        System.out.println(f.getFileName() + ": " + pic.w + " x " + pic.h);
        printCount(legend, legend.count(pic.px), pic.px.length);
        if (!check) {
            return 0;
        }
        if (!Checker.configured(c)) {
            System.out.println("No check.command in " + c.file().getFileName());
            return 2;
        }
        Checker.Result r = Checker.run(c, pic.image, f.getFileName().toString(), System.out::println);
        System.out.println("Check: exit " + r.exit() + ", " + r.warnings() + " warning(s)"
                + (r.preview() != null ? ", preview " + r.preview().getWidth() + " x " + r.preview().getHeight() : ""));
        return r.exit();
    }

    private static void printCount(Legend legend, Legend.Count n, int total) {
        for (Map.Entry<Legend.Entry, Integer> e : n.known().entrySet()) {
            System.out.printf("  #%s %-34s %9d px %5.1f%%%n", Legend.hex(e.getKey().rgb()), e.getKey().name(), e.getValue(),
                    100.0 * e.getValue() / total);
        }
        System.out.printf("  %d px in %d colour(s) outside the legend%n", n.unknownTotal(), n.unknown().size());
        int shown = 0;
        for (Map.Entry<Integer, Integer> e : n.unknown().entrySet()) {
            if (shown++ == 10) {
                break;
            }
            System.out.printf("    #%s %d px%n", Legend.hex(e.getKey()), e.getValue());
        }
    }

    private static BufferedImage read(Path file) throws IOException {
        return OpenFiles.read(file, PaletteEditor::picture);
    }

    private static BufferedImage picture(Path f) throws IOException {
        BufferedImage img = ImageIO.read(f.toFile());
        if (img == null) {
            throw new IOException(f + " is not a picture");
        }
        return img;
    }

    PaletteEditor(EditorConfig c) {
        config = c;
        legend = Legend.of(c);
        color = legend.entries.getFirst().rgb();
    }

    private void open(Path f) throws IOException {
        file = f;
        pic = new Picture(read(f));
        build();
        showUnknown.addActionListener(e -> refreshOverlay());
        checkButton.addActionListener(e -> check());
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
        frame.setSize(1400, 900);
        frame.setLocationRelativeTo(null);
        // -Deditors.offscreen=true: built but not shown (tests paint it into a picture)
        if (!Boolean.getBoolean("editors.offscreen")) {
            frame.setVisible(true);
            SwingUtilities.invokeLater(canvas::fit);
        }
    }

    // ---------------------------------------------------------------- window

    /** The window's contents for the picture open now; again for each picture opened. */
    private void build() {
        canvas = new Canvas(pic, this::edited, this::picked, s -> status.setText(s));
        canvas.color = color;
        canvas.nameOf = rgb -> {
            Legend.Entry e = legend.of(rgb);
            return e != null ? e.name() : "(not in the legend)";
        };

        JToolBar tools = new JToolBar();
        tools.setFloatable(false);
        ButtonGroup group = new ButtonGroup();
        tool(tools, group, "Pencil", "P", Canvas.Tool.PENCIL, "One pixel");
        JToggleButton brush = tool(tools, group, "Brush", "B", Canvas.Tool.BRUSH, "A round brush of the size on the right");
        tool(tools, group, "Line", "L", Canvas.Tool.LINE, "Drag: a line of the brush's size");
        tool(tools, group, "Rectangle", "R", Canvas.Tool.RECT, "Drag: a filled rectangle");
        tool(tools, group, "Fill", "F", Canvas.Tool.FILL, "Fills the area of one colour (four sides)");
        tool(tools, group, "Pick", "I", Canvas.Tool.PICK, "Takes the colour under the pointer (right click does it with any tool)");
        brush.setSelected(true);
        tools.addSeparator();
        tools.add(new JLabel("Size "));
        JSpinner size = new JSpinner(new SpinnerNumberModel(canvas.size, 1, 128, 1));
        size.setMaximumSize(new Dimension(64, 28));
        size.addChangeListener(e -> canvas.size = (Integer) size.getValue());
        tools.add(size);
        tools.addSeparator();
        tools.add(tip(button("Fit", e -> canvas.fit()), "Shows the whole picture"));
        tools.add(tip(button("1:1", e -> canvas.zoomCentre(1 / canvas.scale())), "One screen pixel a picture pixel"));
        tools.add(tip(button("Undo", e -> undo(true)), "Ctrl+Z"));
        tools.add(tip(button("Redo", e -> undo(false)), "Ctrl+Y"));
        tools.addSeparator();
        showUnknown.setToolTipText("Darkens every legend colour so the others stand out");
        tools.add(showUnknown);
        tools.add(Box.createHorizontalGlue());
        tools.add(tip(button("Open...", e -> openOther()), "Opens another picture"));
        tools.add(tip(button("Save", e -> save(file)), "Writes the picture (Ctrl+S)"));
        tools.add(tip(button("Save as...", e -> saveAs()), "Writes the picture under another name"));
        if (Play.configured(config)) {
            JButton play = button("Play", e -> play());
            play.setToolTipText("Saves, then starts the game on the saved picture (play.command)");
            tools.add(play);
        }

        legendRows.setLayout(new BoxLayout(legendRows, BoxLayout.Y_AXIS));
        ButtonGroup swatchGroup = new ButtonGroup();
        for (Legend.Entry e : legend.entries) {
            JToggleButton b = new JToggleButton(e.name(), swatch(e.rgb()));
            b.setHorizontalAlignment(JToggleButton.LEFT);
            b.setToolTipText("#" + Legend.hex(e.rgb()));
            b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
            b.setAlignmentX(Component.LEFT_ALIGNMENT);
            b.addActionListener(a -> setColor(e.rgb()));
            swatchGroup.add(b);
            swatches.add(b);
            legendRows.add(b);
        }
        setColor(color);
        unknownLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        unknownLabel.setBorder(BorderFactory.createEmptyBorder(8, 4, 4, 4));
        legendRows.add(unknownLabel);
        JPanel legendPane = new JPanel(new BorderLayout());
        legendPane.add(new JScrollPane(legendRows), BorderLayout.CENTER);
        JLabel keys = new JLabel("<html>Keys 1-9, 0: the first ten colours.<br>Wheel: zoom. Middle button or Space + drag: move."
                + "<br>Right click: pick a colour. Ctrl+Z / Ctrl+Y: undo / redo.</html>");
        keys.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        legendPane.add(keys, BorderLayout.SOUTH);

        report.setEditable(false);
        report.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        JPanel checkPane = new JPanel(new BorderLayout());
        JPanel checkTop = new JPanel(new BorderLayout());
        checkButton.setEnabled(Checker.configured(config));
        checkButton.setToolTipText(Checker.configured(config)
                ? "Runs the project's check on the picture as it is here (unsaved changes too)" : "No check.command in the config");
        checkTop.add(checkButton, BorderLayout.WEST);
        checkPane.add(checkTop, BorderLayout.NORTH);
        JSplitPane checkSplit = new JSplitPane(JSplitPane.VERTICAL_SPLIT, preview, new JScrollPane(report));
        checkSplit.setResizeWeight(0.55);
        checkPane.add(checkSplit, BorderLayout.CENTER);

        JTabbedPane side = new JTabbedPane();
        side.add("Legend", legendPane);
        side.add("Check", checkPane);
        // The help, a tab of its own beside the legend (F1 or the Help button go to it and back)
        Help help = Help.of(config, "palette");
        side.add("Help", help);
        if (help.placedBy(on -> side.setSelectedComponent(on ? help : legendPane))) {
            side.setSelectedComponent(help);
        }
        side.addChangeListener(e -> help.seen(side.getSelectedComponent() == help));
        tools.add(help.button(frame.getRootPane()));
        side.setPreferredSize(new Dimension(380, 700));

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, canvas, side);
        split.setResizeWeight(1);
        status.setBorder(BorderFactory.createEmptyBorder(3, 8, 3, 8));

        frame.getContentPane().add(tools, BorderLayout.NORTH);
        frame.getContentPane().add(split, BorderLayout.CENTER);
        frame.getContentPane().add(status, BorderLayout.SOUTH);
        keys();
        refreshCounts();
        title();
    }

    private JToggleButton tool(JToolBar bar, ButtonGroup group, String name, String key, Canvas.Tool t, String tip) {
        JToggleButton b = new JToggleButton(name);
        b.setToolTipText(tip + " (" + key + ")");
        b.addActionListener(e -> canvas.tool = t);
        group.add(b);
        bar.add(b);
        bind(key, () -> {
            b.setSelected(true);
            canvas.tool = t;
        });
        return b;
    }

    private static JButton tip(JButton b, String tip) {
        b.setToolTipText(tip);
        return b;
    }

    private static JButton button(String name, ActionListener a) {
        JButton b = new JButton(name);
        b.addActionListener(a);
        return b;
    }

    private void keys() {
        bind("ctrl Z", () -> undo(true));
        bind("ctrl Y", () -> undo(false));
        bind("ctrl shift Z", () -> undo(false));
        bind("ctrl S", () -> save(file));
        for (int i = 0; i < 10 && i < legend.entries.size(); i++) {
            int rgb = legend.entries.get(i).rgb();
            bind(String.valueOf((i + 1) % 10), () -> setColor(rgb));
        }
    }

    /** Ctrl keys work anywhere in the window; plain letters and digits only on the picture (not while typing a size). */
    private void bind(String key, Runnable r) {
        JComponent root = key.contains("ctrl") ? frame.getRootPane() : canvas;
        root.getInputMap(key.contains("ctrl") ? JComponent.WHEN_IN_FOCUSED_WINDOW
                : JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(key), key);
        root.getActionMap().put(key, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                r.run();
            }
        });
    }

    private static Icon swatch(int rgb) {
        return new Icon() {
            @Override
            public void paintIcon(Component c, Graphics g, int x, int y) {
                g.setColor(new Color(rgb));
                g.fillRect(x, y, 20, 16);
                g.setColor(Color.GRAY);
                g.drawRect(x, y, 20, 16);
            }

            @Override
            public int getIconWidth() {
                return 22;
            }

            @Override
            public int getIconHeight() {
                return 18;
            }
        };
    }

    // ---------------------------------------------------------------- actions

    private void setColor(int rgb) {
        color = rgb;
        canvas.color = rgb;
        for (int i = 0; i < legend.entries.size(); i++) {
            if (legend.entries.get(i).rgb() == rgb) {
                swatches.get(i).setSelected(true);
            }
        }
    }

    private void picked(int rgb) {
        if (legend.of(rgb) == null) {
            status.setText("#" + Legend.hex(rgb) + " is not in the legend: not picked");
            return;
        }
        setColor(rgb);
    }

    private void edited() {
        refreshCounts();
        refreshOverlay();
        title();
    }

    private void undo(boolean back) {
        if (back ? pic.undo() : pic.redo()) {
            edited();
            canvas.repaint();
        }
    }

    private void refreshCounts() {
        Legend.Count n = legend.count(pic.px);
        for (int i = 0; i < legend.entries.size(); i++) {
            Legend.Entry e = legend.entries.get(i);
            int c = n.known().get(e);
            swatches.get(i).setText((i < 10 ? (i + 1) % 10 + "  " : "    ") + e.name() + "   "
                    + String.format("%.1f%%", 100.0 * c / pic.px.length));
        }
        if (n.unknownTotal() == 0) {
            unknownLabel.setText("Every pixel is a legend colour.");
        } else {
            StringBuilder sb = new StringBuilder("<html><b>" + n.unknownTotal() + " px in " + n.unknown().size()
                    + " colour(s) outside the legend</b>");
            int shown = 0;
            for (Map.Entry<Integer, Integer> e : n.unknown().entrySet()) {
                if (shown++ == 8) {
                    sb.append("<br>...");
                    break;
                }
                sb.append("<br>#").append(Legend.hex(e.getKey())).append(": ").append(e.getValue()).append(" px");
            }
            unknownLabel.setText(sb.append("</html>").toString());
        }
    }

    private void refreshOverlay() {
        if (!showUnknown.isSelected()) {
            canvas.unknownOverlay = null;
        } else {
            BufferedImage o = new BufferedImage(pic.w, pic.h, BufferedImage.TYPE_INT_ARGB);
            int[] out = ((DataBufferInt) o.getRaster().getDataBuffer()).getData();
            for (int i = 0; i < out.length; i++) {
                out[i] = legend.of(pic.px[i]) != null ? 0xC8000000 : 0;
            }
            canvas.unknownOverlay = o;
        }
        canvas.repaint();
    }

    private void title() {
        frame.setTitle((pic.dirty() ? "* " : "") + file.getFileName() + " - " + config.get("title", "Palette editor"));
    }

    private boolean keepChanges() {
        if (!pic.dirty()) {
            return true;
        }
        int a = JOptionPane.showConfirmDialog(frame, "Save the changes to " + file.getFileName() + "?", "Palette editor",
                JOptionPane.YES_NO_CANCEL_OPTION);
        return a == JOptionPane.NO_OPTION || a == JOptionPane.YES_OPTION && save(file);
    }

    private boolean save(Path f) {
        if (f.equals(file) && !OpenFiles.mayWrite(frame, f)) {
            return false;
        }
        try {
            ByteArrayOutputStream png = new ByteArrayOutputStream();
            ImageIO.write(pic.image, "png", png);
            OpenFiles.write(f, png.toByteArray());
            file = f;
            pic.saved();
            title();
            status.setText("Saved " + f);
            return true;
        } catch (IOException e) {
            JOptionPane.showMessageDialog(frame, "Cannot save " + f + ": " + e.getMessage(), "Palette editor", JOptionPane.ERROR_MESSAGE);
            return false;
        }
    }

    /** The Play button: saves the picture if it changed, then starts the project's program on it (play.command). */
    private void play() {
        if (pic.dirty() && !save(file)) {
            return;
        }
        Play.start(config, Map.of("file", file.toString(), "picture", file.toString(), "name", file.getFileName().toString()),
                status::setText);
    }

    private void saveAs() {
        JFileChooser ch = new JFileChooser(file.getParent().toFile());
        ch.setSelectedFile(file.toFile());
        ch.setFileFilter(new FileNameExtensionFilter("PNG picture", "png"));
        if (ch.showSaveDialog(frame) == JFileChooser.APPROVE_OPTION) {
            File f = ch.getSelectedFile();
            Path p = f.getName().toLowerCase().endsWith(".png") ? f.toPath() : Path.of(f.getPath() + ".png");
            if (Files.exists(p) && !p.equals(file)
                    && JOptionPane.showConfirmDialog(frame, p.getFileName() + " exists. Replace it?", "Palette editor",
                    JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) {
                return;
            }
            save(p);
        }
    }

    private void openOther() {
        if (!keepChanges()) {
            return;
        }
        JFileChooser ch = new JFileChooser(file.getParent().toFile());
        ch.setFileFilter(new FileNameExtensionFilter("PNG picture", "png"));
        if (ch.showOpenDialog(frame) == JFileChooser.APPROVE_OPTION) {
            try {
                Picture p = new Picture(read(ch.getSelectedFile().toPath()));
                frame.getContentPane().removeAll();
                swatches.clear();
                legendRows.removeAll();
                file = ch.getSelectedFile().toPath();
                pic = p;
                build();
                refreshOverlay();
                frame.revalidate();
                SwingUtilities.invokeLater(canvas::fit);
            } catch (IOException e) {
                JOptionPane.showMessageDialog(frame, e.getMessage(), "Palette editor", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void check() {
        checkButton.setEnabled(false);
        report.setText("");
        BufferedImage copy = new BufferedImage(pic.w, pic.h, BufferedImage.TYPE_INT_RGB);
        copy.setRGB(0, 0, pic.w, pic.h, pic.px, 0, pic.w);
        String name = file.getFileName().toString();
        Thread t = new Thread(() -> {
            String end;
            BufferedImage shown = null;
            try {
                Checker.Result r = Checker.run(config, copy, name, line -> SwingUtilities.invokeLater(() -> report.append(line + "\n")));
                shown = r.preview();
                end = "Check done: exit " + r.exit() + ", " + r.warnings() + " warning(s)";
            } catch (Exception e) {
                end = "Check failed: " + e.getMessage();
            }
            String msg = end;
            BufferedImage img = shown;
            SwingUtilities.invokeLater(() -> {
                report.append(msg + "\n");
                status.setText(msg);
                preview.set(img);
                checkButton.setEnabled(true);
            });
        }, "check");
        t.setDaemon(true);
        t.start();
    }

    /** The check's picture, scaled to fit. */
    @SuppressWarnings("serial")
    private static final class Preview extends JComponent {
        private BufferedImage img;

        Preview() {
            setPreferredSize(new Dimension(360, 360));
        }

        void set(BufferedImage i) {
            img = i;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0;
            g.setColor(new Color(30, 30, 34));
            g.fillRect(0, 0, getWidth(), getHeight());
            if (img == null) {
                g.setColor(Color.GRAY);
                g.drawString("Check: the project's preview shows here", 10, 20);
                return;
            }
            double s = Math.min((double) getWidth() / img.getWidth(), (double) getHeight() / img.getHeight());
            int w = (int) (img.getWidth() * s), h = (int) (img.getHeight() * s);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(img, (getWidth() - w) / 2, (getHeight() - h) / 2, w, h, null);
        }
    }
}
