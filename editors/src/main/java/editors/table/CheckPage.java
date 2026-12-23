package editors.table;

import editors.common.Command;
import editors.common.EditorConfig;

import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingWorker;
import java.awt.BorderLayout;
import java.awt.Font;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * The report of the project's own check ({@code check.command}), run on a table as it is, unsaved changes too: written to a
 * temporary folder under its own file name. Placeholders: {file} (that copy), {tmp} (the folder), {name} (the file name without
 * extension), {settings} (the settings file as it is, if any). Lines with {@code check.warning} (WARNING if not said) are counted.
 */
@SuppressWarnings("serial")
public final class CheckPage extends JPanel {

    private final EditorConfig config;
    private final Consumer<String> status;
    private final JTextArea report = new JTextArea("Check, in the bar above, runs the project's own check on the table as it is and shows its report here.");
    private boolean running;

    public CheckPage(EditorConfig config, Consumer<String> status) {
        super(new BorderLayout());
        this.config = config;
        this.status = status;
        report.setEditable(false);
        report.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        add(new JScrollPane(report), BorderLayout.CENTER);
    }

    public static boolean configured(EditorConfig config) {
        return config.has("check.command");
    }

    /** What a run gave: how the command ended, and its warnings. */
    private record Result(int exit, int warnings) {
    }

    /** Starts the check in the background; one at a time. */
    public void run(Table table, Path settings) {
        if (running) {
            status.accept("The check is still running");
            return;
        }
        running = true;
        report.setText("");
        status.accept("Checking...");
        String content = table.content();
        String name = table.file.getFileName().toString();
        new SwingWorker<Result, String>() {
            @Override
            protected Result doInBackground() throws Exception {
                return check(name, content, settings, this::publish);
            }

            @Override
            protected void process(List<String> lines) {
                lines.forEach(l -> report.append(l + "\n"));
            }

            @Override
            protected void done() {
                running = false;
                try {
                    Result r = get();
                    status.accept("Check: exit " + r.exit + ", " + r.warnings + " warning" + (r.warnings == 1 ? "" : "s"));
                } catch (Exception e) {
                    status.accept("Check failed: " + (e.getCause() != null ? e.getCause().getMessage() : e.getMessage()));
                }
                report.setCaretPosition(0);
            }
        }.execute();
    }

    private Result check(String file, String content, Path settings, Consumer<String> line) throws IOException, InterruptedException {
        Path tmp = Files.createTempDirectory("table-check");
        try {
            Path copy = tmp.resolve(file);
            Files.writeString(copy, content, StandardCharsets.UTF_8);
            Map<String, String> names = new HashMap<>(Map.of("file", copy.toString(), "tmp", tmp.toString(), "name", file.replaceFirst("\\.[^.]+$", "")));
            if (settings != null) {
                names.put("settings", settings.toString());
            }
            String warning = config.get("check.warning", "WARNING");
            int[] warnings = {0};
            int exit = Command.run(Command.split(config.expand(config.require("check.command"), names)), config.dir(), l -> {
                warnings[0] += l.contains(warning) ? 1 : 0;
                line.accept(l);
            });
            return new Result(exit, warnings[0]);
        } finally {
            try (Stream<Path> all = Files.walk(tmp)) {
                all.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
            }
        }
    }

    boolean running() {
        return running;
    }

    String report() {
        return report.getText();
    }
}
