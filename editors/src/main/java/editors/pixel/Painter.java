package editors.pixel;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.JToggleButton;
import javax.swing.KeyStroke;
import javax.swing.SpinnerNumberModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;

/**
 * The painting desk both painters share: the canvas, its tools, the colours and the frames, over a drawing with its undo. The
 * editor around it opens a drawing, hears of each change and saves it.
 */
@SuppressWarnings("serial")
public final class Painter extends JPanel implements Timeline.Owner {

    private final PixelCanvas canvas;
    private final ColourBox colours = new ColourBox(this::take);
    private final Timeline timeline;
    private final Map<PixelCanvas.Tool, JToggleButton> tools = new EnumMap<>(PixelCanvas.Tool.class);
    private final ButtonGroup group = new ButtonGroup();
    private final JCheckBox ghost = new JCheckBox("Ghost", true), everywhere = new JCheckBox("All frames");
    private final Runnable changed;
    private final String first;
    private History history = new History(new Drawing(16, 16, List.of()));
    private String strip;
    private int frame;
    private Pixels clipboard;
    /** Told when another animation or frame shows. */
    public Runnable turned = () -> {
    };

    /** @param strips the strips' names on screen, by strip; the first one opens first */
    public Painter(Map<String, String> strips, Runnable changed, Consumer<String> status) {
        super(new BorderLayout());
        this.changed = changed;
        first = strips.keySet().iterator().next();
        strip = first;
        canvas = new PixelCanvas(this::painted, colours::take, status);
        timeline = new Timeline(this, strips);
        history = new History(blank(16, 16, strips));
        JPanel west = new JPanel(new BorderLayout());
        JPanel stack = new JPanel(new BorderLayout());
        stack.add(toolBox(), BorderLayout.NORTH);
        stack.add(actions(), BorderLayout.CENTER);
        west.add(stack, BorderLayout.NORTH);
        west.add(colours, BorderLayout.CENTER);
        add(west, BorderLayout.WEST);
        add(canvas, BorderLayout.CENTER);
        add(timeline, BorderLayout.SOUTH);
    }

    private static Drawing blank(int w, int h, Map<String, String> strips) {
        return new Drawing(w, h, strips.keySet().stream().map(s -> new Drawing.Strip(s, 8, List.of())).toList());
    }

    // ---------------------------------------------------------------- the drawing

    /** Opens a drawing: its undo starts here. */
    public void open(Drawing d) {
        history = new History(d);
        strip = first;
        frame = 0;
        showFrame();
        canvas.fit();
    }

    /** Another drawing in place of this one, maybe of another size, as a step that undo takes back. */
    public void replace(Drawing d) {
        edit(old -> d, 0);
        canvas.fit();
    }

    @Override
    public Drawing drawing() {
        return history.now();
    }

    @Override
    public String strip() {
        return strip;
    }

    @Override
    public int frame() {
        return frame;
    }

    public PixelCanvas canvas() {
        return canvas;
    }

    public ColourBox colours() {
        return colours;
    }

    public boolean dirty() {
        return history.changed();
    }

    /** The drawing as it is on screen is the one on disk; a part being moved is put down first. */
    public void saved() {
        history.saved();
    }

    @Override
    public void open(String strip, int frame) {
        canvas.drop();
        this.strip = strip;
        this.frame = frame;
        showFrame();
        turned.run();
    }

    @Override
    public void edit(UnaryOperator<Drawing> change, int frame) {
        canvas.drop();
        history.set(change.apply(history.now()));
        this.frame = frame;
        showFrame();
        changed.run();
    }

    public void undo() {
        canvas.drop();
        if (history.undo()) {
            showFrame();
            changed.run();
        }
    }

    public void redo() {
        if (history.redo()) {
            showFrame();
            changed.run();
        }
    }

    private void showFrame() {
        Drawing d = history.now();
        frame = Math.max(0, Math.min(frame, d.strip(strip).frames().size() - 1));
        Pixels p = d.frame(strip, frame);
        canvas.ghost = ghost.isSelected() ? ghostFrame(d) : null;
        canvas.show(p == null ? Pixels.empty(d.w(), d.h()) : p);
        colours.show("This drawing", d.colours());
        timeline.refresh();
    }

    /** The frame before in the strip; for its first frame the last one, since most animations go round. */
    private Pixels ghostFrame(Drawing d) {
        int n = d.strip(strip).frames().size();
        return n < 2 ? null : d.frame(strip, (frame + n - 1) % n);
    }

    /** The canvas finished a stroke: the frame changes, or an empty strip gets its first one. */
    private void painted(Pixels p) {
        Drawing d = history.now();
        history.set(d.frame(strip, frame) == null ? d.inserted(strip, 0, p) : d.painted(strip, frame, p));
        colours.show("This drawing", history.now().colours());
        timeline.refresh();
        changed.run();
    }

    // ---------------------------------------------------------------- tools and actions

    private void take(int argb) {
        if (canvas != null) {
            canvas.argb = argb;
        }
    }

    private void use(PixelCanvas.Tool t) {
        tools.get(t).setSelected(true);
        canvas.use(t);
    }

    /** The clicks on the canvas go there until a tool is taken again (null: now). */
    public void place(PixelCanvas.Placing what) {
        if (what == null) {
            use(canvas.tool);
        } else {
            group.clearSelection();
            canvas.place(what);
        }
    }

    private JComponent toolBox() {
        JPanel box = new JPanel(new GridLayout(0, 3, 2, 2));
        box.setBorder(BorderFactory.createTitledBorder("Tools"));
        for (PixelCanvas.Tool t : PixelCanvas.Tool.values()) {
            JToggleButton b = new JToggleButton(t.title, t == PixelCanvas.Tool.PENCIL);
            b.setToolTipText(t.tip + " (" + t.key + ")");
            b.setMargin(new Insets(2, 2, 2, 2));
            b.addActionListener(e -> use(t));
            tools.put(t, b);
            group.add(b);
            box.add(b);
        }
        return box;
    }

    private JComponent actions() {
        JPanel box = new JPanel(new BorderLayout());
        JPanel options = new JPanel(new GridLayout(0, 2, 2, 0));
        JSpinner size = new JSpinner(new SpinnerNumberModel(1, 1, 16, 1));
        size.addChangeListener(e -> canvas.size = (Integer) size.getValue());
        JPanel sizeRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        sizeRow.add(new JLabel("Tip"));
        sizeRow.add(size);
        options.add(sizeRow);
        options.add(option("Full shapes", "Rectangles and ovals are filled, else only their border", true, on -> canvas.full = on));
        options.add(option("Mirror left-right", "Everything painted on one side is painted on the other", false, on -> canvas.mirrorX = on));
        options.add(option("Mirror top-bottom", "Everything painted above is painted below", false, on -> canvas.mirrorY = on));
        options.add(option("Grid", "Lines between the squares", true, on -> canvas.showGrid = on));
        ghost.setToolTipText("Shows the frame before through this one");
        ghost.addActionListener(e -> showFrame());
        options.add(ghost);
        box.add(options, BorderLayout.NORTH);
        box.add(changes(), BorderLayout.CENTER);
        box.setBorder(BorderFactory.createTitledBorder("On the part selected, else the whole frame"));
        return box;
    }

    private JCheckBox option(String text, String tip, boolean on, Consumer<Boolean> set) {
        JCheckBox b = new JCheckBox(text, on);
        b.setToolTipText(tip);
        b.addActionListener(e -> {
            set.accept(b.isSelected());
            canvas.repaint();
        });
        return b;
    }

    private JComponent changes() {
        JPanel box = new JPanel(new GridLayout(0, 3, 2, 2));
        add(box, "Flip left-right", "Mirrors it left to right (H)", (p, r) -> p.flipX(r));
        add(box, "Flip top-bottom", "Mirrors it top to bottom (V)", (p, r) -> p.flipY(r));
        add(box, "Turn", "A quarter turn clockwise (T)", (p, r) -> p.turn(r));
        add(box, "Move left", "One square left; what leaves comes back on the other side", (p, r) -> p.shift(-1, 0, true, r));
        add(box, "Move right", "One square right; what leaves comes back on the other side", (p, r) -> p.shift(1, 0, true, r));
        add(box, "Outline", "A line of the colour in hand around the drawing", (p, r) -> p.outline(canvas.argb, r));
        add(box, "Move up", "One square up; what leaves comes back on the other side", (p, r) -> p.shift(0, -1, true, r));
        add(box, "Move down", "One square down; what leaves comes back on the other side", (p, r) -> p.shift(0, 1, true, r));
        add(box, "Clear", "Empties it (Delete)", (p, r) -> p.clear(r));
        box.add(small("Copy", "Copies it (Ctrl+C)", this::copy));
        box.add(small("Paste", "Lays the copy on this frame, to drag it into place (Ctrl+V)", this::paste));
        everywhere.setToolTipText("Flip, turn, move, outline and clear every frame of this animation at once");
        box.add(everywhere);
        return box;
    }

    /** A change of a picture or of a part of it. */
    private interface Change {
        Pixels of(Pixels p, Rectangle part);
    }

    private void add(JPanel box, String text, String tip, Change c) {
        box.add(small(text, tip, () -> apply(c)));
    }

    private static JButton small(String text, String tip, Runnable r) {
        JButton b = new JButton(text);
        b.setToolTipText(tip);
        b.setMargin(new Insets(2, 2, 2, 2));
        b.addActionListener(e -> r.run());
        return b;
    }

    private void apply(Change c) {
        canvas.drop();
        Rectangle part = canvas.selection();
        if (everywhere.isSelected()) {
            edit(d -> d.filled(strip, d.strip(strip).frames().stream().map(p -> c.of(p, part)).toList()), frame);
        } else {
            canvas.finish(c.of(canvas.picture(), part));
        }
    }

    private void copy() {
        canvas.drop();
        clipboard = canvas.picture().cut(canvas.selection());
    }

    private void paste() {
        if (clipboard != null) {
            canvas.lay(clipboard);
            use(PixelCanvas.Tool.SELECT);
        }
    }

    /** The keys: a letter a tool, and the usual ones; typed in a text field they stay text. */
    public void keys(JComponent root) {
        for (PixelCanvas.Tool t : PixelCanvas.Tool.values()) {
            key(canvas, String.valueOf(t.key), () -> use(t));
        }
        key(canvas, "H", () -> apply((p, r) -> p.flipX(r)));
        key(canvas, "V", () -> apply((p, r) -> p.flipY(r)));
        key(canvas, "T", () -> apply((p, r) -> p.turn(r)));
        key(canvas, "D", timeline::copy);
        key(canvas, "DELETE", () -> apply((p, r) -> p.clear(r)));
        key(canvas, "ctrl C", this::copy);
        key(canvas, "ctrl V", this::paste);
        key(canvas, "ESCAPE", () -> canvas.select(null));
        key(canvas, "COMMA", () -> open(strip, frame - 1));
        key(canvas, "PERIOD", () -> open(strip, frame + 1));
        key(root, "ctrl Z", this::undo);
        key(root, "ctrl Y", this::redo);
    }

    private static void key(JComponent on, String stroke, Runnable r) {
        int when = on instanceof PixelCanvas ? JComponent.WHEN_FOCUSED : JComponent.WHEN_IN_FOCUSED_WINDOW;
        on.getInputMap(when).put(KeyStroke.getKeyStroke(stroke), stroke);
        on.getActionMap().put(stroke, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                r.run();
            }
        });
    }
}
