package editors.pixel;

import editors.common.OpenFiles;

import javax.imageio.ImageIO;
import java.awt.Component;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;

/**
 * A drawing on disk: {@code <name>.png}, its frames side by side, and {@code <name>.properties}, a line a strip:
 * {@code walk = 2 4 8} says that the walk is 4 frames from frame 2, 8 a second. Other lines are the project's own options.
 */
public final class Sheet {

    private Sheet() {
    }

    /** A drawing read with its options. */
    public record Read(Drawing drawing, Map<String, String> options) {
    }

    public static Path picture(Path folder, String name) {
        return folder.resolve(name + ".png");
    }

    private static Path text(Path folder, String name) {
        return folder.resolve(name + ".properties");
    }

    public static boolean exists(Path folder, String name) {
        return Files.isRegularFile(picture(folder, name)) && Files.isRegularFile(text(folder, name));
    }

    /** A picture of the project: all of it, or its first frame when a text beside it makes it a sheet. */
    public static BufferedImage first(Path png) throws IOException {
        BufferedImage image = OpenFiles.read(png, f -> ImageIO.read(f.toFile()));
        boolean sheet = image != null && exists(png.toAbsolutePath().getParent(), png.getFileName().toString().replaceFirst("\\.[^.]+$", ""));
        return sheet && image.getWidth() > image.getHeight() ? image.getSubimage(0, 0, image.getHeight(), image.getHeight()) : image;
    }

    /** Reads a sheet into the strips the project names; a strip the file lacks is empty, at its usual speed. */
    public static Read read(Path folder, String name, Map<String, Double> strips) throws IOException {
        BufferedImage image = OpenFiles.read(picture(folder, name), f -> ImageIO.read(f.toFile()));
        if (image == null) {
            throw new IOException(name + ".png is not a picture");
        }
        Properties p = new Properties();
        p.load(new StringReader(OpenFiles.read(text(folder, name), Files::readString)));
        int h = image.getHeight(), w = Integer.parseInt(p.getProperty("width", String.valueOf(h)).trim());
        Pixels sheet = Pixels.of(image);
        List<Drawing.Strip> out = new ArrayList<>();
        for (Map.Entry<String, Double> s : strips.entrySet()) {
            String v = p.getProperty(s.getKey());
            List<Pixels> frames = new ArrayList<>();
            double speed = s.getValue();
            if (v != null) {
                String[] n = v.trim().split("\\s+");
                int first = Integer.parseInt(n[0]), count = Integer.parseInt(n[1]);
                speed = Double.parseDouble(n[2]);
                for (int i = 0; i < count; i++) {
                    frames.add(sheet.cut(new Rectangle((first + i) * w, 0, w, h)));
                }
            }
            out.add(new Drawing.Strip(s.getKey(), speed, frames));
        }
        Map<String, String> options = new LinkedHashMap<>();
        p.stringPropertyNames().stream().sorted().filter(k -> !strips.containsKey(k) && !k.equals("width"))
                .forEach(k -> options.put(k, p.getProperty(k).trim()));
        return new Read(new Drawing(w, h, out), options);
    }

    /** True when both files may be written (see OpenFiles.mayWrite). */
    public static boolean mayWrite(Component parent, Path folder, String name) {
        return OpenFiles.mayWrite(parent, picture(folder, name)) && OpenFiles.mayWrite(parent, text(folder, name));
    }

    /** The picture first, then its text: a program that follows the text reads a finished picture. */
    public static void write(Path folder, String name, Drawing d, Map<String, String> options, String comment) throws IOException {
        Files.createDirectories(folder);
        Pixels sheet = Pixels.empty(d.w() * Math.max(1, d.count()), d.h());
        StringBuilder text = new StringBuilder("# " + comment + "\n");
        if (d.w() != d.h()) {
            text.append("width = ").append(d.w()).append('\n');
        }
        int at = 0;
        for (Drawing.Strip s : d.strips()) {
            if (!s.frames().isEmpty()) {
                text.append(String.format(Locale.ROOT, "%s = %d %d %s%n", s.name(), at, s.frames().size(), number(s.speed()))
                        .replace("\r", ""));
            }
            for (Pixels f : s.frames()) {
                sheet = sheet.paste(f, at++ * d.w(), 0);
            }
        }
        options.forEach((k, v) -> text.append(k).append(" = ").append(v).append('\n'));
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(sheet.image(), "png", png);
        OpenFiles.write(picture(folder, name), png.toByteArray());
        OpenFiles.write(text(folder, name), text.toString().getBytes(StandardCharsets.UTF_8));
    }

    /** Sheets under other names, all in one go: two may change names with each other. */
    public static void rename(Path folder, Map<String, String> names) throws IOException {
        Map<Path, byte[]> files = new LinkedHashMap<>();
        for (Map.Entry<String, String> n : names.entrySet()) {
            files.put(picture(folder, n.getValue()), Files.readAllBytes(picture(folder, n.getKey())));
            files.put(text(folder, n.getValue()), Files.readAllBytes(text(folder, n.getKey())));
        }
        for (Map.Entry<Path, byte[]> f : files.entrySet()) {
            OpenFiles.write(f.getKey(), f.getValue());
        }
        for (String old : names.keySet()) {
            if (!names.containsValue(old)) {
                delete(folder, old);
            }
        }
    }

    /** Takes a sheet away (the project draws the thing its own way again). */
    public static void delete(Path folder, String name) throws IOException {
        Files.deleteIfExists(text(folder, name));
        Files.deleteIfExists(picture(folder, name));
    }

    private static String number(double d) {
        return d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(d);
    }
}
