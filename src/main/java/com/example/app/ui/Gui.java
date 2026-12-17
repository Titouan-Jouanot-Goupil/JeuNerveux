package com.example.app.ui;

import com.example.app.GameCanvas;

import java.awt.*;

/** Immediate-mode drawing helpers for menus and HUD (buttons return true when clicked). */
public final class Gui {

    public static final Font TITLE = new Font("Dialog", Font.BOLD, 46);
    public static final Font H1 = new Font("Dialog", Font.BOLD, 30);
    public static final Font H2 = new Font("Dialog", Font.BOLD, 20);
    public static final Font BODY = new Font("Dialog", Font.PLAIN, 16);
    public static final Font BODY_BOLD = new Font("Dialog", Font.BOLD, 16);
    public static final Font SMALL = new Font("Dialog", Font.PLAIN, 13);
    public static final Font SMALL_BOLD = new Font("Dialog", Font.BOLD, 13);

    public static final Color PANEL = new Color(18, 22, 30, 215);
    /** See-through panel: every menu over the game, with no dark backdrop (4.14.0: bestiary and leaderboard; 4.20.32: all, #36). */
    public static final Color PANEL_SEE = new Color(18, 22, 30, 140);
    /** See-through row or card in those menus. */
    public static final Color ROW_SEE = new Color(36, 42, 58, 120);
    public static final Color PANEL_BORDER = new Color(200, 170, 90);
    public static final Color GOLD = AwtColor.of(com.example.app.core.Palette.GOLD);
    public static final Color ESSENCE = new Color(140, 220, 255);
    public static final Color TEXT = new Color(235, 235, 235);
    public static final Color MUTED = AwtColor.of(com.example.app.core.Palette.MUTED);     // lighter since 4.20.32: read on a see-through menu over snow
    public static final Color BUTTON = new Color(52, 60, 78);
    public static final Color BUTTON_HOVER = new Color(78, 92, 120);
    public static final Color BUTTON_DISABLED = new Color(40, 42, 48);

    private static final Stroke BORDER = new BasicStroke(2f);

    private Gui() {
    }

    public static boolean hover(GameCanvas gc, int x, int y, int w, int h) {
        int mx = gc.mouseMH.getScreenX();
        int my = gc.mouseMH.getScreenY();
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    /** Draw a button; returns true (and consumes the click) when it is clicked this frame. */
    public static boolean button(GameCanvas gc, Graphics2D g, int x, int y, int w, int h, String label, boolean enabled) {
        boolean hover = enabled && hover(gc, x, y, w, h);
        g.setColor(!enabled ? BUTTON_DISABLED : (hover ? BUTTON_HOVER : BUTTON));
        g.fillRoundRect(x, y, w, h, 10, 10);
        g.setStroke(BORDER);
        g.setColor(hover ? GOLD : new Color(110, 110, 120));
        g.drawRoundRect(x, y, w, h, 10, 10);
        g.setFont(h >= 40 ? H2 : BODY_BOLD);
        FontMetrics fm = g.getFontMetrics();
        g.setColor(enabled ? TEXT : MUTED);
        g.drawString(label, x + (w - fm.stringWidth(label)) / 2, y + (h + fm.getAscent() - fm.getDescent()) / 2);
        if (hover && gc.mouseH.leftClickClicked) {
            gc.mouseH.consumeLeftClick();
            return true;
        }
        return false;
    }

    public static void panel(Graphics2D g, int x, int y, int w, int h) {
        panel(g, x, y, w, h, PANEL);
    }

    public static void panel(Graphics2D g, int x, int y, int w, int h, Color fill) {
        g.setColor(fill);
        g.fillRoundRect(x, y, w, h, 14, 14);
        g.setStroke(BORDER);
        g.setColor(PANEL_BORDER);
        g.drawRoundRect(x, y, w, h, 14, 14);
    }

    private static final String[] NUM_SUFFIX = {"", "K", "M", "B", "T", "Qa", "Qi", "Sx", "Sp", "Oc", "No", "Dc", "Ud", "Dd", "Td", "Qad", "Qid", "Sxd", "Spd", "Ocd", "Nod", "Vg"};

    /** Compact number for health and damage, which grow x2 per creature rung: 950, 12.3K, 4.56M, 7.8T... */
    public static String num(double v) {
        if (Double.isNaN(v)) {
            return "0";
        }
        String sign = v < 0 ? "-" : "";
        double a = Math.abs(v);
        if (a < 10_000) {
            return sign + Math.round(a);
        }
        int k = 0;
        while (a >= 1000 && k < NUM_SUFFIX.length - 1) {
            a /= 1000;
            k++;
        }
        String digits = a >= 100 ? String.valueOf((long) a)
                : a >= 10 ? String.format(java.util.Locale.ROOT, "%.1f", Math.floor(a * 10) / 10)
                : String.format(java.util.Locale.ROOT, "%.2f", Math.floor(a * 100) / 100);
        return sign + digits + NUM_SUFFIX[k];
    }

    public static void text(Graphics2D g, String text, int x, int y, Font font, Color color) {
        g.setFont(font);
        g.setColor(new Color(0, 0, 0, 170));
        g.drawString(text, x + 1, y + 2);
        g.setColor(color);
        g.drawString(text, x, y);
    }

    /** The text, cut with "..." so that it fits in maxWidth pixels. */
    public static String fit(Graphics2D g, String text, Font font, int maxWidth) {
        FontMetrics fm = g.getFontMetrics(font);
        if (fm.stringWidth(text) <= maxWidth) {
            return text;
        }
        String s = text;
        while (s.length() > 1 && fm.stringWidth(s + "...") > maxWidth) {
            s = s.substring(0, s.length() - 1);
        }
        return s.strip() + "...";
    }

    public static void textCentered(Graphics2D g, String text, int cx, int y, Font font, Color color) {
        g.setFont(font);
        int w = g.getFontMetrics().stringWidth(text);
        text(g, text, cx - w / 2, y, font, color);
    }

    public static void textRight(Graphics2D g, String text, int rx, int y, Font font, Color color) {
        g.setFont(font);
        int w = g.getFontMetrics().stringWidth(text);
        text(g, text, rx - w, y, font, color);
    }

    public static void bar(Graphics2D g, int x, int y, int w, int h, double ratio, Color fill, Color back) {
        g.setColor(back);
        g.fillRoundRect(x, y, w, h, 6, 6);
        g.setColor(fill);
        g.fillRoundRect(x, y, (int) (w * Math.max(0, Math.min(1, ratio))), h, 6, 6);
        g.setColor(new Color(0, 0, 0, 160));
        g.setStroke(new BasicStroke(1.5f));
        g.drawRoundRect(x, y, w, h, 6, 6);
    }

    public static void dim(Graphics2D g, int w, int h, int alpha) {
        g.setColor(new Color(0, 0, 0, alpha));
        g.fillRect(0, 0, w, h);
    }
}
