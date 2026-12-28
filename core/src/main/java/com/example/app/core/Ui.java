package com.example.app.core;

import java.util.ArrayList;
import java.util.List;

/**
 * Drawing helpers of the world's renderers, the HUD and the menus, on a {@link Gfx}: texts with a shadow one pixel right and
 * two down, panels, bars, buttons.
 */
public final class Ui {
    private Ui() {
    }

    private static Rgb SHADOW = Rgb.of(0, 0, 0, 170);

    /**
     * The menus' colours. They come from ui.properties ({@link UiFile}, the UI editor) when it gives them, and change while the
     * game runs (debug mode).
     */
    public static Rgb PANEL = Rgb.of(18, 22, 30, 215), PANEL_BORDER = Rgb.of(200, 170, 90), GOLD = Palette.GOLD,
            TEXT = Rgb.of(235, 235, 235), MUTED = Palette.MUTED;
    public static final Rgb WHITE = Palette.WHITE, BLACK = Rgb.of(0, 0, 0), GRAY = Rgb.of(128, 128, 128), LIGHT_GRAY = Palette.LIGHT_GRAY;
    /** See-through panel: every menu over the game, with no dark backdrop. */
    public static Rgb PANEL_SEE = Rgb.of(18, 22, 30, 140);
    /** See-through row or card in those menus. */
    public static Rgb ROW_SEE = Rgb.of(36, 42, 58, 120);
    public static Rgb ESSENCE = Rgb.of(140, 220, 255);
    public static Rgb BUTTON = Rgb.of(52, 60, 78), BUTTON_HOVER = Rgb.of(78, 92, 120),
            BUTTON_DISABLED = Rgb.of(40, 42, 48), BUTTON_EDGE = Rgb.of(110, 110, 120), BUTTON_BEST = Rgb.of(96, 76, 28), BAR_EDGE = Rgb.of(0, 0, 0, 160);
    /** A key that several controls have. */
    public static Rgb KEY_SHARED = Rgb.of(200, 45, 35);
    /** The HUD's bars, slots and army text. */
    public static Rgb HEALTH, HEALTH_BACK, XP, XP_BACK, DASH, ARMY, HERO_OK, HERO_HURT, SLOT;
    /** The abilities' colours: Rally, War Cry, Spirit Bolt. */
    public static Rgb[] ABILITIES;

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
        BUTTON_BEST = UiFile.color("color.button_best", Rgb.of(96, 76, 28));
        BAR_EDGE = UiFile.color("color.bar_edge", Rgb.of(0, 0, 0, 160));
        SHADOW = UiFile.color("color.text_shadow", Rgb.of(0, 0, 0, 170));
        KEY_SHARED = UiFile.color("color.key_shared", Rgb.of(200, 45, 35));
        restyleHud();
    }

    private static void restyleHud() {
        HEALTH = UiFile.color("color.health", Rgb.of(210, 50, 50));
        HEALTH_BACK = UiFile.color("color.health_back", Rgb.of(60, 20, 20, 220));
        XP = UiFile.color("color.xp", Rgb.of(110, 170, 255));
        XP_BACK = UiFile.color("color.xp_back", Rgb.of(20, 30, 60, 220));
        DASH = UiFile.color("color.dash", Rgb.of(170, 210, 255));
        ARMY = UiFile.color("color.army", Rgb.of(140, 255, 150));
        HERO_OK = UiFile.color("color.hero_ok", Rgb.of(90, 190, 90));
        HERO_HURT = UiFile.color("color.hero_hurt", Rgb.of(230, 160, 50));
        SLOT = UiFile.color("color.slot", Rgb.of(25, 30, 42, 220));
        ABILITIES = new Rgb[]{UiFile.color("color.rally", Rgb.of(110, 230, 140)), UiFile.color("color.war_cry", Rgb.of(255, 130, 60)),
                UiFile.color("color.spirit_bolt", Rgb.of(140, 190, 255))};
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
        text = Lang.tell(text);
        if (g.stringWidth(font, text) <= maxWidth) {
            return text;
        }
        String s = text;
        while (s.length() > 1 && g.stringWidth(font, Lang.asIs(s + "...")) > maxWidth) {
            s = s.substring(0, s.length() - 1);
        }
        return Lang.asIs(s.strip() + "...");
    }

    /**
     * The first of these fonts the text fits in maxWidth with (the last if none): the layouts are made for the first; a wide
     * font (the libGDX pixel font) takes a smaller size rather than leave the view.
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
     * Text centred on cx with its baseline at y, kept within maxWidth: as {@link #textCentered} when it fits (the desktop's
     * font); a wider font (libGDX's pixel font) writes it on two lines around y, each cut with "..." if needed.
     */
    public static void textCenteredFit(Gfx g, String text, int cx, int y, int maxWidth, TextStyle font, Rgb color) {
        text = Lang.tell(text);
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
        text = Lang.tell(text);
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
            int w = Math.max(g.stringWidth(font, Lang.asIs(text.substring(0, i))), g.stringWidth(font, Lang.asIs(text.substring(i + 1))));
            if (w < bestW) {
                bestW = w;
                best = i;
            }
        }
        return best < 0 ? new String[]{text} : new String[]{Lang.asIs(text.substring(0, best)), Lang.asIs(text.substring(best + 1).strip())};
    }

    /** The text in as many lines as it takes, cut at its spaces, none wider than maxWidth. */
    public static List<String> wrap(Gfx g, String text, TextStyle font, int maxWidth) {
        List<String> lines = new ArrayList<>();
        String line = "";
        for (String word : Lang.tell(text).split(" ")) {
            String longer = line.isEmpty() ? word : line + " " + word;
            if (!line.isEmpty() && g.stringWidth(font, Lang.asIs(longer)) > maxWidth) {
                lines.add(Lang.asIs(line));
                longer = word;
            }
            line = longer;
        }
        lines.add(Lang.asIs(line));
        return lines;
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
     * A panel's gold border with nothing inside: the game stays clear in it, and {@link #strip} darkens only behind its texts.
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

    /** A button that does something when it is clicked, at the start of the next step ({@link Input#later}). */
    public static void button(Gfx g, Input in, int x, int y, int w, int h, String label, boolean enabled, Runnable does) {
        button(g, in, x, y, w, h, label, TEXT, enabled, does);
    }

    /** Its words in a colour of their own. */
    public static void button(Gfx g, Input in, int x, int y, int w, int h, String label, Rgb color, boolean enabled, Runnable does) {
        if (button(g, in, x, y, w, h, label, color, enabled)) {
            in.later(does);
        }
    }

    /** How far around a low button a finger still finds it. */
    private static int slack(Input in, int h) {
        return in.touch ? Math.max(0, Math.min(6, (44 - h) / 2)) : 0;
    }

    private static final Rgb STAR_EDGE = Rgb.of(70, 40, 10);

    /** A gold star around (cx, cy), with a dark edge. */
    public static void star(Gfx g, int cx, int cy, int r) {
        g.setColor(STAR_EDGE);
        fillStar(g, cx, cy, r + 2.5);
        g.setColor(GOLD);
        fillStar(g, cx, cy, r);
    }

    private static void fillStar(Gfx g, int cx, int cy, double r) {
        int[] xs = new int[10], ys = new int[10];
        for (int i = 0; i < 10; i++) {
            double a = Math.PI * (i / 5.0 - 0.5), far = i % 2 == 0 ? r : r * 0.45;
            xs[i] = (int) Math.round(cx + Math.cos(a) * far);
            ys[i] = (int) Math.round(cy + Math.sin(a) * far);
        }
        g.fillPolygon(xs, ys, 10);
    }

    /** A hint about the keys, centred on cx: none on a touch screen. */
    public static void keysHint(Gfx g, Input in, String hint, int cx, int y) {
        if (!in.touch) {
            textCentered(g, hint, cx, y, TextStyle.SMALL, MUTED);
        }
    }

    /** A button; true (and the click taken) when it is clicked this frame. */
    public static boolean button(Gfx g, Input in, int x, int y, int w, int h, String label, boolean enabled) {
        return button(g, in, x, y, w, h, label, TEXT, enabled);
    }

    /** The same, filled with a colour of its own. */
    public static boolean filledButton(Gfx g, Input in, int x, int y, int w, int h, String label, Rgb fill) {
        return button(g, in, new int[]{x, y, w, h}, label, TEXT, fill);
    }

    /** The one to prefer among several: its words and its edge in gold, on a ground of its own. */
    public static void bestButton(Gfx g, Input in, int x, int y, int w, int h, String label, boolean enabled, Runnable does) {
        boolean clicked = button(g, in, new int[]{x, y, w, h}, label, enabled ? GOLD : MUTED, enabled ? BUTTON_BEST : null);
        g.setStroke(3f);
        g.setColor(enabled ? GOLD : BUTTON_EDGE);
        g.drawRoundRect(x, y, w, h, 10, 10);
        if (clicked) {
            in.later(does);
        }
    }

    private static boolean button(Gfx g, Input in, int x, int y, int w, int h, String label, Rgb color, boolean enabled) {
        return button(g, in, new int[]{x, y, w, h}, label, enabled ? color : MUTED, enabled ? BUTTON : null);
    }

    /** In that place (x, y, width, height); filled with nothing: it cannot be clicked. */
    private static boolean button(Gfx g, Input in, int[] at, String label, Rgb color, Rgb fill) {
        int x = at[0], y = at[1], w = at[2], h = at[3];
        boolean enabled = fill != null;
        int more = slack(in, h);
        boolean on = enabled && hover(in, x - more, y - more, w + 2 * more, h + 2 * more);
        // A finger leaves its place behind it: the button is lit while it is tapped, not until the next tap
        boolean hover = on && (!in.touch || in.pointer.clicked());
        g.setColor(!enabled ? BUTTON_DISABLED : (hover ? BUTTON_HOVER : fill));
        g.fillRoundRect(x, y, w, h, 10, 10);
        g.setStroke(2f);
        g.setColor(hover ? GOLD : BUTTON_EDGE);
        g.drawRoundRect(x, y, w, h, 10, 10);
        TextStyle font = h >= 40 ? TextStyle.H2 : TextStyle.BODY_BOLD;
        if (g.stringWidth(font, label) > w - 4) {
            // A wider font than the desktop's (libGDX's pixel font): a smaller size, then cut, never past the button
            font = fitting(g, label, w - 8, font == TextStyle.H2 ? TextStyle.BODY_BOLD : font, TextStyle.SMALL_BOLD);
            label = fit(g, label, font, w - 8);
        }
        g.setFont(font);
        g.setColor(color);
        g.drawString(label, x + (w - g.stringWidth(label)) / 2, y + (h + g.ascent(font) - g.descent(font)) / 2);
        if (hover && in.pointer.clicked()) {
            in.pointer.consumeClick();
            return true;
        }
        return false;
    }
}
