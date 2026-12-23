package com.example.app.core;

import com.example.app.tile.TileManager;

/**
 * Where the world, the HUD and the menus are drawn: the drawing calls their renderers make, free of any drawing library, so the
 * same renderers draw on every platform (the desktop: libGDX, gdx.GdxGfx). Names and meanings follow Java2D's {@code
 * Graphics2D}: integer pixels, a current colour, stroke, composite and font that stay set until changed. Every coordinate is in
 * screen pixels of the game's view (768 x 576).
 */
public interface Gfx {

    /** The platform's sprites. */
    Art art();

    /** The world's tiles seen from the camera at (camX, camY) (each platform has its own tile drawing). */
    void drawTiles(TileManager tiles, int camX, int camY, double time);

    /** The land seen from a corner of the world. */
    interface Land {
        void draw(int camX, int camY);
    }

    /**
     * Draws the land seen from (camX, camY) at half the size, then enlarged over the whole view: a quarter of the pixels to paint, for a
     * slow computer. It sets no clip.
     */
    void drawCoarse(int camX, int camY, Land land);

    /**
     * The map seen from above for the minimap: one pixel a tile, or a pixel every {@code overviewScale} tiles in a streamed
     * world (its overview picture); colours as 0xRRGGBB, opaque. Null when that picture cannot be read.
     */
    Pixels overview(TileManager tiles);

    // ------------------------------------------------------------------ clip

    /** Draw only inside this rectangle and the current clip ({@code Graphics.clipRect}). */
    void clipRect(int x, int y, int w, int h);

    /** The current clip, to put back with {@link #setClip(Object)}. */
    Object getClip();

    void setClip(Object clip);

    // ------------------------------------------------------------------ state

    /** The colour of the next shapes and texts (also ends a gradient). */
    void setColor(Rgb c);

    /** The colour of the next shapes and texts; components 0-255, like {@code new Color(r, g, b, a)}. */
    void setColor(int r, int g, int b, int a);

    /** An opaque colour, like {@code new Color(r, g, b)}. */
    void setColor(int r, int g, int b);

    /** A radial gradient for the next fills, like {@code new RadialGradientPaint(cx, cy, radius, fractions, colors)}. */
    void setRadial(float cx, float cy, float radius, float[] fractions, Rgb[] colors);

    /** A linear gradient from (x1, y1) in c1 to (x2, y2) in c2, the end colours beyond (the screens' backgrounds). */
    void setGradient(float x1, float y1, Rgb c1, float x2, float y2, Rgb c2);

    /** The current colour or gradient, to put back with {@link #setPaint(Object)}. */
    Object getPaint();

    void setPaint(Object paint);

    /** Lines this wide, square ends and mitred corners ({@code new BasicStroke(width)}). */
    void setStroke(float width);

    /** Lines this wide, round ends and corners ({@code new BasicStroke(width, CAP_ROUND, JOIN_ROUND)}). */
    void setStrokeRound(float width);

    /** The current stroke, to put back with {@link #setStroke(Object)}. */
    Object getStroke();

    void setStroke(Object stroke);

    /** See-through drawing: every next shape, text and sprite at this opacity (0-1) over what is drawn. */
    void setAlpha(float alpha);

    /** The current composite, to put back with {@link #setComposite(Object)}. */
    Object getComposite();

    void setComposite(Object composite);

    void setFont(TextStyle font);

    // ------------------------------------------------------------------ shapes

    void fillRect(int x, int y, int w, int h);

    void drawRect(int x, int y, int w, int h);

    void fillOval(int x, int y, int w, int h);

    void drawOval(int x, int y, int w, int h);

    void fillRoundRect(int x, int y, int w, int h, int arcW, int arcH);

    void drawRoundRect(int x, int y, int w, int h, int arcW, int arcH);

    /** A pie slice of the oval in (x, y, w, h), angles in degrees, counter-clockwise from 3 o'clock. */
    void fillArc(int x, int y, int w, int h, int start, int extent);

    void drawArc(int x, int y, int w, int h, int start, int extent);

    /** Like {@link #fillArc} with fractional pixels ({@code fill(new Arc2D.Double(..., Arc2D.PIE))}). */
    void fillPie(double x, double y, double w, double h, double start, double extent);

    void drawPie(double x, double y, double w, double h, double start, double extent);

    void drawLine(int x1, int y1, int x2, int y2);

    /** A quadratic curve from (x0, y0) to (x1, y1) pulled towards (cx, cy). */
    void drawQuadCurve(double x0, double y0, double cx, double cy, double x1, double y1);

    void fillPolygon(int[] xs, int[] ys, int n);

    void drawPolygon(int[] xs, int[] ys, int n);

    void drawPolyline(int[] xs, int[] ys, int n);

    // ------------------------------------------------------------------ text and sprites

    /** Text with its baseline at y. */
    void drawString(String text, int x, int y);

    /** Width in pixels of the text in the current font. */
    int stringWidth(String text);

    /** Width in pixels of the text in this font; the current font stays. */
    int stringWidth(TextStyle font, String text);

    /** Height of the font's letters above the baseline, and of its tails below ({@code FontMetrics} ascent, descent). */
    int ascent(TextStyle font);

    int descent(TextStyle font);

    /** The sprite with its top left corner at (x, y). */
    void drawImage(Sprite sprite, int x, int y);

    /** The sprite scaled into (x, y, w, h). */
    void drawImage(Sprite sprite, int x, int y, int w, int h);

    /** Its rectangle (sx1, sy1)-(sx2, sy2) scaled into (dx1, dy1)-(dx2, dy2), like {@code Graphics.drawImage}'s. */
    void drawImage(Sprite sprite, int dx1, int dy1, int dx2, int dy2, int sx1, int sy1, int sx2, int sy2);
}
