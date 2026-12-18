package com.example.app.core;

/**
 * Drawing helpers of the world's renderers and the HUD (5.1.0, phone port step 2, FEATURE-PHONE.md; the HUD's in 5.2.1): the
 * same drawing as the desktop's {@code ui.Gui} (texts with a shadow one pixel right and two down, panels, bars, buttons), on
 * a {@link Gfx}, so the desktop draws the same pixels and every platform the same HUD. The menus still use {@code ui.Gui}.
 */
public final class Ui {
    private Ui() {
    }

    private static final Rgb SHADOW = Rgb.of(0, 0, 0, 170);

    /** The colours of {@code ui.Gui} the HUD uses (same values). */
    public static final Rgb PANEL = Rgb.of(18, 22, 30, 215), PANEL_BORDER = Rgb.of(200, 170, 90), GOLD = Palette.GOLD,
            TEXT = Rgb.of(235, 235, 235), MUTED = Palette.MUTED, WHITE = Palette.WHITE, BLACK = Rgb.of(0, 0, 0),
            GRAY = Rgb.of(128, 128, 128), LIGHT_GRAY = Palette.LIGHT_GRAY;
    private static final Rgb BUTTON = Rgb.of(52, 60, 78), BUTTON_HOVER = Rgb.of(78, 92, 120),
            BUTTON_DISABLED = Rgb.of(40, 42, 48), BUTTON_EDGE = Rgb.of(110, 110, 120), BAR_EDGE = Rgb.of(0, 0, 0, 160);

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

    /** Text ending at rx, its baseline at y, with a shadow. */
    public static void textRight(Gfx g, String text, int rx, int y, TextStyle font, Rgb color) {
        g.setFont(font);
        int w = g.stringWidth(text);
        text(g, text, rx - w, y, font, color);
    }

    /** The text, cut with "..." so that it fits in maxWidth pixels. */
    public static String fit(Gfx g, String text, TextStyle font, int maxWidth) {
        if (g.stringWidth(font, text) <= maxWidth) {
            return text;
        }
        String s = text;
        while (s.length() > 1 && g.stringWidth(font, s + "...") > maxWidth) {
            s = s.substring(0, s.length() - 1);
        }
        return s.strip() + "...";
    }

    /**
     * The first of these fonts the text fits in maxWidth with (the last if none), 5.2.1: the desktop's layouts were made for
     * its own font, which keeps the first; a wider font (libGDX's pixel font) takes a smaller size rather than leave the view.
     */
    public static TextStyle fitting(Gfx g, String text, int maxWidth, TextStyle... fonts) {
        for (TextStyle f : fonts) {
            if (g.stringWidth(f, text) <= maxWidth) {
                return f;
            }
        }
        return fonts[fonts.length - 1];
    }

    /** A rounded panel with a gold edge. */
    public static void panel(Gfx g, int x, int y, int w, int h) {
        panel(g, x, y, w, h, PANEL);
    }

    public static void panel(Gfx g, int x, int y, int w, int h, Rgb fill) {
        g.setColor(fill);
        g.fillRoundRect(x, y, w, h, 14, 14);
        g.setStroke(2f);
        g.setColor(PANEL_BORDER);
        g.drawRoundRect(x, y, w, h, 14, 14);
    }

    /** A bar filled to ratio (0-1). */
    public static void bar(Gfx g, int x, int y, int w, int h, double ratio, Rgb fill, Rgb back) {
        g.setColor(back);
        g.fillRoundRect(x, y, w, h, 6, 6);
        g.setColor(fill);
        g.fillRoundRect(x, y, (int) (w * Math.max(0, Math.min(1, ratio))), h, 6, 6);
        g.setColor(BAR_EDGE);
        g.setStroke(1.5f);
        g.drawRoundRect(x, y, w, h, 6, 6);
    }

    /** The whole view darkened. */
    public static void dim(Gfx g, int w, int h, int alpha) {
        g.setColor(0, 0, 0, alpha);
        g.fillRect(0, 0, w, h);
    }

    /** The pointer is over the rectangle. */
    public static boolean hover(Input in, int x, int y, int w, int h) {
        int mx = in.pointer.x(), my = in.pointer.y();
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    /** A button; true (and the click taken) when it is clicked this frame. */
    public static boolean button(Gfx g, Input in, int x, int y, int w, int h, String label, boolean enabled) {
        boolean hover = enabled && hover(in, x, y, w, h);
        g.setColor(!enabled ? BUTTON_DISABLED : (hover ? BUTTON_HOVER : BUTTON));
        g.fillRoundRect(x, y, w, h, 10, 10);
        g.setStroke(2f);
        g.setColor(hover ? GOLD : BUTTON_EDGE);
        g.drawRoundRect(x, y, w, h, 10, 10);
        TextStyle font = h >= 40 ? TextStyle.H2 : TextStyle.BODY_BOLD;
        g.setFont(font);
        g.setColor(enabled ? TEXT : MUTED);
        g.drawString(label, x + (w - g.stringWidth(label)) / 2, y + (h + g.ascent(font) - g.descent(font)) / 2);
        if (hover && in.pointer.clicked()) {
            in.pointer.consumeClick();
            return true;
        }
        return false;
    }
}
