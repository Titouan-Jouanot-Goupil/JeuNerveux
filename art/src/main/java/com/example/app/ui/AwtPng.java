package com.example.app.ui;

import com.example.app.core.Pixels;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Path;

/** The desktop's PNG files for the rules (5.0.x, phone port step 1f): ImageIO, as the world builder used it before. */
public final class AwtPng implements Pixels.Png {
    @Override
    public Pixels read(byte[] png) throws IOException {
        BufferedImage img = ImageIO.read(new ByteArrayInputStream(png));
        if (img == null) {
            throw new IOException("Not a picture ImageIO can read");
        }
        return of(img);
    }

    @Override
    public void write(Pixels picture, Path file) throws IOException {
        ImageIO.write(image(picture), "png", file.toFile());
    }

    /** A Swing picture's colours (as its getRGB gives them). */
    public static Pixels of(BufferedImage img) {
        int w = img.getWidth(), h = img.getHeight();
        return new Pixels(w, h, img.getRGB(0, 0, w, h, null, 0, w));
    }

    /** A Swing picture (red, green and blue) of the rules' pixels. */
    public static BufferedImage image(Pixels picture) {
        BufferedImage img = new BufferedImage(picture.width, picture.height, BufferedImage.TYPE_INT_RGB);
        img.setRGB(0, 0, picture.width, picture.height, picture.rgb, 0, picture.width);
        return img;
    }
}
