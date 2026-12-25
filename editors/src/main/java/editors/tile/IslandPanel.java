package editors.tile;

import editors.common.Fields;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;

import static editors.pixel.Desk.button;

/** Where a tile lies: which grounds it spreads over, and which share of each zone it takes. */
@SuppressWarnings("serial")
final class IslandPanel extends JPanel {

    private final Tiles tiles;
    private final DefaultListModel<Tiles.Tile> order = new DefaultListModel<>();
    private final JList<Tiles.Tile> list = new JList<>(order);
    private final List<JSpinner> shares = new ArrayList<>();
    private final JLabel what = new JLabel();
    private Tiles.Tile open;
    private boolean telling;

    IslandPanel(Tiles tiles, List<String> zones, Runnable changed) {
        super(new BorderLayout(4, 4));
        this.tiles = tiles;
        JPanel heights = new JPanel(new BorderLayout());
        heights.setBorder(BorderFactory.createTitledBorder("Which ground lies over which"));
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 2));
        buttons.add(button("Higher", "The ground open spreads over one more", () -> move(-1, changed)));
        buttons.add(button("Lower", "One more ground spreads over the ground open", () -> move(1, changed)));
        heights.add(new JLabel("The border of a ground shows over all those below it in this list."), BorderLayout.NORTH);
        list.setCellRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> l, Object value, int i, boolean selected, boolean focus) {
                return super.getListCellRendererComponent(l, ((Tiles.Tile) value).title(), i, value.equals(open), false);
            }
        });
        heights.add(new JScrollPane(list), BorderLayout.CENTER);
        heights.add(buttons, BorderLayout.SOUTH);
        add(heights, BorderLayout.CENTER);
        JPanel places = new JPanel(new BorderLayout(4, 4));
        places.setBorder(BorderFactory.createTitledBorder("On the island"));
        places.add(what, BorderLayout.NORTH);
        JPanel rows = new JPanel(new GridLayout(0, 2, 6, 2));
        for (int z = 1; z <= zones.size(); z++) {
            int zone = z;
            JSpinner s = Fields.decimals(new SpinnerNumberModel(0.0, 0, 100, 1));
            s.addChangeListener(e -> {
                if (!telling) {
                    tiles.share(zone, open, ((Number) s.getValue()).doubleValue());
                    changed.run();
                }
            });
            shares.add(s);
            rows.add(new JLabel(zone + ". " + zones.get(z - 1) + ", %"));
            rows.add(s);
        }
        places.add(rows, BorderLayout.CENTER);
        add(places, BorderLayout.SOUTH);
    }

    private void move(int by, Runnable changed) {
        if (tiles.move(open, by)) {
            show(open);
            changed.run();
        }
    }

    void show(Tiles.Tile t) {
        open = t;
        order.clear();
        tiles.order().forEach(order::addElement);
        list.ensureIndexIsVisible(order.indexOf(t));
        what.setText("<html>" + switch (t.kind()) {
            case GROUND -> "The part of the zone's own ground this tile takes, in patches.";
            case DECOR -> "The part of the zone's open ground with this tile on it, scattered.";
            case SOLID -> "The part of the zone's trees and rocks this tile replaces, in patches.";
            case LIQUID -> "The part of the zone's lakes and pools this tile replaces, in patches.";
        } + "<br>One walks where one walked before. The island is made again at the game's next start.</html>");
        telling = true;
        for (int z = 1; z <= shares.size(); z++) {
            shares.get(z - 1).setValue(tiles.share(z, t));
        }
        telling = false;
    }
}
