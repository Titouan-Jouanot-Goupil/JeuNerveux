package editors.creature;

import editors.pixel.Desk;
import editors.pixel.Drawing;
import editors.pixel.Drawing.Spot;
import editors.pixel.Painter;
import editors.pixel.PixelCanvas;

import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JToggleButton;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Point;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Marks on the feet, so that they do not slide: on each frame of an animation of steps, where each foot on the ground is. The way
 * a round of the steps covers follows from them, and a ring shows where each foot should be on the next frame.
 */
@SuppressWarnings("serial")
final class FeetPage extends JPanel implements PixelCanvas.Placing {

    private static final Color[] COLOURS = {new Color(0xFF5050), new Color(0x40D8FF), new Color(0xFFE040), new Color(0xFF70FF),
            new Color(0x70FF70), new Color(0xFFA040), Color.WHITE, new Color(0x9090FF)};
    private static final String HOW = """
            Take a foot, then click where it touches the ground, on each frame where it is down. The creature faces right: a foot \
            on the ground goes back, to the left, from one frame to the next.

            A ring shows where a foot that was down on the frame before should be if it is still down: bring the foot there, or \
            its mark if the mark is not on it. The right button takes a mark away; any tool lets go of the foot.

            The way a round of steps covers is set from the marks, at once. The Preview shows the ground go by.
            """;

    /** A way of a round set by the marks, with the one the user had chosen and the marks there were then: undone, they give it back. */
    private record Way(double set, double chosen, List<Map<Integer, Spot>> then) {
    }

    private final Painter painter;
    /** The animations of steps, each with the option that holds the way of a round. */
    private final Map<String, String> steps;
    private final Map<String, String> titles;
    private final Options options;
    private final Map<String, Way> ways = new HashMap<>();
    private final Consumer<String> say;
    private final ButtonGroup group = new ButtonGroup();
    private final JCheckBox next = new JCheckBox("Then the next frame", true), show = new JCheckBox("Show the marks", true);
    private final JTextArea found = text();
    private int foot;

    /**
     * @param steps  the animations of steps, each with the name of the option for the way of a round
     * @param titles the animations' names on screen
     */
    FeetPage(Painter painter, Map<String, String> steps, Map<String, String> titles, Options options, Consumer<String> say) {
        super(new BorderLayout(0, 8));
        this.painter = painter;
        this.steps = steps;
        this.titles = titles;
        this.options = options;
        this.say = say;
        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        JPanel feet = new JPanel(new GridLayout(0, 4, 2, 2));
        for (int i = 1; i <= COLOURS.length; i++) {
            feet.add(button(i));
        }
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        next.setToolTipText("After a click the canvas goes on to the next frame, for the same foot");
        show.addActionListener(e -> painter.canvas().repaint());
        row.add(next);
        row.add(show);
        row.add(Desk.button("No marks", "Takes every mark of the animation open away (Ctrl+Z brings them back)", this::clear));
        JPanel top = new JPanel(new BorderLayout(0, 6));
        top.add(feet, BorderLayout.NORTH);
        top.add(row, BorderLayout.CENTER);
        found.setFont(found.getFont().deriveFont(Font.BOLD));
        found.setRows(2 * steps.size());        // room for a line that wraps
        top.add(found, BorderLayout.SOUTH);
        JTextArea how = text();
        how.setFont(how.getFont().deriveFont(Font.PLAIN));
        how.setText(HOW);
        add(top, BorderLayout.NORTH);
        add(how, BorderLayout.CENTER);
        painter.canvas().marks = this::paint;
    }

    private static JTextArea text() {
        JTextArea t = new JTextArea();
        t.setLineWrap(true);
        t.setWrapStyleWord(true);
        t.setEditable(false);
        t.setOpaque(false);
        t.setFont(new JLabel().getFont());
        return t;
    }

    private JToggleButton button(int number) {
        JToggleButton b = new JToggleButton("Foot " + number);
        b.setMargin(new Insets(2, 2, 2, 2));
        b.setBorder(BorderFactory.createMatteBorder(1, 1, 4, 1, COLOURS[number - 1]));
        b.setToolTipText("Then click where this foot touches the ground");
        b.addActionListener(e -> take(number));
        group.add(b);
        return b;
    }

    /** The clicks on the canvas mark this foot from now on. */
    void take(int number) {
        foot = number;
        painter.place(this);
        say.accept("Click where foot " + number + " touches the ground");
    }

    // ---------------------------------------------------------------- marks

    @Override
    public void put(Point p) {
        Drawing d = painter.drawing();
        String strip = painter.strip();
        int frame = painter.frame(), n = d.strip(strip).frames().size();
        if (!steps.containsKey(strip)) {
            say.accept("Marks go on " + String.join(" and ", steps.keySet().stream().map(titles::get).toList()) + ": open one below the canvas");
        } else if (n == 0) {
            say.accept("This animation has no frame yet");
        } else if (p.x >= 0 && p.y >= 0 && p.x < d.w() && p.y < d.h()) {
            Spot at = new Spot((p.x + 0.5) / d.w(), (p.y + 0.5) / d.h());
            painter.edit(old -> old.marked(strip, frame, foot, at), next.isSelected() ? (frame + 1) % n : frame);
        }
    }

    @Override
    public void take(Point p) {
        String strip = painter.strip();
        int frame = painter.frame();
        if (frame < painter.drawing().strip(strip).frames().size() && painter.drawing().strip(strip).marks().get(frame).containsKey(foot)) {
            painter.edit(old -> old.marked(strip, frame, foot, null), frame);
        }
    }

    @Override
    public void over() {
        group.clearSelection();
    }

    private void clear() {
        String strip = painter.strip();
        if (painter.drawing().strip(strip).marks().stream().anyMatch(m -> !m.isEmpty())) {
            painter.edit(old -> old.unmarked(strip), painter.frame());
        }
    }

    /** The drawing went from one to another: where the marks moved, the way of a round is set again from them. */
    void drawn(Drawing before, Drawing now) {
        steps.forEach((strip, option) -> {
            if (!now.strip(strip).marks().equals(before.strip(strip).marks())) {
                marked(option, before.strip(strip), now.strip(strip));
            }
        });
    }

    private void marked(String option, Drawing.Strip before, Drawing.Strip now) {
        double shown = options.number(option);
        Way last = ways.get(option);
        Way first = last != null && last.set == shown ? last : new Way(shown, shown, before.marks());
        Strides found = Strides.of(now);
        boolean told = found != null && found.way() > 0 && !now.marks().equals(first.then);
        double set = told ? Math.round(found.way() * 1000) / 1000.0 : first.chosen;
        ways.put(option, new Way(set, first.chosen, first.then));
        options.put(option, set);
    }

    /** Another creature is open. */
    void opened() {
        ways.clear();
        tell();
    }

    /** Says what the marks of the drawing open tell. */
    void tell() {
        Map<String, String> lines = new LinkedHashMap<>();
        steps.keySet().forEach(s -> lines.put(s, titles.get(s) + ": " + said(painter.drawing().strip(s), painter.drawing().w())));
        found.setText(String.join("\n", lines.values()));
    }

    private static String said(Drawing.Strip strip, int squares) {
        Strides s = Strides.of(strip);
        if (s == null) {
            return strip.frames().isEmpty() ? "no frame" : "mark a foot on two frames that follow each other";
        }
        if (s.way() <= 0) {
            return "the feet on the ground go forward: they must go back, to the left";
        }
        // Half a square is as near as a painting can be
        return String.format(Locale.ROOT, "a round covers %.2f of its size; ", s.way()) + (s.stray() * squares <= 0.5 ? "every foot stays on its spot"
                : String.format(Locale.ROOT, "foot %d slides most, by %.1f squares on frame %d", s.foot(), s.stray() * squares, s.frame() + 1));
    }

    // ---------------------------------------------------------------- on the canvas

    /** A cross and its number on each foot marked, a ring where a foot of the frame before should be now. */
    private void paint(Graphics2D g) {
        Drawing d = painter.drawing();
        Drawing.Strip strip = d.strip(painter.strip());
        int frame = painter.frame();
        if (!show.isSelected() || !steps.containsKey(strip.name()) || frame >= strip.frames().size()) {
            return;
        }
        float line = d.w() / 200f, arm = d.w() / 24f;
        g.setStroke(new BasicStroke(line));
        g.setFont(g.getFont().deriveFont(Font.BOLD, arm * 1.6f));
        Strides strides = Strides.of(strip);
        if (strides != null) {
            strides.due(strip, frame).forEach((number, at) -> {
                g.setColor(COLOURS[(number - 1) % COLOURS.length]);
                g.draw(new Ellipse2D.Double(at.x() * d.w() - arm, at.y() * d.h() - arm, 2 * arm, 2 * arm));
            });
        }
        strip.marks().get(frame).forEach((number, at) -> {
            double x = at.x() * d.w(), y = at.y() * d.h();
            g.setColor(COLOURS[(number - 1) % COLOURS.length]);
            g.draw(new Line2D.Double(x - arm, y, x + arm, y));
            g.draw(new Line2D.Double(x, y - arm, x, y + arm));
            g.drawString(String.valueOf(number), (float) x + arm / 2, (float) y - arm / 2);
        });
    }
}
