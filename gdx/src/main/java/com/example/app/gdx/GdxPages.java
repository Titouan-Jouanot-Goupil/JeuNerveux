package com.example.app.gdx;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.GLOnlyTextureData;
import com.badlogic.gdx.graphics.glutils.PixmapTextureData;
import com.badlogic.gdx.utils.BufferUtils;
import com.example.app.core.Pixels;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.List;

/**
 * Big textures holding every picture the world draws: sprites, tiles and a white square for the shapes. Pictures are added on
 * first use, side by side on shelves, each uploaded once; drawing from one texture lets the batch draw a whole frame in a few
 * calls to the graphics card.
 */
final class GdxPages {
    /** Room for the movements of some thirty species at once: creatures of two pages in turn would cost a call each. */
    private static final int WANTED = 4096;
    /** Around each picture its own edges once more: a card that finds a place less exactly shows their colour, not a dark line. */
    private static final int EDGE = 1;

    /** The side of a page, smaller on an old graphics card. */
    private final int size;
    private final List<Texture> pages = new ArrayList<>();
    private Texture page;
    private int shelfX, shelfY, shelfH;
    /** A white texel: the shapes are drawn with it. */
    final Texture white;
    final float whiteU, whiteV;

    /** libGDX makes its pictures again when a phone took them all from the graphics card: this one only tells it. */
    private final class Watch extends Texture {
        private Watch() {
            super(new PixmapTextureData(new Pixmap(1, 1, Pixmap.Format.RGBA8888), null, false, true, true));
        }

        @Override
        protected void reload() {
            lost = true;
        }
    }

    private boolean lost;
    private final Watch watch = new Watch();

    GdxPages() {
        IntBuffer most = BufferUtils.newIntBuffer(16);
        Gdx.gl.glGetIntegerv(GL20.GL_MAX_TEXTURE_SIZE, most);
        size = Math.min(WANTED, most.get(0));
        Pixmap w = new Pixmap(4, 4, Pixmap.Format.RGBA8888);
        w.setColor(1, 1, 1, 1);
        w.fill();
        TextureRegion r = add(w);
        w.dispose();
        white = r.getTexture();
        whiteU = (r.getU() + r.getU2()) / 2;     // the middle of the white square, whichever way the region is flipped
        whiteV = (r.getV() + r.getV2()) / 2;
    }

    /** A rectangle of pixels (0xAARRGGBB) as a Pixmap; opaque: alpha 255 (the minimap's pictures). */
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

    /** A picture placed in a page, flipped for the view's downward y. */
    TextureRegion add(Pixmap pm) {
        TextureRegion r = place(pm);
        r.flip(false, true);
        return r;
    }

    /** A picture placed in a page as it is, not flipped (the font's letters, which BitmapFont flips itself). */
    TextureRegion place(Pixmap pm) {
        int w = pm.getWidth(), h = pm.getHeight(), wide = w + 2 * EDGE, high = h + 2 * EDGE;
        if (wide > size || high > size) {
            throw new IllegalArgumentException("picture too big for a page: " + w + "x" + h);
        }
        if (page != null && shelfX + wide > size) {
            shelfY += shelfH;
            shelfX = 0;
            shelfH = 0;
        }
        if (page == null || shelfY + high > size) {
            page = blank(size);
            page.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
            pages.add(page);
            shelfX = 0;
            shelfY = 0;
            shelfH = 0;
        }
        Pixmap all = withEdges(pm);
        page.draw(all, shelfX, shelfY);
        all.dispose();
        TextureRegion r = new TextureRegion(page, shelfX + EDGE, shelfY + EDGE, w, h);
        shelfX += wide;
        shelfH = Math.max(shelfH, high);
        return r;
    }

    private static Pixmap withEdges(Pixmap pm) {
        int w = pm.getWidth(), h = pm.getHeight();
        Pixmap all = new Pixmap(w + 2, h + 2, pm.getFormat());
        all.setBlending(Pixmap.Blending.None);
        all.drawPixmap(pm, 1, 1);
        all.drawPixmap(pm, 0, 1, 0, 0, 1, h);
        all.drawPixmap(pm, w + 1, 1, w - 1, 0, 1, h);
        all.drawPixmap(all, 0, 0, 0, 1, w + 2, 1);
        all.drawPixmap(all, 0, h + 1, 0, h, w + 2, 1);
        return all;
    }

    /** An empty page made by the graphics card alone: sent from the game's memory, its 64 MB held up a picture in the middle of a run. */
    static Texture blank(int size) {
        Texture made = new Texture(new GLOnlyTextureData(size, size, 0, GL20.GL_RGBA, GL20.GL_RGBA, GL20.GL_UNSIGNED_BYTE));
        IntBuffer shown = BufferUtils.newIntBuffer(16);
        Gdx.gl.glGetIntegerv(GL20.GL_FRAMEBUFFER_BINDING, shown);
        boolean clipped = Gdx.gl.glIsEnabled(GL20.GL_SCISSOR_TEST);
        int target = Gdx.gl.glGenFramebuffer();
        Gdx.gl.glBindFramebuffer(GL20.GL_FRAMEBUFFER, target);
        Gdx.gl.glFramebufferTexture2D(GL20.GL_FRAMEBUFFER, GL20.GL_COLOR_ATTACHMENT0, GL20.GL_TEXTURE_2D, made.getTextureObjectHandle(), 0);
        Gdx.gl.glDisable(GL20.GL_SCISSOR_TEST);
        Gdx.gl.glClearColor(0, 0, 0, 0);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        if (clipped) {
            Gdx.gl.glEnable(GL20.GL_SCISSOR_TEST);
        }
        Gdx.gl.glBindFramebuffer(GL20.GL_FRAMEBUFFER, shown.get(0));
        Gdx.gl.glDeleteFramebuffer(target);
        return made;
    }

    /** The graphics card holds them no more: a phone took them back while the game was out of sight. */
    boolean lost() {
        return lost;
    }

    int count() {
        return pages.size();
    }

    void dispose() {
        for (Texture t : pages) {
            t.dispose();
        }
        pages.clear();
        watch.dispose();
    }
}
