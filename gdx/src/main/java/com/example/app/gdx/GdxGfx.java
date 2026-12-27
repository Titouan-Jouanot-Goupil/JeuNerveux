package com.example.app.gdx;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.PolygonSpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.EarClippingTriangulator;
import com.badlogic.gdx.utils.ShortArray;
import com.example.app.core.Art;
import com.example.app.core.Gfx;
import com.example.app.core.Lang;
import com.example.app.core.Pixels;
import com.example.app.core.Rgb;
import com.example.app.core.Sprite;
import com.example.app.core.TextStyle;
import com.example.app.tile.TileManager;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * The game's drawing calls on libGDX, with the meaning {@link Gfx} gives them, drawn with OpenGL in one batch. Shapes are
 * triangles textured with the white texel of the texture pages, so shapes, sprites and tiles share one texture and a frame
 * needs few draw calls; texts use the pixel font (GdxFonts). Coordinates are the game's view pixels, y downwards. Shapes are
 * not smoothed.
 */
final class GdxGfx implements Gfx {
    private final PolygonSpriteBatch batch;
    private final GdxPages pages;
    private final GdxArt art;
    private final GdxTiles tiles;
    private final GdxFonts fonts;
    private final GdxCoarse coarse;
    /** How many of the frame's pixels make one of the view. */
    private final int detail;

    // State, like Graphics2D's: colour or gradient, stroke, opacity, font
    private float cr = 1, cg = 1, cb = 1, ca = 1;
    private Radial radial;
    private Linear linear;
    private float alpha = 1;
    private Stroke stroke = Stroke.of(1, false);
    private TextStyle font = TextStyle.SMALL;
    // The clip: x, y, w, h in view pixels, null for none (a new array each time, so a kept one stays as it was)
    private int[] clip;

    // Geometry of the shape being drawn: x, y, colour, u, v per vertex
    private float[] v = new float[5 * 512];
    private short[] tri = new short[3 * 512];
    private int nv, nt;
    private final EarClippingTriangulator ear = new EarClippingTriangulator();
    private final float[] poly = new float[256];
    private final GlyphLayout layout = new GlyphLayout();

    GdxGfx(PolygonSpriteBatch batch, GdxPages pages, GdxArt art, GdxTiles tiles, GdxFonts fonts, GdxCoarse coarse, int detail) {
        this.batch = batch;
        this.pages = pages;
        this.art = art;
        this.tiles = tiles;
        this.fonts = fonts;
        this.coarse = coarse;
        this.detail = detail;
    }

    /** Back to the default state at the start of a frame (a new Graphics2D on the desktop). */
    void reset() {
        cr = cg = cb = ca = 1;
        radial = null;
        linear = null;
        alpha = 1;
        stroke = Stroke.of(1, false);
        font = TextStyle.SMALL;
        setClip(null);
    }

    @Override
    public Art art() {
        return art;
    }

    @Override
    public void drawTiles(TileManager tm, int camX, int camY, double time) {
        batch.setPackedColor(Color.WHITE_FLOAT_BITS);
        tiles.draw(batch, tm, camX, camY, time);
    }

    @Override
    public void drawCoarse(int camX, int camY, Land land) {
        coarse.draw(camX, camY, land);
    }

    @Override
    public Pixels overview(TileManager tm) {
        return tiles.overview(tm);
    }

    // ------------------------------------------------------------------ clip

    @Override
    public void clipRect(int x, int y, int w, int h) {
        setClip(clip == null ? new int[]{x, y, w, h} : intersect(clip, x, y, w, h));
    }

    @Override
    public Object getClip() {
        return clip;
    }

    @Override
    public void setClip(Object c) {
        batch.flush();
        clip = (int[]) c;
        scissor(clip);
    }

    private static int[] intersect(int[] r, int x, int y, int w, int h) {
        int x0 = Math.max(r[0], x), y0 = Math.max(r[1], y);
        int x1 = Math.min(r[0] + r[2], x + w), y1 = Math.min(r[1] + r[3], y + h);
        return new int[]{x0, y0, Math.max(0, x1 - x0), Math.max(0, y1 - y0)};
    }

    /**
     * OpenGL's scissor on this rectangle of the view (its y goes up), or off. The frame is drawn at the view's size, in the
     * window or in a frame buffer that is then scaled, so one pixel of the view is `detail` of the scissor's.
     */
    private void scissor(int[] r) {
        if (r == null) {
            Gdx.gl.glDisable(GL20.GL_SCISSOR_TEST);
            return;
        }
        Gdx.gl.glEnable(GL20.GL_SCISSOR_TEST);
        Gdx.gl.glScissor(r[0] * detail, (GdxView.HEIGHT - r[1] - r[3]) * detail, r[2] * detail, r[3] * detail);
    }

    // ------------------------------------------------------------------ state

    @Override
    public void setColor(Rgb c) {
        set(c.red(), c.green(), c.blue(), c.alpha());
    }

    @Override
    public void setColor(int r, int g, int b, int a) {
        set(r, g, b, a);
    }

    @Override
    public void setColor(int r, int g, int b) {
        set(r, g, b, 255);
    }

    private void set(int r, int g, int b, int a) {
        cr = r / 255f;
        cg = g / 255f;
        cb = b / 255f;
        ca = a / 255f;
        radial = null;
        linear = null;
    }

    /** A radial gradient (Java's RadialGradientPaint, no cycle: the last colour beyond the radius). */
    private record Radial(float cx, float cy, float radius, float[] fractions, Rgb[] colors) {
    }

    /** A linear gradient (Java's GradientPaint, no cycle: the end colours beyond its ends). */
    private record Linear(float x1, float y1, Rgb c1, float x2, float y2, Rgb c2) {
        /** The colour at (x, y), packed. */
        float at(float x, float y, float alpha) {
            float dx = x2 - x1, dy = y2 - y1, d = dx * dx + dy * dy;
            float t = d <= 0 ? 0 : Math.max(0, Math.min(1, ((x - x1) * dx + (y - y1) * dy) / d));
            return Color.toFloatBits((c1.red() + (c2.red() - c1.red()) * t) / 255f, (c1.green() + (c2.green() - c1.green()) * t) / 255f,
                    (c1.blue() + (c2.blue() - c1.blue()) * t) / 255f, (c1.alpha() + (c2.alpha() - c1.alpha()) * t) / 255f * alpha);
        }
    }

    /** A saved colour (getPaint). */
    private record Plain(float r, float g, float b, float a) {
    }

    @Override
    public void setRadial(float cx, float cy, float radius, float[] fractions, Rgb[] colors) {
        radial = new Radial(cx, cy, radius, fractions.clone(), colors.clone());
    }

    @Override
    public void setGradient(float x1, float y1, Rgb c1, float x2, float y2, Rgb c2) {
        radial = null;
        linear = new Linear(x1, y1, c1, x2, y2, c2);
    }

    @Override
    public Object getPaint() {
        return radial != null ? radial : linear != null ? linear : new Plain(cr, cg, cb, ca);
    }

    @Override
    public void setPaint(Object paint) {
        if (paint instanceof Radial r) {
            radial = r;
            linear = null;
        } else if (paint instanceof Linear l) {
            linear = l;
            radial = null;
        } else if (paint instanceof Plain p) {
            cr = p.r;
            cg = p.g;
            cb = p.b;
            ca = p.a;
            radial = null;
            linear = null;
        }
    }

    /** A line style: width, and round or square ends. */
    private record Stroke(float width, boolean round) {
        private static final Map<Float, Stroke> SQUARE = new HashMap<>(), ROUND = new HashMap<>();

        static Stroke of(float width, boolean round) {
            return (round ? ROUND : SQUARE).computeIfAbsent(width, w -> new Stroke(w, round));
        }
    }

    @Override
    public void setStroke(float width) {
        stroke = Stroke.of(width, false);
    }

    @Override
    public void setStrokeRound(float width) {
        stroke = Stroke.of(width, true);
    }

    @Override
    public Object getStroke() {
        return stroke;
    }

    @Override
    public void setStroke(Object s) {
        stroke = (Stroke) s;
    }

    @Override
    public void setAlpha(float a) {
        alpha = Math.max(0, Math.min(1, a));
    }

    @Override
    public Object getComposite() {
        return alpha;
    }

    @Override
    public void setComposite(Object composite) {
        alpha = (Float) composite;
    }

    @Override
    public void setFont(TextStyle f) {
        font = f;
    }

    // ------------------------------------------------------------------ geometry

    private float packed() {
        return Color.toFloatBits(cr, cg, cb, ca * alpha);
    }

    private float packed(Rgb c) {
        return Color.toFloatBits(c.red() / 255f, c.green() / 255f, c.blue() / 255f, c.alpha() / 255f * alpha);
    }

    private void begin() {
        nv = 0;
        nt = 0;
    }

    private int vertex(float x, float y, float color) {
        if (nv * 5 + 5 > v.length) {
            v = Arrays.copyOf(v, v.length * 2);
        }
        int i = nv * 5;
        v[i] = x;
        v[i + 1] = y;
        v[i + 2] = color;
        v[i + 3] = pages.whiteU;
        v[i + 4] = pages.whiteV;
        return nv++;
    }

    private void triangle(int a, int b, int c) {
        if (nt + 3 > tri.length) {
            tri = Arrays.copyOf(tri, tri.length * 2);
        }
        tri[nt++] = (short) a;
        tri[nt++] = (short) b;
        tri[nt++] = (short) c;
    }

    private void quad(float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3, float color) {
        int a = vertex(x0, y0, color), b = vertex(x1, y1, color), c = vertex(x2, y2, color), d = vertex(x3, y3, color);
        triangle(a, b, c);
        triangle(a, c, d);
    }

    private void flush() {
        if (nt > 0) {
            batch.draw(pages.white, v, 0, nv * 5, tri, 0, nt);
        }
        nv = 0;
        nt = 0;
    }

    /** A line from (ax, ay) to (bx, by), w wide, lengthened by ext at both ends. */
    private void segment(float ax, float ay, float bx, float by, float w, float ext, float color) {
        float dx = bx - ax, dy = by - ay, len = (float) Math.sqrt(dx * dx + dy * dy);
        if (len < 1e-4f) {
            float h = Math.max(w, 1) / 2;
            quad(ax - h, ay - h, ax + h, ay - h, ax + h, ay + h, ax - h, ay + h, color);
            return;
        }
        float ux = dx / len, uy = dy / len, nx = -uy * w / 2, ny = ux * w / 2;
        ax -= ux * ext;
        ay -= uy * ext;
        bx += ux * ext;
        by += uy * ext;
        quad(ax + nx, ay + ny, bx + nx, by + ny, bx - nx, by - ny, ax - nx, ay - ny, color);
    }

    /** The pen's offset: Java2D centres thin lines on pixel centres. */
    private float penOffset() {
        return Math.round(stroke.width) % 2 == 1 ? 0.5f : 0f;
    }

    /** Lines through the points (closed: back to the first), in the current stroke. */
    private void strokePath(float[] xy, int n, boolean closed) {
        float w = Math.max(1, stroke.width), ext = w / 2, o = penOffset(), color = packed();
        begin();
        int segs = closed ? n : n - 1;
        for (int i = 0; i < segs; i++) {
            int j = (i + 1) % n;
            segment(xy[i * 2] + o, xy[i * 2 + 1] + o, xy[j * 2] + o, xy[j * 2 + 1] + o, w, ext, color);
        }
        flush();
    }

    private int segments(float rx, float ry, double extentDeg) {
        double perimeter = Math.PI * (rx + ry) * Math.abs(extentDeg) / 360;
        return (int) Math.max(6, Math.min(96, Math.ceil(perimeter / 3)));
    }

    /** Points of the arc of the ellipse centred on (cx, cy), angles counter-clockwise from 3 o'clock (y down). */
    private float[] arcPoints(float cx, float cy, float rx, float ry, double startDeg, double extentDeg, int n) {
        float[] out = new float[(n + 1) * 2];
        for (int i = 0; i <= n; i++) {
            double a = Math.toRadians(startDeg + extentDeg * i / n);
            out[i * 2] = cx + (float) (Math.cos(a) * rx);
            out[i * 2 + 1] = cy - (float) (Math.sin(a) * ry);
        }
        return out;
    }

    /** A filled convex fan around (cx, cy) through the points; a radial gradient of two colours centred there shades it. */
    private void fan(float cx, float cy, float[] pts, int n, boolean closed) {
        float middle = packed(), edge = middle;
        if (radial != null) {
            middle = packed(radial.colors[0]);
            edge = packed(radial.colors[radial.colors.length - 1]);
        }
        begin();
        int c = vertex(cx, cy, middle);
        int first = nv;
        for (int i = 0; i < n; i++) {
            vertex(pts[i * 2], pts[i * 2 + 1], edge);
        }
        for (int i = 0; i < n - 1; i++) {
            triangle(c, first + i, first + i + 1);
        }
        if (closed) {
            triangle(c, first + n - 1, first);
        }
        flush();
    }

    // ------------------------------------------------------------------ shapes

    @Override
    public void fillRect(int x, int y, int w, int h) {
        if (w <= 0 || h <= 0) {
            return;
        }
        if (radial != null) {
            fillRadial(x, y, w, h);
            return;
        }
        begin();
        if (linear != null) {
            Linear l = linear;
            int a = vertex(x, y, l.at(x, y, alpha)), b = vertex(x + w, y, l.at(x + w, y, alpha));
            int c = vertex(x + w, y + h, l.at(x + w, y + h, alpha)), d = vertex(x, y + h, l.at(x, y + h, alpha));
            triangle(a, b, c);
            triangle(a, c, d);
        } else {
            quad(x, y, x + w, y, x + w, y + h, x, y + h, packed());
        }
        flush();
    }

    /** The night's light: rings of the gradient's colours around its centre, the last colour out to the rectangle. */
    private void fillRadial(int x, int y, int w, int h) {
        Radial r = radial;
        int n = 72;
        float[] f = r.fractions;
        float[] colors = new float[f.length];
        for (int i = 0; i < f.length; i++) {
            colors[i] = packed(r.colors[i]);
        }
        // Beyond the radius: as far as the rectangle's farthest corner, clipped to the rectangle
        float far = 0;
        for (int[] p : new int[][]{{x, y}, {x + w, y}, {x, y + h}, {x + w, y + h}}) {
            far = Math.max(far, (float) Math.hypot(p[0] - r.cx, p[1] - r.cy));
        }
        boolean cut = x > 0 || y > 0 || x + w < GdxView.WIDTH || y + h < GdxView.HEIGHT;
        if (cut) {
            batch.flush();
            scissor(clip == null ? new int[]{x, y, w, h} : intersect(clip, x, y, w, h));
        }
        begin();
        int center = vertex(r.cx, r.cy, colors[0]);
        int prev = -1;     // first vertex of the previous ring
        for (int k = 0; k <= f.length; k++) {
            float rad = k < f.length ? r.radius * f[k] : Math.max(far + 2, r.radius + 2);
            float color = colors[Math.min(k, f.length - 1)];
            if (rad <= 0) {
                continue;
            }
            int ring = nv;
            for (int i = 0; i < n; i++) {
                double a = Math.PI * 2 * i / n;
                vertex(r.cx + (float) Math.cos(a) * rad, r.cy + (float) Math.sin(a) * rad, color);
            }
            for (int i = 0; i < n; i++) {
                int j = (i + 1) % n;
                if (prev < 0) {
                    triangle(center, ring + i, ring + j);
                } else {
                    triangle(prev + i, ring + i, ring + j);
                    triangle(prev + i, ring + j, prev + j);
                }
            }
            prev = ring;
        }
        flush();
        if (cut) {
            batch.flush();
            scissor(clip);
        }
    }

    @Override
    public void drawRect(int x, int y, int w, int h) {
        float[] p = {x, y, x + w, y, x + w, y + h, x, y + h};
        strokePath(p, 4, true);
    }

    @Override
    public void fillOval(int x, int y, int w, int h) {
        if (w <= 0 || h <= 0) {
            return;
        }
        float rx = w / 2f, ry = h / 2f;
        int n = segments(rx, ry, 360);
        fan(x + rx, y + ry, arcPoints(x + rx, y + ry, rx, ry, 0, 360, n), n, true);
    }

    @Override
    public void drawOval(int x, int y, int w, int h) {
        float rx = w / 2f, ry = h / 2f;
        int n = segments(rx, ry, 360);
        ring(x + rx + penOffset(), y + ry + penOffset(), rx, ry, 0, 360, n);
    }

    /** The outline of an arc of an ellipse, as thick as the stroke, centred on the curve. */
    private void ring(float cx, float cy, float rx, float ry, double start, double extent, int n) {
        float w = Math.max(1, stroke.width), h = w / 2, color = packed();
        float[] in = arcPoints(cx, cy, Math.max(0, rx - h), Math.max(0, ry - h), start, extent, n);
        float[] out = arcPoints(cx, cy, rx + h, ry + h, start, extent, n);
        begin();
        for (int i = 0; i < n; i++) {
            quad(in[i * 2], in[i * 2 + 1], out[i * 2], out[i * 2 + 1], out[i * 2 + 2], out[i * 2 + 3], in[i * 2 + 2], in[i * 2 + 3], color);
        }
        flush();
    }

    /** Corner points of a rounded rectangle (Java's arcs: an ellipse arcW x arcH in each corner). */
    private float[] roundRectPoints(float x, float y, float w, float h, float arcW, float arcH) {
        float rx = Math.min(arcW, w) / 2, ry = Math.min(arcH, h) / 2;
        int q = Math.max(2, segments(rx, ry, 90));
        float[] out = new float[(q + 1) * 4 * 2];
        float[][] centers = {{x + w - rx, y + ry}, {x + rx, y + ry}, {x + rx, y + h - ry}, {x + w - rx, y + h - ry}};
        int k = 0;
        for (int c = 0; c < 4; c++) {
            float[] arc = arcPoints(centers[c][0], centers[c][1], rx, ry, c * 90, 90, q);
            System.arraycopy(arc, 0, out, k, arc.length);
            k += arc.length;
        }
        return out;
    }

    @Override
    public void fillRoundRect(int x, int y, int w, int h, int arcW, int arcH) {
        if (w <= 0 || h <= 0) {
            return;
        }
        float[] p = roundRectPoints(x, y, w, h, arcW, arcH);
        fan(x + w / 2f, y + h / 2f, p, p.length / 2, true);
    }

    @Override
    public void drawRoundRect(int x, int y, int w, int h, int arcW, int arcH) {
        float[] p = roundRectPoints(x, y, w, h, arcW, arcH);
        strokePath(p, p.length / 2, true);
    }

    @Override
    public void fillArc(int x, int y, int w, int h, int start, int extent) {
        fillPie(x, y, w, h, start, extent);
    }

    @Override
    public void drawArc(int x, int y, int w, int h, int start, int extent) {
        float rx = w / 2f, ry = h / 2f;
        int n = segments(rx, ry, extent);
        ring(x + rx + penOffset(), y + ry + penOffset(), rx, ry, start, extent, n);
    }

    @Override
    public void fillPie(double x, double y, double w, double h, double start, double extent) {
        if (w <= 0 || h <= 0 || extent == 0) {
            return;
        }
        float rx = (float) w / 2, ry = (float) h / 2, cx = (float) x + rx, cy = (float) y + ry;
        int n = segments(rx, ry, extent);
        fan(cx, cy, arcPoints(cx, cy, rx, ry, start, extent, n), n + 1, Math.abs(extent) >= 360);
    }

    @Override
    public void drawPie(double x, double y, double w, double h, double start, double extent) {
        float rx = (float) w / 2, ry = (float) h / 2, cx = (float) x + rx, cy = (float) y + ry;
        int n = segments(rx, ry, extent);
        float[] arc = arcPoints(cx, cy, rx, ry, start, extent, n);
        float[] p = new float[arc.length + 2];
        p[0] = cx;
        p[1] = cy;
        System.arraycopy(arc, 0, p, 2, arc.length);
        strokePath(p, p.length / 2, true);
    }

    @Override
    public void drawLine(int x1, int y1, int x2, int y2) {
        float w = Math.max(1, stroke.width), o = penOffset();
        begin();
        segment(x1 + o, y1 + o, x2 + o, y2 + o, w, w / 2, packed());
        flush();
    }

    @Override
    public void drawQuadCurve(double x0, double y0, double cx, double cy, double x1, double y1) {
        int n = 16;
        float[] p = new float[(n + 1) * 2];
        for (int i = 0; i <= n; i++) {
            double t = i / (double) n, u = 1 - t;
            p[i * 2] = (float) (u * u * x0 + 2 * u * t * cx + t * t * x1);
            p[i * 2 + 1] = (float) (u * u * y0 + 2 * u * t * cy + t * t * y1);
        }
        strokePath(p, n + 1, false);
    }

    @Override
    public void fillPolygon(int[] xs, int[] ys, int n) {
        if (n < 3) {
            return;
        }
        float color = packed();
        begin();
        if (n == 3) {
            triangle(vertex(xs[0], ys[0], color), vertex(xs[1], ys[1], color), vertex(xs[2], ys[2], color));
        } else {
            float[] p = n * 2 <= poly.length ? poly : new float[n * 2];
            for (int i = 0; i < n; i++) {
                p[i * 2] = xs[i];
                p[i * 2 + 1] = ys[i];
                vertex(xs[i], ys[i], color);
            }
            ShortArray t = ear.computeTriangles(p, 0, n * 2);
            for (int i = 0; i + 2 < t.size; i += 3) {
                triangle(t.get(i), t.get(i + 1), t.get(i + 2));
            }
        }
        flush();
    }

    @Override
    public void drawPolygon(int[] xs, int[] ys, int n) {
        strokePath(toXY(xs, ys, n), n, true);
    }

    @Override
    public void drawPolyline(int[] xs, int[] ys, int n) {
        strokePath(toXY(xs, ys, n), n, false);
    }

    private static float[] toXY(int[] xs, int[] ys, int n) {
        float[] p = new float[n * 2];
        for (int i = 0; i < n; i++) {
            p[i * 2] = xs[i];
            p[i * 2 + 1] = ys[i];
        }
        return p;
    }

    // ------------------------------------------------------------------ text and sprites

    /** As the player reads it; the font has no picture of the space that keeps two words together. */
    private static String told(String text) {
        return Lang.tell(text).replace('\u00A0', ' ');
    }

    @Override
    public void drawString(String text, int x, int y) {
        BitmapFont f = fonts.of(font);
        f.setColor(cr, cg, cb, ca * alpha);
        f.draw(batch, told(text), x, y - fonts.ascent(font));
    }

    @Override
    public int stringWidth(String text) {
        layout.setText(fonts.of(font), told(text));
        return Math.round(layout.width);
    }

    @Override
    public int stringWidth(TextStyle f, String text) {
        layout.setText(fonts.of(f), told(text));
        return Math.round(layout.width);
    }

    @Override
    public int ascent(TextStyle f) {
        return Math.round(fonts.ascent(f));
    }

    @Override
    public int descent(TextStyle f) {
        return Math.round(fonts.descent(f));
    }

    @Override
    public void drawImage(Sprite sprite, int x, int y) {
        batch.setPackedColor(Color.toFloatBits(1f, 1f, 1f, alpha));
        batch.draw((TextureRegion) sprite.platform, x, y, sprite.getWidth(), sprite.getHeight());
    }

    @Override
    public void drawImage(Sprite sprite, int x, int y, int w, int h) {
        batch.setPackedColor(Color.toFloatBits(1f, 1f, 1f, alpha));
        batch.draw((TextureRegion) sprite.platform, x, y, w, h);
    }

    @Override
    public void drawImage(Sprite sprite, int dx1, int dy1, int dx2, int dy2, int sx1, int sy1, int sx2, int sy2) {
        TextureRegion r = (TextureRegion) sprite.platform;
        // The region is flipped for the downward y: getV2 is the picture's top, getV its bottom
        float u = r.getU(), du = (r.getU2() - u) / sprite.getWidth(), top = r.getV2(), dv = (r.getV() - top) / sprite.getHeight();
        batch.setPackedColor(Color.toFloatBits(1f, 1f, 1f, alpha));
        batch.draw(r.getTexture(), dx1, dy1, dx2 - dx1, dy2 - dy1, u + sx1 * du, top + sy1 * dv, u + sx2 * du, top + sy2 * dv);
    }
}
