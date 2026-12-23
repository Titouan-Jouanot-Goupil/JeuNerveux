package com.example.app.world;

import com.example.app.tile.TileFile;
import com.example.app.tile.TileRegistry;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.IntPredicate;
import java.util.stream.IntStream;

/**
 * The tiles of the tile painter on the island. Each takes a share of what a zone has already of its kind: a ground of the
 * ground, a rock of the trees and rocks, a liquid of the lakes and pools. So one walks exactly where one walked before.
 */
final class WorldShares {

    private final WorldLand land;
    private final List<String> report;

    WorldShares(WorldLand land, List<String> report) {
        this.land = land;
        this.report = report;
    }

    void take(List<TileFile.Share> shares) {
        for (TileFile.Share s : shares) {
            int id = TileRegistry.byName(s.tile());
            if (id < 0) {
                report.add("WARNING: zone " + s.zone() + " should have " + s.tile() + ", but there is no such tile");
                continue;
            }
            int[] free = IntStream.range(0, land.tzone.length).filter(i -> land.zone(i) == s.zone() - 1).filter(room(id)).toArray();
            int taken = 0;
            for (int i : chosen(free, id, s.percent())) {
                lay(i, id);
                taken++;
            }
            report.add(String.format(Locale.ROOT, "Zone %d: %d tiles of %s (%.1f%% of %d)", s.zone(), taken, s.tile(), s.percent(), free.length));
        }
    }

    /** Where a tile of this kind may lie: in place of another of its kind, never on a road, a wall or a gate. */
    private IntPredicate room(int id) {
        IntPredicate open = i -> land.tcls[i] == WorldPicture.LAND && !land.road[i];
        return switch (TileRegistry.kind(id)) {
            case LIQUID -> i -> TileRegistry.isLiquid(land.ground[i] & 255);
            case SOLID -> i -> open.test(i) && land.obstacle[i] != 0 && !land.isGate(i);
            case GROUND -> i -> open.test(i) && land.plain(i);
            case DECOR -> i -> open.test(i) && land.walkableClosed(i);
        };
    }

    /** That share of the places: in patches, or scattered for what lies on the ground. */
    private int[] chosen(int[] free, int id, double percent) {
        boolean scattered = TileRegistry.kind(id) == TileFile.Kind.DECOR;
        double[] chance = Arrays.stream(free).mapToDouble(i -> {
            int c = i % land.cols, r = i / land.cols;
            return scattered ? land.hash(c, r, 300 + id) : land.fractal(c, r, 0.11, 300 + id);
        }).toArray();
        double[] sorted = chance.clone();
        Arrays.sort(sorted);
        int count = (int) Math.round(free.length * percent / 100);
        if (count == 0) {
            return new int[0];
        }
        double from = sorted[free.length - count];
        return IntStream.range(0, free.length).filter(k -> chance[k] >= from).map(k -> free[k]).toArray();
    }

    private void lay(int i, int id) {
        switch (TileRegistry.kind(id)) {
            case SOLID -> land.obstacle[i] = (byte) id;
            case DECOR -> land.decor[i] = (byte) id;
            case GROUND, LIQUID -> land.ground[i] = (byte) id;
        }
    }
}
