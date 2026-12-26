package com.example.app.gdx;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.PolygonSpriteBatch;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.math.Matrix4;
import com.example.app.core.Gfx;

/** The land drawn at half the size, then enlarged: a quarter of the pixels to paint (the graphics options, for a slow computer). */
final class GdxCoarse {
    /** The land drawn, one dot of two pixels more than the view on each side: the view may start in the middle of a dot. */
    private static final int WIDE = GdxView.WIDTH + 2, HIGH = GdxView.HEIGHT + 2;

    private final Matrix4 before = new Matrix4(), whole = new Matrix4().setToOrtho(0, WIDE, HIGH, 0, 0, 1);
    private final PolygonSpriteBatch batch;
    /** Draws on the frame again: the window, or the frame buffer that is then scaled. */
    private final Runnable backToFrame;
    /** Made the first time: most computers never need it. */
    private FrameBuffer small;

    GdxCoarse(PolygonSpriteBatch batch, Runnable backToFrame) {
        this.batch = batch;
        this.backToFrame = backToFrame;
    }

    /**
     * The land always falls on whole dots of the small picture, so that it keeps its look as the view moves; the picture is then laid to
     * the pixel, so that it goes by as evenly as a fine one.
     */
    void draw(int camX, int camY, Gfx.Land land) {
        batch.flush();
        if (small == null) {
            small = new FrameBuffer(Pixmap.Format.RGB888, WIDE / 2, HIGH / 2, false);
            small.getColorBufferTexture().setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        }
        small.begin();
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        before.set(batch.getProjectionMatrix());
        batch.setProjectionMatrix(whole);
        land.draw(camX & ~1, camY & ~1);
        batch.setProjectionMatrix(before);
        backToFrame.run();
        batch.disableBlending();
        batch.setPackedColor(Color.WHITE_FLOAT_BITS);
        // The frame buffer's first row is its bottom, the view's y goes down
        batch.draw(small.getColorBufferTexture(), -(camX & 1), -(camY & 1), WIDE, HIGH, 0, 1, 1, 0);
        batch.enableBlending();
    }

    void dispose() {
        if (small != null) {
            small.dispose();
        }
    }
}
