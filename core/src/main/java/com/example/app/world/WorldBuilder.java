package com.example.app.world;

import com.example.app.core.Pixels;
import com.example.app.tile.TileFile;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

/**
 * Turns a flat color-coded picture into a huge streamed world (used by the game on first launch and by
 * the dev command {@code main}). Colors of the picture:
 * <pre>
 *   sea / lakes #2F6FD6   walls #000000   gates #FF00FF   side gates #00FFFF   road #FFFFFF   start #FFFF00   bosses #FF0000
 *   biomes: meadow #7CCB5A, forest #1F6B2A, swamp #5E6B2E, dunes #E6CF7A, canyon #C8743A, peaks #8C8C8C,
 *           tundra #A9D6E5, grotto #8E44AD, ash #4D4D57, dragon lair #8B1E1E
 * </pre>
 * Zones are the land areas separated by walls (their color only picks the biome). Their order is the
 * order of the gates from the start; the last one is the final (dragon) zone. The map is scaled so that
 * the road of a zone, from its entry gate to its exit gate, is about {@link #TARGET_ROAD_TILES} tiles
 * (2 minutes of running). Walls are thinned to ridges, roads re-drawn 3 tiles wide along their centerline,
 * every zone is dressed in its biome style, then connectivity is checked (and fixed when needed).
 */
public final class WorldBuilder {

    /** Bump when the builder changes: cached worlds are rebuilt. */
    public static final int VERSION = 12;
    /**
     * Last builder version that changed the layout (tiles, zones, gates). Saves keep their explored map and side
     * gates while it stays the same (4 only added the merchant roosts, 5 cleared the islets, 6 added the mini boss
     * lairs, 7 the elite spots, 8 moved them further from the road, 9 thinned the forest, 10 made the rock of the peaks
     * solid and closed a gap beside a side gate, 11 shut the elites in and 12 gave the mini bosses of the side gates room, so it is still 3).
     */
    public static final int LAYOUT_VERSION = 3;
    public static final double TARGET_ROAD_TILES = 540;
    public static final int MAX_TILES = 2800;
    public static final int MAX_ZONES = 16;

    /** Progress callback (0..1). */
    public interface Progress {
        void step(String what, double fraction);
    }

    public static final String[] BIOMES = {"meadow", "forest", "swamp", "dunes", "canyon", "peaks", "tundra", "grotto", "ash", "lair"};
    public static final int[] BIOME_RGB = {0x7CCB5A, 0x1F6B2A, 0x5E6B2E, 0xE6CF7A, 0xC8743A, 0x8C8C8C, 0xA9D6E5, 0x8E44AD,
            0x4D4D57, 0x8B1E1E};
    public static final String[] BIOME_NAMES = {"Whisper Meadow", "Thornwood Forest", "Mirefen Swamp", "Sunscorch Dunes",
            "Redrock Canyon", "Howling Peaks", "Frostveil Tundra", "Glimmer Grotto", "Ashen Wastes", "Dragon's Maw"};

    private final List<String> report;
    private final Progress progress;

    private WorldBuilder(Progress progress, List<String> report) {
        this.progress = progress == null ? (w, f) -> { } : progress;
        this.report = report;
    }

    // ================================================================== ENTRY POINTS

    public static WorldInfo build(Pixels picture, Path dir, String sourceHash, Progress progress, List<String> report) throws IOException {
        return build(picture, dir, sourceHash, sourceHash, progress, report);
    }

    /** Build a world; layoutHash identifies its layout for the saves (see {@link #LAYOUT_VERSION}). */
    public static WorldInfo build(Pixels picture, Path dir, String sourceHash, String layoutHash, Progress progress,
                                  List<String> report) throws IOException {
        WorldBuilder b = new WorldBuilder(progress, report);
        b.layoutHash = layoutHash;
        return b.run(picture, dir, sourceHash);
    }

    private String layoutHash;

    /** Dev command: build a world from a picture into a folder, with a preview and a report. */
    public static void main(String[] args) throws Exception {
        if (args.length < 2) {
            System.out.println("Usage: WorldBuilder <picture.png> <out dir>");
            return;
        }
        File pic = new File(args[0]).getAbsoluteFile();
        List<String> rep = new ArrayList<>();
        WorldInfo info = build(Pixels.png().read(Files.readAllBytes(pic.toPath())), Path.of(args[1]), "dev",
                (w, f) -> System.out.printf("  %3.0f%% %s%n", f * 100, w), rep);
        rep.forEach(System.out::println);
        File preview = new File(pic.getParentFile(), pic.getName().replaceFirst("\\.[^.]+$", "") + "_world.png");
        Files.copy(info.dir.resolve("overview.png"), preview.toPath(), StandardCopyOption.REPLACE_EXISTING);
        System.out.println("World " + info.cols + "x" + info.rows + ", " + info.zones + " zones -> " + info.dir + " (preview "
                + preview + ")");
    }

    private WorldInfo run(Pixels img, Path dir, String sourceHash) throws IOException {
        WorldPicture pic = new WorldPicture(img, progress, report, dir);
        WorldLand land = new WorldLand(pic, progress, report);
        progress.step("Placing the bosses", 0.70);
        WorldInfo info = new WorldInfo(dir);
        WorldSites sites = new WorldSites(pic, land, info, report);
        sites.placeStartAndBosses();
        progress.step("Checking every path", 0.78);
        land.ensureConnected(info);
        progress.step("Writing the world", 0.88);
        info.sourceHash = sourceHash;
        info.layoutHash = layoutHash == null ? sourceHash : layoutHash;
        info.cols = land.cols;
        info.rows = land.rows;
        sites.finishGates();
        sites.placeRoosts();
        sites.placeLairs();
        sites.placeEliteSpots();
        new Enclosures(land, info, report).build();
        sites.writeRoadWaypoints();
        land.thinForest(info);
        sites.giveMiniBossesRoom();
        new WorldShares(land, report).take(TileFile.GAME.shares());
        land.reportCover();
        WorldStore.save(info, land.ground, land.decor, land.obstacle, land.tzone);
        progress.step("Done", 1.0);
        return info;
    }
}
