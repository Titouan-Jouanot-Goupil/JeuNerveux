package com.example.app.gdx;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;

/**
 * A picture the graphics card draws on, to be drawn in turn. A phone may take it back while the game is out of sight; libGDX then fails to
 * make it again, in the middle of its own work, which closed the game as its player came back. So libGDX is not told of it: the game makes
 * it again itself, with all its pictures ({@link GdxPages#lost}).
 */
final class GdxFrame extends FrameBuffer {

    GdxFrame(int wide, int high) {
        super(Pixmap.Format.RGB888, wide, high, false);
        buffers.get(Gdx.app).removeValue(this, true);
    }
}
