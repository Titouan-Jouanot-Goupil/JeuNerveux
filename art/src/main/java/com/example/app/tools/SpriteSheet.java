package com.example.app.tools;

import com.example.app.creature.Moment;
import com.example.app.game.AnimalType;
import com.example.app.game.CreatureArt;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Dev tool: every species drawn by code on one picture, at rest and in mid-step side by side, 32 squares a tile, a row or more per zone.
 * {@code SpriteSheet out.png [zoom] [biggest size in tiles]}: the biggest creatures are drawn at that size, to keep the rows low.
 */
public final class SpriteSheet {

    private static final int SQUARES = 32, WIDE = 1900, GAP = 8, LABEL = 14;

    private SpriteSheet() {
    }

    public static void main(String[] args) throws Exception {
        System.setProperty("java.awt.headless", "true");
        int zoom = args.length > 1 ? Integer.parseInt(args[1]) : 2;
        double biggest = args.length > 2 ? Double.parseDouble(args[2]) : 5;
        List<BufferedImage> rows = new ArrayList<>();
        for (int z = 0; z < 10; z++) {
            int zone = z;
            row(Arrays.stream(AnimalType.values()).filter(t -> t.zone == zone).toList(), zoom, biggest, rows);
        }
        BufferedImage out = new BufferedImage(WIDE, rows.stream().mapToInt(BufferedImage::getHeight).sum(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        int y = 0;
        for (BufferedImage r : rows) {
            g.drawImage(r, 0, y, null);
            y += r.getHeight();
        }
        g.dispose();
        ImageIO.write(out, "png", new File(args[0]));
    }

    /** The species of a zone, on as many lines as they need. */
    private static void row(List<AnimalType> species, int zoom, double biggest, List<BufferedImage> rows) {
        List<AnimalType> line = new ArrayList<>();
        int wide = 0;
        for (AnimalType t : species) {
            int w = 2 * squares(t, biggest) * zoom + GAP;
            if (wide + w > WIDE && !line.isEmpty()) {
                rows.add(line(line, zoom, biggest));
                line.clear();
                wide = 0;
            }
            line.add(t);
            wide += w;
        }
        rows.add(line(line, zoom, biggest));
    }

    private static int squares(AnimalType t, double biggest) {
        return (int) Math.round(Math.min(biggest, t.size) * SQUARES);
    }

    private static BufferedImage line(List<AnimalType> species, int zoom, double biggest) {
        int tall = species.stream().mapToInt(t -> squares(t, biggest)).max().orElse(1) * zoom;
        BufferedImage out = new BufferedImage(WIDE, tall + LABEL, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setColor(new Color(0x2E7A38));
        g.fillRect(0, 0, WIDE, tall + LABEL);
        g.setFont(new Font("Dialog", Font.PLAIN, 10));
        g.setColor(Color.WHITE);
        int x = 0;
        for (AnimalType t : species) {
            int n = squares(t, biggest), side = n * zoom;
            List<Moment> all = CreatureArt.moves(t).pictures(), shown = List.of(all.get(0), all.get(all.size() / 2 - 1));
            for (int i = 0; i < shown.size(); i++) {
                g.drawImage(CreatureArt.draw(t, n, shown.get(i)), x + i * side, tall - side, side, side, null);
            }
            g.drawString(t.id, x + 2, tall + LABEL - 3);
            x += 2 * side + GAP;
        }
        g.dispose();
        return out;
    }
}
