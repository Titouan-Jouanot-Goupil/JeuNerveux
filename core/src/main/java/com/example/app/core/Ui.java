package com.example.app.core;

/**
 * Drawing helpers of the world's renderers and the HUD (5.1.0, phone port step 2, FEATURE-PHONE.md; the HUD's in 5.2.1): the
 * same drawing as the desktop's {@code ui.Gui} (texts with a shadow one pixel right and two down, panels, bars, buttons), on
 * a {@link Gfx}, so the desktop draws the same pixels and every platform the same HUD. The menus still use {@code ui.Gui}.
 */
public final class Ui {
    private Ui() {
    }

    private static Rgb SHADOW = Rgb.of(0, 0, 0, 170);

    /**
     * The colours of the desktop's former {@code ui.Gui} (same values; the menus' since 5.2.3). Since 5.3.1 the ones below
     * come from ui.properties ({@link UiFile}, the UI editor) when it gives them, and change while the game runs (debug mode).
     */
    public static Rgb PANEL = Rgb.of(18, 22, 30, 215), PANEL_BORDER = Rgb.of(200, 170, 90), GOLD = Palette.GOLD,
            TEXT = Rgb.of(235, 235, 235), MUTED = Palette.MUTED;
    public static final Rgb WHITE = Palette.WHITE, BLACK = Rgb.of(0, 0, 0), GRAY = Rgb.of(128, 128, 128), LIGHT_GRAY = Palette.LIGHT_GRAY;
    /** See-through panel: every menu over the game, with no dark backdrop (4.14.0: bestiary and leaderboard; 4.20.32:
     * all, #36). */
    public static Rgb PANEL_SEE = Rgb.of(18, 22, 30, 140);
    /** See-through row or card in those menus. */
    public static Rgb ROW_SEE = Rgb.of(36, 42, 58, 120);
    public static Rgb ESSENCE = Rgb.of(140, 220, 255);
    public static Rgb BUTTON = Rgb.of(52, 60, 78), BUTTON_HOVER = Rgb.of(78, 92, 120),
            BUTTON_DISABLED = Rgb.of(40, 42, 48), BUTTON_EDGE = Rgb.of(110, 110, 120), BAR_EDGE = Rgb.of(0, 0, 0, 160);

    static {
        restyle();
    }

    /** The colours from ui.properties ({@link UiFile}); the ones it lacks keep the code's value. */
    public static void restyle() {
        PANEL = UiFile.color("color.panel", Rgb.of(18, 22, 30, 215));
        PANEL_BORDER = UiFile.color("color.panel_border", Rgb.of(200, 170, 90));
        GOLD = UiFile.color("color.gold", Palette.GOLD);
        TEXT = UiFile.color("color.text", Rgb.of(235, 235, 235));
        MUTED = UiFile.color("color.muted", Palette.MUTED);
        PANEL_SEE = UiFile.color("color.panel_see", Rgb.of(18, 22, 30, 140));
        ROW_SEE = UiFile.color("color.row_see", Rgb.of(36, 42, 58, 120));
        ESSENCE = UiFile.color("color.essence", Rgb.of(140, 220, 255));
        BUTTON = UiFile.color("color.button", Rgb.of(52, 60, 78));
        BUTTON_HOVER = UiFile.color("color.button_hover", Rgb.of(78, 92, 120));
        BUTTON_DISABLED = UiFile.color("color.button_disabled", Rgb.of(40, 42, 48));
        BUTTON_EDGE = UiFile.color("color.button_edge", Rgb.of(110, 110, 120));
        BAR_EDGE = UiFile.color("color.bar_edge", Rgb.of(0, 0, 0, 160));
        SHADOW = UiFile.color("color.text_shadow", Rgb.of(0, 0, 0, 170));
    }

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

    /**
     * Text centred on cx with its baseline at y, kept within maxWidth (5.2.3): as {@link #textCentered} when it fits (the
     * desktop's font); a wider font (libGDX's pixel font) writes it on two lines around y, each cut with "..." if needed.
     */
    public static void textCenteredFit(Gfx g, String text, int cx, int y, int maxWidth, TextStyle font, Rgb color) {
        if (g.stringWidth(font, text) <= maxWidth) {
            textCentered(g, text, cx, y, font, color);
            return;
        }
        String[] lines = twoLines(g, text, font);
        int half = lines.length == 1 ? 0 : (g.ascent(font) + 3) / 2;
        for (int i = 0; i < lines.length; i++) {
            textCentered(g, fit(g, lines[i], font, maxWidth), cx, y - half + i * 2 * half, font, color);
        }
    }

    /** Text from x with its baseline at y, kept within maxWidth: as {@link #text} when it fits, else as textCenteredFit. */
    public static void textFit(Gfx g, String text, int x, int y, int maxWidth, TextStyle font, Rgb color) {
        if (g.stringWidth(font, text) <= maxWidth) {
            text(g, text, x, y, font, color);
            return;
        }
        String[] lines = twoLines(g, text, font);
        int half = lines.length == 1 ? 0 : (g.ascent(font) + 3) / 2;
        for (int i = 0; i < lines.length; i++) {
            text(g, fit(g, lines[i], font, maxWidth), x, y - half + i * 2 * half, font, color);
        }
    }

    /** The text cut in two at the space that makes the longer line the shortest (itself alone if it has no space). */
    private static String[] twoLines(Gfx g, String text, TextStyle font) {
        int best = -1, bestW = Integer.MAX_VALUE;
        for (int i = text.indexOf(' '); i > 0; i = text.indexOf(' ', i + 1)) {
            int w = Math.max(g.stringWidth(font, text.substring(0, i)), g.stringWidth(font, text.substring(i + 1)));
            if (w < bestW) {
                bestW = w;
                best = i;
            }
        }
        return best < 0 ? new String[]{text} : new String[]{text.substring(0, best), text.substring(best + 1).strip()};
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

    /**
     * A panel's gold border with nothing inside: the game stays clear in it, and {@link #strip} darkens only behind its texts
     * (5.2.9, the user: "When we check the bestiary or leaderboard of heroe tab the screen is darker everywhere... not good").
     */
    public static void frame(Gfx g, int x, int y, int w, int h) {
        g.setStroke(2f);
        g.setColor(PANEL_BORDER);
        g.drawRoundRect(x, y, w, h, 14, 14);
    }

    /** Inside a {@link #frame} at frameX, frameW wide: a panel's see-through dark behind one block of its texts, from y, h high. */
    public static void strip(Gfx g, int frameX, int frameW, int y, int h) {
        g.setColor(PANEL_SEE);
        g.fillRoundRect(frameX + 4, y, frameW - 8, h, 10, 10);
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
    /** A button that does something when it is clicked, at the start of the next step ({@link Input#later}). */
    public static void button(Gfx g, Input in, int x, int y, int w, int h, String label, boolean enabled, Runnable does) {
        if (button(g, in, x, y, w, h, label, enabled)) {
            in.later(does);
        }
    }

    public static boolean button(Gfx g, Input in, int x, int y, int w, int h, String label, boolean enabled) {
        boolean hover = enabled && hover(in, x, y, w, h);
        g.setColor(!enabled ? BUTTON_DISABLED : (hover ? BUTTON_HOVER : BUTTON));
        g.fillRoundRect(x, y, w, h, 10, 10);
        g.setStroke(2f);
        g.setColor(hover ? GOLD : BUTTON_EDGE);
        g.drawRoundRect(x, y, w, h, 10, 10);
        TextStyle font = h >= 40 ? TextStyle.H2 : TextStyle.BODY_BOLD;
        if (g.stringWidth(font, label) > w - 4) {
            // A wider font than the desktop's (libGDX's pixel font, 5.2.3): a smaller size, then cut, never past the button
            font = fitting(g, label, w - 8, font == TextStyle.H2 ? TextStyle.BODY_BOLD : font, TextStyle.SMALL_BOLD);
            label = fit(g, label, font, w - 8);
        }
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
