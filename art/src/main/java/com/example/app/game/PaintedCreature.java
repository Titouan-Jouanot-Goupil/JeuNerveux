package com.example.app.game;

import com.example.app.core.Motion;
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
 * A creature painted by hand: {@code entities/painted/<id>.png}, its square pictures side by side, and {@code <id>.properties},
 * which says how they follow each other ({@link Motion}). Its squares are finer than the makers', so each picture is brought to
 * the creature's size on screen dot by dot, not in blocks of three.
 */
public final class PaintedCreature {

    private static final String FOLDER = "entities/painted";

    private final BufferedImage sheet;
    /** The file's lines, sorted, as the atlas carries them to the game. */
    public final Map<String, String> text;
    public final int pictures;

    private PaintedCreature(BufferedImage sheet, Map<String, String> text) {
        this.sheet = sheet;
        this.text = text;
        pictures = new Motion(text).pictures;
        if (pictures * sheet.getHeight() > sheet.getWidth()) {
            throw new IllegalStateException(pictures + " pictures in a sheet of " + sheet.getWidth() + " x " + sheet.getHeight());
        }
    }

    /** The painting of a species, or null: the makers draw it. */
    public static PaintedCreature of(String id) {
        try (InputStream words = FileUtils.loadFile(FOLDER, id + ".properties"); InputStream image = FileUtils.loadFile(FOLDER, id + ".png")) {
            Properties p = new Properties();
            p.load(words);
            Map<String, String> text = new TreeMap<>();
            p.stringPropertyNames().forEach(k -> text.put(k, p.getProperty(k).trim()));
            return new PaintedCreature(ImageIO.read(image), text);
        } catch (FileNotFoundException e) {
            return null;
        } catch (IOException | RuntimeException e) {
            throw new IllegalStateException("the painting of " + id + ": " + e.getMessage(), e);
        }
    }

    /** One of its pictures, size x size, facing right. */
    public BufferedImage picture(int index, int size) {
        int n = sheet.getHeight();
        BufferedImage out = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                out.setRGB(x, y, dot(index * n, n, size, x, y));
            }
        }
        return out;
    }

    /** The mean colour of the squares under a dot; see-through when less than half of it is painted, so edges stay sharp. */
    private int dot(int left, int n, int size, int x, int y) {
        double k = n / (double) size, x0 = x * k, y0 = y * k, all = k * k;
        double[] sum = new double[4];
        double painted = 0;
        for (int sy = (int) y0; sy < Math.min(n, y0 + k); sy++) {
            double tall = Math.min(y0 + k, sy + 1) - Math.max(y0, sy);
            for (int sx = (int) x0; sx < Math.min(n, x0 + k); sx++) {
                int argb = sheet.getRGB(left + sx, sy);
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
