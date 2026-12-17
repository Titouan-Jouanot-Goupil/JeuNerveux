package com.example.app.core;

/**
 * How the rules want a text written (5.0.1, phone port step 1b, FEATURE-PHONE.md): a font family, bold or not and a
 * size in pixels, free of any drawing library. Each platform turns it into its own font once and keeps it in
 * {@link #platform} (the desktop: {@code ui.AwtFont.of}).
 */
public final class TextStyle {
    /** The family the game uses everywhere ("Dialog" on desktop). */
    public static final String DIALOG = "Dialog";

    public final String family;
    public final boolean bold;
    public final int size;
    /** The platform's own font made from this style (on desktop a {@code java.awt.Font}), made on first use. */
    public Object platform;

    private TextStyle(String family, boolean bold, int size) {
        this.family = family;
        this.bold = bold;
        this.size = size;
    }

    /** The game's bold font at this size. */
    public static TextStyle bold(int size) {
        return new TextStyle(DIALOG, true, size);
    }

    @Override
    public String toString() {
        return "TextStyle[" + family + (bold ? ", bold, " : ", ") + size + "]";
    }
}
