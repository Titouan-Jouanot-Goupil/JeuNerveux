package editors.pixel;

import editors.common.EditorConfig;

import javax.swing.AbstractAction;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.Component;
import java.awt.event.ActionEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.nio.file.Path;
import java.util.function.BooleanSupplier;

/** What the windows of the painters and the table share: how they start, close, ask, and their buttons and keys. */
public final class Desk {

    private Desk() {
    }

    /** Opens an editor's window. */
    public interface Opener {
        void open(EditorConfig config) throws Exception;
    }

    /** Starts an editor on the config named, else on one chosen in a window. */
    public static void start(String[] args, String title, Opener editor) throws Exception {
        String file = args.length > 0 ? args[0] : choose(title);
        if (file == null) {
            return;
        }
        EditorConfig config = EditorConfig.load(Path.of(file));
        SwingUtilities.invokeLater(() -> {
            try {
                editor.open(config);
            } catch (Exception e) {
                JOptionPane.showMessageDialog(null, e.getMessage(), title, JOptionPane.ERROR_MESSAGE);
                System.exit(1);
            }
        });
    }

    private static String choose(String title) {
        JFileChooser ch = new JFileChooser(new File("."));
        ch.setDialogTitle(title + ": choose a config");
        ch.setFileFilter(new FileNameExtensionFilter("Editor config (.properties)", "properties"));
        return ch.showOpenDialog(null) == JFileChooser.APPROVE_OPTION ? ch.getSelectedFile().getPath() : null;
    }

    /** The window closes, and the program with it, when nothing would be lost. */
    public static void closes(JFrame frame, BooleanSupplier mayClose) {
        frame.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                if (mayClose.getAsBoolean()) {
                    frame.dispose();
                    System.exit(0);
                }
            }
        });
    }

    /** True for an editor driven by a test, without a window: it asks nothing. */
    public static boolean offscreen() {
        return Boolean.getBoolean("editors.offscreen");
    }

    public static boolean yes(Component on, String question) {
        return offscreen() || JOptionPane.showConfirmDialog(on, question, title(on), JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION;
    }

    private static String title(Component on) {
        return (on instanceof JFrame f ? f : SwingUtilities.getWindowAncestor(on)) instanceof JFrame f ? f.getTitle() : "";
    }

    public static JButton button(String text, String tip, Runnable r) {
        JButton b = new JButton(text);
        b.setToolTipText(tip);
        b.addActionListener(e -> r.run());
        return b;
    }

    /** A key of the whole window. */
    public static void key(JFrame frame, String stroke, Runnable r) {
        JComponent root = frame.getRootPane();
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(stroke), stroke);
        root.getActionMap().put(stroke, new AbstractAction() {
            private static final long serialVersionUID = 1;

            @Override
            public void actionPerformed(ActionEvent e) {
                r.run();
            }
        });
    }
}
