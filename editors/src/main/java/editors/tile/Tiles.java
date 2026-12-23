package editors.tile;

import editors.common.EditorConfig;
import editors.common.OpenFiles;
import editors.pixel.Drawing;
import editors.pixel.Pixels;
import editors.pixel.Sheet;

import javax.imageio.ImageIO;
import java.awt.Component;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * The project's tiles: those of the config, drawn by the project, and those made here, which the tiles' file names. A painting
 * replaces the project's picture; borders and shores say how a ground meets the others; the file also says which ground lies
 * higher and which share of each zone a tile takes.
 */
final class Tiles {

    enum Kind {
        GROUND, DECOR, SOLID, LIQUID;

        /** Does it meet other tiles in a border? */
        boolean spreads() {
            return this == GROUND || this == LIQUID;
        }
    }

    /** @param id its number in the project's maps, 0 for a tile of the project's own */
    record Tile(String name, String title, Kind kind, int id) {
    }

    private static final double SPEED = 4;
    private static final String SHARE = "share.";

    final int squares, dots;
    final Path file;
    private final Path drawn, painted, edges, shores, maps;
    private final int firstId;
    private final Map<String, String> foams = new HashMap<>();
    private final List<Tile> own = new ArrayList<>();
    private TileText text;
    private String saved;

    Tiles(EditorConfig config) throws IOException {
        squares = config.getInt("squares", 32);
        dots = config.getInt("dots", 48);
        firstId = config.getInt("new.first", 1);
        file = config.path("file");
        drawn = config.path("drawn");
        painted = config.path("painted");
        edges = config.path("edges");
        shores = config.path("shores");
        maps = config.has("maps") ? config.path("maps") : null;
        for (String t : config.list("tile")) {
            String[] f = t.split("\\s+", 3);
            own.add(new Tile(f[0], f[2], Kind.valueOf(f[1].toUpperCase(Locale.ROOT)), 0));
        }
        for (String f : config.list("foam")) {
            foams.put(f.split("\\s+")[0], f.split("\\s+")[1]);
        }
        read();
    }

    /** The file as it is on disk; what was not saved is dropped. */
    void read() throws IOException {
        text = new TileText(OpenFiles.read(file, Files::readString));
        saved = text.text();
    }

    // ---------------------------------------------------------------- the tiles

    /** The project's tiles, then those made here. */
    List<Tile> all() {
        List<Tile> out = new ArrayList<>(own);
        text.keys(MadeTiles.START).stream().map(k -> MadeTiles.of(k, text.get(k, "")))
                .forEach(m -> out.add(new Tile(m.name(), m.title(), Kind.valueOf(m.kind().toUpperCase(Locale.ROOT)), m.id())));
        return out;
    }

    Tile of(String name) {
        return all().stream().filter(t -> t.name.equals(name)).findFirst().orElse(null);
    }

    static String key(String title) {
        return title.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_").replaceAll("^_|_$", "");
    }

    /** A new tile: a ground lies above every other one, a liquid above the other liquids only. */
    Tile create(String title, Kind kind, int colour) {
        String name = key(title);
        int id = Math.max(firstId, all().stream().mapToInt(Tile::id).max().orElse(0) + 1);
        colour(name, id, kind, colour);
        if (kind.spreads()) {
            List<Tile> order = new ArrayList<>(order());
            int liquids = (int) order.stream().takeWhile(t -> t.kind != Kind.LIQUID).count();
            order.add(kind == Kind.LIQUID ? liquids : 0, of(name));
            lay(order);
        }
        return of(name);
    }

    /** The colour of a made tile on the project's maps goes with its picture. */
    void colour(String name, int id, Kind kind, int colour) {
        text.set(MadeTiles.START + name, String.format("%d %06X %s", id, colour & 0xFFFFFF, kind.name().toLowerCase(Locale.ROOT)));
    }

    /** The project's maps that hold a made tile: without it they could not be read any more. */
    List<String> mapsWith(Tile t) throws IOException {
        if (maps == null) {
            return List.of();
        }
        Pattern id = Pattern.compile("(?<!\\d)" + t.id + "(?!\\d)");
        List<String> out = new ArrayList<>();
        try (DirectoryStream<Path> files = Files.newDirectoryStream(maps, Files::isRegularFile)) {
            for (Path f : files) {
                String s = Files.readString(f, StandardCharsets.ISO_8859_1);
                if (s.matches("[\\d:\\s]+") && id.matcher(s).find()) {
                    out.add(f.getFileName().toString());
                }
            }
        }
        return out;
    }

    /** Takes a made tile away, with all that was painted for it. */
    void delete(Tile t) throws IOException {
        for (String key : List.of(MadeTiles.START + t.name, "height." + t.name)) {
            text.remove(key);
        }
        text.keys("zone.").stream().filter(k -> k.endsWith("." + t.name)).forEach(text::remove);
        Sheet.delete(painted, t.name);
        Sheet.delete(shores, t.name);
        Sheet.delete(edges, t.name);
        for (Tile other : all()) {
            Sheet.delete(edges, t.name + "+" + other.name);
            Sheet.delete(edges, other.name + "+" + t.name);
        }
        save();
    }

    // ---------------------------------------------------------------- heights and zones

    int height(Tile t) {
        return t.kind.spreads() ? Integer.parseInt(text.get("height." + t.name, "-1")) : -1;
    }

    /** The grounds, the highest first: each spreads over all those after it. */
    List<Tile> order() {
        return all().stream().filter(t -> height(t) >= 0).sorted(Comparator.comparingInt(this::height).reversed()).toList();
    }

    /** One place higher (-1) or lower (1) in the order. */
    boolean move(Tile t, int by) {
        List<Tile> order = new ArrayList<>(order());
        int from = order.indexOf(t), to = from + by;
        if (from < 0 || to < 0 || to >= order.size()) {
            return false;
        }
        order.set(from, order.get(to));
        order.set(to, t);
        lay(order);
        return true;
    }

    private void lay(List<Tile> highestFirst) {
        for (int i = 0; i < highestFirst.size(); i++) {
            text.set("height." + highestFirst.get(i).name, String.valueOf(10 * (highestFirst.size() - 1 - i)));
        }
    }

    /** The share of a zone (from 1) a tile takes, in percent. */
    double share(int zone, Tile t) {
        return Double.parseDouble(text.get("zone." + zone + "." + t.name, "0"));
    }

    void share(int zone, Tile t, double percent) {
        String key = "zone." + zone + "." + t.name;
        if (percent <= 0) {
            text.remove(key);
        } else {
            text.set(key, percent == Math.rint(percent) ? String.valueOf((int) percent) : String.valueOf(percent));
        }
    }

    boolean changed() {
        return !text.text().equals(saved);
    }

    boolean mayWrite(Component parent) {
        return OpenFiles.mayWrite(parent, file);
    }

    void save() throws IOException {
        OpenFiles.write(file, text.text().getBytes(StandardCharsets.UTF_8));
        saved = text.text();
    }

    // ---------------------------------------------------------------- pictures

    /** The looks a tile or a border may have, by strip; the buttons of the painter. */
    static Map<String, String> looks() {
        Map<String, String> out = new LinkedHashMap<>();
        for (int i = 1; i <= 4; i++) {
            out.put("look" + i, "Look " + i);
        }
        return out;
    }

    /** A drawing with these frames as its looks, the others empty. */
    static Drawing drawing(int side, double speed, List<List<Pixels>> looks) {
        List<Drawing.Strip> strips = new ArrayList<>();
        for (String name : looks().keySet()) {
            int i = strips.size();
            strips.add(new Drawing.Strip(name, i < looks.size() ? speed : SPEED, i < looks.size() ? looks.get(i) : List.of()));
        }
        return new Drawing(side, side, strips);
    }

    Path folder(Ground.Part part) {
        return part == Ground.Part.PICTURE ? painted : part == Ground.Part.EDGE ? edges : shores;
    }

    boolean painted(Ground.Part part, String name) {
        return Sheet.exists(folder(part), name);
    }

    private static Sheet.Read sheet(Path folder, String name) throws IOException {
        Map<String, Double> strips = new LinkedHashMap<>();
        looks().keySet().forEach(k -> strips.put(k, SPEED));
        return Sheet.read(folder, name, strips);
    }

    /** Where the looks of a tile are: painted, else drawn by the project. */
    private Path home(Tile t) {
        return painted(Ground.Part.PICTURE, t.name) ? painted : drawn;
    }

    /** A tile's looks as painted, else as the project draws them: a sheet like a painting, or one still picture. */
    Drawing picture(Tile t) throws IOException {
        if (Sheet.exists(home(t), t.name)) {
            return sheet(home(t), t.name).drawing();
        }
        Path png = drawn.resolve(t.name + ".png");
        Pixels p = Files.exists(png) ? Pixels.of(OpenFiles.read(png, f -> ImageIO.read(f.toFile()))) : Pixels.empty(squares, squares);
        return drawing(p.w, SPEED, List.of(List.of(p)));
    }

    /** How often each look shows, in percent; the first one takes what the others leave. */
    Map<String, Integer> shares(Tile t) throws IOException {
        Map<String, Integer> out = new LinkedHashMap<>();
        Map<String, String> options = Sheet.exists(home(t), t.name) ? sheet(home(t), t.name).options() : Map.of();
        for (String look : looks().keySet()) {
            out.put(look, Integer.parseInt(options.getOrDefault(SHARE + look, "15")));
        }
        return out;
    }

    /** A border or a shore, or null when there is none. */
    Drawing border(Ground.Part part, String name) throws IOException {
        return painted(part, name) ? sheet(folder(part), name).drawing() : null;
    }

    void write(Ground.Part part, String name, Drawing d, Map<String, Integer> shares) throws IOException {
        Map<String, String> options = new LinkedHashMap<>();
        shares.forEach((look, percent) -> {
            if (!look.equals("look1") && !d.strip(look).frames().isEmpty()) {
                options.put(SHARE + look, String.valueOf(percent));
            }
        });
        Sheet.write(folder(part), name, d, options, "Painted in the tile painter: first frame, frames, frames a second");
    }

    /** What the preview draws of a tile, from what is on disk. */
    Ground ground(Tile t) throws IOException {
        Map<String, Drawing> over = new HashMap<>();
        for (Tile other : all()) {
            Drawing d = border(Ground.Part.EDGE, t.name + "+" + other.name);
            if (d != null) {
                over.put(other.name, d);
            }
        }
        return new Ground(t.name, height(t), dots, picture(t), shares(t), border(Ground.Part.EDGE, t.name), border(Ground.Part.SHORE, t.name), over);
    }

    // ---------------------------------------------------------------- borders made by the editor

    /** The foam of a liquid: the config's colour, else a light shade of its own. */
    int foam(Tile t, Pixels picture) {
        String c = foams.get(t.name);
        return c != null ? 0xFF000000 | Integer.parseInt(c, 16) : Pixels.shaded(picture.mean(), 0.6);
    }

    /** Waves for every ground without a border, and foam for the liquids without a shore; how many were made. */
    int makeMissing(Waves.Style style) throws IOException {
        int made = 0;
        for (Tile t : order()) {
            if (!painted(Ground.Part.EDGE, t.name)) {
                write(Ground.Part.EDGE, t.name, Waves.border(squares, style), Map.of());
                made++;
            }
            if (t.kind == Kind.LIQUID && !painted(Ground.Part.SHORE, t.name)) {
                write(Ground.Part.SHORE, t.name, Waves.shore(squares, style, foam(t, picture(t).frame("look1", 0))), Map.of());
                made++;
            }
        }
        return made;
    }
}
