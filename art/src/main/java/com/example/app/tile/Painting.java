package com.example.app.tile;

import com.example.app.core.Pixels;
import com.example.app.utils.FileUtils;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;

/**
 * Something painted by hand in one of the editors: {@code <name>.png}, its square pictures side by side, and {@code
 * <name>.properties}, which says how they follow each other ({@code <strip> = <first> <count> <a second>}), with other options.
 *
 * @param text the file's lines, sorted
 */
public record Painting(BufferedImage sheet, Map<String, String> text) {

    /** The painting of that name, or null when there is none. */
    public static Painting of(String folder, String name) {
        try (InputStream words = FileUtils.loadFile(folder, name + ".properties"); InputStream image = FileUtils.loadFile(folder, name + ".png")) {
            Properties p = new Properties();
            p.load(words);
            Map<String, String> text = new TreeMap<>();
            p.stringPropertyNames().forEach(k -> text.put(k, p.getProperty(k).trim()));
            return new Painting(ImageIO.read(image), text);
        } catch (FileNotFoundException e) {
            return null;
        } catch (IOException | RuntimeException e) {
            throw new IllegalStateException("the painting " + folder + "/" + name + ": " + e.getMessage(), e);
        }
    }

    /** Fails on a sheet too short for the pictures its text names. */
    public Painting holding(int pictures) {
        if (pictures * sheet.getHeight() > sheet.getWidth()) {
            throw new IllegalStateException(pictures + " pictures in a sheet of " + sheet.getWidth() + " x " + sheet.getHeight());
        }
        return this;
    }

    /** One of its pictures, as painted. */
    public BufferedImage picture(int index) {
        int n = sheet.getHeight();
        return sheet.getSubimage(index * n, 0, n, n);
    }

    /** A square picture brought to size x size, dot by dot. */
    public static BufferedImage sized(BufferedImage image, int size) {
        int n = image.getHeight();
        Pixels p = new Pixels(n, n, image.getRGB(0, 0, n, n, null, 0, n)).sized(size);
        BufferedImage out = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        out.setRGB(0, 0, size, size, p.rgb, 0, size);
        return out;
    }
}
