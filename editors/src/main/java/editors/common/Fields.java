package editors.common;

import javax.swing.JFormattedTextField;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.DefaultFormatterFactory;
import javax.swing.text.NumberFormatter;
import java.awt.Component;
import java.awt.Container;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.ParseException;
import java.util.Locale;

/** What is typed in the editors' fields. */
public final class Fields {

    private static final String DECIMALS = "0.###";

    private Fields() {
    }

    /** Does something at each change of a field's text. */
    public static DocumentListener typed(Runnable r) {
        return new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                r.run();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                r.run();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                r.run();
            }
        };
    }

    /** A number with its part after the point, shown and read alike in every language: a comma typed is a point. */
    public static JSpinner decimals(SpinnerNumberModel model) {
        JSpinner spinner = new JSpinner(model);
        JSpinner.NumberEditor editor = new JSpinner.NumberEditor(spinner, DECIMALS);
        NumberFormatter pointed = new NumberFormatter(new DecimalFormat(DECIMALS, DecimalFormatSymbols.getInstance(Locale.ROOT))) {
            @Override
            public Object stringToValue(String text) throws ParseException {
                return super.stringToValue(text == null ? null : text.replace(',', '.'));
            }
        };
        pointed.setValueClass(Double.class);
        pointed.setMinimum(((Number) model.getMinimum()).doubleValue());
        pointed.setMaximum(((Number) model.getMaximum()).doubleValue());
        editor.getTextField().setFormatterFactory(new DefaultFormatterFactory(pointed));
        spinner.setEditor(editor);
        return spinner;
    }

    /** Takes the numbers typed under this component and not confirmed yet: a key or the window's cross leaves them in their field. */
    public static void commitNumbers(Container under) {
        for (Component c : under.getComponents()) {
            if (c instanceof JSpinner s && s.isEnabled()) {
                commit(s);
            } else if (c instanceof Container inside) {
                commitNumbers(inside);
            }
        }
    }

    private static void commit(JSpinner s) {
        JFormattedTextField field = s.getEditor() instanceof JSpinner.DefaultEditor e ? e.getTextField() : null;
        try {
            // A number shown shorter than it is must not be cut to what is shown
            if (field != null && !field.getFormatter().valueToString(s.getValue()).equals(field.getText())) {
                s.commitEdit();
            }
        } catch (ParseException notANumber) {
            field.setValue(s.getValue());       // the last right one stays, and shows
        }
    }
}
