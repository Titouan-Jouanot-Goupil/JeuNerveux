package com.example.app.core;

/**
 * A picture made by the platform for the world to draw (5.1.0, phone port step 2, FEATURE-PHONE.md): its size, and the
 * platform's own image in {@link #platform} (the desktop's Swing build: a {@code BufferedImage}; libGDX: a texture region).
 */
public final class Sprite {
    private final int width, height;
    /** The platform's image. */
    public final Object platform;

    public Sprite(int width, int height, Object platform) {
        this.width = width;
        this.height = height;
        this.platform = platform;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }
}
