package com.example.app.tools;

import com.example.app.scenery.Ground;
import com.example.app.scenery.Scenery;
import com.example.app.scenery.Small;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;

/**
 * Dev tool: draws the tiles' files, 32 squares a tile. A ground or a small thing is a sheet of its looks, with a text that says how they
 * follow each other, as the tile painter writes them. Trees and rocks are there as the editors show them, one in its square; the game
 * draws them larger ({@link Scenery}).
 * {@code java -cp art/build/libs/art.jar;<the game jar> com.example.app.tools.TileGenerator src/main/resources/tiles}
 */
public final class TileGenerator {

    /** A tree or a rock in its square: the squares a side of the tile painter. */
    private static final int ICON = 32;

    private TileGenerator() {
    }

    public static void main(String[] args) throws IOException {
        File dir = new File(args.length > 0 ? args[0] : "src/main/resources/tiles");
        Files.createDirectories(dir.toPath());
        for (Ground g : Ground.values()) {
            sheet(dir, g.name(), g.speed(), IntStream.range(0, Ground.LOOKS)
                    .mapToObj(look -> IntStream.range(0, g.pictures()).mapToObj(i -> g.tile(look, i)).toList()).toList());
        }
        for (Small s : Small.values()) {
            sheet(dir, s.name(), 1, IntStream.range(0, Small.LOOKS).mapToObj(look -> List.of(s.tile(look))).toList());
        }
        for (Scenery s : Scenery.values()) {
            if (s != Scenery.WALL) {        // its file is the wall of the classic maps, which fills its square
                write(dir, s.name(), s.icon(ICON));
            }
        }
        System.out.println("Tiles written to " + dir.getAbsolutePath());
    }

    /** The looks one after the other, each as often as the others, and the frames of each side by side. */
    private static void sheet(File dir, String name, double speed, List<List<BufferedImage>> looks) throws IOException {
        List<BufferedImage> all = looks.stream().flatMap(List::stream).toList();
        int n = all.getFirst().getHeight(), frames = looks.getFirst().size();
        BufferedImage sheet = new BufferedImage(n * all.size(), n, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = sheet.createGraphics();
        StringBuilder text = new StringBuilder("# Drawn by TileGenerator: first frame, frames, frames a second\n");
        for (int i = 0; i < all.size(); i++) {
            g.drawImage(all.get(i), i * n, 0, null);
        }
        g.dispose();
        for (int look = 1; look <= looks.size(); look++) {
            text.append(String.format(Locale.ROOT, "look%d = %d %d %.0f%n", look, (look - 1) * frames, frames, speed));
        }
        for (int look = 2; look <= looks.size(); look++) {
            text.append(String.format(Locale.ROOT, "share.look%d = %d%n", look, 100 / looks.size()));
        }
        write(dir, name, sheet);
        Files.writeString(new File(dir, name.toLowerCase(Locale.ROOT) + ".properties").toPath(), text.toString().replace("\r", ""));
    }

    private static void write(File dir, String name, BufferedImage img) throws IOException {
        ImageIO.write(img, "png", new File(dir, name.toLowerCase(Locale.ROOT) + ".png"));
    }
}
