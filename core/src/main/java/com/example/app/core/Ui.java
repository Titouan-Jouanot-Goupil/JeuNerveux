package com.example.app.core;

/**
 * Text helpers of the world's renderers (5.1.0, phone port step 2, FEATURE-PHONE.md): the same drawing as the desktop's
 * {@code ui.Gui.text} and {@code textCentered} (a dark shadow one pixel right and two down, then the text), on a {@link Gfx}.
 */
public final class Ui {
    private Ui() {
    }

    private static final Rgb SHADOW = Rgb.of(0, 0, 0, 170);

    /** Text with its baseline at y and a shadow. */
    public static void text(Gfx g, String text, int x, int y, TextStyle font, Rgb color) {
        g.setFont(font);
        g.setColor(SHADOW);
        g.drawString(text, x + 1, y + 2);
        g.setColor(color);
        g.drawString(text, x, y);
    }

    /** Text centred on cx, its baseline at y, with a shadow. */
    public static void textCentered(Gfx g, String text, int cx, int y, TextStyle font, Rgb color) {
        g.setFont(font);
        int w = g.stringWidth(text);
        text(g, text, cx - w / 2, y, font, color);
    }
}
