package com.example.app.ui;

import com.example.app.core.Art;
import com.example.app.core.Gfx;
import com.example.app.core.Pixels;
import com.example.app.core.Rgb;
import com.example.app.core.Sprite;
import com.example.app.core.TextStyle;
import com.example.app.tile.TileManager;
import com.example.app.tile.TileRenderer;

import java.awt.*;
import java.awt.geom.Arc2D;
import java.awt.geom.QuadCurve2D;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;

/**
 * The world's drawing calls on Swing (5.1.0, phone port step 2, FEATURE-PHONE.md): each one is the Java2D call the
 * renderers made before, word for word, so the desktop's pictures stay the same pixel for pixel.
 */
public final class AwtGfx implements Gfx {
    private final Graphics2D g2;
    private static final Map<Float, BasicStroke> STROKES = new HashMap<>(), ROUND = new HashMap<>();

    public AwtGfx(Graphics2D g2) {
        this.g2 = g2;
    }

    @Override
    public Art art() {
        return AwtArt.INSTANCE;
    }

    @Override
    public void drawTiles(TileManager tiles, int camX, int camY) {
        TileRenderer.of(tiles).draw(g2, camX, camY);
    }

    @Override
    public Pixels overview(TileManager tiles) {
        BufferedImage image = TileRenderer.of(tiles).renderOverview();
        int w = image.getWidth(), h = image.getHeight();
        return new Pixels(w, h, image.getRGB(0, 0, w, h, null, 0, w));
    }

    @Override
    public void clipRect(int x, int y, int w, int h) {
        g2.clipRect(x, y, w, h);
    }

    @Override
    public Object getClip() {
        return g2.getClip();
    }

    @Override
    public void setClip(Object clip) {
        g2.setClip((Shape) clip);
    }

    @Override
    public void setColor(Rgb c) {
        g2.setColor(AwtColor.of(c));
    }

    @Override
    public void setColor(int r, int g, int b, int a) {
        g2.setColor(new Color(r, g, b, a));
    }

    @Override
    public void setColor(int r, int g, int b) {
        g2.setColor(new Color(r, g, b));
    }

    @Override
    public void setRadial(float cx, float cy, float radius, float[] fractions, Rgb[] colors) {
        Color[] c = new Color[colors.length];
        for (int i = 0; i < c.length; i++) {
            c[i] = AwtColor.of(colors[i]);
        }
        g2.setPaint(new RadialGradientPaint(cx, cy, radius, fractions, c));
    }

    @Override
    public void setGradient(float x1, float y1, Rgb c1, float x2, float y2, Rgb c2) {
        g2.setPaint(new GradientPaint(x1, y1, AwtColor.of(c1), x2, y2, AwtColor.of(c2)));
    }

    @Override
    public Object getPaint() {
        return g2.getPaint();
    }

    @Override
    public void setPaint(Object paint) {
        g2.setPaint((Paint) paint);
    }

    @Override
    public void setStroke(float width) {
        g2.setStroke(STROKES.computeIfAbsent(width, BasicStroke::new));
    }

    @Override
    public void setStrokeRound(float width) {
        g2.setStroke(ROUND.computeIfAbsent(width, w -> new BasicStroke(w, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)));
    }

    @Override
    public Object getStroke() {
        return g2.getStroke();
    }

    @Override
    public void setStroke(Object stroke) {
        g2.setStroke((Stroke) stroke);
    }

    @Override
    public void setAlpha(float alpha) {
        g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
    }

    @Override
    public Object getComposite() {
        return g2.getComposite();
    }

    @Override
    public void setComposite(Object composite) {
        g2.setComposite((Composite) composite);
    }

    @Override
    public void setFont(TextStyle font) {
        g2.setFont(AwtFont.of(font));
    }

    @Override
    public void fillRect(int x, int y, int w, int h) {
        g2.fillRect(x, y, w, h);
    }

    @Override
    public void drawRect(int x, int y, int w, int h) {
        g2.drawRect(x, y, w, h);
    }

    @Override
    public void fillOval(int x, int y, int w, int h) {
        g2.fillOval(x, y, w, h);
    }

    @Override
    public void drawOval(int x, int y, int w, int h) {
        g2.drawOval(x, y, w, h);
    }

    @Override
    public void fillRoundRect(int x, int y, int w, int h, int arcW, int arcH) {
        g2.fillRoundRect(x, y, w, h, arcW, arcH);
    }

    @Override
    public void drawRoundRect(int x, int y, int w, int h, int arcW, int arcH) {
        g2.drawRoundRect(x, y, w, h, arcW, arcH);
    }

    @Override
    public void fillArc(int x, int y, int w, int h, int start, int extent) {
        g2.fillArc(x, y, w, h, start, extent);
    }

    @Override
    public void drawArc(int x, int y, int w, int h, int start, int extent) {
        g2.drawArc(x, y, w, h, start, extent);
    }

    @Override
    public void fillPie(double x, double y, double w, double h, double start, double extent) {
        g2.fill(new Arc2D.Double(x, y, w, h, start, extent, Arc2D.PIE));
    }

    @Override
    public void drawPie(double x, double y, double w, double h, double start, double extent) {
        g2.draw(new Arc2D.Double(x, y, w, h, start, extent, Arc2D.PIE));
    }

    @Override
    public void drawLine(int x1, int y1, int x2, int y2) {
        g2.drawLine(x1, y1, x2, y2);
    }

    @Override
    public void drawQuadCurve(double x0, double y0, double cx, double cy, double x1, double y1) {
        g2.draw(new QuadCurve2D.Double(x0, y0, cx, cy, x1, y1));
    }

    @Override
    public void fillPolygon(int[] xs, int[] ys, int n) {
        g2.fillPolygon(xs, ys, n);
    }

    @Override
    public void drawPolygon(int[] xs, int[] ys, int n) {
        g2.drawPolygon(xs, ys, n);
    }

    @Override
    public void drawPolyline(int[] xs, int[] ys, int n) {
        g2.drawPolyline(xs, ys, n);
    }

    @Override
    public void drawString(String text, int x, int y) {
        g2.drawString(text, x, y);
    }

    @Override
    public int stringWidth(String text) {
        return g2.getFontMetrics().stringWidth(text);
    }

    @Override
    public int stringWidth(TextStyle font, String text) {
        return g2.getFontMetrics(AwtFont.of(font)).stringWidth(text);
    }

    @Override
    public int ascent(TextStyle font) {
        return g2.getFontMetrics(AwtFont.of(font)).getAscent();
    }

    @Override
    public int descent(TextStyle font) {
        return g2.getFontMetrics(AwtFont.of(font)).getDescent();
    }

    @Override
    public void drawImage(Sprite sprite, int x, int y) {
        g2.drawImage((BufferedImage) sprite.platform, x, y, null);
    }

    @Override
    public void drawImage(Sprite sprite, int x, int y, int w, int h) {
        g2.drawImage((BufferedImage) sprite.platform, x, y, w, h, null);
    }

    @Override
    public void drawImage(Sprite sprite, int dx1, int dy1, int dx2, int dy2, int sx1, int sy1, int sx2, int sy2) {
        g2.drawImage((BufferedImage) sprite.platform, dx1, dy1, dx2, dy2, sx1, sy1, sx2, sy2, null);
    }
}
