package com.example.app.world;

import java.util.List;
import java.util.stream.IntStream;

/**
 * Where the elites live: ground shut in by the trees, the rocks or the crystals of its zone, with one way in, on the side one comes from
 * the road.
 */
final class Enclosures {

    /** The open ground inside, and how far the barrier goes (tiles from the middle). */
    static final double INSIDE = 6, OUTSIDE = 7.4;
    /** Half the width of the way in, and how far around the ground is looked at (tiles). */
    private static final int GATE = 2, AROUND = 40;
    /** How many of its meals lie around. */
    private static final int MEALS = 4;

    private final WorldLand land;
    private final WorldInfo info;
    private final List<String> report;

    Enclosures(WorldLand land, WorldInfo info, List<String> report) {
        this.land = land;
        this.info = info;
        this.report = report;
    }

    void build() {
        for (int z = 0; z < info.zones; z++) {
            int zone = z;
            if (info.eliteSpotsOf(z).length > 0) {
                int[] fromRoad = land.flood().sources(i -> land.road[i] && land.zone(i) == zone).spread(i -> land.walkable(i) && land.zone(i) == zone).dist;
                for (int[] spot : info.eliteSpotsOf(z)) {
                    new Enclosure(spot[0], spot[1]).build(fromRoad);
                }
            }
        }
    }

    /** One of them. The cells of a flood here are those of a square around its middle, not the island's: it stays quick on a phone. */
    private final class Enclosure {

        private static final int SIDE = 2 * AROUND + 1;
        private final int col, row;
        /** The cells of its barrier. */
        private final int[] ring = IntStream.range(0, SIDE * SIDE).filter(k -> away(k) > INSIDE && away(k) <= OUTSIDE).toArray();

        Enclosure(int col, int row) {
            this.col = col;
            this.row = row;
        }

        void build(int[] fromRoad) {
            land.clearCircle(col, row, (int) INSIDE);
            Flood before = walked();
            int door = nearest(before, fromRoad);
            for (int k : ring) {
                if (land.zone(tile(k)) != land.zone(land.idx(col, row))) {
                    continue;
                }
                if (isWayIn(k, door)) {
                    land.clear(tile(k));
                } else {
                    land.wallOff(tile(k));
                }
            }
            // What it ate, not where it stands: a few tiles from the middle, not two enclosures alike
            for (int n = 0; n < MEALS; n++) {
                double angle = land.hash(col, row, n) * 2 * Math.PI, away = 2.5 + 2 * land.hash(row, col, n);
                land.leaveBones(land.idx((int) Math.round(col + away * Math.cos(angle)), (int) Math.round(row + away * Math.sin(angle))));
            }
            report.add(String.format("Enclosure zone %d: %d,%d, its way in towards %d,%d, %d more tiles open for the ground behind it",
                    land.zone(land.idx(col, row)) + 1, col, row, col + x(door), row + y(door), openWhatIsShut(before)));
        }

        /** The ground one can walk to from its middle. */
        private Flood walked() {
            return new Flood(SIDE, SIDE).source(AROUND + AROUND * SIDE).spread(k -> isOnMap(k) && land.walkable(tile(k)));
        }

        /** The cell just outside the barrier that is the shortest walk from the road. */
        private int nearest(Flood before, int[] fromRoad) {
            int best = -1;
            for (int n = 0; n < before.reached(); n++) {
                int k = before.cell(n), walk = fromRoad[tile(k)];
                if (away(k) > OUTSIDE && away(k) < OUTSIDE + 1.5 && walk >= 0 && (best < 0 || walk < fromRoad[tile(best)])) {
                    best = k;
                }
            }
            return best < 0 ? AROUND + (AROUND + (int) OUTSIDE + 1) * SIDE : best;
        }

        private boolean isWayIn(int k, int door) {
            int along = x(k) * x(door) + y(k) * y(door), aside = x(k) * y(door) - y(k) * x(door);
            return along > 0 && Math.abs(aside) <= GATE * away(door);
        }

        /** No ground is shut off by the barrier: where it would be, the barrier opens beside it too. How many tiles were opened. */
        private int openWhatIsShut(Flood before) {
            int opened = 0;
            while (true) {
                Flood now = walked();
                int[] more = IntStream.of(ring).filter(k -> isOnMap(k) && !land.walkable(tile(k)) && before.dist[k] >= 0 && isBesideShut(k, before, now)).toArray();
                if (more.length == 0) {
                    return opened;
                }
                IntStream.of(more).forEach(k -> land.clear(tile(k)));
                opened += more.length;
            }
        }

        private boolean isBesideShut(int k, Flood before, Flood now) {
            return IntStream.of(k - 1, k + 1, k - SIDE, k + SIDE).anyMatch(near -> before.dist[near] >= 0 && now.dist[near] < 0 && land.walkable(tile(near)));
        }

        private boolean isOnMap(int k) {
            int c = col + x(k), r = row + y(k);
            return c > 0 && r > 0 && c < land.cols - 1 && r < land.rows - 1;
        }

        private int tile(int k) {
            return land.idx(col + x(k), row + y(k));
        }

        private static int x(int k) {
            return k % SIDE - AROUND;
        }

        private static int y(int k) {
            return k / SIDE - AROUND;
        }

        private static double away(int k) {
            return Math.hypot(x(k), y(k));
        }
    }
}
