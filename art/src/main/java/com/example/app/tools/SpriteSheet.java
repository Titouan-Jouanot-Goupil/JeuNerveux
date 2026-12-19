package com.example.app.tools;

import com.example.app.game.AnimalType;
import com.example.app.game.PixelSprites;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Dev tool: contact sheet of every creature sprite, one row per zone (first zone of the creature),
 * bosses on the last row, plus the shaman.
 *   java -cp "build/classes/java/main;build/resources/main" com.example.app.tools.SpriteSheet out.png [frame]
 */
public final class SpriteSheet {

    public static void main(String[] args) throws Exception {
        System.setProperty("java.awt.headless", "true");
        int frame = args.length > 1 ? Integer.parseInt(args[1]) : 0;
        int cell = 100, label = 12;
        List<List<AnimalType>> rows = new ArrayList<>();
        for (int z = 0; z < 10; z++) {
            List<AnimalType> row = new ArrayList<>();
            for (AnimalType t : AnimalType.values()) {
                if (!t.boss && t.zone == z) {
                    row.add(t);
                }
            }
            rows.add(row);
        }
        List<AnimalType> bosses = new ArrayList<>();
        for (AnimalType t : AnimalType.values()) {
            if (t.boss) {
                bosses.add(t);
            }
        }
        rows.add(bosses);
        int cols = 0;
        for (List<AnimalType> r : rows) {
            cols = Math.max(cols, r.size());
        }
        cols = Math.max(cols, 4);
        int bossCell = 150;
        int height = 10 * (cell + label) + bossCell + label + cell + label;
        BufferedImage out = new BufferedImage(cols * cell, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setColor(new Color(0, 120, 30));
        g.fillRect(0, 0, out.getWidth(), out.getHeight());
        g.setFont(new Font("Dialog", Font.PLAIN, 10));
        int y = 0;
        for (int ri = 0; ri < rows.size(); ri++) {
            List<AnimalType> r = rows.get(ri);
            boolean bossRow = ri == 10;
            int h = bossRow ? bossCell : cell;
            g.setColor(ri % 2 == 0 ? new Color(0, 110, 28) : new Color(0, 130, 34));
            g.fillRect(0, y, out.getWidth(), h + label);
            int cw = bossRow ? Math.max(cell, out.getWidth() / Math.max(1, r.size())) : cell;
            for (int i = 0; i < r.size(); i++) {
                AnimalType t = r.get(i);
                int px = (int) Math.round(Math.min(bossRow ? 3.0 : 2.0, t.size) * 48);
                BufferedImage s = PixelSprites.animal(t, px, frame);
                int x = i * cw;
                g.drawImage(s, x + (cw - s.getWidth()) / 2, y + h - s.getHeight(), null);
                g.setColor(Color.WHITE);
                g.drawString(t.id, x + 3, y + h + label - 2);
            }
            y += h + label;
        }
        String[] frames = {"walk0", "walk1", "attack"};
        for (int i = 0; i < frames.length; i++) {
            BufferedImage s = PixelSprites.shaman(frames[i], 77);
            g.drawImage(s, i * cell + (cell - s.getWidth()) / 2, y + cell - s.getHeight(), null);
        }
        g.dispose();
        ImageIO.write(out, "png", new File(args[0]));
    }
}
