package com.example.app.gdx;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.PolygonSpriteBatch;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;

/** What is drawn at half the size, then enlarged: a quarter of the pixels to paint (the graphics options, for a slow computer). */
final class GdxCoarse {
    private final PolygonSpriteBatch batch;
    /** Draws on the frame again: the window, or the frame buffer that is then scaled. */
    private final Runnable backToFrame;
    /** Made the first time: most computers never need it. */
    private FrameBuffer small;

    GdxCoarse(PolygonSpriteBatch batch, Runnable backToFrame) {
        this.batch = batch;
        this.backToFrame = backToFrame;
    }

    /** The batch keeps the view's coordinates: only the picture under it is smaller. */
    void draw(Runnable picture) {
        batch.flush();
        if (small == null) {
            small = new FrameBuffer(Pixmap.Format.RGB888, GdxGame.WIDTH / 2, GdxGame.HEIGHT / 2, false);
            small.getColorBufferTexture().setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        }
        small.begin();
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        picture.run();
        batch.flush();
        backToFrame.run();
        batch.disableBlending();
        batch.setPackedColor(Color.WHITE_FLOAT_BITS);
        // The frame buffer's first row is its bottom, the view's y goes down
        batch.draw(small.getColorBufferTexture(), 0, 0, GdxGame.WIDTH, GdxGame.HEIGHT, 0, 1, 1, 0);
        batch.enableBlending();
    }

    void dispose() {
        if (small != null) {
            small.dispose();
        }
    }
}
