package editors.tilemap;

import editors.EditorChecks;
import editors.common.EditorConfig;
import editors.pixel.Drawing;
import editors.pixel.Pixels;
import editors.pixel.Pixels.Brush;
import editors.pixel.Sheet;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static editors.EditorChecks.check;

/** The map editor's tiles: the paintings and the new tiles of the tile painter are among them. */
public final class TileSetChecks {

    private static final int RED = 0xFFC02020;

    private TileSetChecks() {
    }

    private static int colour(TileSet t, int id) {
        return t.of(id).image().getRGB(1, 1);
    }

    public static void run() throws IOException {
        Path dir = EditorChecks.folder("tileset"), painted = dir.resolve("painted"), made = dir.resolve("tiles.properties");
        for (String name : List.of("sand", "wall")) {
            ImageIO.write(new BufferedImage(16, 16, BufferedImage.TYPE_INT_RGB), "png", dir.resolve(name + ".png").toFile());
        }
        Files.writeString(made, "height.sand = 10\n");
        Files.writeString(dir.resolve("c.properties"), "tile.1 = sand.png Sand\ntile.2 = wall.png Wall\nsolid = 2\ntiles.painted = painted\ntiles.made = tiles.properties\n");
        TileSet t = new TileSet(EditorConfig.load(dir.resolve("c.properties")));
        check("the project's own tiles", t.all().size() == 2 && t.solid(2) && !t.solid(1) && colour(t, 1) == 0xFF000000);
        check("nothing is read again while nothing changed", !t.refresh());
        Drawing red = new Drawing(32, 32, List.of(new Drawing.Strip("look1", 4, List.of(Pixels.empty(32, 32).rect(0, 0, 31, 31, true, Brush.of(RED))))));
        Sheet.write(painted, "sand", red, Map.of(), "A test");
        Sheet.write(painted, "red_clover", red, Map.of(), "A test");
        Files.writeString(made, "height.sand = 10\nnew.red_clover = 41 C02020 ground\nnew.totem = 42 808080 solid\n");
        check("the tile painter saved: the map shows the painting", t.refresh() && colour(t, 1) == RED && t.of(1).name().equals("Sand"));
        check("and has the tiles made there", t.of(41).name().equals("Red clover") && colour(t, 41) == RED && !t.solid(41) && t.solid(42) && t.of(43) == null);
        Drawing two = new Drawing(32, 32, List.of(new Drawing.Strip("look1", 4, List.of(Pixels.empty(32, 32).rect(0, 0, 31, 31, true, Brush.of(RED)), Pixels.empty(32, 32)))));
        Sheet.write(dir, "wall", two, Map.of(), "The project's own");
        BufferedImage wall = Sheet.first(dir.resolve("wall.png"));
        check("of a tile drawn in frames, one square", wall.getWidth() == 32 && wall.getHeight() == 32 && wall.getRGB(1, 1) == RED);
        Files.writeString(made, "new.red_clover = what\n");
        boolean told = false;
        try {
            t.refresh();
        } catch (IOException e) {
            told = e.getMessage().contains("new.red_clover = what");
        }
        check("a wrong line is told, and the tiles stay", told && t.of(41) != null);
        withoutScreen();
    }

    /** On a computer without a screen (a server that checks each change), as a program of its own. */
    private static void withoutScreen() throws IOException {
        Path dir = EditorChecks.folder("noscreen"), said = dir.resolve("said.txt");
        ImageIO.write(new BufferedImage(16, 16, BufferedImage.TYPE_INT_RGB), "png", dir.resolve("sand.png").toFile());
        Files.writeString(dir.resolve("c.properties"), "layers = Ground\nmaps = m\ntile.1 = sand.png Sand\n");
        Files.writeString(dir.resolve("m"), "1 1\n1 9\n");
        Process p = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(), "-Djava.awt.headless=true", "-cp",
                System.getProperty("java.class.path"), TileMapEditor.class.getName(), dir.resolve("c.properties").toString(), "--check")
                .redirectErrorStream(true).redirectOutput(said.toFile()).start();
        int exit;
        try {
            exit = p.waitFor();
        } catch (InterruptedException e) {
            throw new IOException(e);
        }
        String text = Files.readString(said);
        check("without a screen the maps are checked all the same", exit == 1 && text.contains("tile id 9 is no tile of the project"));
    }
}
