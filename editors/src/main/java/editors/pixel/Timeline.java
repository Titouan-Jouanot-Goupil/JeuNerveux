package editors.pixel;

import editors.common.Fields;

import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JToggleButton;
import javax.swing.SpinnerNumberModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.UnaryOperator;

/** The strips of a drawing, the frames of the one open, and the buttons that add, copy, order and time them. */
@SuppressWarnings("serial")
public final class Timeline extends JPanel {

    private static final int THUMB = 64;

    /** What the timeline works on: the drawing and the frame open belong to the painter. */
    public interface Owner {
        Drawing drawing();

        String strip();

        int frame();

        void open(String strip, int frame);

        /** A new step, then the frame to open. */
        void edit(UnaryOperator<Drawing> change, int frame);
    }

    private final Owner owner;
    private final Map<String, JToggleButton> strips = new LinkedHashMap<>();
    private final Map<String, String> titles;
    private final JSpinner speed = Fields.decimals(new SpinnerNumberModel(8.0, 0.5, 30, 0.5));
    private final Frames frames = new Frames();
    private boolean telling;

    /** @param titles the strips' names on screen, by strip */
    public Timeline(Owner owner, Map<String, String> titles) {
        super(new BorderLayout());
        this.owner = owner;
        this.titles = titles;
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 2));
        ButtonGroup group = new ButtonGroup();
        titles.forEach((name, title) -> {
            JToggleButton b = new JToggleButton(title);
            b.addActionListener(e -> owner.open(name, 0));
            strips.put(name, b);
            group.add(b);
            top.add(b);
        });
        top.add(new JLabel("   Frames a second"));
        top.add(speed);
        speed.addChangeListener(e -> {
            if (!telling) {
                owner.edit(d -> d.speed(owner.strip(), ((Number) speed.getValue()).doubleValue()), owner.frame());
            }
        });
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 2));
        buttons.add(button("New frame", "An empty frame after this one", this::blank));
        buttons.add(button("Copy frame", "This frame again, after it: change what moves (D)", this::copy));
        buttons.add(button("Delete frame", "Takes this frame out", this::delete));
        buttons.add(button("Earlier", "Moves this frame one place earlier", () -> move(-1)));
        buttons.add(button("Later", "Moves this frame one place later", () -> move(1)));
        JPanel head = new JPanel(new BorderLayout());
        head.add(top, BorderLayout.NORTH);
        head.add(buttons, BorderLayout.SOUTH);
        add(head, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(frames, JScrollPane.VERTICAL_SCROLLBAR_NEVER, JScrollPane.HORIZONTAL_SCROLLBAR_ALWAYS);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setPreferredSize(new Dimension(400, THUMB + 42));
        add(scroll, BorderLayout.CENTER);
    }

    private static JButton button(String text, String tip, Runnable r) {
        JButton b = new JButton(text);
        b.setToolTipText(tip);
        b.addActionListener(e -> r.run());
        return b;
    }

    private void blank() {
        insert(d -> null);
    }

    /** The frame open once more, after it; the first frame of an empty strip is empty. */
    public void copy() {
        insert(d -> d.frame(owner.strip(), owner.frame()));
    }

    /** A frame after the one open, taken from the drawing once the part being moved is put down; an empty one for none. */
    private void insert(Function<Drawing, Pixels> frame) {
        int next = owner.frame() + 1;
        owner.edit(d -> {
            Pixels p = frame.apply(d);
            return d.inserted(owner.strip(), Math.min(next, d.strip(owner.strip()).frames().size()), p == null ? Pixels.empty(d.w(), d.h()) : p);
        }, next);
    }

    private void delete() {
        if (owner.drawing().frame(owner.strip(), owner.frame()) != null) {
            owner.edit(d -> d.removed(owner.strip(), owner.frame()), Math.max(0, owner.frame() - 1));
        }
    }

    private void move(int by) {
        int to = owner.frame() + by;
        if (owner.drawing().frame(owner.strip(), to) != null && owner.drawing().frame(owner.strip(), owner.frame()) != null) {
            owner.edit(d -> d.swapped(owner.strip(), owner.frame(), to), to);
        }
    }

    /** Shows the drawing as it is now. */
    public void refresh() {
        telling = true;
        strips.forEach((name, b) -> {
            int n = owner.drawing().strip(name).frames().size();
            b.setText(titles.get(name) + (n == 0 ? "" : " (" + n + ")"));
            b.setSelected(name.equals(owner.strip()));
        });
        speed.setValue(owner.drawing().strip(owner.strip()).speed());
        telling = false;
        frames.revalidate();
        frames.repaint();
    }

    private final class Frames extends JComponent {
        Frames() {
            addMouseListener(new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    int i = e.getX() / (THUMB + 10);
                    if (i < pictures().size()) {
                        owner.open(owner.strip(), i);
                    }
                }
            });
        }

        private List<Pixels> pictures() {
            return owner.drawing().strip(owner.strip()).frames();
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(Math.max(1, pictures().size()) * (THUMB + 10) + 10, THUMB + 22);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0;
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            List<Pixels> list = pictures();
            if (list.isEmpty()) {
                g.setColor(Color.GRAY);
                g.drawString("No frame yet: paint, or press New frame", 10, 30);
            }
            for (int i = 0; i < list.size(); i++) {
                int x = 5 + i * (THUMB + 10);
                Pixels p = list.get(i);
                double k = Math.min(THUMB / (double) p.w, THUMB / (double) p.h);
                g.setColor(new Color(86, 88, 96));
                g.fillRect(x, 4, THUMB, THUMB);
                g.drawImage(p.image(), x, 4, (int) (p.w * k), (int) (p.h * k), null);
                g.setColor(i == owner.frame() ? new Color(255, 180, 40) : Color.GRAY);
                g.drawRect(x - 1, 3, THUMB + 1, THUMB + 1);
                g.drawRect(x - 2, 2, THUMB + 3, THUMB + 3);
                g.drawString(String.valueOf(i + 1), x + 2, THUMB + 18);
            }
        }
    }
}
