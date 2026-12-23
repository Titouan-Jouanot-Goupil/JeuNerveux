package editors.creature;

import editors.common.EditorConfig;
import editors.pixel.Drawing;
import editors.pixel.Pixels;

import javax.imageio.ImageIO;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The creature moving as the project shows it: on a ground, between two others, then at each size it is used at. The dots are the
 * project's own (each picture is brought to its size on screen first, then only enlarged).
 */
@SuppressWarnings("serial")
final class Preview extends JPanel {

    /** What there is to see: the drawing, the strip open, the sizes on screen by name (the first one is the usual size). */
    interface Model {
        Drawing drawing();

        String strip();

        Map<String, Integer> views();

        /** The creatures beside it: their pictures and sizes, the one before then the one after. */
        List<Neighbour> neighbours();
    }

    record Neighbour(String name, Pixels picture, int size) {
    }

    private static final double PAUSE = 0.6;

    private final Model model;
    private final Set<String> once;
    private final String rest;
    private final double feet;
    private final int tile;
    private final Map<String, Pixels> grounds = new LinkedHashMap<>();
    private final JComboBox<String> ground = new JComboBox<>();
    private final JCheckBox left = new JCheckBox("Facing left");
    private final JLabel note = new JLabel(" ");
    private final Map<Pixels, Map<Integer, BufferedImage>> cache = new HashMap<>();
    private final long start = System.nanoTime();

    /** @param once the strips that play one time (an attack), not round and round; @param rest the strip shown when another is empty */
    Preview(EditorConfig config, Model model, Set<String> once, String rest) {
        super(new BorderLayout());
        this.model = model;
        this.once = once;
        this.rest = rest;
        feet = Double.parseDouble(config.get("feet", "1"));
        tile = config.getInt("tile", 48);
        for (String g : config.list("ground")) {
            String[] f = g.split("\\s+", 2);
            try {
                grounds.put(f[1], Pixels.of(ImageIO.read(config.resolve(f[0]).toFile())));
                ground.addItem(f[1]);
            } catch (IOException e) {
                note.setText("No picture " + f[0]);
            }
        }
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        top.add(new JLabel("On"));
        top.add(ground);
        top.add(left);
        add(top, BorderLayout.NORTH);
        add(new Scene(), BorderLayout.CENTER);
        add(note, BorderLayout.SOUTH);
        Timer t = new Timer(33, e -> repaint());
        t.start();
    }

    /** The frame of the strip open at this moment, or the rest's first one when it is empty (as the project does). */
    static Pixels frameAt(Drawing d, String strip, String rest, boolean once, double seconds) {
        Drawing.Strip s = d.strip(strip);
        int n = s.frames().size();
        if (n == 0) {
            return d.frame(rest, 0);
        }
        int i = (int) (once ? Math.min(n - 1, seconds % (n / s.speed() + PAUSE) * s.speed()) : seconds * s.speed() % n);
        return s.frames().get(i);
    }

    /** A picture at its size on screen, kept while it is in use. */
    private BufferedImage dots(Pixels p, int size) {
        if (cache.size() > 400) {
            cache.clear();
        }
        return cache.computeIfAbsent(p, k -> new HashMap<>()).computeIfAbsent(size, s -> p.smooth(s, s).image());
    }

    private final class Scene extends JComponent {

        Scene() {
            setPreferredSize(new Dimension(380, 560));
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0;
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            Drawing d = model.drawing();
            Map<String, Integer> views = model.views();
            if (d == null || views.isEmpty()) {
                return;
            }
            boolean one = once.contains(model.strip());
            Pixels p = frameAt(d, model.strip(), rest, one, (System.nanoTime() - start) / 1e9);
            boolean empty = d.strip(model.strip()).frames().isEmpty();
            note.setText(empty ? " This animation has no frame: the game shows \"" + rest + "\" instead" : " ");
            int half = getHeight() * 11 / 20;
            among(g, p, views.values().iterator().next(), half);
            sizes(g.create(0, half, getWidth(), getHeight() - half), p, views);
        }

        /** The creature between its neighbours, on the ground. */
        private void among(Graphics2D g, Pixels p, int size, int h) {
            List<Neighbour> all = new ArrayList<>(model.neighbours());
            int at = Math.min(1, all.size());
            all.add(at, new Neighbour("", p, size));
            int wide = all.stream().mapToInt(Neighbour::size).sum() + 16 * (all.size() + 1);
            int tall = all.stream().mapToInt(Neighbour::size).max().orElse(1) + 40;
            double k = zoom(Math.min(getWidth() / (double) wide, h / (double) tall));
            floor(g, h, k);
            double x = (getWidth() - wide * k) / 2 + 16 * k;
            for (Neighbour n : all) {
                if (n.picture != null) {
                    draw(g, n.picture, n.size, x, h - 24 * k - n.size * k * feet, k, n.picture == p && left.isSelected());
                    g.setColor(Color.WHITE);
                    g.drawString(n.name, (int) x, h - 6);
                }
                x += (n.size + 16) * k;
            }
        }

        private void floor(Graphics2D g, int h, double k) {
            Pixels f = grounds.get((String) ground.getSelectedItem());
            if (f == null) {
                g.setColor(new Color(60, 110, 60));
                g.fillRect(0, 0, getWidth(), h);
                return;
            }
            Graphics2D c = (Graphics2D) g.create(0, 0, getWidth(), h);
            c.setRenderingHints(g.getRenderingHints());
            int s = (int) Math.round(tile * k);
            BufferedImage image = f.image();
            for (int y = 0; y < h; y += s) {
                for (int x = 0; x < getWidth(); x += s) {
                    c.drawImage(image, x, y, s, s, null);
                }
            }
            c.dispose();
        }

        /** The creature at each size the project uses, all enlarged as much. */
        private void sizes(Graphics g0, Pixels p, Map<String, Integer> views) {
            Graphics2D g = (Graphics2D) g0;
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            int h = g.getClipBounds() == null ? getHeight() / 2 : getHeight() - getHeight() * 11 / 20;
            int wide = views.values().stream().mapToInt(i -> i + 14).sum(), tall = views.values().stream().mapToInt(i -> i).max().orElse(1);
            double k = zoom(Math.min(getWidth() / (double) wide, (h - 30) / (double) tall));
            double x = 8;
            for (Map.Entry<String, Integer> v : views.entrySet()) {
                draw(g, p, v.getValue(), x, h - 24 - v.getValue() * k, k, left.isSelected());
                g.setColor(getForeground());
                g.drawString(v.getKey(), (int) x, h - 6);
                x += (v.getValue() + 14) * k;
            }
            g.dispose();
        }

        /** Whole enlargements when there is room: every dot as wide as the others. */
        private double zoom(double most) {
            return most >= 1 ? Math.min(3, Math.floor(most)) : most;
        }

        private void draw(Graphics2D g, Pixels p, int size, double x, double y, double k, boolean flip) {
            if (p == null) {
                return;
            }
            int s = (int) Math.round(size * k), x0 = (int) x, y0 = (int) y;
            g.drawImage(dots(p, size), flip ? x0 + s : x0, y0, flip ? -s : s, s, null);
        }
    }
}
