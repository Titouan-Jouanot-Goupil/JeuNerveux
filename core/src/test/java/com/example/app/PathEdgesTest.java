package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.tile.TileDress;
import com.example.app.tile.TileFile;
import com.example.app.tile.TilePictures;
import com.example.app.tile.TileRegistry;

import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.same;

/** The edges of the paths one walks along, as the atlas gets them. */
final class PathEdgesTest {

    private static final int SIDE = 48;
    /** Where the ground lies beside the path, a bit for each quarter of the corner: above, on the left, on the right, below. */
    private static final int ABOVE = 3, LEFT = 5, RIGHT = 10, BELOW = 12;

    /** The corners a slanted edge is made of, by turns: the ground in one quarter, in all but one. */
    private static final List<Integer> ONE = List.of(1, 2, 4, 8), ALL_BUT_ONE = List.of(14, 13, 11, 7);

    private final Map<String, BufferedImage> pictures = new HashMap<>();

    private static int tile(String name) {
        return IntStream.range(1, TileRegistry.ALL.length).filter(i -> TileRegistry.ALL[i].file().equals(name)).findFirst().orElseThrow();
    }

    /** The edge beside that one, or beside any other when it has none of its own there. */
    private BufferedImage edge(int ground, Object beside, int around) {
        BufferedImage usual = pictures.get("e|" + ground + "|" + TileDress.ANY + "|0|0|0|" + around);
        return pictures.getOrDefault("e|" + ground + "|" + beside + "|0|0|0|" + around, usual);
    }

    /** How many dots lie on the wrong side of a slanted line, from the middle of one side to the middle of the next. */
    private int straysSlanted(int ground, Object beside, int around) {
        BufferedImage p = edge(ground, beside, around);
        boolean one = ONE.contains(around);
        int quarter = one ? ONE.indexOf(around) : ALL_BUT_ONE.indexOf(around);
        return (int) IntStream.range(0, SIDE * SIDE).filter(i -> {
            int x = i % SIDE, y = i / SIDE, far = (quarter % 2 == 0 ? x : SIDE - 1 - x) + (quarter < 2 ? y : SIDE - 1 - y);
            return (far < SIDE / 2) == one ^ isGround(p, x, y);
        }).count();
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

    @Check("a slanted path waves as much as a straight one, the same on every side, on the ground that covers it and on the one it covers; it meets the straight ones")
    void slanted() {
        TilePictures all = new TilePictures(SIDE, pictures::put, new StringBuilder());
        for (String[] pair : new String[][]{{"grass", "road"}, {"moss", "road"}, {"swamp_mud", "road"}, {"snow", "road"}, {"grass", "gravel"}, {"road", "ice_floor"}}) {
            int over = tile(pair[0]), under = tile(pair[1]);
            all.bake(over);
            double straight = strays(over, under, ABOVE) / (double) SIDE;
            for (List<Integer> corners : List.of(ONE, ALL_BUT_ONE)) {
                int first = straysSlanted(over, under, corners.getFirst());
                double slanted = first / (SIDE / Math.sqrt(2));
                isTrue(pair[0] + " on " + pair[1] + ", dots astray for its length: " + slanted + ", straight " + straight, Math.abs(slanted / straight - 1) < 0.25);
                for (int around : corners) {
                    same(pair[0] + " on " + pair[1] + ", corner " + around, first, straysSlanted(over, under, around));
                    crossesAmid(edge(over, under, around), pair[0] + " on " + pair[1] + ", corner " + around);
                }
            }
        }
    }

    /** Each side of the corner it crosses, it crosses in its middle: there the next corner takes it over. */
    private static void crossesAmid(BufferedImage p, String what) {
        for (boolean upright : new boolean[]{true, false}) {
            for (int end : ends(p, upright)) {
                isTrue(what + ": " + end + " dots of ground on one side", end == 0 || end == SIDE || Math.abs(end - SIDE / 2) <= 2);
            }
        }
    }
}
