package editors.tilemap;

import editors.common.EditorConfig;
import editors.common.Help;
import editors.common.OpenFiles;
import editors.common.Play;

import javax.imageio.ImageIO;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.ButtonGroup;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.JToolBar;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Graphics;
import java.awt.GridLayout;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Tile map editor: text tile maps ({@link Grid}) drawn with the project's tile pictures, layer by layer. Pencil,
 * rectangle, fill, picker (also the right button), undo and redo, zoom with the wheel, move with the middle button;
 * new map, resize; a "Solid" view marks the cells a walker cannot cross.
 * <pre>
 *   java -jar tilemap-editor.jar &lt;config.properties&gt; [map]             the editor
 *   java -jar tilemap-editor.jar &lt;config.properties&gt; --check [map ...]  problems (unknown ids, ragged rows); exit 1 if any
 *   java -jar tilemap-editor.jar &lt;config.properties&gt; --stats [map]     size, layers, tiles used
 *   java -jar tilemap-editor.jar &lt;config.properties&gt; --png map out.png [pixels a cell]   the map as a picture
 * </pre>
 * Config: {@code folder} (the maps), {@code maps} (names to list first), {@code file} (the map opened first),
 * {@code cell.separator} ({@code space} by default), {@code layer.separator} ({@code :}), {@code layers} (their names),
 * {@code tiles.folder}, {@code tile.<id> = <picture> <name>}, {@code empty} (the id drawn as nothing above layer 1,
 * default 0), {@code solid} (ids that block, for the Solid view), {@code new.fill} (layer 1's id in a new map).
 */
public final class TileMapEditor {

    record Tile(int id, String name, BufferedImage image) {
    }

    private final EditorConfig config;
    private final Map<Integer, Tile> tiles = new TreeMap<>();
    private final Set<Integer> solid = new HashSet<>();
    private final List<String> layerNames = new ArrayList<>();
    private final int empty;
    private final String cellSep, layerSep;
    private Grid grid;
    private Path file;
    private int layer;
    private int tile = 1;
    private final JFrame frame = new JFrame();
    private final JLabel status = new JLabel(" ");
    private final Canvas canvas = new Canvas();
    private final DefaultListModel<Tile> paletteModel = new DefaultListModel<>();
    private final JList<Tile> palette = new JList<>(paletteModel);
    private final JComboBox<String> layerBox = new JComboBox<>();
    private final JComboBox<String> mapBox = new JComboBox<>();
    private final JCheckBox gridBox = new JCheckBox("Grid", true), solidBox = new JCheckBox("Solid"),
            onlyBox = new JCheckBox("This layer only");
    private enum Tool {
        PENCIL("Pencil (P)", "Click or drag: the chosen tile on the chosen layer"),
        RECT("Rectangle (R)", "Drag from one corner to the other: a rectangle of the chosen tile"),
        FILL("Fill (F)", "The area of the same tile on this layer"),
        PICK("Picker (I)", "Takes the tile under the pointer on this layer (the right button does it with any tool)");

        final String label, help;

        Tool(String label, String help) {
            this.label = label;
            this.help = help;
        }
    }

    private Tool tool = Tool.PENCIL;
    private final Map<Tool, JToggleButton> toolButtons = new LinkedHashMap<>();

    public static void main(String[] args) throws Exception {
        String cfg = args.length > 0 && !args[0].startsWith("--") ? args[0] : null;
        List<String> rest = cfg == null ? List.of(args) : List.of(args).subList(1, args.length);
        if (cfg == null) {
            JFileChooser ch = new JFileChooser(new File("."));
            ch.setDialogTitle("Tile map editor: choose a config");
            if (ch.showOpenDialog(null) != JFileChooser.APPROVE_OPTION) {
                return;
            }
            cfg = ch.getSelectedFile().getPath();
        }
        EditorConfig c = EditorConfig.load(Path.of(cfg));
        TileMapEditor ed = new TileMapEditor(c);
        if (!rest.isEmpty() && rest.getFirst().startsWith("--")) {
            System.exit(ed.headless(rest));
        }
        String first = rest.isEmpty() ? null : rest.getFirst();
        SwingUtilities.invokeLater(() -> {
            try {
                ed.open(first);
            } catch (Exception e) {
                JOptionPane.showMessageDialog(null, e.getMessage(), "Tile map editor", JOptionPane.ERROR_MESSAGE);
                System.exit(1);
            }
        });
    }

    TileMapEditor(EditorConfig c) throws IOException {
        config = c;
        String cs = c.get("cell.separator", "space");
        cellSep = cs.equals("space") ? " " : cs.equals("tab") ? "\t" : cs;
        layerSep = c.get("layer.separator", ":");
        empty = c.getInt("empty", 0);
        for (String s : c.get("solid", "").trim().split("\\s+")) {
            if (!s.isEmpty()) {
                solid.add(Integer.parseInt(s));
            }
        }
        for (String s : c.get("layers", "").trim().split("\\s+")) {
            if (!s.isEmpty()) {
                layerNames.add(s);
            }
        }
        Path folder = c.has("tiles.folder") ? c.path("tiles.folder") : c.dir();
        for (int id = 0; id < 10000; id++) {
            if (!c.has("tile." + id)) {
                continue;
            }
            String[] v = c.get("tile." + id, "").trim().split("\\s+", 2);
            BufferedImage img = null;
            Path p = folder.resolve(v[0]);
            if (Files.isRegularFile(p)) {
                img = ImageIO.read(p.toFile());
            }
            tiles.put(id, new Tile(id, v.length > 1 ? v[1] : v[0], img));
        }
    }

    // ------------------------------------------------------------------ HEADLESS

    private Path mapPath(String name) {
        Path p = Path.of(name);
        if (p.isAbsolute() || Files.isRegularFile(p)) {
            return p;
        }
        return config.has("folder") ? config.path("folder").resolve(name) : config.resolve(name);
    }

    private List<String> maps() {
        List<String> m = new ArrayList<>();
        for (String s : config.get("maps", "").trim().split("\\s+")) {
            if (!s.isEmpty()) {
                m.add(s);
            }
        }
        return m;
    }

    int headless(List<String> args) throws Exception {
        String what = args.getFirst();
        List<String> names = new ArrayList<>(args.subList(1, args.size()));
        switch (what) {
            case "--check", "--stats" -> {
                if (names.isEmpty()) {
                    names.addAll(maps());
                }
                int bad = 0;
                for (String n : names) {
                    Grid g = Grid.read(mapPath(n), cellSep, layerSep);
                    List<String> p = new ArrayList<>(g.problems);
                    Map<Integer, Integer>[] used = counts(g);
                    for (int l = 0; l < g.layers; l++) {
                        for (int id : used[l].keySet()) {
                            if (!tiles.containsKey(id)) {
                                p.add(layerName(l) + ": tile id " + id + " is not in the config (" + used[l].get(id) + " cells)");
                            }
                        }
                    }
                    System.out.println(n + ": " + g.cols + " x " + g.rows + ", " + g.layers + " layer"
                            + (g.layers == 1 ? "" : "s") + ", " + p.size() + " problems");
                    p.forEach(x -> System.out.println("  " + x));
                    if (what.equals("--stats")) {
                        for (int l = 0; l < g.layers; l++) {
                            StringBuilder b = new StringBuilder("  " + layerName(l) + ":");
                            used[l].entrySet().stream().sorted((a, z) -> z.getValue() - a.getValue())
                                    .forEach(e -> b.append(" ").append(name(e.getKey())).append(" ").append(e.getValue()));
                            System.out.println(b);
                        }
                    }
                    bad += p.size();
                }
                return bad == 0 ? 0 : 1;
            }
            case "--png" -> {
                if (names.size() < 2) {
                    System.out.println("--png <map> <out.png> [pixels a cell]");
                    return 2;
                }
                Grid g = Grid.read(mapPath(names.get(0)), cellSep, layerSep);
                int px = names.size() > 2 ? Integer.parseInt(names.get(2)) : 16;
                BufferedImage img = new BufferedImage(g.cols * px, g.rows * px, BufferedImage.TYPE_INT_RGB);
                Graphics2D gr = img.createGraphics();
                grid = g;
                drawMap(gr, 0, 0, px, g.cols, g.rows, false, -1);
                gr.dispose();
                ImageIO.write(img, "png", new File(names.get(1)));
                System.out.println("Wrote " + names.get(1) + " (" + img.getWidth() + " x " + img.getHeight() + ")");
                return 0;
            }
            default -> {
                System.out.println("Unknown option " + what + " (--check, --stats, --png)");
                return 2;
            }
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Map<Integer, Integer>[] counts(Grid g) {
        Map<Integer, Integer>[] used = new Map[g.layers];
        for (int l = 0; l < g.layers; l++) {
            used[l] = new TreeMap<>();
            for (int r = 0; r < g.rows; r++) {
                for (int c = 0; c < g.cols; c++) {
                    used[l].merge(g.ids[l][r][c], 1, Integer::sum);
                }
            }
        }
        return used;
    }

    private String layerName(int l) {
        return l < layerNames.size() ? layerNames.get(l) : "Layer " + (l + 1);
    }

    private String name(int id) {
        Tile t = tiles.get(id);
        return t == null ? "#" + id + "?" : t.name;
    }

    /** Draws cells [0, cols) x [0, rows) at (x, y), px pixels a cell; onlyLayer >= 0 draws that layer alone. */
    private void drawMap(Graphics2D g, int x, int y, double px, int cols, int rows, boolean solidView, int onlyLayer) {
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        int size = (int) Math.ceil(px);
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                int sx = x + (int) Math.floor(c * px), sy = y + (int) Math.floor(r * px);
                boolean blocks = false;
                g.setColor(Color.BLACK);
                g.fillRect(sx, sy, size, size);
                for (int l = 0; l < grid.layers; l++) {
                    int id = grid.ids[l][r][c];
                    blocks |= solid.contains(id);
                    if (onlyLayer >= 0 && l != onlyLayer || l > 0 && id == empty) {
                        continue;
                    }
                    Tile t = tiles.get(id);
                    if (t != null && t.image != null) {
                        g.drawImage(t.image, sx, sy, size, size, null);
                    } else {
                        g.setColor(Color.MAGENTA);
                        g.fillRect(sx, sy, size, size);
                        if (px >= 14) {
                            g.setColor(Color.BLACK);
                            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, Math.max(8, size / 3)));
                            g.drawString(String.valueOf(id), sx + 2, sy + size / 2 + 4);
                        }
                    }
                }
                if (solidView && blocks) {
                    g.setColor(new Color(230, 40, 40, 110));
                    g.fillRect(sx, sy, size, size);
                }
            }
        }
    }

    // ------------------------------------------------------------------ WINDOW

    private void open(String first) throws Exception {
        JToolBar bar = new JToolBar();
        bar.setFloatable(false);
        fileButtons(bar);
        layerChoice(bar);
        toolButtons(bar);
        viewBoxes(bar);
        bar.add(Box.createHorizontalGlue());
        Help help = Help.of(config, "tilemap").add(layersHelp());
        bar.add(help.button(frame.getRootPane()));

        status.setBorder(BorderFactory.createEmptyBorder(3, 8, 3, 8));
        frame.getContentPane().add(bar, BorderLayout.NORTH);
        frame.getContentPane().add(tileList(), BorderLayout.WEST);
        frame.getContentPane().add(help.dock(canvas), BorderLayout.CENTER);
        frame.getContentPane().add(status, BorderLayout.SOUTH);
        keys();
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
        frame.setSize(1280, 820);
        frame.setLocationRelativeTo(null);
        Path start = first != null ? mapPath(first) : config.has("file") ? config.path("file") : maps().isEmpty() ? null
                : mapPath(maps().getFirst());
        if (start != null) {
            load(start);
        }
        select(tile);
        if (!Boolean.getBoolean("editors.offscreen")) {
            frame.setVisible(true);
        }
    }

    /** The tiles on the left, with the field that filters them. */
    private JPanel tileList() {
        palette.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        palette.setCellRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean sel, boolean focus) {
                super.getListCellRendererComponent(list, value, index, sel, focus);
                Tile t = (Tile) value;
                setText(t.id + "  " + t.name + (solid.contains(t.id) ? "  (solid)" : ""));
                setIcon(icon(t));
                return this;
            }
        });
        palette.addListSelectionListener(e -> {
            Tile t = palette.getSelectedValue();
            if (t != null) {
                tile = t.id;
                say();
            }
        });
        showTiles("");
        JTextField find = new JTextField();
        find.setToolTipText("Shows the tiles whose name or id has this text");
        find.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                showTiles(find.getText());
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                showTiles(find.getText());
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                showTiles(find.getText());
            }
        });
        JPanel left = new JPanel(new BorderLayout(0, 4));
        left.add(find, BorderLayout.NORTH);
        left.add(new JScrollPane(palette), BorderLayout.CENTER);
        left.setPreferredSize(new Dimension(230, 400));
        left.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));
        return left;
    }

    /** Lists the tiles with this text in their name, or this id. */
    private void showTiles(String text) {
        String f = text.trim().toLowerCase(Locale.ROOT);
        paletteModel.clear();
        for (Tile t : tiles.values()) {
            if (f.isEmpty() || t.name.toLowerCase(Locale.ROOT).contains(f) || String.valueOf(t.id).equals(f)) {
                paletteModel.addElement(t);
            }
        }
    }

    /** The project's maps, the file buttons, Play, undo and redo. */
    private void fileButtons(JToolBar bar) {
        for (String m : maps()) {
            mapBox.addItem(m);
        }
        mapBox.setMaximumSize(new Dimension(170, 28));
        mapBox.setToolTipText("The project's maps");
        mapBox.addActionListener(e -> {
            String m = (String) mapBox.getSelectedItem();
            if (m != null && !samePath(mapPath(m), file)) {
                if (keepChanges()) {
                    load(mapPath(m));
                } else {
                    showInList();
                }
            }
        });
        bar.add(mapBox);
        bar.add(button("Open...", "Opens another map file", this::openFile));
        bar.add(button("Save", "Ctrl+S", () -> save(file)));
        bar.add(button("Save as...", "Saves under another name", this::saveAs));
        bar.add(button("New...", "A new map: size and layers", this::newMap));
        bar.add(button("Resize...", "Changes the map's size (keeps the top left corner)", this::resize));
        if (Play.configured(config)) {
            bar.add(button("Play", "Saves, then starts the game on this map (play.command)", this::play));
        }
        bar.addSeparator();
        bar.add(button("Undo", "Ctrl+Z", () -> undo(true)));
        bar.add(button("Redo", "Ctrl+Y", () -> undo(false)));
        bar.addSeparator();
    }

    private void layerChoice(JToolBar bar) {
        bar.add(new JLabel("Layer "));
        layerBox.setMaximumSize(new Dimension(120, 28));
        layerBox.setToolTipText("The layer you draw on (the tile list draws on it)");
        layerBox.addActionListener(e -> {
            layer = Math.max(0, layerBox.getSelectedIndex());
            canvas.repaint();
            say();
        });
        bar.add(layerBox);
        bar.addSeparator();
    }

    private void toolButtons(JToolBar bar) {
        ButtonGroup group = new ButtonGroup();
        for (Tool t : Tool.values()) {
            JToggleButton b = new JToggleButton(t.label, t == tool);
            b.setToolTipText(t.help);
            b.addActionListener(e -> tool = t);
            group.add(b);
            bar.add(b);
            toolButtons.put(t, b);
        }
        bar.addSeparator();
    }

    private void viewBoxes(JToolBar bar) {
        for (JCheckBox b : new JCheckBox[]{gridBox, solidBox, onlyBox}) {
            b.addActionListener(e -> canvas.repaint());
            bar.add(b);
        }
        gridBox.setToolTipText("Draws the edges of the cells");
        solidBox.setToolTipText("Red: cells a walker cannot cross (a solid tile on any layer)");
        onlyBox.setToolTipText("Draws the chosen layer alone");
    }

    /** The help's part made from the config: this project's layers, empty tile and solid tiles. */
    private String layersHelp() {
        StringBuilder b = new StringBuilder("## This project's layers and tiles\n\n");
        if (!layerNames.isEmpty()) {
            b.append("- Layers, from the first up: **").append(String.join("**, **", layerNames)).append("**.\n");
        }
        b.append("- Tile ").append(empty).append(" (").append(name(empty)).append(") draws nothing above the first layer.\n");
        if (!solid.isEmpty()) {
            List<String> s = new ArrayList<>();
            for (int id : new TreeSet<>(solid)) {
                s.add(id + " " + name(id));
            }
            b.append("- Solid tiles, which walkers cannot cross (the Solid view): ").append(String.join(", ", s)).append(".\n");
        }
        b.append("- ").append(tiles.size()).append(" tiles in all, listed on the left with their id.\n");
        return b.toString();
    }

    private ImageIcon icon(Tile t) {
        BufferedImage b = new BufferedImage(24, 24, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = b.createGraphics();
        if (t.image != null) {
            g.drawImage(t.image, 0, 0, 24, 24, null);
        } else {
            g.setColor(Color.MAGENTA);
            g.fillRect(0, 0, 24, 24);
        }
        g.setColor(Color.DARK_GRAY);
        g.drawRect(0, 0, 23, 23);
        g.dispose();
        return new ImageIcon(b);
    }

    private static JButton button(String text, String tip, Runnable r) {
        JButton b = new JButton(text);
        b.setToolTipText(tip);
        b.addActionListener(e -> r.run());
        return b;
    }

    private void keys() {
        JComponent root = frame.getRootPane();
        bind(root, JComponent.WHEN_IN_FOCUSED_WINDOW, "ctrl S", () -> save(file));
        bind(root, JComponent.WHEN_IN_FOCUSED_WINDOW, "ctrl Z", () -> undo(true));
        bind(root, JComponent.WHEN_IN_FOCUSED_WINDOW, "ctrl Y", () -> undo(false));
        bind(canvas, JComponent.WHEN_FOCUSED, "P", () -> toolButtons.get(Tool.PENCIL).doClick());
        bind(canvas, JComponent.WHEN_FOCUSED, "R", () -> toolButtons.get(Tool.RECT).doClick());
        bind(canvas, JComponent.WHEN_FOCUSED, "F", () -> toolButtons.get(Tool.FILL).doClick());
        bind(canvas, JComponent.WHEN_FOCUSED, "I", () -> toolButtons.get(Tool.PICK).doClick());
    }

    private static void bind(JComponent c, int when, String key, Runnable r) {
        c.getInputMap(when).put(KeyStroke.getKeyStroke(key), key);
        c.getActionMap().put(key, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                r.run();
            }
        });
    }

    private void load(Path p) {
        try {
            Grid g = Grid.read(p, cellSep, layerSep);
            grid = g;
            file = p;
            layerBox.removeAllItems();
            for (int l = 0; l < g.layers; l++) {
                layerBox.addItem((l + 1) + " " + layerName(l));
            }
            layer = 0;
            canvas.fit();
            title();
            showInList();
            status.setText(p.getFileName() + ": " + g.cols + " x " + g.rows + ", " + g.layers + " layers"
                    + (g.problems.isEmpty() ? "" : ", " + g.problems.size() + " problems: " + g.problems.getFirst()));
        } catch (Exception e) {
            JOptionPane.showMessageDialog(frame, "Cannot read " + p + ": " + e.getMessage(), "Tile map editor", JOptionPane.ERROR_MESSAGE);
        }
    }

    /** The map list shows the open map's name; blank for a map that is not one of the listed ones (opened elsewhere, new). */
    private void showInList() {
        int at = -1;
        for (int i = 0; i < mapBox.getItemCount(); i++) {
            if (samePath(mapPath(mapBox.getItemAt(i)), file)) {
                at = i;
                break;
            }
        }
        if (mapBox.getSelectedIndex() != at) {
            mapBox.setSelectedIndex(at);
        }
    }

    private static boolean samePath(Path a, Path b) {
        return a != null && b != null && a.toAbsolutePath().normalize().equals(b.toAbsolutePath().normalize());
    }

    private void openFile() {
        if (!keepChanges()) {
            return;
        }
        JFileChooser ch = new JFileChooser(config.has("folder") ? config.path("folder").toFile() : config.dir().toFile());
        if (ch.showOpenDialog(frame) == JFileChooser.APPROVE_OPTION) {
            load(ch.getSelectedFile().toPath());
        }
    }

    /** Saves the map in p; false when there is nothing to save or it could not be written. */
    boolean save(Path p) {
        if (grid == null || p == null || p.equals(file) && !OpenFiles.mayWrite(frame, p)) {
            return false;
        }
        try {
            grid.save(p);
            file = p;
            title();
            showInList();
            status.setText("Saved " + p);
            return true;
        } catch (Exception e) {
            JOptionPane.showMessageDialog(frame, "Cannot save: " + e.getMessage(), "Tile map editor", JOptionPane.ERROR_MESSAGE);
            return false;
        }
    }

    /**
     * The Play button: saves the map if it changed, then starts the project's program on it (play.command; {name} is the map's
     * file name). A new map is saved first with Save as.
     */
    private void play() {
        if (grid == null) {
            return;
        }
        if (file == null) {
            status.setText("Play: save the new map first (Save as...)");
            return;
        }
        if (grid.changed() && !save(file)) {
            return;
        }
        Play.start(config, Map.of("file", file.toString(), "name", file.getFileName().toString()), status::setText);
    }

    private void saveAs() {
        JFileChooser ch = new JFileChooser(config.has("folder") ? config.path("folder").toFile() : config.dir().toFile());
        if (ch.showSaveDialog(frame) == JFileChooser.APPROVE_OPTION) {
            Path p = ch.getSelectedFile().toPath();
            if (Files.exists(p) && JOptionPane.showConfirmDialog(frame, p.getFileName() + " exists. Replace it?", "Tile map editor",
                    JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) {
                return;
            }
            save(p);
        }
    }

    private int[] askSize(String title, int cols, int rows, boolean withLayers) {
        JSpinner c = new JSpinner(new SpinnerNumberModel(cols, 1, 1000, 1)), r = new JSpinner(new SpinnerNumberModel(rows, 1, 1000, 1));
        JSpinner l = new JSpinner(new SpinnerNumberModel(grid != null ? grid.layers : Math.max(1, layerNames.size()), 1, 9, 1));
        JPanel p = new JPanel(new GridLayout(0, 2, 6, 6));
        p.add(new JLabel("Columns"));
        p.add(c);
        p.add(new JLabel("Rows"));
        p.add(r);
        if (withLayers) {
            p.add(new JLabel("Layers"));
            p.add(l);
        }
        if (JOptionPane.showConfirmDialog(frame, p, title, JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) {
            return null;
        }
        return new int[]{(int) c.getValue(), (int) r.getValue(), (int) l.getValue()};
    }

    private void newMap() {
        if (!keepChanges()) {
            return;
        }
        int[] s = askSize("New map", 40, 30, true);
        if (s == null) {
            return;
        }
        newMap(s[0], s[1], s[2]);
    }

    void newMap(int cols, int rows, int layers) {
        grid = new Grid(cols, rows, layers, cellSep, layerSep);
        grid.rect(0, 0, 0, cols - 1, rows - 1, config.getInt("new.fill", tiles.isEmpty() ? 0 : tiles.keySet().iterator().next()));
        file = null;
        layerBox.removeAllItems();
        for (int l = 0; l < layers; l++) {
            layerBox.addItem((l + 1) + " " + layerName(l));
        }
        canvas.fit();
        title();
        showInList();
        status.setText("New map " + cols + " x " + rows + ": Save as... to keep it");
    }

    private void resize() {
        if (grid == null) {
            return;
        }
        int[] s = askSize("Resize", grid.cols, grid.rows, false);
        if (s != null) {
            grid.begin();
            grid.resize(s[0], s[1], config.getInt("new.fill", 0));
            canvas.fit();
            title();
        }
    }

    private void undo(boolean back) {
        if (grid != null && grid.undo(back)) {
            canvas.repaint();
            title();
        }
    }

    private void select(int id) {
        tile = id;
        for (int i = 0; i < paletteModel.size(); i++) {
            if (paletteModel.get(i).id == id) {
                palette.setSelectedIndex(i);
                palette.ensureIndexIsVisible(i);
            }
        }
        say();
    }

    private void title() {
        String name = file == null ? "new map" : file.getFileName().toString();
        frame.setTitle((grid != null && grid.changed() || file == null && grid != null ? "* " : "") + name + " - "
                + config.get("title", "Tile map editor"));
    }

    private void say() {
        status.setText("Layer " + layerName(layer) + ", tile " + tile + " " + name(tile));
    }

    private boolean keepChanges() {
        if (grid == null || !grid.changed() && file != null) {
            return true;
        }
        if (Boolean.getBoolean("editors.offscreen")) {
            return true;
        }
        int a = JOptionPane.showConfirmDialog(frame, "Save the changes?", "Tile map editor", JOptionPane.YES_NO_CANCEL_OPTION);
        if (a == JOptionPane.YES_OPTION) {
            if (file == null) {
                saveAs();
            } else {
                save(file);
            }
            return file != null && !grid.changed();
        }
        return a == JOptionPane.NO_OPTION;
    }

    /** The map, zoomed and moved with the mouse; draws with the tool on the chosen layer. */
    @SuppressWarnings("serial")
    private final class Canvas extends JPanel {
        double scale = 24, vx, vy;
        private Point drag, panFrom, rectFrom, hover;

        Canvas() {
            setBackground(new Color(40, 40, 46));
            setFocusable(true);
            MouseAdapter m = new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    requestFocusInWindow();
                    if (grid == null) {
                        return;
                    }
                    if (SwingUtilities.isMiddleMouseButton(e)) {
                        panFrom = e.getPoint();
                        return;
                    }
                    Point cell = cell(e.getPoint());
                    if (SwingUtilities.isRightMouseButton(e) || tool == Tool.PICK) {
                        if (grid.inside(cell.x, cell.y)) {
                            select(grid.get(layer, cell.x, cell.y));
                        }
                        return;
                    }
                    grid.begin();
                    switch (tool) {
                        case PENCIL -> {
                            grid.set(layer, cell.x, cell.y, tile);
                            drag = cell;
                        }
                        case RECT -> rectFrom = cell;
                        case FILL -> {
                            int n = grid.fill(layer, cell.x, cell.y, tile);
                            status.setText("Filled " + n + " cells");
                        }
                        default -> {
                        }
                    }
                    title();
                    repaint();
                }

                @Override
                public void mouseDragged(MouseEvent e) {
                    if (panFrom != null) {
                        vx -= (e.getX() - panFrom.x) / scale;
                        vy -= (e.getY() - panFrom.y) / scale;
                        panFrom = e.getPoint();
                        repaint();
                        return;
                    }
                    Point cell = cell(e.getPoint());
                    hover = cell;
                    if (drag != null) {
                        line(drag, cell);
                        drag = cell;
                        title();
                    }
                    repaint();
                }

                @Override
                public void mouseReleased(MouseEvent e) {
                    if (rectFrom != null) {
                        Point cell = cell(e.getPoint());
                        grid.rect(layer, rectFrom.x, rectFrom.y, cell.x, cell.y, tile);
                        title();
                    }
                    drag = null;
                    panFrom = null;
                    rectFrom = null;
                    repaint();
                }

                @Override
                public void mouseMoved(MouseEvent e) {
                    hover = cell(e.getPoint());
                    if (grid != null && grid.inside(hover.x, hover.y)) {
                        StringBuilder b = new StringBuilder("(" + hover.x + ", " + hover.y + ")");
                        for (int l = 0; l < grid.layers; l++) {
                            int id = grid.get(l, hover.x, hover.y);
                            b.append("   ").append(layerName(l)).append(": ").append(id).append(" ").append(name(id));
                        }
                        status.setText(b.toString());
                    }
                    repaint();
                }

                @Override
                public void mouseWheelMoved(MouseWheelEvent e) {
                    zoomAt(e.getPoint(), e.getWheelRotation() < 0 ? 1.25 : 0.8);
                }
            };
            addMouseListener(m);
            addMouseMotionListener(m);
            addMouseWheelListener(m);
        }

        /** Every cell between a and b gets the tile (a fast stroke leaves no gap). */
        private void line(Point a, Point b) {
            int n = Math.max(Math.abs(b.x - a.x), Math.abs(b.y - a.y));
            for (int i = 0; i <= n; i++) {
                double t = n == 0 ? 0 : (double) i / n;
                grid.set(layer, (int) Math.round(a.x + (b.x - a.x) * t), (int) Math.round(a.y + (b.y - a.y) * t), tile);
            }
        }

        Point cell(Point p) {
            return new Point((int) Math.floor(vx + p.x / scale), (int) Math.floor(vy + p.y / scale));
        }

        void zoomAt(Point p, double f) {
            double wx = vx + p.x / scale, wy = vy + p.y / scale;
            scale = Math.max(2, Math.min(96, scale * f));
            vx = wx - p.x / scale;
            vy = wy - p.y / scale;
            repaint();
        }

        void fit() {
            if (grid == null) {
                return;
            }
            int w = Math.max(200, getWidth() > 0 ? getWidth() : 1000), h = Math.max(200, getHeight() > 0 ? getHeight() : 700);
            scale = Math.max(2, Math.min(64, Math.min((w - 20.0) / grid.cols, (h - 20.0) / grid.rows)));
            vx = -(w / scale - grid.cols) / 2;
            vy = -(h / scale - grid.rows) / 2;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g0) {
            super.paintComponent(g0);
            if (grid == null) {
                return;
            }
            Graphics2D g = (Graphics2D) g0.create();
            int x = (int) Math.round(-vx * scale), y = (int) Math.round(-vy * scale);
            drawMap(g, x, y, scale, grid.cols, grid.rows, solidBox.isSelected(), onlyBox.isSelected() ? layer : -1);
            if (gridBox.isSelected() && scale >= 8) {
                g.setColor(new Color(0, 0, 0, 60));
                for (int c = 0; c <= grid.cols; c++) {
                    int sx = x + (int) Math.floor(c * scale);
                    g.drawLine(sx, y, sx, y + (int) (grid.rows * scale));
                }
                for (int r = 0; r <= grid.rows; r++) {
                    int sy = y + (int) Math.floor(r * scale);
                    g.drawLine(x, sy, x + (int) (grid.cols * scale), sy);
                }
            }
            g.setColor(new Color(255, 210, 80));
            g.drawRect(x - 1, y - 1, (int) (grid.cols * scale) + 1, (int) (grid.rows * scale) + 1);
            if (rectFrom != null && hover != null) {
                int c0 = Math.min(rectFrom.x, hover.x), r0 = Math.min(rectFrom.y, hover.y);
                int c1 = Math.max(rectFrom.x, hover.x), r1 = Math.max(rectFrom.y, hover.y);
                g.setColor(new Color(255, 255, 255, 200));
                g.drawRect(x + (int) (c0 * scale), y + (int) (r0 * scale), (int) ((c1 - c0 + 1) * scale), (int) ((r1 - r0 + 1) * scale));
            } else if (hover != null && grid.inside(hover.x, hover.y)) {
                g.setColor(new Color(255, 255, 255, 160));
                g.drawRect(x + (int) Math.floor(hover.x * scale), y + (int) Math.floor(hover.y * scale), (int) Math.ceil(scale),
                        (int) Math.ceil(scale));
            }
            g.dispose();
        }
    }
}
