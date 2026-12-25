package editors.tile;

import editors.common.Ask;
import editors.common.EditorConfig;
import editors.common.Fields;
import editors.common.Help;
import editors.common.Play;
import editors.pixel.Desk;
import editors.pixel.Drawing;
import editors.pixel.Painter;
import editors.pixel.PictureList;
import editors.pixel.Pixels;
import editors.pixel.Sheet;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.ButtonGroup;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.JToolBar;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.io.IOException;
import java.util.EnumMap;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static editors.pixel.Desk.button;

/**
 * Tile painter: the tiles of a project painted square by square, their looks and their movement, and where two grounds meet the
 * border of the higher one and the shore of a liquid, made as waves or painted. The land on the right shows the tile beside
 * others as the project draws it.
 * <p>
 * {@code java -jar tile-editor.jar <config.properties>}, see editors/README.md.
 */
public final class TilePainter {

    private static final String ANY = "any ground";

    private final EditorConfig config;
    private final Tiles tiles;
    private final JFrame frame = new JFrame();
    private final JLabel status = new JLabel(" ");
    private final PictureList list;
    private final Map<Ground.Part, Painter> desks = new EnumMap<>(Ground.Part.class);
    private final Map<Ground.Part, JToggleButton> parts = new EnumMap<>(Ground.Part.class);
    private final CardLayout cards = new CardLayout();
    private final JPanel deck = new JPanel(cards);
    private final JComboBox<String> over = new JComboBox<>();
    private final JSpinner share = new JSpinner(new SpinnerNumberModel(15, 0, 90, 5));
    private final JSpinner waves = new JSpinner(new SpinnerNumberModel(12, 0, 25, 1)), line = new JSpinner(new SpinnerNumberModel(1, 0, 4, 1));
    private final SceneView scene;
    private final IslandPanel island;
    private final Map<String, Ground> grounds = new HashMap<>();
    /** The tiles as they are on disk, read once: the land is drawn again at each stroke. */
    private final Map<String, Ground> disk = new HashMap<>();
    private Ground.Part part = Ground.Part.PICTURE;
    private Tiles.Tile tile;
    /** The ground of the list "Over" whose border is on the desk. */
    private Object overShown;
    private Map<String, Integer> shares = new LinkedHashMap<>();
    private boolean sharesChanged, telling;

    public static void main(String[] args) throws Exception {
        Desk.start(args, "Tile painter", config -> new TilePainter(config).open());
    }

    TilePainter(EditorConfig config) throws IOException {
        this.config = config;
        tiles = new Tiles(config);
        if (tiles.all().isEmpty()) {
            throw new IOException("This config names no tile (tile.1 = grass ground Grass)");
        }
        list = new PictureList("Shows the tiles with this text in their name or kind", this::picture, this::choose);
        for (Ground.Part p : Ground.Part.values()) {
            Painter desk = new Painter(Tiles.looks(), this::changed, status::setText);
            desk.turned = this::title;
            desks.put(p, desk);
            JPanel card = new JPanel(new BorderLayout());
            card.add(p == Ground.Part.PICTURE ? pictureBar() : borderBar(p), BorderLayout.NORTH);
            card.add(desk, BorderLayout.CENTER);
            deck.add(card, p.name());
            if (p != Ground.Part.PICTURE) {
                desk.colours().name(Edge.OWN, "This tile");
                desk.colours().name(Edge.OWN_DARKER, "This tile, darker");
                desk.colours().name(Edge.OWN_LIGHTER, "This tile, lighter");
                desk.canvas().shade = Edge::shade;
                desk.canvas().gridStep = tiles.squares;
                desk.canvas().marks = g -> Edge.outline(g, tiles.squares);
            }
        }
        scene = new SceneView(new SceneView.Model() {
            @Override
            public Ground open() {
                return ground(tile);
            }

            @Override
            public Ground beside(String name) {
                return ground(tiles.of(name));
            }
        }, tiles.dots);
        island = new IslandPanel(tiles, List.of(config.get("zones", "").split("\\s*\\|\\s*")), () -> {
            disk.clear();
            changed();
        });
    }

    // ---------------------------------------------------------------- window

    JFrame frame() {
        return frame;
    }

    void open() {
        JToolBar bar = bar();
        frame.getContentPane().add(bar, BorderLayout.NORTH);
        JPanel middle = new JPanel(new BorderLayout());
        middle.add(partBar(), BorderLayout.NORTH);
        middle.add(deck, BorderLayout.CENTER);
        middle.setMinimumSize(new Dimension(640, 400));
        JTabbedPane tabs = new JTabbedPane();
        tabs.add("Beside other tiles", scene);
        tabs.add("On the island", island);
        tabs.setMinimumSize(new Dimension(400, 200));
        JSplitPane east = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, middle, tabs);
        east.setResizeWeight(0.6);
        JSplitPane all = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, list, east);
        Help help = Help.of(config, "tile");
        bar.add(help.button(frame.getRootPane()));
        frame.getContentPane().add(help.dock(all), BorderLayout.CENTER);
        status.setBorder(BorderFactory.createEmptyBorder(3, 8, 3, 8));
        frame.getContentPane().add(status, BorderLayout.SOUTH);
        desks.values().forEach(d -> d.keys(d));
        Desk.key(frame, "ctrl S", this::save);
        Desk.closes(frame, this::keepChanges);
        frame.setSize(1680, 960);
        frame.setLocationRelativeTo(null);
        items();
        show(tiles.all().getFirst());
        if (!Desk.offscreen()) {
            frame.setVisible(true);
            scene.play(true);
            SwingUtilities.invokeLater(() -> desk().canvas().fit());
        }
    }

    private JToolBar bar() {
        JToolBar bar = new JToolBar();
        bar.setFloatable(false);
        bar.add(button("Save", "Saves the tile, its border, its shore and its places (Ctrl+S)", this::save));
        bar.addSeparator();
        bar.add(button("Undo", "Takes the last change of this painting back (Ctrl+Z)", () -> desk().undo()));
        bar.add(button("Redo", "Does it again (Ctrl+Y)", () -> desk().redo()));
        bar.addSeparator();
        bar.add(button("New tile", "A new tile, with the picture of the one open to start from", this::create));
        bar.add(button("Take the painting away", "What you see painted here is deleted: the game's own picture or a straight line comes back",
                this::unpaint));
        bar.add(button("Delete the tile", "Only for a tile made here", this::delete));
        bar.addSeparator();
        bar.add(button("Make the missing borders", "Waves for every ground that has no border yet, foam for the liquids", this::makeMissing));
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

    private JPanel partBar() {
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        ButtonGroup group = new ButtonGroup();
        Map<Ground.Part, String[]> titles = new LinkedHashMap<>();
        titles.put(Ground.Part.PICTURE, new String[]{"The tile", "The picture of the tile, its looks and its movement"});
        titles.put(Ground.Part.EDGE, new String[]{"Its border", "Where it spreads over a lower ground"});
        titles.put(Ground.Part.SHORE, new String[]{"Its shore", "What it shows along the grounds that cover it: the foam of water"});
        titles.forEach((p, t) -> {
            JToggleButton b = new JToggleButton(t[0], p == part);
            b.setToolTipText(t[1]);
            b.addActionListener(e -> part(p));
            group.add(b);
            parts.put(p, b);
            bar.add(b);
        });
        return bar;
    }

    private JPanel pictureBar() {
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        bar.add(button("Twice the squares", "The same picture with squares half as big, to paint finer", this::finer));
        bar.add(button("Make it flow", "Four frames that sway, made from the first one of this look: for water, lava, a bog", this::flow));
        bar.add(new JLabel("   This look shows in"));
        bar.add(share);
        bar.add(new JLabel("% of the places (the first look takes the rest)"));
        share.addChangeListener(e -> {
            if (!telling) {
                shares.put(desk().strip(), (Integer) share.getValue());
                sharesChanged = true;
                changed();
            }
        });
        return bar;
    }

    private JPanel borderBar(Ground.Part p) {
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        if (p == Ground.Part.EDGE) {
            bar.add(new JLabel("Over"));
            bar.add(over);
            over.addActionListener(e -> {
                if (!telling) {
                    overChosen();
                }
            });
            bar.add(new JLabel("   Waves, %"));
            bar.add(waves);
            bar.add(new JLabel("Line"));
            bar.add(line);
            bar.add(button("Make the border", "Waves as high as you say, with a darker line as wide as you say (Ctrl+Z brings the old one back)",
                    () -> desk().replace(Waves.border(tiles.squares, style()))));
        } else {
            bar.add(button("Make the shore", "Foam of the colour in hand that comes and goes along the same waves", () ->
                    desk().replace(Waves.shore(tiles.squares, style(), foam()))));
            bar.add(new JLabel("Pick the colour of the foam first"));
        }
        return bar;
    }

    private Waves.Style style() {
        return new Waves.Style((Integer) waves.getValue() / 100.0, (Integer) line.getValue());
    }

    /** The colour in hand, or the liquid's own foam when a colour that means "this tile" is in hand. */
    private int foam() {
        int c = desk().canvas().argb;
        return c == Edge.shown(c, 0) && c != 0xFF000000 ? c : tiles.foam(tile, first());
    }

    // ---------------------------------------------------------------- the tile open

    private Painter desk() {
        return desks.get(part);
    }

    private void items() {
        list.show(tiles.all().stream().map(t -> new PictureList.Item(t.name(), t.title() + "  (" + t.kind().name().toLowerCase() + ")",
                tiles.painted(Ground.Part.PICTURE, t.name()))).toList());
    }

    private Pixels picture(String name) {
        try {
            return tiles.picture(tiles.of(name)).frame("look1", 0);
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    private Pixels first() {
        Pixels p = desks.get(Ground.Part.PICTURE).drawing().frame("look1", 0);
        return p == null ? Pixels.empty(tiles.squares, tiles.squares) : p;
    }

    private void choose(String name) {
        if (keepChanges()) {
            show(tiles.of(name) == null ? tiles.all().getFirst() : tiles.of(name));     // a new tile nobody saved is gone
        } else {
            list.select(tile.name());
        }
    }

    void show(Tiles.Tile t) {
        tile = t;
        disk.clear();
        openPicture();
        openShore();
        List<Tiles.Tile> order = tiles.order();
        telling = true;
        over.removeAllItems();
        over.addItem(ANY);
        order.stream().filter(o -> !o.equals(t)).forEach(o -> over.addItem(o.name()));
        telling = false;
        openBorder();
        List<String> others = order.stream().map(Tiles.Tile::name).filter(n -> !n.equals(t.name())).toList();
        List<String> first = Stream.concat(Stream.of(config.get("beside", "").split("\\s+")), others.stream()).filter(others::contains).distinct().toList();
        scene.grounds(others, first.isEmpty() ? null : first.getFirst(), first.size() < 2 ? null : first.get(1));
        parts.get(Ground.Part.EDGE).setEnabled(t.kind().spreads());
        parts.get(Ground.Part.SHORE).setEnabled(t.kind().spreads());
        if (!t.kind().spreads()) {
            part(Ground.Part.PICTURE);
        }
        island.show(t);
        list.select(t.name());
        dress();
        title();
    }

    private Drawing blankBorder() {
        return Tiles.drawing(Edge.SIDE * tiles.squares, 4, List.of());
    }

    /** What a painting's files hold, or what the desk starts from without them. */
    private interface Reading {
        Drawing get() throws IOException;
    }

    /** Opens a painting on its desk. One that cannot be read leaves the desk empty, and a save asks before it replaces it. */
    private void open(Ground.Part p, String name, Drawing empty, Reading what) {
        Drawing d = empty;
        try {
            Sheet.opens(tiles.folder(p), name);
            d = what.get();
        } catch (IOException | RuntimeException e) {
            Sheet.notRead(tiles.folder(p), name);
            status.setText("Cannot read the painting of " + name + ": " + e.getMessage());
        }
        desks.get(p).open(d);
    }

    private void openPicture() {
        shares = new LinkedHashMap<>();
        sharesChanged = false;
        int n = tiles.squares;
        open(Ground.Part.PICTURE, tile.name(), Tiles.drawing(n, 1, List.of(List.of(Pixels.empty(n, n)))), () -> {
            Drawing d = tiles.picture(tile);
            shares = tiles.shares(tile);
            return d;
        });
    }

    private void openShore() {
        open(Ground.Part.SHORE, tile.name(), blankBorder(), () -> {
            Drawing d = tiles.border(Ground.Part.SHORE, tile.name());
            return d == null ? blankBorder() : d;
        });
    }

    /** Another ground in the list "Over": its border opens, unless the one on the desk has changes to keep. */
    private void overChosen() {
        Painter desk = desks.get(Ground.Part.EDGE);
        desk.canvas().drop();
        if (desk.dirty() && !Desk.yes(frame, "Drop the changes of the border over " + overShown + "?")) {
            telling = true;
            over.setSelectedItem(overShown);
            telling = false;
            return;
        }
        openBorder();
    }

    /** The border over the ground chosen: its own, else the one over any ground to start from. */
    private void openBorder() {
        overShown = over.getSelectedItem();
        String pair = pair();
        open(Ground.Part.EDGE, pair == null ? tile.name() : pair, blankBorder(), () -> {
            Drawing d = pair == null ? null : tiles.border(Ground.Part.EDGE, pair);
            d = d == null ? tiles.border(Ground.Part.EDGE, tile.name()) : d;
            return d == null ? blankBorder() : d;
        });
        if (pair != null) {
            scene.beside((String) over.getSelectedItem());
        }
        dress();
        title();
    }

    /** The name of the border over one ground only, null when any ground is chosen. */
    private String pair() {
        Object o = over.getSelectedItem();
        return o == null || o.equals(ANY) ? null : tile.name() + "+" + o;
    }

    void part(Ground.Part p) {
        desk().canvas().drop();
        part = p;
        parts.get(p).setSelected(true);
        cards.show(deck, p.name());
        dress();
        SwingUtilities.invokeLater(() -> desk().canvas().fit());
    }

    /** The borders show the tile's own picture where it goes, and the ground beside behind them. */
    private void dress() {
        int n = tiles.squares;
        Pixels own = first().resized(n, n);
        Pixels beside = scene.beside() == null ? null : picture(scene.beside());
        for (Ground.Part p : List.of(Ground.Part.EDGE, Ground.Part.SHORE)) {
            var canvas = desks.get(p).canvas();
            canvas.dress = image -> {
                for (int i = 0; i < image.getWidth() * image.getHeight(); i++) {
                    int x = i % image.getWidth(), y = i / image.getWidth();
                    image.setRGB(x, y, Edge.shown(image.getRGB(x, y), own.get(x % n, y % n)));
                }
            };
            Pixels behind = p == Ground.Part.SHORE ? own : beside;
            canvas.under = behind == null ? null : Edge.repeated(behind.resized(n, n)).image();
            canvas.refresh();
        }
    }

    /** What the scene draws of a tile: the one open as it is on the desks, the others as they are on disk. */
    private Ground ground(Tiles.Tile t) {
        return t == null ? null : grounds.computeIfAbsent(t.name(), k -> {
            Ground saved = disk.computeIfAbsent(k, n -> onDisk(t));
            return !t.equals(tile) ? saved : saved.with(tiles.height(t), desks.get(Ground.Part.PICTURE).drawing(), shares,
                    desks.get(Ground.Part.EDGE).drawing(), pair() == null ? null : (String) over.getSelectedItem(),
                    desks.get(Ground.Part.SHORE).drawing());
        });
    }

    private Ground onDisk(Tiles.Tile t) {
        try {
            return tiles.ground(t);
        } catch (IOException | RuntimeException e) {
            status.setText("Cannot read " + t.name() + ": " + e.getMessage());
            return new Ground(t.name(), -1, tiles.dots, Tiles.drawing(1, 1, List.of()), Map.of(), null, null, Map.of());
        }
    }

    // ---------------------------------------------------------------- changes

    private void changed() {
        grounds.clear();
        title();
        scene.repaint();
    }

    private boolean dirty() {
        return sharesChanged || tiles.changed() || desks.values().stream().anyMatch(Painter::dirty);
    }

    private void title() {
        grounds.clear();
        String look = desks.get(Ground.Part.PICTURE).strip();
        telling = true;
        share.setEnabled(!look.equals("look1"));
        share.setValue(look.equals("look1") ? 0 : shares.getOrDefault(look, 15));
        telling = false;
        frame.setTitle((dirty() ? "* " : "") + tile.name() + " - " + config.get("title", "Tile painter"));
    }

    void finer() {
        Drawing d = desk().drawing();
        if (d.w() * 2 > tiles.squares) {
            status.setText("It has " + d.w() + " squares a side already, the most a tile takes here");
            return;
        }
        desk().replace(d.resized(d.w() * 2, d.h() * 2));
    }

    void flow() {
        Painter desk = desk();
        Pixels p = desk.drawing().frame(desk.strip(), 0);
        if (p != null) {
            desk.edit(d -> d.filled(desk.strip(), Waves.flow(p)), 0);
        }
    }

    private void create() {
        if (!keepChanges()) {
            return;
        }
        JTextField name = new JTextField();
        JComboBox<String> kind = new JComboBox<>(new String[]{"Ground: one walks on it", "Decor: lies on the ground", "Solid: in the way",
                "Liquid: only flyers cross it"});
        kind.setSelectedIndex(tile.kind().ordinal());
        JPanel form = new JPanel(new GridLayout(0, 1, 2, 2));
        form.add(new JLabel("Its name"));
        form.add(name);
        form.add(new JLabel("What it is"));
        form.add(kind);
        if (JOptionPane.showConfirmDialog(frame, form, "New tile", JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION) {
            create(name.getText().strip(), Tiles.Kind.values()[kind.getSelectedIndex()]);
        }
    }

    /** A new tile with the picture of the one open; a ground comes with waves, a liquid with foam too. */
    void create(String title, Tiles.Kind kind) {
        String name = Tiles.key(title);
        if (name.isEmpty() || tiles.of(name) != null) {
            status.setText(name.isEmpty() ? "A name needs a letter or a figure" : "There is a " + name + " already");
            return;
        }
        Drawing start = desks.get(Ground.Part.PICTURE).drawing();
        Tiles.Tile t = tiles.create(title, kind, first().mean());
        items();
        show(t);
        desks.get(Ground.Part.PICTURE).replace(start);
        if (kind.spreads()) {
            desks.get(Ground.Part.EDGE).replace(Waves.border(tiles.squares, style()));
        }
        if (kind == Tiles.Kind.LIQUID) {
            desks.get(Ground.Part.SHORE).replace(Waves.shore(tiles.squares, style(), tiles.foam(t, first())));
        }
        part(Ground.Part.PICTURE);
        status.setText(t.title() + " is new: paint it, choose its zones on the right, then save");
    }

    private void unpaint() {
        String name = part == Ground.Part.EDGE && pair() != null ? pair() : tile.name();
        if (part == Ground.Part.PICTURE && tile.id() > 0) {
            status.setText("This tile was made here: only Delete the tile takes its picture away");
        } else if (!tiles.painted(part, name)) {
            status.setText("Nothing is painted here");
        } else if (Desk.yes(frame, "Delete this painting of " + name + "? This cannot be undone.")) {
            try {
                Sheet.delete(tiles.folder(part), name);
                disk.clear();
                switch (part) {        // this painting only: the tile's others may have changes to keep
                    case PICTURE -> openPicture();
                    case EDGE -> openBorder();
                    case SHORE -> openShore();
                }
                items();
                list.redraw(tile.name());
                list.select(tile.name());
                dress();
                changed();
                status.setText("The painting of " + name + " is gone");
            } catch (IOException e) {
                status.setText("Not deleted: " + e.getMessage());
            }
        }
    }

    private void delete() {
        if (tile.id() == 0) {
            status.setText("Only a tile made here can be deleted; Take the painting away gives this one its own picture back");
            return;
        }
        List<String> maps;
        try {
            maps = tiles.mapsWith(tile);
        } catch (IOException e) {
            status.setText("Not deleted: the maps cannot be read (" + e.getMessage() + ")");
            return;
        }
        if (!maps.isEmpty()) {
            status.setText("Not deleted: " + tile.title() + " is on the map " + String.join(", ", maps) + "; take it off there first");
        } else if (Desk.yes(frame, "Delete " + tile.title() + " with all its paintings and its places? This cannot be undone.")) {
            if (!tiles.mayWrite(frame)) {
                status.setText("Not deleted");
                return;
            }
            try {
                String gone = tile.title();
                tiles.delete(tile);
                tile = tiles.all().getFirst();
                again();
                status.setText(gone + " is deleted");
            } catch (IOException e) {
                status.setText("Not deleted: " + e.getMessage());
            }
        }
    }

    void makeMissing() {
        if (!keepChanges()) {
            return;
        }
        try {
            int made = tiles.makeMissing(style());
            again();
            status.setText(made == 0 ? "Every ground has its border already" : made + " borders and shores made");
        } catch (IOException e) {
            status.setText("Not made: " + e.getMessage());
        }
    }

    /** Shows everything as it is on disk. */
    private void again() {
        list.redraw(null);
        items();
        show(tiles.of(tile.name()) == null ? tiles.all().getFirst() : tiles.of(tile.name()));
    }

    /** What is typed and what the mouse holds go in their place. */
    private void settle() {
        Fields.commitNumbers(frame);
        desks.values().forEach(d -> d.canvas().drop());
    }

    /** True when nothing would be lost: saved, dropped on purpose, or nothing changed. */
    private boolean keepChanges() {
        settle();
        if (!dirty()) {
            return true;
        }
        int a = Ask.choice(frame, "Save the changes of " + tile.title() + "?", "Tile painter");
        if (a != JOptionPane.NO_OPTION) {
            return a == JOptionPane.YES_OPTION && save();
        }
        try {
            tiles.read();
        } catch (IOException e) {
            status.setText("Cannot read the tiles' file again: " + e.getMessage());
            return false;
        }
        again();
        return true;
    }

    /** The pictures, then the file that names the tiles; false when a problem stopped it (the status line says which). */
    boolean save() {
        settle();
        Painter picture = desks.get(Ground.Part.PICTURE);
        if (picture.drawing().strip("look1").frames().isEmpty()) {
            status.setText("Not saved: the first look has no frame");
            return false;
        }
        try {
            if (tile.id() > 0) {
                tiles.colour(tile.name(), tile.id(), tile.kind(), first().mean());
            }
            if (tiles.changed() && !tiles.mayWrite(frame)) {
                return kept(tiles.file.getFileName());
            }
            if ((picture.dirty() || sharesChanged) && !write(Ground.Part.PICTURE, tile.name(), shares)
                    || !write(Ground.Part.EDGE, pair() == null ? tile.name() : pair(), Map.of()) || !write(Ground.Part.SHORE, tile.name(), Map.of())) {
                return false;
            }
            if (tiles.changed()) {
                tiles.save();
            }
        } catch (IOException e) {
            status.setText("Not saved: " + e.getMessage());
            return false;
        }
        sharesChanged = false;
        disk.clear();
        items();
        list.redraw(tile.name());
        list.select(tile.name());
        title();
        boolean holes = tile.kind().spreads() && !picture.drawing().full();
        status.setText("Saved " + tile.name() + (holes ? ". Some of its squares are see-through: the game shows black there" : ""));
        return true;
    }

    /** The user keeps a file as another program left it. */
    private boolean kept(Path file) {
        status.setText("Not saved: " + file + " stays as it is on disk");
        return false;
    }

    /** Writes one of the paintings if it changed; an emptied one is taken away. False when the user keeps the file as it is. */
    private boolean write(Ground.Part p, String name, Map<String, Integer> looks) throws IOException {
        Painter desk = desks.get(p);
        if (p != Ground.Part.PICTURE && !desk.dirty()) {
            return true;
        }
        if (!Sheet.mayWrite(frame, tiles.folder(p), name)) {
            return kept(tiles.folder(p).getFileName().resolve(name));
        }
        if (desk.drawing().blank()) {
            Sheet.delete(tiles.folder(p), name);
        } else {
            tiles.write(p, name, desk.drawing(), looks);
        }
        desk.saved();
        return true;
    }
}
