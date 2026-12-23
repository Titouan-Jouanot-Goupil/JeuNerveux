package editors.common;

import javax.swing.JOptionPane;
import java.awt.Component;
import java.util.function.ToIntFunction;

/** The questions an editor asks in a window of their own. A test answers them itself, and sees what was asked. */
public final class Ask {

    /** Answers a question with the number of a button (JOptionPane's), in place of the user; null: a window asks. */
    private static ToIntFunction<String> instead;

    private Ask() {
    }

    /** Every question goes to a test from now on (null: to the user again). */
    public static void answeredBy(ToIntFunction<String> test) {
        instead = test;
    }

    /** A question with OK and Cancel. */
    public static boolean sure(Component on, String question, String title) {
        return ask(on, question, title, JOptionPane.OK_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE) == JOptionPane.OK_OPTION;
    }

    /** A question with Yes, No and Cancel: JOptionPane's numbers. */
    public static int choice(Component on, String question, String title) {
        return ask(on, question, title, JOptionPane.YES_NO_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE);
    }

    /** A warning with Yes and No. */
    public static boolean allSame(Component on, String warning, String title) {
        return ask(on, warning, title, JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) == JOptionPane.YES_OPTION;
    }

    /** An editor without a window takes the first button: yes. */
    private static int ask(Component on, String question, String title, int buttons, int kind) {
        return instead != null ? instead.applyAsInt(question) : Boolean.getBoolean("editors.offscreen") ? JOptionPane.YES_OPTION
                : JOptionPane.showConfirmDialog(on, question, title, buttons, kind);
    }
}
