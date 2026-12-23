package com.example.app.world;

import com.example.app.Checks.Check;
import com.example.app.core.Pixels;
import com.example.app.tile.TileFile.Share;
import com.example.app.tile.TileRegistry;
import com.example.app.tile.Tiles;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntPredicate;
import java.util.stream.IntStream;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.near;
import static com.example.app.Checks.same;

/** The shares of a zone that the tile painter gives to a tile. */
public final class SharesTest {

    private final List<String> report = new ArrayList<>();
    private final WorldLand land;

    SharesTest() throws IOException {
        WorldBuilder.Progress quiet = (step, done) -> {
        };
        land = new WorldLand(new WorldPicture(Pixels.png().read(WorldStore.pictureBytes()), quiet, report, null), quiet, report);
        report.clear();
    }

    private int count(int zone, IntPredicate which) {
        return (int) IntStream.range(0, land.tzone.length).filter(i -> land.zone(i) == zone - 1).filter(which).count();
    }

    private boolean[] blocked() {
        boolean[] out = new boolean[land.tzone.length];
        for (int i = 0; i < out.length; i++) {
            out[i] = !land.walkableClosed(i);
        }
        return out;
    }

    @Check("a tile takes its share of a zone, there only, and one walks exactly where one walked before")
    void share() {
        boolean[] before = blocked();
        IntPredicate moss = i -> land.ground[i] == Tiles.MOSS, crystal = i -> land.obstacle[i] == Tiles.CRYSTAL, bones = i -> land.decor[i] == Tiles.BONES,
                lava = i -> land.ground[i] == Tiles.LAVA, road = i -> land.road[i];
        int rocks = count(1, i -> land.obstacle[i] != 0 && !land.isGate(i) && land.tcls[i] == WorldPicture.LAND && !land.road[i]);
        int lakes = count(1, i -> TileRegistry.isLiquid(land.ground[i] & 255)), roads = count(1, road), mossTwo = count(2, moss);
        new WorldShares(land, report).take(List.of(new Share(1, "moss", 20), new Share(1, "crystal", 30), new Share(1, "bones", 5),
                new Share(1, "lava", 50), new Share(1, "nobody", 10)));
        near("half of the lakes", lakes * 0.5, count(1, lava), 1);
        near("a third of the trees and rocks", rocks * 0.3, count(1, crystal), 1);
        isTrue("some moss and some bones", count(1, moss) > 1000 && count(1, bones) > 1000);
        same("the roads stay", roads, count(1, i -> land.road[i] && land.ground[i] == Tiles.ROAD));
        same("the next zone keeps its ground", mossTwo, count(2, moss));
        isTrue("a tile that does not exist is told", report.stream().anyMatch(l -> l.startsWith("WARNING") && l.contains("nobody")));
        boolean[] after = blocked();
        same("places where one walks no more, or for the first time", 0L,
                IntStream.range(0, before.length).filter(i -> before[i] != after[i]).count());
    }
}
