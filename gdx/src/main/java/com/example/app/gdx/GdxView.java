package com.example.app.gdx;

import com.badlogic.gdx.Gdx;
import com.example.app.handler.Lens;

/**
 * Where the game's picture lies in the window: as large as it fits, centred, with black bars. A touch screen keeps room beside it for the
 * fingers, and enlarges a part of it to read small letters.
 */
final class GdxView {
    static final int TILE = 48, WIDTH = TILE * 16, HEIGHT = TILE * 12;

    /** The room kept free on each side, in the picture's pixels. */
    private final int beside;
    /** The part of it enlarged. */
    final Lens lens = new Lens(WIDTH, HEIGHT);

    GdxView(int beside) {
        this.beside = beside;
    }

    /** The picture placed in a window of this size, in any unit: its size there and its top left corner. */
    record Place(double scale, int width, int height, double left, double top) {
        /** The picture's pixel under a point of the window. */
        int[] at(double x, double y) {
            return new int[]{(int) Math.round((x - left) / scale), (int) Math.round((y - top) / scale)};
        }
    }

    Place place(int w, int h) {
        double k = whole(w, h) * lens.zoom();
        int dw = (int) Math.round(WIDTH * k), dh = (int) Math.round(HEIGHT * k);
        return new Place(k, dw, dh, w / 2.0 - dw * lens.middleX() / WIDTH, h / 2.0 - dh * lens.middleY() / HEIGHT);
    }

    /** The picture as it lies when nothing is enlarged. */
    Place unzoomed(int w, int h) {
        double k = whole(w, h);
        return new Place(k, (int) Math.round(WIDTH * k), (int) Math.round(HEIGHT * k), (w - WIDTH * k) / 2, (h - HEIGHT * k) / 2);
    }

    private double whole(int w, int h) {
        return Math.min(w / (WIDTH + 2.0 * beside), h / (double) HEIGHT);
    }

    /** The picture's pixel under a point of the window, in the window's own units (as a mouse or a finger gives them). */
    int[] at(int x, int y) {
        return place(Math.max(1, Gdx.graphics.getWidth()), Math.max(1, Gdx.graphics.getHeight())).at(x, y);
    }
}
