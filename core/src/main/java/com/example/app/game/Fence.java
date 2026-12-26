package com.example.app.game;

import com.example.app.tile.Plot;
import com.example.app.tile.TileManager;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * The fence around the village: posts on the open tiles of a rectangle, water and rock closing the rest, with a gate on each side one can walk
 * out of. Wild creatures and shamans walk round it, through a gate; tamed creatures leap over it.
 */
final class Fence {

    /** How wide a gate is, and how far around the fence the ground is looked at (tiles). */
    private static final int GATE = 4, AROUND = 12;
    /** Who goes round the village keeps this far from it: in its way, before the fence, past a corner (tiles). */
    private static final double SHUT = 0.9, BEFORE = 1.5, CORNER = 1.8;

    /** A way through: its middle (pixels), and the step from there into the village (tiles). */
    record Gate(double x, double y, int inX, int inY) {
    }

    private final int ts, col, row, wide, high, startX, startY;
    private final boolean[] open, post;
    final List<Gate> gates = new ArrayList<>();
    /** What is drawn, from the back to the front. */
    final List<Village.Place> pieces = new ArrayList<>();
    final Plot posts;
    /** The tiles inside it: from this column and row to those. */
    final int left, top, right, bottom;
    /** The ground around it that one can walk to, through its gates. */
    private final boolean[] walked;

    /** Along the edge of these tiles (the first column and row, the last ones), whose village one enters at the start. */
    Fence(TileManager map, int ts, int[] box, int startCol, int startRow) {
        this.ts = ts;
        col = box[0] - AROUND;
        row = box[1] - AROUND;
        wide = box[2] - box[0] + 1 + 2 * AROUND;
        high = box[3] - box[1] + 1 + 2 * AROUND;
        startX = startCol - col;
        startY = startRow - row;
        open = new boolean[wide * high];
        post = new boolean[wide * high];
        for (int i = 0; i < open.length; i++) {
            open[i] = !map.isSolidTile(col + i % wide, row + i / wide);
        }
        int x1 = wide - 1 - AROUND, y1 = high - 1 - AROUND;
        for (int x = AROUND; x <= x1; x++) {
            post[at(x, AROUND)] = open[at(x, AROUND)];
            post[at(x, y1)] = open[at(x, y1)];
        }
        for (int y = AROUND; y <= y1; y++) {
            post[at(AROUND, y)] = open[at(AROUND, y)];
            post[at(x1, y)] = open[at(x1, y)];
        }
        gate(AROUND, startY, 0, 1);
        gate(x1, startY, 0, -1);
        gate(startX, AROUND, 1, 1);
        gate(startX, y1, 1, -1);
        openWhatIsShut();
        dropIdlePosts();
        posts = new Plot(col, row, wide, post);
        left = box[0] + 1;
        top = box[1] + 1;
        right = box[2] - 1;
        bottom = box[3] - 1;
        walked = from(List.of(at(startX, startY)), post);
        build();
    }

    // ------------------------------------------------------------------ IN AND OUT

    /** Inside the fence, or this near to it from outside (tiles). */
    boolean isIn(double x, double y, double around) {
        double c = x / ts, r = y / ts;
        return c >= left - around && c < right + 1 + around && r >= top - around && r < bottom + 1 + around;
    }

    /** In the mouth of a gate, this near to its middle (tiles). */
    boolean isAtGate(double x, double y, double near) {
        return gates.stream().anyMatch(g -> Math.hypot(g.x - x, g.y - y) < near * ts);
    }

    /** How far the nearest gate is from there (tiles). */
    double toGate(double x, double y) {
        return gates.stream().mapToDouble(g -> Math.hypot(g.x - x, g.y - y) / ts).min().orElse(0);
    }

    /** One can walk to that tile, inside the fence or not far from it. */
    boolean isWalked(int c, int r) {
        return isOpen(c - col, r - row) && walked[at(c - col, r - row)];
    }

    /** Where who walks from there to that place goes first when the fence is between the two: before the gate on its way, then behind it. Null: straight on. */
    double[] way(double x, double y, double toX, double toY) {
        boolean goesIn = isIn(toX, toY, 0);
        if (goesIn == isIn(x, y, 0) || gates.isEmpty()) {
            return null;
        }
        Gate g = Collections.min(gates, Comparator.comparingDouble((Gate a) -> Math.hypot(a.x - x, a.y - y) + Math.hypot(a.x - toX, a.y - toY)));
        double dx = (x - g.x) / ts, dy = (y - g.y) / ts, deep = dx * g.inX + dy * g.inY, aside = dx * g.inY + dy * g.inX;
        // Before the gate, one goes to its near side; in its middle, on to its far side
        boolean through = Math.abs(aside) < GATE / 2.0 - 0.7 && Math.abs(deep) < 2.5;
        double to = (goesIn == through ? 1 : -1) * 2;
        double keeps = through ? aside : 0;
        return new double[]{g.x + (to * g.inX + keeps * g.inY) * ts, g.y + (to * g.inY + keeps * g.inX) * ts};
    }

    /** Where who has no business in the village goes first on its way there: out through a gate, past a corner, or straight on, up to the fence when it is inside. */
    double[] round(double x, double y, double toX, double toY) {
        double[] to = outOf(toX, toY);
        if (isIn(x, y, 0)) {
            double[] gate = way(x, y, to[0], to[1]);
            return gate != null ? gate : to;
        }
        if (isIn(x, y, SHUT)) {
            return outOf(x, y);
        }
        return crosses(x, y, to[0], to[1]) ? corner(x, y, to) : to;
    }

    /** The same place, or the nearest one before the fence. */
    private double[] outOf(double x, double y) {
        double west = x - (left - BEFORE) * ts, east = (right + 1 + BEFORE) * ts - x, north = y - (top - BEFORE) * ts, south = (bottom + 1 + BEFORE) * ts - y;
        double least = Math.min(Math.min(west, east), Math.min(north, south));
        if (least <= 0) {
            return new double[]{x, y};
        } else if (least == west || least == east) {
            return new double[]{least == west ? x - west : x + east, y};
        }
        return new double[]{x, least == north ? y - north : y + south};
    }

    /** The village is on the straight way between the two. */
    private boolean crosses(double x, double y, double toX, double toY) {
        double from = 0, to = 1;
        double[][] spans = {{x, toX, (left - SHUT) * ts, (right + 1 + SHUT) * ts}, {y, toY, (top - SHUT) * ts, (bottom + 1 + SHUT) * ts}};
        for (double[] s : spans) {
            double way = s[1] - s[0];
            if (way == 0) {
                if (s[0] <= s[2] || s[0] >= s[3]) {
                    return false;
                }
                continue;
            }
            from = Math.max(from, Math.min((s[2] - s[0]) / way, (s[3] - s[0]) / way));
            to = Math.min(to, Math.max((s[2] - s[0]) / way, (s[3] - s[0]) / way));
        }
        return from < to;
    }

    /** The corner of the village that is the shortest way there, on open ground and in sight; that place itself when there is none. */
    private double[] corner(double x, double y, double[] to) {
        double[] best = to;
        double least = Double.POSITIVE_INFINITY;
        for (double cx : new double[]{(left - CORNER) * ts, (right + 1 + CORNER) * ts}) {
            for (double cy : new double[]{(top - CORNER) * ts, (bottom + 1 + CORNER) * ts}) {
                double far = Math.hypot(cx - x, cy - y), all = far + Math.hypot(to[0] - cx, to[1] - cy);
                if (all < least && far > ts * 0.5 && isOpen((int) (cx / ts) - col, (int) (cy / ts) - row) && !crosses(x, y, cx, cy)) {
                    least = all;
                    best = new double[]{cx, cy};
                }
            }
        }
        return best;
    }

    private int at(int x, int y) {
        return x + y * wide;
    }

    private boolean isOpen(int x, int y) {
        return x >= 0 && y >= 0 && x < wide && y < high && open[at(x, y)];
    }

    // ------------------------------------------------------------------ THE GATES

    /** A gate on that side, as near to there as open ground on both sides of it allows; along: 1 for a side that goes from west to east; in: the way into the village. */
    private void gate(int x, int y, int along, int in) {
        int length = along == 1 ? wide : high, from = along == 1 ? x : y;
        for (int away = 0; away < length; away++) {
            for (int way = -1; way <= 1; way += 2) {
                int first = from + way * away - GATE / 2;
                if (first > AROUND && first + GATE < length - AROUND && isClear(along == 1 ? first : x, along == 1 ? y : first, along)) {
                    cut(along == 1 ? first : x, along == 1 ? y : first, along, in);
                    return;
                }
            }
        }
    }

    /** One walks through there: the gate's tiles, two before it and two behind. */
    private boolean isClear(int x, int y, int along) {
        for (int i = 0; i < GATE; i++) {
            for (int across = -2; across <= 2; across++) {
                if (!isOpen(x + (along == 1 ? i : across), y + (along == 1 ? across : i))) {
                    return false;
                }
            }
        }
        return true;
    }

    private void cut(int x, int y, int along, int in) {
        for (int i = 0; i < GATE; i++) {
            post[at(x + along * i, y + (1 - along) * i)] = false;
        }
        double middleX = col + x + (along == 1 ? GATE / 2.0 : 0.5), middleY = row + y + (along == 1 ? 0.8 : GATE / 2.0);
        gates.add(new Gate(middleX * ts, middleY * ts, (1 - along) * in, along * in));
    }

    /** No ground is shut off by the fence: where it would be, between the posts and the water, the posts around go. */
    private void openWhatIsShut() {
        List<Integer> middle = List.of(at(startX, startY));
        for (int tries = 0; tries < open.length; tries++) {
            boolean[] all = from(middle, new boolean[post.length]), now = from(middle, post);
            int shut = -1;
            for (int i = 0; i < all.length && shut < 0; i++) {
                shut = all[i] && !now[i] && !post[i] ? i : -1;
            }
            if (shut < 0) {
                return;
            }
            boolean[] ground = from(List.of(shut), post);
            for (int i = 0; i < post.length; i++) {
                post[i] &= !beside(ground, i);
            }
        }
    }

    /** Posts that no way from outside leads to, on a spit of sand for one, keep nobody out. */
    private void dropIdlePosts() {
        boolean[] shut = post.clone();
        List<Integer> out = new ArrayList<>();
        for (Gate g : gates) {
            int x = (int) (g.x / ts) - col, y = (int) (g.y / ts) - row;
            for (int i = -GATE; i <= GATE; i++) {
                shut[at(x + i * Math.abs(g.inY), y + i * Math.abs(g.inX))] = true;
            }
            out.add(at(x - g.inX, y - g.inY));
        }
        boolean[] outside = from(out, shut);
        for (int i = 0; i < post.length; i++) {
            post[i] &= beside(outside, i);
        }
    }

    private boolean beside(boolean[] ground, int i) {
        int x = i % wide, y = i / wide;
        return x > 0 && ground[i - 1] || x < wide - 1 && ground[i + 1] || y > 0 && ground[i - wide] || y < high - 1 && ground[i + wide];
    }

    /** The ground one can walk to from there, round these tiles. */
    private boolean[] from(List<Integer> starts, boolean[] shut) {
        boolean[] seen = new boolean[open.length];
        ArrayDeque<Integer> next = new ArrayDeque<>(starts);
        starts.forEach(i -> seen[i] = true);
        while (!next.isEmpty()) {
            int i = next.poll(), x = i % wide, y = i / wide;
            for (int[] to : new int[][]{{x - 1, y}, {x + 1, y}, {x, y - 1}, {x, y + 1}}) {
                if (isOpen(to[0], to[1]) && !seen[at(to[0], to[1])] && !shut[at(to[0], to[1])]) {
                    seen[at(to[0], to[1])] = true;
                    next.add(at(to[0], to[1]));
                }
            }
        }
        return seen;
    }

    // ------------------------------------------------------------------ WHAT IS BUILT

    /** A post on each tile, taller with a lantern beside a gate, and rails from one to the next. */
    private void build() {
        for (int i = 0; i < post.length; i++) {
            if (!post[i]) {
                continue;
            }
            double x = (col + i % wide + 0.5) * ts, y = (row + i / wide + 0.8) * ts;
            boolean lit = gates.stream().anyMatch(g -> Math.hypot(g.x - x, g.y - y) < (GATE / 2.0 + 0.9) * ts);
            pieces.add(new Village.Place(lit ? Building.GATEPOST : Building.POST, x, y));
            if (post[i + 1]) {
                pieces.add(new Village.Place(Building.RAIL, x + ts / 2.0, y - 1));
            }
            if (post[i + wide]) {
                pieces.add(new Village.Place(Building.RAIL_DOWN, x, y + ts - 1));
            }
        }
        pieces.sort(Comparator.comparingDouble(Village.Place::y));
    }
}
