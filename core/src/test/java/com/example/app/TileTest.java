package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.tile.TileDress;
import com.example.app.tile.TileDress.Layer;
import com.example.app.tile.TileDress.Look;
import com.example.app.tile.TileFile;
import com.example.app.tile.Tiles;

import java.io.IOException;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.near;
import static com.example.app.Checks.same;

/** What the tile painter writes, as the game reads it, and which picture shows where grounds meet. */
final class TileTest {

    private static final int WATER = 5, SAND = 4, GRASS = 1, TREE = 2;

    private static TileFile file(String lines) throws IOException {
        Properties p = new Properties();
        p.load(new StringReader(lines));
        return new TileFile(p);
    }

    @Check("a wrong line of the tiles' file is told and left out, the others are read")
    void wrongLines() throws IOException {
        TileFile f = file("height.sand = 40\nheight.grass = high\nnew.clover = 41 087D34 ground\nnew.stump = 42 brown solid\nzone.2.clover = 12.5\n"
                + "zone.two.clover = 3\ncolour.sand = red\n");
        same("height of the sand", 40, f.height("sand"));
        same("no height for the wrong one", -1, f.height("grass"));
        same("tiles made", List.of(new TileFile.Made(41, "clover", 0x087D34, TileFile.Kind.GROUND)), f.made());
        same("shares", List.of(new TileFile.Share(2, "clover", 12.5)), f.shares());
        same("lines told", 4, f.problems().size());
    }

    @Check("the island is built again for new shares only, not for another order of the grounds")
    void islandText() throws IOException {
        same("nothing new", "", file("height.sand = 40").island());
        same("a tile no zone uses", "", file("new.clover = 41 087D34 ground").island());
        String one = file("new.clover = 41 087D34 ground\nzone.1.clover = 12").island();
        isTrue("a share", !one.isEmpty());
        same("the order of the grounds", one, file("height.sand = 5\nnew.clover = 41 087D34 ground\nzone.1.clover = 12").island());
        isTrue("another share", !one.equals(file("new.clover = 41 087D34 ground\nzone.1.clover = 13").island()));
    }

    private static TileDress dress() {
        return new TileDress("tile 5 4 3.0 100 1\nheight 5 0\nshore 5 4 4.0 50 1\nheight 4 110\nedge 4 0 1 4.0 70 4\nedge 4 0 1 4.0 30 4\n"
                + "height 1 150\nedge 1 0 1 4.0 100 1\nedge 1 5 1 4.0 100 1\n");
    }

    @Check("where grounds meet, the lowest is drawn whole and each higher one over it, also under the ones above")
    void corners() {
        TileDress d = dress();
        same("one ground all around", List.of(), d.corner(SAND, SAND, SAND, SAND));
        same("sand by water", List.of(new Layer(WATER, 15), new Layer(SAND, 0b0011)), d.corner(SAND, SAND, WATER, WATER));
        same("three grounds: the sand goes on under the grass", List.of(new Layer(WATER, 15), new Layer(SAND, 0b0111), new Layer(GRASS, 0b0001)),
                d.corner(GRASS, SAND, SAND, WATER));
        same("a tree is no ground", List.of(), d.corner(TREE, SAND, SAND, SAND));
    }

    @Check("a border painted over one ground is used there, the one over any ground elsewhere")
    void pairs() {
        TileDress d = dress();
        isTrue("grass over water has its own", d.edgeOver(GRASS, WATER) && !d.edgeOver(GRASS, SAND));
        same("sand over anything", 2, d.edge(SAND, WATER).size());
        same("no border painted", 0, d.edge(TREE, WATER).size());
        same("a tile the atlas says nothing of stands still", 1, d.tile(TREE).size());
    }

    @Check("each look of a tile shows as often as its share, always the same one at a place, and its frames go round")
    void looks() {
        List<Look> looks = List.of(new Look(1, 1, 70, 1), new Look(1, 1, 20, 1), new Look(1, 1, 10, 1));
        int[] seen = new int[3];
        for (int i = 0; i < 40_000; i++) {
            seen[TileDress.choose(looks, i % 200, i / 200)]++;
        }
        near("the first, %", 70, seen[0] / 400.0, 2);
        near("the second, %", 20, seen[1] / 400.0, 2);
        near("the third, %", 10, seen[2] / 400.0, 2);
        same("the same place", TileDress.choose(looks, 17, 1204), TileDress.choose(looks, 17, 1204));
        Look water = dress().tile(WATER).getFirst();
        same("frame at the start", 0, water.frame(0));
        same("half a second later, at 3 a second", 1, water.frame(0.5));
        same("round again after 4 frames", 0, water.frame(4 / 3.0 + 0.01));
    }

    @Check("the first number the tile painter gives a new tile is the one after the game's own")
    void firstNumber() throws Exception {
        int last = 0;
        for (var f : Tiles.class.getFields()) {
            last = Math.max(last, f.getInt(null));
        }
        Properties painter = new Properties();
        Path found = Path.of("").toAbsolutePath();
        while (!Files.exists(found.resolve("editors/configs/tile-painter.properties"))) {
            found = found.getParent();
        }
        try (var in = Files.newBufferedReader(found.resolve("editors/configs/tile-painter.properties"))) {
            painter.load(in);
        }
        same("new.first", String.valueOf(last + 1), painter.getProperty("new.first"));
    }
}
