package com.example.app.handler;

/**
 * A part of the game's picture enlarged under two fingers, to read its small letters on a phone. A point of the glass is told in the
 * picture's pixels as they lie when nothing is enlarged.
 */
public final class Lens {
    /** How many times at most: a small letter is then as high as a large title. */
    static final double MOST = 3;

    private final int width, height;
    private double zoom = 1, middleX, middleY;

    public Lens(int width, int height) {
        this.width = width;
        this.height = height;
        reset();
    }

    /** The whole picture again. */
    public void reset() {
        zoom = 1;
        middleX = width / 2.0;
        middleY = height / 2.0;
    }

    public double zoom() {
        return zoom;
    }

    /** The picture's pixel in the middle of the glass. */
    public double middleX() {
        return middleX;
    }

    public double middleY() {
        return middleY;
    }

    /** The picture's pixel under a point of the glass. */
    public int[] under(double x, double y) {
        return new int[]{(int) Math.round(middleX + (x - width / 2.0) / zoom), (int) Math.round(middleY + (y - height / 2.0) / zoom)};
    }

    /** Larger or smaller by that much, and what was under the first point goes under the second: two fingers carry the picture along. */
    void pinch(double factor, double fromX, double fromY, double toX, double toY) {
        double before = zoom;
        zoom = Math.max(1, Math.min(MOST, zoom * factor));
        middleX += (fromX - width / 2.0) / before - (toX - width / 2.0) / zoom;
        middleY += (fromY - height / 2.0) / before - (toY - height / 2.0) / zoom;
        keepInside();
    }

    /** The picture follows a finger that slid this far. */
    void slide(double dx, double dy) {
        middleX -= dx / zoom;
        middleY -= dy / zoom;
        keepInside();
    }

    private void keepInside() {
        double halfW = width / zoom / 2, halfH = height / zoom / 2;
        middleX = Math.max(halfW, Math.min(width - halfW, middleX));
        middleY = Math.max(halfH, Math.min(height - halfH, middleY));
    }
}
