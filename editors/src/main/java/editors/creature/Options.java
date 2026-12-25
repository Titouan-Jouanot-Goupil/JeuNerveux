package editors.creature;

import editors.common.Fields;

import javax.swing.BorderFactory;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** What the project does with a painting besides showing its frames, saved with it: a tick or a number each. */
final class Options extends JPanel {

    private static final double MOST = 99, STEP = 0.05;
    private static final int DIGITS = 4;

    private record Field(String usual, Supplier<String> read, Consumer<String> show) {
    }

    private final Map<String, Field> fields = new LinkedHashMap<>();
    /** The values the painting has on disk. */
    private Map<String, String> saved = Map.of();
    private final Consumer<String> say;
    private boolean showing;

    /** @param lines "hop true A small hop at each step": a name, its usual value (true, false or a number from 0), its words */
    Options(List<String> lines, Runnable onChange, Consumer<String> say) {
        super(new GridLayout(0, 1));
        this.say = say;
        setBorder(BorderFactory.createTitledBorder("In the game"));
        Runnable touched = () -> {
            if (!showing) {
                onChange.run();
            }
        };
        for (String line : lines) {
            String[] f = line.split("\\s+", 3);
            fields.put(f[0], f[1].equals("true") || f[1].equals("false") ? tick(f[1], f[2], touched) : number(f[1], f[2], touched));
        }
        show(Map.of());
    }

    private Field tick(String usual, String words, Runnable touched) {
        JCheckBox box = new JCheckBox(words);
        box.addActionListener(e -> touched.run());
        add(box);
        return new Field(usual, () -> String.valueOf(box.isSelected()), v -> box.setSelected(Boolean.parseBoolean(v)));
    }

    private Field number(String usual, String words, Runnable touched) {
        JSpinner spinner = Fields.decimals(new SpinnerNumberModel(0.0, 0, MOST, STEP));
        ((JSpinner.DefaultEditor) spinner.getEditor()).getTextField().setColumns(DIGITS);
        spinner.addChangeListener(e -> touched.run());
        JPanel line = new JPanel(new BorderLayout(6, 0));
        line.add(spinner, BorderLayout.WEST);
        line.add(new JLabel(words));
        add(line);
        return new Field(usual, () -> String.valueOf(((Number) spinner.getValue()).doubleValue()), v -> spinner.setValue(Double.parseDouble(v)));
    }

    /** A painting's own values, the usual ones where it has none. */
    void show(Map<String, String> own) {
        take(own);
        saved();
    }

    /** The values of another drawing, taken over: to save when they are not those on disk. A number written wrong is told, and is the usual one. */
    void take(Map<String, String> other) {
        showing = true;
        fields.forEach((name, f) -> {
            String value = other.getOrDefault(name, f.usual);
            try {
                f.show.accept(value);
            } catch (NumberFormatException e) {
                f.show.accept(f.usual);
                say.accept(name + " = " + value + " is not a number: " + f.usual + " instead");
            }
        });
        showing = false;
    }

    boolean has(String name) {
        return fields.containsKey(name);
    }

    double number(String name) {
        return Double.parseDouble(fields.get(name).read.get());
    }

    /** One value set for the user, to save. */
    void put(String name, double value) {
        showing = true;
        fields.get(name).show.accept(String.valueOf(value));
        showing = false;
    }

    Map<String, String> values() {
        Map<String, String> all = new LinkedHashMap<>();
        fields.forEach((name, f) -> all.put(name, f.read.get()));
        return all;
    }

    boolean changed() {
        return !values().equals(saved);
    }

    void saved() {
        saved = values();
    }
}
