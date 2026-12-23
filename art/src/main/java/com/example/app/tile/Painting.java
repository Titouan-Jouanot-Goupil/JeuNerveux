package com.example.app.tile;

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
        BufferedImage out = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                out.setRGB(x, y, dot(image, size, x, y));
            }
        }
        return out;
    }

    /** The mean colour of the squares under a dot; see-through when less than half of it is painted, so edges stay sharp. */
    private static int dot(BufferedImage image, int size, int x, int y) {
        int n = image.getHeight();
        double k = n / (double) size, x0 = x * k, y0 = y * k, all = k * k;
        double[] sum = new double[4];
        double painted = 0;
        for (int sy = (int) y0; sy < Math.min(n, y0 + k); sy++) {
            double tall = Math.min(y0 + k, sy + 1) - Math.max(y0, sy);
            for (int sx = (int) x0; sx < Math.min(n, x0 + k); sx++) {
                int argb = image.getRGB(sx, sy);
                double part = argb >>> 24 == 0 ? 0 : tall * (Math.min(x0 + k, sx + 1) - Math.max(x0, sx));
                painted += part;
                for (int i = 0; i < 4; i++) {
                    sum[i] += part * (argb >>> 8 * i & 255);
                }
            }
        }
        if (painted * 2 < all - 1e-9) {
            return 0;
        }
        int out = 0;
        for (int i = 0; i < 4; i++) {
            out |= (int) Math.round(sum[i] / painted) << 8 * i;
        }
        return out;
    }
}
