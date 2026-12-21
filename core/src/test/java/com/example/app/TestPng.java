package com.example.app;

import com.example.app.core.Pixels;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Path;

/** PNG files for the tests (ImageIO): the game's own reader is libGDX's, which needs its native library. */
final class TestPng implements Pixels.Png {

    @Override
    public Pixels read(byte[] png) throws IOException {
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(png));
        int w = image.getWidth(), h = image.getHeight();
        return new Pixels(w, h, image.getRGB(0, 0, w, h, null, 0, w));
    }

    @Override
    public void write(Pixels picture, Path file) throws IOException {
        BufferedImage image = new BufferedImage(picture.width, picture.height, BufferedImage.TYPE_INT_RGB);
        image.setRGB(0, 0, picture.width, picture.height, picture.rgb, 0, picture.width);
        ImageIO.write(image, "png", file.toFile());
    }
}
