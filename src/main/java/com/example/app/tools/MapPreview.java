package com.example.app.tools;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.util.List;

/**
 * Dev tool: renders a whole map file to a PNG with the real tile images.
 *   java -cp build/classes/java/main com.example.app.tools.MapPreview <map file> <tiles dir> <out.png> [pixelsPerTile]
 */
public final class MapPreview {

    private static final String[] TILE_FILES = {"transparent", "grass", "wall", "earth", "sand", "water", "path_cross",
            "path_horizontal", "path_vertical", "tree", "forest_grass", "rock_floor", "den_floor", "gate", "flowers",
            "boulder", "pine", "bones", "road"};

    public static void main(String[] args) throws Exception {
        List<String> lines = Files.readAllLines(new File(args[0]).toPath());
        File tilesDir = new File(args[1]);
        int px = args.length > 3 ? Integer.parseInt(args[3]) : 8;
        BufferedImage[] tiles = new BufferedImage[TILE_FILES.length];
        for (int i = 0; i < tiles.length; i++) {
            tiles[i] = ImageIO.read(new File(tilesDir, TILE_FILES[i] + ".png"));
        }
        int rows = lines.size();
        int cols = lines.getFirst().trim().split("\\s+").length;
        BufferedImage out = new BufferedImage(cols * px, rows * px, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        for (int r = 0; r < rows; r++) {
            String[] cells = lines.get(r).trim().split("\\s+");
            for (int c = 0; c < cols; c++) {
                for (String layer : cells[c].split(":")) {
                    int id = Integer.parseInt(layer);
                    if (id > 0 && id < tiles.length) {
                        g.drawImage(tiles[id], c * px, r * px, px, px, null);
                    }
                }
            }
        }
        g.dispose();
        ImageIO.write(out, "png", new File(args[2]));
    }
}
