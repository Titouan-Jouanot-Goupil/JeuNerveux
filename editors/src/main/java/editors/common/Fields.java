package editors.common;

import javax.swing.JFormattedTextField;
import javax.swing.JSpinner;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.Component;
import java.awt.Container;
import java.text.ParseException;

/** What is typed in the editors' fields. */
public final class Fields {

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
