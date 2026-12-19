package com.example.app.gdx;

import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.example.app.core.Pixels;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * The rules' PNG files on libGDX (5.2.4, in place of the desktop's ImageIO): the world picture the world is built from,
 * the world's overview for the minimap. Colours as Java's getRGB gives them (0xAARRGGBB; a picture without alpha is
 * opaque); written without alpha, as the desktop writes them. A command without the game's window (WorldBuilder from the
 * game's jar, the world map editor's check: core.Pixels.png) loads libGDX's natives first (5.4.0).
 */
final class GdxPng implements Pixels.Png {
    @Override
    public Pixels read(byte[] png) throws IOException {
        if (!com.badlogic.gdx.utils.GdxNativesLoader.disableNativesLoading) {
            com.badlogic.gdx.utils.GdxNativesLoader.load();     // once; the game's window has loaded them already
        }
        Pixmap pm;
        try {
            pm = new Pixmap(png, 0, png.length);
        } catch (RuntimeException e) {
            throw new IOException("Not a picture libGDX can read", e);
        }
        try {
            int w = pm.getWidth(), h = pm.getHeight();
            int[] rgb = new int[w * h];
            ByteBuffer px = pm.getPixels();
            px.position(0);
            Pixmap.Format f = pm.getFormat();
            for (int i = 0; i < rgb.length; i++) {
                int r, g, b, a = 255;
                switch (f) {
                    case RGBA8888 -> {
                        r = px.get() & 255;
                        g = px.get() & 255;
                        b = px.get() & 255;
                        a = px.get() & 255;
                    }
                    case RGB888 -> {
                        r = px.get() & 255;
                        g = px.get() & 255;
                        b = px.get() & 255;
                    }
                    case LuminanceAlpha -> {
                        r = g = b = px.get() & 255;
                        a = px.get() & 255;
                    }
                    case Alpha, Intensity -> r = g = b = px.get() & 255;     // one channel: a grey picture
                    default -> throw new IOException("PNG pixel format not read: " + f);
                }
                rgb[i] = a << 24 | r << 16 | g << 8 | b;
            }
            return new Pixels(w, h, rgb);
        } finally {
            pm.dispose();
        }
    }

    @Override
    public void write(Pixels picture, Path file) throws IOException {
        Pixmap pm = new Pixmap(picture.width, picture.height, Pixmap.Format.RGB888);
        ByteBuffer px = pm.getPixels();
        for (int c : picture.rgb) {
            px.put((byte) (c >>> 16)).put((byte) (c >>> 8)).put((byte) c);
        }
        px.flip();
        PixmapIO.PNG png = new PixmapIO.PNG();
        try (OutputStream out = Files.newOutputStream(file)) {
            png.setFlipY(false);
            png.write(out, pm);
        } finally {
            png.dispose();
            pm.dispose();
        }
    }
}
