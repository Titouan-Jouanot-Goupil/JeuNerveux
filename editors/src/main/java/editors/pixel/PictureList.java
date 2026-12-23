package editors.pixel;

import javax.swing.DefaultListModel;
import javax.swing.ImageIcon;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Image;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import javax.swing.DefaultListCellRenderer;

/** What the project holds (its creatures, its tiles), each with its picture, to choose one; a text narrows them down, and so does "Painted only". */
@SuppressWarnings("serial")
public final class PictureList extends JPanel {

    private static final int ICON = 36;

    /** One of the list: its key, what to write beside its picture, and whether it is painted. */
    public record Item(String key, String text, boolean painted) {
    }

    /** The picture of one, or null. */
    public interface Pictures {
        Pixels of(String key);
    }

    private final DefaultListModel<Item> model = new DefaultListModel<>();
    private final JList<Item> list = new JList<>(model);
    private final JTextField search = new JTextField();
    private final JCheckBox paintedOnly = new JCheckBox("Painted only");
    private final Map<String, ImageIcon> icons = new HashMap<>();
    private final Pictures pictures;
    private List<Item> all = List.of();
    private boolean telling;

    /** @param tip what the text narrows down */
    public PictureList(String tip, Pictures pictures, Consumer<String> chosen) {
        super(new BorderLayout(2, 2));
        this.pictures = pictures;
        JPanel top = new JPanel(new BorderLayout());
        search.setToolTipText(tip);
        search.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                filter();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                filter();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                filter();
            }
        });
        paintedOnly.addActionListener(e -> filter());
        top.add(new JLabel(" Find "), BorderLayout.WEST);
        top.add(search, BorderLayout.CENTER);
        top.add(paintedOnly, BorderLayout.SOUTH);
        add(top, BorderLayout.NORTH);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setCellRenderer(new Cell());
        list.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && !telling && list.getSelectedValue() != null) {
                chosen.accept(list.getSelectedValue().key);
            }
        });
        add(new JScrollPane(list), BorderLayout.CENTER);
        setPreferredSize(new Dimension(230, 600));
    }

    public void show(List<Item> items) {
        all = items;
        filter();
    }

    private void filter() {
        String f = search.getText().trim().toLowerCase();
        Item now = list.getSelectedValue();
        telling = true;
        model.clear();
        all.stream().filter(i -> (i.text + " " + i.key).toLowerCase().contains(f) && (i.painted || !paintedOnly.isSelected()))
                .forEach(model::addElement);
        telling = false;
        if (now != null) {
            select(now.key);
        }
    }

    /** Marks one as open, without opening it. */
    public void select(String key) {
        telling = true;
        for (int i = 0; i < model.size(); i++) {
            if (model.get(i).key.equals(key)) {
                list.setSelectedIndex(i);
                list.ensureIndexIsVisible(i);
            }
        }
        telling = false;
    }

    /** One looks different now (null: all of them). */
    public void redraw(String key) {
        if (key == null) {
            icons.clear();
        } else {
            icons.remove(key);
        }
        list.repaint();
    }

    private ImageIcon icon(String key) {
        return icons.computeIfAbsent(key, k -> {
            Pixels p = pictures.of(k);
            if (p == null) {
                return null;
            }
            double s = ICON / (double) Math.max(p.w, p.h);
            return new ImageIcon(p.image().getScaledInstance(Math.max(1, (int) (p.w * s)), Math.max(1, (int) (p.h * s)),
                    s < 1 ? Image.SCALE_AREA_AVERAGING : Image.SCALE_REPLICATE));
        });
    }

    private final class Cell extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(JList<?> l, Object value, int i, boolean selected, boolean focus) {
            super.getListCellRendererComponent(l, value, i, selected, focus);
            Item item = (Item) value;
            setText((item.painted ? "\u270e " : "") + item.text);
            setIcon(icon(item.key));
            setPreferredSize(new Dimension(200, ICON + 4));
            return this;
        }
    }
}
