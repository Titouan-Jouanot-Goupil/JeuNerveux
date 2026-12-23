package com.example.app.tile;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * How the tiles show, as the atlas tells it: the looks of each one, mixed by place, the frames that make it move, and where two
 * grounds meet, which one spreads over the other and with which border. The rules never read it: one walks tile by tile.
 */
public final class TileDress {

    /**
     * One look: its frames, how many a second, and how often it is chosen, out of 100.
     *
     * @param own the frames of the tile itself a border was made with: 1 when it does not show the tile, or the tile stands still
     */
    public record Look(int frames, double speed, int share, int own) {
        /** The frame at a time in seconds. */
        public int frame(double time) {
            return frames < 2 ? 0 : (int) ((long) (time * speed) % frames);
        }
    }

    /**
     * A tree or a rock, drawn larger than its tile by {@link Groves}.
     *
     * @param family what grows together
     * @param looks  how many different ones there are of each part
     */
    public record Stand(int family, int looks) {
    }

    /**
     * What lies about on a wide ground, laid by {@link Strewn}.
     *
     * @param share on how many tiles out of 100
     */
    public record Litter(int looks, int share) {
    }

    /** A border over any ground (tile 0 is the empty one). */
    public static final int ANY = 0;
    private static final List<Look> PLAIN = List.of(new Look(1, 1, 100, 1));

    /** A tile id is a byte in the island's files. */
    private static final int IDS = 256;
    private final int[] heights = new int[IDS];
    private final Stand[] stands = new Stand[IDS];
    private final Litter[] litters = new Litter[IDS];
    /** By id, and for the borders by the ground beside; read for every tile of every frame. */
    private final List<List<Look>> tiles = none(IDS), shores = none(IDS), edges = none(IDS * IDS);

    /**
     * A line a fact: {@code height <id> <n>}, {@code tile|shore <id> <frames> <speed> <share> <own>}, {@code edge <id> <beside> ...},
     * {@code stand <id> <family> <looks>}, {@code litter <id> <looks> <share>}.
     */
    public TileDress(String text) {
        Arrays.fill(heights, -1);
        for (String line : text.split("\n")) {
            String[] f = line.trim().split(" ");
            switch (f[0]) {
                case "height" -> heights[Integer.parseInt(f[1])] = Integer.parseInt(f[2]);
                case "stand" -> stands[Integer.parseInt(f[1])] = new Stand(Integer.parseInt(f[2]), Integer.parseInt(f[3]));
                case "litter" -> litters[Integer.parseInt(f[1])] = new Litter(Integer.parseInt(f[2]), Integer.parseInt(f[3]));
                case "tile" -> add(tiles, Integer.parseInt(f[1]), f);
                case "shore" -> add(shores, Integer.parseInt(f[1]), f);
                case "edge" -> add(edges, Integer.parseInt(f[1]) * IDS + Integer.parseInt(f[2]), f);
                default -> {
                }
            }
        }
    }

    private static List<List<Look>> none(int count) {
        return new ArrayList<>(Collections.nCopies(count, List.of()));
    }

    private static void add(List<List<Look>> to, int at, String[] f) {
        int n = f.length;
        List<Look> looks = new ArrayList<>(to.get(at));
        looks.add(new Look(Integer.parseInt(f[n - 4]), Double.parseDouble(f[n - 3]), Integer.parseInt(f[n - 2]), Integer.parseInt(f[n - 1])));
        to.set(at, looks);
    }

    /** -1: no ground, always drawn as a whole square. */
    public int height(int id) {
        return heights[id];
    }

    /** Null: a tile drawn in its square. */
    public Stand stand(int id) {
        return stands[id];
    }

    /** Null: nothing lies about on it. */
    public Litter litter(int id) {
        return litters[id];
    }

    public List<Look> tile(int id) {
        List<Look> looks = tiles.get(id);
        return looks.isEmpty() ? PLAIN : looks;
    }

    /** The border of a tile over another one: its own if it was painted, else the one over any ground; empty: a straight line. */
    public List<Look> edge(int id, int beside) {
        return edges.get(id * IDS + (edgeOver(id, beside) ? beside : ANY));
    }

    public boolean edgeOver(int id, int beside) {
        return !edges.get(id * IDS + beside).isEmpty();
    }

    /** What a ground shows along the ones that cover it; empty: nothing. */
    public List<Look> shore(int id) {
        return shores.get(id);
    }

    /** Which look goes with a place: always the same one there, and each as often as its share. */
    public static int choose(List<Look> looks, int col, int row) {
        if (looks.size() < 2) {
            return 0;
        }
        int h = col * 73856093 ^ row * 19349663;
        int roll = ((h ^ h >>> 13) * 0x5bd1e995 >>> 8) % 100;
        for (int i = 0; i < looks.size() - 1; i++) {
            roll -= looks.get(i).share;
            if (roll < 0) {
                return i;
            }
        }
        return looks.size() - 1;
    }

    /** One ground at a corner, and the tiles around it that are this one or higher: 1 and 2 above, 4 and 8 below. */
    public record Layer(int id, int around) {
    }

    /**
     * The grounds that meet at a corner, the lowest first (whole: 15): each next one is drawn over the ones before, also under
     * those above it, so no gap shows between two borders. Empty when one ground, or none, is all around.
     */
    public List<Layer> corner(int topLeft, int topRight, int bottomLeft, int bottomRight) {
        if (topLeft == topRight && topLeft == bottomLeft && topLeft == bottomRight) {
            return List.of();
        }
        int[] four = {topLeft, topRight, bottomLeft, bottomRight};
        List<Layer> out = new ArrayList<>(4);
        long last = -1;
        while (true) {
            long next = Long.MAX_VALUE;
            for (int id : four) {
                if (height(id) >= 0 && rank(id) > last) {
                    next = Math.min(next, rank(id));
                }
            }
            if (next == Long.MAX_VALUE) {
                return out.size() < 2 ? List.of() : out;
            }
            int around = 0;
            for (int i = 0; i < 4; i++) {
                around |= height(four[i]) >= 0 && rank(four[i]) >= next ? 1 << i : 0;
            }
            out.add(new Layer((int) (next & 0xFF), out.isEmpty() ? 15 : around));
            last = next;
        }
    }

    /** Its height, then its id between two of the same height. */
    private long rank(int id) {
        return (long) height(id) << 8 | id;
    }
}
