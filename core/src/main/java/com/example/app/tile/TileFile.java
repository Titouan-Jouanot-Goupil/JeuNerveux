package com.example.app.tile;

import com.example.app.utils.FileUtils;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;

/**
 * The tiles' file, {@code tiles.properties}, written by the tile painter: which ground spreads over which where two meet, the
 * tiles made there without code, and the share of a zone each takes. Read once when the game starts, the user's game folder
 * first, like the other data files. A wrong line is told and left out.
 */
public final class TileFile {

    public static final String FILE = "tiles.properties";
    /** The file of this game. */
    public static final TileFile GAME = start();

    /** What a tile is: walked on, laid on the ground, in the way, or crossed by flyers alone. */
    public enum Kind { GROUND, DECOR, SOLID, LIQUID }

    /** A tile made in the tile painter: {@code new.<name> = <id> <RRGGBB> <kind>}; the island's files hold its id. */
    public record Made(int id, String name, int colour, Kind kind) {
    }

    /** {@code zone.<zone, from 1>.<name> = <percent>}: the part of a zone's tiles of its kind that a tile takes. */
    public record Share(int zone, String tile, double percent) {
    }

    private final Map<String, Integer> heights = new HashMap<>();
    private final List<Made> made = new ArrayList<>();
    private final List<Share> shares = new ArrayList<>();
    private final List<String> problems = new ArrayList<>();

    private static TileFile start() {
        Properties p = new Properties();
        try (InputStream in = FileUtils.loadFile(FILE)) {
            p.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (IOException e) {
            System.out.println("[TILES] no " + FILE + ": the tiles meet in straight lines (" + e.getMessage() + ")");
        }
        TileFile file = new TileFile(p);
        file.problems.forEach(w -> System.out.println("[TILES] " + FILE + ": " + w));
        return file;
    }

    public TileFile(Properties lines) {
        for (String key : lines.stringPropertyNames().stream().sorted().toList()) {
            String value = lines.getProperty(key).trim();
            try {
                read(key.split("\\."), value);
            } catch (RuntimeException e) {
                problems.add(key + " = " + value + " is left out");
            }
        }
        made.sort(Comparator.comparingInt(Made::id));
        shares.sort(Comparator.comparingInt(Share::zone).thenComparing(Share::tile));
    }

    private void read(String[] key, String value) {
        switch (key[0]) {
            case "height" -> heights.put(key[1], Math.max(0, Integer.parseInt(value)));
            case "new" -> {
                String[] f = value.split("\\s+");
                made.add(new Made(Integer.parseInt(f[0]), key[1], Integer.parseInt(f[1], 16), Kind.valueOf(f[2].toUpperCase(Locale.ROOT))));
            }
            case "zone" -> shares.add(new Share(Integer.parseInt(key[1]), key[2], Math.clamp(Double.parseDouble(value), 0, 100)));
            default -> throw new IllegalArgumentException(key[0]);
        }
    }

    /** How high a ground lies: the higher spreads over the lower; -1 for a tile that is no ground. */
    public int height(String tile) {
        return heights.getOrDefault(tile, -1);
    }

    public List<Made> made() {
        return List.copyOf(made);
    }

    public List<Share> shares() {
        return List.copyOf(shares);
    }

    public List<String> problems() {
        return List.copyOf(problems);
    }

    /** The tiles made and their shares as one text: a built island is of this text. */
    public String island() {
        return shares.isEmpty() ? "" : made + " " + shares;
    }
}
