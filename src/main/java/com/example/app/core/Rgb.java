package com.example.app.core;

/**
 * A colour of the game's rules, free of any drawing library (5.0.0, phone port step 1, FEATURE-PHONE.md): the rules say
 * which colour with it, and each platform turns it into its own colour once and keeps it in {@link #platform} (the desktop:
 * {@code ui.AwtColor.of}). Components are checked like {@code java.awt.Color}'s: 0 to 255, else IllegalArgumentException.
 */
public final class Rgb {
    /** Alpha, red, green, blue, 8 bits each (alpha highest). */
    public final int argb;
    /** The platform's own colour made from this one (on desktop a {@code java.awt.Color}), made on first use. */
    public Object platform;

    private Rgb(int argb) {
        this.argb = argb;
    }

    /** An opaque colour from red, green and blue (0 to 255). */
    public static Rgb of(int r, int g, int b) {
        return of(r, g, b, 255);
    }

    /** A colour from red, green, blue and alpha (0 to 255). */
    public static Rgb of(int r, int g, int b, int a) {
        check(r, "Red");
        check(g, "Green");
        check(b, "Blue");
        check(a, "Alpha");
        return new Rgb(a << 24 | r << 16 | g << 8 | b);
    }

    /** An opaque colour from 0xRRGGBB (higher bits ignored, like {@code new java.awt.Color(int)}). */
    public static Rgb ofRgb(int rgb) {
        return new Rgb(0xFF000000 | rgb & 0xFFFFFF);
    }

    private static void check(int v, String name) {
        if (v < 0 || v > 255) {
            throw new IllegalArgumentException("Color parameter outside of expected range: " + name);
        }
    }

    public int red() {
        return argb >> 16 & 255;
    }

    public int green() {
        return argb >> 8 & 255;
    }

    public int blue() {
        return argb & 255;
    }

    public int alpha() {
        return argb >>> 24;
    }

    /** A darker shade, the same as {@code java.awt.Color.darker()}: each component x0.7, the alpha kept (5.1.0). */
    public Rgb darker() {
        return of(Math.max((int) (red() * 0.7), 0), Math.max((int) (green() * 0.7), 0), Math.max((int) (blue() * 0.7), 0), alpha());
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Rgb && ((Rgb) o).argb == argb;
    }

    @Override
    public int hashCode() {
        return argb;
    }

    @Override
    public String toString() {
        return String.format("Rgb[%d,%d,%d,%d]", red(), green(), blue(), alpha());
    }
}
