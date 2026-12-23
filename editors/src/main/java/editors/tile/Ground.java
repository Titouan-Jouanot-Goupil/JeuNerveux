package editors.tile;

import editors.pixel.Drawing;
import editors.pixel.Pixels;

import java.awt.Point;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A tile as the project shows it: its pictures (a strip a look, mixed by place; the frames of a strip make it move), its border
 * over a lower ground, that over one ground in particular, and what it shows along the ground that covers it. The pieces are made
 * once, at the size of a tile on screen.
 */
final class Ground {

    /** What a corner shows of a tile. */
    enum Part { PICTURE, EDGE, SHORE }

    final String name;
    /** The higher spreads over the lower; below 0: not a ground, always a whole square. */
    final int height;
    private final int dots;
    private final Drawing picture, edge, shore;
    private final Map<String, Drawing> over;
    private final Map<String, Integer> shares;
    private final Map<String, BufferedImage> pieces = new HashMap<>();

    /**
     * @param shares how often each look of the picture shows, in percent; the first one takes the rest
     * @param over   the borders over one ground, by its name; edge and shore may be null
     */
    Ground(String name, int height, int dots, Drawing picture, Map<String, Integer> shares, Drawing edge, Drawing shore, Map<String, Drawing> over) {
        this.name = name;
        this.height = height;
        this.dots = dots;
        this.picture = picture;
        this.shares = shares;
        this.edge = edge;
        this.shore = shore;
        this.over = over;
    }

    /** The same tile as it is being painted; the border is the one over that ground only when it is named. */
    Ground with(int height, Drawing picture, Map<String, Integer> shares, Drawing edge, String beside, Drawing shore) {
        Map<String, Drawing> pairs = new HashMap<>(over);
        if (beside != null) {
            pairs.put(beside, edge);
        }
        return new Ground(name, height, dots, picture, shares, beside == null ? edge : this.edge, shore, pairs);
    }

    private static List<Drawing.Strip> looks(Drawing d) {
        return d.strips().stream().filter(s -> !s.frames().isEmpty()).toList();
    }

    static int frame(Drawing.Strip s, long ms) {
        return (int) (ms * s.speed() / 1000 % s.frames().size());
    }

    /** Which look a place shows (0 to 99 goes with the place); the first one next to another ground, so no border cuts a look. */
    private int look(List<Drawing.Strip> looks, int place) {
        int left = place % 100;
        for (int i = looks.size() - 1; i > 0; i--) {
            left -= shares.getOrDefault(looks.get(i).name(), 100 / looks.size());
            if (left < 0) {
                return i;
            }
        }
        return 0;
    }

    /** The whole tile. */
    BufferedImage tile(int place, long ms) {
        List<Drawing.Strip> looks = looks(picture);
        if (looks.isEmpty()) {
            return pieces.computeIfAbsent("none", k -> Pixels.empty(dots, dots).image());
        }
        int look = place < 0 ? 0 : look(looks, place), f = frame(looks.get(look), ms);
        return pieces.computeIfAbsent("tile " + look + " " + f, k -> scaled(looks.get(look).frames().get(f)).image());
    }

    private Pixels scaled(Pixels p) {
        return Pixels.made(dots, dots, (x, y) -> dot(p, null, x, y, 1));
    }

    boolean hasShore() {
        return shore != null && !looks(shore).isEmpty();
    }

    /** A corner, from the middle of a tile to the middle of the next, where these of the four tiles are this one or higher. */
    BufferedImage corner(Part part, String beside, int around, int place, long ms) {
        Drawing d = part == Part.SHORE ? shore : part == Part.EDGE ? over.getOrDefault(beside, edge) : null;
        List<Drawing.Strip> looks = d == null ? List.of() : looks(d);
        int own = looks(picture).isEmpty() ? 0 : frame(looks(picture).getFirst(), ms), look = looks.isEmpty() ? 0 : place % looks.size();
        int f = looks.isEmpty() ? 0 : frame(looks.get(look), ms);
        String key = part + " " + (over.containsKey(beside) ? beside : "") + " " + around + " " + look + " " + f + " " + own;
        return pieces.computeIfAbsent(key, k -> corner(looks.isEmpty() ? null : looks.get(look).frames().get(f), around, Pixels.of(tile(-1, ms))).image());
    }

    /** Cut out of a border's picture, or a plain quarter of the tile for each of the four when there is none. */
    private Pixels corner(Pixels sheet, int around, Pixels own) {
        if (sheet == null) {
            return Pixels.made(dots, dots, (x, y) -> (around >> (y * 2 / dots * 2 + x * 2 / dots) & 1) == 1
                    ? own.get((x + dots / 2) % dots, (y + dots / 2) % dots) : 0);
        }
        Point at = Edge.of(around);
        return Pixels.made(dots, dots, (x, y) -> dot(sheet, own, x + at.x * dots + dots / 2, y + at.y * dots + dots / 2, Edge.SIDE));
    }

    /** A dot on screen: the mean of the squares under it, see-through when less than half is painted. */
    private int dot(Pixels sheet, Pixels own, int x, int y, int tiles) {
        double k = sheet.w / (double) (tiles * dots);
        int[] sum = new int[4];
        int painted = 0;
        for (int i = 0; i < 4; i++) {
            int sx = (int) ((x + 0.25 + i % 2 * 0.5) * k) % sheet.w, sy = (int) ((y + 0.25 + i / 2 * 0.5) * k) % sheet.h;
            int c = sheet.get(sx, sy);
            if (own != null) {
                c = Edge.shown(c, own.get(x % dots, y % dots));
            }
            if (c >>> 24 != 0) {
                painted++;
                for (int b = 0; b < 4; b++) {
                    sum[b] += c >>> 8 * b & 255;
                }
            }
        }
        if (painted < 2) {
            return 0;
        }
        return sum[0] / painted | sum[1] / painted << 8 | sum[2] / painted << 16 | sum[3] / painted << 24;
    }
}
