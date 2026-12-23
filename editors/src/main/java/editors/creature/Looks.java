package editors.creature;

import editors.common.Command;
import editors.common.EditorConfig;
import editors.pixel.Drawing;
import editors.pixel.Sheet;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The creatures as the project draws them when nobody painted them, made by the project's own command ({@code looks.command}): it
 * gets the table as it is in the editor ({@code {table}}), a folder to fill ({@code {out}}) and the creatures wanted ({@code
 * {keys}}, all of them when empty). It writes a {@link Sheet} for each one in {@code exact} (the very squares the project shows)
 * and in {@code fine} (drawn again with more squares).
 */
final class Looks {

    /** What a sheet says besides its frames: {@code view.<name>}, the size on screen of each use, and {@code info}, a line to show. */
    static final String VIEW = "view.", INFO = "info";

    private final EditorConfig config;
    private final Map<String, Double> strips;
    private final Path folder;
    private final Map<String, Sheet.Read> read = new ConcurrentHashMap<>();

    Looks(EditorConfig config, Map<String, Double> strips) throws IOException {
        this.config = config;
        this.strips = strips;
        folder = Files.createTempDirectory("creature-looks");
        Runtime.getRuntime().addShutdownHook(new Thread(this::clean));
    }

    boolean configured() {
        return config.has("looks.command");
    }

    /** Draws the creatures again from a table (not on the event thread); null, or why it could not. */
    synchronized String make(String table, List<String> keys) {
        List<String> said = new ArrayList<>();
        try {
            Path csv = folder.resolve("table.csv");
            Files.writeString(csv, table, StandardCharsets.UTF_8);
            List<String> cmd = new ArrayList<>(Command.split(config.expand(config.require("looks.command"),
                    Map.of("table", csv.toString(), "out", folder.toString()))));
            cmd.addAll(keys);
            int exit = Command.run(cmd, config.dir(), said::add);
            if (exit != 0) {
                return said.isEmpty() ? "exit " + exit : said.getLast();
            }
        } catch (IOException e) {
            return e.getMessage();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return "stopped";
        }
        if (keys.isEmpty()) {
            read.clear();
        }
        keys.forEach(k -> {
            read.remove("exact/" + k);
            read.remove("fine/" + k);
        });
        return null;
    }

    /** The project's drawing of a creature, or null when it has none (yet). */
    Sheet.Read of(String key, boolean fine) {
        String at = (fine ? "fine/" : "exact/") + key;
        return read.computeIfAbsent(at, k -> {
            Path dir = folder.resolve(fine ? "fine" : "exact");
            if (!Sheet.exists(dir, key)) {
                return null;
            }
            try {
                return Sheet.read(dir, key, strips);
            } catch (IOException | RuntimeException e) {
                return null;
            }
        });
    }

    Drawing drawing(String key) {
        Sheet.Read r = of(key, false);
        return r == null ? null : r.drawing();
    }

    private void clean() {
        try (var files = Files.walk(folder)) {
            files.sorted((a, b) -> b.getNameCount() - a.getNameCount()).forEach(p -> p.toFile().delete());
        } catch (IOException e) {
            // left in the system's temporary folder
        }
    }
}
