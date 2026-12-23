package com.example.app.core;

import java.io.IOException;
import java.lang.reflect.Constructor;
import java.nio.file.Path;

/**
 * A picture as the rules see it: its size and its colours row by row, as 0xAARRGGBB (alpha as read; written pictures keep red,
 * green and blue only). Reading and writing PNG files is the platform's: {@link #png}.
 */
public final class Pixels {
    public final int width, height;
    /** Colours row by row: the pixel (x, y) is {@code rgb[x + y * width]}. */
    public final int[] rgb;

    public Pixels(int width, int height) {
        this(width, height, new int[width * height]);
    }

    public Pixels(int width, int height, int[] rgb) {
        this.width = width;
        this.height = height;
        this.rgb = rgb;
    }

    public int get(int x, int y) {
        return rgb[x + y * width];
    }

    public void set(int x, int y, int color) {
        rgb[x + y * width] = color;
    }

    /** A square picture brought to size x size, dot by dot: its squares need not be whole dots wide. */
    public Pixels sized(int size) {
        if (size == width) {
            return this;
        }
        Pixels out = new Pixels(size, size);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                out.set(x, y, dot(size, x, y));
            }
        }
        return out;
    }

    /**
     * The mean colour of the squares under a dot, a see-through one counting for less; nothing when less than half of the dot is
     * painted, so edges stay sharp.
     */
    private int dot(int size, int x, int y) {
        double k = width / (double) size, x0 = x * k, y0 = y * k, all = k * k;
        double painted = 0, a = 0, r = 0, g = 0, b = 0;
        for (int sy = (int) y0; sy < Math.min(height, y0 + k); sy++) {
            double tall = Math.min(y0 + k, sy + 1) - Math.max(y0, sy);
            for (int sx = (int) x0; sx < Math.min(width, x0 + k); sx++) {
                int argb = get(sx, sy);
                if (argb >>> 24 != 0) {
                    double part = tall * (Math.min(x0 + k, sx + 1) - Math.max(x0, sx));
                    painted += part;
                    double solid = part * (argb >>> 24);
                    a += solid;
                    r += solid * (argb >>> 16 & 255);
                    g += solid * (argb >>> 8 & 255);
                    b += solid * (argb & 255);
                }
            }
        }
        if (painted * 2 < all - 1e-9) {
            return 0;
        }
        return (int) Math.round(a / painted) << 24 | (int) Math.round(r / a) << 16 | (int) Math.round(g / a) << 8 | (int) Math.round(b / a);
    }

    /** The picture nearly white: a creature that was just hit. */
    public Pixels flash() {
        Pixels out = new Pixels(width, height);
        for (int i = 0; i < rgb.length; i++) {
            int c = rgb[i];
            out.rgb[i] = c & 0xFF000000 | 191 + (c >>> 16 & 255) / 4 << 16 | 191 + (c >>> 8 & 255) / 4 << 8 | 191 + (c & 255) / 4;
        }
        return out;
    }

    /** PNG files, read and written by the platform (the desktop: ui.AwtPng with ImageIO). */
    public interface Png {
        Pixels read(byte[] png) throws IOException;

        void write(Pixels picture, Path file) throws IOException;
    }

    /** Set by the platform at start (libGDX: GdxMain). */
    public static Png png;

    /**
     * The platform's PNG files; a command that set none (WorldBuilder's, the editors' checks) gets the one on its class path:
     * the sprite code's (art, AWT, build time) or the game jar's (libGDX).
     */
    public static Png png() {
        if (png == null) {
            for (String name : new String[]{"com.example.app.ui.AwtPng", "com.example.app.gdx.GdxPng"}) {
                try {
                    Constructor<?> c = Class.forName(name).getDeclaredConstructor();
                    c.setAccessible(true);
                    png = (Png) c.newInstance();
                    break;
                } catch (ReflectiveOperationException e) {
                    // not on this class path: the next one
                }
            }
            if (png == null) {
                throw new IllegalStateException("No PNG reader: the platform must set core.Pixels.png");
            }
        }
        return png;
    }
}
