package editors.common;

import javax.swing.SwingUtilities;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The Play button: starts the project's own program on what is being edited, once the editor saved it. The config gives the
 * command ({@code play.command}, with the placeholders of {@link EditorConfig#expand} and the editor's names) and the folder to
 * run it in ({@code play.folder}, relative to the config; its own folder if none). The program keeps running beside the editor;
 * its output goes to a log file in the system's temporary folder. One at a time: while it runs, Play says so (the editor's
 * saves reach it if the program follows its files). A program that needs a JDK (a Gradle script) gets the editor's own Java as
 * {@code JAVA_HOME} when none is set.
 */
public final class Play {

    private static Process running;
    private static Path log;

    private Play() {
    }

    /** Whether the config has a Play command. */
    public static boolean configured(EditorConfig config) {
        return config.has("play.command");
    }

    /**
     * Starts the command; what to show in the status line is given now, and again when the program ends. Call it on the
     * event thread.
     */
    public static void start(EditorConfig config, Map<String, String> names, Consumer<String> status) {
        if (running != null && running.isAlive()) {
            status.accept("Play: the program started before is still running (its console: " + log + ")");
            return;
        }
        try {
            List<String> cmd = Command.split(config.expand(config.require("play.command"), names));
            Path folder = config.has("play.folder") ? config.path("play.folder") : config.dir();
            String stem = config.file().getFileName().toString().replaceFirst("\\.properties$", "");
            log = Path.of(System.getProperty("java.io.tmpdir"), stem + "-play.log");
            ProcessBuilder pb = new ProcessBuilder(cmd).directory(folder.toFile()).redirectErrorStream(true)
                    .redirectOutput(log.toFile());
            if (System.getenv("JAVA_HOME") == null) {
                pb.environment().put("JAVA_HOME", System.getProperty("java.home"));
            }
            Process p = pb.start();
            p.getOutputStream().close();
            running = p;
            status.accept("Play: started " + String.join(" ", cmd.subList(0, Math.min(3, cmd.size()))) + (cmd.size() > 3 ? " ..." : "")
                    + " (its console: " + log + ")");
            Thread watch = new Thread(() -> {
                try {
                    int exit = p.waitFor();
                    SwingUtilities.invokeLater(() -> status.accept("Play: the program ended (exit " + exit + ", its console: "
                            + log + ")"));
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }, "play-watch");
            watch.setDaemon(true);
            watch.start();
        } catch (IOException | RuntimeException e) {
            status.accept("Play: cannot start (" + e.getMessage() + ")");
        }
    }

    /** The log of the last program started, or null. */
    public static Path log() {
        return log;
    }

    /** The program started last, or null (tests). */
    public static Process process() {
        return running;
    }
}
