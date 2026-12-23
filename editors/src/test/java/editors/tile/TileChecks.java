package editors.tile;

import editors.EditorChecks;
import editors.common.EditorConfig;
import editors.pixel.Drawing;
import editors.pixel.Pixels;
import editors.pixel.Pixels.Brush;
import editors.pixel.Sheet;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static editors.EditorChecks.check;

/** The tile painter without its window: borders made as waves, and the file that names the tiles. */
public final class TileChecks {

    private static final int GREEN = 0xFF10A020, BLUE = 0xFF2040C0, SIDE = 32;

    private TileChecks() {
    }

    public static void run() throws IOException {
        layout();
        waves();
        flow();
        scene();
        text();
        project();
        baker();
    }

    private static void layout() {
        Set<Integer> found = new HashSet<>();
        for (int i = 0; i < Edge.CASES; i++) {
            found.add(Edge.around(i % Edge.SIDE, i / Edge.SIDE));
        }
        check("a border's picture holds each way four tiles can meet", found.size() == Edge.CASES);
    }

    /** Is a square of a corner the tile's own? Corners are cut at the size of a tile, x and y in squares. */
    private static boolean own(Pixels sheet, int around, int x, int y) {
        var at = Edge.of(around);
        return sheet.get((at.x * SIDE + SIDE / 2 + x) % sheet.w, (at.y * SIDE + SIDE / 2 + y) % sheet.h) != 0;
    }

    private static void waves() {
        List<Pixels> looks = Waves.border(SIDE, new Waves.Style(0.12, 1)).strips().stream().filter(s -> !s.frames().isEmpty())
                .map(s -> s.frames().getFirst()).toList();
        boolean middles = true, meet = true;
        for (int a = 1; a < Edge.CASES; a++) {
            for (int i = 0; i < 4; i++) {
                middles &= own(looks.get(1), a, i % 2 * (SIDE - 1), i / 2 * (SIDE - 1)) == ((a >> i & 1) == 1);
            }
            for (int b = 1; b < Edge.CASES; b++) {
                boolean beside = (a >> 1 & 1) == (b & 1) && (a >> 3 & 1) == (b >> 2 & 1);
                meet &= !beside || Math.abs(edgeOf(looks.get(1), a, SIDE - 1) - edgeOf(looks.getFirst(), b, 0)) <= 2;      // the slope of a wave
            }
        }
        check("the middle of each tile stays its own under any wave", middles);
        check("the waves of two corners side by side meet, whatever their looks", meet);
    }

    /** How many squares of a corner's column are the tile's. */
    private static int edgeOf(Pixels sheet, int around, int x) {
        int n = 0;
        for (int y = 0; y < SIDE; y++) {
            n += own(sheet, around, x, y) ? 1 : 0;
        }
        return n;
    }

    private static void flow() {
        Pixels still = Pixels.empty(16, 16).rect(0, 0, 15, 15, true, Brush.of(BLUE)).rect(3, 4, 9, 5, true, Brush.of(GREEN));
        List<Pixels> frames = Waves.flow(still);
        check("water that flows starts from its picture, moves at each frame and has no hole", frames.getFirst().equals(still)
                && new HashSet<>(frames.stream().map(Pixels::colours).toList()).size() == 1 && !frames.get(1).equals(still)
                && frames.stream().allMatch(Pixels::full));
    }

    private static Ground ground(String name, int height, int argb) {
        Pixels plain = Pixels.empty(16, 16).rect(0, 0, 15, 15, true, Brush.of(argb));
        return new Ground(name, height, 48, Tiles.drawing(16, 1, List.of(List.of(plain))), Map.of(),
                Waves.border(SIDE, new Waves.Style(0.12, 0)), null, Map.of());
    }

    private static void scene() {
        Ground low = ground("low", 0, BLUE), high = ground("high", 10, GREEN);
        var image = new java.awt.image.BufferedImage(5 * 48, 5 * 48, java.awt.image.BufferedImage.TYPE_INT_RGB);
        var g = image.createGraphics();
        Scene.draw(g, (c, r) -> c >= 2 && r >= 2 ? high : low, 5, 5, 48, 0);
        g.dispose();
        boolean middles = true;
        for (int i = 0; i < 25; i++) {
            middles &= image.getRGB(i % 5 * 48 + 24, i / 5 * 48 + 24) == (i % 5 >= 2 && i / 5 >= 2 ? GREEN : BLUE);
        }
        check("in the preview each tile keeps its place", middles);
        check("and the corner of a ground is round", image.getRGB(2 * 48 + 1, 2 * 48 + 1) == BLUE);
        int crossed = 0;
        for (int y = 3 * 48; y < 5 * 48; y++) {
            crossed += image.getRGB(2 * 48, y) == GREEN ? 1 : 0;
        }
        check("its side is a wave: the straight line is crossed both ways", crossed > 10 && crossed < 86);
    }

    private static void text() {
        TileText t = new TileText("# height.<tile> = <n>\n# How high\nheight.sand = 10\n#\n# new.<tile> = <n>\n# Made here\n#\n# the end\n");
        t.set("height.snow", "20");
        t.set("new.clover", "41 087D34 ground");
        t.set("height.sand", "5");
        check("a new line goes under the comment of its family, the others stay", t.text().equals("# height.<tile> = <n>\n# How high\n"
                + "height.sand = 5\nheight.snow = 20\n#\n# new.<tile> = <n>\n# Made here\nnew.clover = 41 087D34 ground\n#\n# the end\n"));
        t.remove("height.sand");
        check("a line taken away", t.get("height.sand", "none").equals("none") && t.keys("height.").equals(List.of("height.snow")));
    }

    private static Tiles tiles(Path dir) throws IOException {
        Files.writeString(dir.resolve("tiles.properties"), "height.water = 0\nheight.sand = 10\nheight.grass = 20\n");
        Files.writeString(dir.resolve("a.properties"), "file = tiles.properties\ndrawn = .\npainted = painted\nedges = edges\nshores = shores\n"
                + "tile.1 = water liquid Water\ntile.2 = sand ground Sand\ntile.3 = grass ground Grass\ntile.4 = tree solid Tree\nnew.first = 41\n"
                + "foam.1 = water CFE4F7\nmaps = maps\n");
        Files.createDirectories(dir.resolve("maps"));
        return new Tiles(EditorConfig.load(dir.resolve("a.properties")));
    }

    private static List<String> order(Tiles t) {
        return t.order().stream().map(Tiles.Tile::name).toList();
    }

    private static void project() throws IOException {
        Path dir = EditorChecks.folder("tiles");
        Tiles t = tiles(dir);
        check("borders for the three grounds and a shore for the water, only once",
                t.makeMissing(new Waves.Style(0.12, 1)) == 4 && t.makeMissing(new Waves.Style(0.12, 1)) == 0);
        Tiles.Tile clover = t.create("Blue clover!", Tiles.Kind.GROUND, BLUE), pool = t.create("Pool", Tiles.Kind.LIQUID, BLUE),
                stump = t.create("Stump", Tiles.Kind.SOLID, BLUE);
        check("new tiles take the next numbers", clover.id() == 41 && pool.id() == 42 && stump.id() == 43 && clover.name().equals("blue_clover"));
        check("a new ground lies over all, a new liquid over the liquids only", order(t).equals(List.of("blue_clover", "grass", "sand", "pool", "water")));
        check("one place lower", t.move(clover, 1) && order(t).getFirst().equals("grass") && !t.move(t.of("grass"), -1));
        Pixels p = Pixels.empty(SIDE, SIDE).rect(0, 0, SIDE - 1, SIDE - 1, true, Brush.of(GREEN));
        t.write(Ground.Part.PICTURE, "blue_clover", Tiles.drawing(SIDE, 4, List.of(List.of(p), List.of(p, p))), Map.of("look1", 15, "look2", 35));
        t.share(1, clover, 12);
        t.save();
        Tiles again = new Tiles(EditorConfig.load(dir.resolve("a.properties")));
        check("all of it is there again: picture, looks, share of the zone", again.picture(again.of("blue_clover")).frame("look2", 1).equals(p)
                && again.shares(clover).get("look2") == 35 && again.share(1, clover) == 12 && order(again).equals(order(t)));
        Files.writeString(dir.resolve("maps/arena"), "1:0:41 1:0:2\n1:142:0 1:0:431\n");
        Files.writeString(dir.resolve("maps/old.txt"), "tile 42 was here");
        check("the maps that hold a tile, by its number alone", again.mapsWith(clover).equals(List.of("arena")) && again.mapsWith(pool).isEmpty()
                && again.mapsWith(stump).isEmpty());
        Sheet.write(dir, "grass", Tiles.drawing(SIDE, 4, List.of(List.of(Pixels.empty(SIDE, SIDE)), List.of(p, p))), Map.of("share.look2", "40"), "The project's own");
        check("a tile the project draws in looks and frames shows them, and is not painted", again.picture(again.of("grass")).frame("look2", 1).equals(p)
                && again.shares(again.of("grass")).get("look2") == 40 && !again.painted(Ground.Part.PICTURE, "grass"));
        again.delete(again.of("blue_clover"));
        check("a tile deleted leaves nothing", !Files.readString(dir.resolve("tiles.properties")).contains("clover")
                && !again.painted(Ground.Part.PICTURE, "blue_clover") && again.of("blue_clover") == null);
    }

    /** The game's build cuts the borders out of these pictures with a copy of the layout: it knows nothing of the editors. */
    private static void baker() throws IOException {
        Path file = Path.of(Files.exists(Path.of("art")) ? "." : "..", "art/src/main/java/com/example/app/tile/TilePictures.java");
        String code = Files.readString(file).replaceAll("\"\\s*\\+\\s*\"", "");
        StringBuilder map = new StringBuilder();
        for (int i = 0; i < Edge.CASES; i++) {
            map.append(Edge.own(i % Edge.SIDE, i / Edge.SIDE) ? '#' : '.');
        }
        check("the game's build reads the borders as the painter makes them", code.contains('"' + map.toString() + '"')
                && code.contains(String.format("OWN = 0x%08X, OWN_DARKER = 0x%08X, OWN_LIGHTER = 0x%08X", Edge.OWN, Edge.OWN_DARKER, Edge.OWN_LIGHTER)));
    }
}
