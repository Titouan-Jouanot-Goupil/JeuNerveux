package com.example.app.core;

/**
 * A picture made by the platform for the world to draw: its size, and the platform's own image in {@link #platform} (libGDX: a
 * texture region; the sprite tools: a {@code BufferedImage}).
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
