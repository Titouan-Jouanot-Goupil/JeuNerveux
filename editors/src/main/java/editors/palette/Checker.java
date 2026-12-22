package editors.palette;

import editors.common.Command;
import editors.common.EditorConfig;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * Runs the project's check on the picture as it is in the editor (unsaved changes included): the picture is written to a
 * temporary folder under its own file name, then {@code check.command} runs with these placeholders:
 * {@code {picture}} (that copy), {@code {tmp}} (the folder), {@code {out}} (an empty folder inside it), {@code {name}}
 * (the file name without its extension). {@code check.preview}, with the same placeholders, names a picture the check
 * makes, shown next to its report. The temporary folder is removed afterwards.
 */
final class Checker {

    record Result(int exit, int warnings, BufferedImage preview) {
    }

    private Checker() {
    }

    static boolean configured(EditorConfig c) {
        return c.has("check.command");
    }

    static Result run(EditorConfig c, BufferedImage picture, String fileName, Consumer<String> out) throws IOException,
            InterruptedException {
        Path tmp = Files.createTempDirectory("palette-check");
        try {
            Path pic = tmp.resolve(fileName);
            ImageIO.write(picture, "png", pic.toFile());
            Path outDir = Files.createDirectories(tmp.resolve("out"));
            Map<String, String> names = new HashMap<>();
            names.put("picture", pic.toString());
            names.put("tmp", tmp.toString());
            names.put("out", outDir.toString());
            names.put("name", fileName.replaceFirst("\\.[^.]+$", ""));
            List<String> command = Command.split(c.expand(c.require("check.command"), names));
            int[] warnings = {0};
            String warn = c.get("check.warning", "WARNING");
            int exit = Command.run(command, c.dir(), line -> {
                if (line.contains(warn)) {
                    warnings[0]++;
                }
                out.accept(line);
            });
            BufferedImage preview = null;
            if (c.has("check.preview")) {
                Path p = Path.of(c.expand(c.require("check.preview"), names));
                if (Files.isRegularFile(p)) {
                    preview = ImageIO.read(p.toFile());
                } else {
                    out.accept("(no preview: " + p.getFileName() + " was not made)");
                }
            }
            return new Result(exit, warnings[0], preview);
        } finally {
            try (Stream<Path> all = Files.walk(tmp)) {
                all.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
            }
        }
    }
}
