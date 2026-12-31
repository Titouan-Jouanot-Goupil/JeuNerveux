package com.example.app;

import com.example.app.Checks.Check;
import com.example.app.game.AnimalType;
import com.example.app.game.Item;
import com.example.app.game.SaveData;
import com.example.app.game.World;
import com.example.app.tile.TileRegistry;
import com.example.app.tile.Tiles;
import com.example.app.world.WorldFormat;
import com.example.app.world.WorldInfo;
import com.example.app.world.WorldStore;

import java.io.IOException;
import java.util.ArrayDeque;

import static com.example.app.Checks.isTrue;
import static com.example.app.Checks.near;
import static com.example.app.Checks.same;

/** The world built from the game's picture: what blocks the way, and the ways between zones. */
final class WorldTest {

    private static final int GROUND = 0, DECOR = 1, OBSTACLE = 2, ZONE = 3, NO_ZONE = 255;

    private final WorldInfo info = WorldStore.ensureWorld();
    /** Ground, decor, obstacle and zone of every tile */
    private final byte[][] layers = layers();

    WorldTest() throws IOException {
    }

    private byte[][] layers() {
        byte[][] all = new byte[4][info.cols * info.rows];
        int size = WorldFormat.REGION;
        for (int row = 0; row < info.rows; row += size) {
            for (int col = 0; col < info.cols; col += size) {
                copyRegion(WorldFormat.readRegion(info.dir, col / size, row / size), col, row, all);
            }
        }
        return all;
    }

    private void copyRegion(byte[][] region, int col, int row, byte[][] all) {
        int size = WorldFormat.REGION, width = Math.min(size, info.cols - col);
        for (int layer = 0; layer < all.length; layer++) {
            for (int r = 0; r < size && row + r < info.rows; r++) {
                System.arraycopy(region[layer], r * size, all[layer], col + (row + r) * info.cols, width);
            }
        }
    }

    private int at(int layer, int tile) {
        return layers[layer][tile] & 255;
    }

    private boolean solid(int tile) {
        return TileRegistry.isSolid(at(GROUND, tile)) || TileRegistry.isSolid(at(DECOR, tile)) || TileRegistry.isSolid(at(OBSTACLE, tile));
    }

    @Check("every tree, rock and wall of the world blocks the way, zone 6's too")
    void obstaclesBlock() {
        for (int i = 0; i < info.cols * info.rows; i++) {
            int obstacle = at(OBSTACLE, i);
            isTrue("tile " + obstacle + " at " + i % info.cols + "," + i / info.cols + " blocks", obstacle == 0 || TileRegistry.isSolid(obstacle));
        }
    }

    @Check("each mini boss has one place on the island, and each place a mini boss of its own")
    void onePlaceForEachMiniBoss() {
        for (int z = 0; z < info.zones; z++) {
            int zone = z;
            same("places of zone " + (z + 1), (long) AnimalType.miniBossesOf(z).size(), info.sideGates().stream().filter(g -> g.a == zone).count());
        }
    }

    @Check("each elite lives behind trees or rocks, with a way in from its zone's road, and they shut off no other ground")
    void enclosures() {
        for (int z = 0; z < info.zones; z++) {
            boolean[] reached = onFoot(roadOf(z));
            same("enclosures of zone " + (z + 1), 3, info.eliteSpotsOf(z).length);
            for (int[] spot : info.eliteSpotsOf(z)) {
                String where = "zone " + (z + 1) + ", " + spot[0] + "," + spot[1];
                isTrue("a way in: " + where, reached[spot[0] + spot[1] * info.cols]);
                int barrier = 0, shut = 0, wide = 0, lost = 0;
                for (int i = 0; i < 25 * 25; i++) {
                    int tile = spot[0] + i % 25 - 12 + (spot[1] + i / 25 - 12) * info.cols;
                    double away = Math.hypot(i % 25 - 12, i / 25 - 12);
                    boolean wall = solid(tile);
                    barrier += away > 6 && away <= 7.4 ? 1 : 0;
                    shut += away > 6 && away <= 7.4 && wall ? 1 : 0;
                    wide += away <= 6 && !wall ? 1 : 0;
                    lost += away > 7.4 && away < 9 && !wall && at(ZONE, tile) == z && !reached[tile] ? 1 : 0;
                }
                isTrue("shut in, " + shut + " of " + barrier + " tiles: " + where, shut >= barrier / 2 && shut < barrier - 4);
                same("open inside: " + where, 113, wide);
                isTrue(lost + " tiles around it nobody reaches: " + where, lost < 6);
            }
        }
    }

    @Check("with the gates shut, no zone leads to another on foot")
    void gatesAreTheOnlyWays() {
        for (int z = 0; z < info.zones; z++) {
            boolean[] reached = onFoot(roadOf(z));
            for (int i = 0; i < reached.length; i++) {
                boolean road = reached[i] && at(GROUND, i) == Tiles.ROAD && at(ZONE, i) != NO_ZONE;
                if (road) {
                    same("zone of the road at " + i % info.cols + "," + i / info.cols + ", from zone " + (z + 1), z + 1, at(ZONE, i) + 1);
                }
            }
        }
    }

    private int roadOf(int zone) {
        for (int i = 0; i < info.cols * info.rows; i++) {
            if (at(ZONE, i) == zone && at(GROUND, i) == Tiles.ROAD && !solid(i)) {
                return i;
            }
        }
        throw new AssertionError("zone " + (zone + 1) + " has no road");
    }

    private boolean[] onFoot(int from) {
        boolean[] reached = new boolean[info.cols * info.rows];
        ArrayDeque<Integer> next = new ArrayDeque<>();
        reached[from] = true;
        next.add(from);
        while (!next.isEmpty()) {
            int i = next.poll();
            for (int near : new int[]{i - 1, i + 1, i - info.cols, i + info.cols}) {
                if (near >= 0 && near < reached.length && !reached[near] && !solid(near)) {
                    reached[near] = true;
                    next.add(near);
                }
            }
        }
        return reached;
    }

    @Check("a run left where a newer world has a rock goes on beside it")
    void resumedOffTheRock() {
        SaveData save = SaveData.create(6);
        save.bots.setProperty("bots.count", "0");
        World w = HeadlessApp.adventure(save).world();
        int rock = rockNear((int) (w.player.x / w.ts), (int) (w.player.y / w.ts));
        w.player.setPosition((rock % info.cols + 0.5) * w.ts, (rock / info.cols + 0.8) * w.ts);
        isTrue("in the rock", w.isBlocked(w.player.x, w.player.y, w.player));
        w.mode.saveRun();
        World again = HeadlessApp.adventure(SaveData.select(6)).world();
        isTrue("beside it", !again.isBlocked(again.player.x, again.player.y, again.player));
        double away = Math.hypot(again.player.x / w.ts - rock % info.cols, again.player.y / w.ts - rock / info.cols);
        isTrue("close to it, not " + away + " tiles away", away < 10);
    }

    @Check("a run left in flight over the water, or in an opened gate, goes on where it was")
    void resumedInFlight() {
        SaveData save = SaveData.create(6);
        save.bots.setProperty("bots.count", "0");
        save.items[Item.WIND_FEATHERS.ordinal()] = 1;
        save.gateOpen[0] = true;
        World w = HeadlessApp.adventure(save).world();
        for (int[] tile : new int[][]{openWater(), info.gate[0]}) {
            w.player.setPosition((tile[0] + 0.5) * w.ts, (tile[1] + 0.8) * w.ts);
            isTrue("the way is free", !w.isBlocked(w.player.x, w.player.y, w.player));
            w.mode.saveRun();
            World again = HeadlessApp.adventure(SaveData.select(6)).world();
            near("tiles away", 0, Math.hypot(again.player.x - w.player.x, again.player.y - w.player.y) / w.ts, 0.1);
        }
    }

    /** Water with nothing to stand on for five tiles around. */
    private int[] openWater() {
        for (int col = 10; col < info.cols - 10; col++) {
            int row = info.rows / 2, dry = 0;
            for (int i = 0; i < 121; i++) {
                int tile = col - 5 + i % 11 + (row - 5 + i / 11) * info.cols;
                dry += solid(tile) && at(OBSTACLE, tile) == 0 ? 0 : 1;
            }
            if (dry == 0) {
                return new int[]{col, row};
            }
        }
        throw new AssertionError("no open water halfway down the map");
    }

    private int rockNear(int col, int row) {
        for (int i = 0; i < info.cols * info.rows; i++) {
            if (Math.hypot(i % info.cols - col, i / info.cols - row) < 60 && at(OBSTACLE, i) != 0) {
                return i;
            }
        }
        throw new AssertionError("no rock within 60 tiles");
    }

    @Check("a mini boss stands with room around it: rock and water take at most a fifth of the ground within 7 tiles")
    void roomForMiniBosses() {
        for (WorldInfo.Gate g : info.sideGates()) {
            int all = 0, rock = 0;
            for (int r = -7; r <= 7; r++) {
                for (int c = -7; c <= 7; c++) {
                    if (c * c + r * r <= 49) {
                        all++;
                        int tile = (g.guard[1] + r) * info.cols + g.guard[0] + c;
                        rock += at(ZONE, tile) == NO_ZONE ? 1 : 0;
                    }
                }
            }
            isTrue("room at " + g.guard[0] + "," + g.guard[1] + ": " + rock + " of " + all, rock * 5 <= all);
        }
    }
}
