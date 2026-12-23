package editors.settings;

import editors.common.EditorConfig;
import editors.common.Fields;
import editors.common.Help;
import editors.common.OpenFiles;
import editors.common.Play;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JTextField;
import javax.swing.JToolBar;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * Settings editor: a {@code.properties} file whose comment lines describe its settings (see {@link Settings}), shown as a form,
 * a tab per group, with a widget per type ({@link SettingsPanel}).
 * <pre>
 *   java -jar settings-editor.jar &lt;config.properties&gt;                      the editor
 *   java -jar settings-editor.jar &lt;config.properties&gt; --list               every setting: group, key, type, value
 *   java -jar settings-editor.jar &lt;config.properties&gt; --set key=value ...  checks and saves values
 * </pre>
 * Config: {@code title}, {@code file} (the settings file, relative to the config).
 */
public final class SettingsEditor {

    private final EditorConfig config;
    private SettingsPanel panel;
    private final JFrame frame = new JFrame();
    private final JLabel status = new JLabel(" ");
    private final JTextField search = new JTextField(16);

    public static void main(String[] args) throws Exception {
        String cfg = args.length > 0 && !args[0].startsWith("--") ? args[0] : null;
        List<String> rest = cfg == null ? List.of(args) : List.of(args).subList(1, args.length);
        if (cfg == null && !rest.isEmpty()) {
            System.out.println("Usage: settings-editor <config.properties> [--list | --set key=value ...]");
            System.exit(2);
        }
        if (cfg == null) {
            JFileChooser ch = new JFileChooser(new File("."));
            ch.setDialogTitle("Settings editor: choose a config");
            ch.setFileFilter(new FileNameExtensionFilter("Editor config (.properties)", "properties"));
            if (ch.showOpenDialog(null) != JFileChooser.APPROVE_OPTION) {
                return;
            }
            cfg = ch.getSelectedFile().getPath();
        }
        EditorConfig c = EditorConfig.load(Path.of(cfg));
        if (!rest.isEmpty()) {
            System.exit(headless(c.path("file"), rest));
        }
        SwingUtilities.invokeLater(() -> {
            try {
                new SettingsEditor(c).open();
            } catch (Exception e) {
                JOptionPane.showMessageDialog(null, e.getMessage(), "Settings editor", JOptionPane.ERROR_MESSAGE);
                System.exit(1);
            }
        });
    }

    /** --list or --set key=value... on a settings file; the exit code (0 done, 1 a value refused, 2 a wrong option). */
    public static int headless(Path file, List<String> args) throws Exception {
        Settings s = Settings.read(file);
        if (args.getFirst().equals("--list")) {
            for (Settings.Setting x : s.settings) {
                System.out.printf("%-16s %-28s %-24s %s%n", x.group, x.key, x.typeText(), x.value);
            }
            return 0;
        }
        if (!args.getFirst().equals("--set")) {
            System.out.println("Unknown option " + args.getFirst() + " (--list, --set key=value ...)");
            return 2;
        }
        int bad = 0;
        for (String kv : args.subList(1, args.size())) {
            int eq = kv.indexOf('=');
            Settings.Setting x = eq > 0 ? s.get(kv.substring(0, eq).trim()) : null;
            String v = eq > 0 ? kv.substring(eq + 1).trim() : "";
            String why = x == null ? "no such setting" : x.problem(v);
            if (why != null) {
                System.out.println(kv + ": " + why);
                bad++;
            } else {
                x.value = v;
            }
        }
        if (bad > 0) {
            System.out.println("Nothing saved.");
            return 1;
        }
        s.save();
        System.out.println("Saved " + s.file);
        return 0;
    }

    SettingsEditor(EditorConfig c) {
        config = c;
    }

    private void open() throws Exception {
        panel = new SettingsPanel(config.path("file"), status::setText, this::title);
        JToolBar bar = new JToolBar();
        bar.setFloatable(false);
        JButton save = new JButton("Save");
        save.setToolTipText("Writes the values (Ctrl+S); the file's comments and order stay");
        save.addActionListener(e -> save());
        JButton revert = new JButton("Revert");
        revert.setToolTipText("Reads the file again (drops the changes not saved)");
        revert.addActionListener(e -> revert());
        bar.add(save);
        bar.add(revert);
        if (Play.configured(config)) {
            JButton play = new JButton("Play");
            play.setToolTipText("Saves, then starts the game on the saved file (play.command)");
            play.addActionListener(e -> play());
            bar.add(play);
        }
        bar.addSeparator();
        bar.add(new JLabel("Find "));
        search.setMaximumSize(new Dimension(220, 28));
        search.setToolTipText("Shows the settings whose name or description has this text");
        search.getDocument().addDocumentListener(Fields.typed(() -> panel.filter(search.getText())));
        bar.add(search);
        bar.add(Box.createHorizontalGlue());
        bar.add(new JLabel(panel.file().getFileName() + "  "));
        Help help = Help.of(config, "settings");
        bar.add(help.button(frame.getRootPane()));

        status.setBorder(BorderFactory.createEmptyBorder(3, 8, 3, 8));
        frame.getContentPane().add(bar, BorderLayout.NORTH);
        frame.getContentPane().add(help.dock(panel), BorderLayout.CENTER);
        frame.getContentPane().add(status, BorderLayout.SOUTH);
        JComponent root = frame.getRootPane();
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("ctrl S"), "save");
        root.getActionMap().put("save", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                save();
            }
        });
        frame.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                if (keepChanges()) {
                    frame.dispose();
                    System.exit(0);
                }
            }
        });
        // the help beside the form: the window wider by the help's width, so the form keeps its room
        Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
        frame.setSize(Math.min(980 + (help.shown() ? 400 : 0), screen.width - 40), Math.min(780, screen.height - 40));
        frame.setLocationRelativeTo(null);
        title();
        if (!Boolean.getBoolean("editors.offscreen")) {
            frame.setVisible(true);
        }
    }

    private void title() {
        frame.setTitle((panel != null && panel.changed() ? "* " : "") + config.get("title", "Settings editor"));
    }

    /** Saves; false when the file could not be written or a value is wrong (the status line or a message says why). */
    private boolean save() {
        if (panel.changed() && !OpenFiles.mayWrite(frame, panel.file())) {
            return false;
        }
        try {
            if (panel.save()) {
                status.setText("Saved " + panel.file());
                return true;
            }
            return !panel.changed();
        } catch (Exception e) {
            JOptionPane.showMessageDialog(frame, "Cannot save: " + e.getMessage(), "Settings editor", JOptionPane.ERROR_MESSAGE);
            return false;
        }
    }

    /** The Play button: saves, then starts the project's program on the saved file (play.command). */
    private void play() {
        if (save()) {
            Play.start(config, Map.of("file", panel.file().toString(), "name", panel.file().getFileName().toString()),
                    status::setText);
        }
    }

    private void revert() {
        try {
            panel.revert();
            status.setText("Read " + panel.file() + " again");
        } catch (Exception e) {
            JOptionPane.showMessageDialog(frame, e.getMessage(), "Settings editor", JOptionPane.ERROR_MESSAGE);
        }
    }

    private boolean keepChanges() {
        if (!panel.changed()) {
            return true;
        }
        int a = JOptionPane.showConfirmDialog(frame, "Save the changes?", "Settings editor", JOptionPane.YES_NO_CANCEL_OPTION);
        if (a == JOptionPane.YES_OPTION) {
            save();
            return !panel.changed();
        }
        return a == JOptionPane.NO_OPTION;
    }
}
