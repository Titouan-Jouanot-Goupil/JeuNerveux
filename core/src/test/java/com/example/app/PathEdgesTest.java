package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.tile.TileDress;
import com.example.app.tile.TileFile;
import com.example.app.tile.TilePictures;
import com.example.app.tile.TileRegistry;

import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.IntStream;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.same;

/** The edges of the paths one walks along, as the atlas gets them. */
final class PathEdgesTest {

    private static final int SIDE = 48;
    /** Where the ground lies beside the path, a bit for each quarter of the corner: above, on the left, on the right, below. */
    private static final int ABOVE = 3, LEFT = 5, RIGHT = 10, BELOW = 12;

    private final Map<String, BufferedImage> pictures = new HashMap<>();

    private static int tile(String name) {
        return IntStream.range(1, TileRegistry.ALL.length).filter(i -> TileRegistry.ALL[i].file().equals(name)).findFirst().orElseThrow();
    }

    /** The edge beside that one, or beside any other when it has none of its own there. */
    private BufferedImage edge(int ground, Object beside, int around) {
        BufferedImage usual = pictures.get("e|" + ground + "|" + TileDress.ANY + "|0|0|0|" + around);
        return pictures.getOrDefault("e|" + ground + "|" + beside + "|0|0|0|" + around, usual);
    }

    /** How many dots lie on the wrong side of the straight line. */
    private int strays(int ground, Object beside, int around) {
        BufferedImage p = edge(ground, beside, around);
        return (int) IntStream.range(0, SIDE * SIDE).filter(i -> {
            int quarter = i / SIDE / (SIDE / 2) * 2 + i % SIDE / (SIDE / 2);
            return (around >> quarter & 1) == 1 ^ isGround(p, i % SIDE, i / SIDE);
        }).count();
    }

    private static boolean isGround(BufferedImage p, int x, int y) {
        return p.getRGB(x, y) >>> 24 >= 128;
    }

    /** How much of its first and of its last line is ground: there it goes on in the next tile. */
    private static int[] ends(BufferedImage p, boolean upright) {
        int[] out = new int[2];
        for (int end = 0; end < 2; end++) {
            int at = end * (SIDE - 1);
            out[end] = (int) IntStream.range(0, SIDE).filter(i -> upright ? isGround(p, i, at) : isGround(p, at, i)).count();
        }
        return out;
    }

    @Check("a straight path waves as little on every side as on its calmest one, upright or lying; its edges meet from tile to tile")
    void calm() {
        TilePictures all = new TilePictures(SIDE, pictures::put, new StringBuilder());
        for (String ground : new String[]{"grass", "forest_grass", "sand", "snow"}) {
            all.bake(tile(ground));
            for (String path : new String[]{"road", "gravel"}) {
                int over = tile(ground), under = tile(path);
                if (TileFile.GAME.height(path) >= TileFile.GAME.height(ground)) {
                    continue;
                }
                same(ground + " left and right of " + path, strays(over, under, LEFT), strays(over, under, RIGHT));
                same(ground + " above and below " + path, strays(over, under, ABOVE), strays(over, under, BELOW));
                same(ground + " lying and upright, " + path, strays(over, under, ABOVE), strays(over, under, LEFT));
                for (int side : new int[]{ABOVE, LEFT, RIGHT, BELOW}) {
                    int calm = strays(over, under, side), usual = strays(over, TileDress.ANY, side);
                    isTrue(ground + " beside " + path + ", side " + side + ": " + calm + " dots astray, elsewhere " + usual, calm <= usual);
                    int[] ends = ends(edge(over, under, side), side == LEFT || side == RIGHT);
                    isTrue(ground + " beside " + path + ", side " + side + " goes on: " + ends[0] + " and " + ends[1], Math.abs(ends[0] - ends[1]) <= 2);
                }
            }
        }
    }
}
