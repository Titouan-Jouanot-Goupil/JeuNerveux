package editors.pixel;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JColorChooser;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;

/**
 * The colour in hand and those to choose from, in rows: its lighter and darker shades, the drawing's own colours, then the
 * project's. A click takes a colour.
 */
@SuppressWarnings("serial")
public final class ColourBox extends JPanel {

    private static final int CELL = 20, COLUMNS = 10;

    private final JButton now = new JButton();
    private final Swatches swatches = new Swatches();
    private final Map<String, List<Integer>> rows = new LinkedHashMap<>();
    /** Colours that mean something to the project, by name (a tile's "own picture"). */
    private final Map<Integer, String> names = new LinkedHashMap<>();
    private final IntConsumer chosen;
    private int argb;

    public ColourBox(IntConsumer chosen) {
        super(new BorderLayout(4, 4));
        this.chosen = chosen;
        setBorder(BorderFactory.createTitledBorder("Colour"));
        now.setToolTipText("The colour in hand; click to choose any colour");
        now.setPreferredSize(new Dimension(80, 32));
        now.setOpaque(true);
        now.setBorderPainted(false);
        now.addActionListener(e -> {
            Color c = JColorChooser.showDialog(this, "Colour", new Color(argb));
            if (c != null) {
                take(c.getRGB());
            }
        });
        add(now, BorderLayout.NORTH);
        add(swatches, BorderLayout.CENTER);
        take(0xFF000000);
    }

    /** Puts a colour in hand. */
    public void take(int c) {
        argb = c;
        now.setBackground(new Color(c));
        now.setForeground(((c >> 16 & 255) * 3 + (c >> 8 & 255) * 6 + (c & 255)) / 10 > 120 ? Color.BLACK : Color.WHITE);
        now.setText(names.getOrDefault(c, String.format("#%06X", c & 0xFFFFFF)));
        List<Integer> shades = new ArrayList<>();
        for (int i = 5; i >= -4; i--) {
            shades.add(Pixels.shaded(c, i * 0.15));
        }
        rows.put("Lighter to darker", shades);
        show(null, null);
        chosen.accept(c);
    }

    /** A colour with a meaning, shown by its name in a row of its own. */
    public void name(int c, String name) {
        names.put(c, name);
        show("Special", new ArrayList<>(names.keySet()));
    }

    /** Shows a row of colours under a title (null: only draws again). */
    public void show(String title, List<Integer> colours) {
        if (title != null) {
            rows.put(title, colours.subList(0, Math.min(colours.size(), 4 * COLUMNS)));
        }
        swatches.revalidate();
        swatches.repaint();
    }

    private final class Swatches extends JComponent {
        private static final int TITLE = 18;

        Swatches() {
            setToolTipText("");
            addMouseListener(new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    Integer c = at(e);
                    if (c != null) {
                        take(c);
                    }
                }
            });
        }

        private static int height(List<Integer> row) {
            return TITLE + (row.size() + COLUMNS - 1) / COLUMNS * CELL + 4;
        }

        private Integer at(MouseEvent e) {
            int y = e.getY();
            for (List<Integer> row : rows.values()) {
                if (y < height(row)) {
                    int i = Math.floorDiv(y - TITLE, CELL) * COLUMNS + e.getX() / CELL;
                    return y >= TITLE && e.getX() < COLUMNS * CELL && i < row.size() ? row.get(i) : null;
                }
                y -= height(row);
            }
            return null;
        }

        @Override
        public String getToolTipText(MouseEvent e) {
            Integer c = at(e);
            return c == null ? null : names.getOrDefault(c, String.format("#%06X", c & 0xFFFFFF));
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(COLUMNS * CELL + 2, rows.values().stream().mapToInt(Swatches::height).sum());
        }

        @Override
        protected void paintComponent(Graphics g) {
            int y = 0;
            for (Map.Entry<String, List<Integer>> row : rows.entrySet()) {
                g.setColor(new JLabel().getForeground());
                g.drawString(row.getKey(), 0, y + 13);
                for (int i = 0; i < row.getValue().size(); i++) {
                    int x = i % COLUMNS * CELL, cy = y + TITLE + i / COLUMNS * CELL, c = row.getValue().get(i);
                    g.setColor(new Color(c));
                    g.fillRect(x, cy, CELL - 2, CELL - 2);
                    g.setColor(c == argb ? Color.RED : Color.GRAY);
                    g.drawRect(x, cy, CELL - 2, CELL - 2);
                }
                y += height(row.getValue());
            }
        }
    }
}
