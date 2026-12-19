package com.example.app.core;

import java.io.IOException;
import java.nio.file.Path;

/**
 * A picture as the rules see it (5.0.x, phone port step 1f): its size and its colours row by row, as 0xAARRGGBB (alpha as
 * read; written pictures keep red, green and blue only). Reading and writing PNG files is the platform's: {@link #png}.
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

    /** PNG files, read and written by the platform (the desktop: ui.AwtPng with ImageIO). */
    public interface Png {
        Pixels read(byte[] png) throws IOException;

        void write(Pixels picture, Path file) throws IOException;
    }

    /** Set by the platform at start (libGDX: GdxMain). */
    public static Png png;

    /**
     * The platform's PNG files; a command that set none (WorldBuilder's, the editors' checks) gets the one on its class
     * path: the sprite code's (art, AWT, build time) or the game jar's (libGDX, 5.4.0).
     */
    public static Png png() {
        if (png == null) {
            for (String name : new String[]{"com.example.app.ui.AwtPng", "com.example.app.gdx.GdxPng"}) {
                try {
                    java.lang.reflect.Constructor<?> c = Class.forName(name).getDeclaredConstructor();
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
