package com.example.app.game;

import com.example.app.world.WorldInfo;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * How far along its zone's road a place is: 0 where the road enters the zone, 1 where it leaves it (the boss
 * stands just before the exit gate). Built from the world's road.txt (waypoints in travel order) and the gates:
 * zone z owns the waypoints between the previous gate and its own gate.
 */
final class RoadProgress {

    private final int[] cols, rows;
    private final int[] first, last;     // waypoint index range of each zone

    private RoadProgress(List<int[]> points, WorldInfo info) {
        int n = points.size();
        cols = new int[n];
        rows = new int[n];
        for (int i = 0; i < n; i++) {
            cols[i] = points.get(i)[0];
            rows[i] = points.get(i)[1];
        }
        first = new int[info.zones];
        last = new int[info.zones];
        int start = 0;
        for (int z = 0; z < info.zones; z++) {
            int end = n - 1;
            int[] gate = z < info.gate.length ? info.gate[z] : null;
            if (gate != null && z < info.zones - 1) {
                end = Math.max(start, nearest(gate[0], gate[1], start, n - 1));
            }
            first[z] = start;
            last[z] = end;
            start = end;
        }
    }

    /** The road of a world, or null without road.txt (every place is then halfway). */
    static RoadProgress load(WorldInfo info) {
        Path p = info.dir.resolve("road.txt");
        List<int[]> points = new ArrayList<>();
        try {
            if (Files.exists(p)) {
                for (String line : Files.readAllLines(p)) {
                    String[] f = line.split(",");
                    if (f.length == 2) {
                        points.add(new int[]{Integer.parseInt(f[0].trim()), Integer.parseInt(f[1].trim())});
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("Could not read the road: " + e);
            points.clear();
        }
        return points.size() < 2 ? null : new RoadProgress(points, info);
    }

    private int nearest(int col, int row, int from, int to) {
        int best = from;
        long bestD = Long.MAX_VALUE;
        for (int i = from; i <= to; i++) {
            long dx = cols[i] - col, dy = rows[i] - row;
            long d = dx * dx + dy * dy;
            if (d < bestD) {
                bestD = d;
                best = i;
            }
        }
        return best;
    }

    /** The road tile {col, row} at progress p (0..1) of zone z, or null (bots walk to their species' grounds). */
    int[] point(int zone, double p) {
        if (zone < 0 || zone >= first.length || last[zone] <= first[zone]) {
            return null;
        }
        int i = first[zone] + (int) Math.round(Math.max(0, Math.min(1, p)) * (last[zone] - first[zone]));
        return new int[]{cols[i], rows[i]};
    }

    /**
     * The tile {col, row} at progress p of a zone's road, or the last one before it at least `tiles` away from `from` (null: from
     * nothing), never past it: a rival sent to hunt behind a boss walked by its lair again and again.
     */
    int[] pointAwayFrom(int[] from, double tiles, int zone, double p) {
        int[] at = point(zone, p);
        if (at == null || from == null) {
            return at;
        }
        int i = Math.min(index(zone, at[0], at[1]), index(zone, from[0], from[1]));
        while (i > first[zone] && Math.hypot(cols[i] - from[0], rows[i] - from[1]) < tiles) {
            i--;
        }
        return waypoint(i);
    }

    /** Index of the road waypoint of zone z nearest a tile (a zone outside the road: the whole road). */
    int index(int zone, int col, int row) {
        boolean known = zone >= 0 && zone < first.length && last[zone] > first[zone];
        return known ? nearest(col, row, first[zone], last[zone]) : nearest(col, row, 0, cols.length - 1);
    }

    /** Tile {col, row} of a waypoint. */
    int[] waypoint(int i) {
        int k = Math.max(0, Math.min(cols.length - 1, i));
        return new int[]{cols[k], rows[k]};
    }

    /** Tiles walked along the road between two waypoints. */
    double length(int from, int to) {
        int a = Math.max(0, Math.min(from, to)), b = Math.min(cols.length - 1, Math.max(from, to));
        double sum = 0;
        for (int i = a + 1; i <= b; i++) {
            sum += Math.hypot(cols[i] - cols[i - 1], rows[i] - rows[i - 1]);
        }
        return sum;
    }

    /**
     * Where to walk next on the way from waypoint i to waypoint j along the road (bots walking far follow the road; a straight
     * line got stuck where a zone bends): the first waypoint toward j at least `ahead` tiles from (col, row), or j itself.
     */
    int[] toward(int i, int j, int col, int row, double ahead) {
        int dir = Integer.signum(j - i), k = i;
        while (k != j && Math.hypot(cols[k] - col, rows[k] - row) < ahead) {
            k += dir;
        }
        return new int[]{cols[k], rows[k]};
    }

    /** Progress (0..1) of a tile of zone z along that zone's road. */
    double progress(int zone, int col, int row) {
        if (zone < 0 || zone >= first.length || last[zone] <= first[zone]) {
            return 0.5;
        }
        int i = nearest(col, row, first[zone], last[zone]);
        return (i - first[zone]) / (double) (last[zone] - first[zone]);
    }
}
