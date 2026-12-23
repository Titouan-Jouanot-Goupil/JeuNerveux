package editors.tile;

import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The tile being painted, beside another one, on a small piece of land drawn as the project draws it and moving as it moves. A
 * click lays the tile, the right button the other one.
 */
@SuppressWarnings("serial")
final class SceneView extends JPanel {

    /** What the land is made of; null for a ground the project does not have. */
    interface Model {
        Ground open();

        Ground beside(String name);
    }

    private static final Map<String, String[]> LANDS = new LinkedHashMap<>();

    static {
        LANDS.put("Island", new String[]{"...........", "..###......", ".#####..#..", ".######....", "..#####.##.", "...###..##.", "....#......",
                "..........."});
        LANDS.put("Straight shore", new String[]{"...........", "...........", "...........", "###########", "###########", "###########",
                "###########", "###########"});
        LANDS.put("Slanted shore", new String[]{"..........#", ".........##", "........###", "......#####", ".....######", "....#######",
                "..#########", ".##########"});
        LANDS.put("Road", new String[]{"....###....", "....###....", "....###....", "....#######", "....#######", "....#######", ".......#...",
                ".......#..."});
        LANDS.put("Lake", new String[]{"###########", "###...#####", "##.....####", "##......###", "###....####", "####..#####", "########.##",
                "###########"});
        LANDS.put("Three grounds", new String[]{"+++++......", "++++##.....", "+++####....", "+++#####...", "++#####....", "++####.....", "+####......",
                "+++##......"});
        LANDS.put("Only this tile", new String[]{"###########", "###########", "###########", "###########", "###########", "###########",
                "###########", "###########"});
    }

    private final Model model;
    private final int dots;
    private final char[][] land = new char[8][11];
    private final JComboBox<String> beside = new JComboBox<>(), third = new JComboBox<>(), lands = new JComboBox<>(LANDS.keySet().toArray(String[]::new));
    private final Timer clock = new Timer(80, e -> repaint());
    private final Land view = new Land();

    SceneView(Model model, int dots) {
        super(new BorderLayout());
        this.model = model;
        this.dots = dots;
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 2));
        top.add(new JLabel("Beside"));
        top.add(beside);
        top.add(lands);
        top.add(new JLabel("Third"));
        top.add(third);
        lands.addActionListener(e -> lay());
        beside.addActionListener(e -> view.repaint());
        add(top, BorderLayout.NORTH);
        add(view, BorderLayout.CENTER);
        add(new JLabel(" Click: lay this tile. Right button: lay the one beside. As in the game, at the size of the window."), BorderLayout.SOUTH);
        lay();
    }

    /** The grounds to choose from, the one beside and the third. */
    void grounds(List<String> names, String one, String other) {
        for (JComboBox<String> box : List.of(beside, third)) {
            Object kept = box.getSelectedItem();
            box.removeAllItems();
            names.forEach(box::addItem);
            box.setSelectedItem(names.contains(String.valueOf(kept)) ? kept : box == beside ? one : other);
        }
    }

    void beside(String name) {
        beside.setSelectedItem(name);
    }

    String beside() {
        return (String) beside.getSelectedItem();
    }

    void play(boolean on) {
        if (on) {
            clock.start();
        } else {
            clock.stop();
        }
    }

    private void lay() {
        String[] rows = LANDS.get((String) lands.getSelectedItem());
        for (int r = 0; r < land.length; r++) {
            land[r] = rows[r].toCharArray();
        }
        repaint();
    }

    /** A project with one or two grounds shows them again. */
    private static Ground or(Ground wanted, Ground instead) {
        return wanted == null ? instead : wanted;
    }

    /** The land as the project draws it: the grounds with their borders, then what stands on them. */
    BufferedImage picture(long ms) {
        int cols = land[0].length, rows = land.length;
        BufferedImage out = new BufferedImage(cols * dots, rows * dots, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        Ground open = model.open(), other = or(model.beside(beside()), open), last = or(model.beside((String) third.getSelectedItem()), other);
        Scene.draw(g, (c, r) -> {
            char at = land[Math.clamp(r, 0, rows - 1)][Math.clamp(c, 0, cols - 1)];
            return at == '+' ? last : at == '#' && open.height >= 0 ? open : other;
        }, cols, rows, dots, ms);
        for (int i = 0; open.height < 0 && i < cols * rows; i++) {
            if (land[i / cols][i % cols] == '#') {
                g.drawImage(open.tile(Scene.place(i % cols, i / cols), ms), i % cols * dots, i / cols * dots, null);
            }
        }
        g.dispose();
        return out;
    }

    private final class Land extends JComponent {
        Land() {
            MouseAdapter mouse = new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    int c = (int) (e.getX() / (dots * scale())), r = (int) (e.getY() / (dots * scale()));
                    if (r >= 0 && c >= 0 && r < land.length && c < land[0].length) {
                        land[r][c] = SwingUtilities.isRightMouseButton(e) ? '.' : '#';
                        repaint();
                    }
                }

                @Override
                public void mouseDragged(MouseEvent e) {
                    mousePressed(e);
                }
            };
            addMouseListener(mouse);
            addMouseMotionListener(mouse);
        }

        private double scale() {
            return Math.max(0.1, Math.min(getWidth() / (double) (land[0].length * dots), getHeight() / (double) (land.length * dots)));
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(land[0].length * dots, land.length * dots);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            if (model.open() == null || beside() == null) {
                return;
            }
            Graphics2D g = (Graphics2D) g0;
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            BufferedImage p = picture(System.currentTimeMillis());
            g.drawImage(p, 0, 0, (int) (p.getWidth() * scale()), (int) (p.getHeight() * scale()), null);
        }
    }
}
