package com.example.app.game;

import com.example.app.core.Rgb;
import com.example.app.core.TextStyle;
import com.example.app.ui.AwtFont;

import java.awt.*;
import java.util.ArrayList;

/** Short-lived visual feedback: floating texts and expanding rings. */
public final class Effects {

    private static final int MAX_TEXTS = 80;

    private static final class FloatText {
        double x, y, life, maxLife;
        String text;
        Rgb color;
        TextStyle style;
    }

    private static final class Ring {
        double x, y, r0, r1, life, maxLife;
        Rgb color;
    }

    private final ArrayList<FloatText> texts = new ArrayList<>();
    private final ArrayList<Ring> rings = new ArrayList<>();

    // Text sizes of floating texts (5.0.1: rules text styles, drawn with ui.AwtFont on desktop)
    public static final TextStyle SMALL = TextStyle.bold(13);
    public static final TextStyle MEDIUM = TextStyle.bold(17);
    public static final TextStyle LARGE = TextStyle.bold(24);

    public void text(double x, double y, String text, Rgb color, TextStyle style, double life) {
        if (texts.size() >= MAX_TEXTS) {
            texts.removeFirst();
        }
        FloatText t = new FloatText();
        t.x = x;
        t.y = y;
        t.text = text;
        t.color = color;
        t.style = style;
        t.life = life;
        t.maxLife = life;
        texts.add(t);
    }

    public void text(double x, double y, String text, Rgb color) {
        text(x, y, text, color, SMALL, 0.9);
    }

    public void ring(double x, double y, double r0, double r1, Rgb color, double life) {
        Ring r = new Ring();
        r.x = x;
        r.y = y;
        r.r0 = r0;
        r.r1 = r1;
        r.color = color;
        r.life = life;
        r.maxLife = life;
        rings.add(r);
    }

    public void clear() {
        texts.clear();
        rings.clear();
    }

    public void update(double dt) {
        for (int i = texts.size() - 1; i >= 0; i--) {
            FloatText t = texts.get(i);
            t.life -= dt;
            t.y -= 28 * dt;
            if (t.life <= 0) {
                texts.remove(i);
            }
        }
        for (int i = rings.size() - 1; i >= 0; i--) {
            Ring r = rings.get(i);
            r.life -= dt;
            if (r.life <= 0) {
                rings.remove(i);
            }
        }
    }

    public void drawGround(Graphics2D g2, int camX, int camY) {
        Stroke old = g2.getStroke();
        g2.setStroke(new BasicStroke(3f));
        for (Ring r : rings) {
            double k = 1 - r.life / r.maxLife;
            double radius = r.r0 + (r.r1 - r.r0) * k;
            int alpha = (int) (220 * (1 - k));
            g2.setColor(new Color(r.color.red(), r.color.green(), r.color.blue(), Math.max(0, alpha)));
            g2.drawOval((int) (r.x - radius) - camX, (int) (r.y - radius * 0.6) - camY, (int) (radius * 2), (int) (radius * 1.2));
        }
        g2.setStroke(old);
    }

    public void drawTop(Graphics2D g2, int camX, int camY) {
        for (FloatText t : texts) {
            float a = (float) Math.min(1, t.life / (t.maxLife * 0.5));
            g2.setFont(AwtFont.of(t.style));
            FontMetrics fm = g2.getFontMetrics();
            int w = fm.stringWidth(t.text);
            int sx = (int) t.x - camX - w / 2;
            int sy = (int) t.y - camY;
            g2.setColor(new Color(0, 0, 0, (int) (180 * a)));
            g2.drawString(t.text, sx + 1, sy + 1);
            g2.setColor(new Color(t.color.red(), t.color.green(), t.color.blue(), (int) (255 * a)));
            g2.drawString(t.text, sx, sy);
        }
    }
}
