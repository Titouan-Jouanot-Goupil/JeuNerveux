package com.example.app.tile;

import com.example.app.utils.FileUtils;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;

/** The tiles' pictures (src/main/resources/tiles), for the atlas. */
public final class TilePictures {

    private TilePictures() {
    }

    /** The picture of a tile id (a square of its colour when its file is missing). */
    public static BufferedImage of(int id) {
        TileRegistry.Def def = TileRegistry.ALL[id];
        try (InputStream is = FileUtils.loadFile("tiles", def.file() + ".png")) {
            return ImageIO.read(is);
        } catch (IOException e) {
            BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = image.createGraphics();
            g.setColor(new Color(Tile.overviewRgb(def.colorNum())));
            g.fillRect(0, 0, 16, 16);
            g.dispose();
            return image;
        }
    }
}
