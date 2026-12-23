package editors.tilemap;

import editors.common.EditorConfig;
import editors.pixel.Sheet;
import editors.tile.MadeTiles;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Stream;

/**
 * The tiles a map is made of: those of the config ({@code tile.<id> = <picture> <name>}, {@code solid}), each with its painting in
 * place of its picture where the tile painter made one ({@code tiles.painted}), then the tiles made there ({@code tiles.made}).
 */
final class TileSet {

    /** @param image null when its picture is missing */
    record Tile(int id, String name, BufferedImage image) {
    }

    /** The look of a painting that a map shows: the first one, standing still. */
    private static final String LOOK = "look1";

    private final EditorConfig config;
    private final Path folder, painted, made;
    private final Map<Integer, Tile> tiles = new TreeMap<>();
    private final Set<Integer> solid = new TreeSet<>();
    private String seen = "";

    TileSet(EditorConfig config) throws IOException {
        this.config = config;
        folder = config.has("tiles.folder") ? config.path("tiles.folder") : config.dir();
        painted = config.has("tiles.painted") ? config.path("tiles.painted") : null;
        made = config.has("tiles.made") ? config.path("tiles.made") : null;
        refresh();
    }

    /** Reads the tiles again when the tile painter saved since; true when it did. */
    boolean refresh() throws IOException {
        String now = stamp();
        if (now.equals(seen)) {
            return false;
        }
        Map<Integer, Tile> found = new TreeMap<>();
        Set<Integer> blocks = new HashSet<>();
        for (int id = 0; id < 10000; id++) {
            if (config.has("tile." + id)) {
                String[] v = config.get("tile." + id, "").split("\\s+", 2);
                found.put(id, new Tile(id, v.length > 1 ? v[1] : v[0], picture(v[0])));
            }
        }
        for (String s : config.get("solid", "").split("\\s+")) {
            if (!s.isEmpty()) {
                blocks.add(Integer.parseInt(s));
            }
        }
        for (MadeTiles.Made m : made == null ? List.<MadeTiles.Made>of() : MadeTiles.read(made)) {
            found.put(m.id(), new Tile(m.id(), m.title(), picture(m.name() + ".png")));
            if (m.blocks()) {
                blocks.add(m.id());
            }
        }
        tiles.clear();
        tiles.putAll(found);
        solid.clear();
        solid.addAll(blocks);
        seen = now;
        return true;
    }

    private BufferedImage picture(String file) throws IOException {
        String name = file.replaceFirst("\\.[^.]+$", "");
        if (painted != null && Sheet.exists(painted, name)) {
            var frames = Sheet.read(painted, name, Map.of(LOOK, 1.0)).drawing().strip(LOOK).frames();
            if (!frames.isEmpty()) {
                return frames.getFirst().image();
            }
        }
        Path p = folder.resolve(file);
        return Files.isRegularFile(p) ? ImageIO.read(p.toFile()) : null;
    }

    /** The size and time of what the tile painter writes. */
    private String stamp() throws IOException {
        StringBuilder out = new StringBuilder("read");
        for (Path p : new Path[]{painted, made}) {
            if (p == null || !Files.exists(p)) {
                continue;
            }
            try (Stream<Path> files = Files.walk(p, 1)) {
                for (Path f : files.filter(Files::isRegularFile).sorted().toList()) {
                    out.append('|').append(f.getFileName()).append(Files.size(f)).append(Files.getLastModifiedTime(f));
                }
            }
        }
        return out.toString();
    }

    Collection<Tile> all() {
        return tiles.values();
    }

    /** Null when no tile has this id. */
    Tile of(int id) {
        return tiles.get(id);
    }

    /** Does it stop a walker? */
    boolean solid(int id) {
        return solid.contains(id);
    }

    Set<Integer> solid() {
        return solid;
    }
}
