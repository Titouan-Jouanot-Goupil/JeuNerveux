package com.example.app.tools;

import com.example.app.game.AnimalType;
import com.example.app.game.PixelSprites;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;

/**
 * Dev tool: contact sheet of every pixel sprite (2 walk frames each) on grass.
 *   java -cp build/classes/java/main com.example.app.tools.SpriteSheet out.png
 */
public final class SpriteSheet {

    public static void main(String[] args) throws Exception {
        System.setProperty("java.awt.headless", "true");
        int cell = 120;
        AnimalType[] types = AnimalType.values();
        int cols = 6;
        int rows = (types.length * 2 + 3 + cols - 1) / cols;
        BufferedImage out = new BufferedImage(cols * cell, rows * cell, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setColor(new Color(0, 138, 31));
        g.fillRect(0, 0, out.getWidth(), out.getHeight());
        g.setColor(Color.WHITE);
        int i = 0;
        for (AnimalType t : types) {
            int px = (int) Math.round(Math.min(2.2, t.size) * 48);
            for (int f = 0; f < 2; f++) {
                BufferedImage s = PixelSprites.animal(t, px, f);
                int x = (i % cols) * cell, y = (i / cols) * cell;
                g.drawImage(s, x + (cell - s.getWidth()) / 2, y + cell - s.getHeight() - 14, null);
                g.drawString(t.name() + " " + f, x + 4, y + cell - 2);
                i++;
            }
        }
        for (String f : new String[]{"walk0", "walk1", "attack"}) {
            BufferedImage s = PixelSprites.shaman(f, 77);
            int x = (i % cols) * cell, y = (i / cols) * cell;
            g.drawImage(s, x + (cell - s.getWidth()) / 2, y + cell - s.getHeight() - 14, null);
            g.drawString("SHAMAN " + f, x + 4, y + cell - 2);
            i++;
        }
        g.dispose();
        ImageIO.write(out, "png", new File(args[0]));
    }
}
