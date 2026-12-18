package com.example.app.gdx;

import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.example.app.core.Pixels;

import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

/**
 * Big textures holding every picture the world draws (5.2.0): sprites, tiles and a white square for the shapes. Pictures
 * are added on first use, side by side on shelves, each uploaded once; drawing from one texture lets the batch draw a
 * whole frame in a few calls to the graphics card.
 */
final class GdxPages {
    static final int SIZE = 2048;
    private static final int PAD = 1;

    private final List<Texture> pages = new ArrayList<>();
    private Texture page;
    private int shelfX, shelfY, shelfH;
    /** A white texel: the shapes are drawn with it. */
    final Texture white;
    final float whiteU, whiteV;

    GdxPages() {
        Pixmap w = new Pixmap(4, 4, Pixmap.Format.RGBA8888);
        w.setColor(1, 1, 1, 1);
        w.fill();
        TextureRegion r = add(w);
        w.dispose();
        white = r.getTexture();
        whiteU = (r.getU() + r.getU2()) / 2;     // the middle of the white square, whichever way the region is flipped
        whiteV = (r.getV() + r.getV2()) / 2;
    }

    /** A rectangle of pixels (0xAARRGGBB) as a Pixmap; opaque: alpha 255 (5.2.1, the minimap's pictures). */
    static Pixmap pixmap(Pixels p, int x, int y, int w, int h, boolean opaque) {
        Pixmap pm = new Pixmap(w, h, Pixmap.Format.RGBA8888);
        ByteBuffer px = pm.getPixels();
        for (int row = y; row < y + h; row++) {
            for (int i = x + row * p.width, end = i + w; i < end; i++) {
                int c = p.rgb[i];
                px.put((byte) (c >>> 16)).put((byte) (c >>> 8)).put((byte) c).put(opaque ? (byte) 255 : (byte) (c >>> 24));
            }
        }
        px.flip();
        return pm;
    }

    /** A picture of the desktop's sprite makers, flipped for the view's downward y. */
    TextureRegion add(BufferedImage image) {
        int w = image.getWidth(), h = image.getHeight();
        int[] argb = image.getRGB(0, 0, w, h, null, 0, w);
        Pixmap pm = new Pixmap(w, h, Pixmap.Format.RGBA8888);
        ByteBuffer px = pm.getPixels();
        for (int c : argb) {
            px.put((byte) (c >>> 16)).put((byte) (c >>> 8)).put((byte) c).put((byte) (c >>> 24));
        }
        px.flip();
        TextureRegion r = add(pm);
        pm.dispose();
        return r;
    }

    TextureRegion add(Pixmap pm) {
        TextureRegion r = place(pm);
        r.flip(false, true);
        return r;
    }

    /** A picture placed in a page as it is, not flipped (5.2.1: the font's letters, which BitmapFont flips itself). */
    TextureRegion place(Pixmap pm) {
        int w = pm.getWidth(), h = pm.getHeight();
        if (w + PAD > SIZE || h + PAD > SIZE) {
            throw new IllegalArgumentException("picture too big for a page: " + w + "x" + h);
        }
        if (page != null && shelfX + w + PAD > SIZE) {
            shelfY += shelfH + PAD;
            shelfX = 0;
            shelfH = 0;
        }
        if (page == null || shelfY + h + PAD > SIZE) {
            page = new Texture(SIZE, SIZE, Pixmap.Format.RGBA8888);
            page.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
            pages.add(page);
            shelfX = 0;
            shelfY = 0;
            shelfH = 0;
        }
        page.draw(pm, shelfX, shelfY);
        TextureRegion r = new TextureRegion(page, shelfX, shelfY, w, h);
        shelfX += w + PAD;
        shelfH = Math.max(shelfH, h);
        return r;
    }

    int count() {
        return pages.size();
    }

    void dispose() {
        for (Texture t : pages) {
            t.dispose();
        }
        pages.clear();
    }
}
