package editors.common;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JEditorPane;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.KeyStroke;
import javax.swing.text.html.HTMLEditorKit;
import javax.swing.text.html.StyleSheet;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.event.ActionEvent;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.prefs.Preferences;

/**
 * An editor's help pane (5.4.10, the user: "add explanations on how to use the editors and what is expected ... in the
 * editors ui directly"). Two parts: how to use the editor, its own text shipped with it (the same in every project), then
 * what the project expects of its file, from the config's {@code help} file (relative to the config), plus what the editor
 * adds from the config itself (a table's columns, a tile map's layers).
 * <p>
 * The texts are a small Markdown: {@code #} and {@code ##} headings, {@code - } list items (a line indented under one
 * goes on with it), a blank line between paragraphs, {@code **bold**} and {@code `code`}.
 * <p>
 * F1 or the Help button shows and hides it. It shows the first time an editor opens a config; once closed it stays
 * closed for that config (remembered in the user's preferences), until F1 brings it back.
 */
public final class Help extends JPanel {

    private final String key;
    private final StringBuilder text = new StringBuilder();
    private final JEditorPane page = new JEditorPane();
    private JPanel dock;
    private JComponent main;
    private JSplitPane split;
    private boolean shown;

    /** The help of {@code editor} (palette, settings, table, tilemap) for this config. */
    public static Help of(EditorConfig config, String editor) {
        Help h = new Help(config, editor);
        h.add(builtIn(editor));
        if (config.has("help")) {
            Path p = config.path("help");
            try {
                h.add(Files.readString(p, StandardCharsets.UTF_8));
            } catch (IOException e) {
                h.add("## What this project expects\n\nThe config's help file cannot be read: `" + p + "` (" + e.getMessage() + ").");
            }
        }
        return h;
    }

    private Help(EditorConfig config, String editor) {
        super(new BorderLayout());
        key = editor + "." + Integer.toHexString(config.file().toAbsolutePath().normalize().toString().toLowerCase().hashCode());
        page.setEditable(false);
        page.setContentType("text/html");
        HTMLEditorKit kit = new HTMLEditorKit();
        StyleSheet css = new StyleSheet();
        int size = Math.max(12, new JLabel().getFont().getSize());
        css.addRule("body { font-family: Dialog, sans-serif; font-size: " + size + "pt; margin: 0 10px 10px 8px; }");
        css.addRule("h1 { font-size: " + (size + 5) + "pt; margin: 18px 0 4px 0; }");
        css.addRule("h2 { font-size: " + (size + 2) + "pt; margin: 14px 0 3px 0; color: #2b4f80; }");
        css.addRule("h3 { font-size: " + (size + 1) + "pt; margin: 10px 0 2px 0; }");
        css.addRule("p { margin: 3px 0 5px 0; }");
        css.addRule("ul { margin: 2px 0 6px 16px; }");
        css.addRule("li { margin: 1px 0 2px 0; }");
        css.addRule("code { font-family: Monospaced; font-size: " + size + "pt; color: #6b3200; }");
        kit.setStyleSheet(css);
        page.setEditorKit(kit);
        JLabel title = new JLabel("Help");
        title.setFont(title.getFont().deriveFont(Font.BOLD));
        JButton close = new JButton("Close (F1)");
        close.setToolTipText("Hides the help; F1 or the Help button brings it back");
        close.addActionListener(e -> display(false));
        JPanel top = new JPanel(new BorderLayout());
        top.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 4));
        top.add(title, BorderLayout.WEST);
        top.add(close, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);
        add(new JScrollPane(page), BorderLayout.CENTER);
        setPreferredSize(new Dimension(420, 600));
        setMinimumSize(new Dimension(220, 100));
    }

    /** Adds a part (Markdown) at the end of the help. */
    public Help add(String markdown) {
        if (markdown != null && !markdown.isBlank()) {
            text.append(text.isEmpty() ? "" : "\n\n").append(markdown.strip());
            page.setText(html(text.toString()));
            page.setCaretPosition(0);
        }
        return this;
    }

    /** The help's Markdown, every part (tests). */
    public String text() {
        return text.toString();
    }

    /** The editor's own text: how to use it (shipped with the editor, the same in every project). */
    static String builtIn(String editor) {
        try (InputStream in = Help.class.getResourceAsStream("help/" + editor + ".md")) {
            return in == null ? "" : new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return "";
        }
    }

    /**
     * Puts the help beside the editor's main part, resizable, and returns what the window shows instead of {@code main}.
     * It is shown at once unless it was closed for this config before.
     */
    public JComponent dock(JComponent main) {
        this.main = main;
        dock = new JPanel(new BorderLayout());
        split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT);
        split.setResizeWeight(1);
        split.setContinuousLayout(true);
        shown = !closedBefore();
        place();
        return dock;
    }

    private void place() {
        dock.removeAll();
        if (shown) {
            split.setLeftComponent(main);
            split.setRightComponent(this);
            dock.add(split, BorderLayout.CENTER);
        } else {
            split.removeAll();
            dock.add(main, BorderLayout.CENTER);
        }
        dock.revalidate();
        dock.repaint();
    }

    /** Whether the help is on screen (docked help). */
    public boolean shown() {
        return shown;
    }

    /** Shows or hides the docked help, and remembers it for this config. */
    public void display(boolean on) {
        shown = on;
        remember(!on);
        if (dock != null) {
            place();
        } else if (onShow != null) {
            onShow.accept(on);
        }
    }

    public void toggle() {
        display(!shown);
    }

    private java.util.function.Consumer<Boolean> onShow;

    /**
     * For an editor that shows the help itself (a tab): what to do on show and hide. Returns whether it shows at the start
     * (not closed for this config before).
     */
    public boolean placedBy(java.util.function.Consumer<Boolean> onShow) {
        this.onShow = onShow;
        shown = !closedBefore();
        return shown;
    }

    /** Tells the help it was shown or left in the editor itself (a tab picked by hand): the next start opens the same way. */
    public void seen(boolean on) {
        if (on != shown) {
            shown = on;
            remember(!on);
        }
    }

    /** A Help button for the editor's toolbar (shows or hides the help) and F1 on the whole window. */
    public JButton button(JComponent root) {
        JButton b = new JButton("Help");
        b.setToolTipText("How to use this editor and what the project expects of the file (F1)");
        b.addActionListener(e -> toggle());
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("F1"), "help");
        root.getActionMap().put("help", new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                toggle();
            }
        });
        return b;
    }

    // ------------------------------------------------------------ remembered

    private boolean closedBefore() {
        try {
            return Preferences.userNodeForPackage(Help.class).getBoolean("closed." + key, false);
        } catch (RuntimeException e) {
            return false;
        }
    }

    private void remember(boolean closed) {
        if (Boolean.getBoolean("editors.offscreen")) {
            return;     // tests leave the user's choice alone
        }
        try {
            Preferences.userNodeForPackage(Help.class).putBoolean("closed." + key, closed);
        } catch (RuntimeException e) {
            // no preferences here: the help shows at every start
        }
    }

    // ------------------------------------------------------------ Markdown

    /** The small Markdown of the help texts, as HTML. */
    static String html(String md) {
        StringBuilder out = new StringBuilder("<html><body>");
        StringBuilder para = new StringBuilder();
        boolean list = false, item = false;
        for (String raw : md.replace("\r", "").split("\n", -1)) {
            String line = raw.strip();
            boolean continues = raw.startsWith("  ") && item && !line.isEmpty();
            if (line.isEmpty() || line.startsWith("#") || line.startsWith("- ")) {
                flush(out, para);
            }
            if (continues) {
                out.append(' ').append(inline(line));
                continue;
            }
            if (item && (line.isEmpty() || line.startsWith("#") || line.startsWith("- ") || !raw.startsWith("  "))) {
                out.append("</li>");
                item = false;
            }
            if (list && !line.startsWith("- ")) {
                out.append("</ul>");
                list = false;
            }
            if (line.isEmpty()) {
                continue;
            }
            if (line.startsWith("#")) {
                int level = 0;
                while (level < line.length() && line.charAt(level) == '#') {
                    level++;
                }
                level = Math.min(3, level);
                out.append("<h").append(level).append('>').append(inline(line.substring(line.indexOf(' ') + 1).strip()))
                        .append("</h").append(level).append('>');
            } else if (line.startsWith("- ")) {
                if (!list) {
                    out.append("<ul>");
                    list = true;
                }
                out.append("<li>").append(inline(line.substring(2).strip()));
                item = true;
            } else {
                para.append(para.isEmpty() ? "" : " ").append(inline(line));
            }
        }
        flush(out, para);
        if (item) {
            out.append("</li>");
        }
        if (list) {
            out.append("</ul>");
        }
        return out.append("</body></html>").toString();
    }

    private static void flush(StringBuilder out, StringBuilder para) {
        if (!para.isEmpty()) {
            out.append("<p>").append(para).append("</p>");
            para.setLength(0);
        }
    }

    /** {@code `code`} and {@code **bold**} in one line, the rest escaped. */
    static String inline(String s) {
        StringBuilder b = new StringBuilder();
        boolean bold = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '`') {
                int end = s.indexOf('`', i + 1);
                if (end > i) {
                    b.append("<code>").append(escape(s.substring(i + 1, end))).append("</code>");
                    i = end;
                    continue;
                }
            }
            if (c == '*' && i + 1 < s.length() && s.charAt(i + 1) == '*') {
                b.append(bold ? "</b>" : "<b>");
                bold = !bold;
                i++;
                continue;
            }
            b.append(escape(String.valueOf(c)));
        }
        if (bold) {
            b.append("</b>");
        }
        return b.toString();
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
