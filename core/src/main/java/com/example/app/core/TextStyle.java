package com.example.app.core;

/**
 * How the rules want a text written (5.0.1, phone port step 1b, FEATURE-PHONE.md): a font family, bold or not and a
 * size in pixels, free of any drawing library. Each platform turns it into its own font once and keeps it in
 * {@link #platform} (the desktop: {@code ui.AwtFont.of}).
 */
public final class TextStyle {
    /** The family the game uses everywhere ("Dialog" on desktop). */
    public static final String DIALOG = "Dialog";
    /** A family whose letters are all as wide (the debug panel's logs; Java's "Monospaced"). */
    public static final String MONOSPACED = "Monospaced";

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

    /** The game's regular font at this size. */
    public static TextStyle plain(int size) {
        return new TextStyle(DIALOG, false, size);
    }

    /** The monospaced font at this size (5.2.3, the debug panel). */
    public static TextStyle mono(int size) {
        return new TextStyle(MONOSPACED, false, size);
    }

    /**
     * The menus' fonts (5.1.0; the desktop's {@code ui.Gui} makes its fonts of the same name from these). Since 5.3.1 their
     * sizes come from ui.properties ({@link UiFile}, the UI editor) when it gives them.
     */
    public static TextStyle TITLE = bold(46), H1 = bold(30), H2 = bold(20), BODY = plain(16), BODY_BOLD = bold(16),
            SMALL = plain(13), SMALL_BOLD = bold(13);

    static {
        resize();
    }

    /** The sizes from ui.properties; a style keeps its object while its size stays (the platforms keep its font). */
    public static void resize() {
        TITLE = sized(TITLE, UiFile.number("size.title", 46, 6, 120));
        H1 = sized(H1, UiFile.number("size.h1", 30, 6, 120));
        H2 = sized(H2, UiFile.number("size.h2", 20, 6, 120));
        BODY = sized(BODY, UiFile.number("size.body", 16, 6, 120));
        BODY_BOLD = sized(BODY_BOLD, UiFile.number("size.body", 16, 6, 120));
        SMALL = sized(SMALL, UiFile.number("size.small", 13, 6, 120));
        SMALL_BOLD = sized(SMALL_BOLD, UiFile.number("size.small", 13, 6, 120));
    }

    private static TextStyle sized(TextStyle s, int size) {
        return s.size == size ? s : new TextStyle(s.family, s.bold, size);
    }

    @Override
    public String toString() {
        return "TextStyle[" + family + (bold ? ", bold, " : ", ") + size + "]";
    }
}
