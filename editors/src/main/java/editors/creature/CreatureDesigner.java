package editors.creature;

import editors.common.Ask;
import editors.common.EditorConfig;
import editors.common.Fields;
import editors.common.Help;
import editors.common.OpenFiles;
import editors.common.Play;
import editors.pixel.Desk;
import editors.pixel.Sheet;
import editors.settings.SettingsPanel;
import editors.table.CheckPage;
import editors.table.Table;
import editors.table.TableCommands;
import editors.table.TablePage;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import javax.swing.JToolBar;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Font;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * Creature designer: the creatures of a project's table, one page each to paint them ({@link PaintingPage}), to compare them all
 * ({@link TablePage}), for the numbers that go with them (a settings file) and for the project's own check. The pages work on the
 * same table and are saved together. A config without {@code painted} opens any table, without the painting page.
 * <pre>
 *   java -jar creature-editor.jar &lt;config.properties&gt; [tab]      the window, on the tab with this title
 *   java -jar creature-editor.jar &lt;config.properties&gt; --check    see {@link TableCommands}
 * </pre>
 * Config: {@code table.config} (another config with the table: file, columns, settings, check; else this one holds them), {@code
 * painted} (the folder of the sheets), {@code squares} (for a creature of size 1, from {@code squares.column}), {@code strip.1 =
 * walk 7 Walk} and so on ({@code once} names those that play one time), {@code option.1 = hop true A small hop while walking},
 * {@code looks.command} (see {@link Looks}), {@code ground.1 = grass.png Grass}, {@code palette} (colours) and {@code palette.columns}.
 */
public final class CreatureDesigner {

    private final EditorConfig config, tableConfig;
    private Table table;
    private final JFrame frame = new JFrame();
    private final JLabel status = new JLabel(" ");
    private final JTabbedPane tabs = new JTabbedPane();
    /** Null when the config has no paintings, no settings, no check. */
    private final PaintingPage painting;
    private final SettingsPanel settings;
    private final CheckPage check;
    private final TablePage all;

    public static void main(String[] args) throws Exception {
        if (args.length > 1 && args[1].startsWith("--")) {
            EditorConfig config = EditorConfig.load(Path.of(args[0]));
            System.exit(TableCommands.run(tableConfig(config), List.of(args).subList(1, args.length),
                    key -> config.has("painted") && Sheet.exists(config.path("painted"), key)));
        }
        Desk.start(args, "Creature designer", config -> new CreatureDesigner(config).open(args.length > 1 ? args[1] : ""));
    }

    private static EditorConfig tableConfig(EditorConfig config) throws IOException {
        return config.has("table.config") ? EditorConfig.load(config.path("table.config")) : config;
    }

    CreatureDesigner(EditorConfig config) throws IOException {
        this.config = config;
        tableConfig = tableConfig(config);
        painting = config.has("painted") ? new PaintingPage(config, new Painted()) : null;
        all = new TablePage(new Rows(), this::say);
        settings = tableConfig.has("settings") ? new SettingsPanel(tableConfig.path("settings"), this::say, this::title) : null;
        check = CheckPage.configured(tableConfig) ? new CheckPage(tableConfig, this::say) : null;
    }

    // ---------------------------------------------------------------- window

    void open(String tab) throws IOException {
        read();
        if (painting != null) {
            tabs.add("Painting", painting);
        }
        tabs.add(tableConfig.get("table.title", table.file.getFileName().toString()), all);
        if (settings != null) {
            tabs.add(tableConfig.get("settings.title", settings.file().getFileName().toString()), found(settings));
        }
        if (check != null) {
            tabs.add("Check", check);
        }
        tabs.setFont(tabs.getFont().deriveFont(Font.BOLD, tabs.getFont().getSize() + 2f));
        tabs.setSelectedIndex(Math.max(0, tabs.indexOfTab(tab)));
        tabs.addChangeListener(e -> turned());
        Help help = (painting == null ? Help.of(config, "table") : Help.of(config, "creature", "table")).add(TablePage.columnsHelp(table));
        frame.getContentPane().add(bar(help), BorderLayout.NORTH);
        frame.getContentPane().add(help.dock(tabs), BorderLayout.CENTER);
        status.setBorder(BorderFactory.createEmptyBorder(3, 8, 3, 8));
        frame.getContentPane().add(status, BorderLayout.SOUTH);
        Desk.key(frame, "ctrl S", this::save);
        Desk.closes(frame, this::mayClose);
        frame.setSize(1560, 960);
        frame.setLocationRelativeTo(null);
        title();
        if (!Desk.offscreen()) {
            frame.setVisible(true);
            if (painting != null) {
                painting.start();
            }
        }
    }

    private JToolBar bar(Help help) {
        JToolBar bar = new JToolBar();
        bar.setFloatable(false);
        bar.add(Desk.button("Save", "Saves everything changed, on every tab (Ctrl+S)", this::save));
        bar.add(Desk.button("Revert", "Reads the files again (drops the changes not saved, on every tab)", this::revert));
        if (check != null) {
            bar.addSeparator();
            bar.add(Desk.button("Check", "Runs the project's check on the table as it is (unsaved changes too)", this::check));
        }
        if (Play.configured(config)) {
            bar.addSeparator();
            bar.add(Desk.button("Play", "Saves, then starts the game on the saved files", this::play));
        }
        bar.add(Box.createHorizontalGlue());
        bar.add(help.button(frame.getRootPane()));
        return bar;
    }

    /** The settings' form under a field that narrows it down. */
    private static JPanel found(SettingsPanel settings) {
        JToolBar bar = new JToolBar();
        bar.setFloatable(false);
        JTextField search = new JTextField(16);
        search.setMaximumSize(search.getPreferredSize());
        search.setToolTipText("Shows the numbers with this text in their name");
        search.getDocument().addDocumentListener(Fields.typed(() -> settings.filter(search.getText())));
        bar.add(new JLabel("Find "));
        bar.add(search);
        JPanel page = new JPanel(new BorderLayout());
        page.add(bar, BorderLayout.NORTH);
        page.add(settings, BorderLayout.CENTER);
        return page;
    }

    private void say(String line) {
        status.setText(line);
    }

    private void title() {
        frame.setTitle((changed() ? "* " : "") + (painting == null ? "" : painting.title() + " - ") + config.get("title", "Creature designer"));
    }

    /** Another tab: it shows what was changed on the others. */
    private void turned() {
        all.stopEditing();
        Component now = tabs.getSelectedComponent();
        say(" ");
        if (now == painting) {
            painting.refresh();
        } else if (now == all) {
            all.refresh(painting == null ? null : painting.row());
        }
    }

    // ---------------------------------------------------------------- files

    private void read() throws IOException {
        table = Table.read(tableConfig);
        if (painting != null) {
            painting.show(table);
        }
        all.show(table);
    }

    private boolean changed() {
        return table.changed() || settings != null && settings.changed() || painting != null && painting.toSave();
    }

    /** What is typed in a cell or a field, and what the mouse holds, go in their place. */
    private void settle() {
        all.stopEditing();
        if (painting != null) {
            painting.putDown();
        }
    }

    /** Saves what changed on every tab; false when a problem stopped it (the status line says which). */
    boolean save() {
        settle();
        List<String> wrong = table.problems();
        String why = !wrong.isEmpty() ? wrong.getFirst() : settings == null ? null : settings.problem();
        why = why == null && painting != null ? painting.problem() : why;
        if (why != null) {
            say("Not saved: " + why);
            return false;
        }
        boolean any;
        try {
            if (!mayWrite()) {
                say("Not saved");
                return false;
            }
            any = changed();
            if (table.changed()) {
                table.save();
            }
            if (settings != null && settings.changed()) {
                settings.save();
            }
            if (painting != null) {
                painting.save();
            }
        } catch (IOException e) {
            say("Not saved: " + e.getMessage());
            return false;
        } finally {
            all.repaint();
            title();
        }
        say(any ? "Saved" : "Nothing to save");
        return true;
    }

    private boolean mayWrite() {
        return (!table.changed() || OpenFiles.mayWrite(frame, table.file))
                && (settings == null || !settings.changed() || OpenFiles.mayWrite(frame, settings.file()))
                && (painting == null || painting.mayWrite());
    }

    void revert() {
        settle();
        if (changed() && !Desk.yes(frame, "Drop everything that is not saved, on every tab?")) {
            return;
        }
        try {
            read();
            if (settings != null) {
                settings.revert();
            }
            title();
            say("Read again");
        } catch (IOException | RuntimeException e) {
            say("Cannot read the files again: " + e.getMessage());
        }
    }

    boolean mayClose() {
        settle();
        if (!changed()) {
            return true;
        }
        int a = Ask.choice(frame, "Save the changes?", "Creature designer");
        return a == JOptionPane.NO_OPTION || a == JOptionPane.YES_OPTION && save();
    }

    private void check() {
        all.stopEditing();
        tabs.setSelectedComponent(check);
        check.run(table, settings == null ? null : settings.file());
    }

    private void play() {
        if (save()) {
            Play.start(config, Map.of("file", table.file.toString(), "name", table.file.getFileName().toString()), this::say);
        }
    }

    /** What the painting page asks of the window. */
    private final class Painted implements PaintingPage.Owner {
        @Override
        public void say(String line) {
            CreatureDesigner.this.say(line);
        }

        @Override
        public void changed() {
            title();
        }

        @Override
        public boolean save() {
            return CreatureDesigner.this.save();
        }
    }

    /** What the table's page asks of the window. */
    private final class Rows implements TablePage.Owner {
        @Override
        public void changed(Table.Row r) {
            if (painting != null) {
                painting.changed(r);
            }
            title();
        }

        @Override
        public boolean opens() {
            return painting != null;
        }

        @Override
        public void open(Table.Row r) {
            tabs.setSelectedComponent(painting);
            painting.choose(r);
        }

        @Override
        public String goesWith(Table.Row r) {
            return painting != null && painting.painted(r) ? "Its painting goes with it at the next save." : "";
        }
    }
}
